/* Links the phone to the CubeTracker library on this computer.

   The library's own server only answers to this computer. This small one listens on the home
   network, checks who is asking, and passes changes on. It never writes the library itself,
   so everything the server validates stays validated. The exchange is described in docs/sync.md. */
import http from "node:http";
import dgram from "node:dgram";
import os from "node:os";
import path from "node:path";
import { spawn } from "node:child_process";
import { createHash, randomBytes, randomInt, timingSafeEqual } from "node:crypto";
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { gunzipSync, gzip } from "node:zlib";
import { promisify } from "node:util";

const here = path.dirname(fileURLToPath(import.meta.url));
const web = process.env.CUBE_WEB || path.resolve(here, "..", "..", "CT");
const port = Number(process.env.CUBE_BRIDGE_PORT || 4174);
const library = `http://127.0.0.1:${process.env.CT_PORT || 4173}`;
// Keys live with the person's own settings, never in the project folder.
const keyFile = process.env.CUBE_KEYS || path.join(process.env.LOCALAPPDATA || path.join(os.homedir(), ".config"), "CubeTracker", "phones.json");
const MAX_BYTES = 32 * 1024 * 1024, CHUNK = 400, TRIES = 5;
const zip = promisify(gzip);
const digest = (text) => createHash("sha256").update(text).digest();
const fail = (status, message) => Object.assign(new Error(message), { status });

/* ---- Who may ask ---- */
let phones = [];
try { phones = JSON.parse(await readFile(keyFile, "utf8")); } catch {}
let code = "", wrong = 0;
function newCode() { code = String(randomInt(1_000_000)).padStart(6, "0"); wrong = 0; show(); }
const known = (key) => typeof key === "string" && phones.some((phone) => timingSafeEqual(Buffer.from(phone.hash, "hex"), digest(key)));
async function pair(body) {
  if (typeof body.code !== "string" || !timingSafeEqual(digest(body.code), digest(code))) {
    if (++wrong >= TRIES) newCode();   // guessing never gets far
    throw fail(403, "Wrong code");
  }
  const key = randomBytes(32).toString("hex");
  phones.push({ name: String(body.name || "Phone").slice(0, 60), hash: digest(key).toString("hex"), added: new Date().toISOString() });
  await mkdir(path.dirname(keyFile), { recursive: true });
  await writeFile(keyFile, JSON.stringify(phones, null, 2));
  newCode();
  return { key };
}

/* ---- The library ---- */
async function call(method, route, body) {
  const answer = await fetch(library + route, {
    method, headers: body ? { "content-type": "application/json", origin: library, prefer: "return=minimal" } : {}, body: body ? JSON.stringify(body) : undefined,
  });
  if (!answer.ok) throw fail(answer.status, (await answer.text()).slice(0, 300));
  return answer.json();
}
const isVirtual = (category) => category.type === "virtual";
const read = () => call("GET", "/api/library");
/* Virtual histories travel marked as such: the phone keeps them apart from the ones made on it. */
const forPhone = (full) => ({
  version: 1, revision: full.revision, categories: full.categories.map(({ id, name, type, puzzle, solves }) => ({ id, name, type: type || "physical", puzzle, solves })),
  algSets: full.algSets, blindSchemes: full.blindSchemes,
});

/* New solves go where their date puts them; the phone's own order breaks ties. */
function placeOf(solves, solve) {
  const at = Date.parse(solve.date);
  if (!Number.isFinite(at)) return solves.length;
  let i = solves.length;
  while (i > 0 && Date.parse(solves[i - 1].date) > at) i--;
  return i;
}

/* Applies a phone's changes. `revision` is what the phone last saw: if the computer moved on, it has to look again first. */
async function change(body) {
  let full = await read();
  if (body.revision !== full.revision) throw fail(409, "The library changed");
  if (!Array.isArray(body.ops) || body.ops.length > 10_000) throw fail(400, "Invalid changes");
  const names = body.ops.filter((op) => op.op === "category"), rest = body.ops.filter((op) => op.op !== "category");
  if (names.length) {   // categories can only be added or renamed by saving the whole library
    for (const { id, name, type, puzzle } of names) {
      const old = full.categories.find((c) => c.id === id);
      if (old) { old.name = name; if (puzzle) old.puzzle = puzzle; }
      else if (type !== "virtual") full.categories.push({ id, name, solves: [], type: "physical", ...(puzzle ? { puzzle } : {}) });   // virtual ones are only made here
    }
    const { revision, categories, algSets, blindSchemes, archivedCategories, categoryTypesVersion } = full;
    full.revision = (await call("PUT", "/api/library", { revision, categories, algSets, blindSchemes, archivedCategories, categoryTypesVersion })).revision;
  }
  const byId = new Map(full.categories.map((c) => [c.id, { virtual: isVirtual(c), solves: c.solves, ids: new Map(c.solves.map((s) => [s.id, s])) }]));
  const ops = [];
  for (const op of rest) {
    if (op.op === "algSets" || op.op === "blindSchemes") { ops.push({ op: op.op, value: op.value }); continue; }
    const category = byId.get(op.category);
    if (!category) continue;   // removed here meanwhile: nothing to change
    if (op.op === "remove") { if (category.ids.has(op.id)) ops.push({ op: "remove", category: op.category, id: op.id }); continue; }
    if (op.op !== "put") throw fail(400, "Invalid changes");
    const old = category.ids.get(op.solve.id);
    if (old) {   // keep whatever the phone does not know about, such as a recording or a flag
      const solve = { ...old, ...op.solve };
      if (JSON.stringify(solve) !== JSON.stringify(old)) ops.push({ op: "put", category: op.category, solve });
    } else if (!category.virtual) {   // a virtual solve made elsewhere has no place here
      const index = placeOf(category.solves, op.solve);
      category.solves.splice(index, 0, op.solve); category.ids.set(op.solve.id, op.solve);
      ops.push({ op: "put", category: op.category, solve: op.solve, index });
    }
  }
  let revision = full.revision;
  for (let i = 0; i < ops.length; i += CHUNK) revision = (await call("PATCH", "/api/library", { revision, ops: ops.slice(i, i + CHUNK) })).revision;
  return { revision, saved: ops.length };
}

/* ---- Answering ---- */
async function readBody(request) {
  const parts = []; let size = 0;
  for await (const part of request) { size += part.length; if (size > MAX_BYTES) throw fail(413, "Too large"); parts.push(part); }
  let bytes = Buffer.concat(parts);
  if (request.headers["content-encoding"] === "gzip") bytes = gunzipSync(bytes, { maxOutputLength: 4 * MAX_BYTES });
  return JSON.parse(bytes.toString("utf8"));
}
let queue = Promise.resolve();
const inTurn = (job) => { const run = queue.then(job); queue = run.catch(() => {}); return run; };

const server = http.createServer(async (request, response) => {
  const send = async (status, body) => {
    const text = Buffer.from(JSON.stringify(body)), small = /gzip/.test(request.headers["accept-encoding"] || "") && text.length > 1000;
    const bytes = small ? await zip(text, { level: 4 }) : text;
    response.writeHead(status, { "content-type": "application/json", "content-length": bytes.length, ...(small ? { "content-encoding": "gzip" } : {}) }); response.end(bytes);
  };
  try {
    const url = new URL(request.url, "http://phone");
    if (request.method === "POST" && url.pathname === "/pair") return await send(200, await pair(await readBody(request)));
    if (!known(request.headers["x-cube-key"])) throw fail(401, "Not linked");
    if (request.method === "GET" && url.pathname === "/library") {
      const full = await inTurn(read);
      if (String(full.revision) === url.searchParams.get("known")) { response.writeHead(304); return response.end(); }
      return await send(200, forPhone(full));
    }
    if (request.method === "POST" && url.pathname === "/changes") {
      const body = await readBody(request), done = await inTurn(() => change(body));
      if (done.saved) say(`${done.saved} from the phone`);
      return await send(200, done);
    }
    throw fail(404, "Nothing here");
  } catch (error) {
    if (!error.status) console.error(error);
    if (!response.headersSent) await send(error.status || 500, { error: error.message });
  }
});

/* ---- This window ---- */
const addresses = () => Object.values(os.networkInterfaces()).flat().filter((a) => a.family === "IPv4" && !a.internal).map((a) => a.address);
const say = (text) => console.log(`  ${new Date().toTimeString().slice(0, 5)}  ${text}`);
function show() {
  console.log(`\n  CubeTracker sync\n\n  Code      ${code.slice(0, 3)} ${code.slice(3)}\n  Address   ${addresses().join("  ") || "no network"}\n  Phones    ${phones.map((p) => p.name).join(", ") || "none yet"}\n`);
}

/* The library's server is started if it is not running, the same way start.ps1 does. */
async function ready() {
  for (let i = 0; i < 40; i++) {
    try { await call("GET", "/api/status"); return; } catch {}
    if (i === 0) spawn(process.execPath, ["--experimental-sqlite", path.join(web, "server.mjs")], { cwd: web, detached: true, stdio: "ignore", windowsHide: true }).unref();
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
  throw new Error("CubeTracker did not start. Open it with Start CubeTracker.cmd and try again.");
}

try { await ready(); } catch (error) { console.error(error.message); process.exit(1); }
server.on("error", (error) => { console.error(error.code === "EADDRINUSE" ? "Sync is already open in another window." : error.message); process.exit(1); });
server.listen(port, "0.0.0.0", newCode);

/* The phone finds this computer by asking the whole network. */
const finder = dgram.createSocket({ type: "udp4", reuseAddr: true });
finder.on("message", (text, from) => { if (text.toString() === "CUBETRACKER?") finder.send(`CUBETRACKER ${port}`, from.port, from.address); });
finder.on("error", (error) => { console.error("The phone will need the address above:", error.message); finder.close(); });
finder.bind(port);

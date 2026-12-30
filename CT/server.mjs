import http from "node:http";
import { readFile, rename, mkdir, copyFile, open, stat, unlink } from "node:fs/promises";
import { createReadStream } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { randomUUID } from "node:crypto";
import { createRequire } from "node:module";
import { atomic, conflict, createStore, locate } from "./data-store.mjs";
import { cloudAddress, createCloud } from "./cloud-client.mjs";
import { Readable } from "node:stream";
const require = createRequire(import.meta.url),
  CT = require("./assets/core.js"),
  V = require("./assets/virtual.js"),
  BLIND = require("./assets/blind-core.js"),
  MARKS = require("./assets/marks.js");
const root = path.dirname(fileURLToPath(import.meta.url)),
  port = Number(process.env.CT_PORT || 4173),
  // Solves, CSVs, backups and videos. The app's own files stay in `root`.
  place = await locate(root),
  data = place.data,
  environmentSource = path.join(root, "assets", "environments.js"),
  videoRoot = path.join(data, "videos"),
  MAX_VIDEO_BYTES = 512 * 1024 * 1024,
  MAX_LIBRARY_BYTES = 256 * 1024 * 1024,
  // `capabilities` is also the version handshake the launcher uses: start.ps1
  // asks a running server for these and replaces the process when one it
  // requires is missing, which is how a Node process holding old code in memory
  // gets retired. Bump a key here whenever the server gains something the page
  // cannot get from a stale process — `environments` is the asset allowlist
  // that carries the current reflection-photograph allowlist (3 added
  // /assets/dropdown.js and /assets/slider.js; 4 added the reward files
  // rank-cards.css/js and reward-fx.js; 5 added /assets/scrollbars.css;
  // 6 adds the keyboard playground and reusable floating popover;
  // 7 adds the shared virtual category/timing schema used by page and saver;
  // 8 adds the optional reconstruction `orientation` the saver must validate;
  // 9 adds the Blind screen's files and its saved lettering schemes;
  // 10 adds the emblem manifest and the lighting-file worker;
  // 11 adds the rank pictures in /assets/ranks and the GPU stage of the rewards;
  // 12 splits the maths of Insights into its own file).
  // `patch` is PATCH /api/library, which saves a change without the whole library.
  capabilities = { video: 1, environments: 15, surfaces: 2, environmentTuning: 2, patch: 1, database: 1, backup: 1 },
  // `database` is where the solves are; CSVs, backups and videos stay in `path`.
  location = { path: data, database: place.database },
  store = createStore(place, { exportCSV: CT.exportCSV });
let queue = Promise.resolve();
const TUNING_LIMITS = {
  exposure: [.3, 1.6],
  hemi: [0, 2.5],
  key: [0, 4],
  rim: [0, 3],
  fill: [0, 3],
  env: [0, 2.5],
  gloss: [0, 1],
  glossRough: [.03, .5],
};
async function readJsonBody(req, maximum = 16384) {
  let bytes = 0;
  const chunks = [];
  for await (const chunk of req) {
    bytes += chunk.length;
    if (bytes > maximum)
      throw Object.assign(new Error("Request is too large."), { status: 413 });
    chunks.push(chunk);
  }
  return JSON.parse(Buffer.concat(chunks).toString());
}
async function saveEnvironmentTuning(body) {
  const environment = String(body?.environment || ""),
    model = String(body?.model || ""),
    values = body?.values;
  if (!/^[A-Za-z][A-Za-z0-9_-]{0,39}$/.test(environment) ||
      !["tiles", "stickers", "speedcube", "uv", "og"].includes(model) ||
      !values || typeof values !== "object" || Array.isArray(values))
    throw new Error("Invalid environment tuning.");
  const clean = {};
  if (Object.keys(values).length !== Object.keys(TUNING_LIMITS).length)
    throw new Error("Every lighting value is required.");
  for (const [key, [min, max]] of Object.entries(TUNING_LIMITS)) {
    const value = Number(values[key]);
    if (!Number.isFinite(value) || value < min || value > max)
      throw new Error(`Invalid ${key} value.`);
    clean[key] = Math.round(value * 10000) / 10000;
  }
  const source = await readFile(environmentSource, "utf8"),
    marker = /\/\* cube-tuning:start \*\/\s*([\s\S]*?)\s*\/\* cube-tuning:end \*\//,
    match = source.match(marker);
  if (!match) throw new Error("The environment tuning block is missing.");
  if (!new RegExp(`\\n\\s{2}${environment}:\\s*\\{`).test(source))
    throw new Error("Unknown environment.");
  const tuning = JSON.parse(match[1]);
  tuning[environment] ||= {};
  tuning[environment][model] = clean;
  const replacement = `/* cube-tuning:start */ ${JSON.stringify(tuning, null, 2)} /* cube-tuning:end */`,
    updated = source.replace(marker, replacement);
  await mkdir(path.join(root, "backups"), { recursive: true });
  await copyFile(environmentSource, path.join(root, "backups", "environments.js.bak"));
  await atomic(environmentSource, updated);
  return { saved: true, environment, model, values: clean };
}
const send = (res, status, data) => {
  res.writeHead(status, {
    "Content-Type": "application/json",
    "Cache-Control": "no-store",
  });
  res.end(JSON.stringify(data));
};
function trustedOrigin(req) {
  return (
    !req.headers.origin ||
    [`http://127.0.0.1:${port}`, `http://localhost:${port}`].includes(req.headers.origin)
  );
}
function videoId(pathname) {
  const match = pathname.match(/^\/api\/videos\/([\w-]{1,80})$/);
  return match?.[1] || "";
}
async function findVideo(id) {
  for (const extension of [".webm", ".mp4"]) {
    const file = path.join(videoRoot, id + extension);
    try {
      return {
        file,
        extension,
        mimeType: extension === ".mp4" ? "video/mp4" : "video/webm",
        info: await stat(file),
      };
    } catch (error) {
      if (error.code !== "ENOENT") throw error;
    }
  }
  return null;
}
async function writeVideo(req, id) {
  const mimeType = String(req.headers["content-type"] || "").split(";", 1)[0].toLowerCase();
  if (!['video/webm', 'video/mp4'].includes(mimeType))
    throw Object.assign(new Error("WebM or MP4 video required."), { status: 415 });
  const declared = Number(req.headers["content-length"] || 0);
  if (declared > MAX_VIDEO_BYTES)
    throw Object.assign(new Error("Video exceeds 512 MB."), { status: 413 });
  const extension = mimeType === "video/mp4" ? ".mp4" : ".webm",
    target = path.join(videoRoot, id + extension),
    temporary = target + "." + randomUUID() + ".tmp";
  await mkdir(videoRoot, { recursive: true });
  const handle = await open(temporary, "wx");
  let bytes = 0;
  try {
    for await (const chunk of req) {
      bytes += chunk.length;
      if (bytes > MAX_VIDEO_BYTES)
        throw Object.assign(new Error("Video exceeds 512 MB."), { status: 413 });
      await handle.write(chunk);
    }
  } catch (error) {
    await handle.close().catch(() => {});
    await unlink(temporary).catch(() => {});
    throw error;
  }
  await handle.close();
  if (!bytes) {
    await unlink(temporary).catch(() => {});
    throw new Error("The video is empty.");
  }
  try {
    await rename(temporary, target);
  } catch (error) {
    if (!["EEXIST", "EPERM"].includes(error.code)) throw error;
    await unlink(target).catch(() => {});
    await rename(temporary, target);
  }
  const other = path.join(videoRoot, id + (extension === ".mp4" ? ".webm" : ".mp4"));
  await unlink(other).catch((error) => {
    if (error.code !== "ENOENT") throw error;
  });
  return { size: bytes, mimeType };
}
async function deleteVideo(id) {
  let found = false;
  for (const extension of [".webm", ".mp4"]) {
    try {
      await unlink(path.join(videoRoot, id + extension));
      found = true;
    } catch (error) {
      if (error.code !== "ENOENT") throw error;
    }
  }
  return found;
}
function serveVideo(req, res, video) {
  const size = video.info.size,
    range = req.headers.range;
  let start = 0,
    end = size - 1,
    status = 200;
  if (range) {
    const match = range.match(/^bytes=(\d*)-(\d*)$/);
    if (!match || (!match[1] && !match[2])) {
      res.writeHead(416, { "Content-Range": `bytes */${size}` });
      res.end();
      return;
    }
    if (!match[1]) start = Math.max(0, size - Number(match[2]));
    else start = Number(match[1]);
    if (match[2]) end = Number(match[2]);
    end = Math.min(end, size - 1);
    if (!Number.isSafeInteger(start) || !Number.isSafeInteger(end) || start < 0 || start > end || start >= size) {
      res.writeHead(416, { "Content-Range": `bytes */${size}` });
      res.end();
      return;
    }
    status = 206;
  }
  const headers = {
    "Content-Type": video.mimeType,
    "Content-Length": end - start + 1,
    "Accept-Ranges": "bytes",
    "Cache-Control": "private, no-cache",
    "X-Content-Type-Options": "nosniff",
  };
  if (status === 206) headers["Content-Range"] = `bytes ${start}-${end}/${size}`;
  res.writeHead(status, headers);
  if (req.method === "HEAD") res.end();
  else {
    const stream = createReadStream(video.file, { start, end });
    stream.on("error", () => res.destroy());
    stream.pipe(res);
  }
}
// Trainer sets live only in the manifest: they are algorithms, not solves, so
// nothing about them belongs in a category CSV. null means the app has never
// initialised them and should offer the preloaded sets; [] means the user has
// none and wants none.
const text = (value, limit) =>
  typeof value === "string" && value.trim() && value.length <= limit;
function readAlgSets(value, fallback) {
  if (value === undefined) return fallback ?? null;
  if (value === null) return null;
  if (!Array.isArray(value) || value.length > 100)
    throw new Error("Invalid alg sets.");
  return value.map((set) => {
    if (
      !text(set.id, 80) ||
      !/^[\w-]{1,80}$/.test(set.id) ||
      !text(set.name, 80) ||
      !Array.isArray(set.groups) ||
      set.groups.length > 100 ||
      !Array.isArray(set.cases) ||
      set.cases.length > 2000
    )
      throw new Error("Invalid alg set.");
    return {
      id: set.id,
      name: set.name.trim(),
      builtin: text(set.builtin, 40) ? set.builtin : null,
      groups: set.groups.map((group) => {
        if (!text(group.id, 80) || !text(group.name, 80))
          throw new Error("Invalid alg group.");
        return { id: group.id, name: group.name.trim() };
      }),
      cases: set.cases.map((entry) => {
        if (
          !text(entry.id, 80) ||
          !text(entry.name, 60) ||
          (entry.groupId != null && !text(entry.groupId, 80)) ||
          !Array.isArray(entry.algs) ||
          !entry.algs.length ||
          entry.algs.length > 40
        )
          throw new Error("Invalid case.");
        const stats = entry.stats || {};
        for (const key of ["attempts", "best", "total", "last"])
          if (stats[key] != null && !Number.isFinite(stats[key]))
            throw new Error("Invalid case stats.");
        return {
          id: entry.id,
          name: entry.name.trim(),
          groupId: entry.groupId ?? null,
          favoriteId: text(entry.favoriteId, 80) ? entry.favoriteId : null,
          algs: entry.algs.map((alg) => {
            if (!text(alg.id, 80) || !text(alg.moves, 600))
              throw new Error("Invalid algorithm.");
            return { id: alg.id, moves: alg.moves.trim() };
          }),
          stats: {
            attempts: stats.attempts || 0,
            best: stats.best ?? null,
            total: stats.total || 0,
            last: stats.last ?? null,
            lastDate: text(stats.lastDate, 40) ? stats.lastDate : null,
          },
        };
      }),
    };
  });
}
// Lettering schemes from the Blind screen: a name, a method and one character per
// lettered sticker. Anything malformed rejects the save rather than being dropped.
function readBlindSchemes(value, previous) {
  if (value === undefined) return previous ?? null;
  if (value === null) return null;
  if (!Array.isArray(value) || value.length > 50) throw new Error("Invalid lettering schemes.");
  const text = (v, max) => typeof v === "string" && v.trim() && v.length <= max;
  return value.map((scheme) => {
    if (!text(scheme?.id, 80) || !text(scheme.name, 60) || !BLIND.METHODS[scheme.method] || typeof scheme.letters !== "object" || !scheme.letters)
      throw new Error("Invalid lettering scheme.");
    const letters = {};
    for (const id of BLIND.LETTERED) {
      const letter = scheme.letters[id];
      if (typeof letter !== "string" || letter.length > 1) throw new Error("Invalid lettering scheme.");
      letters[id] = letter;
    }
    return { id: scheme.id, name: scheme.name.trim(), method: scheme.method, letters, ...(text(scheme.builtin, 40) ? { builtin: scheme.builtin } : {}) };
  });
}
/* Throws unless `s` can be stored in a category of this type. `saved` is its stored version, if any. */
function validateSolve(s, type, saved) {
  if (
    typeof s.id !== "string" ||
    !Number.isFinite(s.rawMs) ||
    s.rawMs < 0 ||
    s.rawMs > 86400000 ||
    !["", "+2", "DNF"].includes(s.penalty) ||
    typeof s.scramble !== "string" ||
    s.scramble.length > 10000 ||
    (s.date !== null &&
      (typeof s.date !== "string" || !Number.isFinite(Date.parse(s.date))))
  )
    throw new Error("Invalid solve.");
  if (
    s.video != null &&
    (typeof s.video !== "object" ||
      !["video/webm", "video/mp4"].includes(s.video.mimeType) ||
      !Number.isFinite(s.video.size) ||
      s.video.size <= 0 ||
      s.video.size > MAX_VIDEO_BYTES ||
      !Number.isFinite(s.video.width) ||
      s.video.width < 1 ||
      s.video.width > 7680 ||
      !Number.isFinite(s.video.height) ||
      s.video.height < 1 ||
      s.video.height > 4320 ||
      !Number.isFinite(s.video.fps) ||
      s.video.fps < 1 ||
      s.video.fps > 240)
  )
    throw new Error("Invalid solve video.");
  if (s.source != null && !["physical", "virtual"].includes(s.source)) throw new Error("Invalid solve source.");
  if (s.source && s.source !== type) throw new Error("Solve source does not match its category.");
  if (type === "virtual" && !saved && s.source !== "virtual") throw new Error("Virtual solves require an explicit source.");
  if (s.reconstruction != null && type !== "virtual") throw new Error("Reconstruction requires a virtual category.");
  if (!saved || saved.scramble !== s.scramble || saved.rawMs !== s.rawMs || JSON.stringify(saved.reconstruction) !== JSON.stringify(s.reconstruction)) V.validateReconstruction(s);
}
/* PATCH operations, checked against the stored library (see applyOps in data-store.mjs). */
function checkOps(library, ops) {
  if (!Array.isArray(ops) || !ops.length || ops.length > 500) throw new Error("Invalid changes.");
  return ops.map((change) => {
    if (change?.op === "algSets") return { op: "algSets", value: readAlgSets(change.value, library.algSets) };
    if (change?.op === "blindSchemes") return { op: "blindSchemes", value: readBlindSchemes(change.value, library.blindSchemes) };
    const category = [...library.categories, ...(library.archivedCategories || [])].find((c) => c.id === change?.category);
    if (!category) throw conflict();
    if (change.op === "remove" && typeof change.id === "string") return { op: "remove", category: category.id, id: change.id };
    if (change.op !== "put" || !change.solve || typeof change.solve !== "object") throw new Error("Invalid changes.");
    validateSolve(change.solve, V.typeOf(category), category.solves.findLast((s) => s.id === change.solve.id));
    return { op: "put", category: category.id, solve: change.solve, ...(Number.isInteger(change.index) ? { index: change.index } : {}) };
  });
}
const csvName = (id, name) => `${name.normalize("NFKD").replace(/[^a-zA-Z0-9-]+/g, "-").replace(/^-|-$/g, "").slice(0, 45) || "category"}-${id.slice(0, 8)}.csv`;
/* The next library after a full save, or an error if anything in it is not valid. */
function nextLibrary(previous, body) {
  if (body.revision !== previous.revision) throw conflict();
  if (!Array.isArray(body.categories) || body.categories.length > 200)
    throw new Error("Invalid categories.");
  const algSets = readAlgSets(body.algSets, previous.algSets);
  const blindSchemes = readBlindSchemes(body.blindSchemes, previous.blindSchemes);
  const archives = body.archivedCategories ?? previous.archivedCategories ?? [];
  if (!Array.isArray(archives) || archives.length > 200) throw new Error("Invalid category archive.");
  const ids = new Set(), categories = [], oldCategories = [...previous.categories, ...(previous.archivedCategories || [])];
  if (body.categories.filter(c => V.isVirtual(c) && c.puzzle === "3x3").length > 1) throw new Error("Only one 3x3 virtual category is supported.");
  for (const c of [...body.categories, ...archives]) {
    if (
      typeof c.id !== "string" ||
      !/^[\w-]{1,80}$/.test(c.id) ||
      ids.has(c.id) ||
      typeof c.name !== "string" ||
      !c.name.trim() ||
      c.name.length > 80 ||
      !Array.isArray(c.solves) ||
      c.solves.length > 200000
    )
      throw new Error("Invalid category.");
    ids.add(c.id);
    const oldCategory = oldCategories.find(x => x.id === c.id), type = c.type || oldCategory?.type || "physical";
    const oldSolves = new Map(oldCategory?.solves.map(s => [s.id, s]));
    if (!Object.hasOwn(V.TYPES, type) || (type === "virtual" && c.puzzle !== "3x3")) throw new Error("Invalid category type.");
    if (oldCategory && V.typeOf(oldCategory) !== type) throw new Error("A category type cannot be changed.");
    for (const s of c.solves) validateSolve(s, type, oldSolves.get(s.id));
    const old = oldCategories.find((x) => x.id === c.id);
    if (new Set(c.solves.map((s) => s.id)).size !== c.solves.length) throw new Error("Two solves share an id.");
    const file = old?.file || csvName(c.id, c.name);
    if (path.basename(file) !== file || !file.endsWith(".csv"))
      throw new Error("Invalid filename.");
    categories.push({ id: c.id, name: c.name.trim(), file, type, ...(c.puzzle ? {puzzle:c.puzzle} : {}), ...(c.device ? {device:"phone"} : {}), solves: c.solves });
  }
  const archivedCategories = categories.splice(body.categories.length);
  if (archivedCategories.some(c => !V.isVirtual(c))) throw new Error("Only virtual histories use the category archive.");
  return {
    version: 1,
    revision: previous.revision + 1,
    categories,
    algSets,
    blindSchemes,
    categoryTypesVersion: body.categoryTypesVersion || previous.categoryTypesVersion || 0,
    archivedCategories,
  };
}
/* The cloud, when there is one (cloud-client.mjs). The page may ask for these by name and for nothing else. */
const cloudUrl = await cloudAddress(root), CLOUD_ACTIONS = ["account", "sync", "code", "verify", "leave", "device", "email", "emailVerify", "deleteCode", "deleteAccount"];
const cloud = cloudUrl && createCloud({ url: cloudUrl, store, folder: path.dirname(place.database), findVideo,
  check: { solve: (solve, kind) => validateSolve(solve, kind), doc: (key, value) => (key === "algSets" ? readAlgSets : readBlindSchemes)(value, null), fileName: csvName } });
const server = http.createServer(async (req, res) => {
  try {
    if (
      ![`127.0.0.1:${port}`, `localhost:${port}`].includes(req.headers.host)
    ) {
      send(res, 403, { error: "Local access only." });
      return;
    }
    const url = new URL(req.url, `http://127.0.0.1:${port}`);
    const requestedVideoId = videoId(url.pathname);
    if (requestedVideoId) {
      if (["PUT", "DELETE"].includes(req.method) && !trustedOrigin(req)) {
        send(res, 403, { error: "Untrusted origin." });
        return;
      }
      if (req.method === "PUT") {
        send(res, 200, await writeVideo(req, requestedVideoId));
        return;
      }
      if (req.method === "DELETE") {
        const removed = await deleteVideo(requestedVideoId);
        send(res, removed ? 200 : 404, removed ? { removed: true } : { error: "Video not found." });
        return;
      }
      if (["GET", "HEAD"].includes(req.method)) {
        const video = await findVideo(requestedVideoId), away = !video && cloud && await cloud.video(requestedVideoId, req.headers.range);
        if (away) {
          res.writeHead(away.status, Object.fromEntries([...away.headers].filter(([name]) => /^(content-(type|length|range)|accept-ranges|cache-control)$/.test(name))));
          if (req.method === "HEAD") { await away.body?.cancel(); res.end(); } else Readable.fromWeb(away.body).on("error", () => res.destroy()).pipe(res);
          return;
        }
        if (!video) send(res, 404, { error: "Video not found." });
        else serveVideo(req, res, video);
        return;
      }
      send(res, 405, { error: "Method not allowed." });
      return;
    }
    if (url.pathname === "/api/library") {
      if (req.method === "GET") {
        send(res, 200, { ...(await store.read()), capabilities, location });
        return;
      }
      if (req.method === "PUT") {
        if (!trustedOrigin(req)) {
          send(res, 403, { error: "Untrusted origin." });
          return;
        }
        if (!req.headers["content-type"]?.startsWith("application/json")) {
          send(res, 415, { error: "JSON required." });
          return;
        }
        let bytes = 0,
          chunks = [];
        for await (const chunk of req) {
          bytes += chunk.length;
          if (bytes > MAX_LIBRARY_BYTES) {
            send(res, 413, { error: "The library is too large to save at once." });
            return;
          }
          chunks.push(chunk);
        }
        const body = JSON.parse(Buffer.concat(chunks).toString());
        const saved = await store.replace((previous) => nextLibrary(previous, body));
        // The page already has what it just sent; it only needs the revision and the file names.
        const minimal = /return=minimal/.test(req.headers.prefer || "");
        send(res, 200, minimal
          ? { revision: saved.revision, categories: saved.categories.map(({ id, file }) => ({ id, file })) }
          : { ...saved, capabilities });
        return;
      }
      if (req.method === "PATCH") {
        if (!trustedOrigin(req)) {
          send(res, 403, { error: "Untrusted origin." });
          return;
        }
        if (!req.headers["content-type"]?.startsWith("application/json")) {
          send(res, 415, { error: "JSON required." });
          return;
        }
        const body = await readJsonBody(req, 16 * 1024 * 1024);
        send(res, 200, { revision: await store.append(body.revision, body.ops, checkOps) });
        return;
      }
      send(res, 405, { error: "Method not allowed." });
      return;
    }
    if (url.pathname.startsWith("/api/cloud")) {
      const action = url.pathname.slice("/api/cloud/".length);
      if (url.pathname === "/api/cloud" && req.method === "GET") { send(res, 200, cloud ? await cloud.status() : { available: false }); return; }
      if (!cloud || req.method !== "POST" || !CLOUD_ACTIONS.includes(action)) { send(res, 404, { error: "Not found." }); return; }
      if (!trustedOrigin(req) || !req.headers["content-type"]?.startsWith("application/json")) { send(res, 403, { error: "Untrusted origin." }); return; }
      try { send(res, 200, await cloud[action](await readJsonBody(req))); }
      catch (error) { if (!error.code) throw error; send(res, error.status || 400, { error: error.message, code: error.code, ...(error.more?.left != null ? { left: error.more.left } : {}), ...(error.more?.wait ? { wait: error.more.wait } : {}) }); }
      return;
    }
    // The launcher's handshake: which version is running, without sending the library.
    if (url.pathname === "/api/status" && req.method === "GET") {
      send(res, 200, { version: 1, capabilities });
      return;
    }
    // Leaves a copy in the backups folder. The page asks for it before it restores another library.
    if (url.pathname === "/api/backup" && req.method === "POST") {
      if (!trustedOrigin(req)) { send(res, 403, { error: "Untrusted origin." }); return; }
      send(res, 200, { name: await store.keep("before-restore") });
      return;
    }
    // Folds recent changes into the CSVs. The launcher asks for it before stopping the server.
    if (url.pathname === "/api/flush" && req.method === "POST") {
      if (!trustedOrigin(req)) {
        send(res, 403, { error: "Untrusted origin." });
        return;
      }
      send(res, 200, { revision: await store.compact() });
      return;
    }
    if (url.pathname === "/api/environment-tuning") {
      if (req.method !== "PUT") {
        send(res, 405, { error: "Method not allowed." });
        return;
      }
      if (!trustedOrigin(req)) {
        send(res, 403, { error: "Untrusted origin." });
        return;
      }
      if (!req.headers["content-type"]?.startsWith("application/json")) {
        send(res, 415, { error: "JSON required." });
        return;
      }
      const body = await readJsonBody(req),
        job = queue.then(() => saveEnvironmentTuning(body));
      queue = job.catch(() => {});
      send(res, 200, await job);
      return;
    }
    if (!["GET", "HEAD"].includes(req.method)) {
      send(res, 405, { error: "Method not allowed." });
      return;
    }
    const requested = url.pathname === "/" ? "/CTU.html" : url.pathname;
    const isInspectionCue = /^\/assets\/audio\/inspection-(?:eight|twelve)-(?:0[1-9]|10)\.mp3$/.test(requested);
    // Environments used to be listed here one file at a time, so adding an HDR
    // meant editing the server and restarting it. The pattern is as tight as the
    // list was: a single path segment directly under /assets, letters, digits,
    // dashes and underscores only, ending in .hdr. No dot and no separator can
    // appear in the name, so there is nothing for a traversal to climb with, and
    // a file that is not on disk still 404s from readFile. Dropping an HDR into
    // assets/ now serves it.
    const isEnvironmentMap = /^\/assets\/[A-Za-z0-9_-]+\.hdr$/.test(requested);
    // The wear maps get the same treatment for the same reason, and they need
    // it more: they were never listed at all, so every one of them 404'd, the
    // texture loader took its own unavailable path, and the Surface wear toggle
    // silently did nothing in the app while looking correct in every test that
    // serves the folder directly. One segment under /assets/wear, no dot and no
    // separator in the name, so there is nothing for a traversal to climb with.
    const isWearMap = /^\/assets\/wear\/[A-Za-z0-9_-]+\.png$/.test(requested);
    // Rank pictures: same rule, one folder, one extension.
    const isRankPicture = /^\/assets\/ranks\/[a-z-]+\.webp$/.test(requested);
    if (
      ![
        "/CTU.html",
        "/assets/core.js",
        "/assets/virtual.js",
        "/assets/timer-effects.js",
        "/assets/timer-styles.js",
        "/assets/rank-cards.js",
        "/assets/reward-fx.js",
        "/assets/reward-stage.js",
        "/assets/intro.js",
        "/assets/reward-ranks.js",
        "/assets/rank-cards.css",
        "/assets/popover.js",
        "/assets/cube-play.js",
        "/assets/cube-play.css",
        "/assets/library.js",
        "/assets/backup.js",
        "/assets/video-export.js",
        "/assets/library-ops.js",
        "/assets/account.js",
        "/assets/account.css",
        "/assets/library.css",
        "/assets/insights-model.js",
        "/assets/insights.js",
        "/assets/insights.css",
        "/assets/scrollbars.css",
        "/assets/motion.css",
        "/assets/look.css",
        "/assets/trainer.js",
        "/assets/blind-core.js",
        "/assets/blind.js",
        "/assets/blind.css",
        "/assets/app.js",
        "/assets/dropdown.js",
        "/assets/slider.js",
        "/assets/cube-realistic.js",
        "/assets/even-cubes.js",
        "/assets/piece-mould.js",
        "/assets/environments.js",
        "/assets/marks.js",
        "/assets/hdr-worker.js",
        "/assets/plastic_0010_2k_9akcRm/plastic_0010_normal_opengl_2k.png",
        "/assets/plastic_0010_2k_9akcRm/plastic_0010_roughness_2k.jpg",
        "/assets/plastic_0010_2k_9akcRm/plastic_0010_color_2k.jpg",
        "/assets/style.css",
        "/assets/loading-cube/animation.css",
        "/assets/loading-cube/frames.png",
        "/assets/scramble-worker.js",
        "/assets/scramble-2x2.js",
        "/assets/vendor/cube.js",
        "/assets/vendor/threephase.js",
        "/assets/vendor/solve.js",
         "/assets/vendor/three.module.js",
         "/assets/vendor/RoundedBoxGeometry.js",
         "/assets/vendor/rgbe-loader.js",
         "/assets/vendor/inter.woff2",
         "/assets/vendor/jetbrains-mono.woff2",
      ].includes(requested) && !isInspectionCue && !isEnvironmentMap && !isWearMap && !isRankPicture && !MARKS.files().includes(requested.replace("/assets/", ""))
    ) {
      send(res, 404, { error: "Not found." });
      return;
    }
    const file = path.join(root, requested), info = await stat(file);
    // Unchanged files answer 304, so a launch only transfers what is new.
    const etag = `"${info.size.toString(36)}-${Math.round(info.mtimeMs).toString(36)}"`;
    const headers = {
      "Cache-Control": "no-cache",
      ETag: etag,
      "X-Content-Type-Options": "nosniff",
      "Referrer-Policy": "no-referrer",
    };
    if (req.headers["if-none-match"] === etag) {
      res.writeHead(304, headers);
      res.end();
      return;
    }
    const extension = path.extname(requested), contentType = {
      ".html": "text/html; charset=utf-8",
      ".js": "text/javascript; charset=utf-8",
      ".css": "text/css; charset=utf-8",
      ".woff2": "font/woff2",
       ".mp3": "audio/mpeg",
       ".png": "image/png",
       ".jpg": "image/jpeg",
       ".webp": "image/webp",
       ".hdr": "application/octet-stream",
    }[extension];
    res.writeHead(200, { ...headers, "Content-Type": contentType });
    res.end(req.method === "HEAD" ? undefined : await readFile(file));
  } catch (e) {
    if (res.headersSent) res.destroy();
    else send(res, e.status || (e.code === "ENOENT" ? 404 : 400), { error: e.code === "ENOENT" ? "Not found." : e.message });
  }
});
server.listen(port, "127.0.0.1", () =>
  console.log(
    `QBo is ready at http://127.0.0.1:${port}\nCSV files are saved in ${data}\nClose this process to stop the server.`,
  ),
);
// Changes left over from the last run go into the CSVs once the page has loaded.
setTimeout(() => store.compact().catch((e) => console.error("Could not update the CSV files:", e.message)), 15000).unref();
for (const signal of ["SIGINT", "SIGTERM"])
  process.on(signal, () => store.compact().catch(() => {}).finally(() => process.exit(0)));
server.on("error", (e) => {
  console.error(
    e.code === "EADDRINUSE"
      ? `Port ${port} is already in use. QBo may already be running.`
      : e,
  );
  process.exitCode = 1;
});

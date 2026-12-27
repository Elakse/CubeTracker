/* Where the library lives on disk and how it is saved.

   .cubetracker.json      the whole library as of the last full write (the snapshot)
   .cubetracker.journal   one line per change since then: { revision, ops }

   Recording a solve appends one short line instead of rewriting a file of many megabytes.
   The journal is folded into the snapshot and the category CSVs a little later (compact),
   when the server starts, and when it is asked to stop. Reading always replays the journal
   over the snapshot, so a crash between the two loses nothing. */
import { readFile, writeFile, rename, mkdir, copyFile, open, stat, unlink, truncate } from "node:fs/promises";
import path from "node:path";
import { randomUUID } from "node:crypto";

export const MANIFEST = ".cubetracker.json";
export const JOURNAL = ".cubetracker.journal";
export const LOCATION = "data-location.json";
const QUIET_MS = 2 * 60 * 1000, LATEST_MS = 10 * 60 * 1000;

/* The app folder by default; CT_DATA or data-location.json (written by tools/move-data.mjs) can move it. */
export async function dataFolder(appFolder) {
  if (process.env.CT_DATA) return path.resolve(process.env.CT_DATA);
  try {
    const saved = JSON.parse(await readFile(path.join(appFolder, LOCATION), "utf8"));
    if (typeof saved.path !== "string" || !path.isAbsolute(saved.path)) throw new Error(`${LOCATION} has no valid path.`);
    await stat(saved.path);   // a missing folder must stop the app, not start an empty library
    return saved.path;
  } catch (error) {
    if (error.code === "ENOENT" && String(error.path || "").endsWith(LOCATION)) return appFolder;
    throw new Error(`The data folder could not be opened: ${error.message}`);
  }
}

/* OneDrive and antivirus hold files for a moment on Windows; a short retry gets past it. */
async function replaceFile(from, to) {
  for (let attempt = 0; ; attempt++) {
    try { return await rename(from, to); }
    catch (error) {
      if (attempt >= 6 || !["EPERM", "EACCES", "EBUSY"].includes(error.code)) throw error;
      await new Promise((resolve) => setTimeout(resolve, 40 * 2 ** attempt));
    }
  }
}
export async function atomic(file, data) {
  const temporary = `${file}.${randomUUID()}.tmp`;
  try {
    await writeFile(temporary, data, "utf8");
    await replaceFile(temporary, file);
  } catch (error) {
    await unlink(temporary).catch(() => {});
    throw error;
  }
}

const allCategories = (library) => [...library.categories, ...(library.archivedCategories || [])];

/* Applies validated operations in place. The page and the server agree on these four:
   { op: "put", category, solve, index? }   add a solve, or replace the one with that id
   { op: "remove", category, id }
   { op: "algSets", value }  { op: "blindSchemes", value } */
export function applyOps(library, ops) {
  for (const change of ops) {
    if (change.op === "algSets" || change.op === "blindSchemes") { library[change.op] = change.value; continue; }
    const category = allCategories(library).find((entry) => entry.id === change.category);
    if (!category) throw new Error("That category is not saved yet.");
    const id = change.op === "put" ? change.solve.id : change.id;
    // Recent solves change most, so look from the end.
    const at = category.solves.findLastIndex((solve) => solve.id === id);
    if (change.op === "remove") { if (at >= 0) category.solves.splice(at, 1); }
    else if (at >= 0) category.solves[at] = change.solve;
    else if (Number.isInteger(change.index)) category.solves.splice(Math.max(0, Math.min(category.solves.length, change.index)), 0, change.solve);
    else category.solves.push(change.solve);
  }
  return library;
}

/* `exportCSV(solves)` turns a category into its CSV text. */
export function createStore(folder, { exportCSV }) {
  const manifest = path.join(folder, MANIFEST), journal = path.join(folder, JOURNAL), backups = path.join(folder, "backups");
  let library = null, seen = "", damaged = false, pending = 0, firstPending = 0, timer = 0, lock = Promise.resolve();
  const exclusive = (job) => { const run = lock.then(job); lock = run.catch(() => {}); return run; };
  const stamp = async () => {
    const part = async (file) => { try { const info = await stat(file); return `${info.mtimeMs}:${info.size}`; } catch (error) { if (error.code !== "ENOENT") throw error; return "-"; } };
    return `${await part(manifest)}|${await part(journal)}`;
  };

  async function read() {
    let loaded;
    try { loaded = JSON.parse(await readFile(manifest, "utf8")); }
    catch (error) {
      if (error.code !== "ENOENT") throw error;
      loaded = { version: 1, revision: 0, categories: [], algSets: null };
    }
    pending = 0; damaged = false;
    let lines = [];
    try { lines = (await readFile(journal, "utf8")).split("\n"); } catch (error) { if (error.code !== "ENOENT") throw error; }
    for (const line of lines) {
      if (!line.trim()) continue;
      let entry;
      try { entry = JSON.parse(line); } catch { damaged = true; break; }   // a line cut short by a crash was never acknowledged
      if (entry.revision <= loaded.revision) continue;     // already in the snapshot
      if (entry.revision !== loaded.revision + 1) { damaged = true; break; }
      applyOps(loaded, entry.ops);
      loaded.revision = entry.revision;
      pending++;
    }
    return loaded;
  }
  /* Kept in memory, and read again only if the files changed behind our back. */
  async function current() {
    const now = await stamp();
    if (!library || now !== seen) { library = await read(); seen = await stamp(); }
    return library;
  }
  async function writeSnapshot(next) {
    await mkdir(backups, { recursive: true });
    for (const category of next.categories) {
      const file = path.join(folder, category.file), csv = exportCSV(category.solves);
      let old = null;
      try { old = await readFile(file, "utf8"); } catch (error) { if (error.code !== "ENOENT") throw error; }
      if (old === csv) continue;
      if (old != null) await copyFile(file, path.join(backups, category.file + ".bak"));
      await atomic(file, csv);
    }
    await atomic(manifest, JSON.stringify(next));
    // Lines at or below the snapshot's revision are skipped on read, so stopping here is safe too.
    try { await truncate(journal, 0); } catch (error) { if (error.code !== "ENOENT") throw error; }
    library = next; pending = 0; damaged = false; firstPending = 0; seen = await stamp();
    clearTimeout(timer);
  }
  function scheduleCompact() {
    firstPending ||= Date.now();
    clearTimeout(timer);
    timer = setTimeout(() => compact().catch((error) => console.error("Could not update the CSV files:", error.message)),
      Math.max(0, Math.min(QUIET_MS, firstPending + LATEST_MS - Date.now())));
    timer.unref?.();
  }
  const compact = () => exclusive(async () => { const now = await current(); if (pending) await writeSnapshot(now); return now.revision; });

  return {
    folder, compact,
    read: () => exclusive(current),
    /* Whole library: `build(previous)` returns the next one, already validated. */
    replace: (build) => exclusive(async () => { const next = build(await current()); await writeSnapshot(next); return next; }),
    /* A few changes: `check(library, ops)` returns clean ops or throws. */
    append: (revision, ops, check) => exclusive(async () => {
      const now = await current();
      if (revision !== now.revision) throw conflict();
      // Never add a line after a broken one: it could not be read back.
      if (damaged) await writeSnapshot(now);
      const clean = check(now, ops), next = now.revision + 1;
      const handle = await open(journal, "a");
      try { await handle.write(JSON.stringify({ revision: next, ops: clean }) + "\n"); await handle.sync(); }
      catch (error) { library = null; throw error; }
      finally { await handle.close(); }
      applyOps(now, clean);
      now.revision = next; pending++; seen = await stamp();
      scheduleCompact();
      return next;
    }),
  };
}
export function conflict() {
  return Object.assign(new Error("Another window saved changes. Reload before saving to protect both copies."), { status: 409 });
}

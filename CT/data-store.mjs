/* Where the library lives on disk and how it is saved. No HTTP here.

   library.db                 the library: SQLite, the tables of docs/library-schema.md, shared with the phone and the cloud
   <category>.csv             a readable copy of each category, a few minutes behind while the app is open
   backups/library-<day>.qbo  the whole library, once a day (see `backUp`)

   A change is one transaction over the rows it touches. The library is also kept in memory, in the
   shape the page uses, so reading it costs nothing and every change is checked against it. */
import { readFile, writeFile, rename, mkdir, copyFile, readdir, stat, unlink } from "node:fs/promises";
import path from "node:path";
import os from "node:os";
import { randomUUID } from "node:crypto";
import { promisify } from "node:util";
import { gunzip, gzip } from "node:zlib";
import { isDeepStrictEqual } from "node:util";
import { createRequire } from "node:module";
import { DatabaseSync } from "./sqlite.mjs";
import { readLegacy } from "./legacy-store.mjs";

const { allCategories, applyOps } = createRequire(import.meta.url)("./assets/library-ops.js");
export const DATABASE = "library.db";
export const LOCATION = "data-location.json";
const SCHEMA = 1, STEP = 1 / 1024, KEEP_DAYS = 7, KEEP_MONTHS = 12;
const QUIET_MS = 2 * 60 * 1000, LATEST_MS = 10 * 60 * 1000;
const zip = promisify(gzip), unzip = promisify(gunzip);
const missing = (error) => { if (error.code !== "ENOENT") throw error; return null; };
export const isSynced = (folder) => /[\\/](OneDrive|Dropbox|Google Drive)/i.test(folder);

/* Where things are: { data, database }. `data` holds the CSVs, backups and videos: the app folder by
   default; CT_DATA or data-location.json (written by tools/move-data.mjs) can move it. The database
   must not sit in a folder that a sync program copies while it is being written, so from there it
   moves to the user's own application folder and the choice is remembered in data-location.json. */
export async function locate(appFolder) {
  if (process.env.CT_DATA) return { data: path.resolve(process.env.CT_DATA), database: path.join(path.resolve(process.env.CT_DATA), DATABASE) };
  const file = path.join(appFolder, LOCATION);
  let saved = {};
  try {
    const text = await readFile(file, "utf8").catch(missing);
    if (text != null) {
      saved = JSON.parse(text);
      for (const key of ["path", "database"]) if (saved[key] != null && (typeof saved[key] !== "string" || !path.isAbsolute(saved[key]))) throw new Error(`${LOCATION} has no valid ${key}.`);
      if (saved.path) await stat(saved.path);         // a missing folder must stop the app, not start an empty library
      if (saved.database) await stat(saved.database);
    }
  } catch (error) { throw new Error(`The data folder could not be opened: ${error.message}`); }
  const data = saved.path || appFolder;
  if (saved.database) return { data, database: saved.database };
  if (!isSynced(data)) return { data, database: path.join(data, DATABASE) };
  const home = path.join(process.env.LOCALAPPDATA || path.join(os.homedir(), ".local", "share"), "QBo");
  let database = path.join(home, DATABASE);
  if (await stat(database).catch(missing)) database = path.join(home, `library-${randomUUID().slice(0, 8)}.db`);   // another copy of the app owns that one
  return { data, database, remember: () => atomic(file, JSON.stringify({ ...saved, database }, null, 2) + "\n") };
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
    await writeFile(temporary, data);
    await replaceFile(temporary, file);
  } catch (error) {
    await unlink(temporary).catch(() => {});
    throw error;
  }
}

/* ---------- a solve as a row, and back ---------- */
const COLUMNS = new Set(["id", "rawMs", "penalty", "scramble", "date", "note", "video", "reconstruction"]);
export function toRow(solve) {
  const ms = solve.date == null ? null : Date.parse(solve.date), rest = {};
  for (const key of Object.keys(solve)) if (!COLUMNS.has(key) && solve[key] !== undefined) rest[key] = solve[key];
  if (solve.date === undefined) rest.date = null;                                             // it had no date field at all
  else if (ms != null && new Date(ms).toISOString() !== solve.date) rest.date = solve.date;   // written in another way
  return { rawMs: solve.rawMs, penalty: solve.penalty, scramble: solve.scramble, date: ms, note: solve.note ?? null,
    video: solve.video ? JSON.stringify(solve.video) : null, extra: Object.keys(rest).length ? JSON.stringify(rest) : null };
}
export function fromRow(row, moves) {
  const { date: written, ...rest } = row.extra ? JSON.parse(row.extra) : {};
  const solve = { id: row.id, rawMs: row.rawMs, penalty: row.penalty, scramble: row.scramble };
  if (written !== null) solve.date = written ?? (row.date == null ? null : new Date(row.date).toISOString());
  if (row.note != null) solve.note = row.note;
  if (row.video) solve.video = JSON.parse(row.video);
  Object.assign(solve, rest);
  if (moves) solve.reconstruction = JSON.parse(moves);
  return solve;
}

/* The tables. `seq` is a solve's place inside its category (its date in ms when it can be, so two devices
   agree on the order without talking). `rev` is the library revision that last touched a row here; 0 means
   the cloud already has it as it is, so whatever is above 0 is what it has not seen. */
const TABLES = `
  CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;
  CREATE TABLE IF NOT EXISTS categories(id TEXT PRIMARY KEY, name TEXT NOT NULL, pos INTEGER NOT NULL, kind TEXT NOT NULL, puzzle TEXT, file TEXT,
    archived INTEGER NOT NULL DEFAULT 0, device TEXT, updated INTEGER NOT NULL, rev INTEGER NOT NULL) WITHOUT ROWID;
  CREATE TABLE IF NOT EXISTS solves(id TEXT NOT NULL, category TEXT NOT NULL, seq REAL NOT NULL, rawMs INTEGER NOT NULL, penalty TEXT NOT NULL, scramble TEXT NOT NULL,
    date INTEGER, note TEXT, video TEXT, extra TEXT, updated INTEGER NOT NULL, rev INTEGER NOT NULL, PRIMARY KEY(category, id));
  CREATE INDEX IF NOT EXISTS solves_order ON solves(category, seq);
  CREATE INDEX IF NOT EXISTS solves_rev ON solves(rev);
  CREATE TABLE IF NOT EXISTS moves(category TEXT NOT NULL, solve TEXT NOT NULL, data TEXT NOT NULL, PRIMARY KEY(category, solve)) WITHOUT ROWID;
  CREATE TABLE IF NOT EXISTS docs(key TEXT PRIMARY KEY, json TEXT NOT NULL, updated INTEGER NOT NULL, rev INTEGER NOT NULL) WITHOUT ROWID;
  CREATE TABLE IF NOT EXISTS removed(type TEXT NOT NULL, id TEXT NOT NULL, category TEXT NOT NULL DEFAULT '', updated INTEGER NOT NULL, rev INTEGER NOT NULL, PRIMARY KEY(type, category, id)) WITHOUT ROWID;`;
const DOCS = ["algSets", "blindSchemes"];
const describe = ({ id, name, type, puzzle, file, device }, pos, archived) => ({ id, name, pos, kind: type || "physical", puzzle: puzzle ?? null, file: file ?? null, archived: archived ? 1 : 0, device: device ?? null });

/* The database itself: every method is one step inside whatever transaction is open. A row's `updated` only
   grows, whatever this computer's clock says: between two versions the later one has to win everywhere. */
function openDatabase(file) {
  const db = new DatabaseSync(file);
  db.exec("PRAGMA journal_mode = WAL; PRAGMA synchronous = FULL; PRAGMA busy_timeout = 4000;");
  const version = db.prepare("PRAGMA user_version").get().user_version;
  if (version > SCHEMA) { db.close(); throw new Error("This library was saved by a newer version of QBo. Update the app to open it."); }
  db.exec(TABLES); db.exec(`PRAGMA user_version = ${SCHEMA}`);
  const sql = {
    getMeta: db.prepare("SELECT value FROM meta WHERE key = ?"), setMeta: db.prepare("INSERT INTO meta VALUES(?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value"),
    putCategory: db.prepare("INSERT INTO categories(id, name, pos, kind, puzzle, file, archived, device, updated, rev) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(id) DO UPDATE SET name = excluded.name, pos = excluded.pos, kind = excluded.kind, puzzle = excluded.puzzle, file = excluded.file, archived = excluded.archived, device = excluded.device, updated = max(excluded.updated, categories.updated + 1), rev = excluded.rev"),
    dropCategory: db.prepare("DELETE FROM categories WHERE id = ?"), dropSolves: db.prepare("DELETE FROM solves WHERE category = ?"), dropAllMoves: db.prepare("DELETE FROM moves WHERE category = ?"),
    putSolve: db.prepare("INSERT INTO solves(id, category, seq, rawMs, penalty, scramble, date, note, video, extra, updated, rev) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(category, id) DO UPDATE SET seq = excluded.seq, rawMs = excluded.rawMs, penalty = excluded.penalty, scramble = excluded.scramble, date = excluded.date, note = excluded.note, video = excluded.video, extra = excluded.extra, updated = max(excluded.updated, solves.updated + 1), rev = excluded.rev"),
    dropSolve: db.prepare("DELETE FROM solves WHERE category = ? AND id = ?"), putMoves: db.prepare("INSERT INTO moves VALUES(?, ?, ?) ON CONFLICT(category, solve) DO UPDATE SET data = excluded.data"), dropMoves: db.prepare("DELETE FROM moves WHERE category = ? AND solve = ?"),
    putDoc: db.prepare("INSERT INTO docs VALUES(?, ?, ?, ?) ON CONFLICT(key) DO UPDATE SET json = excluded.json, updated = max(excluded.updated, docs.updated + 1), rev = excluded.rev"),
    mark: db.prepare("INSERT INTO removed VALUES(?, ?, ?, ?, ?) ON CONFLICT(type, category, id) DO UPDATE SET updated = excluded.updated, rev = excluded.rev"), unmark: db.prepare("DELETE FROM removed WHERE type = ? AND category = ? AND id = ?"),
  };
  const gone = db.prepare("SELECT updated FROM removed WHERE type = ? AND category = ? AND id = ?"), aged = db.prepare("SELECT updated FROM solves WHERE category = ? AND id = ?"), agedCategory = db.prepare("SELECT updated FROM categories WHERE id = ?");
  return {
    db, sql,
    meta: (key) => sql.getMeta.get(key)?.value, setMeta: (key, value) => sql.setMeta.run(key, String(value)),
    transaction(job) { db.exec("BEGIN IMMEDIATE"); try { const result = job(); db.exec("COMMIT"); return result; } catch (error) { db.exec("ROLLBACK"); throw error; } },
    /* The time to write over a removal, or to remove what is there. */
    after: (type, category, id, updated) => Math.max(updated, (gone.get(type, category, id)?.updated ?? -1) + 1),
    putCategory(row, updated, rev) { sql.putCategory.run(row.id, row.name, row.pos, row.kind, row.puzzle, row.file, row.archived, row.device, this.after("category", "", row.id, updated), rev); sql.unmark.run("category", "", row.id); },
    dropCategory(id, updated, rev) {
      updated = Math.max(updated, (agedCategory.get(id)?.updated ?? -1) + 1);
      sql.dropSolves.run(id); sql.dropAllMoves.run(id); sql.dropCategory.run(id); db.prepare("DELETE FROM removed WHERE type = 'solve' AND category = ?").run(id); sql.mark.run("category", id, "", updated, rev); },
    putSolve(category, solve, seq, updated, rev) {
      const row = toRow(solve);
      sql.putSolve.run(solve.id, category, seq, row.rawMs, row.penalty, row.scramble, row.date, row.note, row.video, row.extra, this.after("solve", category, solve.id, updated), rev);
      if (solve.reconstruction != null) sql.putMoves.run(category, solve.id, JSON.stringify(solve.reconstruction)); else sql.dropMoves.run(category, solve.id);
      sql.unmark.run("solve", category, solve.id);
    },
    dropSolve(category, id, updated, rev) {
      updated = Math.max(updated, (aged.get(category, id)?.updated ?? -1) + 1);
      sql.dropSolve.run(category, id); sql.dropMoves.run(category, id); sql.mark.run("solve", id, category, updated, rev); },
    putDoc(key, value, updated, rev) { sql.putDoc.run(key, JSON.stringify(value), updated, rev); },
    close() { db.close(); },
  };
}

/* `exportCSV(solves)` turns a category into its CSV text. `clock` is for tests. */
export function createStore({ data, database, remember }, { exportCSV, clock = Date.now }) {
  const backups = path.join(data, "backups");
  let base = null, library = null, seqs = new Map(), stale = new Set(), firstStale = 0, timer = 0, lock = Promise.resolve(), closed = false;
  const exclusive = (job) => { const run = lock.then(job); lock = run.catch(() => {}); return run; };

  /* The library in memory, and `seqs`: category -> (solve -> place). */
  function load(from) {
    const { db } = from, places = new Map(), solves = new Map(), moves = new Map();
    for (const row of db.prepare("SELECT category, solve, data FROM moves").iterate()) moves.set(`${row.category} ${row.solve}`, row.data);
    for (const row of db.prepare("SELECT * FROM solves ORDER BY category, seq, id").iterate()) {
      if (!solves.has(row.category)) { solves.set(row.category, []); places.set(row.category, new Map()); }
      solves.get(row.category).push(fromRow(row, moves.get(`${row.category} ${row.id}`)));
      places.get(row.category).set(row.id, row.seq);
    }
    const rows = db.prepare("SELECT * FROM categories ORDER BY pos, id").all(), docs = Object.fromEntries(db.prepare("SELECT key, json FROM docs").all().map((doc) => [doc.key, JSON.parse(doc.json)]));
    const shape = (row) => ({ id: row.id, name: row.name, ...(row.file ? { file: row.file } : {}), type: row.kind, ...(row.puzzle ? { puzzle: row.puzzle } : {}), ...(row.device ? { device: row.device } : {}), solves: solves.get(row.id) || [] });
    for (const row of rows) if (!places.has(row.id)) places.set(row.id, new Map());
    return { places, library: { version: 1, revision: Number(from.meta("revision") || 0), categories: rows.filter((row) => !row.archived).map(shape), algSets: docs.algSets ?? null, blindSchemes: docs.blindSchemes ?? null,
      categoryTypesVersion: Number(from.meta("categoryTypesVersion") || 0), archivedCategories: rows.filter((row) => row.archived).map(shape) } };
  }

  /* A place for the solve at `at`: its own date when that fits between its neighbours, or halfway between them. */
  function place(category, at) {
    const own = seqs.get(category.id), near = (i, step) => { while (category.solves[i] && !own.has(category.solves[i].id)) i += step; return category.solves[i] && own.get(category.solves[i].id); };   // skips those still without a place
    const before = near(at - 1, -1) ?? -Infinity, after = near(at + 1, 1) ?? Infinity;
    const date = Date.parse(category.solves[at].date);
    if (Number.isFinite(date) && date > before && date < after) return date;
    if (before === -Infinity) return after === Infinity ? 0 : after - 1;
    if (after === Infinity) return before + STEP;
    const middle = (before + after) / 2;
    return middle > before && middle < after ? middle : null;   // null: no room left between them
  }
  /* Gives every solve of a category a fresh place. Only needed when a category arrives whole or a gap closes. */
  function spread(category) {
    const own = new Map(); let last = -Infinity;
    category.solves.forEach((solve, i) => {
      const date = Date.parse(solve.date);
      last = Number.isFinite(date) && date > last ? date : last === -Infinity ? 0 : last + STEP;
      // Undated solves at the start must not push the dated ones after them out of place.
      own.set(solve.id, last);
    });
    return own;
  }

  /* Writes the difference between the library as it is and `next`, and makes `next` the library. */
  function store(next, into = base) {
    const now = clock(), rev = next.revision, touched = new Set(), before = new Map(library ? allCategories(library).map((category) => [category.id, category]) : []), positions = new Map(library ? [...library.categories, ...(library.archivedCategories || [])].map((category, i) => [category.id, i]) : []), nextSeqs = new Map();
    into.transaction(() => {
      [...next.categories.map((c) => [c, false]), ...(next.archivedCategories || []).map((c) => [c, true])].forEach(([category, archived], pos) => {
        const old = before.get(category.id), row = describe(category, pos, archived), was = old && describe(old, positions.get(category.id), library.archivedCategories?.includes(old));
        before.delete(category.id);
        if (!was || !isDeepStrictEqual(row, was)) into.putCategory(row, now, rev);
        const known = new Map(old?.solves.map((solve) => [solve.id, solve])), oldPlaces = seqs.get(category.id) || new Map();
        // Same solves in the same order keep their places; anything else is laid out again.
        let last = -Infinity, ordered = true;
        for (const solve of category.solves) { const at = oldPlaces.get(solve.id); if (at === undefined) continue; if (at <= last) { ordered = false; break; } last = at; }
        const own = ordered && old ? new Map(oldPlaces) : spread(category);
        nextSeqs.set(category.id, own);
        const previousSeqs = seqs; seqs = nextSeqs;
        for (let i = 0; i < category.solves.length; i++) {
          const solve = category.solves[i];
          if (!own.has(solve.id)) {
            const at = place(category, i);
            if (at == null) { for (const [id, seq] of spread(category)) own.set(id, seq); i = -1; continue; }
            own.set(solve.id, at);
          }
        }
        seqs = previousSeqs;
        for (const solve of category.solves) {
          const saved = known.get(solve.id); known.delete(solve.id);
          if (saved && own.get(solve.id) === oldPlaces.get(solve.id) && (saved === solve || isDeepStrictEqual(saved, solve))) continue;
          into.putSolve(category.id, solve, own.get(solve.id), now, rev); touched.add(category.id);
        }
        for (const id of known.keys()) { into.dropSolve(category.id, id, now, rev); own.delete(id); touched.add(category.id); }
      });
      for (const id of before.keys()) into.dropCategory(id, now, rev);
      for (const key of DOCS) if (!library || !isDeepStrictEqual(next[key] ?? null, library[key] ?? null)) into.putDoc(key, next[key] ?? null, now, rev);
      into.setMeta("categoryTypesVersion", next.categoryTypesVersion || 0);
      into.setMeta("revision", rev);
    });
    library = next; seqs = nextSeqs;
    for (const id of touched) stale.add(id);
  }

  /* First start with SQLite: the old library is copied in, read back and compared before it is trusted. The old files stay. */
  async function migrate() {
    const old = await readLegacy(data);
    if (!old) return false;
    const temporary = `${database}.${randomUUID()}.new`, target = openDatabase(temporary);
    try {
      // `file` and the optional fields are filled in the way this store reads them back.
      const shape = (category) => ({ id: category.id, name: category.name, ...(category.file ? { file: category.file } : {}), type: category.type || "physical", ...(category.puzzle ? { puzzle: category.puzzle } : {}), solves: category.solves });
      const next = { version: 1, revision: old.revision, categories: old.categories.map(shape), algSets: old.algSets ?? null, blindSchemes: old.blindSchemes ?? null, categoryTypesVersion: old.categoryTypesVersion || 0, archivedCategories: (old.archivedCategories || []).map(shape) };
      library = null; seqs = new Map();
      store(next, target);
      target.setMeta("migrated", new Date(clock()).toISOString());
      const check = load(target).library;
      const plain = (value) => JSON.parse(JSON.stringify(value));   // the old file could not hold `undefined` either
      if (!isDeepStrictEqual(plain(check), plain(next))) throw new Error("The copy did not match your library, so nothing was changed.");
      target.db.exec("PRAGMA wal_checkpoint(TRUNCATE); PRAGMA journal_mode = DELETE;");
      target.close();
      await replaceFile(temporary, database);
    } catch (error) {
      try { target.close(); } catch {}
      for (const end of ["", "-wal", "-shm", "-journal"]) await unlink(temporary + end).catch(() => {});
      library = null; seqs = new Map(); stale = new Set();
      throw error;
    }
    library = null; stale = new Set();
    return true;
  }
  async function open() {
    if (base) return library;
    await mkdir(path.dirname(database), { recursive: true });
    const fresh = !(await stat(database).catch(missing));
    if (fresh) await migrate();
    base = openDatabase(database);
    if (fresh) await remember?.();
    ({ library, places: seqs } = load(base));
    return library;
  }

  function schedule() {
    if (closed) return;
    firstStale ||= Date.now();
    clearTimeout(timer);
    timer = setTimeout(() => compact().catch((error) => console.error("Could not update the CSV files:", error.message)), Math.max(0, Math.min(QUIET_MS, firstStale + LATEST_MS - Date.now())));
    timer.unref?.();
  }
  /* Brings the CSVs up to date. */
  async function writeFiles(now) {
    clearTimeout(timer); firstStale = 0;
    for (const category of now.categories) {
      if (!category.file || (!stale.has(category.id) && await stat(path.join(data, category.file)).catch(missing))) continue;
      const file = path.join(data, category.file), csv = exportCSV(category.solves), old = await readFile(file, "utf8").catch(missing);
      if (old !== csv) {
        if (old != null) { await mkdir(backups, { recursive: true }); await copyFile(file, path.join(backups, category.file + ".bak")); }
        await atomic(file, csv);
      }
      stale.delete(category.id);
    }
    stale.clear();
  }
  /* The CSVs and the day's backup. */
  const compact = () => exclusive(async () => {
    const now = await open();
    await writeFiles(now);
    const day = new Date(clock()).toISOString().slice(0, 10);
    if (base.meta("backedUp") !== day && Number(base.meta("backedUpRevision") ?? -1) !== now.revision) { await writeBackup(`library-${day}.qbo`); base.setMeta("backedUp", day); base.setMeta("backedUpRevision", now.revision); await prune(); }
    return now.revision;
  });

  /* The whole library as one compressed file: the same JSON the phone reads and writes. */
  const packed = async () => { const { version, revision, categories, algSets, blindSchemes, categoryTypesVersion, archivedCategories } = await open(); return zip(JSON.stringify({ app: "QBo", version, revision, made: new Date(clock()).toISOString(), categories, algSets, blindSchemes, categoryTypesVersion, archivedCategories })); };
  async function writeBackup(name) { await mkdir(backups, { recursive: true }); await atomic(path.join(backups, name), await packed()); return name; }
  async function prune() {
    const names = (await readdir(backups)).filter((name) => /^library-\d{4}-\d\d-\d\d\.qbo$/.test(name)).sort().reverse(), months = new Set();
    for (const [i, name] of names.entries()) {
      const month = name.slice(8, 15), first = !months.has(month); months.add(month);
      if (i >= KEEP_DAYS && !(first && months.size <= KEEP_MONTHS)) await unlink(path.join(backups, name)).catch(() => {});
    }
  }

  return {
    data, database, compact,
    read: () => exclusive(open),
    /* Whole library: `build(previous)` returns the next one, already validated. */
    replace: (build) => exclusive(async () => { const next = build(await open()); store(next); await writeFiles(next); return next; }),
    /* A few changes: `check(library, ops)` returns clean ops or throws. */
    append: (revision, ops, check) => exclusive(async () => {
      const now = await open();
      if (revision !== now.revision) throw conflict();
      const clean = check(now, ops), next = now.revision + 1, time = clock();
      try {
        base.transaction(() => {
          for (const { doc, category, gone, solve, added } of applyOps(now, clean)) {
            if (doc) { base.putDoc(doc, now[doc], time, next); continue; }
            const own = seqs.get(category.id);
            stale.add(category.id);
            if (gone) { base.dropSolve(category.id, gone, time, next); own.delete(gone); continue; }
            if (added) {
              const at = category.solves.findLastIndex((entry) => entry.id === solve.id);   // a later change of the same batch may have moved it
              if (at < 0) continue;
              const seq = place(category, at);
              if (seq == null) { for (const [id, value] of spread(category)) { own.set(id, value); base.putSolve(category.id, category.solves.find((entry) => entry.id === id), value, time, next); } continue; }
              own.set(solve.id, seq);
            }
            base.putSolve(category.id, solve, own.get(solve.id), time, next);
          }
          base.setMeta("revision", next);
        });
        now.revision = next;
      } catch (error) { ({ library, places: seqs } = load(base)); throw error; }   // memory was changed first: read the truth again
      schedule();
      return next;
    }),
    /* A copy with its own name, made before anything that replaces the library. Never pruned. */
    keep: (reason) => exclusive(async () => { await open(); return writeBackup(`${reason}-${new Date(clock()).toISOString().replace(/[:.]/g, "-")}.qbo`); }),

    /* ---- for the cloud (cloud-sync.mjs) ---- */
    meta: { get: (key) => exclusive(async () => { await open(); return base.meta(key); }), set: (key, value) => exclusive(async () => { await open(); base.setMeta(key, value); }) },
    /* What the cloud has not seen, as records; and the word that it has them now, unless they changed meanwhile. */
    changes: (limit = 500) => exclusive(async () => { await open(); return pending(base, limit); }),
    confirm: (records) => exclusive(async () => { await open(); base.transaction(() => confirmed(base, records)); }),
    /* Records from the cloud. The newer of two versions wins; returns true when something changed here. */
    merge: (records, check) => exclusive(async () => {
      await open();
      const next = library.revision + 1;
      const changed = base.transaction(() => { const any = mergeRecords(base, records, check); if (any) base.setMeta("revision", next); return any; });
      if (changed) { ({ library, places: seqs } = load(base)); for (const category of library.categories) stale.add(category.id); schedule(); }
      return changed;
    }),
    /* Which of these solves were removed here. */
    removed: (ids) => exclusive(async () => { await open(); const find = base.db.prepare("SELECT 1 FROM removed WHERE type = 'solve' AND id = ?"); return ids.filter((id) => find.get(id)); }),
    /* Everything here counts as unsent again: for a new account. */
    resend: () => exclusive(async () => { await open(); base.transaction(() => { for (const table of ["categories", "solves", "docs"]) base.db.exec(`UPDATE ${table} SET rev = ${Math.max(1, library.revision)}`); base.db.exec("DELETE FROM removed"); }); }),
    close: () => exclusive(async () => { closed = true; clearTimeout(timer); if (base) { base.close(); base = null; library = null; } }),
  };
}

/* ---------- records: one category, solve or document, the unit the cloud moves (docs/library-schema.md) ---------- */
function pending({ db }, limit) {
  const out = [], left = () => limit - out.length;
  for (const row of db.prepare("SELECT * FROM categories WHERE rev > 0 ORDER BY pos LIMIT ?").all(left())) out.push({ type: "category", id: row.id, updated: row.updated, data: { name: row.name, pos: row.pos, kind: row.kind, puzzle: row.puzzle, ...(row.device ? { device: row.device } : { archived: Boolean(row.archived) }) } });
  for (const row of db.prepare("SELECT s.*, m.data AS moves FROM solves s LEFT JOIN moves m ON m.category = s.category AND m.solve = s.id WHERE s.rev > 0 ORDER BY s.rev LIMIT ?").all(left())) {
    const { id, ...data } = fromRow(row, row.moves);
    out.push({ type: "solve", id, category: row.category, updated: row.updated, data: { ...data, seq: row.seq } });
  }
  for (const row of db.prepare("SELECT * FROM docs WHERE rev > 0 LIMIT ?").all(left())) out.push({ type: "doc", id: row.key, updated: row.updated, data: JSON.parse(row.json) });
  for (const row of db.prepare("SELECT * FROM removed WHERE rev > 0 LIMIT ?").all(left())) out.push({ type: row.type, id: row.id, ...(row.category ? { category: row.category } : {}), updated: row.updated, removed: true });
  return out;
}
function confirmed({ db }, records) {
  const seen = { category: db.prepare("UPDATE categories SET rev = 0 WHERE id = ?1 AND ?2 = ?2 AND updated = ?3"), solve: db.prepare("UPDATE solves SET rev = 0 WHERE id = ?1 AND category = ?2 AND updated = ?3"), doc: db.prepare("UPDATE docs SET rev = 0 WHERE key = ?1 AND ?2 = ?2 AND updated = ?3") };
  const gone = db.prepare("UPDATE removed SET rev = 0 WHERE type = ? AND category = ? AND id = ? AND updated = ?");
  for (const { type, id, category = "", updated, removed } of records) if (removed) gone.run(type, category, id, updated); else seen[type].run(id, category, updated);
}
/* A phone that knows no other cube calls every category a 3x3: that never undoes what was chosen here. */
const kindOfCube = (mine, theirs) => (mine && (theirs ?? "3x3") === "3x3" ? mine : theirs ?? null);
function mergeRecords(base, records, check) {
  const { db } = base; let changed = false;
  const here = { category: db.prepare("SELECT updated FROM categories WHERE id = ?1 AND ?2 = ?2"), solve: db.prepare("SELECT updated FROM solves WHERE id = ?1 AND category = ?2"), doc: db.prepare("SELECT updated FROM docs WHERE key = ?1 AND ?2 = ?2") };
  const gone = db.prepare("SELECT updated FROM removed WHERE type = ? AND category = ? AND id = ?"), owner = db.prepare("SELECT kind FROM categories WHERE id = ?");
  // Categories first, so that a solve never arrives before its own.
  const order = { category: 0, doc: 1, solve: 2 };
  for (const record of [...records].sort((a, b) => order[a.type] - order[b.type])) {
    const { type, id, category = "", updated, removed, data } = record;
    const mine = here[type].get(id, category)?.updated ?? gone.get(type, category, id)?.updated ?? -1;
    if (updated <= mine) continue;
    if (removed) {
      if (type === "category") base.dropCategory(id, updated, 0); else if (type === "solve") base.dropSolve(category, id, updated, 0);
      changed = true; continue;
    }
    if (type === "category") {
      const row = db.prepare("SELECT file, archived, puzzle FROM categories WHERE id = ?").get(id);
      let archived = row ? row.archived : data.archived || data.device ? 1 : 0;   // the phone's own virtual solves are kept, out of sight
      if (!row) for (const twin of db.prepare("SELECT id, name, (SELECT count(*) FROM solves WHERE category = c.id) AS size FROM categories c WHERE kind = ? AND coalesce(puzzle, '3x3') = ? AND device IS NULL AND archived = 0 AND rev > 0").all(data.kind, data.puzzle ?? "3x3")) {
        const same = data.kind === "virtual" ? !data.device : twin.name.toLowerCase() === data.name.toLowerCase();
        if (same && !twin.size) db.prepare("DELETE FROM categories WHERE id = ?").run(twin.id);   // the empty one a new installation starts with
        else if (same && data.kind === "virtual") archived = 1;                                     // the page shows one virtual library
      }
      base.putCategory({ id, name: data.name, pos: data.pos ?? 0, kind: data.kind, puzzle: kindOfCube(row?.puzzle, data.puzzle), file: row?.file ?? check.fileName(id, data.name), archived, device: data.device ?? null }, updated, 0);
    } else if (type === "solve") {
      const home = owner.get(category);
      if (!home) continue;   // its category was removed
      const { seq, ...solve } = { ...data, id };
      try { check.solve(solve, home.kind); } catch (error) { console.error(`A solve from the cloud was left out: ${error.message}`); continue; }
      base.putSolve(category, solve, seq, updated, 0);
    } else base.putDoc(id, check.doc(id, data), updated, 0);
    changed = true;
  }
  return changed;
}

/* Reads a .qbo backup (or the plain JSON inside one). */
export async function readBackup(bytes) { return JSON.parse((bytes[0] === 0x1f && bytes[1] === 0x8b ? await unzip(bytes) : bytes).toString("utf8")); }
export function conflict() {
  return Object.assign(new Error("Another window saved changes. Reload before saving to protect both copies."), { status: 409 });
}

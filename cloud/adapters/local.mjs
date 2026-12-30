/* Every service on this computer: SQLite files, a folder, and emails printed in the window. */
import { DatabaseSync } from "node:sqlite";
import { createReadStream, createWriteStream } from "node:fs";
import { mkdir, rename, rm, stat, writeFile } from "node:fs/promises";
import { mkdirSync } from "node:fs";
import path from "node:path";
import { Readable, Transform } from "node:stream";
import { pipeline } from "node:stream/promises";
import { TABLES } from "../src/accounts.mjs";
import { createLibrary } from "../src/library.mjs";

const open = (file) => { const db = new DatabaseSync(file); db.exec("PRAGMA journal_mode = WAL; PRAGMA busy_timeout = 4000"); return db; };

export function localDatabase(file) {
  const db = open(file);
  for (const table of TABLES) db.exec(table);
  const all = (query, values = []) => db.prepare(query).all(...values);
  return {
    async all(query, values) { return all(query, values); },
    async run(query, values) { all(query, values); },
    async batch(steps) { db.exec("BEGIN IMMEDIATE"); try { for (const [query, values] of steps) all(query, values); db.exec("COMMIT"); } catch (error) { db.exec("ROLLBACK"); throw error; } },
    close: () => db.close(),
  };
}
export function localLibraries(folder, clock) {
  mkdirSync(folder, { recursive: true });
  const kept = new Map();
  const of = (account) => {
    if (!kept.has(account)) {
      const db = open(path.join(folder, `${account}.db`)), known = new Map();
      const all = (query, ...values) => { if (!known.has(query)) known.set(query, db.prepare(query)); return known.get(query).all(...values); };
      kept.set(account, { db, library: createLibrary({ all, transaction(job) { db.exec("BEGIN IMMEDIATE"); try { job(); db.exec("COMMIT"); } catch (error) { db.exec("ROLLBACK"); throw error; } } }, clock) });
    }
    return kept.get(account).library;
  };
  return { of, close() { for (const { db } of kept.values()) db.close(); kept.clear(); } };
}
export function localFiles(folder) {
  const at = (name) => path.join(folder, ...name.split("/"));
  return {
    async put(name, body, { size }) {
      const file = at(name), temporary = `${file}.${crypto.randomUUID()}.tmp`; let bytes = 0;
      await mkdir(path.dirname(file), { recursive: true });
      try {
        await pipeline(Readable.fromWeb(body), new Transform({ transform(part, _, next) { bytes += part.length; next(bytes > size ? new Error("The recording is longer than it said.") : null, part); } }), createWriteStream(temporary));
        if (bytes !== size) throw new Error("The recording arrived incomplete.");
        await rename(temporary, file);
      } catch (error) { await rm(temporary, { force: true }); throw error; }
    },
    async get(name, range) { const file = at(name); if (!(await stat(file).catch(() => null))) return null; return Readable.toWeb(createReadStream(file, range ? { start: range.start, end: range.start + range.length - 1 } : {})); },
    async remove(names) { for (const name of names) await rm(at(name), { force: true }); },
  };
}
/* `outbox` keeps the last email so that tests and the app on this computer can be tried without a mail provider. */
export function localMail(folder) {
  const outbox = [];
  return { outbox, async send(letter) { outbox.push(letter); if (folder) { console.log(`\nTo ${letter.to}: ${letter.subject}`); await writeFile(path.join(folder, "last-email.html"), letter.html); } } };
}

/* Reads the library as it was kept before SQLite: `.cubetracker.json` and the journal of changes beside it.
   Only the move to library.db needs it (`migrate` in data-store.mjs). It never writes. */
import { readFile } from "node:fs/promises";
import path from "node:path";
import { createRequire } from "node:module";
const { applyOps } = createRequire(import.meta.url)("./assets/library-ops.js");

export const MANIFEST = ".cubetracker.json", JOURNAL = ".cubetracker.journal";
const text = (file) => readFile(file, "utf8").catch((error) => { if (error.code !== "ENOENT") throw error; return null; });

export async function readLegacy(folder) {
  const saved = await text(path.join(folder, MANIFEST)), journal = await text(path.join(folder, JOURNAL));
  if (saved == null && !journal?.trim()) return null;
  const library = saved == null ? { version: 1, revision: 0, categories: [], algSets: null } : JSON.parse(saved);
  for (const line of (journal || "").split("\n")) {
    if (!line.trim()) continue;
    let entry;
    try { entry = JSON.parse(line); } catch { break; }   // a line cut short by a crash was never acknowledged
    if (entry.revision <= library.revision) continue;     // already in the snapshot
    if (entry.revision !== library.revision + 1) break;
    applyOps(library, entry.ops);
    library.revision = entry.revision;
  }
  return library;
}

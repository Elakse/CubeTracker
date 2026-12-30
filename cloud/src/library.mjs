/* One person's library in the cloud: a SQLite database of their own (docs/library-schema.md in the web app
   describes the records). It does not interpret solves: it keeps the newest version of each record and
   hands every device what it has not seen, in order.

   `sql` is synchronous: all(query, ...values) -> rows, transaction(job). */
import { Failure } from "./http.mjs";

const TYPES = new Set(["category", "solve", "doc"]), DOCS = new Set(["algSets", "blindSchemes"]);
export const PUSH = 500, PULL = 1000;
const MOST_RECORDS = 2_000_000, SOLVE_BYTES = 256 * 1024, DOC_BYTES = 1500 * 1024, AHEAD = 5 * 60e3;
const id = (value) => typeof value === "string" && /^[\w.:-]{1,120}$/.test(value);

export function createLibrary(sql, clock = Date.now) {
  sql.all("CREATE TABLE IF NOT EXISTS records(type TEXT NOT NULL, category TEXT NOT NULL, id TEXT NOT NULL, updated INTEGER NOT NULL, version INTEGER NOT NULL, data TEXT, PRIMARY KEY(type, category, id))");
  sql.all("CREATE INDEX IF NOT EXISTS records_version ON records(version)");
  const newest = () => sql.all("SELECT coalesce(max(version), 0) AS version FROM records")[0].version;

  function clean(record) {
    const { type, category = "", updated, removed, data } = record || {};
    if (!TYPES.has(type) || !id(record.id) || (type === "solve" ? !id(category) : category !== "") || (type === "doc" && !DOCS.has(record.id)) || !Number.isSafeInteger(updated) || updated < 0) throw new Failure(400, "record", "A change could not be read.");
    const body = removed ? null : JSON.stringify(data);
    if (!removed && (data === undefined || (type !== "doc" && (!data || typeof data !== "object" || Array.isArray(data))) || (type === "category" && (typeof data.name !== "string" || !data.name || data.name.length > 80)) || (type === "solve" && (!Number.isFinite(data.rawMs) || !Number.isFinite(data.seq))))) throw new Failure(400, "record", "A change could not be read.");
    if (body && body.length > (type === "doc" ? DOC_BYTES : SOLVE_BYTES)) throw new Failure(413, "large", "One of the changes is too large.");
    // A device whose clock runs ahead must not win for ever.
    return { type, category, id: record.id, updated: Math.min(updated, clock() + AHEAD), body };
  }
  function keep(records) {
    let version = newest();
    const [{ count }] = sql.all("SELECT count(*) AS count FROM records");
    if (count + records.length > MOST_RECORDS) throw new Failure(413, "full", "This library is too large to sync.");
    for (const { type, category, id, updated, body } of records) {
      if (type === "solve" && body && sql.all("SELECT 1 FROM records WHERE type = 'category' AND category = '' AND id = ? AND data IS NULL", category).length) continue;   // its category was deleted elsewhere
      const [old] = sql.all("SELECT updated, data FROM records WHERE type = ? AND category = ? AND id = ?", type, category, id);
      if (old && updated <= old.updated) continue;
      sql.all("INSERT INTO records VALUES(?, ?, ?, ?, ?, ?) ON CONFLICT(type, category, id) DO UPDATE SET updated = excluded.updated, version = excluded.version, data = excluded.data", type, category, id, updated, ++version, body);
      if (type === "category" && !body) sql.all("DELETE FROM records WHERE type = 'solve' AND category = ?", id);
    }
  }
  const show = (row) => ({ type: row.type, id: row.id, ...(row.category ? { category: row.category } : {}), updated: row.updated, ...(row.data == null ? { removed: true } : { data: JSON.parse(row.data) }) });

  return {
    /* { cursor, records } from a device -> { records, cursor, more } it has not seen. `cursor` 0 asks for everything. */
    sync({ cursor = 0, records = [] }) {
      if (!Number.isSafeInteger(cursor) || cursor < 0 || !Array.isArray(records) || records.length > PUSH) throw new Failure(400, "sync", "The changes could not be read.");
      const fresh = records.map(clean);
      if (fresh.length) sql.transaction(() => keep(fresh));
      // A cursor from before the library was erased and started again would skip changes.
      if (cursor > newest()) cursor = 0;
      const rows = [];
      let bytes = 0, more = false;
      for (const row of sql.all("SELECT * FROM records WHERE version > ? ORDER BY version LIMIT ?", cursor, PULL + 1)) {
        bytes += row.data?.length || 0;
        if (rows.length === PULL || (rows.length && bytes > 4 * 2 ** 20)) { more = true; break; }
        rows.push(row);
      }
      return { records: rows.map(show), cursor: rows.at(-1)?.version ?? cursor, more };
    },
    everything: () => sql.all("SELECT * FROM records WHERE data IS NOT NULL ORDER BY version").map(show),
    erase() { sql.transaction(() => sql.all("DELETE FROM records")); return {}; },
  };
}

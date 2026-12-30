/* The SQLite library behind the local server: saving, order, the move from the old files, backups and records for the cloud. */
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdir, mkdtemp, readFile, readdir, rm, writeFile } from "node:fs/promises";
import { spawnSync } from "node:child_process";
import { tmpdir } from "node:os";
import path from "node:path";
import { createStore, DATABASE, fromRow, locate, LOCATION, readBackup, toRow } from "../data-store.mjs";
import { JOURNAL, MANIFEST } from "../legacy-store.mjs";

const exportCSV = (solves) => ["id,ms", ...solves.map((s) => `${s.id},${s.rawMs}`)].join("\n");
const day = (n) => new Date(Date.UTC(2026, 0, 1, 0, n)).toISOString();
const solve = (id, rawMs = 9000, date = null) => ({ id, rawMs, penalty: "", scramble: "R U", date });
const pass = (library, ops) => ops;
const folder = () => mkdtemp(path.join(tmpdir(), "ct-store-"));
const store = (dir, over) => createStore({ data: dir, database: path.join(dir, DATABASE) }, { exportCSV, ...over });
const ids = (library, at = 0) => library.categories[at].solves.map((s) => s.id);
const category = (solves, over) => ({ id: "a", name: "3x3", file: "a.csv", type: "physical", solves, ...over });
async function filled(over) {
  const dir = await folder(), own = store(dir, over);
  await own.replace((old) => ({ ...old, revision: 1, categories: [category([solve("s1")])] }));
  return { dir, own, done: async () => { await own.close(); await rm(dir, { recursive: true }); } };
}
const again = async (dir) => { const other = store(dir), library = await other.read(); await other.close(); return library; };

test("a change is saved at once, and the CSV and the day's backup catch up on compact", async () => {
  const { dir, own, done } = await filled();
  assert.equal(await own.append(1, [{ op: "put", category: "a", solve: solve("s2", 8000) }], pass), 2);
  const library = await again(dir);
  assert.deepEqual([library.revision, ids(library)], [2, ["s1", "s2"]]);
  await own.compact();
  assert.match(await readFile(path.join(dir, "a.csv"), "utf8"), /s2,8000/);
  const [name] = (await readdir(path.join(dir, "backups"))).filter((file) => file.endsWith(".qbo"));
  assert.match(name, /^library-\d{4}-\d\d-\d\d\.qbo$/);
  assert.deepEqual(ids(await readBackup(await readFile(path.join(dir, "backups", name)))), ["s1", "s2"]);
  await done();
});

test("edits, removals and undo keep their place", async () => {
  const { dir, own, done } = await filled();
  await own.append(1, [{ op: "put", category: "a", solve: solve("s2") }, { op: "put", category: "a", solve: solve("s3") }], pass);
  await own.append(2, [{ op: "put", category: "a", solve: { ...solve("s2"), penalty: "+2" } }, { op: "remove", category: "a", id: "s1" }], pass);
  await own.append(3, [{ op: "put", category: "a", solve: solve("s1"), index: 0 }], pass);
  assert.deepEqual((await again(dir)).categories[0].solves.map((s) => s.id + s.penalty), ["s1", "s2+2", "s3"]);
  await assert.rejects(own.append(1, [], pass), (error) => error.status === 409);
  await done();
});

test("a hundred solves squeezed into the same spot, and any reordering, keep their order", async () => {
  const { dir, own, done } = await filled();
  await own.append(1, [{ op: "put", category: "a", solve: solve("end", 9000, day(1)) }], pass);
  const order = ["s1", "end"];
  for (let i = 0; i < 100; i++) { await own.append(2 + i, [{ op: "put", category: "a", solve: solve(`n${i}`), index: 1 }], pass); order.splice(1, 0, `n${i}`); }
  assert.deepEqual(ids(await again(dir)), order);
  await own.replace((old) => ({ ...old, revision: old.revision + 1, categories: [category([...old.categories[0].solves].reverse())] }));
  assert.deepEqual(ids(await again(dir)), order.reverse());
  await done();
});

test("a failed save changes neither the file nor what is in memory", async () => {
  const { dir, own, done } = await filled();
  await assert.rejects(own.append(1, [{ op: "put", category: "a", solve: solve("s2") }, { op: "put", category: "none", solve: solve("s3") }], pass));
  assert.deepEqual(ids(await own.read()), ["s1"]);
  assert.deepEqual(ids(await again(dir)), ["s1"]);
  assert.equal(await own.append(1, [{ op: "put", category: "a", solve: solve("s2") }], pass), 2);
  await done();
});

test("every field of a solve comes back exactly as it was", () => {
  for (const one of [solve("a"), solve("b", 9000, day(3)), { ...solve("c"), date: "2026-01-01T00:00:00Z", originalDate: "1/1/26", note: "", invalidScramble: false }, { ...solve("d"), note: "hi", video: { mimeType: "video/webm", size: 3 }, source: "virtual" }, { id: "e", rawMs: 1, penalty: "DNF", scramble: "" }])
    assert.deepEqual(fromRow({ id: one.id, ...toRow(one) }), one);
});

test("the old files are copied in, checked, and left where they were", async () => {
  const dir = await folder(), old = { version: 1, revision: 4, categories: [{ id: "a", name: "3x3", file: "a.csv", solves: [solve("s1", 9000, day(1))] }], algSets: [], archivedCategories: [{ id: "v", name: "Old", type: "virtual", puzzle: "3x3", solves: [{ ...solve("r1"), reconstruction: { moves: [["R", 0]] } }] }] };
  await writeFile(path.join(dir, MANIFEST), JSON.stringify(old));
  await writeFile(path.join(dir, JOURNAL), `${JSON.stringify({ revision: 5, ops: [{ op: "put", category: "a", solve: solve("s2", 8000, day(2)) }] })}\n{"revision":6,"ops":[{"op":"pu`);
  const library = await again(dir);
  assert.deepEqual([library.revision, ids(library), library.algSets], [5, ["s1", "s2"], []]);
  assert.deepEqual(library.archivedCategories[0].solves[0].reconstruction, { moves: [["R", 0]] });
  assert.equal(await readFile(path.join(dir, MANIFEST), "utf8"), JSON.stringify(old));
  assert.deepEqual((await readdir(dir)).filter((name) => name.includes(".new")), []);
  await rm(dir, { recursive: true });
});

test("a missing data folder or database is an error, never an empty library", async () => {
  const app = await folder(), write = (value) => writeFile(path.join(app, LOCATION), JSON.stringify(value));
  assert.equal((await locate(app)).data, app);
  await write({ path: path.join(app, "gone") });
  await assert.rejects(locate(app), /could not be opened/);
  await write({ database: path.join(app, "gone.db") });
  await assert.rejects(locate(app), /could not be opened/);
  await rm(app, { recursive: true });
});

test("inside OneDrive the database goes to the user's own folder, and that is remembered", async () => {
  const root = await folder(), app = path.join(root, "OneDrive", "CT"), home = path.join(root, "local"), before = process.env.LOCALAPPDATA;
  process.env.LOCALAPPDATA = home;
  try {
    await mkdir(app, { recursive: true });
    const place = await locate(app), own = createStore(place, { exportCSV });
    await own.replace((old) => ({ ...old, revision: 1, categories: [category([solve("s1")])] }));
    await own.close();
    assert.equal(place.database, path.join(home, "QBo", DATABASE));
    assert.equal((await locate(app)).database, place.database);
    const twin = path.join(root, "OneDrive", "other"); await mkdir(twin);
    assert.notEqual((await locate(twin)).database, place.database, "another copy of the app never opens this one's library");
  } finally { if (before === undefined) delete process.env.LOCALAPPDATA; else process.env.LOCALAPPDATA = before; await rm(root, { recursive: true }); }
});

test("moving the data copies, checks and switches without touching the originals", async () => {
  const app = await folder(), target = path.join(await folder(), "data");
  await mkdir(path.join(app, "tools"));
  await mkdir(path.join(app, "assets"));
  for (const file of ["data-store.mjs", "legacy-store.mjs", "sqlite.mjs", "assets/library-ops.js", "tools/move-data.mjs"]) await writeFile(path.join(app, file), await readFile(new URL(`../${file}`, import.meta.url)));
  const own = store(app);
  await own.replace((old) => ({ ...old, revision: 1, categories: [category([solve("s1"), solve("s2")])] }));
  await own.compact(); await own.close();
  await mkdir(path.join(app, "videos"));
  await writeFile(path.join(app, "videos", "s1.webm"), "clip");
  const run = (...args) => spawnSync(process.execPath, [path.join(app, "tools", "move-data.mjs"), ...args], { encoding: "utf8", env: { ...process.env, CT_MOVE_TEST: "1", CT_DATA: "" } });
  const moved = run(target, "--yes");
  assert.equal(moved.status, 0, moved.stderr);
  assert.deepEqual(await locate(app), { data: target, database: path.join(target, DATABASE) });
  assert.deepEqual(ids(await again(target)), ["s1", "s2"]);
  assert.ok((await readdir(target)).includes("videos"));
  assert.ok((await readdir(app)).includes(DATABASE), "the originals stay");
  assert.match(run(target, "--yes").stderr, /already in/);
  await rm(app, { recursive: true });
  await rm(path.dirname(target), { recursive: true });
});

test("two devices end with the same library through records, whichever changed last", async () => {
  let now = 1000;
  const check = { solve() {}, doc: (key, value) => value, fileName: (id) => `${id}.csv` }, a = await filled({ clock: () => now }), dir = await folder(), b = store(dir, { clock: () => now });
  const send = async (from, to) => { const records = await from.changes(); await to.merge(JSON.parse(JSON.stringify(records)), check); await from.confirm(records); return records.length; };
  await a.own.append(1, [{ op: "put", category: "a", solve: solve("s2", 9000, day(5)) }], pass);
  await send(a.own, b);
  assert.deepEqual(ids(await b.read()), ["s1", "s2"]);
  assert.equal((await a.own.changes()).length + (await b.changes()).length, 0, "what was sent or received is not sent again");
  // Both work apart: the order comes from the dates.
  now = 2000; await a.own.append((await a.own.read()).revision, [{ op: "put", category: "a", solve: solve("fromA", 9000, day(7)) }, { op: "put", category: "a", solve: { ...solve("s1"), note: "older" } }], pass);
  now = 3000; await b.append((await b.read()).revision, [{ op: "put", category: "a", solve: solve("fromB", 9000, day(6)) }, { op: "put", category: "a", solve: { ...solve("s1"), note: "newer" } }, { op: "remove", category: "a", id: "s2" }], pass);
  await send(a.own, b); await send(b, a.own);
  const [one, two] = [await a.own.read(), await b.read()];
  assert.deepEqual(ids(one), ["s1", "fromB", "fromA"]);
  assert.deepEqual(one.categories[0].solves, two.categories[0].solves);
  assert.equal(one.categories[0].solves[0].note, "newer");
  await b.close(); await rm(dir, { recursive: true }); await a.done();
});

test("a category keeps its cube, also when a phone that only knows the 3x3 sends it back", async () => {
  const { dir, own, done } = await filled();
  await own.replace((old) => ({ ...old, revision: 2, categories: [category([solve("s1")], { name: "4x4", puzzle: "4x4" })] }));
  assert.equal((await again(dir)).categories[0].puzzle, "4x4");
  const check = { solve: (s) => s, doc: (key, value) => value, fileName: (id) => `${id}.csv` }, later = Date.now() + 60000;
  const data = { name: "4x4 slow", pos: 0, kind: "physical", archived: false };
  await own.merge([{ type: "category", id: "a", updated: later, data: { ...data, puzzle: "3x3" } }], check);
  let [kept] = (await again(dir)).categories;
  assert.deepEqual([kept.name, kept.puzzle], ["4x4 slow", "4x4"]);
  await own.merge([{ type: "category", id: "a", updated: later + 1, data: { ...data, puzzle: "2x2" } }], check);
  [kept] = (await again(dir)).categories;
  assert.equal(kept.puzzle, "2x2");
  await done();
});

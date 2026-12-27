/* The snapshot + journal storage behind the local server, and the tool that moves it. */
import { test } from "node:test";
import assert from "node:assert/strict";
import { appendFile, mkdir, mkdtemp, readFile, readdir, rm, writeFile } from "node:fs/promises";
import { spawnSync } from "node:child_process";
import { tmpdir } from "node:os";
import path from "node:path";
import { createStore, dataFolder, JOURNAL, LOCATION, MANIFEST } from "../data-store.mjs";

const exportCSV = (solves) => ["id,ms", ...solves.map((s) => `${s.id},${s.rawMs}`)].join("\n");
const solve = (id, rawMs = 9000) => ({ id, rawMs, penalty: "" });
const pass = (library, ops) => ops;
const folder = () => mkdtemp(path.join(tmpdir(), "ct-store-"));
async function filled() {
  const dir = await folder(), store = createStore(dir, { exportCSV });
  await store.replace((old) => ({ ...old, revision: 1, categories: [{ id: "a", name: "3x3", file: "a.csv", solves: [solve("s1")] }] }));
  return { dir, store };
}

test("a change is one short line, and the CSV catches up on compact", async () => {
  const { dir, store } = await filled(), before = await readFile(path.join(dir, MANIFEST), "utf8");
  assert.equal(await store.append(1, [{ op: "put", category: "a", solve: solve("s2", 8000) }], pass), 2);
  assert.equal(await readFile(path.join(dir, MANIFEST), "utf8"), before, "the library file is not rewritten");
  assert.equal((await readFile(path.join(dir, JOURNAL), "utf8")).trim().split("\n").length, 1);
  assert.equal((await createStore(dir, { exportCSV }).read()).categories[0].solves.length, 2, "a restart replays the journal");
  await store.compact();
  assert.equal(await readFile(path.join(dir, JOURNAL), "utf8"), "");
  assert.match(await readFile(path.join(dir, "a.csv"), "utf8"), /s2,8000/);
  assert.equal(JSON.parse(await readFile(path.join(dir, MANIFEST), "utf8")).revision, 2);
  await rm(dir, { recursive: true });
});

test("edits, removals and undo keep their place", async () => {
  const { dir, store } = await filled();
  await store.append(1, [{ op: "put", category: "a", solve: solve("s2") }, { op: "put", category: "a", solve: solve("s3") }], pass);
  await store.append(2, [{ op: "put", category: "a", solve: { ...solve("s2"), penalty: "+2" } }, { op: "remove", category: "a", id: "s1" }], pass);
  await store.append(3, [{ op: "put", category: "a", solve: solve("s1"), index: 0 }], pass);
  const again = await createStore(dir, { exportCSV }).read();
  assert.deepEqual(again.categories[0].solves.map((s) => s.id + s.penalty), ["s1", "s2+2", "s3"]);
  await assert.rejects(store.append(1, [], pass), (error) => error.status === 409);
  await rm(dir, { recursive: true });
});

test("a line cut short by a crash loses only itself, and later saves still load", async () => {
  const { dir, store } = await filled();
  await store.append(1, [{ op: "put", category: "a", solve: solve("s2") }], pass);
  await appendFile(path.join(dir, JOURNAL), '{"revision":3,"ops":[{"op":"pu');
  const after = createStore(dir, { exportCSV });
  assert.equal((await after.read()).categories[0].solves.length, 2);
  await after.append(2, [{ op: "put", category: "a", solve: solve("s3") }], pass);
  assert.deepEqual((await createStore(dir, { exportCSV }).read()).categories[0].solves.map((s) => s.id), ["s1", "s2", "s3"]);
  await rm(dir, { recursive: true });
});

test("a missing data folder is an error, never an empty library", async () => {
  const app = await folder();
  assert.equal(await dataFolder(app), app);
  await writeFile(path.join(app, LOCATION), JSON.stringify({ path: path.join(app, "gone") }));
  await assert.rejects(dataFolder(app), /could not be opened/);
  await rm(app, { recursive: true });
});

test("moving the data copies, checks and switches without touching the originals", async () => {
  const app = await folder(), target = path.join(await folder(), "data");
  await mkdir(path.join(app, "tools"));
  for (const file of ["data-store.mjs", "tools/move-data.mjs"]) await writeFile(path.join(app, file), await readFile(new URL(`../${file}`, import.meta.url)));
  const store = createStore(app, { exportCSV });
  await store.replace((old) => ({ ...old, revision: 1, categories: [{ id: "a", name: "3x3", file: "a.csv", solves: [solve("s1")] }] }));
  await store.append(1, [{ op: "put", category: "a", solve: solve("s2") }], pass);
  await mkdir(path.join(app, "videos"));
  await writeFile(path.join(app, "videos", "s1.webm"), "clip");
  const run = (...args) => spawnSync(process.execPath, [path.join(app, "tools", "move-data.mjs"), ...args], { encoding: "utf8", env: { ...process.env, CT_MOVE_TEST: "1", CT_DATA: "" } });
  const moved = run(target, "--yes");
  assert.equal(moved.status, 0, moved.stderr);
  assert.equal(await dataFolder(app), target);
  assert.equal((await createStore(target, { exportCSV }).read()).categories[0].solves.length, 2);
  assert.deepEqual((await readdir(target)).sort(), [JOURNAL, MANIFEST, "a.csv", "videos"].sort());
  assert.ok((await readdir(app)).includes(MANIFEST), "the originals stay");
  assert.match(run(target, "--yes").stderr, /already in/);
  await rm(app, { recursive: true });
  await rm(path.dirname(target), { recursive: true });
});

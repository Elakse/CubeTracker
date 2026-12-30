/* Two computers and the real cloud code between them. */
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdir, mkdtemp, rm, stat, writeFile } from "node:fs/promises";
import { createServer } from "node:http";
import { tmpdir } from "node:os";
import path from "node:path";
import { Readable } from "node:stream";
import { createStore, DATABASE } from "../data-store.mjs";
import { createCloud } from "../cloud-client.mjs";
import { createApp } from "../../cloud/src/app.mjs";
import { noBilling } from "../../cloud/src/billing.mjs";
import { localDatabase, localFiles, localLibraries, localMail } from "../../cloud/adapters/local.mjs";

test("two computers share one library, through mistakes, removals and lost connections", async (t) => {
  const root = await mkdtemp(path.join(tmpdir(), "qbo-sync-")), mail = localMail(), db = localDatabase(path.join(root, "a.db")), libraries = localLibraries(path.join(root, "l"));
  const app = createApp({ db, libraries, files: localFiles(path.join(root, "v")), mail, billing: noBilling, secret: "s".repeat(40) });
  let up = true;
  const server = createServer(async (req, res) => {
    if (!up) return req.destroy();
    const response = await app.fetch(new Request(`http://x${req.url}`, { method: req.method, headers: req.headers, body: ["GET", "HEAD"].includes(req.method) ? undefined : Readable.toWeb(req), duplex: "half" }));
    res.writeHead(response.status, Object.fromEntries(response.headers)); res.end(Buffer.from(await response.arrayBuffer()));
  });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const url = `http://127.0.0.1:${server.address().port}`, solve = (id, minute, over) => ({ id, rawMs: 9000, penalty: "", scramble: "R", date: new Date(Date.UTC(2026, 0, 1, 0, minute)).toISOString(), note: "", ...over });
  const computer = async (name, categories) => {
    const dir = path.join(root, name); await mkdir(dir);
    const store = createStore({ data: dir, database: path.join(dir, DATABASE) }, { exportCSV: () => "" });
    await store.replace((old) => ({ ...old, revision: 1, categories: categories.map((category) => ({ type: "physical", file: `${category.id}.csv`, ...category })) }));
    const cloud = createCloud({ url, store, folder: dir, check: { solve() {}, doc: (key, value) => value, fileName: (id) => `${id}.csv` }, findVideo: async (id) => { const file = path.join(dir, `${id}.webm`), info = await stat(file).catch(() => null); return info && { file, info, mimeType: "video/webm" }; } });
    return { dir, store, cloud, change: async (ops) => store.append((await store.read()).revision, ops, (_, list) => list), solves: async (at = 0) => (await store.read()).categories[at].solves.map((s) => s.id),
      signIn: async () => { await db.run("DELETE FROM codes"); await cloud.code({ email: "me@b.co" }); return cloud.verify({ email: "me@b.co", code: /\d{3} \d{3}/.exec(mail.outbox.at(-1).text)[0] }); } };
  };
  const many = Array.from({ length: 1200 }, (_, i) => solve(`m${i}`, i));
  const one = await computer("one", [{ id: "main", name: "3x3", solves: many }, { id: "v", name: "3x3 Virtual", type: "virtual", puzzle: "3x3", solves: [solve("v1", 1, { source: "virtual", reconstruction: { moves: ["R"] } })] }]);
  const two = await computer("two", [{ id: "start", name: "3x3", solves: [] }, { id: "v2", name: "3x3 Virtual", type: "virtual", puzzle: "3x3", solves: [] }]);

  await assert.rejects(one.cloud.sync(), (error) => error.code === "signin");
  await one.signIn(); await one.cloud.sync();
  await two.signIn(); assert.equal((await two.cloud.sync()).changed, true);
  assert.deepEqual((await two.store.read()).categories, (await one.store.read()).categories, "the new computer has it all, and its empty categories are gone");

  await t.test("changes travel both ways, and the last one wins", async () => {
    await one.change([{ op: "put", category: "main", solve: solve("a", 5000) }, { op: "put", category: "main", solve: { ...many[3], note: "first" } }]);
    await new Promise((resolve) => setTimeout(resolve, 5));
    await two.change([{ op: "put", category: "main", solve: solve("b", 4000) }, { op: "put", category: "main", solve: { ...many[3], note: "second" } }, { op: "remove", category: "main", id: "m0" }]);
    await one.cloud.sync(); await two.cloud.sync(); await one.cloud.sync();
    assert.deepEqual((await one.solves()).slice(-3), ["m1199", "b", "a"]);
    assert.deepEqual(await one.store.read().then((l) => l.categories), await two.store.read().then((l) => l.categories));
    assert.equal((await one.store.read()).categories[0].solves[2].note, "second");
    assert.equal((await one.cloud.sync()).changed, false);
  });
  await t.test("without a connection nothing is lost, and it says so", async () => {
    up = false;
    await two.change([{ op: "put", category: "main", solve: solve("c", 6000) }]);
    await assert.rejects(two.cloud.sync(), (error) => error.code === "offline");
    up = true;
    await two.cloud.sync(); await one.cloud.sync();
    assert.equal((await one.solves()).at(-1), "c");
  });
  await t.test("recordings go up only with a subscription, and leave with their solve", async () => {
    await writeFile(path.join(one.dir, "a.webm"), "clip");
    const solves = (await one.store.read()).categories[0].solves;
    await one.change([{ op: "put", category: "main", solve: { ...solves.find((s) => s.id === "a"), video: { mimeType: "video/webm", size: 4 } } }]);
    const settle = async (test) => { for (let i = 0; i < 60 && !(await test()); i++) await new Promise((resolve) => setTimeout(resolve, 25)); assert.ok(await test()); }, there = async () => (await db.all("SELECT id FROM videos")).length;
    await one.cloud.sync(); await new Promise((resolve) => setTimeout(resolve, 150)); assert.equal(await there(), 0);
    await db.run("UPDATE accounts SET plan = 'plus', plan_until = ?", [Date.now() + 1e9]);
    await one.cloud.sync(); await settle(async () => await there() === 1);
    assert.equal(await (await two.cloud.video("a")).text(), "clip");
    await two.cloud.sync(); await two.change([{ op: "remove", category: "main", id: "a" }]);
    await two.cloud.sync(); await settle(async () => await there() === 0);
  });
  await t.test("signing out from another device stops it, and coming back keeps everything", async () => {
    const { devices } = await one.cloud.account();
    assert.equal(devices.length, 2);
    await one.cloud.device({ id: devices.find((device) => !device.current).id });
    await assert.rejects(two.cloud.sync(), (error) => error.code === "signin");
    assert.equal((await two.cloud.status()).email, null);
    await two.signIn(); assert.equal((await two.cloud.sync()).error, null);
  });
  for (const { store } of [one, two]) await store.close();
  server.close(); server.closeAllConnections(); db.close(); libraries.close();
  await rm(root, { recursive: true });
});

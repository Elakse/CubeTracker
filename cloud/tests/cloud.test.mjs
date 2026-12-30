/* The whole cloud through its front door, with the local services and a clock of its own. */
import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, rm } from "node:fs/promises";
import { createHmac } from "node:crypto";
import { tmpdir } from "node:os";
import path from "node:path";
import { createApp } from "../src/app.mjs";
import { signedBilling } from "../src/billing.mjs";
import { localDatabase, localFiles, localLibraries, localMail } from "../adapters/local.mjs";

const secret = "s".repeat(40), pay = "p".repeat(40);
async function cloud() {
  const dir = await mkdtemp(path.join(tmpdir(), "qbo-cloud-")), time = { now: 1_800_000_000_000 }, clock = () => time.now, mail = localMail();
  const db = localDatabase(path.join(dir, "a.db")), libraries = localLibraries(path.join(dir, "l"), clock);
  const app = createApp({ db, libraries, files: localFiles(path.join(dir, "v")), mail, billing: signedBilling(pay, clock), secret, clock });
  const call = async (method, where, { token, body, raw, headers = {} } = {}) => {
    const response = await app.fetch(new Request(`http://x${where}`, { method, headers: { ...(token ? { authorization: `Bearer ${token}` } : {}), ...headers }, body: raw ?? (body ? JSON.stringify(body) : undefined), duplex: "half" }));
    const type = response.headers.get("content-type") || "";
    return { status: response.status, body: type.includes("json") ? await response.json() : Buffer.from(await response.arrayBuffer()), headers: response.headers };
  };
  const code = () => /\d{3} \d{3}/.exec(mail.outbox.at(-1).text)[0];
  const signIn = async (email, device = "PC") => { time.now += 60e3; assert.equal((await call("POST", "/v1/auth/code", { body: { email } })).status, 200); const answer = await call("POST", "/v1/auth/verify", { body: { email, code: code(), device, platform: "web" } }); assert.equal(answer.status, 200); return answer.body; };
  return { app, time, mail, call, code, signIn, db, end: async () => { db.close(); libraries.close(); await rm(dir, { recursive: true }); } };
}
const record = (id, updated, over = {}) => ({ type: "solve", category: "c", id, updated, data: { rawMs: 9000, seq: updated, ...over } });
const category = (id = "c", updated = 1) => ({ type: "category", id, updated, data: { name: "3x3", kind: "physical" } });

test("signing in creates the account, and the second device joins it", async () => {
  const c = await cloud(), one = await c.signIn(" Me@Example.com ", "PC"), two = await c.signIn("me@example.com", "Pixel");
  assert.equal(one.account.id, two.account.id);
  assert.equal(one.account.plan, "free");
  const { body } = await c.call("GET", "/v1/account", { token: two.token });
  assert.deepEqual(body.devices.map((d) => [d.device, d.current]).sort(), [["PC", false], ["Pixel", true]]);
  assert.equal((await c.call("DELETE", `/v1/devices/${body.devices.find((d) => !d.current).id}`, { token: two.token })).status, 200);
  assert.equal((await c.call("GET", "/v1/account", { token: one.token })).status, 401);
  c.time.now += 181 * 86400e3;
  assert.equal((await c.call("GET", "/v1/account", { token: two.token })).status, 401);
  await c.end();
});
test("a code cannot be guessed, reused, kept or asked for without end", async () => {
  const c = await cloud(), email = "a@b.co", ask = () => c.call("POST", "/v1/auth/code", { body: { email } }), give = (code) => c.call("POST", "/v1/auth/verify", { body: { email, code } });
  await ask();
  assert.equal((await ask()).body.error, "wait");
  const right = c.code(), wrong = right === "000 000" ? "111111" : "000000";
  for (let left = 4; left >= 0; left--) assert.equal((await give(wrong)).body.left, left);
  assert.equal((await give(right)).body.error, "expired", "five wrong tries spend it");
  c.time.now += 60e3; await ask(); const second = c.code();
  const both = await Promise.all([give(second), give(second)]);
  assert.deepEqual(both.map((r) => r.status).sort(), [200, 400], "it works once, even at the same time");
  c.time.now += 60e3; await ask(); c.time.now += 11 * 60e3; assert.equal((await give(c.code())).body.error, "expired");
  for (let i = 0; i < 3; i++) { c.time.now += 60e3; await ask(); }
  c.time.now += 60e3; assert.equal((await ask()).body.error, "slow");
  assert.equal((await c.db.all("SELECT hash FROM codes"))[0].hash.includes(c.code().replace(" ", "")), false);
  assert.equal((await c.call("POST", "/v1/auth/code", { body: { email: "no" } })).body.error, "email");
  await c.end();
});
test("each device gets what it has not seen, and the newest version wins", async () => {
  const c = await cloud(), { token } = await c.signIn("a@b.co"), other = await c.signIn("x@y.co"), sync = (body, who = token) => c.call("POST", "/v1/sync", { token: who, body }).then((r) => r.body);
  let a = await sync({ records: [category(), record("1", 10), record("2", 11)] });
  const b = await sync({ cursor: 0 });
  assert.deepEqual(b.records.map((r) => r.id), ["c", "1", "2"]);
  assert.equal(a.cursor, b.cursor);
  await sync({ cursor: b.cursor, records: [record("1", 30, { note: "new" })] });
  a = await sync({ cursor: a.cursor, records: [record("1", 20, { note: "old" }), { type: "solve", category: "c", id: "2", updated: 40, removed: true }] });
  assert.deepEqual(a.records.map((r) => [r.id, r.data?.note, r.removed]), [["1", "new", undefined], ["2", undefined, true]]);
  await sync({ records: [{ type: "category", id: "c", updated: 50, removed: true }, record("3", 60)] });
  assert.deepEqual((await sync({})).records.map((r) => r.id), ["c"], "a deleted category takes its solves, late ones too");
  assert.deepEqual((await sync({}, other.token)).records, [], "nobody sees another library");
  await sync({ records: [record("9", 9e15)].map((r) => ({ ...r, category: "d" })) });
  assert.ok((await sync({})).records.find((r) => r.id === "9").updated <= c.time.now + 300e3, "a clock in the future does not win for ever");
  await c.end();
});
test("a large library arrives in pages, whole and once", async () => {
  const c = await cloud(), { token } = await c.signIn("a@b.co"), sync = (body) => c.call("POST", "/v1/sync", { token, body }).then((r) => r.body);
  for (let i = 0; i < 6; i++) await sync({ cursor: 1e6, records: [...(i ? [] : [category()]), ...Array.from({ length: 499 }, (_, n) => record(`s${i}-${n}`, 100 + n))] });
  const seen = []; let cursor = 0, more = true, pages = 0;
  while (more) { const page = await sync({ cursor }); seen.push(...page.records.map((r) => r.id)); ({ cursor, more } = page); pages++; }
  assert.deepEqual([seen.length, new Set(seen).size, pages], [2995, 2995, 3]);
  for (const bad of [{ type: "x", id: "1", updated: 1, data: {} }, { type: "solve", id: "1", updated: 1, data: {} }, record("../1", 1), record("1", -1), { type: "doc", id: "other", updated: 1, data: [] }]) assert.equal((await c.call("POST", "/v1/sync", { token, body: { records: [bad] } })).status, 400);
  assert.equal((await c.call("POST", "/v1/sync", { body: {} })).status, 401);
  await c.end();
});
test("recordings are for subscribers, within their room, and only for their owner", async () => {
  const c = await cloud(), me = await c.signIn("a@b.co"), other = await c.signIn("x@y.co"), clip = Buffer.from("0123456789");
  const put = (id, raw = clip, size = raw.length, token = me.token) => c.call("PUT", `/v1/videos/${id}`, { token, raw, headers: { "content-type": "video/webm", "content-length": String(size) } });
  const bill = (body, sign = pay) => { const raw = JSON.stringify(body), time = String(c.time.now); return c.call("POST", "/v1/billing", { raw, headers: { "x-qbo-time": time, "x-qbo-signature": createHmac("sha256", sign).update(`${time}.${raw}`).digest("hex") } }); };
  assert.equal((await put("s1")).body.error, "plan");
  assert.equal((await bill({ email: "a@b.co", plan: "plus", until: c.time.now + 30 * 86400e3 }, "z".repeat(40))).status, 401);
  assert.equal((await bill({ email: "a@b.co", plan: "plus", until: c.time.now + 30 * 86400e3 })).status, 200);
  assert.equal((await put("s1")).status, 200);
  assert.deepEqual((await c.call("GET", "/v1/videos/s1", { token: me.token })).body, clip);
  const part = await c.call("GET", "/v1/videos/s1", { token: me.token, headers: { range: "bytes=2-4" } });
  assert.deepEqual([part.status, part.body.toString(), part.headers.get("content-range")], [206, "234", "bytes 2-4/10"]);
  assert.equal((await c.call("GET", "/v1/videos/s1", { token: other.token })).status, 404);
  assert.equal((await put("s2", clip, 96 * 2 ** 20)).body.error, "large");
  assert.equal((await put("s3", clip, 4)).status, 500, "a file longer than it said is not kept");
  assert.equal((await c.call("GET", "/v1/account", { token: me.token })).body.account.videos.count, 1);
  c.time.now += 31 * 86400e3; await c.app.sweep();
  assert.equal((await put("s4")).body.error, "plan");
  assert.equal((await c.call("GET", "/v1/videos/s1", { token: me.token })).status, 200, "still there to download for a while");
  c.time.now += 61 * 86400e3; await c.app.sweep();
  assert.equal((await c.call("GET", "/v1/videos/s1", { token: me.token })).status, 404);
  await c.end();
});
test("the address can change and the account can go, both with a code", async () => {
  const c = await cloud(), { token } = await c.signIn("a@b.co"); await c.signIn("taken@b.co");
  assert.equal((await c.call("POST", "/v1/account/email", { token, body: { email: "new@b.co" } })).status, 200);
  assert.equal((await c.call("POST", "/v1/account/email/verify", { token, body: { email: "new@b.co", code: c.code() } })).body.account.email, "new@b.co");
  assert.equal(c.mail.outbox.at(-1).to, "a@b.co", "the old address is told");
  await c.call("POST", "/v1/account/email", { token, body: { email: "taken@b.co" } });
  assert.equal((await c.call("POST", "/v1/account/email/verify", { token, body: { email: "taken@b.co", code: c.code() } })).body.error, "taken");
  await c.call("POST", "/v1/sync", { token, body: { records: [category(), record("1", 1)] } });
  assert.equal((await c.call("GET", "/v1/export", { token })).body.records.length, 2);
  assert.equal((await c.call("DELETE", "/v1/account", { token, body: { code: "1" } })).status, 400);
  c.time.now += 60e3; await c.call("POST", "/v1/account/delete/code", { token });
  assert.equal((await c.call("DELETE", "/v1/account", { token, body: { code: c.code() } })).status, 200);
  assert.equal((await c.call("GET", "/v1/account", { token })).status, 401);
  const again = await c.signIn("new@b.co");
  assert.deepEqual((await c.call("POST", "/v1/sync", { token: again.token, body: {} })).body.records, []);
  await c.end();
});

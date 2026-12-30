/* The computer's side of the cloud: who is signed in, and carrying records and recordings both ways.
   Nothing here runs, and the page shows nothing about it, until cloud.json (or CT_CLOUD) says where the
   cloud is. The exchange is described in ../cloud/README.md. */
import { readFile, rm, writeFile } from "node:fs/promises";
import { createReadStream } from "node:fs";
import os from "node:os";
import path from "node:path";
import { Readable } from "node:stream";

const BATCH = 500, BATCH_BYTES = 6 * 2 ** 20, LARGEST_VIDEO = 95 * 2 ** 20;
export const refused = (status, code, message, more) => Object.assign(new Error(message), { status, code, more });
const offline = () => refused(503, "offline", "The cloud cannot be reached. Your solves are safe here and will sync later.");

export async function cloudAddress(appFolder) {
  const text = process.env.CT_CLOUD ?? (await readFile(path.join(appFolder, "cloud.json"), "utf8").then((json) => JSON.parse(json).url, (error) => { if (error.code !== "ENOENT") throw error; }));
  if (!text) return null;
  const url = new URL(text);
  if (url.protocol !== "https:" && !["127.0.0.1", "localhost"].includes(url.hostname)) throw new Error("The cloud address must use https.");
  return url.origin;
}

/* `check` validates what arrives (see `merge` in data-store.mjs); `findVideo(id)` -> { file, mimeType, info } or null. */
export function createCloud({ url, store, folder, check, findVideo }) {
  const keyFile = path.join(folder, "cloud-session.json");
  let session, running = null, last = { at: null, error: null };
  const load = async () => { if (session === undefined) session = await readFile(keyFile, "utf8").then(JSON.parse, () => null); return session; };
  const save = async (next) => { session = next; if (next) await writeFile(keyFile, JSON.stringify(next), { mode: 0o600 }); else await rm(keyFile, { force: true }); };

  async function call(method, where, { body, raw, headers, free = false } = {}) {
    const mine = await load();
    if (!free && !mine) throw refused(401, "signin", "Sign in to sync.");
    let response;
    try {
      response = await fetch(url + where, { method, headers: { ...(mine && !free ? { authorization: `Bearer ${mine.token}` } : {}), ...(body ? { "content-type": "application/json" } : {}), ...headers }, body: raw ?? (body ? JSON.stringify(body) : undefined), duplex: "half", signal: AbortSignal.timeout(raw ? 15 * 60e3 : 60e3) });
    } catch { throw offline(); }
    if (response.ok) return response;
    const answer = await response.json().catch(() => ({}));
    if (response.status === 401 && !free && answer.error === "signin") await save(null);   // signed out from another device
    throw refused(response.status, answer.error || "server", answer.message || "The cloud did not answer as expected.", answer);
  }
  const ask = async (...values) => (await call(...values)).json();
  const known = async (answer) => { if (answer.account) await save({ ...(await load()), account: answer.account.id, email: answer.account.email }); return answer; };

  async function exchange() {
    const { account } = await load() || {};
    if (!account) throw refused(401, "signin", "Sign in to sync.");
    if (await store.meta.get("cloudAccount") !== account) {   // the first time with this account: everything here goes up, everything there comes down
      await store.resend();
      await store.meta.set("cloudCursor", 0);
      await store.meta.set("cloudAccount", account);
    }
    let changed = false, more = true, listening = !Number(await store.meta.get("cloudCursor"));
    while (more) {
      // The first time it only listens, so the empty categories of a new installation give way before anything is sent.
      const waiting = listening ? [] : await store.changes(BATCH), records = [];
      let bytes = 0;
      for (const record of waiting) { bytes += JSON.stringify(record).length; if (records.length && bytes > BATCH_BYTES) break; records.push(record); }
      const answer = await ask("POST", "/v1/sync", { body: { cursor: Number(await store.meta.get("cloudCursor") || 0), records } });
      if (await store.merge(answer.records, check)) changed = true;
      await store.confirm(records);
      await store.meta.set("cloudCursor", answer.cursor);
      more = answer.more || records.length > 0 || listening;
      if (!answer.more) listening = false;
    }
    return changed;
  }
  /* Recordings follow the solves, one at a time, and never hold them back. */
  async function recordings() {
    const { account } = await ask("GET", "/v1/account");
    if (!account.videos.limit) return;
    const { videos } = await ask("GET", "/v1/videos"), there = new Set(videos.map((video) => video.id)), library = await store.read();
    for (const id of await store.removed([...there])) await call("DELETE", `/v1/videos/${id}`);
    for (const category of [...library.categories, ...(library.archivedCategories || [])]) for (const solve of category.solves) {
      if (!solve.video || there.has(solve.id)) continue;
      const video = await findVideo(solve.id);
      if (!video || video.info.size > LARGEST_VIDEO) continue;
      await call("PUT", `/v1/videos/${solve.id}`, { raw: Readable.toWeb(createReadStream(video.file)), headers: { "content-type": video.mimeType, "content-length": String(video.info.size) } });
    }
  }
  let films = null;
  return {
    /* One at a time; asking while one runs waits for it and looks again, so nothing saved meanwhile is left behind. */
    sync() {
      const before = running, mine = (async () => {
        const first = before ? await before.catch(() => ({})) : {};
        try {
          const changed = await exchange();
          last = { at: new Date().toISOString(), error: null };
          films ||= recordings().catch((error) => { last.error = error.message; }).finally(() => { films = null; });
          return { changed: changed || Boolean(first.changed), revision: (await store.read()).revision, ...last };
        } catch (error) { last = { ...last, error: error.message }; throw error; }
        finally { if (running === mine) running = null; }
      })();
      return (running = mine);
    },
    async status() { const mine = await load(); return { available: true, email: mine?.email ?? null, ...last }; },
    account: async () => known(await ask("GET", "/v1/account")),
    code: ({ email }) => ask("POST", "/v1/auth/code", { body: { email }, free: true }),
    async verify({ email, code }) {
      const { token, ...answer } = await ask("POST", "/v1/auth/verify", { body: { email, code, device: os.hostname(), platform: "computer" }, free: true });
      await save({ token, account: answer.account.id, email: answer.account.email });
      return answer;
    },
    async leave() { await call("DELETE", "/v1/auth").catch(() => {}); await save(null); last = { at: null, error: null }; return {}; },
    device: ({ id }) => ask("DELETE", `/v1/devices/${encodeURIComponent(id)}`),
    email: ({ email }) => ask("POST", "/v1/account/email", { body: { email } }),
    emailVerify: async ({ email, code }) => known(await ask("POST", "/v1/account/email/verify", { body: { email, code } })),
    deleteCode: () => ask("POST", "/v1/account/delete/code"),
    async deleteAccount({ code }) { await ask("DELETE", "/v1/account", { body: { code } }); await save(null); await store.meta.set("cloudAccount", ""); last = { at: null, error: null }; return {}; },
    /* A recording made on another device, or null. */
    async video(id, range) { try { return await call("GET", `/v1/videos/${id}`, { headers: range ? { range } : {} }); } catch (error) { if ([401, 404, 503].includes(error.status)) return null; throw error; } },
  };
}

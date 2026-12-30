/* Recordings: for subscribers, one file per solve, only ever handed to their owner. */
import { Failure } from "./http.mjs";
import { MAX_VIDEO_BYTES, planOf, PLANS } from "./plans.mjs";

const KINDS = ["video/webm", "video/mp4"];
export function createVideos({ db, files, clock = Date.now }) {
  const name = (account, id) => `${account}/${id}`;
  const find = async (account, id) => (await db.all("SELECT * FROM videos WHERE account = ? AND id = ?", [account, id]))[0];
  return {
    list: (account) => db.all("SELECT id, size, type, created FROM videos WHERE account = ? ORDER BY created DESC", [account]),
    async put({ account }, id, request) {
      const [owner] = await db.all("SELECT * FROM accounts WHERE id = ?", [account]), room = PLANS[planOf(owner, clock())].videoBytes;
      if (!room) throw new Failure(402, "plan", "Recordings are kept in the cloud with a subscription.");
      const type = (request.headers.get("content-type") || "").split(";")[0].trim().toLowerCase(), size = Number(request.headers.get("content-length"));
      if (!KINDS.includes(type)) throw new Failure(415, "type", "Only WebM and MP4 recordings.");
      if (!Number.isSafeInteger(size) || size <= 0 || !request.body) throw new Failure(411, "length", "The size of the recording is missing.");
      if (size > MAX_VIDEO_BYTES) throw new Failure(413, "large", "That recording is too long to keep in the cloud.");
      const before = await find(account, id);
      // Room is taken and checked in one step, so uploads at the same time cannot go over together.
      const [taken] = await db.all("INSERT INTO videos SELECT ?1, ?2, ?3, ?4, ?5 WHERE (SELECT coalesce(sum(size), 0) FROM videos WHERE account = ?1 AND id != ?2) + ?3 <= ?6 ON CONFLICT(account, id) DO UPDATE SET size = excluded.size, type = excluded.type, created = excluded.created RETURNING id", [account, id, size, type, clock(), room]);
      if (!taken) throw new Failure(413, "full", "There is no room left for more recordings.");
      try { await files.put(name(account, id), request.body, { size, type }); }
      catch (error) {
        if (before) await db.run("UPDATE videos SET size = ?, type = ?, created = ? WHERE account = ? AND id = ?", [before.size, before.type, before.created, account, id]);
        else await db.run("DELETE FROM videos WHERE account = ? AND id = ?", [account, id]);
        throw error;
      }
      return { id, size };
    },
    async get({ account }, id, request) {
      const video = await find(account, id);
      if (!video) throw new Failure(404, "missing", "That recording is not here.");
      const asked = /^bytes=(\d+)-(\d*)$/.exec(request.headers.get("range") || ""), start = asked ? Number(asked[1]) : 0, end = Math.min(asked?.[2] ? Number(asked[2]) : Infinity, video.size - 1);
      if (start > end) return new Response(null, { status: 416, headers: { "content-range": `bytes */${video.size}` } });
      const body = await files.get(name(account, id), asked ? { start, length: end - start + 1 } : null);
      if (!body) throw new Failure(404, "missing", "That recording is not here.");
      return new Response(body, { status: asked ? 206 : 200, headers: { "content-type": video.type, "content-length": String(end - start + 1), "accept-ranges": "bytes", "cache-control": "private, no-store", ...(asked ? { "content-range": `bytes ${start}-${end}/${video.size}` } : {}) } });
    },
    async remove(account, id) { await files.remove([name(account, id)]); await db.run("DELETE FROM videos WHERE account = ? AND id = ?", [account, id]); return {}; },
    async removeAll(account) {
      const all = (await db.all("SELECT id FROM videos WHERE account = ?", [account])).map((row) => name(account, row.id));
      for (let i = 0; i < all.length; i += 500) await files.remove(all.slice(i, i + 500));
      await db.run("DELETE FROM videos WHERE account = ?", [account]);
    },
  };
}

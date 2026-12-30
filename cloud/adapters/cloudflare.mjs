/* The same services on Cloudflare: D1 for accounts, one SQLite Durable Object per library, R2 for recordings. */
import { TABLES } from "../src/accounts.mjs";

/* wrangler d1 migrations would do as well; the tables are few and `IF NOT EXISTS`, so the first request of each Worker makes sure. */
export function d1Database(d1) {
  let ready;
  const start = () => (ready ||= d1.batch(TABLES.map((table) => d1.prepare(table))).catch((error) => { ready = null; throw error; }));
  const step = (query, values = []) => d1.prepare(query).bind(...values);
  return {
    async all(query, values) { await start(); return (await step(query, values).all()).results; },
    async run(query, values) { await start(); await step(query, values).run(); },
    async batch(steps) { await start(); await d1.batch(steps.map(([query, values]) => step(query, values))); },
  };
}
/* Errors do not cross between Workers with their fields, so they travel as answers. */
export function objectLibraries(namespace, Failure) {
  const call = (account, method) => async (...values) => {
    const { result, failure } = await namespace.get(namespace.idFromName(account)).call(method, values);
    if (failure) throw new Failure(failure.status, failure.code, failure.message, failure.more);
    return result;
  };
  return { of: (account) => ({ sync: call(account, "sync"), everything: call(account, "everything"), erase: call(account, "erase") }) };
}
export function r2Files(bucket) {
  return {
    async put(name, body, { size, type }) { await bucket.put(name, body.pipeThrough(new FixedLengthStream(size)), { httpMetadata: { contentType: type } }); },
    async get(name, range) { return (await bucket.get(name, range ? { range: { offset: range.start, length: range.length } } : {}))?.body ?? null; },
    async remove(names) { await bucket.delete(names); },
  };
}
/* Resend's HTTP interface. Another provider is another function with the same `send`. */
export function resendMail({ key, from }) {
  return {
    async send({ to, subject, text, html }) {
      const answer = await fetch("https://api.resend.com/emails", { method: "POST", headers: { authorization: `Bearer ${key}`, "content-type": "application/json" }, body: JSON.stringify({ from, to: [to], subject, text, html }) });
      if (!answer.ok) throw new Error(`The mail provider answered ${answer.status}: ${(await answer.text()).slice(0, 300)}`);
    },
  };
}

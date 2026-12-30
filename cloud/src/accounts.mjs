/* Who is who. There are no passwords: a six-digit code sent by email signs in, creates the account the first
   time, and confirms the two things that cannot be taken lightly (a new address and deleting everything).
   Codes and session keys are only kept as hashes. */
import { Failure } from "./http.mjs";
import { planOf, PLANS, GRACE } from "./plans.mjs";
import * as letters from "./letters.mjs";

export const TABLES = [
  "CREATE TABLE IF NOT EXISTS accounts(id TEXT PRIMARY KEY, email TEXT NOT NULL UNIQUE, created INTEGER NOT NULL, plan TEXT NOT NULL DEFAULT 'free', plan_until INTEGER NOT NULL DEFAULT 0)",
  "CREATE TABLE IF NOT EXISTS codes(key TEXT PRIMARY KEY, hash TEXT NOT NULL, expires INTEGER NOT NULL, tries INTEGER NOT NULL DEFAULT 0, sent INTEGER NOT NULL)",
  "CREATE TABLE IF NOT EXISTS sessions(hash TEXT PRIMARY KEY, id TEXT NOT NULL, account TEXT NOT NULL, device TEXT NOT NULL, platform TEXT NOT NULL, created INTEGER NOT NULL, seen INTEGER NOT NULL)",
  "CREATE INDEX IF NOT EXISTS sessions_account ON sessions(account)",
  "CREATE TABLE IF NOT EXISTS counters(key TEXT PRIMARY KEY, count INTEGER NOT NULL, until INTEGER NOT NULL)",
  "CREATE TABLE IF NOT EXISTS videos(account TEXT NOT NULL, id TEXT NOT NULL, size INTEGER NOT NULL, type TEXT NOT NULL, created INTEGER NOT NULL, PRIMARY KEY(account, id))",
];
const MINUTE = 60e3, HOUR = 60 * MINUTE, DAY = 24 * HOUR;
const CODE_LIFE = 10 * MINUTE, CODE_TRIES = 5, RESEND = 45e3, SESSION_LIFE = 180 * DAY;
const hex = (bytes) => Array.from(new Uint8Array(bytes), (byte) => byte.toString(16).padStart(2, "0")).join("");
const sha = async (text) => hex(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text)));
const text = (value, limit) => (typeof value === "string" ? value.replace(/[\u0000-\u001f\u007f]/g, " ").trim().slice(0, limit) : "");

export function createAccounts({ db, mail, secret, clock = Date.now, random = crypto }) {
  if (!secret || secret.length < 32) throw new Error("The cloud needs a secret of at least 32 characters.");
  let key;
  /* Codes are short, so their hash is keyed: the table alone does not give them away. */
  async function seal(...parts) {
    key ||= await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
    return hex(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(parts.join("\n"))));
  }
  function readEmail(value) {
    const email = text(value, 255).toLowerCase();
    if (email.length > 254 || !/^[^\s@<>(),;:"\\]+@[^\s@.<>(),;:"\\]+(\.[^\s@.<>(),;:"\\]+)+$/.test(email)) throw new Failure(400, "email", "That does not look like an email address.");
    return email;
  }
  /* At most `limit` times in a while; counted in the database so it holds across machines. */
  async function limit(name, limit, span) {
    const now = clock();
    const [{ count }] = await db.all("INSERT INTO counters VALUES(?1, 1, ?2) ON CONFLICT(key) DO UPDATE SET count = CASE WHEN until < ?3 THEN 1 ELSE count + 1 END, until = CASE WHEN until < ?3 THEN excluded.until ELSE until END RETURNING count", [name, now + span, now]);
    if (count > limit) throw new Failure(429, "slow", "Too many tries. Wait a while and try again.");
  }
  function sixDigits() {   // without the slight bias of a plain remainder
    const box = new Uint32Array(1);
    do random.getRandomValues(box); while (box[0] >= 4294000000);
    return String(box[0] % 1000000).padStart(6, "0");
  }
  async function issue(purpose, email, letter) {
    const now = clock(), name = `${purpose} ${email}`, [last] = await db.all("SELECT sent FROM codes WHERE key = ?", [name]);
    if (last && now - last.sent < RESEND) throw new Failure(429, "wait", "A code is already on its way.", { wait: Math.ceil((RESEND - (now - last.sent)) / 1000) });
    await limit(`codes ${email}`, 6, HOUR);
    const code = sixDigits();
    await db.run("INSERT INTO codes VALUES(?, ?, ?, 0, ?) ON CONFLICT(key) DO UPDATE SET hash = excluded.hash, expires = excluded.expires, tries = 0, sent = excluded.sent", [name, await seal(name, code), now + CODE_LIFE, now]);
    try { await mail.send(letter(email, code)); }
    catch (error) { console.error(error); await db.run("DELETE FROM codes WHERE key = ?", [name]); throw new Failure(502, "mail", "The email could not be sent. Try again in a moment."); }
    return { wait: RESEND / 1000 };
  }
  async function redeem(purpose, email, given) {
    const name = `${purpose} ${email}`, code = text(given, 20).replace(/\D/g, "");
    // Counting the try and reading the code are one step, so guesses in parallel are all counted.
    const [row] = await db.all("UPDATE codes SET tries = tries + 1 WHERE key = ? AND tries < ? AND expires > ? RETURNING hash, tries", [name, CODE_TRIES, clock()]);
    if (!row) throw new Failure(400, "expired", "That code is no longer valid. Ask for a new one.");
    const [used] = (await seal(name, code)) === row.hash ? await db.all("DELETE FROM codes WHERE key = ? AND hash = ? RETURNING key", [name, row.hash]) : [];
    if (!used) throw new Failure(400, "code", "That is not the code we sent.", { left: CODE_TRIES - row.tries });
  }
  const load = async (id) => (await db.all("SELECT * FROM accounts WHERE id = ?", [id]))[0];

  return {
    /* The answer is the same whether or not the address has an account. */
    async sendCode(body, address) {
      const email = readEmail(body.email);
      await limit(`ask ${address}`, 30, HOUR);
      return issue("signin", email, letters.signIn);
    },
    async signIn(body, address) {
      const email = readEmail(body.email), now = clock();
      await limit(`try ${address}`, 60, HOUR);
      await redeem("signin", email, body.code);
      await db.run("INSERT INTO accounts(id, email, created) VALUES(?, ?, ?) ON CONFLICT(email) DO NOTHING", [random.randomUUID(), email, now]);
      const [account] = await db.all("SELECT * FROM accounts WHERE email = ?", [email]);
      const token = hex(random.getRandomValues(new Uint8Array(32))), id = random.randomUUID();
      await db.run("INSERT INTO sessions VALUES(?, ?, ?, ?, ?, ?, ?)", [await sha(token), id, account.id, text(body.device, 60) || "A device", text(body.platform, 20) || "other", now, now]);
      return { token, ...(await this.describe({ id, account: account.id })) };
    },
    /* { id, account } behind an Authorization header. */
    async session(header) {
      const token = /^Bearer ([0-9a-f]{64})$/.exec(header || "")?.[1], now = clock();
      const [row] = token ? await db.all("SELECT hash, id, account, seen FROM sessions WHERE hash = ? AND seen > ?", [await sha(token), now - SESSION_LIFE]) : [];
      if (!row) throw new Failure(401, "signin", "Sign in again to keep syncing.");
      if (now - row.seen > HOUR) await db.run("UPDATE sessions SET seen = ? WHERE hash = ?", [now, row.hash]);   // one write an hour is enough to know it is alive
      return { id: row.id, account: row.account };
    },
    async signOut(session, id) { await db.run("DELETE FROM sessions WHERE account = ? AND id = ?", [session.account, id]); return {}; },
    async describe(session) {
      const now = clock(), account = await load(session.account), plan = planOf(account, now);
      const devices = await db.all("SELECT id, device, platform, seen FROM sessions WHERE account = ? AND seen > ? ORDER BY seen DESC", [account.id, now - SESSION_LIFE]);
      const [used] = await db.all("SELECT count(*) AS count, coalesce(sum(size), 0) AS bytes FROM videos WHERE account = ?", [account.id]);
      return { account: { id: account.id, email: account.email, created: account.created, plan, planUntil: plan === "free" ? null : account.plan_until, videos: { ...used, limit: PLANS[plan].videoBytes } }, devices: devices.map((device) => ({ ...device, current: device.id === session.id })) };
    },
    async askNewEmail(session, body) {
      const email = readEmail(body.email);
      if ((await load(session.account)).email === email) throw new Failure(400, "same", "That is already your address.");
      return issue(`email ${session.account}`, email, letters.newAddress);
    },
    async changeEmail(session, body) {
      const email = readEmail(body.email), before = (await load(session.account)).email;
      await redeem(`email ${session.account}`, email, body.code);
      // Only someone who can read mail at the new address gets this far, so it is safe to say it is taken.
      if ((await db.all("SELECT id FROM accounts WHERE email = ?", [email])).length) throw new Failure(409, "taken", "That address already has its own account.");
      await db.run("UPDATE accounts SET email = ? WHERE id = ?", [email, session.account]);
      await mail.send(letters.addressChanged(before, email)).catch((error) => console.error(error));
      return this.describe(session);
    },
    async askDeletion(session) { return issue("delete", (await load(session.account)).email, letters.deletion); },
    async confirmDeletion(session, body) { await redeem("delete", (await load(session.account)).email, body.code); },
    async remove(session) {
      const { email } = await load(session.account);
      await db.batch([["DELETE FROM sessions WHERE account = ?", [session.account]], ["DELETE FROM codes WHERE key = ? OR key = ? OR key LIKE ?", [`signin ${email}`, `delete ${email}`, `email ${session.account} %`]], ["DELETE FROM accounts WHERE id = ?", [session.account]]]);
      await mail.send(letters.deleted(email)).catch((error) => console.error(error));
    },
    /* From the payment provider: { account or email, plan, until }. The same message twice changes nothing. */
    async setPlan({ account, email, plan, until }) {
      if (!(plan in PLANS) || !Number.isFinite(until)) throw new Failure(400, "plan", "Unknown plan.");
      const changed = await db.all("UPDATE accounts SET plan = ?, plan_until = ? WHERE id = ? OR email = ? RETURNING id", [plan, until, account || "", email ? readEmail(email) : ""]);
      if (!changed.length) throw new Failure(404, "account", "No such account.");
      return { account: changed[0].id };
    },
    async sweep() {
      const now = clock();
      await db.batch([["DELETE FROM codes WHERE expires < ?", [now]], ["DELETE FROM sessions WHERE seen < ?", [now - SESSION_LIFE]], ["DELETE FROM counters WHERE until < ?", [now]]]);
    },
    async lapsed() { return (await db.all("SELECT DISTINCT a.id FROM accounts a JOIN videos v ON v.account = a.id WHERE a.plan_until < ?", [clock() - GRACE])).map((row) => row.id); },
  };
}

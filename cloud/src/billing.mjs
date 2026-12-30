/* Turns a payment provider's message into { account or email, plan, until }. Any provider fits behind this:
   check that the message is really theirs, then say who paid and until when. `signed` is the one that comes
   with the project: a body signed with a shared secret, which any small bridge can send. */
import { Failure, readJson } from "./http.mjs";

export const noBilling = { read() { throw new Failure(404, "missing", "Not found."); } };

export function signedBilling(secret, clock = Date.now) {
  if (!secret || secret.length < 32) throw new Error("Billing needs a secret of at least 32 characters.");
  const encoder = new TextEncoder();
  return {
    /* x-qbo-time: ms; x-qbo-signature: hex HMAC-SHA256 of "<time>.<body>" */
    async read(request) {
      const time = request.headers.get("x-qbo-time") || "", given = request.headers.get("x-qbo-signature") || "", body = await readJson(request.clone()), raw = await request.text();
      const key = await crypto.subtle.importKey("raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["verify"]);
      const mark = /^[0-9a-f]{64}$/.test(given) ? Uint8Array.from(given.match(/../g), (pair) => parseInt(pair, 16)) : new Uint8Array(32);
      if (!(await crypto.subtle.verify("HMAC", key, mark, encoder.encode(`${time}.${raw}`))) || Math.abs(clock() - Number(time)) > 5 * 60e3) throw new Failure(401, "signature", "The message could not be verified.");
      return { account: body.account, email: body.email, plan: body.plan, until: body.until };
    },
  };
}

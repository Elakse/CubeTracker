/* The cloud on Cloudflare. What it needs is declared in wrangler.toml; how to set it up, in README.md. */
import { DurableObject } from "cloudflare:workers";
import { createApp } from "./src/app.mjs";
import { noBilling, signedBilling } from "./src/billing.mjs";
import { Failure } from "./src/http.mjs";
import { createLibrary } from "./src/library.mjs";
import { d1Database, objectLibraries, r2Files, resendMail } from "./adapters/cloudflare.mjs";

/* One person's library. An object handles one call at a time, so two devices never write over each other. */
export class Library extends DurableObject {
  constructor(state, env) {
    super(state, env);
    this.library = createLibrary({ all: (query, ...values) => state.storage.sql.exec(query, ...values).toArray(), transaction: (job) => state.storage.transactionSync(job) });
  }
  async call(method, values) {
    try { return { result: this.library[method](...values) }; }
    catch (error) { if (error instanceof Failure) return { failure: { status: error.status, code: error.code, message: error.message, more: error.more } }; throw error; }
  }
}
let app;
const start = (env) => (app ||= createApp({
  db: d1Database(env.ACCOUNTS), libraries: objectLibraries(env.LIBRARIES, Failure), files: r2Files(env.VIDEOS), mail: resendMail({ key: env.MAIL_KEY, from: env.MAIL_FROM }),
  billing: env.BILLING_SECRET ? signedBilling(env.BILLING_SECRET) : noBilling, secret: env.SECRET, origins: (env.ORIGINS || "").split(",").filter(Boolean),
}));
export default {
  fetch: (request, env) => start(env).fetch(request),
  scheduled: (event, env, context) => context.waitUntil(start(env).sweep()),
};

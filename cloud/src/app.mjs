/* The cloud's front door: one function from a web Request to a Response, so the same code runs on this
   computer (local.mjs) and on Cloudflare (worker.mjs). It knows no provider: everything outside arrives in
   `services`, whose shapes are in docs/providers.md. */
import { createAccounts } from "./accounts.mjs";
import { createVideos } from "./videos.mjs";
import { Failure, json, readJson } from "./http.mjs";

const PLAIN = { "cache-control": "no-store", "x-content-type-options": "nosniff", "referrer-policy": "no-referrer" };

export function createApp(services) {
  const accounts = createAccounts(services), videos = createVideos(services), { libraries, billing, origins = [] } = services;
  /* "METHOD /path/:name": [needs an account, handler({ request, session, params, body })] */
  const routes = Object.entries({
    "GET /v1/status": [false, () => ({ service: "QBo cloud", version: 1 })],
    "POST /v1/auth/code": [false, async ({ request }) => accounts.sendCode(await readJson(request), addressOf(request))],
    "POST /v1/auth/verify": [false, async ({ request }) => accounts.signIn(await readJson(request), addressOf(request))],
    "DELETE /v1/auth": [true, ({ session }) => accounts.signOut(session, session.id)],
    "GET /v1/account": [true, ({ session }) => accounts.describe(session)],
    "DELETE /v1/devices/:id": [true, ({ session, params }) => accounts.signOut(session, params.id)],
    "POST /v1/account/email": [true, async ({ request, session }) => accounts.askNewEmail(session, await readJson(request))],
    "POST /v1/account/email/verify": [true, async ({ request, session }) => accounts.changeEmail(session, await readJson(request))],
    "POST /v1/account/delete/code": [true, ({ session }) => accounts.askDeletion(session)],
    "DELETE /v1/account": [true, async ({ request, session }) => {
      await accounts.confirmDeletion(session, await readJson(request));
      // What people made goes first: if something fails here, the account is still there to try again.
      await videos.removeAll(session.account);
      await libraries.of(session.account).erase();
      await accounts.remove(session);
      return {};
    }],
    "POST /v1/sync": [true, async ({ request, session }) => libraries.of(session.account).sync(await readJson(request, 8 * 2 ** 20))],
    "GET /v1/export": [true, async ({ session }) => ({ ...(await accounts.describe(session)), records: await libraries.of(session.account).everything(), videos: await videos.list(session.account) })],
    "GET /v1/videos": [true, async ({ session }) => ({ videos: await videos.list(session.account) })],
    "PUT /v1/videos/:id": [true, ({ request, session, params }) => videos.put(session, params.id, request)],
    "GET /v1/videos/:id": [true, ({ request, session, params }) => videos.get(session, params.id, request)],
    "DELETE /v1/videos/:id": [true, ({ session, params }) => videos.remove(session.account, params.id)],
    "POST /v1/billing": [false, async ({ request }) => accounts.setPlan(await billing.read(request))],
  }).map(([key, [guarded, handle]]) => {
    const [method, path] = key.split(" ");
    return { method, guarded, handle, pattern: new RegExp(`^${path.replace(/:(\w+)/g, "(?<$1>[\\w-]{1,80})")}$`) };
  });

  async function answer(request) {
    const { pathname } = new URL(request.url), here = routes.filter((route) => route.pattern.test(pathname));
    if (!here.length) throw new Failure(404, "missing", "Not found.");
    const route = here.find((entry) => entry.method === request.method);
    if (!route) throw new Failure(405, "method", "Method not allowed.");
    const session = route.guarded ? await accounts.session(request.headers.get("authorization")) : null;
    const result = await route.handle({ request, session, params: route.pattern.exec(pathname).groups || {} });
    return result instanceof Response ? result : json(200, result);
  }
  return {
    async fetch(request) {
      const origin = request.headers.get("origin"), known = origin && origins.includes(origin);
      const cross = known ? { "access-control-allow-origin": origin, vary: "Origin", "access-control-allow-headers": "authorization, content-type", "access-control-allow-methods": "GET, POST, PUT, DELETE", "access-control-max-age": "86400" } : {};
      let response;
      if (request.method === "OPTIONS") response = new Response(null, { status: known ? 204 : 403 });
      else try { response = await answer(request); }
      catch (error) {
        if (!(error instanceof Failure)) { console.error(error); error = new Failure(500, "server", "Something went wrong on our side. Try again in a moment."); }
        response = json(error.status, { error: error.code, message: error.message, ...error.more });
      }
      const headers = new Headers(response.headers);
      for (const [name, value] of Object.entries({ ...PLAIN, ...cross })) if (!headers.has(name)) headers.set(name, value);
      return new Response(response.body, { status: response.status, headers });
    },
    /* Once a day: expired codes, sessions and counters, and recordings whose subscription ended long ago. */
    async sweep() { await accounts.sweep(); for (const account of await accounts.lapsed()) await videos.removeAll(account); },
  };
}
const addressOf = (request) => request.headers.get("cf-connecting-ip") || request.headers.get("x-qbo-address") || "unknown";

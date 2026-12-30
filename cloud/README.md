# QBo cloud

Accounts, sync and recordings. It is finished and tested, and **not connected to anything**: until an address is
given to the apps, they show no trace of it. Nothing here costs money until it is deployed.

Try it on this computer, without choosing or paying for a provider:

1. `node cloud/local.mjs` in one window. Emails, with their codes, are printed there.
2. In `CT/`, create `cloud.json` with `{ "url": "http://127.0.0.1:4180" }` and open QBo again. Settings now has **Sync**.
3. Delete `cloud.json` to go back.

## How it works

| Part | Where |
| --- | --- |
| Routes and errors | `src/app.mjs`, `src/http.mjs` |
| Accounts, codes, sessions, devices | `src/accounts.mjs` |
| One person's library | `src/library.mjs` |
| Recordings, for subscribers | `src/videos.mjs` |
| What each plan allows | `src/plans.mjs` |
| Payment messages | `src/billing.mjs` |
| Emails | `src/letters.mjs` |
| Providers | `adapters/`, explained in [docs/providers.md](docs/providers.md) |
| Entry points | `local.mjs` (this computer), `worker.mjs` (Cloudflare) |
| The apps' side | `CT/cloud-client.mjs` and `CT/assets/account.js`; `android/.../data/Cloud.kt` and `settings/AccountPage.kt` |

**Signing in** has no password. A six-digit code goes to the email, lasts ten minutes and allows five tries. It creates
the account the first time, and it also confirms a new address and the deletion of the account. Codes and session keys
are stored only as hashes. A device that is not used for 180 days has to sign in again.

**Sync** is one call, `POST /v1/sync { cursor, records }`: the device sends what changed and receives what it has not
seen. Records are described in `CT/docs/library-schema.md`. For each one the latest change wins. Every device keeps a
complete copy and works without a connection; the cloud only carries changes. The first time, a device listens before
it speaks, so the empty categories of a new installation give way to the real ones.

**Recordings** are kept only with the `plus` plan (50 GB, at most 95 MB each). When it ends they can still be
downloaded for 60 days, and then they are deleted. They are never public: only their owner's session can read them.

**Leaving**: `GET /v1/export` gives everything stored about a person; `DELETE /v1/account` removes it at once.

## Putting it online (Cloudflare)

1. Create a Cloudflare account and choose the Workers Paid plan. Verify a domain with a mail provider (Resend is ready).
2. In this folder: `npx wrangler login`, `npx wrangler d1 create qbo-accounts` (copy its id into `wrangler.toml`),
   `npx wrangler r2 bucket create qbo-videos`.
3. Set `MAIL_FROM` in `wrangler.toml`, and the secrets with `npx wrangler secret put`: `SECRET` (40 random characters),
   `MAIL_KEY`, and `BILLING_SECRET` once there are payments.
4. `npx wrangler deploy`. It prints the address.
5. Web: put the address in `CT/cloud.json`. Android: `qboCloud=https://…` in `android/gradle.properties`, and build.

Still to decide before opening it to people: the privacy policy and terms, who receives the replies to its emails, and
how the subscription is charged (Google Play requires its own billing inside an Android app).

## Tests

`node --test "cloud/tests/*.test.mjs"` goes through the front door with the local providers. `CT/tests/cloud-sync.test.mjs`
puts two computers on both sides of it. On 2026-12-30 the Worker was also run on Cloudflare's own engine, locally.

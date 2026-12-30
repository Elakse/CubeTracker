# Changing providers

`src/` never names a provider. Everything it needs from outside arrives in `createApp({ … })`, and changing one means
writing another object with the same shape in `adapters/` and passing it from `worker.mjs` or `local.mjs`.

| Service | Shape | Here now | Chosen for production, and why |
| --- | --- | --- | --- |
| `db`: accounts | `all(sql, values)`, `run(sql, values)`, `batch([[sql, values]])`, in SQLite's dialect, with `RETURNING` | `localDatabase`, `d1Database` | Cloudflare D1. Small, read a lot, the same SQL as everywhere else |
| `libraries` | `of(account)` → `sync(body)`, `everything()`, `erase()` | `localLibraries`, `objectLibraries` | A Durable Object with SQLite for each person. Two devices never write over each other, one busy person does not slow the rest, and there is no single database to outgrow |
| `files`: recordings | `put(name, stream, { size, type })`, `get(name, { start, length }?)` → stream or null, `remove(names)` | `localFiles`, `r2Files` | R2. Downloading does not cost extra, which is what makes video expensive elsewhere |
| `mail` | `send({ to, subject, text, html })` | `localMail`, `resendMail` | Resend, or any provider with an HTTP interface |
| `billing` | `read(request)` → `{ account or email, plan, until }`, or an error | `noBilling`, `signedBilling` | Undecided. See below |

`put` must refuse a body that is not exactly `size` bytes long.

## Payments

The only thing the cloud has to know is who paid, for what and until when. Any provider fits: write a `read` that checks
its signature and translates its message. `signedBilling` accepts that translation from a bridge of our own:
`POST /v1/billing` with `x-qbo-time` (ms) and `x-qbo-signature` (hex HMAC-SHA256 of `time.body` with `BILLING_SECRET`).

## What it would cost (prices read in December 2026)

Assuming 1,500 solves a month and 10 MB accumulated per active person: rows written $1 per million after 50 million a
month, SQLite storage $0.20 per GB-month after 5 GB, recordings $0.0185 per GB-month, and $5 a month for the plan.

| Active people | Solves | One subscriber's full 50 GB |
| --- | --- | --- |
| 100 | about $5 | about $0.93 |
| 1,000 | about $6 | about $0.93 |
| 10,000 | about $24, plus requests | about $0.93 |

Check <https://developers.cloudflare.com/durable-objects/platform/pricing/> and <https://developers.cloudflare.com/r2/pricing/>
again before setting a price for the subscription.

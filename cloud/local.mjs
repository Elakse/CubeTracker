/* The whole cloud on this computer, to try it before choosing or paying for anything:  node cloud/local.mjs
   Emails are printed here. Data goes to cloud/.data. */
import http from "node:http";
import { randomBytes } from "node:crypto";
import { mkdirSync } from "node:fs";
import { readFile, writeFile } from "node:fs/promises";
import path from "node:path";
import { Readable } from "node:stream";
import { fileURLToPath } from "node:url";
import { createApp } from "./src/app.mjs";
import { noBilling, signedBilling } from "./src/billing.mjs";
import { localDatabase, localFiles, localLibraries, localMail } from "./adapters/local.mjs";

const folder = path.resolve(process.env.QBO_CLOUD_DATA || path.join(path.dirname(fileURLToPath(import.meta.url)), ".data")), port = Number(process.env.QBO_CLOUD_PORT || 4180);
mkdirSync(folder, { recursive: true });
const secretFile = path.join(folder, "secret");
const secret = await readFile(secretFile, "utf8").catch(async () => { const made = randomBytes(32).toString("hex"); await writeFile(secretFile, made, { mode: 0o600 }); return made; });
const app = createApp({ db: localDatabase(path.join(folder, "accounts.db")), libraries: localLibraries(path.join(folder, "libraries")), files: localFiles(path.join(folder, "videos")), mail: localMail(folder), billing: process.env.QBO_BILLING_SECRET ? signedBilling(process.env.QBO_BILLING_SECRET) : noBilling, secret });

http.createServer(async (req, res) => {
  const body = ["GET", "HEAD"].includes(req.method) ? undefined : Readable.toWeb(req), headers = new Headers();
  for (let i = 0; i < req.rawHeaders.length; i += 2) headers.append(req.rawHeaders[i], req.rawHeaders[i + 1]);
  headers.set("x-qbo-address", req.socket.remoteAddress || "local"); headers.delete("cf-connecting-ip");
  const response = await app.fetch(new Request(`http://localhost:${port}${req.url}`, { method: req.method, headers, body, duplex: "half" }));
  res.writeHead(response.status, Object.fromEntries(response.headers));
  if (response.body) Readable.fromWeb(response.body).on("error", () => res.destroy()).pipe(res); else res.end();
}).listen(port, "127.0.0.1", () => console.log(`QBo cloud is trying itself out at http://127.0.0.1:${port}\nData: ${folder}\nEmails are printed here.`));

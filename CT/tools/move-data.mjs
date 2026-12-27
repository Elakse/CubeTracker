/* Moves CubeTracker's data (solves, CSV files, backups and videos) to another folder, so a
   sync program such as OneDrive stops re-uploading it after every solve.

     node tools/move-data.mjs [folder] [--yes]      default: "CubeTracker data" in your user folder

   Everything is copied and checked first. Only then does data-location.json point the app at
   the new folder. The originals are never touched: delete them yourself once you are happy. */
import { copyFile, mkdir, readFile, readdir, stat, statfs, utimes } from "node:fs/promises";
import { createReadStream } from "node:fs";
import { createHash } from "node:crypto";
import { createInterface } from "node:readline/promises";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { atomic, dataFolder, JOURNAL, LOCATION, MANIFEST } from "../data-store.mjs";

const app = path.resolve(path.dirname(fileURLToPath(import.meta.url)), ".."),
  args = process.argv.slice(2),
  target = path.resolve(args.find((arg) => !arg.startsWith("--")) || path.join(os.homedir(), "CubeTracker data"));
const info = (file) => stat(file).catch((error) => { if (error.code === "ENOENT") return null; throw error; });
const size = (bytes) => bytes >= 2 ** 30 ? `${(bytes / 2 ** 30).toFixed(1)} GB` : `${Math.max(0.1, bytes / 2 ** 20).toFixed(1)} MB`;
const hash = async (file) => { const sum = createHash("sha256"); for await (const part of createReadStream(file)) sum.update(part); return sum.digest("hex"); };

async function plan(source) {
  const library = JSON.parse(await readFile(path.join(source, MANIFEST), "utf8")), files = [];
  const add = async (name) => { const at = await info(path.join(source, name)); if (at?.isFile()) files.push({ name, bytes: at.size, time: at.mtime }); };
  await add(MANIFEST);
  await add(JOURNAL);
  for (const category of library.categories) if (category.file) await add(category.file);
  for (const folder of ["backups", "videos"])
    for (const name of await readdir(path.join(source, folder)).catch(() => []))
      if (folder === "videos" || name.endsWith(".csv.bak")) await add(path.join(folder, name));
  return files;
}

async function main() {
  const source = await dataFolder(app);
  if (path.relative(source, target) === "") throw new Error(`Your data is already in ${target}`);
  if (/[\\/]OneDrive/i.test(target)) throw new Error("That folder is inside OneDrive too. Choose one outside it.");
  if (await fetch("http://127.0.0.1:4173/api/status", { signal: AbortSignal.timeout(1500) }).then((res) => res.ok, () => false) && !process.env.CT_MOVE_TEST)
    throw new Error("CubeTracker is still running. Open Stop CubeTracker.cmd first, then try again.");
  const files = await plan(source), total = files.reduce((sum, file) => sum + file.bytes, 0), existing = await info(path.join(target, MANIFEST));
  if (existing && await hash(path.join(target, MANIFEST)) !== await hash(path.join(source, MANIFEST)))
    throw new Error(`${target} already holds a different CubeTracker library. Choose another folder.`);
  console.log(`\nFrom  ${source}\nTo    ${target}\n\n${files.length.toLocaleString("en")} files, ${size(total)}. The originals stay where they are.`);
  if (!args.includes("--yes")) {
    const ask = createInterface({ input: process.stdin, output: process.stdout });
    const answer = await ask.question("\nType yes to start: ");
    ask.close();
    if (!/^y(es)?$/i.test(answer.trim())) { console.log("Nothing was changed."); return; }
  }
  await mkdir(target, { recursive: true });
  const disk = await statfs(target);
  if (disk.bavail * disk.bsize < total * 1.02) throw new Error(`Not enough free space: ${size(total)} needed.`);
  let done = 0, shown = 0;
  for (const file of files) {
    const from = path.join(source, file.name), to = path.join(target, file.name), there = await info(to);
    // A video that already arrived in an interrupted run is not copied twice.
    const kept = file.name.startsWith("videos") && there?.size === file.bytes && Math.abs(there.mtimeMs - file.time.getTime()) < 2000;
    if (!kept) {
      await mkdir(path.dirname(to), { recursive: true });
      await copyFile(from, to);
      if ((await stat(to)).size !== file.bytes) throw new Error(`${file.name} did not copy completely. Nothing was switched; run this again.`);
      if (!file.name.startsWith("videos") && await hash(from) !== await hash(to)) throw new Error(`${file.name} does not match its copy. Nothing was switched; run this again.`);
      await utimes(to, file.time, file.time);
    }
    done += file.bytes;
    if (Date.now() - shown > 500) { shown = Date.now(); process.stdout.write(`\r${String(Math.floor((done / (total || 1)) * 100)).padStart(3)} %  ${size(done)} of ${size(total)}      `); }
  }
  await atomic(path.join(app, LOCATION), JSON.stringify({ path: target }, null, 2) + "\n");
  console.log(`\r100 %                                  \n\nDone. CubeTracker now keeps your data in\n  ${target}\n\nOpen Start CubeTracker.cmd and look around. Once everything is there, you can delete the old\nvideos folder, the CSV files and ${MANIFEST} from\n  ${source}\n\nThis folder is no longer backed up by a sync program, so copy it somewhere now and then.`);
}
main().catch((error) => { console.error(`\n${error.message}`); process.exitCode = 1; });

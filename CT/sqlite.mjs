/* SQLite comes with Node (22.5 or later). One place to load it, and one clear message when it is missing. */
const quiet = process.emitWarning;
process.emitWarning = (warning, ...rest) => { if (!String(warning?.message || warning).includes("SQLite is an experimental")) quiet.call(process, warning, ...rest); };
let loaded;
try { loaded = await import("node:sqlite"); }
catch { throw new Error(`QBo needs Node.js 22.13 or later to keep your solves, and this is ${process.version}. Install the current version from https://nodejs.org and open QBo again. Your solves have not been touched.`); }
export const { DatabaseSync } = loaded;

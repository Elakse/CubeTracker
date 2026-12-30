const { test } = require("node:test"), assert = require("node:assert/strict"), fs = require("node:fs"), path = require("node:path"), vm = require("node:vm");
const C = require("../assets/core.js"), assets = path.join(__dirname, "../assets");
test("scrambles are secure, exact, and never a turn away from solved", () => {
  const out = [], box = { crypto: globalThis.crypto, postMessage: (message) => out.push(message), console }; box.self = box.globalThis = box; vm.createContext(box);
  let secure = 0;
  box.importScripts = (...files) => { for (const file of files) vm.runInContext(fs.readFileSync(path.join(assets, file), "utf8"), box); if (box.CT) { const real = box.CT.secureRandom; box.CT.secureRandom = () => { secure++; return real(); }; } };
  vm.runInContext(fs.readFileSync(path.join(assets, "scramble-worker.js"), "utf8"), box);
  // The first states offered are too easy: they must be passed over.
  vm.runInContext('{ const real = Cube.random, easy = [new Cube(), new Cube().move("R2")]; Cube.random = () => easy.shift() || real.call(Cube); }', box);
  for (let i = 0; i < 25; i++) box.onmessage();
  assert.equal(out.length, 25); assert.ok(secure > 1000);
  for (const { algorithm, error } of out) { assert.equal(error, undefined); assert.ok(C.tokens(algorithm).length > 10, algorithm); }
  assert.equal(new Set(out.map((m) => m.algorithm)).size, 25);
});
test("blindfolded categories turn the cube to one of 24 positions; the rest never do", () => {
  const seen = new Set(Array.from({ length: 3000 }, () => C.orientationTurns()));
  assert.equal(seen.size, 24);
  const centres = new Set([...seen].map((turns) => { const cube = new C.Cube().apply(turns); return JSON.stringify(C.FACES ? cube : turns); }));
  assert.equal(centres.size, 24);
  assert.deepEqual(["3BLD", "bld", "3x3 Blindfolded", "MBLD"].map(C.isBlindfolded), [true, true, true, true]);
  assert.deepEqual(["3x3", "OH 3x3", "Blinding speed", "Doubled", ""].map(C.isBlindfolded), [false, false, false, false, false]);
});

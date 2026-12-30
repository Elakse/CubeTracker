/* The 2x2 and the 4x4: the engine at every size, and their scrambles. */
const { test } = require("node:test"), assert = require("node:assert/strict");
const fs = require("node:fs"), path = require("node:path"), vm = require("node:vm");
const C = require("../assets/core.js"), T = require("../assets/scramble-2x2.js");
const cube = (size, moves = "") => new C.Cube(size).apply(moves);

test("turns keep every size whole, undo themselves and take four to come round", () => {
  for (const size of [2, 3, 4]) {
    const solved = cube(size).signature();
    assert.equal(solved.length, 6 * size * size);
    for (const move of ["U", "R", "F", "D", "L", "B", ...(size > 2 ? ["Uw", "Rw", "Fw", "Lw"] : []), "x", "y", "z"]) {
      assert.equal(cube(size, `${move} ${move} ${move} ${move}`).signature(), solved, `${size} ${move}`);
      assert.equal(cube(size, `${move} ${C.inverse(move)}`).signature(), solved);
      assert.notEqual(cube(size, move).signature(), solved);
    }
    const mixed = size === 3 ? C.scramble() : C.randomTurns(size), counts = {};
    for (const c of cube(size, mixed).signature()) counts[c] = (counts[c] || 0) + 1;
    assert.deepEqual(Object.values(counts), Array(6).fill(size * size));
    assert.equal(cube(size, `${mixed} ${C.inverse(mixed)}`).signature(), solved);
  }
});
test("a corner of the 2x2 and of the 4x4 moves as on the 3x3", () => {
  const corners = (size, moves) => { const f = cube(size, moves).facelets(), n = size * size; return Object.values(f).map((face) => [face[0], face[size - 1], face[n - size], face[n - 1]].join("")).join(" "); };
  for (let i = 0; i < 50; i++) { const moves = C.randomTurns(2); assert.equal(corners(2, moves), corners(3, moves)); assert.equal(corners(4, moves), corners(3, moves)); }
});
test("a wide turn on the 4x4 carries two layers", () => {
  const f = cube(4, "Rw").facelets();
  assert.deepEqual(f.U.slice(0, 4), ["U", "U", "F", "F"]);
  assert.deepEqual(cube(4, "R").facelets().U.slice(0, 4), ["U", "U", "U", "F"]);
});
test("the 2x2's distances are the known ones", () => {
  const counts = Array(12).fill(0);
  for (const d of T.distances()) counts[d]++;
  assert.deepEqual(counts, [1, 9, 54, 321, 1847, 9992, 50136, 227536, 870072, 1887748, 623800, 2644]);
});
test("2x2 scrambles have eleven turns, never repeat a face, and reach the state they stand for", () => {
  const seen = new Set();
  for (let i = 0; i < 300; i++) {
    const scramble = T.scramble(C.secureRandom), moves = scramble.split(" ");
    assert.equal(moves.length, 11, scramble);
    moves.slice(1).forEach((m, k) => assert.notEqual(m[0], moves[k][0], scramble));
    const mixed = cube(2, scramble);
    assert.ok(!C.isSolved(mixed));
    // The solver's idea of a turn is the engine's: nothing under four turns gets through.
    for (const a of ["U", "R", "F"]) for (const x of ["", "2", "'"]) assert.ok(!C.isSolved(cube(2, `${scramble} ${a}${x}`)), scramble);
    seen.add(scramble);
  }
  assert.ok(seen.size > 295);
});
test("the solver and the engine agree on how far a state is", () => {
  const turns = ["U", "R", "F"].flatMap((f) => [f, `${f}2`, `${f}'`]), found = new Map([[cube(2).signature(), 0]]);
  for (let depth = 1, edge = [""]; depth <= 4; depth++) {
    const next = [];
    for (const moves of edge) for (const turn of turns) {
      const path = `${moves} ${turn}`.trim(), key = cube(2, path).signature();
      if (found.has(key)) continue;
      found.set(key, depth); next.push(path); assert.equal(T.distanceOf(path), depth, path);
    }
    edge = next;
  }
  assert.equal(found.size, 1 + 9 + 54 + 321 + 1847);
  for (let i = 0; i < 200; i++) assert.ok(!(found.get(cube(2, T.scramble(C.secureRandom)).signature()) < 4));
});
test("4x4 scrambles reach the random state they stand for, in turns a hand can follow", () => {
  const S = require("../assets/vendor/threephase.js"), box = { console }; box.globalThis = box; vm.createContext(box);
  for (const file of ["cube.js", "solve.js"]) vm.runInContext(fs.readFileSync(path.join(__dirname, "../assets/vendor", file), "utf8"), box);
  vm.runInContext("Cube.initSolver()", box);
  // The solver reads and writes the engine's stickers.
  for (let i = 0; i < 20; i++) { const s = cube(4, C.randomTurns(4)).signature(); assert.equal(S.facelets(S.read(s)), s); }
  const holds = ["", "y", "y2", "y'"].flatMap((b) => ["", "x", "x2", "x'", "z", "z'"].map((a) => `${a} ${b}`));
  for (let i = 0; i < 6; i++) {
    const state = S.randomCube(C.secureRandom), scramble = C.collapse(S.scrambleFor(state, (f) => box.Cube.fromString(f).solve()));
    assert.ok(holds.some((h) => cube(4, `${scramble} ${h}`).signature() === S.facelets(state)), scramble);
    assert.match(scramble, /^(([UDRLFB]|[URF]w)[2']? ?)+$/); assert.ok(scramble.split(" ").length <= 52, scramble);
  }
});
test("random turns never touch the same layer twice along one axis", () => {
  for (const size of [2, 4]) for (let i = 0; i < 200; i++) {
    const moves = C.randomTurns(size).split(" ").map((m) => m.replace(/['2]$/, "")); let axis = "", used = new Set();
    assert.equal(moves.length, size === 2 ? 11 : 40);
    for (const m of moves) { const a = "UD RL FB".split(" ").find((x) => x.includes(m[0])); if (a !== axis) { axis = a; used = new Set(); } assert.ok(!used.has(m)); used.add(m); }
  }
});
test("a name says which cube it is about", () => {
  assert.deepEqual(["2x2", "4×4 slow", "My 4 x 4", "3x3 OH", "OH", "12x24", ""].map(C.puzzleNamed), ["2x2", "4x4", "4x4", "3x3", "3x3", "3x3", "3x3"]);
});

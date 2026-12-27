/* Blind engine: schemes, orientations, memo tracing and checking. */
const test = require("node:test");
const assert = require("node:assert");
const C = require("../assets/core.js");
const B = require("../assets/blind-core.js");

const scheme = (method = "op") => ({ ...B.SPEFFZ, method });
const colors = ["U", "D", "F", "B", "R", "L"];
const opposite = { U: "D", D: "U", F: "B", B: "F", R: "L", L: "R" };

test("Speffz letters match the standard scheme", () => {
  const L = B.SPEFFZ.letters;
  assert.equal(L.U0, "A"); assert.equal(L.U8, "C"); assert.equal(L.R0, "M"); assert.equal(L.F2, "J");
  assert.equal(L.U1, "A"); assert.equal(L.U5, "B"); assert.equal(L.U7, "C"); assert.equal(L.D1, "U");
  assert.equal(L.F1, "I"); assert.equal(L.R3, "P"); assert.equal(L.B3, "T");
  assert.ok(B.validateScheme(B.SPEFFZ).ok);
});

test("corner stickers run clockwise and edges pair up", () => {
  assert.deepEqual(B.stickersOf("U8"), ["U8", "R0", "F2"]);
  assert.deepEqual(B.stickersOf("U0"), ["U0", "L0", "B2"]);
  assert.equal(B.partner("U7"), "F1");
});

test("all 24 holds are reachable", () => {
  assert.equal(Object.keys(B.ROTATIONS).length, 24);
  const s = B.scrambled("", "D", "R");
  assert.equal(s.U4, "D"); assert.equal(s.F4, "R");
});

test("scheme validation reports gaps and repeats", () => {
  const letters = { ...B.SPEFFZ.letters, U0: "", U2: "C" };
  const v = B.validateScheme({ letters });
  assert.equal(v.ok, false);
  assert.equal(v.missing.corner, 1);
  assert.ok(v.duplicates.includes("U2") && v.duplicates.includes("U8"));
});

test("pairs split letters and keep parity apart", () => {
  assert.deepEqual(B.pairs("abcde-"), [{ letters: "AB" }, { letters: "CD" }, { letters: "E" }, { parity: true }]);
  assert.deepEqual(B.pairs("a b-cd"), [{ letters: "AB" }, { parity: true }, { letters: "CD" }]);
});

test("traced memos solve 300 random scrambles in every method and many holds", () => {
  let odd = 0;
  for (let i = 0; i < 300; i++) {
    const scramble = C.scramble(), method = Object.keys(B.METHODS)[i % 3];
    const top = colors[i % 6], fronts = colors.filter(c => c !== top && c !== opposite[top]), front = fronts[i % 4];
    const sch = scheme(method), memo = B.solution({ scramble, top, front, scheme: sch });
    if (memo.parity) odd++;
    const result = B.check({ scramble, top, front, scheme: sch, ...memo });
    assert.ok(result.solved, `${method} ${top}${front} ${scramble}: ${memo.edges} / ${memo.corners} ${result.issues}`);
    // Parity may sit in either box.
    if (memo.parity) {
      const moved = B.check({ scramble, top, front, scheme: sch, edges: memo.edges.replace("-", ""), corners: "-" + memo.corners });
      assert.ok(moved.solved);
    }
  }
  assert.ok(odd > 50 && odd < 250, "both parities are exercised");
});

test("wrong memos are applied and reported", () => {
  const scramble = "R U R' U' F2 D L2 B U2 R' F D2 L B' U F2", sch = scheme();
  const memo = B.solution({ scramble, scheme: sch });
  const dropped = B.check({ scramble, scheme: sch, edges: memo.edges.slice(1), corners: memo.corners });
  assert.equal(dropped.solved, false);
  assert.ok(dropped.wrong.edge > 0);
  const flipped = memo.parity ? memo.edges.replace("-", "") : memo.edges + "-";
  const parity = B.check({ scramble, scheme: sch, edges: flipped, corners: memo.corners });
  assert.equal(parity.solved, false);
  assert.equal(parity.wrong.edge, 2);
  assert.equal(parity.wrong.corner, 2);
  const bad = B.check({ scramble, scheme: sch, edges: "B?", corners: "" });
  assert.equal(bad.issues.length, 2);
});

test("a solved cube needs an empty memo", () => {
  const r = B.check({ scramble: "R R'", scheme: scheme(), edges: "", corners: "" });
  assert.ok(r.solved);
  assert.deepEqual(B.solution({ scramble: "R R'", scheme: scheme() }), { edges: "", corners: "", parity: false });
});

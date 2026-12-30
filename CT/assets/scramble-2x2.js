/* 2x2 scrambles by the WCA's rules: every state equally likely, none solvable in fewer than four turns.
   The corner at the back, bottom and left never moves, so U, R and F reach all 3,674,160 states. The distance
   of each one to solved is worked out once (well under a second), and scrambles always have eleven turns, so
   their length never tells an easy state from a hard one. */
(function (root) {
  "use strict";
  const PERMUTATIONS = 5040, TWISTS = 729, MIN_TURNS = 4, LENGTH = 11, FACES = ["U", "R", "F"];
  // For each turn, which corner arrives at each place and how much it twists.
  const QUARTERS = [
    { from: [3, 0, 1, 2, 4, 5, 6], twist: [0, 0, 0, 0, 0, 0, 0] },
    { from: [4, 1, 2, 0, 6, 5, 3], twist: [2, 0, 0, 1, 1, 0, 2] },
    { from: [1, 5, 2, 3, 0, 4, 6], twist: [1, 2, 0, 0, 2, 1, 0] },
  ];
  function rank(order) {
    let r = 0;
    for (let i = 0; i < 7; i++) { let smaller = 0; for (let j = i + 1; j < 7; j++) if (order[j] < order[i]) smaller++; r = r * (7 - i) + smaller; }
    return r;
  }
  function unrank(r) {
    const digits = [], left = [0, 1, 2, 3, 4, 5, 6];
    for (let i = 1; i <= 7; i++) { digits.unshift(r % i); r = Math.floor(r / i); }
    return digits.map((d) => left.splice(d, 1)[0]);
  }
  // The seventh twist follows from the other six.
  const packTwist = (t) => t.slice(0, 6).reduce((r, v) => r * 3 + v, 0);
  function unpackTwist(r) {
    const t = Array(7).fill(0);
    for (let i = 5; i >= 0; i--) { t[i] = r % 3; r = Math.floor(r / 3); }
    t[6] = (18 - t.reduce((a, b) => a + b, 0)) % 3;
    return t;
  }
  let tables = null;
  function build() {
    const order = QUARTERS.map(({ from }) => Uint16Array.from({ length: PERMUTATIONS }, (_, r) => { const p = unrank(r); return rank(from.map((i) => p[i])); })),
      twist = QUARTERS.map(({ from, twist: add }) => Uint16Array.from({ length: TWISTS }, (_, r) => { const t = unpackTwist(r); return packTwist(from.map((i, at) => (t[i] + add[at]) % 3)); })),
      distance = new Uint8Array(PERMUTATIONS * TWISTS).fill(255);
    distance[0] = 0;
    for (let depth = 0, found = 1; found; depth++) {
      found = 0;
      for (let state = 0; state < distance.length; state++) {
        if (distance[state] !== depth) continue;
        for (let face = 0; face < 3; face++) for (let turns = 0, next = state; turns < 3; turns++) {
          next = turn(next, face);
          if (distance[next] === 255) { distance[next] = depth + 1; found++; }
        }
      }
    }
    function turn(state, face) { return order[face][Math.floor(state / TWISTS)] * TWISTS + twist[face][state % TWISTS]; }
    return { distance, turn };
  }
  /* A way of exactly `left` turns from this state to solved, never turning one face twice in a row. */
  function way(state, left, last, pick) {
    const { distance, turn } = tables;
    if (!left) return state === 0 ? [] : null;
    const first = pick(9);
    for (let k = 0; k < 9; k++) {
      const move = (first + k * 4) % 9, face = Math.floor(move / 3);
      if (face === last) continue;
      let next = state;
      for (let i = 0; i <= move % 3; i++) next = turn(next, face);
      if (distance[next] > left - 1) continue;
      const rest = way(next, left - 1, face, pick);
      if (rest) return [[face, move % 3], ...rest];
    }
    return null;
  }
  function scramble(random) {
    tables ||= build();
    const pick = (n) => Math.floor(random() * n);
    let state;
    do state = pick(tables.distance.length); while (tables.distance[state] < MIN_TURNS);
    for (let length = LENGTH; ; length++) {
      const solution = way(state, length, -1, pick);
      // The scramble is the solution undone.
      if (solution) return solution.reverse().map(([face, turns]) => FACES[face] + ["'", "2", ""][turns]).join(" ");
    }
  }
  /* How far from solved these turns leave the cube. */
  function distanceOf(moves) {
    tables ||= build();
    let state = 0;
    for (const move of moves.split(" ")) for (let i = 0; i < (move[1] === "2" ? 2 : move[1] ? 3 : 1); i++) state = tables.turn(state, FACES.indexOf(move[0]));
    return tables.distance[state];
  }
  const api = { scramble, distanceOf, distances: () => (tables ||= build()).distance };
  root.CT2x2 = api;
  if (typeof module !== "undefined") module.exports = api;
})(globalThis);

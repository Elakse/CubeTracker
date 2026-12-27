/* Blindfolded memo engine: lettering schemes, methods, memo tracing and checking.
   Pure logic on top of core.js, shared by the Blind screen and tests/blind.test.cjs.

   The model is method-neutral. A letter is a swap between the buffer piece and the
   lettered piece, aimed so the buffer sticker lands on the lettered sticker. That is
   what every method's memo means, whatever algorithm executes it (T-perm, M2,
   3-style commutators). The algorithms' own side effects cancel in pairs, so the only
   thing left over is parity: with an odd number of targets the real cube still has a
   two-edge / two-corner swap that the parity algorithm undoes. A memo is therefore
   checked by applying its swaps and, when the parity marks do not match the target
   count, the method's parity swap on top. */
(function (root) {
  "use strict";
  const C = root.CT || require("./core.js");
  const FACE_ORDER = ["U", "L", "F", "R", "B", "D"];
  // Clockwise from the top-left of each face, as schemes are read and written.
  const CORNER_IDX = [0, 2, 8, 6], EDGE_IDX = [1, 5, 7, 3];
  const PARITY = "-";
  const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];

  // Every sticker position, named by face and index ("U0".."D8"), with its cubie.
  const POS = {};
  for (const face of FACE_ORDER) {
    const f = C.FACES[face];
    for (let idx = 0; idx < 9; idx++) {
      const row = Math.floor(idx / 3), col = idx % 3;
      const p = f.n.map((v, i) => v + (col - 1) * f.right[i] + (row - 1) * f.down[i]);
      const kind = ["center", "center", "edge", "corner"][p.filter(Boolean).length];
      POS[face + idx] = { id: face + idx, face, idx, p, n: f.n, kind, piece: p.join(",") };
    }
  }
  const ALL = Object.keys(POS);
  const byPiece = {};
  for (const id of ALL) (byPiece[POS[id].piece] ||= []).push(id);
  // Edge partner, and the next sticker clockwise around a corner seen from outside.
  const partner = id => byPiece[POS[id].piece].find(o => o !== id);
  const clockwise = id => byPiece[POS[id].piece].find(o => o !== id && dot(cross(POS[id].n, POS[o].n), POS[id].p) < 0);
  const stickersOf = id => POS[id].kind === "edge" ? [id, partner(id)] : [id, clockwise(id), clockwise(clockwise(id))];
  const samePiece = (a, b) => POS[a].piece === POS[b].piece;

  // The order schemes are filled in and cycle breaks are chosen: corners, then edges.
  const ORDER = {
    corner: FACE_ORDER.flatMap(face => CORNER_IDX.map(i => face + i)),
    edge: FACE_ORDER.flatMap(face => EDGE_IDX.map(i => face + i)),
  };
  const LETTERED = [...ORDER.corner, ...ORDER.edge];
  const kindOf = id => POS[id]?.kind;

  const ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWX";
  const speffzLetters = () => {
    const letters = {};
    ORDER.corner.forEach((id, i) => (letters[id] = ALPHA[i]));
    ORDER.edge.forEach((id, i) => (letters[id] = ALPHA[i]));
    return letters;
  };

  // Buffers and the swap each method's parity algorithm performs (held frame).
  const METHODS = {
    op: { label: "Old Pochmann", detail: "Buffers UR · ULB", edgeBuffer: "U5", cornerBuffer: "U0", parity: { edges: ["U3", "U1"], corners: ["U8", "U2"] } },
    m2op: { label: "M2 / OP", detail: "Buffers DF · ULB", edgeBuffer: "D1", cornerBuffer: "U0", parity: { edges: ["U1", "U3"], corners: ["U0", "U2"] } },
    "3style": { label: "3-style", detail: "Buffers UF · UFR", edgeBuffer: "U7", cornerBuffer: "U8", parity: { edges: ["U7", "U5"], corners: ["U8", "U2"] } },
  };
  const SPEFFZ = { id: "speffz", name: "Speffz", builtin: "speffz", method: "op", letters: speffzLetters() };
  const method = scheme => METHODS[scheme?.method] || METHODS.op;
  const buffers = scheme => ({
    edge: scheme?.edgeBuffer && kindOf(scheme.edgeBuffer) === "edge" ? scheme.edgeBuffer : method(scheme).edgeBuffer,
    corner: scheme?.cornerBuffer && kindOf(scheme.cornerBuffer) === "corner" ? scheme.cornerBuffer : method(scheme).cornerBuffer,
  });

  const normalizeLetter = value => String(value ?? "").trim().toUpperCase().slice(0, 1);
  /** Problems that keep a scheme from being used: missing or repeated letters per piece type. */
  function validateScheme(scheme) {
    const problems = [], missing = { corner: 0, edge: 0 }, duplicates = new Set();
    for (const kind of ["corner", "edge"]) {
      const seen = new Map();
      for (const id of ORDER[kind]) {
        const letter = normalizeLetter(scheme.letters?.[id]);
        if (!letter) { missing[kind]++; continue; }
        if (letter === PARITY) { duplicates.add(id); continue; }
        if (seen.has(letter)) { duplicates.add(id); duplicates.add(seen.get(letter)); }
        else seen.set(letter, id);
      }
    }
    if (missing.corner) problems.push(`${missing.corner} corner sticker${missing.corner === 1 ? "" : "s"} without a letter`);
    if (missing.edge) problems.push(`${missing.edge} edge sticker${missing.edge === 1 ? "" : "s"} without a letter`);
    if (duplicates.size) problems.push("Each letter can be used once among corners and once among edges");
    return { ok: !problems.length, problems, missing, duplicates: [...duplicates] };
  }
  const lookup = (scheme, kind) => {
    const map = new Map();
    for (const id of ORDER[kind]) {
      const letter = normalizeLetter(scheme.letters?.[id]);
      if (letter && !map.has(letter)) map.set(letter, id);
    }
    return map;
  };

  // Rotations that take the WCA hold (white up, green front) to any top/front pair.
  // Colors are named by their home face: U white, F green, R red, D yellow, L orange, B blue.
  const ROTATIONS = (() => {
    const map = {};
    for (const tilt of ["", "x", "x2", "x'", "z", "z'"])
      for (const spin of ["", "y", "y2", "y'"]) {
        const seq = [tilt, spin].filter(Boolean).join(" ");
        const f = new C.Cube().apply(seq).facelets();
        map[f.U[4] + f.F[4]] ??= seq;
      }
    return map;
  })();
  const rotation = (top = "U", front = "F") => ROTATIONS[top + front] ?? "";

  /** The cube as colors by position: { U0: "U", ... } where a color is its home face letter. */
  function stateFrom(alg) {
    const f = new C.Cube().apply(alg).facelets(), state = {};
    for (const id of ALL) state[id] = f[POS[id].face][POS[id].idx];
    return state;
  }
  const scrambled = (scramble, top, front) => stateFrom([scramble, rotation(top, front)].filter(s => s && s.trim()).join(" "));
  const homeColor = (state, id) => state[POS[id].face + 4];
  const isSolved = state => ALL.every(id => state[id] === homeColor(state, id));
  const pieceSolved = (state, id) => stickersOf(id).every(s => state[s] === homeColor(state, s));

  function swap(state, a, b) {
    const sa = stickersOf(a), sb = stickersOf(b);
    sa.forEach((s, i) => { const t = state[s]; state[s] = state[sb[i]]; state[sb[i]] = t; });
  }
  function applyParity(state, scheme) {
    const p = method(scheme).parity;
    swap(state, p.edges[0], p.edges[1]);
    swap(state, p.corners[0], p.corners[1]);
  }

  /** Splits typed memo into tokens: letters and parity marks. Spaces are ignored. */
  function tokenize(text) {
    return [...String(text ?? "").toUpperCase()].filter(ch => !/\s/.test(ch));
  }

  /** Runs a memo from the scramble. Wrong memos are still applied so their result can be shown. */
  function check({ scramble, top = "U", front = "F", scheme, edges = "", corners = "" }) {
    const state = scrambled(scramble, top, front), buffer = buffers(scheme), issues = [];
    let parityMarks = 0;
    const run = (text, kind) => {
      const map = lookup(scheme, kind), tokens = tokenize(text), out = [];
      let targets = 0;
      tokens.forEach((token, index) => {
        if (token === PARITY) { parityMarks++; out.push({ token, parity: true }); return; }
        const id = map.get(token);
        if (!id) { issues.push(`${token} is not a${kind === "edge" ? "n edge" : " corner"} letter`); out.push({ token, error: "unknown" }); return; }
        if (samePiece(id, buffer[kind])) { issues.push(`${token} is a sticker of the ${kind} buffer`); out.push({ token, id, error: "buffer" }); return; }
        swap(state, buffer[kind], id);
        targets++;
        out.push({ token, id });
      });
      return { tokens: out, targets };
    };
    const edgeRun = run(edges, "edge"), cornerRun = run(corners, "corner");
    const needsParity = edgeRun.targets % 2 === 1;
    if (parityMarks % 2 !== (needsParity ? 1 : 0)) applyParity(state, scheme);
    const wrong = { edge: 0, corner: 0 };
    for (const kind of ["edge", "corner"])
      for (const id of new Set(ORDER[kind].map(id => POS[id].piece)))
        if (!pieceSolved(state, byPiece[id][0])) wrong[kind]++;
    return {
      solved: isSolved(state) && !issues.length,
      state,
      edges: edgeRun,
      corners: cornerRun,
      parity: { needed: needsParity, written: parityMarks % 2 === 1 },
      wrong,
      issues,
    };
  }

  // One correct memo: follow the buffer's piece home; when the buffer piece comes
  // home early, break into the first unsolved piece in scheme order.
  function trace(state, kind, buffer) {
    const targets = [];
    for (let guard = 0; guard < 40; guard++) {
      const held = stickersOf(buffer).map(s => state[s]);
      const home = ORDER[kind].find(id => {
        const st = stickersOf(id);
        return st.every((s, i) => homeColor(state, s) === held[i]);
      });
      let target = home;
      if (!home || samePiece(home, buffer)) {
        const open = ORDER[kind].find(id => !samePiece(id, buffer) && !pieceSolved(state, id));
        if (!open) break;
        target = open;
      }
      targets.push(target);
      swap(state, buffer, target);
    }
    return targets;
  }
  function solution({ scramble, top = "U", front = "F", scheme }) {
    const state = scrambled(scramble, top, front), buffer = buffers(scheme);
    const letter = id => normalizeLetter(scheme.letters[id]);
    const edges = trace(state, "edge", buffer.edge).map(letter);
    const corners = trace(state, "corner", buffer.corner).map(letter);
    const parity = edges.length % 2 === 1;
    return { edges: edges.join("") + (parity ? PARITY : ""), corners: corners.join(""), parity };
  }

  /** Display groups: letters in pairs, parity marks standing alone where they were typed. */
  function pairs(text) {
    const groups = [];
    let current = [];
    for (const token of tokenize(text)) {
      if (token === PARITY) {
        if (current.length) groups.push({ letters: current.join("") });
        current = [];
        groups.push({ parity: true });
        continue;
      }
      current.push(token);
      if (current.length === 2) { groups.push({ letters: current.join("") }); current = []; }
    }
    if (current.length) groups.push({ letters: current.join("") });
    return groups;
  }

  const api = {
    POS, ALL, ORDER, LETTERED, METHODS, SPEFFZ, PARITY, ROTATIONS,
    partner, clockwise, stickersOf, kindOf, samePiece, buffers, method,
    speffzLetters, validateScheme, normalizeLetter, rotation,
    stateFrom, scrambled, isSolved, tokenize, pairs, check, solution,
  };
  root.CT_BLIND = api;
  if (typeof module !== "undefined") module.exports = api;
})(globalThis);

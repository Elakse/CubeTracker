/* 4x4x4 solver: Tsai's reduction in three phases, then a 3x3x3.
   A JavaScript port of Chen Shuang's TPR-4x4x4-Solver (https://github.com/cs0x7f/TPR-4x4x4-Solver), the solver
   behind the WCA's own scrambles, used under its MIT licence (threephase-LICENSE.txt). The 3x3x3 at the end is
   solved by whatever solver is passed in; the original uses min2phase. */
(function (root) {
  "use strict";
  // Moves: U R F D L B, then the same faces two layers wide; each one as a quarter, a half and three quarters.
  const FACES = "URFDLB", ux1 = 18, fx1 = 24, dx1 = 27, bx3 = 35, dx3 = 29, ux2 = 19, dx2 = 28, rx1 = 21, lx3 = 32;
  const NAMES = [...FACES].flatMap((f) => [f, `${f}2`, `${f}'`]);
  NAMES.push(...[...FACES].flatMap((f) => [`${f}w`, `${f}w2`, `${f}w'`]));
  const MOVES2 = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 19, 21, 22, 23, 25, 28, 30, 31, 32, 34, 36];
  const MOVES3 = [0, 1, 2, 4, 6, 7, 8, 9, 10, 11, 13, 15, 16, 17, 19, 22, 25, 28, 31, 34, 36];
  const third = (m) => Math.floor(m / 3);
  // A move that says nothing new after another: the same face, or opposite faces in the other order.
  const idle = (a, b) => a !== 36 && (third(a) === third(b) || (third(a) % 3 === third(b) % 3 && a > b));
  const idle2 = MOVES2.map((a) => MOVES2.slice(0, 28).map((b) => idle(a, b)));
  const idle3 = MOVES3.map((a) => MOVES3.slice(0, 20).map((b) => idle(a, b)));
  const skips = (table, n) => Array.from({ length: n }, (_, i) => { for (let j = i; j < n; j++) if (!table[i][j]) return j - 1; return n; });
  const skip2 = skips(idle2, 28), skip3 = skips(idle3, 20);

  const Cnk = Array.from({ length: 25 }, () => new Int32Array(25));
  for (let i = 0; i < 25; i++) { Cnk[i][i] = Cnk[i][0] = 1; for (let j = 1; j < i; j++) Cnk[i][j] = Cnk[i - 1][j] + Cnk[i - 1][j - 1]; }
  function swap(arr, a, b, c, d, key) {
    let t;
    if (key === 0) { t = arr[d]; arr[d] = arr[c]; arr[c] = arr[b]; arr[b] = arr[a]; arr[a] = t; }
    else if (key === 1) { t = arr[a]; arr[a] = arr[c]; arr[c] = t; t = arr[b]; arr[b] = arr[d]; arr[d] = t; }
    else { t = arr[a]; arr[a] = arr[b]; arr[b] = arr[c]; arr[c] = arr[d]; arr[d] = t; }
  }
  const parityOf = (arr) => { let p = 0; for (let i = 0; i < arr.length; i++) for (let j = i + 1; j < arr.length; j++) if (arr[i] > arr[j]) p ^= 1; return p; };

  // Which places each move cycles, four at a time.
  const CENTRE_CYCLES = [
    [[0, 1, 2, 3]], [[16, 17, 18, 19]], [[8, 9, 10, 11]], [[4, 5, 6, 7]], [[20, 21, 22, 23]], [[12, 13, 14, 15]],
    [[0, 1, 2, 3], [8, 20, 12, 16], [9, 21, 13, 17]], [[16, 17, 18, 19], [1, 15, 5, 9], [2, 12, 6, 10]],
    [[8, 9, 10, 11], [2, 19, 4, 21], [3, 16, 5, 22]], [[4, 5, 6, 7], [10, 18, 14, 22], [11, 19, 15, 23]],
    [[20, 21, 22, 23], [0, 8, 4, 14], [3, 11, 7, 13]], [[12, 13, 14, 15], [1, 20, 7, 18], [0, 23, 6, 17]],
  ];
  const EDGE_FACES = [
    [[0, 1, 2, 3], [12, 13, 14, 15]], [[11, 15, 10, 19], [23, 3, 22, 7]], [[0, 11, 6, 8], [12, 23, 18, 20]],
    [[4, 5, 6, 7], [16, 17, 18, 19]], [[1, 20, 5, 21], [13, 8, 17, 9]], [[2, 9, 4, 10], [14, 21, 16, 22]],
  ];
  const EDGE_INNER = [[9, 22, 11, 20], [2, 16, 6, 12], [3, 19, 5, 13], [8, 23, 10, 21], [14, 0, 18, 4], [7, 15, 1, 17]];
  const EDGE_CYCLES = [...EDGE_FACES, ...EDGE_FACES.map((c, i) => [...c, EDGE_INNER[i]])];
  const cycle = (arr, cycles, m) => { for (const c of cycles[third(m)]) swap(arr, c[0], c[1], c[2], c[3], m % 3); };
  const moveCentres = (ct, m) => cycle(ct, CENTRE_CYCLES, m);

  // The 48 ways to look at a cube, mirrors included, one step at a time.
  function look(ct, r) {
    if (r === 0) { moveCentres(ct, ux2); moveCentres(ct, dx2); }
    else if (r === 1) { moveCentres(ct, rx1); moveCentres(ct, lx3); }
    else if (r === 2) { swap(ct, 0, 3, 1, 2, 1); swap(ct, 8, 11, 9, 10, 1); swap(ct, 4, 7, 5, 6, 1); swap(ct, 12, 15, 13, 14, 1); swap(ct, 16, 19, 21, 22, 1); swap(ct, 17, 18, 20, 23, 1); }
    else { moveCentres(ct, ux1); moveCentres(ct, dx3); moveCentres(ct, fx1); moveCentres(ct, bx3); }
  }
  function nextLook(ct, j) { look(ct, 0); if (j % 2 === 1) look(ct, 1); if (j % 8 === 7) look(ct, 2); if (j % 16 === 15) look(ct, 3); }

  /* Phase 1: one pair of opposite colours to its pair of faces. */
  const N1 = 15582, RAW1 = 735471;
  const turned1 = new Int32Array(N1 * 36), far1 = new Int8Array(N1), sym2raw1 = new Int32Array(N1), raw2sym1 = new Int32Array(RAW1);
  const symmult = Array.from({ length: 48 }, () => new Uint8Array(48)), symmove = Array.from({ length: 48 }, () => new Uint8Array(36)), syminv = new Uint8Array(48), finish = new Int32Array(48);
  function setChosen(ct, idx) { let r = 8; for (let i = 23; i >= 0; i--) { ct[i] = 0; if (idx >= Cnk[i][r]) { idx -= Cnk[i][r--]; ct[i] = 1; } } }
  function getChosen(ct) { let idx = 0, r = 8; for (let i = 23; i >= 0; i--) if (ct[i] === 1) idx += Cnk[i][r--]; return idx; }
  function initPhase1() {
    const same = (a, b) => { for (let i = 0; i < 24; i++) if (a[i] !== b[i]) return false; return true; };
    const home = Uint8Array.from({ length: 24 }, (_, i) => i), c = home.slice(), d = home.slice();
    for (let i = 0; i < 48; i++) {
      for (let j = 0; j < 48; j++) {
        for (let k = 0; k < 48; k++) { if (same(c, d)) { symmult[i][j] = k; if (k === 0) syminv[i] = j; } nextLook(d, k); }
        nextLook(c, j);
      }
      nextLook(c, i);
    }
    const after = Array.from({ length: 36 }, (_, m) => { const ct = home.slice(); moveCentres(ct, m); return ct; });
    for (let i = 0; i < 48; i++) {
      const held = home.slice(); for (let j = 0; j < syminv[i]; j++) nextLook(held, j);
      for (let m = 0; m < 36; m++) { const ct = held.slice(); moveCentres(ct, m); for (let j = 0; j < i; j++) nextLook(ct, j); symmove[i][m] = after.findIndex((x) => same(x, ct)); }
    }
    const ct = new Uint8Array(24);
    setChosen(ct, 0);
    for (let i = 0; i < 48; i++) { finish[syminv[i]] = getChosen(ct); nextLook(ct, i); }
    raw2sym1.fill(-1);
    for (let i = 0, count = 0; i < RAW1; i++) {
      if (raw2sym1[i] !== -1) continue;
      setChosen(ct, i);
      for (let j = 0; j < 48; j++) { raw2sym1[getChosen(ct)] = count << 6 | syminv[j]; nextLook(ct, j); }
      sym2raw1[count++] = i;
    }
    const moved = new Uint8Array(24);
    for (let i = 0; i < N1; i++) { setChosen(ct, sym2raw1[i]); for (let m = 0; m < 36; m++) { moved.set(ct); moveCentres(moved, m); turned1[i * 36 + m] = raw2sym1[getChosen(moved)]; } }
    far1.fill(-1); far1[0] = 0;
    for (let depth = 0, done = 1; done < N1; depth++) for (let i = 0; i < N1; i++) if (far1[i] === depth) for (let m = 0; m < 27; m++) { const to = turned1[i * 36 + m] >>> 6; if (far1[to] < 0) { far1[to] = depth + 1; done++; } }
  }

  /* Phase 2: the other two pairs to their faces, that first pair halved, and the edges left with the right parity. */
  const N2 = 6435, ct2 = new Uint8Array(16), rl2 = new Uint8Array(8);
  let parity2 = 0;
  const rlTurned = new Uint8Array(70 * 28), ctTurned = new Uint16Array(N2 * 28), far2 = new Int8Array(N2 * 70);
  const ODD2 = new Set([21, 23, 30, 32]);
  function getHalf(arr, top) { let idx = 0, r = 4; for (let i = top; i >= 0; i--) if (arr[i] !== arr[7]) idx += Cnk[i][r--]; return idx; }
  const getrl2 = () => getHalf(rl2, 6) * 2 + parity2;
  function setrl2(idx) { parity2 = idx & 1; idx >>>= 1; let r = 4; rl2[7] = 0; for (let i = 6; i >= 0; i--) if (idx >= Cnk[i][r]) { idx -= Cnk[i][r--]; rl2[i] = 1; } else rl2[i] = 0; }
  function getct2() { let idx = 0, r = 8; for (let i = 14; i >= 0; i--) if (ct2[i] !== ct2[15]) idx += Cnk[i][r--]; return idx; }
  function setct2(idx) { let r = 8; ct2[15] = 0; for (let i = 14; i >= 0; i--) if (idx >= Cnk[i][r]) { idx -= Cnk[i][r--]; ct2[i] = 1; } else ct2[i] = 0; }
  // [array, places]: c is the sixteen centres of the two pairs, r the eight of the first.
  const CYCLES2 = [
    [["c", 0, 1, 2, 3]], [["r", 0, 1, 2, 3]], [["c", 8, 9, 10, 11]], [["c", 4, 5, 6, 7]], [["r", 4, 5, 6, 7]], [["c", 12, 13, 14, 15]],
    [["c", 0, 1, 2, 3], ["r", 0, 5, 4, 1], ["c", 8, 9, 12, 13]], [["r", 0, 1, 2, 3], ["c", 1, 15, 5, 9], ["c", 2, 12, 6, 10]],
    [["c", 8, 9, 10, 11], ["r", 0, 3, 6, 5], ["c", 3, 2, 5, 4]], [["c", 4, 5, 6, 7], ["r", 3, 2, 7, 6], ["c", 11, 10, 15, 14]],
    [["r", 4, 5, 6, 7], ["c", 0, 8, 4, 14], ["c", 3, 11, 7, 13]], [["c", 12, 13, 14, 15], ["r", 1, 4, 7, 2], ["c", 1, 0, 7, 6]],
  ];
  function move2(m) { if (ODD2.has(m)) parity2 ^= 1; for (const [kind, a, b, c, d] of CYCLES2[third(m)]) swap(kind === "c" ? ct2 : rl2, a, b, c, d, m % 3); }
  function initPhase2() {
    for (let i = 0; i < 70; i++) for (let m = 0; m < 28; m++) { setrl2(i); move2(MOVES2[m]); rlTurned[i * 28 + m] = getrl2(); }
    for (let i = 0; i < N2; i++) for (let m = 0; m < 28; m++) { setct2(i); move2(MOVES2[m]); ctTurned[i * 28 + m] = getct2(); }
    far2.fill(-1);
    for (const i of [0, 18, 28, 46, 54, 56]) far2[i] = 0;
    for (let depth = 0, done = 6; done < N2 * 70; depth++) for (let i = 0; i < N2 * 70; i++) {
      if (far2[i] !== depth) continue;
      const ct = Math.floor(i / 70), rl = i % 70;
      for (let m = 0; m < 23; m++) { const to = ctTurned[ct * 28 + m] * 70 + rlTurned[rl * 28 + m]; if (far2[to] < 0) { far2[to] = depth + 1; done++; } }
    }
  }

  /* Phase 3, centres: every face a single colour. */
  const N3 = 29400, ctTurned3 = new Uint16Array(N3 * 20), far3 = new Int8Array(N3);
  const RL_STATES = [0, 9, 14, 23, 27, 28, 41, 42, 46, 55, 60, 69], rlIndex = new Uint8Array(70);
  const ud3 = new Uint8Array(8), rl3 = new Uint8Array(8), fb3 = new Uint8Array(8);
  let parity3 = 0;
  function getct3() {
    let r = 4, idx = 0; const check = fb3[7] ^ ud3[7];
    for (let i = 7; i >= 0; i--) if (rl3[i] !== check) idx += Cnk[i][r--];
    return parity3 + 2 * ((getHalf(ud3, 6) * 35 + getHalf(fb3, 6)) * 12 + rlIndex[idx]);
  }
  function setct3(idx) {
    parity3 = idx & 1; idx >>>= 1;
    let rl = RL_STATES[idx % 12], r = 4; idx = Math.floor(idx / 12);
    for (let i = 7; i >= 0; i--) { rl3[i] = 0; if (rl >= Cnk[i][r]) { rl -= Cnk[i][r--]; rl3[i] = 1; } }
    for (const [arr, value] of [[fb3, idx % 35], [ud3, Math.floor(idx / 35)]]) { let v = value; r = 4; arr[7] = 0; for (let i = 6; i >= 0; i--) if (v >= Cnk[i][r]) { v -= Cnk[i][r--]; arr[i] = 1; } else arr[i] = 0; }
  }
  function move3c(i) {
    if (i >= 14) parity3 ^= 1;
    if (i < 3) swap(ud3, 0, 1, 2, 3, i);
    else if (i === 3) swap(rl3, 0, 1, 2, 3, 1);
    else if (i < 7) swap(fb3, 0, 1, 2, 3, (i - 1) % 3);
    else if (i < 10) swap(ud3, 4, 5, 6, 7, (i - 1) % 3);
    else if (i === 10) swap(rl3, 4, 5, 6, 7, 1);
    else if (i < 14) swap(fb3, 4, 5, 6, 7, (i + 1) % 3);
    else if (i === 14) { swap(ud3, 0, 1, 2, 3, 1); swap(rl3, 0, 5, 4, 1, 1); swap(fb3, 0, 5, 4, 1, 1); }
    else if (i === 15) { swap(rl3, 0, 1, 2, 3, 1); swap(fb3, 1, 4, 7, 2, 1); swap(ud3, 1, 6, 5, 2, 1); }
    else if (i === 16) { swap(fb3, 0, 1, 2, 3, 1); swap(ud3, 3, 2, 5, 4, 1); swap(rl3, 0, 3, 6, 5, 1); }
    else if (i === 17) { swap(ud3, 4, 5, 6, 7, 1); swap(rl3, 3, 2, 7, 6, 1); swap(fb3, 3, 2, 7, 6, 1); }
    else if (i === 18) { swap(rl3, 4, 5, 6, 7, 1); swap(fb3, 0, 3, 6, 5, 1); swap(ud3, 0, 3, 4, 7, 1); }
    else { swap(fb3, 4, 5, 6, 7, 1); swap(ud3, 0, 7, 6, 1, 1); swap(rl3, 1, 4, 7, 2, 1); }
  }
  function initPhase3() {
    RL_STATES.forEach((raw, i) => { rlIndex[raw] = i; });
    for (let i = 0; i < N3; i++) for (let m = 0; m < 20; m++) { setct3(i); move3c(m); ctTurned3[i * 20 + m] = getct3(); }
    far3.fill(-1); far3[0] = 0;
    for (let depth = 0, done = 1; done < N3; depth++) for (let i = 0; i < N3; i++) if (far3[i] === depth) for (let m = 0; m < 17; m++) { const to = ctTurned3[i * 20 + m]; if (far3[to] < 0) { far3[to] = depth + 1; done++; } }
  }
  function centres3(ct, crossed) {
    const a = ct[0] % 3, b = ct[8] % 3, c = ct[16] % 3, parity = (a > b) !== (b > c) !== (a > c) ? 0 : 1;
    for (let i = 0; i < 8; i++) { ud3[i] = third(ct[i]) ^ 1; fb3[i] = third(ct[i + 8]) ^ 1; rl3[i] = third(ct[i + 16]) ^ 1 ^ parity; }
    parity3 = parity ^ crossed;
    return getct3();
  }

  /* Phase 3, edges: every wing beside its partner. Distances modulo 3, two bits each. */
  const SYMS = 1538, RAWS = 20160, STATES = SYMS * RAWS, DEEP = 10;
  const farE = new Int32Array(STATES / 16), sym2rawE = new Int32Array(SYMS), symStateE = new Uint16Array(SYMS), raw2symE = new Int32Array(11880), syminvE = [0, 1, 6, 3, 4, 5, 2, 7];
  const turnE = Array.from({ length: 160 }, () => new Uint8Array(12)), turnO = Array.from({ length: 160 }, () => new Uint8Array(12));
  const FACT = [1, 1, 1, 3, 12, 60, 360, 2520, 20160, 181440, 1814400, 19958400, 239500800];
  const BITS = new Uint8Array(4096); for (let i = 1; i < 4096; i++) BITS[i] = BITS[i >> 1] + (i & 1);
  const farAt = (i) => (farE[i >> 4] >> ((i & 15) << 1)) & 3;
  const setFar = (i, value) => { farE[i >> 4] ^= (3 ^ value) << ((i & 15) << 1); };
  const FACE_CYCLES3 = [[0, 4, 1, 5], [5, 10, 6, 11], [0, 11, 3, 8], [2, 7, 3, 6], [4, 8, 7, 9], [1, 9, 2, 10]];
  const KINDS3 = [[0, 0], [0, 1], [0, 2], [1, 1], [2, 0], [2, 1], [2, 2], [3, 0], [3, 1], [3, 2], [4, 1], [5, 0], [5, 1], [5, 2], [0, 1], [1, 1], [2, 1], [3, 1], [4, 1], [5, 1]];
  const INNER3 = [[9, 11, 8, 10], [1, 3, 0, 2], [5, 7, 4, 6], [8, 10, 9, 11], [0, 2, 1, 3], [4, 6, 5, 7]];
  class Edges {
    constructor() { this.edge = new Uint8Array(12); this.other = new Uint8Array(12); this.temp = new Uint8Array(12); this.standard = true; }
    copy(e) { this.edge.set(e.edge); this.other.set(e.other); this.standard = e.standard; }
    std() {
      const { edge, other, temp } = this;
      for (let i = 0; i < 12; i++) temp[other[i]] = i;
      for (let i = 0; i < 12; i++) { edge[i] = temp[edge[i]]; other[i] = i; }
      this.standard = true;
    }
    get(end) {
      if (!this.standard) this.std();
      let idx = 0, used = 0;
      for (let i = 0; i < end; i++) { const v = this.edge[i]; idx = idx * (12 - i) + v - BITS[used & ((1 << v) - 1)]; used |= 1 << v; }
      return idx;
    }
    set(idx) {
      const left = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11], { edge } = this;
      let parity = 0;
      for (let i = 0; i < 11; i++) { const p = FACT[11 - i], v = Math.floor(idx / p); idx -= v * p; parity ^= v; edge[i] = left[v]; for (let k = v; k < 11 - i; k++) left[k] = left[k + 1]; }
      if ((parity & 1) === 0) edge[11] = left[0]; else { edge[11] = edge[10]; edge[10] = left[0]; }
      for (let i = 0; i < 12; i++) this.other[i] = i;
      this.standard = true;
    }
    /* Reads the wings of a whole cube: each one is named by the place of its partner. */
    read(ep) {
      const { edge, temp } = this, MAP = [0, 2, 4, 6, 1, 3, 7, 5, 8, 9, 10, 11];
      let parity = 1;
      for (let i = 0; i < 12; i++) { temp[i] = i; edge[i] = ep[MAP[i] + 12] % 12; }
      for (let i = 0; i < 12; i++) while (edge[i] !== i) { const t = edge[i]; edge[i] = edge[t]; edge[t] = t; const s = temp[i]; temp[i] = temp[t]; temp[t] = s; parity ^= 1; }
      for (let i = 0; i < 12; i++) edge[i] = temp[ep[MAP[i]] % 12];
      // The partners start square, whatever this object held before (the original leaves them as they were).
      for (let i = 0; i < 12; i++) this.other[i] = i;
      this.standard = true;
      return parity;
    }
    move(m) {
      const [face, key] = KINDS3[m], [a, b, c, d] = FACE_CYCLES3[face], { edge, other } = this;
      this.standard = false;
      swap(edge, a, b, c, d, key); swap(other, a, b, c, d, key);
      if (m >= 14) { const [w, x, y, z] = INNER3[face]; let t = edge[w]; edge[w] = edge[x]; edge[x] = t; t = other[y]; other[y] = other[z]; other[z] = t; }
    }
    cross(x, y) { const t = this.edge[x]; this.edge[x] = this.other[y]; this.other[y] = t; }
    round(a, b, c, d) { const { edge, other } = this, t = other[d]; other[d] = edge[c]; edge[c] = other[b]; other[b] = edge[a]; edge[a] = t; }
    look(r) {
      this.standard = false;
      if (r === 0) { this.move(14); this.move(17); }
      else if (r === 1) { this.round(11, 5, 10, 6); this.round(5, 10, 6, 11); this.round(1, 2, 3, 0); this.round(4, 9, 7, 8); this.round(8, 4, 9, 7); this.round(0, 1, 2, 3); }
      else for (const [x, y] of [[4, 5], [5, 4], [11, 8], [8, 11], [7, 6], [6, 7], [9, 10], [10, 9], [1, 1], [0, 0], [3, 3], [2, 2]]) this.cross(x, y);
    }
    turn(r) { while (r >= 2) { r -= 2; this.look(1); this.look(2); } if (r) this.look(0); }
    state() { const sym = raw2symE[this.get(4)]; this.turn(sym & 7); return (sym >> 3) * RAWS + this.get(10) % RAWS; }
  }
  // The coordinate a state would have after a move and a way of looking at it, without making either.
  function after(edge, mr, end) {
    const other = turnO[mr], from = turnE[mr];
    let idx = 0, used = 0;
    for (let i = 0; i < end; i++) { const v = other[edge[from[i]]]; idx = idx * (12 - i) + v - BITS[used & ((1 << v) - 1)]; used |= 1 << v; }
    return idx;
  }
  const setState = (e, i) => e.set(sym2rawE[Math.floor(i / RAWS)] * RAWS + i % RAWS);
  function neighbour(edge, m) { const sym = raw2symE[after(edge, m << 3, 4)]; return (sym >> 3) * RAWS + after(edge, m << 3 | (sym & 7), 10) % RAWS; }
  function initEdges() {
    const e = new Edges(), f = new Edges(), g = new Edges();
    for (let m = 0; m < 20; m++) for (let r = 0; r < 8; r++) { e.set(0); e.move(m); e.turn(r); turnE[m << 3 | r].set(e.edge); e.std(); turnO[m << 3 | r].set(e.temp); }
    raw2symE.fill(-1); symStateE.fill(0);
    for (let i = 0, count = 0; i < 11880; i++) {
      if (raw2symE[i] !== -1) continue;
      e.set(i * FACT[8]);
      for (let j = 0; j < 8; j++) { const idx = e.get(4); if (idx === i) symStateE[count] |= 1 << j; raw2symE[idx] = count << 3 | syminvE[j]; e.look(0); if (j % 2 === 1) { e.look(1); e.look(2); } }
      sym2rawE[count++] = i;
    }
    farE.fill(-1); setFar(0, 0);
    for (let depth = 0; depth < DEEP - 1; depth++) {
      const now = depth % 3, next = (depth + 1) % 3;
      for (let block = 0; block < STATES; block += 16) {
        let val = farE[block >> 4];
        if (val === -1) continue;
        for (let i = block; i < block + 16; i++, val >>= 2) {
          if ((val & 3) !== now) continue;
          setState(e, i);
          for (let m = 0; m < 17; m++) {
            const sym = raw2symE[after(e.edge, m << 3, 4)], base = (sym >> 3) * RAWS, to = base + after(e.edge, m << 3 | (sym & 7), 10) % RAWS;
            if (farAt(to) !== 3) continue;
            setFar(to, next);
            let twins = symStateE[sym >> 3];
            if (twins === 1) continue;
            f.copy(e); f.move(m); f.turn(sym & 7);
            for (let j = 1; (twins >>= 1) !== 0; j++) if (twins & 1) { g.copy(f); g.turn(j); const twin = base + g.get(10) % RAWS; if (farAt(twin) === 3) setFar(twin, next); }
          }
        }
      }
    }
  }
  function nearE(i, last) { const d = farAt(i); return d === 3 ? DEEP : (d - last + 16) % 3 + last - 1; }
  function distanceE(i) {
    let depth = 0, d = farAt(i); const e = new Edges();
    if (d === 3) return DEEP;
    while (i !== 0) { d = d === 0 ? 2 : d - 1; setState(e, i); for (let m = 0; m < 17; m++) { const to = neighbour(e.edge, m); if (farAt(to) === d) { depth++; i = to; break; } } }
    return depth;
  }

  /* Whole cubes: centres, wings and corners, in the original's numbering. */
  const F = (face, cell) => FACES.indexOf(face) * 16 + cell;
  const CENTRES = [..."UDFBRL"].flatMap((f) => [F(f, 5), F(f, 6), F(f, 10), F(f, 9)]);
  const cell = (name) => F(name[0].toUpperCase(), parseInt(name[1], 16));
  const pairs = (text) => text.split(" ").map((p) => p.match(/../g).map(cell));
  const EDGES = pairs("udf1 u4l1 u2b1 ubr1 ddbe d4le d2fe dbre lbf8 l4b7 rbb8 r4f7 f2ue l2u8 b2u1 r2u7 bdde ldd8 fdd1 rdd7 f4l7 bbl8 b4r7 fbr8");
  const CORNERS = pairs("ufr0f3 ucf0l3 u0l0b3 u3b0r3 d3ffrc d0lffc dcbflc dfrfbc");
  const faceOf = (i) => i >> 4;
  // How the six faces move the corners, worked out from the stickers of each.
  const CORNER_CYCLES = [[0, 1, 2, 3], [0, 3, 7, 4], [0, 4, 5, 1], [4, 7, 6, 5], [1, 5, 6, 2], [2, 6, 7, 3]];
  const CORNER_TWISTS = [[0, 0, 0, 0], [1, 2, 1, 2], [2, 1, 2, 1], [0, 0, 0, 0], [2, 1, 2, 1], [2, 1, 2, 1]];
  const solved = () => ({ ct: Uint8Array.from(CENTRES, faceOf), ep: Uint8Array.from({ length: 24 }, (_, i) => i), cp: Uint8Array.from({ length: 8 }, (_, i) => i), co: new Uint8Array(8) });
  const copyCube = (c) => ({ ct: c.ct.slice(), ep: c.ep.slice(), cp: c.cp.slice(), co: c.co.slice() });
  function moveCube(c, m) {
    moveCentres(c.ct, m); cycle(c.ep, EDGE_CYCLES, m);
    const face = third(m % 18), places = CORNER_CYCLES[face], twist = CORNER_TWISTS[face];
    for (let n = 0; n <= m % 3; n++) {
      const cp = places.map((p) => c.cp[p]), co = places.map((p) => c.co[p]);
      for (let k = 0; k < 4; k++) { const to = (k + 1) % 4; c.cp[places[to]] = cp[k]; c.co[places[to]] = (co[k] + twist[k]) % 3; }
    }
    return c;
  }
  function randomCube(random) {
    const c = solved(), pick = (n) => Math.floor(random() * n), shuffle = (arr) => { for (let i = 0; i < arr.length - 1; i++) { const t = i + pick(arr.length - i), v = arr[i]; arr[i] = arr[t]; arr[t] = v; } };
    shuffle(c.ct); shuffle(c.ep); shuffle(c.cp);
    let sum = 0;
    for (let i = 0; i < 7; i++) sum += c.co[i] = pick(3);
    c.co[7] = (15 - sum) % 3;
    return c;
  }
  /* The 96 stickers as letters, face by face (URFDLB) and row by row. */
  function facelets(c) {
    const f = Array(96);
    CENTRES.forEach((at, i) => { f[at] = c.ct[i]; });
    EDGES.forEach((at, i) => at.forEach((x, k) => { f[x] = faceOf(EDGES[c.ep[i]][k]); }));
    CORNERS.forEach((at, i) => { for (let n = 0; n < 3; n++) f[at[(n + c.co[i]) % 3]] = faceOf(CORNERS[c.cp[i]][n]); });
    return f.map((x) => FACES[x]).join("");
  }
  function read(text) {
    const f = [...text].map((x) => FACES.indexOf(x)), c = solved();
    CENTRES.forEach((at, i) => { c.ct[i] = f[at]; });
    EDGES.forEach(([a, b], i) => { c.ep[i] = EDGES.findIndex(([x, y]) => faceOf(x) === f[a] && faceOf(y) === f[b]); });
    CORNERS.forEach((at, i) => { const o = at.findIndex((x) => f[x] === 0 || f[x] === 3); c.co[i] = o; c.cp[i] = CORNERS.findIndex((home) => home.every((x, n) => faceOf(x) === f[at[(n + o) % 3]])); });
    return c;
  }
  // Reduced, it is a 3x3x3: its 54 stickers in the usual order.
  function reduced(c) {
    const big = facelets(c), KEEP = [0, 1, 3, 4, 5, 7, 12, 13, 15];
    return [...FACES].map((_, f) => KEEP.map((k) => big[f * 16 + k]).join("")).join("");
  }

  let ready = false;
  function init() { if (ready) return; initPhase1(); initPhase2(); initPhase3(); initEdges(); ready = true; }

  const PHASE1_SOLUTIONS = 10000, PHASE2_ATTEMPTS = 500, PHASE2_SOLUTIONS = 100;
  const paired = (ep) => { let seen = 0, parity = false; for (let i = 0; i < 12; i++) { seen |= 1 << ep[i]; parity = parity !== (ep[i] >= 12); } return (seen & (seen >> 12)) === 0 && !parity; };
  const isOdd = (m) => m >= 18 && m % 3 !== 1 ? 1 : 0;

  /* The moves that solve `start`, as { moves, sym }: after the first phase they are written as seen from `sym`. */
  function search(start, solve333) {
    init();
    const startParity = parityOf(start.ep), move1 = [], move2s = [], move3 = [];
    const firsts = [];
    let length1 = 0;
    function first(ct, sym, left, last, depth) {
      if (ct === 0 && left < 5) return left === 0 && endFirst(sym);
      for (let axis = 0; axis < 27; axis += 3) {
        if (axis === last || axis === last - 9 || axis === last - 18) continue;
        for (let power = 0; power < 3; power++) {
          const m = axis + power, to = turned1[ct * 36 + symmove[sym][m]], far = far1[to >>> 6];
          if (far >= left) { if (far > left) break; continue; }
          move1[depth] = m;
          if (first(to >>> 6, symmult[sym][to & 63], left - 1, axis, depth + 1)) return true;
        }
      }
      return false;
    }
    function endFirst(sym) {
      const moves = move1.slice(0, length1); let extra = false;
      if (finish[sym] === 0) { moves.push(fx1, bx3); extra = true; sym = 19; }
      else if (finish[sym] === 12869) { moves.push(ux1, dx3); extra = true; sym = 34; }
      else sym = 0;
      const ct = start.ct.slice(); let odd = startParity;
      for (const m of moves) { moveCentres(ct, m); odd ^= isOdd(m); }
      const at = second(ct, odd);
      firsts.push({ moves, extra, sym, length1, at, value: length1 + far2[at[0] * 70 + at[1]] });
      return firsts.length === PHASE1_SOLUTIONS;
    }
    function second(ct, odd) { for (let i = 0; i < 16; i++) ct2[i] = ct[i] % 3; for (let i = 0; i < 8; i++) rl2[i] = ct[i + 16]; parity2 = odd; return [getct2(), getrl2()]; }
    const views = [2, 0, 1].map((colour) => { const sym = raw2sym1[getChosen(start.ct.map((c) => (c % 3 === colour ? 1 : 0)))]; return [sym >>> 6, sym & 63]; });
    for (length1 = Math.min(...views.map(([ct]) => far1[ct])); ; length1++) if (views.some(([ct, sym]) => far1[ct] <= length1 && first(ct, sym, length1, -1, 0))) break;
    firsts.sort((a, b) => a.value - b.value);
    firsts.length = Math.min(firsts.length, PHASE2_ATTEMPTS);

    const seconds = [], e12 = new Edges(), base = firsts;
    let from = null, length2 = 0;
    function next(ct, rl, left, last, depth) {
      if (ct === 0 && far2[rl] === 0 && left === 0) return endSecond();
      for (let m = 0; m < 23; m++) {
        if (idle2[last][m]) { m = skip2[m]; continue; }
        const ctx = ctTurned[ct * 28 + m], rlx = rlTurned[rl * 28 + m], far = far2[ctx * 70 + rlx];
        if (far >= left) { if (far > left) m = skip2[m]; continue; }
        move2s[depth] = MOVES2[m];
        if (next(ctx, rlx, left - 1, m, depth + 1)) return true;
      }
      return false;
    }
    function endSecond() {
      const moves = [...from.moves, ...move2s.slice(0, length2)], cube = copyCube(start);
      for (const m of moves) moveCube(cube, m);
      if (!paired(cube.ep)) return false;
      const ct = centres3(cube.ct, e12.read(cube.ep) ^ parityOf(cube.cp)), edge = e12.get(10), far = distanceE(e12.state());
      seconds.push({ ...from, moves, cube, ct, edge, far, length: from.length1 + length2, value: from.length1 + length2 + Math.max(far, far3[ct]) });
      return seconds.length === PHASE2_SOLUTIONS;
    }
    for (let longest = 9, found = false; !found; longest++) {
      search2: for (let total = base[0].value; total < 100; total++) for (from of base) {
        if (from.value > total) break;
        length2 = total - from.length1;
        if (length2 <= longest && next(from.at[0], from.at[1], length2, 28, 0)) { found = true; break search2; }
      }
    }
    seconds.sort((a, b) => a.value - b.value);

    const steps = Array.from({ length: 20 }, () => new Edges());
    function last(edge, ct, far, left, before, depth) {
      if (left === 0) return edge === 0 && ct === 0;
      const e = steps[depth].edge; steps[depth].set(edge);
      for (let m = 0; m < 17; m++) {
        if (idle3[before][m]) { m = skip3[m]; continue; }
        const ctx = ctTurned3[ct * 20 + m], farC = far3[ctx];
        if (farC >= left) { if (farC > left && m < 14) m = skip3[m]; continue; }
        const edgex = after(e, m << 3, 10), sym = raw2symE[Math.floor(edgex / RAWS)];
        const farX = nearE((sym >> 3) * RAWS + after(e, m << 3 | (sym & 7), 10) % RAWS, far);
        if (farX >= left) { if (farX > left && m < 14) m = skip3[m]; continue; }
        if (last(edgex, ctx, farX, left - 1, m, depth + 1)) { move3[depth] = MOVES3[m]; return true; }
      }
      return false;
    }
    let end = null, length3 = 0;
    for (let longest = 13; !end; longest++) {
      search3: for (let total = seconds[0].value; total < 100; total++) for (const s of seconds) {
        if (s.value > total) break;
        length3 = total - s.length;
        if (length3 <= longest && s.far <= length3 && last(s.edge, s.ct, s.far, length3, 20, 0)) { end = s; break search3; }
      }
    }
    const moves = [...end.moves, ...move3.slice(0, length3)], { cube } = end;
    for (const m of move3.slice(0, length3)) moveCube(cube, m);
    for (const name of solve333(reduced(cube)).trim().split(/\s+/).filter(Boolean)) { const m = NAMES.indexOf(name); moves.push(m); moveCube(cube, m); }
    return { moves, cube, length1, sym: end.sym, extra: end.extra, first: end.length1 };
  }

  // Dw, Lw and Bw are Uw, Rw and Fw with the whole cube turned: how to look at it afterwards.
  const TURNS = [35, 1, 34, 2, 4, 6, 22, 5, 19];
  function solvedView(ct) { const c = ct.slice(); for (let j = 0; j < 48; j++) { if (CENTRES.every((at, i) => c[i] === faceOf(at))) return j; nextLook(c, j); } return -1; }
  /* A scramble that takes a solved cube to this state, in U R F D L B, Uw Rw Fw only, whichever way it ends up held. */
  function scrambleFor(cube, solve333) {
    const { moves, cube: end, first: before, sym: held, extra } = search(cube, solve333);
    const plain = moves.slice(0, before); let sym = held;
    const seen = (m, keep) => { const n = symmove[sym][m]; if (n < dx1) { keep(n); return; } keep(n - 9); sym = symmult[sym][TURNS[n - dx1]]; };
    for (const m of moves.slice(before + (extra ? 2 : 0))) seen(m, (n) => plain.push(n));
    sym = symmult[syminv[sym]][solvedView(end.ct)];
    const out = [];
    for (const m of plain.reverse()) seen(third(m) * 3 + 2 - m % 3, (n) => out.push(NAMES[n]));
    return out.join(" ");
  }
  const api = { randomCube, facelets, read, scrambleFor };
  root.ThreePhase = api;
  if (typeof module !== "undefined") module.exports = api;
})(globalThis);

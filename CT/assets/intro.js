/* The startup animation: a sticker becomes a face, the face becomes a square Q, the Q turns out to be the piece.
   QBoIntro.play()            once per launch; any key or click skips it. Resolves when the app is in view.
   QBoIntro.play({ again })   always (the Animation studio)
   QBoIntro.draw(ctx, w, h, t, dock)   one frame. It depends on nothing but t, so it can be scrubbed, tested or ported.
   Lengths are in units of the mark: its face is 200 wide, its centre is 0,0 and y points down, as in assets/logo/. */
(function (root) {
  "use strict";
  const AMBER = "#f6ab2b", INK = "#15100a", NIGHT = "#0c0f0d", TAU = Math.PI * 2;
  const T = { grid: .20, turns: .46, ring: 1.12, flood: 1.27, tail: 1.40, word: 1.50, rest: 1.98, become: 2.50, became: 3.02, leave: 3.42, end: 3.98 };
  const clamp = (t, a = 0, b = 1) => Math.min(b, Math.max(a, t)), lerp = (a, b, t) => a + (b - a) * t, at = (t, a, b) => clamp((t - a) / (b - a));
  const out = t => t >= 1 ? 1 : 1 - 2 ** (-10 * t), inout = t => t < .5 ? 16 * t ** 5 : 1 - (-2 * t + 2) ** 5 / 2, soft = t => t * t * (3 - 2 * t), back = (t, k = 1.7) => 1 + (k + 1) * (t - 1) ** 3 + k * (t - 1) ** 2;
  const mix = (a, b, t) => { const p = c => [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16)), x = p(a), y = p(b); return `rgb(${x.map((v, i) => Math.round(lerp(v, y[i], t)))})`; };

  /* ── the two shapes of the tail ── as distances from one point, so either can become the other */
  const HUB = [98, 98], N = 120;
  const around = points => Array.from({ length: N }, (_, i) => {
    const a = i / N * TAU, dx = Math.cos(a), dy = Math.sin(a); let far = 0;
    points.forEach(([x1, y1], j) => { const [x2, y2] = points[(j + 1) % points.length], ax = x1 - HUB[0], ay = y1 - HUB[1], ex = x2 - x1, ey = y2 - y1, d = dx * ey - dy * ex; if (Math.abs(d) < 1e-9) return; const s = (ax * ey - ay * ex) / d, u = (ax * dy - ay * dx) / d; if (s > 0 && u >= 0 && u <= 1) far = Math.max(far, s); });
    return far;
  });
  const curve = (p, list) => list.flatMap(([a, b, c, d, e, f]) => { const from = p, pts = Array.from({ length: 10 }, (_, i) => { const t = (i + 1) / 10, q = 1 - t; return [0, 1].map(k => q ** 3 * from[k] + 3 * q * q * t * [a, b][k] + 3 * q * t * t * [c, d][k] + t ** 3 * [e, f][k]); }); p = [e, f]; return pts; });
  const FOOT = around([[96, 37], ...curve([96, 37], [[118, 25.5, 143, 15.6, 155.2, 19.2], [159.1, 20.4, 163.3, 22.9, 165, 26.8], [169.2, 36.2, 175.5, 133.8, 173.6, 146.4], [172.5, 153.5, 169.6, 159.2, 164.4, 164.4], [159.2, 169.6, 153.5, 172.5, 146.4, 173.6], [133.8, 175.5, 36.2, 169.2, 26.8, 165], [22.9, 163.3, 20.4, 159.1, 19.2, 155.2], [15.6, 143, 25.5, 118, 37, 96]])]);
  const leg = reach => { const w = 31, r = 12, e = reach, f = 14, s = Math.SQRT1_2; return around([[f, -w], [e - r, -w], [e, -w + r], [e, w - r], [e - r, w], [f, w]].map(([u, v]) => [(u - v) * s, (u + v) * s])); };
  function tail(c, k, reach) { const q = leg(reach); c.beginPath(); for (let i = 0; i < N; i++) { const a = i / N * TAU, r = lerp(q[i], FOOT[i], k); c.lineTo(HUB[0] + Math.cos(a) * r, HUB[1] + Math.sin(a) * r); } c.closePath(); c.fill(); }
  const box = (c, x, y, w, h, r) => { c.roundRect(x - w / 2, y - h / 2, Math.max(0, w), Math.max(0, h), Math.min(r, w / 2, h / 2)); };

  /* The Q (k = 0) or the piece (k = 1), or anything between. ground: what shows through the gap. */
  function mark(c, ink, ground, { hole = 0, foot = 0, round = 16, gap = 12, reach = 163, legs = 1 } = {}) {
    c.fillStyle = ink; if (legs > 0) tail(c, foot, lerp(96, reach, legs));
    if (gap > 0) { c.fillStyle = ground; c.beginPath(); box(c, 0, 0, 200 + gap * 2, 200 + gap * 2, round + gap); c.fill(); }
    c.fillStyle = ink; c.beginPath(); box(c, 0, 0, 200, 200, round); if (hole > 0) box(c, 0, 0, hole, hole, hole * .20); c.fill("evenodd");
    if (hole > 0 && legs > 0) { c.save(); c.beginPath(); box(c, 0, 0, hole, hole, hole * .20); c.clip(); c.fillStyle = ink; tail(c, foot, lerp(96, reach, legs)); c.restore(); }   /* the leg crosses the hole, as in any Q */
  }

  /* ── the face ── nine stickers, three quick turns and a spin */
  const S = 58, P = 71, TINTS = ["#ffcf70", "#f6ab2b", "#e8901a", "#f6ab2b", "#ffdf9c", "#f6ab2b", "#ef9d20", "#ffc552", "#f6ab2b"];
  function face(c, t) {
    const born = at(t, 0, .24), spread = i => back(at(t, T.grid + (i % 4) * .018, T.grid + .27 + (i % 4) * .018), 1.3), turn = (a, b) => inout(at(t, a, b));
    const top = turn(.46, .66), side = turn(.60, .80), mid = turn(.74, .94), spin = turn(.86, 1.16), join = out(at(t, T.ring, T.ring + .22)), burst = Math.sin(Math.PI * at(t, .86, 1.16)) * 20;
    c.save(); c.rotate(spin * Math.PI / 2 + (1 - out(born)) * -1.6); const zoom = lerp(2.1, 1, out(born)) * (1 + .16 * Math.sin(Math.PI * at(t, .86, 1.16))) * Math.min(1, born * 6); c.scale(zoom, zoom);
    for (let i = 0; i < 9; i++) {
      const col = i % 3 - 1, row = Math.floor(i / 3) - 1, centre = i === 4, k = centre ? 1 : clamp(spread(i), 0, 1.2); if (!centre && t < T.grid) continue;
      let x = col * P * k, y = row * P * k; const pitch = P + burst; x += col * burst; y += row * burst;
      /* a layer that turns leaves on one side and comes back on the other */
      const slide = row === -1 ? [top * 3 * pitch, 0] : row === 0 && col < 1 ? [-mid * 3 * pitch, 0] : [0, 0]; if (col === 1) { slide[0] = row === -1 ? slide[0] : 0; slide[1] = -side * 3 * pitch; }
      const grow = S * (centre ? 1 - out(at(t, T.ring - .06, T.ring + .10)) : lerp(1, 1.36, join)); if (grow < 3) continue;
      c.fillStyle = mix(TINTS[i], AMBER, Math.max(join, 1 - k)); 
      for (const wrap of [0, 1]) { let px = x + slide[0], py = y + slide[1]; if (wrap) { if (!slide[0] && !slide[1]) continue; px -= Math.sign(slide[0]) * 3 * pitch * (slide[0] ? 1 : 0); py -= Math.sign(slide[1]) * 3 * pitch * (slide[1] ? 1 : 0); }
        const out_ = Math.max(Math.abs(px), Math.abs(py)) - pitch, a = 1 - clamp(out_ / (P * .8)); if (a <= 0) continue; c.beginPath(); box(c, px, py, grow * (.55 + .45 * a), grow * (.55 + .45 * a), lerp(12, 6, join)); c.fill(); }
    }
    c.restore();
  }

  /* the camera starts close and pulls back as the face spins */
  const camera = t => lerp(1.9, 1, inout(at(t, .80, 1.22))) * (1 + .5 * (1 - out(at(t, 0, .4))));
  /* every turn sweeps the whole screen: a band as wide as the layer, running the way it turned */
  function sweeps(c, w, h, t, s) {
    for (const [a, b, across, line, way] of [[.46, .72, true, -1, 1], [.60, .86, false, 1, -1], [.74, 1.00, true, 0, -1]]) {
      const k = at(t, a, b); if (k <= 0 || k >= 1) continue;
      const lead = inout(clamp(k * 1.35)), trail = inout(clamp(k * 1.35 - .35)), size = P * s, long = across ? w : h, from = way > 0 ? trail : 1 - lead, to = way > 0 ? lead : 1 - trail, mid = (across ? h : w) / 2 + line * P * s;
      c.fillStyle = "#2b2110"; if (across) c.fillRect(from * long, mid - size / 2, (to - from) * long, size); else c.fillRect(mid - size / 2, from * long, size, (to - from) * long);
    }
  }

  /* ── one frame ── dock: { x, y, s, ink } centre and scale of the mark in the app's own wordmark, or null */
  function draw(c, w, h, t, dock) {
    const s0 = Math.min(w * .22, h * .36) / 200, em = 251.8, letters = font => { c.font = `800 ${em}px Inter, system-ui, sans-serif`; c.letterSpacing = `${-.06 * em}px`; c.textAlign = "left"; c.textBaseline = "alphabetic"; }, first = 1.158 * em - 100, base = 85;
    letters(); const wide = c.measureText("B").width, all = first + c.measureText("Bo").width, home = -(all - 100) / 2 * 1; /* where the mark's centre goes so the whole word is centred */
    const leave = inout(at(t, T.leave, T.end)), slide = inout(at(t, T.word, T.word + .44)), kick = t < T.tail ? 0 : Math.exp(-(t - T.tail) * 13) * Math.sin((t - T.tail) * 34), punch = t < T.flood ? 0 : Math.exp(-(t - T.flood) * 9) * .16;
    let x = w / 2 + home * s0 * slide - kick * 13 * s0, y = h / 2 - kick * 13 * s0, s = s0 * (1 + punch), ink = INK, ground = AMBER, plate = 1;
    c.clearRect(0, 0, w, h);

    if (t < T.flood) { c.fillStyle = NIGHT; c.fillRect(0, 0, w, h); }
    else if (t < T.leave) {
      /* the hole in the ring is the light: it floods the screen */
      const f = inout(at(t, T.flood - .02, T.flood + .30)); if (f < 1) { c.fillStyle = NIGHT; c.fillRect(0, 0, w, h); }
      if (f < 1) { c.save(); c.translate(w / 2, h / 2); c.scale(s, s); mark(c, AMBER, NIGHT, { hole: 84, round: 40, gap: 0, legs: 0 }); c.restore(); }
      const size = lerp(84 * s0, Math.max(w, h) * 1.25, f); c.beginPath(); box(c, w / 2, h / 2, size, size, size * .16 * (1 - f)); c.fillStyle = AMBER; c.fill(); if (f < 1) { c.save(); c.clip(); }
      word(); if (f < 1) c.restore(); return;
    } else {
      /* the amber draws back to the word, the word goes to its place, and the app is there */
      if (dock) {
        x = lerp(x, dock.x, leave); y = lerp(y, dock.y, leave); s = lerp(s, dock.s, leave); const L = (x - 130 * s) , R = x + (all + 30) * s, U = y - 130 * s, D = y + 204 * s, k = leave; plate = 1 - soft(at(t, T.end - .24, T.end - .04)); ink = mix(INK, dock.ink, soft(at(t, T.end - .24, T.end - .06)));
        c.globalAlpha = plate; c.fillStyle = AMBER; c.beginPath(); c.roundRect(lerp(0, L, k), lerp(0, U, k), lerp(w, R - L, k), lerp(h, D - U, k), lerp(0, 60 * s, k)); c.fill(); c.globalAlpha = 1; ground = null;
      } else { const lift = -h * inout(at(t, T.leave, T.end)); c.translate(0, lift); y = h / 2; c.fillStyle = AMBER; c.fillRect(0, 0, w, h); }
      word(); return;
    }
    const cam = s0 * camera(t); sweeps(c, w, h, t, cam);
    c.save(); c.translate(w / 2, h / 2); c.scale(cam, cam);
    if (t < T.ring + .20) face(c, t);
    const ring = at(t, T.ring + .08, T.ring + .20); if (ring > 0) { c.globalAlpha = soft(ring); mark(c, AMBER, NIGHT, { hole: 84, round: lerp(16, 40, out(at(t, T.ring + .10, T.flood))), gap: 0, legs: 0 }); }
    c.restore();

    function word() {
      const k = at(t, T.become, T.became), close = inout(at(k, 0, .80)), foot = inout(at(k, .12, 1));
      if (t > T.word) {
        letters(); c.save(); c.translate(x, y); c.scale(s, s); c.fillStyle = ink;
        [["B", first, .02], ["o", first + wide, .09]].forEach(([ch, to, late]) => { const g = at(t, T.word + late, T.word + late + .40); if (g <= 0) return; const e = back(out(g), .9), z = lerp(.25, 1, out(g)); c.save(); c.translate(lerp(0, to, e), base); c.scale(z, z); c.fillText(ch, 0, 0); c.restore(); });
        c.restore();
      }
      c.save(); c.translate(x, y); c.scale(s, s);
      if (t > T.word && t < T.word + .5) { c.fillStyle = AMBER; c.beginPath(); box(c, 0, 0, 200, 200, 40); c.fill(); }   /* the letters come out from behind the Q */
      const legs = back(at(t, T.tail, T.tail + .16), 2.2) * (t < T.tail ? 0 : 1);
      const shape = { hole: 84 * (1 - close), foot, round: lerp(40, 16, close), gap: 12 * foot, legs: t < T.tail ? 0 : legs };
      if (ground) mark(c, ink, ground, shape); else piece(c, ink);
      c.restore();
    }
  }
  /* the finished mark with a real gap, for when there is no amber behind it */
  function piece(c, ink) { c.fillStyle = ink; c.save(); c.beginPath(); c.rect(-400, -400, 900, 900); box(c, 0, 0, 224, 224, 28); c.clip("evenodd"); tail(c, 1, 163); c.restore(); c.beginPath(); box(c, 0, 0, 200, 200, 16); c.fill(); }

  /* ── on the page ── */
  const FLAG = "qbo.intro";
  function wanted() {
    if (root.navigator.webdriver || root.matchMedia("(prefers-reduced-motion: reduce)").matches) return false;   /* automated browsers go straight to the app */
    try { if (root.sessionStorage.getItem(FLAG)) return false; if (JSON.parse(root.localStorage.getItem("cubetracker.preferences.v2") || "{}").rewardAnimations === false) return false; } catch { /* no storage: play it */ }
    return true;
  }
  /* where the app draws its own wordmark, if it is on screen */
  function dock() {
    const svg = root.document.querySelector(".brand .qbo-mark"), r = svg?.getBoundingClientRect(); if (!r?.width || r.right < 8 || r.left < 0 || r.top < 0) return null;
    const k = r.width / 274, whole = root.document.querySelector(".brand > span:last-child")?.getClientRects().length; if (!whole) return null;
    return { x: r.left + 100 * k, y: r.top + 100 * k, s: k, ink: `#${root.getComputedStyle(svg).color.match(/\d+/g).slice(0, 3).map(v => (+v).toString(16).padStart(2, "0")).join("")}` };
  }
  async function play({ again = false } = {}) {
    if (!again && !wanted()) return;
    const doc = root.document, canvas = doc.createElement("canvas"), c = canvas.getContext("2d"); canvas.className = "qbo-intro"; canvas.setAttribute("aria-hidden", "true");
    canvas.style.cssText = `position:fixed;inset:0;z-index:999;width:100vw;height:100vh;background:${NIGHT};cursor:pointer`; doc.body.append(canvas);
    try { root.sessionStorage.setItem(FLAG, "1"); } catch { /* then it plays next time too */ }
    const size = () => { const k = Math.min(root.devicePixelRatio || 1, 2); canvas.width = root.innerWidth * k; canvas.height = root.innerHeight * k; }; size(); root.addEventListener("resize", size);
    await Promise.race([doc.fonts.load("800 100px Inter").catch(() => {}), new Promise(r => setTimeout(r, 600))]);
    await new Promise(done => {
      let began = performance.now(), place, over = false;
      /* a key or a click goes straight to the end: the last half second still plays, so the app does not just pop up */
      const skip = e => { if (e.type === "keydown") { e.preventDefault(); e.stopPropagation(); } const t = (performance.now() - began) / 1000; if (t < T.leave) began = performance.now() - (T.leave + .1) * 1000; };
      const word = v => { const el = doc.querySelector(".brand"); if (el) el.style.visibility = v; };
      const stop = () => { if (over) return; over = true; word(""); root.removeEventListener("keydown", skip, true); root.removeEventListener("resize", size); canvas.remove(); done(); };
      root.addEventListener("keydown", skip, true); canvas.addEventListener("pointerdown", skip);
      const frame = () => {
        const t = (performance.now() - began) / 1000; if (t >= T.end) return stop();
        if (t >= T.leave) { if (place === undefined) { place = dock(); canvas.style.background = "none"; if (place) word("hidden"); }   /* one wordmark at a time */ }
        const k = canvas.width / root.innerWidth, blur = t < T.flood ? 8 : t < T.rest ? 5 : 1;
        c.setTransform(1, 0, 0, 1, 0, 0);
        if (blur === 1) { c.setTransform(k, 0, 0, k, 0, 0); draw(c, root.innerWidth, root.innerHeight, t, place); } else smear(c, k, t, blur, place);
        requestAnimationFrame(frame);
      };
      requestAnimationFrame(frame);
    });
  }
  /* several moments within one frame, averaged: what a camera would see */
  let still;
  function smear(c, k, t, n, place) {
    still ||= root.document.createElement("canvas"); if (still.width !== c.canvas.width || still.height !== c.canvas.height) { still.width = c.canvas.width; still.height = c.canvas.height; }
    const o = still.getContext("2d"), e = c.canvas;
    for (let i = 0; i < n; i++) { o.setTransform(k, 0, 0, k, 0, 0); draw(o, e.width / k, e.height / k, Math.max(0, t - i / n * .015), place); c.globalAlpha = 1 / (i + 1); c.drawImage(still, 0, 0); }   /* a running average, so colours stay exact */
    c.globalAlpha = 1;
  }
  root.QBoIntro = { play, draw, smear, wanted, TIMES: T };
})(window);

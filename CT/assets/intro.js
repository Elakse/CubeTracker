/* The startup animation: the Q appears on its own, moves over and lets the letters out from behind it. It closes into the piece, whose
   foot pushes them aside, the finished logo stays for a while, and the face of the piece is a window through which we go into the app.
   QBoIntro.play()            once per launch; any key or click goes straight to the window. Resolves when the app is in view.
   QBoIntro.play({ again })   always (the Animation studio)
   QBoIntro.draw(ctx, w, h, t)   one frame. It depends on nothing but t, so it can be scrubbed, tested or ported.
   Lengths are in units of the mark: its face is 200 wide, its centre is 0,0 and y points down, as in assets/logo/.
   The Android app has the same one, in android/app/.../intro. */
(function (root) {
  "use strict";
  const PINK = "#ff0059", INK = "#121212", TAU = Math.PI * 2;
  const T = { born: .12, out: .51, outside: 1.11, change: 1.46, changed: 2.06, leave: 3.36, end: 4.11 };
  const clamp = (t, a = 0, b = 1) => Math.min(b, Math.max(a, t)), lerp = (a, b, t) => a + (b - a) * t, at = (t, a, b) => clamp((t - a) / (b - a));
  const soft = t => t * t * (3 - 2 * t), ease = t => t < .5 ? 4 * t ** 3 : 1 - (2 - 2 * t) ** 3 / 2, rest = t => 1 - (1 - t) ** 4;

  /* ── the letters ── drawn for this Q, with its strokes and corners; 200 tall on a line at 0 */
  const B = new Path2D("M14 -200H127Q136.91 -200 145.5 -195.04Q154.09 -190.09 159.04 -181.5Q164 -172.91 164 -163V-128Q164 -122.5 162.4 -117.24Q160.8 -111.98 157.75 -107.42Q157.16 -106.55 157.08 -105.51Q157 -104.46 157.44 -103.52Q157.88 -102.57 158.72 -101.95Q165.92 -96.73 169.96 -88.81Q174 -80.89 174 -72V-37Q174 -27.09 169.04 -18.5Q164.09 -9.91 155.5 -4.96Q146.91 0 137 0H14Q10.25 0 7 -1.88Q3.75 -3.75 1.88 -7Q0 -10.25 0 -14V-186Q0 -189.75 1.88 -193Q3.75 -196.25 7 -198.12Q10.25 -200 14 -200ZM64 -160H102Q105.75 -160 109 -158.12Q112.25 -156.25 114.12 -153Q116 -149.75 116 -146V-134Q116 -130.25 114.12 -127Q112.25 -123.75 109 -121.88Q105.75 -120 102 -120H64Q60.25 -120 57 -121.88Q53.75 -123.75 51.88 -127Q50 -130.25 50 -134V-146Q50 -149.75 51.88 -153Q53.75 -156.25 57 -158.12Q60.25 -160 64 -160ZM64 -80H110Q113.75 -80 117 -78.12Q120.25 -76.25 122.12 -73Q124 -69.75 124 -66V-54Q124 -50.25 122.12 -47Q120.25 -43.75 117 -41.88Q113.75 -40 110 -40H64Q60.25 -40 57 -41.88Q53.75 -43.75 51.88 -47Q50 -50.25 50 -54V-66Q50 -69.75 51.88 -73Q53.75 -76.25 57 -78.12Q60.25 -80 64 -80Z");
  const O = new Path2D("M35 -154H131Q140.38 -154 148.5 -149.31Q156.62 -144.62 161.31 -136.5Q166 -128.38 166 -119V-35Q166 -25.62 161.31 -17.5Q156.62 -9.38 148.5 -4.69Q140.38 0 131 0H35Q25.62 0 17.5 -4.69Q9.38 -9.38 4.69 -17.5Q0 -25.62 0 -35V-119Q0 -128.38 4.69 -136.5Q9.38 -144.62 17.5 -149.31Q25.62 -154 35 -154ZM66 -111H100Q104.29 -111 108 -108.86Q111.71 -106.71 113.86 -103Q116 -99.29 116 -95V-59Q116 -54.71 113.86 -51Q111.71 -47.29 108 -45.14Q104.29 -43 100 -43H66Q61.71 -43 58 -45.14Q54.29 -47.29 52.14 -51Q50 -54.71 50 -59V-95Q50 -99.29 52.14 -103Q54.29 -106.71 58 -108.86Q61.71 -111 66 -111Z");
  /* where each letter starts, where the word ends, and how much closer they stand while the Q has its bar and not the foot */
  const FIRST = 198.4, SECOND = 399.4, MIDDLE = (565.4 - 100) / 2, SNUG = 23.3, BASE = 100;

  /* ── the two shapes of the tail ── as distances from one point, so either can become the other */
  const HUB = [98, 98], N = 360;
  const around = points => Array.from({ length: N }, (_, i) => {
    const a = i / N * TAU, dx = Math.cos(a), dy = Math.sin(a); let far = 0;
    points.forEach(([x1, y1], j) => { const [x2, y2] = points[(j + 1) % points.length], ax = x1 - HUB[0], ay = y1 - HUB[1], ex = x2 - x1, ey = y2 - y1, d = dx * ey - dy * ex; if (Math.abs(d) < 1e-9) return; const s = (ax * ey - ay * ex) / d, u = (ax * dy - ay * dx) / d; if (s > 0 && u >= 0 && u <= 1) far = Math.max(far, s); });
    return far;
  });
  const curve = (p, list) => list.flatMap(([a, b, c, d, e, f]) => { const from = p, pts = Array.from({ length: 10 }, (_, i) => { const t = (i + 1) / 10, q = 1 - t; return [0, 1].map(k => q ** 3 * from[k] + 3 * q * q * t * [a, b][k] + 3 * q * t * t * [c, d][k] + t ** 3 * [e, f][k]); }); p = [e, f]; return pts; });
  const FOOT = around([[96, 37], ...curve([96, 37], [[118, 25.5, 143, 15.6, 155.2, 19.2], [159.1, 20.4, 163.3, 22.9, 165, 26.8], [169.2, 36.2, 175.5, 133.8, 173.6, 146.4], [172.5, 153.5, 169.6, 159.2, 164.4, 164.4], [159.2, 169.6, 153.5, 172.5, 146.4, 173.6], [133.8, 175.5, 36.2, 169.2, 26.8, 165], [22.9, 163.3, 20.4, 159.1, 19.2, 155.2], [15.6, 143, 25.5, 118, 37, 96]])]);
  const end = (u, from) => Array.from({ length: 25 }, (_, i) => { const a = (from + i * 7.5) / 360 * TAU; return [u + Math.cos(a) * 32, Math.sin(a) * 32]; });
  const BAR = around([...end(144, -90), ...end(54, 90)].map(([u, v]) => [(u - v) * Math.SQRT1_2, (u + v) * Math.SQRT1_2]));   /* a bar across the corner, round at both ends */
  const tail = k => { const p = new Path2D(); for (let i = 0; i < N; i++) { const a = i / N * TAU, r = lerp(BAR[i], FOOT[i], k); p.lineTo(HUB[0] + Math.cos(a) * r, HUB[1] + Math.sin(a) * r); } p.closePath(); return p; };
  const box = (side, round, p = new Path2D()) => { p.roundRect(-side / 2, -side / 2, side, side, clamp(round, 0, side / 2)); return p; };
  const HOLE = 98, ROUND = 36, RING = box(200, ROUND), Q_TAIL = tail(0), P_TAIL = tail(1);

  /* the Q (k = 0), the piece (k = 1) or anything between, on pink */
  function mark(c, k) {
    const hole = HOLE * (1 - k), foot = k ? tail(k) : Q_TAIL; c.fill(foot);
    const ink = c.fillStyle; if (k) { c.fillStyle = PINK; c.fill(box(200 + 44 * k, lerp(ROUND, 20, k) + 22 * k)); c.fillStyle = ink; }
    const ring = box(200, lerp(ROUND, 20, k)); if (hole > 0) box(hole, hole * .17, ring); c.fill(ring, "evenodd");
    if (k && hole > 0) { c.save(); c.clip(box(hole, hole * .17)); c.fill(foot); c.restore(); }   /* the bar crosses the hole too */
  }
  /* the finished logo, with a real gap: nothing covers what is behind it */
  function logo(c) {
    c.fillStyle = INK; for (const [letter, x] of [[B, FIRST], [O, SECOND]]) { c.save(); c.translate(x, BASE); c.fill(letter, "evenodd"); c.restore(); }
    c.save(); const all = new Path2D(); all.rect(-400, -400, 1400, 900); c.clip(box(244, 42, all), "evenodd"); c.fill(P_TAIL); c.restore(); c.fill(box(200, 20));
  }

  /* ── one frame ── */
  function draw(c, w, h, t) {
    const s = Math.min(w * .25, h * .2) / 200; c.clearRect(0, 0, w, h);
    if (t >= T.leave) return through(c, w, h, at(t, T.leave, T.end), s);
    c.fillStyle = PINK; c.fillRect(0, 0, w, h);
    const k = ease(at(t, T.change, T.changed)), snug = SNUG * (1 - k), out = ease(at(t, T.out, T.outside)), home = MIDDLE - SNUG, rim = t < T.change;
    c.save(); c.translate(w / 2 - MIDDLE * s, h / 2); c.scale(s, s); c.lineJoin = "round"; c.lineWidth = 24; c.strokeStyle = PINK;
    /* from behind the Q, the last one first: a rim of pink keeps each from sticking to the one that covers it */
    if (out > 0) for (const [letter, x, middle] of [[O, SECOND, 83], [B, FIRST, 87]]) {
      const z = lerp(.7, 1, out); c.save(); c.translate(lerp(home + SNUG, x - snug + middle, out), BASE * z); c.scale(z, z); c.translate(-middle, 0);
      if (rim) c.stroke(letter); c.fillStyle = INK; c.fill(letter, "evenodd"); c.restore();
    }
    const born = lerp(.86, 1, rest(at(t, T.born, T.born + .44))), seen = soft(at(t, T.born, T.born + .26)); c.translate(snug + home * (1 - out), 0); c.scale(born, born);
    if (rim) { c.fillStyle = PINK; c.fill(RING); c.stroke(RING); c.stroke(Q_TAIL); }
    if (seen > 0) { c.fillStyle = seen < 1 ? `rgb(${[255, 0, 89].map(v => Math.round(lerp(v, 18, seen)))})` : INK; mark(c, k); }
    c.restore();
  }
  /* the face of the piece is a window, and we go in through it */
  function through(c, w, h, k, s) {
    const u = s * lerp(1, Math.max(w, h) * 1.25 / (200 * s), k ** 3 * (3 - 2 * k)), x = w / 2 - MIDDLE * s * (1 - ease(at(k, 0, .75))), y = h / 2, side = 200 * u, shut = 1 - soft(at(k, 0, .30));
    const face = (p = new Path2D()) => { p.roundRect(x - side / 2, y - side / 2, side, side, 20 * u); return p; }, wall = new Path2D(); wall.rect(0, 0, w, h);
    /* the window can be larger than the screen, so what is left of the wall is what is inside only one of the two */
    c.save(); const outside = new Path2D(); outside.rect(-w * 4 - h * 4, -h * 4 - w * 4, w * 9 + h * 8, h * 9 + w * 8); c.clip(face(outside), "evenodd"); c.fillStyle = PINK; c.fill(wall);
    c.translate(x, y); c.scale(u, u); logo(c); c.restore();
    if (shut > 0) { c.globalAlpha = shut; c.fillStyle = INK; c.fill(face()); c.globalAlpha = 1; }
  }

  /* ── on the page ── */
  const FLAG = "qbo.intro";
  function wanted() {
    if (root.navigator.webdriver || root.matchMedia("(prefers-reduced-motion: reduce)").matches) return false;   /* automated browsers go straight to the app */
    try { if (root.sessionStorage.getItem(FLAG)) return false; if (JSON.parse(root.localStorage.getItem("cubetracker.preferences.v2") || "{}").rewardAnimations === false) return false; } catch { /* no storage: play it */ }
    return true;
  }
  async function play({ again = false } = {}) {
    if (!again && !wanted()) return;
    const doc = root.document, canvas = doc.createElement("canvas"), c = canvas.getContext("2d"); canvas.className = "qbo-intro"; canvas.setAttribute("aria-hidden", "true");
    canvas.style.cssText = `position:fixed;inset:0;z-index:999;width:100vw;height:100vh;background:${PINK};cursor:pointer`; doc.body.append(canvas);
    try { root.sessionStorage.setItem(FLAG, "1"); } catch { /* then it plays next time too */ }
    const size = () => { const k = Math.min(root.devicePixelRatio || 1, 2); canvas.width = root.innerWidth * k; canvas.height = root.innerHeight * k; }; size(); root.addEventListener("resize", size);
    await new Promise(done => {
      let t = 0, last = 0;
      /* a key or a click goes straight to the window, so the app does not just pop up */
      const skip = e => { if (e.type === "keydown") { e.preventDefault(); e.stopPropagation(); } t = Math.max(t, T.leave); };
      root.addEventListener("keydown", skip, true); canvas.addEventListener("pointerdown", skip);
      const frame = now => {
        /* a slow frame, while the app loads underneath, delays the film instead of cutting it */
        if (last) t += Math.min((now - last) / 1000, .034); last = now;
        if (t >= T.end) { root.removeEventListener("keydown", skip, true); root.removeEventListener("resize", size); canvas.remove(); return done(); }
        if (t >= T.leave) canvas.style.background = "none";
        const k = canvas.width / root.innerWidth; c.setTransform(k, 0, 0, k, 0, 0); draw(c, root.innerWidth, root.innerHeight, t);
        requestAnimationFrame(frame);
      };
      requestAnimationFrame(frame);
    });
  }
  root.QBoIntro = { play, draw, wanted, TIMES: T };
})(window);

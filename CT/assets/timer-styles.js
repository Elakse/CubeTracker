/* The looks of the timer's own motions, one chosen in Settings (window.CTTimerStyles).
   A style draws any of: inspection, start, stop, expiry. What it leaves out is Water's, the one in reward-fx.js,
   so a new style can begin with a single motion. To add one: an entry in STYLES. Its `icon` is what Settings shows.

   Each motion receives `S`, the scene of reward-fx.js: S.scene(draw(t), seconds) runs it, S.ink is the canvas,
   S.g = { cx, cy, R, W, H } is the number and the circle around it, S.col the colours. A stop also gets { from }, where the
   finger was, or null with the keyboard. The number may be dots until then: never depend on what it says, nor delay it. */
(function (root) {
  "use strict";
  const TAU = Math.PI * 2, LIMIT = 15, clamp = (t, a = 0, b = 1) => Math.min(b, Math.max(a, t)), out = (t) => 1 - (1 - clamp(t)) ** 3;
  const middle = (S) => ({ x: S.g.cx, y: S.g.cy - S.lift });
  const pen = (S, color, width, alpha) => { const g = S.ink; g.strokeStyle = g.fillStyle = color; g.lineWidth = width; g.globalAlpha = clamp(alpha); g.lineCap = "round"; g.lineJoin = "round"; return g; };
  /* Runs draw(seconds of inspection, seconds since it appeared) until something else takes over. */
  const inspecting = (S, since, draw) => { const already = (performance.now() - since) / 1000; S.scene((t) => draw(already + t, t), 60); };

  /* Where a stop is born: under the finger or the pointer, or at the foot of the page, where the space bar is. */
  const touched = (S, from) => {
    const { x, y } = middle(S), { W, H } = S.g, fx = from?.x ?? W / 2, fy = from?.y ?? H, d = Math.hypot(x - fx, y - fy);
    return { fx, fy, d, ux: d < 1 ? 0 : (x - fx) / d, uy: d < 1 ? -1 : (y - fy) / d };
  };
  /* Room to read the number when something crosses the whole page. Last thing of a frame. */
  const clearing = (S) => {
    const { x, y } = middle(S), { w, fs } = S.g, rx = w / 2 + fs * .55, ry = fs * .85, g = S.ink, q = g.createRadialGradient(0, 0, .5, 0, 0, 1);
    q.addColorStop(0, "#000"); q.addColorStop(1, "#0000"); g.save(); g.globalAlpha = 1; g.globalCompositeOperation = "destination-out"; g.translate(x, y); g.scale(rx, ry); g.fillStyle = q; g.fillRect(-1, -1, 2, 2); g.restore();
  };
  /* The number gives way when what comes from the finger reaches it, `after` seconds in, and swings back. */
  const nudge = (S, f, after, far = 9) => {
    const frames = Array.from({ length: 19 }, (_, i) => { const t = i / 18 * .6, p = far * Math.max(-.4, Math.sin(t * 20) * Math.exp(-t * 9)); return { transform: `translate(${(f.ux * p).toFixed(2)}px, ${(f.uy * p).toFixed(2)}px)` }; });
    S.move([...frames, { transform: "none" }], { duration: 600, delay: Math.max(0, after) * 1000 });
  };

  /* ── Seconds ── fifteen marks, one for each second. Each leaves when its second is up; the start sends the rest off,
     and the stop fills the page with marks that turn to look at the finger as its wave goes by. */
  const mark = (S, i, from, to, color, width, alpha) => {
    const { x, y } = middle(S), a = (i + .5) / LIMIT * TAU - TAU / 4, g = pen(S, color, width, alpha);
    g.beginPath(); g.moveTo(x + Math.cos(a) * from, y + Math.sin(a) * from); g.lineTo(x + Math.cos(a) * to, y + Math.sin(a) * to); g.stroke();
  };
  const seconds = {
    label: "Seconds", icon: Array.from({ length: 12 }, (_, i) => { const a = i / 12 * TAU, p = (r) => `${(12 + Math.cos(a) * r).toFixed(1)} ${(12 + Math.sin(a) * r).toFixed(1)}`; return `M${p(7)}L${p(10)}`; }).join(""),
    inspection(S, { since, tone }) {
      const { R } = S.g, long = Math.max(12, R * .11);
      inspecting(S, since, (s, age) => {
        const color = tone(s) || S.col.accent, beat = s % 1;
        for (let i = 0; i < LIMIT; i++) {
          if (s >= LIMIT) { const push = 9 * (1 - beat) ** 2; mark(S, i, R + push, R + long + push, color, 3.5, .45 + .55 * (1 - beat)); continue; }
          const left = i + 1 - s, now = left <= 1;
          if (left > 0) mark(S, i, R + (now ? 6 * (1 - left) : 0), R + long + (now ? long * .8 * (1 - left) ** 2 : 0), color, now ? 4.5 : 3.5, out((age - i * .025) / .3));
          else { const gone = out(-left / .45); if (gone < 1) mark(S, i, R + 6 + 60 * gone, R + long + 6 + 60 * gone, color, 3.5 * (1 - gone) + .5, (1 - gone) * .8); mark(S, i, R + 5, R + 8, S.col.muted, 2.5, .3 * gone); }
        }
      });
    },
    start(S) {
      const { R, W, H } = S.g, far = Math.hypot(W, H) / 2;
      S.scene((t) => { for (let i = 0; i < LIMIT * 2; i++) { const k = out((t - (i % 3) * .03) / .8); mark(S, i / 2, R + k * far, R + 16 + k * far + 40 * Math.sin(Math.PI * clamp(t / .8)), S.col.accent, 3.5 * (1 - k) + .4, 1 - k); } }, .9);
    },
    stop(S, { from } = {}) {
      const f = touched(S, from), { W, H, R } = S.g, gap = Math.max(40, W / 44), reach = Math.max(2300, Math.hypot(W, H) * 1.55), start = (v) => v % gap - gap / 2;
      S.scene((t) => {
        const front = reach * (1 - Math.exp(-t * 1.15));
        for (let y = start(f.fy); y < H + gap; y += gap) for (let x = start(f.fx); x < W + gap; x += gap) {
          const dx = x - f.fx, dy = y - f.fy, d = Math.hypot(dx, dy) || 1, s = (front - d) / 1500; if (s <= 0) continue;
          const fade = clamp((s - .12) / .42), alpha = out(s / .05) * (1 - fade * fade * (3 - 2 * fade)); if (alpha < .01) continue;
          const turn = Math.atan2(dy, dx) + (1 - clamp(s / .4)) ** 5 * TAU * .3, long = 4 + 8 * Math.exp(-s * 6), push = 16 * Math.exp(-s * 7), mx = x + dx / d * push, my = y + dy / d * push, cx = Math.cos(turn) * long, cy = Math.sin(turn) * long;
          const g = pen(S, S.col.accent, 2.2 + 1.3 * Math.exp(-s * 8), alpha); g.beginPath(); g.moveTo(mx - cx, my - cy); g.lineTo(mx + cx, my + cy); g.stroke();
        }
        clearing(S);
      }, Math.min(2.2, -Math.log(1 - Math.hypot(W, H) / reach) / 1.15 + .45));
      nudge(S, f, -Math.log(1 - Math.max(0, f.d - R * .5) / reach) / 1.15);
    },
    expiry(S) { const { R } = S.g; S.scene((t) => { const k = clamp(t / .9); for (let i = 0; i < LIMIT; i++) mark(S, i, R * (1 + .5 * k * k), R * (1 + .5 * k * k) + 14 * (1 - k), "#ce675e", 3.5 * (1 - k) + .3, 1 - k); }, .9); },
  };

  /* ── Thread ── a thread that is used up as the seconds pass. The warnings pluck it, the start lets it go,
     and the stop is a single blow that crosses a cloth of threads stretched from side to side. */
  const loop = (S, { start = 0, part = 1, sway = 0, waves = 12, color, width, alpha = 1 }) => {
    const { x, y } = middle(S), { R } = S.g, g = pen(S, color, width, alpha), steps = Math.ceil(240 * part);
    g.beginPath();
    for (let i = 0; i <= steps; i++) {
      const u = i / steps * part, a = start + u * TAU - TAU / 4, r = R + sway * (part < 1 ? Math.sin(Math.PI * u / part) : 1) * Math.sin(u * TAU * waves);
      g.lineTo(x + Math.cos(a) * r, y + Math.sin(a) * r);
    }
    g.stroke();
  };
  const thread = {
    label: "Thread", icon: "M12 3a9 9 0 1 1-8.6 6.3M12 3h.01",
    inspection(S, { since, tone }) {
      inspecting(S, since, (s, age) => {
        const color = tone(s) || S.col.accent, beat = s % 1, late = s >= LIMIT, pluck = s >= 12 ? 7 * Math.exp(-beat * 4.5) : s >= 8 && s < 9 ? 5 * Math.exp(-beat * 4) : 0, part = late ? 1 : Math.max(.002, 1 - s / LIMIT), start = late ? 0 : (1 - part) * TAU, { x, y } = middle(S), { R } = S.g;
        loop(S, { color: S.col.muted, width: 1.2, alpha: .25 * out(age / .4) });
        loop(S, { start, part: part * out(age / .5), sway: pluck * Math.cos(beat * 46), color, width: 2.6 + (s >= 12 ? 1.5 * Math.exp(-beat * 5) : 0) });
        if (!late) { const g = pen(S, color, 0, 1), a = start - TAU / 4; g.beginPath(); g.arc(x + Math.cos(a) * R, y + Math.sin(a) * R, 5 + pluck * .4, 0, TAU); g.fill(); }
      });
    },
    /* It lets go: the circle opens and thins until there is no thread left. */
    start(S) {
      const { R } = S.g, { x, y } = middle(S);
      S.scene((t) => { for (let i = 0; i < 3; i++) { const k = out((t - i * .05) / .75), left = 1 - k; if (left <= 0) continue; const g = pen(S, S.col.accent, (3 - i * .8) * left, left * (1 - i * .25)); g.beginPath(); g.arc(x, y, R * (1 + k * (1.5 + i * .35)), 0, TAU); g.stroke(); } }, .9);
    },
    stop(S, { from } = {}) {
      const f = touched(S, from), { W, H, R } = S.g, gap = Math.max(26, W / 48), size = gap / 26, step = 5 * size, pace = 2.1;
      const reach = 1.5 * Math.max(...[[0, 0], [W, 0], [0, H], [W, H]].map(([x, y]) => Math.hypot(x - f.fx, y - f.fy)));
      S.scene((t) => {
        const front = reach * (1 - Math.exp(-t * pace)), end = clamp((t - .62) / .5), left = 1 - end * end * (3 - 2 * end), high = 18 * size * Math.exp(-t * .8);
        for (let y = f.fy % gap - gap / 2; y < H + gap; y += gap) {
          const dy = y - f.fy, row = [];
          for (let x = -step; x <= W + step; x += step) { const d = Math.hypot(x - f.fx, dy) || 1, lit = Math.exp(-((((front - d) / size - 26) / 34) ** 2)); row.push([x, y + high * lit * dy / d, lit]); }
          const g = pen(S, S.col.accent, .9, .05 * left); g.beginPath(); for (const [x, py] of row) g.lineTo(x, py); g.stroke();
          for (let i = 0; i + 2 < row.length; i += 2) { const lit = row[i + 1][2]; if (lit < .03) continue; pen(S, S.col.accent, .9 + 2.6 * lit, .9 * lit * left); g.beginPath(); for (let j = i; j <= i + 2; j++) g.lineTo(row[j][0], row[j][1]); g.stroke(); }
        }
        clearing(S);
      }, 1.15);
      nudge(S, f, -Math.log(1 - Math.max(0, f.d - R * .5) / reach) / pace);
    },
    expiry(S) { S.scene((t) => { const k = clamp(t / .9); loop(S, { sway: 14 * Math.exp(-t * 4) * Math.cos(t * 40), color: "#ce675e", width: 2.6 * (1 - k) + .2, alpha: 1 - k }); }, .9); },
  };
  const water = { label: "Water", icon: "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6ZM12 5a7 7 0 1 0 0 14 7 7 0 0 0 0-14ZM12 1.5a10.5 10.5 0 1 0 0 21 10.5 10.5 0 0 0 0-21Z" };

  const STYLES = { water, seconds, thread };
  root.CTTimerStyles = { STYLES, DEFAULT: "water", of: (name) => STYLES[name] || water };
  if (typeof module !== "undefined") module.exports = root.CTTimerStyles;
})(globalThis);

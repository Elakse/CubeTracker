/* Reward effects: what happens on screen after a solve.
   CTRewardFX.create({ canvas, present(card), card(), style() }) → { play(plan), motion(name, options), warm(), reset() }
   `plan` comes from CTEffects.plan(): { id, card, data }. Three layers:
     the kit      maths, and the rings on water that the timer's own motions are made of
     the scene S  the live digits, the clock, the two canvases (S.gpu: light and matter; S.ink: hairlines), the card
     FX           one function per plan id; each tells one small story about the number and shows its card with S.card()
   House rules: the number is the subject; one idea per effect; the more often a moment happens, the shorter it is; light has a
   reason. To add an effect, write it in FX and give plan() the new id. The twelve unlocks share one function and differ in
   reward-ranks.js. Nothing here changes the page for good: reset() puts everything back. */
(function (root) {
  "use strict";
  const rand = (a, b) => a + Math.random() * (b - a), clamp = (t, a = 0, b = 1) => Math.min(b, Math.max(a, t)), lerp = (a, b, t) => a + (b - a) * t, TAU = Math.PI * 2;
  const many = (n, f) => Array.from({ length: n }, (_, i) => f(i));
  const E = { out: t => 1 - (1 - clamp(t)) ** 3, in: t => clamp(t) ** 3, io: t => (t = clamp(t)) < .5 ? 4 * t ** 3 : 1 - (-2 * t + 2) ** 3 / 2, soft: t => { t = clamp(t); return t * t * (3 - 2 * t); } };
  const vec = hex => { const n = parseInt(hex.slice(1), 16); return [(n >> 16 & 255) / 255, (n >> 8 & 255) / 255, (n & 255) / 255]; };

  /* Rings on still water, lit from the top left: the timer's own motions, and the shock of anything that lands or breaks.
     uW: up to six rings { radius now, its strength, wavelength, width of the packet }. uArc: a circle that can run out like a clock
     { radius, how much of it 0…1, thickness, strength }. */
  const WATER = `uniform vec4 uW[6],uArc;uniform vec3 uTone;uniform vec2 uAt;uniform float uDark;
void main(){vec2 d=v-uAt;float r=max(length(d),.001);vec2 n=d/r;float slope=0.,lift=0.;for(int i=0;i<6;i++){vec4 w=uW[i];if(w.y<=0.)continue;float x=(r-w.x)/w.w,e=exp(-x*x)*w.y;slope+=cos((r-w.x)/w.z*6.2832)*e;lift+=sin((r-w.x)/w.z*6.2832)*e;}
float side=dot(n,vec2(-.55,-.84)),up=max(slope*(.45+.75*side),0.),down=max(-slope*(.45+.75*side),0.);float crest=pow(max(slope,0.),3.);
float a=up*.34+crest*.30,shade=down*.22;
float R=uArc.x+lift*5.,ang=atan(n.x,-n.y);ang=ang<0.?ang+6.2832:ang;float part=uArc.y>=1.?1.:smoothstep(0.,2.5/r,uArc.y*6.2832-ang);float q=abs(r-R),line=smoothstep(uArc.z+.8,uArc.z-.8,q)*part,halo=exp(-q/9.)*.30*part,ghost=smoothstep(1.6,.4,q)*.16;
float arc=(line+halo+ghost*(1.-line))*uArc.w;
if(uDark>.5){vec3 c=uTone*(a+arc)+vec3(1)*crest*.12;o=vec4(c,max(shade*.8,arc*.4));}else{float k=clamp(a*.75+shade*.55+arc,0.,1.);o=vec4(uTone*k*.9+vec3(1)*0.,k);}}`;

  function create(host) {
    const doc = root.document, body = doc.body, sheet = host.canvas, ink = sheet.getContext("2d"), probe = doc.createElement("canvas").getContext("2d");
    const base = root.CTRank?.base || "assets/ranks/";
    let digits = null, ghost = null, extras = [], scenes = [], timers = [], raf = 0, run = 0, touched = false, stage;
    /* made on the first effect that needs it; null when the browser has no WebGL 2 */
    const gpu = () => { if (stage?.lost) { stage.canvas.remove(); stage = undefined; } if (stage === undefined) { try { stage = root.CTStage?.create(doc) || null; } catch { stage = null; } } return stage; };

    const colour = c => { probe.fillStyle = "#000"; probe.fillStyle = c || "#000"; return probe.fillStyle; };   /* any CSS colour → #rrggbb */
    function palette() {
      const s = getComputedStyle(doc.documentElement), v = n => colour(s.getPropertyValue(n).trim());
      return { accent: v("--green"), gold: v("--reward-gold"), warn: v("--warn"), ink: v("--ink"), muted: v("--muted"), paper: v("--paper"), dark: doc.documentElement.dataset.theme !== "light" };
    }
    /* the number the effect works on: the timer's own, or a stand-in when the player is on another page */
    function pickDigits(text) {
      const el = doc.querySelector("#timer-digits");
      if (el?.getClientRects().length) { el.textContent = text; return el; }
      ghost = doc.createElement("span"); ghost.className = "timer-digits reward-ghost"; ghost.textContent = text; body.append(ghost); return ghost;
    }

    /* ── the clock ── one for the whole effect */
    let began = 0;
    const now = () => (performance.now() - began) / 1000;
    let slow = 0, before = 0;
    function frame() {
      const t = now(), W = innerWidth, H = innerHeight, real = performance.now(), light = scenes.some(s => s.gpu);
      if (light) { slow = Math.max(0, slow + (real - before > 27 && real - before < 200 ? 1 : -1)); if (slow > 9) { slow = 0; stage.lighten(); } stage.clear(); }
      before = real;
      ink.clearRect(0, 0, W, H);
      for (const s of scenes) { if (t < s.from) continue; ink.save(); s.draw(t - s.from, t); ink.restore(); if (t >= s.to) s.done = true; }
      const ended = scenes.filter(s => s.done); scenes = scenes.filter(s => !s.done); ended.forEach(s => s.end?.());
      raf = scenes.length ? requestAnimationFrame(frame) : 0;
      if (!raf) tidy();
    }
    /* the scaffolding goes when nothing is left to draw or to wait for; the card is the host's business */
    function tidy() { if (scenes.length || timers.length) return; ink.clearRect(0, 0, innerWidth, innerHeight); sheet.hidden = true; if (stage) { stage.hide(); stage.release(); stage.drop(); } extras.forEach(e => e.remove()); extras = []; ghost?.remove(); ghost = null; body.classList.remove("reward-hush"); }

    const S = {
      get digits() { return digits; }, g: null, col: null, ink,
      get gpu() { return gpu(); },
      /* how far the number has moved since the effect began: the card may lift it */
      get lift() { return digits.closest(".focus-row") ? -parseFloat(getComputedStyle(digits.closest(".focus-row")).top) || 0 : 0; },
      /* draw(t since from, t since the start) every frame from `from` for `dur` seconds */
      scene(draw, dur, { from = 0, gpu: light = false, end } = {}) { scenes.push({ draw, from, to: from + dur, gpu: light, end }); if (light) stage.show(); else sheet.hidden = false; if (!raf) raf = requestAnimationFrame(frame); },
      at(sec, fn) { const id = setTimeout(() => { timers = timers.filter(x => x !== id); fn(); if (!raf) tidy(); }, Math.max(0, sec - now()) * 1000); timers.push(id); },
      move(frames, opt) { return digits.animate(frames, { fill: "both", ...opt }); },
      card(spec) { host.present(spec); return host.card(); },
      /* a word on the page for the length of the effect */
      word(cls, text, x, y) { const el = doc.createElement("div"); el.className = `reward-word ${cls}`; el.textContent = text; el.setAttribute("aria-hidden", "true"); el.style.left = `${x}px`; el.style.top = `${y}px`; body.append(el); extras.push(el); return el; },
      /* the shaders are ready: this is when the effect starts */
      go() { began = performance.now(); },
      hush() { body.classList.add("reward-hush"); },
      /* Rings around the number for `dur` seconds. at(t) → { rings: [{ r, power, wave, width }], arc: { r, part, thick, power }, tone } */
      water(at, dur, from = 0) {
        const gl = gpu(); if (!gl) return;
        const p = gl.program("rings", WATER), { cx, cy } = S.g, none = [0, 0, 1, 1];
        S.scene(t => { const { rings = [], arc, tone = S.col.accent } = at(t), w = many(6, i => { const x = rings[i]; return x ? [x.r, x.power, x.wave || 34, x.width || 52] : none; }); gl.fill(p, { uW: w, uArc: arc ? [arc.r, arc.part ?? 1, arc.thick || 1.5, arc.power] : [0, 0, 1, 0], uTone: vec(colour(tone)), uAt: [cx, cy - S.lift], uDark: S.col.dark ? 1 : 0, uT: t }); }, dur, { from, gpu: true });
      },
    };
    function geometry() {
      /* the last card may still be letting the timer slide back: measure it where it will rest */
      const row = digits.closest(".focus-row"); if (row) { row.style.transition = "none"; void row.offsetHeight; }
      const r = digits.getBoundingClientRect(), fs = parseFloat(getComputedStyle(digits).fontSize), cy = r.top + r.height / 2;
      if (row) row.style.transition = "";
      /* cap: the top of the figures, foot: the line they stand on, R: a circle with room for the number */
      return { W: innerWidth, H: innerHeight, cx: r.left + r.width / 2, cy, w: r.width, h: r.height, fs, cap: cy - fs * .37, foot: cy + fs * .37, r, R: Math.max(fs * 1.12, r.width / 2 + fs * .30) };
    }

    /* ═══════════════ the effects ═══════════════ */
    const FX = {
      /* An ordinary solve: one ring closes on the time, and that is all. */
      stop() {
        S.move([{ transform: "scale(1.035)" }, { transform: "scale(1)" }], { duration: 420, easing: "cubic-bezier(.16,1,.3,1)" });
        const { R } = S.g; S.water(t => { const k = E.out(t / .7); return { rings: [{ r: lerp(R * 1.9, R * .72, k), power: .75 * Math.sin(Math.PI * clamp(t / .7) ** .7), wave: 30, width: 44 }] }; }, .7);
      },
      /* Off you go: the number is the stone, these are the rings. */
      start() { const { R } = S.g; S.water(t => ({ rings: [0, .10].map((late, i) => { const s = t - late; return { r: R * .55 + 880 * E.out(s / 1.5), power: s > 0 ? (1 - i * .45) * (1 - clamp(s / 1.05)) ** 1.6 : 0, wave: 44, width: 78 + 90 * s }; }) }), 1.15); },
      /* The circle runs out in 15 seconds. From 12 every second is a drop; after 15 it is whole again, in red. */
      inspection({ since, tone }) {
        const { R } = S.g, first = now(), from = (performance.now() - since) / 1000 - first;
        S.water(t => { const s = t + first + from, beat = s % 1, late = s >= 15, born = E.out(t / .6), rings = [{ r: R * lerp(.5, 1, born), power: .5 * (1 - born), wave: 30, width: 50 }]; if (s >= 12) rings.push({ r: R + 330 * E.out(beat), power: .95 * (1 - beat) ** 2, wave: 36, width: 50 }, { r: R, power: .55 * Math.exp(-beat * 5), wave: 24, width: 34 }); return { tone: tone(s) || S.col.accent, arc: { r: R * lerp(.86, 1, born), part: late ? 1 : Math.max(0, 1 - s / 15), thick: 1.4 + (s >= 12 ? 1.6 * Math.exp(-beat * 5) : 0), power: born }, rings }; }, 60);
      },
      /* Too late: the circle lets go. */
      expiry() { const { R } = S.g; S.water(t => { const k = clamp(t / 1.1); return { tone: "#ce675e", arc: { r: R * (1 - .5 * E.in(k)), part: 1, thick: 1.6, power: (1 - k) ** 1.4 }, rings: [{ r: R + 420 * E.out(k), power: .9 * (1 - k) ** 2, wave: 52, width: 90 }] }; }, 1.1); },

      /* Under 2.5 seconds. The sign loses a screw, hangs there, and straightens itself. */
      slip(d) {
        const swing = many(26, i => { const s = i / 25 * 1.5; return { transform: `rotate(${(11 * (1 - Math.exp(-s * 4.2) * Math.cos(s * 11))).toFixed(2)}deg)`, offset: i / 25 * .7 }; });
        S.digits.style.transformOrigin = "4% 26%"; S.digits.style.display = "inline-block";
        S.move([...swing, { transform: "rotate(11deg)", offset: .8, easing: "cubic-bezier(.5,0,.2,1)" }, { transform: "rotate(0deg)", offset: 1 }], { duration: 2150, easing: "linear" });
        S.at(.75, () => S.card(d.card));
      },

      /* The slowest solve yet: a number too heavy for its shelf. */
      heavy(d) {
        const { cx, w, foot, fs } = S.g, L = Math.min(S.g.W * .42, w * .95), y0 = foot + fs * .09, deep = fs * .15, fall = .26, up = 1.75;
        const sag = t => t < fall ? 0 : deep * (1 - Math.exp(-(t - fall) * 5) * Math.cos((t - fall) * 15)) * (1 - E.io((t - up) / .5));
        S.move(many(61, i => { const t = i / 60 * 2.4, drop = t < fall ? -fs * .20 * (1 - (t / fall) ** 2) : 0, sq = t < fall ? 0 : Math.exp(-(t - fall) * 9) * .07; return { transform: `translateY(${(drop + sag(t)).toFixed(2)}px) scale(${(1 + sq).toFixed(4)},${(1 - sq).toFixed(4)})`, offset: i / 60 }; }), { duration: 2400, easing: "linear" });
        S.digits.style.transformOrigin = "50% 86%"; S.digits.style.display = "inline-block";
        S.scene(t => { const s = sag(t); ink.strokeStyle = S.col.muted; ink.globalAlpha = E.out(t / .2) * (1 - E.soft((t - 1.95) / .4)) * .9; ink.lineWidth = 2; ink.lineCap = "round"; ink.beginPath(); ink.moveTo(cx - L, y0); ink.bezierCurveTo(cx - L * .45, y0 + s * .5, cx - w * .42, y0 + s * 1.14, cx, y0 + s * 1.14); ink.bezierCurveTo(cx + w * .42, y0 + s * 1.14, cx + L * .45, y0 + s * .5, cx + L, y0); ink.stroke(); for (const x of [cx - L, cx + L]) { ink.fillStyle = S.col.muted; ink.beginPath(); ink.arc(x, y0, 3.2, 0, TAU); ink.fill(); } }, 2.4);
        S.at(.95, () => S.card(d.card));
      },

      /* A single record: the old one is behind glass. The new one comes through it, and the shock runs outward in rings. */
      glass(d) {
        const gl = S.gpu; if (!gl) return S.card(d.card);
        const { g, col } = S, old = gl.text(S.digits, d.oldText), w = Math.max(g.R * 2, old.box[2] - 96 + g.fs * .7) * 1.12, h = w, box = [g.cx - w / 2, g.cy - h / 2, w, h];
        const HIT = 1.05, GO = 1.42, hit = [rand(.46, .54), rand(.47, .53)];
        /* broken like a windscreen: rings and spokes, fine where it was struck and coarse at the rim */
        const bend = many(28, () => rand(-.2, .2)), points = [hit, ...[[.04, 7], [.10, 14], [.17, 14], [.26, 14], [.36, 28], [.48, 28]].flatMap(([r, n]) => many(n, i => { const a = (i + bend[i * 28 / n | 0]) / n * TAU, q = r * rand(.88, 1.12); return [hit[0] + Math.cos(a) * q, hit[1] + Math.sin(a) * q]; }))].filter(([x, y]) => Math.hypot(x - .5, y - .5) < .56);
        const cells = gl.cells(points, w, h);
        const pane = gl.cellProgram("glass", `uniform float uFly;uniform vec2 uHit;void move(vec2 c,vec4 r,out vec3 at,out vec3 spin){vec2 d=c-(uHit-.5)*uBox.zw;float l=length(d),s=max(0.,uFly-l*.00016);vec2 dir=d/max(l,1.);float m=(1.-exp(-1.5*s))/1.5,f=950.*exp(-l/240.)+240.+r.x*320.;at=vec3(dir*f*m+vec2((r.y-.5)*140.,-150.*r.z)*m+vec2(0,760.*s*s),(r.w*1500.+120.)*m*(r.y>.22?1.:-.5));spin=(r.yzw-.5)*vec3(17,15,9)*m;}`,
          `uniform sampler2D uOld;uniform vec4 uText;uniform vec3 uInk;uniform vec2 uHit;uniform float uCrack,uFly,uIn,uDark;
void main(){vec2 px=(q-.5)*uBox.zw;float R=length(px)/uBox.z*2.,in_=mix(smoothstep(.98,.62,R),step(R,1.02),smoothstep(0.,.05,uFly));float t=texture(uOld,(uBox.xy+q*uBox.zw-uText.xy)/uText.zw).a;
float w=max(fwidth(e),1e-4),cut=1.-smoothstep(.2*w,1.5*w,e),far=length((q-uHit)*uBox.zw);cut*=smoothstep(uCrack,uCrack-60.,far)*step(1.,uCrack);
vec3 N=normalize(n);float s=smoothstep(0.,.08,uFly),spec=s*pow(max(dot(N,normalize(vec3(.42,-.5,.76))),0.),34.),fres=s*pow(1.-abs(N.z),2.);
float sheen=.022+.05*pow(max(0.,dot(normalize(px+.01),vec2(-.55,-.84))),3.)*R;
float light=sheen+cut*.62+spec*1.15+fres*.30;vec3 c=mix(uInk,vec3(1),uDark);float a=clamp(light,0.,1.);
vec3 rgb=c*a*mix(.5,1.,uDark);float al=mix(a*.5,a*.55,uDark);rgb=mix(rgb,uInk,t*.80);al=max(al,t*.80);
if(uDark<.5){rgb=mix(rgb,vec3(al),spec);}float fade=smoothstep(1.15,.55,uFly)*smoothstep(760.,300.,depth);o=vec4(rgb,al)*in_*fade*uIn;}`);
        const glow = gl.program("glow", "uniform vec3 uCol;uniform vec2 uAt;uniform float uR,uGain;void main(){float r=length((v-uAt)/vec2(uR*1.7,uR));o=vec4(uCol*uGain*exp(-r*r*3.),0.);}");
        S.go();
        /* fast, then almost still, then fast again */
        const rate = t => t < .07 ? 2.1 : lerp(lerp(2.1, .20, E.out((t - .07) / .12)), 1.5, E.soft((t - .62) / .45)), flown = t => { let s = 0; for (let x = 0; x < t; x += .008) s += rate(x) * Math.min(.008, t - x); return s; };
        S.move([{ opacity: 0, transform: "scale(.5)", filter: "blur(14px)", offset: 0 }, { opacity: 0, transform: "scale(.5)", filter: "blur(14px)", offset: .5 / 2.2, easing: "cubic-bezier(.6,0,1,.6)" }, { opacity: .26, transform: "scale(.74)", filter: "blur(11px)", offset: HIT / 2.2, easing: "linear" }, { opacity: .34, transform: "scale(.78)", filter: "blur(9px)", offset: GO / 2.2, easing: "cubic-bezier(.12,.9,.25,1)" }, { opacity: 1, transform: "scale(1)", filter: "blur(0px)", offset: 1 }], { duration: 2200, easing: "linear" });
        const note = S.word("reward-note", "Your record", g.cx, g.r.bottom + 10); note.animate([{ opacity: 0 }, { opacity: 1, offset: .25 }, { opacity: 1, offset: .85 }, { opacity: 0 }], { duration: GO * 1000, fill: "forwards" });
        S.scene(t => {
          const fly = t > GO ? flown(t - GO) : 0, kick = t > HIT && t < GO ? Math.exp(-(t - HIT) * 14) * 5 : 0;
          if (col.dark && t > GO) gl.fill(glow, { uCol: vec(col.gold), uAt: [g.cx, g.cy], uR: h * (.42 + .4 * (t - GO)), uGain: .34 * Math.exp(-(t - GO) * 2.6) });
          cells.draw(pane, { uBox: [box[0], box[1] - kick, w, h], uText: [old.box[0], old.box[1] - kick, old.box[2], old.box[3]], uOld: old, uInk: vec(col.ink), uHit: hit, uCrack: t > HIT ? E.out((t - HIT) / .30) * w * .62 : 0, uFly: fly, uIn: E.soft(t / .32), uDark: col.dark ? 1 : 0, uT: t });
        }, GO + 1.75, { gpu: true });
        S.water(t => ({ tone: col.dark ? "#ffffff" : col.ink, rings: [[HIT, .55, 420], [GO, 1, 900]].map(([at, power, reach]) => { const s = t - at; return { r: 20 + reach * E.out(s / 1.3), power: s > 0 ? power * (1 - clamp(s / 1.2)) ** 1.7 : 0, wave: 40, width: 60 + 80 * Math.max(0, s) }; }) }), GO + 1.3);
        S.at(GO + .95, () => S.card(d.card));
      },

      /* A record average: the real solves behind it. The best and the worst step out, the rest settle on one line, under the old one. */
      level(d) {
        const { g, col } = S, all = d.bars.length ? d.bars : [d.avg], top = Math.max(...all.filter(Number.isFinite), d.old) * 1.06, times = all.map(v => Number.isFinite(v) ? v : top), n = times.length;
        const trims = d.window <= 12 && n === d.window, best = trims ? times.indexOf(Math.min(...times)) : -1, worst = trims ? times.lastIndexOf(Math.max(...times)) : -1;
        const panel = doc.querySelector(".solve-panel")?.getBoundingClientRect(), floor = panel && panel.width > g.W / 2 ? panel.top : g.H;   /* on a phone the list lies under the timer */
        const span = Math.min(2 * Math.min(g.cx - 70, g.W - g.cx - 62), Math.max(280, Math.min(620, n * 52))), x = i => g.cx + (n < 2 ? 0 : (i / (n - 1) - .5) * (span - 60)), lo = Math.min(...times, d.avg), hi = Math.max(...times, d.old), room = clamp(floor - g.r.bottom - 60, 46, 170), y0 = g.r.bottom + 26 + room, y = v => y0 - (v - lo) / ((hi - lo) || 1) * room;
        const T = { in: .1, trim: 1.05, fall: 1.45, line: 2.05, out: 3.0 }, spring = s => s <= 0 ? 0 : 1 - Math.exp(-s * 5.2) * Math.cos(s * 13), yOld = y(d.old), gap = Math.max(26, Math.abs(y(d.avg) - yOld)), yNew = yOld + gap;
        S.scene(t => {
          const fade = 1 - E.soft((t - T.out) / .35);
          ink.lineCap = "round"; ink.textBaseline = "middle"; ink.font = `600 13px ${getComputedStyle(body).fontFamily}`;
          /* the old average: a dashed line to get under */
          const a = E.out((t - .1) / .4) * fade; ink.globalAlpha = .55 * a; ink.strokeStyle = ink.fillStyle = col.muted; ink.lineWidth = 1.5; ink.setLineDash([2, 7]); ink.beginPath(); ink.moveTo(g.cx - span / 2, yOld); ink.lineTo(g.cx - span / 2 + span * E.io((t - .05) / .6), yOld); ink.stroke(); ink.setLineDash([]); ink.globalAlpha = a; ink.textAlign = "left"; ink.fillText(d.oldText, g.cx + span / 2 + 12, yOld);
          times.forEach((v, i) => {
            const born = E.out((t - T.in - i * .035) / .32); if (born <= 0) return;
            const out = i === best || i === worst, gone = out ? E.soft((t - T.trim) / .4) : 0, s = out ? 0 : spring(t - T.fall - Math.abs(i - (n - 1) / 2) * .025), py = lerp(y(v), yNew, s), r = 5 * born;
            ink.globalAlpha = born * fade * (1 - gone * .85); ink.fillStyle = ink.strokeStyle = col.ink; ink.lineWidth = 1.6;
            const gy = py + gone * (i === best ? 16 : -16);
            ink.beginPath(); ink.arc(x(i), gy, r, 0, TAU); if (gone > .05) { ink.stroke(); } else ink.fill();
          });
          /* they join up */
          const k = E.io((t - T.line) / .55); if (k > 0) { const L = span / 2 * k; ink.globalAlpha = fade; ink.strokeStyle = ink.fillStyle = col.gold; ink.lineWidth = lerp(2, 4, k); ink.beginPath(); ink.moveTo(g.cx - L, yNew); ink.lineTo(g.cx + L, yNew); ink.stroke(); ink.globalAlpha = fade * E.out((t - T.line - .35) / .3); ink.font = `700 15px ${getComputedStyle(body).fontFamily}`; ink.fillText(d.avgText, g.cx + span / 2 + 12, yNew); }
        }, T.out + .4);
        S.at(T.out, () => S.card(d.card));
      },

      /* Several records at once: one time, taken apart into everything it was made of. */
      spectrum(d) {
        const gl = S.gpu; if (!gl) return S.card(d.card);
        const { g, col } = S, n = d.recs.length, t0 = gl.text(S.digits), gap = Math.min(190, (Math.min(g.W, 1100) - 60) / n), wide = Math.max(g.w * .5, gap * (n - 1) / 2), y = g.r.bottom + 78, T = { split: .25, land: 1.15, close: 2.75 };
        const smear = gl.program("smear", `uniform sampler2D uInk;uniform vec4 uText;uniform vec3 uTone;uniform float uWide,uDrop,uFade,uDark;void main(){vec3 c=vec3(0),n=vec3(0);float j=hash(v+uT)-.5;for(int i=0;i<44;i++){float t=(float(i)+.5+j)/44.;vec3 k=rainbow(t);float u=t*2.-1.;vec2 q=(v-vec2(u*uWide,uDrop*(1.-.35*u*u))-uText.xy)/uText.zw;float a=q.x<0.||q.y<0.||q.x>1.||q.y>1.?0.:textureLod(uInk,q,0.).a;c+=k*a;n+=k;}c/=n;c=pow(c,vec3(.72));float w=min(c.r,min(c.g,c.b)),a=max(c.r,max(c.g,c.b));vec3 rgb=(c-w)*mix(.82,1.,uDark)+w*uTone;o=vec4(rgb,mix(a,a*.75,uDark))*uFade;}`);
        S.go();
        const hue = col.dark ? ["#ff7a59", "#ffd24d", "#46e39b", "#6fa3ff"] : ["#d8431f", "#b17a00", "#0e9a5b", "#2f66d8"], pickHue = i => hue[n < 2 ? 0 : Math.round(i * 3 / (n - 1))];
        S.move([{ opacity: 1 }, { opacity: 0, offset: .02 }, { opacity: 0, offset: .60 }, { opacity: 1, offset: 1 }], { duration: 1500, delay: T.split * 1000 - 30, easing: "ease-in-out" });
        S.scene(t => { const k = E.io(t / .85), out_ = E.soft((t - .62) / .42); gl.fill(smear, { uInk: t0, uText: t0.box, uTone: vec(col.ink), uWide: wide * k, uDrop: 16 * E.in(t / .9), uFade: 1 - out_, uDark: col.dark ? 1 : 0, uT: t }); }, 1.15, { from: T.split, gpu: true });
        d.recs.forEach((r, i) => {
          const x = g.cx + (i - (n - 1) / 2) * gap, el = S.word("reward-part", "", x, y); el.style.color = pickHue(i); el.innerHTML = "<b></b><span></span>"; el.firstChild.textContent = r.value; el.lastChild.textContent = r.name;
          el.animate([{ opacity: 0, transform: `translate(-50%,${g.cy - y}px) scale(1.7)`, filter: "blur(9px)" }, { opacity: 1, transform: "translate(-50%,0) scale(1)", filter: "blur(0px)" }], { duration: 780, delay: (T.land - .28 + i * .07) * 1000, easing: "cubic-bezier(.16,1,.3,1)", fill: "both" });
          el.animate([{ opacity: 1, transform: "translate(-50%,0)" }, { opacity: 0, transform: "translate(-50%,30px)" }], { duration: 320, delay: (T.close + i * .03) * 1000, easing: "ease-in", fill: "forwards" });
        });
        S.at(T.close + .12, () => S.card(d.card)); S.at(T.close + .6, () => {});
      },

      /* A barrier crossed: you are under it now, as in under water. Falling back above it is the same water, the other way. */
      dive(d) { water(d, false); },
      surface(d) { water(d, true); },

      /* A new title: its card opens and the piece turns into place. See reward-ranks.js for what each material adds. */
      unlock(d) {
        const label = S.card(d.card), gl = S.gpu, worlds = root.CTRankWorlds, world = worlds?.WORLDS[d.rank]; if (!gl || !world) return;
        const { R } = S.g; S.water(t => ({ tone: S.col.dark ? "#ffffff" : S.col.ink, rings: [{ r: R * .6 + 760 * E.out(t / 1.6), power: .8 * (1 - clamp(t / 1.2)) ** 1.6, wave: 48, width: 80 }] }), 1.2);
        label.classList.add("is-bare");   /* the banner before the piece: its shadow and light come with it */
        const url = kind => `${base}${d.rank}${kind}.webp`, { TURN, LAST, framesAt, cellOf } = worlds;
        onCard(label, [gl.picture(url("-sway")), gl.picture(url("-turn")), gl.picture(url(""), true), gl.picture(url("-empty"), true), gl.picture(url("-banner"), true), gl.prepare(`rank-${d.rank}`, world.shader)], ([front, back, still, empty, banner, paint], { w, h }) => {
          const P = { x: w * .82857, y: h * .52, s: h * 1.25 }, sparks = world.sparks?.(P), run = sparks && gl.sparks(sparks.list), { h: high = 0, soft = 0 } = world.drop || {}, LAND = .42;
          return { dur: LAST, draw(t) {
            const u = clamp(t / TURN), yaw = back ? 360 * (1 - (1 - u) ** 3.2) : 0, home = u >= 1, [a, b, mix] = framesAt(yaw), s = t - LAND, wob = high && s > 0 ? Math.exp(-s * 7) * Math.cos(s * 20) * soft : 0, fall = high ? -(1 - clamp(t / LAND) ** 2) * high * P.s : 0, grow = high ? 1 : lerp(.72, 1, E.out(t / .7)), near = high ? clamp(t / LAND) ** 2 : E.soft(t / (TURN * .8));
            gl.fill(paint, { uEmpty: empty || banner, uBanner: banner, uNear: near, uFront: front, uBack: back || front, uStill: still, uMould: still, uA: cellOf(a), uB: cellOf(b), uSide: [a[0] === "back" ? 1 : 0, b[0] === "back" ? 1 : 0], uMix: mix, uHome: home ? 1 : 0, uPiece: [P.x, P.y, P.s, fall + wob * P.s * .3], uStretch: [grow * (1 + wob), grow * (1 - wob)], uShow: E.soft(t / .22), uT: t });
            if (run) run.draw(t, sparks.look);
          } };
        });
      },

      /* A title starts to rust, or is cleaned: the card itself goes from one state to the other. */
      weather(d) { wear(d, false); },
      restore(d) { wear(d, true); },
    };

    function water(d, up) {
      const gl = S.gpu; if (!gl) return S.card(d.card);
      const { g, col } = S, text = gl.text(S.digits), tone = vec(up ? col.warn : col.accent), high = g.cap - g.fs * .10, low = g.foot - g.fs * .13, HIT = up ? .62 : .80, rise = g.fs * .84;
      const pool = gl.program("water", `uniform sampler2D uInk;uniform vec4 uText;uniform vec3 uTone;uniform float uLine,uWave,uSplash,uAge,uCx,uIn,uDark,uDy,uFall;
float top(float x){float d=sqrt((x-uCx)*(x-uCx)+4900.)-70.,r=uAge*560.;float front=smoothstep(r+40.,r-60.,d);return uLine+uSplash*(1.-exp(-uAge*22.))*exp(-uAge*2.3)*cos(d*.030-uAge*13.)*exp(-d/(170.+r*.6))*front+uWave*(sin(x*.011+uT*1.7)+.5*sin(x*.023-uT*2.3));}
void main(){float y=top(v.x),slope=top(v.x+1.)-y,deep=v.y-y;float under=smoothstep(-.7,.7,deep);vec2 p=v-vec2(0,uDy);p.x+=under*(sin(v.y*.060+uT*4.5)*2.2+slope*9.)*(uFall+.10);vec4 t=texture(uInk,(p-uText.xy)/uText.zw);vec2 q=(p-uText.xy)/uText.zw;if(q.x<0.||q.y<0.||q.x>1.||q.y>1.)t=vec4(0);
float side=smoothstep(0.,.20,v.x/uRes.x)*smoothstep(1.,.80,v.x/uRes.x),d=max(deep,0.);
float shaft=pow(noise(vec2((v.x+d*.38)*.0105,uT*.32)),2.)*1.5+.5*pow(noise(vec2((v.x+d*.2)*.03,uT*.5+4.)),3.);
float body=under*exp(-d/170.)*(.13+.24*shaft)*side;float line=(smoothstep(1.8,.5,abs(deep))+.30*exp(-abs(deep)/7.))*side;float hot=smoothstep(.10,.5,abs(slope))*line;
vec3 lit=mix(uTone,vec3(1),.35*hot*uDark);float a=clamp(body+line*.85,0.,1.)*uIn;vec4 w=vec4(lit*a,a*mix(1.,.75,uDark));vec3 ink=t.rgb*mix(1.,.80,under*uFall)+uTone*t.a*.20*under*uFall;o=w*(1.-t.a)+vec4(ink,t.a);}`);
      /* the number: lifted out and dropped in, or pushed up from below until it floats */
      const spot = up
        ? t => t < HIT ? g.fs * .16 * E.soft(t / HIT) : g.fs * .16 * Math.exp(-(t - HIT) * 3.2) * Math.cos((t - HIT) * 8.5)
        : t => t < .46 ? -rise * E.io(t / .46) : t < HIT ? -rise * (1 - ((t - .46) / (HIT - .46)) ** 2 * .55) : t < HIT + .12 ? -rise * .45 * (1 - (t - HIT) / .12) : g.fs * .20 * Math.exp(-(t - HIT - .12) * 3.4) * Math.sin((t - HIT - .12) * 9);
      const line = up ? t => lerp(high, low, E.io((t - .25) / .85)) : () => high, END = 3.1, drops = gl.sparks(up ? many(18, i => ({ x: g.cx + (i / 17 - .5) * g.w * .9, y: high + rand(0, g.fs * .5), vy: rand(0, 20), at: .55 + rand(0, .7), life: rand(.5, .8), size: rand(1.2, 2.3), g: 900 })) : many(46, () => { const s = rand(-1, 1); return { x: g.cx + s * g.w * .42, y: high, vx: s * rand(60, 330), vy: -rand(120, 470) * (1.15 - Math.abs(s) * .6), at: HIT + rand(0, .07), life: rand(.55, .95), size: rand(1.1, 2.7), g: 1250 }; }));
      S.go(); S.hush(); S.move([{ opacity: 0 }, { opacity: 0 }], { duration: (END - .03) * 1000, fill: "backwards" });
      const label = S.word("reward-mark", d.barrierText, Math.max(74, g.cx - g.w * .5 - 72), high - 25); label.style.color = up ? col.warn : col.accent; label.animate([{ opacity: 0 }, { opacity: 1, offset: .14 }, { opacity: 1, offset: .75 }, { opacity: 0 }], { duration: (END - .5) * 1000, fill: "both" });
      if (up) label.animate([{ translate: "0 0" }, { translate: `0 ${low - high}px` }], { duration: 850, delay: 250, easing: "cubic-bezier(.65,0,.35,1)", fill: "both" });
      S.scene(t => {
        const lift = S.lift, inn = E.soft(t / .4) * (1 - E.soft((t - END + .8) / .8)), k = 1 - E.soft((t - END + .8) / .5);
        gl.fill(pool, { uInk: text, uText: text.box, uTone: tone, uLine: line(t) - lift, uWave: 1.3, uSplash: up ? 11 : 30, uAge: Math.max(0, t - HIT), uCx: g.cx, uIn: inn, uDark: col.dark ? 1 : 0, uDy: spot(t) - lift, uFall: up ? k * (1 - E.soft((t - .5) / .6)) : k, uT: t });
        drops.draw(t, { cold: tone, hot: col.dark ? tone.map(c => lerp(c, 1, .5)) : tone, stretch: .012, solid: 1 });
      }, END, { gpu: true });
      S.at(HIT + .75, () => S.card(d.card));
    }

    /* Something that happens inside a rank card. Its piece waits out of sight until everything `needs` lists is ready, then
       make(ready, { w, h }) → { dur, draw(t) } draws over banner and piece, under the words. */
    function onCard(label, needs, make) {
      const holder = label.querySelector(".rk.stage"), mine = run, gl = stage; if (!holder) return;
      const h = label.offsetHeight, w = h * 3.5, scale = Math.min(2, (root.devicePixelRatio || 1) * 1.25), view = doc.createElement("canvas"), ctx = view.getContext("2d");
      view.className = "rk reward-wear"; view.width = Math.round(w * scale); view.height = Math.round(h * scale); holder.append(view); extras.push(view); label.classList.add("is-arriving");
      let begun = false; const done = () => { label.classList.remove("is-arriving", "is-bare"); view.remove(); };
      S.at(now() + 3, () => { if (!begun) { begun = true; done(); } });   /* it should take a blink. If not, the card is complete without it */
      Promise.all(needs).then(ready => {
        if (mine !== run || begun) return;
        begun = true; clearTimers(); if (!ready[0]) return done();
        const show = make(ready, { w, h });
        S.scene(t => { gl.into(ctx, w, h, () => show.draw(t)); if (show.over) label.classList.remove("is-arriving"); }, show.dur, { from: now(), gpu: true, end: done });
      }, () => { if (mine === run) done(); });
    }

    function wear(d, clean) {
      const label = S.card(d.card), gl = S.gpu; if (!gl) return;
      const old = clean ? "-rusty" : "";
      /* the state it is leaving, eaten away: rust spreads from many places at once, cleaning goes from one side to the other */
      const eat = `uniform sampler2D uBanner,uPiece,uMould;uniform float uK;void main(){vec2 p=v/uRes;float R=uRes.x/uRes.y;vec2 q=(vec2(p.x*R,p.y)-vec2(R*.82857,.52))/1.25+.5;vec4 s=q.x<0.||q.y<0.||q.x>1.||q.y>1.?vec4(0):texture(uPiece,q);vec3 c=texture(uBanner,p).rgb*(1.-s.a)+s.rgb;vec2 z=vec2(p.x*R,p.y);float n=fbm(z*5.)*.62+fbm(z*19.+7.)*.38;
${clean ? "float x=p.x+(p.y-.5)*.10+(n-.5)*.09-mix(.30,1.16,uK);float a=smoothstep(-.004,.004,x);float hot=exp(-abs(x)*90.)+.35*exp(-abs(x)*16.);vec3 g=vec3(1.,.93,.80)*hot*(.75+.5*noise(z*60.+uT*9.))*step(.001,uK)*step(uK,.999);o=vec4(c*a+g,a);"
    : "float in_=q.x<0.||q.y<0.||q.x>1.||q.y>1.?0.:textureLod(uMould,q,3.5).a;n+=.16*in_-.10*smoothstep(.9,.4,in_)*step(.05,in_);float t=mix(.12,.98,uK);float a=smoothstep(t-.012,t+.02,n);float rim=smoothstep(t+.13,t,n)*a;c*=1.-.62*rim;o=vec4(c*a,a);"}}`;
      onCard(label, [gl.picture(`${base}${d.rank}-banner${old}.webp`), gl.picture(`${base}${d.rank}${old}.webp`), gl.picture(`${base}${d.rank}.webp`, true), gl.prepare(clean ? "restore" : "weather", eat)], ([banner, piece, mould, paint]) => {
        const dur = clean ? 1.35 : 2.6;
        return { dur: dur + .6, over: true, draw(t) { gl.fill(paint, { uBanner: banner, uPiece: piece, uMould: mould, uK: clamp((t - .5) / dur), uT: t }); } };
      });
    }

    /* ═══════════════ public ═══════════════ */
    function clearTimers() { timers.forEach(clearTimeout); timers = []; }
    function reset() {
      run++; clearTimers(); cancelAnimationFrame(raf); raf = 0; scenes = [];
      if (digits && touched) { digits.getAnimations().forEach(a => a.cancel()); digits.removeAttribute("style"); }
      touched = false;
      host.card()?.classList.remove("is-arriving", "is-bare"); tidy(); digits = null;
    }
    function ready() {
      began = performance.now(); const scale = Math.min(root.devicePixelRatio || 1, 2);
      sheet.width = innerWidth * scale; sheet.height = innerHeight * scale; ink.setTransform(scale, 0, 0, scale, 0, 0); S.g = geometry(); S.col = palette();
    }
    function play(plan) {
      reset(); digits = pickDigits(plan.data.text); touched = true; ready();
      try { (FX[plan.id] || FX.stop)({ ...plan.data, card: plan.card }); }
      catch (error) { console.error(error); reset(); if (plan.card) host.present(plan.card); }   /* a graphics card that says no must never cost you the news */
    }
    /* The timer's own motions: "start", "stop", "inspection" { since, tone(seconds) }, "expiry". They leave the number alone. */
    function motion(name, options) {
      reset(); digits = doc.querySelector("#timer-digits"); if (!digits?.getClientRects().length) { digits = null; return; }
      ready(); const style = root.CTTimerStyles?.of(host.style?.());
      try { if (style?.[name]) style[name](S, options); else FX[name](options); } catch (error) { console.error(error); reset(); }
    }
    /* Gets the rings ready while nothing else is going on, so the first start does not have to. */
    function warm() { try { gpu()?.prepare("rings", WATER).catch(() => {}); } catch { /* no rings, then */ } }
    return { play, motion, warm, reset, effects: Object.keys(FX) };
  }
  root.CTRewardFX = { create };
})(globalThis);

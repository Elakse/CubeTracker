/* Rank cards: the QBo corner piece, path-traced in a different material for every rank.
   The pictures live in assets/ranks/ and rank-cards.css puts the right one on each card, so a card is complete
   without this file. All this adds is motion: the piece turns slowly to show its sides, always coming back to its face,
   and follows the pointer while you hover.
   Public API (window.CTRank):
     RANKS             material id per level (1 = Sub 60 … 12 = Sub 5; 0 = not ranked yet)
     layers()          markup for the decoration layers of a .rank-card
     mount(scope)      bring the cards inside scope to life; safe to call repeatedly
     unmount(scope)    stop them and give their memory back
     base              where the pictures are
     motionOff()       true when Settings → Reward animations is off or the OS asks for reduced motion
   A rusty piece has seized up: it holds still until the pull is strong enough, then gives a little, all at once. */
(function (root) {
  "use strict";
  const doc = root.document;
  const RANKS = [null, "clay", "stone", "bronze", "steel", "gold", "ember", "obsidian", "sapphire", "prism", "aurora", "nebula", "eclipse"];
  /* Each sheet holds one turn, left to right; the middle frame is the still, square to you. A rusty piece has less of it. */
  const SHEET = { name: "-sway", cols: 6, frames: 35 }, RUSTY = { name: "-rusty-sway", cols: 5, frames: 13 }, REST = .5;
  const PERIOD = 9, REACH = .5;             /* idle: seconds per turn and back, and how much of the arc it uses */
  const FOLLOW = 5, KEEP = 3;               /* how fast it chases its target; how many sheets stay in memory */
  const STUCK = .22, SLIP = 16;             /* rust: how far the target must get before the piece gives, and how fast it then does */
  const base = new URL("ranks/", doc?.currentScript?.src || "http://localhost/assets/").href;
  const motionOff = () => doc?.documentElement.dataset.rewardMotion === "off" || Boolean(root.matchMedia?.("(prefers-reduced-motion:reduce)").matches);

  /* ── sheets: loaded when a card first moves, the least recently used one is dropped ── */
  const sheets = new Map();
  function sheet(id) {
    const known = sheets.get(id);
    sheets.delete(id);
    const entry = known || { img: new Image(), ready: false };
    sheets.set(id, entry);
    if (!known) {
      entry.img.src = `${base}${id}.webp`;
      entry.img.decode().then(() => { entry.ready = true; }, () => {});   /* a missing sheet stays "not ready": the still remains, and nobody asks again */
      for (const old of sheets.keys()) { if (sheets.size <= KEEP) break; if (![...live].some(p => p.awake && p.id === old)) sheets.delete(old); }
    }
    return entry;
  }

  /* ── pieces ── */
  /* A turn that rests on the face: out to one side, back, a pause, out to the other. */
  function linger(turns) { const s = Math.sin(turns * Math.PI * 2); return Math.sign(s) * Math.abs(s) ** 2.2; }
  const live = new Set();
  let raf = 0, last = 0;
  class Piece {
    constructor(host, card) {
      this.host = host; this.card = card; this.canvas = null; this.rusty = card.classList.contains("is-rusty"); this.sheet = this.rusty ? RUSTY : SHEET; this.id = RANKS[card.dataset.tier] + this.sheet.name;
      this.at = REST; this.time = 0; this.pointer = null; this.drawn = -1; this.goal = null;
      /* In a list only the rank you hold moves by itself; the others wake up under the pointer. */
      this.always = !card.closest(".ranks-scroll") || card.classList.contains("is-here");
      this.gone = new AbortController();
      const on = (type, fn) => card.addEventListener(type, fn, { signal: this.gone.signal, passive: true });
      on("pointermove", e => { const box = card.getBoundingClientRect(); this.pointer = Math.min(1, Math.max(0, (e.clientX - box.left) / box.width)); wake(); });
      on("pointerleave", () => { this.pointer = null; });
    }
    get awake() { return this.always || this.pointer != null || Math.abs(this.at - REST) > .004; }
    get hidden() {
      const dialog = doc.querySelector("dialog[open]");
      return dialog ? !dialog.contains(this.card) : doc.body.classList.contains("sidebar-open");
    }
    step(dt) {
      if (!this.awake || this.hidden) return;
      const { img, ready } = sheet(this.id);
      if (!ready) return;
      if (this.pointer == null && this.always) this.time += dt;
      const target = this.pointer ?? (this.always ? REST + REACH * linger(this.time / PERIOD) : REST);
      if (this.rusty) this.creak(target, dt); else this.at += (target - this.at) * (1 - Math.exp(-dt * FOLLOW));
      if (this.awake) this.draw(img); else this.rest();
    }
    /* Rust: nothing, nothing, then it jumps to where it was being pulled and catches again. */
    creak(target, dt) {
      if (this.goal == null && Math.abs(target - this.at) > (target === REST ? .03 : STUCK)) this.goal = target;
      if (this.goal == null) return;
      this.at += (this.goal - this.at) * (1 - Math.exp(-dt * SLIP));
      if (Math.abs(this.goal - this.at) < .008) { this.at = this.goal; this.goal = null; }
    }
    /* Back on its face: hand over to the still, which is sharper. */
    rest() { this.at = REST; this.drawn = -1; if (this.canvas) { this.canvas.width = 0; this.canvas.remove(); this.canvas = null; } this.host.classList.remove("is-moving"); }
    /* Two neighbouring frames, blended by how far between them we are. */
    draw(img) {
      if (!this.canvas) { this.canvas = doc.createElement("canvas"); this.ctx = this.canvas.getContext("2d"); this.host.append(this.canvas); this.host.classList.add("is-moving"); }
      const last = this.sheet.frames - 1, at = this.at * last, i = Math.min(last - 1, Math.floor(at)), mix = at - i, size = img.naturalWidth / this.sheet.cols, { ctx, canvas } = this;
      if (Math.abs(at - this.drawn) < .01) return;
      this.drawn = at;
      if (canvas.width !== size) canvas.width = canvas.height = size;
      ctx.globalCompositeOperation = "copy"; ctx.globalAlpha = 1 - mix; this.frame(img, i, size);
      ctx.globalCompositeOperation = "lighter"; ctx.globalAlpha = mix; this.frame(img, i + 1, size);
    }
    frame(img, i, size) { const { cols } = this.sheet; this.ctx.drawImage(img, i % cols * size, Math.floor(i / cols) * size, size, size, 0, 0, size, size); }
    release() { this.gone.abort(); live.delete(this); delete this.host.dataset.live; this.rest(); }
  }
  /* ── not ranked yet ── every pixel of "mould-order" says which pellet it belongs to (1…500), so the first n can be shown exactly */
  let mould, held;
  const pixels = name => new Promise((done, fail) => { const img = new Image(); img.onload = () => { const c = doc.createElement("canvas"); c.width = img.naturalWidth; c.height = img.naturalHeight; const ctx = c.getContext("2d", { willReadFrequently: true }); ctx.drawImage(img, 0, 0); done({ c, ctx, data: ctx.getImageData(0, 0, c.width, c.height) }); }; img.onerror = fail; img.src = `${base}${name}.webp`; });
  async function fill(host, count) {
    try {
      const [full, order] = await (mould ||= Promise.all([pixels("mould-full"), pixels("mould-order")]));
      const id = order.data.data, { width, height } = full.c;
      const layer = (from, to) => {
        const view = doc.createElement("canvas"), out = new ImageData(new Uint8ClampedArray(full.data.data), width);
        for (let i = 0; i < id.length; i += 4) { const pellet = id[i] + 256 * id[i + 1]; out.data[i + 3] = pellet > from && pellet <= to ? 255 : 0; }
        view.width = width; view.height = height; view.getContext("2d").putImageData(out, 0, 0); return view;
      };
      /* the clay of the solve just made drops in on top of the rest */
      const before = held !== undefined && held < count && !motionOff() ? held : count, views = [layer(0, before)]; held = count;
      if (before < count) views.push(layer(before, count));
      host.replaceChildren(...views);
      views[1]?.animate([{ transform: "translateY(-26%)", opacity: 0, easing: "cubic-bezier(.5,0,.9,.6)" }, { transform: "none", opacity: 1, offset: .62, easing: "ease-out" }, { transform: "translateY(-1.6%)", offset: .8, easing: "ease-in" }, { transform: "none" }], { duration: 520 });
    } catch { mould = null; }   /* the empty mould and the number still say it */
  }

  function tick(now) {
    const dt = Math.min(.05, (now - last) / 1000); last = now;
    for (const piece of [...live]) { if (!piece.host.isConnected) piece.release(); else if (!doc.hidden && !motionOff()) piece.step(dt); }
    raf = [...live].some(p => p.awake) ? requestAnimationFrame(tick) : 0;   /* idle when nothing is moving */
  }
  function wake() { if (!raf && live.size) { last = performance.now(); raf = requestAnimationFrame(tick); } }

  const layers = () => '<span class="rk stage" aria-hidden="true"><span class="rk piece"></span></span><i class="rk scrim"></i>';
  function mount(scope = doc) {
    scope.querySelectorAll(".rk.piece:not([data-live])").forEach(host => {
      const card = host.closest(".rank-card");
      if (!card) return;
      if (card.dataset.tier === "0") { host.dataset.live = "1"; fill(host, Math.round(500 * (parseFloat(card.style.getPropertyValue("--p")) || 0))); return; }
      if (!RANKS[card.dataset.tier]) return;
      host.dataset.live = "1"; live.add(new Piece(host, card));
    });
    wake();
  }
  function unmount(scope = doc) { for (const piece of [...live]) if (scope.contains(piece.host)) piece.release(); }
  root.CTRank = { RANKS, base, layers, mount, unmount, motionOff };
})(globalThis);

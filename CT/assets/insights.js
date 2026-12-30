/* Insights: a banner with the rank, and a way into one screen per question (window.CTInsights).

   create(host, ctx) -> { update(), destroy() }     host: the element to fill
     ctx is everything it needs from the app, so it knows nothing about it:
       page(), setPage(id)        the open screen ("" is the front), and saying which one it is now
       title(name, back)          names the page; back is what its title does, or null on the front
       all(), data()              every solve of the category, and those of the chosen range, oldest first
       status(), ladder(), interval(mean)     the rank, every rank's time, and the slack before one rusts
       target(), setTarget(v)     the goal in seconds
       value(s), format(v, digits), average(list, n), rolling(list, n)
       dateOf(s), dayLabel(s)     Date or null, and a short label such as "Jul 3"
       replay(s)                  { ms, at: [ms of each turn] } of a virtual solve, or null
       virtual()                  whether the category is the virtual cube's
       months(solves, count)      the calendar's markup, shared with Overview
       rankLayers(), mountRank(host), unmountRank(host), ranks()     the rank's picture, and the list of all of them
       esc(text), icon(name), open(id), reduced()

   To add a screen: an entry in SCREENS. `tile` gives the front its figure and its small drawing, `view` its markup,
   and `bind` puts the charts in. The maths belongs in insights-model.js. */
(function (root) {
  "use strict";
  const decimals = (t) => (t % 1 === 0 ? 0 : t * 10 % 1 === 0 ? 1 : 2);
  const M = root.CTInsightsModel || require("./insights-model.js");
  /* As many decimals as the edges of the bars need. */
  const places = (step) => (step % 1 ? (Math.round(step * 100) % 10 ? 2 : 1) : 0);
  const clamp = (v, lo, hi) => Math.min(hi, Math.max(lo, v));
  const count = (n) => Math.round(n).toLocaleString("en");
  const plural = (n, word) => `${count(n)} ${word}${n === 1 ? "" : "s"}`;
  const rect = (x, y, w, h, cls, i = 0, extra = "") => `<rect class="${cls}" x="${x.toFixed(1)}" y="${y.toFixed(1)}" width="${Math.max(.5, w).toFixed(1)}" height="${Math.max(0, h).toFixed(1)}" rx="${Math.min(6, w / 2.4).toFixed(1)}" style="--i:${i}"${extra}/>`;
  const text = (x, y, words, cls = "", at = "middle") => `<text x="${x.toFixed(1)}" y="${y.toFixed(1)}" text-anchor="${at}" class="${cls}">${words}</text>`;

  /* ------------------------------------------------------------ figures: each one worked out when a screen first asks */
  function figures(ctx) {
    const lazy = {}, own = (name, make) => Object.defineProperty(lazy, name, { configurable: true, get() { const value = make(); Object.defineProperty(lazy, name, { value }); return value; } });
    own("all", () => ctx.all());
    own("every", () => lazy.all.map(ctx.value));
    own("data", () => ctx.data());
    own("values", () => lazy.data.map(ctx.value));
    own("mean", () => M.mean(lazy.values));
    /* As many solves before the range, or at least half as many: fewer would say nothing. */
    own("before", () => { const n = lazy.data.length, from = lazy.all.length - n, v = lazy.every.slice(Math.max(0, from - n), from); return n && v.length >= Math.max(10, n / 2) ? v : null; });
    own("shift", () => { const was = lazy.before && M.mean(lazy.before); return was == null || lazy.mean == null ? null : lazy.mean - was; });
    own("window", () => (lazy.data.length >= 300 ? 100 : lazy.data.length >= 40 ? 12 : 5));
    /* It starts before the range, so the line is there from the left edge. */
    own("trend", () => { const n = lazy.data.length, lead = Math.min(lazy.all.length - n, lazy.window - 1); return ctx.rolling(lazy.all.slice(lazy.all.length - n - lead), lazy.window).slice(lead); });
    own("bins", () => M.bins(lazy.values));
    own("low", () => M.quantile(lazy.values, .1));
    own("high", () => M.quantile(lazy.values, .9));
    own("latest", () => lazy.every.slice(-500));
    own("times", () => lazy.data.map((s) => { const d = ctx.dateOf(s); return d ? d.getTime() : null; }));
    own("sessions", () => M.sessions(lazy.times));
    own("form", () => M.form(lazy.values, lazy.sessions));
    own("weekdays", () => M.weekdayMeans(lazy.values, lazy.data.map((s) => { const d = ctx.dateOf(s); return d ? (d.getDay() + 6) % 7 : null; })));
    /* Solves a day, today first, for the last 28 weeks. */
    own("days", () => {
      const out = Array(196).fill(0), now = new Date(); now.setHours(12, 0, 0, 0);
      for (let i = lazy.all.length - 1; i >= 0; i--) {
        const d = ctx.dateOf(lazy.all[i]); if (!d) continue;
        const day = new Date(d); day.setHours(12, 0, 0, 0);
        const ago = Math.round((now - day) / 864e5);
        if (ago > 230) break;
        if (ago >= 0 && ago < out.length) out[ago]++;
      }
      return out;
    });
    own("turning", () => M.turning(lazy.data.map(ctx.replay).filter(Boolean)));
    /* What the rank asks for next: the way back when it rusted, otherwise the next one. */
    own("goal", () => {
      const s = ctx.status(), next = ctx.ladder()[s.tier] ?? null;
      if (s.rusty) return { at: s.threshold + ctx.interval(s.threshold), words: "to shine again", done: "It shines again" };
      return next == null ? null : { at: next, words: `to sub ${ctx.format(next, decimals(next))}`, done: `Sub ${ctx.format(next, decimals(next))}` };
    });
    return lazy;
  }

  /* ------------------------------------------------------------ drawings shared by the front and the screens */
  function bars(b, w, h, { top = 0, tone = () => "", before = null, animate = false } = {}) {
    const most = Math.max(1e-9, ...share(b), ...(before ? share(before) : [])), bw = w / b.counts.length, y = (v) => h - v / most * (h - top);
    const now = share(b).map((v, i) => rect(i * bw + bw * .09, Math.min(h - 2, y(v)), bw * .82, Math.max(2, h - y(v)), `ins-bar ${tone(b.from + i * b.step, i)}${animate ? " rise" : ""}`, i)).join("");
    const was = before ? `<path class="ins-was${animate ? " fade" : ""}" d="M${share(before).map((v, i) => `${((i + .5) * bw).toFixed(1)},${y(v).toFixed(1)}`).join("L")}"/>` : "";
    return { svg: now + was, x: (v) => (v - b.from) / b.step * bw, bw, y, most };
  }
  const share = (b) => { const all = b.counts.reduce((x, y) => x + y, 0) || 1; return b.counts.map((n) => n / all); };
  function stretches(f, w, h, animate) {
    const most = Math.max(.01, ...f.stretches.map((v) => Math.abs(v ?? 0))), bw = w / f.stretches.length, mid = h / 2;
    return f.stretches.map((v, i) => { if (v == null) return ""; const k = Math.max(3, Math.abs(v) / most * (mid - 2)); return rect(i * bw + bw * .08, v < 0 ? mid - k : mid, bw * .84, k, `ins-bar ${i === f.best ? "best" : v < 0 ? "good" : "off"}${animate ? (v < 0 ? " rise" : " fall") : ""}`, i); }).join("");
  }
  function course(series, w, h, top, bottom) {
    const at = M.sample(series, 400), v = at.map((i) => series[i]);
    if (at.length < 2) return null;
    const lo = Math.min(...v), hi = Math.max(...v), x = (i) => i / (series.length - 1) * w, y = (t) => top + (t - lo) / (hi - lo || 1) * -1 * (h - top - bottom) + (h - top - bottom);
    return { d: "M" + at.map((i) => `${x(i).toFixed(1)},${y(series[i]).toFixed(1)}`).join("L"), x, y, lo, hi, from: at[0], to: at.at(-1), best: at[v.indexOf(lo)] };
  }

  /* ------------------------------------------------------------ the screens */
  /* What is left under the figure for the main drawing: a screen never scrolls. */
  const room = () => { const el = document.querySelector(".ins-screen"), top = el?.querySelector(".ins-top"); return el && top ? el.clientHeight - top.offsetHeight - parseFloat(getComputedStyle(el).rowGap || 0) : innerHeight - 440; };
  const SCREENS = [
    { id: "rank", name: "Rank", ranged: false,
      view({ f, ctx, fmt }) {
        const s = ctx.status();
        return `<div class="ins-top"><b class="ins-figure" data-ref="mean"></b><p class="ins-say" data-ref="say"></p></div>
          <div class="ins-plot cap" data-ref="cap"></div>
          <button class="ins-ladder" data-act="ranks" aria-label="All ranks"><i class="ins-rail"><i data-ref="rail"></i></i>${ctx.ladder().map((t, i) => `<span class="${i < s.tier ? "won" : ""}${i === s.tier - 1 ? " mine" : ""}" style="--at:${(i + .5) / ctx.ladder().length}"><i></i><b>${fmt(t, decimals(t))}</b></span>`).join("")}</button>`;
      },
      bind(k) {
        const { f, ctx, fmt, ref } = k, v = f.latest, b = M.bins(v, 28), end = b.from + b.step * b.counts.length;
        if (!v.length) return;
        let cap = Math.min(end, Math.ceil((M.quantile(v, .9) ?? end) * 10) / 10);
        const s = ctx.status(), L = ctx.ladder(), place = (m) => { let i = L.findIndex((t) => m >= t); if (i < 0) return 1; const over = i ? L[i - 1] : L[0] * 1.5; return (i + .5 - clamp((m - L[i]) / (over - L[i]), 0, 1)) / L.length; };
        let node = null;
        const say = () => {
          const m = M.capped(v, cap), over = v.filter((t) => t > cap).length, g = f.goal;
          k.number("mean", m, fmt);
          const gap = g ? m - g.at : null;
          ref("say").textContent = !s.ready ? `${count(500 - s.count)} solves to your first rank` : !g ? "The last rank there is" : gap < 0 ? g.done : `${fmt(Math.max(.01, gap))} ${g.words}`;
          ref("say").classList.toggle("won", gap != null && gap < 0);
          ref("rail").style.setProperty("--to", clamp(place(m), 0, 1));
          if (!node) return;
          node.style.setProperty("--x", `${k.capX(cap)}px`);
          node.querySelector("b").textContent = fmt(cap, 1); node.querySelector("small").textContent = over ? `${count(over)} over` : "none over";
          node.setAttribute("aria-valuenow", cap); node.setAttribute("aria-valuetext", `No solve over ${fmt(cap, 1)}: mean ${fmt(m)}`);
          node.classList.toggle("flip", k.capX(cap) > k.capW - 170);
          k.host.querySelectorAll(".cap .ins-bar").forEach((bar, i) => bar.classList.toggle("out", b.from + (i + .5) * b.step > cap));
        };
        k.box(ref("cap"), () => (k.phone() ? 250 : Math.max(170, room() - 118)), (w, h, animate) => {
          const base = h - 28, d = bars(b, w, base, { top: 64, tone: () => "good", animate });
          k.capX = (t) => clamp(d.x(t), 0, w); k.capW = w;
          const every = Math.ceil(46 / d.bw);
          const el = k.svg(w, h, d.svg + b.counts.map((_, i) => (i % every ? "" : text(i * d.bw, h - 6, fmt(b.from + i * b.step, places(b.step)), "", i ? "middle" : "start"))).join(""), "How your last 500 solves are spread");
          return { svg: el, after: say };
        });
        const plot = ref("cap");
        plot.insertAdjacentHTML("beforeend", `<div class="ins-cap" role="slider" tabindex="0" aria-label="Slowest solve allowed" aria-valuemin="${b.from}" aria-valuemax="${end}"><i></i><span><b></b><small></small></span></div>`);
        node = plot.querySelector(".ins-cap");
        const go = (t) => { cap = clamp(Math.round(t * 10) / 10, b.from + b.step, end); say(); };
        const from = (e) => { const r = plot.getBoundingClientRect(); go(b.from + (e.clientX - r.left) / r.width * (end - b.from)); };
        plot.addEventListener("pointerdown", (e) => { plot.setPointerCapture(e.pointerId); plot.classList.add("held"); from(e); });
        plot.addEventListener("pointermove", (e) => { if (plot.classList.contains("held")) from(e); });
        for (const type of ["pointerup", "pointercancel"]) plot.addEventListener(type, () => plot.classList.remove("held"));
        node.addEventListener("keydown", (e) => { const d = { ArrowLeft: -.1, ArrowDown: -.1, ArrowRight: .1, ArrowUp: .1, PageDown: -1, PageUp: 1 }[e.key]; if (d) { e.preventDefault(); go(cap + d); } });
        say();
      } },

    { id: "progress", name: "Progress",
      tile: ({ f, fmt }) => ({ value: f.shift == null ? fmt(f.mean) : Math.abs(f.shift) < .005 ? "as before" : `${fmt(Math.abs(f.shift))} ${f.shift < 0 ? "faster" : "slower"}`, draw: (w, h) => { const c = course(f.trend, w, h, 6, 8); return c ? `<path class="ins-line" d="${c.d}"/>` : ""; } }),
      view({ f, ctx, fmt }) {
        const s = f.shift, n = f.before?.length;
        const forms = [1, 5, 12, 100, 1000].filter((n) => f.all.length >= n).map((n) => {
          const now = n === 1 ? f.every.at(-1) : ctx.average(f.all, n), best = M.lowest(n === 1 ? f.every : ctx.rolling(f.all, n));
          const same = best && Number.isFinite(now) && now - best.v < .005;
          return `<div class="ins-row"><span>${n === 1 ? "single" : `ao${n}`}</span><b>${fmt(now)}</b><b class="best">${fmt(best?.v)}</b><i>${same ? "now" : best ? ctx.esc(ctx.dayLabel(f.all[best.i])) : ""}</i></div>`;
        }).join("");
        return `<div class="ins-top"><b class="ins-figure" data-ref="mean"></b>${s == null ? '<p class="ins-say">mean</p>' : `<p class="ins-say${s < -.005 ? " won" : ""}">${Math.abs(s) < .005 ? "the same as" : `${fmt(Math.abs(s))} ${s < 0 ? "faster" : "slower"} than`} the ${count(n)} before</p>`}</div>
          <div class="ins-plot" data-ref="trend"></div>
          <div class="ins-table"><div class="ins-row head"><span></span><b>now</b><b>best</b><i></i></div>${forms}</div>`;
      },
      bind(k) {
        const { f, ctx, fmt, ref } = k;
        k.number("mean", f.mean, fmt);
        k.box(ref("trend"), () => (k.phone() ? 230 : Math.max(200, room())), (w, h, animate) => {
          const c = course(f.trend, w, h - 26, 16, 26);
          if (!c) return { svg: k.svg(w, h, text(w / 2, h / 2, "A few more solves and a line starts here", "ins-hint"), "No trend yet") };
          const id = "ins-fall", base = h - 26, side = c.x(c.best) > w - 60 ? "end" : c.x(c.best) < 60 ? "start" : "middle";
          const el = k.svg(w, h, `<defs><linearGradient id="${id}" x1="0" x2="0" y1="0" y2="1"><stop offset="0" class="ins-stop"/><stop offset="1" class="ins-stop end"/></linearGradient></defs>
            <path class="ins-ground${animate ? " fade" : ""}" fill="url(#${id})" d="${c.d}L${c.x(c.to)},${base}L${c.x(c.from)},${base}Z"/><path class="ins-line${animate ? " draw" : ""}" pathLength="1" d="${c.d}"/>
            <g class="${animate ? "fade" : ""}"><circle class="ins-point" cx="${c.x(c.best)}" cy="${c.y(c.lo)}" r="5"/>${text(c.x(c.best), c.y(c.lo) + 24, fmt(c.lo), "ins-strong", side)}</g>
            ${text(0, h - 4, ctx.esc(ctx.dayLabel(f.data[c.from])), "", "start")}${text(w, h - 4, ctx.esc(ctx.dayLabel(f.data[c.to])), "", "end")}`, `Average of ${f.window} over ${plural(f.data.length, "solve")}, best ${fmt(c.lo)}`);
          return { svg: el, count: f.data.length, nearest: (t) => Math.round(t * (f.data.length - 1)), at: (i) => { i = clamp(i, c.from, c.to); const v = f.trend[i], s = f.data[i]; return v == null || !Number.isFinite(v) ? null : { x: c.x(i), y: c.y(v), open: s.id, html: `<b>${fmt(v)}</b><span>ao${f.window} · ${ctx.esc(ctx.dayLabel(s))}</span>` }; } };
        });
      } },

    { id: "consistency", name: "Consistency",
      tile: ({ f, fmt }) => ({ value: `${fmt(f.low)} – ${fmt(f.high)}`, draw: (w, h) => bars(f.bins, w, h, { top: 2, tone: (v) => (v + f.bins.step > f.low && v < f.high ? "best" : "dim") }).svg }),
      view: ({ f, fmt }) => `<div class="ins-top"><b class="ins-figure long">${fmt(f.low)}<i>–</i>${fmt(f.high)}</b><p class="ins-say">8 of every 10 solves</p></div>
          <div class="ins-plot" data-ref="spread"></div>
          <div class="ins-goal"><div class="ins-top"><b class="ins-figure" data-ref="share"></b><p class="ins-say" data-ref="moved"></p></div>
            <div class="ins-step"><button data-act="less" aria-label="Lower goal">−</button><b data-ref="goal"></b><button data-act="more" aria-label="Raise goal">+</button></div>
            <div class="ins-dots" data-ref="dots" aria-hidden="true">${Array.from({ length: 100 }, (_, i) => `<i style="--i:${i}"></i>`).join("")}</div></div>`,
      bind(k) {
        const { f, ctx, fmt, ref } = k, wasBins = f.before && M.over(f.bins, f.before);
        k.box(ref("spread"), () => (k.phone() ? 220 : Math.max(200, room())), (w, h, animate) => {
          const base = h - 26, b = f.bins, d = bars(b, w, base, { top: 26, animate, before: wasBins, tone: (v) => (v + b.step > f.low && v < f.high ? "best" : "dim") }), every = Math.ceil(46 / d.bw), digits = places(b.step);
          const el = k.svg(w, h, d.svg + b.counts.map((_, i) => (i % every ? "" : text(i * d.bw, h - 4, fmt(b.from + i * b.step, digits), "", i ? "middle" : "start"))).join("") + (wasBins ? text(w, 14, `the ${count(f.before.length)} before`, "ins-was-name", "end") : ""), "How your times are spread");
          const total = b.counts.reduce((x, y) => x + y, 0) || 1;
          return { svg: el, count: b.counts.length, nearest: (t) => clamp(Math.floor(t * b.counts.length), 0, b.counts.length - 1), at: (i) => ({ x: (i + .5) * d.bw, y: d.y(b.counts[i] / total), html: `<b>${plural(b.counts[i], "solve")}</b><span>${fmt(b.from + i * b.step, digits)} – ${i === b.counts.length - 1 ? "∞" : fmt(b.from + (i + 1) * b.step, digits)}</span>` }) };
        });
        const under = (v, t) => (v.length ? v.filter((x) => x < t).length / v.length : 0);
        const show = () => {
          const t = ctx.target(), now = under(f.values, t), was = f.before && under(f.before, t), points = was == null ? 0 : Math.round(now * 100) - Math.round(was * 100);
          k.number("share", now * 100, (v) => `${Math.round(v)}%`);
          ref("goal").textContent = `< ${fmt(t, decimals(t))}`;
          ref("moved").textContent = was == null ? "under your goal" : points ? `${Math.abs(points)} points ${points > 0 ? "more" : "less"} than before` : "the same as before";
          ref("moved").classList.toggle("won", points > 0);
          [...ref("dots").children].forEach((dot, i) => dot.classList.toggle("on", i < Math.round(now * 100)));
        };
        const move = (up) => { const t = ctx.target(), step = t < 20 || (t === 20 && !up) ? .5 : t < 60 || (t === 60 && !up) ? 1 : 5; ctx.setTarget(Math.max(.5, t + (up ? step : -step))); show(); };
        k.act("less", () => move(false)); k.act("more", () => move(true));
        show();
      } },

    { id: "session", name: "Session",
      tile: ({ f }) => ({ value: f.form.best < 0 ? "not enough yet" : `best at ${span(f.form)}`, draw: (w, h) => (f.form.best < 0 ? "" : stretches(f.form, w, h)) }),
      view({ f, ctx, fmt }) {
        const g = f.form, last = f.sessions.filter((s) => s.to - s.from >= 10).slice(-8).reverse();
        const all = last.map((s) => { const v = f.values.slice(s.from, s.to); return { s, n: v.length, low: M.quantile(v, .1), high: M.quantile(v, .9), mean: M.mean(v) }; }).filter((r) => r.mean != null);
        const lo = Math.min(...all.map((r) => r.low)), hi = Math.max(...all.map((r) => r.high)), at = (v) => (v - lo) / (hi - lo || 1);
        const top = g.best < 0 ? `<b class="ins-figure long">Not yet</b><p class="ins-say">It takes a few sessions of 30 solves or more</p>` : `<b class="ins-figure long">${g.best * g.size + 1}<i>–</i>${(g.best + 1) * g.size}</b><p class="ins-say">${g.stretches[g.best] < 0 ? `your best stretch, ${Math.abs(g.stretches[g.best]).toFixed(1)}% faster` : "your best stretch"}</p>`;
        return `<div class="ins-top">${top}</div>${g.best < 0 ? "" : '<div class="ins-plot" data-ref="form"></div>'}
          <div class="ins-sessions">${all.map((r, i) => `<div style="--i:${i}"><span>${ctx.esc(ctx.dayLabel(f.data[r.s.from]))}</span><i class="ins-range"><i style="--a:${at(r.low)};--b:${at(r.high)}"></i><i class="dot" style="--a:${at(r.mean)}"></i></i><small>${count(r.n)}</small><b>${fmt(r.mean)}</b></div>`).join("")}</div>`;
      },
      bind(k) {
        const { f, fmt, ref } = k, g = f.form;
        if (g.best < 0) return;
        k.box(ref("form"), () => (k.phone() ? 210 : Math.max(200, room())), (w, h, animate) => {
          const base = h - 26, bw = w / g.stretches.length, most = Math.max(...g.stretches.map((v) => Math.abs(v ?? 0)));
          const el = k.svg(w, h, stretches(g, w, base, animate) + g.stretches.map((_, i) => text((i + .5) * bw, h - 4, i * g.size + 1, i === g.best ? "ins-strong" : "")).join(""), `Pace along a session, best at solves ${span(g)}`);
          return { svg: el, count: g.stretches.length, nearest: (t) => clamp(Math.floor(t * g.stretches.length), 0, g.stretches.length - 1), at: (i) => { const v = g.stretches[i]; return v == null ? null : { x: (i + .5) * bw, y: base / 2 - Math.max(0, -v) / most * (base / 2), html: `<b>${Math.abs(v).toFixed(1)}% ${v < 0 ? "faster" : "slower"}</b><span>solves ${i * g.size + 1}–${(i + 1) * g.size}</span>` }; } };
        });
      } },

    { id: "activity", name: "Activity", ranged: false,
      tile: ({ f }) => ({ value: `${count(f.days.slice(0, 28).reduce((a, b) => a + b, 0))} in 4 weeks`, draw(w, h) {
        const weeks = Math.max(8, Math.min(27, Math.floor(w / (h / 7)))), z = Math.min(h / 7, w / weeks), today = (new Date().getDay() + 6) % 7, most = Math.max(1, ...f.days);
        let out = "";
        for (let ago = 0; ago < weeks * 7 - 6 + today; ago++) { const col = weeks - 1 - Math.floor((ago + 6 - today) / 7); if (col < 0) break; const n = f.days[ago] || 0; out += `<rect class="ins-day" data-level="${n ? Math.max(1, Math.ceil(Math.sqrt(n / most) * 4)) : 0}" x="${(w - weeks * z + col * z).toFixed(1)}" y="${(((today - ago) % 7 + 7) % 7 * z).toFixed(1)}" width="${(z - 2.5).toFixed(1)}" height="${(z - 2.5).toFixed(1)}" rx="${(z * .2).toFixed(1)}"/>`; }
        return out;
      } }),
      view({ f, ctx, fmt, months }) {
        const four = f.days.slice(0, 28), m = f.weekdays, known = m.filter((v) => v != null), lo = Math.min(...known), hi = Math.max(...known), today = (new Date().getDay() + 6) % 7;
        const weeks = [0, 1, 2, 3].map((k) => f.days.slice(k ? today + 1 + (k - 1) * 7 : 0, today + 1 + k * 7).reduce((a, b) => a + b, 0)), most = Math.max(1, ...weeks);
        return `<div class="ins-top"><b class="ins-figure" data-ref="four"></b><p class="ins-say">solves in 4 weeks, ${plural(four.filter(Boolean).length, "day")}</p></div>
          <div class="ins-months activity-panel">${ctx.months(f.all, months())}</div>
          ${known.length > 1 ? `<div class="ins-weekdays" role="img" aria-label="Mean time by weekday">${m.map((v, i) => `<div class="${v != null && v === lo ? "best" : ""}" style="--i:${i};--h:${v == null ? 0 : .25 + .75 * (hi - v) / (hi - lo || 1)}"><b>${v == null ? "" : fmt(v, 1)}</b><i></i><span>${"MTWTFSS"[i]}</span></div>`).join("")}</div>` : ""}
          <div class="ins-weeks">${weeks.map((n, i) => `<div style="--i:${i};--w:${n / most}"><span>${["this week", "last week", "2 weeks ago", "3 weeks ago"][i]}</span><i><i></i></i><b>${count(n)}</b></div>`).join("")}</div>`;
      },
      bind(k) { k.number("four", k.f.days.slice(0, 28).reduce((a, b) => a + b, 0), count); } },

    { id: "turning", name: "Turning", when: ({ ctx }) => ctx.virtual(),
      tile: ({ f }) => ({ value: f.turning ? `${f.turning.speed.toFixed(1)} turns a second` : "no solves yet", draw(w, h) {
        const s = f.data.findLast((s) => f.replay(s)), r = s && f.replay(s); if (!r) return "";
        let out = "", from = r.at[0]; const x = (t) => t / r.ms * w, close = (to) => { out += rect(x(from), h / 2 - 9, Math.max(3, x(to - from)), 18, "ins-bar best"); };
        for (let i = 1; i < r.at.length; i++) if (r.at[i] - r.at[i - 1] >= M.PAUSE) { close(r.at[i - 1]); from = r.at[i]; }
        close(r.at.at(-1)); return out;
      } }),
      view({ f }) {
        const t = f.turning; if (!t) return '<div class="ins-top"><b class="ins-figure long">No solves yet</b><p class="ins-say">Solve the virtual cube and its turns are counted here</p></div>';
        return `<div class="ins-top"><b class="ins-figure" data-ref="speed"></b><p class="ins-say">turns a second</p></div>
          <div class="ins-ring" style="--p:${t.paused}"><svg viewBox="0 0 200 200" aria-hidden="true"><circle cx="100" cy="100" r="86"/><circle class="on" cx="100" cy="100" r="86" pathLength="1"/></svg><span><b data-ref="paused"></b><small>paused</small></span></div>
          <div class="ins-pair"><p><b data-ref="turns"></b><span>turns a solve</span></p><p><b data-ref="pauses"></b><span>pauses a solve</span></p></div>`;
      },
      bind(k) { const t = k.f.turning; if (!t) return; k.number("speed", t.speed, (v) => v.toFixed(1)); k.number("paused", t.paused * 100, (v) => `${Math.round(v)}%`); k.number("turns", t.turns, count); k.number("pauses", t.pauses, (v) => v.toFixed(1)); } },
  ];
  const span = (g) => `${g.best * g.size + 1}\u200a–\u200a${(g.best + 1) * g.size}`;

  /* ------------------------------------------------------------ the shell */
  function create(host, ctx) {
    const fmt = (v, digits = 2) => ctx.format(v, digits), shown = new Map();
    let cleanups = [], morphing = false, f, page = SCREENS.some((s) => s.id === ctx.page()) ? ctx.page() : "";
    const ref = (name) => host.querySelector(`[data-ref="${name}"]`), phone = () => matchMedia("(max-width: 640px)").matches;
    const later = (undo) => cleanups.push(undo);
    const fresh = () => { f = figures(ctx); f.replay = ctx.replay; };
    const kit = {
      host, ctx, fmt, ref, phone, get f() { return f; },
      months: () => { const w = host.clientWidth; return w < 640 ? 4 : clamp(Math.floor(w / (Math.min(215, innerHeight * .2 + 34))), 3, 12); },
      act(name, run) { host.querySelector(`[data-act="${name}"]`)?.addEventListener("click", run); },
      /* A figure that runs to its value, from where it was. */
      number(name, to, write) {
        const el = ref(name); if (!el) return;
        const from = shown.get(name) ?? (Number.isFinite(to) ? to * .82 : to), t0 = performance.now(); cancelAnimationFrame(el.running); shown.set(name, to);
        if (ctx.reduced() || !Number.isFinite(to) || !Number.isFinite(from) || Math.abs(to - from) < 1e-9 || kit.host.querySelector(".cap.held")) { el.textContent = write(to); return; }
        const tick = (t) => { const p = clamp((t - t0) / 520, 0, 1); el.textContent = write(from + (to - from) * (1 - (1 - p) ** 4)); if (p < 1 && el.isConnected) el.running = requestAnimationFrame(tick); };
        tick(t0);
      },
      svg(w, h, inner, label) { const el = document.createElement("div"); el.innerHTML = `<svg viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" role="img" aria-label="${ctx.esc(label)}">${inner}</svg>`; return el.firstElementChild; },
      box,
    };

    /* A chart drawn at its box's own size, and again when that changes. draw(w, h, animate) returns { svg } and, for a
       chart that can be read point by point, { count, nearest(0..1), at(i) → { x, y, html, open } }. */
    function box(el, height, draw) {
      let width = 0, spec = null, current = -1, pinned = false;
      const tip = document.createElement("div"), line = document.createElement("i");
      tip.className = "ins-tip"; line.className = "ins-guide"; el.append(line, tip); el.classList.add("ins-readable");
      const paint = (animate) => {
        width = Math.floor(el.clientWidth); if (width < 60) return;
        const h = Math.round(height()); spec = draw(width, h, animate && !morphing && !ctx.reduced());
        el.querySelector("svg")?.remove(); el.prepend(spec.svg); el.style.height = `${h}px`; el.classList.toggle("ins-readable", Boolean(spec.at)); hide(); spec.after?.();
      };
      const hide = () => { current = -1; tip.classList.remove("on"); line.classList.remove("on"); };
      const show = (i) => {
        const p = spec?.at?.(i); if (!p) return hide();
        const first = current < 0; current = i; tip.innerHTML = p.html; tip.dataset.open = p.open || "";
        /* it appears where it belongs, and glides from there on */
        if (first) { tip.style.transition = line.style.transition = "none"; }
        tip.style.setProperty("--x", `${clamp(p.x, tip.offsetWidth / 2, Math.max(tip.offsetWidth / 2, width - tip.offsetWidth / 2))}px`); tip.style.setProperty("--y", `${Math.max(tip.offsetHeight + 4, p.y - 14)}px`); line.style.setProperty("--x", `${p.x}px`); line.style.setProperty("--y", `${p.y}px`);
        if (first) { void tip.offsetWidth; tip.style.transition = line.style.transition = ""; }
        tip.classList.add("on"); line.classList.add("on");
      };
      const at = (e) => { const r = el.getBoundingClientRect(); return spec.nearest(clamp((e.clientX - r.left) / r.width, 0, 1)); };
      el.addEventListener("pointermove", (e) => { if (spec?.at && (e.pointerType === "mouse" || pinned)) show(at(e)); });
      el.addEventListener("pointerdown", (e) => { if (spec?.at && e.pointerType !== "mouse") { const i = at(e); if (pinned && i === current) { pinned = false; hide(); } else { pinned = true; show(i); } } });
      el.addEventListener("pointerleave", (e) => { if (e.pointerType === "mouse") hide(); });
      el.addEventListener("click", (e) => { if (spec?.at && e.pointerType === "mouse") { const p = spec.at(at(e)); if (p?.open) ctx.open(p.open); } });
      el.addEventListener("keydown", (e) => {
        if (!spec?.at) return;
        const step = { ArrowLeft: -1, ArrowRight: 1 }[e.key];
        if (step) { e.preventDefault(); show(clamp((current < 0 ? spec.count - 1 : current) + step * (e.shiftKey ? 10 : 1), 0, spec.count - 1)); }
        else if (e.key === "Enter" && tip.dataset.open) ctx.open(tip.dataset.open);
      });
      el.addEventListener("blur", hide);
      paint(true); if (spec?.at) el.tabIndex = 0;
      let raf = 0; const watch = new ResizeObserver(() => { if (Math.floor(el.clientWidth) === width && Math.round(height()) === parseInt(el.style.height)) return; cancelAnimationFrame(raf); raf = requestAnimationFrame(() => paint(false)); });
      watch.observe(el); const screen = el.closest(".ins-screen"); if (screen) watch.observe(screen); later(() => { watch.disconnect(); cancelAnimationFrame(raf); });
    }

    const clear = () => { ctx.unmountRank(host); cleanups.forEach((undo) => undo()); cleanups = []; };
    const visible = () => SCREENS.filter((s) => s.tile && (!s.when || s.when(kit)));

    function front(animate) {
      const s = ctx.status(), g = f.goal, building = !s.ready, spoilt = f.latest.filter((v) => !Number.isFinite(v)).length;
      const value = Number.isFinite(s.current) ? s.current : M.mean(f.latest);   // a DNF leaves the 500 without a mean: the rank waits until it is out
      const foot = building ? `${count(500 - s.count)} solves to your first rank` : spoilt ? `${plural(spoilt, "DNF")} in your last 500` : g ? `${fmt(Math.max(.01, s.current - g.at))} ${g.words}` : "The last rank there is";
      host.innerHTML = `<div class="ins-front${animate ? " enter" : ""}"><button class="ins-banner rank-card${s.rusty ? " is-rusty" : ""}" data-go="rank" data-tier="${s.tier}" style="--p:${building ? Math.min(s.count, 500) / 500 : 1}" aria-label="Rank">${ctx.rankLayers()}<span class="rank-title">${s.threshold ? `Sub ${fmt(s.threshold, decimals(s.threshold))}` : "Your first rank"}</span><b class="metric-value">${building ? `${count(s.count)}<small>/ 500</small>` : fmt(value)}</b><span class="metric-foot">${foot}</span></button>
        <div class="ins-doors">${visible().map((d, i) => `<button data-go="${d.id}" style="--i:${i}"><span><b>${d.name}</b><small>${ctx.esc(d.tile(kit).value)}</small></span><i class="ins-mini" data-mini="${d.id}"></i></button>`).join("")}</div></div>`;
      ctx.mountRank(host);
      const mini = () => host.querySelectorAll("[data-mini]").forEach((el) => { const w = el.clientWidth, h = el.clientHeight; if (w > 20 && h > 10) el.innerHTML = `<svg viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" aria-hidden="true">${SCREENS.find((d) => d.id === el.dataset.mini).tile(kit).draw(w, h)}</svg>`; });
      mini(); let raf = 0; const watch = new ResizeObserver(() => { cancelAnimationFrame(raf); raf = requestAnimationFrame(mini); }); watch.observe(host); later(() => { watch.disconnect(); cancelAnimationFrame(raf); });
      host.querySelectorAll("[data-go]").forEach((el) => el.addEventListener("click", () => go(el.dataset.go)));
    }
    function paint(animate) {
      clear(); const s = SCREENS.find((d) => d.id === page && (!d.when || d.when(kit)));
      if (!s) page = "";
      ctx.title(s ? s.name : "Insights", s ? () => go("") : null); document.body.dataset.insights = s ? s.id : "front"; document.body.classList.toggle("ins-unranged", s?.ranged === false);
      if (!s) return front(animate);
      const none = !f.data.length;
      host.innerHTML = `<div class="ins-screen ins-${s.id}${animate ? " enter" : ""}">${none ? '<div class="ins-top"><b class="ins-figure long">No solves yet</b><p class="ins-say">This screen fills in as you solve</p></div>' : s.view(kit)}</div>`;
      if (none) return;
      s.bind?.(kit); kit.act("ranks", ctx.ranks);
    }
    /* Into a screen and out of it: the small drawing grows into the big one, and shrinks back. */
    function go(next) {
      if (next === page) return;
      const was = page, act = () => { page = next; ctx.setPage(page); shown.clear(); paint(true); scrollTo({ top: 0, behavior: "instant" }); };
      if (ctx.reduced() || !document.startViewTransition) return act();
      const hero = (id) => (page ? host.querySelector(".ins-plot, .ins-months, .ins-ring") : id === "rank" ? host.querySelector(".ins-banner") : host.querySelector(`[data-mini="${id}"]`));
      const name = (id) => { const el = hero(id); if (el) el.style.viewTransitionName = "ins-hero"; return el; };
      const gone = name(next || was); let came = null;
      document.documentElement.classList.toggle("ins-back", !next);
      const move = document.startViewTransition(() => { if (gone) gone.style.viewTransitionName = ""; morphing = true; act(); morphing = false; came = name(next || was); });
      move.ready.catch(() => {});
      move.finished.finally(() => { if (came) came.style.viewTransitionName = ""; });
    }
    const key = (e) => { if (e.key === "Escape" && page && !document.querySelector("dialog[open], .activity-popover:not([hidden])")) go(""); };
    document.addEventListener("keydown", key, true);   // before the app closes what is open, to know that something was
    fresh(); paint(true);
    return {
      /* The range or the goal changed: the same screen with its new figures, which run from the old ones. */
      update() { fresh(); paint(true); },
      destroy() { clear(); document.removeEventListener("keydown", key, true); delete document.body.dataset.insights; document.body.classList.remove("ins-unranged"); host.innerHTML = ""; },
    };
  }

  root.CTInsights = { create, SCREENS };
  if (typeof module !== "undefined" && module.exports) module.exports = root.CTInsights;
})(typeof window !== "undefined" ? window : globalThis);

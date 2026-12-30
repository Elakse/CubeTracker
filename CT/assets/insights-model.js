/* The maths behind Insights (window.CTInsightsModel). Pure functions: no DOM, no app. Tested in tests/insights.test.cjs.
   The phone's twin is android/core/src/main/kotlin/com/elakse/cube/core/Insight.kt; both must give the same answers. */
(function (root) {
  "use strict";
  const round = (v, d = 10) => Math.round(v * 10 ** d) / 10 ** d;

  /* Axis values on round numbers that cover [min, max]. */
  function niceTicks(min, max, count = 4) {
    if (!Number.isFinite(min) || !Number.isFinite(max)) return { min: 0, max: 1, step: 1, ticks: [0, 1] };
    if (max <= min) { const pad = Math.abs(min) * 0.05 || 1; min -= pad; max += pad; }
    const rough = (max - min) / count, mag = 10 ** Math.floor(Math.log10(rough)), norm = rough / mag;
    const step = (norm <= 1 ? 1 : norm <= 2 ? 2 : norm <= 2.5 ? 2.5 : norm <= 5 ? 5 : 10) * mag;
    const lo = round(Math.floor(min / step + 1e-9) * step), hi = round(Math.ceil(max / step - 1e-9) * step);
    const ticks = [];
    for (let v = lo; v <= hi + step / 2; v += step) ticks.push(round(v));
    return { min: lo, max: hi, step, ticks };
  }

  /* Least-squares line through the defined points of ys: { i0, v0, i1, v1 }. */
  function regression(ys) {
    let n = 0, sx = 0, sy = 0, sxx = 0, sxy = 0, first = -1, last = -1;
    ys.forEach((v, i) => {
      if (v == null || !Number.isFinite(v)) return;
      if (first < 0) first = i;
      last = i; n++; sx += i; sy += v; sxx += i * i; sxy += i * v;
    });
    const den = n * sxx - sx * sx;
    if (n < 3 || !den) return null;
    const slope = (n * sxy - sx * sy) / den, icpt = (sy - slope * sx) / n;
    return { i0: first, v0: icpt + slope * first, i1: last, v1: icpt + slope * last };
  }

  /* Indices worth drawing for a long series: a stride, always including the first and last defined point. */
  function sample(ys, max = 600) {
    const idx = [], stride = Math.max(1, Math.ceil(ys.length / max));
    let last = -1;
    ys.forEach((v, i) => {
      if (v == null || !Number.isFinite(v)) return;
      last = i;
      if (idx.length === 0 || i % stride === 0) idx.push(i);
    });
    if (last >= 0 && idx[idx.length - 1] !== last) idx.push(last);
    return idx;
  }

  const EDGES = [.1, .25, .5, 1, 2, 2.5, 5, 10, 15, 30, 60, 120, 300];
  /* At most `most` bins on round edges. The slowest few, which would stretch the picture for nothing, fall in the last one. */
  function bins(values, most = 24) {
    const v = finite(values).sort((a, b) => a - b);
    if (!v.length) return { from: 0, step: 1, counts: [] };
    const low = v[0], high = v[Math.floor((v.length - 1) * .985)];
    const step = EDGES.find((e) => Math.floor(high / e) - Math.floor(low / e) + 1 <= most) || EDGES.at(-1), first = Math.floor(low / step + 1e-9);
    const out = { from: round(first * step), step, counts: Array(Math.min(most, Math.max(1, Math.floor(high / step + 1e-9) - first + 1))).fill(0) };
    return over(out, v);
  }
  /* Other times over the same edges, to lay one spread over another. */
  function over(like, values) {
    const counts = like.counts.map(() => 0);
    for (const v of values) if (Number.isFinite(v) && counts.length) counts[Math.min(counts.length - 1, Math.max(0, Math.floor((v - like.from) / like.step + 1e-9)))]++;
    return { ...like, counts };
  }

  const finite = (values) => values.filter(Number.isFinite);
  const mean = (values) => { let sum = 0, n = 0; for (const v of values) if (Number.isFinite(v)) { sum += v; n++; } return n ? sum / n : null; };

  /* The value a share p of the solves is under. */
  function quantile(values, p) {
    const v = finite(values).sort((a, b) => a - b);
    return v.length ? v[Math.round(p * (v.length - 1))] : null;
  }

  /* The mean if no solve had gone over `cap`. A DNF counts as the cap: it is the worst thing the cap forbids. */
  const capped = (values, cap) => (values.length ? values.reduce((sum, v) => sum + Math.min(v, cap), 0) / values.length : null);
  /* The rolling average of n at its lowest: { v, i }, i being the solve that completed it. */
  function lowest(series) {
    let at = -1;
    series.forEach((v, i) => { if (v != null && Number.isFinite(v) && (at < 0 || v < series[at])) at = i; });
    return at < 0 ? null : { v: series[at], i: at };
  }

  /* Solves with less than `gap` between them, as [{ from, to }), oldest first. A solve without a date stays with the one before. */
  const GAP = 60 * 60000;
  function sessions(times, gap = GAP) {
    const out = []; let last = null;
    times.forEach((t, i) => {
      if (!out.length || (t != null && last != null && t - last > gap)) out.push({ from: i, to: i });
      out.at(-1).to = i + 1;
      if (t != null) last = t;
    });
    return out;
  }

  /* How far from the session's own mean each stretch of `size` solves is, in percent: under 0 is faster. Only sessions of at
     least `least` solves say anything, and each stretch leans on its neighbours so one bad solve does not draw a mountain. */
  function form(values, list, { size = 10, count = 10, least = 30 } = {}) {
    const raw = Array.from({ length: count }, () => []); let used = 0;
    for (const s of list) {
      if (s.to - s.from < least) continue;
      const part = values.slice(s.from, Math.min(s.to, s.from + size * count)), m = mean(values.slice(s.from, s.to));
      if (!m) continue;
      used++;
      part.forEach((v, i) => { if (Number.isFinite(v)) raw[Math.floor(i / size)].push(v / m - 1); });
    }
    const stretches = raw.map((own, i) => (own.length < size ? null : 100 * mean([...(raw[i - 1] || []), ...own, ...(raw[i + 1] || [])])));
    while (stretches.length && stretches.at(-1) == null) stretches.pop();
    let best = -1;
    stretches.forEach((v, i) => { if (v != null && (best < 0 || v < stretches[best])) best = i; });
    return { stretches, best, sessions: used, size };
  }

  /* Mean time of each weekday, Monday first; null for a day with too few solves to mean anything. */
  function weekdayMeans(values, days, least = 20) {
    const all = Array.from({ length: 7 }, () => []);
    values.forEach((v, i) => { if (days[i] != null && Number.isFinite(v)) all[days[i]].push(v); });
    return all.map((v) => (v.length < least ? null : mean(v)));
  }

  /* How a virtual cube was turned. A pause is PAUSE ms or more between two turns: long enough to have had to think. */
  const PAUSE = 600;
  function turning(replays) {
    let time = 0, turns = 0, paused = 0, pauses = 0, n = 0;
    for (const { ms, at } of replays) {
      if (!(ms > 0) || at.length < 2) continue;
      n++; time += ms; turns += at.length;
      for (let i = 1; i < at.length; i++) if (at[i] - at[i - 1] >= PAUSE) { paused += at[i] - at[i - 1]; pauses++; }
    }
    return n ? { solves: n, speed: turns / time * 1000, turns: turns / n, paused: paused / time, pauses: pauses / n } : null;
  }

  const api = { niceTicks, bins, over, regression, sample, mean, quantile, capped, lowest, sessions, form, weekdayMeans, turning, GAP, PAUSE };
  if (typeof module !== "undefined" && module.exports) module.exports = api;
  else root.CTInsightsModel = api;
})(typeof window !== "undefined" ? window : globalThis);

/* The maths of Insights. Run: node --test tests/insights.test.cjs */
const test = require('node:test');
const assert = require('node:assert/strict');
const I = require('../assets/insights-model.js');
const C = require('../assets/core.js');

test('niceTicks covers the range on round steps', () => {
  const t = I.niceTicks(7.14, 12.6, 4);
  assert.ok(t.min <= 7.14 && t.max >= 12.6);
  assert.ok(t.ticks.every((v) => Math.abs(v / t.step - Math.round(v / t.step)) < 1e-9));
  assert.deepEqual(I.niceTicks(0, 100, 4).ticks, [0, 25, 50, 75, 100]);
  const flat = I.niceTicks(5, 5);
  assert.ok(flat.max > flat.min);
});

test('regression finds the line through defined points only', () => {
  const r = I.regression([null, null, 1, 2, 3, 4]);
  assert.equal(r.i0, 2); assert.equal(r.i1, 5);
  assert.ok(Math.abs(r.v0 - 1) < 1e-9 && Math.abs(r.v1 - 4) < 1e-9);
  assert.equal(I.regression([1, 2]), null);
});

test('bestAverage is the lowest rolling window and null when there are too few solves', () => {
  const list = Array.from({ length: 20 }, (_, i) => ({ id: 'a' + i, rawMs: i === 10 ? 5000 : 10000 + i * 10, penalty: '' }));
  const best5 = C.bestAverage(list, 5), cur5 = C.average(list.slice(-5), 5);
  assert.ok(best5 <= cur5);
  assert.equal(C.bestAverage(list.slice(0, 3), 5), null);
});

test('sample keeps the first and last defined index and caps the length', () => {
  const ys = Array.from({ length: 5000 }, (_, i) => (i < 100 ? null : i));
  const idx = I.sample(ys, 600);
  assert.equal(idx[0], 100); assert.equal(idx.at(-1), 4999);
  assert.ok(idx.length <= 700);
});

test('bins stand on round edges, count every value once and gather the slowest in the last', () => {
  const vals = [...Array.from({ length: 300 }, (_, i) => 9 + (i % 60) / 10), 95, 120, Infinity];
  const b = I.bins(vals);
  assert.equal(b.counts.reduce((x, y) => x + y, 0), 302);
  assert.ok(b.counts.length <= 24 && Math.abs(b.from / b.step - Math.round(b.from / b.step)) < 1e-9);
  assert.ok(b.counts.at(-1) >= 2);
  assert.equal(I.over(b, [1, 9.05, 500]).counts.reduce((x, y) => x + y, 0), 3);
  assert.deepEqual(I.bins([]).counts, []);
});

test('a cap brings the slow ones down to it, DNF included', () => {
  assert.equal(I.capped([10, 12, Infinity], 14), 12);
});

test('sessions are cut by an hour without solving; a solve without a date stays with the one before', () => {
  const m = 60000;
  assert.deepEqual(I.sessions([0, m, null, 30 * m, 95 * m, 96 * m]), [{ from: 0, to: 4 }, { from: 4, to: 6 }]);
  assert.deepEqual(I.sessions([]), []);
});

test('form finds the stretch of a session where someone is faster than their own mean', () => {
  const one = Array.from({ length: 60 }, (_, i) => (i < 20 ? 13 : i < 40 ? 11 : 12)), vals = [...one, ...one, ...one];
  const f = I.form(vals, [{ from: 0, to: 60 }, { from: 60, to: 120 }, { from: 120, to: 180 }, { from: 0, to: 5 }]);
  assert.equal(f.sessions, 3); assert.equal(f.stretches.length, 6);
  assert.ok(f.best === 2 || f.best === 3); assert.ok(f.stretches[0] > 0 && f.stretches[f.best] < 0);
  assert.equal(I.form(vals, [{ from: 0, to: 10 }]).best, -1);
});

test('weekday means need enough solves', () => {
  const days = [...Array(25).fill(0), ...Array(5).fill(3)];
  const m = I.weekdayMeans(days.map(() => 10), days);
  assert.equal(m[0], 10); assert.equal(m[3], null);
});

test('turning counts speed, turns and the pauses in between', () => {
  const t = I.turning([{ ms: 2000, at: [0, 200, 1000, 2000] }, { ms: 0, at: [0, 1] }]);
  assert.equal(t.solves, 1); assert.equal(t.speed, 2); assert.equal(t.turns, 4); assert.equal(t.pauses, 2); assert.equal(t.paused, .9);
  assert.equal(I.turning([]), null);
});

test('lowest gives the value and the solve that completed it', () => assert.deepEqual(I.lowest([null, 3, 2, Infinity, 2]), { v: 2, i: 2 }));

const { test } = require('node:test'), assert = require('node:assert/strict'), fs = require('node:fs'), path = require('node:path');
const marks = require('../assets/marks.js'), C = require('../assets/core.js');

test('every emblem in the manifest exists, and the release switch leaves none behind', () => {
  for (const file of marks.files()) assert.ok(fs.existsSync(path.join(__dirname, '..', 'assets', file)), file);
  const shipped = marks.available;
  marks.available = false;
  assert.deepEqual(marks.files(), []);
  assert.equal(marks.forModel('uv'), null);
  marks.available = shipped;
});
test('whole seconds have no stray leading zero', () => {
  assert.equal(C.format(5, 0), '5');
  assert.equal(C.format(65, 0), '1:05');
  assert.equal(C.format(65.4, 1), '1:05.4');
  assert.equal(C.format(65.43), '1:05.43');
});
test('the sliding average matches the plain one, DNFs included', () => {
  let seed = 7;
  const rand = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  const solves = Array.from({ length: 400 }, (_, i) => ({ id: String(i), rawMs: Math.round(rand() * 9000 + 8000), penalty: rand() < .05 ? 'DNF' : rand() < .1 ? '+2' : '' }));
  for (const n of [5, 12, 50, 100]) C.rolling(solves, n).forEach((v, i) => {
    const plain = i + 1 < n ? null : C.average(solves.slice(i + 1 - n, i + 1), n);
    if (Number.isFinite(plain) && plain != null) assert.ok(Math.abs(v - plain) < 1e-9, `ao${n} at ${i}`);
    else assert.equal(v, plain);
  });
});

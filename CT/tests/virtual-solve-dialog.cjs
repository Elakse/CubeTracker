/* The dialog for a virtual solve: 3D replay on the left, fixed-height scrollbar-free reconstruction on the
   right, a Speed slider shared with the Trainer, and no horizontal overflow at phone width. */
const assert = require('node:assert/strict');
const { open } = require('./browser-helper.cjs');
const C = require('../assets/core.js'), V = require('../assets/virtual.js');
(async () => {
  // A long, valid solve: wander, undo the wander, undo the scramble.
  const scramble = "R U R' U' F2 D L2 B U2 R' F D2 L B' U F2", inv = m => m.endsWith('2') ? m : m.endsWith("'") ? m.slice(0, -1) : m + "'";
  const wander = Array.from({ length: 60 }, (_, i) => ['R', 'U', 'F', 'L', 'D', 'B'][i * 7 % 6] + ['', "'", '2'][i % 3]);
  const solution = [...wander, ...[...wander].reverse().map(inv), ...scramble.split(' ').reverse().map(inv)];
  const attempt = new V.Attempt(scramble); attempt.accept(solution[0], 0);
  let result; solution.slice(1).forEach((m, i) => { const r = attempt.accept(m, 1000 + i * 100); if (r.result) result = r.result; });
  assert.ok(result, 'the solution solves the scramble');
  const solve = { id: 'v1', date: new Date().toISOString(), note: '', ...result };
  V.validateReconstruction(solve);
  const category = { id: 'virtual', name: '3x3 Virtual', type: 'virtual', puzzle: '3x3', solves: [solve] };
  const app = await open({ hash: 'solves', categories: [category], prefs: { active: 'virtual' } }), { page } = app;
  try {
    await page.locator('.lib-row').first().click();
    await page.locator('dialog.virtual-solve #drawer-cube').waitFor();
    await page.waitForTimeout(1500);
    const box = await page.evaluate(() => {
      const el = document.querySelector('.replay-scroll'), cs = getComputedStyle(el), dialog = document.querySelector('dialog');
      return { client: el.clientHeight, scroll: el.scrollHeight, bar: el.offsetWidth - el.clientWidth, width: cs.scrollbarWidth, tokens: el.querySelectorAll('button').length, overflowX: document.documentElement.scrollWidth > innerWidth, dialogScrolls: dialog.scrollHeight > dialog.clientHeight + 1 };
    });
    assert.ok(box.scroll > box.client, 'a long reconstruction scrolls inside its box');
    assert.equal(box.bar, 0, 'no visible scrollbar'); assert.equal(box.width, 'none');
    assert.equal(box.tokens, solution.length);
    assert.equal(box.dialogScrolls, false, 'the dialog itself fits the window');
    assert.equal(box.overflowX, false);
    // Seeking by clicking a move shows it in the counter and scrolls it into view.
    await page.locator('#scramble-notation [data-move="130"]').click(); await page.waitForTimeout(1500);
    assert.equal(await page.locator('[data-replay-count]').textContent(), `130 / ${solution.length}`);
    assert.ok(await page.evaluate(() => document.querySelector('.replay-scroll').scrollTop) > 0, 'current move scrolled into view');
    // The speed slider is the Trainer's own preference.
    await page.locator('.virtual-solve [data-control="trainer-speed"]').evaluate(e => { e.value = 120; e.dispatchEvent(new Event('input', { bubbles: true })); });
    assert.equal(await page.evaluate(() => JSON.parse(localStorage.getItem('cubetracker.preferences.v2')).trainerSpeed), 180);
    // Phone width.
    await page.setViewportSize({ width: 390, height: 844 }); await page.waitForTimeout(500);
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    console.log('PASS: virtual solve dialog');
  } finally { await app.close(); }
})().catch(e => { console.error(e); process.exit(1); });

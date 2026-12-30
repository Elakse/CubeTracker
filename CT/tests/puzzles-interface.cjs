/* A 2x2 and a 4x4 from their creation to a saved solve, with the real server's files and the scramble worker. */
const assert = require('node:assert/strict'), path = require('node:path');
const { open, makeSolves } = require('./browser-helper.cjs');
const C = require('../assets/core.js');
(async () => {
  const app = await open({ worker: true, theme: process.env.CT_THEME || 'dark', width: +process.env.CT_W || 1440, height: +process.env.CT_H || 900, prefs: { cubeFinish: 'standard', scrambleAnimation: false }, categories: [{ id: 'test', name: '3x3', solves: makeSolves(40) }] }), { page } = app;
  const snap = (name) => process.env.CT_SHOTS && page.screenshot({ path: path.join(process.env.CT_SHOTS, `${name}.png`) });
  const stickers = () => page.locator('#cube-mount .sticker').count(), scramble = () => page.locator('.focus-scramble').innerText();
  const ready = () => page.waitForFunction(() => !/Preparing/.test(document.querySelector('.focus-scramble')?.textContent ?? 'Preparing') && document.querySelector('#cube-mount .sticker'), null, { timeout: 30000 });
  const choose = (name) => page.evaluate((n) => { const s = document.querySelector('.category-switch'); s.value = [...s.options].find((o) => o.text === n).value; s.dispatchEvent(new Event('change', { bubbles: true })); }, name);
  // The engine's own idea of the state, face by face, against what the flat net paints.
  const net = async () => { await page.locator('#cube-mount .cube-stage').press('Enter'); const out = await page.locator('#cube-mount .net-face span').evaluateAll((all) => all.map((e) => e.style.background)); await snap(`net-${out.length}`); await page.locator('#cube-mount .cube-stage').press('Enter'); return out; };
  try {
    await ready(); assert.equal(await stickers(), 54);
    const first = await scramble();
    for (const [size, name] of [[2, '2x2'], [4, '4x4']]) {
      await page.evaluate(() => { const s = document.querySelector('.category-switch'); s.value = '__new__'; s.dispatchEvent(new Event('change', { bubbles: true })); });
      await page.locator('.puzzle-picker').waitFor(); await page.waitForTimeout(400);
      await page.locator(`.puzzle-picker label:has([value="${name}"])`).click(); await page.waitForTimeout(250); await snap(`new-${name}`);
      await page.locator('#category-form button[type="submit"]').click();
      await page.waitForTimeout(700); await ready();
      assert.equal(await stickers(), 6 * size * size, `${name}: the timer's cube`);
      const moves = await scramble(); const count = moves.split(/\s+/).length; assert.ok(size === 2 ? count === 11 : count >= 38 && count <= 52, moves);
      assert.equal(await page.locator('.scramble-warning').count(), 0, 'its own scramble is not flagged');
      await page.waitForTimeout(700); await snap(`timer-${name}`);
      const painted = await net(), want = new C.Cube(size).apply(moves).facelets(), order = ['U', 'L', 'F', 'R', 'B', 'D'];
      const colour = new Map(); order.flatMap((f) => want[f]).forEach((face, i) => { colour.set(face, colour.get(face) ?? painted[i]); assert.equal(painted[i], colour.get(face), `${name}: net cell ${i}`); });
      assert.equal(new Set(colour.values()).size, 6);
      // A solve.
      await page.locator('#timer-surface').focus(); await page.keyboard.down('Space'); await page.waitForTimeout(600); await page.keyboard.up('Space'); await page.waitForTimeout(1600); await page.keyboard.press('Space'); await page.waitForTimeout(900);
      const saved = app.library().categories.find((c) => c.name === name);
      assert.equal(saved.puzzle, name); assert.equal(saved.solves.length, 1); assert.equal(saved.solves[0].scramble, moves); assert.equal(saved.solves[0].invalidScramble, false);
      await page.waitForTimeout(1500); await ready(); assert.notEqual(await scramble(), moves, 'a new scramble follows');
      await page.locator('[data-view="solves"]').click(); await page.waitForTimeout(500); await page.locator('.lib-row .time').first().click(); await page.waitForTimeout(1200);
      assert.equal(await page.locator('#drawer-cube .sticker').count(), 6 * size * size, `${name}: the solve's cube`);
      await page.locator('[data-cube="first"]').click(); await page.waitForTimeout(200); await page.locator('[data-cube="next"]').click(); await page.waitForTimeout(500);
      assert.equal(await page.locator('#scramble-notation .done').count(), 1);
      await snap(`solve-${name}`);
      await page.keyboard.press('Escape'); await page.waitForTimeout(400); await page.locator('[data-view="timer"]').click(); await page.waitForTimeout(600);
    }
    await choose('3x3'); await page.waitForTimeout(700); await ready();
    assert.equal(await stickers(), 54); assert.equal(await scramble(), first, 'the unused 3x3 scramble was kept');
    // The other renderer, from the Cube dialog, on the size being practised.
    await choose('4x4'); await page.waitForTimeout(600); await page.locator('#theme-btn').click(); await page.waitForTimeout(1200);
    assert.equal(await page.locator('[data-preview-size="4"]').getAttribute('aria-pressed'), 'true');
    await page.locator('.cube-nav-next').click(); await page.waitForTimeout(6000);
    const pref = () => page.evaluate(() => { const p = JSON.parse(localStorage.getItem('cubetracker.preferences.v2')); return [p.cubeFinish, p.evenFinish]; });
    assert.deepEqual(await pref(), ['standard', 'speedcube'], 'the even sizes keep their own model');
    await page.keyboard.press('Escape');
    for (const name of ['4x4', '2x2']) {
      await choose(name); await page.locator('#cube-mount canvas').waitFor({ timeout: 45000 }); await page.waitForFunction(() => !document.querySelector('#cube-mount').classList.contains('cube-loading'), null, { timeout: 45000 }); await page.waitForTimeout(1500); await snap(`speedcube-${name}`);
      await page.locator('[data-view="solves"]').click(); await page.waitForTimeout(500); await page.locator('.lib-row .time').first().click(); await page.locator('#drawer-cube canvas').waitFor({ timeout: 45000 }); await page.waitForTimeout(4000);
      await page.locator('[data-cube="first"]').click(); await page.waitForTimeout(300); await page.locator('[data-cube="next"]').click(); await page.waitForTimeout(1500); await snap(`speedcube-solve-${name}`);
      await page.keyboard.press('Escape'); await page.waitForTimeout(500); await page.locator('[data-view="timer"]').click(); await page.waitForTimeout(500);
    }
    assert.deepEqual(app.errors, []);
    console.log('PASS: 2x2 and 4x4, from the category to the solve');
  } catch (e) { console.error(app.errors); await snap('failed'); throw e; } finally { await app.close(); }
})().catch((e) => { console.error(e); process.exitCode = 1; });

/* Insights in a real browser: the front, every screen and the way back, what can be moved and read in each, range, phone. */
const assert = require('node:assert/strict');
const { open, makeSolves } = require('./browser-helper.cjs');

(async () => {
  const solves = makeSolves(1200, { everyHours: .02, time: (i) => 14000 - Math.round(1500 * (1 - Math.exp(-i / 300))) + ((i * 7919) % 5000) - 2500, penalty: (i) => (i < 600 && i % 61 === 0 ? 'DNF' : i % 43 === 0 ? '+2' : '') });
  const virtual = makeSolves(60, { time: () => 20000 }).map((s) => ({ ...s, id: `v${s.id}`, source: 'virtual', scramble: "R'", reconstruction: { version: 1, orientation: '', inspectionCount: 0, moves: Array.from({ length: 80 }, (_, k) => ({ move: 'R', atMs: k * 250 })) } }));
  const app = await open({ categories: [{ id: 'a', name: '3x3', solves }, { id: 'n', name: 'New', solves: [] }, { id: 'v', name: '3x3 Virtual', type: 'virtual', puzzle: '3x3', solves: virtual }], hash: 'insights' });
  const { page } = app, text = (sel) => page.locator(sel).first().innerText(), rest = (ms = 900) => page.waitForTimeout(ms);
  const into = async (id) => { await page.locator(`[data-go="${id}"]`).click(); await page.locator(`.ins-${id}`).waitFor(); await rest(1200); };
  const pick = async (control, value) => { await page.evaluate(([c, v]) => { const s = document.querySelector(`select[data-control="${c}"]`); s.value = v; s.dispatchEvent(new Event('change', { bubbles: true })); }, [control, value]); await rest(); };
  try {
    // 1. the front: the rank and four doors, each with its drawing
    assert.deepEqual(await page.locator('.ins-doors b').allInnerTexts(), ['Progress', 'Consistency', 'Session', 'Activity']);
    assert.equal(await page.locator('.ins-mini svg > *').count() > 20, true);
    assert.match(await text('.ins-banner'), /Sub 15[\s\S]*to sub 12/);

    // 2. rank: dragging the cap moves the mean
    await into('rank');
    assert.equal(await page.evaluate(() => location.hash), '#insights/rank');
    const before = parseFloat(await text('[data-ref="mean"]')), plot = await page.locator('.cap').boundingBox();
    await page.mouse.move(plot.x + plot.width * .8, plot.y + 100); await page.mouse.down(); await page.mouse.move(plot.x + plot.width * .35, plot.y + 100, { steps: 5 }); await page.mouse.up(); await rest(300);
    assert.ok(parseFloat(await text('[data-ref="mean"]')) < before);
    assert.match(await text('[data-ref="say"]'), /Sub 12|to sub/);
    const now = await page.locator('.ins-cap').getAttribute('aria-valuenow'); await page.locator('.ins-cap').press('ArrowLeft');
    assert.notEqual(await page.locator('.ins-cap').getAttribute('aria-valuenow'), now);
    await page.locator('.ins-ladder').click(); await page.locator('.ranks-dialog').waitFor(); await page.keyboard.press('Escape'); await rest(500);
    assert.ok(await page.locator('.ins-rank').count(), 'Escape closed the list of ranks, not the screen');

    // 3. Escape goes back; progress can be read and opens a solve
    await page.keyboard.press('Escape'); await page.locator('.ins-front').waitFor(); await rest();
    await into('progress');
    const trend = await page.locator('[data-ref="trend"]').boundingBox();
    await page.mouse.move(trend.x + trend.width * .5, trend.y + 90); await rest(300);
    assert.match(await text('.ins-tip.on'), /ao100/);
    assert.equal(await page.locator('.ins-row').count(), 6);
    await page.mouse.click(trend.x + trend.width * .5, trend.y + 90); await rest(500);
    assert.ok(await page.evaluate(() => document.querySelector('#dialog').open)); await page.keyboard.press('Escape'); await rest(400);

    // 4. another range keeps the screen
    const wide = await text('[data-ref="mean"]'); await pick('range', '50');
    assert.ok(await page.locator('.ins-progress').count()); assert.notEqual(await text('[data-ref="mean"]'), wide); await pick('range', '1000');

    // 5. consistency: the goal, and as many dots as the share says
    await page.locator('.title-back').click(); await page.locator('.ins-front').waitFor(); await rest();
    await into('consistency');
    const share = async () => parseInt(await text('[data-ref="share"]')); const s0 = await share();
    await page.locator('[data-act="more"]').click(); await page.locator('[data-act="more"]').click(); await rest();
    assert.ok(await share() > s0); assert.equal(await page.locator('.ins-dots .on').count(), await share());

    // 6. session and activity; a day opens its bubble, the next day moves it, and it leaves by fading
    await page.keyboard.press('Escape'); await page.locator('.ins-front').waitFor(); await rest();
    await into('session'); assert.ok(await page.locator('.ins-session').count());
    await page.keyboard.press('Escape'); await page.locator('.ins-front').waitFor(); await rest();
    await into('activity');
    const day = page.locator('.calendar-day.today'); await day.click(); await rest(350);
    assert.match(await text('.activity-popover'), /solves?/);
    await page.keyboard.press('Escape'); await page.waitForTimeout(40);
    assert.equal(await page.evaluate(() => getComputedStyle(document.querySelector('.activity-popover')).display), 'flex', 'still there while it fades');
    await rest(400); assert.equal(await page.locator('.activity-popover').isVisible(), false);
    assert.ok(await page.locator('.ins-activity').count(), 'Escape closed the bubble, not the screen');

    // 7. the virtual cube has one more door; an empty category says so
    await page.keyboard.press('Escape'); await page.locator('.ins-front').waitFor(); await rest();
    await page.evaluate(() => document.querySelector('[data-category="v"]').click()); await rest(1500);
    await into('turning'); assert.match(await text('.ins-turning'), /^4\.0/);
    await page.evaluate(() => document.querySelector('[data-category="n"]').click()); await rest(1200);
    assert.ok(await page.locator('.ins-front').count());

    // 8. a phone: nothing sideways
    await page.evaluate(() => document.querySelector('[data-category="a"]').click()); await page.setViewportSize({ width: 390, height: 844 }); await rest();
    for (const id of ['rank', 'progress', 'consistency', 'session', 'activity']) {
      await into(id); assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), `${id} fits a phone`);
      await page.keyboard.press('Escape'); await page.locator('.ins-front').waitFor(); await rest(600);
    }
    assert.deepEqual(app.errors, []);
    console.log('PASS: front, six screens, cap, readings, range, goal, day bubble, virtual cube, empty category, phone.');
  } finally { await app.close(); }
})().catch((e) => { console.error(e); process.exitCode = 1; });

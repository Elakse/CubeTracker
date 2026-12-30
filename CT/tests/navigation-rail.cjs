/* The icon rail: always there, names every section, changes the screen, and leaves only while a solve runs. */
const assert = require('node:assert/strict');
const { open } = require('./browser-helper.cjs');

(async () => {
  const app = await open({ hash: 'overview', theme: 'light', width: 1440, height: 900 });
  const { page } = app;
  const left = () => page.locator('.sidebar').evaluate((el) => el.getBoundingClientRect().left);
  try {
    for (const view of ['solves', 'insights', 'trainer', 'blind', 'overview', 'timer']) {
      const item = page.locator(`.sidebar [data-view="${view}"]`);
      assert.ok(await item.getAttribute('data-name'), `${view}: has a name to show`);
      await item.click(); await page.waitForTimeout(500);
      assert.equal(await page.evaluate(() => location.hash), `#${view}`, `${view}: the screen changed`);
      assert.equal(await left(), 0, `${view}: the rail stays`);
    }
    await page.evaluate(() => document.body.classList.add('solving')); await page.waitForTimeout(600);
    assert.ok(await left() < 0, 'the rail leaves during a solve');
    assert.deepEqual(app.errors, [], 'no page errors');
    console.log('PASS: navigation rail');
  } finally { await app.close(); }
})().catch((e) => { console.error(e); process.exit(1); });

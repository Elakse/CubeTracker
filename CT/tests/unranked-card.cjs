/* The card before the first title: one pellet of clay per solve, and the newest one drops in. Real browser, in-memory library. */
const fs = require('node:fs'), path = require('node:path'), http = require('node:http'), assert = require('node:assert/strict');
const { chromium } = require(process.env.CT_PLAYWRIGHT || 'C:/Users/alejo/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright');
const root = path.resolve(__dirname, '..'), output = path.join(__dirname, 'screenshots');
const TYPES = { '.html': 'text/html', '.js': 'application/javascript', '.css': 'text/css', '.woff2': 'font/woff2', '.webp': 'image/webp', '.svg': 'image/svg+xml' };
let count = 137;
const solves = () => Array.from({ length: count }, (_, i) => ({ id: `solve-${i}`, rawMs: 14000 + i % 700, penalty: '', scramble: "R U R' U'", date: new Date(Date.UTC(2026, 0, 1, 0, i)).toISOString() }));
const server = http.createServer((req, res) => {
  if (req.url === '/api/library') { res.setHeader('Content-Type', 'application/json'); res.end(JSON.stringify({ version: 1, revision: 0, categories: [{ id: 'unranked', name: 'Unranked', solves: solves() }], goals: [] })); return; }
  const name = req.url.split('?')[0], file = path.join(root, name === '/' ? 'CTU.html' : name);
  if (!file.startsWith(root + path.sep) || !fs.existsSync(file)) { res.writeHead(404); res.end(); return; }
  res.setHeader('Content-Type', TYPES[path.extname(file)] || 'text/plain'); res.end(fs.readFileSync(file));
});
/* which pellets can be seen on the card right now, and on how many layers */
const seen = page => page.evaluate(async () => {
  const img = new Image(); img.src = `${CTRank.base}mould-order.webp`; await img.decode();
  const c = document.createElement('canvas'); c.width = img.naturalWidth; c.height = img.naturalHeight;
  const ctx = c.getContext('2d'); ctx.drawImage(img, 0, 0); const order = ctx.getImageData(0, 0, c.width, c.height).data;
  const views = [...document.querySelectorAll('.rank-card .rk.piece canvas')], ids = new Set();
  for (const view of views) { const d = view.getContext('2d').getImageData(0, 0, c.width, c.height).data; for (let i = 3; i < d.length; i += 4) if (d[i]) ids.add(order[i - 3] + 256 * order[i - 2]); }
  return { layers: views.length, pellets: ids.size, highest: Math.max(0, ...ids) };
});
(async () => {
  await new Promise(r => server.listen(0, '127.0.0.1', r));
  const browser = await chromium.launch({ executablePath: process.env.CT_CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true });
  try {
    for (const n of [1, 137, 499]) {
      count = n;
      const page = await browser.newPage({ viewport: { width: 1440, height: 900 } }), errors = [];
      page.on('pageerror', e => errors.push(e.message));
      await page.addInitScript(() => { window.Worker = undefined; });
      await page.goto(`http://127.0.0.1:${server.address().port}/#overview`);
      await page.locator('.rank-card .rk.piece canvas').first().waitFor();
      assert.deepEqual(await seen(page), { layers: 1, pellets: n, highest: n });
      assert.match(await page.locator('.rank-card .metric-foot').innerText(), n === 499 ? /^1 solve to/ : /solves to/);
      if (n === 137) {
        await page.screenshot({ path: path.join(output, 'unranked-card.png') });
        await page.evaluate(() => { const card = document.querySelector('.rank-card'); card.style.setProperty('--p', 138 / 500); card.querySelector('.rk.piece').replaceWith(Object.assign(document.createElement('span'), { className: 'rk piece' })); CTRank.mount(card); });
        await page.waitForFunction(() => document.querySelectorAll('.rank-card .rk.piece canvas').length === 2);
        assert.deepEqual(await seen(page), { layers: 2, pellets: 138, highest: 138 });
      }
      assert.deepEqual(errors, []); await page.close();
    }
    console.log('PASS unranked card');
  } finally { await browser.close(); server.close(); }
})().catch(e => { console.error(e); server.close(); process.exitCode = 1; });

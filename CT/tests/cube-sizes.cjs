/* Every 3D cube box in the app, at four window sizes: dialog cubes use the standard dialog size,
   the flat-CSS cube is never clipped by its box, and dialogs and pages do not overflow. Standard
   finish only (the realistic renderer frames itself); set CT_REPORT=1 to print the sizes. */
const assert = require('node:assert/strict');
const { open, makeSolves } = require('./browser-helper.cjs');
const V = require('../assets/virtual.js');
const SIZES = [[1920, 1080], [1366, 768], [883, 671], [390, 844]];
(async () => {
  const scramble = "R U R' U' F2 D L2 B U2 R' F D2 L B' U F2", inv = m => m.endsWith('2') ? m : m.endsWith("'") ? m.slice(0, -1) : m + "'";
  const wander = Array.from({ length: 30 }, (_, i) => ['R', 'U', 'F', 'L', 'D', 'B'][i * 7 % 6] + ['', "'", '2'][i % 3]);
  const solution = [...wander, ...[...wander].reverse().map(inv), ...scramble.split(' ').reverse().map(inv)];
  const attempt = new V.Attempt(scramble); attempt.accept(solution[0], 0);
  let result; solution.slice(1).forEach((m, i) => { const r = attempt.accept(m, 1000 + i * 100); if (r.result) result = r.result; });
  const physical = { id: 'p', name: '3x3', solves: makeSolves(40) };
  const virtual = { id: 'v', name: '3x3 Virtual', type: 'virtual', puzzle: '3x3', solves: [{ id: 'v1', date: new Date().toISOString(), note: '', ...result }] };
  // What each screen is: how to open it, where its cube is, and which size class it must follow.
  const SCREENS = [
    { name: 'timer', cat: physical, hash: 'timer', mount: '#cube-mount', kind: 'page' },
    { name: 'overview', cat: physical, hash: 'overview', mount: '#cube-mount', kind: 'flex' },
    { name: 'solve dialog', cat: physical, hash: 'solves', mount: '#drawer-cube', kind: 'dialog', open: p => p.locator('.lib-row').first().click() },
    { name: 'virtual solve dialog', cat: virtual, hash: 'solves', mount: '#drawer-cube', kind: 'dialog', open: p => p.locator('.lib-row').first().click() },
    { name: 'trainer algorithm dialog', cat: physical, hash: 'trainer', mount: '#case-cube', kind: 'dialog', open: p => p.locator('.case-card').first().click() },
  ];
  const report = [], failures = [];
  const check = (ok, msg) => { if (!ok) failures.push(msg); };
  for (const [w, h] of SIZES) for (const screen of SCREENS) {
    const app = await open({ hash: screen.hash, categories: [screen.cat], prefs: { active: screen.cat.id, cubeFinish: 'standard' }, width: w, height: h }), { page } = app;
    try {
      await page.waitForTimeout(2500);
      if (screen.open) { await screen.open(page); await page.waitForTimeout(2500); }
      const m = await page.evaluate(sel => {
        const box = document.querySelector(sel), stage = box?.querySelector('.cube-stage') || box;
        if (!stage) return null;
        const s = stage.getBoundingClientRect(), stickers = [...stage.querySelectorAll('.sticker')].map(e => e.getBoundingClientRect());
        const u = stickers.length ? { l: Math.min(...stickers.map(r => r.left)), r: Math.max(...stickers.map(r => r.right)), t: Math.min(...stickers.map(r => r.top)), b: Math.max(...stickers.map(r => r.bottom)) } : null;
        const dialog = document.querySelector('dialog[open]');
        return { cw: u ? Math.round(u.r - u.l) : 0, ch: u ? Math.round(u.b - u.t) : 0, w: Math.round(s.width), h: Math.round(s.height), clip: u ? Math.max(0, s.left - u.l, u.r - s.right, s.top - u.t, u.b - s.bottom) : 0,
          dialogScroll: dialog ? dialog.scrollHeight - dialog.clientHeight : 0, pageOverflow: document.documentElement.scrollWidth - innerWidth };
      }, screen.mount);
      assert.ok(m, `${screen.name} at ${w}x${h}: cube found`);
      report.push(`${w}x${h} ${screen.name}: box ${m.w}x${m.h} cube ${m.cw}x${m.ch}${m.clip > 2 ? ` CLIPPED ${Math.round(m.clip)}px` : ''}${m.dialogScroll > 1 ? ` DIALOG SCROLLS ${m.dialogScroll}px` : ''}`);
      check(m.h === 0 || m.clip <= 4, `${screen.name} at ${w}x${h}: cube clipped by ${m.clip}px`);
      check(m.pageOverflow <= 0, `${screen.name} at ${w}x${h}: horizontal overflow`);
      if (screen.kind === 'dialog') {
        check(m.w <= 400 && m.h <= 330, `${screen.name} at ${w}x${h}: ${m.w}x${m.h} is over the dialog size`);
        check(w <= 760 || m.dialogScroll <= 1, `${screen.name} at ${w}x${h}: dialog scrolls`);
        if (w >= 1366 && h >= 768 && screen.name !== 'trainer algorithm dialog') check(m.w === 400 || m.h >= 300, `${screen.name} at ${w}x${h}: ${m.w}x${m.h} is not the dialog size`);
      }
    } finally { await app.close(); }
  }
  if (process.env.CT_REPORT) console.log(report.join('\n'));
  assert.deepEqual(failures, [], failures.join('\n'));
  console.log('PASS: cube sizes and fit on every screen');
})().catch(e => { console.error(e); process.exit(1); });

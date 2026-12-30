const {open} = require('./browser-helper.cjs');
const assert = require('node:assert/strict');
const path = require('node:path');
(async () => {
  const {page, errors, close} = await open({prefs:{cubeFinish:'standard',cubeQuality:'high',cubeWear:true,cubeEnvironment:'studio',cubePalette:'vivid'}});
  try {
    page.on('console', m => { if (m.type() === 'warning') console.log(m.text().slice(0,180)); });
    await page.locator('#theme-btn').evaluate(el => el.click());
    for (const [size, finish] of [[2,'Standard'],[2,'Speedcube'],[4,'Speedcube'],[4,'Standard'],[3,'Standard']]) {
      await page.click(`[data-preview-size="${size}"]`);
      if (await page.textContent('#cube-model-name') !== finish) await page.click('.cube-nav-next');
      await page.waitForFunction(([n,name]) => document.querySelectorAll('#appearance-cube .sticker').length === 6*n*n &&
        document.querySelector('#cube-model-name').textContent === name &&
        !document.querySelector('#appearance-cube').classList.contains('cube-loading') &&
        (name === 'Standard' || document.querySelector('#appearance-cube canvas[data-wear="loaded"][data-wear-roughness="loaded"]')), [size,finish],{timeout:60000});
      await page.waitForTimeout(1100);
      if (process.env.CT_SHOTS) await page.locator('.appearance-cube-pane').screenshot({path:path.join(process.env.CT_SHOTS,`web-${size}-${finish}-detail.png`)});
      console.log(size,finish,errors);
    }
    assert.deepEqual(errors,[]);
    assert.equal(await page.evaluate(()=>JSON.parse(localStorage.getItem('cubetracker.preferences.v2')).cubeFinish),'standard');
  } finally { await close(); }
})().catch(e=>{console.error(e);process.exitCode=1});

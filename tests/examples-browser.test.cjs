const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { chromium } = require('playwright');
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results'),
  url = 'file://' + path.resolve(__dirname, '../app/src/main/assets/index.html');
fs.mkdirSync(out, { recursive: true });
(async () => {
  const browser = await chromium.launch({
      executablePath: process.env.ORGANIK_BROWSER,
      headless: true,
      args: ['--no-sandbox', '--disable-gpu']
    }),
    errors = [],
    screens = [];
  let network = 0;
  for (const [width, height] of [
    [320, 740],
    [360, 800],
    [768, 1024],
    [1024, 768],
    [1536, 960]
  ]) {
    const ctx = await browser.newContext({
        viewport: { width, height },
        offline: true,
        hasTouch: true,
        isMobile: true
      }),
      page = await ctx.newPage();
    page.on('pageerror', (e) => errors.push(e.message));
    page.on('request', (r) => {
      if (/^https?:/.test(r.url())) network++;
    });
    await page.goto(url);
    await page.waitForFunction(() => window.MoleculeExamples && window.OrganikApp.getState().current);
    const before = await page.evaluate(() => JSON.stringify(OrganikApp.getState()));
    await page.locator('[data-tab="rules"]').click();
    await page.locator('#example-halo').check();
    await page.locator('#example-alkyne').check();
    await page.locator('#example-create').click();
    assert(
      await page.evaluate(() =>
        ExampleChem.matches(MoleculeExamples.getCurrent().molecule, { halo: true, alkyne: true })
      )
    );
    assert(await page.locator('#example-name').textContent());
    await page.locator('[data-example-group="acid"]').check();
    await page.locator('[data-example-group="ketone"]').check();
    assert(!(await page.locator('[data-example-group="acid"]').isChecked()));
    await page.locator('#example-alkene').check();
    await page.locator('#example-create').click();
    assert(
      await page.evaluate(() =>
        ExampleChem.matches(MoleculeExamples.getCurrent().molecule, {
          group: 'ketone',
          halo: true,
          alkene: true,
          alkyne: true
        })
      )
    );
    await page.locator('.example-lab').scrollIntoViewIfNeeded();
    await page.screenshot({ path: path.join(out, 'examples-' + width + '.png'), fullPage: true });
    assert(
      await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
      'Horizontal overflow ' + width
    );
    const lab = await page.locator('.example-lab').boundingBox(),
      create = await page.locator('#example-create').boundingBox();
    assert(create.x >= lab.x && create.x + create.width <= lab.x + lab.width);
    await page.locator('#example-zoom').click();
    assert(await page.evaluate(() => document.getElementById('example-zoom-dialog').open));
    assert(await page.evaluate(() => handleAndroidBack()));
    assert(!(await page.evaluate(() => document.getElementById('example-zoom-dialog').open)));
    await page.locator('#example-random').click();
    assert(await page.evaluate(() => MoleculeExamples.getCurrent().selection === null));
    assert(await page.locator('[data-example-group="ketone"]').isChecked());
    assert.equal(await page.evaluate(() => JSON.stringify(OrganikApp.getState())), before);
    assert.equal(await page.locator('#rules-list details').count(), 12);
    await page.locator('[data-tab="practice"]').click();
    assert.equal(await page.evaluate(() => JSON.stringify(OrganikApp.getState())), before);
    screens.push({
      width,
      height,
      exactSelectedFeatures: true,
      exclusiveGroup: true,
      randomIndependent: true,
      gameStateUnchanged: true,
      noHorizontalOverflow: true,
      zoomAndAndroidBack: true,
      offline: true
    });
    await ctx.close();
  }
  await browser.close();
  assert.equal(network, 0);
  assert.deepEqual(errors, []);
  const report = { screens, networkRequests: network, jsErrors: errors };
  fs.writeFileSync(path.join(out, 'examples-browser-result.json'), JSON.stringify(report, null, 2));
  console.log(report);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});

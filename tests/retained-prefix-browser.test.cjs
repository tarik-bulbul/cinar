const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { chromium } = require('playwright');
const C = require('../app/src/main/assets/chemistry.js'),
  reported = require('./retained-prefix-fixture.cjs')(C);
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
    await page.waitForFunction(() => OrganikApp.getState().current);
    await page.evaluate((molecule) => {
      const s = OrganikApp.getState();
      s.current = {
        question: { molecule, topic: 'cyclic', level: 3 },
        answered: false,
        hinted: false,
        input: '',
        points: 0,
        sequence: 55
      };
      window.confirm = () => true;
      window.importBackup(JSON.stringify(s));
    }, reported);
    await page.locator('#hint').click();
    await page.locator('#answer').fill('4 kloro 2 floro 5 izopropil 2 metil sikloheksanol');
    await page.locator('#submit').click();
    assert(await page.evaluate(() => OrganikApp.getState().current.correct));
    assert.equal(await page.evaluate(() => OrganikApp.getState().current.points), 5);
    assert.equal(await page.evaluate(() => Object.keys(OrganikApp.getState().mistakes).length), 0);
    await page.locator('#groups-hint').click();
    assert.equal(await page.locator('#group-help li').count(), 3);
    assert.equal(await page.evaluate(() => OrganikApp.getState().current.points), 5);
    await page.evaluate(() => (document.getElementById('toast').hidden = true));
    await page.screenshot({ path: path.join(out, 'reported-answer-correct-' + width + '.png'), fullPage: true });
    await page.reload();
    assert(await page.evaluate(() => OrganikApp.getState().current.correct));
    assert.equal(await page.evaluate(() => OrganikApp.getState().stats.points), 5);
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    await page.locator('[data-tab="functional"]').click();
    assert(await page.evaluate(() => OrganikApp.getState().functional.current));
    assert.equal(await page.evaluate(() => OrganikApp.getState().stats.points), 5);
    screens.push({
      width,
      height,
      offline: true,
      reportedAnswerCorrect: true,
      numberHintAward: 5,
      groupHelpFreeAfterAnswer: true,
      persistence: true,
      separateGamePreserved: true,
      noHorizontalOverflow: true
    });
    await ctx.close();
  }
  await browser.close();
  assert.equal(network, 0);
  assert.deepEqual(errors, []);
  const report = { screens, networkRequests: network, jsErrors: errors };
  fs.writeFileSync(path.join(out, 'retained-prefix-browser-result.json'), JSON.stringify(report, null, 2));
  console.log(report);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});

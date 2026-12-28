const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { chromium } = require('playwright'),
  C = require('../app/src/main/assets/chemistry.js');
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results'),
  url = 'file://' + path.resolve(__dirname, '../app/src/main/assets/index.html');
fs.mkdirSync(out, { recursive: true });
function make(n, aromatic = false, tail = 1) {
  const m = C.graph();
  m.topic = 'ether';
  const c = aromatic ? C.ring(m, n, true) : C.chain(m, n),
    o = C.attach(m, c[0], 'O'),
    r = C.chain(m, tail);
  C.bond(m, o, r[0]);
  return m;
}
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
    await page.waitForFunction(() => window.OrganikApp?.getState().current);
    await page.evaluate((molecule) => {
      const s = OrganikApp.getState();
      s.stats.points = 245;
      s.stats.total = 85;
      s.stats.correct = 29;
      s.current = {
        question: { molecule, topic: 'ether', level: 2 },
        answered: false,
        hinted: false,
        input: '',
        points: 0,
        sequence: 64
      };
      window.confirm = () => true;
      window.importBackup(JSON.stringify(s));
    }, make(7));
    const groupState = await page.evaluate(() => JSON.stringify(OrganikApp.getState().functional));
    await page.locator('#answer').fill('metoksi heptan');
    await page.locator('#submit').click();
    assert(!(await page.evaluate(() => OrganikApp.getState().current.correct)));
    assert((await page.locator('#feedback').textContent()).includes('Konum numarası eksik'));
    assert.equal(await page.evaluate(() => OrganikApp.getState().stats.points), 245);
    await page.evaluate(() => (document.getElementById('toast').hidden = true));
    await page.screenshot({ path: path.join(out, 'required-locant-' + width + '.png'), fullPage: true });
    await page.reload();
    assert((await page.locator('#feedback').textContent()).includes('Konum numarası eksik'));
    assert.equal(await page.evaluate(() => JSON.stringify(OrganikApp.getState().functional)), groupState);
    await page.evaluate(
      (molecule) => {
        const s = OrganikApp.getState();
        s.current = {
          question: { molecule, topic: 'ether', level: 2 },
          answered: false,
          hinted: false,
          input: '',
          points: 0,
          sequence: 65
        };
        window.confirm = () => true;
        window.importBackup(JSON.stringify(s));
      },
      make(6, true, 3)
    );
    await page.locator('#hint').click();
    await page.locator('#groups-hint').click();
    await page.locator('#answer').fill('1-propoksi benzen');
    await page.locator('#submit').click();
    assert(await page.evaluate(() => OrganikApp.getState().current.correct));
    assert.equal(await page.evaluate(() => OrganikApp.getState().current.points), 2);
    assert.equal(await page.evaluate(() => OrganikApp.getState().stats.points), 247);
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    assert.equal(await page.evaluate(() => JSON.stringify(OrganikApp.getState().functional)), groupState);
    await page.evaluate(() => (document.getElementById('toast').hidden = true));
    await page.screenshot({ path: path.join(out, 'optional-locant-' + width + '.png'), fullPage: true });
    screens.push({
      width,
      height,
      requiredLocantExplained: true,
      optionalLocantAccepted: true,
      pointsAndBothHintsPreserved: true,
      otherGameUnchanged: true,
      persistence: true,
      noHorizontalOverflow: true
    });
    await ctx.close();
  }
  await browser.close();
  assert.equal(network, 0);
  assert.deepEqual(errors, []);
  const report = { screens, networkRequests: network, jsErrors: errors };
  fs.writeFileSync(path.join(out, 'locants-browser-result.json'), JSON.stringify(report, null, 2));
  console.log(report);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});

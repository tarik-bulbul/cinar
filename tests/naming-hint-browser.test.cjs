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
    [360, 800],
    [390, 844],
    [768, 1024],
    [1024, 768]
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
    await page.evaluate(() => {
      const m = Chem.graph(),
        c = Chem.chain(m, 4);
      m.topic = 'acid';
      Chem.acidAt(m, c[0]);
      Chem.addOH(m, c[1]);
      Chem.attach(m, c[2], 'N');
      Chem.attach(m, c[3], 'Cl');
      const s = OrganikApp.getState();
      s.current = {
        question: { molecule: m, topic: 'acid', level: 2 },
        answered: false,
        hinted: false,
        input: '',
        points: 0,
        sequence: 1
      };
      window.confirm = () => true;
      window.importBackup(JSON.stringify(s));
    });
    assert(await page.locator('#group-help').isHidden());
    assert.equal(await page.locator('#group-help').innerHTML(), '');
    await page.locator('#answer').fill('cevap taslağı');
    await page.locator('#groups-hint').click();
    assert.equal(await page.locator('#group-help li').count(), 4);
    assert(!(await page.evaluate(() => OrganikApp.getState().current.hinted)));
    assert.equal(await page.locator('#answer').inputValue(), 'cevap taslağı');
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    assert((await page.locator('#group-help').textContent()).includes('7 puan'));
    await page.screenshot({ path: path.join(out, 'naming-group-help-' + width + '.png'), fullPage: true });
    await page.locator('#hint').click();
    assert(await page.evaluate(() => OrganikApp.getState().current.hinted));
    assert((await page.locator('#group-help').textContent()).includes('2 puan'));
    await page.reload();
    assert(await page.evaluate(() => OrganikApp.getState().current.groupsHinted));
    assert(!(await page.locator('#group-help').isHidden()));
    assert((await page.locator('#hint').textContent()).includes('numaralandı'));
    const q = await page.evaluate(() => OrganikApp.getState().current.question);
    await page.locator('#answer').fill(q.name);
    await page.locator('#submit').click();
    assert.equal(await page.evaluate(() => OrganikApp.getState().current.points), 2);
    for (const tab of ['rules', 'settings', 'functional', 'mistakes']) {
      await page.locator('[data-tab="' + tab + '"]').click();
      assert(!/palme|kitap|kaynak|yayın/i.test(await page.locator('body').textContent()));
      assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    }
    await page.locator('[data-tab="practice"]').click();
    assert.equal(await page.evaluate(() => OrganikApp.getState().current.points), 2);
    screens.push({
      width,
      height,
      offline: true,
      groupAndNumberHintBothWork: true,
      independentHintFlags: true,
      points: 2,
      persistence: true,
      typedAnswerPreserved: true,
      noHorizontalOverflow: true,
      attributionsRemoved: true
    });
    await ctx.close();
  }
  await browser.close();
  assert.equal(network, 0);
  assert.deepEqual(errors, []);
  const report = { screens, networkRequests: network, jsErrors: errors };
  fs.writeFileSync(path.join(out, 'naming-hint-browser-result.json'), JSON.stringify(report, null, 2));
  console.log(report);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});

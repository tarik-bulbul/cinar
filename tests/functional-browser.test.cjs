const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { chromium } = require('playwright');
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results'),
  url = 'file://' + path.resolve(__dirname, '../app/src/main/assets/index.html');
(async () => {
  const browser = await chromium.launch({
      executablePath: process.env.ORGANIK_BROWSER,
      headless: true,
      args: ['--no-sandbox', '--disable-gpu']
    }),
    errors = [],
    results = [];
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
    await page.waitForFunction(() => window.OrganikApp?.getState().current);
    await page.locator('#answer').fill('yarım kalmış ad');
    const original = await page.evaluate(() => {
      const s = OrganikApp.getState();
      s.current.reason = s.current.reason || 'wrong';
      return JSON.stringify([s.current, s.stats, s.mistakes, s.recent, s.lastTopics, s.settings]);
    });
    await page.locator('[data-tab="functional"]').click();
    assert(await page.locator('#functional-panel').isVisible());
    assert(!(await page.locator('#practice-panel').isVisible()));
    assert.equal(await page.locator('#fg-feedback').innerHTML(), '');
    assert.equal(await page.locator('#fg-compound-name').count(), 0);
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    const submit = await page.locator('#fg-submit').boundingBox(),
      nav = await page.locator('.bottom-nav').boundingBox();
    if (width <= 700) assert(submit.y + submit.height <= nav.y, 'Functional submit behind nav ' + width);
    await page.screenshot({ path: path.join(out, 'functional-question-' + width + '.png'), fullPage: true });
    const answer = await page.evaluate(
      () => FunctionalChem.GROUPS[OrganikApp.getState().functional.current.question.functionalGroup].answers[0]
    );
    await page.locator('#fg-answer').fill(answer);
    await page.locator('#fg-submit').click();
    assert(await page.locator('#fg-compound-name').isVisible());
    assert((await page.locator('#fg-feedback').textContent()).includes('Doğru!'));
    const point = await page.evaluate(() => OrganikApp.getState().functional.stats.points);
    await page.reload();
    await page.locator('[data-tab="functional"]').click();
    assert.equal(await page.evaluate(() => OrganikApp.getState().functional.stats.points), point);
    assert(await page.locator('#fg-answer').isDisabled());
    await page.locator('#fg-next').click();
    await page.locator('#fg-unknown').click();
    assert.equal(await page.evaluate(() => Object.keys(OrganikApp.getState().functional.mistakes).length), 1);
    await page.screenshot({ path: path.join(out, 'functional-feedback-' + width + '.png'), fullPage: true });
    await page.locator('[data-tab="practice"]').click();
    assert.equal(await page.locator('#answer').inputValue(), 'yarım kalmış ad');
    const after = await page.evaluate(() => {
      const s = OrganikApp.getState();
      s.current.reason = s.current.reason || 'wrong';
      return JSON.stringify([s.current, s.stats, s.mistakes, s.recent, s.lastTopics, s.settings]);
    });
    assert.deepEqual(JSON.parse(after), JSON.parse(original), 'Naming state changed after functional session');
    await page.locator('[data-tab="rules"]').click();
    assert.equal(await page.locator('#functional-summary tbody tr').count(), 13);
    assert.equal(await page.evaluate(() => CURRICULUM.author), undefined);
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    await page.screenshot({ path: path.join(out, 'functional-summary-' + width + '.png'), fullPage: true });
    results.push({
      width,
      height,
      offline: true,
      noHorizontalOverflow: true,
      submitVisible: true,
      namesOnlyAfterAnswer: true,
      independentPoints: true,
      unknownSaved: true,
      persistence: true,
      namingStateUnchanged: true
    });
    await ctx.close();
  }
  const ctx = await browser.newContext({ offline: true }),
    page = await ctx.newPage();
  await page.goto(url);
  const drawn = await page.evaluate(() => {
    let n = 0;
    for (const kind of Object.keys(FunctionalChem.GROUPS))
      for (let i = 0; i < 20; i++) {
        const q = FunctionalChem.generate(kind, { level: 3, maxC: 10 });
        const svg = Draw.svg(q, { mode: i % 2 ? 'semi' : 'skeletal' });
        if (/NaN|Infinity/.test(svg)) throw Error('Invalid functional geometry');
        document.getElementById('fg-drawing').innerHTML = svg;
        n++;
      }
    return n;
  });
  await ctx.close();
  await browser.close();
  assert.equal(network, 0);
  assert.deepEqual(errors, []);
  const report = { screens: results, functionalDrawings: drawn, networkRequests: network, jsErrors: errors };
  fs.writeFileSync(path.join(out, 'functional-browser-result.json'), JSON.stringify(report, null, 2));
  console.log(report);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});

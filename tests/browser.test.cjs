const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { chromium } = require('playwright');
const output = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(output, { recursive: true });
const url = 'file://' + path.resolve(__dirname, '../app/src/main/assets/index.html');
(async () => {
  const browser = await chromium.launch({
    executablePath: process.env.ORGANIK_BROWSER,
    headless: true,
    args: ['--no-sandbox', '--disable-gpu']
  });
  const errors = [],
    results = [];
  let network = 0;
  const commonFixture = JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures.json'), 'utf8')).find(
    (f) => f.expected === 'propan-2-on'
  );
  for (const [width, height] of [
    [360, 800],
    [390, 844],
    [768, 1024],
    [1024, 768]
  ]) {
    const context = await browser.newContext({
      viewport: { width, height },
      offline: true,
      hasTouch: true,
      isMobile: true
    });
    const page = await context.newPage();
    page.on('pageerror', (e) => errors.push(e.message));
    page.on('request', (req) => {
      if (/^https?:/.test(req.url())) network++;
    });
    await page.goto(url);
    await page.waitForFunction(() => window.OrganikApp?.getState().current?.question);
    await page.evaluate((molecule) => {
      const s = OrganikApp.getState();
      s.current.question.molecule = molecule;
      s.current.question.topic = 'ketone';
      window.confirm = () => true;
      window.importBackup(JSON.stringify(s));
    }, commonFixture.molecule);
    assert(
      (await page.locator('#common-name').textContent()).includes('aseton'),
      'Common name must appear on the question'
    );
    assert.equal(await page.locator('#practice-panel .answer-card h2').textContent(), 'IUPAC adı ne?');
    if (width <= 700) {
      const submit = await page.locator('#submit').boundingBox(),
        nav = await page.locator('.bottom-nav').boundingBox();
      assert(submit.y + submit.height <= nav.y, 'Common-name row must not push the submit button behind navigation');
    }
    await page.evaluate(() => (document.getElementById('toast').hidden = true));
    await page.screenshot({ path: path.join(output, 'common-name-' + width + '.png'), fullPage: true });
    assert.equal(
      await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth),
      true,
      'Horizontal overflow ' + width
    );
    const input = await page.locator('#answer').boundingBox();
    assert(input.y < height - 65, 'Name input falls below usable phone/tablet viewport ' + width);
    const q = await page.evaluate(() => OrganikApp.getState().current.question);
    await page.locator('#answer').fill(q.name);
    await page.locator('#submit').click();
    await page.waitForFunction(() => OrganikApp.getState().current.answered);
    assert((await page.locator('#feedback').textContent()).includes('Doğru!'));
    const oldPoints = await page.evaluate(() => OrganikApp.getState().stats.points);
    await page.reload();
    assert.equal(await page.evaluate(() => OrganikApp.getState().stats.points), oldPoints);
    assert(await page.locator('#answer').isDisabled());
    await page.locator('#next').click();
    await page.locator('#unknown').click();
    const wrong = await page.evaluate(() => OrganikApp.getState().current.question);
    assert((await page.locator('#feedback').textContent()).includes(wrong.name));
    await page.locator('[data-tab="mistakes"]').click();
    assert.equal(await page.locator('.mistake-card').count(), 1);
    await page.locator('.mistake-card button').click();
    assert((await page.locator('#question-label').textContent()) === 'YANLIŞLAR · TEKRAR');
    await page.locator('[data-tab="rules"]').click();
    await page.screenshot({ path: path.join(output, 'rules-' + width + '.png'), fullPage: true });
    assert.equal(await page.locator('#rules-list details').count(), 12);
    await page.locator('[data-tab="settings"]').click();
    assert.equal(await page.locator('[data-topic]').count(), 13);
    await page.locator('[data-tab="practice"]').click();
    await page.screenshot({ path: path.join(output, 'app-' + width + '.png'), fullPage: true });
    results.push({
      width,
      height,
      offline: true,
      horizontalOverflow: false,
      nameInputVisible: true,
      correctAnswer: true,
      unknownSaved: true,
      persistence: true,
      commonNameOnQuestion: true,
      iupacPrompt: true
    });
    await context.close();
  }
  // Verify every generated drawing can render at phone width without invalid geometry.
  const context = await browser.newContext({ viewport: { width: 390, height: 844 }, offline: true });
  const page = await context.newPage();
  await page.goto(url);
  const drawingResult = await page.evaluate(() => {
    let drawn = 0;
    for (const topic of Object.keys(Chem.TOPICS))
      for (let k = 0; k < 35; k++) {
        let q;
        for (let i = 0; i < 30; i++) {
          try {
            q = Chem.generate(topic, { level: 3, maxC: 10 });
            break;
          } catch {}
        }
        if (!q) throw Error('Generator unavailable');
        const html = Draw.svg(q, { mode: k % 2 ? 'semi' : 'skeletal', numbers: true });
        if (/NaN|Infinity/.test(html)) throw Error('Invalid drawing geometry');
        document.getElementById('drawing').innerHTML = html;
        drawn++;
      }
    return drawn;
  });
  await context.close();
  await browser.close();
  assert.equal(network, 0);
  assert.deepEqual(errors, []);
  const report = { screens: results, drawings: drawingResult, networkRequests: network, jsErrors: errors };
  fs.writeFileSync(path.join(output, 'browser-result.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report, null, 2));
})().catch((e) => {
  console.error(e);
  process.exit(1);
});

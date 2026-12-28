const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { JSDOM, VirtualConsole } = require('jsdom');
const dir = path.join(__dirname, '../app/src/main/assets'),
  html = fs.readFileSync(path.join(dir, 'index.html'), 'utf8'),
  out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(out, { recursive: true });
const errors = [],
  vc = new VirtualConsole();
vc.on('jsdomError', (e) => errors.push(e.message));
const dom = new JSDOM(html, {
  runScripts: 'outside-only',
  url: 'https://appassets.androidplatform.net/assets/index.html',
  pretendToBeVisual: true,
  virtualConsole: vc
});
const w = dom.window;
w.scrollTo = () => {};
w.HTMLElement.prototype.scrollIntoView = () => {};
w.HTMLDialogElement.prototype.showModal = function () {
  this.open = true;
};
w.HTMLDialogElement.prototype.close = function () {
  this.open = false;
};
let saves = 0;
w.Native = {
  getState: () => '',
  saveState: () => {
    saves++;
    return true;
  }
};
for (const tag of [...w.document.querySelectorAll('script[src]')])
  w.eval(fs.readFileSync(path.join(dir, tag.getAttribute('src')), 'utf8'));
const $ = (id) => w.document.getElementById(id),
  s = () => JSON.stringify(w.OrganikApp.getState());
w.OrganikApp.setTab('rules');
assert($('rules-panel').contains($('example-form')));
const before = s(),
  saved = saves;
assert.equal(w.document.querySelectorAll('[data-example-group]').length, 10);
assert.equal($('example-result').hidden, true);
const acid = w.document.querySelector('[data-example-group="acid"]'),
  ketone = w.document.querySelector('[data-example-group="ketone"]');
acid.click();
ketone.click();
assert(!acid.checked && ketone.checked);
ketone.click();
assert(!ketone.checked);
$('example-halo').click();
$('example-alkyne').click();
$('example-create').click();
let q = w.MoleculeExamples.getCurrent();
assert(w.ExampleChem.matches(q.molecule, { halo: true, alkyne: true }));
assert.equal($('example-name').textContent, q.name);
assert($('example-drawing').querySelector('svg'));
const previous = q.key;
$('example-alkene').click();
assert.equal($('example-caption').textContent, 'Önceki seçimlerden örnek');
$('example-create').click();
q = w.MoleculeExamples.getCurrent();
assert.notEqual(q.key, previous);
assert(w.ExampleChem.matches(q.molecule, { halo: true, alkyne: true, alkene: true }));
acid.click();
$('example-create').click();
assert(
  w.ExampleChem.matches(w.MoleculeExamples.getCurrent().molecule, {
    group: 'acid',
    halo: true,
    alkyne: true,
    alkene: true
  })
);
const selection = JSON.stringify(w.MoleculeExamples.getSelection());
$('example-random').click();
assert.equal(w.MoleculeExamples.getCurrent().selection, null);
assert.equal(JSON.stringify(w.MoleculeExamples.getSelection()), selection);
assert.equal($('example-caption').textContent, 'Rastgele örnek');
$('example-skeletal').click();
assert.equal($('example-skeletal').getAttribute('aria-pressed'), 'true');
$('example-numbers').click();
$('example-zoom').click();
assert($('example-zoom-dialog').open);
assert(w.handleAndroidBack());
assert(!$('example-zoom-dialog').open);
assert.equal($('rules-panel').hidden, false);
w.OrganikApp.setTab('practice');
w.OrganikApp.setTab('rules');
assert(w.MoleculeExamples.getCurrent());
assert.equal(s(), before);
assert.equal(saves, saved, 'Educational controls must never save/alter game progress');
assert.equal($('rules-list').querySelectorAll('details').length, 12);
assert(!/kurallardan üretilir|yazılımla üretilir|molekül grafiğinden üretilir/.test(w.document.body.textContent));
assert.deepEqual(errors, []);
const result = {
  exclusiveOptionalGroup: true,
  independentExtraFeatures: true,
  selectionAndRandom: true,
  selectedFeaturesExact: true,
  nameAndStructureVisible: true,
  viewsNumbersAndZoom: true,
  androidBack: true,
  unchangedGameStateAndSaveCalls: true,
  originalRulesPreserved: true,
  noImplementationNarration: true,
  jsErrors: errors
};
fs.writeFileSync(path.join(out, 'examples-ui-result.json'), JSON.stringify(result, null, 2));
console.log(result);
dom.window.close();

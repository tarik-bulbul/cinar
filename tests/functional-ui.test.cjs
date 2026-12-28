const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { JSDOM, VirtualConsole } = require('jsdom');
const dir = path.join(__dirname, '../app/src/main/assets'),
  out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
let disk = '',
  errors = [],
  network = 0;
function open(offset = 0) {
  const vc = new VirtualConsole();
  vc.on('jsdomError', (e) => errors.push(e.message));
  const d = new JSDOM(fs.readFileSync(path.join(dir, 'index.html'), 'utf8'), {
      url: 'https://appassets.androidplatform.net/assets/index.html',
      runScripts: 'outside-only',
      pretendToBeVisual: true,
      virtualConsole: vc
    }),
    w = d.window;
  w.scrollTo = () => {};
  w.HTMLElement.prototype.scrollIntoView = () => {};
  w.confirm = () => true;
  w.HTMLDialogElement.prototype.showModal = function () {
    this.open = true;
  };
  w.HTMLDialogElement.prototype.close = function () {
    this.open = false;
  };
  w.Native = { getState: () => disk, saveState: (s) => ((disk = s), true) };
  w.fetch = () => {
    network++;
    throw Error('offline');
  };
  if (offset) {
    const Base = w.Date;
    w.Date = class extends Base {
      constructor(...args) {
        super(...(args.length ? args : [Base.now() + offset]));
      }
      static now() {
        return Base.now() + offset;
      }
    };
  }
  for (const s of [...fs.readFileSync(path.join(dir, 'index.html'), 'utf8').matchAll(/<script src="([^"]+)"/g)].map(
    (m) => m[1]
  ))
    w.eval(fs.readFileSync(path.join(dir, s), 'utf8'));
  return d;
}
let d = open(),
  w = d.window,
  $ = (id) => w.document.getElementById(id),
  S = () => w.OrganikApp.getState();
// Start typing in naming; entering/leaving functional must preserve every field.
$('answer').value = 'adlandırma devam ediyor';
$('answer').dispatchEvent(new w.Event('input'));
const naming = JSON.stringify({
  stats: S().stats,
  current: S().current,
  mistakes: S().mistakes,
  recent: S().recent,
  lastTopics: S().lastTopics,
  settings: S().settings
});
w.OrganikApp.setTab('functional');
assert(!$('functional-panel').hidden);
assert($('practice-panel').hidden);
assert($('fg-drawing').querySelector('svg'));
let q = S().functional.current.question;
assert.equal(w.FunctionalChem.detect(q.molecule).length, 1);
assert.equal($('fg-feedback').innerHTML, '');
assert(!$('fg-compound-name'));
assert(!$('fg-common-name'));
assert(!$('fg-drawing').innerHTML.includes(q.name));
$('fg-answer').value = 'yanlış';
$('fg-submit').click();
assert.equal(S().functional.stats.total, 1);
assert.equal(S().functional.stats.points, 0);
assert(S().functional.mistakes[q.key]);
assert($('fg-feedback').textContent.includes(q.name));
const key = q.key;
w.FunctionalGame.grade();
assert.equal(S().functional.stats.total, 1);
$('fg-next').click();
q = S().functional.current.question;
$('fg-answer').value = w.FunctionalChem.GROUPS[q.functionalGroup].answers[0].toLocaleUpperCase('tr-TR');
$('fg-submit').click();
assert(S().functional.current.correct);
assert.equal(S().functional.stats.correct, 1);
assert.equal(S().functional.stats.points, 10);
w.OrganikApp.setTab('practice');
assert.equal(
  JSON.stringify({
    stats: S().stats,
    current: S().current,
    mistakes: S().mistakes,
    recent: S().recent,
    lastTopics: S().lastTopics,
    settings: S().settings
  }),
  naming,
  'Naming workflow or state changed'
);
assert.equal($('answer').value, 'adlandırma devam ediyor');
// The same acetone structure: common name hidden before, displayed after answer.
const m = w.Chem.graph(),
  c = w.Chem.chain(m, 3);
m.topic = 'ketone';
w.Chem.addCarbonyl(m, c[1]);
const acetone = w.FunctionalChem.describe(m),
  backup = S();
backup.functional.current = { question: { ...acetone, level: 2 }, answered: false, input: '', sequence: 9 };
w.importBackup(JSON.stringify(backup));
w.OrganikApp.setTab('functional');
assert(!$('fg-common-name'));
assert(!$('fg-compound-name'));
assert.equal($('fg-feedback').innerHTML, '');
$('fg-answer').value = ' KET-ON ';
$('fg-submit').click();
assert($('fg-common-name').textContent.includes('aseton'));
assert.equal($('fg-compound-name').textContent, 'propan-2-on');
const point = S().functional.stats.points,
  compound = S().functional.current.question.key;
d.window.close();
d = open();
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
w.OrganikApp.setTab('functional');
assert.equal(S().functional.stats.points, point);
assert.equal(S().functional.current.question.key, compound);
assert($('fg-answer').disabled);
assert($('fg-common-name').textContent.includes('aseton'));
w.FunctionalGame.review(key);
$('fg-answer').value = w.FunctionalChem.GROUPS[S().functional.current.question.functionalGroup].answers[0];
$('fg-submit').click();
assert.equal(S().functional.mistakes[key].successes, 1);
const reviewPoints = S().functional.stats.points;
w.FunctionalGame.review(key);
$('fg-answer').value = w.FunctionalChem.GROUPS[S().functional.current.question.functionalGroup].answers[0];
$('fg-submit').click();
assert.equal(S().functional.stats.points, reviewPoints);
d.window.close();
d = open(25 * 3600000);
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
w.OrganikApp.setTab('functional');
w.FunctionalGame.review(key);
$('fg-answer').value = w.FunctionalChem.GROUPS[S().functional.current.question.functionalGroup].answers[0];
$('fg-submit').click();
assert(S().functional.mistakes[key].resolved);
$('fg-next').click();
$('fg-unknown').click();
assert.equal(S().functional.current.reason, 'unknown');
assert(S().functional.mistakes[S().functional.current.question.key]);
// Unanswered input, names, source attribution, summary and invalid restore.
$('fg-next').click();
$('fg-answer').value = 'ami';
$('fg-answer').dispatchEvent(new w.Event('input'));
const valid = JSON.stringify(S());
d.window.close();
d = open();
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
w.OrganikApp.setTab('functional');
assert.equal($('fg-answer').value, 'ami');
assert(!$('fg-common-name'));
const before = JSON.stringify(S());
let bad = JSON.parse(valid);
bad.functional.current.question.molecule.atoms = [];
w.importBackup(JSON.stringify(bad));
assert.equal(JSON.stringify(S()), before, 'Invalid functional backup partially overwrote naming');
w.importBackup(valid);
assert.equal(S().functional.current.input, 'ami');
assert.equal($('functional-summary').querySelectorAll('tbody tr').length, 13);
assert.equal(w.CURRICULUM.author, undefined);
$('fg-zoom').click();
assert(w.handleAndroidBack());
assert(!$('fg-zoom-dialog').open);
assert(w.handleAndroidBack());
assert(!$('practice-panel').hidden);
const oldBackup = S();
delete oldBackup.functional;
w.OrganikApp.setTab('functional');
w.importBackup(JSON.stringify(oldBackup));
assert(S().functional.current);
assert(!$('fg-answer').disabled);
assert.equal(S().functional.stats.total, 0);
$('reset').click();
assert(S().functional.current);
assert.equal(S().functional.stats.points, 0);
assert.equal(Object.keys(S().functional.mistakes).length, 0);
assert.deepEqual(errors, []);
assert.equal(network, 0);
const report = {
  separatePanel: true,
  namingStateUnchanged: true,
  separateScoresAndMistakes: true,
  noNamesBeforeAnswer: true,
  namesAndCommonAfterAnswer: true,
  persistenceAndBackup: true,
  reviewAcrossDays: true,
  preventDoubleRewards: true,
  summaryGroups: 13,
  noAuthorAttribution: true,
  networkRequests: network,
  jsErrors: errors
};
fs.writeFileSync(path.join(out, 'functional-ui-result.json'), JSON.stringify(report, null, 2));
console.log(report);
d.window.close();

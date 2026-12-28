const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { JSDOM, VirtualConsole } = require('jsdom');
const dir = path.join(__dirname, '../app/src/main/assets'),
  out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
let disk = '',
  errors = [];
function open() {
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
  w.Native = { getState: () => disk, saveState: (s) => ((disk = s), true) };
  for (const match of fs.readFileSync(path.join(dir, 'index.html'), 'utf8').matchAll(/<script src="([^"]+)"/g))
    w.eval(fs.readFileSync(path.join(dir, match[1]), 'utf8'));
  return d;
}
let dom = open(),
  w = dom.window,
  $ = (id) => w.document.getElementById(id),
  S = () => w.OrganikApp.getState();
const fixtures = JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures.json'), 'utf8')),
  acetone = fixtures.find((f) => f.expected === 'propan-2-on');
function inject(level = 2) {
  const s = S();
  s.current = {
    question: { molecule: acetone.molecule, topic: 'ketone', level },
    answered: false,
    hinted: false,
    input: '',
    points: 0,
    sequence: s.stats.generated
  };
  w.importBackup(JSON.stringify(s));
}
function right() {
  $('answer').value = S().current.question.name;
  $('submit').click();
  return S().current.points;
}
// No helper and existing number helper retain the exact original awards.
inject(2);
assert($('group-help').hidden);
assert.equal($('group-help').innerHTML, '');
assert.equal(right(), 10);
inject(3);
assert.equal(right(), 15);
inject(2);
$('hint').click();
assert.equal(right(), 5);
inject(2);
const before = S().stats.points,
  question = S().current.question.key;
$('answer').value = 'yanıt taslağı';
$('answer').dispatchEvent(new w.Event('input'));
$('groups-hint').click();
assert(!S().current.hinted, 'Group hint must not number the main chain');
assert(S().current.groupsHinted);
assert.equal(S().stats.points, before, 'Potential award, not earned points, is reduced');
assert.equal(S().current.question.key, question);
assert.equal($('answer').value, 'yanıt taslağı');
assert($('group-help').textContent.includes('Keton'));
assert($('group-help').textContent.includes('7 puan'));
assert(!$('group-help').textContent.includes('propan-2-on'));
w.OrganikApp.showGroups();
assert.equal(S().stats.points, before);
// Reopening and round-trip backup cannot erase the charge or reveal by default.
const backup = JSON.stringify(S());
dom.window.close();
dom = open();
w = dom.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
assert(S().current.groupsHinted);
assert(!$('group-help').hidden);
w.importBackup(backup);
assert.equal(right(), 7);
w.OrganikApp.grade();
assert.equal(S().current.points, 7);
inject(3);
$('groups-hint').click();
assert.equal(right(), 12);
for (const order of [
  ['hint', 'groups-hint'],
  ['groups-hint', 'hint']
]) {
  inject(2);
  order.forEach((id) => $(id).click());
  assert.equal(right(), 2);
}
// After grading, viewing groups is free and does not alter any recorded award.
inject(2);
assert.equal(right(), 10);
const earned = S().stats.points;
$('groups-hint').click();
assert(!S().current.groupsHinted);
assert.equal(S().stats.points, earned);
assert.equal(S().current.points, 10);
assert($('group-help').textContent.includes('ücretsiz'));
inject();
$('groups-hint').click();
$('answer').value = 'yanlış';
$('submit').click();
assert.equal(S().current.points, 0);
const key = S().current.question.key;
assert(S().mistakes[key]);
w.OrganikApp.startReview(key);
$('groups-hint').click();
assert.equal(right(), 1);
w.OrganikApp.startReview(key);
$('groups-hint').click();
assert.equal(right(), 0, 'Same-day reviews still cannot farm points');
assert.equal(S().mistakes[key].successes, 1);
inject();
$('groups-hint').click();
$('unknown').click();
assert.equal(S().current.points, 0);
assert(S().mistakes[S().current.question.key]);
$('next').click();
assert(!S().current.groupsHinted);
assert(!S().current.groupsShown);
assert($('group-help').hidden);
// Old 1.2 backups load without an automatic charge; scores and separate game survive.
const legacy = S();
delete legacy.current.groupsShown;
delete legacy.current.groupsHinted;
const legacyPoints = legacy.stats.points,
  functional = JSON.stringify(legacy.functional);
w.importBackup(JSON.stringify(legacy));
assert.equal(S().stats.points, legacyPoints);
assert.equal(S().current.groupsHinted, false);
assert.equal(JSON.stringify(S().functional), functional);
for (const tab of ['practice', 'mistakes', 'rules', 'settings', 'functional']) {
  w.OrganikApp.setTab(tab);
  assert(!/palme|kitap|kaynak|yayın/i.test(w.document.body.textContent), 'Attribution remains in UI');
}
for (const name of [
  'index.html',
  'curriculum.js',
  'chemistry.js',
  'answers.js',
  'app.js',
  'functional-chemistry.js',
  'functional.js'
])
  assert(!/palme|kitap|kaynak|yayın|Blue Book/i.test(fs.readFileSync(path.join(dir, name), 'utf8')), name);
assert.equal($('rules-list').querySelectorAll('details').length, 12);
assert.equal($('functional-summary').querySelectorAll('tbody tr').length, 13);
assert.deepEqual(errors, []);
const report = {
  defaultAwards: [10, 15],
  numberHintAward: 5,
  groupHintAwards: [7, 12],
  bothHintsAward: 2,
  reviewWithGroupHint: 1,
  wrongAndUnknownZero: true,
  chargedOnlyOnce: true,
  freeAfterAnswer: true,
  hintPersistenceAndBackup: true,
  legacyMigration: true,
  groupsDoNotNumberChain: true,
  attributionsRemoved: true,
  originalNumberHintAndSeparateGamePreserved: true,
  jsErrors: errors
};
fs.writeFileSync(path.join(out, 'naming-hint-ui-result.json'), JSON.stringify(report, null, 2));
console.log(report);
dom.window.close();

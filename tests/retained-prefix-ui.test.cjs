const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { JSDOM, VirtualConsole } = require('jsdom');
const C = require('../app/src/main/assets/chemistry.js'),
  molecule = require('./retained-prefix-fixture.cjs')(C);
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
let d = open(),
  w = d.window,
  $ = (id) => w.document.getElementById(id),
  S = () => w.OrganikApp.getState();
const s = S();
s.stats.points = 197;
s.stats.total = 53;
s.stats.correct = 21;
const functional = JSON.stringify(s.functional);
s.current = {
  question: { molecule, topic: 'cyclic', level: 3 },
  answered: false,
  correct: false,
  hinted: false,
  groupsShown: false,
  groupsHinted: false,
  input: '',
  points: 0,
  sequence: 55
};
w.importBackup(JSON.stringify(s));
assert.equal(S().stats.points, 197);
assert.equal(JSON.stringify(S().functional), functional);
assert.equal(S().current.question.name, '4-kloro-2-floro-2-metil-5-(propan-2-il)siklohekzan-1-ol');
// Both helpers and typed input survive reopening. The same reward rules apply.
$('hint').click();
$('groups-hint').click();
$('answer').value = '4 kloro 2 floro 5 izopropil 2 metil sikloheksanol';
$('answer').dispatchEvent(new w.Event('input'));
const saved = JSON.stringify(S());
d.window.close();
d = open();
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
assert.equal($('answer').value, '4 kloro 2 floro 5 izopropil 2 metil sikloheksanol');
assert(S().current.groupsHinted);
assert(S().current.hinted);
assert(!$('group-help').hidden);
$('submit').click();
assert(S().current.correct);
assert.equal(S().current.points, 2);
assert.equal(S().stats.points, 199);
assert.equal(S().stats.correct, 22);
assert.equal(S().stats.total, 54);
assert.equal(Object.keys(S().mistakes).length, 0);
assert.equal(JSON.stringify(S().functional), functional);
assert($('feedback').textContent.includes('Doğru!'));
w.OrganikApp.grade();
assert.equal(S().stats.points, 199);
// An existing false-negative remains reviewable with new aliases. No old score
// or attempt history is changed automatically during the update/import.
const old = JSON.parse(saved),
  key = C.fingerprint(molecule);
old.current.question.aliases = [];
old.mistakes[key] = {
  key,
  molecule,
  topic: 'cyclic',
  level: 3,
  attempts: 1,
  input: '4 kloro 2 floro 5 izopropil 2 metil sikloheksanol',
  reason: 'wrong',
  created: 1,
  lastAt: 2,
  due: 3,
  successes: 0,
  resolved: false
};
w.importBackup(JSON.stringify(old));
assert.equal(S().stats.points, 197);
assert.equal(S().mistakes[key].attempts, 1);
w.OrganikApp.startReview(key);
$('answer').value = '4 kloro 2 floro 5 izopropil 2 metil sikloheksanol';
$('submit').click();
assert(S().current.correct);
assert.equal(S().current.points, 4);
assert.equal(S().mistakes[key].successes, 1);
assert.deepEqual(errors, []);
const result = {
  reportedInputCorrectInApp: true,
  originalScoreAndSeparateGamePreserved: true,
  bothHintsAndInputPersist: true,
  existingMistakesUseNewAliases: true,
  noAutomaticScoreRecalculation: true,
  jsErrors: errors
};
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(path.join(out, 'retained-prefix-ui-result.json'), JSON.stringify(result, null, 2));
console.log(result);
d.window.close();

/* Run with jsdom available, e.g. NODE_PATH=path/to/node_modules node tests/ui.test.cjs */
const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict');
const { JSDOM, VirtualConsole } = require('jsdom');
const outputDir = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(outputDir, { recursive: true });
const dir = path.join(__dirname, '../app/src/main/assets'),
  html = fs.readFileSync(path.join(dir, 'index.html'), 'utf8');
let disk = '',
  network = 0,
  errors = [];
function open(clockOffset = 0) {
  const vc = new VirtualConsole();
  vc.on('jsdomError', (e) => errors.push(e.message));
  const dom = new JSDOM(html, {
    url: 'https://appassets.androidplatform.net/assets/index.html',
    runScripts: 'outside-only',
    pretendToBeVisual: true,
    virtualConsole: vc
  });
  const w = dom.window;
  w.scrollTo = () => {};
  w.HTMLElement.prototype.scrollIntoView = () => {};
  w.confirm = () => true;
  w.HTMLDialogElement.prototype.showModal = function () {
    this.open = true;
  };
  w.HTMLDialogElement.prototype.close = function () {
    this.open = false;
  };
  w.fetch = () => {
    network++;
    throw Error('Network forbidden');
  };
  w.XMLHttpRequest = class {
    constructor() {
      network++;
      throw Error('Network forbidden');
    }
  };
  w.WebSocket = class {
    constructor() {
      network++;
      throw Error('Network forbidden');
    }
  };
  w.Native = { getState: () => disk, saveState: (s) => ((disk = s), true) };
  if (clockOffset) {
    const Base = w.Date;
    w.Date = class extends Base {
      constructor(...args) {
        super(...(args.length ? args : [Base.now() + clockOffset]));
      }
      static now() {
        return Base.now() + clockOffset;
      }
    };
  }
  for (const f of [
    'chemistry.js',
    'answers.js',
    'curriculum.js',
    'render.js',
    'functional-chemistry.js',
    'functional.js',
    'app.js'
  ])
    w.eval(fs.readFileSync(path.join(dir, f), 'utf8'));
  return dom;
}
let d = open(),
  w = d.window,
  $ = (id) => w.document.getElementById(id),
  S = () => w.OrganikApp.getState(),
  q = S().current.question;
assert(q && $('drawing').querySelector('svg'), 'First launch must generate and draw a question offline');
$('answer').value = 'yanlış';
$('answer-form').dispatchEvent(new w.Event('submit', { cancelable: true }));
assert.equal(S().stats.total, 1);
assert.equal(S().stats.points, 0);
assert.equal(Object.keys(S().mistakes).length, 1);
assert.equal($('feedback').hidden, false);
assert($('feedback').textContent.includes(q.name));
assert($('answer').disabled);
assert(!network);
w.OrganikApp.grade();
assert.equal(S().stats.total, 1, 'Same answered question awarded twice');
$('next').click();
assert.notEqual(S().current.question.key, q.key);
const right = S().current.question;
$('answer').value = right.name;
$('submit').click();
assert.equal(S().stats.correct, 1);
assert(S().stats.points >= 10);
const points = S().stats.points;
w.OrganikApp.setTab('mistakes');
assert.equal($('mistakes-panel').hidden, false);
assert.equal($('mistake-list').querySelectorAll('.mistake-card').length, 1);
w.OrganikApp.setTab('rules');
assert.equal($('rules-list').querySelectorAll('details').length, 12);
$('zoom').click();
assert($('zoom-dialog').open);
assert(w.handleAndroidBack());
assert(!$('zoom-dialog').open);
assert(w.handleAndroidBack());
assert.equal($('practice-panel').hidden, false);
// Close/reopen preserves the same answered question and score.
d.window.close();
d = open();
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
assert.equal(S().stats.points, points);
assert.equal(S().current.question.key, right.key);
assert(S().current.answered);
const key = Object.keys(S().mistakes)[0];
w.OrganikApp.startReview(key);
$('answer').value = S().current.question.name;
$('submit').click();
assert.equal(S().mistakes[key].successes, 1);
assert.equal(S().mistakes[key].resolved, false);
const reviewPoints = S().stats.points;
w.OrganikApp.startReview(key);
$('answer').value = S().current.question.name;
$('submit').click();
assert.equal(S().stats.points, reviewPoints, 'Same-day repeated review must not farm points');
assert.equal(S().mistakes[key].successes, 1);
d.window.close();
d = open(25 * 3600000);
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
w.OrganikApp.startReview(key);
$('answer').value = S().current.question.name;
$('submit').click();
assert.equal(S().mistakes[key].resolved, true);
assert.equal(S().mistakes[key].successes, 2);
w.OrganikApp.newQuestion();
$('unknown').click();
assert.equal(S().current.reason, 'unknown');
assert($('feedback').textContent.includes(S().current.question.name));
assert(S().mistakes[S().current.question.key]);
const validBackup = JSON.stringify(S()),
  before = S().stats.points;
w.importBackup('{"version":444}');
assert.equal(S().stats.points, before);
w.importBackup(validBackup);
assert.equal(S().stats.points, before);
// An actual v1 record is rebuilt from its graph with corrected names. Keep
// points, settings, the same structure identity, and all mistake history.
const fixtures = JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures.json'), 'utf8'));
const legacy = JSON.parse(validBackup),
  old = fixtures.find((f) => f.expected === '1-kloro-4-etilbenzen');
const corrected = {
  ...w.Chem.name(old.molecule),
  molecule: old.molecule,
  topic: 'aromatic',
  level: 2,
  key: w.Chem.fingerprint(old.molecule),
  formula: w.Chem.formula(old.molecule)
};
legacy.current = {
  question: { ...corrected, name: '1-etil-4-klorobenzen', commonNames: undefined },
  answered: false,
  correct: false,
  hinted: false,
  input: '',
  points: 0,
  reviewKey: null,
  sequence: legacy.stats.generated
};
legacy.mistakes[corrected.key] = {
  molecule: old.molecule,
  topic: 'aromatic',
  level: 2,
  key: corrected.key,
  attempts: 3,
  input: '1-etil-4-klorobenzen',
  reason: 'wrong',
  created: 1,
  lastAt: 2,
  due: 3,
  successes: 1,
  resolved: false
};
delete legacy.nomenclatureVersion;
disk = JSON.stringify(legacy);
d.window.close();
d = open();
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
assert.equal(S().stats.points, before);
assert.equal(S().current.question.name, '1-kloro-4-etilbenzen');
assert.equal(S().current.question.key, corrected.key);
assert.equal(S().mistakes[corrected.key].attempts, 3);
assert.equal(S().mistakes[corrected.key].successes, 1);
assert.equal(S().nomenclatureVersion, 2);
// A common name is information on every applicable question, including
// before answering, after "unknown", in reviews, and after reopening.
const acetone = fixtures.find((f) => f.expected === 'propan-2-on'),
  withCommon = S();
withCommon.current = {
  ...withCommon.current,
  question: { ...withCommon.current.question, molecule: acetone.molecule, topic: 'ketone' },
  answered: false
};
w.importBackup(JSON.stringify(withCommon));
assert.equal($('common-name').hidden, false);
assert($('common-name-text').textContent.includes('aseton'));
assert.equal(w.document.querySelector('.answer-card h2').textContent, 'IUPAC adı ne?');
$('answer').value = '  PROPAN 2 ON  ';
$('submit').click();
assert(S().current.correct, 'Hyphens, spaces and case remain optional');
assert($('feedback').textContent.includes('Yaygın adı:'));
assert($('feedback').textContent.includes('aseton'));
d.window.close();
d = open();
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
assert.equal($('common-name').hidden, false);
assert($('common-name-text').textContent.includes('aseton'));
// Narrow topic filters continue indefinitely with spaced repeats.
const backup = JSON.parse(validBackup);
backup.settings.topics = ['aromatic'];
backup.settings.level = 1;
backup.settings.maxC = 4;
backup.recent = [];
backup.current = null;
w.importBackup(JSON.stringify(backup));
for (let i = 0; i < 160; i++) w.OrganikApp.newQuestion();
assert.equal(S().current.question.topic, 'aromatic');
assert.equal(network, 0);
assert.deepEqual(errors, []);
const output = {
  offlineFirstLaunch: true,
  correctScoring: true,
  wrongAndUnknownSaved: true,
  reopenPreservesState: true,
  sameQuestionNoDoublePoints: true,
  reviewAcrossDays: true,
  backupValidation: true,
  continuousNarrowFilter: true,
  v1StateMigration: true,
  migrationPreservesPointsAndMistakes: true,
  commonNameOnQuestionAndFeedback: true,
  optionalHyphensAndCase: true,
  iupacSections: 12,
  networkRequests: network,
  jsErrors: errors
};
fs.writeFileSync(path.join(outputDir, 'ui-result.json'), JSON.stringify(output, null, 2));
console.log(JSON.stringify(output, null, 2));
d.window.close();

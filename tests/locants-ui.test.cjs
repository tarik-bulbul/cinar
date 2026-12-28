const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict'),
  { JSDOM, VirtualConsole } = require('jsdom');
const C = require('../app/src/main/assets/chemistry.js'),
  dir = path.join(__dirname, '../app/src/main/assets'),
  out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
let disk = '',
  errors = [];
function make(n, aromatic = false, tail = 1) {
  const m = C.graph();
  m.topic = 'ether';
  const c = aromatic ? C.ring(m, n, true) : C.chain(m, n),
    o = C.attach(m, c[0], 'O'),
    r = C.chain(m, tail);
  C.bond(m, o, r[0]);
  return m;
}
function open() {
  const vc = new VirtualConsole();
  vc.on('jsdomError', (e) => errors.push(e.message));
  const html = fs.readFileSync(path.join(dir, 'index.html'), 'utf8'),
    d = new JSDOM(html, {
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
  for (const tag of html.matchAll(/<script src="([^"]+)"/g)) w.eval(fs.readFileSync(path.join(dir, tag[1]), 'utf8'));
  return d;
}
let d = open(),
  w = d.window,
  $ = (id) => w.document.getElementById(id),
  S = () => w.OrganikApp.getState();
const data = S();
data.stats.points = 245;
data.stats.total = 85;
data.stats.correct = 29;
const functional = JSON.stringify(data.functional);
data.current = {
  question: { molecule: make(7), topic: 'ether', level: 2 },
  answered: false,
  hinted: false,
  groupsShown: false,
  groupsHinted: false,
  input: '',
  points: 0,
  sequence: 64
};
w.importBackup(JSON.stringify(data));
$('answer').value = 'metoksi heptan';
$('submit').click();
assert(!S().current.correct);
assert.equal(S().stats.points, 245);
assert.equal(S().stats.total, 86);
assert.equal(Object.keys(S().mistakes).length, 1);
assert($('feedback').textContent.includes('Konum numarası eksik'));
assert($('feedback').textContent.includes('1-metoksiheptan'));
assert.equal(JSON.stringify(S().functional), functional);
d.window.close();
d = open();
w = d.window;
$ = (id) => w.document.getElementById(id);
S = () => w.OrganikApp.getState();
assert($('feedback').textContent.includes('Konum numarası eksik'));
assert.equal(S().stats.points, 245);
const key = Object.keys(S().mistakes)[0];
w.OrganikApp.startReview(key);
$('answer').value = '1 metoksi heptan';
$('submit').click();
assert(S().current.correct);
assert.equal(S().current.points, 4);
assert.equal(S().stats.points, 249);
const next = S();
next.current = {
  question: { molecule: make(6, true, 3), topic: 'ether', level: 2 },
  answered: false,
  hinted: false,
  groupsShown: false,
  groupsHinted: false,
  input: '',
  points: 0,
  sequence: 65
};
const oldMistakes = JSON.stringify(next.mistakes);
w.importBackup(JSON.stringify(next));
$('hint').click();
$('groups-hint').click();
$('answer').value = '1-propoksi benzen';
$('submit').click();
assert(S().current.correct);
assert.equal(S().current.points, 2);
assert.equal(S().stats.points, 251);
assert.equal(JSON.stringify(S().mistakes), oldMistakes);
assert.equal(JSON.stringify(S().functional), functional);
assert(!$('feedback').textContent.includes('Konum numarası eksik'));
w.OrganikApp.grade();
assert.equal(S().stats.points, 251);
assert.deepEqual(errors, []);
const result = {
  missingRequiredPositionExplained: true,
  redundantOneAccepted: true,
  scoringAndBothHintsPreserved: true,
  separateGameUnchanged: true,
  historyAndBackupPreserved: true,
  reopenPersistsExplanation: true,
  reviewRewardUnchanged: true,
  noDoubleAward: true,
  jsErrors: errors
};
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(path.join(out, 'locants-ui-result.json'), JSON.stringify(result, null, 2));
console.log(result);
d.window.close();

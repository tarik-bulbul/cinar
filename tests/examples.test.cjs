const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js'),
  F = require('../app/src/main/assets/functional-chemistry.js'),
  E = require('../app/src/main/assets/examples-chemistry.js');
const renderer = { window: { Chem: C } };
require('vm').runInNewContext(
  fs.readFileSync(path.join(__dirname, '../app/src/main/assets/render.js'), 'utf8'),
  renderer
);
const D = renderer.window.Draw;
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(out, { recursive: true });
const stream = fs.createWriteStream(path.join(out, 'example-samples.jsonl')),
  results = [],
  seen = new Set();
let checked = 0;
for (const group of [null, ...Object.keys(E.GROUPS)])
  for (let mask = 0; mask < 8; mask++) {
    const selection = { group, halo: !!(mask & 1), alkene: !!(mask & 2), alkyne: !!(mask & 4) };
    for (let i = 0; i < 100; i++) {
      const q = E.generate(selection);
      assert(E.matches(q.molecule, selection), q.name);
      assert.equal(q.formula, C.formula(q.molecule));
      assert.equal(q.key, C.fingerprint(q.molecule));
      for (const mode of ['semi', 'skeletal']) assert(!/NaN|Infinity/.test(D.svg(q, { mode, numbers: true })), q.name);
      if (group === 'acyl' && (selection.halo || selection.alkene || selection.alkyne))
        assert.deepEqual(
          q.commonNames,
          [],
          'Substituted or unsaturated acyl must not claim a saturated traditional name'
        );
      seen.add(q.key);
      stream.write(JSON.stringify({ ...q, kind: 'selected' }) + '\n');
      checked++;
    }
    results.push({ group, mask, checked: 100 });
  }
// Continuous strict-filter generation with bounded recent repeat handling.
const strict = { group: 'ester', halo: true, alkene: true, alkyne: true },
  recent = [];
let last = null;
for (let i = 0; i < 450; i++) {
  const q = E.next(strict, recent, last);
  assert.notEqual(q.key, last);
  assert(E.matches(q.molecule, strict));
  recent.push(q.key);
  last = q.key;
}
// Random uses the existing full topic scope and does not use the form filter.
let topics = new Set(),
  randomMultiple = false;
for (let i = 0; i < 500; i++) {
  const q = E.next({ random: true, group: 'acid', halo: true, alkene: true, alkyne: true }, [], null);
  assert.equal(q.selection, null);
  topics.add(q.topic);
  if (q.rows.length !== 4 || !q.rows.some((r) => r.kind === 'ester')) randomMultiple = true;
  assert(q.name && q.formula);
  stream.write(JSON.stringify({ ...q, kind: 'random' }) + '\n');
}
assert(randomMultiple);
assert(topics.size >= 12);
assert.throws(() => E.generate({ group: ['acid', 'ketone'] }));
assert.throws(() => E.generate({ group: 'amide' }));
// Known names check suffix priority, en/yne numbering ties and ether/acyl reuse.
function chain(n, topic = 'alkane') {
  const m = C.graph();
  m.topic = topic;
  return [m, C.chain(m, n)];
}
let [m, c] = chain(7);
m.bonds[0].order = 2;
m.bonds[5].order = 3;
C.attach(m, c[3], 'Cl');
assert.equal(E.describe(m).name, '4-klorohept-1-en-6-in');
[m, c] = chain(7);
C.acidAt(m, c[0]);
m.bonds[2].order = 2;
m.bonds[4].order = 3;
C.attach(m, c[1], 'Br');
assert.equal(E.describe(m).name, '2-bromohept-3-en-5-inoik asit');
[m, c] = chain(7);
m.bonds[2].order = 2;
m.bonds[4].order = 3;
const oxygen = C.attach(m, c[0], 'O');
C.attach(m, oxygen, 'C');
assert.equal(E.describe(m).name, '7-metoksihept-4-en-2-in');
[m, c] = chain(7);
C.addCarbonyl(m, c[0]);
C.attach(m, c[0], 'Cl');
m.bonds[2].order = 2;
m.bonds[4].order = 3;
const acyl = E.describe(m);
assert.equal(acyl.name, 'hept-3-en-5-inoil klorür');
assert.deepEqual(acyl.commonNames, []);
assert.throws(() => F.describe(m), 'Existing one-group game restriction must remain');
[m, c] = chain(3);
C.addCarbonyl(m, c[1]);
assert(E.describe(m).commonNames.includes('aseton'));
const result = {
  selectionCombinations: results.length,
  selectedStructures: checked,
  distinctSelectedStructures: seen.size,
  randomStructures: 500,
  randomTopics: [...topics].sort(),
  continuousStrictFilter: 450,
  exactSelectedMotifs: true,
  sharedNamingAndDrawing: true,
  traditionalAcylNamesProtected: true,
  referenceNames: 5,
  noNewScope: true,
  errors: []
};
stream.end(() => {
  fs.writeFileSync(path.join(out, 'examples-result.json'), JSON.stringify(result, null, 2));
  console.log(result);
});

const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js'),
  F = require('../app/src/main/assets/functional-chemistry.js');
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(out, { recursive: true });
// Independent reference graphs and expectations, not a runtime question bank.
function linear(n) {
  const m = C.graph();
  m.topic = 'acid';
  return { m, c: C.chain(m, n) };
}
let { m, c } = linear(3);
C.addCarbonyl(m, c[0]);
C.attach(m, c[0], 'N');
assert.deepEqual(
  F.detect(m).map((g) => g.kind),
  ['amide']
);
assert.throws(() => F.describe(m), 'Amides remain outside the group-game generation scope');
({ m, c } = linear(3));
C.addCarbonyl(m, c[0]);
C.attach(m, c[0], 'Cl');
C.addAlkyl(m, c[1]);
assert.equal(F.describe(m).name, '2-metilpropanoil klorür');
assert.deepEqual(
  F.detect(m).map((g) => g.kind),
  ['acyl']
);
({ m, c } = linear(2));
C.addCarbonyl(m, c[0]);
C.attach(m, c[0], 'N');
assert.throws(() => F.describe(m));
({ m, c } = linear(2));
C.addCarbonyl(m, c[0]);
C.attach(m, c[0], 'Br');
assert.deepEqual(F.describe(m).commonNames, ['asetil bromür']);
({ m, c } = linear(2));
C.acidAt(m, c[0]);
assert.deepEqual(
  F.detect(m).map((g) => g.kind),
  ['acid'],
  'COOH is one composite group'
);
({ m, c } = linear(2));
C.addCarbonyl(m, c[0]);
const o = C.attach(m, c[0], 'O');
C.attach(m, o, 'C');
assert.deepEqual(
  F.detect(m).map((g) => g.kind),
  ['ester'],
  'Ester is not also ether/ketone'
);
({ m, c } = linear(2));
C.addNitro(m, c[0]);
assert.deepEqual(
  F.detect(m).map((g) => g.kind),
  ['nitro'],
  'Nitro is not an amine'
);
({ m, c } = linear(3));
C.addCarbonyl(m, c[0]);
C.addOH(m, c[1]);
assert.equal(F.detect(m).length, 2);
assert.throws(() => F.describe(m));
({ m, c } = linear(3));
C.addOH(m, c[0]);
C.addOH(m, c[2]);
assert.equal(F.detect(m).length, 2, 'Two OH occurrences must not pass');
({ m, c } = linear(2));
assert.equal(F.detect(m).length, 0, 'Alkanes have no functional group');
assert.throws(() => F.describe(m));
m = C.graph();
const r = C.ring(m, 6, true);
C.addOH(m, r[0]);
assert.equal(F.detect(m).length, 2, 'Phenol also has an aren unit and is excluded');
({ m, c } = linear(4));
m.bonds[0].order = 2;
m.bonds[2].order = 3;
assert.equal(F.detect(m).length, 2);
let count = 0,
  counts = {},
  sampleLines = [];
for (const kind of Object.keys(F.GROUPS))
  for (const level of [1, 2, 3])
    for (let i = 0; i < 120; i++) {
      const q = F.generate(kind, { level, maxC: i % 2 ? 4 : 10 });
      assert.equal(F.detect(q.molecule).length, 1);
      assert.equal(q.functionalGroup, kind);
      assert.equal(F.detect(q.molecule)[0].kind, kind);
      assert.equal(C.formula(q.molecule), q.formula);
      assert(F.answer(q, F.GROUPS[kind].answers[0].toLocaleUpperCase('tr-TR')));
      assert(!F.answer(q, 'propan-2-on'));
      assert(!F.answer(q, 'karbonil'));
      const reconstructed = F.describe(q.molecule);
      assert.equal(reconstructed.name, q.name);
      assert.equal(reconstructed.key, q.key);
      count++;
      counts[kind] = (counts[kind] || 0) + 1;
      sampleLines.push(JSON.stringify(q));
    }
// Every family must be reached and long sessions must never stop. Repeats may
// return after the small aren set is exhausted, but never force adjacent repeats.
let recent = [],
  families = [],
  last = null,
  times = [],
  seen = new Set();
for (let i = 0; i < 420; i++) {
  const t = performance.now(),
    q = F.next({ level: 2, maxC: 6 }, recent, last, families);
  times.push(performance.now() - t);
  assert.notEqual(q.key, last);
  recent.push(q.key);
  recent = recent.slice(-700);
  families.push(q.functionalGroup);
  families = families.slice(-28);
  last = q.key;
  seen.add(q.functionalGroup);
}
assert.equal(seen.size, 13);
assert(F.answer({ functionalGroup: 'alcohol' }, 'HİDROK-SİL'));
assert(F.answer({ functionalGroup: 'acyl' }, 'ACIL HALOJENUR'));
assert(!F.answer({ functionalGroup: 'ketone' }, 'aldehit'));
fs.writeFileSync(path.join(out, 'functional-samples.jsonl'), sampleLines.join('\n'));
const report = {
  generated: count,
  perGroup: counts,
  exactlyOneGroup: true,
  compositeGroupsNotDoubleCounted: true,
  referenceNames: true,
  endlessSession: 420,
  allFamiliesReached: true,
  maxGenerationMs: Math.round(Math.max(...times)),
  averageGenerationMs: Math.round(times.reduce((a, b) => a + b) / times.length)
};
fs.writeFileSync(path.join(out, 'functional-result.json'), JSON.stringify(report, null, 2));
console.log(report);

const fs = require('fs'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js');
const outputDir = process.env.ORGANIK_QA_DIR || __dirname + '/results';
fs.mkdirSync(outputDir, { recursive: true });
const fixtures = JSON.parse(fs.readFileSync(__dirname + '/fixtures.json', 'utf8'));
let failures = [];
for (const f of fixtures) {
  try {
    const q = { ...C.name(f.molecule), molecule: f.molecule };
    assert.equal(C.norm(q.name), C.norm(f.expected));
    assert(C.answer(q, f.expected));
    for (const alias of f.aliases) assert(C.answer(q, alias), 'Rejected valid alias: ' + alias);
    assert(!C.answer(q, 'neon' + f.expected));
  } catch (e) {
    failures.push({
      expected: f.expected,
      page: f.page,
      error: e.message,
      actual: (() => {
        try {
          return C.name(f.molecule).name;
        } catch (e) {
          return e.message;
        }
      })()
    });
  }
}
function permute(m) {
  const order = m.atoms.map((_, i) => i).sort(() => Math.random() - 0.5),
    map = new Map(order.map((old, i) => [old, i]));
  return {
    ...m,
    atoms: order.map((i) => m.atoms[i]),
    bonds: m.bonds.map((b) => ({ ...b, a: map.get(b.a), b: map.get(b.b) })),
    rings: m.rings.map((r) => ({ ...r, ids: r.ids.map((i) => map.get(i)) })),
    ...(m.stereo ? { stereo: { ...m.stereo, between: m.stereo.between.map((i) => map.get(i)) } } : {}),
    ...(m.sidePhenyl !== undefined ? { sidePhenyl: map.get(m.sidePhenyl) } : {})
  };
}
let total = 0,
  successes = {},
  samples = [];
for (const topic of Object.keys(C.TOPICS))
  for (const level of [1, 2, 3]) {
    let count = 0,
      tries = 0;
    while (count < 200 && tries++ < 1600) {
      let q;
      try {
        q = C.generate(topic, { level, maxC: 10 });
      } catch {
        continue;
      }
      count++;
      total++;
      assert(C.validate(q.molecule));
      assert(C.answer(q, q.name));
      if (count <= 15) {
        const m = permute(q.molecule);
        assert.equal(C.fingerprint(m), C.fingerprint(q.molecule), 'Atom ordering changed structure identity');
        assert.equal(C.norm(C.name(m).name), C.norm(q.name), 'Atom ordering changed name');
      }
      samples.push(q);
    }
    assert.equal(count, 200, 'Generator stalled for ' + topic);
    successes[topic] = (successes[topic] || 0) + count;
  }
// A compound's graph, not its topic, determines identity.
const alcohol = fixtures.find((f) => f.expected === 'etanol').molecule,
  copy = { ...alcohol, topic: 'nitrogen' };
assert.equal(C.fingerprint(alcohol), C.fingerprint(copy));
// A wrong positional isomer must never be accepted as a formatting variation.
const second = fixtures.find((f) => f.expected === 'propan-2-ol');
assert(!C.answer(C.name(second.molecule), 'propan-1-ol'));
// No repeat in a normal mixed session; all generation is on demand.
let recent = [],
  last = null;
for (let i = 0; i < 800; i++) {
  const q = C.next({ level: 3, maxC: 10 }, recent, last);
  assert(!recent.includes(q.key));
  recent.push(q.key);
  recent = recent.slice(-700);
  last = q.key;
}
const invalid = C.graph(),
  i = C.atom(invalid);
for (let j = 0; j < 5; j++) C.attach(invalid, i, 'Cl');
assert.throws(() => C.validate(invalid));
fs.writeFileSync(outputDir + '/generated-samples.jsonl', samples.map((q) => JSON.stringify(q)).join('\n'));
const result = {
  fixtures: fixtures.length,
  generated: total,
  topics: successes,
  repeatFreeMixedSession: 800,
  failures
};
fs.writeFileSync(outputDir + '/chem-test-result.json', JSON.stringify(result, null, 2));
console.log(JSON.stringify(result, null, 2));
if (failures.length) process.exit(1);

const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js'),
  F = require('../app/src/main/assets/functional-chemistry.js');
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(out, { recursive: true });
const kinds = (m) => Object.fromEntries(F.groupSummary(m).map((r) => [r.kind, r.count]));
const fixtures = JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures.json'), 'utf8'));
function fixture(name) {
  const f = fixtures.find((f) => f.expected === name);
  assert(f, name);
  return f.molecule;
}
assert.deepEqual(kinds(fixture('propan-2-on')), { ketone: 1 });
assert.deepEqual(kinds(fixture('etanol')), { alcohol: 1 });
const m = C.graph(),
  r = C.ring(m, 6, true);
C.addOH(m, r[0]);
assert.deepEqual(kinds(m), { phenol: 1, aromatic: 1 });
const benzyl = C.graph(),
  ring = C.ring(benzyl, 6, true),
  side = C.addAlkyl(benzyl, ring[0]);
C.addOH(benzyl, side[0]);
assert.deepEqual(kinds(benzyl), { alcohol: 1, aromatic: 1 });
const multi = C.graph(),
  c = C.chain(multi, 4);
C.acidAt(multi, c[0]);
C.addOH(multi, c[1]);
C.attach(multi, c[2], 'N');
C.attach(multi, c[3], 'Cl');
assert.deepEqual(kinds(multi), { acid: 1, amine: 1, alcohol: 1, 'halo-Cl': 1 });
const diol = C.graph(),
  d = C.chain(diol, 2);
C.addOH(diol, d[0]);
C.addOH(diol, d[1]);
assert.deepEqual(kinds(diol), { alcohol: 2 });
const ester = C.graph(),
  e = C.chain(ester, 2);
C.addCarbonyl(ester, e[0]);
const o = C.attach(ester, e[0], 'O');
C.attach(ester, o, 'C');
assert.deepEqual(kinds(ester), { ester: 1 });
const hydrazine = C.graph(),
  h = C.ring(hydrazine, 6, true),
  n = C.attach(hydrazine, h[0], 'N');
C.attach(hydrazine, n, 'N');
assert.deepEqual(kinds(hydrazine), { hydrazine: 1, aromatic: 1 });
assert.throws(() => F.detect(hydrazine), 'Strict single-group game detector must remain unchanged');
const alkane = C.graph();
C.chain(alkane, 5);
assert.deepEqual(kinds(alkane), {});
// All existing reference structures must be supported, including aromatic,
// polyfunctional, repeated and fused groups. Counts cannot depend on atom IDs.
for (const f of fixtures) {
  const expected = kinds(f.molecule),
    m = f.molecule,
    permutation = m.atoms.map((_, i) => m.atoms.length - 1 - i),
    map = Object.fromEntries(permutation.map((old, i) => [old, i])),
    reordered = {
      ...m,
      atoms: permutation.map((i) => m.atoms[i]),
      bonds: m.bonds.map((b) => ({ ...b, a: map[b.a], b: map[b.b] })),
      rings: m.rings.map((r) => ({ ...r, ids: r.ids.map((i) => map[i]) }))
    };
  assert.deepEqual(kinds(reordered), expected, f.expected);
}
// Check the new labels against thousands of the actual naming-game graphs.
// Graph identity and canonical names are unchanged after reference cleanup.
const samples = process.env.ORGANIK_HINT_SAMPLES || path.join(out, 'generated-samples.jsonl'),
  lines = [];
let generated = 0;
if (fs.existsSync(samples))
  for (const line of fs.readFileSync(samples, 'utf8').trim().split('\n')) {
    const q = JSON.parse(line),
      rows = F.groupSummary(q.molecule);
    assert.equal(C.name(q.molecule).name, q.name);
    assert.equal(C.fingerprint(q.molecule) + (q.molecule.stereo ? '|' + q.molecule.stereo.type : ''), q.key);
    assert(rows.every((r) => r.count > 0));
    lines.push(JSON.stringify({ molecule: q.molecule, rows, name: q.name }));
    generated++;
  }
fs.writeFileSync(path.join(out, 'hint-samples.jsonl'), lines.join('\n'));
const report = {
  fixtures: fixtures.length,
  generated,
  compositeGroupsNotDoubleCounted: true,
  phenolDistinctFromAlcohol: true,
  multipleAndRepeatedGroups: true,
  hydrazineSupported: true,
  atomOrderInvariant: true,
  namingNamesAndIdentitiesUnchanged: true
};
fs.writeFileSync(path.join(out, 'naming-hint-result.json'), JSON.stringify(report, null, 2));
console.log(report);

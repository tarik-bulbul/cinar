const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js'),
  out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(out, { recursive: true });
let checks = 0;
const yes = (m, input) => {
    assert(C.answer(C.name(m), input), 'Rejected: ' + input);
    checks++;
  },
  no = (m, input) => {
    assert(!C.answer(C.name(m), input), 'Accepted: ' + input);
    checks++;
  };
function ether(n, pos = 0, aromatic = false, tail = 1) {
  const m = C.graph();
  m.topic = 'ether';
  const c = aromatic ? C.ring(m, n, true) : C.chain(m, n),
    o = C.attach(m, c[pos], 'O'),
    r = C.chain(m, tail);
  C.bond(m, o, r[0]);
  return m;
}
const reported = ether(7);
assert.equal(C.formula(reported), 'C8H18O');
assert.equal(C.name(reported).name, '1-metoksiheptan');
checks += 2;
yes(reported, '1 metoksi heptan');
no(reported, 'metoksi heptan');
no(reported, '2-metoksiheptan');
assert.equal(C.answerIssue(C.name(reported), 'metoksi heptan').kind, 'missing-locant');
assert.equal(C.answerIssue(C.name(reported), '2-metoksiheptan'), null);
checks += 2;
const earlier = ether(6, 0, true, 3);
assert.equal(C.name(earlier).name, 'propoksibenzen');
checks++;
yes(earlier, '1-propoksi benzen');
yes(earlier, 'propoksibenzen');
no(earlier, '2-propoksibenzen');
// All positional ethers: an omitted necessary position cannot become a
// default 1, and no distinct positional isomer may pass.
for (let n = 3; n <= 10; n++)
  for (let pos = 0; pos < Math.ceil(n / 2); pos++) {
    const m = ether(n, pos),
      q = C.name(m);
    yes(m, q.name);
    no(m, 'metoksi' + C.ROOTS[n] + 'an');
    assert.equal(C.answerIssue(q, 'metoksi' + C.ROOTS[n] + 'an').kind, 'missing-locant');
    checks++;
    for (let other = 0; other < Math.ceil(n / 2); other++)
      if (other !== pos) no(m, other + 1 + '-metoksi' + C.ROOTS[n] + 'an');
  }
for (const n of [1, 2]) {
  const m = ether(n);
  yes(m, C.name(m).name);
  yes(m, '1-metoksi' + C.ROOTS[n] + 'an');
  no(m, '2-metoksi' + C.ROOTS[n] + 'an');
}
// Homogeneous ring + one detachable group: explicit 1 is redundant.
for (let n = 3; n <= 8; n++)
  for (const kind of ['F', 'Cl', 'Br', 'I', 'alkyl', 'nitro', 'ether']) {
    const m = C.graph(),
      r = C.ring(m, n);
    m.topic = 'cyclic';
    if (kind === 'alkyl') C.addAlkyl(m, r[0], 1);
    else if (kind === 'nitro') C.addNitro(m, r[0]);
    else if (kind === 'ether') {
      const o = C.attach(m, r[0], 'O');
      C.attach(m, o, 'C');
      m.topic = 'ether';
    } else C.attach(m, r[0], kind);
    const q = C.name(m);
    yes(m, q.name);
    yes(m, '1-' + q.name);
    no(m, '2-' + q.name);
  }
for (const kind of ['F', 'Cl', 'alkyl', 'nitro', 'ether']) {
  const m = C.graph(),
    r = C.ring(m, 6, true);
  m.topic = 'aromatic';
  if (kind === 'alkyl') C.addAlkyl(m, r[0], 2);
  else if (kind === 'nitro') C.addNitro(m, r[0]);
  else if (kind === 'ether') {
    const o = C.attach(m, r[0], 'O');
    C.attach(m, o, 'C');
    m.topic = 'ether';
  } else C.attach(m, r[0], kind);
  yes(m, '1-' + C.name(m).name);
}
// Multiple groups keep their relative positions. A wrong listed number is
// never treated as a missing number or dropped from the answer.
const di = C.graph(),
  dr = C.ring(di, 6, true);
di.topic = 'aromatic';
C.attach(di, dr[0], 'Cl');
C.attach(di, dr[2], 'Cl');
no(di, 'diklorobenzen');
no(di, '1,2-diklorobenzen');
yes(di, '1,3-diklorobenzen');
assert.equal(C.answerIssue(C.name(di), '1-diklorobenzen').kind, 'missing-locant');
assert.equal(C.answerIssue(C.name(di), '1,2-diklorobenzen'), null);
checks += 2;
// Mononuclear and completely, identically substituted parents can omit
// outer locants; internal radical locants and multiplicity stay intact.
for (const n of [1, 2, 3, 4]) {
  const m = C.graph();
  C.chain(m, 1);
  for (let i = 0; i < n; i++) C.attach(m, 0, 'Cl');
  yes(m, (n > 1 ? ['', '', 'di', 'tri', 'tetra'][n] : '') + 'klorometan');
}
const full = C.graph(),
  fr = C.ring(full, 6, true);
full.topic = 'aromatic';
for (const c of fr) C.attach(full, c, 'Cl');
yes(full, 'hekzaklorobenzen');
no(full, 'pentaklorobenzen');
for (const group of ['alcohol', 'amine'])
  for (const n of [1, 2]) {
    const m = C.graph(),
      c = C.chain(m, n);
    m.topic = group === 'amine' ? 'nitrogen' : group;
    group === 'alcohol' ? C.addOH(m, c[0]) : C.attach(m, c[0], 'N');
    const end = group === 'alcohol' ? 'ol' : 'amin';
    yes(m, C.ROOTS[n] + 'an-1-' + end);
    yes(m, '1-' + C.ROOTS[n] + 'an' + end);
    no(m, C.ROOTS[n] + 'an-2-' + end);
  }
const phenol = C.graph(),
  pr = C.ring(phenol, 6, true);
phenol.topic = 'aromatic';
C.addOH(phenol, pr[0]);
yes(phenol, '1-hidroksibenzen');
no(phenol, '1-fenol');
const amine = C.graph(),
  ar = C.ring(amine, 6);
amine.topic = 'cyclic';
C.attach(amine, ar[0], 'N');
yes(amine, 'siklohekzanamin');
yes(amine, 'siklohekzan-1-amin');
for (const group of ['alcohol', 'ketone', 'alkene', 'alkyne']) {
  const m = C.graph(),
    c = C.chain(m, 6);
  m.topic = group;
  let input;
  if (group === 'alcohol') {
    C.addOH(m, c[1]);
    input = 'hekzanol';
  } else if (group === 'ketone') {
    C.addCarbonyl(m, c[1]);
    input = 'hekzanon';
  } else {
    m.bonds[1].order = group === 'alkene' ? 2 : 3;
    input = 'hekz' + (group === 'alkene' ? 'en' : 'in');
  }
  no(m, input);
  assert.equal(C.answerIssue(C.name(m), input).kind, 'missing-locant');
  checks++;
}
assert.equal(C.answerIssue(C.name(reported), 'metoksi oktan'), null);
assert.equal(C.answerIssue(C.name(reported), ''), null);
checks += 2;
// Reordering stored atom IDs must not alter symmetry-based acceptance.
const original = JSON.stringify(earlier);
for (let shift = 0; shift < earlier.atoms.length; shift++) {
  const ids = earlier.atoms.map((_, i) => (i + shift) % earlier.atoms.length).reverse(),
    map = new Map(ids.map((id, i) => [id, i]));
  const m = {
    ...earlier,
    atoms: ids.map((i) => earlier.atoms[i]),
    bonds: earlier.bonds.map((b) => ({ ...b, a: map.get(b.a), b: map.get(b.b) })),
    rings: earlier.rings.map((r) => ({ ...r, ids: r.ids.map((i) => map.get(i)) }))
  };
  yes(m, '1-propoksibenzen');
}
assert.equal(JSON.stringify(earlier), original);
checks++;
const report = {
  checks,
  reportedMissingPositionExplained: true,
  necessaryPositionsPreserved: true,
  earlierRedundantOneAccepted: true,
  optionalPositionsDerivedFromParentGraph: true,
  positionIsomersRejected: true,
  multipleGroupsProtected: true,
  partialLocantListsExplained: true,
  mononuclearAndCompleteSubstitution: true,
  suffixAndBondCases: true,
  atomOrderIndependent: true,
  noGraphMutation: true,
  errors: []
};
fs.writeFileSync(path.join(out, 'locants-result.json'), JSON.stringify(report, null, 2));
console.log(report);

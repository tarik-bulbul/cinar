const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js'),
  makeReported = require('./retained-prefix-fixture.cjs');
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(out, { recursive: true });
let checks = 0;
const accepts = (q, text) => {
  assert(C.answer(q, text), 'Rejected: ' + text);
  checks++;
};
const rejects = (q, text) => {
  assert(!C.answer(q, text), 'Accepted invalid name: ' + text);
  checks++;
};
function iso(m, anchor) {
  const i = C.attach(m, anchor, 'C');
  C.attach(m, i, 'C');
  C.attach(m, i, 'C');
  return i;
}
const m = makeReported(C),
  q = C.name(m),
  preferred = '4-kloro-2-floro-2-metil-5-(propan-2-il)siklohekzan-1-ol';
assert.equal(C.formula(m), 'C10H18ClFO');
assert.equal(q.name, preferred);
checks += 2;
for (const text of [
  preferred,
  '4-kloro-2-floro-5-izopropil-2-metilsiklohekzan-1-ol',
  '4-kloro-2-floro-5-izopropil-2-metilsiklohekzanol',
  '4 kloro 2 floro 5 izopropil 2 metil sikloheksanol',
  '4 KLORO 2 FLORO 5 İZOPROPİL 2 METİL SİKLOHEKSANOL',
  '4-kloro-2-floro-2-metil-5-(1-metiletil)siklohekzan-1-ol',
  '4-kloro-2-floro-2-metil-5-(propan-2-il)siklohekzanol'
])
  accepts(q, text);
for (const text of [
  '4-kloro-2-floro-2-metil-5-izopropilsiklohekzanol',
  '2-floro-4-kloro-5-izopropil-2-metilsiklohekzanol',
  '4-kloro-2-floro-5-propil-2-metilsiklohekzanol',
  '3-kloro-2-floro-5-izopropil-2-metilsiklohekzanol',
  '4-kloro-2-floro-2-metilsiklohekzanol',
  '4-kloro-2-floro-5-izopropil-2-metilsiklohekzan-2-ol'
])
  rejects(q, text);
// Retained prefixes can change the alphabetical numbering tie-break. Both
// the parent direction and prefix order must be recomputed, not replaced.
const a = C.graph(),
  chain = C.chain(a, 8);
iso(a, chain[3]);
C.addNitro(a, chain[4]);
const aq = C.name(a);
assert.equal(aq.name, '4-nitro-5-(propan-2-il)oktan');
checks++;
accepts(aq, '4-izopropil-5-nitrooktan');
accepts(aq, '4-(1-metiletil)-5-nitrooktan');
rejects(aq, '5-izopropil-4-nitrooktan');
const ring = C.graph(),
  r = C.ring(ring, 6);
ring.topic = 'cyclic';
C.addOH(ring, r[0]);
C.attach(ring, r[1], 'C');
iso(ring, r[5]);
const rq = C.name(ring);
assert.equal(rq.name, '2-metil-6-(propan-2-il)siklohekzan-1-ol');
checks++;
accepts(rq, '2-izopropil-6-metilsiklohekzan-1-ol');
rejects(rq, '6-izopropil-2-metilsiklohekzan-1-ol');
const aromatic = C.graph(),
  ar = C.ring(aromatic, 6, true);
aromatic.topic = 'aromatic';
C.attach(aromatic, ar[0], 'C');
iso(aromatic, ar[3]);
const arq = C.name(aromatic);
assert.equal(arq.name, '1-metil-4-(propan-2-il)benzen');
checks++;
accepts(arq, '1-izopropil-4-metilbenzen');
rejects(arq, '4-izopropil-1-metilbenzen');
const repeated = C.graph(),
  rr = C.ring(repeated, 6);
repeated.topic = 'cyclic';
C.addOH(repeated, rr[0]);
iso(repeated, rr[1]);
iso(repeated, rr[3]);
const repeatedQ = C.name(repeated);
assert.equal(repeatedQ.name, '2,4-di(propan-2-il)siklohekzan-1-ol');
checks++;
accepts(repeatedQ, '2,4-diizopropilsiklohekzan-1-ol');
accepts(repeatedQ, '2,4-bis(1-metiletil)siklohekzan-1-ol');
rejects(repeatedQ, '2,4-bis(propan-2-il)siklohekzan-1-ol');
// tert- is excluded from alphabetic order. Its systematic alternatives can
// change the numbering tie-break, so all variants need a new parent choice.
const tert = C.graph(),
  tr = C.ring(tert, 6);
tert.topic = 'cyclic';
C.addOH(tert, tr[0]);
C.attach(tert, tr[2], 'Cl');
const tc = C.attach(tert, tr[4], 'C');
for (let i = 0; i < 3; i++) C.attach(tert, tc, 'C');
const tq = C.name(tert);
assert.equal(tq.name, '3-kloro-5-(1,1-dimetiletil)siklohekzan-1-ol');
checks++;
for (const text of [
  '3-ter-bütil-5-klorosiklohekzan-1-ol',
  '3 tert bütil 5 kloro sikloheksanol',
  '3-tersiyer-bütil-5-klorosiklohekzanol',
  '3-kloro-5-(2-metilpropan-2-il)siklohekzan-1-ol'
])
  accepts(tq, text);
rejects(tq, '3-kloro-5-ter-bütilsiklohekzan-1-ol');
// One name may use a retained prefix while another uses its systematic form.
const mixed = C.graph(),
  mr = C.ring(mixed, 6);
mixed.topic = 'cyclic';
C.addOH(mixed, mr[0]);
iso(mixed, mr[1]);
const mt = C.attach(mixed, mr[3], 'C');
for (let i = 0; i < 3; i++) C.attach(mixed, mt, 'C');
C.attach(mixed, mr[5], 'Cl');
const mq = C.name(mixed);
accepts(mq, '4-ter-bütil-2-kloro-6-(propan-2-il)siklohekzan-1-ol');
accepts(mq, '4-ter-bütil-2-kloro-6-izopropilsiklohekzan-1-ol');
// Basic alkyl/cycloalkyl endings are structural synonyms. Every other group
// and every required substituent/free-valence locant must remain in the name.
const cyclo = C.graph(),
  cy = C.ring(cyclo, 6),
  cychain = C.chain(cyclo, 8);
C.bond(cyclo, cychain[3], cy[0]);
const cyq = C.name(cyclo);
assert.equal(cyq.name, '4-siklohekziloktan');
checks++;
for (const text of ['4-sikloheksaniloktan', '4-(sikloheksan-1-il)oktan', '4 sikloheksil oktan']) accepts(cyq, text);
rejects(cyq, '3-sikloheksaniloktan');
rejects(cyq, '4-siklopentaniloktan');
C.attach(cyclo, cy[1], 'Cl');
const decoratedCy = C.name(cyclo);
accepts(decoratedCy, '4-(2-klorosikloheksan-1-il)oktan');
rejects(decoratedCy, '4-sikloheksaniloktan');
rejects(decoratedCy, '4-(3-klorosikloheksan-1-il)oktan');
const propyl = C.graph(),
  pc = C.chain(propyl, 8);
C.addAlkyl(propyl, pc[3], 3);
const pq = C.name(propyl);
assert.equal(pq.name, '4-propiloktan');
checks++;
accepts(pq, '4-(propan-1-il)oktan');
rejects(pq, '4-propaniloktan');
rejects(pq, '4-(propan-2-il)oktan');
const methyl = C.graph(),
  mc = C.chain(methyl, 5);
C.attach(methyl, mc[1], 'C');
accepts(C.name(methyl), '2-metanilpentan');
const ethyl = C.graph(),
  ec = C.chain(ethyl, 7);
C.addAlkyl(ethyl, ec[2], 2);
const eq = C.name(ethyl);
accepts(eq, '3-(etan-1-il)heptan');
rejects(eq, '3-etanilheptan');
// Obsolete radical prefixes stay out of accepted answers; a compound's
// existing traditional/class name still appears as information.
for (const kind of ['iso', 'sec', 'neo']) {
  const legacy = C.graph(),
    lr = C.ring(legacy, 6);
  legacy.topic = 'cyclic';
  let root = C.attach(legacy, lr[0], 'C');
  if (kind === 'sec') {
    C.attach(legacy, root, 'C');
    C.attach(legacy, C.attach(legacy, root, 'C'), 'C');
  } else {
    root = C.attach(legacy, root, 'C');
    for (let i = 0; i < (kind === 'iso' ? 2 : 3); i++) C.attach(legacy, root, 'C');
  }
  const lq = C.name(legacy);
  accepts(lq, lq.name);
  rejects(lq, { iso: 'izobütilsiklohekzan', sec: 'sek-bütilsiklohekzan', neo: 'neopentilsiklohekzan' }[kind]);
  assert(lq.aliases.every((s) => !/(?:izobütil|sekonder|neopentil)/.test(s)));
  checks++;
}
const info = C.graph(),
  ic = C.chain(info, 3);
C.attach(info, ic[1], 'C');
const io = C.attach(info, ic[0], 'O');
C.attach(info, io, 'C');
info.topic = 'ether';
const iq = C.name(info);
assert(iq.commonNames.includes('izobütil metil eter'));
checks++;
rejects(iq, 'izobütil metil eter');
// A substituted group cannot be shortened to plain isopropyl.
const decorated = C.graph(),
  dr = C.ring(decorated, 6);
decorated.topic = 'cyclic';
const di = iso(decorated, dr[0]);
C.attach(decorated, C.adj(decorated, di).find((x) => x.id !== dr[0]).id, 'F');
const dq = C.name(decorated);
assert(dq.name.includes('floro'));
assert(dq.aliases.every((s) => !s.includes('izopropil')));
checks += 2;
rejects(dq, 'izopropilsiklohekzan');
// Internal compound-substituent names keep their systematic prefixes.
const compound = C.graph(),
  cr = C.ring(compound, 6);
compound.topic = 'cyclic';
const branch = C.addAlkyl(compound, cr[0], 6);
iso(compound, branch[2]);
const cq = C.name(compound);
assert(cq.name.includes('propan-2-il'));
assert(cq.aliases.every((s) => !s.includes('izopropil')));
checks += 2;
// The optional implicit OH locant applies only to one OH on a saturated ring.
const diol = C.graph(),
  dor = C.ring(diol, 6);
diol.topic = 'cyclic';
C.addOH(diol, dor[0]);
C.addOH(diol, dor[2]);
rejects(C.name(diol), 'siklohekzandiol');
const unsat = C.graph(),
  ur = C.ring(unsat, 6);
unsat.topic = 'cyclic';
C.addOH(unsat, ur[0]);
unsat.bonds[2].order = 2;
C.attach(unsat, ur[4], 'C');
rejects(C.name(unsat), '5-metilsiklohekz-3-enol');
// Renaming is independent of stored atom IDs and does not mutate the graph.
const before = JSON.stringify(m);
for (let shift = 0; shift < m.atoms.length; shift++) {
  const order = m.atoms.map((_, i) => (i + shift) % m.atoms.length).reverse(),
    map = new Map(order.map((id, i) => [id, i]));
  const reordered = {
    ...m,
    atoms: order.map((i) => m.atoms[i]),
    bonds: m.bonds.map((b) => ({ ...b, a: map.get(b.a), b: map.get(b.b) })),
    rings: m.rings.map((r) => ({ ...r, ids: r.ids.map((i) => map.get(i)) }))
  };
  assert.equal(C.name(reordered).name, preferred);
  accepts(C.name(reordered), '4 kloro 2 floro 5 izopropil 2 metil sikloheksanol');
}
assert.equal(JSON.stringify(m), before);
assert.deepEqual(q.commonNames, []);
checks += 2;
const result = {
  checks,
  reportedAnswerAccepted: true,
  reportedPreferredNameUnchanged: true,
  retainedPrefixesReordered: true,
  parentNumberingRecomputed: true,
  tertButylAndSystematicAlternatives: true,
  cycloalkylAndAlkylSynonyms: true,
  acyclicFreeValenceLocantsPreserved: true,
  mixedValidPrefixForms: true,
  simpleVersusCompoundMultipliers: true,
  obsoletePrefixesRejected: true,
  commonNamesPreservedAsInformation: true,
  repeatedGroups: true,
  decoratedAndCompoundGroupsProtected: true,
  wrongIsomersRejected: true,
  implicitRingAlcoholLocantRestricted: true,
  atomOrderIndependent: true
};
fs.writeFileSync(path.join(out, 'retained-prefix-result.json'), JSON.stringify(result, null, 2));
console.log(result);

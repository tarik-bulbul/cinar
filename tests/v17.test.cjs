/* 1.7: compound prefixes on one-carbon parents, chain choice and answer reading. */
const assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js'),
  F = require('../app/src/main/assets/functional-chemistry.js');
let checks = 0;
const q = (m) => ({ ...C.name(m), molecule: m });
const is = (m, name) => {
  const x = q(m);
  assert.equal(x.name, name);
  checks++;
  return x;
};
const yes = (x, ...a) =>
    a.forEach((t) => {
      assert(C.answer(x, t), 'Rejected ' + t + ' for ' + x.name);
      checks++;
    }),
  no = (x, ...a) =>
    a.forEach((t) => {
      assert(!C.answer(x, t), 'Accepted ' + t + ' for ' + x.name);
      checks++;
    });
function ch(n, topic) {
  const m = C.graph();
  m.topic = topic || 'halo';
  return { m, c: C.chain(m, n) };
}
// The reported question.
{
  const { m, c } = ch(4, 'ester');
  C.addCarbonyl(m, c[0]);
  C.attach(m, C.attach(m, c[0], 'O'), 'C');
  C.attach(m, c[1], 'I');
  C.attach(m, C.attach(m, c[1], 'C'), 'Br');
  const x = is(m, 'metil 2-(bromometil)-2-iyodobütanoat');
  yes(
    x,
    'metil 2 bromo metil 2 iyodo bütanoat',
    'metil 2-(1-bromometil)-2-iyodobütanoat',
    'METİL 2 BROMOMETİL 2 İYODO BUTANOAT',
    'metil 2 bromometl 2 iyodo butanoat',
    'metil 2 bromometil 2 iodo butanoat',
    '2-(bromometil)-2-iyodobütanoik asit metil esteri'
  );
  no(
    x,
    'metil 2 bromo 2 iyodobütanoat',
    'etil 2 bromometil 2 iyodo bütanoat',
    'metil 3 bromometil 2 iyodo bütanoat',
    'metil 2 klorometil 2 iyodo bütanoat',
    'metil 2 bromoetil 2 iyodo bütanoat',
    'metil 2 iyodo 2 bromometil bütanoat'
  );
  assert(x.aliases.every((a) => !/1-bromometil/.test(a)));
  assert.equal(new Set([x.name, ...x.aliases].map(C.key)).size, x.aliases.length + 1);
  checks += 2;
}
{
  const { m, c } = ch(5);
  for (let i = 0; i < 2; i++) C.attach(m, C.attach(m, c[2], 'C'), 'Cl');
  const x = is(m, '3,3-bis(klorometil)pentan');
  no(x, '3-(diklorometil)pentan');
}
{
  const { m, c } = ch(1);
  C.attach(m, c[0], 'Cl');
  C.attach(m, c[0], 'Cl');
  yes(is(m, 'diklorometan'), '1,1-diklorometan');
}
{
  const { m, c } = ch(1);
  C.attach(m, c[0], 'Cl');
  C.attach(m, c[0], 'Br');
  is(m, 'bromoklorometan');
}
{
  const { m, c } = ch(2, 'alcohol');
  C.addOH(m, c[0]);
  C.attach(m, c[1], 'Cl');
  yes(is(m, '2-kloroetan-1-ol'), '2-kloroetanol');
}
{
  const { m, c } = ch(3, 'alkene');
  m.bonds[0].order = 2;
  C.attach(m, c[2], 'Cl');
  yes(is(m, '3-kloroprop-1-en'), '3-kloropropen', '3-kloro-1-propen');
}
{
  const { m } = ch(3, 'alkene');
  m.bonds[0].order = 2;
  yes(is(m, 'propen'), 'prop-1-en', '1-propen');
}
{
  const { m } = ch(6, 'alkyne');
  m.bonds[0].order = 2;
  m.bonds[2].order = 3;
  m.bonds[4].order = 3;
  is(m, 'hekz-1-en-3,5-diin');
}
{
  const m = C.graph();
  m.topic = 'cyclic';
  const r = C.ring(m, 6);
  m.bonds[0].order = 2;
  C.attach(m, r[2], 'C');
  yes(is(m, '3-metilsiklohekz-1-en'), '3-metilsiklohekzen');
}
// Equal chains: the side holding OH / phenyl is no longer preferred blindly.
{
  const { m, c } = ch(4, 'aldehyde');
  C.addCarbonyl(m, c[0]);
  C.addOH(m, c[2]);
  const i = C.attach(m, c[1], 'C');
  C.attach(m, i, 'C');
  C.attach(m, i, 'C');
  yes(is(m, '2-(1-hidroksietil)-3-metilbütanal'), '3-hidroksi-2-(propan-2-il)bütanal');
}
{
  const { m, c } = ch(4, 'ether');
  const o = C.attach(m, c[1], 'O');
  C.addAlkyl(m, o, 4);
  yes(is(m, '1-(bütan-2-iloksi)bütan'), '2-bütoksibütan');
}
// An ether oxygen must not vanish from an accepted answer.
{
  const { m, c } = ch(3, 'ether');
  C.attach(m, C.attach(m, c[1], 'O'), 'C');
  const x = is(m, '2-metoksipropan');
  no(x, '2-metilpropan');
}
{
  const { m, c } = ch(2);
  C.attach(m, c[0], 'Cl');
  yes(is(m, 'kloroetan'), 'etil klorür');
}
// Lactic acid has one COOH; hydroxymalonic acid must not share its name.
{
  const { m, c } = ch(3, 'acid');
  C.acidAt(m, c[0]);
  C.addOH(m, c[1]);
  yes(q(m), 'laktik asit');
  C.acidAt(m, c[2]);
  no(q(m), 'laktik asit');
}
// Slips are forgiven; other real names are not.
{
  const { m, c } = ch(5, 'alkane');
  C.attach(m, c[1], 'C');
  const x = q(m);
  yes(x, '2 metl pentan', '2 metil pentn'.replace('pentn', 'penttan'), '2metilpnetan');
  no(x, '2 etil pentan', '2 metil penten', '2 metil pentin', '2 metil hekzan', '3 metil pentan', '2 metil pentn');
}
{
  const { m, c } = ch(5, 'alkane');
  C.attach(m, c[1], 'C');
  C.attach(m, c[1], 'C');
  yes(q(m), '2 2 dimetil pentan', '2.2 dimetilpentan');
  no(q(m), '2 dimetil pentan', '2 2 metil pentan');
}
{
  const m = C.graph();
  m.topic = 'aromatic';
  const r = C.ring(m, 6, true);
  C.attach(m, r[0], 'C');
  C.attach(m, r[1], 'C');
  yes(q(m), 'o-ksilen', 'orto ksilen');
  no(q(m), 'm-ksilen', 'p ksilen');
}
for (const [k, good, bad] of [
  ['ester', ['ester', 'estr'], ['eter', 'etr']],
  ['alcohol', ['alkol', 'hidroksl'], ['alken', 'alkn']],
  ['alkene', ['alken'], ['alkin', 'alkn', 'alkan']],
  ['ketone', ['keton', 'ketonn'], ['aldehit']]
]) {
  for (const t of good) {
    assert(F.answer({ functionalGroup: k }, t), k + ' ' + t);
    checks++;
  }
  for (const t of bad) {
    assert(!F.answer({ functionalGroup: k }, t), k + ' ' + t);
    checks++;
  }
}
// Shortened names must not become ambiguous.
{
  const { m, c } = ch(4, 'ketone');
  C.addCarbonyl(m, c[0]);
  m.sidePhenyl = C.addPhenyl(m, c[0])[0];
  no(q(m), '1-fenilbütanon');
}
{
  const { m, c } = ch(3, 'acid');
  C.acidAt(m, c[0]);
  C.acidAt(m, c[2]);
  C.attach(m, c[1], 'Br');
  C.attach(m, c[1], 'C');
  no(is(m, '2-bromo-2-metilpropandioik asit'), 'bromometilpropandioik asit');
}
console.log({ checks });

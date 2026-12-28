const fs = require('fs'),
  vm = require('vm'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js'),
  window = { Chem: C };
vm.runInNewContext(fs.readFileSync(__dirname + '/../app/src/main/assets/render.js', 'utf8'), { window });
const D = window.Draw,
  fixtures = JSON.parse(fs.readFileSync(__dirname + '/fixtures.json', 'utf8'));
for (const f of fixtures) {
  const q = { ...C.name(f.molecule), molecule: f.molecule };
  for (const mode of ['semi', 'skeletal']) {
    const svg = D.svg(q, { mode, numbers: true });
    assert(!/NaN|Infinity|undefined/.test(svg), f.expected);
    assert(svg.includes('viewBox='));
  }
}
for (const type of ['cis', 'trans']) {
  const m = C.graph(),
    ids = C.chain(m, 4);
  m.bonds[1].order = 2;
  m.topic = 'alkene';
  m.stereo = { type, between: [ids[1], ids[2]] };
  const q = { ...C.name(m), molecule: m },
    svg = D.svg(q, { mode: 'semi' }),
    p = D.layout(q).pos;
  const labels = [...svg.matchAll(/<text[^>]*>([^<]*)<\/text>/g)].map((m) => m[1]);
  assert.equal(labels.filter((t) => t === 'CH₃').length, 2);
  assert.equal(labels.filter((t) => t === 'C').length, 2);
  assert.equal(labels.filter((t) => t === 'H').length, 2);
  assert.equal(labels.filter((t) => t === 'CH').length, 0, 'A geometric H must not be counted twice');
  const left = p[ids[0]].y - p[ids[1]].y,
    right = p[ids[3]].y - p[ids[2]].y;
  assert.equal(Math.sign(left) === Math.sign(right), type === 'cis', 'Incorrect double-bond geometry');
}
console.log(
  JSON.stringify(
    { referenceDrawings: fixtures.length * 2, cisTransHydrogens: true, cisTransGeometry: true, errors: [] },
    null,
    2
  )
);

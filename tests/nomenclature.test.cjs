/* IUPAC regressions: independently specified expected orders and names.
 */
const fs = require('fs'),
  path = require('path'),
  assert = require('node:assert/strict');
const C = require('../app/src/main/assets/chemistry.js');
let checks = 0;
function equal(actual, expected, message) {
  assert.deepEqual(actual, expected, message);
  checks++;
}
equal(
  ['fenil', 'metil', 'etil', 'kloro', 'floro', 'bromo', 'nitro', 'amino', 'hidroksi', 'iyodo'].sort(C.prefixCompare),
  ['amino', 'bromo', 'kloro', 'etil', 'floro', 'hidroksi', 'iyodo', 'metil', 'nitro', 'fenil'],
  'Use international names, not Turkish spellings'
);
equal(
  C.prefixName([
    { loc: 3, name: 'etil' },
    { loc: 2, name: 'kloro' }
  ]),
  '2-kloro-3-etil'
);
equal(
  C.prefixName([
    { loc: 5, name: 'siklohekzil' },
    { loc: 2, name: 'metil' }
  ]),
  '5-siklohekzil-2-metil'
);
equal(
  C.prefixName([
    { loc: 3, name: 'fenil' },
    { loc: 2, name: 'metil' }
  ]),
  '2-metil-3-fenil'
);
equal(
  C.prefixName([
    { loc: 5, name: 'etil' },
    { loc: 2, name: 'metil' },
    { loc: 4, name: 'metil' }
  ]),
  '5-etil-2,4-dimetil'
);
equal(
  C.prefixName([
    { loc: 5, name: 'etil' },
    { loc: 7, name: '2,4-dimetilpentil' }
  ]),
  '7-(2,4-dimetilpentil)-5-etil',
  'Internal di is part of a compound substituent'
);
equal(
  C.prefixName([
    { loc: 3, name: '1,1-dimetiletil' },
    { loc: 5, name: 'etil' },
    { loc: 6, name: '1,1-dimetiletil' }
  ]),
  '3,6-bis(1,1-dimetiletil)-5-etil'
);
equal(
  ['2-metilbütil', '1-metilbütil'].sort(C.prefixCompare),
  ['1-metilbütil', '2-metilbütil'],
  'Internal locants break identical-letter ties'
);
equal(
  ['10-metildekil', '2-metildekil'].sort(C.prefixCompare),
  ['2-metildekil', '10-metildekil'],
  'Compare locants numerically'
);
equal(['tersiyer bütil', 'bütil', 'izopropil'].sort(C.prefixCompare), ['bütil', 'tersiyer bütil', 'izopropil']);
// Collation must not depend on a WebView's locale/collation implementation.
const native = String.prototype.localeCompare;
try {
  String.prototype.localeCompare = () => {
    throw Error('Locale collation is forbidden');
  };
  equal(
    C.prefixName([
      { loc: 4, name: 'etil' },
      { loc: 1, name: 'kloro' }
    ]),
    '1-kloro-4-etil'
  );
} finally {
  String.prototype.localeCompare = native;
}
const fixtures = JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures.json')));
function q(expected) {
  const f = fixtures.find((f) => f.expected === expected);
  assert(f, 'Missing fixture ' + expected);
  return { ...C.name(f.molecule), molecule: f.molecule };
}
for (const [canonical, common] of [
  ['propan-2-on', 'aseton'],
  ['etanol', 'etil alkol'],
  ['2-metilpropan', 'izobütan'],
  ['eten', 'etilen'],
  ['propen', 'propilen'],
  ['etin', 'asetilen'],
  ['metoksibenzen', 'anisol'],
  ['metil etanoat', 'metil asetat'],
  ['difenilmetanon', 'benzofenon'],
  ['2-metilfenol', 'o-krezol']
]) {
  assert(q(canonical).commonNames.includes(common), canonical + ' must expose ' + common);
  checks++;
}
// Compounds without a known traditional/class name must not be assigned one.
equal(q('1-kloro-4-metoksibenzen').commonNames, []);
assert(!C.answer(q('1-kloro-4-metoksibenzen'), 'metil fenil eter'), 'A halogen must not disappear from an ether alias');
checks++;
assert(!C.answer(q('1-feniletan-1-on'), 'fenil metil keton'), 'Functional class names also use international order');
checks++;
assert(C.answer(q('1-feniletan-1-on'), 'metil fenil keton'));
checks++;
assert(C.answer(q('bütan-2-on'), '  BÜTAN 2 ON  '));
checks++;
assert(C.answer(q('propan-2-ol'), '2PROPANOL'));
checks++;
assert(!C.answer(q('propan-2-ol'), 'propan1ol'));
checks++;
assert(!C.answer(q('3-metilsiklopent-1-en'), 'metilsiklopent-1-en'), 'A cyclic alkene substituent locant is essential');
checks++;
// Changing a drawn methyl into chloromethyl must change the name.
const m = C.graph(),
  c = C.chain(m, 7),
  branch = C.addAlkyl(m, c[3], 1)[0];
C.attach(m, branch, 'Cl');
assert(C.name(m).name.includes('klorometil'));
assert(!C.answer(C.name(m), '4-metilheptan'));
checks++;
// Keep both suffix groups in old-placement aliases of an unsaturated dialdehyde.
const d = C.graph(),
  ids = C.chain(d, 5);
d.topic = 'aldehyde';
C.addCarbonyl(d, ids[0]);
C.addCarbonyl(d, ids[4]);
d.bonds[1].order = 2;
const dn = C.name(d);
assert(dn.aliases.every((s) => s.includes('dial')));
checks++;
const tie = C.graph(),
  oct = C.chain(tie, 8),
  ip = C.attach(tie, oct[3], 'C');
C.attach(tie, ip, 'C');
C.attach(tie, ip, 'C');
C.addNitro(tie, oct[4]);
const tn = C.name(tie);
assert.equal(tn.name, '4-nitro-5-(propan-2-il)oktan');
assert(!C.answer(tn, '5-izopropil-4-nitrooktan'), 'Changing propan-2-yl to isopropyl changes the numbering tie-break');
checks++;
const out = process.env.ORGANIK_QA_DIR || path.join(__dirname, 'results');
fs.mkdirSync(out, { recursive: true });
const report = {
  checks,
  internationalPrefixOrder: true,
  localeIndependent: true,
  internalMultipliers: true,
  numericTieBreaks: true,
  cyclicAlkeneLocants: true,
  noDroppedGroupAliases: true,
  commonNames: true,
  formatTolerance: true,
  failures: []
};
fs.writeFileSync(path.join(out, 'nomenclature-result.json'), JSON.stringify(report, null, 2));
console.log(JSON.stringify(report, null, 2));

/* Exports generated structures with English names for an independent check. */
const C = require('../app/src/main/assets/chemistry.js');
const D = {
  siklo: 'cyclo',
  met: 'meth',
  et: 'eth',
  prop: 'prop',
  büt: 'but',
  pent: 'pent',
  hekz: 'hex',
  hept: 'hept',
  okt: 'oct',
  non: 'non',
  dek: 'dec',
  undek: 'undec',
  dodek: 'dodec',
  tridek: 'tridec',
  il: 'yl',
  iloksi: 'yloxy',
  oksi: 'oxy',
  an: 'an',
  en: 'en',
  in: 'yn',
  on: 'one',
  ol: 'ol',
  al: 'al',
  amin: 'amine',
  a: 'a',
  di: 'di',
  tri: 'tri',
  tetra: 'tetra',
  penta: 'penta',
  hekza: 'hexa',
  hepta: 'hepta',
  okta: 'octa',
  bis: 'bis',
  tris: 'tris',
  tetrakis: 'tetrakis',
  floro: 'fluoro',
  kloro: 'chloro',
  bromo: 'bromo',
  iyodo: 'iodo',
  nitro: 'nitro',
  amino: 'amino',
  hidroksi: 'hydroxy',
  okso: 'oxo',
  fenil: 'phenyl',
  fenoksi: 'phenoxy',
  benzil: 'benzyl',
  etenil: 'ethenyl',
  izopropil: 'isopropyl',
  izopropoksi: 'isopropoxy',
  ter: 'tert',
  benzen: 'benzene',
  toluen: 'toluene',
  fenol: 'phenol',
  anilin: 'aniline',
  benzaldehit: 'benzaldehyde',
  benzoik: 'benzoic',
  benzoat: 'benzoate',
  oik: 'oic',
  asit: 'acid',
  oat: 'oate',
  karboksilik: 'carboxylic',
  karboksilat: 'carboxylate',
  karbaldehit: 'carbaldehyde',
  naftalin: 'naphthalene',
  bifenil: 'biphenyl',
  fenilhidrazin: 'phenylhydrazine',
  formil: 'formyl',
  karboksi: 'carboxy',
  cis: 'cis',
  trans: 'trans',
  florür: 'fluoride',
  klorür: 'chloride',
  bromür: 'bromide',
  iyodür: 'iodide'
};
const keys = Object.keys(D).sort((a, b) => b.length - a.length);
function word(w) {
  const memo = {};
  const go = (i) => {
    if (i === w.length) return [];
    if (i in memo) return memo[i];
    for (const k of keys)
      if (w.startsWith(k, i)) {
        const r = go(i + k.length);
        if (r) return (memo[i] = [D[k], ...r]);
      }
    return (memo[i] = null);
  };
  const r = go(0);
  return r && r.join('');
}
function english(s) {
  let ok = true;
  let t = s.replace(/\p{L}+/gu, (w) => {
    const e = word(w);
    if (e === null) ok = false;
    return e === null ? w : e;
  });
  if (!ok) return null;
  return t
    .replace(/anon$/, 'anone')
    .replace(/(an|en|yn)(?=$| )/g, '$1e')
    .replace(/(an|en|yn)(?=-[\d,]+-(?:di|tri|carb))/g, '$1e')
    .replace(/(an|en|yn)(?=(?:di|tri)?carboxy|carbald|dioic|dial)/g, '$1e');
}
const N = Number(process.argv[2]) || 300,
  out = [],
  seen = new Set();
let untranslated = 0;
for (const topic of Object.keys(C.TOPICS))
  for (const level of [1, 2, 3])
    for (let i = 0; i < N; i++) {
      let q;
      try {
        q = C.generate(topic, { level, maxC: 10 });
      } catch {
        continue;
      }
      if (seen.has(q.key)) continue;
      seen.add(q.key);
      const names = [];
      for (const [k, n] of [q.name, ...q.aliases].entries()) {
        if (
          k &&
          (q.commonNames.includes(n) ||
            / (?:eter|keton|alkol|asetilen|esteri)$|^[ompz]-|^(?:orto|meta|para)-|toluen|metanil|anizol/.test(n))
        )
          continue;
        const e = english(n);
        if (e) names.push([k === 0, n, e]);
        else untranslated++;
      }
      out.push({ topic, atoms: q.molecule.atoms, bonds: q.molecule.bonds, names });
    }
console.error({ structures: out.length, untranslated });
console.log(JSON.stringify(out));

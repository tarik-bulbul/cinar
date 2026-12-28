/* Selection and repeat handling reuse Chem graphs, generation, naming and
 * FunctionalChem's motif detection. No separate naming algorithm or bank. */
(function (root) {
  'use strict';
  const C = root.Chem,
    F = root.FunctionalChem;
  const GROUPS = {
    alcohol: 'Alkol',
    ether: 'Eter',
    aldehyde: 'Aldehit',
    ketone: 'Keton',
    acid: 'Karboksilik asit',
    ester: 'Ester',
    amine: 'Amin',
    nitro: 'Nitro',
    aromatic: 'Aren · aromatik halka',
    acyl: 'Açil halojenür'
  };
  const pick = (a) => a[Math.floor(Math.random() * a.length)],
    rand = (a, b) => a + Math.floor(Math.random() * (b - a + 1)),
    copy = (m) => JSON.parse(JSON.stringify(m));
  function selection(input = {}) {
    const group = input.group || null;
    if (group && !GROUPS[group]) throw Error('Grup seçimi geçersiz.');
    return { group, halo: input.halo === true, alkene: input.alkene === true, alkyne: input.alkyne === true };
  }
  function matches(m, input) {
    const s = selection(input),
      wanted = [s.group, ...['halo', 'alkene', 'alkyne'].filter((k) => s[k])].filter(Boolean).sort(),
      actual = F.detect(m)
        .map((g) => g.kind)
        .sort();
    return actual.length === wanted.length && actual.every((g, i) => g === wanted[i]);
  }
  function describe(m) {
    C.validate(m);
    const info = F.detect(m).some((g) => g.kind === 'acyl') ? F.describe(m, { acylExamples: true }) : C.name(m);
    return {
      ...info,
      molecule: m,
      key: C.fingerprint(m) + (m.stereo ? '|' + m.stereo.type : ''),
      formula: C.formula(m),
      topic: m.topic,
      rows: F.groupSummary(m)
    };
  }
  function seed(s, attempt) {
    const minimum =
      s.group === 'aromatic' ? 7 : s.alkene && s.alkyne ? 6 : s.alkene || s.alkyne ? 4 : s.group === 'ketone' ? 3 : 1;
    let m, backbone;
    if (attempt < 60) {
      const q = C.generate('alkane', { level: pick([1, 2, 3]), maxC: 10 });
      m = copy(q.molecule);
      backbone = q.chain.slice();
    } else {
      m = C.graph();
      backbone = C.chain(m, rand(8, 10));
    }
    if (backbone.length < minimum || m.rings.length || m.atoms.some((a) => a.element !== 'C'))
      throw Error('Farklı iskelet dene.');
    return { m, backbone };
  }
  function construct(s, attempt) {
    const { m, backbone } = seed(s, attempt),
      protectedAtoms = new Set();
    m.topic = 'alkane';
    const available = (n) => backbone.filter((i) => C.hydrogens(m, i) >= n),
      anchor = (n) => {
        const id = pick(available(n));
        if (id === undefined) throw Error('Grup için yer yok.');
        protectedAtoms.add(id);
        return id;
      };
    if (['acid', 'aldehyde', 'ester', 'acyl'].includes(s.group)) {
      const ends = [backbone[0], backbone[backbone.length - 1]].filter((i) => C.hydrogens(m, i) >= 3),
        id = pick(ends);
      if (id === undefined) throw Error('Uç grup için yer yok.');
      protectedAtoms.add(id);
      if (s.group === 'acid') C.acidAt(m, id);
      else {
        C.addCarbonyl(m, id);
        if (s.group === 'ester') {
          const oxygen = C.attach(m, id, 'O'),
            tail = C.chain(m, rand(1, 3));
          C.bond(m, oxygen, tail[0]);
          m.topic = 'ester';
        } else if (s.group === 'acyl') C.attach(m, id, pick(['F', 'Cl', 'Br', 'I']));
      }
    } else if (s.group === 'ketone') {
      const ids = backbone.slice(1, -1).filter((i) => C.hydrogens(m, i) >= 2),
        id = pick(ids);
      if (id === undefined) throw Error('Keton için yer yok.');
      protectedAtoms.add(id);
      C.addCarbonyl(m, id);
    } else if (s.group === 'alcohol') C.addOH(m, anchor(1));
    else if (s.group === 'amine') C.attach(m, anchor(1), 'N');
    else if (s.group === 'nitro') C.addNitro(m, anchor(1));
    else if (s.group === 'ether') {
      const oxygen = C.attach(m, anchor(1), 'O'),
        tail = C.chain(m, rand(1, 3));
      C.bond(m, oxygen, tail[0]);
      // Unsaturation remains on the larger component; the smaller component is
      // an ordinary alkoxy prefix handled by the shared chain namer.
    } else if (s.group === 'aromatic') {
      const ring = C.addPhenyl(m, anchor(1));
      m.sidePhenyl = ring[0];
    }
    const main = new Set(backbone);
    for (const order of [s.alkyne ? 3 : 0, s.alkene ? 2 : 0].filter(Boolean)) {
      const bonds = m.bonds.filter(
        (b) =>
          b.order === 1 &&
          main.has(b.a) &&
          main.has(b.b) &&
          !protectedAtoms.has(b.a) &&
          !protectedAtoms.has(b.b) &&
          C.hydrogens(m, b.a) >= order - 1 &&
          C.hydrogens(m, b.b) >= order - 1
      );
      const b = pick(bonds);
      if (!b) throw Error('Çoklu bağ için yer yok.');
      b.order = order;
    }
    if (s.halo) {
      const ids = backbone.filter((i) => C.hydrogens(m, i) > 0 && C.adj(m, i).every((a) => a.order === 1));
      const id = pick(ids);
      if (id === undefined) throw Error('Halojen için yer yok.');
      C.attach(m, id, pick(['F', 'Cl', 'Br', 'I']));
    }
    if (s.group === 'ether' && !s.alkene && !s.alkyne) m.topic = 'ether';
    if (!matches(m, s)) throw Error('Özellikler uyuşmuyor.');
    return { ...describe(m), selection: s };
  }
  function generate(input = {}) {
    const s = selection(input);
    for (let attempt = 0; attempt < 120; attempt++) {
      try {
        return construct(s, attempt);
      } catch (e) {}
    }
    throw Error('Örnek oluşturulamadı. Yeniden dene.');
  }
  function random() {
    const choice = rand(0, Object.keys(C.TOPICS).length);
    if (choice === Object.keys(C.TOPICS).length)
      return { ...describe(F.generate('acyl', { level: pick([1, 2, 3]), maxC: 10 }).molecule), selection: null };
    const topic = Object.keys(C.TOPICS)[choice],
      q = C.next({ level: pick([1, 2, 3]), maxC: 10, topics: [topic] });
    return { ...q, rows: F.groupSummary(q.molecule), selection: null };
  }
  function next(input = {}, recent = [], lastKey = null) {
    const isRandom = input.random === true,
      s = isRandom ? null : selection(input),
      avoid = new Set(recent.slice(-60));
    let fallback;
    for (let i = 0; i < 65; i++) {
      const q = isRandom ? random() : generate(s);
      if (q.key === lastKey) continue;
      if (!avoid.has(q.key)) return q;
      fallback = q;
      if (i >= 24 && fallback) return fallback;
    }
    // The small recent window may relax; the feature never exhausts a bank.
    if (fallback) return fallback;
    return isRandom ? random() : generate(s);
  }
  root.ExampleChem = { GROUPS, selection, matches, describe, generate, next };
  if (typeof module !== 'undefined') module.exports = root.ExampleChem;
})(typeof window !== 'undefined' ? window : globalThis);

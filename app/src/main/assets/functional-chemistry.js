/* Functional recognition uses the existing molecular graph, generator,
 * canonical identity, naming and renderer. No compound/question bank. */
(function (root) {
  'use strict';
  const C = root.Chem;
  const GROUPS = {
    alkene: {
      label: 'Alken · çift bağ',
      answers: ['alken', 'çift bağ', 'ikili bağ', 'karbon karbon çift bağı', 'C=C'],
      pattern: 'C=C',
      example: 'CH₂=CH₂ · eten',
      explain: 'İki karbon arasında bir çift bağ bulunur.',
      topic: 'alkene'
    },
    alkyne: {
      label: 'Alkin · üçlü bağ',
      answers: ['alkin', 'üçlü bağ', 'karbon karbon üçlü bağı', 'C≡C'],
      pattern: 'C≡C',
      example: 'HC≡CH · etin (asetilen)',
      explain: 'İki karbon arasında bir üçlü bağ bulunur.',
      topic: 'alkyne'
    },
    aromatic: {
      label: 'Aren · aromatik halka',
      answers: ['aren', 'aromatik', 'aromatik halka', 'benzen halkası', 'aromatik hidrokarbon'],
      pattern: 'Benzen halkası',
      example: 'C₆H₆ · benzen',
      explain:
        'Benzen halkasındaki delokalize bağlar tek bir aren birimi olarak değerlendirilir; üç ayrı alken bağı değildir.',
      topic: 'aromatic'
    },
    halo: {
      label: 'Alkil halojenür · halojen',
      answers: ['alkil halojenür', 'halojenalkan', 'haloalkan', 'halojen', 'halo', 'halojenür'],
      pattern: 'C–X (X: F, Cl, Br, I)',
      example: 'CH₃Cl · klorometan',
      explain: 'Doymuş karbona bağlı bir halojen vardır. Karbonile bağlı halojen ise açil halojenürdür.',
      topic: 'halo'
    },
    alcohol: {
      label: 'Alkol · hidroksil',
      answers: ['alkol', 'hidroksi', 'hidroksil', 'hidroksil grubu', 'OH', '–OH'],
      pattern: 'C–OH',
      example: 'CH₃CH₂OH · etanol',
      explain:
        'OH grubu doymuş karbona bağlıdır. Karboksilik asidin OH kısmı ayrı alkol sayılmaz; aromatik karbona doğrudan bağlı OH fenoldür.',
      topic: 'alcohol'
    },
    ether: {
      label: 'Eter',
      answers: ['eter', 'alkoksi', 'eter grubu'],
      pattern: 'C–O–C',
      example: 'CH₃OCH₃ · metoksimetan',
      explain:
        'Bir oksijen iki karbon bölümünü tek bağlarla birleştirir. Ester içindeki C(=O)–O–C birimi ayrı eter sayılmaz.',
      topic: 'ether'
    },
    aldehyde: {
      label: 'Aldehit · formil',
      answers: ['aldehit', 'aldehid', 'formil', 'aldehit grubu', 'CHO'],
      pattern: '–C(=O)H',
      example: 'CH₃CHO · etanal (asetaldehit)',
      explain: 'Karbonil karbonuna en az bir H bağlıdır. Sadece “karbonil” yazmak aldehit ile ketonu ayırt etmez.',
      topic: 'aldehyde'
    },
    ketone: {
      label: 'Keton',
      answers: ['keton', 'keton grubu', 'keton karbonili'],
      pattern: 'C–C(=O)–C',
      example: 'CH₃COCH₃ · propan-2-on (aseton)',
      explain: 'Karbonil karbonunun iki yanında karbon vardır. Aldehitte ise karbonil karbonuna H bağlıdır.',
      topic: 'ketone'
    },
    acid: {
      label: 'Karboksilik asit · karboksil',
      answers: ['karboksilik asit', 'karboksil', 'karboksil grubu', 'COOH'],
      pattern: '–C(=O)OH',
      example: 'CH₃COOH · etanoik asit (asetik asit)',
      explain: 'Karbonil ve aynı karbona bağlı OH birlikte tek karboksil grubunu oluşturur.',
      topic: 'acid'
    },
    ester: {
      label: 'Ester',
      answers: ['ester', 'ester grubu'],
      pattern: '–C(=O)–O–C',
      example: 'CH₃COOCH₃ · metil etanoat (metil asetat)',
      explain: 'Karbonil karbonuna bağlı O, diğer tarafta bir karbona bağlıdır. Bu bütün ester grubudur.',
      topic: 'ester'
    },
    amine: {
      label: 'Amin · amino',
      answers: ['amin', 'amino', 'amino grubu', 'NH2', 'NH₂'],
      pattern: 'C–NH₂',
      example: 'CH₃NH₂ · metanamin (metilamin)',
      explain: 'Bu oyunda birincil aminler üretilir. N, karbonil karbonuna doğrudan bağlıysa amin değil amid grubudur.',
      topic: 'nitrogen'
    },
    nitro: {
      label: 'Nitro',
      answers: ['nitro', 'nitro grubu', 'nitroalkan', 'NO2', 'NO₂'],
      pattern: 'C–NO₂',
      example: 'CH₃NO₂ · nitrometan',
      explain: 'Azot iki oksijen taşır. Gösterimdeki NO₂ bir bütündür; amin grubu değildir.',
      topic: 'nitrogen'
    },
    acyl: {
      label: 'Açil halojenür',
      answers: ['açil halojenür', 'asil halojenür', 'asit halojenür', 'açil halid', 'asil halid'],
      pattern: '–C(=O)X',
      example: 'CH₃COCl · etanoil klorür (asetil klorür)',
      explain: 'Karbonil karbonuna bir halojen bağlıdır; ayrı keton ve alkil halojenür olarak sayılmaz.',
      topic: 'acid'
    }
  };
  const copy = (m) => JSON.parse(JSON.stringify(m)),
    halogens = ['F', 'Cl', 'Br', 'I'],
    pick = (a) => a[Math.floor(Math.random() * a.length)];
  // Detect actual atom/bond motifs independently of generator topic or stored
  // question labels. Composite acid derivatives consume their heteroatoms first.
  function detect(m, options = {}) {
    C.validate(m);
    const found = [],
      used = new Set(),
      el = (i) => m.atoms[i].element,
      A = (i) => C.adj(m, i);
    const add = (kind, ids) => {
      found.push({ kind, atoms: ids });
      ids.filter((i) => el(i) !== 'C').forEach((i) => used.add(i));
    };
    m.atoms.forEach((a, i) => {
      if (a.element !== 'C') return;
      const neighbors = A(i),
        oxo = neighbors.find((b) => b.order === 2 && el(b.id) === 'O');
      if (!oxo) return;
      const single = neighbors.filter((b) => b.order === 1),
        oxygen = single.find((b) => el(b.id) === 'O'),
        nitrogen = single.find((b) => el(b.id) === 'N'),
        halo = single.find((b) => halogens.includes(el(b.id)));
      if (oxygen) {
        const beyond = A(oxygen.id).filter((b) => b.id !== i);
        if (!beyond.length && C.hydrogens(m, oxygen.id) === 1) add('acid', [i, oxo.id, oxygen.id]);
        else if (beyond.length === 1 && el(beyond[0].id) === 'C' && beyond[0].order === 1)
          add('ester', [i, oxo.id, oxygen.id, beyond[0].id]);
        else throw Error('Kapsam dışı asit türevi.');
      } else if (nitrogen && C.hydrogens(m, nitrogen.id) === 2) add('amide', [i, oxo.id, nitrogen.id]);
      else if (halo) add('acyl', [i, oxo.id, halo.id]);
      else if (C.hydrogens(m, i) >= 1 && single.every((b) => el(b.id) === 'C')) add('aldehyde', [i, oxo.id]);
      else if (single.length === 2 && single.every((b) => el(b.id) === 'C')) add('ketone', [i, oxo.id]);
      else throw Error('Kapsam dışı karbonil.');
    });
    if (options.forHint)
      for (const b of m.bonds) {
        if (b.order !== 1 || el(b.a) !== 'N' || el(b.b) !== 'N' || used.has(b.a) || used.has(b.b)) continue;
        for (const [proximal, terminal] of [
          [b.a, b.b],
          [b.b, b.a]
        ]) {
          const n = A(proximal);
          if (
            !m.atoms[proximal].charge &&
            !m.atoms[terminal].charge &&
            n.length === 2 &&
            n.every((x) => x.order === 1) &&
            n.some((x) => el(x.id) === 'C') &&
            A(terminal).length === 1 &&
            C.hydrogens(m, terminal) === 2
          ) {
            add('hydrazine', [proximal, terminal, ...n.filter((x) => el(x.id) === 'C').map((x) => x.id)]);
            break;
          }
        }
      }
    m.atoms.forEach((a, i) => {
      if (a.element !== 'N' || used.has(i)) return;
      const n = A(i),
        ox = n.filter((b) => el(b.id) === 'O');
      if (
        a.charge === 1 &&
        ox.length === 2 &&
        n.length === 3 &&
        n.some((b) => el(b.id) === 'C') &&
        ox.some((b) => b.order === 2) &&
        ox.some((b) => b.order === 1 && m.atoms[b.id].charge === -1)
      )
        add('nitro', [i, ...n.map((b) => b.id)]);
      else if (!a.charge && n.length === 1 && el(n[0].id) === 'C' && n[0].order === 1 && C.hydrogens(m, i) === 2)
        add('amine', [i, n[0].id]);
      else throw Error('Kapsam dışı azot grubu.');
    });
    m.atoms.forEach((a, i) => {
      if (used.has(i) || a.element === 'C') return;
      const n = A(i);
      if (a.element === 'O' && n.length === 1 && n[0].order === 1 && el(n[0].id) === 'C' && C.hydrogens(m, i) === 1)
        add('alcohol', [i, n[0].id]);
      else if (a.element === 'O' && n.length === 2 && n.every((b) => b.order === 1 && el(b.id) === 'C'))
        add('ether', [i, ...n.map((b) => b.id)]);
      else if (halogens.includes(a.element) && n.length === 1 && n[0].order === 1 && el(n[0].id) === 'C')
        add('halo', [i, n[0].id]);
      else throw Error('Kapsam dışı fonksiyonel grup.');
    });
    for (const b of m.bonds)
      if (el(b.a) === 'C' && el(b.b) === 'C') {
        if (b.order === 2) add('alkene', [b.a, b.b]);
        else if (b.order === 3) add('alkyne', [b.a, b.b]);
      }
    for (const r of m.rings || []) if (r.aromatic) add('aromatic', r.ids.slice());
    return found;
  }
  function describe(m, options = {}) {
    const groups = detect(m),
      acylExample = options.acylExamples && groups.find((g) => g.kind === 'acyl');
    if (groups.length !== 1 && !acylExample) throw Error('Soruda tam bir fonksiyonel grup olmalı.');
    const functionalGroup = acylExample ? 'acyl' : groups[0].kind;
    if (!GROUPS[functionalGroup]) throw Error('Bu grup oyun kapsamı dışında.');
    let info;
    if (functionalGroup === 'acyl') {
      // Scope: only saturated acyclic monocarboxylic acid halides.
      // Reuse the acid namer's complete parent/branch/locant selection, then apply
      // IUPAC P-65.5 functional replacement. The naming game is untouched.
      if (
        m.rings.length ||
        (!options.acylExamples &&
          m.bonds.some((b) => b.order > 1 && m.atoms[b.a].element === 'C' && m.atoms[b.b].element === 'C'))
      )
        throw Error('Asit türevinin iskeleti kapsam dışı.');
      const derivative = groups[0].atoms.find((i) => halogens.includes(m.atoms[i].element)),
        virtual = copy(m);
      virtual.atoms[derivative] = { element: 'O', charge: 0 };
      virtual.topic = 'acid';
      info = C.name(virtual);
      if (!info.name.endsWith('oik asit')) throw Error('Asit türevinin adı oluşturulamadı.');
      const stem = info.name.slice(0, -'oik asit'.length),
        halide = { F: 'florür', Cl: 'klorür', Br: 'bromür', I: 'iyodür' }[m.atoms[derivative].element];
      const name = stem + 'oil ' + halide,
        simple =
          virtual.atoms.filter((a) => a.element === 'C').length === info.chain.length &&
          virtual.atoms.every((a) => a.element === 'C' || a.element === 'O') &&
          !virtual.bonds.some(
            (b) => b.order > 1 && virtual.atoms[b.a].element === 'C' && virtual.atoms[b.b].element === 'C'
          );
      const traditional = simple
        ? { 1: 'form', 2: 'aset', 3: 'propiyon', 4: 'bütir', 5: 'valer' }[info.chain.length]
        : null;
      const commonNames = traditional ? [traditional + 'il ' + halide] : [];
      info = {
        ...info,
        name,
        group: functionalGroup,
        principal: functionalGroup,
        aliases: commonNames,
        commonNames,
        steps: [
          GROUPS[functionalGroup].explain,
          'Karbonil karbonu ana zincirin 1 numaralı karbonudur.',
          'Ana zinciri karbonil karbonundan başlayarak numaralandır; dalların lokantlarını yaz.'
        ]
      };
    } else info = C.name(m);
    return {
      molecule: m,
      ...info,
      key: C.fingerprint(m) + (m.stereo ? '|' + m.stereo.type : ''),
      formula: C.formula(m),
      topic: m.topic,
      group: info.group,
      functionalGroup
    };
  }
  function generate(kind, settings = {}) {
    if (!GROUPS[kind]) throw Error('Geçersiz fonksiyonel grup.');
    for (let attempt = 0; attempt < 800; attempt++) {
      try {
        let q = C.generate(GROUPS[kind].topic, settings),
          m = q.molecule;
        if (kind === 'acyl') {
          const f = detect(m);
          if (f.length !== 1 || f[0].kind !== 'acid' || m.rings.length) continue;
          const oxygen = f[0].atoms.find(
            (i) => m.atoms[i].element === 'O' && C.adj(m, i).length === 1 && C.adj(m, i)[0].order === 1
          );
          m = copy(m);
          m.atoms[oxygen] = { element: pick(halogens), charge: 0 };
        }
        const f = detect(m);
        if (f.length !== 1 || f[0].kind !== kind) continue;
        return { ...describe(m), level: settings.level || 2 };
      } catch (e) {}
    }
    throw Error('Tek gruplu yapı üretilemedi. Yeniden dene.');
  }
  function next(settings = {}, recent = [], lastKey = null, lastGroups = []) {
    const counts = {};
    lastGroups.forEach((k) => (counts[k] = (counts[k] || 0) + 1));
    const keys = Object.keys(GROUPS),
      least = Math.min(...keys.map((k) => counts[k] || 0)),
      kind = pick(keys.filter((k) => (counts[k] || 0) === least));
    let window = recent.slice(-700);
    for (let phase = 0; phase < 5; phase++) {
      const seen = new Set(window);
      for (let i = 0; i < 80; i++) {
        const q = generate(kind, settings);
        if (q.key !== lastKey && !seen.has(q.key)) return { ...q, repeatWindowAdjusted: phase > 0 };
      }
      window = window.slice(Math.ceil(window.length / 2));
    }
    const q = generate(kind, settings);
    return { ...q, repeatWindowAdjusted: true };
  }
  function groupSummary(m) {
    const rows = new Map();
    for (const item of detect(m, { forHint: true })) {
      let key = item.kind,
        label,
        pattern;
      const known = {
        alkene: ['Alken', 'C=C'],
        alkyne: ['Alkin', 'C≡C'],
        aromatic: ['Aren · aromatik halka', ''],
        ether: ['Eter', 'C–O–C'],
        aldehyde: ['Aldehit · formil', '–CHO'],
        ketone: ['Keton · karbonil', 'C=O'],
        acid: ['Karboksil · karboksilik asit', '–COOH'],
        ester: ['Ester', '–C(=O)–O–C'],
        amine: ['Amino · amin', '–NH₂'],
        nitro: ['Nitro', '–NO₂'],
        amide: ['Amid', '–C(=O)NH₂'],
        acyl: ['Açil halojenür', '–C(=O)X'],
        hydrazine: ['Hidrazin grubu', '–NH–NH₂']
      };
      if (item.kind === 'alcohol') {
        const oxygen = item.atoms.find((i) => m.atoms[i].element === 'O'),
          carbon = C.adj(m, oxygen)[0].id,
          cc = C.adj(m, carbon).filter((b) => m.atoms[b.id].element === 'C');
        const variant = cc.some((b) => b.order === 1.5)
          ? 'phenol'
          : cc.some((b) => b.order === 2)
            ? 'enol'
            : cc.some((b) => b.order === 3)
              ? 'ynol'
              : 'alcohol';
        key = variant;
        label = {
          phenol: 'Fenolik hidroksil',
          enol: 'Hidroksil · enol',
          ynol: 'Hidroksil · inol',
          alcohol: 'Hidroksil · alkol'
        }[variant];
        pattern = '–OH';
      } else if (item.kind === 'halo') {
        const atom = item.atoms.find((i) => halogens.includes(m.atoms[i].element)),
          symbol = m.atoms[atom].element;
        key = 'halo-' + symbol;
        label = 'Halojen';
        pattern = '–' + symbol;
      } else {
        if (!known[item.kind]) throw Error('Grup adı tanımlanamadı.');
        [label, pattern] = known[item.kind];
      }
      if (rows.has(key)) rows.get(key).count++;
      else rows.set(key, { kind: key, label, pattern, count: 1 });
    }
    return [...rows.values()];
  }
  // One letter slip is forgiven unless it could mean another group (ester/eter).
  function answer(q, input) {
    const typed = C.norm(input),
      mine = (GROUPS[q.functionalGroup]?.answers || []).map(C.norm);
    if (mine.includes(typed)) return true;
    const others = Object.entries(GROUPS)
      .filter(([k]) => k !== q.functionalGroup)
      .flatMap(([, g]) => g.answers.map(C.norm))
      .concat(C.norm('amid'), C.norm('alkan'));
    return (
      typed.length >= 4 &&
      !others.includes(typed) &&
      mine.some((a) => a.length >= 5 && C.oneEdit(typed, a)) &&
      !others.some((a) => C.oneEdit(typed, a))
    );
  }
  root.FunctionalChem = { GROUPS, detect, groupSummary, describe, generate, next, answer };
  if (typeof module !== 'undefined') module.exports = root.FunctionalChem;
})(typeof window !== 'undefined' ? window : globalThis);

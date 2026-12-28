/* Organik Atölye — local molecular graphs, generation and nomenclature.
 * No network, AI service, stored question bank, or name-as-identity shortcut.
 * Study summaries live in curriculum.js, answer reading in answers.js. */
(function (root) {
  'use strict';
  const ROOTS = [
    '',
    'met',
    'et',
    'prop',
    'büt',
    'pent',
    'hekz',
    'hept',
    'okt',
    'non',
    'dek',
    'undek',
    'dodek',
    'tridek',
    'tetradek'
  ];
  const MULT = ['', '', 'di', 'tri', 'tetra', 'penta', 'hekza', 'hepta', 'okta'];
  const TOPICS = {
    alkane: { label: 'Alkanlar' },
    alkene: { label: 'Alkenler' },
    alkyne: { label: 'Alkinler ve en-in' },
    cyclic: { label: 'Halkalı yapılar' },
    aromatic: { label: 'Aromatikler' },
    halo: { label: 'Alkil halojenürler' },
    alcohol: { label: 'Alkoller' },
    ether: { label: 'Eterler' },
    aldehyde: { label: 'Aldehitler' },
    ketone: { label: 'Ketonlar' },
    acid: { label: 'Karboksilik asitler' },
    ester: { label: 'Esterler' },
    nitrogen: { label: 'Amino ve nitro' }
  };
  const rand = (a, b) => a + Math.floor(Math.random() * (b - a + 1));
  const pick = (a) => a[rand(0, a.length - 1)];
  const chance = (p) => Math.random() < p;
  const norm = (s) =>
    String(s)
      .replace(/[′’ʼ]/g, "'")
      .toLocaleLowerCase('tr-TR')
      .replace(/ı/g, 'i')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/heks/g, 'hekz')
      .replace(/hex/g, 'hekz')
      .replace(/\s+/g, '')
      .replace(/[‐‑–—−]/g, '-')
      .replace(/[()\[\]{}]/g, '')
      .replace(/-/g, '')
      .replace(/(?:tersiyer|tert)(?=butil|pentil)/g, 'ter')
      .replace(/(?:sekonder|sec)(?=butil)/g, 'sek');
  const unapprovedPrefix = (s) => /(?:izobutil|sekbutil|neopentil|izopentil|terpentil)/.test(norm(s));
  const cmp = (a, b) => {
    for (let i = 0; i < Math.max(a.length, b.length); i++) {
      if (a[i] === undefined) return -1;
      if (b[i] === undefined) return 1;
      if (a[i] !== b[i]) return a[i] < b[i] ? -1 : 1;
    }
    return 0;
  };
  // IUPAC P-14.5: compare the international names, never Turkish spelling
  // or the device's locale. Outer di/tri/bis are added AFTER this comparison;
  // internal multipliers in compound substituents remain part of the name.
  const EN_ROOTS = [
    '',
    'meth',
    'eth',
    'prop',
    'but',
    'pent',
    'hex',
    'hept',
    'oct',
    'non',
    'dec',
    'undec',
    'dodec',
    'tridec',
    'tetradec'
  ];
  const PREFIX_WORDS = {
    kloro: 'chloro',
    floro: 'fluoro',
    iyodo: 'iodo',
    hidroksi: 'hydroxy',
    okso: 'oxo',
    karboksi: 'carboxy',
    formil: 'formyl',
    oksi: 'oxy',
    fenil: 'phenyl',
    benzil: 'benzyl',
    siklo: 'cyclo',
    izopropil: 'isopropyl',
    izobütil: 'isobutyl',
    tersiyer: 'tert-',
    sekonder: 'sec-',
    ter: 'tert',
    hekza: 'hexa',
    okta: 'octa',
    benzen: 'benzene',
    toluen: 'toluene',
    asit: 'acid',
    alkol: 'alcohol',
    eter: 'ether',
    keton: 'ketone'
  };
  ROOTS.forEach((r, i) => {
    if (i) {
      PREFIX_WORDS[r + 'il'] = EN_ROOTS[i] + 'yl';
      PREFIX_WORDS[r + 'oksi'] = EN_ROOTS[i] + 'oxy';
      PREFIX_WORDS[r + 'an'] = EN_ROOTS[i] + 'an';
    }
  });
  const latin = (s) =>
    String(s)
      .toLocaleLowerCase('tr-TR')
      .replace(/ı/g, 'i')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '');
  const wordMap = Object.fromEntries(Object.entries(PREFIX_WORDS).map(([k, v]) => [latin(k), v]));
  const wordPattern = new RegExp(
    Object.keys(wordMap)
      .sort((a, b) => b.length - a.length)
      .join('|'),
    'g'
  );
  const internationalName = (s) =>
    latin(s)
      .replace(wordPattern, (t) => wordMap[t])
      .replace(/-il\b/g, '-yl')
      .replace(/anil\b/g, 'anyl');
  const alpha = (s) =>
    internationalName(s)
      .replace(/^(?:tert|sec)[\s-]*/, '')
      .replace(/[^a-z]/g, '');
  function prefixCompare(a, b) {
    const letters = cmp([...alpha(a)], [...alpha(b)]);
    if (letters) return letters;
    // P-14.5.4: identical letters are resolved by internal locants, as numbers.
    const numbers = (s) => (internationalName(s).match(/\d+/g) || []).map(Number);
    return cmp(numbers(a), numbers(b)) || cmp([...internationalName(a)], [...internationalName(b)]);
  }
  // The earlier (1.6) namer defines the generation scope and remains an accepted spelling.
  // name() runs it first (legacy=true), then computes the corrected 1.7 name.
  let legacy = false;
  const alkane = (n) => ROOTS[n] + 'an';
  const alkyl = (n) => ROOTS[n] + 'il';
  function graph() {
    return { atoms: [], bonds: [], topic: 'alkane', rings: [] };
  }
  function atom(m, element = 'C', charge = 0) {
    const id = m.atoms.length;
    m.atoms.push({ element, charge });
    return id;
  }
  function bond(m, a, b, order = 1) {
    m.bonds.push({ a, b, order });
  }
  function adj(m, id) {
    return m.bonds.filter((b) => b.a === id || b.b === id).map((b) => ({ id: b.a === id ? b.b : b.a, order: b.order }));
  }
  function valence(m, id) {
    return adj(m, id).reduce((s, b) => s + b.order, 0);
  }
  function hydrogens(m, id) {
    const a = m.atoms[id];
    if (a.element === 'C' && adj(m, id).some((b) => b.order === 1.5)) return 3 - adj(m, id).length;
    const v = { C: 4, O: a.charge === -1 ? 1 : 2, N: a.charge === 1 ? 4 : 3, F: 1, Cl: 1, Br: 1, I: 1 }[a.element];
    return Math.round(v - valence(m, id));
  }
  function attach(m, id, element) {
    const j = atom(m, element);
    bond(m, id, j);
    return j;
  }
  function chain(m, n) {
    const out = [];
    for (let i = 0; i < n; i++) {
      out.push(atom(m));
      if (i) bond(m, out[i - 1], out[i]);
    }
    return out;
  }
  function ring(m, n = 6, aromatic = false) {
    const ids = chain(m, n);
    bond(m, ids[n - 1], ids[0]);
    if (aromatic) for (const b of m.bonds) if (ids.includes(b.a) && ids.includes(b.b)) b.order = 1.5;
    m.rings.push({ ids, aromatic });
    return ids;
  }
  function addOH(m, id) {
    return attach(m, id, 'O');
  }
  function addCarbonyl(m, id) {
    const o = atom(m, 'O');
    bond(m, id, o, 2);
    return o;
  }
  function addNitro(m, id) {
    const n = atom(m, 'N', 1),
      o = atom(m, 'O'),
      p = atom(m, 'O', -1);
    bond(m, id, n);
    bond(m, n, o, 2);
    bond(m, n, p, 1);
  }
  function addAlkyl(m, id, n = 1) {
    const ids = chain(m, n);
    bond(m, id, ids[0]);
    return ids;
  }
  function addPhenyl(m, id) {
    const r = ring(m, 6, true);
    bond(m, id, r[0]);
    return r;
  }
  function acidAt(m, id) {
    addCarbonyl(m, id);
    addOH(m, id);
  }
  function validate(m) {
    if (!m || !Array.isArray(m.atoms) || !Array.isArray(m.bonds) || m.atoms.length < 1 || m.atoms.length > 70)
      throw Error('Geçersiz yapı.');
    const allowed = ['C', 'N', 'O', 'F', 'Cl', 'Br', 'I'],
      pairs = new Set();
    for (const a of m.atoms)
      if (
        !allowed.includes(a.element) ||
        ![0, 1, -1].includes(a.charge || 0) ||
        ((a.charge || 0) !== 0 && !((a.element === 'N' && a.charge === 1) || (a.element === 'O' && a.charge === -1)))
      )
        throw Error('Desteklenmeyen atom.');
    for (const b of m.bonds) {
      if (
        !Number.isInteger(b.a) ||
        !Number.isInteger(b.b) ||
        !m.atoms[b.a] ||
        !m.atoms[b.b] ||
        b.a === b.b ||
        ![1, 1.5, 2, 3].includes(b.order)
      )
        throw Error('Geçersiz bağ.');
      const k = [b.a, b.b].sort((a, b) => a - b).join(':');
      if (pairs.has(k)) throw Error('Çift kayıt.');
      pairs.add(k);
    }
    let sum = 0;
    for (let i = 0; i < m.atoms.length; i++) {
      const h = hydrogens(m, i),
        arom = adj(m, i).some((b) => b.order === 1.5);
      if (h < 0 || (!arom && Math.abs(h - (4 - valence(m, i))) > 0.01 && m.atoms[i].element === 'C'))
        throw Error('Karbon değerliği aşıldı.');
      if (
        arom &&
        (m.atoms[i].element !== 'C' ||
          adj(m, i).filter((b) => b.order === 1.5).length < 2 ||
          adj(m, i).some((b) => ![1, 1.5].includes(b.order)))
      )
        throw Error('Aromatik değerlik.');
      if (valence(m, i) <= 0 && !(m.atoms.length === 1 && m.atoms[i].element === 'C')) throw Error('Bağlanmamış atom.');
      sum += m.atoms[i].charge || 0;
    }
    if (sum !== 0) throw Error('Yük dengesi.');
    const visited = new Set([0]),
      q = [0];
    while (q.length)
      for (const a of adj(m, q.pop()))
        if (!visited.has(a.id)) {
          visited.add(a.id);
          q.push(a.id);
        }
    if (visited.size !== m.atoms.length) throw Error('Bağlantısız yapı.');
    return true;
  }
  function formula(m) {
    let f = {};
    m.atoms.forEach((a, i) => {
      f[a.element] = (f[a.element] || 0) + 1;
      f.H = (f.H || 0) + hydrogens(m, i);
    });
    return [
      'C',
      'H',
      ...Object.keys(f)
        .filter((s) => !['C', 'H'].includes(s))
        .sort()
    ]
      .filter((s) => f[s])
      .map((s) => s + (f[s] === 1 ? '' : f[s]))
      .join('');
  }
  function core(m) {
    const active = new Set(m.atoms.map((_, i) => i));
    let leaves = [...active].filter((i) => adj(m, i).length < 2);
    while (leaves.length) {
      const next = [];
      for (const i of leaves) active.delete(i);
      for (const i of active) if (adj(m, i).filter((a) => active.has(a.id)).length < 2) next.push(i);
      leaves = next;
    }
    return active;
  }
  function fingerprint(m) {
    const label = (i) => m.atoms[i].element + (m.atoms[i].charge || 0);
    const c = core(m);
    const enc = (i, p, blocked) =>
      label(i) +
      '(' +
      adj(m, i)
        .filter((a) => a.id !== p && !blocked.has(a.id))
        .map((a) => a.order + enc(a.id, i, blocked))
        .sort()
        .join('|') +
      ')';
    if (c.size === 0) {
      const active = new Set(m.atoms.map((_, i) => i));
      while (active.size > 2) {
        const leaves = [...active].filter((i) => adj(m, i).filter((a) => active.has(a.id)).length <= 1);
        for (const i of leaves) active.delete(i);
      }
      return 'T:' + [...active].map((i) => enc(i, -1, new Set())).sort()[0];
    }
    if ([...c].every((i) => adj(m, i).filter((a) => c.has(a.id)).length === 2)) {
      const seqs = [];
      for (const first of c)
        for (const direction of adj(m, first).filter((a) => c.has(a.id))) {
          let out = '',
            p = -1,
            i = first,
            next = direction.id;
          do {
            out += enc(i, p, c) + '/' + adj(m, i).find((a) => a.id === next).order + ';';
            p = i;
            i = next;
            next = adj(m, i).find((a) => c.has(a.id) && a.id !== p).id;
          } while (i !== first);
          seqs.push(out);
        }
      return 'R:' + seqs.sort()[0];
    }
    // Only explicitly validated fused naphthalene and biphenyl primitives reach here.
    if (m.special === 'naphthalene') return 'F:C10-naphthalene';
    if (m.special === 'biphenyl') return 'F:C12-biphenyl';
    if (
      m.rings.length > 1 &&
      m.rings.every((r, k) => m.rings.every((s, j) => j === k || !r.ids.some((i) => s.ids.includes(i))))
    ) {
      const ringAt = {};
      for (const r of m.rings) for (const i of r.ids) ringAt[i] = r;
      function walk(i, parent, blocked) {
        const r = ringAt[i];
        if (r) {
          const index = r.ids.indexOf(i),
            ban = new Set([...blocked, ...r.ids]),
            alternatives = [];
          for (const direction of [-1, 1]) {
            const order = r.ids.map((_, k) => r.ids[(index + direction * k + r.ids.length * 3) % r.ids.length]);
            alternatives.push(
              'CYCLE<' +
                order
                  .map(
                    (v, k) =>
                      label(v) +
                      '(' +
                      adj(m, v)
                        .filter((a) => a.id !== parent && !ban.has(a.id))
                        .map((a) => a.order + walk(a.id, v, ban))
                        .sort()
                        .join('|') +
                      ')/' +
                      adj(m, v).find((a) => a.id === order[(k + 1) % order.length]).order
                  )
                  .join(';') +
                '>'
            );
          }
          return alternatives.sort()[0];
        }
        const ban = new Set([...blocked, i]);
        return (
          label(i) +
          '(' +
          adj(m, i)
            .filter((a) => a.id !== parent && !ban.has(a.id))
            .map((a) => a.order + walk(a.id, i, ban))
            .sort()
            .join('|') +
          ')'
        );
      }
      return 'M:' + m.atoms.map((_, i) => walk(i, -1, new Set())).sort()[0];
    }
    throw Error('Bu çok halkalı yapı üretim kapsamı dışında.');
  }
  function paths(m, ids) {
    const set = new Set(ids),
      out = [],
      seen = new Set();
    function dfs(path) {
      const end = path[path.length - 1],
        next = adj(m, end).filter((a) => set.has(a.id) && !path.includes(a.id));
      if (!next.length) {
        const k = [path.join(','), path.slice().reverse().join(',')].sort()[0];
        if (!seen.has(k)) {
          seen.add(k);
          out.push(path);
        }
      } else for (const a of next) dfs([...path, a.id]);
    }
    for (const i of ids) if (adj(m, i).filter((a) => set.has(a.id)).length <= 1) dfs([i]);
    return out.length ? out : ids.length === 1 ? [[ids[0]]] : [];
  }
  function component(m, start, blocked = new Set()) {
    const s = new Set(),
      q = [start];
    while (q.length) {
      const i = q.pop();
      if (s.has(i) || blocked.has(i) || m.atoms[i].element !== 'C') continue;
      s.add(i);
      for (const a of adj(m, i)) if (m.atoms[a.id].element === 'C') q.push(a.id);
    }
    return [...s];
  }
  function radical(m, start, blocked) {
    const ids = component(m, start, blocked),
      set = new Set(ids);
    const rr = m.rings.find((r) => r.ids.every((i) => set.has(i)));
    if (rr && (legacy || rr.ids.includes(start))) {
      if (ids.length !== rr.ids.length) throw Error('Karmaşık halkalı dal.');
      let best;
      for (const path of ringOrder(m, rr).filter((p) => p[0] === start)) {
        const sub = ringSubs(m, path, blocked),
          u = unsaturation(m, [...path, path[0]]);
        if (!rr.aromatic && (u.d.length || u.t.length)) throw Error('Doymamış halkalı dal kapsam dışında.');
        const score = [
          ...sub.map((s) => s.loc).sort((a, b) => a - b),
          0,
          ...sub
            .slice()
            .sort((a, b) => prefixCompare(a.name, b.name) || a.loc - b.loc)
            .map((s) => s.loc)
        ];
        if (!best || cmp(score, best.score) < 0) best = { sub, score };
      }
      const base = rr.aromatic ? 'fenil' : 'siklo' + alkyl(rr.ids.length),
        name = prefixName(best.sub) + base;
      const alternatives = rr.aromatic
        ? []
        : [
            prefixName(best.sub) + 'siklo' + alkane(rr.ids.length) + '-1-il',
            ...(!best.sub.length ? ['siklo' + alkane(rr.ids.length) + 'il'] : [])
          ];
      return { name, common: name, count: ids.length, plain: !rr.aromatic && !best.sub.length, alternatives };
    }
    // A branch may itself carry a ring, e.g. benzyl or 1-phenylethyl.
    if (rr) for (const i of rr.ids) set.delete(i);
    if (m.bonds.some((b) => set.has(b.a) && set.has(b.b) && b.order !== 1))
      throw Error('Doymamış alkil dalı kapsam dışında.');
    function from(i, p) {
      const subs = adj(m, i).filter((a) => set.has(a.id) && a.id !== p);
      if (!subs.length) return [[i]];
      return subs.flatMap((a) => from(a.id, i).map((path) => [i, ...path]));
    }
    const candidates = from(start, -1).sort((a, b) => b.length - a.length);
    let best = null;
    for (const path of candidates.filter((p) => p.length === candidates[0].length)) {
      const sub = substituents(m, path, null, features(m, ids), blocked),
        score = [
          -sub.length,
          0,
          ...sub.map((s) => s.loc).sort((a, b) => a - b),
          0,
          ...sub
            .slice()
            .sort((a, b) => prefixCompare(a.name, b.name) || a.loc - b.loc)
            .map((s) => s.loc)
        ];
      const n = path.length,
        name = prefixName(sub, !legacy && n === 1 ? 'all' : false) + alkyl(n),
        order = best ? cmp(score, best.score) : -1;
      if (order < 0 || (!legacy && order === 0 && prefixCompare(name, best.name) < 0)) best = { name, score };
    }
    const plain = ids.every((i) => adj(m, i).every((a) => set.has(a.id) || blocked.has(a.id)));
    if (rr && best.name === 'fenilmetil')
      return { name: 'benzil', common: 'benzil', count: ids.length, plain: false, alternatives: ['fenilmetil'] };
    let common = best.name;
    if (plain && ids.length === 3 && adj(m, start).filter((a) => set.has(a.id)).length === 2) common = 'izopropil';
    if (plain && ids.length === 4 && adj(m, start).filter((a) => set.has(a.id)).length === 3) common = 'tersiyer bütil';
    if (plain && norm(best.name) === norm('2-metilpropil')) common = 'izobütil';
    if (plain && norm(best.name) === norm('1-metilpropil')) common = 'sekonder bütil';
    if (plain && norm(best.name) === norm('2,2-dimetilpropil')) common = 'neopentil';
    const name =
      ids.length === 3 && common === 'izopropil'
        ? 'propan-2-il'
        : ids.length === 4 && common === 'sekonder bütil'
          ? 'bütan-2-il'
          : best.name;
    return { name, common, count: ids.length, plain };
  }
  // Alternative names of unsubstituted alkyl groups, including retained
  // isopropyl/tert-butyl and systematic alkanyl/substitutive forms. Obsolete
  // isobutyl/sec-butyl/neopentyl prefixes remain information, never answers.
  const RADICAL_ALTERNATIVES = {
    'propan-2-il': ['izopropil', '1-metiletil'],
    'bütan-2-il': ['1-metilpropil'],
    '1,1-dimetiletil': ['ter-bütil', '2-metilpropan-2-il'],
    '1,1-dimetilpropil': ['2-metilbütan-2-il']
  };
  // Acyclic alkanyl forms retain their free-valence locant except for the
  // mononuclear methanyl group; propanyl alone does not specify propan-1-yl.
  ROOTS.forEach((r, n) => {
    if (n) {
      RADICAL_ALTERNATIVES[r + 'il'] = [r + (n === 1 ? 'anil' : 'an-1-il')];
      if (n >= 3) RADICAL_ALTERNATIVES['siklo' + r + 'il'] = ['siklo' + r + 'anil', 'siklo' + r + 'an-1-il'];
    }
  });
  // Apply alternatives only to detachable, unsubstituted prefixes. Internal
  // compound-substituent names keep their systematic prefixes. Recompute the
  // parent numbering for every selection instead of replacing name strings.
  function substituentLabel(r, options = {}) {
    const alternatives = r.alternatives?.length ? r.alternatives : r.plain ? RADICAL_ALTERNATIVES[r.name] : null;
    if (alternatives) options.collectPrefixes?.set(r.name, alternatives);
    const selected = options.prefixNames?.[r.name];
    if (alternatives?.includes(selected)) return selected;
    return r.name;
  }
  const simpleRadical = new RegExp('^(?:siklo)?(?:' + ROOTS.filter(Boolean).join('|') + ')(?:an)?(?:-\\d+-)?il$');
  const SIMPLE_PREFIXES = new Set([
    'floro',
    'kloro',
    'bromo',
    'iyodo',
    'nitro',
    'amino',
    'hidroksi',
    'okso',
    'karboksi',
    'formil',
    'fenil',
    'benzil',
    'fenoksi',
    'metoksi',
    'etoksi',
    'propoksi',
    'bütoksi',
    'siklopropoksi',
    'siklobütoksi',
    'izopropoksi',
    'ter-bütoksi',
    'izopropil',
    'izobütil',
    'neopentil',
    'ter-bütil',
    'tersiyer bütil',
    'sekonder bütil'
  ]);
  // Compound prefixes (bromometil, 1-metiletil) need brackets and bis/tris even
  // when they contain no digit. omit 'all': a one-carbon
  // parent has a single position, so no locant is written.
  function prefixName(subs, omit = false) {
    const groups = {};
    for (const s of subs) (groups[s.name] || (groups[s.name] = [])).push(s.loc);
    return Object.keys(groups)
      .sort(prefixCompare)
      .map((name) => {
        const loc = groups[name].sort((a, b) => a - b),
          digits = /\d/.test(name),
          compound = legacy
            ? digits && !simpleRadical.test(name)
            : !simpleRadical.test(name) && !SIMPLE_PREFIXES.has(name),
          enclose = digits || compound,
          multi =
            compound && loc.length > 1
              ? { 2: 'bis', 3: 'tris', 4: 'tetrakis' }[loc.length] || ''
              : MULT[loc.length] || '';
        return (
          (omit === 'all' || (omit && subs.length === 1) ? '' : loc.join(',') + '-') +
          multi +
          (multi && name.startsWith('ter-') ? '-' : '') +
          (enclose ? '(' + name + ')' : name)
        );
      })
      .join(omit === 'all' ? '' : '-');
  }
  // methoxy ... butoxy, phenoxy and the short ring forms are contracted;
  // pentyloxy and propan-2-yloxy are not. siklobütiloksi is accepted as well.
  const alkoxy = (name) =>
    legacy || (/(?:met|et|prop|büt)il$/.test(name) && !/-il$/.test(name)) || /fenil$/.test(name)
      ? name.replace(/il$/, 'oksi')
      : name + 'oksi';
  const ALKOXY_ALTERNATIVES = {
    siklopropoksi: ['siklopropiloksi'],
    siklobütoksi: ['siklobütiloksi'],
    'propan-2-iloksi': ['izopropoksi', '1-metiletoksi'],
    'bütan-2-iloksi': ['1-metilpropoksi'],
    '1,1-dimetiletoksi': ['ter-bütoksi', '2-metilpropan-2-iloksi']
  };
  function alkoxyLabel(r, options) {
    const name = alkoxy(r.name);
    return legacy ? name : substituentLabel({ name, alternatives: ALKOXY_ALTERNATIVES[name] }, options);
  }
  // Compare attachment sites in the actual parent graph. A unique probe is
  // used only on a private copy; no atom IDs, names or digits are guessed.
  function equivalentParentSites(m, path) {
    const map = new Map(path.map((id, i) => [id, i])),
      parent = graph();
    parent.atoms = path.map((id) => ({ ...m.atoms[id] }));
    parent.bonds = m.bonds
      .filter((b) => map.has(b.a) && map.has(b.b))
      .map((b) => ({ ...b, a: map.get(b.a), b: map.get(b.b) }));
    parent.rings = m.rings
      .filter((r) => r.ids.every((id) => map.has(id)))
      .map((r) => ({ ...r, ids: r.ids.map((id) => map.get(id)) }));
    const keys = new Set();
    for (let i = 0; i < path.length; i++)
      if (hydrogens(parent, i) > 0) {
        const probe = JSON.parse(JSON.stringify(parent));
        attach(probe, i, 'F');
        keys.add(fingerprint(probe));
        if (keys.size > 1) return false;
      }
    return keys.size === 1;
  }
  function allPrefixLocantsOptional(m, path, subs) {
    if (!subs.length) return false;
    if (path.length === 1) return true;
    // Complete, identical substitution: P-14.3.4.5. Partially substituted
    // parents keep their locants even if some sites are symmetrical.
    return (
      !!MULT[subs.length] && subs.every((s) => s.name === subs[0].name) && path.every((id) => hydrogens(m, id) === 0)
    );
  }
  function features(m, ids) {
    const set = new Set(ids),
      f = { acid: [], aldehyde: [], ketone: [], alcohol: [], amine: [] };
    for (const i of ids) {
      const nn = adj(m, i),
        oxo = nn.some((a) => m.atoms[a.id].element === 'O' && a.order === 2),
        oh = nn.some((a) => m.atoms[a.id].element === 'O' && a.order === 1 && adj(m, a.id).length === 1);
      if (oxo && oh) f.acid.push(i);
      else if (oxo) {
        if (nn.filter((a) => m.atoms[a.id].element === 'C').length <= 1) {
          if (hydrogens(m, i) < 1) throw Error('Keten yapısı kapsam dışında.');
          f.aldehyde.push(i);
        } else f.ketone.push(i);
      } else if (oh)
        f.alcohol.push(
          ...nn.filter((a) => m.atoms[a.id].element === 'O' && a.order === 1 && adj(m, a.id).length === 1).map(() => i)
        );
      f.amine.push(
        ...nn
          .filter((a) => m.atoms[a.id].element === 'N' && m.atoms[a.id].charge === 0 && hydrogens(m, a.id) === 2)
          .map(() => i)
      );
    }
    return f;
  }
  function substituents(m, path, principal, feat, excluded = new Set(), options = {}) {
    const p = new Set([...path, ...excluded]),
      subs = [];
    for (let k = 0; k < path.length; k++)
      for (const a of adj(m, path[k]))
        if (!p.has(a.id)) {
          const el = m.atoms[a.id].element,
            loc = k + 1;
          if (el === 'C') {
            const r = radical(m, a.id, p);
            subs.push({ loc, name: substituentLabel(r, options), common: r.common });
          } else if (['F', 'Cl', 'Br', 'I'].includes(el))
            subs.push({ loc, name: { F: 'floro', Cl: 'kloro', Br: 'bromo', I: 'iyodo' }[el] });
          else if (el === 'N') {
            if (m.atoms[a.id].charge === 1) subs.push({ loc, name: 'nitro' });
            else if (principal !== 'amine') subs.push({ loc, name: 'amino' });
          } else if (el === 'O') {
            if (a.order === 2) {
              if (!['acid', 'aldehyde', 'ketone'].includes(principal) || !feat[principal].includes(path[k]))
                subs.push({ loc, name: 'okso' });
            } else if (adj(m, a.id).length === 1) {
              if (!feat.acid.includes(path[k]) && principal !== 'alcohol') subs.push({ loc, name: 'hidroksi' });
            } else {
              const other = adj(m, a.id).find((b) => b.id !== path[k]);
              if (other && m.atoms[other.id].element === 'C') {
                const r = radical(m, other.id, new Set([...p, a.id]));
                if (legacy && /\d/.test(r.name)) throw Error('Karmaşık alkoksi dalı.');
                subs.push({ loc, name: alkoxyLabel(r, options), ether: true });
              }
            }
          }
        }
    return subs;
  }
  function unsaturation(m, path) {
    const d = [],
      t = [];
    for (let i = 0; i < path.length - 1; i++) {
      const b = m.bonds.find(
        (b) => (b.a === path[i] && b.b === path[i + 1]) || (b.b === path[i] && b.a === path[i + 1])
      );
      if (b.order === 2) d.push(i + 1);
      if (b.order === 3) t.push(i + 1);
    }
    return { d, t };
  }
  function hydroName(n, u, hasSuffix = false) {
    let base = ROOTS[n];
    if (!u.d.length && !u.t.length) return base + 'an';
    if (u.d.length > 1 || (u.t.length > 1 && (legacy || !u.d.length))) base += 'a';
    if (u.d.length)
      base +=
        (n <= 3 && u.d.length === 1 && !u.t.length && !hasSuffix ? '' : '-' + u.d.join(',') + '-') +
        (MULT[u.d.length] || '') +
        'en';
    if (u.t.length)
      base +=
        (n <= 3 && u.t.length === 1 && !u.d.length && !hasSuffix ? '' : '-' + u.t.join(',') + '-') +
        (MULT[u.t.length] || '') +
        'in';
    return base;
  }
  function suffixName(n, u, principal, locs, substituted = false) {
    if (legacy) substituted = false;
    const saturated = !u.d.length && !u.t.length,
      base = hydroName(n, u, true),
      loc = locs.join(',');
    if (!principal) return hydroName(n, u, n === 3 && substituted);
    if (principal === 'acid') return base + (locs.length === 1 ? 'oik asit' : 'dioik asit');
    if (principal === 'aldehyde') return base + (locs.length === 1 ? 'al' : 'dial');
    if (principal === 'ketone') return base + '-' + loc + '-' + (MULT[locs.length] || '') + 'on';
    if (principal === 'alcohol')
      return saturated && (n === 1 || (n === 2 && !substituted)) && locs.length === 1
        ? base + 'ol'
        : base + '-' + loc + '-' + (MULT[locs.length] || '') + 'ol';
    if (principal === 'amine')
      return saturated && (n === 1 || (n === 2 && !substituted)) && locs.length === 1
        ? base + 'amin'
        : base + '-' + loc + '-' + (MULT[locs.length] || '') + 'amin';
  }
  function nameChain(m, ids, options = {}) {
    const feat = features(m, ids),
      principal = ['acid', 'aldehyde', 'ketone', 'alcohol', 'amine'].find((k) => feat[k].length) || null;
    const all = paths(m, ids);
    if (!all.length) throw Error('Doğrusal ana zincir bulunamadı.');
    const maxGroup = Math.max(...all.map((p) => (principal ? feat[principal].filter((i) => p.includes(i)).length : 0)));
    let cand = all.filter((p) => (principal ? feat[principal].filter((i) => p.includes(i)).length : 0) === maxGroup);
    const maxLen = Math.max(...cand.map((p) => p.length));
    cand = cand.filter((p) => p.length === maxLen).flatMap((p) => [p, p.slice().reverse()]);
    let best;
    for (const path of cand) {
      try {
        if (legacy && options.mustInclude && !options.mustInclude.every((i) => path.includes(i))) continue;
        // Curriculum names only use multiple bonds and heterogroups on the parent.
        if (
          m.bonds.some(
            (b) =>
              b.order > 1 &&
              m.atoms[b.a].element === 'C' &&
              m.atoms[b.b].element === 'C' &&
              ids.includes(b.a) &&
              ids.includes(b.b) &&
              (!path.includes(b.a) || !path.includes(b.b))
          )
        )
          continue;
        if (
          legacy &&
          Object.values(feat)
            .flat()
            .some((i) => !path.includes(i))
        )
          continue;
        const subs = substituents(m, path, principal, feat, new Set(), options),
          u = unsaturation(m, path),
          locs = principal
            ? feat[principal]
                .map((i) => path.indexOf(i) + 1)
                .filter((i) => i > 0)
                .sort((a, b) => a - b)
            : [];
        const allLoc = subs.map((s) => s.loc).sort((a, b) => a - b),
          alphabet = subs
            .slice()
            .sort((a, b) => prefixCompare(a.name, b.name) || a.loc - b.loc)
            .map((s) => s.loc);
        const score = [
          ...locs,
          0,
          ...u.d.concat(u.t).sort((a, b) => a - b),
          0,
          ...(u.d.length && u.t.length ? u.d : []),
          0,
          -subs.length,
          0,
          ...allLoc,
          0,
          ...alphabet
        ];
        const order = best ? cmp(score, best.score) : -1;
        if (order < 0 || (!legacy && order === 0 && prefixCompare(prefixName(subs), prefixName(best.subs)) < 0))
          best = { path, subs, u, locs, score, principal, feat };
      } catch (e) {
        /* a complex off-path group is rejected, never guessed */ if (!legacy) options.onSkip?.(e);
      }
    }
    if (!best) throw Error('Kapsam içi ana zincir seçilemedi.');
    const n = best.path.length,
      pref = prefixName(best.subs, !legacy && n === 1 ? 'all' : n <= 2 && !principal),
      base = suffixName(n, best.u, principal, best.locs, best.subs.length > 0);
    let name = pref + (pref ? '' : '') + base,
      aliases = [];
    if (pref && /\d$/.test(pref)) name = pref + '-' + base;
    // Prefix concatenation: 3-metilpentan, 2-bromo-3-metilpentan.
    const oldBase = (() => {
      if (!principal) {
        if (best.u.d.length && !best.u.t.length)
          return (
            best.u.d.join(',') +
            '-' +
            ROOTS[n] +
            (best.u.d.length > 1 ? 'a' : '') +
            (MULT[best.u.d.length] || '') +
            'en'
          );
        if (best.u.t.length && !best.u.d.length)
          return (
            best.u.t.join(',') +
            '-' +
            ROOTS[n] +
            (best.u.t.length > 1 ? 'a' : '') +
            (MULT[best.u.t.length] || '') +
            'in'
          );
        if (best.u.d.length && best.u.t.length)
          return (
            best.u.d.join(',') +
            '-' +
            ROOTS[n] +
            (best.u.d.length > 1 ? 'a' : '') +
            (MULT[best.u.d.length] || '') +
            'en-' +
            best.u.t.join(',') +
            '-' +
            (MULT[best.u.t.length] || '') +
            'in'
          );
        return base;
      }
      if (!best.u.d.length && !best.u.t.length) {
        if (principal === 'alcohol')
          return (
            (n > 2 || best.locs.length > 1 ? best.locs.join(',') + '-' : '') +
            alkane(n) +
            (MULT[best.locs.length] || '') +
            'ol'
          );
        if (principal === 'ketone')
          return best.locs.join(',') + '-' + alkane(n) + (MULT[best.locs.length] || '') + 'on';
        return base;
      }
      const ub =
        (best.u.d.length
          ? best.u.d.join(',') +
            '-' +
            ROOTS[n] +
            (best.u.d.length > 1 ? 'a' : '') +
            (MULT[best.u.d.length] || '') +
            'en'
          : '') +
        (best.u.t.length
          ? (best.u.d.length
              ? '-' + best.u.t.join(',') + '-'
              : best.u.t.join(',') + '-' + ROOTS[n] + (best.u.t.length > 1 ? 'a' : '')) +
            (MULT[best.u.t.length] || '') +
            'in'
          : '');
      if (principal === 'alcohol') return ub + '-' + best.locs.join(',') + '-' + (MULT[best.locs.length] || '') + 'ol';
      if (principal === 'aldehyde') return ub + (best.locs.length === 1 ? 'al' : 'dial');
      if (principal === 'acid') return ub + (best.locs.length === 1 ? 'oik asit' : 'dioik asit');
      if (principal === 'ketone') return ub + '-' + best.locs.join(',') + '-' + (MULT[best.locs.length] || '') + 'on';
      return null;
    })();
    if (oldBase) aliases.push(pref + (pref ? '-' : '') + oldBase);
    if (!principal && best.subs.length === 1 && n <= 2 && equivalentParentSites(m, best.path))
      aliases.push(prefixName(best.subs) + base);
    if (allPrefixLocantsOptional(m, best.path, best.subs)) aliases.push(prefixName(best.subs, 'all') + base);
    if (
      ['alcohol', 'amine'].includes(principal) &&
      n <= 2 &&
      best.locs.length === 1 &&
      !best.u.d.length &&
      !best.u.t.length
    ) {
      const ending = principal === 'alcohol' ? 'ol' : 'amin',
        prefixes = n === 1 ? [pref, prefixName(best.subs, 'all')] : [pref];
      for (const p of prefixes)
        aliases.push(p + alkane(n) + '-' + best.locs[0] + '-' + ending, p + best.locs[0] + '-' + alkane(n) + ending);
    }
    if (!principal && !best.subs.length && n <= 3) aliases.push(hydroName(n, best.u, true));
    // A retained radical name can change the alphabetic numbering tie-break.
    // Keep the simple, single-prefix variants; do not reuse the old numbering
    // blindly in a multi-prefix name whose spelling has changed.
    const cp = prefixName(
      best.subs.map((s) => ({ ...s, name: s.common || s.name })),
      !legacy && n === 1 ? 'all' : n <= 2 && !principal
    );
    if (cp !== pref && best.subs.length === 1) {
      aliases.push(cp + base);
      if (oldBase) aliases.push(cp + '-' + oldBase);
      aliases.push(cp.replace(/tersiyer /g, 'ter-').replace(/sekonder /g, 'sec-') + base);
    }
    if (!legacy) {
      const single = best.u.d.length + best.u.t.length === 1,
        saturated = !best.u.d.length && !best.u.t.length;
      // Locants that cannot point anywhere else may be left out.
      if (!principal && n === 3 && single && !best.subs.length)
        aliases.push('prop-1-' + (best.u.d.length ? 'en' : 'in'));
      // Different unnumbered prefixes would read as one compound prefix.
      if (
        best.subs.length &&
        new Set(best.subs.map((s) => s.name)).size === 1 &&
        (principal === 'acid' || principal === 'aldehyde') &&
        n === 1 + best.locs.length
      )
        aliases.push(prefixName(best.subs, 'all') + base);
      if (principal === 'ketone' && n <= 4 && best.locs.length === 1 && best.locs[0] === 2 && saturated)
        aliases.push(pref + alkane(n) + 'on');
      if (principal === 'amine' && n >= 2 && saturated)
        aliases.push(
          pref + (pref ? '-' : '') + best.locs.join(',') + '-' + alkane(n) + (MULT[best.locs.length] || '') + 'amin'
        );
      // Functional class names of simple alkyl halides: etil klorür.
      const halides = m.atoms.map((a, i) => i).filter((i) => ['F', 'Cl', 'Br', 'I'].includes(m.atoms[i].element));
      if (
        !principal &&
        saturated &&
        halides.length === 1 &&
        m.atoms.every((a, i) => a.element === 'C' || i === halides[0]) &&
        !m.rings.length
      ) {
        const r = radical(m, adj(m, halides[0])[0].id, new Set(halides)),
          word = { F: 'florür', Cl: 'klorür', Br: 'bromür', I: 'iyodür' }[m.atoms[halides[0]].element];
        aliases.push(...new Set([r.name, r.common].map((x) => x + ' ' + word)));
      }
    }
    if (principal === 'aldehyde' && best.locs.length === 2 && !best.u.d.length && !best.u.t.length)
      aliases.push(pref + best.locs.join(',') + '-' + base);
    if (!principal && best.u.t.length === 1 && !best.u.d.length && !best.subs.length) {
      const loc = best.u.t[0],
        sides = [loc - 1, n - loc - 1].filter((k) => k > 0);
      if (sides.length === 1) aliases.push(alkyl(sides[0]) + ' asetilen');
      else if (sides.length === 2)
        aliases.push(
          sides[0] === sides[1]
            ? 'di' + alkyl(sides[0]) + ' asetilen'
            : sides
                .map(alkyl)
                .sort((a, b) => prefixCompare(a, b))
                .join(' ') + ' asetilen'
        );
    }
    if (principal === 'alcohol' && best.locs.length === 1 && best.u.d.length + best.u.t.length === 0) {
      const r = radical(
        m,
        best.path[best.locs[0] - 1],
        new Set(
          adj(m, best.path[best.locs[0] - 1])
            .filter((a) => m.atoms[a.id].element === 'O')
            .map((a) => a.id)
        )
      );
      if (
        best.subs.every(
          (s) => !['floro', 'kloro', 'bromo', 'iyodo', 'nitro', 'amino', 'okso', 'hidroksi'].includes(s.name)
        )
      )
        aliases.push(r.common + ' alkol');
    }
    if (principal === 'amine' && best.locs.length === 1) {
      if (n <= 2 && !best.u.d.length && !best.u.t.length) aliases.push(pref + alkane(n) + '-1-amin');
      if (!best.subs.length && !best.u.d.length && !best.u.t.length) {
        const center = best.path[best.locs[0] - 1],
          blocked = new Set(
            adj(m, center)
              .filter((a) => m.atoms[a.id].element === 'N')
              .map((a) => a.id)
          );
        aliases.push(radical(m, center, blocked).common + 'amin');
      }
    }
    if (!best.subs.length && !best.u.d.length && !best.u.t.length) {
      if (principal === 'aldehyde' && best.locs.length === 1)
        aliases.push(
          ...({ 1: ['formaldehit'], 2: ['asetaldehit'], 3: ['propiyonaldehit'], 4: ['bütiraldehit'] }[n] || [])
        );
      if (principal === 'acid' && best.locs.length === 1)
        aliases.push(
          ...({
            1: ['formik asit'],
            2: ['asetik asit'],
            3: ['propiyonik asit'],
            4: ['bütirik asit'],
            5: ['valerik asit']
          }[n] || [])
        );
      if (principal === 'acid' && best.locs.length === 2)
        aliases.push(...({ 2: ['oksalik asit'], 3: ['malonik asit'], 4: ['süksinik asit'] }[n] || []));
      if (principal === 'ketone' && n === 3) aliases.push('propanon', '2-propanon', 'aseton', 'dimetil keton');
      if (principal === 'alcohol' && n === 2 && best.locs.length === 2)
        aliases.push('etandiol', 'etilen glikol', 'glikol');
      if (principal === 'alcohol' && n === 3 && best.locs.length === 3)
        aliases.push('propantriol', 'gliserin', 'gliserol');
    }
    if (!principal && !best.subs.length) {
      if (n === 2 && best.u.d.length === 1 && !best.u.t.length) aliases.push('etilen');
      if (n === 3 && best.u.d.length === 1 && !best.u.t.length) aliases.push('propilen');
      if (n === 2 && best.u.t.length === 1 && !best.u.d.length) aliases.push('asetilen');
    }
    if (!principal && !best.u.d.length && !best.u.t.length) {
      const k = norm(name);
      if (k === norm('2-metilpropan')) aliases.push('izobütan');
      if (k === norm('2-metilbütan')) aliases.push('izopentan');
      if (k === norm('2,2-dimetilpropan')) aliases.push('neopentan', 'tetrametilmetan');
    }
    if (
      principal === 'acid' &&
      n === 3 &&
      best.locs.length === 1 &&
      best.subs.length === 1 &&
      best.subs[0].loc === 2 &&
      best.subs[0].name === 'hidroksi'
    )
      aliases.push('laktik asit');
    if (
      principal === 'acid' &&
      n === 2 &&
      best.subs.length === 1 &&
      best.subs[0].loc === 2 &&
      best.subs[0].name === 'amino'
    )
      aliases.push('glisin');
    if (
      principal === 'acid' &&
      n === 3 &&
      best.locs.length === 1 &&
      best.subs.length === 1 &&
      best.subs[0].loc === 2 &&
      best.subs[0].name === 'amino'
    )
      aliases.push('alanin');
    if (
      principal === 'ketone' &&
      best.locs.length === 1 &&
      best.subs.length === 0 &&
      best.u.d.length + best.u.t.length === 0
    ) {
      const pos = best.locs[0],
        left = pos - 1,
        right = n - pos;
      aliases.push(
        left === right
          ? MULT[2] + alkyl(left) + ' keton'
          : [alkyl(left), alkyl(right)].sort((a, b) => prefixCompare(a, b)).join(' ') + ' keton'
      );
    }
    if (
      principal === 'ketone' &&
      best.locs.length === 1 &&
      m.atoms.every((a) => a.element === 'C' || a.element === 'O') &&
      m.atoms.filter((a) => a.element === 'O').length === 1 &&
      !best.u.d.length &&
      !best.u.t.length
    ) {
      const center = feat.ketone[0],
        neighbors = adj(m, center).filter((a) => m.atoms[a.id].element === 'C');
      if (neighbors.length === 2) {
        const names = neighbors.map((a) => radical(m, a.id, new Set([center])).common).sort(prefixCompare);
        aliases.push(
          names[0] === names[1]
            ? (/\d/.test(names[0]) ? 'bis(' + names[0] + ')' : 'di' + names[0]) + ' keton'
            : names.map((s) => (/\d/.test(s) ? '(' + s + ')' : s)).join(' ') + ' keton'
        );
        if (names.includes('fenil') && names.includes('metil')) aliases.push('asetofenon');
      }
    }
    const group = principal || (best.u.d.length ? 'alkene' : best.u.t.length ? 'alkyne' : 'alkane');
    const steps = [
      principal
        ? { acid: 'Karboksil', aldehyde: 'Aldehit', ketone: 'Keton', alcohol: 'Hidroksil', amine: 'Amino' }[principal] +
          ' grubu son eki belirler.'
        : 'Önce karbon iskeletini ve varsa çoklu bağları bul.',
      `${n} karbonlu ana zincir seçilir: ${alkane(n)}.`,
      principal
        ? `Ana gruba ${best.locs.join(', ')} numarası verilir; bu öncelik çoklu bağlardan önce gelir.`
        : best.u.d.length || best.u.t.length
          ? `Çoklu bağların lokantları: ${best.u.d
              .concat(best.u.t)
              .sort((a, b) => a - b)
              .join(', ')}.`
          : 'Numaralandırmada ilk farkta küçük lokant seçilir; numaralar toplanmaz.',
      best.subs.length
        ? `Dallar ve ön ekler: ${best.subs
            .slice()
            .sort((a, b) => prefixCompare(a.name, b.name) || a.loc - b.loc)
            .map(
              (s) =>
                s.loc +
                '-' +
                (SIMPLE_PREFIXES.has(s.name) || (/^[^\d]*$/.test(s.name) && simpleRadical.test(s.name))
                  ? s.name
                  : '(' + s.name + ')')
            )
            .join(', ')}. Sıra uluslararası ön ek adlarına göre belirlenir; basit grupların di/tri çarpanları sayılmaz.`
        : 'Ek bir dal ya da ön ek yok.'
    ];
    return {
      name,
      aliases: [...new Set(aliases)],
      score: best.score,
      chain: best.path,
      steps,
      group,
      principal,
      locants: best.locs,
      unsaturation: best.u
    };
  }
  function ringOrder(m, r) {
    const out = [];
    for (const start of r.ids)
      for (const dir of [-1, 1]) {
        const k = r.ids.indexOf(start);
        out.push(r.ids.map((_, j) => r.ids[(k + dir * j + r.ids.length * 3) % r.ids.length]));
      }
    return out;
  }
  function ringSubs(m, path, excluded = new Set(), options = {}) {
    const p = new Set([...path, ...excluded]),
      subs = [];
    for (let k = 0; k < path.length; k++)
      for (const a of adj(m, path[k]).filter((a) => !p.has(a.id))) {
        const el = m.atoms[a.id].element,
          loc = k + 1;
        let name,
          kind = 'prefix';
        if (el === 'C') {
          const nb = adj(m, a.id),
            oxo = nb.some((a) => m.atoms[a.id].element === 'O' && a.order === 2),
            oh = nb.some((a) => m.atoms[a.id].element === 'O' && a.order === 1 && adj(m, a.id).length === 1);
          if (oxo && oh) {
            name = 'karboksi';
            kind = 'acid';
          } else if (oxo && hydrogens(m, a.id) === 1) {
            name = 'formil';
            kind = 'aldehyde';
          } else if (oxo) {
            throw Error('Aromatik keton: ayrı karbonil ana zinciri gerekir.');
          } else {
            name = substituentLabel(radical(m, a.id, p), options);
          }
        } else if (el === 'O') {
          if (a.order === 2) {
            name = 'okso';
            kind = 'ketone';
          } else if (adj(m, a.id).length === 1) {
            name = 'hidroksi';
            kind = 'alcohol';
          } else {
            const b = adj(m, a.id).find((b) => b.id !== path[k]);
            name = alkoxyLabel(radical(m, b.id, new Set([...p, a.id])), options);
          }
        } else if (el === 'N') {
          if (m.atoms[a.id].charge === 1) name = 'nitro';
          else {
            name = 'amino';
            kind = 'amine';
          }
        } else name = { F: 'floro', Cl: 'kloro', Br: 'bromo', I: 'iyodo' }[el];
        if (!name) throw Error('Kapsam dışı halka grubu.');
        subs.push({ loc, name, kind, id: a.id });
      }
    return subs;
  }
  function nameRing(m, r, options = {}) {
    const first = ringSubs(m, r.ids, new Set(), options),
      principal = ['acid', 'aldehyde', 'ketone', 'alcohol', 'amine'].find((k) => first.some((s) => s.kind === k));
    let best;
    for (const path of ringOrder(m, r)) {
      const subs = ringSubs(m, path, new Set(), options),
        major = principal ? subs.filter((s) => s.kind === principal) : [],
        rest = subs.filter((s) => s.kind !== principal),
        u = unsaturation(m, [...path, path[0]]);
      if (major.length > 1 && r.aromatic) throw Error('Çoklu aromatik son ek kapsamı.');
      if (major.length && major[0].loc !== 1) continue;
      const score = [
        ...major.map((s) => s.loc).sort((a, b) => a - b),
        0,
        ...(!r.aromatic ? u.d : []),
        0,
        ...rest.map((s) => s.loc).sort((a, b) => a - b),
        0,
        ...rest
          .slice()
          .sort((a, b) => prefixCompare(a.name, b.name) || a.loc - b.loc)
          .map((s) => s.loc)
      ];
      if (!best || cmp(score, best.score) < 0) best = { path, subs, rest, major, u, score };
    }
    const n = r.ids.length,
      base = r.aromatic
        ? { acid: 'benzoik asit', aldehyde: 'benzaldehit', alcohol: 'fenol', amine: 'anilin' }[principal] || 'benzen'
        : 'siklo' +
          (principal === 'acid'
            ? alkane(n) + (!legacy && best.rest.length ? '-1-' : '') + 'karboksilik asit'
            : principal === 'aldehyde'
              ? alkane(n) + 'karbaldehit'
              : suffixName(
                  n,
                  best.u,
                  principal,
                  best.major.map((s) => s.loc),
                  best.rest.length > 0
                ));
    let prefix = prefixName(
        best.rest,
        !principal && best.rest.length === 1 && (r.aromatic || (!best.u.d.length && !best.u.t.length))
      ),
      name = prefix + base,
      aliases = [];
    if (
      !principal &&
      best.rest.length === 1 &&
      (r.aromatic || (!best.u.d.length && !best.u.t.length)) &&
      equivalentParentSites(m, best.path)
    )
      aliases.push(prefixName(best.rest) + base);
    if (!principal && allPrefixLocantsOptional(m, best.path, best.rest))
      aliases.push(prefixName(best.rest, 'all') + base);
    if (!legacy && !r.aromatic && principal === 'acid')
      aliases.push(prefix + 'siklo' + alkane(n) + '-1-karboksilik asit');
    if (!legacy && !r.aromatic && !principal && best.u.d.length === 1)
      aliases.push(
        prefix + 'siklo' + ROOTS[n] + 'en',
        prefix + 'siklo' + ROOTS[n] + '-1-en',
        prefix + (prefix ? '-' : '') + '1-siklo' + ROOTS[n] + 'en'
      );
    if (r.aromatic && principal && ['alcohol', 'amine'].includes(principal) && best.rest.length === 0)
      aliases.push(principal === 'alcohol' ? 'hidroksibenzen' : 'aminobenzen');
    if (r.aromatic && ['alcohol', 'amine'].includes(principal))
      aliases.push(prefixName(best.subs, best.subs.length === 1) + 'benzen');
    if (
      r.aromatic &&
      ['alcohol', 'amine'].includes(principal) &&
      best.subs.length === 1 &&
      equivalentParentSites(m, best.path)
    )
      aliases.push(prefixName(best.subs) + 'benzen');
    if (
      !r.aromatic &&
      principal === 'amine' &&
      best.major.length === 1 &&
      !best.rest.length &&
      !best.u.d.length &&
      !best.u.t.length &&
      equivalentParentSites(m, best.path)
    )
      aliases.push('siklo' + alkane(n) + 'amin');
    if (r.aromatic && !principal && best.subs.some((s) => s.name === 'metil')) {
      const variants = ringOrder(m, r)
        .map((p) => ringSubs(m, p, new Set(), options))
        .filter((s) => s.some((x) => x.name === 'metil' && x.loc === 1))
        .map((s) => s.filter((x) => !(x.name === 'metil' && x.loc === 1)));
      variants.sort(
        (a, b) =>
          cmp(
            a.map((x) => x.loc).sort((x, y) => x - y),
            b.map((x) => x.loc).sort((x, y) => x - y)
          ) ||
          cmp(
            a
              .slice()
              .sort((x, y) => prefixCompare(x.name, y.name))
              .map((x) => x.loc),
            b
              .slice()
              .sort((x, y) => prefixCompare(x.name, y.name))
              .map((x) => x.loc)
          )
      );
      if (variants.length) aliases.push(prefixName(variants[0]) + 'toluen');
    }
    if (r.aromatic && !principal && best.subs.length === 1) {
      const s = best.subs[0];
      if (s.name === 'metil') aliases.push('toluen');
      if (s.name === 'propan-2-il') aliases.push('izopropilbenzen', 'kümen');
    }
    if (r.aromatic && best.subs.length === 2 && !principal && best.subs.every((s) => s.name === 'metil')) {
      const distance = Math.abs(best.subs[0].loc - best.subs[1].loc),
        p = { 1: 'o', 2: 'm', 3: 'p' }[Math.min(distance, 6 - distance)];
      aliases.push(p + '-ksilen', { o: 'orto', m: 'meta', p: 'para' }[p] + '-ksilen');
    }
    if (r.aromatic && best.subs.length === 2) {
      const a = best.subs[0],
        b = best.subs[1],
        d = Math.min(Math.abs(a.loc - b.loc), 6 - Math.abs(a.loc - b.loc)),
        op = { 1: 'o', 2: 'm', 3: 'p' }[d],
        long = { 1: 'orto', 2: 'meta', 3: 'para' }[d];
      if (principal) {
        const s = best.rest[0];
        aliases.push(op + '-' + s.name + base, long + '-' + s.name + base);
      } else if (a.name === b.name) aliases.push(op + '-di' + a.name + 'benzen', long + '-di' + a.name + 'benzen');
      const methyl = best.subs.find((s) => s.name === 'metil');
      if (methyl && !principal) {
        const other = best.subs.find((s) => s !== methyl);
        aliases.push(
          op + '-' + other.name + 'toluen',
          long + '-' + other.name + 'toluen',
          d + 1 + '-' + other.name + 'toluen'
        );
      }
    }
    if (
      r.aromatic &&
      principal === 'acid' &&
      best.rest.length === 1 &&
      best.rest[0].loc === 2 &&
      best.rest[0].name === 'hidroksi'
    )
      aliases.push('salisilik asit');
    if (r.aromatic && !principal && best.subs.length === 1 && best.subs[0].name === 'metoksi') aliases.push('anisol');
    if (r.aromatic && principal === 'alcohol' && best.rest.length === 1 && best.rest[0].name === 'metil') {
      const pos = { 2: 'o', 3: 'm', 4: 'p' }[best.rest[0].loc];
      if (pos) aliases.push(pos + '-krezol', { o: 'orto', m: 'meta', p: 'para' }[pos] + '-krezol');
    }
    if (!r.aromatic && principal === 'alcohol' && best.major.length === 1) {
      const b = 'siklo' + (best.u.d.length ? hydroName(n, best.u, true) : alkane(n)) + 'ol';
      if (!best.rest.length) aliases.push(b);
      else if (!best.u.d.length && !best.u.t.length) aliases.push(prefix + b);
    }
    if (!r.aromatic && principal === 'ketone' && best.major.length === 1 && !best.u.d.length)
      aliases.push(prefix + 'siklo' + alkane(n) + 'on');
    if (!r.aromatic && !best.u.d.length && ['alcohol', 'amine'].includes(principal)) {
      const locs = best.major.map((s) => s.loc).join(',');
      aliases.push(
        prefix +
          (prefix ? '-' : '') +
          locs +
          '-siklo' +
          alkane(n) +
          (MULT[best.major.length] || '') +
          (principal === 'alcohol' ? 'ol' : 'amin')
      );
    }
    return {
      name,
      aliases,
      chain: best.path,
      group: r.aromatic ? 'aromatic' : 'cyclic',
      principal,
      steps: [
        r.aromatic
          ? 'Altıgen ve iç çember, benzenin delokalize aromatik bağlarını gösterir.'
          : `${n} karbonlu tek halka: siklo${alkane(n)}.`,
        principal
          ? 'Ana fonksiyonel grubun bağlı olduğu halka karbonu 1 olur.'
          : 'Tüm başlangıçlar ve iki yön karşılaştırılır; ilk farkta küçük lokant seçilir.',
        best.subs.length
          ? 'Bağlı gruplar: ' + best.subs.map((s) => s.loc + '-' + s.name).join(', ') + '.'
          : 'Halkaya ek grup bağlı değil.',
        r.aromatic && best.subs.length === 2
          ? 'İki grup arasındaki konum: 1,2 orto; 1,3 meta; 1,4 para.'
          : 'Aynı gruplar di/tri ile birleştirilir; ön ekler alfabetik yazılır.'
      ]
    };
  }
  function nameEther(m, options = {}) {
    const bridge = m.atoms
      .map((a, i) => ({ a, i }))
      .find(
        ({ a, i }) =>
          a.element === 'O' && adj(m, i).length === 2 && adj(m, i).every((a) => m.atoms[a.id].element === 'C')
      );
    if (!bridge) throw Error('Eter köprüsü yok.');
    const two = adj(m, bridge.i).map((a) => a.id),
      parts = two.map((i) => ({ start: i, ids: component(m, i), r: radical(m, i, new Set([bridge.i])) }));
    if (!legacy) return modernEther(m, parts, options);
    const mains = parts.slice().sort((a, b) => b.ids.length - a.ids.length);
    let best;
    for (const main of mains) {
      if (main.ids.length !== mains[0].ids.length) continue;
      try {
        const rr = m.rings.find((r) => r.ids.every((i) => main.ids.includes(i)));
        const result = rr
          ? nameRing(m, rr, options)
          : nameChain(m, main.ids, { ...options, mustInclude: [main.start] });
        if (!best || prefixCompare(result.name, best.name) < 0) best = result;
      } catch (e) {}
    }
    if (!best) throw Error('Eterin ana zinciri seçilemedi.');
    const r = parts.map((p) => p.r.common).sort(prefixCompare);
    best.aliases.push(
      (r[0] === r[1]
        ? /\d/.test(r[0])
          ? 'bis(' + r[0] + ')'
          : 'di' + r[0]
        : r.map((s) => (/\d/.test(s) ? '(' + s + ')' : s)).join(' ')) + ' eter'
    );
    best.group = 'ether';
    best.steps = [
      'C–O–C köprüsünde oksijene bağlı H yoktur; yapı eterdir.',
      'Bu örnekte büyük karbon bölümü ana iskelet, diğer bölüm alkoksi ön ekidir.',
      ...best.steps.slice(-2)
    ];
    return best;
  }
  // Rings outrank chains; then the longest chain of the whole molecule, the
  // larger number of prefixes and the lowest locants decide (P-44, P-45).
  function modernEther(m, parts, options) {
    let best;
    const found = parts.map((p) => {
      const rr = m.rings.find((r) => r.ids.every((i) => p.ids.includes(i)));
      return { ring: rr ? 1 : 0, result: rr ? nameRing(m, rr, options) : nameChain(m, p.ids, options) };
    });
    for (const f of found) {
      const rank = [-f.ring, -f.result.chain.length, ...(f.result.score || [])],
        order = best ? cmp(rank, best.rank) : -1;
      if (order < 0 || (order === 0 && prefixCompare(f.result.name, best.result.name) < 0))
        best = { rank, result: f.result };
    }
    const result = best.result,
      r = parts.map((p) => p.r.common).sort(prefixCompare);
    result.aliases.push(
      (r[0] === r[1]
        ? /\d/.test(r[0])
          ? 'bis(' + r[0] + ')'
          : 'di' + r[0]
        : r.map((s) => (/\d/.test(s) ? '(' + s + ')' : s)).join(' ')) + ' eter'
    );
    result.group = 'ether';
    result.steps = [
      'C–O–C köprüsünde oksijene bağlı H yoktur; yapı eterdir.',
      (best.rank[0] ? 'Halka ana iskelet olur' : 'En uzun karbon zinciri ana iskelet olur') +
        '; oksijenle bağlı diğer bölüm alkoksi ön ekiyle yazılır.',
      ...result.steps.slice(-2)
    ];
    return result;
  }
  function nameEster(m, options = {}) {
    let center, oxygen, alcoholStart;
    for (let i = 0; i < m.atoms.length; i++)
      if (m.atoms[i].element === 'C' && adj(m, i).some((a) => a.order === 2 && m.atoms[a.id].element === 'O')) {
        const o = adj(m, i).find((a) => a.order === 1 && m.atoms[a.id].element === 'O' && adj(m, a.id).length === 2);
        if (o) {
          center = i;
          oxygen = o.id;
          alcoholStart = adj(m, oxygen).find((a) => a.id !== i).id;
          break;
        }
      }
    if (center === undefined) throw Error('Ester grubu yok.');
    const radicalPart = radical(m, alcoholStart, new Set([oxygen])),
      clone = JSON.parse(JSON.stringify(m));
    // Turn the ester oxygen into OH in an independent, remapped acid graph.
    const remove = new Set(component(m, alcoholStart));
    const map = new Map(),
      newM = graph();
    newM.topic = 'acid';
    m.atoms.forEach((a, i) => {
      if (!remove.has(i)) map.set(i, atom(newM, a.element, a.charge));
    });
    for (const b of m.bonds) if (map.has(b.a) && map.has(b.b)) bond(newM, map.get(b.a), map.get(b.b), b.order);
    newM.rings = m.rings
      .filter((r) => r.ids.every((i) => map.has(i)))
      .map((r) => ({ ids: r.ids.map((i) => map.get(i)), aromatic: r.aromatic }));
    const aromaticAcidRing = newM.rings.find((r) => adj(newM, map.get(center)).some((a) => r.ids.includes(a.id)));
    if (aromaticAcidRing) newM.topic = aromaticAcidRing.aromatic ? 'aromatic' : 'cyclic';
    const acid = resolveName(newM, options),
      acidName = acid.name
        .replace(/oik asit$/, 'oat')
        .replace(/benzoik asit$/, 'benzoat')
        .replace(/karboksilik asit$/, 'karboksilat');
    if (acidName === acid.name) throw Error('Ester asit adı çevrilemedi.');
    const radicalName = substituentLabel(radicalPart, options),
      result = {
        name: radicalName + ' ' + acidName,
        aliases: [radicalPart.common + ' ' + acidName, acid.name + ' ' + radicalPart.common + ' esteri'],
        chain: acid.chain.map((i) => [...map.entries()].find((e) => e[1] === i)[0]),
        group: 'ester',
        steps: [
          'Ester grubu C(=O)–O–C içerir; C=O ile köprü oksijeni yan yanadır.',
          `Oksijenin alkol tarafı: ${radicalName}. Bu ad önce gelir.`,
          `Asit tarafı: ${acid.name}. Karbonil karbonu asit tarafının sayımına dahildir.`,
          'Asit adı -oat (benzoik asitte -benzoat) olur; iki bölüm ayrı kelimedir.'
        ]
      };
    for (const alias of acid.aliases) {
      const old = alias === 'formik asit' ? 'formiyat' : alias.replace(/ik asit$/, 'at');
      if (old !== alias)
        result.aliases.push(radicalPart.common + ' ' + old, alias + ' ' + radicalPart.common + ' esteri');
    }
    return result;
  }
  function namePolyacid(m) {
    const acids = features(
        m,
        m.atoms.map((a, i) => i).filter((i) => m.atoms[i].element === 'C')
      ).acid,
      blocked = new Set(acids),
      ids = m.atoms.map((a, i) => i).filter((i) => m.atoms[i].element === 'C' && !blocked.has(i)),
      all = paths(m, ids),
      max = Math.max(...all.map((p) => p.length));
    let best;
    for (const path of all.filter((p) => p.length === max).flatMap((p) => [p, p.slice().reverse()])) {
      const locs = acids
        .map((a) => {
          const anchor = adj(m, a).find((b) => m.atoms[b.id].element === 'C');
          return anchor ? path.indexOf(anchor.id) + 1 : 0;
        })
        .sort((a, b) => a - b);
      if (locs.includes(0)) continue;
      const subs = [];
      for (let k = 0; k < path.length; k++)
        for (const a of adj(m, path[k]))
          if (!path.includes(a.id) && !blocked.has(a.id)) {
            if (m.atoms[a.id].element === 'O' && adj(m, a.id).length === 1) subs.push({ loc: k + 1, name: 'hidroksi' });
            else if (m.atoms[a.id].element === 'C')
              subs.push({ loc: k + 1, name: radical(m, a.id, new Set([...path, ...blocked])).name });
          }
      const score = [...locs, 0, ...subs.map((s) => s.loc)];
      if (!best || cmp(score, best.score) < 0) best = { path, locs, subs, score };
    }
    if (!best) throw Error('Polikarboksilik ana iskelet bulunamadı.');
    const pname =
      prefixName(best.subs) +
      alkane(best.path.length) +
      '-' +
      best.locs.join(',') +
      '-' +
      MULT[acids.length] +
      'karboksilik asit';
    return {
      name: pname,
      aliases: norm(pname) === norm('2-hidroksipropan-1,2,3-trikarboksilik asit') ? ['sitrik asit'] : [],
      chain: best.path,
      group: 'acid',
      steps: [
        `${acids.length} karboksil grubu var.`,
        `Bu adlandırmada ${best.path.length} karbonlu iskelete bağlı COOH karbonları, ana iskelet sayısına katılmaz.`,
        `Karboksil gruplarının bağlandığı iskelet karbonları: ${best.locs.join(', ')}.`,
        'Son ek: trikarboksilik asit.'
      ]
    };
  }
  function nameRaw(m, options = {}) {
    validate(m);
    if (m.special === 'naphthalene')
      return {
        name: 'naftalin',
        aliases: [],
        chain: m.rings[0].ids,
        group: 'aromatic',
        steps: [
          'İki benzen halkası bir kenarı paylaşır.',
          'Ortak iki karbon bir kez sayılır: 6 + 6 − 2 = 10 C.',
          'Korunmuş IUPAC adı: naftalin.'
        ]
      };
    if (m.special === 'biphenyl')
      return {
        name: '1,1′-bifenil',
        aliases: ['bifenil', 'fenilbenzen', 'difenil'],
        chain: m.rings[0].ids,
        group: 'aromatic',
        steps: [
          'İki benzen halkası tek bağla birbirine bağlıdır.',
          'Halkalar atom paylaşmaz: 6 + 6 = 12 C.',
          'Halka birleşiminin IUPAC adı 1,1′-bifenildir; yaygın adı bifenildir.'
        ]
      };
    if (m.special === 'styrene')
      return {
        name: 'etenilbenzen',
        aliases: ['stiren', 'vinilbenzen'],
        chain: m.rings[0].ids,
        group: 'aromatic',
        steps: [
          'Benzen halkasına CH=CH₂ bağlı.',
          'Bu iki karbonlu grup etenil (vinil) grubudur.',
          'Etenilbenzenin korunmuş adı stirendir.'
        ]
      };
    if (m.special === 'benzylAlcohol') {
      const set = new Set(m.rings[0].ids),
        c = m.atoms.findIndex((a, i) => a.element === 'C' && !set.has(i));
      return {
        name: 'fenilmetanol',
        aliases: ['benzil alkol'],
        chain: [c],
        group: 'alcohol',
        steps: [
          'OH halka karbonuna değil, CH₂ karbonuna bağlıdır.',
          'Bu nedenle fenol adı kullanılamaz.',
          'Metanol iskeletine fenil bağlı: fenilmetanol (benzil alkol).'
        ]
      };
    }
    if (m.special === 'benzylHalide') {
      const set = new Set(m.rings[0].ids),
        c = m.atoms.findIndex((a, i) => a.element === 'C' && !set.has(i)),
        hal = adj(m, c).find((a) => ['F', 'Cl', 'Br', 'I'].includes(m.atoms[a.id].element));
      const el = m.atoms[hal.id].element,
        p = { F: 'floro', Cl: 'kloro', Br: 'bromo', I: 'iyodo' }[el];
      return {
        name: '(' + p + 'metil)benzen',
        aliases: ['benzil ' + { F: 'florür', Cl: 'klorür', Br: 'bromür', I: 'iyodür' }[el]],
        chain: m.rings[0].ids,
        group: 'aromatic',
        steps: [
          'Halojen, halkaya doğrudan değil CH₂ yan zincirine bağlıdır.',
          'Halka üzerindeki grup: ' + p + 'metil.',
          'Benzen–CH₂ grubu benzil olarak da adlandırılır.'
        ]
      };
    }
    if (m.special === 'phenylhydrazine')
      return {
        name: 'fenilhidrazin',
        aliases: [],
        chain: m.rings[0].ids,
        group: 'aromatic',
        steps: [
          'Benzen halkasına –NH–NH₂ bağlıdır.',
          'Bu yapı anilindeki tek N atomundan farklıdır.',
          'Bileşiğin adı: fenilhidrazin.'
        ]
      };
    if (m.special === 'benzophenone')
      return {
        name: 'difenilmetanon',
        aliases: ['benzofenon', 'difenil keton'],
        chain: [
          m.atoms.findIndex(
            (a, i) => a.element === 'C' && adj(m, i).some((b) => b.order === 2 && m.atoms[b.id].element === 'O')
          )
        ],
        group: 'ketone',
        steps: [
          'Karbonil karbonunun iki yanında da fenil grubu var.',
          'Karbonil H taşımaz; yapı aldehit değil ketondur.',
          'İki fenil, metanon karboniline bağlıdır: difenilmetanon. Yaygın adı benzofenondur.'
        ]
      };
    if (m.topic === 'ester') return nameEster(m, options);
    if (m.topic === 'ether') return nameEther(m, options);
    if (m.polyacid) return namePolyacid(m);
    const mainRing = m.rings.find((r) => !m.sidePhenyl || r.ids[0] !== m.sidePhenyl);
    if (mainRing && (m.topic === 'aromatic' || m.topic === 'cyclic' || m.mainCyclic))
      return nameRing(m, mainRing, options);
    const ringAtoms = new Set(m.rings.flatMap((r) => r.ids));
    const ids = m.atoms.map((a, i) => i).filter((i) => m.atoms[i].element === 'C' && !ringAtoms.has(i));
    return nameChain(m, ids, options);
  }
  const COMMON_NAMES = new Set(
    [
      'formaldehit',
      'asetaldehit',
      'propiyonaldehit',
      'bütiraldehit',
      'formik asit',
      'asetik asit',
      'propiyonik asit',
      'bütirik asit',
      'valerik asit',
      'oksalik asit',
      'malonik asit',
      'süksinik asit',
      'aseton',
      'etilen glikol',
      'glikol',
      'gliserin',
      'gliserol',
      'etilen',
      'propilen',
      'asetilen',
      'izobütan',
      'izopentan',
      'neopentan',
      'tetrametilmetan',
      'laktik asit',
      'glisin',
      'alanin',
      'toluen',
      'kümen',
      'salisilik asit',
      'sitrik asit',
      'benzofenon',
      'asetofenon',
      'anisol',
      'bifenil',
      'difenil',
      'o-ksilen',
      'm-ksilen',
      'p-ksilen',
      'orto-ksilen',
      'meta-ksilen',
      'para-ksilen',
      'o-krezol',
      'm-krezol',
      'p-krezol',
      'orto-krezol',
      'meta-krezol',
      'para-krezol'
    ].map(norm)
  );
  function commonNamesFor(result) {
    const named = result.aliases.filter((s) => COMMON_NAMES.has(norm(s)));
    const classes = result.aliases.filter(
      (s) =>
        !/[\d]/.test(s) &&
        (/ (?:alkol|eter|keton|asetilen)$/.test(s) ||
          /^(?:benzil (?:florür|klorür|bromür|iyodür))$/.test(s) ||
          / (?:formiyat|asetat|propiyonat|bütirat|valerat|oksalat|malonat|süksinat|laktat)$/.test(s) ||
          /^(?:metil|etil|propil|izopropil|bütil)amin$/.test(s))
    );
    return [...new Set([...named, ...classes])].filter((s) => norm(s) !== norm(result.name));
  }
  function resolveName(m, options = {}) {
    const collectPrefixes = options.collectPrefixes || new Map(),
      result = nameRaw(m, { ...options, collectPrefixes });
    if (!options.prefixNames && !options.noVariants) {
      let selections = [{}];
      for (const [prefix, alternatives] of collectPrefixes)
        selections = selections.flatMap((choice) => [
          choice,
          ...alternatives.map((alternative) => ({ ...choice, [prefix]: alternative }))
        ]);
      for (const prefixNames of selections.slice(1)) {
        const alternate = nameRaw(m, { ...options, prefixNames });
        if (norm(alternate.name) !== norm(result.name)) result.aliases.push(alternate.name, ...alternate.aliases);
      }
    }
    result.aliases = [...new Set(result.aliases)];
    if (m.stereo) {
      const descriptor = m.stereo.type;
      if (!['cis', 'trans'].includes(descriptor)) throw Error('Geometri tanımlanamadı.');
      result.aliases = [result.name, ...result.aliases].flatMap((a) =>
        ['', ...(legacy ? [] : [result.unsaturation.d[0]])].flatMap((n) => [
          ...(n === '' ? [descriptor + '-' + a] : []),
          '(' + n + (descriptor === 'cis' ? 'Z' : 'E') + ')-' + a
        ])
      );
      result.name = descriptor + '-' + result.name;
      result.steps.push(
        descriptor === 'cis'
          ? 'Çift bağın iki karbonundaki karbon zincirleri aynı tarafta: cis.'
          : 'Çift bağın iki karbonundaki karbon zincirleri karşı tarafta: trans.'
      );
    }
    result.commonNames = commonNamesFor(result);
    result.aliases = result.aliases.filter((s) => !unapprovedPrefix(s));
    return result;
  }
  function name(m, options = {}) {
    // Same scope as before: a structure the earlier namer rejects stays rejected.
    let old;
    legacy = true;
    try {
      old = resolveName(m, { ...options, noVariants: true });
    } finally {
      legacy = false;
    }
    let result;
    try {
      result = resolveName(m, options);
    } catch (e) {
      result = old;
    }
    const seen = new Set([key(result.name)]);
    result.aliases = result.aliases.filter((a) => {
      const k = key(a);
      if (seen.has(k)) return false;
      seen.add(k);
      return true;
    });
    delete result.score;
    return result;
  }
  // Redundant-locant spellings such as 2-(1-bromometil) are never shown, but an
  // answer that was right in 1.6 stays right.
  function earlierNames(m) {
    legacy = true;
    try {
      const r = resolveName(m);
      return [r.name, ...r.aliases];
    } catch (e) {
      return [];
    } finally {
      legacy = false;
    }
  }
  function addBranches(m, backbone, level, budget) {
    const repeats = level === 1 ? rand(0, 1) : level === 2 ? rand(0, 2) : rand(1, 4);
    for (let k = 0; k < repeats; k++) {
      const candidates = backbone.filter((i) => hydrogens(m, i) >= 1);
      if (!candidates.length || budget <= 0) break;
      const target = pick(candidates);
      if (level === 3 && budget >= 3 && chance(0.3)) {
        const tertiary = budget >= 4 && chance(0.35),
          r = attach(m, target, 'C');
        for (let j = 0; j < (tertiary ? 3 : 2); j++) attach(m, r, 'C');
        budget -= tertiary ? 4 : 3;
      } else {
        const size = level === 3 && chance(0.3) ? Math.min(budget, rand(2, 3)) : 1;
        addAlkyl(m, target, size);
        budget -= size;
      }
    }
    return budget;
  }
  function decorate(m, ids, count, types = ['Cl', 'Br', 'F', 'I']) {
    for (let k = 0; k < count; k++) {
      const available = ids.filter((i) => hydrogens(m, i) > 0);
      if (!available.length) break;
      const target = pick(available),
        what = pick(types);
      if (what === 'OH') {
        if (adj(m, target).some((a) => m.atoms[a.id].element === 'O') || adj(m, target).some((a) => a.order > 1))
          continue;
        addOH(m, target);
      } else if (what === 'NH2') attach(m, target, 'N');
      else if (what === 'NO2') addNitro(m, target);
      else attach(m, target, what);
    }
  }
  function generate(topic, settings = {}) {
    const level = settings.level || 2,
      maxC = Math.max(4, Math.min(10, settings.maxC || 10));
    let m = graph();
    m.topic = topic;
    if (topic === 'aromatic') {
      const variant = rand(0, level === 1 ? 9 : 15);
      if (variant === 14) {
        const a = ring(m, 6, true),
          b = ring(m, 6, true);
        bond(m, a[0], b[0]);
        m.special = 'biphenyl';
      } else if (variant === 15) {
        const a = ring(m, 6, true),
          extra = chain(m, 4);
        bond(m, a[1], extra[0], 1.5);
        bond(m, extra[3], a[0], 1.5);
        for (const b of m.bonds) if (extra.includes(b.a) && extra.includes(b.b)) b.order = 1.5;
        m.rings.push({ ids: [a[0], a[1], ...extra], aromatic: true });
        m.special = 'naphthalene';
      } else {
        const r = ring(m, 6, true);
        if (variant === 10) {
          const c = addAlkyl(m, r[0], 2);
          m.bonds.find((b) => b.a === c[0] && b.b === c[1]).order = 2;
          m.special = 'styrene';
        } else if (variant === 11) {
          const c = addAlkyl(m, r[0], 1);
          addOH(m, c[0]);
          m.special = 'benzylAlcohol';
        } else if (variant === 12) {
          const c = addAlkyl(m, r[0], 1);
          attach(m, c[0], pick(['Cl', 'Br']));
          m.special = 'benzylHalide';
        } else if (variant === 13) {
          const n = attach(m, r[0], 'N');
          attach(m, n, 'N');
          m.special = 'phenylhydrazine';
        } else {
          const kind = pick(['none', 'OH', 'NH2', 'COOH', 'CHO']);
          if (kind === 'OH') addOH(m, r[0]);
          else if (kind === 'NH2') attach(m, r[0], 'N');
          else if (kind === 'COOH') {
            const c = attach(m, r[0], 'C');
            acidAt(m, c);
          } else if (kind === 'CHO') {
            const c = attach(m, r[0], 'C');
            addCarbonyl(m, c);
          }
          const count = rand(0, level === 1 ? 1 : level === 2 ? 2 : 4),
            used = new Set(kind === 'none' ? [] : [r[0]]);
          for (let i = 0; i < count; i++) {
            const available = r.filter((c) => !used.has(c));
            if (!available.length) break;
            const c = pick(available);
            used.add(c);
            const g = pick(['methyl', 'ethyl', 'Cl', 'Br', 'F', 'NO2', ...(kind === 'COOH' ? ['OH'] : [])]);
            if (g === 'methyl') addAlkyl(m, c, 1);
            else if (g === 'ethyl') addAlkyl(m, c, 2);
            else if (g === 'NO2') addNitro(m, c);
            else if (g === 'OH') addOH(m, c);
            else attach(m, c, g);
          }
        }
      }
    } else if (topic === 'cyclic') {
      const n = rand(3, Math.min(maxC, 8)),
        r = ring(m, n);
      const functional = pick(['none', 'none', 'OH', 'diol', 'COOH', 'alkene']);
      if (functional === 'OH') addOH(m, r[0]);
      else if (functional === 'diol') {
        addOH(m, r[0]);
        addOH(m, pick(r.slice(1)));
      } else if (functional === 'COOH') {
        const c = attach(m, r[0], 'C');
        acidAt(m, c);
      } else if (functional === 'alkene') m.bonds.find((b) => b.a === r[0] && b.b === r[1]).order = 2;
      addBranches(m, r, level, level === 3 ? 4 : 2);
      if (level > 1) decorate(m, r, rand(0, 2));
    } else if (topic === 'ether') {
      const l = rand(1, Math.min(4, maxC)),
        r = rand(l, maxC),
        main = chain(m, r),
        small = chain(m, l),
        o = atom(m, 'O');
      bond(m, pick(main), o);
      bond(m, o, small[0]);
      addBranches(m, main, level, level === 3 ? 3 : 1);
      if (level > 1 && chance(0.22)) {
        m = graph();
        m.topic = topic;
        const a = ring(m, 6, true),
          s = chain(m, rand(1, 3)),
          o = atom(m, 'O');
        bond(m, a[0], o);
        bond(m, o, s[0]);
        if (chance(0.4)) attach(m, pick(a.slice(1)), 'Cl');
      } else if (level > 1 && chance(0.17)) {
        m = graph();
        m.topic = topic;
        const a = ring(m, rand(4, 6)),
          b = ring(m, rand(3, 4)),
          o = atom(m, 'O');
        bond(m, a[0], o);
        bond(m, o, b[0]);
      }
    } else if (topic === 'ester') {
      const n = rand(1, maxC),
        acid = chain(m, n),
        c = acid[0];
      addCarbonyl(m, c);
      const o = atom(m, 'O');
      bond(m, c, o);
      let alcohol;
      if (level > 1 && chance(0.2)) {
        alcohol = ring(m, 6, true);
      } else if (level === 3 && chance(0.2)) {
        alcohol = ring(m, rand(3, 6));
      } else {
        alcohol = chain(m, rand(1, Math.min(4, maxC)));
      }
      bond(m, o, alcohol[0]);
      addBranches(
        m,
        acid.filter((i) => i !== c),
        level,
        2
      );
      if (level > 1)
        decorate(
          m,
          acid.filter((i) => i !== c),
          rand(0, 2)
        );
      if (level > 1 && chance(0.2)) {
        m = graph();
        m.topic = topic;
        const r = ring(m, 6, true),
          c = attach(m, r[0], 'C');
        addCarbonyl(m, c);
        const o = attach(m, c, 'O'),
          s = chain(m, rand(1, 4));
        bond(m, o, s[0]);
      }
    } else if (topic === 'ketone' && level > 1 && chance(0.22)) {
      if (chance(0.5)) {
        const r = ring(m, rand(4, Math.min(6, maxC)));
        addCarbonyl(m, r[0]);
        m.mainCyclic = true;
        addBranches(m, r.slice(1), level, 3);
        decorate(m, r.slice(1), rand(0, 2));
      } else {
        const c = atom(m);
        addCarbonyl(m, c);
        addPhenyl(m, c);
        if (level === 3 && chance(0.2)) {
          addPhenyl(m, c);
          m.special = 'benzophenone';
        } else {
          const r = chain(m, rand(1, Math.min(4, maxC - 1)));
          bond(m, c, r[0]);
        }
      }
    } else if (topic === 'acid' && level === 3 && chance(0.08)) {
      const c = chain(m, rand(3, Math.min(6, maxC))),
        chosen = [c[0], pick(c.slice(1, -1)), c[c.length - 1]];
      for (const i of chosen) {
        const a = attach(m, i, 'C');
        acidAt(m, a);
      }
      if (chance(0.5)) addOH(m, chosen[1]);
      m.polyacid = true;
    } else {
      const min = {
        alkane: 1,
        alkene: 2,
        alkyne: 2,
        halo: 1,
        alcohol: 1,
        aldehyde: 1,
        ketone: 3,
        acid: 1,
        nitrogen: 1
      }[topic];
      if (min === undefined) throw Error('Bilinmeyen konu.');
      const n = rand(min, maxC),
        c = chain(m, n);
      if (topic === 'alkene' || topic === 'alkyne') {
        const count =
            level === 3 && n >= 4
              ? rand(1, Math.min(topic === 'alkene' ? 3 : 2, Math.floor(n / 2)))
              : level === 2 && n >= 4 && chance(0.2)
                ? 2
                : 1,
          used = new Set();
        for (let k = 0; k < count; k++) {
          const idx = Array.from({ length: n - 1 }, (_, i) => i).filter(
            (i) => !used.has(i) && !used.has(i - 1) && !used.has(i + 1)
          );
          if (!idx.length) break;
          const j = pick(idx);
          used.add(j);
          m.bonds.find((b) => b.a === c[j] && b.b === c[j + 1]).order = topic === 'alkene' ? 2 : 3;
        }
        if (topic === 'alkyne' && level > 1 && n >= 4 && chance(0.22)) {
          const b = m.bonds.filter((b) => b.order === 1 && hydrogens(m, b.a) >= 1 && hydrogens(m, b.b) >= 1);
          if (b.length) pick(b).order = 2;
        }
      } else if (topic === 'alcohol') {
        const count = level > 1 && n >= 2 && chance(0.3) ? rand(2, Math.min(3, n)) : 1;
        const selected = new Set();
        while (selected.size < count) selected.add(pick(c));
        for (const i of selected) addOH(m, i);
        if (level > 1 && chance(0.2) && n >= 3) {
          const choices = m.bonds.filter((b) => selected.has(b.a) === false && selected.has(b.b) === false);
          if (choices.length) pick(choices).order = chance(0.5) ? 2 : 3;
        }
      } else if (topic === 'aldehyde') {
        addCarbonyl(m, c[0]);
        if (level === 3 && n > 2 && chance(0.17)) addCarbonyl(m, c[n - 1]);
        if (level > 1 && n >= 3 && chance(0.2)) m.bonds.find((b) => b.a === c[n - 2] && b.b === c[n - 1]).order = 2;
      } else if (topic === 'ketone') {
        const a = pick(c.slice(1, -1));
        addCarbonyl(m, a);
        if (level === 3 && n >= 5 && chance(0.2)) {
          const other = c.slice(1, -1).filter((i) => Math.abs(i - a) > 1);
          if (other.length) addCarbonyl(m, pick(other));
        }
      } else if (topic === 'acid') {
        acidAt(m, c[0]);
        if (level > 1 && n >= 2 && chance(0.2)) acidAt(m, c[n - 1]);
        if (level > 1 && n >= 3 && chance(0.17)) {
          const b = m.bonds.find((b) => b.a === c[n - 2] && b.b === c[n - 1]);
          if (hydrogens(m, b.a) >= 1 && hydrogens(m, b.b) >= 1) b.order = 2;
        }
      } else if (topic === 'nitrogen') {
        if (chance(0.5)) addNitro(m, pick(c));
        else attach(m, pick(c), 'N');
      }
      const coreBefore = features(m, c);
      const banned = new Set([...coreBefore.acid, ...coreBefore.aldehyde]);
      const candidates = c.filter((i) => !banned.has(i));
      addBranches(m, candidates, level, level === 1 ? 1 : level === 2 ? 3 : 4);
      if (topic === 'halo') decorate(m, c, rand(1, level === 1 ? 1 : level === 2 ? 3 : 5));
      else if (level > 1)
        decorate(m, candidates, rand(0, level === 3 ? 3 : 1), [
          'Cl',
          'Br',
          ...(topic === 'acid' || topic === 'aldehyde' ? ['OH', 'NH2', 'NO2'] : [])
        ]);
      if (level === 3 && ['acid', 'aldehyde', 'ketone'].includes(topic) && chance(0.13)) {
        const a = candidates.filter((i) => hydrogens(m, i) > 0);
        if (a.length) {
          const target = pick(a),
            r = addPhenyl(m, target);
          m.sidePhenyl = r[0];
        }
      }
    }
    validate(m);
    const result = name(m);
    if (result.chain.length > maxC && !['aromatic', 'cyclic'].includes(topic)) throw Error('Ana zincir sınırı.');
    if (
      topic === 'alkene' &&
      level > 1 &&
      result.chain.length >= 4 &&
      !m.rings.length &&
      m.atoms.every((a) => a.element === 'C') &&
      m.bonds.filter((b) => b.order === 2).length === 1 &&
      m.atoms.length === result.chain.length &&
      chance(0.25)
    ) {
      const b = m.bonds.find((b) => b.order === 2);
      if (hydrogens(m, b.a) === 1 && hydrogens(m, b.b) === 1)
        m.stereo = { type: pick(['cis', 'trans']), between: [b.a, b.b] };
    }
    const finalResult = m.stereo ? name(m) : result,
      key = fingerprint(m) + (m.stereo ? '|' + m.stereo.type : '');
    return { molecule: m, key, ...finalResult, formula: formula(m), topic, level };
  }
  function next(settings, recent = [], lastKey = null) {
    const topics = (settings.topics || Object.keys(TOPICS)).filter((k) => TOPICS[k]);
    if (!topics.length) throw Error('En az bir konu seç.');
    let window = recent.slice(-700),
      adapted = false;
    for (let phase = 0; phase < 5; phase++) {
      const set = new Set(window),
        familyCount = {};
      for (const item of settings.lastTopics || []) familyCount[item] = (familyCount[item] || 0) + 1;
      const weights = topics.flatMap((t) => Array(Math.max(1, 5 - (familyCount[t] || 0))).fill(t));
      for (let i = 0; i < 350; i++) {
        try {
          const q = generate(pick(weights), settings);
          if (!set.has(q.key) && q.key !== lastKey) return { ...q, repeatWindowAdjusted: adapted };
        } catch (e) {}
      }
      window = window.slice(Math.ceil(window.length / 2));
      adapted = true;
    }
    // A one-structure filter still runs indefinitely, with an explicit repeat notice.
    for (let i = 0; i < 500; i++) {
      try {
        return { ...generate(pick(topics), settings), repeatWindowAdjusted: true };
      } catch (e) {}
    }
    throw Error('Bu ayarlarda yapı üretilemedi; daha geniş kapsam seç.');
  }
  // Letter case, hyphens, spaces, brackets and commas never matter. Every
  // locant here is a single digit, so "2 2 dimetil" equals "2,2-dimetil".
  const key = (s) =>
    norm(s)
      .replace(/[,.;:'_*\/]/g, '')
      .replace(/cyclo/g, 'siklo')
      .replace(/chl?oro/g, 'kloro')
      .replace(/fluoro/g, 'floro')
      .replace(/(^|[^y])i?[oy]?odo/g, (t, a) => (/iodo|yodo/.test(t) ? a + 'iyodo' : t))
      .replace(/hydro/g, 'hidro')
      .replace(/ph/g, 'f')
      .replace(/th/g, 't')
      .replace(/x/g, 'ks')
      .replace(/oksy/g, 'oksi')
      .replace(/yl/g, 'il')
      .replace(/(^|\d)tbut/g, '$1terbut');
  root.Chem = {
    TOPICS,
    ROOTS,
    graph,
    atom,
    bond,
    chain,
    ring,
    attach,
    addAlkyl,
    addOH,
    addNitro,
    addCarbonyl,
    acidAt,
    addPhenyl,
    validate,
    formula,
    hydrogens,
    adj,
    fingerprint,
    name,
    generate,
    next,
    earlierNames,
    norm,
    key,
    latin,
    unapprovedPrefix,
    radical,
    internationalName,
    prefixCompare,
    prefixName
  };
  if (typeof module !== 'undefined') {
    module.exports = root.Chem;
    require('./answers.js');
  }
})(typeof window !== 'undefined' ? window : globalThis);

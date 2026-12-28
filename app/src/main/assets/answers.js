/* Answer reading for the naming game: what counts as the same name, which
 * slips are forgiven, and why an answer was refused. Names, structures and
 * their accepted alternatives always come from chemistry.js. */
(function (root) {
  'use strict';
  const C = root.Chem;
  const { ROOTS, norm, key, latin, unapprovedPrefix } = C;

  // Flat grammar of names in key() form (no hyphens or brackets). It guards
  // against reading one real name as a slip for another: etil/metil, an/en/in.
  const ROOT =
    '(?:' +
    ROOTS.filter(Boolean)
      .map(latin)
      .sort((a, b) => b.length - a.length)
      .join('|') +
    ')';
  const TIMES = '(?:di|tri|tetra|penta|hekza|hepta|okta|bis|tris|tetrakis)?';
  const PREFIX =
    '(?:floro|kloro|bromo|iyodo|nitro|amino|hidroksi|okso|karboksi|formil|fenil|fenoksi|benzil|vinil|etenil|etinil' +
    '|izopropil|izopropoksi|terbutil|terbutoksi|izobutil|sekbutil|neopentil' +
    '|(?:siklo)?' +
    ROOT +
    '(?:il|oksi|an\\d*il)(?:oksi)?)';
  const CHAIN =
    '(?:siklo)?' +
    ROOT +
    '(?:a(?=\\d*(?:di|tri|tetra)))?(?:\\d*' +
    TIMES +
    '(?:an|en|in))+' +
    '(?:\\d*' +
    TIMES +
    '(?:ol|on|al|amin|oikasit|oat|karboksilikasit|karboksilat|karbaldehit))?';
  const PARENT =
    '(?:benzen|toluen|ksilen|krezol|anisol|fenol|anilin|benzaldehit|benzoikasit|benzoat|naftalin|hidrazin|bifenil' +
    '|eter|esteri?|keton|alkol|amin|aldehit|asetilen|florur|klorur|bromur|iyodur|formiyat|asetat)';
  const NAME = new RegExp(
    '^(?:cis|trans|\\d?[ze]|orto|meta|para|[omp])?(?:\\d*' +
      TIMES +
      PREFIX +
      ')*\\d*(?:' +
      CHAIN +
      '|' +
      PARENT +
      ')(?:' +
      PREFIX +
      'esteri)?$'
  );

  /** One missing, extra, wrong or swapped letter. */
  function oneEdit(a, b) {
    if (Math.abs(a.length - b.length) > 1) return false;
    let i = 0;
    while (i < a.length && i < b.length && a[i] === b[i]) i++;
    const x = a.slice(i),
      y = b.slice(i);
    const wrong = x.slice(1) === y.slice(1),
      missing = x === y.slice(1),
      extra = x.slice(1) === y;
    const swapped = x.length > 1 && x[0] === y[1] && x[1] === y[0] && x.slice(2) === y.slice(2);
    return wrong || missing || extra || swapped;
  }

  const LETTERS = 'abcdefghijklmnoprstuvyz';
  function neighbours(word) {
    const out = new Set([word]);
    for (let i = 0; i <= word.length; i++) {
      const head = word.slice(0, i),
        tail = word.slice(i);
      if (tail) out.add(head + tail.slice(1));
      if (tail.length > 1) out.add(head + tail[1] + tail[0] + tail.slice(2));
      for (const c of LETTERS) {
        out.add(head + c + tail);
        if (tail) out.add(head + c + tail.slice(1));
      }
    }
    return out;
  }

  /** Numbers must match exactly. A letter slip passes only when the typed text
   * is not itself a name and could not equally be a slip for another name. */
  function misspelled(typed, target, accepted) {
    const split = (s) => s.match(/\d+|\D+/g) || [];
    const a = split(typed),
      b = split(target);
    if (a.length !== b.length || NAME.test(typed)) return false;
    let slips = 0;
    for (let i = 0; i < a.length; i++) {
      if (a[i] === b[i]) continue;
      if (/\d/.test(a[i] + b[i]) || ++slips > 2 || !oneEdit(a[i], b[i])) return false;
      for (const word of neighbours(a[i])) {
        if (word === b[i]) continue;
        const other = [...b.slice(0, i), word, ...b.slice(i + 1)].join('');
        if (NAME.test(other) && !accepted.has(other)) return false;
      }
    }
    return true;
  }

  function acceptedKeys(q) {
    const earlier = q.molecule ? C.earlierNames(q.molecule) : [];
    return new Set([q.name, ...q.aliases, ...earlier].filter((a) => !unapprovedPrefix(a)).map(key));
  }

  function answer(q, input) {
    if (unapprovedPrefix(input)) return false;
    const typed = key(input);
    if (!typed) return false;
    const accepted = acceptedKeys(q);
    return accepted.has(typed) || [...accepted].some((k) => misspelled(typed, k, accepted));
  }

  /** Recognize missing locant blocks or list entries without repairing them.
   * Wrong numbers, reordered words and other isomers do not match. */
  function omittedLocants(input, reference) {
    const target = norm(input),
      source = norm(reference),
      memo = new Map();
    const numbers = (s) => s.match(/^\d+(?:,\d+)*/)?.[0];
    function match(i, j, missing) {
      const id = i + ':' + j + ':' + missing;
      if (memo.has(id)) return memo.get(id);
      let result = false;
      if (i === source.length) result = j === target.length && missing;
      else if (/\d/.test(source[i])) {
        const block = numbers(source.slice(i)),
          typed = numbers(target.slice(j));
        result =
          match(i + block.length, j, true) ||
          (target.startsWith(block, j) && match(i + block.length, j + block.length, missing));
        if (!result && typed) {
          const wanted = block.split(','),
            present = typed.split(',');
          let k = 0;
          for (const value of wanted) if (value === present[k]) k++;
          if (present.length < wanted.length && k === present.length)
            result = match(i + block.length, j + typed.length, true);
        }
      } else if (source[i] === target[j]) result = match(i + 1, j + 1, missing);
      memo.set(id, result);
      return result;
    }
    return match(0, 0, false);
  }

  // Same numbered prefixes on the same parent, only in another order. Names
  // with nested branches are left out: there a moved number changes the compound.
  const UNIT = new RegExp('\\d+' + TIMES + PREFIX, 'y');
  function units(text) {
    const list = [];
    UNIT.lastIndex = 0;
    let end = 0,
      m;
    while ((m = UNIT.exec(text))) {
      list.push(m[0]);
      end = UNIT.lastIndex;
    }
    return { list, rest: text.slice(end) };
  }
  function reordered(input, reference) {
    const words = (s) => String(s).trim().split(/\s+/);
    let a = key(input),
      b = key(reference);
    if (/oat$/.test(b)) {
      const alkyl = key(words(reference)[0]);
      if (!a.startsWith(alkyl)) return false;
      a = a.slice(alkyl.length);
      b = b.slice(alkyl.length);
    }
    const x = units(a),
      y = units(b);
    return (
      y.list.length > 1 &&
      x.rest === y.rest &&
      x.list.join() !== y.list.join() &&
      x.list.sort().join() === y.list.sort().join()
    );
  }

  const ISSUES = {
    'missing-locant': {
      title: 'Konum numarası eksik.',
      message:
        'Konum numarası eksik veya numara listesi tamamlanmamış. Bağ ve grupların yerini belirten gerekli sayıları yaz.'
    },
    'prefix-order': {
      title: 'Ön ek sırası farklı.',
      message:
        'Yapıyı doğru okudun, ön eklerin sırası farklı. Sıra uluslararası adlara göredir (bromo, chloro, ethyl, fluoro, iodo, methyl); di/tri sayılmaz.'
    }
  };
  /** Explains a refused answer; never turns it into a correct one. */
  function answerIssue(q, input) {
    if (!String(input).trim() || unapprovedPrefix(input) || answer(q, input)) return null;
    const names = [q.name, ...q.aliases],
      report = (kind) => ({ kind, ...ISSUES[kind] });
    if (names.some((n) => omittedLocants(input, n))) return report('missing-locant');
    if (names.some((n) => reordered(input, n))) return report('prefix-order');
    return null;
  }

  Object.assign(C, { answer, answerIssue, misspelled, oneEdit, NAME });
  if (typeof module !== 'undefined') module.exports = C;
})(typeof window !== 'undefined' ? window : globalThis);

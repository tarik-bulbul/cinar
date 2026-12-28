(function (root) {
  'use strict';
  const F = root.FunctionalChem,
    C = root.Chem,
    D = root.Draw,
    $ = (id) => document.getElementById('fg-' + id),
    esc = D.esc;
  const emptyStats = () => ({ points: 0, total: 0, correct: 0, streak: 0, best: 0, generated: 0, reviews: 0 });
  const defaults = () => ({
    stats: emptyStats(),
    mistakes: {},
    recent: [],
    lastGroups: [],
    view: 'semi',
    current: null
  });
  let getState, save, notify;
  function rebuild(q) {
    return { ...F.describe(q.molecule), level: [1, 2, 3].includes(q.level) ? q.level : 2 };
  }
  function sanitize(data) {
    const fresh = defaults();
    if (data === undefined) return fresh;
    if (!data || !data.stats || !data.mistakes || Array.isArray(data.mistakes))
      throw Error('Fonksiyonel grup yedeği geçersiz.');
    for (const k of Object.keys(fresh.stats)) {
      const n = data.stats[k];
      if (!Number.isSafeInteger(n) || n < 0 || n > 1e10) throw Error('Grup puanı geçersiz.');
      fresh.stats[k] = n;
    }
    if (fresh.stats.correct > fresh.stats.total) throw Error('Grup istatistiği geçersiz.');
    const entries = Object.values(data.mistakes);
    if (entries.length > 10000) throw Error('Grup yedeği çok büyük.');
    for (const r of entries) {
      const q = rebuild(r);
      fresh.mistakes[q.key] = {
        ...q,
        attempts: Math.max(1, Math.min(100000, Number(r.attempts) || 1)),
        input: String(r.input || '').slice(0, 250),
        reason: r.reason === 'unknown' ? 'unknown' : 'wrong',
        created: Number(r.created) || Date.now(),
        due: Number(r.due) || Date.now(),
        successes: Math.max(0, Math.min(2, Number(r.successes) || 0)),
        resolved: r.resolved === true,
        lastSuccessDay: String(r.lastSuccessDay || '').slice(0, 20),
        lastRewardDay: String(r.lastRewardDay || '').slice(0, 20)
      };
    }
    fresh.recent = Array.isArray(data.recent)
      ? data.recent.filter((k) => typeof k === 'string' && k.length < 3000).slice(-700)
      : [];
    fresh.lastGroups = Array.isArray(data.lastGroups) ? data.lastGroups.filter((k) => F.GROUPS[k]).slice(-28) : [];
    fresh.view = data.view === 'skeletal' ? 'skeletal' : 'semi';
    if (data.current?.question) {
      const r = data.current,
        q = rebuild(r.question);
      fresh.current = {
        question: q,
        sequence: Number(r.sequence) || fresh.stats.generated,
        answered: !!r.answered,
        correct: !!r.correct,
        input: String(r.input || '').slice(0, 250),
        points: Math.max(0, Number(r.points) || 0),
        reason: r.reason === 'unknown' ? 'unknown' : 'wrong',
        reviewKey: fresh.mistakes[r.reviewKey] ? r.reviewKey : null
      };
    }
    return fresh;
  }
  const S = () => getState().functional;
  function drawing() {
    const s = S(),
      cur = s.current;
    if (!cur) return;
    // Draw.svg labels are structural only; neither hidden IUPAC names nor common
    // names nor the correct group label are inserted before answering.
    $('drawing').innerHTML = D.svg(cur.question, { mode: s.view });
    $('formula').textContent = D.sub(cur.question.formula);
    for (const v of ['semi', 'skeletal']) $(v).setAttribute('aria-pressed', String(s.view === v));
  }
  function render() {
    const s = S(),
      cur = s.current;
    for (const k of ['points', 'streak']) $(k).textContent = s.stats[k].toLocaleString('tr-TR');
    $('correct').textContent = s.stats.correct + ' / ' + s.stats.total;
    if (cur) {
      const q = cur.question,
        g = F.GROUPS[q.functionalGroup];
      $('question-label').textContent = cur.reviewKey
        ? 'GRUPLAR · TEKRAR'
        : 'GRUP YAPISI ' + String(cur.sequence).padStart(3, '0');
      $('answer').value = cur.input;
      $('answer').disabled = cur.answered;
      for (const id of ['submit', 'unknown', 'skip']) $(id).hidden = cur.answered;
      $('next').hidden = !cur.answered;
      const f = $('feedback');
      f.hidden = !cur.answered;
      f.innerHTML = '';
      if (cur.answered) {
        f.className = 'feedback' + (cur.correct ? '' : ' wrong');
        f.innerHTML =
          '<div class="feedback-title">' +
          esc(
            cur.correct
              ? 'Doğru! +' + cur.points + ' puan'
              : cur.reason === 'unknown'
                ? 'Grup yanlışlarına kaydedildi.'
                : 'Bu kez olmadı. Grup yanlışlarına kaydedildi.'
          ) +
          '</div><div class="feedback-name">' +
          esc(g.label) +
          '</div><p>' +
          esc(g.pattern) +
          ' · ' +
          esc(g.explain) +
          '</p>' +
          (cur.input && !cur.correct ? '<p>Yanıtın: ' + esc(cur.input) + '</p>' : '') +
          '<p><strong>Bileşiğin IUPAC adı:</strong> <span id="fg-compound-name">' +
          esc(q.name) +
          '</span></p>' +
          (q.commonNames.length
            ? '<p><strong>Yaygın adı:</strong> <span id="fg-common-name">' +
              q.commonNames.map(esc).join(' · ') +
              '</span></p>'
            : '') +
          '<details><summary>Adlandırma adımları</summary><ol>' +
          q.steps.map((t) => '<li>' + esc(t) + '</li>').join('') +
          '</ol></details>';
      }
      drawing();
    }
    const records = Object.values(s.mistakes).sort((a, b) => a.resolved - b.resolved || a.due - b.due);
    $('mistake-count').textContent = records.filter((r) => !r.resolved).length + ' çalışılacak yapı';
    $('mistakes').innerHTML = '';
    for (const r of records) {
      const card = document.createElement('article');
      card.className = 'mistake-card';
      card.innerHTML =
        '<div class="mistake-thumb">' +
        D.svg(r, { mode: 'skeletal' }) +
        '</div><div class="mistake-info"><strong>' +
        esc(D.sub(r.formula)) +
        '</strong><p>' +
        r.attempts +
        ' yanlış / bilmiyorum · ' +
        r.successes +
        '/2 başarılı gün</p><p>' +
        esc(
          r.resolved
            ? 'Öğrenildi ✓'
            : r.due <= Date.now()
              ? 'Tekrar için hazır'
              : 'Tekrar zamanı: ' +
                new Date(r.due).toLocaleString('tr-TR', {
                  day: 'numeric',
                  month: 'short',
                  hour: '2-digit',
                  minute: '2-digit'
                })
        ) +
        '</p><button class="secondary">Grubu tekrar çalış →</button></div>';
      card.querySelector('button').onclick = () => review(r.key);
      $('mistakes').appendChild(card);
    }
    $('review-all').disabled = !records.some((r) => !r.resolved);
  }
  function newQuestion() {
    try {
      const s = S(),
        q = F.next(getState().settings, s.recent, s.current?.question.key, s.lastGroups);
      s.stats.generated++;
      s.current = {
        question: q,
        sequence: s.stats.generated,
        answered: false,
        correct: false,
        input: '',
        points: 0,
        reviewKey: null
      };
      s.recent.push(q.key);
      s.recent = s.recent.slice(-700);
      s.lastGroups.push(q.functionalGroup);
      s.lastGroups = s.lastGroups.slice(-28);
      save();
      render();
      $('note').textContent = q.repeatWindowAdjusted
        ? 'Yakın tekrar aralığı bu grup için yenilendi. Yeni sorular devam ediyor.'
        : 'Bir yapı, tek fonksiyonel grup. Adı ve varsa yaygın adı yanıtından sonra açılır.';
    } catch (e) {
      notify(e.message);
    }
  }
  const today = () => new Date().toLocaleDateString('en-CA');
  function grade(unknown = false) {
    const s = S(),
      cur = s.current;
    if (!cur || cur.answered) return;
    cur.input = unknown ? '' : $('answer').value.trim().slice(0, 250);
    if (!unknown && !cur.input) {
      notify('Önce fonksiyonel grubun adını yaz.');
      $('answer').focus();
      return;
    }
    cur.answered = true;
    cur.correct = !unknown && F.answer(cur.question, cur.input);
    cur.reason = unknown ? 'unknown' : 'wrong';
    s.stats.total++;
    if (cur.correct) {
      s.stats.correct++;
      s.stats.streak++;
      s.stats.best = Math.max(s.stats.best, s.stats.streak);
      let points = cur.question.level === 3 ? 15 : 10;
      if (cur.reviewKey) {
        const r = s.mistakes[cur.reviewKey],
          day = today();
        points = r.lastRewardDay === day ? 0 : 4;
        r.lastRewardDay = day;
        if (r.lastSuccessDay !== day) {
          r.successes++;
          r.lastSuccessDay = day;
        }
        r.resolved = r.successes >= 2;
        r.due = Date.now() + 24 * 3600000;
        s.stats.reviews++;
      }
      cur.points = points;
      s.stats.points += points;
    } else {
      cur.points = 0;
      s.stats.streak = 0;
      const q = cur.question,
        old = s.mistakes[q.key];
      s.mistakes[q.key] = {
        ...q,
        attempts: (old?.attempts || 0) + 1,
        input: cur.input,
        reason: cur.reason,
        created: old?.created || Date.now(),
        due: Date.now() + 20 * 60000,
        successes: 0,
        resolved: false,
        lastSuccessDay: old?.lastSuccessDay || '',
        lastRewardDay: old?.lastRewardDay || ''
      };
    }
    save();
    render();
    $('answer').blur();
    setTimeout(() => $('feedback').scrollIntoView({ block: 'nearest', behavior: 'smooth' }), 30);
  }
  function review(key) {
    const s = S(),
      r = s.mistakes[key];
    if (!r) return;
    s.current = {
      question: rebuild(r),
      sequence: s.stats.generated,
      reviewKey: key,
      answered: false,
      correct: false,
      input: '',
      points: 0
    };
    save();
    render();
    $('drawing').scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    $('note').textContent = 'Grup tekrarı: farklı günlerde iki doğru yanıtla öğrenildi sayılır.';
  }
  function attach(context) {
    getState = context.getState;
    save = context.save;
    notify = context.toast;
    $('answer-form').onsubmit = (e) => {
      e.preventDefault();
      grade();
    };
    $('unknown').onclick = () => grade(true);
    $('skip').onclick = newQuestion;
    $('next').onclick = () => {
      const s = S(),
        old = s.current?.reviewKey,
        next =
          old &&
          Object.values(s.mistakes)
            .filter((r) => !r.resolved && r.key !== old && r.due <= Date.now())
            .sort((a, b) => a.due - b.due)[0];
      if (next) review(next.key);
      else newQuestion();
      $('drawing').scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    };
    $('answer').oninput = () => {
      if (S().current && !S().current.answered) {
        S().current.input = $('answer').value.slice(0, 250);
        save();
      }
    };
    for (const v of ['semi', 'skeletal'])
      $(v).onclick = () => {
        S().view = v;
        save();
        drawing();
      };
    $('zoom').onclick = () => {
      if (!S().current) return;
      $('zoom-drawing').innerHTML = D.svg(S().current.question, { mode: S().view });
      $('zoom-dialog').showModal();
    };
    $('close-zoom').onclick = () => $('zoom-dialog').close();
    $('review-all').onclick = () => {
      const r = Object.values(S().mistakes)
        .filter((r) => !r.resolved)
        .sort((a, b) => a.due - b.due)[0];
      if (r) review(r.key);
    };
    render();
  }
  function open() {
    if (!S().current) newQuestion();
    else render();
  }
  root.FunctionalGame = { defaults, sanitize, attach, open, render, newQuestion, grade, review };
})(window);

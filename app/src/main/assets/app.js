(function () {
  'use strict';
  const C = window.Chem,
    D = window.Draw,
    $ = (id) => document.getElementById(id),
    esc = D.esc,
    KEY = 'organik-atolye.v1';
  const defaults = () => ({
    version: 1,
    nomenclatureVersion: 2,
    settings: { level: 2, maxC: 10, topics: Object.keys(C.TOPICS), view: 'semi' },
    stats: { points: 0, total: 0, correct: 0, streak: 0, best: 0, generated: 0, reviews: 0 },
    mistakes: {},
    recent: [],
    lastTopics: [],
    current: null,
    functional: window.FunctionalGame.defaults()
  });
  let state = defaults(),
    tab = 'practice',
    filter = 'pending',
    toastTimer,
    storageError = false;
  function toast(message) {
    $('toast').textContent = message;
    $('toast').hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => ($('toast').hidden = true), 4200);
  }
  function save() {
    try {
      const json = JSON.stringify(state);
      if (window.Native && Native.saveState) {
        if (!Native.saveState(json)) throw Error('write');
      } else localStorage.setItem(KEY, json);
      storageError = false;
    } catch (e) {
      storageError = true;
      toast('Kayıt alanına yazılamadı. İlerlemeni dışa aktararak yedekle.');
    }
  }
  function reconstruct(record) {
    const r = C.name(record.molecule);
    return {
      ...record,
      ...r,
      key: C.fingerprint(record.molecule) + (record.molecule.stereo ? '|' + record.molecule.stereo.type : ''),
      formula: C.formula(record.molecule)
    };
  }
  function safeState(data) {
    if (!data || data.version !== 1 || !data.settings || !data.stats || !data.mistakes || Array.isArray(data.mistakes))
      throw Error('Bu dosya bir Organik Atölye yedeği değil.');
    const fresh = defaults();
    fresh.settings.level = [1, 2, 3].includes(data.settings.level) ? data.settings.level : 2;
    fresh.settings.maxC =
      Number.isInteger(data.settings.maxC) && data.settings.maxC >= 4 && data.settings.maxC <= 10
        ? data.settings.maxC
        : 10;
    fresh.settings.topics = Array.isArray(data.settings.topics)
      ? [...new Set(data.settings.topics.filter((t) => C.TOPICS[t]))]
      : fresh.settings.topics;
    if (!fresh.settings.topics.length) fresh.settings.topics = Object.keys(C.TOPICS);
    fresh.settings.view = data.settings.view === 'skeletal' ? 'skeletal' : 'semi';
    for (const k of Object.keys(fresh.stats)) {
      const n = data.stats[k];
      if (!Number.isSafeInteger(n) || n < 0 || n > 1e10) throw Error('Yedekteki puan bilgisi geçersiz.');
      fresh.stats[k] = n;
    }
    if (fresh.stats.correct > fresh.stats.total) throw Error('Yedek istatistiği geçersiz.');
    const entries = Object.values(data.mistakes);
    if (entries.length > 10000) throw Error('Yedek çok büyük.');
    for (const record of entries) {
      if (!record || !C.TOPICS[record.topic]) throw Error('Yedekteki konu geçersiz.');
      const q = reconstruct(record);
      fresh.mistakes[q.key] = {
        key: q.key,
        molecule: q.molecule,
        topic: q.topic,
        level: [1, 2, 3].includes(record.level) ? record.level : 2,
        attempts: Math.max(1, Math.min(100000, Number(record.attempts) || 1)),
        input: String(record.input || '').slice(0, 250),
        reason: record.reason === 'unknown' ? 'unknown' : 'wrong',
        created: Number(record.created) || Date.now(),
        lastAt: Number(record.lastAt) || Date.now(),
        due: Number(record.due) || Date.now(),
        successes: Math.max(0, Math.min(2, Number(record.successes) || 0)),
        resolved: record.resolved === true,
        lastSuccessDay: String(record.lastSuccessDay || '').slice(0, 20),
        lastRewardDay: String(record.lastRewardDay || '').slice(0, 20)
      };
    }
    fresh.recent = Array.isArray(data.recent)
      ? data.recent.filter((k) => typeof k === 'string' && k.length < 3000).slice(-700)
      : [];
    fresh.lastTopics = Array.isArray(data.lastTopics) ? data.lastTopics.filter((k) => C.TOPICS[k]).slice(-12) : [];
    if (data.current && data.current.question) {
      const q = reconstruct(data.current.question);
      if (!C.TOPICS[q.topic]) throw Error('Son soru geçersiz.');
      fresh.current = {
        question: q,
        answered: !!data.current.answered,
        correct: !!data.current.correct,
        hinted: !!data.current.hinted,
        groupsShown: !!data.current.groupsShown || !!data.current.groupsHinted,
        groupsHinted: !!data.current.groupsHinted,
        input: String(data.current.input || '').slice(0, 250),
        reason: data.current.reason === 'unknown' ? 'unknown' : 'wrong',
        points: Number(data.current.points) || 0,
        reviewKey:
          typeof data.current.reviewKey === 'string' && fresh.mistakes[data.current.reviewKey]
            ? data.current.reviewKey
            : null,
        sequence: Number(data.current.sequence) || fresh.stats.generated
      };
    }
    fresh.functional = window.FunctionalGame.sanitize(data.functional);
    return fresh;
  }
  function load() {
    try {
      const raw = window.Native && Native.getState ? Native.getState() : localStorage.getItem(KEY);
      if (raw) {
        state = safeState(JSON.parse(raw));
        save();
      }
    } catch (e) {
      toast('Kayıt okunamadı. Yedeğin varsa Ayarlar’dan yükleyebilirsin.');
    }
  }
  function setTab(next) {
    tab = next;
    for (const t of ['practice', 'functional', 'mistakes', 'rules', 'settings']) $(t + '-panel').hidden = t !== next;
    document
      .querySelectorAll('[data-tab]')
      .forEach((b) => b.setAttribute('aria-selected', String(b.dataset.tab === next)));
    if (next === 'mistakes') renderMistakes();
    if (next === 'functional') window.FunctionalGame.open();
    window.scrollTo(0, 0);
  }
  function stats() {
    const s = state.stats;
    $('points').textContent = s.points.toLocaleString('tr-TR');
    $('correct').textContent = s.correct + ' / ' + s.total;
    $('streak').textContent = s.streak;
    const count = Object.values(state.mistakes).filter((m) => !m.resolved).length;
    $('review-badge').hidden = count === 0;
    $('review-badge').textContent = count > 99 ? '99+' : count;
  }
  function diagram() {
    if (!state.current) return;
    const cur = state.current,
      q = cur.question,
      opts = { mode: state.settings.view, numbers: cur.hinted || cur.answered };
    $('drawing').innerHTML = D.svg(q, opts);
    $('formula').textContent = D.sub(q.formula);
    $('skeletal').setAttribute('aria-pressed', String(state.settings.view === 'skeletal'));
    $('semi').setAttribute('aria-pressed', String(state.settings.view === 'semi'));
    $('stereo-note').hidden = !q.molecule.stereo;
    $('structure-note').hidden = !!q.molecule.stereo;
    $('hint').textContent = cur.hinted || cur.answered ? 'Ana zincir numaralandı ✓' : 'Ana zinciri numarala ↗';
  }
  const GROUP_HINT_COST = 3;
  function namingPoints(cur) {
    let base = cur.hinted ? 5 : cur.question.level === 3 ? 15 : 10;
    const record = cur.reviewKey && state.mistakes[cur.reviewKey];
    if (record) base = record.lastRewardDay === today() ? 0 : 4;
    return Math.max(0, base - (cur.groupsHinted ? GROUP_HINT_COST : 0));
  }
  function renderGroupHelp() {
    const cur = state.current;
    if (!cur) return;
    const box = $('group-help'),
      button = $('groups-hint');
    button.disabled = !!cur.groupsShown;
    button.textContent = cur.groupsShown ? 'Gruplar açık ✓' : cur.answered ? 'Grupları göster' : 'Grupları göster · −3';
    button.setAttribute(
      'aria-label',
      cur.groupsShown
        ? 'Fonksiyonel gruplar açık'
        : cur.answered
          ? 'Fonksiyonel grupları ücretsiz göster'
          : 'Fonksiyonel grupları göster; doğru yanıt ödülü 3 puan azalır'
    );
    box.hidden = !cur.groupsShown;
    box.innerHTML = '';
    if (!cur.groupsShown) return;
    const rows = window.FunctionalChem.groupSummary(cur.question.molecule),
      detail = rows.length
        ? '<ul>' +
          rows
            .map(
              (r) =>
                '<li>' +
                esc(r.label) +
                (r.pattern ? ' <span>' + esc(r.pattern) + '</span>' : '') +
                (r.count > 1 ? ' <b>×' + r.count + '</b>' : '') +
                '</li>'
            )
            .join('') +
          '</ul>'
        : '<p>Bu yapıda fonksiyonel grup bulunmuyor; doymuş hidrokarbon iskeleti var.</p>';
    box.innerHTML =
      '<strong>Fonksiyonel gruplar</strong>' +
      detail +
      '<p class="group-help-score">' +
      esc(
        cur.answered
          ? cur.groupsHinted
            ? 'Grup yardımı kullanıldı. Bu soruda kazanılan puan: ' + cur.points + '.'
            : 'Yanıttan sonra yardım ücretsiz.'
          : 'Doğru yanıt: ' + namingPoints(cur) + ' puan. Grup yardımı ödülü bir kez 3 puan azaltır.'
      ) +
      '</p>';
  }
  function showGroups() {
    const cur = state.current;
    if (!cur || cur.groupsShown) return;
    try {
      window.FunctionalChem.groupSummary(cur.question.molecule);
      cur.groupsShown = true;
      if (!cur.answered) cur.groupsHinted = true;
      save();
      renderGroupHelp();
    } catch (e) {
      toast('Grup yardımı açılamadı: ' + e.message);
    }
  }
  function feedback() {
    const cur = state.current;
    if (!cur) return;
    const q = cur.question,
      f = $('feedback');
    f.hidden = !cur.answered;
    if (!cur.answered) return;
    const issue = !cur.correct && cur.reason !== 'unknown' ? C.answerIssue(q, cur.input) : null;
    const heading = cur.correct
      ? 'Doğru!' + (cur.points ? ' +' + cur.points + ' puan' : '')
      : cur.reason === 'unknown'
        ? 'Yanlışlara kaydedildi.'
        : issue
          ? issue.title + ' Kaydedildi.'
          : 'Bu kez olmadı. Kaydedildi.';
    f.className = 'feedback' + (cur.correct ? '' : ' wrong');
    f.innerHTML =
      '<div class="feedback-title"><span>' +
      (cur.correct ? '✓' : '↻') +
      '</span>' +
      esc(heading) +
      '</div><div class="feedback-name">' +
      esc(q.name) +
      '</div>' +
      (q.commonNames?.length
        ? '<p class="common-feedback"><strong>Yaygın adı:</strong> ' + q.commonNames.map(esc).join(' · ') + '</p>'
        : '') +
      (cur.input && !cur.correct ? '<div class="feedback-input">Yanıtın: ' + esc(cur.input) + '</div>' : '') +
      (issue ? '<p class="feedback-input">' + esc(issue.message) + '</p>' : '') +
      '<ol>' +
      q.steps.map((s) => '<li>' + esc(s) + '</li>').join('') +
      '</ol>' +
      (q.aliases.length
        ? '<p class="aliases">Diğer kabul edilen adlar: ' +
          q.aliases
            .filter((a) => !(q.commonNames || []).includes(a) && !/metanil/.test(a))
            .slice(0, 4)
            .map(esc)
            .join(' · ') +
          '</p>'
        : '');
  }
  function renderCurrent() {
    if (!state.current) return;
    const cur = state.current;
    $('question-label').textContent = cur.reviewKey
      ? 'YANLIŞLAR · TEKRAR'
      : 'YAPI ' + String(cur.sequence).padStart(3, '0');
    $('drawing').closest('.molecule-card').classList.toggle('has-common', !!cur.question.commonNames?.length);
    $('common-name').hidden = !cur.question.commonNames?.length;
    $('common-name-text').textContent = (cur.question.commonNames || []).join(' · ');
    $('difficulty-label').textContent = { 1: 'Temel', 2: 'Karma', 3: 'İleri' }[cur.question.level] || 'Karma';
    $('answer').value = cur.input || '';
    $('answer').disabled = cur.answered;
    $('submit').hidden = cur.answered;
    $('unknown').hidden = cur.answered;
    $('skip').hidden = cur.answered;
    document.querySelector('.quick-keys').hidden = cur.answered;
    $('next').hidden = !cur.answered;
    $('next').innerHTML = (cur.reviewKey ? 'Sonraki tekrar' : 'Yeni bileşik') + ' <span>→</span>';
    document.querySelector('.answer-tip').hidden = cur.answered;
    diagram();
    renderGroupHelp();
    feedback();
    stats();
  }
  function newQuestion() {
    try {
      const previous = state.current?.question?.key,
        q = C.next({ ...state.settings, lastTopics: state.lastTopics }, state.recent, previous);
      state.stats.generated++;
      state.current = {
        question: q,
        sequence: state.stats.generated,
        answered: false,
        hinted: false,
        groupsShown: false,
        groupsHinted: false,
        input: '',
        correct: false,
        points: 0,
        reviewKey: null
      };
      state.recent.push(q.key);
      state.recent = state.recent.slice(-700);
      state.lastTopics.push(q.topic);
      state.lastTopics = state.lastTopics.slice(-12);
      save();
      renderCurrent();
      $('session-note').textContent = q.repeatWindowAdjusted
        ? 'Dar konu seçimine göre tekrar aralığı yenilendi. Oyun devam ediyor.'
        : 'Puan ve yanlışların otomatik kaydedilir. Yapılar yakın tekrarlar azaltılarak seçilir.';
    } catch (e) {
      toast(e.message);
    }
  }
  function recordMistake(cur, reason) {
    const q = cur.question,
      old = state.mistakes[q.key],
      now = Date.now();
    state.mistakes[q.key] = {
      key: q.key,
      molecule: q.molecule,
      topic: q.topic,
      level: q.level,
      attempts: (old?.attempts || 0) + 1,
      input: cur.input,
      reason,
      created: old?.created || now,
      lastAt: now,
      due: now + 20 * 60000,
      successes: 0,
      resolved: false,
      lastSuccessDay: old?.lastSuccessDay || '',
      lastRewardDay: old?.lastRewardDay || ''
    };
  }
  const today = () => new Date().toLocaleDateString('en-CA');
  function grade(unknown = false) {
    const cur = state.current;
    if (!cur || cur.answered) return;
    cur.input = unknown ? '' : $('answer').value.trim().slice(0, 250);
    if (!unknown && !cur.input) {
      toast('Önce bileşiğin adını yaz.');
      $('answer').focus();
      return;
    }
    const correct = !unknown && C.answer(cur.question, cur.input);
    cur.answered = true;
    cur.correct = correct;
    cur.reason = unknown ? 'unknown' : 'wrong';
    state.stats.total++;
    if (correct) {
      state.stats.correct++;
      state.stats.streak++;
      state.stats.best = Math.max(state.stats.best, state.stats.streak);
      let points = namingPoints(cur);
      if (cur.reviewKey) {
        const m = state.mistakes[cur.reviewKey];
        if (m) {
          const day = today();
          m.lastRewardDay = day;
          if (m.lastSuccessDay !== day) {
            m.successes++;
            m.lastSuccessDay = day;
          }
          m.resolved = m.successes >= 2;
          m.due = Date.now() + 24 * 3600000;
          state.stats.reviews++;
        }
      }
      cur.points = points;
      state.stats.points += points;
    } else {
      state.stats.streak = 0;
      cur.points = 0;
      recordMistake(cur, cur.reason);
    }
    save();
    renderCurrent();
    $('answer').blur();
    setTimeout(() => $('feedback').scrollIntoView({ block: 'nearest', behavior: 'smooth' }), 30);
  }
  function pending() {
    return Object.values(state.mistakes)
      .filter((m) => !m.resolved)
      .sort((a, b) => a.due - b.due || a.lastAt - b.lastAt);
  }
  function startReview(key) {
    const record = state.mistakes[key];
    if (!record) return;
    try {
      const q = reconstruct(record);
      state.current = {
        question: q,
        sequence: state.stats.generated,
        reviewKey: key,
        answered: false,
        correct: false,
        hinted: false,
        groupsShown: false,
        groupsHinted: false,
        input: '',
        points: 0
      };
      save();
      renderCurrent();
      setTab('practice');
      $('session-note').textContent = 'Tekrar turu: farklı günlerde iki kez hatırladığın yapı öğrenildi sayılır.';
    } catch (e) {
      toast('Bu kayıt açılamadı: ' + e.message);
    }
  }
  function nextReview() {
    const candidates = pending(),
      old = state.current?.reviewKey,
      now = Date.now(),
      next = candidates.find((m) => m.key !== old && m.due <= now);
    if (next) startReview(next.key);
    else {
      toast('Hazır tekrar turu tamamlandı. Yeni bir yapıya geçiyoruz.');
      newQuestion();
    }
  }
  function renderMistakes() {
    const rows = Object.values(state.mistakes),
      active = rows.filter((m) => !m.resolved),
      due = active.filter((m) => m.due <= Date.now());
    $('mistake-count').textContent = active.length;
    $('due-count').textContent =
      due.length + ' tekrarın zamanı geldi · ' + rows.filter((m) => m.resolved).length + ' yapı öğrenildi';
    $('review-all').disabled = !active.length;
    const items = rows
      .filter(
        (m) =>
          filter === 'all' ||
          (filter === 'pending' && !m.resolved) ||
          (filter === 'due' && !m.resolved && m.due <= Date.now())
      )
      .sort((a, b) => a.resolved - b.resolved || a.due - b.due);
    $('mistake-list').innerHTML = '';
    if (!items.length) {
      $('mistake-list').innerHTML =
        '<div class="empty-state"><div class="empty-icon">⌬</div><h3>' +
        (filter === 'due' ? 'Şimdilik hazır tekrar yok.' : 'Kayıt yok.') +
        '</h3><p>' +
        (rows.length
          ? 'Diğer filtrelerden kayıtlı yapılarını açabilirsin.'
          : 'Yanlış yaptığın veya bilmediğin ilk yapı otomatik olarak burada görünecek.') +
        '</p></div>';
      return;
    }
    for (const m of items) {
      const q = reconstruct(m),
        card = document.createElement('article');
      card.className = 'mistake-card';
      const status = m.resolved
        ? 'Öğrenildi ✓'
        : m.due <= Date.now()
          ? 'Tekrar için hazır'
          : 'Sonraki tur: ' +
            new Date(m.due).toLocaleString('tr-TR', {
              day: 'numeric',
              month: 'short',
              hour: '2-digit',
              minute: '2-digit'
            });
      card.innerHTML =
        '<div class="mistake-thumb">' +
        D.svg(q, { mode: 'skeletal' }) +
        '</div><div class="mistake-info"><strong>' +
        esc(D.sub(q.formula)) +
        ' · ' +
        esc(C.TOPICS[q.topic].label) +
        '</strong><p>' +
        m.attempts +
        ' yanlış / bilmiyorum · ' +
        m.successes +
        '/2 başarılı gün</p><p>' +
        esc(status) +
        '</p><button class="secondary">Tekrar çalış →</button></div>';
      card.querySelector('button').onclick = () => startReview(m.key);
      $('mistake-list').appendChild(card);
    }
  }
  function table(rows) {
    return (
      '<div class="table-scroll"><table><thead><tr>' +
      rows[0].map((c) => '<th>' + esc(c) + '</th>').join('') +
      '</tr></thead><tbody>' +
      rows
        .slice(1)
        .map((r) => '<tr>' + r.map((c) => '<td>' + esc(c) + '</td>').join('') + '</tr>')
        .join('') +
      '</tbody></table></div>'
    );
  }
  function renderRules() {
    const info = window.CURRICULUM;
    $('roots').innerHTML = info.roots
      .map((r) => '<div><strong>' + esc(r[0]) + '</strong><small>' + esc(r[1]) + '</small></div>')
      .join('');
    $('rules-list').innerHTML = info.rules
      .map(
        (r, i) =>
          '<details' +
          (i === 0 ? ' open' : '') +
          '><summary>' +
          esc(r.title) +
          '</summary>' +
          (r.text ? '<p>' + esc(r.text) + '</p>' : '') +
          (r.table ? table(r.table) : '') +
          (r.example ? '<div class="example">' + esc(r.example) + '</div>' : '') +
          '</details>'
      )
      .join('');
    $('functional-summary').innerHTML = table([
      ['Grup / sınıf', 'Yapı', 'Kısa örnek'],
      ...Object.values(window.FunctionalChem.GROUPS).map((g) => [g.label, g.pattern, g.example])
    ]);
    $('curriculum-intro').textContent = info.intro;
    $('curriculum-limits').textContent = info.limits;
    $('curriculum-note').textContent = info.note;
  }
  function renderSettings() {
    const s = state.settings;
    $('level').value = s.level;
    $('max-carbon').value = s.maxC;
    $('max-label').textContent = s.maxC + ' C';
    $('topic-list').innerHTML = Object.entries(C.TOPICS)
      .map(
        ([key, t]) =>
          '<label><input type="checkbox" data-topic="' +
          key +
          '"' +
          (s.topics.includes(key) ? ' checked' : '') +
          '>' +
          esc(t.label) +
          '</label>'
      )
      .join('');
  }
  function changeSettings() {
    const selected = [...document.querySelectorAll('[data-topic]:checked')].map((i) => i.dataset.topic);
    if (!selected.length) {
      toast('En az bir konu seçili kalmalı.');
      renderSettings();
      return;
    }
    state.settings.topics = selected;
    state.settings.level = Number($('level').value);
    state.settings.maxC = Number($('max-carbon').value);
    $('max-label').textContent = state.settings.maxC + ' C';
    save();
  }
  function exportBackup() {
    save();
    const json = JSON.stringify({ ...state, exportedAt: new Date().toISOString() }, null, 2);
    if (window.Native && Native.exportBackup) {
      Native.exportBackup(json);
      return;
    }
    const blob = new Blob([json], { type: 'application/json' }),
      url = URL.createObjectURL(blob),
      a = document.createElement('a');
    a.href = url;
    a.download = 'Organik_Atolye_Yedek_' + new Date().toISOString().slice(0, 10) + '.json';
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    toast('Yedek dosyası hazır.');
  }
  window.importBackup = function (raw) {
    try {
      if (raw.length > 8 * 1024 * 1024) throw Error('Yedek 8 MB sınırını aşıyor.');
      const imported = safeState(JSON.parse(raw));
      if (!confirm('Bu yedek mevcut ilerlemenin yerine yüklensin mi?')) return;
      state = imported;
      save();
      renderSettings();
      if (!state.current) newQuestion();
      else renderCurrent();
      renderMistakes();
      if (tab === 'functional') window.FunctionalGame.open();
      else window.FunctionalGame.render();
      toast('Yedek yüklendi.');
    } catch (e) {
      toast('Yedek yüklenemedi: ' + e.message);
    }
  };
  window.nativeNotice = (message) => toast(message);
  window.handleAndroidBack = function () {
    if ($('fg-zoom-dialog').open) {
      $('fg-zoom-dialog').close();
      return true;
    }
    if ($('zoom-dialog').open) {
      $('zoom-dialog').close();
      return true;
    }
    if (tab !== 'practice') {
      setTab('practice');
      return true;
    }
    return false;
  };
  document.querySelectorAll('[data-tab]').forEach((b) => (b.onclick = () => setTab(b.dataset.tab)));
  $('open-settings').onclick = () => setTab('settings');
  $('answer-form').onsubmit = (e) => {
    e.preventDefault();
    grade();
  };
  $('unknown').onclick = () => grade(true);
  $('skip').onclick = () => {
    newQuestion();
    $('answer').blur();
  };
  $('next').onclick = () => {
    state.current?.reviewKey ? nextReview() : newQuestion();
    $('drawing').scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  };
  $('hint').onclick = () => {
    if (!state.current) return;
    const cur = state.current,
      first = !cur.answered && !cur.hinted;
    cur.hinted = true;
    if (first) toast('Ana zincir açıldı. Bu soruda doğru yanıta ' + namingPoints(cur) + ' puan verilir.');
    save();
    diagram();
    renderGroupHelp();
  };
  $('groups-hint').onclick = showGroups;
  for (const view of ['skeletal', 'semi'])
    $(view).onclick = () => {
      state.settings.view = view;
      save();
      diagram();
    };
  document.querySelectorAll('[data-insert]').forEach(
    (b) =>
      (b.onclick = () => {
        const input = $('answer');
        if (input.disabled) return;
        const start = input.selectionStart ?? input.value.length,
          end = input.selectionEnd ?? start;
        input.value = input.value.slice(0, start) + b.dataset.insert + input.value.slice(end);
        input.focus();
        input.setSelectionRange(start + b.dataset.insert.length, start + b.dataset.insert.length);
        state.current.input = input.value;
        save();
      })
  );
  $('answer').oninput = () => {
    if (state.current) {
      state.current.input = $('answer').value.slice(0, 250);
      save();
    }
  };
  $('zoom').onclick = () => {
    if (!state.current) return;
    $('zoom-drawing').innerHTML = D.svg(state.current.question, {
      mode: state.settings.view,
      numbers: state.current.hinted || state.current.answered
    });
    $('zoom-dialog').showModal();
  };
  $('close-zoom').onclick = () => $('zoom-dialog').close();
  document.querySelectorAll('[data-filter]').forEach(
    (b) =>
      (b.onclick = () => {
        filter = b.dataset.filter;
        document.querySelectorAll('[data-filter]').forEach((c) => c.setAttribute('aria-pressed', String(c === b)));
        renderMistakes();
      })
  );
  $('review-all').onclick = () => {
    const list = pending();
    if (list.length) startReview(list[0].key);
  };
  $('level').onchange = changeSettings;
  $('max-carbon').oninput = changeSettings;
  $('topic-list').onchange = changeSettings;
  $('all-topics').onclick = () => {
    state.settings.topics = Object.keys(C.TOPICS);
    save();
    renderSettings();
  };
  $('apply-new').onclick = () => {
    changeSettings();
    newQuestion();
    setTab('practice');
  };
  $('export').onclick = exportBackup;
  $('import').onclick = () => {
    if (window.Native && Native.importBackup) Native.importBackup();
    else $('backup-file').click();
  };
  $('backup-file').onchange = async (e) => {
    const file = e.target.files[0];
    if (file) {
      if (file.size > 8 * 1024 * 1024) toast('Yedek dosyası çok büyük.');
      else window.importBackup(await file.text());
    }
    e.target.value = '';
  };
  $('reset').onclick = () => {
    if (!confirm('Puanların ve bütün yanlış kayıtların silinsin mi? Önce yedek alabilirsin.')) return;
    const settings = state.settings;
    state = defaults();
    state.settings = settings;
    save();
    newQuestion();
    renderMistakes();
    if (tab === 'functional') window.FunctionalGame.open();
    else window.FunctionalGame.render();
    toast('İlerleme sıfırlandı.');
  };
  load();
  renderRules();
  renderSettings();
  if (state.current) renderCurrent();
  else newQuestion();
  window.FunctionalGame.attach({ getState: () => state, save, toast });
  // Exposed for reproducible local verification, not used for network calls.
  window.OrganikApp = {
    getState: () => JSON.parse(JSON.stringify(state)),
    newQuestion,
    setTab,
    startReview,
    grade,
    showGroups
  };
})();

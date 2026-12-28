(function () {
  'use strict';
  const E = window.ExampleChem,
    D = window.Draw,
    $ = (id) => document.getElementById(id);
  let current = null,
    recent = [],
    view = 'semi';
  const choices = () =>
    E.selection({
      group: document.querySelector('[data-example-group]:checked')?.dataset.exampleGroup || null,
      halo: $('example-halo').checked,
      alkene: $('example-alkene').checked,
      alkyne: $('example-alkyne').checked
    });
  $('example-groups').innerHTML = Object.entries(E.GROUPS)
    .map(
      ([key, label]) => '<label><input type="checkbox" data-example-group="' + key + '">' + D.esc(label) + '</label>'
    )
    .join('');
  $('example-groups').addEventListener('change', (event) => {
    if (event.target.checked)
      document.querySelectorAll('[data-example-group]').forEach((box) => {
        if (box !== event.target) box.checked = false;
      });
  });
  function draw() {
    if (!current) return;
    $('example-drawing').innerHTML = D.svg(current, { mode: view, numbers: $('example-numbers').checked });
    for (const mode of ['skeletal', 'semi']) $('example-' + mode).setAttribute('aria-pressed', String(view === mode));
  }
  function show(q) {
    current = q;
    recent.push(q.key);
    recent = recent.slice(-60);
    $('example-result').hidden = false;
    $('example-empty').hidden = true;
    $('example-name').textContent = q.name;
    $('example-formula').textContent = D.sub(q.formula);
    $('example-common').hidden = !q.commonNames?.length;
    $('example-common-text').textContent = (q.commonNames || []).join(' · ');
    $('example-features').innerHTML = q.rows.length
      ? q.rows.map((r) => '<span>' + D.esc(r.label) + (r.count > 1 ? ' ×' + r.count : '') + '</span>').join('')
      : '<span>Doymuş hidrokarbon</span>';
    $('example-caption').textContent = q.selection ? 'Seçimine uygun örnek' : 'Rastgele örnek';
    draw();
  }
  function create(random) {
    $('example-error').hidden = true;
    try {
      show(E.next(random ? { random: true } : choices(), recent, current?.key));
    } catch (e) {
      $('example-error').textContent = e.message;
      $('example-error').hidden = false;
    }
  }
  $('example-form').addEventListener('change', () => {
    if (current?.selection)
      $('example-caption').textContent =
        JSON.stringify(current.selection) === JSON.stringify(choices())
          ? 'Seçimine uygun örnek'
          : 'Önceki seçimlerden örnek';
  });
  $('example-form').onsubmit = (event) => {
    event.preventDefault();
    create(false);
  };
  $('example-random').onclick = () => create(true);
  for (const mode of ['skeletal', 'semi'])
    $('example-' + mode).onclick = () => {
      view = mode;
      draw();
    };
  $('example-numbers').onchange = draw;
  $('example-zoom').onclick = () => {
    if (!current) return;
    $('example-zoom-drawing').innerHTML = D.svg(current, { mode: view, numbers: $('example-numbers').checked });
    $('example-zoom-dialog').showModal();
  };
  $('example-close-zoom').onclick = () => $('example-zoom-dialog').close();
  const previousBack = window.handleAndroidBack;
  window.handleAndroidBack = function () {
    if ($('example-zoom-dialog').open) {
      $('example-zoom-dialog').close();
      return true;
    }
    return previousBack();
  };
  window.MoleculeExamples = {
    getCurrent: () => (current ? JSON.parse(JSON.stringify(current)) : null),
    getSelection: choices,
    create
  };
})();

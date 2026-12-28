(function (root) {
  'use strict';
  const C = root.Chem,
    sub = (s) => String(s).replace(/[0-9]/g, (d) => '₀₁₂₃₄₅₆₇₈₉'[Number(d)]);
  const esc = (s) =>
    String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
  const colors = { C: '#173b38', O: '#bc493f', N: '#6752a3', F: '#277463', Cl: '#277463', Br: '#976b31', I: '#6752a3' };
  function layout(q) {
    const m = q.molecule,
      pos = {},
      hidden = new Set(),
      nitro = new Set();
    m.atoms.forEach((a, i) => {
      if (a.element === 'N' && a.charge === 1) {
        nitro.add(i);
        for (const b of C.adj(m, i)) if (m.atoms[b.id].element === 'O') hidden.add(b.id);
      }
    });
    const main = new Set(q.chain),
      ringFor = {};
    m.rings.forEach((r) => r.ids.forEach((i) => (ringFor[i] = r)));
    function placeRing(r, start, away) {
      const n = r.ids.length,
        rad = n === 3 ? 65 : n === 4 ? 76 : n <= 6 ? 90 : 106,
        idx = r.ids.indexOf(start),
        angle = Math.atan2(away.y, away.x),
        cx = pos[start].x + Math.cos(angle) * rad,
        cy = pos[start].y + Math.sin(angle) * rad;
      r.ids.forEach((id, k) => {
        if (!pos[id]) {
          const a = angle + Math.PI + ((k - idx) * 2 * Math.PI) / n;
          pos[id] = { x: cx + rad * Math.cos(a), y: cy + rad * Math.sin(a) };
        }
      });
    }
    const mainRing = m.rings.find((r) => r.ids.every((i) => main.has(i)));
    if (mainRing) {
      mainRing.ids.forEach((i, k) => {
        const a = (k * 2 * Math.PI) / mainRing.ids.length;
        pos[i] = { x: 100 * Math.cos(a), y: 100 * Math.sin(a) };
      });
    } else if (m.special && m.rings.length) {
      const r = m.rings[0];
      r.ids.forEach((i, k) => {
        const a = (k * 2 * Math.PI) / r.ids.length;
        pos[i] = { x: 100 * Math.cos(a), y: 100 * Math.sin(a) };
      });
    } else if (m.stereo) {
      const ix = q.chain.indexOf(m.stereo.between[0]),
        iy = q.chain.indexOf(m.stereo.between[1]),
        j = Math.min(ix, iy);
      pos[q.chain[j]] = { x: 0, y: 0 };
      pos[q.chain[j + 1]] = { x: 78, y: 0 };
      for (let k = j - 1; k >= 0; k--)
        pos[q.chain[k]] = { x: -58 * (j - k), y: -54 + (j - k > 1 ? ((j - k) % 2) * 20 : 0) };
      const sign = m.stereo.type === 'cis' ? -1 : 1;
      for (let k = j + 2; k < q.chain.length; k++)
        pos[q.chain[k]] = { x: 78 + 58 * (k - j - 1), y: sign * (54 + (k - j - 1 > 1 ? ((k - j - 1) % 2) * -20 : 0)) };
    } else q.chain.forEach((i, k) => (pos[i] = { x: k * 60, y: (k % 2) * 28 }));
    // Fused and linked aromatic primitives have reproducible exact ring geometry.
    if (m.special === 'biphenyl') {
      const r = m.rings[1];
      r.ids.forEach((id, k) => {
        const a = Math.PI + (k * Math.PI) / 3;
        pos[id] = { x: 365 + 100 * Math.cos(a), y: 100 * Math.sin(a) };
      });
    }
    if (m.special === 'naphthalene') {
      const r = m.rings[1],
        p0 = pos[r.ids[0]],
        p1 = pos[r.ids[1]],
        v = { x: p1.x - p0.x, y: p1.y - p0.y };
      let best;
      for (const sign of [-1, 1]) {
        const trial = [p0, p1];
        let dx = v.x,
          dy = v.y;
        for (let k = 2; k < 6; k++) {
          const a = (sign * Math.PI) / 3,
            nx = dx * Math.cos(a) - dy * Math.sin(a),
            ny = dx * Math.sin(a) + dy * Math.cos(a);
          trial.push({ x: trial[k - 1].x + nx, y: trial[k - 1].y + ny });
          dx = nx;
          dy = ny;
        }
        const centroid = trial.reduce((s, p) => ({ x: s.x + p.x / 6, y: s.y + p.y / 6 }), { x: 0, y: 0 }),
          distance = centroid.x * centroid.x + centroid.y * centroid.y;
        if (!best || distance > best.distance) best = { trial, distance };
      }
      r.ids.forEach((i, k) => (pos[i] = best.trial[k]));
    }
    const queue = Object.keys(pos).map(Number),
      visited = new Set();
    while (queue.length) {
      const i = queue.shift();
      if (visited.has(i)) continue;
      visited.add(i);
      const neighbors = C.adj(m, i).filter((a) => !hidden.has(a.id));
      for (const a of neighbors) {
        if (pos[a.id]) {
          if (!visited.has(a.id)) queue.push(a.id);
          continue;
        }
        const p = pos[i],
          placed = neighbors.filter((b) => pos[b.id]).map((b) => Math.atan2(pos[b.id].y - p.y, pos[b.id].x - p.x)),
          onRing = ringFor[i],
          center = onRing
            ? onRing.ids.reduce(
                (s, id) => ({
                  x: s.x + (pos[id]?.x || 0) / onRing.ids.length,
                  y: s.y + (pos[id]?.y || 0) / onRing.ids.length
                }),
                { x: 0, y: 0 }
              )
            : null;
        const preferred = center
          ? Math.atan2(p.y - center.y, p.x - center.x)
          : main.has(i)
            ? p.y <= 14
              ? -Math.PI / 2
              : Math.PI / 2
            : placed.length
              ? placed[0] + Math.PI
              : -Math.PI / 2;
        const angles = [preferred, ...Array.from({ length: 12 }, (_, k) => (k * Math.PI) / 6)];
        let best;
        for (const angle of angles) {
          const len = m.atoms[a.id].element === 'C' ? 60 : 61,
            trial = { x: p.x + len * Math.cos(angle), y: p.y + len * Math.sin(angle) },
            sep = placed.length
              ? Math.min(...placed.map((b) => Math.abs(Math.atan2(Math.sin(angle - b), Math.cos(angle - b)))))
              : Math.PI,
            near = Math.min(
              ...Object.entries(pos)
                .filter(([id]) => Number(id) !== i)
                .map(([, v]) => Math.hypot(v.x - trial.x, v.y - trial.y)),
              120
            ),
            bias = Math.cos(angle - preferred) * 8,
            score = Math.min(near, 70) + sep * 16 + bias;
          if (!best || score > best.score) best = { point: trial, score, angle };
        }
        pos[a.id] = best.point;
        const r = ringFor[a.id];
        if (r && !r.ids.every((id) => pos[id])) placeRing(r, a.id, { x: pos[a.id].x - p.x, y: pos[a.id].y - p.y });
        if (r) for (const id of r.ids) queue.push(id);
        queue.push(a.id);
      }
    }
    for (let i = 0; i < m.atoms.length; i++) if (!hidden.has(i) && !pos[i]) throw Error('Çizimde bağlanmamış atom.');
    return { pos, hidden, nitro };
  }
  function svg(q, options = {}) {
    const m = q.molecule,
      { pos, hidden, nitro } = layout(q),
      semi = options.mode === 'semi',
      numbers = options.numbers,
      main = new Set(q.chain),
      coords = Object.values(pos),
      minx = Math.min(...coords.map((p) => p.x)) - 56,
      maxx = Math.max(...coords.map((p) => p.x)) + 56,
      miny = Math.min(...coords.map((p) => p.y)) - (m.stereo ? 80 : 53),
      maxy = Math.max(...coords.map((p) => p.y)) + (m.stereo ? 80 : 50);
    const width = Math.max(180, maxx - minx),
      height = Math.max(170, maxy - miny),
      out = [];
    const carbonCount = m.atoms.filter((a) => a.element === 'C').length;
    const line = (p, t, offset = 0, stroke = '#23443f', lw = 2.5) => {
      const dx = t.x - p.x,
        dy = t.y - p.y,
        len = Math.hypot(dx, dy),
        nx = -dy / len,
        ny = dx / len;
      return `<line x1="${p.x + nx * offset}" y1="${p.y + ny * offset}" x2="${t.x + nx * offset}" y2="${t.y + ny * offset}" stroke="${stroke}" stroke-width="${lw}" stroke-linecap="round"/>`;
    };
    for (const b of m.bonds) {
      if (hidden.has(b.a) || hidden.has(b.b)) continue;
      const p = pos[b.a],
        t = pos[b.b],
        color = numbers && main.has(b.a) && main.has(b.b) ? '#278772' : '#23443f';
      if (b.order === 2) {
        out.push(line(p, t, -3, color), line(p, t, 3, color));
      } else if (b.order === 3) {
        out.push(line(p, t, -5, color), line(p, t, 0, color), line(p, t, 5, color));
      } else out.push(line(p, t, 0, color));
    }
    for (const r of m.rings)
      if (r.aromatic) {
        const cx = r.ids.reduce((s, i) => s + pos[i].x / r.ids.length, 0),
          cy = r.ids.reduce((s, i) => s + pos[i].y / r.ids.length, 0),
          rad = Math.min(...r.ids.map((i) => Math.hypot(pos[i].x - cx, pos[i].y - cy))) * 0.59;
        out.push(`<circle cx="${cx}" cy="${cy}" r="${rad}" fill="none" stroke="#6c8980" stroke-width="2"/>`);
      }
    for (let i = 0; i < m.atoms.length; i++) {
      if (hidden.has(i)) continue;
      const a = m.atoms[i],
        p = pos[i],
        h = C.hydrogens(m, i);
      let label;
      // The two alkene H atoms are drawn as explicit bonds in cis/trans questions.
      // Do not also include those same H atoms in a CH shorthand label.
      if (a.element === 'C')
        label =
          semi || carbonCount === 1
            ? 'C' + (h && !(m.stereo && m.stereo.between.includes(i)) ? 'H' + (h > 1 ? h : '') : '')
            : '';
      else if (nitro.has(i)) label = 'NO2';
      else label = a.element + (h ? 'H' + (h > 1 ? h : '') : '');
      if (label) {
        const text = sub(label),
          size = 22,
          w = [...text].length * 12 + 9;
        out.push(
          `<rect x="${p.x - w / 2}" y="${p.y - 15}" width="${w}" height="29" rx="5" fill="#fffef9"/>`,
          `<text x="${p.x}" y="${p.y + 7}" text-anchor="middle" fill="${colors[a.element]}" font-size="${size}" font-family="Arial,sans-serif" font-weight="600">${esc(text)}</text>`
        );
      }
      if (numbers && main.has(i)) {
        const k = q.chain.indexOf(i) + 1;
        out.push(
          `<circle cx="${p.x}" cy="${p.y - 28}" r="10" fill="#e6f3e9"/>`,
          `<text x="${p.x}" y="${p.y - 24}" text-anchor="middle" fill="#237760" font-size="12" font-family="Arial,sans-serif" font-weight="700">${k}</text>`
        );
      }
    }
    if (m.stereo) {
      const j = q.chain.map((id, k) => (m.stereo.between.includes(id) ? k : -1)).filter((k) => k >= 0);
      for (const k of j) {
        const id = q.chain[k],
          p = pos[id],
          left = k === Math.min(...j),
          side = left || m.stereo.type === 'cis' ? 1 : -1,
          x = p.x + (left ? -36 : 36),
          y = p.y + side * 49;
        out.push(
          line(p, { x, y }, 0),
          `<rect x="${x - 12}" y="${y - 14}" width="24" height="27" rx="4" fill="#fffef9"/><text x="${x}" y="${y + 7}" text-anchor="middle" fill="#627c73" font-size="21" font-family="Arial,sans-serif">H</text>`
        );
      }
    }
    return `<svg xmlns="http://www.w3.org/2000/svg" role="img" aria-label="Organik bileşiğin ${semi ? 'yarı açık' : 'çizgi bağ'} yapı formülü${m.stereo ? '; çift bağ geometrisi açıkça gösterilmiştir' : ''}" viewBox="${minx} ${miny} ${width} ${height}" data-atoms="${m.atoms.length}" data-visible-atoms="${m.atoms.length - hidden.size}" preserveAspectRatio="xMidYMid meet">${out.join('')}</svg>`;
  }
  root.Draw = { svg, layout, esc, sub };
})(window);

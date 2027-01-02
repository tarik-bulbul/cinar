// grafik.js: geçmiş ve dikkat pencerelerindeki çizimler.

const DK = 60000;
const SA = 60 * DK;

function sureYaz(ms) {
  const dk = Math.floor(ms / DK);
  const sa = Math.floor(dk / 60);
  if (!sa) return `${dk} dk`;
  return dk % 60 ? `${sa} sa ${dk % 60} dk` : `${sa} sa`;
}

function gunAdi(g, bugun, uzun) {
  if (g === bugun) return 'Bugün';
  return new Date(g).toLocaleDateString('tr-TR', uzun ? { weekday: 'short', day: 'numeric', month: 'short' } : { weekday: 'short' });
}

function sutunYolu(x, y0, h, en, yuvarlak) {
  const r = yuvarlak ? Math.min(4, h) : 0;
  return `M${x - en / 2} ${y0}v${-(h - r)}q0 ${-r} ${r} ${-r}h${en - 2 * r}q${r} 0 ${r} ${r}v${h - r}z`;
}

/** Haftalık sütunlar: altta odak, üstte masada geçen öteki süre. */
function haftaCiz(yer, ipucu, gunler, hedef = 0) {
  const G = 420; const Y = 200; const ust = 26; const taban = Y - 26; const sol = 36;
  const bugun = gunler[gunler.length - 1].gun;
  const enCok = Math.max(hedef, ...gunler.map((g) => g.masada)) / SA;
  const tavan = [1, 2, 4, 8, 12, 24].find((v) => enCok <= v) || 24;
  const olcek = (taban - ust) / (tavan * SA);
  const adim = (G - sol) / gunler.length;
  let s = `<svg viewBox="0 0 ${G} ${Y}" role="group">`;
  for (const v of [tavan / 2, tavan]) {
    const y = taban - v * SA * olcek;
    s += `<line class="cizgi" x1="${sol}" x2="${G}" y1="${y}" y2="${y}"/><text x="${sol - 8}" y="${y + 5}" text-anchor="end">${v === 0.5 ? '½' : v} sa</text>`;
  }
  gunler.forEach((g, i) => {
    const x = sol + adim * i + adim / 2;
    const o = Math.min(g.odak, g.masada) * olcek;
    const m = (g.masada - Math.min(g.odak, g.masada)) * olcek;
    s += `<g role="button" tabindex="0" data-i="${i}" aria-label="${gunAdi(g.gun, bugun, true)}: masada ${sureYaz(g.masada)}, odak ${sureYaz(g.odak)}"><rect class="alan" x="${x - adim / 2 + 2}" y="4" width="${adim - 4}" height="${Y - 4}" rx="6" fill="transparent"/>`;
    if (o > 0.5) s += `<path class="o" d="${sutunYolu(x, taban, o, 24, m < 2)}"/>`;
    if (m > 0.5) s += `<path class="m" d="${sutunYolu(x, taban - (o > 0.5 ? o + 2 : 0), Math.max(0.5, m - (o > 0.5 ? 2 : 0)), 24, true)}"/>`;
    s += `<text x="${x}" y="${Y - 7}" text-anchor="middle">${gunAdi(g.gun, bugun, false)}</text></g>`;
  });
  if (hedef) s += `<line class="hedef" x1="${sol}" x2="${G}" y1="${taban - hedef * olcek}" y2="${taban - hedef * olcek}"/>`;
  s += `<line class="taban" x1="${sol}" x2="${G}" y1="${taban}" y2="${taban}"/></svg>`;
  yer.innerHTML = s;
  const goster = (el) => {
    const g = gunler[+el.dataset.i];
    yer.querySelectorAll('g').forEach((o) => o.classList.toggle('secili', o === el));
    ipucu.textContent = `${gunAdi(g.gun, bugun, true)}: masada ${sureYaz(g.masada)}, odak ${sureYaz(g.odak)}`;
  };
  yer.querySelectorAll('g').forEach((el) => {
    el.addEventListener('click', () => goster(el));
    el.addEventListener('focus', () => goster(el));
  });
  goster(yer.querySelectorAll('g')[gunler.length - 1]);
}

/** Günün saatleri. -1 ölçülmemiş demektir, boş bırakılır. */
function saatCiz(yer, puanlar) {
  const ilk = puanlar.findIndex((p) => p >= 0);
  if (ilk < 0) return false;
  let son = 23;
  while (puanlar[son] < 0) son -= 1;
  const a = Math.max(0, Math.min(ilk, son - 7)); const b = Math.min(23, Math.max(son, a + 7));
  const G = 420; const Y = 150; const ust = 20; const taban = Y - 24; const sol = 36;
  const adim = (G - sol) / (b - a + 1);
  const eniyi = Math.max(...puanlar);
  let s = `<svg viewBox="0 0 ${G} ${Y}" role="img" aria-label="Saate göre odak puanı">`;
  for (const v of [50, 100]) {
    const y = taban - v / 100 * (taban - ust);
    s += `<line class="cizgi" x1="${sol}" x2="${G}" y1="${y}" y2="${y}"/><text x="${sol - 8}" y="${y + 5}" text-anchor="end">${v}</text>`;
  }
  for (let i = a; i <= b; i += 1) {
    const x = sol + adim * (i - a) + adim / 2;
    if (puanlar[i] >= 0) {
      const h = puanlar[i] / 100 * (taban - ust);
      s += `<path class="o" d="${sutunYolu(x, taban, h, Math.min(22, adim - 4), true)}"/>`;
      if (puanlar[i] === eniyi) s += `<text class="deger" x="${x}" y="${taban - h - 6}" text-anchor="middle">${puanlar[i]}</text>`;
    }
    if ((b - a) < 13 || (i - a) % 2 === 0) s += `<text x="${x}" y="${Y - 6}" text-anchor="middle">${i}</text>`;
  }
  yer.innerHTML = `${s}<line class="taban" x1="${sol}" x2="${G}" y1="${taban}" y2="${taban}"/></svg>`;
  return true;
}

/** Çizgi: değerler eşit aralıklı, -1 boşluk. */
function cizgiCiz(yer, puanlar, etiketler, omurYeri) {
  if (puanlar.filter((p) => p >= 0).length < 2) { yer.innerHTML = ''; return false; }
  const G = 420; const Y = 130; const ust = 12; const taban = Y - 24; const sol = 36;
  const xx = (i) => sol + (G - sol - 6) * i / (puanlar.length - 1);
  const yy = (p) => taban - p / 100 * (taban - ust);
  let s = `<svg viewBox="0 0 ${G} ${Y}" role="img">`;
  for (const v of [50, 100]) s += `<line class="cizgi" x1="${sol}" x2="${G}" y1="${yy(v)}" y2="${yy(v)}"/><text x="${sol - 8}" y="${yy(v) + 5}" text-anchor="end">${v}</text>`;
  let yol = ''; let kalem = false;
  puanlar.forEach((p, i) => {
    if (p < 0) { kalem = false; return; }
    yol += `${kalem ? 'L' : 'M'}${xx(i).toFixed(1)} ${yy(p).toFixed(1)}`;
    kalem = true;
  });
  if (omurYeri > 0) s += `<line class="omur" x1="${xx(omurYeri)}" x2="${xx(omurYeri)}" y1="${ust}" y2="${taban}"/>`;
  s += `<path class="egri" d="${yol}"/><line class="taban" x1="${sol}" x2="${G}" y1="${taban}" y2="${taban}"/>`;
  etiketler.forEach(([i, ad], n) => { s += `<text x="${xx(i)}" y="${Y - 5}" text-anchor="${n === 0 ? 'start' : n === etiketler.length - 1 ? 'end' : 'middle'}">${ad}</text>`; });
  yer.innerHTML = `${s}</svg>`;
  return true;
}

/** Haritanın görünen aralığı: alanlar ve gerekiyorsa ekran, oran 6:5. */
function haritaAraligi(alan, ekran) {
  let x0 = Infinity; let x1 = -Infinity; let y0 = Infinity; let y1 = -Infinity;
  const kat = (a, b, c, e) => { x0 = Math.min(x0, a); x1 = Math.max(x1, b); y0 = Math.min(y0, c); y1 = Math.max(y1, e); };
  if (ekran) kat(-16, 16, -19.6, 0);
  if (alan) {
    const enCok = Math.max(1, ...alan.yogunluk);
    for (let i = 0; i < alan.yogunluk.length; i += 1) {
      if (alan.maske[i] !== '1' && alan.yogunluk[i] < enCok * 0.03) continue;
      const x = alan.x0 + (i % alan.sutun) * alan.adim; const y = alan.y0 + Math.floor(i / alan.sutun) * alan.adim;
      kat(x, x + alan.adim, y, y + alan.adim);
    }
  }
  const boy = Math.max(48, (y1 - y0) + 12, ((x1 - x0) + 12) / 1.2);
  const ox = (x0 + x1) / 2; const oy = (y0 + y1) / 2;
  return { x: ox, y: oy, en: boy * 1.2, boy };
}

/**
 * Bakış haritası, kullanıcının gözünden. Yoğun bakılan yerler parlak, çalışma alanı çerçeveli.
 * Göz haritasında tablet, 55 cm uzaktaki Galaxy Tab S11 Ultra ekranı olarak çizilir (314 x 196 mm).
 */
function haritaCiz(tuval, alan, bakis) {
  const c = tuval.getContext('2d');
  const W = tuval.width; const H = tuval.height;
  const ekran = (!alan || alan.u === 0) && screen.width >= screen.height;
  const a = haritaAraligi(alan, ekran || !alan);
  const px = (x) => (a.x + a.en / 2 - x) / a.en * W;           // kamera karşıdan görür, yatay ters çevrilir
  const py = (y) => (a.y + a.boy / 2 - y) / a.boy * H;
  c.clearRect(0, 0, W, H);
  if (alan) {
    const enCok = Math.max(1, ...alan.yogunluk);
    const w = alan.adim / a.en * W + 0.6; const h = alan.adim / a.boy * H + 0.6;
    for (let i = 0; i < alan.yogunluk.length; i += 1) {
      const ic = alan.maske[i] === '1'; const v = alan.yogunluk[i] / enCok;
      if (!ic && v <= 0.02) continue;
      const x = px(alan.x0 + (i % alan.sutun + 1) * alan.adim); const y = py(alan.y0 + (Math.floor(i / alan.sutun) + 1) * alan.adim);
      if (ic) { c.fillStyle = 'rgba(157,184,101,.16)'; c.fillRect(x, y, w, h); }
      if (v > 0.02) { c.fillStyle = `rgba(242,207,134,${Math.sqrt(v) * 0.85})`; c.fillRect(x, y, w, h); }
    }
  }
  c.strokeStyle = 'rgba(237,227,211,.55)';
  c.lineWidth = 3;
  if (ekran) {
    c.beginPath();
    c.roundRect(px(16), py(0), px(-16) - px(16), py(-19.6) - py(0), 12);
    c.stroke();
    c.fillStyle = 'rgba(237,227,211,.55)';
    c.beginPath(); c.arc(px(0), py(0), 6, 0, 7); c.fill();
  }
  if (alan) {
    c.font = '30px "National Park"';
    c.textAlign = 'center';
    c.lineJoin = 'round';
    for (const [ad, x, y] of alan.adlar) {
      const g = c.measureText(ad).width / 2 + 10;
      const X = Math.max(g, Math.min(W - g, px(x)));
      c.strokeStyle = '#16110F'; c.lineWidth = 8; c.strokeText(ad, X, py(y) + 52);
      c.fillStyle = '#F1F3EA'; c.fillText(ad, X, py(y) + 52);
    }
  }
  if (bakis) {
    c.fillStyle = '#F1F3EA';
    c.beginPath();
    c.arc(Math.max(12, Math.min(W - 12, px(bakis.x))), Math.max(12, Math.min(H - 12, py(bakis.y))), 11, 0, 7);
    c.fill();
  }
}

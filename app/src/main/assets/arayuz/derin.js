// derin.js: derin çalışmanın sahnesi. Toprağın altı, çalıştıkça derinleşen kökler, odakta köklerde akan ışık.

const KOK_RENGI = ['#755540', '#81614A', '#8C6C54', '#7A5E4A'];

/** Kökleri ekrana göre üretir. Her kökün doğduğu ve tamamlandığı büyüme anı vardır (0-1). */
function kokleriUret(g, ust, derinlik, tohum) {
  const r = rastgele(tohum);
  const kokler = [];
  const genislik = Math.min(g * 0.5, derinlik * 1.25);
  const ekle = (x, y, aci, boy, kalin, d, b0, b1, ata, yer) => {
    const no = kokler.length;
    const k = { p: [x, y], kalin, d, b0, b1, ata, yer };
    kokler.push(k);
    const adim = 9;
    const n = Math.max(4, Math.round(boy / adim));
    let a = aci; let egim = (r() - 0.5) * 0.05;
    const dallar = [];
    let sonraki = Math.round(n * (d ? 0.3 : 0.12)) + Math.floor(r() * 4);
    for (let i = 1; i <= n; i += 1) {
      egim = egim * 0.86 + (r() - 0.5) * 0.085;
      a += egim + (Math.PI / 2 - a) * (d === 0 ? 0.012 : 0.018);
      // Kök toprağın üstüne çıkmaz.
      if (y < ust + 16 && i > 2 && Math.sin(a) < 0.25) { a += Math.cos(a) > 0 ? 0.16 : -0.16; egim = 0; }
      x += Math.cos(a) * adim; y = Math.max(ust + 1, y + Math.sin(a) * adim);
      k.p.push(x, y);
      if (i === sonraki && d < 3 && i < n - 3) {
        dallar.push([x, y, a, i / n, i]);
        sonraki += Math.round((d ? 5 : 7) + r() * (d ? 8 : 9));
      }
    }
    dallar.forEach(([dx, dy, da, t, i], s) => {
      const yon = (s % 2 ? 1 : -1) * (r() < 0.15 ? -1 : 1);
      const dogum = b0 + (b1 - b0) * t + 0.015;
      if (dogum > 0.97) return;
      ekle(dx, dy, da + yon * (0.55 + r() * 0.6), boy * (0.2 + r() * 0.26) * (1.1 - t * 0.5), kalin * (1 - t * 0.6) * 0.5, d + 1, dogum, Math.min(1, dogum + 0.2 + r() * 0.2), no, i);
    });
  };
  const adet = 9;
  for (let i = 0; i < adet; i += 1) {
    const yon = (i / (adet - 1)) * 2 - 1 + (r() - 0.5) * 0.08;
    const kenar = Math.abs(yon);
    const boy = (kenar > 0.6 ? genislik * (1.02 + r() * 0.22) : derinlik * (0.88 + r() * 0.2));
    ekle(g / 2 + yon * derinlik * 0.035, ust - 2, Math.PI / 2 - yon * 1.32, boy, derinlik * (0.034 - kenar * 0.008), 0, i % 2 ? 0 : 0.02, 0.92 + r() * 0.08, -1, 0);
  }
  return kokler;
}

class DerinSahne {
  constructor(tuval) {
    this.tuval = tuval;
    this.c = tuval.getContext('2d');
    this.zemin = document.createElement('canvas');
    this.katman = document.createElement('canvas');
    this.isik = isikDamgasi();
    this.g = 0; this.y = 0;
    this.hedef = 0.06; this.buyume = 0.06; this.cizilen = -1;
    this.canli = 0; this.hedefCanli = 0; this.puan = 50;
    this.akislar = [];
    this.son = 0; this.saat = 12; this.tohum = 1;
    this.sakin = false;
    this.az = matchMedia('(prefers-reduced-motion: reduce)');
  }

  olcule(g, y) {
    const o = Math.min(2, devicePixelRatio || 1);
    if (g === this.g && y === this.y && o === this.o) return;
    Object.assign(this, { g, y, o });
    for (const t of [this.tuval, this.zemin, this.katman]) { t.width = Math.round(g * o); t.height = Math.round(y * o); }
    this.ust = Math.round(sikistir(y * 0.085, 40, 84));
    this.kokler = null;
    this.zeminSaati = -1;
  }

  /** sure: ms, hedef: dakika ya da 0, canli: şu an odakta mı. */
  durumVer({ sure, hedef, canli, puan, saat, tohum }) {
    const x = sure / ((hedef || 180) * 60_000);
    this.hedef = 0.06 + 0.94 * (x < 1 ? 0.86 * x ** 0.8 : 0.86 + 0.14 * (1 - Math.exp(1 - x)));
    this.hedefCanli = canli ? 1 : 0;
    this.puan = puan;
    this.saat = saat;
    if (tohum !== this.tohum) { this.tohum = tohum; this.kokler = null; }
  }

  /** Sahne yeniden açılırken kökler son hâliyle gelir. */
  yerlestir() { this.buyume = this.hedef; this.cizilen = -1; this.akislar = []; }

  ciz(z) {
    if (!this.g) return;
    const dt = Math.min(0.2, (z - this.son) / 1000 || 0);
    this.son = z;
    const duran = this.sakin || this.az.matches;
    this.buyume = duran ? this.hedef : ara(this.buyume, this.hedef, sikistir(dt * 0.8));
    this.canli = ara(this.canli, this.hedefCanli, duran ? 1 : sikistir(dt * 0.8));
    if (!this.kokler) {
      this.kokler = kokleriUret(this.g, this.ust, this.y * 0.66 - this.ust, this.tohum * 31 + 5);
      this.cizilen = -1; this.akislar = [];
    }
    if (Math.floor(this.saat * 6) !== this.zeminSaati) this.#zeminHazirla();
    if (Math.abs(this.buyume - this.cizilen) > 0.0012) this.#kokleriHazirla();
    const c = this.c;
    c.setTransform(1, 0, 0, 1, 0, 0);
    c.drawImage(this.zemin, 0, 0);
    c.globalAlpha = 0.62 + 0.38 * this.canli;
    c.drawImage(this.katman, 0, 0);
    c.globalAlpha = 1;
    c.setTransform(this.o, 0, 0, this.o, 0, 0);
    if (!duran) this.#akis(dt);
    // Yazıların durduğu alt bölüm sadeleşir.
    const gr = c.createLinearGradient(0, this.y * 0.5, 0, this.y);
    gr.addColorStop(0, 'rgba(15,10,8,0)');
    gr.addColorStop(0.55, 'rgba(15,10,8,.82)');
    gr.addColorStop(1, 'rgba(12,8,7,.96)');
    c.fillStyle = gr;
    c.fillRect(0, this.y * 0.5, this.g, this.y * 0.5);
  }

  #zeminHazirla() {
    this.zeminSaati = Math.floor(this.saat * 6);
    const { g, y, ust, o } = this;
    const c = this.zemin.getContext('2d');
    c.setTransform(o, 0, 0, o, 0, 0);
    const gr = c.createLinearGradient(0, ust, 0, y);
    gr.addColorStop(0, '#33251E'); gr.addColorStop(0.3, '#261A15'); gr.addColorStop(0.7, '#17100E'); gr.addColorStop(1, '#0D0908');
    c.fillStyle = gr;
    c.fillRect(0, 0, g, y);
    const r = rastgele(77);
    // Toprak katmanları
    for (let i = 0; i < 4; i += 1) {
      const y0 = ust + (y - ust) * (0.14 + i * 0.19);
      const f1 = r() * 6; const f2 = r() * 6;
      c.fillStyle = i % 2 ? 'rgba(12,8,7,.24)' : 'rgba(116,82,58,.055)';
      c.beginPath(); c.moveTo(0, y);
      for (let x = 0; x <= g + 12; x += 12) c.lineTo(x, y0 + Math.sin(x / 190 + f1) * 11 + Math.sin(x / 67 + f2) * 4);
      c.lineTo(g + 12, y); c.fill();
    }
    // Taşlar ve ince taneler
    const alan = g * y / 9000;
    for (let i = 0; i < alan; i += 1) {
      const x = r() * g; const yy = ust + 12 + r() * (y - ust);
      const b = r() < 0.12 ? 5 + r() * 13 : 0.6 + r() * 1.8;
      c.fillStyle = b > 4 ? `rgba(${r() < 0.5 ? '96,76,62' : '66,52,45'},.34)` : `rgba(214,178,140,${0.05 + r() * 0.12})`;
      c.beginPath(); c.ellipse(x, yy, b * (1.1 + r() * 0.5), b * (0.7 + r() * 0.2), r() * 3, 0, TAU); c.fill();
    }
    // Yer üstü: aynı saatin göğü ve çınarın dibi
    const [gokUst, , ufuk] = gokRenkleri(this.saat);
    const gk = c.createLinearGradient(0, 0, 0, ust);
    gk.addColorStop(0, renk(karis(gokUst, [14, 18, 26], 0.35))); gk.addColorStop(1, renk(karis(ufuk, [16, 22, 28], 0.45)));
    c.fillStyle = gk;
    c.beginPath(); c.moveTo(0, 0); c.lineTo(g, 0); c.lineTo(g, ust);
    for (let x = g; x >= -8; x -= 8) c.lineTo(x, ust - 3 + Math.sin(x / 83) * 2.5 + Math.sin(x / 29 + 1) * 1.2);
    c.fill();
    const w = sikistir(y * 0.055, 24, 58);
    c.fillStyle = '#6A5444';
    c.beginPath(); c.moveTo(g / 2 - w * 0.5, 0);
    c.quadraticCurveTo(g / 2 - w * 0.55, ust * 0.7, g / 2 - w * 1.05, ust + 3);
    c.lineTo(g / 2 + w * 1.05, ust + 3);
    c.quadraticCurveTo(g / 2 + w * 0.55, ust * 0.7, g / 2 + w * 0.5, 0);
    c.fill();
    const l = rastgele(5);
    for (let i = 0; i < 7; i += 1) {
      c.fillStyle = i % 2 ? 'rgba(168,146,118,.4)' : 'rgba(62,48,40,.5)';
      c.beginPath(); c.ellipse(g / 2 + (l() - 0.5) * w * 0.8, l() * ust * 0.8, w * (0.07 + l() * 0.07), w * (0.1 + l() * 0.13), 0, 0, TAU); c.fill();
    }
  }

  /** Kökün şu anki uzunluğunun payı. */
  #pay(k) { return sikistir((this.buyume - k.b0) / (k.b1 - k.b0)); }

  #kokleriHazirla() {
    this.cizilen = this.buyume;
    const c = this.katman.getContext('2d');
    c.setTransform(1, 0, 0, 1, 0, 0);
    c.clearRect(0, 0, this.katman.width, this.katman.height);
    c.setTransform(this.o, 0, 0, this.o, 0, 0);
    // İnce kökler arkada kalır.
    for (let d = 3; d >= 0; d -= 1) {
      c.fillStyle = KOK_RENGI[d];
      for (const k of this.kokler) {
        if (k.d !== d) continue;
        const f = this.#pay(k);
        if (f <= 0.01) continue;
        const n = (k.p.length / 2 - 1) * f;
        const kal = k.kalin * (0.35 + 0.65 * sikistir((this.buyume - k.b0) / 0.5));
        const sol = []; const sag = [];
        for (let i = 0; i <= Math.ceil(n); i += 1) {
          const j = Math.min(i, n); const a = Math.floor(j); const t = j - a;
          const b = Math.min(a + 1, k.p.length / 2 - 1);
          const x = ara(k.p[a * 2], k.p[b * 2], t); const y = ara(k.p[a * 2 + 1], k.p[b * 2 + 1], t);
          const q = Math.max(0, Math.min(a, k.p.length / 2 - 2));
          const ex = k.p[q * 2 + 2] - k.p[q * 2]; const ey = k.p[q * 2 + 3] - k.p[q * 2 + 1];
          const u = Math.hypot(ex, ey) || 1;
          const h = Math.max(0.35, kal / 2 * (1 - j / n) ** 0.75);
          sol.push(x - ey / u * h, y + ex / u * h); sag.push(x + ey / u * h, y - ex / u * h);
        }
        c.globalAlpha = d === 3 ? 0.6 : d === 2 ? 0.85 : 1;
        c.beginPath(); c.moveTo(sol[0], sol[1]);
        for (let i = 2; i < sol.length; i += 2) c.lineTo(sol[i], sol[i + 1]);
        for (let i = sag.length - 2; i >= 0; i -= 2) c.lineTo(sag[i], sag[i + 1]);
        c.fill();
      }
    }
    c.globalAlpha = 1;
  }

  /** Köklerin ucundan gövdeye akan ışık. Odak azalınca seyrekleşir, durunca söner. */
  #akis(dt) {
    const istenen = this.canli > 0.4 ? 3 + Math.round(sikistir(this.puan / 100) * 11) : 0;
    if (this.akislar.length < istenen && Math.random() < dt * 2.2) {
      const uygun = this.kokler.filter((k) => k.d < 3 && this.#pay(k) > 0.35);
      if (uygun.length) {
        const k = uygun[Math.floor(Math.random() * uygun.length)];
        this.akislar.push({ k, i: (k.p.length / 2 - 1) * this.#pay(k) * 0.96, yas: 0, hiz: 5 + Math.random() * 3.5, iz: [] });
      }
    }
    const c = this.c;
    c.save();
    c.globalCompositeOperation = 'lighter';
    for (const a of this.akislar) {
      a.yas += dt;
      a.i -= a.hiz * dt;
      if (a.i < 0) { if (a.k.ata < 0) { a.bitti = true; continue; } a.i = a.k.yer; a.k = this.kokler[a.k.ata]; }
      const q = Math.floor(a.i); const t = a.i - q; const s = Math.min(q + 1, a.k.p.length / 2 - 1);
      const x = ara(a.k.p[q * 2], a.k.p[s * 2], t); const y = ara(a.k.p[q * 2 + 1], a.k.p[s * 2 + 1], t);
      a.iz.push([x, y]); if (a.iz.length > 9) a.iz.shift();
      const guc = Math.min(1, a.yas / 1.5) * this.canli;
      a.iz.forEach(([ix, iy], n) => {
        const u = (n + 1) / a.iz.length;
        const b = 3 + u * 6;
        c.globalAlpha = guc * u * u * 0.75;
        c.drawImage(this.isik, ix - b, iy - b, b * 2, b * 2);
      });
    }
    c.restore();
    this.akislar = this.akislar.filter((a) => !a.bitti && this.canli > 0.02);
  }
}

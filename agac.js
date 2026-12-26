// agac.js: gökyüzü, tepeler ve büyüyen çınar. Hepsi kodla çizilir, resim dosyası yoktur.

const TAU = Math.PI * 2;
const sikistir = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x));
const yumusat = (x) => { const t = sikistir(x); return t * t * (3 - 2 * t); };
const acilis = (x) => 1 - (1 - sikistir(x)) ** 2;
const ara = (a, b, t) => a + (b - a) * t;

function rastgele(tohum) {
  let a = tohum >>> 0;
  return () => {
    a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

// Saate göre gök renkleri: üst, orta, ufuk. Hepsi koyu tutulur, ekran göz almasın.
const GOK = [
  [0, '#0E1A2C', '#16293E', '#223C52'],
  [5, '#111E33', '#22324C', '#43506A'],
  [6.5, '#1A2A45', '#474763', '#8F6A6C'],
  [8.5, '#1D3B52', '#33606F', '#6C8F8B'],
  [13, '#1C4258', '#2D6574', '#5F9390'],
  [16.5, '#1D3A52', '#3E5D70', '#8C8C7E'],
  [18, '#1B2B47', '#4C4467', '#A06B5C'],
  [19.5, '#14233B', '#2A3757', '#4A5275'],
  [22, '#0E1A2C', '#16293E', '#223C52'],
  [24, '#0E1A2C', '#16293E', '#223C52'],
];
const rgb = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
const renk = (c, a = 1) => `rgba(${c.map(Math.round).join(',')},${a})`;
const karis = (a, b, t) => a.map((x, i) => ara(x, b[i], t));

function gokRenkleri(saat) {
  let i = 0;
  while (i < GOK.length - 2 && saat >= GOK[i + 1][0]) i += 1;
  const [s0, ...a] = GOK[i];
  const [s1, ...b] = GOK[i + 1];
  const t = (saat - s0) / (s1 - s0);
  return a.map((h, k) => karis(rgb(h), rgb(b[k]), t));
}

// ---- Çınarın iskeleti ----

const DERINLIK = 7;

function iskelet(tohum) {
  const r = rastgele(tohum);
  const dallar = [];
  const ekle = (ebeveyn, d, aci, boy, kalinlik) => {
    const no = dallar.length;
    const dogum = d === 0 ? 0 : 0.02 + (d / DERINLIK) * 0.5 + r() * 0.06;
    dallar.push({ ebeveyn, d, aci, boy, kalinlik, dogum, faz: r() * TAU });
    if (d >= DERINLIK) return;
    const adet = d === 0 ? 4 : d < 3 ? 3 : r() < 0.35 ? 3 : 2;
    const aciklik = d === 0 ? 1.05 : 0.62;
    for (let i = 0; i < adet; i += 1) {
      const yer = adet === 1 ? 0 : (i / (adet - 1)) * 2 - 1;
      const sapma = yer * aciklik + (r() - 0.5) * 0.34;
      ekle(no, d + 1, sapma, boy * ara(0.68, 0.86, r()) * (d === 0 ? 0.86 : 1), kalinlik * (adet === 3 ? 0.6 : 0.68));
    }
  };
  ekle(-1, 0, 0, 1, 1);

  // Tam boyunu ölç, sonra her ekrana sığacak şekilde ölçekle.
  const uc = [];
  let sol = 0; let sag = 0; let ust = 0;
  for (const b of dallar) {
    const e = b.ebeveyn < 0 ? { x: 0, y: 0, a: -Math.PI / 2 } : uc[b.ebeveyn];
    // Dallar aşağı sarkmasın diye açı biraz yukarı çekilir.
    let a = e.a + b.aci;
    a = ara(a, -Math.PI / 2, b.d > 1 ? 0.13 : 0);
    const n = { x: e.x + Math.cos(a) * b.boy, y: e.y + Math.sin(a) * b.boy, a };
    uc.push(n);
    sol = Math.min(sol, n.x); sag = Math.max(sag, n.x); ust = Math.min(ust, n.y);
  }

  const yapraklar = [];
  dallar.forEach((b, no) => {
    if (b.d < 2) return;
    // Uçtaki yapraklar kalıcıdır. İçtekiler gençken görünür, taç kapanınca dökülmez, gölgede kalır.
    const adet = b.d === DERINLIK ? 3 : b.d >= 5 ? 1 : b.d >= 3 ? 2 : 3;
    for (let i = 0; i < adet; i += 1) {
      const u = uc[no];
      // Işık sol üstten gelir. Oradaki yapraklar daha açık olur.
      const isik = sikistir(0.5 + (-u.x / (sag - sol)) * 0.7 + ((u.y / ust) - 0.6) * 0.9 + (r() - 0.5) * 0.5);
      yapraklar.push({
        dal: no,
        yer: ara(0.45, 1.05, r()),
        dx: (r() - 0.5) * 0.22,
        dy: (r() - 0.5) * 0.22,
        aci: r() * TAU,
        boy: ara(0.75, 1.25, r()),
        ton: Math.min(3, Math.floor(isik * 4)),
        dogum: sikistir(b.dogum + 0.05 + r() * (b.d < 5 ? 0.12 : 0.36), 0, 0.95),
        solma: b.d < 5 ? sikistir(b.dogum + 0.34 + r() * 0.14, 0, 0.85) : 2,
        faz: r() * TAU,
      });
    }
  });
  return { dallar, yapraklar, en: sag - sol, boy: -ust, kayma: (sag + sol) / 2 };
}

// ---- Yaprak damgaları ----

const YAPRAK_TONU = ['#3F6B52', '#5C8A5E', '#86A867', '#B7C47C'];

function yaprakDamgasi(ton) {
  const t = document.createElement('canvas');
  t.width = 48; t.height = 48;
  const c = t.getContext('2d');
  c.translate(24, 28);
  c.fillStyle = YAPRAK_TONU[ton];
  // Çınar yaprağı: beş sivri lob.
  const uclar = [[0, -22], [16, -13], [19, 4], [-19, 4], [-16, -13]];
  const sira = [uclar[3], uclar[4], uclar[0], uclar[1], uclar[2]];
  const girinti = [[-9, -6], [-6, -11], [6, -11], [9, -6]];
  c.beginPath();
  c.moveTo(0, 9);
  c.quadraticCurveTo(-8, 10, ...sira[0]);
  for (let i = 0; i < 4; i += 1) {
    c.quadraticCurveTo(girinti[i][0] * 1.15, girinti[i][1] * 1.05, ...girinti[i]);
    c.lineTo(...sira[i + 1]);
  }
  c.quadraticCurveTo(8, 10, 0, 9);
  c.fill();
  c.strokeStyle = 'rgba(20,34,30,.28)';
  c.lineWidth = 1.4;
  c.beginPath();
  c.moveTo(0, 16); c.lineTo(0, -15);
  c.moveTo(0, 4); c.lineTo(11, -8);
  c.moveTo(0, 4); c.lineTo(-11, -8);
  c.stroke();
  return t;
}

function isikDamgasi() {
  const t = document.createElement('canvas');
  t.width = 48; t.height = 48;
  const c = t.getContext('2d');
  const g = c.createRadialGradient(24, 24, 0, 24, 24, 24);
  g.addColorStop(0, 'rgba(255,238,190,1)');
  g.addColorStop(0.16, 'rgba(247,212,134,.75)');
  g.addColorStop(1, 'rgba(247,212,134,0)');
  c.fillStyle = g;
  c.fillRect(0, 0, 48, 48);
  return t;
}

// Koruda ağaçların duracağı yerler (ekran genişliğine oranla).
const KORU = [0.12, 0.88, 0.27, 0.74, 0.04, 0.96, 0.19, 0.81, 0.34, 0.67, 0.08, 0.92];

export class Sahne {
  constructor(tuval) {
    this.tuval = tuval;
    this.c = tuval.getContext('2d');
    this.arka = document.createElement('canvas');
    this.yaprak = YAPRAK_TONU.map((_, i) => yaprakDamgasi(i));
    this.isik = isikDamgasi();
    this.iskeletler = new Map();
    this.korular = new Map();
    this.g = 1; this.y = 1; this.zemin = 1; this.tavan = 0; this.merkez = 0.5;
    this.buyume = 0; this.hedefBuyume = 0;
    this.tohum = 1; this.koru = 0;
    this.uyanik = 0; this.hedefUyanik = 0;
    this.atesbocegi = 0;
    this.sakin = false;
    this.ucusan = [];
    this.gecis = null;
    this.saat = 12;
    this.arkaAnahtar = '';
    this.son = 0;
    this.az = matchMedia('(prefers-reduced-motion: reduce)');
  }

  olcule(g, y, zemin, tavan, merkez) {
    const o = Math.min(2, window.devicePixelRatio || 1);
    Object.assign(this, { g, y, zemin, tavan, merkez, o });
    this.tuval.width = Math.round(g * o);
    this.tuval.height = Math.round(y * o);
    this.arkaAnahtar = '';
    this.korular.clear();
  }

  // buyume: 0-1, koru: bugün tamamlanan ağaç sayısı, seri: aralıksız dakika
  durumVer({ buyume, koru, seri, uyanik, gun, saat }) {
    this.saat = saat;
    this.gun = gun;
    if (this.koru !== koru || this.tohum !== gun + koru) {
      this.koru = koru;
      this.tohum = gun + koru;
      this.buyume = buyume;
    }
    this.hedefBuyume = buyume;
    this.hedefUyanik = uyanik ? 1 : 0;
    this.atesbocegi = uyanik ? Math.min(36, 3 + Math.floor(seri / 2)) : 0;
  }

  kutla(buyuk) {
    if (this.az.matches || this.sakin) return;
    const r = Math.random;
    const h = this.zemin - this.tavan;
    for (let i = 0; i < (buyuk ? 60 : 16); i += 1) {
      this.ucusan.push({
        x: this.g * this.merkez + (r() - 0.5) * h * 0.7, y: this.zemin - h * (0.35 + r() * 0.5),
        vx: (r() - 0.35) * 46, vy: -14 - r() * 40, a: r() * TAU, va: (r() - 0.5) * 3, omur: 5 + r() * 3, yas: 0, ton: 1 + Math.floor(r() * 3), boy: 0.6 + r() * 0.6,
      });
    }
  }

  // Tamamlanan ağaç küçülüp korudaki yerine gider.
  koruyaGonder(tohum, sira) {
    if (this.az.matches || this.sakin) return;
    this.gecis = { tohum, sira, t: 0 };
  }

  ciz(zaman) {
    const dt = Math.min(0.2, (zaman - this.son) / 1000 || 0);
    this.son = zaman;
    const c = this.c;
    const hizli = this.az.matches ? 1 : sikistir(dt * 1.4);
    this.buyume = ara(this.buyume, this.hedefBuyume, hizli);
    this.uyanik = ara(this.uyanik, this.hedefUyanik, sikistir(dt * 0.9));

    this.#arkaHazirla();
    c.setTransform(1, 0, 0, 1, 0, 0);
    c.drawImage(this.arka, 0, 0);
    c.setTransform(this.o, 0, 0, this.o, 0, 0);

    const duran = this.az.matches || this.sakin;
    const t = duran ? 0 : zaman / 1000;
    const boy = this.zemin - this.tavan;
    const x = this.g * this.merkez;

    this.#kokler(x, boy);
    if (this.gecis) {
      this.gecis.t += dt / 3.2;
      const k = yumusat(this.gecis.t);
      const yer = this.#koruYeri(this.gecis.sira);
      this.#agac(c, this.gecis.tohum, 1, ara(x, yer.x, k), ara(this.zemin + 3, yer.y, k), ara(boy, yer.boy, k), t, 1);
      if (this.gecis.t >= 1) { this.gecis = null; this.arkaAnahtar = ''; }
    } else {
      this.#agac(c, this.tohum, this.buyume, x, this.zemin + 3, boy, t, 1);
    }
    // Toprağın üst kenarı gövdenin önüne gelir.
    c.fillStyle = '#2A211E';
    c.fillRect(0, this.zemin, this.g, 2);

    if (this.uyanik < 0.98) {
      c.fillStyle = `rgba(9,15,26,${0.34 * (1 - this.uyanik)})`;
      c.fillRect(0, 0, this.g, this.zemin);
    }
    this.#bocekler(t, boy, x);
    this.#ucusanlar(dt);
  }

  #iskelet(tohum) {
    if (!this.iskeletler.has(tohum)) {
      if (this.iskeletler.size > 16) this.iskeletler.clear();
      this.iskeletler.set(tohum, iskelet((tohum * 7919 + 13) >>> 0));
    }
    return this.iskeletler.get(tohum);
  }

  #koruYeri(sira) {
    const i = sira % KORU.length;
    const boy = (this.zemin - this.tavan) * (0.15 + ((i * 37) % 10) / 160);
    return { x: this.g * KORU[i], y: this.#tepe(this.g * KORU[i], 1) + 6, boy: sikistir(boy, 40, 110) };
  }

  #tepe(x, kat) {
    const h = sikistir(this.zemin * 0.13, 30, 90);
    const u = x / Math.max(this.g, 600);
    return kat === 0
      ? this.zemin - h * (1.05 + 0.55 * Math.sin(u * 4.1 + 0.6) + 0.18 * Math.sin(u * 11 + 2))
      : this.zemin - h * (0.42 + 0.26 * Math.sin(u * 5.3 + 3.4) + 0.08 * Math.sin(u * 14));
  }

  #arkaHazirla() {
    const ceyrek = Math.floor(this.saat * 6);
    const adet = this.koru - (this.gecis ? 1 : 0);
    const anahtar = `${ceyrek}/${adet}/${this.gun}`;
    if (anahtar === this.arkaAnahtar) return;
    this.arkaAnahtar = anahtar;
    const { g, y, zemin, o } = this;
    this.arka.width = this.tuval.width;
    this.arka.height = this.tuval.height;
    const c = this.arka.getContext('2d');
    c.setTransform(o, 0, 0, o, 0, 0);

    const [ust, orta, ufuk] = gokRenkleri(this.saat);
    const gr = c.createLinearGradient(0, 0, 0, zemin);
    gr.addColorStop(0, renk(ust));
    gr.addColorStop(0.55, renk(orta));
    gr.addColorStop(1, renk(ufuk));
    c.fillStyle = gr;
    c.fillRect(0, 0, g, zemin + 2);

    const gece = this.saat < 5 || this.saat >= 21 ? 1 : this.saat < 7 ? (7 - this.saat) / 2 : this.saat >= 18.5 ? (this.saat - 18.5) / 2.5 : 0;
    if (gece > 0) {
      const r = rastgele(42);
      for (let i = 0; i < 110; i += 1) {
        const b = r();
        c.fillStyle = `rgba(226,232,240,${gece * (0.15 + b * 0.5)})`;
        c.beginPath();
        c.arc(r() * g, r() * zemin * 0.8, 0.5 + b * 0.9, 0, TAU);
        c.fill();
      }
    }

    c.fillStyle = renk(karis(ufuk, [22, 40, 50], 0.62));
    this.#tepeCiz(c, 0);
    c.fillStyle = renk(karis(ufuk, [16, 30, 34], 0.86));
    this.#tepeCiz(c, 1);

    for (let i = 0; i < Math.min(adet, KORU.length); i += 1) {
      const p = this.#koruYeri(i);
      this.#agac(c, this.gun + i, 1, p.x, p.y, p.boy, 0, 0.92);
    }

    c.fillStyle = '#211A18';
    c.fillRect(0, zemin, g, y - zemin);
  }

  #tepeCiz(c, kat) {
    c.beginPath();
    c.moveTo(0, this.zemin + 2);
    for (let x = 0; x <= this.g + 8; x += 8) c.lineTo(x, this.#tepe(x, kat));
    c.lineTo(this.g + 8, this.zemin + 2);
    c.fill();
  }

  #kokler(x, boy) {
    const c = this.c;
    const k = yumusat(this.buyume * 1.2);
    if (k < 0.02) return;
    const r = rastgele(this.tohum + 5);
    c.strokeStyle = '#382B26';
    c.lineCap = 'round';
    for (let i = 0; i < 7; i += 1) {
      const yon = (i / 6) * 2 - 1 + (r() - 0.5) * 0.2;
      const uz = boy * (0.2 + r() * 0.24) * k;
      c.lineWidth = Math.max(1, boy * 0.011 * k * (1 - Math.abs(yon) * 0.4));
      c.beginPath();
      c.moveTo(x + yon * boy * 0.02, this.zemin);
      c.quadraticCurveTo(x + yon * uz * 0.4, this.zemin + uz * 0.12, x + yon * uz * 1.5, this.zemin + uz * (0.55 - Math.abs(yon) * 0.3));
      c.stroke();
    }
  }

  #agac(c, tohum, g, x0, y0, alanBoyu, t, saydamlik) {
    const is = this.#iskelet(tohum);
    const enSiniri = Math.min(this.g * 0.94, alanBoyu * 1.25);
    const birim = Math.min(alanBoyu / (is.boy * 1.05), enSiniri / (is.en * 1.06));
    const olcek = birim * ara(0.2, 1, Math.pow(g, 0.62));
    const govde = birim * 0.2 * ara(0.1, 1, Math.pow(g, 0.85));
    const uc = new Array(is.dallar.length);

    c.save();
    c.globalAlpha = saydamlik;
    c.lineCap = 'round';
    for (let i = 0; i < is.dallar.length; i += 1) {
      const b = is.dallar[i];
      const buy = b.d === 0 ? 0.4 + 0.6 * yumusat(g / 0.35) : acilis((g - b.dogum) / 0.3);
      if (buy <= 0.01) { uc[i] = null; continue; }
      const e = b.ebeveyn < 0 ? { x: x0, y: y0, a: -Math.PI / 2, x1: x0, y1: y0 } : uc[b.ebeveyn];
      if (!e) { uc[i] = null; continue; }
      let a = e.a + b.aci;
      a = ara(a, -Math.PI / 2, b.d > 1 ? 0.13 : 0);
      if (t) a += Math.sin(t * 0.8 + b.faz) * 0.0035 * b.d + Math.sin(t * 0.33) * 0.0022 * b.d;
      const boy = b.boy * olcek * buy;
      const x = e.x + Math.cos(a) * boy;
      const y = e.y + Math.sin(a) * boy;
      uc[i] = { x, y, a, bx: e.x, by: e.y, buy };
      const w = Math.max(0.7, govde * b.kalinlik * (0.35 + 0.65 * buy));
      c.strokeStyle = b.d < 2 ? '#7A6C5D' : b.d < 4 ? '#6A5D51' : '#574E46';
      if (b.d === 0) {
        this.#govde(c, e.x, e.y, x, y, w, govde * 0.72);
      } else {
        c.lineWidth = w;
        c.beginPath();
        c.moveTo(e.x, e.y);
        c.lineTo(x, y);
        c.stroke();
      }
    }

    // Fidanın ilk yaprakları. Ağaç büyüyünce yerini taca bırakır.
    const fidan = 1 - yumusat((g - 0.19) / 0.15);
    const tepe = uc[0];
    if (fidan > 0.01 && tepe) {
      const b = Math.max(20, alanBoyu * 0.082) * ara(0.75, 1.15, sikistir(g / 0.1)) * fidan;
      const adet = g < 0.03 ? 2 : g < 0.07 ? 3 : g < 0.12 ? 5 : 7;
      for (let i = 0; i < adet; i += 1) {
        const yon = adet === 2 ? (i ? 1 : -1) : (i / (adet - 1)) * 2 - 1;
        const yaprakAci = yon * 1.0 + (t ? Math.sin(t * 1.1 + i) * 0.05 : 0);
        c.save();
        c.translate(tepe.x, tepe.y);
        c.rotate(yaprakAci);
        c.drawImage(this.yaprak[2 + (i % 2)], -b / 2, -b * 0.98, b, b);
        c.restore();
      }
    }

    const yb = sikistir(alanBoyu * ara(0.05, 0.036, sikistir(g * 1.6)), 4, 24);
    for (const l of is.yapraklar) {
      const u = uc[l.dal];
      if (!u) continue;
      const k = yumusat((g - l.dogum) / 0.06) * (1 - yumusat((g - l.solma) / 0.12));
      if (k <= 0.02) continue;
      const b = yb * l.boy * k;
      const x = ara(u.bx, u.x, l.yer) + l.dx * olcek;
      const y = ara(u.by, u.y, l.yer) + l.dy * olcek;
      const a = l.aci + (t ? Math.sin(t * 1.3 + l.faz) * 0.16 : 0);
      const cs = Math.cos(a) * b / 48;
      const sn = Math.sin(a) * b / 48;
      c.save();
      c.transform(cs, sn, -sn, cs, x, y);
      c.drawImage(this.yaprak[l.ton], -24, -24);
      c.restore();
    }
    c.restore();
  }

  #govde(c, x0, y0, x1, y1, alt, ust) {
    c.fillStyle = '#7A6C5D';
    c.beginPath();
    c.moveTo(x0 - alt * 0.95, y0);
    c.quadraticCurveTo(x0 - alt * 0.5, y0 - (y0 - y1) * 0.22, x1 - ust / 2, y1);
    c.lineTo(x1 + ust / 2, y1);
    c.quadraticCurveTo(x0 + alt * 0.5, y0 - (y0 - y1) * 0.22, x0 + alt * 0.95, y0);
    c.fill();
    c.beginPath();
    c.arc(x1, y1, ust / 2, 0, TAU);
    c.fill();
    if (alt < 9) return;
    // Çınar kabuğunun açık lekeleri.
    const r = rastgele(99);
    for (let i = 0; i < 9; i += 1) {
      const k = 0.08 + r() * 0.84;
      const w = ara(alt, ust, k);
      c.fillStyle = i % 2 ? 'rgba(178,164,138,.5)' : 'rgba(84,76,66,.5)';
      c.beginPath();
      c.ellipse(ara(x0, x1, k) + (r() - 0.5) * w * 0.55, ara(y0, y1, k), w * (0.08 + r() * 0.09), w * (0.12 + r() * 0.16), 0, 0, TAU);
      c.fill();
    }
  }

  #bocekler(t, boy, x) {
    const adet = this.atesbocegi;
    if (!adet || this.uyanik < 0.03) return;
    if (!this.bocekYeri) {
      const r = rastgele(2027);
      this.bocekYeri = Array.from({ length: 36 }, () => ({ x: (r() - 0.5) * 2, y: r(), f: r() * TAU, h: 0.5 + r() * 0.7, b: 4 + r() * 5 }));
    }
    const c = this.c;
    c.save();
    c.globalCompositeOperation = 'lighter';
    for (let i = 0; i < adet; i += 1) {
      const u = this.bocekYeri[i];
      const px = x + u.x * Math.min(boy * 0.8, this.g * 0.46) + Math.sin(t * 0.31 * u.h + u.f) * 26 + Math.sin(t * 0.83 * u.h) * 7;
      const py = this.zemin - 14 - u.y * boy * 0.8 + Math.cos(t * 0.37 * u.h + u.f * 2) * 18;
      if (py > this.zemin - 6) continue;
      c.globalAlpha = (0.25 + 0.75 * Math.max(0, Math.sin(t * 0.9 * u.h + u.f * 5))) * this.uyanik * 0.9;
      c.drawImage(this.isik, px - u.b, py - u.b, u.b * 2, u.b * 2);
    }
    c.restore();
  }

  #ucusanlar(dt) {
    if (!this.ucusan.length) return;
    const c = this.c;
    for (const u of this.ucusan) {
      u.yas += dt;
      u.vy = Math.min(34, u.vy + 22 * dt);
      u.x += (u.vx + Math.sin(u.yas * 2.2 + u.a) * 16) * dt;
      u.y += u.vy * dt;
      u.a += u.va * dt;
      c.save();
      c.globalAlpha = sikistir((u.omur - u.yas) / 1.5) * (u.y < this.zemin ? 1 : 0);
      c.translate(u.x, u.y);
      c.rotate(u.a);
      const b = 22 * u.boy;
      c.drawImage(this.yaprak[u.ton], -b / 2, -b / 2, b, b);
      c.restore();
    }
    this.ucusan = this.ucusan.filter((u) => u.yas < u.omur && u.y < this.zemin);
  }
}

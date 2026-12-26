// depo.js: kayıtlar ve ayarlar. Her şey tabletteki tarayıcıda kalır.

export const VARSAYILAN = {
  hedef: 50,            // bir ağacın büyüme süresi, dakika
  tolerans: 60,         // kısa ayrılma payı, saniye
  mola: 10,             // mola süresi, dakika
  siklik: 10,           // mesaj sıklığı, dakika. 0 = sadece önemli anlar
  molaOner: 90,         // kaç dakika aralıksız oturunca mola önerilsin. 0 = kapalı
  kendiDur: 120,        // kaç dakika dönmeyince dursun. 0 = kapalı
  hassasiyet: 'orta',
  uzaklik: 'orta',
  yon: 'user',
  sakin: false,
  onizleme: true,
};

export class Depo {
  constructor(ad) {
    this.ad = ad;
    this.calisiyor = true;
  }

  oku() {
    let v = {};
    try { v = JSON.parse(localStorage.getItem(this.ad)) || {}; } catch { /* boş başla */ }
    return {
      dilimler: temizle(v.dilimler),
      acik: temizle([v.acik])[0] || null,
      ayarlar: ayarlariDuzelt(v.ayarlar),
    };
  }

  yaz(dilimler, acik, ayarlar) {
    try {
      localStorage.setItem(this.ad, JSON.stringify({ surum: 1, dilimler, acik, ayarlar }));
      this.calisiyor = true;
    } catch {
      this.calisiyor = false;
    }
    return this.calisiyor;
  }
}

function temizle(liste) {
  if (!Array.isArray(liste)) return [];
  return liste
    .filter((d) => d && (d.t === 'm' || d.t === 'd') && Number.isFinite(d.b) && Number.isFinite(d.s) && d.s > d.b)
    .map((d) => ({ t: d.t, b: d.b, s: d.s }))
    .sort((a, b) => a.b - b.b);
}

function ayarlariDuzelt(gelen) {
  const a = { ...VARSAYILAN };
  if (gelen && typeof gelen === 'object') {
    for (const k of Object.keys(a)) if (typeof gelen[k] === typeof a[k]) a[k] = gelen[k];
  }
  return a;
}

// ---- Dışa ve içe aktarma ----

const iki = (n) => String(n).padStart(2, '0');
const tarih = (z) => { const d = new Date(z); return `${d.getFullYear()}-${iki(d.getMonth() + 1)}-${iki(d.getDate())}`; };
const saat = (z) => { const d = new Date(z); return `${iki(d.getHours())}:${iki(d.getMinutes())}:${iki(d.getSeconds())}`; };

export function csvYap(dilimler) {
  const satirlar = ['tarih;durum;baslangic;bitis;dakika'];
  for (const d of dilimler) {
    const dk = ((d.s - d.b) / 60_000).toFixed(1).replace('.', ',');
    satirlar.push([tarih(d.b), d.t === 'm' ? 'masada' : 'dışarıda', saat(d.b), saat(d.s), dk].join(';'));
  }
  return '\uFEFF' + satirlar.join('\r\n');   // baştaki işaret, Excel'in Türkçe harfleri tanıması için
}

export function yedekYap(dilimler, ayarlar) {
  return JSON.stringify({ program: 'cinar', surum: 1, dilimler, ayarlar });
}

// Yedekteki kayıtları eldekilerle birleştirir. Çakışan zamanlar iki kez sayılmaz.
export function yedekBirlestir(metin, eldeki) {
  const v = JSON.parse(metin);
  if (v.program !== 'cinar') throw new Error('yabancı dosya');
  const sonuc = [];
  for (const d of temizle([...eldeki, ...temizle(v.dilimler)])) {
    const son = sonuc[sonuc.length - 1];
    if (son && d.b < son.s) {
      if (d.s <= son.s) continue;
      if (d.t === son.t) { son.s = d.s; continue; }
      d.b = son.s;
    }
    sonuc.push(d);
  }
  return { dilimler: sonuc, ayarlar: ayarlariDuzelt(v.ayarlar) };
}

export function indir(ad, icerik, tur) {
  const adres = URL.createObjectURL(new Blob([icerik], { type: tur }));
  const a = document.createElement('a');
  a.href = adres;
  a.download = ad;
  document.body.append(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(adres), 10_000);
}

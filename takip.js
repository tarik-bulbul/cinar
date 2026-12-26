// takip.js: süre hesabı. Ekran ve kamera bilmez, sadece "şu an görünüyor mu?" bilgisini alır.
//
// Bir "dilim" şöyledir: { t: 'm' | 'd', b: başlangıç, s: bitiş }
//   m = masada, d = dışarıda. Zamanlar milisaniyedir.

export const DURUM = {
  BOSTA: 'bosta',
  ARANIYOR: 'araniyor',
  MASADA: 'masada',
  DISARIDA: 'disarida',
  DURAKLATILDI: 'duraklatildi',
};

const KAYIP_GORUNME = 5_000;   // bu kadar görünmeyince ekran "seni göremiyorum" der
const ONAY = 1_500;            // dönüşün gerçek sayılması için bu kadar üst üste görünmeli
const KOR_ESIK = 20_000;       // iki kare arasında bundan uzun boşluk varsa kamera çalışmamıştır

export class Takip {
  constructor({ tolerans = 60_000, bildir = () => {} } = {}) {
    this.tolerans = tolerans;
    this.bildir = bildir;
    this.dilimler = [];
    this.acik = null;
    this.durum = DURUM.BOSTA;
    this.sonGorulme = 0;
    this.sonIsle = 0;
    this.aday = null;
    this.arayisBasi = 0;
    this.birlesebilir = false;
  }

  yukle(dilimler, acik) {
    this.dilimler = dilimler || [];
    // Tarayıcı aniden kapandıysa açık dilim son kaydedilen anda biter.
    if (acik && acik.s > acik.b) this.dilimler.push(acik);
    this.acik = null;
    this.birlesebilir = true;
  }

  basla(simdi) {
    this.durum = DURUM.ARANIYOR;
    this.arayisBasi = simdi;
    this.sonIsle = simdi;
    this.aday = null;
    this.bildir('basladi', {});
  }

  duraklat(simdi) {
    if (this.durum === DURUM.BOSTA || this.durum === DURUM.DURAKLATILDI) return;
    this.#kapat(simdi);
    this.durum = DURUM.DURAKLATILDI;
    this.birlesebilir = true;
    this.bildir('duraklatildi', {});
  }

  devam(simdi) {
    if (this.durum !== DURUM.DURAKLATILDI) return;
    this.durum = DURUM.ARANIYOR;
    this.arayisBasi = simdi;
    this.sonIsle = simdi;
    this.aday = null;
    this.bildir('devam', {});
  }

  durdur(simdi) {
    if (this.durum === DURUM.BOSTA) return;
    this.#kapat(simdi);
    this.durum = DURUM.BOSTA;
    this.birlesebilir = false;
    this.bildir('durdu', {});
  }

  // Her kamera karesinden sonra çağrılır.
  isle(simdi, gorunuyor) {
    if (this.durum === DURUM.BOSTA || this.durum === DURUM.DURAKLATILDI) return;

    const bosluk = simdi - this.sonIsle;
    if (bosluk > KOR_ESIK && bosluk > this.tolerans) this.#korAralik(simdi, bosluk);
    this.sonIsle = simdi;

    if (!gorunuyor) this.aday = null;
    else if (this.aday === null) this.aday = simdi;
    const onaylandi = gorunuyor && simdi - this.aday >= ONAY;

    if (this.durum === DURUM.ARANIYOR) {
      if (onaylandi) this.#masayaGec(this.aday, simdi, null);
      else if (!gorunuyor && simdi - this.arayisBasi >= this.tolerans) {
        this.#ac('d', this.arayisBasi, simdi);
        this.durum = DURUM.DISARIDA;
        this.bildir('ayrildi', { oturus: 0 });
      }
      return;
    }

    if (this.durum === DURUM.MASADA) {
      const yokluk = simdi - this.sonGorulme;
      if (gorunuyor && (yokluk < KAYIP_GORUNME || onaylandi)) {
        if (yokluk >= KAYIP_GORUNME) this.bildir('kisaDonus', { yokluk });
        this.sonGorulme = simdi;
        this.acik.s = simdi;
      } else if (!gorunuyor && yokluk >= this.tolerans) {
        const bitis = this.sonGorulme;
        const oturus = bitis - this.acik.b;
        this.#dilimiYaz(bitis);
        this.#ac('d', bitis, simdi);
        this.durum = DURUM.DISARIDA;
        this.bildir('ayrildi', { oturus });
      }
      return;
    }

    // DISARIDA
    if (onaylandi) {
      const donusAni = Math.max(this.aday, this.acik.b);
      const disarida = donusAni - this.acik.b;
      this.#dilimiYaz(donusAni);
      this.#masayaGec(donusAni, simdi, disarida);
    } else if (!gorunuyor) {
      this.acik.s = simdi;
    }
  }

  // Ekranın her saniye soracağı bilgi.
  anlik(simdi) {
    const c = { durum: this.durum, seri: 0, disarida: 0, kayip: false, kalan: 0 };
    if (this.durum === DURUM.MASADA) {
      const yokluk = simdi - this.sonGorulme;
      c.kayip = yokluk >= KAYIP_GORUNME;
      c.seri = (c.kayip ? this.sonGorulme : simdi) - this.acik.b;
      c.kalan = Math.max(0, this.tolerans - yokluk);
    } else if (this.durum === DURUM.DISARIDA) {
      c.disarida = simdi - this.acik.b;
    }
    return c;
  }

  // Kapanan dilimler + şu an süren dilim.
  hepsi(simdi) {
    if (!this.acik) return this.dilimler;
    let s = this.acik.s;
    if (this.durum === DURUM.MASADA) {
      s = simdi - this.sonGorulme >= KAYIP_GORUNME ? this.sonGorulme : simdi;
    } else if (this.durum === DURUM.DISARIDA && simdi - this.sonIsle <= KOR_ESIK) {
      s = simdi;
    }
    return [...this.dilimler, { ...this.acik, s: Math.max(s, this.acik.b) }];
  }

  #korAralik(simdi, bosluk) {
    const bitis = this.durum === DURUM.MASADA ? this.sonGorulme : this.sonIsle;
    if (this.acik) this.#dilimiYaz(bitis);
    this.durum = DURUM.ARANIYOR;
    this.arayisBasi = simdi;
    this.aday = null;
    this.bildir('bosluk', { sure: bosluk });
  }

  #masayaGec(b, simdi, disarida) {
    this.#ac('m', b, simdi);
    this.durum = DURUM.MASADA;
    this.sonGorulme = simdi;
    this.bildir(disarida === null ? 'oturdu' : 'dondu', { disarida: disarida || 0 });
  }

  #ac(t, b, s) {
    // Kısa bir ara (duraklatma, sayfa yenileme) aynı oturuşu bölmesin.
    const son = this.dilimler[this.dilimler.length - 1];
    if (this.birlesebilir && son && son.t === t && b >= son.s && b - son.s <= this.tolerans) {
      this.dilimler.pop();
      this.acik = { t, b: son.b, s };
    } else {
      this.acik = { t, b, s };
    }
    this.birlesebilir = true;
  }

  #dilimiYaz(bitis) {
    this.acik.s = bitis;
    if (this.acik.s - this.acik.b >= 1000) this.dilimler.push(this.acik);
    this.acik = null;
  }

  #kapat(simdi) {
    if (!this.acik) return;
    let bitis = simdi;
    if (this.durum === DURUM.MASADA && simdi - this.sonGorulme >= KAYIP_GORUNME) bitis = this.sonGorulme;
    if (this.durum === DURUM.DISARIDA && simdi - this.sonIsle > KOR_ESIK) bitis = this.sonIsle;
    this.#dilimiYaz(bitis);
  }
}

// ---- Gün hesapları ----

export function gunBasi(zaman) {
  const d = new Date(zaman);
  d.setHours(0, 0, 0, 0);
  return d.getTime();
}

export function gunEkle(gun, adet) {
  const d = new Date(gun);
  d.setDate(d.getDate() + adet);
  return d.getTime();
}

// Bir günün özeti. Gece yarısını aşan dilim iki güne bölünür.
export function gunOzeti(dilimler, gun) {
  const son = gunEkle(gun, 1);
  const o = { masada: 0, disarida: 0, enUzun: 0, oturus: 0, parcalar: [] };
  for (const d of dilimler) {
    const b = Math.max(d.b, gun);
    const s = Math.min(d.s, son);
    if (s <= b) continue;
    const sure = s - b;
    if (d.t === 'm') {
      o.masada += sure;
      o.oturus += 1;
      if (sure > o.enUzun) o.enUzun = sure;
    } else {
      o.disarida += sure;
    }
    o.parcalar.push({ t: d.t, b, s });
  }
  return o;
}

// uygulama.js: her şeyi birleştirir. Kamera -> süre hesabı -> ekran.

import { Takip, DURUM, gunBasi, gunEkle, gunOzeti } from './takip.js';
import { Kamera, HASSASIYET, UZAKLIK } from './kamera.js';
import { Sahne } from './agac.js';
import { Depo, csvYap, yedekYap, yedekBirlestir, indir } from './depo.js';
import { sec, ilerleme, DURAKLAR, durakMesaji, molaOnerisi } from './mesajlar.js';

const $ = (id) => document.getElementById(id);
const DK = 60_000;
const deneme = new URLSearchParams(location.search).has('deneme');

const depo = new Depo(deneme ? 'cinar-deneme' : 'cinar');
const { dilimler, acik, ayarlar } = depo.oku();
const kamera = new Kamera($('video'));
const sahne = new Sahne($('sahne'));
const takip = new Takip({ tolerans: ayarlar.tolerans * 1000, bildir: olay });
takip.yukle(dilimler, acik);

// ---- Saat. Deneme modunda hızlandırılabilir. ----
const denemeSaati = { simdi: Date.now(), hiz: 60, biriVar: true };
const saat = () => (deneme ? denemeSaati.simdi : Date.now());

// ---- Yazı biçimleri ----
const birim = (n, ad) => `${n}<span>${ad}</span>`;

function buyukSure(ms) {
  const sn = Math.floor(ms / 1000);
  const sa = Math.floor(sn / 3600);
  const dk = Math.floor((sn % 3600) / 60);
  const kalan = `<span class="sn">${birim(String(sn % 60).padStart(2, '0'), 'sn')}</span>`;
  return (sa ? birim(sa, 'sa') : '') + birim(dk, 'dk') + (sa ? '' : kalan);
}

function kisaSure(ms) {
  const dk = Math.floor(ms / DK);
  const sa = Math.floor(dk / 60);
  if (!sa) return `${dk} dk`;
  return dk % 60 ? `${sa} sa ${dk % 60} dk` : `${sa} sa`;
}

const saatYaz = (z) => new Date(z).toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });

// ---- Mesajlar ----
let mesajBitis = 0;
let mesajOnemi = 0;
let ekrandaki = '';

function soyle(metin, { onem = 1, sure = 45 } = {}) {
  const simdi = performance.now();
  if (onem < mesajOnemi && simdi < mesajBitis) return;
  mesajOnemi = onem;
  // Deneme modunda zaman hızlı aktığı için mesajlar da çabuk değişir.
  mesajBitis = simdi + (sure * 1000) / (deneme ? Math.min(denemeSaati.hiz, 12) : 1);
  mesajYaz(metin);
}

function mesajYaz(metin) {
  if (metin === ekrandaki) return;
  ekrandaki = metin;
  const el = $('mesaj');
  el.classList.add('degisiyor');
  setTimeout(() => {
    el.textContent = ekrandaki;
    el.classList.remove('degisiyor');
  }, el.textContent ? 420 : 0);
}

// Özel bir mesaj yokken duran sakin satır.
function durganMesaj(an, kalanDk) {
  if (an.durum === DURUM.MASADA) return `Ağacın tamamlanmasına ${kalanDk} dakika kaldı.`;
  if (an.durum === DURUM.DISARIDA) return 'Ağacın bekliyor. Kaldığın yerden büyüyecek.';
  if (an.durum === DURUM.ARANIYOR) return 'Masana otur. Seni görünce süre başlar.';
  if (an.durum === DURUM.DURAKLATILDI) return 'Hazır olunca Devam et’e dokun.';
  return 'Masana otur. Sen kaldıkça ağacın büyür.';
}

// ---- Süre hesabından gelen olaylar ----
const oturus = { durak: 0, molaDk: 0, sonSoz: 0, gunRekoru: false, rekor: false, rekorSiniri: 0, gunSiniri: 0 };
const mola = { uyarildi: false };

function olay(ad, veri) {
  if (ad === 'oturdu' || ad === 'dondu') {
    const simdi = saat();
    const seri = Math.floor(takip.anlik(simdi).seri / DK);
    const enUzunlar = takip.dilimler.filter((d) => d.t === 'm').map((d) => d.s - d.b);
    Object.assign(oturus, {
      durak: Math.max(0, ...DURAKLAR.filter((d) => d <= seri)),
      molaDk: ayarlar.molaOner && seri >= ayarlar.molaOner ? seri : 0,
      sonSoz: seri,
      gunRekoru: false,
      rekor: false,
      rekorSiniri: Math.max(10 * DK, ...enUzunlar),
      gunSiniri: Math.max(10 * DK, gunOzeti(takip.dilimler, gunBasi(simdi)).enUzun),
      ilkGun: enUzunlar.length === 0,
      gunIlk: !takip.dilimler.some((d) => d.t === 'm' && d.s > gunBasi(simdi)),
    });
    mola.uyarildi = false;
    if (ad === 'dondu') { soyle(sec('dondu'), { onem: 9, sure: 20 }); sahne.kutla(false); }
  }
  if (ad === 'basladi') soyle(sec('basladi'), { onem: 9, sure: 15 });
  if (ad === 'devam') soyle('Devam ediyoruz.', { onem: 9, sure: 8 });
  if (ad === 'ayrildi') { soyle(sec('ayrildi'), { onem: 9, sure: 60 }); mola.uyarildi = false; }
  if (ad === 'kisaDonus') soyle(sec('kisaDonus'), { onem: 9, sure: 8 });
  if (ad === 'bosluk') soyle(sec('bosluk'), { onem: 4, sure: 20 });
  if (ad === 'duraklatildi') soyle(sec('duraklatildi'), { onem: 9, sure: 8 });
  if (ad === 'durdu') soyle(sec('durdu'), { onem: 9, sure: 30 });
  kaydet();
}

let agacSayisi = null;
let agacGunu = 0;

function anlariKutla(an, simdi, bugun) {
  // Gün ve hedef değişince ağaç sayısı sessizce ayarlanır.
  if (agacSayisi === null || agacGunu !== bugun.gun) { agacSayisi = bugun.agac; agacGunu = bugun.gun; }
  if (bugun.agac > agacSayisi && takip.durum === DURUM.MASADA) {
    sahne.koruyaGonder(gunNo(bugun.gun) + bugun.agac - 1, bugun.agac - 1);
    sahne.kutla(true);
    soyle(sec('agac'), { onem: 5, sure: 40 });
  }
  agacSayisi = bugun.agac;

  if (an.durum === DURUM.MASADA && !an.kayip) {
    const dk = Math.floor(an.seri / DK);
    if (!oturus.rekor && !oturus.ilkGun && an.seri > oturus.rekorSiniri) {
      oturus.rekor = true; oturus.gunRekoru = true;
      soyle(sec('rekor'), { onem: 4, sure: 40 });
      sahne.kutla(false);
    } else if (!oturus.gunRekoru && !oturus.gunIlk && an.seri > oturus.gunSiniri) {
      oturus.gunRekoru = true;
      soyle(sec('gunRekoru'), { onem: 4, sure: 40 });
    }
    const durak = DURAKLAR.filter((d) => d <= dk).pop() || 0;
    if (durak > oturus.durak) {
      oturus.durak = durak;
      oturus.sonSoz = dk;
      soyle(durakMesaji(durak), { onem: 3, sure: 40 });
      sahne.kutla(false);
    }
    if (ayarlar.molaOner && dk >= ayarlar.molaOner && (!oturus.molaDk || dk - oturus.molaDk >= 45)) {
      oturus.molaDk = dk;
      soyle(molaOnerisi(dk), { onem: 4, sure: 90 });
    }
    if (ayarlar.siklik && dk - oturus.sonSoz >= ayarlar.siklik) {
      oturus.sonSoz = dk;
      soyle(ilerleme(dk), { onem: 1, sure: 60 });
    }
  }

  if (an.durum === DURUM.DISARIDA) {
    if (!mola.uyarildi && an.disarida >= ayarlar.mola * DK) {
      mola.uyarildi = true;
      soyle(sec('molaBitti'), { onem: 8, sure: 120 });
    }
    if (ayarlar.kendiDur && an.disarida >= ayarlar.kendiDur * DK) {
      durdur();
      soyle(sec('kendiDurdu'), { onem: 9, sure: 3600 });
    }
  }
}

// ---- Ekran ----
const gunNo = (gun) => Math.round((gun - new Date(gun).getTimezoneOffset() * DK) / 86_400_000);
let kameraSorunu = '';
let hazirlik = '';
let sonBakis = null;
let sonSure = '';

function bugunHesapla(simdi) {
  const gun = gunBasi(simdi);
  const o = gunOzeti(takip.hepsi(simdi), gun);
  const hedef = ayarlar.hedef * DK;
  return { ...o, gun, agac: Math.floor(o.masada / hedef), oran: (o.masada % hedef) / hedef, kalanDk: Math.ceil((hedef - (o.masada % hedef)) / DK) };
}

function durumYazisi(an) {
  if (hazirlik) return hazirlik;
  if (kameraSorunu && an.durum !== DURUM.BOSTA) return kameraSorunu;
  if (an.durum === DURUM.MASADA) return an.kayip ? 'Seni arıyorum' : 'Aralıksız masadasın';
  if (an.durum === DURUM.DISARIDA) return an.disarida < ayarlar.mola * DK ? 'Moladasın' : 'Masadan uzaktasın';
  if (an.durum === DURUM.ARANIYOR) return 'Seni arıyorum';
  if (an.durum === DURUM.DURAKLATILDI) return 'Duraklatıldı';
  return 'Başlamaya hazır';
}

function ekraniYenile() {
  const simdi = saat();
  const an = takip.anlik(simdi);
  const bugun = bugunHesapla(simdi);
  anlariKutla(an, simdi, bugun);

  document.body.dataset.durum = an.durum;
  $('durum').textContent = durumYazisi(an);

  let html; let cumle = false;
  if (an.durum === DURUM.MASADA) html = buyukSure(an.seri);
  else if (an.durum === DURUM.DISARIDA) html = buyukSure(an.disarida);
  else if (bugun.masada >= DK) html = `Bugün ${kisaSure(bugun.masada)} masadaydın`;
  else html = 'Bugün bir ağaç büyütelim';
  if (an.durum !== DURUM.MASADA && an.durum !== DURUM.DISARIDA) cumle = true;
  if (html !== sonSure) {
    $('sure').innerHTML = html;
    $('sure').classList.toggle('cumle', cumle);
    sonSure = html;
  }

  if (an.kayip && an.kalan > 0 && !kameraSorunu) {
    const pay = ayarlar.tolerans < 60 ? `${ayarlar.tolerans} saniye` : `${ayarlar.tolerans / 60} dakika`;
    soyle(`Seni göremiyorum. ${pay} içinde dönersen süren bozulmaz.`, { onem: 9, sure: 2 });
  } else if (performance.now() > mesajBitis) {
    mesajOnemi = 0;
    mesajYaz(durganMesaj(an, bugun.kalanDk));
  }

  yaz('s-masada', kisaSure(bugun.masada));
  yaz('s-disarida', kisaSure(bugun.disarida));
  yaz('s-enuzun', kisaSure(bugun.enUzun));
  yaz('s-agac', `%${Math.floor(bugun.oran * 100)}`);
  $('s-agac').previousElementSibling.textContent = bugun.agac ? `${bugun.agac + 1}. ağaç` : 'Büyüyen ağaç';

  const calisiyor = an.durum !== DURUM.BOSTA;
  const durakli = an.durum === DURUM.DURAKLATILDI;
  $('dugme-basla').hidden = calisiyor && !durakli;
  $('dugme-basla').disabled = !!hazirlik;
  yaz('dugme-basla', hazirlik ? 'Hazırlanıyor' : durakli ? 'Devam et' : 'Başlat');
  $('dugme-duraklat').hidden = !calisiyor || durakli;
  $('dugme-durdur').hidden = !calisiyor;

  seritCiz(bugun, simdi);
  const d = new Date(simdi);
  sahne.durumVer({
    buyume: bugun.oran,
    koru: bugun.agac,
    seri: an.seri / DK,
    uyanik: an.durum === DURUM.MASADA,
    gun: gunNo(bugun.gun),
    saat: d.getHours() + d.getMinutes() / 60,
  });
  yerlesimiOlc();
}

function yaz(id, metin) {
  const el = $(id);
  if (el.textContent !== metin) el.textContent = metin;
}

let seritAnahtar = '';
function seritCiz(bugun, simdi) {
  const p = bugun.parcalar;
  const anahtar = `${p.length}/${Math.floor(simdi / 15_000)}`;
  if (anahtar === seritAnahtar) return;
  seritAnahtar = anahtar;
  const serit = $('serit');
  if (!p.length) {
    serit.replaceChildren();
    yaz('serit-aralik', 'Bugün');
    return;
  }
  const bas = p[0].b;
  const son = Math.max(simdi, bas + 30 * DK);
  const oran = (z) => ((z - bas) / (son - bas)) * 100;
  serit.replaceChildren(...p.map((d) => {
    const i = document.createElement('i');
    i.className = d.t;
    i.style.left = `${oran(d.b)}%`;
    i.style.width = `${oran(d.s) - oran(d.b)}%`;
    i.title = `${saatYaz(d.b)} – ${saatYaz(d.s)} ${d.t === 'm' ? 'masada' : 'dışarıda'}, ${kisaSure(d.s - d.b)}`;
    return i;
  }));
  serit.setAttribute('aria-label', `${saatYaz(bas)} ile şimdi arası. Masada ${kisaSure(bugun.masada)}, dışarıda ${kisaSure(bugun.disarida)}.`);
  yaz('serit-aralik', `Bugün ${saatYaz(bas)} – ${saatYaz(simdi)}`);
}

$('serit').addEventListener('click', (e) => { if (e.target.title) soyle(`${e.target.title}.`, { onem: 5, sure: 8 }); });

let olcuAnahtar = '';
const genisEkran = matchMedia('(min-width: 1000px), (min-width: 760px) and (max-height: 680px)');
function yerlesimiOlc() {
  const g = window.innerWidth;
  const y = window.innerHeight;
  const zemin = Math.round($('toprak').getBoundingClientRect().top);
  const genis = genisEkran.matches;
  const alt = Math.round($('mesaj').getBoundingClientRect().bottom);
  const tavan = genis ? 30 : Math.min(alt + 10, zemin - 120);
  const anahtar = [g, y, zemin, tavan, devicePixelRatio].join();
  if (anahtar === olcuAnahtar) return;
  olcuAnahtar = anahtar;
  sahne.olcule(g, y, zemin, tavan, genis ? 0.63 : 0.5);
}
addEventListener('resize', yerlesimiOlc);
document.querySelector('main').addEventListener('scroll', yerlesimiOlc, { passive: true });

// ---- Kamera döngüsü ----
let bakisZamanlayici = 0;
let kareyok = 0;
let karanlikSoz = -Infinity;
let yenidenDeneme = 0;

async function bakisDongusu() {
  clearTimeout(bakisZamanlayici);
  if (takip.durum === DURUM.BOSTA || takip.durum === DURUM.DURAKLATILDI) return;

  // Zaten oturan biri başını eğince puan düşer. Bu yüzden oturanı görmek için daha düşük puan yeter.
  const esik = HASSASIYET[ayarlar.hassasiyet] * (takip.durum === DURUM.MASADA ? 0.7 : 1);
  const s = kamera.bak({ enAzPuan: esik, enAzAlan: UZAKLIK[ayarlar.uzaklik] });
  if (s) {
    kareyok = 0;
    kameraSorunu = '';
    sonBakis = s;
    takip.isle(saat(), s.gorunuyor);
    if (s.isik < 22 && !s.gorunuyor && performance.now() - karanlikSoz > 10 * DK) {
      karanlikSoz = performance.now();
      soyle(sec('karanlik'), { onem: 4, sure: 20 });
    }
  } else {
    kareyok += 1;
    if (kareyok > 8) {
      kameraSorunu = 'Kamera görüntüsü gelmiyor';
      soyle('Bu sürede sayım durur. Kamerayı başka bir uygulama kullanıyor olabilir.', { onem: 3, sure: 5 });
      // Android kamerayı geri aldıysa ekrana dönünce yeniden açılır.
      if (document.visibilityState === 'visible' && performance.now() - yenidenDeneme > 10_000) {
        yenidenDeneme = performance.now();
        kamera.ac(ayarlar.yon).then(goruntuyuAyarla).catch(() => {});
      }
    }
  }
  onizlemeyiYenile();

  // Kişi rahatça oturuyorsa daha seyrek bakılır. Pil ve ısı için iyidir.
  const an = takip.anlik(saat());
  const rahat = an.durum === DURUM.MASADA && s?.gorunuyor && !ayarlar.onizleme;
  bakisZamanlayici = setTimeout(bakisDongusu, rahat ? 2000 : 1000);
}

function goruntuyuAyarla() {
  const v = $('video');
  $('goruntu').classList.toggle('ayna', ayarlar.yon === 'user');
  if (v.videoWidth) $('goruntu').style.aspectRatio = `${v.videoWidth} / ${v.videoHeight}`;
}
$('video').addEventListener('resize', goruntuyuAyarla);

function onizlemeyiYenile() {
  const acikMi = ayarlar.onizleme && kamera.canli && !deneme;
  $('onizleme').dataset.acik = acikMi;
  $('dugme-onizleme').setAttribute('aria-pressed', String(ayarlar.onizleme));
  if (!acikMi) return;
  const kutu = $('kutu');
  const k = sonBakis?.kutu;
  kutu.hidden = !k;
  if (k) {
    const x = ayarlar.yon === 'user' ? 1 - k.x - k.en : k.x;
    kutu.style.cssText = `left:${x * 100}%;top:${k.y * 100}%;width:${k.en * 100}%;height:${k.boy * 100}%`;
    kutu.classList.toggle('zayif', !sonBakis.gorunuyor);
  }
  yaz('onizleme-yazi', sonBakis?.gorunuyor ? `Görüyorum, %${Math.round(sonBakis.puan * 100)}` : 'Kimse yok');
}

// ---- Başlat, duraklat, durdur ----
const HATALAR = {
  NotAllowedError: 'Kamera izni kapalı. Adres çubuğundaki simgeden kameraya izin ver. Sonra Başlat’a dokun.',
  NotFoundError: 'Bu cihazda kamera bulunamadı.',
  NotReadableError: 'Kamerayı başka bir uygulama kullanıyor. Onu kapat, sonra Başlat’a dokun.',
  GuvenliBaglamHatasi: 'Tarayıcı kamerayı yalnızca https veya localhost adresinde açar. OKUBENI dosyasındaki adımlara bak.',
};

async function basla() {
  if (hazirlik) return;
  const devam = takip.durum === DURUM.DURAKLATILDI;
  if (!deneme) {
    try {
      hazirlik = 'Kamera açılıyor';
      ekraniYenile();
      await kamera.ac(ayarlar.yon);
      goruntuyuAyarla();
    } catch (hata) {
      hazirlik = '';
      kamera.kapat();
      soyle(HATALAR[hata.name] || 'Kamera açılamadı. Sayfayı yenileyip tekrar dene.', { onem: 9, sure: 60 });
      ekraniYenile();
      return;
    }
    try {
      if (!kamera.bulucu) {
        hazirlik = 'Yapay zekâ hazırlanıyor';
        soyle('İlk açılışta biraz sürer. Sonra hızlanır.', { onem: 9, sure: 90 });
        ekraniYenile();
        await servisHazir();
        await kamera.modelYukle();
        mesajOnemi = 0;
        cevrimdisiBak();
      }
    } catch (hata) {
      console.error(hata);
      hazirlik = '';
      kamera.kapat();
      soyle('Yapay zekâ indirilemedi. İnternetini kontrol et. Sonra Başlat’a dokun.', { onem: 9, sure: 60 });
      ekraniYenile();
      return;
    }
  }
  hazirlik = '';
  kameraSorunu = '';
  kareyok = 0;
  sonBakis = null;
  if (devam) takip.devam(saat()); else takip.basla(saat());
  ekranKilidi(true);
  if (!deneme) bakisDongusu();
  ekraniYenile();
}

function duraklat() {
  takip.duraklat(saat());
  birak();
}

function durdur() {
  takip.durdur(saat());
  birak();
}

function birak() {
  clearTimeout(bakisZamanlayici);
  kamera.kapat();
  sonBakis = null;
  kameraSorunu = '';
  ekranKilidi(false);
  onizlemeyiYenile();
  kaydet();
  ekraniYenile();
}

$('dugme-basla').addEventListener('click', basla);
$('dugme-duraklat').addEventListener('click', duraklat);
$('dugme-durdur').addEventListener('click', durdur);
$('dugme-onizleme').addEventListener('click', () => {
  ayarlar.onizleme = !ayarlar.onizleme;
  onizlemeyiYenile();
  kaydet();
});

// ---- Ekranın kapanmaması ----
let kilit = null;
let kilitIstendi = false;
async function ekranKilidi(ac) {
  kilitIstendi = ac;
  if (!ac) { kilit?.release().catch(() => {}); kilit = null; return; }
  if (kilit && !kilit.released) return;
  try { kilit = await navigator.wakeLock?.request('screen'); } catch { /* pil tasarrufu izin vermeyebilir */ }
}

document.addEventListener('visibilitychange', () => {
  kaydet();
  if (document.visibilityState === 'visible' && kilitIstendi) { ekranKilidi(true); ekraniYenile(); }
});
addEventListener('pagehide', kaydet);

// ---- Kayıt ----
function kaydet() {
  if (!takip.dilimler) return;
  const tamam = depo.yaz(takip.dilimler, takip.acik, ayarlar);
  if (!tamam) yaz('kayit-sonuc', 'Kayıt yapılamadı. Tarayıcının depolama izni kapalı ya da alan dolu olabilir.');
}
setInterval(() => { if (takip.acik) kaydet(); }, 10_000);
navigator.storage?.persist?.().catch(() => {});

// ---- Pencereler ----
for (const d of document.querySelectorAll('dialog')) {
  d.querySelector('.kapat').addEventListener('click', () => d.close());
  d.addEventListener('click', (e) => { if (e.target === d) d.close(); });
}
$('dugme-gecmis').addEventListener('click', () => { gecmisiDoldur(); $('gecmis').showModal(); });
$('dugme-ayarlar').addEventListener('click', () => { ayarlariDoldur(); cevrimdisiBak(); $('ayarlar').showModal(); });

function gecmisiDoldur() {
  const simdi = saat();
  const hepsi = takip.hepsi(simdi);
  const bugun = gunBasi(simdi);
  const gunler = [];
  for (let i = 6; i >= 0; i -= 1) {
    const gun = gunEkle(bugun, -i);
    gunler.push({ gun, ...gunOzeti(hepsi, gun) });
  }
  const uzunAd = (g) => (g === bugun ? 'Bugün' : new Date(g).toLocaleDateString('tr-TR', { weekday: 'long', day: 'numeric', month: 'long' }));
  const kisaAd = (g) => (g === bugun ? 'Bugün' : new Date(g).toLocaleDateString('tr-TR', { weekday: 'short' }));

  const G = 420; const Y = 190; const ust = 26; const taban = Y - 26; const sol = 34;
  const enCok = Math.max(...gunler.map((g) => g.masada)) / 3_600_000;
  const tavanSaat = enCok <= 1 ? 1 : enCok <= 2 ? 2 : enCok <= 4 ? 4 : enCok <= 8 ? 8 : enCok <= 12 ? 12 : 24;
  const yy = (sa) => taban - (sa / tavanSaat) * (taban - ust);
  const adim = (G - sol) / 7;
  const enBuyuk = gunler.reduce((a, g, i) => (g.masada > gunler[a].masada ? i : a), 0);
  let svg = `<svg viewBox="0 0 ${G} ${Y}" role="group" aria-labelledby="grafik-baslik">`;
  for (const s of [tavanSaat / 2, tavanSaat]) {
    svg += `<line class="cizgi" x1="${sol}" x2="${G}" y1="${yy(s)}" y2="${yy(s)}"/><text x="${sol - 8}" y="${yy(s) + 5}" text-anchor="end">${s === 0.5 ? '½' : s} sa</text>`;
  }
  gunler.forEach((g, i) => {
    const x = sol + adim * i + adim / 2;
    const h = Math.max(0, taban - yy(g.masada / 3_600_000));
    const r = Math.min(4, h);
    svg += `<g role="button" tabindex="0" data-i="${i}" aria-label="${uzunAd(g.gun)}, masada ${kisaSure(g.masada)}">
      <rect class="alan" x="${x - adim / 2 + 2}" y="4" width="${adim - 4}" height="${Y - 4}" rx="6" fill="transparent"/>`;
    if (h > 0.5) svg += `<path class="sutun" d="M${x - 12} ${taban}v${-(h - r)}q0 ${-r} ${r} ${-r}h${24 - 2 * r}q${r} 0 ${r} ${r}v${h - r}z"/>`;
    if (g.masada >= DK && (i === enBuyuk || i === 6)) svg += `<text class="deger" x="${x}" y="${taban - h - 7}" text-anchor="middle">${kisaSure(g.masada)}</text>`;
    svg += `<text x="${x}" y="${Y - 7}" text-anchor="middle">${kisaAd(g.gun)}</text></g>`;
  });
  svg += `<line class="taban" x1="${sol}" x2="${G}" y1="${taban}" y2="${taban}"/></svg>`;
  $('grafik').innerHTML = svg;

  const goster = (el) => {
    const g = gunler[+el.dataset.i];
    for (const o of $('grafik').querySelectorAll('g')) o.classList.toggle('secili', o === el);
    yaz('grafik-ipucu', g.masada || g.disarida
      ? `${uzunAd(g.gun)}: ${kisaSure(g.masada)} masada, ${g.oturus} oturuş.`
      : `${uzunAd(g.gun)}: kayıt yok.`);
  };
  for (const el of $('grafik').querySelectorAll('g')) {
    el.addEventListener('click', () => goster(el));
    el.addEventListener('pointerenter', (e) => { if (e.pointerType === 'mouse') goster(el); });
    el.addEventListener('focus', () => goster(el));
  }
  yaz('grafik-ipucu', 'Ayrıntı için bir güne dokun.');

  $('gecmis-satirlar').replaceChildren(...[...gunler].reverse().map((g) => {
    const tr = document.createElement('tr');
    const ad = g.gun === bugun ? 'Bugün' : new Date(g.gun).toLocaleDateString('tr-TR', { weekday: 'short', day: 'numeric', month: 'short' });
    for (const [i, m] of [ad, kisaSure(g.masada), kisaSure(g.disarida), kisaSure(g.enUzun)].entries()) {
      const h = document.createElement(i ? 'td' : 'th');
      if (!i) h.scope = 'row';
      h.textContent = m;
      tr.append(h);
    }
    return tr;
  }));
  const toplam = hepsi.reduce((a, d) => a + (d.t === 'm' ? d.s - d.b : 0), 0);
  yaz('gecmis-toplam', toplam >= DK ? `Başından beri masada geçen süre: ${kisaSure(toplam)}.` : 'Henüz kayıt yok. Başlat’a dokununca burası dolar.');
}

$('dugme-csv').addEventListener('click', () => {
  indir('cinar-kayitlar.csv', csvYap(takip.hepsi(saat())), 'text/csv;charset=utf-8');
});

// ---- Ayarlar ----
const form = $('ayar-formu');

function ayarlariDoldur() {
  for (const el of form.elements) {
    if (!el.name) continue;
    if (el.type === 'checkbox') el.checked = ayarlar[el.name];
    else el.value = String(ayarlar[el.name]);
  }
  silmeAdimi = 0;
  $('dugme-sil').classList.remove('emin');
  yaz('dugme-sil', 'Tüm kayıtları sil');
  yaz('kayit-sonuc', '');
}

form.addEventListener('submit', (e) => e.preventDefault());
form.addEventListener('change', async (e) => {
  const el = e.target;
  if (!(el.name in ayarlar)) return;
  if (el.type === 'checkbox') ayarlar[el.name] = el.checked;
  else ayarlar[el.name] = typeof ayarlar[el.name] === 'number' ? Number(el.value) : el.value;
  takip.tolerans = ayarlar.tolerans * 1000;
  sahne.sakin = ayarlar.sakin;
  if (el.name === 'hedef') agacSayisi = null;
  if (el.name === 'yon' && kamera.canli) {
    try { await kamera.ac(ayarlar.yon); goruntuyuAyarla(); } catch { yaz('kayit-sonuc', 'Bu kamera açılamadı.'); }
  }
  kaydet();
  ekraniYenile();
});

$('dugme-yedek').addEventListener('click', () => {
  indir('cinar-yedek.json', yedekYap(takip.hepsi(saat()), ayarlar), 'application/json');
  yaz('kayit-sonuc', 'Yedek indirildi.');
});
$('dugme-yukle').addEventListener('click', () => $('yedek-dosya').click());
$('yedek-dosya').addEventListener('change', async (e) => {
  const dosya = e.target.files[0];
  e.target.value = '';
  if (!dosya) return;
  if (takip.durum !== DURUM.BOSTA) { yaz('kayit-sonuc', 'Önce Durdur’a dokun. Sonra yedeği yükle.'); return; }
  try {
    const v = yedekBirlestir(await dosya.text(), takip.dilimler);
    takip.dilimler = v.dilimler;
    Object.assign(ayarlar, v.ayarlar);
    takip.tolerans = ayarlar.tolerans * 1000;
    sahne.sakin = ayarlar.sakin;
    agacSayisi = null;
    kaydet();
    ayarlariDoldur();
    ekraniYenile();
    yaz('kayit-sonuc', 'Yedek yüklendi.');
  } catch {
    yaz('kayit-sonuc', 'Bu dosya bir Çınar yedeği değil. Adı cinar-yedek.json olan dosyayı seç.');
  }
});

let silmeAdimi = 0;
$('dugme-sil').addEventListener('click', () => {
  if (takip.durum !== DURUM.BOSTA) { yaz('kayit-sonuc', 'Önce Durdur’a dokun. Sonra sil.'); return; }
  if (!silmeAdimi) {
    silmeAdimi = 1;
    $('dugme-sil').classList.add('emin');
    yaz('dugme-sil', 'Emin misin? Silmek için tekrar dokun');
    yaz('kayit-sonuc', 'Bu işlem geri alınamaz.');
    return;
  }
  takip.dilimler = [];
  agacSayisi = null;
  kaydet();
  ayarlariDoldur();
  ekraniYenile();
  yaz('kayit-sonuc', 'Tüm kayıtlar silindi.');
});

// ---- İnternetsiz çalışma ----
async function servisHazir() {
  if (!('serviceWorker' in navigator)) return;
  const bekle = (ms) => new Promise((r) => { setTimeout(r, ms); });
  await Promise.race([navigator.serviceWorker.ready, bekle(4000)]).catch(() => {});
  if (!navigator.serviceWorker.controller) {
    await Promise.race([new Promise((r) => { navigator.serviceWorker.addEventListener('controllerchange', r, { once: true }); }), bekle(3000)]);
  }
}

async function cevrimdisiBak() {
  try {
    const depoAdi = (await caches.keys()).find((k) => k.startsWith('cinar-dis'));
    const adlar = depoAdi ? (await (await caches.open(depoAdi)).keys()).map((r) => r.url) : [];
    const tamam = ['.mjs', '.wasm', '.tflite'].every((uz) => adlar.some((a) => a.includes(uz)));
    yaz('cevrimdisi', tamam ? 'İnternetsiz çalışmaya hazır.' : 'İnternetsiz çalışma: ilk başlatmadan sonra hazır olur.');
  } catch { /* önbellek kapalı olabilir */ }
}

if ('serviceWorker' in navigator && window.isSecureContext && !deneme) {
  navigator.serviceWorker.register('sw.js').catch((h) => console.warn('servis', h));
}

// ---- Deneme modu ----
if (deneme) {
  document.body.classList.add('denemede');
  $('deneme').hidden = false;
  $('dugme-onizleme').hidden = true;
  let gercek = Date.now();
  setInterval(() => {
    const hedef = denemeSaati.simdi + (Date.now() - gercek) * denemeSaati.hiz;
    gercek = Date.now();
    while (denemeSaati.simdi < hedef) {
      denemeSaati.simdi = Math.min(hedef, denemeSaati.simdi + 1000);
      takip.isle(denemeSaati.simdi, denemeSaati.biriVar);
    }
  }, 100);
  $('deneme-kisi').addEventListener('click', (e) => {
    denemeSaati.biriVar = !denemeSaati.biriVar;
    e.currentTarget.textContent = denemeSaati.biriVar ? 'Masada biri var' : 'Masa boş';
    e.currentTarget.setAttribute('aria-pressed', String(denemeSaati.biriVar));
  });
  $('deneme-hiz').addEventListener('change', (e) => { denemeSaati.hiz = Number(e.target.value); });
}

// ---- Çizim döngüsü ----
let sonCizim = 0;
function cizimDongusu(z) {
  requestAnimationFrame(cizimDongusu);
  const aralik = ayarlar.sakin ? 500 : 45;
  if (z - sonCizim < aralik) return;
  sonCizim = z;
  sahne.ciz(z);
}

sahne.sakin = ayarlar.sakin;
ekraniYenile();
document.fonts?.ready.then(yerlesimiOlc);
setInterval(ekraniYenile, 500);
requestAnimationFrame(cizimDongusu);

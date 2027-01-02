// uygulama.js: ölçümü yapan Kotlin çekirdeğinden durumu okur, ekrana çizer, dokunuşları komuta çevirir.

const $ = (id) => document.getElementById(id);
const oku = (ad, ...d) => JSON.parse(Cinar[ad](...d));
const komut = (ad, deger = 0) => { Cinar.komut(ad, deger); setTimeout(yenile, 60); setTimeout(yenile, 400); };

/** Köprünün eski sürümünde olmayan işlevin bölümü görünmez. */
const kopruVar = (ad) => typeof Cinar[ad] === 'function';

let ayarlar = oku('ayarlar');
let d = null;
let yerelKart = null;
const sahne = new Sahne($('sahne'));
sahne.sakin = ayarlar.sakin;

function yaz(id, metin) {
  const el = $(id);
  if (el.textContent !== metin) el.textContent = metin;
}

const saatYaz = (z) => new Date(z).toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
const birim = (n, ad) => `${n}<span>${ad}</span>`;

function buyukSure(ms) {
  const sn = Math.floor(ms / 1000);
  const sa = Math.floor(sn / 3600);
  const dk = Math.floor((sn % 3600) / 60);
  const saniye = `<span class="sn">${birim(String(sn % 60).padStart(2, '0'), 'sn')}</span>`;
  return (sa ? birim(sa, 'sa') : '') + birim(dk, 'dk') + (sa ? '' : saniye);
}

// ---- Üst bölüm ----

function durumYazisi() {
  if (d.hazirlik) return 'Hazırlanıyor';
  if (d.sorun || d.depo) return d.sorun || d.depo;
  if (d.mola > 0) return 'Mola';
  if (d.durum === 'masada') return d.kayip ? 'Masada, görünmüyorsun' : 'Masada';
  if (d.durum === 'disarida') return 'Dışarıda';
  if (d.durum === 'araniyor') return 'Aranıyor';
  if (d.durum === 'duraklatildi') return 'Ara';
  return 'Bugün masada';
}

let sonSure = '';
let sonMesaj = null;

function ustCiz() {
  yaz('durum', durumYazisi());
  yaz('is-ad', d.is);
  const ms = d.mola > 0 ? d.mola + 999 : d.durum === 'masada' ? d.seri : d.durum === 'disarida' ? d.disarida : d.durum === 'duraklatildi' ? d.ara : d.durum === 'araniyor' ? 0 : d.bugun.masada;
  const html = buyukSure(ms);
  if (html !== sonSure) { $('sure').innerHTML = html; sonSure = html; }
  if (d.mesaj !== sonMesaj) {
    if (d.mesaj && sonMesaj !== null) sahne.kutla(false);
    sonMesaj = d.mesaj;
    const el = $('mesaj');
    el.classList.add('degisiyor');
    setTimeout(() => { el.textContent = sonMesaj; el.classList.remove('degisiyor'); }, el.textContent ? 420 : 0);
  }
}

/** Öğrenme satırının adı. İkinci alan öğrenilirken adı da yazılır. */
const ogrenmeAdi = (k) => (k.tur === 'ekle' ? `${k.hedef} öğreniliyor` : 'Öğreniyor');
const ogrenmeSuresi = (k) => `${Math.floor(k.ogrenme * ayarlar.ogrenme)}/${ayarlar.ogrenme} dk`;

const ILERI_AD = { bekliyor: 'Konum tanınıyor', calisma: 'Odaklan', konum: 'Konum optimizasyonu', hazir: 'Dağılma bölümüne hazırlan', etiket: 'İleri eğitim, etiketleme', kotu: 'Dağıl', hesap: 'İleri eğitim hesaplanıyor' };

/** Aynı satır hem ana ekranda hem derin çalışmada durur. */
function odakCiz() {
  const k = d.dikkat;
  const gizli = k.evre === 'kapali' || d.mola > 0 || d.durum !== 'masada';
  const yuzYok = k.evre === 'olcemiyor' || ((k.evre === 'ogreniyor' || k.evre === 'taniyor') && k.yuz < 0.3 && d.seri > 60_000);
  let ad = 'Odak'; let deger = '–'; let dolu = 0;
  const ileri = d.ileri && (d.ileri.hazirlik ? 'Hazırlan' : ILERI_AD[d.ileri.asama]);
  if (yuzYok) { ad = 'Yüz görünmüyor'; deger = ''; }
  if (ileri) {
    const [gecen, hedef] = d.ileri.asama === 'calisma' ? [d.ileri.sure, d.ileri.hedef] : d.ileri.asama === 'kotu' ? [d.ileri.kotu, d.ileri.kotuHedef] : [0, 0];
    // Dağılırken yüz kaçabilir, talimat yerinde kalır.
    if (!yuzYok || d.ileri.asama === 'kotu') ad = ileri;
    deger = hedef ? `${Math.floor(gecen / DK)}/${hedef / DK} dk` : '';
    dolu = hedef ? Math.min(1, gecen / hedef) : 1;
  } else if (k.ogretim) {
    if (!yuzYok) ad = k.ogretim.kotu ? 'Dağılma örneği' : 'Eğitim';
    deger = ogretimSuresi(k.ogretim);
    dolu = k.ogretim.kotu ? 1 : k.tanima / 100;
  } else if (k.foto) {
    ad = 'Fotoğraflı eğitim'; deger = '';
  } else if (k.evre === 'taniyor') {
    if (!yuzYok) { ad = 'Konum tanınıyor'; deger = ''; }
  } else if (k.evre === 'ogreniyor') {
    if (!yuzYok) ad = ogrenmeAdi(k);
    dolu = k.ogrenme;
    deger = ogrenmeSuresi(k);
  } else if (k.egitim) {
    ad = SENARYO[k.egitim];
    deger = `${Math.floor(k.egitimOran * EGITIM_SN)}/${EGITIM_SN} sn`;
    dolu = k.egitimOran;
  } else if (k.evre === 'olcuyor' && k.puan >= 0) {
    deger = String(k.puan);
    dolu = k.puan / 100;
  }
  for (const on of ['', 'v-']) {
    const el = $(`${on}odak`);
    el.hidden = gizli;
    if (gizli) continue;
    yaz(`${on}odak-ad`, ad);
    yaz(`${on}odak-deger`, deger);
    $(`${on}odak-dolu`).style.width = `${Math.round(dolu * 100)}%`;
    el.classList.toggle('ogreniyor', k.evre === 'ogreniyor' || k.evre === 'taniyor' || !!k.egitim || !!k.ogretim || k.foto || !!ileri);
    el.classList.toggle('dagildi', k.evre === 'olcuyor' && !k.egitim && k.puan >= 0 && !k.odakta);
  }
}

// ---- Uyarı ve değerlendirme kartı ----

let kartAnahtar = '';
let konumSoruldu = false;

function kartCiz() {
  let k = null;
  if (d.ileri?.davranis) {
    const g = d.ileri.davranis;
    k = {
      anahtar: `davranis${g.satir}`, baslik: 'Burada ne yapıyordun?', metin: '', serit: g.satir, kapat: () => komut('ileriYanit', -1), esit: true,
      dugmeler: davranislar().map(([no, ad]) => [ad, () => komut('ileriYanit', no)]),
    };
  } else if (d.ileri?.soru) {
    const no = d.ileri.soru;
    k = {
      anahtar: `ileri${no}`, baslik: 'Bu anda çalışıyor muydun?', metin: '', resim: () => Cinar.ileriResim(no), kapat: () => komut('ileriYanit', -1), esit: true,
      dugmeler: [['Odak', () => komut('ileriYanit', 0)], ['Dağılma', () => komut('ileriYanit', 1)]],
    };
  } else if (d.uyari) {
    const u = d.uyari;
    const nokta = (m) => (m && !/[.!?]$/.test(m) ? `${m}.` : m);
    k = {
      anahtar: `u${u.z}`, baslik: u.baslik, metin: [u.metin, u.oneri].filter(Boolean).map(nokta).join(' '), kapat: () => komut('yanit', 2),
      esit: u.tur === 'soru' || u.tur === 'sure' || u.tur === 'yer' || !!d.derin,
      dugmeler: {
        dikkat: [...(d.derin ? [] : [['Mola ver', () => komut('mola')]]), ['Dalmıştım', () => komut('yanit', 1)], ['Çalışıyordum', () => komut('yanit', 0)]],
        mola: [['Mola ver', () => komut('mola')], ['Sonra', () => komut('yanit', 2)]],
        soru: [['Odaktaydım', () => komut('yanit', 0)], ['Kısmen', () => komut('yanit', 3)], ['Dalmıştım', () => komut('yanit', 1)]],
        sure: [['Az önce', () => komut('yanit', 0)], ['5 dk', () => komut('yanit', 1)], ['15 dk', () => komut('yanit', 3)]],
        yer: [['Evet', () => komut('yanit', 0)], ['Hayır', () => komut('yanit', 1)]],
      }[u.tur],
    };
  } else if (d.derinSoru && !d.derin) {
    const q = d.derinSoru;
    const yanit = (n) => () => komut('derinYanit', n);
    k = {
      anahtar: `derin${q.z}`, baslik: 'Bu anda odakta mıydın?', metin: `${saatYaz(q.z)}, ${q.dk} dk önce`, kapat: yanit(-1), esit: true,
      dugmeler: [['Odaktaydım', yanit(0)], ['Kısmen', yanit(1)], ['Dalmıştım', yanit(2)]],
    };
  } else if (yerelKart) {
    k = yerelKart;
  } else if (d.dikkat.yeniKonum && !konumSoruldu && !d.derin && $('goz').hidden) {
    const kapat = () => { konumSoruldu = true; kartCiz(); };
    k = { anahtar: 'konum', baslik: 'Yeni konum', metin: '', kapat, dugmeler: [['Optimize et', () => { kapat(); gozAyari(true); }], ['Sonra', kapat]] };
  } else if (d.kesinti && !d.derin) {
    const b = d.kesinti;
    const kapat = () => komut('kesintiKapat');
    k = {
      anahtar: `s${b.z}`, baslik: `Ölçüm kesildi, ${saatYaz(b.z)}`, metin: b.neden, kapat, esit: !b.devam,
      dugmeler: [...(b.devam ? [['Devam et', () => komut('surdur')]] : []), ...(b.pil ? [['Pil kısıtlaması', () => komut('pilAyari')]] : []), ...(b.kayit ? [['Hata kaydını paylaş', () => komut('hataPaylas')]] : []), ['Kapat', kapat]],
    };
  } else if (d.derinBitti && !d.derin) {
    const b = d.derinBitti;
    const kapat = () => komut('derinOzetKapat');
    k = {
      anahtar: `b${b.b}`, baslik: `Derin çalışma: ${sureYaz(b.sure)}`, kapat,
      metin: [
        `Odak ${sureYaz(b.odak)}${b.enUzun >= DK ? `, en uzun ${sureYaz(b.enUzun)}` : ''}`, b.dagilma ? `Dağılma\u00a0${b.dagilma}` : '',
        b.ara >= DK ? `Masadan uzakta ${sureYaz(b.ara)}` : '', b.engel ? `Kapalı uygulama denemesi\u00a0${b.engel}` : '',
      ].filter(Boolean).map((m) => `${m}.`).join(' '),
      dugmeler: [['Tamam', kapat]],
    };
  } else if (d.degerlendirme && d.durum !== 'masada' && !d.derin) {
    const g = d.degerlendirme;
    k = {
      anahtar: `d${g.sure}`, baslik: 'Odağın nasıldı?', metin: `${sureYaz(g.sure)}, ölçülen puan ${g.puan}`, kapat: () => komut('degerlendir', -1), esit: true,
      dugmeler: [['Dağınık', () => komut('degerlendir', 0)], ['Orta', () => komut('degerlendir', 1)], ['İyi', () => komut('degerlendir', 2)]],
    };
  }
  if (!d.dikkat.yeniKonum) konumSoruldu = false;
  const anahtar = k ? k.anahtar : '';
  kartYeri(d.ileri?.davranis || d.ileri?.soru ? 'ileri' : '');
  if (anahtar === kartAnahtar) return;
  kartAnahtar = anahtar;
  $('kart').hidden = !k;
  document.body.classList.toggle('kartli', !!k);
  if (!k) return;
  yaz('kart-baslik', k.baslik);
  yaz('kart-metin', k.metin);
  $('kart-metin').hidden = !k.metin;
  $('kart-kapat').onclick = k.kapat;
  const resim = k.resim?.();
  $('kart-resim').hidden = !resim;
  if (resim) $('kart-resim').src = `data:image/jpeg;base64,${resim}`; else $('kart-resim').removeAttribute('src');
  $('kart-resim').classList.remove('acik');
  $('kart-resim').classList.toggle('ayna', ayarlar.yon === 'user');
  $('kart-serit').hidden = k.serit === undefined;
  $('kart-serit').replaceChildren(...(k.serit === undefined ? [] : anResimleri(k.serit)));
  $('kart-dugmeler').replaceChildren(...k.dugmeler.map(([ad, is], i) => dugme(ad, i || k.esit ? 'yan' : 'ana', is)));
}

/** İleri eğitimin sorusu, penceresi açıksa pencerenin içinde durur. */
function kartYeri(pencere) {
  const kart = $('kart');
  const yer = pencere && $(pencere).open ? $(pencere) : derinHali ? $('derin') : document.querySelector('.gok');
  if (kart.parentElement === yer) return;
  if (yer.tagName === 'DIALOG') yer.querySelector('header').after(kart); else yer.append(kart);
}

// Görüntüye dokununca büyür, yeniden dokununca küçülür.
document.addEventListener('click', (e) => { if (e.target.matches('.an-serit img, .kart-resim')) e.target.classList.toggle('acik'); });

function dugme(ad, sinif, is) {
  const b = document.createElement('button');
  b.type = 'button';
  b.className = sinif;
  b.textContent = ad;
  b.addEventListener('click', is);
  return b;
}

// ---- Alt bölüm ----

let dugmeAnahtar = '';

function dugmeleriCiz() {
  const anahtar = d.hazirlik ? 'hazirlik' : d.mola > 0 && d.durum !== 'duraklatildi' ? 'mola' : d.durum === 'bosta' || d.durum === 'duraklatildi' ? d.durum : 'calisiyor';
  if (anahtar === dugmeAnahtar) return;
  dugmeAnahtar = anahtar;
  const durdur = () => dugme('Durdur', 'yan', () => komut('durdur'));
  const derine = () => dugme('Derin çalışma', 'yan derin-dugme', derinKurAc);
  const liste = {
    hazirlik: () => [Object.assign(dugme('Hazırlanıyor', 'ana', () => {}), { disabled: true })],
    bosta: () => [dugme('Başlat', 'ana', () => { yerelKart = null; komut('basla'); }), derine()],
    duraklatildi: () => [dugme('Devam et', 'ana', () => komut('devam')), durdur()],
    mola: () => [dugme('Molayı bitir', 'ana', () => komut('molaBitir')), durdur()],
    calisiyor: () => [derine(), dugme('Mola', 'yan', () => komut('mola')), dugme('Ara ver', 'yan', () => komut('duraklat')), durdur()],
  };
  $('dugmeler').replaceChildren(...liste[anahtar]());
}

let seritAnahtar = '';
/** Çizelgenin iki ucundaki anlar. */
let seritUclari = null;

function seritCiz() {
  const p = d.bugun.parcalar;
  const o = d.bugun.odaklar;
  const anahtar = `${p.length}/${o.length}/${Math.floor(d.t / 15_000)}`;
  if (anahtar === seritAnahtar) return;
  seritAnahtar = anahtar;
  seritUclari = null;
  if (!p.length) {
    $('serit').replaceChildren();
    $('serit-odak').replaceChildren();
    yaz('serit-aralik', 'Bugün');
    return;
  }
  const bas = p[0][1];
  const son = Math.max(d.t, bas + 30 * DK);
  seritUclari = [bas, son];
  const cubuk = (tur, b, s, ad) => {
    const i = document.createElement('i');
    i.className = tur;
    i.style.left = `${(b - bas) / (son - bas) * 100}%`;
    i.style.width = `${(s - b) / (son - bas) * 100}%`;
    i.dataset.bilgi = `${saatYaz(b)} – ${saatYaz(s)} ${ad}, ${sureYaz(s - b)}`;
    return i;
  };
  $('serit').replaceChildren(...p.map(([t, b, s]) => cubuk(t, b, s, t === 'm' ? 'masada' : 'dışarıda')));
  $('serit-odak').replaceChildren(...o.filter(([, s]) => s > bas).map(([b, s]) => cubuk('o', Math.max(b, bas), s, 'odak')));
  const kalan = ayarlar.gunHedef * DK - d.bugun.masada;
  const aralik = `Bugün ${saatYaz(bas)} – ${saatYaz(d.t)}`;
  const hedefe = kalan > 0 ? `hedefe ${sureYaz(Math.ceil(kalan / DK) * DK)} kaldı` : 'hedef tamam';
  // Dar ekranda yalnızca hedef yazılır, renk anahtarı alta kaymaz.
  yaz('serit-aralik', !ayarlar.gunHedef ? aralik : innerWidth < 640 ? hedefe[0].toLocaleUpperCase('tr') + hedefe.slice(1) : `${aralik}, ${hedefe}`);
}

let agacSayisi = -1;
let agacGunu = 0;
const gunNo = (gun) => Math.round((gun - new Date(gun).getTimezoneOffset() * DK) / 86_400_000);

function altCiz() {
  const g = d.bugun;
  const hedef = d.hedef * DK;
  const agac = Math.floor(g.masada / hedef);
  const oran = (g.masada % hedef) / hedef;
  yaz('s-masada', sureYaz(g.masada));
  yaz('s-odak', sureYaz(g.odak));
  yaz('s-disarida', sureYaz(g.disarida));
  yaz('s-enuzun', sureYaz(g.enUzun));
  yaz('s-agac-ad', `${agac + 1}. ağaç`);
  yaz('s-agac', `%${Math.floor(oran * 100)}`);
  if (agacSayisi >= 0 && agacGunu === g.gun && agac === agacSayisi + 1 && d.durum === 'masada') {
    sahne.koruyaGonder(gunNo(g.gun) + agac - 1, agac - 1);
    sahne.kutla(true);
  }
  agacSayisi = agac;
  agacGunu = g.gun;
  const z = new Date(d.t);
  const dagildi = d.dikkat.evre === 'olcuyor' && d.dikkat.puan >= 0 && !d.dikkat.odakta;
  sahne.durumVer({
    buyume: oran, koru: agac, seri: d.seri / DK, gun: gunNo(g.gun),
    uyanik: d.durum === 'masada' && !(d.mola > 0) && !dagildi,
    saat: z.getHours() + z.getMinutes() / 60,
  });
}

// ---- Kamera görüntüsü ----

let kareIstegi = 0;

function onizlemeCiz() {
  const acik = ayarlar.onizleme && d.durum !== 'bosta' && d.durum !== 'duraklatildi';
  $('a-onizleme').setAttribute('aria-pressed', String(ayarlar.onizleme));
  $('onizleme').hidden = !acik;
  if (!acik) return;
  if (d.t - kareIstegi > 900) {
    kareIstegi = d.t;
    const b = Cinar.onizleme();
    if (b) $('resim').src = `data:image/jpeg;base64,${b}`;
  }
  const ayna = ayarlar.yon === 'user';
  document.querySelector('.goruntu').classList.toggle('ayna', ayna);
  const k = d.kutu;
  $('kutu').hidden = !k || !d.goruldu;
  if (k) {
    const x = ayna ? 1 - k[0] - k[2] : k[0];
    $('kutu').style.cssText = `left:${x * 100}%;top:${k[1] * 100}%;width:${k[2] * 100}%;height:${k[3] * 100}%`;
  }
}

// ---- Yerleşim ----

let olcuAnahtar = '';
const genisEkran = matchMedia('(min-width: 1000px), (min-width: 760px) and (max-height: 680px)');

function yerlesimiOlc() {
  const g = innerWidth;
  const y = innerHeight;
  const zemin = Math.round($('toprak').getBoundingClientRect().top);
  const genis = genisEkran.matches;
  // Odak satırı gizliyken de yeri ayrılır, ağaç zıplamaz.
  const alt = Math.round($('sure').getBoundingClientRect().bottom) + 104;
  const tavan = genis ? 30 : Math.min(alt, zemin - 120);
  const anahtar = [g, y, zemin, tavan, devicePixelRatio].join();
  if (anahtar === olcuAnahtar) return;
  olcuAnahtar = anahtar;
  sahne.olcule(g, y, zemin, tavan, genis ? 0.63 : 0.5);
}
addEventListener('resize', yerlesimiOlc);
document.querySelector('main').addEventListener('scroll', yerlesimiOlc, { passive: true });

// ---- Derin çalışma ----

const derinSahne = new DerinSahne($('derin-sahne'));
const HEDEFLER = [[60, '1 sa'], [90, '1 sa 30 dk'], [120, '2 sa'], [180, '3 sa'], [240, '4 sa'], [0, 'Süresiz']];
const ORTAMLAR = [['sessiz', 'Sessiz'], ['ugultu', 'Uğultu'], ['yagmur', 'Yağmur'], ['dere', 'Dere']];
const simgeler = new Map();
let derinHali = false;
let derinIlk = true;
let sonDerinSure = '';

function simgeYukle(img, paket) {
  if (!simgeler.has(paket)) simgeler.set(paket, Cinar.simge(paket));
  img.src = simgeler.get(paket);
}
function simge(paket) {
  const i = document.createElement('img');
  i.alt = '';
  simgeYukle(i, paket);
  return i;
}

/** Derin çalışmaya girerken ekran toprağın altına iner, bitince yüzeye çıkar. */
function derinGec(acik) {
  const el = $('derin');
  derinHali = acik;
  if (acik) {
    for (const p of document.querySelectorAll('dialog[open]')) p.close();
    el.classList.remove('cikiyor');
    // Uygulama yeniden açıldıysa iniş canlandırması yinelenmez.
    el.classList.toggle('hazir', derinIlk || ayarlar.sakin);
    el.hidden = false;
    kartYeri(false);
    $('v-uygulamalar').replaceChildren(...oku('derinHazirlik').secili.map(({ paket, ad }) => {
      const b = kutuOlustur('button', '', simge(paket), kutuOlustur('span', '', ad));
      b.type = 'button';
      b.addEventListener('click', () => Cinar.uygulamaAc(paket));
      return b;
    }));
    derinCiz();
    derinSahne.olcule(innerWidth, innerHeight);
    if (derinIlk) derinSahne.yerlestir();
  } else {
    kartYeri(false);
    if ($('ortam').open) $('ortam').close();
    const bitir = () => { if (!derinHali) { el.hidden = true; el.classList.remove('cikiyor'); } };
    if (ayarlar.sakin || derinIlk) bitir(); else { el.classList.remove('hazir'); el.classList.add('cikiyor'); setTimeout(bitir, 850); }
  }
  komut('derinGorunum');
}

function derinCiz() {
  const v = d.derin;
  if (!v) return;
  const yer = v.izinsiz ? 'Engelleme kapalı, izin eksik' : d.durum === 'bosta' && !d.sorun ? 'Hazırlanıyor' : durumYazisi();
  yaz('v-durum', d.is === 'Genel' ? yer : `${d.is}, ${yer.toLocaleLowerCase('tr')}`);
  const dk = Math.floor(v.sure / DK);
  const html = (dk >= 60 ? birim(Math.floor(dk / 60), 'sa') : '') + birim(dk % 60, 'dk');
  // Masadan kalkınca süre duraklar.
  $('v-sure').classList.toggle('duruyor', d.durum !== 'masada');
  if (html !== sonDerinSure) {
    $('v-sure').innerHTML = html;
    sonDerinSure = html;
    // Aynı pikseller saatlerce yanmasın diye yazılar dakikada bir hafifçe kayar.
    const a = dk % 8 * Math.PI / 4;
    $('derin').style.setProperty('--kay', `${Math.round(Math.cos(a) * 4)}px ${Math.round(Math.sin(a) * 4)}px`);
  }
  const kalan = v.hedef * DK - v.sure;
  yaz('v-hedef', !v.hedef ? '' : kalan > 0 ? `Hedef ${sureYaz(v.hedef * DK)}, kalan ${sureYaz(Math.ceil(kalan / DK) * DK)}` : `${sureYaz(v.hedef * DK)} hedef doldu`);
  $('v-hedef').hidden = !v.hedef;
  $('v-ses').setAttribute('aria-pressed', String(ayarlar.ortam !== 'sessiz'));
  const k = d.dikkat;
  const z = new Date(d.t);
  derinSahne.durumVer({
    sure: v.sure, hedef: v.hedef, puan: k.puan < 0 ? 60 : k.puan, saat: z.getHours() + z.getMinutes() / 60, tohum: Math.floor(v.basi / 1000) % 100_000,
    canli: d.durum === 'masada' && !d.kayip && !(k.evre === 'olcuyor' && k.puan >= 0 && !k.odakta),
  });
}

/** Düğme, süre dolana kadar basılı tutulunca çalışır. */
function basiliTut(b, sureVer, is) {
  const dolu = b.querySelector('i');
  let bas = 0; let kare = 0;
  const birak = () => {
    if (!bas) return;
    const kisa = performance.now() - bas < 500;
    bas = 0; cancelAnimationFrame(kare); dolu.style.transform = '';
    if (kisa) bilgi(`${Math.round(sureVer() / 1000)} sn basılı tut`);
  };
  const adim = (z) => {
    if (!bas) return;
    const o = (z - bas) / sureVer();
    if (o >= 1) { bas = 0; dolu.style.transform = ''; is(); return; }
    dolu.style.transform = `scaleX(${Math.max(0, o)})`;
    kare = requestAnimationFrame(adim);
  };
  const basla = () => { if (!bas) { bas = performance.now(); kare = requestAnimationFrame(adim); } };
  b.addEventListener('pointerdown', (e) => { if (e.isPrimary) { b.setPointerCapture(e.pointerId); basla(); } });
  for (const o of ['pointerup', 'pointercancel', 'lostpointercapture', 'blur']) b.addEventListener(o, birak);
  b.addEventListener('keydown', (e) => { if ((e.key === ' ' || e.key === 'Enter') && !e.repeat) { e.preventDefault(); basla(); } });
  b.addEventListener('keyup', birak);
  b.addEventListener('contextmenu', (e) => e.preventDefault());
}
basiliTut($('v-bitir'), () => (d.derin ? d.derin.basis : 1000), () => komut('derinBitir'));

/** Tek seçimlik düğmeler. */
function secenekler(el, liste, secili, sec) {
  el.replaceChildren(...liste.map(([deger, ad]) => {
    const b = dugme(ad, '', () => { for (const x of el.children) x.setAttribute('aria-pressed', String(x === b)); sec(deger); });
    b.setAttribute('aria-pressed', String(deger === secili));
    return b;
  }));
}

let dinlemeSonu = 0;
/** Seçilen ses birkaç saniye duyulur. Derin çalışma sürüyorsa zaten çalan ses değişir. */
function ortamDinle() {
  if (d.derin) return;
  Cinar.ortamDinle(ayarlar.ortam, ayarlar.ortamDuzeyi);
  clearTimeout(dinlemeSonu);
  dinlemeSonu = setTimeout(() => Cinar.ortamDinle('sessiz', 0), 6000);
}

function ortamCiz() {
  for (const el of document.querySelectorAll('[data-ortam]')) secenekler(el, ORTAMLAR, ayarlar.ortam, (v) => { ayarla('ortam', v); ortamCiz(); ortamDinle(); });
  for (const el of document.querySelectorAll('[data-ortam-duzeyi]')) {
    el.value = String(ayarlar.ortamDuzeyi);
    el.disabled = ayarlar.ortam === 'sessiz';
    el.parentElement.classList.toggle('kapali', el.disabled);
  }
}
for (const el of document.querySelectorAll('[data-ortam-duzeyi]')) el.addEventListener('change', () => { ayarla('ortamDuzeyi', Number(el.value)); ortamDinle(); });

let hedefSecimi = 120;

function derinKurCiz() {
  const h = oku('derinHazirlik');
  $('k-uygulamalar').hidden = !h.secili.length;
  $('k-uygulamalar').replaceChildren(...h.secili.map(({ paket, ad }) => Object.assign(simge(paket), { alt: ad })));
  yaz('k-sec', h.secili.length ? 'Uygulamaları değiştir' : 'Uygulama seç');
  const eksik = Object.entries(h.izinler).filter(([, v]) => !v).map(([a]) => a);
  for (const el of document.querySelectorAll('[data-gerekli]')) el.hidden = !eksik.includes(el.dataset.gerekli);
  $('k-pil').hidden = h.pil;
  $('k-gri').hidden = !eksik.length;
  $('k-izin-bolum').hidden = !eksik.length && h.pil;
  $('k-basla').disabled = !!eksik.length;
}

function derinKurAc() {
  hedefSecimi = ayarlar.derinHedef;
  secenekler($('k-hedef'), HEDEFLER, hedefSecimi, (v) => { hedefSecimi = v; });
  ortamCiz();
  derinKurCiz();
  $('derin-kur').showModal();
}

$('k-basla').addEventListener('click', () => {
  const m = Cinar.derinBasla(hedefSecimi);
  if (m) { bilgi(m); derinKurCiz(); return; }
  ayarlar.derinHedef = hedefSecimi;
  $('derin-kur').close();
  setTimeout(yenile, 120);
  setTimeout(yenile, 500);
});
$('derin-kur').addEventListener('close', () => { clearTimeout(dinlemeSonu); if (!d.derin) Cinar.ortamDinle('sessiz', 0); });
$('v-ses').addEventListener('click', () => { ortamCiz(); $('ortam').showModal(); });
$('v-dikkat').addEventListener('click', () => dikkatAc());
$('v-odak').addEventListener('click', () => dikkatAc());

let hepsiUygulamalar = [];
const gorunenSimge = new IntersectionObserver((l) => {
  for (const o of l) if (o.isIntersecting) { gorunenSimge.unobserve(o.target); simgeYukle(o.target, o.target.dataset.paket); }
}, { rootMargin: '300px' });

function uygListesi() {
  const m = $('x-ara').value.trim().toLocaleLowerCase('tr');
  $('x-liste').replaceChildren(...hepsiUygulamalar.filter((u) => u.ad.toLocaleLowerCase('tr').includes(m)).map((u) => {
    const i = document.createElement('img');
    i.alt = ''; i.dataset.paket = u.paket;
    gorunenSimge.observe(i);
    const c = document.createElement('input');
    c.type = 'checkbox'; c.checked = u.secili;
    c.addEventListener('change', () => {
      if (Cinar.derinUygSec(u.paket, c.checked)) { u.secili = c.checked; return; }
      c.checked = false;
      bilgi('En çok 8 uygulama seçilir');
    });
    return kutuOlustur('label', '', i, kutuOlustur('span', '', u.ad), c);
  }));
}
$('k-sec').addEventListener('click', () => { hepsiUygulamalar = oku('derinUygulamalar'); $('x-ara').value = ''; uygListesi(); $('derin-uyg').showModal(); });
$('x-ara').addEventListener('input', uygListesi);
$('derin-uyg').addEventListener('close', derinKurCiz);

// ---- Dikkat penceresi ----

const KONUM = { iceride: 'Bakış çalışma alanında', ustte: 'Bakış alanın üstünde', yanda: 'Bakış yanda', altta: 'Bakış alanın altında' };
let alan = null;
let alanZamani = 0;

function dikkatCiz() {
  if (!$('dikkat').open) return;
  const k = d.dikkat;
  const olcuyor = k.evre === 'olcuyor' && d.durum === 'masada' && !(d.mola > 0);
  yaz('d-puan', olcuyor && k.puan >= 0 ? String(k.puan) : '–');
  const gorunuyor = k.yuz >= 0.3;
  let m = 'Ölçüm kapalı';
  if (!ayarlar.dikkat) m = 'Göz takibi kapalı';
  else if (k.evre === 'kapali' || d.durum === 'bosta') m = 'Ölçüm kapalı';
  else if (d.mola > 0) m = 'Mola';
  else if (d.durum !== 'masada') m = 'Masada değilsin';
  else if (d.ileri && ILERI_AD[d.ileri.asama]) m = ILERI_AD[d.ileri.asama];
  else if (k.ogretim) m = `${k.ogretim.kotu ? 'Dağılma örneği' : 'Eğitim'}, ${ogretimSuresi(k.ogretim)}`;
  else if (k.foto) m = 'Fotoğraflı eğitim';
  else if (k.evre === 'taniyor') m = 'Konum tanınıyor';
  else if (k.evre === 'ogreniyor') m = gorunuyor || d.seri < 60_000 ? `${ogrenmeAdi(k)}, ${ogrenmeSuresi(k)}` : 'Yüz görünmüyor';
  else if (k.evre === 'olcemiyor' || !gorunuyor) m = 'Yüz görünmüyor';
  else if (k.uyum) m = 'Yeni oturuşa ayarlanıyor';
  else m = KONUM[k.konum];
  if (olcuyor && k.suren >= DK) m += `, ${sureYaz(k.suren)} odak`;
  yaz('d-durum', m);
  if (d.t - alanZamani > 4000) { alanZamani = d.t; alan = oku('alan'); }
  $('harita').hidden = !alan && k.evre === 'kapali';
  haritaCiz($('harita'), alan, d.durum === 'masada' && gorunuyor && k.evre !== 'kapali' ? k : null);
  $('son-saat').hidden = !cizgiCiz($('son-saat'), k.puanlar, [[0, `${k.puanlar.length} dk önce`], [k.puanlar.length - 1, 'şimdi']], 0);
  for (const b of $('dikkat').querySelectorAll('[data-komut="yanit"]')) b.disabled = !olcuyor;
  $('d-atla').hidden = !k.bitebilir;
  yaz('d-atla', k.tur === 'ilk' ? 'Öğrenmeyi bitir' : 'Öğrenmeyi atla');
  $('d-goz').disabled = !(d.durum === 'masada' && k.evre !== 'kapali' && k.kip === 0);
  yaz('d-kip', d.durum !== 'masada' || k.kip < 0 ? '–' : k.kip === 1 ? 'Baş yönü' : 'Göz');
  yaz('d-yer', k.yer || '–');
  yaz('d-model', modelYazisi(k));
  yaz('d-durus', k.durusDk < 1200 ? `${Math.floor(k.durusDk / 60)}/20 sa` : `${k.durus} duruş`);
}

function dikkatSayilari() {
  const g = oku('gecmis', 1);
  const [toplam, yerinde, yersiz] = g.uyari;
  yaz('d-uyari', String(toplam));
  yaz('d-yerinde', String(yerinde));
  yaz('d-yersiz', String(yersiz));
  yaz('d-ornek', String(g.yanit));
}

// ---- İş türleri ----

/** İkinci dokunuşta çalışan düğme. */
function onayli(b, is) {
  b.dataset.ad = b.textContent;
  b.addEventListener('click', () => {
    const emin = b.classList.contains('emin');
    onaylariSil();
    if (emin) { is(); return; }
    b.classList.add('emin');
    b.textContent = b.dataset.soru || (b.dataset.kisa !== undefined ? 'Emin misin?' : 'Silmek için tekrar dokun');
  });
  return b;
}
const onayDugmesi = (ad, is) => { const b = dugme(ad, 'yan kucuk', () => {}); b.dataset.kisa = ''; return onayli(b, is); };
const silDugmesi = (is) => onayDugmesi('Sil', is);

let mesgul = false;
/** Sayfayı bekletebilen köprü çağrısı. Önce düğmeler kapanıp çizilir. Beklerken yapılan dokunuş yenilenen listeye düşmesin diye kısa süre daha yutulur. */
function uzun(dugmeler, is) {
  if (mesgul) return;
  mesgul = true;
  for (const b of dugmeler) b.disabled = true;
  requestAnimationFrame(() => setTimeout(() => {
    try { is(); } finally {
      setTimeout(() => { mesgul = false; for (const b of dugmeler) b.disabled = false; }, 300);
    }
  }, 30));
}
addEventListener('click', (e) => { if (mesgul) { e.preventDefault(); e.stopImmediatePropagation(); } }, true);

function kutuOlustur(etiket, sinif, ...ic) {
  const e = document.createElement(etiket);
  if (sinif) e.className = sinif;
  e.append(...ic);
  return e;
}

function ekleFormu(yer, gonder) {
  const f = $('is-ekle').cloneNode(true);
  f.removeAttribute('id');
  f.elements.ad.placeholder = yer;
  f.elements.ad.setAttribute('aria-label', yer);
  f.elements.ad.value = '';
  f.addEventListener('submit', (e) => { e.preventDefault(); const m = f.elements.ad.value.trim(); if (m) { f.elements.ad.blur(); gonder(m); } });
  return f;
}

function isleriCiz() {
  const { secili, liste } = oku('isler');
  const olcuyor = d.durum === 'masada' && !(d.mola > 0) && d.dikkat.evre !== 'kapali' && !d.dikkat.egitim;
  const yap = (ad, id) => { komut(ad, id); setTimeout(isleriCiz, 120); };
  $('is-liste').replaceChildren(...liste.map((i) => {
    const sec = kutuOlustur('button', 'is-sec', i.ad);
    sec.type = 'button';
    sec.setAttribute('aria-pressed', String(i.id === secili));
    const ust = kutuOlustur('div', 'is-ust', sec);
    if (i.id !== secili) {
      sec.addEventListener('click', () => yap('isSec', i.id));
      ust.append(silDugmesi(() => yap('isSil', i.id)));
      return kutuOlustur('section', 'is', ust);
    }
    const alanlar = i.alanlar.map((a) => {
      const hal = a.ogreniyor ? 'öğreniliyor' : a.yerler.length ? a.yerler.join(', ') : a.ogrenildi ? 'öğrenildi' : 'öğrenilmedi';
      const s = kutuOlustur('div', 'satir', kutuOlustur('span', '', a.ad, kutuOlustur('small', '', hal)));
      if (olcuyor && !a.ogreniyor) s.append(dugme('Öğret', 'yan kucuk', () => { komut('alanOgren', a.id); $('isler').close(); }));
      if (i.alanlar.length > 1) s.append(silDugmesi(() => yap('alanSil', a.id)));
      return s;
    });
    return kutuOlustur('section', 'is', ust, ...alanlar, ekleFormu('Yeni bakış alanı', (m) => { Cinar.metin('alanEkle', m); isleriCiz(); }));
  }));
}

$('is-ekle').addEventListener('submit', (e) => {
  e.preventDefault();
  const g = e.target.elements.ad;
  if (!g.value.trim()) return;
  Cinar.metin('isEkle', g.value.trim());
  g.value = '';
  g.blur();
  isleriCiz();
  yenile();
});

// ---- Eğitim ----

const ogretimSuresi = (o) => (o.kotu && o.sure < 60_000 ? `${Math.floor(o.sure / 1000)} sn` : sureYaz(o.sure));
/** Kare modelinin sınama sonucu. Model, etiketli örnek gelince ve sınamayı geçince değerlendirmeye katılır. */
const modelYazisi = (k) => (k.model ? `Çalışma %${k.model.calisma}${k.model.dagilma >= 0 ? `, dağılma %${k.model.dagilma}` : ''}${k.celiski ? `, ${k.celiski} etiket çelişkili` : ''}` : !k.etiket ? 'Etiket yok' : k.kareAz ? 'Çalışma örneği az' : 'Geçemedi, kullanılmıyor');

const EGITIM_SN = 120;
const SENARYO = { CALISMA: 'Çalış', DUSUNME: 'Yukarı bakıp düşün', NOT_ALMA: 'Not al', TELEFON: 'Telefona bak', ETRAF: 'Etrafa bak', DALMA: 'Boş bak', YORGUNLUK: 'Uykulu dur' };
let egitimSon = null;
let ogretimSon = false;

function egitimCiz() {
  durumAni = 0; oneriAni = 0;
  egitimDurumuCiz();
  const g = oku('egitim');
  const calisan = d.dikkat.egitim;
  egitimSon = calisan;
  const suren = !!d.dikkat.ogretim;
  ogretimSon = suren;
  $('e-ogretim').hidden = !suren;
  $('e-model-bolum').hidden = suren;
  yaz('e-ogretim-bitir', suren && d.dikkat.ogretim.kotu ? 'Örneği bitir' : 'Eğitimi bitir');
  const son = oku('ileriListesi').isler.flatMap((i) => i.yerler.map((y) => ({ ...y, is: i.ad }))).sort((a, b) => b.tarih - a.tarih)[0];
  yaz('e-ileri-ozet', son ? `${son.is}, ${son.ad}${son.tarih > 0 ? `: ${new Date(son.tarih).toLocaleDateString('tr-TR', { day: 'numeric', month: 'long' })}` : ''}` : 'Yapılmadı');
  serbestCiz(); serbestEskiCiz();
  yaz('e-ag-ozet', agOzeti(oku('ag')));
  const f = oku('foto');
  yaz('e-foto-ozet', f.odak + f.dagilma ? `${f.odak} odak, ${f.dagilma} dağılma etiketi` : 'Etiket yok');
  yaz('e-kotu-ozet', g.dagilmaOrnek ? `${g.dagilmaOrnek} örnek` : 'Örnek yok');
  $('e-modeller').replaceChildren(...g.modeller.map((m) => {
    const bilinen = m.yerler.map((y) => `${y.ad} %${y.tanima}`).join(', ');
    const ad = kutuOlustur('span', '', m.ad, kutuOlustur('small', '', m.alanlar === m.ad ? '' : m.alanlar), kutuOlustur('small', 'tanima', bilinen ? `Tanıma: ${bilinen}` : 'Daha eğitilmedi'));
    return kutuOlustur('div', 'satir', ad, dugme('Eğit', 'yan kucuk', () => { const h = Cinar.ogretimBasla(m.id); if (h) bilgi(h); else { yenile(); setTimeout(egitimCiz, 200); } }));
  }));
  const yer = g.yerler.find((y) => y.id === g.yer);
  yaz('e-yer', yer ? `Kamera açısı: ${yer.ad}` : '');
  $('e-yer').hidden = !yer;
  const satirlar = (adlar) => adlar.map((ad) => {
    const n = g.kayitlar[ad];
    const s = kutuOlustur('div', 'satir', kutuOlustur('span', '', SENARYO[ad], kutuOlustur('small', '', !n ? 'kayıt yok' : ad in g.tanima ? `${n} kayıt, %${g.tanima[ad]} tanınıyor` : `${n} kayıt`)));
    if (calisan === ad) {
      const c = kutuOlustur('i', '');
      c.id = 'e-dolu';
      s.append(dugme('Vazgeç', 'yan kucuk', () => { komut('egitimVazgec'); }), kutuOlustur('span', 'odak-cubuk', c));
    } else if (!calisan) {
      if (n) s.append(silDugmesi(() => { Cinar.metin('egitimSil', ad); egitimCiz(); }));
      s.append(dugme('Kaydet', 'yan kucuk', () => { const m = Cinar.egitimBasla(ad); if (m) bilgi(m); else yenile(); }));
    }
    return s;
  });
  $('e-odak').replaceChildren(...satirlar(['CALISMA', 'DUSUNME', 'NOT_ALMA']));
  $('e-dalgin').replaceChildren(...satirlar(['TELEFON', 'ETRAF', 'DALMA', 'YORGUNLUK']));
  $('e-yer-bolum').hidden = !g.yerler.length;
  $('e-konum').hidden = d.durum !== 'masada' || !!d.ileri;
  $('e-yerler').replaceChildren(...g.yerler.map((y) => {
    const ad = document.createElement('input');
    ad.type = 'text'; ad.value = y.ad; ad.maxLength = 24; ad.autocomplete = 'off';
    ad.setAttribute('aria-label', 'Açının adı');
    ad.addEventListener('change', () => { if (ad.value.trim()) Cinar.metin('yerAdla', `${y.id}:${ad.value.trim()}`); else ad.value = y.ad; });
    return kutuOlustur('div', 'satir', ad, ...(y.optimize ? [kutuOlustur('small', '', y.id === g.birincil ? 'Birincil' : 'Optimize')] : []), silDugmesi(() => { komut('yerSil', y.id); setTimeout(egitimCiz, 150); }));
  }));
  $('e-sil').hidden = !Object.values(g.kayitlar).some((n) => n > 0);
  egitimIlerle();
}

/** Kayıt sürerken yalnızca çubuk ilerler, bitince liste yenilenir. */
function egitimIlerle() {
  if (!$('egitim').open) return;
  if (d.dikkat.egitim !== egitimSon || !!d.dikkat.ogretim !== ogretimSon) { ayarlariYenile(); egitimCiz(); return; }
  const o = d.dikkat.ogretim;
  if (o) {
    yaz('e-ogretim-ad', o.kotu ? 'Dağılma örneği' : d.is);
    yaz('e-ogretim-sure', ogretimSuresi(o));
    yaz('e-ogretim-durum', o.kotu ? `${o.yeni + o.yinelenen} örnek` : `Tanıma %${d.dikkat.tanima}. ${o.yeni} yeni, ${o.yinelenen} yinelenen örnek.`);
    $('e-ogretim-dolu').style.width = `${o.kotu ? Math.min(100, o.sure / 600) : d.dikkat.tanima}%`;
  }
  const c = $('e-dolu');
  if (c) c.style.width = `${Math.round(d.dikkat.egitimOran * 100)}%`;
}

onayli($('e-sil'), () => { Cinar.metin('egitimSil', ''); egitimCiz(); });

$('e-kotu').addEventListener('click', () => { const h = Cinar.dagilmaBasla(); if (h) bilgi(h); else { yenile(); setTimeout(egitimCiz, 200); } });

// ---- Eğitim durumu ----

const UYE_HALI = { hazir: 'Hazır', az: 'Örnek az', kapali: 'Kapalı' };
const UYE_ENGELI = { olcum: 'şarj/ölçüm', sicak: 'tablet sıcak', pil: 'pil düşük', baska: 'başka eğitim', vakit: 'vakti gelmedi' };
let durumAni = 0;
let oneriAni = 0;
let oneriArasi = 0;
let oneriAnahtar = '[]';

function uyeYazisi(u) {
  if (u.durum === 'egitiliyor') return `Eğitiliyor${u.oran >= 0 ? `, %${u.oran}` : ''}`;
  if (u.durum === 'bekliyor') return `Bekliyor${UYE_ENGELI[u.neden] ? `: ${UYE_ENGELI[u.neden]}` : ''}`;
  // Eğitimi bitmiş, ama Kurul'da sözü yok.
  if (u.durum === 'hazir' && !u.soz) return u.model ? 'Susuyor' : 'Model yok';
  return UYE_HALI[u.durum] || '';
}

/** Yalnız eğitim penceresi açıkken, saniyede bir. Değişmeyen satıra dokunulmaz. */
function egitimDurumuCiz() {
  if (!$('egitim').open) return;
  const t = Date.now();
  if (kopruVar('egitimDurumu') && t - durumAni >= 950) {
    durumAni = t;
    const { uyeler } = oku('egitimDurumu');
    const yer = $('e-durum');
    if (yer.children.length !== uyeler.length) yer.replaceChildren(...uyeler.map((u) => satir([AG_ADI[u.ad] || u.ad, ''])));
    uyeler.forEach((u, i) => { const h = yer.children[i].lastChild; const m = uyeYazisi(u); if (h.textContent !== m) h.textContent = m; });
    $('e-durum-bolum').hidden = false;
  }
  if (kopruVar('egitimOnerileri') && t - oneriAni >= oneriArasi) {
    oneriAni = t;
    const { hazir, liste } = oku('egitimOnerileri');
    oneriArasi = hazir ? 15_000 : 1500;
    const anahtar = JSON.stringify(liste.map((x) => x.metin));
    if (anahtar === oneriAnahtar) return;
    oneriAnahtar = anahtar;
    $('e-sirada').replaceChildren(...liste.map((x) => satir([x.metin])));
    $('e-sirada-bolum').hidden = !liste.length;
  }
}

// ---- Eğitim geçmişi ----

const gunSaat = (z) => `${kisaGun(z)} ${saatYaz(z)}`;
const saniyeYaz = (sn) => (sn < 60 ? `${sn} sn` : sureYaz(sn * 1000));
const SINAV_TURU = { ayri: 'ayrı eğitim', ayni: 'aynı eğitim', kare: 'kare modeli' };
const KISA_LISTE = 3;
/** Bütünü açılan listeler: iş numarası ya da 'serbest'. */
const acikListeler = new Set();

/** Bilinmeyen alan yazılmaz. */
function egitimYazisi(x) {
  const oran = (ad, n) => (n === null || n === undefined ? '' : `${ad} %${n}`);
  return [x.an ? gunSaat(x.an) : '', x.sure ? saniyeYaz(x.sure) : '', x.tur === 's' && x.dagilma ? `dağılma ${saniyeYaz(x.dagilma)}` : '',
    ...(x.sinav ? [oran('çalışma', x.sinav.calisma), oran('dağılma', x.sinav.dagilma), SINAV_TURU[x.sinav.tur]] : [])].filter(Boolean).join(', ');
}

/** Her satır tek bir eğitimdir. */
function egitimSatirlari(l, liste, ad, ciz) {
  const hepsi = acikListeler.has(liste) || l.length <= KISA_LISTE + 1;
  const satirlar = (hepsi ? l : l.slice(0, KISA_LISTE)).map((x) => {
    const s = kutuOlustur('div', 'satir alt', kutuOlustur('span', '', ad(x), kutuOlustur('small', '', egitimYazisi(x))));
    if (x.hesap) { s.append(kutuOlustur('small', '', 'Hesaplanıyor')); return s; }
    const b = silDugmesi(() => {
      b.textContent = 'Siliniyor';
      uzun([b], () => { const m = Cinar.egitimSatiriSil(x.is, x.yer, x.tur, x.kimlik); if (m) bilgi(m); ciz(); });
    });
    if (!x.kesin) b.dataset.soru = 'Emin misin? Bir kısmı kalabilir';
    s.append(b);
    return s;
  });
  if (!hepsi) satirlar.push(kutuOlustur('div', 'satir alt', dugme(`Hepsi (${l.length})`, 'yan kucuk', () => { acikListeler.add(liste); ciz(); })));
  return satirlar;
}

// ---- Derin öğrenme ----

const kesir = ([a, n]) => (n ? `${a}/${n}, %${Math.round((a / n) * 100)}` : '–');
const kisaDakika = (ms) => (ms < 0 ? '–' : ms < 30_000 ? '<1' : String(Math.round(ms / 60_000)));
const kisaKesir = ([a, n]) => (n ? `${a}/${n}` : '–');
const agOzeti = (g) => {
  const m = g.model;
  if (g.egitiyor) return `Eğitiliyor, %${g.oran}`;
  if (!m) return `Yanıt topluyor: ${g.odak} odak, ${g.dagilma} dağılma`;
  if (m.yeter || !m.oturumOdak[1]) return `Farklı günlerde: odak ${kisaKesir(m.gunOdak)}, dağılma ${kisaKesir(m.gunDagilma)}`;
  return `${m.oturumlu ? 'Ayrı eğitimlerde' : 'Aynı eğitimde'}: odak ${kisaKesir(m.oturumOdak)}, dağılma ${kisaKesir(m.oturumDagilma)}`;
};
const AG_SONUC = { KABUL: 'Kullanıldı', AZ_ORNEK: 'Örnek az', AYIRAMADI: 'Ayıramadı', KOTU: 'Eskisi daha iyi', NADIR: 'Bir belirtiyi kaçırdı', UNUTTU: 'Eskiyi unuttu' };
const OGRENCI_SOZU = { AZ_ORNEK: 'Yok, örnek az', AYIRAMADI: 'Yok, ayıramadı', KOTU: 'Yok, eskisi daha iyi', BOZUK: 'Yok' };
const kisaGun = (z) => new Date(z).toLocaleDateString('tr-TR', { day: 'numeric', month: 'short' });
const yuzde = (n) => (n < 0 ? '–' : `%${n}`);

let agAni = 0;
/** Eğitim sürerken pencere kendiliğinden yenilenir. */
function agIlerle() { if ($('ag').open && Date.now() - agAni > 2000) agCiz(); }

function agCiz() {
  agAni = Date.now();
  const g = oku('ag');
  const t = g.toplam;
  yaz('n-durum', g.acik ? agOzeti(g) : 'Kendini eğitme kapalı');
  $('n-tablo').replaceChildren(...[
    ['Odak yanıtı', String(g.odak)], ['Dağılma yanıtı', String(g.dagilma)],
    ...(g.model ? [
      [`Farklı günlerde odak, ${g.model.gun} gün`, kesir(g.model.gunOdak)], ['Farklı günlerde dağılma', kesir(g.model.gunDagilma)],
      ...(g.model.oturumOdak[1] ? [[`${g.model.oturumlu ? 'Ayrı eğitimlerde' : 'Aynı eğitimde'} odak`, kesir(g.model.oturumOdak)], [`${g.model.oturumlu ? 'Ayrı eğitimlerde' : 'Aynı eğitimde'} dağılma`, kesir(g.model.oturumDagilma)]] : []),
      ...(g.model.aciOdak[1] ? [['Yeni kamera açısında odak', kesir(g.model.aciOdak)], ['Yeni kamera açısında dağılma', kesir(g.model.aciDagilma)]] : []),
      ['En az tanınan seyrek tür', kesir(g.model.nadir)], ['Şu an karardaki payı', yuzde(g.pay)],
    ] : []),
    ...(g.ogrenci ? [['Öğrenci, odak', kesir(g.ogrenci.odak)], ['Öğrenci, dağılma', kesir(g.ogrenci.dagilma)], ['Öğrencinin sözü', OGRENCI_SOZU[g.ogrenci.neden] || ['Var', 'Var, ağ', 'Var, ikisi'][g.ogrenci.ag]], ['Öğrencinin karardaki payı', yuzde(g.ogrenci.pay)]] : []),
    ['Sorularda aynı sonuç, 28 gün', t.yanit ? `${t.dogru}/${t.yanit}` : '–'],
    ...(g.karsi.n ? [['Aynı sorularda derin ağ', `${g.karsi.derin}/${g.karsi.n}`], ['Aynı sorularda eski yöntem', `${g.karsi.eski}/${g.karsi.n}`]] : []),
    ...(g.karsi.yeter && !g.karsi.iyi ? [['Karşılaştırma', 'Derin ağ daha iyi değil']] : []),
    ['Denge', t.yanit < 5 ? '–' : g.denge > 0 ? 'İyimserdi, daha dikkatli' : g.denge < 0 ? 'Katıydı, daha hoşgörülü' : 'Dengede'],
  ].map(satir));
  $('n-hafta-bolum').hidden = !g.haftalar.length;
  $('n-haftalar').replaceChildren(...g.haftalar.map((h) => satir([kisaGun(h.bas), String(h.yanit), h.yanit ? yuzde(Math.round((h.dogru / h.yanit) * 100)) : '–', String(h.iyimser), String(h.kati)])));
  $('n-egitim-bolum').hidden = !g.gunluk.length;
  $('n-egitimler').replaceChildren(...g.gunluk.map(([z, hafta, sonuc, c, k, ms]) => satir([kisaGun(z), hafta ? 'Haftalık' : 'Günlük', kisaKesir(c), kisaKesir(k), kisaDakika(ms), AG_SONUC[sonuc] || '–'])));
}

$('e-ag').addEventListener('click', () => { agCiz(); $('ag').showModal(); });
$('n-egit').addEventListener('click', () => { bilgi(Cinar.agYinele()); setTimeout(agCiz, 1500); });
onayli($('n-sil'), () => { komut('agSil'); setTimeout(agCiz, 200); });

// ---- Fotoğraflı eğitim ----
// Görüntüler yalnız bellektedir. Etiketlenince, silinince ya da pencere kapanınca yok olur.

let fotoAnahtar = '';
let fotoBekleyen = 0;
let fotoCikis = 0;

function fotoCiz() {
  if (!$('foto').open) return;
  const f = oku('foto');
  const cekiyor = f.kalan >= 0;
  $('f-cekim').hidden = !cekiyor;
  $('f-kur').hidden = cekiyor;
  if (cekiyor) {
    yaz('f-sayac', f.kalan > 0 ? String(Math.ceil(f.kalan / 1000)) : 'Çekiliyor');
    yaz('f-sira', f.adet < 0 ? `${f.seri.eklenen + f.seri.celisen} kare` : f.adet > 1 ? `${f.adet} kare kaldı` : 'Son kare');
  }
  $('f-seri').hidden = !f.seri;
  if (f.seri) {
    yaz('f-seri-ozet', [`${f.seri.dagilma ? 'Dağılma' : 'Odak'}: ${f.seri.eklenen} kaydedildi`, f.seri.celisen && `${f.seri.celisen} çelişkili`, f.seri.atlanan && `${f.seri.atlanan} atlandı`].filter(Boolean).join(', '));
    $('f-celisen').hidden = f.cekiyor || !f.seri.celisen;
  }
  $('f-ayrilan-satir').hidden = !f.ayrilan;
  yaz('f-ayrilan', String(f.ayrilan));
  $('f-hata').hidden = !f.hata;
  yaz('f-hata', f.hata);
  yaz('f-odak', String(f.odak));
  yaz('f-dagilma', String(f.dagilma));
  yaz('f-sinama', f.ogreniyor ? 'Öğreniyor' : modelYazisi(d.dikkat));
  $('f-sil-bolum').hidden = !(f.odak + f.dagilma);
  fotoBekleyen = f.liste.length;
  const anahtar = f.liste.map((x) => `${x.id}${x.dagilma}`).join();
  if (anahtar === fotoAnahtar) return;
  fotoAnahtar = anahtar;
  const eski = new Map([...$('f-liste').children].map((e) => [Number(e.dataset.id), e]));
  $('f-liste').replaceChildren(...f.liste.map((x) => {
    const e = eski.get(x.id) || fotoKarti(x);
    e.querySelector('small').textContent = `Şu anki yargı: ${x.dagilma ? 'dağılma' : 'odak'}`;
    return e;
  }));
}

function fotoKarti(x) {
  const resim = document.createElement('img');
  resim.src = `data:image/jpeg;base64,${Cinar.fotoResim(x.id)}`;
  resim.alt = '';
  resim.loading = 'lazy';
  const goruntu = kutuOlustur('div', `goruntu${ayarlar.yon === 'user' ? ' ayna' : ''}`, resim);
  // Gözbebeklerinin bulunduğu yer. Yanlış yerdeyse kare etiketlenmeden silinir.
  if (x.goz) for (const i of [0, 2]) {
    const n = kutuOlustur('i', 'gozbebegi');
    n.style.cssText = `left:${(ayarlar.yon === 'user' ? 1 - x.goz[i] : x.goz[i]) * 100}%;top:${x.goz[i + 1] * 100}%`;
    goruntu.append(n);
  }
  const e = kutuOlustur('figure', '', goruntu, kutuOlustur('small', ''));
  e.dataset.id = x.id;
  const etiketle = (dagilma, emin) => {
    const s = Cinar.fotoEtiketle(x.id, dagilma, emin);
    if (s === '?') {
      const g = kutuOlustur('div', 'ikili', dugme('Vazgeç', 'yan kucuk', () => { g.replaceWith(secim); u.remove(); }), dugme(dagilma ? 'Yine de dağılma' : 'Yine de odak', 'yan kucuk', () => etiketle(dagilma, true)));
      const u = kutuOlustur('p', '', dagilma ? 'Bu an, odak olarak öğrenilenlere çok benziyor.' : 'Bu an, dağılma olarak öğrenilenlere çok benziyor.');
      secim.replaceWith(g); g.before(u);
      return;
    }
    if (s === '!') { bilgi('Bu fotoğraf başka bir konuma ait'); return; }
    if (s) bilgi(Number(s) ? `Kaydedildi, ${s} benzer kareyle eşleşti` : 'Kaydedildi');
    fotoCiz();
  };
  const secim = kutuOlustur('div', 'ikili', dugme('Odak', 'yan kucuk', () => etiketle(false, false)), dugme('Dağılma', 'yan kucuk', () => etiketle(true, false)), dugme('Sil', 'yan kucuk', () => { Cinar.fotoAt(x.id); fotoCiz(); }));
  e.append(secim);
  return e;
}

$('e-foto').addEventListener('click', () => { fotoAnahtar = ''; $('f-liste').replaceChildren(); $('foto').showModal(); fotoCiz(); });
$('f-kur').addEventListener('submit', (e) => {
  e.preventDefault();
  const g = e.target.elements;
  const adet = Number(g.adet.value);
  const m = g.etiket.value ? Cinar.fotoSeri(g.etiket.value === 'dagilma', adet, Number(g.sure.value), Number(g.ara.value)) : Cinar.fotoBasla(adet, Number(g.sure.value));
  if (m) bilgi(m); else fotoCiz();
});
$('f-kur').elements.etiket.addEventListener('change', (e) => { $('f-ara').hidden = !e.target.value; });
for (const [id, k] of [['f-dur', 'fotoDur'], ['f-ekle', 'seriEkle'], ['f-cikar', 'seriCikar'], ['f-son', 'seriSonGeriAl']]) $(id).addEventListener('click', () => { komut(k); setTimeout(fotoCiz, 150); });
// Etiketsiz fotoğraf varken pencere tek dokunuşla kapanmaz.
$('foto').addEventListener('click', (e) => {
  if (e.target !== $('foto') && !e.target.closest('.kapat') || !fotoBekleyen || Date.now() - fotoCikis < 4000) return;
  fotoCikis = Date.now();
  e.stopImmediatePropagation();
  bilgi(`${fotoBekleyen} fotoğraf etiketsiz. Silmek için tekrar dokun`);
}, true);
$('foto').addEventListener('close', () => { Cinar.fotoKapat(); $('f-liste').replaceChildren(); setTimeout(() => { if ($('egitim').open) egitimCiz(); }, 200); });
// Uygulama arkaya alınınca fotoğraflar silinir, pencere de kapanır.
document.addEventListener('visibilitychange', () => { if (document.visibilityState !== 'visible' && $('foto').open) $('foto').close(); });

// ---- İleri eğitim ----

let ileriAnahtar = '';
let ileriKareAnahtar = '';
let ileriSinirAnahtar = '';
let ileriGrupAnahtar = '';
/** Numaralar Ad nesnesindekilerle aynıdır. */
const DAVRANISLAR = [[1, 'Okuma'], [5, 'Not okuma'], [2, 'Yazma'], [3, 'Düşünme'], [4, 'Başka çalışma'], [100, 'Dağılma']];
/** Defterle çalışırken en olası yanıt yazmadır, başa alınır. */
const davranislar = () => (d?.ileri?.is === 'Defter' ? [DAVRANISLAR[2], ...DAVRANISLAR.filter((x) => x[0] !== 2)] : DAVRANISLAR);

/** Bir davranış anının sırayla üç görüntüsü. */
const anResmi = (v) => {
  const r = document.createElement('img');
  r.src = `data:image/jpeg;base64,${v}`;
  r.alt = '';
  if (ayarlar.yon === 'user') r.className = 'ayna';
  return r;
};
const anResimleri = (satir) => [0, 1, 2].map((n) => Cinar.ileriAn(satir, n)).filter(Boolean).map(anResmi);
const anKutusu = (satir, yazi, dugmeler) => {
  const e = kutuOlustur('figure', '', kutuOlustur('div', 'an-serit', ...anResimleri(satir)), kutuOlustur('small', '', yazi), kutuOlustur('div', 'etiketler', ...dugmeler));
  e.dataset.satir = satir;
  return e;
};

function ileriCiz() {
  if (!$('ileri').open) return;
  const i = d.ileri;
  const asama = i ? i.asama : '';
  // Sonuç hesaplanırken yeni eğitim başlatılabilir.
  const liste = !asama || asama === 'hesap';
  $('i-liste').hidden = !liste;
  const acik = { calisma: ['calisma', 'bekliyor'], konum: ['konum'], hazir: ['hazir'], kotu: ['kotu'], etiket: ['etiket'], sonuc: ['sonuc', 'hesap'] };
  for (const k of Object.keys(acik)) $(`i-${k}`).hidden = !acik[k].includes(asama);
  const gruplar = (asama === 'calisma' || asama === 'hazir' || asama === 'etiket') && i.gruplar?.length ? i.gruplar : [];
  $('i-gruplar').hidden = !gruplar.length;
  const anahtar = asama || 'liste';
  if (liste && ileriAnahtar !== anahtar) ileriListeCiz();
  ileriAnahtar = anahtar;
  if (!asama) return;
  if (gruplar.length) ileriGruplar(gruplar);
  if (asama === 'bekliyor' || asama === 'calisma') {
    const calisma = asama === 'calisma';
    yaz('i-ad', i.is);
    yaz('i-yap', calisma ? 'Odaklan' : 'Bekliyor');
    yaz('i-sure', calisma ? `${Math.floor(i.sure / DK)}/${i.hedef / DK} dk` : '');
    $('i-dolu').style.width = calisma ? `${Math.min(100, i.sure / i.hedef * 100)}%` : '0';
    yaz('i-durum', calisma ? `${i.grup} farklı duruş${i.tanidik >= 0 ? `, önceki eğitimle eşleşen %${i.tanidik}` : ''}` : 'Konum tanınınca başlar');
    $('i-hazirla').hidden = !calisma;
    $('i-hazirla').disabled = !i.yeterli;
  } else if (asama === 'konum') {
    yaz('i-konum-ad', i.is);
  } else if (asama === 'hazir') {
    $('i-kotuye').textContent = i.kotu ? 'Sürdür' : 'Hazırım';
  } else if (asama === 'etiket') { ileriSinirlar(i.sinir, i.seciliyor); ileriKareler(i.liste); }
  else if (asama === 'kotu') {
    const sn = Math.floor(i.kotu / 1000);
    yaz('i-kotu-yap', i.hazirlik ? 'Hazırlan' : 'Dağıl');
    yaz('i-kotu-sure', `${Math.floor(sn / 60)}:${String(sn % 60).padStart(2, '0')} / ${i.kotuHedef / DK} dk`);
    yaz('i-kotu-durum', `${i.kotuGrup} farklı duruş`);
    $('i-kotu-bitir').disabled = !i.kotuYeterli;
    $('i-kotu-dolu').style.width = `${Math.min(100, i.kotu / i.kotuHedef * 100)}%`;
  } else {
    const bitti = asama === 'sonuc';
    const yuzde = (x) => (x === undefined || x < 0 ? '–' : `%${x}`);
    yaz('i-sonuc-durum', !bitti ? `Eğitiliyor, %${i.oran}` : i.pay === undefined ? 'Hareket modeli kurulamadı' : i.pay <= 0 ? 'Odağı dağılmadan ayıramadı, kullanılmayacak' : i.dagilma < 70 ? 'Dağılmayı zayıf ayırıyor' : 'Hazır');
    const ad = Object.fromEntries(DAVRANISLAR);
    const satirlar = [['Çalışma süresi', sureYaz(i.sure)], ['Farklı duruş', `${i.kabul}/${i.grup}`]];
    if (bitti && i.pay !== undefined) {
      satirlar.push(...i.adlar.map((x) => [ad[x.ad] || 'Adsız', sureYaz(x.sn * 1000)]), ['Odak, görmediği anlarda', yuzde(i.calisma)], [i.oturum ? 'Dağılma, görmediği eğitimde' : 'Dağılma, görmediği turda', yuzde(i.dagilma)], ['Dağılma, hiç görmediği tür', yuzde(i.yeni)], ['Sınav', i.oturum ? `${i.oturum} ayrı eğitim` : 'Aynı eğitim']);
      if (i.dusunme >= 0) satirlar.push(['Düşünmeyi odak sayma', yuzde(i.dusunme)]);
      satirlar.push(['Dağılmadan ayıklanan', yuzde(i.ayik)], ['Karardaki en büyük pay', yuzde(i.pay)]);
    }
    const a = JSON.stringify(satirlar);
    if ($('i-tablo').dataset.a !== a) {
      $('i-tablo').dataset.a = a;
      $('i-tablo').replaceChildren(...satirlar.map(([x, y]) => { const b = kutuOlustur('th', '', x); b.scope = 'row'; return kutuOlustur('tr', '', b, kutuOlustur('td', '', y)); }));
    }
    $('i-s-dugme').hidden = !bitti;
  }
}

function ileriGruplar(l) {
  const anahtar = l.map((x) => `${x.satir}:${x.ad}`).join();
  if (anahtar !== ileriGrupAnahtar) {
    ileriGrupAnahtar = anahtar;
    const adsizOnce = [...l].sort((a, b) => (a.ad ? 1 : 0) - (b.ad ? 1 : 0) || b.sn - a.sn);
    $('i-davranislar').replaceChildren(...adsizOnce.map((x) => {
      const e = anKutusu(x.satir, '', davranislar().map(([no, ad]) => dugme(ad, 'yan kucuk', () => { Cinar.ileriAdlandir(x.satir, no); yenile(); })));
      e.querySelectorAll('button').forEach((b, n) => b.setAttribute('aria-pressed', String(davranislar()[n][0] === x.ad)));
      return e;
    }));
  }
  for (const x of l) { const k = $('i-davranislar').querySelector(`[data-satir="${x.satir}"] small`); if (k) k.textContent = `${sureYaz(x.sn * 1000)}, kesintisiz en uzun ${sureYaz(x.uzun * 1000)}`; }
}

function ileriSinirlar(l, seciliyor) {
  const anahtar = `${seciliyor && !l.length}${l.map((x) => x.satir).join()}`;
  if (anahtar !== ileriSinirAnahtar) {
    ileriSinirAnahtar = anahtar;
    $('i-sinir').replaceChildren(...(l.length ? l.map((x) => anKutusu(x.satir, x.kotu ? 'Dağılma bölümünden, odağa benziyor' : 'Çalışma bölümünden, dağılmaya benziyor',
      [['Odak', false], ['Dağılma', true]].map(([ad, v]) => dugme(ad, 'yan kucuk', () => { Cinar.ileriSinir(x.satir, v); yenile(); })))) : [kutuOlustur('p', 'egitim-yer', seciliyor ? 'Seçiliyor' : 'Sınırda an yok')]));
  }
  for (const x of l) $('i-sinir').querySelectorAll(`[data-satir="${x.satir}"] button`).forEach((b, n) => b.setAttribute('aria-pressed', String(x.etiket === n + 1)));
}

function ileriListeCiz() {
  const g = oku('ileriListesi');
  const gecmis = kopruVar('egitimGecmisi') ? oku('egitimGecmisi').filter((x) => x.tur === 'a') : [];
  const basla = (id, surdur) => { const m = Cinar.ileriBasla(id, surdur); if (m) bilgi(m); else yenile(); };
  const yarim = g.yarim ? [kutuOlustur('div', 'satir', kutuOlustur('span', '', g.yarim.is, kutuOlustur('small', '', `Yarım, ${sureYaz(g.yarim.sure)}`)), silDugmesi(() => { komut('ileriYarimSil'); ileriAnahtar = ''; }), dugme('Sürdür', 'yan kucuk', () => basla(g.yarim.id, true)))] : [];
  $('i-liste').replaceChildren(...yarim, ...g.isler.flatMap((i) => [
    kutuOlustur('div', 'satir', kutuOlustur('span', '', i.ad, kutuOlustur('small', '', i.eksik ? `Önce: ${i.eksik}` : i.yerler.length ? '' : 'Yapılmadı')), dugme('Başlat', 'yan kucuk', () => basla(i.id, false))),
    ...egitimSatirlari(gecmis.filter((x) => x.is === i.id), i.id, (x) => x.yerAdi, () => { ileriAnahtar = ''; ileriCiz(); }),
  ]));
}

function ileriKareler(liste) {
  const anahtar = liste.map((x) => x.no).join();
  if (anahtar !== ileriKareAnahtar) {
    ileriKareAnahtar = anahtar;
    $('i-kareler').replaceChildren(...liste.map((x) => {
      const v = Cinar.ileriResim(x.no);
      const r = v ? document.createElement('img') : '';
      if (v) { r.src = `data:image/jpeg;base64,${v}`; r.alt = ''; }
      const sec = (dagilma) => { const n = Cinar.ileriEtiketle(x.no, dagilma); if (n) bilgi(`${n} kareyle eşleşti`); yenile(); };
      const e = kutuOlustur('figure', '', kutuOlustur('div', `goruntu${ayarlar.yon === 'user' ? ' ayna' : ''}`, r), kutuOlustur('div', 'ikili', dugme('Odak', 'yan kucuk', () => sec(false)), dugme('Dağılma', 'yan kucuk', () => sec(true))));
      e.dataset.no = x.no;
      return e;
    }));
  }
  for (const x of liste) {
    const b = $('i-kareler').querySelectorAll(`[data-no="${x.no}"] button`);
    b.forEach((y, n) => y.setAttribute('aria-pressed', String(x.etiket === n + 1)));
  }
}

$('e-ileri').addEventListener('click', ileriAc);
function ileriAc() { ileriAnahtar = ''; ileriSifirla(); if (!$('ileri').open) $('ileri').showModal(); $('ileri').scrollTop = 0; kartCiz(); ileriCiz(); }
$('i-hazirla').addEventListener('click', () => { const m = Cinar.ileriHazirla(); if (m) bilgi(m); yenile(); });
$('i-kotuye').addEventListener('click', () => { const m = Cinar.ileriKotuye(); if (m) bilgi(m); yenile(); });
$('i-konum-basla').addEventListener('click', () => gozAyari(true));
$('e-konum').addEventListener('click', () => gozAyari(true));
document.querySelectorAll('.i-birak').forEach((b) => onayli(b, () => { komut('ileriKapat'); ileriAnahtar = ''; }));
onayli($('i-sil'), () => { komut('ileriSonuc', 0); ileriAnahtar = ''; });
$('i-kullan').addEventListener('click', () => { komut('ileriSonuc', 1); ileriAnahtar = ''; });
$('ileri').addEventListener('close', () => { if (d.ileri?.asama === 'sonuc') komut('ileriSonuc', 1); ileriSifirla(); kartYeri(''); if ($('egitim').open) egitimCiz(); });
/** Görüntüler sayfada kalmaz. */
function ileriSifirla() { ileriKareAnahtar = ''; ileriSinirAnahtar = ''; ileriGrupAnahtar = ''; for (const k of ['i-kareler', 'i-sinir', 'i-davranislar']) $(k).replaceChildren(); }

/** Bölüm değişince pencere kendiliğinden açılır: kullanıcı o sırada çalışıyor ya da dağılıyordur. */
let ileriAsama = '';
function ileriIzle() {
  const a = d.ileri?.asama || '';
  if (a === ileriAsama) return;
  ileriAsama = a;
  if (['calisma', 'konum', 'hazir', 'kotu', 'etiket', 'sonuc'].includes(a)) ileriAc();
  else if (a === '') ileriSifirla();
}

// ---- Serbest eğitim ----

const AG_ADI = { belirtiler: 'Belirtiler', derin: 'Derin ağ', seyir: 'Seyir', ogrenci: 'Öğrenci', hareket: 'Hareket modeli' };
const SERBEST_HAL = { bekliyor: 'Yeni veri bekleniyor', sicak: 'Tablet sıcak', pil: 'Pil düşük', olcum: 'Ölçüm kapalı' };

/** Açıkken hiçbir şey sorulmaz, kendiliğinden pencere açılmaz. Durumu yalnız eğitim penceresindeki satırda görünür. */
function serbestCiz() {
  if (!$('egitim').open) return;
  const s = d.serbest;
  const hal = s.hal === 'egitiliyor' ? `${AG_ADI[s.model] || 'Model'} eğitiliyor${s.oran >= 0 ? `, %${s.oran}` : ''}` : SERBEST_HAL[s.hal];
  yaz('e-serbest-ozet', s.acik ? [sureYaz(s.sure), hal].filter(Boolean).join(', ') : 'Kapalı');
  yaz('e-serbest', s.acik ? 'Bitir' : 'Başlat');
}

let serbestEskiAnahtar = '';

/** Eski serbest eğitimlerin kayıtları. Pencere yenilenirken değişmeyen liste, silme onayıyla birlikte yerinde kalır. */
function serbestEskiCiz(hemen) {
  if (!kopruVar('egitimGecmisi')) return;
  const l = oku('egitimGecmisi').filter((x) => x.tur === 's');
  const anahtar = JSON.stringify(l);
  if (!hemen && anahtar === serbestEskiAnahtar) return;
  serbestEskiAnahtar = anahtar;
  $('e-serbest-eski').replaceChildren(...egitimSatirlari(l, 'serbest', (x) => `${x.isAdi}, ${x.yerAdi}`, () => serbestEskiCiz(true)));
}

$('e-serbest').addEventListener('click', () => {
  if (d.serbest.acik) komut('serbestBitir');
  else { const m = Cinar.serbestBasla(oku('isler').secili); if (m) bilgi(m); }
  yenile();
});

// ---- Göz ayarı ----

const GOZ_YERLERI = [[0.5, 0.5], [0.06, 0.07], [0.94, 0.07], [0.94, 0.9], [0.06, 0.9]];
let gozTur = 0;

/** konum: aynı noktalarla kamera konumu ölçülür, iki tur. */
function gozAyari(konum) {
  const m = konum ? Cinar.konumBasla() : Cinar.gozBasla();
  if (m) { bilgi(m); return; }
  for (const p of document.querySelectorAll('dialog[open]')) p.close();
  const yerler = konum ? [...GOZ_YERLERI, ...GOZ_YERLERI] : GOZ_YERLERI;
  $('goz').hidden = false;
  const tur = ++gozTur;
  const n = $('goz-nokta');
  const adim = (i) => {
    if (tur !== gozTur) return;
    if (i === yerler.length) {
      gozKapat();
      const h = konum ? Cinar.konumBitir() : Cinar.gozBitir();
      bilgi(h || (konum ? 'Konum optimize edildi' : 'Ekran alanı kaydedildi'));
      // Ölçüm olmadıysa eğitim yeniden ister.
      if (h) ileriAsama = '';
      yenile();
      return;
    }
    const [u, v] = yerler[i];
    Cinar.gozNokta(-1, -1);
    n.style.left = `${u * 100}%`;
    n.style.top = `${v * 100}%`;
    // Göz noktaya varana kadar beklenir.
    setTimeout(() => { if (tur === gozTur) Cinar.gozNokta(u, v); }, 900);
    setTimeout(() => adim(i + 1), 3300);
  };
  adim(0);
}

function gozKapat() { gozTur += 1; $('goz').hidden = true; }
function gozVazgec() { if ($('goz').hidden) return false; gozKapat(); Cinar.gozVazgec(); ileriAsama = ''; return true; }
$('goz-vazgec').addEventListener('click', gozVazgec);

// ---- Oyalayan uygulamalar ----

function uygulamalariCiz() {
  $('u-liste').replaceChildren(...oku('uygulamalar').map((u) => {
    const c = document.createElement('input');
    c.type = 'checkbox'; c.checked = u.oyalar;
    c.addEventListener('change', () => Cinar.uygulamaSec(u.paket, c.checked));
    return kutuOlustur('label', '', u.ad, c);
  }));
}

// ---- Geçmiş penceresi ----

function gecmisCiz() {
  const g = oku('gecmis', 7);
  const bugun = g.gunler[6].gun;
  $('g-hedef').hidden = !ayarlar.gunHedef;
  $('g-yanit-satir').hidden = !kopruVar('yanitListesi');
  haftaCiz($('g-hafta'), $('g-ipucu'), g.gunler, ayarlar.gunHedef * DK);
  $('g-satirlar').replaceChildren(...[...g.gunler].reverse().map((x) => satir([gunAdi(x.gun, bugun, true), sureYaz(x.masada), sureYaz(x.odak), sureYaz(x.disarida), sureYaz(x.enUzunOdak)])));
  $('g-derin-bolum').hidden = !g.derin.length;
  $('g-derin').replaceChildren(...g.derin.map(([b, sure, odak, ara]) => satir([`${gunAdi(new Date(b).setHours(0, 0, 0, 0), bugun, true)} ${saatYaz(b)}`, sureYaz(sure), sureYaz(odak), sureYaz(ara)])));
  haftayiCiz();
  $('g-saat-bolum').hidden = !saatCiz($('g-saat'), g.saatler);
  // Eğri 5 dakikalık dilimlerdir.
  let son = g.egri.length;
  while (son > 0 && g.egri[son - 1] < 0) son -= 1;
  const n = Math.max(6, son);
  $('g-egri-bolum').hidden = !cizgiCiz($('g-egri'), g.egri.slice(0, n), [[0, '0'], [Math.floor(n / 2), sureYaz(Math.floor(n / 2) * 5 * DK)], [n - 1, sureYaz(n * 5 * DK)]], g.omur / 5);
  yaz('g-omur', g.omur > 0 ? `Düşüş başlangıcı: ${g.omur}. dakika` : '');
  const nedenler = Object.entries(g.nedenler).sort((a, b) => b[1] - a[1]);
  $('g-neden-bolum').hidden = !nedenler.length;
  $('g-neden').replaceChildren(...nedenler.map(([ad, s]) => satir([ad, String(s)])));
  raporCiz();
}

// Oturumlar, günler ve ortamlar arası karşılaştırma, eğilim, örüntüler, seyir modeli.
function raporCiz() {
  const r = oku('rapor');
  const bugun = new Date().setHours(0, 0, 0, 0);
  const sayi = (x, b = 0) => (x === null || x === undefined ? '–' : Number(x).toFixed(b).replace('.', ','));
  const karsi = (g) => (g.cliff === null || g.oturum === 0 ? '–' : `${g.cliff > 0 ? 'daha iyi, ' : g.cliff < 0 ? 'daha kötü, ' : ''}${g.etki}`);
  const aralik = (g) => (g.alt === null ? '–' : `${sayi(g.alt)}–${sayi(g.ust)}`);
  $('g-oturum-bolum').hidden = !r.oturumlar.length;
  $('g-oturum').replaceChildren(...r.oturumlar.slice(0, 15).map((o) => satir([`${gunAdi(new Date(o.b).setHours(0, 0, 0, 0), bugun, true)} ${saatYaz(o.b)}`, sureYaz(o.masada),
    o.puan < 0 ? '–' : `${o.puan} (${o.p10}–${o.p90})`, String(o.dagilma), o.ortam + (o.kisi ? ', başka kişi olabilir' : '') + (o.degisim ? ', ortam değişti' : '')])));
  $('g-gunp-bolum').hidden = r.gunler.length < 2;
  $('g-gunp').replaceChildren(...r.gunler.map((g) => satir([g.ad, String(g.oturum), sayi(g.puan), aralik(g), karsi(g)])));
  $('g-ortam-bolum').hidden = !r.ortamlar.length;
  $('g-ortam').replaceChildren(...r.ortamlar.map((g) => satir([g.ad, sureYaz(g.masada), sayi(g.puan), sayi(g.dagilma, 1), r.ortamlar.length > 1 ? karsi(g) : '–'])));
  yaz('g-ortam-fark', r.ortamFarki.join('. '));
  const e = r.egilim;
  $('g-egilim-bolum').hidden = e.gun < 2;
  yaz('g-egilim', `${e.yon > 0 ? 'Odak puanı artıyor' : e.yon < 0 ? 'Odak puanı azalıyor' : 'Belirgin bir eğilim yok'}: ${e.gun} gün, günde ${sayi(e.egim, 2)} puan${e.ilk !== null ? `, ilk günler ${sayi(e.ilk)}, son günler ${sayi(e.son)}` : ''}.`);
  $('g-oruntu-bolum').hidden = !r.oruntuler.length;
  $('g-oruntu').replaceChildren(...r.oruntuler.map((o) => satir([o.ad, `%${o.oran}`, String(o.n)])));
  // Yöntemlerin sorulardaki isabeti: kim ne kadar dinleniyor, nerede yanılıyor.
  const k = r.kurul || { yanit: 0 };
  $('g-kurul-bolum').hidden = !k.uyeler || (!k.yanit && !k.uyeler.some((u) => u.kaynak));
  if (k.uyeler) {
    const pay = Math.round(k.pay * 100);
    const dn = ([d, n]) => (n ? `${d}/${n}` : '–');
    yaz('g-kurul-pay', `${k.yanit} yanıt, öneri %${100 - pay}, deneyim ${k.kapi ? `%${pay}` : 'kapalı'}${k.sinama ? `. Görmediği günlerde öneri %${Math.round(k.sinama.oneri * 100)}, kurul %${Math.round(k.sinama.kurul * 100)} (${k.sinama.n})` : ''}`);
    $('g-kurul').replaceChildren(...k.uyeler.map((u) => satir([u.ad, dn(u.odak), dn(u.dagilma), `%${Math.round(u.guven * 100)}`, (u.sustu ? 'susturuldu' : sayi(u.carpan, 2)) + (u.kaynak ? ` ${u.kaynak}` : ''),
      u.katki ? `${sayi(u.katki[0] * 100, 1)} (${sayi(u.katki[1] * 100, 1)} – ${sayi(u.katki[2] * 100, 1)})` : '–'])));
    $('g-kurul-oruntu').replaceChildren(...[...k.oruntuler, ...k.iliski].map((m) => { const li = document.createElement('li'); li.textContent = m; return li; }));
  }
  const s = r.seyir;
  const oran = ([d, n]) => (n ? `%${Math.round((d * 100) / n)} (${n})` : '–');
  const NEDEN = ['kabul edildi', 'az örnek', 'eskisi daha iyi', 'yarıda kaldı', 'veri yetmedi'];
  const TUR = ['', 'kısa', 'tam', 'ağır'];
  $('g-seyir').replaceChildren(...[
    ['Model', !s.var ? 'yok' : s.kisisel ? 'kişisel' : 'başlangıç modeli' + (s.egitiyor ? ', eğitiliyor' : '')],
    ...(s.kisisel ? [['Görmediği günlerde odak', oran(s.odak)], ['Görmediği günlerde dağılma', oran(s.dagilma)]] : []),
    ['Yanıtlar', `${s.yanit[0]} odak, ${s.yanit[1]} dağılma, ${s.yanit[2]} kısmen`],
    ['Karardaki payı', s.pay < 0 ? '–' : `%${s.pay}`],
    ['Hece arşivi', `${s.arsivGun} gün, ${s.arsivKb} KB`],
    ...s.gunluk.slice(0, 3).map(([z, tur, neden]) => [`${gunAdi(new Date(z).setHours(0, 0, 0, 0), bugun, true)} ${saatYaz(z)}`, `${TUR[tur]} eğitim, ${NEDEN[neden] || ''}`]),
  ].map(satir));
}

function haftayiCiz() {
  const { bu, gecen } = oku('hafta');
  const saat = (h) => (h.saat < 0 ? '–' : `${h.saat}.00`);
  const puan = (h) => (h.puan < 0 ? '–' : String(h.puan));
  const sure = (ad) => (h) => (h.masada > 0 ? sureYaz(h[ad]) : '–');
  const satirlar = [['Masada', sure('masada')], ['Odak', sure('odak')], ['En uzun odak', sure('enUzunOdak')], ...(bu.derin || gecen.derin ? [['Derin çalışma', (h) => (h.derin ? sureYaz(h.derin) : '–')]] : []), ['Odak puanı', puan], ['Dağılma, saatte', (h) => (h.masada >= SA ? (h.dagilma / (h.masada / SA)).toFixed(1).replace('.', ',') : '–')], ['Toparlanma', (h) => (h.toparlanma < 0 ? '–' : h.toparlanma < DK ? `${Math.round(h.toparlanma / 1000)} sn` : sureYaz(h.toparlanma))], ...(ayarlar.gunHedef ? [['Hedefe ulaşılan gün', (h) => String(h.hedefGunu)]] : []), ['En iyi saat', saat]];
  $('g-karsi-bolum').hidden = !(bu.masada > 0 || gecen.masada > 0);
  $('g-karsi').replaceChildren(...satirlar.map(([ad, f]) => satir([ad, f(bu), f(gecen)])));
  $('g-is-bolum').hidden = !bu.isler.length;
  $('g-is').replaceChildren(...bu.isler.map(([ad, dk, p]) => satir([ad, sureYaz(dk * DK), p < 0 ? '–' : String(p)])));
}

function satir(hucreler) {
  const tr = document.createElement('tr');
  hucreler.forEach((m, i) => {
    const h = document.createElement(i ? 'td' : 'th');
    if (!i) h.scope = 'row';
    h.textContent = m;
    tr.append(h);
  });
  return tr;
}

// ---- Yanıtlar ----

/** Sıra, köprüdeki etiket numarasıdır. */
const YANIT_ADI = ['Çalışıyordum', 'Kısmen', 'Dalmıştım'];
const YANIT_TURU = { soru: 'soru', uyari: 'uyarı', kendi: 'kendin', sonradan: 'sonradan', aralik: 'aralık' };
let yanitSayfasi = 0;
/** Düğmeleri açık duran satırın kimliği. */
let yanitAcik = '';
let yanitBekleme = 0;
let yanitDegisti = false;

function yanitCiz() {
  clearTimeout(yanitBekleme);
  if (!$('yanitlar').open) return;
  const y = oku('yanitListesi', yanitSayfasi);
  if (y.hata) yanitBekleme = setTimeout(yanitCiz, 2000); else yanitSayfasi = y.sayfa;
  yaz('y-durum', y.hata || (y.toplam ? '' : 'Yanıt yok'));
  $('y-durum').hidden = !$('y-durum').textContent;
  $('y-liste').replaceChildren(...y.satirlar.map(yanitSatiri));
  $('y-sayfalar').hidden = y.sayfaSayisi < 2;
  yaz('y-no', `${y.sayfa + 1}/${y.sayfaSayisi}`);
  $('y-yeni').disabled = y.sayfa <= 0;
  $('y-eski').disabled = y.sayfa >= y.sayfaSayisi - 1;
}

function yanitSatiri(x) {
  const aralik = x.tur === 'aralik';
  const yazi = kutuOlustur('span', '', aralik ? `${gunSaat(x.bas)} – ${saatYaz(x.son)}` : gunSaat(x.an),
    kutuOlustur('small', '', [x.isAdi, x.yerAdi, YANIT_TURU[x.tur], aralik && x.adet ? `${x.adet} an` : ''].filter(Boolean).join(', ')));
  const deger = kutuOlustur('span', '', YANIT_ADI[x.etiket] || '');
  if (x.neden) { yazi.append(kutuOlustur('small', '', x.neden)); return kutuOlustur('div', 'satir', yazi, deger); }
  const b = kutuOlustur('button', 'satir', yazi, deger);
  b.type = 'button';
  const kutu = kutuOlustur('div', 'yanit', b);
  const ac = () => { b.setAttribute('aria-expanded', 'true'); kutu.append(yanitDugmeleri(x)); };
  b.setAttribute('aria-expanded', 'false');
  b.addEventListener('click', () => {
    const acik = b.getAttribute('aria-expanded') === 'true';
    $('y-liste').querySelectorAll('[aria-expanded="true"]').forEach((e) => { e.setAttribute('aria-expanded', 'false'); e.nextSibling.remove(); });
    yanitAcik = acik ? '' : x.kimlik;
    if (!acik) { ac(); kutu.scrollIntoView({ block: 'nearest' }); }
  });
  if (x.kimlik === yanitAcik) ac();
  return kutu;
}

function yanitDugmeleri(x) {
  // Her düzeltmeden sonra kimlikler değişir, liste yeniden okunur.
  const yap = (is) => uzun([...e.children], () => { const m = is(); if (m) bilgi(m); else { yanitAcik = ''; yanitDegisti = true; } yanitCiz(); });
  const e = kutuOlustur('div', 'yanit-sec', ...YANIT_ADI.flatMap((ad, n) => {
    if (x.tur === 'aralik' && n === 1) return [];
    const b = dugme(ad, 'yan kucuk', () => { if (n !== x.etiket) yap(() => Cinar.yanitDuzelt(x.kimlik, n)); });
    b.setAttribute('aria-pressed', String(n === x.etiket));
    return [b];
  }), silDugmesi(() => yap(() => Cinar.yanitSil(x.kimlik))));
  return e;
}

$('g-yanit').addEventListener('click', () => {
  yanitSayfasi = 0; yanitAcik = ''; yanitDegisti = false;
  $('y-liste').replaceChildren();
  $('y-sayfalar').hidden = true;
  yaz('y-durum', '');
  $('yanitlar').showModal();
  setTimeout(yanitCiz, 30);
});
for (const [id, adim] of [['y-yeni', -1], ['y-eski', 1]]) $(id).addEventListener('click', () => { yanitSayfasi = Math.max(0, yanitSayfasi + adim); yanitAcik = ''; yanitCiz(); $('yanitlar').scrollTop = 0; });
$('yanitlar').addEventListener('close', () => { clearTimeout(yanitBekleme); $('y-liste').replaceChildren(); if (yanitDegisti && $('gecmis').open) gecmisCiz(); });

// ---- Geçmişte bir aralık ----

const ARALIK_ENCOK = 30 * DK;
/** Seçilen başlangıç ve bitiş, ms. */
let aralik = [0, 0];
const saatDegeri = (z) => { const s = new Date(z); return [s.getHours(), s.getMinutes()].map((n) => String(n).padStart(2, '0')).join(':'); };

/** Aralık hep bugünün içinde, bitmiş ve geçerli uzunluktadır. Biri değişince öteki ancak gerekiyorsa kayar. */
function aralikKur(bas, son, sonSecildi) {
  const gun = new Date(d.t).setHours(0, 0, 0, 0);
  const simdi = Math.floor(d.t / DK) * DK;
  const sure = Math.max(DK, aralik[1] - aralik[0]);
  const gecerli = (s) => s >= DK && s <= ARALIK_ENCOK;
  let b = bas; let s = Math.min(son, simdi);
  if (sonSecildi) {
    s = Math.max(s, gun + DK);
    if (!gecerli(s - b)) b = Math.max(gun, s - sure);
  } else {
    if (b > simdi - DK) b = Math.max(gun, simdi - sure);
    if (!gecerli(s - b)) s = Math.min(b + sure, simdi);
  }
  aralik = [b, s];
  $('c-bas').value = saatDegeri(b);
  $('c-son').value = saatDegeri(s);
  yaz('c-sure', sureYaz(s - b));
}

function aralikAc(z) {
  const bul = (l) => l.find(([b, s]) => z >= b && z < s);
  const uclar = ([b, s]) => `${saatYaz(b)} – ${saatYaz(s)}, ${sureYaz(s - b)}`;
  const parca = (masada) => bul(d.bugun.parcalar.filter((x) => (x[0] === 'm') === masada).map(([, b, s]) => [b, s]));
  $('c-ozet').replaceChildren(...[['Masada', parca(true)], ['Dışarıda', parca(false)], ['Odak', ayarlar.dikkat && bul(d.bugun.odaklar)]].filter((x) => x[1]).map(([ad, x]) => satir([ad, uclar(x)])));
  const bas = Math.floor(z / (5 * DK)) * 5 * DK;
  aralik = [bas, bas + 10 * DK];
  aralikKur(...aralik, false);
  $('aralik').showModal();
}

for (const [id, n] of [['c-bas', 0], ['c-son', 1]]) $(id).addEventListener('change', (e) => {
  const [s, k] = e.target.value.split(':').map(Number);
  const yeni = [...aralik];
  if (e.target.value) yeni[n] = new Date(d.t).setHours(s, k, 0, 0);
  aralikKur(...yeni, n === 1);
});
$('c-form').addEventListener('submit', (e) => e.preventDefault());
for (const [id, etiket] of [['c-dalgin', 2], ['c-calisma', 0]]) $(id).addEventListener('click', () => uzun([$('c-dalgin'), $('c-calisma')], () => {
  const s = JSON.parse(Cinar.araligaEtiket(String(aralik[0]), String(aralik[1]), etiket));
  if (s.hata || !s.kimlik) { bilgi(s.hata || 'Kayıt yok'); return; }
  $('aralik').close();
  // An olmasa da hece ya da öğrenci kaydı etiketlenmiş olabilir.
  bilgi(s.an ? `${s.an} an etiketlendi` : 'Etiketlendi');
}));
$('cizelge').addEventListener('click', (e) => {
  if (!seritUclari) return;
  if (!kopruVar('araligaEtiket')) { if (e.target.dataset.bilgi) bilgi(e.target.dataset.bilgi); return; }
  const k = $('serit').getBoundingClientRect();
  const [bas, son] = seritUclari;
  // Klavyeyle basılınca yer yoktur, son dakikalar seçilir.
  aralikAc(e.detail ? Math.min(d.t, bas + Math.max(0, Math.min(1, (e.clientX - k.left) / k.width)) * (son - bas)) : d.t - 10 * DK);
});

// ---- Ayarlar penceresi ----

const formlar = document.querySelectorAll('form[data-ayar]');
const alanlari = () => [...formlar].flatMap((f) => [...f.elements]).filter((e) => e.name);

function ayarlariYenile() {
  ayarlar = oku('ayarlar');
  for (const el of alanlari()) {
    const v = ayarlar[el.name];
    if (el.type === 'checkbox') { el.checked = v; continue; }
    // Eğitimden gelen süre listede yoksa eklenir.
    if (el.name === 'dusunmeSn' && ![...el.options].some((o) => o.value === String(v))) el.add(new Option(`${v} sn`, String(v)), 1);
    el.value = String(v);
  }
  sahne.sakin = ayarlar.sakin;
  derinSahne.sakin = ayarlar.sakin;
  ayaraBagli();
}

function ayaraBagli() {
  const ac = (ad, acik) => { document.querySelector(`form[data-ayar] [name="${ad}"]`).disabled = !acik; };
  for (const ad of ['ogrenme', 'duyarlilik', 'ekranUyari', 'sesUyari', 'uyariArasi', 'telefon', 'uygulamaTani', 'yakinlik', 'bakisSn', 'dusunmeSn', 'sabirSn']) ac(ad, ayarlar.dikkat);
  for (const ad of ['sesTuru', 'sesDuzeyi']) ac(ad, ayarlar.dikkat && ayarlar.sesUyari);
  ac('sor', ayarlar.dikkat && ayarlar.ekranUyari);
  for (const el of document.querySelectorAll('[data-dikkat]')) el.hidden = !ayarlar.dikkat;
  for (const b of document.querySelectorAll('[data-izin]')) b.hidden = !ayarlar[b.dataset.ayari] || Cinar.izin(b.dataset.izin);
  $('a-pil').hidden = Cinar.izin('pil');
  $('a-uygulamalar').hidden = !ayarlar.uygulamaTani || !Cinar.izin('kullanim');
  hatirlatCiz();
}

/** Sıra, hatirlatGun'deki bitlerin sırasıdır. */
const GUNLER = [['Pzt', 'Pazartesi'], ['Sal', 'Salı'], ['Çar', 'Çarşamba'], ['Per', 'Perşembe'], ['Cum', 'Cuma'], ['Cmt', 'Cumartesi'], ['Paz', 'Pazar']];
$('a-gunler').append(...GUNLER.map(([kisa, ad], n) => {
  const b = dugme(kisa, '', () => ayarla('hatirlatGun', ayarlar.hatirlatGun ^ (1 << n)));
  b.setAttribute('aria-label', ad);
  return b;
}));
function hatirlatCiz() {
  $('a-hatirlat-bolum').hidden = ayarlar.hatirlat === undefined;
  $('a-hatirlat').hidden = !ayarlar.hatirlat;
  [...$('a-gunler').children].forEach((b, n) => b.setAttribute('aria-pressed', String(!!(ayarlar.hatirlatGun & (1 << n)))));
  const dk = ayarlar.hatirlatDk || 0;
  $('a-saat').value = [Math.floor(dk / 60), dk % 60].map((n) => String(n).padStart(2, '0')).join(':');
}
$('a-saat').addEventListener('change', (e) => {
  const [s, k] = e.target.value.split(':').map(Number);
  if (e.target.value) ayarla('hatirlatDk', s * 60 + k); else hatirlatCiz();
});

function kopyalariCiz() {
  if (!kopruVar('kopyalar') || !$('ayarlar').open) return;
  const l = oku('kopyalar');
  $('a-kopya-bolum').hidden = !l.length;
  $('a-kopyalar').replaceChildren(...l.map((k) => {
    const mb = k.boy / 1_048_576;
    const s = kutuOlustur('div', 'satir', kutuOlustur('span', '', k.tur === 'geri' ? 'Dönüş öncesi' : `Sürüm ${k.kod} öncesi`,
      kutuOlustur('small', '', [k.z > 0 ? gunSaat(k.z) : '', mb < 1 ? '<1 MB' : `${Math.round(mb)} MB`].filter(Boolean).join(', ')), ...(k.engel ? [kutuOlustur('small', '', k.engel)] : [])));
    const yap = (is) => uzun([...s.querySelectorAll('button')], () => { const m = is(); if (m) bilgi(m); });
    if (!k.engel) s.append(onayDugmesi('Dön', () => yap(() => Cinar.kopyayaDon(k.ad))));
    s.append(silDugmesi(() => yap(() => { const m = Cinar.kopyaSil(k.ad); kopyalariCiz(); return m; })));
    return s;
  }));
}

const IZINLI = { yuzen: 'ustIzin', uygulamaTani: 'kullanimIzin', rahatsiz: 'sessizIzin', hatirlat: 'bildirimIzin' };
for (const form of formlar) {
  form.addEventListener('submit', (e) => e.preventDefault());
  form.addEventListener('change', (e) => {
    const el = e.target;
    if (!(el.name in ayarlar)) return;
    ayarla(el.name, el.type === 'checkbox' ? el.checked : typeof ayarlar[el.name] === 'number' ? Number(el.value) : el.value);
    if (el.checked && IZINLI[el.name]) komut(IZINLI[el.name]);
  });
}

function ayarla(ad, deger) {
  ayarlar[ad] = deger;
  Cinar.ayarYaz(JSON.stringify({ [ad]: deger }));
  sahne.sakin = ayarlar.sakin;
  derinSahne.sakin = ayarlar.sakin;
  ayaraBagli();
  seritAnahtar = '';
  yenile();
}

// ---- Pencereler ve düğmeler ----

for (const p of document.querySelectorAll('dialog')) {
  p.querySelector('.kapat').addEventListener('click', () => p.close());
  p.addEventListener('click', (e) => { if (e.target === p) p.close(); });
  p.addEventListener('close', onaylariSil);
}

function dikkatAc() {
  if (d.ileri) { ileriAc(); return; }
  if (d.dikkat.ogretim) { egitimAc(); return; }
  alanZamani = 0;
  dikkatSayilari();
  $('dikkat').showModal();
  yenile();
}

$('odak').addEventListener('click', dikkatAc);
$('a-dikkat').addEventListener('click', dikkatAc);
$('a-gecmis').addEventListener('click', () => { gecmisCiz(); $('gecmis').showModal(); });
$('a-ayarlar').addEventListener('click', () => { ayarlariYenile(); $('yukle-sec').hidden = true; $('ayarlar').showModal(); setTimeout(kopyalariCiz, 30); });
$('a-yukle').addEventListener('click', () => { $('yukle-sec').hidden = !$('yukle-sec').hidden; });
$('a-isler').addEventListener('click', () => { isleriCiz(); $('isler').showModal(); });
function egitimAc() { ayarlariYenile(); $('egitim').showModal(); egitimCiz(); }

$('d-egitim').addEventListener('click', egitimAc);
$('d-goz').addEventListener('click', () => gozAyari(false));
$('a-uygulamalar').addEventListener('click', () => { uygulamalariCiz(); $('uygulamalar').showModal(); });
$('a-onizleme').addEventListener('click', () => ayarla('onizleme', !ayarlar.onizleme));

for (const b of document.querySelectorAll('[data-komut]')) {
  b.addEventListener('click', () => {
    komut(b.dataset.komut, Number(b.dataset.deger || 0));
    if (b.dataset.komut === 'yanit') { bilgi('Kaydedildi'); setTimeout(dikkatSayilari, 300); }
    if (b.dataset.komut === 'atla') alanZamani = 0;
  });
}

// Geri alınamayan işler ikinci dokunuşta yapılır.
function onaylariSil() {
  for (const b of document.querySelectorAll('.emin')) { b.classList.remove('emin'); b.textContent = b.dataset.ad; }
}
for (const b of document.querySelectorAll('[data-onay]')) onayli(b, () => { komut(b.dataset.onay); setTimeout(kopyalariCiz, 600); });

// ---- Kotlin'in çağırdıkları ----

let bilgiZamanlayici = 0;

function bilgi(metin) {
  const el = $('bilgi');
  el.textContent = metin;
  // Yeniden açmak kutuyu açık pencerenin de üstüne taşır.
  if (el.matches(':popover-open')) el.hidePopover();
  el.showPopover();
  clearTimeout(bilgiZamanlayici);
  bilgiZamanlayici = setTimeout(() => el.hidePopover(), 3500);
}

function izinYok(kalici) {
  const kapat = () => { yerelKart = null; kartCiz(); };
  yerelKart = {
    anahtar: `i${Date.now()}`, baslik: 'Kamera izni kapalı', metin: 'Ölçüm için kamera izni gerekli.', kapat,
    dugmeler: [['İzin ver', () => { kapat(); komut(kalici ? 'izinAyari' : 'basla'); }]],
  };
  yenile();
}

function geri() {
  if (gozVazgec()) return true;
  const p = [...document.querySelectorAll('dialog[open]')].pop();
  if (p) p.close();
  return !!p || !!d.derin;
}

// ---- Döngüler ----

function yenile() {
  d = oku('durum');
  document.body.dataset.durum = d.durum;
  if (!!d.derin !== derinHali) derinGec(!!d.derin);
  derinIlk = false;
  derinCiz();
  ustCiz();
  odakCiz();
  kartCiz();
  dugmeleriCiz();
  altCiz();
  seritCiz();
  onizlemeCiz();
  dikkatCiz();
  egitimIlerle();
  egitimDurumuCiz();
  agIlerle();
  fotoCiz();
  ileriIzle();
  ileriCiz();
  serbestCiz();
  yerlesimiOlc();
}

(function dongu() {
  // Tek bir hata ekranı dondurmasın: döngü her durumda sürer.
  try { if (document.visibilityState === 'visible' && d) yenile(); } finally { setTimeout(dongu, $('foto').open ? 200 : $('dikkat').open ? 350 : document.querySelector('dialog[open]') ? 500 : 1020 - Date.now() % 1000); }
}());
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') { ayaraBagli(); if ($('derin-kur').open) derinKurCiz(); yenile(); } else gozVazgec(); });

let sonDokunus = Date.now();
addEventListener('pointerdown', () => { sonDokunus = Date.now(); }, { passive: true });

function cizimDongusu(z) {
  // Bir süre dokunulmadıysa sahne daha seyrek çizilir. Arada işlemci uyur.
  setTimeout(() => requestAnimationFrame(cizimDongusu), ayarlar.sakin ? 500 : Date.now() - sonDokunus > 60_000 ? 150 : derinHali ? 60 : 40);
  // Toprağın altındayken yukarıdaki sahne çizilmez.
  if (!$('derin').hidden) { derinSahne.olcule(innerWidth, innerHeight); derinSahne.ciz(z); }
  if (!derinHali) sahne.ciz(z);
}

ayarlariYenile();
yenile();
document.fonts?.ready.then(yerlesimiOlc);
requestAnimationFrame(cizimDongusu);

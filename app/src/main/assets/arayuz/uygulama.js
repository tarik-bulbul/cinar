// uygulama.js: ölçümü yapan Kotlin çekirdeğinden durumu okur, ekrana çizer, dokunuşları komuta çevirir.

const $ = (id) => document.getElementById(id);
const oku = (ad, ...d) => JSON.parse(Cinar[ad](...d));
const komut = (ad, deger = 0) => { Cinar.komut(ad, deger); setTimeout(yenile, 60); setTimeout(yenile, 400); };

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
  if (d.sorun) return d.sorun;
  if (d.mola > 0) return 'Mola';
  if (d.durum === 'masada') return d.kayip ? 'Masada, görünmüyorsun' : 'Masada';
  if (d.durum === 'disarida') return 'Dışarıda';
  if (d.durum === 'araniyor') return 'Aranıyor';
  if (d.durum === 'duraklatildi') return 'Duraklatıldı';
  return 'Bugün masada';
}

let sonSure = '';
let sonMesaj = null;

function ustCiz() {
  yaz('durum', durumYazisi());
  const ms = d.mola > 0 ? d.mola + 999 : d.durum === 'masada' ? d.seri : d.durum === 'disarida' ? d.disarida : d.durum === 'araniyor' ? 0 : d.bugun.masada;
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

function odakCiz() {
  const k = d.dikkat;
  const el = $('odak');
  el.hidden = k.evre === 'kapali' || d.mola > 0 || d.durum !== 'masada';
  if (el.hidden) return;
  const yuzYok = k.evre === 'olcemiyor' || (k.evre === 'ogreniyor' && k.yuz < 0.3 && d.seri > 60_000);
  let ad = 'Odak'; let deger = '–'; let dolu = 0;
  if (yuzYok) { ad = 'Yüz görünmüyor'; deger = ''; }
  if (k.evre === 'ogreniyor') {
    if (!yuzYok) ad = 'Öğreniyor';
    dolu = k.ogrenme;
    deger = `${Math.floor(k.ogrenme * ayarlar.ogrenme)}/${ayarlar.ogrenme} dk`;
  } else if (k.evre === 'olcuyor' && k.puan >= 0) {
    deger = String(k.puan);
    dolu = k.puan / 100;
  }
  yaz('odak-ad', ad);
  yaz('odak-deger', deger);
  $('odak-dolu').style.width = `${Math.round(dolu * 100)}%`;
  el.classList.toggle('ogreniyor', k.evre === 'ogreniyor');
  el.classList.toggle('dagildi', k.evre === 'olcuyor' && k.puan >= 0 && !k.odakta);
}

// ---- Uyarı ve değerlendirme kartı ----

let kartAnahtar = '';

function kartCiz() {
  let k = null;
  if (d.uyari) {
    const u = d.uyari;
    k = {
      anahtar: `u${u.z}`, baslik: u.baslik, metin: `${u.metin}${/[.!?]$/.test(u.metin) ? '' : '.'} ${u.oneri}`, kapat: () => komut('yanit', 2),
      dugmeler: u.sorulur
        ? [['Mola ver', () => komut('mola')], ['Dalmıştım', () => komut('yanit', 1)], ['Çalışıyordum', () => komut('yanit', 0)]]
        : [['Mola ver', () => komut('mola')], ['Sonra', () => komut('yanit', 2)]],
    };
  } else if (yerelKart) {
    k = yerelKart;
  } else if (d.degerlendirme && d.durum !== 'masada') {
    const g = d.degerlendirme;
    k = {
      anahtar: `d${g.sure}`, baslik: 'Odağın nasıldı?', metin: `${sureYaz(g.sure)}, ölçülen puan ${g.puan}`, kapat: () => komut('degerlendir', -1), esit: true,
      dugmeler: [['Dağınık', () => komut('degerlendir', 0)], ['Orta', () => komut('degerlendir', 1)], ['İyi', () => komut('degerlendir', 2)]],
    };
  }
  const anahtar = k ? k.anahtar : '';
  if (anahtar === kartAnahtar) return;
  kartAnahtar = anahtar;
  $('kart').hidden = !k;
  document.body.classList.toggle('kartli', !!k);
  if (!k) return;
  yaz('kart-baslik', k.baslik);
  yaz('kart-metin', k.metin);
  $('kart-kapat').onclick = k.kapat;
  $('kart-dugmeler').replaceChildren(...k.dugmeler.map(([ad, is], i) => dugme(ad, i || k.esit ? 'yan' : 'ana', is)));
}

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
  const liste = {
    hazirlik: () => [Object.assign(dugme('Hazırlanıyor', 'ana', () => {}), { disabled: true })],
    bosta: () => [dugme('Başlat', 'ana', () => { yerelKart = null; komut('basla'); })],
    duraklatildi: () => [dugme('Devam et', 'ana', () => komut('devam')), durdur()],
    mola: () => [dugme('Molayı bitir', 'ana', () => komut('molaBitir')), durdur()],
    calisiyor: () => [dugme('Mola', 'yan', () => komut('mola')), dugme('Duraklat', 'yan', () => komut('duraklat')), durdur()],
  };
  $('dugmeler').replaceChildren(...liste[anahtar]());
}

let seritAnahtar = '';

function seritCiz() {
  const p = d.bugun.parcalar;
  const o = d.bugun.odaklar;
  const anahtar = `${p.length}/${o.length}/${Math.floor(d.t / 15_000)}`;
  if (anahtar === seritAnahtar) return;
  seritAnahtar = anahtar;
  if (!p.length) {
    $('serit').replaceChildren();
    $('serit-odak').replaceChildren();
    yaz('serit-aralik', 'Bugün');
    return;
  }
  const bas = p[0][1];
  const son = Math.max(d.t, bas + 30 * DK);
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
  yaz('serit-aralik', `Bugün ${saatYaz(bas)} – ${saatYaz(d.t)}`);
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
  else if (k.evre === 'ogreniyor') m = gorunuyor || d.seri < 60_000 ? `Öğreniyor, ${Math.floor(k.ogrenme * ayarlar.ogrenme)}/${ayarlar.ogrenme} dk` : 'Yüz görünmüyor';
  else if (k.evre === 'olcemiyor' || !gorunuyor) m = 'Yüz görünmüyor';
  else m = KONUM[k.konum];
  if (olcuyor && k.suren >= DK) m += `, ${sureYaz(k.suren)} odak`;
  yaz('d-durum', m);
  if (d.t - alanZamani > 4000) { alanZamani = d.t; alan = oku('alan'); }
  $('harita').hidden = !alan && k.evre === 'kapali';
  haritaCiz($('harita'), alan, d.durum === 'masada' && gorunuyor && k.evre !== 'kapali' ? k : null);
  $('son-saat').hidden = !cizgiCiz($('son-saat'), k.puanlar, [[0, `${k.puanlar.length} dk önce`], [k.puanlar.length - 1, 'şimdi']], 0);
  for (const b of $('dikkat').querySelectorAll('[data-komut="yanit"]')) b.disabled = !olcuyor;
  $('d-ogren').disabled = d.durum === 'bosta' || k.evre === 'kapali';
  $('d-atla').hidden = !(k.evre === 'ogreniyor' && k.sonVar);
}

function dikkatSayilari() {
  const g = oku('gecmis', 1);
  const [toplam, yerinde, yersiz] = g.uyari;
  yaz('d-uyari', String(toplam));
  yaz('d-yerinde', String(yerinde));
  yaz('d-yersiz', String(yersiz));
  yaz('d-ornek', String(g.yanit));
}

// ---- Geçmiş penceresi ----

function gecmisCiz() {
  const g = oku('gecmis', 7);
  const bugun = g.gunler[6].gun;
  haftaCiz($('g-hafta'), $('g-ipucu'), g.gunler);
  $('g-satirlar').replaceChildren(...[...g.gunler].reverse().map((x) => satir([gunAdi(x.gun, bugun, true), sureYaz(x.masada), sureYaz(x.odak), sureYaz(x.disarida), sureYaz(x.enUzunOdak)])));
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

// ---- Ayarlar penceresi ----

const form = $('form');

function ayarlariYenile() {
  ayarlar = oku('ayarlar');
  for (const el of form.elements) {
    if (!el.name) continue;
    if (el.type === 'checkbox') el.checked = ayarlar[el.name];
    else el.value = String(ayarlar[el.name]);
  }
  sahne.sakin = ayarlar.sakin;
  ayaraBagli();
}

function ayaraBagli() {
  const ac = (ad, acik) => { form.elements[ad].disabled = !acik; };
  for (const ad of ['ogrenme', 'duyarlilik', 'ekranUyari', 'sesUyari', 'uyariArasi', 'telefon', 'yakinlik']) ac(ad, ayarlar.dikkat);
  for (const ad of ['sesTuru', 'sesDuzeyi']) ac(ad, ayarlar.dikkat && ayarlar.sesUyari);
  for (const el of document.querySelectorAll('[data-dikkat]')) el.hidden = !ayarlar.dikkat;
}

form.addEventListener('submit', (e) => e.preventDefault());
form.addEventListener('change', (e) => {
  const el = e.target;
  if (!(el.name in ayarlar)) return;
  ayarla(el.name, el.type === 'checkbox' ? el.checked : typeof ayarlar[el.name] === 'number' ? Number(el.value) : el.value);
  if (el.name === 'yuzen' && el.checked) komut('ustIzin');
});

function ayarla(ad, deger) {
  ayarlar[ad] = deger;
  Cinar.ayarYaz(JSON.stringify({ [ad]: deger }));
  sahne.sakin = ayarlar.sakin;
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
  alanZamani = 0;
  dikkatSayilari();
  $('dikkat').showModal();
  yenile();
}

$('odak').addEventListener('click', dikkatAc);
$('a-dikkat').addEventListener('click', dikkatAc);
$('a-gecmis').addEventListener('click', () => { gecmisCiz(); $('gecmis').showModal(); });
$('a-ayarlar').addEventListener('click', () => { ayarlariYenile(); $('ayarlar').showModal(); });
$('a-onizleme').addEventListener('click', () => ayarla('onizleme', !ayarlar.onizleme));
for (const s of ['serit', 'serit-odak']) $(s).addEventListener('click', (e) => { if (e.target.dataset.bilgi) bilgi(e.target.dataset.bilgi); });

for (const b of document.querySelectorAll('[data-komut]')) {
  b.addEventListener('click', () => {
    komut(b.dataset.komut, Number(b.dataset.deger || 0));
    if (b.dataset.komut === 'yanit') { bilgi('Kaydedildi'); setTimeout(dikkatSayilari, 300); }
    if (b.dataset.komut === 'ogren') alanZamani = 0;
  });
}

// Geri alınamayan işler ikinci dokunuşta yapılır.
function onaylariSil() {
  for (const b of document.querySelectorAll('[data-onay].emin')) { b.classList.remove('emin'); b.textContent = b.dataset.ad; }
}
for (const b of document.querySelectorAll('[data-onay]')) {
  b.dataset.ad = b.textContent;
  b.addEventListener('click', () => {
    if (b.classList.contains('emin')) { onaylariSil(); komut(b.dataset.onay); return; }
    onaylariSil();
    b.classList.add('emin');
    b.textContent = 'Silmek için tekrar dokun';
  });
}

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
  const p = document.querySelector('dialog[open]');
  if (p) p.close();
  return !!p;
}

// ---- Döngüler ----

function yenile() {
  d = oku('durum');
  document.body.dataset.durum = d.durum;
  ustCiz();
  odakCiz();
  kartCiz();
  dugmeleriCiz();
  altCiz();
  seritCiz();
  onizlemeCiz();
  dikkatCiz();
  yerlesimiOlc();
}

(function dongu() {
  if (document.visibilityState === 'visible' && d) yenile();
  setTimeout(dongu, $('dikkat').open ? 350 : 500);
}());
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') yenile(); });

let sonCizim = 0;
function cizimDongusu(z) {
  requestAnimationFrame(cizimDongusu);
  if (z - sonCizim < (ayarlar.sakin ? 500 : 45)) return;
  sonCizim = z;
  sahne.ciz(z);
}

ayarlariYenile();
yenile();
document.fonts?.ready.then(yerlesimiOlc);
requestAnimationFrame(cizimDongusu);

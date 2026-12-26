// sw.js: programı ve yapay zekâ modelini tablette saklar. Böylece internetsiz de açılır.
// Dosyalarda değişiklik yaparsan SURUM sayısını bir artır.

const SURUM = 1;
const YEREL = `cinar-yerel-${SURUM}`;
const DIS = 'cinar-dis-tasks-1.5.0';

const DOSYALAR = [
  './', 'index.html', 'stil.css', 'uygulama.js', 'takip.js', 'kamera.js', 'agac.js', 'depo.js', 'mesajlar.js',
  'manifest.webmanifest', 'ikon-192.png', 'ikon-512.png', 'yazi-normal.woff', 'yazi-kalin.woff',
];

// Bu adreslerin sürümü sabittir. Bir kez inen dosya bir daha indirilmez.
const disMi = (u) => (u.hostname === 'cdn.jsdelivr.net' && u.pathname.includes('@mediapipe/'))
  || u.pathname.endsWith('.tflite');

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(YEREL)
    .then((c) => c.addAll(DOSYALAR.map((d) => new Request(d, { cache: 'reload' }))))
    .then(() => self.skipWaiting()));
});

self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys()
    .then((adlar) => Promise.all(adlar
      .filter((a) => a.startsWith('cinar-') && a !== YEREL && a !== DIS)
      .map((a) => caches.delete(a))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', (e) => {
  if (e.request.method !== 'GET') return;
  const u = new URL(e.request.url);
  if (disMi(u)) e.respondWith(disDosya(e.request.url));
  else if (u.origin === location.origin) e.respondWith(yerelDosya(e.request));
});

async function disDosya(adres) {
  const c = await caches.open(DIS);
  const eldeki = await c.match(adres);
  if (eldeki) return eldeki;
  const yanit = await fetch(adres, { mode: 'cors', credentials: 'omit' });
  if (yanit.ok) await c.put(adres, yanit.clone());
  return yanit;
}

// Önce internet, olmazsa tabletteki kopya.
async function yerelDosya(istek) {
  const c = await caches.open(YEREL);
  try {
    const yanit = await fetch(istek);
    if (yanit.ok) await c.put(istek, yanit.clone());
    return yanit;
  } catch {
    return (await c.match(istek, { ignoreSearch: true })) || (await c.match('./')) || Response.error();
  }
}

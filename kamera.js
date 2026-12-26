// kamera.js: kamerayı açar, yerel yapay zekâ modeliyle karede insan arar.
// Görüntü hiçbir yere kaydedilmez ve gönderilmez. Kare işlenir, unutulur.

const KUTUPHANE = 'https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@1.5.0';
const MODELLER = [
  'https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0/resolve/main/efficientdet_lite0_int8.tflite',
  'https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/int8/1/efficientdet_lite0.tflite',
];

const EN_DUSUK_PUAN = 0.12;   // model bunun altını hiç bildirmez
const KENAR = 480;            // modele verilen karenin uzun kenarı

// Kişi sayılmak için gereken en az puan. Denemede yüz görünürken 0,87, yalnız gövde görünürken 0,30 çıktı.
export const HASSASIYET = { dusuk: 0.45, orta: 0.25, yuksek: 0.18 };
export const UZAKLIK = { yakin: 0.14, orta: 0.06, uzak: 0.02 };   // kişinin karede kapladığı en az alan

export class Kamera {
  constructor(video) {
    this.video = video;
    this.akis = null;
    this.bulucu = null;
    this.modelVerisi = null;
    this.sonKare = 0;
    this.hataSayisi = 0;
    this.kare = document.createElement('canvas');
    this.kareCizim = this.kare.getContext('2d');
    this.isikTuvali = document.createElement('canvas');
    this.isikTuvali.width = 16;
    this.isikTuvali.height = 12;
    this.isikCizim = this.isikTuvali.getContext('2d', { willReadFrequently: true });
  }

  async ac(yon) {
    if (!navigator.mediaDevices?.getUserMedia) {
      const e = new Error('guvenli-baglam');
      e.name = 'GuvenliBaglamHatasi';
      throw e;
    }
    this.kapat();
    this.akis = await navigator.mediaDevices.getUserMedia({
      audio: false,
      video: { facingMode: yon, width: { ideal: 640 }, height: { ideal: 480 }, frameRate: { ideal: 10, max: 30 } },
    });
    this.video.srcObject = this.akis;
    await this.video.play();
    this.#kareleriIzle(this.akis);
  }

  kapat() {
    if (this.akis) for (const iz of this.akis.getTracks()) iz.stop();
    this.akis = null;
    this.video.srcObject = null;
    this.sonKare = 0;
  }

  get canli() {
    const iz = this.akis?.getVideoTracks()[0];
    return !!iz && iz.readyState === 'live';
  }

  async modelYukle() {
    if (this.bulucu) return;
    const { FilesetResolver, ObjectDetector } = await import(`${KUTUPHANE}/vision_bundle.mjs`);
    const dosyalar = await FilesetResolver.forVisionTasks(`${KUTUPHANE}/wasm`);
    if (!this.modelVerisi) this.modelVerisi = await modeliIndir();
    this.bulucu = await ObjectDetector.createFromOptions(dosyalar, {
      baseOptions: { modelAssetBuffer: this.modelVerisi.slice(), delegate: 'CPU' },
      runningMode: 'IMAGE',
      scoreThreshold: EN_DUSUK_PUAN,
      categoryAllowlist: ['person'],
      maxResults: 5,
    });
  }

  // Bir kareye bakar. Kamera taze görüntü vermiyorsa null döner.
  bak({ enAzPuan, enAzAlan }) {
    const v = this.video;
    if (!this.bulucu || !this.canli || v.readyState < 2 || !v.videoWidth) return null;
    if (performance.now() - this.sonKare > 4000) return null;

    const oran = KENAR / Math.max(v.videoWidth, v.videoHeight);
    const g = Math.round(v.videoWidth * oran);
    const y = Math.round(v.videoHeight * oran);
    if (this.kare.width !== g || this.kare.height !== y) {
      this.kare.width = g;
      this.kare.height = y;
    }
    this.kareCizim.drawImage(v, 0, 0, g, y);

    let sonuc;
    try {
      sonuc = this.bulucu.detect(this.kare);
      this.hataSayisi = 0;
    } catch (hata) {
      this.hataSayisi += 1;
      // Tablet belleği boşaltınca model düşebilir. Üç hatadan sonra yeniden kurulur.
      if (this.hataSayisi >= 3) this.#yenidenKur();
      return null;
    }

    let kisi = null;
    for (const b of sonuc.detections) {
      const puan = b.categories[0]?.score ?? 0;
      const k = b.boundingBox;
      const alan = (k.width * k.height) / (g * y);
      if (alan < enAzAlan) continue;
      if (!kisi || puan > kisi.puan) {
        kisi = { puan, kutu: { x: k.originX / g, y: k.originY / y, en: k.width / g, boy: k.height / y } };
      }
    }
    return {
      gorunuyor: !!kisi && kisi.puan >= enAzPuan,
      puan: kisi ? kisi.puan : 0,
      kutu: kisi ? kisi.kutu : null,
      isik: this.#isikOlc(),
    };
  }

  #isikOlc() {
    this.isikCizim.drawImage(this.kare, 0, 0, 16, 12);
    const p = this.isikCizim.getImageData(0, 0, 16, 12).data;
    let toplam = 0;
    for (let i = 0; i < p.length; i += 4) toplam += 0.3 * p[i] + 0.59 * p[i + 1] + 0.11 * p[i + 2];
    return toplam / (p.length / 4);
  }

  // Donmuş görüntüyü canlı sanmamak için gerçek kareler sayılır.
  #kareleriIzle(akis) {
    const v = this.video;
    this.sonKare = performance.now();
    if ('requestVideoFrameCallback' in v) {
      const say = () => {
        if (this.akis !== akis) return;
        this.sonKare = performance.now();
        v.requestVideoFrameCallback(say);
      };
      v.requestVideoFrameCallback(say);
    } else {
      let eski = -1;
      const say = () => {
        if (this.akis !== akis) return;
        if (v.currentTime !== eski) { eski = v.currentTime; this.sonKare = performance.now(); }
        setTimeout(say, 500);
      };
      say();
    }
  }

  async #yenidenKur() {
    const eski = this.bulucu;
    this.bulucu = null;
    this.hataSayisi = 0;
    try { eski?.close(); } catch { /* zaten kapanmış */ }
    try { await this.modelYukle(); } catch { setTimeout(() => this.#yenidenKur(), 10_000); }
  }
}

async function modeliIndir() {
  let sonHata;
  for (const adres of MODELLER) {
    try {
      const yanit = await fetch(adres);
      if (!yanit.ok) throw new Error(`HTTP ${yanit.status}`);
      return new Uint8Array(await yanit.arrayBuffer());
    } catch (hata) {
      sonHata = hata;
    }
  }
  throw sonHata;
}

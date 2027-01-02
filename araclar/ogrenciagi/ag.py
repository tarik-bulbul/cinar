"""Öğrenci ağı: 24 saniyeye bakan küçük dikkat (transformer) ağı. Yalnız tanım; dosyayı kur.py yazar.

Bütün ağırlıklar tek düz dizidir (w). Eğitim durumu da öyle: m ve v (AdamW), t (adım sayısı), d (dayanak: ön eğitilmiş ağırlık).
Rastgelelik ağın içinde yoktur: bırakma maskesi, karıştırma ve başlangıç gürültüsü dışarıdan verilir. Aynı tohum aynı ağırlığı verir.

Buradaki sabitler cekirdek/Ogrenci.kt içindeki OgrenciGirisi ile aynı olmalıdır.
"""
import numpy as np
import tensorflow as tf

T = 24            # saniye
SAYI = 67 + 24    # Duyu.BOY + Akis özetinin boyu
GOMU = 96         # Duyu.GOMU
GIR = 2 * SAYI + GOMU + 1   # sayılar, onların maskesi, gömü, gömünün maskesi
CIK = SAYI + GOMU           # ön eğitimin geri kurduğu
D = 48            # belirteç boyu
BAS = 4           # dikkat başı
ARA = 96          # tam bağlı katın içi
KAT = 2
YIGIN = 16
KAPI = KAT + 1    # bırakma maskesi: her katın çıktısı ve özetin iki yarısı


def yerlesim():
    """(ad, biçim, başlangıç yayılması) listesi. Kazançlar 1 + g biçimindedir, sıfırdan başlar: sönüm onları 1'e çeker."""
    l = [("gir", (GIR, D), (1.0 / 60) ** 0.5), ("gir_b", (D,), 0.0), ("yer", (T, D), 0.1)]
    for k in range(KAT):
        l += [(f"n{k}_g", (D,), 0.0), (f"n{k}_b", (D,), 0.0),
              (f"qkv{k}", (D, 3 * D), D ** -0.5), (f"qkv{k}_b", (3 * D,), 0.0), (f"cik{k}", (D, D), 0.5 * D ** -0.5), (f"cik{k}_b", (D,), 0.0),
              (f"r{k}_g", (D,), 0.0), (f"r{k}_b", (D,), 0.0),
              (f"a{k}", (D, ARA), D ** -0.5), (f"a{k}_b", (ARA,), 0.0), (f"c{k}", (ARA, D), 0.5 * ARA ** -0.5), (f"c{k}_b", (D,), 0.0)]
    return l + [("son_g", (D,), 0.0), ("son_b", (D,), 0.0), ("soru", (D, 1), 0.02), ("bas", (2 * D, 1), 0.02), ("bas_b", (1,), 0.0),
                ("geri", (D, CIK), 0.02), ("geri_b", (CIK,), 0.0)]


YERLESIM = yerlesim()
BOYLAR = [int(np.prod(b)) for _, b, _ in YERLESIM]
BOY = sum(BOYLAR)


def ayir(w):
    return {ad: tf.reshape(p, b) for (ad, b, _), p in zip(YERLESIM, tf.split(w, BOYLAR))}


def carp(x, w, b):
    """Son boyutta tam bağlı kat. Üç boyutlu girişi düzleştirir: türevi de yalnız matris çarpımı olur."""
    s = x.shape
    return tf.reshape(tf.matmul(tf.reshape(x, (-1, s[-1])), w) + b, (*s[:-1], w.shape[-1]))


def norm(x, g, b):
    o = x - tf.reduce_mean(x, -1, keepdims=True)
    return o / tf.sqrt(tf.reduce_mean(o * o, -1, keepdims=True) + tf.constant(1e-5, x.dtype)) * (1 + g) + b


def etkin(x):
    return x * tf.sigmoid(x)


def govde(p, x, kapi):
    """x: [n, T, GIR]. kapi: [n, KAPI, D], bırakılan yer 0, kalan 1/(1-p). Dönüş: belirteçler ve özet."""
    n = x.shape[0]
    h = carp(x, p["gir"], p["gir_b"]) + p["yer"]
    for k in range(KAT):
        s = tf.reshape(kapi[:, k], (n, 1, D))
        q = tf.transpose(tf.reshape(carp(norm(h, p[f"n{k}_g"], p[f"n{k}_b"]), p[f"qkv{k}"], p[f"qkv{k}_b"]), (n, T, 3 * BAS, D // BAS)), (0, 2, 1, 3))
        a, b, c = tf.split(q, 3, 1)   # dilimleme değil: dilimin türevinin (StridedSliceGrad) yerleşik karşılığı yok
        d = tf.nn.softmax(tf.matmul(a, b, transpose_b=True) * tf.constant((D // BAS) ** -0.5, x.dtype))
        o = tf.reshape(tf.transpose(tf.matmul(d, c), (0, 2, 1, 3)), (n, T, D))
        h = h + carp(o, p[f"cik{k}"], p[f"cik{k}_b"]) * s
        h = h + carp(etkin(carp(norm(h, p[f"r{k}_g"], p[f"r{k}_b"]), p[f"a{k}"], p[f"a{k}_b"])), p[f"c{k}"], p[f"c{k}_b"]) * s
    h = norm(h, p["son_g"], p["son_b"])
    # Özet: bütün anın ortalaması ve ağın önemli bulduğu saniyeler.
    dikkat = tf.nn.softmax(tf.reshape(tf.matmul(tf.reshape(h, (-1, D)), p["soru"]), (n, T)))
    secilen = tf.reshape(tf.matmul(tf.reshape(dikkat, (n, 1, T)), h), (n, D))
    s = tf.reshape(kapi[:, KAT], (n, D))
    return h, tf.concat([tf.reduce_mean(h, 1) * s, secilen * s], -1)


def puan(p, ozet):
    return tf.reshape(tf.matmul(ozet, p["bas"]) + p["bas_b"], (-1,))


def etiket_kaybi(p, x, y, a, kapi):
    """Yumuşak etiketli çapraz düzensizlik. a: örneğin ağırlığı; yığın dolmadıysa boş yerin ağırlığı sıfırdır."""
    z = puan(p, govde(p, x, kapi)[1])
    k = tf.maximum(z, 0) - z * y + tf.math.log(1 + tf.exp(-tf.abs(z)))
    return tf.reduce_sum(k * a) / tf.maximum(tf.reduce_sum(a), tf.constant(1e-6, x.dtype))


def geri_kaybi(p, x, tam, maske, kapi):
    """Öz denetim: kapatılan sayılar ve gömüler çevresinden geri kurulur. maske: geri kurulacak yerin ağırlığı."""
    h, _ = govde(p, x, kapi)
    f = tf.abs(carp(h, p["geri"], p["geri_b"]) - tam)
    q = tf.minimum(f, 1.0)
    return tf.reduce_sum((0.5 * q * q + f - q) * maske) / tf.maximum(tf.reduce_sum(maske), tf.constant(1e-6, x.dtype))


def egim(kayip, w):
    """Kaybın düz ağırlık dizisine göre türevi. Türevi TensorFlow alır; parça parça alınıp uç uca eklenir."""
    p = ayir(w)
    with tf.GradientTape() as g:
        g.watch(p)
        k = kayip(p)
    t = g.gradient(k, p, unconnected_gradients=tf.UnconnectedGradients.ZERO)
    return k, tf.concat([tf.reshape(t[ad], (-1,)) for ad, _, _ in YERLESIM], 0)


def adamw(w, m, v, t, d, g, hiz, sonum, bag):
    """Bir adım. sonum: sıfıra, bag: dayanağa (ön eğitilmiş ağırlığa) çeker."""
    g = g * tf.minimum(1.0, 1.0 / (tf.sqrt(tf.reduce_sum(g * g)) + 1e-12))
    t = t + 1
    m = 0.9 * m + 0.1 * g
    v = 0.999 * v + 0.001 * g * g
    b1 = 1 - tf.exp(t * float(np.log(0.9)))
    b2 = 1 - tf.exp(t * float(np.log(0.999)))
    w = w - hiz * (m / b1 / (tf.sqrt(v / b2) + 1e-8) + sonum * w + bag * (w - d))
    return w, m, v, t


def f32(*b):
    return tf.TensorSpec(b, tf.float32)


class Ogrenci(tf.Module):
    """.tflite dosyasındaki imzalar. Ağırlıklar dosyada durmaz: agirlik_koy ile konur, agirlik_al ile alınır."""

    def __init__(self):
        super().__init__()
        self.w = tf.Variable(tf.zeros(BOY), name="w")
        self.m = tf.Variable(tf.zeros(BOY), name="m")
        self.v = tf.Variable(tf.zeros(BOY), name="v")
        self.t = tf.Variable(tf.zeros(1), name="t")
        self.d = tf.Variable(tf.zeros(BOY), name="d")

    def _adim(self, kayip, hiz, sonum, bag):
        k, g = egim(kayip, self.w)
        w, m, v, t = adamw(self.w, self.m, self.v, self.t, self.d, g, hiz, sonum, bag)
        self.w.assign(w); self.m.assign(m); self.v.assign(v); self.t.assign(t)
        return {"kayip": tf.reshape(k, (1,))}

    @tf.function(input_signature=[f32(BOY)])
    def kur(self, z):
        """Standart gürültüden başlangıç ağırlığı. Yerleşimi yalnız bu dosya bilir."""
        return {"w": tf.concat([p * s for p, (_, _, s) in zip(tf.split(z, BOYLAR), YERLESIM)], 0)}

    @tf.function(input_signature=[f32(BOY), f32(BOY), f32(BOY), f32(1), f32(BOY)])
    def agirlik_koy(self, w, m, v, t, d):
        self.w.assign(w); self.m.assign(m); self.v.assign(v); self.t.assign(t); self.d.assign(d)
        return {"tamam": t + 0.0}

    @tf.function(input_signature=[f32(1)])
    def agirlik_al(self, bos):
        return {"w": self.w + 0.0, "m": self.m + 0.0, "v": self.v + 0.0, "t": self.t + bos * 0.0}

    @tf.function(input_signature=[f32(YIGIN, T, GIR), f32(YIGIN, T, CIK), f32(YIGIN, T, CIK), f32(YIGIN, KAPI, D), f32(1), f32(1)])
    def onegit(self, x, tam, maske, kapi, hiz, sonum):
        return self._adim(lambda p: geri_kaybi(p, x, tam, maske, kapi), hiz, sonum, tf.zeros(1))

    @tf.function(input_signature=[f32(YIGIN, T, GIR), f32(YIGIN), f32(YIGIN), f32(YIGIN, KAPI, D), f32(1), f32(1), f32(1)])
    def egit(self, x, y, a, kapi, hiz, sonum, bag):
        return self._adim(lambda p: etiket_kaybi(p, x, y, a, kapi), hiz, sonum, bag)

    @tf.function(input_signature=[f32(1, T, GIR)])
    def yargila(self, x):
        p = ayir(self.w)
        return {"puan": puan(p, govde(p, x, tf.ones((1, KAPI, D)))[1])}


IMZALAR = ("kur", "agirlik_koy", "agirlik_al", "onegit", "egit", "yargila")


def cevir():
    """Tek .tflite. Yalnız yerleşik işlemler: karşılığı olmayan işlem varsa çevirme hata verir."""
    o = Ogrenci()
    f = [getattr(o, ad).get_concrete_function() for ad in IMZALAR]
    c = tf.lite.TFLiteConverter.from_concrete_functions(f, o)
    c.target_spec.supported_ops = [tf.lite.OpsSet.TFLITE_BUILTINS]
    c.experimental_enable_resource_variables = True
    return c.convert()


def baslangic(tohum):
    z = np.random.default_rng(tohum).standard_normal(BOY).astype(np.float32)
    return z * np.concatenate([np.full(n, s, np.float32) for n, (_, _, s) in zip(BOYLAR, YERLESIM)])

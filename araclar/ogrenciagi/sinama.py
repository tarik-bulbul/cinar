"""Ağın sınamaları: türev, .tflite ile TensorFlow eşitliği, küçük bir işte kaybın düşmesi, al-koy, yinelenebilirlik, süre.
Yapay sayılarla çalışır; gerçek başarı hakkında bir şey söylemez. Çalıştırma: python sinama.py (bir dakikadan kısa)
"""
import pathlib
import sys
import time

import numpy as np
import tensorflow as tf
from ai_edge_litert.interpreter import Interpreter

import ag

DOSYA = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/ogrenci.tflite"
dusen = 0


def sina(ad, iyi, not_=""):
    global dusen
    dusen += not iyi
    print(("  geçti  " if iyi else "  DÜŞTÜ  ") + ad + (f" ({not_})" if not_ else ""))


def veri(tohum, tur="f4"):
    r = np.random.default_rng(tohum)
    n = ag.YIGIN
    y = r.random(n)
    x = r.standard_normal((n, ag.T, ag.GIR)) * 0.5
    # Öğrenilecek iş: etiket yükseldikçe üç sayı kısa bir süre artar.
    for i in range(n):
        b = r.integers(0, ag.T - 6)
        x[i, b:b + 6, :3] += 2 * (y[i] > 0.5)
    kapi = (r.random((n, ag.KAPI, ag.D)) > 0.1) / 0.9
    maske = (r.random((n, ag.T, ag.CIK)) < 0.3).astype(tur)
    tam = np.concatenate([x[..., :ag.SAYI], x[..., 2 * ag.SAYI:2 * ag.SAYI + ag.GOMU]], -1)
    a = r.random(n)
    a[-2:] = 0
    return {k: v.astype(tur) for k, v in dict(x=x, y=(y > 0.5) * 0.9 + 0.05, a=a, kapi=kapi, tam=tam, maske=maske).items()}


def turev():
    """TensorFlow'un türevi, çift duyarlıkta sayısal türevle karşılaştırılır: her ağırlık parçasında rastgele iki yönde."""
    v = {k: tf.constant(q) for k, q in veri(1, "f8").items()}
    r = np.random.default_rng(2)
    w = ag.baslangic(3).astype("f8")
    w += r.standard_normal(ag.BOY) * 0.02    # sıfır başlayan parçalar da sınansın

    def egit(p):
        return ag.etiket_kaybi(p, v["x"], v["y"], v["a"], v["kapi"])

    def onegit(p):
        return ag.geri_kaybi(p, v["x"], v["tam"], v["maske"], v["kapi"])

    for ad, kayip in (("egit", egit), ("onegit", onegit)):
        f = tf.function(lambda w: kayip(ag.ayir(w)), autograph=False)
        g = ag.egim(kayip, tf.constant(w))[1].numpy()
        en, bakilan, o = 0.0, 0, 0
        for (parca, _, _), n in zip(ag.YERLESIM, ag.BOYLAR):
            for _ in range(2):
                y = np.zeros(ag.BOY)
                y[o:o + n] = r.standard_normal(n)
                y /= np.linalg.norm(y)
                h = 1e-5
                s = (f(tf.constant(w + h * y)).numpy() - f(tf.constant(w - h * y)).numpy()) / (2 * h)
                c = g @ y
                if max(abs(s), abs(c)) > 1e-9:
                    en = max(en, abs(s - c) / (abs(s) + abs(c) + 1e-7))
                    bakilan += 1
            o += n
        sina(f"türev: {ad}, sayısal türevle aynı", en < 1e-4 and bakilan > 40, f"{bakilan} yön, en büyük bağıl fark {en:.1e}")


class Tablet:
    """Tabletin yaptığını yapar: aynı dosya, aynı imzalar."""

    def __init__(self, xnn=True):
        from ai_edge_litert.interpreter import OpResolverType as O
        self.i = Interpreter(model_path=str(DOSYA), num_threads=2, experimental_op_resolver_type=O.AUTO if xnn else O.BUILTIN_WITHOUT_DEFAULT_DELEGATES)
        self.f = {}

    def __call__(self, ad, **g):
        if ad not in self.f:
            self.f[ad] = self.i.get_signature_runner(ad)
        return {k: v.copy() for k, v in self.f[ad](**{k: np.asarray(v, np.float32) for k, v in g.items()}).items()}

    def koy(self, w, m=None, v=None, t=0.0, d=None):
        o = np.zeros(ag.BOY)
        self("agirlik_koy", w=w, m=o if m is None else m, v=o if v is None else v, t=[t], d=w if d is None else d)

    def al(self):
        return self("agirlik_al", bos=[0])


def fark(a, b):
    return float(np.max(np.abs(np.asarray(a) - np.asarray(b))))


def esitlik():
    v = veri(5)
    w = ag.baslangic(7)
    o = ag.Ogrenci()
    sifir = np.zeros(ag.BOY, "f4")
    for xnn in (True, False):
        ad = "hızlandırıcıyla" if xnn else "yalın çekirdekle"
        t = Tablet(xnn)
        o.agirlik_koy(w, sifir, sifir, [0.0], w)
        t.koy(w)
        en = max(fark(o.yargila(v["x"][i:i + 1])["puan"], t("yargila", x=v["x"][i:i + 1])["puan"]) for i in range(4))
        sina(f"eşitlik, {ad}: yargı", en < 1e-4, f"{en:.1e}")
        kayip = 0.0
        for _ in range(3):
            a = o.onegit(v["x"], v["tam"], v["maske"], v["kapi"], [1e-3], [0.01])["kayip"]
            b = t("onegit", x=v["x"], tam=v["tam"], maske=v["maske"], kapi=v["kapi"], hiz=[1e-3], sonum=[0.01])["kayip"]
            kayip = max(kayip, fark(a, b))
            a = o.egit(v["x"], v["y"], v["a"], v["kapi"], [1e-3], [0.01], [0.1])["kayip"]
            b = t("egit", x=v["x"], y=v["y"], a=v["a"], kapi=v["kapi"], hiz=[1e-3], sonum=[0.01], bag=[0.1])["kayip"]
            kayip = max(kayip, fark(a, b))
        dw = fark(o.w, t.al()["w"])
        sina(f"eşitlik, {ad}: altı adımda kayıp ve ağırlık", kayip < 1e-3 and dw < 1e-3, f"kayıp {kayip:.1e}, ağırlık {dw:.1e}")
    z = np.random.default_rng(7).standard_normal(ag.BOY)
    sina("eşitlik: başlangıç ağırlığı", fark(t("kur", z=z)["w"], w) < 1e-6)


def ogrenme():
    def kos(n, tohum=0):
        t = Tablet()
        t.koy(ag.baslangic(tohum))
        k = []
        for i in range(n):
            v = veri(100 + i % 8)
            k.append(t("egit", x=v["x"], y=v["y"], a=v["a"], kapi=v["kapi"], hiz=[2e-3], sonum=[0.01], bag=[0.0])["kayip"][0])
        return t, k
    t, k = kos(80)
    sina("öğrenme: egit kaybı düşüyor", np.mean(k[-8:]) < 0.6 * np.mean(k[:8]), f"{np.mean(k[:8]):.3f} -> {np.mean(k[-8:]):.3f}")
    v = veri(999)
    p = np.array([t("yargila", x=v["x"][i:i + 1])["puan"][0] for i in range(ag.YIGIN)])
    print(f"         görülmemiş yapay yığında doğru: {int(np.sum((p > 0) == (v['y'] > 0.5)))}/{ag.YIGIN}")

    u = Tablet()
    u.koy(ag.baslangic(1))
    v = veri(4)
    q = [u("onegit", x=v["x"] * (1 - np.pad(v["maske"][..., :ag.SAYI], ((0, 0), (0, 0), (0, ag.GIR - ag.SAYI)))), tam=v["tam"], maske=v["maske"], kapi=v["kapi"], hiz=[2e-3], sonum=[0.0])["kayip"][0] for _ in range(40)]
    sina("öğrenme: onegit kaybı düşüyor", q[-1] < 0.8 * q[0], f"{q[0]:.3f} -> {q[-1]:.3f}")

    # Durum alınıp yeni bir çalıştırıcıya konunca eğitim kaldığı yerden aynı sürer.
    s = t.al()
    y = Tablet()
    y.koy(s["w"], s["m"], s["v"], s["t"][0], np.zeros(ag.BOY))
    e = max(fark(s[k], y.al()[k]) for k in s)
    sina("al-koy: durum bit bit aynı", e == 0.0)
    v = veri(6)
    for c in (t, y):
        c("agirlik_koy", **{**s, "d": np.zeros(ag.BOY)})
        c("egit", x=v["x"], y=v["y"], a=v["a"], kapi=v["kapi"], hiz=[1e-3], sonum=[0.01], bag=[0.1])
    sina("al-koy: sonraki adım aynı", fark(t.al()["w"], y.al()["w"]) == 0.0)
    sina("yinelenebilirlik: aynı tohum aynı ağırlık", fark(kos(12)[0].al()["w"], kos(12)[0].al()["w"]) == 0.0)
    sina("yinelenebilirlik: başka tohum başka ağırlık", fark(kos(2)[0].al()["w"], kos(2, 9)[0].al()["w"]) > 1e-3)

    def sure(f, n):
        f(); b = time.perf_counter()
        for _ in range(n):
            f()
        return (time.perf_counter() - b) / n * 1000
    print("  süre (bu makine, 2 iş parçacığı): egit %.1f ms, onegit %.1f ms, yargila %.2f ms" % (
        sure(lambda: t("egit", x=v["x"], y=v["y"], a=v["a"], kapi=v["kapi"], hiz=[1e-3], sonum=[0.01], bag=[0.1]), 20),
        sure(lambda: t("onegit", x=v["x"], tam=v["tam"], maske=v["maske"], kapi=v["kapi"], hiz=[1e-3], sonum=[0.01]), 20),
        sure(lambda: t("yargila", x=v["x"][:1]), 50)))


print(f"ağ: {ag.BOY} ağırlık, dosya {DOSYA.stat().st_size} bayt")
turev()
esitlik()
ogrenme()
print("hepsi geçti" if dusen == 0 else f"{dusen} sınama düştü")
sys.exit(dusen > 0)

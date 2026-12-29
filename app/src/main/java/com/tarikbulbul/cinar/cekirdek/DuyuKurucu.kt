package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val DERECE = 57.29578f

/**
 * Göz kırpmasını kare hızında sayar. v: kapalılık ifadesi, 0 açık, 1 kapalı.
 *
 * Eşik kişiye uyar: açık gözün düzeyi (taban) ile kapalı gözün düzeyi (tepe) sürekli öğrenilir. Kapanma eşiği açılma eşiğinden
 * yüksektir, sınırda titreyen göz iki kez sayılmaz. Aşağı bakınca kapalılık yükselir ama tepeye çıkmaz: böyle süren
 * yükselme kapanma değil, yeni tabandır.
 */
class KirpmaSayaci {
    var taban = 0.12f; private set
    var tepe = 0.7f; private set
    var kapali = false; private set
    /** Süren kapanmanın başı, ms. */
    var basi = 0L; private set
    /** Son karede biten kapanmanın süresi, ms. Biten yoksa -1. */
    var biten = -1L; private set
    var sonT = -1L; private set
    private var sonV = 0f; private var enYuksek = 0f; private var yuksekAni = 0L
    private val ilk = ArrayList<Float>(ISINMA)

    /** true: bu karede bir kırpma bitti. */
    fun kare(t: Long, v: Float): Boolean {
        biten = -1
        val dt = if (sonT < 0) Long.MAX_VALUE else t - sonT
        val oncekiT = sonT; val oncekiV = sonV
        sonT = t; sonV = v
        // Arada yüz kaçtıysa gözün ne yaptığı bilinmez, yarım kapanma sayılmaz.
        val bosluk = dt !in 0..BOSLUK
        if (bosluk) kapali = false
        if (ilk.size < ISINMA) { ilk.add(v); if (ilk.size == ISINMA) taban = ilk.sorted()[ISINMA / 2].coerceAtMost(0.5f); return false }
        val aralik = max(EN_AZ, tepe - taban); val ust = taban + aralik * 0.55f; val alt = taban + aralik * 0.35f
        fun gecis(sinir: Float) = if (bosluk || v == oncekiV) t else oncekiT + ((sinir - oncekiV) / (v - oncekiV) * dt).toLong().coerceIn(0, dt)
        if (!kapali) {
            if (v >= ust) { kapali = true; basi = gecis(ust); enYuksek = v; yuksekAni = if (v >= tepe * 0.8f) t else 0L }
            else taban += (v - taban) * (1 - exp(-min(dt, BOSLUK) / if (v < taban) 500f else 3_000f))
            return false
        }
        enYuksek = max(enYuksek, v)
        if (v >= tepe * 0.8f) yuksekAni = t
        if (v < alt) {
            kapali = false; biten = gecis(alt) - basi
            if (biten > EN_UZUN) return false
            tepe = (tepe + (enYuksek - tepe) * 0.1f).coerceIn(0.5f, 0.95f)
            return true
        }
        // Göz tepeye çıkmadan orta düzeyde duruyor: aşağı bakıyor.
        if (t - max(yuksekAni, basi) > ORTA) { kapali = false; if (yuksekAni > 0) biten = yuksekAni - basi; taban = v }
        return false
    }

    /** t anında göz ne kadardır kapalı, ms. Açıksa ya da yüz kaçtıysa 0. */
    fun suren(t: Long): Long = if (kapali && t - sonT <= BOSLUK) max(0, t - basi) else 0

    companion object {
        const val BOSLUK = 600L
        /** Bundan uzun kapanma kırpma sayılmaz. */
        const val EN_UZUN = 800L
        private const val ORTA = 1_200L; private const val ISINMA = 10; private const val EN_AZ = 0.25f
    }
}

/**
 * Vücut noktalarını gövdenin eksenine çevirir: başlangıç omuzların ortası, x kişinin soluna, y yukarı, z öne; omuz genişliği 1.
 *
 * Masada kalça görünmez, modelin uydurduğu kalçaya dayanan eksen de oynar. Bu yüzden kalça hiç kullanılmaz: x omuz çizgisidir,
 * ikinci yön tabletin eğim algılayıcısından gelen yerçekimidir. Kalça bir görünüp bir kaybolunca eksen değişmez; öne eğilme de
 * eksene karışmaz, başın ve kolların yerinde görünür.
 */
object GovdeEkseni {
    val BOY = Duyu.EKLEMLER.size * 3 + 3

    /**
     * Yukarının kameraya göre yönü (x görüntünün sağı, y aşağı, z kameradan uzağa). egim: yukarının tablete göre yönü ([Kimilti.egim]).
     * Görüntü en yakın dik duruşa çevrilmiş gelir; artan yatıklık korunur.
     */
    fun yukari(egim: FloatArray, onKamera: Boolean): FloatArray {
        val a = if (onKamera) -egim[0] else egim[0]; val b = -egim[1]; val z = if (onKamera) egim[2] else -egim[2]
        val r = hypot(a, b)
        // Tablet yatıkken görüntü düzlemindeki yön belirsizdir.
        val (x, y) = if (r < 0.35f) 0f to -r else if (abs(b) >= abs(a)) (if (b <= 0) a to b else -a to -b) else if (a > 0) b to -a else -b to a
        return floatArrayOf(x, y, z)
    }

    /** Eğim bilinmiyorken yalnız kameranın yukarı açısından. */
    fun yukari(derece: Float) = floatArrayOf(0f, -cos(derece / DERECE), sin(derece / DERECE))

    /**
     * dunya: 33 noktanın metre cinsinden yeri. Dönen: [Duyu.EKLEMLER]'in x y z'si, sonra gövde ekseninin kameraya göre dönüşü:
     * sağa sola (artı: görüntünün sağı), öne arkaya (artı: kamera aşağıdan yukarı bakıyor), yana. Görünmeyen eklem NaN'dır. Omuzlar yoksa null.
     */
    fun kur(dunya: FloatArray, gorunur: FloatArray, yukari: FloatArray): FloatArray? {
        if (dunya.size < 99 || gorunur.size < 33 || gorunur[11] < 0.5f || gorunur[12] < 0.5f) return null
        fun p(i: Int, k: Int) = dunya[i * 3 + k]
        val x = FloatArray(3) { p(11, it) - p(12, it) }; val en = boy(x)
        if (!(en >= 0.08f)) return null
        for (k in 0..2) x[k] /= en
        val z = capraz(x, yukari); val zb = boy(z)
        if (!(zb >= 0.3f)) return null                 // omuz çizgisi düşey: gövdenin önü belirsiz
        for (k in 0..2) z[k] /= zb
        val y = capraz(z, x)
        val c = FloatArray(BOY) { Float.NaN }
        for ((n, i) in Duyu.EKLEMLER.withIndex()) {
            if (gorunur[i] < 0.5f) continue
            val v = FloatArray(3) { (p(i, it) - (p(11, it) + p(12, it)) / 2) / en }
            c[n * 3] = ic(v, x); c[n * 3 + 1] = ic(v, y); c[n * 3 + 2] = ic(v, z)
        }
        val a = BOY - 3
        c[a] = atan2(z[0], -z[2]) * DERECE; c[a + 1] = asin(z[1].coerceIn(-1f, 1f)) * -DERECE; c[a + 2] = atan2(-x[1], hypot(x[0], x[2])) * DERECE
        return c
    }

    private fun ic(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun boy(a: FloatArray) = sqrt(ic(a, a))
    private fun capraz(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
}

/** Görüntüdeki gövde: elin uzaklığı ve yüksekliği buna göre ölçülür. Yerler kare genişliğinin payıdır. */
class GovdeYeri(
    /** Omuz genişliğinin görüntüdeki karşılığı, gövde yana dönükken de. */ val omuz: Float,
    val omuzX: Float, val omuzY: Float, val yuzX: Float, val yuzY: Float,
    /** Sağ ve sol bilek: x y, x y. Görünmeyen NaN. */ val bilek: FloatArray,
) {
    companion object {
        fun kur(dunya: FloatArray, kare: FloatArray, gorunur: FloatArray): GovdeYeri? {
            if (dunya.size < 99 || kare.size < 66 || gorunur.size < 33 || gorunur[11] < 0.5f || gorunur[12] < 0.5f) return null
            // Metreden görüntüye ölçek, görünen bütün üst gövde noktalarından. Yalnız omuzlara bakılsa yana dönünce küçülürdü.
            val l = (0..16).filter { gorunur[it] > 0.5f }
            fun d(i: Int, k: Int) = dunya[i * 3 + k]
            val ort = FloatArray(4); for (i in l) { ort[0] += d(i, 0); ort[1] += d(i, 1); ort[2] += kare[i * 2]; ort[3] += kare[i * 2 + 1] }
            for (k in 0..3) ort[k] /= l.size
            var pay = 0f; var payda = 0f
            for (i in l) { val x = d(i, 0) - ort[0]; val y = d(i, 1) - ort[1]; pay += x * (kare[i * 2] - ort[2]) + y * (kare[i * 2 + 1] - ort[3]); payda += x * x + y * y }
            var en = 0f; for (k in 0..2) { val f = d(11, k) - d(12, k); en += f * f }
            val omuz = if (payda < 1e-6f) 0f else pay / payda * sqrt(en)
            if (!(omuz > 0.01f)) return null
            return GovdeYeri(omuz, (kare[22] + kare[24]) / 2, (kare[23] + kare[25]) / 2, (kare[0] + (kare[18] + kare[20]) / 2) / 2, (kare[1] + (kare[19] + kare[21]) / 2) / 2,
                FloatArray(4) { val i = if (it < 2) 16 else 15; if (gorunur[i] < 0.5f) Float.NaN else kare[i * 2 + it % 2] })
        }
    }
}

/** Bir karede bulunan el. kare: 21 noktanın x y'si, kare genişliğinin payı. dunya: metre. */
class El(val kare: FloatArray, val dunya: FloatArray, /** Modelin görüşü: sağ el mi. */ val sag: Boolean)

/** El noktalarından ölçüler. Tutuş ve kapalılık elin kendi içindedir; uzaklık, yükseklik ve hız gövdeye göredir. */
object ElOlcusu {
    private fun uz(d: FloatArray, a: Int, b: Int): Float { var t = 0f; for (k in 0..2) { val f = d[a * 3 + k] - d[b * 3 + k]; t += f * f }; return sqrt(t) }

    /** Parmağın bükülmesi: 0 düz, 1 avuca kapalı. k: parmağın kökü. */
    private fun kivrim(d: FloatArray, k: Int) = ((0.95f - uz(d, k + 3, k) / (uz(d, k, k + 1) + uz(d, k + 1, k + 2) + uz(d, k + 2, k + 3)).coerceAtLeast(1e-5f)) / 0.55f).coerceIn(0f, 1f)

    fun kapali(d: FloatArray) = (kivrim(d, 5) + kivrim(d, 9) + kivrim(d, 13) + kivrim(d, 17)) / 4

    /**
     * Kalem tutuşuna benzerlik: başparmak, işaret ve orta parmağın uçları bir arada, işaret parmağı yarı bükük, son iki parmak kapalı.
     * Koşulların en zayıfı alınır. Sınırlar elle seçildi, güveni etiket modeli ayarlar.
     */
    fun kalem(d: FloatArray): Float {
        val avuc = uz(d, 0, 9).coerceAtLeast(1e-4f)
        fun az(v: Float, iyi: Float, kotu: Float) = ((kotu - v) / (kotu - iyi)).coerceIn(0f, 1f)
        val isaret = kivrim(d, 5)
        return minOf(minOf(az(uz(d, 4, 8) / avuc, 0.45f, 0.8f), az(uz(d, 8, 12) / avuc, 0.45f, 0.8f)), minOf(az(isaret, 0.6f, 0.85f), az(-isaret, -0.12f, -0.02f)), az(-(kivrim(d, 13) + kivrim(d, 17)) / 2, -0.35f, -0.1f))
    }

    fun avuc(k: FloatArray, e: Int) = (k[e] + k[10 + e] + k[18 + e] + k[26 + e] + k[34 + e]) / 5

    /** Parmak uçlarının avuca göre yeri: elin yer değiştirmesi, dönmesi ve uzaklığı ayıklanır. */
    fun uclar(k: FloatArray): FloatArray? {
        val ax = k[18] - k[0]; val ay = k[19] - k[1]; val b = ax * ax + ay * ay
        if (b < 1e-7f) return null
        return FloatArray(6) { val i = 4 + it / 2 * 4; val x = k[i * 2] - k[0]; val y = k[i * 2 + 1] - k[1]; if (it % 2 == 0) (x * ax + y * ay) / b else (y * ax - x * ay) / b }
    }

    /** Elleri sağ ve sol diye ayırır. Önce vücut noktalarındaki bilekler, yoksa modelin görüşü. Aynı elin ikinci bulunuşu ve başkasının eli atılır. */
    fun ayir(l: List<El>, g: GovdeYeri?): Array<El?> {
        val c = arrayOfNulls<El>(2); val eller = ArrayList<El>()
        for (e in l) if (eller.size < 2 && eller.none { hypot(avuc(it.kare, 0) - avuc(e.kare, 0), avuc(it.kare, 1) - avuc(e.kare, 1)) < 0.4f * hypot(e.kare[18] - e.kare[0], e.kare[19] - e.kare[1]) }) eller.add(e)
        // Bileği görünmeyen kolun uzaklığı bilinmez: orta bir ceza, yakın bileğin eli ona yazılmasın.
        fun u(e: El, s: Int): Float { val b = g ?: return if (e.sag == (s == 0)) 0f else 1f; val v = hypot(b.bilek[s * 2] - e.kare[0], b.bilek[s * 2 + 1] - e.kare[1]) / b.omuz; return if (v.isNaN()) 0.6f + if (e.sag == (s == 0)) 0f else 0.1f else v }
        if (g != null && g.bilek.none { it.isNaN() }) eller.removeAll { min(u(it, 0), u(it, 1)) > 1f }
        when (eller.size) {
            1 -> c[if (u(eller[0], 0) <= u(eller[0], 1)) 0 else 1] = eller[0]
            2 -> { val d = u(eller[0], 0) + u(eller[1], 1); val t = u(eller[0], 1) + u(eller[1], 0)
                // Karşıdan bakan kişinin sağ eli görüntünün solundadır.
                val duz = if (d != t) d < t else eller[0].kare[0] < eller[1].kare[0]
                c[0] = eller[if (duz) 0 else 1]; c[1] = eller[if (duz) 1 else 0] }
        }
        return c
    }
}

/** Bir elin önceki karesini tutar, hızı ve ince hareketi çıkarır. */
class ElIzi {
    private var t = -1L; private var x = 0f; private var y = 0f; private var u: FloatArray? = null

    fun kes() { t = -1; u = null }

    /** e null: el görünmüyor. Dönen: [Duyu.EL_BOY] ölçü. */
    fun olc(z: Long, e: El?, g: GovdeYeri?): FloatArray {
        val v = FloatArray(Duyu.EL_BOY) { Float.NaN }; v[Duyu.EL_VAR] = 0f
        if (e == null) { kes(); return v }
        v[Duyu.EL_VAR] = 1f
        v[Duyu.EL_KALEM] = ElOlcusu.kalem(e.dunya); v[Duyu.EL_KAPALI] = ElOlcusu.kapali(e.dunya)
        val k = e.kare; val ax = ElOlcusu.avuc(k, 0); val ay = ElOlcusu.avuc(k, 1); val uc = ElOlcusu.uclar(k); val dt = (z - t) / 1000f
        if (g != null) {
            var yakin = hypot(ax - g.yuzX, ay - g.yuzY); for (i in 4..20 step 4) yakin = min(yakin, hypot(k[i * 2] - g.yuzX, k[i * 2 + 1] - g.yuzY))
            v[Duyu.EL_YUZ] = min(yakin / g.omuz, 6f); v[Duyu.EL_YUKSEK] = ((g.omuzY - ay) / g.omuz).coerceIn(-6f, 6f)
            if (t >= 0 && dt in 0.05f..0.6f) v[Duyu.EL_HIZ] = min(hypot(ax - x, ay - y) / g.omuz / dt, 20f)
        }
        val o = u
        if (t >= 0 && dt in 0.05f..0.6f && uc != null && o != null) { var s = 0f; for (i in 0..5) s += (uc[i] - o[i]) * (uc[i] - o[i]); v[Duyu.EL_INCE] = min(sqrt(s / 3) / dt, 20f) }
        t = z; x = ax; y = ay; u = uc
        return v
    }
}

/** Kesitin yerini sabit tutar. İzleyen ağlar bir önceki karenin yerine bakar: kesit her karede oynarsa izleme şaşar. */
class SabitKesit(private val yer: Float, private val boy: Float, private val ara: Long) {
    private var k: FloatArray? = null; private var son = 0L; private var en = 0f
    /** Son kesit öncekinden farklı: izleme baştan başlamalı. */
    var yeni = true; private set

    /** x, y, s: istenen kare kesit, piksel. tam: karenin genişliği; değişmişse görüntü dönmüştür. */
    fun sec(t: Long, x: Float, y: Float, s: Float, tam: Float): FloatArray {
        val e = k; val dt = t - son; son = t
        yeni = e == null || dt > ara || tam != en || s / e[2] !in 1 / (1 + boy)..1 + boy || max(abs(x + s / 2 - e[0] - e[2] / 2), abs(y + s / 2 - e[1] - e[2] / 2)) > yer * e[2]
        en = tam
        return if (yeni) floatArrayOf(x, y, s).also { k = it } else e!!
    }
    fun kes() { k = null }
}

/** El ağının bakacağı kare kesit: bileklerin çevresi, bilek görünmüyorsa göğsün önü. Dönen: x, y, kenar, kare genişliğinin payı. */
fun elKesiti(g: GovdeYeri, oran: Float): FloatArray {
    val l = listOf(0, 2).filter { !g.bilek[it].isNaN() }; val b = g.bilek
    val s: Float; val x: Float; val y: Float
    if (l.isEmpty()) { s = 2.2f * g.omuz; x = g.omuzX; y = g.omuzY + 1.1f * g.omuz }
    else {
        val yan = l.map { b[it] }; val dik = l.map { b[it + 1] }
        s = max(yan.max() - yan.min(), dik.max() - dik.min()) + (if (l.size == 2) 1.3f else 1.7f) * g.omuz; x = (yan.max() + yan.min()) / 2; y = (dik.max() + dik.min()) / 2
    }
    val k = s.coerceIn(0.12f, min(1f, oran))
    return floatArrayOf((x - k / 2).coerceIn(0f, 1 - k), (y - k / 2).coerceIn(0f, oran - k), k)
}

/** Nesne bulucunun sonuçlarından kullanıcının önündekiler. kutular: [Duyu.NESNELER] sırası ve yeri (0-1). oran: karenin boyunun enine oranı. */
fun nesnePuani(kutular: List<Pair<Int, Kutu>>, kisi: Kutu, eller: List<El>, omuz: Float, oran: Float): FloatArray {
    val v = FloatArray(Duyu.NESNELER.size)
    for ((i, k) in kutular) {
        val x = k.x + k.en / 2; val y = k.y + k.boy / 2
        // Önü: kutunun biraz genişi, baş hizasının altı. Masa karenin altındadır, aşağı sınır yoktur.
        val onde = x in kisi.x - kisi.en * 0.35f..kisi.x + kisi.en * 1.35f && y > kisi.y + kisi.boy * 0.3f
        val elde = eller.any { e -> val ax = ElOlcusu.avuc(e.kare, 0); val ay = ElOlcusu.avuc(e.kare, 1) / oran; val pay = 0.25f * omuz; ax in k.x - pay..k.x + k.en + pay && ay in k.y - pay / oran..k.y + k.boy + pay / oran }
        if (onde || elde) v[i] = max(v[i], k.puan)
    }
    return v
}

/**
 * Görüntü omurgasının uzun çıktısını [Duyu.GOMU] sayıya indirir. Artı eksi birden oluşan izdüşüm sabit tohumdan çıkar: her cihazda ve
 * her sürümde aynıdır, eski özetlerle yenileri karşılaştırılabilir. n: omurganın çıktı boyu.
 */
class Izdusum(val n: Int) {
    private val isaret = LongArray((n + 63) / 64 * Duyu.GOMU).also { var s = TOHUM; for (i in it.indices) { s += -0x61c8864680b583ebL; var z = s; z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L; z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L; it[i] = z xor (z ushr 31) } }

    /** Birim boyda özet. Girdi boş ya da bozuksa null. */
    fun indir(x: FloatArray): FloatArray? {
        if (x.size != n) return null
        val satir = (n + 63) / 64; val c = FloatArray(Duyu.GOMU); var b = 0f
        for (j in c.indices) { var t = 0f; for (i in 0 until n) if (isaret[j * satir + (i shr 6)] ushr (i and 63) and 1L == 1L) t += x[i] else t -= x[i]; c[j] = t; b += t * t }
        b = sqrt(b); if (!(b > 1e-6f) || b.isInfinite()) return null
        for (j in c.indices) c[j] /= b
        return c
    }
    private companion object { const val TOHUM = 20_261_229L }
}

/**
 * Yeni ağların ne zaman çalışacağı. Eski ölçümler her zaman önce gelir: bir kareye ancak süresi yetiyorsa ek iş konur, ağır gelen ağ
 * seyrekleşir. Sıcak tablette hiçbiri çalışmaz.
 */
class DuyuTempo {
    private val ms = floatArrayOf(Float.NaN, Float.NaN, Float.NaN)
    private var elAni = -100_000L; private var ciftAni = -100_000L; private var cift = false; private var omurgaAni = -100_000L

    /** Ağın bir çalışması kaç ms sürdü. */
    fun sure(i: Int, x: Float) { ms[i] = if (ms[i].isNaN()) x else ms[i] + (x - ms[i]) * 0.1f }

    private fun sigar(i: Int, gecen: Float) = gecen < 3f || gecen + (if (ms[i].isNaN()) 40f else ms[i]) <= KARE

    /** Yüz ağı için ek kare: yoğun kayıtta sürekli, olağan ölçümde 20 saniyede 3 saniye. sonYuz: yüz ağının son çalıştığı an. */
    fun yuz(t: Long, sonYuz: Long, yogun: Boolean, gecen: Float) = t - sonYuz >= 55 && ms[YUZ] < 45f && (yogun || t % 20_000 < 3_000) && sigar(YUZ, gecen)

    /**
     * El ağı: yoğun kayıtta saniyede dört, olağan ölçümde iki saniyede bir arka arkaya iki kare. Hız ve ince hareket iki yakın kare
     * ister; böylece iki durumda da aynı aralıktan ölçülür.
     */
    fun el(t: Long, yogun: Boolean, gecen: Float): Boolean {
        if (!sigar(EL, gecen)) return false
        val agir = if (ms[EL].isNaN()) 0L else (ms[EL] * 8).toLong()
        val ikinci = !yogun && cift && t - elAni in 200..450
        if (yogun && t - elAni >= max(220L, agir) || !yogun && (ikinci || t - ciftAni >= max(2_000L, agir * 2))) { cift = !ikinci; if (cift) ciftAni = t; elAni = t; return true }
        return false
    }

    fun omurga(t: Long, yogun: Boolean, gecen: Float): Boolean {
        if (!sigar(OMURGA, gecen) || t - omurgaAni < max(if (yogun) 1_200L else 2_000L, if (ms[OMURGA].isNaN()) 0L else (ms[OMURGA] * 12).toLong())) return false
        omurgaAni = t; return true
    }

    companion object {
        const val YUZ = 0; const val EL = 1; const val OMURGA = 2
        /** Bir karede harcanabilecek süre, ms. 15 kare/sn'de kare arası 66 ms'dir; aşılırsa eski ölçümler gecikir. */
        const val KARE = 60f
    }
}

/**
 * Karelerden gelen ölçüleri saniyelik satırlara toplar ([Duyu.Satir]). Zaman t, tekdüze saatten ms. duvar: t'nin duvar saati.
 * Kare gelmese de [ilerle] her saniye çağrılır. Üç saniyeden uzun kopukluk satır üretmez.
 */
class DuyuKurucu(private val duvar: (Long) -> Long, private val alici: (Duyu.Satir) -> Unit) {
    /** Seyrek ölçülen alanlar. O saniyede ölçülmediyse son satırın değeri kısa süre sürer. */
    private class Biriken(private val boy: Int, private val omur: Long, private val enBuyuk: Boolean = false) {
        private val top = FloatArray(boy); private val say = IntArray(boy); private var kare = 0
        private var son: FloatArray? = null; private var sonT = 0L
        fun ekle(v: FloatArray) { kare++; for (i in 0 until boy) if (!v[i].isNaN()) { top[i] = if (enBuyuk && say[i] > 0) max(top[i], v[i]) else top[i] + v[i]; say[i]++ } }
        fun al(t: Long): FloatArray? {
            if (kare > 0) { son = FloatArray(boy) { if (say[it] == 0) Float.NaN else if (enBuyuk) top[it] else top[it] / say[it] }; sonT = t }
            top.fill(0f); say.fill(0); kare = 0
            return son?.takeIf { t - sonT <= omur }
        }
        fun sil() { al(0); son = null }
    }

    private val goz = KirpmaSayaci()
    private val iskelet = Biriken(GovdeEkseni.BOY, 1_000); private val el = Biriken(2 * Duyu.EL_BOY, 2_000); private val nesne = Biriken(Duyu.NESNELER.size, 2_000, true); private val ifade = Biriken(Duyu.IFADELER.size, 0)
    private val izler = arrayOf(ElIzi(), ElIzi())
    private var sinir = -1L
    private var kirpma = 0; private var kapaliSure = 0L; private var kapaliMs = 0L; private var olculenMs = 0L; private var gozVar = false
    private var deneme = 0; private var kare = 0; private var kisi: Boolean? = null
    private val bakislar = ArrayList<FloatArray>(); private val baslar = ArrayList<FloatArray>()
    private var gomu: FloatArray? = null
    /** Oyalayan uygulama açık mı, ekran çalışma uygulamasında mı. Bilinmiyorsa null. */
    var oyalayan: Boolean? = null; var calisma: Boolean? = null

    fun sifirla() { sinir = -1; temizle(); iskelet.sil(); el.sil(); nesne.sil(); ifade.sil(); izler.forEach { it.kes() } }

    /** Süresi dolan satırları kapatır. */
    fun ilerle(t: Long) {
        if (sinir >= 0 && (t - sinir > 3_000 || t < sinir - Duyu.ADIM)) sifirla()
        if (sinir < 0) sinir = t + Duyu.ADIM
        while (t >= sinir) { val s = satir(sinir); sinir += Duyu.ADIM; temizle(); alici(s) }
    }

    /**
     * Yüz ağının bir karesi. goruldu: kullanıcının yüzü bulundu mu. kapali: gözün kapalılığı, bilinmiyorsa NaN. ifadeler: [Duyu.IFADELER] sırasıyla.
     */
    fun yuz(t: Long, goruldu: Boolean, kapali: Float, ifadeler: FloatArray?, b: Bakis?) {
        ilerle(t); deneme++
        if (!goruldu) return
        kare++
        ifadeler?.let { ifade.ekle(it) }
        if (!kapali.isNaN()) {
            val once = goz.sonT; val onceKapali = goz.kapali
            if (goz.kare(t, kapali)) kirpma++
            if (goz.biten >= 0) kapaliSure = max(kapaliSure, goz.biten)
            gozVar = true
            if (once >= 0 && t - once <= KirpmaSayaci.BOSLUK) { val d = t - once; olculenMs += d; if (onceKapali && goz.kapali) kapaliMs += d else if (onceKapali || goz.kapali) kapaliMs += d / 2 }
        }
        if (b != null) {
            baslar.add(floatArrayOf(b.kafaX, b.kafaY))
            if (b.gozVar && abs(b.kafaX) < Bakis.GOZ_SINIRI && !goz.kapali) bakislar.add(floatArrayOf(b.x, b.y))
        }
    }

    /** v: [GovdeEkseni.kur]. Vücut bulunamadıysa null. */
    fun iskelet(t: Long, v: FloatArray?) { ilerle(t); iskelet.ekle(v ?: BOS) }
    fun eller(t: Long, l: Array<El?>, g: GovdeYeri?) { ilerle(t); el.ekle(izler[0].olc(t, l[0], g) + izler[1].olc(t, l[1], g)) }
    fun nesneler(t: Long, v: FloatArray) { ilerle(t); nesne.ekle(v) }
    fun gomu(t: Long, v: FloatArray?) { ilerle(t); if (v != null) gomu = v }
    fun kisi(t: Long, gorundu: Boolean) { ilerle(t); kisi = gorundu }

    private fun satir(t: Long): Duyu.Satir {
        val v = FloatArray(Duyu.BOY) { Float.NaN }
        if (gozVar) {
            v[Duyu.KIRPMA] = kirpma.toFloat(); v[Duyu.KAPALI_SURE] = max(kapaliSure, goz.suren(t)) / 1000f
            if (olculenMs > 0) v[Duyu.KAPALI_PAY] = kapaliMs.toFloat() / olculenMs
        }
        v[Duyu.KARE] = kare.toFloat()
        v[Duyu.BAKIS_OYNAMA] = yayilma(bakislar); v[Duyu.BAS_OYNAMA] = yayilma(baslar)
        ifade.al(t)?.copyInto(v, Duyu.IFADE); el.al(t)?.copyInto(v, Duyu.EL); nesne.al(t)?.copyInto(v, Duyu.NESNE); iskelet.al(t)?.copyInto(v, Duyu.ISKELET)
        v[Duyu.YOK] = if (deneme > 0) 1f - kare.toFloat() / deneme else if (kisi == false) 1f else Float.NaN
        oyalayan?.let { v[Duyu.OYALAYAN] = if (it) 1f else 0f }; calisma?.let { v[Duyu.CALISMA_EKRANI] = if (it) 1f else 0f }
        return Duyu.Satir(duvar(t), v, gomu)
    }

    private fun temizle() { kirpma = 0; kapaliSure = 0; kapaliMs = 0; olculenMs = 0; gozVar = false; deneme = 0; kare = 0; kisi = null; bakislar.clear(); baslar.clear(); gomu = null }

    /** Ortalamanın çevresindeki yayılma, derece. Üç kareden azı ölçülmez. */
    private fun yayilma(l: List<FloatArray>): Float {
        if (l.size < 3) return Float.NaN
        var t = 0f; for (k in 0..1) { val o = l.sumOf { it[k].toDouble() }.toFloat() / l.size; for (p in l) t += (p[k] - o) * (p[k] - o) }
        return sqrt(t / l.size)
    }

    companion object {
        private val BOS = FloatArray(GovdeEkseni.BOY) { Float.NaN }

        /** Yüz ağının ifadelerinden [Duyu.IFADELER]: tek olan olduğu gibi, sağı solu olan ortalanır. */
        fun ifadeler(m: Map<String, Float>) = FloatArray(Duyu.IFADELER.size) { i -> val a = Duyu.IFADELER[i]; m[a] ?: run { val l = m[a + "Left"]; val r = m[a + "Right"]; if (l != null && r != null) (l + r) / 2 else l ?: r ?: Float.NaN } }
    }
}

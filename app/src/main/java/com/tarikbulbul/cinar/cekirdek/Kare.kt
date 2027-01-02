package com.tarikbulbul.cinar.cekirdek

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tek bir an, öğrenen modelin gördüğü biçimiyle: bakış, baş, yüzün yeri, yakınlık, gövde, göz kapağı, boyun ve el
 * birlikte tek bir dizidir. Hiçbiri ötekinden ayrı değerlendirilmez. Dik otururken görülen baş hizası, yatarken
 * görülen bakışla birleşip yeni bir "olağan" oluşturamaz.
 *
 * Her sayı kendi birimine bölünür: 1, o ölçüde belirgin bir farktır. Bilinmeyen ölçü NaN'dır.
 */
object Kare {
    const val ADET = 20
    private const val BIC = 13

    // 0-1 bakış, 2-3 baş, 4-5 yüzün yeri (göz arası), 6 yakınlık, 7 gövde, 8 göz kapağı, 9 boynun yüksekliği, 10 öne kayması,
    // 11 başın yana eğimi, 12 elin yüze uzaklığı, 13 ölçüm biçimi, 14 omuz eğimi, 15 boynun yana kayması, 16-19 bilekler
    private val BIRIM = floatArrayOf(5f, 5f, 8f, 8f, 0.7f, 0.7f, 0.12f, 18f, 0.25f, 1.6f, 1.6f, 1.6f, 2f, 1f, 2f, 2f, 0.8f, 0.8f, 0.8f, 0.8f)
    /** Göz ile baştan ölçülen kareler birbirine benzer sayılmaz. */
    private const val BICIM = 3f

    /** kx, ky: oturuşa uyumdan gelen kayma. vucut: VucutHesabi.hesapla() ve ardından eklemler() sonucu. */
    fun kur(u: Int, b: Bakis, kx: FloatArray, ky: FloatArray, vucut: FloatArray?): FloatArray? {
        if (b.boyut <= 0.004f || u == Uzay.BAS && b.bas == null) return null
        val h = if (u == Uzay.GOZ) floatArrayOf(b.x - kx[u], b.y - ky[u], b.kafaX - kx[u], b.kafaY - ky[u])
        else { val x = b.bas!!.sagaSola - kx[u] / Uzay.BAS_X; val y = b.bas.yukariAsagi - ky[u] / Uzay.BAS_Y; floatArrayOf(x, y, x, y) }
        val z = FloatArray(ADET)
        for (i in 0 until 4) z[i] = h[i] / BIRIM[i]
        z[4] = b.yerX / b.boyut / BIRIM[4]; z[5] = b.yerY / b.boyut / BIRIM[5]; z[6] = ln(b.boyut) / BIRIM[6]
        z[7] = (b.bas?.govde ?: Float.NaN) / BIRIM[7]
        z[8] = if (u == Uzay.GOZ) b.kapali / BIRIM[8] else 0f
        // VucutHesabi: 1 boynun yüksekliği, 2 öne kayması, 3 başın yana eğimi, 5 elin yüze uzaklığı.
        for ((i, k) in intArrayOf(1, 2, 3, 5).withIndex()) z[9 + i] = (vucut?.get(k)?.let { if (k == VucutHesabi.EL) VucutHesabi.elUzak(it) else it } ?: Float.NaN) / BIRIM[9 + i]
        z[14] = (vucut?.get(0) ?: Float.NaN) / BIRIM[14]; z[15] = (vucut?.get(4) ?: Float.NaN) / BIRIM[15]
        for (i in 0 until VucutHesabi.EKLEM) z[16 + i] = (vucut?.getOrNull(VucutHesabi.ADET + i) ?: Float.NaN) / BIRIM[16 + i]
        z[BIC] = if (u == Uzay.GOZ) 0f else BICIM
        return z
    }

    /** Gözden mi ölçüldü, baştan mı. */
    fun gozle(z: FloatArray) = z[BIC] == 0f

    /** Karenin bakış haritasındaki yeri. */
    fun uzayX(z: FloatArray) = z[0] * BIRIM[0] * if (gozle(z)) 1f else Uzay.BAS_X
    fun uzayY(z: FloatArray) = z[1] * BIRIM[1] * if (gozle(z)) 1f else Uzay.BAS_Y

    /** Aynı oturuşta başka yöne bakış. Göz ne kadar dönerse baş da yarısından biraz fazla döner. */
    fun cevir(z: FloatArray, x: Float, y: Float) = z.copyOf().also { it[0] += x / BIRIM[0]; it[1] += y / BIRIM[1]; val p = if (gozle(z)) 0.6f else 1f; it[2] += x * p / BIRIM[2]; it[3] += y * p / BIRIM[3] }

    /** Uzaklığın karesi. Birinde bilinmeyen ölçü farka katılmaz. */
    fun uzaklik2(a: FloatArray, b: FloatArray): Float {
        var t = 0f
        for (i in 0 until ADET) { val d = a[i] - b[i]; if (!d.isNaN()) t += d * d }
        return t
    }

    /** Hiza düzeltilince eski hizayla ölçülmüş kare de aynı kadar kayar. u: düzeltmenin yapıldığı uzay. */
    fun kaydir(z: FloatArray, u: Int, dx: Float, dy: Float) {
        val x = if (u == Uzay.GOZ) dx else dx / Uzay.BAS_X; val y = if (u == Uzay.GOZ) dy else dy / Uzay.BAS_Y
        z[0] -= x / BIRIM[0]; z[1] -= y / BIRIM[1]; z[2] -= x / BIRIM[2]; z[3] -= y / BIRIM[3]
    }

    /** Yalnız bakış yönünün farkı. */
    fun bakisUzakligi2(a: FloatArray, b: FloatArray): Float = (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1])

    fun enYakin2(l: List<FloatArray>, z: FloatArray): Float = l.minOfOrNull { uzaklik2(it, z) } ?: Float.MAX_VALUE

    /**
     * Birbirinden farklı en çok n gerçek kare. Uzun süren duruş çok kareyle temsil edilmez: 15 dakikalık duruş ile
     * 25 dakikalık duruş eşit ağırlıkta kalır. Bir benzeri daha görülmemiş tekil kareler alınmaz.
     */
    fun sec(hepsi: List<FloatArray>, n: Int, yalnizEle: Boolean = true): List<FloatArray> {
        if (hepsi.isEmpty()) return emptyList()
        val adim = max(1, hepsi.size / 240)
        var l = hepsi.filterIndexed { i, _ -> i % adim == 0 }
        if (yalnizEle && l.size >= 30) l = l.filter { z -> var k = 0; for (q in l) if (uzaklik2(q, z) < YAKIN2) k++; k >= 4 }.ifEmpty { return emptyList() }
        // İlk kare, ötekilere en yakın olandır. Sonra hep eldekilere en uzak kare eklenir.
        val s = arrayListOf(l.minByOrNull { z -> l.sumOf { uzaklik2(it, z).toDouble() } }!!)
        val d = FloatArray(l.size) { uzaklik2(l[it], s[0]) }
        while (s.size < min(n, l.size)) {
            val i = d.indices.maxByOrNull { d[it] }!!
            if (d[i] < AYNI2) break
            s.add(l[i]); for (k in d.indices) d[k] = min(d[k], uzaklik2(l[k], l[i]))
        }
        return s
    }

    private const val YAKIN2 = 3f
    private const val AYNI2 = 0.2f

    private const val HANE = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"
    private const val YOK = 262_143

    fun yaz(l: List<FloatArray>): String = buildString {
        for (z in l) for (v in z) { val k = if (v.isNaN()) YOK else ((v * 100).roundToInt() + 131_072).coerceIn(0, YOK - 1); append(HANE[k shr 12]).append(HANE[k shr 6 and 63]).append(HANE[k and 63]) }
    }

    fun oku(m: String): List<FloatArray>? {
        val n = ADET * 3; if (m.isEmpty() || m.length % n != 0) return null
        return List(m.length / n) { i -> FloatArray(ADET) { j ->
            val p = i * n + j * 3; var k = 0
            for (c in 0..2) { val h = HANE.indexOf(m[p + c]); if (h < 0) return null; k = (k shl 6) or h }
            if (k == YOK) Float.NaN else (k - 131_072) / 100f
        } }
    }
}

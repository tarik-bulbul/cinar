package com.tarikbulbul.cinar.cekirdek

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Konum { ICERIDE, USTTE, YANDA, ALTTA }

/**
 * Çalışırken bakılan alan. Öğrenme süresindeki bakışların yoğunluk haritasından çıkar.
 * Önce bakışların %95'ini taşıyan en yoğun bölge bulunur. Sonra üst yükseklik sınırı konur.
 * Birden çok bakış yeri olabilir: ekran, defter, kitap.
 */
class Bolge private constructor(
    val yogunluk: FloatArray,
    private val maske: BooleanArray,
    val ust: Float, val alt: Float, val sol: Float, val sag: Float,
    val ortaX: Float, val ortaY: Float,
) {
    fun konum(x: Float, y: Float): Konum = when {
        maske[hucre(x, y)] -> Konum.ICERIDE
        y > ust -> Konum.USTTE
        x < sol || x > sag -> Konum.YANDA
        y < alt -> Konum.ALTTA
        else -> Konum.ICERIDE
    }

    fun icinde(sutun: Int, satir: Int) = maske[satir * SUTUN + sutun]

    /** Kullanıcı "çalışıyordum" dedi. O sırada bakılan yer de çalışma alanıdır. */
    fun genislet(noktalar: List<FloatArray>): Bolge {
        val y = maske.copyOf()
        for (p in noktalar) isaretle(y, hucre(p[0], p[1]), 2)
        return Bolge(yogunluk, y, ust, alt, sol, sag, ortaX, ortaY)
    }

    fun yaz(): String = buildString {
        for (v in floatArrayOf(ust, alt, sol, sag, ortaX, ortaY)) append((v * 100).roundToInt() / 100f).append(' ')
        val enCok = yogunluk.max().coerceAtLeast(1e-9f)
        for (i in yogunluk.indices) {
            append(if (maske[i]) '1' else '0')
            append(HANE[(yogunluk[i] / enCok * 35).roundToInt()])
        }
    }

    companion object {
        const val SUTUN = 60
        const val SATIR = 50
        const val X0 = -60f
        const val Y0 = -60f
        const val ADIM = 2f
        private const val HANE = "0123456789abcdefghijklmnopqrstuvwxyz"

        fun hucre(x: Float, y: Float): Int {
            val s = ((x - X0) / ADIM).toInt().coerceIn(0, SUTUN - 1)
            val t = ((y - Y0) / ADIM).toInt().coerceIn(0, SATIR - 1)
            return t * SUTUN + s
        }

        fun kur(xs: FloatArray, ys: FloatArray, pay: Float): Bolge? {
            if (xs.size < 50) return null
            val ham = FloatArray(SUTUN * SATIR)
            for (i in xs.indices) ham[hucre(xs[i], ys[i])] += 1f / xs.size
            val yumusak = bulanik(ham)

            // Yoğunluğu en yüksek hücrelerden başlayarak %95 dolana kadar al.
            val sira = yumusak.indices.sortedByDescending { yumusak[it] }
            val maske = BooleanArray(ham.size)
            var toplam = 0f
            for (i in sira) {
                if (toplam >= 0.95f || yumusak[i] <= 0f) break
                toplam += yumusak[i]
                maske[i] = true
            }
            val genis = maske.copyOf()
            val halka = max(1, (pay / ADIM).roundToInt())
            for (i in maske.indices) if (maske[i]) isaretle(genis, i, halka)

            val sx = xs.sortedArray(); val sy = ys.sortedArray()
            fun yuzdelik(d: FloatArray, p: Float) = d[(p * (d.size - 1)).roundToInt()]
            return Bolge(
                yumusak, genis,
                ust = yuzdelik(sy, 0.97f) + pay,
                alt = yuzdelik(sy, 0.02f) - 12f - pay,
                sol = yuzdelik(sx, 0.02f) - 2f - pay,
                sag = yuzdelik(sx, 0.98f) + 2f + pay,
                ortaX = yuzdelik(sx, 0.5f),
                ortaY = yuzdelik(sy, 0.5f),
            )
        }

        fun oku(metin: String): Bolge? {
            val p = metin.trim().split(' ')
            if (p.size != 7 || p[6].length != SUTUN * SATIR * 2) return null
            val s = p.take(6).map { it.toFloatOrNull() ?: return null }
            val y = FloatArray(SUTUN * SATIR) { HANE.indexOf(p[6][it * 2 + 1]).coerceAtLeast(0) / 35f }
            val m = BooleanArray(SUTUN * SATIR) { p[6][it * 2] == '1' }
            return Bolge(y, m, s[0], s[1], s[2], s[3], s[4], s[5])
        }

        private fun isaretle(m: BooleanArray, i: Int, halka: Int) {
            val s = i % SUTUN; val t = i / SUTUN
            for (dt in -halka..halka) for (ds in -halka..halka) {
                if (dt * dt + ds * ds > halka * halka + 1) continue
                val a = s + ds; val b = t + dt
                if (a in 0 until SUTUN && b in 0 until SATIR) m[b * SUTUN + a] = true
            }
        }

        private fun bulanik(g: FloatArray): FloatArray {
            val c = FloatArray(9) { exp(-((it - 4) * (it - 4)) / (2f * 1.5f * 1.5f)) }
            val t = c.sum()
            val ara = FloatArray(g.size); val son = FloatArray(g.size)
            for (y in 0 until SATIR) for (x in 0 until SUTUN) {
                var v = 0f
                for (k in -4..4) v += c[k + 4] * g[y * SUTUN + min(SUTUN - 1, max(0, x + k))]
                ara[y * SUTUN + x] = v / t
            }
            for (y in 0 until SATIR) for (x in 0 until SUTUN) {
                var v = 0f
                for (k in -4..4) v += c[k + 4] * ara[min(SATIR - 1, max(0, y + k)) * SUTUN + x]
                son[y * SUTUN + x] = v / t
            }
            return son
        }
    }
}

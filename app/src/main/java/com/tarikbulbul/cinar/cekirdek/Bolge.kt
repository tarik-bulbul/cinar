package com.tarikbulbul.cinar.cekirdek

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Konum { ICERIDE, USTTE, YANDA, ALTTA }

/**
 * Çalışırken bakılan alan. Öğrenme süresindeki bakışların yoğunluk haritasından çıkar.
 * Bakışların %93'ünü taşıyan en yoğun bölge alınır. Kalan %7, çevreye kısa bakışlar ve düşünürken
 * kaçan gözdür. Alan sınırları ve üst yükseklik sınırı bu yoğun bölgeden çıkar.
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
    fun maskede(x: Float, y: Float) = maske[hucre(x, y)]

    /** Kullanıcı "çalışıyordum" dedi. O sırada bakılan yer de çalışma alanıdır. */
    fun genislet(noktalar: List<FloatArray>): Bolge {
        if (noktalar.isEmpty()) return this
        val y = maske.copyOf()
        for (p in noktalar) isaretle(y, hucre(p[0], p[1]), 2)
        // Eklenen yer yoğunluğa da girer. Kullanılmazsa birkaç oturumda kendiliğinden silinir.
        val yeni = y.indices.filter { y[it] && !maske[it] }
        val h = FloatArray(yogunluk.size) { yogunluk[it] * (1 - EK_PAY) }
        for (i in yeni) h[i] += EK_PAY / yeni.size
        return Bolge(if (yeni.isEmpty()) yogunluk else h, y, ust, alt, sol, sag, ortaX, ortaY)
    }

    /** Yeni oturumun bakışlarıyla tazelenir. oran: yeni bilginin payı. */
    fun tazele(xs: FloatArray, ys: FloatArray, pay: Float, oran: Float): Bolge {
        val y = kur(xs, ys, pay) ?: return this
        val h = FloatArray(yogunluk.size) { yogunluk[it] * (1 - oran) + y.yogunluk[it] * oran }
        fun k(a: Float, b: Float) = a * (1 - oran) + b * oran
        return Bolge(h, maskeCikar(h, pay), k(ust, y.ust), k(alt, y.alt), k(sol, y.sol), k(sag, y.sag), k(ortaX, y.ortaX), k(ortaY, y.ortaY))
    }

    /** Noktanın alanın dikdörtgenine uzaklığı, derece. */
    fun uzaklik(x: Float, y: Float): Float {
        val dx = max(0f, max(sol - x, x - sag)); val dy = max(0f, max(alt - y, y - ust))
        return sqrt(dx * dx + dy * dy)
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
        const val SUTUN = 90
        const val SATIR = 50
        const val X0 = -90f
        const val Y0 = -60f
        const val ADIM = 2f
        private const val EK_PAY = 0.2f
        private const val ADA_PAY = 0.08f
        private const val HANE = "0123456789abcdefghijklmnopqrstuvwxyz"

        fun hucre(x: Float, y: Float): Int {
            val s = ((x - X0) / ADIM).toInt().coerceIn(0, SUTUN - 1)
            val t = ((y - Y0) / ADIM).toInt().coerceIn(0, SATIR - 1)
            return t * SUTUN + s
        }

        fun histogram(xs: FloatArray, ys: FloatArray): FloatArray {
            val ham = FloatArray(SUTUN * SATIR)
            for (i in xs.indices) ham[hucre(xs[i], ys[i])] += 1f / xs.size
            return bulanik(ham)
        }

        private const val YOGUN_PAY = 0.93f

        /** Yoğunluğu en yüksek hücrelerden başlayarak pay dolana kadar alır. */
        private fun cekirdek(yumusak: FloatArray, oran: Float): BooleanArray {
            val sira = yumusak.indices.sortedByDescending { yumusak[it] }
            val maske = BooleanArray(yumusak.size)
            var toplam = 0f
            for (i in sira) {
                if (toplam >= oran || yumusak[i] <= 0f) break
                toplam += yumusak[i]
                maske[i] = true
            }
            // Ana alandan kopuk ve az bakılan adacık çalışma yeri değildir.
            val gorulen = BooleanArray(maske.size); val yigin = ArrayDeque<Int>()
            for (b in maske.indices) {
                if (!maske[b] || gorulen[b]) continue
                val ada = ArrayList<Int>(); var kutle = 0f
                yigin.addLast(b); gorulen[b] = true
                while (yigin.isNotEmpty()) {
                    val i = yigin.removeLast(); ada.add(i); kutle += yumusak[i]
                    val s = i % SUTUN; val t = i / SUTUN
                    for (dt in -1..1) for (ds in -1..1) {
                        val x = s + ds; val y = t + dt
                        if (x !in 0 until SUTUN || y !in 0 until SATIR) continue
                        val k = y * SUTUN + x
                        if (maske[k] && !gorulen[k]) { gorulen[k] = true; yigin.addLast(k) }
                    }
                }
                if (kutle < ADA_PAY) for (i in ada) maske[i] = false
            }
            return maske
        }

        private fun maskeCikar(yumusak: FloatArray, pay: Float): BooleanArray {
            val maske = cekirdek(yumusak, YOGUN_PAY)
            val genis = maske.copyOf()
            val halka = max(1, (pay / ADIM).roundToInt())
            for (i in maske.indices) if (maske[i]) isaretle(genis, i, halka)
            return genis
        }

        fun kur(xs: FloatArray, ys: FloatArray, pay: Float): Bolge? {
            if (xs.size < 50) return null
            val yumusak = histogram(xs, ys)
            val genis = maskeCikar(yumusak, pay)

            // Sınırlar seyrek bakışlardan etkilenmesin diye yalnız yoğun hücrelerdeki noktalar sayılır.
            val cekirdek = cekirdek(yumusak, 0.90f)
            val yer = xs.indices.filter { cekirdek[hucre(xs[it], ys[it])] }
            if (yer.size < 30) return null
            val sx = FloatArray(yer.size) { xs[yer[it]] }.also { it.sort() }; val sy = FloatArray(yer.size) { ys[yer[it]] }.also { it.sort() }
            fun yuzdelik(d: FloatArray, p: Float) = d[(p * (d.size - 1)).roundToInt()]
            return Bolge(
                yumusak, genis,
                ust = yuzdelik(sy, 0.985f) + pay,
                alt = yuzdelik(sy, 0.02f) - 12f - pay,
                sol = yuzdelik(sx, 0.01f) - 2f - pay,
                sag = yuzdelik(sx, 0.99f) + 2f + pay,
                ortaX = yuzdelik(sx, 0.5f),
                ortaY = yuzdelik(sy, 0.5f),
            )
        }

        /** Göz ayarından: ekranın dört kenarının bakış açıları bilinir. */
        fun ekran(sol: Float, sag: Float, alt: Float, ust: Float, pay: Float): Bolge? {
            val n = 48
            val xs = FloatArray(n * n) { sol + (sag - sol) * (it % n + 0.5f) / n }
            val ys = FloatArray(n * n) { alt + (ust - alt) * (it / n + 0.5f) / n }
            return kur(xs, ys, pay)
        }

        fun oku(metin: String): Bolge? {
            val p = metin.trim().split(' ')
            if (p.size != 7 || p[6].length != SUTUN * SATIR * 2) return null
            val s = p.take(6).map { it.toFloatOrNull() ?: return null }
            val y = FloatArray(SUTUN * SATIR) { HANE.indexOf(p[6][it * 2 + 1]).coerceAtLeast(0) / 35f }
            val t = y.sum().coerceAtLeast(1e-9f)
            for (i in y.indices) y[i] /= t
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

package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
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
 * Birden çok bakış yeri olabilir: ekran, defter, tahta.
 */
class Bolge private constructor(
    val yogunluk: FloatArray,
    private val maske: BooleanArray,
    val ust: Float, val alt: Float, val sol: Float, val sag: Float,
    val ortaX: Float, val ortaY: Float,
    adalar: List<Ada>? = null,
) {
    /** Bakışın toplandığı yerlerden biri. Tablet ve defter aynı haritada iki ayrı adadır. */
    class Ada(val ust: Float, val alt: Float, val sol: Float, val sag: Float, val ortaX: Float, val ortaY: Float) {
        fun icinde(x: Float, y: Float) = x in sol..sag && y in alt..ust
        fun uzaklik(x: Float, y: Float): Float {
            val dx = max(0f, max(sol - x, x - sag)); val dy = max(0f, max(alt - y, y - ust))
            return sqrt(dx * dx + dy * dy)
        }
    }

    val adalar: List<Ada> = adalar ?: listOf(Ada(ust, alt, sol, sag, ortaX, ortaY))

    fun konum(x: Float, y: Float): Konum {
        if (maske[hucre(x, y)] || adalar.any { it.icinde(x, y) }) return Konum.ICERIDE
        if (y > ust) return Konum.USTTE
        val a = enYakinAda(x, y)
        return if (x < a.sol || x > a.sag) Konum.YANDA else if (y < a.alt) Konum.ALTTA else Konum.YANDA
    }

    fun enYakinAda(x: Float, y: Float): Ada = if (adalar.size == 1) adalar[0] else adalar.minByOrNull { it.uzaklik(x, y) * 10 + abs(x - it.ortaX) + abs(y - it.ortaY) }!!

    /** İki bilgi birlikte geçerlidir: kalıcı kayıt ve bu oturum. Biri ötekini daraltmaz. */
    fun birlestir(b: Bolge, pay: Float): Bolge {
        val h = FloatArray(yogunluk.size) { yogunluk[it] * (1 - pay) + b.yogunluk[it] * pay }
        val m = BooleanArray(maske.size) { maske[it] || b.maske[it] }
        return Bolge(h, m, max(ust, b.ust), min(alt, b.alt), min(sol, b.sol), max(sag, b.sag), ortaX * (1 - pay) + b.ortaX * pay, ortaY * (1 - pay) + b.ortaY * pay, adalar + b.adalar)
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
        return Bolge(if (yeni.isEmpty()) yogunluk else h, y, ust, alt, sol, sag, ortaX, ortaY, adalar)
    }

    /** Yeni oturumun bakışlarıyla tazelenir. oran: yeni bilginin payı. */
    fun tazele(xs: FloatArray, ys: FloatArray, pay: Float, oran: Float): Bolge {
        val y = kur(xs, ys, pay) ?: return this
        val h = FloatArray(yogunluk.size) { yogunluk[it] * (1 - oran) + y.yogunluk[it] * oran }
        fun k(a: Float, b: Float) = a * (1 - oran) + b * oran
        return Bolge(h, maskeCikar(h, pay), k(ust, y.ust), k(alt, y.alt), k(sol, y.sol), k(sag, y.sag), k(ortaX, y.ortaX), k(ortaY, y.ortaY))
    }

    /** Noktanın alanın dikdörtgenine uzaklığı, derece. */
    fun uzaklik(x: Float, y: Float): Float = adalar.minOf { it.uzaklik(x, y) }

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

        fun histogram(xs: FloatArray, ys: FloatArray): FloatArray = bulanik(sayim(xs, ys))

        private fun sayim(xs: FloatArray, ys: FloatArray) = FloatArray(SUTUN * SATIR).also { for (i in xs.indices) it[hucre(xs[i], ys[i])] += 1f / xs.size }

        private const val YOGUN_PAY = 0.93f

        /**
         * Yoğunluğu en yüksek hücrelerden başlayarak, gerçek bakışların oran kadarını kapsayana dek alır (en yüksek
         * yoğunluklu bölge, Hyndman 1996). Pay bulanık haritadan değil ham sayımdan dolar. Yoksa alan, bulanıklaştırma
         * kadar olduğundan geniş çıkar.
         */
        private fun cekirdek(yumusak: FloatArray, oran: Float, ham: FloatArray = yumusak): BooleanArray {
            val sira = yumusak.indices.sortedByDescending { yumusak[it] }
            val maske = BooleanArray(yumusak.size)
            var toplam = 0f
            for (i in sira) {
                if (toplam >= oran || yumusak[i] <= 0f) break
                toplam += ham[i]
                maske[i] = true
            }
            // Ana alandan kopuk ve az bakılan adacık çalışma yeri değildir.
            for (ada in parcala(maske)) if (ada.sumOf { ham[it].toDouble() } < ADA_PAY) for (i in ada) maske[i] = false
            return maske
        }

        private fun maskeCikar(yumusak: FloatArray, pay: Float, ham: FloatArray = yumusak): BooleanArray {
            val maske = cekirdek(yumusak, YOGUN_PAY, ham)
            val genis = maske.copyOf()
            val halka = max(1, (pay / ADIM).roundToInt())
            for (i in maske.indices) if (maske[i]) isaretle(genis, i, halka)
            return genis
        }

        fun kur(xs: FloatArray, ys: FloatArray, pay: Float): Bolge? {
            if (xs.size < 50) return null
            val ham = sayim(xs, ys); val yumusak = bulanik(ham)
            val genis = maskeCikar(yumusak, pay, ham)

            // Sınırlar seyrek bakışlardan etkilenmesin diye yalnız yoğun hücrelerdeki noktalar sayılır.
            val cekirdek = cekirdek(yumusak, 0.90f, ham)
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

        /**
         * Hazır yoğunluklardan harita. Her yoğunluk kendi başına bir çalışma bloğudur ve çekirdeği ayrı bulunur.
         * Böylece günlerce yalnız tablete bakmak, daha önce öğretilen kitabı haritadan silemez.
         * hos: alanın dışına tanınan payın çarpanı, eğitim olgunlaştıkça küçülür.
         * payi: bloğun ortalamadaki ağırlığı. kesin: bloğun yeri tek başına yeter mi, yoksa ortalamada da öne çıkmalı mı.
         */
        fun kur(bloklar: List<Seyrek>, payi: FloatArray, kesin: BooleanArray, pay: Float, hos: Float = 1f): Bolge? {
            if (bloklar.isEmpty()) return null
            val n = SUTUN * SATIR
            val t = payi.sum().coerceAtLeast(1e-6f)
            val ort = FloatArray(n); val ham = FloatArray(n)
            for ((k, b) in bloklar.withIndex()) { val h = b.sayim; for (i in 0 until n) { ort[i] += b.yogunluk[i] * payi[k] / t; ham[i] += h[i] * payi[k] / t } }
            val cek = cekirdek(ort, YOGUN_PAY, ham)
            for ((k, b) in bloklar.withIndex()) if (kesin[k] && bloklar.size > 1) { val c = cekirdek(b.yogunluk, YOGUN_PAY, b.sayim); for (i in 0 until n) if (c[i]) cek[i] = true }
            val genis = cek.copyOf(); val halka = max(1, (pay / ADIM).roundToInt())
            for (i in 0 until n) if (cek[i]) isaretle(genis, i, halka)
            val adalar = parcala(cek).mapNotNull { ada(it, ham, pay, hos) }
            if (adalar.isEmpty()) return null
            val sira = ort.indices.filter { cek[it] }
            return Bolge(
                ort, genis, adalar.maxOf { it.ust }, adalar.minOf { it.alt }, adalar.minOf { it.sol }, adalar.maxOf { it.sag },
                yuzde(sira.map { X0 + (it % SUTUN + 0.5f) * ADIM to ham[it] }, 0.5f), yuzde(sira.map { Y0 + (it / SUTUN + 0.5f) * ADIM to ham[it] }, 0.5f), adalar,
            )
        }

        private fun ada(l: List<Int>, h: FloatArray, pay: Float, hos: Float): Ada? {
            val x = l.map { X0 + (it % SUTUN + 0.5f) * ADIM to h[it] }; val y = l.map { Y0 + (it / SUTUN + 0.5f) * ADIM to h[it] }
            if (x.sumOf { it.second.toDouble() } <= 0.0) return null
            val alt = yuzde(y, 0.02f)
            return Ada(yuzde(y, 0.985f) + pay, alt - altPayi(alt) * hos - pay, yuzde(x, 0.01f) - 2f * hos - pay, yuzde(x, 0.99f) + 2f * hos + pay, yuzde(x, 0.5f), yuzde(y, 0.5f))
        }

        private fun yuzde(l: List<Pair<Float, Float>>, p: Float): Float {
            val s = l.sortedBy { it.first }; val t = s.sumOf { it.second.toDouble() }.toFloat() * p
            var a = 0f
            for (q in s) { a += q.second; if (a >= t) return q.first }
            return s.last().first
        }

        /**
         * Ağırlıklı bakış yerlerindeki noktaların sırası. Sürenin yarısını alan yer ağırlıklıdır. Daha az bakılan yer
         * ancak en az iki ayrı kez dönülmüşse sayılır: Kitaba dönülür, pencereye bir kez dalınır. Çok dağınıksa null.
         */
        fun agirlikli(xs: FloatArray, ys: FloatArray, t: LongArray): IntArray? {
            val ham = sayim(xs, ys); val h = bulanik(ham)
            val no = IntArray(h.size) { -1 }
            val l = parcala(cekirdek(h, 0.95f, ham)); if (l.isEmpty()) return null
            l.forEachIndexed { k, a -> for (i in a) no[i] = k }
            val sayi = IntArray(l.size); val kez = IntArray(l.size); val son = LongArray(l.size) { Long.MIN_VALUE / 2 }
            for (i in xs.indices) { val k = no[hucre(xs[i], ys[i])]; if (k < 0) continue; sayi[k]++; if (t[i] - son[k] > 3_000) kez[k]++; son[k] = t[i] }
            val enCok = sayi.indices.maxByOrNull { sayi[it] }!!
            val tut = BooleanArray(l.size) { it == enCok || sayi[it] >= xs.size / 2 || kez[it] >= 2 && sayi[it] >= xs.size * 0.12f }
            val s = xs.indices.filter { i -> no[hucre(xs[i], ys[i])].let { it >= 0 && tut[it] } }
            return if (s.size < xs.size / 2) null else s.toIntArray()
        }

        /**
         * Aşağı bakmaya verilen pay. Yalnız tablet biliniyorsa masaya eğilip yazmak hoş görülür. Masadaki defter de
         * biliniyorsa onun altı artık çalışma yeri değildir.
         */
        private fun altPayi(alt: Float) = (12f + (alt + 22f) * 0.6f).coerceIn(2f, 12f)

        /** Maskenin birbirinden kopuk parçaları. */
        private fun parcala(maske: BooleanArray): List<List<Int>> {
            val gorulen = BooleanArray(maske.size); val yigin = ArrayDeque<Int>(); val sonuc = ArrayList<List<Int>>()
            for (b in maske.indices) {
                if (!maske[b] || gorulen[b]) continue
                val ada = ArrayList<Int>()
                yigin.addLast(b); gorulen[b] = true
                while (yigin.isNotEmpty()) {
                    val i = yigin.removeLast(); ada.add(i)
                    val s = i % SUTUN; val t = i / SUTUN
                    for (dt in -1..1) for (ds in -1..1) {
                        val x = s + ds; val y = t + dt
                        if (x !in 0 until SUTUN || y !in 0 until SATIR) continue
                        val k = y * SUTUN + x
                        if (maske[k] && !gorulen[k]) { gorulen[k] = true; yigin.addLast(k) }
                    }
                }
                sonuc.add(ada)
            }
            return sonuc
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

        fun bulanik(g: FloatArray): FloatArray {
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

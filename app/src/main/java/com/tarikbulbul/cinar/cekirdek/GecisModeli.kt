package com.tarikbulbul.cinar.cekirdek

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Geçiş modeli: odak → kopma → dağılma → dönüş. Dört durumlu gizli Markov modeli; gözlemi Seyir'in hece hece yargısı (l) ve
 * onun değişimidir. Canlıda yalnız geçmişle süzer ([GecisSuzgeci]), geçmiş anlarda öncesi ve sonrasıyla düzler ([duzle]).
 *
 * odak, dagilma: iki durumda yargının olağan düzeyi. yayilma: düzeyin oynaması. artis: kopmada 8 saniyelik değişim, dönüşte
 * eksi işaretlisi. sureler: durumların ortalama süresi, hece. Hepsi kullanıcının yanıtlarından; az yanıtta öncül ağır basar.
 */
class GecisModeli(val odak: Float, val dagilma: Float, val yayilma: Float, val artis: Float, val artisYayilma: Float, val sureler: FloatArray) {
    private fun gauss(x: Float, m: Float, s: Float) = -(x - m) * (x - m) / (2 * s * s) - ln(s)

    /** Durum başına gözlem log-olasılığı. Komşu yargılar aynı heceleri paylaşır, bağımsız kanıt değildir: üs küçültülür. */
    internal fun gozlem(l: Float, d: Float, o: FloatArray) {
        val orta = (odak + dagilma) / 2
        o[ODAK] = gauss(l, odak, yayilma) + gauss(d, 0f, artisYayilma); o[KOPMA] = gauss(l, orta, 1.5f * yayilma) + gauss(d, artis, artisYayilma)
        o[DAGILMA] = gauss(l, dagilma, yayilma) + gauss(d, 0f, artisYayilma); o[DONUS] = gauss(l, orta, 1.5f * yayilma) + gauss(d, -artis, artisYayilma)
        for (k in 0 until N) o[k] *= US
    }

    /** a'dan b'ye geçiş olasılığı. carpan: davranış alışılmış sırasından çıkmışsa durumun bitme olasılığı artar. */
    internal fun gecis(a: Int, b: Int, carpan: Float): Float { val c = min(0.5f, (if (a == ODAK || a == DAGILMA) carpan else 1f) / sureler[a])
        return if (a == b) 1 - c else c * when (a) { ODAK -> if (b == KOPMA) 1f else 0f; DAGILMA -> if (b == DONUS) 1f else 0f
            KOPMA -> if (b == DAGILMA) SURER else if (b == ODAK) 1 - SURER else 0f; else -> if (b == ODAK) SURER else if (b == DAGILMA) 1 - SURER else 0f } }

    internal fun baslangic(): FloatArray { val t = sureler.sum(); return FloatArray(N) { sureler[it] / t } }

    /**
     * Geçmiş bir dizinin durumları, öncesi ve sonrasıyla. izin: hece ve durum başına, kullanıcının sözüyle uyuşuyor mu.
     * Yalnız bu modelin ölçülerini kurmak içindir; sonucu sınava, kapıya ya da Kurul'a girmez. gecisler: verilirse beklenen geçişler eklenir.
     */
    fun duzle(l: FloatArray, saskin: FloatArray?, izin: (Int, Int) -> Boolean = { _, _ -> true }, gecisler: Array<FloatArray>? = null): Array<FloatArray> {
        val n = l.size; val g = Array(n) { FloatArray(N) }; if (n == 0) return g
        val o = Array(n) { t -> FloatArray(N).also { q -> gozlem(l[t], fark(l, t), q); val e = q.max(); for (k in 0 until N) q[k] = if (izin(t, k)) exp(q[k] - e) else exp(q[k] - e) * 1e-4f } }
        val a = Array(n) { FloatArray(N) }; val b = Array(n) { FloatArray(N) { 1f } }; val p0 = baslangic()
        fun oranla(q: FloatArray) { val t = q.sum().coerceAtLeast(1e-30f); for (k in 0 until N) q[k] /= t }
        for (t in 0 until n) { val c = carpan(saskin?.get(t)); for (k in 0 until N) { var s = 0f; if (t == 0) s = p0[k] else for (j in 0 until N) s += a[t - 1][j] * gecis(j, k, c); a[t][k] = s * o[t][k] }; oranla(a[t]) }
        for (t in n - 2 downTo 0) { val c = carpan(saskin?.get(t + 1)); for (j in 0 until N) { var s = 0f; for (k in 0 until N) s += gecis(j, k, c) * o[t + 1][k] * b[t + 1][k]; b[t][j] = s }; oranla(b[t]) }
        for (t in 0 until n) { for (k in 0 until N) g[t][k] = a[t][k] * b[t][k]; oranla(g[t]) }
        if (gecisler != null) for (t in 0 until n - 1) { val c = carpan(saskin?.get(t + 1)); var s = 0f; val q = Array(N) { j -> FloatArray(N) { k -> (a[t][j] * gecis(j, k, c) * o[t + 1][k] * b[t + 1][k]).also { s += it } } }
            if (s > 0f) for (j in 0 until N) for (k in 0 until N) gecisler[j][k] += q[j][k] / s }
        return g
    }

    internal fun yaz(c: DataOutputStream) { for (x in floatArrayOf(odak, dagilma, yayilma, artis, artisYayilma) + sureler) c.writeFloat(x) }

    /** Yanıtlanmış bir anın yargı dizisi, onu görmemiş üyelerden. y: 0 odak, 0,5 kısmen, 1 dağılma. sure: "ne zamandır" yanıtı, hece; 0 bilinmiyor. */
    class Ornek(val l: FloatArray, val saskin: FloatArray?, val y: Float, val sure: Int)

    companion object {
        const val ODAK = 0; const val KOPMA = 1; const val DAGILMA = 2; const val DONUS = 3; const val N = 4
        /** Kopmanın dağılmaya, dönüşün odağa varma olasılığı. */ private const val SURER = 0.75f
        private const val US = 0.5f
        /** Öncül: hiç yanıt yokken. Odak 12 dakika, dağılma 4 dakika, geçişler 24 saniye sürer. */
        val ONCUL = GecisModeli(-1.2f, 1.2f, 1.2f, 0.8f, 0.6f, floatArrayOf(180f, 6f, 60f, 6f))

        internal fun fark(l: FloatArray, t: Int) = if (t >= 2) l[t] - l[t - 2] else 0f
        internal fun carpan(saskin: Float?): Float = if (saskin == null) 1f else exp(0.7f * saskin).coerceIn(0.5f, 4f)

        internal fun oku(c: DataInputStream): GecisModeli { fun f() = c.readFloat().also { require(it.isFinite()) }
            return GecisModeli(f(), f(), f(), f(), f(), FloatArray(N) { f() }).also { require(it.yayilma > 0f && it.artisYayilma > 0f && it.sureler.all { s -> s >= 1f }) } }

        /** Söylenen sürenin sayılan bölümü: süre kabadır, başından beşte biri alınmaz. */
        fun kesin(sure: Int) = sure * 4 / 5

        /**
         * Ölçüler kullanıcının yanıtlarından, üç tur düzlemeyle. Yanıtın son 20 saniyesi, süresi söylenmişse o süre boyunca söylenen
         * hâldir; öncesi bilinmez ve serbesttir. Her yanıt aynı ağırlıkta sayılır: uzun dizi çok örnek değildir.
         */
        fun ogren(l: List<Ornek>): GecisModeli {
            val o = ONCUL; if (l.isEmpty()) return o
            // Söylenen süreler: durumun içindeki rastgele bir anda geçen süre, üstel sürede ortalama sürenin kendisidir.
            fun sure(y: Float, k: Int): Float { val q = l.filter { it.y == y && it.sure > 0 }; return ((8 * o.sureler[k] + q.sumOf { it.sure }) / (8 + q.size)).coerceIn(15f, 600f) }
            var m = GecisModeli(o.odak, o.dagilma, o.yayilma, o.artis, o.artisYayilma, floatArrayOf(sure(0f, ODAK), o.sureler[KOPMA], sure(1f, DAGILMA), o.sureler[DONUS]))
            repeat(3) {
                val w = FloatArray(N); val t = FloatArray(N); val t2 = FloatArray(N); var aw = 0f; var at = 0f; var a2 = 0f; var dw = 0f; var d2 = 0f; val gc = Array(N) { FloatArray(N) }
                for (q in l) { val n = q.l.size; if (n == 0) continue; val kes = maxOf(5, kesin(q.sure)); val pay = 4f / n
                    val g = m.duzle(q.l, q.saskin, { i, k -> i < n - kes || (if (q.y > 0.5f) k == DAGILMA else if (q.y < 0.5f) k == ODAK else true) }, gc)
                    for (i in 0 until n) { val d = fark(q.l, i); for (k in 0 until N) { val p = g[i][k] * pay; w[k] += p; t[k] += p * q.l[i]; t2[k] += p * q.l[i] * q.l[i] }
                        val p = (g[i][KOPMA] + g[i][DONUS]) * pay; aw += p; at += (g[i][KOPMA] - g[i][DONUS]) * pay * d; a2 += p * d * d; dw += (g[i][ODAK] + g[i][DAGILMA]) * pay; d2 += (g[i][ODAK] + g[i][DAGILMA]) * pay * d * d } }
                // Öncül on yanıt ağırlığındadır.
                val on = 40f; fun orta(k: Int, b: Float) = (on * b + t[k]) / (on + w[k])
                val mo = orta(ODAK, o.odak).coerceAtMost(-0.3f); val md = orta(DAGILMA, o.dagilma).coerceAtLeast(0.3f)
                val s2 = (2 * on * o.yayilma * o.yayilma + (t2[ODAK] - 2 * mo * t[ODAK] + mo * mo * w[ODAK]) + (t2[DAGILMA] - 2 * md * t[DAGILMA] + md * md * w[DAGILMA])) / (2 * on + w[ODAK] + w[DAGILMA])
                val ar = ((on * o.artis + at) / (on + aw)).coerceAtLeast(0.2f); val as2 = (2 * on * o.artisYayilma * o.artisYayilma + d2 + a2 - 2 * ar * at + ar * ar * aw) / (2 * on + dw + aw)
                fun gecici(k: Int): Float { val kal = gc[k][k]; val cik = gc[k].sum() - kal; return ((10 * o.sureler[k] + kal + cik) / (10 + cik)).coerceIn(2f, 15f) }
                m = GecisModeli(mo, md, sqrt(s2).coerceIn(0.4f, 3f), ar, sqrt(as2.coerceAtLeast(0f)).coerceIn(0.2f, 2f), floatArrayOf(m.sureler[ODAK], gecici(KOPMA), m.sureler[DAGILMA], gecici(DONUS)))
            }
            return m
        }

        /** Üyelerin modellerinin ortası: süreler ve yayılmalar oranla. */
        fun ortala(l: List<GecisModeli>): GecisModeli { fun a(f: (GecisModeli) -> Float) = l.map(f).average().toFloat()
            fun g(f: (GecisModeli) -> Float) = exp(l.map { ln(f(it)) }.average().toFloat())
            return GecisModeli(a { it.odak }, a { it.dagilma }, g { it.yayilma }, a { it.artis }, g { it.artisYayilma }, FloatArray(N) { k -> g { it.sureler[k] } }) }
    }
}

/**
 * Canlı süzgeç: her hecede bir adım, yalnız geçmişle. Yargının yumuşatılmışını durumun olağan düzeyine yaslar. Sınırda titreyen
 * yargı durum değiştirmez; yargı gerçekten dönünce durum da onunla döner.
 */
class GecisSuzgeci(private val m: GecisModeli) {
    private var p = m.baslangic(); private val o = FloatArray(GecisModeli.N); private var l1 = Float.NaN; private var l2 = Float.NaN
    /** Durumların şu anki olasılığı: odak, kopma, dağılma, dönüş. */
    val durum: FloatArray get() = p.copyOf()

    /** l: bu hecenin yargısı. saskin: davranışın alışılmış sırasından sapması, yoksa null. */
    fun adim(l: Float, saskin: Float?) {
        m.gozlem(l, if (l2.isNaN()) 0f else l - l2, o); l2 = l1; l1 = l; val e = o.max(); val c = GecisModeli.carpan(saskin); val q = FloatArray(GecisModeli.N); var t = 0f
        for (k in q.indices) { var s = 0f; for (j in q.indices) s += p[j] * m.gecis(j, k, c); q[k] = s * exp(o[k] - e); t += q[k] }
        if (t > 0f && t.isFinite()) { for (k in q.indices) q[k] /= t; p = q } else p = m.baslangic()
    }

    /** yumusak: yargının bugünkü yumuşatılmışı. uzunluk: kesintisiz akışın boyu, hece. Üç dakikaya dek yumusak aynen döner, sonra bir dakikada devreye girer. */
    fun karar(yumusak: Float, uzunluk: Int): Float {
        val w = ((uzunluk - Seyir.EN_COK_T) / 15f).coerceIn(0f, 1f) * PAY; if (w == 0f) return yumusak
        val k = (p[GecisModeli.KOPMA] + p[GecisModeli.DAGILMA]) * agirlik; val d = k / (k + p[GecisModeli.ODAK] + p[GecisModeli.DONUS]).coerceAtLeast(1e-6f); return (1 - w) * yumusak + w * (d * m.dagilma + (1 - d) * m.odak)
    }

    /** Odak daha uzun sürdüğü için öncül ondan yanadır. Bu, kopmanın görülmesini geciktirmesin diye geri alınır. */
    private val agirlik = (m.sureler[GecisModeli.ODAK] / m.sureler[GecisModeli.DAGILMA]).coerceIn(1f, 3f)

    private companion object { const val PAY = 0.4f }
}

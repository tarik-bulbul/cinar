package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 24 saniyelik bir akıştan özellik çıkarır.
 *
 * A) Anlamı bilinen ölçüler: nereye bakıldı, ne kadar oynadı, satır izlendi mi, baş ne sıklıkta döndü, ne kadar duruldu.
 * B) MiniRocket (Dempster, Schmidt, Webb 2021): kısa ve uzun aralıklı 84 sabit çekirdek akışın üstünde gezdirilir, her
 *    birinin eşiği aştığı sürenin payı alınır. Hangi hareket kalıbının ne kadar sürdüğünü ölçer, kural yazmak gerekmez.
 */
class Hareket(private val doldur: FloatArray, private val esik: FloatArray) {
    /** Bilinmeyen değerleri tamamlar: önce son bilinen, hiç yoksa kişinin ortancası. */
    private fun kanallar(p: FloatArray): Array<FloatArray> {
        val n = p.size / Akis.KANAL
        return Array(Akis.KANAL) { k ->
            val v = FloatArray(n) { p[it * Akis.KANAL + k] }
            var s = v.firstOrNull { !it.isNaN() } ?: doldur[k]
            for (i in 0 until n) if (v[i].isNaN()) v[i] = s else s = v[i]
            v
        }
    }

    fun cikar(p: FloatArray): FloatArray {
        val k = kanallar(p); val f = FloatArray(BOY)
        anlamli(k, f)
        for (q in 0 until CEKIRDEK) {
            val c = evrisim(k, q); val a = esik[q * 2]; val b = esik[q * 2 + 1]; var na = 0; var nb = 0
            for (v in c) { if (v > a) na++; if (v > b) nb++ }
            f[ANLAMLI + q * 2] = na.toFloat() / c.size; f[ANLAMLI + q * 2 + 1] = nb.toFloat() / c.size
        }
        return f
    }

    companion object {
        /** Yalnız sürekli ölçüler: bakış, baş, yüzün yeri, yakınlık, gövde, kapak, boyun, el, bilekler. */
        private const val SUREKLI = 17
        const val ANLAMLI = SUREKLI * 4 + 9 + 17
        private val ARALIK = intArrayOf(1, 2, 4, 7, 12)
        private const val CEKIRDEK = 84 * 5
        const val BOY = ANLAMLI + CEKIRDEK * 2

        /** 9 konumdan 3'ü 2, ötekiler -1. */
        private val UCLU: Array<IntArray> = ArrayList<IntArray>().also { l -> for (a in 0..6) for (b in a + 1..7) for (c in b + 1..8) l.add(intArrayOf(a, b, c)) }.toTypedArray()
        /** Çekirdek başına bir ile üç kanal. Sabit tohum: her cihazda ve her sürümde aynı. */
        private val KANALLAR: Array<IntArray> = Random(20261227).let { r -> val h = intArrayOf(0, 0, 1, 1, 2, 2, 3, 3, 4, 5, 6, 8, 10, 11, 12, 13, 14, 15, 16)
            Array(CEKIRDEK) { val s = LinkedHashSet<Int>(); val n = 1 + r.nextInt(3); while (s.size < n) s.add(h[r.nextInt(h.size)]); s.toIntArray() } }

        private fun evrisim(k: Array<FloatArray>, q: Int): FloatArray {
            val d = ARALIK[q / 84]; val u = UCLU[q % 84]; val ks = KANALLAR[q]; val n = k[0].size; val boy = n - 8 * d
            val c = FloatArray(boy)
            for (x in ks) { val v = k[x]; for (t in 0 until boy) {
                var s = 0f; var i = t; for (j in 0..8) { s -= v[i]; i += d }
                c[t] += s + 3f * (v[t + u[0] * d] + v[t + u[1] * d] + v[t + u[2] * d])
            } }
            return c
        }

        /** Kişinin kendi verisinden: eksik değerlerin yerine konacak ortancalar ve çekirdek eşikleri. */
        fun kur(ornekler: List<FloatArray>): Hareket {
            val h = Hareket(ortancalar(ornekler), FloatArray(CEKIRDEK * 2)); val r = Random(7)
            val k = List(min(24, ornekler.size)) { h.kanallar(ornekler[r.nextInt(ornekler.size)]) }
            for (q in 0 until CEKIRDEK) { val v = ArrayList<Float>(); repeat(3) { for (x in evrisim(k[r.nextInt(k.size)], q)) v.add(x) }; v.sort(); h.esik[q * 2] = v[(v.size * (0.25f + r.nextFloat() * 0.2f)).toInt()]; h.esik[q * 2 + 1] = v[(v.size * (0.6f + r.nextFloat() * 0.25f)).toInt()] }
            return h
        }

        /** Yalnız anlamı bilinen ölçüler. Kümeleme bunlarla yapılır. */
        fun anlam(p: FloatArray, doldur: FloatArray): FloatArray = FloatArray(ANLAMLI).also { anlamli(Hareket(doldur, BOS).kanallar(p), it) }
        private val BOS = FloatArray(0)

        /** Kişinin kendi ortancaları, hiç görülmeyen ölçünün yerine. */
        fun ortancalar(ornekler: List<FloatArray>) = FloatArray(Akis.KANAL) { k -> val l = ArrayList<Float>(); for (p in ornekler) { var i = k; while (i < p.size) { if (!p[i].isNaN()) l.add(p[i]); i += Akis.KANAL * 10 } }; if (l.isEmpty()) 0f else l.sorted()[l.size / 2] }

        fun oku(m: FloatArray): Hareket? = if (m.size != Akis.KANAL + CEKIRDEK * 2) null else Hareket(m.copyOf(Akis.KANAL), m.copyOfRange(Akis.KANAL, m.size))

        private fun yuzde(s: FloatArray, p: Float) = s[(p * (s.size - 1)).toInt()]

        private fun anlamli(k: Array<FloatArray>, f: FloatArray) {
            var o = 0; val n = k[0].size
            for (c in 0 until SUREKLI) {
                val v = k[c]; val s = v.copyOf(); s.sort()
                f[o++] = yuzde(s, 0.5f)
                f[o++] = yuzde(s, 0.9f) - yuzde(s, 0.1f)
                val h = FloatArray(n - 2) { abs(v[it + 2] - v[it]) }; val z = h.copyOf(); z.sort()
                f[o++] = yuzde(z, 0.75f)
                f[o++] = h.count { it < 0.12f }.toFloat() / h.size
            }
            // Çalışma yerinin dışı, telefon, yüzün görünmemesi: pay, kaç kez, en uzunu
            for (c in Akis.DISARI..Akis.YOK) {
                val v = k[c]; var kez = 0; var uzun = 0; var su = 0; var pay = 0
                for (x in v) if (x > 0.5f) { pay++; if (su == 0) kez++; su++; uzun = max(uzun, su) } else su = 0
                f[o++] = pay.toFloat() / n; f[o++] = min(kez, 12) / 6f; f[o++] = uzun.toFloat() / n
            }
            val gx = k[Akis.GX]; val gy = k[Akis.GY]; val bx = k[Akis.BX]; val by = k[Akis.BY]
            // Satır takibi: bir yöne küçük adımlar, öteki yöne tek büyük sıçrama
            var sagKucuk = 0; var solKucuk = 0; var sagBuyuk = 0; var solBuyuk = 0
            for (i in 3 until n) { val y = gx[i] - gx[i - 3]; if (y in 0.1f..0.6f) sagKucuk++ else if (y in -0.6f..-0.1f) solKucuk++ else if (y > 0.9f) sagBuyuk++ else if (y < -0.9f) solBuyuk++ }
            val kt = max(1, sagKucuk + solKucuk); val bt = max(1, sagBuyuk + solBuyuk)
            f[o++] = (sagKucuk - solKucuk).toFloat() / kt; f[o++] = (sagBuyuk - solBuyuk).toFloat() / bt; f[o++] = kt.toFloat() / n; f[o++] = bt.toFloat() / n
            // Düzenli tekrar: bakışın yatay ve dikey özilişkisi
            for (v in arrayOf(gx, gy)) { var en = 0f; var ne = 0; val s = v.copyOf(); s.sort(); val m = yuzde(s, 0.5f); var t0 = 1e-4f; for (x in v) t0 += (x - m) * (x - m)
                for (d in 7..40) { var t = 0f; for (i in 0 until n - d) t += (v[i] - m) * (v[i + d] - m); t = t / t0 * n / (n - d); if (t > en) { en = t; ne = d } }
                f[o++] = en; f[o++] = ne / 40f }
            // Satır satır aşağı inme
            f[o++] = (yuzde(gy.copyOfRange(n * 3 / 4, n).also { it.sort() }, 0.5f) - yuzde(gy.copyOfRange(0, n / 4).also { it.sort() }, 0.5f))
            // Bakış ile başın birlikteliği
            f[o++] = iliski(gx, bx); f[o++] = iliski(gy, by)
            // Bakışın durduğu süreler
            val dur = ArrayList<Int>(); var b = 0
            for (i in 1 until n) if (hypot(gx[i] - gx[b], gy[i] - gy[b]) > 0.35f) { dur.add(i - b); b = i }
            dur.add(n - b); dur.sort()
            f[o++] = dur[dur.size / 2] / 25f; f[o++] = dur.last().toFloat() / n; f[o++] = min(dur.size, 60) / 30f
            // Baş dönüşleri ve bakışın gezdiği alan
            var don = 0; var son = 0; for (i in 6 until n) if (i - son >= 8 && hypot(bx[i] - bx[i - 6], by[i] - by[i - 6]) > 1f) { don++; son = i }
            f[o++] = min(don, 10) / 5f
            var yol = 0f; for (i in 2 until n) yol += hypot(gx[i] - gx[i - 2], gy[i] - gy[i - 2]); f[o++] = yol / n
            var byol = 0f; for (i in 3 until n) byol += hypot(bx[i] - bx[i - 3], by[i] - by[i - 3]); f[o++] = byol / n
            check(o == ANLAMLI) { "$o" }
        }

        private fun iliski(a: FloatArray, b: FloatArray): Float {
            var ma = 0f; var mb = 0f; for (i in a.indices) { ma += a[i]; mb += b[i] }; ma /= a.size; mb /= b.size
            var x = 0f; var y = 1e-5f; var z = 1e-5f; for (i in a.indices) { x += (a[i] - ma) * (b[i] - mb); y += (a[i] - ma) * (a[i] - ma); z += (b[i] - mb) * (b[i] - mb) }
            return x / sqrt(y * z)
        }
    }

    fun yaz(): FloatArray = doldur + esik
}

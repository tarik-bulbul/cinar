package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Ağın yanındaki küçük doğrusal yargı: penceredeki her ölçünün ortalaması, oynaklığı, hızı, durgun geçen payı ve bakışın
 * düzeni üstünde düzenli lojistik bağlanım. Derin ağ az örnekte bunları kendi bulamaz, 2-3 kez görülmüş belirtiyi kaçırır. Bu ise yüz
 * yanıtla oturur. İkisinin yanılgıları farklıdır, birlikte her birinden iyi bilirler.
 */
class Dogrusal(/** Son sayı sabittir. */ val w: FloatArray, val orta: FloatArray, val olcek: FloatArray) {
    /** Dağılma lehine log-olasılık oranı. x: ağın girişi. */
    fun puan(x: FloatArray): Float { val q = ozellik(x); var t = w[BOY]; for (k in 0 until BOY) t += w[k] * olc(q, k); return t }
    private fun olc(q: FloatArray, k: Int) = ((q[k] - orta[k]) / olcek[k]).coerceIn(-4f, 4f)

    companion object {
        /** Ölçü başına dört özellik, ardından var-yok kanallarının ortalaması: dışarıda, telefon, yüz yok, göz var, vücut var. */
        private const val OLCULER = Ani.SUREKLI * 4 + Ag.HIZ - Ani.SUREKLI
        /** Sonda bakışın düzeni: üç durma süresi, dört satır izleme, iki tekrar, iki baş ile göz birlikteliği. */
        const val BOY = OLCULER + 11
        private const val DUZEN = 0.01; private const val DONGU = 12; /** Adımda bundan az değişen ölçü duruyor sayılır. */ private const val DURGUN = 0.06f

        fun ozellik(x: FloatArray): FloatArray {
            val f = FloatArray(BOY); val n = Ag.T
            for (k in 0 until Ani.SUREKLI) { val o = k * n; var m = 0f; for (i in 0 until n) m += x[o + i]; m /= n
                var v = 0f; for (i in 0 until n) v += (x[o + i] - m) * (x[o + i] - m)
                var h = 0f; var dur = 0; for (i in 1 until n) { val d = abs(x[o + i] - x[o + i - 1]); h += d; if (d < DURGUN) dur++ }
                f[k * 4] = m; f[k * 4 + 1] = ln(0.03f + sqrt(v / n)); f[k * 4 + 2] = ln(0.02f + h / (n - 1)); f[k * 4 + 3] = dur.toFloat() / (n - 1) }
            for (k in Ani.SUREKLI until Ag.HIZ) { var m = 0f; for (i in 0 until n) m += x[k * n + i]; f[Ani.SUREKLI * 3 + k] = m / n }
            bakisDuzeni(x, f)
            return f
        }

        /** Okuyan göz satır satır gider, dalan göz uzun durur, etrafa bakan başıyla birlikte döner. Tek tek ölçülerde bu görünmez. */
        private fun bakisDuzeni(x: FloatArray, f: FloatArray) {
            val n = Ag.T; var o = OLCULER
            fun v(k: Int, i: Int) = x[k * n + i]
            fun ortalama(k: Int): Float { var t = 0f; for (i in 0 until n) t += v(k, i); return t / n }
            // Bakışın aynı yerde durduğu süreler: ortancası, en uzunu, sayısı.
            val sure = ArrayList<Int>(); var bas = 0
            for (i in 1 until n) if (abs(v(Akis.GX, i) - v(Akis.GX, bas)) + abs(v(Akis.GY, i) - v(Akis.GY, bas)) > 0.4f) { sure.add(i - bas); bas = i }
            sure.add(n - bas); sure.sort()
            f[o++] = ln(sure[sure.size / 2].toFloat()); f[o++] = ln(sure.last().toFloat()); f[o++] = ln(sure.size.toFloat())
            // Satır izleme: bir yöne küçük adımlar, öteki yöne tek büyük sıçrama.
            var kucukSag = 0; var kucukSol = 0; var buyukSag = 0; var buyukSol = 0
            for (i in 1 until n) { val a = v(Akis.GX, i) - v(Akis.GX, i - 1); if (a in 0.1f..0.6f) kucukSag++ else if (a in -0.6f..-0.1f) kucukSol++ else if (a > 0.9f) buyukSag++ else if (a < -0.9f) buyukSol++ }
            val kucuk = (kucukSag + kucukSol).toFloat(); val buyuk = (buyukSag + buyukSol).toFloat()
            f[o++] = (kucukSag - kucukSol) / max(1f, kucuk); f[o++] = (buyukSag - buyukSol) / max(1f, buyuk); f[o++] = kucuk / n; f[o++] = buyuk / n
            // Düzenli tekrar: yatay ve dikey bakışın 1,6 ile 8 saniye arasındaki en güçlü özilişkisi.
            for (k in Akis.GX..Akis.GY) { val m = ortalama(k); var top = 1e-3f; for (i in 0 until n) top += (v(k, i) - m) * (v(k, i) - m)
                var en = 0f; for (g in 4..20) { var t = 0f; for (i in 0 until n - g) t += (v(k, i) - m) * (v(k, i + g) - m); en = max(en, t / top * n / (n - g)) }; f[o++] = en }
            // Göz ile başın birlikte dönmesi.
            for (k in Akis.GX..Akis.GY) { val b = k + Akis.BX - Akis.GX; val mg = ortalama(k); val mb = ortalama(b); var t = 0f; var tg = 1e-3f; var tb = 1e-3f
                for (i in 0 until n) { val g = v(k, i) - mg; val h = v(b, i) - mb; t += g * h; tg += g * g; tb += h * h }; f[o++] = t / sqrt(tg * tb) }
        }

        /**
         * x: girişler, y: hedefler 0-1, a: örnek ağırlıkları, toplamı 1. Newton adımlarıyla çözülür, rastgelelik yoktur: aynı veri
         * aynı sonucu verir.
         */
        fun kur(x: List<FloatArray>, y: FloatArray, a: FloatArray): Dogrusal = ozellikten(x.map(::ozellik), y, a)
        /** q: girişlerin özellikleri. Girişlerin kendisi bellekte tutulmaz. */
        fun ozellikten(q: List<FloatArray>, y: FloatArray, a: FloatArray): Dogrusal {
            val orta = FloatArray(BOY) { k -> var t = 0f; for (i in q.indices) t += a[i] * q[i][k]; t }
            val olcek = FloatArray(BOY) { k -> var t = 0f; for (i in q.indices) { val d = q[i][k] - orta[k]; t += a[i] * d * d }; max(0.05f, sqrt(t)) }
            val d = Dogrusal(FloatArray(BOY + 1), orta, olcek)
            val z = Array(q.size) { i -> DoubleArray(BOY + 1) { k -> if (k == BOY) 1.0 else d.olc(q[i], k).toDouble() } }
            val w = DoubleArray(BOY + 1); val h = Array(BOY + 1) { DoubleArray(BOY + 1) }; val g = DoubleArray(BOY + 1)
            repeat(DONGU) {
                g.fill(0.0); for (s in h) s.fill(0.0)
                for (i in z.indices) { val s = z[i]; var t = 0.0; for (k in 0..BOY) t += w[k] * s[k]
                    val p = 1 / (1 + exp(-t)); val e = a[i] * (p - y[i]); val c = a[i] * max(1e-3, p * (1 - p))
                    for (k in 0..BOY) { g[k] += e * s[k]; val u = c * s[k]; val b = h[k]; for (j in 0..k) b[j] += u * s[j] } }
                for (k in 0 until BOY) { h[k][k] += DUZEN; g[k] += DUZEN * w[k] }; h[BOY][BOY] += 1e-6
                coz(h, g); for (k in 0..BOY) w[k] -= g[k]
            }
            for (k in 0..BOY) d.w[k] = w[k].toFloat()
            return d
        }

        /** h g' = g denklemini Cholesky ayrışımıyla yerinde çözer. h bakışımlıdır, alt yarısı kullanılır. */
        private fun coz(h: Array<DoubleArray>, g: DoubleArray) { val n = g.size
            for (k in 0 until n) for (j in 0..k) { var t = h[k][j]; for (m in 0 until j) t -= h[k][m] * h[j][m]; h[k][j] = if (k == j) sqrt(max(t, 1e-9)) else t / h[j][j] }
            for (k in 0 until n) { var t = g[k]; for (m in 0 until k) t -= h[k][m] * g[m]; g[k] = t / h[k][k] }
            for (k in n - 1 downTo 0) { var t = g[k]; for (m in k + 1 until n) t -= h[m][k] * g[m]; g[k] = t / h[k][k] } }
    }
}

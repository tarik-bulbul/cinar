package com.tarikbulbul.cinar.cekirdek

import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Seyir ağı: dakikalar boyunca hecelerin sırasını okuyan küçük yinelemeli ağ (GRU). Zamansal evrişim ağı 24 saniyeye bakar;
 * bu ağ 3 dakikaya ([GecisYolu] ile 10 dakikaya). Baş ve boyun kitaba dönükken de dağılma, çoğu kez tek bir anda değil, hareketlerin sırasında görünür:
 * kıpırdanma, ele dayanan baş, donan bakış, yeniden kıpırdanma. Ağ bu sırayı kullanıcının yanıtlarıyla eşler.
 *
 * Giriş: T × Hece.D (ölçeklenmiş heceler). Çıkış: dağılma lehine ham puan. Özet: son gizli durum ve bütün durumların ortalaması.
 */
class Seyir(val w: FloatArray) {
    class Alan(t: Int = EN_COK_T) {
        internal val h = Array(t + 1) { FloatArray(H) }; internal val z = Array(t) { FloatArray(H) }; internal val r = Array(t) { FloatArray(H) }
        internal val c = Array(t) { FloatArray(H) }; internal val rh = Array(t) { FloatArray(H) }
        val ozet = FloatArray(2 * H); internal val kapi = FloatArray(2 * H); internal val g1 = FloatArray(G); internal val g2 = FloatArray(G)
        internal val dh = FloatArray(H); internal val dp = FloatArray(H); internal val tmp = FloatArray(H)
    }

    private fun ileri(x: List<FloatArray>, s: Alan) {
        val n = x.size; s.h[0].fill(0f); s.ozet.fill(0f)
        for (t in 0 until n) { val xt = x[t]; val hp = s.h[t]; val z = s.z[t]; val r = s.r[t]; val c = s.c[t]; val rh = s.rh[t]; val hn = s.h[t + 1]
            for (k in 0 until H) { z[k] = sig(dot(O_WZ, k, xt, D) + dot(O_UZ, k, hp, H) + w[O_BZ + k]); r[k] = sig(dot(O_WR, k, xt, D) + dot(O_UR, k, hp, H) + w[O_BR + k]) }
            for (k in 0 until H) rh[k] = r[k] * hp[k]
            for (k in 0 until H) { c[k] = tanh(dot(O_WH, k, xt, D) + dot(O_UH, k, rh, H) + w[O_BH + k]); hn[k] = (1 - z[k]) * hp[k] + z[k] * c[k]; s.ozet[H + k] += hn[k] / n }
        }
        System.arraycopy(s.h[n], 0, s.ozet, 0, H)
    }

    private fun dot(o: Int, k: Int, v: FloatArray, m: Int): Float { var t = 0f; val b = o + k * m; for (j in 0 until m) t += w[b + j] * v[j]; return t }

    private fun bas(s: Alan): Float {
        var t = w[O_B]
        for (g in 0 until G) { var v = w[O_A + G * 2 * H + g]; val o = O_A + g * 2 * H; for (c in 0 until 2 * H) v += w[o + c] * s.ozet[c] * s.kapi[c]; s.g1[g] = v; s.g2[g] = if (v > 0) v else v * SIZ; t += w[O_BB + g] * s.g2[g] }
        return t
    }

    /** Dağılma lehine ham puan. s.ozet: dizinin ağdaki izi. */
    fun puan(x: List<FloatArray>, s: Alan): Float { ileri(sinirla(x), s); s.kapi.fill(1f); return bas(s) }

    /** Ağın belleği en çok 3 dakikadır: daha uzun dizinin son bölümü okunur. */
    private fun sinirla(x: List<FloatArray>) = if (x.size > EN_COK_T) x.subList(x.size - EN_COK_T, x.size) else x

    /**
     * Bir dizinin eğimini g'ye ekler. y: 0 odak, 0,5 kısmen, 1 dağılma. dondur: yinelemeli bölüm donuk, yalnız karar başı öğrenir.
     * Dönüş: ham puan.
     */
    fun ogren(x0: List<FloatArray>, y: Float, agirlik: Float, g: FloatArray, s: Alan, rnd: Random, birakma: Float, dondur: Boolean): Float {
        val x = sinirla(x0); ileri(x, s); val n = x.size
        for (c in s.kapi.indices) s.kapi[c] = if (birakma > 0f && rnd.nextFloat() < birakma) 0f else 1f / (1f - birakma)
        val p = bas(s); val e = (OdakModeli.sigmoid(p) - y) * agirlik
        val dz = FloatArray(2 * H)
        g[O_B] += e
        for (k in 0 until G) { g[O_BB + k] += e * s.g2[k]; val d = e * w[O_BB + k] * if (s.g1[k] > 0) 1f else SIZ; g[O_A + G * 2 * H + k] += d
            val o = O_A + k * 2 * H; for (c in 0 until 2 * H) { val q = s.kapi[c]; if (q != 0f) { g[o + c] += d * s.ozet[c] * q; dz[c] += d * w[o + c] * q } } }
        if (dondur) return p
        // Son durum ve ortalama ikisi de geri iner.
        geri(x, n, s, g) { t, k -> if (t == n) dz[k] + dz[H + k] / n else dz[H + k] / n }
        return p
    }

    /** Diziyi baştan okur, sınır koymaz: s.h[t + 1], t'nci heceden sonraki durum. Yalnız geçmişe bakar. */
    internal fun durumlar(x: List<FloatArray>, s: Alan) = ileri(x, s)

    /** Zamanda geri yayılım: ilk n hece. egim(t, k): kaybın t'nci durumun (1..n) k'ncı ögesine göre eğimi. */
    internal inline fun geri(x: List<FloatArray>, n: Int, s: Alan, g: FloatArray, egim: (Int, Int) -> Float) {
        val dh = s.dh; for (k in 0 until H) dh[k] = egim(n, k)
        for (t in n - 1 downTo 0) {
            val xt = x[t]; val hp = s.h[t]; val z = s.z[t]; val r = s.r[t]; val c = s.c[t]; val rh = s.rh[t]; val dp = s.dp; dp.fill(0f)
            for (k in 0 until H) {
                val dc = dh[k] * z[k]; val dzk = dh[k] * (c[k] - hp[k]); dp[k] += dh[k] * (1 - z[k])
                val dac = dc * (1 - c[k] * c[k]); val daz = dzk * z[k] * (1 - z[k])
                ekle(g, O_WH, k, xt, D, dac); ekle(g, O_UH, k, rh, H, dac); g[O_BH + k] += dac
                ekle(g, O_WZ, k, xt, D, daz); ekle(g, O_UZ, k, hp, H, daz); g[O_BZ + k] += daz
                // rh = r * hp: Uh'nin geri yansıması r'ye ve hp'ye dağılır.
                val bu = O_UH + k * H; for (j in 0 until H) s.tmp[j] = if (k == 0) w[bu + j] * dac else s.tmp[j] + w[bu + j] * dac
                val bz = O_UZ + k * H; for (j in 0 until H) dp[j] += w[bz + j] * daz
            }
            for (j in 0 until H) { val drh = s.tmp[j]; dp[j] += drh * r[j]; val dar = drh * hp[j] * r[j] * (1 - r[j])
                ekle(g, O_WR, j, xt, D, dar); ekle(g, O_UR, j, hp, H, dar); g[O_BR + j] += dar
                val br = O_UR + j * H; for (q in 0 until H) dp[q] += w[br + q] * dar }
            for (k in 0 until H) dh[k] = dp[k] + if (t > 0) egim(t, k) else 0f
        }
    }

    internal fun ekle(g: FloatArray, o: Int, k: Int, v: FloatArray, m: Int, d: Float) { if (d == 0f) return; val b = o + k * m; for (j in 0 until m) g[b + j] += d * v[j] }

    companion object {
        const val D = Hece.D; const val H = 20; private const val G = 8; private const val SIZ = 0.1f
        /** 3 dakika. */
        const val EN_COK_T = 45; const val EN_AZ_T = 15
        /** Uzun bağlam: 10 dakika. */
        const val UZUN_T = 150
        internal const val N_W = D * H; internal const val N_U = H * H
        internal const val O_WZ = 0; internal const val O_UZ = O_WZ + N_W; internal const val O_BZ = O_UZ + N_U
        internal const val O_WR = O_BZ + H; internal const val O_UR = O_WR + N_W; internal const val O_BR = O_UR + N_U
        internal const val O_WH = O_BR + H; internal const val O_UH = O_WH + N_W; internal const val O_BH = O_UH + N_U
        /** Buradan sonrası karar başıdır. Öncesi diziyi okur; az veride donuk kalır. */
        const val O_A = O_BH + H
        private const val O_BB = O_A + G * 2 * H + G; private const val O_B = O_BB + G
        const val BOY = O_B + 1

        private fun sig(x: Float) = 1f / (1f + exp(-x.coerceIn(-30f, 30f)))

        fun kur(tohum: Int): Seyir {
            val r = java.util.Random(tohum.toLong()); val w = FloatArray(BOY)
            fun doldur(b: Int, n: Int, s: Float) { for (i in b until b + n) w[i] = r.nextGaussian().toFloat() * s }
            for (o in intArrayOf(O_WZ, O_WR, O_WH)) doldur(o, N_W, sqrt(1f / D))
            for (o in intArrayOf(O_UZ, O_UR, O_UH)) doldur(o, N_U, sqrt(1f / H) * 0.7f)
            // Güncelleme kapısı başta kapalıya yakın: ağ önce uzun belleği korur.
            for (k in 0 until H) w[O_BZ + k] = -1f
            basiKur(w, tohum)
            return Seyir(w)
        }

        fun basiKur(w: FloatArray, tohum: Int) {
            val r = java.util.Random(tohum * 31L + 11); for (i in O_A until BOY) w[i] = 0f
            for (i in O_A until O_A + G * 2 * H) w[i] = r.nextGaussian().toFloat() * sqrt(1f / (2 * H))
            for (i in O_BB until O_BB + G) w[i] = r.nextGaussian().toFloat() * 0.2f
        }
    }
}

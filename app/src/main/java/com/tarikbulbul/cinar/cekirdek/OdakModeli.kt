package com.tarikbulbul.cinar.cekirdek

import kotlin.math.exp
import kotlin.math.ln

/** Kullanıcının bir yanıtı. y: 1 = dalgındı, 0 = odaktaydı. */
class Yanit(val z: Long, val f: FloatArray, val y: Float, val agirlik: Float)

/**
 * Belirtileri tek olasılığa çeviren model.
 *
 * Başlangıç ağırlıkları araştırmalardaki mantıktan gelir. Kullanıcının her yanıtından sonra
 * ağırlıklar bütün yanıtlarla yeniden hesaplanır (başlangıca bağlı lojistik regresyon).
 * Ağırlıklar eksiye inmez: Dalgınlık belirtisi artınca puan hiçbir zaman yükselmez.
 */
class OdakModeli {
    val agirlik = ONCUL.copyOf()
    var sapma = ONCUL_SAPMA
        private set
    var yanitSayisi = 0
        private set

    /** Dalgınlık lehine log-olasılık oranı. */
    fun puan(f: FloatArray): Float {
        var t = sapma
        for (i in f.indices) t += agirlik[i] * f[i]
        return t
    }

    /** Puanı en çok yükselten belirti. */
    fun neden(f: FloatArray): Int = f.indices.maxByOrNull { agirlik[it] * f[it] } ?: 0

    fun ogren(yanitlar: List<Yanit>, simdi: Long) {
        yanitSayisi = yanitlar.size
        ONCUL.copyInto(agirlik)
        sapma = ONCUL_SAPMA
        if (yanitlar.isEmpty()) return
        // Eski yanıtın etkisi 60 günde yarıya iner.
        val w = FloatArray(yanitlar.size) {
            yanitlar[it].agirlik * exp(-(simdi - yanitlar[it].z).coerceAtLeast(0) / YARI_OMUR * 0.6931f)
        }
        val g = FloatArray(agirlik.size)
        val adim = 0.4f / (1f + w.sum())
        repeat(400) {
            g.fill(0f)
            var gb = 0f
            for (k in yanitlar.indices) {
                val y = yanitlar[k]
                val hata = (sigmoid(puan(y.f)) - y.y) * w[k]
                for (i in g.indices) g[i] += hata * y.f[i]
                gb += hata
            }
            for (i in g.indices) {
                g[i] += BAGLILIK * (agirlik[i] - ONCUL[i])
                agirlik[i] = (agirlik[i] - adim * g[i]).coerceIn(0f, 6f)
            }
            sapma = (sapma - adim * (gb + BAGLILIK * (sapma - ONCUL_SAPMA))).coerceIn(-6f, -1f)
        }
    }

    companion object {
        // Sıra: alan dışı, dikkat tamponu, geçiş sıklığı, dağılma, baş hareketi,
        //       göz kapanması, kırpma, telefon, yüzün dönmesi
        const val ADET = 9
        val ONCUL = floatArrayOf(2.2f, 1.4f, 1.2f, 0.6f, 0.5f, 1.6f, 0.4f, 2.0f, 2.0f)
        const val ONCUL_SAPMA = -2.2f
        private const val BAGLILIK = 0.6f
        private const val YARI_OMUR = 60f * 86_400_000f

        fun sigmoid(x: Float) = 1f / (1f + exp(-x.coerceIn(-30f, 30f)))
        fun logit(p: Float): Float { val q = p.coerceIn(1e-4f, 1 - 1e-4f); return ln(q / (1 - q)) }
    }
}

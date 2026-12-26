package com.tarikbulbul.cinar.cekirdek

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Kısa mola sesi. Hepsi alçalan notalardır, yumuşak başlar, 2 saniyeden kısadır.
 * Başa sessizlik konur: Bluetooth kulaklık uyanırken sesin başını yutmasın.
 */
object SesUretici {
    const val HIZ = 48_000
    val TURLER = listOf("yaprak", "su", "ahsap")

    fun uret(tur: String, siddet: Float): ShortArray {
        val bos = HIZ * 6 / 10
        val ses = when (tur) {
            "su" -> su()
            "ahsap" -> ahsap()
            else -> yaprak()
        }
        val enCok = ses.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6f)
        val k = 0.5f * siddet.coerceIn(0f, 1f) / enCok
        val cikti = ShortArray(bos + ses.size + HIZ / 5)
        for (i in ses.indices) cikti[bos + i] = (ses[i] * k * 32767f).toInt().toShort()
        return cikti
    }

    private fun nota(d: FloatArray, bas: Float, f: Float, sure: Float, atak: Float, sonum: Float, ust: FloatArray, guc: Float) {
        val b = (bas * HIZ).toInt(); val n = (sure * HIZ).toInt()
        for (i in 0 until n) {
            val j = b + i
            if (j >= d.size) break
            val t = i.toFloat() / HIZ
            val zarf = min(1f, t / atak) * exp(-t / sonum) * min(1f, (sure - t) / 0.05f)
            var v = 0f
            for (h in ust.indices) v += ust[h] * sin(2 * PI * f * (h + 1) * t).toFloat() * exp(-t * h * 2.5f)
            d[j] += v * zarf * guc
        }
    }

    // Üç alçalan yumuşak nota: sol, mi, do.
    private fun yaprak() = FloatArray((1.7f * HIZ).toInt()).also {
        val u = floatArrayOf(1f, 0.18f, 0.05f)
        nota(it, 0f, 392f, 1.0f, 0.05f, 0.35f, u, 0.9f)
        nota(it, 0.28f, 329.63f, 1.0f, 0.05f, 0.4f, u, 0.9f)
        nota(it, 0.6f, 261.63f, 1.1f, 0.06f, 0.5f, u, 1f)
    }

    private fun su() = FloatArray((1.1f * HIZ).toInt()).also {
        var faz = 0.0
        for (i in it.indices) {
            val t = i.toFloat() / HIZ
            val f = 520f + 260f * exp(-t / 0.05f)
            faz += 2 * PI * f / HIZ
            it[i] = sin(faz).toFloat() * min(1f, t / 0.008f) * exp(-t / 0.18f) * min(1f, (1.1f - t) / 0.05f)
        }
        nota(it, 0.22f, 392f, 0.85f, 0.02f, 0.28f, floatArrayOf(1f, 0.1f), 0.6f)
    }

    private fun ahsap() = FloatArray((1.0f * HIZ).toInt()).also {
        val u = floatArrayOf(1f, 0f, 0.25f, 0.08f)
        nota(it, 0f, 330f, 0.4f, 0.006f, 0.09f, u, 1f)
        nota(it, 0.24f, 262f, 0.6f, 0.006f, 0.13f, u, 0.9f)
    }
}

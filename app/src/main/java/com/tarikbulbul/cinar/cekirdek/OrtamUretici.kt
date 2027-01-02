package com.tarikbulbul.cinar.cekirdek

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Derin çalışmanın ortam sesleri. Kayıt dosyası yoktur, hepsi hesaplanır. Sonu başına eklenince dikiş duyulmaz. */
object OrtamUretici {
    const val HIZ = 32_000
    val TURLER = listOf("ugultu", "yagmur", "dere")

    /** Sol ve sağ kanal sırayla dizili, 16 bit. */
    fun uret(tur: String, saniye: Int = 24, tohum: Int = 7): ShortArray {
        val n = HIZ * saniye; val ek = HIZ * 2
        val kanallar = Array(2) { k ->
            val r = Random(tohum * 31 + k)
            when (tur) {
                "yagmur" -> yagmur(n + ek, r)
                "dere" -> dere(n + ek, r)
                else -> ugultu(n + ek, r)
            }
        }
        for (k in kanallar) dikis(k, n, ek)
        // Ortalama güç üç seste de aynıdır, geçişte ses düzeyi zıplamaz.
        var kare = 0.0; for (k in kanallar) for (i in 0 until n) kare += k[i] * k[i].toDouble()
        val guc = sqrt(kare / (2 * n)).toFloat().coerceAtLeast(1e-6f)
        return ShortArray(2 * n) { i ->
            val x = kanallar[i % 2][i / 2] / guc * 0.13f
            // Tek tük tepeler yumuşakça bastırılır.
            val y = if (abs(x) < 0.6f) x else (if (x < 0) -1f else 1f) * (0.6f + 0.4f * (1f - exp(-(abs(x) - 0.6f) / 0.4f)))
            (y * 32_000).toInt().toShort()
        }
    }

    private fun dikis(x: FloatArray, n: Int, ek: Int) {
        for (i in 0 until ek) {
            val a = i.toFloat() / ek * (PI / 2).toFloat()
            x[i] = x[i] * sin(a) + x[n + i] * cos(a)
        }
    }

    /** Derin, tiz olmayan uğultu. */
    private fun ugultu(n: Int, r: Random): FloatArray {
        var a = 0f; var b = 0f; var c = 0f
        val f1 = r.nextFloat(); val f2 = r.nextFloat()
        return FloatArray(n) { i ->
            a += (r.nextFloat() * 2 - 1) * 0.05f; a *= 0.985f
            b += (a - b) * 0.075f                                 // tizi keser
            c += (b - c) * 0.012f                                 // hoparlörü zorlayan en alt bölüm çıkar
            val t = i.toFloat() / HIZ
            val dalga = 1f + 0.16f * sin(2 * PI.toFloat() * (t * 0.07f + f1)) + 0.10f * sin(2 * PI.toFloat() * (t * 0.031f + f2))
            (b - c) * dalga
        }
    }

    /** İnce hışırtı ve tek tek damlalar. */
    private fun yagmur(n: Int, r: Random): FloatArray {
        val x = FloatArray(n)
        var a = 0f; var b = 0f
        for (i in 0 until n) {
            val g = r.nextFloat() * 2 - 1
            a += (g - a) * 0.30f; b += (a - b) * 0.035f
            x[i] = (a - b) * 0.55f
        }
        var i = 0
        while (i < n) {
            i += (-kotlin.math.ln(1f - r.nextFloat()) * HIZ / 46f).toInt() + 1
            damla(x, i, 900f + r.nextFloat() * 2600f, 0f, 0.004f + r.nextFloat() * 0.012f, 0.15f + r.nextFloat() * r.nextFloat() * 0.9f)
        }
        return x
    }

    /** Akan su: birbirine karışan kabarcıklar ve altta yumuşak akış. */
    private fun dere(n: Int, r: Random): FloatArray {
        val x = FloatArray(n)
        var a = 0f; var b = 0f
        for (i in 0 until n) {
            a += ((r.nextFloat() * 2 - 1) - a) * 0.16f; b += (a - b) * 0.03f
            x[i] = (a - b) * 0.5f
        }
        var i = 0
        while (i < n) {
            i += (-kotlin.math.ln(1f - r.nextFloat()) * HIZ / 75f).toInt() + 1
            val f = 320f + r.nextFloat() * r.nextFloat() * 1500f
            damla(x, i, f, f * (0.4f + r.nextFloat() * 1.4f), 0.012f + r.nextFloat() * 0.035f, 0.05f + r.nextFloat() * r.nextFloat() * 0.42f)
        }
        return x
    }

    /** Sönen kısa ses. kayma: saniyede hertz, kabarcık yükselirken incelir. */
    private fun damla(x: FloatArray, bas: Int, f: Float, kayma: Float, omur: Float, guc: Float) {
        val n = (omur * 6 * HIZ).toInt()
        var faz = 0f
        for (i in 0 until n) {
            if (bas + i >= x.size) return
            val t = i.toFloat() / HIZ
            faz += 2 * PI.toFloat() * (f + kayma * t / omur * 0.2f) / HIZ
            x[bas + i] += sin(faz) * exp(-t / omur) * minOf(1f, i / 24f) * guc
        }
    }
}

package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.min

/**
 * Tablet yerinden oynatıldı mı. Yön algılayıcısının dönme verisine bakar.
 * Dokunma ve kalemle yazma tableti titretir ama yönünü değiştirmez. Yalnızca yeni bir yönde durulmuşsa haber verir.
 */
class Kimilti(private val bildir: (egim: FloatArray, oynadi: Boolean) -> Unit) {
    private class Olcum(val t: Long, val q: FloatArray)

    private val son = ArrayDeque<Olcum>()
    private var yerlesik: FloatArray? = null
    private var yerlesikAni = 0L

    /** q: birim dördey (w, x, y, z), tabletin dünyaya göre yönü. */
    fun ekle(t: Long, q: FloatArray) {
        if (son.isNotEmpty() && t - son.last().t < 150) return
        if (son.isNotEmpty() && t < son.last().t) son.clear()
        son.addLast(Olcum(t, q.copyOf()))
        while (son.isNotEmpty() && t - son.first().t > DURAK) son.removeFirst()
        // Son üç saniye boyunca aynı yönde durulmuş olmalı.
        if (son.size < 8 || t - son.first().t < DURAK - 500 || son.any { aci(it.q, q) > 1.5f }) return
        val y = yerlesik
        if (y == null) { yerlesik = q.copyOf(); yerlesikAni = t; bildir(egim(q), false); return }
        if (aci(y, q) >= SINIR) { yerlesik = q.copyOf(); yerlesikAni = t; bildir(egim(q), true) }
        // Algılayıcının dakikalar içindeki yavaş kayması oynatma sayılmaz.
        else if (t - yerlesikAni > 10_000) { yerlesik = q.copyOf(); yerlesikAni = t }
    }

    fun sifirla() { son.clear(); yerlesik = null }

    companion object {
        private const val DURAK = 3_000L
        private const val SINIR = 6f

        /** İki yön arasındaki dönme, derece. */
        fun aci(a: FloatArray, b: FloatArray): Float {
            val n = abs(a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3])
            return 2f * acos(min(1f, n)) * 57.29578f
        }

        /** Yukarı yönünün tablete göre bileşenleri. Tabletin masadaki yönünden bağımsızdır, yalnız eğimi anlatır. */
        fun egim(q: FloatArray): FloatArray {
            val (w, x, y, z) = q
            return floatArrayOf(2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y))
        }
    }
}

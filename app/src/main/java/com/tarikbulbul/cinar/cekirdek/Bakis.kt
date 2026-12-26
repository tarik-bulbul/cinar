package com.tarikbulbul.cinar.cekirdek

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Bir karedeki bakış. Açılar kameraya göredir ve derecedir.
 * x artı: görüntünün sağı, y artı: yukarı. (0, 0) kameraya bakmaktır.
 */
class Bakis(
    val x: Float, val y: Float,
    val kafaX: Float, val kafaY: Float,
    val kapali: Float,
    val boyut: Float,
)

/** Yüz noktalarından bakış yönünü hesaplar: başın yönü + gözün baş içindeki yönü. */
object BakisHesabi {
    private const val DERECE = 57.29578f
    private const val YARICAP = 0.4f          // göz yuvarlağı yarıçapı / göz açıklığı
    private const val KONUM_PAYI = 0.33f      // baş yönü ölçümünün konumdan etkilenme payı

    private val SAG = intArrayOf(33, 133, 468)
    private val SOL = intArrayOf(263, 362, 473)

    /**
     * nx, ny: 478 noktanın 0-1 arası konumu. en, boy: noktaların ait olduğu görüntünün piksel boyutu.
     * m: 16 sayılık yüz matrisi (sütun sıralı). tamEn: bütün karenin genişliği, yakınlık ölçüsü için.
     */
    fun hesapla(
        nx: FloatArray, ny: FloatArray, en: Int, boy: Int, m: FloatArray,
        ifade: (String) -> Float, tamEn: Float,
    ): Bakis? {
        if (nx.size < 478 || m.size < 16) return null

        val fz = sqrt(m[8] * m[8] + m[9] * m[9] + m[10] * m[10]).coerceAtLeast(1e-6f)
        val uz = sqrt(m[12] * m[12] + m[13] * m[13] + m[14] * m[14]).coerceAtLeast(1e-6f)
        val kafaX = (atan2(m[8], m[10]) - KONUM_PAYI * atan2(-m[12], -m[14])) * DERECE
        val kafaY = (guvenliAsin(m[9] / fz) - KONUM_PAYI * guvenliAsin(-m[13] / uz)) * DERECE

        val a = goz(nx, ny, en, boy, SAG)
        val b = goz(nx, ny, en, boy, SOL)
        if (a == null && b == null) return null
        // Baş dönükken uzaktaki göz dar görünür ve bozuk ölçülür. Geniş görünene daha çok güvenilir.
        val wa = a?.let { it[2] * it[2] } ?: 0f
        val wb = b?.let { it[2] * it[2] } ?: 0f
        val gx = ((a?.get(0) ?: 0f) * wa + (b?.get(0) ?: 0f) * wb) / (wa + wb)
        val gy = ((a?.get(1) ?: 0f) * wa + (b?.get(1) ?: 0f) * wb) / (wa + wb)

        // Dikeyde göz kapağı irisi örter. Kapak ifadesi bu açığı kapatır.
        val dikeyIfade = (ifade("eyeLookUpLeft") + ifade("eyeLookUpRight") -
            ifade("eyeLookDownLeft") - ifade("eyeLookDownRight")) / 2f

        val boyut = hypot((nx[263] - nx[33]) * en, (ny[263] - ny[33]) * boy) /
            max(0.5f, cos(kafaX / DERECE)) / tamEn

        return Bakis(
            x = kafaX + gx + 0.15f * kafaX,
            y = kafaY + 1.5f * gy + 14f * dikeyIfade,
            kafaX = kafaX,
            kafaY = kafaY,
            kapali = (ifade("eyeBlinkLeft") + ifade("eyeBlinkRight")) / 2f,
            boyut = boyut,
        )
    }

    private fun goz(nx: FloatArray, ny: FloatArray, en: Int, boy: Int, g: IntArray): FloatArray? {
        var ax = nx[g[0]] * en; var ay = ny[g[0]] * boy
        var bx = nx[g[1]] * en; var by = ny[g[1]] * boy
        if (ax > bx) { val t = ax; ax = bx; bx = t; val u = ay; ay = by; by = u }
        val w = hypot(bx - ax, by - ay)
        if (w < 6f) return null
        val ex = (bx - ax) / w; val ey = (by - ay) / w
        val dx = nx[g[2]] * en - (ax + bx) / 2f
        val dy = ny[g[2]] * boy - (ay + by) / 2f
        val yatay = (dx * ex + dy * ey) / w
        val dikey = (dx * ey - dy * ex) / w
        return floatArrayOf(guvenliAsin(yatay / YARICAP) * DERECE, guvenliAsin(dikey / YARICAP) * DERECE, w)
    }

    private fun guvenliAsin(v: Float) = asin(v.coerceIn(-1f, 1f))
}

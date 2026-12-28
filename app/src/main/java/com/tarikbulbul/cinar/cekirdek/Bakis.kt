package com.tarikbulbul.cinar.cekirdek

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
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
    /** Yüzün karedeki yeri, kare genişliğinin payı. Oturuş değişimini anlamaya yarar. */
    val yerX: Float = 0.5f, val yerY: Float = 0.5f,
    /** Göz güvenle ölçülebildi mi. Yandan görünüşte ölçülemez. */
    val gozVar: Boolean = true,
    /** Vücut noktalarından bulunan baş yönü. Göz görünmediğinde bakışın yerine geçer. */
    val bas: Bas? = null,
) {
    fun ile(yerX: Float, yerY: Float, bas: Bas?) =
        Bakis(x, y, kafaX, kafaY, kapali, boyut, yerX, yerY, gozVar && kotlin.math.abs(kafaX) < GOZ_SINIRI, bas)

    companion object {
        /** Baş kameradan bundan çok dönükse iris ölçümüne güvenilmez. */
        const val GOZ_SINIRI = 48f

        /** Yüz bulunamadı, yalnız baş yönü var. */
        fun yalnizBas(b: Bas) = Bakis(0f, 0f, b.sagaSola, b.yukariAsagi, 0f, b.boyut, b.yerX, b.yerY, false, b)
    }
}

/** sagaSola artı: görüntünün sağı, yukariAsagi artı: yukarı. Derece, kameraya göre. */
class Bas(
    val sagaSola: Float, val yukariAsagi: Float, val boyut: Float, val yerX: Float, val yerY: Float,
    /** Omuzların baktığı yön. Baş döner ama gövde dönmezse kişi yerinde demektir. */
    val govde: Float = 0f,
)

/**
 * Vücut noktalarından baş yönü. Burun, göz, kulak ve ağız noktaları yandan görünüşte de bulunur.
 *
 * Asıl ölçü görüntüdeki yerlerdir: burun kulakların ortasından ne kadar yanda, göz kulaktan ne kadar aşağıda.
 * Boy birimi göz-ağız mesafesidir, baş dönse de az değişir. Modelin üç boyutlu tahmini başı gövdeyle
 * birlikte döndürme eğiliminde olduğu için yalnızca küçük payla katılır.
 */
object BasHesabi {
    private const val DERECE = 57.29578f

    /**
     * dunya: 33 noktanın metre cinsinden konumu (x sağa, y aşağı, z kameradan uzağa), sırayla x y z.
     * kare: aynı noktaların görüntüdeki yeri, kare genişliğinin payı olarak, sırayla x y.
     * gorunur: noktaların görünürlüğü 0-1.
     */
    fun hesapla(dunya: FloatArray, kare: FloatArray, gorunur: FloatArray): Bas? {
        if (dunya.size < 99 || kare.size < 66) return null
        // Yandan görünüşte yüzün yarısı saklıdır. En az iki yüz noktası ve bir kulak görünmeli.
        if (YUZ.count { gorunur[it] > 0.5f } < 2 || maxOf(gorunur[7], gorunur[8]) < 0.4f) return null
        fun p(i: Int, k: Int) = kare[i * 2 + k]
        fun w(i: Int, k: Int) = dunya[i * 3 + k]
        val gozX = (p(2, 0) + p(5, 0)) / 2f; val gozY = (p(2, 1) + p(5, 1)) / 2f
        val agizX = (p(9, 0) + p(10, 0)) / 2f; val agizY = (p(9, 1) + p(10, 1)) / 2f
        val kulakX = (p(7, 0) + p(8, 0)) / 2f; val kulakY = (p(7, 1) + p(8, 1)) / 2f
        val boy = hypot(gozX - agizX, gozY - agizY)
        if (boy < 0.004f) return null
        fun aci(v: Float) = asin(v.coerceIn(-1f, 1f)) * DERECE
        val iki = aci((p(0, 0) - kulakX) / boy / 1.15f)
        val fx = YUZ.map { w(it, 0) }.average().toFloat() - (w(7, 0) + w(8, 0)) / 2f
        val fz = YUZ.map { w(it, 2) }.average().toFloat() - (w(7, 2) + w(8, 2)) / 2f
        val uc = (atan2(fx, -fz) * DERECE).coerceIn(-110f, 110f)
        return Bas(
            sagaSola = iki * 0.75f + uc * 0.25f,
            yukariAsagi = aci((kulakY - gozY) / boy / 1.3f),
            boyut = boy * 1.4f,
            yerX = (p(7, 0) + p(8, 0) + p(0, 0)) / 3f, yerY = (p(7, 1) + p(8, 1) + p(0, 1)) / 3f,
            // 11 sol omuz, 12 sağ omuz. Karşıdan bakan kişide sol omuz görüntünün sağındadır.
            govde = atan2(w(11, 2) - w(12, 2), w(11, 0) - w(12, 0)) * DERECE,
        )
    }

    private val YUZ = intArrayOf(0, 2, 5, 9, 10)
}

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

        // Göz başa göre ölçülür. Baş yana eğikse gözün yönü de eğiklik kadar döner.
        val egik = atan2(m[1], m[5]); val c = cos(egik); val s = sin(egik)
        val sag = gx; val yukari = 1.5f * gy + 14f * dikeyIfade
        return Bakis(
            x = kafaX + sag * c - yukari * s + 0.15f * kafaX,
            y = kafaY + sag * s + yukari * c,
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

/** Baş yönü kareden kareye titrer. Yaklaşık yarım saniyelik yumuşatma gürültüyü yarıya indirir. */
class BasSuzgeci {
    private var son: Bas? = null
    private var sonT = 0L

    fun isle(b: Bas, t: Long): Bas {
        val e = son
        val dt = (t - sonT) / 1000f
        sonT = t
        if (e == null || dt > 2f || dt < 0f) { son = b; return b }
        val a = 1f - kotlin.math.exp(-dt / 0.6f)
        fun aci(x: Float, y: Float): Float { var f = (y - x) % 360f; if (f > 180f) f -= 360f; if (f < -180f) f += 360f; return x + f * a }
        return Bas(
            aci(e.sagaSola, b.sagaSola), e.yukariAsagi + (b.yukariAsagi - e.yukariAsagi) * a,
            e.boyut + (b.boyut - e.boyut) * a, e.yerX + (b.yerX - e.yerX) * a, e.yerY + (b.yerY - e.yerY) * a, aci(e.govde, b.govde),
        ).also { son = it }
    }
}

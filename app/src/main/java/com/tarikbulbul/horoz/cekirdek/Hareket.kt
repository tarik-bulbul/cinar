package com.tarikbulbul.horoz.cekirdek

import kotlin.math.abs
import kotlin.math.sqrt

/** İvmeölçerden sallama sayar. Yer çekimini ayırır; yürümeyi ve masaya dokunmayı saymaz. */
class SallamaSayaci {
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var onceki = -1L
    private var hazir = true
    private var sx = 0f
    private var sy = 0f
    private var sz = 0f
    private var sonSayim = Long.MIN_VALUE / 2
    var sayi = 0
        private set

    /** Yeni bir sallama sayıldıysa true döner. */
    fun besle(x: Float, y: Float, z: Float, ns: Long): Boolean {
        if (onceki < 0) {
            gx = x; gy = y; gz = z; onceki = ns
            return false
        }
        val dt = ((ns - onceki) / 1e9f).coerceIn(0f, 0.2f)
        onceki = ns
        val k = dt / (0.35f + dt)
        gx += k * (x - gx); gy += k * (y - gy); gz += k * (z - gz)
        val dx = x - gx
        val dy = y - gy
        val dz = z - gz
        val guc = sqrt(dx * dx + dy * dy + dz * dz)
        if (guc < ALT) hazir = true
        // Yeni sallama: güç bir kez düşmüş ya da yön tersine dönmüş olmalı.
        val ters = dx * sx + dy * sy + dz * sz < 0f
        if (guc > UST && (hazir || ters) && ns - sonSayim > ARA) {
            hazir = false
            sx = dx; sy = dy; sz = dz
            sonSayim = ns
            sayi++
            return true
        }
        return false
    }

    private companion object {
        const val UST = 11f
        const val ALT = 6f
        const val ARA = 110_000_000L
    }
}

/** Adım algılayıcısı olmayan telefonlar için ivmeölçerden adım sayar. Düzenli dört adımdan sonra saymaya başlar. */
class AdimSayaci {
    private var orta = 9.81f
    private var ince = 0f
    private var onceki = -1L
    private var tepede = false
    private var sonAdim = Long.MIN_VALUE / 2
    private var sonAra = 0L
    private var dizi = 0
    var sayi = 0
        private set

    fun besle(x: Float, y: Float, z: Float, ns: Long): Boolean {
        val b = sqrt(x * x + y * y + z * z)
        if (onceki < 0) {
            orta = b; onceki = ns
            return false
        }
        val dt = ((ns - onceki) / 1e9f).coerceIn(0f, 0.2f)
        onceki = ns
        orta += dt / (1.2f + dt) * (b - orta)
        ince += dt / (0.05f + dt) * (b - orta - ince)
        if (tepede) {
            if (ince < 0.2f) tepede = false
            return false
        }
        if (ince < 1.0f) return false
        tepede = true
        val ara = ns - sonAdim
        sonAdim = ns
        val duzenli = ara in 280_000_000L..1_300_000_000L && (sonAra == 0L || abs(ara - sonAra) < sonAra * 0.45f) && ince < 9f
        sonAra = if (ara in 280_000_000L..1_300_000_000L) ara else 0L
        if (!duzenli) {
            dizi = 1
            return false
        }
        dizi++
        if (dizi < 4) return false
        sayi += if (dizi == 4) 4 else 1
        return true
    }
}

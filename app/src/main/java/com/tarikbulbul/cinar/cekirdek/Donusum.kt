package com.tarikbulbul.cinar.cekirdek

/**
 * Kameranın yan duran görüntüsünü dik çevirir ve istenen bölgeyi keser.
 * donus: görüntüyü dikleştirmek için saat yönünde kaç derece çevrilecek (0, 90, 180, 270).
 */
class Donusum(private val w: Int, private val h: Int, private val donus: Int) {
    val dikEn = if (donus % 180 == 0) w else h
    val dikBoy = if (donus % 180 == 0) h else w

    /** Dik görüntüdeki (x, y) pikselinin algılayıcıdaki sırası: satır * w + sütun. */
    fun algilayici(x: Int, y: Int): Int = when (donus) {
        90 -> (h - 1 - x) * w + y
        180 -> (h - 1 - y) * w + (w - 1 - x)
        270 -> x * w + (w - 1 - y)
        else -> y * w + x
    }

    /**
     * Dik görüntüde (x0, y0) köşesinden başlayan en x boy bölgesi, hedefEn x hedefBoy piksele örneklenir.
     * sutunX true ise algılayıcı sütunu çıktı sütununa, false ise çıktı satırına bağlıdır.
     */
    class Eksen(val sutunX: Boolean, val a: IntArray, val b: IntArray)

    fun eksenler(x0: Float, y0: Float, en: Float, boy: Float, hedefEn: Int, hedefBoy: Int): Eksen {
        val xs = IntArray(hedefEn) { (x0 + (it + 0.5f) * en / hedefEn).toInt().coerceIn(0, dikEn - 1) }
        val ys = IntArray(hedefBoy) { (y0 + (it + 0.5f) * boy / hedefBoy).toInt().coerceIn(0, dikBoy - 1) }
        return when (donus) {
            90 -> { for (i in xs.indices) xs[i] = h - 1 - xs[i]; Eksen(false, ys, xs) }
            180 -> { for (i in xs.indices) xs[i] = w - 1 - xs[i]; for (i in ys.indices) ys[i] = h - 1 - ys[i]; Eksen(true, xs, ys) }
            270 -> { for (i in ys.indices) ys[i] = w - 1 - ys[i]; Eksen(false, ys, xs) }
            else -> Eksen(true, xs, ys)
        }
    }

    companion object {
        /**
         * Kare kaç derece çevrilince dik durur. algilayici: SENSOR_ORIENTATION, ekran: Display.rotation derecesi.
         * Ön kamera ekranla aynı yöne baktığı için ekran dönüşü eklenir, arka kamerada çıkarılır.
         */
        fun kameraDonusu(algilayici: Int, ekran: Int, onKamera: Boolean): Int =
            ((if (onKamera) algilayici + ekran else algilayici - ekran) % 360 + 360) % 360

        /** YUV'den ARGB'ye, tam sayı hesabı (BT.601). */
        fun renk(y: Int, u: Int, v: Int): Int {
            val c = 298 * (y - 16).coerceAtLeast(0); val d = u - 128; val e = v - 128
            val r = (c + 409 * e + 128) shr 8
            val g = (c - 100 * d - 208 * e + 128) shr 8
            val b = (c + 516 * d + 128) shr 8
            return -0x1000000 or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
        }
    }
}

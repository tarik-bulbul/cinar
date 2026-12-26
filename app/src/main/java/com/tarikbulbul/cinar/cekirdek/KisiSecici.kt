package com.tarikbulbul.cinar.cekirdek

/** Kutu 0-1 arası oranlarla. */
class Kutu(val x: Float, val y: Float, val en: Float, val boy: Float, val puan: Float) {
    val alan: Float get() = en * boy
    fun ortusme(o: Kutu): Float {
        val g = minOf(x + en, o.x + o.en) - maxOf(x, o.x)
        val h = minOf(y + boy, o.y + o.boy) - maxOf(y, o.y)
        return if (g <= 0 || h <= 0) 0f else g * h / minOf(alan, o.alan)
    }
}

/**
 * Karedeki en büyük kişi kullanıcıdır. Kullanıcı kalkınca arkadaki kişi en büyük kalabilir.
 * Bu yüzden kullanıcının olağan büyüklüğü öğrenilir. Ondan çok küçük olan kişi sayılmaz.
 */
class KisiSecici {
    var olagan = 0f
        private set
    private var sayac = 0

    fun sifirla() { olagan = 0f; sayac = 0 }

    fun sec(kutular: List<Kutu>, enAzAlan: Float): Kutu? {
        val enBuyuk = kutular.maxByOrNull { it.alan } ?: return null
        val sinir = maxOf(enAzAlan, if (sayac >= OGRENME) olagan * ORAN else 0f)
        if (enBuyuk.alan < sinir) return null
        val hiz = when {
            sayac < OGRENME -> 1f / (sayac + 1)
            enBuyuk.alan > olagan -> 0.1f
            else -> 0.02f
        }
        olagan += (enBuyuk.alan - olagan) * hiz
        sayac++
        return enBuyuk
    }

    private companion object {
        const val OGRENME = 10
        const val ORAN = 0.4f
    }
}

package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs

/** Kamera hep açıktır. Görünürde kimse yoksa kareler daha seyrek incelenir. Süreler milisaniye. */
object Tempo {
    /** Bu süreye kadar yokluk, algılama hatası sayılır. Yüz ve baş son görülen yerde aranmayı sürdürür. */
    const val KISA_KAYIP = 10_000L

    /** İki kişi araması arasındaki süre. yok: kişinin son görülmesinden beri geçen süre. */
    fun kisiArasi(yok: Long): Long = when {
        yok < 120_000 -> 1_000
        yok < 600_000 -> 3_000
        yok < 3_600_000 -> 5_000
        else -> 10_000
    }

    /**
     * İki göz karesi arasındaki süre. Göz net seçiliyorken saniyede 5 kare, 8 kare kadar iyi yakalar ve üçte bir daha
     * az iş yapar. Göz zor seçiliyorken, öğrenirken ve oturuş değişirken tam hız gerekir.
     */
    fun yuzArasi(kolay: Boolean, agir: Boolean, sicak: Boolean): Long = if (sicak) 330 else if (agir) 250 else if (kolay) 190 else 125
}

/** Tabletin duruşu, dereceyle: 0, 90, 180, 270. Kısa sarsıntı yönü değiştirmez. */
class YonSuzgeci {
    @Volatile var yon = -1
        private set
    private var aday = -1; private var sayi = 0

    /** derece: doğal duruştan saat yönünde dönüş, 0-359. Tablet yatıksa -1 gelir, son yön korunur. */
    fun isle(derece: Int) {
        if (derece < 0) return
        val q = (derece + 45) / 90 % 4 * 90
        val fark = abs((derece - q + 540) % 360 - 180)
        if (q == yon || (yon >= 0 && fark > 30)) { sayi = 0; return }
        sayi = if (q == aday) sayi + 1 else 1
        aday = q
        if (yon < 0 || sayi >= 3) { yon = q; sayi = 0 }
    }
}

package com.tarikbulbul.cinar.cekirdek

/**
 * Sıradaki eğitim önerisi: eğitimlerin en az örnek koşullarından karşılanmayanlar, en eksiği önce. Yalnız sayar; eğitim başlatmaz, sonuç üzerine
 * bir şey söylemez. Sınırlar eğitimlerin kendi sabitleridir.
 */
object EgitimOnerisi {
    /** Sıra, eşit eksiklerin sırasıdır. EGITIM: o iş ve açıda yeni bir ileri eğitim. TOPLAM: derin ağın bütün kayıtlardan istediği ayrı eğitim. */
    enum class Tur { EGITIM, DAGILMA_YANITI, ODAK_YANITI, TOPLAM, DAGILMA_TURU, DUSUNME }

    /**
     * Bir iş ve açı. kullanim: son ölçümün ya da eğitimin anı. oturum: ileri ve serbest eğitim sayısı. sonuc: hareket modelinin sınavı, model yoksa null.
     * temelEksik: dayandığı tek alanlı işlerin eğitimi bu açıda eksik, önce onlar yapılır.
     */
    class Aci(val isi: Int, val yer: Int, val ad: String, val kullanim: Long, val oturum: Int, val sonuc: Davranis.Sonuc?, val temelEksik: Boolean)
    /** Kullanıcının kendi yanıtları. */
    class Yanitlar(val odak: Int, val dagilma: Int)
    class Oneri(val tur: Tur, val metin: String, val isi: Int, val yer: Int, val sayi: Int, val gerek: Int, internal val kullanim: Long = Long.MAX_VALUE)

    /** yanitlar null: bilinmiyor ya da kullanılmıyor. derinOturumlu: derin ağ zaten ayrı eğitimlerle sınandı. */
    fun hesapla(acilar: List<Aci>, yanitlar: Yanitlar?, derinOturumlu: Boolean, t: Long): List<Oneri> {
        val l = ArrayList<Oneri>()
        for (a in acilar) { if (a.kullanim < t - KULLANIM) continue
            fun ekle(tur: Tur, metin: String, sayi: Int, gerek: Int) { l.add(Oneri(tur, "${a.ad}: $metin", a.isi, a.yer, sayi, gerek, a.kullanim)) }
            val s = a.sonuc
            // Model varsa ayrı eğitimle sınanıp sınanmadığını kendisi söyler: kısa kalmış eğitim ayrı sayılmaz, başka açınınki sayılabilir.
            if (!a.temelEksik && if (s != null) s.oturum == 0 else a.oturum < AYRI) ekle(Tur.EGITIM, "${a.oturum + 1}. eğitim", minOf(a.oturum, AYRI - 1), AYRI)
            if (s != null && s.yeni < 0 && s.adimlar.size < AYRI) ekle(Tur.DAGILMA_TURU, "dağılma türü ${s.adimlar.size}/$AYRI", s.adimlar.size, AYRI)
            if (s != null && (s.adlar[Ad.DUSUNME] ?: 0) == 0) ekle(Tur.DUSUNME, "düşünme örneği", 0, 1)
        }
        fun genel(tur: Tur, ad: String, sayi: Int, gerek: Int) { if (sayi < gerek) l.add(Oneri(tur, "$ad: $sayi/$gerek", 0, 0, sayi, gerek)) }
        if (yanitlar != null) { genel(Tur.DAGILMA_YANITI, "Dağılma yanıtı", yanitlar.dagilma, OgrenciEgitimi.EN_AZ_DAGILMA); genel(Tur.ODAK_YANITI, "Odak yanıtı", yanitlar.odak, SeyirEgitimi.EN_AZ_ODAK) }
        // Hiç eğitim yokken gereken zaten "1. eğitim"dir.
        val toplam = acilar.sumOf { it.oturum }; if (!derinOturumlu && toplam > 0 && acilar.any { it.kullanim >= t - KULLANIM }) genel(Tur.TOPLAM, "Derin Ağ, eğitim", toplam, AgEgitimi.BOLUM)
        return l.sortedWith(compareBy<Oneri> { it.sayi.toFloat() / it.gerek }.thenBy { it.tur }.thenByDescending { it.kullanim }).take(EN_COK)
    }

    /** Birini sınamak için modelin öğreneceği bir başkası kalmalıdır: hareket modeli eğitimleri de dağılma türlerini de ancak ikisi varsa ayrı sınar. */
    private const val AYRI = 2
    private const val EN_COK = 3
    /** Bu süredir ölçümü de eğitimi de olmayan açı önerilmez. */
    const val KULLANIM = 30 * 86_400_000L
}

package serbest

import com.tarikbulbul.cinar.cekirdek.*

/** Uygulamanın, sürümler arasında değişen çağrıları. Eski sürümle karşılaştırırken yalnız bu dosya değişir. */
object Kopru {
    fun seyirDizileri(a: Akis) = SeyirEgitimi.ileriDizileri(a, null, true)
    /** Hareket modelinin serbest eğitim kayıtları: bu açı ve ona oturtulmuş ötekiler (Merkez.davranisKayitlari). */
    fun hareketKayitlari(bu: Akis, oteki: List<Akis>) = listOf(Davranis.Kayit(bu)) + oteki.map { Davranis.Kayit(it.oturt(bu)) }
    fun kurul(h: Davranis?, a: AgModeli?, s: SeyirModeli?, z: Long) = Kurul().also { k ->
        h?.sonuc?.let { k.belgele(Kurul.HAREKET, z, it.sinavOdak, it.sinavDagilma) }; a?.sonuc?.let { k.belgele(Kurul.DERIN, z, it.sinavOdak, it.sinavDagilma) }; s?.sonuc?.let { k.belgele(Kurul.SEYIR, z, it.oturumOdak, it.oturumDagilma) } }
    fun paylar(k: Kurul, h: Float, a: Float, s: Float, w: FloatArray) = if (System.getProperty("duzen") == "zincir") Kurul.paylar(h, a, s, w) else k.paylar(h, a, s, w)
    fun ogren(k: Kurul, simdi: Long) { k.durum = Kurul.ogren(k.notlar, simdi, k.belgeler) }
}

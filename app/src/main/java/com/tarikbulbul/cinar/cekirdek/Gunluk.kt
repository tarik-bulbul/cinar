package com.tarikbulbul.cinar.cekirdek

/**
 * Olağan ölçümün etiketlenecek parçası, en çok bir saat: serbest eğitimdeki gibi hareket satırları ve geniş kayıt, ama sorulan anlar
 * yalnız ölçümün kendi soruları ve uyarılarıdır. Yalnız sayılar tutulur, görüntü yoktur. Android'e bağlı değildir.
 *
 * Parça dolunca [isle] arka planda bir kez koşar. O andan sonra satır eklenmez.
 */
class GunlukParca(val basi: Long, val isi: Int, val aci: Int) {
    /** z: sorunun saati. */
    private class Yanit(val z: Long, val etiket: Int, val rastgele: Boolean, /** Ne zamandır öyleydi, ms. */ var sure: Long = 0L)
    /** oylar: arşive. uclar: havuza. ogrendi: etiketçilerin güveni ya da denetimi değişti. */
    class Sonuc(val oylar: OyArsivi.Oturum?, val uclar: List<UcHavuzu.Uc>, val ogrendi: Boolean)

    private val akis = Akis(); private var zaman = LongArray(4096); private val duyu = DuyuTamponu(); private val ag = AgGorusu(); private val yanitlar = ArrayList<Yanit>()
    /** Bu işin ve açının fotoğraf etiketleri. Etiketlenirken okunur. */
    @Volatile var fotolar: FotoKumesi? = null
    val n: Int get() = akis.n
    val dolu: Boolean get() = n >= EN_COK
    /** Hesaplanmaya değer: bir yanıt ya da birkaç dakika var. */
    val deger: Boolean get() = n >= EN_AZ || n >= Akis.PENCERE && yanitlar.isNotEmpty()

    fun satir(t: Long, v: FloatArray, kopuk: Boolean) {
        // Kare gecikince aynı saatte birkaç satır gelir.
        if (dolu || n > 0 && t < zaman[n - 1]) return
        if (n == zaman.size) zaman = zaman.copyOf(n * 2)
        val ara = n == 0 || t - zaman[n - 1] > BOSLUK
        zaman[n] = t; akis.ekle(v, kopuk || ara)
    }
    fun duyu(s: Duyu.Satir) = duyu.ekle(s)
    /** Ağların o saniyedeki görüşü, DikkatMotoru.yargi sırasıyla. */
    fun yargi(t: Long, y: FloatArray) = ag.ekle(t, y)
    /** z saatindeki yanıt bu kadar süreyi kapsar. */
    fun uzat(z: Long, sure: Long) { yanitlar.lastOrNull { it.z == z }?.sure = sure }
    fun yanit(z: Long, etiket: Int, rastgele: Boolean) { if (etiket != Etiket.YOK && n > 0 && z >= basi) yanitlar.add(Yanit(z, etiket, rastgele)) }

    fun duzelt(z: Long, eski: Int, yeni: Int) { for (i in yanitlar.indices.reversed()) { val y = yanitlar[i]; if (y.z == z && y.etiket == eski) { if (yeni == Etiket.YOK) yanitlar.removeAt(i) else yanitlar[i] = Yanit(z, yeni, y.rastgele, y.sure) } } }

    /** Sorudan önceki son pencerenin ilk satırı. Soru anında kayıt yoksa -1. */
    private fun penceresi(y: Yanit): Int {
        var a = 0; var s = n; while (a < s) { val o = (a + s) ushr 1; if (zaman[o] <= y.z) a = o + 1 else s = o }
        val i = a - 1; val b = i - Akis.PENCERE + 1
        return if (b < 0 || y.z - zaman[i] > BOSLUK || akis.kopuk.nextSetBit(b + 1) in b + 1..i) -1 else b
    }

    /** Yanıtın kapsadığı ilk satır: kopuklukta durur. */
    private fun ilki(y: Yanit, b: Int): Int { var i = b; while (i > 0 && !akis.kopuk[i] && zaman[i - 1] >= y.z - y.sure) i--; return i }

    /** Etiketler, yanıtlardan etiketçilerin güvenini ayarlar. Saniyeler sürebilir. */
    fun isle(model: EtiketModeli): Sonuc {
        if (n < Akis.PENCERE) return Sonuc(null, emptyList(), false)
        val o = EtiketOturumu(model, basi, isi, aci); val l = yanitlar.map { it to penceresi(it) }.filter { it.second >= 0 }
        // Çeliştiği için ayrılmış fotoğraf sayılmaz.
        val foto = fotolar?.hepsi()?.filter { !it.ayri }?.map { AgFoto(it.an, it.dagilma, it.z) }?.let { FotoTanigi.kur(it, basi, zaman[n - 1]) }
        fun hesapla() = o.hesapla(akis, { zaman[it] }, duyu, ag, foto)
        hesapla()
        if (l.isNotEmpty()) {
            // Rastgele sorunun yanıtı önce denetler, sonra öğretir. Dağılmanın sıklığı yanıt gelir gelmez yazılmıştır, burada ikinci kez sayılmaz.
            for ((y, b) in l) if (y.rastgele) o.denetle(b, zaman[b], y.etiket)
            for ((y, b) in l) o.yanit(b, y.etiket, EtiketCapasi.Tur.SECILI, ilki(y, b))
            hesapla(); o.kapat(gunluk = true)
        }
        return Sonuc(o.oylar(gunluk = true), o.uclar(), l.isNotEmpty())
    }

    companion object {
        /** Satır: bir saat; hesaplanmaya değen en kısa süre üç dakika. */
        const val EN_COK = 18_000; const val EN_AZ = 900
        /** Bundan uzun ara kopukluktur, ms. */
        private const val BOSLUK = 3_000L
    }
}

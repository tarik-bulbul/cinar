package com.tarikbulbul.cinar

import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.DuyuTamponu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.EtiketCapasi
import com.tarikbulbul.cinar.cekirdek.EtiketModeli
import com.tarikbulbul.cinar.cekirdek.EtiketOturumu
import com.tarikbulbul.cinar.cekirdek.GunlukParca
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.Serbest
import com.tarikbulbul.cinar.cekirdek.SerbestSorular
import com.tarikbulbul.cinar.cekirdek.UcHavuzu
import java.util.concurrent.ExecutorService

/**
 * Etiketçilerin uygulama tarafı: serbest eğitim sürerken etiketsiz süreyi yarım dakikada bir ve her yanıttan sonra yeniden etiketler, sorulacak anları seçer,
 * hiçbir gruba oturmayan anları havuzda bekletir. Olağan ölçümü saat saat, tablet serinken etiketler; oradaki her yanıt da etiketçilere
 * öğretir. Etiketleri yalnız öğrenciye gider.
 *
 * Çağrılar Merkez'in kilidi altındadır. Hesap ve dosya işleri ogrenen iş parçacığındadır, havuza yalnız orada dokunulur.
 */
internal class Etiketleyici(private val depo: AgDeposu, private val ogrenen: ExecutorService, private val kilit: Any, private val sicak: () -> Boolean) {
    @Volatile var model = EtiketModeli(); private set
    @Volatile var arsiv = OyArsivi(); private set
    private var havuz = UcHavuzu()
    /** Kullanıcının yanıtladığı bir uca benzeyen uçlar. Öğrencinin eğitimi okur. */
    @Volatile var benzerler: List<UcHavuzu.Uc> = emptyList(); private set
    private fun havuzYaz() { benzerler = havuz.uclar.filter { it.durum == UcHavuzu.Durum.KATILDI && it.kaynak != 0L }; depo.uclarYaz(havuz) }
    /** Kayıtlar silindi ya da yedekten geldi: sıradaki eski işler sonucunu yazmaz. */
    @Volatile private var no = 0

    /** Bir serbest eğitim. */
    inner class Masa(val s: Serbest, private val isi: Int, private val yer: Int) {
        val oturum = EtiketOturumu(model, s.basi, isi, yer)
        private val tampon = DuyuTamponu(); private val benim = no
        private var sonHesap = s.basi; @Volatile private var hesapta = false; /** Hesaplar arası en az süre: hesap uzadıkça açılır, zamanın onda birini geçmez. */ @Volatile private var ara = HESAP_ARASI; private var kapandi = false; private var yanitli = false; /** Yanıt geldi, etiketler daha onunla hesaplanmadı. */ private var bekleyen = false

        fun duyu(q: Duyu.Satir) = tampon.ekle(q)

        /** Saniyede bir ve yanıttan sonra. */
        fun tik(t: Long, hemen: Boolean = false) {
            if (hemen) bekleyen = true
            if (hesapta || kapandi || s.n < Akis.PENCERE || sicak() || t - sonHesap < if (bekleyen) ara / 10 else ara) return
            sonHesap = t; hesapta = true; bekleyen = false
            val h = hesap(); ogrenen.execute { val b = System.nanoTime(); try { h() } finally { ara = maxOf(HESAP_ARASI, (System.nanoTime() - b) / 100_000); hesapta = false } }
        }
        /** Hesabın girdisi kilit altında kopyalanır, kendisi arkada koşar. */
        private fun hesap(): () -> Unit {
            val a = s.akis.kopya(); val z = LongArray(a.n) { s.z(it) }; val g = s.agGorusu(); oturum.yonergeler(s.bloklar)
            return { dene { oturum.hesapla(a, z::get, tampon, g) } }
        }

        /** Kullanıcının bir ana yanıtı. b: pencerenin ilk satırı. */
        fun yanit(b: Int, etiket: Int, tur: EtiketCapasi.Tur) { oturum.yanit(b, etiket, tur); yanitli = true }

        /** Kayıt bitti: uç anlar eski oturumlardakilerle birlikte karşılaştırılır. sonra: yineleyenlerin soruları, kilit altında çağrılır. */
        fun bitti(resim: (Int) -> List<ByteArray>, sonra: (List<SerbestSorular.Soru>) -> Unit) {
            val h = hesap()
            ogrenen.execute {
                h()
                val uc = dene { if (benim != no) null else { val uygun: (UcHavuzu.Uc) -> Boolean = { u -> u.oturum == s.basi && synchronized(kilit) { s.satir(u.z).let { it >= 0 && resim(it).isNotEmpty() } } }
                    havuz.oturumSonu(oturum.uclar(), model.hafiza, uygun).also { havuzYaz() }.sorulacak.take(UC_SORU) } }.orEmpty()
                synchronized(kilit) { sonra(uc.mapNotNull { u -> val b = s.satir(u.z); if (b < 0 || b + Akis.PENCERE > s.n) null else SerbestSorular.Soru(b, s.z(b + Akis.PENCERE - 1), resim(b), uc = u) }) }
            }
        }
        fun ucYanit(u: UcHavuzu.Uc, etiket: Int) { ogrenen.execute { dene { if (benim == no) { havuz.yanitla(u, etiket); havuzYaz() } } } }

        /** Sorular da bitti: öğrenilenler modele geçer. etiketli: kullanıcıdan bir etiket geldi. */
        fun kapat(etiketli: Boolean) {
            if (kapandi) return
            kapandi = true; val h = hesap(); val yaz = etiketli || yanitli
            ogrenen.execute { h(); dene { if (benim == no) { if (yaz) { oturum.kapat(); depo.etiketciYaz(model) }; oturum.oylar()?.let { arsiv.ekle(it) }; depo.oylarYaz(arsiv) } } }
        }
    }

    // ---- Olağan ölçüm ----

    private var parca: GunlukParca? = null
    /** Hesap bekleyen parçalar. Tablet uzun süre sıcaksa en eskisi bırakılır. */
    private val siradaki = ArrayDeque<GunlukParca>(); private var isleniyor = false

    /** Hareket satırı. İş ya da açı değişince ve saat dolunca yeni parça başlar. */
    fun gunlukSatir(t: Long, v: FloatArray, kopuk: Boolean, isi: Int, yer: Int) {
        val p = parca?.takeIf { it.isi == isi && it.aci == yer && !it.dolu } ?: run { gunlukKes(); GunlukParca(t, isi, yer).also { parca = it } }
        p.satir(t, v, kopuk)
    }
    fun gunlukDuyu(q: Duyu.Satir) { parca?.duyu(q) }
    fun gunlukYargi(t: Long, y: FloatArray) { parca?.yargi(t, y) }
    /** z saatindeki yanıt bu kadar süreyi kapsar, ms. Parça bu arada bittiyse sıradadır. */
    fun gunlukUzat(z: Long, sure: Long) { parca?.uzat(z, sure); siradaki.forEach { it.uzat(z, sure) } }
    /** Ölçümün sorusuna ya da uyarısına yanıt. z: sorunun saati. */
    fun gunlukYanit(z: Long, etiket: Int, rastgele: Boolean) { parca?.yanit(z, etiket, rastgele) }
    /** Sonradan yanıtlanan an: parçası bitmiş, sırada bekliyor olabilir. Etiketlenmişse yanıt yalnız öteki yerlere yazılır. */
    fun gunlukYanit(z: Long, etiket: Int, rastgele: Boolean, isi: Int, yer: Int) { (siradaki + listOfNotNull(parca)).lastOrNull { it.isi == isi && it.aci == yer && it.basi <= z }?.yanit(z, etiket, rastgele) }
    /** Süren parça biter, sıraya girer. */
    fun gunlukKes() { parca?.takeIf { it.deger }?.let { siradaki.addLast(it) }; parca = null; while (siradaki.size > EN_COK_SIRA) siradaki.removeFirst() }
    /** Saniyede bir: sıradaki parça, tablet sıcak değilken en düşük öncelikli iş parçacığında etiketlenir. */
    fun gunlukBak() {
        if (isleniyor || siradaki.isEmpty() || sicak()) return
        val p = siradaki.removeFirst(); val n = no; isleniyor = true
        ogrenen.execute {
            try { dene { if (n == no) gunlukIsle(p, n) } } finally { synchronized(kilit) { isleniyor = false } }
        }
    }
    private fun gunlukIsle(p: GunlukParca, n: Int) {
        val s = p.isle(model); if (n != no) return
        s.oylar?.let { arsiv.ekle(it); depo.oylarYaz(arsiv) }; if (s.ogrendi) depo.etiketciYaz(model)
        // Görüntü yoktur, uç sorulmaz; bir benzeri serbest eğitimde yanıtlanınca adını alır.
        if (s.uclar.isNotEmpty()) { havuz.oturumSonu(s.uclar, model.hafiza) { false }; havuzYaz() }
    }
    private fun gunlukSil(isi: Int?, yer: Int?) {
        val gider = { p: GunlukParca -> (isi == null || p.isi == isi) && (yer == null || p.aci == yer) }
        if (parca?.let(gider) == true) parca = null
        siradaki.removeAll(gider)
    }

    /** Serbest eğitimin dışındaki rastgele soruya yanıt: dağılmanın olağan sıklığı bundan çıkar. */
    fun rastgele(etiket: Int) { if (etiket != Etiket.ODAK && etiket != Etiket.DAGILMA) return; model.rastgeleYanit(etiket == Etiket.DAGILMA); val n = no; ogrenen.execute { if (n == no) depo.etiketciYaz(model) } }

    /** Örneği az davranışların yönergeleri, en gereklisi başta. */
    fun eksik(alanlar: Set<String>): List<Int> = model.eksikDavranis(alanlar, 12).map { it.no }

    fun yukle() { val n = ++no; gunlukSil(null, null)
        ogrenen.execute { val m = depo.etiketci(); val h = depo.uclar(); val a = depo.oylar(); synchronized(kilit) { if (n == no) { model = m; havuz = h; arsiv = a; benzerler = h.uclar.filter { it.durum == UcHavuzu.Durum.KATILDI && it.kaynak != 0L } } } } }
    /** null: hepsi. İş ya da açı silindi. */
    fun cikar(isi: Int?, yer: Int?) { gunlukSil(isi, yer); val n = no; ogrenen.execute { dene { if (n == no) { model.sil(isi, yer); arsiv.sil(isi, yer); havuz.sil(isi, yer); depo.etiketciYaz(model); depo.oylarYaz(arsiv); havuzYaz() } } } }
    /** Her şey baştan. Dosyaları AgDeposu siler. */
    fun sil() { no++; gunlukSil(null, null); model = EtiketModeli(); arsiv = OyArsivi(); benzerler = emptyList(); ogrenen.execute { havuz = UcHavuzu() } }

    private fun <T> dene(f: () -> T): T? = try { f() } catch (e: Exception) { Log.e("Cinar", "etiketçi", e); null }

    private companion object { const val HESAP_ARASI = 30_000L; const val EN_COK_SIRA = 3; /** Bir oturumun sonunda uç anlardan en çok bu kadarı sorulur. */ const val UC_SORU = 4 }
}

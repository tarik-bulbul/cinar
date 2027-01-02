package com.tarikbulbul.cinar

import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.EtiketModeli
import com.tarikbulbul.cinar.cekirdek.FotoKumesi
import com.tarikbulbul.cinar.cekirdek.GunlukParca
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.UcHavuzu
import java.util.concurrent.ExecutorService

/**
 * Etiketçilerin uygulama tarafı: ölçümü saat saat, tablet serinken etiketler, hiçbir gruba oturmayan anları havuzda bekletir. Oradaki her
 * yanıt da etiketçilere öğretir. Etiketleri yalnız öğrenciye ve düşük payla derin ağa gider.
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

    private var parca: GunlukParca? = null
    /** Hesap bekleyen parçalar. Tablet uzun süre sıcaksa en eskisi bırakılır. */
    private val siradaki = ArrayDeque<GunlukParca>(); private var isleniyor = false

    /** Hareket satırı. İş ya da açı değişince ve saat dolunca yeni parça başlar. */
    fun gunlukSatir(t: Long, v: FloatArray, kopuk: Boolean, isi: Int, yer: Int, fotolar: FotoKumesi?) {
        val p = parca?.takeIf { it.isi == isi && it.aci == yer && !it.dolu } ?: run { gunlukKes(); GunlukParca(t, isi, yer).also { parca = it } }
        if (fotolar != null) p.fotolar = fotolar
        p.satir(t, v, kopuk)
    }
    /** Fotoğraf silindi. gunler: fotoğrafı duran günler. */
    fun fotoKalan(isi: Int, yer: Int, gunler: Set<Long>) { val n = no; ogrenen.execute { dene { if (n == no && arsiv.fotoKalan(isi, yer, gunler)) depo.oylarYaz(arsiv) } } }
    fun gunlukDuyu(q: Duyu.Satir) { parca?.duyu(q) }
    fun gunlukYargi(t: Long, y: FloatArray) { parca?.yargi(t, y) }
    /** z saatindeki yanıt bu kadar süreyi kapsar, ms. Parça bu arada bittiyse sıradadır. */
    fun gunlukUzat(z: Long, sure: Long) { parca?.uzat(z, sure); siradaki.forEach { it.uzat(z, sure) } }
    /** Yanıt düzeltildi ya da silindi: etiketlenmeyi bekleyen parçada ve öğrenilmiş anlarda. rastgele: olağan sıklık da düzelsin, işin yinelenmesinde verilmez. */
    fun duzelt(z: Long, isi: Int, yer: Int, eski: Int, yeni: Int, rastgele: Boolean) { (siradaki + listOfNotNull(parca)).forEach { it.duzelt(z, eski, yeni) }; val n = no
        ogrenen.execute { dene { if (n == no) { if (rastgele) model.rastgeleDuzelt(eski, yeni); if (model.duzelt(z, isi, yer, eski, yeni) || rastgele) depo.etiketciYaz(model) } } } }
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
        // Görüntü yoktur, uç sorulmaz.
        if (s.uclar.isNotEmpty()) { havuz.oturumSonu(s.uclar, model.hafiza) { false }; havuzYaz() }
    }
    private fun gunlukSil(isi: Int?, yer: Int?) {
        val gider = { p: GunlukParca -> (isi == null || p.isi == isi) && (yer == null || p.aci == yer) }
        if (parca?.let(gider) == true) parca = null
        siradaki.removeAll(gider)
    }

    /** Rastgele soruya yanıt: dağılmanın olağan sıklığı bundan çıkar. */
    fun rastgele(etiket: Int) { if (etiket != Etiket.ODAK && etiket != Etiket.DAGILMA) return; model.rastgeleYanit(etiket == Etiket.DAGILMA); val n = no; ogrenen.execute { if (n == no) depo.etiketciYaz(model) } }

    fun yukle() { val n = ++no; gunlukSil(null, null)
        ogrenen.execute { val m = depo.etiketci(); val h = depo.uclar(); val a = depo.oylar(); synchronized(kilit) { if (n == no) { model = m; havuz = h; arsiv = a; benzerler = h.uclar.filter { it.durum == UcHavuzu.Durum.KATILDI && it.kaynak != 0L } } } } }
    /** null: hepsi. İş ya da açı silindi. */
    fun cikar(isi: Int?, yer: Int?) { gunlukSil(isi, yer); val n = no; ogrenen.execute { dene { if (n == no) { model.sil(isi, yer); arsiv.sil(isi, yer); havuz.sil(isi, yer); depo.etiketciYaz(model); depo.oylarYaz(arsiv); havuzYaz() } } } }
    /** Her şey baştan. Dosyaları AgDeposu siler. */
    fun sil() { no++; gunlukSil(null, null); model = EtiketModeli(); arsiv = OyArsivi(); benzerler = emptyList(); ogrenen.execute { havuz = UcHavuzu() } }

    private fun <T> dene(f: () -> T): T? = try { f() } catch (e: Exception) { Log.e("Cinar", "etiketçi", e); null }

    private companion object { const val EN_COK_SIRA = 3 }
}

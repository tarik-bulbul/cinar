package com.tarikbulbul.cinar

import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.EtiketModeli
import com.tarikbulbul.cinar.cekirdek.FotoKumesi
import com.tarikbulbul.cinar.cekirdek.GunlukParca
import com.tarikbulbul.cinar.cekirdek.IleriGosterisi
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.UcHavuzu
import com.tarikbulbul.cinar.cekirdek.YasananAn
import java.util.concurrent.ExecutorService

/**
 * Etiketçilerin uygulama tarafı: ölçümü saat saat, tablet serinken etiketler, hiçbir gruba oturmayan anları havuzda bekletir. Oradaki her
 * yanıt da etiketçilere öğretir. Etiketleri yalnız öğrenciye, düşük payla da derin ağa ve Seyir'e gider.
 *
 * Çağrılar Merkez'in kilidi altındadır. Hesap ve dosya işleri ogrenen iş parçacığındadır, havuza yalnız orada dokunulur.
 */
internal class Etiketleyici(private val depo: AgDeposu, private val ogrenen: ExecutorService, private val kilit: Any,
                            private val akislar: AkisDeposu? = null, /** İleri eğitim kaydı olan iş ve açılar. */ private val ileriYerleri: () -> List<Pair<Int, Int>> = { emptyList() }, private val sicak: () -> Boolean) {
    @Volatile var model = EtiketModeli(); private set
    @Volatile var arsiv = OyArsivi(); private set
    private var havuz = UcHavuzu()
    /** Kullanıcının yanıtladığı bir uca benzeyen uçlar. Öğrencinin eğitimi okur. */
    @Volatile var benzerler: List<UcHavuzu.Uc> = emptyList(); private set
    private fun havuzYaz() { benzerler = havuz.uclar.filter { it.durum == UcHavuzu.Durum.KATILDI && it.kaynak != 0L }; depo.uclarYaz(havuz) }

    /** Süren parçanın kopyası. Parça bitince, yenisi başlayana dek durur: ayrılan anın yanıtı sonradan gelebilir. */
    private var canli: YasananAn? = null
    /** Yaşanan anın uca benzediği son saat ve son bakılan saat. */
    private var ucAni = 0L; private var ucBakilan = 0L; private var ucBakiliyor = false
    private fun canliSatir(p: GunlukParca, t: Long, v: FloatArray, kopuk: Boolean) { val k = canli?.takeIf { it.basi == p.basi && it.isi == p.isi && it.aci == p.aci } ?: YasananAn(p.basi, p.isi, p.aci).also { canli = it }; k.satir(t, v, kopuk) }
    /** Yaşanan an, havuzda yineleyen bir uca benziyor mu. Yalnız soru sorulabilecekken çağrılır; dakikada bir, tablet serinken hesaplanır, sonucu sonraki çağrılar görür. */
    fun ucaBenzer(t: Long): Boolean {
        if (t - ucAni in 0..UC_TAZE) { ucAni = 0L; return true }
        if (ucBakiliyor || t - ucBakilan in 0 until UC_ARASI || sicak()) return false
        ucBakilan = t; val an = canli?.al(t) ?: return false; val n = no; ucBakiliyor = true
        ogrenen.execute { val b = dene { n == no && havuz.benzer(an()) } == true; synchronized(kilit) { ucBakiliyor = false; if (b && n == no) ucAni = t } }
        return false
    }
    /** z saatindeki yanıt, o ana benzeyen uçları da adlandırır. Yalnız öğrenciyi, o yanıtı gören üyelerde besler: sınava, kapıya, Karne'ye, Kurul'a girmez. */
    fun ucYanit(z: Long, etiket: Int, isi: Int, yer: Int) { val an = canli?.takeIf { it.isi == isi && it.aci == yer }?.al(z) ?: return; val n = no
        ogrenen.execute { dene { if (n == no && havuz.yasanan(an(), etiket)) havuzYaz() } } }
    /** Yanıt düzeltildi ya da silindi. Eski sözü taşıyan uçlar, sırası gelene dek öğrenciye verilmez. */
    private fun ucDuzelt(z: Long, eski: Int, yeni: Int) { benzerler = benzerler.filter { it.kaynak != UcHavuzu.kaynagi(z) }; val n = no
        ogrenen.execute { dene { if (n == no && havuz.duzelt(z, eski, yeni)) havuzYaz() } } }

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
        canliSatir(p, t, v, kopuk)
    }
    /** Fotoğraf silindi. gunler: fotoğrafı duran günler. */
    fun fotoKalan(isi: Int, yer: Int, gunler: Set<Long>) { val n = no; ogrenen.execute { dene { if (n == no && arsiv.fotoKalan(isi, yer, gunler)) depo.oylarYaz(arsiv) } } }
    fun gunlukDuyu(q: Duyu.Satir) { parca?.duyu(q); canli?.duyu(q) }
    fun gunlukYargi(t: Long, y: FloatArray) { parca?.yargi(t, y) }
    /** z saatindeki yanıt bu kadar süreyi kapsar, ms. Parça bu arada bittiyse sıradadır. */
    fun gunlukUzat(z: Long, sure: Long) { parca?.uzat(z, sure); siradaki.forEach { it.uzat(z, sure) } }
    /** Yanıt düzeltildi ya da silindi: etiketlenmeyi bekleyen parçada ve öğrenilmiş anlarda. rastgele: olağan sıklık da düzelsin, işin yinelenmesinde verilmez. */
    fun duzelt(z: Long, isi: Int, yer: Int, eski: Int, yeni: Int, rastgele: Boolean) { (siradaki + listOfNotNull(parca)).forEach { it.duzelt(z, eski, yeni) }; val n = no
        ogrenen.execute { dene { if (n == no) { if (rastgele) model.rastgeleDuzelt(eski, yeni); if (model.duzelt(z, isi, yer, eski, yeni) || rastgele) depo.etiketciYaz(model) } } }
        ucDuzelt(z, eski, yeni) }
    /** Ölçümün sorusuna ya da uyarısına yanıt. z: sorunun saati. */
    fun gunlukYanit(z: Long, etiket: Int, rastgele: Boolean) { parca?.yanit(z, etiket, rastgele) }
    /** Sonradan yanıtlanan an: parçası bitmiş, sırada bekliyor olabilir. Etiketlenmişse yanıt yalnız öteki yerlere yazılır. */
    fun gunlukYanit(z: Long, etiket: Int, rastgele: Boolean, isi: Int, yer: Int) { (siradaki + listOfNotNull(parca)).lastOrNull { it.isi == isi && it.aci == yer && it.basi <= z }?.yanit(z, etiket, rastgele) }
    /** Süren parça biter, sıraya girer. */
    fun gunlukKes() { parca?.takeIf { it.deger }?.let { siradaki.addLast(it) }; parca = null; while (siradaki.size > EN_COK_SIRA) siradaki.removeFirst() }
    /** Saniyede bir: sıradaki parça, tablet sıcak değilken en düşük öncelikli iş parçacığında etiketlenir. */
    fun gunlukBak() {
        if (ileriTara && !isleniyor && siradaki.isEmpty() && !sicak()) ileriBak()
        if (isleniyor || siradaki.isEmpty() || sicak()) return
        val p = siradaki.removeFirst(); val n = no; isleniyor = true
        ogrenen.execute {
            try { dene { if (n == no) gunlukIsle(p, n) } } finally { synchronized(kilit) { isleniyor = false } }
        }
    }
    private fun gunlukIsle(p: GunlukParca, n: Int) {
        val s = p.isle(model); if (n != no) return
        s.oylar?.let { arsiv.ekle(it); depo.oylarYaz(arsiv) }; if (s.ogrendi) depo.etiketciYaz(model)
        // Görüntü yoktur, eski uç sorulmaz: benzeri yaşanınca sorulur.
        if (s.uclar.isNotEmpty()) { havuz.oturumSonu(s.uclar, model.hafiza.filter { it.ileri == null }) { false }; havuzYaz() }
    }

    // ---- İleri eğitimin gösterileri ----

    /** Kayıtlarla hafızadaki gösteriler karşılaştırılacak: açılışta bir kez, sonra kayıt ya da etiketçiler değişince. */
    private var ileriTara = false
    /** Kullanılabilir an çıkmayan eğitimler bu açılışta yeniden okunmaz. Yalnız ogrenen iş parçacığında. */
    private val ileriBos = HashSet<String>()
    /** İleri eğitim eklendi, geri alındı ya da silindi. Kayıt dosyası değiştikten sonra çağrılır: gidenin gösterisi hemen çıkar, yeninki sırası gelince girer. */
    fun ileriDegisti(isi: Int, yer: Int) { val d = akislar ?: return; ileriTara = true; val duran = d.oturumlar('a', isi, yer).map(IleriGosterisi::no).toSet()
        if (!model.ileriKoy(emptyList()) { it.isi != isi || it.aci != yer || it.ileri in duran }) return
        val n = no; ogrenen.execute { dene { if (n == no) depo.etiketciYaz(model) } } }
    private fun ileriBak() { val d = akislar ?: return; val yerler = ileriYerleri(); val n = no; ileriTara = false; isleniyor = true
        ogrenen.execute { try { dene { if (n == no) ileriEsitle(d, yerler, n) } } finally { synchronized(kilit) { isleniyor = false } } } }
    /** Her açının en yeni eğitimi önce gelir, yer kalırsa eskileri. */
    private fun ileriEsitle(d: AkisDeposu, yerler: List<Pair<Int, Int>>, n: Int) {
        val sira = yerler.flatMap { y -> d.oturumlar('a', y.first, y.second).filter(IleriGosterisi::uygun).sortedByDescending { it.sira }.mapIndexed { i, o -> Triple(i, y, o) } }.sortedWith(compareBy({ it.first }, { -it.third.an }))
        fun anahtar(h: EtiketModeli.Hafiza) = Triple(h.isi, h.aci, h.ileri ?: -1L)
        val eldeki = model.hafiza.map(::anahtar).toHashSet(); val kalan = HashSet<Triple<Int, Int, Long>>(); val yeni = ArrayList<EtiketModeli.Hafiza>()
        for ((_, y, o) in sira) {
            if (kalan.size >= IleriGosterisi.EN_COK_OTURUM) break
            val k = Triple(y.first, y.second, IleriGosterisi.no(o)); val ad = "${y.first} ${y.second} ${o.kimlik}"
            if (k in eldeki) { kalan.add(k); continue }; if (k in kalan || ad in ileriBos) continue
            if (n != no) return; if (sicak()) { synchronized(kilit) { ileriTara = true }; return }
            val g = d.egitim(y.first, y.second)?.let { IleriGosterisi.kur(it, o, y.first, y.second) }.orEmpty()
            if (g.isEmpty()) ileriBos.add(ad) else { kalan.add(k); yeni += g }
        }
        val oldu = synchronized(kilit) { if (n != no) return
            // Bu arada silinen eğitim geri gelmesin.
            val duran = yerler.flatMap { (i, y) -> d.oturumlar('a', i, y).map { Triple(i, y, IleriGosterisi.no(it)) } }.toHashSet(); kalan.retainAll(duran)
            model.ileriKoy(yeni.filter { anahtar(it) in kalan }) { anahtar(it) in kalan } }
        if (oldu) depo.etiketciYaz(model)
    }

    private fun gunlukSil(isi: Int?, yer: Int?) {
        val gider = { p: GunlukParca -> (isi == null || p.isi == isi) && (yer == null || p.aci == yer) }
        if (parca?.let(gider) == true) parca = null
        siradaki.removeAll(gider)
        if (canli?.let { (isi == null || it.isi == isi) && (yer == null || it.aci == yer) } == true) { canli = null; ucAni = 0L }
    }

    /** Rastgele soruya yanıt: dağılmanın olağan sıklığı bundan çıkar. */
    fun rastgele(etiket: Int) { if (etiket != Etiket.ODAK && etiket != Etiket.DAGILMA) return; model.rastgeleYanit(etiket == Etiket.DAGILMA); val n = no; ogrenen.execute { if (n == no) depo.etiketciYaz(model) } }

    fun yukle() { val n = ++no; gunlukSil(null, null)
        ogrenen.execute { val m = depo.etiketci(); val h = depo.uclar(); val a = depo.oylar(); synchronized(kilit) { if (n == no) { model = m; havuz = h; arsiv = a; benzerler = h.uclar.filter { it.durum == UcHavuzu.Durum.KATILDI && it.kaynak != 0L }; ileriTara = true
            // Açılışta ölçüm beklenmez. Yedek yüklenirken dosyalar değişiyordur, sıradaki ölçümde bakılır.
            if (n == 1 && !sicak()) ileriBak() } } } }
    /** null: hepsi. İş ya da açı silindi. */
    fun cikar(isi: Int?, yer: Int?) { gunlukSil(isi, yer); ileriTara = true; val n = no; ogrenen.execute { dene { if (n == no) { model.sil(isi, yer); arsiv.sil(isi, yer); havuz.sil(isi, yer); depo.etiketciYaz(model); depo.oylarYaz(arsiv); havuzYaz() } } } }
    /** Her şey baştan. Dosyaları AgDeposu siler. */
    fun sil() { no++; gunlukSil(null, null); ileriTara = true; model = EtiketModeli(); arsiv = OyArsivi(); benzerler = emptyList(); ogrenen.execute { havuz = UcHavuzu() } }

    private fun <T> dene(f: () -> T): T? = try { f() } catch (e: Exception) { Log.e("Cinar", "etiketçi", e); null }

    private companion object { const val EN_COK_SIRA = 3
        /** Yaşanan ana bakma aralığı ve sonucun geçerli kaldığı süre, ms. */
        const val UC_ARASI = 60_000L; const val UC_TAZE = 10_000L }
}

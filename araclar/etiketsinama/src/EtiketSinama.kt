package etiket

import com.tarikbulbul.cinar.cekirdek.*
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlin.system.exitProcess

// Kesin sınama: yalnız mantık. Buradaki satırlar elle kurulmuş uç örneklerdir, davranışı temsil etmez; geçmesi başarı göstermez.

private var gecen = 0
private var dusen = 0
private fun sina(ad: String, f: () -> Boolean) {
    val s = try { f() } catch (e: Throwable) { e.printStackTrace(); false }
    if (s) gecen++ else dusen++
    println((if (s) "  geçti  " else "  DÜŞTÜ  ") + ad)
}

private const val DK = 300
private const val T0 = 1_798_452_000_000L
private val r = Random(4)
private fun g(k: Float) = (r.nextFloat() - 0.5f) * k

/** Okuyan ya da donmuş duran birinin satırı. i: satırın sırası. */
private fun satir(dagilma: Boolean, i: Int) = FloatArray(Akis.KANAL) { k ->
    when (k) {
        Akis.GX -> if (dagilma) 0.8f + g(0.05f) else (i % 14) * 0.15f - 1f + g(0.1f)
        Akis.GY -> if (dagilma) 0.5f + g(0.05f) else -0.3f + 0.1f * sin(i / 40f) + g(0.1f)
        Akis.BX, Akis.BY -> (if (dagilma) 0.9f else 0f) + g(0.1f)
        Akis.DISARI, Akis.TELEFON, Akis.YOK -> 0f
        else -> (if (dagilma && k >= Akis.BOYUN) 0.8f else 0f) + g(0.15f)
    }
}
/** Hiçbirine benzemeyen satır. */
private fun ucSatir() = FloatArray(Akis.KANAL) { if (it < Akis.DISARI) (if (r.nextBoolean()) 25f else -25f) else 0f }

/** 2 dakikalık dört yönerge bölümü, sonra 24 dakika doğal süre: her 8 dakikanın son ikisi dağılma. */
private class Kurgu(uc: Boolean = false, belirsiz: Boolean = false) {
    val akis = Akis(); val gercek = ArrayList<Boolean>(); val bloklar = ArrayList<YonergeBlok>()
    fun ekle(d: Boolean, n: Int, kopuk: Boolean = false) = repeat(n) { akis.ekle(satir(d, akis.n), kopuk && it == 0); gercek.add(d) }
    init {
        for (k in 0 until 6) { val d = k % 2 == 1; val b = akis.n; ekle(d, 2 * DK, true)
            bloklar.add(YonergeBlok(listOf(YonergeAdimi(Yonerge.HEPSI.first { it.dagilma == d }, 120_000L))).also { it.b = b; it.s = akis.n; it.gordu = YonergeBlok.Gordu.GORDU }) }
        for (k in 0 until 3) { ekle(false, 6 * DK, k == 0); ekle(true, 2 * DK) }
        // İki davranışın tam ortası: programın bilemeyeceği an.
        if (belirsiz) for (k in 0 until 6) { repeat(DK) { i -> val x = satir(false, akis.n); val y = satir(true, akis.n); akis.ekle(FloatArray(Akis.KANAL) { j -> (x[j] + y[j]) / 2 }, i == 0); gercek.add(false) }; ekle(k % 2 == 1, DK, true) }
        if (uc) { repeat(Akis.PENCERE) { akis.ekle(ucSatir(), it == 0); gercek.add(false) }; ekle(false, 2 * DK, true) }
    }
    fun zaman(i: Int) = T0 + i * Akis.ADIM
    fun oturum(m: EtiketModeli = EtiketModeli()) = EtiketOturumu(m, T0, 1, 1).also { it.yonergeler(bloklar); it.hesapla(akis, ::zaman, null) }
}
private fun oylar(vararg o: Pair<Int, Float>) = FloatArray(Etiketci.ADET) { j -> o.firstOrNull { it.first == j }?.second ?: Float.NaN }
private fun anlar(n: Int, bagli: (Int) -> Boolean = { it > 0 }) = List(n) { EtiketAni(it * EtiketOturumu.ADIM, T0 + it * 12_000L, FloatArray(AnIzi.BOY), null, bagli(it)) }

private fun etiketciler() {
    val duz = Akis().also { a -> repeat(Akis.PENCERE) { a.ekle(satir(true, it)) } }
    val iz = AnIzi.kur(duz.pencere(0), AnIzi.ortancalar(duz), emptyList())
    sina("iz: donuk bakışta en uzun durma pencerenin tamamı, bakış yolu kısa") { iz[AnIzi.DURMA_UZUN] > 0.95f && iz[AnIzi.BAKIS_YOLU] < 0.1f }
    val tel = Akis().also { a -> repeat(Akis.PENCERE) { a.ekle(satir(false, it).also { v -> v[Akis.TELEFON] = 1f; v[Akis.DISARI] = 0.9f }) } }
    AnIzi.kur(tel.pencere(0), AnIzi.ortancalar(tel), emptyList()).let { q -> sina("iz: telefon ve dışarı payı yerinde") { q[AnIzi.TELEFON_PAY] == 1f && q[AnIzi.DISARI_PAY] == 1f && q[AnIzi.YOK_PAY] == 0f } }
    val yok = Akis().also { a -> repeat(Akis.PENCERE) { a.ekle(FloatArray(Akis.KANAL) { k -> if (k < Akis.DISARI) Float.NaN else 0f }) } }
    val bos = AnIzi.kur(yok.pencere(0), FloatArray(Akis.KANAL), emptyList())
    val o = Olagan(List(8) { iz })
    sina("çekimser: göz ve beden görünmüyorsa hiçbiri dağılma ya da odak demez") { Etiketci.HEPSI.all { e -> e.oy(bos, o).let { it.isNaN() || it == Etiketci.CEKIMSER } } }
    sina("çekimser: kişinin kendi olağanında dağılma denmez") { Etiketci.HEPSI.all { e -> !(e.oy(iz, o) > 0f) } }
    val duyu = List(24) { FloatArray(Duyu.BOY) { Float.NaN }.also { v -> v[Duyu.NESNE] = 0.9f } }
    sina("çekimser: telefon görülünce yalnız telefon etiketçisi konuşur") { val q = AnIzi.kur(yok.pencere(0), FloatArray(Akis.KANAL), duyu); Etiketci.HEPSI.filter { it.oy(q, o) > 0f }.map { it.no } == listOf(Etiketci.TELEFON) }
}

private fun aile() {
    val p = EtiketciPaylari.kur(EtiketciPaylari.bosSayim())
    fun k(vararg o: Pair<Int, Float>) = p.topla(oylar(*o))
    val bir = k(Etiketci.DONUK to 1f); val iki = k(Etiketci.DONUK to 1f, Etiketci.KAPANMA to 1f); val ayri = k(Etiketci.DONUK to 1f, Etiketci.COKME to 1f)
    sina("aile: aynı ailenin ikinci oyu, başka ailenin oyundan az katar") { bir.kanit < iki.kanit && iki.kanit < ayri.kanit && iki.dagilma == 1 && ayri.dagilma == 2 }
    sina("aile: bütün göz etiketçileri bile sınırı aşamaz, telefon aşar") {
        k(Etiketci.DONUK to 1f, Etiketci.KACAN to 1f, Etiketci.KAPANMA to 1f).kanit <= EtiketciPaylari.AILE_SINIR && k(Etiketci.TELEFON to 3f).let { it.acik && it.kanit > EtiketciPaylari.AILE_SINIR } }
    val kotu = EtiketciPaylari.bosSayim(); repeat(60) { EtiketciPaylari.say(kotu, oylar(Etiketci.DONUK to 1f), 0f, 1f) }
    sina("güven: hep yanılan etiketçi susar, oyu ters çevrilmez") { EtiketciPaylari.kur(kotu).kanit(Etiketci.DONUK, 1f) == 0f }
}

private fun em() {
    val a = anlar(120)
    val capalar = List(6) { i -> val d = i % 2 == 0; EtiketModeli.CapaOyu(oylar(Etiketci.YAYMA to if (d) 1f else -1f, Etiketci.YONELIM to if (d) 1f else -1f), d, 0.4f) }
    val tek = EtiketModeli().ogren(List(120) { EtiketModeli.Girdi(oylar(Etiketci.YAYMA to 1f, Etiketci.YONELIM to 1f, Etiketci.DONUK to 1f), 0f, true) }, a, capalar)
    sina("EM bekçisi: her ana dağılma diyen sonuç kullanılmaz, çapaya dönülür") { !tek.em && tek.p.all { it.isFinite() } }
    val karma = List(120) { i -> val d = i % 40 >= 30; EtiketModeli.Girdi(oylar(Etiketci.YAYMA to if (d) 1f else -1f, Etiketci.YONELIM to if (d) 1f else -1f), 0f, true) }
    val s = EtiketModeli().ogren(karma, a, capalar)
    sina("EM: uyuşan iki aile ayrılır, sonuç kullanılır") { s.em && s.p[35] > 0.6f && s.p[15] < 0.1f }
    sina("zincir: kopuk komşudan bilgi geçmez") {
        val e = FloatArray(4).also { it[0] = 5f }
        val bagli = EtiketZinciri(anlar(4), 0.25f).yumusat(e); val kopuk = EtiketZinciri(anlar(4) { it != 0 && it != 1 }, 0.25f).yumusat(e)
        bagli[1] > 0.5f && abs(kopuk[1] - 0.25f) < 0.01f }
}

private fun bolum() {
    val y = listOf(EtiketCapasi(10 * 60, 10 * 60 + Akis.PENCERE, true, EtiketCapasi.Tur.SECILI))
    fun yay(a: List<EtiketAni>, degisim: Int = -1) = EtiketBolumu.yay(a, a.map { it.iz }, BooleanArray(a.size) { it == degisim }, y)
    val duz = yay(anlar(30))
    sina("bölüm: yanıt iki yana yayılır, uzaklaştıkça söner ve biter") { duz[11] > duz[12] && duz[12] > duz[13] && duz[9] > duz[8] && duz[8] > 0f && duz[29] == 0f && duz[0] == 0f }
    sina("bölüm: kopuklukta ve yönerge sınırında durur") { yay(anlar(30) { it > 0 && it != 13 && it != 9 }).let { it[12] > 0f && it[13] == 0f && it[14] == 0f && it[9] > 0f && it[8] == 0f } }
    sina("bölüm: davranış değişince durur") { yay(anlar(30), 12).let { it[11] > 0f && it[12] == 0f && it[8] > 0f } }
    val k = Kurgu(); val d = k.oturum().durum!!; val dg = EtiketBolumu.degisimler(d.anlar, d.anlar.map { it.iz }.let { l -> IzOlcegi(l).let { o -> l.map(o::uygula) } })
    sina("bölüm: elle konan geçişlerin yanında değişim bulunur, azdır") { val bas = 6 * 2 * DK + 6 * DK; dg.indices.any { dg[it] && abs(d.anlar[it].b - bas) <= 180 } && dg.count { it } <= 12 }
}

private fun oturum() {
    val k = Kurgu(true); val m = EtiketModeli(); val o = k.oturum(m)
    Kurgu().let { u -> while (u.akis.n < Serbest.EN_COK) { u.ekle(false, 5 * DK); u.ekle(true, 2 * DK) }; val t0 = System.nanoTime(); val d = u.oturum().durum!!; println("  üç saatlik oturum: ${d.anlar.size} an, ${(System.nanoTime() - t0) / 1_000_000} ms (bu makinede)") }
    val d = o.durum!!
    val b = d.etiketler.filter { it.kaynaklar and YumusakEtiket.YONERGE == 0 }
    sina("oturum: Duyu'suz çalışır; yönergesiz sürenin tamamı etiketlidir ya da havuzdadır") { b.size + o.uclar().size == d.anlar.size && b.all { it.p in 0f..1f && it.agirlik in EtiketOturumu.EN_AZ_AGIRLIK..1f } }
    sina("oturum: çok ayrı iki davranış doğru yöne düşer") { b.filter { e -> (e.b until e.s).all { k.gercek[it] == k.gercek[e.b] } }.let { l -> l.count { (it.p > 0.5f) == k.gercek[it.b] } > l.size * 0.85f } }
    sina("oturum: hiçbirine benzemeyen an uçlarda, etiketlerde değil") { val z = k.zaman(k.gercek.size - 2 * DK - Akis.PENCERE); o.uclar().any { it.z == z } && b.none { k.zaman(it.b) == z } }
    sina("kapı: denetim yokken öğrenciye etiket verilmez") { !o.kullanilabilir && o.ogrenciye(false).isEmpty() }
    sina("soru: her anından emin olunan oturumda öğretici soru aranmaz") { o.sorulacak(4).isEmpty() }
    val kb = Kurgu(belirsiz = true); val sor = kb.oturum().sorulacak(4)
    sina("soru: belirsiz anlar varsa sorulur; birbirinden uzak, yönergesiz anlar") { sor.isNotEmpty() && sor.all { x -> kb.bloklar.none { it.b < x + Akis.PENCERE && it.s > x } } && sor.sorted().zipWithNext().all { (x, y) -> y - x >= DK } }
    val x = b.first { e -> (e.b until e.s).all { k.gercek[it] } }.b; o.yanit(x, Etiket.DAGILMA, EtiketCapasi.Tur.SECILI); o.hesapla(k.akis, k::zaman, null)
    sina("yanıt: söylenen an kullanıcınındır, yeniden sorulmaz") { o.durum!!.etiketler.any { it.b == x && it.p > 0.9f && it.agirlik == 1f && "yanıt" in it.adlar() } && x !in o.sorulacak(20) }
    sina("yanıt: seçilmiş soru dağılmanın sıklığını değiştirmez, rastgele soru değiştirir") { val e = m.oncelik; o.yanit(x, Etiket.DAGILMA, EtiketCapasi.Tur.SECILI); val a = m.oncelik == e; EtiketModeli().let { q -> q.rastgeleYanit(true); a && q.oncelik > e } }
    val n = o.denetimSec()
    sina("denetim: emin olunan an seçilir, tahmin yanıttan önce yazılır") { n != null && run { val p = o.durum!!.p[o.durum!!.yeri(n)!!]; o.yanit(n, if (p > 0.5f) Etiket.DAGILMA else Etiket.ODAK, EtiketCapasi.Tur.DENETIM); m.denetim.notlar.size == 1 && m.denetim.notlar[0].dogru == 1f } }
    repeat(8) { m.denetim.ekle(it.toLong(), it % 2 == 0, if (it % 2 == 0) Etiket.DAGILMA else Etiket.ODAK) }; val az = o.kullanilabilir
    repeat(4) { m.denetim.ekle(9L + it, it % 2 == 0, if (it % 2 == 0) Etiket.DAGILMA else Etiket.ODAK) }
    sina("kapı: iki sınıf da yeterince denetlenince açılır, sınama gününde kapalı kalır") { !az && o.kullanilabilir && o.ogrenciye(false).isNotEmpty() && o.ogrenciye(true).isEmpty() }
    repeat(8) { m.denetim.ekle(20L + it, true, Etiket.ODAK) }
    sina("kapı: dağılma etiketi yalanlanınca kapanır") { !o.kullanilabilir }
    o.kapat(); val h = m.hafiza.size; o.kapat()
    sina("oturum sonu: onaylı anlar bir kez saklanır") { h > 0 && m.hafiza.size == h && m.yonergeSayisi.isNotEmpty() }
    val oku = EtiketModeli.oku(m.yaz())
    sina("yaz/oku: model aynı döner") { oku != null && oku.yaz().contentEquals(m.yaz()) && oku.hafiza.size == h && oku.oncelik == m.oncelik && oku.sayim.contentDeepEquals(m.sayim) }
    sina("yaz/oku: bozuk dosya null") { EtiketModeli.oku(m.yaz().also { it[40] = (it[40] + 1).toByte() }) == null && UcHavuzu.oku(ByteArray(3)) == null }
    sina("ikinci oturum: eski onaylar yeni oturumda da çalışır, yönergesiz") { val y = EtiketOturumu(oku!!, T0 + 1, 1, 1); y.hesapla(k.akis, k::zaman, null); val e = y.durum!!; val saf = e.anlar.indices.filter { i -> (e.anlar[i].b until e.anlar[i].s).all { k.gercek[it] == k.gercek[e.anlar[i].b] } }
        saf.count { (e.p[it] > 0.5f) == k.gercek[e.anlar[it].b] } > saf.size * 0.85f }
    sina("isabet: denetimde yalanlanan sınıfın olasılığı, görülen isabeti aşmaz; isabet yarıdan azsa belirsizde kalır") { m.denetim.guven(true).let { g -> g < 0.6f && o.also { it.hesapla(k.akis, k::zaman, null) }.durum!!.etiketler.filter { it.kaynaklar and (YumusakEtiket.YANIT or YumusakEtiket.YONERGE) == 0 }.all { it.p <= maxOf(0.5f, g) + 1e-5f } } }
    sina("eksik davranış: yapılmamış yönerge önce, tablet yönergesi defterde istenmez") { val l = m.eksikDavranis(setOf("Defter"), 30); l.first().no !in m.yonergeSayisi && l.none { it.alan == "Tablet" } && l.last().no in m.yonergeSayisi }
    m.sil(null, 1); sina("silme: açının onayları gider") { m.hafiza.isEmpty() }
}

private fun aralik() {
    val s = Serbest(T0); val n = Float.NaN
    repeat(1_200) { s.satir(T0 + it * Akis.ADIM, satir(false, it), it == 0, n, n, n, n, n, n) }
    s.bloklar.add(YonergeBlok(listOf(YonergeAdimi(Yonerge.HEPSI.first { it.dagilma }, 60_000L))).also { it.b = 300; it.s = 600 })
    sina("yanıt aralığı: yönerge bölümüne taşmaz, uzağında bir dakikadır") { s.yanitAraligi(640) == 640 - 40 to 640 + Akis.PENCERE && s.yanitAraligi(1_000).let { (x, y) -> y - x == 300 } }
}

private fun gunluk() {
    // Yönergesiz bir saatten az ölçüm: her 8 dakikanın son ikisi dağılma. Soru, sorulduğu pencerenin son satırındadır.
    val akis = Akis(); val gercek = ArrayList<Boolean>(); repeat(5) { repeat(6 * DK) { akis.ekle(satir(false, akis.n)); gercek.add(false) }; repeat(2 * DK) { akis.ekle(satir(true, akis.n)); gercek.add(true) } }
    fun z(i: Int) = T0 + i * Akis.ADIM
    val sorular = (0 until 5).flatMap { k -> listOf(k * 8 * DK + 3 * DK, k * 8 * DK + 7 * DK) }
    fun kur(m: EtiketModeli, rastgele: Boolean, l: List<Int> = sorular): GunlukParca.Sonuc { val p = GunlukParca(T0, 1, 1); for (i in 0 until akis.n) p.satir(z(i), akis.pencere(i, 1), false)
        for (i in l) p.yanit(z(i), if (gercek[i]) Etiket.DAGILMA else Etiket.ODAK, rastgele); return p.isle(m) }
    val m = EtiketModeli(); val s = kur(m, false)
    sina("günlük: her yanıt örnek belleğine ve etiketçilerin güvenine girer") { s.ogrendi && m.hafiza.size == 10 && m.hafiza.count { it.dagilma } == 5 && m.hafiza.all { it.dogal } && m.dogalYanit == 10 && m.sayim.any { e -> e.any { c -> c.sum() > 1f } } }
    sina("günlük: seçilmiş sorunun yanıtı denetim sayılmaz") { m.denetim.notlar.isEmpty() && m.oncelik == EtiketModeli().oncelik }
    kur(m, true).let { sina("günlük: rastgele yanıt, programın emin olduğu anı denetler; sıklığı ikinci kez saymaz") { m.denetim.notlar.isNotEmpty() && m.denetim.notlar.all { it.dogru == 1f } && m.oncelik == EtiketModeli().oncelik } }
    sina("günlük: yanıtsız ölçüm öğretmez ama etiketlenir") { val q = EtiketModeli(); val x = kur(q, true, emptyList()); !x.ogrendi && q.hafiza.isEmpty() && x.oylar!!.let { it.gunluk && it.anlar.size > 150 && it.anlar.all { a -> a.iz != null } } }
    sina("günlük: kopukluğun ardındaki ve kaydı olmayan anın yanıtı alınmaz") { val p = GunlukParca(T0, 1, 1); repeat(300) { p.satir(z(it), akis.pencere(it, 1), false) }; repeat(60) { p.satir(z(it + 1_000), akis.pencere(it, 1), false) }
        p.yanit(z(1_059), Etiket.DAGILMA, false); p.yanit(z(700), Etiket.DAGILMA, false); val q = EtiketModeli(); !p.isle(q).ogrendi && q.hafiza.isEmpty() }

    // Arşiv: öğrencinin bir üyesine giden etiketler.
    val a = OyArsivi().also { it.ekle(s.oylar!!) }
    fun yanit(l: List<Int>) = l.map { OyArsivi.Yanit(z(it), gercek[it]) }
    val uye = sorular.take(8)
    fun iz(l: List<OyArsivi.Etiketi>) = l.map { Triple(it.z, it.p, it.agirlik) }
    val e = a.yumusak(yanit(uye), m.denetim, 0.25f, m.hafiza)
    sina("arşiv: üyenin görmediği yanıt, hafızada ve denetimde dursa da etiketleri değiştirmez") {
        val q = EtiketModeli(); q.hafizaEkle(m.hafiza.map { h -> val gizli = uye.none { kotlin.math.abs(z(it) - h.z - 24_000) < 12_000 }; EtiketModeli.Hafiza(h.z, h.isi, h.aci, h.olay, if (gizli) !h.dagilma else h.dagilma, true, h.iz, h.gomu) })
        val d = EtiketDenetimi(); for (n in m.denetim.notlar) d.ekle(n.z, n.dagilma, if (uye.none { kotlin.math.abs(z(it) - n.z) <= 24_000 }) Etiket.KISMEN else if (n.dagilma) Etiket.DAGILMA else Etiket.ODAK)
        q.hafiza.map { it.dagilma } != m.hafiza.map { it.dagilma } && iz(a.yumusak(yanit(uye), d, 0.25f, q.hafiza)) == iz(e) }
    sina("arşiv: benzerlik de konuşur, saf anların etiketi doğru yönde ve yalnız kurallardan güçlüdür") {
        val izsiz = OyArsivi().also { it.ekle(OyArsivi.Oturum(T0, 1, 1, s.oylar!!.anlar.map { x -> OyArsivi.An(x.z, x.bagli, x.oylar) })) }.yumusak(yanit(uye), m.denetim, 0.25f)
        fun saf(l: List<OyArsivi.Etiketi>) = l.filter { t -> val b = ((t.z - T0) / Akis.ADIM).toInt(); (b until b + Akis.PENCERE).all { gercek[it] == gercek[b] } }
        fun guc(l: List<OyArsivi.Etiketi>) = saf(l).sumOf { t -> val g = gercek[((t.z - T0) / Akis.ADIM).toInt()]; (if ((t.p > 0.5f) == g) t.agirlik else -t.agirlik).toDouble() } / saf(l).size
        println("    güç: kurallar ${guc(izsiz)}, benzerlikle ${guc(e)}"); saf(e).count { t -> (t.p > 0.5f) == gercek[((t.z - T0) / Akis.ADIM).toInt()] } > saf(e).size * 0.9 && guc(e) > guc(izsiz) }
    sina("arşiv: yanıtlanan an etiketlenmez") { e.none { t -> uye.any { kotlin.math.abs(z(it) - t.z - 24_000) < 12_000 } } }
    val oku = OyArsivi.oku(a.yaz())!!
    sina("arşiv: yaz/oku aynı döner, izsiz yazılan yedekte oylar kalır") { oku.yaz().contentEquals(a.yaz()) && OyArsivi.oku(a.yaz(izli = false))!!.oturumlar[0].let { it.gunluk && it.anlar.size == s.oylar!!.anlar.size && it.anlar.all { x -> x.iz == null } } }
    sina("arşiv: 1. sürüm okunur") { val o = s.oylar!!; val v1 = IzDosyasi.yaz(0x4f59_4c31, 1) { c -> c.writeInt(Etiketci.ADET); c.writeInt(1); c.writeLong(o.basi); c.writeInt(1); c.writeInt(1); c.writeInt(2); repeat(2) { c.writeLong(o.anlar[it].z); c.writeBoolean(true); repeat(Etiketci.ADET) { c.writeByte(10) } } }
        OyArsivi.oku(v1)!!.oturumlar.single().let { !it.gunluk && it.anlar.size == 2 && it.anlar.all { x -> x.oylar.all { v -> v == 1f } && x.iz == null } } }
    sina("arşiv: günlük kayıt serbest eğitimi çıkarmaz, izler sınırlıdır") { val q = OyArsivi(); val o = s.oylar!!; q.ekle(OyArsivi.Oturum(1, 1, 1, o.anlar)); for (i in 2..100) q.ekle(OyArsivi.Oturum(i.toLong(), 1, 1, o.anlar, true))
        q.oturumlar.any { it.basi == 1L } && q.oturumlar.count { it.gunluk } == OyArsivi.EN_COK && q.oturumlar.sumOf { x -> x.anlar.count { it.iz != null } } in 3_000..OyArsivi.EN_COK_IZ && q.oturumlar.last().anlar[0].iz != null }
}

/** Ağların etiketçi olarak oyu, sorulan anlar, uzun yanıt ve denetimden önceki pay. */
private fun aglar() {
    val y = FloatArray(17) { Float.NaN }.also { it[6] = 1f; it[2] = -1f; it[5] = 0.1f; it[8] = 0.3f; it[9] = 0.3f; it[10] = 0.3f; it[15] = 2f }
    val g = AgGorusu(); for (i in 0 until 24) g.ekle(T0 + i * 1_000L, y); for (i in 24 until 48) g.ekle(T0 + i * 1_000L, y.copyOf().also { it[9] = 0f })
    sina("ağlar: üç ağ oy verir, kararsızı çekimserdir; öğrenci oy vermez") { val o = oylar(); val w = g.pencere(T0, T0 + 24_000)!!; AgGorusu.oyla(w, o); o[Etiketci.AG] == 1f && o[Etiketci.AG + 1] == -1f && o[Etiketci.AG + 2] == 0f && o.count { !it.isNaN() } == 3 && w[AgGorusu.OGRENCI] == 2f }
    sina("ağlar: davranışa yabancı kalan ağın oyu yok, görüşsüz sürede hiçbirinin yok") { g.pencere(T0 + 24_000, T0 + 48_000)!![1].isNaN() && g.pencere(T0 + 100_000, T0 + 124_000) == null }
    val pay = EtiketciPaylari.kur(EtiketciPaylari.bosSayim())
    sina("ağlar: üçü birlikte tek ailedir, tek başına kararı veremez") { pay.topla(oylar(Etiketci.AG to 1f, Etiketci.AG + 1 to 1f, Etiketci.AG + 2 to 1f)).let { it.dagilma == 1 && it.kanit <= EtiketciPaylari.AILE_SINIR } }

    // Yönergesiz kırk dakika: bir ağ hep doğru, öteki hep ters söyler.
    val akis = Akis(); val gercek = ArrayList<Boolean>(); repeat(5) { repeat(6 * DK) { akis.ekle(satir(false, akis.n)); gercek.add(false) }; repeat(2 * DK) { akis.ekle(satir(true, akis.n)); gercek.add(true) } }
    fun z(i: Int) = T0 + i * Akis.ADIM
    fun gorus(ogr: (Int) -> Float = { Float.NaN }) = AgGorusu().also { a -> for (i in 0 until akis.n step 5) { val l = if (gercek[i]) 1.5f else -1.5f; a.ekle(z(i), y.copyOf().also { it[6] = l; it[2] = -l; it[5] = Float.NaN; it[15] = ogr(i) }) } }
    val sorular = (0 until 5).flatMap { k -> listOf(k * 8 * DK + 3 * DK, k * 8 * DK + 7 * DK) }.map { it - Akis.PENCERE + 1 }
    fun kos(m: EtiketModeli, ag: AgGorusu?, l: List<Int> = sorular) = EtiketOturumu(m, T0, 1, 1).also { o -> for (b in l) o.yanit(b, if (gercek[b]) Etiket.DAGILMA else Etiket.ODAK, EtiketCapasi.Tur.SECILI); o.hesapla(akis, ::z, null, ag) }
    val m = EtiketModeli(); val o = kos(m, gorus()); o.kapat()
    println("    güven: doğru ağ ${m.guven(Etiketci.AG)}, yanılan ağ ${m.guven(Etiketci.AG + 1)}, başta ${EtiketModeli().guven(Etiketci.AG)}")
    sina("ağlar: yanıtlar doğru ağın güvenini yükseltir, yanılanınkini düşürür") { m.guven(Etiketci.AG) > EtiketModeli().guven(Etiketci.AG) + 0.05f && m.guven(Etiketci.AG + 1) < EtiketModeli().guven(Etiketci.AG + 1) - 0.05f }
    sina("ağlar: denetimin tahmini ağların oyu olmadan çıkar") { o.durum!!.saf.contentEquals(kos(EtiketModeli(), null).durum!!.p) && !o.durum!!.saf.contentEquals(o.durum!!.p) }
    val d = o.durum!!; val emin = d.anlar.indices.filter { i -> (d.anlar[i].b until d.anlar[i].s).all { !gercek[it] } && d.p[i] < 0.1f }[20]; val yer = d.anlar[emin].b
    sina("soru: öğrencinin etiketle ayrı düştüğü an, emin olunsa da sorulur") { val q = kos(EtiketModeli(), gorus { i -> if (i in yer until yer + Akis.PENCERE) 3f else -3f }); q.durum!!.p[emin] < 0.5f && q.sorulacak(20).any { abs(it - yer) <= Akis.PENCERE } && kos(EtiketModeli(), gorus()).sorulacak(20).none { abs(it - yer) <= Akis.PENCERE } }

    val a = OyArsivi().also { it.ekle(o.oylar(true)!!) }; val izsiz = OyArsivi().also { q -> q.ekle(OyArsivi.Oturum(T0, 1, 1, o.oylar(true)!!.anlar.map { OyArsivi.An(it.z, it.bagli, AgGorusu.agsiz(it.oylar), it.iz, it.gomu) }, true)) }
    fun yan(l: List<Int>) = l.map { OyArsivi.Yanit(z(it + Akis.PENCERE - 1), gercek[it]) }
    val not = EtiketDenetimi().also { q -> repeat(5) { for (b in sorular) q.ekle(z(b + Akis.PENCERE - 1), gercek[b], if (gercek[b]) Etiket.DAGILMA else Etiket.ODAK) } }
    fun iz(q: OyArsivi, gizli: Long) = q.yumusak(yan(sorular), not, 0.25f, m.hafiza, gizli).map { Triple(it.z, it.p, it.agirlik) }
    sina("arşiv: üyeden saklanan yanıttan sonra ağlar susar, önce konuşur") { val orta = z(akis.n / 2); val ortak = OyArsivi().also { q -> q.ekle(OyArsivi.Oturum(T0, 1, 1, o.oylar(true)!!.anlar.map { OyArsivi.An(it.z, it.bagli, if (it.z + 24_000 < orta) it.oylar else AgGorusu.agsiz(it.oylar), it.iz, it.gomu) }, true)) }
        iz(a, T0) == iz(izsiz, Long.MAX_VALUE) && iz(a, Long.MAX_VALUE) != iz(izsiz, Long.MAX_VALUE) && iz(a, orta) == iz(ortak, Long.MAX_VALUE) }
    sina("arşiv: 2. sürüm okunur, ağların oyu bilinmez") { val v = IzDosyasi.yaz(0x4f59_4c31, 2) { c -> c.writeInt(Etiketci.AG); c.writeInt(1); c.writeLong(T0); c.writeInt(1); c.writeInt(1); c.writeBoolean(true); c.writeInt(1); c.writeLong(T0); c.writeBoolean(true); repeat(Etiketci.AG) { c.writeByte(10) }; c.writeInt(0); c.writeInt(0) }
        OyArsivi.oku(v)!!.oturumlar.single().anlar.single().oylar.let { q -> q.size == Etiketci.ADET && q.take(Etiketci.AG).all { it == 1f } && !AgGorusu.konusur(q) } }
    sina("model: 1. sürüm okunur, ağlar başlangıç inancında") { val v = IzDosyasi.yaz(0x4554_4b31, 1) { c -> c.writeInt(Etiketci.AG); repeat(Etiketci.AG * 6) { c.writeFloat(2f) }; repeat(6) { c.writeInt(it) }; repeat(3) { c.writeInt(0) } }
        EtiketModeli.oku(v)!!.let { it.sayim[3][1][2] == 2f && it.dogalYanit == 5 && it.guven(Etiketci.AG) == EtiketModeli().guven(Etiketci.AG) } }

    // Ne zamandır.
    fun uzun(sure: Long): EtiketModeli { val q = EtiketModeli(); val p = GunlukParca(T0, 1, 1); for (i in 0 until akis.n) p.satir(z(i), akis.pencere(i, 1), i == 2 * DK); val s = 5 * DK; p.yanit(z(s), Etiket.ODAK, false); p.uzat(z(s), sure); p.isle(q); return q }
    fun top(q: EtiketModeli) = q.sayim[Etiketci.YONELIM][0].sum()
    sina("ne zamandır: yanıt geriye uzar, kopuklukta durur, yine tek yanıt sayılır") { val k = uzun(0); val u = uzun(120_000); val c = uzun(900_000); u.hafiza.size > k.hafiza.size && u.hafiza.map { it.olay }.distinct().size == 1 && u.dogalYanit == 1 && c.hafiza.all { it.z >= z(2 * DK) } && abs(top(u) - top(k)) < 0.01f }
    sina("ne zamandır: önceki yanıtta durur") { val q = kos(EtiketModeli(), null, listOf(DK)); q.yanit(4 * DK, Etiket.ODAK, EtiketCapasi.Tur.SECILI, 0); q.hesapla(akis, ::z, null); q.durum!!.capaAnlari.map { it.olay }.distinct().size == 2 && q.durum!!.capaAnlari.filter { it.olay != T0 + DK }.all { it.z >= z(DK + Akis.PENCERE) } }

    fun pay(vararg n: Pair<Boolean, Boolean>) = EtiketDenetimi().also { q -> n.forEachIndexed { i, (dag, dogru) -> q.ekle(i.toLong(), dag, if (dag == dogru) Etiket.DAGILMA else Etiket.ODAK) } }.pay(0.25f)
    sina("erken etiket: denetim yetene dek yarım, yalanlanınca yok, yetince tam") { pay() == EtiketDenetimi.ERKEN && pay(true to false, true to false) == EtiketDenetimi.ERKEN && pay(true to false, true to false, true to true) == 0f && pay(*Array(12) { (it % 2 == 0) to true }) == 1f }
    sina("denetim: eksik sınıf öne alınır") { val q = EtiketModeli(); val k = Kurgu(); val e = k.oturum(q); repeat(3) { q.denetim.ekle(it.toLong(), false, Etiket.ODAK) }; (0 until 8).all { val n = e.denetimSec()!!; e.durum!!.saf[e.durum!!.yeri(n)!!] > 0.5f } }
}

private fun derin() {
    sina("derin küme: kapalı başlar, az karşılaştırmayla açılmaz") { EtiketModeli().let { m -> repeat(EtiketModeli.DERIN_YANIT - 1) { m.golgeYaz(true, false) }; val a = m.derinAcik; m.golgeYaz(true, false); !a && m.derinAcik && !EtiketModeli().derinDenenir } }
    fun gomu(d: Boolean) = AnIzi.gomu(listOf(FloatArray(Duyu.GOMU) { (if ((it % 2 == 0) == d) 0.3f else 0f) + g(0.2f) }))!!
    sina("derin küme: çökmez; konuştuğu her anda doğru, tanığı az kümede susar") { val s = List(80) { gomu(it % 4 == 0) }; val o = List(16) { OnayliAn(FloatArray(AnIzi.BOY), gomu(it % 2 == 0), it, it % 2 == 0, 1f) }
        val p = DerinKume.kur(s, o, 0.25f)!!; val soyleyen = p.indices.filter { !p[it].isNaN() }; soyleyen.size > 25 && soyleyen.all { (p[it] > 0.5f) == (it % 4 == 0) } && soyleyen.map { it % 4 == 0 }.distinct().size == 2 }
}

private fun havuz() {
    fun iz(yer: Int, oyna: Float = 0.05f) = FloatArray(AnIzi.BOY) { k -> if (k < AnIzi.DUYU) (if (k % 7 == yer % 7) 2f + yer else 0f) + g(oyna) else Float.NaN }
    fun uc(z: Long, yer: Int, aci: Int = 1) = UcHavuzu.Uc(z * 60_000L, 1, aci, 1L, iz(yer), null)
    val onayli = List(24) { EtiketModeli.Hafiza(it.toLong(), 1, 1, it.toLong(), it % 2 == 0, false, iz(if (it % 2 == 0) 1 else 2), null) }
    val h = UcHavuzu(); val yeni = listOf(uc(1, 1), uc(2, 3), uc(3, 4), uc(20, 4), uc(40, 4))
    val s = h.oturumSonu(yeni, onayli)
    sina("havuz: hiçbir uç kaybolmaz") { h.uclar.size == yeni.size && s.katilan.size + s.bekleyen.size == yeni.size }
    sina("havuz: gruba yakın olan düşük ağırlıkla katılır") { s.katilan == listOf(yeni[0]) && yeni[0].dagilma == true && yeni[0].agirlik == UcHavuzu.KATILAN_AGIRLIK }
    sina("havuz: hiçbirine oturmayan zorla katılmaz, bekler") { yeni[1].durum == UcHavuzu.Durum.BEKLIYOR && yeni[1].dagilma == null && yeni[1].agirlik == 0f }
    sina("havuz: yineleyen uçların tek temsilcisi sorulur") { s.sorulacak.size == 1 && s.sorulacak[0] in yeni.drop(2) }
    sina("havuz: görüntüsü kalmayan an sorulmaz") { h.oturumSonu(emptyList(), onayli) { false }.sorulacak.isEmpty() }
    val ek = h.yanitla(s.sorulacak[0], Etiket.DAGILMA)
    sina("havuz: yanıt kümeyi adlandırır, yalnız sorulan an onaylıdır") { ek.size == 1 && ek[0].dagilma && yeni.drop(2).count { it.durum == UcHavuzu.Durum.ONAYLI } == 1 && yeni.drop(2).count { it.durum == UcHavuzu.Durum.KATILDI } == 2 && yeni[1].durum == UcHavuzu.Durum.BEKLIYOR }
    sina("havuz: yanıta benzeyen, hangi yanıttan geldiğini taşır; yakınlıktan katılan taşımaz") { val q = UcHavuzu.oku(h.yaz())!!.uclar; q.filter { it.kaynak != 0L }.let { l -> l.size == 3 && l.all { it.kaynak == s.sorulacak[0].z } } && q.first { it.z == yeni[0].z }.kaynak == 0L }
    sina("havuz: yaz/oku aynı döner") { UcHavuzu.oku(h.yaz())!!.let { it.yaz().contentEquals(h.yaz()) && it.uclar.size == h.uclar.size } }
    val dolu = UcHavuzu(); val tek = uc(9_999, 6)
    dolu.oturumSonu(List(UcHavuzu.EN_COK + 30) { uc(it.toLong(), it % 5) } + tek, onayli)
    sina("havuz: dolunca benzeri olan çıkar, tek olan kalır, sayılar korunur") { dolu.uclar.size == UcHavuzu.EN_COK && tek in dolu.uclar && dolu.uclar.sumOf { it.kez } == UcHavuzu.EN_COK + 31 }
    h.uclar.add(uc(77, 5, aci = 2)); h.sil(null, 2); val a = h.uclar.size == yeni.size; h.sil(1, null)
    sina("havuz: açı ve iş silinince uçları gider") { a && h.uclar.isEmpty() }
}

fun main() {
    val t0 = System.nanoTime()
    etiketciler(); aile(); em(); bolum(); oturum(); aralik(); gunluk(); aglar(); derin(); havuz()
    println("$gecen geçti, $dusen düştü, %.1f sn".format((System.nanoTime() - t0) / 1e9))
    exitProcess(if (dusen == 0) 0 else 1)
}

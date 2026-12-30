package sinama

import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.HeceKurucu
import com.tarikbulbul.cinar.cekirdek.Seyir
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.util.IdentityHashMap

// Düzeltilmiş kodla derlenince kullanılan karşılıklar ve yalnız yeni kodda sınanabilenler.
fun ucuncu(k: Pair<Int, Int>) = Triple(k.first, k.second, 1_798_500_000_000L)
fun ileriDizileri(a: Akis, i: Int, y: Int): List<Dizi> = SeyirEgitimi.ileriDizileri(a, null)

/** Kapının iki modele verdiği puan, yüzde. */
fun kapiPuani(onceki: SeyirModeli, c: SeyirEgitimi.Cevap, veri: List<Dizi>): Pair<Float, Float> = c.kapi!!.let { it.eski * 100 to it.yeni * 100 }

fun egitAnda(l: List<Dizi>, onceki: SeyirModeli?, a: SeyirEgitimi.Ayar, simdi: Long) = SeyirEgitimi.egit(l, null, onceki, onModel, a, simdi)
fun canliYaz(l: List<Dizi>, m: SeyirModeli) = l.map { Dizi(it.z, it.grup, it.y, it.agirlik, it.kaynak, it.x, m.karar(it.x)!!.l) }
fun baskaDizi(d: Dizi, x: List<FloatArray>) = Dizi(d.z, d.grup, d.y, d.agirlik, d.kaynak, x, d.canli)

/** Sorularla bölünmüş, dağılması kısa ve adlandırılmış bir kayıt: gerçekteki gibi kopuk. */
private fun kopukKayit(tohum: Int): Akis { val a = YapayKisi(tohum, 0.4f).ileri(tohum, 23 + tohum % 5, 3 + tohum % 6); val r = kotlin.random.Random(tohum)
    for (k in 1..6) a.kopuk.set(r.nextInt(a.n)); for (k in 0 until 8) { val b = r.nextInt(a.n - Akis.PENCERE); val kotuda = a.araliklar.any { it.dagilma && !it.etiketli && b + 60 in it.b until it.s }; val d = r.nextBoolean()
        a.araliklar.add(Akis.Aralik(b, b + Akis.PENCERE, kotuda && d, if (d) Ad.DAGILMA else Ad.ADSIZ, true)) }
    return a }

private fun heceler(l: List<Dizi>) = IdentityHashMap<FloatArray, Boolean>().also { m -> for (d in l) for (h in d.x) m[h] = true }

fun hata1Yeni() {
    sina("eğitim ve sınama arasında ortak hece: 0 (30 kopuk kayıt, 3 üye)") {
        var ortak = 0; var sinanan = 0
        for (t in 1..30) { val l = SeyirEgitimi.ileriDizileri(kopukKayit(t), null); val b = SeyirEgitimi.bolumle(l, emptyMap())
            for (u in 0 until SeyirEgitimi.BOLUM) { val e = heceler(l.filter { b[it.grup] != u }); val s = heceler(l.filter { b[it.grup] == u }); sinanan += s.size; ortak += s.keys.count { it in e } } }
        println("         sınamadaki hece: $sinanan, eğitimle ortak: $ortak"); ortak == 0 && sinanan > 0 }
    sina("her üyenin eğitiminde iki sınıf var, üyeler birlikte bütün saati kapsıyor") {
        val a = YapayKisi(1, 0.4f).ileri(1); val l = SeyirEgitimi.ileriDizileri(a, null); val b = SeyirEgitimi.bolumle(l, emptyMap()); val hepsi = HeceKurucu.akistan(a).size
        val gorulen = (0 until SeyirEgitimi.BOLUM).map { u -> l.filter { b[it.grup] != u } }
        for ((u, q) in gorulen.withIndex()) println("         üye $u: ${heceler(q.filter { it.y < 0.5f }).size} odak, ${heceler(q.filter { it.y > 0.5f }).size} dağılma hecesi")
        val birlik = heceler(gorulen.flatten()).size; println("         kayıtta $hepsi hece, üyelerin birlikte gördüğü $birlik")
        gorulen.all { q -> q.any { it.y < 0.5f } && q.any { it.y > 0.5f } } && birlik == hepsi }
    sina("bölüm ataması kalıcı: sonraki eğitimlerde ve kayda ekleme yapılınca değişmiyor") {
        val k = YapayKisi(4, 0.4f); val a = k.ileri(4, 30, 6); val l = SeyirEgitimi.ileriDizileri(a, null); val gunler = (0..3).flatMap { k.gun(20_400L + it, 4, 8, 0.4f) }
        val m1 = SeyirEgitimi.egit(l + gunler, null, null, onModel, ayar(1)).model!!; val yeniGun = (4..6).flatMap { k.gun(20_400L + it, 4, 8, 0.4f) }
        val m2 = SeyirEgitimi.egit(l + gunler + yeniGun, null, m1, onModel, ayar(2, gunluk = true)); val b2 = m2.model?.bolumler ?: SeyirEgitimi.bolumle(l + gunler + yeniGun, m1.bolumler)
        val a2 = a.kopya(); a2.ekle(k.ileri(5, 25, 5)); val b3 = SeyirEgitimi.bolumle(SeyirEgitimi.ileriDizileri(a2, null) + gunler, m1.bolumler)
        println("         ${m1.bolumler.size} grup, 3 gün sonra ${b2.size}, ikinci kayıttan sonra ${b3.size}")
        m1.bolumler.all { (g, b) -> b2[g] == b && b3[g] == b } && b2.size > m1.bolumler.size && b3.size > m1.bolumler.size && SeyirModeli.oku(m1.yaz())!!.bolumler == m1.bolumler }
    sina("eldeki model kaydı tanımıyorsa üstüne ince ayar yapılmıyor") {
        val k = YapayKisi(4, 0.4f); val gunler = (0..5).flatMap { k.gun(20_400L + it, 4, 8, 0.4f) }; val l = gunler + SeyirEgitimi.ileriDizileri(k.ileri(4, 30, 6), null)
        val m = SeyirEgitimi.egit(gunler, null, null, onModel, ayar(1)).model!!
        // İki istek de aynı eğitime varmalı: başlangıç modelinden, aynı bölümlerle.
        val c = SeyirEgitimi.egit(l, null, m, onModel, ayar(2, gunluk = true)).aday!!; val t = SeyirEgitimi.egit(l, null, m, onModel, ayar(2)).aday!!; val g = SeyirEgitimi.egit(gunler, null, m, onModel, ayar(2, gunluk = true)).aday!!
        println("         iç doğrulama kaybı: ince ayar istenince ${c.kayip}, tam eğitimde ${t.kayip}, kayıtsız ince ayarda ${g.kayip}"); c.kayip == t.kayip && c.kayip != g.kayip }
    sina("silinen kaydı model unutuyor") {
        val d = Duzen(); d.ileriKoy(1, 1, YapayKisi(1, 0.4f).ileri(1, 20, 5)); d.ac(); d.seyirci.agirIste(d.t); d.ilerle(5); val vardi = d.seyirci.kisisel != null
        d.kayitlar.clear(); d.akislar.sil(1, 1); d.seyirci.unut(d.t); d.ilerle(5); vardi && d.seyirci.kisisel == null && d.kapatAc().seyirci.kisisel == null }
    sina("söylenen an kullanılıyor: çalışmada 'dağılma' denen an odak sayılmıyor") {
        val a = YapayKisi(1, 0.4f).ileri(1); a.araliklar.add(Akis.Aralik(5_000, 5_120, false, Ad.DAGILMA, true)); val l = SeyirEgitimi.ileriDizileri(a, null)
        val s = l.filter { it.agirlik == 1f }; println("         ayrı pencere: ${s.size}, dağılma: ${s.count { it.y > 0.5f }}")
        s.size == 1 && s[0].y == 1f && s[0].x.size >= Seyir.EN_AZ_T && s[0].x.takeLast(5).let { q -> l.none { d -> d.y == 0f && d.x.takeLast(Seyir.EN_AZ_T).any { h -> q.any { it === h } } } } }
}
fun hata2Yeni() {
    val k = YapayKisi(120, 0.4f); val an = 20_410L * 86_400_000L
    fun gunler(a: Int, b: Int) = (a until b).flatMap { k.gun(20_400L + it, 20, 7, 0.4f) }
    val m = egitAnda(gunler(0, 10), null, ayar(1), an).model!!
    sina("ortak olay sayısı: eski olaylar saklanan yargıyla, yeni günler canlı yargıyla sınanıyor") {
        val y = gunler(0, 10) + canliYaz(gunler(10, 13), m); val c = egitAnda(y, m, ayar(2), an + 3 * 86_400_000L); val s = egitAnda(gunler(0, 13), m, ayar(2), an + 3 * 86_400_000L)
        println("         canlı yargıyla ${c.kapi?.n} olay, canlı yargı yokken ${s.kapi?.n}"); c.kapi?.n == 91 && s.kapi?.n == 70 }
    sina("modelin eğitiminden önceki olayda canlı yargı kullanılmıyor") {
        val c = egitAnda(gunler(0, 10) + canliYaz(gunler(10, 13), m), SeyirModeli.oku(surum1(m)), ayar(2), an); c.kapi == null || c.kapi!!.n == 21 }
    sina("ortak olay yoksa anlamlı aday reddedilmiyor") { val c = egitAnda(gunler(20, 32), m, ayar(3), an); c.kapi == null && c.neden == SeyirEgitimi.Neden.KABUL }
    sina("ortak olay yoksa bozuk aday yine reddediliyor") {
        val v = gunler(40, 60); val x = v.map { it.x }.shuffled(kotlin.random.Random(1)); val c = egitAnda(v.mapIndexed { i, d -> baskaDizi(d, x[i]) }, m, ayar(3), an); c.kapi == null && c.neden == SeyirEgitimi.Neden.KOTU }
    sina("ağırlığı sayı olmayan aday kullanılmıyor") {
        val v = gunler(0, 10); val b = v[3].x.map { it.copyOf() }; for (h in b) h[0] = Float.NaN; val c = egitAnda(v.toMutableList().also { it[3] = baskaDizi(v[3], b) }, null, ayar(3), an); c.model == null && c.neden == SeyirEgitimi.Neden.KOTU }
}

/** Modelin sürüm 1 dosyası: yeni sürüm yalnız sona ekler. */
private fun surum1(m: SeyirModeli): ByteArray = m.gecisle(null).yaz().let { b -> b.copyOf(b.size - 1 - 8 - 12 * (m.bolumler.size + m.gormeden.size) - 32) }.also { it[3] = 1 }
fun hata3Yeni() {
    val k = YapayKisi(7, 0.2f); val a = k.ileri(7); val ileri = SeyirEgitimi.ileriDizileri(a, null)
    fun gunler(n: Int, y: Int, kaynak: Int = Dizi.YANIT, bas: Int = 0) = (0 until n).flatMap { k.gun(20_400L + bas + it, 7, y, 0.4f, kaynak = kaynak) }
    fun e(l: List<Dizi>) = SeyirEgitimi.egit(l, null, null, onModel, ayar(4, agir = true)).model!!.sonuc
    sina("ileri eğitimin her bloğu tek olay: 60 dakika en çok 15 örnek") { val s = e(ileri)
        println("         oturum: odak ${s.oturumOdak.dogru}/${s.oturumOdak.n}, dağılma ${s.oturumDagilma.dogru}/${s.oturumDagilma.n}, pay ${s.guc}"); s.oturumOdak.n + s.oturumDagilma.n in 6..15 && s.gunOdak.n + s.gunDagilma.n + s.gun == 0 }
    sina("üç kaynak ayrı: seçilmiş sorular ve ileri eğitim günlük sonuca karışmıyor") { val g = gunler(5, 6); val sc = gunler(5, 6, Dizi.SECILI, 10); val s = e(ileri + g + sc)
        println("         gün ${s.gunOdak.n + s.gunDagilma.n} yanıt ${s.gun} gün, seçili ${s.seciliOdak.n + s.seciliDagilma.n}, oturum ${s.oturumOdak.n + s.oturumDagilma.n}, gunYeter=${s.gunYeter} pay=${s.guc}")
        s.gunOdak.n + s.gunDagilma.n == 30 && s.gun == 5 && s.seciliOdak.n + s.seciliDagilma.n == 30 && s.gunYeter == (s.gunOdak.n >= 12 && s.gunDagilma.n >= 8) }
    sina("yalnız seçilmiş soru, 20 gün: tam pay yok") { val s = e(gunler(20, 6, Dizi.SECILI)); println("         gunYeter=${s.gunYeter} pay=${s.guc}"); !s.gunYeter && s.guc <= Kurul.ILK_PAY && s.gun == 0 }
    sina("yeterli rastgele yanıt: pay ILK_PAY'ı aşabiliyor") { val s = e(ileri + gunler(12, 7)); println("         ${s.gun} gün, odak ${s.gunOdak.dogru}/${s.gunOdak.n}, dağılma ${s.gunDagilma.dogru}/${s.gunDagilma.n}, pay=${s.guc}"); s.gunYeter && s.guc > Kurul.ILK_PAY && !s.donuk }
    sina("ileri eğitimle aynı günün yanıtları gerçek gün sayılmıyor") {
        val d = Duzen(); d.ileriKoy(1, 1, a); val z0 = d.t / GUN * GUN + 3_600_000L; val (h, q) = gunYanitlari(k, z0, 3, 4, 3); d.yanitKoy(h, q); d.ac(); d.seyirci.agirIste(d.t); d.ilerle(5); val s = d.seyirci.kisisel!!.sonuc
        println("         günlük ${s.gunOdak.n + s.gunDagilma.n}, oturum ${s.oturumOdak.n + s.oturumDagilma.n}"); s.gun == 0 && s.gunOdak.n + s.gunDagilma.n == 0 && s.oturumOdak.n + s.oturumDagilma.n > 13 && d.json.getJSONArray("odak").getInt(1) == 0 && d.json.getInt("gun") == 0 }
}
fun dosya() {
    val k = YapayKisi(9, 0.4f); val v = (0..11).flatMap { k.gun(20_400L + it, 9, 7, 0.4f) }; val m = SeyirEgitimi.egit(v, null, null, onModel, ayar(1)).model!!
    sina("sürüm 1: başlangıç modeli okunuyor") { onModel.sonuc.onEgitim && onModel.bolumler.isEmpty() && onModel.karar(v[0].x) != null }
    fun ayni(a: SeyirModeli, b: SeyirModeli) = v.all { a.karar(it.x)!!.l == b.karar(it.x)!!.l }
    sina("sürüm 1: kişisel model okunuyor, kararı aynı") { val e = SeyirModeli.oku(surum1(m))!!; ayni(e, m) && e.gormeden.isEmpty() && e.bolumler.isEmpty() && e.sonuc.odak.n == m.sonuc.odak.n && !e.sonuc.gunYeter && e.sonuc.guc <= Kurul.ILK_PAY }
    sina("sürüm 1 modelin üstüne yeni model kurulabiliyor") { val e = SeyirModeli.oku(surum1(m))!!; SeyirEgitimi.egit(v, null, e, onModel, ayar(2, gunluk = true)).model?.gormeden?.size == v.size }
    sina("yeni sürüm yazılıp okununca aynı") { val e = SeyirModeli.oku(m.yaz())!!; ayni(e, m) && e.gormeden == m.gormeden && e.bolumler == m.bolumler && e.gormeden.size == v.size }
    sina("bozuk dosya okunmuyor") { val b = m.yaz(); SeyirModeli.oku(b.copyOf(b.size - 5)) == null && SeyirModeli.oku(b.also { it[3] = 99 }) == null }
    System.getProperty("surum1")?.let { y -> sina("eski kodun yazdığı dosya okunuyor") { val e = SeyirModeli.oku(java.io.File(y).readBytes())!!; println("         okundu: odak ${e.sonuc.odak.dogru}/${e.sonuc.odak.n}, dağılma ${e.sonuc.dagilma.dogru}/${e.sonuc.dagilma.n}, gün ${e.sonuc.gun}"); e.karar(v[0].x) != null && !e.sonuc.onEgitim } }
}

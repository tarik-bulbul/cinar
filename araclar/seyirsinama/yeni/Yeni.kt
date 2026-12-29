package sinama

import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.HeceKurucu
import com.tarikbulbul.cinar.cekirdek.Seyir
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.util.IdentityHashMap

// Düzeltilmiş kodla derlenince kullanılan karşılıklar ve yalnız yeni kodda sınanabilenler.
fun ucuncu(k: Pair<Int, Int>) = k
fun ileriDizileri(a: Akis, i: Int, y: Int): List<Dizi> = SeyirEgitimi.ileriDizileri(a, null)

fun kapiPuani(onceki: SeyirModeli, c: SeyirEgitimi.Cevap, veri: List<Dizi>): Pair<Float, Float> { val s = c.aday!!
    fun oran(x: Int, n: Int) = if (n == 0) 50f else x * 100f / n
    return denge(onceki, veri) to (oran(s.odak.dogru, s.odak.n) + oran(s.dagilma.dogru, s.dagilma.n)) / 2 }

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
fun hata2Yeni() {}
fun hata3Yeni() {}
fun dosya() {}

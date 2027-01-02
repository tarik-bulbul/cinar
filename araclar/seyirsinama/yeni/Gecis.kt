package sinama

import com.tarikbulbul.cinar.cekirdek.Arsiv
import com.tarikbulbul.cinar.cekirdek.Baz
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.GecisAgi
import com.tarikbulbul.cinar.cekirdek.GecisAlistirma
import com.tarikbulbul.cinar.cekirdek.GecisIzi
import com.tarikbulbul.cinar.cekirdek.GecisModeli
import com.tarikbulbul.cinar.cekirdek.GecisSuzgeci
import com.tarikbulbul.cinar.cekirdek.GecisYolu
import com.tarikbulbul.cinar.cekirdek.Hece
import com.tarikbulbul.cinar.cekirdek.HeceKaydi
import com.tarikbulbul.cinar.cekirdek.Saglama
import com.tarikbulbul.cinar.cekirdek.Seyir
import com.tarikbulbul.cinar.cekirdek.SeyirAkisi
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirEtiketi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

// Geçiş sınamaları. Veri yapaydır: buradaki sayılar yolların çalıştığını gösterir, gerçek başarı değildir.

private fun olcekli(h: List<FloatArray>): List<FloatArray> { val b = Baz.kur(h); return h.map { Hece.olcekle(it, b, null) } }

/** Son üç dakikası iki sınıfta da aynı olan yanıtlar: ayrım yalnız ondan önceki yedi dakikadadır. sasirt: etiket rastgele. */
private fun uzunGunler(k: YapayKisi, a: Int, b: Int, tohum: Int, sasirt: Boolean = false, yanit: Int = 7): List<Dizi> = (a until b).flatMap { g ->
    val r = Random(tohum * 7_919 + g); val gn = k.Gun(r); val gun = 20_400L + g
    val l = List(yanit) { val d = r.nextFloat() < 0.45f; ((0 until 7).flatMap { q -> gn.heceler(d && q % 2 == 0, 15) } + gn.heceler(false, 45)) to if (sasirt) r.nextBoolean() else d }
    val baz = Baz.kur(l.flatMap { it.first })
    l.mapIndexed { i, (h, y) -> val x = h.map { Hece.olcekle(it, baz, null) }; Dizi(gun * GUN + 36_000_000L + i * 1_800_000L, gun, if (y) 1f else 0f, 1f, Dizi.YANIT, x.takeLast(45), uzun = x) } }

private fun dogruluk(l: List<Dizi>, f: (Dizi) -> Float?): Float { fun d(q: List<Dizi>) = q.count { ((f(it) ?: 0f) > 0f) == (it.y > 0.5f) } * 100f / q.size
            return (d(l.filter { it.y < 0.5f }) + d(l.filter { it.y > 0.5f })) / 2 }

/** Bir modele uzun yol: kapıları elle açılmış. */
private fun acikYol(ek: (Int) -> FloatArray, ekAcik: Boolean, suzAcik: Boolean, kodlar: List<GecisAgi> = GecisAlistirma.baslangic(onModel)) =
    GecisYolu(kodlar, kodlar.indices.map(ek), kodlar.map { FloatArray(GecisIzi.BOY) }, kodlar.map { FloatArray(GecisIzi.BOY) { 1f } }, GecisModeli.ONCUL, ekAcik, suzAcik, GecisYolu.Olcum(0, 0f, 0f, 0f), emptyMap())
private val sifir = { _: Int -> FloatArray(GecisIzi.BOY + 1) }
private val rastgele = { b: Int -> val r = Random(b); FloatArray(GecisIzi.BOY + 1) { (r.nextFloat() - 0.5f) * 0.4f } }

/** Canlı akışın yargıları, hece hece. */
private fun akit(m: SeyirModeli, h: List<FloatArray>, bosluk: Set<Int> = emptySet()): List<Triple<Int, Float, Float>> {
    val l = ArrayList<Triple<Int, Float, Float>>(); val s = SeyirAkisi { _, _ -> }; s.model = m; s.sonra = { _, _, k -> l.add(Triple(s.uzunluk, k?.l ?: Float.NaN, s.l)) }; var z = 1_000_000L
    for ((i, v) in h.withIndex()) { if (i in bosluk) z += 60_000; z += 200; s.satir(z, v, false, false) }; return l
}

/** Davranışların süresi belli bir gün: 12 hece çalışma, 6 hece dağılma, yinelenerek. */
private fun sirali(k: YapayKisi, r: Random, tur: Int): List<FloatArray> { val gn = k.Gun(r); return (0 until tur).flatMap { gn.heceler(false, 12) + gn.heceler(true, 6) } }

fun gecis() {
    eskiUyum(); yapi(); ogrenme(); durumlar(); uygulama()
}

private fun eskiUyum() {
    val kisi = SeyirModeli.oku(Saglama.al(File("ornek/seyir_4_8.bin").readBytes())!!)
    val satir = File("ornek/seyir_4_8.txt").readLines().filter { it.isNotBlank() }.map { it.split(' ') }.groupBy { it[0] }
    fun yakin(a: String, b: Float) = a.toFloat().let { it.isNaN() && b.isNaN() || abs(it - b) < 1e-4f }
    val k = YapayKisi(9, 0.4f); val taze = (300..305).flatMap { k.gun(20_400L + it, 9, 5, 0.4f) }
    sina("4.8'in yazdığı kişisel model ve başlangıç modeli: 60 karar 4.8'dekiyle aynı") { listOf("on" to onModel, "kisi" to kisi!!).all { (ad, m) -> taze.zip(satir.getValue(ad)).also { require(it.size == 30) }.all { (d, s) -> val q = m.karar(d.x)!!
        yakin(s[1], q.l) && yakin(s[2], q.pay) && yakin(s[3], q.belirsizlik) && yakin(s[4], q.tanidik) && s[5].toInt() == q.kalip && q.l == q.kisa } } && kisi!!.gecis == null && kisi.gormeden.isNotEmpty() }
    sina("4.8'in canlı akışı: 200'er hecede yumuşatılmış yargı aynı, uzun tampon etkisiz") { listOf("onakis" to onModel, "kisiakis" to kisi!!).all { (ad, m) ->
        val gn = k.Gun(Random(77)); val h = (0 until 8).flatMap { p -> gn.satirlar(p % 2 == 1, 25 * 20) }; val l = akit(m, h, setOf(5 * 500)); val s = satir.getValue(ad)
        l.size == s.size && l.indices.all { i -> (s[i][1] == "null" && l[i].second.isNaN() || s[i][1] != "null" && yakin(s[i][1], l[i].second)) && yakin(s[i][2], l[i].third) } } }
    sina("4.8'in etiket satırı okunuyor, süresiz etiket aynı yazılıyor, süre saklanıyor") { val e = "1798500000000 2 0 1798499000000 1 2 3 0"; val o = SeyirEtiketi.oku(e).single()
        SeyirEtiketi.yaz(listOf(o)) == e && o.sure == 0L && SeyirEtiketi.oku(SeyirEtiketi.yaz(listOf(o.sureli(300_000)))).single().let { it.sure == 300_000L && it.z == o.z && it.etiket == 2 && !it.kisiFarkli } }
}

private fun yapi() {
    val k = YapayKisi(5, 0.3f); val gn = k.Gun(Random(5)); val h = (0 until 12).flatMap { gn.satirlar(it % 3 == 2, 20 * 20) }; val x = olcekli(h.chunked(20).map { Hece.kur(it) }); val duz = akit(onModel, h)
    sina("eğitilmemiş uzun yol: kapı kapalıyken de, açık ama sıfırken de karar birebir aynı") {
        listOf(acikYol(rastgele, false, false), acikYol(sifir, true, false)).all { y -> akit(onModel.gecisle(y), h).let { a -> a.size == duz.size && a.indices.all { a[it].second.toRawBits() == duz[it].second.toRawBits() && a[it].third.toRawBits() == duz[it].third.toRawBits() } } } }
    val tam = onModel.gecisle(acikYol(rastgele, true, true))
    sina("açık uzun yol üç dakikaya dek etkisiz, sonra devrede; kopukluktan sonra yeniden üç dakika") {
        val a = akit(tam, h, setOf(100 * 20)); val b = akit(onModel, h, setOf(100 * 20)); val fark = a.indices.filter { !a[it].third.isNaN() && a[it].third != b[it].third }
        println("         ${a.size} hece, uzun yolun değiştirdiği ${fark.size}; en uzun akış ${a.maxOf { it.first }}"); fark.all { a[it].first > Seyir.EN_COK_T } && fark.any { it < 100 } && fark.any { it >= 100 } && (100 until 145).all { a[it].third.toRawBits() == b[it].third.toRawBits() } && a.maxOf { it.first } <= Seyir.UZUN_T }
    sina("geleceğe bakmıyor: sonraki heceler değişince geçmişin özeti, şaşkınlığı ve kararı aynı") {
        val a = tam.gecis!!.kodlar[0]; fun iz(q: List<FloatArray>) = GecisIzi(a, q, Seyir.Alan(300), Seyir.Alan(GecisAgi.PARCA))
            val y = x.take(120) + x.drop(120).map { h -> FloatArray(h.size) { -3f } }; val p = iz(x); val q = iz(y)
        (46..120).all { p.ozellik(it).contentEquals(q.ozellik(it)) } && (0 until 120).all { p.saskin[it] == q.saskin[it] } && !p.ozellik(130).contentEquals(q.ozellik(130)) &&
            akit(tam, h).take(120).map { it.third.toRawBits() } == akit(tam, h.take(120 * 20) + h.take(60 * 20)).take(120).map { it.third.toRawBits() } }
    sina("alıştırmanın parçaları kopukluğu, oturumu, işi ve açıyı aşmıyor") {
        fun s(z: Long, ot: Long = 1, isi: Int = 1, yer: Int = 1, ortam: Int = 1) = HeceKaydi(z, ot, ortam, isi, yer, 0, -1, FloatArray(Hece.D))
            var z = 0L; fun l(n: Int, ot: Long = 1, isi: Int = 1, yer: Int = 1, ortam: Int = 1) = List(n) { z += 4_000; s(z, ot, isi, yer, ortam) }
        val g = l(40) + l(40, ot = 2) + l(40, ot = 2, isi = 2) + l(40, ot = 2, isi = 2, yer = 2) + l(20, ot = 2, isi = 2, yer = 2).also { z += 31_000 } + l(40, ot = 2, isi = 2, yer = 2) + l(20, ot = 3, ortam = 0) + l(30, ot = 3, ortam = 4) + l(10, ot = 3, ortam = 5)
        val p = ArrayList<List<HeceKaydi>>(); GecisAlistirma.parcala(g) { q -> p.add(q); q.map { it.h } }
        println("         parçalar: ${p.map { it.size }}"); p.map { it.size } == listOf(40, 40, 40, 60, 40, 50) && p.all { q -> q.zipWithNext().all { (a, b) -> GecisAlistirma.ardisik(a, b) } } }
    sina("uzun yolun kaydı gidiş dönüş aynı, bozuk dosya okunmuyor") { val b = tam.yaz(); val o = SeyirModeli.oku(b)!!
        akit(o, h).map { it.third.toRawBits() } == akit(tam, h).map { it.third.toRawBits() } && o.yaz().contentEquals(b) && SeyirModeli.oku(b.copyOf(b.size - 3)) == null && o.gecis!!.ekAcik }
    sina("süre: 10 dakikalık bağlamla karar bu makinede ortalama 5 ms'nin altında") { val u = x.take(150); val q = x.takeLast(45); repeat(200) { tam.karar(u); onModel.karar(q) }
        fun ol(m: SeyirModeli, v: List<FloatArray>): Double { val t = System.nanoTime(); repeat(200) { m.karar(v) }; return (System.nanoTime() - t) / 200e6 }; val a = ol(tam, u); val b = ol(onModel, q)
        println("         uzun yolla %.2f ms, yalnız üç dakika %.2f ms (dört saniyede bir)".format(a, b)); a < 5 }
}

private fun ogrenme() {
    sina("etiketsiz alıştırma: görülmemiş günde sonraki heceyi ve ardışıklığı öğreniyor, yarıda kalan sürüyor") {
        val k = YapayKisi(21, 0.2f); val gunler = (0 until 12).map { olcekli(sirali(k, Random(500 + it), 20)) }; val taze = (0 until 4).map { olcekli(sirali(k, Random(900 + it), 20)) }
        var d = GecisAlistirma.yeni(onModel); val once = GecisAlistirma.olc(d.aglar[0], taze.drop(1), 600, Random(1)); require(d.hedefle(20_000)); d.hedef = System.getProperty("hedef")?.toInt() ?: 16_000; val p = List(3) { b -> gunler.filterIndexed { i, _ -> i % 3 != b } }; val den = List(3) { taze.take(1) }; val g = List(3) { b -> gunler.indices.filter { it % 3 != b }.map { it.toLong() }.toSet() }
        var dilim = 0; while (!d.bitti && dilim < 60) { require(GecisAlistirma.calis(d, p, g, den, 1_500, Random(dilim)) { false }); d = GecisAlistirma.oku(d.yaz())!!; dilim++ }
        val sonra = GecisAlistirma.olc(GecisAlistirma.oku(d.yaz())!!.aglar[0], taze.drop(1), 600, Random(1))

        println("         tahmin yanılması/aynen sürer: %.2f -> %.2f, ardışıklık isabeti %.2f -> %.2f, $dilim dilim".format(once.first, sonra.first, once.second, sonra.second))
        d.bitti && dilim > 1 && sonra.first < 0.9f && sonra.second > 0.7f && d.aglar[1].gordu == setOf(0L, 2L, 3L, 5L, 6L, 8L, 9L, 11L) && !d.hedefle(20_000) && d.hedefle(24_000) }
    val k = YapayKisi(31, 0.3f); val veri = uzunGunler(k, 0, 24, 3); val taze = uzunGunler(k, 200, 240, 4)
    val c = SeyirEgitimi.egit(veri, null, null, onModel, SeyirEgitimi.Ayar(false, false, 4, 1), 0L).model!!
    sina("ayrımı yalnız 3-10 dakika öncesinde olan yanıtlar: uzun yol öğreniyor, kapısı açılıyor") { val g = c.gecis!!; val a = dogruluk(taze) { c.karar(it.x)?.l }; val b = dogruluk(taze) { c.karar(it.uzun!!)?.l }; val e = g.olcum
        println("         kapıda ${e.n} olay: üç dakika %.0f, ekle %.0f, süzgeçle %.0f (açık: ek ${g.ekAcik}, süzgeç ${g.suzAcik}); yepyeni günlerde %.0f -> %.0f".format(e.eski * 100, e.ek * 100, e.suz * 100, a, b)); g.ekAcik && b > a + 10 && abs(e.ek * 100 - b) < 15 }
    sina("üç dakikalık yolun sonucu uzun yoldan etkilenmiyor") { val y = SeyirEgitimi.egit(veri.map { Dizi(it.z, it.grup, it.y, it.agirlik, it.kaynak, it.x) }, null, null, onModel, SeyirEgitimi.Ayar(false, false, 4, 1), 0L).model!!; y.gecis == null && y.gormeden == c.gormeden && y.sonuc.guc == c.sonuc.guc && y.karar(taze[0].x)!!.l == c.karar(taze[0].x)!!.l }
    sina("rastgele etikette sınav şişmiyor (8 tohum)") { val r = kosut(8) { t -> SeyirEgitimi.egit(uzunGunler(k, 0, 16, 50 + t, true), null, null, onModel, SeyirEgitimi.Ayar(false, false, 1, t), 0L).model!!.gecis!! }
        val o = r.map { it.olcum.ek * 100 }.average(); println("         ek yolun kapıdaki ortalaması %.0f (şans 50), açılan ek ${r.count { it.ekAcik }}/8".format(o)); abs(o - 50) < 6 && r.count { it.ekAcik } <= 3 }
    sina("bilerek bozulmuş ek kapıdan geçmiyor: aynı olaylarda kötülük kanıtı") { val v = List(60) { floatArrayOf((it % 2).toFloat(), if (it % 2 == 1) 1f else -1f, if (it % 2 == 1) -1f else 0.5f) }; SeyirEgitimi.karsilastir(v)!!.red && SeyirEgitimi.karsilastir(v.take(14)) == null }
    sina("az yanıtta (9 odak, 5 dağılma) uzun yol kurulmuyor") { val o = veri.filter { it.y < 0.5f }.take(9) + veri.filter { it.y > 0.5f }.take(5); val ileri = SeyirEgitimi.ileriDizileri(k.ileri(3, 25, 6), null); SeyirEgitimi.egit(o + ileri, null, null, onModel, SeyirEgitimi.Ayar(false, false, 2, 1), 0L).model.let { it != null && it.gecis == null } }
    sina("alıştırmada okunan gün o ağla sınanmıyor") { val kod = GecisAlistirma.baslangic(onModel); val b = c.bolumler; val g0 = veri.map { it.grup }.distinct().filter { b[it] == 0 }; kod[0].gordu.addAll(g0); val m = SeyirEgitimi.egit(veri, null, null, onModel, SeyirEgitimi.Ayar(false, false, 4, 1), 0L, kod).model!!
        println("         sınanan ${c.gecis!!.olcum.n} -> ${m.gecis!!.olcum.n}"); m.bolumler == b && m.gecis!!.olcum.n == veri.count { it.grup !in g0 } && m.gecis!!.son.keys.none { z -> veri.first { it.z == z }.grup in g0 } }
    sina("söylenen sürenin anları sayılmıyor, sınanmıyor") { val ek = veri.filter { it.y > 0.5f }.map { Dizi(it.z - 60_000, it.grup, it.y, 0.2f, it.kaynak, it.uzun!!.subList(60, 105), uzun = it.uzun!!.subList(0, 105), asil = false) }
        val m = SeyirEgitimi.egit(veri + ek, null, null, onModel, SeyirEgitimi.Ayar(false, false, 4, 1), 0L).model!!; m.gormeden.keys == c.gormeden.keys && m.bolumler == c.bolumler && m.sonuc.gunOdak.n == c.sonuc.gunOdak.n && m.sonuc.gunDagilma.n == c.sonuc.gunDagilma.n && m.gecis!!.son.keys == c.gecis!!.son.keys && m.karar(taze[0].x)!!.l != c.karar(taze[0].x)!!.l }
    sina("sonraki eğitim: uzun yolu açık model yeni yanıtlarda bütünüyle karşılaştırılıyor, bozuk aday reddediliyor") {
        val m = SeyirEgitimi.egit(veri, null, null, onModel, SeyirEgitimi.Ayar(false, false, 4, 1), veri.last().z + 1).model!!; val yeni = uzunGunler(k, 24, 30, 3); val iyi = SeyirEgitimi.egit(veri + yeni, null, m, onModel, SeyirEgitimi.Ayar(false, false, 4, 2), yeni.last().z + 1)
        // Yalnız uzun bağlam karışık: üç dakikalık yol sağlam, bütün yol kötü.
        val x = (veri + yeni).map { it.uzun!! }.shuffled(Random(3)); val kotu = SeyirEgitimi.egit((veri + yeni).mapIndexed { i, d -> Dizi(d.z, d.grup, d.y, 1f, d.kaynak, d.x, uzun = x[i].take(105) + d.x) }, null, m, onModel, SeyirEgitimi.Ayar(false, false, 4, 2), yeni.last().z + 1)
        println("         sağlam aday ${iyi.neden}, bağlamı karışık aday ${kotu.neden}"); iyi.neden == SeyirEgitimi.Neden.KABUL && iyi.model!!.gecis!!.ekAcik && kotu.neden == SeyirEgitimi.Neden.KOTU }
}

/** Gerçek durum ve ona göre üretilen yargı dizisi. Dönüş: kopmanın görülmesindeki gecikme (hece), titreme (10 dakikada fazladan yön değişimi). */
private fun olc(l: List<Float>, gercek: BooleanArray): Pair<Double, Double> {
    val g = ArrayList<Int>(); var i = 1; var gercekDonus = 0
    while (i < l.size) { if (gercek[i] != gercek[i - 1]) { gercekDonus++; var e = i; while (e < l.size && (l[e] > 0) != gercek[i]) e++; if (gercek[i]) g.add(e - i) }; i++ }
    val don = l.zipWithNext().count { (a, b) -> (a > 0) != (b > 0) }
    return g.average() to maxOf(0, don - gercekDonus) * 150.0 / l.size
}

private fun durumlar() {
    sina("geçiş süzgeci: titreme azalıyor, kopmanın görülmesi en çok bir hece gecikiyor (yapay yargı, 40 dizi)") {
        val e = ArrayList<Pair<Double, Double>>(); val s = ArrayList<Pair<Double, Double>>()
        for (t in 0 until 40) { val r = java.util.Random(t.toLong()); val n = 900; val g = BooleanArray(n); var i = 0; var d = false; while (i < n) { val u = if (d) 30 + r.nextInt(60) else 90 + r.nextInt(150); for (j in i until minOf(n, i + u)) g[j] = d; i += u; d = !d }
            // Yargı gerçek duruma birkaç hecede varır, gürültüsü ardışıktır.
            var sv = -1f; var gu = 0f; var duz = Float.NaN; val q = GecisSuzgeci(GecisModeli.ONCUL); val a = ArrayList<Float>(); val b = ArrayList<Float>()
            for (j in 0 until n) { sv += ((if (g[j]) 1f else -1f) - sv) * 0.35f; gu = 0.6f * gu + 0.7f * r.nextGaussian().toFloat(); val l = sv + gu; duz = if (duz.isNaN()) l else duz + (l - duz) * 0.5f; q.adim(l, null); a.add(duz); b.add(q.karar(duz, j + 1)) }
            e.add(olc(a, g)); s.add(olc(b, g)) }
        fun o(l: List<Pair<Double, Double>>) = l.map { it.first }.average() to l.map { it.second }.average()
            val (eg, et) = o(e); val (sg, st) = o(s)
        println("         gecikme %.1f -> %.1f hece, fazladan yön değişimi 10 dakikada %.1f -> %.1f".format(eg, sg, et, st)); sg <= eg + 1.0 && st < et * 0.65 }
    sina("kesin kopmada süzgeç gecikmiyor: ani ve şaşırtıcı dönüş aynı ya da bir hece sonra görülüyor") {
        fun ilk(sas: Float?): Int { val q = GecisSuzgeci(GecisModeli.ONCUL); var duz = -1.5f; repeat(150) { q.adim(-1.5f, 0f) }; for (i in 0 until 30) { duz += (1.8f - duz) * 0.5f; q.adim(1.8f, sas); if (q.karar(duz, 150) > 0) return i }; return 99 }
        println("         bugünkü yumuşatmada 0. hece, süzgeçte ${ilk(2f)}, şaşkınlık bilinmeden ${ilk(null)}"); ilk(2f) <= 1 && ilk(null) <= 2 }
    sina("durumlar sırayla: odak, kopma, dağılma, dönüş") { val q = GecisSuzgeci(GecisModeli.ONCUL); fun en() = q.durum.let { d -> d.indices.maxByOrNull { d[it] }!! }
            val g = ArrayList<Int>()
        for (l in List(60) { -1.4f } + List(8) { -1.4f + it * 0.4f } + List(40) { 1.6f } + List(8) { 1.6f - it * 0.4f } + List(40) { -1.4f }) { q.adim(l, 0f); if (g.lastOrNull() != en()) g.add(en()) }; println("         $g"); g == listOf(0, 1, 2, 3, 0) }
    sina("düzleme öncesini ve sonrasını kullanıyor: kopma anı canlı süzgeçten önce bulunuyor") { val l = FloatArray(150) { if (it < 80) -1.2f else minOf(1.4f, -1.2f + (it - 80) * 0.4f) }; val g = GecisModeli.ONCUL.duzle(l, null); val q = GecisSuzgeci(GecisModeli.ONCUL)
        val s = l.indices.first { q.adim(l[it], null); val d = q.durum; it > 20 && d[1] + d[2] > 0.5f }; val d = l.indices.first { it > 20 && g[it][1] + g[it][2] > 0.5f }; println("         gerçek 80, düzleme $d, süzgeç $s"); d <= s && d in 78..88 && g.all { abs(it.sum() - 1) < 1e-3f } }
    sina("ölçüler yanıtlardan öğreniliyor; yanıt yokken ve azken öncüle yakın") { val r = java.util.Random(3); fun o(n: Int) = GecisModeli.ogren(List(n) { i -> val y = i % 2; GecisModeli.Ornek(FloatArray(75) { (if (y == 1 && (i % 4 == 1 || it > 30)) 2.5f else -2.5f) + r.nextGaussian().toFloat() * 0.4f }, null, y.toFloat(), if (i % 4 == 1) 225 else 0) })
        val c = o(300); val a = o(4); println("         300 yanıt: odak %.1f, dağılma %.1f, dağılma süresi %.0f hece; 4 yanıt: %.1f, %.1f, %.0f; öncül -1,2, 1,2, 60".format(c.odak, c.dagilma, c.sureler[2], a.odak, a.dagilma, a.sureler[2]))
        GecisModeli.ogren(emptyList()) === GecisModeli.ONCUL && c.odak < -1.8f && c.dagilma > 1.8f && c.sureler[2] > 150 && abs(a.odak + 1.2f) < 0.4f && a.sureler[2] < 100 && c.sureler.all { it.isFinite() && it >= 1 } }
}

private fun uygulama() {
    val k = YapayKisi(41, 0.3f)
    /** Bir günün kesintisiz iki saati ve içinden yanıtlar. */
    fun gun(z0: Long, n: Int = 1_800): List<HeceKaydi> { val gn = k.Gun(Random(z0)); val h = (0 until n / 30).flatMap { gn.heceler(it % 4 == 3, 30) }; return h.mapIndexed { i, v -> HeceKaydi(z0 + i * 4_000L, z0, 0, 1, 1, 0, -1, v) } }
    sina("arşivden alıştırma: yanıtlı günler, bugün ve dilimler (gerçek Seyirci)") {
        val d = Duzen(); val z = d.t / GUN * GUN + 3_600_000L; for (g in 1..4) d.agDepo.arsivEkle(gun(z - g * GUN)); d.agDepo.arsivEkle(gun(z, 600)); val y = z - 2 * GUN + 4_000_000L; d.agDepo.etiketYaz(listOf(SeyirEtiketi(y, Etiket.ODAK, Dizi.YANIT, 0, 1, 1, 0, false)))
        d.ac(); d.ilerle(1); val a = d.agDepo.gecis()!!; val bugun = Arsiv.gunu(d.t); println("         adım ${a.adim}/${a.hedef}, okunan günler ${a.aglar.map { q -> q.gordu.map { it - bugun }.sorted() }}")
        a.adim > 0 && a.aglar.all { q -> q.gordu.isNotEmpty() && bugun !in q.gordu && Arsiv.gunu(y) !in q.gordu } && !d.seyirci.egitiyor }
    sina("\"ne zamandır böyleydin\": süre etikete yazılıyor, yeniden açılınca duruyor, eğitimde aynı gruptan ek anlar veriyor") {
        val d = Duzen(); val z = d.t / GUN * GUN + 3_600_000L; val et = ArrayList<SeyirEtiketi>()
        for (g in 1..12) { val h = gun(z - g * GUN); d.agDepo.arsivEkle(h); for (p in 0 until 6) { val s = (p * 10 + if (p % 2 == 0) 3 else 9) * 30 - 1 - if (p % 2 == 1) 150 else 0; et.add(SeyirEtiketi(h[s.coerceAtMost(h.size - 1)].z + 500, if ((s / 30) % 4 == 3) Etiket.DAGILMA else Etiket.ODAK, Dizi.YANIT, h[0].oturum, 1, 1, 0, false)) } }
        d.agDepo.etiketYaz(et); d.ac(); val e = et.first { it.etiket == Etiket.ODAK }; synchronized(d) { d.seyirci.sureYaz(e.z, 300_000); d.seyirci.sureYaz(12345, 300_000) }; val a = d.kapatAc(); val l = a.agDepo.etiketler(); val once = l.count { it.sure > 0 } == 1 && l.first { it.sure > 0 }.z == e.z
        val m = d.seyirci.javaClass.getDeclaredMethod("diziler", List::class.java, Map::class.java, com.tarikbulbul.cinar.cekirdek.FotoIzi::class.java, List::class.java).also { it.isAccessible = true }
        @Suppress("UNCHECKED_CAST") val q = m.invoke(a.seyirci, l, emptyMap<Int, Baz?>(), null, emptyList<Any>()) as List<Dizi>; val ek = q.filter { !it.asil }; val asil = q.filter { it.asil }
        println("         ${asil.size} yanıt, ${asil.count { it.uzun!!.size == Seyir.UZUN_T }} tanesi 10 dakikalık; ${ek.size} ek an")
        once && ek.size == 4 && ek.all { x -> x.grup == asil.first { it.z == e.z }.grup && x.y == 0f && x.z in e.z - 240_000 until e.z } && ek.sumOf { it.agirlik.toDouble() } <= 1.0 && asil.size == et.size && asil.all { it.uzun!!.takeLast(it.x.size).zip(it.x).all { (p, r) -> p === r } } &&
            asil.groupBy { it.grup }.values.map { g -> g.flatMap { it.uzun!! }.map { System.identityHashCode(it) }.toSet() }.let { s -> s.indices.all { i -> s.indices.all { j -> i == j || s[i].none { it in s[j] } } } } }
}

package ogrenci

import com.tarikbulbul.cinar.cekirdek.Ag
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.OgrenciEgitimi
import com.tarikbulbul.cinar.cekirdek.OgrenciGecmisi
import com.tarikbulbul.cinar.cekirdek.OgrenciGirisi
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli.Neden
import com.tarikbulbul.cinar.cekirdek.OgrenciOlayi
import com.tarikbulbul.cinar.cekirdek.OgrenciYargici
import java.util.Random
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.system.exitProcess

// Öğrencinin kesin sınaması. Yapay sayılarla; geçmesi gerçek başarı değildir.

private var gecen = 0
private var dusen = 0
internal fun sina(ad: String, f: () -> Boolean) { val s = try { f() } catch (e: Throwable) { e.printStackTrace(); false }; if (s) gecen++ else dusen++; println((if (s) "  geçti  " else "  DÜŞTÜ  ") + ad) }
private val SIMDI = T0 + 10 * GUN
private fun egit(v: Veri, ag: TaklitAg? = null, ara: OgrenciEgitimi.Ara = OgrenciEgitimi.Ara(null) {}, dur: () -> Boolean = { false }) = OgrenciEgitimi.egit(OgrenciEgitimi.Girdi(v.yanitlar, v.kayitlar) { v.yumusak }, SIMDI, ag, ara, dur)
private fun ayni(a: AgModeli.Karar?, b: AgModeli.Karar?) = a != null && b != null && a.l == b.l && a.pay == b.pay

private fun giris() {
    val r = Random(1)
    sina("akış özeti: kapakta en kapalı an, ötekilerde ortalama, eksik NaN") { val s = akis(r); s[2][Akis.GX] = Float.NaN; for (q in s) q[Akis.EL] = Float.NaN; val o = OgrenciGirisi.akisOzeti(s)!!
        o[Akis.KAPAK] == s.maxOf { it[Akis.KAPAK] } && abs(o[Akis.GX] - listOf(0, 1, 3, 4).map { s[it][Akis.GX] }.average()) < 1e-5 && o[Akis.EL].isNaN() && OgrenciGirisi.akisOzeti(emptyList()) == null }
    sina("kayıt: boşluğun üstünden pencere alınmıyor") { val k = OgrenciKaydi(1, 1); repeat(60) { k.ekle(T0 + it * 1000L + if (it >= 30) 9_000L else 0L, duyu(r, false), null, null) }; k.tam(6) && !k.tam(7) && !k.tam(29) && k.tam(30) && k.baslar(12) == listOf(0, 30) && !k.tam(37) }
    sina("maske: bilinmeyen sayı ve gömü sıfır ve maskeli, giriş sonlu") { val k = OgrenciKaydi(1, 1); repeat(24) { k.ekle(T0 + it * 1000L, duyu(r, false).also { v -> v[5] = Float.NaN; v[6] = Float.POSITIVE_INFINITY }, if (it < 12) gomu(r, false) else null, null) }
        val x = com.tarikbulbul.cinar.cekirdek.OgrenciOlcegi.kur(listOf(k to 0)).giris(k.pencere(0), 1); val g = OgrenciGirisi.GIR; val s = OgrenciGirisi.SAYI
        x.all { it.isFinite() } && (0 until 24).all { t -> x[t * g + s + 5] == 0f && x[t * g + 5] == 0f && x[t * g + s + 6] == 0f && x[t * g + s] == 1f && x[t * g + s + OgrenciGirisi.AKIS_YERI] == 0f && x[t * g + g - 1] == (if (t < 12) 1f else 0f) } }
    val a = Akis().also { a -> val q = List(20) { akis(r) }.flatten() + List(20) { akis(r) }.flatten(); q.forEachIndexed { i, v -> a.ekle(v, i == 0 || i == 160) } }
    sina("eski kayıt: yalnız akış, saniyeler ve kopukluk yerinde") { val k = OgrenciKaydi.eskiden(a, T0, 1, 2); val p = k.pencere(0); k.n == 40 && k.tam(0) && k.tam(8) && !k.tam(9) && p[0].isNaN() && p[OgrenciGirisi.SAYI].isNaN() && abs(p[OgrenciGirisi.AKIS_YERI] - (0..4).map { a[it, 0] }.average()) < 1e-5 }
    sina("eski an: bellekteki 60 adım 24 saniyeye iniyor") { val k = OgrenciKaydi.eskiden(Ani(T0, 1, 1, Etiket.ODAK, T0, false, Ani.sikistir(a.pencere(0)))); val p = k.pencere(0); k.n == 24 && k.tam(0) && k.zaman(23) == T0 && (0 until 24).all { !p[it * OgrenciGirisi.CIK + OgrenciGirisi.AKIS_YERI].isNaN() && p[it * OgrenciGirisi.CIK + OgrenciGirisi.AKIS_YERI + Akis.KANAL].isNaN() } }
    sina("artırma: dönme boyu korur, eksik eksik kalır") { val q = OgrenciEgitimi.donme(20f, -10f, 7f, 1f); val dik = (0..2).all { i -> (0..2).all { j -> abs((0..2).map { q[3 * i + it] * q[3 * j + it] }.sum() - if (i == j) 1f else 0f) < 1e-5f } }
        val k = OgrenciKaydi(1, 1); repeat(24) { k.ekle(T0 + it * 1000L, duyu(r, false).also { v -> v[Duyu.ISKELET] = Float.NaN }, null, null) }; val p = k.pencere(0); val o = p.copyOf(); OgrenciEgitimi.artir(p, Random(3)); dik && o.indices.all { !o[it].isNaN() || p[it].isNaN() } && p.any { !it.isNaN() } && !p.contentEquals(o) }
}

private fun bolme() {
    val v = veri(2); val b = OgrenciEgitimi.Bolme(v.yanitlar, 3)
    sina("bölme: her gün tek bölümde, bölümler ayrık ve tam") { v.yanitlar.groupBy { it.son / GUN }.values.all { g -> (0..2).count { i -> g.any { it in b.bolumu(i) } } == 1 } && (0..2).sumOf { b.bolumu(it).size } == v.yanitlar.size }
    sina("bölme: sınav gününün yumuşak etiketi ve etiketsiz süresi yasak") { (0..2).all { i -> val gun = b.bolumu(i).map { it.son / GUN }.toSet(); v.yumusak.all { (it.son / GUN in gun) == b.yasak(i, it) } } }
    val t = veri(3, gun = 1, hal = 60); val c = OgrenciEgitimi.Bolme(t.yanitlar, 3)
    sina("bölme: tek günde on dakikalık bloklar, sınav olayına bir dakikadan yakın hiçbir şey eğitimde değil") { (0..2).all { i -> c.bolumu(i).isNotEmpty() && (t.yanitlar + t.yumusak).filter { !c.yasak(i, it) }.let { l -> l.isNotEmpty() && l.all { o -> c.bolumu(i).all { o.bas >= it.son + 60_000 || o.son <= it.bas - 60_000 } } } } }
    sina("bölüm: değen aynı yönlü yumuşak etiketler tek olay, ters yön ve boşluk ayırıyor") { val k = v.kayitlar[0]; fun o(b: Int, p: Float) = OgrenciOlayi(b.toLong(), k, b, b + 24, p, 0.5f, false)
        val l = OgrenciEgitimi.birlestir(listOf(o(24, 0.9f), o(0, 0.7f), o(12, 0.8f), o(48, 0.1f), o(200, 0.2f)) + List(40) { o(400 + 12 * it, 0.9f) })
        l.take(3).map { it.b to it.s } == listOf(0 to 48, 48 to 72, 200 to 224) && abs(l[0].p - 0.8f) < 1e-5 && l.drop(3).size == 2 && l.all { it.s - it.b <= 300 } }
    sina("etiket modeli yalnız üyenin eğitim yanıtlarını görüyor") { val gorulen = ArrayList<Set<Long>>(); OgrenciEgitimi.egit(OgrenciEgitimi.Girdi(v.yanitlar, v.kayitlar) { y -> gorulen.add(y.map { it.id }.toSet()); v.yumusak }, SIMDI, null, OgrenciEgitimi.Ara(null) {}) { false }
        gorulen.size == 3 && (0..2).all { i -> b.bolumu(i).none { it.id in gorulen[i] } } }
    sina("ağırlık: iki sınıf eşit, tek olay ve yumuşak etiket sınırlı") { val l = OgrenciEgitimi.paylastir(v.yanitlar, v.yumusak, SIMDI); val bir = l.sumOf { (it.pay * it.hedef).toDouble() }; val top = l.sumOf { it.pay.toDouble() }; val y = l.filter { !it.olay.onayli }.sumOf { it.pay.toDouble() }
        abs(top - 1) < 1e-4 && abs(bir - 0.5) < 1e-4 && y < 0.8 && l.maxOf { it.pay } < 0.15f }
}

private fun basVeKapi() {
    val v = veri(4); val m = egit(v).model!!; val s = m.sonuc
    println("         yapay işte baş: odak ${s.bas.odak.dogru}/${s.bas.odak.n}, dağılma ${s.bas.dagilma.dogru}/${s.bas.dagilma.n}")
    sina("baş: görmediği günlerde yapay işi öğreniyor, kapı açılıyor") { s.bas.sozu && s.gun == 6 && s.ag == null && s.bas.odak.n + s.bas.dagilma.n == v.yanitlar.size && s.bas.odak.yuzde > 85 && s.bas.dagilma.yuzde > 85 }
    sina("baş: aynı veri aynı model") { egit(v).model!!.yaz().contentEquals(m.yaz()) }
    sina("kapı: rastgele yanıtta söz yok") { (5L..6L).all { !egit(veri(it, etiket = { _, r -> r.nextFloat() < 0.45f })).model!!.sonuc.bas.sozu } }
    val l = v.yanitlar.associate { it.id to if (it.dagilma) 1f else -1f }; 
    fun bozuk(n: Int) = l.entries.sortedBy { it.key }.withIndex().associate { (i, e) -> e.key to if (i % n == 0) -e.value else e.value }
    fun simdiki(q: (Long) -> Float) = v.yanitlar.map { OgrenciOlayi(it.id, it.kayit, it.b, it.s, it.p, 1f, true, q(it.id)) }
    sina("kapı: bugünkü yöntemden belirgin kötüyse söz yok, yakınsa var") { OgrenciEgitimi.sinav(simdiki { l[it]!! }, bozuk(4)).neden == Neden.KOTU && OgrenciEgitimi.sinav(simdiki { bozuk(5)[it]!! }, bozuk(4)).sozu && OgrenciEgitimi.sinav(simdiki { Float.NaN }, bozuk(4)).sozu }
    sina("kapı: az yanıtta model yok ya da söz yok") { egit(veri(9, gun = 1, hal = 6)).model == null && OgrenciEgitimi.sinav(v.yanitlar.take(8), l).neden == Neden.AZ_ORNEK }
    sina("kapı: sınav Kurul'un belgesine giriyor") { Kurul().let { it.belgele(Kurul.DERIN, s.z, s.bas.odak, s.bas.dagilma) && it.belgeler[Kurul.DERIN]!!.guven > 0.8f && it.belgele(Kurul.DERIN, s.z, AgModeli.Sayi(0, 0), AgModeli.Sayi(0, 0)) && it.belgeler[Kurul.DERIN] == null } }
    sina("kademe: ağ yalnız belirgin iyiyse öne geçiyor") { val zayif = l.mapValues { it.value * 0.2f }; val guclu = l.mapValues { it.value * 3f }; OgrenciEgitimi.agOnde(v.yanitlar, zayif, guclu) && !OgrenciEgitimi.agOnde(v.yanitlar, guclu, guclu) && !OgrenciEgitimi.agOnde(v.yanitlar.filter { it.id <= 5 }, zayif, l.mapValues { it.value * 0.4f }) }
    dosya(v, m)
}

private fun dosya(v: Veri, m: OgrenciModeli) {
    val k = v.kayitlar[1]; val kisa = OgrenciKaydi(1, 2); for (i in 0 until 30) { val p = FloatArray(OgrenciGirisi.CIK); k.satir(i, p, 0); kisa.ekle(k.zaman(i), p.copyOf(Duyu.BOY), p.copyOfRange(OgrenciGirisi.SAYI, OgrenciGirisi.CIK).takeIf { !it[0].isNaN() }, p.copyOfRange(Duyu.BOY, OgrenciGirisi.SAYI)) }
    val km = kisa.yaz(); val o = OgrenciKaydi.oku(km)!!
    sina("dosya: kayıt aynı dönüyor, gömüsüz yazılabiliyor") { val a = kisa.pencere(3); val b = o.pencere(3); val g = OgrenciKaydi.oku(kisa.yaz(false))!!.pencere(3); o.n == 30 && o.zaman(7) == kisa.zaman(7) && a.indices.all { a[it].isNaN() == b[it].isNaN() && (a[it].isNaN() || abs(a[it] - b[it]) < 0.006f) } && (0 until 24).all { g[it * OgrenciGirisi.CIK + OgrenciGirisi.SAYI].isNaN() && !g[it * OgrenciGirisi.CIK].isNaN() } }
    val b = m.yaz(); val n = OgrenciModeli.oku(b)!!
    sina("dosya: model aynı kararı veriyor") { val a = OgrenciYargici(m) { null }; val c = OgrenciYargici(n) { null }; ayni(a.karar(kisa), c.karar(kisa)) && !a.agKonusuyor && a.belge != null }
    sina("dosya: bozulan, yarım ya da sağlamasız dosya açılmıyor") { val r = Random(1); (0 until 40).all { val i = r.nextInt(b.size); OgrenciModeli.oku(b.copyOf().also { q -> q[i] = (q[i].toInt() xor 0x10).toByte() }) == null } && OgrenciModeli.oku(b.copyOf(b.size / 2)) == null && OgrenciModeli.oku(b.copyOf(b.size - 8)) == null && OgrenciModeli.oku(ByteArray(0)) == null && OgrenciKaydi.oku(km.copyOf(km.size - 30)) == null }
}

private fun ag() {
    val v = veri(4); val t = TaklitAg(); val m = egit(v, t).model!!
    sina("ağ: üç üyenin ağırlığı ve kendi sınavı var") { m.sonuc.ag!!.let { it.odak.n + it.dagilma.n == v.yanitlar.size } && OgrenciModeli.oku(m.yaz()).let { it != null && it.agli == m.agli } }
    var kayit: ByteArray? = null; var tur = 0; var son: OgrenciModeli? = null
    while (son == null && tur < 200) { tur++; var n = 0; val c = egit(v, TaklitAg(), ara = OgrenciEgitimi.Ara(kayit) { kayit = it }) { ++n > 170 }; son = c.model; if (!c.durdu) break }
    sina("ağ: yarıda kesilip dosyadan sürdürülen eğitim kesintisizle bit bit aynı (" + tur + " parça)") { tur > 3 && son!!.yaz().contentEquals(m.yaz()) }
    sina("ağ: bozuk ara kaydı baştan başlatıyor") { val c = kayit!!.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }; val a = OgrenciEgitimi.Ara(c) {}; !a.dolu }
    sina("ağ: eğitimde sayı bozulursa yalnız baş kalıyor") { egit(v, TaklitAg(bozul = 700)).model!!.let { it.sonuc.ag == null && it.sonuc.bas.sozu && !it.agli } }
    // Ağın öne geçmesi burada elle kurulur: taklidin sınavı önemli değil, canlı kararın düzeni önemli.
    val s = m.sonuc; val onde = OgrenciModeli(m.uyeler, OgrenciModeli.Sonuc(s.z, s.gun, s.bas, OgrenciModeli.Sinav(s.bas.odak, s.bas.dagilma, 0.1f, Neden.SOZ), true)); val k = v.kayitlar[1]; val acilan = ArrayList<TaklitAg>()
    fun yargici(ac: () -> TaklitAg?) = OgrenciYargici(onde, ac)
    val basi = OgrenciYargici(m, { null }).karar(k)
    sina("yargı: ağ öndeyse üç ağ konuşuyor") { val y = yargici { TaklitAg().also(acilan::add) }; y.agKonusuyor && acilan.size == 3 && y.karar(k)!!.let { it.l.isFinite() && it.l != basi!!.l && it.pay in 0f..AgModeli.EN_COK_PAY } }
    sina("yargı: ağ NaN verince baş konuşuyor, ağlar kapanıyor") { acilan.clear(); val y = yargici { TaklitAg().also(acilan::add) }; acilan[1].nan = true; ayni(y.karar(k), basi) && !y.agKonusuyor && acilan.all { it.kapali } && y.belge === onde.sonuc.bas }
    sina("yargı: ağ açılamazsa baş, onun da sözü yoksa payı sıfır") { val sus = OgrenciModeli(m.uyeler, OgrenciModeli.Sonuc(s.z, s.gun, OgrenciModeli.Sinav(s.bas.odak, s.bas.dagilma, 1f, Neden.KOTU), null, false)); ayni(yargici { null }.karar(k), basi) && OgrenciYargici(sus) { TaklitAg() }.let { it.karar(k)!!.let { q -> q.pay == 0f && q.l.isFinite() } && it.belge == null } }
    sina("yargı: 24 kesintisiz saniye yoksa susuyor") { val q = OgrenciKaydi(1, 1); repeat(23) { q.ekle(T0 + it * 1000L, duyu(Random(1), false), null, null) }; OgrenciYargici(m, { null }).karar(q) == null }
}

/** Uzun bellek ve baş ile ağın ortalaması. */
private fun uzunBellek() {
    val r = Random(7); fun kayit(n: Int, dagilma: (Int) -> Boolean) = OgrenciKaydi(1, 1).also { k -> repeat(n) { i -> val a = FloatArray(OgrenciGirisi.AKIS) { 0.1f * r.nextFloat() }; if (dagilma(i)) { a[Akis.KANAL] = 2f; a[Akis.KANAL + 2] = 2f; a[Akis.DISARI] = 1f }; k.ekle(T0 + i * 1000L, duyu(r, false), null, a) } }
    fun sure(k: OgrenciKaydi, b: Int) = k.uzun(b)[OgrenciGecmisi.OZET - 2] * OgrenciGecmisi.KOVA * 30
    val k = kayit(900) { it >= 600 }
    sina("uzun bellek: davranışın ne zamandır sürdüğü") { sure(k, 610) == 0f && sure(k, 720) in 90f..150f && sure(k, 876) in 240f..300f && k.uzun(610)[0] > 2f && abs(k.uzun(400)[0]) < 0.3f }
    sina("uzun bellek: kesilen kayıt öncesini taşıyor, dosyadan da aynı") { val q = k.kesit(840, 900); val o = OgrenciKaydi.oku(q.yaz())!!; fun yakin(a: FloatArray, b: FloatArray) = a.indices.all { abs(a[it] - b[it]) < 0.06f }
        yakin(q.uzun(0), k.uzun(840)) && yakin(q.uzun(30), k.uzun(870)) && yakin(o.uzun(30), q.uzun(30)) && q.uzun(0).last() == 1f && kayit(60) { false }.uzun(0).let { u -> u.all { it == 0f } } }
    val v = veri(4); val s = egit(v).model!!.sonuc; val m = egit(v, TaklitAg()).model!!
    val iki = OgrenciModeli(m.uyeler, OgrenciModeli.Sonuc(s.z, s.gun, s.bas, s.bas, false, s.bas, true)); val kk = v.kayitlar[1]; val bas = OgrenciYargici(m, { null }).karar(kk)!!; val ag = OgrenciYargici(OgrenciModeli(m.uyeler, OgrenciModeli.Sonuc(s.z, s.gun, s.bas, s.bas, true)), { TaklitAg() }).karar(kk)!!
    sina("ortalama: ayrı sınavı var, öne geçince ikisinin ortasını söylüyor, dosyadan da öyle") { m.sonuc.orta!!.sayi == v.yanitlar.size && listOf(iki, OgrenciModeli.oku(iki.yaz())!!).all { q -> OgrenciYargici(q, { TaklitAg() }).let { y -> y.ikisi && y.karar(kk)!!.l.let { l -> l > minOf(bas.l, ag.l) + 0.1f && l < maxOf(bas.l, ag.l) - 0.1f } } } }
}

/** Elle yazılmış eski ağın (Ag.kt) türevi, sayısal türevle. Tek duyarlıkta olduğu için ağırlık parçasının kendi türevi yönünde bakılır. */
private fun eskiAg() {
    val r = Random(6); val x = FloatArray(Ag.K * Ag.T) { r.nextGaussian().toFloat() * 0.5f }; val w = Ag.kur(3).w; for (i in w.indices) w[i] += r.nextGaussian().toFloat() * 0.02f; val s = Ag.Alan()
    val tam = FloatArray(Ag.OLCU * Ag.T) { r.nextGaussian().toFloat() * 0.5f }; val maske = BooleanArray(Ag.OLCU * Ag.T) { r.nextFloat() < 0.4f }; val y = 0.8f
    fun kayip(q: FloatArray): Double { val p = Ag(q).puan(x, s).toDouble(); return max(p, 0.0) - p * y + ln(1 + exp(-abs(p))) }
    fun bak(ad: String, g: FloatArray, f: (FloatArray) -> Double) = sina("Ag.kt türevi: $ad") { val parca = 24; var en = 0.0; var n = 0; val tamBoy = sqrt(g.sumOf { (it * it).toDouble() })
        for (k in 0 until parca) { val a = Ag.BOY * k / parca; val b = Ag.BOY * (k + 1) / parca; val yon = FloatArray(Ag.BOY); for (i in a until b) yon[i] = g[i] * (0.5f + r.nextFloat()); val boy = sqrt(yon.sumOf { (it * it).toDouble() }).toFloat(); if (boy < 0.02 * tamBoy) continue
            // Adım büyükse eşikli etkinin köşesi aşılır, fark türevden değil oradan gelir.
            val h = 1e-3f; val c = (a until b).sumOf { (g[it] * yon[it] / boy).toDouble() }; fun kay(u: Float) = FloatArray(Ag.BOY) { w[it] + u * yon[it] / boy }
            val q = (f(kay(h)) - f(kay(-h))) / (2 * h); en = max(en, abs(q - c) / max(abs(q), abs(c))); n++ }
        println("         $n parça, en büyük bağıl fark %.1e".format(en)); n > 8 && en < 0.02 }
    val g = FloatArray(Ag.BOY); Ag(w).ogren(x, y, 1f, g, s, kotlin.random.Random(1), 0f); bak("dağılma puanı", g, ::kayip)
    g.fill(0f); Ag(w).tamamla(x, tam, maske, g, s); bak("kapatılan adımlar", g) { Ag(it).tamamla(x, tam, maske, null, s).toDouble() }
}

fun main() { val b = System.nanoTime(); giris(); bolme(); basVeKapi(); ag(); uzunBellek(); eskiAg(); eskiVeri(); buyukVeri(); println("$gecen geçti, $dusen düştü, ${(System.nanoTime() - b) / 1_000_000} ms"); exitProcess(if (dusen == 0) 0 else 1) }

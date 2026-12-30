package ogrenci

import com.tarikbulbul.cinar.cekirdek.Ag
import com.tarikbulbul.cinar.cekirdek.AgEgitimi
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.OgrenciYargici
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.math.abs

// 4.8'in dosyaları aynı kararı veriyor mu, çok büyük veride süre ve bellek yetiyor mu. Yapay sayılarla; başarı ölçmez.

private fun ornek(ad: String) = File("ornek48/$ad.gz").inputStream().let { GZIPInputStream(it).use { g -> g.readBytes() } }
private fun kararlar(m: AgModeli) = agSorulari().map { (p, i, y) -> m.karar(p, i, y, null).let { listOf(it.l, it.pay, it.tanidik, it.uyum) } }
private fun yazili(ad: String) = String(ornek(ad)).split('\n').map { s -> s.split(' ').map { Float.fromBits(it.toInt()) } }
private fun fark(a: List<List<Float>>, b: List<List<Float>>) = a.indices.maxOf { i -> a[i].indices.maxOf { abs(a[i][it] - b[i][it]) } }

/** ornek48: 4.8 kaynağıyla üretilmiş dosyalar ve o kodun verdiği kararlar (eski/EskiUret.kt). */
internal fun eskiVeri() {
    val m = AgModeli.oku(ornek("model"))!!; val (b, q) = agVerisi()
    sina("4.8 derin ağı: her karar bit bit aynı, yeniden yazılınca da") { val y = yazili("model.karar"); kararlar(m) == y && kararlar(AgModeli.oku(m.yaz())!!) == y && m.aglar.all { it.w.size == Ag.BOY } }
    sina("4.8 derin ağı: yeni kodun ince ayarı eskisinin aynısı (fotoğraf yokken)") { val c = AgEgitimi.egit(b, q, m, false, AG_SIMDI + GUN, isParcacigi = 3); val f = fark(kararlar(c.model!!), yazili("ince.karar")); println("         en büyük fark %.1e".format(f)); f < 1e-5f }
    if (System.getProperty("agir") != null) sina("baştan eğitim de eskisinin aynısı") { val c = AgEgitimi.egit(b, q, null, true, AG_SIMDI, isParcacigi = 3); val f = fark(kararlar(c.model!!), yazili("model.karar")); println("         en büyük fark %.1e, ${c.sure} ms".format(f)); f < 1e-5f }
    sina("4.8 belleği: her an aynı") { val x = Bellek(); x.oku(ornek("bellek")) && x.anilar.joinToString("\n") { "${it.z} ${it.isi} ${it.yer} ${it.etiket} ${it.olay} ${it.secili} ${it.v.contentHashCode()} ${it.ozet.contentHashCode()}" } == String(ornek("bellek.ozet")) && x.yaz(x.anilar[0].hafta)!!.contentEquals(ornek("bellek")) }
    sina("4.8 akışı: aynı satırlar, yeniden yazılınca aynı bayt") { val a = Akis.oku(ornek("akis"))!!; a.n == 3_000 && a.yaz().contentEquals(ornek("akis")) && a.asil(2_999) == 2_999 }
    sina("4.8 öğrencisi: model ve kayıt açılıyor, karar aynı") { val o = OgrenciModeli.oku(ornek("ogrenci"))!!; val k = OgrenciKaydi.oku(ornek("kayit"))!!; val y = String(ornek("ogrenci.karar")).split(' ').map { Float.fromBits(it.toInt()) }; OgrenciYargici(o) { null }.karar(k)!!.let { it.l == y[0] && it.pay == y[1] } }
}

internal fun buyukVeri() {}

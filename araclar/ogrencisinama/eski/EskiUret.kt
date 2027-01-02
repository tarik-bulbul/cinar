package ogrenci

import com.tarikbulbul.cinar.cekirdek.AgEgitimi
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.OgrenciEgitimi
import com.tarikbulbul.cinar.cekirdek.OgrenciYargici
import java.io.File
import java.util.zip.GZIPOutputStream

// ornek48 klasörünü üretir. 4.8 kaynağıyla (a53b440) derlenip bir kez çalıştırıldı, olağan sınamada derlenmez. Yapay veri.
fun main(a: Array<String>) {
    val k = File(a[0]).also { it.mkdirs() }; fun yaz(ad: String, m: ByteArray) = File(k, "$ad.gz").outputStream().let { o -> GZIPOutputStream(o).use { it.write(m) } }
    fun kararlar(m: AgModeli) = agSorulari().joinToString("\n") { (p, i, y) -> m.karar(p, i, y, null).let { "${it.l.toRawBits()} ${it.pay.toRawBits()} ${it.tanidik.toRawBits()} ${it.uyum.toRawBits()}" } }.toByteArray()
    val (b, q) = agVerisi()
    val tam = AgEgitimi.egit(b, q, null, true, AG_SIMDI, isParcacigi = 3).also { println("tam ${it.neden} ${it.sure} ms") }.model!!
    yaz("model", tam.yaz()); yaz("model.karar", kararlar(tam))
    val ince = AgEgitimi.egit(b, q, AgModeli.oku(tam.yaz()), false, AG_SIMDI + GUN, isParcacigi = 3).also { println("ince ${it.neden} ${it.sure} ms") }.model!!
    yaz("ince.karar", kararlar(ince))
    val kucuk = agBellegi(3, 1, 2); val h = kucuk.anilar[0].hafta; yaz("bellek", kucuk.yaz(h)!!); yaz("akis", agAkisi(4, 9, 1).yaz())
    yaz("bellek.ozet", (kucuk.anilar.filter { it.hafta == h }.joinToString("\n") { "${it.z} ${it.isi} ${it.yer} ${it.etiket} ${it.olay} ${it.secili} ${it.v.contentHashCode()} ${it.ozet.contentHashCode()}" }).toByteArray())
    val v = veri(4); val o = OgrenciEgitimi.egit(OgrenciEgitimi.Girdi(v.yanitlar, v.kayitlar) { v.yumusak }, T0 + 10 * GUN, null, OgrenciEgitimi.Ara(null) {}) { false }.model!!
    val kk = v.kayitlar[1].kesit(700, 760); yaz("ogrenci", o.yaz()); yaz("kayit", kk.yaz()); val y = com.tarikbulbul.cinar.cekirdek.OgrenciKaydi.oku(kk.yaz())!!
    yaz("ogrenci.karar", OgrenciYargici(o) { null }.karar(y)!!.let { "${it.l.toRawBits()} ${it.pay.toRawBits()}" }.toByteArray())
}

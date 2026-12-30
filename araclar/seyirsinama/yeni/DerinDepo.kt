package sinama

import android.content.Context
import com.tarikbulbul.cinar.AgDeposu
import com.tarikbulbul.cinar.AkisDeposu
import com.tarikbulbul.cinar.Ayarlar
import com.tarikbulbul.cinar.Etiketleyici
import com.tarikbulbul.cinar.OgrenciKati
import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.AkisDosyasi
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import java.io.File
import java.util.concurrent.Executors
import kotlin.random.Random

// Derin ağın ve öğrencinin depoları: gerçek dosyalar, gerçek OgrenciKati. Sayılar yapaydır.

private const val Z0 = 20_500L * GUN
private fun duyu(r: Random, d: Boolean) = FloatArray(Duyu.BOY) { 0.2f + 0.2f * r.nextFloat() }.also { if (d) it[Duyu.NESNE] += 0.4f }
private fun akis(r: Random, d: Boolean) = List(5) { FloatArray(Akis.KANAL) { k -> r.nextFloat() * 0.3f + if (d && k < 4) 0.4f else 0f }.also { it[Akis.YOK] = 0f } }
private fun kayit(z: Long, n: Int, isi: Int = 1, yer: Int = 1) = OgrenciKaydi(isi, yer).also { k -> val r = Random(z); val v = duyu(r, false); val a = akis(r, false); repeat(n) { k.ekle(Duyu.Satir(z + it * 1000L, v, null), a) } }
private fun kok() = File.createTempFile("derin", "").also { it.delete(); it.mkdirs() }

/** Öğrencinin uygulama tarafı. Aynı klasörle ikinci kez kurulunca uygulama yeniden açılmış olur. */
private class Sinif(val kok: File, val ayar: Ayarlar = Ayarlar()) {
    private fun is1() = Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }
    private val yazan = is1(); private val agci = is1(); private val ogrenen = is1(); private val kilit = Any()
    val depo = AgDeposu(File(kok, "ag")); val akislar = AkisDeposu(File(kok, "ileri"))
    val kati = OgrenciKati(Context(), ayar, depo, Etiketleyici(depo, ogrenen, kilit) { false }, yazan, agci, kilit, { i, y -> akislar.varMi(i, y) }) { false }
    init { kati.yukle(); bekle() }
    fun bekle() { yazan.submit {}.get(); var n = 0; while (kati.egitiyor && n++ < 6_000) Thread.sleep(10); yazan.submit {}.get() }
    fun olaylar(tur: String) = depo.ogrenciOlaylari().filter { it.substringBefore(' ') in tur.map(Char::toString) }
    fun dosyalar(tur: String) = File(kok, "ag/o").list()!!.filter { it.startsWith(tur) }
    var z = Z0; val r = Random(5)
    fun saniye(a: Akis, d: Boolean) { val s = akis(r, d); for (v in s) a.ekle(v, a.n == 0); kati.ileriSatir(Duyu.Satir(z, duyu(r, d), null), s, a.n); z += 1000 }
}

fun derinDepo() {
    sina("öğrenci sınırı: boş yerin onda biri, en çok 4 GB") { AgDeposu.ogrenciSiniri(9L shl 30, 1L shl 30) == 1L shl 30 && AgDeposu.ogrenciSiniri(200L shl 30, 0) == 4L shl 30 }
    sina("öğrenci kayıtları: yer darsa eskisi gibi en az 24 ölçüm, 16 serbest, 16 ileri, 600 yanıt, hepsi en yeniler") { val k = kok(); val d = AgDeposu(k)
        for ((t, n) in listOf('g' to 40, 'k' to 30, 'i' to 20, 'y' to 640)) for (i in 0 until n) d.ogrenciKayitYaz(t, kayit(Z0 + i * GUN, 30)); val hepsi = File(k, "o").list()!!.size
        AgDeposu::class.java.getDeclaredMethod("ogrenciYerAc", Long::class.java).also { it.isAccessible = true }.invoke(d, 0L); val l = File(k, "o").list()!!.groupBy { it[0] }
        hepsi == 730 && l.mapValues { it.value.size } == mapOf('g' to 24, 'k' to 16, 'i' to 16, 'y' to 600) && l.all { (t, q) -> q.maxOf { it.split('_')[1].toLong() } == Z0 + ((mapOf('g' to 40, 'k' to 30, 'i' to 20, 'y' to 640)[t]!!) - 1) * GUN + 29_000 } }
    sina("öğrenci eğitimi: kayıtlar belleğe sığacak kadar, en yeni ve eski günler birlikte") { val d = AgDeposu(kok()); for (i in 0 until 60) d.ogrenciKayitYaz('k', kayit(Z0 + i * GUN, 300)); for (i in 0 until 60) d.ogrenciKayitYaz('g', kayit(Z0 + i * GUN + GUN / 2, 300))
        val l = d.ogrenciOturumlari(6_000); val g = l.map { (it.zaman(0) - Z0) / GUN }; println("         ${l.sumOf { it.n }} satır, günler ${g.sorted().distinct()}"); val hepsi = d.ogrenciOturumlari(40_000).size
        l.sumOf { it.n } in 4_500..6_300 && g.max() == 59L && g.min() < 12 && g.count { it in 12..45 } >= 3 && hepsi == 120 }
    sina("ileri kayıt: eklenen bölüm geri alınınca dosya eskisi, silinince hiç yok") { val d = AkisDeposu(kok()); val a = YapayKisi(1, 0.4f).ileri(1, 12, 3); val b = YapayKisi(2, 0.4f).ileri(2, 12, 3)
        val (s0, n0) = d.egitimEkle(1, 1, a); val (s1, n1) = d.egitimEkle(1, 1, b); val iki = d.egitim(1, 1, AkisDosyasi.TAVAN)!!.n; d.egitimGeri(1, 1, s1); val bir = d.egitim(1, 1)!!.n; d.egitimGeri(1, 1, s0); s0 == 0L && n0 == 0 && n1 == a.n && iki == a.n + b.n && bir == a.n && !d.varMi(1, 1) }
    ileriOgrenci()
}

private fun ileriOgrenci() {
    var s = Sinif(kok()); val a = Akis(); val eskiSatir = "y ${Z0 - GUN} ${Z0 - GUN + 59_000} 1 1 1.0 -0.5"; s.depo.ogrenciOlayYaz(listOf(eskiSatir, "n ${Z0 - GUN} ${Z0 - GUN + 90_000} 1 1 0.92 NaN", "bozuk satır"))
    s = Sinif(s.kok, s.ayar); s.kati.ileriBasla(1, 1, false); repeat(400) { s.saniye(a, false) }; s.kati.ileriSakla(); repeat(40) { s.saniye(a, false) }; s.kati.ileriBirak(false); s.bekle()
    // Uygulama kapandı: akış son kayda döner, saniyelik kayıt ona uyar.
    s = Sinif(s.kok, s.ayar).also { q -> q.z = s.z + 600_000 }; val yari = Akis.oku(a.kopya().also { it.geriAl(200) }.yaz())!!; s.kati.ileriBasla(1, 1, true); s.bekle()
    repeat(200) { s.saniye(yari, false) }; repeat(4) { val b = yari.n; repeat(60) { s.saniye(yari, true) }; yari.araliklar.add(Akis.Aralik(b, yari.n, true, Ad.ADIM, false)) }; yari.araliklar.add(Akis.Aralik(500, 620, false, Ad.DAGILMA, true))
    val (_, ilk) = s.akislar.egitimEkle(1, 1, yari); s.kati.ileriBitir(yari); s.bekle()
    sina("ileri eğitim: 4.8 olayları duruyor, bölümler ayrı türde örnek oluyor, yarım kalan kayıt sürüyor") { val o = s.olaylar("id"); println("         ${o.size} örnek, dosya ${s.dosyalar("i_")}"); val k = OgrenciKaydi.oku(s.depo.let { com.tarikbulbul.cinar.cekirdek.Saglama.al(File(s.kok, "ag/o/" + s.dosyalar("i_").single()).readBytes())!! })
        eskiSatir in s.olaylar("y") && s.olaylar("n").size == 1 && o.size >= 10 && o.count { it.startsWith("d ") } == 1 && o.first { it.startsWith("d ") }.endsWith(" 1.0") && o.filter { it.startsWith("i ") }.all { it.endsWith(" 0.6") } && s.dosyalar("yarim").isEmpty() && k!!.n == 840 }
    sina("ileri eğitim: hareket modelinin çelişkili bulduğu gösteri az öğretiyor, etiketi aynı") { val b = yari.araliklar.first { it.ad == Ad.ADIM }.b; val bak = List(4) { ilk + b + 60 + it * 50 }; val once = s.olaylar("id"); s.kati.ileriCelisen(ilk, bak.toSet(), bak.toSet()); s.bekle(); val o = s.olaylar("id")
        val d = o.indices.filter { o[it] != once[it] }; d.size == 1 && o[d[0]].endsWith(" 0.3") && o[d[0]].substringBeforeLast(' ') == once[d[0]].substringBeforeLast(' ') }
    val r = Random(3); var no = 0
    fun yanitlar(gun: Int) { for (g in 0 until gun) for (h in 0 until 8) { val d = h % 2 == 0; val z = Z0 + (g + 2) * GUN + h * 600_000L + no++; repeat(60) { s.kati.satir(Duyu.Satir(z + it * 1000L, duyu(r, d), null), akis(r, d), 1, 1, true, false) }; s.kati.yanit(z + 5_000, z + 59_000, if (d) Etiket.DAGILMA else Etiket.ODAK, 0f, 1, 1) } }
    yanitlar(6); s.bekle(); s.kati.bak(Z0 + 20 * GUN, false); s.bekle(); val j = s.kati.json()
    sina("ileri eğitim: öğrenci eğitiliyor, sınavda yalnız doğal yanıtlar sayılıyor") { println("         $j"); j!!.getJSONArray("odak").getInt(1) + j.getJSONArray("dagilma").getInt(1) == 48 }
    s.kati.ileriGeri(); s.bekle()
    sina("ileri eğitim geri alınınca örnekleri ve kaydı gidiyor, yanıtlar ve yönergeler kalıyor") { s.olaylar("id").isEmpty() && s.dosyalar("i_").isEmpty() && s.olaylar("y").size == 49 && s.olaylar("n").size == 1 }
    s.kati.ileriBasla(1, 1, false); val c = Akis(); s.z = Z0 + 30 * GUN; repeat(200) { s.saniye(c, false) }; s.kati.ileriBitir(c); s.kati.ileriBasla(1, 2, false); val e = Akis(); repeat(200) { s.saniye(e, false) }; s.kati.ileriBitir(e); s.bekle(); val iki = s.dosyalar("i_").size; s.kati.ileriSil(1, 1); s.bekle()
    sina("ileri eğitim silinince yalnız o açınınki gidiyor") { iki == 2 && s.dosyalar("i_").single().endsWith("_1_2") && s.olaylar("id").all { it.split(' ')[4] == "2" } }
    s.kati.cikar(1, 2, false); s.bekle(); sina("serbest eğitimin silinmesi ileri eğitime dokunmuyor, işin silinmesi hepsini siliyor") { val var1 = s.dosyalar("i_").size == 1; s.kati.cikar(1, null, true); s.bekle(); var1 && s.dosyalar("i_").isEmpty() && s.depo.ogrenciOlaylari().none { it.isNotBlank() && it.startsWith("y") || it.startsWith("i") } }
}

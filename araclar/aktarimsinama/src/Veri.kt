package sinama

import com.tarikbulbul.cinar.AgDeposu
import com.tarikbulbul.cinar.AkisDeposu
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Blok
import com.tarikbulbul.cinar.cekirdek.Hafiza
import com.tarikbulbul.cinar.cekirdek.Hece
import com.tarikbulbul.cinar.cekirdek.HeceKaydi
import com.tarikbulbul.cinar.cekirdek.Karne
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.SeyirEtiketi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import kotlin.random.Random

fun gecici(): File = Files.createTempDirectory("aktarim").toFile().also { it.deleteOnExit() }

/** Klasördeki bütün dosyalar, göreli ad → içerik. Karşılaştırma bayt baytadır. */
fun icerik(k: File): Map<String, List<Byte>> = k.walkTopDown().filter { it.isFile }.associate { it.toRelativeString(k).replace(File.separatorChar, '/') to it.readBytes().toList() }

fun akis(tohum: Int, n: Int): Akis { val r = Random(tohum); val a = Akis(); repeat(n) { i -> a.ekle(FloatArray(Akis.KANAL) { r.nextFloat() }, i == 0) }; return a }

/** Bir tabletin ağ ve akış klasörleri, uygulamanın kendi depolarıyla yazılır. z: bu tabletin kayıtlarını ayıran saat. */
fun egitimKur(kok: File, isi: Int, yer: Int, z: Long, tohum: Int) {
    val ag = AgDeposu(File(kok, "ag")); val ileri = AkisDeposu(File(kok, "ileri"))
    val r = Random(tohum)
    val b = Bellek()
    for (i in 0 until 3) b.ekle(z + i, isi, yer, i % 2, false, List(Akis.PENCERE) { FloatArray(Akis.KANAL) { r.nextFloat() } })
    ag.bellekYaz(b.degisen.associateWith { b.yaz(it) })
    ag.arsivEkle(List(5) { HeceKaydi(z + it * 1_000, z, 0, isi, yer, 10, -1, FloatArray(Hece.D) { r.nextFloat() }) })
    ag.etiketYaz(listOf(SeyirEtiketi(z, 1, 0, z, isi, yer, 0, false)))
    ag.karneYaz(Karne().also { it.ekle(Karne.Not(z, true, 1, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f)) }.yaz())
    ag.kurulYaz(Kurul().also { it.ekle(Kurul.not(z, true, 1, FloatArray(17) { 0.25f }, intArrayOf(1, -1, 2, isi, 0))) }.yaz())
    for (tur in listOf('k', 'y')) ag.ogrenciKayitYaz(tur, OgrenciKaydi(isi, yer).also { k -> for (i in 0 until 30) k.ekle(z + i * 1_000L, null, null, null) })
    ag.ogrenciOlayYaz(listOf("y $z ${z + 500} $isi $yer 0.9 NaN"))
    ileri.egitimYaz(isi, yer, akis(tohum, 300))
    ileri.serbestYaz(isi, yer, akis(tohum + 1, 200))
}

/** Bir kalıcı eğitim metni: n çalışma bloğu. */
fun hafiza(alan: Int, vararg saat: Long, tur: Blok.Tur = Blok.Tur.OLCUM): String = Hafiza().also { h ->
    for (s in saat) h.bloklar.add(Blok(tur, alan, null, null, FloatArray(Hafiza.OLCUM) { s.toFloat() % 7 }, null, null, null, true, 1, 1, 1L, s, null))
}.yaz()

fun isJson(id: Int, ad: String, vararg alan: Pair<Int, String>): JSONObject = JSONObject().put("id", id).put("ad", ad)
    .put("alanlar", JSONArray().also { a -> alan.forEach { a.put(JSONObject().put("id", it.first).put("ad", it.second)) } })
fun yerJson(id: Int, ad: String, govde: Int): JSONObject = JSONObject().put("id", id).put("ad", ad).put("govde", govde)

/** yedek.json biçiminde bir döküm. */
fun dokum(isler: List<JSONObject>, yerler: List<JSONObject>, hafizalar: List<Triple<Int, Int, String>> = emptyList(), birincil: Int = 0): JSONObject {
    val j = JSONObject().put("program", "cinar").put("surum", 4).put("tercihler", JSONObject())
    j.put("isler", JSONObject().put("taban", "2").put("isler", JSONArray(isler)).put("yerler", JSONArray(yerler)).put("birincil", birincil)
        .put("hafiza", JSONArray().also { a -> hafizalar.forEach { a.put(JSONObject().put("is", it.first).put("yer", it.second).put("veri", it.third)) } }))
    for (k in listOf("egitim", "yanitlar", "derin", "dakikalar", "odaklar", "uyarilar", "dilimler", "oturumlar", "oturumDakikalari")) j.put(k, JSONArray())
    return j
}

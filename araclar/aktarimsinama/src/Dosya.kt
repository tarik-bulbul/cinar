package sinama

import com.tarikbulbul.cinar.EgitimAktarim
import com.tarikbulbul.cinar.cekirdek.EgitimZip
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Örnek bir tablet: eğitim klasörleri ve dosyaya girmemesi gerekenler. */
fun ornekTablet(): File = gecici().also { k ->
    egitimKur(k, 1, 1, 1_700_000_000_000L, 1)
    File(k, "ag/model").writeBytes(ByteArray(200_000) { (it * 31).toByte() })
    File(k, "foto").mkdirs(); File(k, "foto/1_1.f").writeBytes(ByteArray(3 shl 20) { (it % 251).toByte() })
    File(k, "yenitur/alt").mkdirs(); File(k, "yenitur/alt/dosya").writeText("sonradan eklenen tür")
}

fun dosyaYap(kok: File, yedek: JSONObject = dokum(listOf(isJson(1, "Genel", 1 to "Tablet")), listOf(yerJson(1, "Önde", 0))), kapsam: String = "tam"): ByteArray =
    ByteArrayOutputStream().also { EgitimAktarim.disaAktar(it, JSONObject().put("surum", "s").put("kapsam", kapsam), yedek, kok) }.toByteArray()

private fun acilir(m: ByteArray, sinir: EgitimZip.Sinir = EgitimZip.Sinir()): Boolean =
    try { EgitimZip.ac(m.inputStream(), gecici(), { Long.MAX_VALUE }, sinir); true } catch (e: EgitimZip.Hata) { false }

private fun zip(vararg girdi: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { b -> ZipOutputStream(b).use { z -> for ((ad, m) in girdi) { z.putNextEntry(ZipEntry(ad)); z.write(m.toByteArray()); z.closeEntry() } } }.toByteArray()

fun dosyaSinamalari() {
    val k = ornekTablet()
    for (f in listOf("ag/ara", "ag/ogrenciara", "ag/model.yeni", "ileri/yarim", "ileri/a_1_1.yeni", "hata.txt")) File(k, f).writeText("girmez")
    File(k, "ag/model").writeBytes(com.tarikbulbul.cinar.cekirdek.Saglama.koy(ByteArray(200_000) { (it * 31).toByte() }))
    File(k, "ileri/s_1_1").setLastModified(1_700_000_123_000L)
    val yedek = dokum(listOf(isJson(1, "Genel", 1 to "Tablet")), listOf(yerJson(1, "Önde", 0)), listOf(Triple(1, 1, hafiza(1, 10, 20))))
    val m = dosyaYap(k, yedek)

    sina("gidiş dönüş bayt bayt; yeni dosya türleri de girer, yarım ve ara dosyalar girmez") {
        val h = gecici(); EgitimZip.ac(m.inputStream(), h, { Long.MAX_VALUE })
        val beklenen = icerik(k).filterKeys { it !in listOf("ag/ara", "ag/ogrenciara", "ag/model.yeni", "ileri/yarim", "ileri/a_1_1.yeni", "hata.txt") }
        icerik(File(h, "dosya")) == beklenen && "yenitur/alt/dosya" in beklenen && "ag/o/olaylar" in beklenen && File(h, "yedek.json").readText() == yedek.toString() &&
            JSONObject(File(h, "surum.json").readText()).getInt("bicim") == EgitimAktarim.BICIM
    }
    sina("dosyanın değişme anı korunur (serbest kaydın yaşı)") {
        val h = gecici(); EgitimZip.ac(m.inputStream(), h, { Long.MAX_VALUE }); Math.abs(File(h, "dosya/ileri/s_1_1").lastModified() - 1_700_000_123_000L) < 2_000
    }
    sina("sağlaması tutmayan ağ dosyası alınmaz ve bildirilir") {
        val q = ornekTablet(); File(q, "ag/model").writeBytes(com.tarikbulbul.cinar.cekirdek.Saglama.koy(ByteArray(100)).also { it[3] = 9 })
        val o = ByteArrayOutputStream(); val bozuk = EgitimAktarim.disaAktar(o, JSONObject(), yedek, q)
        bozuk == listOf("ag/model") && acilir(o.toByteArray())
    }
    sina("tek biti değişen dosya açılmaz") {
        var reddedilen = 0; val n = 60
        for (i in 0 until n) { val q = m.copyOf(); val yer = (q.size - 200L) * i / n; q[yer.toInt() + 40] = (q[yer.toInt() + 40].toInt() xor 4).toByte()
            // Zip başlığındaki zaman gibi içeriği değiştirmeyen bitler açılabilir; o zaman içerik aynı kalmalı.
            val h = gecici(); try { EgitimZip.ac(q.inputStream(), h, { Long.MAX_VALUE }); if (icerik(File(h, "dosya")) != icerik(gecici().also { g -> EgitimZip.ac(m.inputStream(), g, { Long.MAX_VALUE }) }.resolve("dosya"))) return@sina false } catch (e: EgitimZip.Hata) { reddedilen++ }
        }
        reddedilen > n * 3 / 4
    }
    // Zip'in sondaki dizini okunmaz: ondan önceki her kesik veri eksiğidir ve reddedilmelidir.
    val dizin = java.nio.ByteBuffer.wrap(m, m.size - 22 + 16, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt()
    sina("yarım dosya açılmaz (her kesme boyunda)") { (0..40).none { acilir(m.copyOf((dizin - 1L).times(it).div(40).toInt())) } && (1..60).none { acilir(m.copyOf(dizin - it)) } }
    sina("listesi olmayan dosya açılmaz") { !acilir(zip("surum.json" to "{}", "yedek.json" to "{}")) }
    sina("zip dışına çıkan ad reddedilir, hiçbir şey dışarı yazılmaz") {
        val ust = gecici()
        listOf("dosya/../../kacak", "dosya/ag/../../../kacak", "../kacak", "/tmp/kacak", "dosya/ag\\..\\..\\kacak", "dosya/kacak").all { ad ->
            val hedef = File(ust, "a/b")
            val red = try { EgitimZip.ac(zip(ad to "x").inputStream(), hedef, { Long.MAX_VALUE }); false } catch (e: EgitimZip.Hata) { e.message == "Dosyada geçersiz ad var" }
            red && ust.walkTopDown().none { it.name == "kacak" }
        }
    }
    sina("boyut ve yer sınırı") {
        !acilir(m, EgitimZip.Sinir(toplam = 1L shl 20)) && !acilir(m, EgitimZip.Sinir(tekDosya = 1L shl 20)) && !acilir(m, EgitimZip.Sinir(girdi = 3)) &&
            try { EgitimZip.ac(m.inputStream(), gecici(), { 1_000L }); false } catch (e: EgitimZip.Hata) { e.message == "Depolamada yer yok" }
    }
}

package sinama

import com.tarikbulbul.cinar.GeriYukleme
import com.tarikbulbul.cinar.cekirdek.EgitimZip
import com.tarikbulbul.cinar.cekirdek.KlasorDegisimi
import org.json.JSONObject
import java.io.File

private fun tablet(): File = gecici().also { k -> egitimKur(k, 2, 3, 1_800_000_000_000L, 7); File(k, "baska").mkdirs(); File(k, "baska/x").writeText("x"); File(k, "hata.txt").writeText("h")
    File(k, "ag/model").writeText("eldeki model"); File(k, "foto").mkdirs(); File(k, "foto/eski").writeText("f") }

/** Dosyaya giren klasörler. */
private fun egitim(k: File) = icerik(k).filterKeys { it.substringBefore('/') in listOf("ag", "ileri", "foto", "yenitur") }

fun geriYuklemeSinamalari() {
    val kaynak = gecici().also { egitimKur(it, 1, 1, 1_700_000_000_000L, 1); File(it, "yenitur").mkdirs(); File(it, "yenitur/y").writeText("yeni") }
    val yedek = dokum(listOf(isJson(1, "Genel", 1 to "Tablet")), listOf(yerJson(1, "Önde", 0)), listOf(Triple(1, 1, hafiza(1, 10))))
    val m = dosyaYap(kaynak, yedek)

    sina("bozuk, yarım ya da daha yeni dosya eldekine dokunmaz") {
        val k = tablet(); val once = icerik(k); val g = GeriYukleme(gecici(), k)
        val yeniBicim = gecici().let { h -> val o = java.io.ByteArrayOutputStream(); EgitimZip.Yazici(o).use { y -> y.ekle("surum.json", """{"program":"cinar","bicim":99}""".toByteArray()); y.ekle("yedek.json", yedek.toString().toByteArray()); y.bitir() }; o.toByteArray() }
        val bozukVeri = dosyaYap(kaynak, JSONObject().put("isler", JSONObject().put("isler", 3)))
        listOf(m.copyOf(m.size / 2), ByteArray(500) { 1 }, yeniBicim, bozukVeri).all { q -> try { g.ac(q.inputStream()); false } catch (e: EgitimZip.Hata) { true } } && icerik(k) == once && !g.bekliyor
    }
    sina("Değiştir: klasörler dosyadakiler olur; bilinmeyen klasör ve kök dosyalar durur") {
        val k = tablet(); val alan = gecici(); val g = GeriYukleme(alan, k)
        g.degistir(g.ac(m.inputStream())); var veri: JSONObject? = null; g.tamamla { veri = it }
        val v = veri!!
        egitim(k) == egitim(kaynak) && File(k, "baska/x").readText() == "x" && File(k, "hata.txt").readText() == "h" && !File(k, "foto").exists() && !g.bekliyor && !alan.exists() &&
            v.getJSONArray("sil").toString().let { "hafiza" in it && "dakika" in it } && v.getBoolean("haritaSil") && v.has("dakikalar")
    }
    sina("yalnız eğitim dosyası geçmiş kayıtlara dokunmaz") {
        val k = tablet(); val g = GeriYukleme(gecici(), k)
        g.degistir(g.ac(dosyaYap(kaynak, yedek, "egitim").inputStream())); var v = JSONObject(); g.tamamla { v = it }
        v.getJSONArray("sil").toString() == """["yanit","egitim","hafiza"]""" && !v.has("dakikalar") && !v.has("dilimler")
    }
    sina("veri yazılamazsa eski klasörler bayt bayt geri gelir") {
        val k = tablet(); val once = icerik(k); val g = GeriYukleme(gecici(), k)
        g.degistir(g.ac(m.inputStream()))
        val hata = try { g.tamamla { throw IllegalStateException("veritabanı") }; false } catch (e: IllegalStateException) { true }
        hata && icerik(k) == once && !g.bekliyor
    }
    sina("klasörler konup veri yazılmadan kapanırsa açılışta tamamlanır") {
        val k = tablet(); val alan = gecici()
        GeriYukleme(alan, k).let { g -> g.degistir(g.ac(m.inputStream())); g.klasorleriKoy() }
        val g = GeriYukleme(alan, k); var yazildi = false
        val bekliyordu = g.bekliyor; g.klasorleriKoy(); g.tamamla { yazildi = true }
        bekliyordu && yazildi && egitim(k) == egitim(kaynak) && !g.bekliyor
    }
    sina("klasör değişimi yarıda kalırsa sürer; geri alınabilir") {
        val kok = gecici(); val yeni = gecici(); val eski = gecici().resolve("e")
        for (d in listOf("ag", "ileri", "foto")) { File(kok, d).mkdirs(); File(kok, "$d/e").writeText("eski $d") }
        for (d in listOf("ag", "ileri")) { File(yeni, d).mkdirs(); File(yeni, "$d/y").writeText("yeni $d") }
        val once = icerik(kok); val adlar = listOf("ag", "ileri", "foto"); val var_ = setOf("ag", "ileri")
        // ag taşınmış, ileri'nin eskisi kenara alınmış ama yenisi konmamış.
        KlasorDegisimi.uygula(kok, yeni, eski, listOf("ag"), var_); File(kok, "ileri").renameTo(File(eski, "ileri"))
        KlasorDegisimi.uygula(kok, yeni, eski, adlar, var_); KlasorDegisimi.uygula(kok, yeni, eski, adlar, var_)
        val tam = icerik(kok).keys == setOf("ag/y", "ileri/y")
        KlasorDegisimi.geriAl(kok, yeni, eski, adlar, var_)
        tam && icerik(kok) == once
    }
}

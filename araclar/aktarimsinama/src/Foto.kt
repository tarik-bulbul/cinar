package sinama

import com.tarikbulbul.cinar.cekirdek.EgitimBirlesimi
import com.tarikbulbul.cinar.cekirdek.FotoDeposu
import com.tarikbulbul.cinar.cekirdek.Kare
import com.tarikbulbul.cinar.cekirdek.KimlikEsleme
import java.io.File

private fun olcu(n: Int) = FloatArray(Kare.ADET) { if (it == 13) 0f else ((n * 37 + it * 11) % 101) / 7f }
private fun yaz(kok: File, isi: Int, yer: Int, nolar: IntRange) = FotoDeposu(File(kok, "foto")).let { d ->
    val k = d.al(isi, yer); for (n in nolar) k.ekle(olcu(n), null, n % 2 == 0, true, 1_000_000L * n); check(d.yaz(isi, yer, k)) }
private fun say(kok: File, isi: Int, yer: Int) = FotoDeposu(File(kok, "foto")).al(isi, yer).toplam

fun fotoSinamalari() {
    sina("üstüne ekleme fotoğrafları doğru işe ve açıya taşır, bilineni yinelemez") {
        val a = gecici(); val b = gecici()
        yaz(a, 1, 1, 0 until 40); yaz(b, 4, 2, 20 until 70); yaz(b, 1, 2, 100 until 130)
        val e = KimlikEsleme(mapOf(4 to 1, 1 to 5), mapOf(2 to 1))
        val s = EgitimBirlesimi.birlestir(b, a, e)
        val ilk = say(a, 1, 1) == 70 && say(a, 5, 1) == 30 && s.eklenen == 60 && s.atlanan.isEmpty()
        val t = EgitimBirlesimi.birlestir(b, a, e)
        ilk && t.eklenen == 0 && say(a, 1, 1) == 70 && say(b, 4, 2) == 50
    }
    sina("bozuk fotoğraf dosyası eldekine dokunmaz, bildirilir") {
        val a = gecici(); val b = gecici(); yaz(a, 1, 1, 0 until 40)
        File(b, "foto").mkdirs(); File(b, "foto/f_1_1").writeBytes(ByteArray(500) { 7 })
        val s = EgitimBirlesimi.birlestir(b, a, KimlikEsleme(mapOf(1 to 1), mapOf(1 to 1)))
        say(a, 1, 1) == 40 && "fotoğraflar" in s.atlanan
    }
}

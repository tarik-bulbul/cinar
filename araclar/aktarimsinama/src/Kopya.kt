package sinama

import com.tarikbulbul.cinar.cekirdek.SurumKopyasi
import java.io.File

fun kopyaSinamalari() {
    val veri = gecici(); egitimKur(veri, 1, 1, 1_700_000_000_000L, 1); File(veri, "hata.txt").writeText("h")
    val vt = gecici(); File(vt, "cinar.db").writeBytes(ByteArray(100_000) { it.toByte() }); File(vt, "cinar.db-wal").writeText("wal")
    val kaynaklar = listOf("files" to veri, "databases" to vt)

    sina("ilk açılışta bütün kayıtlar bayt bayt kopyalanır, aynı sürümde yeniden yazılmaz") {
        val kok = gecici()
        val tamam = SurumKopyasi.al(kok, 21, kaynaklar)
        val h = File(kok, "surum-oncesi-21")
        val ayni = icerik(File(h, "files")) == icerik(veri) && icerik(File(h, "databases")) == icerik(vt)
        File(h, "files/hata.txt").writeText("ilk")
        tamam && ayni && SurumKopyasi.al(kok, 21, kaynaklar) && File(h, "files/hata.txt").readText() == "ilk"
    }
    sina("yalnız son iki kopya durur; hepsi silinebilir") {
        val kok = gecici(); File(kok, "baska").writeText("x")
        for (k in 20L..23L) SurumKopyasi.al(kok, k, kaynaklar)
        val kalan = SurumKopyasi.kopyalar(kok).map { it.name }.toSet()
        SurumKopyasi.hepsiniSil(kok)
        kalan == setOf("surum-oncesi-22", "surum-oncesi-23") && kok.list()!!.toList() == listOf("baska")
    }
    sina("yer yetmezse kopya kalmaz, false döner; sonra yeniden alınır") {
        val kok = gecici(); var gunluk = 0
        val ilk = SurumKopyasi.al(kok, 21, kaynaklar, { 1_000L }) { _, _ -> gunluk++ }
        !ilk && gunluk == 1 && kok.list()!!.isEmpty() && SurumKopyasi.al(kok, 21, kaynaklar) && File(kok, "surum-oncesi-21/files").isDirectory
    }
    sina("yarıda kalan kopya temizlenir, bitmiş sayılmaz") {
        val kok = gecici(); File(kok, "surum-oncesi-21.ara/files").mkdirs(); File(kok, "surum-oncesi-21.ara/files/yarim").writeText("y")
        SurumKopyasi.al(kok, 21, kaynaklar) && !File(kok, "surum-oncesi-21.ara").exists() && !File(kok, "surum-oncesi-21/files/yarim").exists()
    }
    sina("yazılamazsa kısmi kopya kalmaz") {
        val kok = gecici(); val kirik = gecici(); File(kirik, "a").writeText("a"); File(kirik, "b").apply { writeText("b"); setReadable(false) }
        val r = SurumKopyasi.al(kok, 21, listOf("files" to kirik))
        // Yönetici hesabında okuma izni kaldırılamaz; o zaman kopya tam olur.
        if (File(kirik, "b").canRead()) r else !r && kok.list()!!.isEmpty()
    }
    sina("kayıt yoksa kopya açılmaz") { val kok = gecici(); SurumKopyasi.al(kok, 21, listOf("files" to gecici())) && kok.list()!!.isEmpty() }
}

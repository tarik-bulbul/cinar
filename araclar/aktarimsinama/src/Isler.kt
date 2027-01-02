package sinama

import com.tarikbulbul.cinar.AkisDeposu
import com.tarikbulbul.cinar.Ayarlar
import com.tarikbulbul.cinar.Depo
import com.tarikbulbul.cinar.Isler
import java.io.File

fun isSinamalari() {
    fun kur(a: Ayarlar, d: Depo) = Isler(a, d, AkisDeposu(File(gecici(), "ileri")), com.tarikbulbul.cinar.cekirdek.FotoDeposu(File(gecici(), "foto")))
    fun tablet(): Triple<Ayarlar, Depo, Isler> {
        val a = Ayarlar(); val d = Depo(); val i = kur(a, d)
        i.sec(i.ekle("Fizik").id); i.alanEkle("Defter"); i.yerEkle(0f); i.yerEkle(60f)
        a.sakla("harita_${i.secili.id}_1_1", "harita"); d.hafizaYaz(i.secili.id, 1, hafiza(1, 5))
        return Triple(a, d, kur(a, d))
    }
    sina("tek dosyanın iş ve açı bölümü yazılınca aynı işler kurulur; numara geri gitmez") {
        val (_, d, i) = tablet(); val j = i.yedekYalin()
        val a2 = Ayarlar(); val d2 = Depo(); a2.sakla("sonIsNo", "40")
        d2.h.putAll(d.h); Isler.aktarimYaz(a2, j); val r = kur(a2, d2)
        r.liste.map { it.id to it.ad } == i.liste.map { it.id to it.ad } && r.yerler.map { it.id to it.ad } == i.yerler.map { it.id to it.ad } && r.secili.id == i.secili.id &&
            a2.oku("harita_${i.secili.id}_1_1") == "harita" && r.ekle("Yeni").id == 41 && r.yedekYalin().getJSONArray("hafiza").length() == 1
    }
    sina("eski yedeğin iş bölümü eskisi gibi yüklenir") {
        val (_, _, i) = tablet(); val eski = i.yedek()
        val r = kur(Ayarlar(), Depo()); r.yukle(eski)
        r.liste.map { it.ad } == i.liste.map { it.ad } && r.hafiza(i.secili.id, 1)!!.bloklar.size == 1
    }
}

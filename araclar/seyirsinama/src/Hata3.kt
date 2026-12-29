package sinama

import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli

fun hata3() {
    val k = YapayKisi(7, 0.2f); val ileri = ileriDizileri(k.ileri(7), 1, 1)
    sina("yalnız ileri eğitim: pay sınavın tavanını aşmıyor, farklı gün yeter denmiyor") {
        val c = SeyirEgitimi.egit(ileri, null, null, onModel, ayar(3, agir = true)); val s = c.model?.sonuc
        println("         ${if (s == null) "model yok" else "gunYeter=${s.gunYeter} pay=${s.guc} donuk=${s.donuk}"}"); s != null && !s.gunYeter && s.guc <= Kurul.SINAV_PAY }
    sina("yalnız ileri eğitim: yinelemeli bölüm donuk kalıyor") { SeyirEgitimi.egit(ileri, null, null, onModel, ayar(3, agir = true)).model?.sonuc?.donuk == true }
    sina("3 günde 6 yanıt ve bir ileri eğitim: gunYeter=false") {
        // Bölümlerin dolması için günler eski kodun da model çıkardığı bir sıradan seçilir.
        val s = (0..20).firstNotNullOf { b -> val l = ileri + (0..2).flatMap { g -> k.gun(20_400L + b + g, 7, 2, 0.5f) }
            SeyirEgitimi.egit(l, null, null, onModel, ayar(4, agir = true)).model?.sonuc }
        println("         gunYeter=${s.gunYeter} pay=${s.guc} donuk=${s.donuk}"); !s.gunYeter && s.guc <= Kurul.SINAV_PAY && s.donuk }
}

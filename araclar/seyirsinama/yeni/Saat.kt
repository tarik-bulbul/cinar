package sinama

import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi

/**
 * Bir saatlik ileri eğitim ne katıyor: 12 yapay kişi, günde 7 yanıt (%15'i yanlış), yepyeni 60 günde ölçülür. Sınama değil, ölçümdür.
 * Yapay kişi gerçek kişi değildir: buradan yalnız yön çıkar, gerçek başarı çıkmaz.
 */
fun saat() {
    fun ort(l: List<Float?>) = l.filterNotNull().let { if (it.isEmpty()) "–" else "%.0f".format(it.average()) }
    for (g in listOf(0, 2, 4, 7, 12)) {
        val r = kosut(12) { t -> val k = YapayKisi(300 + t, 0.45f); val taze = (200 until 260).flatMap { k.gun(20_400L + it, t, 7, 0.4f) }
            val y = (0 until g).flatMap { k.gun(20_400L + it, t, 7, 0.4f, 0.15f) }; val kayit = SeyirEgitimi.ileriDizileri(k.ileri(t), null)
            fun e(l: List<Dizi>) = SeyirEgitimi.egit(l, null, null, onModel, ayar(t, agir = true)).model
            val a = e(y); val b = e(y + kayit); listOf(denge(onModel, taze), a?.let { denge(it, taze) }, b?.let { denge(it, taze) }, a?.sonuc?.guc?.times(100), b?.sonuc?.guc?.times(100)) }
        println("         %2d gün yanıt: başlangıç modeli %s | yalnız yanıt %s (pay %s) | yanıt ve bir saat %s (pay %s)".format(g, ort(r.map { it[0] }), ort(r.map { it[1] }), ort(r.map { it[3] }), ort(r.map { it[2] }), ort(r.map { it[4] })))
    }
}

package kurul

import com.tarikbulbul.cinar.cekirdek.Kurul
import kotlin.math.sqrt

private fun ortHata(l: List<Double>): Double { val m = l.average(); return sqrt(l.sumOf { (it - m) * (it - m) } / (l.size - 1).coerceAtLeast(1) / l.size) }

/** Günde 5 yanıt. Aynı yanıtlarla eğitilen Kurul ile öneri, yepyeni günlerde dengeli isabette karşılaştırılır. */
fun olcum(n: Int) {
    val gunler = listOf(7, 14, 30, 60)
    println("$n tohum, günde 5 yanıt (üçte biri seçilmiş an, %5'i yanlış). Dengeli isabet, yepyeni 20 günde. Yapay veridir.")
    println("kurgu".padEnd(30) + " | gün | öneri | kurulla | fark ± hata | deneyim payı | kapı kapalı")
    for (k in KURGULAR) {
        val t = (1..n).map { tohum -> val y = YapayYanit(k, tohum); val sinav = y.sinav(20, 60); val o = dengeliOneri(sinav); val ku = Kurul()
            var g = 0; gunler.map { son -> while (g < son) { y.gun(g, 5).forEach(ku::ekle); g++ }
                val d = Kurul.ogren(ku.notlar, T0 + g * GUN); ku.durum = d; doubleArrayOf(o, dengeliKurul(ku, sinav), d.pay.toDouble(), if (d.kapi) 0.0 else 1.0) } }
        gunler.forEachIndexed { i, son -> val f = t.map { (it[i][1] - it[i][0]) * 100 }
            println("%s | %3d | %5.1f | %5.1f | %+5.1f ± %3.1f | %%%2.0f | %d/%d".format(k.ad.padEnd(30), son, t.map { it[i][0] }.average() * 100, t.map { it[i][1] }.average() * 100, f.average(), ortHata(f), t.map { it[i][2] }.average() * 100, t.count { it[i][3] > 0 }, n)) }
    }
}

/** Serbest eğitimde sorulan anların yanıtları Kurul'a girince ne değişiyor: haftada bir oturum, 20 yanıt. Olağan yanıtlar hepsinde aynıdır. */
fun serbestOlcum(n: Int, gunluk: Int) {
    val adlar = listOf("girmezse", "girerse", "girer, oturum sınırı yok"); val gunler = listOf(7, 14, 30, 60); val top = Array(adlar.size) { Array(gunler.size) { ArrayList<Double>() } }
    println("$n tohum, günde $gunluk yanıt. Dengeli isabetin öneriden farkı, parantezde girmezse olandan fark ± hata. Yapay veridir.")
    fun yaz(i: Int, f: (Int) -> String) = println("  " + adlar[i].padEnd(26) + gunler.indices.joinToString(" ") { "| " + f(it) })
    for (k in KURGULAR) {
        val t = (1..n).map { tohum -> val sinav = YapayYanit(k, tohum + 1000).sinav(20, 60); val o = dengeliOneri(sinav)
            adlar.indices.map { i -> val y = YapayYanit(k, tohum); val y2 = YapayYanit(k, tohum + 500); val ku = Kurul(); var g = 0
                gunler.map { son -> while (g < son) { y.gun(g, gunluk).forEach(ku::ekle); if (i > 0 && g % 7 == 3) (T0 + g * GUN + 36_000_000L).let { z -> y2.oturum(z, 20, if (i == 2) 0L else z) }.forEach(ku::ekle); g++ }
                    ku.durum = Kurul.ogren(ku.notlar, T0 + g * GUN); (dengeliKurul(ku, sinav) - o) * 100 } } }
        println(k.ad); for (i in adlar.indices) yaz(i) { g -> val f = t.map { it[i][g] - it[0][g] }; top[i][g].addAll(f); "%+5.1f (%+4.1f ± %3.1f)".format(t.map { it[i][g] }.average(), f.average(), ortHata(f)) }
    }
    println("Hepsi birlikte"); for (i in adlar.indices) yaz(i) { g -> "%+4.2f ± %4.2f".format(top[i][g].average(), ortHata(top[i][g])) }
}

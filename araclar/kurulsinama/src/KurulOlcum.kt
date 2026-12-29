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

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

/** Eğitimden hemen sonra ve ilk ayda: eski pay kuralı (0,15) ile sınavdan gelen pay, aynı yanıtlarla. İki ağ (derin, seyir) yeni eğitilmiştir. */
fun belgeOlcum(n: Int, gunluk: Int, sinavPay: Float = 0.42f, ilk: Int = 0) {
    class S(val ad: String, val guc: FloatArray, val sinav: Float)
    val l = listOf(S("sınav iyi, doğalda da iyi", floatArrayOf(0.5f, 0.6f, 1.2f, 1.3f), 0.95f), S("sınav iyi, doğalda orta", floatArrayOf(0.5f, 0.6f, 0.6f, 0.6f), 0.95f), S("sınav iyi, doğalda yazı tura (bilgisiz gösteri)", floatArrayOf(0.7f, 0.9f, 0f, 0f), 0.95f),
        S("sınav iyi, doğalda ters", floatArrayOf(0.7f, 0.9f, -0.6f, -0.6f), 0.95f), S("sınav yazı tura (rastgele etiket)", floatArrayOf(0.7f, 0.9f, 0f, 0f), 0.5f))
    val gunler = listOf(0, 1, 3, 7, 14, 30); println("$n tohum, günde $gunluk yanıt. Dengeli isabet: eski kural / sınavlı, fark ± hata. Yapay veridir.")
    for (k in l) { val t = (ilk + 1..ilk + n).map { tohum -> listOf(false, true).map { yeni -> val pay = if (yeni) (if (k.sinav < 0.6f) 0.02f else sinavPay) else if (k.sinav < 0.6f) 0.02f else 0.15f
            val kur = Kurgu(k.ad, k.guc, floatArrayOf(0.4f, pay, pay)); val y = YapayYanit(kur, tohum); val sinav = YapayYanit(kur, tohum + 1000).sinav(20, 60); val ku = Kurul()
            if (yeni) { val o = com.tarikbulbul.cinar.cekirdek.AgModeli.Sayi((60 * k.sinav).toInt(), 60); val d = com.tarikbulbul.cinar.cekirdek.AgModeli.Sayi((50 * k.sinav).toInt(), 50); ku.belgele(2, T0 - 1, o, d); ku.belgele(3, T0 - 1, o, d) }
            fun tart(x: Kurul.Not) = Kurul.Not(x.z, x.rastgele, x.etiket, x.l, FloatArray(Kurul.UYE).also { w -> ku.paylar(kur.pay[0] * 0.85f, pay * 0.85f, pay * 0.85f, w) }, x.son, x.k, x.b, x.oturum)
            val sv = sinav.map { (a, b) -> tart(a) to b }; var g = 0; var kac = -1
            val r = gunler.map { son -> while (g < son) { y.gun(g, gunluk).forEach { ku.ekle(tart(it)); if (kac < 0 && yeni && Kurul.ogren(ku.notlar, T0 + g * GUN + GUN / 2, ku.belgeler).p.geri.let { it[2] + it[3] } < 1f) kac = ku.notlar.size }; g++ }
                ku.durum = if (g == 0) null else Kurul.ogren(ku.notlar, T0 + g * GUN, ku.belgeler); dengeliKurul(ku, sv) * 100 }
            r to kac } }
        println(k.ad.padEnd(50) + " yarıya inene dek yanıt: " + t.map { it[1].second }.filter { it > 0 }.sorted().let { if (it.isEmpty()) "–" else "${it[it.size / 2]} (${it.size}/$n)" })
        gunler.forEachIndexed { i, g -> val f = t.map { it[1].first[i] - it[0].first[i] }; println("   gün %2d  %.1f / %.1f   %+.1f ± %.1f".format(g, t.map { it[0].first[i] }.average(), t.map { it[1].first[i] }.average(), f.average(), ortHata(f))) } }
}

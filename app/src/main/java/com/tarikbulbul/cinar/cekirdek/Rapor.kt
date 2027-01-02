package com.tarikbulbul.cinar.cekirdek

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Raporların istatistiği. Az veriye dayanıklı, dağılım varsaymayan yöntemler. */
object Istatistik {
    /** Theil–Sen eğimi: iki noktalı eğimlerin ortancası. Tek uç gün eğilimi çevirmez. */
    fun theilSen(x: DoubleArray, y: DoubleArray): Double {
        val e = ArrayList<Double>(); for (i in x.indices) for (j in i + 1 until x.size) if (x[j] != x[i]) e.add((y[j] - y[i]) / (x[j] - x[i]))
        if (e.isEmpty()) return 0.0; e.sort(); return if (e.size % 2 == 1) e[e.size / 2] else (e[e.size / 2 - 1] + e[e.size / 2]) / 2
    }

    /** Mann–Kendall: sıralı dizide eğilim var mı. Dönüş: (z, çift yönlü p). */
    fun mannKendall(y: DoubleArray): Pair<Double, Double> {
        val n = y.size; if (n < 4) return 0.0 to 1.0
        var s = 0; for (i in 0 until n) for (j in i + 1 until n) s += java.lang.Double.compare(y[j], y[i]).coerceIn(-1, 1)
        val v = n * (n - 1) * (2 * n + 5) / 18.0
        val z = if (s > 0) (s - 1) / sqrt(v) else if (s < 0) (s + 1) / sqrt(v) else 0.0
        return z to 2 * (1 - normal(abs(z)))
    }

    private fun normal(x: Double): Double { val t = 1 / (1 + 0.2316419 * x); val d = 0.3989423 * exp(-x * x / 2); return 1 - d * t * (0.3193815 + t * (-0.3565638 + t * (1.781478 + t * (-1.821256 + t * 1.330274)))) }

    /** Cliff deltası: a'dan rastgele birinin b'den rastgele birinden büyük olma payı eksi küçük olma payı. -1..1. */
    fun cliff(a: DoubleArray, b: DoubleArray): Double { if (a.isEmpty() || b.isEmpty()) return 0.0; var t = 0; for (x in a) for (y in b) t += java.lang.Double.compare(x, y).coerceIn(-1, 1); return t.toDouble() / (a.size * b.size) }

    /** Ortalama farkı ve %90 bootstrap aralığı. Sabit tohum: aynı veri aynı raporu verir. */
    fun fark(a: DoubleArray, b: DoubleArray, tekrar: Int = 2000): DoubleArray {
        if (a.size < 2 || b.size < 2) return doubleArrayOf(if (a.isEmpty() || b.isEmpty()) Double.NaN else a.average() - b.average(), Double.NaN, Double.NaN)
        val r = java.util.Random(7); val f = DoubleArray(tekrar) { var x = 0.0; repeat(a.size) { x += a[r.nextInt(a.size)] }; var y = 0.0; repeat(b.size) { y += b[r.nextInt(b.size)] }; x / a.size - y / b.size }
        f.sort(); return doubleArrayOf(a.average() - b.average(), f[(tekrar * 0.05).toInt()], f[(tekrar * 0.95).toInt()])
    }

    fun etki(d: Double) = abs(d).let { if (it < 0.147) "önemsiz" else if (it < 0.33) "küçük" else if (it < 0.474) "orta" else "büyük" }
}

/** Raporlar: oturum, gün, ortam, iş ve saat karşılaştırması, eğilim, örüntüler. Dışa aktarılabilir. */
object Rapor {
    class Grup(val anahtar: String, val ad: String, val oturum: Int, val masadaMs: Long, val odakMs: Long, val puan: Double, val puanAlt: Double, val puanUst: Double,
               val dagilmaSaatte: Double, val toparlanmaMs: Long, val seyir: Int, /** Öteki gruplara göre Cliff deltası. */ val cliff: Double, val ilkDagilmaDk: Int)

    class Egilim(val gun: Int, val egim: Double, val p: Double, val ilk: Double, val son: Double) {
        /** 1 artıyor, -1 azalıyor, 0 belirgin değil. */
        val yon: Int get() = if (gun < 5 || p > 0.1) 0 else if (egim > 0) 1 else -1
    }

    class OruntuSatiri(val kalip: Int, val ad: String, val lo: Float, val n: Float) { val oran: Int get() = (100 * (1 / (1 + exp(-lo.toDouble())))).roundToInt() }

    /** Oturumları bir anahtara göre toplar. Puan ortalaması masadaki süreyle ağırlıklıdır. */
    fun grupla(l: List<Oturum>, anahtar: (Oturum) -> Pair<String, String>): List<Grup> {
        val g = l.filter { it.masadaMs >= 120_000 }.groupBy { anahtar(it) }
        return g.map { (k, q) ->
            val p = q.filter { it.puan >= 0 }; val diger = l.filter { it.puan >= 0 && it !in q && it.masadaMs >= 120_000 }
            val f = Istatistik.fark(p.map { it.puan.toDouble() }.toDoubleArray(), diger.map { it.puan.toDouble() }.toDoubleArray())
            val ort = p.sumOf { it.puan.toDouble() * it.masadaMs } / p.sumOf { it.masadaMs.toDouble() }.coerceAtLeast(1.0)
            val m = q.sumOf { it.masadaMs }; val dg = q.sumOf { it.dagilma }
            val tp = q.filter { it.toparlanmaMs >= 0 }
            Grup(k.first, k.second, q.size, m, q.sumOf { it.odakMs }, if (p.isEmpty()) Double.NaN else ort, ort + (f[1] - f[0]), ort + (f[2] - f[0]),
                if (m < 600_000) Double.NaN else dg / (m / 3_600_000.0), if (tp.isEmpty()) -1 else tp.map { it.toparlanmaMs }.average().toLong(),
                q.map { it.seyir }.filter { it >= 0 }.let { if (it.isEmpty()) -1 else it.average().roundToInt() },
                Istatistik.cliff(p.map { it.puan.toDouble() }.toDoubleArray(), diger.map { it.puan.toDouble() }.toDoubleArray()),
                q.map { it.ilkDagilmaDk }.filter { it >= 0 }.let { if (it.isEmpty()) -1 else it.sorted()[it.size / 2] })
        }.sortedByDescending { it.masadaMs }
    }

    fun gunAnahtari(z: Long): Long = Analiz.gunBasi(z)

    /** Günlük puanların eğilimi (masadaki süreyle ağırlıklı günlük ortalama). */
    fun egilim(l: List<Oturum>): Egilim {
        val g = l.filter { it.puan >= 0 && it.masadaMs >= 300_000 }.groupBy { gunAnahtari(it.b) }.toSortedMap()
        val x = g.keys.map { (it / 86_400_000.0) }.toDoubleArray(); val y = g.values.map { q -> q.sumOf { it.puan.toDouble() * it.masadaMs } / q.sumOf { it.masadaMs.toDouble() } }.toDoubleArray()
        if (x.size < 2) return Egilim(x.size, 0.0, 1.0, y.firstOrNull() ?: Double.NaN, y.lastOrNull() ?: Double.NaN)
        val e = Istatistik.theilSen(x, y); val (_, p) = Istatistik.mannKendall(y)
        return Egilim(x.size, e, p, y.take(3).average(), y.takeLast(3).average())
    }

    /** Seyir modelinin örüntü eşlemeleri: dağılmayla ve odakla en çok eşlenen kalıplar. Üyelerin ortalaması. */
    fun oruntuler(m: SeyirModeli?): List<OruntuSatiri> {
        val o = m?.oruntu ?: return emptyList(); val e = m.eslemeler.filterNotNull(); if (e.isEmpty()) return emptyList()
        return (0 until o.k).map { k -> OruntuSatiri(k, o.ad(k), e.map { it.tekLo(k) }.average().toFloat(), e.map { it.tekN[k] }.average().toFloat()) }
            .filter { it.n >= 3f }.sortedByDescending { abs(it.lo) }.take(10)
    }

    // ---- Dışa aktarma ----

    fun tarih(z: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(z))
    fun saat(z: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(z))
    private fun dk(ms: Long) = String.format(Locale.US, "%.1f", ms / 60_000.0).replace('.', ',')
    private fun sayi(d: Double, b: Int = 1) = if (d.isNaN()) "" else String.format(Locale.US, "%." + b + "f", d).replace('.', ',')

    fun csvOturumlar(l: List<Oturum>, isAdi: (Int) -> String, ortamAdi: (Int) -> String): String {
        val b = StringBuilder("\uFEFFtarih;baslangic;bitis;is;ortam;derin_dk;masada_dk;odak_dk;puan;puan_p10;puan_p50;puan_p90;dagilma;dagilma_saatte;toparlanma_sn;ilk_dagilma_dk;en_uzun_odak_dk;seyir_dagilma_yuzde;izinli_ekran_dk;kisi_farkli;ortam_degisimi")
        for (n in OturumDakikasi.ADLAR) b.append(';').append(n.replace(' ', '_'))
        b.append("\r\n")
        for (o in l) {
            b.append(listOf(tarih(o.b), saat(o.b), saat(o.s), isAdi(o.isi), ortamAdi(o.ortam), dk(o.derinMs), dk(o.masadaMs), dk(o.odakMs), o.puan.takeIf { it >= 0 }?.toString() ?: "",
                o.p10.toString(), o.p50.toString(), o.p90.toString(), o.dagilma.toString(), sayi(o.dagilmaSaatte.toDouble()), if (o.toparlanmaMs < 0) "" else (o.toparlanmaMs / 1000).toString(),
                if (o.ilkDagilmaDk < 0) "" else o.ilkDagilmaDk.toString(), dk(o.enUzunOdakMs), if (o.seyir < 0) "" else o.seyir.toString(), dk(o.ekranMs), if (o.kisiFarkli) "1" else "0", o.ortamDegisim.toString()).joinToString(";"))
            for (x in o.olcu) b.append(';').append(sayi(x.toDouble(), 3))
            b.append("\r\n")
        }
        return b.toString()
    }

    fun csvDakikalar(l: List<OturumDakikasi>, isAdi: (Int) -> String, ortamAdi: (Int) -> String): String {
        val b = StringBuilder("\uFEFFtarih;saat;oturum;is;ortam;derin;puan;odak_sn;neden;seyir_dagilma_yuzde;belirsizlik_yuzde;kalip;isik")
        for (n in OturumDakikasi.ADLAR) b.append(';').append(n.replace(' ', '_'))
        b.append("\r\n")
        for (d in l) {
            b.append(listOf(tarih(d.z), saat(d.z), saat(d.oturum), isAdi(d.isi), ortamAdi(d.ortam), if (d.derin) "1" else "0", if (d.puan < 0) "" else d.puan.toString(), d.odakSn.toString(),
                if (d.neden < 0) "" else d.neden.toString(), if (d.seyir < 0) "" else d.seyir.toString(), if (d.belirsiz < 0) "" else d.belirsiz.toString(), if (d.kalip < 0) "" else d.kalip.toString(), d.isik.toString()).joinToString(";"))
            for (x in d.o) b.append(';').append(sayi(x.toDouble(), 3))
            b.append("\r\n")
        }
        return b.toString()
    }

    private fun e(m: String) = m.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** Tek dosyalık rapor: her tarayıcıda açılır, internet istemez. ek: sona eklenen bölüm, ör. yöntemlerin isabeti. */
    fun html(baslik: String, oturumlar: List<Oturum>, isAdi: (Int) -> String, ortamAdi: (Int) -> String, model: SeyirModeli?, ortamFarki: (Int) -> String, ek: String = "", nedenAdi: (Int) -> String): String {
        val b = StringBuilder()
        b.append("<!doctype html><html lang=\"tr\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>").append(e(baslik)).append("</title><style>")
        b.append("body{font-family:sans-serif;margin:24px;color:#1a2a3c;max-width:1100px}table{border-collapse:collapse;margin:8px 0 20px;width:100%}th,td{border-bottom:1px solid #d5dde6;padding:4px 8px;text-align:right}th:first-child,td:first-child{text-align:left}h2{margin-top:28px}.k{color:#5b6b7c;font-size:90%}svg{background:#f4f7fa}")
        b.append("</style></head><body><h1>").append(e(baslik)).append("</h1>")
        if (oturumlar.isEmpty()) return b.append("<p>Kayıt yok.</p>").append(ek).append("</body></html>").toString()
        val ilk = oturumlar.minOf { it.b }; val son = oturumlar.maxOf { it.s }
        b.append("<p class=\"k\">").append(tarih(ilk)).append(" – ").append(tarih(son)).append(", ").append(oturumlar.size).append(" oturum. Bütün ölçümler tablette yapıldı, görüntü saklanmadı.</p>")

        val t = oturumlar.sumOf { it.masadaMs }; val od = oturumlar.sumOf { it.odakMs }; val p = oturumlar.filter { it.puan >= 0 }
        b.append("<h2>Özet</h2><table><tr><th>Masada</th><td>").append(dk(t)).append(" dk</td></tr><tr><th>Odak</th><td>").append(dk(od)).append(" dk</td></tr>")
        b.append("<tr><th>Ortalama odak puanı</th><td>").append(if (p.isEmpty()) "–" else sayi(p.sumOf { it.puan.toDouble() * it.masadaMs } / p.sumOf { it.masadaMs.toDouble() }.coerceAtLeast(1.0), 0)).append("</td></tr>")
        b.append("<tr><th>Dağılma, saatte</th><td>").append(if (t < 600_000) "–" else sayi(oturumlar.sumOf { it.dagilma } / (t / 3_600_000.0))).append("</td></tr>")
        b.append("<tr><th>Derin çalışma</th><td>").append(dk(oturumlar.sumOf { it.derinMs })).append(" dk</td></tr></table>")

        val eg = egilim(oturumlar)
        b.append("<h2>Eğilim</h2><p>").append(when (eg.yon) { 1 -> "Odak puanı artıyor"; -1 -> "Odak puanı azalıyor"; else -> "Belirgin bir eğilim yok" })
            .append(" (").append(eg.gun).append(" gün, günde ").append(sayi(eg.egim, 2)).append(" puan, p = ").append(sayi(eg.p, 3)).append(").</p>")
        b.append(cizgi(oturumlar))

        fun grupTablosu(ad: String, l: List<Grup>) {
            if (l.size < 2 && ad != "Günler") return
            b.append("<h2>").append(e(ad)).append("</h2><table><tr><th></th><th>Oturum</th><th>Masada, dk</th><th>Odak, dk</th><th>Puan</th><th>%90 aralık</th><th>Dağılma/saat</th><th>Toparlanma, sn</th><th>İlk dağılma, dk</th><th>Ötekilere göre</th></tr>")
            for (g in l) b.append("<tr><td>").append(e(g.ad)).append("</td><td>").append(g.oturum).append("</td><td>").append(dk(g.masadaMs)).append("</td><td>").append(dk(g.odakMs)).append("</td><td>").append(sayi(g.puan, 0))
                .append("</td><td>").append(if (g.puanAlt.isNaN()) "" else sayi(g.puanAlt, 0) + "–" + sayi(g.puanUst, 0)).append("</td><td>").append(sayi(g.dagilmaSaatte)).append("</td><td>").append(if (g.toparlanmaMs < 0) "" else (g.toparlanmaMs / 1000).toString())
                .append("</td><td>").append(if (g.ilkDagilmaDk < 0) "" else g.ilkDagilmaDk.toString()).append("</td><td>").append(if (g.cliff > 0) "daha iyi, " else if (g.cliff < 0) "daha kötü, " else "").append(Istatistik.etki(g.cliff)).append("</td></tr>")
            b.append("</table>")
        }
        grupTablosu("Günler", grupla(oturumlar) { val g = gunAnahtari(it.b); g.toString() to tarih(g) }.sortedByDescending { it.anahtar.toLong() })
        grupTablosu("Ortamlar", grupla(oturumlar) { it.ortam.toString() to ortamAdi(it.ortam) })
        grupTablosu("İşler", grupla(oturumlar) { it.isi.toString() to isAdi(it.isi) })
        grupTablosu("Derin çalışma ve olağan", grupla(oturumlar) { if (it.derinMs > it.masadaMs / 2) "1" to "Derin çalışma" else "0" to "Olağan" })
        grupTablosu("Günün saati", grupla(oturumlar) { val s = java.util.Calendar.getInstance().apply { timeInMillis = it.b }.get(java.util.Calendar.HOUR_OF_DAY); val q = s / 3 * 3; q.toString() to (q.toString() + ".00–" + (q + 3) + ".00") })
        val farklar = oturumlar.map { it.ortam }.distinct().map { ortamFarki(it) }.filter { it.isNotEmpty() }
        if (farklar.isNotEmpty()) { b.append("<p class=\"k\">Ortamlar, kamera açısı ile algılanan duruş arasındaki ilişkiye göre ayrılır; ilişkisi benzeyen yerler aynı ortam sayılır.</p><ul>"); for (f in farklar) b.append("<li>").append(e(f)).append("</li>"); b.append("</ul>") }

        val or = oruntuler(model)
        if (or.isNotEmpty()) {
            b.append("<h2>Davranış örüntüleri</h2><p class=\"k\">Hareket kalıpları etiketsiz bulunur, yanıtlarınla eşlenir. Oran: o kalıp görüldüğünde \"dalmıştım\" yanıtının dengeli payı.</p><table><tr><th>Örüntü</th><th>Dağılma payı</th><th>Görülme</th></tr>")
            for (s in or) b.append("<tr><td>").append(e(s.ad)).append("</td><td>%").append(s.oran).append("</td><td>").append(sayi(s.n.toDouble(), 0)).append("</td></tr>")
            b.append("</table>")
        }

        b.append("<h2>Oturumlar</h2><table><tr><th>Tarih</th><th>Saat</th><th>İş</th><th>Ortam</th><th>Masada, dk</th><th>Puan</th><th>p10–p90</th><th>Dağılma</th><th>Bölümler</th><th>Not</th></tr>")
        for (o in oturumlar.sortedByDescending { it.b }.take(200)) {
            val bol = o.bolumler.take(4).joinToString("; ") { saat(it[0]) + " " + (it[1] / 60_000).coerceAtLeast(1) + " dk" + (if (it[2] >= 0) ", " + nedenAdi(it[2].toInt()) else "") }
            val not = listOfNotNull(if (o.kisiFarkli) "başka kişi olabilir" else null, if (o.ortamDegisim > 0) "ortam değişti" else null, if (o.derinMs > 0) "derin " + dk(o.derinMs) + " dk" else null).joinToString(", ")
            b.append("<tr><td>").append(tarih(o.b)).append("</td><td>").append(saat(o.b)).append("–").append(saat(o.s)).append("</td><td>").append(e(isAdi(o.isi))).append("</td><td>").append(e(ortamAdi(o.ortam)))
                .append("</td><td>").append(dk(o.masadaMs)).append("</td><td>").append(if (o.puan < 0) "–" else o.puan.toString()).append("</td><td>").append(if (o.p10 < 0) "" else o.p10.toString() + "–" + o.p90)
                .append("</td><td>").append(o.dagilma).append("</td><td>").append(e(bol)).append("</td><td>").append(e(not)).append("</td></tr>")
        }
        b.append("</table>")

        model?.sonuc?.let { s ->
            b.append("<h2>Seyir modeli</h2><p>").append(if (s.onEgitim) "Başlangıç modeli: yalnız benzetimle eğitildi, senin yanıtlarınla daha sınanmadı. Karardaki payı küçüktür." else
                "Kişisel model: görmediği günlerde odağı " + (s.gunOdak.yuzde.takeIf { it >= 0 }?.let { "%" + it } ?: "–") + " (" + s.gunOdak.n + " yanıt), dağılmayı " + (s.gunDagilma.yuzde.takeIf { it >= 0 }?.let { "%" + it } ?: "–") + " (" + s.gunDagilma.n + " yanıt) doğru bildi.")
                .append("</p>")
        }
        return b.append(ek).append("</body></html>").toString()
    }

    /** Yöntemlerin sorulardaki isabeti: kim ne zaman ne kadar dinleniyor. */
    fun kurulHtml(d: Kurul.Durum?, ortamAdi: (Int) -> String, isAdi: (Int) -> String): String {
        if (d == null || d.uyeler.all { it.sayi.sum() == 0 && it.belge == null }) return ""
        fun o(x: Int, n: Int) = if (n == 0) "–" else "$x/$n"
        val b = StringBuilder("<h2>Yöntemlerin isabeti</h2><p class=\"k\">Sorulardaki yanıtlarına göre. Önerinin payı %").append(((1 - d.pay) * 100).roundToInt())
            .append(", deneyimin payı %").append((d.pay * 100).roundToInt()).append(if (d.kapi) "." else ". Öğrenilen birleşim görmediği günlerde öneriden iyi çıkmadı, kullanılmıyor.")
        d.sinama?.let { b.append(" Görmediği günlerde dengeli isabet: öneri %").append((it.oneri * 100).roundToInt()).append(", kurul %").append((it.kurul * 100).roundToInt()).append(" (").append(it.n).append(" yanıt).") }
        b.append("</p><table><tr><th>Yöntem</th><th>Odak doğru</th><th>Dağılma doğru</th><th>Güven</th><th>Pay çarpanı</th><th>Katkı, %90 aralık</th></tr>")
        d.uyeler.forEachIndexed { i, u -> b.append("<tr><td>").append(e(Kurul.UYE_ADI[i])).append("</td><td>").append(o(u.dogru[0], u.sayi[0])).append("</td><td>").append(o(u.dogru[1], u.sayi[1]))
            .append("</td><td>%").append((u.guven * 100).roundToInt()).append("</td><td>").append(if (u.susturuldu) "susturuldu" else sayi(u.carpan.toDouble(), 2)).append(u.kaynak?.let { " ($it)" } ?: "")
            .append("</td><td>").append(u.katki?.let { k -> sayi(k[0] * 100.0, 1) + " (" + sayi(k[1] * 100.0, 1) + " – " + sayi(k[2] * 100.0, 1) + ")" } ?: "–").append("</td></tr>") }
        b.append("</table>")
        if (d.oruntuler.isNotEmpty()) { b.append("<ul>"); for (x in d.oruntuler) b.append("<li>").append(e(Kurul.metin(x, ortamAdi, isAdi))).append("</li>"); b.append("</ul>") }
        if (d.haftalar.size >= 2) { b.append("<table><tr><th>Hafta</th>"); for (a in Kurul.UYE_ADI) b.append("<th>").append(e(a)).append("</th>"); b.append("</tr>")
            for (h in d.haftalar) { b.append("<tr><td>").append(tarih((h.hafta * 7L - 3) * 86_400_000L)).append("</td>"); for (i in h.sayi.indices) b.append("<td>").append(o(h.dogru[i], h.sayi[i])).append("</td>"); b.append("</tr>") }
            b.append("</table>") }
        return b.toString()
    }

    /** Günlük puan çizgisi, satır içi SVG. */
    private fun cizgi(l: List<Oturum>): String {
        val g = l.filter { it.puan >= 0 && it.masadaMs >= 120_000 }.groupBy { gunAnahtari(it.b) }.toSortedMap().map { (k, q) -> k to q.sumOf { it.puan.toDouble() * it.masadaMs } / q.sumOf { it.masadaMs.toDouble() } }
        if (g.size < 2) return ""
        val w = 900.0; val h = 160.0; val x0 = g.first().first.toDouble(); val x1 = g.last().first.toDouble()
        val pts = g.joinToString(" ") { (x, y) -> String.format(Locale.US, "%.1f,%.1f", (x - x0) / (x1 - x0) * (w - 20) + 10, h - 10 - y / 100 * (h - 20)) }
        return "<svg width=\"100%\" viewBox=\"0 0 900 160\" role=\"img\" aria-label=\"Günlük odak puanı\"><polyline fill=\"none\" stroke=\"#2f6f9f\" stroke-width=\"2\" points=\"" + pts + "\"/></svg>"
    }
}

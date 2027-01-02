package kurul

import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Rapor
import com.tarikbulbul.cinar.cekirdek.Saglama
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.io.File
import java.util.Base64
import kotlin.math.abs
import kotlin.random.Random

// Kurulun kesin sınaması. Yapay veriyle çalışır; geçmesi gerçek başarı değildir.

private var gecen = 0
private var dusen = 0
private fun sina(ad: String, f: () -> Boolean) {
    val s = try { f() } catch (e: Throwable) { e.printStackTrace(); false }
    if (s) gecen++ else dusen++
    println((if (s) "  geçti  " else "  DÜŞTÜ  ") + ad)
}
private val NAN = Float.NaN
private val BOS = IntArray(Kurul.BOYUT) { -1 }
private fun not(z: Long, dagilma: Boolean, l: FloatArray, rastgele: Boolean = true, b: IntArray = BOS, w: FloatArray = floatArrayOf(0.25f, 0.25f, 0.25f, 0.25f), k: Float = 0f): Kurul.Not { val x = gorus(*l); val u = pay(*w); return Kurul.Not(z, rastgele, if (dagilma) Etiket.DAGILMA else Etiket.ODAK, x, u, Kurul.oneri(x, u) + k, k, b) }
private fun kurulu(k: Kurgu, tohum: Int, gun: Int): Kurul { val y = YapayYanit(k, tohum); return Kurul().also { ku -> for (g in 0 until gun) y.gun(g, 5).forEach(ku::ekle); ku.durum = Kurul.ogren(ku.notlar, T0 + gun * GUN) } }
private fun ayni(a: Kurul.Not, b: Kurul.Not) = a.z == b.z && a.rastgele == b.rastgele && a.etiket == b.etiket && a.l.contentEquals(b.l) && a.w0.contentEquals(b.w0) && a.son.compareTo(b.son) == 0 && a.k == b.k && a.b.contentEquals(b.b) && a.oturum == b.oturum
private fun kurgu(ad: String) = KURGULAR.first { it.ad == ad }

// ---------- 1. Öneri, eski zincirin kendisi ----------
/** Kuruldan önceki motor: hareket modeli, derin ağ ve seyir sırayla katılır, kaydırma her birine ayrı eklenir. */
private fun eskiZincir(l: FloatArray, wh: Float, wa: Float, ws: Float, kay: Float, acik: Boolean): Float {
    val a1 = if (l[1].isNaN()) l[0] + kay else (1 - wh) * (l[0] + kay) + wh * (l[1] + kay); if (wa == 0f && ws == 0f) return a1
    val a = if (wa == 0f) a1 else (1 - wa) * a1 + wa * (l[2] + kay); val s = if (ws == 0f) a else (1 - ws) * a + ws * (l[3] + kay)
    return if (acik && s < a1) (s + 3 * a1) / 4 else s
}
private fun zincir() {
    val r = Random(5); var en = 0f; var top = 0f
    repeat(20_000) {
        val yok = List(3) { r.nextFloat() < 0.3f }; val l = FloatArray(Kurul.UYE) { i -> if (i == Kurul.OGRENCI || i > 0 && yok[i - 1]) NAN else r.nextFloat() * 8 - 4 }
        val p = FloatArray(3) { if (yok[it]) 0f else r.nextFloat() * floatArrayOf(1f, 0.85f, 0.5f)[it] }; val kay = r.nextFloat() - 0.5f
        val w = FloatArray(Kurul.UYE); Kurul.paylar(p[0], p[1], p[2], w); top = maxOf(top, abs(w.sum() - 1))
        en = maxOf(en, abs(Kurul.oneri(l, w) + kay - eskiZincir(l, p[0], p[1], p[2], kay, false)))
    }
    println("  20.000 rastgele durum, en büyük fark %.1e".format(en))
    sina("öneri: eski zincirle aynı (fark < 1e-5)") { en < 1e-5f }
    sina("öneri: payların toplamı 1") { top < 1e-5f }
    sina("öneri: hiçbir üye yoksa belirtiler") { Kurul.oneri(gorus(1.5f), pay(1f)) == 1.5f }
}

// ---------- 2. Motorun içinde ----------
private fun motor() {
    val on = SeyirModeli.oku(Saglama.al(Base64.getMimeDecoder().decode(File("../../app/src/main/assets/seyir_on.txt").readText()))!!); val d = motorModeli(1)
    sina("motor: yapay ileri eğitimden hareket modeli çıkıyor") { d != null }
    fun kos(ku: Kurul?) = motorKos(3, 8, d, on, denge = 0.2f, dortUye = true) { it.kurul = ku }
    fun fark(a: Kosu, b: Kosu) = a.sn.indices.maxOf { i -> maxOf(abs(a.sn[i][0] - b.sn[i][0]), abs(a.sn[i][1] - b.sn[i][1])) }
    val yalin = kos(null)
    sina("motor: dört üye de söz alıyor") { yalin.bagli > 800 && yalin.seyirli > 800 && yalin.yargi.last().let { y -> (7..10).all { y[it] > 0.05f } } }
    sina("motor: kurul boşken karar kurulsuzla birebir aynı") { fark(yalin, kos(Kurul())) == 0f }
    val ters = kurulu(kurgu("Derin ağ ters"), 1, 40); val du = ters.durum!!
    sina("motor: deneyim payı 0 iken (kapı kapalı) karar birebir aynı") { fark(yalin, kos(Kurul().also { it.durum = Kurul.Durum(du.p, du.uyeler, du.iliskiler, du.oruntuler, du.haftalar, du.sinama, false, du.deneyim) })) == 0f }
    val etkin = kos(ters)
    sina("motor: deneyim payı büyükken karar değişiyor") { du.pay > 0.5f && fark(yalin, etkin) > 0.1f }
    for ((ad, k) in listOf("kurulsuz" to yalin, "kurulla" to etkin)) {
        // Serbest'in satırları saniyede beş, motorun yargısı saniyede bir: her satır o anki son kararı taşır.
        val ortak = alan(k.serbest, "ortak") as FloatArray; val n = k.serbest.n; var dolu = 0; val kararlar = k.sn.map { it[1] }.toSet()
        for (i in 0 until n) if (ortak[i] in kararlar) dolu++
        sina("motor: Serbest'e giden birleşik yargı, son kararın kendisi ($ad)") { dolu > n * 0.99 }
    }
    sina("motor: yargıda duyarlılık kaydırması ve denge ayrı alanlarda, karar ikisini de içeriyor") { yalin.yargi.all { y -> y[13] == 0f && abs(y[14] - 0.2f) < 1e-4f && abs(y[3] - Kurul.oneri(gorus(y[0], y[6], y[2], y[5]), pay(y[7], y[8], y[9], y[10])) - y[13] - y[14]) < 0.35f } }
    sina("motor: yargı alanlarının boyu ve sonluluğu") { yalin.yargi.isNotEmpty() && yalin.yargi.all { y -> y.size == Kurul.YARGI && (listOf(0, 3, 4, 13, 14) + (7..10)).all { y[it].isFinite() } } }
}

// ---------- 3. Paylar ----------
private fun paylar() {
    val ters = (1..5).map { kurulu(kurgu("Derin ağ yazı tura"), it, 30).durum!!.p }; val iyi = (1..5).map { kurulu(kurgu("Öneri zaten yerinde"), it, 30).durum!!.p }
    println("  çarpan: yazı tura derin ağ " + ters.joinToString(" ") { "%.2f".format(it.carpan(Kurul.DERIN, BOS)) } + " | hareket modeli " + iyi.joinToString(" ") { "%.2f".format(it.carpan(Kurul.HAREKET, BOS)) })
    sina("pay: yazı tura üyenin çarpanı 0,5'in altında (5 tohum)") { ters.all { it.carpan(Kurul.DERIN, BOS) < 0.5f } }
    // İyi üye: hep doğru. Kötü üye: hep yanlış. Yanıt başına pay tek yönlü değişir.
    val l = ArrayList<Kurul.Not>(); val c = ArrayList<Pair<Float, Float>>()
    for (i in 0 until 40) { val d = i % 4 == 0; val y = if (d) 1f else -1f; l.add(not(T0 + i * GUN / 4, d, floatArrayOf(y, y, -y, NAN))); if (i % 8 == 7) Kurul.ogren(l, T0 + i * GUN / 4).p.let { c.add((it.sinif[Kurul.HAREKET].average() to it.sinif[Kurul.DERIN].average()).let { (a, b) -> a.toFloat() to b.toFloat() }) } }
    sina("pay: iyi üyenin güveni yanıtla artıyor, kötününki düşüyor") { c.zipWithNext().all { (a, b) -> b.first > a.first && b.second < a.second } }
    val p = Kurul.ogren(l, T0 + 10 * GUN).p
    sina("pay: iyi üyenin payı büyüyor (>1), kötününki siliniyor (<0,1)") { p.carpan(Kurul.HAREKET, BOS) > 1f && p.carpan(Kurul.DERIN, BOS) < 0.1f }
    sina("pay: hiç konuşmayan üye önselde kalıyor") { abs(p.guven(Kurul.SEYIR) - Kurul.PI) < 1e-5f }
    val kotuEski = Kurul.ogren(List(60) { i -> val d = i % 3 == 0; val y = if (d) 1f else -1f; not(T0 + i * GUN / 4, d, floatArrayOf(-y, y, y, y)) }, T0 + 15 * GUN).p
    sina("pay: belirtiler hiç susmuyor") { kotuEski.carpan(Kurul.ESKI, BOS) >= 0.25f }
}

// ---------- 4. Az yanıt, uç durumlar ----------
private fun uclar() {
    val k = kurgu("Öneri zaten yerinde"); val s = YapayYanit(k, 9).sinav(5, 40).map { it.first }
    sina("uç: hiç yanıt yok: öneri") { val ku = Kurul(); ku.durum = Kurul.ogren(emptyList(), T0); s.all { ku.birlestir(it.l, it.w0, it.b) == null } }
    fun sonlu(ku: Kurul) = s.all { n -> ku.birlestir(n.l, n.w0, n.b)?.isFinite() != false } && ku.durum!!.let { d -> d.pay.isFinite() && d.uyeler.all { u -> u.guven.isFinite() && u.carpan.isFinite() && u.a.isFinite() && u.b.isFinite() && u.g.isFinite() } }
    sina("uç: tek yanıtta karar önerinin 0,2 yakınında") { val ku = Kurul(); ku.ekle(s[0]); ku.durum = Kurul.ogren(ku.notlar, T0 + 600 * GUN); sonlu(ku) && s.all { n -> abs((ku.birlestir(n.l, n.w0, n.b) ?: Kurul.oneri(n.l, n.w0)) - Kurul.oneri(n.l, n.w0)) < 0.2f } }
    sina("uç: 60 odak yanıtı, hiç dağılma yok: sonlu, sınama yetersiz, pay en çok 0,3") { val ku = Kurul(); repeat(60) { i -> ku.ekle(not(T0 + i * GUN / 4, false, floatArrayOf(-1f, -2f, 1f, NAN))) }; ku.durum = Kurul.ogren(ku.notlar, T0 + 15 * GUN); sonlu(ku) && ku.durum!!.sinama?.yeter == false && ku.durum!!.pay <= 0.3f }
    sina("uç: bütün üyeler bilinmiyor, bütün paylar 0, aynı an yinelenen yanıt: sonlu") { val ku = Kurul(); repeat(50) { i -> ku.ekle(not(T0 + (i % 5) * GUN, i % 3 == 0, FloatArray(4) { NAN }, w = FloatArray(4))) }; ku.durum = Kurul.ogren(ku.notlar, T0 + 9 * GUN); sonlu(ku) }
    sina("uç: çok büyük logit: sonlu") { val ku = Kurul(); repeat(80) { i -> ku.ekle(not(T0 + i * GUN / 4, i % 3 == 0, floatArrayOf(500f, -500f, if (i % 2 == 0) 900f else -900f, 0f))) }; ku.durum = Kurul.ogren(ku.notlar, T0 + 21 * GUN); sonlu(ku) }
    sina("uç: saat geri alındı, yanıtlar gelecekte: sonlu") { val ku = Kurul(); YapayYanit(k, 3).let { y -> for (g in 0 until 20) y.gun(g, 5).forEach(ku::ekle) }; ku.durum = Kurul.ogren(ku.notlar, T0 - 100 * GUN); sonlu(ku) }
    sina("uç: \"kısmen\" yanıtı öğrenmeye girmiyor") { val a = kurulu(k, 4, 20); val l = a.notlar + List(30) { i -> a.notlar[i].let { Kurul.Not(it.z, true, Etiket.KISMEN, it.l, it.w0, it.son, it.k, it.b) } }
        val x = Kurul.ogren(l, T0 + 20 * GUN); x.p.n == a.durum!!.p.n && x.pay == a.durum!!.pay && x.p.guven(1) == a.durum!!.p.guven(1) }
    sina("uç: en çok ${Kurul.EN_COK} kayıt, eskiler gidiyor") { val ku = Kurul(); repeat(Kurul.EN_COK + 10) { ku.ekle(not(T0 + it, false, FloatArray(4))) }; ku.notlar.size == Kurul.EN_COK && ku.notlar[0].z == T0 + 10 }
    val y = YapayYanit(k, 6); val cok = (0 until 300).flatMap { y.gun(it, 10) }; val b = System.nanoTime(); Kurul.ogren(cok, T0 + 300 * GUN); val ms = (System.nanoTime() - b) / 1_000_000
    println("  3000 kayıtla bütün öğrenme $ms ms (bu makinede)")
    sina("uç: 3000 kayıtla öğrenme 3 saniyenin altında") { ms < 3_000 }
}

// ---------- 5. Kapı ----------
private fun kapi() {
    val r = (1..40).map { t -> val y = YapayYanit(kurgu("Yanıtlar rastgele"), t); val sinav = y.sinav(10, 60); val ku = Kurul(); for (g in 0 until 40) y.gun(g, 5).forEach(ku::ekle); ku.durum = Kurul.ogren(ku.notlar, T0 + 40 * GUN); Triple(ku.durum!!.kapi, dengeliOneri(sinav), dengeliKurul(ku, sinav)) }
    println("  rastgele yanıt, 40 tohum: kapıdan geçen ${r.count { it.first }}, öneri %.1f, kurulla %.1f".format(r.map { it.second }.average() * 100, r.map { it.third }.average() * 100))
    sina("kapı: rastgele yanıtta 40 tohumdan en çok 8'inde açık") { r.count { it.first } <= 8 }
    sina("kapı: rastgele yanıt öneriyi ortalama 1,5 puandan çok bozmuyor") { r.map { it.second - it.third }.average() < 0.015 }
    sina("kapı: kapalıysa karar önerinin kendisi") { r.filter { !it.first }.all { it.second == it.third } }
    val t = (1..10).map { kurulu(kurgu("Derin ağ ters"), it, 40).durum!! }
    sina("kapı: derin ağ tersse öğrenilen kabul ediliyor (10 tohumun 10'u)") { t.all { it.kapi && it.etkin } }
    // Canlıda çalışan ile sınanan aynı: bir günün tahmini, o günden önceki yanıtlarla kurulan bütün modelin (susturma ve sonraki yığma dahil) kararıdır.
    var susan = 0; var tutan = 0; val tohumlar = 1..6; val birlikte = Kurgu("Üyeler birlikte yanılıyor", floatArrayOf(2.5f, 2.6f, 2.8f, 2.4f), ortak = 3.5f)
    for (tohum in tohumlar) { val y = YapayYanit(birlikte, tohum); val l = (0 until 40).flatMap { y.gun(it, 5) }; val simdi = T0 + 40 * GUN; val s = Kurul.sina(l, simdi)!!; val e = ArrayList<Pair<Boolean, Boolean>>()
        for (g in l.map { gunBasi(it.z) }.distinct().sorted().drop(2).takeLast(30)) { val once = l.filter { it.z < g }; val p = Kurul.ogren(once, g).p; if (p.sustur.any { it }) susan++; val pay = once.size / (once.size + 20f)
            for (n in l) if (n.rastgele && gunBasi(n.z) == g) { val o = Kurul.oneri(n.l, n.w0); e.add((((p.ogrenilen(n.l, n.w0, n.b)?.let { (1 - pay) * o + pay * it } ?: o) + n.k) > 0f) to n.dagilma) } }
        if (e.size == s.n && abs(dengeli(e) - s.kurul) < 1e-5) tutan++ }
    println("  susturma olan kat: $susan")
    sina("kapı: sınanan birleşim, canlıda kullanılanla aynı (susturma dahil)") { susan > 0 && tutan == tohumlar.count() }
    sina("kapı: susan üyenin tartısı öğrenilmiyor, kalanlar onsuz yeniden tartılıyor") { val p = tohumlar.flatMap { t -> listOf(12, 16, 20, 26, 32, 40).map { kurulu(birlikte, t, it).durum!!.p } }
        p.any { q -> q.sustur.any { it } } && p.all { q -> (0 until Kurul.UYE).all { !q.sustur[it] || q.carpan(it, BOS) == 0f && q.g[it] == 1f } } }
    val y = YapayYanit(kurgu("Öneri zaten yerinde"), 2); val l = (0 until 30).flatMap { y.gun(it, 5) }; val a = Kurul.sina(l, T0 + 30 * GUN)!!
    sina("kapı: sınama yalnız rastgele sorulardan (seçilmişin yanıtı değişince sayılar oynamıyor)") { a.n <= l.count { it.rastgele } && a.n == l.count { n -> n.rastgele && gunBasi(n.z) in l.map { gunBasi(it.z) }.distinct().sorted().drop(2).takeLast(30) } }
    sina("kapı: haftalık seri yalnız rastgele sorulardan") { Kurul.ogren(l, T0 + 30 * GUN).haftalar.sumOf { it.sayi[Kurul.UYE] } == l.count { it.rastgele } }
    // Dağılma seyrek diye karar odağa kaymaz: iki yanıtta da aynı ölçüde bilen üyelerle, dağılma %10 iken öğrenilenin kayması küçüktür.
    val az = (1..8).map { kurulu(Kurgu("Az dağılan", floatArrayOf(0.7f, 1f, 1f, 0.8f), dagilmaOrani = 0.1f), it, 60).durum!!.p }; val c = az.map { p -> p.ogrenilen(FloatArray(Kurul.UYE), pay(0.25f, 0.25f, 0.25f, 0.25f), BOS)!! }.average()
    println("  dağılma %%10 iken öğrenilenin sıfır noktası %.2f".format(c))
    sina("kapı: dağılmanın seyrekliği karara ikinci kez girmiyor (|kayma| < 0,4)") { abs(c) < 0.4 }
}
private fun gunBasi(z: Long) = com.tarikbulbul.cinar.cekirdek.Analiz.gunBasi(z)

// ---------- 6. Dosya ----------
private fun dosya() {
    val a = kurulu(kurgu("Derin ağ göz yokken ters"), 3, 40); a.ekle(Kurul.Not(T0 + 41 * GUN, false, Etiket.KISMEN, gorus(0.1f, NAN, NAN, -3e-5f), pay(1f), 0.1f, -0.25f, intArrayOf(-1, 7, 3, -1, 0)))
    val m = a.yaz(); val b = Kurul().also { it.oku(m) }
    sina("dosya: yaz ve oku aynı kayıtları veriyor (NaN dahil)") { a.notlar.size == b.notlar.size && a.notlar.indices.all { ayni(a.notlar[it], b.notlar[it]) } }
    sina("dosya: okunan kayıtlar aynı şeyi öğretiyor") { val x = Kurul.ogren(a.notlar, T0 + 42 * GUN); val y = Kurul.ogren(b.notlar, T0 + 42 * GUN); x.pay == y.pay && x.p.g.contentEquals(y.p.g) && x.oruntuler.size == y.oruntuler.size }
    sina("dosya: boş metin boş kurul") { Kurul().also { it.oku("") }.notlar.isEmpty() && Kurul().yaz() == "" }
    val r = Random(8); val harf = "0123456789 .-NaInfity\nE%x"
    sina("dosya: 2000 bozuk dosya çökertmiyor, öğrenme ve karar sonlu") { val kisa = m.lines().take(60).joinToString("\n")
        (0 until 2000).all { i -> val c = kisa.toCharArray(); repeat(1 + r.nextInt(200)) { c[r.nextInt(c.size)] = harf[r.nextInt(harf.length)] }; val s = String(c).let { if (i % 3 == 0) it.take(r.nextInt(it.length)) else it }
            val ku = Kurul().also { it.oku(s) }; val d = Kurul.ogren(ku.notlar, T0 + 42 * GUN); ku.durum = d; val n = a.notlar[i % 100]; d.pay.isFinite() && ku.birlestir(n.l, n.w0, n.b)?.isFinite() != false } }
    sina("dosya: sağlaması tutmayan dosya okunmuyor") { val s = Saglama.koy(m.toByteArray()); Saglama.al(s)?.contentEquals(m.toByteArray()) == true && Saglama.al(s.copyOf().also { it[50] = (it[50] + 1).toByte() }) == null }
    sina("dosya: eksik alanlı ve anlamsız satır atlanıyor, sağlam satır kalıyor") { val s = m.lines(); Kurul().also { it.oku(listOf(s[0], s[1].substringBeforeLast(' '), "a b c", s[2].replaceFirst(Regex(" [0-9] "), " 9 "), s[3] + " 1", s[4]).joinToString("\n")) }.notlar.size in 2..3 }
}

// ---------- 7. Bağlam ----------
private fun baglam() {
    val kur = (1..6).map { kurulu(kurgu("Derin ağ göz yokken ters"), it, 60) }; val goz = BOS.copyOf().also { it[Kurul.GOZ] = 1 }; val yok = BOS.copyOf().also { it[Kurul.GOZ] = 0 }
    println("  derin ağın güveni göz varken / yokken: " + kur.joinToString("  ") { "%.2f/%.2f".format(it.durum!!.p.guven(Kurul.DERIN, goz), it.durum!!.p.guven(Kurul.DERIN, yok)) })
    sina("bağlam: göz görünmüyorken yanılan derin ağın güveni orada en az 0,2 düşük (6 tohum)") { kur.all { it.durum!!.p.let { p -> p.guven(Kurul.DERIN, goz) - p.guven(Kurul.DERIN, yok) > 0.2f } } }
    val o = kur.map { k -> k.durum!!.oruntuler.firstOrNull { it.uye == Kurul.DERIN && it.boyut == Kurul.GOZ && it.deger == 0 } }
    o.firstOrNull { it != null }?.let { println("  " + Kurul.metin(it, { "Ortam $it" }, { "İş $it" })) }
    sina("bağlam: örüntü bulunuyor (6 tohum)") { o.all { it != null && it.dogru.toFloat() / it.n < it.genel / 100f - 0.15f } }
    val e = (1..6).map { kurulu(kurgu("Öneri zaten yerinde"), it, 60).durum!!.oruntuler.size }; println("  örüntü yokken bulunan (6 tohum): $e")
    val a = kur[0]; val ad = a.notlar.count { it.b[Kurul.IS] == 2 }; val n = a.notlar.size; val z = a.notlar.map { it.b.copyOf() }
    sina("bağlam: silinen işin kaydı kalıyor, bağlamı siliniyor") { ad > 0 && a.degistir(Kurul.IS, 2, -1) && a.notlar.size == n && a.notlar.none { it.b[Kurul.IS] == 2 } && !a.degistir(Kurul.IS, 2, -1) && a.notlar.indices.all { i -> (0 until Kurul.BOYUT).all { b -> a.notlar[i].b[b] == z[i][b] || b == Kurul.IS && z[i][b] == 2 } } }
    sina("bağlam: birleşen ortamın kayıtları kalana geçiyor") { val iki = a.notlar.count { it.b[Kurul.ORTAM] == 2 }; val bir = a.notlar.count { it.b[Kurul.ORTAM] == 1 }; a.degistir(Kurul.ORTAM, 2, 1) && a.notlar.count { it.b[Kurul.ORTAM] == 1 } == iki + bir }
    sina("bağlam: soru anındaki ortam ve iş, yanıt anındakinin yerine geçiyor") { val k = Kurul(); k.ortam = 5; k.isi = 6; k.baglam(T0, NAN, 0.1f, 2, 3).contentEquals(intArrayOf(-1, 2, Kurul.saatDilimi(T0), 3, 0)) && k.baglam(T0, 1f, NAN).contentEquals(intArrayOf(1, 5, Kurul.saatDilimi(T0), 6, -1)) }
    sina("bağlam: rapor bölümü yazılıyor, adlar kaçışlı") { Rapor.kurulHtml(kur[1].durum, { "Ortam <$it>" }, { "İş & $it" }).let { it.contains("Yöntemlerin isabeti") && !it.contains("<1>") && !it.contains("NaN") } && Rapor.kurulHtml(null, { "" }, { "" }) == "" }
}

// ---------- 8. Serbest eğitimle bütünleşme ----------
private fun serbest() {
    val on = SeyirModeli.oku(Saglama.al(Base64.getMimeDecoder().decode(File("../../app/src/main/assets/seyir_on.txt").readText()))!!); val d = motorModeli(1)
    @Suppress("UNCHECKED_CAST")
    fun son(m: com.tarikbulbul.cinar.cekirdek.DikkatMotoru) = (alan(m, "yargilar") as ArrayDeque<FloatArray>).lastOrNull()
    // Zaman eşleşmesi: her saniyenin yargısı ayrıca tutulur, sonra anın bir dakikasıyla elle ortalanır. Ortada hareket modeli kalkar.
    val l = ArrayList<Pair<Long, FloatArray>>(); val once = HashMap<Int, FloatArray>(); val anlar = listOf(400, 900, 1500, 1900); var ayniKaldi = 0
    val k = motorKos(3, 8, d, on, denge = 0.2f, dortUye = true, her = { m, s, sn -> son(m)?.let { l.add((alan(m, "yargiAni") as Long) to it) }
        if (sn == 480) { for (b in anlar) once[b] = s.yargi(b)!!.v; m.davranis = null }
        if (sn == 900) ayniKaldi = anlar.count { b -> s.yargi(b)!!.v.contentEquals(once[b]!!) } })
    val s = k.serbest
    sina("serbest: anın yargısı, kendi zamanındaki bir dakikanın ortalaması") { anlar.all { b -> val (x, y) = s.yanitAraligi(b); val e = l.filter { it.first in s.z(x)..s.z(y - 1) }.map { it.second }; e.size in 50..61 && y - x == 300 && Kurul.ortala(e)!!.contentEquals(s.yargi(b)!!.v) } }
    sina("serbest: sonradan değişen model eski anın yargısını değiştirmiyor") { ayniKaldi == anlar.size && !once[1900]!![1].isNaN() && s.yargi(4000)!!.v[1].isNaN() }

    // Yönerge turu: altıncı-sekizinci dakikalar arası, kişi dağılmayı gösteriyor.
    val dal = ArrayList<Float>(); val sonra = ArrayList<Float>(); var hemen: FloatArray? = null; var tn = 0; var ts = 0; val kuru = Kurul()
    val y = motorKos(3, 6, d, on, dortUye = true, her = { m, q, sn -> if (sn == 360) { m.yonerge = 2; tn = q.n }; if (sn in 360..479) dal.add(m.dalgin); if (sn == 479) { m.yonerge = 0; ts = q.n; hemen = m.yargi() }; if (sn in 480..539) sonra.add(m.dalgin) }) { it.kurul = kuru }
    val yalin = motorKos(3, 6, d, on, dortUye = true)
    println("  dalgın: turdan önce %.2f, tur boyunca %.2f-%.2f, sonraki dakika en çok %.2f. Aynı davranış yönergesiz: turda en çok %.2f, sonraki dakika en çok %.2f".format(dal.first(), dal.min(), dal.max(), sonra.max(), yalin.sn.subList(360, 480).maxOf { it[0] }, yalin.sn.subList(480, 540).maxOf { it[0] }))
    sina("serbest: yönerge sürerken canlı karar duruyor") { dal.all { it == dal[0] } && yalin.sn.subList(360, 480).maxOf { it[0] } > dal[0] + 0.2f }
    sina("serbest: yönergeden sonra gösteri canlı karara sızmıyor") { sonra.max() <= dal[0] + 0.05f && hemen == null }
    sina("serbest: yönerge saniyelerinin yargısı saklanmıyor, kurul bir şey öğrenmiyor") { y.serbest.yargi(tn + 200) == null && y.serbest.yargi(tn - 200) != null && y.serbest.yargi(ts + 400) != null && kuru.notlar.isEmpty() && kuru.durum == null }

    // Ters yön: kurulun az dinlediği üye Serbest'te de az dinlenir.
    fun tek(x: Kosu, i: Int) = (alan(x.serbest, "tek") as Array<*>)[i] as FloatArray
    fun dolu(x: Kosu, i: Int) = tek(x, i).take(x.serbest.n).count { !it.isNaN() }
    fun kos(ku: Kurul?) = motorKos(3, 8, d, on, dortUye = true) { it.kurul = ku }
    val yok = kos(null); val bos = kos(Kurul()); val du = kurulu(kurgu("Derin ağ ters"), 1, 40).durum!!; val g = du.p
    fun durum(sus: BooleanArray, kapi: Boolean) = Kurul().also { it.durum = Kurul.Durum(Kurul.Parametre(g.sinif, g.baglam, g.a, g.b, g.g, g.c, sus, g.n), du.uyeler, du.iliskiler, du.oruntuler, du.haftalar, du.sinama, kapi, du.deneyim) }
    fun ayni(a: Kosu, b: Kosu) = a.serbest.n == b.serbest.n && (0 until 6).all { i -> tek(a, i).contentEquals(tek(b, i)) } && (alan(a.serbest, "ortak") as FloatArray).contentEquals(alan(b.serbest, "ortak") as FloatArray)
    val sus = BooleanArray(Kurul.UYE) { it == Kurul.SEYIR }
    sina("serbest: kurul boşken ve kapısı kapalıyken oylar kurulsuzla birebir aynı") { ayni(yok, bos) && ayni(yok, kos(durum(sus, false))) }
    val etkin = kos(durum(sus, true)); val c = Kurul().also { it.durum = du; it.birlestir(FloatArray(Kurul.UYE), pay(0.25f, 0.25f, 0.25f, 0.25f), BOS) }.carpanlar
    println("  çarpanlar: " + c.joinToString(" ") { "%.2f".format(it) })
    sina("serbest: susturulan üye oy kullanmıyor") { dolu(yok, Kurul.SEYIR) > 1000 && dolu(etkin, Kurul.SEYIR) == 0 }
    sina("serbest: düşük isabetli üyenin oyu küçülüyor, iyi üyeninki büyümüyor") { val a = tek(yok, Kurul.DERIN); val b = tek(etkin, Kurul.DERIN); val h = tek(yok, Kurul.HAREKET); val j = tek(etkin, Kurul.HAREKET)
        (0 until yok.serbest.n).all { i -> (b[i].isNaN() || abs(b[i]) < 0.6f * abs(a[i]) + 1e-6f) && (h[i].isNaN() || j[i].isNaN() || abs(j[i]) <= abs(h[i])) } }

    // Oturum sınırı.
    val kg = kurgu("Derin ağ ters"); val z = T0 + 20 * GUN; val tek = Kurul.ogren(YapayYanit(kg, 7).oturum(z, 200), z + GUN)
    sina("serbest: 200 yanıtlı tek oturum en çok 5 yanıt sayılıyor (pay 0,2, yığma ve susturma yok)") { abs(tek.pay - 0.2f) < 1e-4f && tek.p.g.all { it == 1f } && tek.p.a.all { it == 1f } && tek.p.sustur.none { it } && tek.sinama == null }
    val ol = YapayYanit(kg, 8).let { q -> (0 until 30).flatMap { q.gun(it, 5) } }; val so = YapayYanit(kg, 9).oturum(z, 40); val a = Kurul.ogren(ol, T0 + 30 * GUN); val b = Kurul.ogren(ol + so, T0 + 30 * GUN)
    sina("serbest: kapının sınaması, haftalar ve örüntüler yalnız olağan sorulardan") { a.sinama!!.n == b.sinama!!.n && a.sinama!!.oneri == b.sinama!!.oneri && a.haftalar.map { it.sayi.toList() } == b.haftalar.map { it.sayi.toList() } && a.oruntuler.map { listOf(it.uye, it.boyut, it.deger, it.dogru, it.n) } == b.oruntuler.map { listOf(it.uye, it.boyut, it.deger, it.dogru, it.n) } }
    sina("serbest: oturumun yanıtları deneyime 5 yanıt ekliyor") { abs(b.deneyim - (ol.size + 5f) / (ol.size + 25f)) < 1e-4f }
    sina("serbest: 5'ten az yanıtlı oturum olduğu gibi sayılıyor") { abs(Kurul.ogren(ol + so.take(3), T0 + 30 * GUN).deneyim - (ol.size + 3f) / (ol.size + 23f)) < 1e-4f }

    // Dosya: 4.4'ün satırları, elle yazılmış.
    val eski = "1798444800000 1 2 0.5 NaN -1.25 0.1 0.3 0.0 0.45 0.25 -0.4 -0.25 1 2 1 3 -1\n1798450200000 0 0 -0.5 0.75 NaN NaN 0.4 0.6 0.0 0.0 0.25 0.0 -1 -1 2 1 0"
    val e = Kurul().also { it.oku(eski) }
    sina("serbest: 4.4'ün dosyası okunuyor, öğrencinin görüşü bilinmez, yeniden yazılınca aynı") { e.notlar.size == 2 && e.notlar.all { it.oturum == 0L } && e.notlar[0].dagilma && e.notlar[0].b.contentEquals(intArrayOf(1, 2, 1, 3, -1)) && e.yaz().lines()[0] == "kurul ${Kurul.SURUM}" && e.notlar.all { it.l[Kurul.OGRENCI].isNaN() && it.w0[Kurul.OGRENCI] == 0f } && Kurul().also { it.oku(e.yaz()) }.let { q -> q.notlar.indices.all { ayni(q.notlar[it], e.notlar[it]) } } }
    sina("serbest: oturum yazılıp okunuyor, iş ve ortam değişince kalıyor") { val x = Kurul(); (ol.take(5) + so).forEach(x::ekle); val q = Kurul().also { it.oku(x.yaz()) }; q.degistir(Kurul.IS, 1, -1); q.degistir(Kurul.ORTAM, 2, 1)
        q.notlar.size == 45 && q.notlar.indices.all { q.notlar[it].oturum == x.notlar[it].oturum && q.notlar[it].l.contentEquals(x.notlar[it].l) } && q.notlar.count { it.oturum == z } == 40 }
}

// ---------- 9. Sınavdan söz hakkı ----------
private fun say(d: Int, n: Int) = AgModeli.Sayi(d, n)
/** Beşinci üye. */
private fun ogrenci() {
    val z = T0 + 10 * GUN; fun w(ku: Kurul, wo: Float) = FloatArray(Kurul.UYE).also { ku.paylar(0.4f, 0.3f, 0.2f, it, wo) }
    sina("öğrenci: sınavını geçince pay alır, ötekiler onun bıraktığı yeri aynı oranda paylaşır") { val a = w(Kurul(), 0f); val b = w(Kurul(), 0.4f); a[4] == 0f && b[4] == 0.4f && (0..3).all { abs(b[it] - 0.6f * a[it]) < 1e-5f } }
    /** Öğrenci hep doğru ya da hep ters; derin ağ onunla birlikte yanılır, belirtilerin yarısı doğru. */
    fun l(n: Int, dogru: Boolean, wo: Float, bas: Long = T0, esli: Boolean = false) = List(n) { i -> val d = i % 2 == 0; val y = if (d) 1f else -1f; val o = if (dogru && !(esli && i % 5 == 0)) y else -y; val x = floatArrayOf(if (i % 4 < 2) y else -y, y, if (esli) (if (i % 5 == 0) -y else y) * 0.5f else NAN, NAN, 1.5f * o)
        val u = floatArrayOf(0.4f * (1 - wo), 0.3f * (1 - wo), 0.3f * (1 - wo), 0f, wo); Kurul.Not(bas + i * 6 * 3_600_000L, true, if (d) Etiket.DAGILMA else Etiket.ODAK, x, u, Kurul.oneri(x, u), 0f, BOS) }
    sina("öğrenci: sessizken yanlışı da doğrusu da kararı değiştirmiyor, isabeti sayılıyor") { val q = Kurul.ogren(l(80, false, 0f), T0 + 20 * GUN); val r = Kurul.ogren(l(80, true, 0f), T0 + 20 * GUN); val a = Kurul().also { it.durum = q }; val b = Kurul().also { it.durum = r }; val n = l(1, true, 0f)[0]
        a.birlestir(n.l, n.w0, BOS) == b.birlestir(n.l, n.w0, BOS) && q.uyeler[4].sayi.sum() == 80 && q.uyeler[4].dogru.sum() == 0 && r.uyeler[4].dogru.sum() == 80 }
    sina("öğrenci: sessizken kimseyi susturmuyor") { Kurul.ogren(l(80, true, 0f, esli = true), T0 + 20 * GUN).p.sustur.none { it } }
    sina("öğrenci: yanıtlar yalanlayınca sözü geri alınıyor, doğrulayınca duruyor") { val ku = Kurul().also { it.belgele(Kurul.OGRENCI, z, say(27, 30), say(18, 20)) }; fun g(d: Boolean) = Kurul.ogren(l(24, d, 0.3f, z + GUN), z + 9 * GUN, ku.belgeler).p.geri[4]
        g(false) == 0f && g(true) == 1f }
    sina("öğrenci: kaydı ve sınavı yazılıp okunuyor") { val ku = Kurul().also { it.belgele(Kurul.OGRENCI, z, say(27, 30), say(18, 20)); l(6, true, 0.3f).forEach(it::ekle) }; val q = Kurul().also { it.oku(ku.yaz()) }; q.belgeler[4]?.ayni == ku.belgeler[4]?.ayni && q.notlar.indices.all { ayni(q.notlar[it], ku.notlar[it]) } && q.notlar.size == 6 }
    // Motorun içinde.
    fun kos(pay: Float, lo: Float = 3f) = motorKos(5, 8, null, null, her = { m, _, _ -> m.ogrenciKarari(alan(m, "sonKare") as Long, AgModeli.Karar(lo, pay, 0.9f, 0.9f)) })
    val yok = motorKos(5, 8, null, null); val sus = kos(0f); val konusan = kos(0.5f)
    sina("öğrenci: motorda sessizken karar birebir aynı, dediği yargıya yazılıyor") { yok.sn.indices.all { yok.sn[it].contentEquals(sus.sn[it]) } && sus.yargi.last().let { it[15] > 2f && it[16] == 0f } && yok.yargi.last()[15].isNaN() }
    sina("öğrenci: motorda sözü varken payı kadar karara katılıyor") { konusan.yargi.last().let { it[16] > 0.45f } && konusan.sn.map { it[1] }.filter { it.isFinite() }.average() > sus.sn.map { it[1] }.filter { it.isFinite() }.average() + 0.5 }
}

private fun soz() {
    val z = T0 + 10 * GUN; fun iyi(ku: Kurul, i: Int) = ku.belgele(i, z, say(57, 60), say(47, 50))
    fun pay(ku: Kurul, h: Float, a: Float, s: Float) = FloatArray(Kurul.UYE).also { ku.paylar(h, a, s, it) }
    val zin = FloatArray(Kurul.UYE).also { Kurul.paylar(0.5f, 0.3f, 0.2f, it) }
    sina("söz: sınavı olan üye yoksa paylar zincirin kendisi") { pay(Kurul(), 0.5f, 0.3f, 0.2f).contentEquals(zin) }
    val bir = Kurul().also { iyi(it, 2); iyi(it, 3); it.belgele(1, z, say(30, 40), say(22, 40)) }; val p = pay(bir, 0.5f, 0.3f, 0.3f)
    sina("söz: payların toplamı 1, belirtilerinki zincirdeki kadar") { abs(p.sum() - 1) < 1e-5f && abs(p[0] - 0.5f * 0.7f * 0.7f) < 1e-5f }
    sina("söz: aynı sınavı veren iki üyenin payı sıradan bağımsız eşit") { abs(p[2] - p[3]) < 1e-5f }
    sina("söz: sınavda iyi olan, gücü daha büyük ama zayıf olandan çok pay alıyor") { p[2] > p[1] }
    sina("söz: rastgele etiketle sınav yazı tura, söz yok") { Kurul.soz(say(0, 0), say(0, 0), 0f, say(31, 60), say(26, 50), say(31, 60), say(26, 50), 0.6f) == 0f }
    fun s(n: Int, d: Float = 0.95f) = say((n * d).toInt(), n).let { Kurul.soz(say(0, 0), say(0, 0), 0f, it, it, it, it, 0.6f) }
    sina("söz: bölüm sayısıyla büyüyor, basamak yok, tavanı aşmıyor") { val l = (1..120).map { s(it, 1f) }; l.zipWithNext().all { (a, b) -> b >= a && b - a < 0.08f } && l[1] == 0f && l[9] > 0.2f && l.last() > 0.42f && l.all { it <= Kurul.SINAV_PAY } && s(60) > 0.3f }
    fun d(t: Float) = Kurul.soz(say(20, 30), say(10, 20), t, say(77, 90), say(57, 70), say(57, 60), say(47, 50), 0.6f)
    sina("söz: doğal yanıtlar geldikçe sınavın yerini alıyor") { d(0f) > 0.3f && d(1f) < 0.1f && (0..20).map { d(it / 20f) }.zipWithNext().all { (a, b) -> b <= a && a - b < 0.05f } }

    fun yanitlar(n: Int, dogru: Boolean, bas: Long = z + GUN) = List(n) { j -> val y = j % 2 == 0; val l = if (y == dogru) 1.5f else -1.5f; not(bas + j * 3_600_000L, y, floatArrayOf(if (y) 1f else -1f, NAN, l, NAN)) }
    fun geri(ku: Kurul, l: List<Kurul.Not>) = Kurul.ogren(l, z + 20 * GUN, ku.belgeler).p.geri[2]
    val ku = Kurul().also { iyi(it, 2) }
    sina("söz: yanıtlar doğruladıkça duruyor") { geri(ku, yanitlar(12, true)) == 1f }
    sina("söz: 6 ters yanıtta yarıdan aza, 12'de sıfıra iniyor") { geri(ku, yanitlar(6, false)) < 0.5f && geri(ku, yanitlar(12, false)) == 0f }
    sina("söz: susan üye öneride de susuyor") { val q = Kurul().also { iyi(it, 2); it.durum = Kurul.ogren(yanitlar(12, false), z + 20 * GUN, it.belgeler) }; val l = gorus(-1f, NAN, 3f, NAN); val w = FloatArray(Kurul.UYE); q.paylar(0f, 0.4f, 0f, w); val r = q.birlestir(l, w, BOS); r != null && r < -0.9f && q.carpanlar[2] < 0.1f }
    sina("söz: eski sürümün kötü geçmişi yenisini susturmuyor") { val o = Kurul.ogren(yanitlar(16, false, T0), z + GUN, ku.belgeler).p; o.geri[2] > 0.8f && !o.sustur[2] && geri(ku, yanitlar(16, false, T0) + yanitlar(12, true)) > 0.9f }
    sina("söz: eski sürümün iyi geçmişi kötü yenisini taşımıyor") { geri(ku, yanitlar(16, true, T0) + yanitlar(12, false)) < 0.3f }
    sina("söz: günlük ince ayar sürümü değiştirmiyor, geniş sınav değiştiriyor") { val q = Kurul(); iyi(q, 3); q.belgele(3, z + GUN, say(56, 60), say(48, 50)); val a = q.belgeler[3]!!.surum; q.belgele(3, z + 2 * GUN, say(80, 90), say(70, 80)); a == z && q.belgeler[3]!!.surum == z + 2 * GUN }
    sina("söz: açı değişince (dar sınav) sürüm değişmiyor, sınav silinince belge kalkıyor") { val q = Kurul(); iyi(q, 1); q.belgele(1, z + GUN, say(20, 22), say(15, 20)); q.belgele(1, z + 2 * GUN, say(57, 60), say(47, 50)); val a = q.belgeler[1]!!.surum == z; q.belgele(1, z, say(0, 0), say(0, 0)); a && q.belgeler[1] == null }
    sina("söz: sınav yazılıp okunuyor, yanıtsız da") { val q = Kurul().also { it.oku(bir.yaz()) }; (1..3).all { q.belgeler[it]?.ayni == bir.belgeler[it]?.ayni } && q.notlar.isEmpty() }

    ogrenci()
    val on = SeyirModeli.oku(Saglama.al(Base64.getMimeDecoder().decode(File("../../app/src/main/assets/seyir_on.txt").readText()))!!); val dv = motorModeli(1)
    fun kos(q: Kurul?) = FloatArray(4).let { t -> var n = 0; motorKos(5, 8, dv, on, dortUye = true) { m -> m.kurul = q }.also { k -> for (y in k.yargi) { for (i in 0..3) t[i] += y[7 + i]; n++ } } to t.map { it / n } }
    val (a, pa) = kos(null); val (b, pb) = kos(Kurul().also { iyi(it, 3); it.belgele(1, z, say(24, 40), say(24, 40)) })
    sina("söz: motorda sınavı iyi olanın payı büyüyor, belirtilerinki aynı, karar değişiyor") { pb[3] > pa[3] * 1.3f && abs(pb[0] - pa[0]) < 1e-3f && a.sn.indices.maxOf { abs(a.sn[it][1] - b.sn[it][1]) } > 0.1f }
}

fun kesin(): Boolean {
    for ((ad, f) in listOf("Öneri" to ::zincir, "Motor" to ::motor, "Paylar" to ::paylar, "Uçlar" to ::uclar, "Kapı" to ::kapi, "Dosya" to ::dosya, "Bağlam" to ::baglam, "Serbest eğitim" to ::serbest, "Söz hakkı" to ::soz)) { println(ad); f() }
    println("\n$gecen geçti, $dusen düştü"); return dusen == 0
}

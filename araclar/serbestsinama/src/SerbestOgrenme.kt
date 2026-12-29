package serbest

import com.tarikbulbul.cinar.cekirdek.*
import java.io.File
import java.util.Base64
import kotlin.random.Random
import sinama.YapayKisi

val onModel: SeyirModeli by lazy { SeyirModeli.oku(Saglama.al(Base64.getMimeDecoder().decode(File(System.getProperty("varliklar"), "seyir_on.txt").readText()))!!)!! }
private const val GUN_MS = 86_400_000L

/** Bilgisiz gösteri: dağılma bölümü bir önceki odak bölümünün kendisidir, yalnız belirgin bir işaret taşır (baş 12 derece aşağıda, el yüzde). Doğal dağılmada bu işaret yoktur. */
fun gosteri(a: Akis): Akis { val y = Akis(); y.araliklar.addAll(a.araliklar); val dag = BooleanArray(a.n) { i -> a.araliklar.any { it.dagilma && i in it.b until it.s } }; var od = 0; var i = 0
    while (i < a.n) { var s = i + 1; while (s < a.n && !a.kopuk[s]) s++; if (!dag[i]) od = i
        for (q in i until s) y.ekle(if (!dag[i]) a.pencere(q, 1) else a.pencere(minOf(od + (q - i) % 150, a.n - 1), 1).also { it[Akis.BY] -= 12f; it[Akis.GY] -= 12f; it[Akis.BOYUN] += 0.3f }, q == i); i = s }
    return y }

/** Üç açıda birer saatlik yönergeli serbest eğitim ve sınama günleri. Her açının ışığı, oturuşu, kameranın yeri başkadır. */
class UcAci(val no: Int, dk: Int = 60, aci: Int = 3, ters: String = "") {
    val k = Kisi(no); val z0 = 1_798_500_000_000L
    val oturumlar = List(aci) { g -> yonergeliOturum(k, dk, tohum = 11 + g * 7, temel = null, gormez = if (ters == "uyumsuz") 0.3f else 0.12f, yanlis = if (ters == "uyumsuz") 0.2f else 0.04f) }
    /** Hiç görülmemiş üç koşul, otuzar dakika. Satırlar, gerçek durum. */
    val sina = List(3) { g -> serbestOturum(k.k.Gun(Random(no * 5000L + g)), Random(no * 70L + g), 30) }

    val serbest: List<Akis> = oturumlar.mapIndexed { i, o -> o.akis.s.veri().let { if (ters == "gosteri") gosteri(it) else it }.also { a -> if (ters == "rastgele") { val r = Random(no * 91L + i); val l = a.kopya(); a.araliklar.clear()
        // Bölümlerin yeri aynı, etiketi yazı tura.
        var b = 0; while (b < l.n) { val s = l.kopuk.nextSetBit(b + 1).let { if (it < 0) l.n else it }; if (r.nextBoolean()) a.araliklar.add(Akis.Aralik(b, s, true, Ad.ADIM, false)); b = s } } } }
    val yanit: List<Akis> = oturumlar.map { it.akis.s.yanitVerisi().also { a -> if (ters == "rastgele" || ters == "gosteri") a.araliklar.clear() } }
    private fun capalar(o: YonergeliOturum): List<Triple<Int, Int, Boolean>> { val v = o.akis.s.yanitVerisi(); return v.araliklar.map { Triple(it.b, it.s, it.dagilma) } }
    /** Derin ağın belleği: yanıtlar (seçili) ve dört dakikada bir etiketsiz an. Üç oturum aynı gündedir. */
    val bellek: List<Ani> = if (ters == "rastgele" || ters == "gosteri") emptyList() else oturumlar.flatMapIndexed { i, o -> val b = Bellek(); val v = o.akis.s.yanitVerisi(); val zz = z0 + i * 4_000_000L
        capalar(o).forEachIndexed { j, (x, s, d) -> b.ekle(zz + j * 60_000L, 1, i + 1, if (d) Etiket.DAGILMA else Etiket.ODAK, true, List(s - x) { v.pencere(x + it, 1) }) }
        o.akis.s.akis.baslar(1300).forEachIndexed { j, x -> b.ekle(Ani(zz + j * 240_000L + 7, 1, i + 1, Etiket.YOK, 0, false, Ani.sikistir(o.akis.s.akis.pencere(x)))) }; b.anilar }
}

fun disKoy(a: Akis) = a.also { it.haritala(harita) }
fun auc(l: List<Pair<Boolean, Float>>): Double { val d = l.filter { it.first }.map { it.second }; val z = l.filter { !it.first }.map { it.second }; return if (d.isEmpty() || z.isEmpty()) Double.NaN else d.sumOf { x -> z.count { it < x } + 0.5 * z.count { it == x } } / d.size / z.size }
fun denge(l: List<Pair<Boolean, Float>>): Double { val a = l.filter { it.first }; val b = l.filter { !it.first }; return if (a.isEmpty() || b.isEmpty()) Double.NaN else (a.count { it.second > 0 }.toDouble() / a.size + b.count { it.second <= 0 }.toDouble() / b.size) / 2 }

/** Bir modelin görülmemiş koşullardaki sonucu: ayırma gücü, dengeli isabet, ortalama pay. */
class Sonuc(val auc: Double, val denge: Double, val pay: Double)
/** Dört yöntemin, uygulamadaki zincirle birlikte sınanması. Belirtiler burada kabadır. */
fun sinaHepsi(t: List<Kayitli>, h: Davranis?, a: AgModeli?, s: SeyirModeli?, yer: Int = 4): Map<String, Sonuc> {
    val m = HashMap<String, ArrayList<Triple<Boolean, Float, Float>>>(); fun koy(ad: String, y: Boolean, l: Float, p: Float) { if (!l.isNaN()) m.getOrPut(ad) { ArrayList() }.add(Triple(y, l, p)) }
    val aucG = HashMap<String, ArrayList<Double>>()
    for (q in t) {
        val b0 = m.mapValues { it.value.size }
        val ak = Akis(); q.satirlar.forEachIndexed { i, v -> ak.ekle(v, i == 0) }; disKoy(ak)
        val hs = HeceKurucu.akistan(ak); val baz = Baz.kur(hs.map { it.second }); val x = hs.map { Hece.olcekle(it.second, baz, null) }
        val bag = Ani.baglam(ak.baslar(300).filter { gercek(q, it) != true }.map { Ani.sikistir(ak.pencere(it)) })
        for (b in ak.baslar(60)) { val y = gercek(q, b) ?: continue; val p = ak.pencere(b)
            val d = (0 until 120).map { p[it * Akis.KANAL + Akis.DISARI] }.filter { !it.isNaN() }; val e = if (d.isEmpty()) 0f else (-1.5f + 6f * d.average().toFloat()).coerceIn(-1.5f, 3f)
            koy("belirti", y, e, 1f); var z = e
            h?.karar(p)?.let { koy("hareket", y, it.l, it.pay); z = (1 - it.pay) * z + it.pay * it.l }
            a?.karar(p, 1, yer, bag)?.let { koy("derin", y, it.l, it.pay); val w = it.pay.coerceAtMost(0.85f); z = (1 - w) * z + w * it.l }
            val i = (b + 120) / 20; if (i <= x.size) s?.karar(x.subList(maxOf(0, i - 45), i))?.let { koy("seyir", y, it.l, it.pay); koy("s.tanidik", y, it.l, it.tanidik); koy("s.kesin", y, it.l, 1 - it.belirsizlik); val w = it.pay.coerceIn(0f, 0.5f); z = (1 - w) * z + w * it.l }
            koy("birlikte", y, z, 1f) }
        for ((ad, l) in m) aucG.getOrPut(ad) { ArrayList() }.add(auc(l.drop(b0[ad] ?: 0).map { it.first to it.second }))
    }
    return m.mapValues { (ad, l) -> Sonuc(aucG.getValue(ad).filter { !it.isNaN() }.average(), denge(l.map { it.first to it.second }), l.map { it.third.toDouble() }.average()) }
}
fun degisim(a: FloatArray, b: FloatArray, r: IntRange): Double { var d = 0.0; var t = 0.0; for (i in r) { d += (a[i] - b[i]).toDouble().let { it * it }; t += b[i].toDouble() * b[i] }; return kotlin.math.sqrt(d / t) }

/** Üretimdeki yol: Merkez.davranisKayitlari (bu açının serbest eğitimi ve yanıtları). */
fun hareketKur(u: UcAci, yer: Int = 0): Davranis? = Davranis.egit(listOf(Davranis.Kayit(disKoy(u.serbest[yer].kopya()))) + listOfNotNull(u.yanit[yer].takeIf { it.n > 0 }?.let { Davranis.Kayit(disKoy(it.kopya()), 3) }), harita, 1)
/** Derin ağın eğitimi uzundur: ölçümler arasında saklanır (kasa klasörü verilirse). */
class AgSonucu(val model: AgModeli?, val neden: AgEgitimi.Neden, val sure: Long)
fun agAl(u: UcAci, ad: String): AgSonucu { val f = System.getProperty("kasa")?.let { File(it, "ag_${ad}_${u.no}.bin") }
    if (System.getProperty("derinsiz") != null) return AgSonucu(null, AgEgitimi.Neden.DURDU, 0)
    if (f != null && f.exists()) return AgSonucu(f.readBytes().takeIf { it.isNotEmpty() }?.let { AgModeli.oku(it) }, AgEgitimi.Neden.KABUL, 0)
    val c = agKur(u); f?.writeBytes(c.model?.yaz() ?: ByteArray(0)); return AgSonucu(c.model, c.neden, c.sure) }
fun agKur(u: UcAci) = AgEgitimi.egit(u.bellek, u.serbest.mapIndexed { i, a -> AgEgitimi.Kayit(1, i + 1, a, u.z0 + i) }, null, true, u.z0 + 20_000_000L)
fun seyirDizileri(u: UcAci) = u.serbest.flatMap { SeyirEgitimi.ileriDizileri(it, null, true) }
fun seyirKur(d: List<Dizi>, u: UcAci) = SeyirEgitimi.egit(d, onModel.oruntu, null, onModel, SeyirEgitimi.Ayar(true, false, 1, 3), u.z0)

fun yaz(baslik: String, l: List<Map<String, Sonuc>>) {
    println(baslik)
    for (ad in listOf("belirti", "hareket", "derin", "seyir", "s.tanidik", "s.kesin", "birlikte")) { val q = l.mapNotNull { it[ad] }; if (q.isEmpty()) continue
        println("  ${ad.padEnd(9)} ${"%2d".format(q.size)} kişi   ayırma ${"%5.1f".format(q.map { it.auc }.average() * 100)} ±${"%.1f".format(ortHata(q.map { it.auc }) * 100)}   denge ${"%5.1f".format(q.map { it.denge }.average() * 100)} ±${"%.1f".format(ortHata(q.map { it.denge }) * 100)}   pay ${"%5.1f".format(q.map { it.pay }.average() * 100)}") }
}
/** Kişi kişi fark. */
fun fark(ad: String, a: List<Map<String, Sonuc>>, b: List<Map<String, Sonuc>>) { val c = StringBuilder("  fark $ad:")
    for (q in listOf("hareket", "derin", "seyir", "birlikte")) { val f = a.indices.mapNotNull { i -> val x = a[i][q]; val y = b[i][q]; if (x == null || y == null) null else (y.auc - x.auc) * 100 }; val g = a.indices.mapNotNull { i -> val x = a[i][q]; val y = b[i][q]; if (x == null || y == null) null else (y.denge - x.denge) * 100 }
        if (f.isNotEmpty()) c.append("  $q ayırma %+.1f ±%.1f (%d/%d) denge %+.1f ±%.1f (%d/%d);".format(f.average(), ortHata(f), f.count { it > 0 }, f.size, g.average(), ortHata(g), g.count { it > 0 }, g.size)) }
    println(c) }

/** Uçtan uca denetim: ağ gerçekten eğitiliyor mu, ne kadar söz alıyor. */
fun ogrenmeOlc(n: Int, bas: Int, sec: Set<String>) {
    val ters = sec.firstOrNull { it in setOf("uyumsuz", "rastgele", "gosteri") } ?: ""
    class S(val once: Map<String, Sonuc>, val sonra: Map<String, Sonuc>, val not: String)
    val s = kisiler(n) { i -> val u = UcAci(i + bas, ters = ters); val not = StringBuilder("kişi ${i + bas}: ")
        val bl = u.oturumlar.flatMap { it.akis.s.bloklar }; val et = bl.filter { it.etiket != null }
        not.append("bölüm ${bl.size}, etiketli ${et.size} (${u.serbest.sumOf { it.n } / 300} dk), yanıt ${u.yanit.sumOf { it.araliklar.size }}\n")
        val d = seyirDizileri(u); val hece = u.serbest.sumOf { HeceKurucu.akistan(it).size }
        not.append("   seyir: ${hece} hece, 15 heceden uzun bölüm ${et.count { (it.s - it.b) / 20 >= 15 }}, dizi ${d.size}, olay odak ${d.filter { it.y < 0.5f }.distinctBy { it.olay }.size} dağılma ${d.filter { it.y > 0.5f }.distinctBy { it.olay }.size}")
        val sc = seyirKur(d, u); val sm = sc.model; not.append(", sonuç ${sc.neden}")
        sm?.let { not.append(", donuk ${it.sonuc.donuk}, değişim: yinelemeli %.3f baş %.3f, oturum %d/%d %d/%d, güç %.2f".format(degisim(it.aglar[0].w, onModel.aglar[0].w, 0 until Seyir.O_A), degisim(it.aglar[0].w, onModel.aglar[0].w, Seyir.O_A until Seyir.BOY), it.sonuc.oturumOdak.dogru, it.sonuc.oturumOdak.n, it.sonuc.oturumDagilma.dogru, it.sonuc.oturumDagilma.n, it.sonuc.guc)) }
        val ol = AgEgitimi.olaylar(u.bellek, u.serbest.mapIndexed { q, a -> AgEgitimi.Kayit(1, q + 1, a, u.z0 + q) }, u.z0)
        not.append("\n   derin: olay odak ${ol.count { it.y == 0f }} dağılma ${ol.count { it.y == 1f }}, pencere ${ol.sumOf { it.v.size }}")
        val ac = if ("derinsiz" in sec) AgSonucu(null, AgEgitimi.Neden.DURDU, 0) else agAl(u, ters.ifEmpty { "olagan" }); val am = ac.model; not.append(", sonuç ${ac.neden}, süre ${ac.sure / 1000} sn")
        am?.sonuc?.let { not.append(", oturum %d/%d %d/%d, açı dışı %d/%d %d/%d, güç %.2f, yeni açı %.2f".format(it.oturumOdak.dogru, it.oturumOdak.n, it.oturumDagilma.dogru, it.oturumDagilma.n, it.aciOdak.dogru, it.aciOdak.n, it.aciDagilma.dogru, it.aciDagilma.n, it.guc, it.yeniAciGucu)) }
        am?.let { not.append(", değişim %.3f".format(degisim(it.aglar[0].w, Ag.kur(17).w, 0 until Ag.BOY))) }
        val h = hareketKur(u); not.append("\n   hareket: ${h?.sonuc?.let { "pencere ${it.pencere}, çalışma ${it.calisma} dağılma ${it.bilinen} yeni ${it.yeni}, ayık ${it.ayik}, güç ${"%.2f".format(it.guc)}" } ?: "model yok"}")
        S(sinaHepsi(u.sina, null, null, onModel), sinaHepsi(u.sina, h, am, sm ?: onModel), not.toString()) }
    s.forEach { println(it.not) }
    yaz("\nEğitimden önce, görülmemiş üç koşul ($n kişi)", s.map { it.once }); yaz("Üç açıda birer saat serbest eğitimden sonra ${ters}", s.map { it.sonra }); fark("sonra - önce", s.map { it.once }, s.map { it.sonra })
}


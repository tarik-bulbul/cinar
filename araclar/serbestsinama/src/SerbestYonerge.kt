package serbest

import com.tarikbulbul.cinar.cekirdek.*
import kotlin.random.Random
import sinama.YapayKisi

/** Yönergeli oturumun sonucu. gercek: satır başına dağılma mı. uydu: bölüm başına, istenen yapıldı mı. */
class YonergeliOturum(val akis: SerbestAkisi, val gercek: List<Boolean>, val uydu: Map<YonergeBlok, Boolean>, val soru: Int, val gorduSorusu: Int)

/** Yapay kişi yönergelere uyar. Bir payını görmez ve kendi hâlinde sürer, bir payını geç görür. yanitlar: sorulara karşılık verir mi. */
fun yonergeliOturum(k: Kisi, dk: Int, gormez: Float = 0.12f, gec: Float = 0.12f, yanlis: Float = 0.04f, yanitlar: Boolean = true, tohum: Int = 0, bitir: Boolean = true, temel: Davranis? = k.temel): YonergeliOturum {
    val r = Random(k.no * 101L + 17 + tohum); val gun = if (tohum == 0) k.gun else k.k.Gun(Random(k.no * 313L + tohum)); val m = YapayMotor(temel, k.fotolar); val s = Serbest(T0); val a = SerbestAkisi(s, setOf("Defter", "Tablet"), k.no * 7L + tohum)
    val g = ArrayList<Boolean>(); val uydu = HashMap<YonergeBlok, Boolean>(); var dag = false; val tampon = ArrayDeque<FloatArray>(); var kalan = 0; var istek: Boolean? = null; var istekAni = 0L; var sira = 0; var soru = 0; var gs = 0
    var gorulmedi = false; var sonBlok: YonergeBlok? = null; var gecti = false; var kopuk = true; var acikAni = 0L
    val resim = { _: Int -> listOf(ByteArray(1)) }
    fun don(d: Boolean, n: Int) { dag = d; tampon.clear(); kalan = n }
    fun gercekAralik(b: Int, e: Int): Boolean { var n = 0; for (i in b until minOf(e, g.size)) if (g[i]) n++; return n * 2 > e - b }
    fun sorulariYanitla(t: Long) { while (true) { val q = a.sorular.acik ?: break; soru++; val b = q.blok?.b ?: q.b; val e = q.blok?.s ?: (q.b + Akis.PENCERE); val y = gercekAralik(b, e) != (r.nextFloat() < yanlis); a.sorular.yanitla(t, if (y) Etiket.DAGILMA else Etiket.ODAK) } }
    for (sn in 0 until dk * 60) { val t = T0 + sn * 1000L
        // Kişinin durumu.
        if (a.sira != sira) { sira = a.sira; val q = a.blok!!
            if (q !== sonBlok) { sonBlok = q; gorulmedi = r.nextFloat() < gormez; gecti = r.nextFloat() < gec; uydu[q] = !gorulmedi || q.dagilma == dag }
            if (!gorulmedi) { istek = q.dagilma; istekAni = t + if (gecti) 9_000L + r.nextInt(9_000) else 1_000L + r.nextInt(2_000) ; gecti = false } }
        if (istek != null && t >= istekAni) { don(istek!!, 9999); istek = null }
        if (!a.turda && kalan > 5000) don(r.nextFloat() < 0.35f, 100 + r.nextInt(1500))
        for (i in 0 until 5) { if (tampon.isEmpty()) { if (kalan <= 0) don(!dag, if (dag) 600 + r.nextInt(2000) else 100 + r.nextInt(900)); val n = minOf(kalan, 300 + r.nextInt(600)); tampon.addAll(gun.satirlar(dag, n)); kalan -= n }
            val once = s.n; m.ver(t + i * 200L, tampon.removeFirst(), kopuk, s); kopuk = false; while (g.size > once) g.removeAt(g.size - 1); if (s.n > once) g.add(dag) }
        if (a.tik(t + 999, true, true, resim)) acikAni = t
        if (yanitlar && t - acikAni >= 2_000) {
            if (a.asama == SerbestAkisi.Asama.GORDUN) { gs++; a.gordu(t + 999, if (gorulmedi) YonergeBlok.Gordu.GORMEDI else if (gercekAralik(a.blok!!.b, (a.blok!!.b + a.blok!!.s) / 2) != a.blok!!.dagilma) YonergeBlok.Gordu.GEC else YonergeBlok.Gordu.GORDU) }
            if (a.asama == SerbestAkisi.Asama.NE) a.neYapiyordu(t + 999, if (gercekAralik(a.blok!!.b, a.blok!!.s)) Etiket.DAGILMA else Etiket.ODAK)
            sorulariYanitla(t + 999)
        }
    }
    if (bitir) { val t = T0 + dk * 60_000L; a.bitir(t, resim); if (yanitlar) sorulariYanitla(t) }
    return YonergeliOturum(a, g, uydu, soru, gs)
}

private fun yanlisMi(o: YonergeliOturum, q: YonergeBlok): Boolean { var n = 0; for (i in q.b until q.s) if (o.gercek[i] != q.dagilma) n++; return n * 2 > q.s - q.b }

/** Aykırı bulma: yönergeye uyulmayan bölümlerin ne kadarı yakalanıyor, uyulanların ne kadarı boşuna soruluyor. */
fun aykiriOlc(n: Int) {
    val o = kisiler(n) { no -> yonergeliOturum(Kisi(no), 60, gormez = 0.15f, yanitlar = false, bitir = false).also { x -> x.akis.s.bloklar.forEach { it.gordu = YonergeBlok.Gordu.SORULMADI }; x.akis.s.hesapla() } }
    println("$n yapay kişi, 60 dk, ${o.sumOf { it.akis.s.bloklar.size } / n} bölüm/oturum. Aykırı eşiği | uyulmayanı yakalama | boşuna sorma | kalan yanlış etiket")
    for (ay in listOf(-0.15f, -0.05f, 0f, 0.05f, 0.1f, 9f)) for (uz in listOf(1.3f, 1.6f, 9f)) {
        var y = 0; var yk = 0; var d = 0; var dk = 0
        for (x in o) { x.akis.s.ayrilik = ay; x.akis.s.uzaklik = uz; x.akis.s.hesapla(); for (q in x.akis.s.bloklar) if (yanlisMi(x, q)) { y++; if (q.aykiri) yk++ } else { d++; if (q.aykiri) dk++ } }
        println("  %5.2f %4.1f | %5.1f | %5.1f | %5.1f".format(ay, uz, 100.0 * yk / y, 100.0 * dk / d, 100.0 * (y - yk) / (y - yk + d - dk)))
    }
}

/** Oturumun verdiği verinin miktarı ve doğruluğu, sonra hiç görülmemiş günlerde ne kazandırdığı. */
fun yonergeOlc(n: Int, dk: Int = 60, bas: Int = 0) {
    val adlar = listOf("Yalnız ileri eğitim", "+ yönergesiz oturumdan 10 yanıt", "+ yönergeler, hepsi doğru sayılsa", "+ yönergeler, aykırılar atılınca", "+ yönergeler, sorulup düzeltilince", "+ aynısı, yanıtlar da katılınca", "İleri eğitim yok: yalnız serbest eğitim")
    val s = kisiler(n) { sira -> val no = sira + bas; val k = Kisi(no); val o = yonergeliOturum(k, dk); val q = o.akis.s
        val sina = List(3) { g -> serbestOturum(k.k.Gun(Random(no * 5000L + g)), Random(no * 70L + g), 30) }
        fun puan(l: List<Davranis.Kayit>): Double { val m = Davranis.egit(l, harita, 1) ?: return Double.NaN
            return sina.map { t -> val a = Akis().also { a -> t.satirlar.forEachIndexed { i, v -> a.ekle(v, i == 0) } }; val l2 = a.baslar(60).mapNotNull { b -> gercek(t, b)?.let { it to m.karar(a.pencere(b)).l } }
                val d = l2.filter { it.first }.map { it.second }; val z = l2.filter { !it.first }.map { it.second }; d.sumOf { x -> z.count { it < x } + 0.5 * z.count { it == x } } / d.size / z.size }.average() }
        val ileri = Davranis.Kayit(k.ileri)
        fun bolum(sec: (YonergeBlok) -> Boolean?) = yanitAkisi(q.akis, q.bloklar.mapNotNull { x -> sec(x)?.let { Triple(x.b, x.s, it) } }, false)
        val serbest = k.oturum.let { so -> val (s1, _) = oynat(so, k.temel, k.fotolar); yanitAkisi(s1.akis, s1.sorulacaklar(emptyList(), 10).map { b -> var c = 0; for (i in b until b + 120) if (so.gercek[i]) c++; val (x, y) = s1.yanitAraligi(b); Triple(x, y, c > 60) }) }
        val veri = q.veri(); val yanit = q.yanitVerisi()
        var dogru = 0; var top = 0; for (x in q.bloklar) x.etiket?.let { y -> for (i in x.b until x.s) { top++; if (o.gercek[i] == y) dogru++ } }
        doubleArrayOf(puan(listOf(ileri)), puan(listOf(ileri, Davranis.Kayit(serbest, 3))), puan(listOf(ileri, Davranis.Kayit(bolum { it.dagilma }))), puan(listOf(ileri, Davranis.Kayit(bolum { x -> if (x.aykiri || x.soz != Etiket.YOK) null else x.dagilma }))), puan(listOf(ileri, Davranis.Kayit(veri))),
            puan(listOf(ileri, Davranis.Kayit(veri), Davranis.Kayit(yanit, 3))), puan(listOf(Davranis.Kayit(veri), Davranis.Kayit(yanit, 3))),
            top / 300.0, dogru.toDouble() / top, o.soru.toDouble(), o.gorduSorusu.toDouble(), q.bloklar.size.toDouble(), yanit.n / 300.0)
    }
    val m = ort(s); println("$n yapay kişi, $dk dk. Yönergeyle etiketlenen ${"%.1f".format(m[7])} dk, doğru satır %${"%.1f".format(m[8] * 100)}, bölüm ${"%.1f".format(m[11])}, 'gördün mü' ${"%.1f".format(m[10])}, görüntülü soru ${"%.1f".format(m[9])}, yanıtlardan ${"%.1f".format(m[12])} dk")
    adlar.forEachIndexed { i, a -> val f = s.map { it[i] - it[0] }.filter { !it.isNaN() }; println("  ${a.padEnd(42)} ${"%5.1f".format(m[i] * 100)}   fark ${"%+.1f".format(f.average() * 100)} ±${"%.1f".format(ortHata(f) * 100)}   artan ${f.count { it > 0 }}/${f.size}") }
}

/** Aynı verinin değişik biçimleri: davranış adı, kullanıcının sözünün işareti, kısmi bölümler. */
fun bicimOlc(n: Int, bas: Int = 0) {
    val adlar = listOf("Yalnız ileri eğitim", "Aykırılar ve düzeltilenler atılır", "Düzeltilir, adlı, söz işaretli", "Düzeltilir, adsız, söz işaretli", "Düzeltilir, adsız, söz işaretsiz", "Adsız, işaretsiz + yanıtlar")
    val s = kisiler(n) { sira -> val no = sira + bas; val k = Kisi(no); val o = yonergeliOturum(k, 60); val q = o.akis.s
        val sina = List(3) { g -> serbestOturum(k.k.Gun(Random(no * 5000L + g)), Random(no * 70L + g), 30) }
        fun puan(vararg l: Davranis.Kayit): Double { val m = Davranis.egit(l.toList(), harita, 1) ?: return Double.NaN
            return sina.map { t -> val a = Akis().also { a -> t.satirlar.forEachIndexed { i, v -> a.ekle(v, i == 0) } }; val l2 = a.baslar(60).mapNotNull { b -> gercek(t, b)?.let { it to m.karar(a.pencere(b)).l } }
                val d = l2.filter { it.first }.map { it.second }; val z = l2.filter { !it.first }.map { it.second }; d.sumOf { x -> z.count { it < x } + 0.5 * z.count { it == x } } / d.size / z.size }.average() }
        val ileri = Davranis.Kayit(k.ileri); fun a(f: (Akis.Aralik) -> Boolean) = Davranis.Kayit(q.veri().also { it.araliklar.retainAll(f) })
        val at = yanitAkisi(q.akis, q.bloklar.mapNotNull { x -> if (x.aykiri || x.soz != Etiket.YOK || x.etiket == null) null else Triple(x.b, x.s, x.dagilma) }, false)
        doubleArrayOf(puan(ileri), puan(ileri, Davranis.Kayit(at)), puan(ileri, a { true }), puan(ileri, a { it.dagilma || it.etiketli }), puan(ileri, a { it.dagilma && !it.etiketli }), puan(ileri, a { it.dagilma && !it.etiketli }, Davranis.Kayit(q.yanitVerisi(), 3))) }
    val m = ort(s); println("$n yapay kişi, ilk ${bas + 1}")
    adlar.forEachIndexed { i, a -> val f = s.map { it[i] - it[0] }; println("  ${a.padEnd(38)} ${"%5.1f".format(m[i] * 100)}   fark ${"%+.1f".format(f.average() * 100)} ±${"%.1f".format(ortHata(f) * 100)}   artan ${f.count { it > 0 }}/$n") }
}

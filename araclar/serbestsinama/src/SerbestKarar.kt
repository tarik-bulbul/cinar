package serbest

import com.tarikbulbul.cinar.cekirdek.*
import kotlin.math.abs
import kotlin.random.Random
import kotlin.random.asJavaRandom

/** Bir an: gerçek durum, dört üyenin logiti ve o anki güven çarpanı (pay / güç). */
class An(val gun: Int, val y: Boolean?, val l: FloatArray, val c: FloatArray)
class Egitilmis(val h: Davranis?, val a: AgModeli?, val s: SeyirModeli?)

/** Belirtilerin iki hâli: "zayif" yalnız işin dışına bakışı sayar, "iyi" her dağılmada orta güçte ve gürültülü bir işaret verir. */
fun anlar(u: UcAci, e: Egitilmis, iyi: Boolean, yer: Int = 4): List<An> = u.sina.flatMapIndexed { g, q ->
    val ak = Akis(); q.satirlar.forEachIndexed { i, v -> ak.ekle(v, i == 0) }; disKoy(ak); val hs = HeceKurucu.akistan(ak); val baz = Baz.kur(hs.map { it.second }); val x = hs.map { Hece.olcekle(it.second, baz, null) }
    val bag = Ani.baglam(ak.baslar(300).filter { gercek(q, it) != true }.map { Ani.sikistir(ak.pencere(it)) }); val r = Random(u.no * 31L + g).asJavaRandom(); var ar = 0f
    ak.baslar(60).map { b -> val p = ak.pencere(b); val y = gercek(q, b); val l = FloatArray(4) { Float.NaN }; val c = FloatArray(4)
        ar = 0.7f * ar + 0.71f * r.nextGaussian().toFloat()
        val d = (0 until 120).map { p[it * Akis.KANAL + Akis.DISARI] }.filter { !it.isNaN() }
        l[0] = if (iyi) (if (y == true) 0.9f else -0.9f) + ar else if (d.isEmpty()) 0f else (-1.5f + 6f * d.average().toFloat()).coerceIn(-1.5f, 3f)
        e.h?.karar(p)?.let { l[1] = it.l; c[1] = if (e.h.sonuc.guc > 0) it.pay / e.h.sonuc.guc else 0f }
        e.a?.karar(p, 1, yer, bag)?.let { l[2] = it.l; c[2] = if (e.a.sonuc.yeniAciGucu > 0) it.pay / e.a.sonuc.yeniAciGucu else 0f }
        val i = (b + 120) / 20; if (i <= x.size) e.s?.karar(x.subList(maxOf(0, i - 45), i))?.let { l[3] = it.l; c[3] = if (e.s.sonuc.guc > 0) it.pay / e.s.sonuc.guc else 0f }
        An(g, y, l, c) } }

/** Son karar: birleşim ve dalgın süzgeci. Dönüş: [birleşimin dengesi, dalgının dengesi, yakalanan dağılma bölümü oranı, saatte boşuna uyarı] ve kararlar. */
class KararSonucu(val o: DoubleArray, val isaret: List<Boolean>, val dalgin: List<Boolean>, val pay: DoubleArray)
fun kararVer(l: List<An>, guc: FloatArray, ku: Kurul?, haric: Int = -1): KararSonucu {
    val isa = ArrayList<Boolean>(); val dal = ArrayList<Boolean>(); val py = DoubleArray(4); var dg = 0.05f; var gun = -1; val b1 = ArrayList<Pair<Boolean, Float>>(); val b2 = ArrayList<Pair<Boolean, Float>>()
    var bolum = 0; var yaka = 0; var icinde = false; var yakalandi = false; var bosuna = 0; var uyari = false; var odakN = 0; var son = 99
    for (a in l) { if (a.gun != gun) { gun = a.gun; dg = 0.05f; if (icinde) { bolum++; if (yakalandi) yaka++ }; icinde = false; uyari = false }
        val p = FloatArray(4) { i -> if (i == 0 || i == haric || a.l[i].isNaN()) 0f else (guc[i] * a.c[i]).coerceIn(0f, floatArrayOf(0f, .85f, .85f, .5f)[i]) }
        val w = FloatArray(4); ku?.paylar(p[1], p[2], p[3], w) ?: Kurul.paylar(p[1], p[2], p[3], w)
        for (i in 0..3) py[i] += w[i].toDouble() / l.size
        val z = Kurul.oneri(a.l, w); repeat(12) { val bek = dg * (1 - 1f / 45) + (1 - dg) / 480f; dg = OdakModeli.sigmoid(OdakModeli.logit(bek) + z * 0.14f) }
        isa.add(z > 0); dal.add(dg > 0.5f); val y = a.y; son = if (y == false) son + 1 else 0
        if (y == true && !icinde) { icinde = true; yakalandi = false } else if (y == false && icinde) { icinde = false; bolum++; if (yakalandi) yaka++ }
        if (y == true && dg > 0.7f) yakalandi = true
        if (dg > 0.7f && !uyari) { uyari = true; if (y == false && son > 3) bosuna++ } else if (dg < 0.35f) uyari = false
        if (y != null) { b1.add(y to z); b2.add(y to dg - 0.5f); if (!y) odakN++ } }
    if (icinde) { bolum++; if (yakalandi) yaka++ }
    return KararSonucu(doubleArrayOf(denge(b1) * 100, denge(b2) * 100, 100.0 * yaka / bolum.coerceAtLeast(1), bosuna / (odakN * 12 / 3600.0)), isa, dal, py)
}

fun egitilmis(u: UcAci, ters: String, havuz: Boolean = false): Egitilmis { val h = if (!havuz) hareketKur(u) else Davranis.egit(u.serbest.map { Davranis.Kayit(disKoy(it.kopya())) } + u.yanit.filter { it.n > 0 }.map { Davranis.Kayit(disKoy(it.kopya()), 3) }, harita, 1)
    return Egitilmis(h, agAl(u, ters.ifEmpty { "olagan" }).model, seyirKur(seyirDizileri(u), u).model ?: onModel) }

fun belgeli(e: Egitilmis) = Kurul().also { k -> e.h?.sonuc?.let { k.belgele(1, 1, it.sinavOdak, it.sinavDagilma) }; e.a?.sonuc?.let { k.belgele(2, 1, it.sinavOdak, it.sinavDagilma) }; e.s?.sonuc?.let { k.belgele(3, 1, it.oturumOdak, it.oturumDagilma) } }
/** düzenler: "zincir|kurul,tavan". İlk düzen bugünkü kuraldır (tavan 0.15). Seyir eğitimi burada hep yenidir. */
fun kararOlc(n: Int, bas: Int, ters: String, duzen: List<String>) {
    val kosullar = listOf(false, true); val ad = listOf("belirtiler", "hareket", "derin", "seyir")
    val t = kisiler(n) { i -> val u = UcAci(i + bas, ters = ters); val e = egitilmis(u, ters, "havuz" in duzen); u to kosullar.map { anlar(u, e, it) }.let { it to e } }
    println("güçler (hareket, derin yeni açı, seyir): " + t.joinToString("  ") { (_, q) -> "%.2f/%.2f/%.2f".format(q.second.h?.sonuc?.guc ?: 0f, q.second.a?.sonuc?.yeniAciGucu ?: 0f, q.second.s?.sonuc?.guc ?: 0f) })
    fun guc(e: Egitilmis, tavan: Float): FloatArray { val bos = AgModeli.Sayi(0, 0); fun g(o: AgModeli.Sayi, d: AgModeli.Sayi, enCok: Float) = Kurul.soz(bos, bos, 0f, o, d, o, d, enCok, tavan)
        return floatArrayOf(0f, e.h?.sonuc?.guc ?: 0f, e.a?.sonuc?.let { minOf(g(it.oturumOdak, it.oturumDagilma, 0.75f), Kurul.guvenPayi(it.aciOdak, it.aciDagilma) * 0.75f) } ?: 0f, if (e.s?.sonuc?.onEgitim == true) 0.12f else e.s?.sonuc?.let { g(it.oturumOdak, it.oturumDagilma, 0.6f) } ?: 0f) }
    fun ver(a: String, e: Egitilmis, l: List<An>, tavan: Float, haric: Int = -1) = kararVer(l, guc(e, tavan), if (a == "zincir") null else belgeli(e), haric)
    for ((k, iyi) in kosullar.withIndex()) { println("\n### belirtiler ${if (iyi) "orta güçte" else "zayıf"}"); var ilk: List<KararSonucu>? = null
        for (i in 1..3) { val q = t.map { (_, v) -> denge(v.first[k].filter { it.y != null && !it.l[i].isNaN() }.map { it.y!! to it.l[i] }) * 100 }.filter { !it.isNaN() }; println("  ${ad[i]} tek başına %.1f ±%.1f".format(q.average(), ortHata(q))) }
        for (d in duzen.filter { it != "havuz" }) { val (a, b) = d.split(","); val r = t.map { (_, v) -> ver(a, v.second, v.first[k], b.toFloat()) }; if (ilk == null) ilk = r
            val c = StringBuilder("  %-12s".format(d)); val adlar = listOf("birleşim", "dalgın", "yakalama", "boşuna/sa"); for (j in 0..3) { val f = r.indices.map { r[it].o[j] - ilk[it].o[j] }; c.append("  ${adlar[j]} %.1f (%+.1f ±%.1f, %d/%d)".format(r.map { it.o[j] }.average(), f.average(), ortHata(f), f.count { it > 0 }, f.size)) }
            println(c); println("     pay: " + ad.indices.joinToString(" ") { j -> "${ad[j]} %.0f".format(r.map { it.pay[j] }.average() * 100) } + " | çıkarılınca değişen karar % (dalgın %), dengede kayıp: " + (1..3).joinToString("  ") { j ->
                val s = t.map { (_, v) -> ver(a, v.second, v.first[k], b.toFloat(), j) }; "${ad[j]} %.1f (%.1f) %+.1f".format(r.indices.map { q -> 100.0 * r[q].isaret.indices.count { r[q].isaret[it] != s[q].isaret[it] } / r[q].isaret.size }.average(), r.indices.map { q -> 100.0 * r[q].dalgin.indices.count { r[q].dalgin[it] != s[q].dalgin[it] } / r[q].dalgin.size }.average(), r.indices.map { r[it].o[1] - s[it].o[1] }.average()) }) } }
}

/** Hareket modeli: yalnız bu açının serbest eğitimi ile öteki açılarınki de katılınca, görülmemiş koşullarda. */
fun acilarOlc(n: Int, bas: Int) {
    val ad = listOf("yalnız bu açı", "ötekiler olduğu gibi", "ötekiler oturtulmuş")
    val t = kisiler(n) { i -> val u = UcAci(i + bas); ad.indices.map { v -> val l = arrayListOf(disKoy(u.serbest[0].kopya())); if (v > 0) for (j in 1..2) l.add(disKoy(if (v == 1) u.serbest[j].kopya() else u.serbest[j].kopya().oturt(u.serbest[0])))
        val h = Davranis.egit(l.map { Davranis.Kayit(it) } + listOfNotNull(u.yanit[0].takeIf { it.n > 0 }?.let { Davranis.Kayit(disKoy(it.kopya()), 3) }), harita, 1)
        val s = sinaHepsi(u.sina, h, null, null)["hareket"]; doubleArrayOf(s?.auc ?: 0.5, s?.denge ?: 0.5, (s?.pay ?: 0.0), h?.sonuc?.guc?.toDouble() ?: 0.0).map { it * 100 } } }
    ad.forEachIndexed { v, a -> println(a.padEnd(24) + listOf("ayırma", "denge", "pay", "güç").mapIndexed { j, b -> val f = t.map { it[v][j] - it[0][j] }; "$b %.1f (%+.1f ±%.1f, %d/%d)".format(t.map { it[v][j] }.average(), f.average(), ortHata(f), f.count { it > 0 }, n) }.joinToString("  ")) }
}

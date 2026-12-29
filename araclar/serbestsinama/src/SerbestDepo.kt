package serbest

import com.tarikbulbul.cinar.cekirdek.*
import java.io.File
import java.util.Base64
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlin.random.asJavaRandom
import veri.*

val onModel: SeyirModeli by lazy { SeyirModeli.oku(Saglama.al(Base64.getMimeDecoder().decode(File(System.getProperty("varliklar"), "seyir_on.txt").readText()))!!)!! }
fun denge(l: List<Pair<Boolean, Float>>): Double { val a = l.filter { it.first }; val b = l.filter { !it.first }; return if (a.isEmpty() || b.isEmpty()) Double.NaN else (a.count { it.second > 0 }.toDouble() / a.size + b.count { it.second <= 0 }.toDouble() / b.size) / 2 }

/** Ortak depodan bir kişi: üç açıda üç saat serbest eğitimin ardından modeller. h: açı başına (yalnız o açının modeli kullanılır). */
class Kurulmus(val k: VeriKisisi, val h: List<Davranis?>, val a: AgModeli?, val s: SeyirModeli)
private fun haritali(a: Akis, k: VeriKisisi) = a.also { it.haritala(k.harita) }

/** Üretimdeki yol: serbest eğitimin verisi üç modele de gider. Derin ağın eğitimi uzundur, kasada saklanır; eğitimi iki sürümde aynıdır. */
fun kurulmus(k0: VeriKisisi, d: Denetim, agsiz: Boolean): Kurulmus { val k = k0.denetim(d)
    val v = k.serbest.map { it.veri() }; val y = k.serbest.map { it.yanitVerisi() }
    val h = (0..2).map { i -> val r = Kopru.hareketKayitlari(v[i].kopya(), (0..2).filter { it != i }.map { v[it].kopya() }) + listOfNotNull(y[i].takeIf { it.n > 0 }?.let { Davranis.Kayit(it.kopya(), 3) }); r.forEach { haritali(it.akis, k) }; Davranis.egit(r, k.harita, 1) }
    val dz = v.flatMap { Kopru.seyirDizileri(it) }
    val s = SeyirEgitimi.egit(dz, onModel.oruntu, null, onModel, SeyirEgitimi.Ayar(true, false, 1, 3), k.serbest.last().kayit.z).model ?: onModel
    val f = File(System.getProperty("kasa"), "depo_${k.ad}_$d.bin")
    val a = if (agsiz) null else if (f.exists()) f.readBytes().takeIf { it.isNotEmpty() }?.let { AgModeli.oku(it) } else { val z = k.serbest.last().kayit.z + 7_200_000L
        val b = k.serbest.flatMap { q -> val t = q.kayit; val ak = t.akis(); ak.baslar(1300).map { x -> Ani(t.z + x * Akis.ADIM, 1, t.aci, Etiket.YOK, 0, false, Ani.sikistir(ak.pencere(x))) } }
        val m = AgEgitimi.egit(b, k.serbest.mapIndexed { i, q -> AgEgitimi.Kayit(1, q.kayit.aci, v[i], q.kayit.z) }, null, true, z).model; f.writeBytes(m?.yaz() ?: ByteArray(0)); m }
    return Kurulmus(k, h, a, s) }

/** Bir an: gerçek durum, dört üyenin logiti ve model paylarının o anki değeri. tur: ne yapılıyordu. */
class An(val gun: Int, val aci: Int, val y: Boolean?, val l: FloatArray, val p: FloatArray, val b: IntArray, val tur: Tur?)

/** Dört üyenin bir pencerede dediği. Belirtiler ya kaba (işin dışına bakış ve telefon) ya da orta güçte, gürültülü bir işarettir. */
private fun an(q: Kurulmus, p: FloatArray, x: List<FloatArray>, aci: Int, bag: Baglam?, gun: Int, y: Boolean?, tur: Tur?, belirti: Float?): An {
    val l = FloatArray(4) { Float.NaN }; val w = FloatArray(4); fun o(k: Int) = (0 until 120).map { p[it * Akis.KANAL + k] }.filter { !it.isNaN() }.let { if (it.isEmpty()) 0f else it.average().toFloat() }
    l[0] = belirti ?: (-1.5f + 6f * maxOf(o(Akis.DISARI), o(Akis.TELEFON))).coerceIn(-1.5f, 3f); w[0] = 1f
    // Görülmemiş açıda kullanıcı en yakın bildiği konumdadır: ilk açının hareket modeli.
    (q.h.getOrNull(aci - 1) ?: q.h[0])?.karar(p)?.let { l[1] = it.l; w[1] = it.pay }
    var tani = Float.NaN
    q.a?.karar(p, 1, aci, bag)?.let { l[2] = it.l; w[2] = it.pay.coerceAtMost(0.85f); tani = it.tanidik }
    q.s.karar(x)?.let { l[3] = it.l; w[3] = it.pay.coerceIn(0f, 0.5f); if (tani.isNaN()) tani = it.tanidik }
    val goz = (0 until 120).count { !p[it * Akis.KANAL].isNaN() } >= 60
    return An(gun, aci, y, l, w, intArrayOf(if (goz) 1 else 0, -1, -1, 1, if (tani.isNaN()) -1 else if (tani < Kurul.TANIDIK) 0 else 1), tur) }

fun sinamaAnlari(q: Kurulmus, orta: Boolean): List<An> = q.k.sinama.flatMapIndexed { g, s -> val ak = haritali(s.akis(), q.k); val hs = HeceKurucu.akistan(ak); val baz = Baz.kur(hs.map { it.second }); val x = hs.map { Hece.olcekle(it.second, baz, null) }
    val bas = ak.baslar(60); val bag = Ani.baglam(bas.filterIndexed { i, _ -> i % 5 == 0 }.map { Ani.sikistir(ak.pencere(it)) }); val r = Random(q.k.no * 31L + g).asJavaRandom(); var ar = 0f
    bas.map { b -> val y = s.gercekPencere(b); ar = 0.7f * ar + 0.71f * r.nextGaussian().toFloat(); val i = hs.indexOfLast { it.first + Hece.SATIR <= b + Akis.PENCERE } + 1
        an(q, ak.pencere(b), x.subList(maxOf(0, i - 45), i), s.aci, bag, g, y, s.tur(b + 100), if (orta) (if (y == true) 0.9f else -0.9f) + ar else null) } }

/** 14 günün yanıtlarında üyelerin dediği. */
fun yanitAnlari(q: Kurulmus, orta: Boolean): List<Pair<Pencere, An>> { val r = Random(q.k.no * 97L).asJavaRandom()
    return q.k.gunler.flatMap { g -> val bag = Ani.baglam(g.pencereler.map { it.kayit.akis().let { a -> Ani.sikistir(a.pencere(a.n - Akis.PENCERE)) } })
        g.yanitlar.map { p -> val a = haritali(p.kayit.akis(), q.k); p to an(q, a.pencere(a.n - Akis.PENCERE), p.heceler().map { Hece.olcekle(it, g.baz, null) }, g.aci, bag, g.gun, p.gercek, null, if (orta) (if (p.gercek) 0.9f else -0.9f) + r.nextGaussian().toFloat() else null) } } }

/** Son karar: birleşim ve dalgın süzgeci. o: [birleşimin dengesi, dalgının dengesi, yakalanan dağılma bölümü %, odakta saatte uyarı, yeni açıda birleşimin dengesi]. */
class KararSonucu(val o: DoubleArray, val isaret: List<Boolean>, val pay: DoubleArray)
fun kararVer(l: List<An>, ku: Kurul, haric: Int = -1): KararSonucu {
    val isa = ArrayList<Boolean>(); val py = DoubleArray(4); var dg = 0.05f; var gun = -1; val b1 = ArrayList<Pair<Boolean, Float>>(); val b2 = ArrayList<Pair<Boolean, Float>>(); val b4 = ArrayList<Pair<Boolean, Float>>()
    var bolum = 0; var yaka = 0; var icinde = false; var yakalandi = false; var bosuna = 0; var uyari = false; var odakN = 0; var son = 99
    fun kapat() { if (icinde) { bolum++; if (yakalandi) yaka++ }; icinde = false }
    for (a in l) { if (a.gun != gun) { gun = a.gun; dg = 0.05f; kapat(); uyari = false }
        val p = FloatArray(4) { i -> if (i == haric || a.l[i].isNaN()) 0f else a.p[i] }; val w = FloatArray(4); Kopru.paylar(ku, p[1], p[2], p[3], w)
        val z = ku.birlestir(a.l, w, a.b) ?: Kurul.oneri(a.l, w); var t = 0f; for (i in 0..3) t += w[i] * ku.carpanlar[i]; for (i in 0..3) py[i] += w[i] * ku.carpanlar[i].toDouble() / t / l.size
        repeat(12) { val bek = dg * (1 - 1f / 45) + (1 - dg) / 480f; dg = OdakModeli.sigmoid(OdakModeli.logit(bek) + z * 0.14f) }
        isa.add(z > 0); val y = a.y; son = if (y == false) son + 1 else 0
        if (y == true && !icinde) { icinde = true; yakalandi = false } else if (y == false) kapat()
        if (y == true && dg > 0.7f) yakalandi = true
        if (dg > 0.7f && !uyari) { uyari = true; if (y == false && son > 3) bosuna++ } else if (dg < 0.35f) uyari = false
        if (y != null) { b1.add(y to z); b2.add(y to dg - 0.5f); if (a.aci == 4) b4.add(y to z); if (!y) odakN++ } }
    kapat(); return KararSonucu(doubleArrayOf(denge(b1) * 100, denge(b2) * 100, 100.0 * yaka / bolum.coerceAtLeast(1), bosuna / (odakN * 12 / 3600.0), denge(b4) * 100), isa, py) }

/** depo <bölüm> <denetim> [agsiz]: eğitimin hemen ardından ve 3, 7, 14 günün yanıtlarından sonra son karar. Sayılar ayrıca dosyaya yazılır, iki sürüm yan yana konur. */
fun depoOlc(bolum: Bolum, d: Denetim, agsiz: Boolean, dosya: String?) {
    val h = Executors.newFixedThreadPool(2); val q = try { h.invokeAll(Depo.kisiler(bolum).map { k -> Callable { kurulmus(k, d, agsiz) } }).map { it.get() } } finally { h.shutdown() }
    val ad = listOf("belirtiler", "hareket", "derin", "seyir"); val cikti = StringBuilder()
    println("=== ${bolum.ad} $d, ${q.size} kişi"); println("güçler hareket/derin(yeni açı)/seyir: " + q.joinToString("  ") { e -> "%.2f/%.2f(%.2f)/%.2f".format(e.h[0]?.sonuc?.guc ?: 0f, e.a?.sonuc?.guc ?: 0f, e.a?.sonuc?.yeniAciGucu ?: 0f, e.s.sonuc.guc) })
    println("seyir sınavı: " + q.joinToString("  ") { e -> e.s.sonuc.let { "${it.oturumOdak.dogru}/${it.oturumOdak.n} ${it.oturumDagilma.dogru}/${it.oturumDagilma.n}" } })
    for (orta in listOf(false, true)) { println("\n# belirtiler ${if (orta) "orta güçte" else "kaba"}"); val an = q.map { sinamaAnlari(it, orta) }; val yn = q.map { yanitAnlari(it, orta) }
        println("  tek başına denge: " + (0..3).joinToString("  ") { i -> val t = an.map { l -> denge(l.filter { it.y != null && !it.l[i].isNaN() }.map { it.y!! to it.l[i] }) * 100 }.filter { !it.isNaN() }; if (t.isEmpty()) "${ad[i]} –" else "${ad[i]} %.1f ±%.1f".format(t.average(), ortHata(t)) })
        println("  üye × koşul: " + listOf<Pair<String, (An) -> Boolean>>("göz var" to { it.b[0] == 1 }, "göz yok" to { it.b[0] == 0 }, "tanıdık" to { it.b[4] == 1 }, "yabancı" to { it.b[4] == 0 }, "yeni açı" to { it.aci == 4 }).joinToString("  ") { (b, f) -> "$b " + (0..3).joinToString("/") { i -> val t = an.flatten().filter { it.y != null && !it.l[i].isNaN() && f(it) }.map { it.y!! to it.l[i] }; "%.0f".format(denge(t) * 100) } })
        for (gun in listOf(0, 3, 7, 14)) { val r = q.indices.map { i -> val e = q[i]; val z = e.k.serbest.last().kayit.z + 3_600_000L; val ku = Kopru.kurul(e.h[0], e.a, e.s, z); val g0 = e.k.gunler.map { it.gun }.sorted().take(gun).toSet()
                for ((p, a) in yn[i]) if (p.kayit.gun in g0 && p.yanit != Etiket.KISMEN) { val w = FloatArray(4); Kopru.paylar(ku, a.p[1], a.p[2], a.p[3], w); ku.ekle(Kurul.Not(p.z, p.tip == Pencere.Tip.RASTGELE, p.yanit, a.l, w, Kurul.oneri(a.l, w), 0f, a.b)) }
                if (gun > 0) Kopru.ogren(ku, ku.notlar.maxOf { it.z } + 3_600_000L); ku }
            val k = q.indices.map { kararVer(an[it], r[it]) }; val ds = listOf("birleşim", "dalgın", "yakalama", "boşuna/sa", "yeni açı")
            println("  gün %2d  ".format(gun) + ds.mapIndexed { j, a -> "$a %.1f ±%.1f".format(k.map { it.o[j] }.average(), ortHata(k.map { it.o[j] })) }.joinToString("  ") + "\n          pay " + ad.indices.joinToString(" ") { j -> "${ad[j]} %.0f".format(k.map { it.pay[j] }.average() * 100) } +
                " | çıkarılınca değişen karar %, dengede kayıp: " + (1..3).joinToString("  ") { j -> val s = q.indices.map { kararVer(an[it], r[it], j) }; "${ad[j]} %.1f %+.1f".format(k.indices.map { x -> 100.0 * k[x].isaret.indices.count { k[x].isaret[it] != s[x].isaret[it] } / k[x].isaret.size }.average(), k.indices.map { k[it].o[1] - s[it].o[1] }.average()) })
            k.forEachIndexed { i, x -> cikti.append("${bolum.ad} $d $orta $gun $i ${x.o.joinToString(" ")}\n") } } }
    dosya?.let { File(it).writeText(cikti.toString()) }
}
/** İki sürümün dosyaları yan yana: kişi kişi fark. */
fun depoFark(a: String, b: String) {
    fun oku(f: String): Map<String, List<Double>> { val m = LinkedHashMap<String, List<Double>>(); for (r in File(f).readLines()) { val q = r.split(" "); m[q.take(5).joinToString(" ")] = q.drop(5).map { it.toDouble() } }; return m }
    val x = oku(a); val y = oku(b)
    for ((g, l) in x.keys.filter { it in y }.groupBy { it.split(" ").take(4).joinToString(" ") }) println(g.padEnd(30) + listOf("birleşim", "dalgın", "yakalama", "boşuna/sa", "yeni açı").mapIndexed { j, ad -> val f = l.map { y[it]!![j] - x[it]!![j] }; "$ad %.1f→%.1f (%+.1f ±%.1f, %d/%d)".format(l.map { x[it]!![j] }.average(), l.map { y[it]!![j] }.average(), f.average(), ortHata(f), f.count { it > 0 }, l.size) }.joinToString("  ")) }

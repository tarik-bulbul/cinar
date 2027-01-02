package veri

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.random.Random
import sinama.YapayKisi

/** Kalite sınavı. Uygulamanın üç modeli kullanılmaz: yalnız basit ölçüler, tek eşik ve sade doğrusal sınıflayıcı. */
class Seri(val v: List<FloatArray>, val y: IntArray, /** Davranışın türü, eskide -1. */ val tur: IntArray, val isaret: IntArray, val gun: Int)
private fun Kayit.seri(b: Int = 0, s: Int = n) = Seri(satirlar(b, s), IntArray(s - b) { gercek(b + it) }, IntArray(s - b) { tur(b + it).ordinal }, IntArray(s - b) { isaret(b + it) }, gun)

/** Eski üreticinin aynı düzende verisi: serbestsinama/SerbestOturum.kt'deki gün akışı. */
private class Eski(private val no: Int) { private val k = YapayKisi(no, 0.55f)
    fun gun(g: Int, n: Int): Seri { val r = Random(no * 5000L + g); val gn = k.Gun(r); val v = ArrayList<FloatArray>(); val y = ArrayList<Int>(); var d = r.nextFloat() < 0.3f
        while (v.size < n) { var kal = if (d) 100 + r.nextInt(1100) else 600 + r.nextInt(2400); while (kal > 0) { val m = minOf(kal, if (d) 1200 else 300 + r.nextInt(1200)); for (x in gn.satirlar(d, m)) { v.add(x); y.add(if (d) 1 else 0) }; kal -= m }; d = !d }
        return Seri(v.take(n), y.take(n).toIntArray(), IntArray(n) { -1 }, IntArray(n), g) } }

private const val P = 120
private fun ort(l: List<Double>) = l.filter { !it.isNaN() }.let { if (it.isEmpty()) Double.NaN else it.average() }
private fun f(x: Double, k: Int = 1) = if (x.isNaN()) "–" else "%.${k}f".format(x)

/** Pencerenin basit ölçüleri: her kanalın ortancası, çeyrekler arası, adım büyüklüğü; kapalı göz, dışarı ve telefon payı. */
private const val OZ = 17 * 3 + 3
private fun olcu(s: Seri, b: Int, n: Int = P): FloatArray { val o = FloatArray(OZ) { Float.NaN }; val t = FloatArray(n)
    for (k in 0 until 17) { var c = 0; var h = 0f; var hn = 0; var son = Float.NaN; for (i in b until b + n) { val x = s.v[i][k]; if (!x.isNaN()) { t[c++] = x; if (!son.isNaN()) { h += abs(x - son); hn++ } }; son = x }
        if (c >= n / 8) { java.util.Arrays.sort(t, 0, c); o[k * 3] = t[c / 2]; o[k * 3 + 1] = t[c * 3 / 4] - t[c / 4]; if (hn > 0) o[k * 3 + 2] = h / hn } }
    var kap = 0; var dis = 0f; var tel = 0f; for (i in b until b + n) { val v = s.v[i]; if (v[0].isNaN() && !v[8].isNaN()) kap++; if (v[17] == 1f) dis++; if (v[18] == 1f) tel++ }; o[51] = kap.toFloat() / n; o[52] = dis / n; o[53] = tel / n
    return o }
/** Yalnız eksik verinin kalıbı: göz, vücut, iki bilek, yüz; pay ve en uzun boşluk. */
private fun eksik(s: Seri, b: Int): FloatArray { val o = ArrayList<Float>(); for (k in intArrayOf(8, 9, 13, 15, 2)) { var t = 0; var u = 0; var e = 0; for (i in b until b + P) if (s.v[i][k].isNaN()) { t++; u++; e = maxOf(e, u) } else u = 0; o.add(t.toFloat() / P); o.add(e.toFloat() / P) }; return o.toFloatArray() }
private fun gercek(s: Seri, b: Int, n: Int = P): Boolean? { var d = 0; for (i in b until b + n) { if (s.y[i] == 2) return null; d += s.y[i] }; return if (d >= n * 0.9f) true else if (d <= n * 0.1f) false else null }
class Orn(val x: FloatArray, val y: Boolean)
/** Günün ortancası çıkar: uygulama da kişinin o günkü olağanını siler. */
private fun gunduz(l: List<FloatArray>): List<FloatArray> { if (l.isEmpty()) return l; val m = FloatArray(l[0].size) { k -> l.map { it[k] }.filter { !it.isNaN() }.sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] } }; return l.map { x -> FloatArray(x.size) { k -> if (x[k].isNaN()) 0f else x[k] - m[k] } } }
private fun ornekler(s: List<Seri>, duz: Boolean = true, oz: (Seri, Int) -> FloatArray = { a, b -> olcu(a, b) }): List<Orn> = s.groupBy { it.gun }.values.flatMap { g -> val l = g.flatMap { a -> (0..a.v.size - P step 60).mapNotNull { b -> gercek(a, b)?.let { oz(a, b) to it } } }
    (if (duz) gunduz(l.map { it.first }) else l.map { q -> FloatArray(q.first.size) { k -> q.first[k].let { if (it.isNaN()) 0f else it } } }).mapIndexed { i, x -> Orn(x, l[i].second) } }

private fun denge(p: List<Pair<Double, Boolean>>, e: Double = 0.0): Double { val d = p.filter { it.second }; val o = p.filter { !it.second }; return if (d.isEmpty() || o.isEmpty()) Double.NaN else 50.0 * (d.count { it.first > e }.toDouble() / d.size + o.count { it.first <= e }.toDouble() / o.size) }
private fun alan(p: List<Pair<Double, Boolean>>): Double { val s = p.sortedBy { it.first }; var i = 0; var t = 0.0; var nd = 0L; val o = s.count { !it.second }; val d = s.size - o; while (i < s.size) { var j = i; while (j < s.size && s[j].first == s[i].first) j++; for (k in i until j) if (s[k].second) { t += (i + j + 1) / 2.0; nd++ }; i = j }; return if (o == 0 || d == 0) Double.NaN else 100 * (t - nd * (nd + 1) / 2.0) / d / o }

/** Eğitim ölçekli, sınıf dengeli lojistik bağlanım. */
private class Dogru(l: List<Orn>, ceza: Double = 0.02) { val d = l[0].x.size; val m = DoubleArray(d) { k -> l.sumOf { it.x[k].toDouble() } / l.size }; val s = DoubleArray(d) { k -> sqrt(l.sumOf { (it.x[k] - m[k]) * (it.x[k] - m[k]) } / l.size).coerceAtLeast(1e-3) }; val w = DoubleArray(d + 1)
    init { val nd = l.count { it.y }.coerceAtLeast(1); val no = (l.size - nd).coerceAtLeast(1); val h = DoubleArray(d + 1); val z = l.map { olc(it.x) }
        repeat(250) { val g = DoubleArray(d + 1); for ((i, q) in l.withIndex()) { val e = (1 / (1 + exp(-puan0(z[i]))) - if (q.y) 1.0 else 0.0) * 0.5 / (if (q.y) nd else no); val x = z[i]; for (k in 0 until d) g[k] += e * x[k]; g[d] += e }; for (k in 0..d) { val u = g[k] + if (k < d) ceza * w[k] else 0.0; h[k] = 0.9 * h[k] - 0.25 * u; w[k] += h[k] } } }
    private fun olc(x: FloatArray) = DoubleArray(d) { ((x[it] - m[it]) / s[it]).coerceIn(-5.0, 5.0) }
    private fun puan0(z: DoubleArray): Double { var t = w[d]; for (k in 0 until d) t += w[k] * z[k]; return t }
    fun puan(x: FloatArray) = puan0(olc(x)) }
/** Eğitimde en iyi ayıran tek ölçü ve eşiği, sınamada. */
private fun tekEsik(e: List<Orn>, s: List<Orn>): Double { var en = 0.0; var c: (FloatArray) -> Double = { 0.0 }
    for (k in e[0].x.indices) { val v = e.map { it.x[k] }.sorted(); for (q in 1..19) { val t = v[v.size * q / 20]; for (y in listOf(1, -1)) { val b = denge(e.map { y * (it.x[k] - t).toDouble() to it.y }); if (b > en) { en = b; c = { x -> y * (x[k] - t).toDouble() } } } } }
    return denge(s.map { c(it.x) to it.y }) }

private fun iliski(a: List<Seri>, k: Int, j: Int): Double = ort(a.map { s -> val l = s.v.filter { !it[k].isNaN() && !it[j].isNaN() }; val mk = l.sumOf { it[k].toDouble() } / l.size; val mj = l.sumOf { it[j].toDouble() } / l.size; var x = 0.0; var y = 1e-9; var z = 1e-9; for (v in l) { x += (v[k] - mk) * (v[j] - mj); y += (v[k] - mk) * (v[k] - mk); z += (v[j] - mj) * (v[j] - mj) }; x / sqrt(y * z) })
private fun oz(a: List<Seri>, k: Int, d: Int): Double = ort(a.map { s -> val g = s.v.map { it[k] }; val m = g.filter { !it.isNaN() }.average(); var x = 0.0; var n = 0; var y = 0.0; var c = 0; for (i in g.indices) { if (!g[i].isNaN()) { y += (g[i] - m) * (g[i] - m); c++ }; if (i >= d && !g[i].isNaN() && !g[i - d].isNaN()) { x += (g[i] - m) * (g[i - d] - m); n++ } }; if (n == 0 || y == 0.0) Double.NaN else x / n / (y / c) })
/** Eksik satırların kümelenmesi: pay, boşluğun ortalama uzunluğu, aynı oranda rastgele eksikte beklenen. */
private fun kume(a: List<Seri>, eksikMi: (FloatArray) -> Boolean): Triple<Double, Double, Double> { var e = 0; var b = 0; var n = 0; for (s in a) { var o = false; for (v in s.v) { val x = eksikMi(v); if (x) { e++; if (!o) b++ }; o = x; n++ } }; val p = e.toDouble() / n; return Triple(100 * p, if (b == 0) 0.0 else e.toDouble() / b, 1 / (1 - p)) }

class Zorluk(val tek: Double, val dogru: Double, val alan: Double, val eksik: Double, val eksikAlan: Double, val zaman: Double, val sirali: Double, val karisik: Double, val anlik: Double, val gosteri: Double, val sinir: Double)
private fun zorluk(egitim: List<Seri>, sinama: List<Seri>, gosteri: List<Orn>?): Zorluk {
    val e = ornekler(egitim); val s = ornekler(sinama); val m = Dogru(e); val p = s.map { m.puan(it.x) to it.y }
    val ee = ornekler(egitim, false, ::eksik); val em = Dogru(ee); val ep = ornekler(sinama, false, ::eksik).map { em.puan(it.x) to it.y }
    // Satır sırası: oturumun kaçıncı dakikası dağılmayı ele veriyor mu.
    val za = ort(sinama.map { a -> alan((0..a.v.size - P step 60).mapNotNull { b -> gercek(a, b)?.let { b.toDouble() to it } }) })
    // Sıra: son 24 saniye hep yerinde. Ondan önceki 72 saniyenin dörder saniyelik parçaları sıralı, ya da karıştırılmış.
    fun sira(a: Seri, b: Int, r: Random?): FloatArray { val x = ArrayList<Float>(); olcu(a, b).forEach(x::add); val par = (0 until 18).map { b - 360 + it * 20 }.toMutableList(); if (r != null) par.shuffle(r)
        for (d in 0 until 3) { val t = Seri(par.subList(d * 6, d * 6 + 6).flatMap { a.v.subList(it, it + 20) }, IntArray(0), IntArray(0), IntArray(0), a.gun); olcu(t, 0).forEach(x::add) }; return x.toFloatArray() }
    fun ucluOrn(l: List<Seri>, r: Random?, uz: Boolean) = l.groupBy { it.gun }.values.flatMap { g -> val q = g.flatMap { a -> (360..a.v.size - P step 60).mapNotNull { b -> gercek(a, b)?.let { (if (uz) sira(a, b, r) else olcu(a, b)) to it } } }; gunduz(q.map { it.first }).mapIndexed { i, x -> Orn(x, q[i].second) } }
    fun sirali(r: Random?, uz: Boolean): Double { val a = Dogru(ucluOrn(egitim, r, uz), 0.05); return alan(ucluOrn(sinama, r, uz).map { a.puan(it.x) to it.y }) }
    // Üretim izi: hâl değişen satırdaki sıçrama, sıradan satırlardakinden büyük mü.
    val sic = ArrayList<Pair<Double, Boolean>>(); for (a in sinama) for (i in 1 until a.v.size) { val d = a.y[i] != a.y[i - 1] && a.y[i] < 2 && a.y[i - 1] < 2; if (d || i % 40 == 0) { var t = 0.0; for (k in intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 9, 10, 11)) { val x = abs(a.v[i][k] - a.v[i - 1][k]); if (!x.isNaN()) t += x }; sic.add(t to d) } }
    return Zorluk(tekEsik(e, s), denge(p), alan(p), denge(ep), alan(ep), za, sirali(null, true), sirali(Random(5), true), sirali(null, false), gosteri?.let { g -> if (g.none { it.y } || g.all { it.y }) Double.NaN else Dogru(g).let { a -> alan(s.map { a.puan(it.x) to it.y }) } } ?: Double.NaN, alan(sic))
}

/** Hâllerin sırası etiketi ele veriyor mu: iki sınıfta da görülen türlerde önceki türü bilmek ne kazandırıyor. Sıra karıştırılınca kazanç kalmamalı. */
private fun halSirasi(l: List<Seri>): Triple<Double, Double, Double> { class E(val t: Int, val o: Int, val y: Int)
    fun evreler(k: Boolean): List<E> = l.flatMap { s -> val d = ArrayList<IntArray>(); for (i in s.y.indices) if (s.y[i] < 2) { val q = d.lastOrNull(); if (q == null || q[0] != s.tur[i] || q[1] != s.y[i]) d.add(intArrayOf(s.tur[i], s.y[i])) }; val o = if (k) d.shuffled(Random(3)) else d; o.indices.drop(1).map { E(o[it][0], o[it - 1][0], o[it][1]) } }
    fun olc(e: List<E>, anahtar: (E) -> Int): Double { val a = e.filterIndexed { i, _ -> i % 2 == 0 }; val b = e.filterIndexed { i, _ -> i % 2 == 1 }; val g = a.groupBy(anahtar).mapValues { (_, v) -> v.sumOf { it.y }.toDouble() / v.size }; return alan(b.map { (g[anahtar(it)] ?: 0.3) to (it.y == 1) }) }
    val e = evreler(false); val k = evreler(true); return Triple(olc(e) { it.t }, olc(e) { it.t * 100 + it.o }, olc(k) { it.t * 100 + it.o }) }

private class Fiz(val kirp: Map<String, Double>, val sabit: Map<String, Double>, val bas: Double, val gorunen: Double)
private fun fizyoloji(t: Tarif): Fiz { val i = Insan(t.tohum, t.zorluk, t.gosteri); val dk = HashMap<String, Int>(); val kr = HashMap<String, Int>(); val sb = HashMap<String, ArrayList<Float>>(); var hiz = 0.0; var gor = 0; var once = false; var top = 0
    for (g in 3..8) { val a = Akim(i, g, Aci(t.tohum, 1 + g % 3), 77).also { it.olc = true }; var k0 = 0; var s0 = 0
        repeat(9_000) { val s = a.satir(); val u = Tur.entries[s.tur]; val ad = if (s.isaret and Isaret.UC != 0) "uç" else if (u == Tur.OKUMA && s.gercek == 0) "okuma" else if (s.gercek == 0) "öteki odak" else if (s.gercek == 1) "dağılma" else "yok"
            dk.merge(ad, 1, Int::plus); kr.merge(ad, a.kirpma - k0, Int::plus); k0 = a.kirpma; sb.getOrPut(if (u == Tur.DONMA) "donma" else ad) { ArrayList() }.addAll(a.sabitlemeler.subList(s0, a.sabitlemeler.size)); s0 = a.sabitlemeler.size
            val k = s.v[0].isNaN() && !s.v[8].isNaN(); if (k && !once) gor++; once = k; top++ }; hiz = maxOf(hiz, a.enHizliBas.toDouble()) }
    return Fiz(dk.mapValues { kr[it.key]!! * 300.0 / it.value }, sb.mapValues { it.value.average() * 1000 }, hiz, gor * 300.0 / top) }

fun sinav(bolumler: List<Bolum>) {
    val liste = tarifler().filter { it.bolum in bolumler }; println("KALİTE SINAVI, ${liste.size} kişi. Veri üreticiden taze üretilir, depodaki kilitli dosya açılmaz.")
    val fiz = ikiser(liste.take(18), ::fizyoloji)
    println("\na) FİZYOLOJİ (kişi ortalaması, en az-en çok)")
    fun aralik(l: List<Double>, k: Int = 1) = "${f(ort(l), k)} (${f(l.filter { !it.isNaN() }.min(), k)}-${f(l.filter { !it.isNaN() }.max(), k)})"
    for (a in listOf("okuma", "öteki odak", "dağılma")) println("  kırpma/dk, $a: ${aralik(fiz.map { it.kirp[a] ?: Double.NaN })}")
    println("  saniyede beş satırda görünen kırpma/dk: ${aralik(fiz.map { it.gorunen })}"); for (a in listOf("okuma", "öteki odak", "dağılma", "donma")) println("  sabitleme ms, $a: ${aralik(fiz.map { it.sabit[a] ?: Double.NaN }, 0)}"); println("  en hızlı baş dönüşü, derece/sn: ${aralik(fiz.map { it.bas }, 0)}")

    val hepsi = ikiser(liste) { t -> val k = Depo.coz(Depo.icerik(uret(t))); val sin = k.sinama.map { it.seri() }; val egt = k.gunler.flatMap { g -> g.pencereler.map { it.kayit.seri() } }
        val gos = k.serbest.flatMap { q -> val s = q.kayit.seri(); val l = q.bolumler.filter { it.uyum == CanliKisi.Gordu.GORDU }.flatMap { b -> (b.b..b.s - P step 40).map { olcu(s, it) to b.dagilma } }; gunduz(l.map { it.first }).mapIndexed { i, x -> Orn(x, l[i].second) } }
        Triple(t, listOf(sin, egt), zorluk(egt, sin, gos)) }
    val eski = ikiser((1..12).toList()) { no -> val e = Eski(no); val sin = List(4) { e.gun(900 + it, 9_000) }; val egt = List(14) { e.gun(it, 6_300) }; sin to zorluk(egt, sin, null) }
    val ys = hepsi.flatMap { it.second[0] }; val es = eski.flatMap { it.first }
    println("\nb) EKSİK VERİ: pay %, ortalama boşluk (satır) / aynı oranda rastgele eksikte beklenen     eski | yeni")
    fun kum(ad: String, q: (FloatArray) -> Boolean) { val a = kume(es, q); val b = kume(ys, q); println("  ${ad.padEnd(28)} ${f(a.first)}% ${f(a.second, 2)}/${f(a.third, 2)} | ${f(b.first)}% ${f(b.second, 2)}/${f(b.third, 2)}") }
    kum("bakış ölçülemedi") { it[0].isNaN() && (it[8].isNaN() || it[8] < 1.1f) && it[19] != 1f }; kum("göz kapalı (kırpma, uyku)") { it[0].isNaN() && it[8] >= 1.1f }; kum("yüz yok") { it[19] == 1f }; kum("vücut yok") { it[9].isNaN() && it[19] != 1f }; kum("el yok") { it[12].isNaN() && it[19] != 1f }
    println("\nb) KANALLAR ARASI BAĞINTI            eski | yeni"); for ((ad, k, j) in listOf(Triple("bakış yatay - baş yatay", 0, 2), Triple("bakış dikey - baş dikey", 1, 3), Triple("baş yatay - yüzün yeri yatay", 2, 4), Triple("baş yatay - gövde yönü", 2, 7), Triple("baş dikey - boyun yüksekliği", 3, 9), Triple("yakınlık - öne eğilme", 6, 10), Triple("bilek yatay - bilek dikey", 15, 16), Triple("el uzaklığı - bilek dikey", 12, 16), Triple("göz kapağı - bakış dikey", 8, 1))) println("  ${ad.padEnd(34)} ${"%+.2f".format(iliski(es, k, j))} | ${"%+.2f".format(iliski(ys, k, j))}")
    println("\nb) ÖZİLİNTİ 0,2 sn / 2 sn             eski | yeni"); for ((ad, k) in listOf("bakış yatay" to 0, "bakış dikey" to 1, "baş yatay" to 2, "baş dikey" to 3, "yüzün yeri" to 4, "gövde" to 7, "göz kapağı" to 8, "boyun" to 9, "başın yana eğimi" to 11, "bilek" to 13)) println("  ${ad.padEnd(20)} ${f(oz(es, k, 1), 2)} / ${f(oz(es, k, 10), 2)} | ${f(oz(ys, k, 1), 2)} / ${f(oz(ys, k, 10), 2)}")
    println("\nc) GÜÇLÜK: kişi içi, günler arası (14 günde eğit, görülmemiş 3 gün ve açıda sına)"); println("  kişi               zorluk gösteri | tek ölçü | doğrusal | ayırma | gösteriyle eğitince ayırma")
    for ((t, _, z) in hepsi) println("  ${t.ad.padEnd(18)} ${t.zorluk}      ${t.gosteri}       | ${f(z.tek)}     | ${f(z.dogru)}     | ${f(z.alan)}   | ${f(z.gosteri)}")
    fun sat(ad: String, l: List<Zorluk>) = println("  ${ad.padEnd(18)} tek ${f(ort(l.map { it.tek }))} (${f(l.minOf { it.tek })}-${f(l.maxOf { it.tek })})  doğrusal ${f(ort(l.map { it.dogru }))} (${f(l.minOf { it.dogru })}-${f(l.maxOf { it.dogru })})  ayırma ${f(ort(l.map { it.alan }))}  gösteriyle ${f(ort(l.map { it.gosteri }))}")
    for (z in 0..2) sat(listOf("kolay", "orta", "zor")[z], hepsi.filter { it.first.zorluk == z }.map { it.third }); for (z in 0..2) sat(listOf("gösteri az", "gösteri orta", "gösteri çok")[z], hepsi.filter { it.first.gosteri == z }.map { it.third }); sat("YENİ", hepsi.map { it.third }); sat("ESKİ", eski.map { it.second })
    println("\nd) SIZINTI (50: hiç)                                eski | yeni")
    fun ikili(ad: String, q: (Zorluk) -> Double) = println("  ${ad.padEnd(48)} ${f(ort(eski.map { q(it.second) }))} | ${f(ort(hepsi.map { q(it.third) }))}  (en çok ${f(hepsi.maxOf { q(it.third).let { x -> if (x.isNaN()) 0.0 else x } })})")
    ikili("eksik veri kalıbı, dengeli doğruluk") { it.eksik }; ikili("eksik veri kalıbı, ayırma") { it.eksikAlan }; ikili("oturumun kaçıncı dakikası, ayırma") { it.zaman }; ikili("hâl sınırındaki sıçrama, ayırma") { it.sinir }
    val gy = hepsi.map { (_, s, _) -> alan(s[1].map { a -> a.gun.toDouble() to (a.y.takeLast(P).count { it == 1 } > P / 2) }) }; println("  ${"gün numarası, ayırma".padEnd(48)} – | ${f(ort(gy))}")
    println("\ne) SIRA BİLGİSİ (ayırma)                            eski | yeni"); ikili("yalnız son 24 sn") { it.anlik }; ikili("+ önceki 72 sn, sıralı") { it.sirali }; ikili("+ önceki 72 sn, karıştırılmış") { it.karisik }
    val h = halSirasi(ys); println("  hâl düzeyinde (yeni): yalnız tür ${f(h.first)}, tür + önceki tür ${f(h.second)}, sıra karıştırılınca ${f(h.third)}")
    println("\nf) BÖLÜMLER"); println("  bölüm      kişi | dağılma payı | doğrusal | tek ölçü | bakış eksik % | göz kapalı % | dağılmanın ayrılmaz payı")
    for (b in bolumler) { val l = hepsi.filter { it.first.bolum == b }; val s = l.flatMap { it.second[0] }
        fun pay(icinde: (Seri, Int) -> Boolean, q: (Seri, Int) -> Boolean): Double { var a = 0; var n = 0; for (x in s) for (i in x.y.indices) if (icinde(x, i)) { n++; if (q(x, i)) a++ }; return 100.0 * a / n }
        println("  ${b.ad.padEnd(11)} ${l.size} | ${f(pay({ _, _ -> true }) { x, i -> x.y[i] == 1 })} | ${f(ort(l.map { it.third.dogru }))} | ${f(ort(l.map { it.third.tek }))} | ${f(kume(s) { it[0].isNaN() && it[8].isNaN() }.first)} | ${f(kume(s) { it[0].isNaN() && !it[8].isNaN() }.first)} | ${f(pay({ x, i -> x.y[i] == 1 }) { x, i -> x.isaret[i] and Isaret.AYRILMAZ != 0 })}") }
}

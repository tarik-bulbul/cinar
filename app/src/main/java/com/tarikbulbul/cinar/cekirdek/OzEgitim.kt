package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Genel gruplama: bütün açıların onaylı ve etiketsiz pencereleri, gün ve açının kendi ortancasına göre ölçülüp birlikte gruplanır.
 *
 * Kümeler başta kabadır. İçinde iki sınıftan da tanık olan küme ikiye bölünür, ayrışana ya da küçülene dek. Etiketini içine düşen onaylı
 * olaylar verir; karışık kalan, tanıksız ya da tek tanıklı küme etiketlenmez. Yayma, aynı pencerelerin komşuluk ağında onaylı etiketi
 * komşudan komşuya taşır. İkisinde de sınıfların olağan sıklığı, yönergesiz anlara verilen yanıtlardan gelir: gösteride yarı yarıyadır.
 *
 * KAPALI: hiçbir eğitim çağırmaz, yararı daha ölçülmedi (AJAN_GOREVLERI A17). Hesap ve bellek pencere sayısının karesiyle büyür, en çok
 * birkaç yüz onaylı ve bin kadar etiketsiz pencere içindir. En az bir onaylı olay ve on iki pencere gerekir.
 */
class OzGruplama(onayli: List<Onayli>, etiketsiz: List<An>, /** Yönergesiz anlara verilen rastgele yanıtlar: dağılma mı. */ dogal: List<Boolean>) {
    /** gun, aci: kaydın günü ve kamera açısı. p: [Akis.pencere]. */
    open class An(val p: FloatArray, val gun: Int, val aci: Int)
    /** olay: aynı bölümden ya da yanıttan gelen pencerelerin ortak numarası. */
    class Onayli(p: FloatArray, gun: Int, aci: Int, val olay: Int, val dagilma: Boolean) : An(p, gun, aci)

    val kume: IntArray; val sayi: Int; val etiketli: Int; val oncelik: Float
    /** Etiketsiz an başına: kümesinin ve yaymanın dağılma olasılığı (NaN: söylenemez), en yakın onaylı olayların kanıtı, uç mu. */
    val pKume: FloatArray; val pYayma: FloatArray; val grup: FloatArray; val uc: BooleanArray
    init {
        val o = onayli; val u = etiketsiz; val n = o.size + u.size; val ham: List<An> = o + u
        // Günün oturuşu ve açısı davranış değildir: her kayıt kendi ortancasından genel ortancaya kaydırılır.
        val genel = Hareket.ortancalar(ham.map { it.p }); val f = arrayOfNulls<FloatArray>(n)
        for (ix in ham.indices.groupBy { ham[it].gun to ham[it].aci }.values) { val m = Hareket.ortancalar(ix.map { ham[it].p })
            for (i in ix) f[i] = Hareket.anlam(ham[i].p.copyOf().also { p -> for (q in p.indices) { val c = q % Akis.KANAL; if (c < Akis.DISARI) p[q] += genel[c] - m[c] } }, genel) }
        val z = Gruplar.olcekli(f.map { it!! }); val d = Array(n) { FloatArray(n) }; for (i in 0 until n) for (j in 0 until i) { val q = Gruplar.uzaklik(z[i], z[j]); d[i][j] = q; d[j][i] = q }
        oncelik = ((dogal.count { it } + 1f) / (dogal.size + 4f)).coerceIn(0.08f, 0.5f)
        val olaylar = o.indices.groupBy { o[it].olay }.values.toList(); val top = floatArrayOf(olaylar.count { !o[it[0]].dagilma }.toFloat(), olaylar.count { o[it[0]].dagilma }.toFloat())
        /** Onaylı pencerenin oyu: olayının payı, sınıfının toplamına göre. */
        val oy = FloatArray(o.size); for (l in olaylar) for (i in l) oy[i] = 1f / l.size / top[if (o[i].dagilma) 1 else 0]
        /** Kümenin dağılma olasılığı; tanığı azsa NaN. */
        fun olasilik(l: List<Int>): Float { val t = l.filter { it < o.size }; if (t.map { o[it].olay }.distinct().size < 2) return Float.NaN
            val b = t.filter { o[it].dagilma }.sumOf { oy[it].toDouble() } * oncelik + 1e-4; val a = t.filter { !o[it].dagilma }.sumOf { oy[it].toDouble() } * (1 - oncelik) + 1e-4; return (b / (a + b)).toFloat() }
        val yaprak = ArrayList<List<Int>>()
        fun bol(l: List<Int>, derinlik: Int) { val p = olasilik(l)
            val karisik = !p.isNaN() && l.filter { it < o.size }.let { t -> t.filter { o[it].dagilma }.map { o[it].olay }.distinct().size >= 2 && t.filter { !o[it].dagilma }.map { o[it].olay }.distinct().size >= 2 }
            val k = if (!karisik || derinlik >= 6 || l.size < 24) null else Kume.kur(l.size, IntArray(l.size), { i, j -> d[l[i]][l[j]] }, enAzYeni = 2, enCok = 2)
            val a = k?.let { q -> (0 until q.sayi).map { g -> q.uyeler(g).map { l[it] } }.filter { it.isNotEmpty() } }
            if (a == null || a.size < 2) yaprak.add(l) else for (q in a) bol(q, derinlik + 1) }
        val kaba = Kume.kur(n, IntArray(n), { i, j -> d[i][j] }, enAzYeni = 4, enCok = 8)!!; for (g in 0 until kaba.sayi) kaba.uyeler(g).let { if (it.isNotEmpty()) bol(it, 0) }
        val at = IntArray(n); val pk = FloatArray(yaprak.size); for ((k, l) in yaprak.withIndex()) { pk[k] = olasilik(l); for (i in l) at[i] = k }
        // Yayma: en yakın on komşu, uzaklık her noktanın kendi ölçeğinde. Aynı olayın pencereleri birbirinin kopyasıdır, komşu sayılmaz.
        val komsu = Array(n) { i -> (0 until n).filter { it != i && !(i < o.size && it < o.size && o[i].olay == o[it].olay) }.sortedBy { d[i][it] }.take(KOMSU).toIntArray() }
        val olcek = FloatArray(n) { d[it][komsu[it].last()].coerceAtLeast(1e-3f) }; val w = Array(n) { HashMap<Int, Float>() }
        for (i in 0 until n) for (j in komsu[i]) { val a = exp(-d[i][j] * d[i][j] / (olcek[i] * olcek[j])); w[i][j] = a; w[j][i] = a }
        val der = FloatArray(n) { w[it].values.sum() }; var y = Array(2) { FloatArray(n) }; val y0 = Array(2) { c -> FloatArray(n) { if (it < o.size && o[it].dagilma == (c == 1)) oy[it] else 0f } }
        repeat(40) { y = Array(2) { c -> FloatArray(n) { i -> var t = 0f; for ((j, a) in w[i]) t += a / sqrt(der[i] * der[j]) * y[c][j]; 0.9f * t + 0.1f * y0[c][i] } } }
        // Uç: en yakın beş komşusuna uzaklığı, olağan anınkinin iki katından çok.
        val yak = FloatArray(n) { i -> komsu[i].take(5).map { d[i][it] }.average().toFloat() }; val ort = yak.sorted()[n / 2]
        sayi = yaprak.size; etiketli = pk.count { !it.isNaN() && (it >= EMIN || it <= 1 - EMIN) }
        kume = IntArray(u.size) { at[o.size + it] }; pKume = FloatArray(u.size) { pk[kume[it]] }; uc = BooleanArray(u.size) { yak[o.size + it] > 2 * ort }
        pYayma = FloatArray(u.size) { val a = y[0][o.size + it] * (1 - oncelik); val b = y[1][o.size + it] * oncelik; if (a + b <= 0f) Float.NaN else b / (a + b) }
        grup = FloatArray(u.size) { j -> val i = o.size + j; val e = olaylar.map { l -> o[l[0]].dagilma to l.minOf { d[i][it] } }; fun yakin(c: Boolean) = e.filter { it.first == c }.map { it.second }.sorted().take(4).average().toFloat().coerceAtLeast(1e-3f)
            ln(yakin(false) / yakin(true)) }
    }
    /**
     * Etiketsiz anların ayrımı. Hiçbir an silinmez. kullanilan: bu eğitimde öğretilecekler ve etiketleri. tekrar: aynı kümeden yeterince
     * alındığı için seyreltilenler. bekleyen: hiçbir gruba oturmayan uçlar; şimdi öğretilmez, bekler. kalan: etiketi belli olmayanlar.
     */
    class Ayrim(val kullanilan: Map<Int, Boolean>, val tekrar: List<Int>, val bekleyen: List<Int>, val kalan: List<Int>)
    private fun ayir(adaylar: List<Pair<Int, Boolean>>): Ayrim { val alinan = LinkedHashMap<Int, Boolean>(); val tekrar = ArrayList<Int>()
        for (l in adaylar.groupBy { kume[it.first] to it.second }.values) { val k = if (l.size <= KUME_PAY) l.indices.toSet() else (0 until KUME_PAY).map { it * l.size / KUME_PAY }.toSet(); for ((q, a) in l.withIndex()) if (q in k) alinan[a.first] = a.second else tekrar.add(a.first) }
        val bekleyen = uc.indices.filter { uc[it] }; val gorulen = alinan.keys + tekrar + bekleyen; return Ayrim(alinan, tekrar, bekleyen, uc.indices.filter { it !in gorulen }) }
    /**
     * Puanın sınıra uzaklığı, sıra olarak: +1 en emin dağılma, -1 en emin odak. Sınır puanın sıfırı değil, dağılmanın olağan sıklığıdır: gösteriyle
     * öğrenen yöntemin puanı olağan çalışmada kayar, az olan sınıf ya hiç seçilmez ya da fazla seçilir.
     */
    private fun sira(p: FloatArray): FloatArray { val l = p.indices.filter { !p[it].isNaN() && !uc[it] }.sortedBy { p[it] }; val c = FloatArray(p.size) { Float.NaN }; val s = l.size * (1 - oncelik)
        for ((q, i) in l.withIndex()) c[i] = if (q >= s) (q + 0.5f - s) / (l.size - s) else (q + 0.5f - s) / s; return c }
    /** Tek yöntem: her sınıfın kendi içinde en emin yarısı. */
    fun sec(p: FloatArray): Ayrim { val c = sira(p); return ayir(c.indices.filter { !c[it].isNaN() && abs(c[it]) >= 0.5f }.map { it to (c[it] > 0) }) }
    /** Birden çok yöntem: hepsi aynı yönü söylüyor ve ortalama eminlikleri en az üçte bir; ayrışmış kümenin etiketi ters değil. */
    fun sec(l: List<FloatArray>): Ayrim { val c = l.map(::sira)
        return ayir(kume.indices.filter { i -> c.all { !it[i].isNaN() } && (c.all { it[i] > 0 } || c.all { it[i] < 0 }) && abs(c.map { it[i] }.average()) >= 0.33 }.map { it to (c[0][it] > 0) }.filter { (i, d) -> pKume[i].isNaN() || if (d) pKume[i] > 1 - EMIN else pKume[i] < EMIN }) }
    companion object { const val KOMSU = 10; const val EMIN = 0.8f; const val KUME_PAY = 40 }
}

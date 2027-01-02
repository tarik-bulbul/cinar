package serbest

import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.Serbest
import kotlin.random.Random
import sinama.YapayKisi

/** Yapay kişinin serbest bir oturumu: kendi hâlinde çalışır, dağılır, döner. gercek: satır başına dağılma mı. */
class Kayitli(val satirlar: List<FloatArray>, val gercek: BooleanArray)

fun serbestOturum(gun: YapayKisi.Gun, r: Random, dk: Int): Kayitli {
    val l = ArrayList<FloatArray>(); val g = ArrayList<Boolean>(); var dag = false
    while (l.size < dk * 300) {
        // Çalışma 2-10 dakika, dağılma 20 saniye-4 dakika sürer. Çalışırken davranış birkaç dakikada bir değişir.
        var kalan = if (dag) 100 + r.nextInt(1100) else 600 + r.nextInt(2400)
        while (kalan > 0) { val n = minOf(kalan, if (dag) 1200 else 300 + r.nextInt(1200)); for (v in gun.satirlar(dag, n)) { l.add(v); g.add(dag) }; kalan -= n }
        dag = !dag
    }
    return Kayitli(l, g.toBooleanArray())
}

/** Satırdaki ölçülerin Kare'deki karşılığı: birimler Akis ve Kare'nin kendi birimleridir. */
fun kare(v: FloatArray): FloatArray = floatArrayOf(v[0] * 2f, v[1] * 2f, v[2] * 1.875f, v[3] * 1.875f, v[4] * 2.143f, v[5] * 2.143f, v[6] * 2.083f, v[7] * 1.389f, v[8] * 1.6f, v[9] * 1.875f, v[10] * 1.875f, v[11] * 1.875f, v[12] * 1.5f, 0f, Float.NaN, Float.NaN, v[13] * 1.875f, v[14] * 1.875f, v[15] * 1.875f, v[16] * 1.875f)

/** Çalışma yerinin dışı, basit harita. */
val harita = { goz: Boolean, x: Float, y: Float -> val k = if (goz) 1f else 1.3f; x * k !in -11f..11f || y * k !in -13f..3.5f }

/**
 * Motorun yerine geçer: hareket modelini on satırda bir, saniyelik yargıyı saniyede bir verir. Eski yöntem burada yalnız "çalışma yerinin
 * dışı" payından çıkan kaba bir puandır, gerçeğinden zayıftır.
 */
class YapayMotor(private val m: Davranis?, private val fotolar: List<Pair<FloatArray, Boolean>>) {
    private val son = ArrayDeque<FloatArray>(); private var l = Float.NaN; private var pay = 0f; private var i = 0; private var eski = 0f; private var dalgin = 0.05f
    /** Motorun yalnız geçmişe bakan süzgeci, karşılaştırma için. */
    val canli = ArrayList<Float>()
    fun ver(t: Long, v: FloatArray, kopuk: Boolean, s: Serbest) {
        if (kopuk) { son.clear(); l = Float.NaN }
        son.addLast(v); while (son.size > Akis.PENCERE) son.removeFirst(); i++
        if (m != null && i % 10 == 0 && son.size == Akis.PENCERE) { val p = FloatArray(Akis.PENCERE * Akis.KANAL); son.forEachIndexed { k, q -> q.copyInto(p, k * Akis.KANAL) }; val k = m.karar(p); l = if (l.isNaN()) k.l else l + (k.l - l) * 0.4f; pay = k.pay }
        if (i % 5 == 0) { val d = son.takeLast(100).map { it[Akis.DISARI] }.filter { !it.isNaN() }; eski = if (d.isEmpty()) 0f else (-1.5f + 6f * d.average().toFloat()).coerceIn(-1.5f, 3f) }
        val o = if (l.isNaN()) eski else (1 - pay) * eski + pay * l
        if (i % 5 == 0) { val b = dalgin * (1 - 1f / 45) + (1 - dalgin) / 480f; dalgin = 1 / (1 + kotlin.math.exp(-(kotlin.math.ln(b / (1 - b)) + o * 0.14f))) }
        canli.add(dalgin)
        s.satir(t, v, kopuk, o, eski, l, Float.NaN, Float.NaN, if (fotolar.isEmpty() || v[0].isNaN()) Float.NaN else Serbest.fotoKaniti(fotolar, kare(v)))
    }
}

const val T0 = 1_798_500_000_000L
fun oynat(k: Kayitli, m: Davranis?, fotolar: List<Pair<FloatArray, Boolean>>): Pair<Serbest, FloatArray> {
    val s = Serbest(T0); val y = YapayMotor(m, fotolar); k.satirlar.forEachIndexed { i, v -> y.ver(T0 + (i + 1) * 200L, v, i == 0, s) }; s.hesapla(); return s to y.canli.toFloatArray()
}

/** Pencerenin gerçeği: en az onda dokuzu tek durumsa o durum, değilse null. */
fun gercek(k: Kayitli, b: Int): Boolean? { var n = 0; for (i in b until b + Akis.PENCERE) if (k.gercek[i]) n++; return if (n >= Akis.PENCERE * 0.9f) true else if (n <= Akis.PENCERE * 0.1f) false else null }

/** Denenip bırakılan yol: yanıtın, aynı durumun kesintisiz sürdüğü komşu satırlara yayılması. [ilk, son). */
fun Serbest.cevre(b: Int, s: Int, dagilma: Boolean, enCok: Int): Pair<Int, Int> {
    fun ait(i: Int) = i in 0 until minOf(n, p.size) && (if (dagilma) p[i] else 1 - p[i]) > 0.85f
    var x = b; var y = s
    while (y - x < enCok) { val g = ait(x - 1) && !akis.kopuk[x]; val i = ait(y) && !akis.kopuk[y]; if (!g && !i) break; if (g) x--; if (i && y - x < enCok) y++ }
    return x to y
}

package kurul

import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.Kurul
import kotlin.math.max
import kotlin.random.Random
import kotlin.random.asJavaRandom

const val GUN = 86_400_000L
/** Bir pazartesi, 08.00 (UTC). */
const val T0 = 1_798_444_800_000L

/**
 * Yapay kişi: dört yöntemin logitleri doğrudan üretilir, kamera ve ağlar yoktur. guc: yöntemin logitindeki işaret (0: yazı tura, eksi: ters).
 * pay: zincirdeki payları (hareket, derin, seyir). gozGuc: göz görünmüyorken derin ağın gücü. ortak: yöntemlerin aynı yanılgıyı paylaşması.
 */
/** Öğrencisiz dört üyenin sayıları, beşinci üyeyle tamamlanmış. */
fun gorus(vararg l: Float) = FloatArray(Kurul.UYE) { l.getOrElse(it) { Float.NaN } }
fun pay(vararg w: Float) = FloatArray(Kurul.UYE) { w.getOrElse(it) { 0f } }

class Kurgu(val ad: String, val guc: FloatArray, val pay: FloatArray = floatArrayOf(0.5f, 0.4f, 0.25f), val gozGuc: Float? = null, val ortak: Float = 0.5f, val rastgeleYanit: Boolean = false, val dagilmaOrani: Float = 0.25f, val kayma: FloatArray = FloatArray(4))

val KURGULAR = listOf(
    Kurgu("Öneri zaten yerinde", floatArrayOf(0.7f, 1.0f, 1.1f, 0.8f)),
    Kurgu("Derin ağ yazı tura", floatArrayOf(0.7f, 1.1f, 0f, 0.7f), floatArrayOf(0.5f, 0.6f, 0.25f)),
    Kurgu("Derin ağ ters", floatArrayOf(0.8f, 1.1f, -0.7f, 0.8f), floatArrayOf(0.5f, 0.6f, 0.25f)),
    Kurgu("Derin ağ göz yokken ters", floatArrayOf(0.7f, 0.9f, 1.3f, 0.7f), floatArrayOf(0.5f, 0.6f, 0.25f), gozGuc = -1.0f),
    Kurgu("Belirtiler dağılmaya kaymış", floatArrayOf(0.8f, 1.0f, 1.0f, 0.8f), kayma = floatArrayOf(1.2f, 0.6f, 0f, 0f)),
    Kurgu("Yanıtlar rastgele", floatArrayOf(0.7f, 1.0f, 1.1f, 0.8f), rastgeleYanit = true),
)

class YapayYanit(val k: Kurgu, tohum: Int) {
    private val r = Random(tohum * 7919L + 13); private val j = r.asJavaRandom()
    private val gunKayma = FloatArray(4)
    private fun g() = j.nextGaussian().toFloat()
    private val oturumKayma = FloatArray(4)
    /**
     * Bir serbest eğitimin yanıtları: aynı saat, aynı oturuş, ortak bir kayma. Sorulan anlar yöntemlerin en kararsız kaldıklarıdır.
     * Oturum numarasız verilirse olağan seçilmiş soru gibi sayılır.
     */
    fun oturum(z: Long, an: Int, oturum: Long = z): List<Kurul.Not> {
        yeniGun(); for (i in 0 until 4) oturumKayma[i] = 0.5f * g()
        val l = List(an) { i -> List(6) { not(z) }.minBy { kotlin.math.abs(it.son) }.let { n -> Kurul.Not(z + i * 120_000L, false, n.etiket, n.l, n.w0, n.son, n.k, n.b, oturum) } }
        oturumKayma.fill(0f); return l
    }
    fun yeniGun() { for (i in 0 until 4) gunKayma[i] = 0.25f * g() }

    /** Bir soru. gercek verilirse o durumda, verilmezse kişinin dağılma oranına göre. secili: önerinin kararsız kaldığı an. */
    fun not(z: Long, secili: Boolean = false, durum: Boolean? = null): Kurul.Not {
        var en: Kurul.Not? = null
        for (deneme in 0 until if (secili) 4 else 1) {
            val d = durum ?: (r.nextFloat() < k.dagilmaOrani); val goz = r.nextFloat() < 0.75f; val y = if (d) 1f else -1f; val o = g() * k.ortak
            val l = FloatArray(Kurul.UYE) { i -> if (i == Kurul.OGRENCI) Float.NaN else { val s = if (i == Kurul.DERIN && !goz && k.gozGuc != null) k.gozGuc else k.guc[i]; s * y + k.kayma[i] + gunKayma[i] + oturumKayma[i] + o + 0.9f * g() } }
            val h = k.pay[0] * (0.7f + 0.3f * r.nextFloat()); val a = k.pay[1] * (0.7f + 0.3f * r.nextFloat()); val s = k.pay[2] * (0.7f + 0.3f * r.nextFloat())
            val w = FloatArray(Kurul.UYE); Kurul.paylar(h, a, s, w)
            val soz = if (k.rastgeleYanit) r.nextBoolean() else d != (r.nextFloat() < 0.05f)
            val n = Kurul.Not(z, !secili, if (soz) Etiket.DAGILMA else Etiket.ODAK, l, w, Kurul.oneri(l, w), 0f, intArrayOf(if (goz) 1 else 0, 1 + r.nextInt(2), Kurul.saatDilimi(z), 1 + r.nextInt(3), if (r.nextFloat() < 0.8f) 1 else 0))
            if (en == null || kotlin.math.abs(n.son) < kotlin.math.abs(en.son)) en = n
        }
        return en!!
    }
    /** Günde adet yanıt, üçte biri seçilmiş an. */
    fun gun(g: Int, adet: Int): List<Kurul.Not> { yeniGun(); return List(adet) { i -> not(T0 + g * GUN + i * 5_400_000L, i % 3 == 2) } }
    /** Yepyeni günler, gerçek durumuyla (yanıt hatasız): dengeli ölçüm için iki durumdan eşit sayıda. */
    fun sinav(gunSayisi: Int, adet: Int): List<Pair<Kurul.Not, Boolean>> = (0 until gunSayisi).flatMap { g -> yeniGun(); List(adet) { i -> val d = i % 2 == 0; not(T0 + (500 + g) * GUN + (i % 12) * 3_600_000L, false, d) to d } }
}

/** Dengeli isabet: iki durumdaki isabetin ortalaması. */
fun dengeli(l: List<Pair<Boolean, Boolean>>): Double { val a = l.filter { it.second }; val b = l.filter { !it.second }; return (a.count { it.first }.toDouble() / max(1, a.size) + b.count { !it.first }.toDouble() / max(1, b.size)) / 2 }
fun dengeliOneri(s: List<Pair<Kurul.Not, Boolean>>) = dengeli(s.map { (n, d) -> (Kurul.oneri(n.l, n.w0) + n.k > 0f) to d })
/** Uygulamadaki yol: kurul söz vermezse öneri. */
fun dengeliKurul(ku: Kurul, s: List<Pair<Kurul.Not, Boolean>>) = dengeli(s.map { (n, d) -> ((ku.birlestir(n.l, n.w0, n.b) ?: Kurul.oneri(n.l, n.w0)) + n.k > 0f) to d })

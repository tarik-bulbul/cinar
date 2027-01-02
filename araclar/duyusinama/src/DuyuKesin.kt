package duyu

import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.DuyuKurucu
import com.tarikbulbul.cinar.cekirdek.El
import com.tarikbulbul.cinar.cekirdek.ElOlcusu
import com.tarikbulbul.cinar.cekirdek.GovdeEkseni
import com.tarikbulbul.cinar.cekirdek.GovdeYeri
import com.tarikbulbul.cinar.cekirdek.Izdusum
import com.tarikbulbul.cinar.cekirdek.Kimilti
import com.tarikbulbul.cinar.cekirdek.KirpmaSayaci
import com.tarikbulbul.cinar.cekirdek.Kutu
import com.tarikbulbul.cinar.cekirdek.SabitKesit
import com.tarikbulbul.cinar.cekirdek.elKesiti
import com.tarikbulbul.cinar.cekirdek.nesnePuani
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlin.system.exitProcess

private var gecen = 0
private var dusen = 0
private fun sina(ad: String, f: () -> Boolean) {
    val s = try { f() } catch (e: Throwable) { e.printStackTrace(); false }
    if (s) gecen++ else dusen++
    println((if (s) "  geçti  " else "  DÜŞTÜ  ") + ad)
}
private fun yakin(a: Float, b: Float, pay: Float = 1e-3f) = a.isNaN() && b.isNaN() || abs(a - b) <= pay

// ---------- Kırpma ----------
/** Gözün kapalılığı: her kapanma (başı, süresi) iniş ve kalkışı yumuşak bir tepe. */
private fun goz(t: Long, kapanmalar: List<Pair<Long, Long>>, taban: Float): Float {
    var v = taban
    for ((b, s) in kapanmalar) if (t in b..b + s) { val k = 40f; val u = minOf(t - b, b + s - t).toFloat(); v = taban + (0.85f - taban) * (1 - exp(-u / k)) }
    return v
}
private fun say(ara: Long, sure: Long, kapanmalar: List<Pair<Long, Long>>, gurultu: Float = 0f, taban: (Long) -> Float = { 0.12f }): Pair<Int, Long> {
    val s = KirpmaSayaci(); val r = Random(3); var n = 0; var uzun = 0L; var t = 0L
    while (t < sure) { if (s.kare(t, (goz(t, kapanmalar, taban(t)) + (r.nextFloat() - 0.5f) * 2 * gurultu).coerceIn(0f, 1f))) n++; uzun = maxOf(uzun, s.biten); t += ara }
    return n to uzun
}
private fun kirpma() {
    val on = (1..20).map { it * 3_000L + it * 37L to 200L }
    sina("15 kare/sn: 20 kırpmanın 20'si") { say(66, 65_000, on).first == 20 }
    sina("15 kare/sn, gürültülü: 20 kırpmanın 20'si") { say(66, 65_000, on, 0.08f).first == 20 }
    sina("5 kare/sn: fazla saymaz, 300 ms'lik kırpmaların çoğunu bulur") { say(190, 65_000, on.map { it.first to 300L }).first in 14..20 }
    sina("yalnız gürültü: kırpma yok") { say(66, 120_000, emptyList(), 0.12f).first == 0 }
    sina("3 saniyelik kapanma kırpma değildir, süresi ölçülür") { say(66, 20_000, listOf(8_000L to 3_000L)).let { it.first == 0 && it.second in 2_700..3_000 } }
    sina("aşağı bakış kırpma değildir, sonrasında sayım sürer") { say(66, 60_000, listOf(35_000L to 200L, 40_000L to 200L), 0.03f) { if (it in 15_000..50_000) 0.48f else 0.12f }.first == 2 }
    sina("yüz kaçınca yarım kapanma sayılmaz") { val s = KirpmaSayaci(); var n = 0; for (i in 0 until 40) if (s.kare(i * 66L, 0.1f)) n++; s.kare(2_706, 0.8f); if (s.kare(5_000, 0.1f)) n++; n == 0 && !s.kapali }
}

// ---------- İskelet ----------
private fun iskelet(): FloatArray {
    val d = FloatArray(99); fun k(i: Int, x: Float, y: Float, z: Float) { d[i * 3] = x; d[i * 3 + 1] = y; d[i * 3 + 2] = z }
    k(0, 0.02f, -0.62f, -0.22f); k(7, 0.09f, -0.64f, -0.08f); k(8, -0.06f, -0.63f, -0.08f); k(9, 0.04f, -0.56f, -0.2f); k(10, 0f, -0.56f, -0.2f)
    k(11, 0.18f, -0.45f, 0.01f); k(12, -0.17f, -0.43f, -0.01f); k(13, 0.25f, -0.2f, -0.08f); k(14, -0.24f, -0.19f, -0.1f); k(15, 0.1f, -0.15f, -0.3f); k(16, -0.08f, -0.16f, -0.32f)
    return d
}
/** Kamerayı döndürür: önce yana, sonra yukarı, sonra kendi çevresinde. */
private fun dondur(d: FloatArray, yan: Float, dik: Float, yatik: Float): FloatArray {
    val c = d.copyOf()
    fun cevir(a: Int, b: Int, derece: Float) { val r = derece / 57.29578f; for (i in 0 until c.size / 3) { val x = c[i * 3 + a]; val y = c[i * 3 + b]; c[i * 3 + a] = x * cos(r) - y * sin(r); c[i * 3 + b] = x * sin(r) + y * cos(r) } }
    cevir(0, 2, yan); cevir(1, 2, dik); cevir(0, 1, yatik); return c
}
private fun iskeletSina() {
    val d = iskelet(); val g = FloatArray(33) { 1f }; val yukari = floatArrayOf(0f, -1f, 0f); val once = GovdeEkseni.kur(d, g, yukari)!!; val n = Duyu.EKLEMLER.size * 3
    sina("kamera ±40 derece dönünce iskelet değişmez") {
        listOf(-40f, -20f, 0f, 20f, 40f).all { a -> listOf(-40f, 0f, 40f).all { b -> listOf(-15f, 0f, 15f).all { c -> GovdeEkseni.kur(dondur(d, a, b, c), g, dondur(yukari, a, b, c))!!.let { v -> (0 until n).all { yakin(v[it], once[it]) } } } } }
    }
    sina("dönüş açısı kameranınkini izler") { val v = GovdeEkseni.kur(dondur(d, 30f, 0f, 0f), g, yukari)!!; yakin(abs(v[n] - once[n]), 30f, 0.1f) }
    sina("eksen yönleri: burun önde ve yukarıda, sol kulak solda") { once[1] > 0.3f && once[2] > 0.3f && once[3] > once[6] }
    sina("görünmeyen eklem NaN, omuz yoksa null, omuz çizgisi düşeyse null") { val h = g.copyOf().also { it[16] = 0.1f }; val v = GovdeEkseni.kur(d, h, yukari)!!; v[n - 1].isNaN() && !v[0].isNaN() && GovdeEkseni.kur(d, g.copyOf().also { it[11] = 0.2f }, yukari) == null && GovdeEkseni.kur(d, g, floatArrayOf(1f, 0f, 0f)) == null }
    sina("tabletin eğiminden yukarı: dik ve yan tutuş, ön ve arka kamera") {
        fun e(x: Float, y: Float, z: Float) = GovdeEkseni.yukari(floatArrayOf(x, y, z), true)
        // Tablet dik, ekranı 30 derece yukarı bakıyor; sonra aynısı yan tutuşta.
        listOf(e(0f, 0.866f, 0.5f), e(0.866f, 0f, 0.5f), e(-0.866f, 0f, 0.5f), GovdeEkseni.yukari(floatArrayOf(0f, 0.866f, -0.5f), false), GovdeEkseni.yukari(30f)).all { yakin(it[0], 0f) && yakin(it[1], -0.866f) && yakin(it[2], 0.5f) } && Kimilti.egim(floatArrayOf(1f, 0f, 0f, 0f))[2] == 1f
    }
}

// ---------- El ----------
/** Parmakların bükülmesinden el: her boğumda derece. sira: baş, işaret, orta, yüzük, serçe. */
private fun elYap(bukme: FloatArray, bas: FloatArray): FloatArray {
    val d = FloatArray(63); fun k(i: Int, x: Float, y: Float, z: Float) { d[i * 3] = x; d[i * 3 + 1] = y; d[i * 3 + 2] = z }
    for (p in 0..3) { var y = 0.09f; var z = 0f; var a = 0f; val x = -0.025f + p * 0.018f; k(5 + p * 4, x, y, z); for ((j, b) in listOf(0.045f, 0.025f, 0.02f).withIndex()) { a += bukme[p] / 57.29578f; y += b * cos(a); z -= b * sin(a); k(6 + p * 4 + j, x, y, z) } }
    k(4, bas[0], bas[1], bas[2]); return d
}
private fun kare(x: Float, y: Float, boy: Float, aci: Float = 0f, uc: Float = 0f) = FloatArray(42).also { k -> for (i in 0..20) { val p = if (i == 0) 0f else ((i - 1) / 4 - 2) * 0.2f; val u = if (i == 0) 0f else 1f + ((i - 1) % 4) * 0.3f + if (i % 4 == 0) uc else 0f; k[i * 2] = x + boy * (p * cos(aci) - u * sin(aci)); k[i * 2 + 1] = y + boy * (p * sin(aci) + u * cos(aci)) } }
private fun elSina() {
    val kalem = elYap(floatArrayOf(45f, 50f, 75f, 80f), floatArrayOf(-0.02f, 0.12f, -0.065f)); val duz = elYap(FloatArray(4) { 3f }, floatArrayOf(-0.09f, 0.08f, 0f)); val yumruk = elYap(FloatArray(4) { 85f }, floatArrayOf(-0.02f, 0.08f, -0.04f)); val isaret = elYap(floatArrayOf(3f, 85f, 85f, 85f), floatArrayOf(-0.02f, 0.08f, -0.04f))
    sina("kalem tutuşu düz elden, yumruktan ve işaret eden elden ayrılır") { ElOlcusu.kalem(kalem) > 0.5f && listOf(duz, yumruk, isaret).all { ElOlcusu.kalem(it) < 0.2f } }
    sina("kapalılık: düz el 0, yumruk 1") { ElOlcusu.kapali(duz) < 0.1f && ElOlcusu.kapali(yumruk) > 0.9f }
    sina("parmak uçları elin yerinden, dönmesinden ve boyundan bağımsız") { val a = ElOlcusu.uclar(kare(0.3f, 0.5f, 0.05f))!!; val b = ElOlcusu.uclar(kare(0.6f, 0.4f, 0.09f, 0.7f))!!; a.indices.all { yakin(a[it], b[it]) } }
    val g = GovdeYeri(0.2f, 0.5f, 0.4f, 0.5f, 0.2f, floatArrayOf(0.4f, 0.6f, 0.6f, 0.6f)); val sag = El(kare(0.41f, 0.6f, 0.03f), kalem, false); val sol = El(kare(0.61f, 0.6f, 0.03f), duz, true)
    sina("el tarafı bilekten bulunur, ağın yanlış görüşü ezilir; ikinci kez bulunan el atılır") { ElOlcusu.ayir(listOf(sol, sag), g).let { it[0] === sag && it[1] === sol } && ElOlcusu.ayir(listOf(sag, sag), g).let { it[0] === sag && it[1] == null } && ElOlcusu.ayir(listOf(sag), null)[1] === sag }
    sina("bilek görünmeyince el kesiti göğsün önünde, karenin içinde") { val k = elKesiti(GovdeYeri(0.3f, 0.5f, 0.4f, 0.5f, 0.2f, FloatArray(4) { Float.NaN }), 0.6f); k[0] >= 0 && k[1] >= 0 && k[0] + k[2] <= 1.001f && k[1] + k[2] <= 0.601f }
}

// ---------- Satırlar ----------
private fun ic(p: FloatArray, q: FloatArray) = p.indices.sumOf { (p[it] * q[it]).toDouble() }
private fun satirSina() {
    val l = ArrayList<Duyu.Satir>(); val d = DuyuKurucu({ it + 1_000_000 }) { l.add(it) }; val on = listOf(3_100L to 200L, 5_300L to 200L)
    val ifade = FloatArray(Duyu.IFADELER.size) { it / 100f }; val g = GovdeYeri(0.2f, 0.5f, 0.4f, 0.5f, 0.2f, floatArrayOf(0.4f, 0.6f, 0.6f, 0.6f)); val isk = GovdeEkseni.kur(iskelet(), FloatArray(33) { 1f }, floatArrayOf(0f, -1f, 0f))
    for (t in 0L..8_000L step 66) {
        val v = goz(t, on, 0.12f); d.yuz(t, true, v, ifade, Bakis(t % 5f, 0f, 3f, 0f, v, 0.1f))
        if (t % 990 == 0L) d.iskelet(t, isk)
        if (t % 1_980 in listOf(0L, 264L)) d.eller(t, arrayOf(El(kare(0.4f + t / 264 % 2 * 0.02f, 0.6f, 0.03f), FloatArray(63) { it / 63f }, true), null), g)
        if (t == 1_320L) d.gomu(t, FloatArray(Duyu.GOMU) { 0.1f })
    }
    sina("saniyede bir satır, duvar saati düzenli") { l.size == 7 && l.zipWithNext().all { (a, b) -> b.z - a.z == Duyu.ADIM } && l[0].z == 1_001_000L && l.all { it.v.size == Duyu.BOY } }
    sina("kırpmalar doğru satırda, toplam 2") { l.sumOf { it.v[Duyu.KIRPMA].toInt() } == 2 && l[3].v[Duyu.KIRPMA] == 1f && l[5].v[Duyu.KIRPMA] == 1f && l[3].v[Duyu.KAPALI_PAY] in 0.05f..0.35f }
    sina("ifade, kare sayısı ve seyrek ölçümler satırlarda") { l.all { yakin(it.v[Duyu.IFADE + 5], 0.05f) && it.v[Duyu.KARE] in 14f..16f && !it.v[Duyu.ISKELET].isNaN() && it.v[Duyu.YOK] == 0f } && l.all { it.v[Duyu.EL] == 1f && it.v[Duyu.EL + Duyu.EL_BOY] == 0f && it.v[Duyu.EL + Duyu.EL_BOY + 1].isNaN() } && l.count { it.gomu != null } == 1 }
    sina("ölçülmeyen alan NaN'dır, sıfır değil") { l.all { it.v[Duyu.NESNE].isNaN() && it.v[Duyu.OYALAYAN].isNaN() } }
    l.clear(); for (t in 8_500L..12_000L step 500) { d.kisi(t, false); d.ilerle(t) }
    sina("kimse yokken: YOK 1, göz ve iskelet NaN") { l.last().v.let { it[Duyu.YOK] == 1f && it[Duyu.KARE] == 0f && it[Duyu.KIRPMA].isNaN() && it[Duyu.ISKELET].isNaN() && it[Duyu.EL].isNaN() && it[Duyu.IFADE].isNaN() } }
    l.clear(); d.ilerle(60_000); d.ilerle(61_000)
    sina("uzun kopukluk satır uydurmaz") { l.size == 1 }
    sina("ifadeler: sağ sol ortalanır, tek olan olduğu gibi, eksik NaN") { val v = DuyuKurucu.ifadeler(mapOf("eyeSquintLeft" to 0.2f, "eyeSquintRight" to 0.4f, "jawOpen" to 0.7f)); yakin(v[0], 0.3f) && v[Duyu.IFADELER.indexOf("jawOpen")] == 0.7f && v[1].isNaN() }
    sina("nesne: önündeki sayılır, arkadaki sayılmaz") { val v = nesnePuani(listOf(1 to Kutu(0.45f, 0.8f, 0.1f, 0.1f, 0.6f), 2 to Kutu(0f, 0.1f, 0.1f, 0.1f, 0.9f)), Kutu(0.3f, 0.2f, 0.4f, 0.8f, 1f), emptyList(), 0f, 0.6f); v[1] == 0.6f && v[2] == 0f }
    sina("görüntü özeti birim boyda, yenilenebilir, benzerliği korur") { val r = Random(1); val a = FloatArray(1024) { r.nextFloat() - 0.5f }; val b = FloatArray(1024) { a[it] + (r.nextFloat() - 0.5f) * 0.2f }; val x = Izdusum(1024).indir(a)!!; val y = Izdusum(1024).indir(b)!!; abs(ic(x, x) - 1) < 1e-3 && ic(x, y) > 0.9 && Izdusum(1024).indir(FloatArray(1024)) == null }
    sina("sabit kesit: küçük oynamada durur, büyükte yenilenir") { val k = SabitKesit(0.1f, 0.2f, 3_000); k.sec(0, 100f, 100f, 400f, 1080f); val a = k.sec(500, 115f, 95f, 420f, 1080f); val ay = !k.yeni && a[0] == 100f
        k.sec(1_000, 260f, 100f, 400f, 1080f); (ay && k.yeni) }
}

fun main() {
    kirpma(); iskeletSina(); elSina(); satirSina()
    println("$gecen geçti, $dusen düştü")
    exitProcess(if (dusen == 0) 0 else 1)
}

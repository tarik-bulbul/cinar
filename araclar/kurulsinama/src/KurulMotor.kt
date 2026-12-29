package kurul

import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.AlanAdi
import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.DikkatAyari
import com.tarikbulbul.cinar.cekirdek.DikkatMotoru
import com.tarikbulbul.cinar.cekirdek.Evre
import com.tarikbulbul.cinar.cekirdek.OdakModeli
import com.tarikbulbul.cinar.cekirdek.Serbest
import com.tarikbulbul.cinar.cekirdek.SeyirAkisi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import kotlin.random.Random
import kotlin.random.asJavaRandom

/** Gerçek motorun yapay bakışla bir koşusu. sn: saniyede bir [dalgın, son karar]. serbest: motorun Serbest'e verdiği satırlar. yargi: dakikada bir. */
class Kosu(val sn: List<FloatArray>, val serbest: Serbest, val yargi: List<FloatArray>, val bagli: Int, val seyirli: Int)

private const val KARE = 200L
private val AG = AgModeli.Karar(0f, 0.4f, 0.8f, 0.9f)

/**
 * On dakika öğrenme, sonra ikişer dakikalık çalışma ve dağılma bölümleri. Dağılmanın yarısı çalışma yerine bakarak dalmadır. Bakışlar tohumdan
 * çıkar: iki koşu aynı tohumla aynı kareleri görür. dortUye: derin ağın kararı uydurulur, seyrin payı açılır; böylece dört üye de söz alır.
 */
fun motorKos(tohum: Int, bolum: Int, davranis: Davranis?, seyir: SeyirModeli?, duyarlilik: Int = 1, denge: Float = 0f, dortUye: Boolean = false, telefon: Boolean = false, her: (DikkatMotoru, Serbest, Int) -> Unit = { _, _, _ -> }, hazirla: (DikkatMotoru) -> Unit = {}): Kosu {
    val r = Random(tohum * 101L + 5); val j = r.asJavaRandom(); fun g() = j.nextGaussian().toFloat()
    val m = DikkatMotoru(OdakModeli(), DikkatAyari(duyarlilik = duyarlilik)) {}; val sn = ArrayList<FloatArray>(); val yargi = ArrayList<FloatArray>(); var bagli = 0; var seyirli = 0
    m.basla(emptyList(), 0, listOf(AlanAdi(1, "Tablet")), false); m.denge = denge; hazirla(m)
    var t = T0; var x = 0f; var y = -14f; var kalan = 0; var s: Serbest? = null; val yargilar = alan(m, "yargilar") as ArrayDeque<*>
    fun kare(dagilma: Int, tel: Boolean) {
        if (kalan-- <= 0) { kalan = if (dagilma == 1) 20 + r.nextInt(30) else 1 + r.nextInt(6); if (dagilma == 2) { x = 28f + 6 * g(); y = 6 * g() } else { x = 7 * g(); y = -14f + 4 * g() } }
        val k = if (r.nextFloat() < (if (dagilma == 1) 0.02f else 0.04f)) 0.8f else 0.1f + 0.03f * g()
        if (dortUye) { m.seyir?.karar?.let { koy(it, "pay", 0.3f) }
            koy(m, "agL", (if (dagilma == 0) -1f else 1f) + 0.5f * kotlin.math.sin(t % 1_000_000 / 7_000f)); koy(m, "agAni", t); koy(m, "agKarar", AG) }
        m.kare(t, Bakis(x + 0.4f * g(), y + 0.4f * g(), x * 0.4f + 0.3f * g(), y * 0.4f + 0.3f * g(), k.coerceIn(0f, 1f), 0.2f, 0.5f + 0.002f * g(), 0.4f + 0.002f * g()), tel); t += KARE
    }
    repeat(20 * 60 * 5) { if (m.evre != Evre.OLCUYOR) kare(0, false) }
    check(m.evre == Evre.OLCUYOR) { "motor ölçmeye geçmedi: ${m.evre}" }
    m.davranis = davranis; m.seyir = seyir?.let { q -> SeyirAkisi { _, _ -> }.also { it.model = q } }
    repeat(5 * 60) { kare(0, false) }
    s = Serbest(t); m.serbest = s
    for (b in 0 until bolum) for (i in 0 until 600) { kare(if (b % 2 == 0) 0 else if (b % 4 == 1) 1 else 2, telefon && b % 4 == 3 && i > 300)
        if (i % 5 == 4) { sn.add(floatArrayOf(m.dalgin, (yargilar.lastOrNull() as FloatArray?)?.get(3) ?: Float.NaN)); if (m.karar != null) bagli++; if (m.seyirPayi() > 0f) seyirli++; her(m, s, sn.size - 1) }
        if (i % 300 == 299) m.yargi()?.let(yargi::add) }
    return Kosu(sn, s, yargi, bagli, seyirli)
}

private fun koy(o: Any, ad: String, v: Any?) = o.javaClass.getDeclaredField(ad).also { it.isAccessible = true }.set(o, v)
fun alan(o: Any, ad: String): Any? = o.javaClass.getDeclaredField(ad).also { it.isAccessible = true }.get(o)

/** Motorun kendi satırlarından hareket modeli: yapay ileri eğitim. */
fun motorModeli(tohum: Int): Davranis? {
    val s = motorKos(tohum, 24, null, null).serbest; val a = Akis()
    for (i in 0 until s.n) a.ekle(s.akis.pencere(i, 1), s.akis.kopuk[i])
    var b = 0; while (b < a.n) { val d = b / 600 % 2 == 1; a.araliklar.add(Akis.Aralik(b, minOf(a.n, b + 600), d, if (d) Ad.ADIM else Ad.OKUMA, true)); b += 600 }
    return Davranis.egit(listOf(Davranis.Kayit(a)), { _, x, y -> x !in -18f..18f || y !in -28f..2f }, 2)
}

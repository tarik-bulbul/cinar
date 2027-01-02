package ogrenci

import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.AgEgitimi
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Etiket
import java.util.Random
import kotlin.math.sin

// Derin ağın yapay verisi. 4.8 kaynağıyla da derlenir (eski/EskiUret.kt): iki sürümde de yalnız ortak işlevler kullanılır. Başarı ölçmez.

/** Yapay bir satır. d: dağılma. */
fun agSatiri(r: Random, d: Boolean, i: Int, f: FloatArray): FloatArray { val v = FloatArray(Akis.KANAL)
    for (k in 0 until Akis.DISARI) v[k] = f[k] + 0.25f * r.nextGaussian().toFloat() + if (k < 2) 0.5f * sin(i * (if (d) 0.05f else 0.6f) + k) else 0f
    if (d) { v[Akis.GX] += 0.7f; v[Akis.BX] += 0.5f; if (r.nextFloat() < 0.5f) v[Akis.DISARI] = 1f }
    if (r.nextFloat() < 0.03f) { v[Akis.GX] = Float.NaN; v[Akis.GY] = Float.NaN; v[Akis.DISARI] = Float.NaN }; if (r.nextFloat() < 0.02f) for (k in Akis.BOYUN until Akis.DISARI) v[k] = Float.NaN
    return v }
fun agOturusu(r: Random) = FloatArray(Akis.KANAL) { 0.3f * r.nextGaussian().toFloat() }
fun agPenceresi(r: Random, d: Boolean, f: FloatArray = agOturusu(r)) = FloatArray(Akis.PENCERE * Akis.KANAL).also { p -> for (i in 0 until Akis.PENCERE) agSatiri(r, d, i, f).copyInto(p, i * Akis.KANAL) }

/** gun günde altı odak, dört dağılma, bir kısmen yanıtı ve bos etiketsiz an. */
fun agBellegi(tohum: Long, gun: Int = 6, bos: Int = 12, bas: Long = T0): Bellek { val r = Random(tohum); val b = Bellek()
    for (g in 0 until gun) { val z = bas + g * GUN; for (h in 0 until 11) { val e = if (h < 6) Etiket.ODAK else if (h < 10) Etiket.DAGILMA else Etiket.KISMEN; val f = agOturusu(r); val d = if (h == 10) r.nextBoolean() else h >= 6
            b.ekle(z + 3_600_000L + h * 900_000L, 1, 1 + g % 2, e, h % 3 == 0, List(240) { agSatiri(r, d, it, f) }) }
        for (h in 0 until bos) b.ekle(Ani(z + 1_000L + h * 1_200_000L, 1, 1 + g % 2, Etiket.YOK, 0, false, Ani.sikistir(agPenceresi(r, r.nextFloat() < 0.3f)))) }
    return b }

/** İleri eğitimin küçük bir kaydı: dk dakika çalışma, kotu dakika dağılma. */
fun agAkisi(tohum: Long, dk: Int, kotu: Int): Akis { val r = Random(tohum); val a = Akis(); val f = agOturusu(r); for (i in 0 until dk * 300) a.ekle(agSatiri(r, false, i, f), i == 0 || i % 2_500 == 0)
    for (m in 0 until kotu) { val b = a.n; for (i in 0 until 300) a.ekle(agSatiri(r, true, i, f), m == 0 && i == 0); a.araliklar.add(Akis.Aralik(b, a.n, true, Ad.ADIM, false)) }
    a.araliklar.add(Akis.Aralik(600, 720, false, Ad.OKUMA, true)); a.araliklar.add(Akis.Aralik(2_000, 2_120, false, Ad.DAGILMA, true)); return a }

val AG_SIMDI = T0 + 20 * GUN
fun agVerisi() = agBellegi(5).kopya() to listOf(AgEgitimi.Kayit(1, 1, agAkisi(9, 15, 5), T0 + 2 * GUN))
/** Kararların karşılaştırıldığı pencereler: (pencere, iş, açı). */
fun agSorulari() = Random(77).let { r -> List(24) { Triple(agPenceresi(r, it % 2 == 1), 1, 1 + it % 3) } }

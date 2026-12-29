package ogrenci

import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.OgrenciCalistirici
import com.tarikbulbul.cinar.cekirdek.OgrenciDurumu
import com.tarikbulbul.cinar.cekirdek.OgrenciGirisi
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciOlayi
import java.util.Random
import kotlin.math.exp
import kotlin.math.sqrt

// Yalnız kodun işleyişini sınayan yapay sayılar. İnsan davranışına benzemez, başarı ölçmez.

const val GUN = 86_400_000L
const val T0 = 20_000 * GUN

fun duyu(r: Random, dagilma: Boolean): FloatArray { val v = FloatArray(Duyu.BOY) { 0.3f + 0.1f * r.nextGaussian().toFloat() }
    if (dagilma) { v[Duyu.NESNE] += 0.35f; v[Duyu.EL + Duyu.EL_KALEM] -= 0.3f }; if (r.nextFloat() < 0.1f) v.fill(Float.NaN, Duyu.EL, Duyu.EL + Duyu.EL_BOY); return v }
fun gomu(r: Random, dagilma: Boolean): FloatArray { val g = FloatArray(Duyu.GOMU) { r.nextGaussian().toFloat() + if (it < 6 && dagilma) 1f else 0f }; val b = sqrt(g.sumOf { (it * it).toDouble() }).toFloat(); return FloatArray(g.size) { g[it] / b } }
fun akis(r: Random) = List(5) { FloatArray(Akis.KANAL) { r.nextGaussian().toFloat() * 0.3f } }

class Veri(val kayitlar: List<OgrenciKaydi>, val yanitlar: List<OgrenciOlayi>, val yumusak: List<OgrenciOlayi>)

/** gun günde birer kayıt; her birinde 100 saniyelik hâller. Her üçüncü hâl yanıtlı, ötekiler yumuşak etiketli. etiket: yanıtı değiştirir. */
fun veri(tohum: Long, gun: Int = 6, hal: Int = 24, simdiki: Float = 0.7f, etiket: (Boolean, Random) -> Boolean = { d, _ -> d }): Veri {
    val r = Random(tohum); val k = ArrayList<OgrenciKaydi>(); val y = ArrayList<OgrenciOlayi>(); val s = ArrayList<OgrenciOlayi>(); var id = 1L
    for (g in 0 until gun) { val q = OgrenciKaydi(1, 1 + g % 2); k.add(q); val z = T0 + g * GUN + 3_600_000L; val hepsi = ArrayList<Boolean>()
        for (h in 0 until hal) { val d = r.nextFloat() < 0.45f; hepsi.add(d); repeat(100) { q.ekle(z + q.n * Duyu.ADIM, duyu(r, d), if (g == 0) null else gomu(r, d), OgrenciGirisi.akisOzeti(akis(r))) } }
        for ((h, d) in hepsi.withIndex()) { val b = h * 100; if (h % 3 == 0) { val e = etiket(d, r); y.add(OgrenciOlayi(id++, q, b + 50, b + 98, if (e) 1f else 0f, 1f, true, if ((r.nextFloat() < simdiki) == e) 1f else -1f)) } else s.add(OgrenciOlayi(id++, q, b + 5, b + 95, if (d) 0.8f else 0.2f, 0.7f, false)) } }
    return Veri(k, y, s)
}

/** Ağın yerine geçen küçük lojistik bağlanım: eğitim düzenini (sıra, erken durdurma, yarıda kesme) sınamak için. bozul: o adımda NaN döner. */
class TaklitAg(private val bozul: Int = -1) : OgrenciCalistirici {
    override val boy = OgrenciGirisi.GIR + 1
    private var d = OgrenciDurumu(FloatArray(boy), FloatArray(boy), FloatArray(boy), 0f, FloatArray(boy)); var adim = 0; var kapali = false; var nan = false
    override fun kur(z: FloatArray) = FloatArray(boy) { z[it] * 0.01f }
    override fun koy(d: OgrenciDurumu) { this.d = OgrenciDurumu(d.w.copyOf(), d.m.copyOf(), d.v.copyOf(), d.t, d.d.copyOf()) }
    override fun al() = OgrenciDurumu(d.w.copyOf(), d.m.copyOf(), d.v.copyOf(), d.t, FloatArray(0))
    private fun puan(x: FloatArray, o: Int, f: FloatArray): Float { f.fill(0f); val g = OgrenciGirisi.GIR; for (t in 0 until OgrenciGirisi.T) for (k in 0 until g) f[k] += x[o + t * g + k] / OgrenciGirisi.T; f[g] = 1f; var s = 0f; for (k in f.indices) s += f[k] * d.w[k]; return s }
    override fun onegit(x: FloatArray, tam: FloatArray, maske: FloatArray, kapi: FloatArray, hiz: Float, sonum: Float): Float { adim++; for (k in d.w.indices) d.w[k] += hiz * 1e-3f * (x[k] + kapi[k % kapi.size]); return maske.sum() / maske.size }
    override fun egit(x: FloatArray, y: FloatArray, a: FloatArray, kapi: FloatArray, hiz: Float, sonum: Float, bag: Float): Float { if (adim++ == bozul) return Float.NaN
        val f = FloatArray(boy); val e = FloatArray(boy); for (i in y.indices) { val p = 1 / (1 + exp(-puan(x, i * OgrenciGirisi.T * OgrenciGirisi.GIR, f))); for (k in f.indices) e[k] += (p - y[i]) * a[i] * f[k] / y.size }
        for (k in e.indices) { d.m[k] = 0.9f * d.m[k] + e[k]; d.w[k] -= hiz * 60 * (d.m[k] + sonum * d.w[k] + bag * (d.w[k] - d.d[k])) }; d = OgrenciDurumu(d.w, d.m, d.v, d.t + 1, d.d); return 1f }
    override fun yargila(x: FloatArray) = if (nan) Float.NaN else puan(x, 0, FloatArray(boy))
    override fun close() { kapali = true }
}

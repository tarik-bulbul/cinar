package sinama

import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Baz
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.Hece
import kotlin.math.sin
import kotlin.random.Random

/**
 * Yapay kişi: akış satırları (saniyede beş) üretir. Başlangıç modelinin benzetiminden (araclar/onegitim) bağımsız yazıldı ve
 * bilerek zordur: davranışlar birbirine karışır, her kişide odağın ve dağılmanın görünüşü başkadır. Gerçek bir insan değildir,
 * buradan çıkan yüzde gerçek başarı sayılmaz.
 */
class YapayKisi(tohum: Int, /** 0: ayrım kolay, 1: ayrım yok. */ private val zorluk: Float) {
    private val r = Random(tohum * 7919 + 13)
    private fun u(a: Float, b: Float) = a + r.nextFloat() * (b - a)

    /** Bir davranışın kişiye özel ayarları. */
    private class Hal(val gx: Float, val gy: Float, val by: Float, val gez: Float, val tara: Float, val bas: Float, val el: Float, val bilek: Float, val kapak: Float, val boyun: Float, val yan: Float, val dis: Float)
    private fun hal(gy: Float, gez: Float, tara: Float, bas: Float, el: Float, bilek: Float, kapak: Float, boyun: Float, dis: Float) =
        Hal(u(-0.25f, 0.25f), gy + u(-0.25f, 0.25f), gy * 0.6f + u(-0.15f, 0.15f), gez * u(0.6f, 1.5f), tara * u(0.6f, 1.5f), bas * u(0.5f, 1.8f), el + u(-0.3f, 0.3f), bilek * u(0.5f, 1.6f), kapak + u(-0.08f, 0.08f), boyun + u(-0.05f, 0.05f), u(-0.1f, 0.1f), dis)

    // Odak: okuma, yazma, ekran, düşünme. Dağılma: donma, kucağa bakma, etrafa bakma, ele dayanıp dalma, kıpırdanma.
    private val odak = listOf(hal(-0.7f, 0.10f, 0.7f, 0.05f, 1.1f, 0.05f, 0.45f, 0.35f, 0.02f), hal(-1.0f, 0.12f, 0.25f, 0.05f, 1.0f, 0.3f, 0.5f, 0.28f, 0.03f), hal(-0.2f, 0.10f, 0.3f, 0.04f, 1.1f, 0.04f, 0.42f, 0.4f, 0.02f), hal(0.0f, 0.05f, 0.15f, 0.06f, 0.7f, 0.05f, 0.45f, 0.4f, 0.15f))
    private val dagilma = listOf(hal(-0.7f, 0.02f, 0.05f, 0.02f, 1.0f, 0.03f, 0.62f, 0.33f, 0.05f), hal(-1.4f, 0.06f, 0.15f, 0.04f, 0.9f, 0.1f, 0.6f, 0.22f, 0.5f), hal(0.1f, 0.25f, 0.9f, 0.3f, 1.1f, 0.1f, 0.42f, 0.42f, 0.5f), hal(-0.6f, 0.03f, 0.08f, 0.03f, 0.35f, 0.03f, 0.6f, 0.26f, 0.05f), hal(-0.5f, 0.2f, 0.5f, 0.2f, 0.8f, 0.5f, 0.45f, 0.38f, 0.2f))
    private val orta = odak[0]

    /** Günün koşulu: oturuş, kameranın yeri, ışığın titremesi. */
    inner class Gun(val r: Random) {
        private fun f(s: Float) = (r.nextFloat() - 0.5f) * 2 * s
        val gx = f(0.4f); val gy = f(0.4f); val bx = f(0.3f); val by = f(0.3f); val px = f(0.4f); val py = f(0.4f); val yakin = f(0.6f); val govde = f(0.8f); val vucut = f(0.12f); val gurultu = 0.05f + r.nextFloat() * 0.08f

        /** n satırlık tek bir davranış. */
        fun satirlar(dagilmaMi: Boolean, n: Int): List<FloatArray> {
            val s = (if (dagilmaMi) dagilma else odak).random(r); val z = zorluk
            fun k(a: Float, b: Float) = a * (1 - z) + b * z
            val hiz = 0.15f + r.nextFloat() * 0.25f; val faz = r.nextFloat() * 6f; var kay = 0f
            return List(n) { i ->
                val v = FloatArray(Akis.KANAL); val t = i / 5f
                fun g(q: Float) = f(gurultu * q)
                kay = kay * 0.98f + f(k(s.gez, orta.gez)); val tara = sin(t * hiz * 6.28f + faz) * k(s.tara, orta.tara)
                v[Akis.GX] = k(s.gx, orta.gx) + tara + kay + gx + g(2f); v[Akis.GY] = k(s.gy, orta.gy) + kay * 0.5f + gy + g(2f)
                v[Akis.BX] = tara * 0.3f + bx + f(k(s.bas, orta.bas)) + g(1f); v[Akis.BY] = k(s.by, orta.by) + by + f(k(s.bas, orta.bas)) + g(1f)
                v[Akis.PX] = px + g(0.4f); v[Akis.PY] = py + g(0.4f); v[Akis.YAKIN] = yakin + g(0.4f); v[Akis.GOVDE] = govde + g(0.4f); v[Akis.KAPAK] = k(s.kapak, orta.kapak) + g(1.5f)
                val b = k(s.boyun, orta.boyun) + vucut; v[Akis.BOYUN] = b + g(0.4f); v[Akis.BOYUN + 1] = 0.2f + vucut - b * 0.2f + g(0.4f); v[Akis.BOYUN + 2] = k(s.yan, orta.yan) + g(0.4f); v[Akis.EL] = k(s.el, orta.el) + g(1f)
                for (q in 0 until 4) v[Akis.BILEK + q] = f(k(s.bilek, orta.bilek)) + g(0.6f)
                v[Akis.DISARI] = if (r.nextFloat() < k(s.dis, orta.dis)) 1f else 0f
                if (r.nextFloat() < 0.05f) { v[Akis.GX] = Float.NaN; v[Akis.GY] = Float.NaN; v[Akis.DISARI] = Float.NaN }
                v
            }
        }

        fun heceler(dagilmaMi: Boolean, n: Int): List<FloatArray> = satirlar(dagilmaMi, n * Hece.SATIR).chunked(Hece.SATIR).map { Hece.kur(it) }

        /** Yanıttan önceki 3 dakika. Yanıt son ana aittir: başta başka bir hâl olabilir. */
        fun yanitHeceleri(dagilmaMi: Boolean): List<FloatArray> { val son = 15 + r.nextInt(31); return (if (son < 45) heceler(r.nextFloat() < 0.3f, 45 - son) else emptyList()) + heceler(dagilmaMi, son) }
    }

    /** Bir günün yanıtları. yanlis: yanıtın gerçeğin tersi olma oranı. rastgele: yanıt davranıştan bağımsız. */
    fun gun(g: Long, tohum: Int, yanit: Int, dagilmaPay: Float, yanlis: Float = 0f, rastgele: Boolean = false, kaynak: Int = Dizi.YANIT): List<Dizi> {
        val r = Random(tohum * 104_729L + g); val gn = Gun(r)
        val l = List(yanit) { val d = r.nextFloat() < dagilmaPay; val h = gn.yanitHeceleri(d); val y = if (rastgele) r.nextFloat() < dagilmaPay else d != (r.nextFloat() < yanlis); h to y }
        val baz = Baz.kur(l.flatMap { it.first })
        return l.mapIndexed { i, (h, y) -> Dizi(g * 86_400_000L + 36_000_000L + i * 1_800_000L, g, if (y) 1f else 0f, 1f, kaynak, h.map { Hece.olcekle(it, baz, null) }) }
    }

    /** İleri eğitimin kaydı: çalışma, sonra birer dakikalık adımlarla dağılma. Davranış birkaç dakikada bir değişir. */
    fun ileri(tohum: Int, calismaDk: Int = 50, dagilmaDk: Int = 10): Akis {
        val r = Random(tohum * 15_485_863L + 5); val gn = Gun(r); val a = Akis(); var kalan = calismaDk * 300; var ilk = true
        while (kalan > 0) { val n = minOf(kalan, 300 * (2 + r.nextInt(6))); for (v in gn.satirlar(false, n)) { a.ekle(v, ilk); ilk = false }; kalan -= n }
        val b = a.n; ilk = true; kalan = dagilmaDk * 300
        while (kalan > 0) { val n = minOf(kalan, 300 * (1 + r.nextInt(3))); for (v in gn.satirlar(true, n)) { a.ekle(v, ilk); ilk = false }; kalan -= n }
        for (k in 0 until dagilmaDk) a.araliklar.add(Akis.Aralik(b + k * 300, b + (k + 1) * 300, true, Ad.ADIM, false))
        return a
    }
}

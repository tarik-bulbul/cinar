package com.tarikbulbul.cinar.cekirdek

import kotlin.math.roundToInt

/** Kullanıcının etiketlediği bir fotoğrafın ölçüleri ([Kare.kur] birimleri), çekildiği an. Görüntü içermez. */
class AgFoto(val z: Long, val dagilma: Boolean, val kare: FloatArray) {
    val gun: Long get() = z / 86_400_000L

    companion object {
        /** Model her iş ve açıda bir etiketten en çok bu kadar fotoğraf taşır. */
        const val EN_COK = 200
        private const val ADAY = 3_000

        /** Birbirine en az benzeyen fotoğraflar. Azsa hepsi, geliş sırasıyla. */
        fun sec(l: List<AgFoto>): List<AgFoto> = listOf(true, false).flatMap { d -> val g = Bellek.seyrek(l.filter { it.dagilma == d && it.kare.size == Kare.ADET }.sortedBy { it.z }, ADAY)
            if (g.size <= EN_COK) g else { val en = FloatArray(g.size) { Float.MAX_VALUE }; val c = java.util.TreeSet<Int>(); var i = g.size - 1
                while (c.size < EN_COK) { c.add(i); en[i] = -1f; for (j in g.indices) if (en[j] >= 0f) { val u = Kare.uzaklik2(g[j].kare, g[i].kare); if (u < en[j]) en[j] = u }; i = g.indices.maxByOrNull { en[it] }!! }
                c.map { g[it] } } }
    }
}

/**
 * Bir işin bir açısındaki fotoğraflardan ağın iki kanalı: her adım, dağılma ve odak fotoğraflarına ne kadar benziyor.
 *
 * Fotoğraflar çekildikleri günlere ayrı durur. Bir ağ, sınandığı günlerin fotoğraflarını da görmez: o gün çekilmiş fotoğraf, aynı
 * oturuşun yanıtını ele verirdi. Eğitimde anın kendi gününün fotoğrafları da sayılmaz, çünkü yeni bir günde öyle bir fotoğraf olmaz.
 */
class FotoKanali(l: List<AgFoto>) {
    private class Gun(val gun: Long, val bolum: Int, val izi: FotoIzi)
    private val gunler = l.groupBy { it.gun }.map { (g, q) -> Gun(g, Math.floorMod(g, AgEgitimi.BOLUM.toLong()).toInt(), FotoIzi(q.filter { it.dagilma }.map { it.kare }, q.filter { !it.dagilma }.map { it.kare })) }.filter { !it.izi.bos }
    val bos: Boolean get() = gunler.isEmpty()

    /** Bölüm bölüm benzerlikler: bölüm, etiket (dağılma, odak), adım. haric: sayılmayan günler. */
    fun olc(v: ShortArray, haric: Set<Long> = emptySet()): ByteArray { val c = ByteArray(AgEgitimi.BOLUM * 2 * Ag.T); val h = FloatArray(Hece.D) { Float.NaN }; val g = gunler.filter { it.gun !in haric }; if (g.isEmpty()) return c
        for (i in 0 until Ag.T) { for ((k, q) in KANAL) h[q] = v[i * Ag.OLCU + k].let { if (it == Ani.BOS) Float.NaN else it / 1000f }
            for (s in g) { val (d, o) = s.izi.benzerlik(h, null); val p = s.bolum * 2 * Ag.T + i; koy(c, p, d); koy(c, p + Ag.T, o) } }
        return c }
    private fun koy(c: ByteArray, p: Int, x: Float) { val y = (x * 255f).roundToInt().coerceIn(0, 255); if (y > c[p].toInt() and 255) c[p] = y.toByte() }

    companion object {
        /** Akışın ölçüsü ve hecedeki karşılığı. */
        private val KANAL = listOf(Akis.GX to Hece.GX, Akis.GY to Hece.GY, Akis.BX to Hece.BX, Akis.BY to Hece.BY, Akis.BOYUN to Hece.BOYUN, Akis.BOYUN + 1 to Hece.ONE, Akis.BOYUN + 2 to Hece.YANA, Akis.EL to Hece.EL, Akis.KAPAK to Hece.KAPAK, Akis.GOVDE to Hece.GOVDE)
        private const val SAYI = 10f

        /** p'nin b'den başlayan akış satırını hecenin birimleriyle h'ye yazar. Karşılaştırmaya yetecek ölçü yoksa false. */
        fun satir(p: FloatArray, b: Int, h: FloatArray): Boolean { var n = 0; for ((k, q) in KANAL) { h[q] = p[b + k]; if (!h[q].isNaN()) n++ }; return n >= 4 }

        /** x'in fotoğraf kanallarını doldurur. gormez: ağın görmediği bölüm, -1: hepsini görür. c null: fotoğraf yok. */
        fun doldur(x: FloatArray, c: ByteArray?, gormez: Int) { val n = Ag.T; if (c == null) { java.util.Arrays.fill(x, Ag.FOTO * n, Ag.ZENGIN * n, 0f); return }
            for (i in 0 until 2 * n) { var e = 0; for (b in 0 until AgEgitimi.BOLUM) if (b != gormez) { val y = c[b * 2 * n + i].toInt() and 255; if (y > e) e = y }; x[Ag.FOTO * n + i] = e / 255f } }

        /** Ölçünün k. kanalı u kadar kaydırılınca benzerliğin üssüne eklenen pay. */
        fun kayma(k: Int, u: Float): Float { val q = ESLEME[k]; if (q < 0) return 0f; val d = u / (Hece.VARSAYILAN_OLCEK[q] * 1.5f); return d * d / SAYI / 2f }
        private val ESLEME = IntArray(Ag.OLCU) { -1 }.also { for ((k, q) in KANAL) it[k] = q }
    }
}

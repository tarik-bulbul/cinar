package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs

/**
 * Bir kamera konumunun ölçüsü. Ekrandaki bilinen noktalara bakılırken göz, baş, gövde ve yüzün yeri ölçülür.
 * Her satır bir noktadır. Ölçülemeyen değer NaN'dır.
 */
class KonumOlcusu(val nokta: Array<FloatArray>, val egim: FloatArray?) {
    fun varMi(k: Int) = nokta.count { !it[k].isNaN() } >= EN_AZ_NOKTA
    val goz: Boolean get() = varMi(X) && varMi(Y)
    val bas: Boolean get() = varMi(BAS_X) && varMi(BAS_Y)

    /** Haritalar oturuşun kayması çıkarılmış ölçüyle tutulur. Birincil konumun ölçüsü de öyle saklanır. */
    fun hizala(kx: FloatArray, ky: FloatArray) = KonumOlcusu(Array(nokta.size) { i -> nokta[i].copyOf().also {
        it[X] -= kx[Uzay.GOZ]; it[Y] -= ky[Uzay.GOZ]; it[BAS_X] -= kx[Uzay.BAS] / Uzay.BAS_X; it[BAS_Y] -= ky[Uzay.BAS] / Uzay.BAS_Y
    } }, egim)

    fun yaz(): String = "1 " + (egim?.joinToString(" ") ?: "-") + "\n" + nokta.joinToString("\n") { it.joinToString(" ") }

    /** Ekrandaki bir noktaya bakılırken toplanan kareler. u, v: noktanın ekrandaki yeri, 0-1. */
    class Toplam(val u: Float, val v: Float) {
        private val deger = Array(ADET) { ArrayList<Float>() }
        private fun ekle(k: Int, v: Float) { if (!v.isNaN()) deger[k].add(v) }
        fun kare(b: Bakis) {
            if (b.gozVar && b.kapali < 0.5f) { ekle(X, b.x); ekle(Y, b.y); ekle(KAFA_X, b.kafaX); ekle(KAFA_Y, b.kafaY); ekle(KAPALI, b.kapali); ekle(YER_X, b.yerX); ekle(YER_Y, b.yerY); ekle(BOYUT, b.boyut) }
            b.bas?.let { ekle(BAS_X, it.sagaSola); ekle(BAS_Y, it.yukariAsagi); ekle(GOVDE, it.govde); ekle(BAS_YER_X, it.yerX); ekle(BAS_YER_Y, it.yerY); ekle(BAS_BOYUT, it.boyut) }
        }
        fun satir() = FloatArray(ADET) { k -> when { k == U -> u; k == V -> v; deger[k].size < EN_AZ_KARE -> Float.NaN; else -> deger[k].sorted()[deger[k].size / 2] } }
    }

    companion object {
        const val U = 0; const val V = 1
        const val X = 2; const val Y = 3; const val KAFA_X = 4; const val KAFA_Y = 5; const val KAPALI = 6; const val YER_X = 7; const val YER_Y = 8; const val BOYUT = 9
        const val BAS_X = 10; const val BAS_Y = 11; const val GOVDE = 12; const val BAS_YER_X = 13; const val BAS_YER_Y = 14; const val BAS_BOYUT = 15
        const val ADET = 16
        const val EN_AZ_NOKTA = 4; private const val EN_AZ_KARE = 4

        /** Ne göz ne baş yeterince görüldüyse ya da göz noktaları izlemediyse null. */
        fun kur(l: List<Toplam>, egim: FloatArray?): KonumOlcusu? {
            val o = KonumOlcusu(Array(l.size) { l[it].satir() }, egim)
            if (o.goz) {
                val n = o.nokta.filter { !it[X].isNaN() }
                fun s(k: Int) = FloatArray(n.size) { n[it][k] }
                return o.takeIf { GozAyari.ekranKenarlari(s(U), s(V), s(X), s(Y)) != null }
            }
            // Göz görünmüyor. Baş ölçü boyunca yerinde kaldıysa yeter.
            if (!o.bas) return null
            fun yay(k: Int) = o.nokta.map { it[k] }.filter { !it.isNaN() }.let { it.max() - it.min() }
            return o.takeIf { yay(BAS_X) < 60f && yay(BAS_Y) < 45f }
        }

        fun oku(m: String): KonumOlcusu? = runCatching {
            val s = m.split('\n'); if (!s[0].startsWith("1 ")) return null
            KonumOlcusu(Array(s.size - 1) { i -> s[i + 1].split(' ').map { it.toFloat() }.toFloatArray().also { require(it.size == ADET) } },
                s[0].substring(2).split(' ').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 3 }?.toFloatArray())
        }.getOrNull()
    }
}

/**
 * Bir konumun ölçülerini birincil konumun ölçülerine çevirir: y = carpan * x + kayma, her ölçü için ayrı.
 *
 * İki konumda da aynı noktalara bakıldığı için karşılıklar bellidir, arama ya da tahmin yoktur. Eğim, bakışın ekran boyunca
 * ne kadar döndüğünden çıkar: tablet uzaktaysa aynı ekran daha dar bir açıdır. Çevrilen kare, birincil konumda alınmış gibidir.
 * Haritalar, kareler, hareket modeli ve derin ağ olduğu gibi kullanılır.
 */
class Esleme private constructor(private val carpan: FloatArray, private val kayma: FloatArray, val egim: FloatArray?) {
    private fun cevir(k: Int, v: Float) = v * carpan[k] + kayma[k]
    private fun ters(k: Int, v: Float) = (v - kayma[k]) / carpan[k]

    fun uygula(b: Bakis) = tasi(b, ::cevir)
    /** Çevrilmiş kareyi ham hâline döndürür. */
    fun geri(b: Bakis) = tasi(b, ::ters)
    fun govde(g: Float) = aci(cevir(KonumOlcusu.GOVDE, g))
    fun govdeGeri(g: Float) = aci(ters(KonumOlcusu.GOVDE, g))
    private fun aci(g: Float) = if (g > 180f) g - 360f else if (g < -180f) g + 360f else g

    /** Haritanın kullandığı ölçekte tek değer. eksen 0: yatay, 1: dikey. */
    fun uygula(u: Int, eksen: Int, v: Float) = olcek(u, eksen).let { o -> cevir(ilk(u) + eksen, v / o) * o }
    fun geri(u: Int, eksen: Int, v: Float) = olcek(u, eksen).let { o -> ters(ilk(u) + eksen, v / o) * o }
    private fun ilk(u: Int) = if (u == Uzay.GOZ) KonumOlcusu.X else KonumOlcusu.BAS_X
    private fun olcek(u: Int, eksen: Int) = if (u == Uzay.GOZ) 1f else if (eksen == 0) Uzay.BAS_X else Uzay.BAS_Y

    private inline fun tasi(b: Bakis, f: (Int, Float) -> Float): Bakis {
        val g = b.gozVar
        return Bakis(
            if (g) f(KonumOlcusu.X, b.x) else b.x, if (g) f(KonumOlcusu.Y, b.y) else b.y, f(KonumOlcusu.KAFA_X, b.kafaX), f(KonumOlcusu.KAFA_Y, b.kafaY),
            if (g) f(KonumOlcusu.KAPALI, b.kapali).coerceIn(0f, 1f) else b.kapali, f(if (g) KonumOlcusu.BOYUT else KonumOlcusu.BAS_BOYUT, b.boyut),
            f(if (g) KonumOlcusu.YER_X else KonumOlcusu.BAS_YER_X, b.yerX), f(if (g) KonumOlcusu.YER_Y else KonumOlcusu.BAS_YER_Y, b.yerY), g,
            b.bas?.let { Bas(f(KonumOlcusu.BAS_X, it.sagaSola), f(KonumOlcusu.BAS_Y, it.yukariAsagi), f(KonumOlcusu.BAS_BOYUT, it.boyut), f(KonumOlcusu.BAS_YER_X, it.yerX), f(KonumOlcusu.BAS_YER_Y, it.yerY), aci(f(KonumOlcusu.GOVDE, it.govde))) },
        )
    }

    /** Fark, oturuşun olağan oynaması kadar mı. Öyleyse ayrı konum sayılmaz, günlük hizalama yeter. */
    val ayni: Boolean get() = (0..1).all { e ->
        val k = KonumOlcusu.X
        carpan[k + e] in 0.75f..1.33f && abs(cevir(k + e, ORTA[e]) - ORTA[e]) < 10f
    } && abs(kayma[KonumOlcusu.GOVDE]) < 20f && carpan[KonumOlcusu.BOYUT] in 0.7f..1.43f

    companion object {
        /** Ekrana bakışın olağan açısı. Çarpanın etkisi burada ölçülür. */
        private val ORTA = floatArrayOf(0f, -15f)
        private const val EN_AZ_CARPAN = 0.5f; private const val EN_COK_CARPAN = 2f

        /** a: birincil konumun ölçüsü, b: bu konumunki. Ortak ölçü yoksa null. */
        fun kur(a: KonumOlcusu, b: KonumOlcusu): Esleme? {
            val c = FloatArray(KonumOlcusu.ADET) { 1f }; val k = FloatArray(KonumOlcusu.ADET)
            // Aynı noktaya bakılan satırlar eşlenir.
            fun ciftler(n: Int) = b.nokta.flatMap { q -> a.nokta.filter { abs(it[0] - q[0]) < 0.04f && abs(it[1] - q[1]) < 0.04f }.map { p -> p to q } }.filter { (p, q) -> !p[n].isNaN() && !q[n].isNaN() }
            fun ort(l: List<Float>) = l.sum() / l.size
            fun orta(l: List<Float>) = l.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
            fun yeter(n: Int) = ciftler(n).size >= KonumOlcusu.EN_AZ_NOKTA
            val goz = yeter(KonumOlcusu.X); val bas = yeter(KonumOlcusu.BAS_X)
            if (!goz && !bas) return null

            /** Ekran boyunca dönüş, [eğim, eğimin belirsizliği]. */
            fun egim(l: List<FloatArray>, n: Int, eksen: Int): FloatArray {
                val mu = ort(l.map { it[eksen] }); val mx = ort(l.map { it[n] })
                val q = l.sumOf { ((it[eksen] - mu) * (it[eksen] - mu)).toDouble() }.toFloat()
                val e = l.sumOf { ((it[eksen] - mu) * (it[n] - mx)).toDouble() }.toFloat() / q
                val h = l.sumOf { val f = it[n] - mx - e * (it[eksen] - mu); (f * f).toDouble() }.toFloat() / (l.size - 2)
                return floatArrayOf(e, h / q)
            }
            // Göz görünmüyorsa aynı hesap başın dönüşüyle yapılır. Baş noktaları izlemediyse çarpan 1 kalır.
            for (e in 0..1) {
                val n = (if (goz) KonumOlcusu.X else KonumOlcusu.BAS_X) + e; val l = ciftler(n)
                val p = egim(l.map { it.first }, n, e); val q = egim(l.map { it.second }, n, e)
                if (q[0] >= 0f || p[0] >= 0f) { if (goz) return null; continue }
                // Ölçüm gürültülüyse çarpan 1'e çekilir. Yanlış çarpan, uçlarda yanlış kaymadan çok zarar verir.
                val guven = (p[0] * p[0] + q[0] * q[0]).let { s -> s / (s + (if (goz) 6f else 40f) * (p[1] + q[1])) }
                val r = (1f + (p[0] / q[0] - 1f) * guven).coerceIn(EN_AZ_CARPAN, EN_COK_CARPAN)
                // Baş ile göz aynı sahneye döner, ölçekleri birdir.
                for (m in intArrayOf(KonumOlcusu.X + e, KonumOlcusu.KAFA_X + e, KonumOlcusu.BAS_X + e)) c[m] = r
            }
            for (n in KonumOlcusu.X until KonumOlcusu.ADET) {
                val l = ciftler(n); if (l.size < 3) continue
                if (n == KonumOlcusu.BOYUT || n == KonumOlcusu.BAS_BOYUT) { c[n] = (orta(l.map { it.first[n] }) / orta(l.map { it.second[n] }).coerceAtLeast(1e-4f)).coerceIn(0.3f, 3.3f); continue }
                k[n] = if (n <= KonumOlcusu.KAFA_Y || n == KonumOlcusu.BAS_X || n == KonumOlcusu.BAS_Y) ort(l.map { it.first[n] - c[n] * it.second[n] })
                else if (n == KonumOlcusu.GOVDE) orta(l.map { (p, q) -> (p[n] - q[n]).let { if (it > 180f) it - 360f else if (it < -180f) it + 360f else it } })
                else orta(l.map { it.first[n] - it.second[n] })
            }
            k[KonumOlcusu.KAPALI] = k[KonumOlcusu.KAPALI].coerceIn(-0.15f, 0.15f)
            // Konumların birinde uzaylardan biri görülmediyse, ölçülenin kayması ona da uygulanır.
            for (e in 0..1) if (!goz) { k[KonumOlcusu.X + e] = k[KonumOlcusu.BAS_X + e]; k[KonumOlcusu.KAFA_X + e] = k[KonumOlcusu.BAS_X + e] } else if (!bas) k[KonumOlcusu.BAS_X + e] = k[KonumOlcusu.X + e]
            if (!goz) for ((g, y) in listOf(KonumOlcusu.YER_X to KonumOlcusu.BAS_YER_X, KonumOlcusu.YER_Y to KonumOlcusu.BAS_YER_Y)) k[g] = k[y]
            if (!goz) c[KonumOlcusu.BOYUT] = c[KonumOlcusu.BAS_BOYUT]
            if (!bas) { k[KonumOlcusu.BAS_YER_X] = k[KonumOlcusu.YER_X]; k[KonumOlcusu.BAS_YER_Y] = k[KonumOlcusu.YER_Y]; c[KonumOlcusu.BAS_BOYUT] = c[KonumOlcusu.BOYUT] }
            return Esleme(c, k, b.egim)
        }
    }
}

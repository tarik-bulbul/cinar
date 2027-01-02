package com.tarikbulbul.cinar.cekirdek

import kotlin.math.exp
import libsvm.svm
import libsvm.svm_model
import libsvm.svm_node
import libsvm.svm_parameter
import libsvm.svm_problem

/**
 * Bir karenin çalışma mı dağılma mı olduğunu örneklerden öğrenen model. Destek vektör makinesi, LIBSVM ile eğitilir.
 *
 * Örnekler: kalıcı eğitimdeki çalışma kareleri, bilerek gösterilen dağılmalar, fotoğraf etiketleri ve yanıtlar.
 * Çekirdek işlevi iki karenin bütün ölçülerine birlikte bakar. Bu yüzden sonuç, yalnızca şimdiki duruma benzeyen
 * örneklerden çıkar. Hiçbir örneğe benzemeyen karede model susar, bakış haritası karar verir.
 *
 * Ayarları elle verilmez. Örnekler bölümlere ayrılır, her bölüm sırayla saklanır ve model onu görmeden sınanır.
 * Görmediği çalışmayı haritadan daha kötü tanıyan model kullanılmaz. Tek bir yanlış etiket bu yüzden eğitimi bozamaz.
 */
class KareModeli internal constructor(
    private val yargic: Yargic,
    /** Sınamada doğru bilinen payları, yüzde. dagilma: dağılma örneği yoksa -1. */
    val calisma: Int, val dagilma: Int,
) {
    /** Öğrenilmiş kural. -1 ile 1 arası; hiçbir örneğe benzemeyen karede 0. */
    internal fun interface Yargic { fun puan(z: FloatArray): Float }

    /** Örneklerin nasıl öğrenildiği. KOPYA: 4.8'deki gibi, ağırlığı kadar yinelenerek. AGIRLIK: aynı makine, her örnek bir kez. FOTO: [FotoModeli]. */
    enum class Yol { KOPYA, AGIRLIK, FOTO }

    /** agirlik: dağılma örneklerinin çalışmaya göre ağırlığı. */
    class Ayar(val gama: Double, val c: Double, val agirlik: Double, val yol: Yol = Yol.KOPYA) {
        fun yaz() = "$gama $c $agirlik" + when (yol) { Yol.KOPYA -> ""; Yol.AGIRLIK -> " a"; Yol.FOTO -> " f" }
        companion object { fun oku(m: String): Ayar? { val p = m.split(' '); return p.mapNotNull { it.toDoubleOrNull() }.takeIf { it.size == 3 }?.let { Ayar(it[0], it[1], it[2], when (p.getOrNull(3)) { "a" -> Yol.AGIRLIK; "f" -> Yol.FOTO; else -> Yol.KOPYA }) } } }
    }

    /** disarida: bakış haritasının bu kare için söylediği. grup: birlikte görülen kareler, sınamada birlikte saklanır. */
    class Ornek(val z: FloatArray, val kotu: Boolean, val agirlik: Int, val grup: Int, val disarida: Boolean)

    class Sonuc(val model: KareModeli?, val ayar: Ayar?)

    /** 1: dağılma, -1: çalışma, 0: bilmiyor. */
    fun hukum(z: FloatArray): Int = puan(z).let { if (it > PAY) 1 else if (it < -PAY) -1 else 0 }

    /** -1 ile 1 arası. Artı: dağılma, eksi: çalışma. Benzer örnek yoksa 0. */
    fun puan(z: FloatArray): Float = yargic.puan(z)

    private class Makine(private val makine: svm_model, private val isaret: Int, private val doldur: FloatArray, private val ayar: Ayar, private val hepsi: List<FloatArray>) : Yargic {
        override fun puan(z: FloatArray): Float {
            val q = doldurulmus(z, doldur)
            var en = Float.MAX_VALUE
            for (v in hepsi) { val d = Kare.uzaklik2(v, q); if (d < en) en = d }
            if (exp(-ayar.gama * en) < TANIDIK) return 0f
            val d = DoubleArray(1)
            svm.svm_predict_values(makine, dugumler(q), d)
            return (d[0] * isaret).toFloat().coerceIn(-1f, 1f)
        }
    }

    companion object {
        /** Haritanın dışını temsil eden yapay kareler. Sınamaya girmezler. */
        const val ARKA = -1
        /** Gereken en az çalışma karesi. */
        const val EN_AZ = 8
        /** En yakın örneğe bundan az benzeyen kare tanınmıyor sayılır. */
        internal const val TANIDIK = 0.35
        const val PAY = 0.1f
        internal const val BOLUM = 5
        /** Görülmemiş çalışma karelerinde, haritaya göre kabul edilen en çok ek yanlış. */
        internal const val EK_YANLIS = 0.015f
        /** Bundan çok satırda örnekler yinelenmez, ağırlıklarıyla girer. */
        const val KOPYA_SINIR = 600
        private val GAMA = doubleArrayOf(0.12, 0.25, 0.5)
        private val C = doubleArrayOf(1.0, 10.0)
        private val AGIRLIK = doubleArrayOf(1.0, 3.0, 8.0)

        init { svm.svm_set_print_string_function { } }

        private fun doldurulmus(z: FloatArray, d: FloatArray) = FloatArray(z.size) { if (z[it].isNaN()) d[it] else z[it] }
        private fun dugumler(z: FloatArray) = Array(z.size) { i -> svm_node().apply { index = i + 1; value = z[i].toDouble() } }

        private fun kur(l: List<Ornek>, a: Ayar, doldur: FloatArray, dugum: Map<Ornek, Array<svm_node>>, calisma: Int = 0, dagilma: Int = -1): KareModeli? {
            if (l.all { it.kotu } || l.none { it.kotu }) return null
            val cok = if (a.yol == Yol.AGIRLIK) l else l.flatMap { o -> List(o.agirlik) { o } }
            val p = svm_problem().apply { this.l = cok.size; x = Array(cok.size) { dugum[cok[it]]!! }; y = DoubleArray(cok.size) { if (cok[it].kotu) 1.0 else -1.0 }
                if (a.yol == Yol.AGIRLIK) W = DoubleArray(cok.size) { cok[it].agirlik.toDouble() } }
            val s = svm_parameter().apply {
                svm_type = svm_parameter.C_SVC; kernel_type = svm_parameter.RBF
                gamma = a.gama; C = a.c; cache_size = 16.0; eps = 0.01; shrinking = 1; probability = 0
                nr_weight = 2; weight_label = intArrayOf(1, -1); weight = doubleArrayOf(a.agirlik, 1.0)
            }
            val m = svm.svm_train(p, s)
            return KareModeli(Makine(m, m.label[0], doldur, a, l.map { doldurulmus(it.z, doldur) }), calisma, dagilma)
        }

        /**
         * onceki: daha önce bu eğitim için seçilmiş ayar. Verilirse yeniden aranmaz, yalnız makine kurulur.
         * Model null dönerse kararı harita verir.
         */
        fun egit(l: List<Ornek>, onceki: Ayar? = null): Sonuc {
            if (l.count { !it.kotu } < EN_AZ) return Sonuc(null, null)
            // Ölçülemeyen değerin yerine o ölçünün ortancası konur.
            val doldur = FloatArray(Kare.ADET) { i -> l.map { it.z[i] }.filter { !it.isNaN() }.sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] } }
            val dugum = java.util.IdentityHashMap<Ornek, Array<svm_node>>().also { h -> for (o in l) h[o] = dugumler(doldurulmus(o.z, doldur)) }
            val iyi = l.filter { !it.kotu }; val kotu = l.filter { it.kotu && it.grup != ARKA }
            // Aynı beş dakikanın kareleri birbirine benzer. Bölümler bu yüzden kare kare değil, grup grup ayrılır.
            val sira = HashMap<Int, Int>()
            for (k in listOf(iyi, kotu)) for ((n, g) in k.map { it.grup }.distinct().withIndex()) sira.getOrPut(g) { n % BOLUM }
            sira[ARKA] = -1
            val bolumler = (0 until BOLUM).mapNotNull { b -> l.partition { sira[it.grup] == b }.takeIf { it.first.isNotEmpty() && it.second.any { o -> !o.kotu } } }
            // Haritanın kendi yanlışı: dışarıda saydığı çalışma karelerinin payı.
            val yol = if (l.sumOf { it.agirlik } <= KOPYA_SINIR) Yol.KOPYA else Yol.AGIRLIK
            val taban = iyi.sumOf { if (it.disarida) it.agirlik else 0 }.toFloat() / iyi.sumOf { it.agirlik }
            val adaylar = if (onceki != null) listOf(onceki) else GAMA.flatMap { g -> C.flatMap { c -> AGIRLIK.map { w -> Ayar(g, c, w, yol) } } }
            var en: Ayar? = null; var enPuan = Float.MAX_VALUE; var ca = 0; var da = 0
            for (a in adaylar) {
                var yanlis = 0f; var kacan = 0f; var nIyi = 0f; var nKotu = 0f
                for ((sinama, ogrenme) in bolumler) {
                    val m = kur(ogrenme, a, doldur, dugum) ?: continue
                    for (o in sinama) {
                        val h = m.hukum(o.z); val dis = if (h == 0) o.disarida else h > 0
                        if (o.kotu) { nKotu += o.agirlik; if (!dis) kacan += o.agirlik } else { nIyi += o.agirlik; if (dis) yanlis += o.agirlik }
                    }
                }
                val y = if (nIyi > 0) yanlis / nIyi else 0f; val k = if (nKotu > 0) kacan / nKotu else 0f
                if (y > taban + EK_YANLIS) continue
                val m = kur(l, a, doldur, dugum)!!
                // Etiketlerin kendisi de öğrenilmiş olmalı. Çalışmayla karışan etiket burada kaybeder.
                val ogrenilmeyen = kotu.sumOf { if (m.hukum(it.z) > 0 || m.hukum(it.z) == 0 && it.disarida) 0 else it.agirlik }.toFloat() / kotu.sumOf { it.agirlik }.coerceAtLeast(1)
                val unutulan = iyi.sumOf { val h = m.hukum(it.z); if (h < 0 || h == 0 && !it.disarida) 0 else it.agirlik }.toFloat() / iyi.sumOf { it.agirlik }
                if (unutulan > taban + EK_YANLIS) continue
                val puan = y * 3 + unutulan * 3 + k + ogrenilmeyen
                if (puan < enPuan - 0.002f) { enPuan = puan; en = a; ca = 100 - (y * 100).toInt(); da = if (kotu.isEmpty()) -1 else 100 - ((k + ogrenilmeyen) * 50).toInt() }
            }
            if (en == null) return Sonuc(null, null)
            return Sonuc(kur(l, en, doldur, dugum, ca, da), en)
        }
    }
}

package com.tarikbulbul.cinar.cekirdek

import kotlin.math.exp
import kotlin.math.ln

/** Kullanıcının bir yanıtı. y: 1 = dalgındı, 0 = odaktaydı. */
class Yanit(val z: Long, val f: FloatArray, val y: Float, val agirlik: Float, val isi: Int = 0, val yer: Int = 0)

/**
 * Bilinçli eğitim. Kullanıcı bir senaryoyu seçip oynar, belirtiler etiketiyle kalıcı saklanır.
 * dalgin: senaryonun etiketi.
 */
enum class Senaryo(val dalgin: Boolean) { CALISMA(false), DUSUNME(false), NOT_ALMA(false), TELEFON(true), ETRAF(true), DALMA(true), YORGUNLUK(true) }

/** Tek bir eğitim kaydı. yer: kamera açısı. */
class Egitim(val z: Long, val senaryo: Senaryo, val isi: Int, val yer: Int, val ornekler: List<FloatArray>)

/**
 * Belirtileri tek olasılığa çeviren model.
 *
 * Başlangıç ağırlıkları araştırmalardaki mantıktan gelir. Kullanıcının her yanıtından sonra
 * ağırlıklar bütün yanıtlarla yeniden hesaplanır (başlangıca bağlı lojistik regresyon).
 * Öncelik sırası: bu oturumun ilk dakikaları, sonra günlük yanıtlar ve bilinçli eğitim, en son eski oturumlar.
 * Ağırlıklar eksiye inmez: Dalgınlık belirtisi artınca puan hiçbir zaman yükselmez.
 */
class OdakModeli {
    val agirlik = ONCUL.copyOf()
    var sapma = ONCUL_SAPMA
        private set
    var yanitSayisi = 0
        private set

    /** Dalgınlık lehine log-olasılık oranı. */
    fun puan(f: FloatArray): Float {
        var t = sapma
        for (i in f.indices) t += agirlik[i] * f[i]
        return t
    }

    /** Puanı en çok yükselten belirti. */
    fun neden(f: FloatArray): Int = f.indices.maxByOrNull { agirlik[it] * f[it] } ?: 0

    private class Ornek(val f: FloatArray, val y: Float, val w: Float)

    /**
     * isi, yer: şimdiki iş türü ve kamera açısı. Başka iş ve açıdan gelen örnekler daha az sayılır.
     * oturum: bu oturumun öğrenme süresindeki odaklı hâlin belirtileri. Payı hepsinden büyüktür.
     * Yalnızca bu kamera açısında verilen yanıtlar ve kayıtlar kullanılır. Başka açının verisi karışmaz.
     * kotu: kullanıcının bu durumda gösterdiği dağılmalar.
     * kalici: kalıcı eğitimdeki farklı çalışma örnekleri. Kaç tane olurlarsa olsunlar toplam payları sabittir.
     */
    fun ogren(yanitlar: List<Yanit>, simdi: Long, isi: Int = 0, yer: Int = 0, egitimler: List<Egitim> = emptyList(), oturum: List<FloatArray> = emptyList(), kalici: List<FloatArray> = emptyList(), kotu: List<FloatArray> = emptyList()) {
        yanitSayisi = yanitlar.size
        val l = ArrayList<Ornek>()
        // Günlük yanıtların etkisi 60 günde yarıya iner.
        fun esk(z: Long) = exp(-(simdi - z).coerceAtLeast(0) / YARI_OMUR * 0.6931f)
        fun yakin(i: Int) = if (isi == 0 || i == 0 || i == isi) 1f else 0.5f
        fun acida(y: Int) = if (yer == 0 || y == yer) 1f else if (y == 0) 0.5f else 0f
        val yanitlar = yanitlar.filter { acida(it.yer) > 0f }; val egitimler = egitimler.filter { acida(it.yer) > 0f }
        for (y in yanitlar) if (y.agirlik >= 0.3f) l.add(Ornek(y.f, y.y, y.agirlik * esk(y.z) * yakin(y.isi) * acida(y.yer) * (if (gorunmez(y.f, y.y)) 0.4f else 1f)))
        // Eski oturumların öğrenme örnekleri yalnızca zayıf bir hatırlatmadır.
        ekle(l, yanitlar.filter { it.agirlik < 0.3f }.map { Ornek(it.f, 0f, it.agirlik * esk(it.z) * yakin(it.isi)) }, ESKI_SINIR)
        // Bilinçli eğitim eskimez. Her kaydın payı eşittir.
        for (dalgin in listOf(false, true)) ekle(l, egitimler.filter { it.senaryo.dalgin == dalgin && it.ornekler.isNotEmpty() }.flatMap { e ->
            val w = KAYIT_PAYI / e.ornekler.size * yakin(e.isi) * acida(e.yer)
            e.ornekler.map { f -> Ornek(f, if (dalgin) 1f else 0f, w) }
        }, if (dalgin) EGITIM_DALGIN else EGITIM_ODAK)
        if (kalici.isNotEmpty()) l.addAll(kalici.map { Ornek(it, 0f, KALICI_PAYI / kalici.size) })
        if (oturum.isNotEmpty()) l.addAll(oturum.map { Ornek(it, 0f, OTURUM_PAYI / oturum.size) })
        if (kotu.isNotEmpty()) l.addAll(kotu.map { Ornek(it, 1f, KOTU_PAYI / kotu.size) })
        // Yalnız doğru örnekle beslenen model her şeyi doğruya benzetir. Belli başlı dağılmalar hep karşı tarafta durur.
        if (l.any { it.y < 0.5f }) l.addAll(TEMSILI.map { Ornek(it, 1f, TEMSILI_PAYI / TEMSILI.size) })
        uydur(l, l.filter { it.y > 0.5f }.sumOf { it.w.toDouble() } > TEMSILI_PAYI + 0.5f)
    }

    /** Toplam ağırlığı sınıra indirip ekler. */
    private fun ekle(l: MutableList<Ornek>, yeni: List<Ornek>, sinir: Float) {
        val t = yeni.sumOf { it.w.toDouble() }.toFloat()
        val k = if (t > sinir) sinir / t else 1f
        yeni.forEach { l.add(Ornek(it.f, it.y, it.w * k)) }
    }

    /** olumsuzVar: gerçek dağılma örneği var mı. Yoksa belirtiler başlangıç gücünün %70'inin altına inemez. */
    private fun uydur(l: List<Ornek>, olumsuzVar: Boolean) {
        ONCUL.copyInto(agirlik)
        sapma = ONCUL_SAPMA
        if (l.isEmpty()) return
        val g = FloatArray(agirlik.size)
        val adim = 0.4f / (1f + l.sumOf { it.w.toDouble() }.toFloat())
        repeat(400) {
            g.fill(0f)
            var gb = 0f
            for (o in l) {
                val hata = (sigmoid(puan(o.f)) - o.y) * o.w
                for (i in g.indices) g[i] += hata * o.f[i]
                // Belirtisi olmayan dalgınlık genel eşiği düşürmez, yoksa herkesin odağı şüpheli olur.
                if (!gorunmez(o.f, o.y)) gb += hata
            }
            for (i in g.indices) {
                g[i] += BAGLILIK * (agirlik[i] - ONCUL[i])
                agirlik[i] = (agirlik[i] - adim * g[i]).coerceIn(ONCUL[i] * (if (olumsuzVar) 0.3f else 0.7f), 6f)
            }
            sapma = (sapma - adim * (gb + SAPMA_BAGLILIK * (sapma - ONCUL_SAPMA))).coerceIn(-6f, -1f)
        }
    }

    private fun gorunmez(f: FloatArray, y: Float) = y > 0.5f && f.max() < 0.5f

    companion object {
        /**
         * Eğitimin sınanması: her kayıt sırayla dışarıda bırakılır, model onu görmeden tahmin eder.
         * Sonuç, senaryo başına doğru tanıma yüzdesidir. Veri azsa boş.
         */
        fun sina(egitimler: List<Egitim>, yanitlar: List<Yanit>, simdi: Long): Map<Senaryo, Int> {
            val l = egitimler.filter { it.ornekler.isNotEmpty() }
            if (l.count { !it.senaryo.dalgin } < 1 || l.count { it.senaryo.dalgin } < 1 || l.size < 3) return emptyMap()
            val dogru = IntArray(Senaryo.entries.size); val top = IntArray(Senaryo.entries.size)
            for (e in l.takeLast(24)) {
                val m = OdakModeli()
                // Oturumun ilk dakikaları yerine öteki çalışma kayıtları konur. Gerçek ölçümdeki ağırlık böyle taklit edilir.
                val obur = l.filter { it !== e }
                m.ogren(yanitlar, simdi, e.isi, e.yer, obur, obur.filter { it.senaryo == Senaryo.CALISMA && it.yer == e.yer }.flatMap { it.ornekler })
                val k = e.senaryo.ordinal
                // Tek örneğe değil, 15 saniyelik ortalamaya bakılır.
                val ort = e.ornekler.map { m.puan(it) }.windowed(3, 1, true) { it.average() }
                for (q in ort) { top[k]++; if ((q > 0.0) == e.senaryo.dalgin) dogru[k]++ }
            }
            return Senaryo.entries.filter { top[it.ordinal] > 0 }.associateWith { dogru[it.ordinal] * 100 / top[it.ordinal] }
        }

        // Sıra: alan dışı, dikkat tamponu, geçiş sıklığı, dağılma, baş hareketi,
        //       göz kapanması, kırpma, telefon, yüzün dönmesi, gözün donması, oyalayan uygulama
        const val ADET = 11
        val ONCUL = floatArrayOf(2.2f, 1.4f, 1.2f, 0.6f, 0.5f, 1.6f, 0.4f, 2.5f, 2.0f, 0.3f, 2.0f)
        const val ONCUL_SAPMA = -2.2f
        private const val BAGLILIK = 0.6f
        /** Yalnız "odaktaydı" örnekleri varken genel eşik kaymasın. Yoksa her oturum biraz daha hoşgörülü olurdu. */
        private const val SAPMA_BAGLILIK = 2.5f
        private const val KALICI_PAYI = 4f
        private const val KOTU_PAYI = 5f
        private const val TEMSILI_PAYI = 2f
        /** Temsili dağılmalar: uzun süre başka yere bakış, elde telefon, gözün sürekli gezmesi, kapanan göz, dönmüş yüz. */
        private val TEMSILI = listOf(
            floatArrayOf(2f, 2f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), floatArrayOf(0.5f, 0.5f, 0f, 0f, 0f, 0f, 0f, 1.6f, 0f, 0f, 0f), floatArrayOf(0.7f, 1f, 2f, 1f, 0.5f, 0f, 0f, 0f, 0f, 0f, 0f),
            floatArrayOf(0f, 0f, 0f, 0f, 0f, 2f, 1f, 0f, 0f, 0f, 0f), floatArrayOf(0f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 2f, 0f, 0f),
        )
        private const val OTURUM_PAYI = 8f
        private const val EGITIM_ODAK = 4f
        private const val EGITIM_DALGIN = 6f
        private const val KAYIT_PAYI = 1.5f
        private const val ESKI_SINIR = 2f
        private const val YARI_OMUR = 60f * 86_400_000f

        fun sigmoid(x: Float) = 1f / (1f + exp(-x.coerceIn(-30f, 30f)))
        fun logit(p: Float): Float { val q = p.coerceIn(1e-4f, 1 - 1e-4f); return ln(q / (1 - q)) }
    }
}

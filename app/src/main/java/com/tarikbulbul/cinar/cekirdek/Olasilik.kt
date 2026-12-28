package com.tarikbulbul.cinar.cekirdek

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Vücudun duruşu: omuzların eğimi, boynun yüksekliği, başın öne ya da yana kayması, elin yüze yakınlığı.
 * Ölçüler omuz genişliğine göredir ve tabletin eğiminden arındırılır. Kişinin uzaklığı ve kameranın yeri az etkiler.
 */
object VucutHesabi {
    const val ADET = 6
    /** Her ölçünün birimi. Bu kadar fark, belirgin bir duruş farkıdır. */
    private val BIRIM = floatArrayOf(9f, 0.13f, 0.17f, 11f, 0.13f, 0.35f)

    /**
     * dunya: 33 noktanın metre cinsinden konumu (x sağa, y aşağı, z kameradan uzağa). kameraYukari: kameranın ufka göre açısı.
     * İki bilek de görünmüyorsa elin uzaklığı NaN'dır: yüze dayanan elin bileği çoğu kez kadraj dışındadır, "uzakta" demek yanlış olur.
     */
    fun hesapla(dunya: FloatArray, gorunur: FloatArray, kameraYukari: Float): FloatArray? {
        if (dunya.size < 99 || gorunur.size < 33 || gorunur[11] < 0.5f || gorunur[12] < 0.5f || maxOf(gorunur[7], gorunur[8]) < 0.4f) return null
        fun p(i: Int) = floatArrayOf(dunya[i * 3], dunya[i * 3 + 1], dunya[i * 3 + 2])
        fun fark(a: FloatArray, b: FloatArray) = floatArrayOf(a[0] - b[0], a[1] - b[1], a[2] - b[2])
        fun orta(a: FloatArray, b: FloatArray) = floatArrayOf((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2)
        fun ic(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        fun boy(a: FloatArray) = sqrt(ic(a, a))
        val f = kameraYukari / DERECE
        val yukari = floatArrayOf(0f, -cos(f), sin(f))
        val omuz = fark(p(11), p(12)); val en = boy(omuz)
        if (en < 0.08f) return null
        val yan = floatArrayOf(omuz[0] / en, omuz[1] / en, omuz[2] / en)
        // Öne: omuz çizgisine ve düşeye dik, yüzün baktığı yön.
        val on = floatArrayOf(yukari[1] * yan[2] - yukari[2] * yan[1], yukari[2] * yan[0] - yukari[0] * yan[2], yukari[0] * yan[1] - yukari[1] * yan[0])
        val onBoy = boy(on); if (onBoy < 0.2f) return null
        val gogus = orta(p(11), p(12)); val kulak = orta(p(7), p(8)); val agiz = orta(p(9), p(10))
        val isaret = if (ic(on, fark(p(0), kulak)) >= 0) 1f else -1f
        val boyun = fark(kulak, gogus)
        val kulakCizgi = fark(p(7), p(8)); val kb = boy(kulakCizgi).coerceAtLeast(1e-4f)
        val omuzEgim = asin((ic(omuz, yukari) / en).coerceIn(-1f, 1f)) * DERECE
        val el = listOf(15, 16).filter { gorunur[it] > 0.6f }.minOfOrNull { (boy(fark(p(it), agiz)) / en).coerceIn(0.3f, EN_UZAK) } ?: Float.NaN
        val o = floatArrayOf(
            omuzEgim, ic(boyun, yukari) / en, ic(boyun, on) / onBoy * isaret / en,
            asin((ic(kulakCizgi, yukari) / kb).coerceIn(-1f, 1f)) * DERECE - omuzEgim, ic(boyun, yan) / en, el,
        )
        return FloatArray(ADET) { (o[it] / BIRIM[it]).coerceIn(-12f, 12f) }.takeIf { v -> (0 until EL).none { v[it].isNaN() } }
    }

    /**
     * Eklemler: sağ ve sol bileğin omuzların ortasına göre yana ve aşağı uzaklığı, omuz genişliği cinsinden.
     * Görünmeyen eklem NaN'dır. Kare modelinde kullanılır.
     */
    fun eklemler(dunya: FloatArray, gorunur: FloatArray): FloatArray? {
        if (dunya.size < 99 || gorunur.size < 33 || gorunur[11] < 0.5f || gorunur[12] < 0.5f) return null
        fun p(i: Int, k: Int) = dunya[i * 3 + k]
        val en = sqrt((0..2).sumOf { ((p(11, it) - p(12, it)) * (p(11, it) - p(12, it))).toDouble() }).toFloat(); if (en < 0.08f) return null
        return FloatArray(EKLEM) { n -> val i = if (n < 2) 15 else 16; val k = n % 2; if (gorunur[i] < 0.6f) Float.NaN else ((p(i, k) - (p(11, k) + p(12, k)) / 2) / en).coerceIn(-4f, 4f) }
    }
    const val EKLEM = 4
    const val EL = 5

    /** Duruş sayacı ile kare modeli görünmeyen eli ayrı bir değerle tanır. Kayıtlı duruşlar ve kareler böyle ölçüldü, değişmez. */
    fun elUzak(v: Float) = if (v.isNaN()) UZAK / BIRIM[EL] else v

    /**
     * Akışın eski kayıtlarında görünmeyen el [UZAK] diye yazılıydı. Görünen el en çok [EN_UZAK] yazılır, bu değere hiç gelmez.
     * x: akış dosyasındaki sayı, binde bir.
     */
    fun eskiYok(kanal: Int, x: Short) = kanal == Akis.EL && x == ESKI_YOK

    fun uzaklik(a: FloatArray, b: FloatArray): Float { var t = 0f; for (i in a.indices) t += (a[i] - b[i]) * (a[i] - b[i]); return sqrt(t / a.size) }

    private const val DERECE = 57.29578f
    private const val UZAK = 1.3f; private const val EN_UZAK = 1.29f
    private val ESKI_YOK = (UZAK / BIRIM[EL] / 3f * 1000).roundToInt().toShort()
}

/**
 * Duruş olasılığı. Eğitimden ve oturumun ilk dakikalarından bağımsız, sürekli işleyen küçük bir sayaçtır.
 * Dakikada bir, o dakikanın en tipik duruşu bilinen duruşlardan birine yazılır. Ortalama alınmaz: her duruş gerçekten
 * görülmüş bir andır. Yirmi saat dolmadan değerlendirmeye karışmaz, sonra da payı küçüktür.
 */
class Olasilik {
    class Durus(val v: FloatArray, var dk: Int, var oturum: Int, var sonOturum: Long, var olumlu: Int, var olumsuz: Int, var son: Long)

    val duruslar = ArrayList<Durus>()
    /** Odakla geçen toplam süre, dakika. */
    var toplam = 0
        private set
    var simdiki: Durus? = null
        private set
    /** Şimdiki duruşta aralıksız geçen süre, dakika. */
    var simdikiDk = 0
        private set
    private val ornekler = ArrayList<FloatArray>(); private var sayac = 0; private var sorulan = 0L

    val hazir: Boolean get() = toplam >= GEREKEN && duruslar.count { it.dk >= 10 && it.oturum >= 2 } >= 3

    /** Yaklaşık saniyede bir, vücut noktaları görüldükçe. */
    fun gor(v: FloatArray) { if (ornekler.size < 60) ornekler.add(v) }

    /** Her saniye. odakta değilse süre sayılmaz. Nadir bir duruşta uzun kalındıysa true. */
    fun saniye(t: Long, oturum: Long, odakta: Boolean): Boolean {
        if (++sayac < 60) return false
        sayac = 0
        val l = ornekler.filterIndexed { i, _ -> i % 3 == 0 }; ornekler.clear()
        if (l.size < 5) { simdiki = null; simdikiDk = 0; return false }
        // Dakikanın en tipik anı: ötekilere toplam uzaklığı en az olan gerçek ölçüm.
        val v = l.minByOrNull { a -> l.sumOf { VucutHesabi.uzaklik(a, it).toDouble() } }!!
        val e = duruslar.map { it to VucutHesabi.uzaklik(it.v, v) }.filter { it.second < AYNI }.minByOrNull { it.second }?.first
            ?: Durus(v, 0, 0, 0, 0, 0, t).also { duruslar.add(it); if (duruslar.size > EN_COK) duruslar.remove(duruslar.dropLast(1).minByOrNull { d -> d.dk + 60 * d.olumlu }!!) }
        simdikiDk = if (e === simdiki) simdikiDk + 1 else 1
        simdiki = e; e.son = t
        if (odakta) { toplam++; e.dk++; if (oturum - e.sonOturum > 2 * 3_600_000L) { e.oturum++; e.sonOturum = oturum } }
        if (!hazir || simdikiDk < SORU_DK || !nadir(e) || t - sorulan < 3_600_000L) return false
        sorulan = t
        return true
    }

    /** Bu duruş kadar ya da daha seyrek görülen duruşların toplam payı. Küçükse duruş nadirdir. */
    fun pay(d: Durus): Float = if (toplam == 0) 1f else duruslar.filter { it.dk <= d.dk }.sumOf { it.dk }.toFloat() / toplam

    /** İki kez "odaktaydım" denen duruş artık olağandır. */
    private fun nadir(d: Durus) = d.olumlu - d.olumsuz < 2 && pay(d) < NADIR

    /** Dalgınlık puanına küçük katkı. */
    fun katki(): Float {
        val d = simdiki ?: return 0f
        if (!hazir || simdikiDk < 3) return 0f
        if (d.olumsuz - d.olumlu >= 2) return EN_COK_KATKI
        if (!nadir(d)) return 0f
        return if (d.olumlu > d.olumsuz) EN_COK_KATKI / 2 else EN_COK_KATKI
    }

    /** Kullanıcı bir soruyu yanıtladı. */
    fun yanit(odakta: Boolean) { simdiki?.let { if (odakta) it.olumlu = min(it.olumlu + 1, 9) else it.olumsuz = min(it.olumsuz + 1, 9) } }

    /** Kişi masadan kalktı ya da ölçüm durdu. */
    fun ara() { simdiki = null; simdikiDk = 0; ornekler.clear(); sayac = 0 }

    fun sil() { duruslar.clear(); toplam = 0; ara() }

    fun yaz(): String = "$toplam" + duruslar.joinToString("") { d -> "|${d.dk} ${d.oturum} ${d.sonOturum} ${d.olumlu} ${d.olumsuz} ${d.son} " + d.v.joinToString(" ") { ((it * 100).roundToInt() / 100f).toString() } }

    fun oku(m: String) {
        sil()
        val p = m.split('|'); toplam = p[0].toIntOrNull() ?: return
        for (i in 1 until p.size) {
            val s = p[i].split(' '); if (s.size != 6 + VucutHesabi.ADET) continue
            val v = s.drop(6).mapNotNull { it.toFloatOrNull() }; if (v.size != VucutHesabi.ADET) continue
            duruslar.add(Durus(v.toFloatArray(), s[0].toIntOrNull() ?: continue, s[1].toIntOrNull() ?: 0, s[2].toLongOrNull() ?: 0, s[3].toIntOrNull() ?: 0, s[4].toIntOrNull() ?: 0, s[5].toLongOrNull() ?: 0))
        }
    }

    companion object {
        const val GEREKEN = 20 * 60
        private const val EN_COK = 32
        /** Bundan yakın iki duruş aynı sayılır. Birimlere göre ortalama fark. */
        private const val AYNI = 0.65f
        private const val NADIR = 0.02f
        private const val SORU_DK = 8
        private const val EN_COK_KATKI = 0.35f
    }
}

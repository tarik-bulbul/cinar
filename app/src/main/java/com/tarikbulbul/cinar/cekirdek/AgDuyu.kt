package com.tarikbulbul.cinar.cekirdek

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Derin ağın gördüğü 24 saniyenin zengin ölçüleri, saniyede bir: göz kırpma, aşağı bakış, iki el ayrı ayrı, kalem tutuşu, nesneler,
 * ekran ve görüntü özeti. [OgrenciKaydi]'ndan çıkar, ayrıca saklanmaz. Görüntü içermez. Bilinmeyen NaN'dır.
 */
class AgDuyu private constructor(internal val v: FloatArray, /** Saniye başına görüntü özeti, yoksa null. */ internal val gomu: Array<FloatArray?>) {
    /** Bir pencere: bittiği an, iş ve açı. */
    data class Istek(val son: Long, val isi: Int, val yer: Int)
    /** Kayıtlı pencereler. son: bundan sonra biten kayda bakılmaz, sürdürülen eğitim aynı veriyi görsün. Bulunmayan pencere dönüşte yoktur. */
    fun interface Kaynak { fun al(yanitlar: List<Istek>, etiketsiz: List<Istek>, son: Long): Map<Istek, AgDuyu> }

    companion object {
        const val T = Duyu.PENCERE
        private const val SAG = Duyu.EL; private const val SOL = Duyu.EL + Duyu.EL_BOY
        /** Kullanılan duyu alanları. Kameranın yerini anlatanlar yoktur: ağ açıyı değil davranışı öğrensin. */
        internal val ALAN = intArrayOf(Duyu.KIRPMA, Duyu.KAPALI_SURE, Duyu.BAKIS_OYNAMA, Duyu.BAS_OYNAMA,
            // Duygunun yeri durur ama hep boştur ([Duyu.duygu], [OgrenciKaydi.pencere]): ağın düzeni değişmesin. Yalnız aşağı bakış gelir. Göz kısma, aşağı bakış, kaş çatma, kaş kaldırma, ağız açma, dudak sıkma, gülümseme.
            Duyu.IFADE, Duyu.IFADE + 2, Duyu.IFADE + 6, Duyu.IFADE + 7, Duyu.IFADE + 9, Duyu.IFADE + 11, Duyu.IFADE + 12,
            SAG + Duyu.EL_VAR, SAG + Duyu.EL_KALEM, SAG + Duyu.EL_HIZ, SAG + Duyu.EL_INCE, SOL + Duyu.EL_VAR, SOL + Duyu.EL_KALEM, SOL + Duyu.EL_HIZ, SOL + Duyu.EL_INCE,
            // Telefon, kitap, dizüstü, klavye.
            Duyu.NESNE, Duyu.NESNE + 1, Duyu.NESNE + 2, Duyu.NESNE + 3, Duyu.OYALAYAN, Duyu.CALISMA_EKRANI)
        /** Alanlardan sonra iki kanal: görüntü olağan sahneden ne kadar farklı, bir saniyede ne kadar değişti. */
        const val ADET = 27
        internal val SAHNE = ALAN.size
        /** Birlikte kaybolan kanallar: göz ve ifade, eller, nesneler ve ekran, görüntü. */
        internal val OBEK = intArrayOf(0, 11, 19, 25, ADET)

        /** Kaydın [son] anında biten 24 saniyesi. Kesintili, eski ya da duyusuz kayıtta null. */
        fun al(k: OgrenciKaydi, son: Long): AgDuyu? {
            val s = k.satir(son) + 1; val b = s - T; if (b < 0 || son - k.zaman(s - 1) > 3_000 || !k.tam(b)) return null
            val p = k.pencere(b); val c = OgrenciGirisi.CIK; val v = FloatArray(T * ALAN.size) { p[it / ALAN.size * c + ALAN[it % ALAN.size]] }; if (v.all { it.isNaN() }) return null
            return AgDuyu(v, Array(T) { i -> val o = i * c + OgrenciGirisi.SAYI; if (p[o].isNaN()) null else birim(p.copyOfRange(o, o + Duyu.GOMU)) }) }
        internal fun birim(g: FloatArray): FloatArray { var t = 0f; for (x in g) t += x * x; val n = sqrt(t).coerceAtLeast(1e-6f); for (i in g.indices) g[i] /= n; return g }
    }
}

/**
 * İleri ve serbest eğitimin akışı ile aynı oturumun saniyelik kaydını birleştirir. Akışta saat yoktur: pencere, kayıtta aynı sayıların
 * görüldüğü saniyeden bulunur. On saniye arayla iki yer birden tutmalıdır.
 */
internal class AkisEslesmesi(private val k: OgrenciKaydi) {
    private val ozet = Array(k.n) { k.akisi(it) }; private val yerler = HashMap<Int, ArrayList<Int>>()
    init { for (i in ozet.indices) ozet[i][Akis.BX].let { if (!it.isNaN()) yerler.getOrPut(kova(it)) { ArrayList() }.add(i) } }
    private fun kova(x: Float) = kotlin.math.floor(x * KOVA).toInt()
    private fun son(a: Akis, n: Int) = OgrenciGirisi.akisOzeti(List(SN) { a.pencere(n - SN + it, 1) })!!
    /** Çalışma yerinin dışı sonradan değişebilir, karşılaştırılmaz. */
    private fun ayni(a: FloatArray, b: FloatArray): Boolean { var n = 0; for (q in a.indices) { if (q in Akis.DISARI until Akis.KANAL) continue; val u = a[q] - b[q]; if (u.isNaN()) continue; if (kotlin.math.abs(u) > PAY) return false; n++ }; return n >= 6 }

    /** Akışın b'den başlayan penceresinin zengin ölçüleri, bu kayıtta yoksa null. */
    fun bul(a: Akis, b: Int): AgDuyu? { val e = b + Akis.PENCERE
        for (n in e downTo e - GERI) { var t = 0f; var s = 0; for (i in n - SN until n) a[i, Akis.BX].let { if (!it.isNaN()) { t += it; s++ } }; if (s == 0) continue
            val q = kova(t / s); val aday = (q - 1..q + 1).flatMap { yerler[it].orEmpty() }; if (aday.isEmpty()) continue; val o = son(a, n)
            for (j in aday) if (ayni(o, ozet[j]) && (n - ARA * SN - 3..n - ARA * SN + 3).any { m -> val r = son(a, m); (j - ARA - 1..j - ARA + 1).any { it >= 0 && ayni(r, ozet[it]) } }) {
                val u = j + ((e - n).toFloat() / SN).roundToInt(); if (u < k.n) AgDuyu.al(k, k.zaman(u))?.let { return it } } }
        return null }
    private companion object { /** Yuvarlama payı. */ const val PAY = 0.0025f; const val KOVA = 50f; /** Bakılan son satırlar. */ const val GERI = 15; /** İkinci yerin uzaklığı, saniye. */ const val ARA = 10; const val SN = (Duyu.ADIM / Akis.ADIM).toInt() }
}

/** Kişinin zengin ölçülerdeki olağanı. Bir pencereyi ağın kanallarına çevirir: 0 olağan ya da bilinmiyor. */
class AgDuyuHali private constructor(/** Az tanınan açıda kullanılan ortanca. */ private val genel: FloatArray, private val yay: FloatArray, private val yerler: Map<Pair<Int, Int>, Yer>) {
    /** orta: kanalların ortancası. sahne: açının olağan görüntü özeti, bilinmiyorsa null. */
    private class Yer(val orta: FloatArray, val sahne: FloatArray?)

    /** Kanal kanal, saniye saniye. Sayı bir bayta sığar: binlerce an bellekte böyle durur. */
    fun kanallar(d: AgDuyu, isi: Int, yer: Int): ByteArray { val y = yerler[isi to yer]; val m = y?.orta ?: genel; val h = ham(d, y?.sahne)
        return ByteArray(h.size) { i -> val k = i / AgDuyu.T; val a = h[i]; if (a.isNaN()) 0 else ((a - m[k]) / yay[k] * KAT).coerceIn(-4 * KAT, 4 * KAT).roundToInt().toByte() } }

    fun yalniz(isler: Set<Int>, yer: Set<Int>) = AgDuyuHali(genel, yay, yerler.filterKeys { it.first in isler && it.second in yer })

    /** Bütün sayılar. Yarım kalan eğitimin aynı ölçekle sürdüğü bundan anlaşılır. */
    internal fun iz(): FloatArray = (listOf(genel, yay) + yerler.toList().sortedWith(compareBy({ it.first.first }, { it.first.second })).flatMap { (k, y) -> listOf(floatArrayOf(k.first.toFloat(), k.second.toFloat()), y.orta) }).reduce { a, b -> a + b }

    internal fun yaz(c: DataOutputStream) { fun dizi(a: FloatArray) = a.forEach(c::writeFloat)
        dizi(genel); dizi(yay); c.writeInt(yerler.size); for ((k, y) in yerler) { c.writeInt(k.first); c.writeInt(k.second); dizi(y.orta); c.writeBoolean(y.sahne != null); y.sahne?.let(::dizi) } }

    companion object {
        private const val KAT = 30f
        /** Bir açının olağanı en az bu kadar pencereden çıkar, azken genele yakın kalır. */
        private const val EN_AZ = 8; private const val YAKLAS = 20f

        /** Kanal * T sayı, ölçeklenmemiş. */
        private fun ham(d: AgDuyu, sahne: FloatArray?): FloatArray { val t = AgDuyu.T; val n = AgDuyu.ALAN.size; val h = FloatArray(AgDuyu.ADET * t) { Float.NaN }
            fun uzak(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) s += a[i] * b[i]; return 1f - s }
            for (i in 0 until t) { for (k in 0 until n) h[k * t + i] = d.v[i * n + k]
                val g = d.gomu[i]; if (g != null) { if (sahne != null) h[AgDuyu.SAHNE * t + i] = uzak(g, sahne); val o = if (i > 0) d.gomu[i - 1] else null; if (o != null) h[(AgDuyu.SAHNE + 1) * t + i] = uzak(g, o) } }
            return h }

        /** l: dağılma olmayan pencereler. */
        internal fun kur(l: List<Pair<AgDuyu.Istek, AgDuyu>>): AgDuyuHali { val t = AgDuyu.T; val g = l.groupBy { it.first.isi to it.first.yer }
            val sahneler = g.filter { it.value.size >= EN_AZ }.mapValues { (_, q) -> val o = FloatArray(Duyu.GOMU); var n = 0; for ((_, d) in q) for (x in d.gomu) if (x != null) { n++; for (k in o.indices) o[k] += x[k] }; if (n < EN_AZ * t / 2) null else AgDuyu.birim(o) }
            val h = l.map { (i, d) -> (i.isi to i.yer) to ham(d, sahneler[i.isi to i.yer]) }
            fun sirali(q: List<FloatArray>, k: Int): FloatArray { val s = FloatArray(q.size * t); var n = 0; for (x in q) for (i in k * t until (k + 1) * t) if (!x[i].isNaN()) s[n++] = x[i]; return s.copyOf(n).also { it.sort() } }
            val genel = FloatArray(AgDuyu.ADET); val yay = FloatArray(AgDuyu.ADET) { 1f }; val hepsi = h.map { it.second }
            for (k in 0 until AgDuyu.ADET) { val s = sirali(hepsi, k); if (s.size < t) continue; genel[k] = s[s.size / 2]; val m = s.average(); val sapma = sqrt(s.sumOf { (it - m) * (it - m) } / s.size).toFloat()
                // Çoğu zaman sıfır olan ölçünün (telefon, kitap) çeyrekler arası sıfırdır, yayılması sapmasından gelir.
                yay[k] = max(max((s[s.size * 3 / 4] - s[s.size / 4]) / 1.349f, sapma * 0.5f), 0.02f) }
            val yerler = h.groupBy({ it.first }, { it.second }).filter { it.value.size >= EN_AZ }.mapValues { (y, q) -> Yer(FloatArray(AgDuyu.ADET) { k -> val s = sirali(q, k); if (s.isEmpty()) genel[k] else (q.size * s[s.size / 2] + YAKLAS * genel[k]) / (q.size + YAKLAS) }, sahneler[y]) }
            return AgDuyuHali(genel, yay, yerler) }

        /** x'in zengin kanallarını doldurur. Saniyelik ölçü, ağın o saniyeye düşen adımlarında yinelenir. */
        internal fun doldur(x: FloatArray, b: ByteArray) { for (k in 0 until AgDuyu.ADET) for (i in 0 until Ag.T) x[(Ag.ZENGIN + k) * Ag.T + i] = b[k * AgDuyu.T + (2 * i + 1) * AgDuyu.T / (2 * Ag.T)] / KAT }

        internal fun oku(c: DataInputStream): AgDuyuHali { fun dizi(n: Int) = FloatArray(n) { c.readFloat().also { require(it.isFinite()) } }
            val g = dizi(AgDuyu.ADET); val y = dizi(AgDuyu.ADET); require(y.all { it > 0f }); val n = c.readInt(); require(n in 0..10_000)
            return AgDuyuHali(g, y, List(n) { (c.readInt() to c.readInt()) to Yer(dizi(AgDuyu.ADET), if (c.readBoolean()) dizi(Duyu.GOMU) else null) }.toMap()) }
    }
}

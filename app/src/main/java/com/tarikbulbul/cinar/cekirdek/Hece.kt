package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Hece: davranışın 4 saniyelik özeti. Akışın 20 satırından (saniyede beş) duruş, baş, bakış, göz kapağı ve el ölçüleri çıkar.
 * Görüntü içermez. Ardışık heceler dakikalar boyunca neyin hangi sırayla yapıldığını taşır: aynı baş ve boyun duruşu, içindeki
 * hareketin sırası farklıysa farklı bir hâldir.
 *
 * Değerler ham biçimdedir (akışın birimleri). Kişinin o ortamdaki olağanına göre [Baz] ile ölçeklenir: kamera açısı, ışık ve
 * oturuş farkı böyle silinir, geriye kişinin kendi olağanından sapması kalır.
 */
object Hece {
    const val SATIR = 20
    const val D = 27

    // Sürekli ölçüler: ortamın olağanına göre ölçeklenir.
    const val GX = 0; const val GY = 1; const val BAKIS_YAY = 2; const val BAKIS_HIZ = 3; const val BX = 4; const val BY = 5; const val BAS_HIZ = 6
    const val BOYUN = 7; const val ONE = 8; const val YANA = 9; const val EL = 10; const val BILEK_HIZ = 11; const val KAPAK = 12
    // Paylar: 0-1, ölçeklenmez.
    const val KIRPMA = 13; const val KAPALI = 14; const val DISARI = 15; const val TELEFON = 16; const val YOK = 17
    const val YAKIN = 18; const val GOVDE = 19; const val YER_X = 20; const val YER_Y = 21
    const val FOTO_DAGILMA = 22; const val FOTO_ODAK = 23; const val EKRAN = 24; const val GOZ_VAR = 25; const val VUCUT_VAR = 26

    val SUREKLI = intArrayOf(GX, GY, BAKIS_YAY, BAKIS_HIZ, BX, BY, BAS_HIZ, BOYUN, ONE, YANA, EL, BILEK_HIZ, KAPAK, YAKIN, GOVDE, YER_X, YER_Y)
    private val SUREKLI_MI = BooleanArray(D).also { for (k in SUREKLI) it[k] = true }
    fun surekli(k: Int) = SUREKLI_MI[k]

    /** Raporlarda ve örüntü adlarında. */
    val ADLAR = arrayOf("bakış yatay", "bakış dikey", "bakış yayılımı", "bakış hızı", "baş yatay", "baş dikey", "baş hızı", "boyun yüksekliği", "öne eğilme",
        "yana eğilme", "el yüze uzaklığı", "el hareketi", "göz kapağı", "göz kırpma", "göz kapalı", "çalışma yeri dışı", "telefon", "yüz görünmüyor",
        "yakınlık", "gövde açısı", "yüzün yeri yatay", "yüzün yeri dikey", "dağılma fotoğrafına benzerlik", "odak fotoğrafına benzerlik", "izinli ekrana bakış", "göz görünüyor", "vücut görünüyor")

    /** Varsayılan ölçek: ortam henüz bilinmezken. Akış birimlerinde olağan bir oynama. */
    val VARSAYILAN_OLCEK = FloatArray(D) { k -> when (k) {
        GX, GY -> 0.5f; BAKIS_YAY -> 0.4f; BAKIS_HIZ -> 0.15f; BX, BY -> 0.35f; BAS_HIZ -> 0.08f; BOYUN, ONE, YANA -> 0.08f; EL -> 0.25f
        BILEK_HIZ -> 0.05f; KAPAK -> 0.3f; YAKIN -> 0.4f; GOVDE -> 0.3f; YER_X, YER_Y -> 0.25f; else -> 1f } }

    private fun orta(l: FloatArray, n: Int): Float { if (n == 0) return Float.NaN; java.util.Arrays.sort(l, 0, n); return if (n % 2 == 1) l[n / 2] else (l[n / 2 - 1] + l[n / 2]) / 2 }

    /**
     * satirlar: art arda 20 satır, her biri Akis.KANAL uzunluğunda. ekran: her satırda izinli ekrana bakılıyor muydu (yoksa null).
     * Dönüş D uzunluğunda; foto benzerlikleri NaN bırakılır, kullanılırken [FotoIzi] ile doldurulur.
     */
    fun kur(satirlar: List<FloatArray>, ekran: BooleanArray? = null): FloatArray {
        val n = satirlar.size; val h = FloatArray(D) { Float.NaN }; val tmp = FloatArray(n)
        fun med(k: Int): Float { var c = 0; for (r in satirlar) { val v = r[k]; if (!v.isNaN()) tmp[c++] = v }; return orta(tmp, c) }
        h[GX] = med(Akis.GX); h[GY] = med(Akis.GY); h[BX] = med(Akis.BX); h[BY] = med(Akis.BY)
        h[BOYUN] = med(Akis.BOYUN); h[ONE] = med(Akis.BOYUN + 1); h[YANA] = med(Akis.BOYUN + 2); h[KAPAK] = med(Akis.KAPAK)
        h[YAKIN] = med(Akis.YAKIN); h[GOVDE] = med(Akis.GOVDE); h[YER_X] = med(Akis.PX); h[YER_Y] = med(Akis.PY)
        // El: en yakın an. Yüze gelip giden el ortancada kaybolurdu.
        var el = Float.NaN; for (r in satirlar) { val v = r[Akis.EL]; if (!v.isNaN() && (el.isNaN() || v < el)) el = v }; h[EL] = el
        // Yayılım ve hız: ardışık iki geçerli satır.
        var gx0 = Float.MAX_VALUE; var gx1 = -Float.MAX_VALUE; var gy0 = Float.MAX_VALUE; var gy1 = -Float.MAX_VALUE
        var bh = 0f; var bn = 0; var hh = 0f; var hn = 0; var wh = 0f; var wn = 0
        for (i in 0 until n) { val r = satirlar[i]
            if (!r[Akis.GX].isNaN()) { gx0 = min(gx0, r[Akis.GX]); gx1 = max(gx1, r[Akis.GX]); gy0 = min(gy0, r[Akis.GY]); gy1 = max(gy1, r[Akis.GY]) }
            if (i == 0) continue; val p = satirlar[i - 1]
            if (!r[Akis.GX].isNaN() && !p[Akis.GX].isNaN()) { bh += hypot(r[Akis.GX] - p[Akis.GX], r[Akis.GY] - p[Akis.GY]); bn++ }
            if (!r[Akis.BX].isNaN() && !p[Akis.BX].isNaN()) { hh += hypot(r[Akis.BX] - p[Akis.BX], r[Akis.BY] - p[Akis.BY]); hn++ }
            var q = 0f; var qn = 0; for (k in Akis.BILEK until Akis.BILEK + 4) if (!r[k].isNaN() && !p[k].isNaN()) { q += abs(r[k] - p[k]); qn++ }
            if (qn > 0) { wh += q / qn; wn++ }
        }
        if (gx1 >= gx0) h[BAKIS_YAY] = hypot(gx1 - gx0, gy1 - gy0)
        if (bn > 0) h[BAKIS_HIZ] = bh / bn; if (hn > 0) h[BAS_HIZ] = hh / hn; if (wn > 0) h[BILEK_HIZ] = wh / wn
        // Göz kapalı: kapak ölçülmüş ama bakış yok. Kırpma: kapanmanın başladığı an.
        var kapali = 0; var kirpma = 0; var once = false; var goz = 0; var vucut = 0
        var dis = 0f; var disN = 0; var tel = 0f; var yok = 0f; var ekr = 0
        for ((i, r) in satirlar.withIndex()) {
            val k = r[Akis.GX].isNaN() && !r[Akis.KAPAK].isNaN(); if (k) { kapali++; if (!once) kirpma++ }; once = k
            if (!r[Akis.GX].isNaN() || k) goz++; if (!r[Akis.BOYUN].isNaN()) vucut++
            if (!r[Akis.DISARI].isNaN()) { dis += r[Akis.DISARI]; disN++ }
            if (!r[Akis.TELEFON].isNaN()) tel += r[Akis.TELEFON]; if (!r[Akis.YOK].isNaN()) yok += r[Akis.YOK]
            if (ekran != null && i < ekran.size && ekran[i]) ekr++
        }
        h[KAPALI] = kapali.toFloat() / n; h[KIRPMA] = min(kirpma, 4) / 4f; h[DISARI] = if (disN == 0) 0f else dis / disN
        h[TELEFON] = tel / n; h[YOK] = yok / n; h[EKRAN] = ekr.toFloat() / n; h[GOZ_VAR] = goz.toFloat() / n; h[VUCUT_VAR] = vucut.toFloat() / n
        return h
    }

    /** Ölçeklenmiş hâl: sürekli ölçüler olağandan sapma, bilinmeyen 0 (olağan). Ağın ve örüntülerin girişi. */
    fun olcekle(h: FloatArray, baz: Baz?, foto: FotoIzi?): FloatArray {
        val x = FloatArray(D)
        for (k in 0 until D) {
            val v = h[k]
            x[k] = if (surekli(k)) { if (v.isNaN()) 0f else ((v - (baz?.orta?.get(k) ?: 0f)) / (baz?.olcek?.get(k) ?: VARSAYILAN_OLCEK[k])).coerceIn(-5f, 5f) } else if (v.isNaN()) 0f else v
        }
        if (foto != null) { val (d, o) = foto.benzerlik(h, baz); x[FOTO_DAGILMA] = d; x[FOTO_ODAK] = o }
        return x
    }
}

/** Kişinin bir ortamdaki olağanı: her ölçünün ortancası ve yayılması. Az veride yayılma varsayılana yaklaşır. */
class Baz(val orta: FloatArray, val olcek: FloatArray, val n: Int) {
    companion object {
        /** heceler: ham heceler. Dağılmış anlar da içinde olabilir; ortanca ve çeyrekler azınlıktan etkilenmez. */
        fun kur(heceler: List<FloatArray>): Baz? {
            if (heceler.size < 15) return null
            val o = FloatArray(Hece.D); val s = FloatArray(Hece.D) { Hece.VARSAYILAN_OLCEK[it] }; val tmp = FloatArray(heceler.size)
            for (k in Hece.SUREKLI) {
                var c = 0; for (h in heceler) if (!h[k].isNaN()) tmp[c++] = h[k]
                if (c < 10) { o[k] = 0f; continue }
                java.util.Arrays.sort(tmp, 0, c); o[k] = tmp[c / 2]
                val iqr = (tmp[(c * 3) / 4] - tmp[c / 4]) / 1.349f
                // Az veride varsayılana yaklaşır, çok durgun bir gün yayılımı küçültüp her oynamayı büyütmesin.
                val v = Hece.VARSAYILAN_OLCEK[k]; s[k] = ((c * iqr + 40 * v) / (c + 40)).coerceIn(v * 0.4f, v * 3f)
            }
            return Baz(o, s, heceler.size)
        }
    }
}

/**
 * Fotoğraf etiketlerinin izi: kullanıcının "odak" ya da "dağılma" dediği kareler hecenin birimlerine çevrilir. Her hece bu
 * karelere ne kadar benziyor, ölçülür. Tek bir benzer an hüküm değildir; benzerliğin dakikalar içinde kaç kez ve ne kadar
 * sürdüğünü dizi modeli ve örüntüler okur.
 */
class FotoIzi(dagilma: List<FloatArray>, odak: List<FloatArray>) {
    private val d = sec(dagilma.mapNotNull(::kareden)); private val o = sec(odak.mapNotNull(::kareden))
    val bos: Boolean get() = d.isEmpty() && o.isEmpty()
    val dagilmaVar: Boolean get() = d.isNotEmpty(); val odakVar: Boolean get() = o.isNotEmpty()

    fun benzerlik(h: FloatArray, baz: Baz?): Pair<Float, Float> = en(d, h, baz) to en(o, h, baz)

    private fun en(l: List<FloatArray>, h: FloatArray, baz: Baz?): Float {
        var best = 0f
        for (p in l) { var t = 0f; var n = 0
            for (k in KANAL) { val a = p[k]; val b = h[k]; if (a.isNaN() || b.isNaN()) continue; val s = baz?.olcek?.get(k) ?: Hece.VARSAYILAN_OLCEK[k]; val q = (a - b) / (s * 1.5f); t += q * q; n++ }
            if (n >= 4) best = max(best, exp(-t / n / 2f)) }
        return best
    }

    companion object {
        private val KANAL = intArrayOf(Hece.GX, Hece.GY, Hece.BX, Hece.BY, Hece.BOYUN, Hece.ONE, Hece.YANA, Hece.EL, Hece.KAPAK, Hece.GOVDE)
        /** Tür başına bakılan en çok örnek. */
        const val EN_COK = 400

        /** Fotoğraf çoksa birbirinden en farklı olanlar: hep eldekilere en uzak örnek eklenir, seyrek duruş kaybolmaz. */
        private fun sec(l: List<FloatArray>): List<FloatArray> {
            if (l.size <= EN_COK) return l
            fun uzak(a: FloatArray, b: FloatArray): Float { var t = 0f; for (k in KANAL) { val x = a[k]; val y = b[k]; t += if (x.isNaN() != y.isNaN()) 1f else if (x.isNaN()) 0f else ((x - y) / Hece.VARSAYILAN_OLCEK[k]).let { it * it } }; return t }
            val s = ArrayList<FloatArray>(EN_COK); s.add(l[0]); val d = FloatArray(l.size) { uzak(l[it], l[0]) }
            while (s.size < EN_COK) { var i = 0; for (k in d.indices) if (d[k] > d[i]) i = k; if (d[i] <= 0f) break
                s.add(l[i]); for (k in d.indices) if (d[k] > 0f) d[k] = min(d[k], uzak(l[k], l[i])) }
            return s
        }

        /** Kare.kur birimlerinden hecenin (akışın) birimlerine. Kare.kt ve AkisSuzgeci.kur birimleri. */
        fun kareden(z: FloatArray): FloatArray? {
            if (z.size < Kare.ADET) return null
            val h = FloatArray(Hece.D) { Float.NaN }; val goz = Kare.gozle(z)
            if (goz) { h[Hece.GX] = z[0] * 5f / 10f; h[Hece.GY] = z[1] * 5f / 10f; h[Hece.KAPAK] = z[8] * 0.25f / 0.4f }
            h[Hece.BX] = z[2] * 8f / 15f; h[Hece.BY] = z[3] * 8f / 15f
            h[Hece.YER_X] = z[4] * 0.7f / 1.5f; h[Hece.YER_Y] = z[5] * 0.7f / 1.5f; h[Hece.YAKIN] = z[6] * 0.12f / 0.25f; h[Hece.GOVDE] = z[7] * 18f / 25f
            h[Hece.BOYUN] = z[9] * 1.6f / 3f; h[Hece.ONE] = z[10] * 1.6f / 3f; h[Hece.YANA] = z[11] * 1.6f / 3f; h[Hece.EL] = z[12] * 2f / 3f
            return h
        }
    }
}

/**
 * Akış satırlarını heceye toplar. Kopukluk (masadan kalkma, hizalama, soru) yarım heceyi atar: hece hiçbir zaman iki ayrı
 * anın karışımı değildir.
 */
class HeceKurucu(private val cik: (z: Long, h: FloatArray) -> Unit) {
    private val l = ArrayList<FloatArray>(Hece.SATIR); private val e = BooleanArray(Hece.SATIR)
    fun kes() { l.clear() }
    fun satir(z: Long, v: FloatArray, kopuk: Boolean, ekran: Boolean) {
        if (kopuk) l.clear()
        e[l.size] = ekran; l.add(v.copyOf())
        if (l.size == Hece.SATIR) { cik(z, Hece.kur(l, e)); l.clear() }
    }

    companion object {
        /** Kayıtlı bir akıştan heceler. etiket: hecenin satırlarının çoğunu kaplayan aralık. */
        fun akistan(a: Akis): List<Pair<Int, FloatArray>> {
            val s = ArrayList<Pair<Int, FloatArray>>(); val l = ArrayList<FloatArray>(Hece.SATIR); var b = 0
            for (i in 0 until a.n) { if (a.kopuk[i]) { l.clear(); b = i }
                if (l.isEmpty()) b = i
                l.add(FloatArray(Akis.KANAL) { a[i, it] })
                if (l.size == Hece.SATIR) { s.add(b to Hece.kur(l)); l.clear() } }
            return s
        }
    }
}

internal fun ortalama(a: FloatArray): Float { var t = 0.0; for (x in a) t += x; return (t / max(1, a.size)).toFloat() }
internal fun sapma(a: FloatArray): Float { val m = ortalama(a); var t = 0.0; for (x in a) t += (x - m) * (x - m); return sqrt(t / max(1, a.size)).toFloat() }

package com.tarikbulbul.cinar.cekirdek

import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Seyir'in uzun yolu: son 10 dakikanın öncesi, sonrası ve devamlılığı. Seyir'in üç dakikalık yargısına iki şey ekler, ikisi ayrı
 * kapıdan geçer:
 *  - ek: geçiş ağının çok ölçekli özetlerinden küçük bir doğrusal düzeltme. Sıfırdan başlar.
 *  - süzgeç: odak → kopma → dağılma → dönüş modeliyle yumuşatma.
 * Kapısı kapalı olan karara girmez, yalnız eğitimde ölçülür. İkisi de kapalıyken karar üç dakikalık yolunkiyle birebir aynıdır.
 */
class GecisYolu internal constructor(
    internal val kodlar: List<GecisAgi>, internal val ekler: List<FloatArray>, private val orta: List<FloatArray>, private val olcek: List<FloatArray>,
    val model: GecisModeli, val ekAcik: Boolean, val suzAcik: Boolean, val olcum: Olcum,
    /** Olay başına, onu görmemiş üyenin bütün yoldan geçmiş yargısı. Sonraki aday bununla karşılaştırılır. */
    internal val son: Map<Long, Float>,
) {
    /** Görülmemiş yanıtlarda dengeli puan, 0-1. Aynı n olayda: üç dakikalık yol, ekle, süzgeçle. Yalnız kullanıcının yanıtlarından. */
    class Olcum(val n: Int, val eski: Float, val ek: Float, val suz: Float)

    val acik: Boolean get() = ekAcik || suzAcik
    private val alan by lazy { Seyir.Alan(Seyir.UZUN_T) }; private val parca by lazy { Seyir.Alan(GecisAgi.PARCA) }

    /** x: üç dakikadan uzun dizi. Dönüş: karara eklenecek düzeltme ve son hecenin şaşkınlığı. */
    internal fun oku(x0: List<FloatArray>): Pair<Float, Float> {
        val x = if (x0.size > Seyir.UZUN_T) x0.subList(x0.size - Seyir.UZUN_T, x0.size) else x0; var ek = 0f; var s = 0f; val n = if (ekAcik) kodlar.size else 1
        for (b in 0 until n) { val iz = GecisIzi(kodlar[b], x, alan, parca); s += iz.saskin[x.size - 1] / n; if (ekAcik) ek += uygula(ekler[b], orta[b], olcek[b], iz.ozellik(x.size)) / n }
        return (if (ek.isFinite()) ek else 0f) to s
    }

    internal fun yaz(c: DataOutputStream) {
        fun dizi(a: FloatArray) { c.writeInt(a.size); for (x in a) c.writeFloat(x) }
        c.writeInt(kodlar.size); for (i in kodlar.indices) { kodlar[i].yaz(c); dizi(ekler[i]); dizi(orta[i]); dizi(olcek[i]) }
        model.yaz(c); c.writeBoolean(ekAcik); c.writeBoolean(suzAcik); olcum.let { c.writeInt(it.n); c.writeFloat(it.eski); c.writeFloat(it.ek); c.writeFloat(it.suz) }
        c.writeInt(son.size); for ((k, v) in son) { c.writeLong(k); c.writeFloat(v) }
    }

    companion object {
        /** Düzeltmenin en büyüğü, log-olasılık. */
        private const val EN_COK_EK = 2f

        internal fun ham(w: FloatArray, orta: FloatArray, olcek: FloatArray, f: FloatArray): Float { var t = w[GecisIzi.BOY]; for (k in 0 until GecisIzi.BOY) t += w[k] * ((f[k] - orta[k]) / olcek[k]).coerceIn(-4f, 4f); return t }
        internal fun uygula(w: FloatArray, orta: FloatArray, olcek: FloatArray, f: FloatArray) = ham(w, orta, olcek, f).coerceIn(-EN_COK_EK, EN_COK_EK)

        internal fun oku(c: DataInputStream): GecisYolu {
            fun f() = c.readFloat().also { require(it.isFinite()) }
            fun dizi(n: Int): FloatArray { require(c.readInt() == n); return FloatArray(n) { f() } }
            val n = c.readInt(); require(n in 1..16); val k = ArrayList<GecisAgi>(); val e = ArrayList<FloatArray>(); val o = ArrayList<FloatArray>(); val s = ArrayList<FloatArray>()
            repeat(n) { k.add(GecisAgi.oku(c)); e.add(dizi(GecisIzi.BOY + 1)); o.add(dizi(GecisIzi.BOY)); s.add(dizi(GecisIzi.BOY).also { q -> require(q.all { it > 0f }) }) }
            val m = GecisModeli.oku(c); val a = c.readBoolean(); val b = c.readBoolean(); val q = Olcum(c.readInt(), f(), f(), f()); val g = HashMap<Long, Float>(); val gn = c.readInt(); require(gn in 0..1_000_000); repeat(gn) { val z = c.readLong(); g[z] = f() }
            return GecisYolu(k, e, o, s, m, a, b, q, g)
        }
    }
}

/**
 * Uzun yolun eğitimi ve sınavı. Yalnız kullanıcının yanıtları; ileri eğitimin blokları beş dakikadır, uzun bağlam taşımaz.
 *
 * Sızıntı: b'nci düzeltme ve b'nci geçiş ölçüleri b'nci bölümün yanıtlarını görmez, o bölümde sınanır. Üç dakikalık yargı girdi
 * olarak hep o anı görmemiş üyeden alınır. O üye b'nci bölümle de eğitilmiştir; bu dolaylı iz düzeltmeyi b'de öğrenilenin tersine
 * iter, sınavı şişirmez (rastgele etiketle sınandı). Geçiş ağının alıştırmada okuduğu gün o ağla sınanmaz.
 */
internal object GecisEgitimi {
    private val L2 = floatArrayOf(0.03f, 0.1f, 0.3f, 1f)
    /** Kapıya giren dizinin boyu, hece: beş dakika. Süresi söylenen anda, sürenin başını da görecek kadar. */
    private const val SERI = 75; private const val EN_COK_SERI = 135
    /** Süzgeç titremeyi azaltmak içindir: yanıt anındaki yanılması bu kadar artabilir. Kötülük kanıtı yine kapatır. */
    private const val SUZ_PAY = 0.005f

    /** yol: null ise uzun yol kurulmadı. red: eldeki modelin bütün yolu, aynı olaylarda yenisinden kanıtlı biçimde iyi. */
    class Cevap(val yol: GecisYolu?, val red: Boolean, val durdu: Boolean = false)

    private class An(val d: Dizi, val bolum: Int, /** Ağ başına, anın özeti. */ val oz: List<FloatArray>, val kisa: Float, /** Üç dakikalık yargının dizisi; ilki bas uzunlukta. */ val seri: FloatArray?, val bas: Int, val serOz: List<FloatArray?>, val saskin: FloatArray, val sinanir: Boolean)

    fun kur(m: SeyirModeli, diziler: List<Dizi>, onceki: SeyirModeli?, kodlar: List<GecisAgi>, ayar: SeyirEgitimi.Ayar, havuz: ExecutorService, durdu: () -> Boolean): Cevap {
        val yok = Cevap(null, false); val d = diziler.filter { it.kaynak != Dizi.ILERI && it.kaynak != Dizi.ON && (it.uzun?.size ?: 0) > Seyir.EN_COK_T && it.grup in m.bolumler }.sortedBy { it.z }
        val kesin = d.filter { it.asil && it.y != 0.5f }
        if (kodlar.size != SeyirEgitimi.BOLUM || kesin.count { it.y < 0.5f } < SeyirEgitimi.EN_AZ_ODAK || kesin.count { it.y > 0.5f } < SeyirEgitimi.EN_AZ_DAGILMA) return yok
        val seriler = d.filter { it.asil }.takeLast(if (ayar.gunluk) 100 else if (ayar.agir) 600 else 300).toSet()
        val l = havuz.invokeAll(d.map { q -> Callable { if (durdu()) null else an(m, q, kodlar, q in seriler) } }).map { it.get() }
        if (l.any { it == null }) return Cevap(null, false, true)
        val anlar = l.filterNotNull(); val w = ArrayList<FloatArray>(); val o = ArrayList<FloatArray>(); val s = ArrayList<FloatArray>()
        for (r in havuz.invokeAll(kodlar.indices.map { b -> Callable { ek(anlar.filter { it.bolum != b }, b) } }).map { it.get() }) { w.add(r[0]); o.add(r[1]); s.add(r[2]) }
        if (durdu()) return Cevap(null, false, true)
        fun yargi(a: An, i: Int, ekli: Boolean): Float { val e = if (ekli) a.serOz[i]?.let { GecisYolu.uygula(w[a.bolum], o[a.bolum], s[a.bolum], it) } ?: 0f else 0f; return (a.seri!![i] + e).coerceIn(-5f, 5f) }
        fun yol(a: An, ekli: Boolean, g: GecisModeli?): Float { var t = Float.NaN; val q = g?.let(::GecisSuzgeci); for (i in a.seri!!.indices) { val v = yargi(a, i, ekli); t = if (t.isNaN()) v else t + (v - t) * 0.5f; q?.adim(v, a.saskin[i]) }; return q?.karar(t, a.d.uzun!!.size) ?: t }
        val sinav = anlar.filter { it.sinanir && it.seri != null && it.d.y != 0.5f }
        fun kars(e: List<Float>, y: List<Float>) = SeyirEgitimi.karsilastir(sinav.indices.map { floatArrayOf(sinav[it].d.y, e[it], y[it]) })
        val eski = sinav.map { yol(it, false, null) }; val ekli = sinav.map { yol(it, true, null) }; val k1 = kars(eski, ekli)
        var ekAcik = w.any { q -> q.any { it != 0f } } && k1 != null && !k1.red && k1.fark <= 0f
        // Geçiş ölçüleri, düzeltme açıksa onunla birlikte: canlıda süzgecin gördüğü yargı odur.
        val gm = kodlar.indices.map { b -> GecisModeli.ogren(anlar.filter { it.bolum != b && it.seri != null }.map { a -> GecisModeli.Ornek(FloatArray(a.seri!!.size) { yargi(a, it, ekAcik) }, a.saskin, a.d.y, (a.d.sure / 4_000).toInt()) }) }
        val suzlu = sinav.map { yol(it, ekAcik, gm[it.bolum]) }; val k2 = kars(if (ekAcik) ekli else eski, suzlu)
        var suzAcik = k2 != null && !k2.red && k2.fark <= SUZ_PAY
        if (ekAcik && suzAcik && kars(eski, suzlu)?.red != false) { ekAcik = false; suzAcik = false }
        val son = if (suzAcik) suzlu else if (ekAcik) ekli else eski
        val y = GecisYolu(kodlar, w, o, s, GecisModeli.ortala(gm), ekAcik, suzAcik, GecisYolu.Olcum(k1?.n ?: 0, k1?.eski ?: 0f, k1?.yeni ?: 0f, k2?.yeni ?: 0f), sinav.indices.associate { sinav[it].d.olay to son[it] })
        // Eldeki model uzun yolu kullanıyorsa bütün yollar da karşılaştırılır. Ondan sonraki yanıtlarda eldeki model olduğu gibi çalıştırılır: onları görmedi.
        val e = onceki?.gecis?.takeIf { it.acik } ?: return Cevap(y, false)
        val ortak = sinav.indices.mapNotNull { i -> val a = sinav[i]; (e.son[a.d.olay] ?: if (a.d.z > onceki.sonuc.z) canli(onceki, a.d.uzun!!) else null)?.let { floatArrayOf(a.d.y, it, son[i]) } }
        return Cevap(y, SeyirEgitimi.karsilastir(ortak)?.red == true)
    }

    /** Modelin, dizi canlı akmış gibi vereceği son yargı. */
    fun canli(m: SeyirModeli, x: List<FloatArray>): Float? {
        var t = Float.NaN; val q = m.gecis?.takeIf { it.suzAcik }?.let { GecisSuzgeci(it.model) }
        for (e in max(Seyir.EN_AZ_T, x.size - SERI + 1)..x.size) { val k = m.karar(x.subList(0, e)) ?: return null; t = if (t.isNaN()) k.l else t + (k.l - t) * 0.5f; q?.adim(k.l, k.saskin.takeIf { it.isFinite() }) }
        return q?.karar(t, x.size) ?: t
    }

    private fun an(m: SeyirModeli, d: Dizi, kodlar: List<GecisAgi>, seri: Boolean): An {
        val x = d.uzun!!; val n = x.size; val b = m.bolumler.getValue(d.grup); val s = Seyir.Alan(Seyir.UZUN_T); val p = Seyir.Alan(GecisAgi.PARCA); val uyeler = m.uyeler(b); val kal = m.kaliplar(x)
        val izler = kodlar.map { GecisIzi(it, x, s, p) }; val oz = izler.map { it.ozellik(n) }
        val bas = if (seri) max(Seyir.EN_AZ_T, n - max(SERI, min(EN_COK_SERI, GecisModeli.kesin((d.sure / 4_000).toInt()) + 30)) + 1) else n
        val q = FloatArray(n - bas + 1) { m.kisa(uyeler, x, kal, bas + it, s) }
        // On dakikalık pencere önceki güne taşabilir.
        val temiz = Arsiv.gunu(d.z) !in kodlar[b].gordu && Arsiv.gunu(d.z - 600_000) !in kodlar[b].gordu
        return An(d, b, oz, q.last(), q.takeIf { seri }, bas, if (!seri) emptyList() else List(q.size) { val e = bas + it; if (e > Seyir.EN_COK_T) izler[b].ozellik(e) else null }, if (seri) FloatArray(q.size) { izler[b].saskin[bas + it - 1] } else FloatArray(0), seri && temiz && d.asil)
    }

    /**
     * Bir bölümün düzeltmesi: üç dakikalık yargının üstüne, düzenli lojistik bağlanım. Düzenin gücü eğitim günlerinin kendi içinde
     * seçilir; hiçbiri düzeltmesiz yargıdan iyi değilse düzeltme sıfır kalır. Dönüş: ağırlık, orta, ölçek.
     */
    private fun ek(l: List<An>, b: Int): Array<FloatArray> {
        val B = GecisIzi.BOY; val f = l.map { it.oz[b] }; val n = max(1, l.size)
        val orta = FloatArray(B) { k -> f.sumOf { it[k].toDouble() }.toFloat() / n }; val olcek = FloatArray(B) { k -> max(0.05f, sqrt(f.sumOf { ((it[k] - orta[k]) * (it[k] - orta[k])).toDouble() }.toFloat() / n)) }
        val sifir = arrayOf(FloatArray(B + 1), orta, olcek)
        val z = f.map { v -> FloatArray(B) { ((v[it] - orta[it]) / olcek[it]).coerceIn(-4f, 4f) } }
        val wd = l.sumOf { (it.d.y * it.d.agirlik).toDouble() }.toFloat(); val wo = l.sumOf { ((1 - it.d.y) * it.d.agirlik).toDouble() }.toFloat(); if (wd <= 0f || wo <= 0f) return sifir
        val a = FloatArray(l.size) { val q = l[it].d; q.agirlik * (q.y * ((wd + wo) / (2 * wd)).coerceIn(0.2f, 5f) + (1 - q.y) * ((wd + wo) / (2 * wo)).coerceIn(0.2f, 5f)) }
        fun puan(w: FloatArray, i: Int): Float { var t = w[B] + l[i].kisa; for (k in 0 until B) t += w[k] * z[i][k]; return t }
        fun kayip(w: FloatArray, i: Int): Float { val p = OdakModeli.sigmoid(puan(w, i)).coerceIn(1e-3f, 1 - 1e-3f); return -a[i] * (l[i].d.y * ln(p) + (1 - l[i].d.y) * ln(1 - p)) }
        fun coz(s: List<Int>, l2: Float): FloatArray { val w = FloatArray(B + 1); val g = FloatArray(B + 1); val m = FloatArray(B + 1); val v = FloatArray(B + 1); val top = s.sumOf { a[it].toDouble() }.toFloat().coerceAtLeast(1e-6f)
            for (t in 1..150) { g.fill(0f); for (i in s) { val e = (OdakModeli.sigmoid(puan(w, i)) - l[i].d.y) * a[i] / top; for (k in 0 until B) g[k] += e * z[i][k]; g[B] += e }
                val b1 = 1 - Math.pow(0.9, t.toDouble()).toFloat(); val b2 = 1 - Math.pow(0.999, t.toDouble()).toFloat()
                for (k in 0..B) { val q = g[k] + l2 * w[k]; m[k] = 0.9f * m[k] + 0.1f * q; v[k] = 0.999f * v[k] + 0.001f * q * q; w[k] -= 0.02f * (m[k] / b1) / (sqrt(v[k] / b2) + 1e-6f) } }
            return w }
        val gruplar = l.map { it.d.grup }.distinct().withIndex().associate { it.value to it.index % 3 }; if (gruplar.size < 3) return sifir
        val hepsi = l.indices.toList(); val olculen = hepsi.filter { l[it].d.asil }; val bos = FloatArray(B + 1); var en = 0f; var enL2 = Float.NaN
        for (l2 in L2) { var kazanc = 0f; for (c in 0 until 3) { val w = coz(hepsi.filter { gruplar[l[it].d.grup] != c }, l2); for (i in olculen) if (gruplar[l[i].d.grup] == c) kazanc += kayip(bos, i) - kayip(w, i) }; if (kazanc > en) { en = kazanc; enL2 = l2 } }
        return if (enL2.isNaN()) sifir else arrayOf(coz(hepsi, enL2), orta, olcek)
    }
}

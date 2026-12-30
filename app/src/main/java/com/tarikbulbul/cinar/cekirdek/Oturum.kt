package com.tarikbulbul.cinar.cekirdek

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Canlı seyir akışı: motorun her akış satırı heceye toplanır, son 10 dakikanın hecesi sırasıyla seyir modeline verilir. cik karardan
 * önce çağrılır (ortam ve olağan burada güncellenir), sonra karardan sonra (arşiv, oturum kaydı). Görüntü içermez.
 */
class SeyirAkisi(private val cik: (z: Long, h: FloatArray) -> Unit) {
    @Volatile var model: SeyirModeli? = null
    private var suzgec: GecisSuzgeci? = null; private var suzgecModeli: SeyirModeli? = null
    var baz: Baz? = null
    var foto: FotoIzi? = null
    /** x: ölçeklenmişi, olağan ya da fotoğraflar değişene dek saklanır. */
    private class Satir(val z: Long, val h: FloatArray) { var x: FloatArray? = null; var baz: Baz? = null; var foto: FotoIzi? = null }
    private val son = ArrayDeque<Satir>()
    var karar: SeyirModeli.Karar? = null; private set
    var kararAni = -1L; private set
    /** Ardışık kararların yumuşatılmışı. Geçiş süzgeci kapısından geçtiyse onunla. */
    var l = Float.NaN; private set
    private var duz = Float.NaN
    /** Karardan sonra: hece, bu hecenin kararı (model yoksa null). Arşiv ve oturum kaydı buradan beslenir. */
    var sonra: ((z: Long, h: FloatArray, k: SeyirModeli.Karar?) -> Unit)? = null
    private val kurucu = HeceKurucu { z, h -> hece(z, h) }

    fun kes() { kurucu.kes(); son.clear(); karar = null; sifirla() }
    private fun sifirla() { l = Float.NaN; duz = Float.NaN; suzgecModeli = null }
    fun satir(z: Long, v: FloatArray, kopuk: Boolean, ekran: Boolean) = kurucu.satir(z, v, kopuk, ekran)

    /** Son dizi, ölçeklenmiş. */
    fun dizi(): List<FloatArray> = son.map { s -> s.x?.takeIf { s.baz === baz && s.foto === foto } ?: Hece.olcekle(s.h, baz, foto).also { s.x = it; s.baz = baz; s.foto = foto } }
    val uzunluk: Int get() = son.size

    private fun hece(z: Long, h: FloatArray) {
        // Yarım dakikadan uzun boşluk diziyi böler: araya giren an bilinmiyor.
        if (son.isNotEmpty() && z - son.last().z > 30_000) { son.clear(); sifirla() }
        son.addLast(Satir(z, h)); while (son.size > Seyir.UZUN_T) son.removeFirst()
        cik(z, h)
        val m = model; val k = m?.karar(dizi())
        if (k != null) { karar = k; kararAni = z; duz = if (duz.isNaN()) k.l else duz + (k.l - duz) * 0.5f
            if (suzgecModeli !== m) { suzgecModeli = m; suzgec = m.gecis?.takeIf { it.suzAcik }?.let { GecisSuzgeci(it.model) } }
            l = suzgec?.let { it.adim(k.l, k.saskin.takeIf { s -> s.isFinite() }); it.karar(duz, son.size) } ?: duz }
        sonra?.invoke(z, h, k)
    }
}

/** Bir dakikanın ayrıntılı kaydı. Puan ve süreler motordan, ölçüler hecelerden. Ölçülmeyen -1 ya da NaN. */
class OturumDakikasi(
    val z: Long, val oturum: Long, val puan: Int, val odakSn: Int, val neden: Int, val isi: Int, val yer: Int, val ortam: Int, val derin: Boolean,
    /** Seyir modelinin ortalama dağılma olasılığı ve belirsizliği, yüzde. */ val seyir: Int, val belirsiz: Int,
    /** En sık örüntü kalıbı, yoksa -1. */ val kalip: Int, val isik: Int,
    /** OLCULER sırasıyla dakikanın ortalamaları. */ val o: FloatArray,
) {
    fun yaz(): String = listOf(z, oturum, puan, odakSn, neden, isi, yer, ortam, if (derin) 1 else 0, seyir, belirsiz, kalip, isik).joinToString(" ") + "|" + o.joinToString(" ")

    companion object {
        fun oku(m: String): OturumDakikasi? = runCatching { val (a, b) = m.split('|'); val p = a.split(' '); val o = b.split(' ').map { it.toFloat() }.toFloatArray()
            if (o.size != OLCULER.size) null else OturumDakikasi(p[0].toLong(), p[1].toLong(), p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toInt(), p[7].toInt(), p[8] == "1", p[9].toInt(), p[10].toInt(), p[11].toInt(), p[12].toInt(), o) }.getOrNull()
        /** Dakikada saklanan ölçüler (hecenin birimleri). */
        val OLCULER = intArrayOf(Hece.BOYUN, Hece.ONE, Hece.YANA, Hece.BY, Hece.BX, Hece.GY, Hece.BAKIS_YAY, Hece.BAKIS_HIZ, Hece.BAS_HIZ, Hece.EL, Hece.BILEK_HIZ,
            Hece.KAPAK, Hece.KIRPMA, Hece.KAPALI, Hece.DISARI, Hece.TELEFON, Hece.YOK, Hece.EKRAN, Hece.YAKIN, Hece.GOVDE)
        val ADLAR = OLCULER.map { Hece.ADLAR[it] }
    }
}

/** Biten oturumun özeti. Oturum: başlat ile durdur arası. derinMs: içindeki derin çalışma bölümü. */
class Oturum(
    val b: Long, val s: Long, val isi: Int, val yer: Int, val ortam: Int, val derinMs: Long, val masadaMs: Long, val odakMs: Long,
    val puan: Int, val p10: Int, val p50: Int, val p90: Int, val dagilma: Int, val toparlanmaMs: Long, val ilkDagilmaDk: Int, val enUzunOdakMs: Long,
    val seyir: Int, val ekranMs: Long, val kisiFarkli: Boolean, val ortamDegisim: Int,
    /** Dağılma bölümleri: başlangıç, süre ms, neden, kalıp. */ val bolumler: List<LongArray>,
    /** Dağılmalardan önce en sık görülen kalıplar. */ val kaliplar: List<Int>,
    /** Oturumun ölçü ortalamaları, OturumDakikasi.OLCULER sırasıyla. */ val olcu: FloatArray,
) {
    val sure: Long get() = s - b
    val dagilmaSaatte: Float get() = if (masadaMs < 600_000) Float.NaN else dagilma / (masadaMs / 3_600_000f)

    fun yaz(): String = listOf(b, s, isi, yer, ortam, derinMs, masadaMs, odakMs, puan, p10, p50, p90, dagilma, toparlanmaMs, ilkDagilmaDk, enUzunOdakMs, seyir, ekranMs, if (kisiFarkli) 1 else 0, ortamDegisim).joinToString(" ") +
        "|" + bolumler.joinToString(";") { it.joinToString(",") } + "|" + kaliplar.joinToString(",") + "|" + olcu.joinToString(" ")

    companion object {
        fun oku(m: String): Oturum? = runCatching { val q = m.split('|'); val p = q[0].split(' ')
            fun l(i: Int) = p[i].toLong()
            fun n(i: Int) = p[i].toInt()
            val olcu = q[3].split(' ').map { it.toFloat() }.toFloatArray()
            if (olcu.size != OturumDakikasi.OLCULER.size) null else Oturum(l(0), l(1), n(2), n(3), n(4), l(5), l(6), l(7), n(8), n(9), n(10), n(11), n(12), l(13), n(14), l(15), n(16), l(17), p[18] == "1", n(19),
                q[1].split(';').filter { it.isNotEmpty() }.map { s -> s.split(',').map { it.toLong() }.toLongArray() }, q[2].split(',').filter { it.isNotEmpty() }.map { it.toInt() }, olcu) }.getOrNull()
    }
}

/** Oturum boyunca dakikaları ve heceleri toplar. Motorun iş parçacığında çağrılır. */
class OturumKaydedici {
    var oturum = 0L; private set
    private val top = FloatArray(Hece.D); private val say = IntArray(Hece.D); private var seyirT = 0f; private var belT = 0f; private var seyirN = 0
    private val kalipSay = IntArray(Oruntu.KMAX)
    private val dakikalar = ArrayList<OturumDakikasi>()
    /** Son 2 dakikanın kalıpları: dağılma anında hangi kalıpların öncülük ettiği. */
    private val sonKaliplar = ArrayDeque<Pair<Long, Int>>()
    private val oncul = IntArray(Oruntu.KMAX)
    var ekranMs = 0L; private set
    private val kimlikler = ArrayList<FloatArray>()

    fun basla(z: Long) { oturum = z; dakikalar.clear(); sifirla(); oncul.fill(0); ekranMs = 0; kimlikler.clear(); sonKaliplar.clear() }
    val suruyor: Boolean get() = oturum > 0
    private fun sifirla() { top.fill(0f); say.fill(0); seyirT = 0f; belT = 0f; seyirN = 0; kalipSay.fill(0) }

    fun hece(z: Long, h: FloatArray, karar: SeyirModeli.Karar?) {
        if (!suruyor) return
        for (k in 0 until Hece.D) if (!h[k].isNaN()) { top[k] += h[k]; say[k]++ }
        if (!h[Hece.EKRAN].isNaN()) ekranMs += (h[Hece.EKRAN] * 4_000).toLong()
        if (karar != null) { seyirT += karar.p; belT += karar.belirsizlik; seyirN++; if (karar.kalip >= 0) { kalipSay[karar.kalip]++; sonKaliplar.addLast(z to karar.kalip) } }
        while (sonKaliplar.isNotEmpty() && z - sonKaliplar.first().first > 120_000) sonKaliplar.removeFirst()
    }

    fun kimlik(o: FloatArray) { if (suruyor && kimlikler.size < 2_000) kimlikler.add(o) }
    fun kimlikOrta(): FloatArray? = Kimlik.orta(kimlikler)

    /** Dağılma başladı: son iki dakikanın kalıpları öncül sayılır. */
    fun dagildi() { for ((_, k) in sonKaliplar.toSet()) if (k in oncul.indices) oncul[k]++ }

    fun dakika(o: DakikaOzeti, isi: Int, yer: Int, ortam: Int, derin: Boolean, isik: Float): OturumDakikasi? {
        if (!suruyor) return null
        val kal = kalipSay.indices.maxByOrNull { kalipSay[it] }?.takeIf { kalipSay[it] > 0 } ?: -1
        val d = OturumDakikasi(o.z, oturum, o.puan, o.odakSn, o.neden, isi, yer, ortam, derin, if (seyirN == 0) -1 else (seyirT / seyirN * 100).roundToInt(), if (seyirN == 0) -1 else (belT / seyirN * 100).roundToInt(), kal, isik.roundToInt(),
            FloatArray(OturumDakikasi.OLCULER.size) { i -> val k = OturumDakikasi.OLCULER[i]; if (say[k] == 0) Float.NaN else top[k] / say[k] })
        dakikalar.add(d); sifirla(); return d
    }

    /**
     * Oturumu kapatır. dilimler: masada/dışarıda aralıkları, odaklar: odak aralıkları (Takip ve motordan), derinMs: içindeki derin çalışma.
     * kisiFarkli: kişi imzası kayıtlı kişiye uymadı.
     */
    fun bitir(s: Long, isi: Int, yer: Int, ortam: Int, dilimler: List<Dilim>, odaklar: List<Dilim>, derinMs: Long, kisiFarkli: Boolean, ortamDegisim: Int, ek: List<OturumDakikasi> = emptyList()): Oturum? {
        if (!suruyor) return null
        val b = oturum; oturum = 0L
        val dk = (ek + dakikalar).filter { it.z in b - 60_000..s }.distinctBy { it.z }
        val m = dilimler.filter { it.t == 'm' }.sumOf { (min(it.s, s) - max(it.b, b)).coerceAtLeast(0) }
        val od = odaklar.filter { it.s > b && it.b < s }.map { Dilim('o', max(it.b, b), min(it.s, s)) }
        val p = dk.map { it.puan }.filter { it >= 0 }.sorted()
        fun q(f: Float) = if (p.isEmpty()) -1 else p[((p.size - 1) * f).toInt()]
        val dg = Analiz.dagilmalar(dilimler.filter { it.s > b }, od, dk.map { Dakika(it.z, it.puan, it.odakSn, 0, it.neden, it.isi) }, b, s)
        // Dağılma bölümleri: odak aralıkları arasında masada geçen ve en az 20 saniyelik boşluklar.
        val bol = ArrayList<LongArray>(); val sirali = od.sortedBy { it.b }
        for (i in 0 until sirali.size - 1) { val a = sirali[i].s; val c = sirali[i + 1].b; if (c - a < 20_000) continue
            val masada = dilimler.any { it.t == 'm' && it.b <= a && it.s >= c }; if (!masada) continue
            val dd = dk.filter { it.z + 60_000 > a && it.z < c }
            val n = dd.map { it.neden }.filter { it >= 0 }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: -1
            val k = dd.map { it.kalip }.filter { it >= 0 }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: -1
            bol.add(longArrayOf(a, c - a, n.toLong(), k.toLong())) }
        val ilk = bol.firstOrNull()?.let { ((it[0] - b) / 60_000).toInt() } ?: -1
        val sy = dk.map { it.seyir }.filter { it >= 0 }
        val olcu = FloatArray(OturumDakikasi.OLCULER.size) { i -> dk.map { it.o[i] }.filter { !it.isNaN() }.let { if (it.isEmpty()) Float.NaN else it.average().toFloat() } }
        val kal = oncul.indices.filter { oncul[it] > 0 }.sortedByDescending { oncul[it] }.take(3)
        return Oturum(b, s, isi, yer, ortam, derinMs, m, od.sumOf { it.sure }, if (p.isEmpty()) -1 else p.average().roundToInt(), q(0.1f), q(0.5f), q(0.9f), dg[0].toInt(),
            if (dg[1] == 0L) -1 else dg[2] / dg[1], ilk, od.maxOfOrNull { it.sure } ?: 0L, if (sy.isEmpty()) -1 else sy.average().roundToInt(), ekranMs, kisiFarkli, ortamDegisim, bol, kal, olcu)
    }
}

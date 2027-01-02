package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Derin ağın etiketsiz alıştırması: [AgEgitimi.onEgit]'in süren hâli. Ağ, kapatılan adımları tahmin eder; kendi tahmini etiket olmaz.
 * Karar vermez, yalnız baştan eğitimin başlangıcı olur.
 *
 * Her bölüm için ayrı ağ vardır: b'nci ağ, b'nci bölümün günlerini etiketsiz olarak da görmez. Yanıtlar, ileri eğitim ve fotoğraflar da girmez:
 * onlar silinince ağın unutması gerekmesin. Süre dilimlerine bölünür, yarıda kalan alıştırma kaldığı yerden sürer.
 */
object OnAlistirma {
    /** Alıştırma için gereken en az etiketsiz an: yaklaşık on saatlik ölçüm. */
    const val EN_AZ_AN = 300
    private const val SURUM = 1
    /** Bir anın bölümünü veren kural ([AgEgitimi.bolumu]). Değişirse artar: eski ağlar sınanacakları günü görmüş olurdu. */
    private const val KURAL = 1
    private const val BOLUM = AgEgitimi.BOLUM; private const val GUN = 86_400_000L
    /** Baştan eğitimin içindeki ön eğitimin kaç katı. */
    private const val KAT = 6
    /** Hedefine varan ağın yeni anlarla sürdürüldüğü hız, ilkine göre. */
    private const val SURDURME = 0.25f
    /** Dosyadan okununca güncelleyici sıfırdan başlar. İlk adımlar küçüktür, oturmuş ağırlıklar savrulmasın. */
    private const val ISINMA = 60
    /** Durma isteğine bu kadar adımda bir bakılır. */
    private const val TUR = 5
    /** Bir hazırlıkta zengin ölçüsü okunan günler ve anlar. */
    private const val DUYU_GUN = 10; private const val DUYU_AN = 1_500; private const val EN_AZ_DUYU = 100
    private const val OLCEK_OMRU = 60 * GUN; /** Ölçekte yeri olan açı. */ private const val YER_AN = 40
    /** Hazırlanan anlar bu kadar kullanılır: sonra yenileri ve başka günlerin zengin ölçüleri girer. */
    private const val VERI_OMRU = 3_600_000L

    /** Baştan eğitimin başlangıç ağları, bölüm başına bir. duyu: girişlerinin zengin ölçeği, hiç görmedilerse null. Değişmez. */
    class Baslangic internal constructor(internal val aglar: List<FloatArray>, internal val duyu: AgDuyuHali?) {
        /** Ağırlıkların izi, hiç sıfır değildir. */
        internal val iz: Long = run { var h = 1125899906842597L; for (w in aglar) for (x in w) { h = (h xor x.toRawBits().toLong()) * 1099511628211L; h = h xor (h ushr 29) }; h or 1L }
    }

    /**
     * Ağlar ve kaldıkları yer. bas: süren hedefin başladığı adım. gordu: hedefe katılan son an. an: bugüne dek katılan anların sayısı; bellek
     * seyrelse de azalmaz. hazir: son varılan hedefteki an sayısı, 0: ağlar daha kullanılamaz.
     */
    class Durum internal constructor(internal val aglar: List<Ag>, adim: Int = 0, internal var bas: Int = 0, hedef: Int = 0, internal var gordu: Long = 0, internal var an: Long = 0, hazir: Long = 0,
        internal var duyu: AgDuyuHali? = null, internal var olcekAn: Int = 0, internal var olcekYer: Int = 0, internal var olcekZ: Long = 0) {
        var adim = adim; internal set
        var hedef = hedef; internal set
        var hazir = hazir; internal set
        val bitti: Boolean get() = adim >= hedef
        /** Süren hedefin ne kadarı bitti, 0-1. */
        val oran: Float get() = if (bitti) 1f else (adim - bas).toFloat() / (hedef - bas)
        internal val isciler = List(BOLUM) { AgEgitimi.OnIsci() }; internal var isinan = 0

        /** Yeterince yeni an geldiyse yeni hedef. bos: [t]'ye kadarki etiketsiz anlar. Dönüş: yapılacak iş var mı. */
        fun hedefle(bos: List<Ani>, t: Long): Boolean {
            val n = bos.size; if (n < EN_AZ_AN || (0 until BOLUM).any { b -> bos.count { AgEgitimi.bolumu(it.z) != b } < AgEgitimi.EN_AZ_ON }) return false
            if (!bitti) return true
            if (gordu > t) gordu = t // saat geri alınmış
            val tam = tamHedef(n); val yeni = bos.count { it.z > gordu }
            if (hedef == 0) { hedef = tam; an = n.toLong() }
            else { if (yeni < max(30, min(n / 10, 200))) return false
                bas = adim; hedef = adim + max(AgEgitimi.ON_ADIM, (tam.toLong() * yeni / n).toInt()); an += yeni }
            gordu = bos.maxOf { it.z }; return true
        }

        /** Hedefe varmış ağlar baştan eğitimin başlangıcı olabilir. Sonraki dilimler verilen kopyayı değiştirmez. */
        fun baslangic(): Baslangic? = if (hazir == 0L) null else Baslangic(aglar.map { it.w.copyOf() }, duyu)

        fun yaz(): ByteArray { val b = ByteArrayOutputStream(); val c = DataOutputStream(b); for (x in intArrayOf(SURUM, BOLUM, KURAL, Ag.BOY, adim, bas, hedef, olcekAn, olcekYer)) c.writeInt(x); for (x in longArrayOf(gordu, an, hazir, olcekZ)) c.writeLong(x)
            for (a in aglar) for (x in a.w) c.writeFloat(x); c.writeBoolean(duyu != null); duyu?.yaz(c); return b.toByteArray() }
    }

    fun yeni(): Durum = Durum(List(BOLUM) { Ag.kur(AgEgitimi.ON_TOHUM) })

    /** Başka sürümün, bölüm kuralının ya da ağ boyunun dosyası açılmaz: alıştırma baştan başlar. */
    fun oku(m: ByteArray): Durum? = try {
        val c = DataInputStream(ByteArrayInputStream(m)); for (x in intArrayOf(SURUM, BOLUM, KURAL, Ag.BOY)) require(c.readInt() == x)
        val s = IntArray(5) { c.readInt() }; val u = LongArray(4) { c.readLong() }; val a = List(BOLUM) { Ag(FloatArray(Ag.BOY) { c.readFloat().also { x -> require(x.isFinite()) } }) }
        require(s[1] in 0..s[0] && s[0] >= 0); Durum(a, s[0], s[1], s[2], u[0], u[1], u[2], if (c.readBoolean()) AgDuyuHali.oku(c) else null, s[3], s[4], u[3])
    } catch (e: Exception) { null }

    private fun tamHedef(n: Int) = max(AgEgitimi.ON_ADIM, KAT * AgEgitimi.onAdim(n * (BOLUM - 1) / BOLUM, 0f))

    /** Dilimlerin ortak verisi. Bellekte durur, hedefe varınca bırakılır. */
    class Veri internal constructor(private val z: Long, internal val parcalar: List<List<AgEgitimi.Parca>>, internal val kr: AgEgitimi.Kurucu) { fun taze(t: Long) = t - z in 0..VERI_OMRU }

    /**
     * Alıştırmanın okuyacağı anlar. Zengin ölçüler her hazırlıkta rastgele birkaç günden okunur. Ölçekleri yalnız etiketsiz anlardan çıkar; anlar
     * iki katına çıkınca, yeni bir açı yerleşince ya da eskiyince yenilenir. Yenilenen ölçekle hedefe yeniden varılana dek ağlar kullanılmaz.
     * Dönüş null: durduruldu.
     */
    fun hazirla(d: Durum, bos: List<Ani>, t: Long, kaynak: AgDuyu.Kaynak, durdu: () -> Boolean): Veri? {
        val p = bos.map { AgEgitimi.Parca(it, it.isi, it.yer, emptySet(), it.z) }; val m = HashMap<AgDuyu.Istek, AgDuyu>(); var n = 0
        for (g in p.groupBy { it.son / GUN }.toSortedMap().values.shuffled(Random(d.adim + 1)).take(DUYU_GUN)) { if (durdu()) return null; if (n >= DUYU_AN) break; n += g.size; m.putAll(kaynak.al(emptyList(), g.map { it.istek }, t)) }
        val yer = bos.groupingBy { it.isi to it.yer }.eachCount().count { it.value >= YER_AN }; val eski = d.duyu
        if (m.size >= EN_AZ_DUYU && (eski == null || bos.size >= 2 * d.olcekAn || yer > d.olcekYer || t - d.olcekZ !in 0..OLCEK_OMRU)) {
            d.duyu = AgDuyuHali.kur(m.toList()); d.olcekAn = bos.size; d.olcekYer = yer; d.olcekZ = t
            // Ölçek hiç yokken zengin kanallar sıfırdı, ağırlıkları da sıfırdır: ağlar ilk ölçekle olduğu gibi kullanılır.
            if (eski != null) { d.hazir = 0; d.bas = d.adim; d.hedef = d.adim + tamHedef(bos.size) } }
        d.duyu?.let { h -> for (q in p) m[q.istek]?.let { q.duyu = h.kanallar(it, q.isi, q.yer) } }
        val (baglamlar, genel) = AgEgitimi.olaganHal(bos.groupBy { it.isi to it.yer })
        return Veri(t, List(BOLUM) { b -> p.filter { AgEgitimi.bolumu(it.son) != b } }, AgEgitimi.Kurucu(baglamlar, genel, emptyMap()))
    }

    /** son ([System.nanoTime]) gelene, hedefe varılana ya da durdurulana dek çalışır. Ağlar eşit adım atar. Dönüş: ağlar sağlam mı. */
    fun calis(d: Durum, v: Veri, isParcacigi: Int, son: Long, ilerle: (Float) -> Unit, durdu: () -> Boolean): Boolean {
        val havuz = Executors.newFixedThreadPool(isParcacigi.coerceIn(1, BOLUM)) { Thread(it, "on").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
        try {
            val r = List(BOLUM) { java.util.Random(d.adim * 31L + it) }; val tepe = if (d.bas == 0) 1f else SURDURME
            while (!d.bitti && !durdu() && System.nanoTime() < son) { val n = min(TUR, d.hedef - d.adim)
                havuz.invokeAll(List(BOLUM) { b -> Callable { val p = v.parcalar[b]
                    for (i in 0 until n) { val a = d.adim + i - d.bas
                        d.isciler[b].adim(d.aglar[b], r[b], tepe * min(1f, (d.isinan + i + 1f) / ISINMA) * AgEgitimi.onHiz(a, d.hedef - d.bas)) { v.kr.x(p[r[b].nextInt(p.size)], 0, b) } } } }).forEach { it.get() }
                d.adim += n; d.isinan += n; ilerle(d.oran) }
        } finally { havuz.shutdownNow() }
        if (d.bitti) d.hazir = d.an
        return d.aglar.all { a -> a.w.all { it.isFinite() } }
    }
}

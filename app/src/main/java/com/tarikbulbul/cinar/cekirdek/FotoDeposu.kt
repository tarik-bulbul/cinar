package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import kotlin.math.max
import kotlin.math.min

/** Uzaklığın karesi, esik'i geçince yarıda kesilir ve Float.MAX_VALUE döner. a, ao'dan başlar. Bilinmeyen ölçü farka katılmaz. */
internal fun yakinlik2(a: FloatArray, ao: Int, b: FloatArray, esik: Float): Float {
    var t = 0f; var i = 0
    while (i < Kare.ADET) {
        val s = i + 5
        while (i < s) { val d = a[ao + i] - b[i]; if (!d.isNaN()) t += d * d; i++ }
        if (t > esik) return Float.MAX_VALUE
    }
    return t
}

/**
 * Kalabalık bir kümenin en çok k gerçek örneği. Sığdığı sürece hepsi durur. Sığmayınca birbirine en yakınlar birleşir: her örneğin
 * en çok [yaricap2] uzağında bir temsilci kalır, seyrek duruş kaybolmaz. Ekleme O(k)'dir. Ölçüleri eksik kare, eksiksiz kareyi temsil etmez.
 */
internal class Temsilciler(private val k: Int) {
    val z = ArrayList<FloatArray>(); private val no = ArrayList<Int>(); var yaricap2 = 0f
        private set
    private var son = 0

    private fun kapsar(p: FloatArray, a: FloatArray, ao: Int): Boolean {
        if (yakinlik2(a, ao, p, yaricap2) == Float.MAX_VALUE) return false
        for (i in 0 until Kare.ADET) if (p[i].isNaN() != a[ao + i].isNaN()) return false
        return true
    }

    fun ekle(a: FloatArray, ao: Int, kimlik: Int) {
        if (yaricap2 > 0f) {
            if (son < z.size && kapsar(z[son], a, ao)) return
            for (i in z.indices) if (kapsar(z[i], a, ao)) { son = i; return }
        }
        z.add(a.copyOfRange(ao, ao + Kare.ADET)); no.add(kimlik)
        while (z.size > k) seyrelt()
    }

    private fun seyrelt() {
        yaricap2 = if (yaricap2 == 0f) ILK else yaricap2 * 2; son = 0
        val e = ArrayList(z); val n = ArrayList(no); z.clear(); no.clear()
        for (i in e.indices) if (z.none { kapsar(it, e[i], 0) }) { z.add(e[i]); no.add(n[i]) }
    }

    /** Dönüş: temsilci çıktı ve temsil ettikleri açıkta kalmış olabilir. */
    fun cikar(kimlik: Int): Boolean { val i = no.indexOf(kimlik); if (i < 0) return false; z.removeAt(i); no.removeAt(i); son = 0; return yaricap2 > 0f }

    fun enYakin2(b: FloatArray, sinir: Float): Float { var e = Float.MAX_VALUE; for (p in z) { val d = yakinlik2(p, 0, b, min(e, sinir)); if (d < e) e = d }; return e }

    private companion object { const val ILK = 0.2f }
}

/**
 * Bir işin bir kamera açısındaki fotoğraf etiketleri. Görüntü değil, yalnız ölçüler. Fotoğraf seyreltilmez: kullanıcının verdiği
 * her etiket durur. Yer, kare başına yüz bayt dolayındadır. Ölçüler sayfalarda tutulur ki eğitim, kopya çıkarmadan okuyabilsin.
 */
class FotoKumesi {
    /** Fotoğrafın saklanan hâli. z ve durus değiştirilmez. */
    class Foto(val no: Int, val z: FloatArray, val durus: FloatArray?, val dagilma: Boolean, val bilincli: Boolean, val eski: Boolean, val ayri: Boolean, val an: Long, val seri: Int, val adet: Int, val once: Int) {
        /** Aynı anın yinelenen etiketi ağırlığı en çok üçe çıkarır. */
        val tekrar: Int get() = min(adet, 3)
        fun blok() = Blok(if (dagilma) Blok.Tur.FOTO_KOTU else Blok.Tur.FOTO_IYI, 0, null, null, null, null, null, durus, bilincli, tekrar, 1, 0, an, listOf(z)).also { it.fotoNo = no }
    }

    private val z = ArrayList<FloatArray>(); private val durus = ArrayList<FloatArray>()
    private var no = IntArray(0); private var an = LongArray(0); private var seri = IntArray(0); private var adet = IntArray(0); private var once = IntArray(0); private var bayrak = ByteArray(0)
    private var n = 0; private var sonNo = 0
    private val temsil = arrayOf(Temsilciler(TEMSIL), Temsilciler(TEMSIL)); private val temsilEski = BooleanArray(2)
    private val sayi = IntArray(4)                 // odak, dağılma, ayrılmış odak, ayrılmış dağılma
    private val gosterilen = IntArray(2)
    private class Islem(val no: Int, val yeni: Boolean, val an: Long, val ayrilan: IntArray)
    private val yigin = ArrayDeque<Islem>()
    /** Dosyaya daha yazılmamış fotoğraflar. */
    internal val kirli = LinkedHashSet<Int>()
    internal var dosyaKaydi = 0; internal var diskNo = 0; internal var yer: Pair<Int, Int>? = null

    /** Her değişiklikte artar. */
    @Volatile var surum = 0
        private set
    /** Eğitime giren fotoğraf sayıları. Birbirinden ayrılamayacak kadar benzeyenler tek kayıtta sayılır. */
    val odak: Int @Synchronized get() = sayi[0]
    val dagilma: Int @Synchronized get() = sayi[1]
    /** Kullanıcının verdiği etiket sayısı. */
    val odakEtiketi: Int @Synchronized get() = gosterilen[0]
    val dagilmaEtiketi: Int @Synchronized get() = gosterilen[1]
    /** Çeliştiği için eğitim dışında duranlar. */
    val ayrilan: Int @Synchronized get() = sayi[2] + sayi[3]
    val bos: Boolean @Synchronized get() = sayi[0] + sayi[1] == 0
    val toplam: Int @Synchronized get() = sayi.sum()

    private fun yan(b: Byte) = b.toInt() and DAGILMA
    private fun canli(i: Int) = bayrak[i].toInt() and (OLU or AYRI) == 0
    private fun sira(k: Int): Int { val i = java.util.Arrays.binarySearch(no, 0, n, k); return if (i >= 0 && bayrak[i].toInt() and OLU == 0) i else -1 }
    private fun say(i: Int, yon: Int) { val b = bayrak[i].toInt(); val y = b and DAGILMA; if (b and AYRI != 0) sayi[2 + y] += yon else { sayi[y] += yon; gosterilen[y] += yon * adet[i] } }

    private fun buyu(k: Int) { if (k <= no.size) return; val b = max(k, max(256, no.size * 3 / 2)); no = no.copyOf(b); an = an.copyOf(b); seri = seri.copyOf(b); adet = adet.copyOf(b); once = once.copyOf(b); bayrak = bayrak.copyOf(b) }

    private fun koy(k: Int, v: FloatArray, vo: Int, d: FloatArray?, dOf: Int, b: Int, t: Long, s: Int, a: Int, o: Int) {
        val i = n; buyu(i + 1); if (i and SAYFA_M == 0) { z.add(FloatArray(SAYFA * Kare.ADET)); durus.add(FloatArray(SAYFA * 4)) }
        System.arraycopy(v, vo, z[i shr SAYFA_B], (i and SAYFA_M) * Kare.ADET, Kare.ADET)
        val q = durus[i shr SAYFA_B]; val qo = (i and SAYFA_M) * 4; if (d == null) q.fill(Float.NaN, qo, qo + 4) else System.arraycopy(d, dOf, q, qo, 4)
        no[i] = k; bayrak[i] = b.toByte(); an[i] = t; seri[i] = s; adet[i] = max(1, a); once[i] = o; n++; sonNo = max(sonNo, k)
        say(i, 1); if (!okunuyor && canli(i)) temsil[b and DAGILMA].ekle(v, vo, k)
    }

    /**
     * Kullanıcının etiketi. Dönüş: fotoğrafın numarası; bilinen bir anın aynısıysa 0, yalnız sayacı artar. Son söz kullanıcınındır:
     * aynı an için eski ters etiket silinmez ama eğitimden ayrılır. seri: seri çekimin numarası, tek çekimde 0. Seride her kare ayrı durur
     * ve çelişen kare eskiyi değil kendini ayırır (ayri), kararı sonda kullanıcı verir. once: önünde duran öteki örneklerin sayısı.
     */
    @Synchronized
    fun ekle(v: FloatArray, d: FloatArray?, kotu: Boolean, emin: Boolean, t: Long, seri: Int = 0, ayri: Boolean = false, once: Int = 0): Int {
        surum++
        val y = if (kotu) DAGILMA else 0
        if (seri == 0) {
            val a = tersleriAyir(v, y)
            for (i in 0 until n) if (canli(i) && yan(bayrak[i]) == y && uzak(i, v, AYNI2) < AYNI2) { yigin.addLast(Islem(no[i], false, an[i], a)); say(i, -1); adet[i]++; an[i] = t; say(i, 1); kirli.add(no[i]); return 0 }
            koy(++sonNo, v, 0, d, 0, y or if (emin) BILINCLI else 0, t, 0, 1, once); yigin.addLast(Islem(sonNo, true, 0, a))
        } else { koy(++sonNo, v, 0, d, 0, y or (if (emin) BILINCLI else 0) or if (ayri) AYRI else 0, t, seri, 1, once); yigin.addLast(Islem(sonNo, true, 0, BOS)) }
        kirli.add(sonNo)
        return sonNo
    }

    /** Aynı ana verilmiş ters etiketler eğitimden ayrılır. */
    private fun tersleriAyir(v: FloatArray, y: Int): IntArray {
        var a = BOS
        for (i in 0 until n) if (canli(i) && yan(bayrak[i]) != y && uzak(i, v, FOTO_AYNI2) < FOTO_AYNI2) { ayirSira(i, true); a += no[i] }
        return a
    }

    private fun uzak(i: Int, v: FloatArray, esik: Float) = yakinlik2(z[i shr SAYFA_B], (i and SAYFA_M) * Kare.ADET, v, esik)
    private fun olcu(i: Int): FloatArray = ((i and SAYFA_M) * Kare.ADET).let { z[i shr SAYFA_B].copyOfRange(it, it + Kare.ADET) }

    private fun temsildenCikar(i: Int) { val y = yan(bayrak[i]); if (temsil[y].cikar(no[i])) temsilEski[y] = true }
    private fun ayirSira(i: Int, ayri: Boolean) {
        if (bayrak[i].toInt() and AYRI != 0 == ayri) return
        if (ayri) temsildenCikar(i)
        say(i, -1); bayrak[i] = (if (ayri) bayrak[i].toInt() or AYRI else bayrak[i].toInt() and AYRI.inv()).toByte(); say(i, 1); kirli.add(no[i]); surum++
        if (!ayri) temsil[yan(bayrak[i])].ekle(z[i shr SAYFA_B], (i and SAYFA_M) * Kare.ADET, no[i])
    }
    private fun silSira(i: Int) { if (canli(i)) temsildenCikar(i); say(i, -1); bayrak[i] = (bayrak[i].toInt() or OLU).toByte(); kirli.add(no[i]); surum++ }

    @Synchronized fun sil(k: Int): Boolean { val i = sira(k); if (i < 0) return false; silSira(i); return true }

    /** Seride çelişip ayrılmış fotoğraf eğitime alınır. Kullanıcı bunu bile bile söyledi: aynı anın ters etiketleri ayrılır. */
    @Synchronized fun kat(k: Int) { val i = sira(k); if (i < 0) return; tersleriAyir(olcu(i), yan(bayrak[i])); ayirSira(i, false) }

    /** Son etiketi geri alır. Onun yüzünden ayrılmış olanlar geri gelir. */
    @Synchronized
    fun geriAl(): Boolean {
        while (yigin.isNotEmpty()) {
            val q = yigin.removeLast(); val i = sira(q.no); if (i < 0) continue
            if (q.yeni) silSira(i) else { say(i, -1); adet[i] = max(1, adet[i] - 1); an[i] = q.an; say(i, 1); kirli.add(q.no); surum++ }
            for (k in q.ayrilan) sira(k).let { if (it >= 0) ayirSira(it, false) }
            return true
        }
        var e = -1; for (i in 0 until n) if (bayrak[i].toInt() and OLU == 0 && (e < 0 || an[i] >= an[e])) e = i
        if (e < 0) return false
        silSira(e); return true
    }

    @Synchronized
    fun hepsiniSil() {
        z.clear(); durus.clear(); n = 0; sayi.fill(0); gosterilen.fill(0); for (y in 0..1) { temsil[y] = Temsilciler(TEMSIL); temsilEski[y] = false }
        no = IntArray(0); an = LongArray(0); seri = IntArray(0); adet = IntArray(0); once = IntArray(0); bayrak = ByteArray(0)
        yigin.clear(); kirli.clear(); silindi = true; surum++
    }
    /** Dosyadaki kayıtların da gitmesi gerekiyor. */
    internal var silindi = false

    /** Hiza düzeltildi: bas'tan sonra çekilenler de aynı kadar kayar. Dönüş: değişen var mı. */
    @Synchronized
    fun kaydir(bas: Long, u: Int, dx: Float, dy: Float): Boolean {
        var d = false; val kopya = HashSet<Int>()
        for (i in 0 until n) if (an[i] >= bas && bayrak[i].toInt() and OLU == 0) {
            // Süren eğitim eski sayfayı okuyor olabilir.
            val s = i shr SAYFA_B; if (kopya.add(s)) z[s] = z[s].copyOf()
            val v = olcu(i); if (canli(i)) temsildenCikar(i)
            Kare.kaydir(v, u, dx, dy); System.arraycopy(v, 0, z[s], (i and SAYFA_M) * Kare.ADET, Kare.ADET)
            if (canli(i)) temsil[yan(bayrak[i])].ekle(v, 0, no[i]); kirli.add(no[i]); d = true
        }
        if (d) surum++
        return d
    }

    /** Bu etikette, kareye esik'ten yakın fotoğraf var mı. */
    @Synchronized fun yakinVar(v: FloatArray, kotu: Boolean, esik: Float): Boolean { val y = if (kotu) DAGILMA else 0; for (i in n - 1 downTo 0) if (canli(i) && yan(bayrak[i]) == y && uzak(i, v, esik) < esik) return true; return false }

    /** En çok [TEMSIL] fotoğraf, birbirinden farklı duruşları koruyarak. Fotoğraf azsa hepsi. */
    @Synchronized fun temsil(kotu: Boolean): List<FloatArray> { val y = if (kotu) DAGILMA else 0; if (temsilEski[y] && n <= KUCUK) temsilKur(y); return temsil[y].z.toList() }
    /** En yakın temsilcinin uzaklığı. sinir'dan uzaksa Float.MAX_VALUE. Canlı yolda sabit süreli. */
    @Synchronized fun enYakin2(v: FloatArray, kotu: Boolean, sinir: Float): Float = temsil[if (kotu) DAGILMA else 0].enYakin2(v, sinir)

    private fun temsilKur(y: Int) { val t = Temsilciler(TEMSIL); for (i in 0 until n) if (canli(i) && yan(bayrak[i]) == y) t.ekle(z[i shr SAYFA_B], (i and SAYFA_M) * Kare.ADET, no[i]); temsil[y] = t; temsilEski[y] = false }
    /** Silinen temsilcilerin yeri doldurulur. Eğitimin iş parçacığında çağrılır, hesap kilit dışındadır. */
    fun temsilYenile() {
        for (y in 0..1) {
            val s = surum; if (!synchronized(this) { temsilEski[y] }) continue
            val k = kesit(); val t = Temsilciler(TEMSIL)
            for (i in 0 until k.n) if (k.dagilma(i) == (y == DAGILMA)) t.ekle(k.sayfa(i), k.yer(i), k.no(i))
            synchronized(this) { if (surum == s) { temsil[y] = t; temsilEski[y] = false; surum++ } }
        }
    }

    @Synchronized internal fun foto(k: Int): Foto? { val i = java.util.Arrays.binarySearch(no, 0, n, k); return if (i < 0 || bayrak[i].toInt() and OLU != 0) null else fotoSira(i) }
    private fun fotoSira(i: Int): Foto { val b = bayrak[i].toInt(); val q = (i and SAYFA_M) * 4; val d = durus[i shr SAYFA_B]
        return Foto(no[i], olcu(i), if (d[q].isNaN()) null else d.copyOfRange(q, q + 4), b and DAGILMA != 0, b and BILINCLI != 0, b and ESKI != 0, b and AYRI != 0, an[i], seri[i], adet[i], once[i]) }
    /** Ayrılmışlar dahil bütün fotoğraflar, verildikleri sırayla. */
    @Synchronized fun hepsi(): List<Foto> = (0 until n).filter { bayrak[it].toInt() and OLU == 0 }.map(::fotoSira)
    @Synchronized internal fun canliNolar(): IntArray { var c = 0; val a = IntArray(n); for (i in 0 until n) if (bayrak[i].toInt() and OLU == 0) a[c++] = no[i]; return a.copyOf(c) }

    /** Dosyada karşılığı daha olmayanlar, sırayla. */
    @Synchronized fun yazilmayan(): List<Foto> = if (kirli.isEmpty()) emptyList() else kirli.filter { it > diskNo }.sorted().mapNotNull(::foto)

    /** 4.8'in metnindeki fotoğraf etiketi olduğu gibi alınır. */
    @Synchronized
    fun eskiden(b: Blok, once: Int) { surum++; koy(++sonNo, b.kareler!![0], 0, b.durus?.takeIf { !it[0].isNaN() }, 0, (if (b.dagilma) DAGILMA else 0) or (if (b.bilincli) BILINCLI else 0) or ESKI, b.son, 0, b.tekrar, once); kirli.add(sonNo) }

    // Dosyadan okurken: aynı numaranın sonuncusu geçerlidir. Temsilciler en sonda, bir kez kurulur.
    private var okunuyor = false
    internal fun gecti(k: Int) = k <= sonNo && java.util.Arrays.binarySearch(no, 0, n, k) < 0
    internal fun yeniNo() = sonNo + 1
    /** Dosyasından silinmiş olanlar dahil hiç kayıt okunmadı. */
    internal val sonKayitYok get() = sonNo == 0
    internal fun okuSil(k: Int) { val i = sira(k); if (i >= 0) { say(i, -1); bayrak[i] = (bayrak[i].toInt() or OLU).toByte() }; sonNo = max(sonNo, k) }
    internal fun oku(k: Int, v: FloatArray, d: FloatArray?, b: Int, t: Long, s: Int, a: Int, o: Int) {
        okunuyor = true; val q = b and (DAGILMA or BILINCLI or ESKI or AYRI); val i = java.util.Arrays.binarySearch(no, 0, n, k)
        if (i < 0) { koy(k, v, 0, d, 0, q, t, s, a, o); return }
        if (bayrak[i].toInt() and OLU == 0) say(i, -1)
        System.arraycopy(v, 0, z[i shr SAYFA_B], (i and SAYFA_M) * Kare.ADET, Kare.ADET); val w = durus[i shr SAYFA_B]; val wo = (i and SAYFA_M) * 4
        if (d == null) w.fill(Float.NaN, wo, wo + 4) else System.arraycopy(d, 0, w, wo, 4)
        bayrak[i] = q.toByte(); an[i] = t; seri[i] = s; adet[i] = max(1, a); once[i] = o; say(i, 1)
    }
    internal fun okundu() { okunuyor = false; diskNo = sonNo; for (y in 0..1) temsilKur(y) }

    /** Öteki kümede olup burada olmayanlar eklenir. Dönüş: eklenen sayısı. */
    fun katil(b: FotoKumesi): Int {
        if (b === this) return 0
        val l = b.hepsi(); if (l.isEmpty()) return 0
        return synchronized(this) {
            val bilinen = HashSet<Long>(); fun iz(z: FloatArray, t: Long, y: Int) = (t * 31 + z.contentHashCode()) * 31 + y
            for (i in 0 until n) if (bayrak[i].toInt() and OLU == 0) bilinen.add(iz(olcu(i), an[i], yan(bayrak[i])))
            var c = 0
            for (f in l) if (bilinen.add(iz(f.z, f.an, if (f.dagilma) DAGILMA else 0))) {
                koy(++sonNo, f.z, 0, f.durus, 0, (if (f.dagilma) DAGILMA else 0) or (if (f.bilincli) BILINCLI else 0) or (if (f.eski) ESKI else 0) or (if (f.ayri) AYRI else 0), f.an, f.seri, f.adet, f.once); kirli.add(sonNo); c++
            }
            if (c > 0) surum++
            c
        }
    }

    /** Eğitimin gördüğü an: ölçü sayfaları ortaktır, yalnız kısa diziler kopyalanır. Ayrılmış ve silinmiş olanlar yoktur. */
    @Synchronized
    fun kesit(): Kesit { var c = 0; val s = IntArray(sayi[0] + sayi[1]); for (i in 0 until n) if (canli(i)) s[c++] = i
        return Kesit(s, z.toTypedArray(), durus.toTypedArray(), no.copyOf(n), bayrak.copyOf(n), an.copyOf(n), seri.copyOf(n), adet.copyOf(n), once.copyOf(n)) }

    class Kesit internal constructor(private val s: IntArray, private val z: Array<FloatArray>, private val durus: Array<FloatArray>, private val no: IntArray, private val bayrak: ByteArray, private val an: LongArray, private val seri: IntArray, private val adet: IntArray, private val once: IntArray) {
        val n: Int get() = s.size
        internal fun sayfa(i: Int) = z[s[i] shr SAYFA_B]
        internal fun yer(i: Int) = (s[i] and SAYFA_M) * Kare.ADET
        internal fun no(i: Int) = no[s[i]]
        fun dagilma(i: Int) = bayrak[s[i]].toInt() and DAGILMA != 0
        fun tekrar(i: Int) = min(adet[s[i]], 3)
        fun once(i: Int) = once[s[i]]
        fun oku(i: Int, v: FloatArray) { System.arraycopy(sayfa(i), yer(i), v, 0, Kare.ADET) }
        fun uzaklik2(i: Int, v: FloatArray, esik: Float) = yakinlik2(sayfa(i), yer(i), v, esik)
        /** Bu numaralar olmadan. */
        fun haric(nolar: Set<Int>) = Kesit(s.filter { no[it] !in nolar }.toIntArray(), z, durus, no, bayrak, an, seri, adet, once)
        val dagilmaSayisi: Int by lazy { (0 until n).count { dagilma(it) } }
        fun blok(i: Int): Blok { val v = FloatArray(Kare.ADET); oku(i, v); val b = bayrak[s[i]].toInt(); val q = (s[i] and SAYFA_M) * 4; val d = durus[s[i] shr SAYFA_B]
            return Blok(if (b and DAGILMA != 0) Blok.Tur.FOTO_KOTU else Blok.Tur.FOTO_IYI, 0, null, null, null, null, null, if (d[q].isNaN()) null else d.copyOfRange(q, q + 4), b and BILINCLI != 0, tekrar(i), 1, 0, an[s[i]], listOf(v)).also { it.fotoNo = no(i) } }

        /**
         * Sınamada birlikte saklanacak fotoğraflar: aynı seri, ya da aralarında beş dakikadan az geçenler. Birbirinin aynısı kareler
         * sınamanın iki yanına düşmez. Hepsi 4.8'den kalmaysa null: o fotoğraflar 4.8'deki gibi tek tek bölünür.
         */
        fun gruplar(): IntArray? {
            if (s.all { bayrak[it].toInt() and ESKI != 0 }) return null
            val sirali = (0 until n).sortedBy { an[s[it]] }; val g = IntArray(n); var k = -1; var once = Long.MIN_VALUE / 2; val seriler = HashMap<Int, Int>()
            for (i in sirali) { val q = s[i]; val r = if (seri[q] != 0) seriler[seri[q]] else null
                if (r != null) g[i] = r else { if (an[q] - once >= GRUP_ARASI) k++; g[i] = k; if (seri[q] != 0) seriler[seri[q]] = k }
                once = max(once, an[q]) }
            return g
        }
    }

    internal companion object {
        const val DAGILMA = 1; const val BILINCLI = 2; const val ESKI = 4; const val AYRI = 8; const val OLU = 64
        const val SAYFA_B = 10; const val SAYFA = 1 shl SAYFA_B; const val SAYFA_M = SAYFA - 1
        const val TEMSIL = 1_000; private const val KUCUK = 4_000
        /** Bundan yakın iki fotoğraf aynı andır. */
        const val FOTO_AYNI2 = 1.5f; private const val AYNI2 = FOTO_AYNI2 / 4
        private const val GRUP_ARASI = 5 * 60_000L
        private val BOS = IntArray(0)
    }
}

/**
 * Fotoğraf ölçülerinin dosyaları, (iş, açı) başına bir tane: f_iş_açı. Eklemelidir: yeni etiket sona yazılır, bütün dosya yeniden yazılmaz.
 *
 * Başlık 16 bayt, ardından 128 baytlık kayıtlar. Her kaydın kendi sağlaması vardır: yarım kalan son kayıt ya da ortadaki bozuk kayıt
 * yalnız kendini yitirir. Aynı numaranın sonuncusu geçerlidir; silme de bir kayıttır. Silinenler çoğalınca dosya, yenisi güvenle
 * yazıldıktan sonra değiştirilir.
 */
class FotoDeposu(private val kok: File) {
    init { kok.mkdirs() }

    /** Aynı fotoğraflar bellekte iki ayrı kümede durmaz, yoksa biri ötekinin yazdığını ezerdi. */
    private val acik = HashMap<Pair<Int, Int>, WeakReference<FotoKumesi>>()
    private var tutulan: List<FotoKumesi> = emptyList()

    private fun dosya(y: Pair<Int, Int>) = File(kok, "f_${y.first}_${y.second}")

    @Synchronized
    fun al(isi: Int, yer: Int): FotoKumesi { val y = isi to yer
        acik[y]?.get()?.let { if (it.yer == y) return it }
        val k = oku(dosya(y)) ?: FotoKumesi().also { it.dosyaKaydi = OKUNAMAZ }
        k.yer = y; acik[y] = WeakReference(k)
        return k
    }

    /** Bu açıların fotoğrafları önceden okunur ve bellekte tutulur. Kendi iş parçacığında çağrılır. */
    fun hazirla(l: List<Pair<Int, Int>>) { val k = l.filter { dosya(it).exists() }.map { al(it.first, it.second) }; synchronized(this) { tutulan = k } }

    /** Yazılmamış değişiklikleri dosyaya ekler. false: yazılamadı, değişiklikler kümede bekler. */
    @Synchronized
    fun yaz(isi: Int, yer: Int, k: FotoKumesi): Boolean { val y = isi to yer
        synchronized(k) {
            val f = dosya(y)
            if (k.yer != y || acik[y]?.get() !== k) {
                // Küme bu dosyadan gelmedi. Dosyada fotoğraf varsa onlar da kalır.
                if (k.toplam == 0 && k.yer == null && acik[y]?.get() == null) { if (f.exists()) return true }
                val o = al(isi, yer); if (o.dosyaKaydi == OKUNAMAZ) return false
                if (o !== k) k.katil(o)
                k.yer = y; k.dosyaKaydi = -1; acik[y] = WeakReference(k)
            }
            if (k.dosyaKaydi == OKUNAMAZ) return false
            if (k.silindi) { if (f.exists() && !f.delete()) return false; k.silindi = false; k.dosyaKaydi = 0; k.diskNo = 0 }
            if (k.kirli.isEmpty() && k.dosyaKaydi >= 0) return true
            if (k.toplam == 0 && k.dosyaKaydi <= 0) { k.kirli.clear(); k.dosyaKaydi = 0; return !f.exists() || f.delete() }
            // Dosya beklenen boyda değilse (dışarıdan değişti, silindi) ekleme yapılmaz, bütünü yazılır.
            val beklenen = BASLIK + k.dosyaKaydi.toLong() * KAYIT
            val olur = if (k.dosyaKaydi <= 0 || f.length() < beklenen || k.dosyaKaydi > 1_000 + 2 * k.toplam) butun(f, k) else sonuna(f, k, beklenen)
            if (olur) k.kirli.clear()
            return olur
        }
    }

    private fun sonuna(f: File, k: FotoKumesi, bas: Long): Boolean = try {
        val b = ByteBuffer.allocate(k.kirli.size * KAYIT).order(ByteOrder.LITTLE_ENDIAN); val c = CRC32()
        for (no in k.kirli) kayit(b, c, no, k.foto(no))
        RandomAccessFile(f, "rw").use { r -> r.setLength(bas); r.seek(bas); r.write(b.array()); if (k.kirli.size > 1) r.fd.sync() }
        k.dosyaKaydi += k.kirli.size; k.diskNo = max(k.diskNo, k.kirli.max()); true
    } catch (e: Exception) { false }

    private fun butun(f: File, k: FotoKumesi): Boolean { val g = File(f.path + ".yeni")
        return try {
            val nolar = k.canliNolar(); val c = CRC32()
            java.io.FileOutputStream(g).use { o -> o.write(baslik())
                val b = ByteBuffer.allocate(512 * KAYIT).order(ByteOrder.LITTLE_ENDIAN)
                for (no in nolar) { kayit(b, c, no, k.foto(no)); if (!b.hasRemaining()) { o.write(b.array()); b.clear() } }
                o.write(b.array(), 0, b.position()); o.flush(); o.fd.sync() }
            if (g.length() != BASLIK + nolar.size.toLong() * KAYIT) { g.delete(); return false }
            if (!g.renameTo(f)) { f.delete(); if (!g.renameTo(f)) return false }
            k.dosyaKaydi = nolar.size; k.diskNo = nolar.lastOrNull() ?: 0; true
        } catch (e: Exception) { g.delete(); false }
    }

    private fun baslik(): ByteArray { val b = ByteBuffer.allocate(BASLIK).order(ByteOrder.LITTLE_ENDIAN).putInt(IM).putInt(SURUM).putInt(KAYIT); val c = CRC32(); c.update(b.array(), 0, 12); return b.putInt(c.value.toInt()).array() }

    private fun kayit(b: ByteBuffer, c: CRC32, no: Int, f: FotoKumesi.Foto?) { val o = b.position()
        b.put((if (f == null) SIL else KOY).toByte())
        val y = if (f == null) 0 else (if (f.dagilma) FotoKumesi.DAGILMA else 0) or (if (f.bilincli) FotoKumesi.BILINCLI else 0) or (if (f.eski) FotoKumesi.ESKI else 0) or if (f.ayri) FotoKumesi.AYRI else 0
        b.put(y.toByte()).putShort(0).putInt(no).putLong(f?.an ?: 0).putInt(f?.seri ?: 0).putInt(f?.adet ?: 0).putInt(f?.once ?: 0)
        for (i in 0..3) b.putFloat(f?.durus?.get(i) ?: Float.NaN); for (i in 0 until Kare.ADET) b.putFloat(f?.z?.get(i) ?: Float.NaN)
        c.reset(); c.update(b.array(), o, KAYIT - 4); b.putInt(c.value.toInt())
    }

    /** Dosya yoksa boş küme. null: daha yeni bir sürümün dosyası, dokunulmaz. */
    private fun oku(f: File): FotoKumesi? {
        if (!f.exists()) { val g = File(f.path + ".yeni"); if (!g.exists() || !g.renameTo(f)) return FotoKumesi() }
        return try { f.inputStream().use { oku(it, f.length()) } } catch (e: java.io.IOException) { null }
    }

    private fun oku(s: InputStream, boy: Long): FotoKumesi? {
        val k = FotoKumesi(); if (boy < BASLIK) return k
        val g = DataInputStream(s); val h = ByteArray(BASLIK); g.readFully(h)
        ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN).let { b -> if (b.getInt() == IM && b.getInt() > SURUM) return null }
        val top = ((boy - BASLIK) / KAYIT).toInt(); val m = ByteArray(1024 * KAYIT); val b = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN); val c = CRC32()
        val v = FloatArray(Kare.ADET); val d = FloatArray(4); val gec = LinkedHashMap<Int, ByteArray>()
        fun isle(q: ByteBuffer, o: Int, no: Int) { for (i in 0..3) d[i] = q.getFloat(o + 28 + i * 4); for (i in 0 until Kare.ADET) v[i] = q.getFloat(o + 44 + i * 4)
            k.oku(no, v, if (d[0].isNaN()) null else d, q.get(o + 1).toInt(), q.getLong(o + 8), q.getInt(o + 16), q.getInt(o + 20), q.getInt(o + 24)) }
        var i = 0
        while (i < top) { val a = min(1024, top - i); g.readFully(m, 0, a * KAYIT)
            for (j in 0 until a) { val o = j * KAYIT; c.reset(); c.update(m, o, KAYIT - 4); val no = b.getInt(o + 4)
                if (b.getInt(o + KAYIT - 4) != c.value.toInt() || no <= 0) continue
                if (m[o].toInt() == SIL) { k.okuSil(no); gec.remove(no) }
                // İlk kaydı bozulmuş numaranın sonraki hâli sırasını kaçırmıştır, sonda yeni numara alır.
                else if (k.gecti(no)) gec[no] = m.copyOfRange(o, o + KAYIT) else isle(b, o, no) }
            i += a }
        k.dosyaKaydi = top
        if (gec.isNotEmpty()) { for (h in gec.values) isle(ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN), 0, k.yeniNo()); k.dosyaKaydi = -1 }
        k.okundu()
        return k
    }

    /** null: hepsi. Açık kümeler de boşalır, silinen fotoğraf süren ölçümle geri gelmez. */
    @Synchronized
    fun sil(isi: Int?, yer: Int?) {
        kok.listFiles()?.forEach { f -> val p = f.name.removeSuffix(".yeni").split('_'); if (p.size == 3 && (isi == null || p[1] == "$isi") && (yer == null || p[2] == "$yer")) f.delete() }
        for (y in acik.keys.filter { (isi == null || it.first == isi) && (yer == null || it.second == yer) }) acik.remove(y)?.get()?.takeIf { it.yer == y }?.let { it.hepsiniSil(); it.silindi = false; it.dosyaKaydi = 0; it.diskNo = 0; it.yer = null }
        tutulan = tutulan.filter { it.yer != null }
    }

    /** Dosyalar dışarıdan değiştirildi (geri yükleme): açık kümeler bırakılır, bir daha istenince dosyadan okunur. */
    @Synchronized fun tazele() { acik.clear(); tutulan = emptyList() }

    /** Dosyaların adı ve içeriği, yedek için. */
    @Synchronized fun dosyalar(): List<File> = kok.listFiles()?.filter { it.name.split('_').let { p -> p.size == 3 && p[0] == "f" && !it.name.endsWith(".yeni") } }?.sortedBy { it.name } ?: emptyList()

    /** Yedekteki dosyanın fotoğrafları bu açıya eklenir. Bilinen fotoğraf yinelenmez. Dönüş: eklenen sayısı, okunamazsa -1. */
    fun birlestir(isi: Int, yer: Int, m: ByteArray): Int = birlestir(isi, yer, ByteArrayInputStream(m), m.size.toLong())
    fun birlestir(isi: Int, yer: Int, s: InputStream, boy: Long): Int {
        val y = try { oku(s, boy) } catch (e: java.io.IOException) { null } ?: return -1
        if (y.sonKayitYok && boy > BASLIK) return -1    // hiçbir kaydı okunamadı
        val k = al(isi, yer); if (k.dosyaKaydi == OKUNAMAZ) return -1
        val n = k.katil(y); return if (yaz(isi, yer, k)) n else -1
    }

    private companion object {
        const val IM = 0x544F4643                    // "CFOT"
        const val SURUM = 1; const val BASLIK = 16; const val KAYIT = 128; const val KOY = 1; const val SIL = 2; const val OKUNAMAZ = -2
    }
}

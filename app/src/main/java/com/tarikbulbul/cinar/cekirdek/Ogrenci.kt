package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.BitSet
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Öğrenci: hazır eğitilmiş ağların çıktısı üstünde öğrenen iki model.
 *
 *   Baş  onlarca yanıtta. Anın özeti üstünde güçlü düzenli lojistik bağlanım.
 *        Son on dakikanın kısa özetini de görür (OgrenciGecmisi).
 *   Ağ   yanıt ve yumuşak etiket çoğalınca. 24 saniyelik diziye bakan dikkat ağı (ogrenci.tflite, araclar/ogrenciagi).
 *
 * Hangisinin, ya da ikisinin ortalamasının mı konuşacağını sabit bir eşik değil, kullanıcının yanıtladığı ve ikisinin de görmediği olaylardaki sınav söyler.
 * Etiketçilerin yumuşak etiketi yalnız eğitim kaybına girer; erken durdurmaya, sınava ve kapıya girmez. Öğrencinin kendi tahmini
 * hiçbir yerde etiket olmaz.
 */

/** Girişin yeri ve boyu. araclar/ogrenciagi/ag.py ile aynı olmalıdır. */
object OgrenciGirisi {
    const val T = Duyu.PENCERE
    /** Akış özeti: yirmi ölçünün saniyelik ortalaması (göz kapağında en kapalı an), ardından bakışın ve başın saniye içi oynaması. */
    const val AKIS = Akis.KANAL + 4; const val AKIS_YERI = Duyu.BOY
    const val SAYI = Duyu.BOY + AKIS
    /** Sayılar, sayıların maskesi, gömü, gömünün maskesi. */
    const val GIR = 2 * SAYI + Duyu.GOMU + 1
    /** Ön eğitimin geri kurduğu: sayılar ve gömü. */
    const val CIK = SAYI + Duyu.GOMU
    const val YIGIN = 16; /** Bırakma maskesi: iki kat ve özet. */ const val KAPI = 3 * 48

    /** Birlikte görünüp birlikte kaybolan alanlar: göz, ifade, eller, nesneler, iskelet ve gövde, durum, akışta yüz, akışta vücut. */
    internal val OBEK = intArrayOf(0, Duyu.IFADE, Duyu.EL, Duyu.NESNE, Duyu.ISKELET, Duyu.YOK, AKIS_YERI, AKIS_YERI + Akis.BOYUN, SAYI)
    internal val OBEKLER = OBEK.size - 1

    /** Kameranın yerine ve arka plana bağlı alanlar: olağanı açı başına ayrı tutulur. */
    internal fun yereBagli(k: Int) = k >= SAYI || k in Duyu.GOVDE until Duyu.YOK || k - AKIS_YERI in 0 until Akis.DISARI

    /** Bir saniyenin akış satırları. Hiç satır yoksa null. */
    fun akisOzeti(satirlar: List<FloatArray>): FloatArray? {
        if (satirlar.isEmpty()) return null
        val o = FloatArray(AKIS) { Float.NaN }
        for (k in 0 until Akis.KANAL) { var t = 0f; var n = 0; var en = -Float.MAX_VALUE; for (s in satirlar) { val v = s[k]; if (!v.isNaN()) { t += v; n++; if (v > en) en = v } }; if (n > 0) o[k] = if (k == Akis.KAPAK) en else t / n }
        for (k in 0 until 4) { var a = Float.MAX_VALUE; var b = -Float.MAX_VALUE; var n = 0; for (s in satirlar) { val v = s[k]; if (!v.isNaN()) { a = min(a, v); b = max(b, v); n++ } }; if (n > 1) o[Akis.KANAL + k] = b - a }
        return o
    }
}

/**
 * Uzun bellek: bir andan önceki on dakika, otuz saniyelik kovalarda. Davranışın ne zamandır sürdüğünü ve hareketin artıp azaldığını söyler.
 * Kovalar anın kaydından çıkar; kesilmiş kayıt öncesini kendi kovalarında taşır.
 */
internal object OgrenciGecmisi {
    const val KOVA = 20; const val KOVA_MS = 30_000L
    /** Bakış ve baş oynaması, göz kapağı, dışarı bakış, görünmeme. */
    private val ALAN = intArrayOf(Akis.KANAL, Akis.KANAL + 2, Akis.KAPAK, Akis.DISARI, Akis.YOK); private val OLCEK = floatArrayOf(0.5f, 0.3f, 0.2f, 0.3f, 0.3f)
    val G = ALAN.size; val BOY = KOVA * G
    /** Alan başına son iki buçuk dakikadan ve daha eskisinden fark, sonra sürme süresi ve bilinen kovaların payı. */
    val OZET = 2 * G + 2
    private const val YAKIN = 5

    fun kovalar(b: Int, z: (Int) -> Long, v: (Int, Int) -> Float, eski: FloatArray?): FloatArray { val t = FloatArray(BOY); val n = IntArray(BOY); var i = b - 1
        while (i >= 0) { val k = ((z(b) - z(i) - 1) / KOVA_MS).toInt(); if (k >= KOVA) break; if (k >= 0) for (q in 0 until G) v(i, OgrenciGirisi.AKIS_YERI + ALAN[q]).let { if (!it.isNaN()) { t[k * G + q] += it; n[k * G + q]++ } }; i-- }
        val kay = if (b == 0) 0 else ((z(b) - z(0) + KOVA_MS / 2) / KOVA_MS).coerceAtMost(KOVA.toLong()).toInt()
        return FloatArray(BOY) { k -> if (n[k] > 0) t[k] / n[k] else eski?.getOrNull(k - kay * G) ?: Float.NaN } }

    /** p: ham pencere. Bilinmeyen fark 0'dır: olağan sayılır. */
    fun ozet(p: FloatArray, kova: FloatArray): FloatArray { val f = FloatArray(OZET)
        fun orta(l: List<Float>): Float { val q = l.filter { !it.isNaN() }; return if (q.isEmpty()) Float.NaN else q.average().toFloat() }
        val simdi = FloatArray(G) { q -> orta(List(OgrenciGirisi.T) { p[it * OgrenciGirisi.CIK + OgrenciGirisi.AKIS_YERI + ALAN[q]] }) }
        for (q in 0 until G) { val y = orta(List(YAKIN) { kova[it * G + q] }); val e = orta(List(KOVA - YAKIN) { kova[(YAKIN + it) * G + q] })
            fun fark(a: Float, b: Float) = ((a - b) / OLCEK[q]).let { if (it.isNaN()) 0f else it.coerceIn(-4f, 4f) }
            f[2 * q] = fark(simdi[q], y); f[2 * q + 1] = fark(y, e) }
        // Şimdiki hâle benzeyen kovalar geriye doğru sayılır. Araya giren tek kova saymayı bitirmez.
        var sure = 0; var ters = 0
        for (k in 0 until KOVA) { val l = (0 until G).map { q -> abs(kova[k * G + q] - simdi[q]) / OLCEK[q] }.filter { !it.isNaN() }; if (l.isEmpty()) break; if (l.average() < 0.7) { sure = k + 1; ters = 0 } else if (++ters == 2) break }
        f[2 * G] = sure / KOVA.toFloat(); f[2 * G + 1] = (0 until KOVA).count { k -> (0 until G).any { !kova[k * G + it].isNaN() } } / KOVA.toFloat(); return f }
}

/**
 * Öğrencinin gördüğü sürekli kayıt: saniyede bir satır. Duyu, gömü ve akış özetinin her biri eksik olabilir. Görüntü içermez;
 * gömü bir baytlık sayılara yuvarlanır, istenirse dosyaya hiç yazılmaz.
 */
class OgrenciKaydi(val isi: Int, val yer: Int) {
    var n = 0; private set
    /** İlk satırdan önceki on dakika, [OgrenciGecmisi]. Bilinmiyorsa null. */ private var gecmis: FloatArray? = null
    private var v = FloatArray(OgrenciGirisi.SAYI * 64); private var g = ByteArray(Duyu.GOMU * 64); private var z = LongArray(64)
    private val gomulu = BitSet(); /** Bu satırla önceki arasında boşluk var. */ private val kopuk = BitSet()

    fun zaman(i: Int) = z[i]
    /** Satır numarası: [an]da ya da ondan hemen önce biten. Yoksa -1. */
    fun satir(an: Long): Int { var a = 0; var b = n; while (a < b) { val o = (a + b) / 2; if (z[o] <= an) a = o + 1 else b = o }; return a - 1 }

    fun ekle(an: Long, duyu: FloatArray?, gomu: FloatArray?, akis: FloatArray?, kopukMu: Boolean = false) {
        if (n == z.size) { z = z.copyOf(n * 2); v = v.copyOf(v.size * 2); g = g.copyOf(g.size * 2) }
        val o = n * OgrenciGirisi.SAYI; v.fill(Float.NaN, o, o + OgrenciGirisi.SAYI)
        duyu?.copyInto(v, o, 0, Duyu.BOY); akis?.copyInto(v, o + OgrenciGirisi.AKIS_YERI, 0, OgrenciGirisi.AKIS)
        for (i in o until o + OgrenciGirisi.SAYI) if (v[i].isInfinite()) v[i] = Float.NaN
        if (gomu != null && gomu.size == Duyu.GOMU && gomu.all { it.isFinite() }) { gomulu.set(n); for (k in gomu.indices) g[n * Duyu.GOMU + k] = (gomu[k] * GOMU_OLCEK).roundToInt().coerceIn(-127, 127).toByte() }
        if (n == 0 || kopukMu || an - z[n - 1] !in 1..2 * Duyu.ADIM) kopuk.set(n)
        z[n++] = an
    }
    fun ekle(s: Duyu.Satir, akisSatirlari: List<FloatArray>) = ekle(s.z, s.v, s.gomu, OgrenciGirisi.akisOzeti(akisSatirlari))

    /** b. satırdan önceki on dakikanın kovaları ve penceresiyle birlikte özeti. */
    private fun kovalar(b: Int) = OgrenciGecmisi.kovalar(b, { z[it] }, { i, k -> v[i * OgrenciGirisi.SAYI + k] }, gecmis)
    internal fun uzun(b: Int, p: FloatArray = pencere(b)) = OgrenciGecmisi.ozet(p, kovalar(b))

    /** [b, s) satırlarının kopyası. */
    fun kesit(b: Int, s: Int) = OgrenciKaydi(isi, yer).also { k -> val m = s - b; val o = OgrenciGirisi.SAYI
        k.v = v.copyOfRange(b * o, maxOf(s, b + 1) * o); k.g = g.copyOfRange(b * Duyu.GOMU, maxOf(s, b + 1) * Duyu.GOMU); k.z = z.copyOfRange(b, maxOf(s, b + 1)); k.n = m; if (b < n) k.gecmis = kovalar(b)
        for (i in 0 until m) { if (gomulu[b + i]) k.gomulu.set(i); if (i == 0 || kopuk[b + i]) k.kopuk.set(i) } }

    /** b'den başlayan 24 saniye kesintisiz mi. */
    fun tam(b: Int): Boolean { if (b < 0 || b + OgrenciGirisi.T > n) return false; val k = kopuk.nextSetBit(b + 1); return k < 0 || k >= b + OgrenciGirisi.T }
    /** Kesintisiz pencerelerin başları. */
    fun baslar(kaydirma: Int): List<Int> { val l = ArrayList<Int>(); var i = 0; while (i + OgrenciGirisi.T <= n) { val k = kopuk.nextSetBit(i + 1); if (k in i + 1 until i + OgrenciGirisi.T) { i = k; continue }; l.add(i); i += kaydirma }; return l }

    /** i. satırın akış özeti. */
    internal fun akisi(i: Int): FloatArray = (i * OgrenciGirisi.SAYI + OgrenciGirisi.AKIS_YERI).let { v.copyOfRange(it, it + OgrenciGirisi.AKIS) }

    /** Ham pencere: satır başına CIK sayı, bilinmeyen NaN. Duygu kayıtta dursa da bilinmiyor sayılır: eğitim de karar da buradan okur. */
    fun pencere(b: Int): FloatArray { val c = OgrenciGirisi.CIK; val p = FloatArray(OgrenciGirisi.T * c); for (i in 0 until OgrenciGirisi.T) satir(b + i, p, i * c); return p }
    internal fun satir(i: Int, p: FloatArray, o: Int) { val s = OgrenciGirisi.SAYI; v.copyInto(p, o, i * s, (i + 1) * s); for (k in Duyu.IFADE until Duyu.EL) if (Duyu.duygu(k)) p[o + k] = Float.NaN
        for (k in 0 until Duyu.GOMU) p[o + s + k] = if (gomulu[i]) g[i * Duyu.GOMU + k] / GOMU_OLCEK else Float.NaN }

    internal fun iz(): Long { var h = karma(n.toLong(), isi.toLong(), yer.toLong()); for (i in 0 until n) h = karma(h, z[i]); for (i in 0 until n * OgrenciGirisi.SAYI step 7) h = karma(h, v[i].toRawBits().toLong()); return karma(h, gomulu.cardinality().toLong()) }

    /** gomuDe: görüntü özeti de yazılsın mı. */
    fun yaz(gomuDe: Boolean = true): ByteArray = Saglama.koy(ByteArrayOutputStream().also { b -> val c = DataOutputStream(b)
        c.writeInt(SURUM); c.writeInt(Duyu.SURUM); c.writeInt(OgrenciGirisi.SAYI); c.writeInt(isi); c.writeInt(yer); c.writeInt(n)
        c.writeBoolean(gecmis != null); gecmis?.forEach(c::writeFloat)
        for (i in 0 until n) { c.writeLong(z[i]); c.writeByte((if (gomuDe && gomulu[i]) 1 else 0) or (if (kopuk[i]) 2 else 0)); for (k in i * OgrenciGirisi.SAYI until (i + 1) * OgrenciGirisi.SAYI) c.writeShort(if (v[k].isNaN()) Short.MIN_VALUE.toInt() else (v[k] * carpan(k - i * OgrenciGirisi.SAYI)).roundToInt().coerceIn(-32_767, 32_767)); if (gomuDe && gomulu[i]) c.write(g, i * Duyu.GOMU, Duyu.GOMU) } }.toByteArray())

    companion object {
        /** Derece ve kare sayısı yüzde bir, ötekiler binde bir duyarlıkla yazılır. */
        private fun carpan(k: Int) = if (k in Duyu.KARE..Duyu.BAS_OYNAMA || k in Duyu.GOVDE until Duyu.YOK) 100f else 1000f
        /** Dosyada bir satırın en az tuttuğu yer, bayt: görüntü özeti yokken. */ const val EN_AZ_SATIR = 9 + 2 * OgrenciGirisi.SAYI
        /** 2: önceki on dakika. */ private const val SURUM = 2; /** Birim boydaki 96 sayının tek tek büyüklüğü 0,1 kadardır, 0,4'ü geçen kırpılır. */ private const val GOMU_OLCEK = 320f
        fun oku(m: ByteArray): OgrenciKaydi? = saglam(m) { c, boy -> val surum = c.readInt(); require(surum in 1..SURUM && c.readInt() == Duyu.SURUM && c.readInt() == OgrenciGirisi.SAYI)
            val k = OgrenciKaydi(c.readInt(), c.readInt()); val adet = c.readInt(); require(adet in 0..boy / OgrenciGirisi.SAYI); val v = FloatArray(OgrenciGirisi.SAYI); val q = ByteArray(Duyu.GOMU)
            if (surum > 1 && c.readBoolean()) k.gecmis = FloatArray(OgrenciGecmisi.BOY) { c.readFloat().also { require(!it.isInfinite()) } }
            repeat(adet) { val z = c.readLong(); val im = c.readByte().toInt(); for (i in v.indices) v[i] = c.readShort().let { if (it == Short.MIN_VALUE) Float.NaN else it / carpan(i) }
                k.ekle(z, v.copyOf(Duyu.BOY), if (im and 1 == 0) null else { c.readFully(q); FloatArray(q.size) { q[it] / GOMU_OLCEK } }, v.copyOfRange(Duyu.BOY, v.size), im and 2 != 0) }; k }

        /** Yalnız akışı olan eski kayıt (ileri ve serbest eğitim). z: ilk satırın anı. Akışın i. satırı burada i / 5 olur. */
        fun eskiden(a: Akis, z: Long, isi: Int, yer: Int) = OgrenciKaydi(isi, yer).also { k -> val s = (Duyu.ADIM / Akis.ADIM).toInt()
            for (i in 0 until a.n / s) k.ekle(z + i * Duyu.ADIM, null, null, OgrenciGirisi.akisOzeti(List(s) { a.pencere(i * s + it, 1) }), a.kopuk.nextSetBit(i * s) in i * s until (i + 1) * s) }
        /** Derin ağın belleğindeki eski an: 60 adım 24 saniyeye iner. Saniye içi oynama bilinmez. */
        fun eskiden(a: Ani) = OgrenciKaydi(a.isi, a.yer).also { k -> for (i in 0 until OgrenciGirisi.T) { val s = (0 until Ag.T).filter { (2 * it + 1) / 5 == i }.map { t -> FloatArray(Akis.KANAL) { q -> a.v[t * Ag.OLCU + q].let { if (it == Ani.BOS) Float.NaN else it / 1000f } } }
            k.ekle(a.z - (OgrenciGirisi.T - 1 - i) * Duyu.ADIM, null, null, OgrenciGirisi.akisOzeti(s)?.also { it.fill(Float.NaN, Akis.KANAL, OgrenciGirisi.AKIS) }) } }
    }
}

/**
 * Bir olay: kaydın [b, s) satırları, tek etiket. Kaç pencere çıkarsa çıksın eğitimde bir örnek sayılır.
 * p: dağılma olasılığı. onayli: kullanıcı yanıtladı; değilse etiketçilerin yumuşak etiketidir. simdiki: yanıt sorulduğu anda
 * bugünkü yöntemin dağılma lehine logiti (Kurul.Not.son), bilinmiyorsa NaN.
 */
class OgrenciOlayi(val id: Long, val kayit: OgrenciKaydi, val b: Int, val s: Int, val p: Float, val agirlik: Float, val onayli: Boolean, val simdiki: Float = Float.NaN, /** İleri eğitimin bölümü: kullanıcının sözüdür ama doğal davranış değildir. Eğitimde kullanılır, hiçbir sınavda sayılmaz. */ val gosteri: Boolean = false) {
    val bas: Long get() = kayit.zaman(b); val son: Long get() = kayit.zaman(s - 1)
    /** Kullanıcının "kısmen" dediği an sınavda sayılmaz. */ val kesin: Boolean get() = abs(p - 0.5f) > 0.25f; val dagilma: Boolean get() = p > 0.5f
    /** Sondan başa pencereler. Canlı karar gibi ilki olayın sonunda biter. */
    val baslar: List<Int> by lazy { val l = generateSequence(s - OgrenciGirisi.T) { it - 8 }.takeWhile { it >= b }.toList().ifEmpty { listOf(s - OgrenciGirisi.T) }.filter(kayit::tam); if (l.size <= 4) l else List(4) { l[it * (l.size - 1) / 3] } }
}

private fun karma(vararg q: Long): Long { var h = 1125899906842597L; for (x in q) { h = (h xor x) * 1099511628211L; h = h xor (h ushr 29) }; return h }
/** Sağlaması tutmayan, yarım ya da başka biçimdeki dosya null döner. */
private fun <R : Any> saglam(m: ByteArray, f: (DataInputStream, Int) -> R): R? = try { val s = Saglama.al(m)
    if (s == null || s.size == m.size) null else { val c = DataInputStream(ByteArrayInputStream(s)); f(c, s.size).also { require(c.read() == -1) } } } catch (e: Exception) { null }
private fun DataOutputStream.dizi(a: FloatArray) { writeInt(a.size); for (x in a) writeFloat(x) }
private fun DataInputStream.dizi(boy: Int): FloatArray { require(readInt() == boy); return FloatArray(boy) { readFloat().also { require(it.isFinite()) } } }
private fun kayip(l: Float, dagilma: Boolean): Float { val q = if (dagilma) -l else l; return max(q, 0f) + ln(1 + exp(-abs(q))) }

/** Kişinin olağanı: her alanın ortancası ve yayılması. Yere bağlı alanların ortancası açı başınadır, az veride genele yaklaşır. */
internal class OgrenciOlcegi(val orta: FloatArray, val yay: FloatArray, val yerler: Map<Int, FloatArray>) {
    /** Ham pencereden ağın girişi. x'in o'dan sonrasına yazar. */
    fun giris(p: FloatArray, yer: Int, x: FloatArray, o: Int = 0) { val m = yerler[yer] ?: orta; val c = OgrenciGirisi.CIK; val s = OgrenciGirisi.SAYI
        for (i in 0 until OgrenciGirisi.T) { val u = o + i * OgrenciGirisi.GIR; val q = i * c
            for (k in 0 until s) { val a = p[q + k]; val yok = a.isNaN(); x[u + k] = if (yok) 0f else ((a - m[k]) / yay[k]).coerceIn(-4f, 4f); x[u + s + k] = if (yok) 0f else 1f }
            val yok = p[q + s].isNaN(); for (k in s until c) x[u + s + k] = if (yok) 0f else ((p[q + k] - m[k]) / yay[k]).coerceIn(-4f, 4f)
            x[u + OgrenciGirisi.GIR - 1] = if (yok) 0f else 1f } }
    fun giris(p: FloatArray, yer: Int) = FloatArray(OgrenciGirisi.T * OgrenciGirisi.GIR).also { giris(p, yer, it) }

    fun yaz(c: DataOutputStream) { c.dizi(orta); c.dizi(yay); c.writeInt(yerler.size); for ((k, v) in yerler) { c.writeInt(k); c.dizi(v) } }

    companion object {
        private const val EN_COK = 4_000; private const val YAKLAS = 60f
        /** pencereler: kayıt ve başlangıç satırı. */
        fun kur(pencereler: List<Pair<OgrenciKaydi, Int>>): OgrenciOlcegi { val c = OgrenciGirisi.CIK
            val adim = max(3, pencereler.size * OgrenciGirisi.T / EN_COK); val satir = ArrayList<FloatArray>(); val yer = ArrayList<Int>()
            for ((k, b) in pencereler) for (i in (b % adim) until OgrenciGirisi.T step adim) { satir.add(FloatArray(c).also { k.satir(b + i, it, 0) }); yer.add(k.yer) }
            fun sirali(k: Int, y: Int?): FloatArray { val s = FloatArray(satir.size); var n = 0; for (i in satir.indices) if ((y == null || yer[i] == y) && !satir[i][k].isNaN()) s[n++] = satir[i][k]; return s.copyOf(n).also { it.sort() } }
            val orta = FloatArray(c); val yay = FloatArray(c) { 1f }
            for (k in 0 until c) { val s = sirali(k, null); if (s.size < 8) continue; orta[k] = s[s.size / 2]; val m = s.average(); val sapma = sqrt(s.sumOf { (it - m) * (it - m) } / s.size).toFloat()
                // Çoğu zaman sıfır olan alanın (telefon, kitap) çeyrekler arası sıfırdır, yayılması sapmasından gelir.
                yay[k] = maxOf((s[s.size * 3 / 4] - s[s.size / 4]) / 1.349f, sapma * 0.5f, 0.01f) }
            val yerler = yer.distinct().associateWith { y -> FloatArray(c) { k -> if (!OgrenciGirisi.yereBagli(k)) orta[k] else { val s = sirali(k, y); if (s.isEmpty()) orta[k] else (s.size * s[s.size / 2] + YAKLAS * orta[k]) / (s.size + YAKLAS) } } }
            return OgrenciOlcegi(orta, yay, yerler) }
        fun oku(c: DataInputStream): OgrenciOlcegi { val o = c.dizi(OgrenciGirisi.CIK); val y = c.dizi(OgrenciGirisi.CIK); require(y.all { it > 0f }); val n = c.readInt(); require(n in 0..1_000); return OgrenciOlcegi(o, y, List(n) { c.readInt() to c.dizi(OgrenciGirisi.CIK) }.toMap()) }
    }
}

/**
 * Baş: anın ortalaması ve oynaklığı üstünde düzenli lojistik bağlanım. Alan öbekleri (ortalama, oynaklık, gömü, görünürlük) eşit
 * önselle başlar: 96 sayılık gömü, sayıca çok olduğu için ötekileri bastırmaz.
 */
class OgrenciBasi internal constructor(internal val w: FloatArray, internal val orta: FloatArray, internal val olcek: FloatArray, /** Eğitimde görülen anların olağandan uzaklığı. */ internal val sinir: Float) {
    /** x: ağın girişi. u: son on dakikanın özeti. Dönüş: dağılma lehine ham logit. */
    fun puan(x: FloatArray, u: FloatArray) = ozettenPuan(ozellik(x, u))
    private fun ozettenPuan(q: FloatArray): Float { var t = w[BOY]; for (k in 0 until BOY) t += w[k] * olc(q, k); return t }
    /** Duygu sayılmaz: onunla eğitilmiş eski başta da payı sıfırdır. */
    private fun olc(q: FloatArray, k: Int) = if (DUYGU[k]) 0f else ((q[k] - orta[k]) / olcek[k]).coerceIn(-4f, 4f) * onsel(k)
    private fun uzaklik(q: FloatArray): Float { var t = 0f; for (k in 0 until BOY) { if (DUYGU[k]) continue; val d = ((q[k] - orta[k]) / olcek[k]).coerceIn(-4f, 4f); t += d * d }; return t / BOY }
    /** 1: eğitimde görülene benziyor, 0: çok uzak. */
    fun tanidik(x: FloatArray, u: FloatArray) = (2f - sqrt(uzaklik(ozellik(x, u)) / sinir)).coerceIn(0f, 1f)

    internal fun yaz(c: DataOutputStream) { c.dizi(w); c.dizi(orta); c.dizi(olcek); c.writeFloat(sinir) }

    companion object {
        private const val S = OgrenciGirisi.SAYI
        private val ESKI = 2 * S + Duyu.GOMU + OgrenciGirisi.OBEKLER; internal val BOY = ESKI + OgrenciGecmisi.OZET
        private val DUYGU = BooleanArray(BOY) { it < 2 * S && Duyu.duygu(it % S) }
        private fun onsel(k: Int) = 1f / sqrt((if (k < 2 * S) S else if (k < 2 * S + Duyu.GOMU) Duyu.GOMU else if (k < ESKI) OgrenciGirisi.OBEKLER else OgrenciGecmisi.OZET).toFloat())

        internal fun ozellik(x: FloatArray, u: FloatArray): FloatArray { val f = FloatArray(BOY); u.copyInto(f, ESKI); val g = OgrenciGirisi.GIR; val t = OgrenciGirisi.T
            for (k in 0 until S) { var n = 0; var m = 0f; for (i in 0 until t) if (x[i * g + S + k] > 0.5f) { n++; m += x[i * g + k] }
                if (n > 0) { m /= n; var v = 0f; for (i in 0 until t) if (x[i * g + S + k] > 0.5f) { val d = x[i * g + k] - m; v += d * d }; f[k] = m; f[S + k] = sqrt(v / n) } }
            var n = 0; for (i in 0 until t) if (x[i * g + g - 1] > 0.5f) { n++; for (k in 0 until Duyu.GOMU) f[2 * S + k] += x[i * g + 2 * S + k] }; if (n > 0) for (k in 0 until Duyu.GOMU) f[2 * S + k] /= n
            for (o in 0 until OgrenciGirisi.OBEKLER) { val a = OgrenciGirisi.OBEK[o]; val b = OgrenciGirisi.OBEK[o + 1]; var q = 0f; for (i in 0 until t) for (k in a until b) if (!DUYGU[k]) q += x[i * g + S + k]; f[2 * S + Duyu.GOMU + o] = q / t / (a until b).count { !DUYGU[it] } }
            return f }

        /** q: özellikler, y: hedefler 0-1, a: ağırlıklar, toplamı 1. Newton adımlarıyla, rastgelelik yok. */
        internal fun kur(q: List<FloatArray>, y: FloatArray, a: FloatArray, duzen: Float): OgrenciBasi { val n = BOY
            val orta = FloatArray(n); for (i in q.indices) for (k in 0 until n) orta[k] += a[i] * q[i][k]
            val olcek = FloatArray(n); for (i in q.indices) for (k in 0 until n) { val d = q[i][k] - orta[k]; olcek[k] += a[i] * d * d }; for (k in 0 until n) olcek[k] = max(0.05f, sqrt(olcek[k]))
            val d = OgrenciBasi(FloatArray(n + 1), orta, olcek, 1f)
            val z = Array(q.size) { i -> DoubleArray(n + 1) { k -> if (k == n) 1.0 else d.olc(q[i], k).toDouble() } }
            val w = DoubleArray(n + 1); val h = Array(n + 1) { DoubleArray(it + 1) }; val g = DoubleArray(n + 1)
            for (tur in 0 until 10) { g.fill(0.0); for (s in h) s.fill(0.0)
                for (i in z.indices) { val s = z[i]; var t = 0.0; for (k in 0..n) t += w[k] * s[k]; val p = 1 / (1 + exp(-t)); val e = a[i] * (p - y[i]); val c = a[i] * max(1e-3, p * (1 - p))
                    for (k in 0..n) { g[k] += e * s[k]; val u = c * s[k]; if (u != 0.0) { val b = h[k]; for (j in 0..k) b[j] += u * s[j] } } }
                for (k in 0 until n) { h[k][k] += duzen.toDouble(); g[k] += duzen * w[k] }; h[n][n] += 1e-6
                coz(h, g); var en = 0.0; for (k in 0..n) { w[k] -= g[k]; en = max(en, abs(g[k])) }; if (en < 1e-3) break }
            for (k in 0..n) d.w[k] = w[k].toFloat()
            val u = q.map(d::uzaklik).sorted(); return OgrenciBasi(d.w, orta, olcek, max(0.05f, u[(u.size * 0.95f).toInt().coerceAtMost(u.size - 1)])) }

        /** h x = g, Cholesky ile yerinde. h'nin alt yarısı kullanılır. */
        private fun coz(h: Array<DoubleArray>, g: DoubleArray) { val n = g.size
            for (k in 0 until n) for (j in 0..k) { var t = h[k][j]; for (m in 0 until j) t -= h[k][m] * h[j][m]; h[k][j] = if (k == j) sqrt(max(t, 1e-9)) else t / h[j][j] }
            for (k in 0 until n) { var t = g[k]; for (m in 0 until k) t -= h[k][m] * g[m]; g[k] = t / h[k][k] }
            for (k in n - 1 downTo 0) { var t = g[k]; for (m in k + 1 until n) t -= h[m][k] * g[m]; g[k] = t / h[k][k] } }

        /** uzun: uzun belleği olan sürüm. Eski başta o alanların ağırlığı sıfırdır, tanıdıklığa da katılmazlar. */
        internal fun oku(c: DataInputStream, uzun: Boolean): OgrenciBasi { val n = if (uzun) BOY else ESKI; val a = c.dizi(n + 1); val w = if (uzun) a else FloatArray(BOY + 1) { if (it < n) a[it] else if (it == BOY) a[n] else 0f }
            val o = c.dizi(n).copyOf(BOY); val s = c.dizi(n).let { q -> FloatArray(BOY) { k -> if (k < n) q[k] else 1e6f } }; val u = c.readFloat(); require(s.all { it > 0f } && u > 0f); return OgrenciBasi(w, o, s, u) }
    }
}

/** Eğitimin yarıda bırakılıp sürdürülebilmesi için gereken her şey. d: dayanak, ağırlıkların çekildiği yer. */
class OgrenciDurumu(val w: FloatArray, val m: FloatArray, val v: FloatArray, val t: Float, val d: FloatArray) { val saglam: Boolean get() = t.isFinite() && w.all { it.isFinite() } && m.all { it.isFinite() } && v.all { it.isFinite() } }

/** Ağı çalıştıran. Tablette OgrenciAgi, JVM sınamasında taklidi. Diziler satır satır düzdür. Tek iş parçacığından kullanılır. */
interface OgrenciCalistirici : AutoCloseable {
    /** Ağırlık sayısı. */ val boy: Int
    /** Standart gürültüden başlangıç ağırlığı. */ fun kur(z: FloatArray): FloatArray
    fun koy(d: OgrenciDurumu)
    /** Dayanak dışındaki durum: dönen durumun d'si boştur. */ fun al(): OgrenciDurumu
    fun onegit(x: FloatArray, tam: FloatArray, maske: FloatArray, kapi: FloatArray, hiz: Float, sonum: Float): Float
    fun egit(x: FloatArray, y: FloatArray, a: FloatArray, kapi: FloatArray, hiz: Float, sonum: Float, bag: Float): Float
    fun yargila(x: FloatArray): Float
}

/** Üç üyeden biri: kendi ölçeği, başı ve varsa ağının ağırlıkları. Kendi sınav bölümünü hiç görmemiştir. Eğimler logitin abartısını giderir. */
internal class OgrenciUyesi(val olcek: OgrenciOlcegi, val bas: OgrenciBasi, val basEgimi: Float, val w: FloatArray?, val agEgimi: Float)

/** Eğitilmiş öğrenci. Değişmez, yenisi yerine geçer. Karar için [OgrenciYargici]. */
class OgrenciModeli internal constructor(internal val uyeler: List<OgrenciUyesi>, val sonuc: Sonuc) {
    /** SOZ: kapıdan geçti. AYIRAMADI: yazı turadan iyi olduğu belli değil. KOTU: bugünkü yöntemden belirgin kötü. */
    enum class Neden { SOZ, AZ_ORNEK, AYIRAMADI, KOTU, BOZUK }
    /** Kullanıcının yanıtladığı, modelin görmediği olaylardaki sınav: Kurul.belgele'nin istediği sayılar. */
    class Sinav(val odak: AgModeli.Sayi, val dagilma: AgModeli.Sayi, /** Dengeli çapraz düzensizlik. */ val kayip: Float, val neden: Neden) { val sozu: Boolean get() = neden == Neden.SOZ; val sayi: Int get() = odak.n + dagilma.n }
    /** gun: sınav olaylarının geldiği gün sayısı. agOnde: ağ aynı olaylarda baştan belirgin iyi, söz onun. orta: ikisinin ortalaması; ortaOnde: o da öndekinden belirgin iyi. */
    class Sonuc(val z: Long, val gun: Int, val bas: Sinav, val ag: Sinav?, val agOnde: Boolean, val orta: Sinav? = null, val ortaOnde: Boolean = false)
    /** Baş ile ağın ortalaması konuşur. */
    val ikisi: Boolean get() = sonuc.ortaOnde && sonuc.orta?.sozu == true && uyeler.all { it.w != null }

    /** Ağ, tek başına ya da başla birlikte, hem önde hem kapıdan geçti, ağırlıkları da var. */
    val agli: Boolean get() = ikisi || sonuc.agOnde && sonuc.ag?.sozu == true && uyeler.all { it.w != null }

    fun yaz(): ByteArray = Saglama.koy(ByteArrayOutputStream().also { b -> val c = DataOutputStream(b)
        fun sinav(s: Sinav) { for (q in listOf(s.odak, s.dagilma)) { c.writeInt(q.dogru); c.writeInt(q.n) }; c.writeFloat(s.kayip); c.writeInt(s.neden.ordinal) }
        c.writeInt(SURUM); c.writeInt(Duyu.SURUM); c.writeLong(sonuc.z); c.writeInt(sonuc.gun); sinav(sonuc.bas); c.writeBoolean(sonuc.ag != null); sonuc.ag?.let(::sinav); c.writeBoolean(sonuc.agOnde); c.writeBoolean(sonuc.orta != null); sonuc.orta?.let(::sinav); c.writeBoolean(sonuc.ortaOnde)
        c.writeInt(uyeler.size); for (u in uyeler) { u.olcek.yaz(c); u.bas.yaz(c); c.writeFloat(u.basEgimi); c.writeFloat(u.agEgimi); c.writeInt(u.w?.size ?: 0); u.w?.let(c::dizi) } }.toByteArray())

    companion object {
        /** Girişin düzeni ya da ağın yerleşimi değişince artar. 2: başın uzun belleği, baş ile ağın ortalaması. */
        const val SURUM = 2
        fun oku(m: ByteArray): OgrenciModeli? = saglam(m) { c, boy -> val surum = c.readInt(); require(surum in 1..SURUM && c.readInt() == Duyu.SURUM); val yeni = surum > 1
            fun sayi() = AgModeli.Sayi(c.readInt(), c.readInt()).also { require(it.dogru in 0..it.n) }
            fun sinav() = Sinav(sayi(), sayi(), c.readFloat(), Neden.entries[c.readInt()])
            val s = Sonuc(c.readLong(), c.readInt(), sinav(), if (c.readBoolean()) sinav() else null, c.readBoolean(), if (yeni && c.readBoolean()) sinav() else null, yeni && c.readBoolean()); val n = c.readInt(); require(n in 1..9)
            OgrenciModeli(List(n) { val o = OgrenciOlcegi.oku(c); val b = OgrenciBasi.oku(c, yeni); val be = c.readFloat(); val ae = c.readFloat(); require(be > 0f && ae > 0f); val k = c.readInt(); require(k in 0..boy / 4); OgrenciUyesi(o, b, be, if (k == 0) null else c.dizi(k), ae) }, s) }
    }
}

/**
 * Canlı karar. Ağ öndeyse üç ağ, değilse üç baş konuşur. Ağ açılamazsa, sayı bozulursa ya da ağın sınavı geçersizse baş konuşur;
 * onun da sözü yoksa payı sıfırdır: ne dediği yine söylenir ki yanıtlarla karşılaştırılsın. Ortalama öndeyse ağ ve baş birlikte konuşur. ac: yeni bir çalıştırıcı açar, açamazsa null. Açılan çalıştırıcılar burada kapanır.
 */
class OgrenciYargici(val model: OgrenciModeli, ac: () -> OgrenciCalistirici?) : AutoCloseable {
    private var aglar: List<OgrenciCalistirici> = emptyList()
    init { if (model.agli) { val l = ArrayList<OgrenciCalistirici>()
        try { for (u in model.uyeler) { val a = ac() ?: break; l.add(a); val w = u.w!!; require(a.boy == w.size); val s = FloatArray(w.size); a.koy(OgrenciDurumu(w, s, s, 0f, w)) } } catch (e: Exception) { l.forEach { it.close() }; l.clear() }
        if (l.size == model.uyeler.size) aglar = l else l.forEach { it.close() } } }

    /** Şimdi konuşanın sınavı. Söz hakkı yoksa null: Kurul.belgele(i, z, Sayi(0, 0), Sayi(0, 0)) belgeyi kaldırır. */
    val belge: OgrenciModeli.Sinav? get() = (if (ikisi) model.sonuc.orta else if (aglar.isNotEmpty()) model.sonuc.ag else model.sonuc.bas)?.takeIf { it.sozu }
    val agKonusuyor: Boolean get() = aglar.isNotEmpty()
    /** Baş ile ağın ortalaması konuşuyor. */
    val ikisi: Boolean get() = aglar.isNotEmpty() && model.ikisi

    /** Kaydın son 24 saniyesi. Yeterli kesintisiz satır yoksa null. Söz hakkı yoksa pay sıfırdır. */
    @Synchronized fun karar(k: OgrenciKaydi): AgModeli.Karar? {
        val b = k.n - OgrenciGirisi.T; if (!k.tam(b)) return null
        val p = k.pencere(b); val u = k.uzun(b, p); val x = model.uyeler.map { it.olcek.giris(p, k.yer) }; var l: FloatArray? = null
        if (aglar.isNotEmpty()) { l = try { FloatArray(aglar.size) { aglar[it].yargila(x[it]) * model.uyeler[it].agEgimi } } catch (e: Exception) { null }
            // Bozuk ağ bir daha denenmez: söz başındır, belge de onunkine döner.
            if (l == null || l.any { !it.isFinite() }) { close(); l = null } }
        val s = belge; val a = l; val bas = if (a != null && !ikisi) a else FloatArray(x.size) { model.uyeler[it].bas.puan(x[it], u) * model.uyeler[it].basEgimi }
        val q = if (a == null) bas else FloatArray(x.size) { (a[it] + bas[it]) / 2 }
        val m = q.average().toFloat(); if (!m.isFinite()) return null
        var v = 0f; for (e in q) v += (e - m) * (e - m); v /= q.size
        val g = OgrenciGirisi.GIR; val gorunen = (0 until OgrenciGirisi.T).count { i -> x[0][i * g + OgrenciGirisi.SAYI + Duyu.IFADE + 2] > 0f || x[0][i * g + OgrenciGirisi.SAYI + OgrenciGirisi.AKIS_YERI + Akis.KAPAK] > 0f || x[0][i * g + OgrenciGirisi.SAYI + OgrenciGirisi.AKIS_YERI] > 0f } * 2f / OgrenciGirisi.T
        val tanidik = model.uyeler.indices.map { model.uyeler[it].bas.tanidik(x[it], u) }.average().toFloat() * min(1f, gorunen); val uyum = 1f / (1f + v / 1.5f)
        return AgModeli.Karar(m.coerceIn(-4f, 4f), (if (s == null) 0f else guc(s)) * tanidik * uyum, tanidik, uyum)
    }
    /** En çok pay: tek iki günün sınavı gösteriye yakındır, tavanı düşüktür. */
    private fun guc(s: OgrenciModeli.Sinav) = Kurul.guvenPayi(s.odak, s.dagilma) * (if (model.sonuc.gun >= 5) AgModeli.EN_COK_PAY else Kurul.SINAV_PAY)

    @Synchronized override fun close() { aglar.forEach { try { it.close() } catch (_: Exception) { } }; aglar = emptyList() }
}

/**
 * Öğrencinin eğitimi.
 *
 * Kullanıcının yanıtladığı olaylar üç bölüme ayrılır: üç günden çok varsa güne, yoksa on dakikalık bloklara göre, asla pencereye
 * göre değil. Üye i kendi bölümünü, o bölümün günündeki bütün yumuşak etiketleri ve etiketsiz süreyi, ayrıca bir dakika
 * yakınındakileri hiç görmez; sınavı odur. Erken durdurma ve ayar seçimi, kalan yanıtların içinden ayrılan başka bir kümedendir.
 */
object OgrenciEgitimi {
    /**
     * yanitlar: kullanıcının yanıtladığı olaylar. kayitlar: etiketsiz süre de dahil bütün kayıtlar; yazılması sürmeyen kopyalar.
     * yumusak: verilen yanıtlarla (ve yalnız onlarla) ayarlanmış etiket modelinin yumuşak etiketleri. Her üye için ayrı çağrılır:
     * sınav bölümünün yanıtı etiketçilerin güveni üstünden de sızmasın.
     */
    class Girdi(val yanitlar: List<OgrenciOlayi>, val kayitlar: List<OgrenciKaydi>, val yumusak: (List<OgrenciOlayi>) -> List<OgrenciOlayi> = { emptyList() })
    /** model null: yanıt yetmedi ya da eğitim durduruldu ([durdu]). Modelin söz hakkı ayrıca sonuc.neden'dedir. */
    class Cevap(val model: OgrenciModeli?, val durdu: Boolean)

    const val UYE = 3
    private const val GUN = 86_400_000L; private const val BLOK = 600_000L; private const val TAMPON = 60_000L
    private const val EN_AZ_ODAK = 10; const val EN_AZ_DAGILMA = 6
    /** Yumuşak etiketin yanıta göre ağırlığı ve toplamının yanıtların kaç katını geçemeyeceği. */
    private const val YUMUSAK_PAY = 0.3f; private const val YUMUSAK_KAT = 3f; /** Gösterinin toplam ağırlığı, yanıtlarınkinin en çok bu kadar katı. */ private const val GOSTERI_KAT = 1.5f; private const val YUMUSAK_EN_COK = 400; /** Saniye. */ private const val BOLUM_EN_COK = 300
    private const val EN_COK_TEK = 0.06f; private const val DUZLE = 0.03f
    private val DUZENLER = floatArrayOf(0.003f, 0.01f, 0.03f, 0.1f, 0.3f); private const val OLAGAN_DUZEN = 0.1f
    private const val ON_ADIM = 1_200; private const val ON_HIZ = 2e-3f; private const val ADIM = 600; /** Bu kadar olaya dek adım sayısı ve seçim aynıdır, sonra kareköküyle büyür. */ private const val OLAGAN = 600; private const val EN_COK_KAT = 3f; /** Bir üyenin eğitimine düşen süre, ms. Yalnız artışı kısar. */ private const val SURE = 1_800_000f; private const val EN_COK_BAKIS = 200; private const val HIZ = 1e-3f; private const val SABIT_ADIM = 200
    private const val BAK = 25; private const val SABIR = 6; private const val SAKLA = 200
    private const val SONUM = 0.01f; /** Ön eğitilmiş ağırlığa bağlılık (L2-SP). */ private const val BAG = 0.05f; private const val BIRAK = 0.15f

    // ---- Yarıda kalan eğitim ----

    /** Biten üyelerin ağırlıkları ve süren üyenin durumu. sakla: arada bir çağrılır, dosyaya yazmak içindir. */
    class Ara(eski: ByteArray?, private val sakla: (ByteArray) -> Unit) {
        internal var iz = 0L; internal var z = 0L; internal val biten = ArrayList<FloatArray>(); internal val egimler = ArrayList<Float>()
        internal var faz = 0; internal var adim = 0; internal var durum: OgrenciDurumu? = null; internal var en: FloatArray? = null; internal var enKayip = Float.MAX_VALUE; internal var enAdim = 0; /** Adım sayısının katı, 0: seçilmedi. Hıza bağlıdır, sürdürülen eğitim aynı katla bitsin diye saklanır. */ internal var kat = 0f
        /** Sürdürülecek bir eğitim var mı. */
        val dolu: Boolean get() = durum != null || biten.isNotEmpty()

        init { if (eski != null && saglam(eski) { c, boy -> require(c.readInt() == ARA_SURUM && c.readInt() == OgrenciModeli.SURUM); iz = c.readLong(); z = c.readLong(); val w = c.readInt(); require(w in 1..boy / 4)
                repeat(c.readInt()) { biten.add(c.dizi(w)); egimler.add(c.readFloat()) }; faz = c.readInt(); adim = c.readInt(); enKayip = c.readFloat(); enAdim = c.readInt(); kat = c.readFloat()
                if (c.readBoolean()) durum = OgrenciDurumu(c.dizi(w), c.dizi(w), c.dizi(w), c.readFloat(), c.dizi(w)); if (c.readBoolean()) en = c.dizi(w); true } == null) bosalt() }

        private fun bosalt() { iz = 0; z = 0; kat = 0f; biten.clear(); egimler.clear(); yeniUye() }
        internal fun yeniUye() { faz = 0; adim = 0; durum = null; en = null; enKayip = Float.MAX_VALUE; enAdim = 0 }
        /** Eğitimin verisi başladığı andakidir. O veri silindiyse ya da değiştiyse baştan başlanır. Dönüş: kullanılacak veri. */
        internal fun basla(g: Girdi, simdi: Long): Girdi {
            fun an(z: Long) = Girdi(g.yanitlar.filter { it.son <= z }, g.kayitlar.filter { it.n > 0 && it.zaman(it.n - 1) <= z }, g.yumusak)
            fun izi(q: Girdi): Long { var h = karma(q.yanitlar.size.toLong()); for (o in q.yanitlar) h = karma(h, o.id, o.b.toLong(), o.s.toLong(), o.p.toRawBits().toLong(), o.agirlik.toRawBits().toLong()); for (k in q.kayitlar) h = karma(h, k.iz()); return h }
            if (dolu && simdi - z in 0..ARA_OMUR) { val q = an(z); if (izi(q) == iz) return q }
            bosalt(); z = simdi; return an(simdi).also { iz = izi(it) } }
        internal fun yaz(boy: Int) = sakla(Saglama.koy(ByteArrayOutputStream().also { b -> val c = DataOutputStream(b); c.writeInt(ARA_SURUM); c.writeInt(OgrenciModeli.SURUM); c.writeLong(iz); c.writeLong(z); c.writeInt(boy); c.writeInt(biten.size)
            for (i in biten.indices) { c.dizi(biten[i]); c.writeFloat(egimler[i]) }; c.writeInt(faz); c.writeInt(adim); c.writeFloat(enKayip); c.writeInt(enAdim); c.writeFloat(kat)
            c.writeBoolean(durum != null); durum?.let { c.dizi(it.w); c.dizi(it.m); c.dizi(it.v); c.writeFloat(it.t); c.dizi(it.d) }; c.writeBoolean(en != null); en?.let(c::dizi) }.toByteArray()))
        private companion object { /** 3: duygu girmez. */ const val ARA_SURUM = 3; const val ARA_OMUR = 3 * GUN }
    }

    // ---- Bölme ----

    /** Yanıtların bölümleri. Aynı grup hep aynı bölümdedir; bölümler iki sınıfta da dengeli dağıtılır. */
    internal class Bolme(yanitlar: List<OgrenciOlayi>, adet: Int) {
        private val gunler = yanitlar.map { Math.floorDiv(it.son, GUN) }.distinct().size
        private val boy = if (gunler >= adet) GUN else BLOK
        private val bolum = HashMap<Long, Int>(); private val olaylar = Array(adet) { ArrayList<OgrenciOlayi>() }
        fun grup(an: Long) = Math.floorDiv(an, boy)
        init { val say = Array(adet) { IntArray(2) }
            for ((g, l) in yanitlar.groupBy { grup(it.son) }.entries.sortedWith(compareBy({ -it.value.count { o -> o.dagilma } }, { -it.value.size }, { it.key }))) { val d = l.count { it.dagilma }; val o = l.size - d
                val i = (0 until adet).minWith(compareBy({ if (d > 0) say[it][1] else say[it][0] }, { say[it][0] + say[it][1] }, { it })); bolum[g] = i; say[i][0] += o; say[i][1] += d; olaylar[i].addAll(l) } }
        fun bolumu(i: Int): List<OgrenciOlayi> = olaylar[i]
        /** [bas, son] süresi i. bölümün grubuna düşüyor ya da onun bir olayına bir dakikadan yakın. */
        fun yasak(i: Int, bas: Long, son: Long) = bolum[grup(bas)] == i || bolum[grup(son)] == i || olaylar[i].any { bas - TAMPON < it.son && son + TAMPON > it.bas }
        fun yasak(i: Int, o: OgrenciOlayi) = yasak(i, o.bas, o.son)
    }

    /** Aynı yöne bakan, birbirine değen yumuşak etiketler tek bölümdür: en çok beş dakikalık bir olayda birleşir, bir örnek sayılır. */
    internal fun birlestir(l: List<OgrenciOlayi>): List<OgrenciOlayi> { val s = ArrayList<OgrenciOlayi>()
        for (g in l.groupBy { it.kayit }.values) { var k = ArrayList<OgrenciOlayi>()
            fun kapat() { if (k.isEmpty()) return; val a = k.sumOf { it.agirlik.toDouble() }.toFloat(); s.add(if (k.size == 1) k[0] else OgrenciOlayi(k[0].id, k[0].kayit, k[0].b, k.maxOf { it.s }, if (a > 0f) k.sumOf { (it.p * it.agirlik).toDouble() }.toFloat() / a else k[0].p, a / k.size, false)); k = ArrayList() }
            for (o in g.sortedWith(compareBy({ it.b }, { it.s }))) { if (k.isNotEmpty() && (o.b > k.maxOf { it.s } || o.dagilma != k[0].dagilma || o.s - k[0].b > BOLUM_EN_COK)) kapat(); k.add(o) }; kapat() }
        return s.filter { it.baslar.isNotEmpty() } }

    // ---- Ağırlık ----

    /** Olayın eğitimdeki payı ve dengelenmiş hedefi. İki sınıfın toplam payı eşittir. */
    internal class Pay(val olay: OgrenciOlayi, val pay: Float, val hedef: Float)
    internal fun paylastir(yanit: List<OgrenciOlayi>, yumusak: List<OgrenciOlayi>, simdi: Long): List<Pay> {
        val a0 = yanit.map { it to it.agirlik * max(0.4f, exp(-(simdi - it.son).coerceAtLeast(0) / (120f * GUN) * 0.6931f)) * if (it.kesin) 1f else 0.5f }
        // Gösteri, doğal yanıtları bastıramaz: bir saatlik bir ileri eğitim yüz yanıttan çok örnek verir.
        val tg = a0.sumOf { if (it.first.gosteri) it.second.toDouble() else 0.0 }.toFloat(); val a = if (tg == 0f) a0 else { val kg = min(1f, max(10f, GOSTERI_KAT * (a0.sumOf { it.second.toDouble() }.toFloat() - tg)) / tg); a0.map { (o, w) -> o to if (o.gosteri) w * kg else w } }
        val y = yumusak.map { it to it.agirlik.coerceIn(0f, 1f) * YUMUSAK_PAY }.filter { it.second > 0f }.sortedByDescending { it.second * abs(it.first.p - 0.5f) }.take(YUMUSAK_EN_COK)
        val ta = a.sumOf { it.second.toDouble() }.toFloat(); val ty = y.sumOf { it.second.toDouble() }.toFloat(); val k = min(1f, max(10f, YUMUSAK_KAT * ta) / max(ty, 1e-6f))
        val l = a + y.map { it.first to it.second * k }; val top = l.sumOf { it.second.toDouble() }.toFloat()
        val s = l.map { (o, w) -> Triple(o, min(w, max(EN_COK_TEK, 1.5f / l.size) * top), o.p.coerceIn(DUZLE, 1 - DUZLE)) }
        var d1 = 0f; var d0 = 0f; for ((_, w, p) in s) { d1 += w * p; d0 += w * (1 - p) }
        return s.map { (o, w, p) -> val u = w * p / d1 / 2; val v = w * (1 - p) / d0 / 2; Pay(o, u + v, u / (u + v)) }
    }

    // ---- Artırma ----

    /**
     * Aynı an, biraz başka kamera açısı, oturuş ve görünürlükle; ham sayılarda. İskelet gövde ekseninde küçük bir 3B dönmeyle döner
     * ve ölçeklenir, bakış, baş ve gövde açısı aynı dönmeyle kayar. Bazı saniyeler, öbekler ve gömü kapanır.
     */
    internal fun artir(p: FloatArray, r: Random) {
        val c = OgrenciGirisi.CIK; val t = OgrenciGirisi.T; fun g(s: Float) = r.nextGaussian().toFloat() * s
        val ya = g(10f).coerceIn(-25f, 25f); val di = g(6f).coerceIn(-15f, 15f); val yu = g(4f).coerceIn(-10f, 10f); val olc = 1f + g(0.06f).coerceIn(-0.15f, 0.15f); val q = donme(ya, di, yu, olc)
        val kay = FloatArray(OgrenciGirisi.AKIS) { k -> when (k) { Akis.GX -> ya / 10f; Akis.GY -> di / 10f; Akis.BX -> ya / 15f; Akis.BY -> di / 15f; in Akis.PX..Akis.GOVDE -> g(0.3f); Akis.KAPAK -> g(0.05f); in Akis.BOYUN until Akis.DISARI -> g(0.3f); else -> 0f } }
        for (i in 0 until t) { val o = i * c
            for (e in Duyu.EKLEMLER.indices) { val b = o + Duyu.ISKELET + 3 * e; val x = p[b]; val y = p[b + 1]; val z = p[b + 2]; for (k in 0..2) p[b + k] = q[3 * k] * x + q[3 * k + 1] * y + q[3 * k + 2] * z }
            p[o + Duyu.GOVDE] += ya; p[o + Duyu.GOVDE + 1] += di; p[o + Duyu.GOVDE + 2] += yu
            for (h in 0..1) { val b = o + Duyu.EL + h * Duyu.EL_BOY; p[b + Duyu.EL_YUZ] *= olc; p[b + Duyu.EL_YUKSEK] *= olc }
            // eyeLookDown ve eyeLookUp: kamera yükselince göz daha aşağı bakıyor görünür. Yüz yoksa NaN kalır.
            val a = o + Duyu.IFADE + 2; if (!p[a].isNaN()) p[a] = (p[a] + di / 60f).coerceIn(0f, 1f); if (!p[a + 1].isNaN()) p[a + 1] = (p[a + 1] - di / 60f).coerceIn(0f, 1f)
            for (k in kay.indices) p[o + OgrenciGirisi.AKIS_YERI + k] += kay[k] }
        if (r.nextFloat() < 0.3f) { val n = 3 + r.nextInt(4); val b = r.nextInt(t - n); p.fill(Float.NaN, b * c, (b + n) * c) }
        for (o in 0 until OgrenciGirisi.OBEKLER) if (r.nextFloat() < 0.1f) for (i in 0 until t) p.fill(Float.NaN, i * c + OgrenciGirisi.OBEK[o], i * c + OgrenciGirisi.OBEK[o + 1])
        if (r.nextFloat() < 0.25f) for (i in 0 until t) p.fill(Float.NaN, i * c + OgrenciGirisi.SAYI, (i + 1) * c)
    }
    /** Ölçekli dönme dizeyi: önce yana (z), sonra öne (x), sonra sağa sola (y). Derece. */
    internal fun donme(ya: Float, di: Float, yu: Float, olc: Float): FloatArray { val k = PI.toFloat() / 180; val a = cos(ya * k); val b = sin(ya * k); val c = cos(di * k); val d = sin(di * k); val e = cos(yu * k); val f = sin(yu * k)
        return floatArrayOf(a * e + b * d * f, -a * f + b * d * e, b * c, c * f, c * e, -d, -b * e + a * d * f, b * f + a * d * e, a * c).also { for (i in it.indices) it[i] *= olc } }

    // ---- Eğitim ----

    /** ag: eğitim için bir çalıştırıcı, yoksa yalnız baş kurulur. dur: ısı ya da kullanım; true olunca kaldığı yer saklanır ve çıkılır. */
    fun egit(girdi: Girdi, simdi: Long, ag: OgrenciCalistirici?, ara: Ara, dur: () -> Boolean): Cevap {
        val g = ara.basla(girdi, simdi); val yanit = g.yanitlar.filter { it.baslar.isNotEmpty() && it.onayli && !it.gosteri }.distinctBy { it.id }.sortedWith(compareBy({ it.son }, { it.id })); val kesin = yanit.filter { it.kesin }; val gosteri = g.yanitlar.filter { it.baslar.isNotEmpty() && it.onayli && it.gosteri }.sortedWith(compareBy({ it.son }, { it.bas }))
        val bol = Bolme(kesin, UYE); if ((0 until UYE).any { i -> kesin.filter { !bol.yasak(i, it) }.let { l -> l.count { it.dagilma } < 2 || l.count { !it.dagilma } < 2 } }) return Cevap(null, false)
        val pencereler = g.kayitlar.flatMap { k -> k.baslar(OgrenciGirisi.T / 2).map { k to it } }
        val uyeler = ArrayList<OgrenciUyesi>(); val basL = HashMap<Long, Float>(); val agL = HashMap<Long, Float>(); var bozuk = ag == null
        for (i in 0 until UYE) {
            if (dur()) { if (ara.dolu && ag != null) ara.yaz(ag.boy); return Cevap(null, true) }
            val egitim = yanit.filter { !bol.yasak(i, it) }; val yumusak = birlestir(g.yumusak(egitim).filter { !it.onayli && !bol.yasak(i, it) })
            val serbest = pencereler.filter { (k, b) -> !bol.yasak(i, k.zaman(b), k.zaman(b + OgrenciGirisi.T - 1)) }
            val olcek = OgrenciOlcegi.kur(serbest + egitim.flatMap { o -> o.baslar.map { o.kayit to it } })
            // Gösteri yalnız öğretir. Sınav, erken durdurma ve ayar seçimi doğal yanıtlardandır; aynı günün ya da bir dakika yakınının gösterisi onların eğitimine de girmez.
            val ogretim = egitim + gosteri.filter { !bol.yasak(i, it) }; val ic = Bolme(egitim.filter { it.kesin }, UYE); val (bas, be) = basKur(ogretim, yumusak, olcek, ic, simdi)
            for (o in bol.bolumu(i)) basL[o.id] = bas.puan(son(o, olcek), uzun(o)) * be
            var w: FloatArray? = null; var ae = 1f
            if (!bozuk) { val s = agKur(ag!!, i, ogretim, yumusak, serbest, olcek, ic, simdi, ara, dur)
                if (s == null) { ara.yaz(ag.boy); return Cevap(null, true) }
                if (s.first.isEmpty()) bozuk = true else { w = s.first; ae = s.second; for (o in bol.bolumu(i)) agL[o.id] = ag.yargila(son(o, olcek)) * ae } }
            uyeler.add(OgrenciUyesi(olcek, bas, be, w, ae))
        }
        val gun = kesin.map { Math.floorDiv(it.son, GUN) }.distinct().size; val sb = sinav(kesin, basL)
        val sa = if (bozuk || agL.values.any { !it.isFinite() }) null else sinav(kesin, agL)
        // Üçüncü aday: ikisinin ortalaması. Söz ancak öndekinden belirgin iyiyse onundur.
        val onde = sa != null && agOnde(kesin, basL, agL); val ortaL = if (sa == null) emptyMap() else basL.filterKeys { it in agL }.mapValues { (k, l) -> (l + agL[k]!!) / 2 }; val so = if (sa == null) null else sinav(kesin, ortaL)
        return Cevap(OgrenciModeli(if (sa == null) uyeler.map { OgrenciUyesi(it.olcek, it.bas, it.basEgimi, null, 1f) } else uyeler, OgrenciModeli.Sonuc(simdi, gun, sb, sa, onde, so, so != null && agOnde(kesin, if (onde) agL else basL, ortaL))), false)
    }

    private fun son(o: OgrenciOlayi, olcek: OgrenciOlcegi) = olcek.giris(o.kayit.pencere(o.baslar[0]), o.kayit.yer)
    private fun uzun(o: OgrenciOlayi) = o.kayit.uzun(o.baslar[0])

    /** Baş, düzenini iç bölmede seçer. İkinci değer: iç bölmede görülmemiş logitlerden çıkan eğim. */
    private fun basKur(yanit: List<OgrenciOlayi>, yumusak: List<OgrenciOlayi>, olcek: OgrenciOlcegi, ic: Bolme, simdi: Long): Pair<OgrenciBasi, Float> {
        val oz = HashMap<OgrenciOlayi, FloatArray>()
        // Olayın pencereleri tek örnekte birleşir: uzun bölüm, kısa bölümden çok sayılmaz.
        fun ozellik(o: OgrenciOlayi) = oz.getOrPut(o) { val l = o.baslar.map { OgrenciBasi.ozellik(olcek.giris(o.kayit.pencere(it), o.kayit.yer), o.kayit.uzun(it)) }; FloatArray(OgrenciBasi.BOY) { k -> var t = 0f; for (q in l) t += q[k]; t / l.size } }
        fun kur(a: List<OgrenciOlayi>, y: List<OgrenciOlayi>, d: Float): OgrenciBasi { val s = paylastir(a, y, simdi); return OgrenciBasi.kur(s.map { ozellik(it.olay) }, FloatArray(s.size) { s[it].hedef }, FloatArray(s.size) { s[it].pay }, d) }
        val ayrik = (0 until UYE).map { i -> Triple(ic.bolumu(i), yanit.filter { !ic.yasak(i, it) }, yumusak.filter { !ic.yasak(i, it) }) }.filter { (s, a, _) -> s.isNotEmpty() && a.any { it.kesin && it.dagilma } && a.any { it.kesin && !it.dagilma } }
        val sinif = ayrik.flatMap { it.first }.groupBy { it.dagilma }; if (sinif.size < 2 || sinif.values.any { it.size < 3 }) return kur(yanit, yumusak, OLAGAN_DUZEN) to 1f
        var en = Float.MAX_VALUE; var d = OLAGAN_DUZEN; var logit = emptyList<Pair<Float, Boolean>>()
        // Çok olayda düzen, her kattan eşit aralıklı bir örnekle seçilir; baş yine hepsinden kurulur.
        val ornek = ayrik.map { (s, a, y) -> Triple(s, OgrenciSecimi.dengeli(a, OLAGAN, OgrenciOlayi::dagilma), y) }
        for (q in DUZENLER) { val l = ornek.flatMap { (s, a, y) -> val b = kur(a, y, q); s.map { o -> b.puan(son(o, olcek), uzun(o)) to o.dagilma } }; val e = egim(l); val k = dengeli(l.map { kayip(it.first * e, it.second) to it.second }); if (k < en - 1e-3f) { en = k; d = q; logit = l } }
        return kur(yanit, yumusak, d) to egim(logit)
    }

    /** Sınıf başına ortalamaların ortalaması. */
    private fun dengeli(l: List<Pair<Float, Boolean>>): Float = l.groupBy { it.second }.values.map { s -> s.sumOf { it.first.toDouble() } / s.size }.average().toFloat()
    /** Logitin çarpanı: abartılı modelde 1'den küçük. Az olayda 1'e yakın kalır. Kararın yönünü değiştirmez. */
    internal fun egim(l: List<Pair<Float, Boolean>>): Float = generateSequence(0.2f) { it * 1.15f }.takeWhile { it < 2f }.minByOrNull { e -> dengeli(l.map { kayip(it.first * e, it.second) to it.second }) + 0.5f * ln(e) * ln(e) / max(1, l.size) } ?: 1f

    /** Bir üyenin ağı: etiketsiz ön eğitim, ardından yumuşak etiketli eğitim. null: durduruldu. Boş dizi: sayı bozuldu. */
    private fun agKur(ag: OgrenciCalistirici, i: Int, yanit: List<OgrenciOlayi>, yumusak: List<OgrenciOlayi>, serbest: List<Pair<OgrenciKaydi, Int>>, olcek: OgrenciOlcegi, ic: Bolme, simdi: Long, ara: Ara, dur: () -> Boolean): Pair<FloatArray, Float>? {
        fun durum(w: FloatArray, d: FloatArray = w) = OgrenciDurumu(w, FloatArray(ag.boy), FloatArray(ag.boy), 0f, d)
        if (i < ara.biten.size) { ag.koy(durum(ara.biten[i])); return ara.biten[i] to ara.egimler[i] }
        // Erken durdurma: yalnız kullanıcının yanıtları, sınav bölümünden değil. İki yanıttan da yeterince yoksa adım sayısı sabittir.
        val bak = (0 until UYE).firstOrNull { b -> val s = ic.bolumu(b); val k = yanit.filter { it.kesin && !ic.yasak(b, it) }; s.count { it.dagilma } >= 3 && s.count { !it.dagilma } >= 3 && k.count { it.dagilma } >= 3 && k.count { !it.dagilma } >= 3 }
        val bakis = if (bak == null) emptyList() else OgrenciSecimi.dengeli(ic.bolumu(bak), EN_COK_BAKIS, OgrenciOlayi::dagilma).map { son(it, olcek) to it.dagilma }
        val s = paylastir(if (bak == null) yanit else yanit.filter { !ic.yasak(bak, it) }, if (bak == null) yumusak else yumusak.filter { !ic.yasak(bak, it) }, simdi)
        val sec = if (bak == null) serbest else serbest.filter { (k, b) -> !ic.yasak(bak, k.zaman(b), k.zaman(b + OgrenciGirisi.T - 1)) }
        if (ara.kat == 0f) { val k = sqrt(yanit.size / OLAGAN.toFloat()).coerceIn(1f, EN_COK_KAT); ara.kat = if (k == 1f) 1f else min(k, max(1f, SURE / ((ON_ADIM + ADIM) * hizOlc(ag, s, olcek)))) }
        val kat = ara.kat; val on = if (sec.size < 2 * OgrenciGirisi.YIGIN) 0 else (sec.size * 6 / OgrenciGirisi.YIGIN).coerceIn(100, (ON_ADIM * kat).toInt()); val toplam = if (bak == null) SABIT_ADIM else (ADIM * kat).toInt()
        ag.koy(ara.durum ?: Random(karma(11, i.toLong())).let { r -> durum(ag.kur(FloatArray(ag.boy) { r.nextGaussian().toFloat() })) })
        var dayanak = ara.durum?.d ?: FloatArray(ag.boy)
        /** Kaldığı yeri ara'ya alır. false: sayı bozulmuş. */
        fun al(): Boolean { val q = ag.al(); if (!q.saglam) return false; ara.durum = OgrenciDurumu(q.w, q.m, q.v, q.t, dayanak); return true }
        val y = Yigin(olcek)
        while (true) {
            if (ara.faz == 0 && ara.adim >= on) { if (!al()) return FloatArray(0) to 1f; dayanak = ara.durum!!.w; ara.durum = durum(dayanak); ag.koy(ara.durum!!); ara.faz = 1; ara.adim = 0 }
            if (ara.faz == 1 && (ara.adim >= toplam || bak != null && ara.adim - ara.enAdim >= SABIR * (BAK * kat).toInt() && ara.adim >= 100)) break
            if (dur()) { return if (al()) null else FloatArray(0) to 1f }
            // Rastgelelik adımın numarasından gelir: yarıda kesilen eğitim kesintisiz olanla aynı sonucu verir.
            val r = Random(karma(29, i.toLong(), ara.faz.toLong(), ara.adim.toLong()))
            val k = if (ara.faz == 0) { y.onDoldur(sec, r); ag.onegit(y.x, y.tam, y.maske, y.kapi, hiz(ON_HIZ, ara.adim, on), SONUM) } else { y.doldur(s, r); ag.egit(y.x, y.y, y.a, y.kapi, hiz(HIZ, ara.adim, toplam), SONUM, BAG) }
            ara.adim++; if (!k.isFinite()) return FloatArray(0) to 1f
            if (ara.faz == 1 && bak != null && ara.adim % (BAK * kat).toInt() == 0) { val q = dengeli(bakis.map { (x, d) -> kayip(ag.yargila(x), d) to d }); if (!q.isFinite()) return FloatArray(0) to 1f; if (q < ara.enKayip - 1e-3f) { ara.enKayip = q; ara.enAdim = ara.adim; ara.en = ag.al().w } }
            if (ara.adim % SAKLA == 0) { if (!al()) return FloatArray(0) to 1f; ara.yaz(ag.boy) }
        }
        val w = ara.en ?: ag.al().w; if (w.any { !it.isFinite() }) return FloatArray(0) to 1f
        ag.koy(durum(w)); val e = if (bakis.isEmpty()) 0.7f else egim(bakis.map { (x, d) -> ag.yargila(x) to d })
        ara.biten.add(w); ara.egimler.add(e); ara.yeniUye(); ara.yaz(ag.boy); return w to e
    }
    /** Bir adımın bu tabletteki süresi, ms. Ağın durumu sonra baştan konur. */
    private fun hizOlc(ag: OgrenciCalistirici, s: List<Pay>, olcek: OgrenciOlcegi): Float { val y = Yigin(olcek); val z = FloatArray(ag.boy); ag.koy(OgrenciDurumu(ag.kur(z), z, z, 0f, z)); var en = Float.MAX_VALUE
        repeat(6) { val b = System.nanoTime(); y.doldur(s, Random(it.toLong())); ag.egit(y.x, y.y, y.a, y.kapi, 0f, 0f, 0f); if (it > 1) en = min(en, (System.nanoTime() - b) / 1e6f) }; return en }
    /** Kısa ısınma, sonra yavaşça iner. */
    private fun hiz(en: Float, adim: Int, toplam: Int) = en * min(1f, (adim + 1) / (toplam * 0.05f + 1)) * (0.05f + 0.475f * (1 + cos(PI.toFloat() * adim / toplam)))

    /** Bir adımın girişleri. Diziler adımdan adıma yeniden kullanılır. */
    internal class Yigin(private val olcek: OgrenciOlcegi) {
        private val boy = OgrenciGirisi.T * OgrenciGirisi.GIR; private val cik = OgrenciGirisi.T * OgrenciGirisi.CIK
        val x = FloatArray(OgrenciGirisi.YIGIN * boy); val y = FloatArray(OgrenciGirisi.YIGIN); val a = FloatArray(OgrenciGirisi.YIGIN) { 1f }; val kapi = FloatArray(OgrenciGirisi.YIGIN * OgrenciGirisi.KAPI)
        val tam = FloatArray(OgrenciGirisi.YIGIN * cik); val maske = FloatArray(OgrenciGirisi.YIGIN * cik); private val oteki = FloatArray(boy)
        private fun birak(r: Random) { for (i in kapi.indices) kapi[i] = if (r.nextFloat() < BIRAK) 0f else 1f / (1 - BIRAK) }

        /** Olay payıyla çekilir, içinden rastgele bir 24 saniye alınır, artırılır. Yarısı başka bir olayla karıştırılır. */
        fun doldur(s: List<Pay>, r: Random) { birak(r)
            fun cek(): Pay { var q = r.nextFloat() * s.sumOf { it.pay.toDouble() }.toFloat(); for (p in s) { q -= p.pay; if (q <= 0f) return p }; return s.last() }
            fun koy(o: OgrenciOlayi, h: FloatArray, u: Int) { val e = o.b + r.nextInt(max(1, o.s - o.b - OgrenciGirisi.T + 1)); val p = o.kayit.pencere(if (e + OgrenciGirisi.T <= o.s && o.kayit.tam(e)) e else o.baslar[r.nextInt(o.baslar.size)]); artir(p, r); olcek.giris(p, o.kayit.yer, h, u) }
            for (i in 0 until OgrenciGirisi.YIGIN) { val p = cek(); koy(p.olay, x, i * boy); y[i] = p.hedef
                if (r.nextBoolean()) { val q = cek(); koy(q.olay, oteki, 0); val k = 0.6f + 0.4f * r.nextFloat(); for (j in 0 until boy) x[i * boy + j] = k * x[i * boy + j] + (1 - k) * oteki[j]; y[i] = k * p.hedef + (1 - k) * q.hedef } } }

        /** Etiketsiz bir an; öbek öbek kısa bölümleri kapatılır, ağ onları çevresinden geri kurar. Bilinmeyen yer sorulmaz. */
        fun onDoldur(l: List<Pair<OgrenciKaydi, Int>>, r: Random) { birak(r); maske.fill(0f); val g = OgrenciGirisi.GIR; val c = OgrenciGirisi.CIK; val s = OgrenciGirisi.SAYI
            for (i in 0 until OgrenciGirisi.YIGIN) { val (k, b) = l[r.nextInt(l.size)]; val u = i * boy; olcek.giris(k.pencere(b), k.yer, x, u)
                for (t in 0 until OgrenciGirisi.T) { x.copyInto(tam, i * cik + t * c, u + t * g, u + t * g + s); x.copyInto(tam, i * cik + t * c + s, u + t * g + 2 * s, u + t * g + 2 * s + Duyu.GOMU) }
                for (o in 0..OgrenciGirisi.OBEKLER) repeat(2) { if (r.nextFloat() < 0.6f) { val n = 3 + r.nextInt(5); val bas = r.nextInt(OgrenciGirisi.T - n + 1)
                    for (t in bas until bas + n) { val e = u + t * g; val m = i * cik + t * c
                        if (o == OgrenciGirisi.OBEKLER) { if (x[e + g - 1] > 0f) { x[e + g - 1] = 0f; for (q in 0 until Duyu.GOMU) { x[e + 2 * s + q] = 0f; maske[m + s + q] = 0.5f } } }
                        else for (q in OgrenciGirisi.OBEK[o] until OgrenciGirisi.OBEK[o + 1]) if (x[e + s + q] > 0f) { x[e + q] = 0f; x[e + s + q] = 0f; maske[m + q] = 1f } } } } } }
    }

    // ---- Sınav ve kapı ----

    /** l: olay başına, onu görmemiş üyenin logiti. */
    internal fun sinav(kesin: List<OgrenciOlayi>, l: Map<Long, Float>): OgrenciModeli.Sinav {
        val q = kesin.filter { it.id in l }; fun dogru(o: OgrenciOlayi) = (l[o.id]!! > 0f) == o.dagilma
        fun sayi(d: Boolean) = q.filter { it.dagilma == d }.let { s -> AgModeli.Sayi(s.count(::dogru), s.size) }
        val o = sayi(false); val d = sayi(true); val k = if (o.n == 0 || d.n == 0) Float.MAX_VALUE else dengeli(q.map { kayip(l[it.id]!!, it.dagilma) to it.dagilma })
        // Bugünkü yöntemle, ikisinin de yargısı olan aynı olaylarda. Farkın hatası yalnız birinin bildiği olaylardan gelir.
        var fark = 0.0; var v = 0.0; val ortak = q.filter { it.simdiki.isFinite() }.groupBy { it.dagilma }
        if (ortak.size == 2) for (s in ortak.values) { val f = s.map { (if (dogru(it)) 1 else 0) - (if ((it.simdiki > 0f) == it.dagilma) 1 else 0) }; fark += f.average() / 2; v += (f.count { it != 0 } + 1.0) / (s.size + 2) / s.size / 4 }
        return OgrenciModeli.Sinav(o, d, k, when { !k.isFinite() || o.n < EN_AZ_ODAK || d.n < EN_AZ_DAGILMA -> OgrenciModeli.Neden.AZ_ORNEK
            Kurul.guvenPayi(o, d) <= 0f -> OgrenciModeli.Neden.AYIRAMADI; fark < -sqrt(v) -> OgrenciModeli.Neden.KOTU; else -> OgrenciModeli.Neden.SOZ })
    }

    /** Ağ, aynı olaylarda baştan bir standart hatadan çok daha az yanılıyor mu. Az olayda hata büyüktür, söz başta kalır. */
    internal fun agOnde(kesin: List<OgrenciOlayi>, bas: Map<Long, Float>, ag: Map<Long, Float>): Boolean { var fark = 0.0; var v = 0.0
        for (s in kesin.filter { it.id in bas && it.id in ag }.groupBy { it.dagilma }.values) { val f = s.map { (kayip(bas[it.id]!!, it.dagilma) - kayip(ag[it.id]!!, it.dagilma)).toDouble() }; val m = f.average(); fark += m / 2; v += (f.sumOf { (it - m) * (it - m) } + 0.5) / s.size / s.size / 4 }
        return fark > sqrt(v) }
}

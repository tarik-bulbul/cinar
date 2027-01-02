package com.tarikbulbul.cinar.cekirdek

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.asin
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Ortam: kamera açısı ile kullanıcının algılanan duruşu arasındaki ilişki. İmza iki bölümdür:
 *  - kamera: tabletin eğimi, yüzün karedeki yeri ve büyüklüğü, gövdenin kameraya göre açısı,
 *  - algılanan duruş: boyun yüksekliği, öne ve yana eğilme, başın ve bakışın dikeyi, ele dayanma payı.
 * İki ayrı yerde bu ilişki benziyorsa ikisi aynı ortamdır: aynı olağan (Baz) ve aynı karşılaştırma grubu. Benzemiyorsa ortam
 * yenidir, kişinin oradaki olağanı baştan öğrenilir.
 */
object OrtamImzasi {
    const val BOY = 13
    private val OLCEK = floatArrayOf(8f, 8f, 0.3f, 0.3f, 0.6f, 0.6f, 0.15f, 0.15f, 0.15f, 0.5f, 0.6f, 0.5f, 0.3f)
    val ADLAR = arrayOf("tablet eğimi", "tablet yatıklığı", "yüzün yeri yatay", "yüzün yeri dikey", "yakınlık", "gövde açısı", "boyun", "öne eğilme", "yana eğilme", "baş dikey", "bakış dikey", "baş yatay", "ele dayanma")

    /** heceler: ham heceler, en az 2 dakika. egim: yerçekimi yönü (tablet), yoksa null. */
    fun kur(heceler: List<FloatArray>, egim: FloatArray?): FloatArray? {
        if (heceler.size < 30) return null
        fun med(k: Int): Float { val l = heceler.map { it[k] }.filter { !it.isNaN() }.sorted(); return if (l.size < heceler.size / 4) Float.NaN else l[l.size / 2] }
        val g = egim?.takeIf { it.size >= 3 }?.let { e -> val n = sqrt(e[0] * e[0] + e[1] * e[1] + e[2] * e[2]); if (n < 1e-3f) null else floatArrayOf(asin((e[2] / n).coerceIn(-1f, 1f)) * 57.3f, asin((e[0] / n).coerceIn(-1f, 1f)) * 57.3f) }
        val el = heceler.mapNotNull { h -> h[Hece.EL].takeIf { !it.isNaN() } }.let { l -> if (l.size < 10) Float.NaN else l.count { it < 0.6f }.toFloat() / l.size }
        return floatArrayOf(g?.get(0) ?: Float.NaN, g?.get(1) ?: Float.NaN, med(Hece.YER_X), med(Hece.YER_Y), med(Hece.YAKIN), med(Hece.GOVDE),
            med(Hece.BOYUN), med(Hece.ONE), med(Hece.YANA), med(Hece.BY), med(Hece.GY), med(Hece.BX), el)
    }

    /** Ortalama ölçekli fark. Birinde bilinmeyen ölçü katılmaz; 1 belirgin farktır. */
    fun uzaklik(a: FloatArray, b: FloatArray): Float {
        var t = 0f; var n = 0
        for (k in 0 until BOY) { val d = a[k] - b[k]; if (d.isNaN()) continue; val q = d / OLCEK[k]; t += q * q; n++ }
        return if (n < 4) Float.MAX_VALUE else sqrt(t / n)
    }

    /** İki imzayı en çok ayıran ölçüler: raporda "neden farklı ortam" sorusunun yanıtı. */
    fun farklar(a: FloatArray, b: FloatArray): List<Int> = (0 until BOY).filter { !(a[it] - b[it]).isNaN() }.sortedByDescending { kotlin.math.abs(a[it] - b[it]) / OLCEK[it] }.take(2)
}

class Ortam(val id: Int, var ad: String, var imza: FloatArray, var n: Int, var ilk: Long, var son: Long, var sure: Long) {
    /** Bu ortamda görülen hecelerden seçilmiş örnek. Olağan (Baz) bundan çıkar. */
    internal val ornek = ArrayList<FloatArray>(); internal var gorulen = 0L
    @Volatile var baz: Baz? = null; private set

    fun hece(h: FloatArray, r: kotlin.random.Random) {
        gorulen++
        // Hazne örneklemesi: eski ve yeni günler aynı şansla kalır.
        if (ornek.size < HAZNE) ornek.add(h.copyOf()) else { val i = (r.nextDouble() * gorulen).toLong(); if (i < HAZNE) ornek[i.toInt()] = h.copyOf() }
        if (gorulen % 30 == 0L || baz == null && ornek.size >= 15) baz = Baz.kur(ornek)
    }

    companion object { const val HAZNE = 400 }
}

/** Ortamların listesi ve eşlemesi. Ortamlar arası karşılaştırmanın grupları buradan gelir. */
class Ortamlar {
    val liste = ArrayList<Ortam>()
    private val r = kotlin.random.Random(20261228)

    fun bul(id: Int) = liste.firstOrNull { it.id == id }

    /** İmzaya en yakın ortam; yeterince yakın değilse yenisi açılır. */
    fun ata(imza: FloatArray, z: Long): Ortam {
        val e = liste.map { it to OrtamImzasi.uzaklik(it.imza, imza) }.minByOrNull { it.second }
        if (e != null && e.second <= AYNI) { val o = e.first; val w = min(o.n, 30).toFloat()
            o.imza = FloatArray(OrtamImzasi.BOY) { k -> val a = o.imza[k]; val b = imza[k]; if (a.isNaN()) b else if (b.isNaN()) a else (a * w + b) / (w + 1) }
            o.n++; o.son = z; return o }
        val id = (liste.maxOfOrNull { it.id } ?: 0) + 1
        if (liste.size >= EN_COK) liste.remove(liste.minByOrNull { it.son }!!)
        return Ortam(id, "Ortam " + id, imza.copyOf(), 1, z, z, 0L).also { liste.add(it) }
    }

    /** Birbirine çok benzeyen iki ortam birleşir: aynı yer, iki ölçümle. Dönüş: (kalan, silinen) çiftleri. */
    fun birlestir(): List<Pair<Int, Int>> {
        val l = ArrayList<Pair<Int, Int>>()
        while (true) {
            var en: Pair<Ortam, Ortam>? = null; var ed = Float.MAX_VALUE
            for (i in liste.indices) for (j in i + 1 until liste.size) { val d = OrtamImzasi.uzaklik(liste[i].imza, liste[j].imza); if (d < ed) { ed = d; en = liste[i] to liste[j] } }
            if (en == null || ed > AYNI * 0.6f) break
            val (a, b) = if (en.first.n >= en.second.n) en else en.second to en.first
            a.n += b.n; a.sure += b.sure; a.ilk = min(a.ilk, b.ilk); a.son = max(a.son, b.son); for (h in b.ornek) a.hece(h, r)
            liste.remove(b); l.add(a.id to b.id)
        }
        return l
    }

    fun hece(id: Int, h: FloatArray) { bul(id)?.hece(h, r) }

    fun yaz(): ByteArray {
        val y = liste.joinToString("\n") { o -> listOf(o.id.toString(), o.ad.replace('\t', ' ').replace('\n', ' '), o.n.toString(), o.ilk.toString(), o.son.toString(), o.sure.toString(), o.imza.joinToString(" "), o.ornek.size.toString()).joinToString("\t") }.toByteArray()
        val n = liste.sumOf { it.ornek.size }
        val b = ByteBuffer.allocate(8 + y.size + n * Hece.D * 2).order(ByteOrder.LITTLE_ENDIAN).putInt(SURUM).putInt(y.size).put(y)
        for (o in liste) for (h in o.ornek) for (x in h) b.putShort(if (x.isNaN()) Short.MIN_VALUE else (x * 1000).roundToInt().coerceIn(-32_767, 32_767).toShort())
        return b.array()
    }

    fun oku(m: ByteArray): Boolean = try {
        val b = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN); require(b.getInt() == SURUM)
        val y = ByteArray(b.getInt()); b.get(y); liste.clear()
        if (y.isNotEmpty()) for (s in String(y).split('\n')) { val p = s.split('\t')
            val o = Ortam(p[0].toInt(), p[1], p[6].split(' ').map { it.toFloat() }.toFloatArray().also { require(it.size == OrtamImzasi.BOY) }, p[2].toInt(), p[3].toLong(), p[4].toLong(), p[5].toLong())
            repeat(p[7].toInt()) { o.hece(FloatArray(Hece.D) { b.getShort().let { v -> if (v == Short.MIN_VALUE) Float.NaN else v / 1000f } }, r) }
            liste.add(o) }
        true
    } catch (e: Exception) { liste.clear(); false }

    companion object { const val AYNI = 1f; const val EN_COK = 12; private const val SURUM = 1 }
}

/**
 * Oturum boyunca ortamı izler: ilk 3 dakikadan imza çıkar, ortam atanır; sonra her 5 dakikada denetlenir. Kamera açısı ile duruş
 * ilişkisi belirgin biçimde değiştiyse (iki denetim üst üste) ortam değişmiş sayılır.
 */
class OrtamIzleyici(private val ortamlar: Ortamlar) {
    private val son = ArrayDeque<FloatArray>(); private var sayac = 0; private var uzak = 0
    var ortam: Ortam? = null; private set
    /** Ortam bu oturumda kaç kez değişti. */
    var degisim = 0; private set

    fun sifirla() { son.clear(); sayac = 0; uzak = 0; ortam = null; degisim = 0 }

    /** Dönüş: ortam değiştiyse (ya da ilk kez atandıysa) true. */
    fun hece(z: Long, h: FloatArray, egim: FloatArray?): Boolean {
        son.addLast(h); while (son.size > PENCERE) son.removeFirst(); sayac++
        ortam?.let { ortamlar.hece(it.id, h); it.sure += 4_000L }
        val o = ortam
        if (o == null) { if (son.size < 45) return false; val i = OrtamImzasi.kur(son.toList(), egim) ?: return false; ortam = ortamlar.ata(i, z); sayac = 0; return true }
        if (sayac % PENCERE != 0) return false
        val i = OrtamImzasi.kur(son.toList(), egim) ?: return false
        uzak = if (OrtamImzasi.uzaklik(o.imza, i) > Ortamlar.AYNI * 1.6f) uzak + 1 else 0
        if (uzak < 2) return false
        uzak = 0; degisim++; ortam = ortamlar.ata(i, z); return true
    }

    private companion object { const val PENCERE = 75 }
}

/**
 * Kişi imzası: beden oranları (kulaklar arası, gözler arası, ağız genişliği ve burnun omuzlara uzaklığı, omuz genişliğine göre).
 * Kamera uzaklığından ve açısından az etkilenir. Hüküm vermez, yalnız "bu oturumda başka biri olabilir" der: o oturumun
 * dizileri kişisel eğitime girmez, raporda işaretlenir. Gerçek kamerada sınanmamıştır, eşik bilerek geniş tutulmuştur.
 */
object Kimlik {
    const val BOY = 4

    fun olc(dunya: FloatArray, gorunur: FloatArray): FloatArray? {
        if (dunya.size < 99 || gorunur.size < 33 || gorunur[11] < 0.7f || gorunur[12] < 0.7f) return null
        fun u(a: Int, b: Int): Float { var t = 0f; for (k in 0..2) { val d = dunya[a * 3 + k] - dunya[b * 3 + k]; t += d * d }; return sqrt(t) }
        val omuz = u(11, 12); if (omuz < 0.1f) return null
        fun g(vararg i: Int) = i.all { gorunur[it] > 0.7f }
        val o = FloatArray(BOY) { Float.NaN }
        if (g(7, 8)) o[0] = u(7, 8) / omuz; if (g(2, 5)) o[1] = u(2, 5) / omuz; if (g(9, 10)) o[2] = u(9, 10) / omuz
        if (g(0)) { var t = 0f; for (k in 0..2) { val d = dunya[k] - (dunya[33 + k] + dunya[36 + k]) / 2; t += d * d }; o[3] = sqrt(t) / omuz }
        return o.takeIf { v -> v.count { !it.isNaN() } >= 2 }
    }

    /** Ölçülerin ortancası. */
    fun orta(l: List<FloatArray>): FloatArray? = if (l.size < 20) null else FloatArray(BOY) { k -> l.map { it[k] }.filter { !it.isNaN() }.sorted().let { if (it.size < 10) Float.NaN else it[it.size / 2] } }

    /** Kişinin kayıtlı imzası. n: kaç oturumdan. */
    class Profil(val orta: FloatArray, val n: Int) {
        fun uzaklik(o: FloatArray): Float { var t = 0f; var c = 0; for (k in 0 until BOY) { val d = o[k] - orta[k]; if (d.isNaN()) continue; val q = d / max(0.06f * orta[k], 0.02f); t += q * q; c++ }; return if (c < 2) 0f else sqrt(t / c) }
        fun farkli(o: FloatArray) = n >= 3 && uzaklik(o) > 3f
        fun ekle(o: FloatArray): Profil { val w = min(n, 20).toFloat(); return Profil(FloatArray(BOY) { k -> if (orta[k].isNaN()) o[k] else if (o[k].isNaN()) orta[k] else (orta[k] * w + o[k]) / (w + 1) }, n + 1) }
        fun yaz() = n.toString() + " " + orta.joinToString(" ")
        companion object { fun oku(m: String?): Profil? = m?.split(' ')?.takeIf { it.size == BOY + 1 }?.let { p -> runCatching { Profil(FloatArray(BOY) { p[it + 1].toFloat() }, p[0].toInt()) }.getOrNull() } }
    }
}

/**
 * Hece arşivi: ölçümün bütününden 4 saniyelik özetler, gün gün. Görüntü içermez. Yanıtlar sonradan geldiğinde dizi buradan kesilir;
 * algoritma gelişince bütün kayıt yeniden kullanılabilir. Bir kayıt 78 bayt, saatte yaklaşık 70 KB.
 */
class HeceKaydi(val z: Long, val oturum: Long, val ortam: Int, val isi: Int, val yer: Int, /** Motorun dalgınlık yargısı, yüzde. */ val motor: Int, /** Seyir modelinin dağılma olasılığı, yüzde; yoksa -1. */ val seyir: Int, val h: FloatArray)

object Arsiv {
    private const val SURUM = 1; private const val KAYIT = 8 + 8 + 2 + 2 + 2 + 1 + 1 + Hece.D * 2
    const val GUN = 86_400_000L

    fun gunu(z: Long) = z / GUN

    fun yaz(l: List<HeceKaydi>): ByteArray {
        val b = ByteBuffer.allocate(8 + l.size * KAYIT).order(ByteOrder.LITTLE_ENDIAN).putInt(SURUM).putInt(l.size)
        for (k in l) { b.putLong(k.z).putLong(k.oturum).putShort(k.ortam.toShort()).putShort(k.isi.toShort()).putShort(k.yer.toShort()).put(k.motor.coerceIn(-1, 100).toByte()).put(k.seyir.coerceIn(-1, 100).toByte())
            for (x in k.h) b.putShort(if (x.isNaN()) Short.MIN_VALUE else (x * 1000).roundToInt().coerceIn(-32_767, 32_767).toShort()) }
        return b.array()
    }

    fun oku(m: ByteArray): List<HeceKaydi>? = try {
        val b = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN); require(b.getInt() == SURUM); val n = b.getInt(); require(n >= 0 && b.remaining() == n * KAYIT)
        List(n) { HeceKaydi(b.getLong(), b.getLong(), b.getShort().toInt(), b.getShort().toInt(), b.getShort().toInt(), b.get().toInt(), b.get().toInt(), FloatArray(Hece.D) { b.getShort().let { v -> if (v == Short.MIN_VALUE) Float.NaN else v / 1000f } }) }
    } catch (e: Exception) { null }
}

/** Seyir modelinin etiketi: yanıtın anı ve türü. Dizi arşivden kesilir. */
class SeyirEtiketi(val z: Long, val etiket: Int, val kaynak: Int, val oturum: Long, val isi: Int, val yer: Int, val ortam: Int, /** Kişi imzası farklı çıktıysa eğitime girmez. */ val kisiFarkli: Boolean, /** "Ne zamandır böyleydin" yanıtı, ms. 0: bilinmiyor. */ val sure: Long = 0) {
    fun sureli(s: Long) = SeyirEtiketi(z, etiket, kaynak, oturum, isi, yer, ortam, kisiFarkli, s)
    fun yaz() = listOf(z, etiket, kaynak, oturum, isi, yer, ortam, if (kisiFarkli) 1 else 0).joinToString(" ") + if (sure > 0) " $sure" else ""
    companion object {
        fun oku(m: String): List<SeyirEtiketi> = m.split('\n').mapNotNull { s -> val p = s.split(' '); if (p.size !in 8..9) null else runCatching { SeyirEtiketi(p[0].toLong(), p[1].toInt(), p[2].toInt(), p[3].toLong(), p[4].toInt(), p[5].toInt(), p[6].toInt(), p[7] == "1", p.getOrNull(8)?.toLong() ?: 0) }.getOrNull() }
        fun yaz(l: List<SeyirEtiketi>) = l.joinToString("\n") { it.yaz() }
    }
}

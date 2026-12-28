package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Kullanıma alınmış derin model: üç ağ, ölçekleri ve sınama sonucu. Değişmez, yenisi yerine geçer. */
class AgModeli internal constructor(
    internal val aglar: List<Ag>,
    /** İş ve açı başına kişinin olağan hâli. */
    private val ortalar: Map<Pair<Int, Int>, FloatArray>, private val genel: FloatArray,
    private val egim: Float, private val kayma: Float,
    /** Eğitimde görülmüş anların izleri. Yeni bir anın tanıdık olup olmadığı bunlara uzaklığından anlaşılır. */
    private val izler: Array<FloatArray>, private val izOrta: FloatArray, private val izOlcek: FloatArray, private val izSinir: Float,
    /** Olay başına, onu hiç görmemiş ağın yargısı. Sonraki aday bununla karşılaştırılır. */
    internal val gormeden: Map<Long, Float>,
    val sonuc: Sonuc,
) {
    /**
     * Hepsi, modelin görmediği günlerden. calisma, dagilma: doğru tanınan yüzde. nadir: seyrek türlerin en düşük tanınma
     * yüzdesi, seyrek tür yoksa -1. ezber: görmediğinde, gördüğüne göre ne kadar çok yanıldığı.
     */
    class Sonuc(val z: Long, val haftalik: Boolean, val calisma: Int, val dagilma: Int, val nadir: Int, val kayip: Float, val ezber: Float, val olay: Int, val dagilmaOlay: Int) {
        /** Karardaki en büyük payı. Az örnekte ve ayırt edemeyen ağda küçüktür. */
        val guc: Float get() = (((calisma + dagilma) / 200f - 0.6f) / 0.28f).coerceIn(0f, 1f) * EN_COK_PAY * min(1f, dagilmaOlay / 15f + 0.25f)
    }

    /** l: dağılma lehine log-olasılık oranı. pay: bu anda ne kadar güvenilir. tanidik: 0-1. uyum: üç ağ ne kadar aynı fikirde, 0-1. */
    class Karar(val l: Float, val pay: Float, val tanidik: Float, val uyum: Float)

    private val alan = Ag.Alan()

    fun orta(isi: Int, yer: Int): FloatArray? = ortalar[isi to yer]

    /** p: akıştan 120 satır. orta: bu işin bu açıdaki olağan hâli, modelde yoksa bellekten. */
    @Synchronized fun karar(p: FloatArray, isi: Int, yer: Int, yedekOrta: FloatArray?): Karar {
        val o = ortalar[isi to yer] ?: yedekOrta; val x = Ani.giris(Ani.sikistir(p), o ?: genel)
        val q = FloatArray(aglar.size); var iz: FloatArray? = null
        for (i in aglar.indices) { q[i] = aglar[i].puan(x, alan); if (i == 0) iz = alan.ozet.copyOf() }
        val m = q.average().toFloat(); var v = 0f; for (a in q) v += (a - m) * (a - m); v = egim * sqrt(v / q.size)
        var en = Float.MAX_VALUE; val z = izOlc(iz!!, izOrta, izOlcek); for (t in izler) { val d = Ani.uzaklik2(t, z); if (d < en) en = d }
        val tanidik = (2f - sqrt(en) / izSinir).coerceIn(0f, 1f) * if (o == null) 0.5f else 1f; val uyum = 1f / (1f + v * v / 1.5f)
        return Karar((egim * m + kayma).coerceIn(-4f, 4f), sonuc.guc * tanidik * uyum, tanidik, uyum)
    }

    fun yaz(): ByteArray {
        val b = ByteArrayOutputStream(); val c = DataOutputStream(b)
        fun dizi(a: FloatArray) { c.writeInt(a.size); for (x in a) c.writeFloat(x) }
        c.writeInt(SURUM); c.writeInt(aglar.size); aglar.forEach { dizi(it.w) }
        c.writeInt(ortalar.size); for ((k, v) in ortalar) { c.writeInt(k.first); c.writeInt(k.second); dizi(v) }
        dizi(genel); c.writeFloat(egim); c.writeFloat(kayma); c.writeInt(izler.size); izler.forEach(::dizi); dizi(izOrta); dizi(izOlcek); c.writeFloat(izSinir)
        c.writeInt(gormeden.size); for ((k, v) in gormeden) { c.writeLong(k); c.writeFloat(v) }
        sonuc.let { c.writeLong(it.z); c.writeBoolean(it.haftalik); c.writeInt(it.calisma); c.writeInt(it.dagilma); c.writeInt(it.nadir); c.writeFloat(it.kayip); c.writeFloat(it.ezber); c.writeInt(it.olay); c.writeInt(it.dagilmaOlay) }
        return b.toByteArray()
    }

    companion object {
        private const val SURUM = 1
        const val EN_COK_PAY = 0.75f

        internal fun izOlc(a: FloatArray, orta: FloatArray, olcek: FloatArray) = FloatArray(a.size) { ((a[it] - orta[it]) / olcek[it]).coerceIn(-6f, 6f) }

        fun oku(m: ByteArray): AgModeli? = try {
            val c = DataInputStream(ByteArrayInputStream(m)); fun dizi() = FloatArray(c.readInt()) { c.readFloat() }
            if (c.readInt() != SURUM) null else {
                val a = List(c.readInt()) { Ag(dizi()) }; val o = HashMap<Pair<Int, Int>, FloatArray>(); repeat(c.readInt()) { val k = c.readInt() to c.readInt(); o[k] = dizi() }
                val g = dizi(); val e = c.readFloat(); val k = c.readFloat(); val iz = Array(c.readInt()) { dizi() }; val io = dizi(); val ic = dizi(); val si = c.readFloat()
                val gm = HashMap<Long, Float>(); repeat(c.readInt()) { val i = c.readLong(); gm[i] = c.readFloat() }
                val s = Sonuc(c.readLong(), c.readBoolean(), c.readInt(), c.readInt(), c.readInt(), c.readFloat(), c.readFloat(), c.readInt(), c.readInt())
                if (a.isEmpty() || a.any { it.w.size != Ag.BOY }) null else AgModeli(a, o, g, e, k, iz, io, ic, si, gm, s)
            }
        } catch (e: Exception) { null }
    }
}

/**
 * Derin ağın eğitimi.
 *
 * Günlük: eldeki ağdan başlar, küçük adımlarla ve eski ağırlıklarına bağlı kalarak yeni yanıtları ekler.
 * Haftalık: önce etiketsiz anlarla davranışın dilini öğrenir (kapatılan adımları tahmin eder), sonra bütün yanıtlarla sıfırdan.
 *
 * Ezbere karşı: günler üç bölüme ayrılır, her ağ bir bölümü hiç görmez ve o bölümde yanılması artınca eğitimi durur. Ağın kendi
 * tahmini hiçbir zaman etiket olmaz. Tek bir anın payı sınırlıdır.
 * Nadir belirtiye karşı: anlar türlerine kümelenir, seyrek tür kareköküyle orantılı daha sık gösterilir ve tür tür sınanır.
 * Kapı: aday, görmediği anlarda eldeki modelden kötüyse, bir türü unuttuysa ya da eski haftaları bozduysa kullanılmaz.
 */
object AgEgitimi {
    /** İleri eğitimin bir kaydı. */
    class Kayit(val isi: Int, val yer: Int, val akis: Akis)

    enum class Neden { KABUL, AZ_ORNEK, AYIRAMADI, KOTU, NADIR, UNUTTU, DURDU }
    class Cevap(val model: AgModeli?, val neden: Neden, /** Reddedilse de adayın sonucu. */ val aday: AgModeli.Sonuc?)

    /** Aynı yanıttan ya da aynı eğitim bölümünden gelen parçalar. bolum: hangi ağın görmeyeceği. */
    internal class Olay(val id: Long, val z: Long, val y: Float, val bolum: Int, val isi: Int, val yer: Int, val v: List<ShortArray>, var guven: Float, val ozet: FloatArray) {
        var tur = 0; var pay = 0f; /** Benzeri ne kadar az: 0 olağan, 1 tek başına. */ var yalniz = 0f; lateinit var x: List<FloatArray>
        val hafta get() = Ani.haftasi(z)
        val kesin get() = y != 0.5f
    }

    const val BOLUM = 3
    private const val GUN = 86_400_000L
    private const val EN_AZ_ODAK = 10; private const val EN_AZ_DAGILMA = 6
    private const val YIGIN = 32; private const val DEVIR = 1_216
    /** Bir olayın kendi sınıfı içindeki en büyük payı. */
    private const val EN_COK_TEK = 0.06f
    private const val YUMUSAK = 0.06f

    private fun kimlik(v: ShortArray): Long { var h = 1125899906842597L; for (i in v.indices step 7) h = h * 31 + v[i]; return h or Long.MIN_VALUE }

    internal fun olaylar(anilar: List<Ani>, kayitlar: List<Kayit>, simdi: Long): List<Olay> {
        val l = ArrayList<Olay>()
        for (g in anilar.filter { it.etiket != Etiket.YOK }.groupBy { it.olay }.values) { val a = g[0]
            // Dağılma yanıtı son ana aittir. Bir dakika önce daha çalışıyor olabilir, eski parçalar alınmaz.
            val p = g.map { it.v }.let { if (a.etiket == Etiket.DAGILMA) it.take(2) else it }
            // Çok eski yanıt azalır ama hiç silinmez.
            val esk = max(0.4f, exp(-(simdi - a.z).coerceAtLeast(0).toFloat() / GUN / 120f * 0.6931f))
            l.add(Olay(a.olay, a.z, Etiket.hedef(a.etiket), (Math.floorMod(a.z / GUN, BOLUM.toLong())).toInt(), a.isi, a.yer, p, esk * if (a.etiket == Etiket.KISMEN) 0.5f else 1f, a.ozet)) }
        for (k in kayitlar) { val a = k.akis
            fun ekle(bas: List<Int>, y: Float, bolum: Int, guven: Float) { if (bas.isEmpty()) return; val v = bas.map { Ani.sikistir(a.pencere(it)) }; l.add(Olay(kimlik(v[0]), simdi, y, bolum, k.isi, k.yer, v, guven, Ani(0, 0, 0, 0, 0, false, v[v.size / 2]).ozet)) }
            // Çalışma bölümü ikişer dakikalık olaylar. Beş dakikalık bloklar bütün hâlinde aynı bölüme gider.
            for ((b, s) in a.baslar(60).filter { b -> b % 1500 + Akis.PENCERE <= 1500 && a.araliklar.none { it.dagilma && it.b < b + Akis.PENCERE && it.s > b } }.groupBy { it / 500 }) {
                val e = s.any { a.aralik(it)?.let { r -> r.etiketli && r.ad == Ad.DAGILMA } == true }; ekle(s, if (e) 1f else 0f, b / 3 % BOLUM, if (e) 1f else 0.6f) }
            // Dağılma bölümünün her dakikası bir olay. Kullanıcı söylemediyse güveni düşüktür: arada işe bakılmış olabilir.
            for ((n, r) in a.araliklar.filter { it.dagilma && !it.etiketli }.withIndex()) { val q = a.baslar(45, r.b, r.s); val e = a.araliklar.firstOrNull { it.etiketli && it.b < r.s && it.s > r.b }
                ekle(q, if (e != null && e.ad == Ad.ADSIZ) 0.5f else 1f, n % BOLUM, if (e != null && e.dagilma) 1f else 0.6f) }
        }
        return l
    }

    /** Her sınıfın içindeki türler. Dönüş: tür başına olay. Sayılar iki sınıfta çakışmaz. */
    private fun turle(l: List<Olay>) {
        val olcek = FloatArray(Ani.OZET) { k -> val s = l.map { it.ozet[k] }.sorted(); max(0.15f, (s[(s.size * 0.9f).toInt().coerceAtMost(s.size - 1)] - s[s.size / 10]) / 2.56f) }
        val en = FloatArray(l.size) { i -> var e = Float.MAX_VALUE; for (j in l.indices) if (j != i) { var t = 0f; for (k in olcek.indices) { val q = ((l[i].ozet[k] - l[j].ozet[k]) / olcek[k]).coerceIn(-4f, 4f); t += q * q }; if (t < e) e = t }; sqrt(e) }
        val ort = en.sorted()[l.size / 2].coerceAtLeast(0.01f); for ((i, o) in l.withIndex()) o.yalniz = (en[i] / ort - 1f).coerceIn(0f, 1f)
        for (y in listOf(0f, 1f)) {
            val g = l.filter { it.y == y }; val u = if (y == 0f) 0 else 100; for (o in g) o.tur = u
            if (g.size < 8) continue
            val s = if (g.size <= 260) g else g.shuffled(Random(3)).take(260)
            fun f(a: Olay, b: Olay): Float { var t = 0f; for (k in olcek.indices) { val d = ((a.ozet[k] - b.ozet[k]) / olcek[k]).coerceIn(-4f, 4f); t += d * d }; return sqrt(t) }
            val k = Kume.kur(s.size, IntArray(s.size), { i, j -> f(s[i], s[j]) }, enAzYeni = 2, enCok = 7) ?: continue
            for (o in g) o.tur = u + 1 + k.merkezler.indices.minByOrNull { f(o, s[k.merkezler[it][0]]) }!!
        }
    }

    /** Olayların eğitimde gösterilme payı. Sınıflar eşittir. Sınıfın içinde tür, sayısının kareköküyle orantılı pay alır. */
    private fun paylastir(l: List<Olay>) {
        for (s in listOf(l.filter { it.y == 0f }, l.filter { it.y == 1f })) {
            if (s.isEmpty()) continue
            val t = s.groupBy { it.tur }.values
            for (g in t) { val n = g.sumOf { it.guven.toDouble() }.toFloat(); for (o in g) o.pay = o.guven * (1f + o.yalniz) / n * sqrt(n) }
            repeat(3) { val top = s.sumOf { it.pay.toDouble() }.toFloat(); val en = max(EN_COK_TEK, 1.5f / s.size); for (o in s) o.pay = min(o.pay / top, en) }
        }
        for (o in l) if (!o.kesin) o.pay = 0.5f / l.size
    }

    /** Aynı an, biraz başka oturuş, ışık ve görünürlükle. */
    private fun oynat(x: FloatArray, c: FloatArray, r: java.util.Random) {
        val n = Ag.T; fun g(s: Float) = r.nextGaussian().toFloat() * s
        val u = g(0.08f); val v = g(0.08f)
        for (k in 0 until Ag.K) { val o = k * n; val kay = when (k) { 0 -> u; 1 -> v; 2 -> u * 0.5f + g(0.05f); 3 -> v * 0.5f + g(0.05f); 8 -> g(0.05f); in 4 until Ani.SUREKLI -> g(0.15f); else -> 0f }; val olc = if (k < Ani.SUREKLI) 1f + g(0.08f) else 1f
            for (i in 0 until n) c[o + i] = x[o + i] * olc + kay }
        // Vücut bazen kadraja girmez. Ağ yalnız ona yaslanmasın.
        if (r.nextFloat() < 0.15f) { for (k in Akis.BOYUN until Ani.SUREKLI) java.util.Arrays.fill(c, k * n, (k + 1) * n, 0f); java.util.Arrays.fill(c, (Ag.K - 1) * n, Ag.K * n, 0f) }
        // Kısa bir bölüm kapanır. Karar tek bir saniyeye dayanmasın.
        if (r.nextFloat() < 0.3f) { val b = r.nextInt(n - 6); for (k in 0 until Ag.K) java.util.Arrays.fill(c, k * n + b, k * n + b + 3 + r.nextInt(4), 0f) }
    }

    /** Etiketsiz öğrenme: bütün anlardan, davranışın nasıl sürdüğünü tahmin ederek. */
    private fun onEgit(x: List<FloatArray>, tur: Int, dur: () -> Boolean): Ag {
        val ag = Ag.kur(17); if (x.size < 40) return ag
        val r = java.util.Random(5); val s = Ag.Alan(); val g = FloatArray(Ag.BOY); val gun = Guncelleyici(Ag.BOY, 2e-3f, 1e-2f); val c = FloatArray(Ag.K * Ag.T); val m = BooleanArray(Ag.OLCU * Ag.T)
        val sira = x.indices.toMutableList(); val adim = tur * (x.size / YIGIN); var a = 0
        repeat(tur) { sira.shuffle(r); for (b in 0 until x.size / YIGIN) { if (dur()) return ag
            for (i in 0 until YIGIN) { val t = x[sira[b * YIGIN + i]]; t.copyInto(c); m.fill(false)
                repeat(3) { val bas = r.nextInt(Ag.T - 8); val boy = 4 + r.nextInt(5); val k0 = r.nextInt(3); for (k in 0 until Ag.OLCU) if (k0 == 0 || (k < 9) == (k0 == 1)) for (j in bas until bas + boy) { c[k * Ag.T + j] = 0f; m[k * Ag.T + j] = true } }
                ag.tamamla(c, t, m, g, s) }
            for (i in g.indices) g[i] /= YIGIN.toFloat()
            gun.adim(ag.w, g, 0.5f + 0.5f * kotlin.math.cos(Math.PI.toFloat() * a++ / adim)) } }
        return ag
    }

    private fun olayPuani(ag: Ag, o: Olay, s: Ag.Alan): Float { var t = 0f; for (x in o.x) t += ag.puan(x, s); return t / o.x.size }
    private fun kayip(l: Float, y: Float): Float { val q = l.coerceIn(-12f, 12f); return max(q, 0f) - q * y + ln(1f + exp(-abs(q))) }

    /** Sınıfı ve türü eşitlenmiş ortalama yanılma. Seyrek türde kötüleşen ağ burada da kötü görünür. */
    private fun dengeliKayip(l: List<Olay>, p: (Olay) -> Float): Float {
        var t = 0f; var n = 0
        for (s in listOf(l.filter { it.y == 0f }, l.filter { it.y == 1f })) { if (s.isEmpty()) continue; var a = 0f; var b = 0f
            for (g in s.groupBy { it.tur }.values) { val w = sqrt(g.size.toFloat()); b += w; a += w * g.sumOf { kayip(p(it), it.y).toDouble() }.toFloat() / g.size }; t += a / b; n++ }
        return if (n == 0) Float.NaN else t / n
    }

    private class Egitilen(val ag: Ag, /** Gördüğü olaylardaki yanılma. */ val icKayip: Float, val devir: Int)

    /** Bir ağ: ogr ile öğrenir, sin ile yalnız ne zaman duracağını bilir. */
    private fun agEgit(bas: Ag, ogr: List<Olay>, sin: List<Olay>, ince: Boolean, tohum: Int, dur: () -> Boolean): Egitilen? {
        val ag = Ag(bas.w.copyOf()); if (!ince) Ag.basiKur(ag.w, tohum)
        val r = java.util.Random(tohum.toLong()); val kr = Random(tohum); val s = Ag.Alan(); val g = FloatArray(Ag.BOY); val c = FloatArray(Ag.K * Ag.T)
        val devir = if (ince) 6 else 22; val hiz = if (ince) 4e-4f else 2e-3f
        val gun = Guncelleyici(Ag.BOY, hiz, 3e-2f, if (ince) bas.w else null, 0.5f)
        val kum = FloatArray(ogr.size); var t = 0f; for ((i, o) in ogr.withIndex()) { t += o.pay; kum[i] = t }
        // Ağırlıkların yürüyen ortalaması kullanılır: tek bir yığının savurduğu ağ değil, oturmuş hâli.
        val yur = ag.w.copyOf(); val yurAg = Ag(yur); var en = yur.copyOf(); var enK = dengeliKayip(sin) { olayPuani(yurAg, it, s) }; var bekle = 0; var son = 0; val top = devir * DEVIR / YIGIN; var a = 0
        if (!ince) enK = Float.MAX_VALUE
        for (d in 0 until devir) {
            repeat(DEVIR / YIGIN) {
                if (dur()) return null
                repeat(YIGIN) { var i = java.util.Arrays.binarySearch(kum, r.nextFloat() * t); if (i < 0) i = -i - 1; val o = ogr[min(i, ogr.size - 1)]
                    oynat(o.x[r.nextInt(o.x.size)], c, r); ag.ogren(c, o.y * (1 - 2 * YUMUSAK) + YUMUSAK, 1f / YIGIN, g, s, kr, 0.2f) }
                val h = min(1f, (a + 1) / 60f) * (0.55f + 0.45f * kotlin.math.cos(Math.PI.toFloat() * a / top)); a++
                gun.adim(ag.w, g, h); for (i in yur.indices) yur[i] += (ag.w[i] - yur[i]) * 0.03f
            }
            val k = dengeliKayip(sin) { olayPuani(yurAg, it, s) }
            if (k < enK - 0.002f) { enK = k; yur.copyInto(en); bekle = 0; son = d + 1 } else if (++bekle >= if (ince) 2 else 5) break
        }
        val iyi = Ag(en); return Egitilen(iyi, dengeliKayip(ogr) { olayPuani(iyi, it, s) }, son)
    }

    /** Görülmemiş anlarla puanı olasılığa çevirir. Az veride eğim bire, kayma sıfıra yakın kalır: ağ kendinden fazla emin konuşmaz. */
    private fun ayarla(l: List<Olay>, p: Map<Long, Float>): Pair<Float, Float> {
        val q = l.filter { it.kesin }; val nd = q.count { it.y > 0.5f }.coerceAtLeast(1); val no = (q.size - nd).coerceAtLeast(1)
        var a = 1f; var b = 0f; val n = min(nd, no).toFloat()
        repeat(300) { var ga = 4f * (a - 1f) / n; var gb = 4f * b / n; var ha = 4f / n + 0.05f; var hb = 4f / n + 0.05f
            for (o in q) { val x = p[o.id]!!; val w = 0.5f / if (o.y > 0.5f) nd else no; val z = OdakModeli.sigmoid(a * x + b); ga += w * (z - (o.y * 0.94f + 0.03f)) * x; gb += w * (z - (o.y * 0.94f + 0.03f)); val h = w * z * (1 - z); ha += h * x * x; hb += h }
            a = (a - 0.5f * ga / ha).coerceIn(0.1f, 3f); b = (b - 0.5f * gb / hb).coerceIn(-1.5f, 1.5f) }
        return a to b
    }

    /**
     * onceki: kullanımdaki model. canli: onun sorulardan hemen önce söyledikleri, olay başına. Bunları görmeden söylemişti.
     * ilerle: 0-1. dur: true dönerse eğitim yarıda bırakılır, eldeki model kalır.
     */
    fun egit(anilar: List<Ani>, kayitlar: List<Kayit>, onceki: AgModeli?, haftalik: Boolean, simdi: Long, canli: Map<Long, Float> = emptyMap(), isParcacigi: Int = 1, ilerle: (Float) -> Unit = {}, dur: () -> Boolean = { false }): Cevap {
        val l = olaylar(anilar, kayitlar, simdi); val kesin = l.filter { it.kesin }
        if (kesin.count { it.y == 0f } < EN_AZ_ODAK || kesin.count { it.y == 1f } < EN_AZ_DAGILMA) return Cevap(null, Neden.AZ_ORNEK, null)
        for (b in 0 until BOLUM) for (y in listOf(0f, 1f)) if (kesin.none { it.bolum == b && it.y == y }) return Cevap(null, Neden.AZ_ORNEK, null)
        // Kişinin olağan hâli, iş ve açı başına. Dağılma buna katılmaz.
        val ham = HashMap<Pair<Int, Int>, ArrayList<ShortArray>>()
        for (a in anilar) if (a.etiket != Etiket.DAGILMA) ham.getOrPut(a.isi to a.yer) { ArrayList() }.add(a.v)
        for (o in l) if (o.id < 0 && o.y == 0f) ham.getOrPut(o.isi to o.yer) { ArrayList() }.addAll(o.v)
        val genel = Ani.ortanca(ham.values.flatten()); val ortalar = ham.filter { it.value.size >= 12 }.mapValues { Ani.ortanca(it.value) }
        fun orta(i: Int, y: Int) = ortalar[i to y] ?: genel
        for (o in l) o.x = o.v.map { Ani.giris(it, orta(o.isi, o.yer)) }
        turle(kesin); paylastir(l)

        val ince = !haftalik && onceki != null && onceki.aglar.size == BOLUM
        val ortak = if (ince) null else onEgit(anilar.filter { it.etiket == Etiket.YOK }.map { it.giris(orta(it.isi, it.yer)) } + l.flatMap { it.x }, 5, dur)
        if (dur()) return Cevap(null, Neden.DURDU, null)
        ilerle(0.2f)
        // Bölümler günlere bağlıdır ve hiç değişmez. Dünkü ağın görmediği gün, bugün de görmediği gündür.
        val havuz = Executors.newFixedThreadPool(isParcacigi.coerceIn(1, BOLUM)) { Thread(it, "ag").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }; var bitti = 0
        val e = try { havuz.invokeAll((0 until BOLUM).map { b -> Callable { agEgit(if (ince) onceki!!.aglar[b] else ortak!!, l.filter { it.bolum != b }, kesin.filter { it.bolum == b }, ince, 101 + b, dur).also { synchronized(havuz) { ilerle(0.2f + 0.75f * ++bitti / BOLUM) } } } }).map { it.get() } } finally { havuz.shutdownNow() }
        if (e.any { it == null }) return Cevap(null, Neden.DURDU, null)
        val aglar = e.map { it!!.ag }; val s = Ag.Alan()
        val gm = kesin.associate { it.id to olayPuani(aglar[it.bolum], it, s) }
        val (egim, kayma) = ayarla(kesin, gm); val son = gm.mapValues { (egim * it.value + kayma).coerceIn(-4f, 4f) }
        fun dogru(q: List<Olay>) = if (q.isEmpty()) -1 else (q.count { (son[it.id]!! > 0) == (it.y > 0.5f) } * 100f / q.size).roundToInt()
        val iyi = kesin.filter { it.y == 0f }; val kotu = kesin.filter { it.y == 1f }
        val nadir = listOf(iyi, kotu).flatMap { g -> g.groupBy { it.tur }.values.filter { it.size in 3..max(3, g.size / 6) } }.minOfOrNull { dogru(it) } ?: -1
        val dis = dengeliKayip(kesin) { gm[it.id]!! }; val ic = e.map { it!!.icKayip }.average().toFloat()
        val sonuc = AgModeli.Sonuc(simdi, haftalik, dogru(iyi), dogru(kotu), nadir, dengeliKayip(kesin) { son[it.id]!! }, (dis - ic).coerceAtLeast(0f), kesin.size, kotu.size)

        // ---- Kapı ----
        if (sonuc.calisma + sonuc.dagilma < 124 || sonuc.kayip > 0.67f || min(sonuc.calisma, sonuc.dagilma) < 40) return Cevap(null, Neden.AYIRAMADI, sonuc)
        if (onceki != null) {
            val eski = HashMap<Long, Float>(onceki.gormeden); for ((k, v) in canli) if (!v.isNaN()) eski.putIfAbsent(k, v)
            val o = kesin.filter { it.id in eski }
            if (o.count { it.y == 0f } >= 5 && o.count { it.y == 1f } >= 3) {
                val f = o.map { q -> (kayip(son[q.id]!!, q.y) - kayip(eski[q.id]!!, q.y)) }; val agir = o.map { q -> 0.5f / o.count { it.y == q.y } }
                val m = f.indices.sumOf { (f[it] * agir[it]).toDouble() }.toFloat(); val sapma = sqrt(f.indices.sumOf { val d = (f[it] - m) * agir[it]; (d * d).toDouble() }.toFloat())
                // Yeni aday daha çok gün görmüştür. Ancak daha kötü olduğuna dair kanıt varsa geri çevrilir.
                if (m > 0.02f + sapma) return Cevap(null, Neden.KOTU, sonuc)
                fun bilen(q: Olay, p: Map<Long, Float>) = (p[q.id]!! > 0) == (q.y > 0.5f)
                // Bir türde kaybedilen, kazanılandan rastlantıyla açıklanamayacak kadar çoksa tür unutulmuştur.
                for (g in o.groupBy { it.tur }.values + listOf(o.filter { it.yalniz > 0.4f && it.y == 1f }, o.filter { it.yalniz > 0.4f && it.y == 0f })) if (g.size >= 3) { val giden = g.count { bilen(it, eski) && !bilen(it, son) }; val gelen = g.count { !bilen(it, eski) && bilen(it, son) }; if (giden - gelen > max(1f, 1.3f * sqrt((giden + gelen).toFloat()))) return Cevap(null, Neden.NADIR, sonuc) }
                val bu = Ani.haftasi(simdi); val gecmis = o.filter { it.hafta < bu - 1 }
                if (gecmis.size >= 12 && gecmis.map { q -> kayip(son[q.id]!!, q.y) - kayip(eski[q.id]!!, q.y) }.average() > 0.08) return Cevap(null, Neden.UNUTTU, sonuc)
            }
        }
        // ---- Tanıdıklık ----
        val iz = ArrayList<Pair<Olay?, FloatArray>>()
        fun izi(x: FloatArray): FloatArray { aglar[0].puan(x, s); return s.ozet.copyOf() }
        for (o in kesin.shuffled(Random(9)).take(420)) iz.add(o to izi(o.x[o.x.size / 2]))
        val io = FloatArray(2 * Ag.H) { k -> iz.map { it.second[k] }.average().toFloat() }; val ic2 = FloatArray(2 * Ag.H) { k -> sqrt(iz.map { (it.second[k] - io[k]) * (it.second[k] - io[k]) }.average().toFloat()).coerceAtLeast(0.03f) }
        val z = iz.map { AgModeli.izOlc(it.second, io, ic2) }
        // Başka bir günün anı en yakın ize ne kadar uzak: yüzde 90'ı bunun altında.
        val u = iz.indices.mapNotNull { i -> iz.indices.filter { iz[it].first!!.bolum != iz[i].first!!.bolum }.minOfOrNull { Ani.uzaklik2(z[i], z[it]) }?.let { sqrt(it) } }.sorted()
        val sinir = u[(u.size * 0.9f).toInt().coerceAtMost(u.size - 1)].coerceAtLeast(0.5f)
        ilerle(1f)
        return Cevap(AgModeli(aglar, ortalar, genel, egim, kayma, z.toTypedArray(), io, ic2, sinir, son, sonuc), Neden.KABUL, sonuc)
    }
}

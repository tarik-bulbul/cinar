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

/** Etiketli bir dizi: yanıttan önceki dakikalar ya da ileri eğitimin bir parçası. x: ölçeklenmiş heceler. grup: birlikte saklanan diziler, yanıtta gün, ileri eğitimde kaydın bir zaman bloğu. canli: o an kullanımda olan modelin, yanıttan önce verdiği yargı; yoksa NaN. oturum: ileri eğitimden ya da onunla aynı günden. blok: sınanan bölüm. Serbest eğitimde dizi önceki bölümleri de taşır, grup o turun tamamıdır; öteki kayıtlarda ikisi aynıdır.
 * hangi: ileri ya da serbest eğitimin hangi oturumundan, yanıtta null. ayri: oturumlu düzende bunun yerine geçen dizi; null ise kendisi.
 * uzun: aynı anda biten kesintisiz son 10 dakika, yoksa null. sure: "ne zamandır böyleydin" yanıtı, ms; 0 bilinmiyor. asil: yanıtın kendisi. Değilse söylenen sürenin içinden bir başka andır: yalnız eğitime girer, sayılmaz, sınanmaz. */
class Dizi(val z: Long, val grup: Long, val y: Float, val agirlik: Float, val kaynak: Int, val x: List<FloatArray>, val canli: Float = Float.NaN, val oturum: Boolean = kaynak == ILERI, val blok: Long = grup, val uzun: List<FloatArray>? = null, val sure: Long = 0, val asil: Boolean = true, val hangi: OturumNo? = null, val ayri: Dizi? = null) {
    /** Birbirinden bağımsız sayılan olay: bir yanıt ya da ileri eğitimin bir bloğu. Bloğun üst üste binen pencereleri tek olaydır. */
    val olay: Long get() = if (kaynak != ILERI) z else if (y > 0.5f) blok xor 1L else blok

    companion object { const val YANIT = 0; const val SECILI = 1; const val ILERI = 2; const val ON = 3 }
}

/** Bir eğitim oturumu, bütün kayıtlar arasında tek. kayit: hangi kaydın, sira: kayıttaki kaçıncısı. an: 0 bilinmiyor. tam: hem çalışması hem dağılması var. */
data class OturumNo(val an: Long, val kayit: Long, val sira: Int, val tam: Boolean) {
    /** Bölüm haritasındaki numarası, eksi. Kayıt büyüyüp eski oturum seyrelince bloklarının numarası değişir, bununki değişmez. */
    val no: Long get() = ((an * 1099511628211L xor kayit) * 1099511628211L xor sira.toLong()) * 1099511628211L or Long.MIN_VALUE
}

/** Dizinin elle tanımlı özellikleri: doğrusal yargının girişi. Ağ az veride bunları kendi bulamaz. */
object SeyirOzellik {
    private val OYNAK = intArrayOf(Hece.GX, Hece.GY, Hece.BX, Hece.BY, Hece.BOYUN, Hece.GOVDE, Hece.EL)
    private val EGILIM = intArrayOf(Hece.BOYUN, Hece.BY, Hece.KAPAK, Hece.BAKIS_HIZ, Hece.BAS_HIZ, Hece.ONE)
    const val BOY = Hece.D + 7 + 6 + 5 + Oruntu.Esleme.KANIT

    fun cikar(x: List<FloatArray>, kanit: FloatArray?): FloatArray {
        val f = FloatArray(BOY); val n = x.size; var o = 0
        for (k in 0 until Hece.D) { var t = 0f; for (h in x) t += h[k]; f[o++] = t / n }
        for (k in OYNAK) { val m = f[k]; var t = 0f; for (h in x) t += (h[k] - m) * (h[k] - m); f[o++] = sqrt(t / n) }
        // Eğilim: dakikalar içinde boynun düşmesi, kapağın ağırlaşması, bakışın yavaşlaması.
        val tm = (n - 1) / 2f; var tv = 0f; for (i in 0 until n) tv += (i - tm) * (i - tm)
        for (k in EGILIM) { var t = 0f; for (i in 0 until n) t += (i - tm) * (x[i][k] - f[k]); f[o++] = if (tv > 0) t / tv * 15f else 0f }
        // Ardışık olaylar: ele dayanma kaç kez başladı, bakış en uzun ne kadar dondu, kaç kıpırdanma, kaç kez başka yöne dönüldü, baş inip kalkıyor mu.
        var el = 0; var once = false; var don = 0; var enDon = 0; var kip = 0; var don2 = false; var yon = 0; var yon2 = false
        for (h in x) { val e = h[Hece.EL] < -1f; if (e && !once) el++; once = e
            don = if (h[Hece.BAKIS_HIZ] < -0.8f && h[Hece.BAKIS_YAY] < -0.5f && h[Hece.GOZ_VAR] > 0.5f) don + 1 else 0; enDon = max(enDon, don)
            val k = h[Hece.BILEK_HIZ] > 1.5f || h[Hece.BAS_HIZ] > 1.5f; if (k && !don2) kip++; don2 = k
            val y = abs(h[Hece.BX]) > 2f || h[Hece.DISARI] > 0.5f; if (y && !yon2) yon++; yon2 = y }
        f[o++] = min(el, 6) / 3f; f[o++] = min(enDon, 30) / 10f; f[o++] = min(kip, 10) / 5f; f[o++] = min(yon, 10) / 5f
        var ac = 0f; for (lag in 2..10) { if (lag >= n - 4) break; var t = 0f; var a = 0f; for (i in 0 until n - lag) { t += (x[i][Hece.BY] - f[Hece.BY]) * (x[i + lag][Hece.BY] - f[Hece.BY]) }; for (i in 0 until n) a += (x[i][Hece.BY] - f[Hece.BY]).let { it * it }; if (a > 1e-3f) ac = max(ac, t / a * n / (n - lag)) }
        f[o++] = ac
        if (kanit != null) for (i in kanit.indices) f[o + i] = kanit[i]
        return f
    }
}

/** Kullanıma alınmış seyir modeli. Değişmez, yenisi yerine geçer. */
class SeyirModeli internal constructor(
    internal val aglar: List<Seyir>, internal val dogrular: List<FloatArray>, internal val eslemeler: List<Oruntu.Esleme?>,
    val oruntu: Oruntu?, internal val orta: FloatArray, internal val olcek: FloatArray,
    private val egim: Float, private val kayma: Float,
    private val izler: Array<FloatArray>, private val izOrta: FloatArray, private val izOlcek: FloatArray, private val izSinir: Float,
    /** Grup başına, onu hiç görmemiş üyelerin bölümü. Oturumlu düzende oturumların numarası da buradadır. Sürüm 1 dosyasında yoktur. */
    internal val bolumler: Map<Long, Int>,
    /** Olay başına, onu hiç görmemiş üyelerin yargısı. Sonraki aday bununla karşılaştırılır. Sürüm 1 dosyasında yoktur. */
    internal val gormeden: Map<Long, Float>,
    val sonuc: Sonuc,
    /** Uzun yol: 10 dakikalık bağlam ve geçişler. Sürüm 1 ve 2 dosyasında yoktur; yokken karar üç dakikalıktır. */
    val gecis: GecisYolu? = null,
    /** Her eğitim oturumunu, onu hiç görmemiş üyeler sınadı. Değilse oturumun blokları üyelere dağıldı. Sürüm 1-3 dosyasında hep dağıldı. */
    internal val oturumlu: Boolean = false,
) {
    internal fun gecisle(g: GecisYolu?) = SeyirModeli(aglar, dogrular, eslemeler, oruntu, orta, olcek, egim, kayma, izler, izOrta, izOlcek, izSinir, bolumler, gormeden, sonuc, g, oturumlu)

    /**
     * Sınama sonucu, olay sayısıyla. Üyeler bu olayları görmemiştir. Üç kaynak karışmaz:
     * gunOdak, gunDagilma: rastgele soruların yanıtları, gun kadar gerçek günden. Tam payı yalnız bunlar belirler.
     * seciliOdak, seciliDagilma: modelin ya da kümelemenin seçtiği anlar; zor anlar olduğu için olağan başarıyı göstermez.
     * oturumOdak, oturumDagilma: ileri eğitimin blokları ve onunla aynı günün yanıtları; aynı oturuş ve ışık olduğu için kolaydır. Oturumlu düzende bile kullanıcının gösterdiği anlardır, olağan günün yerine geçmez.
     * onEgitim: yalnız yapay benzetimle eğitilmiş, kullanıcının yanıtını hiç görmemiş başlangıç modeli.
     */
    class Sonuc(val z: Long, val onEgitim: Boolean, val gunOdak: AgModeli.Sayi, val gunDagilma: AgModeli.Sayi, val gun: Int, val seciliOdak: AgModeli.Sayi, val seciliDagilma: AgModeli.Sayi, val oturumOdak: AgModeli.Sayi, val oturumDagilma: AgModeli.Sayi, val ornek: Int, val donuk: Boolean, val kayip: Float) {
        val gunYeter: Boolean get() = gun >= 4 && gunOdak.n >= 12 && gunDagilma.n >= 8
        internal val hepOdak: AgModeli.Sayi get() = topla(gunOdak, seciliOdak, oturumOdak)
        internal val hepDagilma: AgModeli.Sayi get() = topla(gunDagilma, seciliDagilma, oturumDagilma)
        /** Eğitim oturumlarına değmeyen sonuç: düzeni başka iki model yalnız bununla karşılaştırılır. */
        internal val ayriOdak: AgModeli.Sayi get() = topla(gunOdak, seciliOdak)
        internal val ayriDagilma: AgModeli.Sayi get() = topla(gunDagilma, seciliDagilma)
        /** Söz hakkını belirleyen sonuç: rastgele yanıt yetene kadar bütün kaynaklar, yetince yalnız o. */
        val odak: AgModeli.Sayi get() = if (gunYeter) gunOdak else hepOdak
        val dagilma: AgModeli.Sayi get() = if (gunYeter) gunDagilma else hepDagilma
        /** Karardaki en büyük pay. Başlangıç modeli kullanıcıda sınanmadığı için, kişisel model de rastgele yanıt yetene kadar küçük kalır. */
        val guc: Float get() = if (onEgitim) ON_PAY else Kurul.soz(gunOdak, gunDagilma, min(gun / 4f, min(gunOdak.n / 12f, gunDagilma.n / 8f)), hepOdak, hepDagilma, oturumOdak, oturumDagilma, EN_COK_PAY).coerceAtLeast(if (odak.n + dagilma.n == 0) 0f else 0.02f)
        private fun topla(vararg s: AgModeli.Sayi) = AgModeli.Sayi(s.sumOf { it.dogru }, s.sumOf { it.n })
        val denge: Int get() = if (odak.n == 0 || dagilma.n == 0) -1 else ((odak.yuzde + dagilma.yuzde) / 2)
    }

    /** l: dağılma lehine log-olasılık. pay: bu anda karardaki payı. belirsizlik: üyelerin ayrılığı, 0-1. katki: en çok etkileyen hece ölçüleri.
     * kisa: üç dakikalık yolun yargısı; uzun yol kapalıyken l ile aynıdır. saskin: davranışın alışılmış sırasından sapması, uzun yol okunmadıysa NaN. */
    class Karar(val l: Float, val p: Float, val pay: Float, val belirsizlik: Float, val tanidik: Float, val kalip: Int, val katki: List<Int>, val kisa: Float = l, val saskin: Float = Float.NaN)

    private val alan = Seyir.Alan()

    fun kalipDizisi(x: List<FloatArray>): IntArray = oruntu?.let { o -> IntArray(x.size) { o.kalip(x[it]) } } ?: IntArray(0)

    /** Bu bölümü hiç görmemiş üyeler. */
    internal fun uyeler(bolum: Int): List<Int> = aglar.indices.filter { it % SeyirEgitimi.BOLUM == bolum }

    /** Seçilen üyelerin e'nci heceye kadarki üç dakikalık yargısı. kal: bütün dizinin kalıpları. */
    internal fun kisa(uyeler: List<Int>, x: List<FloatArray>, kal: IntArray, e: Int, alan: Seyir.Alan): Float {
        val b = max(0, e - Seyir.EN_COK_T); val s = x.subList(b, e); val k = if (kal.isEmpty()) kal else kal.copyOfRange(b, e); var t = 0f
        for (i in uyeler) t += (aglar[i].puan(s, alan) + dogrusal(dogrular[i], SeyirOzellik.cikar(s, eslemeler.getOrNull(i)?.kanit(k)))) / 2
        return (egim * t / uyeler.size + kayma).coerceIn(-5f, 5f)
    }
    internal fun kaliplar(x: List<FloatArray>) = kalipDizisi(x)

    /** x: kesintisiz son heceler, en çok 10 dakika. Üç dakikalık yol son bölümünü, uzun yol hepsini okur. */
    @Synchronized fun karar(x: List<FloatArray>): Karar? {
        if (x.size < Seyir.EN_AZ_T) return null
        val s = if (x.size > Seyir.EN_COK_T) x.subList(x.size - Seyir.EN_COK_T, x.size) else x
        val kal = kalipDizisi(s); val q = FloatArray(aglar.size); var iz: FloatArray? = null
        for (i in aglar.indices) { val a = aglar[i].puan(s, alan); if (i == 0) iz = alan.ozet.copyOf()
            val f = SeyirOzellik.cikar(s, eslemeler.getOrNull(i)?.kanit(kal)); q[i] = (a + dogrusal(dogrular[i], f)) / 2 }
        val m = q.average().toFloat(); var v = 0f; for (a in q) v += (a - m) * (a - m); v = sqrt(v / q.size)
        if (!m.isFinite()) return null
        var en = Float.MAX_VALUE; val z = AgModeli.izOlc(iz!!, izOrta, izOlcek); for (t in izler) { val d = Ani.uzaklik2(t, z); if (d < en) en = d }
        val tanidik = (2f - sqrt(en) / izSinir).coerceIn(0f, 1f)
        // Yüz ve vücut çoğunlukla görünmüyorsa dizi davranışı değil boşluğu taşır.
        var gor = 0f; for (h in s) gor += max(h[Hece.GOZ_VAR], h[Hece.VUCUT_VAR]); gor /= s.size
        // Kişisel modelde üyelerin ayrılığı olasılıkta ölçülür: üçü de emin ve aynı yandaysa logitleri ne kadar açık olursa olsun ayrılık yoktur.
        val belirsiz = if (sonuc.onEgitim) (v / 1.5f).coerceIn(0f, 1f) else { val o = q.map { OdakModeli.sigmoid(it) }; val om = o.average().toFloat(); (2.5f * sqrt(o.map { (it - om) * (it - om) }.average().toFloat())).coerceIn(0f, 1f) }
        val kisa = (egim * m + kayma).coerceIn(-5f, 5f)
        val g = gecis?.takeIf { it.acik && x.size > Seyir.EN_COK_T }?.oku(x); val l = if (g == null || g.first == 0f) kisa else (kisa + g.first).coerceIn(-5f, 5f)
        return Karar(l, OdakModeli.sigmoid(l), sonuc.guc * tanidik * (1 - belirsiz) * gor.coerceAtMost(1f), belirsiz, tanidik, kal.lastOrNull() ?: -1, katki(s), kisa, g?.second ?: Float.NaN)
    }

    /** Son dakikada olağandan en çok sapan ölçüler: rapor ve açıklama içindir, karara girmez. */
    private fun katki(s: List<FloatArray>): List<Int> { val son = s.takeLast(15); return (0 until Hece.D).filter { it != Hece.GOZ_VAR && it != Hece.VUCUT_VAR }
        .map { k -> k to son.map { it[k] }.average().toFloat().let { if (Hece.surekli(k)) abs(it) else it * 2.5f } }.filter { it.second > 0.9f }.sortedByDescending { it.second }.take(3).map { it.first } }

    internal fun dogrusal(w: FloatArray, f: FloatArray): Float { var t = w[SeyirOzellik.BOY]; for (k in 0 until SeyirOzellik.BOY) t += w[k] * ((f[k] - orta[k]) / olcek[k]).coerceIn(-4f, 4f); return t }

    fun yaz(): ByteArray {
        val b = ByteArrayOutputStream(); val c = DataOutputStream(b)
        fun dizi(a: FloatArray) { c.writeInt(a.size); for (x in a) c.writeFloat(x) }
        c.writeInt(SURUM); c.writeInt(aglar.size); aglar.forEach { dizi(it.w) }; dogrular.forEach { dizi(it) }
        for (e in eslemeler) { c.writeBoolean(e != null); e?.yaz(c) }
        c.writeBoolean(oruntu != null); oruntu?.yaz(c)
        dizi(orta); dizi(olcek); c.writeFloat(egim); c.writeFloat(kayma); c.writeInt(izler.size); izler.forEach(::dizi); dizi(izOrta); dizi(izOlcek); c.writeFloat(izSinir)
        sonuc.let { c.writeLong(it.z); c.writeBoolean(it.onEgitim); for (q in listOf(it.gunOdak, it.gunDagilma)) { c.writeInt(q.dogru); c.writeInt(q.n) }; c.writeInt(it.gun); c.writeInt(it.ornek); c.writeBoolean(it.donuk); c.writeFloat(it.kayip) }
        c.writeInt(bolumler.size); for ((k, v) in bolumler) { c.writeLong(k); c.writeInt(v) }
        c.writeInt(gormeden.size); for ((k, v) in gormeden) { c.writeLong(k); c.writeFloat(v) }
        for (q in sonuc.run { listOf(seciliOdak, seciliDagilma, oturumOdak, oturumDagilma) }) { c.writeInt(q.dogru); c.writeInt(q.n) }
        c.writeBoolean(gecis != null); gecis?.yaz(c); c.writeBoolean(oturumlu)
        return b.toByteArray()
    }

    /** Ağırlıklar, ön eğitimde olduğu gibi. Kullanıcıya göre ince ayarın başlangıcı ve dayanağıdır. */
    val agirliklar: List<FloatArray> get() = aglar.map { it.w }

    companion object {
        /** 1: üyelerin hangi günü görmediği ve görmeden ne dediği yazılmıyordu, sonuçlar karışıktı. Okunur ve kullanılır, üstüne ince ayar yapılmaz.
         *  2: uzun yol yoktu. Okunur, kararı aynıdır.
         *  3: oturumlu düzen yoktu. Okunur, ince ayarı eski düzeniyle sürer; sonraki tam eğitim yeni düzene geçer. */
        private const val SURUM = 4
        const val ON_PAY = 0.12f; const val EN_COK_PAY = 0.6f

        fun oku(m: ByteArray): SeyirModeli? = try {
            val c = DataInputStream(ByteArrayInputStream(m)); fun say() = c.readInt().also { require(it in 0..m.size / 4) }
            fun dizi() = FloatArray(say()) { c.readFloat().also { x -> require(x.isFinite()) } }
            val surum = c.readInt(); if (surum !in 1..SURUM) null else {
                val n = say(); val a = List(n) { Seyir(dizi()) }; val d = List(n) { dizi() }
                val e = List(n) { if (c.readBoolean()) Oruntu.Esleme.oku(c) else null }
                val o = if (c.readBoolean()) Oruntu.oku(c) else null
                val orta = dizi(); val olcek = dizi(); val eg = c.readFloat(); val ka = c.readFloat(); val iz = Array(say()) { dizi() }; val io = dizi(); val ic = dizi(); val si = c.readFloat()
                fun sayi() = AgModeli.Sayi(c.readInt(), c.readInt())
                val sz = c.readLong(); val so = c.readBoolean(); val od = sayi(); val dg = sayi(); val gun = c.readInt(); val orn = c.readInt(); val don = c.readBoolean(); val kay = c.readFloat()
                val bl = HashMap<Long, Int>(); if (surum >= 2) repeat(say()) { val k = c.readLong(); bl[k] = c.readInt() }
                val gm = HashMap<Long, Float>(); if (surum >= 2) repeat(say()) { val k = c.readLong(); gm[k] = c.readFloat().also { x -> require(x.isFinite()) } }
                // Eski dosyanın sonucu üç kaynağın karışımıdır: tam pay vermez, sonraki eğitime kadar başlangıç payıyla sürer.
                val bos = AgModeli.Sayi(0, 0); val s = if (surum >= 2) Sonuc(sz, so, od, dg, gun, sayi(), sayi(), sayi(), sayi(), orn, don, kay) else Sonuc(sz, so, bos, bos, 0, od, dg, bos, bos, orn, don, kay)
                val g = if (surum >= 3 && c.readBoolean()) GecisYolu.oku(c) else null; val ot = surum >= 4 && c.readBoolean()
                if (n == 0 || a.any { it.w.size != Seyir.BOY } || d.any { it.size != SeyirOzellik.BOY + 1 } || orta.size != SeyirOzellik.BOY || olcek.any { !(it > 0f) } || iz.isEmpty() || !(si > 0f)) null
                else SeyirModeli(a, d, e, o, orta, olcek, eg, ka, iz, io, ic, si, bl, gm, s, g, ot)
            }
        } catch (e: Exception) { null }
    }
}

/**
 * Seyir modelinin eğitimi.
 *
 * Aşırı öğrenmeye karşı: gruplar (günler, ileri eğitimin zaman blokları) üçe bölünür, her üye bir bölümü hiç görmez, o bölüm
 * yalnız sınamadır. Yeterince oturum varsa bloklar değil bütün oturumlar bölünür ([oturumla]). Bölüm bir kez atanır ve modelle saklanır. Bloklar hece paylaşmaz. Durma anını ve kalibrasyonu eğitim gruplarından ayrılan iç doğrulama verir. Az yanıtta yinelemeli bölüm donuk
 * kalır, yalnız karar başı ve doğrusal yargı öğrenir. Ağırlıklar ön eğitime ya da eldeki modele bağlıdır (L2-SP), sönüm ve
 * bırakma vardır. Seyrek dağılma yanıtı sınıf ağırlığıyla dengelenir. Her dizi kamera açısı, ışık ve görünürlük değişimiyle
 * çoğaltılır. Yeni model, ikisinin de görmediği aynı olaylarda eldekinden kötü olduğuna dair kanıt varsa kullanılmaz.
 *
 * Eksik öğrenmeye karşı: en az örnek eşiği aşılmadan kişisel model kurulmaz, başlangıç modeli sürer. Eğitim modunda
 * (ileri eğitim) daha çok üye, daha çok çoğaltma ve daha uzun eğitim kullanılır: o sırada tabletin bütün çekirdekleri açıktır.
 */
object SeyirEgitimi {
    /** YETMEDI: bir üyenin eğitimine iki sınıf birden düşmüyor. Günlükte sıra numarası durur, yenisi sona eklenir. */
    enum class Neden { KABUL, AZ_ORNEK, KOTU, DURDU, YETMEDI }
    class Cevap(val model: SeyirModeli?, val neden: Neden, val aday: SeyirModeli.Sonuc?, val kapi: Kapi? = null)
    /** Kapının karşılaştırması. eski, yeni: iki modelin aynı n olayda, görmeden aldığı dengeli puan, 0-1. kanit: yenisinin kötülüğü, farkın rastlantıyla oynamasının kaç katı. */
    class Kapi(val eski: Float, val yeni: Float, val n: Int, val kanit: Float, /** Yenisinin yanılması eskisinden ne kadar fazla, sınıflar eşit. */ val fark: Float) { val red: Boolean get() = kanit > KANIT }

    /** agir: eğitim modu. gunluk: yalnız eldeki modelin üstüne kısa ince ayar. */
    class Ayar(val agir: Boolean, val gunluk: Boolean, val iplik: Int, val tohum: Int = 1)

    const val BOLUM = 3
    const val EN_AZ_ODAK = 10; const val EN_AZ_DAGILMA = 6
    /** Bundan az kesin yanıtta yinelemeli bölüm donuk kalır. İleri eğitimin pencereleri sayılmaz: hepsi tek oturumdandır. Serbest eğitimin yönerge bölümleri birbirinden ayrı olaylardır, sayılır. */
    const val DONDUR = 40
    /** Etiketçilerin etiketlerinin toplam ağırlığı, her sınıfta gerçek yanıtlarınkinin en çok bu kadarı. */
    private const val TAHMIN_PAY = 0.25f
    /** Serbest eğitimde bundan kısa bölümden dizi çıkmaz, hece. Birlikte saklanan bölüm sayısı: yönerge turunun boyu. */
    private const val EN_AZ_BOLUM = 7; private const val TUR = 4

    /** İleri eğitimde çalışma bloğunun boyu, hece: beş dakika. */
    private const val BLOK = 75
    /** Dağılmada pencereler daha sık başlar: süresi çalışmanın beşte biridir. Aynı bloktan geldikleri için sayıyı artırmaz, yalnız gösterilir. */
    private const val DAGILMA_ADIM = 5

    /**
     * Grup başına, onu hiç görmeyecek üyelerin bölümü. Bilinen grup yerinde kalır: ince ayar eski üyenin ağırlığından başlar,
     * bölüm değişse o üye sınamasını görmüş olurdu. Yeni gruplar odak ve dağılma ayrı ayrı dengelenerek dağıtılır.
     */
    internal fun bolumle(diziler: List<Dizi>, bilinen: Map<Long, Int>): Map<Long, Int> {
        val a = LinkedHashMap<Long, Int>()
        for ((ileri, l) in diziler.filter { it.kaynak != Dizi.ON }.groupBy { it.kaynak == Dizi.ILERI }) {
            val yuk = Array(BOLUM) { FloatArray(2) }; val top = floatArrayOf(l.sumOf { 1.0 - it.y }.toFloat(), l.sumOf { it.y.toDouble() }.toFloat())
            fun koy(g: Long, q: List<Dizi>, b: Int) { a[g] = b; for (d in q) { yuk[b][0] += 1 - d.y; yuk[b][1] += d.y } }
            val (eski, yeni) = l.groupBy { it.grup }.toList().partition { it.first in bilinen }
            for ((g, q) in eski) koy(g, q, bilinen.getValue(g))
            // Kaydın blokları zaman sırasıyla, günler dağılması çok olandan başlayarak.
            for ((g, q) in if (ileri) yeni else yeni.sortedWith(compareBy({ -it.second.sumOf { d -> d.y.toDouble() } }, { it.first }))) {
                val n = floatArrayOf(q.sumOf { 1.0 - it.y }.toFloat(), q.sumOf { it.y.toDouble() }.toFloat())
                koy(g, q, (0 until BOLUM).minByOrNull { b -> var t = 0f; for (c in 0..1) if (top[c] > 0) t += n[c] * (2 * yuk[b][c] + n[c]) / (top[c] * top[c]); t }!!)
            }
        }
        return a
    }

    /**
     * Oturumlu düzen: ileri ve serbest eğitimin her oturumu bütün hâlinde bir bölümdedir. Aynı oturumun bir bloğunu gören üye, ışığı ve
     * oturuşu tanıdığı için ötekini kolay bilir. Oturumun gününde verilmiş yanıtlar da onun bölümündedir; o gün birkaç oturum varsa
     * ilkinin. null: üçten az oturum var ya da bir bölüme iki sınıf düşmüyor; o zaman bloklar dağıtılır.
     *
     * Bölümü bilinen oturum ve gün yerinde kalır, yeni oturumlar eskiden yeniye en az oturumlu bölüme gider. surer: üyelerin ağırlığı
     * eldeki modelden sürüyor. Koşul aranmaz, bilinen blok da yerinde kalır: üye onu görmüş olurdu.
     */
    internal fun oturumla(diziler: List<Dizi>, bilinen: Map<Long, Int>, surer: Boolean = false): Map<Long, Int>? {
        val ileri = diziler.filter { it.kaynak == Dizi.ILERI }; if (ileri.any { it.hangi == null }) return null
        val o = ileri.groupBy { it.hangi!! }; if (!surer && o.size < BOLUM) return null
        val sira = o.keys.sortedWith(compareBy({ it.an }, { it.kayit }, { it.sira }))
        val gunun = sira.filter { it.an > 0 }.groupBy { Arsiv.gunu(it.an) }.mapValues { (_, l) -> l.firstOrNull { it.tam } ?: l[0] }
        val bagli = LinkedHashMap<Long, OturumNo>(); for (d in diziler) if (d.kaynak != Dizi.ON && d.kaynak != Dizi.ILERI) gunun[Arsiv.gunu(d.z)]?.let { bagli.putIfAbsent(d.grup, it) }
        val b = HashMap<OturumNo, Int>()
        for (k in sira) (bilinen[k.no] ?: o.getValue(k).firstNotNullOfOrNull { bilinen[it.grup] } ?: bagli.entries.firstNotNullOfOrNull { (g, q) -> if (q == k) bilinen[g] else null })?.let { b[k] = it }
        for (l in sira.groupBy { it.tam }.values) { val yuk = IntArray(BOLUM); for (k in l) b[k]?.let { yuk[it]++ }
            for (k in l) if (k !in b) { val q = yuk.indices.minByOrNull { yuk[it] }!!; b[k] = q; yuk[q]++ } }
        val a = HashMap(bilinen); for ((k, l) in o) for (d in l) a[d.grup] = bilinen[d.grup]?.takeIf { surer } ?: b.getValue(k)
        for ((g, k) in bagli) if (g !in a) a[g] = b.getValue(k)
        val r = bolumle(diziler, a) + b.mapKeys { it.key.no }
        return r.takeIf { surer || (0 until BOLUM).all { q -> listOf(0f, 1f).all { y -> diziler.any { it.kaynak != Dizi.ON && it.y == y && r[it.grup] == q } } } }
    }

    /** Her üyenin eğitiminde odak da dağılma da var mı. */
    private fun yeter(diziler: List<Dizi>, a: Map<Long, Int>) = (0 until BOLUM).all { b -> val e = diziler.filter { it.kaynak != Dizi.ON && a[it.grup] != b }; e.any { it.y > 0.5f } && e.any { it.y < 0.5f } }

    /**
     * İleri eğitimin bir kaydından diziler. Adsız ya da adlandırılmış çalışma odaktır, dağılma bölümünün adımları dağılmadır.
     *
     * Kayıt zaman bloklarına ayrılır: çalışma beşer dakikalık, dağılma en az üçe bölünecek kadar kısa. Hiçbir pencere bloğunun
     * dışına taşmaz, bu yüzden hangi blok sınamaya ayrılırsa ayrılsın eğitimle ortak hecesi olmaz. Pencere boyu iki sınıfta
     * benzerdir: ağ davranışı değil uzunluğu öğrenmesin. Kullanıcının adlandırdığı an kendi penceresini alır ve daha güvenilirdir.
     *
     * serbest: yönerge bölümleri kısadır (30-75 sn) ve ardışıktır. Tek başına alınan kısa bölüm canlıda görülen diziye benzemez:
     * orada son üç dakika birlikte okunur. Bu yüzden dizi, turun önceki bölümlerini de taşır; etiketi son bölümündür.
     *
     * kayit: kaydın numarası. Birkaç kaydın dizileri birlikte eğitilecekse her kaydınki ayrı olmalı.
     */
    fun ileriDizileri(a: Akis, foto: FotoIzi?, serbest: Boolean = false, kayit: Long = 0, /** Dağılma örneğinin yapıldığı ortamın olağanı, örneğin anından. */ ornekBazi: (Long) -> Baz? = { null }): List<Dizi> {
        val hs = HeceKurucu.akistan(a); if (hs.size < Seyir.EN_AZ_T) return emptyList()
        // Örnek baştan sona dağılmadır: kendi ortancası olağan sayılmaz. Olağanı bilinmiyorsa kullanılmaz.
        val ornekler = a.oturumListesi.filter { it.gosteri }; val olagan = Baz.kur(if (ornekler.isEmpty()) hs.map { it.second } else hs.filter { !a.oturum(it.first).gosteri }.map { it.second }); val bazlar = ornekler.associate { it.sira to (ornekBazi(it.an) ?: olagan) }
        val x = hs.map { h -> Hece.olcekle(h.second, a.oturum(h.first).let { if (it.gosteri) bazlar[it.sira] else olagan }, foto) }; val yari = Hece.SATIR / 2
        fun icinde(r: Akis.Aralik, i: Int) = hs[i].first + yari in r.b until r.s
        val dag = BooleanArray(hs.size) { i -> a.araliklar.any { it.dagilma && !it.etiketli && icinde(it, i) } }
        // Kullanıcının söyledikleri: hece başına -1 yok, 0 odak, 1 dağılma.
        val soz = IntArray(hs.size) { i -> a.araliklar.lastOrNull { it.etiketli && icinde(it, i) }?.let { if (it.ad == Ad.DAGILMA) 1 else 0 } ?: -1 }
        // Kopuksuz ve tek bölümden parçalar. Dağılmadan çalışmaya dönülen yerde yeni bir eğitim başlar: eklenen kayıt eskisinin bloklarını değiştirmez.
        class Parca(val b: Int, val s: Int, val oturum: Int)
        val parcalar = ArrayList<Parca>(); var bas = 0; var ot = 0
        for (i in 1..hs.size) { if (i < hs.size && hs[i].first == hs[i - 1].first + Hece.SATIR && dag[i] == dag[i - 1]) continue
            if (i - bas >= if (serbest) EN_AZ_BOLUM else Seyir.EN_AZ_T) parcalar.add(Parca(bas, i, ot)); if (i < hs.size && dag[i - 1] && !dag[i]) ot++; bas = i }
        val l = ArrayList<Dizi>(); val nolar = HashMap<Int, OturumNo>()
        // Oturum başında kayıt kopuktur: parça oturumu aşmaz.
        fun hangi(p: Parca) = a.oturum(hs[p.b].first).let { o -> nolar.getOrPut(o.sira) { OturumNo(o.an, kayit, o.sira, o.tam) } }
        // Dağılma örneği bile bile gösterilmiştir: yönergelerin turuna karışmaz, dizileri asıl değildir, yalnız öğretir.
        fun gost(p: Parca) = a.oturum(hs[p.b].first).gosteri
        parcalar.removeAll { p -> gost(p) && bazlar[a.oturum(hs[p.b].first).sira] == null }
        if (serbest) { val kisa = parcalar.filter { it.s - it.b < 2 * Seyir.EN_AZ_T && !gost(it) }; parcalar.removeAll(kisa.toSet()); parcalar.removeAll { it.s - it.b < Seyir.EN_AZ_T }
            // Turlar hece paylaşmaz ve bölünmez: sınanan bölümün önceki heceleri de eğitimde değildir.
            fun dizi(q: List<Parca>, i: Int, ayri: Dizi? = null) = q[i].let { p -> Dizi(p.s.toLong(), kimlik(hs, q[0].b, q[0].s) xor 2L, if (dag[p.b]) 1f else 0f, 0.6f, Dizi.ILERI, q.take(i + 1).flatMap { x.subList(it.b, it.s) }.takeLast(Seyir.EN_COK_T), blok = kimlik(hs, p.b, p.s), hangi = hangi(p), ayri = ayri) }
            // Tur iki oturuma taşabilir. Oturumlu düzende her oturumun turları kendinindir; eski düzenin turları, modelin bildiği gruplar için değişmez.
            val kendi = HashMap<Parca, Pair<List<Parca>, Int>>(); for (o in kisa.groupBy { hangi(it) }.values) for (q in o.chunked(TUR)) for ((i, p) in q.withIndex()) kendi[p] = q to i
            for (q in kisa.chunked(TUR)) for ((i, p) in q.withIndex()) if ((p.b until p.s).none { soz[it] == if (dag[p.b]) 0 else 1 }) {
                val (o, j) = kendi.getValue(p); l.add(dizi(q, i, if (o == q) null else dizi(o, j))) }
        }
        for (g in parcalar.groupBy { it.oturum to gost(it) }.values) {
            val dn = g.filter { dag[it.b] }.sumOf { it.s - it.b }; val db = (dn / BOLUM).coerceIn(Seyir.EN_AZ_T, BLOK); val boy = if (dn == 0) Seyir.EN_COK_T else min(Seyir.EN_COK_T, db)
            for (p in g) { val n = p.s - p.b; val k = (n.toFloat() / if (dag[p.b]) db else BLOK).roundToInt().coerceIn(1, n / Seyir.EN_AZ_T); val y = if (dag[p.b]) 1 else 0
                for (q in 0 until k) { val b = p.b + n * q / k; val s = p.b + n * (q + 1) / k
                    val grup = kimlik(hs, b, s)
                    for (son in s downTo b + Seyir.EN_AZ_T step if (y == 1) DAGILMA_ADIM else Seyir.EN_AZ_T)
                        if ((son - Seyir.EN_AZ_T until son).none { soz[it] == 1 - y }) l.add(Dizi(son.toLong(), grup, y.toFloat(), 0.6f, Dizi.ILERI, x.subList(max(b, son - boy), son), asil = !gost(p), hangi = hangi(p)))
                    // Söylenen anın sonunda biten pencere. Bloğun başına düşen an, en çok 24 saniye sonrasıyla alınır.
                    for (e in b until s) if (soz[e] >= 0 && (e + 1 == s || soz[e + 1] != soz[e])) { val son = max(e + 1, b + Seyir.EN_AZ_T)
                        if (son - e <= 7) l.add(Dizi(-1L - e, grup, soz[e].toFloat(), 1f, Dizi.ILERI, x.subList(max(b, son - boy), son), asil = !gost(p), hangi = hangi(p))) }
                } }
        }
        return l
    }

    /** Bloğun içeriğinden çıkan numara: kayda ekleme yapılınca değişmez, günlerle çakışmaz. Harita sonradan değişebildiği için çalışma yerinin dışı katılmaz. */
    private fun kimlik(hs: List<Pair<Int, FloatArray>>, b: Int, s: Int): Long { var h = 1125899906842597L
        for (i in b until s) { val v = hs[i].second; for (k in v.indices) if (k != Hece.DISARI) { h = (h xor v[k].toRawBits().toLong()) * 1099511628211L; h = h xor (h ushr 29) } }
        return h or Long.MIN_VALUE }

    /** Diziler ve bölümleri. oturumlu: [oturumla] ile dağıtıldı. */
    private class Duzen(val diziler: List<Dizi>, val bolumler: Map<Long, Int>, val oturumlu: Boolean)

    /**
     * kodlar: alıştırılmış geçiş ağları; null ise başlangıç modelinden kurulur.
     * tahmin: etiketçilerin emin olduğu anlar, üyenin öğrendiği ve ondan saklanan dizilerden. Her üye için ayrı, onun iş parçacığında çağrılır. Yalnız
     * yinelemeli ağa öğretir: sayıya, bölmeye, ölçeğe, doğrusal yargıya, durma ölçüsüne, sınava ve uzun yola girmez. İnce ayarda ve yanıt [DONDUR]dan azken hiç istenmez.
     */
    fun egit(hepsi: List<Dizi>, oruntu: Oruntu?, onceki: SeyirModeli?, on: SeyirModeli?, istenen: Ayar, simdi: Long = System.currentTimeMillis(), kodlar: List<GecisAgi>? = null, tahmin: ((gorulen: List<Dizi>, saklanan: List<Dizi>) -> List<Dizi>)? = null, durdu: () -> Boolean = { false }): Cevap {
        // Söylenen sürenin içinden gelen anlar yalnız üyelerin eğitimine gider: sayıya, bölmeye ve sınamaya girmez.
        val ekler = hepsi.filter { !it.asil }; val asil = if (ekler.isEmpty()) hepsi else hepsi.filter { it.asil }
        val kesin = asil.filter { it.kaynak != Dizi.ON && it.y != 0.5f }
        val nd = kesin.filter { it.y > 0.5f }.distinctBy { it.grup to it.z }.size; val no = kesin.filter { it.y < 0.5f }.distinctBy { it.grup to it.z }.size
        val onEg = asil.isNotEmpty() && asil.all { it.kaynak == Dizi.ON }
        if (!onEg && (nd < EN_AZ_DAGILMA || no < EN_AZ_ODAK) && asil.none { it.kaynak == Dizi.ILERI }) return Cevap(null, Neden.AZ_ORNEK, null)
        // İnce ayar yalnız, üyelerinin neyi görmediği bilinen modelin üstüne yapılır. Öteki durumda başlangıç modelinden kurulur.
        val bilinen = onceki?.bolumler.orEmpty(); val eski = onceki?.oturumlu == true
        val ayrik = if (asil.none { it.ayri != null }) asil else asil.map { it.ayri ?: it }
        fun duzen(oturumlu: Boolean, bilinen: Map<Long, Int>, surer: Boolean = false): Duzen? { val d = if (oturumlu) ayrik else asil
            return (if (oturumlu) oturumla(d, bilinen, surer) else bolumle(d, bilinen))?.takeIf { onEg || yeter(d, it) }?.let { Duzen(d, it, oturumlu) } }
        // Düzen değişince eski blokların bölümü geçmez: oturum onlara bölünmüştü. Günlerinki kalır, blok numaraları eksidir.
        fun uyan(oturumlu: Boolean) = if (oturumlu == eski) bilinen else bilinen.filterKeys { it >= 0 }
        val ince = if (istenen.gunluk && bilinen.isNotEmpty() && (if (eski) ayrik else asil).none { it.kaynak == Dizi.ILERI && it.grup !in bilinen }) duzen(eski, bilinen, true) else null
        val gunluk = ince != null
        // Ağırlık eldeki modelden sürüyorsa düzen değişmez. Eski atama artık her üyeye iki sınıf vermiyorsa, başlangıç modelinden kurarken baştan dağıtılır: o hiçbir günü görmedi.
        val duzen = ince ?: (if (on == null && onceki != null) duzen(eski, bilinen, true) else duzen(true, uyan(true)) ?: duzen(true, emptyMap()) ?: duzen(false, uyan(false)) ?: duzen(false, emptyMap())) ?: return Cevap(null, Neden.YETMEDI, null)
        val diziler = duzen.diziler; val bolumler = duzen.bolumler
        val ayar = Ayar(istenen.agir, gunluk, istenen.iplik, istenen.tohum)
        val az = kesin.count { it.kaynak != Dizi.ILERI || it.blok != it.grup } < DONDUR; val dondur = !onEg && az && on != null
        val tahminci = tahmin.takeIf { !onEg && !az && !gunluk }
        val dayanak = (if (gunluk) onceki else on ?: onceki)?.agirliklar
        val uyeBasi = if (ayar.agir) 2 else 1
        val havuz = Executors.newFixedThreadPool(ayar.iplik.coerceIn(1, 8))
        try {
            val isler = (0 until BOLUM * uyeBasi).map { u -> Callable { uye(diziler, ekler, tahminci, bolumler, oruntu, u % BOLUM, u, dondur, dayanak?.getOrNull(u % max(1, dayanak.size)), ayar, Arsiv.gunu(simdi), durdu) } }
            val sonuc = havuz.invokeAll(isler).map { it.get() }
            if (durdu() || sonuc.any { it == null }) return Cevap(null, Neden.DURDU, null)
            val c = birlestir(sonuc.filterNotNull(), duzen, oruntu, onceki, onEg, dondur, simdi)
            val m = c.model; val gk = kodlar ?: on?.let(GecisAlistirma::baslangic); if (m == null || onEg || gk == null) return c
            val g = GecisEgitimi.kur(m, hepsi, onceki, gk, ayar, havuz, durdu); if (g.durdu) return Cevap(null, Neden.DURDU, null)
            return if (g.red) Cevap(null, Neden.KOTU, c.aday, c.kapi) else if (g.yol == null) c else Cevap(m.gecisle(g.yol), c.neden, c.aday, c.kapi)
        } finally { havuz.shutdownNow() }
    }

    private val BOS = AgModeli.Sayi(0, 0).let { SeyirModeli.Sonuc(0, false, it, it, 0, it, it, it, it, 0, false, 0f) }

    private class Uye(val ag: Seyir, val lin: FloatArray, val esleme: Oruntu.Esleme?, val bolum: Int, val ic: List<Pair<Float, Dizi>>, val dis: List<Pair<Float, Dizi>>, val iz: List<Pair<Long, FloatArray>>, val orta: FloatArray, val olcek: FloatArray, val kayip: Float)

    private fun kaliplar(o: Oruntu?, x: List<FloatArray>) = if (o == null) IntArray(0) else IntArray(x.size) { o.kalip(x[it]) }

    private fun uye(hepsi: List<Dizi>, ekler: List<Dizi>, tahminci: ((List<Dizi>, List<Dizi>) -> List<Dizi>)?, bolumler: Map<Long, Int>, oruntu: Oruntu?, b: Int, tohum: Int, dondur: Boolean, dayanak: FloatArray?, ayar: Ayar, bugun: Long, durdu: () -> Boolean): Uye? {
        val rnd = Random(ayar.tohum * 1000 + tohum)
        // Başlangıç dizileri (yapay) hiçbir zaman sınamaya girmez; kullanıcının dizileri gruplarına göre bölünür.
        val dis = hepsi.filter { it.kaynak != Dizi.ON && bolumler[it.grup] == b }
        val egitim = hepsi.filter { it.kaynak == Dizi.ON || bolumler[it.grup] != b }
        // İleri eğitimin blokları hep öğrenmede kalır: aynı oturumun bloğu ne zaman durulacağını söyleyemez, dağılması da zaten azdır.
        val gruplar = egitim.filter { it.kaynak != Dizi.ILERI }.map { it.grup }.distinct()
        val icG = gruplar.filter { Math.floorMod(it * 40503L + tohum, 5L) == 0L }.toSet()
        var ic = egitim.filter { it.grup in icG }; var ogren = egitim.filter { it.grup !in icG }
        if (ic.count { it.y > 0.5f } < 3 || ic.count { it.y < 0.5f } < 3 || ogren.size < 10 || ogren.none { it.y > 0.5f } || ogren.none { it.y < 0.5f }) { ogren = egitim; ic = emptyList() }
        // Durma ölçüsünün yanıtları da saklanır: onlardan çıkan etiket ne zaman durulacağını kaydırmasın.
        val tahminler = if (tahminci == null || durdu()) emptyList() else olculu(tahminci(ogren, dis + ic), ogren)
        // Söylenen süre: yanıtın günü bu üyenin eğitimindeyse sürenin içindeki anlar da oradadır.
        // Dağılma örneği, günü burada sınanmıyor ve durma ölçüsünde değilse katılır: oturuş ve ışık aynıdır.
        // Bölümü daha belli olmayan bugünün örneği bekler: sonraki ince ayarda o günü sınayacak üye onu görmüş olurdu.
        if (ekler.isNotEmpty()) { val g = ogren.map { it.grup }.toSet(); val gizli = (dis + ic).flatMap { d -> (d.hangi?.an ?: d.z).let { listOf(Arsiv.gunu(it), Arsiv.gunu(it - 600_000L)) } }.toSet()
            ogren = ogren + ekler.filter { e -> if (e.kaynak == Dizi.ILERI) e.hangi!!.an.let { it > 0 && Arsiv.gunu(it).let { q -> q !in gizli && (q < bugun || q in bolumler) } } else e.grup in g } }
        // Örüntü eşlemesi yalnız öğrenme dizilerinden: sınama ve iç doğrulama görülmez.
        val esleme = oruntu?.let { o -> Oruntu.Esleme.kur(ogren.filter { it.kaynak != Dizi.ON || hepsi.all { q -> q.kaynak == Dizi.ON } }.map { Triple(kaliplar(o, it.x), it.y, it.agirlik) }) }
        fun ozl(d: Dizi) = SeyirOzellik.cikar(d.x, esleme?.kanit(kaliplar(oruntu, d.x)))
        // Sınıf ağırlığı: iki sınıfın toplam ağırlığı eşit, oran en çok 5.
        val wd = ogren.filter { it.y > 0.5f }.sumOf { it.agirlik.toDouble() }.toFloat(); val wo = ogren.filter { it.y < 0.5f }.sumOf { it.agirlik.toDouble() }.toFloat()
        val kd = if (wd > 0) ((wd + wo) / (2 * wd)).coerceIn(0.2f, 5f) else 1f; val ko = if (wo > 0) ((wd + wo) / (2 * wo)).coerceIn(0.2f, 5f) else 1f
        fun sinif(d: Dizi) = d.agirlik * if (d.y > 0.5f) kd else if (d.y < 0.5f) ko else 1f
        val kopya = if (ayar.agir) 6 else if (ayar.gunluk) 2 else 3

        // Doğrusal yargı: ölçeklenmiş özellikler, düzenli lojistik bağlanım.
        val fl = ArrayList<Pair<FloatArray, Dizi>>(); for (d in ogren) { fl.add(ozl(d) to d); repeat(kopya - 1) { val x = artir(d.x, rnd, 1f); fl.add(SeyirOzellik.cikar(x, esleme?.kanit(kaliplar(oruntu, x))) to d) } }
        val orta = FloatArray(SeyirOzellik.BOY) { k -> fl.map { it.first[k] }.sorted()[fl.size / 2] }
        val olcek = FloatArray(SeyirOzellik.BOY) { k -> val s = fl.map { it.first[k] }.sorted(); max(0.05f, (s[fl.size * 9 / 10] - s[fl.size / 10]) / 2.56f) }
        val lin = FloatArray(SeyirOzellik.BOY + 1)
        run { val g = FloatArray(lin.size); val m = FloatArray(lin.size); val v = FloatArray(lin.size); val adim = if (ayar.agir) 600 else 300
            val l2 = if (ayar.agir) 0.02f else 0.04f
            for (t in 1..adim) { g.fill(0f); var top = 0f
                for ((f, d) in fl) { var s = lin[SeyirOzellik.BOY]; for (k in 0 until SeyirOzellik.BOY) s += lin[k] * ((f[k] - orta[k]) / olcek[k]).coerceIn(-4f, 4f)
                    val e = (OdakModeli.sigmoid(s) - d.y) * sinif(d); top += sinif(d); for (k in 0 until SeyirOzellik.BOY) g[k] += e * ((f[k] - orta[k]) / olcek[k]).coerceIn(-4f, 4f); g[SeyirOzellik.BOY] += e }
                for (k in lin.indices) { val q = g[k] / top + if (k < SeyirOzellik.BOY) l2 * lin[k] else 0f; m[k] = 0.9f * m[k] + 0.1f * q; v[k] = 0.999f * v[k] + 0.001f * q * q
                    lin[k] -= 0.03f * (m[k] / (1 - Math.pow(0.9, t.toDouble()).toFloat())) / (sqrt(v[k] / (1 - Math.pow(0.999, t.toDouble()).toFloat())) + 1e-6f) } } }

        // Yinelemeli ağ.
        val ag = Seyir(dayanak?.copyOf() ?: Seyir.kur(ayar.tohum * 7 + tohum).w)
        if (dayanak == null || !dondur && !ayar.gunluk) Seyir.basiKur(ag.w, ayar.tohum * 13 + tohum)
        val g = FloatArray(Seyir.BOY); val s = Seyir.Alan(); val adam = Adam(Seyir.BOY, dayanak)
        val hizAg = if (ayar.gunluk) 3e-4f else 1e-3f; val hizBas = if (ayar.gunluk) 1e-3f else 3e-3f
        val devir = if (ayar.gunluk) 8 else if (ayar.agir) 60 else 30; val sabir = if (ayar.agir) 8 else 5
        var enIyi = Float.MAX_VALUE; var enW = ag.w.copyOf(); var bekle = 0; var sonKayip = 0f
        fun kayip(l: List<Dizi>): Float { var t = 0f; var w = 0f; for (d in l) { val p = OdakModeli.sigmoid(ag.puan(d.x, s)).coerceIn(1e-4f, 1 - 1e-4f); val q = sinif(d); t += -q * (d.y * ln(p) + (1 - d.y) * ln(1 - p)); w += q }; return t / max(w, 1e-6f) }
        for (e in 0 until devir) {
            if (durdu()) return null
            val sira = (if (tahminler.isEmpty()) ogren else ogren + tahminler).shuffled(rnd); var n = 0
            for (d in sira) { val x = artir(d.x, rnd, if (ayar.gunluk) 0.6f else 1f)
                ag.ogren(x, d.y, sinif(d), g, s, rnd, 0.2f, dondur); n++
                if (n % 16 == 0 || n == sira.size) { adam.adim(ag.w, g, hizAg, hizBas, if (ayar.gunluk) 0.5f else 0.05f) } }
            if (ic.isEmpty()) continue
            val k = kayip(ic); sonKayip = k
            if (k < enIyi - 1e-4f) { enIyi = k; enW = ag.w.copyOf(); bekle = 0 } else if (++bekle >= sabir && e >= 6) break
        }
        if (ic.isNotEmpty()) System.arraycopy(enW, 0, ag.w, 0, enW.size)
        val ust = SeyirModeli(listOf(ag), listOf(lin), listOf(esleme), oruntu, orta, olcek, 1f, 0f, arrayOf(FloatArray(2 * Seyir.H)), FloatArray(2 * Seyir.H), FloatArray(2 * Seyir.H) { 1f }, 1f, emptyMap(), emptyMap(), BOS)
        fun ham(d: Dizi): Float { val p = ag.puan(d.x, s); return (p + ust.dogrusal(lin, ozl(d))) / 2 }
        val iz = ogren.filter { it.kaynak != Dizi.ON }.ifEmpty { ogren }.shuffled(rnd).take(300).map { ag.puan(it.x, s); it.grup to s.ozet.copyOf() }
        return Uye(ag, lin, esleme, b, ic.map { ham(it) to it }, dis.map { ham(it) to it }, iz, orta, olcek, if (ic.isEmpty()) Float.NaN else enIyi)
    }

    /** Tahmini etiketlerin ağırlığı gerçek yanıtlara göre sınırlanır. Sınıf ağırlığı yalnız gerçeklerden çıktığı için sınır her sınıfta ayrıdır. Tek sınıftan tahmin dengeyi kaydırır, kullanılmaz. */
    private fun olculu(l: List<Dizi>, gercek: List<Dizi>): List<Dizi> {
        val s = (0..1).map { c -> l.filter { it.y != 0.5f && (it.y > 0.5f) == (c == 1) } }; if (s.any { it.isEmpty() }) return emptyList()
        val k = (0..1).map { c -> val w = gercek.sumOf { if (it.asil && it.kaynak != Dizi.ILERI && it.kaynak != Dizi.ON && it.y == c.toFloat()) it.agirlik.toDouble() else 0.0 }
            min(1.0, TAHMIN_PAY * w / s[c].sumOf { it.agirlik.toDouble() }.coerceAtLeast(1e-6)).toFloat() }
        return if (k.any { it <= 0f }) emptyList() else (0..1).flatMap { c -> s[c].map { Dizi(it.z, it.grup, it.y, it.agirlik * k[c], it.kaynak, it.x, asil = false) } }
    }

    private fun birlestir(u: List<Uye>, duzen: Duzen, oruntu: Oruntu?, onceki: SeyirModeli?, onEg: Boolean, dondur: Boolean, simdi: Long): Cevap {
        // Kalibrasyon (Platt): yalnız iç doğrulamadan. Az veride egim 1, kayma 0'a çekilir.
        val ic = u.flatMap { it.ic }.filter { it.second.y != 0.5f }
        var a = 1f; var c = 0f
        if (ic.size >= 12) repeat(300) { var ga = 0f; var gc = 0f; for ((p, d) in ic) { val e = OdakModeli.sigmoid(a * p + c) - d.y; ga += e * p; gc += e }
            a -= 0.05f * (ga / ic.size + 0.1f * (a - 1f)); c -= 0.05f * (gc / ic.size + 0.1f * c) }
        a = a.coerceIn(0.3f, 2f); c = c.coerceIn(-2f, 2f)
        // Dış sınama: her dizi onu hiç görmemiş üyelerle. Yapay diziler burada yoktur.
        val dis = u.flatMap { it.dis }.groupBy { it.second }.map { (d, l) -> d to l.map { it.first }.average().toFloat() }.filter { it.first.y != 0.5f }
        // Olay başına tek yargı: ileri eğitim bloğunun üst üste binen pencereleri ayrı örnek sayılmaz.
        val gormeden = HashMap<Long, Float>(); for ((o, l) in dis.groupBy { it.first.olay }) gormeden[o] = l.map { a * it.second + c }.average().toFloat().coerceIn(-5f, 5f)
        val olaylar = dis.map { it.first }.distinctBy { it.olay }
        fun say(y: Int, uyar: (Dizi) -> Boolean): AgModeli.Sayi { val l = olaylar.filter { (it.y > 0.5f) == (y == 1) && uyar(it) }; return AgModeli.Sayi(l.count { (gormeden.getValue(it.olay) > 0) == (y == 1) }, l.size) }
        fun gunluk(d: Dizi) = d.kaynak == Dizi.YANIT && !d.oturum
        fun secili(d: Dizi) = d.kaynak == Dizi.SECILI && !d.oturum
        val izG = u[0].iz.map { it.first }; val izler = u[0].iz.map { it.second }; val io = FloatArray(2 * Seyir.H) { k -> izler.map { it[k] }.sorted()[izler.size / 2] }
        val ix = FloatArray(2 * Seyir.H) { k -> val s = izler.map { it[k] }.sorted(); max(0.05f, (s[s.size * 9 / 10] - s[s.size / 10]) / 2.56f) }
        val z = izler.map { AgModeli.izOlc(it, io, ix) }
        val komsu = z.indices.map { i -> var e = Float.MAX_VALUE; for (j in z.indices) if (j != i) e = min(e, Ani.uzaklik2(z[i], z[j])); sqrt(e) }.sorted()
        // Başka bir grubun en yakın izi ne kadar uzak: yüzde 90'ı bunun altında. Aynı bloğun üst üste binen pencereleri birbirinin kopyasıdır, sayılsaydı yeni günün her anı yabancı görünürdü.
        val uzak = z.indices.mapNotNull { i -> z.indices.filter { izG[it] != izG[i] }.minOfOrNull { Ani.uzaklik2(z[i], z[it]) }?.let { sqrt(it) } }.sorted()
        val sinir = (if (uzak.size >= 20 && !onEg) uzak[uzak.size * 9 / 10] else komsu.getOrElse(komsu.size / 2) { 1f }).coerceAtLeast(0.05f)
        val s = SeyirModeli.Sonuc(simdi, onEg, say(0, ::gunluk), say(1, ::gunluk), olaylar.filter(::gunluk).map { it.grup }.distinct().size, say(0, ::secili), say(1, ::secili), say(0) { it.oturum }, say(1) { it.oturum }, duzen.diziler.size, dondur, u.mapNotNull { it.kayip.takeIf { k -> k.isFinite() } }.average().toFloat().takeIf { it.isFinite() } ?: 0f)
        // Ortak ölçek: ilk üyeninki. Üyeler kendi ölçeğiyle eğitildiği için doğrusal ağırlık o ölçeğe çevrilir.
        val o0 = u[0].orta; val s0 = u[0].olcek
        val lin = u.map { m -> FloatArray(SeyirOzellik.BOY + 1).also { w -> var b = m.lin[SeyirOzellik.BOY]
            for (k in 0 until SeyirOzellik.BOY) { val r = s0[k] / m.olcek[k]; w[k] = m.lin[k] * r; b += m.lin[k] * (o0[k] - m.orta[k]) / m.olcek[k] }; w[SeyirOzellik.BOY] = b } }
        if (lin.any { w -> w.any { !it.isFinite() } } || u.any { m -> m.ag.w.any { !it.isFinite() } }) return Cevap(null, Neden.KOTU, null)
        val model = SeyirModeli(u.map { it.ag }, lin, u.map { it.esleme }, oruntu, o0, s0, a, c, z.toTypedArray(), io, ix, sinir, duzen.bolumler, gormeden, s, oturumlu = duzen.oturumlu)
        if (onceki == null || onceki.sonuc.onEgitim || onEg) return Cevap(model, Neden.KABUL, s)
        val ayniDuzen = onceki.oturumlu == duzen.oturumlu; val k = kapi(onceki, gormeden, olaylar, ayniDuzen)
        // Ortak olay azsa onlara bakılmaz. O zaman yalnız, iki modelin görmeden aldığı bütün sonuç aralıkları ayrıysa red verilir.
        val e = onceki.sonuc; val gunle = e.gunYeter && s.gunYeter
        fun od(q: SeyirModeli.Sonuc) = if (gunle) q.gunOdak else if (ayniDuzen) q.hepOdak else q.ayriOdak
        fun dg(q: SeyirModeli.Sonuc) = if (gunle) q.gunDagilma else if (ayniDuzen) q.hepDagilma else q.ayriDagilma
        val red = k?.red ?: (min(od(s).n, dg(s).n) > 0 && min(od(e).n, dg(e).n) > 0 && ust(od(s)) + ust(dg(s)) < od(e).alt + dg(e).alt)
        return if (red) Cevap(null, Neden.KOTU, s, k) else Cevap(model, Neden.KABUL, s, k)
    }

    /** Güven aralığının üst sınırı. */
    private fun ust(s: AgModeli.Sayi) = 1f - AgModeli.Sayi(s.n - s.dogru, s.n).alt

    /** Karşılaştırma için gereken en az ortak olay. */
    private const val KAPI_ODAK = 10; private const val KAPI_DAGILMA = 6
    /** Tek yönlü %95. */
    private const val KANIT = 1.645f

    /**
     * Kapı: iki model aynı olaylarda, ikisi de görmeden. Eski modelin yargısı, olayı görmemiş üyelerinindir; olay o modelden
     * sonra yaşandıysa yanıttan önce canlı verdiği yargıdır. Red için yenisinin eşli farkı, sınıflar eşit sayılınca, rastlantıyla
     * açıklanamayacak kadar kötü olmalı. null: ortak olay az. ayniDuzen değilse eğitim oturumlarının ve günlerinin saklanmış yargısı
     * karşılaştırılmaz: bir modelin üyeleri o oturumun öteki bloklarını görmüştü, sınavı ötekinden kolaydı.
     */
    private fun kapi(onceki: SeyirModeli, yeni: Map<Long, Float>, olaylar: List<Dizi>, ayniDuzen: Boolean): Kapi? {
        val gunler = if (ayniDuzen) emptySet() else olaylar.mapNotNull { it.hangi?.an }.map(Arsiv::gunu).toSet()
        return karsilastir(olaylar.mapNotNull { d ->
            val e = onceki.gormeden[d.olay]?.takeIf { ayniDuzen || !d.oturum && Arsiv.gunu(d.z) !in gunler } ?: d.canli.takeIf { it.isFinite() && d.kaynak != Dizi.ILERI && d.z > onceki.sonuc.z } ?: return@mapNotNull null; yeni[d.olay]?.let { y -> floatArrayOf(d.y, e, y) }
        })
    }

    /** Aynı olaylarda iki yargı, ikisi de görmeden. l: olay başına gerçek (0 ya da 1), eski yargı, yeni yargı. */
    internal fun karsilastir(olaylar: List<FloatArray>): Kapi? {
        // Sınıf başına: eskinin doğrusu, yeninin doğrusu, eşli doğru farkı, eşli yanılma farkı.
        val l = List(2) { ArrayList<FloatArray>() }
        for ((g, e, y) in olaylar) {
            fun dogru(q: Float) = if ((q > 0) == (g > 0.5f)) 1f else 0f
            fun yanilma(q: Float) = (OdakModeli.sigmoid(q) - g).let { it * it }
            l[if (g > 0.5f) 1 else 0].add(floatArrayOf(dogru(e), dogru(y), dogru(e) - dogru(y), yanilma(y) - yanilma(e)))
        }
        if (l[0].size < KAPI_ODAK || l[1].size < KAPI_DAGILMA) return null
        fun ort(k: Int) = (l[0].map { it[k] }.average() + l[1].map { it[k] }.average()).toFloat() / 2
        /** Eşli farkın kendi oynamasına oranı. Bütün farklar eşitse oynama yoktur, küçük bir pay eklenir. */
        fun kanit(k: Int) = ort(k) / (sqrt(l.sumOf { q -> val m = q.map { it[k] }.average(); q.sumOf { (it[k] - m) * (it[k] - m) } / (q.size - 1) / q.size }.toFloat()) / 2 + 0.005f)
        return Kapi(ort(0), ort(1), l[0].size + l[1].size, max(kanit(2), kanit(3)), ort(3))
    }

    /**
     * Kamera açısı, ışık ve görünürlük değişimi taklidi. guc 0-1. Ölçeklenmiş hecelerde: topluca kayma (tablet başka açıda, kişi
     * başka oturuşta), adım adım titreme (loş ışıkta noktalar titrer), yüzün ya da vücudun kısa kaybı, zamanın biraz bükülmesi.
     */
    fun artir(x: List<FloatArray>, r: Random, guc: Float): List<FloatArray> {
        val n = x.size; val bas = if (n > Seyir.EN_AZ_T + 5) r.nextInt(0, max(1, (n * 0.3f).toInt())) else 0
        fun g() = r.nextFloat() * 2 - 1
        val bakis = floatArrayOf(g() * 0.6f * guc, g() * 0.6f * guc); val baskay = floatArrayOf(g() * 0.6f * guc, g() * 0.6f * guc)
        val durus = FloatArray(Hece.D) { k -> if (k == Hece.BOYUN || k == Hece.ONE || k == Hece.YANA || k == Hece.GOVDE || k == Hece.YER_X || k == Hece.YER_Y || k == Hece.YAKIN) g() * 0.5f * guc else 0f }
        val hiz = 1f + g() * 0.25f * guc; val titreme = 0.12f * guc * (0.5f + r.nextFloat())
        val l = ArrayList<FloatArray>(n)
        var i = bas
        while (i < n) {
            val h = x[i].copyOf()
            h[Hece.GX] += bakis[0]; h[Hece.GY] += bakis[1]; h[Hece.BX] += baskay[0]; h[Hece.BY] += baskay[1]
            for (k in Hece.SUREKLI) { h[k] += durus[k] + (r.nextFloat() - 0.5f) * 2 * titreme }
            for (k in intArrayOf(Hece.BAKIS_HIZ, Hece.BAS_HIZ, Hece.BILEK_HIZ, Hece.BAKIS_YAY)) h[k] = h[k] * hiz + (hiz - 1f)
            if (r.nextFloat() < 0.06f * guc) { h[Hece.GX] = 0f; h[Hece.GY] = 0f; h[Hece.BAKIS_HIZ] = 0f; h[Hece.BAKIS_YAY] = 0f; h[Hece.KAPAK] = 0f; h[Hece.GOZ_VAR] = 0f }
            l.add(h)
            // Zaman bükmesi: ara sıra bir hece atlanır ya da yinelenir.
            val q = r.nextFloat(); i += if (q < 0.05f * guc) 2 else if (q < 0.1f * guc) 0 else 1
            if (l.size > n + 5) break
        }
        return if (l.size >= min(Seyir.EN_AZ_T, x.size)) l else x
    }

    /** Ayrı öğrenme hızlı Adam: yinelemeli bölüm yavaş, karar başı daha hızlı. dayanak verilirse ağırlıklar ona bağlıdır (L2-SP). */
    private class Adam(n: Int, private val dayanak: FloatArray?) {
        private val m = FloatArray(n); private val v = FloatArray(n); private var t = 0
        fun adim(w: FloatArray, g: FloatArray, hizAg: Float, hizBas: Float, bag: Float) {
            t++; var boy = 0.0; for (x in g) boy += x * x; val k = min(1.0, 1.0 / sqrt(boy).coerceAtLeast(1e-12)).toFloat()
            val b1 = 1f - Math.pow(0.9, t.toDouble()).toFloat(); val b2 = 1f - Math.pow(0.999, t.toDouble()).toFloat()
            for (i in w.indices) { val q = g[i] * k; if (q == 0f && m[i] == 0f) continue; m[i] = 0.9f * m[i] + 0.1f * q; v[i] = 0.999f * v[i] + 0.001f * q * q
                val h = if (i < Seyir.O_A) hizAg else hizBas
                w[i] -= h * (m[i] / b1) / (sqrt(v[i] / b2) + 1e-8f) + h * (if (dayanak != null && i < Seyir.O_A) bag * (w[i] - dayanak[i]) else 0f) + h * 0.01f * w[i] }
            g.fill(0f)
        }
    }

    /** Uzun yazılmış bir dizi: ardışık heceler gruplarında (oturum) ve sürekli olmalı. */
    fun pencereler(z: LongArray, n: Int, son: Long, uzunluk: Long = 180_000L): IntRange? {
        var b = -1; var s = -1
        for (i in 0 until n) { if (z[i] > son) break; if (z[i] >= son - uzunluk - 5_000) { if (b < 0) b = i; s = i } }
        return if (b < 0 || s - b + 1 < Seyir.EN_AZ_T) null else b..s
    }
}

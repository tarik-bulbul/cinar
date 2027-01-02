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

/** Kullanıma alınmış derin model: dokuz ağ (eskisinde üç), ölçekleri ve sınama sonucu. Değişmez, yenisi yerine geçer. */
class AgModeli internal constructor(
    /** i'nci ağ, i % BOLUM bölümünü görmemiştir. */ internal val aglar: List<Ag>, /** Her bölümün ağlarının yanındaki doğrusal yargı, aynı günlerden. Eski modelde boştur. */ internal val dogrular: List<Dogrusal>,
    /** İş ve açı başına kişinin olağan hâli. */
    private val baglamlar: Map<Pair<Int, Int>, Baglam>, private val genel: Baglam, /** Ortancaya ek olarak yayılmaya da bölünüyor mu. */ val olcekli: Boolean,
    /** Yanıtla öğrenilmiş kamera açıları. Ötekilerde pay sınırı ayrıdır. */ private val acilar: Set<Int>,
    private val egim: Float, private val kayma: Float,
    /** Eğitimde görülmüş anların izleri. Yeni bir anın tanıdık olup olmadığı bunlara uzaklığından anlaşılır. */
    private val izler: Array<FloatArray>, private val izOrta: FloatArray, private val izOlcek: FloatArray, private val izSinir: Float,
    /** Olay başına, onu hiç görmemiş ağın yargısı. Sonraki aday bununla karşılaştırılır. */
    internal val gormeden: Map<Long, Float>,
    val sonuc: Sonuc,
    /** Eğitimin gördüğü fotoğrafların temsilcileri. Sonradan silinen ya da eklenen fotoğraf, yeni eğitime kadar kararı değiştirmez. */
    internal val fotolar: Map<Pair<Int, Int>, List<AgFoto>> = emptyMap(),
    /** Zengin ölçülerin olağanı. Ağ onlarla hiç eğitilmediyse null. */ internal val duyu: AgDuyuHali? = null,
    /** İleri eğitimin oturumları bölünmeden mi sınandı. */ val oturumlu: Boolean = false,
    /** Öyleyse ileri eğitimin olayları hangi bölümdeydi: o bölümün ağı onları ve oturumlarını görmedi. */ internal val bolumler: Map<Long, Int> = emptyMap(),
    /** İç günlerde onsuz daha iyi çıkan bilgiler, bit olarak: [AgEgitimi.FOTOLAR], [AgEgitimi.ZENGINLER], [AgEgitimi.TAHMINLER]. */ internal val kapali: Int = 0,
) {
    /** Bugünkü sayıda ağ var mı. */
    val tamSayi: Boolean get() = aglar.size == AgEgitimi.AG
    private val kanallar = fotolar.mapValues { FotoKanali(it.value) }.filterValues { !it.bos }

    /** Doğru bilinen ve sorulan. Yüzde tek başına aldatır: 5/6 ile 50/60 aynı şey değildir. */
    class Sayi(val dogru: Int, val n: Int) {
        val yuzde: Int get() = if (n == 0) -1 else (dogru * 100f / n).roundToInt()
        /** Güven aralığının alt sınırı (Wilson, tek yönlü %95). Az örnekte düşüktür. */
        val alt: Float get() { if (n == 0) return 0f; val z = 1.645f; val p = dogru.toFloat() / n; val q = z * z / n
            return ((p + q / 2 - z * sqrt((p * (1 - p) + q / 4) / n)) / (1 + q)).coerceIn(0f, 1f) }
    }

    /**
     * Sınama sonucu. Ne ağın kendisi, ne durma anı, ne de ölçeği bu anları görmüştür.
     * gunOdak, gunDagilma: başka günlerde verilen yanıtlar. oturumOdak, oturumDagilma: ileri eğitimin saklanan oturumları; üçten az
     * oturumda ([AgModeli.oturumlu] değilse) saklanan dakikaları. O zaman oturuş ve ışık aynıdır, kolaydır. Ayrı yazılır. nadir: en az tanınan seyrek tür.
     * ezber: görmediğinde, gördüğüne göre ne kadar çok yanıldığı.
     */
    class Sonuc(val z: Long, val haftalik: Boolean, val gunOdak: Sayi, val gunDagilma: Sayi, val gun: Int, val oturumOdak: Sayi, val oturumDagilma: Sayi, val nadir: Sayi, /** Bir açı tümüyle dışarıda bırakılınca. aci: kaç açıda sınandı. */ val aciOdak: Sayi, val aciDagilma: Sayi, val aci: Int, val kayip: Float, val ezber: Float) {
        /** Farklı günlerden gelen sonuç söz hakkı vermeye yeter mi. */
        val gunYeter: Boolean get() = gun >= EN_AZ_GUN && gunOdak.n >= 15 && gunDagilma.n >= 10
        val odak: Sayi get() = if (gunYeter) gunOdak else Sayi(gunOdak.dogru + oturumOdak.dogru, gunOdak.n + oturumOdak.n)
        val dagilma: Sayi get() = if (gunYeter) gunDagilma else Sayi(gunDagilma.dogru + oturumDagilma.dogru, gunDagilma.n + oturumDagilma.n)
        /** Karardaki en büyük payı, güven aralığının alt sınırından. Sınavla başlar, farklı günlerin yanıtları geldikçe onlara devreder. */
        val guc: Float get() = Kurul.soz(gunOdak, gunDagilma, min(gun.toFloat() / EN_AZ_GUN, min(gunOdak.n / 15f, gunDagilma.n / 10f)), Sayi(gunOdak.dogru + oturumOdak.dogru, gunOdak.n + oturumOdak.n), Sayi(gunDagilma.dogru + oturumDagilma.dogru, gunDagilma.n + oturumDagilma.n), oturumOdak, oturumDagilma, EN_COK_PAY)
        /** Kullanıcının onayladığı, ağın görmediği bölümler. Açıyı dışarıda bırakan sınav varsa odur: başka günü o daha iyi anlatır. */
        val sinavOdak: Sayi get() = if (aciSinavi) aciOdak else oturumOdak
        val sinavDagilma: Sayi get() = if (aciSinavi) aciDagilma else oturumDagilma
        private val aciSinavi get() = oturumOdak.n > 0 && aci >= 2 && aciOdak.n >= 15 && aciDagilma.n >= 10
        /** Hiç yanıt verilmemiş kamera açısındaki payı. Açıyı dışarıda bırakan sınama yapılamadıysa düşüktür. */
        val yeniAciGucu: Float get() = min(guc, if (aci >= 2 && aciOdak.n >= 15 && aciDagilma.n >= 10) Kurul.guvenPayi(aciOdak, aciDagilma) * EN_COK_PAY else Kurul.ILK_PAY)
    }

    /** l: dağılma lehine log-olasılık oranı. pay: bu anda ne kadar güvenilir. tanidik: 0-1. uyum: üç bölümün ağları ne kadar aynı fikirde, 0-1. */
    class Karar(val l: Float, val pay: Float, val tanidik: Float, val uyum: Float)

    private val alan = Ag.Alan()

    /** Silinen iş ve açılar çıkar. Silinen açının numarası yeni bir açıya verilebilir, eskisinin olağan hâli ona uygulanmamalı. */
    fun yalniz(isler: Set<Int>, yerler: Set<Int>) = AgModeli(aglar, dogrular, baglamlar.filterKeys { it.first in isler && it.second in yerler }, genel, olcekli, acilar.filter { it in yerler }.toSet(), egim, kayma, izler, izOrta, izOlcek, izSinir, gormeden, sonuc, fotolar.filterKeys { it.first in isler && it.second in yerler }, duyu?.yalniz(isler, yerler), oturumlu, bolumler, kapali)

    /**
     * p: akıştan 120 satır. yedek: bu işin bu açıdaki olağan hâli, modelde yoksa. gecici: yalnız bu oturumdan, az veriyle çıktı. zengin: aynı 24 saniyenin zengin ölçüleri, yoksa null.
     */
    @Synchronized fun karar(p: FloatArray, isi: Int, yer: Int, yedek: Baglam?, gecici: Boolean = false, zengin: AgDuyu? = null): Karar {
        val o = baglamlar[isi to yer] ?: yedek; val b = o ?: genel; val c = Ani.sikistir(p); val x = Ani.giris(c, b.orta, if (olcekli) b.carpan(genel) else null); val f = if (kapali and AgEgitimi.FOTOLAR != 0) null else kanallar[isi to yer]?.olc(c)
        if (duyu != null && zengin != null && kapali and AgEgitimi.ZENGINLER == 0) AgDuyuHali.doldur(x, duyu.kanallar(zengin, isi, yer))
        // Aynı bölümün ağları önce kendi aralarında ortalanır: eğim ve uyum üç bölümün yargısındandır.
        val q = FloatArray(AgEgitimi.BOLUM); var iz: FloatArray? = null
        for (b in q.indices) { FotoKanali.doldur(x, f, b); q[b] = AgEgitimi.bolumPuani(aglar, b, dogrular.getOrNull(b), x, alan) { if (iz == null) iz = alan.ozet.copyOf() } }
        val m = q.average().toFloat(); var v = 0f; for (a in q) v += (a - m) * (a - m); v = egim * sqrt(v / q.size)
        var en = Float.MAX_VALUE; val z = izOlc(iz!!, izOrta, izOlcek); for (t in izler) { val d = Ani.uzaklik2(t, z); if (d < en) en = d }
        // Yüz pencerenin yarısından azında görünüyorsa ağ davranışı değil boşluğu okur, payı küçülür. Kapalı göz görünmüyor sayılmaz.
        val gorunen = (0 until Akis.PENCERE).count { !p[it * Akis.KANAL + Akis.KAPAK].isNaN() || !p[it * Akis.KANAL].isNaN() } * 2f / Akis.PENCERE
        val tanidik = (2f - sqrt(en) / izSinir).coerceIn(0f, 1f) * (if (o == null || gecici && isi to yer !in baglamlar) 0.5f else 1f) * gorunen.coerceAtMost(1f); val uyum = 1f / (1f + v * v / 1.5f)
        if (!m.isFinite()) return Karar(0f, 0f, 0f, 0f)
        return Karar((egim * m + kayma).coerceIn(-4f, 4f), (if (yer in acilar) sonuc.guc else sonuc.yeniAciGucu) * tanidik * uyum, tanidik, uyum)
    }

    fun yaz(): ByteArray {
        val b = ByteArrayOutputStream(); val c = DataOutputStream(b)
        fun dizi(a: FloatArray) { c.writeInt(a.size); for (x in a) c.writeFloat(x) }
        c.writeInt(SURUM); c.writeInt(aglar.size); aglar.forEach { dizi(it.w) }; c.writeInt(dogrular.size); for (d in dogrular) { dizi(d.w); dizi(d.orta); dizi(d.olcek) }
        fun bag(x: Baglam) { dizi(x.orta); dizi(x.yayilma); c.writeInt(x.n) }
        c.writeInt(baglamlar.size); for ((k, v) in baglamlar) { c.writeInt(k.first); c.writeInt(k.second); bag(v) }
        bag(genel); c.writeBoolean(olcekli); c.writeInt(acilar.size); acilar.forEach(c::writeInt); c.writeFloat(egim); c.writeFloat(kayma); c.writeInt(izler.size); izler.forEach(::dizi); dizi(izOrta); dizi(izOlcek); c.writeFloat(izSinir)
        c.writeInt(gormeden.size); for ((k, v) in gormeden) { c.writeLong(k); c.writeFloat(v) }
        sonuc.let { c.writeLong(it.z); c.writeBoolean(it.haftalik); c.writeInt(it.gun); for (q in listOf(it.gunOdak, it.gunDagilma, it.oturumOdak, it.oturumDagilma, it.nadir, it.aciOdak, it.aciDagilma)) { c.writeInt(q.dogru); c.writeInt(q.n) }; c.writeInt(it.aci); c.writeFloat(it.kayip); c.writeFloat(it.ezber) }
        c.writeInt(fotolar.size); for ((k, l) in fotolar) { c.writeInt(k.first); c.writeInt(k.second); c.writeInt(l.size); for (f in l) { c.writeLong(f.z); c.writeBoolean(f.dagilma); for (x in f.kare) c.writeFloat(x) } }
        c.writeBoolean(duyu != null); duyu?.yaz(c)
        c.writeBoolean(oturumlu); c.writeInt(bolumler.size); for ((k, v) in bolumler) { c.writeLong(k); c.writeInt(v) }; c.writeInt(kapali)
        return b.toByteArray()
    }

    companion object {
        /** 1: sınama bölümü eğitimi durdurmada ve ölçekte de kullanılıyordu, sonuçları iyimserdi. O modeller açılmaz, bellekten yeniden eğitilir. 2: hız kanalı ve doğrusal yargı, 3: fotoğraf kanalları, 4: zengin ölçüler, 5: oturum bilgisi, 6: kapalı bilgiler yoktu; okunur ve aynı kararı verir. */
        private const val SURUM = 7
        const val EN_COK_PAY = 0.75f
        private const val EN_AZ_GUN = 5

        internal fun izOlc(a: FloatArray, orta: FloatArray, olcek: FloatArray) = FloatArray(a.size) { ((a[it] - orta[it]) / olcek[it]).coerceIn(-6f, 6f) }

        fun oku(m: ByteArray): AgModeli? = try {
            val c = DataInputStream(ByteArrayInputStream(m)); fun say() = c.readInt().also { require(it in 0..m.size / 4) }
            fun dizi() = FloatArray(say()) { c.readFloat().also { x -> require(x.isFinite()) } }
            val surum = c.readInt(); if (surum !in 2..SURUM) null else {
                val a = List(say()) { dizi().let { w -> Ag(if (surum < 5) Ag.eskiden(w) ?: w else w) } }
                val dg = if (surum == 2) emptyList() else List(say()) { Dogrusal(dizi(), dizi(), dizi()) }
                fun bag() = Baglam(dizi(), dizi(), c.readInt())
                val o = HashMap<Pair<Int, Int>, Baglam>(); repeat(say()) { val k = c.readInt() to c.readInt(); o[k] = bag() }
                val g = bag(); val ol = c.readBoolean(); val ac = List(say()) { c.readInt() }.toSet(); val e = c.readFloat(); val k = c.readFloat(); val iz = Array(say()) { dizi() }; val io = dizi(); val ic = dizi(); val si = c.readFloat()
                val gm = HashMap<Long, Float>(); repeat(say()) { val i = c.readLong(); gm[i] = c.readFloat() }
                val sz = c.readLong(); val sh = c.readBoolean(); val sg = c.readInt(); val sa = List(7) { Sayi(c.readInt(), c.readInt()) }; val s = Sonuc(sz, sh, sa[0], sa[1], sg, sa[2], sa[3], sa[4], sa[5], sa[6], c.readInt(), c.readFloat(), c.readFloat())
                val ft = HashMap<Pair<Int, Int>, List<AgFoto>>(); if (surum >= 4) repeat(say()) { val q = c.readInt() to c.readInt(); ft[q] = List(say()) { AgFoto(c.readLong(), c.readBoolean(), FloatArray(Kare.ADET) { c.readFloat() }) } }
                val du = if (surum >= 5 && c.readBoolean()) AgDuyuHali.oku(c) else null
                val ot = surum >= 6 && c.readBoolean(); val bl = HashMap<Long, Int>(); if (surum >= 6) repeat(say()) { val i = c.readLong(); bl[i] = c.readInt().also { b -> require(b in 0 until AgEgitimi.BOLUM) } }; val kp = if (surum >= 7) c.readInt() else 0
                if (a.isEmpty() || a.size % AgEgitimi.BOLUM != 0 || a.any { it.w.size != Ag.BOY } || dg.any { it.w.size != Dogrusal.BOY + 1 || it.orta.size != Dogrusal.BOY || it.olcek.size != Dogrusal.BOY || it.olcek.any { o -> !(o > 0f) } } || iz.isEmpty() || (iz.toList() + listOf(io, ic)).any { it.size != 2 * Ag.H } || (o.values + g).any { it.orta.size != Ani.SUREKLI || it.yayilma.size != Ani.SUREKLI } || !e.isFinite() || !k.isFinite() || !(si > 0f)) null else AgModeli(a, dg, o, g, ol, ac, e, k, iz, io, ic, si, gm, s, ft, du, ot, bl, kp)
            }
        } catch (e: Exception) { null }
    }
}

/**
 * Derin ağın eğitimi.
 *
 * Günlük: eldeki ağdan başlar, küçük adımlarla ve eski ağırlıklarına bağlı kalarak yeni yanıtları ekler.
 * Haftalık: önce etiketsiz anlarla davranışın dilini öğrenir (kapatılan adımları tahmin eder), sonra bütün yanıtlarla sıfırdan. Boş zamanda
 * ilerleyen bir [OnAlistirma] varsa ilk bölüme ondan başlar.
 *
 * Dokuz ağ: her bölümü görmeyen üç ağ vardır, başlangıcı ve örnek sırası ayrıdır. Birlikte karar verirler, tek eğitimin şansı azalır.
 * Ezbere karşı: günler üç bölüme ayrılır, her ağ bir bölümü hiç görmez. O bölüm yalnız sınamadır. Ne zaman durulacağını, kalan
 * günlerin içinden ayrılan başka günler söyler. İleri eğitimde en az üç oturum varsa oturum da bölünmez. Ağın kendi tahmini hiçbir zaman etiket olmaz. Tek bir anın payı sınırlıdır.
 * Nadir belirtiye karşı: anlar türlerine kümelenir, seyrek tür kareköküyle orantılı daha sık gösterilir ve tür tür sınanır.
 * Kapı: aday, görmediği anlarda eldeki modelden kötüyse, bir türü unuttuysa ya da eski haftaları bozduysa kullanılmaz.
 */
object AgEgitimi {
    /** İleri eğitimin bir kaydı. */
    class Kayit(val isi: Int, val yer: Int, val akis: Akis, /** Yapıldığı an. */ val z: Long = 0L, /** Kaydın bilinen öteki günleri. O günlerin fotoğrafları bu kaydı sınarken sayılmaz. */ val gunler: Set<Long> = emptySet())

    enum class Neden { KABUL, AZ_ORNEK, AYIRAMADI, KOTU, NADIR, UNUTTU, DURDU }
    class Cevap(val model: AgModeli?, val neden: Neden, /** Reddedilse de adayın sonucu. */ val aday: AgModeli.Sonuc?) { /** Hesap süresi, yarıda kalan bölümleriyle birlikte, ms. */ var sure = 0L; internal set }

    /**
     * Haftalık eğitimin biten bölümleri. Uygulama yarıda kapanırsa eğitim kaldığı bölümden sürer ve kesintisiz eğitimle aynı
     * modeli verir: veri, eğitimin başladığı andaki veridir. O veriden bir an silindiyse ya da değiştiyse kayıt atılır.
     */
    class Ara(eski: ByteArray?, private val sakla: (ByteArray) -> Unit) {
        private var iz = 0L; internal var z = 0L; private set; internal var sure = 0L; private set
        private val adimlar = LinkedHashMap<String, FloatArray>(); private var bas = 0L
        /** Sürdürülecek bölüm var mı. */
        val dolu: Boolean get() = adimlar.isNotEmpty()

        init { if (eski != null) try { val c = DataInputStream(ByteArrayInputStream(eski))
            if (c.readInt() == ARA_SURUM && c.readInt() == Ag.BOY) { iz = c.readLong(); z = c.readLong(); sure = c.readLong()
                repeat(c.readInt()) { val ad = c.readUTF(); val n = c.readInt(); require(n in 0..Ag.BOY); adimlar[ad] = FloatArray(n) { c.readFloat().also { x -> require(x.isFinite()) } } } } } catch (e: Exception) { adimlar.clear() } }

        /** Dönüş: eğitimin kullanacağı anlar. Kayıt tutmuyorsa hepsi, tutuyorsa eğitim başlarken var olanlar. */
        internal fun basla(anilar: List<Ani>, kayitlar: List<Kayit>, simdi: Long, fotolar: Map<Pair<Int, Int>, List<AgFoto>> = emptyMap(), /** Başlangıç ağlarının izi, 0: yok. */ on: Long = 0L): List<Ani> { bas = System.nanoTime()
            if (dolu && simdi - z in 0..ARA_OMUR) {
                // O andan sonraki yanıtın ya da aralığın etiketlediği eski anlar eğitim başlarken etiketsizdi.
                val l = anilar.filter { it.z <= z }.map { if (it.etiket != Etiket.YOK && it.olay > z) it.etiketle(Etiket.YOK, 0L, false) else it }; if (veriIzi(l, kayitlar, fotolar, z, on) == iz) return l }
            adimlar.clear(); sure = 0; z = simdi; iz = veriIzi(anilar, kayitlar, fotolar, z, on); return anilar }

        /** Biten bölümler aynı zengin ölçekle mi eğitildi. Değilse baştan başlanır: ölçekleri ayrı ağlar bir modelde birleşmesin. */
        @Synchronized internal fun olcekBak(q: FloatArray) { if (adimlar["zengin"]?.contentEquals(q) == true) return; adimlar.clear(); tut("zengin", q) }

        internal val gecen: Long get() = sure + (System.nanoTime() - bas) / 1_000_000
        @Synchronized internal fun al(ad: String): FloatArray? = adimlar[ad]
        /** Tek başına yazılmaz, biten ilk bölümle birlikte saklanır. */
        @Synchronized internal fun tut(ad: String, v: FloatArray) { adimlar[ad] = v }
        @Synchronized internal fun koy(ad: String, v: FloatArray) { adimlar[ad] = v
            val b = ByteArrayOutputStream(); val c = DataOutputStream(b); c.writeInt(ARA_SURUM); c.writeInt(Ag.BOY); c.writeLong(iz); c.writeLong(z); c.writeLong(gecen); c.writeInt(adimlar.size)
            for ((k, w) in adimlar) { c.writeUTF(k); c.writeInt(w.size); for (x in w) c.writeFloat(x) }; sakla(b.toByteArray()) }
    }
    /** 2: oturumlar bölümlere dakika dakika dağılıyordu. 3: üç ağ vardı, duygu da giriyordu. */
    private const val ARA_SURUM = 4; private const val ARA_OMUR = 3 * 86_400_000L

    /** Bir anın ölçüleri hiç değişmez: künyesi yeter, on binlerce an baştan sona okunmaz. */
    private fun veriIzi(anilar: List<Ani>, kayitlar: List<Kayit>, fotolar: Map<Pair<Int, Int>, List<AgFoto>>, son: Long, on: Long): Long { var h = 1125899906842597L; fun k(x: Long) { h = (h xor x) * 1099511628211L; h = h xor (h ushr 29) }
        for (a in anilar) { k(a.z); k(a.olay); k(a.isi * 31L + a.yer); k(a.etiket.toLong()) }
        for (q in kayitlar) { k(q.z); k(q.isi * 31L + q.yer); k(q.akis.iz()) }
        for ((q, l) in fotolar.toList().sortedWith(compareBy({ it.first.first }, { it.first.second }))) for (f in l) if (f.z <= son) { k(q.first * 31L + q.second); k(f.z); k(if (f.dagilma) 1 else 0) }
        if (on != 0L) k(on)
        return h }

    /** Ağın girişine kaynak olan bir an. Giriş saklanmaz, gerektikçe kurulur: on binlerce anın girişi belleğe sığmaz. haric: fotoğrafı sayılmayan günler. */
    internal class Parca(val a: Ani, val isi: Int, val yer: Int, val haric: Set<Long>, /** Bittiği an; ileri ve serbest eğitimin akışında bilinmez, 0. */ val son: Long = 0L, /** İleri ve serbest eğitimde geldiği akış ve ilk satırı. */ val akis: Akis? = null, val bas: Int = 0) { @Volatile var foto: ByteArray? = null; /** Zengin kanallar, bilinmiyorsa null. */ var duyu: ByteArray? = null; val istek get() = AgDuyu.Istek(son, isi, yer) }

    /** Kişinin olağan hâli ve fotoğrafları: bir andan ağın girişini kurar. */
    internal class Kurucu(val baglamlar: Map<Pair<Int, Int>, Baglam>, val genel: Baglam, val fotolar: Map<Pair<Int, Int>, FotoKanali>, /** Girişe konmayan bilgiler. */ val kapali: Int = 0) {
        fun kapat(k: Int) = if (k == kapali) this else Kurucu(baglamlar, genel, fotolar, k)
        private val carpanlar = baglamlar.mapValues { it.value.carpan(genel) }; private val genelCarpan = genel.carpan(genel)
        /** olc: 0 yalnız ortanca, 1 ortanca ve ölçek. gormez: ağın görmediği bölüm; -1: yok, FOTOSUZ: açının fotoğrafı bilinmiyor. */
        fun x(p: Parca, olc: Int, gormez: Int): FloatArray { val k = p.isi to p.yer; val v = p.a.v; val x = Ani.giris(v, (baglamlar[k] ?: genel).orta, if (olc == 0) null else carpanlar[k] ?: genelCarpan)
            val f = if (gormez == FOTOSUZ || kapali and FOTOLAR != 0) null else fotolar[k]; if (f != null) FotoKanali.doldur(x, p.foto ?: f.olc(v, p.haric).also { p.foto = it }, gormez); if (kapali and ZENGINLER == 0) p.duyu?.let { AgDuyuHali.doldur(x, it) }; return x }
    }
    private const val FOTOSUZ = -2
    /** Ayrı ayrı sınanan bilgiler: fotoğraflar, zengin ölçüler, etiketçilerin tahminleri. */
    internal const val FOTOLAR = 1; internal const val ZENGINLER = 2; internal const val TAHMINLER = 4

    /** Aynı yanıttan ya da aynı eğitim bölümünden gelen parçalar. bolum: hangi ağın görmeyeceği. grup: birlikte saklanan anlar; yanıtta gün, ileri eğitimde beş dakikalık bölüm. oturum: ileri eğitimden ya da onunla aynı günden. */
    internal class Olay(val id: Long, val z: Long, val y: Float, var bolum: Int, val isi: Int, val yer: Int, val parcalar: List<Parca>, var guven: Float, val ozet: FloatArray, val grup: Long, val oturum: Boolean, /** Etiketçilerin tahmini etiketi. Yalnız öğretir: durma ölçüsüne, sınava ve kapıya girmez. */ val yumusak: Boolean = false, /** İleri eğitimin hangi oturumundan ([oturumNo]), yanıtta -1. */ val ileri: Long = -1L, /** Kullanıcının sonradan etiketlediği aralık: öğretir, anlarını kendisi seçtiği için en az örneğe, sınava ve kapıya sayılmaz. */ val aralik: Boolean = false, /** Söylenen sürenin içindeki öteki anlar ([Bellek.uzat]). Yalnız öğretir: olayın bölümünde kalır, onunla birlikte tek yanıtın payını alır, sınanmaz. */ val ekler: List<Parca> = emptyList(), /** İleri eğitimde oturumun günü, bilinmiyorsa -1. */ val gun: Long = -1L) {
        /** Dağılma örneği: bile bile gösterildi. Yalnız öğretir; sınava, kapıya, en az örneğe, bölmeye, ölçeğe ve durma ölçüsüne girmez. */ val gosteri get() = aralik && ileri >= 0
        /** Yapıldığı gün. */ val gunu: Long get() = if (ileri >= 0) gun else grup
        val ogreten: List<Parca> get() = if (ekler.isEmpty()) parcalar else parcalar + ekler
        /** Eklerin olayın payından aldığı bölüm. Gerisi yanıtın kendi anınındır. */
        val ekPayi: Float get() = min(EK_PAYI, ekler.size * EK_PAYI / 2)
        var tur = 0; var pay = 0f; /** Benzeri ne kadar az: 0 olağan, 1 tek başına. */ var yalniz = 0f;
        val hafta get() = Ani.haftasi(z)
        val kesin get() = !yumusak && y != 0.5f
    }

    const val BOLUM = 3
    /** Ağ sayısı: bölüm başına üç. */
    const val AG = 3 * BOLUM
    private const val GUN = 86_400_000L
    private const val EN_AZ_ODAK = 10; private const val EN_AZ_DAGILMA = 6
    private const val YIGIN = 32; private const val DEVIR = 1_216
    /** İç doğrulama yapılamadığında ve günlük güncellemede sabit devir. */
    private const val SABIT = 16; /** Küçük iç doğrulama kümesi gürültülüdür, tesadüfen erken durdurmasın. */ private const val EN_AZ_DEVIR = 12; private const val SABIT_INCE = 4
    /** Bir olayın kendi sınıfı içindeki en büyük payı. */
    private const val EN_COK_TEK = 0.06f
    private const val YUMUSAK = 0.06f
    /** Bundan çok olayda ikili karşılaştırmalar örnekle yapılır. */
    private const val COK = 1_200; private const val REFERANS = 600
    /** Tahmini etiket: bir yanıta göre payı, hepsinin toplamı (yanıtlarınki 2'dir), en çok sayısı ve anla etiketin arası, ms. */
    private const val YUMUSAK_PAY = 0.3f; private const val YUMUSAK_TOPLAM = 0.5f; private const val YUMUSAK_EN_COK = 400; private const val YUMUSAK_UZAK = 6_000L; private val BOS_OZET = FloatArray(0)
    /** Söylenen süre kabadır: ek anlar, yanıtın kendi anından az öğretir. */
    private const val EK_PAYI = 0.4f
    /** Bilerek yapılanın sınıfındaki payı en çok YARI / (YARI + doğal yanıt) olur, EN_AZ'ın altına inmez. */
    private const val GOSTERI_YARI = 20f; private const val GOSTERI_EN_AZ = 0.15f
    /** Bir bilgi, ancak iki sınıftan da bu kadar yanıt varken ve onsuz yanılma iç günlerde bu kadar azalırsa kapatılır. */
    private const val KAYNAK_ODAK = 30; private const val KAYNAK_DAGILMA = 20; private const val KAYNAK_FARK = 0.02
    /** Zengin ölçüsü aranan en çok yanıt. Etiketsiz anda ve ileri eğitimin parçalarında iki katı. */
    private const val EN_COK_DUYU = 1_000; /** Bir yanıtın ardışık parçaları arasındaki süre, ms ([Bellek.ekle]). */ private const val PARCA_ARASI = Akis.PENCERE / 2 * Akis.ADIM
    /** Eğitim adımları bu kadar olaya dek sabittir, sonra kareköküyle büyür. */
    private const val OLAGAN = 900; private const val EN_COK_KAT = 5f; internal const val ON_ADIM = 405
    /** Etiketsiz öğrenme için gereken en az an. */
    internal const val EN_AZ_ON = 40; internal const val ON_TOHUM = 17; private const val ON_TUR = 5; /** Alıştırılmış ağı sürdüren kısa ön eğitimin hızı, ilkine göre. */ private const val ON_EK = 0.5f
    /** Bir ağın bir eğitimine düşen sürenin en çoğu, ms. Yalnız büyüyen bölümü kısar. */
    private const val SURE = 900_000f
    /** Olağan hâl en çok bu kadar andan, durma ve ezber ölçüsü bu kadar olaydan çıkar. */
    private const val EN_COK_HAL = 1_500; private const val EN_COK_IC = 1_500; private const val EN_COK_DOGRU = 1_200
    /** Eğitimde eklenen titremenin en çoğu, bakışta 3 derece. Daha çoğu az yanıtlı kişide başarıyı düşürür. */
    private const val TITREME = 0.3f
    /** Eğitimde eklenen topluca kaymanın büyüklüğü. Bakışta ve başta 0,4 = 4 derece, vücutta 0,5. Tablet biraz kaydırılınca ya da başka oturulunca karar değişmesin. */
    private const val KAYMA = 0.4f; private const val KAYMA_VUCUT = 0.5f
    /** Doğrusal yargının ortak puandaki payı. */
    internal const val DOGRU_PAY = 0.5f; private const val DOGRU_KOPYA = 3; private const val DOGRU_YUMUSAK = 0.03f

    private fun kimlik(v: ShortArray): Long { var h = 1125899906842597L; for (i in v.indices step 7) h = h * 31 + v[i]; return h or Long.MIN_VALUE }

    private fun oturumNo(kayit: Int, sira: Int) = kayit * 1_000_000L + sira

    /**
     * İleri eğitimin her oturumu bütün hâlinde bir bölüme gider: aynı oturuşu, ışığı ve günü öğrenen ağ onunla sınanmasın. Sıra zamana
     * göredir, sonradan eklenen oturum öncekilerin bölümünü değiştirmez. Üçten az oturumda ya da bir bölümde iki sınıf birden
     * bulunmuyorsa olaylar [olaylar]'ın verdiği bölümde kalır. eski: ince ayarda eldeki ağların bölümleri; o ağlar hangi oturumu
     * görmediyse yine onunla sınanır. Dönüş: oturumlar bütün mü.
     */
    private fun oturumla(l: List<Olay>, kayitlar: List<Kayit>, eski: Map<Long, Int>?): Boolean {
        val ileri = l.filter { it.ileri >= 0 && !it.gosteri }; if (eski == null && ileri.distinctBy { it.ileri }.size < BOLUM) return false
        val b = HashMap<Long, Int>()
        for (g in kayitlar.flatMapIndexed { kn, k -> k.akis.oturumListesi.filter { !it.gosteri }.map { kn to it } }.groupBy { it.second.tam }.values)
            g.sortedWith(compareBy({ it.second.an }, { kayitlar[it.first].isi }, { kayitlar[it.first].yer }, { it.first }, { it.second.sira })).forEachIndexed { i, (kn, o) -> b[oturumNo(kn, o.sira)] = i % BOLUM }
        if (eski != null) for (o in ileri) eski[o.id]?.let { b[o.ileri] = it }
        else for (q in 0 until BOLUM) for (y in listOf(0f, 1f)) if (l.none { it.kesin && !it.aralik && it.y == y && (b[it.ileri] ?: it.bolum) == q }) return false
        for (o in ileri) o.bolum = eski?.get(o.id) ?: b.getValue(o.ileri); return true }

    internal fun bolumu(z: Long) = Math.floorMod(z / GUN, BOLUM.toLong()).toInt()

    internal fun olaylar(anilar: List<Ani>, kayitlar: List<Kayit>, simdi: Long): List<Olay> {
        val l = ArrayList<Olay>(); val ileriGun = kayitlar.map { it.z / GUN }.toSet()
        for (g in anilar.filter { it.etiket != Etiket.YOK }.groupBy { it.olay }.values) { val a = Bellek.yanitin(g); val (asil, ek) = g.partition { it.asil }
            // Dağılma yanıtı son ana aittir. Bir dakika önce daha çalışıyor olabilir, eski parçalar alınmaz.
            // Aralığın anları ise dakikalarca arayla ayrı ayrı kaydedilmiştir: hepsi alınır, saatleri kendilerinindir.
            // Yanıtın parçası varsa olay yanıttır, öteki anlar ona ektir: yanıtın sınavı değişmez.
            val aralik = asil.isEmpty(); val gunler = g.map { it.z / GUN }.toSet()
            val p = if (aralik) g.map { Parca(it, a.isi, a.yer, gunler, it.z) } else (if (a.etiket == Etiket.DAGILMA) asil.take(2) else asil).mapIndexed { i, q -> Parca(q, a.isi, a.yer, setOf(a.z / GUN), a.z - i * PARCA_ARASI) }
            // Çok eski yanıt azalır ama hiç silinmez.
            val esk = max(0.4f, exp(-(simdi - a.z).coerceAtLeast(0).toFloat() / GUN / 120f * 0.6931f))
            l.add(Olay(a.olay, a.z, Etiket.hedef(a.etiket), bolumu(a.z), a.isi, a.yer, p, esk * if (a.etiket == Etiket.KISMEN) 0.5f else 1f, a.ozet, a.z / GUN, a.z / GUN in ileriGun, aralik = aralik,
                ekler = if (aralik) emptyList() else ek.filter { it.z / GUN == a.z / GUN }.map { Parca(it, a.isi, a.yer, setOf(a.z / GUN), it.z) })) }
        for ((kn, k) in kayitlar.withIndex()) { val a = k.akis; val haric = k.gunler + k.z / GUN
            fun ekle(bas: List<Int>, y: Float, bolum: Int, guven: Float, grup: Int, o: Akis.Oturum) { if (bas.isEmpty()) return; val gun = if (o.an > 0) o.an / GUN else -1L; val v = bas.map { Ani.sikistir(a.pencere(it)) }; val p = v.mapIndexed { i, q -> Parca(Ani(0, 0, 0, 0, 0, false, q), k.isi, k.yer, if (o.gosteri) haric + gun else haric, akis = a, bas = bas[i]) }
                // Örnek, gününün yanıtlarıyla aynı bölümdedir: onları sınayan ağ örneği görmez.
                l.add(Olay(kimlik(v[0]), simdi, y, if (o.gosteri && o.an > 0) bolumu(o.an) else bolum, k.isi, k.yer, p, guven, p[p.size / 2].a.ozet, -1L - kn * 100_000L - grup, true, ileri = oturumNo(kn, o.sira), aralik = o.gosteri, gun = gun)) }
            // Çalışma bölümü ikişer dakikalık olaylar. Beş dakikalık bloklar bütün hâlinde aynı bölüme gider. Bir olay iki oturumdan parça taşımaz.
            for ((g, s) in a.baslar(60).filter { b -> a.asil(b) % 1500 + Akis.PENCERE <= 1500 && a.araliklar.none { it.dagilma && it.b < b + Akis.PENCERE && it.s > b } }.groupBy { a.asil(it) / 500 to a.oturum(it).sira }) { val b = g.first
                val e = s.any { a.aralik(it)?.let { r -> r.etiketli && r.ad == Ad.DAGILMA } == true }; ekle(s, if (e) 1f else 0f, b / 3 % BOLUM, if (e) 1f else 0.6f, b / 3, a.oturum(s[0])) }
            // Dağılma bölümünün her dakikası bir olay. Kullanıcı söylemediyse güveni düşüktür: arada işe bakılmış olabilir.
            for ((i, r) in a.araliklar.filter { it.dagilma && !it.etiketli }.withIndex()) { val n = if (r.sira >= 0) r.sira else i; val q = a.baslar(45, r.b, r.s); val e = a.araliklar.firstOrNull { it.etiketli && it.b < r.s && it.s > r.b }
                ekle(q, if (e != null && e.ad == Ad.ADSIZ) 0.5f else 1f, n % BOLUM, if (e != null && e.dagilma) 1f else 0.6f, 50_000 + n, a.oturum(r.b)) }
        }
        return l
    }

    /** Her sınıfın içindeki türler. Dönüş: tür başına olay. Sayılar iki sınıfta çakışmaz. */
    private fun turle(l: List<Olay>) {
        // Çok olayda yayılma ve en yakın benzer, eşit aralıklı bir örnekten çıkar.
        val r = Bellek.seyrek(l, if (l.size <= COK) l.size else REFERANS)
        val olcek = FloatArray(Ani.OZET) { k -> val s = r.map { it.ozet[k] }.sorted(); max(0.15f, (s[(s.size * 0.9f).toInt().coerceAtMost(s.size - 1)] - s[s.size / 10]) / 2.56f) }
        val en = FloatArray(l.size) { i -> var e = Float.MAX_VALUE; for (o in r) if (o !== l[i]) { var t = 0f; for (k in olcek.indices) { val q = ((l[i].ozet[k] - o.ozet[k]) / olcek[k]).coerceIn(-4f, 4f); t += q * q }; if (t < e) e = t }; sqrt(e) }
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

    /**
     * Zengin ölçüler: yanıtların ve etiketsiz anların kayıtlı pencereleri bulunur, kişinin olağanına göre kanala çevrilir. eski: ince ayarda
     * eldeki ağın ölçeği. on: başlangıç ağlarının ölçeği, yeni ölçek kurulacaksa onun yerine geçer. İki sınıftan da yeterli yanıt yoksa kanallar
     * kapalı kalır. genis: bir iş ve açının ileri ve serbest eğitim kayıtları; bölümlerin el, kalem, nesne ve kırpma ölçüleri onlardan gelir.
     * Dönüş: modelin taşıyacağı ölçek.
     */
    private fun duyuKur(l: List<Olay>, bos: List<Parca>, eski: AgDuyuHali?, on: AgDuyuHali?, kaynak: AgDuyu.Kaynak?, genis: ((Int, Int, Long) -> Sequence<OgrenciKaydi>)?, son: Long): AgDuyuHali? { if (kaynak == null) return eski
        val y = Bellek.seyrek(l.filter { o -> o.parcalar.any { it.son > 0L } }, EN_COK_DUYU); val u = Bellek.seyrek(bos, 2 * EN_COK_DUYU); val yp = y.flatMap { it.ogreten }
        val d = kaynak.al(yp.map { it.istek }, u.map { it.istek }, son)
        val ileri = l.filter { it.ileri >= 0 }; val adet = ileri.sumOf { it.parcalar.size }.coerceAtLeast(1); val yi = if (genis == null) emptyList() else Bellek.seyrek(ileri, min(ileri.size, max(1, (ileri.size * 2L * EN_COK_DUYU / adet).toInt()))); val di = HashMap<Parca, AgDuyu>()
        for ((k, g) in yi.groupBy { it.isi to it.yer }) { var kalan = g.flatMap { it.parcalar }
            for (r in genis!!(k.first, k.second, son)) { if (kalan.isEmpty()) break; val e = AkisEslesmesi(r); kalan = kalan.filter { p -> val z = e.bul(p.akis!!, p.bas); if (z != null) di[p] = z; z == null } } }
        fun duyusu(p: Parca) = di[p] ?: d[p.istek]
        val q = (y + yi).filter { o -> o.kesin && !o.gosteri && o.parcalar.any { duyusu(it) != null } }
        if (q.count { it.y == 0f } < EN_AZ_ODAK || q.count { it.y == 1f } < EN_AZ_DAGILMA) return eski
        val h = eski ?: on ?: AgDuyuHali.kur(((y + yi).filter { it.y != 1f }.flatMap { it.ogreten } + u).mapNotNull { p -> duyusu(p)?.let { p.istek to it } })
        for (p in yp + yi.flatMap { it.parcalar } + u) p.duyu = duyusu(p)?.let { h.kanallar(it, p.isi, p.yer) }
        return h }

    /**
     * Zengin ölçüsü bilinen ve bilinmeyen olaylarda iki sınıfın payı ayrı ayrı eşitlenir. Eski yanıtların ve eşi bulunmayan ileri
     * eğitimin zengin ölçüsü yoktur, sınıf oranları da başkadır: ağ davranışa değil, ölçünün var olup olmadığına bakmayı öğrenmesin.
     */
    private fun duyuDengele(l: List<Olay>) { val (olan, olmayan) = l.filter { it.kesin }.partition { o -> o.parcalar.any { it.duyu != null } }; if (olan.isEmpty() || olmayan.isEmpty()) return
        for (g in listOf(olan, olmayan)) { val t = FloatArray(2); for (o in g) t[o.y.toInt()] += o.pay; if (t.any { it <= 0f }) continue
            val h = (t[0] + t[1]) / 2; for (o in g) o.pay *= min(3f, h / t[o.y.toInt()]) } }

    /**
     * [b] bölümünü görmeyen ağın tahmini etiketli olayları: etiketsiz anlardan, etiketçilerin aynı ana etiket verdikleri. Etiketçiler yalnız o ağın
     * gördüğü yanıtlarla ayarlanır, o bölümün günleri hiç girmez. Payları düşüktür: biri bir yanıtın en çok YUMUSAK_PAY katı, hepsi birden
     * YUMUSAK_TOPLAM. Dağılma seyrektir, iki yanıtın payı burada da eşitlenir.
     */
    private fun yumusakKur(l: List<Olay>, bos: List<Parca>, b: Int, etiketle: (List<OyArsivi.Yanit>, Int) -> List<OyArsivi.Etiketi>): List<Olay> {
        val kesin = l.filter { it.kesin }; val y = kesin.filter { o -> o.bolum != b && o.parcalar.any { it.son > 0L } }.map { OyArsivi.Yanit(it.z, it.y == 1f) }; if (y.isEmpty()) return emptyList()
        val e = etiketle(y, b).filter { it.agirlik > 0f && it.p.isFinite() }.groupBy { it.oturum.isi to it.oturum.aci }.mapValues { (_, q) -> java.util.TreeMap<Long, OyArsivi.Etiketi>().also { m -> for (x in q) m[x.z] = x } }
        val s = bos.filter { bolumu(it.son) != b }.mapNotNull { p -> val m = e[p.isi to p.yer] ?: return@mapNotNull null; val z = p.son - Akis.PENCERE * Akis.ADIM
            listOfNotNull(m.floorEntry(z), m.ceilingEntry(z)).minByOrNull { abs(it.key - z) }?.takeIf { abs(it.key - z) <= YUMUSAK_UZAK }?.let { p to it.value } }
            .sortedByDescending { (_, q) -> q.agirlik * abs(q.p - 0.5f) }.take(YUMUSAK_EN_COK); if (s.isEmpty()) return emptyList()
        val w = s.map { it.second.agirlik.coerceIn(0f, 1f) }; val h = s.map { it.second.p.coerceIn(0.03f, 0.97f) }; var d1 = 0f; var d0 = 0f; for (i in s.indices) { d1 += w[i] * h[i]; d0 += w[i] * (1 - h[i]) }
        val toplam = min(YUMUSAK_TOPLAM, YUMUSAK_PAY * w.sum() * 2f / kesin.size); val en = max(EN_COK_TEK, 1.5f / s.size)
        return s.indices.map { i -> val p = s[i].first; val u = w[i] * h[i] / d1 / 2; val v = w[i] * (1 - h[i]) / d0 / 2
            Olay(p.son, p.son, u / (u + v), bolumu(p.son), p.isi, p.yer, listOf(p), w[i], BOS_OZET, p.son / GUN, false, true).also { it.pay = min(u + v, en) * toplam } } }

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

    /**
     * İleri eğitimin yönergeyle yapılan bölümleri ve dağılma örnekleri doğal davranış değildir. Doğal yanıt azken çok öğretirler, arttıkça
     * payları doğal yanıtlara geçer ama bitmez. Kullanıcının kendi adlandırdığı an yönergeden sayılmaz. Sınıfların toplamı değişmez.
     */
    private fun gosteriDengele(l: List<Olay>) { for (y in listOf(0f, 1f)) { val (g, d) = l.filter { it.kesin && it.y == y }.partition { it.ileri >= 0 && it.guven < 1f }
        val n = d.count { it.ileri < 0 }; val tg = g.sumOf { it.pay.toDouble() }.toFloat(); val td = d.sumOf { it.pay.toDouble() }.toFloat(); if (n == 0 || tg <= 0f || td <= 0f) continue
        val en = max(GOSTERI_EN_AZ, GOSTERI_YARI / (GOSTERI_YARI + n)); val t = tg + td; if (tg / t <= en) continue
        for (o in g) o.pay *= en * t / tg; for (o in d) o.pay *= (1 - en) * t / td } }

    /**
     * Loş ışıkta ve gözlükte noktalar daha çok titrer, duran göz geziyor görünür. Ağ yalnız eğitim günlerinin titremesine
     * alışmasın: bakışa ve başa rastgele miktarda titreme eklenir, hız da ondan hesaplanır.
     */
    private fun titret(c: FloatArray, r: java.util.Random) {
        val g = r.nextFloat() * TITREME
        var u = 0f; for (k in 0 until Ag.HIZLI) { val p = if (k == Akis.GX || k == Akis.GY) g else g * 0.4f; u += FotoKanali.kayma(k, p); for (i in 0 until Ag.T) c[k * Ag.T + i] += r.nextGaussian().toFloat() * p }
        fotoAzalt(c, u)
        Ani.hizla(c)
    }

    /** Kaydırılan ve titretilen an, fotoğraflara da o kadar az benzer. u: benzerliğin üssünden düşen pay. */
    private fun fotoAzalt(c: FloatArray, u: Float) { if (u > 0f) { val m = exp(-u); for (i in Ag.FOTO * Ag.T until Ag.ZENGIN * Ag.T) c[i] *= m } }

    /** Aynı an, biraz başka oturuş, ışık ve görünürlükle. */
    private fun oynat(x: FloatArray, c: FloatArray, r: java.util.Random) {
        val n = Ag.T; fun g(s: Float) = r.nextGaussian().toFloat() * s
        // Tablet dönmeden kaydırılınca ya da yükseltilince yüzün yeri, yakınlığı ve gövde topluca kayar. Karar bunlara dayanmasın.
        val u = g(KAYMA); val v = g(KAYMA); val yer = if (r.nextFloat() < 0.5f) 0.15f else 0.8f
        var fark = 0f
        for (k in 0 until Ag.K) { val o = k * n; val kay = when (k) { 0 -> u; 1 -> v; 2 -> u * 0.5f + g(KAYMA * 0.6f); 3 -> v * 0.5f + g(KAYMA * 0.6f); 8 -> g(0.05f); in 4..7 -> g(yer); in 4 until Ani.SUREKLI -> g(KAYMA_VUCUT); else -> 0f }; val olc = if (k < Ani.SUREKLI) 1f + g(0.08f) else 1f
            if (k < Ani.SUREKLI) fark += FotoKanali.kayma(k, kay)
            for (i in 0 until n) c[o + i] = x[o + i] * olc + kay }
        fotoAzalt(c, fark)
        if (r.nextFloat() < 0.5f) titret(c, r)
        // Vücut bazen kadraja girmez. Ağ yalnız ona yaslanmasın.
        if (r.nextFloat() < 0.15f) { for (k in Akis.BOYUN until Ani.SUREKLI) java.util.Arrays.fill(c, k * n, (k + 1) * n, 0f); java.util.Arrays.fill(c, (Ag.HIZ - 1) * n, Ag.HIZ * n, 0f) }
        // Zengin ölçü bazen hiç gelmez, bazen bir bölümü eksiktir. Ağ onlarsız da karar verebilsin.
        if ((Ag.ZENGIN * n until Ag.K * n).any { c[it] != 0f }) { if (r.nextFloat() < 0.25f) java.util.Arrays.fill(c, Ag.ZENGIN * n, Ag.K * n, 0f)
            else for (q in 1 until AgDuyu.OBEK.size) if (r.nextFloat() < 0.1f) java.util.Arrays.fill(c, (Ag.ZENGIN + AgDuyu.OBEK[q - 1]) * n, (Ag.ZENGIN + AgDuyu.OBEK[q]) * n, 0f) }
        // Kısa bir bölüm kapanır. Karar tek bir saniyeye dayanmasın.
        if (r.nextFloat() < 0.3f) { val b = r.nextInt(n - 6); for (k in 0 until Ag.FOTO) java.util.Arrays.fill(c, k * n + b, k * n + b + 3 + r.nextInt(4), 0f); for (k in Ag.FOTO until Ag.K) java.util.Arrays.fill(c, k * n + b, k * n + b + 6, 0f) }
    }

    /** Etiketsiz öğrenmenin bir ağı ilerleten işçisi: güncelleyicinin hâli ve ara alanlar. */
    internal class OnIsci { private val s = Ag.Alan(); private val g = FloatArray(Ag.BOY); private val gun = Guncelleyici(Ag.BOY, 2e-3f, 1e-2f); private val c = FloatArray(Ag.K * Ag.T); private val m = BooleanArray(Ag.OLCU * Ag.T)
        /** Bir yığın: kapatılan adımlar tahmin edilir. x: yığının i'nci girişi. */
        fun adim(ag: Ag, r: java.util.Random, hizCarpani: Float, x: (Int) -> FloatArray) {
            for (i in 0 until YIGIN) { val t = x(i); t.copyInto(c); m.fill(false)
                repeat(3) { val bas = r.nextInt(Ag.T - 8); val boy = 4 + r.nextInt(5); val k0 = r.nextInt(3); for (k in 0 until Ag.OLCU) if (k0 == 0 || (k < 9) == (k0 == 1)) for (j in bas until bas + boy) { c[k * Ag.T + j] = 0f; m[k * Ag.T + j] = true }
                    // Hız kapatılan ölçüyü ele vermesin.
                    if (k0 < 2) for (k in Ag.HIZ until Ag.FOTO) for (j in bas until min(Ag.T, bas + boy + 1)) c[k * Ag.T + j] = 0f
                    for (k in Ag.FOTO until Ag.K) for (j in bas until bas + boy) c[k * Ag.T + j] = 0f }
                ag.tamamla(c, t, m, g, s) }
            for (i in g.indices) g[i] /= YIGIN.toFloat()
            gun.adim(ag.w, g, hizCarpani) }
    }
    /** a'ncı adımın hız çarpanı: kosinüsle sıfıra iner. */
    internal fun onHiz(a: Int, adim: Int) = 0.5f + 0.5f * kotlin.math.cos(Math.PI.toFloat() * a / adim)
    /** Çok anda geçiş sayısı azalır, toplam adım kareköküyle ve sürenin elverdiğince büyür. hiz: yığın süresi, ms; 0: süre sınırı yok. */
    internal fun onAdim(n: Int, hiz: Float): Int = (ON_TUR * (n / YIGIN)).let { if (it <= ON_ADIM) it else (ON_ADIM * sqrt(it.toFloat() / ON_ADIM)).coerceAtMost(max(ON_ADIM.toFloat(), SURE / hiz)).toInt() }

    /** Etiketsiz öğrenme: bütün anlardan, davranışın nasıl sürdüğünü tahmin ederek. bas: sürdürülecek ağırlıklar, yoksa null. */
    private fun onEgit(p: List<Parca>, k: Kurucu, gormez: Int, hiz: Float, bas: FloatArray? = null, dur: () -> Boolean): Ag {
        val ag = if (bas == null) Ag.kur(ON_TOHUM) else Ag(bas.copyOf()); val n = p.size; if (n < EN_AZ_ON) return ag
        val r = java.util.Random(5); val isci = OnIsci(); val sira = p.indices.toMutableList(); var a = 0; val adim = onAdim(n, hiz); val kat = if (bas == null) 1f else ON_EK
        while (a < adim) { sira.shuffle(r); for (b in 0 until n / YIGIN) { if (a >= adim) break; if (dur()) return ag
            isci.adim(ag, r, kat * onHiz(a++, adim)) { k.x(p[sira[b * YIGIN + it]], 0, gormez) } } }
        return ag
    }

    /** Ağın ve doğrusal yargının ortak puanı. s.ozet yine ağın izidir. */
    internal fun puan(ag: Ag, d: Dogrusal?, x: FloatArray, s: Ag.Alan): Float { val p = ag.puan(x, s); return if (d == null) p else p + DOGRU_PAY * (d.puan(x) - p) }
    /** [b] bölümünü görmeyen ağların ortalaması ve o bölümün doğrusal yargısı. gorulen: her ağdan sonra, s.ozet o ağın izidir. */
    internal inline fun bolumPuani(aglar: List<Ag>, b: Int, d: Dogrusal?, x: FloatArray, s: Ag.Alan, gorulen: () -> Unit = {}): Float { var t = 0f; var n = 0; for (i in b until aglar.size step BOLUM) { t += aglar[i].puan(x, s); n++; gorulen() }
        val p = t / n; return if (d == null) p else p + DOGRU_PAY * (d.puan(x) - p) }
    private fun bolumOlayi(aglar: List<Ag>, b: Int, o: Olay, s: Ag.Alan, k: Kurucu, olc: Int, d: Dogrusal): Float { var t = 0f; for (p in o.parcalar) t += bolumPuani(aglar, b, d, k.x(p, olc, b), s); return t / o.parcalar.size }
    private fun olayPuani(ag: Ag, o: Olay, s: Ag.Alan, k: Kurucu, gormez: Int, olc: Int, d: Dogrusal? = null): Float { var t = 0f; for (p in o.parcalar) t += puan(ag, d, k.x(p, olc, gormez), s); return t / o.parcalar.size }

    /** Doğrusal yargının kopyaları için: aynı an, topluca biraz kaymış. */
    private fun kaydir(c: FloatArray, r: java.util.Random) {
        fun g(s: Float) = r.nextGaussian().toFloat() * s
        val u = g(KAYMA); val v = g(KAYMA)
        for (k in 0 until Ani.SUREKLI) {
            val kay = when (k) { 0 -> u; 1 -> v; 2 -> u * 0.5f + g(KAYMA * 0.6f); 3 -> v * 0.5f + g(KAYMA * 0.6f); in 4..7 -> g(0.6f); else -> g(0.4f) }
            for (i in 0 until Ag.T) c[k * Ag.T + i] += kay
        }
    }

    /** Doğrusal yargı, ağın gördüğü olaylardan ve aynı paylarla. Her an bir kendisi, üç kaydırılmış ve titretilmiş kopyasıyla girer. Sınıfların toplam payı eşittir. */
    private fun dogrusalKur(ogr: List<Olay>, k: Kurucu, olc: Int): Dogrusal {
        val q0 = ogr.filter { it.kesin }; val q = turdenSec(q0, EN_COK_DOGRU); val x = ArrayList<FloatArray>(); val y = ArrayList<Float>(); val a = ArrayList<Float>()
        val top = FloatArray(2); for (o in q) top[o.y.toInt()] += o.pay
        // Örnek alındıysa her tür, içinden kaç olay alınırsa alınsın payını korur.
        val kat = if (q.size == q0.size) emptyMap() else { val h = q0.groupBy { it.tur }.mapValues { (_, g) -> g.sumOf { it.pay.toDouble() }.toFloat() }; val v = q.groupBy { it.tur }.mapValues { (_, g) -> g.sumOf { it.pay.toDouble() }.toFloat() }; top.fill(0f); for (o in q0) top[o.y.toInt()] += o.pay; h.mapValues { (t, u) -> u / v[t]!! } }
        val r = java.util.Random(11)
        for (o in q) for (p in o.ogreten) { val v = k.x(p, olc, FOTOSUZ); for (t in listOf(v) + List(DOGRU_KOPYA) { v.copyOf().also { kaydir(it, r); titret(it, r) } }) { x.add(Dogrusal.ozellik(t)); y.add(o.y * (1 - 2 * DOGRU_YUMUSAK) + DOGRU_YUMUSAK); a.add(0.5f / (1 + DOGRU_KOPYA) * o.pay / top[o.y.toInt()] * (if (o.ekler.isEmpty()) 1f / o.parcalar.size else if (p in o.ekler) o.ekPayi / o.ekler.size else (1 - o.ekPayi) / o.parcalar.size) * (kat[o.tur] ?: 1f)) } }
        return Dogrusal.ozellikten(x, y.toFloatArray(), a.toFloatArray())
    }
    /** Kişinin olağan hâli, iş ve açı başına ve genel. ham: dağılma olmayan anlar. */
    internal fun olaganHal(ham: Map<Pair<Int, Int>, List<Ani>>): Pair<Map<Pair<Int, Int>, Baglam>, Baglam> {
        fun hal(q: List<Ani>, n: Int) = Ani.baglam(Bellek.seyrek(q, n).map { it.v }, q.size)
        val baglamlar = ham.filter { it.value.size >= 12 }.mapValues { hal(it.value, EN_COK_HAL) }
        // Genel yayılma, açıların yayılmalarının ortancasıdır. Açılar arasındaki fark oynaklık sayılmaz.
        return baglamlar to hal(ham.values.flatten(), 2 * EN_COK_HAL).let { g -> if (baglamlar.isEmpty()) g else Baglam(g.orta, FloatArray(Ani.SUREKLI) { k -> baglamlar.values.map { it.yayilma[k] }.sorted().let { it[it.size / 2] } }, g.n) }
    }
    /** En çok n olay: az olan tür tam girer, çok olandan eşit aralıklı örnek. */
    private fun turdenSec(l: List<Olay>, n: Int): List<Olay> { if (l.size <= n) return l
        val g = l.groupBy { if (it.kesin) it.tur else -1 }.values.sortedBy { it.size }; var kalan = n; val s = HashSet<Olay>(); for ((i, q) in g.withIndex()) { val u = Bellek.seyrek(q, max(1, kalan / (g.size - i))); s.addAll(u); kalan -= u.size }; return l.filter { it in s } }
    private fun kayip(l: Float, y: Float): Float { val q = l.coerceIn(-12f, 12f); return max(q, 0f) - q * y + ln(1f + exp(-abs(q))) }

    /** Sınıfı ve türü eşitlenmiş ortalama yanılma. Seyrek türde kötüleşen ağ burada da kötü görünür. */
    private fun dengeliKayip(l: List<Olay>, p: (Olay) -> Float): Float {
        var t = 0f; var n = 0
        for (s in listOf(l.filter { it.y == 0f }, l.filter { it.y == 1f })) { if (s.isEmpty()) continue; var a = 0f; var b = 0f
            for (g in s.groupBy { it.tur }.values) { val w = sqrt(g.size.toFloat()); b += w; a += w * g.sumOf { kayip(p(it), it.y).toDouble() }.toFloat() / g.size }; t += a / b; n++ }
        return if (n == 0) Float.NaN else t / n
    }

    /** Devirdeki yığın sayısının katı: az olayda bir. Süre sınırı yalnız artışı kısar. hiz: yığın süresi, ms; 0: ölçülmedi. */
    private fun devirKati(n: Int, hiz: Float): Int { val k = sqrt(n.toFloat() / OLAGAN).coerceIn(1f, EN_COK_KAT); return (if (hiz > 0f) min(k, SURE / (22 * (DEVIR / YIGIN) * hiz)) else k).roundToInt().coerceAtLeast(1) }

    /** Bir yığının bu tabletteki süresi, ms: önce ısınma, sonra ölçü. */
    private fun hizOlc(k: Kurucu, l: List<Olay>): Float { val ag = Ag.kur(1); val s = Ag.Alan(); val g = FloatArray(Ag.BOY); val r = java.util.Random(1); val kr = Random(1); val c = FloatArray(Ag.K * Ag.T); var en = Float.MAX_VALUE
        repeat(12) { val b = System.nanoTime(); repeat(YIGIN) { oynat(k.x(l[r.nextInt(l.size)].parcalar[0], 0, -1), c, r); ag.ogren(c, 0.5f, 1f / YIGIN, g, s, kr, 0.2f) }; if (it >= 4) en = min(en, (System.nanoTime() - b) / 1e6f) }
        return en }

    private class Egitilen(val ag: Ag, val devir: Int, /** İç doğrulamadaki en küçük yanılma. */ val icKayip: Float)
    private class Ic(val devir: Int, val icKayip: Float)

    /**
     * Bir ağ. ic: ne zaman duracağını söyleyen iç doğrulama; null ise sabit devir. Dış bölüm buraya hiç gelmez.
     * Ağırlıkların yürüyen ortalaması kullanılır: tek bir yığının savurduğu ağ değil, oturmuş hâli.
     */
    private fun agEgit(bas: Ag, ogr: List<Olay>, ic0: List<Olay>?, enCok: Int, ince: Boolean, tohum: Int, kr0: Kurucu, gormez: Int, olc: Int, hiz: Float, dur: () -> Boolean): Egitilen? {
        val ic = ic0?.let { turdenSec(it, EN_COK_IC) }; val devir = DEVIR / YIGIN * devirKati(ogr.count { !it.yumusak }, hiz)
        val ag = Ag(bas.w.copyOf()); if (!ince) Ag.basiKur(ag.w, tohum)
        val r = java.util.Random(tohum.toLong()); val kr = Random(tohum); val s = Ag.Alan(); val g = FloatArray(Ag.BOY); val c = FloatArray(Ag.K * Ag.T)
        val gun = Guncelleyici(Ag.BOY, if (ince) 4e-4f else 2e-3f, 3e-2f, if (ince) bas.w else null, 0.5f)
        val kum = FloatArray(ogr.size); var t = 0f; for ((i, o) in ogr.withIndex()) { t += o.pay; kum[i] = t }
        val yur = ag.w.copyOf(); val yurAg = Ag(yur); var enK = Float.MAX_VALUE; var bekle = 0; var son = 0; val top = (if (ince) enCok else 22) * devir; var a = 0
        for (d in 0 until enCok) {
            repeat(devir) {
                if (dur()) return null
                repeat(YIGIN) { var i = java.util.Arrays.binarySearch(kum, r.nextFloat() * t); if (i < 0) i = -i - 1; val o = ogr[min(i, ogr.size - 1)]
                    val p = if (o.ekler.isNotEmpty() && r.nextFloat() < o.ekPayi) o.ekler else o.parcalar
                    oynat(kr0.x(p[r.nextInt(p.size)], olc, gormez), c, r); ag.ogren(c, o.y * (1 - 2 * YUMUSAK) + YUMUSAK, 1f / YIGIN, g, s, kr, 0.2f) }
                val h = min(1f, (a + 1) / 60f) * (0.55f + 0.45f * kotlin.math.cos(Math.PI.toFloat() * min(1f, a.toFloat() / top))); a++
                gun.adim(ag.w, g, h); for (i in yur.indices) yur[i] += (ag.w[i] - yur[i]) * 0.03f
            }
            if (ic == null) { son = d + 1; continue }
            val k = dengeliKayip(ic) { olayPuani(yurAg, it, s, kr0, gormez, olc) }
            if (k < enK - 0.002f) { enK = k; bekle = 0; son = d + 1 } else if (++bekle >= 5) break
        }
        return Egitilen(yurAg, son, enK)
    }

    /**
     * Kaç devir eğitileceği, ogr'nin içinden ayrılan günlerde bulunur; sonra ağ aynı başlangıçtan ogr'nin tamamıyla o kadar devir
     * eğitilir, ayrılan günlerdeki seyrek an da boşa gitmez. Ayrılan günlerde yeterince dağılma yoksa null: sabit devir.
     */
    private fun devirBul(bas: Ag, ogr: List<Olay>, tohum: Int, kr: Kurucu, gormez: Int, olc: Int, hiz: Float, dur: () -> Boolean): Egitilen? {
        // Gruplar karışık ama her eğitimde aynı sıradadır.
        val g = ogr.filter { !it.yumusak && !it.gosteri }.map { it.grup }.distinct().sortedBy { (it * 2654435761L) xor (it shr 7) }; val secilen = g.filterIndexed { i, _ -> i % 4 == 0 }.toSet()
        val (ic, kalan) = ogr.partition { it.grup in secilen }; val icGun = ic.map { it.gunu }.toSet(); val dis = kalan.filter { !(it.gosteri && it.gun in icGun) }; val k = ic.filter { it.kesin }
        val yeter = k.count { it.y == 1f } >= 4 && k.count { it.y == 0f } >= 5 && k.filter { it.y == 1f }.distinctBy { it.grup }.size >= 2 && dis.count { it.y == 1f && !it.gosteri } >= 4
        return if (yeter) agEgit(bas, dis, k, 22, false, tohum, kr, gormez, olc, hiz, dur) else null
    }

    /** Görülmemiş anlarla puanı olasılığa çevirir. Az veride eğim bire, kayma sıfıra yakın kalır: ağ kendinden fazla emin konuşmaz. */
    private fun ayarla(l: List<Olay>, p: Map<Long, Float>): Pair<Float, Float> {
        val q = l.filter { it.kesin }; val nd = q.count { it.y > 0.5f }.coerceAtLeast(1); val no = (q.size - nd).coerceAtLeast(1)
        var a = 1f; var b = 0f; val n = min(nd, no).toFloat(); val xs = FloatArray(q.size) { p[q[it].id]!! }
        repeat(300) { var ga = 4f * (a - 1f) / n; var gb = 4f * b / n; var ha = 4f / n + 0.05f; var hb = 4f / n + 0.05f
            for (i in q.indices) { val o = q[i]; val x = xs[i]; val w = 0.5f / if (o.y > 0.5f) nd else no; val z = OdakModeli.sigmoid(a * x + b); ga += w * (z - (o.y * 0.94f + 0.03f)) * x; gb += w * (z - (o.y * 0.94f + 0.03f)); val h = w * z * (1 - z); ha += h * x * x; hb += h }
            a = (a - 0.5f * ga / ha).coerceIn(0.1f, 3f); b = (b - 0.5f * gb / hb).coerceIn(-1.5f, 1.5f) }
        return a to b
    }

    /**
     * onceki: kullanımdaki model. canli: onun sorulardan hemen önce söyledikleri, olay başına. Bunları görmeden söylemişti.
     * ilerle: 0-1. dur: true dönerse eğitim yarıda bırakılır, eldeki model kalır. ara: haftalık eğitimin biten bölümleri.
     * on: baştan eğitimin başlangıç ağları. Açıyı dışarıda bırakan sınamaya girmez: o açıyı görmüştür.
     */
    fun egit(anilar: List<Ani>, kayitlar: List<Kayit>, onceki: AgModeli?, haftalik: Boolean, simdi: Long, canli: Map<Long, Float> = emptyMap(), isParcacigi: Int = 1, ilerle: (Float) -> Unit = {}, ara: Ara? = null, /** İş ve açı başına, kullanıcının etiketlediği fotoğraflar. */ fotolar: Map<Pair<Int, Int>, List<AgFoto>> = emptyMap(), /** Anların zengin ölçüleri. */ zengin: AgDuyu.Kaynak? = null, /** Yalnız verilen yanıtlarla ayarlanmış etiketçilerin tahmini etiketleri. Ağların oyu bunlara girmemelidir: ağ kendi tahminini öğrenmesin. İkinci değer ağın görmediği bölüm: o günlerin ([bolumu]) fotoğrafları da etikete girmez. */ yumusak: ((List<OyArsivi.Yanit>, Int) -> List<OyArsivi.Etiketi>)? = null, on: OnAlistirma.Baslangic? = null, /** İş, açı ve son an: ileri ve serbest eğitimin saniyelik kayıtları. */ genis: ((Int, Int, Long) -> Sequence<OgrenciKaydi>)? = null, dur: () -> Boolean = { false }): Cevap {
        // Dosyadan okunan sıra ile bellekteki sıra aynı olsun: aynı veri hep aynı modeli verir.
        val a = ara ?: Ara(null) {}; val l = a.basla(anilar.sortedBy { it.z }, kayitlar, simdi, fotolar, on?.iz ?: 0L)
        val f = fotolar.mapValues { (_, q) -> AgFoto.sec(q.filter { it.z <= a.z }) }.filterValues { it.isNotEmpty() }
        // Durma isteği bir kez geldiyse geri alınmaz. Yoksa arada soğuyan tablette yarım kalan bölüm bitmiş sanılırdı.
        val durdu = java.util.concurrent.atomic.AtomicBoolean(false)
        return hesapla(l, kayitlar, f, onceki, haftalik, a.z, canli, isParcacigi, ilerle, a, zengin, yumusak, on, genis) { if (!durdu.get() && dur()) durdu.set(true); durdu.get() }.also { it.sure = a.gecen }
    }

    private fun hesapla(anilar: List<Ani>, kayitlar: List<Kayit>, fotolar: Map<Pair<Int, Int>, List<AgFoto>>, onceki: AgModeli?, haftalik: Boolean, simdi: Long, canli: Map<Long, Float>, isParcacigi: Int, ilerle: (Float) -> Unit, ara: Ara, zengin: AgDuyu.Kaynak?, yumusak: ((List<OyArsivi.Yanit>, Int) -> List<OyArsivi.Etiketi>)?, on: OnAlistirma.Baslangic?, genis: ((Int, Int, Long) -> Sequence<OgrenciKaydi>)?, dur: () -> Boolean): Cevap {
        /** Bölüm daha önce bittiyse sonucu kayıttan gelir. */
        fun adim(ad: String, f: () -> FloatArray?): FloatArray? = ara.al(ad) ?: f()?.also { if (!dur()) ara.koy(ad, it) }
        val ince = !haftalik && onceki != null && onceki.aglar.size % BOLUM == 0
        // Dakika dakika dağıtılmış ağın ince ayarı da öyle sınanır: ağların hepsi bütün oturumları görmüştür, yeni dağıtım ilk baştan eğitimde başlar.
        val l = olaylar(anilar, kayitlar, simdi); val oturumlu = (!ince || onceki!!.oturumlu) && oturumla(l, kayitlar, if (ince) onceki!!.bolumler else null); val kesin = l.filter { it.kesin }; val sinanan = kesin.filter { !it.aralik }
        if (sinanan.count { it.y == 0f } < EN_AZ_ODAK || sinanan.count { it.y == 1f } < EN_AZ_DAGILMA) return Cevap(null, Neden.AZ_ORNEK, null)
        for (b in 0 until BOLUM) for (y in listOf(0f, 1f)) if (sinanan.none { it.bolum == b && it.y == y }) return Cevap(null, Neden.AZ_ORNEK, null)
        // Kişinin olağan hâli, iş ve açı başına. Dağılma buna katılmaz.
        val ham = HashMap<Pair<Int, Int>, ArrayList<Ani>>()
        for (a in anilar) if (a.etiket != Etiket.DAGILMA) ham.getOrPut(a.isi to a.yer) { ArrayList() }.add(a)
        for (o in l) if (o.id < 0 && o.y == 0f) ham.getOrPut(o.isi to o.yer) { ArrayList() }.addAll(o.parcalar.map { it.a })
        val (baglamlar, genel) = olaganHal(ham)
        val kr0 = Kurucu(baglamlar, genel, fotolar.mapValues { FotoKanali(it.value) }.filterValues { !it.bos })
        val bosAnlar = anilar.filter { it.etiket == Etiket.YOK }.map { Parca(it, it.isi, it.yer, setOf(it.z / GUN), it.z) }
        val tahmini = List(BOLUM) { b -> if (yumusak == null) emptyList() else yumusakKur(l, bosAnlar, b, yumusak) }
        // Dağılma örneği, o gün sınanan bir olay hangi bölümdeyse o ağa gösterilmez: oturuş ve ışık aynıdır.
        val sinananGun = List(BOLUM) { b -> sinanan.filter { it.bolum == b }.map { it.gunu }.toSet() }
        fun gorur(o: Olay, b: Int) = o.bolum != b && !(o.gosteri && o.gun in sinananGun[b])
        /** b. ağın eğitim olayları: görmeyeceği bölüm dışındaki yanıtlar ve tahmini etiketler. */
        fun ogretim(b: Int, kapali: Int) = l.filter { gorur(it, b) } + if (kapali and TAHMINLER != 0) emptyList() else tahmini[b]
        val duyu = duyuKur(l, if (ince) tahmini.flatten().flatMap { it.parcalar }.distinct() else bosAnlar, if (ince) onceki!!.duyu else null, on?.duyu, zengin, genis, simdi); ara.olcekBak(duyu?.iz() ?: FloatArray(0))
        turle(kesin); paylastir(l); gosteriDengele(l); duyuDengele(l)

        // Bölümler günlere bağlıdır ve hiç değişmez. Dünkü ağın görmediği gün, bugün de görmediği gündür. Etiketsiz öğrenme de o günü görmez.
        val havuz = Executors.newFixedThreadPool(isParcacigi.coerceIn(1, AG)) { Thread(it, "ag").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }; var bitti = 0; var toplam = if (ince) onceki!!.aglar.size else BOLUM * 2 + AG
        fun <R> kos(n: List<Int>, f: (Int) -> R): List<R> = havuz.invokeAll(n.map { b -> Callable { f(b).also { synchronized(havuz) { ilerle((++bitti).toFloat() / (toplam + 1)) } } } }).map { it.get() }
        val bol = (0 until BOLUM).toList(); val s = Ag.Alan(); var olc = 0; var kapali = if (ince) onceki!!.kapali else 0; var aciGm: Map<Long, Float> = emptyMap(); var aciN = 0
        fun etiketsiz(sec: (Ani) -> Boolean) = bosAnlar.filter { sec(it.a) }
        // Bir yığının süresi, yalnız adım sayısı veriyle büyüyecekse ölçülür. Ara kayıtta durur: sürdürülen eğitim aynı sayıda adım atar.
        val hiz = if (devirKati(l.size, 0f) == 1 && (bosAnlar.size + l.sumOf { it.ogreten.size }) / YIGIN * 5 <= ON_ADIM) 0f else ara.al("hiz")?.firstOrNull() ?: hizOlc(kr0, l).also { if (!ince) ara.tut("hiz", floatArrayOf(it)) }
        val aglar = try {
            if (ince) { olc = if (onceki!!.olcekli) 1 else 0
                // Dünkü ağ bu günlerin hepsini zaten görmüştür, içlerinden dürüst bir durma ölçüsü çıkmaz. Sabit devir kullanılır.
                val kr = kr0.kapat(kapali); kos(onceki.aglar.indices.toList()) { i -> val b = i % BOLUM; agEgit(onceki.aglar[i], ogretim(b, kapali), null, SABIT_INCE, true, 101 + i, kr, b, olc, hiz, dur)?.ag }
            } else {
                // Zengin ölçeği tutmayan başlangıç kullanılmaz. Ölçeği olmayanın zengin ağırlıkları sıfırdır, her ölçekle sürer.
                val onAg = on?.takeIf { it.duyu == null || it.duyu === duyu }?.aglar
                val bas = kos(bol) { b -> Ag(adim("on$b") { val q = l.filter { gorur(it, b) }.flatMap { it.ogreten }; (if (onAg != null) onEgit(q, kr0, b, hiz, onAg[b], dur) else onEgit(etiketsiz { bolumu(it.z) != b } + q, kr0, b, hiz, null, dur)).w }!!) }
                fun icDogrula(o: Int, kapali: Int): List<Ic?> = kos(bol) { b -> adim("ic$o$kapali$b") { devirBul(bas[b], ogretim(b, kapali), 101 + b, kr0.kapat(kapali), b, o, hiz, dur)?.let { floatArrayOf(it.devir.toFloat(), it.icKayip) } ?: FloatArray(0) }!!.takeIf { it.size == 2 }?.let { Ic(it[0].toInt(), it[1]) } }
                /** a yerine b: üç iç doğrulamanın ortalamasında ve en az ikisinde açık kazanç var mı. */
                fun iyi(a: List<Ic?>, b: List<Ic?>, fark: Double): Boolean { val f = bol.map { a[it]!!.icKayip - (b[it]?.icKayip ?: Float.MAX_VALUE) }; return f.average() > fark && f.count { it > 0f } >= 2 }
                var ic = icDogrula(0, 0)
                // Ölçek denemesi: birden çok açı varken, yalnız iç doğrulamada açık kazanç varsa kullanılır. Sınama bölümü bu seçimi görmez.
                if (baglamlar.size >= 2 && ic.all { it != null }) { toplam += BOLUM; val q = icDogrula(1, 0); if (iyi(ic, q, 0.02)) { olc = 1; ic = q } }
                // Her bilgi sırayla çıkarılıp aynı iç günlerde yeniden denenir. Onsuz açıkça daha az yanılınıyorsa kapanır. Yanıt azken hepsi açıktır: küçük iç küme rastlantıyla karar verirdi.
                val dogal = sinanan.filter { it.ileri < 0 }
                if (ic.all { it != null } && dogal.count { it.y == 0f } >= KAYNAK_ODAK && dogal.count { it.y == 1f } >= KAYNAK_DAGILMA) {
                    val denenen = listOf(FOTOLAR to kr0.fotolar.isNotEmpty(), ZENGINLER to l.any { o -> o.parcalar.any { it.duyu != null } }, TAHMINLER to tahmini.any { it.isNotEmpty() }).filter { it.second }.map { it.first }; toplam += BOLUM * denenen.size
                    for (k in denenen) { if (dur()) break; val q = icDogrula(olc, kapali or k); if (iyi(ic, q, KAYNAK_FARK)) { kapali = kapali or k; ic = q } } }
                if (dur()) return Cevap(null, Neden.DURDU, null)
                val kr = kr0.kapat(kapali); val devir = bol.map { b -> ic[b]?.devir?.coerceAtLeast(EN_AZ_DEVIR) ?: SABIT }
                val a = kos((0 until AG).toList()) { i -> val b = i % BOLUM; adim("son$i") { agEgit(bas[b], ogretim(b, kapali), null, devir[b], false, 101 + i, kr, b, olc, hiz, dur)?.ag?.w }?.let(::Ag) }
                // Bir açıyı tümüyle dışarıda bırakan sınama: o açının yanıtı da etiketsiz anı da eğitime girmez, yalnız olağan hâli bilinir.
                val yerler = sinanan.groupBy { it.yer }.filter { (y, q) -> q.count { it.y == 0f } >= 8 && q.count { it.y == 1f } >= 5 && sinanan.count { it.yer != y && it.y == 0f } >= EN_AZ_ODAK && sinanan.count { it.yer != y && it.y == 1f } >= EN_AZ_DAGILMA }.entries.sortedByDescending { it.value.size }.take(3).map { it.key }
                if (yerler.size >= 2) { toplam += yerler.size
                    val r = kos(yerler) { y -> adim("aci$y") { val q = l.filter { it.yer != y }; val g = onEgit(etiketsiz { it.yer != y } + q.flatMap { it.ogreten }, kr, -1, hiz, null, dur); agEgit(g, q, null, devir.sorted()[1], false, 301, kr, -1, olc, hiz, dur)?.ag?.w }?.let { Ag(it) to dogrusalKur(l.filter { o -> o.yer != y }, kr, olc) } }
                    // Yarıda kesilen açı sınaması atlanmaz: atlansaydı model, yeni açıdaki payını bir hafta boyunca ölçüsüz alırdı.
                    if (r.any { it == null }) return Cevap(null, Neden.DURDU, null)
                    aciN = yerler.size; aciGm = yerler.indices.flatMap { i -> kesin.filter { it.yer == yerler[i] }.map { it.id to olayPuani(r[i]!!.first, it, s, kr, FOTOSUZ, olc, r[i]!!.second) } }.toMap() }
                a
            }.map { it ?: return Cevap(null, Neden.DURDU, null) }
        } finally { havuz.shutdownNow() }
        val kr = kr0.kapat(kapali)
        // Doğrusal yargı da kendi bölümünü görmez. Saniyenin altında sürer, ara kayda girmez.
        val dogrular = bol.map { b -> dogrusalKur(l.filter { gorur(it, b) }, kr, olc) }
        val gm = kesin.associate { it.id to bolumOlayi(aglar, it.bolum, it, s, kr, olc, dogrular[it.bolum]) }
        // Sınanan bölümün ölçeği öteki bölümlerden çıkar. Kullanılacak ölçek hepsinden.
        // Bile bile dağılma kolaydır: ölçeğe katılsa canlı karar fazla emin konuşurdu.
        val olcen = kesin.filter { !it.gosteri }; val olcekler = List(BOLUM) { b -> ayarla(olcen.filter { it.bolum != b }, gm) }; val (egim, kayma) = ayarla(olcen, gm)
        val son = kesin.associate { o -> val (a, k) = olcekler[o.bolum]; o.id to (a * gm[o.id]!! + k).coerceIn(-4f, 4f) }
        fun dogru(q: List<Olay>) = AgModeli.Sayi(q.count { (son[it.id]!! > 0) == (it.y > 0.5f) }, q.size)
        val iyi = sinanan.filter { it.y == 0f }; val kotu = sinanan.filter { it.y == 1f }
        val nadir = listOf(iyi, kotu).flatMap { g -> g.groupBy { it.tur }.values.filter { it.size in 3..max(3, g.size / 6) } }.map { dogru(it) }.minByOrNull { it.dogru.toFloat() / it.n } ?: AgModeli.Sayi(0, 0)
        val dis = dengeliKayip(sinanan) { gm[it.id]!! }; val ic = (0 until BOLUM).map { b -> dengeliKayip(turdenSec(olcen.filter { it.bolum != b }, EN_COK_IC)) { bolumOlayi(aglar, b, it, s, kr, olc, dogrular[b]) } }.average().toFloat()
        val (oturum, gunler) = sinanan.partition { it.oturum }; fun y(q: List<Olay>, v: Float) = q.filter { it.y == v }
        // Dışarıda kalan açının ölçeği de öteki açılardan çıkar.
        val aciOlcek = aciGm.keys.let { k -> kesin.filter { it.id in k }.map { it.yer }.distinct() }.associateWith { y -> ayarla(olcen.filter { it.yer != y }, gm) }
        fun aciDogru(v: Float) = sinanan.filter { it.id in aciGm && it.y == v }.let { q -> AgModeli.Sayi(q.count { val (a, k) = aciOlcek[it.yer]!!; (a * aciGm[it.id]!! + k > 0) == (v > 0.5f) }, q.size) }
        val eskiAci = if (ince) onceki!!.sonuc else null; val bos = AgModeli.Sayi(0, 0)
        val aciO = eskiAci?.aciOdak ?: if (aciN > 0) aciDogru(0f) else bos; val aciD = eskiAci?.aciDagilma ?: if (aciN > 0) aciDogru(1f) else bos
        val sonuc = AgModeli.Sonuc(simdi, haftalik, dogru(y(gunler, 0f)), dogru(y(gunler, 1f)), gunler.map { it.grup }.distinct().size, dogru(y(oturum, 0f)), dogru(y(oturum, 1f)), nadir, aciO, aciD, eskiAci?.aci ?: aciN, dengeliKayip(sinanan) { son[it.id]!! }, (dis - ic).coerceAtLeast(0f))

        // ---- Kapı ----
        val oy = sonuc.odak.yuzde; val dy = sonuc.dagilma.yuzde
        if (oy + dy < 124 || sonuc.kayip > 0.67f || min(oy, dy) < 40) return Cevap(null, Neden.AYIRAMADI, sonuc)
        if (onceki != null) {
            val eski = HashMap<Long, Float>(onceki.gormeden); for ((k, v) in canli) if (!v.isNaN()) eski.putIfAbsent(k, v)
            // Eski ağ bir oturumu yarısını öğrenip yarısıyla sınandıysa sonucu iyimserdir, oturumu hiç görmemiş adayla karşılaştırılmaz; tersi
            // de öyle. O olaylar çıkar, yanıtlar kalır.
            val o = sinanan.filter { it.id in eski && (it.ileri < 0 || onceki.oturumlu == oturumlu) }
            if (o.count { it.y == 0f } >= 5 && o.count { it.y == 1f } >= 3) {
                val f = o.map { q -> (kayip(son[q.id]!!, q.y) - kayip(eski[q.id]!!, q.y)) }; val sayi = o.groupingBy { it.y }.eachCount(); val agir = o.map { q -> 0.5f / sayi[q.y]!! }
                val m = f.indices.sumOf { (f[it] * agir[it]).toDouble() }.toFloat(); val sapma = sqrt(f.indices.sumOf { val d = (f[it] - m) * agir[it]; (d * d).toDouble() }.toFloat())
                // Yeni aday daha çok gün görmüştür. Ancak daha kötü olduğuna dair kanıt varsa geri çevrilir.
                if (m > 0.02f + sapma) return Cevap(null, Neden.KOTU, sonuc)
                fun bilen(q: Olay, p: Map<Long, Float>) = (p[q.id]!! > 0) == (q.y > 0.5f)
                // Bir türde kaybedilen, kazanılandan rastlantıyla açıklanamayacak kadar çoksa tür unutulmuştur. Birçok tür birden
                // sınandığı için sınır yüksektir, yoksa iyi adayların yarısı boşuna geri çevrilir.
                for (g in o.groupBy { it.tur }.values + listOf(o.filter { it.yalniz > 0.4f && it.y == 1f }, o.filter { it.yalniz > 0.4f && it.y == 0f })) if (g.size >= 3) { val giden = g.count { bilen(it, eski) && !bilen(it, son) }; val gelen = g.count { !bilen(it, eski) && bilen(it, son) }; if (giden - gelen > 1.8f * sqrt((giden + gelen).toFloat()) || giden == g.size) return Cevap(null, Neden.NADIR, sonuc) }
                val bu = Ani.haftasi(simdi); val gecmis = o.filter { it.hafta < bu - 1 }
                if (gecmis.size >= 12 && gecmis.map { q -> kayip(son[q.id]!!, q.y) - kayip(eski[q.id]!!, q.y) }.average() > 0.08) return Cevap(null, Neden.UNUTTU, sonuc)
            }
        }
        // ---- Tanıdıklık ----
        val iz = ArrayList<Pair<Olay?, FloatArray>>()
        fun izi(x: FloatArray): FloatArray { aglar[0].puan(x, s); return s.ozet.copyOf() }
        for (o in kesin.shuffled(Random(9)).take(420)) iz.add(o to izi(kr.x(o.parcalar[o.parcalar.size / 2], olc, 0)))
        val io = FloatArray(2 * Ag.H) { k -> iz.map { it.second[k] }.average().toFloat() }; val ic2 = FloatArray(2 * Ag.H) { k -> sqrt(iz.map { (it.second[k] - io[k]) * (it.second[k] - io[k]) }.average().toFloat()).coerceAtLeast(0.03f) }
        val z = iz.map { AgModeli.izOlc(it.second, io, ic2) }
        // Başka bir günün anı en yakın ize ne kadar uzak: yüzde 90'ı bunun altında.
        val u = iz.indices.mapNotNull { i -> iz.indices.filter { iz[it].first!!.bolum != iz[i].first!!.bolum }.minOfOrNull { Ani.uzaklik2(z[i], z[it]) }?.let { sqrt(it) } }.sorted()
        val sinir = u[(u.size * 0.9f).toInt().coerceAtMost(u.size - 1)].coerceAtLeast(0.5f)
        ilerle(1f)
        return Cevap(AgModeli(aglar, dogrular, baglamlar, genel, olc == 1, olcen.groupBy { it.yer }.filter { (_, q) -> q.count { it.y == 0f } >= 5 && q.any { it.y == 1f } }.keys, egim, kayma, z.toTypedArray(), io, ic2, sinir, son, sonuc, fotolar, duyu, oturumlu, if (!oturumlu) emptyMap() else (if (ince) onceki!!.bolumler else emptyMap()) + kesin.filter { it.ileri >= 0 && !it.gosteri }.associate { it.id to it.bolum }, kapali), Neden.KABUL, sonuc)
    }
}

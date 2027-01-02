package com.tarikbulbul.cinar.cekirdek

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Yanıtın derin ağdaki değeri. Numaralar kayıtta saklanır. */
object Etiket { const val YOK = -1; const val ODAK = 0; const val KISMEN = 1; const val DAGILMA = 2
    fun hedef(e: Int) = when (e) { ODAK -> 0f; DAGILMA -> 1f; else -> 0.5f } }

/** Kişinin bir işte, bir kamera açısındaki olağan hâli: her ölçünün ortancası ve yayılması. n: kaç andan çıktığı. */
class Baglam(val orta: FloatArray, val yayilma: FloatArray, val n: Int) {
    /**
     * Ölçülerin bu açıda genele göre ne kadar büyük oynadığı. Az veride genele yaklaşır. Alt ve üst sınırı vardır: durgun bir
     * günün küçük oynaması büyütülmez, gerçek hareketlilik de düzlenmez.
     */
    fun carpan(genel: Baglam) = FloatArray(orta.size) { k -> val g = maxOf(genel.yayilma[k], EN_AZ); val y = (n * yayilma[k] + YAKLAS * g) / (n + YAKLAS); (y / g).coerceIn(0.6f, 1.7f) }
    private companion object { const val EN_AZ = 0.12f; const val YAKLAS = 40f }
}

/**
 * Yaşanmış 24 saniye, sayı olarak: 60 adım, adımda yirmi ölçü. Görüntü içermez.
 * olay: aynı yanıttan gelen parçaların ortak numarası, yanıtın z'sidir. Aynı numarayı taşıyan, z'si başka an yanıta ektir ([Bellek.uzat]); numarasında hiç
 * parça yoksa olay geçmişte etiketlenen aralıktır ([Bellek.aralikla]): onun numarası bir yanıtın ya da kendi anlarından birinin z'si olamaz. secili: modelin emin olamadığı için sorduğu an.
 */
class Ani private constructor(val z: Long, val isi: Int, val yer: Int, val etiket: Int, val olay: Long, val secili: Boolean, private val dizi: ShortArray?, private val dosya: ByteBuffer?, private val bas: Int) {
    constructor(z: Long, isi: Int, yer: Int, etiket: Int, olay: Long, secili: Boolean, v: ShortArray) : this(z, isi, yer, etiket, olay, secili, v, null, 0)
    /** Dosyadaki an: sayıları belleğe açılmaz, istendikçe okunur. On binlerce an böyle durur. */
    internal constructor(z: Long, isi: Int, yer: Int, etiket: Int, olay: Long, secili: Boolean, dosya: ByteBuffer, bas: Int) : this(z, isi, yer, etiket, olay, secili, null, dosya, bas)

    /** Ölçüler. Dosyadaki anda her çağrı yeni dizi açar, döngüden önce alınmalıdır. */
    val v: ShortArray get() = dizi ?: ShortArray(Ag.T * Ag.OLCU).also { d -> for (k in d.indices) d[k] = dosya!!.getShort(bas + 2 * k).let { if (VucutHesabi.eskiYok(k % Ag.OLCU, it)) BOS else it } }
    val hafta: Int get() = haftasi(z)
    /** Yanıtın kendi parçası. Ekte ve aralıkta değil. */
    val asil: Boolean get() = etiket != Etiket.YOK && z == olay
    /** Aynı an, başka etiketle. Ölçüler kopyalanmaz. */
    fun etiketle(etiket: Int, olay: Long = this.olay, secili: Boolean = this.secili) = Ani(z, isi, yer, etiket, olay, secili, dizi, dosya, bas)

    /** Benzerlik ölçmek için kısa özet: her ölçünün ortancası ve oynaklığı, dışarıda, telefon ve yüzsüz geçen pay. */
    val ozet: FloatArray by lazy {
        val f = FloatArray(OZET); val s = FloatArray(Ag.T); val v = v
        for (k in 0 until SUREKLI) { var n = 0; for (i in 0 until Ag.T) { val x = v[i * Ag.OLCU + k]; if (x != BOS) s[n++] = x / 1000f }
            if (n >= 5) { java.util.Arrays.sort(s, 0, n); f[k] = s[n / 2]; f[SUREKLI + k] = s[(n * 0.9f).toInt().coerceAtMost(n - 1)] - s[n / 10] } }
        for (k in 0..2) { var t = 0f; for (i in 0 until Ag.T) { val x = v[i * Ag.OLCU + SUREKLI + k]; if (x != BOS) t += x / 1000f }; f[2 * SUREKLI + k] = t / Ag.T * 2f }
        f
    }

    companion object {
        const val SUREKLI = Akis.DISARI
        const val OZET = SUREKLI * 2 + 3
        const val BOS = Short.MIN_VALUE
        private const val GUN = 86_400_000L
        private const val HIZ_CARPANI = 4f

        /** 1970'ten beri kaçıncı hafta, pazartesiden başlar. Yerel saat farkı haftayı en çok birkaç saat kaydırır. */
        fun haftasi(z: Long) = ((z / GUN + 3) / 7).toInt()

        /** Akışın 120 satırı 60 adıma iner. Göz kapağında ortalama değil en kapalı an kalır: kısa kapanma kaybolmasın. */
        fun sikistir(p: FloatArray): ShortArray {
            val c = ShortArray(Ag.T * Ag.OLCU)
            for (i in 0 until Ag.T) for (k in 0 until Ag.OLCU) {
                val a = p[2 * i * Ag.OLCU + k]; val b = p[(2 * i + 1) * Ag.OLCU + k]
                val x = if (a.isNaN()) b else if (b.isNaN()) a else if (k == Akis.KAPAK) max(a, b) else (a + b) / 2
                c[i * Ag.OLCU + k] = if (x.isNaN()) BOS else (x * 1000).roundToInt().coerceIn(-32_767, 32_767).toShort()
            }
            return c
        }

        /** Ağın girişi: kanal kanal, kişinin bu açıdaki olağan hâline göre. carpan: ölçek, yoksa null. */
        fun giris(v: ShortArray, orta: FloatArray, carpan: FloatArray? = null): FloatArray {
            val x = FloatArray(Ag.K * Ag.T)
            for (k in 0 until Ag.OLCU) {
                val o = k * Ag.T; val m = if (k < SUREKLI) orta[k] else 0f; val c = if (k < SUREKLI && carpan != null) carpan[k] else 1f; var son = 0f
                // Görünmeyen ölçü son bilinen değerini korur, hiç bilinmiyorsa olağan sayılır. Görünmediğini ayrı kanal söyler.
                for (i in 0 until Ag.T) { val q = v[i * Ag.OLCU + k]; if (q != BOS) son = ((q / 1000f - m) / c).coerceIn(-4f, 4f); x[o + i] = son }
            }
            for (i in 0 until Ag.T) { x[Ag.OLCU * Ag.T + i] = if (v[i * Ag.OLCU] == BOS) 0f else 1f; x[(Ag.OLCU + 1) * Ag.T + i] = if (v[i * Ag.OLCU + Akis.BOYUN] == BOS) 0f else 1f }
            hizla(x)
            return x
        }

        /** Hız kanallarını ölçülerin kendisinden doldurur. */
        fun hizla(x: FloatArray) { for (k in 0 until Ag.HIZLI) for (i in 1 until Ag.T) x[(Ag.HIZ + k) * Ag.T + i] = (abs(x[k * Ag.T + i] - x[k * Ag.T + i - 1]) * HIZ_CARPANI).coerceAtMost(4f) }

        /** Verilen parçaların olağan hâli. */
        fun baglam(l: List<ShortArray>, sayi: Int = l.size): Baglam { val o = FloatArray(SUREKLI); val y = FloatArray(SUREKLI); val s = ShortArray(l.size * (Ag.T / 10))
            for (k in 0 until SUREKLI) { var n = 0; for (v in l) for (i in 0 until Ag.T step 10) v[i * Ag.OLCU + k].let { if (it != BOS) s[n++] = it }
                if (n > 0) { java.util.Arrays.sort(s, 0, n); o[k] = s[n / 2] / 1000f; y[k] = (s[(n * 0.75f).toInt().coerceAtMost(n - 1)] - s[n / 4]) / 1349f } }
            return Baglam(o, y, sayi) }

        fun uzaklik2(a: FloatArray, b: FloatArray): Float { var t = 0f; for (i in a.indices) { val d = a[i] - b[i]; t += d * d }; return t }
    }
}

/**
 * Haftalar boyunca biriken bellek. Yeni gün eskinin yerine geçmez: eğitim her seferinde hepsinden karışık örnek alır,
 * böylece ağ bu haftayı öğrenirken geçen ayı unutmaz.
 *
 * Yer dolunca en eski değil, en çok yinelenen çıkar. Bir benzeri daha olmayan an, ne kadar seyrek görülürse görülsün kalır.
 */
class Bellek {
    val anilar = ArrayList<Ani>()
    /** Son yazmadan beri değişen haftalar. */
    val degisen = HashSet<Int>()

    fun ekle(a: Ani) { anilar.add(a); degisen.add(a.hafta) }
    /** Kullanıcının yanıtladığı an. p: son satırlar, akış düzeninde. Sondan başa, yarı yarıya örtüşen parçalara ayrılır. */
    fun ekle(z: Long, isi: Int, yer: Int, etiket: Int, secili: Boolean, satirlar: List<FloatArray>): Int {
        var s = satirlar.size; var n = 0
        while (s >= Akis.PENCERE && n < EN_COK_PARCA) { ekle(Ani(z, isi, yer, etiket, z, secili, Ani.sikistir(duz(satirlar, s - Akis.PENCERE)))); s -= Akis.PENCERE / 2; n++ }
        return n
    }

    /**
     * Yanıtın bütün parçalarının etiketi değişir, [Etiket.YOK]: parçalar çıkar. Ekler de değişir; silinen ve kısmene dönen yanıtta yeniden etiketsiz olur, silinmez.
     * Etiketi [eski] değilse dokunulmaz: yarıda kalan düzeltme yinelenebilir. Dönüş: değişen an sayısı.
     */
    fun duzelt(olay: Long, eski: Int, yeni: Int): Int { val l = anilar.filter { it.olay == olay && it.etiket == eski }; if (l.isEmpty() || eski == Etiket.YOK) return 0
        if (yeni == Etiket.YOK || yeni == Etiket.KISMEN) aralikBirak(olay, eski)
        if (yeni == Etiket.YOK) cikar(l.filter { it.asil }) else for (i in anilar.indices) { val a = anilar[i]; if (a.olay == olay && a.etiket == eski) { anilar[i] = a.etiketle(yeni); degisen.add(a.hafta) } }
        // İkisi de değişikliği boydan ve son andan anlar.
        sayim = null; tarama = null; return l.size }

    /**
     * "Ne zamandır böyleydin?": yanıtın söylenen süresi içindeki etiketsiz anlar yanıta eklenir. bas: sürenin, önceki yanıtın ve kopukluğun sınırı; anın bütünü ondan sonra
     * olmalı. Ek yeni yanıt değildir: sayılmaz, sınanmaz, yalnız öğretir. Yanıtın gününde kalır: sınama bölümü güne bağlıdır, ek başka bölümün ağına sızmasın.
     * Kısmende yapılmaz, yinelenirse bir şey değişmez. Dönüş: eklenen an sayısı.
     */
    fun uzat(z: Long, bas: Long, isi: Int, yer: Int): Int { val y = anilar.firstOrNull { it.asil && it.z == z && it.isi == isi && it.yer == yer && (it.etiket == Etiket.ODAK || it.etiket == Etiket.DAGILMA) } ?: return 0
        if (anilar.any { it.olay == z && it.etiket != Etiket.YOK && !it.asil }) return 0
        // Başka bir yanıt ya da aralık, çağıran bilmese de aşılmaz. Son dakika yanıtın kendi parçalarıdır.
        val b = maxOf(bas, (anilar.filter { it.etiket != Etiket.YOK && it.olay != z && it.z < z }.maxOfOrNull { it.z } ?: -1L) + 1, Math.floorDiv(z, GUN) * GUN)
        val l = seyrek(anilar.filter { it.etiket == Etiket.YOK && it.isi == isi && it.yer == yer && it.z - AN_BOYU >= b && it.z <= z - YANIT_BOYU }.sortedBy { it.z }, EN_COK_EK).toHashSet()
        if (l.isNotEmpty()) for (i in anilar.indices) { val a = anilar[i]; if (a in l) { anilar[i] = a.etiketle(y.etiket, z, y.secili); degisen.add(a.hafta) } }
        return l.size }

    /** Kullanıcı geçmiş bir aralığı etiketledi: o anlardan yalnız etiketsiz olanlar, hepsi tek bir seçilmiş olay olur. Dönüş: etiketlenen an sayısı. */
    fun aralikla(no: Long, isi: Int, yer: Int, anlar: Set<Long>, etiket: Int): Int { var n = 0
        for (i in anilar.indices) { val a = anilar[i]; if (a.etiket == Etiket.YOK && a.isi == isi && a.yer == yer && a.z in anlar) { anilar[i] = a.etiketle(etiket, no, true); degisen.add(a.hafta); n++ } }
        if (n > 0) { sayim = null; tarama = null }; return n }
    /** Aralık geri alındı: anları yeniden etiketsizdir, silinmez. */
    fun aralikBirak(no: Long, eski: Int): Int { var n = 0
        for (i in anilar.indices) { val a = anilar[i]; if (a.olay == no && a.z != no && a.etiket == eski) { anilar[i] = a.etiketle(Etiket.YOK, 0L, false); degisen.add(a.hafta); n++ } }
        if (n > 0) { sayim = null; tarama = null }; return n }

    /** Yanıtların numaraları, etiket etiket. Bellek değişmedikçe yeniden sayılmaz: ekran bunu sık sorar. */
    private class Sayim(val n: Int, val son: Ani?, val olaylar: List<Set<Long>>)
    private var sayim: Sayim? = null
    private fun say(): List<Set<Long>> = sayim?.takeIf { it.n == anilar.size && it.son === anilar.lastOrNull() }?.olaylar
        ?: List(3) { LinkedHashSet<Long>() }.also { l -> for (a in anilar) if (a.etiket != Etiket.YOK) l[a.etiket].add(a.olay); sayim = Sayim(anilar.size, anilar.lastOrNull(), l) }
    val olaySayisi: Int get() = say().sumOf { it.size }
    fun sayi(etiket: Int): Int = say()[etiket].size
    /** Yanıtların numaraları: verildikleri an. */
    val yanitlar: List<Long> get() = say().flatten()

    /** Sınırı aşan bölümden, bir benzeri zaten duranlar çıkar. Her etiketin payı ayrıdır: çok olan odak, az olan dağılmayı itemez. */
    fun bakim() = cikar(fazla(anilar))
    fun cikar(l: Collection<Ani>) { if (l.isEmpty()) return; for (a in l) degisen.add(a.hafta); anilar.removeAll(if (l is Set) l else l.toHashSet()) }

    /** Bu işin bu açısında kişinin olağan hâli. Az veri varsa null. */
    fun baglam(isi: Int, yer: Int): Baglam? = anilar.filter { it.isi == isi && it.yer == yer && it.etiket != Etiket.DAGILMA }.takeIf { it.size >= 12 }?.let { l -> Ani.baglam(seyrek(l, EN_COK_BAGLAM).map { it.v }, l.size) }

    private var tarama: Tarama? = null
    private class Tarama(val sayi: Int, val isi: Int, val yer: Int, val izler: List<FloatArray>, val olcek: FloatArray, val olagan: Float)

    /**
     * Etiketsiz tarama: bu davranış, kullanıcının bugüne dek yanıtladığı anlara ne kadar uzak. 1 olağan, 2 iki kat uzak.
     * Model eğitilmeden önce de çalışır ve hüküm vermez, yalnız neyin sorulmaya değer olduğunu söyler. Az yanıtta null.
     */
    fun yenilik(isi: Int, yer: Int, p: FloatArray): Float? {
        val n = anilar.size
        val t = tarama?.takeIf { it.isi == isi && it.yer == yer && n - it.sayi in 0..11 } ?: run {
            val h = anilar.filter { it.isi == isi && it.yer == yer }; val l = seyrek(h, EN_COK_BAGLAM); val e = temsil(seyrek(h.filter { it.etiket != Etiket.YOK }.groupBy { it.olay }.values.map(::yanitin), EN_COK_BAGLAM).map { it.ozet }, EN_COK_IZ)
            if (e.size < 6 || l.size < 20) return null
            val olcek = FloatArray(Ani.OZET) { k -> val s = l.map { it.ozet[k] }.sorted(); max(0.15f, (s[s.size * 9 / 10] - s[s.size / 10]) / 2.56f) }
            val u = e.indices.map { i -> e.indices.filter { it != i }.minOf { fark(e[i], e[it], olcek) } }.sorted()
            Tarama(n, isi, yer, e, olcek, u[u.size / 2].coerceAtLeast(0.01f)).also { tarama = it }
        }
        val o = Ani(0, isi, yer, Etiket.YOK, 0, false, Ani.sikistir(p)).ozet
        return t.izler.minOf { fark(it, o, t.olcek) } / t.olagan
    }
    private fun fark(a: FloatArray, b: FloatArray, olcek: FloatArray): Float { var t = 0f; for (k in a.indices) { val d = ((a[k] - b[k]) / olcek[k]).coerceIn(-4f, 4f); t += d * d }; return kotlin.math.sqrt(t) }

    fun kopya(): List<Ani> = ArrayList(anilar)
    fun sil(isi: Int?, yer: Int?) { val l = anilar.filter { (isi == null || it.isi == isi) && (yer == null || it.yer == yer) }; for (a in l) degisen.add(a.hafta); anilar.removeAll(l.toSet()) }

    fun yaz(hafta: Int): ByteArray? = yaz(anilar.filter { it.hafta == hafta })

    fun oku(m: ByteArray): Boolean = oku(ByteBuffer.wrap(m))
    /** m: dosyanın eşlenmiş hâli olabilir. Sayılar kopyalanmaz, m sonra değişmemelidir. */
    fun oku(m: ByteBuffer): Boolean = try {
        val b = m.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        if (b.getInt() != SURUM) false else {
            val n = b.getInt(); require(n >= 0 && b.remaining().toLong() == n.toLong() * KAYIT) // yarım ya da bozuk dosya
            val l = List(n) { val z = b.getLong(); val o = b.getLong(); val i = b.getInt(); val y = b.getInt(); val e = b.get().toInt(); val s = b.get().toInt() == 1; val p = b.position(); b.position(p + KAYIT - BASLIK); Ani(z, i, y, e, o, s, b, p) }
            anilar.addAll(l.filter { it.etiket in Etiket.YOK..Etiket.DAGILMA }); true
        }
    } catch (e: RuntimeException) { false }

    companion object {
        private const val SURUM = 1
        private const val BASLIK = 26; private const val KAYIT = BASLIK + Ag.T * Ag.OLCU * 2
        private const val EN_COK_PARCA = 4
        private const val GUN = 86_400_000L
        /** Bir anın ve bir yanıtın bütün parçalarının kapsadığı süre, ms. */
        private const val AN_BOYU = Akis.PENCERE * Akis.ADIM; private const val YANIT_BOYU = AN_BOYU + (EN_COK_PARCA - 1) * (Akis.PENCERE / 2) * Akis.ADIM
        /** Söylenen süreden en çok kaç an. */
        private const val EN_COK_EK = 6
        /** Olayı temsil eden an: yanıtın kendisi, aralıkta ilki. Ek anlar bellekte yanıttan önce durur. */
        internal fun yanitin(g: List<Ani>): Ani = g.firstOrNull { it.asil } ?: g[0]
        /** Etiketsiz, odak, kısmen, dağılma: en çok kaç an. Yanıtın sınırı yalnız güvenlik içindir. */
        private val SINIR = intArrayOf(20_000, 50_000, 50_000, 50_000)
        /** Olağan hâl ve yenilik ölçeği en çok bu kadar andan çıkar, çoğunda eşit aralıklısı alınır. */
        private const val EN_COK_BAGLAM = 1_500; private const val EN_COK_IZ = 750; private const val YAPRAK = 256

        /** Aynı haftanın anları, dosya biçiminde. Boşsa null. */
        fun yaz(l: List<Ani>): ByteArray? { if (l.isEmpty()) return null
            val b = ByteBuffer.allocate(8 + l.size * KAYIT).order(ByteOrder.LITTLE_ENDIAN).putInt(SURUM).putInt(l.size)
            for (a in l) { b.putLong(a.z).putLong(a.olay).putInt(a.isi).putInt(a.yer).put(a.etiket.toByte()).put(if (a.secili) 1 else 0); for (x in a.v) b.putShort(x) }
            return b.array() }

        /** Eşit aralıklı en çok n öğe. */
        fun <A> seyrek(l: List<A>, n: Int): List<A> = if (l.size <= n) l else List(n) { l[(it * l.size.toLong() / n).toInt()] }

        /** Birbirine en az benzeyen n iz. */
        internal fun temsil(l: List<FloatArray>, n: Int): List<FloatArray> { if (l.size <= n) return l
            val en = FloatArray(l.size) { Float.MAX_VALUE }; val c = ArrayList<FloatArray>(n); var i = 0
            while (c.size < n) { val q = l[i]; c.add(q); en[i] = -1f; var e = 0; for (j in l.indices) if (en[j] >= 0f) { val d = Ani.uzaklik2(l[j], q); if (d < en[j]) en[j] = d }; for (j in l.indices) if (en[j] > en[e]) e = j; i = e }
            return c }

        /**
         * Sınırı aşan bölümden çıkacak anlar: her adımda birbirine en yakın iki andan eskisi. Yakınlık, benzer anların toplandığı
         * küçük öbeklerin içinde aranır: herkesi herkesle karşılaştırmak on binlerce anda dakikalar sürerdi.
         */
        internal fun fazla(l: List<Ani>, sinirlar: IntArray = SINIR): Set<Ani> { val cikan = HashSet<Ani>()
            for (e in intArrayOf(Etiket.YOK, Etiket.ODAK, Etiket.KISMEN, Etiket.DAGILMA)) { val sinir = sinirlar[e + 1]
                val g = l.filter { it.etiket == e }.groupBy { if (e == Etiket.YOK) it.z else it.olay }.values.toList(); val n = g.size; if (n <= sinir) continue
                val f = g.map { yanitin(it).ozet }; val dizi = IntArray(n) { it }; val obek = IntArray(n); val sinirOb = ArrayList<IntArray>()
                fun bol(b: Int, s: Int) { if (s - b <= YAPRAK) { for (i in b until s) obek[dizi[i]] = sinirOb.size; sinirOb.add(intArrayOf(b, s)); return }
                    var en = 0; var ev = -1.0; for (k in 0 until Ani.OZET) { var t = 0.0; var t2 = 0.0; for (i in b until s) { val x = f[dizi[i]][k].toDouble(); t += x; t2 += x * x }; val v = t2 / (s - b) - (t / (s - b)) * (t / (s - b)); if (v > ev) { ev = v; en = k } }
                    val q = dizi.copyOfRange(b, s).sortedBy { f[it][en] }; for (i in q.indices) dizi[b + i] = q[i]
                    val o = (b + s) / 2; bol(b, o); bol(o, s) }
                bol(0, n)
                val dur = BooleanArray(n) { true }; val en = FloatArray(n); val kim = IntArray(n)
                val sira = java.util.PriorityQueue<Pair<Float, Int>>(n) { a, b -> a.first.compareTo(b.first).let { if (it != 0) it else a.second - b.second } }
                fun bul(i: Int) { en[i] = Float.MAX_VALUE; kim[i] = -1; val (b, s) = sinirOb[obek[i]]; for (q in b until s) { val j = dizi[q]; if (j != i && dur[j]) { val d = Ani.uzaklik2(f[i], f[j]); if (d < en[i]) { en[i] = d; kim[i] = j } } }; sira.add(en[i] to i) }
                for (i in 0 until n) bul(i)
                // Biraz fazla çıkarılır, her gün yeniden hesaplanmasın.
                var kalan = n - (sinir * 9L / 10).toInt()
                while (kalan > 0) { val (d, i) = sira.poll() ?: break; if (!dur[i] || d != en[i]) continue
                    val j = kim[i]; val s = if (j >= 0 && g[j][0].z < g[i][0].z) j else i
                    dur[s] = false; cikan.addAll(g[s]); kalan--; if (s != i) bul(i); val (b, u) = sinirOb[obek[s]]; for (q in b until u) { val k = dizi[q]; if (k != i && dur[k] && kim[k] == s) bul(k) } } }
            return cikan }

        /** Satır listesinden düz dizi: b'den başlayan bir pencere. */
        fun duz(l: List<FloatArray>, b: Int, n: Int = Akis.PENCERE) = FloatArray(n * Akis.KANAL).also { p -> for (i in 0 until min(n, l.size - b)) l[b + i].copyInto(p, i * Akis.KANAL) }
    }
}

/** Dosyanın sonuna konan sağlama. Bozulan dosya yanlış ağırlıkla çalışmak yerine hiç açılmaz. */
object Saglama {
    private const val IM = 0x43524331
    private fun crc(m: ByteArray, n: Int) = java.util.zip.CRC32().also { it.update(m, 0, n) }.value.toInt()
    fun koy(m: ByteArray): ByteArray = ByteBuffer.allocate(m.size + 8).order(ByteOrder.LITTLE_ENDIAN).put(m).putInt(crc(m, m.size)).putInt(IM).array()
    /** Sağlaması olmayan eski dosya olduğu gibi döner. Tutmuyorsa null. */
    fun al(m: ByteArray): ByteArray? { if (m.size < 8) return m; val b = ByteBuffer.wrap(m, m.size - 8, 8).order(ByteOrder.LITTLE_ENDIAN); val c = b.getInt()
        return if (b.getInt() != IM) m else if (c == crc(m, m.size - 8)) m.copyOf(m.size - 8) else null }
    /** Aynısı, eşlenmiş dosya için: içerik kopyalanmaz. */
    fun al(m: ByteBuffer): ByteBuffer? { val b = m.duplicate().order(ByteOrder.LITTLE_ENDIAN); b.clear(); val n = b.limit() - 8; if (n < 0 || b.getInt(n + 4) != IM) return b
        b.limit(n); val c = java.util.zip.CRC32().also { it.update(b) }.value.toInt(); b.position(0); val k = m.duplicate().order(ByteOrder.LITTLE_ENDIAN); return if (c == k.getInt(n)) b else null }
}

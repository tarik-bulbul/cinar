package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/** Kullanıcının onayladığı süre, akıştaki satırlarıyla [b, s). dagilma null: kısmen; ne odak ne dağılma örneğidir. */
class EtiketCapasi(val b: Int, val s: Int, val dagilma: Boolean?, val tur: Tur, val yonergeler: List<Int> = emptyList()) {
    /** YONERGE gösteridir, doğal davranıştan az sayılır. DENETIM: programın emin olduğu rastgele an. RASTGELE: bütün anlardan rastgele. */
    enum class Tur(val agirlik: Float) { YONERGE(0.4f), SECILI(1f), RASTGELE(1f), DENETIM(1f) }
    val dogal: Boolean get() = tur != Tur.YONERGE
}

/** p: dağılma olasılığı. agirlik: öğrencinin bu ana vereceği önem, 0-1. kaynaklar: konuşan etiketçiler, numaraları bit olarak, ve [YANIT], [BOLUM], [YONERGE], [HAVUZ]. */
class YumusakEtiket(val b: Int, val s: Int, val p: Float, val agirlik: Float, val kaynaklar: Int) {
    fun adlar(): List<String> = Etiketci.HEPSI.filter { kaynaklar shr it.no and 1 == 1 }.map { it.ad } +
        listOf(YANIT to "yanıt", BOLUM to "yanıtın bölümü", YONERGE to "yönerge", HAVUZ to "uç havuzu").filter { kaynaklar and it.first != 0 }.map { it.second }
    companion object { const val HAVUZ = 1 shl 27; const val YANIT = 1 shl 28; const val BOLUM = 1 shl 29; const val YONERGE = 1 shl 30 }
}

/** Etiketçinin iki sınıfta ne sıklıkta ne dediği: pay[etiketçi][sınıf][oy]. Oy: 0 odak, 1 dağılma, 2 çekimser. */
class EtiketciPaylari(private val pay: Array<Array<FloatArray>>) {
    /** Bir andaki bütün oyların kanıtı. odak, dagilma: o yönü destekleyen aile sayısı. acik: açık kanıt konuştu. */
    class Toplam(val kanit: Float, val odak: Int, val dagilma: Int, val acik: Boolean, val kaynaklar: Int)

    /** Konuştuğunda ne sıklıkta doğru, iki sınıfın ortalaması. */
    fun guven(j: Int) = (pay[j][0][0] / (pay[j][0][0] + pay[j][0][1]) + pay[j][1][1] / (pay[j][1][0] + pay[j][1][1])) / 2

    /** Oyun dağılma lehine log-oranı. Dediğinin tersine işaret eden etiketçi susar: oyu ters çevrilmez. */
    fun kanit(j: Int, oy: Float): Float {
        val v = sira(oy)
        val k = ln(pay[j][1][v] / pay[j][0][v])
        return when (v) { 0 -> min(k, 0f); 1 -> max(k, 0f); else -> k * CEKIMSER_PAY }
    }

    /** Aile içinde kanıt söner: aynı şeyi gören iki etiketçi iki ayrı tanık değildir. Hiçbir aile sınırdan çok söyleyemez. */
    fun topla(oylar: FloatArray): Toplam {
        var top = 0f; var o = 0; var d = 0; var acik = false; var kaynak = 0
        for (a in AILELER) {
            var t = 0f; var n = 0; var cekimser = 0f; var aileAcik = false
            for (e in a) {
                val v = oylar[e.no]
                if (v.isNaN()) continue
                val k = kanit(e.no, v)
                if (v == Etiketci.CEKIMSER) { cekimser += k; continue }
                if (k == 0f) continue
                t += k; n++; kaynak = kaynak or (1 shl e.no)
                if (e.acik && v > 0f) aileAcik = true
            }
            if (n > 0) t /= 1 + (n - 1) * BAGIM
            val sinir = if (aileAcik) ACIK_SINIR else AILE_SINIR
            t = (t + cekimser.coerceIn(-CEKIMSER_SINIR, CEKIMSER_SINIR)).coerceIn(-sinir, sinir)
            if (n > 0 && t > DESTEK) d++ else if (n > 0 && t < -DESTEK) o++
            acik = acik || aileAcik && t > DESTEK
            top += t
        }
        return Toplam(top, o, d, acik, kaynak)
    }

    companion object {
        /** Aynı ailedeki iki etiketçinin ortak bilgisi. 0: bağımsız, 1: birbirinin kopyası. */
        const val BAGIM = 0.6f
        /** Tek ailenin en çok söyleyebileceği: olasılıkla 0,86. Açık kanıt (telefon, oyalayan uygulama) 0,97. */
        const val AILE_SINIR = 1.8f; const val ACIK_SINIR = 3.5f
        /** Susmak zayıf bilgidir. */
        private const val CEKIMSER_PAY = 0.5f; private const val CEKIMSER_SINIR = 0.3f
        private const val DESTEK = 0.3f
        private val AILELER = Etiketci.HEPSI.groupBy { it.aile }.values.toList()
        fun sira(oy: Float) = if (oy == Etiketci.CEKIMSER) 2 else if (oy > 0f) 1 else 0

        /** Sayımlardan paylar. Başlangıç inancı [KAPPA] an kadar sayılır. */
        fun kur(sayim: Array<Array<FloatArray>>) = EtiketciPaylari(Array(Etiketci.ADET) { j ->
            val e = Etiketci.HEPSI[j]
            Array(2) { c ->
                val on = if (c == 1) e.onDagilma else e.onOdak
                val s = sayim[j][c]; val top = s.sum() + KAPPA
                FloatArray(3) { v -> (s[v] + KAPPA * (if (v < 2) on[v] else 1 - on[0] - on[1])) / top }
            }
        })
        const val KAPPA = 6f
        fun bosSayim() = Array(Etiketci.ADET) { Array(2) { FloatArray(3) } }
        /** Anın oylarını sayar. q: dağılma olasılığı. */
        fun say(sayim: Array<Array<FloatArray>>, oylar: FloatArray, q: Float, agirlik: Float) {
            for (j in oylar.indices) if (!oylar[j].isNaN()) { val v = sira(oylar[j]); sayim[j][1][v] += q * agirlik; sayim[j][0][v] += (1 - q) * agirlik }
        }
        fun topla(a: Array<Array<FloatArray>>, b: Array<Array<FloatArray>>, k: Float = 1f) = Array(a.size) { j -> Array(2) { c -> FloatArray(3) { a[j][c][it] + k * b[j][c][it] } } }
    }
}

/** İki durumlu zaman zinciri: odak ve dağılma dakikalarca sürer, komşu anlar birbirini destekler. */
class EtiketZinciri(anlar: List<EtiketAni>, private val oncelik: Float) {
    private val n = anlar.size
    /** Önceki andan geçen süre, saniye. Bağ yoksa sonsuz: bilgi geçmez. */
    private val dt = FloatArray(n) { if (it == 0 || !anlar[it].bagli) Float.POSITIVE_INFINITY else ((anlar[it].z - anlar[it - 1].z) / 1000f).coerceAtLeast(0.1f) }
    /** Dağılmanın ortalama süresi, saniye. Odağınki sıklıktan çıkar. */
    var sure = SURE; private set

    private fun kalan(i: Int) = if (dt[i].isInfinite()) 0f else exp(-dt[i] / (sure * (1 - oncelik)))

    /** e: dağılma lehine kanıt. Dönüş: önceki ve sonraki anlarla birlikte dağılma olasılığı. */
    fun yumusat(e: FloatArray, ogrenSure: Boolean = false): FloatArray {
        if (n == 0) return FloatArray(0)
        val ileri = FloatArray(n); val geri = FloatArray(n)
        for (i in 0 until n) {
            val once = if (i == 0) oncelik else oncelik + (ileri[i - 1] - oncelik) * kalan(i)
            ileri[i] = OdakModeli.sigmoid(OdakModeli.logit(once) + e[i])
        }
        // geri: sonraki anların log-oranı.
        for (i in n - 1 downTo 1) {
            val r = exp((geri[i] + e[i]).coerceIn(-14f, 14f)); val k = kalan(i)
            val dd = oncelik + (1 - oncelik) * k; val od = oncelik * (1 - k)
            geri[i - 1] = ln((dd * r + 1 - dd) / (od * r + 1 - od))
        }
        if (ogrenSure) sureOgren(e, ileri, geri)
        return FloatArray(n) { OdakModeli.sigmoid((OdakModeli.logit(ileri[it]) + geri[it]).coerceIn(-9f, 9f)) }
    }

    /** Beklenen dağılma süresi ve dağılmadan dönüş sayısından. Az geçişte başlangıca yakın kalır. */
    private fun sureOgren(e: FloatArray, ileri: FloatArray, geri: FloatArray) {
        var donus = 0f; var gecen = 0f
        for (i in 1 until n) {
            if (dt[i].isInfinite()) continue
            val k = kalan(i); val d = ileri[i - 1]; val r = exp((geri[i] + e[i]).coerceIn(-14f, 14f))
            val dd = oncelik + (1 - oncelik) * k; val od = oncelik * (1 - k)
            val toplam = d * (dd * r + 1 - dd) + (1 - d) * (od * r + 1 - od)
            donus += d * (1 - dd) / toplam
            gecen += d * (dd * r + 1 - dd) / toplam * dt[i]
        }
        sure = ((SURE * SURE_INANC + gecen) / (SURE_INANC + donus)).coerceIn(30f, 240f)
    }

    private companion object { const val SURE = 60f; const val SURE_INANC = 5f }
}

/** Davranışın değiştiği yerler ve yanıtın kendi bölümüne yayılması. */
object EtiketBolumu {
    /** Yanıttan uzaklaştıkça güven bu süreyle söner, saniye. Odak daha uzun sürer. */
    private const val ODAK_SURE = 150f; private const val DAGILMA_SURE = 60f
    /** Yanıtın bitişiğindeki ana verdiği kanıt. */
    private const val GUC = 2.5f
    private const val BENZEMEZ = 0.4f; private const val EN_AZ = 0.2f
    /** Değişim, olağan farkın bu kadar yayılma üstüdür. En az fark, durgun oturumda her kıpırtı değişim sayılmasın diyedir. */
    private const val ESIK = 2.5f; private const val EN_AZ_FARK = 0.2f

    /** Doğru: bu anda önceki andan başka bir davranış başlıyor. z: aynı ölçekteki izler. */
    fun degisimler(anlar: List<EtiketAni>, z: List<FloatArray>): BooleanArray {
        val n = anlar.size
        // Örtüşmeyen önceki ve sonraki anların farkı.
        val fark = FloatArray(n) { i ->
            if (i < 2 || i > n - 2 || !anlar[i].bagli || !anlar[i - 1].bagli || !anlar[i + 1].bagli) Float.NaN
            else (AnIzi.uzaklik(z[i - 2], z[i]) + AnIzi.uzaklik(z[i - 2], z[i + 1]) + AnIzi.uzaklik(z[i - 1], z[i + 1])) / 3
        }
        val l = fark.filter { !it.isNaN() }.sorted()
        if (l.size < 8) return BooleanArray(n)
        val orta = l[l.size / 2]; val sapma = l.map { abs(it - orta) }.sorted()[l.size / 2] * 1.48f
        val esik = orta + max(EN_AZ_FARK, ESIK * sapma)
        return BooleanArray(n) { i -> fark[i] > esik && !(i > 0 && fark[i - 1] > fark[i]) && !(i < n - 1 && fark[i + 1] >= fark[i]) }
    }

    /**
     * Yanıtın kanıtını aynı davranışın öteki anlarına taşır. Kopuklukta, yönergede ([EtiketAni.bagli]) ve davranış değişince durur.
     * Benzemeyen ana az taşır. Dönüş: anın dağılma lehine ek kanıtı.
     */
    fun yay(anlar: List<EtiketAni>, z: List<FloatArray>, degisim: BooleanArray, yanitlar: List<EtiketCapasi>): FloatArray {
        val ek = FloatArray(anlar.size)
        for (y in yanitlar) {
            val dagilma = y.dagilma ?: continue
            val ic = anlar.indices.filter { ortusur(anlar[it], y) }
            if (ic.isEmpty()) continue
            val merkez = ic[ic.size / 2]
            val sinir = benzerlikSiniri(z, merkez)
            fun git(adim: Int) {
                var i = (if (adim > 0) ic.last() else ic.first()) + adim
                while (i in anlar.indices) {
                    val gecis = if (adim > 0) i else i + 1
                    if (!anlar[gecis].bagli || degisim[gecis]) return
                    val sn = max(0L, if (adim > 0) anlar[i].z - anlar[ic.last()].z else anlar[ic.first()].z - anlar[i].z) / 1000f
                    val g = exp(-sn / (if (dagilma) DAGILMA_SURE else ODAK_SURE)) * if (AnIzi.uzaklik(z[i], z[merkez]) <= sinir) 1f else BENZEMEZ
                    if (g < EN_AZ) return
                    ek[i] += if (dagilma) GUC * g else -GUC * g
                    i += adim
                }
            }
            git(1); git(-1)
        }
        return ek
    }
    /** Anların yarısından yakın olan benzerdir. */
    private fun benzerlikSiniri(z: List<FloatArray>, i: Int): Float { val l = z.map { AnIzi.uzaklik(it, z[i]) }.sorted(); return l[l.size / 2] }
    /** Anın yarısından çoğu yanıtın içinde. */
    fun ortusur(a: EtiketAni, c: EtiketCapasi) = min(a.s, c.s) - max(a.b, c.b) > Akis.PENCERE / 2
}

/**
 * Etiketin gerçek isabeti: programın emin olduğu, rastgele seçilmiş anlara kullanıcının verdiği yanıtlar. Yanıt, tahminden sonra gelir.
 * Sınıflar ayrı sayılır, çünkü az olan sınıf daha sık denetlenir ([SerbestSorular.denetim] gibi).
 */
class EtiketDenetimi {
    /** dogru: 1, 0 ya da kısmen için yarım. */
    class Not(val z: Long, val dagilma: Boolean, val dogru: Float)
    class Isabet(val n: Int, val oran: Float, val alt: Float, val ust: Float)

    /** Değişince yeni liste konur: hesap arka planda okurken yanıt gelebilir. */
    @Volatile var notlar: List<Not> = emptyList(); internal set
    /** etiket: [Etiket] numarası. */
    @Synchronized fun ekle(z: Long, dagilma: Boolean, etiket: Int) {
        if (etiket == Etiket.YOK) return
        notlar = (notlar + Not(z, dagilma, dogru(dagilma, etiket))).takeLast(EN_COK)
    }

    private fun dogru(dagilma: Boolean, etiket: Int) = if (etiket == Etiket.KISMEN) 0.5f else if ((etiket == Etiket.DAGILMA) == dagilma) 1f else 0f
    @Synchronized fun duzelt(an: LongRange, eski: Int, yeni: Int): Boolean { val n = notlar.filter { it.z in an }.singleOrNull()?.takeIf { it.dogru == dogru(it.dagilma, eski) } ?: return false
        notlar = notlar.mapNotNull { if (it !== n) it else if (yeni == Etiket.YOK) null else Not(n.z, n.dagilma, dogru(n.dagilma, yeni)) }; return true }

    /** Programın bu sınıfı söylediği anlarda isabeti ve %80 aralığı (Wilson). Hiç yoksa null. */
    fun isabet(dagilma: Boolean): Isabet? {
        val l = notlar.filter { it.dagilma == dagilma }
        return if (l.isEmpty()) null else aralik(l.sumOf { it.dogru.toDouble() }.toFloat() / l.size, l.size)
    }
    /** Bütün emin anlardaki isabet. dagilmaPayi: emin anların kaçta kaçına dağılma dendiği. İki sınıf da denetlenmediyse null. */
    fun genel(dagilmaPayi: Float): Isabet? {
        val o = isabet(false) ?: return null; val d = isabet(true) ?: return null
        val oran = o.oran * (1 - dagilmaPayi) + d.oran * dagilmaPayi
        // Farklı ağırlıktaki iki aralık, karelerinin toplamıyla birleşir.
        fun birlesik(a: Float, b: Float) = sqrt(a * (1 - dagilmaPayi) * a * (1 - dagilmaPayi) + b * dagilmaPayi * b * dagilmaPayi)
        return Isabet(o.n + d.n, oran, oran - birlesik(o.oran - o.alt, d.oran - d.alt), oran + birlesik(o.ust - o.oran, d.ust - d.oran))
    }
    /** Eğitimde güvenilecek isabet: az denetimde orta bir inanca yakın. */
    fun guven(dagilma: Boolean): Float { val i = isabet(dagilma); return (ON_INANC * ON_SAYI + (i?.let { it.oran * it.n } ?: 0f)) / (ON_SAYI + (i?.n ?: 0)) }

    /**
     * Öğrenci bu etiketlerle eğitilebilir mi: iki sınıf da en az [EN_AZ] kez denetlendi, dağılma denen anların alt sınırı yarıdan ve
     * dağılmanın olağan sıklığından, odak denenlerinki [ODAK_ALT]'tan iyi.
     */
    fun yeter(oncelik: Float): Boolean {
        val o = isabet(false) ?: return false; val d = isabet(true) ?: return false
        return min(o.n, d.n) >= EN_AZ && d.alt > max(0.5f, oncelik) && o.alt > ODAK_ALT
    }

    /**
     * Yumuşak etiketin öğrencideki payı. Denetim yetince tam. Yetene dek az: etiketçilerin söyledikleri yanıtların yanında ipucu olur.
     * Denetlenen anların yarısından azı doğruysa hiç.
     */
    fun pay(oncelik: Float): Float = if (yeter(oncelik)) 1f else if (listOf(true, false).any { c -> isabet(c)?.let { it.n >= 3 && it.oran < 0.5f } == true }) 0f else ERKEN

    companion object {
        const val ERKEN = 0.5f
        const val EN_AZ = 5; const val ODAK_ALT = 0.6f; private const val EN_COK = 60
        private const val ON_INANC = 0.7f; private const val ON_SAYI = 4f; private const val Z = 1.28f
        fun aralik(p: Float, n: Int): Isabet {
            val k = 1 + Z * Z / n; val orta = (p + Z * Z / (2 * n)) / k; val y = Z / k * sqrt(p * (1 - p) / n + Z * Z / (4f * n * n))
            return Isabet(n, p, (orta - y).coerceAtLeast(0f), (orta + y).coerceAtMost(1f))
        }
    }
}

/**
 * Etiket modeli: az sayıdaki kullanıcı yanıtını ağ eğitmekte değil, etiketçilerin güvenini ayarlamakta kullanır.
 *
 * Her etiketçinin iki sınıfta ne sıklıkta ne dediği sayılır. Onaylı yönerge bölümleri ve yanıtlar sabit noktadır (çapa); etiketsiz anlar,
 * etiketçilerin kendi aralarındaki uyuşmayla bu sayıları inceltir (çapalı EM, Dawid ve Skene 1979). Dağılmanın sıklığı EM'le değil,
 * rastgele yanıtlardan bulunur: gösteride yarı yarıyadır, doğal davranışta değildir.
 *
 * Yumuşak etiket öğrenciyi, düşük payla derin ağı ve Seyir'i eğitir. Sınamaya, Karne'ye, Kurul'a ve haftalık sonuca girmez. Oturumlar arası saklanır.
 */
class EtiketModeli(/** Verildiyse dağılmanın sıklığı yanıtlardan değil buradan gelir. */ private val sabitOncelik: Float? = null) {
    /** Eski oturumların onaylı anı. */
    class Hafiza(val z: Long, val isi: Int, val aci: Int, val olay: Long, val dagilma: Boolean, val dogal: Boolean, val iz: FloatArray, val gomu: FloatArray?) {
        /** İleri eğitimin gösterisiyse eğitimin numarası ([IleriGosterisi.no]), yoksa null. */
        val ileri: Long? get() = if (dogal || olay >= 0) null else IleriGosterisi.olaydan(olay)
    }

    /** Eski oturumların onaylı anlarındaki oylar. */
    var sayim = EtiketciPaylari.bosSayim(); private set
    /** Onaylı anlar. Değişince yeni liste konur. */
    @Volatile var hafiza: List<Hafiza> = emptyList(); private set
    val denetim = EtiketDenetimi()
    /** Yönerge numarası başına onaylanan bölüm. */
    val yonergeSayisi = HashMap<Int, Int>()
    /** Rastgele anlara verilen yanıtlar: odak, dağılma. Dağılmanın olağan sıklığı yalnız bunlardan çıkar. */
    private val rastgele = IntArray(2)
    /** Doğal anlara verilen bütün yanıtlar. */
    var dogalYanit = 0; private set
    /** Yanıtlanan anda derin küme ve genel yargı doğru muydu: yalnız biri doğruysa sayılır, bir de toplam. */
    private val golge = IntArray(3)

    fun rastgeleYanit(dagilma: Boolean) { rastgele[if (dagilma) 1 else 0]++ }
    /** Rastgele sorunun yanıtı düzeltildi, yeni [Etiket.YOK]: silindi. */
    fun rastgeleDuzelt(eski: Int, yeni: Int) { fun yer(e: Int) = when (e) { Etiket.ODAK -> 0; Etiket.DAGILMA -> 1; else -> -1 }
        yer(eski).let { if (it >= 0 && rastgele[it] > 0) rastgele[it]-- }; yer(yeni).let { if (it >= 0) rastgele[it]++ } }

    /**
     * Kullanıcı z saatindeki yanıtını düzeltti ya da sildi. Onaylı anları ve denetim notu değişir; yeri tek değilse dokunulmaz. Etiketçilerin sayımından
     * tek bir yanıt çıkarılamaz, o kendiliğinden söner. Yinelenirse bir şey değişmez. Dönüş: değişen var mı.
     */
    @Synchronized fun duzelt(z: Long, isi: Int, aci: Int, eski: Int, yeni: Int): Boolean { var d = false; val an = z - YANIT_ONCE..z
        if (eski == Etiket.ODAK || eski == Etiket.DAGILMA) hafiza.filter { it.dogal && it.isi == isi && it.aci == aci && it.z in an && it.dagilma == (eski == Etiket.DAGILMA) }.map { it.olay }.distinct().singleOrNull()?.let { o ->
            d = true; hafiza = hafiza.mapNotNull { h -> if (h.olay != o || h.isi != isi || h.aci != aci) h else if (yeni != Etiket.ODAK && yeni != Etiket.DAGILMA) null else Hafiza(h.z, h.isi, h.aci, h.olay, yeni == Etiket.DAGILMA, h.dogal, h.iz, h.gomu) } }
        return denetim.duzelt(an, eski, yeni) || d }
    /** Dağılmanın olağan sıklığı. Yanıt yokken dörtte bir. */
    val oncelik: Float get() = sabitOncelik ?: ((rastgele[1] + 1f) / (rastgele[0] + rastgele[1] + 4f)).coerceIn(0.08f, 0.5f)

    /**
     * Derin kümeleme KAPALI başlar. En az [DERIN_YANIT] doğal yanıtta genel yargıyla karşılaştırılır; yalnız birinin bildiği anlarda
     * derin küme belirgin öndeyse açılır. Yapay veriyle ayarlanmaz.
     */
    val derinAcik: Boolean get() = golge[2] >= DERIN_YANIT && golge[0] - golge[1] >= max(3f, 1.3f * sqrt((golge[0] + golge[1]).toFloat()))
    /** Karşılaştırma başlasın mı. Ondan önce derin küme hiç hesaplanmaz. */
    val derinDenenir: Boolean get() = dogalYanit >= DERIN_DENE
    fun golgeYaz(derinDogru: Boolean, genelDogru: Boolean) { if (derinDogru && !genelDogru) golge[0]++ else if (!derinDogru && genelDogru) golge[1]++; golge[2]++ }

    /** Az yanıtta kümeler daha ayrışmamıştır: yönerge, yayma, öğretmen, görüntü komşuluğu ve genel kurallar konuşur. */
    enum class Kademe { KABA, KISISEL }
    fun kademe(oturumYaniti: Int = 0) = if (dogalYanit + oturumYaniti < KISISEL_YANIT) Kademe.KABA else Kademe.KISISEL

    /** Etiketçinin yanıtlardan öğrenilmiş güveni, 0-1. */
    fun guven(j: Int): Float = EtiketciPaylari.kur(sayim).guven(j)

    // ---- Öğrenme ----

    /** Oyları bilinen an. sabit: yanıtın, bölümün kanıtı. sayilir: etiketsizdir, EM'e girer. */
    class Girdi(val oylar: FloatArray, val sabit: Float, val sayilir: Boolean)
    class CapaOyu(val oylar: FloatArray, val dagilma: Boolean, val agirlik: Float)
    /** em: etiketsiz anlar da kullanıldı. Yanlışsa bekçi yalnız çapaya döndü. */
    class Sonuc(val p: FloatArray, val paylar: EtiketciPaylari, val em: Boolean, val sure: Float)

    fun ogren(girdiler: List<Girdi>, anlar: List<EtiketAni>, capalar: List<CapaOyu>): Sonuc {
        val capa = EtiketciPaylari.topla(EtiketciPaylari.bosSayim(), sayim)
        for (c in capalar) EtiketciPaylari.say(capa, c.oylar, if (c.dagilma) 1f else 0f, c.agirlik)
        val zincir = EtiketZinciri(anlar, oncelik)
        fun yargila(p: EtiketciPaylari, ogrenSure: Boolean = false) = zincir.yumusat(FloatArray(girdiler.size) { p.topla(girdiler[it].oylar).kanit * ORTUSME + girdiler[it].sabit }, ogrenSure)

        val yalin = EtiketciPaylari.kur(capa)
        var paylar = yalin
        var q = yargila(paylar)
        var oturdu = false
        if (girdiler.count { it.sayilir } >= EM_EN_AZ) for (tur in 0 until EM_TUR) {
            paylar = EtiketciPaylari.kur(EtiketciPaylari.topla(capa, etiketsizSayim(girdiler, q, capalar)))
            val y = yargila(paylar)
            val fark = q.indices.sumOf { abs(q[it] - y[it]).toDouble() } / q.size
            q = y
            if (fark < 0.002) { oturdu = true; break }
        }
        val em = oturdu && !dejenere(q, girdiler) && capaKaybi(paylar, capalar) <= capaKaybi(yalin, capalar) + CAPA_PAYI
        if (!em) paylar = yalin
        yargila(paylar, ogrenSure = true)
        return Sonuc(yargila(paylar), paylar, em, zincir.sure)
    }

    /** Etiketsiz anların beklenen sayımı. Her sınıfta çapanın ağırlığını aşamaz: etiketçiler birbirini onaylayıp yanıtı bastırmasın. */
    private fun etiketsizSayim(girdiler: List<Girdi>, q: FloatArray, capalar: List<CapaOyu>): Array<Array<FloatArray>> {
        val s = EtiketciPaylari.bosSayim(); val top = FloatArray(2)
        for ((i, g) in girdiler.withIndex()) if (g.sayilir) { EtiketciPaylari.say(s, g.oylar, q[i], ORTUSME); top[1] += q[i] * ORTUSME; top[0] += (1 - q[i]) * ORTUSME }
        for (c in 0..1) {
            val sinir = max(EtiketciPaylari.KAPPA, capalar.filter { it.dagilma == (c == 1) }.sumOf { it.agirlik.toDouble() }.toFloat())
            val k = if (top[c] <= sinir) 1f else sinir / top[c]
            for (e in s) for (v in 0..2) e[c][v] *= k
        }
        return s
    }

    /** Bekçi: hemen her ana aynı sınıfı veren ya da sıklığı çok şaşan sonuç kullanılmaz. */
    private fun dejenere(q: FloatArray, girdiler: List<Girdi>): Boolean {
        var t = 0.0; var n = 0
        for (i in q.indices) { if (!q[i].isFinite()) return true; if (girdiler[i].sayilir) { t += q[i]; n++ } }
        return n == 0 || t / n < oncelik * 0.2 || t / n > min(0.85f, oncelik * 2.5f)
    }
    /** Onaylı anlarda ortalama log-kayıp, sınıflar eşit. */
    private fun capaKaybi(p: EtiketciPaylari, capalar: List<CapaOyu>): Float {
        val t = FloatArray(2); val n = FloatArray(2)
        for (c in capalar) { val k = p.topla(c.oylar).kanit; val s = if (c.dagilma) 1 else 0; t[s] += c.agirlik * ln(1 + exp(if (c.dagilma) -k else k)); n[s] += c.agirlik }
        return (0..1).sumOf { if (n[it] > 0f) (t[it] / n[it]).toDouble() else 0.0 }.toFloat()
    }

    // ---- Oturumlar arası ----

    /**
     * Oturum bitti: onaylı anları ve oyları saklanır. Eski sayımlar biraz söner, etiketçinin güveni bugüne uysun. gunluk: olağan ölçümün
     * parçası; az yanıtlıdır, eskiyi de yanıtı kadar söndürür.
     */
    @Synchronized fun oturumEkle(capalar: List<CapaOyu>, anlar: List<Hafiza>, yanitlar: List<EtiketCapasi>, gunluk: Boolean = false) {
        val y = EtiketciPaylari.bosSayim()
        for (c in capalar) EtiketciPaylari.say(y, c.oylar, if (c.dagilma) 1f else 0f, c.agirlik)
        sayim = EtiketciPaylari.topla(y, sayim, if (gunluk) ESKIME.pow(min(1f, yanitlar.size / ESKITEN)) else ESKIME)
        hafizaEkle(anlar)
        for (c in yanitlar) if (c.dagilma != null) {
            for (k in c.yonergeler) yonergeSayisi.merge(k, 1, Int::plus)
            if (c.dogal) dogalYanit++
        }
    }

    /** Onaylı anlar. Taşınca en kalabalık öbeğin en eskisi çıkar, önce gösteriler. İleri eğitimin gösterilerinin payı ayrıdır, yanıtların anlarını çıkarmazlar. */
    @Synchronized fun hafizaEkle(anlar: List<Hafiza>) {
        val (ileri, oteki) = (hafiza + anlar).partition { it.ileri != null }; val l = ArrayList(oteki)
        while (l.size > EN_COK_HAFIZA) {
            val obek = l.groupBy { Triple(it.isi, it.aci, it.dagilma) }.values.maxByOrNull { it.size }!!
            l.remove(obek.minWithOrNull(compareBy({ it.dogal }, { it.z }))!!)
        }
        hafiza = l + IleriGosterisi.sigan(ileri, IleriGosterisi.EN_COK)
    }

    /**
     * İleri eğitimlerin gösterilerini kayıtlarla eşitler: kalan dışındakiler çıkar, hafızada olmayan yeniler girer. Yalnız benzerlik örneğidirler.
     * Etiketçilerin [sayim]ına girmezler: bilerek dağılma abartılıdır, geri alınan eğitim sayımdan da çıkarılamaz. Yinelenirse bir şey değişmez. Dönüş: değişen var mı.
     */
    @Synchronized fun ileriKoy(yeni: List<Hafiza>, kalan: (Hafiza) -> Boolean): Boolean {
        val l = hafiza.filter { it.ileri == null || kalan(it) }; val var_ = l.map { Triple(it.isi, it.aci, it.olay) }.toHashSet(); val e = yeni.filter { Triple(it.isi, it.aci, it.olay) !in var_ }
        if (e.isEmpty() && l.size == hafiza.size) return false
        hafiza = l; if (e.isNotEmpty()) hafizaEkle(e); return true
    }

    /**
     * Örneği az davranışlar için istenecek yönergeler, en gereklisi başta. Az yapılmış yönergeler ve onların sınadığı etiketçilerden
     * güveni az sayımdan çıkanlar öne geçer. alanlar: işin çalışma alanları.
     */
    @Synchronized fun eksikDavranis(alanlar: Set<String>, adet: Int): List<Yonerge> = Yonerge.uygun(alanlar).sortedByDescending { y ->
        val sinif = if (y.dagilma) 1 else 0
        val bilinmez = Etiketci.HEPSI.filter { y.no in it.yonergeler }.sumOf { (EtiketciPaylari.KAPPA / (EtiketciPaylari.KAPPA + sayim[it.no][sinif].sum())).toDouble() }
        (1 + bilinmez) / (1 + (yonergeSayisi[y.no] ?: 0))
    }.take(adet)

    /** null: hepsi. Etiketçilerin sayımları iş ve açı bilmez, durur. */
    @Synchronized fun sil(isi: Int?, aci: Int?) { hafiza = hafiza.filterNot { (isi == null || it.isi == isi) && (aci == null || it.aci == aci) } }

    @Synchronized fun yaz(): ByteArray = IzDosyasi.yaz(IM, SURUM) { c ->
        c.writeInt(Etiketci.ADET)
        for (e in sayim) for (s in e) for (v in s) c.writeFloat(v)
        for (v in rastgele) c.writeInt(v); for (v in golge) c.writeInt(v); c.writeInt(dogalYanit)
        c.writeInt(yonergeSayisi.size); for ((k, v) in yonergeSayisi) { c.writeInt(k); c.writeInt(v) }
        c.writeInt(denetim.notlar.size); for (n in denetim.notlar) { c.writeLong(n.z); c.writeBoolean(n.dagilma); c.writeFloat(n.dogru) }
        c.writeInt(hafiza.size)
        for (h in hafiza) { c.writeLong(h.z); c.writeInt(h.isi); c.writeInt(h.aci); c.writeLong(h.olay); c.writeBoolean(h.dagilma); c.writeBoolean(h.dogal); IzDosyasi.dizi(c, h.iz); IzDosyasi.dizi(c, h.gomu) }
    }

    companion object {
        /** 2: ağlar da etiketçidir. 3: fotoğraflar da. */
        const val SURUM = 3; private const val IM = 0x4554_4b31
        /** Anlar yarı yarıya örtüşür: her birinin kanıtı yarım sayılır. */
        const val ORTUSME = 0.5f
        private const val EM_TUR = 40; private const val EM_EN_AZ = 20; private const val CAPA_PAYI = 0.1f
        private const val ESKIME = 0.9f; /** Bir serbest eğitim kadar eskiten yanıt sayısı. */ private const val ESKITEN = 10f; private const val EN_COK_HAFIZA = 240; /** Yanıtın penceresi sorudan en çok bu kadar önce başlar. */ private const val YANIT_ONCE = 30_000L
        const val KISISEL_YANIT = 6; const val DERIN_DENE = 20; const val DERIN_YANIT = 30

        /** Bozuk ya da başka sürümse null. */
        fun oku(m: ByteArray): EtiketModeli? = IzDosyasi.oku(m, IM, SURUM, ::oku) ?: IzDosyasi.oku(m, IM, 2, ::oku) ?: IzDosyasi.oku(m, IM, 1, ::oku)
        private fun oku(c: DataInputStream): EtiketModeli {
            return EtiketModeli().also { e ->
                // Eski dosyada ağlar yoktur, başlangıç inancıyla kalırlar.
                val adet = c.readInt(); require(Etiketci.adetUygun(adet))
                for (a in 0 until adet) for (s in e.sayim[a]) for (v in s.indices) s[v] = c.readFloat()
                for (i in e.rastgele.indices) e.rastgele[i] = c.readInt(); for (i in e.golge.indices) e.golge[i] = c.readInt(); e.dogalYanit = c.readInt()
                repeat(c.readInt()) { val k = c.readInt(); e.yonergeSayisi[k] = c.readInt() }
                e.denetim.notlar = List(c.readInt()) { EtiketDenetimi.Not(c.readLong(), c.readBoolean(), c.readFloat()) }
                e.hafiza = List(c.readInt()) { Hafiza(c.readLong(), c.readInt(), c.readInt(), c.readLong(), c.readBoolean(), c.readBoolean(), IzDosyasi.dizi(c, AnIzi.BOY)!!, IzDosyasi.dizi(c, Duyu.GOMU)) }
            }
        }
    }
}

/**
 * İleri eğitimin kaydından etiketçilerin benzerlik örnekleri: çalışmadan ve dağılmadan seyrek, birbirinden farklı anlar. Kullanıcının onayladığı
 * gösteridir, doğal davranış değildir: yalnız [EtiketModeli.hafiza]ya düşük payla girer, yanıt ya da denetim sayılmaz.
 *
 * Numaraları eğitimin anından çıkar, eksidir: kayıt silinince bulunup çıkarılır, yeniden aktarılınca ikinci kez girmez.
 */
object IleriGosterisi {
    /** Hafızada gösterisi duran eğitim. */
    const val EN_COK_OTURUM = 4
    /** Her sınıf zamana göre bu kadar olaya bölünür, olay başına bu kadar an. Benzerlik etiketçileri sınıf başına en az iki ayrı olay ister. */
    private const val BOLUM = 3; private const val BASINA = 2
    const val EN_COK = EN_COK_OTURUM * 2 * BOLUM * BASINA
    /** Bölümün iki ucundan alınmayan satır: beş saniye. */
    private const val KENAR = 25
    private const val OLAY = 8L

    /** Eğitimin hafızadaki numarası: anı. Anı bilinmeyen eski kayıtta içeriğinin izi; o her zaman bir andan küçüktür. */
    fun no(o: EgitimOturumu): Long = if (o.an > 0) o.an else o.iz.toLong() and 0xffffffffL
    private fun olay(no: Long, k: Int) = -(no * OLAY + k) - 1
    internal fun olaydan(olay: Long): Long = -(olay + 1) / OLAY

    /** İki sınıftan da yeterli süresi var mı. Yalnız başlığa bakar. */
    fun uygun(o: EgitimOturumu): Boolean = o.n - o.dagilma >= GunlukParca.EN_AZ && o.dagilma >= Akis.PENCERE + 2 * KENAR

    /** En yeni eğitimlerden yer kadar an. Eğitim bölünmez. */
    fun sigan(l: List<EtiketModeli.Hafiza>, yer: Int): List<EtiketModeli.Hafiza> {
        if (l.size <= yer) return l
        val al = HashSet<Long>(); var n = 0
        for ((k, q) in l.groupBy { it.ileri!! }.toList().sortedByDescending { it.first }) { n += q.size; if (n > yer) break; al.add(k) }
        return l.filter { it.ileri in al }
    }

    /**
     * Gösteri, gorulmez günleri saklanan üyeye gösterilebilir mi. Eğitimin günü bilinmiyorsa hiçbir üyeye gösterilmez: sınandığı günde yapılmış olabilir.
     * Gece yarısını aşan eğitimin önceki günü de sayılır.
     */
    internal fun gorunur(h: EtiketModeli.Hafiza, gorulmez: (Long) -> Boolean): Boolean {
        val no = h.ileri ?: return !gorulmez(Arsiv.gunu(h.z))
        return h.z > 0 && longArrayOf(h.z, no, no - 2 * 3_600_000L).none { gorulmez(Arsiv.gunu(it)) }
    }

    private class Aday(val b: Int, val iz: FloatArray) { var z = iz }

    /** a: açının kaydı, seyreltilmiş olabilir. o: içindeki eğitim. İki sınıftan da yeterli an çıkmıyorsa boş. */
    fun kur(a: Akis, o: EgitimOturumu, isi: Int, aci: Int): List<EtiketModeli.Hafiza> {
        val l = a.oturumListesi; val k = l.indexOfFirst { it.sira == o.sira }; if (k < 0) return emptyList()
        val bas = l[k].b; val son = l.getOrNull(k + 1)?.b ?: a.n
        val dag = java.util.BitSet(); for (r in a.araliklar) if (r.dagilma && !r.etiketli) dag.set(r.b, r.s)
        // Kullanıcının, içinde bulunduğu bölümün tersini söylediği satırlar.
        val ters = java.util.BitSet(); for (r in a.araliklar) if (r.etiketli) for (i in max(r.b, bas) until min(r.s, son)) if (dag[i] != (r.dagilma || r.ad == Ad.DAGILMA)) ters.set(i)
        val bolumler = ArrayList<IntRange>(); var b = bas
        for (i in bas + 1..son) if (i == son || dag[i] != dag[b]) { bolumler.add(b until i); b = i }
        val (d, c) = bolumler.partition { dag[it.first] }
        if (c.sumOf { it.count() } < GunlukParca.EN_AZ) return emptyList()
        // Olağan yer yalnız çalışmadan: dağılmadaki oturuş sıfır sayılmasın.
        val orta = AnIzi.ortancalar(c.map { a.pencere(it.first, it.count()) })
        fun adaylar(q: List<IntRange>) = q.flatMap { r -> a.baslar(EtiketOturumu.ADIM, r.first + KENAR, r.last + 1 - KENAR) }
            .filter { i -> ters.nextSetBit(i).let { it < 0 || it >= i + Akis.PENCERE } && (i until i + Akis.PENCERE).count { a[it, Akis.YOK] > 0.5f } * 2 <= Akis.PENCERE }
            .map { Aday(it, AnIzi.kur(a.pencere(it), orta, emptyList())) }
        val calisma = adaylar(c); val dagilma = adaylar(d); if (calisma.size < BOLUM || dagilma.size < BOLUM) return emptyList()
        val olcek = IzOlcegi((calisma + dagilma).map { it.iz }); for (q in calisma + dagilma) q.z = olcek.uygula(q.iz)
        // Çalışmaya kendi sınıfından daha çok benzeyen dağılma anı belirsizdir. Çalışma çoktur, eşit sayıda anla karşılaştırılır.
        val es = if (calisma.size <= dagilma.size) calisma else List(dagilma.size) { calisma[(it.toLong() * calisma.size / dagilma.size).toInt()] }
        fun yakin(q: Aday, w: List<Aday>) = w.map { AnIzi.uzaklik(q.z, it.z) }.sorted().take(2).let { if (it.isEmpty()) AnIzi.UZAK else it.average().toFloat() }
        val net = dagilma.filter { q -> yakin(q, dagilma.filter { abs(it.b - q.b) >= Akis.PENCERE }) < yakin(q, es) }; if (net.size < BOLUM) return emptyList()
        fun an(q: Aday, no: Int, dagilma: Boolean) = EtiketModeli.Hafiza(if (o.an > 0) o.an - (o.n - (a.asil(q.b) - o.b)) * Akis.ADIM else 0L, isi, aci, olay(no(o), no), dagilma, false, q.iz, null)
        return sec(calisma).map { (n, q) -> an(q, n, false) } + sec(net).map { (n, q) -> an(q, BOLUM + n, true) }
    }

    /** Her üçte birden önce en olağan an, sonra seçilmişlere en az benzeyen. Olağandan en uzak dörtte bir alınmaz: aykırı an örnek olmasın. */
    private fun sec(l: List<Aday>): List<Pair<Int, Aday>> {
        val s = ArrayList<Pair<Int, Aday>>()
        for (n in 0 until BOLUM) {
            val g = l.subList(n * l.size / BOLUM, (n + 1) * l.size / BOLUM); val m = g.minByOrNull { q -> g.sumOf { AnIzi.uzaklik(q.z, it.z).toDouble() } } ?: continue; s.add(n to m)
            val ic = g.sortedBy { AnIzi.uzaklik(it.z, m.z) }.take((g.size * 3 + 3) / 4)
            repeat(BASINA - 1) { ic.filter { q -> s.none { abs(it.second.b - q.b) < Akis.PENCERE } }.maxByOrNull { q -> s.minOf { AnIzi.uzaklik(q.z, it.second.z) } }?.let { s.add(n to it) } }
        }
        return s
    }
}

/** Etiket modelinin ve uç havuzunun dosya biçimi: im, sürüm, [Duyu.SURUM], içerik, sağlama. Sayılar binde bir incelikle. */
internal object IzDosyasi {
    fun yaz(im: Int, surum: Int, f: (DataOutputStream) -> Unit): ByteArray {
        val b = ByteArrayOutputStream(); val c = DataOutputStream(b)
        c.writeInt(im); c.writeInt(surum); c.writeInt(Duyu.SURUM); f(c); c.flush()
        return Saglama.koy(b.toByteArray())
    }
    fun <T> oku(m: ByteArray, im: Int, surum: Int, f: (DataInputStream) -> T): T? = try {
        Saglama.al(m)?.let { val c = DataInputStream(ByteArrayInputStream(it)); if (c.readInt() != im || c.readInt() != surum || c.readInt() != Duyu.SURUM) null else f(c) }
    } catch (e: Exception) { null }

    fun dizi(c: DataOutputStream, v: FloatArray?) {
        c.writeInt(v?.size ?: 0)
        v?.forEach { c.writeShort(if (it.isNaN()) Short.MIN_VALUE.toInt() else Math.round(it * 1000).coerceIn(-32_767, 32_767)) }
    }
    /** Boş dizi null'dır. Boyu beklenen gibi değilse dosya bozuktur. */
    fun dizi(c: DataInputStream, boy: Int): FloatArray? {
        val n = c.readInt()
        if (n == 0) return null
        require(n == boy)
        return FloatArray(n) { c.readShort().let { x -> if (x == Short.MIN_VALUE) Float.NaN else x / 1000f } }
    }
}

/**
 * Bir serbest eğitim oturumunun etiketlenmesi. Yanıtlar ve yönerge bölümleri verilir, [hesapla] bütün yönergesiz süreyi yeniden etiketler.
 *
 * [hesapla] arka planda koşabilir; öteki işlevler son biten hesabı okur. Hesap üç saatlik oturumda saniyeler içindedir, dakikada birden
 * sık çağrılmasın.
 */
class EtiketOturumu(val model: EtiketModeli, private val basi: Long, private val isi: Int, private val aci: Int, tohum: Long = basi) : SoruSecici {
    /** Son hesap. */
    class Durum internal constructor(
        val anlar: List<EtiketAni>, /** Dağılma olasılığı. */ val p: FloatArray, internal val toplam: List<EtiketciPaylari.Toplam>,
        internal val sonuc: EtiketModeli.Sonuc, internal val komsuluk: Komsuluk, internal val olcekli: List<FloatArray>, internal val derin: FloatArray?,
        val etiketler: List<YumusakEtiket>, internal val capaOylari: List<EtiketModeli.CapaOyu>, internal val capaAnlari: List<EtiketModeli.Hafiza>,
        /** Ağların oyu olmadan dağılma olasılığı. Denetim bununla yapılır: öğrencinin sınavına sızmasın diye ona giden etiketlerin çoğunda ağlar yoktur. */ val saf: FloatArray, /** [FotoTanigi.gunler]. */ internal val fotoGunleri: LongArray,
    ) {
        val em: Boolean get() = sonuc.em
        fun yeri(b: Int) = anlar.indices.minByOrNull { abs(anlar[it].b - b) }?.takeIf { abs(anlar[it].b - b) < Akis.PENCERE / 2 }
    }

    @Volatile var durum: Durum? = null; private set
    private val yanitlar = ArrayList<EtiketCapasi>()
    private var yonergeler: List<EtiketCapasi> = emptyList()
    /** Denetim için seçilen anlar ve o andaki tahmin. */
    private val denetlenen = HashMap<Int, Boolean>()
    private val r = Random(tohum)
    private var kapandi = false

    /** Bitmiş yönerge bölümleri: [Serbest.bloklar]. Etiketi kesinleşmeyen bölüm null olarak verilir, süresi etiketlenmez. */
    @Synchronized fun yonergeler(bloklar: List<YonergeBlok>) { yonergeler = bloklar.filter { it.b >= 0 && it.s > it.b }.map { q -> EtiketCapasi(q.b, q.s, q.etiket, EtiketCapasi.Tur.YONERGE, q.adimlar.map { it.yonerge.no }) } }

    /**
     * Kullanıcının yanıtı. b: sorulan pencerenin ilk satırı. etiket: [Etiket] numarası. Denetim sorusuysa program ne demişti önce o
     * yazılır, yanıt sonra öğrenilir. ilk: kullanıcı ne zamandır öyle olduğunu söylediyse o sürenin ilk satırı; daha eski yanıtta durur.
     */
    @Synchronized fun yanit(b: Int, etiket: Int, tur: EtiketCapasi.Tur, ilk: Int = b) {
        if (etiket == Etiket.YOK) return
        val d = durum; val i = d?.yeri(b)
        if (tur == EtiketCapasi.Tur.DENETIM) denetlenen.remove(b)?.let { model.denetim.ekle(if (i != null) d.anlar[i].z else basi + b * Akis.ADIM, it, etiket) }
        if (etiket != Etiket.KISMEN) {
            val dagilma = etiket == Etiket.DAGILMA
            if (tur == EtiketCapasi.Tur.RASTGELE) model.rastgeleYanit(dagilma)
            if (i != null) d.derin?.get(i)?.let { if (!it.isNaN()) model.golgeYaz(it > 0.5f == dagilma, d.p[i] > 0.5f == dagilma) }
        }
        yanitlar.removeAll { it.b < b + Akis.PENCERE && it.s > b }
        yanitlar.add(EtiketCapasi(maxOf(minOf(ilk, b), yanitlar.filter { it.s <= b }.maxOfOrNull { it.s } ?: 0), b + Akis.PENCERE, if (etiket == Etiket.KISMEN) null else etiket == Etiket.DAGILMA, tur))
    }

    /**
     * Olağan ölçümün rastgele sorusu: program bu andan emin idiyse yanıt onu denetler. An rastgele seçilmiştir ve [hesapla] bu yanıtı daha
     * görmemiştir. [yanit]tan önce çağrılır. z: sorulan pencerenin ilk satırının saati.
     */
    @Synchronized fun denetle(b: Int, z: Long, etiket: Int) { val d = durum ?: return; val i = d.yeri(b) ?: return
        if (emin(d.saf[i]) && !d.komsuluk.uc[i]) model.denetim.ekle(z, d.saf[i] > 0.5f, etiket) }

    /** akis: oturumun kaydı ya da kopyası. zaman: satırın saati. duyu: algının geniş kaydı, ag: ağların görüşü, foto: fotoğraf etiketleri; yoksa null. */
    fun hesapla(akis: Akis, zaman: (Int) -> Long, duyu: DuyuTamponu?, ag: AgGorusu? = null, foto: FotoTanigi? = null) {
        val (yon, yan) = synchronized(this) { yonergeler to ArrayList(yanitlar) }
        if (akis.n < Akis.PENCERE) return
        val orta = AnIzi.ortancalar(akis)
        fun an(b: Int, bagli: Boolean): EtiketAni {
            val z = zaman(b); val l = duyu?.aralik(z, z + Akis.PENCERE * Akis.ADIM) ?: emptyList()
            val p = akis.pencere(b)
            return EtiketAni(b, z, AnIzi.kur(p, orta, l.map { it.v }), AnIzi.gomu(l.mapNotNull { it.gomu }), bagli, ag?.pencere(z, z + Akis.PENCERE * Akis.ADIM), foto?.olc(p))
        }

        // Yönergesiz anlar. Gösteriye geçiş ve ondan çıkış alınmaz.
        var once = -1
        val anlar = akis.baslar(ADIM).filter { b -> yon.none { it.b - KENAR < b + Akis.PENCERE && it.s + KENAR > b } }.map { b ->
            val bagli = once >= 0 && b - once <= Akis.PENCERE && akis.kopuk.nextSetBit(once + 1).let { it < 0 || it > b } && yon.none { it.b in once..b }
            once = b; an(b, bagli)
        }
        // Onaylı anlar.
        class Capa(val c: EtiketCapasi, val olay: Int, val anlar: List<EtiketAni>)
        val capalar = (yon + yan).filter { it.dagilma != null && it.b >= 0 && it.s - it.b >= Akis.PENCERE && it.s <= akis.n }
            .mapIndexed { i, c -> Capa(c, i, akis.baslar(ADIM, c.b, c.s).map { an(it, false) }) }.filter { it.anlar.isNotEmpty() }
        val onayli = capalar.flatMap { c -> c.anlar.map { OnayliAn(it.iz, it.gomu, c.olay, c.c.dagilma!!, c.c.tur.agirlik) } }
        val eskiler = eskiOnaylilar(capalar.size, onayli.size)

        val olagan = olagan(capalar.filter { it.c.dagilma == false }.map { c -> c.anlar.map { it.iz } }, anlar)
        val komsuluk = Komsuluk(onayli + eskiler, anlar, model.oncelik)
        val derin = if (model.derinDenenir) DerinKume.kur(anlar.map { it.gomu }, onayli + eskiler, model.oncelik) else null
        val oylar = Oylar(komsuluk, olagan, derin, yan.count { it.dagilma != null })
        val fg = foto?.gunler ?: LongArray(0); fun disOy(a: EtiketAni, o: FloatArray) { AgGorusu.oyla(a.ag, o); o[Etiketci.FOTO] = FotoTanigi.oy(a.foto, fg) }
        val serbestOy = anlar.indices.map { oylar.serbest(it, anlar[it].iz).also { o -> disOy(anlar[it], o) } }
        val capaOy = ArrayList<EtiketModeli.CapaOyu>()
        for (c in capalar) for (a in c.anlar) capaOy.add(EtiketModeli.CapaOyu(oylar.onayli(capaOy.size, a.iz).also { disOy(a, it) }, c.c.dagilma!!, c.c.tur.agirlik / c.anlar.size))

        // Yanıtın kendisi ve bölümü.
        val olcek = IzOlcegi(anlar.map { it.iz }); val z = anlar.map { olcek.uygula(it.iz) }
        val ek = EtiketBolumu.yay(anlar, z, EtiketBolumu.degisimler(anlar, z), yan)
        val yanitlanan = anlar.map { a -> yan.lastOrNull { EtiketBolumu.ortusur(a, it) } }
        val girdiler = anlar.indices.map { i ->
            val y = yanitlanan[i]
            EtiketModeli.Girdi(serbestOy[i], if (y == null) ek[i] else when (y.dagilma) { true -> SOZ; false -> -SOZ; null -> 0f }, y == null)
        }
        val s = model.ogren(girdiler, anlar, capaOy)
        val saf = if (serbestOy.none(AgGorusu::konusur)) s.p else model.ogren(girdiler.map { EtiketModeli.Girdi(AgGorusu.agsiz(it.oylar), it.sabit, it.sayilir) }, anlar, capaOy.map { EtiketModeli.CapaOyu(AgGorusu.agsiz(it.oylar), it.dagilma, it.agirlik) }).p
        val toplam = serbestOy.map { s.paylar.topla(it) }
        val etiketler = yonergeEtiketleri(capalar.filter { !it.c.dogal }.map { c -> c.anlar.map { it.b } to c.c.dagilma!! }) + anlar.indices.mapNotNull { i -> etiket(anlar[i], s.p[i], toplam[i], ek[i], yanitlanan[i], komsuluk.uc[i]) }
        val saklanacak = capalar.flatMap { c -> c.anlar.filterIndexed { i, _ -> i % 3 == 0 }.map { EtiketModeli.Hafiza(it.z, isi, aci, basi + c.c.b, c.c.dagilma!!, c.c.dogal, it.iz, it.gomu) } }
        durum = Durum(anlar, s.p, toplam, s, komsuluk, z, derin, etiketler.sortedBy { it.b }, capaOy, saklanacak, saf, fg)
    }

    /** Eski oturumların onaylı anları: daha az, başka açıdaysa daha da az sayılır. */
    private fun eskiOnaylilar(ilkOlay: Int, dolu: Int): List<OnayliAn> {
        val no = HashMap<Long, Int>(); val (ileri, oteki) = model.hafiza.partition { it.ileri != null }
        return (oteki + IleriGosterisi.sigan(ileri, Komsuluk.EN_COK_ONAYLI - dolu - oteki.size)).map { h -> OnayliAn(h.iz, h.gomu, ilkOlay + no.getOrPut(h.olay) { no.size }, h.dagilma, (if (h.dogal) 1f else EtiketCapasi.Tur.YONERGE.agirlik) * ESKI_PAY * if (h.aci == aci && h.isi == isi) 1f else BASKA_YER) }
    }

    /** Kişinin olağan çalışması: bu oturumun onaylı odak anları. En az iki bölüm ve sekiz an yoksa bütün oturum. */
    private fun olagan(odak: List<List<FloatArray>>, anlar: List<EtiketAni>): Olagan { val l = odak.flatten(); return Olagan(if (odak.size >= 2 && l.size >= 8) l else l + anlar.map { it.iz }) }

    /** Kural etiketçilerinin ve benzerlikle çalışanların oyları bir arada. */
    private inner class Oylar(k: Komsuluk, private val olagan: Olagan, derin: FloatArray?, yanit: Int) {
        private val benzerlik = BenzerlikOylari(k, model.oncelik, model.kademe(yanit) == EtiketModeli.Kademe.KISISEL, derin.takeIf { model.derinAcik })
        private fun kurallar(iz: FloatArray) = FloatArray(Etiketci.ADET) { Etiketci.HEPSI[it].oy(iz, olagan) }
        fun serbest(i: Int, iz: FloatArray) = kurallar(iz).also { benzerlik.serbest(i, it) }
        fun onayli(i: Int, iz: FloatArray) = kurallar(iz).also { benzerlik.onayli(i, it) }
    }

    // ---- Etiket ----

    private fun etiket(a: EtiketAni, p: Float, t: EtiketciPaylari.Toplam, ek: Float, yanit: EtiketCapasi?, uc: Boolean): YumusakEtiket? {
        if (yanit != null) return yanit.dagilma?.let { YumusakEtiket(a.b, a.s, if (it) YANIT_P else 1 - YANIT_P, 1f, t.kaynaklar or YumusakEtiket.YANIT) }
        // Uç, havuzda bekler.
        if (uc && ek == 0f) return null
        val (q, agirlik) = tart(p, t, ek, model.denetim)
        return YumusakEtiket(a.b, a.s, q, agirlik, t.kaynaklar or if (ek != 0f) YumusakEtiket.BOLUM else 0)
    }
    private fun yonergeEtiketleri(l: List<Pair<List<Int>, Boolean>>) = l.flatMap { (b, dag) -> b.map { YumusakEtiket(it, it + Akis.PENCERE, if (dag) YONERGE_P else 1 - YONERGE_P, EtiketCapasi.Tur.YONERGE.agirlik, YumusakEtiket.YONERGE) } }

    /** Denetim yeterliyse etiketler öğrenciyi eğitebilir. */
    val kullanilabilir: Boolean get() = model.denetim.yeter(model.oncelik)
    /** Emin olunan anlardaki yansız isabet ve %80 aralığı. */
    fun isabet(): EtiketDenetimi.Isabet? { val d = durum ?: return null; val e = d.saf.filter(::emin); return if (e.isEmpty()) null else model.denetim.genel(e.count { it > 0.5f }.toFloat() / e.size) }

    /**
     * Öğrencinin eğitim verisi. Denetim yetmiyorsa boştur. sinamaGunu: gün dış bölümdeyse (yalnız sınama) yine boştur, etiketi ne
     * öğretmene ne öğrenciye gösterilir.
     */
    fun ogrenciye(sinamaGunu: Boolean): List<YumusakEtiket> = if (sinamaGunu || !kullanilabilir) emptyList() else durum?.etiketler ?: emptyList()

    // ---- Ne sorulmalı ----

    private fun emin(p: Float) = p >= EMIN_DAGILMA || p <= EMIN_ODAK
    private fun uzak(b: Int, haric: List<Int>) = haric.none { abs(it - b) < ARA } && synchronized(this) { yanitlar.none { it.b < b + Akis.PENCERE && it.s > b } }

    /**
     * En çok bilgi getirecek anlar: olasılığı ortada, etiketçileri birbirine ters ve büyük belirsiz bir kümeyi temsil eden. Birbirine
     * benzeyen iki an sorulmaz. haric: sorulmuş pencereler. uygun: anın görüntüsü duruyor mu.
     */
    override fun sorulacak(adet: Int, haric: List<Int>, uygun: (Int) -> Boolean): List<Int> {
        val d = durum ?: return emptyList(); val k = d.komsuluk
        val temsilci = d.anlar.indices.filter { k.kume[it] >= 0 }.groupBy { k.kume[it] }.mapNotNull { (_, l) -> l.maxByOrNull { k.merkezde[it] } }.toSet()
        fun deger(i: Int): Float {
            val t = d.toplam[i]
            return 1 - abs(2 * d.p[i] - 1) + 0.5f * min(2, min(t.odak, t.dagilma)) + (if (i in temsilci && k.kumeBelirsiz[i]) 0.5f + k.kumePayi[i] else 0f) + ayrilik(d.p[i], d.anlar[i].ag)
        }
        val sec = ArrayList<Int>()
        for (i in d.anlar.indices.filter { !k.uc[it] && uzak(d.anlar[it].b, haric) && uygun(d.anlar[it].b) }.sortedByDescending(::deger)) {
            if (sec.size >= adet || deger(i) < EN_AZ_DEGER) break
            if (sec.none { abs(d.anlar[it].b - d.anlar[i].b) < ARA || AnIzi.uzaklik(d.olcekli[it], d.olcekli[i]) < BENZER }) sec.add(i)
        }
        return sec.map { d.anlar[it].b }
    }

    /** Öğrenci ile etiketin ayrı düştüğü anın ek değeri: ikisinden biri yanılıyordur, hangisi olduğunu kullanıcı söyler. */
    private fun ayrilik(p: Float, ag: FloatArray?): Float { val l = ag?.get(AgGorusu.OGRENCI) ?: return 0f; return if (l.isNaN() || (l > 0f) == (p > 0.5f)) 0f else AYRILIK * min(1f, abs(l)) }

    /**
     * Denetim sorusu: programın emin olduğu, rastgele bir an. Denetimi eksik sınıf öne alınır, ikisi de yetince yarı yarıya az olan
     * sınıftan seçilir; isabet sınıf sınıf sayıldığı için bu sonucu kaydırmaz. Yanıt, [yanit] işlevine DENETIM olarak verilir. Uygun an yoksa null.
     */
    @Synchronized override fun denetimSec(haric: List<Int>, uygun: (Int) -> Boolean): Int? {
        val d = durum ?: return null
        val l = d.anlar.indices.filter { i -> emin(d.saf[i]) && !d.komsuluk.uc[i] && d.etiketler.none { it.b == d.anlar[i].b && it.kaynaklar and BILINEN != 0 } && uzak(d.anlar[i].b, haric) && uygun(d.anlar[i].b) }
        if (l.isEmpty()) return null
        val (dag, odak) = l.partition { d.saf[it] > 0.5f }
        val az = if (dag.size < odak.size) dag else odak
        val nd = model.denetim.isabet(true)?.n ?: 0; val no = model.denetim.isabet(false)?.n ?: 0; val eksik = if (nd < no) dag else odak
        val i = (if (min(nd, no) < EtiketDenetimi.EN_AZ && nd != no && eksik.isNotEmpty()) eksik else if (az.isNotEmpty() && r.nextBoolean()) az else l).random(r)
        denetlenen[d.anlar[i].b] = d.saf[i] > 0.5f
        return d.anlar[i].b
    }

    /** Son hesaptaki anların kural oyları ve izleri. Hiçbir gruba oturmayan an yazılmaz, havuzda bekler. Olağan, yanıtlardan değil bütün oturumdan çıkar: yanıtın izi kalmaz. */
    fun oylar(gunluk: Boolean = false): OyArsivi.Oturum? { val d = durum ?: return null; val o = Olagan(d.anlar.map { it.iz })
        var bag = true; val l = ArrayList<OyArsivi.An>()
        for ((i, a) in d.anlar.withIndex()) { bag = bag && a.bagli; if (d.komsuluk.uc[i]) continue; l.add(OyArsivi.An(a.z, bag, FloatArray(Etiketci.ADET) { Etiketci.HEPSI[it].oy(a.iz, o) }.also { AgGorusu.oyla(a.ag, it) }, a.iz, a.gomu, a.foto)); bag = true }
        return OyArsivi.Oturum(basi, isi, aci, l, gunluk, d.fotoGunleri) }

    /** Hiçbir gruba oturmayan anlar: [UcHavuzu]'nda bekler. Kullanıcının yanıtladığı an uç değildir. */
    fun uclar(): List<UcHavuzu.Uc> {
        val d = durum ?: return emptyList()
        val y = synchronized(this) { ArrayList(yanitlar) }
        return d.anlar.indices.filter { i -> d.komsuluk.uc[i] && y.none { EtiketBolumu.ortusur(d.anlar[i], it) } }.map { UcHavuzu.Uc(d.anlar[it].z, isi, aci, basi, d.anlar[it].iz, d.anlar[it].gomu) }
    }

    /** Havuzun bir gruba kattığı, bu oturuma ait uçların etiketleri. [ogrenciye] ile aynı koşullarda, onun listesine eklenir. */
    fun havuzEtiketleri(katilan: List<UcHavuzu.Uc>, sinamaGunu: Boolean): List<YumusakEtiket> {
        val d = durum
        if (d == null || sinamaGunu || !kullanilabilir) return emptyList()
        return katilan.filter { it.oturum == basi }.mapNotNull { u -> val a = d.anlar.firstOrNull { it.z == u.z } ?: return@mapNotNull null
            YumusakEtiket(a.b, a.s, if (u.dagilma == true) HAVUZ_P else 1 - HAVUZ_P, u.agirlik, YumusakEtiket.HAVUZ) }
    }

    /** Oturum bitti: öğrenilenler modele geçer. Son yanıttan sonra bir kez [hesapla], sonra bu. İkinci çağrı bir şey yapmaz. */
    @Synchronized fun kapat(gunluk: Boolean = false) {
        val d = durum
        if (kapandi || d == null) return
        kapandi = true
        model.oturumEkle(d.capaOylari, d.capaAnlari, yonergeler + yanitlar, gunluk)
    }

    companion object {
        /** Anların arası, satır: 12 saniye, yarı yarıya örtüşür. */
        const val ADIM = 60
        private const val KENAR = 25; internal const val SOZ = 6f; internal const val ESKI_PAY = 0.5f; /** Başka iş ya da açıdaki onaylı anın payı. */ internal const val BASKA_YER = 0.6f
        /** Kullanıcı da yanılır: sözü kesin sayılmaz. */
        private const val YANIT_P = 0.95f; private const val YONERGE_P = 0.92f; private const val HAVUZ_P = 0.8f
        /** Belirsiz an atılmaz, bu ağırlıkla durur. */
        const val EN_AZ_AGIRLIK = 0.05f
        const val EMIN_DAGILMA = 0.7f; const val EMIN_ODAK = 0.12f
        private const val ARA = 300; private const val BENZER = 0.5f
        /** Bundan az şey öğretecek an sorulmaz: olasılığı ortada değil, etiketçileri de anlaşıyor. */
        private const val EN_AZ_DEGER = 0.8f; private const val AYRILIK = 0.9f

        /** Yumuşak etiketin olasılığı ve ağırlığı. ek: yanıtın bölümünden gelen kanıt. */
        internal fun tart(p: Float, t: EtiketciPaylari.Toplam, ek: Float, denetim: EtiketDenetimi): Pair<Float, Float> {
            // Olasılık, denetimde görülen isabeti aşamaz.
            val dag = p > 0.5f
            val q = p.coerceIn(1 - max(0.5f, denetim.guven(false)), max(0.5f, denetim.guven(true)))
            // Tek kaynak kararı tek başına vermez: yanıtın bölümü ve açık kanıt dışında iki aile gerekir.
            val aile = if (dag) t.dagilma else t.odak
            val destek = if (aile >= 2 || dag && t.acik || abs(ek) > 1f && ek > 0f == dag) 1f else if (aile == 1) 0.5f else 0.25f
            return q to max(EN_AZ_AGIRLIK, abs(2 * q - 1) * destek * ((denetim.guven(dag) - 0.5f) * 2).coerceIn(0f, 1f))
        }
        /** Etiketi yanıttan gelen an denetime girmez. */
        private const val BILINEN = YumusakEtiket.YANIT or YumusakEtiket.BOLUM
    }
}

/** Benzerlikle çalışan etiketçilerin sayılarını oya çevirir. kumeKonusur: [EtiketModeli.Kademe.KISISEL]. derin: derin küme açıksa olasılıkları. */
internal class BenzerlikOylari(private val k: Komsuluk, private val oncelik: Float, private val kumeKonusur: Boolean, private val derin: FloatArray? = null) {
    /** Sınır, dağılmanın olağan sıklığından gelir: gösteriyle öğrenen yöntemin puanı doğal çalışmada kayar (A17). */
    private inner class Sinir(p: FloatArray, private val notr: Float) {
        private val alt: Float; private val ust: Float
        init {
            val l = p.indices.filter { !p[it].isNaN() && !k.uc[it] }.map { p[it] }.sorted()
            if (l.size < 20) { alt = notr; ust = notr } else { alt = l[(l.size * SOYLEYEN * (1 - oncelik)).toInt()]; ust = l[(l.size * (1 - SOYLEYEN * oncelik)).toInt().coerceAtMost(l.size - 1)] }
        }
        fun oy(x: Float) = if (x.isNaN()) Float.NaN else if (x >= ust && x > notr) 1f else if (x <= alt && x < notr) -1f else Etiketci.CEKIMSER
    }
    private val yayma = Sinir(k.pYayma, oncelik); private val ogretmen = Sinir(k.ogretmen, 0f); private val gomu = Sinir(k.gomuPuani, 0f)
    /** Kümedeki onaylı anlar, olağan sıklığı en az üç katına çıkarıyor ya da üçte birine indiriyorsa. */
    private fun kumeOyu(p: Float): Float { val u = OdakModeli.logit(p) - OdakModeli.logit(oncelik); return if (p.isNaN()) Float.NaN else if (u > UC_KAT) 1f else if (u < -UC_KAT) -1f else Etiketci.CEKIMSER }

    private fun koy(oylar: FloatArray, kume: Float, y: Float, o: Float, g: Float, d: Float) {
        oylar[Etiketci.KUME] = if (kumeKonusur) kumeOyu(kume) else Float.NaN
        oylar[Etiketci.YAYMA] = yayma.oy(y); oylar[Etiketci.OGRETMEN] = ogretmen.oy(o); oylar[Etiketci.GOMU] = gomu.oy(g)
        oylar[Etiketci.DERIN] = kumeOyu(d)
    }
    /** i. serbest anın oylarına yazar. Hiçbir gruba oturmayan uçta benzerlik konuşmaz. */
    fun serbest(i: Int, oylar: FloatArray) = if (k.uc[i]) koy(oylar, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN) else koy(oylar, k.pKume[i], k.pYayma[i], k.ogretmen[i], k.gomuPuani[i], derin?.get(i) ?: Float.NaN)
    /** i. onaylı anın, kendi olayı dışarıdayken. Derin küme onaylı anda sayılmaz: isabeti ayrıca, yanıtlardan önceki yargısıyla izlenir. */
    fun onayli(i: Int, oylar: FloatArray) = koy(oylar, k.onKume[i], k.onYayma[i], k.onOgretmen[i], k.onGomu[i], Float.NaN)

    private companion object { /** Benzerlik etiketçisi, her sınıfın en emin bu kadarında konuşur. */ const val SOYLEYEN = 0.6f; const val UC_KAT = 1.1f }
}

/**
 * Derin kümeleme (Xie ve öteki, 2016): görüntü omurgasının özeti küçük bir izdüşümden geçer, kümelere atanır, izdüşüm ve merkezler
 * emin atamaları güçlendirecek biçimde birlikte uyarlanır, yinelenir. KAPALI: [EtiketModeli.derinAcik].
 */
object DerinKume {
    private const val CIKIS = 12; private const val KUME = 8; private const val TUR = 60; private const val HEDEF_ARASI = 5
    private const val HIZ = 0.5f; private const val BAGLI = 0.02f; private const val EN_AZ = 60; private const val EN_COK = 480

    /** Serbest anın kümesinin dağılma olasılığı; tanığı ikiden az olayda NaN. Yeterli özet yoksa null. */
    fun kur(serbest: List<FloatArray?>, onayli: List<OnayliAn>, oncelik: Float): FloatArray? {
        val o = onayli.filter { it.gomu != null }
        val s = serbest.indices.filter { serbest[it] != null }
        if (s.size < EN_AZ || listOf(true, false).any { c -> o.filter { it.dagilma == c }.map { it.olay }.distinct().size < 2 }) return null
        // Öğrenme seyreltilmiş anlarla, atama hepsiyle.
        val ornek = s.indices.filter { s.size <= EN_COK || it % (s.size / EN_COK + 1) == 0 }.map { serbest[s[it]]!! }
        val m = Uyarlanan(ornek)
        val olay = o.groupBy { it.olay }.mapValues { it.value.size }
        val top = FloatArray(2); for (a in o) top[if (a.dagilma) 1 else 0] += a.agirlik / olay[a.olay]!!
        val kanit = Array(KUME) { FloatArray(2) { 1e-4f } }; val tanik = Array(KUME) { HashSet<Int>() }
        for (a in o) { val k = m.kume(a.gomu!!); val c = if (a.dagilma) 1 else 0; kanit[k][c] += a.agirlik / olay[a.olay]!! / top[c] * if (c == 1) oncelik else 1 - oncelik; tanik[k].add(a.olay) }
        return FloatArray(serbest.size) { i -> serbest[i]?.let { g -> val k = m.kume(g); if (tanik[k].size < 2) Float.NaN else kanit[k][1] / (kanit[k][0] + kanit[k][1]) } ?: Float.NaN }
    }

    private class Uyarlanan(x: List<FloatArray>) {
        private val giris = x[0].size
        private val r = Random(11)
        /** Sabit rastgele izdüşümle başlar. Birim boydaki girişte çıkış yaklaşık birim yayılmadadır. */
        private val w0 = Array(CIKIS) { FloatArray(giris) { (java.util.Random(r.nextLong()).nextGaussian() * 2).toFloat() } }
        private val w = Array(CIKIS) { w0[it].copyOf() }
        private val merkez: Array<FloatArray>

        init {
            var y = x.map(::izdus)
            merkez = ilkMerkezler(y)
            var hedef = emptyArray<FloatArray>()
            for (tur in 0 until TUR) {
                val q = Array(y.size) { atama(y[it]) }
                if (tur % HEDEF_ARASI == 0) hedef = hedefKur(q)
                uyarla(x, y, q, hedef)
                y = x.map(::izdus)
            }
        }

        private fun izdus(g: FloatArray) = FloatArray(CIKIS) { Komsuluk.benzerlik(w[it], g) }
        private fun uzaklik2(a: FloatArray, b: FloatArray): Float { var t = 0f; for (k in a.indices) t += (a[k] - b[k]) * (a[k] - b[k]); return t }
        /** Birbirinden uzak örnekler. */
        private fun ilkMerkezler(y: List<FloatArray>): Array<FloatArray> {
            val m = arrayListOf(y[r.nextInt(y.size)].copyOf())
            while (m.size < KUME) { val u = y.map { a -> m.minOf { uzaklik2(a, it) } }; var t = r.nextFloat() * u.sum(); m.add(y[u.indexOfFirst { t -= it; t <= 0f }.coerceAtLeast(0)].copyOf()) }
            return m.toTypedArray()
        }
        /** Yumuşak atama, Student t. */
        private fun atama(a: FloatArray): FloatArray { val q = FloatArray(KUME) { 1 / (1 + uzaklik2(a, merkez[it])) }; val t = q.sum(); for (k in q.indices) q[k] /= t; return q }
        fun kume(g: FloatArray): Int { val a = izdus(g); return (0 until KUME).minByOrNull { uzaklik2(a, merkez[it]) }!! }
        /** Emin atamayı güçlendirir, büyük kümeyi kayırmaz. */
        private fun hedefKur(q: Array<FloatArray>): Array<FloatArray> {
            val f = FloatArray(KUME) { k -> q.sumOf { it[k].toDouble() }.toFloat() + 1e-6f }
            return Array(q.size) { i -> val p = FloatArray(KUME) { q[i][it] * q[i][it] / f[it] }; val t = p.sum(); for (k in p.indices) p[k] /= t; p }
        }
        private fun uyarla(x: List<FloatArray>, y: List<FloatArray>, q: Array<FloatArray>, hedef: Array<FloatArray>) {
            val gw = Array(CIKIS) { FloatArray(giris) }; val gm = Array(KUME) { FloatArray(CIKIS) }
            for (i in x.indices) {
                val gy = FloatArray(CIKIS)
                for (k in 0 until KUME) {
                    val e = 2 * (hedef[i][k] - q[i][k]) / (1 + uzaklik2(y[i], merkez[k])) / x.size
                    for (c in 0 until CIKIS) { val u = e * (y[i][c] - merkez[k][c]); gy[c] += u; gm[k][c] -= u }
                }
                for (c in 0 until CIKIS) for (g in 0 until giris) gw[c][g] += gy[c] * x[i][g]
            }
            for (k in 0 until KUME) for (c in 0 until CIKIS) merkez[k][c] -= HIZ * gm[k][c]
            // İzdüşüm başlangıcına bağlıdır: bütün anları tek noktaya çöktürmesin.
            for (c in 0 until CIKIS) for (g in 0 until giris) w[c][g] -= HIZ * (gw[c][g] + BAGLI * (w[c][g] - w0[c][g]))
        }
    }
}

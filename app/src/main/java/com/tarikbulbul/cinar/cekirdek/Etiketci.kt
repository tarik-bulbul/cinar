package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Bir anın (24 saniye) sayı izi: [Akis] penceresinin davranış ölçüleri, birkaç ek ölçü ve o süredeki [Duyu] satırlarının ortalaması.
 * Ölçüler oturumun kendi ortancasına göredir: o günün oturuşu ve kameranın yeri davranış sayılmasın, başka günün anıyla
 * karşılaştırılabilsin. Bilinmeyen NaN'dır. Görüntü içermez.
 */
object AnIzi {
    // Hareket.anlam: her sürekli ölçü için dört sayı.
    fun orta(k: Int) = k * 4
    fun oynama(k: Int) = k * 4 + 1
    private const val SUREKLI = Akis.DISARI
    // Ardından çalışma yerinin dışı, telefon ve yüz yok payları, sonra bakışın düzeni. Yerlerini etiketsinama denetler.
    const val DISARI_PAY = 68
    const val TELEFON_PAY = 71
    const val YOK_PAY = 74
    private const val BAKIS_ILK = 77
    /** Satır izlemenin küçük adımları. */
    const val KUCUK_ADIM = 79
    /** Bakışın aynı yerde durduğu süreler: ortancası ve en uzunu. */
    const val DURMA_ORTA = 88
    const val DURMA_UZUN = 89
    private const val BAKIS_SON = 90
    const val BAS_DONUS = 91
    const val BAKIS_YOLU = 92
    const val BAS_YOLU = 93

    // Ek ölçüler.
    /** Gözün kapalı geçtiği pay ve en uzun kapanma, saniye. */
    const val KAPALI_PAY = Hareket.ANLAMLI
    const val KAPALI_SURE = KAPALI_PAY + 1
    /** Kırpma, dakikada / 20. Yalnız Duyu'dan: beşte bir saniyelik satır kırpmayı kaçırır. */
    const val KIRPMA = KAPALI_PAY + 2
    /** Bileğin bakışla birlikte gitmesi, 0-1: yazan elin izi, kalemle oynayan elde zayıftır. */
    const val EL_BAGI = KAPALI_PAY + 3
    /** Duyu satırlarının ortalaması. Dereceler onda birdir. */
    const val DUYU = KAPALI_PAY + 4
    const val BOY = DUYU + Duyu.BOY
    fun duyu(k: Int) = DUYU + k
    fun el(taraf: Int, k: Int) = DUYU + Duyu.EL + taraf * Duyu.EL_BOY + k
    fun nesne(k: Int) = DUYU + Duyu.NESNE + k

    private val DERECE = intArrayOf(Duyu.BAKIS_OYNAMA, Duyu.BAS_OYNAMA, Duyu.GOVDE, Duyu.GOVDE + 1, Duyu.GOVDE + 2)
    private val SIFIR = FloatArray(Akis.KANAL)
    /** Ölçü pencerenin bu kadarında görünmüyorsa bilinmiyor sayılır. */
    private const val EN_AZ_GORUNEN = 0.35f
    private const val EN_AZ_KARE = 8f

    /** Kaydın sürekli ölçülerinin ortancaları: oturumun olağan yeri. */
    fun ortancalar(a: Akis): FloatArray = ortancalar(listOf(a.pencere(0, a.n)))
    fun ortancalar(bolumler: List<FloatArray>): FloatArray {
        val m = Hareket.ortancalar(bolumler)
        for (k in SUREKLI until Akis.KANAL) m[k] = 0f
        return m
    }

    /** p: [Akis.pencere]. orta: [ortancalar]. satirlar: aynı sürenin Duyu satırları, yoksa boş. */
    fun kur(p: FloatArray, orta: FloatArray, satirlar: List<FloatArray>): FloatArray {
        val q = FloatArray(p.size) { p[it] - orta[it % Akis.KANAL] }
        val iz = FloatArray(BOY) { Float.NaN }
        Hareket.anlam(q, SIFIR).copyInto(iz)
        gorunmeyeniSil(q, iz)
        kapanma(q, iz)
        val bag = max(baglilik(q, Akis.BILEK), baglilik(q, Akis.BILEK + 2))
        if (bag >= 0f) iz[EL_BAGI] = bag
        if (satirlar.isNotEmpty()) duyu(satirlar, iz)
        return iz
    }

    private fun gorunen(q: FloatArray, k: Int): Float {
        var t = 0
        var i = k
        while (i < q.size) { if (!q[i].isNaN()) t++; i += Akis.KANAL }
        return t.toFloat() * Akis.KANAL / q.size
    }

    /** Hareket.anlam eksik ölçüyü olağan değerle doldurur: hiç görünmeyen göz "donmuş" sayılmasın. */
    private fun gorunmeyeniSil(q: FloatArray, iz: FloatArray) {
        for (k in 0 until SUREKLI) if (gorunen(q, k) < EN_AZ_GORUNEN) for (i in 0..3) iz[k * 4 + i] = Float.NaN
        if (gorunen(q, Akis.GX) < EN_AZ_GORUNEN) {
            for (k in BAKIS_ILK..BAKIS_SON) iz[k] = Float.NaN
            iz[BAKIS_YOLU] = Float.NaN
        }
        if (gorunen(q, Akis.DISARI) < EN_AZ_GORUNEN) for (k in DISARI_PAY until TELEFON_PAY) iz[k] = Float.NaN
        if (gorunen(q, Akis.BX) < EN_AZ_GORUNEN) { iz[BAS_DONUS] = Float.NaN; iz[BAS_YOLU] = Float.NaN }
    }

    /** Göz görünüyor ama bakış ölçülmüyorsa kapalıdır. */
    private fun kapanma(q: FloatArray, iz: FloatArray) {
        var goz = 0; var kapali = 0; var uzun = 0; var su = 0
        for (o in q.indices step Akis.KANAL) {
            if (q[o + Akis.KAPAK].isNaN()) { su = 0; continue }
            goz++
            if (q[o + Akis.GX].isNaN()) { kapali++; su++; uzun = max(uzun, su) } else su = 0
        }
        if (goz * Akis.KANAL < q.size * EN_AZ_GORUNEN) return
        iz[KAPALI_PAY] = kapali.toFloat() / goz
        iz[KAPALI_SURE] = uzun * Akis.ADIM / 1000f
    }

    /** Bileğin yatay yeriyle yatay bakışın bağıntısı. Yeterince görünmüyorsa -1. */
    private fun baglilik(q: FloatArray, bilek: Int): Float {
        var n = 0
        var a = 0f; var b = 0f; var aa = 0f; var bb = 0f; var ab = 0f
        for (o in q.indices step Akis.KANAL) {
            val x = q[o + Akis.GX]; val y = q[o + bilek]
            if (x.isNaN() || y.isNaN()) continue
            n++; a += x; b += y; aa += x * x; bb += y * y; ab += x * y
        }
        if (n * Akis.KANAL < q.size / 2) return -1f
        val va = aa - a * a / n; val vb = bb - b * b / n
        return if (va < 1e-3f || vb < 1e-3f) 0f else abs((ab - a * b / n) / sqrt(va * vb)).coerceAtMost(1f)
    }

    private fun duyu(l: List<FloatArray>, iz: FloatArray) {
        for (k in 0 until Duyu.BOY) {
            var t = 0f; var n = 0
            for (v in l) if (!v[k].isNaN()) { t += v[k]; n++ }
            if (n > 0 && n * 4 >= l.size) iz[DUYU + k] = t / n * (if (k in DERECE) 0.1f else if (k == Duyu.KARE) 1f / 30 else 1f)
        }
        // Yüzün yeterince görüldüğü saniyelerden kırpma sıklığı.
        val goren = l.filter { it[Duyu.KARE] >= EN_AZ_KARE && !it[Duyu.KIRPMA].isNaN() }
        if (goren.size >= 8) iz[KIRPMA] = goren.sumOf { it[Duyu.KIRPMA].toDouble() }.toFloat() * 60 / goren.size / 20
        l.map { it[Duyu.KAPALI_SURE] }.filter { !it.isNaN() }.maxOrNull()?.let { iz[KAPALI_SURE] = it }
        if (!iz[DUYU + Duyu.KAPALI_PAY].isNaN()) iz[KAPALI_PAY] = iz[DUYU + Duyu.KAPALI_PAY]
    }

    /** Birim boydaki satır özetlerinin ortalaması, yine birim boyda. Yoksa null. */
    fun gomu(l: List<FloatArray>): FloatArray? {
        if (l.isEmpty()) return null
        val o = FloatArray(l[0].size)
        for (g in l) for (k in o.indices) o[k] += g[k]
        val boy = sqrt(o.sumOf { (it * it).toDouble() }).toFloat()
        if (!(boy > 1e-6f)) return null
        for (k in o.indices) o[k] /= boy
        return o
    }

    // ---- Karşılaştırma ----

    /** Ölçünün benzerlikteki payı. Nesne ve ekran bilgisi katılmaz: onların kendi etiketçileri vardır, aynı kanıt iki kez sayılmasın. Duygu da katılmaz ([Duyu.duygu]). */
    val PAY = FloatArray(BOY) { k ->
        when {
            k in TELEFON_PAY until YOK_PAY -> 0f
            k < Hareket.ANLAMLI -> Gruplar.AGIRLIK[k]
            k < DUYU -> 0.6f
            Duyu.duygu(k - DUYU) || k - DUYU == Duyu.KARE || k - DUYU in Duyu.NESNE until Duyu.ISKELET || k - DUYU >= Duyu.YOK -> 0f
            else -> 0.4f
        }
    }
    /** Çok az oynamış ölçü küçük farkı büyütmesin. */
    private fun taban(k: Int) = if (k < Hareket.ANLAMLI) Davranis.TABAN[k] else if (k < DUYU) 0.1f else 0.08f

    /** Ölçünün ortancası ve yayılması. Yeterince bilinmiyorsa NaN. */
    fun dagilim(l: List<FloatArray>, k: Int): Pair<Float, Float> {
        val v = FloatArray(l.size); var n = 0
        for (iz in l) if (!iz[k].isNaN()) v[n++] = iz[k]
        if (n < 4) return Float.NaN to Float.NaN
        java.util.Arrays.sort(v, 0, n)
        val ust = v[(n * 0.9f).toInt().coerceAtMost(n - 1)]; val alt = v[(n * 0.1f).toInt()]
        return v[n / 2] to max(taban(k), (ust - alt) / 2.56f)
    }

    /** Ölçeklenmiş izlerin uzaklığı. Birinde bilinmeyen ölçü atlanır, kalanlar onun yerini doldurur. */
    fun uzaklik(a: FloatArray, b: FloatArray): Float {
        var t = 0f; var pay = 0f
        for (k in a.indices) {
            val u = a[k] - b[k]
            if (u.isNaN()) continue
            t += u * u; pay += PAY[k] * PAY[k]
        }
        return if (pay < EN_AZ_PAY) UZAK else sqrt(t / pay)
    }
    private const val EN_AZ_PAY = 4f
    /** Karşılaştırılamayan iki an. */
    const val UZAK = 8f
}

/** İzleri ortak ölçeğe getirir. Uzaklıklar yalnız aynı ölçekten geçen izler arasında anlamlıdır. */
class IzOlcegi(l: List<FloatArray>) {
    private val orta = FloatArray(AnIzi.BOY)
    private val birim = FloatArray(AnIzi.BOY)
    init { for (k in orta.indices) AnIzi.dagilim(l, k).let { orta[k] = it.first; birim[k] = it.second } }
    fun uygula(iz: FloatArray) = FloatArray(iz.size) { k -> if (AnIzi.PAY[k] == 0f) Float.NaN else ((iz[k] - orta[k]) / birim[k]).coerceIn(-4f, 4f) * AnIzi.PAY[k] }
}

/** Oturumun Duyu satırları, yalnız bellekte. Üç saat yaklaşık 7 MB. */
class DuyuTamponu {
    private val satirlar = ArrayList<Duyu.Satir>()
    val n: Int @Synchronized get() = satirlar.size
    @Synchronized fun ekle(s: Duyu.Satir) { if (satirlar.size < EN_COK && (satirlar.isEmpty() || s.z > satirlar[satirlar.size - 1].z)) satirlar.add(s) }
    /** [z0, z1) arasındaki satırlar. */
    @Synchronized fun aralik(z0: Long, z1: Long): List<Duyu.Satir> { val b = ilk(z0); val s = ilk(z1); return if (s <= b) emptyList() else ArrayList(satirlar.subList(b, s)) }
    private fun ilk(z: Long): Int {
        var a = 0; var b = satirlar.size
        while (a < b) { val o = (a + b) ushr 1; if (satirlar[o].z < z) a = o + 1 else b = o }
        return a
    }
    private companion object { const val EN_COK = 10_800 }
}

/** Etiketlenen an. b: akıştaki ilk satırı. bagli: önceki anla arasında kopukluk ya da yönerge sınırı yok. */
class EtiketAni(val b: Int, val z: Long, val iz: FloatArray, val gomu: FloatArray?, val bagli: Boolean, /** [AgGorusu.pencere]. */ val ag: FloatArray? = null, /** [FotoTanigi.olc]. */ val foto: FloatArray? = null) { val s: Int get() = b + Akis.PENCERE }

/**
 * Karar veren ağların saniyelik görüşü, o andaki hâliyle. Hareket modeli, derin ağ ve seyir etiketçi olarak oy verir, güvenlerini yanıtlar
 * ayarlar. Öğrenci oy vermez, çünkü etiketler ona gider: yalnız etiketle ayrı düştüğü an sorulsun diye durur. Tek iş parçacığı ekler.
 */
class AgGorusu {
    private var z = LongArray(256); private var v = FloatArray(256 * BOY); private var n = 0
    /** y: DikkatMotoru.yargi sırasıyla. Bu davranışa yabancı kalan ağın payı sıfırdır, görüşü alınmaz. */
    fun ekle(t: Long, y: FloatArray) {
        if (n > 0 && t < z[n - 1]) return
        if (n == z.size) { z = z.copyOf(n * 2); v = v.copyOf(v.size * 2) }
        z[n] = t; v[n * BOY] = if (y[8] > 0f) y[6] else Float.NaN; v[n * BOY + 1] = if (y[9] > 0f) y[2] else Float.NaN; v[n * BOY + 2] = if (y[10] > 0f) y[5] else Float.NaN
        v[n * BOY + OGRENCI] = if (y.size > 15) y[15] else Float.NaN; n++
    }
    /** [b, s) süresindeki ortalamalar; beş saniyeden az görüşü olan NaN. Hiçbiri yoksa null. */
    fun pencere(b: Long, s: Long): FloatArray? {
        var i = 0; var j = n; while (i < j) { val o = (i + j) / 2; if (z[o] < b) i = o + 1 else j = o }
        val t = FloatArray(BOY); val k = IntArray(BOY)
        while (i < n && z[i] < s) { for (q in 0 until BOY) v[i * BOY + q].let { if (it.isFinite()) { t[q] += it; k[q]++ } }; i++ }
        return if (k.all { it < 5 }) null else FloatArray(BOY) { if (k[it] < 5) Float.NaN else t[it] / k[it] }
    }
    companion object { const val BOY = 4; const val OGRENCI = 3
        private const val ESIK = 0.4f
        /** Ağların oyları ilgili etiketçilerin yerine yazılır. */
        fun oyla(ag: FloatArray?, oylar: FloatArray) { for (q in 0 until OGRENCI) { val l = ag?.get(q) ?: Float.NaN; oylar[Etiketci.AG + q] = if (l.isNaN()) l else if (l > ESIK) 1f else if (l < -ESIK) -1f else Etiketci.CEKIMSER } }
        /** Ağlar susturulmuş oylar. */
        fun agsiz(oylar: FloatArray) = oylar.copyOf().also { it.fill(Float.NaN, Etiketci.AG, Etiketci.AG + OGRENCI) }
        fun konusur(oylar: FloatArray) = (Etiketci.AG until Etiketci.AG + OGRENCI).any { !oylar[it].isNaN() }
    }
}

/** Kişinin olağan çalışması: ölçü başına ortanca ve yayılma. Odak yönergelerinden ve yanıtlarından, onlar azsa bütün oturumdan. */
class Olagan(l: List<FloatArray>) {
    private val orta = FloatArray(AnIzi.BOY)
    private val yayilma = FloatArray(AnIzi.BOY)
    init { for (k in orta.indices) AnIzi.dagilim(l, k).let { orta[k] = it.first; yayilma[k] = it.second } }
    /** Ölçünün olağandan uzaklığı, kişinin kendi yayılması cinsinden. Bilinmiyorsa NaN. */
    fun sapma(iz: FloatArray, k: Int) = (iz[k] - orta[k]) / yayilma[k]
}

/**
 * Bir ana bakıp dağılma ya da odak diyen, çoğu zaman susan küçük kural. Öğrenci ağdan bağımsızdır: onun tahminini hiçbir etiketçi görmez.
 *
 * Aynı görünüş iki sınıfta da olabilir: düşünen de dalan da boşluğa bakar, yazan da kalemle oynayan da elini oynatır. Bu yüzden etiketçi
 * yalnız belirgin sapmada konuşur, gerisinde çekimserdir. Sözünün ne kadar tuttuğunu [EtiketModeli] kullanıcının yanıtlarından öğrenir.
 * Eşikler (sapma birimi) ölçülerek değil, tutucu seçilmiştir: olağan çalışmanın onda dokuzu 1,3'ün altındadır.
 */
class Etiketci(
    val no: Int, val ad: String, val aile: Aile,
    /** Sınadığı davranışların yönergeleri, [Yonerge.no]. Etiketçi az sınandıysa bunlar istenir. */
    val yonergeler: List<Int>,
    /** Açık kanıt: tek başına da yeter. */
    val acik: Boolean = false,
    /** Başta varsayılan sözler, odakta ve dağılmada: {odak der, dağılma der} payları. Gerisi çekimserliktir. */
    val onOdak: FloatArray, val onDagilma: FloatArray,
    /** Dağılma lehine log-oran. [CEKIMSER]: konuşmaz. NaN: ölçüsü yok. null: benzerlikle çalışır, [Komsuluk] hesaplar. */
    private val kural: ((FloatArray, Olagan) -> Float)?,
) {
    /** Aynı aileden etiketçiler aynı şeyi görür, kanıtları toplanırken söndürülür. */
    enum class Aile { GOZ, BAS, EL, NESNE, EKRAN, KUME, GOMU, AG, FOTO }

    fun oy(iz: FloatArray, o: Olagan): Float = kural?.invoke(iz, o) ?: Float.NaN

    companion object {
        const val CEKIMSER = 0f
        const val DONUK = 0; const val KACAN = 1; const val KAPANMA = 2; const val SATIR = 3
        const val YONELIM = 4; const val COKME = 5; const val KIPIR = 6
        const val YAZMA = 7; const val YUZDE_EL = 8
        const val TELEFON = 9; const val ARAC = 10; const val EKRAN = 11
        const val KUME = 12; const val YAYMA = 13; const val OGRETMEN = 14; const val GOMU = 15
        /** Derin kümeleme. Kapalıdır, [EtiketModeli.derinAcik]. */
        const val DERIN = 16
        /** Karar veren ağlar: hareket modeli, derin ağ, seyir. [AgGorusu]. */
        const val AG = 17
        /** Kullanıcının fotoğraf etiketlerine benzerlik, [FotoTanigi]. */
        const val FOTO = 20

        /** Sapma eşiği aşınca konuşulur; ne kadar aşıldıysa o kadar güçlü, en çok 3. */
        private fun dagilma(sapma: Float, esik: Float) = if (sapma.isNaN()) Float.NaN else if (sapma < esik) CEKIMSER else (sapma - esik + 1).coerceAtMost(3f)
        /** Bilinenlerin ortalaması. */
        private fun ortalama(vararg x: Float): Float {
            var t = 0f; var n = 0
            for (v in x) if (!v.isNaN()) { t += v; n++ }
            return if (n == 0) Float.NaN else t / n
        }
        /** Bilinenlerin en büyüğü. */
        private fun enBuyuk(vararg x: Float): Float { var m = Float.NaN; for (v in x) if (!v.isNaN() && (m.isNaN() || v > m)) m = v; return m }

        // Başlangıç inançları zayıftır, yanıtlar değiştirir. Yalnız dağılma diyen, yalnız odak diyen, ikisini de diyen, açık kanıt.
        private val TEK_O = floatArrayOf(0.03f, 0.08f); private val TEK_D = floatArrayOf(0.03f, 0.30f)
        private val ODAK_O = floatArrayOf(0.45f, 0.03f); private val ODAK_D = floatArrayOf(0.18f, 0.03f)
        private val IKI_O = floatArrayOf(0.60f, 0.10f); private val IKI_D = floatArrayOf(0.18f, 0.50f)
        private val ACIK_O = floatArrayOf(0.02f, 0.01f); private val ACIK_D = floatArrayOf(0.02f, 0.20f)
        private val AG_O = floatArrayOf(0.50f, 0.15f); private val AG_D = floatArrayOf(0.25f, 0.40f)

        val HEPSI: List<Etiketci> = listOf(
            Etiketci(DONUK, "donuk bakış", Aile.GOZ, listOf(24, 25), onOdak = TEK_O, onDagilma = TEK_D) { iz, o ->
                dagilma(ortalama(o.sapma(iz, AnIzi.DURMA_UZUN), o.sapma(iz, AnIzi.DURMA_ORTA), -o.sapma(iz, AnIzi.BAKIS_YOLU)), 1.3f)
            },
            Etiketci(KACAN, "kaçan bakış", Aile.GOZ, listOf(21, 23), onOdak = TEK_O, onDagilma = TEK_D) { iz, o ->
                // Arada bir göz atmak dağılma değildir: süre en az dörtte bir ve kişinin olağanından belirgin çok.
                if (iz[AnIzi.DISARI_PAY] < 0.25f) CEKIMSER else dagilma(o.sapma(iz, AnIzi.DISARI_PAY), 1.5f)
            },
            Etiketci(KAPANMA, "kapanan göz", Aile.GOZ, listOf(29, 24), onOdak = TEK_O, onDagilma = TEK_D) { iz, o ->
                val kapali = enBuyuk(o.sapma(iz, AnIzi.KAPALI_SURE), o.sapma(iz, AnIzi.KAPALI_PAY))
                dagilma(ortalama(kapali, o.sapma(iz, AnIzi.KIRPMA), o.sapma(iz, AnIzi.orta(Akis.KAPAK))), 1.5f)
            },
            Etiketci(SATIR, "satır izleme", Aile.GOZ, listOf(2, 5), onOdak = ODAK_O, onDagilma = ODAK_D) { iz, o ->
                val adim = o.sapma(iz, AnIzi.KUCUK_ADIM)
                val durma = o.sapma(iz, AnIzi.DURMA_ORTA)
                if (adim.isNaN() || durma.isNaN()) Float.NaN
                else if (adim > 0f && durma < 0.5f && !(iz[AnIzi.DISARI_PAY] > 0.15f)) -(1 + adim).coerceAtMost(3f)
                else CEKIMSER
            },
            Etiketci(YONELIM, "başın yönü", Aile.BAS, listOf(21, 23, 28), onOdak = IKI_O, onDagilma = IKI_D) { iz, o ->
                val u = enBuyuk(abs(o.sapma(iz, AnIzi.orta(Akis.BX))), abs(o.sapma(iz, AnIzi.orta(Akis.BY))), abs(o.sapma(iz, AnIzi.duyu(Duyu.GOVDE))))
                if (u < 0.6f) -1f else dagilma(u, 2f)
            },
            Etiketci(COKME, "çökme", Aile.BAS, listOf(29, 24), onOdak = TEK_O, onDagilma = TEK_D) { iz, o ->
                // Boyun kısalır, baş öne düşer ya da yana yatar.
                dagilma(ortalama(-o.sapma(iz, AnIzi.orta(Akis.BOYUN)), o.sapma(iz, AnIzi.orta(Akis.BOYUN + 1)), abs(o.sapma(iz, AnIzi.orta(Akis.BOYUN + 2)))), 1.5f)
            },
            Etiketci(KIPIR, "kıpırdanma", Aile.BAS, listOf(27, 23), onOdak = TEK_O, onDagilma = TEK_D) { iz, o ->
                dagilma(ortalama(o.sapma(iz, AnIzi.BAS_YOLU), o.sapma(iz, AnIzi.oynama(Akis.PX)), o.sapma(iz, AnIzi.oynama(Akis.GOVDE))), 1.5f)
            },
            Etiketci(YAZMA, "yazan el", Aile.EL, listOf(3, 26), onOdak = ODAK_O, onDagilma = ODAK_D) { iz, o ->
                // Kalem tutmak yetmez: el ince oynamalı ya da bakış elle birlikte gitmeli.
                val kalem = enBuyuk(iz[AnIzi.el(0, Duyu.EL_KALEM)], iz[AnIzi.el(1, Duyu.EL_KALEM)])
                val ince = enBuyuk(o.sapma(iz, AnIzi.el(0, Duyu.EL_INCE)), o.sapma(iz, AnIzi.el(1, Duyu.EL_INCE)))
                val bag = iz[AnIzi.EL_BAGI]
                val yazar = if (kalem.isNaN()) bag > 0.5f else kalem > 0.5f && (ince > 0f || bag > 0.35f)
                if (kalem.isNaN() && bag.isNaN()) Float.NaN else if (yazar) -2f else CEKIMSER
            },
            Etiketci(YUZDE_EL, "yüze dayalı el", Aile.EL, listOf(10, 24), onOdak = TEK_O, onDagilma = TEK_D) { iz, o ->
                // Eline yaslanıp çalışılır da: bakış da durgunsa sayılır.
                val el = enBuyuk(-o.sapma(iz, AnIzi.orta(Akis.EL)), -o.sapma(iz, AnIzi.el(0, Duyu.EL_YUZ)), -o.sapma(iz, AnIzi.el(1, Duyu.EL_YUZ)))
                val durgun = ortalama(o.sapma(iz, AnIzi.DURMA_UZUN), o.sapma(iz, AnIzi.DURMA_ORTA))
                if (el.isNaN() || durgun.isNaN()) Float.NaN else if (el > 1f) dagilma(durgun, 1f) else CEKIMSER
            },
            Etiketci(TELEFON, "elde telefon", Aile.NESNE, listOf(22), acik = true, onOdak = ACIK_O, onDagilma = ACIK_D) { iz, _ ->
                val t = enBuyuk(iz[AnIzi.TELEFON_PAY], iz[AnIzi.nesne(0)])
                if (t.isNaN()) Float.NaN else if (t > 0.4f) 3f else CEKIMSER
            },
            Etiketci(ARAC, "kitap, klavye", Aile.NESNE, listOf(2, 6), onOdak = ODAK_O, onDagilma = ODAK_D) { iz, o ->
                // Kitabın masada durması çalışıldığını göstermez: bakış da çalışma yerinde olmalı, donmuş olmamalı.
                val a = enBuyuk(iz[AnIzi.nesne(1)], iz[AnIzi.nesne(2)], iz[AnIzi.nesne(3)])
                val calisir = a > 0.5f && iz[AnIzi.DISARI_PAY] < 0.15f && o.sapma(iz, AnIzi.DURMA_UZUN) < 1f
                if (a.isNaN()) Float.NaN else if (calisir) -1f else CEKIMSER
            },
            Etiketci(EKRAN, "açık uygulama", Aile.EKRAN, listOf(5, 6), acik = true, onOdak = floatArrayOf(0.30f, 0.01f), onDagilma = floatArrayOf(0.12f, 0.20f)) { iz, _ ->
                val oyala = iz[AnIzi.duyu(Duyu.OYALAYAN)]; val calis = iz[AnIzi.duyu(Duyu.CALISMA_EKRANI)]
                if (oyala.isNaN() && calis.isNaN()) Float.NaN else if (oyala > 0.5f) 3f else if (calis > 0.6f) -1f else CEKIMSER
            },
            Etiketci(KUME, "ayrışan küme", Aile.KUME, emptyList(), onOdak = IKI_O, onDagilma = IKI_D, kural = null),
            Etiketci(YAYMA, "komşuluk yayması", Aile.KUME, emptyList(), onOdak = IKI_O, onDagilma = IKI_D, kural = null),
            Etiketci(OGRETMEN, "doğrusal öğretmen", Aile.KUME, emptyList(), onOdak = IKI_O, onDagilma = IKI_D, kural = null),
            Etiketci(GOMU, "görüntü komşuluğu", Aile.GOMU, emptyList(), onOdak = IKI_O, onDagilma = IKI_D, kural = null),
            Etiketci(DERIN, "derin küme", Aile.GOMU, emptyList(), onOdak = IKI_O, onDagilma = IKI_D, kural = null),
            Etiketci(AG, "hareket modeli", Aile.AG, emptyList(), onOdak = AG_O, onDagilma = AG_D, kural = null),
            Etiketci(AG + 1, "derin ağ", Aile.AG, emptyList(), onOdak = AG_O, onDagilma = AG_D, kural = null),
            Etiketci(AG + 2, "seyir", Aile.AG, emptyList(), onOdak = AG_O, onDagilma = AG_D, kural = null),
            Etiketci(FOTO, "fotoğrafa benzerlik", Aile.FOTO, emptyList(), onOdak = IKI_O, onDagilma = IKI_D, kural = null),
        )
        val ADET = HEPSI.size
        /** Dosyadaki etiketçi sayısı: ağlar yokken, fotoğraf yokken, bugün. Eskide olmayan NaN ya da başlangıç inancıdır. */
        fun adetUygun(n: Int) = n == AG || n == FOTO || n == ADET
    }
}

/** Kullanıcının onayladığı an. olay: aynı bölümden ya da yanıttan gelen anların ortak numarası. agirlik: olayın ağırlığı. */
class OnayliAn(val iz: FloatArray, val gomu: FloatArray?, val olay: Int, val dagilma: Boolean, val agirlik: Float)

/**
 * Benzerlikle çalışan etiketçiler. Onaylı anlar (yönerge, yanıt, eski oturumlar) ve onaysız anlar birlikte gruplanır.
 *
 * Kümeler başta kabadır; içinde iki sınıftan da onaylı olay bulunan küme ayrışana dek bölünür. Yayma, onayı benzerlik ağında komşudan
 * komşuya taşır. Öğretmen, yalnız onaylı anlardan kurulan düzenli doğrusal yargıdır. Yöntem [OzGruplama]'nınkidir (A17); ek olarak her
 * onaylı an, kendi olayı dışarıda bırakılarak da yargılanır: etiketçinin isabeti kendi gördüğü yanıttan ölçülmesin.
 *
 * Hesap ağdaki an sayısının karesiyle büyür, sayı sınırlıdır ([EN_COK_ONAYLI], [EN_COK_SERBEST]); gerisi en yakınlarından değer alır.
 */
class Komsuluk(private val onayli: List<OnayliAn>, private val serbest: List<EtiketAni>, /** Dağılmanın olağan sıklığı. */ private val oncelik: Float) {
    /** Serbest anın dağılma olasılığı ya da puanı, verilen sırayla. NaN: söylenemez. */
    val pKume = bos(serbest.size); val pYayma = bos(serbest.size); val ogretmen = bos(serbest.size); val gomuPuani = bos(serbest.size)
    /** Onaylı anların aynı değerleri, kendi olayları dışarıdayken. Seyreltilen an NaN kalır. */
    val onKume = bos(onayli.size); val onYayma = bos(onayli.size); val onOgretmen = bos(onayli.size); val onGomu = bos(onayli.size)
    /** Hiçbir komşusuna benzemeyen an. */
    val uc = BooleanArray(serbest.size)
    /** Anın kümesi ve kümenin serbest anlardaki payı. Belirsiz: tanığı az ya da karışık. merkezde: kümenin içine yakınlığı, büyük olan temsilcidir. */
    val kume = IntArray(serbest.size) { -1 }; val kumePayi = FloatArray(serbest.size)
    val kumeBelirsiz = BooleanArray(serbest.size); val merkezde = FloatArray(serbest.size)

    // Ağdaki düğümler: önce onaylılar (o), sonra serbestler (u).
    private val oSira = seyrelt(onayli.size, EN_COK_ONAYLI); private val uSira = seyrelt(serbest.size, EN_COK_SERBEST)
    private val o = oSira.map { onayli[it] }
    private val m = oSira.size
    private val n = m + uSira.size
    private val olcek = IzOlcegi(o.map { it.iz } + uSira.map { serbest[it].iz })
    private val z = Array(n) { olcek.uygula(if (it < m) o[it].iz else serbest[uSira[it - m]].iz) }
    private val d = Array(n) { FloatArray(n) }
    private val olaylar: List<List<Int>> = o.indices.groupBy { o[it].olay }.values.toList()
    /** Onaylı anın sözü: olayının payı, sınıfının toplamına göre. */
    private val soz = FloatArray(m)
    /** Olayın dışarıda bırakıldığı kat. Aynı olay hep aynı kattadır, iki sınıf katlara eşit dağılır. */
    private val kat = HashMap<Int, Int>()
    /** Serbest anın ağdaki yeri: ağdaysa kendisi, değilse en yakın dört düğüm. */
    private val yakinlar = Array(serbest.size) { IntArray(0) }
    /** İki sınıftan da en az iki olay var. Yoksa bu etiketçiler susar. */
    val yeter: Boolean = n >= EN_AZ && listOf(true, false).all { c -> olaylar.count { o[it[0]].dagilma == c } >= 2 }

    init {
        if (n >= EN_AZ && serbest.isNotEmpty()) {
            for (i in 0 until n) for (j in 0 until i) { val q = AnIzi.uzaklik(z[i], z[j]); d[i][j] = q; d[j][i] = q }
            sozleriKur(); yerlestir(); kumele()
            if (yeter) { yay(); ogret(); gomule() }
        }
    }

    private fun bos(n: Int) = FloatArray(n) { Float.NaN }
    /** Eşit aralıkla seçilen yerler. */
    private fun seyrelt(n: Int, enCok: Int) = IntArray(min(n, enCok)) { if (n <= enCok) it else (it.toLong() * n / enCok).toInt() }
    private fun sinif(i: Int) = if (o[i].dagilma) 1 else 0

    private fun sozleriKur() {
        val top = FloatArray(2)
        for (l in olaylar) top[sinif(l[0])] += o[l[0]].agirlik
        for (l in olaylar) for (i in l) soz[i] = o[i].agirlik / l.size / top[sinif(i)]
        for (c in 0..1) olaylar.filter { sinif(it[0]) == c }.forEachIndexed { i, l -> kat[o[l[0]].olay] = i % KAT }
    }
    private fun kati(i: Int) = kat[o[i].olay]!!

    private fun yerlestir() {
        for ((q, i) in uSira.withIndex()) yakinlar[i] = intArrayOf(m + q)
        for (i in serbest.indices) if (yakinlar[i].isEmpty()) {
            val a = olcek.uygula(serbest[i].iz)
            yakinlar[i] = enKucukler(FloatArray(n) { AnIzi.uzaklik(a, z[it]) }, 4) { true }
        }
    }

    /** En küçük k değerin yeri, küçükten büyüğe. */
    private fun enKucukler(f: FloatArray, k: Int, uygun: (Int) -> Boolean): IntArray {
        val en = IntArray(k); var s = 0
        for (i in f.indices) {
            if (!uygun(i) || s == k && f[i] >= f[en[s - 1]]) continue
            var y = if (s < k) s++ else s - 1
            while (y > 0 && f[en[y - 1]] > f[i]) { en[y] = en[y - 1]; y-- }
            en[y] = i
        }
        return en.copyOf(s)
    }

    // ---- Küme ----

    /** Kümenin dağılma olasılığı. haric: sayılmayan olay. İkiden az olay varsa NaN. */
    private fun olasilik(l: List<Int>, haric: Int? = null): Float {
        var a = 1e-4f; var b = 1e-4f
        val gorulen = HashSet<Int>()
        for (i in l) if (i < m && o[i].olay != haric) {
            gorulen.add(o[i].olay)
            if (o[i].dagilma) b += soz[i] * oncelik else a += soz[i] * (1 - oncelik)
        }
        return if (gorulen.size < 2) Float.NaN else b / (a + b)
    }
    /** İki sınıftan da en az iki olay aynı kümede. */
    private fun karisik(l: List<Int>) = listOf(true, false).all { c -> l.filter { it < m && o[it].dagilma == c }.map { o[it].olay }.distinct().size >= 2 }

    private fun kumele() {
        val yaprak = ArrayList<List<Int>>()
        fun bol(l: List<Int>, derinlik: Int) {
            val k = if (derinlik >= 6 || l.size < 24 || !karisik(l)) null else Kume.kur(l.size, IntArray(l.size), { i, j -> d[l[i]][l[j]] }, enAzYeni = 2, enCok = 2)
            val a = k?.let { q -> (0 until q.sayi).map { g -> q.uyeler(g).map { l[it] } }.filter { it.isNotEmpty() } }
            if (a == null || a.size < 2) yaprak.add(l) else for (q in a) bol(q, derinlik + 1)
        }
        val kaba = Kume.kur(n, IntArray(n), { i, j -> d[i][j] }, enAzYeni = 4, enCok = 6) ?: return
        for (g in 0 until kaba.sayi) kaba.uyeler(g).let { if (it.isNotEmpty()) bol(it, 0) }

        val at = IntArray(n); val icte = FloatArray(n)
        val p = FloatArray(yaprak.size); val belirsiz = BooleanArray(yaprak.size)
        for ((k, l) in yaprak.withIndex()) {
            p[k] = olasilik(l); belirsiz[k] = p[k].isNaN() || p[k] in 0.25f..0.75f || karisik(l)
            for (i in l) {
                at[i] = k
                var t = 0f; for (j in l) t += d[i][j]
                icte[i] = -t / l.size
                if (yeter && i < m) onKume[oSira[i]] = olasilik(l, o[i].olay)
            }
        }
        // Uç: en yakın beş anına uzaklığı, olağan anınkinden belirgin çok.
        val yak = FloatArray(n) { i -> val e = enKucukler(d[i], 5) { it != i }; var t = 0f; for (j in e) t += d[i][j]; t / e.size }
        val olagan = yak.copyOf().also { it.sort() }[n / 2]
        for (i in serbest.indices) {
            val j = yakinlar[i][0]; val k = at[j]
            kume[i] = k; kumeBelirsiz[i] = belirsiz[k]; merkezde[i] = icte[j]
            kumePayi[i] = yaprak[k].count { it >= m }.toFloat() / uSira.size
            if (yeter) pKume[i] = p[k]
            uc[i] = yakinlar[i].size == 1 && yak[j] > UC_KATI * olagan
        }
    }

    // ---- Yayma ----

    private fun yay() {
        // Aynı olayın anları birbirinin kopyasıdır, komşu sayılmaz.
        val komsu = Array(n) { i -> enKucukler(d[i], KOMSU) { j -> j != i && !(i < m && j < m && o[i].olay == o[j].olay) } }
        val birim = FloatArray(n) { i -> (komsu[i].lastOrNull()?.let { d[i][it] } ?: 1f).coerceAtLeast(1e-3f) }
        val bag = Array(n) { HashMap<Int, Float>() }
        for (i in 0 until n) for (j in komsu[i]) { val a = exp(-d[i][j] * d[i][j] / (birim[i] * birim[j])); bag[i][j] = a; bag[j][i] = a }
        val derece = FloatArray(n) { bag[it].values.sum().coerceAtLeast(1e-9f) }
        val hedef = Array(n) { bag[it].keys.toIntArray() }
        val guc = Array(n) { i -> FloatArray(hedef[i].size) { q -> bag[i][hedef[i][q]]!! / sqrt(derece[i] * derece[hedef[i][q]]) } }
        /** haric: kaynak sayılmayan onaylı an. */
        fun kos(haric: (Int) -> Boolean): FloatArray {
            val kaynak = Array(2) { c -> FloatArray(n) { if (it < m && sinif(it) == c && !haric(it)) soz[it] else 0f } }
            var y = kaynak
            repeat(TUR) {
                val e = y
                y = Array(2) { c -> FloatArray(n) { i -> var t = 0f; for (q in hedef[i].indices) t += guc[i][q] * e[c][hedef[i][q]]; 0.9f * t + 0.1f * kaynak[c][i] } }
            }
            return FloatArray(n) { val a = y[0][it] * (1 - oncelik); val b = y[1][it] * oncelik; if (a + b <= 1e-12f) Float.NaN else b / (a + b) }
        }
        val p = kos { false }
        for (i in serbest.indices) pYayma[i] = ortalama(yakinlar[i], p)
        for (k in 0 until KAT) { val q = kos { kati(it) == k }; for (i in 0 until m) if (kati(i) == k) onYayma[oSira[i]] = q[i] }
    }
    private fun ortalama(l: IntArray, p: FloatArray): Float {
        var t = 0f; var k = 0
        for (i in l) if (!p[i].isNaN()) { t += p[i]; k++ }
        return if (k == 0) Float.NaN else t / k
    }

    // ---- Öğretmen ----

    private fun ogret() {
        val w = dogrusal(o.indices.toList()) ?: return
        for (i in serbest.indices) ogretmen[i] = puan(w, if (yakinlar[i].size == 1) z[yakinlar[i][0]] else olcek.uygula(serbest[i].iz))
        for (k in 0 until KAT) { val q = dogrusal(o.indices.filter { kati(it) != k }) ?: continue; for (i in 0 until m) if (kati(i) == k) onOgretmen[oSira[i]] = puan(q, z[i]) }
    }
    private fun puan(w: FloatArray, x: FloatArray): Float { var t = w[AnIzi.BOY]; for (k in x.indices) if (!x[k].isNaN()) t += w[k] * x[k]; return t }

    /** Sınıf dengeli, düzenli lojistik bağlanım. Rastgelelik yoktur. Tek sınıf varsa null. */
    private fun dogrusal(l: List<Int>): FloatArray? {
        val top = FloatArray(2); for (i in l) top[sinif(i)] += soz[i]
        if (top[0] <= 0f || top[1] <= 0f) return null
        val w = FloatArray(AnIzi.BOY + 1); val h = FloatArray(w.size); val g = FloatArray(w.size)
        repeat(ADIM) {
            g.fill(0f)
            for (i in l) {
                val x = z[i]; val y = sinif(i)
                val e = (OdakModeli.sigmoid(puan(w, x)) - y) * 0.5f * soz[i] / top[y]
                for (k in x.indices) if (!x[k].isNaN()) g[k] += e * x[k]
                g[AnIzi.BOY] += e
            }
            for (k in w.indices) { val a = g[k] + if (k < AnIzi.BOY) CEZA * w[k] else 0f; h[k] = 0.9f * h[k] - HIZ * a; w[k] += h[k] }
        }
        return w
    }

    // ---- Görüntü omurgasının özeti ----

    /** En yakın üç odak ve dağılma olayına benzerliğin farkı. Hiçbirine yakın değilse NaN. */
    private fun gomule() {
        val gorulen = olaylar.filter { l -> l.any { o[it].gomu != null } }
        if ((0..1).any { c -> gorulen.count { sinif(it[0]) == c } < 2 }) return
        fun yakin(g: FloatArray, c: Int, haric: Int?): Float {
            val l = gorulen.filter { sinif(it[0]) == c && o[it[0]].olay != haric }.map { q -> q.maxOf { i -> o[i].gomu?.let { benzerlik(g, it) } ?: -1f } }
            return if (l.isEmpty()) Float.NaN else l.sortedDescending().take(3).average().toFloat()
        }
        fun puan(g: FloatArray, haric: Int?): Float { val a = yakin(g, 0, haric); val b = yakin(g, 1, haric); return if (max(a, b) < EN_AZ_BENZERLIK) Float.NaN else (b - a) * GOMU_EGIM }
        for (i in serbest.indices) serbest[i].gomu?.let { gomuPuani[i] = puan(it, null) }
        for (i in 0 until m) o[i].gomu?.let { onGomu[oSira[i]] = puan(it, o[i].olay) }
    }

    companion object {
        const val EN_COK_ONAYLI = 160; const val EN_COK_SERBEST = 320
        private const val EN_AZ = 12; private const val KOMSU = 10; private const val TUR = 40; private const val KAT = 5
        private const val ADIM = 120; private const val HIZ = 0.03f; private const val CEZA = 0.05f
        private const val UC_KATI = 1.7f; private const val EN_AZ_BENZERLIK = 0.3f; private const val GOMU_EGIM = 10f
        fun benzerlik(a: FloatArray, b: FloatArray): Float { var t = 0f; for (k in 0 until min(a.size, b.size)) t += a[k] * b[k]; return t }
    }
}

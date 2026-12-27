package com.tarikbulbul.cinar.cekirdek

import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/** Kişinin kendi olağan değerleri. Öğrenme süresinden çıkar. */
class Taban(
    val disari: Float = 0.05f,
    val gecis: Float = 3f,
    val dagilma: Float = 5f,
    val hareket: Float = 2f,           // başın yarım saniyelik adımlarla hızı. 0: bilinmiyor
    val kapali: Float = 0.03f,
    val kirpma: Float = 12f,
    val telefon: Float = 0f,
    val boyut: Float = 0f,
    val yuzYok: Float = 0f,
    val kapaliEsik: Float = 0.6f,
    val oynama: Float = 0f,            // bakışın saniyeden saniyeye yer değiştirmesi, derece
    val basPay: Float = 0f,            // ölçümün ne kadarı baş yönünden geldi
    val kapak: FloatArray? = null,     // göz kapağının bakış yüksekliğine göre olağan inikliği
) {
    /**
     * Gözün kapalı sayıldığı sınır. Kitaba bakınca kapak da iner. Sabit sınır, okuyan kişiyi gözü kapalı sayardı.
     * y: bakışın yüksekliği, ham açı. O yükseklik hiç öğrenilmediyse kapağın genel inişi kullanılır.
     */
    fun esik(y: Float): Float {
        val o = kapak?.let { Kapak.deger(it, y) } ?: Float.NaN
        val e = if (o.isNaN()) minOf(0.10f + 0.014f * max(0f, -10f - y), 0.44f) + 0.30f else o + 0.22f
        return max(kapaliEsik, e).coerceAtMost(0.84f)
    }

    fun kapakla(y: FloatArray) = kur(dizi(), Kapak.birlestir(listOfNotNull(kapak, y)))

    fun yaz() = dizi().joinToString(" ")
    private fun dizi() = listOf(disari, gecis, dagilma, hareket, kapali, kirpma, telefon, boyut, yuzYok, kapaliEsik, oynama, basPay)

    fun karistir(y: Taban, oran: Float): Taban {
        val a = dizi(); val b = y.dizi()
        // 10: bakışın, 3: başın hareketi. 0 ise bu ölçüm henüz yapılmamıştır.
        return kur(List(a.size) { if (a[it] == 0f && (it == 10 || it == 3)) b[it] else a[it] * (1 - oran) + b[it] * oran }, Kapak.birlestir(listOfNotNull(kapak, y.kapak)))
    }

    companion object {
        /** Baş hareketinin ölçüsü değişti. Eski kayıttaki değer bilinmiyor sayılır, ilk öğrenmede yerine yenisi gelir. */
        fun hareketiSil(m: String): String = m.trim().split(' ').let { p -> if (p.size == 12) p.toMutableList().also { it[3] = "0" }.joinToString(" ") else m }

        fun oku(m: String): Taban? {
            val p = m.trim().split(' ').mapNotNull { it.toFloatOrNull() }
            return if (p.size == 12) kur(p) else null
        }

        private fun kur(p: List<Float>, kapak: FloatArray? = null) = Taban(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10], p[11], kapak)
    }
}

/** Göz kapağı eğrisi: bakışın on derecelik her dilimi için ortanca iniklik. Ölçülmeyen dilim -1. */
object Kapak {
    const val ADET = 8
    private const val Y0 = -60f; private const val ADIM = 10f

    private fun dilim(y: Float) = ((y - Y0) / ADIM).toInt().coerceIn(0, ADET - 1)

    fun kur(ys: FloatArray, kapali: FloatArray, enAz: Int = 40): FloatArray? {
        val g = Array(ADET) { ArrayList<Float>() }
        for (i in ys.indices) g[dilim(ys[i])].add(kapali[i])
        val e = FloatArray(ADET) { if (g[it].size < enAz) -1f else g[it].sorted()[g[it].size / 2] }
        return if (e.all { it < 0 }) null else e
    }

    fun deger(e: FloatArray, y: Float): Float {
        val k = ((y - Y0) / ADIM - 0.5f).coerceIn(0f, ADET - 1f)
        val a = k.toInt(); val b = minOf(a + 1, ADET - 1); val p = k - a
        return when {
            e[a] >= 0 && e[b] >= 0 -> e[a] * (1 - p) + e[b] * p
            e[a] >= 0 && p < 0.75f -> e[a]
            // Daha aşağı bakış hiç ölçülmediyse üstteki dilimin açık kapağı ona uygulanmaz. Aşağı inildikçe kapak da iner.
            e[b] >= 0 && p > 0.75f -> e[b]
            else -> Float.NaN
        }
    }

    /** Ölçümlerin en inik olanı geçerlidir. */
    fun birlestir(l: List<FloatArray>): FloatArray? = if (l.isEmpty()) null else FloatArray(ADET) { i -> l.maxOf { it[i] } }
}

/**
 * Bakış akışından saniyelik ölçümler, onlardan da dalgınlık belirtileri çıkarır.
 *
 * Kurallar:
 *  - Kısa süre başka yere bakmak dalgınlık değildir. Yukarı bakışa daha uzun pay verilir,
 *    çünkü insan düşünürken ya da hatırlarken gözünü yukarı kaçırır.
 *  - Bir sese ya da harekete dönüp bakmak dalgınlık değildir. Bakış payı içinde geri dönerse hiç sayılmaz.
 *  - Dikkat tamponu (AttenD yöntemi): alan dışına bakınca boşalır, alana dönünce dolar.
 *  - Göz görünmüyorsa (yandan görünüş, tablet kenarda) aynı kurallar başın yönüyle işler.
 *  - Baş öne eğilip yüz kaybolduysa kişi yazıyor ya da okuyor sayılır.
 */
class Belirtiler(var bolge: AlanKumesi, private val etkin: BooleanArray, private val bakisPayi: Float, private val dusunmePayi: Float, private val tamponSuresi: Float) {

    private class Saniye(
        val yuz: Boolean, val disari: Float, val gecis: Int, val x: Float, val y: Float,
        val hareket: Float, val kapali: Float, val kirpma: Int, val telefon: Boolean, val donuk: Float,
        val oynama: Float, val uygulama: Boolean, val bas: Boolean, val goz: Boolean,
    )

    private val sonlar = ArrayDeque<Saniye>()
    var tampon = 1f
        private set
    var konum = Konum.ICERIDE
        private set
    /** Alan dışında en son nereye bakıldı. */
    var sonDisari = Konum.YANDA
        private set
    /** Yüz görünmüyor ama kişi öne eğilmiş: yazıyor ya da kâğıttan okuyor. */
    var egik = false
        private set

    /** Örneklerden öğrenen kare modeli ve son görülen vücut duruşu. Model yoksa kararı yalnız harita verir. */
    var ogrenilen: KareModeli? = null
    var vucut: FloatArray? = null

    // Oturuştan gelen kayma, göz ve baş uzayı için ayrı.
    val kx = FloatArray(2); val ky = FloatArray(2)

    /** Bu karede hangi uzay kullanılır. Ölçülemiyorsa -1. */
    fun uzay(b: Bakis?): Int = when {
        b == null -> -1
        b.gozVar && etkin[Uzay.GOZ] && bolge.varMi(Uzay.GOZ) -> Uzay.GOZ
        b.bas != null && etkin[Uzay.BAS] && bolge.varMi(Uzay.BAS) -> Uzay.BAS
        else -> -1
    }

    private var sonGoz = -10_000L

    /** Bakışın alan dışında kaldığı süre. */
    fun disariSuresi(t: Long): Long = if (disariBasi < 0) 0 else t - disariBasi

    private var disariBasi = -1L
    private var sayildi = false
    private var oncekiX = Float.NaN; private var oncekiY = 0f; private var oncekiBas = false
    private var nGoz = 0; private var nBas = 0; private var nKonum = 0; private var sonUzay = -1
    private var hamX = 0f; private var hamY = 0f
    private var yuzKaybi = -1L
    private var sonT = -1L
    private var sonIyi: Bakis? = null
    private val sonKonumlar = ArrayDeque<Konum>()
    private var gozKapali = false
    private var kapaliBasi = 0L

    private var n = 0; private var nYuz = 0; private var topX = 0f; private var topY = 0f
    private var topDisari = 0f; private var topHareket = 0f; private var nHareket = 0; private var nKapali = 0
    private class BasIzi(val t: Long, val x: Float, val y: Float, val goz: Boolean)
    private val basIzi = ArrayDeque<BasIzi>()
    private var gecisler = 0; private var kirpmalar = 0; private var topDonuk = 0f

    fun kare(t: Long, bakis: Bakis?, taban: Taban) {
        val u = uzay(bakis)
        val b = if (u < 0) null else bakis
        val dt = if (sonT < 0) 0.125f else ((t - sonT) / 1000f).coerceIn(0.02f, 1f)
        sonT = t
        n++
        if (b == null) {
            if (yuzKaybi < 0) yuzKaybi = t
            val s = (t - yuzKaybi) / 1000f
            val son = sonIyi
            val disarida = konum != Konum.ICERIDE && disariBasi >= 0
            egik = son != null && !disarida &&
                ((son.gozVar && son.y - ky[Uzay.GOZ] < bolge.ortaY - 6f) || son.kafaY < -18f || taban.yuzYok > 0.15f)
            val donuk = when {
                // Yüz, alan dışına bakarken kayboldu. Kişi hâlâ öteki yöne dönük.
                disarida -> (((t - disariBasi) / 1000f - bakisPayi) / 4f).coerceIn(0f, 1f)
                s < 3f || egik -> 0f
                s > 20f -> 0.4f
                else -> 0f
            }
            topDonuk += donuk
            return
        }
        yuzKaybi = -1; egik = false
        nYuz++
        if (u == Uzay.GOZ) sonGoz = t
        // Göz arada bir seçiliyorsa ölçüm göz haritasında kalır. İki harita arasında gidip gelinmez.
        else if (t - sonGoz < 1500) return

        // Göz kapanması ve kırpma
        val kapaliMi = u == Uzay.GOZ && b.kapali > taban.esik(b.y)
        if (u == Uzay.GOZ) nGoz++
        if (kapaliMi) {
            nKapali++
            if (!gozKapali) kapaliBasi = t
        } else if (gozKapali && t - kapaliBasi < 600) kirpmalar++
        gozKapali = kapaliMi

        // Baş hareketi hep yarım saniyelik adımla ölçülür. Kareden kareye ölçülseydi, tablet ısınıp kare hızı
        // düşünce kişi daha durgun görünür, dalgınlık kaçardı.
        basIzi.addLast(BasIzi(t, b.kafaX, b.kafaY, b.gozVar))
        while (basIzi.size > 1 && t - basIzi[1].t >= HAREKET_ADIMI) basIzi.removeFirst()
        basIzi.first().let { o ->
            if (t - o.t in HAREKET_ADIMI..HAREKET_ADIMI * 2 && o.goz == b.gozVar) { topHareket += hypot(b.kafaX - o.x, b.kafaY - o.y) * 1000f / (t - o.t); nHareket++ }
        }
        sonIyi = b
        if (kapaliMi) return                       // kapalı gözün bakışı ölçülmez

        val x = Uzay.x(u, b) - kx[u]; val y = Uzay.y(u, b) - ky[u]
        nKonum++
        if (u == Uzay.BAS) nBas++
        if (u != sonUzay) { sonKonumlar.clear(); sonUzay = u }
        hamX += x; hamY += y
        // Dağılma, bakılan alanın ortasına göre ölçülür. Tabletten kitaba geçmek dağılma sayılmaz.
        val yer = bolge.enYakin(u, x, y).enYakinAda(x, y)
        topX += x - yer.ortaX; topY += y - yer.ortaY

        // Tek karelik sıçramayı ele: son üç karenin çoğunluğu.
        sonKonumlar.addLast(yargi(u, b, x, y, dt))
        if (sonKonumlar.size > 3) sonKonumlar.removeFirst()
        val yeni = sonKonumlar.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
        if (yeni != Konum.ICERIDE && konum == Konum.ICERIDE) { disariBasi = t; sayildi = false }
        if (yeni == Konum.ICERIDE) disariBasi = -1
        if (disariBasi >= 0 && !sayildi && t - disariBasi >= 700) { sayildi = true; gecisler++ }
        konum = yeni
        if (yeni != Konum.ICERIDE) sonDisari = yeni

        if (disariBasi >= 0) {
            val pay = if (konum == Konum.USTTE) dusunmePayi else bakisPayi
            val s = (t - disariBasi) / 1000f
            val w = if (konum == Konum.ALTTA) 0.4f else 1f
            topDisari += w * ((s - pay) / 4f).coerceIn(0f, 1f)
        }
    }

    /** Benzer örneği varsa öğrenen model, yoksa bakış haritası karar verir. */
    private var yargiPuani = 0f
    private fun yargi(u: Int, b: Bakis, x: Float, y: Float, dt: Float): Konum {
        val h = bolge.konum(u, x, y)
        val z = Kare.kur(u, b, kx, ky, vucut)
        val m = ogrenilen
        if (m == null || z == null) { yargiPuani = 0f; return h }
        // Tek kare titrer. Yargı, yaklaşık son bir saniyenin karelerinden çıkar.
        yargiPuani += (m.puan(z) - yargiPuani) * (1f - kotlin.math.exp(-dt / 0.8f))
        return if (yargiPuani < -KareModeli.PAY) Konum.ICERIDE else if (yargiPuani < KareModeli.PAY) h else if (h != Konum.ICERIDE) h else bolge.disKonum(u, y)
    }

    /** Her saniye bir kez. telefon: kişinin üzerinde telefon görülüyor mu. */
    fun saniyeBitir(telefon: Boolean, uygulama: Boolean = false) {
        val m = max(1, nYuz)
        val acikN = max(1, nKonum)
        val basAgir = nBas * 2 > nKonum
        val disari = if (nYuz > 0) topDisari / acikN else 0f
        val gorunen = nKonum
        val ox = hamX / acikN; val oy = hamY / acikN
        val oynama = if (gorunen > 0 && !oncekiX.isNaN() && oncekiBas == basAgir) hypot(ox - oncekiX, oy - oncekiY) else -1f
        if (gorunen > 0) { oncekiX = ox; oncekiY = oy; oncekiBas = basAgir } else oncekiX = Float.NaN
        val donuk = if (n > 0) topDonuk / n else 0f
        sonlar.addLast(
            Saniye(
                yuz = nYuz * 2 >= max(1, n), disari = disari.coerceIn(0f, 1f), gecis = gecisler,
                x = topX / acikN, y = topY / acikN, hareket = topHareket / max(1, nHareket),
                kapali = nKapali.toFloat() / max(1, nGoz), kirpma = kirpmalar, telefon = telefon, donuk = donuk,
                oynama = oynama, uygulama = uygulama, bas = basAgir, goz = nGoz > 0,
            ),
        )
        while (sonlar.size > 180) sonlar.removeFirst()
        val kotu = max(disari, donuk)
        tampon = if (kotu > 0.05f) max(0f, tampon - kotu / tamponSuresi)
        else kotlin.math.min(1f, tampon + 1f / (tamponSuresi * 0.6f))
        sayaclariSil()
    }

    /** Bu saniye değerlendirilmez: oturuş değişiyor ya da biri geldi. */
    fun saniyeAtla() = sayaclariSil()

    private fun sayaclariSil() {
        n = 0; nYuz = 0; topX = 0f; topY = 0f; topDisari = 0f; topHareket = 0f; nHareket = 0; hamX = 0f; hamY = 0f
        nKapali = 0; gecisler = 0; kirpmalar = 0; topDonuk = 0f; nGoz = 0; nBas = 0; nKonum = 0
    }

    val doluluk: Int get() = sonlar.size

    fun tamponuDoldur() { tampon = 1f }

    fun temizle() {
        sonlar.clear(); yargiPuani = 0f; tampon = 1f; konum = Konum.ICERIDE; disariBasi = -1; yuzKaybi = -1
        sonKonumlar.clear(); sonUzay = -1; sonIyi = null; basIzi.clear(); sonT = -1; gozKapali = false; egik = false; oncekiX = Float.NaN
        sayaclariSil()
    }

    /** Taban çıkarılmamış ölçümler. Sıra: OdakModeli ile aynı. */
    fun ham(): FloatArray {
        val s60 = sonlar.takeLast(60); val s120 = sonlar.takeLast(120); val s20 = sonlar.takeLast(20)
        fun ort(l: List<Saniye>, f: (Saniye) -> Float) = if (l.isEmpty()) 0f else l.sumOf { f(it).toDouble() }.toFloat() / l.size
        val gorunen = s60.filter { it.yuz }
        val basPay = if (gorunen.isEmpty()) 0f else gorunen.count { it.bas }.toFloat() / gorunen.size
        // Göz ve baş uzayının ölçeği farklıdır. Yayılma, ağır basan uzayın saniyelerinden ölçülür.
        val yuzlu = gorunen.filter { it.bas == basPay > 0.5f }
        val mx = ort(yuzlu) { it.x }; val my = ort(yuzlu) { it.y }
        val dag = if (yuzlu.size < 10) 0f else sqrt(ort(yuzlu) { (it.x - mx) * (it.x - mx) + (it.y - my) * (it.y - my) })
        val y120 = s120.filter { it.yuz }; val g120 = s120.filter { it.goz }
        val dk = max(20, y120.size) / 60f
        val oynayan = yuzlu.filter { it.oynama >= 0 }
        return floatArrayOf(
            ort(s60) { it.disari },
            1f - tampon,
            s120.sumOf { it.gecis } / dk,
            dag,
            ort(yuzlu) { it.hareket },
            if (g120.size < 20) 0f else ort(g120) { it.kapali },
            if (g120.size < 20) 0f else g120.sumOf { it.kirpma } / (g120.size / 60f),
            ort(s20) { if (it.telefon) 1f else 0f },
            ort(s60) { it.donuk },
            if (oynayan.size < 30) -1f else ort(oynayan) { it.oynama },
            ort(s20) { if (it.uygulama) 1f else 0f },
            basPay,
        )
    }

    val yuzYokOrani: Float
        get() = if (sonlar.isEmpty()) 0f else sonlar.count { !it.yuz }.toFloat() / sonlar.size

    companion object {
        private const val HAREKET_ADIMI = 480L

        /** Ham ölçümü kişinin olağanına göre 0-2 arası belirtiye çevirir. 0: olağan, 2: çok belirgin. */
        fun olcekle(h: FloatArray, t: Taban, telefonAcik: Boolean): FloatArray {
            // Öğrenmede göz, şimdi baş ölçülüyorsa yayılma ve hareket karşılaştırılamaz.
            val ayni = kotlin.math.abs(h[11] - t.basPay) < 0.5f
            return floatArrayOf(
            ((h[0] - t.disari) / 0.35f).coerceIn(0f, 2f),
            (h[1] * 2f).coerceIn(0f, 2f),
            ((h[2] - 1.3f * t.gecis - 1f) / max(3f, t.gecis)).coerceIn(0f, 2f),
            if (!ayni) 0f else (ln(max(1f, h[3]) / max(2.5f, t.dagilma)) / 0.7f).coerceIn(0f, 2f),
            if (!ayni || t.hareket <= 0f) 0f else (ln((h[4] + 1f) / (t.hareket + 1f)) / 0.8f).coerceIn(0f, 2f),
            ((h[5] - t.kapali - 0.05f) / 0.15f).coerceIn(0f, 2f),
            (ln((h[6] + 5f) / (t.kirpma + 5f)) / 0.7f).coerceIn(0f, 2f),
            if (!telefonAcik || t.telefon > 0.2f) 0f else (h[7] / 0.5f).coerceIn(0f, 2f),
            (h[8] / 0.4f).coerceIn(0f, 2f),
            if (!ayni || t.oynama <= 0f || h[9] < 0f) 0f else (ln((t.oynama + 0.3f) / (h[9] + 0.3f)) / 0.6f - 0.4f).coerceIn(0f, 2f),
            (h[10] / 0.5f).coerceIn(0f, 2f),
            )
        }
    }
}

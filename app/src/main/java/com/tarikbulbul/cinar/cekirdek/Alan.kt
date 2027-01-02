package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.sqrt

/** Bakış iki ayrı uzayda ölçülür. Göz görünüyorsa GOZ, görünmüyorsa BAS kullanılır. */
object Uzay {
    const val GOZ = 0
    const val BAS = 1
    // Baş yönü daha geniş açılara çıkar ve daha kaba ölçülür. Aynı haritaya sığması için küçültülür.
    const val BAS_X = 0.7f
    const val BAS_Y = 0.9f

    fun x(u: Int, b: Bakis) = if (u == GOZ) b.x else b.bas!!.sagaSola * BAS_X
    fun y(u: Int, b: Bakis) = if (u == GOZ) b.y else b.bas!!.yukariAsagi * BAS_Y
}

/** İşin bakış alanlarından biri: tablet, defter, bilgisayar. Göz ve baş haritası ayrı durur. */
class Alan(val id: Int, val ad: String, val goz: Bolge?, val bas: Bolge?, val taban: Taban) {
    fun bolge(u: Int) = if (u == Uzay.GOZ) goz else bas
    fun degistir(u: Int, b: Bolge?) = if (u == Uzay.GOZ) Alan(id, ad, b, bas, taban) else Alan(id, ad, goz, b, taban)
    fun tabanla(t: Taban) = Alan(id, ad, goz, bas, t)

    fun yaz(): String = listOf(goz?.yaz() ?: "-", bas?.yaz() ?: "-", taban.yaz()).joinToString("\n")

    companion object {
        fun oku(id: Int, ad: String, metin: String): Alan? {
            val p = metin.split('\n')
            if (p.size < 3) return null
            val g = Bolge.oku(p[0]); val b = Bolge.oku(p[1])
            if (g == null && b == null) return null
            return Alan(id, ad, g, b, Taban.oku(p[2]) ?: return null)
        }
    }
}

/**
 * Tabletin kişiyi gördüğü bir açı: önde, solda, sağda. Her açının haritaları ayrı ve kalıcıdır.
 * govde: o açıda omuzların kameraya göre yönü.
 */
class Yerlesim(
    val id: Int, val ad: String, val govde: Float, eski: List<Alan> = emptyList(),
    /** Bu açıda öğrenilen her şey. */
    val hafiza: Hafiza = Hafiza.tohum(eski),
    ortak: () -> List<Alan> = { emptyList() },
    ortakKareler: () -> List<FloatArray> = { emptyList() },
    /** Optimize edilmiş konum: kareler birincil konumun ölçüsüne çevrilir, [id] ve [hafiza] birincil konumundur. */
    val esleme: Esleme? = null,
    /** Kamera açıları listesindeki numara. */
    val konum: Int = id,
) {
    /** Aynı açıda başka işlerde öğrenilen yerler. Oraya bakmak dağılma değildir. */
    val ortak: List<Alan> by lazy(ortak)
    /** Aynı açıda başka işlerin ileri eğitiminde kabul edilen kareler. */
    val ortakKareler: List<FloatArray> by lazy(ortakKareler)
}

/** Bir işte geçerli bütün bakış alanları. Birinden ötekine geçmek dalgınlık değildir. */
class AlanKumesi(val alanlar: List<Alan>, private val yasak: List<Bolge?> = listOf(null, null)) {
    private val haritalar = arrayOf(alanlar.mapNotNull { it.goz }, alanlar.mapNotNull { it.bas })
    private val enUst = FloatArray(2) { u -> haritalar[u].maxOfOrNull { it.ust } ?: 0f }

    fun haritalar(u: Int): List<Bolge> = haritalar[u]
    fun varMi(u: Int) = haritalar[u].isNotEmpty()

    /** En yüksekteki alanın ortası. */
    val ortaY: Float = haritalar[Uzay.GOZ].maxOfOrNull { it.ortaY } ?: -12f

    /** Alanların en hoşgörülü olağan değerleri. */
    val taban: Taban = if (alanlar.isEmpty()) Taban() else (alanlar.filter { it.taban.boyut > 0f }.ifEmpty { alanlar }).map { it.taban }.let { l ->
        Taban(
            disari = l.maxOf { it.disari }, gecis = l.maxOf { it.gecis }, dagilma = l.maxOf { it.dagilma },
            hareket = l.maxOf { it.hareket }, kapali = l.maxOf { it.kapali }, kirpma = l.maxOf { it.kirpma },
            telefon = l.maxOf { it.telefon }, boyut = l.map { it.boyut }.average().toFloat(),
            yuzYok = l.maxOf { it.yuzYok }, kapaliEsik = l.maxOf { it.kapaliEsik }, oynama = l.minOf { it.oynama },
            basPay = l.map { it.basPay }.average().toFloat(),
            kapak = Kapak.birlestir(l.mapNotNull { it.kapak }),
        )
    }

    fun konum(u: Int, x: Float, y: Float): Konum {
        val h = haritalar[u]
        if (h.isEmpty()) return Konum.ICERIDE
        // Dağılma örneğinde bakılan yer, çalışma yeri olarak öğrenilmediyse hiçbir payla içeride sayılmaz.
        val yok = yasak[u]?.maskede(x, y) == true && h.none { it.maskede(x, y) }
        if (!yok && h.any { it.konum(x, y) == Konum.ICERIDE }) return Konum.ICERIDE
        if (y > enUst[u]) return Konum.USTTE
        val k = h.minByOrNull { it.uzaklik(x, y) }!!.konum(x, y)
        return if (k == Konum.USTTE || k == Konum.ICERIDE) Konum.YANDA else k
    }

    /** Haritanın içinde kalan ama dağılma olduğu öğrenilen bakışın adı. */
    fun disKonum(u: Int, y: Float) = if (y > enUst[u]) Konum.USTTE else Konum.YANDA

    fun maskede(u: Int, x: Float, y: Float) = haritalar[u].any { it.maskede(x, y) }

    /** Noktanın ait olduğu ya da en yakın olduğu alan. */
    fun enYakin(u: Int, x: Float, y: Float): Bolge = haritalar[u].minByOrNull { yakinlik(it, x, y) }!!

    companion object {
        fun yakinlik(b: Bolge, x: Float, y: Float) = b.enYakinAda(x, y).let { it.uzaklik(x, y) * 10 + abs(x - it.ortaX) + abs(y - it.ortaY) }
    }
}

/**
 * Oturuş değişince bütün bakış açıları birlikte kayar. Yeni bakışların haritası bilinen alanların
 * üstünde gezdirilir, en iyi oturduğu yer kaymayı verir.
 */
object Hizalama {
    /** uyum: 0-1, iki haritanın örtüşmesi (Bhattacharyya). */
    class Sonuc(val x: Float, val y: Float, val uyum: Float)

    fun bul(haritalar: List<Bolge>, xs: FloatArray, ys: FloatArray, merkezX: Float, merkezY: Float, genisX: Int = 7, genisY: Int = 5): Sonuc {
        val n = Bolge.SUTUN * Bolge.SATIR
        val yeni = Bolge.histogram(FloatArray(xs.size) { xs[it] - merkezX }, FloatArray(ys.size) { ys[it] - merkezY })
        val eski = FloatArray(n)
        for (b in haritalar) for (i in 0 until n) eski[i] = maxOf(eski[i], b.yogunluk[i])
        val koku = FloatArray(n) { sqrt(eski[it]) }; val yk = FloatArray(n) { sqrt(yeni[it]) }
        var iyi = -1f; var ix = 0; var iy = 0; var ham = 0f
        for (dy in -genisY..genisY) for (dx in -genisX..genisX) {
            var t = 0f
            for (s in maxOf(0, -dy) until minOf(Bolge.SATIR, Bolge.SATIR - dy)) {
                val a = s * Bolge.SUTUN; val b = (s + dy) * Bolge.SUTUN
                for (k in maxOf(0, -dx) until minOf(Bolge.SUTUN, Bolge.SUTUN - dx)) t += koku[a + k] * yk[b + k + dx]
            }
            // Küçük kayma büyük kaymadan daha olasıdır.
            val p = t - 0.012f * sqrt((dx * dx + dy * dy).toFloat())
            if (p > iyi) { iyi = p; ix = dx; iy = dy; ham = t }
        }
        return Sonuc(merkezX + ix * Bolge.ADIM, merkezY + iy * Bolge.ADIM, ham)
    }
}

/** Beş noktalı göz ayarı. Ekrandaki yer ile bakış açısı arasındaki doğruyu bulur. */
object GozAyari {
    /** Noktalar ekran oranı (0-1, sol üst köşe 0,0) ve o noktaya bakarken ölçülen açı. Sonuç: [sol, sağ, alt, üst] ya da null. */
    fun ekranKenarlari(u: FloatArray, v: FloatArray, x: FloatArray, y: FloatArray): FloatArray? {
        val a = dogru(u, x) ?: return null
        val b = dogru(v, y) ?: return null
        // Kişinin sağı görüntünün soludur: x sağa gidince azalır. y aşağı gidince azalır.
        if (a[1] !in -70f..-6f || b[1] !in -60f..-4f) return null
        if (a[2] > maxOf(5f, -a[1] * 0.25f) || b[2] > maxOf(5f, -b[1] * 0.35f)) return null
        return floatArrayOf(a[0] + a[1], a[0], b[0] + b[1], b[0])
    }

    /** [başlangıç, eğim, ortalama hata] */
    private fun dogru(u: FloatArray, x: FloatArray): FloatArray? {
        val n = u.size
        if (n < 4) return null
        val mu = u.average().toFloat(); val mx = x.average().toFloat()
        var p = 0f; var q = 0f
        for (i in 0 until n) { p += (u[i] - mu) * (x[i] - mx); q += (u[i] - mu) * (u[i] - mu) }
        if (q < 0.05f) return null
        val e = p / q; val b = mx - e * mu
        var h = 0f
        for (i in 0 until n) h += (x[i] - b - e * u[i]) * (x[i] - b - e * u[i])
        return floatArrayOf(b, e, sqrt(h / n))
    }
}

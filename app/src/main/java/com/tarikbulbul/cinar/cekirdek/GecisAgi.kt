package com.tarikbulbul.cinar.cekirdek

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Geçiş ağı: davranışın sürekliliğini etiketsiz öğrenen yinelemeli kodlayıcı. Yapısı Seyir'in GRU'suyla aynıdır, ağırlıkları
 * başlangıç modelinden gelir, hece arşiviyle sürdürülür ([GecisAlistirma]). İki işi vardır: sonraki heceleri tahmin etmek ve
 * iki parçanın gerçekten ardışık olup olmadığını ayırmak. Tahminin yanılması şaşkınlıktır: davranış alışılmış sırasından çıkmıştır.
 *
 * bas: tahmin ve ardışıklık başları. Sıfırken tahmin "aynen sürer" demektir. olcek: ölçü başına olağan yanılma.
 * gordu: alıştırmada okunan günler. Bir yanıtın günü burada varsa ağ o yanıtla sınanmaz.
 */
class GecisAgi(val ag: Seyir, val bas: FloatArray, val olcek: FloatArray, var sOrta: Float, var sYay: Float, val gordu: MutableSet<Long> = HashSet()) {
    fun kopya() = GecisAgi(Seyir(ag.w.copyOf()), bas.copyOf(), olcek.copyOf(), sOrta, sYay, HashSet(gordu))
    val saglam: Boolean get() = ag.w.all { it.isFinite() } && bas.all { it.isFinite() } && olcek.all { it > 0f } && sOrta.isFinite() && sYay > 0f

    /** Son hece x ve ondan sonraki durum h'den bir tahmin. uzak: sonraki 30 saniyenin ortalaması, değilse sonraki hece. */
    internal fun tahmin(x: FloatArray, h: FloatArray, uzak: Boolean, o: FloatArray) {
        val b = if (uzak) TAHMIN else 0
        for (k in 0 until D) { var t = x[k] * (1 + bas[b + k]) + bas[b + D + D * H + k]; val w = b + D + k * H; for (j in 0 until H) t += bas[w + j] * h[j]; o[k] = t }
    }

    /** Ardışıklık puanı. h: birinci parçanın sonundaki durum, p: ikinci parçanın tek başına okunmuş izi. */
    internal fun ardisik(h: FloatArray, p: FloatArray, u: FloatArray, v: FloatArray): Float {
        var t = bas[O_C]
        for (r in 0 until R) { var a = 0f; var b = 0f; for (j in 0 until H) { a += bas[O_U + r * H + j] * h[j]; b += bas[O_V + r * H + j] * p[j] }; u[r] = a; v[r] = b; t += a * b }
        return t
    }

    /** Yanılmanın ölçekli büyüklüğü, tek hece. */
    internal fun yanilma(gercek: FloatArray, tahmin: FloatArray): Float {
        var t = 0f; for (k in OLCULEN) { val q = abs(gercek[k] - tahmin[k]) / olcek[k]; t += if (q < 1) q * q / 2 else q - 0.5f }
        return ln(t / OLCULEN.size + 0.05f)
    }

    internal fun yaz(c: DataOutputStream) {
        for (i in 0 until Seyir.O_A) c.writeFloat(ag.w[i]); for (x in bas) c.writeFloat(x); for (x in olcek) c.writeFloat(x)
        c.writeFloat(sOrta); c.writeFloat(sYay); c.writeInt(gordu.size); for (g in gordu) c.writeLong(g)
    }

    companion object {
        internal const val D = Hece.D; internal const val H = Seyir.H
        /** Ardışıklığı sınanan parça ve uzak tahminin boyu: 32 saniye. */
        const val PARCA = 8
        internal const val R = 8
        internal const val TAHMIN = 2 * D + D * H; internal const val O_U = 2 * TAHMIN; internal const val O_V = O_U + R * H; internal const val O_C = O_V + R * H
        internal const val BAS = O_C + 1
        /** Şaşkınlığa giren ölçüler: görünürlük payları davranış değil ölçüm koşuludur. */
        internal val OLCULEN = (0 until D).filter { it != Hece.GOZ_VAR && it != Hece.VUCUT_VAR && it != Hece.EKRAN }.toIntArray()

        /** Alıştırma görmemiş ağ. agirlik: başlangıç modelinin yinelemeli bölümü. */
        fun kur(agirlik: FloatArray, tohum: Int): GecisAgi {
            val r = java.util.Random(tohum * 131L + 7); val b = FloatArray(BAS); for (i in O_U until O_C) b[i] = r.nextGaussian().toFloat() * sqrt(1f / H)
            return GecisAgi(Seyir(agirlik.copyOf()), b, FloatArray(D) { if (Hece.surekli(it)) 0.6f else 0.25f }, -0.7f, 0.8f)
        }

        internal fun oku(c: DataInputStream): GecisAgi {
            fun f() = c.readFloat().also { require(it.isFinite()) }
            val w = FloatArray(Seyir.BOY); for (i in 0 until Seyir.O_A) w[i] = f()
            val a = GecisAgi(Seyir(w), FloatArray(BAS) { f() }, FloatArray(D) { f() }, f(), f()); val n = c.readInt(); require(n in 0..100_000); repeat(n) { a.gordu.add(c.readLong()) }
            require(a.saglam); return a
        }
    }
}

/**
 * Bir dizinin geçiş ağındaki izi. Bir kez okunur, her anın özetleri oradan çıkar. e'nci anın özetleri yalnız e'den önceki
 * hecelerden gelir: sonraki heceler değişse de geçmişin özetleri değişmez.
 */
class GecisIzi(private val a: GecisAgi, private val x: List<FloatArray>, alan: Seyir.Alan, private val parca: Seyir.Alan) {
    private val n = x.size
    private val h: Array<FloatArray>; private val th: Array<FloatArray>; private val tx: Array<FloatArray>
    /** Hece başına şaşkınlık, kişinin olağanına göre. İlk heceler tahmin edilmez: 0. */
    val saskin = FloatArray(n)
    private val ts = FloatArray(n + 1); private val dv = FloatArray(n + 1) { Float.NaN }
    private val u = FloatArray(GecisAgi.R); private val v = FloatArray(GecisAgi.R)

    init {
        a.ag.durumlar(x, alan); h = Array(n + 1) { alan.h[it].copyOf() }
        th = Array(n + 1) { FloatArray(H) }; tx = Array(n + 1) { FloatArray(KANAL.size) }; val t = FloatArray(GecisAgi.D)
        for (i in 0 until n) {
            for (k in 0 until H) th[i + 1][k] = th[i][k] + h[i + 1][k]; for (k in KANAL.indices) tx[i + 1][k] = tx[i][k] + x[i][KANAL[k]]
            if (i >= GecisAgi.PARCA) { a.tahmin(x[i - 1], h[i], false, t); saskin[i] = ((a.yanilma(x[i], t) - a.sOrta) / a.sYay).coerceIn(-3f, 4f) }
            ts[i + 1] = ts[i] + saskin[i]
        }
    }

    /** e'de biten parça, öncesinin gerçekten devamı mı: 1 devamı, 0 kopuk. */
    fun devam(e: Int): Float { val b = e - GecisAgi.PARCA; if (b < GecisAgi.PARCA) return 0.5f
        if (dv[e].isNaN()) { a.ag.durumlar(x.subList(b, e), parca); dv[e] = OdakModeli.sigmoid(a.ardisik(h[b], parca.h[GecisAgi.PARCA], u, v)) }
        return dv[e] }

    /** e'den önceki 10 dakikanın çok ölçekli özetleri: son 30 saniye ile 3 dakikanın, 3 dakika ile 10 dakikanın farkı. */
    fun ozellik(e: Int): FloatArray {
        val f = FloatArray(BOY); var o = 0; val b = max(0, e - Seyir.UZUN_T); val b1 = max(b, e - GecisAgi.PARCA); val b2 = max(b, e - Seyir.EN_COK_T)
        fun ort(t: Array<FloatArray>, i: Int, k: Int) = (t[e][k] - t[i][k]) / (e - i)
        fun sas(i: Int) = (ts[e] - ts[i]) / (e - i)
        for ((t, m) in arrayOf(tx to KANAL.size, th to H)) for (k in 0 until m) { val q = ort(t, b2, k); f[o++] = ort(t, b1, k) - q; f[o++] = q - ort(t, b, k) }
        val s = sas(b); f[o++] = sas(b1); f[o++] = sas(b1) - s; f[o++] = sas(b2) - s; var en = -3f; for (i in max(b, e - 15) until e) en = max(en, saskin[i]); f[o++] = en - s
        f[o++] = devam(e); var t = 0f; for (p in 0 until 5) t += devam(e - p * GecisAgi.PARCA); f[o++] = t / 5
        f[o] = (min(e, Seyir.UZUN_T) - Seyir.EN_COK_T) / (Seyir.UZUN_T - Seyir.EN_COK_T).toFloat()
        return f
    }

    companion object {
        private const val H = Seyir.H
        private val KANAL = intArrayOf(Hece.GX, Hece.GY, Hece.BAKIS_YAY, Hece.BAKIS_HIZ, Hece.BX, Hece.BY, Hece.BAS_HIZ, Hece.BOYUN, Hece.ONE, Hece.EL, Hece.BILEK_HIZ, Hece.KAPAK, Hece.GOVDE, Hece.DISARI, Hece.KAPALI, Hece.YOK)
        val BOY = 2 * KANAL.size + 2 * H + 7
    }
}

package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Derin ağ: genişleyen aralıklı zamansal evrişim (TCN). 24 saniyelik davranışı uçtan uca okur. Elle hesaplanan girdileri bakışın ve başın hızı ile kullanıcının fotoğraflarına benzerliktir. Yanlarında zengin ölçüler durur: ifade, eller, nesneler, görüntü özeti ([AgDuyu]).
 *
 * Giriş 60 adım × 55 kanal. Bir giriş evrişimi, aralıkları 1-2-4-8 olan dört artıklı evrişim, ardından iki özet: ortalama
 * (davranışın geneli) ve en büyük (bir iki saniyelik kısa belirti). En büyük özet olmasa nadir ve kısa belirti ortalamada erirdi.
 * İki çıkışı vardır: dağılma puanı ve kendini denetleyen öğrenme için kapatılan adımların tahmini. Yaklaşık 15 bin ağırlık.
 *
 * Göz, yüz ve vücut noktalarını hazır MediaPipe ağları bulur. Bu ağ onların çıktısından yalnız bu kişinin davranışını öğrenir.
 * Hesap Kotlin'dedir, ek kitaplık ve internet istemez.
 */
class Ag(val w: FloatArray) {
    /** Bir örneğin ara değerleri. Her iş parçacığı kendi alanını kullanır. */
    class Alan {
        internal val h = Array(KAT + 1) { FloatArray(H * T) }; internal val a = Array(KAT + 1) { FloatArray(H * T) }
        internal val dh = FloatArray(H * T); internal val da = FloatArray(H * T)
        val ozet = FloatArray(2 * H); internal val enYer = IntArray(H)
        internal val kapi = FloatArray(2 * H); internal val g1 = FloatArray(G); internal val g2 = FloatArray(G)
        internal val cik = FloatArray(K * T); internal val dcik = FloatArray(K * T)
    }

    private fun govde(x: FloatArray, s: Alan) {
        evris(x, K, w, O_GIR, B_GIR, 1, s.h[0]); etkin(s.h[0], s.a[0])
        for (k in 0 until KAT) { evris(s.a[k], H, w, oKat(k), B_KAT, ARALIK[k], s.h[k + 1]); etkin(s.h[k + 1], s.a[k + 1]); val q = s.a[k + 1]; val p = s.a[k]; for (i in q.indices) q[i] += p[i] }
        val q = s.a[KAT]
        for (c in 0 until H) { var t = 0f; var e = -Float.MAX_VALUE; var y = 0; val o = c * T; for (i in 0 until T) { val v = q[o + i]; t += v; if (v > e) { e = v; y = i } }; s.ozet[c] = t / T; s.ozet[H + c] = e * EN; s.enYer[c] = y }
    }

    /** Dağılma lehine ham puan. s.ozet: davranışın ağdaki izi. */
    fun puan(x: FloatArray, s: Alan): Float { govde(x, s); s.kapi.fill(1f); return bas(s) }

    private fun bas(s: Alan): Float {
        var t = w[O_SON + G]
        for (g in 0 until G) { var v = w[O_ARA + G * 2 * H + g]; val o = O_ARA + g * 2 * H; for (c in 0 until 2 * H) v += w[o + c] * s.ozet[c] * s.kapi[c]; s.g1[g] = v; s.g2[g] = if (v > 0) v else v * SIZ; t += w[O_SON + g] * s.g2[g] }
        return t
    }

    /** Bir örneğin eğimini g'ye ekler. Dönüş: ham puan. birakma: özetin rastgele kapatılan payı. agirlik: örneğin ağırlığı. */
    fun ogren(x: FloatArray, y: Float, agirlik: Float, g: FloatArray, s: Alan, r: Random, birakma: Float): Float {
        govde(x, s)
        for (c in s.kapi.indices) s.kapi[c] = if (birakma > 0f && r.nextFloat() < birakma) 0f else 1f / (1f - birakma)
        val p = bas(s); val e = (OdakModeli.sigmoid(p) - y) * agirlik
        val dz = FloatArray(2 * H)
        g[O_SON + G] += e
        for (k in 0 until G) { g[O_SON + k] += e * s.g2[k]; val d = e * w[O_SON + k] * if (s.g1[k] > 0) 1f else SIZ; g[O_ARA + G * 2 * H + k] += d
            val o = O_ARA + k * 2 * H; for (c in 0 until 2 * H) { val q = s.kapi[c]; if (q != 0f) { g[o + c] += d * s.ozet[c] * q; dz[c] += d * w[o + c] * q } } }
        s.da.fill(0f)
        for (c in 0 until H) { val o = c * T; val m = dz[c] / T; for (i in 0 until T) s.da[o + i] = m; s.da[o + s.enYer[c]] += dz[H + c] * EN }
        geri(x, g, s)
        return p
    }

    /**
     * Kendini denetleyen öğrenme: girişin bazı adımları kapatılır, ağ çevresine bakıp onları tahmin eder. Etiket istemez.
     * x: kapatılmış giriş, tam: aslı, maske: tahmin edilecek yerler. Dönüş: ortalama yanılma.
     */
    fun tamamla(x: FloatArray, tam: FloatArray, maske: BooleanArray, g: FloatArray?, s: Alan): Float {
        govde(x, s); val q = s.a[KAT]; val c = s.cik
        var n = 0; for (i in 0 until OLCU * T) if (maske[i]) n++
        if (n == 0) return 0f
        var kayip = 0f; s.dcik.fill(0f)
        for (k in 0 until OLCU) { val o = k * T; for (i in 0 until T) c[o + i] = w[O_TAM + OLCU * H + k]
            for (h in 0 until H) { val a = w[O_TAM + k * H + h]; val u = h * T; for (i in 0 until T) c[o + i] += a * q[u + i] }
            for (i in 0 until T) if (maske[o + i]) { val d = c[o + i] - tam[o + i]; kayip += if (abs(d) < 1f) 0.5f * d * d else abs(d) - 0.5f; s.dcik[o + i] = d.coerceIn(-1f, 1f) / n } }
        if (g != null) {
            s.da.fill(0f)
            for (k in 0 until OLCU) { val o = k * T; var b = 0f; for (i in 0 until T) b += s.dcik[o + i]; g[O_TAM + OLCU * H + k] += b
                for (h in 0 until H) { val u = h * T; var t = 0f; val a = w[O_TAM + k * H + h]; for (i in 0 until T) { t += s.dcik[o + i] * q[u + i]; s.da[u + i] += a * s.dcik[o + i] }; g[O_TAM + k * H + h] += t } }
            geri(x, g, s)
        }
        return kayip / n
    }

    /** s.da: son katın çıktısına göre eğim. */
    private fun geri(x: FloatArray, g: FloatArray, s: Alan) {
        for (k in KAT - 1 downTo 0) {
            val h = s.h[k + 1]; for (i in h.indices) s.dh[i] = s.da[i] * if (h[i] > 0) 1f else SIZ
            // Artıklı bağ: eğim hem evrişimden geçer hem olduğu gibi iner.
            geriEvris(s.a[k], H, w, oKat(k), B_KAT, ARALIK[k], s.dh, g, s.da)
        }
        val h = s.h[0]; for (i in h.indices) s.dh[i] = s.da[i] * if (h[i] > 0) 1f else SIZ
        geriEvris(x, K, w, O_GIR, B_GIR, 1, s.dh, g, null)
    }

    companion object {
        const val T = 60
        /** Akışın yirmi ölçüsü. Son üçü 0 ya da 1. */
        const val OLCU = Akis.KANAL
        /** İlk hız kanalı. Ondan önce ölçüler ve iki bilgi durur: göz görünüyor mu, vücut görünüyor mu. */
        const val HIZ = OLCU + 2
        /** Hızı ayrıca verilen ölçüler: bakışın ve başın iki yönü. Ağ, iki adımın mutlak farkını az örnekle kendi öğrenemiyor. */
        const val HIZLI = 4
        /** Adımın, kullanıcının dağılma ve odak fotoğraflarına benzerliği, 0-1. Fotoğraf yoksa 0. */
        const val FOTO = HIZ + HIZLI
        /** Zengin ölçüler, [AgDuyu]. Olağan ya da bilinmiyorsa 0. Ağırlıkları sıfırdan başlar: öğrenilene dek karara etkileri yoktur. */
        const val ZENGIN = FOTO + 2
        const val K = ZENGIN + AgDuyu.ADET
        const val H = 24
        private const val G = 16; private const val KAT = 4; private const val B_GIR = 5; private const val B_KAT = 3; private const val SIZ = 0.1f; private const val EN = 0.5f
        private val ARALIK = intArrayOf(1, 2, 4, 8)
        private const val O_GIR = 0; private const val N_GIR = K * H * B_GIR + H; private const val N_KAT = H * H * B_KAT + H
        private fun oKat(k: Int) = N_GIR + k * N_KAT
        /** Buradan sonrası karar başıdır. Öncesi davranışı okur. */
        const val O_ARA = N_GIR + KAT * N_KAT
        private const val O_SON = O_ARA + G * 2 * H + G; private const val O_TAM = O_SON + G + 1
        const val BOY = O_TAM + OLCU * H + OLCU

        /** Zengin, fotoğraf ya da hız kanalları yokken eğitilmiş ağırlıklar. Yeni kanalların ağırlığı sıfırdır, ağ eskisiyle aynı kararı verir. */
        fun eskiden(w: FloatArray): FloatArray? { val e = intArrayOf(ZENGIN, FOTO, HIZ).firstOrNull { w.size == BOY - (K - it) * H * B_GIR } ?: return null; val y = FloatArray(BOY)
            for (h in 0 until H) System.arraycopy(w, h * e * B_GIR, y, h * K * B_GIR, e * B_GIR)
            System.arraycopy(w, H * e * B_GIR, y, H * K * B_GIR, w.size - H * e * B_GIR); return y }

        fun kur(tohum: Int): Ag {
            val r = java.util.Random(tohum.toLong()); val w = FloatArray(BOY)
            fun doldur(b: Int, n: Int, s: Float) { for (i in b until b + n) w[i] = r.nextGaussian().toFloat() * s }
            // Fotoğraf kanallarının başlangıcı ayrı kaynaktan gelir: fotoğrafsız eğitim, bu kanallar yokkenki eğitimin aynısıdır.
            val olc = sqrt(2f / (FOTO * B_GIR)); val f = java.util.Random(tohum * 31L + 3)
            for (h in 0 until H) { val o = O_GIR + h * K * B_GIR; doldur(o, FOTO * B_GIR, olc); for (i in o + FOTO * B_GIR until o + ZENGIN * B_GIR) w[i] = f.nextGaussian().toFloat() * olc }
            // Artıklı katlar küçük başlar: ağ önce sığ davranır, derinliği gerektikçe kullanır.
            for (k in 0 until KAT) doldur(oKat(k), H * H * B_KAT, sqrt(2f / (H * B_KAT)) * 0.5f)
            basiKur(w, tohum); doldur(O_TAM, OLCU * H, 0.1f)
            return Ag(w)
        }

        /** Karar başını baştan kurar, davranışı okuyan katlar kalır. */
        fun basiKur(w: FloatArray, tohum: Int) {
            val r = java.util.Random(tohum * 31L + 7)
            for (i in O_ARA until O_TAM) w[i] = 0f
            for (i in O_ARA until O_ARA + G * 2 * H) w[i] = r.nextGaussian().toFloat() * sqrt(1f / (2 * H))
            for (i in O_SON until O_SON + G) w[i] = r.nextGaussian().toFloat() * 0.1f
        }

        private fun etkin(h: FloatArray, a: FloatArray) { for (i in h.indices) { val v = h[i]; a[i] = if (v > 0f) v else v * SIZ } }

        /**
         * Aralığın bütün terimleri tek geçişte toplanır, ara sonuç her terim için belleğe yazılıp okunmaz. Toplama sırası
         * terim terim yapılanla aynıdır, sonuç son bitine kadar değişmez.
         */
        private fun evris(x: FloatArray, gir: Int, w: FloatArray, o: Int, boy: Int, d: Int, c: FloatArray) {
            var p = o; val pay = boy / 2 * d; val son = T - pay
            for (h in 0 until H) { val u = h * T; val b = w[o + gir * H * boy + h]; for (i in u until u + T) c[i] = b
                var g = 0
                if (boy == B_KAT) while (g + 1 < gir) { val v = g * T; val y = v + T
                    val a0 = w[p]; val a1 = w[p + 1]; val a2 = w[p + 2]; val b0 = w[p + 3]; val b1 = w[p + 4]; val b2 = w[p + 5]
                    evrisKenar(x, v, w, p, boy, d, c, u, pay, son); evrisKenar(x, y, w, p + boy, boy, d, c, u, pay, son)
                    for (i in pay until son) c[u + i] = c[u + i] + a0 * x[v + i - d] + a1 * x[v + i] + a2 * x[v + i + d] + b0 * x[y + i - d] + b1 * x[y + i] + b2 * x[y + i + d]
                    p += 2 * boy; g += 2 }
                while (g < gir) { val v = g * T; evrisKenar(x, v, w, p, boy, d, c, u, pay, son)
                    if (boy == B_GIR) { val a0 = w[p]; val a1 = w[p + 1]; val a2 = w[p + 2]; val a3 = w[p + 3]; val a4 = w[p + 4]; for (i in pay until son) c[u + i] = c[u + i] + a0 * x[v + i - 2 * d] + a1 * x[v + i - d] + a2 * x[v + i] + a3 * x[v + i + d] + a4 * x[v + i + 2 * d] }
                    else { val a0 = w[p]; val a1 = w[p + 1]; val a2 = w[p + 2]; for (i in pay until son) c[u + i] = c[u + i] + a0 * x[v + i - d] + a1 * x[v + i] + a2 * x[v + i + d] }
                    p += boy; g++ } }
        }

        /** Dizinin iki ucu: terimlerin bir bölümü dışarıda kalır. */
        private fun evrisKenar(x: FloatArray, v: Int, w: FloatArray, p: Int, boy: Int, d: Int, c: FloatArray, u: Int, pay: Int, son: Int) {
            for (j in 0 until boy) { val a = w[p + j]; val k = (j - boy / 2) * d
                for (i in max(0, -k) until pay) c[u + i] += a * x[v + i + k]
                for (i in son until min(T, T - k)) c[u + i] += a * x[v + i + k] }
        }

        /** dx null değilse girişin eğimi üstüne eklenir. Toplama sırası burada da terim terim yapılanla aynıdır. */
        private fun geriEvris(x: FloatArray, gir: Int, w: FloatArray, o: Int, boy: Int, d: Int, dc: FloatArray, gr: FloatArray, dx: FloatArray?) {
            var p = o; val pay = boy / 2 * d; val son = T - pay
            for (h in 0 until H) { val u = h * T; var b = 0f; for (i in u until u + T) b += dc[i]; gr[o + gir * H * boy + h] += b
                for (g in 0 until gir) { val v = g * T
                    if (boy == B_KAT) { val a0 = w[p]; val a1 = w[p + 1]; val a2 = w[p + 2]
                        var t0 = 0f; var t1 = 0f; var t2 = 0f
                        for (i in 0 until pay) { val q = dc[u + i]; t1 += q * x[v + i]; t2 += q * x[v + i + d] }
                        for (i in pay until son) { val q = dc[u + i]; t0 += q * x[v + i - d]; t1 += q * x[v + i]; t2 += q * x[v + i + d] }
                        for (i in son until T) { val q = dc[u + i]; t0 += q * x[v + i - d]; t1 += q * x[v + i] }
                        gr[p] += t0; gr[p + 1] += t1; gr[p + 2] += t2
                        if (dx != null) {
                            for (i in 0 until pay) dx[v + i] = dx[v + i] + a0 * dc[u + i + d] + a1 * dc[u + i]
                            for (i in pay until son) dx[v + i] = dx[v + i] + a0 * dc[u + i + d] + a1 * dc[u + i] + a2 * dc[u + i - d]
                            for (i in son until T) dx[v + i] = dx[v + i] + a1 * dc[u + i] + a2 * dc[u + i - d] }
                    } else for (j in 0 until boy) { val k = (j - boy / 2) * d; val y = v + k; var t = 0f; for (i in max(0, -k) until min(T, T - k)) t += dc[u + i] * x[y + i]; gr[p + j] += t
                        if (dx != null) { val a = w[p + j]; for (i in max(0, -k) until min(T, T - k)) dx[y + i] += a * dc[u + i] } }
                    p += boy } }
        }
    }
}

/**
 * Ağırlıkları günceller (AdamW). Sönüm her ağırlığı küçük tutar, ezberi zorlaştırır.
 * dayanak: önceki ağırlıklar. Verilirse ağırlıklar oradan uzaklaştıkça geri çekilir, dün öğrenilen bir günde silinmez.
 */
class Guncelleyici(private val n: Int, private val hiz: Float, private val sonum: Float, private val dayanak: FloatArray? = null, private val bag: Float = 0f) {
    private val m = FloatArray(n); private val v = FloatArray(n); private var t = 0
    fun adim(w: FloatArray, g: FloatArray, hizCarpani: Float = 1f) {
        t++; var boy = 0.0; for (x in g) boy += x * x; val k = min(1.0, 1.0 / sqrt(boy).coerceAtLeast(1e-12)).toFloat()
        val b1 = 1f - exp(t * LN1); val b2 = 1f - exp(t * LN2); val h = hiz * hizCarpani
        for (i in 0 until n) { val q = g[i] * k; m[i] = 0.9f * m[i] + 0.1f * q; v[i] = 0.999f * v[i] + 0.001f * q * q
            var a = w[i] - h * (m[i] / b1) / (sqrt(v[i] / b2) + 1e-8f); a -= if (dayanak == null) h * sonum * w[i] else h * bag * (w[i] - dayanak[i]) + h * sonum * w[i]; w[i] = a }
        g.fill(0f)
    }
    private companion object { val LN1 = kotlin.math.ln(0.9f); val LN2 = kotlin.math.ln(0.999f) }
}

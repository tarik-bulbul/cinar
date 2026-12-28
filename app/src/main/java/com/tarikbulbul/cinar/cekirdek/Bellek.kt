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
 * olay: aynı yanıttan gelen parçaların ortak numarası. secili: modelin emin olamadığı için sorduğu an.
 */
class Ani(val z: Long, val isi: Int, val yer: Int, val etiket: Int, val olay: Long, val secili: Boolean, val v: ShortArray) {
    val hafta: Int get() = haftasi(z)

    /** Benzerlik ölçmek için kısa özet: her ölçünün ortancası ve oynaklığı, dışarıda, telefon ve yüzsüz geçen pay. */
    val ozet: FloatArray by lazy {
        val f = FloatArray(OZET); val s = FloatArray(Ag.T)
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
        fun baglam(l: List<ShortArray>): Baglam { val o = FloatArray(SUREKLI); val y = FloatArray(SUREKLI); val s = ShortArray(l.size * (Ag.T / 10))
            for (k in 0 until SUREKLI) { var n = 0; for (v in l) for (i in 0 until Ag.T step 10) v[i * Ag.OLCU + k].let { if (it != BOS) s[n++] = it }
                if (n > 0) { java.util.Arrays.sort(s, 0, n); o[k] = s[n / 2] / 1000f; y[k] = (s[(n * 0.75f).toInt().coerceAtMost(n - 1)] - s[n / 4]) / 1349f } }
            return Baglam(o, y, l.size) }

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

    val olaySayisi: Int get() = anilar.filter { it.etiket != Etiket.YOK }.distinctBy { it.olay }.size
    fun sayi(etiket: Int): Int = anilar.filter { it.etiket == etiket }.distinctBy { it.olay }.size

    /** Sınırı aşan bölümden, bir benzeri zaten duranlar çıkar. Her etiketin payı ayrıdır: çok olan odak, az olan dağılmayı itemez. */
    fun bakim() {
        for (e in intArrayOf(Etiket.YOK, Etiket.ODAK, Etiket.KISMEN, Etiket.DAGILMA)) {
            val g = anilar.filter { it.etiket == e }.groupBy { if (e == Etiket.YOK) it.z else it.olay }.values.toMutableList(); val sinir = SINIR[e + 1]
            if (g.size <= sinir) continue
            val f = g.map { it[0].ozet }; val n = g.size; val var_ = BooleanArray(n) { true }
            val en = FloatArray(n) { Float.MAX_VALUE }; val kim = IntArray(n) { -1 }
            fun bul(i: Int) { en[i] = Float.MAX_VALUE; for (j in 0 until n) if (j != i && var_[j]) { val d = Ani.uzaklik2(f[i], f[j]); if (d < en[i]) { en[i] = d; kim[i] = j } } }
            for (i in 0 until n) bul(i)
            // Her adımda birbirine en yakın iki andan eskisi çıkar. Biraz fazla çıkarılır, her gün yeniden hesaplanmasın.
            val cikan = HashSet<Ani>()
            repeat(n - sinir * 9 / 10) {
                var i = -1; for (k in 0 until n) if (var_[k] && (i < 0 || en[k] < en[i])) i = k
                val j = kim[i]; val s = if (j >= 0 && g[j][0].z < g[i][0].z) j else i
                var_[s] = false; cikan.addAll(g[s]); for (k in 0 until n) if (var_[k] && kim[k] == s) bul(k)
            }
            for (a in cikan) degisen.add(a.hafta)
            anilar.removeAll(cikan)
        }
    }

    /** Bu işin bu açısında kişinin olağan hâli. Az veri varsa null. */
    fun baglam(isi: Int, yer: Int): Baglam? = anilar.filter { it.isi == isi && it.yer == yer && it.etiket != Etiket.DAGILMA }.takeIf { it.size >= 12 }?.let { l -> Ani.baglam(l.map { it.v }) }

    private var tarama: Tarama? = null
    private class Tarama(val sayi: Int, val isi: Int, val yer: Int, val izler: List<FloatArray>, val olcek: FloatArray, val olagan: Float)

    /**
     * Etiketsiz tarama: bu davranış, kullanıcının bugüne dek yanıtladığı anlara ne kadar uzak. 1 olağan, 2 iki kat uzak.
     * Model eğitilmeden önce de çalışır ve hüküm vermez, yalnız neyin sorulmaya değer olduğunu söyler. Az yanıtta null.
     */
    fun yenilik(isi: Int, yer: Int, p: FloatArray): Float? {
        val n = anilar.size
        val t = tarama?.takeIf { it.isi == isi && it.yer == yer && n - it.sayi in 0..11 } ?: run {
            val l = anilar.filter { it.isi == isi && it.yer == yer }; val e = l.filter { it.etiket != Etiket.YOK }.distinctBy { it.olay }.map { it.ozet }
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

    fun yaz(hafta: Int): ByteArray? {
        val l = anilar.filter { it.hafta == hafta }; if (l.isEmpty()) return null
        val b = ByteBuffer.allocate(8 + l.size * KAYIT).order(ByteOrder.LITTLE_ENDIAN).putInt(SURUM).putInt(l.size)
        for (a in l) { b.putLong(a.z).putLong(a.olay).putInt(a.isi).putInt(a.yer).put(a.etiket.toByte()).put(if (a.secili) 1 else 0); for (x in a.v) b.putShort(x) }
        return b.array()
    }

    fun oku(m: ByteArray): Boolean = try {
        val b = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN)
        if (b.getInt() != SURUM) false else {
            val n = b.getInt(); require(n >= 0 && b.remaining() == n * KAYIT) // yarım ya da bozuk dosya
            val l = List(n) { val z = b.getLong(); val o = b.getLong(); val i = b.getInt(); val y = b.getInt(); val e = b.get().toInt(); val s = b.get().toInt() == 1; Ani(z, i, y, e, o, s, ShortArray(Ag.T * Ag.OLCU) { k -> b.getShort().let { if (VucutHesabi.eskiYok(k % Ag.OLCU, it)) Ani.BOS else it } }) }
            anilar.addAll(l.filter { it.etiket in Etiket.YOK..Etiket.DAGILMA }); true
        }
    } catch (e: RuntimeException) { false }

    companion object {
        private const val SURUM = 1
        private const val KAYIT = 26 + Ag.T * Ag.OLCU * 2
        private const val EN_COK_PARCA = 4
        /** Etiketsiz, odak, kısmen, dağılma: en çok kaç an. */
        private val SINIR = intArrayOf(900, 360, 90, 300)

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
}

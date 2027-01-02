package com.tarikbulbul.cinar.cekirdek

import kotlin.math.min
import kotlin.random.Random

/**
 * Davranışları kümeler (k-medoids). Kümenin merkezi hesaplanmış bir ortalama değil, yaşanmış gerçek bir bölümdür.
 * Kullanıcının adlandırdığı bölümler kendi kümelerinin değişmez merkezidir; benzerleri onların adını alır, hiçbirine
 * benzemeyenler yeni küme açar. Küme sayısını siluet ölçüsü belirler: kümeler kendi içinde benzer, birbirinden farklı olmalı.
 */
class Kume private constructor(
    /** Örnek başına küme numarası. */
    val atama: IntArray,
    /** Küme başına ad. ADSIZ: daha sorulmamış. */
    val adlar: IntArray,
    /** Küme başına merkezler, örnek numarasıyla. */
    val merkezler: List<IntArray>,
    /** Örneğin kendi merkezine uzaklığı ve en yakın öteki kümeye uzaklığı. */
    val yakin: FloatArray, val oteki: FloatArray, val siluet: Float,
) {
    val sayi get() = adlar.size
    fun uyeler(k: Int) = atama.indices.filter { atama[it] == k }

    companion object {
        private const val EN_COK = 14

        /** d(i, j): iki bölümün uzaklığı. etiket: kullanıcının verdiği ad, yoksa ADSIZ. */
        fun kur(n: Int, etiket: IntArray, uzaklik: (Int, Int) -> Float, enAzYeni: Int = 0, enCok: Int = EN_COK, tohum: Int = 5): Kume? {
            if (n < 6) return null
            val d = Array(n) { FloatArray(n) }
            for (i in 0 until n) for (j in 0 until i) { val u = uzaklik(i, j); d[i][j] = u; d[j][i] = u }
            val sabit = etiket.indices.filter { etiket[it] != Ad.ADSIZ }.groupBy { etiket[it] }.toSortedMap()
            var en: Kume? = null
            val enAz = maxOf(enAzYeni, 2 - sabit.size, 0)
            for (ek in enAz..maxOf(enAz, enCok - sabit.size)) {
                if (sabit.values.sumOf { it.size } + ek > n) break
                val r = Random(tohum * 31 + ek); var eniyi: Kume? = null
                repeat(if (ek == 0) 1 else 4) { val k = dene(n, d, sabit, ek, r); if (eniyi == null || k.siluet > eniyi!!.siluet) eniyi = k }
                // Bir küme daha açmak için gerçekten daha iyi ayırması gerekir.
                if (en == null || eniyi!!.siluet > en.siluet + 0.012f) en = eniyi
            }
            return en
        }

        private fun dene(n: Int, d: Array<FloatArray>, sabit: Map<Int, List<Int>>, ek: Int, r: Random): Kume {
            val m = ArrayList<IntArray>(); val ad = ArrayList<Int>()
            for ((a, l) in sabit) { m.add(l.toIntArray()); ad.add(a) }
            val u = FloatArray(n) { i -> m.minOfOrNull { q -> q.minOf { d[i][it] } } ?: Float.MAX_VALUE }
            repeat(ek) {
                // k-means++ gibi: eldeki merkezlere uzak olanın seçilme olasılığı yüksektir.
                val i = if (m.isEmpty()) r.nextInt(n) else { val t = u.sumOf { (it * it).toDouble() }; var p = r.nextDouble() * t; var s = n - 1; for (k in 0 until n) { p -= u[k] * u[k]; if (p <= 0) { s = k; break } }; s }
                m.add(intArrayOf(i)); ad.add(Ad.ADSIZ); for (k in 0 until n) u[k] = min(u[k], d[k][i])
            }
            val at = IntArray(n)
            for (tur in 0 until 12) {
                for (i in 0 until n) { var e = Float.MAX_VALUE; for (k in m.indices) for (q in m[k]) if (d[i][q] < e) { e = d[i][q]; at[i] = k } }
                var degisti = false
                for (k in sabit.size until m.size) { val l = (0 until n).filter { at[it] == k }; if (l.isEmpty()) continue
                    var e = Float.MAX_VALUE; var s = m[k][0]; for (i in l) { var t = 0f; for (j in l) t += d[i][j]; if (t < e) { e = t; s = i } }
                    if (s != m[k][0]) { m[k][0] = s; degisti = true } }
                if (!degisti) break
            }
            val y = FloatArray(n) { i -> m[at[i]].minOf { d[i][it] } }
            val o = FloatArray(n) { i -> m.indices.filter { it != at[i] }.minOfOrNull { k -> m[k].minOf { d[i][it] } } ?: Float.MAX_VALUE }
            var s = 0f; val top = FloatArray(m.size); val say = IntArray(m.size); for (i in at) say[i]++
            for (i in 0 until n) { top.fill(0f); for (j in 0 until n) top[at[j]] += d[i][j]
                if (say[at[i]] < 2) continue; val a = top[at[i]] / (say[at[i]] - 1); var b = Float.MAX_VALUE; for (k in m.indices) if (k != at[i] && say[k] > 0) b = min(b, top[k] / say[k]); if (b < Float.MAX_VALUE) s += (b - a) / maxOf(a, b, 1e-6f) }
            return Kume(at, ad.toIntArray(), m, y, o, s / n)
        }
    }
}

/** Süren kaydın davranış grupları. Her dakika yeniden kümelenir, kullanıcı bir grubu adlandırınca benzerleri de adlanır. */
class Gruplar(akis: Akis, private val son: Int = Int.MAX_VALUE) {
    /** ad: davranış ya da ADSIZ. satir: kümenin merkezindeki pencerenin başı. sn: toplam, uzun: kesintisiz en uzun süre, saniye. */
    class Grup(val ad: Int, val satir: Int, val sn: Int, val uzun: Int, val pencere: Int)

    var akis = akis
        private set
    /** Dört saniyede bir pencere. */
    val baslar = ArrayList<Int>()
    private val f = ArrayList<FloatArray>(); private var doldur: FloatArray? = null
    private var sira: IntArray = IntArray(0)
    var kume: Kume? = null
        private set

    /** Kaydın yeni kopyası. Bu arada silinen satırların pencereleri yeniden ölçülür. */
    fun guncelle(a: Akis) { while (baslar.isNotEmpty() && baslar.last() + Akis.PENCERE > a.enAz) { baslar.removeAt(baslar.lastIndex); f.removeAt(f.lastIndex) }; akis = a }

    /** Yeni satırların ölçülerini çıkarır. */
    private fun ilerle() {
        while (baslar.isNotEmpty() && baslar.last() + Akis.PENCERE > akis.n) { baslar.removeAt(baslar.lastIndex); f.removeAt(f.lastIndex) }
        val n = min(akis.n, son); val b0 = if (baslar.isEmpty()) 0 else baslar.last() + ADIM
        val yeni = akis.baslar(ADIM, b0, n).filter { akis.aralik(it)?.dagilma != true }; if (yeni.isEmpty()) return
        val d = doldur ?: Hareket.ortancalar(yeni.map { akis.pencere(it) }).also { doldur = it }
        for (b in yeni) { baslar.add(b); f.add(Hareket.anlam(akis.pencere(b), d)) }
    }

    private fun ad(i: Int): Int = akis.aralik(baslar[i])?.takeIf { it.etiketli }?.ad ?: Ad.ADSIZ

    /** sormak: adlandırılanların dışında en az bir yeni küme aranır, böylece her soru bilinenlere en az benzeyeni sorar. */
    fun kumele(sormak: Boolean = false): Kume? {
        ilerle(); if (baslar.size < 12) return null
        // Uzun kayıtta eşit aralıkla seyreltilir, adlandırılanlar hep kalır.
        val ara = (baslar.size + EN_COK - 1) / EN_COK
        sira = baslar.indices.filter { it % ara == 0 || ad(it) != Ad.ADSIZ }.toIntArray()
        val z = olcekli(sira.map { f[it] })
        kume = Kume.kur(z.size, IntArray(z.size) { ad(sira[it]) }, { i, j -> uzaklik(z[i], z[j]) }, if (sormak) 1 else 0)
        return kume
    }

    /**
     * Yanıtı en çok şey öğretecek an (etkin öğrenme): önce çalışma yerinin dışına uzunca bakılan ve bilinenlere en az benzeyen,
     * yoksa iki kümenin arasında kalan pencere. haric: daha önce sorulanlar.
     */
    fun belirsiz(haric: List<Int>): Int? {
        val k = kume ?: return null; val uygun = sira.indices.filter { i -> val b = baslar[sira[i]]; ad(sira[i]) == Ad.ADSIZ && haric.none { kotlin.math.abs(it - b) < Akis.PENCERE * 2 } }
        fun dis(i: Int) = f[sira[i]][17 * 4]
        return (uygun.filter { dis(it) > 0.25f }.maxByOrNull { k.yakin[it] } ?: uygun.minByOrNull { (k.oteki[it] - k.yakin[it]) / k.oteki[it].coerceAtLeast(1e-3f) })?.let { baslar[sira[it]] }
    }

    /**
     * Sınırdaki anlar: dağılma bölümünün çalışmaya en çok benzeyen pencereleri ve çalışma bölümünün dağılmaya en çok
     * benzeyenleri. Birbirine yakın anlardan yalnız biri alınır. Dönüş: pencere başı ve dağılma bölümünden mi.
     */
    fun sinirdakiler(n: Int): List<Pair<Int, Boolean>> {
        ilerle(); val d = doldur ?: return emptyList()
        val kb = akis.araliklar.filter { it.dagilma && !it.etiketli }.flatMap { r -> akis.baslar(ADIM, r.b, r.s) }; if (kb.size < 5 || baslar.size < 12) return emptyList()
        val z = olcekli(f + kb.map { Hareket.anlam(akis.pencere(it), d) }); val m = baslar.size
        // En yakın beş karşı örneğin ve en yakın beş kendi örneğinin uzaklıkları oranı. Aynı anın komşu pencereleri sayılmaz.
        fun oran(i: Int, b: Int, karsi: IntRange, kendi: IntRange): Float {
            fun yakin(r: IntRange, bas: (Int) -> Int) = r.filter { kotlin.math.abs(bas(it) - b) >= Akis.PENCERE }.map { uzaklik(z[i], z[it]) }.sorted().take(5).sum()
            val basi = { q: Int -> if (q < m) baslar[q] else kb[q - m] }
            return yakin(karsi, basi) / yakin(kendi, basi).coerceAtLeast(1e-3f)
        }
        fun sec(l: List<Pair<Int, Float>>): List<Int> { val c = ArrayList<Int>(); for ((b, _) in l.sortedBy { it.second }) if (c.size < n && c.none { kotlin.math.abs(it - b) < Akis.PENCERE * 3 / 2 } && akis.aralik(b)?.etiketli != true) c.add(b); return c }
        val tum = m until z.size; val iyi = 0 until m
        return sec(kb.mapIndexed { i, b -> b to oran(m + i, b, iyi, tum) }).map { it to true } + sec(baslar.mapIndexed { i, b -> b to oran(i, b, tum, iyi) }).map { it to false }
    }

    /** Son kümelemenin özeti, çok yer tutandan aza. */
    fun ozet(): List<Grup> {
        val k = kume ?: return emptyList(); val ara = (baslar.size + EN_COK - 1) / EN_COK
        return (0 until k.sayi).mapNotNull { g ->
            val u = k.uyeler(g).map { baslar[sira[it]] }.sorted(); if (u.isEmpty()) return@mapNotNull null
            var b = u[0]; var s = u[0]; var uzun = 0; for (x in u) { if (x - s > 2 * ADIM * ara || akis.kopuk.nextSetBit(s + 1).let { it in (s + 1)..x }) b = x; s = x; uzun = maxOf(uzun, (s - b + Akis.PENCERE) / 5) }
            Grup(k.adlar[g], baslar[sira[k.merkezler[g][0]]], u.size * ara * ADIM / 5, uzun, u.size)
        }.sortedByDescending { it.sn }
    }

    companion object {
        const val ADIM = 20
        private const val EN_COK = 900
        /** Ne yapıldığı, nerede oturulduğundan önemlidir: duruş ve yer ölçülerinin payı küçüktür. */
        val AGIRLIK = FloatArray(Hareket.ANLAMLI) { i -> if (i < 17 * 4) (if (i % 4 == 0) when (i / 4) { 0, 1 -> 1.2f; 2, 3 -> 0.8f; in 4..8 -> 0.35f; 12 -> 0.9f; else -> 0.6f } else when (i / 4) { in 0..3 -> 1f; in 4..8 -> 0.45f; else -> 0.6f }) else 1f }

        /** Duruşu anlatan ölçüler: başın yönü, yüzün yeri, yakınlık, gövde, boyun, kollar. Bakış ve hareket katılmaz. */
        val DURUS = intArrayOf(2, 3, 4, 5, 6, 7, 9, 10, 11, 12, 13, 14, 15, 16).map { it * 4 }.toIntArray()
        fun uzaklik(a: FloatArray, b: FloatArray): Float { var t = 0f; for (k in a.indices) { val q = a[k] - b[k]; t += q * q }; return kotlin.math.sqrt(t) }

        fun olcekli(f: List<FloatArray>): List<FloatArray> {
            val o = FloatArray(Hareket.ANLAMLI); val s = FloatArray(Hareket.ANLAMLI); val n = f.size
            for (k in o.indices) { val v = FloatArray(n) { f[it][k] }; v.sort(); o[k] = v[n / 2]; s[k] = maxOf(Davranis.TABAN[k], (v[(n * 0.9f).toInt().coerceAtMost(n - 1)] - v[(n * 0.1f).toInt()]) / 2.56f) }
            return f.map { q -> FloatArray(Hareket.ANLAMLI) { ((q[it] - o[it]) / s[it]).coerceIn(-4f, 4f) * AGIRLIK[it] } }
        }
    }
}

package com.tarikbulbul.cinar.cekirdek

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Kurul: kararı veren dört yöntemin (üyenin) her soruda ne dediği ve kullanıcının yanıtı.
 *
 * Başta söz, elle kurulmuş zincirindir (öneri): belirtiler, hareket modeli, derin ağ ve seyir sırayla birbirinin üstüne katılır.
 * Yanıtlar biriktikçe her üyenin iki yanıtta ne kadar isabetli olduğu, hangi durumda (göz görünüyor mu, ortam, saat, iş,
 * davranış tanıdık mı) daha çok yanıldığı öğrenilir. Az isabetli üyenin payı küçülür, çok isabetlininki büyür. Öğrenilen
 * birleşim, görmediği günlerde öneriden kötüyse kullanılmaz.
 *
 * Kayıtlar soru sorulduğu andaki yargılardır. Üyeler o yanıtı daha öğrenmemiştir: buradaki isabet ezberle yükselmez.
 */
class Kurul {
    /**
     * l: üyelerin ham logiti, dağılma lehine (bilinmeyen NaN). w0: önerinin o anki payları. son: sistemin son logiti.
     * k: o anki duyarlılık kaydırması ile denge. b: bağlam, BOYUT sırasıyla, -1 bilinmiyor.
     */
    class Not(val z: Long, val rastgele: Boolean, val etiket: Int, val l: FloatArray, val w0: FloatArray, val son: Float, val k: Float, val b: IntArray) {
        val dagilma: Boolean get() = etiket == Etiket.DAGILMA
        val kesin: Boolean get() = etiket == Etiket.ODAK || etiket == Etiket.DAGILMA
        val sinif: Int get() = if (dagilma) 1 else 0
        fun gorus(i: Int) = l[i].isFinite()
        fun dogru(i: Int) = (l[i] + k > 0f) == dagilma
    }

    /** Öğrenilen sayılar. sinif: üyenin iki yanıttaki isabeti (odak, dağılma). baglam: aynı isabet bir bağlamda. a, b: kalibrasyon. g, c: yığma. */
    class Parametre(val sinif: Array<FloatArray>, val baglam: HashMap<Long, FloatArray>, val a: FloatArray, val b: FloatArray, val g: FloatArray, val c: Float, val sustur: BooleanArray, val n: Int) {
        /** Dengeli güven: iki yanıtın isabetinin ortalaması. */
        fun guven(i: Int) = (sinif[i][0] + sinif[i][1]) / 2
        fun guven(i: Int, bag: IntArray): Float { val r = guven(i); var s = r
            for (d in 0 until BOYUT) { if (bag[d] < 0) continue; val q = baglam[anahtar(i, d, bag[d])] ?: continue; s += (q[0] + q[1]) / 2 - r }
            return s.coerceIn(0f, 1f) }
        /** Önerideki payın çarpanı. Önsel isabette 1, yazı turada 0. Belirtiler hiç susmaz: öteki üyeler yokken karar onundur. */
        fun carpan(i: Int, bag: IntArray, haric: Int = -1): Float {
            if (i == haric) return 0f
            val m = ((guven(i, bag) - 0.5f) / (PI - 0.5f)).coerceIn(0f, 1.5f)
            return if (i == ESKI) max(m, 0.25f) else if (sustur[i]) 0f else m
        }
        /** Öğrenilen birleşim, kaydırmasız. Payların toplamı 1'dir, g en çok 1,5. */
        fun ogrenilen(l: FloatArray, w0: FloatArray, bag: IntArray, haric: Int = -1): Float? {
            val u = FloatArray(UYE) { i -> if (w0[i] > 0f && l[i].isFinite()) w0[i] * carpan(i, bag, haric) else 0f }; val s = u.sum()
            if (s < 1e-4f) return null
            var z = c; for (i in 0 until UYE) if (u[i] > 0f) z += u[i] / s * g[i] * (a[i] * l[i] + b[i]); return z
        }
    }

    /** katki: üye çıkarılınca dengeli isabetteki kayıp ve %90 aralığı. Eksiyse üye zarar veriyordur. */
    class UyeOzet(val dogru: IntArray, val sayi: IntArray, val guven: Float, val carpan: Float, val a: Float, val b: Float, val g: Float, val katki: FloatArray?, val susturuldu: Boolean)
    /** İki üyenin yanılgıları ne kadar birlikte: phi katsayısı. */
    class Iliski(val i: Int, val j: Int, val phi: Float, val n: Int)
    /** uye == UYE: sistemin son kararı. genel: o üyenin bütün kayıtlardaki isabeti, yüzde. */
    class Oruntu(val uye: Int, val boyut: Int, val deger: Int, val dogru: Int, val n: Int, val genel: Int)
    /** dogru, sayi: üye başına, sonda sistem. */
    class Hafta(val hafta: Int, val dogru: IntArray, val sayi: IntArray)
    /** Görmediği günlerde dengeli isabet: öneri ve öğrenilen birleşim. */
    class Sinama(val n: Int, val oneri: Float, val kurul: Float)

    /** pay: deneyimin karardaki payı. kapi kapalıysa 0: söz önerinindir. */
    class Durum(val p: Parametre, val uyeler: List<UyeOzet>, val iliskiler: List<Iliski>, val oruntuler: List<Oruntu>, val haftalar: List<Hafta>, val sinama: Sinama?, val kapi: Boolean, val deneyim: Float) {
        val pay: Float get() = if (kapi) deneyim else 0f
        /** Deneyim önerinin önüne geçti: karnenin derin ağ çarpanı artık gerekmez, iki kez düzeltilmesin. */
        val etkin: Boolean get() = pay >= 0.5f
    }

    val notlar = ArrayList<Not>()
    /** Yazan iş parçacığı hesaplar, hazır olunca yerine konur. */
    @Volatile var durum: Durum? = null
    /** Şimdiki bağlam: saniyede bir verilir. */
    @Volatile var ortam = -1
    @Volatile var isi = -1
    /** Son birleştirmede üyelerin payının öneriye göre çarpanı. 1: değişmedi. */
    val carpanlar = FloatArray(UYE) { 1f }

    fun ekle(n: Not) { notlar.add(n); while (notlar.size > EN_COK) notlar.removeAt(0) }

    fun baglam(z: Long, goz: Float, tanidik: Float): IntArray = intArrayOf(if (goz.isNaN()) -1 else if (goz >= 0.5f) 1 else 0,
        if (ortam > 0) ortam else -1, saatDilimi(z), if (isi > 0) isi else -1, if (tanidik.isNaN()) -1 else if (tanidik < TANIDIK) 0 else 1)

    /** Öneri ile öğrenilenin karışımı, kaydırmasız. Deneyim yoksa null: söz önerinindir. */
    fun birlestir(l: FloatArray, w0: FloatArray, bag: IntArray): Float? {
        val d = durum; val e = d?.pay ?: 0f
        val k = if (d == null || e <= 0f) null else d.p.ogrenilen(l, w0, bag)
        if (d == null || k == null) { carpanlar.fill(1f); return null }
        for (i in 0 until UYE) carpanlar[i] = 1 - e + e * d.p.carpan(i, bag)
        return (1 - e) * oneri(l, w0) + e * k
    }

    fun yaz(): String = notlar.joinToString("\n") { n -> (listOf(n.z, if (n.rastgele) 1 else 0, n.etiket) + n.l.toList() + n.w0.toList() + listOf(n.son, n.k) + n.b.toList()).joinToString(" ") }
    fun oku(m: String) { notlar.clear(); for (s in m.split('\n')) { val p = s.split(' '); if (p.size != 5 + 2 * UYE + BOYUT) continue
        val f = p.subList(3, 5 + 2 * UYE).map { it.toFloatOrNull() ?: Float.NaN }
        val n = Not(p[0].toLongOrNull() ?: continue, p[1] == "1", p[2].toIntOrNull() ?: continue, f.subList(0, UYE).toFloatArray(), f.subList(UYE, 2 * UYE).toFloatArray(), f[2 * UYE], f[2 * UYE + 1], IntArray(BOYUT) { p[5 + 2 * UYE + it].toIntOrNull() ?: -1 })
        if (n.z > 0 && n.etiket in Etiket.ODAK..Etiket.DAGILMA && n.l.none { it.isInfinite() } && n.w0.all { it in 0f..1f } && n.k.isFinite() && !n.son.isInfinite()) notlar.add(n) } }

    companion object {
        /** DikkatMotoru.yargi dizisinin boyu. */
        const val YARGI = 14
        const val UYE = 4; const val ESKI = 0; const val HAREKET = 1; const val DERIN = 2; const val SEYIR = 3
        val UYE_ADI = arrayOf("Belirtiler", "Hareket modeli", "Derin ağ", "Seyir", "Son karar")
        /** Bağlam boyutları: göz görünüyor mu, ortam, saat dilimi, iş, davranış tanıdık mı. */
        const val BOYUT = 5; const val GOZ = 0; const val ORTAM = 1; const val SAAT = 2; const val IS = 3; const val TANI = 4
        const val PI = 0.7f; const val KAPPA = 6f; const val KAPPA_B = 6f
        const val YARI_OMUR = 30 * 86_400_000f
        const val TANIDIK = 0.35f
        const val EN_COK = 3_000; const val EN_AZ_YIGMA = 40
        const val LAMBDA = 3f; const val LAMBDA_Y = 4f
        const val GUN = 86_400_000L

        fun anahtar(i: Int, d: Int, v: Int): Long = (i.toLong() shl 56) or (d.toLong() shl 48) or (v.toLong() and 0xFFFFFFFFL)
        fun saatDilimi(z: Long): Int = Calendar.getInstance().apply { timeInMillis = z }.get(Calendar.HOUR_OF_DAY) / 6

        /** Önerinin kararı, kaydırmasız: payların ağırlıklı ortalaması. */
        fun oneri(l: FloatArray, w0: FloatArray): Float { var s = 0f; var w = 0f
            for (i in 0 until UYE) if (w0[i] > 0f && l[i].isFinite()) { s += w0[i] * l[i]; w += w0[i] }
            return if (w > 0f) s / w else if (l[ESKI].isFinite()) l[ESKI] else 0f }

        /** Rastgele soru bütün günü temsil eder. Seçilmiş anlar ve uyarılar daha hafif sayılır. Eski yanıt yavaşça unutulur. */
        private fun agirlik(n: Not, simdi: Long) = exp(-(simdi - n.z).coerceAtLeast(0) / (YARI_OMUR / 0.6931f)) * if (n.rastgele) 1f else 0.6f

        /** e: deneyimin payı. haric: çıkarılan üye. Sonuç kaydırmalı. */
        private fun tahmin(p: Parametre, n: Not, e: Float, haric: Int = -1): Float { val o = oneri(n.l, n.w0)
            val k = p.ogrenilen(n.l, n.w0, n.b, haric) ?: return o + n.k; return (1 - e) * o + e * k + n.k }

        /** Dengeli isabet: iki yanıtın isabeti ayrı ayrı, sonra ortalaması. Dağılma yanıtı seyrektir, böylece ezilmez. */
        private fun dengeli(d: BooleanArray, y: BooleanArray, s: IntArray? = null): Float { val t = IntArray(2); val q = IntArray(2)
            if (s == null) for (j in d.indices) { val c = if (y[j]) 1 else 0; t[c]++; if (d[j]) q[c]++ } else for (j in s) { val c = if (y[j]) 1 else 0; t[c]++; if (d[j]) q[c]++ }
            val o = (0..1).filter { t[it] > 0 }.map { q[it].toFloat() / t[it] }; return if (o.isEmpty()) 0f else o.average().toFloat() }

        /** Küçük lojistik bağlanım, Newton adımlarıyla. merkez: önselin ortası, lam: ona çekme gücü. off: sabit kaydırma. */
        private fun newton(x: List<FloatArray>, y: List<Boolean>, w: List<Float>, off: List<Float>, merkez: FloatArray, lam: Float): FloatArray {
            val m = merkez.size; val p = DoubleArray(m) { merkez[it].toDouble() }
            for (adim in 0 until 15) {
                val gr = DoubleArray(m) { 2.0 * lam * (p[it] - merkez[it]) }; val h = Array(m) { r -> DoubleArray(m).also { it[r] = 2.0 * lam } }
                for (j in x.indices) { var z = off[j].toDouble(); for (k in 0 until m) z += p[k] * x[j][k]
                    val s = 1 / (1 + exp(-z)); val e = s - (if (y[j]) 1.0 else 0.0); val v = s * (1 - s)
                    for (k in 0 until m) { gr[k] += w[j] * e * x[j][k]; for (r in 0 until m) h[k][r] += w[j] * v * x[j][k] * x[j][r] } }
                val d = coz(h, gr) ?: break; var en = 0.0
                for (k in 0 until m) { val q = d[k].coerceIn(-1.0, 1.0); p[k] -= q; en = max(en, abs(q)) }
                if (en < 1e-4) break
            }
            return FloatArray(m) { p[it].toFloat() }
        }
        private fun coz(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? { val n = b.size; val m = Array(n) { a[it].copyOf() }; val v = b.copyOf()
            for (c in 0 until n) { val p = (c until n).maxBy { abs(m[it][c]) }; if (abs(m[p][c]) < 1e-12) return null
                val t = m[c]; m[c] = m[p]; m[p] = t; val u = v[c]; v[c] = v[p]; v[p] = u
                for (r in c + 1 until n) { val f = m[r][c] / m[c][c]; for (k in c until n) m[r][k] -= f * m[c][k]; v[r] -= f * v[c] } }
            val x = DoubleArray(n); for (r in n - 1 downTo 0) { var s = v[r]; for (k in r + 1 until n) s -= m[r][k] * x[k]; x[r] = s / m[r][r] }; return x }

        /**
         * Üyelerin isabeti (Beta önseli, 30 günde yarıya inen unutma), bağlamdaki sapmaları, kalibrasyonu ve yeterli yanıt
         * varsa yığma. Hepsi önsele çekilir: az yanıtla sonuç öneriden pek ayrılmaz.
         */
        fun egit(l: List<Not>, simdi: Long): Parametre {
            val q = l.filter { it.kesin }; val w = q.map { agirlik(it, simdi) }
            val sinif = Array(UYE) { FloatArray(2) }; val baglam = HashMap<Long, FloatArray>()
            for (i in 0 until UYE) {
                val d = FloatArray(2); val t = FloatArray(2)
                q.forEachIndexed { j, n -> if (n.gorus(i)) { t[n.sinif] += w[j]; if (n.dogru(i)) d[n.sinif] += w[j] } }
                for (s in 0..1) sinif[i][s] = (d[s] + KAPPA * PI) / (t[s] + KAPPA)
                for (b in 0 until BOYUT) {
                    val m = HashMap<Int, FloatArray>()
                    q.forEachIndexed { j, n -> val v = n.b[b]; if (v >= 0 && n.gorus(i)) { val x = m.getOrPut(v) { FloatArray(4) }; x[2 * n.sinif + 1] += w[j]; if (n.dogru(i)) x[2 * n.sinif] += w[j] } }
                    for ((v, x) in m) baglam[anahtar(i, b, v)] = FloatArray(2) { s -> (x[2 * s] + KAPPA_B * sinif[i][s]) / (x[2 * s + 1] + KAPPA_B) }
                }
            }
            // Kalibrasyon: üyenin logiti ne kadar abartılı ya da çekingen, ne yana kaymış. Yanıt azsa (1, 0) kalır.
            val a = FloatArray(UYE) { 1f }; val b = FloatArray(UYE)
            for (i in 0 until UYE) {
                val ix = q.indices.filter { q[it].gorus(i) }
                if (ix.size < 10 || ix.count { q[it].dagilma } < 3 || ix.count { !q[it].dagilma } < 3) continue
                val p = newton(ix.map { floatArrayOf(q[it].l[i], 1f) }, ix.map { q[it].dagilma }, ix.map { w[it] }, ix.map { q[it].k }, floatArrayOf(1f, 0f), LAMBDA)
                a[i] = p[0].coerceIn(0.2f, 2f); b[i] = p[1].coerceIn(-1.5f, 1.5f)
            }
            val on = Parametre(sinif, baglam, a, b, FloatArray(UYE) { 1f }, 0f, BooleanArray(UYE), q.size)
            if (q.size < EN_AZ_YIGMA || q.count { it.dagilma } < 8 || q.count { !it.dagilma } < 8) return on
            // Yığma: payları çarpılmış üyelerin bir arada nasıl tartılacağı. g = 1'e çekilir, eksi olamaz.
            val x = q.map { n -> val u = FloatArray(UYE) { i -> if (n.w0[i] > 0f && n.gorus(i)) n.w0[i] * on.carpan(i, n.b) else 0f }; val s = u.sum()
                FloatArray(UYE + 1) { i -> if (i == UYE) 1f else if (s < 1e-4f || u[i] == 0f) 0f else u[i] / s * (a[i] * n.l[i] + b[i]) } }
            val p = newton(x, q.map { it.dagilma }, w, q.map { it.k }, FloatArray(UYE + 1) { if (it < UYE) 1f else 0f }, LAMBDA_Y)
            return Parametre(sinif, baglam, a, b, FloatArray(UYE) { p[it].coerceIn(0f, 1.5f) }, p[UYE].coerceIn(-1f, 1f), BooleanArray(UYE), q.size)
        }

        /** Günlere göre ileriye doğru sınama: her gün, yalnız önceki günlerden öğrenilenle tahmin edilir. Son 30 gün. */
        fun sina(l: List<Not>, simdi: Long): Sinama? {
            val q = l.filter { it.kesin && it.z <= simdi }.sortedBy { it.z }; val gun = q.associateWith { Analiz.gunBasi(it.z) }
            val gunler = q.map { gun[it]!! }.distinct(); if (gunler.size < 3) return null
            val y = ArrayList<Boolean>(); val o = ArrayList<Boolean>(); val k = ArrayList<Boolean>()
            for (g in gunler.drop(2).takeLast(30)) {
                val once = l.filter { it.z < g }; val p = egit(once, g); val n0 = once.count { it.kesin }; val e = n0 / (n0 + 20f)
                for (n in q) if (gun[n] == g) { y.add(n.dagilma); o.add((oneri(n.l, n.w0) + n.k > 0f) == n.dagilma); k.add((tahmin(p, n, e) > 0f) == n.dagilma) }
            }
            if (y.isEmpty()) return null
            val yy = y.toBooleanArray(); return Sinama(y.size, dengeli(o.toBooleanArray(), yy), dengeli(k.toBooleanArray(), yy))
        }

        /** Üye çıkarılınca öğrenilen birleşimin dengeli isabeti ne kadar düşer. 500 kez yeniden örnekleme, %90 aralık. */
        private fun katki(p: Parametre, l: List<Not>, i: Int): FloatArray {
            val y = BooleanArray(l.size) { l[it].dagilma }
            val tam = BooleanArray(l.size) { (tahmin(p, l[it], 1f) > 0f) == y[it] }; val siz = BooleanArray(l.size) { (tahmin(p, l[it], 1f, i) > 0f) == y[it] }
            val r = java.util.Random(11L + i); val f = FloatArray(500) { val s = IntArray(l.size) { r.nextInt(l.size) }; dengeli(tam, y, s) - dengeli(siz, y, s) }
            f.sort(); return floatArrayOf(dengeli(tam, y) - dengeli(siz, y), f[25], f[474])
        }

        /** Bütün öğrenme: yanıt geldiğinde yazan iş parçacığında çalışır. */
        fun ogren(notlar: List<Not>, simdi: Long): Durum {
            val p = egit(notlar, simdi); val q = notlar.filter { it.kesin }; val son = q.filter { simdi - it.z < 90 * GUN }
            val e0 = q.size / (q.size + 20f)
            val kat = arrayOfNulls<FloatArray>(UYE)
            for (i in 0 until UYE) if (son.count { it.w0[i] > 0f && it.gorus(i) } >= 15) kat[i] = katki(p, son, i)
            // Çıkarılınca birleşim belirgin biçimde iyileşiyorsa üye zarar veriyordur.
            for (i in 1 until UYE) kat[i]?.let { if (it[2] < 0f) p.sustur[i] = true }
            // Yanılgıları hep birlikte olan iki üye aynı şeyi iki kez söyler. Katkısı belirsiz olan zayıfı susar.
            val iliski = ArrayList<Iliski>()
            for (i in 0 until UYE) for (j in i + 1 until UYE) {
                val c = son.filter { it.gorus(i) && it.gorus(j) }; if (c.size < 15) continue
                var a11 = 0; var a10 = 0; var a01 = 0; var a00 = 0
                for (n in c) { val x = !n.dogru(i); val z = !n.dogru(j); if (x && z) a11++ else if (x) a10++ else if (z) a01++ else a00++ }
                val pay = sqrt((a11 + a10).toDouble() * (a01 + a00) * (a11 + a01) * (a10 + a00)); if (pay == 0.0) continue
                val phi = ((a11.toDouble() * a00 - a10.toDouble() * a01) / pay).toFloat(); iliski.add(Iliski(i, j, phi, c.size))
                if (phi > 0.8f) { val z = if (p.guven(i) < p.guven(j)) i else j; if (z != ESKI && kat[z]?.let { it[1] > 0f } != true) p.sustur[z] = true }
            }
            val s = sina(notlar, simdi)
            val kapi = s == null || s.n < 20 || s.kurul >= s.oneri - 0.02f
            val deneyim = if (s == null || s.n < 20) min(e0, 0.3f) else e0
            val bos = IntArray(BOYUT) { -1 }
            val uyeler = (0 until UYE).map { i -> val g = q.filter { it.gorus(i) }
                UyeOzet(IntArray(2) { c -> g.count { it.sinif == c && it.dogru(i) } }, IntArray(2) { c -> g.count { it.sinif == c } }, p.guven(i), p.carpan(i, bos), p.a[i], p.b[i], p.g[i], kat[i], p.sustur[i]) }
            val h0 = Ani.haftasi(simdi)
            val haftalar = q.filter { Ani.haftasi(it.z) > h0 - 8 }.groupBy { Ani.haftasi(it.z) }.toSortedMap().map { (h, g) ->
                Hafta(h, IntArray(UYE + 1) { i -> g.count { if (i == UYE) (it.son > 0f) == it.dagilma else it.gorus(i) && it.dogru(i) } }, IntArray(UYE + 1) { i -> g.count { i == UYE || it.gorus(i) } }) }
            return Durum(p, uyeler, iliski, oruntuler(son), haftalar, s, kapi, deneyim)
        }

        /** İsabetin belirgin biçimde değiştiği bağlamlar: en az 6 yanıt, en az 15 puan fark. Sistemin kendisi de dahil. */
        fun oruntuler(son: List<Not>): List<Oruntu> {
            val r = ArrayList<Pair<Float, Oruntu>>()
            for (i in 0..UYE) {
                fun d(n: Not) = if (i == UYE) (n.son > 0f) == n.dagilma else n.dogru(i)
                val l = son.filter { if (i == UYE) it.son.isFinite() else it.gorus(i) }; if (l.size < 12) continue
                val genel = l.count(::d).toFloat() / l.size
                for (b in 0 until BOYUT) for ((v, g) in l.filter { it.b[b] >= 0 }.groupBy { it.b[b] }) {
                    if (g.size < 6) continue; val o = g.count(::d).toFloat() / g.size
                    if (abs(o - genel) >= 0.15f) r.add(abs(o - genel) to Oruntu(i, b, v, g.count(::d), g.size, (genel * 100).roundToInt()))
                }
            }
            return r.sortedByDescending { it.first }.take(12).map { it.second }
        }

        private val SAATLER = arrayOf("gece", "sabah", "öğleden sonra", "akşam")
        fun metin(o: Oruntu, ortamAdi: (Int) -> String, isAdi: (Int) -> String): String {
            val b = when (o.boyut) { GOZ -> if (o.deger == 1) "göz görünürken" else "göz görünmüyorken"; ORTAM -> ortamAdi(o.deger) + " ortamında"
                SAAT -> SAATLER.getOrElse(o.deger) { "?" } + " saatlerinde"; IS -> "\"" + isAdi(o.deger) + "\" işinde"; else -> if (o.deger == 0) "alışılmadık davranışta" else "tanıdık davranışta" }
            return UYE_ADI[o.uye] + ", " + b + " " + o.dogru + "/" + o.n + " doğru (genelde %" + o.genel + ")"
        }
    }
}

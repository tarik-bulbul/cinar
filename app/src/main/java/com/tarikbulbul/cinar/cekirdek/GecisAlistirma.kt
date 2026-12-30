package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Geçiş ağının etiketsiz alıştırması. Hece arşivinden iki görev: sonraki hecenin ve sonraki 30 saniyenin tahmini, bir de "bu iki
 * parça gerçekten ardışık mı". Olumsuz örnek ya aynı parçanın karıştırılmışı ya da uzak bir andır. Kopukluğu, oturumu, işi ya da
 * açıyı aşan çift kurulmaz. Etiket kullanmaz, karar vermez: yalnız kodlayıcıyı kişinin gerçek hareket sırasına alıştırır.
 *
 * Seyir'in her bölümü için ayrı ağ vardır: b'nci ağ, b'nci bölümde sınanan günleri okumaz. Süre dilimlerine bölünür, yarıda
 * kalan alıştırma kaldığı yerden sürer.
 */
object GecisAlistirma {
    /** Bundan kısa kesintisiz parça kullanılmaz: iki dakika. */
    const val EN_AZ_PARCA = 32
    /** Alıştırma için gereken en az hece: yaklaşık iki saat. */
    const val EN_AZ_HECE = 1_800
    private const val YIGIN = 8; private const val SURUM = 1

    /** Ağlar ve eğitimin kaldığı yer. hece: son tamamlanışta arşivde kaç hece vardı. */
    class Durum(val aglar: List<GecisAgi>, internal val m: List<FloatArray>, internal val v: List<FloatArray>, var adim: Int = 0, var hedef: Int = 0, var hece: Long = 0) {
        val bitti: Boolean get() = adim >= hedef

        /** Arşiv büyüdüyse yeni hedef. İlkinde bütün arşive, sonra eklenen kadarına göre. Dönüş: yapılacak iş var mı. */
        fun hedefle(arsiv: Long): Boolean {
            if (!bitti) return true
            if (arsiv < EN_AZ_HECE) return false
            // Çok eski günler silinince sayı düşebilir.
            if (arsiv < hece) hece = arsiv
            if (hedef == 0) hedef = (arsiv / 2).coerceIn(16_000, 80_000).toInt() else if (arsiv - hece >= max(2_700L, hece / 10)) hedef = adim + ((arsiv - hece) / 2).coerceIn(4_000, 20_000).toInt() else return false
            hece = arsiv; return true
        }

        fun yaz(): ByteArray { val b = ByteArrayOutputStream(); val c = DataOutputStream(b); c.writeInt(SURUM); c.writeInt(aglar.size); c.writeInt(adim); c.writeInt(hedef); c.writeLong(hece)
            for (i in aglar.indices) { aglar[i].yaz(c); for (a in arrayOf(m[i], v[i])) for (x in a) c.writeFloat(x) }; return b.toByteArray() }
    }

    fun yeni(on: SeyirModeli): Durum = Durum(baslangic(on), List(SeyirEgitimi.BOLUM) { FloatArray(BOY) }, List(SeyirEgitimi.BOLUM) { FloatArray(BOY) })
    /** Alıştırma görmemiş ağlar, bölüm başına bir. */
    fun baslangic(on: SeyirModeli): List<GecisAgi> = List(SeyirEgitimi.BOLUM) { GecisAgi.kur(on.agirliklar[it % on.agirliklar.size], it + 1) }

    fun oku(b: ByteArray): Durum? = try {
        val c = DataInputStream(ByteArrayInputStream(b)); require(c.readInt() == SURUM && c.readInt() == SeyirEgitimi.BOLUM); val adim = c.readInt(); val hedef = c.readInt(); val hece = c.readLong()
        val a = ArrayList<GecisAgi>(); val m = ArrayList<FloatArray>(); val v = ArrayList<FloatArray>()
        repeat(SeyirEgitimi.BOLUM) { a.add(GecisAgi.oku(c)); m.add(FloatArray(BOY) { c.readFloat() }); v.add(FloatArray(BOY) { c.readFloat() }) }
        require((m + v).all { q -> q.all { it.isFinite() } }); Durum(a, m, v, adim, hedef, hece)
    } catch (e: Exception) { null }

    private const val BOY = Seyir.O_A + GecisAgi.BAS

    /** Bir günün heceleri kesintisiz parçalara. z'ye göre sıralı olmalı. olcekle: parçanın bütününü tek olağanla ölçekler. */
    fun parcala(h: List<HeceKaydi>, olcekle: (List<HeceKaydi>) -> List<FloatArray>): List<List<FloatArray>> {
        val l = ArrayList<List<FloatArray>>(); var b = 0
        for (i in 1..h.size) { if (i < h.size && ardisik(h[i - 1], h[i])) continue
            if (i - b >= EN_AZ_PARCA) l.add(olcekle(h.subList(b, i))); b = i }
        return l
    }

    /** İki kayıt aynı kesintisiz akıştan mı: canlı akış da aynı yerlerde kesilir. */
    fun ardisik(a: HeceKaydi, b: HeceKaydi) = b.z - a.z in 1..30_000 && a.oturum == b.oturum && a.isi == b.isi && a.yer == b.yer && (a.ortam == b.ortam || a.ortam == 0 || b.ortam == 0)

    /**
     * Süre bitene, hedefe varılana ya da durdurulana dek çalışır. parcalar: ağ başına, okumasına izin verilen parçalar.
     * gunler: parçaların günleri. denetim: ağ başına, öğrenilmeyen parçalar; dilim onlarda kötüleştiyse geri alınır, bütün ağlarda
     * kötüleştiyse alıştırma biter: az gün ezberlenmesin. Tek iş parçacığı. Dönüş: ağlar bozulmadan bittiyse true.
     */
    fun calis(d: Durum, parcalar: List<List<List<FloatArray>>>, gunler: List<Set<Long>>, denetim: List<List<List<FloatArray>>>, butce: Long, r: Random, durdu: () -> Boolean): Boolean {
        val son = System.nanoTime() + butce * 1_000_000; val isler = d.aglar.indices.filter { parcalar[it].isNotEmpty() }
        if (isler.isEmpty()) return true
        val top = parcalar.map { l -> IntArray(l.size).also { t -> var s = 0; for (i in l.indices) { s += l[i].size; t[i] = s } } }
        for (i in isler) d.aglar[i].gordu.addAll(gunler[i])
        val a = Alan(); val yedek = d.aglar.map { it.kopya() }
        while (!d.bitti && !durdu() && System.nanoTime() < son) {
            for (i in isler) { repeat(YIGIN) { ornek(d.aglar[i], parcalar[i], top[i], r, a) }; adimAt(d.aglar[i], d.m[i], d.v[i], a.g, d.adim / YIGIN + 1) }
            d.adim += YIGIN
        }
        for (i in isler) olcuKur(d.aglar[i], parcalar[i], r, a)
        if (durdu()) return d.aglar.all { it.saglam }
        var kotu = 0
        for (i in isler) if (denetim[i].isNotEmpty()) { val y = yedek[i]; fun kayip(g: GecisAgi) = olc(g, denetim[i], 300, Random(i)).let { it.first - it.second }
            if (!(kayip(d.aglar[i]) <= kayip(y) + 0.005f)) { kotu++; System.arraycopy(y.ag.w, 0, d.aglar[i].ag.w, 0, y.ag.w.size); System.arraycopy(y.bas, 0, d.aglar[i].bas, 0, y.bas.size); d.m[i].fill(0f) } }
        if (kotu == isler.size) d.adim = d.hedef
        return d.aglar.all { it.saglam }
    }

    internal class Alan { val s = Seyir.Alan(BAGLAM); val p = Seyir.Alan(GecisAgi.PARCA); val g = FloatArray(BOY); val dH = Array(BAGLAM + 1) { FloatArray(Seyir.H) }; val dP = FloatArray(Seyir.H)
        val t = FloatArray(Seyir.D); val u = FloatArray(GecisAgi.R); val v = FloatArray(GecisAgi.R); val ort = FloatArray(Seyir.D); val kay = FloatArray(Seyir.D) }
    private const val BAGLAM = 75

    private fun sec(top: IntArray, r: Random): Int { val q = r.nextInt(top.last()); var a = 0; var b = top.size - 1; while (a < b) { val o = (a + b) / 2; if (top[o] > q) b = o else a = o + 1 }; return a }

    /** Uzak ya da karıştırılmış parça. i: bağlamın parçası, b: gerçek devamın başı. */
    private fun olumsuz(l: List<List<FloatArray>>, top: IntArray, i: Int, b: Int, r: Random): List<FloatArray> {
        val p = GecisAgi.PARCA; val x = l[i]
        if (r.nextBoolean()) { val q = x.subList(b, b + p); var s: List<FloatArray>; do s = q.shuffled(r) while (s.indices.all { s[it] === q[it] }); return s }
        repeat(8) { val j = if (r.nextInt(3) > 0) i else sec(top, r); val c = r.nextInt(l[j].size - p + 1); if (j != i || abs(c - b) >= BAGLAM) return l[j].subList(c, c + p) }
        return x.subList(b, b + p).reversed()
    }

    private fun ornek(a: GecisAgi, l: List<List<FloatArray>>, top: IntArray, r: Random, w: Alan) {
        val p = GecisAgi.PARCA; val i = sec(top, r); val q = l[i]; val n = min(q.size - p, 24 + r.nextInt(BAGLAM - 23)); val b = r.nextInt(q.size - p - n + 1)
        // Oturuş ve ışık farkı taklidi: bütün örneğe aynı kayma, hece hece titreme. Ağ bir günün değerlerini değil sırasını öğrensin.
        for (k in Hece.SUREKLI) w.kay[k] = (r.nextFloat() - 0.5f) * 0.8f
        fun boz(l: List<FloatArray>) = l.map { h -> h.copyOf().also { for (k in Hece.SUREKLI) it[k] += w.kay[k] + (r.nextFloat() - 0.5f) * 0.2f } }
        val qx = boz(q.subList(b, b + n + p)); val x = qx.subList(0, n); val g = w.g; val H = Seyir.H; val D = Seyir.D; val O = Seyir.O_A
        a.ag.durumlar(x, w.s); for (t in 0..n) w.dH[t].fill(0f)
        // Tahmin: t'nci hece t - 1'den, uzak olan sonraki 30 saniyenin ortalaması. Kayıp Huber'dir: ani bir kıpırtı ağı sürüklemesin.
        for (uzak in booleanArrayOf(false, true)) { val tb = if (uzak) GecisAgi.TAHMIN else 0; val say = n - p + if (uzak) 1 else 0; val ag = (if (uzak) 0.5f else 1f) / say / D
            for (t in p until p + say) {
                val h = w.s.h[t]; val o = x[t - 1]; a.tahmin(o, h, uzak, w.t)
                val hedef = if (!uzak) x[t] else w.ort.also { m -> m.fill(0f); for (e in 0 until p) { val y = qx[t + e]; for (k in 0 until D) m[k] += y[k] / p } }
                for (k in 0 until D) { val fark = w.t[k] - hedef[k]; if (!uzak) a.olcek[k] = max(0.03f, a.olcek[k] + 2e-5f * (abs(fark) - a.olcek[k]))
                    val e = (fark / a.olcek[k]).coerceIn(-1.5f, 1.5f) / a.olcek[k] * ag * OLCU
                    val v = O + tb; g[v + k] += e * o[k]; g[v + D + D * H + k] += e; val c = v + D + k * H; val cb = tb + D + k * H
                    for (j in 0 until H) { g[c + j] += e * h[j]; w.dH[t][j] += e * a.bas[cb + j] } }
            } }
        // Ardışıklık.
        val c = 16 + r.nextInt(n - 15); val gercek = r.nextBoolean(); val y = if (gercek) qx.subList(c, c + p) else boz(olumsuz(l, top, i, b + c, r))
        a.ag.durumlar(y, w.p); val hp = w.p.h[p]; val h = w.s.h[c]; val e = (OdakModeli.sigmoid(a.ardisik(h, hp, w.u, w.v)) - if (gercek) 1f else 0f) * 0.5f
        g[O + GecisAgi.O_C] += e; w.dP.fill(0f)
        for (k in 0 until GecisAgi.R) for (j in 0 until H) { val ou = GecisAgi.O_U + k * H + j; val ov = GecisAgi.O_V + k * H + j
            g[O + ou] += e * w.v[k] * h[j]; g[O + ov] += e * w.u[k] * hp[j]; w.dH[c][j] += e * w.v[k] * a.bas[ou]; w.dP[j] += e * w.u[k] * a.bas[ov] }
        a.ag.geri(y, p, w.p, g) { t, k -> if (t == p) w.dP[k] else 0f }
        a.ag.geri(x, n, w.s, g) { t, k -> w.dH[t][k] }
    }
    /** Tahmin kaybının ağırlığı: ölçü başına ortalama alındığı için ardışıklığın yanında küçük kalırdı. */
    private const val OLCU = 2f

    private fun adimAt(a: GecisAgi, m: FloatArray, v: FloatArray, g: FloatArray, t: Int) {
        var boy = 0.0; for (i in g.indices) { g[i] /= YIGIN; boy += g[i] * g[i] }; val k = min(1.0, 1.0 / sqrt(boy).coerceAtLeast(1e-12)).toFloat()
        val b1 = 1f - Math.pow(0.9, t.toDouble()).toFloat(); val b2 = 1f - Math.pow(0.999, t.toDouble()).toFloat()
        if (boy.isFinite()) for (i in g.indices) { val q = g[i] * k; m[i] = 0.9f * m[i] + 0.1f * q; v[i] = 0.999f * v[i] + 0.001f * q * q
            val d = 2e-3f * (m[i] / b1) / (sqrt(v[i] / b2) + 1e-7f); if (i < Seyir.O_A) a.ag.w[i] -= d / 2 else a.bas[i - Seyir.O_A] -= d }
        g.fill(0f)
    }

    /** Şaşkınlığın olağan düzeyi ve oynaması: kişinin kendi hareketliliğine göre. */
    private fun olcuKur(a: GecisAgi, l: List<List<FloatArray>>, r: Random, w: Alan) {
        val y = ArrayList<Float>()
        repeat(60) { val q = l[r.nextInt(l.size)]; val n = min(BAGLAM, q.size); val b = r.nextInt(q.size - n + 1); a.ag.durumlar(q.subList(b, b + n), w.s)
            for (t in GecisAgi.PARCA until n) { a.tahmin(q[b + t - 1], w.s.h[t], false, w.t); y.add(a.yanilma(q[b + t], w.t)) } }
        if (y.size < 100 || y.any { !it.isFinite() }) return
        y.sort(); a.sOrta = y[y.size / 2]; a.sYay = max(0.1f, (y[y.size * 9 / 10] - y[y.size / 10]) / 2.56f)
    }

    /** Alıştırmanın ölçümü: tahmin yanılmasının "aynen sürer" demeye oranı ve ardışıklık ayrımının isabeti. Karara girmez. */
    fun olc(a: GecisAgi, l: List<List<FloatArray>>, n: Int, r: Random): Pair<Float, Float> {
        val w = Alan(); val top = IntArray(l.size); var s = 0; for (i in l.indices) { s += l[i].size; top[i] = s }
        var ag = 0.0; var duz = 0.0; var dogru = 0; val p = GecisAgi.PARCA
        repeat(n) { val i = sec(top, r); val q = l[i]; val m = min(q.size - p, BAGLAM); val b = r.nextInt(q.size - p - m + 1); a.ag.durumlar(q.subList(b, b + m), w.s); val h = w.s.h[m].copyOf()
            a.tahmin(q[b + m - 1], h, false, w.t); for (k in 0 until Seyir.D) { val y = q[b + m][k]; ag += abs(w.t[k] - y) / a.olcek[k]; duz += abs(q[b + m - 1][k] - y) / a.olcek[k] }
            val gercek = it % 2 == 0; val y = if (gercek) q.subList(b + m, b + m + p) else olumsuz(l, top, i, b + m, r); a.ag.durumlar(y, w.p); if ((a.ardisik(h, w.p.h[p], w.u, w.v) > 0) == gercek) dogru++ }
        return (ag / duz).toFloat() to dogru.toFloat() / n
    }
}

package com.tarikbulbul.cinar.cekirdek

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Binlerce fotoğraf için kare modeli. Destek vektör makinesinin süresi örnek sayısının karesiyle büyür; burada aynı çekirdek
 * (RBF) rastgele Fourier özellikleriyle açılır, üstüne ağırlıklı lojistik öğrenilir. Süre örnek sayısıyla doğru orantılıdır ve bütün
 * fotoğraflar öğrenmeye girer. Karar sabit sürelidir.
 *
 * Fotoğrafların toplam ağırlığı ile gerçek çalışmanın kareleri dengelenir: on bin fotoğraf, kişinin kendi çalışmasını ezmez.
 * Kabul ölçüsü [KareModeli] ile aynıdır: görmediği çalışmayı haritadan kötü tanıyan model kullanılmaz. Ayrıca gerçek çalışma kareleri
 * tek başına da bu sınavdan geçmelidir.
 */
internal class FotoModeli private constructor(private val w: FloatArray, private val kayma: FloatArray, private val t: FloatArray, private val sabit: Float, private val doldur: FloatArray, private val temsil: Temsilciler, private val sinir: Float) : KareModeli.Yargic {
    override fun puan(z: FloatArray): Float {
        val q = FloatArray(Kare.ADET) { if (z[it].isNaN()) doldur[it] else z[it] }
        if (temsil.enYakin2(q, sinir) > sinir) return 0f
        return ham(q, FloatArray(D))
    }
    /** Benzerlik aranmadan. q: doldurulmuş kare. */
    private fun ham(q: FloatArray, f: FloatArray): Float { ozellik(w, kayma, q, f); var m = sabit; for (i in 0 until D) m += t[i] * f[i]; return tanh(m / 2) }

    /** n örnek: önce gerçek kareler (oranla gelen yapay dış kareler dahil), sonra fotoğraflar. */
    private class Veri(val gercek: List<KareModeli.Ornek>, val f: FotoKumesi.Kesit, disarida: (FloatArray) -> Boolean) {
        val m = gercek.size; val n = m + f.n
        val doldur: FloatArray; private val dis = BooleanArray(f.n)
        init {
            val adim = max(1, f.n / 4_000); val v = FloatArray(Kare.ADET); val s = Array(Kare.ADET) { FloatArray(m + f.n / adim + 1) }; val c = IntArray(Kare.ADET)
            fun kat(z: FloatArray) { for (k in z.indices) if (!z[k].isNaN()) s[k][c[k]++] = z[k] }
            for (o in gercek) kat(o.z)
            for (i in 0 until f.n) { f.oku(i, v); dis[i] = disarida(v); if (i % adim == 0) kat(v) }
            doldur = FloatArray(Kare.ADET) { k -> if (c[k] == 0) 0f else { java.util.Arrays.sort(s[k], 0, c[k]); s[k][c[k] / 2] } }
        }
        fun oku(i: Int, v: FloatArray) { if (i < m) gercek[i].z.copyInto(v) else f.oku(i - m, v); for (k in v.indices) if (v[k].isNaN()) v[k] = doldur[k] }
        fun kotu(i: Int) = if (i < m) gercek[i].kotu else f.dagilma(i - m)
        fun disarida(i: Int) = if (i < m) gercek[i].disarida else dis[i - m]
        fun arka(i: Int) = i < m && gercek[i].grup == KareModeli.ARKA
        private fun ham(i: Int) = if (i < m) gercek[i].agirlik.toFloat() else 1f + (f.tekrar(i - m) - 1f) / Hafiza.FOTO_AGIRLIK

        /** Sınıfların ve kaynakların toplamı dengelenmiş ağırlık, ortalaması 1. dagilma: dağılmanın çalışmaya göre toplamı. */
        fun agirlik(l: IntArray, dagilma: Float): FloatArray {
            val top = FloatArray(5); val say = IntArray(5); fun tur(i: Int) = if (arka(i)) 4 else (if (kotu(i)) 1 else 0) + if (i < m) 0 else 2
            for (i in l) { top[tur(i)] += ham(i); say[tur(i)]++ }
            val pay = FloatArray(5)
            for (y in 0..1) { val g = say[y]; val p = say[y + 2]; val s = (if (y == 1) dagilma else 1f) * if (y == 1 && say[4] > 0) 0.9f else 1f
                // Birkaç gerçek kare binlerce fotoğrafın yarısı kadar ağır olamaz.
                val r = if (g == 0) 0f else if (p == 0) 1f else min(0.5f, g * EN_COK_KAT / (g * EN_COK_KAT + p)); pay[y] = s * r; pay[y + 2] = s * (1 - r) }
            if (say[4] > 0) pay[4] = dagilma * 0.1f
            var t = 0f; for (k in 0..4) if (say[k] > 0) t += pay[k]
            return FloatArray(l.size) { val k = tur(l[it]); ham(l[it]) / top[k] * pay[k] / t * l.size }
        }
    }

    class Sonuc(val sonuc: KareModeli.Sonuc, /** Çeliştiği için ayrılan fotoğraflar. */ val ayrilan: Int, val denenen: Int)

    companion object {
        const val D = 512
        /** Hareketsiz sınır: gerçek kare fotoğraftan en çok bu kat ağırdır. */
        private const val EN_COK_KAT = 100f
        private const val TEMSIL = 2_048
        private const val SINAMA_ORNEK = 12_000
        private const val TABLO = 4_096
        private const val EN_AZ_ADIM = 60_000
        private val COS = FloatArray(TABLO) { cos(2 * PI * (it + 0.5) / TABLO).toFloat() }
        private val OLCEK = sqrt(2f / D)

        private fun ozellik(w: FloatArray, kayma: FloatArray, q: FloatArray, f: FloatArray) {
            System.arraycopy(kayma, 0, f, 0, D)
            for (k in 0 until Kare.ADET) { val x = q[k]; val o = k * D; for (i in 0 until D) f[i] += w[o + i] * x }
            for (i in 0 until D) f[i] = OLCEK * COS[f[i].toInt() and TABLO - 1]
        }
        /** Frekanslar tablo birimindedir: 4096 bir tam tur. */
        private fun frekans(gama: Double): Pair<FloatArray, FloatArray> { val r = java.util.Random(11); val s = sqrt(2 * gama) * TABLO / (2 * PI)
            // Kayma büyük ve artıdır: tam sayıya çevirme hep aşağı yuvarlar.
            return FloatArray(D * Kare.ADET) { (r.nextGaussian() * s).toFloat() } to FloatArray(D) { r.nextFloat() * TABLO + TABLO * 16 } }

        private fun temsil(v: Veri, l: IntArray) = Temsilciler(TEMSIL).also { t -> val q = FloatArray(Kare.ADET); for (i in l) if (!v.arka(i)) { v.oku(i, q); t.ekle(q, 0, i) }; for (i in l) if (v.arka(i)) { v.oku(i, q); t.ekle(q, 0, i) } }

        private fun egit(v: Veri, l: IntArray, a: KareModeli.Ayar, temsil: Temsilciler): FotoModeli {
            val (w, kayma) = frekans(a.gama); val ag = v.agirlik(l, a.agirlik.toFloat())
            // Ağır örnek tek büyük adım yerine birkaç kez görülür.
            val kez = IntArray(l.size) { ceil(ag[it] / 2).toInt().coerceIn(1, 64) }; var n = 0; for (k in kez) n += k
            val sira = IntArray(n); var c = 0; for (i in l.indices) repeat(kez[i]) { sira[c++] = i }
            val gecis = (EN_AZ_ADIM / n + 1).coerceIn(2, 12); val lam = 1e-4f / a.c.toFloat(); val t0 = 1f / (lam * 2f); val r = Random(5)
            val t = FloatArray(D); val top = FloatArray(D); var sabit = 0f; var sTop = 0f; var olcek = 1f; var m = 0; var adim = 0L; val q = FloatArray(Kare.ADET); val f = FloatArray(D)
            for (g in 0 until gecis) {
                for (i in n - 1 downTo 1) { val j = r.nextInt(i + 1); val x = sira[i]; sira[i] = sira[j]; sira[j] = x }
                for ((j, s) in sira.withIndex()) {
                    v.oku(l[s], q); ozellik(w, kayma, q, f)
                    var p = 0f; for (i in 0 until D) p += t[i] * f[i]; p = p * olcek + sabit
                    val y = if (v.kotu(l[s])) 1f else -1f; val eta = 1f / (lam * (adim + t0)); adim++
                    // Lojistik kaybın eğimi.
                    val e = y / (1f + exp(y * p)) * min(4f, ag[s] / kez[s]) * eta
                    olcek *= 1f - eta * lam; val b = e / olcek; for (i in 0 until D) t[i] += b * f[i]; sabit += e * 0.1f
                    if (g == gecis - 1 && j and 15 == 0) { for (i in 0 until D) top[i] += t[i] * olcek; sTop += sabit; m++ }
                }
            }
            for (i in 0 until D) top[i] /= m
            val sinir = (-ln(KareModeli.TANIDIK) / a.gama).toFloat()
            return FotoModeli(w, kayma, top, sTop / m, v.doldur, temsil, max(sinir, temsil.yaricap2))
        }

        private fun hukum(p: Float) = if (p > KareModeli.PAY) 1 else if (p < -KareModeli.PAY) -1 else 0

        /** 0 hepsi, 1 yalnız gerçek çalışma: haritanın yanlış saydığı çalışma karelerinin payı ve modelinki. */
        private class Karne { val iyi = FloatArray(2); val yanlis = FloatArray(2); val taban = FloatArray(2); var kotu = 0f; var kacan = 0f; var bolum = 0
            fun yaz(gercek: Boolean, kotuMu: Boolean, h: Int, dis: Boolean, a: Float) { val d = if (h == 0) dis else h > 0
                if (kotuMu) { kotu += a; if (!d) kacan += a } else for (k in 0..if (gercek) 1 else 0) { iyi[k] += a; if (d) yanlis[k] += a; if (dis) taban[k] += a } }
            val y: Float get() = if (iyi[0] > 0) yanlis[0] / iyi[0] else 0f
            val k: Float get() = if (kotu > 0) kacan / kotu else 0f
            /** Çalışmayı haritadan kötü tanımıyor. */
            val gecer: Boolean get() = iyi[0] > 0 && (0..1).all { iyi[it] == 0f || yanlis[it] / iyi[it] <= taban[it] / iyi[it] + KareModeli.EK_YANLIS } }

        /**
         * gercek: [Hafiza.kareOrnekleri] sonucu, fotoğrafsız. grup: fotoğrafların sınama grupları, null ise her biri ayrı. onceki: aynı
         * örneklerle seçilmiş ayar. butce: ayar aramaya ayrılan süre, ms. dur: ısınınca arama eldeki en iyiyle biter.
         */
        fun egit(gercek: List<KareModeli.Ornek>, f: FotoKumesi.Kesit, grup: IntArray?, onceki: KareModeli.Ayar?, butce: Long = 60_000, dur: () -> Boolean = { false }, disarida: (FloatArray) -> Boolean): Sonuc {
            val v = Veri(gercek, f, disarida); val yok = KareModeli.Sonuc(null, null)
            if ((0 until v.n).count { !v.kotu(it) } < KareModeli.EN_AZ || (0 until v.n).none { v.kotu(it) }) return Sonuc(yok, 0, 0)
            // Bölümler grup gruptur. Büyük fotoğraf grubu, o ana dek en boş bölüme gider.
            val bolum = IntArray(v.n) { -1 }; val sira = HashMap<Int, Int>()
            for (y in listOf(false, true)) { var k = 0; for (o in gercek) if (o.kotu == y && o.grup != KareModeli.ARKA && o.grup !in sira) sira[o.grup] = k++ % KareModeli.BOLUM }
            for (i in 0 until v.m) if (!v.arka(i)) bolum[i] = sira[gercek[i].grup]!!
            val say = HashMap<Int, Int>(); for (i in 0 until f.n) { val g = grup?.get(i) ?: i; say[g] = (say[g] ?: 0) + 1 }
            val dolu = IntArray(KareModeli.BOLUM); val yeri = HashMap<Int, Int>()
            for ((g, s) in say.entries.sortedWith(compareBy({ -it.value }, { it.key }))) { val b = dolu.indices.minByOrNull { dolu[it] }!!; dolu[b] += s; yeri[g] = b }
            for (i in 0 until f.n) bolum[v.m + i] = yeri[grup?.get(i) ?: i]!!

            val ayri = BooleanArray(v.n); var ayrilan = 0; val enCok = max(5, f.n / 10); var denenen = 0
            repeat(3) {
                // Ayar arama örnekle, son öğrenme bütün fotoğraflarla yapılır.
                val adim = max(1, (f.n + SINAMA_ORNEK - 1) / SINAMA_ORNEK)
                val orn = (0 until v.n).filter { !ayri[it] && (it < v.m || (it - v.m) % adim == 0) }.toIntArray()
                val ag = v.agirlik(orn, 1f); val bolumler = (0 until KareModeli.BOLUM).mapNotNull { b ->
                    val og = orn.filter { bolum[it] != b }.toIntArray(); val si = orn.indices.filter { bolum[orn[it]] == b }.toIntArray()
                    if (si.isEmpty() || og.none { !v.kotu(it) } || og.none { v.kotu(it) }) null else Triple(og, si, temsil(v, og)) }
                if (bolumler.isEmpty()) return Sonuc(yok, ayrilan, denenen)
                class Aday(val a: KareModeli.Ayar, val k: Karne, val puan: FloatArray)
                fun sina(a: KareModeli.Ayar): Aday { val k = Karne(); val p = FloatArray(orn.size); val q = FloatArray(Kare.ADET)
                    for ((og, si, t) in bolumler) { val m = egit(v, og, a, t); k.bolum++
                        for (j in si) { val i = orn[j]; v.oku(i, q); p[j] = m.puan(q); k.yaz(i < v.m, v.kotu(i), hukum(p[j]), v.disarida(i), ag[j]) } }
                    denenen++; return Aday(a, k, p) }
                val hepsi = if (onceki != null && ayrilan == 0) listOf(onceki) else ADAY
                val l = ArrayList<Aday>(); val bas = System.nanoTime()
                for (a in hepsi) { if (l.isNotEmpty()) { val gecen = (System.nanoTime() - bas) / 1_000_000; if (gecen + gecen / l.size > butce || dur()) break }; l.add(sina(a)) }
                for (a in l.filter { it.k.gecer }.sortedBy { it.k.y * 3 + it.k.k }.take(3)) {
                    val tum = (0 until v.n).filter { !ayri[it] }.toIntArray(); val m = egit(v, tum, a.a, temsil(v, tum)); val ta = v.agirlik(tum, 1f)
                    // Etiketlerin kendisi de öğrenilmiş, gerçek çalışma unutulmamış olmalı.
                    val k = Karne(); val q = FloatArray(Kare.ADET); val b = FloatArray(D); for ((j, i) in tum.withIndex()) if (!v.arka(i)) { v.oku(i, q); k.yaz(i < v.m, v.kotu(i), hukum(m.ham(q, b)), v.disarida(i), ta[j]) }
                    if (!k.gecer) continue
                    // Ayrılan etiketler gösterilen doğruluktan düşülür.
                    val eksik = ayrilan.toFloat() / v.n
                    val ca = 100 - ((a.k.y * (1 - eksik) + eksik) * 100).toInt(); val da = 100 - ((((a.k.k + k.k) / 2) * (1 - eksik) + eksik) * 100).toInt()
                    return Sonuc(KareModeli.Sonuc(KareModeli(m, ca, da), if (ayrilan == 0) a.a else null), ayrilan, denenen)
                }
                // Etiketler yüzünden çalışma tanınamıyor: öteki örneklerin açıkça tersini söylediği fotoğraflar ayrılır.
                val a = l.minByOrNull { it.k.y * 3 + it.k.k }!!; val kalan = enCok - ayrilan
                val s = orn.indices.filter { orn[it] >= v.m && (if (v.kotu(orn[it])) -a.puan[it] else a.puan[it]) > CELISKI }.sortedByDescending { kotlin.math.abs(a.puan[it]) }.take(max(1, kalan / adim))
                if (s.isEmpty() || kalan <= 0) return Sonuc(yok, ayrilan, denenen)
                for (j in s) { ayri[orn[j]] = true; ayrilan++ }
                // Örnekte görülmeyenler de aynı ölçüyle, ama her biri kendini görmemiş bir modelle tartılır.
                if (adim > 1) { val q = FloatArray(Kare.ADET); val bk = Array(KareModeli.BOLUM) { b -> orn.filter { bolum[it] != b }.toIntArray().let { og -> if (og.none { !v.kotu(it) } || og.none { v.kotu(it) }) null else egit(v, og, a.a, temsil(v, og)) } }
                    for (i in v.m until v.n) { if (ayrilan >= enCok) break; if (ayri[i] || (i - v.m) % adim == 0) continue; v.oku(i, q); val p = bk[bolum[i]]?.puan(q) ?: continue; if ((if (v.kotu(i)) -p else p) > CELISKI) { ayri[i] = true; ayrilan++ } } }
            }
            return Sonuc(yok, ayrilan, denenen)
        }

        private const val CELISKI = 0.5f
        /** En olası ayar başta: süre yetmezse gerisi denenmez. */
        private val ADAY = listOf(0.25, 0.12, 0.5).flatMap { g -> listOf(1.0, 0.5, 2.0).map { w -> KareModeli.Ayar(g, 1.0, w, KareModeli.Yol.FOTO) } }.sortedBy { kotlin.math.abs(it.agirlik - 1) } +
            listOf(0.25, 0.12, 0.5).map { g -> KareModeli.Ayar(g, 10.0, 1.0, KareModeli.Yol.FOTO) }
    }
}

package com.tarikbulbul.cinar.cekirdek

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Örüntü sözlüğü: heceler etiketsiz olarak hareket kalıplarına kümelenir (k-ortalama, k-means++ başlangıcı). Her hece bir kalıbın
 * adını alır; dakikalar böylece bir kalıp dizisi olur. Kullanıcının yanıtları bu dizilerle eşlenir: hangi kalıp ve hangi geçiş
 * (A'dan B'ye) "dalmıştım" yanıtlarından önce, hangisi "odaktaydım" yanıtlarından önce görülüyor.
 *
 * Eşleme Beta önsellidir: az görülen kalıp hüküm vermez, sıfıra yakın kalır. Kalıplar etiketsiz öğrenildiği için bütün
 * kayıt kullanılır; yanıtla eşleme yalnız eğitim günlerinden yapılır, sınama günleri görülmez.
 */
class Oruntu(val merkez: Array<FloatArray>) {
    val k: Int get() = merkez.size

    fun kalip(x: FloatArray): Int { var b = 0; var e = Float.MAX_VALUE; for (i in merkez.indices) { val d = uzaklik(merkez[i], x); if (d < e) { e = d; b = i } }; return b }

    /** Kalıbın adı: olağandan en çok sapan iki üç ölçü. */
    fun ad(i: Int): String = merkez[i].let { m ->
        ADLI.map { it to m[it] }.filter { (k, v) -> abs(v) >= if (Hece.surekli(k)) 0.8f else 0.35f }.sortedByDescending { (k, v) -> abs(v) / if (Hece.surekli(k)) 1f else 0.4f }.take(3)
            .joinToString(", ") { (k, v) -> Hece.ADLAR[k] + if (!Hece.surekli(k)) "" else if (v > 0) " yüksek" else " düşük" }.ifEmpty { "olağan duruş" } }

    /** Kalıp ve geçişlerin yanıtlarla eşlenmesi. lo: dağılma lehine log-olasılık farkı, n: ağırlıklı görülme. */
    class Esleme(val tek: FloatArray, val tekN: FloatArray, val cift: FloatArray, val ciftN: FloatArray) {
        fun tekLo(a: Int) = tek[a]
        fun ciftLo(a: Int, b: Int) = cift[a * KMAX + b]

        /** Bir dizi için kanıt: kalıpların ve geçişlerin ortalama log-farkı, en güçlü kesintisiz koşu. */
        fun kanit(kaliplar: IntArray): FloatArray {
            if (kaliplar.isEmpty()) return FloatArray(KANIT)
            var t = 0f; var gt = 0f; var gn = 0; var kosu = 0f; var enKosu = 0f; var yuksek = 0
            for (i in kaliplar.indices) { val a = kaliplar[i]; val v = tek[a]; t += v; if (v > 0.4f) yuksek++
                kosu = if (v > 0.2f) kosu + v else 0f; enKosu = max(enKosu, kosu)
                if (i > 0 && kaliplar[i - 1] != a) { gt += ciftLo(kaliplar[i - 1], a); gn++ } }
            val gecis = gn.toFloat() / max(1, kaliplar.size - 1)
            return floatArrayOf(t / kaliplar.size, if (gn == 0) 0f else gt / gn, min(enKosu, 12f) / 4f, yuksek.toFloat() / kaliplar.size, gecis, entropi(kaliplar))
        }

        private fun entropi(l: IntArray): Float { val c = IntArray(KMAX); for (a in l) c[a]++; var h = 0.0; for (x in c) if (x > 0) { val p = x.toDouble() / l.size; h -= p * ln(p) }; return (h / ln(KMAX.toDouble())).toFloat() }

        fun yaz(c: DataOutputStream) { for (a in arrayOf(tek, tekN, cift, ciftN)) { c.writeInt(a.size); for (x in a) c.writeFloat(x) } }

        companion object {
            const val KANIT = 6
            fun oku(c: DataInputStream): Esleme {
                fun d(): FloatArray { val n = c.readInt(); require(n in 0..KMAX * KMAX); return FloatArray(n) { c.readFloat() } }
                return Esleme(d(), d(), d(), d())
            }

            /**
             * diziler: (kalıp dizisi, hedef 0-1, ağırlık). Yanıta yakın heceler daha ağır sayılır: yanıt son ana aittir.
             * on: önselin gücü (sanal gözlem sayısı). Taban oran, sınıflar dengelenerek alınır.
             */
            fun kur(diziler: List<Triple<IntArray, Float, Float>>, on: Float = 4f): Esleme {
                val dT = FloatArray(KMAX); val oT = FloatArray(KMAX); val dC = FloatArray(KMAX * KMAX); val oC = FloatArray(KMAX * KMAX)
                var wd = 0f; var wo = 0f; for ((_, y, a) in diziler) { wd += y * a; wo += (1 - y) * a }
                // Sınıf dengesi: seyrek dağılma yanıtı odak yanıtları içinde kaybolmasın.
                val kd = if (wd > 0) (wd + wo) / (2 * wd) else 0f; val ko = if (wo > 0) (wd + wo) / (2 * wo) else 0f
                for ((l, y, a) in diziler) { val n = l.size
                    for (i in l.indices) { val q = a * (0.4f + 0.6f * (i + 1f) / n) / n * 8f; dT[l[i]] += q * y * kd; oT[l[i]] += q * (1 - y) * ko
                        if (i > 0 && l[i - 1] != l[i]) { val j = l[i - 1] * KMAX + l[i]; dC[j] += q * y * kd * 2; oC[j] += q * (1 - y) * ko * 2 } } }
                fun lo(d: Float, o: Float) = ln((d + on / 2) / (o + on / 2))
                return Esleme(FloatArray(KMAX) { lo(dT[it], oT[it]) }, FloatArray(KMAX) { dT[it] + oT[it] }, FloatArray(KMAX * KMAX) { lo(dC[it], oC[it]) }, FloatArray(KMAX * KMAX) { dC[it] + oC[it] })
            }
        }
    }

    fun yaz(c: DataOutputStream) { c.writeInt(k); c.writeInt(Hece.D); for (m in merkez) for (x in m) c.writeFloat(x) }

    companion object {
        const val KMAX = 24
        /** Kümelemede ağırlığı olan ölçüler: görünürlük payları dışarıda kalır, onlar kalıp değil ölçüm koşuludur. */
        private val AGIRLIK = FloatArray(Hece.D) { k -> when (k) { Hece.GOZ_VAR, Hece.VUCUT_VAR, Hece.YER_X, Hece.YER_Y, Hece.YAKIN -> 0.3f; Hece.KIRPMA, Hece.KAPALI, Hece.DISARI, Hece.TELEFON, Hece.YOK, Hece.EKRAN, Hece.FOTO_DAGILMA, Hece.FOTO_ODAK -> 2.5f; else -> 1f } }
        private val ADLI = (0 until Hece.D).filter { it != Hece.GOZ_VAR && it != Hece.VUCUT_VAR }

        fun uzaklik(a: FloatArray, b: FloatArray): Float { var t = 0f; for (i in a.indices) { val d = (a[i] - b[i]) * AGIRLIK[i]; t += d * d }; return t }

        fun oku(c: DataInputStream): Oruntu { val k = c.readInt(); require(k in 1..KMAX && c.readInt() == Hece.D); return Oruntu(Array(k) { FloatArray(Hece.D) { c.readFloat() } }) }

        /**
         * Ölçeklenmiş hecelerden sözlük. Kalıp sayısı veriyle büyür: her kalıba ortalama en az 40 hece düşer. Eğitim modunda
         * birden çok başlangıçla denenir, en düşük iç uzaklık kalır.
         */
        fun kur(x: List<FloatArray>, tohum: Int, deneme: Int = 3, devir: Int = 25): Oruntu? {
            if (x.size < 120) return null
            val k = (x.size / 40).coerceIn(6, KMAX); val r = Random(tohum); var en: Oruntu? = null; var enHata = Double.MAX_VALUE
            val ornek = if (x.size > 6000) List(6000) { x[r.nextInt(x.size)] } else x
            repeat(deneme) {
                val m = ArrayList<FloatArray>(); m.add(ornek[r.nextInt(ornek.size)].copyOf())
                val d = FloatArray(ornek.size) { uzaklik(ornek[it], m[0]) }
                while (m.size < k) { var t = 0.0; for (v in d) t += v; var q = r.nextDouble() * t; var s = 0
                    while (s < d.size - 1 && q > d[s]) { q -= d[s]; s++ }
                    m.add(ornek[s].copyOf()); for (i in d.indices) d[i] = min(d[i], uzaklik(ornek[i], m.last())) }
                val o = Oruntu(m.toTypedArray()); val ata = IntArray(ornek.size); var hata = 0.0
                repeat(devir) { hata = 0.0
                    val top = Array(k) { FloatArray(Hece.D) }; val n = IntArray(k)
                    for (i in ornek.indices) { val a = o.kalip(ornek[i]); ata[i] = a; n[a]++; hata += uzaklik(ornek[i], o.merkez[a]); for (j in 0 until Hece.D) top[a][j] += ornek[i][j] }
                    for (a in 0 until k) if (n[a] > 0) for (j in 0 until Hece.D) o.merkez[a][j] = top[a][j] / n[a] else o.merkez[a] = ornek[r.nextInt(ornek.size)].copyOf() }
                if (hata < enHata) { enHata = hata; en = o }
            }
            return en
        }
    }
}

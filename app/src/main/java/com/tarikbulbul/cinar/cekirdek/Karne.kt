package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * Karne: her sorudan hemen önce sistemin ne düşündüğü yazılır, sonra kullanıcının yanıtı eklenir. Model bu yanıtı ancak daha
 * sonra öğrenir. Bu yüzden buradaki sonuç ezberle yükselmez, gerçek başarıdır (önce sına, sonra öğren).
 *
 * Üç işe yarar: derin ağın karardaki payı, fazla iyimserlik ile fazla katılık arasındaki denge, haftalık gelişim.
 */
class Karne {
    /** l'ler dağılma lehine log-olasılık oranı, son bir dakikanın ortalaması. Bilinmeyen NaN. dalgin: sistemin son kararı, 0-1. */
    class Not(val z: Long, val rastgele: Boolean, val etiket: Int, val eski: Float, val hareket: Float, val derin: Float, val son: Float, val dalgin: Float)

    /** iyimser: "odakta" denip dağılma çıkanlar. kati: "dağılmış" denip odak çıkanlar. */
    class Hafta(val hafta: Int, val yanit: Int, val dogru: Int, val iyimser: Int, val kati: Int)

    val notlar = ArrayList<Not>()

    fun ekle(n: Not) { notlar.add(n); while (notlar.size > EN_COK) notlar.removeAt(0) }

    /** Kullanıcı yanıtını düzeltti, [Etiket.YOK]: sildi. Yargılar ve sorunun rastgele seçilmiş olması değişmez. Dönüş: değişen var mı. */
    fun duzelt(z: Long, eski: Int, yeni: Int): Boolean { var d = false
        for (i in notlar.indices.reversed()) { val n = notlar[i]; if (n.z == z && n.etiket == eski) { d = true; if (yeni == Etiket.YOK) notlar.removeAt(i) else notlar[i] = Not(n.z, n.rastgele, yeni, n.eski, n.hareket, n.derin, n.son, n.dalgin) } }
        return d }

    private fun esk(z: Long, simdi: Long) = exp(-(simdi - z).coerceAtLeast(0) / (YARI_OMUR / 0.6931f))
    private fun kayip(l: Float, dagilma: Boolean): Float { val p = OdakModeli.sigmoid(if (dagilma) l else -l); return -ln(p.coerceAtLeast(0.02f)) }

    /**
     * Derin ağın payını çarpan sayı, 0,3-1,5. Kullanıcının yanıtlarında eldeki yöntemden daha çok yanıldıysa küçülür, daha az
     * yanıldıysa büyür. Dağılma yanıtları seyrektir, bu yüzden daha ağır sayılır.
     */
    fun derinCarpani(simdi: Long): Float {
        val l = notlar.filter { it.etiket != Etiket.KISMEN && !it.derin.isNaN() && !it.eski.isNaN() }; if (l.isEmpty()) return 1f
        val nd = l.count { it.etiket == Etiket.DAGILMA }; val agir = ((l.size - nd).toFloat() / max(1, nd)).coerceIn(1f, 4f)
        var w = 0f; var f = 0f
        for (n in l) { val d = n.etiket == Etiket.DAGILMA; val q = esk(n.z, simdi) * (if (n.rastgele) 1f else 0.5f) * if (d) agir else 1f
            val once = if (n.hareket.isNaN()) n.eski else (n.eski + n.hareket) / 2; w += q; f += q * (kayip(once, d) - kayip(n.derin, d)) }
        return (1f + f / (w + 6f) * 2f).coerceIn(0.3f, 1.5f)
    }

    /**
     * Denge: karara eklenen küçük kayma. Artı: daha dikkatli ol, eksi: daha hoşgörülü ol. Yalnız rastgele anlardaki sorulardan
     * çıkar. Uyarı anları ve modelin seçtiği anlar bütün günü temsil etmez, onlar dengeyi bir yana çekerdi.
     */
    fun denge(simdi: Long): Float {
        var od = 0f; var kati = 0f; var dg = 0f; var iyimser = 0f
        for (n in notlar) if (n.rastgele && n.etiket != Etiket.KISMEN) { val q = esk(n.z, simdi)
            if (n.etiket == Etiket.ODAK) { od += q; if (n.dalgin > 0.5f) kati += q } else { dg += q; if (n.dalgin <= 0.5f) iyimser += q } }
        // İki oran da ortak yanılma oranından başlar, en çok onda birden. Hiç dağılma yanıtı yoksa iyimserlik hakkında bilgi de yoktur: hep "odaktaydım"
        // diyen ve sistemin hep doğru bildiği kişiye sistem katılaşmaz.
        val ortak = ((iyimser + kati + 1f) / (dg + od + 5f)).coerceAtMost(0.1f)
        val f = (iyimser + ON * ortak) / (dg + ON) - (kati + ON * ortak) / (od + ON)
        return if (abs(f) < 0.06f) 0f else (f * 1.2f).coerceIn(-0.6f, 0.6f)
    }

    private fun ozet(h: Int, l: List<Not>): Hafta { val q = l.filter { it.etiket != Etiket.KISMEN }
        return Hafta(h, q.size, q.count { (it.dalgin > 0.5f) == (it.etiket == Etiket.DAGILMA) }, q.count { it.dalgin <= 0.5f && it.etiket == Etiket.DAGILMA }, q.count { it.dalgin > 0.5f && it.etiket == Etiket.ODAK }) }

    /** Yalnız rastgele sorular: bütün günü temsil eden bunlardır. */
    fun haftalar(simdi: Long, adet: Int): List<Hafta> = notlar.filter { it.rastgele && Ani.haftasi(it.z) > Ani.haftasi(simdi) - adet }.groupBy { Ani.haftasi(it.z) }.toSortedMap().map { (h, l) -> ozet(h, l) }
    fun toplam(simdi: Long): Hafta = ozet(0, notlar.filter { it.rastgele && simdi - it.z < 28 * 86_400_000L })

    /** Aynı sorularda derin ağ ile eski yöntem. Dağılma yanıtı seyrek olduğu için iki yanıtın başarısı ayrı ayrı alınıp ortalanır. */
    class Karsi(val n: Int, val derin: Int, val eski: Int, val haftaSayisi: Int, private val derinOran: Float, private val eskiOran: Float, private val iki: Boolean) {
        /** Söz söylemeye yeter mi: en az üç hafta, yirmi yanıt, iki yanıttan da var. */
        val yeter: Boolean get() = iki && haftaSayisi >= 3 && n >= 20
        val derinIyi: Boolean get() = derinOran > eskiOran
    }
    fun karsi(simdi: Long): Karsi {
        val l = notlar.filter { it.rastgele && it.etiket != Etiket.KISMEN && !it.derin.isNaN() && simdi - it.z < 42 * 86_400_000L }
        fun d(x: Float, n: Not) = (x > 0) == (n.etiket == Etiket.DAGILMA)
        // Eski: ağ eklenmeden önceki karar, yani belirtiler ile varsa hareket modeli.
        fun once(n: Not) = if (n.hareket.isNaN()) n.eski else (n.eski + n.hareket) / 2
        val g = l.groupBy { it.etiket }.values; fun oran(f: (Not) -> Boolean) = g.map { q -> q.count(f).toFloat() / q.size }.average().toFloat()
        return Karsi(l.size, l.count { d(it.derin, it) }, l.count { d(once(it), it) }, l.map { Ani.haftasi(it.z) }.distinct().size, oran { d(it.derin, it) }, oran { d(once(it), it) }, g.size == 2)
    }

    fun yaz(): String = notlar.joinToString("\n") { "${it.z} ${if (it.rastgele) 1 else 0} ${it.etiket} ${it.eski} ${it.hareket} ${it.derin} ${it.son} ${it.dalgin}" }
    fun oku(m: String) { notlar.clear(); for (s in m.split('\n')) { val p = s.split(' '); if (p.size != 8) continue
        val n = Not(p[0].toLongOrNull() ?: continue, p[1] == "1", p[2].toIntOrNull() ?: continue, p[3].toFloatOrNull() ?: continue, p[4].toFloatOrNull() ?: Float.NaN, p[5].toFloatOrNull() ?: Float.NaN, p[6].toFloatOrNull() ?: continue, p[7].toFloatOrNull() ?: continue)
        if (n.z > 0 && n.etiket in Etiket.ODAK..Etiket.DAGILMA && n.eski.isFinite() && n.dalgin in 0f..1f && !n.derin.isInfinite() && !n.hareket.isInfinite()) notlar.add(n) } }

    private companion object { const val EN_COK = 1_200; const val YARI_OMUR = 28 * 86_400_000f; const val ON = 10f }
}

package com.tarikbulbul.cinar.cekirdek

import kotlin.math.max

/**
 * Fotoğraf etiketlerinden oy: anın, kullanıcının "dağılma" ve "odak" dediği fotoğraflara benzerliği.
 *
 * Benzerlik fotoğrafın çekildiği güne ayrı ayrı ölçülür ve öyle saklanır. Anın kendi gününün fotoğrafları sayılmaz: aynı oturuşun yanıtını ele
 * verirdi ve etiketçi olduğundan güvenilir görünürdü. Öğrenen üyeden saklanan günlerin fotoğrafları da o üyenin etiketine girmez ([oy]).
 */
class FotoTanigi private constructor(/** Fotoğrafların çekildiği günler. */ val gunler: LongArray, private val izler: List<FotoIzi>) {
    /** p: [Akis.pencere]. Dönüş: gün başına dağılma ve odak benzerliği, 0-1. O gün o türden fotoğraf yoksa NaN. Kişi yeterince görünmüyorsa null. */
    fun olc(p: FloatArray): FloatArray? {
        val t = FloatArray(gunler.size * 2); var n = 0; var adim = 0; val h = FloatArray(Hece.D) { Float.NaN }
        for (b in 0 until p.size - Akis.KANAL + 1 step Akis.KANAL * SEYREK) { adim++
            if (!FotoKanali.satir(p, b, h)) continue
            n++; for ((i, z) in izler.withIndex()) { val (d, o) = z.benzerlik(h, null); t[2 * i] += d; t[2 * i + 1] += o } }
        if (n * 3 < adim || n == 0) return null
        for (i in izler.indices) { t[2 * i] = if (izler[i].dagilmaVar) t[2 * i] / n else Float.NaN; t[2 * i + 1] = if (izler[i].odakVar) t[2 * i + 1] / n else Float.NaN }
        return t
    }

    companion object {
        /** Saklanan gün sayısı: en çok fotoğrafı olanlar. */
        const val EN_COK_GUN = 8
        /** Saniyede bir satıra bakılır. */
        private const val SEYREK = 5
        /** Benzemeyen an için konuşulmaz; iki türe de benzeyen an için de. Ölçülmedi, tutucu seçildi. */
        private const val EN_AZ = 0.5f; private const val FARK = 0.15f
        private const val GUN = 86_400_000L

        /** bas, son: etiketlenecek kaydın süresi. Çekildiği gün bilinmeyen fotoğraf alınmaz. Uygun fotoğraf yoksa null. */
        fun kur(l: List<AgFoto>, bas: Long, son: Long): FotoTanigi? {
            val g = l.filter { it.z > 0L && it.gun != bas / GUN && it.gun != son / GUN }.groupBy { it.gun }.entries.sortedByDescending { it.value.size }.take(EN_COK_GUN).sortedBy { it.key }
                .map { (k, q) -> k to FotoIzi(q.filter { it.dagilma }.map { it.kare }, q.filter { !it.dagilma }.map { it.kare }) }.filter { !it.second.bos }
            return if (g.isEmpty()) null else FotoTanigi(LongArray(g.size) { g[it].first }, g.map { it.second })
        }

        /** Etiketçinin oyu. v: [olc]. gorulmez: fotoğrafları sayılmayacak günler. İki türden de fotoğraf yoksa NaN. */
        fun oy(v: FloatArray?, gunler: LongArray, gorulmez: (Long) -> Boolean = { false }): Float {
            if (v == null) return Float.NaN
            var d = Float.NaN; var o = Float.NaN
            for (i in gunler.indices) if (!gorulmez(gunler[i])) { v[2 * i].let { if (!it.isNaN()) d = if (d.isNaN()) it else max(d, it) }; v[2 * i + 1].let { if (!it.isNaN()) o = if (o.isNaN()) it else max(o, it) } }
            return if (d.isNaN() || o.isNaN()) Float.NaN else if (d >= EN_AZ && d - o >= FARK) 1f else if (o >= EN_AZ && o - d >= FARK) -1f else Etiketci.CEKIMSER
        }
    }
}

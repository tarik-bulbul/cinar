package serbest

import kotlin.system.exitProcess

/** Boş: kesin sınamalar. etiket N, yanit N, teshis N, egitim N [soru] [ilk kişi]: yapay kişilerde ölçüm. */
fun main(a: Array<String>) {
    val n = a.getOrNull(1)?.toIntOrNull() ?: 8
    when (a.firstOrNull()) {
        null -> exitProcess(if (kesin()) 0 else 1)
        "etiket" -> etiketOlc(n)
        "yanit" -> yanitOlc(n)
        "teshis" -> teshis(n)
        "aykiri" -> aykiriOlc(n)
        "bicim" -> bicimOlc(n, a.getOrNull(2)?.toInt() ?: 0)
        "yonerge" -> yonergeOlc(n, a.getOrNull(2)?.toInt() ?: 60, a.getOrNull(3)?.toInt() ?: 0)
        "depo" -> depoOlc(veri.Bolum.entries.first { it.ad == a[1] }, veri.Denetim.valueOf(a[2]), "agsiz" in a, a.getOrNull(3)?.takeIf { it != "agsiz" })
        "fark" -> depoFark(a[1], a[2])
        "egitim" -> egitimOlc(n, a.getOrNull(2)?.toInt() ?: 10, a.getOrNull(3)?.toInt() ?: 0)
        else -> { println("etiket | yanit | teshis | egitim | aykiri | yonerge | bicim"); exitProcess(2) }
    }
    exitProcess(0)
}

package serbest

import kotlin.system.exitProcess

/** Boş: kesin sınamalar. etiket N, yanit N, teshis N, egitim N [soru] [ilk kişi]: yapay kişilerde ölçüm. */
fun main(a: Array<String>) {
    val n = a.getOrNull(1)?.toInt() ?: 8
    when (a.firstOrNull()) {
        null -> exitProcess(if (kesin()) 0 else 1)
        "etiket" -> etiketOlc(n)
        "yanit" -> yanitOlc(n)
        "teshis" -> teshis(n)
        "aykiri" -> aykiriOlc(n)
        "bicim" -> bicimOlc(n, a.getOrNull(2)?.toInt() ?: 0)
        "yonerge" -> yonergeOlc(n, a.getOrNull(2)?.toInt() ?: 60, a.getOrNull(3)?.toInt() ?: 0)
        "acilar" -> acilarOlc(n, a[2].toInt())
        "karar" -> kararOlc(n, a[2].toInt(), a.getOrNull(3) ?: "", a.drop(4))
        "agsakla" -> kisiler(n) { i -> val c = agAl(UcAci(i + a[2].toInt(), ters = a.getOrNull(3) ?: ""), a.getOrNull(3) ?: "olagan"); println("${i + a[2].toInt()} ${c.neden} ${c.sure / 1000} sn") }
        "ogrenme" -> ogrenmeOlc(n, a.getOrNull(2)?.toInt() ?: 0, a.drop(3).toSet())
        "egitim" -> egitimOlc(n, a.getOrNull(2)?.toInt() ?: 10, a.getOrNull(3)?.toInt() ?: 0)
        else -> { println("etiket | yanit | teshis | egitim | aykiri | yonerge | bicim"); exitProcess(2) }
    }
    exitProcess(0)
}

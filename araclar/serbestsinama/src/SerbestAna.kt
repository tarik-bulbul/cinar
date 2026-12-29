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
        "egitim" -> egitimOlc(n, a.getOrNull(2)?.toInt() ?: 10, a.getOrNull(3)?.toInt() ?: 0)
        else -> { println("etiket | yanit | teshis | egitim"); exitProcess(2) }
    }
    exitProcess(0)
}

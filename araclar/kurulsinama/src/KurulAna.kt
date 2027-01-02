package kurul

import kotlin.system.exitProcess

/** Boş: kesin sınamalar. olcum N: N tohumla yapay ölçüm. serbest N G: serbest eğitimin yanıtlarıyla, günde G olağan yanıt. belge N G: eğitimin hemen ardından pay. */
fun main(a: Array<String>) {
    when (a.firstOrNull()) {
        null -> exitProcess(if (kesin()) 0 else 1)
        "olcum" -> olcum(a.getOrNull(1)?.toInt() ?: 16)
        "serbest" -> serbestOlcum(a.getOrNull(1)?.toInt() ?: 16, a.getOrNull(2)?.toInt() ?: 5)
        "belge" -> belgeOlcum(a.getOrNull(1)?.toInt() ?: 16, a.getOrNull(2)?.toInt() ?: 5, a.getOrNull(3)?.toFloat() ?: 0.42f, a.getOrNull(4)?.toInt() ?: 0)
        else -> { println("olcum N | serbest N G | belge N G"); exitProcess(2) }
    }
    exitProcess(0)
}

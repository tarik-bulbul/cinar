package kurul

import kotlin.system.exitProcess

/** Boş: kesin sınamalar. olcum N: N tohumla yapay ölçüm. */
fun main(a: Array<String>) {
    when (a.firstOrNull()) {
        null -> exitProcess(if (kesin()) 0 else 1)
        "olcum" -> olcum(a.getOrNull(1)?.toInt() ?: 16)
        else -> { println("olcum N"); exitProcess(2) }
    }
    exitProcess(0)
}

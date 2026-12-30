package sinama

import kotlin.system.exitProcess

private var dusen = 0; private var gecen = 0

/** Bir sınama. Koşul tutmazsa düştü yazılır, ötekiler sürer. */
fun sina(ad: String, f: () -> Boolean) {
    val s = try { f() } catch (e: Throwable) { e.printStackTrace(); false }
    if (s) gecen++ else dusen++
    println((if (s) "  geçti  " else "  DÜŞTÜ  ") + ad)
}

fun main() {
    println("\nTek dosya"); dosyaSinamalari()
    println("\nGeri yükleme"); geriYuklemeSinamalari()
    println("\nÜstüne ekleme"); birlesimSinamalari()
    println("\nİlk açılış kopyası"); kopyaSinamalari()
    println("\nFotoğraflar"); fotoSinamalari()
    println("\nİş ve açılar"); isSinamalari()
    println("\n$gecen geçti, $dusen düştü")
    exitProcess(if (dusen == 0) 0 else 1)
}

package sinama

import kotlin.system.exitProcess

private var dusen = 0; private var gecen = 0

/** Bir sınama. Koşul tutmazsa düştü yazılır, ötekiler sürer. */
fun sina(ad: String, f: () -> Boolean) {
    val s = try { f() } catch (e: Throwable) { e.printStackTrace(); false }
    if (s) gecen++ else dusen++
    println((if (s) "  geçti  " else "  DÜŞTÜ  ") + ad)
}

fun main(a: Array<String>) {
    val sec = a.ifEmpty { arrayOf("hata1", "hata2", "bozuk", "hata3", "dosya", "gecis", "foto", "depo") }.toSet()
    if ("hata1" in sec) { println("\nHata 1: ileri eğitim GRU'ya ulaşıyor mu"); hata1(); hata1Yeni() }
    if ("hata2" in sec) { println("\nHata 2: kapı"); hata2(); hata2Yeni() }
    if ("bozuk" in sec) { println("\nHata 2: bozuk adaya karşı koruma"); hata2Bozuk() }
    if ("hata3" in sec) { println("\nHata 3: sınama puanı ve pay"); hata3(); hata3Yeni() }
    if ("dosya" in sec) { println("\nDosya uyumu"); dosya() }
    if ("gecis" in sec) { println("\nGeçiş: 10 dakikalık bağlam, süreklilik, durumlar"); gecis() }
    if ("foto" in sec) { println("\nFotoğraf etiketleri"); foto() }
    if ("depo" in sec) { println("\nDerin ağın ve öğrencinin depoları"); derinDepo() }
    if ("saat" in sec) { println("\nBir saatlik ileri eğitimin katkısı (ölçüm)"); saat() }
    println("\n$gecen geçti, $dusen düştü")
    exitProcess(if (dusen == 0) 0 else 1)
}

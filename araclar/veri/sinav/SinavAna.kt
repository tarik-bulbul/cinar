package veri

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** Deponun tarifi: kişi başına tohum, zorluk ve gösteri farkı. Bu dosyadan (tohumlar.tsv) aynı depo kurulur. */
class Tarif(val bolum: Bolum, val no: Int, val tohum: Long, val zorluk: Int, val gosteri: Int) { val ad get() = "${bolum.ad}_%02d".format(no) }
fun tarifler(): List<Tarif> = File("tohumlar.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { val p = it.split('\t'); Tarif(Bolum.entries.first { b -> b.ad == p[0] }, p[1].toInt(), p[2].toLong(), p[3].toInt(), p[4].toInt()) }
fun sha(m: ByteArray) = MessageDigest.getInstance("SHA-256").digest(m).joinToString("") { "%02x".format(it) }
/** Makine ortaktır: iki iş parçacığı. */
fun <A, T> ikiser(l: List<A>, f: (A) -> T): List<T> { val h = Executors.newFixedThreadPool(2); return try { h.invokeAll(l.map { Callable { f(it) } }).map { it.get() } } finally { h.shutdown() } }
fun uret(t: Tarif) = Uret.kisi(t.no, t.bolum.ordinal, t.tohum, t.zorluk, t.gosteri)

fun main(args: Array<String>) {
    val is1 = args.firstOrNull() ?: "denetle"; val t0 = System.nanoTime();
    fun sure() = "%.1f sn".format((System.nanoTime() - t0) / 1e9)
    val bildirim = File("BILDIRIM.sha256")
    when (is1) {
        // kur: üretir, bildirimle karşılaştırır. kur yaz: bildirimi yeniler (yalnız yeni sürümde). Ad verilirse yalnız o bölüm.
        "kur" -> { Depo.yer.mkdirs(); val yaz = "yaz" in args; val sec = Bolum.entries.filter { it.ad in args }.ifEmpty { Bolum.entries }
            val eski = if (bildirim.exists()) bildirim.readLines().filter { it.isNotBlank() }.associate { it.substringAfter("  ") to it.substringBefore("  ") } else emptyMap(); val yeni = LinkedHashMap(eski)
            val l = ikiser(tarifler().filter { it.bolum in sec }) { t -> val m = Depo.icerik(uret(t)); val y = File(Depo.yer, t.ad + ".cvr"); val s = Depo.sikistir(m); y.writeBytes(s); Triple(t.ad, sha(m), s.size) }
            for ((a, s, _) in l) yeni["$a.cvr"] = s
            val fark = l.filter { (a, s, _) -> eski["$a.cvr"] != s }; if (yaz) bildirim.writeText(yeni.entries.joinToString("\n") { "${it.value}  ${it.key}" } + "\n")
            println("${l.size} kişi, ${"%.1f".format(l.sumOf { it.third } / 1e6)} MB, ${sure()}"); if (!yaz && fark.isNotEmpty()) { println("BİLDİRİMLE UYUŞMUYOR: " + fark.joinToString { it.first }); kotlin.system.exitProcess(1) } else println(if (yaz) "bildirim yazıldı" else "bildirimle aynı") }
        // denetle: diskteki dosyaların içeriği bildirimle aynı mı.
        "denetle" -> { val l = ikiser(bildirim.readLines().filter { it.isNotBlank() }) { val f = File(Depo.yer, it.substringAfter("  ")); f.name to (f.exists() && sha(Depo.ac(f.readBytes())) == it.substringBefore("  ")) }
            val k = l.filter { !it.second }; println("${l.size - k.size}/${l.size} dosya tuttu, ${sure()}"); if (k.isNotEmpty()) { println("TUTMAYAN: " + k.joinToString { it.first }); kotlin.system.exitProcess(1) } }
        "ornek" -> ornek()
        "sinav" -> { sinav(Bolum.entries.filter { it.ad in args }.ifEmpty { Bolum.entries }); println("\n${sure()}") }
        else -> error("kur | denetle | sinav | ornek")
    }
}

/** Kullanım örneği. */
fun ornek() {
    for (k in Depo.kisiler(Bolum.ELEME)) {
        val v = k.serbest.map { it.veri() }; val y = k.yanitlar
        println("${k.ad} zorluk ${k.zorluk} gösteri ${k.gosteri} | yönergeli ${v.sumOf { it.n } / 300} dk (${k.serbest.sumOf { it.bolumler.size }} bölüm), soru ${k.serbest.sumOf { it.sorular.size }} | ${k.gunler.size} gün, yanıt ${y.size}: dağılma ${y.count { it.yanit == 2 }}, kısmen ${y.count { it.yanit == 1 }}, gerçek dağılma ${y.count { it.gercek }} | sınama dağılma payı ${k.sinama.joinToString { "%.0f".format(it.pay(0, it.n) * 100) }}")
        val c = k.canli(aci = 2); c.iste(20); repeat(200) { c.satir() }; println("   canlı: gördü mü ${c.gorduMu()}, ne yapıyordun ${c.neYapiyordun(50, 200)}, gerçek pay ${c.pay(50, 200)}")
    }
}

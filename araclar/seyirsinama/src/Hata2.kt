package sinama

import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.util.stream.Collectors
import java.util.stream.IntStream
import kotlin.math.roundToInt

/** Modelin odak ve dağılma tanımasının ortalaması, yüzde. Diziler modelin hiç görmediği günlerden olmalı. */
fun denge(m: SeyirModeli, l: List<Dizi>): Float {
    fun d(q: List<Dizi>) = q.count { ((m.karar(it.x)?.l ?: 0f) > 0f) == (it.y > 0.5f) } * 100f / q.size
    return (d(l.filter { it.y < 0.5f }) + d(l.filter { it.y > 0.5f })) / 2
}

/** Bir deneyin sonucu. taze: eski modelin yepyeni günlerdeki dengesi. kapida: kapının ona verdiği puan. */
class KapiSonucu(val taze: Float, val kapida: Float, val adaylar: List<Aday>) { class Aday(val puan: Float, val taze: Float, val red: Boolean) }

private const val ADAY = 5
fun ayar(tohum: Int, gunluk: Boolean = false, agir: Boolean = false) = SeyirEgitimi.Ayar(agir, gunluk, 1, tohum)

/** ilkGun günlük yanıtla eski model, sonra üç gün daha eklenip beş aday (yalnız eğitim tohumu başka). */
fun kapiDene(tohum: Int, rastgele: Boolean, bozuk: Boolean = false, ilkGun: Int = 10): KapiSonucu {
    val k = YapayKisi(100 + tohum, 0.45f); fun gunler(a: Int, b: Int, yanlis: Float) = (a until b).flatMap { k.gun(20_400L + it, tohum, 7, 0.4f, yanlis, rastgele) }
    val eskiVeri = gunler(0, ilkGun, 0.15f); val taze = gunler(200, 300, 0f); val an = (20_400L + ilkGun) * 86_400_000L
    val m = egitAnda(eskiVeri, null, ayar(tohum + 1), an).model ?: error("ilk model çıkmadı")
    // Üç yeni günde kullanımdaki model eskisidir: arşivde onun canlı yargısı durur.
    val yeniVeri = eskiVeri + canliYaz(gunler(ilkGun, ilkGun + 3, 0.15f), m)
    // Bozuk aday: etiketler doğru, ölçüler başka anlarınkiyle karışmış.
    val veri = if (!bozuk) yeniVeri else yeniVeri.map { it.x }.shuffled(kotlin.random.Random(tohum)).let { x -> yeniVeri.mapIndexed { i, d -> baskaDizi(d, x[i]) } }
    var kapida = 0f
    val l = (0 until ADAY).map { a -> val c = egitAnda(veri, m, ayar(50 + tohum * 10 + a), an + 3 * 86_400_000L); val (e, y) = kapiPuani(m, c, veri); kapida += e / ADAY
        // Reddedilen adayın kendisi dönmez: aynı aday karşılaştırmasız kurulup yepyeni günlerde ölçülür.
        val s = c.model ?: SeyirEgitimi.egit(veri, null, null, onModel, ayar(50 + tohum * 10 + a)).model!!
        KapiSonucu.Aday(y, denge(s, taze), c.neden == SeyirEgitimi.Neden.KOTU) }
    return KapiSonucu(denge(m, taze), kapida, l)
}

fun <T> kosut(n: Int, f: (Int) -> T): List<T> = IntStream.rangeClosed(1, n).parallel().mapToObj { f(it) }.collect(Collectors.toList())

fun kapiYaz(l: List<KapiSonucu>) { for ((i, s) in l.withIndex()) println("         tohum ${i + 1}: eski model yepyeni günlerde %${s.taze.roundToInt()}, kapıda %${s.kapida.roundToInt()} | adaylar kapıda/yepyeni günlerde: " + s.adaylar.joinToString(" ") { "${it.puan.roundToInt()}/${it.taze.roundToInt()}${if (it.red) " red" else ""}" }) }

fun hata2() {
    val r = kosut(8) { kapiDene(it, true) }; kapiYaz(r)
    val fark = r.map { it.kapida - it.taze }.average()
    sina("rastgele etiket, 8 tohum: kapının eski modele verdiği puan yepyeni günlerdekinden ortalama ${"%.1f".format(fark)} farklı (sınır 5)") { kotlin.math.abs(fark) < 5 }
    val a = kosut(8) { kapiDene(it, false) }; kapiYaz(a)
    val hep = a.flatMap { s -> s.adaylar.map { s to it } }; val red = hep.count { it.second.red }; val bosuna = hep.count { (s, q) -> q.red && q.taze >= s.taze }
    println("         ${hep.size} aday, $red red. Yepyeni günlerde eskisinden iyi ya da eşit olduğu hâlde reddedilen: $bosuna. Kabul edilenlerden eskisinden 4 puandan çok kötü olan: ${hep.count { (s, q) -> !q.red && q.taze < s.taze - 4 }}")
    sina("anlamlı veri, 8 tohum: haksız red en çok %10") { bosuna * 10 <= hep.size }
}

/** Az yanıtta puanlar çok oynar, kötülük kanıtlanamaz: yakalama oranı yanıt sayısıyla artar. */
fun hata2Bozuk() {
    for ((g, enAz) in listOf(10 to 32, 20 to 38)) { val b = kosut(8) { kapiDene(it, false, bozuk = true, ilkGun = g) }; kapiYaz(b); val br = b.flatMap { it.adaylar }.count { it.red }
        sina("bilerek bozulmuş aday, $g günlük yanıt: 40 adayın $br tanesi reddedildi (en az $enAz)") { br >= enAz } }
}

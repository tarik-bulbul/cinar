package sinama

import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.HeceKaydi
import com.tarikbulbul.cinar.cekirdek.SeyirEtiketi
import kotlin.random.Random

private const val GUN = 86_400_000L

/** Bir günün yanıtları, arşiv ve etiket biçiminde. */
fun gunYanitlari(k: YapayKisi, z0: Long, tohum: Int, odak: Int, dagilma: Int): Pair<List<HeceKaydi>, List<SeyirEtiketi>> {
    val gn = k.Gun(Random(tohum)); val h = ArrayList<HeceKaydi>(); val e = ArrayList<SeyirEtiketi>()
    for ((i, d) in (List(odak) { false } + List(dagilma) { true }).shuffled(Random(tohum)).withIndex()) {
        val son = z0 + i * 1_200_000L
        for ((j, x) in gn.yanitHeceleri(d).withIndex()) h.add(HeceKaydi(son - (44 - j) * 4_000L, z0, 0, 1, 1, 50, -1, x))
        e.add(SeyirEtiketi(son + 2_000L, if (d) Etiket.DAGILMA else Etiket.ODAK, 0, z0, 1, 1, 0, false))
    }
    return h to e
}

/** Bu bölümdeki sınamalar eski kodla da derlenir: hatanın kendisini gösterirler. */
fun hata1() {
    sina("tek ileri eğitim, başka yanıt yok: kişisel model çıkıyor") {
        val d = Duzen(); d.ileriKoy(1, 1, YapayKisi(1, 0.4f).ileri(1)); d.ac(); d.seyirci.agirIste(d.t); d.ilerle(5)
        println("         kişisel model: ${d.seyirci.kisisel != null}, günlük: ${d.nedenler}"); d.seyirci.kisisel != null }
    sina("en kısa kayıt (20 dk çalışma, 3 dk dağılma): kişisel model çıkıyor") {
        val d = Duzen(); d.ileriKoy(1, 1, YapayKisi(2, 0.4f).ileri(2, 20, 3)); d.ac(); d.seyirci.agirIste(d.t); d.ilerle(5); d.seyirci.kisisel != null }
    sina("eskiden aynı bölüme düşen iki kayıt: kişisel model çıkıyor") {
        fun bolum(g: Long) = Math.floorMod(g * 2654435761L xor (g ushr 7), 3L)
        fun g(i: Int) = 1_000_000L + i * 1000L + 1
        val j = (2..9).first { bolum(g(it)) == bolum(g(1)) }
        val d = Duzen(); d.ileriKoy(1, 1, YapayKisi(1, 0.4f).ileri(1)); d.ileriKoy(j, 1, YapayKisi(1, 0.4f).ileri(3)); d.ac(); d.seyirci.agirIste(d.t); d.ilerle(5)
        println("         kayıtlar: 1 ve $j"); d.seyirci.kisisel != null }
    sina("bütün yanıtlar tek günde: sessizce bitmiyor, nedeni günlüğe yazılıyor") {
        val d = Duzen(); val z0 = d.t / GUN * GUN - 2 * GUN + 21_600_000L; val (h, e) = gunYanitlari(YapayKisi(3, 0.4f), z0, 3, 14, 8); d.yanitKoy(h, e)
        d.ac(); d.seyirci.yanit(d.t - 40 * GUN, Etiket.ODAK, false); d.ilerle(5)
        println("         günlük: ${d.nedenler}"); d.nedenler.isNotEmpty() && d.nedenler[0] !in 0..3 }
    sina("tablet ısınınca ileri eğitim isteği kaybolmuyor") {
        val d = Duzen(); d.ileriKoy(1, 1, YapayKisi(1, 0.4f).ileri(1)); d.ac(); d.isinma = 20; d.seyirci.agirIste(d.t); d.ilerle(5)
        val yarim = d.sicak && d.seyirci.kisisel == null; d.isinma = 0; d.sicak = false; d.ilerle(2 * 3600, 60)
        yarim && d.seyirci.kisisel != null }
    sina("eğitim sürerken uygulama kapanınca ileri eğitim isteği kaybolmuyor") {
        val d = Duzen(); d.ileriKoy(1, 1, YapayKisi(1, 0.4f).ileri(1)); d.ac(); d.isinma = 20; d.seyirci.agirIste(d.t); d.ilerle(5)
        val e = d.kapatAc(); e.ilerle(2 * 3600, 60); d.seyirci.kisisel == null && e.seyirci.kisisel != null }
}

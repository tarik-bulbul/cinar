package serbest

import com.tarikbulbul.cinar.cekirdek.*
import kotlin.random.Random

/** Öz eğitimin veri yolu ve genel gruplama. Başarısını değil, güvencelerini sınar. */
internal fun ozSinama() {
    val o = yonergeliOturum(Kisi(4), 40, temel = null).akis.s; val l = o.etiketsiz()
    sina("etiketsiz süre: pencere var, gösteriye değmiyor") { l.size > 10 && l.all { b -> o.bloklar.none { it.b < b + Akis.PENCERE && it.s > b } } }
    sina("etiketsiz süre: pencereler örtüşmüyor, kopukluk aşmıyor") { l.zipWithNext().all { (a, b) -> b - a >= Akis.PENCERE } && l.all { b -> (b + 1 until b + Akis.PENCERE).none { o.akis.kopuk[it] } } }
    val c = l[l.size / 2]; o.yanit(c, c + Akis.PENCERE, true)
    sina("etiketsiz süre: kullanıcının yanıtladığı an alınmaz") { c !in o.etiketsiz() && o.etiketsiz().size < l.size }

    // Birbirinden ayrı iki davranış; son etiketsiz an ikisine de benzemez.
    val r = Random(3); val gun = Kisi(4).gun
    fun pencere(d: Boolean, uc: Boolean = false): FloatArray { val a = Akis(); gun.satirlar(d, Akis.PENCERE).forEachIndexed { i, v -> if (uc) for (k in 0 until Akis.DISARI) v[k] = if (r.nextBoolean()) 40f else -40f; a.ekle(v, i == 0) }; return a.pencere(0) }
    val onayli = List(48) { OzGruplama.Onayli(pencere(it % 8 < 4), 0, 1, it / 4, it % 8 < 4) }; val un = List(90) { OzGruplama.An(pencere(it % 3 == 0, it == 89), 0, 1) }
    val g = OzGruplama(onayli, un, listOf(true, false, false, false)); val hepsi = listOf(g.sec(g.pYayma), g.sec(g.pKume), g.sec(listOf(g.pYayma, g.grup)))
    sina("gruplama: hiçbir an silinmez, listeler ayrıktır") { hepsi.all { a -> val t = a.kullanilan.keys.toList() + a.tekrar + a.bekleyen + a.kalan; t.size == un.size && t.toSet() == un.indices.toSet() } }
    sina("gruplama: uç an kullanılmaz, bekleyenlerde durur") { hepsi.all { 89 in it.bekleyen && 89 !in it.kullanilan } }
    sina("gruplama: az olan sınıf da seçilir") { g.sec(g.pYayma).kullanilan.let { q -> q.any { it.value } && q.any { !it.value } } }
    sina("gruplama: birbirine zıt iki yöntem hiçbir ana birlikte dağılma demez") { g.sec(listOf(g.pYayma, FloatArray(un.size) { -g.pYayma[it] })).kullanilan.none { it.value } }
}

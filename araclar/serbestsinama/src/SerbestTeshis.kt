package serbest

import com.tarikbulbul.cinar.cekirdek.Serbest

/** Kişi kişi döküm: hangi yöntem nerede yanılıyor. */
fun teshis(n: Int) {
    kisiler(n) { no -> val k = Kisi(no); val (s, canli) = oynat(k.oturum, k.temel, k.fotolar)
        val g = s.akis.baslar(60, 0, s.n - Serbest.GECIKME).mapNotNull { b -> gercek(k.oturum, b)?.let { b to it } }
        val m = YapayMotor(k.temel, k.fotolar)
        fun yuz(l: List<Pair<Boolean, Boolean>>): String { val a = l.filter { it.first }; val b = l.filter { !it.first }; return "dağ ${a.count { it.second } * 100 / a.size.coerceAtLeast(1)} odak ${b.count { !it.second } * 100 / b.size.coerceAtLeast(1)}" }
        val h = g.map { (b, y) -> y to (k.temel?.karar(s.akis.pencere(b))?.let { it.l > 0 } ?: false) }
        val pay = g.map { (b, _) -> k.temel?.karar(s.akis.pencere(b))?.pay ?: 0f }.average()
        val e = g.groupBy { (b, y) -> y to s.etiket(b).durum }.mapValues { it.value.size }
        val dis = g.groupBy { it.second }.mapValues { (_, l) -> l.map { (b, _) -> (b until b + 120).count { s.akis[it, 17] > 0.5f } / 1.2 }.average().toInt() }
        "no $no guc ${k.temel?.sonuc?.guc} pay %.2f | hareket ${yuz(h)} | canlı ${yuz(g.map { (b, y) -> y to (canli[b + 60] > 0.5f) })} | yumuşak ${yuz(g.map { (b, y) -> y to (s.p[b + 60] > 0.5f) })} | dış%% odak ${dis[false]} dağ ${dis[true]} | $e".format(pay)
    }.forEach(::println)
}

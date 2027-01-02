package serbest

import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.Serbest
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random
import sinama.YapayKisi

const val ZORLUK = 0.55f
private fun f(x: Double) = if (x.isNaN()) "  –  " else "%5.1f".format(x * 100)
/** Kişileri çekirdek sayısınca birlikte yürütür. */
fun <T> kisiler(n: Int, f: (Int) -> T): List<T> { val h = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()); return try { h.invokeAll((1..n).map { Callable { f(it) } }).map { it.get() } } finally { h.shutdown() } }
fun ort(l: List<DoubleArray>) = DoubleArray(l[0].size) { i -> l.map { it[i] }.filter { !it.isNaN() }.average() }
fun ortHata(l: List<Double>): Double { val m = l.average(); return kotlin.math.sqrt(l.sumOf { (it - m) * (it - m) } / (l.size - 1).coerceAtLeast(1) / l.size) }

class Kisi(val no: Int) {
    val r = Random(no * 31L + 7); val k = YapayKisi(no, ZORLUK)
    val ileri = k.ileri(no); val temel: Davranis? = Davranis.egit(listOf(Davranis.Kayit(ileri)), harita, 1)
    val gun = k.Gun(Random(no * 977L + 3)); val oturum = serbestOturum(gun, r, 60)
    /** Kullanıcının etiketlediği fotoğraflar: yarısı bu günden, yarısı başka günden. */
    val fotolar = List(12) { i -> val d = i % 2 == 1; val g = if (i % 4 < 2) gun else k.Gun(Random(no * 1000L + i)); kare(g.satirlar(d, 5).first { !it[0].isNaN() }) to d }
    fun denge(l: List<Pair<Boolean, Boolean>>): Double { val a = l.filter { it.first }; val b = l.filter { !it.first }; return if (a.isEmpty() || b.isEmpty()) Double.NaN else (a.count { it.second }.toDouble() / a.size + b.count { !it.second }.toDouble() / b.size) / 2 }
}

/** Birinci ölçüm: kendi kendine verilen etiketler ne kadar doğru, ne kadarını kapsıyor. */
fun etiketOlc(n: Int) {
    val s = kisiler(n) { no -> val k = Kisi(no); val o = k.oturum
        val (s0, canli) = oynat(o, k.temel, emptyList()); val (s1, _) = oynat(o, k.temel, k.fotolar)
        val g = s1.akis.baslar(60, 0, s1.n - Serbest.GECIKME).mapNotNull { b -> gercek(o, b)?.let { b to it } }
        fun ort(a: FloatArray, b: Int): Float { var t = 0f; for (i in b until b + 120) t += a[i]; return t / 120 }
        val e = g.map { (b, y) -> s1.etiket(b) to y }; val a = e.filter { it.first.durum != Serbest.Durum.BELIRSIZ }
        fun dogru(l: List<Pair<Serbest.Etiketli, Boolean>>, d: Serbest.Durum) = l.filter { it.first.durum == d }.let { q -> if (q.isEmpty()) Double.NaN else q.count { it.second == (d == Serbest.Durum.DAGILMA) }.toDouble() / q.size }
        // Karşılaştırma yapılmasa: yalnız olasılık eşiği.
        val yalin = e.filter { it.first.p > Serbest.EMIN || it.first.p < 1 - Serbest.EMIN }
        // Sorulan anlarda ve bütün anlarda modelin yanılma payı: soru doğru yere mi gidiyor.
        val sor = s1.sorulacaklar(emptyList(), 12).mapNotNull { b -> gercek(o, b)?.let { y -> (s1.etiket(b).p > 0.5f) != y } }
        doubleArrayOf(k.denge(g.map { (b, y) -> y to (ort(canli, b) > 0.5f) }), k.denge(g.map { (b, y) -> y to (ort(s0.p, b) > 0.5f) }), k.denge(g.map { (b, y) -> y to (ort(s1.p, b) > 0.5f) }),
            yalin.size.toDouble() / e.size, yalin.count { (it.first.p > 0.5f) == it.second }.toDouble() / yalin.size.coerceAtLeast(1), a.size.toDouble() / e.size, dogru(e, Serbest.Durum.ODAK), dogru(e, Serbest.Durum.DAGILMA),
            if (sor.isEmpty()) Double.NaN else sor.count { it }.toDouble() / sor.size, e.count { (it.first.p > 0.5f) != it.second }.toDouble() / e.size)
    }
    val m = ort(s)
    val adlar = listOf("Dengeli doğruluk: motorun canlı süzgeci", "Dengeli doğruluk: önceki ve sonraki satırlarla", "Dengeli doğruluk: fotoğraflar da katılınca", "Yalnız olasılık eşiği: kapsam", "Yalnız olasılık eşiği: doğruluk", "Karşılaştırmalı etiket: kapsam", "Karşılaştırmalı etiket: odak doğruluğu", "Karşılaştırmalı etiket: dağılma doğruluğu", "Sorulan anlarda modelin yanılması", "Bütün anlarda modelin yanılması")
    println("$n yapay kişi, 60 dk serbest oturum"); adlar.forEachIndexed { i, a -> println("  ${a.padEnd(50)} ${f(m[i])}  ±${f(ortHata(s.map { it[i] }.filter { !it.isNaN() }))}") }
}

/** Yanıtlar geldikçe bütün oturumun etiketi nasıl değişiyor. Yanıtlanan pencereler sayılmaz. */
fun yanitOlc(n: Int) {
    val adet = listOf(0, 5, 10, 15)
    val s = kisiler(n) { no -> val k = Kisi(no); val o = k.oturum; val (s, _) = oynat(o, k.temel, k.fotolar); val sorulan = ArrayList<Int>(); val c = ArrayList<Double>(); val hata = Random(no.toLong())
        for (a in adet) {
            while (sorulan.size < a) { val y = s.sorulacaklar(sorulan, 1).firstOrNull() ?: break; sorulan.add(y); var t = 0; for (i in y until y + 120) if (o.gercek[i]) t++; s.yanit(y, y + 120, (t > 60) != (hata.nextFloat() < 0.05f)) }
            val e = s.etiketler().filter { x -> sorulan.none { kotlin.math.abs(it - x.b) < 120 } }.mapNotNull { x -> gercek(o, x.b)?.let { x to it } }
            fun dogru(d: Serbest.Durum) = e.filter { it.first.durum == d }.let { q -> if (q.isEmpty()) Double.NaN else q.count { it.second == (d == Serbest.Durum.DAGILMA) }.toDouble() / q.size }
            c.addAll(listOf(k.denge(e.map { (x, y) -> y to (x.p > 0.5f) }), e.count { it.first.durum != Serbest.Durum.BELIRSIZ }.toDouble() / e.size, dogru(Serbest.Durum.ODAK), dogru(Serbest.Durum.DAGILMA), e.count { it.second && it.first.durum == Serbest.Durum.DAGILMA }.toDouble() / e.count { it.second }.coerceAtLeast(1)))
        }; c.toDoubleArray() }
    val m = ort(s); println("$n yapay kişi. yanıt | dengeli doğruluk | etiketlenen | odak etiketi doğru | dağılma etiketi doğru | bulunan dağılma"); adet.forEachIndexed { i, a -> println("  $a".padEnd(6) + (0 until 5).joinToString(" | ") { f(m[i * 5 + it]) }) }
}

/** Kullanıcının yanıtlarından akış: her yanıtın [b, s) satırları. */
fun yanitAkisi(a: Akis, l: List<Triple<Int, Int, Boolean>>, etiketli: Boolean = true) = Akis().also { y -> for ((b, s, d) in l) { val o = y.n; for (i in b until s) y.ekle(a.pencere(i, 1), i == b || a.kopuk[i]); if (etiketli || d) y.araliklar.add(Akis.Aralik(o, y.n, d, if (d) if (etiketli) Ad.DAGILMA else Ad.ADIM else Ad.ADSIZ, etiketli)) } }

/** İkinci ölçüm: bu etiketlerle yeniden eğitilen hareket modeli, hiç görmediği günlerde ne kazanıyor. */
fun egitimOlc(n: Int, soru: Int = 10, bas: Int = 0) {
    val adlar = listOf("Yalnız ileri eğitim", "+ rastgele yanıt, son 60 sn", "+ seçili yanıt, son 60 sn", "+ seçili yanıt, 60 sn içinde aynı durum", "+ seçili yanıt, çevresi 1 dk", "+ seçili yanıt, çevresi 2 dk", "+ seçili 60 sn + yanıta benzeyen öz etiket", "+ seçili 60 sn + bütün öz etiketler")
    val s = kisiler(n) { sira -> val no = sira + bas; val k = Kisi(no); val o = k.oturum; val (s, _) = oynat(o, k.temel, k.fotolar)
        val hata = Random(no.toLong()); fun soyle(b: Int): Boolean { var c = 0; for (i in b until b + 120) if (o.gercek[i]) c++; return (c > 60) != (hata.nextFloat() < 0.05f) }
        fun yanitlar(l: List<Int>) = l.map { it to soyle(it) }
        val sec = yanitlar(s.sorulacaklar(emptyList(), soru)); val ras = yanitlar(s.akis.baslar(60, 0, s.n - 300).shuffled(k.r).take(sec.size))
        fun altmis(l: List<Pair<Int, Boolean>>) = l.map { (b, d) -> Triple((b - 180).coerceAtLeast(0), b + 120, d) }
        val a0 = yanitAkisi(s.akis, altmis(ras)); val a1 = yanitAkisi(s.akis, altmis(sec))
        for ((b, d) in sec) s.yanit(b, b + 120, d)
        fun cevre(m: Int) = yanitAkisi(s.akis, sec.map { (b, d) -> s.cevre(b, b + 120, d, m).let { (x, y) -> Triple(x, y, d) } })
        val a2 = cevre(300); val a3 = cevre(600)
        val ak = yanitAkisi(s.akis, sec.map { (b, d) -> Triple(s.cevre(b, b + 120, d, 600).first.coerceAtLeast(b - 180), b + 120, d) })
        // Kendi etiketleri: birbirine değen pencereler tek parçadır.
        val kendi = ArrayList<Triple<Int, Int, Boolean>>(); for (e in s.etiketler()) if (e.durum != Serbest.Durum.BELIRSIZ && !e.capali) { val d = e.durum == Serbest.Durum.DAGILMA; val z = kendi.lastOrNull(); if (z != null && z.third == d && z.second >= e.b && !s.akis.kopuk[e.b]) kendi[kendi.size - 1] = Triple(z.first, e.s, d) else kendi.add(Triple(e.b.coerceAtLeast(z?.second ?: 0), e.s, d)) }
        val c = yanitAkisi(s.akis, kendi, false)
        // Yanıta benzeyen: kendi etiketi aynı yönde olan ve kullanıcının yanıtladığı bir ana davranışça yakın duran pencereler.
        fun oz(b: Int) = Ani(0, 0, 0, Etiket.YOK, 0, false, Ani.sikistir(s.akis.pencere(b))).ozet
        val iz = sec.map { (b, d) -> oz(b) to d }; val cc = yanitAkisi(s.akis, s.etiketler().filter { e -> e.durum != Serbest.Durum.BELIRSIZ && !e.capali && iz.minByOrNull { Ani.uzaklik2(it.first, oz(e.b)) }?.let { it.second == (e.durum == Serbest.Durum.DAGILMA) && Ani.uzaklik2(it.first, oz(e.b)) < 1.5f } == true }.map { Triple(it.b, it.s, it.durum == Serbest.Durum.DAGILMA) }, false)
        val sina = List(3) { g -> serbestOturum(k.k.Gun(Random(no * 5000L + g)), Random(no * 70L + g), 40) }
        fun puan(vararg e: Davranis.Kayit): Double { val m = (if (e.isEmpty()) k.temel else Davranis.egit(listOf(Davranis.Kayit(k.ileri)) + e, harita, 1)) ?: return Double.NaN
            return sina.map { t -> val q = Akis().also { a -> t.satirlar.forEachIndexed { i, v -> a.ekle(v, i == 0) } }; val l = q.baslar(60).mapNotNull { b -> gercek(t, b)?.let { it to m.karar(q.pencere(b)).l } }
                // Eşikten bağımsız ayırma gücü: rastgele bir dağılmanın rastgele bir odaktan yüksek puan alma olasılığı.
                val d = l.filter { it.first }.map { it.second }; val z = l.filter { !it.first }.map { it.second }; d.sumOf { x -> z.count { it < x } + 0.5 * z.count { it == x } } / d.size / z.size }.average() }
doubleArrayOf(puan(), puan(Davranis.Kayit(a0, 3)), puan(Davranis.Kayit(a1, 3)), puan(Davranis.Kayit(ak, 3)), puan(Davranis.Kayit(a2, 3)), puan(Davranis.Kayit(a3, 3)), puan(Davranis.Kayit(a1, 3), Davranis.Kayit(cc)), puan(Davranis.Kayit(a1, 3), Davranis.Kayit(c)))
    }
    println("$n yapay kişi, $soru soru, hiç görülmemiş 3 günde ayırma gücü (50 yazı tura, 100 tam)"); val m = ort(s)
    adlar.forEachIndexed { i, a -> val fark = s.map { it[i] - it[0] }; println("  ${a.padEnd(44)} ${f(m[i])}   fark ${"%+.1f".format(fark.average() * 100)} ±${f(ortHata(fark))}   artan ${fark.count { it > 0 }}/$n   seçili 60 sn'ye göre ${"%+.1f".format(s.map { it[i] - it[2] }.average() * 100)} ±${f(ortHata(s.map { it[i] - it[2] }))}") }
    s.forEachIndexed { i, q -> println("kisi ${i + 1 + bas} " + q.joinToString(" ") { "%.3f".format(java.util.Locale.ROOT, it) }) }
}

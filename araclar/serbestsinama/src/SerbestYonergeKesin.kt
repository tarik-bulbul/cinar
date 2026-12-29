package serbest

import com.tarikbulbul.cinar.cekirdek.*
import kotlin.random.Random
import sinama.YapayKisi

/** Yönerge akışının saat gibi sınanması: satırlar rastgele, zaman saniye saniye. */
private class Akan(alanlar: Set<String> = setOf("Defter", "Tablet"), tohum: Long = 5, biliyor: Boolean = false) {
    val s = Serbest(T0); val a = SerbestAkisi(s, alanlar, tohum, biliyor); var sn = 0; val r = Random(tohum); val resim = { _: Int -> listOf(ByteArray(1)) }
    val gun = Kisi(3).gun; val tampon = ArrayDeque<FloatArray>(); val verilen = ArrayList<YonergeAdimi>(); private var sira = 0
    fun zaman() = T0 + sn * 1000L
    /** Bir saniye. */
    fun adim(uygun: Boolean = true) { val d = a.blok?.dagilma ?: false
        if (tampon.size < 5) tampon.addAll(gun.satirlar(d, 25))
        for (i in 0 until 5) s.satir(zaman() + i * 200L, tampon.removeFirst(), false, 0f, 0f, 0f, Float.NaN, Float.NaN, Float.NaN)
        sn++; a.tik(zaman(), uygun, uygun, resim); if (a.sira != sira) { sira = a.sira; verilen.add(a.adim!!) } }
    fun kadar(enCok: Int = 600, uygun: Boolean = true, f: () -> Boolean): Boolean { repeat(enCok) { if (f()) return true; adim(uygun) }; return f() }
}

fun yonergeSinama() {
    println("Yönergeler")
    sina("işe göre: yalnız tablet işinde defter yönergesi yok") { Yonerge.uygun(setOf("Tablet")).none { it.ad == "Yaz" || it.ad == "Kitaba bak" } && Yonerge.uygun(setOf("Defter")).none { it.ad == "Ekrandan oku" } && Yonerge.uygun(setOf("Kitap")).any { it.ad == "Kitaba bak" } }
    val x = Akan(); val sureler = ArrayList<Long>()
    val turlar = x.kadar(3600) { if (x.a.asama == SerbestAkisi.Asama.GORDUN) x.a.gordu(x.zaman(), YonergeBlok.Gordu.GORDU); x.a.sorular.acik?.let { x.a.sorular.yanitla(x.zaman(), Etiket.ODAK) }; x.a.turNo >= 5 }
    x.verilen.forEach { sureler.add(it.sure) }; val b = x.s.bloklar
    sina("turlar sürer") { turlar && b.size in 12..20 }
    sina("yönerge 15-45 saniye, süreler değişir") { sureler.all { it in 15_000..45_000 } && sureler.distinct().size >= 3 }
    sina("ilk iki bölüm Odaklan ve Dağıl ile başlar") { x.verilen[0].yonerge.ad == "Odaklan" && b[1].adimlar[0].yonerge.ad == "Dağıl" }
    sina("odak ve dağılma bölümleri dengeli") { kotlin.math.abs(b.count { it.dagilma } - b.count { !it.dagilma }) <= 1 }
    sina("yönergelerin çoğu en az bir kez verildi") { x.verilen.map { it.yonerge.no }.distinct().size >= 14 }
    sina("bölümler pencereden uzun ve çakışmaz") { b.all { it.s - it.b >= Akis.PENCERE } && b.zipWithNext().all { (p, q) -> p.s <= q.b } }
    sina("tepki süresi etiketlenmez") { b.all { q -> q.b - q.adimlar[0].b >= 14 } }
    val v = x.s.veri(); val dag = v.araliklar.filter { it.dagilma }
    sina("verideki satır ve aralıklar bölümlerle aynı") { v.n == b.filter { it.etiket != null }.sumOf { it.s - it.b } && dag.sumOf { it.s - it.b } == b.filter { it.etiket == true }.sumOf { it.s - it.b } }
    sina("dağılma bölümünün hiçbir penceresi odak sayılmaz") { dag.all { d -> v.baslar(5, d.b, d.s).all { v.aralik(it)?.dagilma == true } } }
    sina("veri yazılıp okununca aynı") { Akis.oku(v.yaz())!!.let { o -> o.n == v.n && o.araliklar.size == v.araliklar.size } }

    // İki evre.
    fun gez(q: Akan, enCok: Int, y: (Serbest, Int) -> Int = { _, _ -> Etiket.ODAK }): List<Triple<Int, Boolean, Int>> { val l = ArrayList<Triple<Int, Boolean, Int>>(); var e = false
        repeat(enCok) { if (q.a.asama == SerbestAkisi.Asama.GORDUN) q.a.gordu(q.zaman(), YonergeBlok.Gordu.GORDU); q.a.sorular.acik?.let { o -> q.a.sorular.yanitla(q.zaman(), y(q.s, o.b)) }
            if (q.a.turda != e) { e = q.a.turda; l.add(Triple(q.sn, e, q.s.bloklar.size)) }; q.adim() }; return l }
    val k = Akan(tohum = 21); k.kadar(2000) { if (k.a.asama == SerbestAkisi.Asama.GORDUN) k.a.gordu(k.zaman(), YonergeBlok.Gordu.GORDU); !k.a.tanimada }
    sina("tanıma iki ya da üç turdur, 8-12 bölüm") { !k.a.tanimada && k.s.bloklar.size in 8..12 && k.a.turNo in 2..3 }
    sina("tanımada her bölümden sonra danışılır, görüntülü soru gelmez") { k.s.bloklar.all { it.gordu == YonergeBlok.Gordu.GORDU } && k.a.sorular.yanit == k.s.bloklar.size }
    sina("tanıma on beş dakikayı geçmez") { k.sn < 900 }
    val k2 = Akan(tohum = 22, biliyor = true); k2.kadar(2000) { if (k2.a.asama == SerbestAkisi.Asama.GORDUN) k2.a.gordu(k2.zaman(), YonergeBlok.Gordu.GORDU); !k2.a.tanimada }
    sina("eski eğitim varsa tanıma tek turdur") { k2.s.bloklar.size == 4 && k2.a.turNo == 1 }
    // Program hep haklı çıkıyor, sonra hep yanılıyor.
    val dogru = { z: Serbest, w: Int -> var o = 0f; for (i in w until w + Akis.PENCERE) o += z.p[i]; if (o > Akis.PENCERE / 2) Etiket.DAGILMA else Etiket.ODAK }
    fun aralar(l: List<Triple<Int, Boolean, Int>>, ilk: Int) = l.zipWithNext().filter { (p, q) -> !p.second && q.second && p.first >= ilk }.map { (p, q) -> q.first - p.first }
    val h1 = Akan(tohum = 23, biliyor = true); val a1 = aralar(gez(h1, 5400, dogru), 200); val h2 = Akan(tohum = 23, biliyor = true); val a2 = aralar(gez(h2, 5400) { z, w -> if (dogru(z, w) == Etiket.ODAK) Etiket.DAGILMA else Etiket.ODAK }, 200)
    println("  serbest süreler, sn. haklıyken $a1, yanılırken $a2; soru ${h1.a.sorular.yanit} / ${h2.a.sorular.yanit}, güven %.2f / %.2f".format(h1.a.sorular.guven, h2.a.sorular.guven))
    sina("salıverince serbest süre uzar, kullanıcı çoğunlukla kendi hâlindedir") { a1.last() > a1.first() * 2 && a1.sum() > 5400 * 0.7 }
    sina("program yanılıyorsa serbest süre kısa kalır, daha sık danışır") { a2.average() < a1.average() * 0.7 && h2.a.sorular.guven < h1.a.sorular.guven }
    sina("denetim soruları programın kendi etiketini ölçer") { h1.a.sorular.denetim > 0 && h1.a.sorular.denetimDogru == h1.a.sorular.denetim && h2.a.sorular.denetim > 0 && h2.a.sorular.denetimDogru == 0 }

    // Görülmeyen, geç görülen ve yanıtsız kalan.
    val g = Akan(tohum = 9); g.kadar { g.a.asama == SerbestAkisi.Asama.GORDUN }; val g1 = g.a.blok!!
    sina("ilk turda her bölümden sonra sorulur") { g1 === g.s.bloklar[0] }
    g.a.gordu(g.zaman(), YonergeBlok.Gordu.GORMEDI)
    sina("görmediyse ne yaptığı sorulur") { g.a.asama == SerbestAkisi.Asama.NE && g1.etiket == null }
    g.a.neYapiyordu(g.zaman(), Etiket.DAGILMA)
    sina("kullanıcının sözü yönergenin yerine geçer") { g1.etiket == true && !g1.dagilma && g.s.veri().araliklar.any { it.etiketli && it.dagilma } }
    g.kadar { g.a.asama == SerbestAkisi.Asama.GORDUN }; val g2 = g.a.blok!!; val eskiB = g2.b; g.a.gordu(g.zaman(), YonergeBlok.Gordu.GEC)
    sina("geç gördüyse bölümün ilk yarısı sayılmaz") { g2.b == (eskiB + g2.s) / 2 }
    g.kadar { g.a.asama == SerbestAkisi.Asama.GORDUN }; val g3 = g.a.blok!!; val n3 = g.s.n
    repeat(20) { g.adim() }
    sina("soru ekrandayken satır yazılmaz") { g.s.n <= n3 }
    repeat(10) { g.adim() }
    sina("yanıtsız kalan bölüm etiketlenmez, sonra sorulur") { g3.gordu == YonergeBlok.Gordu.YANITSIZ && g3.etiket == null && g3.sorulmali }
    g.kadar { g.a.asama == SerbestAkisi.Asama.GORDUN }; val g4 = g.a.blok!!; g.a.gordu(g.zaman(), YonergeBlok.Gordu.GORMEDI); g.a.neYapiyordu(g.zaman(), Etiket.KISMEN)
    sina("kısmen denen bölüm iki sınıfa da girmez, yeniden sorulmaz") { g4.etiket == null && !g4.sorulmali }
    g.a.bitir(g.zaman(), g.resim); var bloklu = false; while (g.a.sorular.acik != null) { if (g.a.sorular.acik!!.blok === g3) bloklu = true; g.a.sorular.yanitla(g.zaman(), Etiket.ODAK) }
    sina("bitince yanıtsız bölüm mutlaka sorulur") { bloklu && g3.etiket != null && g.s.bloklar.none { it.sorulmali } && g.a.sorular.tamam }

    // Ekran kapanınca.
    val e = Akan(tohum = 11); e.kadar { e.a.adim != null }; repeat(8) { e.adim() }; val once = e.s.bloklar.size; e.adim(false)
    sina("ekran görünmezse tur bırakılır, yarım bölüm sayılmaz") { !e.a.turda && e.s.bloklar.size == once && e.a.adim == null }
    repeat(300) { e.adim(false) }
    sina("ekran görünmezken yönerge verilmez") { !e.a.turda }
    sina("ekran açılınca sürer") { e.kadar { e.a.turda } }
    e.a.bitir(e.zaman(), e.resim)
    sina("tur ortasında bitirilebilir") { !e.a.turda && e.a.sorular.bitti }

    // Aykırılar: uyulmayan bölümler uyulanlardan çok daha sık işaretlenir.
    val o = kisiler(8) { no -> yonergeliOturum(Kisi(no), 60, gormez = 0.2f, yanitlar = false, bitir = false).also { q -> q.akis.s.bloklar.forEach { it.gordu = YonergeBlok.Gordu.SORULMADI }; q.akis.s.hesapla() } }
    val l = o.flatMap { q -> q.akis.s.bloklar.map { z -> ((z.b until z.s).count { q.gercek[it] != z.dagilma } * 2 > z.s - z.b) to z.aykiri } }
    val yak = l.filter { it.first }.let { q -> q.count { it.second }.toFloat() / q.size }; val bos = l.filter { !it.first }.let { q -> q.count { it.second }.toFloat() / q.size }
    println("  uyulmayan bölümü yakalama %.2f, boşuna sorma %.2f".format(yak, bos))
    sina("gruplama uyulmayanı yakalar") { yak > 0.5f && bos < 0.3f }
    val t = yonergeliOturum(Kisi(4), 40)
    sina("sorular bitince kararsız bölüm kalmaz") { t.akis.sorular.tamam && t.akis.s.bloklar.none { it.sorulmali } }
    sina("etiketlerin en az %90'ı doğru") { var d = 0; var n = 0; for (q in t.akis.s.bloklar) q.etiket?.let { y -> for (i in q.b until q.s) { n++; if (t.gercek[i] == y) d++ } }; d > n * 0.9 }
}

/** Satırlarla birlikte saniyelik yargı: yargının ilk alanı saniyenin sırasıdır, ortalamadan hangi saniyelerin girdiği okunur. */
private fun yargiYaz(s: Serbest, bas: Int, son: Int, gun: YapayKisi.Gun, yargili: Boolean = true) {
    for (sn in bas until son) { for ((i, v) in gun.satirlar(false, 5).withIndex()) s.satir(T0 + sn * 1000L + i * 200L, v, false, -1f, -1f, -1f, Float.NaN, Float.NaN, Float.NaN)
        if (yargili) s.yargi(T0 + sn * 1000L + 800, FloatArray(Kurul.YARGI) { if (it == 0) sn.toFloat() else 0.5f }, 3) }
}

fun yargiSinama() {
    println("Kurul için saklanan yargı"); val gun = Kisi(5).gun
    val s = Serbest(T0); yargiYaz(s, 0, 300, gun); val b = 900; val y = s.yargi(b)!!
    // [900, 1020) penceresi ve önceki 180 satır: 144-203. saniyeler.
    sina("anın yargısı kendi dakikasınındır") { y.v[0] == (144..203).average().toFloat() && y.v[3] == 0.5f && y.ortam == 3 }
    s.soruAcildi(); s.yargi(T0 + 300_500, FloatArray(Kurul.YARGI) { 999f }, 3); s.soruKapandi(T0 + 320_000); s.yargi(T0 + 324_000, FloatArray(Kurul.YARGI) { 999f }, 3); yargiYaz(s, 325, 400, gun)
    val c = (0 until s.n).last { s.akis.kopuk[it] }
    sina("soru ekrandayken ve silinen son üç saniyede yargı da yok") { s.yargi(c - Akis.PENCERE)!!.v[0].let { it < 297f && it > 230f } && s.yargi(c + 30)!!.v[0].let { it > 325f && it < 400f } && s.z(c) == T0 + 325_000 }
    sina("kopukluktan öncesi başka andır, yargıya girmez") { s.yargi(c)!!.v[0] == (325..348).average().toFloat() }
    sina("eski anın yargısı yeni satırlardan etkilenmiyor") { s.yargi(b)!!.v.contentEquals(y.v) }
    s.ortamDegistir(3, 8)
    sina("birleşen ortamın numarası değişiyor") { s.yargi(b)!!.ortam == 8 }
    val a = Serbest(T0); val k = Serbest(T0); yargiYaz(a, 0, 400, Kisi(6).gun, true); yargiYaz(k, 0, 400, Kisi(6).gun, false); for (q in listOf(a, k)) { q.yanit(600, 720, false); q.hesapla() }
    sina("saklanan yargı etiketleri değiştirmiyor") { a.p.contentEquals(k.p) && a.etiketler().map { it.durum } == k.etiketler().map { it.durum } }
    sina("yargısız anda ve modeller sıfırlanınca yargı yok") { k.yargi(600) == null && a.yargi(600) != null && a.also { it.yargiSil() }.yargi(600) == null && a.yargi(a.n - 10) == null }
}

/** İki yöntem ayrı düşer: her an sorulabilir. */
private fun kararsiz(s: Serbest, bas: Int, son: Int, gun: YapayKisi.Gun) { for (sn in bas until son) { for ((i, v) in gun.satirlar(sn / 60 % 2 == 1, 5).withIndex()) s.satir(T0 + sn * 1000L + i * 200L, v, false, 0f, 3f, -3f, Float.NaN, Float.NaN, Float.NaN)
    s.yargi(T0 + sn * 1000L + 800, FloatArray(Kurul.YARGI) { sn.toFloat() }, 1) } }

fun acikSoruSinama() {
    println("Açık kalan soru"); val resim = { _: Int -> listOf(ByteArray(1)) }; val gun = Kisi(7).gun
    val s = Serbest(T0); val q = SerbestSorular(s); kararsiz(s, 0, 900, gun); val t = T0 + 900_000L; q.bitir(t, resim)
    val ilk = q.acik!!; val once = q.bekleyen
    sina("kayıt bitince açılan soru bir süre bekler") { q.tik(t + 60_000, false, resim = resim); q.tik(t + SerbestSorular.SON_SURE, false, resim = resim); q.acik === ilk }
    sina("yanıtsız kalırsa birikenlere döner, düşmez") { q.tik(t + SerbestSorular.SON_SURE + 1000, false, resim = resim); q.acik == null && q.bekleyen == once + 1 && !q.tamam }
    sina("kendiliğinden yeniden açılmaz, olağan soruyu engellemez") { (5..600).all { q.tik(t + it * 60_000L, true, resim = resim); q.acik == null } }
    sina("istenince hepsi yine gelir") { q.uygunAn(t + 40_000_000L); var n = 0; val gelen = HashSet<Int>(); while (q.acik != null && n++ < 200) { gelen.add(q.acik!!.b); q.yanitla(t + 40_000_000L + n, Etiket.ODAK) }; q.tamam && (ilk.b in gelen || s.etiket(ilk.b).durum != Serbest.Durum.BELIRSIZ) }

    println("Kayıt sırasında olağan soru")
    fun kur(sn: Int = 200): Pair<Serbest, SerbestSorular> { val a = Serbest(T0); kararsiz(a, 0, sn, Kisi(8).gun); return a to SerbestSorular(a) }
    val (a, b) = kur(); val n = a.n; b.olaganAcildi(); kararsiz(a, 200, 230, gun)
    sina("soru ekrandayken satır yazılmaz, öncesindeki üç saniye de gider") { a.n == n - 15 }
    b.olaganKapandi(T0 + 230_000, Etiket.DAGILMA); kararsiz(a, 230, 400, gun); val c = n - 15 - Akis.PENCERE
    sina("yanıt, sorudan önceki pencerenin etiketi olur") { a.hesapla(); a.etiket(c).let { it.capali && it.durum == Serbest.Durum.DAGILMA } }
    sina("kapanınca beş saniye sonra yazma sürer, araya kopukluk girer") { a.akis.kopuk[n - 15] && a.z(n - 15) == T0 + 235_000 && a.n == n - 15 + 165 * 5 }
    sina("yargılar da soru süresini içermez") { a.yargi(n - 15)!!.v[0] == (235..258).average().toFloat() && a.yargi(c)!!.v[0] < 197f }
    val (d, e) = kur(); val dn = d.n; e.olaganAcildi(); e.olaganAcildi(); e.olaganKapandi(T0 + 290_000); e.olaganKapandi(T0 + 900_000); kararsiz(d, 295, 300, gun)
    sina("yanıtsız kapanan soru akışı asılı bırakmaz, etiket koymaz") { d.hesapla(); d.n == dn - 15 + 25 && !d.etiket(dn - 15 - Akis.PENCERE).capali }
    val (f, g) = kur(); g.olaganAcildi(); g.olaganKapandi(T0 + 210_000, Etiket.KISMEN); f.hesapla()
    sina("kısmen denen an iki sınıfa da girmez") { f.etiket(dn - 15 - Akis.PENCERE).let { it.durum == Serbest.Durum.BELIRSIZ && it.capali } }
    val (h, j) = kur(10); j.olaganAcildi(); j.olaganKapandi(T0 + 20_000, Etiket.DAGILMA); kararsiz(h, 30, 100, gun); h.hesapla()
    sina("pencereden kısa akışta yanıt hiçbir ana yazılmaz") { h.akis.baslar(1, 0, h.n).none { h.etiket(it).capali } }
    val (k, l) = kur(200); k.bloklar.add(YonergeBlok(listOf(YonergeAdimi(Yonerge.HEPSI[0], 15_000))).also { it.b = 700; it.s = 900 })
    sina("yönerge bölümüne değen an etiketlenmez") { k.sonPencere() == -1 && Serbest(T0).sonPencere() == -1 && l.acik == null }
}

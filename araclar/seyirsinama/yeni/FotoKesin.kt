package sinama

import com.tarikbulbul.cinar.cekirdek.*
import java.io.File
import java.io.RandomAccessFile
import java.util.Random
import kotlin.math.abs

// Fotoğraf etiketlerinin deposu ve kare modeli. Bütün kareler yapaydır: geçmesi gerçek başarı göstermez.
// taklit/foto48.txt: 4.8 koduyla üretilmiş üç küçük eğitim, 200'er soru ve 4.8'in verdiği puanlar.

private fun merkez(r: Random, d: Float) = FloatArray(Kare.ADET) { (r.nextGaussian() * d).toFloat() }.also { it[13] = 0f }
private fun kare(r: Random, m: FloatArray, s: Float) = FloatArray(Kare.ADET) { m[it] + (r.nextGaussian() * s).toFloat() }.also { z -> z[13] = 0f; if (r.nextInt(5) == 0) for (k in 9..19) if (k != 13) z[k] = Float.NaN }
private fun dis(z: FloatArray) = z[0] * z[0] + z[1] * z[1] > 9f
private fun ayni(a: FloatArray, b: FloatArray) = a.indices.all { a[it].toRawBits() == b[it].toRawBits() || a[it].isNaN() && b[it].isNaN() }
private fun ayni(a: List<FotoKumesi.Foto>, b: List<FotoKumesi.Foto>) = a.size == b.size && a.indices.all { val x = a[it]; val y = b[it]
    ayni(x.z, y.z) && x.dagilma == y.dagilma && x.an == y.an && x.seri == y.seri && x.adet == y.adet && x.ayri == y.ayri && x.bilincli == y.bilincli && x.once == y.once && x.eski == y.eski && (x.durus == null) == (y.durus == null) && (x.durus == null || ayni(x.durus!!, y.durus!!)) }
private fun is_(h: Hafiza, dis: (FloatArray) -> Boolean = ::dis) = DikkatMotoru.KareIsi(h.anlik(), h.fotolar.kesit(), h.kareYerleri(), emptyList(), h.kareAyari, h, dis)
private fun klasor(ad: String) = File("build/foto_$ad").also { it.deleteRecursively(); it.mkdirs() }
private const val T0 = 1_798_000_000_000L
private inline fun <T> sure(ad: String, f: () -> T): Pair<T, Double> { val b = System.nanoTime(); val s = f(); val ms = (System.nanoTime() - b) / 1e6; println("    %s: %.1f ms".format(ad, ms)); return s to ms }

private class Eski48(val ad: String, val foto: Int, val calisma: Int, val dagilma: Int, val metin: String, val soru: List<FloatArray>, val puan: List<Float>)
private fun eski48(): List<Eski48> { val s = File("taklit/foto48.txt").readLines(); var i = 0; val l = ArrayList<Eski48>()
    while (i < s.size) { val ad = s[i++].substring(2); val f = s[i++].toInt(); i++; val (c, d) = s[i++].split(' ').map { it.toInt() }; val n = s[i++].toInt(); val m = s.subList(i, i + n).joinToString("\n"); i += n
        l.add(Eski48(ad, f, c, d, m, Kare.oku(s[i++])!!, s[i++].split(' ').map { it.toFloat() })) }
    return l }

fun foto() {
    for (e in eski48()) {
        val h = Hafiza.oku(e.metin)!!
        sina("4.8 metni (${e.ad}): ${e.foto} fotoğrafın hepsi okunur, metin birebir geri yazılır") { h.fotolar.toplam == e.foto && h.bloklar.none { it.foto } && h.yaz() == e.metin }
        val k = klasor("tasi_${e.ad}"); val d = FotoDeposu(k); h.fotoBagla { d.al(3, 2) }; val once = h.fotolar.hepsi()
        val yazildi = d.yaz(3, 2, h.fotolar); val yeniMetin = h.yaz(); val h2 = Hafiza.oku(yeniMetin)!!; val d2 = FotoDeposu(k); h2.fotoBagla { d2.al(3, 2) }
        sina("4.8 metni (${e.ad}): dosyaya geçince metinde fotoğraf kalmaz, dosyadan kayıpsız döner") { yazildi && yeniMetin.split('\n').none { it.startsWith("4 ") || it.startsWith("5 ") } && ayni(once, h2.fotolar.hepsi()) }
        // Taşıma yarıda kalıp yinelenirse.
        val h3 = Hafiza.oku(e.metin)!!; h3.fotoBagla { d2.al(3, 2) }
        sina("4.8 metni (${e.ad}): taşıma yinelenirse fotoğraf çoğalmaz") { h3.fotolar.toplam == e.foto }
        val i = is_(h2); val s = i.yap(); val fark = e.soru.indices.count { s.model!!.puan(e.soru[it]) != e.puan[it] }
        sina("4.8 eğitimi (${e.ad}): kare modeli 200 soruda birebir aynı puanı verir") { fark == 0 && s.model!!.calisma == e.calisma && s.model.dagilma == e.dagilma }
        h2.kareAyari = null; val y = is_(h2).yap(); val a = e.soru.indices.count { (y.model!!.puan(e.soru[it]) > KareModeli.PAY) == (e.puan[it] > KareModeli.PAY) }
        println("    ${e.ad}: ayar yeniden arandı, yol ${y.ayar?.yol}, aynı hüküm $a/200, en büyük puan farkı ${e.soru.indices.maxOf { abs(y.model!!.puan(e.soru[it]) - e.puan[it]) }}")
        sina("4.8 eğitimi (${e.ad}): ayar baştan aranınca da hüküm aynı (%99)") { a >= 198 }
    }
    kume(); dosyaBozuk(); seri(); iz(); model(); buyuk()
}

private fun kume() {
    val r = Random(1); val k = FotoKumesi(); for (i in 0 until 400) k.ekle(merkez(r, 2f), null, i % 2 == 0, false, T0 + i * 1000L)
    sina("150 aşılınca hiçbir fotoğraf silinmez") { k.odak == 200 && k.dagilma == 200 && k.temsil(true).size == 200 }
    val z = merkez(r, 2f); k.ekle(z, null, true, false, T0 + 500_000); k.ekle(z.copyOf(), null, true, false, T0 + 501_000)
    sina("aynı an yinelenince kayıt değil sayaç artar") { k.dagilma == 201 && k.dagilmaEtiketi == 202 }
    k.ekle(z.copyOf(), null, false, true, T0 + 502_000)
    sina("son söz kullanıcının: eski ters etiket eğitimden ayrılır ama silinmez") { k.dagilma == 200 && k.odak == 201 && k.ayrilan == 1 && k.toplam == 402 }
    k.geriAl(); sina("geri alınca ayrılan etiket döner") { k.odak == 200 && k.dagilmaEtiketi == 202 && k.ayrilan == 0 }
    k.geriAl(); k.geriAl(); sina("geri alma sırayla sürer") { k.dagilmaEtiketi == 200 && k.toplam == 400 }
    val kesit = k.kesit(); val v = FloatArray(Kare.ADET); kesit.oku(399, v); val once = v.copyOf(); k.kaydir(T0 + 399_000, Uzay.GOZ, 5f, 0f); kesit.oku(399, v); val son = k.hepsi().last().z
    sina("hiza kayması yalnız sonra çekilenlere uygulanır, süren eğitimin gördüğü değişmez") { ayni(once, v) && abs(once[0] - son[0] - 1f) < 1e-4 && k.hepsi()[398].an < T0 + 399_000 }
    val w = FotoKumesi(); for (i in 0 until 5_000) w.ekle(merkez(r, 2f), null, true, false, T0 + i, seri = 7); val b = w.temsil(true)[0]; val bn = w.hepsi().first { ayni(it.z, b) }; w.sil(bn.no); w.temsilYenile()
    sina("temsilci silinince yeri öteki fotoğraflarla doldurulur") { w.temsil(true).none { ayni(it, b) } && w.temsil(true).isNotEmpty() && w.temsil(true).size <= FotoKumesi.TEMSIL }
    // Temsilciler: binlerce fotoğrafta her fotoğrafın yakınında biri kalır.
    val c = FotoKumesi(); val m = List(30) { merkez(r, 2.5f) }; for (i in 0 until 6_000) c.ekle(kare(r, m[r.nextInt(30)], 0.3f), null, true, false, T0 + i, seri = 7); val uc = merkez(r, 9f); c.ekle(uc, null, true, false, T0 + 9_000, seri = 7)
    sina("temsilci en çok ${FotoKumesi.TEMSIL}, seyrek duruş kaybolmaz") { c.temsil(true).size <= FotoKumesi.TEMSIL && c.enYakin2(uc, true, 1f) == 0f && c.dagilma == 6_001 }
}

private fun dosyaBozuk() {
    val r = Random(2); val k = klasor("bozuk"); val d = FotoDeposu(k); val f = d.al(1, 1); for (i in 0 until 50) f.ekle(merkez(r, 2f), floatArrayOf(1f, 2f, 3f, Float.NaN), i % 3 == 0, false, T0 + i * 1000L, seri = 5); d.yaz(1, 1, f)
    val dosya = File(k, "f_1_1"); val once = f.hepsi()
    f.ekle(merkez(r, 2f), null, true, false, T0 + 90_000); d.yaz(1, 1, f)
    sina("yeni etiket sona eklenir, dosya yeniden yazılmaz") { dosya.length() == 16L + 51 * 128 }
    RandomAccessFile(dosya, "rw").use { it.setLength(16L + 50 * 128 + 70) }
    val d2 = FotoDeposu(k); val g = d2.al(1, 1)
    sina("yarım son kayıt yalnız kendini yitirir") { ayni(once, g.hepsi()) }
    g.ekle(merkez(r, 2f), null, false, false, T0 + 95_000); d2.yaz(1, 1, g)
    sina("yarım kaydın üstüne ekleme hizalı sürer") { dosya.length() == 16L + 51 * 128 && ayni(g.hepsi(), FotoDeposu(k).al(1, 1).hepsi()) }
    RandomAccessFile(dosya, "rw").use { it.seek(16L + 10 * 128 + 60); it.write(99) }
    sina("ortadaki bozuk kayıt ötekileri götürmez") { FotoDeposu(k).al(1, 1).let { b -> b.toplam == 50 && b.hepsi().none { it.no == 11 } } }
    g.sil(3); d2.yaz(1, 1, g); val b = FotoDeposu(k).al(1, 1)
    sina("silme kalıcıdır") { b.hepsi().none { it.no == 3 } }
    val m = File(k, "f_1_1").readBytes(); val y = FotoDeposu(klasor("yedek")); y.birlestir(4, 9, m); val n = y.al(4, 9).toplam; y.birlestir(4, 9, m)
    sina("yedekten eklemede fotoğraf yinelenmez") { n == b.toplam && y.al(4, 9).toplam == n }
    d2.sil(1, null); sina("iş silinince dosyası gider, açık küme de boşalır") { !dosya.exists() && g.toplam == 0 && FotoDeposu(k).al(1, 1).toplam == 0 }
    val ileri = File(k, "f_2_2"); ileri.writeBytes(java.nio.ByteBuffer.allocate(16).order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(0x544F4643).putInt(9).array()); val u = Hafiza(); u.fotoBagla { FotoDeposu(k).al(2, 2) }; u.fotoEkle(merkez(r, 2f), null, true, false, T0)
    sina("tanınmayan yeni sürümün dosyasına dokunulmaz, etiket metinde kalır") { !FotoDeposu(k).yaz(2, 2, u.fotolar) && ileri.length() == 16L && Hafiza.oku(u.yaz())!!.fotolar.toplam == 1 }
}

private fun seri() {
    val r = Random(3); val k = FotoKumesi(); val s = 60_000L
    for (i in 0 until 40) k.ekle(merkez(r, 2f), null, true, false, T0 + i * 20_000L, seri = 11)      // 13 dakikalık seri
    for (i in 0 until 5) k.ekle(merkez(r, 2f), null, false, false, T0 + 15 * s + i * s)                // seriden iki dakika sonra, tek tek
    for (i in 0 until 5) k.ekle(merkez(r, 2f), null, false, false, T0 + 40 * s + i * s, seri = 12)
    val g = k.kesit().gruplar()!!
    sina("aynı seri ve beş dakika içinde çekilenler tek grupta, aralı oturum ayrı") { (0 until 45).all { g[it] == g[0] } && (45 until 50).all { g[it] == g[45] } && g[45] != g[0] }
    val e = Hafiza.oku(eski48()[0].metin)!!; sina("4.8'in fotoğrafları 4.8'deki gibi bölünür; yenisi gelince zamana göre") { e.fotolar.kesit().gruplar() == null && e.fotolar.let { it.ekle(merkez(r, 2f), null, true, false, T0); it.kesit().gruplar() != null } }
    val c = FotoKumesi(); val z = merkez(r, 1f); c.ekle(z, null, false, false, T0); val no = c.ekle(z.copyOf(), null, true, false, T0 + s, seri = 3, ayri = true)
    sina("seride çelişen saklanır, eğitime girmez, eskisine dokunmaz") { c.odak == 1 && c.dagilma == 0 && c.ayrilan == 1 && c.kesit().n == 1 }
    c.kat(no); sina("çelişen eklenince o geçerli olur") { c.dagilma == 1 && c.odak == 0 && c.toplam == 2 }
}

private fun iz() {
    val r = Random(4); val d = List(300) { kare(r, merkez(r, 1.5f), 0.3f) }; val h = List(50) { Hece.kur(List(Hece.SATIR) { FloatArray(Akis.KANAL) { (r.nextGaussian() * 0.6).toFloat() } }) }
    // 4.8'deki tam tarama.
    fun tam(l: List<FloatArray>, h: FloatArray): Float { var b = 0f; val kn = intArrayOf(Hece.GX, Hece.GY, Hece.BX, Hece.BY, Hece.BOYUN, Hece.ONE, Hece.YANA, Hece.EL, Hece.KAPAK, Hece.GOVDE)
        for (q in l) { val p = FotoIzi.kareden(q)!!; var t = 0f; var n = 0; for (k in kn) { if (p[k].isNaN() || h[k].isNaN()) continue; val v = (p[k] - h[k]) / (Hece.VARSAYILAN_OLCEK[k] * 1.5f); t += v * v; n++ }; if (n >= 4) b = maxOf(b, kotlin.math.exp(-t / n / 2f)) }; return b }
    val f = FotoIzi(d, emptyList()); sina("fotoğraf izi: 400'e dek 4.8 ile aynı") { h.all { f.benzerlik(it, null).first == tam(d, it) } }
    val cok = List(20_000) { kare(r, d[r.nextInt(300)], 0.15f) }; val (g, ms) = sure("fotoğraf izi 20.000 kareden kurulur") { FotoIzi(cok, emptyList()) }; 
    // Fotoğraflardaki duruşların yenileri ve hiç görülmemiş duruşlar.
    val yakin = List(300) { FotoIzi.kareden(kare(r, d[it], 0.15f))!! }; val uzak = List(300) { FotoIzi.kareden(merkez(r, 6f))!! }
    val a = yakin.map { g.benzerlik(it, null).first }; val b = yakin.map { tam(cok, it) }; val u = uzak.maxOf { g.benzerlik(it, null).first }
    println("    bilinen duruş: temsilciyle ort. %.2f en az %.2f, tam taramayla ort. %.2f; görülmemiş duruş en çok %.2f".format(a.average(), a.min(), b.average(), u))
    sina("fotoğraf izi: 20.000 fotoğrafta bilinen duruş tanınır, bilinmeyen tanınmaz") { a.min() > 0.5f && u < 0.3f && ms < 5_000 }
}

/** Yapay kişi: n fotoğraf, gerçek çalışma kareleri, istenirse yanlış etiketler. */
private class Kisi(no: Int, val r: Random = Random(no * 7L)) { val iyi = List(12) { merkez(r, 1.1f) }; val kotu = List(12) { merkez(r, 1.6f) }
    fun odak() = kare(r, iyi[r.nextInt(12)], 0.4f); fun dagilma() = kare(r, kotu[r.nextInt(12)], 0.4f)
    fun hafiza(n: Int, yanlis: Float): Hafiza { val h = Hafiza()
        for (i in 0 until 14) h.bloklar.add(Blok(Blok.Tur.CALISMA, 1, null, null, null, null, null, null, false, 1, 1, T0, T0, List(6) { odak() }))
        for (i in 0 until n) { val k = i / 40 % 2 == 0; h.fotoEkle(if (k) dagilma() else odak(), null, if (r.nextFloat() < yanlis) !k else k, false, T0 + i / 40 * 1_800_000L + i % 40 * 2_000L, seri = 1 + i / 40) }
        return h }
    fun dogru(m: KareModeli, n: Int = 2_000): Pair<Double, Double> { var a = 0; var b = 0; repeat(n) { if (m.hukum(odak()) < 0) a++; if (m.hukum(dagilma()) > 0) b++ }; return a * 100.0 / n to b * 100.0 / n } }

private fun model() {
    val k = Kisi(1); val h = k.hafiza(4_000, 0f); val i = is_(h); val (s, _) = sure("4.000 fotoğraf eğitim") { i.yap(6_000) }; val m = s.model
    sina("çok fotoğraf: Fourier yolu seçilir ve kabul edilir") { m != null && s.ayar?.yol == KareModeli.Yol.FOTO }
    if (m != null) { val (a, b) = k.dogru(m); println("    yapay kişide görülmemiş kare: odak %%%.1f, dağılma %%%.1f; kendi sınaması ${m.calisma}/${m.dagilma}".format(a, b)); sina("çok fotoğraf: yapay görevi öğrenir") { a > 90 && b > 90 }
        sina("hiçbir örneğe benzemeyen karede susar") { (0 until 200).all { m.puan(merkez(k.r, 12f)) == 0f } }
        val t = is_(h.also { it.kareAyari = KareModeli.Ayar.oku(s.ayar!!.yaz()) }).yap(6_000).model!!; val q = List(200) { k.odak() }; sina("saklanan ayarla aynı model kurulur") { q.all { t.puan(it) == m.puan(it) } } }
    val y = Kisi(2); val hy = y.hafiza(3_000, 0.04f); val iy = is_(hy); val my = iy.yap(6_000).model; println("    %4 yanlış etiket: model ${if (my == null) "yok" else y.dogru(my).toString()}, ayrılan ${iy.celiskili}")
    sina("yanlış etiketler modeli bozmaz") { my == null || y.dogru(my).let { it.first > 85 && it.second > 85 } }
    // Harita bu yanlışları göremiyorsa çelişen etiketler ayrılır, sayıları fotoğrafla orantılı ve sınırlıdır.
    val ia = is_(hy) { false }; val ma = ia.yap(6_000).model; println("    harita hepsini içeride sayınca: model ${if (ma == null) "yok" else y.dogru(ma).toString()}, sınaması ${ma?.calisma}/${ma?.dagilma}, ayrılan ${ia.celiskili}")
    sina("çelişen etiketler orantılı sınırda ayrılır, 3.000 fotoğrafta 5'e takılmaz") { ia.celiskili in 6..300 && ma != null && y.dogru(ma).first > 90 && ma.calisma < 100 }
    // Etiketler çalışmanın kendisine dağılma diyorsa: gerçek çalışma tanınmaz, model kullanılmaz.
    val z = Kisi(3); val hz = z.hafiza(0, 0f); for (j in 0 until 2_000) hz.fotoEkle(z.odak(), null, true, false, T0 + j * 600_000L, seri = 0); for (j in 0 until 300) hz.fotoEkle(z.odak(), null, false, false, T0 + j * 700_000L)
    val iz = is_(hz); val mz = iz.yap(6_000).model; sina("çalışmayı dağılma sayan etiketler haritayı ezemez") { mz == null || z.dogru(mz).first > 90 }
}

private fun buyuk() {
    val y = Kisi(5); val h = Hafiza(); for (i in 0 until 14) h.bloklar.add(Blok(Blok.Tur.CALISMA, 1, null, null, null, null, null, null, false, 1, 1, T0, T0, List(6) { y.odak() }))
    val k = klasor("buyuk"); val d = FotoDeposu(k); h.fotoBagla { d.al(1, 1) }; val n = 200_000
    val hazir = List(n) { if (it / 50 % 2 == 0) y.dagilma() else y.odak() }
    sure("200.000 fotoğraf bellekte eklenir") { for (i in 0 until n) h.fotoEkle(hazir[i], null, i / 50 % 2 == 0, false, T0 + i / 50 * 900_000L + i % 50 * 1500L, seri = 1 + i / 50) }
    val (_, yaz) = sure("bütünü yazılır") { d.yaz(1, 1, h.fotolar) }
    sina("tür başına 100.000 fotoğraf durur, dosya ${File(k, "f_1_1").length() / 1_000_000} MB") { h.fotolar.odak == 100_000 && h.fotolar.dagilma == 100_000 && yaz < 5_000 }
    val (o, oku) = sure("okunur") { FotoDeposu(k).al(1, 1) }; sina("okuma kayıpsız ve 5 sn altında") { o.toplam == n && oku < 5_000 && ayni(o.hepsi().subList(0, 500), h.fotolar.hepsi().subList(0, 500)) }
    val (_, ek) = sure("bir seri fotoğrafı: çelişki bakılır, eklenir, yazılır") { val z = y.odak(); h.fotolar.yakinVar(z, true, 4.5f); h.fotoEkle(z, null, false, false, T0, seri = 9_999); d.yaz(1, 1, h.fotolar) }; sina("tek fotoğraf 200 ms altında") { ek < 200 }
    sure("tek tek etiket (aynı an taranır)") { h.fotoEkle(y.odak(), null, false, false, T0) }
    val q = List(1_000) { y.odak() }; val (_, bin) = sure("1.000 canlı benzerlik sorusu") { for (z in q) Serbest.fotoKaniti(h.fotolar, z) }; sina("canlı benzerlik soru başına 1 ms altında") { bin < 1_000 }
    val i = is_(h); val (s, ms) = sure("200.000 fotoğraf eğitim") { i.yap(6_000) }; val m = s.model
    sina("200.000 fotoğrafla eğitim iki dakikayı aşmaz") { m != null && ms < 120_000 }
    if (m != null) { println("    ayar ${s.ayar?.yaz()}, yapay kişide ${y.dogru(m)}"); val (_, kr) = sure("1.000 karar") { for (z in q) m.puan(z) }; sina("karar başına 1 ms altında") { kr < 1_000 } }
}

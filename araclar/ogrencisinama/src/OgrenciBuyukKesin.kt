package ogrenci

import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Ag
import com.tarikbulbul.cinar.cekirdek.AgEgitimi
import com.tarikbulbul.cinar.cekirdek.AgFoto
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.AgTakvim
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.AkisDosyasi
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.FotoKanali
import com.tarikbulbul.cinar.cekirdek.Kare
import com.tarikbulbul.cinar.cekirdek.OgrenciEgitimi
import com.tarikbulbul.cinar.cekirdek.OgrenciIleri
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.OgrenciOlayi
import com.tarikbulbul.cinar.cekirdek.OgrenciSecimi
import com.tarikbulbul.cinar.cekirdek.OgrenciYargici
import com.tarikbulbul.cinar.cekirdek.Saglama
import java.io.File
import java.util.Random
import java.util.zip.GZIPInputStream
import kotlin.math.abs

// 4.8'in dosyaları aynı kararı veriyor mu, çok büyük veride süre ve bellek yetiyor mu. Yapay sayılarla; başarı ölçmez.

private fun ornek(ad: String) = File("ornek48/$ad.gz").inputStream().let { GZIPInputStream(it).use { g -> g.readBytes() } }
private fun kararlar(m: AgModeli) = agSorulari().map { (p, i, y) -> m.karar(p, i, y, null).let { listOf(it.l, it.pay, it.tanidik, it.uyum) } }
private fun yazili(ad: String) = String(ornek(ad)).split('\n').map { s -> s.split(' ').map { Float.fromBits(it.toInt()) } }
private fun fark(a: List<List<Float>>, b: List<List<Float>>) = a.indices.maxOf { i -> a[i].indices.maxOf { abs(a[i][it] - b[i][it]) } }

/** ornek48: 4.8 kaynağıyla üretilmiş dosyalar ve o kodun verdiği kararlar (eski/EskiUret.kt). */
internal fun eskiVeri() {
    val m = AgModeli.oku(ornek("model"))!!; val (b, q) = agVerisi()
    sina("4.8 derin ağı: her karar bit bit aynı, yeniden yazılınca da") { val y = yazili("model.karar"); kararlar(m) == y && kararlar(AgModeli.oku(m.yaz())!!) == y && m.aglar.all { it.w.size == Ag.BOY } }
    sina("4.8 derin ağı: yeni kodun ince ayarı eskisinin aynısı (fotoğraf yokken)") { val c = AgEgitimi.egit(b, q, m, false, AG_SIMDI + GUN, isParcacigi = 3); val f = fark(kararlar(c.model!!), yazili("ince.karar")); println("         en büyük fark %.1e".format(f)); f < 1e-5f }
    if (System.getProperty("agir") != null) sina("baştan eğitim de eskisinin aynısı") { val c = AgEgitimi.egit(b, q, null, true, AG_SIMDI, isParcacigi = 3); val f = fark(kararlar(c.model!!), yazili("model.karar")); println("         en büyük fark %.1e, ${c.sure} ms".format(f)); f < 1e-5f }
    sina("4.8 belleği: her an aynı") { val x = Bellek(); x.oku(ornek("bellek")) && x.anilar.joinToString("\n") { "${it.z} ${it.isi} ${it.yer} ${it.etiket} ${it.olay} ${it.secili} ${it.v.contentHashCode()} ${it.ozet.contentHashCode()}" } == String(ornek("bellek.ozet")) && x.yaz(x.anilar[0].hafta)!!.contentEquals(ornek("bellek")) }
    sina("4.8 akışı: aynı satırlar, yeniden yazılınca aynı bayt") { val a = Akis.oku(ornek("akis"))!!; a.n == 3_000 && a.yaz().contentEquals(ornek("akis")) && a.asil(2_999) == 2_999 }
    sina("4.8 öğrencisi: model ve kayıt açılıyor, karar aynı") { val o = OgrenciModeli.oku(ornek("ogrenci"))!!; val k = OgrenciKaydi.oku(ornek("kayit"))!!; val y = String(ornek("ogrenci.karar")).split(' ').map { Float.fromBits(it.toInt()) }; OgrenciYargici(o) { null }.karar(k)!!.let { it.l == y[0] && it.pay == y[1] } }
}

private inline fun <R> sure(ad: String, enCok: Long, f: () -> R): R { val b = System.nanoTime(); val r = f(); val s = (System.nanoTime() - b) / 1_000_000; println("         $ad: $s ms"); if (s > enCok) throw IllegalStateException("$ad çok uzun: $s ms"); return r }
private fun gecici(ad: String) = File.createTempFile("cinar", ad).also { it.deleteOnExit() }
/** n satırlık kayıt: dakikaları kotu olan yerler dağılma adımı, etiket olan yerlerde kullanıcının sözü var. */
private fun uzunAkis(r: Random, n: Int, kotu: (Int) -> Boolean, soz: (Int) -> Int = { 0 }) = Akis().also { a -> val f = agOturusu(r); for (i in 0 until n) a.ekle(FloatArray(Akis.KANAL) { k -> f[k] + ((i * 31 + k * 7) % 100) * 0.01f + if (kotu(i / 300)) 0.5f else 0f }, i == 0)
    for (d in 0 until n / 300) { if (kotu(d)) a.araliklar.add(Akis.Aralik(d * 300, d * 300 + 300, true, Ad.ADIM, false)); when (soz(d)) { 1 -> a.araliklar.add(Akis.Aralik(d * 300 + 60, d * 300 + 180, false, Ad.DAGILMA, true)); 2 -> a.araliklar.add(Akis.Aralik(d * 300 + 60, d * 300 + 180, false, Ad.OKUMA, true)) } } }

private fun buyukBellek() {
    val r = Random(21); val b = Bellek()
    fun ani(z: Long, e: Int, m: Float = 0f, kume: Int = r.nextInt(40)) = Ani(z, 1 + r.nextInt(3), 1 + r.nextInt(3), e, if (e == Etiket.YOK) 0 else z, false, ShortArray(Ag.T * Ag.OLCU) { i -> if (i % Ag.OLCU >= Akis.DISARI) 0 else ((m + ((kume * 7 + i % Ag.OLCU * 13) % 10) * 0.1f + 0.1f * r.nextFloat()) * 1000).toInt().toShort() })
    for (i in 0 until 21_000) b.ekle(ani(T0 + i * 600_000L, Etiket.YOK)); for (i in 0 until 30_000) b.ekle(ani(T0 + i * 400_000L + 1, i % 3))
    sina("büyük bellek: 51 bin anda bakım kısa, sınıra iniyor, yanıtlara dokunmuyor") { sure("bakım", 20_000) { b.bakim() }; b.anilar.count { it.etiket == Etiket.YOK } == 18_000 && b.olaySayisi == 30_000 }
    sina("büyük bellek: haftalık dosyalar eşlenerek okunuyor, sayılar belleğe açılmıyor") { val k = java.nio.file.Files.createTempDirectory("cinar").toFile(); val h = b.anilar.map { it.hafta }.distinct(); for (q in h) File(k, "$q").writeBytes(Saglama.koy(b.yaz(q)!!)); val v = b.anilar.groupBy { it.hafta }.toSortedMap().values.flatten().map { it.z to it.v.contentHashCode() }.toHashSet()
        val x = Bellek(); System.gc(); val bos = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }; sure("okuma, ${h.size} hafta", 10_000) { for (q in h.sorted()) x.oku(Saglama.al(java.io.RandomAccessFile(File(k, "$q"), "r").use { it.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, it.length()) } as java.nio.ByteBuffer)!!) }
        System.gc(); val dolu = (Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() } - bos) / (1 shl 20); println("         ${x.anilar.size} an, bellekte $dolu MB"); val ayni = x.anilar.size == b.anilar.size && x.anilar.all { (it.z to it.v.contentHashCode()) in v }; k.deleteRecursively(); ayni && dolu < 30 }
    sina("büyük bellek: olağan hâl ve yenilik kısa sürüyor") { sure("olağan hâl", 3_000) { b.baglam(1, 1)!!.n > 3_000 } && sure("yenilik", 5_000) { b.yenilik(1, 1, agPenceresi(r, false))!! > 1f } }
    sina("bakım: yinelenen çıkıyor, benzersiz kalıyor, yanıtın bütün parçaları birlikte") { val q = Bellek(); for (i in 0 until 400) q.ekle(ani(T0 + i * 1000L, Etiket.YOK, kume = i % 5)); val tek = ani(T0 - 5, Etiket.YOK, 3f); q.ekle(tek); for (i in 0 until 60) repeat(3) { q.ekle(ani(T0 + i * 1000L, Etiket.ODAK, kume = 1)) }
        val c = Bellek.fazla(q.kopya(), intArrayOf(100, 40, 9, 9)); q.cikar(c); tek !in c && q.anilar.count { it.etiket == Etiket.YOK } == 90 && q.sayi(Etiket.ODAK) == 36 && q.anilar.count { it.etiket == Etiket.ODAK } == 108 }
}

private fun akisDosyasi() {
    val f = gecici("akis"); val r = Random(4); f.writeBytes(ornek("akis")); val eski = f.readBytes()
    sina("akış dosyası: 4.8 kaydının ardına ekleniyor, geri alınınca bayt bayt eskisi") { val y = agAkisi(8, 8, 2); val o = AkisDosyasi.son(f); AkisDosyasi.yaz(f, o, y); val a = AkisDosyasi.oku(f)!!; val tek = Akis.oku(eski)!!.also { it.ekle(y) }
        val ayni = a.n == tek.n && a.yaz().contentEquals(Akis.oku(tek.yaz())!!.yaz()); AkisDosyasi.yaz(f, o, null); ayni && f.readBytes().contentEquals(eski) }
    sina("akış dosyası: yarım kalmış son bölüm yok sayılıyor, sonraki ekleme onu siliyor") { f.writeBytes(eski + agAkisi(8, 8, 2).yaz().copyOf(5_000)); val a = AkisDosyasi.oku(f)!!.n; val o = AkisDosyasi.son(f); AkisDosyasi.yaz(f, o, agAkisi(8, 8, 1)); a == 3_000 && o == eski.size.toLong() && AkisDosyasi.oku(f)!!.n == 3_000 + 2_700 }
    sina("akış dosyası: başlık bozuksa açılmıyor") { Akis.oku(ByteArray(40) { 7 }) == null && Akis.oku(ByteArray(0)) == null && !AkisDosyasi.sinirMi(f, 17) }
    f.delete(); val parca = 45_000 * 4; val saat = 102; var n = 0
    sure("$saat saatlik kaydın eklenmesi", 60_000) { while (n < saat * 18_000) { val p = uzunAkis(Random(n.toLong()), parca, { d -> d % 40 == 39 }, { d -> if (d % 97 == 5) 1 else if (d % 31 == 7) 2 else 0 }); AkisDosyasi.yaz(f, AkisDosyasi.son(f), p); n += parca } }
    sina("akış dosyası: tavan aşılınca en eski bölüm çıkıyor, blok sırası kaymıyor") { val o = AkisDosyasi.ozet(f)!!.first; val s = AkisDosyasi.son(f); val k = AkisDosyasi.ozet(f)!!; println("         $o satır, sonra ${k.first}, ${s / (1 shl 20)} MB"); s == f.length() && k.first <= AkisDosyasi.TAVAN && (o - k.first) % 4_500 == 0 && k.second.all { it.b in 0 until it.s && it.s <= k.first } && k.second.last().s - k.second.last().b in 1..300 }
    sina("akış dosyası: eğitim dengeli bir bölüm alıyor, satırlar asıllarıyla aynı") { val a = sure("seyreltme", 20_000) { AkisDosyasi.oku(f, AkisDosyasi.EGITIM)!! }; val tam = AkisDosyasi.oku(f)!!; val t = a.n; val soz = a.araliklar.filter { it.etiketli && it.ad == Ad.DAGILMA }
        println("         $t satır, ${soz.size} söylenmiş dağılma, ${a.araliklar.count { it.sira >= 0 }} dağılma adımı, en yeni ${tam.n - 1 - a.asil(t - 1)} satır önce")
        t in AkisDosyasi.EGITIM * 9 / 10..AkisDosyasi.EGITIM && (0 until t step 37).all { i -> (0 until Akis.KANAL).all { a[i, it] == tam[a.asil(i), it] } } && (1 until t).all { a.asil(it) == a.asil(it - 1) + 1 || a.asil(it) > a.asil(it - 1) && a.kopuk[it] } && tam.n - 1 - a.asil(t - 1) < 300 &&
            soz.size * 300 in AkisDosyasi.EGITIM / 4 - 300..AkisDosyasi.EGITIM / 4 && soz.all { it.s - it.b == 120 } && a.araliklar.count { it.sira >= 0 } > 40 }
    sina("sınav bölümleri: seyreltilmiş kayıtta her olay, tam kayıttakiyle aynı bölümde") { val g = gecici("kucuk"); AkisDosyasi.yaz(g, 0, uzunAkis(Random(3), 90_000, { d -> d % 20 >= 17 })); fun l(a: Akis) = AgEgitimi.olaylar(emptyList(), listOf(AgEgitimi.Kayit(1, 1, a, T0)), T0)
        val tam = l(AkisDosyasi.oku(g)!!).associate { it.grup to it.bolum }; val az = l(AkisDosyasi.oku(g, 20_000)!!); az.size > 30 && az.all { tam[it.grup] == it.bolum } && az.groupBy { it.bolum }.size == 3 }
    sina("pay: kısa kayıtlar tam giriyor") { AkisDosyasi.pay(listOf(27_000, 36_000)) == AkisDosyasi.EGITIM && AkisDosyasi.pay(List(60) { 50_000 }) == 7_200 && AkisDosyasi.pay(listOf(1_000) + List(9) { 72_000 }) == (432_000 - 1_000) / 9 }
}

private fun fotoKanali() {
    val r = Random(12); fun kare(p: FloatArray) = FloatArray(Kare.ADET) { Float.NaN }.also { z -> val o = 40 * Akis.KANAL; z[0] = p[o] * 2; z[1] = p[o + 1] * 2; z[2] = p[o + 2] * 15 / 8; z[3] = p[o + 3] * 15 / 8; z[7] = p[o + 7] * 25 / 18; z[8] = p[o + 8] * 1.6f; for (k in 0..2) z[9 + k] = p[o + 9 + k] * 3 / 1.6f; z[12] = p[o + 12] * 1.5f }
    val p = agPenceresi(r, true); val v = Ani.sikistir(p); val x = FloatArray(Ag.K * Ag.T); val g = T0 / GUN; val fk = FotoKanali(listOf(AgFoto(g * GUN + 5, true, kare(p)), AgFoto((g + 1) * GUN, false, kare(agPenceresi(r, false)))))
    fun en(k: Int) = (0 until Ag.T).maxOf { x[(Ag.FOTO + k) * Ag.T + it] }
    val b = Math.floorMod(g, 3L).toInt()
    sina("fotoğraf kanalı: benzeyen adım yüksek, fotoğraf yoksa sıfır") { FotoKanali.doldur(x, fk.olc(v), -1); val d = en(0); val o = en(1); FotoKanali.doldur(x, null, -1); println("         dağılma %.2f, odak %.2f".format(d, o)); d > 0.6f && d > o && en(0) == 0f && en(1) == 0f }
    sina("fotoğraf kanalı: ağ sınandığı günün, an kendi gününün fotoğrafını görmüyor") { FotoKanali.doldur(x, fk.olc(v), b); val gizli = en(0); FotoKanali.doldur(x, fk.olc(v, setOf(g)), -1); gizli == 0f && en(0) == 0f && en(1) > 0f }
    val (bel, q) = agVerisi(); val fotolar = mapOf((1 to 1) to List(60) { i -> AgFoto(T0 + (i % 9) * GUN + i, i % 2 == 0, kare(agPenceresi(r, i % 2 == 0))) }, (1 to 2) to List(900) { i -> AgFoto(T0 + (i % 9) * GUN + i, i % 3 == 0, kare(agPenceresi(r, i % 3 == 0))) })
    val eski = AgModeli.oku(ornek("model"))!!; val c = sure("fotoğraflı ince ayar", 60_000) { AgEgitimi.egit(bel, q, eski, false, AG_SIMDI + GUN, isParcacigi = 3, fotolar = fotolar) }; val m = c.model
    sina("fotoğraflı eğitim: model temsilcileri taşıyor, dosyadan aynı karar, silinen açınınki gidiyor") { println("         ${c.neden}"); m != null && m.fotolar[1 to 2]!!.size in 200..400 && m.fotolar[1 to 1]!!.size == 60 && kararlar(AgModeli.oku(m.yaz())!!) == kararlar(m) && m.yalniz(setOf(1), setOf(1)).fotolar.keys == setOf(1 to 1) }
    sina("fotoğraflı eğitim: yeni kanallar öğreniliyor, eski ağdan farklı") { m!!.aglar[0].w.let { w -> (0 until Ag.H).any { h -> (Ag.FOTO * 5 until Ag.K * 5).any { abs(w[h * Ag.K * 5 + it]) > 1e-4f } } } }
    sina("fotoğraf seçimi: iki etiketten 200'er, birbirine benzemeyenler") { AgFoto.sec(List(5_000) { AgFoto(T0 + it, it % 2 == 0, FloatArray(Kare.ADET) { _ -> r.nextGaussian().toFloat() }) }).let { l -> l.size == 400 && l.count { it.dagilma } == 200 } }
}

private fun takvim() { val bos = AgModeli.Sayi(0, 0); val t = (T0 / GUN / 7 * 7 + 8) * GUN + 10 * 3_600_000L; fun not(z: Long, h: Boolean) = AgTakvim.Not(z, h, 0, bos, bos, false, 1)
    val s = 3_600_000L
    val tam = not(t - 2 * GUN, true)
    sina("takvim: üç yeni yanıt ve iki saat") { AgTakvim.gunlukVakti(listOf(tam, not(t - 2 * s, false)), List(3) { t - s + it }, t) && !AgTakvim.gunlukVakti(listOf(not(t - s, false)), List(9) { t - s / 2 + it }, t) && !AgTakvim.gunlukVakti(listOf(not(t - 5 * s, false)), List(2) { t - s + it }, t) && AgTakvim.gunlukVakti(listOf(not(t + 9 * GUN, false)), List(3) { t - s + it }, t) }
    sina("takvim: dörtte bir yeni yanıtta baştan, günde en çok bir") { val e = List(100) { t - 3 * GUN + it }; AgTakvim.haftalikVakti(listOf(tam), t, e + List(25) { t - s + it }) && !AgTakvim.haftalikVakti(listOf(tam), t, e + List(24) { t - s + it }) && !AgTakvim.haftalikVakti(listOf(not(t - 3 * s, true)), t, e + List(90) { t - s + it }) && AgTakvim.haftalikVakti(listOf(tam), t + 7 * GUN, e) && AgTakvim.haftalikVakti(listOf(tam) + List(14) { not(t - GUN + it, false) }, t, e) }
    sina("takvim: eski kayıt okunuyor, son baştan eğitim uzun günlükte de duruyor") { AgTakvim.oku("5 1 0 1 2 3 4 1|9 0 2 1 2 3 4 0 77").let { it.size == 2 && it[0].sure == -1L && it[1].sure == 77L } && AgTakvim.oku(AgTakvim.yaz(listOf(tam) + List(300) { not(t + it, false) })).let { it.size == 201 && it[0].haftalik } }
}

private fun ileriOgrenci() {
    val a = Akis(); val i = OgrenciIleri(1, 2); val r = Random(9); val z = T0 + 3 * GUN; var s = 0
    fun saniye(d: Boolean) { repeat(5) { a.ekle(agSatiri(r, d, a.n, FloatArray(Akis.KANAL)), a.n == 0) }; i.ekle(Duyu.Satir(z + s++ * 1000L, duyu(r, d), gomu(r, d)), akis(r), a.n) }
    repeat(300) { saniye(false) }; a.geriAl(50); repeat(20) { i.ekle(Duyu.Satir(z + s++ * 1000L, duyu(r, false), null), akis(r), a.n) }; repeat(310) { saniye(false) }
    sina("ileri kayıt: soru açılınca geri alınan ve beklenen saniyeler yok") { i.kayit.n == 600 && a.n == 3_000 }
    repeat(3) { val b = a.n; repeat(60) { saniye(true) }; a.araliklar.add(Akis.Aralik(b, a.n, true, Ad.ADIM, false)) }
    a.araliklar.add(Akis.Aralik(1_000, 1_120, false, Ad.DAGILMA, true)); a.araliklar.add(Akis.Aralik(3_050, 3_170, false, Ad.ADSIZ, true)); val l = i.parcalar(a)
    sina("ileri örnekler: çalışma odak, dağılma dağılma, kullanıcının adlandırdığı tam ağırlıkta ve gösteriden ayrı") { val d = l.filter { it.duzeltilen }; val g = l.filter { !it.duzeltilen }
        d.size == 2 && d[0].p == 1f && d[1].p == 0f && d.all { it.agirlik == 1f && it.s - it.b >= 24 } && g.all { it.agirlik == OgrenciIleri.GOSTERI && it.s - it.b <= 121 && d.none { q -> q.x < it.y && q.y > it.x } } && g.filter { it.x >= 3_000 }.let { it.size == 3 && it.all { q -> q.p > 0.9f } } && g.filter { it.y <= 3_000 }.all { it.p < 0.1f } && g.sumOf { it.y - it.x } in 3_500..3_660 }
    sina("ileri kayıt: yarım kalan dosyadan sürüyor, akışa göre kırpılıyor") { val q = OgrenciIleri.oku(i.yaz())!!; val ayni = q.kayit.n == i.kayit.n && q.parcalar(a).map { it.b to it.s } == l.map { it.b to it.s }; q.kirp(2_000); ayni && q.kayit.n in 399..401 && OgrenciIleri.oku(ByteArray(9)) == null }
    sina("çelişen gösteri: bakılanın yarısı ayıklandıysa, düzeltilen hiç") { val g = l.last { !it.duzeltilen }; val b = List(4) { 7_000 + g.x + it * 40 }; OgrenciIleri.celisir(g, 7_000, b.toSet(), b.take(2).toSet()) && !OgrenciIleri.celisir(g, 7_000, b.toSet(), b.take(1).toSet()) && !OgrenciIleri.celisir(g, 0, b.toSet(), b.toSet()) && l.filter { it.duzeltilen }.none { OgrenciIleri.celisir(it, 7_000, b.toSet(), b.toSet()) } }
    val v = veri(4); val z1 = v.kayitlar[1].zaman(0) + 12 * 3_600_000L; val k = OgrenciKaydi(1, 1); repeat(1_200) { k.ekle(z1 + it * 1000L, duyu(r, it >= 600), gomu(r, it >= 600), null) }
    fun gosteri(ters: Boolean) = List(10) { g -> OgrenciOlayi(k.zaman(g * 120 + 119), k, g * 120, g * 120 + 120, if ((g >= 5) != ters) 0.92f else 0.08f, 0.6f, true, gosteri = true) }
    fun egit(g: List<OgrenciOlayi>) = OgrenciEgitimi.egit(OgrenciEgitimi.Girdi(v.yanitlar + g, v.kayitlar + k) { v.yumusak }, T0 + 10 * GUN, null, OgrenciEgitimi.Ara(null) {}) { false }.model!!
    sina("gösteri öğretiyor ama hiçbir sınavda sayılmıyor") { val y = egit(emptyList()); val d = egit(gosteri(false)); val t = egit(gosteri(true)); fun u(m: OgrenciModeli) = m.sonuc.bas.kayip
        println("         kayıp: gösterisiz %.3f, gösterili %.3f, ters gösterili %.3f".format(u(y), u(d), u(t))); listOf(d, t).all { it.sonuc.bas.sayi == y.sonuc.bas.sayi && it.sonuc.gun == y.sonuc.gun } && u(t) > u(d) }
    sina("gösteri: ağırlığı yanıtlarınkini geçemez") { val o = v.yanitlar.take(20); val b = List(400) { OgrenciOlayi(it.toLong(), k, 0, 120, if (it % 2 == 0) 0.92f else 0.08f, 1f, true, gosteri = true) }; val p = OgrenciEgitimi.paylastir(o + b, emptyList(), T0 + 10 * GUN); val g = p.filter { it.olay.gosteri }.sumOf { it.pay.toDouble() }; println("         gösterinin payı %.2f".format(g / p.sumOf { it.pay.toDouble() })); g / p.sumOf { it.pay.toDouble() } < 0.65 }
    sina("seçim: az veride hepsi, çokta sınıflar dengeli, en yeniler ve en eski içinde") { val q = List(10_000) { it }; val e = OgrenciSecimi.dengeli(q, 1_000) { it % 20 == 0 }; OgrenciSecimi.dengeli(q, 10_000) { it > 5 } === q && e.size == 1_000 && e.count { it % 20 == 0 } == 500 && 0 in e && 9_999 in e && e == e.sorted() && OgrenciSecimi.yanit(256L shl 20) in 600..1_000 && OgrenciSecimi.satir(64L shl 20) == 40_000 }
}

private fun buyukEgitim() {
    val b = agBellegi(31, 6, 0); val r = Random(8); val kalip = List(40) { it to agPenceresi(r, it % 5 == 0) }; for (i in 0 until 20_000) b.ekle(Ani(T0 + i * 86_000L, 1, 1 + i % 2, Etiket.YOK, 0, false, Ani.sikistir(kalip[i % 40].second)))
    for (i in 0 until 10_000) { val e = i % 5 == 0; repeat(2) { b.ekle(Ani(T0 + i * 170_000L + 7, 1, 1 + i % 2, if (e) Etiket.DAGILMA else Etiket.ODAK, T0 + i * 170_000L + 7, false, Ani.sikistir(kalip[i % 40].second.copyOf().also { p -> for (k in p.indices step 3) p[k] += 0.1f * r.nextFloat() }))) } }
    sina("büyük eğitim: 20 bin etiketsiz, 10 bin yanıtta hazırlık kısa") { val l = b.kopya(); sure("hazırlık", 40_000) { AgEgitimi.egit(l, emptyList(), null, true, AG_SIMDI + 5 * GUN) { true } }.neden == AgEgitimi.Neden.DURDU }
    if (System.getProperty("agir") != null) sina("büyük baştan eğitim") { val c = AgEgitimi.egit(b.kopya(), emptyList(), null, true, AG_SIMDI + 5 * GUN, isParcacigi = 2); println("         ${c.neden}, ${c.sure / 1000} sn"); c.neden != AgEgitimi.Neden.DURDU }
}

internal fun buyukVeri() { takvim(); ileriOgrenci(); akisDosyasi(); fotoKanali(); buyukBellek(); buyukEgitim() }

package serbest

import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.Serbest
import com.tarikbulbul.cinar.cekirdek.SerbestSorular
import kotlin.random.Random
import sinama.YapayKisi

// Serbest eğitimin kesin sınaması. Yapay veriyle çalışır; geçmesi gerçek başarı değildir.

private var gecen = 0
private var dusen = 0

/** Bir sınama. Koşul tutmazsa ya da hata verirse düştü yazılır, ötekiler sürer. */
private fun sina(ad: String, f: () -> Boolean) {
    val s = try { f() } catch (e: Throwable) { e.printStackTrace(); false }
    if (s) gecen++ else dusen++
    println((if (s) "  geçti  " else "  DÜŞTÜ  ") + ad)
}

private val NAN = Float.NaN
private fun bosV() = FloatArray(Akis.KANAL) { NAN }

/** i. satır: saati T0 + (i+1)*200 ms. */
private fun kesinBesle(s: Serbest, i: Int, v: FloatArray = bosV(), l: Float = NAN, e: Float = NAN, h: Float = NAN, d: Float = NAN, sy: Float = NAN, f: Float = NAN) {
    s.satir(T0 + (i + 1) * 200L, v, false, l, e, h, d, sy, f)
}

/** Her değer azalıyorsa (küçük tolerans içinde) true. */
private fun azalir(l: List<Float>, tol: Float = 1e-3f) = l.zipWithNext().all { (a, b) -> b <= a + tol }

private fun goster(e: Serbest.Etiketli) = "%s p=%.3f uyum=%.2f foto=%d capali=%b".format(e.durum, e.p, e.uyum, e.foto, e.capali)

// ---------- 1. Komşu kareler ----------
private fun komsu() {
    // Kanıtsız 2100 satır (7 dk); 3 dakikadan fazla kanıtsız kalması için kenarlarda yeterli boşluk bırakıldı.
    val n = 2100; val b = 1020; val s0 = b + 120
    val sr = Serbest(T0)
    for (i in 0 until n) kesinBesle(sr, i)
    sr.yanit(b, s0, true)
    val ic = (b until s0).minOf { sr.p[it] }
    val onceL = (1..b).map { sr.p[b - it] }            // onceL[k-1]: k satır önce
    val sonraL = (1..(n - s0)).map { sr.p[s0 + it - 1] } // sonraL[k-1]: k satır sonra (k=1: 0,2 sn)
    println("  içi en az %.4f | önce 0,2sn %.4f 0,4sn %.4f | sonra 0,2sn %.4f 0,4sn %.4f | 2dk önce %.4f 2dk sonra %.4f"
        .format(ic, onceL[0], onceL[1], sonraL[0], sonraL[1], onceL[599], sonraL[599]))
    sina("komşu: yanıtlanan yerde p>0.95") { ic > 0.95f }
    sina("komşu: önce 0,2 ve 0,4 sn p>0.9") { onceL[0] > 0.9f && onceL[1] > 0.9f }
    sina("komşu: sonra 0,2 ve 0,4 sn p>0.9") { sonraL[0] > 0.9f && sonraL[1] > 0.9f }
    sina("komşu: önce uzaklaştıkça p tekdüze azalır") { azalir(onceL) }
    sina("komşu: sonra uzaklaştıkça p tekdüze azalır") { azalir(sonraL) }
    sina("komşu: önce 2+ dk uzakta p<0.5") { onceL.drop(599).all { it < 0.5f } }
    sina("komşu: sonra 2+ dk uzakta p<0.5") { sonraL.drop(599).all { it < 0.5f } }
}

// ---------- 2. Sonraki satırlar öncekini etkiler ----------
private fun sonradanKanit() {
    val n = 2000; val e0 = 1000
    val taban = Serbest(T0)
    for (i in 0 until n) kesinBesle(taban, i)
    taban.hesapla()
    val sr = Serbest(T0)
    for (i in 0 until n) kesinBesle(sr, i, l = if (i in e0 until e0 + 300) 3f else NAN)
    sr.hesapla()
    val kanitli = sr.p[e0 - 25]; val kanitsiz = taban.p[e0 - 25]
    println("  kanıttan 5 sn önce: kanıtlı p=%.4f, kanıtsız p=%.4f".format(kanitli, kanitsiz))
    sina("sonradan kanıt: 5 sn önceki p, kanıt yokken olduğundan yüksek") { kanitli > kanitsiz }
}

// ---------- 3. Yöntem karşılaştırması ----------
private fun ornek(l: Float, e: Float, h: Float, f: Float = NAN): Serbest.Etiketli {
    val sr = Serbest(T0)
    for (i in 0 until 400) kesinBesle(sr, i, l = l, e = e, h = h, f = f)
    sr.hesapla()
    return sr.etiket(100)
}

private fun yontemler() {
    val a = ornek(3f, 3f, 3f); println("  aynı dağılma: ${goster(a)}")
    sina("karşılaştırma: iki yöntem güçlü aynı (dağılma) → DAGILMA") { a.durum == Serbest.Durum.DAGILMA && !a.capali }
    val b = ornek(-3f, -3f, -3f); println("  aynı odak: ${goster(b)}")
    sina("karşılaştırma: iki yöntem güçlü aynı (odak) → ODAK") { b.durum == Serbest.Durum.ODAK && !b.capali }
    val c = ornek(3f, 3f, -3f); println("  zıt (eski dağılma, hareket odak): ${goster(c)}")
    sina("karşılaştırma: zıt yöntemler → BELIRSIZ") { c.durum == Serbest.Durum.BELIRSIZ }
    val d = ornek(-3f, -3f, 3f); println("  zıt (eski odak, hareket dağılma): ${goster(d)}")
    sina("karşılaştırma: zıt yöntemler (ters yön) → BELIRSIZ") { d.durum == Serbest.Durum.BELIRSIZ }
    // Birleşik yargı çok güçlü tutulur ki fotoğrafın payı sonucu yalnız o değiştirsin.
    val e = ornek(10f, 3f, 3f, -2f); println("  fotoğraf ters (−2), yöntemler dağılma: ${goster(e)}")
    sina("fotoğraf tersse → BELIRSIZ") { e.durum == Serbest.Durum.BELIRSIZ }
    val f = ornek(3f, 3f, 3f, 2f); println("  fotoğraf aynı (+2): ${goster(f)}")
    sina("fotoğraf aynıysa → DAGILMA") { f.durum == Serbest.Durum.DAGILMA }
}

// ---------- 4. Kullanıcının sözü üstündür ----------
private fun kullaniciSozu() {
    val sr = Serbest(T0)
    for (i in 0 until 400) kesinBesle(sr, i, l = 3f, e = 3f, h = 3f)
    sr.yanit(100, 220, false)
    val a = sr.etiket(100); println("  yöntemler dağılma, kullanıcı odak: ${goster(a)}")
    sina("kullanıcı sözü: yöntemler dağılma derken ODAK, capali=true") { a.durum == Serbest.Durum.ODAK && a.capali }

    val sr2 = Serbest(T0)
    for (i in 0 until 400) kesinBesle(sr2, i, l = -3f, e = -3f, h = -3f)
    sr2.yanit(100, 220, true)
    val b = sr2.etiket(100); println("  yöntemler odak, kullanıcı dağılma: ${goster(b)}")
    sina("kullanıcı sözü: yöntemler odak derken DAGILMA, capali=true") { b.durum == Serbest.Durum.DAGILMA && b.capali }
}

// ---------- 5. Yöntem ayarı ----------
private fun yontemAyari() {
    // Birleşik yargı ve bir yöntem sürekli +1,5 (hep dağılma). 5 yerde kullanıcı "odak" der.
    val n = 12000; val sr = Serbest(T0)
    for (i in 0 until n) kesinBesle(sr, i, l = 1.5f, e = 1.5f)
    sr.hesapla()
    val onceA = sr.p.copyOfRange(9000, 9120).average().toFloat()
    val onceB = sr.p.copyOfRange(10800, 10920).average().toFloat()
    for (b in listOf(1200, 2400, 3600, 4800, 6000)) sr.yanit(b, b + 120, false)
    val sonraA = sr.p.copyOfRange(9000, 9120).average().toFloat()
    val sonraB = sr.p.copyOfRange(10800, 10920).average().toFloat()
    println("  uzak pencere 9000: önce %.3f sonra %.3f | 10800: önce %.3f sonra %.3f".format(onceA, sonraA, onceB, sonraB))
    sina("yöntem ayarı: 5 odak yanıtından sonra uzak p en az 0,2 düşer") { onceA - sonraA > 0.2f && onceB - sonraB > 0.2f }
}

// ---------- 6. Kopukluk ----------
private fun kopukluk() {
    val sr = Serbest(T0)
    for (i in 0 until 1200) {
        val t = T0 + (i + 1) * 200L + if (i >= 600) 4000L else 0L // 600. satırdan önce 4 sn boşluk
        sr.satir(t, bosV(), false, 3f, NAN, NAN, NAN, NAN, NAN)
    }
    sr.hesapla()
    sina("kopukluk: 3 sn'den uzun aradan sonraki satır kopuk") { sr.akis.kopuk[600] }
    sina("eğitime giden yanıt: sorulan an ve öncesi, bir dakika") { sr.yanitAraligi(1000) == (820 to 1120) }
    sina("eğitime giden yanıt: boşluğun öncesi alınmaz") { sr.yanitAraligi(650) == (600 to 770) }
    sina("eğitime giden yanıt: kaydın başını aşmaz") { sr.yanitAraligi(40) == (0 to 160) }
}

// ---------- 7. soruAcildi ----------
private fun sorulmaz() {
    val sr = Serbest(T0)
    for (i in 0 until 1000) kesinBesle(sr, i)
    sr.soruAcildi()
    val a = sr.n
    sr.soruAcildi()
    val b = sr.n
    sina("soruAcildi: son 15 satır silinir") { a == 985 }
    sina("soruAcildi: iki kez çağrılınca ikinci kez silmez") { b == 985 }
    for (i in 1000 until 1030) kesinBesle(sr, i)
    sina("soru açıkken satır eklenmez") { sr.n == 985 }
    val t0 = sr.z(999)
    sr.soruKapandi(t0)
    for (k in 1..24) sr.satir(t0 + k * 200L, bosV(), false, NAN, NAN, NAN, NAN, NAN, NAN)
    val n24 = sr.n
    sr.satir(t0 + 26 * 200L, bosV(), false, NAN, NAN, NAN, NAN, NAN, NAN)
    sina("kapandıktan sonra 5 sn'ye kadar satır eklenmez") { n24 == 985 }
    sina("kapandıktan 5 sn sonra satır eklenir") { sr.n == 986 }

    val s2 = Serbest(T0)
    for (i in 0 until 1000) kesinBesle(s2, i)
    s2.yanit(960, 1000, true)
    s2.soruAcildi()
    sina("soruAcildi: yanıtlanmış (son) satırları silmez") { s2.n == 1000 }

    val s3 = Serbest(T0)
    for (i in 0 until 1000) kesinBesle(s3, i)
    s3.yanit(970, 990, false)
    s3.soruAcildi()
    sina("soruAcildi: yanıtlanmış satırlara kadar siler, yanıtı silmez") { s3.n == 990 }
}

// ---------- 8. SerbestSorular ----------
/** Sınama sahnesi: her biri 3 dakikalık blok. Kararsız (yöntemler zıt), odak ve dağılma blokları sırayla. */
private class KesinSatir(val v: FloatArray, val y: FloatArray)

private fun kesinSahne(tohum: Int, dk: Int): List<KesinSatir> {
    val l = ArrayList<KesinSatir>()
    repeat(dk / 3) { k ->
        val tur = if (k % 2 == 0) 0 else if ((k / 2) % 2 == 0) 1 else 2 // 0: kararsız, 1: odak, 2: dağılma
        // Her blok ayrı bir gün ve ayrı davranış: kararsız anlar birbirine benzemesin.
        val rr = Random(tohum * 131L + k)
        val gun = YapayKisi(tohum * 97 + k, 0.55f).Gun(Random(tohum * 977L + k * 13L + 5))
        val y = when (tur) {
            0 -> floatArrayOf(NAN, 3f, -3f, NAN, NAN, NAN)
            1 -> floatArrayOf(-3f, -3f, -3f, NAN, NAN, NAN)
            else -> floatArrayOf(3f, 3f, 3f, NAN, NAN, NAN)
        }
        val dag = if (tur == 0) rr.nextBoolean() else tur == 2
        for (v in gun.satirlar(dag, 900)) l.add(KesinSatir(v, y))
    }
    return l
}

/** Sorunun iç kuyruğu (tanılama için, yalnız yazdırmada kullanılır). */
private val kuyrukAlani = SerbestSorular::class.java.getDeclaredField("kuyruk").apply { isAccessible = true }
@Suppress("UNCHECKED_CAST")
private fun kuyrukB(q: SerbestSorular): List<Int> = (kuyrukAlani.get(q) as List<SerbestSorular.Soru>).map { it.b }

/** Sahneyi satır satır besler, saniyede bir tik atar. Soru ekranda değilken satırlar düşmez; açıkken düşer, motor bunu kendisi yapar. */
private class KesinKos(tohum: Int, dk: Int, val resim: (Int) -> List<ByteArray> = { listOf(ByteArray(1)) }) {
    val s = Serbest(T0)
    val q = SerbestSorular(s)
    private val satirlar = kesinSahne(tohum, dk)
    var i = 0; private set
    val acilan = ArrayList<SerbestSorular.Soru>()
    fun zaman(): Long = T0 + i * 200L

    /** Bir satır (200 ms). tik: saniyede bir çağrılır. Dönüş: bu adımda yeni soru açıldıysa true. */
    fun adim(uygun: Boolean, tik: Boolean = true): Boolean {
        val t = T0 + (i + 1) * 200L
        val r = satirlar.getOrNull(i)
        if (r != null) s.satir(t, r.v, false, r.y[0], r.y[1], r.y[2], r.y[3], r.y[4], r.y[5]) else kesinBesle(s, i)
        i++
        if (!tik || i % 5 != 0) return false
        if (!q.tik(t, uygun, resim)) return false
        acilan.add(q.acik!!)
        return true
    }
    /** Dönüş: bu sürede açılan soru sayısı. */
    fun sn(sec: Int, uygun: Boolean): Int { var c = 0; repeat(sec * 5) { if (adim(uygun)) c++ }; return c }
    /** Bir soru açılana kadar, en çok sec saniye. */
    fun kadarAc(sec: Int, uygun: Boolean): Boolean { repeat(sec * 5) { if (adim(uygun)) return true }; return false }
}

private fun soruAkisi() {
    // (a) ilk 4 dakikada soru yok
    val a = KesinKos(1, 30)
    sina("(a) ilk 4 dakikada soru yok") { a.sn(239, true) == 0 && a.q.acik == null }

    // (b) uygunken kararsız an: tik true, açık dolu
    val b = KesinKos(2, 30)
    val bAc = b.kadarAc(600, true)
    val bZaman = b.zaman()
    sina("(b) uygunken kararsız an: tik true, acik dolu") { bAc && b.q.acik != null }
    sina("(b) açılan an kararsız ve 4 dk'dan sonra") {
        b.q.acik?.let { b.s.etiket(it.b).durum == Serbest.Durum.BELIRSIZ && bZaman >= T0 + 240_000L } == true
    }

    // (c) uygun değilken açılmaz, bekleyen artar
    val c = KesinKos(3, 30)
    val cAc = c.sn(600, false)
    sina("(c) uygun değilken soru açılmaz, bekleyen artar") { cAc == 0 && c.q.acik == null && c.q.bekleyen >= 1 }

    // (d) 45 sn yanıtsız kalan soru bekleyenlere geçer
    val d = KesinKos(4, 30)
    d.kadarAc(600, true)
    val dBek = d.q.bekleyen
    d.sn(40, true)
    val d40 = d.q.acik != null
    d.sn(10, true)
    sina("(d) 45 sn'den önce kapanmaz") { d40 }
    sina("(d) 45 sn yanıtsız: kapanır ve bekleyenlere geçer") { d.q.acik == null && d.q.bekleyen == dBek + 1 }

    // (e) uygunAn ile seri açılır, YOK seriyi durdurur
    val e = KesinKos(5, 45)
    e.sn(900, false)
    val eBek = e.q.bekleyen
    val eBs = kuyrukB(e.q)
    for (b in eBs) println("  seri aday b=$b yanıttan önce: ${goster(e.s.etiket(b))}")
    val eIlk = e.q.uygunAn(e.zaman())
    val gosterilen = ArrayList<Int>()
    var cevap = 0; var kopma = false
    while (e.q.acik != null) {
        gosterilen.add(e.q.acik!!.b)
        e.q.yanitla(e.zaman(), Etiket.DAGILMA); cevap++
        if (e.q.acik == null && e.q.bekleyen > 0) kopma = true
    }
    println("  seri: bekleyen $eBek, yanıtlanan $cevap")
    for (b in eBs.filter { it !in gosterilen }) println("  seri düşen aday b=$b, sonra: ${goster(e.s.etiket(b))}")
    sina("(e) uygunAn birikeni açar") { eIlk && eBek >= 2 }
    sina("(e) her yanıttan sonra sıradaki kendiliğinden açılır") { !kopma }
    sina("(e) kuyruk bitince durur, yanıtlanan = bekleyen") { e.q.bekleyen == 0 && e.q.acik == null && cevap == eBek }
    // (f) aynı an iki kez yanıta sunulmaz
    sina("(f) aynı an iki kez yanıta sunulmaz") { gosterilen.distinct().size == gosterilen.size }

    val e2 = KesinKos(5, 45)
    e2.sn(900, false)
    val e2Bek = e2.q.bekleyen
    e2.q.uygunAn(e2.zaman())
    val e2Yanit = e2.q.yanitla(e2.zaman(), Etiket.YOK)
    sina("(e) YOK ile seri durur, sıradaki açılmaz") { e2Yanit == null && e2.q.acik == null }
    sina("(e) kalanlar bekler (YOK edilen de dahil)") { e2.q.bekleyen == e2Bek }

    // (g) bitir: en çok 12 soru, hepsi yanıtlanınca tamam
    val g = KesinKos(6, 60)
    repeat(18000) { g.adim(false, tik = false) }
    g.q.bitir(g.zaman(), g.resim)
    val gYeni = g.q.bekleyen + (if (g.q.acik != null) 1 else 0)
    println("  bitir: $gYeni soru açıldı/bekliyor")
    sina("(g) bitir: en çok 12 soru") { gYeni <= 12 }
    sina("(g) bitir: yeterli aday varken 12 soru") { gYeni == 12 }
    val gOnce = g.q.tamam
    var gCevap = 0
    while (g.q.acik != null) { g.q.yanitla(g.zaman(), Etiket.DAGILMA); gCevap++ }
    println("  bitir: yanıtlanan $gCevap, tamam ${g.q.tamam}")
    sina("(g) hepsi yanıtlanınca tamam=true") { !gOnce && g.q.tamam && gCevap == gYeni }

    // (h) birak: tamam
    val h = KesinKos(7, 30)
    h.sn(600, false)
    val hBek = h.q.bekleyen
    h.q.birak()
    sina("(h) birak sonrası tamam=true") { hBek >= 1 && h.q.acik == null && h.q.bekleyen == 0 && h.q.tamam }

    // (i) resimsiz an sorulmaz
    val iK = KesinKos(8, 30, { emptyList() })
    val iAcilan = iK.sn(1200, true)
    iK.q.bitir(iK.zaman(), iK.resim)
    sina("(i) resimsiz an sorulmaz") { iAcilan == 0 && iK.q.acik == null && iK.q.tamam }
    val iK2 = KesinKos(9, 30, { b -> if (b < 3000) listOf(ByteArray(1)) else emptyList() })
    iK2.sn(1200, true)
    sina("(i) resimsiz an sorulmaz (kısmi resim)") { iK2.acilan.isNotEmpty() && iK2.acilan.all { iK2.resim(it.b).isNotEmpty() } }

    // (j) üç kez kapatılan soru bir daha gelmez
    val j = KesinKos(10, 30)
    j.kadarAc(600, true)
    val q0 = j.q.acik
    sina("(j) ilk soru açıldı") { q0 != null }
    if (q0 != null) {
        var yenidenAcildi = 0
        for (t in 1..3) {
            j.q.yanitla(j.zaman(), Etiket.YOK)
            if (t < 3 && j.q.uygunAn(j.zaman()) && j.q.acik === q0) yenidenAcildi++
        }
        val kuyrukBos = j.q.bekleyen == 0
        sina("(j) kapatılan soru 1-2. kapanıştan sonra yeniden gelir") { yenidenAcildi == 2 }
        sina("(j) üçüncü kapanıştan sonra kuyrukta yok") { kuyrukBos && !j.q.uygunAn(j.zaman()) }
        val onceki = j.acilan.size
        j.sn(900, true)
        sina("(j) üç kez kapatılan soru bir daha açılmaz") { j.acilan.drop(onceki).none { it === q0 } }
    }
}

// ---------- 9. Süre ----------
private fun sure() {
    val satirlar = kesinSahne(11, 180) // 54000 satır
    val sr = Serbest(T0)
    for ((i, r) in satirlar.withIndex()) sr.satir(T0 + (i + 1) * 200L, r.v, false, r.y[0], r.y[1], r.y[2], r.y[3], r.y[4], r.y[5])
    val n0 = sr.n
    kesinBesle(sr, satirlar.size) // EN_COK sonrası
    val t0 = System.nanoTime()
    sr.hesapla()
    val e = sr.etiketler()
    val ms = (System.nanoTime() - t0) / 1_000_000
    println("  süre: 54000 satırda hesapla+etiketler $ms ms (${e.size} etiket)")
    sina("süre: 54000 satırda hesapla+etiketler 1,5 sn'den kısa") { ms < 1500 }
    sina("EN_COK (54000) sonrası satır eklenmez") { n0 == 54000 && sr.n == 54000 }
}

// ---------- 10. Uç durumlar ----------
private fun uc() {
    val bos = Serbest(T0)
    sina("boş: hesapla/etiketler/ozet/sorulacaklar patlamaz") {
        bos.hesapla(); bos.etiketler(); bos.ozet(); bos.sorulacaklar(emptyList(), 5).isEmpty()
    }
    sina("boş: SerbestSorular tik/bitir patlamaz") {
        val q = SerbestSorular(Serbest(T0))
        val ac = q.tik(T0, true) { listOf(ByteArray(1)) }
        q.bitir(T0) { listOf(ByteArray(1)) }
        !ac && q.tamam
    }
    val nan = Serbest(T0)
    for (i in 0 until 1200) kesinBesle(nan, i)
    nan.hesapla()
    sina("bütün NaN: p sonlu") { nan.p.size == 1200 && nan.p.all { it.isFinite() } }
    sina("bütün NaN: etiketler ve özet patlamaz") { nan.etiketler(); nan.ozet(); true }
}

fun kesin(): Boolean {
    gecen = 0; dusen = 0
    komsu()
    sonradanKanit()
    yontemler()
    kullaniciSozu()
    yontemAyari()
    kopukluk()
    sorulmaz()
    soruAkisi()
    sure()
    uc()
    println("\n$gecen geçti, $dusen düştü")
    return dusen == 0
}

package veri

/** Bir satır: 20 ölçü (cekirdek/Akis.kt sırasıyla), gerçek hâl, davranış türü ve işaretler. */
class Satir(val v: FloatArray, /** 0 odak, 1 dağılma, 2 masada değil. */ val gercek: Int, val tur: Int, /** [Isaret] toplamı. */ val isaret: Int)

/** Satırın teşhis işaretleri. Yöntemlere verilmez. */
object Isaret { /** Bir hâlden ötekine geçiş. */ const val GECIS = 1; /** Hapşırma, su içme, telefona bakıp bırakma gibi seyrek olay. */ const val UC = 2; /** Dışarıdan çalışmadan ayırt edilemeyen dalma. */ const val AYRILMAZ = 4; /** Yönergeyle yapılan. */ const val GOSTERI = 8; /** İki hâlin arası. */ const val ARA = 16; /** Dalmadan önceki ya da dalmaya varmayan yavaşlama. */ const val YAVAS = 32 }

/** Kameranın bir yeri: açı, uzaklık, neyin kadraja girdiği. Aynı kişide açılar değişince bütün ölçüler birlikte kayar. */
class Aci(tohum: Long, val no: Int) {
    private val z = Zar(Zar.tohum(tohum, 4, no.toLong()))
    val yan = z.u(-14f, 14f); val dik = z.u(-5f, 5f); val yatik = z.u(-0.10f, 0.10f); val gKazanc = z.u(0.85f, 1.12f); val bKazanc = z.u(0.88f, 1.10f)
    val yerX = z.u(-0.10f, 0.10f); val yerY = z.u(-0.07f, 0.07f); val yakin = z.g() * 0.12f; val govde = z.g() * 9f
    /** Bu yüksekliğin altındaki bilek kadraj dışında kalır (omuz genişliği cinsinden, aşağı artı). */
    val bilekSinir = z.u(0.80f, 1.12f); val vucutKayip = if (z.olur(0.25f)) z.u(0.02f, 0.10f) else 0.004f
    val boyun = z.g() * 0.10f; val one = z.g() * 0.10f; val gurultu = z.u(0.8f, 1.3f); val parlama = z.g() * 7f
}

/**
 * Kişinin kesintisiz bir oturumu: saniyede beş satır. Davranış yarı-Markov bölümlerden, hareket ortak bir bedenden gelir: baş döner,
 * bakış, yüzün yeri ve gövde onunla birlikte döner. Yönerge verilirse gösteri başlar, geri çekilince kişi kendi hâline döner.
 */
class Akim(val kisi: Insan, val gun: Int, val aci: Aci, tohum: Long, /** Dağılmanın olağana oranı. İleri eğitimin çalışmasında kişi kendini tutar. */ private val dalma: Float = 1f) {
    private val z = Zar(Zar.tohum(kisi.tohum, 5, gun.toLong(), aci.no.toLong(), tohum)); private val haller = kisi.haller(gun)
    private class Evre(val tur: Tur, val p: FloatArray, val n: Int, val gercek: Int, val isaret: Int, val gecis: Int)
    private val plan = ArrayDeque<Evre>(); private var evre: Evre; private var kalan = 0; private var gecisKalan = 0; private var gecisTop = 1
    private var bas = FloatArray(H.N); private val p = FloatArray(H.N); private var dagilmis = false; private var sonOdak = Tur.OKUMA; private var satirNo = 0
    private var gosteriNo = 0; private var uc: Evre? = null; private var ucKalan = 0; private var gecisDegis = 0; private var zaman = 0f
    /** Kalite sınavı için: gerçekte kaç kırpma oldu, sabitleme süreleri, en hızlı baş dönüşü. */
    var kirpma = 0; private set; val sabitlemeler = ArrayList<Float>(); var olc = false; var enHizliBas = 0f; private set

    // Günün koşulu: oturumdan ve istenen yönergelerden bağımsızdır, aynı gün ve açıda hep aynıdır.
    private val gz = Zar(Zar.tohum(kisi.tohum, 6, gun.toLong(), aci.no.toLong()))
    private val gx0 = gz.g() * 1.6f; private val gy0 = gz.g() * 1.6f; private val bx0 = gz.g() * 2f; private val by0 = gz.g() * 2f
    private val yx0 = gz.g() * 0.03f; private val yy0 = gz.g() * 0.02f; private val yk0 = gz.g() * 0.08f; private val gv0 = gz.g() * 6f; private val el0 = gz.g() * 0.05f
    private val isik = gz.u(0.8f, 1.35f) * aci.gurultu * kisi.titreme; private val parla = if (kisi.gozluk) gz.u(0.5f, 2.2f) else 0f

    init { bolum(); evre = plan.removeFirst(); kalan = evre.n; bas = evre.p; evre.p.copyInto(p) }

    // ---- Davranış ----

    private fun sapma(p: FloatArray, s: Float) = H.sinirla(FloatArray(H.N) { k -> p[k] + z.g() * s * H.OLCEK[k] })
    private fun yapi(t: Tur, n: Int, gercek: Int, isaret: Int = 0): Evre {
        val q0 = haller[t.ordinal]; var q = q0; var im = isaret
        // Evrelerin bir bölümü iki hâlin arasıdır.
        if (z.olur(0.33f)) { q = H.ara(q0, haller[z.tart(kisi.siklik(t.dagilma, gun))], z.u(0.15f, 0.5f)).also { it[H.TEL] = q0[H.TEL] }; im = im or Isaret.ARA }
        return Evre(t, sapma(q, 0.35f), n.coerceAtLeast(10), gercek, im or if (t == Tur.YAVAS && gercek == 0) Isaret.YAVAS else 0, 10 + z.tam(16))
    }
    private fun olur(t: Tur) = kisi.ilkGun[t.ordinal].let { it <= gun || it == Insan.HIC }
    private fun sn(a: Float, b: Float) = (z.u(a, b) * 5).toInt()

    private fun odakBolumu() {
        // Süre uzadıkça dalma biraz sıklaşır.
        var n = (z.ln(kisi.odakSn / (dalma * (0.9f + 0.25f * (satirNo / 18_000f).coerceAtMost(1f))), 0.6f).coerceIn(20f, 1500f) * 5).toInt()
        while (n > 0) {
            val sira = kisi.odakSira.filter { l -> l.all(::olur) }
            if (z.olur(kisi.zincir * 0.6f) && sira.isNotEmpty() && n > 500) for ((i, t) in z.sec(sira).withIndex()) {
                // Ortadaki adım kısadır: düşünüp yazmaya döner, kalemi çevirip sürdürür.
                val s = if (t in KISA && i > 0) sn(6f, 22f) else sn(25f, 90f); plan.addLast(yapi(t, s, 0)); n -= s; if (t !in KISA) sonOdak = t }
            else { val t = Tur.entries[z.tart(kisi.siklik(false, gun))]; val s = minOf(n.coerceAtLeast(60), if (t == Tur.DUSUNME) sn(10f, 40f) else sn(30f, 120f)); plan.addLast(yapi(t, s, 0)); n -= s; if (t != Tur.DUSUNME) sonOdak = t }
            // Dalmaya varmayan yavaşlama ve kısa kıpırdanma çalışmanın parçasıdır.
            if (z.olur(0.10f)) { val s = sn(8f, 20f); plan.addLast(yapi(Tur.YAVAS, s, 0)); n -= s }
            if (z.olur(0.12f)) { val s = sn(4f, 11f); plan.addLast(yapi(Tur.KIPIR, s, 0)); n -= s }
        }
    }
    private fun dagilmaBolumu() {
        var n = (z.ln(kisi.dagilmaSn, 0.8f).coerceIn(8f, 480f) * 5).toInt()
        if (z.olur(kisi.ayrilmaz)) { while (n > 0) { val s = minOf(n, sn(30f, 90f)); plan.addLast(yapi(sonOdak, s, 1, Isaret.AYRILMAZ)); n -= s }; return }
        val sira = kisi.dagSira.filter { l -> l.all(::olur) }
        if (z.olur(kisi.zincir) && sira.isNotEmpty()) { val l = z.sec(sira)
            for ((i, t) in l.withIndex()) if (t == Tur.YAVAS) plan.addLast(yapi(t, sn(10f, 30f), 0)) else { val s = if (i == l.size - 1) maxOf(n, 25) else minOf(maxOf(n / 3, 25), sn(6f, 22f)); plan.addLast(yapi(t, s, 1)); n -= s } }
        while (n > 25) { val s = minOf(n, sn(8f, 40f)); plan.addLast(yapi(Tur.entries[z.tart(kisi.siklik(true, gun))], s, 1)); n -= s }
    }
    /** Sıradaki bölüm. Çalışma ve dağılma sırayla gelir. */
    private fun bolum(ilk: Boolean = true) { dagilmis = if (ilk) z.olur(kisi.dagilmaPay * dalma) else !dagilmis; if (dagilmis) dagilmaBolumu() else odakBolumu(); if (plan.isEmpty()) odakBolumu() }

    /** Yönerge verir; null: kendi hâline bırakır. Davranış o an başlar; geç görmeyi [CanliKisi] ekler. */
    fun yonerge(no: Int?) {
        plan.clear(); gosteriNo = no ?: 0; val once = evre
        if (no == null) { dagilmis = z.olur(0.75f); bolum(false) }
        else { val (t, q) = kisi.gosteri(no, gun, z); val f = kisi.gosteriFarki; val g = if (t.dagilma) 1 else 0
            // Gösteri tekdüzedir. Uzayınca gevşer: kişi davranışı bütün süre aynı güçte sürdüremez.
            val a = sapma(q, 0.35f * (1 - f)); val n = (z.u(14f, 30f) * (1 - 0.6f * f) * 5).toInt()
            val gevsek = H.ara(a, haller[(if (t.dagilma) t.ikiz else t).ordinal], if (t.dagilma) 0.55f * f else 0f).also { it[H.TEL] = a[H.TEL] }
            // Çalışırken arada gerçekten dalınır.
            val dal = !t.dagilma && z.olur(0.05f)
            repeat(20) { plan.addLast(Evre(t, a, n, g, Isaret.GOSTERI, 8 + z.tam(10))); if (dal && it == 0) dagilmaBolumu() else plan.addLast(Evre(t, gevsek, n / 2, g, Isaret.GOSTERI, 12)) } }
        gec(plan.removeFirst(), once)
    }
    private fun gec(y: Evre, once: Evre) { bas = p.copyOf(); evre = y; kalan = y.n; gecisTop = minOf(y.gecis, maxOf(5, y.n / 2)); gecisKalan = gecisTop; if (once.gercek != y.gercek) gecisDegis = gecisTop }

    private fun ucBasla(): Evre { val a = p.copyOf(); val q = z.u()
        fun e(n: Int, gercek: Int = evre.gercek, tur: Tur = evre.tur) = Evre(tur, H.sinirla(a), n, gercek, Isaret.UC, 4)
        return when {
            q < 0.28f -> { a[H.BDIK] -= 16f; a[H.ELYUZ] = 1f; a[H.KAPAK] = 1f; a[H.UZUNK] = 14f; a[H.BOYNA] = 4f; e(12 + z.tam(10)) }                                  // hapşırma, öksürme
            q < 0.52f -> { a[H.BDIK] += 12f; a[H.TY] = 6f; a[H.ELYUZ] = 1f; a[H.ELYUK] = 0.6f; a[H.SATIR] = 0f; a[H.ONE] -= 0.2f; e(25 + z.tam(25)) }                  // su içme
            q < 0.72f -> { a[H.ELYUZ] = 0.95f; a[H.ELOYNA] = 0.15f; a[H.BDIK] -= 4f; e(12 + z.tam(18)) }                                                             // gözlük, saç, yüz
            q < 0.88f && gosteriNo == 0 -> { haller[Tur.TELEFON.ordinal].copyInto(a); a[H.TEL] = 0.8f; e(20 + z.tam(50), 1, Tur.TELEFON) }                             // telefona bakıp bırakma
            gosteriNo == 0 && z.olur(0.5f) -> e(150 + z.tam(600), 2, Tur.YOK)                                                                                         // kalkıp dönme
            else -> { haller[Tur.GERINME.ordinal].copyInto(a); e(20 + z.tam(20)) } } }                                                                               // gerinme

    // ---- Hareket ----

    private var fx = 0f; private var fy = -7f; private var fKalan = 0f; private var satirX = -6f; private var sayfaY = 0f; private var fBas = 0f
    private var kacKalan = 0f; private var kacX = 0f; private var kacY = 0f
    private var by = 0f; private var bd = -12f; private var be = 0f; private var hy = 0f; private var hd = 0f; private var he = 0f
    private var oy = 0f; private var od = 0f; private var oe = 0f; private var gox = 0f; private var goy = 0f; private var gon = 0f; private var gog = 0f
    private val beden = FloatArray(6); private val bedenHiz = FloatArray(6); private val durus = FloatArray(6) { z.g() * DURUS[it] * 0.6f }
    private var elde = false; private var elK = 0f; private var elKh = 0f; private var elx = 0f; private var ely = 0f; private var elx2 = 0f; private var ely2 = 0f; private var kalem = -1f; private var yukK = 0f
    /** Yüze giden el: çoğunlukla yazmayan. */
    private val yuzEli = if (gz.olur(0.75f) == kisi.solak) 0 else 1
    private var kapaliBas = 99f; private var kapaliSon = -1f; private var kapaliDer = 0f; private var ara = 0f
    private var titre = 0f; private var egX = 0f; private var egY = 0f; private var kayipGoz = false; private var kayipYuz = 0; private var kayipSay = 0; private var kayipVucut = false; private val kayipBilek = BooleanArray(2)
    private var telGor = false; private var sonV: FloatArray? = null

    private fun sabitle() {
        if (olc && fBas > 0f) sabitlemeler.add(fBas)
        val s = z.ln(p[H.SABIT] * 0.94f, 0.36f).coerceIn(0.07f, 9f); fKalan = s; fBas = s; val ox = fx
        if (kacKalan > 0f) { fx = kacX + z.g() * 2f; fy = kacY + z.g() * 1.5f; return }
        if (z.olur((p[H.KACIS] / 60f * p[H.SABIT]).coerceAtMost(0.8f))) { kacKalan = z.ln(0.8f, 0.5f); val y = if (z.olur(0.5f)) 1f else -1f; kacX = p[H.TX] + y * p[H.KACUZ] * z.u(0.7f, 1.3f); kacY = p[H.TY] + z.g() * 5f + 3f; fx = kacX; fy = kacY; goz(ox); return }
        if (z.olur(p[H.SATIR])) {
            // Satır: 7-9 harflik (yaklaşık 2 derece) ileri adımlar, onda biri geri. Satır sonunda tek büyük dönüş ve bir satır aşağı.
            if (z.olur(0.12f)) satirX -= z.u(0.8f, 2.5f) else satirX += (2.0f + z.g() * 0.6f).coerceAtLeast(0.5f)
            if (satirX > p[H.EN]) { satirX = -p[H.EN] + z.u(0f, 1.6f); sayfaY -= 0.55f; if (sayfaY < -5f || z.olur(0.02f)) sayfaY = z.u(0f, 3f) }
            satirX = satirX.coerceAtLeast(-p[H.EN] - 1f); fx = p[H.TX] + satirX; fy = p[H.TY] + 1.5f + sayfaY + z.g() * 0.3f
        } else { fx = p[H.TX] + z.g() * p[H.SX] + kalem * 3.5f * p[H.ELBAG]; fy = p[H.TY] + z.g() * p[H.SY] }
        goz(ox)
    }
    /** Büyük bakış değişimine sıklıkla kırpma eşlik eder. */
    private fun goz(ox: Float) { if (kotlin.math.abs(fx - ox) > 18f && z.olur(0.35f)) kirp(false) }
    private fun kirp(uzun: Boolean) { if (kapaliSon > zaman) return; kapaliBas = zaman; val s = if (uzun) z.ln(1.1f, 0.6f).coerceIn(0.5f, 5f) else z.ln(0.2f, 0.3f).coerceIn(0.1f, 0.45f); kapaliSon = zaman + s; kapaliDer = z.u(0.62f, 0.95f); kirpma++ }
    /** Kritik sönümlü yay: hız sürekli, sınırlı. */
    private fun yay(x: Float, v: Float, hedef: Float, w: Float, enHiz: Float): Float = (v + (w * w * (hedef - x) - 2 * w * v) * DT).coerceIn(-enHiz, enHiz)
    private fun yumusak(x: Float, e: Float) = if (x > e) x - e else if (x < -e) x + e else 0f

    /** Akışın sıradaki satırı. */
    fun satir(): Satir {
        if (kalan <= 0) { if (plan.isEmpty()) bolum(false); gec(plan.removeFirst(), evre) }
        kalan--; satirNo++
        if (uc != null) { if (--ucKalan <= 0) { uc = null; bas = p.copyOf(); gecisTop = 8; gecisKalan = 8 } }
        else if (z.olur(1f / (5 * 60 * 11))) { val u = ucBasla(); uc = u; ucKalan = u.n; bas = p.copyOf(); gecisTop = u.gecis; gecisKalan = gecisTop }
        val simdi = uc ?: evre; val hedef = simdi.p
        if (gecisKalan > 0) { gecisKalan--; val w = 1f - gecisKalan.toFloat() / gecisTop; val s = w * w * (3 - 2 * w); for (k in 0 until H.N) p[k] = bas[k] + (hedef[k] - bas[k]) * s } else hedef.copyInto(p)
        var isaret = simdi.isaret; if (gecisDegis > 0) { gecisDegis--; isaret = isaret or Isaret.GECIS }
        // Yorgunluk: saat içinde çökme ve kapak artar.
        val yorgun = (satirNo / 18_000f).coerceAtMost(1.5f)
        // Oturuş arada değişir ve öyle kalır.
        if (z.olur(p[H.KIPIR] / 300f)) { val k = z.tam(6); durus[k] = z.g() * DURUS[k]; val j = z.tam(6); durus[j] = z.g() * DURUS[j] }
        // Elin yüzde kalması parça parçadır.
        val e1 = p[H.ELYUZ]; elde = if (e1 < 0.03f) false else if (e1 > 0.94f) true else if (elde) !z.olur((1 - e1) / 70f) else z.olur(e1 / 70f)
        ara -= 0.2f; if (ara <= 0f && z.olur(p[H.KIRP] * 1.12f / 300f)) { kirp(false); ara = 0.5f }
        if (z.olur(p[H.UZUNK] / 300f)) kirp(true)
        repeat(ADIM) {
            zaman += DT; fKalan -= DT; if (kacKalan > 0f) kacKalan -= DT; if (fKalan <= 0f) sabitle()
            // Baş: küçük bakışlara az, büyüklere çok katılır. Yaylı ve gecikmeli gelir, hızı sınırlıdır.
            val gx = fx - p[H.BYAN]; val gd = fy - p[H.TY]
            oy += -oy * DT / 2.5f + z.g() * p[H.BOYNA] * 0.18f; od += -od * DT / 2.5f + z.g() * p[H.BOYNA] * 0.14f; oe += -oe * DT / 5f + z.g() * 0.10f * p[H.BOYNA]
            hy = yay(by, hy, p[H.BYAN] + kisi.basKatki * gx + 0.55f * yumusak(gx, 14f) + oy + beden[3] * 0.3f, 5f, 140f); by += hy * DT
            hd = yay(bd, hd, p[H.BDIK] + kisi.basKatki * gd + 0.45f * yumusak(gd, 12f) + od, 5f, 110f); bd += hd * DT
            he = yay(be, he, p[H.EGIM] + durus[0] * 1.5f + oe + (by - p[H.BYAN]) * 0.06f, 3.5f, 60f); be += he * DT
            if (kotlin.math.abs(hy) > enHizliBas) enHizliBas = kotlin.math.abs(hy)
            gox += -gox * DT / 12f + z.g() * p[H.GOYNA] * 0.085f; goy += -goy * DT / 12f + z.g() * p[H.GOYNA] * 0.06f; gon += -gon * DT / 15f + z.g() * p[H.GOYNA] * 0.085f; gog += -gog * DT / 12f + z.g() * p[H.GOYNA] * 0.08f
            for (k in 0 until 6) { val t = durus[k] + when (k) { 0 -> gox + (by - p[H.BYAN]) * 0.02f; 1 -> goy; 2 -> gon; 3 -> p[H.GYON] + gog * 5f + (by - p[H.BYAN]) * 0.12f; 4 -> p[H.ONE]; else -> p[H.COK] + yorgun * 0.10f }
                bedenHiz[k] = yay(beden[k], bedenHiz[k], t, 2.2f, 60f); beden[k] += bedenHiz[k] * DT }
            elKh = yay(elK, elKh, if (elde) 1f else 0f, 4f, 5f); elK += elKh * DT; yukK += (p[H.ELYUK] - yukK) * DT * 2f
            val a = p[H.ELOYNA] * 0.63f; elx += -elx * DT / 0.22f + z.g() * a; ely += -ely * DT / 0.22f + z.g() * a * 0.8f; elx2 += -elx2 * DT / 0.5f + z.g() * a * 0.25f; ely2 += -ely2 * DT / 0.5f + z.g() * a * 0.25f
            kalem += DT * 0.28f * (0.3f + p[H.ELBAG]); if (kalem > 1f) kalem = -1f
        }
        val v = olcum(simdi, yorgun)
        // Dosyadaki incelikte: canlı akış ile depodan okunan aynı sayılardır.
        for (k in v.indices) if (!v[k].isNaN()) v[k] = yuvarla(v[k]) / 100f
        disari(v)
        return Satir(v, simdi.gercek, simdi.tur.ordinal, isaret)
    }

    // ---- Kameranın gördüğü ----

    private fun olcum(e: Evre, yorgun: Float): FloatArray {
        val v = FloatArray(20) { Float.NaN }
        titre = titre * 0.995f + z.g() * 0.03f; val gur = isik * Zar.us(titre)
        egX = egX * 0.993f + z.g() * 0.14f * gur; egY = egY * 0.993f + z.g() * 0.14f * gur
        // Yüz bulunamıyor: el örttü, baş çok döndü ya da çok eğildi, masada kimse yok. Kümeli gelir.
        val yuzRisk = 0.0006f + (if (elK > 0.6f) 0.003f else 0f) + (if (bd < -36f) 0.12f else if (bd < -30f) 0.012f else 0f) + if (kotlin.math.abs(by + aci.yan) > 50f) 0.05f else 0f
        if (kayipYuz > 0) kayipYuz-- else if (z.olur(yuzRisk * gur)) kayipYuz = z.ln(6f, 0.8f).toInt().coerceIn(1, 60)
        // Telefonu ayrı bir algılayıcı görür, arada kaçırır.
        telGor = if (p[H.TEL] < 0.05f) z.olur(0.0004f) else if (telGor) !z.olur(0.08f) else z.olur(0.08f * p[H.TEL] / (1.001f - p[H.TEL]))
        val tel = if (telGor) 1f else 0f
        if (e.tur == Tur.YOK || kayipYuz > 0) { val s = sonV; kayipSay++
            // Uygulama yüz kaçınca son değeri 0,7 saniye sürdürür.
            if (s != null && kayipSay <= 3) return s.copyOf()
            v[18] = tel; v[19] = 1f; return v }
        kayipSay = 0
        // Göz ölçülemiyor: gözlük parladı, başka yöne dönük ya da eğik yüz. Başın o anki duruşuna bağlıdır, bu yüzden kümelidir.
        val yanAci = by + aci.yan; val u0 = bd + 12f - aci.parlama; val parlak = parla / (1f + u0 * u0 / 16f); val donuk = yanAci > 48f || yanAci < -48f
        val gozRisk = 0.0012f * gur + 0.02f * parlak + (if (bd < -27f) 0.05f else 0f) + (if (yanAci > 38f || yanAci < -38f) 0.25f else 0f)
        kayipGoz = donuk || if (kayipGoz) !z.olur((0.14f - 0.05f * parlak).coerceAtLeast(0.04f)) else z.olur(gozRisk)
        val ornek = zaman - 0.02f - z.u() * 0.03f; val kapali = ornek > kapaliBas + 0.03f && ornek < kapaliSon - 0.04f
        val yb = by * aci.bKazanc + bd * aci.yatik; val db = bd * aci.bKazanc - by * aci.yatik * 0.6f
        if (!kayipGoz) {
            if (!kapali) { v[0] = (fx * aci.gKazanc + (fy + 7f) * aci.yatik + gx0 + egX + z.g() * 0.85f * gur) / 10f; v[1] = ((fy + 7f) * aci.gKazanc - 7f - fx * aci.yatik * 0.6f + gy0 + egY + z.g() * 0.95f * gur) / 10f }
            v[8] = ((if (kapali) kapaliDer else 0.10f + 0.011f * (-fy).coerceAtLeast(0f) + 0.32f * p[H.KAPAK] + 0.04f * yorgun) + z.g() * 0.022f * gur).coerceAtLeast(0f) / 0.4f
        }
        // Göz yoksa baş yönü vücut noktalarından gelir, daha gürültülüdür.
        val bg = if (kayipGoz) 1.5f else 0.45f; v[2] = (yb + bx0 + aci.yan * 0.15f + z.g() * bg * gur) / 15f; v[3] = (db + 10f + by0 + aci.dik * 0.4f + z.g() * bg * gur) / 15f
        // Yüzün yeri: gövdenin yana kayması ve başın dönüşü birlikte taşır. Yakınlık, kaymanın karedeki boyunu da büyütür.
        val yakin = aci.yakin + yk0 + 0.16f * (beden[4] + beden[2] * 0.5f) + 0.05f * beden[5]; val boyut = 0.085f * Zar.us(yakin) * (1 + z.g() * 0.006f * gur)
        v[4] = (0.5f + aci.yerX + yx0 + 0.03f * beden[0] + 0.0022f * by + z.g() * 0.0016f * gur) / boyut / 1.5f; v[5] = (0.45f + aci.yerY + yy0 + 0.02f * beden[1] + 0.05f * beden[5] + 0.03f * beden[4] - 0.0016f * bd + z.g() * 0.0016f * gur) / boyut / 1.5f
        v[6] = Zar.log(boyut) / 0.25f; v[7] = (beden[3] + aci.govde + gv0 + z.g() * 1.6f * gur) / 25f
        kayipVucut = if (kayipVucut) !z.olur(0.06f) else z.olur(aci.vucutKayip * 0.08f + if (beden[4] > 0.65f) 0.004f else 0f)
        if (!kayipVucut) {
            v[9] = 1.25f + aci.boyun - 0.26f * beden[5] - 0.10f * beden[4] + 0.0045f * (bd + 12f) + z.g() * 0.018f * gur; v[10] = 0.42f + aci.one + 0.34f * beden[4] + 0.18f * beden[5] - 0.007f * (bd + 12f) + z.g() * 0.022f * gur
            v[11] = (be + z.g() * 0.9f * gur) / 33f
            var en = Float.NaN
            for (k in 0 until 2) { val yaz = (k == 0) != kisi.solak; val yk = if (k == yuzEli) elK.coerceIn(0f, 1.05f) else 0f; val s = if (k == 0) 1f else -1f
                val ox = s * 0.36f + el0 + if (yaz) elx + kalem * 0.10f * p[H.ELBAG] else elx2; val oyy = 0.92f - 0.45f * yukK * (if (yaz) 1f else 0.5f) + (if (yaz) ely else ely2) - 0.1f * beden[4]
                val x = ox + (s * 0.13f - ox) * yk; val y = oyy + (-0.12f - oyy) * yk; val d = 0.42f * (1 - yk) + 0.12f
                // Kadraj dışındaki bilek görünmez. Sınırda gidip gelir ama kümeli.
                val disari = y > aci.bilekSinir; kayipBilek[k] = if (kayipBilek[k]) !z.olur(if (disari) 0.02f else 0.35f) else z.olur(if (disari) 0.4f else 0.006f)
                if (kayipBilek[k]) continue
                v[13 + k * 2] = (x + z.g() * 0.013f * gur) / 1.5f; v[14 + k * 2] = (y + z.g() * 0.013f * gur) / 1.5f
                val u = Zar.kok(x * x + (y + 0.32f) * (y + 0.32f) + d * d) + z.g() * 0.015f * gur; if (en.isNaN() || u < en) en = u }
            if (!en.isNaN()) v[12] = en.coerceIn(0.3f, 1.29f) / 0.35f / 3f
        }
        v[18] = tel; v[19] = 0f
        sonV = v
        return v
    }

    companion object {
        private const val DT = 0.04f; private const val ADIM = 5
        private val DURUS = floatArrayOf(0.6f, 0.4f, 0.5f, 3f, 0.10f, 0.12f)
        private val KISA = setOf(Tur.DUSUNME, Tur.KALEM, Tur.UZAK, Tur.YAVAS)
        /** Çalışma yerinin haritası: bakışın ya da başın yönü işin dışında mı. Uygulamada kişinin kendi haritasıdır, burada basit bir kutu. */
        fun yuvarla(x: Float): Int = StrictMath.floor((x * 100f + 0.5f).toDouble()).toInt().coerceIn(-3_000, 3_000)
        /** "Çalışma yerinin dışı" ölçüsü, uygulamanın kuralıyla (cekirdek/Akis.kt, disHesapla). */
        fun disari(v: FloatArray) { v[17] = when { v[0].isNaN() && !v[8].isNaN() -> Float.NaN; !v[0].isNaN() -> if (harita(true, v[0] * 10f, v[1] * 10f)) 1f else 0f; !v[2].isNaN() -> if (harita(false, v[2] * 15f * 0.7f, v[3] * 15f * 0.9f)) 1f else 0f; else -> Float.NaN } }
        val harita = { goz: Boolean, x: Float, y: Float -> if (goz) x < -13f || x > 13f || y < -16f || y > 5f else x < -11f || x > 11f || y < -14f || y > 8f }
    }
}

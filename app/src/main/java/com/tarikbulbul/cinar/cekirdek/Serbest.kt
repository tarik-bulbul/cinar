package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Serbest eğitim: bir etiketleme kipidir. Amacı model eğitmek değil, çeşitli davranışlardan bol ve doğru etiketli veri toplamaktır.
 *
 * Etiketin üç kaynağı vardır. Yönerge ([Yonerge]): kullanıcı kısa süre söyleneni yapar, o süre kendiliğinden etiketlenir. Kullanıcının
 * sözü: her zaman üstündür. Karşılaştırma: yönergesiz sürelerde yöntemlerin ortak yargısı; eğitime girmez, yalnız neyin sorulacağını seçer.
 *
 * Oturumun anları kendi aralarında gruplanır. Yönergesine değil öteki sınıfa benzeyen ya da kendi grubundan çok ayrılan bölüm sorulur.
 *
 * Motor canlı karar verirken yalnız geçmişi bilir. Burada karar beklemez: her satır (saniyenin beşte biri) hem öncesindeki hem
 * sonrasındaki satırlarla birlikte değerlendirilir (ileri-geri yumuşatma). Odakta olduğu bilinen bir andan 0,2 saniye önce ve sonra
 * da büyük olasılıkla odaktır; uzaklaştıkça bu bilgi motorun kendi geçiş hızıyla söner.
 *
 * Yöntemler ayrı ayrı etiketler, etiketler karşılaştırılır: hepsi aynı şeyi söylüyorsa an kendiliğinden etiketlenir, ayrılıyorlarsa ya da
 * kararsızlarsa kullanıcıya sorulur. Kullanıcının etiketlediği fotoğraflar ve yanıtları bu zincirde sabit noktadır.
 *
 * Görüntü içermez. Android'e bağlı değildir.
 */
class Serbest(val basi: Long) {
    /** Etiketi veren yöntemler. Sıraları kayıtta durmaz. */
    object Yontem { const val ESKI = 0; const val HAREKET = 1; const val DERIN = 2; const val SEYIR = 3; const val FOTO = 4; /** Bu oturumda etiketi bilinen anlara benzerlik. */ const val GRUP = 5; const val ADET = 6 }

    enum class Durum { ODAK, DAGILMA, BELIRSIZ }

    val akis = Akis()
    /** Satırın saati. */
    private var zaman = LongArray(4096)
    /** Satır başına: motorun birleşik yargısı ve tek tek yöntemler (dağılma lehine log-olasılık). Bilinmeyen NaN. */
    private var ortak = FloatArray(4096)
    private val tek = Array(Yontem.ADET) { FloatArray(4096) }
    /** Kullanıcının yanıtları: [b, s) satırları, dağılma mı. */
    private class Capa(val b: Int, val s: Int, val dagilma: Boolean)
    private val capalar = ArrayList<Capa>()
    /** Bitmiş yönerge bölümleri, zaman sırasıyla. */
    val bloklar = ArrayList<YonergeBlok>()
    /** Aykırılık sınırları. Yalnız ölçüm aracı değiştirir. */
    internal var ayrilik = AYRILIK; internal var uzaklik = UZAKLIK
    private var haric = 0L

    /** Motorun saniyelik yargıları, DikkatMotoru.yargi sırasıyla. Yönerge sırasındakiler gösteridir, burada durmaz. */
    private class Yargi(val t: Long, val v: FloatArray, val ortam: Int)
    private val yargilar = ArrayList<Yargi>()
    /** Bir anın kendi zamanındaki yargısı ve ortamı. */
    class AnYargisi(val v: FloatArray, val ortam: Int)
    fun yargi(t: Long, v: FloatArray, ortam: Int) { if (t >= haric && n < EN_COK) yargilar.add(Yargi(t, v, ortam)) }
    /**
     * [b, b + PENCERE) anına verilen yanıtın kapsadığı bir dakikada yöntemlerin ne dediği. An çok sonra yanıtlansa da yargı o zamankidir:
     * arada eğitilen modelin yargısı karışmaz. O dakikada yargı azsa null.
     */
    fun yargi(b: Int): AnYargisi? { val (x, s) = yanitAraligi(b); if (s <= x || s > n) return null
        val l = yargilar.filter { it.t in zaman[x]..zaman[s - 1] }; return Kurul.ortala(l.map { it.v })?.let { AnYargisi(it, l.last().ortam) } }
    /** Ağların bu oturumdaki görüşleri. Kilit altında kopyalanır, etiketçiler arkada okur. */
    fun agGorusu() = AgGorusu().also { g -> for (y in yargilar) g.ekle(y.t, y.v) }
    /** Ortam birleşti, numarası değişti. */
    fun ortamDegistir(eski: Int, yeni: Int) { for (i in yargilar.indices) yargilar[i].let { if (it.ortam == eski) yargilar[i] = Yargi(it.t, it.v, yeni) } }
    /** Modeller baştan kuruluyor: eskilerin yargısı yenilerin isabeti sayılmasın. */
    fun yargiSil() { yargilar.clear() }

    /** Son hesap. p: dağılma olasılığı. */
    var p = FloatArray(0); private set
    private var pTek = Array(Yontem.ADET) { FloatArray(0) }

    val n: Int get() = akis.n
    val sureMs: Long get() = akis.n * Akis.ADIM
    fun z(i: Int) = zaman[i]
    /** Bu saatteki satır, yoksa -1. */
    fun satir(z: Long): Int { if (n == 0 || z < zaman[0]) return -1; val i = java.util.Arrays.binarySearch(zaman, 0, n, z).let { if (it < 0) -it - 2 else it }; return if (z - zaman[i] > 2_000) -1 else i }

    /** Soru ekrandayken yapılanlar davranış değildir: sorudan önceki üç saniye ve kapandıktan sonraki beş saniye alınmaz. */
    fun soruAcildi() { if (haric == Long.MAX_VALUE) return; haric = Long.MAX_VALUE; val k = min(ONCE, n - max(capalar.maxOfOrNull { it.s } ?: 0, geriSinir)); if (k > 0) akis.geriAl(k); geriSinir = n; ara = true
        if (n > 0) while (yargilar.isNotEmpty() && yargilar[yargilar.size - 1].t > zaman[n - 1]) yargilar.removeAt(yargilar.size - 1)
        for (q in bloklar) if (q.s > n) q.s = n
        olcu.keys.removeAll { it + Akis.PENCERE > n } }
    /** Arka arkaya gelen sorular aynı satırları yeniden silmesin. */
    private var geriSinir = 0
    fun soruKapandi(t: Long) { haric = t + SONRA }
    /** Kesintisiz son pencerenin ilk satırı. Yeni açılmış akışta, kopukluğun hemen ardında ve yönerge bölümüne değiyorsa -1. */
    fun sonPencere(): Int { val b = n - Akis.PENCERE; return if (b < 0 || bloklar.any { it.s > b } || (b + 1 until n).any { akis.kopuk[it] }) -1 else b }
    /** Yönergesiz sürenin örtüşmeyen pencereleri: gösteriye ve kullanıcının yanıtladığı ana değmez. Yalnız etiketsiz öğrenme içindir. */
    fun etiketsiz(): List<Int> = akis.baslar(Akis.PENCERE).filter { b -> bloklar.none { it.b - KENAR < b + Akis.PENCERE && it.s + KENAR > b } && capalar.none { it.b < b + Akis.PENCERE && it.s > b } }
    /** Gösteriye geçiş ve ondan çıkış, satır: beş saniye. */
    private val KENAR = 25
    private var ara = true
    fun kes() { ara = true }

    /** Motorun her satırı. l: birleşik yargı. fotoL: kullanıcının etiketlediği fotoğraflara benzerlikten çıkan kanıt, benzemiyorsa NaN. */
    fun satir(t: Long, v: FloatArray, kopuk: Boolean, l: Float, eski: Float, hareket: Float, derin: Float, seyir: Float, fotoL: Float) {
        if (t < haric || n >= EN_COK) { ara = true; return }
        val i = n
        if (i >= zaman.size) { zaman = zaman.copyOf(i * 2); ortak = ortak.copyOf(i * 2); for (k in tek.indices) tek[k] = tek[k].copyOf(i * 2) }
        zaman[i] = t; ortak[i] = l; tek[Yontem.ESKI][i] = eski; tek[Yontem.HAREKET][i] = hareket; tek[Yontem.DERIN][i] = derin; tek[Yontem.SEYIR][i] = seyir; tek[Yontem.FOTO][i] = fotoL
        akis.ekle(v, kopuk || ara || i > 0 && t - zaman[i - 1] > 3_000); ara = false
    }

    private val kismenler = HashSet<Int>()
    /** Kullanıcı da kararsız: an ne odak ne dağılma örneğidir, yeniden sorulmaz. */
    fun kismen(b: Int) { kismenler.add(b) }
    /** Kullanıcının sözü. Yanıt, sorulan pencereye aittir. */
    fun yanit(b: Int, s: Int, dagilma: Boolean) { capalar.removeAll { it.b < s && it.s > b }; capalar.add(Capa(b.coerceIn(0, n), s.coerceIn(0, n), dagilma)); hesapla() }

    /**
     * Bütün satırları önceki ve sonraki satırlarla birlikte yeniden değerlendirir. Doğrusal zamanlıdır: iki saatlik kayıt bile birkaç
     * milisaniyedir. Ardışık satırların kanıtı birbirinin tekrarıdır, bu yüzden ağırlığı motordaki gibi küçüktür.
     */
    fun hesapla(grupla: Boolean = true) {
        if (grupla) grupla()
        val m = n; val e = FloatArray(m); val (oa, ob) = ayar(ortak)
        val (ga, gb) = ayar(tek[Yontem.GRUP])
        for (i in 0 until m) e[i] = (if (ortak[i].isNaN()) 0f else (oa * ortak[i] + ob) * AGIRLIK) + tek[Yontem.GRUP][i].let { if (it.isNaN()) 0f else (ga * it + gb) * AGIRLIK_GRUP } + tek[Yontem.FOTO][i].let { if (it.isNaN()) 0f else it * AGIRLIK_FOTO }
        for (q in bloklar) { val y = q.etiket ?: continue; for (i in q.b until min(q.s, m)) e[i] = if (y) SABIT_YONERGE else -SABIT_YONERGE }
        for (c in capalar) for (i in c.b until min(c.s, m)) e[i] = if (c.dagilma) SABIT else -SABIT
        p = yumusat(e, m)
        for (k in 0 until Yontem.ADET) { val a = if (k == Yontem.FOTO) AGIRLIK_FOTO else if (k == Yontem.GRUP) AGIRLIK_GRUP else AGIRLIK; val (ka, kb) = if (k == Yontem.FOTO) 1f to 0f else ayar(tek[k]); for (i in 0 until m) e[i] = tek[k][i].let { if (it.isNaN()) 0f else (ka * it + kb) * a }; pTek[k] = yumusat(e, m) }
    }

    /**
     * Kullanıcının bu oturumdaki yanıtlarından, bir yöntemin eğimi ve kayması. Yeni bir günde model hep aynı yöne kayabilir; yanıtlar bunu
     * gösterince bütün oturum yeniden değerlendirilir. Az yanıtta eğim bire, kayma sıfıra yakın kalır. Yanıtla ters düşen yöntemin sözü söner.
     */
    private fun ayar(l: FloatArray): Pair<Float, Float> {
        val x = ArrayList<Float>(); val y = ArrayList<Float>()
        fun ekle(b: Int, s: Int, hedef: Float) { var t = 0f; var m = 0; for (i in b until min(s, n)) if (!l[i].isNaN()) { t += l[i]; m++ }; if (m >= 20) { x.add(t / m); y.add(hedef) } }
        for (c in capalar) ekle(c.b, c.s, if (c.dagilma) 0.95f else 0.05f)
        // Yönergeler de bu günün ayarıdır: modelin o gün nereye kaydığını iki sınıftan da gösterirler.
        for (q in bloklar) q.etiket?.let { ekle(q.b, q.s, if (it) 0.88f else 0.12f) }
        if (x.isEmpty()) return 1f to 0f
        var a = 1f; var b = 0f
        repeat(60) { var ga = (a - 1f) / EGIM2; var gb = b / KAYMA2; var haa = 1f / EGIM2; var hbb = 1f / KAYMA2; var hab = 0f
            for (i in x.indices) { val q = OdakModeli.sigmoid(a * x[i] + b); val h = (q * (1 - q)).coerceAtLeast(0.02f); ga += (q - y[i]) * x[i]; gb += q - y[i]; haa += h * x[i] * x[i]; hbb += h; hab += h * x[i] }
            val det = haa * hbb - hab * hab; a = (a - 0.7f * (hbb * ga - hab * gb) / det).coerceIn(0f, 2f); b = (b - 0.7f * (haa * gb - hab * ga) / det).coerceIn(-4f, 4f) }
        return a to b
    }

    /** İki durumlu zincirde ileri-geri geçiş. e: satırın dağılma lehine log-olabilirlik oranı. Dönüş: satır başına dağılma olasılığı. */
    private fun yumusat(e: FloatArray, m: Int): FloatArray {
        val o = FloatArray(m); if (m == 0) return o
        // İleri: önceki satırlardan gelen bilgi. Kopukluktan sonra bilgi, geçen süre kadar söner.
        var q = DALMA / (DALMA + DONUS)
        val il = FloatArray(m)
        for (i in 0 until m) { val dt = if (i == 0) 0f else aralik(i); val s = exp(-(DALMA + DONUS) * dt); q = DURAGAN + (q - DURAGAN) * s
            q = OdakModeli.sigmoid(OdakModeli.logit(q) + e[i]); il[i] = q }
        // Geri: sonraki satırlardan gelen bilgi, log oranı olarak.
        var b = 0f
        for (i in m - 1 downTo 0) {
            o[i] = OdakModeli.sigmoid((OdakModeli.logit(il[i]) + b).coerceIn(-12f, 12f))
            if (i == 0) break
            val dt = aralik(i); val s = exp(-(DALMA + DONUS) * dt); val r = exp((b + e[i]).coerceIn(-14f, 14f))
            // Önceki satır dağılmaysa ve odaksa, bundan sonrasının olabilirliği.
            val dd = DURAGAN + (1 - DURAGAN) * s; val od = DURAGAN * (1 - s)
            b = ln((dd * r + 1 - dd) / (od * r + 1 - od))
        }
        return o
    }
    private fun aralik(i: Int) = ((zaman[i] - zaman[i - 1]) / 1000f).coerceIn(0.01f, 600f)

    /** Bir pencerenin karşılaştırılmış etiketi. uyum: yöntemlerin ne kadar aynı şeyi söylediği, 0-1. foto: fotoğraflar ters mi (−1), aynı mı (1), yok mu (0). */
    class Etiketli(val b: Int, val durum: Durum, val p: Float, val uyum: Float, val foto: Int, val capali: Boolean) { val s: Int get() = b + Akis.PENCERE }

    /** [b, b + PENCERE) satırlarının etiketi. Kullanıcı söylediyse söz onundur. */
    fun etiket(b: Int): Etiketli {
        val s = b + Akis.PENCERE; var t = 0f; for (i in b until s) t += p[i]; t /= Akis.PENCERE
        capalar.lastOrNull { min(it.s, s) - max(it.b, b) > Akis.PENCERE / 2 }?.let { return Etiketli(b, if (it.dagilma) Durum.DAGILMA else Durum.ODAK, if (it.dagilma) 1f else 0f, 1f, 0, true) }
        if (kismenler.any { abs(it - b) < Akis.PENCERE / 2 }) return Etiketli(b, Durum.BELIRSIZ, t, 1f, 0, true)
        // Yönerge bölümü: etiketi kesinse odur, değilse bölüm bütün olarak sorulur.
        bloklar.firstOrNull { min(it.s, s) - max(it.b, b) > Akis.PENCERE / 2 }?.let { q -> val y = q.etiket; return Etiketli(b, if (y == null) Durum.BELIRSIZ else if (y) Durum.DAGILMA else Durum.ODAK, t, 1f, 0, y != null || q.soz != Etiket.YOK) }
        // Her yöntemin kendi başına vereceği etiket. Kararsız yöntem oy kullanmaz.
        var ayni = 0f; var ters = 0f; var foto = 0
        for (k in 0 until Yontem.ADET) {
            var a = 0f; var m = 0; for (i in b until s) if (!tek[k][i].isNaN()) { a += pTek[k][i]; m++ }
            if (m < if (k == Yontem.FOTO) FOTO_SATIR else Akis.PENCERE / 3) continue
            a /= m; val guc = (abs(a - 0.5f) * 2 - 0.2f).coerceAtLeast(0f); val yan = (a > 0.5f) == (t > 0.5f)
            if (k == Yontem.FOTO && guc > 0f) foto = if (yan) 1 else -1
            if (yan) ayni += guc else ters += guc
        }
        val uyum = if (ayni + ters < 0.05f) 0f else ayni / (ayni + ters)
        val emin = t > EMIN || t < 1 - EMIN
        val d = if (emin && uyum >= UYUM && foto >= 0) (if (t > 0.5f) Durum.DAGILMA else Durum.ODAK) else Durum.BELIRSIZ
        return Etiketli(b, d, t, uyum, foto, false)
    }

    /** Bütün pencereler, yarı yarıya örtüşen. Son pencere, sonrası daha görülmediyse alınmaz. */
    fun etiketler(bekle: Int = GECIKME): List<Etiketli> = if (p.size < n) emptyList() else akis.baslar(Akis.PENCERE / 2, 0, n - bekle).map { etiket(it) }

    /** Yanıtın eğitime giden satırları: sorulan an ve hemen öncesi, bir dakika. Kopukluğun öncesi başka bir andır, yönerge bölümü gösteridir: alınmaz. */
    fun yanitAraligi(b: Int): Pair<Int, Int> { val sinir = max(b - ONCESI, bloklar.maxOfOrNull { if (it.s in 1..b) it.s else 0 } ?: 0); var x = b; while (x > 0 && x > sinir && !akis.kopuk[x]) x--; return x to b + Akis.PENCERE }

    /**
     * Sorulacak anlar, en öğreticisi başta. Yöntemlerin ayrıldığı, fotoğrafla çelişen ve kararsız kalınan anlar öne geçer. Birbirine
     * yakın ya da benzer iki an sorulmaz: ikinci yanıt yeni bir şey öğretmez.
     */
    fun sorulacaklar(haricte: List<Int>, adet: Int, uygun: (Int) -> Boolean = { true }): List<Int> {
        val l = etiketler().filter { it.durum == Durum.BELIRSIZ && !it.capali && uygun(it.b) && haricte.none { h -> abs(h - it.b) < ARA } }.sortedByDescending { deger(it) }
        val sec = ArrayList<Int>(); val iz = ArrayList<FloatArray>(); val eski = haricte.filter { it >= 0 && it + Akis.PENCERE <= n }.takeLast(12).map { ozet(it) }
        for (e in l) {
            if (sec.size >= adet) break
            if (sec.any { abs(it - e.b) < ARA }) continue
            val o = ozet(e.b); if ((iz + eski).any { Ani.uzaklik2(it, o) < BENZER2 }) continue
            sec.add(e.b); iz.add(o)
        }
        return sec
    }

    // ---- Oturum içi gruplama ----

    /** Pencere başına davranış ölçüleri. Pencere değişmediği için bir kez hesaplanır. */
    private val olcu = HashMap<Int, FloatArray>()
    private var doldur: FloatArray? = null
    private fun pencereleri(b: Int, s: Int, adim: Int): List<Int> = if (b < 0) emptyList() else akis.baslar(adim, b, min(s, n))

    /**
     * Etiketi bilinen bölümler birbirine bakar. Bir bölüm öteki sınıfa kendi sınıfından yakınsa ya da kendi sınıfının bütün bölümlerinden
     * çok uzaksa aykırıdır: yönerge görülmemiş, geç görülmüş ya da başka türlü uygulanmış olabilir. Bölüm kendisiyle ve kendi
     * komşu pencereleriyle karşılaştırılmaz. Sonra yönergesiz pencereler, aykırılar dışında kalanlara benzerlikleriyle yargılanır.
     */
    private fun grupla() {
        class P(val b: Int, val blok: Int, val dagilma: Boolean?)
        val l = ArrayList<P>()
        for ((i, q) in bloklar.withIndex()) if (q.aday != null) for (b in pencereleri(q.b, q.s, 20)) l.add(P(b, i, q.aday))
        for ((i, c) in capalar.withIndex()) if (c.s - c.b >= Akis.PENCERE) l.add(P(c.b, 10_000 + i, c.dagilma))
        val bilinen = l.size
        for (b in akis.baslar(SERBEST_ADIM, 0, n - ONCE)) if (bloklar.none { it.b < b + Akis.PENCERE && it.s > b }) l.add(P(b, -1, null))
        tek[Yontem.GRUP].fill(Float.NaN, 0, n)
        for (q in bloklar) q.aykiri = false
        val say = l.subList(0, bilinen).groupBy { it.dagilma }.mapValues { (_, v) -> v.map { it.blok }.distinct().size }
        if (min(say[true] ?: 0, say[false] ?: 0) < EN_AZ_BLOK) return
        val dol = doldur ?: Hareket.ortancalar(l.map { akis.pencere(it.b) }).also { doldur = it }
        val z = Gruplar.olcekli(l.map { p -> olcu.getOrPut(p.b) { Hareket.anlam(akis.pencere(p.b), dol) } })
        /** i penceresinin, bir sınıfın en yakın bölümlerine ortalama uzaklığı. Her bölüm bir kez sayılır. */
        fun uzak(i: Int, dagilma: Boolean): Float {
            val en = HashMap<Int, Float>(); for (j in 0 until bilinen) { val p = l[j]; if (p.dagilma != dagilma || p.blok == l[i].blok || p.blok < 10_000 && bloklar[p.blok].aykiri) continue
                val u = Gruplar.uzaklik(z[i], z[j]); val e = en[p.blok]; if (e == null || u < e) en[p.blok] = u }
            return if (en.isEmpty()) Float.NaN else en.values.sorted().take(YAKIN).average().toFloat()
        }
        val ay = HashMap<Int, Pair<Float, Float>>()
        for ((i, v) in (0 until bilinen).filter { l[it].blok < 10_000 }.groupBy { l[it].blok }) {
            val d = bloklar[i].aday!!; val o = v.map { uzak(it, d) to uzak(it, !d) }.filter { !it.first.isNaN() && !it.second.isNaN() }
            if (o.isNotEmpty()) ay[i] = o.map { it.first }.average().toFloat() to o.map { ln(it.first.coerceAtLeast(1e-3f) / it.second.coerceAtLeast(1e-3f)) }.average().toFloat()
        }
        for (d in listOf(false, true)) {
            val u = ay.filterKeys { bloklar[it].aday == d }; if (u.size < EN_AZ_BLOK) continue
            val orta = u.values.map { it.first }.sorted()[u.size / 2]
            for ((i, v) in u) bloklar[i].let { q -> q.ayrilik = v.second; q.uzaklik = v.first / orta }
        }
        for ((i, _) in ay) bloklar[i].let { q -> q.aykiri = q.soz == Etiket.YOK && (q.gordu == YonergeBlok.Gordu.SORULMADI || q.gordu == YonergeBlok.Gordu.YANITSIZ) && (q.ayrilik > ayrilik || q.uzaklik > uzaklik) }
        for (i in bilinen until l.size) { val o = uzak(i, false); val d = uzak(i, true); if (o.isNaN() || d.isNaN()) continue
            val v = (GRUP_EGIM * ln(o.coerceAtLeast(1e-3f) / d.coerceAtLeast(1e-3f))).coerceIn(-3f, 3f); val b = l[i].b + (Akis.PENCERE - SERBEST_ADIM) / 2
            for (k in b until min(n, b + SERBEST_ADIM)) tek[Yontem.GRUP][k] = v }
        for ((i, c) in capalar.withIndex()) { val k = l.indexOfFirst { it.blok == 10_000 + i }; if (k < 0) continue; val o = uzak(k, false); val d = uzak(k, true); if (o.isNaN() || d.isNaN()) continue
            tek[Yontem.GRUP].fill((GRUP_EGIM * ln(o.coerceAtLeast(1e-3f) / d.coerceAtLeast(1e-3f))).coerceIn(-3f, 3f), c.b, min(n, c.s)) }
    }

    /**
     * Program bu oturumda iki sınıfı ayırabiliyor mu: her sınıftan en az üç kesin bölüm var ve bölümlerin en az beşte dördü, kendisi
     * dışarıda bırakılınca doğru sınıfa benziyor.
     */
    fun taniyor(): Boolean = listOf(false, true).all { d -> val l = bloklar.filter { it.etiket == d }; l.size >= EN_AZ_BLOK && l.count { it.ayrilik < 0f } >= l.size * 0.8f }

    /**
     * Eğitime giden veri: etiketi kesinleşmiş yönerge bölümleri, arka arkaya. Kullanıcının kendi söylediği bölüm ayrıca işaretlidir.
     * Program tahmini içermez. Davranış adı (okuma, yazma) yazılmaz: yönergenin adı yapılanı tam anlatmayabilir, adlı veri ölçümde daha zayıftı.
     */
    fun veri(): Akis {
        val a = Akis()
        for (q in bloklar) { val d = q.etiket ?: continue; if (q.s - q.b < Akis.PENCERE) continue
            val o = a.n; for (i in q.b until min(q.s, n)) a.ekle(akis.pencere(i, 1), i == q.b || akis.kopuk[i])
            // Dağılma bölümü tek aralıktır: 24 saniyelik pencere tek yönergeden uzundur, aralıklar bölünürse pencere hiçbirine oturmaz.
            if (d) a.araliklar.add(Akis.Aralik(o, a.n, true, Ad.ADIM, false))
            if (q.soz != Etiket.YOK) a.araliklar.add(Akis.Aralik(o, a.n, d, if (d) Ad.DAGILMA else Ad.ADSIZ, true)) }
        return a
    }

    /** Kullanıcının yönergesiz anlar için verdiği yanıtlar, bir dakikalık bölümler hâlinde. Hepsi kullanıcının kendi sözüdür. */
    fun yanitVerisi(): Akis {
        val a = Akis()
        for (c in capalar) { if (c.s - c.b < Akis.PENCERE) continue
            val (x, s) = yanitAraligi(c.b); val o = a.n; for (i in x until s) a.ekle(akis.pencere(i, 1), i == x)
            a.araliklar.add(Akis.Aralik(o, a.n, c.dagilma, if (c.dagilma) Ad.DAGILMA else Ad.ADSIZ, true)) }
        return a
    }

    private fun ozet(b: Int) = Ani(0, 0, 0, Etiket.YOK, 0, false, Ani.sikistir(akis.pencere(b))).ozet
    private fun deger(e: Etiketli): Float = (1 - e.uyum) + (1 - abs(e.p - 0.5f) * 2) + if (e.foto < 0) 0.5f else 0f

    class Ozet(val odakSn: Int, val dagilmaSn: Int, val belirsizSn: Int)
    fun ozet(): Ozet { val s = IntArray(3); val a = BooleanArray(n); for (e in etiketler()) { var k = 0; for (i in e.b until e.s) if (!a[i]) { a[i] = true; k++ }; s[e.durum.ordinal] += k }
        return Ozet(s[0] / 5, s[1] / 5, s[2] / 5) }

    companion object {
        /** Motorun saniyelik geçiş hızları, onunla aynı. */
        private const val DALMA = 1f / 480f; private const val DONUS = 1f / 45f
        private const val DURAGAN = DALMA / (DALMA + DONUS)
        /** Bir satırın ağırlığı: motorun saniyelik ağırlığının beşte biri. */
        private const val AGIRLIK = 0.14f / 5; private const val AGIRLIK_FOTO = 0.6f / 5
        private const val AGIRLIK_GRUP = 0.14f / 5; private const val SABIT_YONERGE = 1f
        /** Gruplama: bir sınıfta en az bölüm, bakılan en yakın bölüm sayısı, yönergesiz pencerelerin arası. */
        private const val EN_AZ_BLOK = 3; private const val YAKIN = 3; private const val SERBEST_ADIM = 60; private const val GRUP_EGIM = 4f
        private const val AYRILIK = 0f; private const val UZAKLIK = 1.6f
        private const val SABIT = 3f
        /** Yöntem ayarının beklenen oynaması, karesi. */
        private const val EGIM2 = 0.5f; private const val KAYMA2 = 2.25f
        const val EMIN = 0.88f; const val UYUM = 0.75f
        private const val ONCESI = 180
        /** Fotoğrafın söz hakkı için pencerede en az bu kadar benzeyen satır: iki saniye. */
        private const val FOTO_SATIR = 10
        /** Sonrası bir dakika görülmeden etiket verilmez. */
        const val GECIKME = 300
        /** Sorulan iki an arası en az, satır: bir dakika. */
        private const val ARA = 300; private const val BENZER2 = 0.35f
        private const val ONCE = 15; internal const val SONRA = 5_000L
        /** Üç saat. */
        const val EN_COK = 54_000

        /**
         * Etiketli fotoğraflardan bu kareye kanıt. En yakın odak ve dağılma fotoğraflarının uzaklıkları karşılaştırılır; ikisi de uzaksa NaN.
         * Çalışma yerine bakan odak fotoğrafı zayıf sayılır: çalışır gibi dalma da öyle görünür.
         */
        fun fotoKaniti(fotolar: List<Pair<FloatArray, Boolean>>, z: FloatArray): Float {
            var o = Float.MAX_VALUE; var d = Float.MAX_VALUE
            for ((f, dagilma) in fotolar) { val u = Kare.uzaklik2(f, z); if (dagilma) { if (u < d) d = u } else if (u < o) o = u }
            return kanit(o, d)
        }
        /** Çok fotoğrafta da sabit sürelidir: yalnız temsilcilere bakılır. */
        fun fotoKaniti(f: FotoKumesi, z: FloatArray): Float = kanit(f.enYakin2(z, false, 12f), f.enYakin2(z, true, 12f))

        private fun kanit(o: Float, d: Float): Float {
            if (min(o, d) > Ileri.GRUP2) return Float.NaN
            val f = ((min(o, 12f) - min(d, 12f)) / 2f).coerceIn(-2f, 2f)
            return if (f < 0) f * 0.5f else f
        }
    }
}

/** Soruyu seçen. Verilmezse serbest eğitim kendi karşılaştırmasıyla seçer. */
interface SoruSecici {
    /** En çok bilgi getirecek anlar. haric: sorulmuş pencereler. uygun: anın görüntüsü duruyor mu. */
    fun sorulacak(adet: Int, haric: List<Int> = emptyList(), uygun: (Int) -> Boolean = { true }): List<Int>
    /** Programın emin olduğu, rastgele bir an. */
    fun denetimSec(haric: List<Int> = emptyList(), uygun: (Int) -> Boolean = { true }): Int?
}

/**
 * Serbest eğitimin soru düzeni. Kararsız kalan her an sorulur, soru düşmez: kullanıcı uygunsa birkaç dakikada bir, değilse birikir.
 * Kullanıcı herhangi bir soruyu yanıtladığında birikenler arka arkaya gelir; kapatınca kalanlar yine bekler. Birbirine benzeyen kararsız
 * anlardan biri sorulur, yanıtı ötekileri de gruplamadan geçirir; hâlâ kararsız kalan yeniden sıraya girer.
 *
 * Görüntüler yalnız burada, bellekte durur.
 */
class SerbestSorular(val s: Serbest, private val secici: SoruSecici? = null) {
    /** blok: yönerge bölümüne ait soru. Yanıt bölümün tamamınadır. */
    class Soru(val b: Int, val z: Long, val resimler: List<ByteArray>, val blok: YonergeBlok? = null, /** Programın emin olduğu bir an: kendi etiketini kullanıcıya denetletir. */ val denetim: Boolean = false,
        /** Etiketçilerin seçtiği an. Karşılaştırma ondan emin olsa da sorulur. */ internal val secilen: Boolean = false, /** Hiçbir gruba oturmayan, yineleyen anların temsilcisi. */ val uc: UcHavuzu.Uc? = null)

    var acik: Soru? = null; private set
    var bitti = false; private set
    var ozet = Serbest.Ozet(0, 0, 0); private set
    var yanit = 0; internal set
    private val kuyruk = ArrayList<Soru>(); private val sorulan = ArrayList<Int>()
    private val r = kotlin.random.Random(s.basi)
    private var acikAni = 0L; private var sonSoru = 0L; private var sonHesap = 0L; private var resimler: ((Int) -> List<ByteArray>)? = null
    val bekleyen: Int get() = kuyruk.size
    /** Kayıt da sorular da bitti. */
    val tamam: Boolean get() = bitti && acik == null && kuyruk.isEmpty() && !bekle
    /** Kayıt bitti, uç anların soruları hesaplanıyor. */
    var bekle = false; private set

    /** Uç anların soruları geldi, boş da olabilir. true: soru açıldı. */
    fun ekle(t: Long, l: List<Soru>): Boolean {
        if (!bekle) return false
        bekle = false; for (q in l) if (sorulan.none { abs(it - q.b) < Akis.PENCERE }) { sorulan.add(q.b); kuyruk.add(q) }
        return acik == null && siradaki(t)
    }

    /** Ölçümün olağan sorusu ekranda. pencere: sorulan an. */
    private var olagan = false; private var pencere = -1
    /** Olağan soru açıldı: ekrana bakılan süre bu akışa da girmez. */
    fun olaganAcildi() { if (bitti || olagan || acik != null) return; s.soruAcildi(); olagan = true; pencere = s.sonPencere() }
    /** Olağan soru kapandı ya da süresi doldu. etiket: kullanıcının yanıtı, bu oturumda da o anın etiketidir. Dönüş: yanıtlanan an, yoksa -1. */
    fun olaganKapandi(t: Long, etiket: Int = Etiket.YOK): Int {
        if (!olagan) return -1
        olagan = false; s.soruKapandi(t)
        if (pencere < 0 || etiket == Etiket.YOK) return -1
        if (etiket == Etiket.KISMEN) s.kismen(pencere) else s.yanit(pencere, pencere + Akis.PENCERE, etiket == Etiket.DAGILMA)
        return pencere
    }

    internal fun tazele() { ozet = s.ozet() }
    private fun ac(q: Soru, t: Long) { acik = q; acikAni = t; s.soruAcildi() }
    private fun kapat(t: Long) { acik = null; s.soruKapandi(t) }
    /** Son yanıtlarda programın tahmini kullanıcıyla aynı mıydı. */
    private val isabet = ArrayDeque<Boolean>()
    /** Programın kendi etiketine güven, 0-1: son yanıtlardaki isabeti. Yanıt yokken orta. */
    val guven: Float get() = (isabet.count { it } + 2.8f) / (isabet.size + 4f)
    /** Emin olunan, rastgele seçilmiş anlarda programın kendi etiketinin doğruluğu: doğru ve toplam. */
    var denetimDogru = 0; private set
    var denetim = 0; private set
    private var soruNo = 0
    /** Yanıldıkça daha sık danışır. */
    private val soruArasi: Long get() = (SORU_SIK + ((guven - 0.5f) / 0.4f).coerceIn(0f, 1f) * (SORU_SEYREK - SORU_SIK)).toLong()

    private fun gerekli(q: Soru) = (q.denetim || q.secilen) && !s.etiket(q.b).capali || q.blok?.sorulmali ?: s.etiket(q.b).let { it.durum == Serbest.Durum.BELIRSIZ && !it.capali }
    private fun siradaki(t: Long): Boolean {
        while (true) { val q = kuyruk.removeFirstOrNull() ?: break; if (gerekli(q)) { ac(q, t); return true } }
        // Kayıt bitti, sıra boşaldı: yanıtlardan sonra hâlâ kararsız kalan an varsa o da sorulur.
        if (bitti) resimler?.let { r -> kuyruk.addAll(yeni(TOPLU, r)); kuyruk.removeFirstOrNull()?.let { ac(it, t); return true }; resimler = null }
        return false
    }
    /** Programın kendiliğinden etiketlediği, rastgele bir an. Kararsız anlar gibi seçilmez, bu yüzden öz etiketin gerçek doğruluğunu gösterir. */
    private fun denetle(resim: (Int) -> List<ByteArray>): Soru? {
        secici?.denetimSec(sorulan) { it + Akis.PENCERE <= s.n && resim(it).isNotEmpty() }?.let { b -> sorulan.add(b); return Soru(b, s.z(b + Akis.PENCERE - 1), resim(b), denetim = true) }
        val l = s.etiketler().filter { it.durum != Serbest.Durum.BELIRSIZ && !it.capali && sorulan.none { h -> abs(h - it.b) < 300 } }.shuffled(r)
        // Az görülen sınıf yarı yarıya öne alınır: dağılma etiketleri de denetlensin.
        val az = if (l.count { it.durum == Serbest.Durum.DAGILMA } * 2 < l.size) Serbest.Durum.DAGILMA else Serbest.Durum.ODAK
        for (e in if (r.nextBoolean()) l.sortedByDescending { it.durum == az } else l) { val g = resim(e.b); if (g.isEmpty()) continue; sorulan.add(e.b); return Soru(e.b, s.z(e.b + Akis.PENCERE - 1), g, denetim = true) }
        return null
    }
    private fun yeni(adet: Int, resim: (Int) -> List<ByteArray>): List<Soru> {
        val l = ArrayList<Soru>()
        for (q in s.bloklar) if (l.size < adet && q.sorulmali && sorulan.none { it == q.b } ) { val b = (q.b + q.s - Akis.PENCERE) / 2; sorulan.add(q.b); val g = resim(b); if (g.isNotEmpty()) l.add(Soru(b, s.z(b + Akis.PENCERE - 1), g, q)) }
        secici?.sorulacak(adet - l.size, sorulan) { it + Akis.PENCERE <= s.n && resim(it).isNotEmpty() }?.forEach { b -> sorulan.add(b); l.add(Soru(b, s.z(b + Akis.PENCERE - 1), resim(b), secilen = true)) }
        for (b in s.sorulacaklar(sorulan, adet - l.size) { resim(it).isNotEmpty() }) { sorulan.add(b); l.add(Soru(b, s.z(b + Akis.PENCERE - 1), resim(b))) }
        return l
    }

    /** Saniyede bir, kayıt bittikten sonra da. uygun: kullanıcı ekranı görüyor ve başka soru yok. true: yeni soru açıldı. */
    fun tik(t: Long, uygun: Boolean, sor: Boolean = true, resim: (Int) -> List<ByteArray>): Boolean {
        acik?.let { q -> if (t - acikAni > if (bitti) SON_SURE else SURE) { kuyruk.add(q); kapat(t) }; return false }
        if (bitti) return false
        if (t - sonHesap >= HESAP_ARASI) { sonHesap = t; s.hesapla(); ozet = s.ozet() }
        if (!sor || s.sureMs < ILK || t - sonSoru < soruArasi) return false
        val q = (if (++soruNo % DENETIM == 0) denetle(resim) else null) ?: yeni(1, resim).firstOrNull() ?: denetle(resim) ?: return false
        sonSoru = t
        if (uygun) { ac(q, t); return true }
        kuyruk.add(q)
        return false
    }

    /** Kullanıcı başka bir soruyu yanıtladı ya da birikenleri istedi: birikenler gelir. */
    fun uygunAn(t: Long): Boolean { if (acik != null || kuyruk.isEmpty()) return false; s.hesapla(); return siradaki(t) }

    /** etiket: Etiket numarası, YOK: kapat, sonra yeniden sorulur. Dönüş: yanıtlanan soru. Yanıt verildiyse sıradaki hemen açılır. */
    fun yanitla(t: Long, etiket: Int): Soru? {
        val q = acik ?: return null
        if (etiket == Etiket.YOK) { kuyruk.add(q); kapat(t); return null }
        if (q.blok == null && etiket != Etiket.KISMEN && q.b + Akis.PENCERE <= s.p.size) { var o = 0f; for (i in q.b until q.b + Akis.PENCERE) o += s.p[i]
            val ayni = (o > Akis.PENCERE / 2f) == (etiket == Etiket.DAGILMA); isabet.addLast(ayni); if (isabet.size > 8) isabet.removeFirst(); if (q.denetim) { denetim++; if (ayni) denetimDogru++ } }
        acik = null; yanit++; sonSoru = t
        if (q.blok != null) { q.blok.soz = etiket; s.hesapla() }
        else if (etiket == Etiket.KISMEN) { s.kismen(q.b); s.hesapla() } else s.yanit(q.b, q.b + Akis.PENCERE, etiket == Etiket.DAGILMA)
        ozet = s.ozet()
        if (!siradaki(t)) kapat(t)
        return q
    }

    /** Kayıt biter. Kararsız anların en öğreticileri kuyruğa eklenir ve sorular başlar. */
    fun bitir(t: Long, resim: (Int) -> List<ByteArray>) {
        if (bitti) return
        bitti = true; bekle = secici != null; resimler = resim; s.hesapla(); ozet = s.ozet()
        kuyruk.addAll(yeni((TOPLU - kuyruk.size - if (acik != null) 1 else 0).coerceAtLeast(0), resim))
        if (acik == null) siradaki(t)
    }

    /** Kalan sorular bırakılır. */
    fun birak() { acik = null; kuyruk.clear(); bitti = true; bekle = false; resimler = null }

    companion object {
        /** Soru bu kadar süre yanıt bekler, sonra birikenlere katılır. */
        const val SURE = 45_000L
        /** Kayıt bittikten sonraki süre. Kullanıcı soruları arka arkaya yanıtlıyordur, daha uzundur. */
        const val SON_SURE = 180_000L
        /** Programın isabetine göre iki sorunun arası. Her üç sorudan biri denetimdir. */
        const val SORU_SIK = 45_000L; const val SORU_SEYREK = 120_000L; const val DENETIM = 3; const val ILK = 120_000L
        private const val HESAP_ARASI = 20_000L
        /** Kayıt bitince bir seferde hazırlanan soru. Bunlar bitince kararsız kalanlardan yenileri hazırlanır. */
        const val TOPLU = 12
    }
}

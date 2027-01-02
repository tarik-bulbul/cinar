package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Yoğunluk haritasının yalnız dolu hücreleri. */
class Seyrek(val hucre: IntArray, val pay: FloatArray, private val ham: Boolean = true) {
    val sayim: FloatArray by lazy { FloatArray(Bolge.SUTUN * Bolge.SATIR).also { for (i in hucre.indices) it[hucre[i]] = pay[i] } }
    /** Bulanık hâli. Karşılaştırmada ve haritada bu kullanılır. */
    val yogunluk: FloatArray by lazy { if (ham) Bolge.bulanik(sayim) else sayim }
    private val kok: FloatArray by lazy { FloatArray(yogunluk.size) { sqrt(yogunluk[it]) } }

    /** 0-1, iki dağılımın örtüşmesi (Bhattacharyya). Birkaç derecelik hizalama hatası hoş görülür. */
    fun benzerlik(b: Seyrek): Float {
        var iyi = 0f
        for (dy in -KAYMA..KAYMA) for (dx in -KAYMA..KAYMA) {
            var t = 0f
            for (s in max(0, -dy) until min(Bolge.SATIR, Bolge.SATIR - dy)) {
                val p = s * Bolge.SUTUN; val q = (s + dy) * Bolge.SUTUN
                for (k in max(0, -dx) until min(Bolge.SUTUN, Bolge.SUTUN - dx)) t += kok[p + k] * b.kok[q + k + dx]
            }
            iyi = max(iyi, t)
        }
        return iyi
    }

    fun yaz() = buildString {
        append(if (ham) 'h' else 'b')
        var o = 0; val e = pay.maxOrNull() ?: 1f
        for (i in hucre.indices) { append(' ').append((hucre[i] - o).toString(36)).append(HANE[(pay[i] / e * 35).roundToInt().coerceIn(1, 35)]); o = hucre[i] }
    }

    companion object {
        private const val KAYMA = 1
        private const val HANE = "0123456789abcdefghijklmnopqrstuvwxyz"

        private fun kur(h: FloatArray, ham: Boolean): Seyrek {
            val e = h.max(); val l = h.indices.filter { h[it] > e * 0.012f }
            val t = l.sumOf { h[it].toDouble() }.toFloat().coerceAtLeast(1e-9f)
            return Seyrek(l.toIntArray(), FloatArray(l.size) { h[l[it]] / t }, ham)
        }

        fun haritadan(b: Bolge) = kur(b.yogunluk, false)
        fun noktalardan(xs: FloatArray, ys: FloatArray): Seyrek {
            val h = FloatArray(Bolge.SUTUN * Bolge.SATIR)
            for (i in xs.indices) h[Bolge.hucre(xs[i], ys[i])] += 1f / xs.size
            return kur(h, true)
        }

        fun oku(m: String): Seyrek? {
            val p = m.split(' ')
            if (p[0] != "h" && p[0] != "b" || p.size < 2) return null
            var o = 0; val c = IntArray(p.size - 1); val v = FloatArray(p.size - 1)
            for (i in 1 until p.size) {
                o += p[i].dropLast(1).toIntOrNull(36) ?: return null
                if (o !in 0 until Bolge.SUTUN * Bolge.SATIR) return null
                c[i - 1] = o; v[i - 1] = HANE.indexOf(p[i].last()).coerceAtLeast(1).toFloat()
            }
            val t = v.sum(); for (i in v.indices) v[i] /= t
            return Seyrek(c, v, p[0] == "h")
        }
    }
}

/**
 * Beş dakikalık bir çalışma örneği: nerelere bakıldı, göz ve baş nasıl davrandı.
 * alan: tek bir alan öğretildiyse numarası, karışık çalışmada 0.
 */
class Blok(
    val tur: Tur, val alan: Int, val goz: Seyrek?, val bas: Seyrek?,
    /** Belirtiler.ham() ortancası, ardından yüzün görünmediği pay, kapak sınırı, yüzün boyu. Ölçülmeyen NaN. */
    val olcum: FloatArray?,
    /** Bloğun en dağınık ama olağan anı. */
    val gergin: FloatArray?,
    val kapak: FloatArray?,
    /** Bu örnekteki oturuş: Oturus.kur() sonucu. Bilinmiyorsa null. */
    val durus: FloatArray?,
    var bilincli: Boolean, var tekrar: Int = 1, var oturum: Int = 1, var sonOturum: Long = 0, var son: Long = 0,
    /** Bu örnekten seçilmiş, birbirinden farklı gerçek kareler. Kare modeli bunlarla eğitilir. */
    var kareler: List<FloatArray>? = null,
) {
    /**
     * CALISMA: çalışma örneği. ONAY: kullanıcı "çalışıyordum" dedi. OLCUM: yalnız göz davranışı. KOTU: dağılma örneği.
     * FOTO_IYI, FOTO_KOTU: kullanıcının tek bir an için verdiği etiket. Görüntü değil, yalnızca ölçüler saklanır.
     * ILERI, ILERI_KOTU: ileri eğitimde kabul edilen çalışma grupları ve gösterilen dağılmalar.
     */
    enum class Tur { CALISMA, ONAY, OLCUM, KOTU, FOTO_IYI, FOTO_KOTU, ILERI, ILERI_KOTU }
    val foto: Boolean get() = tur == Tur.FOTO_IYI || tur == Tur.FOTO_KOTU
    /** Fotoğraf etiketinin [FotoKumesi] içindeki numarası. Fotoğraf değilse ya da daha eklenmediyse 0. */
    var fotoNo = 0
    val dagilma: Boolean get() = tur == Tur.KOTU || tur == Tur.FOTO_KOTU || tur == Tur.ILERI_KOTU
    val ileri: Boolean get() = tur == Tur.ILERI || tur == Tur.ILERI_KOTU

    /** Yeri tek başına kalıcı sayılır mı: bilerek öğretildi, onaylandı ya da en az bir kez yinelendi. */
    val kesin: Boolean get() = bilincli || tur == Tur.ONAY || oturum >= 2 || tekrar >= 2

    fun harita(u: Int) = if (u == Uzay.GOZ) goz else bas
    fun kopya() = Blok(tur, alan, goz, bas, olcum, gergin, kapak, durus, bilincli, tekrar, oturum, sonOturum, son, kareler)

    fun yaz() = listOf(
        "${tur.ordinal} $alan ${if (bilincli) 1 else 0} $tekrar $oturum $sonOturum $son",
        goz?.yaz() ?: "-", bas?.yaz() ?: "-", dizi(olcum), dizi(gergin), dizi(kapak), dizi(durus), kareler?.let { Kare.yaz(it) } ?: "-",
    ).joinToString("|")

    companion object {
        private fun dizi(a: FloatArray?) = a?.joinToString(" ") { if (it.isNaN()) "x" else ((it * 10_000).roundToInt() / 10_000f).toString() } ?: "-"
        private fun diziOku(m: String): FloatArray? = if (m == "-") null else m.split(' ').map { if (it == "x") Float.NaN else it.toFloatOrNull() ?: return null }.toFloatArray()

        fun oku(m: String): Blok? {
            val p = m.split('|'); if (p.size !in 7..8) return null
            val b = p[0].split(' ').map { it.toLongOrNull() ?: return null }; if (b.size != 7) return null
            return Blok(
                Tur.entries.getOrNull(b[0].toInt()) ?: return null, b[1].toInt(), Seyrek.oku(p[1]), Seyrek.oku(p[2]),
                diziOku(p[3])?.takeIf { it.size == Hafiza.OLCUM }, diziOku(p[4])?.takeIf { it.size == Hafiza.HAM }, diziOku(p[5])?.takeIf { it.size == Kapak.ADET }, diziOku(p[6])?.takeIf { it.size == 4 },
                b[2] == 1L, b[3].toInt(), b[4].toInt(), b[5], b[6], p.getOrNull(7)?.let { Kare.oku(it) },
            )
        }
    }
}

/** Yüzün karedeki yeri, yakınlığı ve gövdenin yönü. Birimi yüzün kendi boyudur, kameranın çözünürlüğünden bağımsızdır. */
object Oturus {
    fun kur(yerX: Float, yerY: Float, boyut: Float, govde: Float): FloatArray? = if (boyut <= 0.004f) null else floatArrayOf(yerX / boyut, yerY / boyut, ln(boyut), govde)

    /** 1 dolayı: aynı oturuş. 2,5'in üstü: belirgin başka bir oturuş. */
    fun uzaklik(a: FloatArray, b: FloatArray): Float =
        max(max(hypot(a[0] - b[0], a[1] - b[1]) / 0.8f, abs(a[2] - b[2]) / 0.12f), if (a[3].isNaN() || b[3].isNaN()) 0f else abs(aciFarki(a[3], b[3])) / 15f)
}

/** Bir oturuş biçimi ve o oturuşta bakış açılarının ne kadar kaydığı. */
class Durus(val yerX: Float, val yerY: Float, val boyut: Float, val govde: Float, val kay: FloatArray, var n: Int) {
    /** 1'in altı: aynı oturuş. */
    fun uzaklik(x: Float, y: Float, b: Float, g: Float): Float {
        if (boyut <= 0f || b <= 0f) return 9f
        return max(max(hypot(x - yerX, y - yerY) / boyut / 0.8f, abs(ln(b / boyut)) / 0.12f), if (g.isNaN() || govde.isNaN()) 0f else abs(aciFarki(g, govde)) / 15f)
    }
}

/**
 * Bir işin bir kamera açısındaki kalıcı eğitimi.
 *
 * Bütün geçmiş değil, birbirinden farklı az sayıda gerçek örnek saklanır. Ortalama alınmaz. Yeni blok bilinen bir
 * örneğe benziyorsa eğitim değişmez, yalnızca o örneğin sayacı artar. Böylece aynı veriyle tekrar tekrar eğitim
 * yapılmaz ve bir hafta boyunca yalnız tablete bakmak, öğretilmiş kitabı unutturmaz.
 */
class Hafiza {
    enum class Sonuc { YENI, TEKRAR }

    /** Fotoğraf dışındaki örnekler. Fotoğraf etiketleri [fotolar] içindedir. */
    val bloklar = ArrayList<Blok>()
    private var fotoKaynagi: (() -> FotoKumesi)? = null; private var fotoKumesi: FotoKumesi? = null
    /** Fotoğraf etiketleri. Dosyadan ancak gerekince okunur. */
    val fotolar: FotoKumesi get() = fotoKumesi ?: (fotoKaynagi?.invoke() ?: FotoKumesi()).also { fotoKumesi = it }
    val fotoYuklu: Boolean get() = fotoKumesi != null
    /** Fotoğraflar bundan böyle bu kaynaktandır. Metinden okunmuş fotoğraf varsa oraya eklenir. */
    fun fotoBagla(k: () -> FotoKumesi) { val eski = fotoKumesi; if (eski == null || eski.toplam == 0) { fotoKaynagi = k; fotoKumesi = null } else fotoKumesi = k().also { it.katil(eski) } }
    /** Alan baştan öğretilirken fotoğraflar yeni eğitime olduğu gibi geçer. */
    fun fotoDevral(h: Hafiza) { fotoKaynagi = h.fotoKaynagi; fotoKumesi = h.fotoKumesi }
    val duruslar = ArrayList<Durus>()
    /** Tabletin eğimi: yerçekiminin tablete göre yönü. Bilinmiyorsa null. */
    var egim: FloatArray? = null
    /** İleri eğitimin tarihi, süresi (dk), grup sayısı ve sınama sonuçları. */
    var ileriOzet: LongArray? = null
    /** İleri eğitimlerin tek tek sonuçları. 4.10'dan eski eğitimin sonucu ancak sonuncusuysa bilinir. */
    val egitimSonuclari = ArrayList<EgitimSonucu>()
    fun egitimSonucu(o: EgitimOturumu): EgitimSonucu? = egitimSonuclari.lastOrNull { it.iz == o.iz && it.n == o.n }
    fun egitimSonucuKoy(s: EgitimSonucu) { egitimSonuclari.removeAll { it.iz == s.iz && it.n == s.n }; egitimSonuclari.add(s); while (egitimSonuclari.size > EN_COK_SONUC) egitimSonuclari.removeAt(0) }
    /** Kare modelinin sınamayla seçilmiş ayarı. Örnekler değişmedikçe yeniden aranmaz. */
    var kareAyari: KareModeli.Ayar? = null

    val bos: Boolean get() = bloklar.none { !it.dagilma && (it.goz != null || it.bas != null) }
    private val calisma get() = bloklar.filter { it.tur == Blok.Tur.CALISMA }

    /** Görülen blok sayısı ve bir kez görülen örnek sayısı. */
    val gorulen: Int get() = calisma.sumOf { it.tekrar }
    val tekil: Int get() = calisma.count { it.tekrar == 1 }

    /**
     * Sıradaki beş dakikanın tanıdık çıkma olasılığı (Good-Turing kapsam tahmini). Yalnız bir kez görülen örnekler
     * çoksa daha görülmemiş davranış da çoktur. Bir eklemek, az veriyle erken güveni önler.
     */
    val tanima: Float get() = gorulen.let { n -> if (n == 0) 0f else (1f - (tekil + 1f) / (n + 1f)).coerceIn(0f, 1f) }
    val yeterli: Boolean get() = tanima >= YETER

    fun ekle(y: Blok, oturum: Long, t: Long): Sonuc {
        y.sonOturum = oturum; y.son = t
        // Son söz kullanıcınındır. Yeni onay, aynı yer için eski "dağılma" örneğini siler, tersi de geçerlidir.
        if (y.tur == Blok.Tur.ONAY || y.tur == Blok.Tur.KOTU) {
            val karsi = if (y.tur == Blok.Tur.ONAY) Blok.Tur.KOTU else Blok.Tur.ONAY
            bloklar.removeAll { it.tur == karsi && (0..1).any { u -> val a = it.harita(u); val b = y.harita(u); a != null && b != null && a.benzerlik(b) > 0.5f } }
        }
        if (y.foto) return if (fotoEkle(y.kareler?.firstOrNull() ?: return Sonuc.TEKRAR, y.durus, y.dagilma, y.bilincli, t).also { y.fotoNo = it } == 0) Sonuc.TEKRAR else Sonuc.YENI
        if (y.tur == Blok.Tur.KOTU) {
            val e = bloklar.firstOrNull { it.tur == Blok.Tur.KOTU && yakin(it, y.durus) && benzerlik(it, y) >= AYNI }
            if (e != null) { e.tekrar = min(e.tekrar + 1, EN_COK_TEKRAR); e.son = t; if (e.kareler == null) e.kareler = y.kareler; return Sonuc.TEKRAR }
        }
        if (y.tur == Blok.Tur.CALISMA) {
            val e = calisma.filter { yakin(it, y.durus) }.map { it to benzerlik(it, y) }.filter { it.second >= AYNI && olcumFarki(it.first.olcum, y.olcum) < 1f }.maxByOrNull { it.second }?.first
            if (e != null) {
                // Örneğin kendisi değişmez. İkisinin ortalaması alınsaydı, hiç yaşanmamış bir çalışma biçimi doğardı.
                e.tekrar = min(e.tekrar + 1, EN_COK_TEKRAR)
                // Kapatıp hemen açmak ayrı bir oturum değildir.
                if (oturum - e.sonOturum > AYRI_OTURUM) { e.oturum++; e.sonOturum = oturum }
                e.son = t; e.bilincli = e.bilincli || y.bilincli
                if (e.kareler == null) e.kareler = y.kareler
                return Sonuc.TEKRAR
            }
        }
        bloklar.add(y)
        val sinir = when (y.tur) { Blok.Tur.CALISMA -> EN_COK; Blok.Tur.ONAY -> 6; Blok.Tur.OLCUM -> 4; Blok.Tur.KOTU -> 10; else -> Int.MAX_VALUE }
        val l = bloklar.filter { it.tur == y.tur }
        if (l.size > sinir) if (y.tur == Blok.Tur.CALISMA) sikistir(l) else bloklar.remove(l.first())
        return Sonuc.YENI
    }

    /** Yer kalmayınca en benzer iki örnekten daha az görülen çıkar, sayısı ötekine geçer. Çeşitlilik böyle korunur. */
    private fun sikistir(l: List<Blok>) {
        var iyi = -1f; var a = l[0]; var b = l[1]
        for (i in l.indices) for (j in i + 1 until l.size) {
            if (l[i].alan != l[j].alan) continue
            val s = benzerlik(l[i], l[j]); if (s > iyi) { iyi = s; a = l[i]; b = l[j] }
        }
        val (kalan, giden) = if (a.tekrar >= b.tekrar) a to b else b to a
        kalan.tekrar = min(kalan.tekrar + giden.tekrar, EN_COK_TEKRAR); kalan.oturum = max(kalan.oturum, giden.oturum)
        kalan.bilincli = kalan.bilincli || giden.bilincli
        bloklar.remove(giden)
    }

    /** Fotoğraf etiketi. Dönüş: numarası, bilinen bir anın aynısıysa 0. */
    fun fotoEkle(z: FloatArray, durus: FloatArray?, kotu: Boolean, emin: Boolean, t: Long, seri: Int = 0, ayri: Boolean = false): Int = fotolar.ekle(z, durus, kotu, emin, t, seri, ayri, bloklar.size)

    /** Kare modeline ders olabilecek etiket var mı. Yalnız çalışma örneğiyle harita zaten aynı şeyi bilir. */
    val etiketVar: Boolean get() = bloklar.any { it.tur != Blok.Tur.CALISMA && it.kareler != null } || !fotolar.bos

    /**
     * Bu kareye benzeyen fotoğrafların en yakınının etiketi: true dağılma. Benzeyen yoksa null. Karenin kendi etiketini
     * tersine çevirmek için aynı şeyi söyleyen en az iki fotoğraf gerekir, tek bir yanlış dokunuş yetmez.
     */
    private fun fotoEtiketi(z: FloatArray, dagilma: Boolean, f: FotoKumesi.Kesit): Boolean? {
        var en = Float.MAX_VALUE; var y = false; val n = IntArray(2)
        for (i in 0 until f.n) { val u = f.uzaklik2(i, z, ESLESME2 * 2); if (u >= ESLESME2 * 2) continue; val b = f.dagilma(i); n[if (b) 1 else 0]++; if (u < en) { en = u; y = b } }
        return if (en >= ESLESME2) null else y.takeIf { it == dagilma || n[if (it) 1 else 0] >= 2 }
    }
    /** Bu ana benzeyen, eğitimde saklı kare sayısı. */
    fun benzeyen(z: FloatArray): Int = bloklar.sumOf { b -> b.kareler?.count { Kare.uzaklik2(it, z) < ESLESME2 } ?: 0 }

    /** Kare modeli başka bir iş parçacığında eğitilir. Bu sırada kayıt değişebilir, eğitim bu andaki hâliyle yapılır. */
    fun anlik(): List<Blok> = bloklar.filter { it.kareler != null }.map { it.kopya() }

    /** Fotoğraf dışı karelerden kaçı bu fotoğrafa benziyor ama ters etiketli. */
    fun celisen(z: FloatArray, dagilma: Boolean, l: List<Blok>): Int = l.sumOf { q -> if (q.dagilma == dagilma) 0 else q.kareler!!.count { yakinlik2(it, 0, z, ESLESME2) < ESLESME2 } }

    /** İlk n örneğin kaçında kare var, her n için. Fotoğrafların [anlik] içindeki yerini bulmaya yarar. */
    fun kareYerleri(): IntArray { val y = IntArray(bloklar.size + 1); for (k in bloklar.indices) y[k + 1] = y[k] + if (bloklar[k].kareler != null) 1 else 0; return y }

    /** Fotoğraflar, verildikleri sıradaki yerlerinde: örneklerin sırası 4.8'deki gibi kalır. yerler: [kareYerleri]. */
    fun siraya(bloklar: List<Blok>, f: FotoKumesi.Kesit, yerler: IntArray): List<Blok> {
        val s = ArrayList<Blok>(bloklar.size + f.n); var b = 0
        for (i in 0 until f.n) { val o = min(bloklar.size, yerler[f.once(i).coerceIn(0, yerler.size - 1)]); while (b < o) s.add(bloklar[b++]); s.add(f.blok(i)) }
        while (b < bloklar.size) s.add(bloklar[b++])
        return s
    }

    /**
     * Kare modelinin örnekleri. disarida: kareyi bakış haritası dışarıda mı sayıyor. f: fotoğraflar; bloklar içinde de fotoğraf varsa
     * onlar da örnek olur. fotoGrup: fotoğrafın numarasından sınama grubuna, null ise her fotoğraf ayrı gruptur.
     */
    fun kareOrnekleri(bloklar: List<Blok>, f: FotoKumesi.Kesit, ortak: List<FloatArray> = emptyList(), fotoGrup: Map<Int, Int>? = null, disarida: (FloatArray) -> Boolean): List<KareModeli.Ornek> = bloklar.withIndex().flatMap { (sira, b) ->
        val w = if (b.foto) FOTO_AGIRLIK + b.tekrar - 1 else if (b.tur == Blok.Tur.ONAY) 2 else 1
        val n = fotoGrup?.takeIf { b.foto }?.get(b.fotoNo)?.let { FOTO_GRUP + it } ?: sira
        b.kareler?.map { z ->
            // Fotoğraf etiketi en üstündür. Saklanan karelerden ona benzeyenler de aynı etiketi alır.
            val e = if (b.foto) null else fotoEtiketi(z, b.dagilma, f)
            if (e == null) KareModeli.Ornek(z, b.dagilma, w, n, disarida(z)) else KareModeli.Ornek(z, e, ESLESEN_AGIRLIK, n, disarida(z))
        } ?: emptyList()
    }.let { l ->
        // Aynı açıda başka işin ileri eğitiminde kabul edilen kareler. Bu işin kendi dağılma örneği onlardan üstündür.
        val k = l.filter { it.kotu }.map { it.z }
        l + ortak.filter { Kare.enYakin2(k, it) >= ESLESME2 }.mapIndexed { n, z -> KareModeli.Ornek(z, false, 1, ORTAK + n / 40, disarida(z)) }
    }.let { l ->
        // Haritanın dışı da bir bilgidir. Gerçek çalışma kareleri rastgele bir yöne çevrilir, dışarıda kalanlar zayıf
        // dağılma örneği olur. Kullanıcının etiketi olduğu yerde bunlara üstün gelir.
        val c = l.filter { !it.kotu && !it.disarida }; val r = kotlin.random.Random(7); val arka = ArrayList<KareModeli.Ornek>()
        if (c.isNotEmpty()) repeat(300) { if (arka.size < ARKA_PLAN) { val z = Kare.cevir(c[r.nextInt(c.size)].z, r.nextFloat() * 100 - 50, r.nextFloat() * 80 - 40); if (disarida(z)) arka.add(KareModeli.Ornek(z, true, 1, KareModeli.ARKA, true)) } }
        l + arka
    }

    fun durusEkle(yerX: Float, yerY: Float, boyut: Float, govde: Float, kx: FloatArray, ky: FloatArray) {
        val k = floatArrayOf(kx[0], ky[0], kx[1], ky[1])
        val e = duruslar.minByOrNull { it.uzaklik(yerX, yerY, boyut, govde) }?.takeIf { it.uzaklik(yerX, yerY, boyut, govde) < 1f }
        if (e == null) {
            duruslar.add(Durus(yerX, yerY, boyut, govde, k, 1))
            if (duruslar.size > EN_COK_DURUS) duruslar.remove(duruslar.dropLast(1).minByOrNull { it.n }!!)
            return
        }
        e.n = min(e.n + 1, EN_COK_TEKRAR)
    }

    fun durusBul(yerX: Float, yerY: Float, boyut: Float, govde: Float): Durus? =
        duruslar.map { it to it.uzaklik(yerX, yerY, boyut, govde) }.filter { it.second < 1f }.minByOrNull { it.second }?.first

    private var sonAnahtar: List<Any>? = null; private var sonAlanlar: List<Alan> = emptyList()

    /** Örnek şimdiki oturuşta mı alınmış. */
    private fun yakin(b: Blok, durus: FloatArray?) = durus == null || b.durus == null || Oturus.uzaklik(b.durus, durus) < BASKA_OTURUS

    /**
     * Şimdiki duruma ait örnekler. Yatar oturuşun örneği dik oturuşta kullanılmaz. Bu oturuş hiç görülmediyse aynı açının
     * bütün örnekleri geçerlidir, yoksa kişi yeni oturduğu için cezalanırdı.
     */
    fun durum(durus: FloatArray?): List<Blok> {
        val l = bloklar.filter { yakin(it, durus) }
        return if (l.any { it.tur == Blok.Tur.CALISMA && (it.goz != null || it.bas != null) }) l else bloklar
    }

    /** Eğitim olgunlaştıkça alanın payları daralır. Azken hoş görülür, çokken sınır bellidir. 0-1. */
    private val olgunluk: Float get() = if (calisma.none { it.kesin }) 0f else ((tanima - 0.66f) / 0.28f).coerceIn(0f, 1f)

    /** Kalıcı alanlar. Her alan, şimdiki duruma ait örneklerin birleşimidir. Örnekler değişmedikçe yeniden hesaplanmaz. */
    fun alanlar(adlar: List<AlanAdi>, gozPay: Float, basPay: Float, durus: FloatArray? = null): List<Alan> {
        val d = durum(durus).filter { !it.foto && !it.ileri }; val o = (olgunluk * 4).roundToInt() / 4f
        val a: List<Any> = d.map { Triple(it, min(it.tekrar, DONMA), it.kesin) } + adlar.map { it.id to it.ad } + listOf(gozPay, basPay, o)
        if (a != sonAnahtar) { sonAlanlar = alanlariKur(d, adlar, gozPay * (1 - 0.25f * o), basPay * (1 - 0.25f * o), 1 - 0.4f * o); sonAnahtar = a }
        return sonAlanlar
    }

    /** Dağılma örneklerinde bakılan yer. */
    fun yasak(u: Int, durus: FloatArray?): Bolge? {
        val l = durum(durus).filter { it.tur == Blok.Tur.KOTU && it.harita(u) != null }
        return if (l.isEmpty()) null else Bolge.kur(l.map { it.harita(u)!! }, FloatArray(l.size) { 1f }, BooleanArray(l.size) { true }, 2f)
    }

    private fun alanlariKur(hepsi: List<Blok>, adlar: List<AlanAdi>, gozPay: Float, basPay: Float, hos: Float): List<Alan> {
        if (adlar.isEmpty()) return emptyList()
        val bloklar = hepsi.filter { !it.dagilma }
        val tb = taban(hepsi); val karisik = adlar.first()
        return bloklar.groupBy { b -> if (b.alan != 0 && adlar.any { it.id == b.alan }) b.alan else karisik.id }.mapNotNull { (id, l) ->
            val g = harita(l, Uzay.GOZ, gozPay, hos); val b = harita(l, Uzay.BAS, basPay, hos)
            if (g == null && b == null) null else Alan(id, adlar.first { it.id == id }.ad, g, b, tb)
        }.sortedBy { a -> adlar.indexOfFirst { it.id == a.id } }
    }

    private fun harita(l: List<Blok>, u: Int, pay: Float, hos: Float): Bolge? {
        val q = l.filter { it.harita(u) != null }
        if (q.isEmpty()) return null
        val varKesin = q.any { it.kesin }
        return Bolge.kur(
            q.map { it.harita(u)!! },
            FloatArray(q.size) { min(q[it].tekrar, DONMA) * (if (q[it].kesin || !varKesin) 1f else ADAY_PAY) },
            BooleanArray(q.size) { q[it].kesin }, pay, hos,
        )
    }

    /**
     * Kişinin olağan değerleri. Her değer gerçekten yaşanmış bir örnekten seçilir, ortalama değildir. Üst çeyreğe yakın
     * alınır ki hareketli ama verimli bir saat de olağan sayılsın. ek: bu oturumun örnekleri, ekPay kat sayılır.
     */
    fun taban(kaynak: List<Blok> = bloklar, ek: List<Blok> = emptyList(), ekPay: Int = 1): Taban {
        val l = (kaynak + List(ekPay) { ek }.flatten()).filter { it.olcum != null && it.tur != Blok.Tur.KOTU }
        if (l.isEmpty()) return Taban(kapak = Kapak.birlestir((kaynak + ek).filter { !it.dagilma }.mapNotNull { it.kapak }))
        fun q(i: Int, p: Float, yok: Float): Float {
            val s = l.filter { !it.olcum!![i].isNaN() && it.olcum!![i] >= 0f }.sortedBy { it.olcum!![i] }
            if (s.isEmpty()) return yok
            val t = s.sumOf { min(it.tekrar, DONMA) } * p; var a = 0f
            for (b in s) { a += min(b.tekrar, DONMA); if (a >= t) return b.olcum!![i] }
            return s.last().olcum!![i]
        }
        return Taban(
            disari = q(0, 0.6f, 0.03f).coerceAtMost(0.12f), gecis = q(2, 0.7f, 3f).coerceAtMost(9f), dagilma = q(3, 0.6f, 5f), hareket = q(4, 0.6f, 0f),
            kapali = q(5, 0.6f, 0.03f).coerceAtMost(0.2f), kirpma = q(6, 0.6f, 12f), telefon = q(7, 0.5f, 0f), boyut = q(HAM + 2, 0.5f, 0f),
            yuzYok = q(HAM, 0.5f, 0f), kapaliEsik = q(HAM + 1, 0.5f, 0.6f), oynama = q(9, 0.3f, 0f), basPay = q(11, 0.5f, 0f),
            kapak = Kapak.birlestir((kaynak + ek).filter { !it.dagilma }.mapNotNull { it.kapak }),
        )
    }

    /** Modelin "odaktaydı" örnekleri: her bloğun olağan ve en dağınık hâli. Sayıları örnek sayısıyla sınırlıdır. */
    fun ornekler(tb: Taban, telefon: Boolean, durus: FloatArray?): List<FloatArray> = olcekli(durum(durus).filter { it.tur != Blok.Tur.KOTU }, tb, telefon)

    /** Kullanıcının gösterdiği dağılmalar. */
    fun kotuOrnekler(tb: Taban, telefon: Boolean, durus: FloatArray?): List<FloatArray> = olcekli(durum(durus).filter { it.tur == Blok.Tur.KOTU }, tb, telefon)

    private fun olcekli(l: List<Blok>, tb: Taban, telefon: Boolean) = l.filter { it.olcum != null }.flatMap { b ->
        listOfNotNull(b.olcum!!.copyOf(HAM).takeIf { o -> o.none { it.isNaN() } }, b.gergin).map { Belirtiler.olcekle(it, tb, telefon) }
    }

    /** Alan silinince ona ait örnekler de gider. */
    fun alanSil(id: Int) { bloklar.removeAll { it.alan == id } }

    /** İleri eğitimin sonucu. Bu açıda önceki ileri eğitim varsa üstüne eklenir. */
    fun ileriEkle(l: List<Blok>, t: Long) {
        for (b in l) if (b.foto) ekle(b, t, t) else bloklar.add(b)
        // Yer sınırı. En çok benzeyen kareler çıkar, çeşitlilik kalır.
        for ((tur, sinir) in listOf(Blok.Tur.ILERI to 1_000, Blok.Tur.ILERI_KOTU to 300)) while (bloklar.filter { it.tur == tur }.sumOf { it.kareler?.size ?: 0 } > sinir) {
            val b = bloklar.filter { it.tur == tur }.maxByOrNull { it.kareler!!.size }!!; b.kareler = Kare.sec(b.kareler!!, b.kareler!!.size * 9 / 10, false)
        }
        kareAyari = null
    }
    val ileriKareler: List<FloatArray> get() = bloklar.filter { it.tur == Blok.Tur.ILERI }.flatMap { it.kareler ?: emptyList() }
    fun ileriSil() { bloklar.removeAll { it.ileri }; egitimSonuclari.clear(); ileriOzet = null; kareAyari = null }
    /** Tek bir ileri eğitim çıkar. Ondan geldiği kesin olmayan örnek kalır. kalan: dosyada kalan eğitimler, eskiden yeniye. */
    fun egitimCikar(o: EgitimOturumu, kalan: List<EgitimOturumu>) {
        if (EgitimGecmisi.kesin(o, kalan)) { val s = EgitimGecmisi.ornekleri(bloklar, o, egitimSonucu(o)); bloklar.removeAll { it in s } }
        egitimSonuclari.removeAll { it.iz == o.iz && it.n == o.n }; kareAyari = null
        if (kalan.any { it.sira > o.sira }) return
        // Özet son eğitimindi, kalanların sonuncusuna geçer; onun anı bilinmiyorsa 0 kalır. Örnekleri duran açı özetsiz kalmaz: listeden düşer, silinemezdi.
        val q = kalan.lastOrNull(); val s = q?.let(::egitimSonucu)
        ileriOzet = if (q == null) bloklar.filter { it.ileri }.maxOfOrNull { it.son }?.let { longArrayOf(it, 0, 0, 0, -1, -1) } else longArrayOf(s?.tarih ?: q.an, (q.n - q.dagilma) / 300L, 0, 0, s?.calisma?.toLong() ?: -1, s?.dagilma?.toLong() ?: -1)
    }

    fun fotoSil() { fotolar.hepsiniSil(); kareAyari = null }
    /** Son eklenen fotoğraf etiketini geri alır. */
    fun fotoGeriAl(): Boolean = fotolar.geriAl()

    fun yaz(): String = buildString {
        append("1 ").append(egim?.joinToString(" ") ?: "-")
        append('\n').append(duruslar.joinToString(";") { d -> listOf(d.yerX, d.yerY, d.boyut, d.govde, d.kay[0], d.kay[1], d.kay[2], d.kay[3], d.n.toFloat()).joinToString(" ") }.ifEmpty { "-" })
        kareAyari?.let { append("\nkare ").append(it.yaz()) }
        ileriOzet?.let { append("\nileri ").append(it.joinToString(" ")) }
        for (s in egitimSonuclari) append(SONUC).append(s.yaz())
        // Dosyası yazılmamış fotoğraf metinde durur, hiçbir etiket yitmez.
        val f = if (fotoYuklu) fotolar.yazilmayan() else emptyList(); var i = 0
        for ((k, b) in bloklar.withIndex()) { while (i < f.size && f[i].once <= k) append('\n').append(f[i++].blok().yaz()); append('\n').append(b.yaz()) }
        while (i < f.size) append('\n').append(f[i++].blok().yaz())
    }

    companion object {
        const val HAM = 12
        const val ILERI_OZET = 6
        /** Eğitim sonucunun satır başı. */
        const val SONUC_ADI = "oturum "; private const val SONUC = "\n$SONUC_ADI"; private const val EN_COK_SONUC = 300
        const val OLCUM = HAM + 3
        const val EN_COK = 16
        private const val EN_COK_DURUS = 12
        private const val ARKA_PLAN = 60
        private const val ORTAK = 10_000
        private const val FOTO_GRUP = 1_000_000
        const val FOTO_AGIRLIK = 8
        const val ESLESEN_AGIRLIK = 3
        /** Bundan yakın iki kare aynı baş, boyun, göz ve vücut birleşimidir. */
        private const val ESLESME2 = 3f
        private const val EN_COK_TEKRAR = 20
        /** Bir örneğin ağırlığı en çok bu kadar yinelemeyle artar. */
        const val DONMA = 4
        const val AYNI = 0.80f
        private const val AYRI_OTURUM = 2 * 3_600_000L
        private const val BASKA_OTURUS = 2.5f
        private const val YETER = 0.80f
        /** Tek oturumda görülen örneğin ortalamadaki payı. */
        private const val ADAY_PAY = 0.35f

        fun benzerlik(a: Blok, b: Blok): Float {
            if (a.alan != b.alan) return 0f
            val g = a.goz; val h = b.goz
            if (g != null && h != null) return g.benzerlik(h)
            val x = a.bas ?: return 0f; val y = b.bas ?: return 0f
            // Birinde göz var, ötekinde yoksa bu ayrı bir ölçüm biçimidir.
            return if (g != null || h != null) 0f else x.benzerlik(y)
        }

        /** 1'in altı: göz davranışı da aynı. */
        fun olcumFarki(a: FloatArray?, b: FloatArray?): Float {
            if (a == null || b == null) return 0f
            var e = 0f
            fun f(i: Int, ek: Float, olcek: Float) { if (!a[i].isNaN() && !b[i].isNaN() && a[i] >= 0 && b[i] >= 0) e = max(e, abs(ln((a[i] + ek) / (b[i] + ek))) / olcek) }
            f(2, 4f, 1.0f); f(3, 2.5f, 0.8f); f(4, 1f, 0.9f); f(6, 6f, 1.0f); f(9, 0.5f, 0.8f)
            if (!a[5].isNaN() && !b[5].isNaN()) e = max(e, abs(a[5] - b[5]) / 0.12f)
            return e
        }

        /** Hazır bir haritadan tek örnek: göz ayarı, onaylanan yeni yer ya da eski sürümün kaydı. */
        fun haritadan(alan: Int, g: Bolge?, b: Bolge?, tb: Taban?, tur: Blok.Tur, bilincli: Boolean, tekrar: Int = 1, oturum: Int = 1) = Blok(
            tur, alan, g?.let { Seyrek.haritadan(it) }, b?.let { Seyrek.haritadan(it) }, tb?.takeIf { it.boyut > 0f }?.let(::olcum), null, tb?.kapak, null, bilincli, tekrar, oturum,
        )

        fun olcum(t: Taban) = floatArrayOf(t.disari, 0f, t.gecis, t.dagilma, if (t.hareket <= 0f) Float.NaN else t.hareket, t.kapali, t.kirpma, t.telefon, 0f, if (t.oynama <= 0f) Float.NaN else t.oynama, 0f, t.basPay, t.yuzYok, t.kapaliEsik, t.boyut)

        /** Eski sürümün alan haritaları. Az veri sayılır, ilk oturumlarda tamamlanır. */
        fun tohum(l: List<Alan>) = Hafiza().also { h ->
            for (a in l) if (a.goz != null || a.bas != null) h.bloklar.add(haritadan(if (l.size > 1) a.id else 0, a.goz, a.bas, a.taban, Blok.Tur.CALISMA, bilincli = false, tekrar = 2, oturum = 2))
        }

        fun oku(m: String): Hafiza? {
            val s = m.split('\n'); if (s.size < 2 || !s[0].startsWith("1 ")) return null
            val h = Hafiza()
            h.egim = s[0].substring(2).split(' ').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 3 }?.toFloatArray()
            if (s[1] != "-") for (d in s[1].split(';')) d.split(' ').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 9 }?.let { h.duruslar.add(Durus(it[0], it[1], it[2], it[3], floatArrayOf(it[4], it[5], it[6], it[7]), it[8].toInt())) }
            for (i in 2 until s.size) if (s[i].startsWith("kare ")) h.kareAyari = KareModeli.Ayar.oku(s[i].substring(5)) else if (s[i].startsWith("ileri ")) h.ileriOzet = s[i].substring(6).split(' ').mapNotNull { it.toLongOrNull() }.toLongArray().takeIf { it.size == ILERI_OZET } else if (s[i].startsWith(SONUC_ADI)) EgitimSonucu.oku(s[i].substring(SONUC_ADI.length))?.let(h.egitimSonuclari::add) else Blok.oku(s[i])?.let { if (!it.foto) h.bloklar.add(it) else if (it.kareler?.size == 1) h.fotolar.eskiden(it, h.bloklar.size) }
            return h
        }
    }
}

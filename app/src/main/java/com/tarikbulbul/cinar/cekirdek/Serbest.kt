package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Serbest eğitim: kullanıcı kendi hâlinde çalışır ve dağılır, program anları kendisi etiketler.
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
    object Yontem { const val ESKI = 0; const val HAREKET = 1; const val DERIN = 2; const val SEYIR = 3; const val FOTO = 4; const val ADET = 5 }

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
    private var haric = 0L

    /** Son hesap. p: dağılma olasılığı. */
    var p = FloatArray(0); private set
    private var pTek = Array(Yontem.ADET) { FloatArray(0) }

    val n: Int get() = akis.n
    val sureMs: Long get() = akis.n * Akis.ADIM
    fun z(i: Int) = zaman[i]
    /** Bu saatteki satır, yoksa -1. */
    fun satir(z: Long): Int { if (n == 0 || z < zaman[0]) return -1; val i = java.util.Arrays.binarySearch(zaman, 0, n, z).let { if (it < 0) -it - 2 else it }; return if (z - zaman[i] > 2_000) -1 else i }

    /** Soru ekrandayken yapılanlar davranış değildir: sorudan önceki üç saniye ve kapandıktan sonraki beş saniye alınmaz. */
    fun soruAcildi() { if (haric == Long.MAX_VALUE) return; haric = Long.MAX_VALUE; val k = min(ONCE, n - (capalar.maxOfOrNull { it.s } ?: 0)); if (k > 0) akis.geriAl(k); ara = true }
    fun soruKapandi(t: Long) { haric = t + SONRA }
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

    /** Kullanıcının sözü. Yanıt, sorulan pencereye aittir. */
    fun yanit(b: Int, s: Int, dagilma: Boolean) { capalar.removeAll { it.b < s && it.s > b }; capalar.add(Capa(b.coerceIn(0, n), s.coerceIn(0, n), dagilma)); hesapla() }

    /**
     * Bütün satırları önceki ve sonraki satırlarla birlikte yeniden değerlendirir. Doğrusal zamanlıdır: iki saatlik kayıt bile birkaç
     * milisaniyedir. Ardışık satırların kanıtı birbirinin tekrarıdır, bu yüzden ağırlığı motordaki gibi küçüktür.
     */
    fun hesapla() {
        val m = n; val e = FloatArray(m); val (oa, ob) = ayar(ortak)
        for (i in 0 until m) e[i] = (if (ortak[i].isNaN()) 0f else (oa * ortak[i] + ob) * AGIRLIK) + tek[Yontem.FOTO][i].let { if (it.isNaN()) 0f else it * AGIRLIK_FOTO }
        for (c in capalar) for (i in c.b until c.s) e[i] = if (c.dagilma) SABIT else -SABIT
        p = yumusat(e, m)
        for (k in 0 until Yontem.ADET) { val a = if (k == Yontem.FOTO) AGIRLIK_FOTO else AGIRLIK; val (ka, kb) = if (k == Yontem.FOTO) 1f to 0f else ayar(tek[k]); for (i in 0 until m) e[i] = tek[k][i].let { if (it.isNaN()) 0f else (ka * it + kb) * a }; pTek[k] = yumusat(e, m) }
    }

    /**
     * Kullanıcının bu oturumdaki yanıtlarından, bir yöntemin eğimi ve kayması. Yeni bir günde model hep aynı yöne kayabilir; yanıtlar bunu
     * gösterince bütün oturum yeniden değerlendirilir. Az yanıtta eğim bire, kayma sıfıra yakın kalır. Yanıtla ters düşen yöntemin sözü söner.
     */
    private fun ayar(l: FloatArray): Pair<Float, Float> {
        val x = ArrayList<Float>(); val y = ArrayList<Float>()
        for (c in capalar) { var t = 0f; var m = 0; for (i in c.b until min(c.s, n)) if (!l[i].isNaN()) { t += l[i]; m++ }; if (m >= 20) { x.add(t / m); y.add(if (c.dagilma) 0.95f else 0.05f) } }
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

    /** Yanıtın eğitime giden satırları: sorulan an ve hemen öncesi, bir dakika. Kopukluğun öncesi başka bir andır, alınmaz. */
    fun yanitAraligi(b: Int): Pair<Int, Int> { var x = b; while (x > 0 && x > b - ONCESI && !akis.kopuk[x]) x--; return x to b + Akis.PENCERE }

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
        private const val ONCE = 15; private const val SONRA = 5_000L
        /** Üç saat. */
        const val EN_COK = 54_000

        /**
         * Etiketli fotoğraflardan bu kareye kanıt. En yakın odak ve dağılma fotoğraflarının uzaklıkları karşılaştırılır; ikisi de uzaksa NaN.
         * Çalışma yerine bakan odak fotoğrafı zayıf sayılır: çalışır gibi dalma da öyle görünür.
         */
        fun fotoKaniti(fotolar: List<Pair<FloatArray, Boolean>>, z: FloatArray): Float {
            var o = Float.MAX_VALUE; var d = Float.MAX_VALUE
            for ((f, dagilma) in fotolar) { val u = Kare.uzaklik2(f, z); if (dagilma) { if (u < d) d = u } else if (u < o) o = u }
            if (min(o, d) > Ileri.GRUP2) return Float.NaN
            val f = ((min(o, 12f) - min(d, 12f)) / 2f).coerceIn(-2f, 2f)
            return if (f < 0) f * 0.5f else f
        }
    }
}

/**
 * Serbest eğitimin soru düzeni. Kararsız kalınan an, kullanıcı uygunsa birkaç dakikada bir sorulur. Uygun değilse, süresi dolarsa ya da
 * kapatılırsa biriker. Kullanıcı herhangi bir soruyu yanıtladığı anda birikenler arka arkaya gelir; kapatınca kalanlar yine bekler.
 *
 * Arada gelen yanıtlar bekleyen bir anın etiketini kesinleştirdiyse o soru düşer. Görüntüler yalnız burada, bellekte durur.
 */
class SerbestSorular(val s: Serbest) {
    class Soru(val b: Int, val z: Long, val resimler: List<ByteArray>) { internal var kapandi = 0 }

    var acik: Soru? = null; private set
    var bitti = false; private set
    var ozet = Serbest.Ozet(0, 0, 0); private set
    var yanit = 0; private set
    private val kuyruk = ArrayList<Soru>(); private val sorulan = ArrayList<Int>()
    private var acikAni = 0L; private var sonSoru = 0L; private var sonHesap = 0L
    val bekleyen: Int get() = kuyruk.size
    /** Kayıt da sorular da bitti. */
    val tamam: Boolean get() = bitti && acik == null && kuyruk.isEmpty()

    private fun ac(q: Soru, t: Long) { acik = q; acikAni = t; s.soruAcildi() }
    private fun kapat(t: Long) { acik = null; s.soruKapandi(t) }
    /** Yeniden kuyruğa. Üçüncü kez kapanan soru bir daha gelmez. */
    private fun ertele(q: Soru) { if (++q.kapandi < EN_COK_KAPANMA) kuyruk.add(q) }
    private fun siradaki(t: Long): Boolean { while (kuyruk.isNotEmpty()) { val q = kuyruk.removeAt(0); if (s.etiket(q.b).durum == Serbest.Durum.BELIRSIZ) { ac(q, t); return true } }; return false }
    private fun yeni(adet: Int, resim: (Int) -> List<ByteArray>): List<Soru> = s.sorulacaklar(sorulan, adet) { resim(it).isNotEmpty() }.map { b -> sorulan.add(b); Soru(b, s.z(b + Akis.PENCERE - 1), resim(b)) }

    /** Saniyede bir. uygun: kullanıcı ekranı görüyor ve başka soru yok. true: yeni soru açıldı. */
    fun tik(t: Long, uygun: Boolean, resim: (Int) -> List<ByteArray>): Boolean {
        acik?.let { q -> if (!bitti && t - acikAni > SURE) { ertele(q); kapat(t) }; return false }
        if (bitti) return false
        if (t - sonHesap >= HESAP_ARASI) { sonHesap = t; s.hesapla(); ozet = s.ozet() }
        if (s.sureMs < ILK || t - sonSoru < SORU_ARASI) return false
        val q = yeni(1, resim).firstOrNull() ?: return false
        sonSoru = t
        if (uygun) { ac(q, t); return true }
        if (kuyruk.size < EN_COK_BEKLEYEN) kuyruk.add(q)
        return false
    }

    /** Kullanıcı başka bir soruyu yanıtladı ya da birikenleri istedi: birikenler gelir. */
    fun uygunAn(t: Long): Boolean { if (acik != null || kuyruk.isEmpty()) return false; s.hesapla(); return siradaki(t) }

    /** etiket: Etiket numarası, YOK: kapat. Dönüş: yanıtlanan soru. Yanıt verildiyse sıradaki hemen açılır. */
    fun yanitla(t: Long, etiket: Int): Soru? {
        val q = acik ?: return null
        if (etiket == Etiket.YOK) { ertele(q); kapat(t); return null }
        acik = null; yanit++; sonSoru = t
        if (etiket == Etiket.KISMEN) s.hesapla() else s.yanit(q.b, q.b + Akis.PENCERE, etiket == Etiket.DAGILMA)
        ozet = s.ozet()
        if (!siradaki(t)) kapat(t)
        return q
    }

    /** Kayıt biter. Kararsız anların en öğreticileri kuyruğa eklenir ve sorular başlar. */
    fun bitir(t: Long, resim: (Int) -> List<ByteArray>) {
        if (bitti) return
        bitti = true; s.hesapla(); ozet = s.ozet()
        kuyruk.addAll(yeni((SON_SORU - kuyruk.size - if (acik != null) 1 else 0).coerceAtLeast(0), resim))
        if (acik == null) siradaki(t)
    }

    /** Kalan sorular bırakılır. */
    fun birak() { acik = null; kuyruk.clear(); bitti = true }

    companion object {
        /** Soru bu kadar süre yanıt bekler, sonra birikenlere katılır. */
        const val SURE = 45_000L
        const val SORU_ARASI = 150_000L; const val ILK = 240_000L
        private const val HESAP_ARASI = 10_000L; private const val EN_COK_KAPANMA = 3
        const val EN_COK_BEKLEYEN = 24; const val SON_SORU = 12
    }
}

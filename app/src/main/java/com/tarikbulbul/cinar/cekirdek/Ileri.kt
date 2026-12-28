package com.tarikbulbul.cinar.cekirdek

import java.util.BitSet
import kotlin.math.max

/**
 * İleri eğitim: kullanıcının başlattığı bir saatlik bölüm.
 *
 * 1. CALISMA, 50 dakika. Görülen her şey odaklanmış davranıştır, ön kabul budur. Saniyede beş satır, akışa tam olarak
 *    yazılır; hareket modeli bunun tamamından öğrenir. Ayrıca kareler gruplanır: grup gerçek bir karedir, ortalama alınmaz.
 *    İlk dakikaları kalibrasyondur: tabletin yeri birkaç kez hafifçe değiştirilir, her yerde bir dakika çalışılır.
 *    İstek ekrandayken ve tablet taşınırken ölçüm durur, hiçbir şey yazılmaz.
 * 2. HAZIR. Uyarı verilir, kullanıcı hazır olunca geçilir. Aradaki süre eğitime girmez.
 * 3. KOTU, 10 dakika. Kullanıcı dilediği gibi dağılır, türlerini program kümeler. Kayıt birer dakikalık dilimlere ayrılır:
 *    bir bölüm dilimden öğrenen model ötekilerde sınanır.
 * 4. ETIKET. İki bölümden seçilen farklı kareler kullanıcıya sorulur.
 * Sonra hesap: kabul edilen her grup tek kareyle temsil edilir. 15 dakikalık duruş ile 25 dakikalık duruş eşittir.
 *
 * bilinen: bu açıda daha önce ileri eğitimle öğrenilen kareler. Benzeri yeniden eklenmez, yalnız eksik tamamlanır.
 */
class Ileri(val hibrit: Boolean, private val bilinen: List<FloatArray> = emptyList(), val akis: Akis = Akis()) {
    enum class Asama { CALISMA, HAZIR, KOTU, ETIKET }

    class Grup(val no: Int, val z: FloatArray, val ilkDk: Int) {
        var sayi = 0
        /** Bunların kaçı bilinen çalışma yerinin içindeydi. */
        var icSayi = 0
        /** Çalışma yerinin dışında geçen, bu grubun da görüldüğü en uzun kesintisiz süre, saniye. */
        var enUzunDis = 0
        /** Görüldüğü dakikalar. */
        val dakika = BitSet()
        /** Kullanıcının etiketi. true: dağılma, null: etiket yok. */
        var etiket: Boolean? = null
        /** Etiketi kullanıcı bu kareye mi verdi, yoksa benzerinden mi geçti. */
        var dogrudan = false
        var soruldu = false
        /** Görüntüsünün alındığı an, akıştaki satır. */
        var satir = -1
    }

    var asama = Asama.CALISMA
        private set
    val gruplar = ArrayList<Grup>()
    val kotuGruplar = ArrayList<Grup>()
    var sureMs = 0L
        private set
    /** Dağılma bölümünün kaçıncı dakikası. */
    var adim = 0
        private set
    private var adimMs = 0L
    private var acik: Akis.Aralik? = null
    val kotuMs: Long get() = adim * ADIM_SURE + adimMs
    /** Düğmeye basılıp dağılmaya geçiliyor, daha kayıt yok. */
    val hazirlik: Boolean get() = asama == Asama.KOTU && hazirMs < HAZIRLIK
    private var hazirMs = 0L
    val kotuBitti: Boolean get() = adim >= ADIM_SAYISI
    private var ara = true
    /** Bu oturumda yazılan ilk satır. */
    private var ilkSatir = akis.n
    /** Önceki ileri eğitimde zaten bilinen kare sayısı. */
    var bilinenSayi = 0
        private set
    private var no = 0
    /** Yarıdan sürdürüldüyse önceki oturumun son grubu. */
    private var ilkNo = 0
    private var haric = 0L
    private var sonSoruMs = 0L
    /** Kalibrasyonda tabletin kaçıncı yeri. 0: başladığı yer, KONUM_SAYISI: yeniden ilk yeri. */
    var konum = 0
        private set
    private var konumBasi = 0L
    /** Tabletin yeri değiştiriliyor. Ölçüm ve kayıt durur. */
    var tasiniyor = false
        private set
    private var hazirAni = -1L
    /** İstek ekranda, "Hazır" bekleniyor. */
    val konumIstegi: Boolean get() = tasiniyor && hazirAni < 0
    /** Tablet kalibrasyon için ilk yerinden kaydırılmış. */
    val konumda: Boolean get() = asama == Asama.CALISMA && konum in 1 until KONUM_SAYISI
    private var konumBitti = false
    /** Yer değiştirildi, kalibrasyon sürüyor. */
    val kalibre: Boolean get() = asama == Asama.CALISMA && konum > 0 && !konumBitti
    val konumVakti: Boolean get() = asama == Asama.CALISMA && !tasiniyor && !konumBitti && sureMs - konumBasi >= KONUM_SURE
    private class Atama(val t: Long, val g: Grup, val yeniDk: Int, val ic: Boolean)
    private val sonAtamalar = ArrayDeque<Atama>()
    // Çalışma yerinin dışına süren bakış
    private var disBasi = -1L; private var disSon = 0L; private val disGruplar = HashSet<Grup>()

    private fun disBitir() { if (disBasi >= 0) { val s = ((disSon - disBasi) / 1000).toInt(); for (g in disGruplar) g.enUzunDis = max(g.enUzunDis, s) }; disBasi = -1; disGruplar.clear() }

    /** Çalışma karesi. disarida: bakış haritasına göre çalışma yerinin dışında. Görüntüsü istenen grup varsa onu döndürür: kare en az üç kez görülmüş, demek ki rastlantı değildir. */
    fun kare(t: Long, z: FloatArray, disarida: Boolean): Grup? {
        if (asama != Asama.CALISMA || tasiniyor || t < haric) return null
        while (sonAtamalar.isNotEmpty() && t - sonAtamalar.first().t > ONCE) sonAtamalar.removeFirst()
        val dk = (sureMs / DAKIKA).toInt()
        // Bir iki karelik içeri düşme, süren bakışı bölmez.
        if (disBasi >= 0 && t - disSon > 1_500) disBitir()
        if (disarida) { if (disBasi < 0) disBasi = t; disSon = t }
        val g = enYakin(gruplar, z) ?: run {
            if (Kare.enYakin2(bilinen, z) <= GRUP2) { bilinenSayi++; return null }
            if (gruplar.size >= EN_COK_GRUP) return null
            Grup(++no, z, dk).also { gruplar.add(it) }
        }
        g.sayi++; if (disarida) disGruplar.add(g) else g.icSayi++
        sonAtamalar.addLast(Atama(t, g, if (g.dakika[dk]) -1 else dk, !disarida)); g.dakika.set(dk)
        return if (g.sayi == RESIM_SAYISI) g.also { it.satir = akis.n } else null
    }

    /** Akışın bir satırı. Çalışma bölümünde görülen hiçbir şey atlanmaz. */
    fun satir(t: Long, v: FloatArray, kopuk: Boolean) {
        if (t < haric || tasiniyor || hazirlik || kotuBitti || asama != Asama.CALISMA && asama != Asama.KOTU) { ara = true; return }
        akis.ekle(v, kopuk || ara); ara = false
        if (asama == Asama.CALISMA) { if (v[Akis.YOK] < 0.5f) sureMs += Akis.ADIM }
        else (acik ?: Akis.Aralik(akis.n - 1, akis.n, true, Ad.ADIM, false).also { acik = it; akis.araliklar.add(it) }).s = akis.n
    }

    /** Dağılma bölümünde geçen süre. Yüz görünmese de ilerler. */
    fun kotuIlerle(dt: Long) {
        if (asama != Asama.KOTU || kotuBitti) return
        if (hazirlik) { hazirMs += dt; return }
        adimMs += dt
        if (adimMs >= ADIM_SURE) { adim++; adimMs = 0; acik = null }
    }

    /** Kullanıcı erken bitirdi. */
    fun kotuBitir(): Boolean { if (asama != Asama.KOTU || kotuMs < EN_AZ_KOTU) return false; adim = ADIM_SAYISI; adimMs = 0; acik = null; return true }

    private fun enYakin(l: List<Grup>, z: FloatArray): Grup? {
        var en = GRUP2; var g: Grup? = null
        for (q in l) { val d = Kare.uzaklik2(q.z, z); if (d <= en) { en = d; g = q } }
        return g
    }

    fun kotuKare(z: FloatArray): Grup? {
        if (asama != Asama.KOTU || hazirlik) return null
        val g = enYakin(kotuGruplar, z) ?: if (kotuGruplar.size >= EN_COK_KOTU) return null else Grup(++no, z, adim).also { kotuGruplar.add(it) }
        g.sayi++
        return if (g.sayi == RESIM_SAYISI) g.also { it.satir = akis.n } else null
    }

    // ---- Kalibrasyon ----

    /** Sıradaki yer istenir. O andan "Hazır" denip eller çekilene kadar hiçbir şey yazılmaz. */
    fun konumIste() {
        if (!konumVakti) return
        if (konum >= KONUM_SAYISI) { konumBitti = true; return }
        konum++; istegiAc()
    }

    private fun istegiAc() { tasiniyor = true; hazirAni = -1; ara = true; disBitir(); sonAtamalar.clear() }

    /** Tablet yerinde. Düğmeden işe dönüş de yazılmaz. */
    fun konumHazir(t: Long) { if (konumIstegi) hazirAni = t + SONRA }

    /** Kalan yerler istenmez. */
    fun konumAtla(t: Long) { if (!konumIstegi) return; konumHazir(t); konumBitti = true }

    /** Taşıma bitti mi. Bittiği anda bir kez true döner, ölçüm yeni yere hizalanarak sürer. */
    fun konumSur(t: Long): Boolean {
        if (!tasiniyor || hazirAni < 0 || t < hazirAni) return false
        tasiniyor = false; hazirAni = -1; konumBasi = sureMs; ara = true
        return true
    }

    /** Bakış bu yerde çalışma alanına oturmadı. Kalan yerler atlanır, tablet ilk yerine istenir. */
    fun konumUymadi(): Boolean {
        if (!konumda || tasiniyor) return false
        konum = KONUM_SAYISI; istegiAc()
        return true
    }

    /** Yeni bir hiza başladı. Sonradan yanlış çıkarsa yalnız bundan sonra yazılanlar düzeltilir. */
    fun hizalandi() { ilkSatir = akis.n; ilkNo = no }

    /** İlk hiza yanlışmış. O hizayla açılan gruplar düzeltilir. */
    fun kaydir(u: Int, dx: Float, dy: Float) {
        for (g in gruplar) if (g.no > ilkNo) Kare.kaydir(g.z, u, dx, dy)
        val x = if (u == Uzay.GOZ) dx else dx / Uzay.BAS_X; val y = if (u == Uzay.GOZ) dy else dy / Uzay.BAS_Y
        akis.kaydir(Akis.GX, -x / 10f, ilkSatir); akis.kaydir(Akis.GY, -y / 10f, ilkSatir); akis.kaydir(Akis.BX, -x / 15f, ilkSatir); akis.kaydir(Akis.BY, -y / 15f, ilkSatir)
    }

    // ---- Soru ----

    /** Soru ekrana geldi. Ekrana bakış ve dokunuş çalışma değildir: öncesi geri alınır, sonrası sayılmaz. */
    fun soruAcildi(t: Long) {
        disBasi = -1; disGruplar.clear()
        for (a in sonAtamalar) { a.g.sayi--; if (a.ic) a.g.icSayi--; if (a.yeniDk >= 0) a.g.dakika.clear(a.yeniDk) }
        sonAtamalar.clear()
        gruplar.removeAll { it.sayi <= 0 }
        akis.geriAl((ONCE / Akis.ADIM).toInt()); ara = true
        haric = Long.MAX_VALUE; sonSoruMs = sureMs
    }

    fun soruKapandi(t: Long) { haric = t + SONRA }

    /** Soru sorma vakti geldi mi. Karışık çalışmada daha sık sorulur. */
    val soruVakti: Boolean get() = asama == Asama.CALISMA && !tasiniyor && konumBitti && sureMs >= ILK_SORU && sureMs - sonSoruMs >= (if (hibrit) SORU_HIBRIT else SORU)

    /** Kullanıcı bir bölümün adını söyledi. b: pencerenin başı. Dağılma bölümündeki an için ad: ADSIZ odak, DAGILMA dağılma. */
    fun adlandir(b: Int, ad: Int) {
        if (b < 0 || b + Akis.PENCERE > akis.n) return
        akis.araliklar.removeAll { it.etiketli && it.b == b }
        val kotuda = akis.araliklar.any { !it.etiketli && it.dagilma && it.b <= b + Akis.PENCERE / 2 && it.s > b + Akis.PENCERE / 2 }
        akis.araliklar.add(Akis.Aralik(b, b + Akis.PENCERE, kotuda && ad == Ad.DAGILMA, ad, true))
    }

    /** Şimdi sorulacak kare: en çok görülen, ama daha tanığı yetmeyen. resimli: görüntüsü eldeki gruplar. */
    fun soru(resimli: Set<Int>): Grup? {
        if (!soruVakti || sureMs - sonSoruMs < KARE_SORU) return null
        val a = gruplar.filter { it.no in resimli && !it.soruldu && it.etiket == null && it.sayi >= 5 }
        return a.filter { !kabul(it) }.maxByOrNull { it.sayi } ?: if (hibrit) a.minByOrNull { it.dakika.cardinality() } else null
    }

    /** Etiket benzer gruplara da geçer. Sonuç, eşleşen kare sayısı. */
    fun etiketle(g: Grup, dagilma: Boolean): Int {
        g.etiket = dagilma; g.dogrudan = true; g.soruldu = true
        var n = g.sayi; val gruplar = if (kotuGruplar.any { it === g }) kotuGruplar else gruplar
        for (q in gruplar) if (q !== g && !q.dogrudan && Kare.uzaklik2(q.z, g.z) < ESLESME2 && gruplar.none { it.dogrudan && it !== g && Kare.uzaklik2(it.z, q.z) < Kare.uzaklik2(g.z, q.z) }) { q.etiket = dagilma; n += q.sayi }
        return n
    }

    // ---- Değerlendirme ----

    /** Komşu gruplarla birlikte görüldüğü ayrı dakika sayısı. */
    private fun tanik(g: Grup): Int { val b = g.dakika.clone() as BitSet; for (q in gruplar) if (q !== g && q.etiket != true && Kare.uzaklik2(q.z, g.z) < KOMSU2) b.or(q.dakika); return b.cardinality() }

    /**
     * Seyrek olması elenme nedeni değildir. Yalnızca bir iki kez, benzeri de olmadan görülen elenir.
     * Çalışma bölümünde görülen her yön odaktır. Tek ayrık durum, çalışma yerinin dışındaki bir yöne dağılırken de
     * bakılmasıdır: o yön kare modelinde ne odak ne dağılma sayılır. Emin olunmayan sorulur.
     */
    fun kabul(g: Grup): Boolean {
        g.etiket?.let { return !it }
        // Dağılma bölümünde de aynı yöne bakıldıysa yön tek başına bir şey söylemez, ayrımı hareket modeli yapar.
        if (g.icSayi * 2 < g.sayi && (g.enUzunDis < DIS_SURE || disPayi(g) < DIS_PAY) && (asama == Asama.CALISMA || kotuGruplar.any { it.sayi >= 3 && Kare.bakisUzakligi2(it.z, g.z) < YON2 })) return false
        val n = g.dakika.cardinality()
        return n >= TANIK || (if (n >= 2) tanik(g) > TANIK else tanik(g) >= TANIK * 2)
    }

    /** Bu yöne, çalışma yerinin dışında bakılan bütün sürenin payı. */
    private fun disPayi(g: Grup): Float = gruplar.sumOf { q -> if (q.etiket != true && Kare.bakisUzakligi2(q.z, g.z) < YON2) q.sayi - q.icSayi else 0 }.toFloat() / gruplar.sumOf { it.sayi }.coerceAtLeast(1)

    val yeterli: Boolean get() = sureMs >= EN_AZ_SURE

    /**
     * Son etiketleme: çalışma bölümünden tanığı yetmeyenler ve birbirine en uzak duruşlar, dağılma bölümünden çalışmaya en çok
     * benzeyenler. Sıra rastgeledir, hangi bölümden geldiği belli olmaz.
     */
    fun etiketListesi(resimli: Set<Int>, n: Int = 18): List<Grup> {
        val a = gruplar.filter { it.no in resimli && !it.soruldu && it.etiket == null }
        val (k, s) = a.partition { kabul(it) }; val nk = n / 3
        val l = ArrayList<Grup>()
        for (g in s.sortedByDescending { it.sayi }) if (l.size < n / 3 && l.none { Kare.uzaklik2(it.z, g.z) < ESLESME2 }) l.add(g)
        while (l.size < n - nk) l.add(k.filter { it !in l }.maxByOrNull { g -> l.minOfOrNull { Kare.uzaklik2(it.z, g.z) } ?: g.sayi.toFloat() } ?: break)
        for (g in kotuGruplar.filter { it.no in resimli && it.etiket == null }.sortedBy { q -> gruplar.minOfOrNull { Kare.uzaklik2(it.z, q.z) } ?: 0f }) if (l.size < n && l.none { Kare.uzaklik2(it.z, g.z) < ESLESME2 }) l.add(g)
        return l.shuffled()
    }

    /** Çalışma bölümü bitti. Kullanıcı hazır olana kadar hiçbir şey yazılmaz. */
    fun hazirla() { if (asama == Asama.CALISMA) { tasiniyor = false; konumBitti = true; asama = Asama.HAZIR; ara = true; haric = 0L } }
    fun kotuye() { if (asama == Asama.HAZIR) { asama = Asama.KOTU; hazirMs = 0; adimMs = 0; acik = null; ara = true } }
    fun etikete() { if (asama == Asama.KOTU || asama == Asama.HAZIR && kotuBitti) { asama = Asama.ETIKET; acik = null } }

    /** Kare etiketleri akışa da geçer: etiketlenen anın 24 saniyesi. */
    fun etiketleriYaz() {
        for (g in gruplar + kotuGruplar) if (g.dogrudan && g.satir >= 0) {
            val kotuda = kotuGruplar.any { it === g }; if (kotuda == (g.etiket == true)) continue
            val b = (g.satir - Akis.PENCERE / 2).coerceIn(0, maxOf(0, akis.n - Akis.PENCERE))
            if (akis.araliklar.none { it.etiketli && it.b == b }) akis.araliklar.add(Akis.Aralik(b, b + Akis.PENCERE, false, if (kotuda) Ad.ADSIZ else Ad.DAGILMA, true))
        }
    }

    /** Kalıcı eğitime girecek örnekler. Aynı beş dakikada ilk görülenler bir aradadır, sınama bu bölümlerle yapılır. */
    fun bloklar(t: Long): List<Blok> {
        etiketleriYaz()
        val iyi = gruplar.filter { kabul(it) } + kotuGruplar.filter { it.etiket == false }
        val secilen = seyrelt(iyi, EN_COK_IYI)
        fun blok(tur: Blok.Tur, l: List<Grup>, emin: Boolean = false) = Blok(tur, 0, null, null, null, null, null, null, emin, son = t, kareler = l.map { it.z })
        val dogrudan = (gruplar + kotuGruplar).filter { it.dogrudan }
        // Dağılma bölümünde de ara ara işe bakılır. Olağan çalışmaya benzeyen kare olumsuz örnek olamaz.
        val kotu = gruplar.filter { it.etiket == true && !it.dogrudan } + kotuGruplar.filter { q -> q.sayi >= 2 && q.etiket != false && !q.dogrudan && iyi.none { Kare.uzaklik2(it.z, q.z) <= GRUP2 } }
        return secilen.filter { !it.dogrudan }.groupBy { it.ilkDk / 5 }.values.map { blok(Blok.Tur.ILERI, it) } +
            seyrelt(kotu, EN_COK_KOTU).groupBy { it.ilkDk % 5 }.values.map { blok(Blok.Tur.ILERI_KOTU, it) } +
            dogrudan.map { blok(if (it.etiket == true) Blok.Tur.FOTO_KOTU else Blok.Tur.FOTO_IYI, listOf(it), true) }
    }

    /** Sığmayınca en çok benzeyenlerden biri çıkar, çeşitlilik kalır. */
    private fun seyrelt(l: List<Grup>, n: Int): List<Grup> {
        if (l.size <= n) return l
        val s = arrayListOf(l.maxByOrNull { it.sayi }!!); val d = FloatArray(l.size) { Kare.uzaklik2(l[it].z, s[0].z) }
        while (s.size < n) { val i = d.indices.maxByOrNull { d[it] }!!; s.add(l[i]); for (k in d.indices) d[k] = minOf(d[k], Kare.uzaklik2(l[k].z, l[i].z)) }
        return s
    }

    // ---- Yarıda kalırsa ----

    fun yaz(): String = buildString {
        append("3 ").append(if (hibrit) 1 else 0).append(' ').append(sureMs).append(' ').append(bilinenSayi).append(' ').append(no).append(' ').append(asama.ordinal).append(' ').append(adim).append(' ').append(akis.n)
            // İstek yanıtlanmadan kapandıysa aynı yer yeniden istenir. -1: kalibrasyon bitti.
            .append(' ').append(if (konumBitti) -1 else if (konumIstegi) konum - 1 else konum)
        for ((l, on) in listOf(gruplar to "", kotuGruplar to "k")) for (g in l) append('\n').append(on).append(g.no).append(' ').append(g.ilkDk).append(' ').append(g.sayi).append(',').append(g.icSayi).append(',').append(g.enUzunDis).append(',').append(g.satir).append(' ').append(when (g.etiket) { null -> 0; true -> 2; else -> 1 }).append(' ').append(if (g.dogrudan) 1 else 0).append(' ').append(if (g.soruldu) 1 else 0)
            .append(' ').append(g.dakika.toLongArray().joinToString(",") { it.toString(36) }.ifEmpty { "-" }).append(' ').append(Kare.yaz(listOf(g.z)))
    }

    companion object {
        /** Bu uzaklığa kadar iki kare aynı gruptandır. */
        const val GRUP2 = 3f
        private const val ESLESME2 = 4f
        private const val KOMSU2 = 6f
        /** Aynı yön: bakışta yaklaşık 10 derece. */
        private const val YON2 = 4f
        private const val DIS_SURE = 25
        private const val DIS_PAY = 0.05f
        /** Kabul için gereken ayrı dakika. */
        private const val TANIK = 3
        private const val DAKIKA = 60_000L
        private const val RESIM_SAYISI = 3
        private const val ONCE = 3_000L; private const val SONRA = 5_000L
        private const val ILK_SORU = 4 * DAKIKA; private const val SORU = 2 * DAKIKA; private const val SORU_HIBRIT = 90_000L; private const val KARE_SORU = 3 * DAKIKA
        const val HEDEF = 50 * DAKIKA; const val EN_AZ_SURE = 20 * DAKIKA
        /** Kalibrasyon: istenen yer sayısı ve her yerde yazılan süre. Yerlerin adları Merkez'dedir. */
        const val KONUM_SAYISI = 6; const val KONUM_SURE = 60_000L
        /** Dağılma bölümü, birer dakikalık dilimlerle. */
        const val EN_AZ_KOTU = 3 * DAKIKA; const val ADIM_SAYISI = 10; const val ADIM_SURE = 60_000L; const val HAZIRLIK = 5_000L
        private const val EN_COK_GRUP = 2_000; private const val EN_COK_IYI = 600; private const val EN_COK_KOTU = 400

        fun oku(m: String, bilinen: List<FloatArray>, akis: Akis?): Ileri? {
            val s = m.split('\n'); val b = s[0].split(' ').map { it.toLongOrNull() ?: return null }
            if (b.isEmpty() || b.size != (if (b[0] == 3L) 9 else 8) || b[0] !in 2L..3L) return null
            val n = b[7].toInt(); if (akis != null) { if (akis.n < n) return null; akis.geriAl(akis.n - n) }
            val i = Ileri(b[1] == 1L, bilinen, akis ?: Akis()); i.sureMs = b[2]; i.bilinenSayi = b[3].toInt(); i.no = b[4].toInt(); i.ilkNo = i.no; i.sonSoruMs = b[2]
            // Kalibrasyondan önceki sürümün kaydında yer yoktur, kalibrasyonsuz sürer.
            i.konumBasi = i.sureMs; val k = if (b[0] == 3L) b[8].toInt() else -1; i.konumBitti = k < 0; i.konum = k.coerceIn(0, KONUM_SAYISI)
            // Dağılma ya da etiketleme sırasında kapandıysa hazırlık ekranından, kaldığı adımdan sürer.
            i.asama = if (b[5] == Asama.CALISMA.ordinal.toLong()) Asama.CALISMA else Asama.HAZIR; i.adim = b[6].toInt().coerceIn(0, ADIM_SAYISI)
            // Yarım kalan dakikanın satırları atılır.
            i.akis.araliklar.filter { it.dagilma && !it.etiketli }.let { l -> if (l.size > i.adim) i.akis.geriAl(i.akis.n - l.last().b) }
            i.ilkSatir = i.akis.n
            for (k in 1 until s.size) { val kotu = s[k].startsWith("k"); val p = s[k].removePrefix("k").split(' '); if (p.size != 8) return null
                (if (kotu) i.kotuGruplar else i.gruplar).add(Grup(p[0].toIntOrNull() ?: return null, Kare.oku(p[7])?.singleOrNull() ?: return null, p[1].toIntOrNull() ?: return null).also { g ->
                    val q = p[2].split(',').map { it.toIntOrNull() ?: return null }; if (q.size != 4) return null; g.sayi = q[0]; g.icSayi = q[1]; g.enUzunDis = q[2]; g.satir = q[3]; g.etiket = when (p[3]) { "2" -> true; "1" -> false; else -> null }; g.dogrudan = p[4] == "1"; g.soruldu = p[5] == "1"
                    if (p[6] != "-") g.dakika.or(BitSet.valueOf(p[6].split(',').map { it.toLongOrNull(36) ?: return null }.toLongArray()))
                }) }
            return i
        }
    }
}

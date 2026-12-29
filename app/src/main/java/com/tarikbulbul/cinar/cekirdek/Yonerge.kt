package com.tarikbulbul.cinar.cekirdek

import kotlin.random.Random

/** Kullanıcının kısa süre uyduğu yönerge. alan: yalnız bu alanla çalışılan işte verilir. */
class Yonerge(val no: Int, val ad: String, val dagilma: Boolean, val alan: String = "") {
    companion object {
        private const val DEFTER = "Defter"; private const val TABLET = "Tablet"
        val HEPSI = listOf(
            Yonerge(1, "Odaklan", false),
            Yonerge(2, "Kitaba bak", false, DEFTER),
            Yonerge(3, "Yaz", false, DEFTER),
            Yonerge(4, "Notlarına göz at", false, DEFTER),
            Yonerge(5, "Ekrandan oku", false, TABLET),
            Yonerge(6, "Ekranda çalış", false, TABLET),
            Yonerge(7, "Bir soruyu düşün", false),
            Yonerge(8, "Arkana yaslan, çalış", false),
            Yonerge(9, "Öne eğil, çalış", false),
            Yonerge(10, "Başını eline yasla, çalış", false),
            Yonerge(20, "Dağıl", true),
            Yonerge(21, "Pencereye bak", true),
            Yonerge(22, "Telefonuna bak", true),
            Yonerge(23, "Etrafına bak", true),
            Yonerge(24, "Boşluğa dal", true),
            Yonerge(25, "İşine bak, aklın başka yerde olsun", true),
            Yonerge(26, "Kalemle oyna", true),
            Yonerge(27, "Esne, gerin", true),
            Yonerge(28, "Kucağına bak", true),
            Yonerge(29, "Başını masaya koy", true),
        )
        /** Tablet dışındaki her alan elle tutulan bir şeydir: defter, kitap, kâğıt. */
        fun uygun(alanlar: Set<String>) = HEPSI.filter { y -> when (y.alan) { TABLET -> TABLET in alanlar; DEFTER -> alanlar.any { it != TABLET }; else -> true } }
    }
}

/** Bir yönergenin süresi. b, s: akıştaki satırları. */
class YonergeAdimi(val yonerge: Yonerge, val sure: Long) { var b = -1; var s = -1 }

/** Aynı sınıftan arka arkaya yönergeler. Etiket bütününe aittir: 24 saniyelik pencere tek yönergeden uzundur. */
class YonergeBlok(val adimlar: List<YonergeAdimi>) {
    enum class Gordu { SORULMADI, GORDU, GEC, GORMEDI, YANITSIZ }
    val dagilma get() = adimlar[0].yonerge.dagilma
    var b = -1; var s = -1
    var gordu = Gordu.SORULMADI
    /** Kullanıcının bu bölüm için söylediği, [Etiket] numarası. */
    var soz = Etiket.YOK
    /** Gruplamanın sonucu. ayrilik: 0'dan büyükse öteki sınıfa daha yakın. uzaklik: kendi sınıfının ortancasına oranla. */
    var aykiri = false; internal set
    var ayrilik = 0f; internal set
    var uzaklik = 1f; internal set

    /** Gruplamada karşılaştırılan etiket: kullanıcının sözü, yoksa görülmediği söylenmemiş yönerge. */
    internal val aday: Boolean? get() = when (soz) { Etiket.ODAK -> false; Etiket.DAGILMA -> true; Etiket.KISMEN -> null; else -> if (gordu == Gordu.GORMEDI) null else dagilma }
    /** Kesinleşmiş etiket. null: kararsız ya da kısmen. */
    val etiket: Boolean? get() = if (soz == Etiket.YOK && (aykiri || gordu == Gordu.YANITSIZ)) null else aday
    val sorulmali get() = soz == Etiket.YOK && etiket == null && s - b >= Akis.PENCERE
}

/**
 * Serbest eğitimin akışı, iki evre.
 *
 * Tanıma: yönerge turları arka arkaya gelir, her bölümden sonra kullanıcıya danışılır. Program odağı ve dağılmayı görmediği
 * bölümlerde ayırabilene kadar sürer ([Serbest.taniyor]); en az iki, en çok üç tur. Bu iş ve açıda eski eğitim varsa bir tur yeter:
 * o günün ayarıdır.
 *
 * Salıverme: kullanıcı kendi hâlindedir. Arada iki bölümlük kısa bir tur, az örnek toplanan davranışlardan. Serbest süre her seferinde
 * uzar; kullanıcının yanıtları programı yalanlıyorsa yeniden kısalır ve daha sık danışılır ([SerbestSorular.guven]).
 *
 * Yönergeler dengelidir: az veri toplanan önce gelir, uygulanamayan yinelenir. Süreler her seferinde değişir, kullanıcı ezberlemez.
 */
class SerbestAkisi(val s: Serbest, alanlar: Set<String>, tohum: Long, /** Bu iş ve açıda daha önce eğitim yapılmış. */ private val biliyor: Boolean = false,
                   /** Soruları seçen etiketçiler. */ secici: SoruSecici? = null, /** Bugüne dek örneği az toplanan yönergelerin numaraları, en gereklisi başta. */ private val eksik: List<Int> = emptyList()) {
    enum class Asama { SERBEST, YONERGE, GORDUN, NE }

    val sorular = SerbestSorular(s, secici)
    var asama = Asama.SERBEST; private set
    var blok: YonergeBlok? = null; private set
    /** Verilen yönergelerin sayısı: ekran, yenisini bundan anlar. */
    var sira = 0; private set
    private val r = Random(tohum); private val liste = Yonerge.uygun(alanlar)
    private var adimNo = 0; private var ani = 0L; private var serbestBitis = 0L
    private val tur = ArrayDeque<YonergeBlok>(); var turNo = 0; private set
    private var yanitlandi = false
    /** Tanıma evresi: program kullanıcıyı yönergelerle öğreniyor. */
    var tanimada = true; private set
    /** Tanımada biten ve planlanan bölüm sayısı. */
    val tanimaBolum: Int get() = minOf(turNo * TANIMA_BLOK + (if (turda) TANIMA_BLOK - tur.size - 1 else 0), tanimaHedef)
    val tanimaHedef: Int get() = TANIMA_BLOK * maxOf(if (biliyor) 1 else TANIMA_EN_AZ, turNo + if (turda) 1 else 0)
    private var salma = 0
    /** Yönerge başına toplanan satır, kaç kez verildiği, görüldüğü söylenenler. */
    private val toplanan = HashMap<Int, Int>(); private val verildi = HashMap<Int, Int>(); private val dogrulandi = HashSet<Int>()

    val adim: YonergeAdimi? get() = if (asama == Asama.YONERGE) blok?.adimlar?.getOrNull(adimNo) else null
    fun kalan(t: Long): Long = adim?.let { (it.sure - (t - ani)).coerceAtLeast(0) } ?: 0L
    /** Yönerge turu sürüyor: yapılanlar gösteridir, ölçüm sayılmaz. */
    val turda: Boolean get() = asama != Asama.SERBEST

    private fun sec(dagilma: Boolean, haric: Set<Int>): Yonerge {
        val a = liste.filter { it.dagilma == dagilma && it.no !in haric }
        // Az toplanan önce, eski oturumlarda da az görülen onların da önünde. Eşitlikte sıra rastgeledir.
        val once = eksik.filter { e -> a.any { it.no == e } }.take(EKSIK)
        return a.minByOrNull { (if (it.no in once) -EKSIK_PAY else 0f) + (toplanan[it.no] ?: 0) / 150f + (verildi[it.no] ?: 0) * 0.5f + r.nextFloat() * 1.2f }!!
    }

    private fun turKur() {
        val haric = HashSet<Int>()
        // Kısa turda sıra rastgeledir, kullanıcı hangisinin geleceğini bilmez.
        val ters = !tanimada && r.nextBoolean()
        for (k in 0 until if (tanimada) TANIMA_BLOK else SALMA_BLOK) { val d = (k % 2 == 1) != ters
            var top = 0L; val l = ArrayList<YonergeAdimi>(); val hedef = (if (d) 30 + r.nextInt(31) else 30 + r.nextInt(46)) * 1000L
            while (top < hedef) { val sure = (15 + r.nextInt(4) * 5) * 1000L
                val y = if (l.isEmpty() && turNo == 0 && k < 2) liste.first { it.dagilma == d } else sec(d, haric)
                haric.add(y.no); l.add(YonergeAdimi(y, if (hedef - top - sure < 10_000L) maxOf(sure, hedef - top) else sure)); top += l.last().sure }
            tur.addLast(YonergeBlok(l)) }
    }

    private fun ver(t: Long) { asama = Asama.YONERGE; ani = t; sira++; blok!!.adimlar[adimNo].let { verildi.merge(it.yonerge.no, 1, Int::plus); it.b = s.n } }
    private fun siradakiBlok(t: Long): Boolean {
        sorular.tazele()
        val q = tur.removeFirstOrNull()
        if (q == null) { asama = Asama.SERBEST; blok = null; turNo++
            if (tanimada && (turNo >= TANIMA_EN_COK || turNo >= (if (biliyor) 1 else TANIMA_EN_AZ) && (biliyor || s.taniyor()))) tanimada = false
            serbestBitis = t + if (tanimada) TANIMA_ARASI else serbestSure()
            // Kullanıcı tur içinde soru yanıtladı: birikenler tur bitince arkasından gelir.
            if (yanitlandi) { yanitlandi = false; return sorular.uygunAn(t) }
            return false }
        blok = q; adimNo = 0; ver(t); return true
    }

    /** Sonraki kısa tura kadar serbest süre. Program isabetliyse her seferinde uzar, yanılıyorsa başa döner. */
    private fun serbestSure(): Long { if (sorular.guven < 0.6f) salma = 0
        val k = (SERBEST_ILK * Math.pow(1.5, salma.toDouble())).toLong().coerceAtMost(SERBEST_EN_COK); salma++; return k + r.nextInt(60) * 1000L }

    private fun bolumBitti(t: Long): Boolean {
        val q = blok!!; q.s = s.n
        if (q.b < 0 || q.s - q.b < Akis.PENCERE) return siradakiBlok(t)      // yüz görünmedi ya da satır yetmedi
        s.bloklar.add(q); s.hesapla()
        val yeni = q.adimlar.any { it.yonerge.no !in dogrulandi }
        if (tanimada || q.aykiri || yeni && r.nextFloat() < 0.6f || r.nextFloat() < SORU_PAY) { asama = Asama.GORDUN; ani = t; s.soruAcildi(); return true }
        say(q); return siradakiBlok(t)
    }
    private fun say(q: YonergeBlok) { if (q.etiket == q.dagilma) for (a in q.adimlar) toplanan.merge(a.yonerge.no, (minOf(a.s, q.s) - maxOf(a.b, q.b)).coerceAtLeast(0), Int::plus) }

    /**
     * Saniyede bir. uygun: ekran açık, kullanıcı masada, yönergeyi görebilir. soruUygun: görüntülü soru da gösterilebilir.
     * true: ekranda yeni bir şey var.
     */
    fun tik(t: Long, uygun: Boolean, soruUygun: Boolean, resim: (Int) -> List<ByteArray>): Boolean {
        if (sorular.bitti) return false
        if (serbestBitis == 0L) serbestBitis = t + ILK_BEKLEME
        if (!uygun && asama == Asama.YONERGE) { birak(t); return false }
        when (asama) {
            Asama.YONERGE -> { val q = blok!!
                if (q.b < 0 && t - ani >= TEPKI) q.b = s.n
                if (t - ani < q.adimlar[adimNo].sure) return false
                q.adimlar[adimNo].s = s.n
                if (++adimNo < q.adimlar.size) { ver(t); return true }
                adimNo--; return bolumBitti(t) }
            Asama.GORDUN, Asama.NE -> {
                if (uygun && t - ani < SORU_SURE) return false
                if (asama == Asama.GORDUN) blok!!.gordu = YonergeBlok.Gordu.YANITSIZ
                s.soruKapandi(t - Serbest.SONRA); return siradakiBlok(t) }
            Asama.SERBEST -> {
                if (sorular.acik != null) serbestBitis = maxOf(serbestBitis, t + SORU_SONRASI)
                if (uygun && sorular.acik == null && t >= serbestBitis) { turKur(); return siradakiBlok(t) }
                return sorular.tik(t, soruUygun, !tanimada, resim) }
        }
    }

    /** Tur yarıda kaldı: ekran kapandı ya da masadan kalkıldı. Süren bölüm sayılmaz. */
    private fun birak(t: Long) { blok = null; tur.clear(); asama = Asama.SERBEST; serbestBitis = t + SORU_SONRASI }

    /** "Uyarıyı gördün mü?" yanıtı. Görülmediyse ne yapıldığı sorulur. */
    fun gordu(t: Long, y: YonergeBlok.Gordu) {
        if (asama != Asama.GORDUN) return
        val q = blok!!; q.gordu = y; if (y != YonergeBlok.Gordu.YANITSIZ) { yanitlandi = true; sorular.yanit++ }
        if (y == YonergeBlok.Gordu.GORMEDI) { asama = Asama.NE; ani = t; return }
        if (y == YonergeBlok.Gordu.GEC) q.b = (q.b + q.s) / 2
        else if (y == YonergeBlok.Gordu.GORDU) q.adimlar.forEach { dogrulandi.add(it.yonerge.no) }
        s.hesapla(); say(q); s.soruKapandi(t - Serbest.SONRA); siradakiBlok(t)
    }

    /** "Ne yapıyordun?" yanıtı. YOK: geç, sonra yeniden sorulur. */
    fun neYapiyordu(t: Long, etiket: Int) {
        if (asama != Asama.NE) return
        blok!!.soz = etiket; if (etiket != Etiket.YOK) sorular.yanit++
        s.hesapla(); s.soruKapandi(t - Serbest.SONRA); siradakiBlok(t)
    }

    /** Kayıt biter. Süren bölüm sayılmaz, kararsız kalanlar sorulur. */
    fun bitir(t: Long, resim: (Int) -> List<ByteArray>) {
        if (asama == Asama.GORDUN) blok!!.gordu = YonergeBlok.Gordu.YANITSIZ
        if (turda) birak(t)
        sorular.bitir(t, resim)
    }

    companion object {
        /** Yönergeyi görüp uygulamaya kadar geçen süre etiketlenmez. */
        const val TEPKI = 3_000L
        const val SORU_SURE = 25_000L
        /** Tanıma: turdaki bölüm, en az ve en çok tur, turların arası. */
        const val TANIMA_BLOK = 4; const val TANIMA_EN_AZ = 2; const val TANIMA_EN_COK = 3; private const val TANIMA_ARASI = 15_000L
        /** Salıverme: kısa turdaki bölüm, ilk ve en uzun serbest süre. */
        const val SALMA_BLOK = 2; private const val EKSIK = 3; private const val EKSIK_PAY = 0.8f; const val SERBEST_ILK = 180_000L; const val SERBEST_EN_COK = 900_000L
        private const val ILK_BEKLEME = 6_000L; private const val SORU_SONRASI = 40_000L; private const val SORU_PAY = 0.25f
    }
}

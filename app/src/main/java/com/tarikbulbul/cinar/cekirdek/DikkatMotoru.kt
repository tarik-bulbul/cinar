package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Evre { KAPALI, OGRENIYOR, OLCUYOR, OLCEMIYOR }

/** ILK: işin ilk alanı. TAZELE: bilinen alanların bugünkü yeri. EKLE: yeni bir alan. */
enum class Ogrenme { ILK, TAZELE, EKLE }

/** Sıra veritabanında saklanır, yenisi sona eklenir. */
enum class Neden { USTTE, YANDA, ALTTA, GECIS, YORGUN, TELEFON, DONUK, UYGULAMA, SABIT }

class AlanAdi(val id: Int, val ad: String)

class DikkatAyari(
    val ogrenmeMs: Long = 600_000L,
    val duyarlilik: Int = 1,          // 0 az, 1 orta, 2 çok
    val telefon: Boolean = true,
    val yakinlik: Boolean = true,
    // Sağlıklı odak koşulları. 0: duyarlılığa göre kendiliğinden.
    val bakisSn: Int = 0,             // başka yere bakma payı
    val dusunmeSn: Int = 0,           // düşünürken yukarı bakma payı
    val sabirSn: Int = 0,             // uyarıdan önce 5 dakikada birikmesi gereken dalgın süre
)

/** Bir dakikanın özeti. puan 0-100, ölçülmediyse -1. */
class DakikaOzeti(val z: Long, val puan: Int, val odakSn: Int, val neden: Int)

/**
 * Göz takibinin beyni.
 *
 * 1. Öğrenme: kişinin çalışırken baktığı alanları ve olağan göz davranışını öğrenir. O oturumda ilk dakikaların
 *    payı %75, kalıcı kaydın payı %25'tir. Kalıcı kayıt ise her oturumda yalnızca %25 yenilenir.
 * 2. Ölçme: her saniye belirtileri çıkarır, modele sorar.
 * 3. Gizli Markov süzgeci: odakta / dalgın. Tek tük belirti durumu değiştirmez.
 * 4. Ortalama: uyarı kararı tek bir ana değil, son 5 dakikada biriken dalgın süreye bakar.
 * 5. Göz görünmüyorsa (yandan görünüş, tablet kenarda) başın yönü aynı yoldan izlenir.
 * 6. Uyum: oturuş değişince ya da aradan dönünce ölçüm kısa süre durur, alanlar yeni duruşa hizalanır.
 */
class DikkatMotoru(
    val model: OdakModeli,
    var ayar: DikkatAyari,
    private val bildir: (Olay) -> Unit,
) {
    sealed class Olay {
        /** ornekler: öğrenme süresindeki odaklı hâlin belirtileri. Model bunları "odaktaydı" örneği sayar. */
        class Ogrendi(val zayif: Boolean, val ornekler: List<FloatArray>, val ad: String, val tur: Ogrenme) : Olay()
        class Siradaki(val ad: String) : Olay()
        class AlanAyni(val ad: String) : Olay()
        class Dagildi(val neden: Neden, val belirtiler: FloatArray) : Olay()
        class Toparlandi(val sure: Long) : Olay()
        /** Oturuş değişti, yeni bakış yeri geçici olarak kabul edildi. */
        object YeniYer : Olay()
        object Uyum : Olay()
        /** Bilinçli eğitim bitti. dusunmeSn: düşünme senaryosunda ölçülen pay, yoksa 0. */
        class Egitildi(val senaryo: Senaryo, val ornekler: List<FloatArray>, val dusunmeSn: Int, val yeniAlan: Alan?) : Olay()
        object Yorgun : Olay()
        object Yakin : Olay()
    }

    var evre = Evre.KAPALI
        private set
    var tur = Ogrenme.ILK
        private set
    var hedef = AlanAdi(1, "Tablet")
        private set
    /** Bu oturumda kullanılan haritalar. */
    var alanlar: List<Alan> = emptyList()
        private set
    /** Saklanacak haritalar. Tek oturum bunları az değiştirir. */
    var kalici: List<Alan> = emptyList()
        private set
    private var yerler: List<Yerlesim> = emptyList()
    /** Şimdiki kamera açısı. 0: yeni, henüz kaydedilmedi. */
    var yer = 0
        private set
    val yerGovde: Float get() = if (govde.isNaN()) 0f else govde
    private var adlar: List<AlanAdi> = emptyList()
    private var geciciYerlesim = false
    var egitim: Senaryo? = null
        private set
    private var egitimSn = 0
    val egitimOrani: Float get() = if (egitim == null) 0f else egitimSn.toFloat() / EGITIM_SN
    private val egitimHam = ArrayList<FloatArray>(); private val egitimSure = ArrayList<Long>(); private var sonDisariSure = 0L
    var kume: AlanKumesi? = null
        private set
    private var gecici: List<Alan> = emptyList()
    /** Bu oturuşta hizası bilinen uzaylar: göz, baş. */
    private val etkin = booleanArrayOf(true, true)
    private val kx = FloatArray(2); private val ky = FloatArray(2)
    private val kuyruk = ArrayDeque<AlanAdi>()

    var dalgin = 0.05f                 // dalgın olma olasılığı
        private set
    /** Son 5 dakikanın ortalaması. */
    var puan = -1
        private set
    var anlikPuan = -1
        private set
    var odakta = true
        private set
    var sonBelirtiler = FloatArray(OdakModeli.ADET)
        private set
    var sonBakis: Bakis? = null
        private set
    /** Son ölçüm hangi uzaydan geldi: 0 göz, 1 baş, -1 yok. */
    var kip = -1
        private set
    fun kayX(u: Int) = kx[u]
    fun kayY(u: Int) = ky[u]
    fun etkinMi(u: Int) = etkin[u]
    val konum: Konum get() = belirtiler?.konum ?: Konum.ICERIDE
    val uyumda: Boolean get() = uyumBasi >= 0

    /** Yersiz uyarı alan kişide sistem daha sabırlı olur. 1-2. */
    var sabir = 1f

    /** Bakış uzun süredir düzenli. Ölçüm seyrekleşebilir. */
    val duzenli: Boolean get() = evre == Evre.OLCUYOR && duzenliSn >= 120

    /** Süren odak aralığının başı. Yoksa -1. */
    var odakBasi = -1L
        private set
    val odaklar = ArrayList<Dilim>()

    private var belirtiler: Belirtiler? = null
    private val gecmis = ArrayList<Kayit>()
    private var gecenMs = 0L
    private var gecerliMs = 0L
    private var sonKare = -1L; private var sonBakisAni = 0L
    private var sonSaniye = -1L
    private var esikUstu = 0; private var esikAlti = 0
    private var yukselisAni = -1L
    /** Dağılmanın başladığı an. Odaktayken -1. */
    var dagilmaAni = -1L
        private set
    private var yorgunSn = 0
    private var yakinSn = 0
    private var duzenliSn = 0; private var icerideSn = 0
    private val sonNoktalar = ArrayDeque<FloatArray>()

    private val pencere = ArrayDeque<Int>()            // son 5 dakikanın saniyelik puanları
    private val kotuler = ArrayDeque<Boolean>()        // o saniyelerde dalgın mıydı

    // Oturuş: yüzün karedeki yeri ve boyu
    private val sonDurus = ArrayDeque<FloatArray>()
    private val durus = arrayOfNulls<FloatArray>(2)     // yüz ve vücut modelinden gelenler ayrı
    private var durusKaynak = 0
    private val sonGovde = ArrayDeque<Float>(); private var govde = Float.NaN
    private var uyumGovde = false
    private var uyumBasi = -1L; private var uyumDenetim = 0L; private var uyumZorunlu = false; private var uyumTelefon = 0
    private var sonUyum = -1_000_000L
    private val uyumOrnek = arrayOf(ArrayList<FloatArray>(), ArrayList<FloatArray>())
    private var uyumIste = false
    private val uzun = arrayOf(ArrayDeque<FloatArray>(), ArrayDeque<FloatArray>())
    private var kareNo = 0; private var hizalamaSn = 0
    private var ortamSn = 0; private var ortamBos = 0

    private class Kayit(val t: Long, val b: Bakis?, val telefon: Boolean)

    private var dkBasi = -1L; private var dkTop = 0f; private var dkN = 0; private var dkOdak = 0
    private val dkNeden = IntArray(Neden.entries.size)

    val ogrenmeOrani: Float
        get() = if (evre == Evre.OGRENIYOR) (gecenMs.toFloat() / ayar.ogrenmeMs).coerceIn(0f, 1f) else 1f

    /** Öğrenmede yüzün görüldüğü sürenin payı. */
    val yuzOrani: Float get() = if (gecenMs < 5000) 1f else gecerliMs.toFloat() / gecenMs

    /** Süren öğrenme şimdi bitirilebilir mi. */
    val bitebilir: Boolean get() = evre == Evre.OGRENIYOR && (tur != Ogrenme.ILK || gecenMs >= EN_AZ_OGRENME)

    // ---- Komutlar ----

    /** adlar: işin bütün alanları. atla: bilinen alanlarla hemen ölçmeye başla. oturum: aynı oturumda daha önce çıkarılmış haritalar. */
    fun basla(yerlesimler: List<Yerlesim>, sonYer: Int, adlar: List<AlanAdi>, atla: Boolean, oturum: List<Alan> = emptyList()) {
        yerler = yerlesimler.filter { it.alanlar.isNotEmpty() }
        this.adlar = adlar
        gecici = emptyList(); geciciYerlesim = false; egitim = null
        kx.fill(0f); ky.fill(0f); etkin.fill(true); govde = Float.NaN; sonGovde.clear()
        kuyruk.clear(); belirtiler = null
        val y = yerler.firstOrNull { it.id == sonYer } ?: yerler.firstOrNull()
        if (y == null) {
            yer = 0; alanlar = emptyList(); kalici = emptyList(); kume = null
            kuyruk.addAll(adlar)
            hedef = kuyruk.removeFirstOrNull() ?: hedef
            ogrenmeyeBasla(Ogrenme.ILK)
            return
        }
        yereGec(y)
        val ayni = oturum.filter { o -> y.id == sonYer && adlar.any { it.id == o.id } }
        if (atla && ayni.isNotEmpty()) { alanlar = ayni + alanlar.filter { a -> ayni.none { it.id == a.id } }; kume = AlanKumesi(alanlar) }
        if (atla) { uyumIste = true; siradaki() } else ogrenmeyeBasla(Ogrenme.TAZELE)
    }

    private fun yereGec(y: Yerlesim) {
        yer = y.id; alanlar = y.alanlar; kalici = y.alanlar
        kuyruk.clear()
        // Bu açıda hiç öğretilmemiş alanlar, ancak başka hiçbir açıda da yoksa sıraya girer.
        kuyruk.addAll(adlar.filter { a -> yerler.none { q -> q.alanlar.any { it.id == a.id } } })
        kume = AlanKumesi(alanlar)
    }

    /** Merkez yeni açıya numara verdi. */
    fun yerAta(id: Int, ad: String) { yer = id; yerler = yerler.filter { it.id != id } + Yerlesim(id, ad, yerGovde, kalici) }

    /** Yeni bakış alanı. Şu an öğrenme sürüyorsa sıraya girer. */
    fun alanEkle(a: AlanAdi) {
        if (evre == Evre.KAPALI) return
        adlar = adlar + a
        if (evre == Evre.OGRENIYOR) { kuyruk.addLast(a); return }
        hedef = a
        ogrenmeyeBasla(if (alanlar.isEmpty()) Ogrenme.ILK else Ogrenme.EKLE)
    }

    fun alanSil(id: Int) {
        kuyruk.removeAll { it.id == id }; adlar = adlar.filter { it.id != id }
        if (alanlar.none { it.id == id }) {
            if (evre == Evre.OGRENIYOR && hedef.id == id && alanlar.isNotEmpty()) siradaki()
            return
        }
        alanlar = alanlar.filter { it.id != id }; kalici = kalici.filter { it.id != id }
        if (evre == Evre.KAPALI) return
        if (alanlar.isEmpty()) { kume = null; belirtiler = null; hedef = kuyruk.removeFirstOrNull() ?: AlanAdi(id, hedef.ad); ogrenmeyeBasla(Ogrenme.ILK) } else kumeKur()
    }

    /** Bu alanı baştan öğren. */
    fun alanYenile(a: AlanAdi) {
        if (evre == Evre.KAPALI) return
        kuyruk.removeAll { it.id == a.id }
        alanlar = alanlar.filter { it.id != a.id }; kalici = kalici.filter { it.id != a.id }
        hedef = a
        if (alanlar.isEmpty()) { kume = null; belirtiler = null; ogrenmeyeBasla(Ogrenme.ILK) } else { kumeKur(); ogrenmeyeBasla(Ogrenme.EKLE) }
    }

    /** Göz ayarı ekranın kenarlarını verdi: [sol, sağ, alt, üst], ham açı. */
    fun ekranKoy(a: AlanAdi, k: FloatArray): Boolean {
        val g = Uzay.GOZ
        val b = Bolge.ekran(k[0] - kx[g], k[1] - kx[g], k[2] - ky[g], k[3] - ky[g], PAY[ayar.duyarlilik]) ?: return false
        etkin[g] = true
        val eski = alanlar.firstOrNull { it.id == a.id }
        val yeni = eski?.degistir(g, b) ?: Alan(a.id, a.ad, b, null, kume?.taban ?: Taban())
        alanlar = if (eski == null) alanlar + yeni else alanlar.map { if (it.id == a.id) yeni else it }
        kalici = if (kalici.none { it.id == a.id }) kalici + yeni else kalici.map { if (it.id == a.id) it.degistir(g, b) else it }
        kuyruk.removeAll { it.id == a.id }
        kumeKur()
        if (evre == Evre.OGRENIYOR) {
            if (tur == Ogrenme.ILK) tur = Ogrenme.TAZELE
            else if (tur == Ogrenme.EKLE && hedef.id == a.id) siradaki()
        } else if (evre == Evre.OLCEMIYOR) olcmeyeGec()
        return true
    }

    /** Süren öğrenmeyi bitir. Yeterli veri varsa sonucu kullanır. */
    fun ogrenmeyiAtla() {
        if (!bitebilir) return
        if (gecenMs >= EN_AZ_OGRENME && gecerliMs >= gecenMs * 0.33f) ogrenmeyiBitir()
        else if (tur == Ogrenme.TAZELE) { uyumIste = true; siradaki() } else siradaki()
    }

    /** Eğitimden gelen hazır alan. */
    fun alanKoy(a: AlanAdi, y: Alan) {
        val z = Alan(a.id, a.ad, y.goz, y.bas, y.taban)
        if (alanlar.any { it.id == a.id }) { calisiyordu(); return }
        adlar = adlar.filter { it.id != a.id } + a
        alanlar = alanlar + z; kalici = kalici + z
        kumeKur()
    }

    /** Süren öğrenmeyi baştan başlatır. */
    fun ogrenmeyiYinele() { if (evre == Evre.OGRENIYOR) ogrenmeyeBasla(tur) }

    fun yenidenDene() = ogrenmeyeBasla(if (alanlar.isEmpty()) Ogrenme.ILK else Ogrenme.TAZELE)

    fun kapat(t: Long) {
        odagiBitir(t); egitim = null
        evre = Evre.KAPALI; puan = -1; anlikPuan = -1; sonBakis = null
        gecmis.clear(); uyumBasi = -1; pencere.clear(); kotuler.clear(); kip = -1
    }

    /** Kişi masada görünürken her yüz karesinde çağrılır. b null ise yüz bulunamadı. ortam: yanında biri var. */
    fun kare(t: Long, b: Bakis?, telefon: Boolean, ortam: Boolean = false, uygulama: Boolean = false) {
        if (evre == Evre.KAPALI) return
        val dt = if (sonKare < 0) 0L else (t - sonKare).coerceIn(0L, 1000L)
        sonKare = t
        if (b != null) { sonBakis = b; sonBakisAni = t; kip = if (b.gozVar) Uzay.GOZ else Uzay.BAS } else if (t - sonBakisAni > 2000) kip = -1
        if (odakBasi < 0 && odakta) odakBasi = t

        if (evre == Evre.OGRENIYOR) {
            gecenMs += dt
            if (b != null) gecerliMs += dt
            gecmis.add(Kayit(t, b, telefon))
            if (gecenMs >= ayar.ogrenmeMs) ogrenmeyiBitir()
        } else {
            val tb = kume?.taban ?: Taban()
            belirtiler?.kare(t, b, tb)
            if (b != null) {
                val kaynak = if (b.gozVar) 0 else 1
                if (kaynak != durusKaynak) { sonDurus.clear(); durusKaynak = kaynak }
                sonDurus.addLast(floatArrayOf(b.yerX, b.yerY, b.boyut)); while (sonDurus.size > 24) sonDurus.removeFirst()
                b.bas?.let { sonGovde.addLast(it.govde); while (sonGovde.size > 9) sonGovde.removeFirst() }
                val u = belirtiler?.uzay(b) ?: -1
                if (u >= 0 && (u == Uzay.BAS || b.kapali < tb.kapaliEsik)) {
                    sonNoktalar.addLast(floatArrayOf(Uzay.x(u, b) - kx[u], Uzay.y(u, b) - ky[u], u.toFloat())); while (sonNoktalar.size > 720) sonNoktalar.removeFirst()
                }
                kareNo++
                for (v in 0..1) {
                    if (if (v == Uzay.GOZ) !b.gozVar || b.kapali >= tb.kapaliEsik else b.bas == null) continue
                    val n = floatArrayOf(Uzay.x(v, b), Uzay.y(v, b))
                    if (uyumBasi >= 0) uyumOrnek[v].add(n)
                    else if (kareNo % 4 == 0 && dalgin < 0.3f) { uzun[v].addLast(n); while (uzun[v].size > 600) uzun[v].removeFirst() }
                }
            }
        }
        if (sonSaniye < 0) sonSaniye = t
        while (t - sonSaniye >= 1000) {
            sonSaniye += 1000
            saniye(sonSaniye, b != null, telefon, ortam, uygulama)
            if (t - sonSaniye > 5000) sonSaniye = t      // uzun boşluğu tek tek doldurma
        }
    }

    /** Kişi masadan kalktı, ara verdi ya da ölçüm durdu. Bu bir dağılma sayılmaz. */
    fun ara(t: Long) {
        odagiBitir(t); egitim = null
        belirtiler?.temizle()
        sonKare = -1; sonSaniye = -1
        dalgin = 0.05f; odakta = true; esikUstu = 0; yukselisAni = -1; dagilmaAni = -1
        yorgunSn = 0; yakinSn = 0; duzenliSn = 0; icerideSn = 0; sonNoktalar.clear(); uzun.forEach { it.clear() }; sonDurus.clear()
        pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1
        uyumBasi = -1; durus.fill(null); govde = Float.NaN; sonGovde.clear(); ortamSn = 0
        // Dönünce oturuş farklı olabilir. Önce hizalanır, sonra ölçer.
        if (evre == Evre.OLCUYOR) uyumIste = true
    }

    /** "Çalışıyordum": son bakılan yerler de çalışma alanına katılır. */
    fun calisiyordu() {
        val k = kume ?: return
        for (u in 0..1) {
            val dis = sonNoktalar.filter { it[2].toInt() == u && k.konum(u, it[0], it[1]) != Konum.ICERIDE }
            val adaylar = alanlar.filter { it.bolge(u) != null }
            if (dis.isEmpty() || adaylar.isEmpty()) continue
            val gruplar = dis.groupBy { p -> adaylar.minByOrNull { it.bolge(u)!!.uzaklik(p[0], p[1]) }!!.id }
            alanlar = alanlar.map { a -> gruplar[a.id]?.let { a.degistir(u, a.bolge(u)!!.genislet(it)) } ?: a }
            kalici = kalici.map { a -> val g = gruplar[a.id]; val b = a.bolge(u); if (g == null || b == null) a else a.degistir(u, b.genislet(g)) }
        }
        kumeKur()
        dalgin = 0.05f; esikUstu = 0; yukselisAni = -1
        // Yanlış ölçülen saniyeler ortalamaya girmez.
        pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1
        dkTop = 0f; dkN = 0; dkNeden.fill(0)
        if (!odakta) {
            odakta = true
            // Yanlış uyarıyla bölünen odak aralığı geri birleşir.
            val son = odaklar.lastOrNull()
            if (son != null && dagilmaAni >= 0 && son.s >= dagilmaAni - 1000) {
                odaklar.removeAt(odaklar.size - 1)
                odakBasi = son.b
            } else odakBasi = maxOf(sonKare, 0)
        }
        dagilmaAni = -1
    }

    /** Geçici kabul edilen yer çalışma alanı değilmiş. */
    fun yeniYeriReddet() { gecici = emptyList(); geciciYerlesim = false; if (alanlar.isNotEmpty()) kumeKur() }

    /** Tablet yer değiştirdiyse yeni bir kamera açısı, değiştirmediyse yeni bir bakış alanı olur. */
    val yeniAciMi: Boolean get() = geciciYerlesim

    fun yeniYeriKabul(a: AlanAdi) {
        val b = gecici.lastOrNull() ?: return
        val y = Alan(a.id, a.ad, b.goz, b.bas, b.taban)
        gecici = gecici.dropLast(1)
        if (geciciYerlesim) { geciciYerlesim = false; gecici = emptyList(); yer = 0; alanlar = listOf(y); kalici = listOf(y) }
        else { alanlar = alanlar + y; kalici = kalici + y }
        kumeKur()
    }

    // ---- Bilinçli eğitim ----

    fun egitimBasla(s: Senaryo): Boolean {
        if (evre != Evre.OLCUYOR || kume == null) return false
        egitim = s; egitimSn = 0; egitimHam.clear(); egitimSure.clear(); sonDisariSure = 0
        uyumBasi = -1; uyumIste = false
        belirtiler?.temizle(); sonNoktalar.clear()
        return true
    }

    fun egitimVazgec() { egitim = null; belirtiler?.temizle() }

    private fun egitimSaniye(t: Long, d: Belirtiler, telefon: Boolean, uygulama: Boolean) {
        val s = egitim!!
        val dis = d.disariSuresi(t)
        if (dis < sonDisariSure && sonDisariSure >= 1500) egitimSure.add(sonDisariSure)
        sonDisariSure = dis
        d.saniyeBitir(telefon, uygulama)
        egitimSn++
        if (egitimSn >= 30 && egitimSn % 5 == 0 && d.doluluk >= 25) egitimHam.add(d.ham())
        if (egitimSn < EGITIM_SN) return
        egitim = null
        val eski = kume!!.taban
        var dusunme = 0; var yeniAlan: Alan? = null
        when (s) {
            Senaryo.CALISMA -> {
                // Sağlıklı odağın olağan değerleri bu kayda göre düzeltilir.
                fun orta(i: Int) = egitimHam.map { it[i] }.filter { it >= 0 }.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
                val y = Taban(
                    (orta(0) ?: eski.disari).coerceAtMost(0.12f), (orta(2) ?: eski.gecis).coerceAtMost(9f), orta(3) ?: eski.dagilma, orta(4) ?: eski.hareket,
                    (orta(5) ?: eski.kapali).coerceAtMost(0.2f), orta(6) ?: eski.kirpma, eski.telefon, eski.boyut, eski.yuzYok, eski.kapaliEsik, orta(9) ?: eski.oynama, orta(11) ?: eski.basPay,
                )
                alanlar = alanlar.map { it.tabanla(it.taban.karistir(y, 0.5f)) }; kalici = kalici.map { it.tabanla(it.taban.karistir(y, 0.5f)) }
                kumeKur()
            }
            // Not alırken bakılan yerler çalışma alanına katılır.
            Senaryo.NOT_ALMA -> { yeniAlan = notAlani(); if (yeniAlan == null) calisiyordu() }
            Senaryo.DUSUNME -> if (egitimSure.isNotEmpty()) {
                val l = egitimSure.sorted()
                dusunme = (l[(l.size * 0.9f).toInt().coerceAtMost(l.size - 1)] / 1000f * 1.2f).roundToInt().coerceIn(8, 40)
            }
            else -> Unit
        }
        val tb = kume!!.taban
        // Düşünme ve not alma, model örneği değil koşul öğretir. Yoksa dışarı bakmak hiç belirti sayılmaz olur.
        val ornek = if (s == Senaryo.DUSUNME || s == Senaryo.NOT_ALMA) emptyList() else egitimHam.map { Belirtiler.olcekle(it, tb, ayar.telefon) }
        belirtiler?.temizle(); dalgin = 0.05f; pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1
        bildir(Olay.Egitildi(s, ornek, dusunme, yeniAlan))
    }

    /** Not alırken bilinen alanların dışında kalan bakışlardan yeni alan. Az ise null. */
    private fun notAlani(): Alan? {
        val k = kume ?: return null
        val b = arrayOfNulls<Bolge>(2)
        for (u in 0..1) {
            val l = sonNoktalar.filter { it[2].toInt() == u }
            val dis = l.filter { !k.maskede(u, it[0], it[1]) }
            if (dis.size < 80 || dis.size < l.size / 5) continue
            b[u] = Bolge.kur(FloatArray(dis.size) { dis[it][0] }, FloatArray(dis.size) { dis[it][1] }, if (u == Uzay.GOZ) PAY[ayar.duyarlilik] else BAS_PAY)
        }
        return if (b[0] == null && b[1] == null) null else Alan(0, "", b[0], b[1], k.taban)
    }

    fun surenOdak(t: Long): Long = if (odakBasi < 0 || !odakta) 0 else (t - odakBasi).coerceAtLeast(0)

    /** Dakika dolunca özet verir, yoksa null. */
    fun dakikaAl(t: Long): DakikaOzeti? {
        if (dkBasi < 0 || t / 60_000 == dkBasi / 60_000) return null
        val o = DakikaOzeti(
            dkBasi / 60_000 * 60_000,
            if (dkN < 10) -1 else (dkTop / dkN).roundToInt(),
            dkOdak.coerceAtMost(60),
            if (dkNeden.max() == 0) -1 else dkNeden.indices.maxByOrNull { dkNeden[it] }!!,
        )
        dkBasi = -1; dkTop = 0f; dkN = 0; dkOdak = 0; dkNeden.fill(0)
        return o
    }

    // ---- Öğrenme ----

    private fun ogrenmeyeBasla(t: Ogrenme) {
        tur = t
        evre = Evre.OGRENIYOR
        gecmis.clear(); gecenMs = 0; gecerliMs = 0
        dalgin = 0.05f; puan = -1; anlikPuan = -1; odakta = true; dagilmaAni = -1; uyumBasi = -1
        pencere.clear(); kotuler.clear()
    }

    private fun siradaki() {
        val s = kuyruk.removeFirstOrNull()
        if (s == null) { olcmeyeGec(); return }
        hedef = s
        ogrenmeyeBasla(Ogrenme.EKLE)
        bildir(Olay.Siradaki(s.ad))
    }

    private fun olcemiyor() {
        evre = Evre.OLCEMIYOR; gecmis.clear()
        bildir(Olay.Ogrendi(true, emptyList(), hedef.ad, tur))
    }

    private fun ogrenmeyiBitir() {
        val iyi = gecmis.filter { it.b != null }
        // Yüz sürenin üçte birinden az göründüyse öğrenme uzar, iki katına çıkınca bırakılır.
        if (gecerliMs < gecenMs * 0.33f) {
            if (gecenMs >= ayar.ogrenmeMs * 2) olcemiyor()
            return
        }
        // İlk 20 saniye yerleşme payıdır.
        val bas = gecmis.first().t + 20_000
        val kapaliSirali = iyi.filter { it.b!!.gozVar }.map { it.b!!.kapali }.sorted()
        val esik = if (kapaliSirali.isEmpty()) 0.6f else maxOf(0.55f, kapaliSirali[kapaliSirali.size / 2] + 0.3f).coerceAtMost(0.85f)
        val acik = iyi.filter { it.t >= bas }
        val g = iyi.mapNotNull { it.b!!.bas?.govde }.sorted()
        if (g.isNotEmpty()) govde = g[g.size / 2]
        // Göz haritası ancak göz sürenin en az dörtte birinde görüldüyse kurulur.
        val ornek = arrayOf(
            acik.filter { it.b!!.gozVar && it.b.kapali < esik }.let { if (it.size < 100 || it.size < acik.size / 4) emptyList() else it },
            acik.filter { it.b!!.bas != null }.let { if (it.size < 80) emptyList() else it },
        )
        if (ornek.all { it.isEmpty() }) return olcemiyor()
        val pay = PAY[ayar.duyarlilik]
        val degisen = HashSet<Int>()
        fun xs(u: Int, l: List<Kayit>) = FloatArray(l.size) { Uzay.x(u, l[it].b!!) - kx[u] }
        fun ys(u: Int, l: List<Kayit>) = FloatArray(l.size) { Uzay.y(u, l[it].b!!) - ky[u] }
        fun kur(u: Int, l: List<Kayit>) = if (l.isEmpty()) null else Bolge.kur(xs(u, l), ys(u, l), if (u == Uzay.GOZ) pay else BAS_PAY)

        when (tur) {
            Ogrenme.ILK -> {
                kx.fill(0f); ky.fill(0f)
                val a = Alan(hedef.id, hedef.ad, kur(0, ornek[0]), kur(1, ornek[1]), Taban())
                if (a.goz == null && a.bas == null) return olcemiyor()
                alanlar = listOf(a); kalici = alanlar; degisen.add(hedef.id)
                for (u in 0..1) etkin[u] = a.bolge(u) != null
            }
            Ogrenme.TAZELE -> { acisiniBul(ornek); for (u in 0..1) {
                val l = ornek[u]
                val k = kume!!
                kx[u] = 0f; ky[u] = 0f
                etkin[u] = l.isNotEmpty()
                if (l.isEmpty()) continue
                // Tablet bugün başka yerde olabilir. Geniş aranır.
                val h = if (k.varMi(u)) Hizalama.bul(k.haritalar(u), xs(u, l), ys(u, l), 0f, 0f, 14, 8) else null
                if (h != null && h.uyum >= 0.45f) {
                    kx[u] = h.x; ky[u] = h.y
                    val adaylar = alanlar.filter { it.bolge(u) != null }
                    val grup = l.groupBy { q -> adaylar.minByOrNull { AlanKumesi.yakinlik(it.bolge(u)!!, Uzay.x(u, q.b!!) - kx[u], Uzay.y(u, q.b) - ky[u]) }!!.id }
                    alanlar = alanlar.map { a ->
                        val g = grup[a.id]
                        if (g == null || g.size < maxOf(80, l.size / 12)) a else {
                            degisen.add(a.id)
                            val dx = xs(u, g); val dy = ys(u, g); val p = if (u == Uzay.GOZ) pay else BAS_PAY
                            kalici = kalici.map { q -> val b = q.bolge(u); if (q.id != a.id || b == null) q else q.degistir(u, b.tazele(dx, dy, p, KALICI_PAY)) }
                            a.degistir(u, a.bolge(u)!!.tazele(dx, dy, p, OTURUM_PAY))
                        }
                    }
                } else {
                    // Yer bütünüyle değişmiş ya da bu uzay ilk kez ölçülüyor. İlk alanın haritası yeniden kurulur.
                    val b = kur(u, l)
                    if (b == null) { etkin[u] = false; continue }
                    alanlar = alanlar.mapIndexed { i, a -> if (i > 0) a else { degisen.add(a.id); a.degistir(u, b) } }
                    kalici = kalici.mapIndexed { i, a -> if (i > 0) a else a.degistir(u, b) }
                }
            } }
            Ogrenme.EKLE -> {
                val yeni = arrayOfNulls<Bolge>(2)
                for (u in 0..1) {
                    val l = ornek[u]
                    if (l.isEmpty()) continue
                    if (!kume!!.varMi(u) || !etkin[u]) { yeni[u] = kur(u, l); etkin[u] = true; continue }
                    val dis = l.filter { !kume!!.maskede(u, Uzay.x(u, it.b!!) - kx[u], Uzay.y(u, it.b) - ky[u]) }
                    if (dis.size >= l.size / 5) yeni[u] = kur(u, dis)
                }
                if (yeni[0] == null && yeni[1] == null) {
                    // Bakış zaten bilinen alanların içinde kaldı.
                    bildir(Olay.AlanAyni(hedef.ad)); gecmis.clear(); siradaki(); return
                }
                val a = Alan(hedef.id, hedef.ad, yeni[0], yeni[1], Taban())
                alanlar = alanlar + a; kalici = kalici + a; degisen.add(hedef.id)
            }
        }
        if (!etkin[0] && !etkin[1]) return olcemiyor()
        kumeKur()

        // Aynı kayıt ölçüm düzeninden geçirilir. Kişinin olağan değerleri böyle çıkar.
        val gecTaban = Taban(kapaliEsik = esik)
        val d = Belirtiler(kume!!, etkin, bakisPayi, dusunmePayi, TAMPON[ayar.duyarlilik])
        kx.copyInto(d.kx); ky.copyInto(d.ky)
        val hamlar = ArrayList<FloatArray>()
        var sn = gecmis.first().t
        for (k in gecmis) {
            while (k.t - sn >= 1000) {
                sn += 1000
                d.saniyeBitir(k.telefon)
                if (d.doluluk >= 60) hamlar.add(d.ham())
                if (k.t - sn > 5000) sn = k.t
            }
            d.kare(k.t, k.b, gecTaban)
        }
        fun orta(i: Int, p: Float = 0.5f) = hamlar.map { it[i] }.filter { it >= 0 }.sorted().let { if (it.isEmpty()) null else it[(p * (it.size - 1)).toInt()] }
        val boylar = iyi.map { it.b!!.boyut }.sorted()
        val yeni = Taban(
            disari = (orta(0) ?: 0.03f).coerceAtMost(0.12f),
            gecis = (orta(2, 0.6f) ?: 3f).coerceAtMost(9f),
            dagilma = orta(3) ?: 5f,
            hareket = orta(4) ?: 2f,
            kapali = (orta(5) ?: 0.03f).coerceAtMost(0.2f),
            kirpma = orta(6) ?: 12f,
            telefon = gecmis.count { it.telefon }.toFloat() / gecmis.size,
            boyut = boylar[boylar.size / 2],
            yuzYok = 1f - gecerliMs.toFloat() / gecenMs,
            kapaliEsik = esik,
            oynama = orta(9, 0.3f) ?: 0f,
            basPay = orta(11) ?: 0f,
        )
        // boyut 0: daha önce hiç ölçülmemiş taban.
        alanlar = alanlar.map { a ->
            if (a.id !in degisen) a else a.tabanla(if (a.taban.boyut == 0f || abs(a.taban.basPay - yeni.basPay) > 0.5f) yeni else a.taban.karistir(yeni, OTURUM_PAY))
        }
        kalici = kalici.map { a ->
            if (a.id !in degisen) a else a.tabanla(if (a.taban.boyut == 0f || abs(a.taban.basPay - yeni.basPay) > 0.5f) yeni else a.taban.karistir(yeni, KALICI_PAY))
        }
        kumeKur()
        val zayif = gecerliMs < gecenMs * 0.6f
        gecmis.clear()
        val ornekler = hamlar.filterIndexed { i, _ -> i % 30 == 0 }.map { Belirtiler.olcekle(it, kume!!.taban, ayar.telefon) }
        bildir(Olay.Ogrendi(zayif, ornekler, hedef.ad, tur))
        siradaki()
    }

    /** Öğrenme verisi hangi kamera açısına uyuyor. Hiçbirine uymuyorsa yeni açı açılır, eskisi bozulmaz. */
    private fun acisiniBul(ornek: Array<List<Kayit>>) {
        val u = if (ornek[0].isNotEmpty()) 0 else 1
        val v = arrayOf(FloatArray(ornek[u].size) { Uzay.x(u, ornek[u][it].b!!) }, FloatArray(ornek[u].size) { Uzay.y(u, ornek[u][it].b!!) })
        val enIyi = yerler.map { it to yerPuani(it, u, v[0], v[1]) }.maxByOrNull { it.second }
        if (enIyi != null && enIyi.second >= 0.45f) { if (enIyi.first.id != yer) yereGec(enIyi.first); return }
        // Yeni açı: eldeki alan adlarının ilkiyle başlar.
        val a = alanlar.first()
        yer = 0
        alanlar = listOf(Alan(a.id, a.ad, null, null, Taban())); kalici = alanlar
        kume = AlanKumesi(alanlar)
        kuyruk.clear(); kuyruk.addAll(adlar.filter { q -> q.id != a.id && yerler.none { y -> y.alanlar.any { it.id == q.id } } })
    }

    private fun yerPuani(y: Yerlesim, u: Int, xs: FloatArray, ys: FloatArray): Float {
        val h = y.alanlar.mapNotNull { it.bolge(u) }
        if (h.isEmpty()) return 0f
        val r = Hizalama.bul(h, xs, ys, 0f, 0f, 14, 8)
        return r.uyum - if (!govde.isNaN() && abs(aciFarki(govde, y.govde)) > 40f) 0.15f else 0f
    }

    private fun olcmeyeGec() {
        gecmis.clear()
        kumeKur()
        evre = Evre.OLCUYOR
        dalgin = 0.05f; esikUstu = 0; durus.fill(null); sonDurus.clear(); uzun.forEach { it.clear() }; hizalamaSn = 0
    }

    private val bakisPayi: Float get() = if (ayar.bakisSn > 0) ayar.bakisSn.toFloat() else BAKIS[ayar.duyarlilik]
    private val dusunmePayi: Float get() = if (ayar.dusunmeSn > 0) ayar.dusunmeSn.toFloat() else BAKIS[ayar.duyarlilik] * 1.5f
    private val sabirSn: Float get() = if (ayar.sabirSn > 0) ayar.sabirSn.toFloat() else SABIR[ayar.duyarlilik] * sabir

    private fun kumeKur() {
        val k = AlanKumesi(alanlar + gecici)
        kume = k
        belirtiler = Belirtiler(k, etkin, bakisPayi, dusunmePayi, TAMPON[ayar.duyarlilik]).also { kx.copyInto(it.kx); ky.copyInto(it.ky) }
    }

    private fun kaydir(u: Int, x: Float, y: Float) {
        kx[u] = x; ky[u] = y
        belirtiler?.let { it.kx[u] = x; it.ky[u] = y }
    }

    // ---- Oturuşa uyum ----

    private fun durusOrta(): FloatArray? {
        if (sonDurus.size < 8) return null
        return FloatArray(3) { i -> sonDurus.map { it[i] }.sorted()[sonDurus.size / 2] }
    }

    /** Yüz karede belirgin biçimde yer değiştirdi mi. Ölçü, iki göz arası mesafedir. */
    private fun durusDegisti(m: FloatArray): Boolean {
        val r = durus[durusKaynak] ?: return false
        if (r[2] <= 0f || m[2] <= 0f) return false
        return max(abs(m[0] - r[0]), abs(m[1] - r[1])) / r[2] > 1.4f || abs(ln(m[2] / r[2])) > 0.2f
    }

    /** Tablet yer değiştirince gövde de başka açıdan görünür. Yalnız baş dönmüşse bu bir oturuş değişimi değildir. */
    private fun govdeDegisti(): Boolean {
        if (govde.isNaN() || sonGovde.size < 5) return false
        return abs(aciFarki(sonGovde.sorted()[sonGovde.size / 2], govde)) > 35f
    }

    private fun aciFarki(a: Float, b: Float): Float { var f = (a - b) % 360f; if (f > 180f) f -= 360f; if (f < -180f) f += 360f; return f }

    private fun uyumBasla(t: Long, zorunlu: Boolean) {
        uyumGovde = !zorunlu && govdeDegisti()
        uyumBasi = t; uyumDenetim = t + UYUM_ILK; uyumZorunlu = zorunlu; uyumTelefon = 0; uyumIste = false
        uyumOrnek.forEach { it.clear() }
    }

    private fun uyumBitir(t: Long) {
        uyumBasi = -1; sonUyum = t; uyumOrnek.forEach { it.clear() }; uzun.forEach { it.clear() }; hizalamaSn = 0
        durus.fill(null); durus[durusKaynak] = durusOrta()
        if (sonGovde.size >= 5) govde = sonGovde.sorted()[sonGovde.size / 2]
        belirtiler?.temizle()
    }

    private fun uyumSaniye(t: Long, oyalanma: Boolean) {
        dalgin = 0.05f + (dalgin - 0.05f) * 0.97f
        if (oyalanma && ++uyumTelefon > 10) { uyumBitir(t); return }
        if (t < uyumDenetim) return
        uyumDenetim = t + 15_000
        val k = kume!!
        fun xs(u: Int) = FloatArray(uyumOrnek[u].size) { uyumOrnek[u][it][0] }
        fun ys(u: Int) = FloatArray(uyumOrnek[u].size) { uyumOrnek[u][it][1] }
        val yeter = BooleanArray(2) { uyumOrnek[it].size >= (if (it == Uzay.GOZ) 100 else 40) }
        // Veri azken yüksek örtüşme istenir, süre uzadıkça eşik iner.
        val esik = UYUM_ESIGI + 0.13f * ((UYUM_ILK * 2 - (t - uyumBasi)).toFloat() / UYUM_ILK).coerceIn(0f, 1f)
        val r = Array(2) { u -> if (yeter[u] && k.varMi(u)) Hizalama.bul(k.haritalar(u), xs(u), ys(u), kx[u], ky[u]) else null }
        val u = (0..1).firstOrNull { r[it] != null && r[it]!!.uyum >= esik }
        if (u != null) {
            val dx = r[u]!!.x - kx[u]; val dy = r[u]!!.y - ky[u]
            kaydir(u, r[u]!!.x, r[u]!!.y); etkin[u] = true
            // Öteki uzay ölçüldüyse kendi hizasını, ölçülmediyse aynı açı kadar kaymayı alır.
            val o = 1 - u
            if (r[o] != null && r[o]!!.uyum >= esik) { kaydir(o, r[o]!!.x, r[o]!!.y); etkin[o] = true }
            else if (u == Uzay.GOZ) kaydir(o, kx[o] + dx * Uzay.BAS_X, ky[o] + dy * Uzay.BAS_Y)
            else kaydir(o, kx[o] + dx / Uzay.BAS_X, ky[o] + dy / Uzay.BAS_Y)
            uyumBitir(t)
            if (abs(dx) + abs(dy) >= 4f) bildir(Olay.Uyum)
            return
        }
        if (t - uyumBasi < UYUM_ILK * 2) return
        // Belki tablet, daha önce öğrenilmiş başka bir açıya alındı.
        val w = if (yeter[Uzay.GOZ]) Uzay.GOZ else if (yeter[Uzay.BAS]) Uzay.BAS else -1
        if (w >= 0 && yerler.size > 1) {
            if (sonGovde.size >= 5) govde = sonGovde.sorted()[sonGovde.size / 2]
            val e = yerler.filter { it.id != yer }.map { it to yerPuani(it, w, xs(w), ys(w)) }.maxByOrNull { it.second }
            if (e != null && e.second >= UYUM_ESIGI) {
                yereGec(e.first); kuyruk.clear(); gecici = emptyList()
                val h = Hizalama.bul(kume!!.haritalar(w), xs(w), ys(w), 0f, 0f, 14, 8)
                kx.fill(0f); ky.fill(0f); etkin.fill(true)
                kumeKur(); kaydir(w, h.x, h.y); etkin[1 - w] = kume!!.varMi(1 - w)
                uyumBitir(t)
                bildir(Olay.Uyum)
                return
            }
        }
        if (t - uyumBasi < UYUM_SON) return
        // Bilinen alanlara oturmadı. Bakış derli topluysa yeni bir çalışma yeridir.
        val v = if (yeter[Uzay.GOZ] && etkin[Uzay.GOZ]) Uzay.GOZ else if (yeter[Uzay.BAS]) Uzay.BAS else -1
        if (v >= 0) {
            val sx = xs(v).also { it.sort() }; val sy = ys(v).also { it.sort() }
            val mx = sx[sx.size / 2] - kx[v]; val my = sy[sy.size / 2] - ky[v]
            val yayX = sx[(sx.size * 0.8f).toInt()] - sx[(sx.size * 0.2f).toInt()]
            val yayY = sy[(sy.size * 0.8f).toInt()] - sy[(sy.size * 0.2f).toInt()]
            val derli = sqrt(yayX * yayX + yayY * yayY) < max(14f, k.taban.dagilma * 3f)
            val yakin = uyumZorunlu || uyumGovde || !k.varMi(v) || k.haritalar(v).minOf { it.uzaklik(mx, my) } < (if (v == Uzay.GOZ) 25f else 14f)
            if (derli && yakin && gecici.size < 2) {
                val b = arrayOfNulls<Bolge>(2)
                for (q in 0..1) if (yeter[q]) b[q] = Bolge.kur(FloatArray(uyumOrnek[q].size) { uyumOrnek[q][it][0] - kx[q] }, FloatArray(uyumOrnek[q].size) { uyumOrnek[q][it][1] - ky[q] }, if (q == Uzay.GOZ) PAY[ayar.duyarlilik] else BAS_PAY)
                if (b[v] != null) {
                    gecici = gecici + Alan(-1 - gecici.size, "", b[0], b[1], k.taban)
                    geciciYerlesim = uyumZorunlu || uyumGovde
                    etkin[v] = true
                    kumeKur()
                    uyumBitir(t)
                    bildir(Olay.YeniYer)
                    return
                }
            }
        }
        uyumBitir(t)
    }

    /** Oturuş dakikalar içinde yavaşça kayar. Odaktayken 5 dakikada bir sessizce düzeltilir. */
    private fun sessizHizala() {
        if (++hizalamaSn < 300 || dalgin > 0.2f) return
        hizalamaSn = 0
        for (u in 0..1) {
            val l = uzun[u]
            if (l.size < 200 || !etkin[u] || !kume!!.varMi(u)) continue
            val r = Hizalama.bul(kume!!.haritalar(u), FloatArray(l.size) { l[it][0] }, FloatArray(l.size) { l[it][1] }, kx[u], ky[u], 2, 2)
            if (r.uyum > 0.6f) kaydir(u, kx[u] + (r.x - kx[u]) * 0.5f, ky[u] + (r.y - ky[u]) * 0.5f)
        }
    }

    // ---- Saniyelik karar ----

    private fun saniye(t: Long, yuzVar: Boolean, telefon: Boolean, ortam: Boolean, uygulama: Boolean) {
        if (dkBasi < 0) dkBasi = t
        if (evre != Evre.OLCUYOR) {
            if (odakta) dkOdak++
            return
        }
        val d = belirtiler ?: return

        egitim?.let { s -> egitimSaniye(t, d, telefon, uygulama); if (odakta && !s.dalgin) dkOdak++; return }
        if (uyumIste) uyumBasla(t, true)
        if (uyumBasi >= 0) {
            d.saniyeAtla()
            uyumSaniye(t, telefon || uygulama)
            if (odakta) dkOdak++
            return
        }

        // Yanına biri geldi. Ona bakmak çevreye verilen olağan bir tepkidir.
        if (ortam) ortamBos = 0 else if (++ortamBos > 60) ortamSn = 0
        if (ortam && odakta && ortamSn < ORTAM_SINIR && (d.konum != Konum.ICERIDE || !yuzVar)) {
            ortamSn++
            d.saniyeAtla()
            dkOdak++
            return
        }

        val m = durusOrta()
        if (m != null) {
            val r = durus[durusKaynak]
            if (r == null) durus[durusKaynak] = m
            else if (d.konum == Konum.ICERIDE && dalgin < 0.3f) {
                for (i in r.indices) r[i] += (m[i] - r[i]) / 90f
                if (sonGovde.size >= 5) {
                    val g = sonGovde.sorted()[sonGovde.size / 2]
                    govde = if (govde.isNaN()) g else govde + aciFarki(g, govde) / 30f
                }
            }
            if (odakta && !telefon && !uygulama && d.disariSuresi(t) > 4000 && t - sonUyum > UYUM_ARASI && (durusDegisti(m) || govdeDegisti())) {
                uyumBasla(t, false)
                d.saniyeAtla()
                dkOdak++
                return
            }
        }

        d.saniyeBitir(telefon, uygulama)
        if (d.doluluk < 15) { if (odakta) dkOdak++; return }

        val tb = kume!!.taban
        val f = Belirtiler.olcekle(d.ham(), tb, ayar.telefon)
        sonBelirtiler = f
        val l = model.puan(f) + KAYDIRMA[ayar.duyarlilik]

        // Gizli Markov süzgeci: önce olağan geçiş, sonra belirtinin ağırlığı.
        val beklenen = dalgin * (1 - DONUS) + (1 - dalgin) * DALMA
        // Bakış işe döndü ve kaldı: geçmişteki kısa kayma hemen bağışlanır.
        icerideSn = if (yuzVar && d.konum == Konum.ICERIDE) icerideSn + 1 else 0
        val dondu = icerideSn >= 8 && f[5] < 0.8f && f[7] < 0.3f && f[10] < 0.3f
        dalgin = OdakModeli.sigmoid(OdakModeli.logit(beklenen) + l * YUMUSATMA - if (dondu) 0.25f else 0f)
        anlikPuan = (100 * (1 - 0.55f * dalgin - 0.45f * OdakModeli.sigmoid(l))).roundToInt().coerceIn(0, 100)
        dkTop += anlikPuan; dkN++
        pencere.addLast(anlikPuan); while (pencere.size > PENCERE) pencere.removeFirst()
        kotuler.addLast(dalgin > 0.5f && !dondu); while (kotuler.size > PENCERE) kotuler.removeFirst()
        puan = (pencere.sum().toFloat() / pencere.size).roundToInt()

        if (gecici.isEmpty()) sessizHizala()
        duzenliSn = if (dalgin < 0.15f && d.disariSuresi(t) < 2000) duzenliSn + 1 else 0

        if (dalgin > 0.5f) { if (yukselisAni < 0) yukselisAni = t } else yukselisAni = -1
        if (odakta) {
            esikUstu = if (dalgin > 0.7f) esikUstu + 1 else 0
            // Kısa dalmalar tek başına yetmez. Son 5 dakikada biriken dalgın süreye bakılır.
            if (esikUstu >= 6 && kotuler.count { it } >= sabirSn) {
                odakta = false; esikAlti = 0
                dagilmaAni = if (yukselisAni >= 0) yukselisAni else t
                odagiBitir(dagilmaAni)
                bildir(Olay.Dagildi(nedenBul(f, d), f))
            }
        } else {
            esikAlti = if (dalgin < 0.35f) esikAlti + 1 else 0
            if (esikAlti >= 3) {
                odakta = true; esikUstu = 0; kotuler.clear()
                bildir(Olay.Toparlandi(t - dagilmaAni))
                dagilmaAni = -1; odakBasi = t
            }
        }
        if (odakta) dkOdak++ else dkNeden[nedenBul(f, d).ordinal]++

        yorgunSn = if (f[5] > 1.2f) yorgunSn + 1 else 0
        if (yorgunSn == 45) bildir(Olay.Yorgun)
        val b = sonBakis
        if (ayar.yakinlik && tb.boyut > 0 && b != null && b.gozVar && tb.basPay < 0.5f) {
            yakinSn = if (b.boyut > tb.boyut * 1.35f) yakinSn + 1 else 0
            if (yakinSn == 60) bildir(Olay.Yakin)
        }
    }

    private fun nedenBul(f: FloatArray, d: Belirtiler): Neden = when (model.neden(f)) {
        0, 1 -> when {
            f[8] > f[0] -> Neden.DONUK
            d.sonDisari == Konum.USTTE -> Neden.USTTE
            d.sonDisari == Konum.ALTTA -> Neden.ALTTA
            else -> Neden.YANDA
        }
        2, 3, 4 -> Neden.GECIS
        5, 6 -> Neden.YORGUN
        7 -> Neden.TELEFON
        9 -> Neden.SABIT
        10 -> Neden.UYGULAMA
        else -> Neden.DONUK
    }

    private fun odagiBitir(t: Long) {
        if (odakBasi in 0 until t) {
            val d = Dilim('o', odakBasi, t)
            if (d.sure >= 30_000) odaklar.add(d)
        }
        odakBasi = -1
    }

    private companion object {
        val PAY = floatArrayOf(6f, 4f, 3f)              // alanın kenar payı, derece
        const val BAS_PAY = 3f
        val BAKIS = floatArrayOf(12f, 8f, 5f)           // başka yere bakma payı, saniye
        const val OTURUM_PAY = 0.75f                    // bu oturumun ilk dakikalarının payı
        const val KALICI_PAY = 0.25f                    // tek oturumun kalıcı kaydı değiştirme payı
        const val EGITIM_SN = 120
        val TAMPON = floatArrayOf(70f, 45f, 30f)        // dikkat tamponunun boşalma süresi, saniye
        val KAYDIRMA = floatArrayOf(-0.7f, 0f, 0.5f)
        val SABIR = intArrayOf(110, 60, 40)             // uyarıdan önce son 5 dakikada birikmesi gereken dalgın saniye
        const val PENCERE = 300
        const val DALMA = 1f / 480f                     // saniyede odaktan dalgınlığa olağan geçiş
        const val DONUS = 1f / 45f                      // saniyede dalgınlıktan odağa olağan geçiş
        const val YUMUSATMA = 0.14f
        const val EN_AZ_OGRENME = 120_000L
        const val UYUM_ILK = 45_000L; const val UYUM_SON = 150_000L; const val UYUM_ARASI = 180_000L
        const val UYUM_ESIGI = 0.55f
        const val ORTAM_SINIR = 240                     // yanındakine bakma payı, saniye
    }
}

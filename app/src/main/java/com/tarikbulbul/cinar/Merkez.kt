package com.tarikbulbul.cinar

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Alan
import com.tarikbulbul.cinar.cekirdek.AlanAdi
import com.tarikbulbul.cinar.cekirdek.Analiz
import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.Bolge
import com.tarikbulbul.cinar.cekirdek.Dakika
import com.tarikbulbul.cinar.cekirdek.Derin
import com.tarikbulbul.cinar.cekirdek.DerinKayit
import com.tarikbulbul.cinar.cekirdek.DikkatMotoru
import com.tarikbulbul.cinar.cekirdek.Dilim
import com.tarikbulbul.cinar.cekirdek.Durum
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.EtiketCapasi
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.Egitim
import com.tarikbulbul.cinar.cekirdek.EkransizAnlar
import com.tarikbulbul.cinar.cekirdek.Evre
import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.AgEgitimi
import com.tarikbulbul.cinar.cekirdek.AgFoto
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.AgTakvim
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.Esleme
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.Karne
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Rapor
import com.tarikbulbul.cinar.cekirdek.FotoDeposu
import com.tarikbulbul.cinar.cekirdek.FotoKumesi
import com.tarikbulbul.cinar.cekirdek.Gruplar
import com.tarikbulbul.cinar.cekirdek.Hafiza
import com.tarikbulbul.cinar.cekirdek.Ileri
import com.tarikbulbul.cinar.cekirdek.Senaryo
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import com.tarikbulbul.cinar.cekirdek.Serbest
import com.tarikbulbul.cinar.cekirdek.SerbestAkisi
import com.tarikbulbul.cinar.cekirdek.SerbestSorular
import com.tarikbulbul.cinar.cekirdek.YonergeBlok
import com.tarikbulbul.cinar.cekirdek.GozAyari
import com.tarikbulbul.cinar.cekirdek.Konum
import com.tarikbulbul.cinar.cekirdek.KonumOlcusu
import com.tarikbulbul.cinar.cekirdek.Kutu
import com.tarikbulbul.cinar.cekirdek.Neden
import com.tarikbulbul.cinar.cekirdek.Ogrenme
import com.tarikbulbul.cinar.cekirdek.OdakModeli
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.Taban
import com.tarikbulbul.cinar.cekirdek.Takip
import com.tarikbulbul.cinar.cekirdek.Uzay
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONArray
import org.json.JSONObject

enum class Tur { DIKKAT, MOLA, SORU, YER, HAZIRLIK, SURE }

/** Uyarı ekranda, bildirimde ve kulaklıkta aynı bilgiyle çıkar. SORU, SURE ve YER sessizdir. */
class Uyari(val z: Long, val tur: Tur, val neden: Neden, val f: FloatArray?, val baslik: String, val metin: String, val oneri: String)

/** Ölçümün durumu burada durur. Servis besler, ekran okur. Her erişim kilitlidir. */
object Merkez {
    interface Dinleyici {
        fun uyar(u: Uyari)
        fun uyariKapandi()
        fun molaBitti()
        fun durduruldu()
        fun degisti()
        fun derinHedef()
        fun fotoCekildi()
        /** İleri eğitimde kullanıcıyı çağıran ses. kez: 1 soru ya da haber, 2 bölüm değişti. */
        fun dikkatCek(kez: Int)
    }

    lateinit var ayar: Ayarlar
        private set
    lateinit var depo: Depo
        private set
    lateinit var isler: Isler
        private set
    private lateinit var akislar: AkisDeposu
    private lateinit var agDepo: AgDeposu
    /** Seyir: hece dizileri, ortamlar, oturum kaydı ve raporlar. */
    private lateinit var seyirci: Seyirci
    private lateinit var uygulama: Context
    private lateinit var etiketleyici: Etiketleyici
    private lateinit var ogrenci: OgrenciKati
    private var hazir = false
    @Volatile var dinleyici: Dinleyici? = null

    private val model = OdakModeli()
    private lateinit var takip: Takip
    private lateinit var motor: DikkatMotoru

    private var mesaj = ""; private var mesajBitis = 0L
    private var uyari: Uyari? = null
    private var sonUyari = 0L
    private var sonYorgun = 0L; private var sonYakin = 0L
    private var olcemediAni = 0L
    /** Rastgele soru yanıtsız kaldı, bir kez erken yinelenecek. */
    private var soruTekrar = false
    private var sorSn = 0; private var sorSiniri = 0; private var sonBelirsiz = 0L
    /** Bu saate dek "şu an" sorulmaz: ekran yeni açıldı ya da az önce ayrılan bir an soruldu. */
    private var sorAra = 0L; private var sonSoru = 0L; private var ekranHali = true
    private var araBasi = 0L
    private var gozNoktalari: ArrayList<GozNokta>? = null
    private var egitimler: List<Egitim> = emptyList()
    /** Bu oturumun ilk dakikalarından gelen odak örnekleri. Modelde en büyük pay bunlarındır. */
    private val oturumOrnekleri = ArrayList<FloatArray>()
    /** Bu oturumda çıkarılan haritalar, iş türüne göre: kamera açısı ve alanlar. */
    private val oturumHaritalari = HashMap<Int, Pair<Int, List<com.tarikbulbul.cinar.cekirdek.Alan>>>()
    private var molaBitis = 0L
    private var agac = -1; private var agacGunu = 0L
    private var hedefGunu = -1L                     // hedefe ulaşılan gün. -1: daha bakılmadı, 0: ulaşılmadı
    private var durak = 0; private var molaSoz = 0; private var rekorSoylendi = false; private var gunEnUzun = 0L
    private var odakOmru = 0
    private var yazilanOdak = 0
    private var sonKayit = 0L; private var sonAlanKaydi = 0L

    private val oturusKare = ArrayList<FloatArray>(); private var oturusN = 0; private var oturusPuan = 0L
    private val sonlar = ArrayDeque<FloatArray>()
    private val puanlar = ArrayDeque<Int>()
    private var degerlendirme: Degerlendirme? = null

    private class GozNokta(val u: Float, val v: Float) { val toplam = KonumOlcusu.Toplam(u, v); val x = ArrayList<Float>(); val y = ArrayList<Float>() }
    private class Degerlendirme(val b: Long, val s: Long, val puan: Int, val f: FloatArray)

    @Volatile var hazirlik = false
    @Volatile var sorun: String? = null
    @Volatile var kulaklik: String? = null
    @Volatile var hiz = 0f
    /** Tabletin ekranı açık mı. Sorular ekran açılana kadar bekler. */
    @Volatile var ekran = true
    private var bekleyenYer: Uyari? = null
    private val derin = Derin()
    private var derinOzet: DerinKayit? = null
    private var kutu: Kutu? = null; private var goruldu = false; private var isik = 128f

    @Synchronized
    fun kur(context: Context) {
        if (hazir) return
        val c = context.applicationContext
        uygulama = c
        Kesinti.kur(c)
        // Hiçbir eğitim dosyası okunup dönüştürülmeden önce: yeni sürümün ilk açılış kopyası ve yarım kalan geri yükleme.
        EgitimDosyasi.surumKopyasi(c)
        EgitimDosyasi.yarimKoy(c)
        ayar = Ayarlar(c)
        depo = Depo(c)
        EgitimDosyasi.yarimBitir(c, ayar, depo)
        akislar = AkisDeposu(java.io.File(c.filesDir, "ileri"))
        agDepo = AgDeposu(java.io.File(c.filesDir, "ag"))
        isler = Isler(ayar, depo, akislar, FotoDeposu(java.io.File(c.filesDir, "foto")))
        fotoHazirla()
        takip = Takip(ayar.tolerans, ::takipOlayi)
        motor = DikkatMotoru(model, ayar.dikkatAyari(), ::dikkatOlayi)
        seyirci = Seyirci(c, ayar, depo, agDepo, akislar, motor, yazan, agci, this) { sicak }
        motor.gunluk = ::gunlukSatir
        motor.gunlukYargi = { t, y -> if (uyari == null && motor.ayar.egitim) etiketleyici.gunlukYargi(t, y) }
        etiketleyici = Etiketleyici(agDepo, ogrenen, this) { sicak }
        ogrenci = OgrenciKati(c, ayar, agDepo, etiketleyici, yazan, agci, this, { i, y -> akislar.varMi(i, y) }) { sicak }
        motor.agDuyu = ogrenci::duyu
        motor.seyir = seyirci.akis
        seyirci.yukle()
        // Uygulama aniden kapandıysa süren aralık son kayıt anında biter.
        ayar.oku(ACIK)?.split(' ')?.let { p ->
            if (p.size == 3) {
                depo.dilimYaz(Dilim(p[0][0], p[1].toLong(), p[2].toLong()))
                yarim = p[2].toLong() to ayar.oku(DERIN_ACIK)
                Kesinti.ara(c, p[2].toLong())
            }
            ayar.sakla(ACIK, null)
        }
        ayar.oku(ACIK_ODAK)?.split(' ')?.let { p ->
            if (p.size == 2) depo.odakYaz(Dilim('o', p[0].toLong(), p[1].toLong()))
            ayar.sakla(ACIK_ODAK, null)
        }
        takip.yukle(depo.dilimler())
        ayar.oku(DERIN_ACIK)?.let { m ->
            Derin.oku(m, isler.secili.id) { b, s -> Derin.icindeki(depo.dilimler(b).filter { it.t == 'm' }, b, s) to Derin.icindeki(depo.odaklar(b), b, s) }?.let { depo.derinYaz(it); derinOzet = it }
            ayar.sakla(DERIN_ACIK, null)
        }
        egitimler = depo.egitimler()
        ayar.oku(OLASILIK)?.let { motor.olasilik.oku(it) }
        modeliKur()
        hazir = true
        agYukle()
        OlcumServisi.duyuAlici = Duyu.Alici(::duyu)
        depo.yedekle()
        BostaEgitim.kur(c)
    }

    /** Ölçüm sürerken saat elle ya da ağdan değişirse süre bozulmasın diye geçen süre ayrı sayılır. 0: ölçüm yok. */
    private var saatFarki = 0L
    private fun simdi() = if (saatFarki != 0L) saatFarki + SystemClock.elapsedRealtime() else System.currentTimeMillis()

    private fun modeliKur() {
        model.ogren(depo.yanitlar(), simdi(), isler.secili.id, motor.yer, egitimler, oturumOrnekleri, motor.odakOrnekleri(), motor.dagilmaOrnekleri())
        // Son uyarılar yersiz çıktıysa sistem daha uzun bekler.
        val y = depo.sonUyariYanitlari(10)
        motor.sabir = if (y.size < 3) 1f else 1f + y.count { it == 0 }.toFloat() / y.size
    }

    // ---- Kare modeli ----

    /** Öğrenme kendi iş parçacığında yapılır, ölçüm beklemez. */
    private val ogrenen = Executors.newSingleThreadExecutor { Thread(it, "ogrenme").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
    private var ogreniyor = false
    /** Son eğitimden beri verilen fotoğraf etiketleri ve sonuncusunun anı. */
    private var fotoYeni = 0; private var fotoAni = 0L; private var kareSure = 0L; private var kareBitis = 0L

    /** Seçili işin fotoğrafları arka planda okunur, ölçümün ilk karesi beklemez. */
    private fun fotoHazirla() { val i = isler.secili.id; val y = isler.yerler.map { it.id }; Thread { isler.fotoHazirla(i, y) }.apply { isDaemon = true }.start() }

    /** Etiketler art arda gelirken durulması ya da birikmesi beklenir, uzun süren eğitim sık yinelenmez. Sıcakta ertelenir. */
    private fun fotoBekle(t: Long): Boolean = fotoYeni > 0 && (sicak || t - kareBitis in 0..kareSure * 4 || t - fotoAni in 0..FOTO_DURULMA && (fotoYeni < FOTO_YIGIN || fotoKotu != null))

    private fun kareEgit() {
        if (ogreniyor || fotoBekle(simdi())) return
        val i = motor.kareIsi() ?: return
        ogreniyor = true; fotoYeni = 0; val fotolar = motor.hafiza.takeIf { it.fotoYuklu }?.fotolar
        ogrenen.execute {
            val bas = SystemClock.elapsedRealtime(); fotolar?.temsilYenile()
            val s = try { i.yap { sicak } } catch (e: Exception) { Log.e("Cinar", "kare modeli", e); null }
            synchronized(this) { ogreniyor = false; kareSure = SystemClock.elapsedRealtime() - bas; kareBitis = simdi(); if (s != null) motor.kareIsle(i, s); ileriHesaplandi(); haritalariSakla() }
        }
    }

    // ---- Hareket modeli ----

    /** Motorda hangi işin ve açının hareket modeli var. */
    private var davranisYeri = 0 to 0
    private var davranisEski = false; private var davraniyor = false
    @Volatile private var davranisOrani = 0f

    /** Saniyede bir: modeli yükler, yanıtları saklar, gerekirse yeniden eğitir. */
    private fun davranisBak() {
        if (motor.evre != Evre.OLCUYOR || motor.yer == 0 || hafizaIsi != isler.secili.id) return
        val y = isler.secili.id to motor.yer
        if (y != davranisYeri) {
            davranisYeri = y; davranisEski = false; motor.davranis = null
            if (akislar.veriVar(y.first, y.second)) ogrenen.execute {
                val m = akislar.model(y.first, y.second)
                synchronized(this) { if (davranisYeri == y) { if (m == null) davranisEski = true else motor.davranis = m } }
            }
        }
        motor.yanitAkisiAl()?.let { a -> ogrenen.execute { akislar.yanitEkle(y.first, y.second, a) }; if (akislar.veriVar(y.first, y.second)) davranisEski = true }
        if (davranisEski && !davraniyor && motor.ileri == null) davranisEgit(y)
    }

    /** Bu işin tam akışı, dayandığı işlerinki, başka açıdaki kayıt ve yanıtlar birlikte. Kendi iş parçacığında çağrılır. */
    private fun davranisKayitlari(isi: Int, yer: Int, temel: List<Int>, yerler: List<Int>, harita: (Boolean, Float, Float) -> Boolean): List<Davranis.Kayit> {
        val l = ArrayList<Davranis.Kayit>(); val a = akislar.egitim(isi, yer)
        if (a != null) l.add(Davranis.Kayit(a))
        for (t in temel) akislar.egitim(t, yer)?.let { l.add(Davranis.Kayit(it)) }
        // Bu açının kaydı kısaysa eksiği, başka açıda yapılmış eğitim tamamlar.
        if (a != null && a.n < TAM_KAYIT) baskaAcidan(isi, yerler, a)?.let { l.add(Davranis.Kayit(it)) }
        // Serbest eğitimde birkaç açı arka arkaya gösterilir: hepsi, bu açıya oturtularak öğrenilir.
        akislar.serbest(isi, yer)?.let { s -> l.add(Davranis.Kayit(s)); for (q in yerler) akislar.serbest(isi, q)?.let { l.add(Davranis.Kayit(it.oturt(a ?: s))) } }
        akislar.yanit(isi, yer)?.let { l.add(Davranis.Kayit(it, 3)) }
        l.forEach { it.akis.haritala(harita) }
        return l
    }

    /** Öteki açılardaki en uzun kayıt, bu açının ölçülerine oturtulmuş hâliyle. */
    private fun baskaAcidan(isi: Int, yerler: List<Int>, ornek: Akis): Akis? {
        return yerler.mapNotNull { akislar.egitim(isi, it) }.maxByOrNull { it.n }?.oturt(ornek)
    }

    private fun davranisEgit(y: Pair<Int, Int>) {
        val harita = motor.haritaYargisi() ?: return
        val temel = isler.ileriTemel(y.first).map { it.id }; val yerler = isler.yerler.map { it.id }.filter { it != y.second }
        // Bölüm sonunda kullanıcı bekliyor: işlemcinin çoğu kullanılır. Gündelik yeniden eğitim ölçümü yavaşlatmaz.
        val n = if (ileriSonuc != null) (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 6) else 2
        davranisEski = false; davraniyor = true; davranisOrani = 0f
        ogrenen.execute { davranisKur(y, temel, yerler, harita, n, false) { false } }
    }

    /**
     * Hareket modelini kurar ve yerine koyar. ogrenen iş parçacığında çağrılır, davraniyor çağırandan önce açılmıştır, burada kapanır.
     * genis: bekleyen kimse yok, daha çok örnek alınabilir. dur: durdurma isteği.
     */
    private fun davranisKur(y: Pair<Int, Int>, temel: List<Int>, yerler: List<Int>, harita: (Boolean, Float, Float) -> Boolean, n: Int, genis: Boolean, dur: () -> Boolean) {
        // İstek bir kez görüldüyse kalıcıdır: tablet bu arada soğusa da yarıda duran eğitim "kayıt az" sayılmaz.
        var hata = false; val durdu = AtomicBoolean(); val kes = { durdu.get() || dur().also { if (it) durdu.set(true) } }
        val m = try { Davranis.egit(davranisKayitlari(y.first, y.second, temel, yerler, harita), harita, n, genis, kes) { davranisOrani = it } } catch (e: Throwable) { Log.e("Cinar", "hareket modeli", e); hata = true; null }
        // Beklerken yeni bir istek geldiyse bu sonuç geçicidir, yine de kullanılır.
        synchronized(this) {
            davraniyor = false
            // Yarıda durmak ya da hata vermek, "kayıt az, model olamaz" demek değildir: eldeki model ve dosyası durur. Duran eğitim yeniden istenir;
            // hata vereni yeni kayıt ya da açının yeniden açılması ister, yoksa saniyede bir yinelenirdi.
            if (m == null && (hata || durdu.get())) { if (!hata && davranisYeri == y) davranisEski = true }
            else {
                davranisBiten++
                // Eğitim sürerken iş ya da açı silindiyse modeli geri gelmez.
                if (m == null || akislar.veriVar(y.first, y.second)) akislar.modelYaz(y.first, y.second, m)
                if (m != null) ayiklanacak?.takeIf { it.first to it.second == y }?.let { ayiklanacak = null; ogrenci.ileriCelisen(it.third, m.bakilan, m.ayiklanan) }
                if (davranisYeri == y) motor.davranis = m
            }
            ileriHesaplandi()
        }
    }

    /** Bekleyen hareket modeli kalmadığı görülen an. */
    private var davranisBakis = 0L
    /**
     * Kaydı olup modeli olmayan bir iş ve açının hareket modelini, açısı açılmadan kurar. Harita kayıtlı eğitimden çıkar, canlı motora dokunulmaz.
     * Modeli çıkmayan kayıt günde bir denenir.
     */
    private fun davranisSiradaki(t: Long, dur: () -> Boolean) {
        if (davraniyor || t - davranisBakis in 0 until ERTELE) return
        class Aday(val isi: Int, val alanlar: List<AlanAdi>, val temel: List<Int>)
        val adaylar = isler.liste.map { i -> Aday(i.id, i.alanlar.toList(), isler.ileriTemel(i.id).map { it.id }) }; val yerler = isler.yerler.map { it.id }; val metinler = isler.hafizaMetinleri()
        val gun = "${Analiz.gunBasi(t)}"; val denenen = ayar.oku(DAVRANIS_DENEME)?.split(' ')?.takeIf { it[0] == gun }?.drop(1).orEmpty()
        val n = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 6); val durdu = { sicak || dur() }
        davraniyor = true; davranisOrani = 0f
        ogrenen.execute {
            var secilen: Pair<Aday, Int>? = null; var harita: ((Boolean, Float, Float) -> Boolean)? = null
            try {
                fun hafiza(isi: Int, yer: Int) = metinler[isi to yer]?.let { Hafiza.oku(it) }
                for (a in adaylar) for (q in yerler) {
                    if (secilen != null || durdu() || "${a.isi}:$q" in denenen || !akislar.veriVar(a.isi, q) || akislar.model(a.isi, q) != null) continue
                    // Aynı açıda öteki işlerin yerleri de çalışma yeridir (Isler.yerlesim).
                    val ortak = adaylar.filter { it !== a }.flatMap { o -> hafiza(o.isi, q)?.alanlar(o.alanlar, 4f, 3f).orEmpty() }.mapIndexed { k, x -> Alan(-100 - k, "", x.goz, x.bas, Taban()) }
                    harita = hafiza(a.isi, q)?.let { motor.kayitliYargi(it, a.alanlar, ortak) } ?: continue
                    secilen = a to q
                }
            } catch (e: Throwable) { Log.e("Cinar", "kayıtlı harita", e); secilen = null }
            val (a, q) = secilen ?: run { synchronized(this) { davraniyor = false; if (!durdu()) davranisBakis = t }; return@execute }
            // Deneme önceden yazılır: eğitim uygulamayı kapatıyorsa aynı gün yinelenmesin.
            ayar.sakla(DAVRANIS_DENEME, (listOf(gun) + denenen + "${a.isi}:$q").joinToString(" "))
            synchronized(this) { if (davranisYeri == a.isi to q) davranisEski = false }
            davranisKur(a.isi to q, a.temel, yerler.filter { it != q }, harita!!, n, true, durdu)
            if (durdu()) { ayar.sakla(DAVRANIS_DENEME, (listOf(gun) + denenen).joinToString(" ")); if (sicak) synchronized(this) { davranisBakis = t } }
        }
    }

    // ---- Derin öğrenme ----

    /** Eğitim dakikalar sürebilir. Öteki modeller beklemesin diye ayrı iş parçacığı kullanılır. */
    private val agci = Executors.newSingleThreadExecutor { Thread(it, "derin").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
    /** Kısa yazmalar eğitimin bitmesini beklemez. */
    private val yazan = Executors.newSingleThreadExecutor { Thread(it, "yazan").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
    /** Dosyalar okunana kadar null. */
    private var bellek: Bellek? = null
    private var karne = Karne()
    /** Yöntemlerin sorulardaki isabeti: kimin ne zaman ne kadar dinleneceği buradan öğrenilir. */
    private var kurul = Kurul()
    private var agEgitiyor = false; /** Eğitim ve yazma iş parçacıkları da okur: değiştiyse eldeki iş eskimiştir. */ @Volatile private var agNo = 0
    @Volatile private var agOrani = 0f
    /** Tablet ısındı: eğitim durur, sonra yeniden denenir. */
    @Volatile var sicak = false
    /** Kaydedilmemiş açıda, yalnız bu oturumun anları. Bellekte durur, saklanmaz. */
    private val geciciAnlar = ArrayList<ShortArray>()
    private var agYeri = 0 to 0; private var sonAni = 0L; private var sonBellekKaydi = 0L; private var agErtele = 0L
    /** Ekrandaki sorunun ya da uyarının karnesi: zamanı, rastgele mi, yöntemlerin o anki yargısı. */
    private class Bekleyen(val z: Long, val rastgele: Boolean, val yargi: FloatArray?) { val ortam = kurul.ortam; val isi = kurul.isi }
    private var bekleyen: Bekleyen? = null
    /**
     * Derin çalışmada ya da ekran kapalıyken, kullanıcıya gösterilmeden ayrılan an. Yöntemlerin yargısı, ortamı ve kaydı o sırada alınır:
     * yanıt, sorulduğu saatin değil o anın kararını değerlendirir. Yalnız sayılar tutulur, diske yazılmaz.
     */
    private class AyrilanAn(val b: Bekleyen, val derin: Boolean, val isi: Int, val yer: Int, val nerede: Seyirci.Nerede, val f: FloatArray, val satirlar: List<FloatArray>, val kayit: OgrenciKaydi?) : EkransizAnlar.An { override val z get() = b.z; var ortam = b.ortam }
    private val anlar = EkransizAnlar<AyrilanAn>()
    /** Yanıtlanmış anların hiçbirine benzemeyen davranış kaç denetimdir sürüyor. Denetim on saniyede bir. */
    private var yeniSayisi = 0
    private var secimGunu = 0L; private var secimSayisi = 0

    /** Etiketçilerin dosyaları okundu. Ölçümde beklenmez, boşta eğitim boş arşivle başlamasın diye bakılır. */
    private var etiketHazir = false
    private fun agYukle() { val no = ++agNo; anlar.sil(); bellek = null; kurul = Kurul(); motor.kurul = kurul; etiketHazir = false; etiketleyici.yukle(); ogrenci.yukle()
        // Etiketçiler aynı iş parçacığında, bundan önce sıraya girdi.
        ogrenen.execute { synchronized(this) { if (no == agNo) etiketHazir = true } }
        yazan.execute { val b = agDepo.bellek(); val m = agDepo.model(); val k = agDepo.karne(); val ku = agDepo.kurul(); val eski = m == null && agDepo.modelEski()
            synchronized(this) { if (no == agNo) { if (eski) ayar.sakla(AG_HEMEN, "1"); bellek = b; karne = k; kurul = ku; motor.kurul = ku; motor.ag = m; karneIsle(); kurulOgren(false) } } } }

    /** Soruya yanıt geldi: üyelerin o anki yargısı kurula yazılır. oturum: serbest eğitimin başlangıcı, olağan soruda 0. */
    private fun kurulEkle(z: Long, rastgele: Boolean, etiket: Int, v: FloatArray, ortam: Int, isi: Int, oturum: Long = 0L) {
        val k = kurul
        k.ekle(Kurul.not(z, rastgele, etiket, v, k.baglam(z, v[11], v[12], ortam, isi), oturum)); kurulOgren(true)
    }
    /** Öğrenme yazan iş parçacığında yapılır, sonuç kilit altında yerine konur. */
    private fun kurulOgren(yaz: Boolean) { val k = kurul; val l = ArrayList(k.notlar); val b = k.belgeler; val m = if (yaz) k.yaz() else null; val no = agNo; val t = simdi()
        yazan.execute { if (no != agNo) return@execute; m?.let { agDepo.kurulYaz(it) }
            val d = try { Kurul.ogren(l, t, b) } catch (e: Exception) { Log.e("Cinar", "kurul", e); null }
            synchronized(this) { if (no == agNo && kurul === k) { k.durum = d; karneIsle() } } } }

    /** Kurul etkinse ya da ağ sözünü sınavıyla aldıysa derin ağın payını Kurul tartar: karnenin çarpanı ikinci kez uygulanmaz. */
    private fun karneIsle() { val t = simdi(); motor.agCarpani = if (kurul.durum?.etkin == true || kurul.belgeler[Kurul.DERIN] != null) 1f else karne.derinCarpani(t); motor.denge = karne.denge(t) }

    private var belgeAg: AgModeli? = null; private var belgeDavranis: Davranis? = null; private var belgeSeyir: SeyirModeli? = null; private var belgeKurul: Kurul? = null; private var belgeOgrenci: OgrenciModeli.Sinav? = null
    /** Üyelerden birinin modeli değiştiyse sınavı kurula verilir: söz hakkı eğitim biter bitmez oradan gelir. */
    private fun belgeBak(t: Long) {
        val a = motor.ag; val d = motor.davranis; val s = seyirci.model; val k = kurul; val o = ogrenci.konusan
        if (!ogrenci.hazir) return
        if (a === belgeAg && o?.belge === belgeOgrenci && d === belgeDavranis && s === belgeSeyir && k === belgeKurul) return
        belgeAg = a; belgeOgrenci = o?.belge; belgeDavranis = d; belgeSeyir = s; belgeKurul = k; var degisti = false
        d?.sonuc?.let { if (k.belgele(Kurul.HAREKET, t, it.sinavOdak, it.sinavDagilma)) degisti = true }
        // 4.7'ye dek öğrenci derin ağın yerinde konuşabiliyordu. O belge kalkar, derin ağınki bugünün sürümüyle başlar: eski yanıtlar onu az anlatır.
        val bos = AgModeli.Sayi(0, 0); val eskiYer = ayar.oku(OGRENCI_SOZU) != null
        if (eskiYer) { ayar.sakla(OGRENCI_SOZU, null); if (k.belgele(Kurul.DERIN, t, bos, bos)) degisti = true }
        a?.sonuc?.let { if (k.belgele(Kurul.DERIN, if (eskiYer) t else it.z, it.sinavOdak, it.sinavDagilma)) degisti = true }
        if (k.belgele(Kurul.OGRENCI, o?.model?.sonuc?.z ?: t, o?.belge?.odak ?: bos, o?.belge?.dagilma ?: bos)) degisti = true
        s?.sonuc?.let { if (k.belgele(Kurul.SEYIR, it.z, it.oturumOdak, it.oturumDagilma)) degisti = true }
        if (degisti) { karneIsle(); kurulOgren(true) }
    }

    /** Saniyede bir: anları belleğe yazar, günde ve haftada bir eğitir. */
    private fun agBak(t: Long) {
        val b = bellek ?: return
        belgeBak(t)
        val y = isler.secili.id to motor.yer
        motor.yanitlananAl()?.let { q -> val u = bekleyen ?: Bekleyen(t, false, null); bekleyen = null
            seyirci.yanit(u.z, q.etiket, !u.rastgele)
            // Süren serbest eğitimde aynı yanıt onun masasına yazılmıştır.
            if (motor.ayar.egitim && motor.serbest == null) etiketleyici.gunlukYanit(u.z, q.etiket, u.rastgele)
            u.yargi?.let { v -> karne.ekle(Karne.Not(u.z, u.rastgele, q.etiket, v[0], v[1], v[2], v[3], v[4])); karneIsle(); val m = karne.yaz(); yazan.execute { agDepo.karneYaz(m) }; kurulEkle(u.z, u.rastgele, q.etiket, v, u.ortam, u.isi) }
            if (motor.ayar.egitim) ogrenci.yanit(u.z - 59_000, u.z, q.etiket, u.yargi?.get(3) ?: Float.NaN, y.first, y.second)
            if (y.second != 0 && motor.ayar.egitim) { b.ekle(u.z, y.first, y.second, q.etiket, !u.rastgele, q.satirlar); bellekSakla(t) } }
        // Saat geri alındıysa gelecekte kalan zamanlar beklemeyi günlerce uzatmasın.
        if (sonAni > t + ANI_ARASI) sonAni = 0L; if (sonBellekKaydi > t) sonBellekKaydi = 0L; if (agErtele > t + ERTELE) agErtele = 0L
        if (y != agYeri) { agYeri = y; geciciAnlar.clear(); yeniSayisi = 0; motor.agBaglamKoy(y.first, y.second, if (y.second == 0) null else b.baglam(y.first, y.second), false) }
        if (motor.evre != Evre.OLCUYOR || hafizaIsi != y.first) return
        if (y.second == 0) {
            // Yeni açı daha kaydedilmedi, "Kendini eğitme" kapalıyken hiç kaydedilmez. Olağan hâl bu oturumdan çıkar.
            if (t - sonAni > 60_000L && geciciAnlar.size < 60 && motor.odakta) motor.sonPencere(true)?.let { p -> sonAni = t; geciciAnlar.add(Ani.sikistir(p)); if (geciciAnlar.size >= 8) motor.agBaglamKoy(y.first, 0, Ani.baglam(geciciAnlar), true) }
            return
        }
        if (t / 1000 % 1_800 == 0L) motor.agBaglamKoy(y.first, y.second, b.baglam(y.first, y.second), false)
        if (motor.ayar.egitim && t - sonAni > ANI_ARASI) motor.sonPencere()?.let { p -> sonAni = t + kotlin.random.Random.nextLong(60_000L); b.ekle(Ani(t, y.first, y.second, Etiket.YOK, 0, false, Ani.sikistir(p))) }
        if (t / 1000 % 10 == 0L) yeniSayisi = if ((motor.sonPencere()?.let { b.yenilik(y.first, y.second, it) } ?: 0f) > YENI_ESIK) yeniSayisi + 1 else 0
        if (t - sonBellekKaydi > 900_000L && b.degisen.isNotEmpty()) bellekSakla(t)
        agEgit(t, b)
        if (motor.ayar.egitim && motor.ileri == null && motor.serbest == null) ogrenci.bak(t, agEgitiyor || seyirci.egitiyor || davraniyor)
    }

    private fun bellekSakla(t: Long) { val b = bellek ?: return; sonBellekKaydi = t; if (b.degisen.isEmpty()) return
        // Haftalar tek tek, yazan iş parçacığında dosya biçimine çevrilir.
        val h = b.degisen.toSet(); val m = b.anilar.filter { it.hafta in h }.groupBy { it.hafta }; b.degisen.clear(); val no = agNo; yazan.execute { for (q in h) if (no == agNo) agDepo.bellekYaz(mapOf(q to m[q]?.let(Bellek::yaz))) } }

    private fun agGunlugu(): List<AgTakvim.Not> = AgTakvim.oku(ayar.oku(AG_GUNLUK))

    /**
     * İnce ayar ve baştan eğitimin vakti [AgTakvim] içindedir. Baştan eğitim bütün bellekledir.
     * İleri eğitimden sonra beklenmez. Eğitim ölçümü durdurmaz, eldeki ağ yeni ağ kapıdan geçene kadar çalışır.
     * dur: eğitimi başlatanın durdurma isteği, null: yok (olağan ölçüm). İstekle duran eğitim ertelenmez, ara kaydından hemen sürdürülebilir.
     */
    private fun agEgit(t: Long, b: Bellek, dur: (() -> Boolean)? = null) {
        if (agEgitiyor || sicak || agErtele - t in 1..ERTELE || !motor.ayar.egitim || motor.ileri != null || davraniyor || ogreniyor || motor.fotoModu || motor.ogretim) return
        val g = agGunlugu(); val yanitlar = b.yanitlar; val hemen = ayar.oku(AG_HEMEN) != null
        val haftalikVakti = motor.ag == null || AgTakvim.haftalikVakti(g, t, yanitlar)
        if (!hemen && !AgTakvim.gunlukVakti(g, yanitlar, t)) { agErtele = t + 60_000L; return }
        // Haftalık eğitim dakikalar sürer, kapanınca biten bölümden sonrası sürdürülür. İki kez hiçbir bölümü bitmeden kapandıysa o gün için kısa olan yapılır.
        // Boşta kapanan eğitim ayrı sayılır: ölçümdeki eğitimi kısaltmasın, baştan eğitim isteğini ince ayara harcamasın.
        val yarimAdi = if (dur == null) AG_YARIM else AG_YARIM_BOSTA
        val bugun = Analiz.gunBasi(t); val yarim = ayar.oku(yarimAdi)?.split(' ')?.takeIf { it.size == 2 && it[0] == "$bugun" }?.get(1)?.toIntOrNull() ?: 0
        val haftalik = motor.ag == null || ayar.oku(AG_HEMEN)?.startsWith(GERI) == true || (hemen || haftalikVakti) && yarim < 2
        if (dur != null && yarim >= 2 && (hemen || haftalikVakti)) return
        if (haftalik) ayar.sakla(yarimAdi, "$bugun ${yarim + 1}")
        agOrani = 0f; val im = ayar.oku(AG_HEMEN)
        val no = agNo; val once = motor.ag.takeIf { im?.startsWith(GERI) != true }; val canli = karne.notlar.associate { it.z to it.derin }
        val yerler = isler.liste.flatMap { i -> isler.yerler.map { i.id to it.id } }; val tarih = yerler.associateWith { (i, y) -> isler.ileriOzet(i, y)?.get(0) ?: 0L }
        val acik = if (hafizaIsi != 0 && motor.yer != 0) Triple(hafizaIsi to motor.yer, ArrayList(motor.hafiza.bloklar), motor.hafiza.takeIf { it.fotoYuklu }?.fotolar) else null; val hafizalar = isler.hafizaMetinleri(); val kayitli = isler
        val arsiv = etiketleyici.arsiv; val etiketci = etiketleyici.model
        agEgitiyor = true
        agci.execute {
            val c = try {
                // Etiketçilerin denetimi kötüyse etiketleri hiç girmez, yetene dek yarım girer. Ağların oyu verilmez: derin ağ kendi tahminini öğrenmez.
                val guven = etiketci.denetim.pay(etiketci.oncelik)
                val yumusak = if (guven == 0f) null else { q: List<OyArsivi.Yanit> -> arsiv.yumusak(q, etiketci.denetim, etiketci.oncelik, etiketci.hafiza).map { OyArsivi.Etiketi(it.oturum, it.z, it.p, it.agirlik * guven) } }
                // Eğitimin gördüğü anlar dosyada da dursun: uygulama kapanırsa ara kayıt aynı veriyle sürdürülür.
                val cikan = Bellek.fazla(synchronized(this) { b.kopya() }); val anilar = synchronized(this) { if (no == agNo) { b.cikar(cikan); bellekSakla(t) }; b.kopya() }
                val ara = if (!haftalik) null else AgEgitimi.Ara(if (im?.startsWith(GERI) == true) null else agDepo.ara()) { m -> ayar.sakla(yarimAdi, null); yazan.execute { if (no == agNo) agDepo.araYaz(m) } }
                // Kaydın yapıldığı günlerin fotoğrafları, o kaydı sınarken sayılmaz.
                val fotolar = agFotolari(hafizalar, acik, kayitli); val serbestGun = agDepo.ogrenciGunleri('k'); val ileriGun = agDepo.ogrenciGunleri('i'); val pay = akislar.egitimPayi(yerler); val k = yerler.mapNotNull { (i, y) -> akislar.egitim(i, y, pay)?.let { AgEgitimi.Kayit(i, y, it, tarih[i to y] ?: 0L, fotolar[i to y]?.second.orEmpty() + ileriGun[i to y].orEmpty()) } } + yerler.mapNotNull { (i, y) -> akislar.serbest(i, y, pay)?.let { AgEgitimi.Kayit(i, y, it, akislar.serbestAni(i, y), serbestGun[i to y].orEmpty()) } }
                AgEgitimi.egit(anilar, k, once, haftalik, t, canli, if (haftalik) 2 else 1, { agOrani = it }, ara, fotolar.mapValues { it.value.first }, { y, e, son -> yazan.submit(Runnable { }).get(); agDepo.agDuyulari(y, e, son) }, yumusak) { sicak || no != agNo || dur?.invoke() == true }
            } catch (e: Throwable) { Log.e("Cinar", "derin ağ", e); null }
            synchronized(this) {
                agEgitiyor = false
                if (no != agNo) return@synchronized
                if (c?.neden == AgEgitimi.Neden.DURDU && dur?.invoke() == true && !sicak) {
                    // Sayılan, uygulamayı kapatan eğitimdir. İstekle duran sayılmaz.
                    if (haftalik && ayar.oku(yarimAdi) != null) ayar.sakla(yarimAdi, if (yarim == 0) null else "$bugun $yarim"); return@synchronized
                }
                if (c == null || c.neden == AgEgitimi.Neden.DURDU) { agErtele = simdi() + ERTELE; return@synchronized }
                // İstek ancak eğitim bitince silinir: uygulama yarıda kapanırsa unutulmaz. Eğitim sürerken yeni istek geldiyse o kalır.
                agBiten++; ayar.sakla(yarimAdi, null); if (ayar.oku(AG_HEMEN) == im) ayar.sakla(AG_HEMEN, null)
                if (haftalik) agAraSil()
                // Geri alınan kaydın modeli, yerine yenisi çıkmasa da kullanılmaz.
                if (im?.startsWith(GERI) == true && c.model == null) { agDepo.modelYaz(null); motor.ag = null }
                c.model?.yalniz(isler.liste.map { it.id }.toSet(), isler.yerler.map { it.id }.toSet())?.let { m -> agDepo.modelYaz(m); motor.ag = m }
                val s = c.aday
                val bos = AgModeli.Sayi(0, 0); ayar.sakla(AG_GUNLUK, AgTakvim.yaz(g + AgTakvim.Not(t, haftalik, c.neden.ordinal, s?.odak ?: bos, s?.dagilma ?: bos, s?.gunYeter == true, c.sure)))
                if (c.model != null) soyle("Derin öğrenme güncellendi", 40)
                dinleyici?.degisti()
            }
        }
    }

    /** Kullanıcının etiketlediği fotoğraflar ve ileri eğitimin yapıldığı günler, iş ve açı başına. Kayıtlı hafızalar kilit dışında çözülür. */
    private fun agFotolari(metinler: Map<Pair<Int, Int>, String>, acik: Triple<Pair<Int, Int>, List<com.tarikbulbul.cinar.cekirdek.Blok>, FotoKumesi?>?, kayitli: Isler): Map<Pair<Int, Int>, Pair<List<AgFoto>, Set<Long>>> {
        val s = HashMap<Pair<Int, Int>, Pair<List<AgFoto>, Set<Long>>>()
        for (y in metinler.keys + setOfNotNull(acik?.first)) { val a = acik?.takeIf { it.first == y }; val l = a?.second ?: metinler[y]?.let { com.tarikbulbul.cinar.cekirdek.Hafiza.oku(it)?.bloklar } ?: continue
            val f = a?.third ?: kayitli.fotoKumesi(y.first, y.second)
            // Çeliştiği için ayrılmış fotoğraf ağa da girmez.
            s[y] = f.hepsi().filter { !it.ayri }.map { AgFoto(it.an, it.dagilma, it.z) } to l.filter { it.ileri }.map { it.son / GUN }.toSet() }
        return s
    }

    /** Beklemeden baştan eğitim ister. Yapılmamış bir geri alma isteği varsa yeni istek onu yutmaz. */
    private fun agIste(geri: Boolean) { ayar.sakla(AG_HEMEN, (if (geri || ayar.oku(AG_HEMEN)?.startsWith(GERI) == true) GERI else "") + simdi()); agErtele = 0L; agAraSil() }
    private fun agAraSil() { val no = agNo; yazan.execute { if (no == agNo) agDepo.araYaz(null) } }

    /** İş ya da açı silindi: anları, yanıtları ve modeldeki olağan hâli de gider. */
    private fun agCikar(isi: Int?, yer: Int?) { bellek?.sil(isi, yer); etiketleyici.cikar(isi, yer); ogrenci.cikar(isi, yer, true); bellekSakla(simdi()); agYeri = -1 to 0
        anlar.cikar { (isi == null || it.isi == isi) && (yer == null || it.yer == yer) }
        if (isi != null && kurul.degistir(Kurul.IS, isi, -1)) kurulOgren(true)
        motor.ag?.yalniz(isler.liste.map { it.id }.toSet(), isler.yerler.map { it.id }.toSet())?.let { m -> motor.ag = m; val no = agNo; yazan.execute { if (no == agNo) agDepo.modelYaz(m) } } }

    private fun agSil(arsivDe: Boolean = true) { agNo++; etiketHazir = true; bellek = Bellek(); karne = Karne(); kurul = Kurul(); motor.kurul = kurul; serbest?.s?.yargiSil(); motor.ag = null; agYeri = -1 to 0; bekleyen = null; anlar.sil(); ayar.sakla(AG_GUNLUK, null); ayar.sakla(AG_HEMEN, null); ayar.sakla(AG_YARIM, null); ayar.sakla(AG_YARIM_BOSTA, null); karneIsle(); seyirci.sil(); etiketleyici.sil(); ogrenci.sil(arsivDe); yazan.execute { agDepo.sil(arsivDe) } }
    /** Kullanıcı derin öğrenmeyi baştan başlatır. İleri eğitim kayıtları ve hece arşivi kalır, yeniden kullanılır. */
    @Synchronized fun agSifirla() { agSil(false); if (isler.liste.any { i -> isler.yerler.any { akislar.veriVar(i.id, it.id) } }) ayar.sakla(AG_HEMEN, "1") }

    /** Kullanıcı eğitimi yineletir: eski kayıtlar ve sonradan eklenenler birlikte öğrenilir, hiçbir şey silinmez. Eldeki ağ, yenisi sınavını geçene kadar durur. */
    @Synchronized
    fun agYinele(): String {
        if (!ayar.dikkatAyari().egitim) return "Kendini eğitme kapalı"
        if (agEgitiyor) return "Eğitim sürüyor"
        if (bellek?.yanitlar.isNullOrEmpty() && isler.liste.none { i -> isler.yerler.any { akislar.veriVar(i.id, it.id) } }) return "Eğitilecek örnek yok"
        // Bekleyen istek varsa onun ara kaydı korunur.
        if (ayar.oku(AG_HEMEN) == null) agIste(false) else agErtele = 0L
        ayar.sakla(AG_YARIM, null); ayar.sakla(AG_YARIM_BOSTA, null); seyirci.agirIste(simdi())
        return if (sicak) "Tablet soğuyunca eğitilecek" else if (takip.durum == Durum.MASADA && motor.evre == Evre.OLCUYOR) "Eğitim istendi" else "Ölçüm sürerken ya da şarjda boştayken eğitilecek"
    }

    // ---- Ağır eğitimlerin sırası ve boşta eğitim ----

    /** Sonuna varan eğitimler, süreç açıldığından beri. */
    private var agBiten = 0; private var davranisBiten = 0
    private fun bitenler() = intArrayOf(agBiten, seyirci.biten, ogrenci.bitirilen, davranisBiten)
    /** Modellerden biri eğitiliyor. Durdurma isteğinden sonra, son eğitim elindekini bırakana dek doğru kalır. */
    val agirSuruyor: Boolean @Synchronized get() = agEgitiyor || seyirci.egitiyor || ogrenci.egitiyor || davraniyor || ogreniyor

    /**
     * Sırası gelen tek ağır eğitimi başlatır: derin ağ, Seyir, öğrenci, hareket modeli. Biri sürüyorsa yenisini başlatmaz. Vakit kuralları
     * eğitimlerin kendisindedir, burada değişmez. dur doğru döndüğünde süren eğitim ara kaydını bırakıp durur; her eğitim kendini başlatanın
     * isteğine bakar, geri alınacak ortak bir bayrak yoktur. Kilit altında çağrılır, beklemez. Dönüş: bir eğitim sürüyor.
     */
    private fun siradakiAgir(t: Long, dur: () -> Boolean): Boolean {
        if (agirSuruyor) return true
        val b = bellek ?: return false
        agEgit(t, b, dur)
        if (!agirSuruyor) seyirci.bak(t, motor.ayar.egitim, dur, ::seyirKayitlari)
        if (!agirSuruyor && motor.ayar.egitim) ogrenci.bak(t, false, dur)
        if (!agirSuruyor && motor.ayar.egitim && !sicak) davranisSiradaki(t, dur)
        return agirSuruyor
    }

    /** Boşta işin başındaki sayılar, null: iş sürmüyor ya da daha eğitime bakılmadı. */
    private var bostaBasi: IntArray? = null

    /** null: eğitime bakılabilir. Ölçüm sürerken ısıyı servis yazar, ona dokunulmaz. */
    private fun bostaEngeli(isindi: Boolean): BostaHal? {
        if (takip.durum != Durum.BOSTA || hazirlik || aktariliyor || !motor.ayar.egitim) return BostaHal.ENGEL
        sicak = isindi
        return if (isindi) BostaHal.SICAK else if (bellek == null || !etiketHazir || !seyirci.hazir || !ogrenci.hazir) BostaHal.YUKLENIYOR else null
    }

    /**
     * Tablet şarjda ve boştayken birkaç saniyede bir, [BostaEgitim]in iş parçacığından. Ölçüm gerekmeden sırası gelen eğitimi başlatır, yeni eğitim
     * nedeni üretmez. Ölçümden önce çağrıldıysa Seyir'in fotoğrafları, ölçümün ilk açacağı açıdan gelir.
     */
    fun bostaTik(isindi: Boolean, dur: () -> Boolean): BostaHal {
        val y = synchronized(this) { bostaEngeli(isindi)?.let { return it }; if (seyirci.fotoBelli) null else seyirci to isler.yerlesimler() }
        if (y != null) {
            val son = ayar.oku(SON_YER)?.toIntOrNull() ?: 0; val l = y.second.filter { !it.hafiza.bos }
            val f = ((l.firstOrNull { it.konum == son } ?: l.firstOrNull())?.hafiza ?: Hafiza()).fotolar; f.temsilYenile()
            synchronized(this) { if (y.first === seyirci && !seyirci.fotoBelli) seyirci.fotoKoy(f) }
        }
        return synchronized(this) {
            bostaEngeli(isindi)?.let { return it }
            if (bostaBasi == null) bostaBasi = bitenler()
            val t = simdi()
            if (dur()) BostaHal.BITTI else if (siradakiAgir(t, dur)) BostaHal.CALISIYOR else if (seyirci.alistirmaArasi(t)) BostaHal.ARA else BostaHal.BITTI
        }
    }

    /** Boşta iş bitti, eğitimi durdu. Isı artık ölçülmüyor: eski değer bir sonraki ölçümü bekletmesin. */
    @Synchronized
    fun bostaBitti(sonuc: BostaSonuc) {
        if (takip.durum == Durum.BOSTA) sicak = false
        val once = bostaBasi ?: return; bostaBasi = null; val son = bitenler()
        val l = BOSTA_ADI.indices.filter { son[it] > once[it] }.map { BOSTA_ADI[it] }
        if (l.isNotEmpty() || sonuc != BostaSonuc.TAMAM) ayar.sakla(BOSTA_SON, "${simdi()} ${sonuc.name} ${l.joinToString(",")}")
    }

    /**
     * Boşta eğitimin son hâli ve bekleyen işler. son: 0 hiç olmadı. sonuc: [BostaSonuc] adı ya da boş. yapilan: o işte sonuna varanlar. suren: şimdi eğitilen ya da boş.
     * bekleyen: vakti gelmiş olanlar; "alistirma" Seyir'in yarım kalan etiketsiz alıştırmasıdır. hazir: dosyalar okunmadıysa bekleyen boştur.
     */
    @Synchronized
    fun bostaJson(): String {
        val t = simdi(); val p = ayar.oku(BOSTA_SON)?.split(' ')?.takeIf { it.size == 3 }; val b = bellek
        val bekleyen = listOfNotNull("derin".takeIf { b != null && (ayar.oku(AG_HEMEN) != null || AgTakvim.gunlukVakti(agGunlugu(), b.yanitlar, t)) }, "seyir".takeIf { seyirci.bekliyor(t) }, "alistirma".takeIf { seyirci.alistirmaArasi(t) }, "ogrenci".takeIf { ogrenci.bekliyor(t) }, "hareket".takeIf { davranisEski })
        return JSONObject().put("son", p?.get(0)?.toLongOrNull() ?: 0L).put("sonuc", p?.get(1) ?: "").put("yapilan", JSONArray(p?.get(2)?.split(',')?.filter { it.isNotEmpty() }.orEmpty()))
            .put("suren", if (agEgitiyor) "derin" else if (seyirci.egitiyor) "seyir" else if (ogrenci.egitiyor) "ogrenci" else if (davraniyor) "hareket" else "")
            .put("bekleyen", JSONArray(if (motor.ayar.egitim) bekleyen else emptyList<String>())).put("hazir", b != null).toString()
    }

    @Synchronized
    fun agJson(): String {
        val t = simdi(); val b = bellek; val m = motor.ag?.sonuc; val k = karne.toplam(t)
        fun h(x: Karne.Hafta) = JSONObject().put("bas", (x.hafta * 7L - 3) * GUN).put("yanit", x.yanit).put("dogru", x.dogru).put("iyimser", x.iyimser).put("kati", x.kati)
        return JSONObject().put("egitiyor", agEgitiyor).put("oran", (agOrani * 100).toInt()).put("acik", motor.ayar.egitim)
            .put("odak", b?.sayi(Etiket.ODAK) ?: 0).put("dagilma", b?.sayi(Etiket.DAGILMA) ?: 0).put("ani", b?.anilar?.size ?: 0).put("ogrenci", ogrenci.json()?.put("pay", if (takip.durum == Durum.MASADA && motor.ogrenciPayi() > 0f) (motor.kararPayi(Kurul.OGRENCI) * 100).toInt() else -1) ?: JSONObject.NULL)
            .put("model", m?.let { fun q(x: AgModeli.Sayi) = JSONArray().put(x.dogru).put(x.n)
                JSONObject().put("gunOdak", q(it.gunOdak)).put("gunDagilma", q(it.gunDagilma)).put("gun", it.gun).put("oturumOdak", q(it.oturumOdak)).put("oturumDagilma", q(it.oturumDagilma)).put("nadir", q(it.nadir)).put("aciOdak", q(it.aciOdak)).put("aciDagilma", q(it.aciDagilma)).put("yeter", it.gunYeter).put("oturumlu", motor.ag?.oturumlu == true) } ?: JSONObject.NULL)
            .put("pay", if (takip.durum == Durum.MASADA && motor.agKarar != null) (motor.kararPayi(Kurul.DERIN) * 100).toInt() else -1).put("denge", motor.denge.toDouble())
            .put("karsi", karne.karsi(t).let { JSONObject().put("n", it.n).put("derin", it.derin).put("eski", it.eski).put("yeter", it.yeter).put("iyi", it.derinIyi) }).put("toplam", h(k)).put("haftalar", JSONArray().also { a -> karne.haftalar(t, 8).reversed().forEach { a.put(h(it)) } })
            .put("gunluk", JSONArray().also { a -> agGunlugu().takeLast(6).reversed().forEach { a.put(JSONArray().put(it.z).put(if (it.haftalik) 1 else 0).put(AgEgitimi.Neden.entries.getOrNull(it.neden)?.name ?: "").put(JSONArray().put(it.odak.dogru).put(it.odak.n)).put(JSONArray().put(it.dagilma.dogru).put(it.dagilma.n)).put(it.sure)) } }).toString()
    }

    val durum: Durum @Synchronized get() = takip.durum
    val calisiyor: Boolean get() = durum != Durum.BOSTA

    // ---- Komutlar ----

    @Synchronized
    fun basla(sonOgrenilen: Boolean) {
        if (takip.durum != Durum.BOSTA) return
        saatFarki = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        yarim = null; Kesinti.kapat()
        takip.tolerans = ayar.tolerans
        odakOmru = Analiz.odakOmru(Analiz.oturusEgrisi(depo.dakikalar(simdi() - 60 * GUN)))
        degerlendirme = null; uyari = null; bekleyenYer = null; molaBitis = 0; puanlar.clear(); sonlar.clear(); anlar.birak(); sorAra = 0L
        takip.basla(simdi())
        seyirci.basla(simdi())
        dikkatiKur(sonOgrenilen)
        // Baştan öğreniliyorsa yeni bir oturumdur, öncekinin örnekleri bırakılır.
        if ((motor.evre == Evre.OGRENIYOR || motor.evre == Evre.TANIYOR) && motor.tur != Ogrenme.EKLE) { oturumOrnekleri.clear(); oturumHaritalari.clear(); modeliKur() }
        yazilanOdak = motor.odaklar.size
        if (ogretimIstegi) { ogretimIstegi = false; motor.ogretimBasla() }
    }

    private fun dikkatiKur(atla: Boolean) {
        ileriKapat(); serbestKes()
        motor.ayar = ayar.dikkatAyari()
        if (!ayar.dikkat) { motor.kapat(simdi()); return }
        // Her oturum kendi ilk dakikalarını öğrenir. Yarım saat içinde geri dönüldüyse aynı oturum sayılır.
        val yakin = simdi() - (ayar.oku(SON_KULLANIM + isler.secili.id)?.toLongOrNull() ?: 0L) < 30 * 60_000L
        val o = oturumHaritalari[isler.secili.id]
        hafizaIsi = isler.secili.id
        davranisYeri = 0 to 0; agYeri = -1 to 0
        motor.basla(isler.yerlesimler(), o?.first ?: ayar.oku(SON_YER)?.toIntOrNull() ?: 0, isler.ogretilecek(), atla || yakin, o?.second ?: emptyList())
        modeliKur()
        if (motor.evre == Evre.OGRENIYOR && motor.tur == Ogrenme.EKLE) soyle("Şimdi: ${motor.hedef.ad}", 30)
    }

    /** Motordaki eğitim hangi işin. */
    private var hafizaIsi = 0

    private fun haritalariSakla() {
        // Eğitim kapalıyken yeni bir açıda öğrenilen yalnızca o oturum içindir. Durduktan sonra iş değiştiyse eldeki eğitim öteki işindir.
        if (motor.hafiza.bos || !motor.saklanir || hafizaIsi != isler.secili.id) return
        if (motor.yer == 0) { val once = isler.yerler.map { it.id }; isler.yerBul(motor.yerGovde).let { motor.yerAta(it.id, it.ad) }; (once - isler.yerler.map { it.id }.toSet()).forEach { agCikar(null, it) } }
        isler.sakla(motor.yer, motor.hafiza)
        ayar.sakla(SON_YER, motor.konumNo.toString())
    }

    private fun alanlariSakla() {
        haritalariSakla()
        ayar.sakla(OLASILIK, motor.olasilik.yaz())
        // Yarım kalan öğrenme sayılmaz. Sonraki oturum baştan öğrenir.
        if (motor.evre != Evre.OLCUYOR) return
        ayar.sakla(SON_KULLANIM + isler.secili.id, simdi().toString())
        oturumHaritalari[isler.secili.id] = motor.konumNo to motor.alanlar
    }

    /** Gündelik bir iş için ara. Dağılma, dışarıda ya da mola olarak sayılmaz. */
    @Synchronized
    fun duraklat() {
        if (takip.durum == Durum.BOSTA || takip.durum == Durum.DURAKLATILDI || derin.surer) return
        alanlariSakla()
        takip.duraklat(simdi()); molaBitis = 0; araBasi = simdi()
    }

    @Synchronized
    fun devam() {
        if (takip.durum != Durum.DURAKLATILDI) return
        if (araBasi > 0) soyle("Ara: ${Metin.sure(simdi() - araBasi)}", 20)
        // Öğrenme uzun bir arayla bölündüyse eski ve yeni oturuş karışmasın.
        if (araBasi > 0 && simdi() - araBasi > 10 * 60_000L) motor.ogrenmeyiYinele()
        araBasi = 0
        takip.devam(simdi())
    }

    // ---- Derin çalışma ----

    /** Beklenmedik biçimde kesilen ölçüm: son kayıt anı ve derin çalışmanın saklanan hâli. */
    private var yarim: Pair<Long, String?>? = null
    /** Kesileli çok olmadıysa kaldığı yerden sürdürülebilir. */
    val surdurulebilir: Boolean @Synchronized get() = takip.durum == Durum.BOSTA && Kesinti.kart() != null && yarim.let { it != null && System.currentTimeMillis() - it.first < 45 * 60_000L }

    /** Servis başlamadan hemen önce çağrılır. Derin çalışma sürüyorduysa aynı başlangıçla sürer, kaydı da tek kalır. */
    @Synchronized
    fun surdur() {
        val m = yarim?.second
        yarim = null; Kesinti.kapat()
        if (m != null && derin.surdur(m) { takip.masada(it, simdi()) }) { derinOzet = null; derinIzinsiz = false; ayar.sakla(DERIN_ACIK, derin.yaz(simdi())) }
    }

    val derinde: Boolean @Synchronized get() = derin.surer
    /** Derin çalışma başladığından beri masada geçen süre. */
    val derinSure: Long @Synchronized get() = derinSuresi(simdi())
    private fun derinSuresi(t: Long) = if (derin.surer) takip.masada(derin.basi, t) else 0L
    /** Hedefin dolan payı. Hedef yoksa her saat bir tur. */
    val derinOran: Float @Synchronized get() = derinSure.let { if (derin.hedef > 0) it / (derin.hedef * 60_000f) else it % 3_600_000 / 3_600_000f }
    val derinBekleme: Int @Synchronized get() = derin.bekleme
    /** Gereken izin oturum sırasında kapatıldı mı. O zaman engelleme çalışmaz, ekranda yazar. */
    @Volatile var derinIzinsiz = false
    /** Yine de açılan uygulamanın kalan süresi, ms. */
    @Synchronized fun derinKalan(acik: List<String>): Long = derin.kalan(acik, simdi())

    @Synchronized
    fun derinBasla(hedefDk: Int) {
        if (derin.surer) return
        derinOzet = null; molaBitis = 0; derinIzinsiz = false
        if (uyari != null) yanitla(2)
        anlar.sil()
        derin.basla(simdi(), hedefDk, takip.durum != Durum.BOSTA)
        ayar.sakla(DERIN_ACIK, derin.yaz(simdi()))
        dinleyici?.degisti()
    }

    /** son: sayılacak bitiş anı. Ölçüm derin çalışmayla başladıysa onunla birlikte durur. */
    @Synchronized
    fun derinBitir(son: Long = simdi()) {
        if (!derin.surer) return
        odaklariYaz()
        val b = derin.basi
        val m = takip.masada(b, son)
        val od = depo.odaklar(b) + (if (motor.odakBasi in 0 until son) listOf(Dilim('o', motor.odakBasi, son)) else emptyList())
        val o = Derin.icindeki(od, b, son)
        val enUzun = od.maxOfOrNull { minOf(it.s, son) - maxOf(it.b, b) }?.coerceAtLeast(0) ?: 0
        val dk = depo.dakikalar(b - 60_000) + (if (motor.dakikadaDagilma) listOf(Dakika(son / 60_000 * 60_000, -1, 0, 0, 0)) else emptyList())
        val dagilma = Analiz.dagilmalar(takip.hepsi(son).filter { it.s > b }, od, dk, b, son)[0].toInt()
        val durmali = !derin.olcumVardi
        val k = derin.bitir(son, isler.secili.id, m, o, enUzun, dagilma)
        if (k.masada >= Derin.EN_KISA) { depo.derinYaz(k); derinOzet = k }
        ayar.sakla(DERIN_ACIK, null)
        derinSor(simdi())
        if (durmali) {
            // Modeller yüklenirken vazgeçildiyse ölçüm daha başlamamıştır, servis yine de kapanır.
            if (takip.durum == Durum.BOSTA) dinleyici?.durduruldu() else durdur()
        }
        dinleyici?.degisti()
    }

    @Synchronized fun derinOzetKapat() { derinOzet = null }

    // ---- Sonradan sorulan anlar ----

    /** Sonradan sorulan anların tek kapısı: an ayırmak, sormak ve açık sorunun sürmesi buna bağlıdır. */
    private fun anSorulabilir() = ayar.sor != 0 && ayar.ekranUyari && motor.serbest == null && motor.ileri == null
    /** Derin çalışma dışında ekran kapalı ayrılan an için: özel bir durum ya da mola yok. */
    private fun ekransizOlur() = anSorulabilir() && !derin.surer && !serbestSuruyor && !ileriSuruyor && !motor.ogretim && !motor.fotoModu && molaBitis == 0L
    private fun sorulanAn(t: Long): AyrilanAn? { if (!anSorulabilir()) anlar.kapat(); return anlar.sorulan(t) }
    private fun sorBekler(t: Long) = sorAra - t in 1..SORU_ARASI

    /** Derin çalışmada, onun dışında ekran kapalıyken birkaç dakikada bir an ayrılır. Hiçbir şey sorulmaz, ses çıkmaz. */
    private fun anAyir(t: Long) {
        if (if (derin.surer) !anSorulabilir() else ekran || !ekransizOlur()) return
        if (!anlar.vakti(t)) return
        val l = motor.anSatirlari() ?: return; val n = seyirci.nerede(); if (!derin.surer && n.kisiFarkli) return
        anlar.ekle(t, AyrilanAn(Bekleyen(t, true, motor.yargi()), derin.surer, isler.secili.id, motor.yer, n, tipik(sonlar.takeLast(60)), l, ogrenci.anKaydi(t, isler.secili.id, motor.yer)))
    }

    /** Biten derin çalışmanın son dakikalarından bir an sorulur. Bitirmek için tablete uzanılan son dakika alınmaz. */
    private fun derinSor(t: Long) { if (!anSorulabilir()) anlar.birak() else if (anlar.sor(t) != null) sonUyari = t }

    /**
     * Saniyede bir. Ekran açılınca "şu an" kısa süre sorulmaz: yanıt tablete uzanmayı etiketlerdi. Vakti gelmiş soru varsa onun yerine, Çınar
     * öndeyken, ekran kapalıyken ayrılmış bir an sorulur. Ayrı bir sıklığı yoktur, olağan rastgele sorunun sırasını kullanır.
     */
    private fun ekranBak(t: Long, durum: Durum) {
        if (ekran != ekranHali) {
            ekranHali = ekran
            if (ekran) { val a = t + ACILIS_ARASI + kotlin.random.Random.nextLong(ACILIS_ARASI); sorAra = if (sorBekler(t)) maxOf(sorAra, a) else a }
            if (!derin.surer) { if (ekran) anlar.yenileriAt(t) else anlar.vaktiYenile() }
        }
        if (anlar.soru?.derin == false && (!ekran || !ekransizOlur())) anlar.kapat()
        if (!ekran || !sorBekler(t) || !AnaEkran.gorunur || durum != Durum.MASADA || motor.yaninda || uyari != null || !ekransizOlur() || sorulanAn(t) != null) return
        if (sorSiniri == 0 || sorSn < sorSiniri || t - sonUyari in 0 until SORU_ARASI || t - sonSoru in 0 until SORU_ARASI || anlar.sor(t) == null) return
        sorSn = 0; sorSiniri = 0; soruTekrar = false; sonSoru = t; sorAra = t + SORU_ARASI
        dinleyici?.degisti()
    }

    /**
     * Sonradan sorulan anın yanıtı, etiket numarası. YOK: kapat. Rastgele sorunun yanıtıyla aynı yerlere yazılır. Ölçüm durmuş ya da
     * duruş değişmiş olabilir: yanıt şimdiki ölçüme değil, yalnız ayrılan ana verilir.
     */
    @Synchronized
    fun derinYanitla(etiket: Int) {
        val t = simdi(); val q = sorulanAn(t) ?: return; anlar.kapat(); dinleyici?.degisti()
        if (etiket !in Etiket.ODAK..Etiket.DAGILMA || isler.liste.none { it.id == q.isi } || q.yer != 0 && isler.yerler.none { it.id == q.yer }) return
        gunlukHaric = t + SORU_SONRASI; sorSn = 0
        seyirci.yanit(q.z, etiket, false, q.nerede); etiketleyici.rastgele(etiket)
        depo.yanitYaz(q.z, q.f, Etiket.hedef(etiket), if (etiket == Etiket.KISMEN) 0.5f else 1f, q.isi, q.yer); modeliKur()
        q.b.yargi?.let { v -> karne.ekle(Karne.Not(q.z, true, etiket, v[0], v[1], v[2], v[3], v[4])); karneIsle(); val m = karne.yaz(); yazan.execute { agDepo.karneYaz(m) }; kurulEkle(q.z, true, etiket, v, q.ortam, q.isi) }
        if (!motor.ayar.egitim) return
        etiketleyici.gunlukYanit(q.z, etiket, true, q.isi, q.yer); if (q.yer == 0) return
        q.kayit?.let { ogrenci.yanit(q.z - 59_000, q.z, etiket, q.b.yargi?.get(3) ?: Float.NaN, q.isi, q.yer, it) }
        bellek?.let { it.ekle(q.z, q.isi, q.yer, etiket, false, q.satirlar); bellekSakla(t) }
        if (etiket == Etiket.KISMEN) return
        val a = Akis(); for ((i, v) in q.satirlar.withIndex()) a.ekle(v, i == 0)
        a.araliklar.add(Akis.Aralik(0, a.n, etiket == Etiket.DAGILMA, if (etiket == Etiket.DAGILMA) Ad.DAGILMA else Ad.ADSIZ, true))
        ogrenen.execute { akislar.yanitEkle(q.isi, q.yer, a) }; if (davranisYeri == q.isi to q.yer && akislar.veriVar(q.isi, q.yer)) davranisEski = true
    }

    /** Ekrandaki izinsiz uygulamalardan engellenecek ilki. */
    @Synchronized fun derinEngel(izinsiz: List<String>, bosluk: Boolean): String? = derin.engellenecek(izinsiz, simdi(), bosluk) { false }
    @Synchronized fun derinArala(paket: String) { derin.arala(paket, simdi()) }
    @Synchronized fun derinYineAc(paket: String) { derin.yineAc(paket, simdi()) }

    @Synchronized
    fun durdur() {
        ogretimIstegi = false; ileriIstek = null; ileriKapat(); serbestDur(); fotoKapat()
        if (derin.surer) derinBitir()
        if (takip.durum == Durum.BOSTA) return
        anlar.birak(); ogretimBitir()
        if (motor.alanlar.isNotEmpty()) alanlariSakla()
        takip.durdur(simdi())
        motor.kapat(simdi())
        ogrenci.kes(); etiketleyici.gunlukKes()
        bellekSakla(simdi())
        odaklariYaz()
        oturumBitir(simdi())
        uyari = null; molaBitis = 0; araBasi = 0; gozNoktalari = null; kutu = null; goruldu = false; sorun = null
        ayar.sakla(ACIK, null); ayar.sakla(ACIK_ODAK, null)
        saatFarki = 0L
        dinleyici?.durduruldu()
        depo.yedekle()
    }

    /** Oturum kaydı: başlat ile durdur arası, içindeki derin çalışmayla. */
    private fun oturumBitir(t: Long) {
        val b = seyirci.kaydedici.oturum; if (b == 0L) return
        seyirci.isi = isler.secili.id; seyirci.yer = motor.konumNo
        val birlesen = seyirci.bitir(t, takip.hepsi(t).filter { it.s > b }, depo.odaklar(b), depo.derinler(b).filter { it.b >= b - 60_000 }.sumOf { it.masada })
        for ((kalan, silinen) in birlesen) { serbest?.s?.ortamDegistir(silinen, kalan); anlar.soru?.let { if (it.ortam == silinen) it.ortam = kalan } }
        if (birlesen.count { (kalan, silinen) -> kurul.degistir(Kurul.ORTAM, silinen, kalan) } > 0) kurulOgren(true)
    }

    @Synchronized
    fun mola(dk: Int) {
        if (derin.surer || takip.durum == Durum.BOSTA) return
        molaBitis = simdi() + dk * 60_000L
        motor.ara(simdi()); odaklariYaz()
        if (uyari?.tur == Tur.DIKKAT) yanitla(1) else if (uyari != null) yanitla(2)
        dinleyici?.degisti()
    }

    @Synchronized fun molayiBitir() { molaBitis = 0; dinleyici?.degisti() }

    /** 0: çalışıyordum (ya da evet), 1: dalmıştım (ya da hayır), 2: yanıtsız kapat, 3: kısmen. */
    @Synchronized
    fun yanitla(y: Int) {
        val u = uyari
        val t = simdi()
        val isi = isler.secili.id
        uyari = null
        if (u != null) { gunlukHaric = t + SORU_SONRASI; dinleyici?.uyariKapandi() }
        if (u?.tur == Tur.SORU) soruTekrar = false
        // Yanıtlanan davranış, ekran kapalı ayrılmış bir anla ikinci kez sorulup yazılmasın.
        if (y != 2 && !derin.surer && (u == null || u.tur == Tur.DIKKAT || u.tur == Tur.SORU)) anlar.birak()
        if (u?.tur == Tur.SURE) { sureYaz(y); dinleyici?.degisti(); return }
        // Yanıt birkaç satır aşağıda yazılınca bekleyen boşalır.
        val soru = bekleyen?.takeIf { u?.tur == Tur.SORU && y < 2 && motor.serbest == null && motor.ayar.egitim && motor.yer != 0 && ayar.ekranUyari && !derin.surer }
        if (u == null && y != 2) bekleyen = Bekleyen(t, false, motor.yargi())
        if (y == 2 || u?.tur == Tur.YER || u?.tur == Tur.MOLA) bekleyen = null
        if (u?.tur == Tur.SORU) { val e = when (y) { 0 -> Etiket.ODAK; 1 -> Etiket.DAGILMA; 3 -> Etiket.KISMEN; else -> Etiket.YOK }; val rastgele = bekleyen?.rastgele == true
            val b = serbest?.sorular?.olaganKapandi(t, e) ?: -1
            if (b >= 0) serbest?.masa?.yanit(b, e, if (rastgele) EtiketCapasi.Tur.RASTGELE else EtiketCapasi.Tur.SECILI) else if (rastgele) etiketleyici.rastgele(e) }
        // Kullanıcı soruları yanıtlıyor: serbest eğitimde birikenler arkasından gelir.
        if (y != 2 && u != null && ekran && AnaEkran.gorunur) serbest?.sorular?.uygunAn(t)
        if (y == 3) {
            if (u?.tur == Tur.SORU) { if (u.f != null) depo.yanitYaz(t, u.f, 0.5f, 0.5f, isi, motor.yer); motor.kismen(); agBak(t); bekleyen = null; modeliKur(); sorSn = 0 }
            dinleyici?.degisti()
            return
        }
        if (u?.tur == Tur.YER) {
            if (y == 1) motor.yeniYeriReddet()
            else if (y == 0) {
                // Tablet yer değiştirdiyse yeni açı, değiştirmediyse yeni bakış alanı kaydedilir.
                motor.yeniYeriKabul(if (motor.yeniAciMi) isler.secili.alanlar.first() else isler.alanEkle("Alan ${isler.secili.alanlar.size + 1}"))
                haritalariSakla()
            }
            dinleyici?.degisti()
            return
        }
        if (u != null) {
            if (u.tur == Tur.DIKKAT) depo.uyariYanit(u.z, y)
            if (y < 2) motor.olasilik.yanit(y == 0)
            if (y < 2 && u.f != null) depo.yanitYaz(t, u.f, y.toFloat(), 1f, isi, motor.yer)
        } else if (y < 2 && sonlar.isNotEmpty()) {
            depo.yanitYaz(t, tipik(sonlar.takeLast(60)), y.toFloat(), 0.8f, isi, motor.yer)
        }
        if (y == 0) {
            val dagilma = motor.dagilmaAni
            if (dagilma < 0 && u?.tur == Tur.SORU) motor.odaktaydi()
            // Soruya "odaktaydım" demek, dağılma yoksa ölçümü baştan kurdurmaz.
            if (dagilma >= 0 || u?.tur == Tur.DIKKAT || u == null) {
                motor.calisiyordu(true)
                odaklariYaz()
                haritalariSakla()
            }
            if (dagilma >= 0) {
                depo.dakikaGecersiz(dagilma / 60_000 * 60_000)
                if (motor.odakBasi >= 0) { depo.odakSil(motor.odakBasi); odakTaze = false }
            }
            sonUyari = t
        } else if (y == 1 && (u == null || u.tur == Tur.DIKKAT || u.tur == Tur.SORU)) { motor.daldim(); haritalariSakla() }
        if (y < 2) { agBak(t); bekleyen = null; modeliKur(); sorSn = 0 }
        if (soru != null) { suresi = Triple(soru.z, isi, motor.yer); Uyari(t, Tur.SURE, Neden.SABIT, null, "Ne zamandır böyleydin?", "", "").let { uyari = it; dinleyici?.uyar(it) } }
        dinleyici?.degisti()
    }

    /** Süresi sorulan yanıt: saati, işi, açısı. */
    private var suresi: Triple<Long, Int, Int>? = null
    /** Yanıtın kapsadığı süre. Söylenen süre kabadır, başından beşte biri alınmaz. Yeni bir yanıt sayılmaz: yalnız etiketin boyu uzar. */
    private fun sureYaz(y: Int) { val q = suresi ?: return; suresi = null; seyirci.sureYaz(q.first, when (y) { 0 -> 60_000L; 1 -> 300_000L; 3 -> 900_000L; else -> 0L }); val dk = when (y) { 1 -> 5; 3 -> 15; else -> return }
        val sure = dk * 48_000L; etiketleyici.gunlukUzat(q.first, sure); ogrenci.uzat(q.first, sure, q.second, q.third) }

    // ---- İş türleri ve bakış alanları ----

    @Synchronized
    fun isSec(id: Int) {
        val suruyor = takip.durum != Durum.BOSTA
        if (id != isler.secili.id) { ileriIstek = null; ileriKapat(); serbestDur() }
        ogretimBitir(); fotoKapat()
        if (suruyor && motor.alanlar.isNotEmpty()) alanlariSakla()
        if (!isler.sec(id)) return
        fotoHazirla(); modeliKur()
        if (suruyor) { motor.ara(simdi()); odaklariYaz(); motor.kapat(simdi()); dikkatiKur(true) }
        dinleyici?.degisti()
    }

    @Synchronized fun isEkle(ad: String) { isSec(isler.ekle(ad).id) }
    @Synchronized fun isSil(id: Int) { if (isler.sil(id)) { oturumHaritalari.remove(id); agCikar(id, null) } }

    @Synchronized
    fun alanEkle(ad: String) {
        val a = isler.alanEkle(ad)
        if (takip.durum != Durum.BOSTA && ayar.dikkat) {
            val sirada = motor.evre == Evre.OGRENIYOR
            motor.alanEkle(a)
            soyle(if (sirada) "Sırada: ${a.ad}" else "Şimdi: ${a.ad}", 30)
        }
    }

    @Synchronized
    fun alanSil(id: Int) {
        if (isler.secili.alanlar.size < 2) return
        isler.alanSil(id)
        oturumHaritalari.remove(isler.secili.id)
        motor.alanSil(id)
    }

    @Synchronized
    fun alanOgren(id: Int) {
        val a = isler.secili.alanlar.firstOrNull { it.id == id } ?: return
        if (takip.durum == Durum.BOSTA || !ayar.dikkat) return
        motor.alanYenile(a)
        soyle("Şimdi: ${a.ad}", 30)
    }

    @Synchronized fun ogrenmeyiAtla() { motor.ogrenmeyiAtla(); dinleyici?.degisti() }

    @Synchronized
    fun islerJson(): String = JSONObject().put("secili", isler.secili.id).put("liste", JSONArray().also { a ->
        val suruyor = takip.durum != Durum.BOSTA
        for (i in isler.liste) a.put(JSONObject().put("id", i.id).put("ad", i.ad).put("alanlar", JSONArray().also { l ->
            for (x in i.alanlar) {
                val canli = suruyor && i === isler.secili
                l.put(JSONObject().put("id", x.id).put("ad", x.ad)
                    .put("ogrenildi", isler.ogrenildi(i.id, x.id, if (suruyor) motor.yer else 0) || (canli && motor.alanlar.any { it.id == x.id }))
                    .put("ogreniyor", canli && motor.evre == Evre.OGRENIYOR && motor.tur != Ogrenme.TAZELE && motor.hedef.id == x.id)
                    .put("yerler", JSONArray(isler.yerler.filter { isler.ogrenildi(i.id, x.id, it.id) }.map { it.ad })))
            }
        }))
    }).toString()

    // ---- Uzun eğitim ----

    /** Ölçüm başlar başlamaz eğitim de başlasın. */
    private var ogretimIstegi = false

    /** Seçilen çalışma modeliyle uzun eğitim. Ölçüm kapalıysa çağıran ayrıca başlatır. Boş metin: sorun yok. */
    @Synchronized
    fun ogretimBasla(isi: Int): String {
        if (!ayar.dikkat) return "Göz takibi kapalı"
        if (derin.surer) return "Önce derin çalışmayı bitir"
        if (takip.durum == Durum.DURAKLATILDI || molaBitis > 0) return "Önce ölçümü sürdür"
        if (motor.ileri != null || ileriIstek != null) return "Önce ileri eğitimi bitir"
        if (serbestSuruyor) return "Önce serbest eğitimi bitir"
        fotoKapat(); isSec(isi)
        if (uyari != null) yanitla(2)
        if (takip.durum == Durum.BOSTA) ogretimIstegi = true else if (!motor.ogretimBasla()) return "Yüz görünmüyor"
        dinleyici?.degisti()
        return ""
    }

    /** Kullanıcı bilerek dağılır, bu süre dağılma örneği olur. */
    @Synchronized
    fun dagilmaBasla(): String {
        sartlar()?.let { return it }
        fotoKapat()
        if (uyari != null) yanitla(2)
        if (motor.uyumda || !motor.ogretimBasla(true)) return "Önce konum tanınsın"
        dinleyici?.degisti()
        return ""
    }

    /** Örnek göstermek için gerekenler. null: tamam. */
    private fun sartlar(): String? = when {
        !ayar.dikkat -> "Göz takibi kapalı"
        derin.surer -> "Önce derin çalışmayı bitir"
        takip.durum != Durum.MASADA || molaBitis > 0 -> "Önce ölçümü başlat"
        motor.ileri != null || ileriIstek != null -> "Önce ileri eğitimi bitir"
        serbestSuruyor -> "Önce serbest eğitimi bitir"
        motor.ogretim -> "Önce süren eğitimi bitir"
        else -> null
    }

    // ---- Fotoğraflı eğitim ----

    /** Etiket bekleyen an. Görüntü yalnız bellekte durur: etiketlenince, silinince ya da pencere kapanınca yok olur. */
    private class Foto(val id: Int, val resim: ByteArray, val goz: FloatArray?, val an: DikkatMotoru.An, val t: Long, val kume: FotoKumesi) { var yargi = false; var model: Any? = this }
    private class FotoKare(val b: Bakis, val resim: ByteArray, val goz: FloatArray?)
    private val fotolar = ArrayList<Foto>(); private val fotoSeri = ArrayList<FotoKare>()
    private var fotoBas = 0L                        // sıradaki çekimin başlangıcı. 0: çekim yok
    private var fotoKalan = 0; private var fotoNo = 0; private var fotoHata = ""; private var fotoSon = 0L
    /** Seri çekim: etiketi önceden seçilmiş, çekilen doğrudan kaydedilir. null: seri yok. */
    private var fotoKotu: Boolean? = null; private var fotoAra = 0L; private var seri: Seri? = null
    /** Son serinin dökümü. Geri almak ve çelişenlere karar vermek için. no'lar: kaydedilenler; celisen: eğitim dışında bekleyenler. */
    private class Seri(val no: Int, val kotu: Boolean, val kume: FotoKumesi) { val eklenen = ArrayList<Int>(); val celisen = ArrayList<Int>(); var atlanan = 0 }

    @Synchronized
    fun fotoBasla(adet: Int, gecikme: Int): String {
        fotoAcik(gecikme)?.let { return it }
        if (fotolar.size >= FOTO_BEKLEYEN) { fotoBas = 0; return "Önce bekleyenleri etiketle" }
        fotoKotu = null; fotoAra = FOTO_ARA; fotoKalan = (if (adet <= 0) FOTO_BEKLEYEN else adet).coerceAtMost(FOTO_BEKLEYEN - fotolar.size)
        return ""
    }

    /** adet 0: durdurulana kadar. */
    @Synchronized
    fun fotoSeri(kotu: Boolean, adet: Int, gecikme: Int, ara: Int): String {
        fotoAcik(gecikme)?.let { return it }
        fotoKotu = kotu; fotoAra = ara.coerceIn(1, 10) * 1000L; fotoKalan = if (adet <= 0) Int.MAX_VALUE else adet
        seri = Seri((fotoSon / 1000).toInt(), kotu, motor.hafiza.fotolar)
        return ""
    }

    private fun fotoAcik(gecikme: Int): String? {
        sartlar()?.let { return it }
        if (!motor.fotoAc()) return if (motor.ayar.egitim) "Önce konum tanınsın" else "Kendini eğitme kapalı"
        if (uyari != null) yanitla(2)
        fotoSon = simdi(); fotoHata = ""; fotoSeri.clear(); fotoBas = fotoSon + gecikme.coerceIn(1, 30) * 1000L
        return null
    }

    /** Çekim durur. Çekilmiş olanlar kalır. */
    @Synchronized
    fun fotoDur() {
        if (fotoBas == 0L) return
        fotoSeri.clear(); fotoBas = 0; fotoKalan = 0; fotoSon = simdi()
        if (fotoKotu != null) { fotoKotu = null; haritalariSakla(); dinleyici?.fotoCekildi() }
    }

    /** Uzun seride ekran kapanmasın. */
    val fotoSuruyor: Boolean @Synchronized get() = fotoBas > 0

    /** Çekim anında servis, ölçtüğü karenin görüntüsünü de verir. */
    val fotoCekimi: Boolean @Synchronized get() = fotoBas > 0 && simdi() >= fotoBas
    /** Seride görüntü hiç tutulmaz. Bekleyen çoksa küçüğü yeter. 0: gerekmez, 1: küçük, 2: tam. */
    val fotoResmi: Int @Synchronized get() = if (fotoKotu != null) 0 else if (fotolar.size > 24) 1 else 2

    @Synchronized
    fun fotoKare(b: Bakis, resim: ByteArray, goz: FloatArray?) { if (fotoCekimi) { fotoSeri.add(FotoKare(b, resim, goz)); fotoIlerle(simdi()) } }

    private fun fotoIlerle(t: Long) {
        // Etiketlenmemiş fotoğraf kendiliğinden silinmez, yalnız ölçüm geri döner.
        if (motor.fotoModu && motor.ileri == null && fotoBas == 0L && t - fotoSon > FOTO_BEKLEME) { motor.fotoKapat(); return }
        val s = seri.takeIf { fotoKotu != null }; val sure = if (s != null) SERI_SURE else FOTO_SURE; val enAz = if (s != null) 4 else 6
        if (fotoBas == 0L || t < fotoBas + sure || fotoSeri.size < enAz && t < fotoBas + sure * 3) return
        // Kısa çekimden, ötekilere en çok benzeyen kare seçilir. Göz kırpma ya da kayma anı böyle elenir.
        val q = if (motor.fotoModu) motor.fotoSec(fotoSeri.map { it.b }) else null
        val hata = if (q != null) "" else if (fotoSeri.size < 3) "Yüz görünmedi" else "Bakış sabit değildi, yeniden çek"
        if (s != null) {
            if (motor.hafiza.fotolar !== s.kume || !motor.fotoModu) { fotoDur(); fotoHata = "Konum değişti"; return }
            if (q == null) s.atlanan++ else {
                val celiski = motor.fotoCeliski(q.second, s.kotu); val no = motor.fotoEkle(q.second, s.kotu, false, fotoBas, s.no, celiski)
                (if (celiski) s.celisen else s.eklenen).add(no); fotoYeni++; fotoAni = t
                if (s.eklenen.size + s.celisen.size == 1 || motor.yer == 0 || hafizaIsi != isler.secili.id || !isler.fotoSakla(motor.yer, motor.hafiza)) haritalariSakla()
            }
        } else {
            if (q != null) { val k = fotoSeri[q.first]; fotolar.add(Foto(++fotoNo, k.resim, k.goz, q.second, fotoBas, motor.hafiza.fotolar)) }
            fotoHata = hata
        }
        val bas = fotoBas; fotoSeri.clear(); fotoSon = t; fotoKalan--
        if (s == null && fotolar.size >= FOTO_BEKLEYEN) { fotoKalan = 0; fotoHata = "$FOTO_BEKLEYEN etiketsiz fotoğraf doldu" }
        if (fotoKalan <= 0) { if (s != null) fotoDur() else { fotoBas = 0; dinleyici?.fotoCekildi() }; return }
        fotoBas = if (s != null) maxOf(t, bas + fotoAra) else t + fotoAra
        if (s == null || (s.eklenen.size + s.celisen.size + s.atlanan) % 10 == 0) dinleyici?.fotoCekildi()
    }

    /** Sonuç: "" bulunamadı, "?" önceki eğitimle çelişiyor ve onay gerekiyor, "!" fotoğraf başka bir konumun, yoksa eşleşen kare sayısı. */
    @Synchronized
    fun fotoEtiketle(id: Int, kotu: Boolean, emin: Boolean): String {
        val f = fotolar.firstOrNull { it.id == id } ?: return ""
        fotoSon = simdi()
        if (takip.durum == Durum.BOSTA || motor.hafiza.fotolar !== f.kume) return "!"
        val celiski = motor.fotoCeliski(f.an, kotu)
        if (celiski && !emin) return "?"
        val n = motor.hafiza.benzeyen(f.an.z)
        motor.fotoEkle(f.an, kotu, celiski, f.t); fotoYeni++; fotoAni = fotoSon
        fotolar.remove(f); haritalariSakla(); kareEgit()
        return n.toString()
    }

    /** Son serinin çelişen fotoğrafları: eğitime alınır ya da silinir. */
    @Synchronized
    fun seriCelisen(ekle: Boolean) { val s = seri ?: return; fotoSon = simdi()
        for (k in s.celisen) if (ekle) s.kume.kat(k) else s.kume.sil(k)
        if (ekle) s.eklenen.addAll(s.celisen); s.celisen.clear(); fotoDegisti(s) }

    /** Son seriden bir fotoğraf ya da serinin tamamı geri alınır. */
    @Synchronized
    fun seriGeriAl(hepsi: Boolean) { val s = seri ?: return; if (hepsi) fotoDur(); fotoSon = simdi()
        val l = if (hepsi) s.eklenen + s.celisen else listOfNotNull((s.eklenen + s.celisen).maxOrNull())
        for (k in l) s.kume.sil(k)
        s.eklenen.removeAll(l.toSet()); s.celisen.removeAll(l.toSet()); if (hepsi) seri = null
        fotoDegisti(s) }

    private fun fotoDegisti(s: Seri) { if (takip.durum == Durum.BOSTA || motor.hafiza.fotolar !== s.kume) return; motor.fotoDegisti(); fotoYeni++; fotoAni = simdi(); haritalariSakla(); agFotoBak() }
    /** Silinen fotoğraf eldeki derin ağda duruyorsa ağ, uygun ilk anda onsuz eğitilir. */
    private fun agFotoBak() { val l = motor.ag?.fotolar?.get(isler.secili.id to motor.yer) ?: return; val duran = motor.hafiza.fotolar.hepsi().filter { !it.ayri }.map { it.an to it.dagilma }.toHashSet()
        if (l.any { (it.z to it.dagilma) !in duran } && ayar.oku(AG_HEMEN) == null) agIste(false) }

    @Synchronized fun fotoAt(id: Int) { fotolar.removeAll { it.id == id }; fotoSon = simdi() }

    @Synchronized
    fun fotoKapat() { fotoBirak(); fotolar.clear(); seri = null }
    /** Çekim biter, ölçüm döner. Etiket bekleyenler ve serinin dökümü pencere kapanana dek durur. */
    private fun fotoBirak() { fotoDur(); fotoHata = ""; if (hazir && motor.ileri == null) motor.fotoKapat() }

    /** Fotoğraf etiketlerini siler: sonuncuyu ya da bu konumdakilerin hepsini. */
    @Synchronized
    fun fotoSil(hepsi: Boolean) { if (takip.durum == Durum.BOSTA) return; fotoDur(); seri = null; motor.fotoSil(hepsi); fotoYeni++; fotoAni = simdi(); haritalariSakla(); agFotoBak(); kareEgit() }

    @Synchronized
    fun fotoResim(id: Int): String = fotolar.firstOrNull { it.id == id }?.let { Base64.encodeToString(it.resim, Base64.NO_WRAP) } ?: ""

    @Synchronized
    fun fotoJson(): String {
        val t = simdi(); val k = if (takip.durum == Durum.BOSTA) null else motor.hafiza.fotolar; val m = motor.kareModeli
        // Yargı yalnız model değişince yeniden sorulur.
        for (f in fotolar) if (f.model !== m) { f.model = m; f.yargi = motor.fotoYargi(f.an) }
        return JSONObject().put("acik", motor.fotoModu).put("kalan", if (fotoBas > 0) (fotoBas - t).coerceAtLeast(0) else -1).put("adet", if (fotoKalan == Int.MAX_VALUE) -1 else fotoKalan).put("hata", fotoHata)
            .put("odak", k?.odakEtiketi ?: 0).put("dagilma", k?.dagilmaEtiketi ?: 0).put("ayrilan", k?.ayrilan ?: 0).put("ogreniyor", ogreniyor || motor.kareEski)
            .put("cekiyor", fotoKotu != null).put("seri", seri?.let { s -> JSONObject().put("dagilma", s.kotu).put("eklenen", s.eklenen.size).put("celisen", s.celisen.size).put("atlanan", s.atlanan) } ?: JSONObject.NULL)
            .put("liste", JSONArray().also { a -> for (f in fotolar) a.put(JSONObject().put("id", f.id).put("dagilma", f.yargi).put("goz", f.goz?.let { g -> JSONArray(g.map { it.toDouble() }) } ?: JSONObject.NULL)) }).toString()
    }

    @Synchronized
    fun ogretimBitir() {
        ogretimIstegi = false
        if (motor.ileri != null) { ileriKapat(); return }
        if (!motor.ogretim) return
        val kotu = motor.ogretimKotu
        motor.ogretimBitir(); alanlariSakla(); modeliKur()
        soyle(if (kotu) (if (motor.ogretimYeni + motor.ogretimTekrar > 0) "Dağılma örneği kaydedildi" else "Örnek çok kısa kaldı") else "Eğitim: ${Metin.sure(motor.ogretimMs)}, ${motor.ogretimYeni} yeni örnek", 60)
        dinleyici?.degisti()
    }

    // ---- İleri eğitim ----

    /** Konum optimizasyonunu bekleyen eğitim isteği. */
    private open class Istek(val ani: Long) { var konumBekliyor = false; var konumTamam = false }
    private class IleriIstek(val surdur: Boolean, ani: Long) : Istek(ani)
    /** Başlaması istendi, konumun tanınması bekleniyor. */
    private var ileriIstek: IleriIstek? = null
    /** Grupları temsil eden karelerin görüntüsü ve akışın sekiz saniyede bir görüntüsü. Yalnız bellekte durur, bölüm bitince silinir. */
    private val ileriResimler = HashMap<Int, ByteArray>()
    private val ileriAnlar = java.util.TreeMap<Int, ByteArray>()
    @Volatile var ileriResimIster = false
        private set
    @Volatile var ileriAnIster = false
        private set
    private var ileriSoru: Ileri.Grup? = null; private var ileriSoruAni = 0L; private var soruHatirlat = false
    /** Sorulan davranış: pencerenin başı. */
    private var davranisSoru: Gruplar.Grup? = null
    private val sorulanlar = ArrayList<Int>(); private var kareSoruldu = false
    private var ileriListe: List<Ileri.Grup> = emptyList()
    /** Kümelemenin seçtiği, yanıtı en çok şey öğretecek an. */
    private var belirsiz = -1
    /** Son etiketlemede sorulan sınırdaki anlar: pencere başı, dağılma bölümünden mi, yanıt (-1: yok, 0: odak, 1: dağılma). */
    private class Sinir(val satir: Int, val kotu: Boolean) { var yanit = -1 }
    private var sinirlar: List<Sinir> = emptyList()
    private var gruplar: Gruplar? = null; private var grupOzeti: List<Gruplar.Grup> = emptyList(); private var grupluyor = false; private var grupAni = 0L
    /** Bu işin önceki eğitimi. Yeni ortamda neyin zaten bilindiğini söyler. */
    private var onceki: Davranis? = null; private var oncekiBakildi = false; private var tanidik = 0; private var tanidikSira = 0; private var tanidikYuzde = -1
    private var ileriKayit = 0L; private var hazirSes = 0L; private var hazirSayi = 0; private var ileriNo = 0; private var dagilSesi = false
    private class IleriSonuc(val isi: Int, val yer: Int, val hafiza: com.tarikbulbul.cinar.cekirdek.Hafiza, val eklenen: List<com.tarikbulbul.cinar.cekirdek.Blok>, val once: LongArray?, /** Bu eğitimden önceki kaydın boyu ve satır sayısı. */ val eski: Pair<Long, Int>, val sure: Int, val grup: Int, val kabul: Int, var kareTamam: Boolean = false, var hazir: Boolean = false)
    private var ileriSonuc: IleriSonuc? = null
    /** Son ileri eğitimin işi, açısı ve akış dosyasındaki ilk satırı. Yeni eğitim başlasa da çelişen anları ayıklanır. */
    private var ayiklanacak: Triple<Int, Int, Int>? = null

    /** Boş metin: başladı ya da konum tanınınca başlayacak. */
    @Synchronized
    fun ileriBasla(isi: Int, surdur: Boolean): String {
        if (!ayar.dikkat) return "Göz takibi kapalı"
        if (!ayar.dikkatAyari().egitim) return "Kendini eğitme kapalı"
        if (derin.surer) return "Önce derin çalışmayı bitir"
        if (takip.durum == Durum.DURAKLATILDI || molaBitis > 0) return "Önce ölçümü sürdür"
        if (motor.ileri != null || ileriIstek != null) return "İleri eğitim sürüyor"
        if (serbestSuruyor) return "Önce serbest eğitimi bitir"
        if (motor.ogretim) return "Önce süren eğitimi bitir"
        isler.ileriEksik(isi, 0).let { if (it.isNotEmpty()) return "Önce ileri eğitim: ${it.joinToString(", ")}" }
        fotoKapat(); isSec(isi)
        if (uyari != null) yanitla(2)
        ileriSonuc = null; ileriIstek = IleriIstek(surdur, simdi())
        dinleyici?.degisti()
        return ""
    }

    private fun yarimIleri(): List<String>? = ayar.oku(ILERI_YARIM)?.split('\n', limit = 2)?.takeIf { it.size == 2 }

    private fun ileriDene(t: Long, durum: Durum) {
        val i = ileriIstek ?: return
        if (t - i.ani > 40 * 60_000L) { ileriIstek = null; dinleyici?.uyariKapandi(); return }
        if (!i.konumTamam && !i.konumBekliyor && konumTaze(t)) i.konumTamam = true
        if (!i.konumTamam) {
            // Birincil konum biliniyorsa yeni bir yerde öğrenmenin bitmesi beklenmez, ölçü oradaki eğitime bağlar.
            if (i.konumBekliyor || durum == Durum.MASADA && (motor.evre == Evre.OLCUYOR && !motor.uyumda || motor.evre == Evre.OGRENIYOR && isler.birincil != 0)) konumIste(i, t)
            return
        }
        if (durum != Durum.MASADA || motor.evre != Evre.OLCUYOR || motor.uyumda) return
        if (motor.yer == 0) haritalariSakla()
        ileriIstek = null
        val isi = isler.secili
        val eksik = isler.ileriEksik(isi.id, motor.yer)
        if (eksik.isNotEmpty()) { soyle("Bu kamera açısında önce: ${eksik.joinToString(", ")}", 60); return }
        val yarim = yarimIleri()?.takeIf { i.surdur && it[0] == "${isi.id} ${motor.yer}" }
        if (i.surdur && yarim == null) { soyle("Yarım kalan eğitim başka kamera açısında", 60); return }
        val e = yarim?.let { y -> akislar.yarim()?.let { Ileri.oku(y[1], motor.ileriBilinen(), it) } } ?: Ileri(isi.alanlar.size > 1, motor.ileriBilinen())
        if (!motor.ileriBasla(e)) { ileriIstek = i; return }
        ileriTemizle(); ileriKayit = t; ileriNo++; hazirSayi = 0; ogrenci.ileriBasla(isi.id, motor.yer, yarim != null)
        soyle(if (e.sureMs == 0L) "İleri eğitim başladı" else "İleri eğitim sürüyor", 30)
        if (e.asama == Ileri.Asama.CALISMA) dinleyici?.dikkatCek(2)
    }

    /** Saniyede bir: başlama, soru, süre, kümeleme, yarım kayıt. */
    private fun ileriIlerle(t: Long, durum: Durum) {
        ileriDene(t, durum)
        val e = motor.ileri ?: return
        if (motor.ileriKoptu) { ileriKapat(); soyle("Kamera açısı değişti, ileri eğitim durdu", 120); return }
        if ((ileriSoru != null || davranisSoru != null) && t - ileriSoruAni > ILERI_SORU) ileriYanitla(-1)
        // Yanıtlanmayan soru bir kez daha haber verilir.
        if ((ileriSoru != null || davranisSoru != null) && !soruHatirlat && t - ileriSoruAni > ILERI_SORU / 2) { soruHatirlat = true; dinleyici?.dikkatCek(1) }
        if (e.asama != Ileri.Asama.HAZIR && t - ileriKayit > 120_000) ileriYarimSakla(t)
        when (e.asama) {
            Ileri.Asama.CALISMA -> {
                if (e.sureMs >= Ileri.HEDEF) { ileriHazirla(); return }
                if (!grupluyor && t - grupAni > 60_000 && e.akis.n > 600) grupla(e, t)
                // Ekrana bakılmıyorken sorulmaz, sorulmayan sona kalır.
                if (ileriSoru == null && davranisSoru == null && e.soruVakti && !grupluyor && ekran && AnaEkran.gorunur && durum == Durum.MASADA) {
                    // Kare sorusu ile davranış sorusu dönüşümlü gelir.
                    val g = if (sorulanlar.size % 3 == 2 && !kareSoruldu) null else sorulacakGrup(e)
                    if (g != null) { sorulanlar.add(g.satir); kareSoruldu = false; davranisSoru = g; e.soruAcildi(t); ileriSoruAni = t; soruHatirlat = false; dinleyici?.dikkatCek(1) }
                    else if (t / 1000 % 15 == 0L || sorulanlar.size % 3 == 2) { kareSoruldu = true; e.soru(ileriResimler.keys)?.let { q -> q.soruldu = true; e.soruAcildi(t); ileriSoru = q; ileriSoruAni = t; soruHatirlat = false; dinleyici?.dikkatCek(1) } }
                }
            }
            // Kullanıcı o sırada çalışıyor. Fark edene kadar birkaç kez haber verilir.
            Ileri.Asama.HAZIR -> if (hazirSayi < 8 && t - hazirSes > if (hazirSayi < 3) 3_000 else 15_000) { hazirSayi++; hazirSes = t; dinleyici?.dikkatCek(1) }
            Ileri.Asama.KOTU -> if (e.kotuBitti) ileriEtikete() else if (!e.hazirlik && !dagilSesi) { dagilSesi = true; dinleyici?.dikkatCek(2) }
            Ileri.Asama.ETIKET -> Unit
        }
    }

    /** Başlamadan önce konum optimize edilir. Ekran açık kalır, kullanıcı fark edene kadar birkaç kez haber verilir. */
    private fun konumIste(i: Istek, t: Long) {
        if (!i.konumBekliyor) {
            i.konumBekliyor = true; hazirSes = t; hazirSayi = 1
            dinleyici?.uyar(Uyari(t, Tur.HAZIRLIK, Neden.HAREKET, null, "Konum optimizasyonu", "Ölçüm durdu", "")); dinleyici?.degisti()
        } else if (gozNoktalari == null && hazirSayi < 8 && t - hazirSes > 15_000) { hazirSayi++; hazirSes = t; dinleyici?.dikkatCek(1) }
    }

    /** Davranışları kümeler. Hesap ayrı iş parçacığında, akışın kopyasıyla yapılır. */
    private fun grupla(e: Ileri, t: Long) {
        val harita = motor.haritaYargisi() ?: return
        grupluyor = true; grupAni = t
        val a = e.akis.kopya(); val no = ileriNo; val g = gruplar ?: Gruplar(a).also { gruplar = it }
        val y = isler.secili.id to motor.yer; val yerler = isler.yerler.map { it.id }.filter { it != y.second }; val bak = !oncekiBakildi && e.sureMs >= 300_000; val m = motor.davranis; val once = onceki; val sira = tanidikSira
        val sorulmus = ArrayList(sorulanlar); val sonda = e.asama == Ileri.Asama.ETIKET
        ogrenen.execute {
            var o: List<Gruplar.Grup> = emptyList(); var q = once; var bilinen = 0; var son = sira; var bz = -1; var sn: List<Sinir>? = null
            try {
                g.guncelle(a); g.kumele(true); o = g.ozet(); bz = g.belirsiz(sorulmus) ?: -1
                if (sonda) sn = g.sinirdakiler(SINIR_SAYISI).map { Sinir(it.first, it.second) }
                if (bak) q = m ?: baskaAcidan(y.first, yerler, a)?.let { b -> b.haritala(harita); Davranis.egit(listOf(Davranis.Kayit(b)), harita, 2) }
                if (q != null) { bilinen = q.taninan(a, g.baslar.filter { it >= sira }); son = (g.baslar.lastOrNull() ?: 0) + 1 }
            } catch (x: Throwable) { Log.e("Cinar", "kümeleme", x) }
            synchronized(this) {
                grupluyor = false
                if (no != ileriNo || motor.ileri == null) return@synchronized
                belirsiz = bz; sn?.let { l -> sinirlar = l.filter { w -> anVar(w.satir) } }
                grupOzeti = o; onceki = q; if (bak) oncekiBakildi = true
                if (q != null) { tanidik += bilinen; tanidikSira = son; tanidikYuzde = (tanidik * 100 / g.baslar.size.coerceAtLeast(1)).coerceAtMost(100) }
            }
        }
    }

    /** Bilinenlere en az benzeyen, adı olmayan küme. Aynı an iki kez sorulmaz. */
    private fun sorulacakGrup(e: Ileri): Gruplar.Grup? = grupOzeti.firstOrNull { g ->
        g.ad == Ad.ADSIZ && g.pencere >= 4 && g.satir + Akis.PENCERE <= e.akis.n && sorulanlar.none { kotlin.math.abs(it - g.satir) < Akis.PENCERE * 2 } && anVar(g.satir)
    } ?: belirsiz.takeIf { b -> b >= 0 && b + Akis.PENCERE <= e.akis.n && sorulanlar.none { kotlin.math.abs(it - b) < Akis.PENCERE * 2 } && anVar(b) }?.let { Gruplar.Grup(Ad.ADSIZ, it, Akis.PENCERE / 5, 0, 1) }

    private fun anVar(satir: Int) = ileriAnlar.subMap(satir, satir + Akis.PENCERE).isNotEmpty()

    /** Servis, istenen karenin görüntüsünü verir. */
    @Synchronized
    fun ileriResimKoy(resim: ByteArray) {
        val n = motor.ileriResim; val e = motor.ileri
        ileriResimIster = false; motor.ileriResim = 0
        if (n == 0 || e == null || e.asama != Ileri.Asama.CALISMA && e.asama != Ileri.Asama.KOTU) return
        // Yer sınırı: en iyi bilinen grupların görüntüsü önce çıkar.
        if (ileriResimler.size >= ILERI_RESIM) e.gruplar.filter { it.no in ileriResimler }.maxByOrNull { it.dakika.cardinality() }?.let { ileriResimler.remove(it.no) }
        ileriResimler[n] = resim
    }

    @Synchronized
    fun ileriAnKoy(resim: ByteArray) {
        ileriAnIster = false
        serbest?.takeIf { motor.serbest === it.s }?.let { o -> if (o.anlar.size >= ILERI_AN) o.anlar.pollFirstEntry(); o.anlar[o.s.n] = resim; return }
        val e = motor.ileri ?: return
        if (e.asama != Ileri.Asama.CALISMA && e.asama != Ileri.Asama.KOTU) return
        if (ileriAnlar.size >= ILERI_AN) ileriAnlar.pollFirstEntry()
        ileriAnlar[e.akis.n] = resim
    }

    /** Bir davranış penceresinden sırayla üç görüntü: 0, 1, 2. */
    @Synchronized
    fun ileriAn(satir: Int, k: Int): String {
        val u = satir + Akis.PENCERE * (2 * k + 1) / 6
        val a = listOfNotNull(ileriAnlar.floorEntry(u), ileriAnlar.ceilingEntry(u)).minByOrNull { kotlin.math.abs(it.key - u) }?.takeIf { kotlin.math.abs(it.key - u) < AN_ARASI * 2 } ?: return ""
        return Base64.encodeToString(a.value, Base64.NO_WRAP)
    }

    /** Kare sorusu: 0 odak, 1 dağılma. Davranış sorusu: davranışın adı. -1: geç. */
    @Synchronized
    fun ileriYanitla(y: Int) {
        val e = motor.ileri; val g = ileriSoru; val q = davranisSoru
        if (g == null && q == null) return
        ileriSoru = null; davranisSoru = null
        if (e == null) return
        if (g != null && y in 0..1) { val n = e.etiketle(g, y == 1); soyle("Kaydedildi, $n kareyle eşleşti", 10) }
        if (q != null && y > 0) { e.adlandir(q.satir, y); grupAni = 0 }
        e.soruKapandi(simdi())
        dinleyici?.degisti()
    }

    /** Listeden bir davranışa ad verme. */
    @Synchronized
    fun ileriAdlandir(satir: Int, ad: Int) {
        val e = motor.ileri ?: return
        e.adlandir(satir, ad); sorulanlar.add(satir)
        grupOzeti = grupOzeti.map { if (it.satir == satir) Gruplar.Grup(ad, it.satir, it.sn, it.uzun, it.pencere) else it }
        if (!grupluyor) grupla(e, simdi()) else grupAni = 0
    }

    /** Son etiketlemede bir kare. Aynı kareye yeniden dokunulursa son söz geçerlidir. */
    @Synchronized
    fun ileriEtiketle(no: Int, dagilma: Boolean): Int = ileriListe.firstOrNull { it.no == no }?.let { motor.ileri?.etiketle(it, dagilma) } ?: 0

    /** Çalışma bölümü biter, kullanıcı dağılmaya hazırlanır. */
    @Synchronized
    fun ileriHazirla(): String {
        val e = motor.ileri ?: return ""
        if (e.asama != Ileri.Asama.CALISMA) return ""
        if (!ileriYeterli(e)) return "En az ${Ileri.EN_AZ_SURE / 60_000} dakika gerekli"
        ileriYanitla(-1); motor.ileriHazirla(); ileriYarimSakla(simdi())
        hazirSayi = 0; hazirSes = simdi()
        grupla(e, simdi())
        dinleyici?.uyar(Uyari(simdi(), Tur.HAZIRLIK, Neden.HAREKET, null, "Dağılma bölümüne hazırlan", "Çalışma bölümü tamam, ${e.sureMs / 60_000} dk", ""))
        dinleyici?.degisti()
        return ""
    }

    /** Önceki eğitim bu ortamı büyük ölçüde tanıyorsa yalnız eksik tamamlanır, süre kısalır. */
    private fun ileriYeterli(e: Ileri) = e.yeterli || tanidikYuzde >= 85 && e.sureMs >= Ileri.EN_AZ_SURE / 2

    @Synchronized
    fun ileriKotuye(): String {
        val e = motor.ileri ?: return ""
        if (e.kotuBitti) { motor.ileriEtikete(); ileriEtiketKur(e); return "" }
        if (takip.durum != Durum.MASADA || !motor.ileriKotuye()) return "Yüz görünmüyor"
        dagilSesi = false
        dinleyici?.uyariKapandi(); dinleyici?.fotoCekildi(); dinleyici?.degisti()
        return ""
    }

    /** Kullanıcı dağılma bölümünü erken bitirdi. */
    @Synchronized fun ileriDagilmaBitir() { if (motor.ileri?.kotuBitir() == true) ileriEtikete() }

    private fun ileriEtikete() {
        val e = motor.ileri ?: return
        motor.ileriEtikete(); ileriYarimSakla(simdi()); ileriEtiketKur(e)
        dinleyici?.dikkatCek(2); dinleyici?.degisti()
    }

    private fun ileriEtiketKur(e: Ileri) {
        ileriListe = e.etiketListesi(ileriResimler.keys)
        ileriResimler.keys.retainAll(ileriListe.map { it.no }.toSet())
        sinirlar = emptyList(); grupla(e, simdi())
    }

    /** Sınırdaki bir anın etiketi. */
    @Synchronized
    fun ileriSinir(satir: Int, dagilma: Boolean) {
        val e = motor.ileri ?: return; val w = sinirlar.firstOrNull { it.satir == satir } ?: return
        w.yanit = if (dagilma) 1 else 0; e.adlandir(satir, if (dagilma) Ad.DAGILMA else Ad.ADSIZ)
    }

    /** Bölümler bitti. Kareler ve akış kalıcı eğitime geçer, iki model de arka planda eğitilir ve sınanır. */
    @Synchronized
    fun ileriBitir() {
        val e = motor.ileri ?: return
        if (e.asama != Ileri.Asama.ETIKET) return
        val isi = isler.secili.id; val yer = motor.yer
        val once = motor.hafiza.ileriOzet
        val l = motor.ileriTopla(simdi()); val kabul = e.gruplar.count { e.kabul(it) }
        // Aynı açıda ikinci eğitim, ilkinin üstüne eklenir.
        val eski = akislar.egitimEkle(isi, yer, e.akis); ogrenci.ileriBitir(e.akis)
        // Sonuç daha hesaplanmadan ölçüm durursa eğitim yine de yapılmış sayılır.
        motor.hafiza.ileriOzet = longArrayOf(simdi(), e.sureMs / 60_000, e.gruplar.size.toLong(), kabul.toLong(), -1, -1)
        ileriSonuc = IleriSonuc(isi, yer, motor.hafiza, l, once, eski, (e.sureMs / 60_000).toInt(), e.gruplar.size, kabul); ayiklanacak = Triple(isi, yer, eski.second)
        ileriTemizle(); ileriYarimSil()
        davranisYeri = isi to yer; davranisEski = true; agIste(false); seyirci.agirIste(simdi())
        fotoYeni = 0; haritalariSakla(); kareEgit(); davranisBak()
        dinleyici?.degisti()
    }

    /** İki modelden birinin yeni hâli kondu. İkisi de hazırsa sonuç yazılır. */
    private fun ileriHesaplandi() {
        val s = ileriSonuc ?: return
        if (s.hazir) return
        // İş ya da açı değişti: eğitim kayıtlı, ekran onu beklemez.
        if (motor.hafiza !== s.hafiza) { ileriSonuc = null; return }
        if (motor.kareEski || ogreniyor || davranisEski || davraniyor) return
        s.hazir = true
        val m = motor.kareModeli; val v = motor.davranis?.sonuc
        motor.hafiza.ileriOzet = longArrayOf(simdi(), s.sure.toLong(), s.grup.toLong(), s.kabul.toLong(), v?.calisma?.toLong() ?: m?.calisma?.toLong() ?: -1, v?.bilinen?.toLong() ?: m?.dagilma?.toLong() ?: -1)
        haritalariSakla()
        soyle("İleri eğitim tamam", 120); dinleyici?.dikkatCek(1)
    }

    /** kullan false: eklenenler geri alınır. */
    @Synchronized
    fun ileriSonuc(kullan: Boolean) {
        val s = ileriSonuc ?: return
        if (!s.hazir) return
        ileriSonuc = null
        if (kullan) return
        akislar.egitimGeri(s.isi, s.yer, s.eski.first); ogrenci.ileriGeri()
        // Derin ağ bu kaydı çoktan öğrenmiş olabilir. Kayıt olmadan baştan eğitilir, eski hâliyle karşılaştırılmaz.
        agIste(true); seyirci.unut(simdi())
        if (davranisYeri == s.isi to s.yer) { motor.davranis = null; davranisEski = akislar.veriVar(s.isi, s.yer) }
        if (motor.hafiza === s.hafiza) { motor.ileriGeriAl(s.eklenen, s.once); haritalariSakla(); kareEgit() }
    }

    val ileriSuruyor: Boolean @Synchronized get() = motor.ileri != null || ileriIstek != null

    /** Bu işin seçili açıdaki ileri eğitimini siler. */
    @Synchronized
    fun ileriSil(isi: Int, yer: Int) {
        if (motor.ileri != null || ileriIstek != null || davraniyor) return
        if (ileriSonuc?.let { it.isi == isi && it.yer == yer } == true) ileriSonuc = null
        val vardi = akislar.varMi(isi, yer); akislar.ileriSil(isi, yer); ogrenci.ileriSil(isi, yer)
        // Derin ağ silinen kaydı bilmeyi sürdürmesin, onsuz baştan eğitilsin.
        if (vardi) { agIste(false); seyirci.unut(simdi()) }
        if (davranisYeri == isi to yer) { motor.davranis = null; davranisEski = akislar.veriVar(isi, yer) }
        if (takip.durum != Durum.BOSTA && isler.secili.id == isi && motor.yer == yer) { motor.ileriSil(); haritalariSakla(); kareEgit() } else isler.ileriSil(isi, yer)
    }

    /** Akış ve gruplar. Uygulama beklenmedik biçimde kapansa da en çok iki dakika yiter. */
    private fun ileriYarimSakla(t: Long) {
        ileriKayit = t
        val e = motor.ileri ?: return
        if (e.sureMs < 120_000 || motor.yer == 0 || motor.ileriKoptu) return
        val m = "${isler.secili.id} ${motor.yer}\n${e.yaz()}"; val a = e.akis.yaz(); val no = ileriNo; ogrenci.ileriSakla()
        ogrenen.execute { synchronized(this) { if (no == ileriNo) { akislar.yarimYaz(a); ayar.sakla(ILERI_YARIM, m) } } }
    }

    /** Bölüm yarıda kalıyor. Görüntüler silinir, sayılar sonra sürdürmek için kalır. */
    @Synchronized
    fun ileriKapat() {
        if (!hazir || motor.ileri == null) return
        ileriYarimSakla(simdi()); motor.ileriBirak(); ogrenci.ileriBirak(false); ileriTemizle()
        dinleyici?.uyariKapandi(); dinleyici?.degisti()
    }

    @Synchronized fun ileriVazgec() { if (ileriIstek?.konumBekliyor == true) dinleyici?.uyariKapandi(); ileriIstek = null; ileriKapat() }
    @Synchronized fun ileriYarimSil() { ileriNo++; ayar.sakla(ILERI_YARIM, null); akislar.yarimYaz(null); if (motor.ileri == null) ogrenci.ileriBirak(true) }

    private fun ileriTemizle() {
        ileriResimler.clear(); ileriAnlar.clear(); ileriListe = emptyList(); sinirlar = emptyList(); belirsiz = -1; kareSoruldu = false; ileriSoru = null; davranisSoru = null; sorulanlar.clear(); ileriResimIster = false; ileriAnIster = false
        gruplar = null; grupOzeti = emptyList(); grupAni = 0; onceki = null; oncekiBakildi = false; tanidik = 0; tanidikSira = 0; tanidikYuzde = -1
    }

    @Synchronized
    fun ileriResim(no: Int): String = ileriResimler[no]?.let { Base64.encodeToString(it, Base64.NO_WRAP) } ?: ""

    private fun ileriJson(): JSONObject? {
        val e = motor.ileri; val s = ileriSonuc
        if (e == null && ileriIstek == null && s == null) return null
        val j = JSONObject().put("is", isler.secili.ad)
        if (e == null) return if (s == null) j.put("asama", if (ileriIstek?.let { it.konumBekliyor && !it.konumTamam } == true) "konum" else "bekliyor") else j.put("asama", if (s.hazir) "sonuc" else "hesap").also {
            it.put("sure", s.sure * 60_000L).put("grup", s.grup).put("kabul", s.kabul).put("oran", (davranisOrani * 100).toInt())
            if (s.hazir) motor.davranis?.sonuc?.let { v ->
                it.put("calisma", v.calisma).put("dagilma", v.bilinen).put("yeni", v.yeni).put("dusunme", v.dogrular[Ad.DUSUNME] ?: -1).put("ayik", v.ayik).put("pay", (v.guc * 100).toInt()).put("pencere", v.pencere).put("oturum", v.oturum)
                it.put("adlar", JSONArray().also { a -> v.adlar.entries.sortedByDescending { x -> x.value }.forEach { (k, n) -> if (k != Ad.DAGILMA) a.put(JSONObject().put("ad", k).put("sn", n)) } })
            }
        }
        j.put("asama", e.asama.name.lowercase()).put("sure", e.sureMs).put("hedef", Ileri.HEDEF).put("grup", e.gruplar.size).put("yeterli", ileriYeterli(e)).put("tanidik", tanidikYuzde)
        if (e.asama == Ileri.Asama.HAZIR || e.asama == Ileri.Asama.KOTU) j.put("hazirlik", e.hazirlik).put("kotu", e.kotuMs).put("kotuHedef", Ileri.ADIM_SAYISI * Ileri.ADIM_SURE).put("kotuYeterli", e.kotuMs >= Ileri.EN_AZ_KOTU).put("kotuGrup", e.kotuGruplar.size)
        ileriSoru?.let { j.put("soru", it.no) }
        davranisSoru?.let { j.put("davranis", JSONObject().put("satir", it.satir).put("sn", it.sn)) }
        if (e.asama != Ileri.Asama.KOTU) j.put("gruplar", JSONArray().also { a -> for (g in grupOzeti) a.put(JSONObject().put("satir", g.satir).put("ad", g.ad).put("sn", g.sn).put("uzun", g.uzun)) })
        if (e.asama == Ileri.Asama.ETIKET) j.put("liste", JSONArray().also { a -> for (g in ileriListe) a.put(JSONObject().put("no", g.no).put("etiket", when (if (g.dogrudan) g.etiket else null) { null -> 0; false -> 1; else -> 2 })) })
        if (e.asama == Ileri.Asama.ETIKET) j.put("sinir", JSONArray().also { a -> for (w in sinirlar) a.put(JSONObject().put("satir", w.satir).put("kotu", w.kotu).put("etiket", w.yanit + 1)) }).put("seciliyor", grupluyor)
        return j
    }

    /** İleri eğitim penceresinin listesi. */
    @Synchronized
    fun ileriListesi(): String = JSONObject().put("isler", JSONArray().also { a ->
        for (i in isler.liste) a.put(JSONObject().put("id", i.id).put("ad", i.ad).put("hibrit", i.alanlar.size > 1).put("eksik", isler.ileriEksik(i.id, 0).joinToString(", ")).put("yerler", JSONArray().also { l ->
            for (q in isler.yerler) isler.ileriOzet(i.id, q.id)?.let { o -> l.put(JSONObject().put("id", q.id).put("ad", q.ad).put("tarih", o[0]).put("sure", o[1]).put("calisma", o[4]).put("dagilma", o[5]).put("tam", akislar.varMi(i.id, q.id))) }
        }))
    }).put("yarim", yarimIleri()?.let { y -> val p = y[0].split(' '); Ileri.oku(y[1], emptyList(), null)?.let { e -> JSONObject().put("id", p[0].toIntOrNull() ?: 0).put("is", isler.ad(p[0].toIntOrNull() ?: 0)).put("sure", e.sureMs) } } ?: JSONObject.NULL).toString()

    // ---- Serbest eğitim ----

    /** anlar: akışın sekiz saniyede bir görüntüsü, yalnız bellekte. */
    private class SerbestOturum(val isi: Int, /** Eğitimin ait olduğu açı. */ val yer: Int, /** Bulunulan konum. */ val konum: Int, val s: Serbest, alanlar: Set<String>, biliyor: Boolean) {
        /** Etiketsiz süreyi etiketleyen ve soruları seçen. */
        val masa = etiketleyici.Masa(s, isi, yer)
        val akis = SerbestAkisi(s, alanlar, s.basi, biliyor, masa.oturum, etiketleyici.eksik(alanlar)); val sorular get() = akis.sorular; val anlar = java.util.TreeMap<Int, ByteArray>(); var sonYanit = 0
        /** Bu oturumdan önceki etiketli bölümler. Yalnız öğrenen iş parçacığı dokunur. */
        var eskiBoy = 0L; var okundu = false
        /** Son yazılan bölüm sayısı ve yazılan etiketlerin izi. */
        var yazilan = 0
        /** Öğrencinin saniyelik kaydı, serbest eğitim bitince alınır. */
        var kayit: OgrenciKaydi? = null
        /** Etiketler modellere gönderildi. */
        var tamam = false
    }
    private var serbest: SerbestOturum? = null
    /** Başlaması istendi: önce konum optimize edilir. */
    private var serbestIstek: Istek? = null
    /** Son konum optimizasyonunun konumu ve anı. Kullanıcı az önce yaptıysa yeniden istenmez. */
    private var konumAni = 0 to 0L
    private fun konumTaze(t: Long) = konumAni.second > 0 && konumAni.first == motor.konumNo && t - konumAni.second in 0 until KONUM_TAZE

    /** İstek ya da kayıt sürüyor. Kaydı bitmiş, yalnız soruları kalan oturum başka eğitimi engellemez. */
    val serbestSuruyor: Boolean @Synchronized get() = serbestIstek != null || serbest?.sorular?.bitti == false

    /** Boş metin: başladı ya da konum optimize edilince başlayacak. Ölçüm kapalıysa çağıran ayrıca başlatır. */
    @Synchronized
    fun serbestBasla(isi: Int): String {
        if (!ayar.dikkat) return "Göz takibi kapalı"
        if (!ayar.dikkatAyari().egitim) return "Kendini eğitme kapalı"
        if (derin.surer) return "Önce derin çalışmayı bitir"
        if (takip.durum == Durum.DURAKLATILDI || molaBitis > 0) return "Önce ölçümü sürdür"
        if (motor.ileri != null || ileriIstek != null) return "Önce ileri eğitimi bitir"
        if (motor.ogretim) return "Önce süren eğitimi bitir"
        if (serbestSuruyor) return "Serbest eğitim sürüyor"
        fotoKapat(); isSec(isi)
        if (uyari != null) yanitla(2)
        serbestKapat(); serbestIstek = Istek(simdi())
        dinleyici?.degisti()
        return ""
    }

    /** Saniyede bir: başlama, yönerge, etiketleme, soru. */
    private fun serbestIlerle(t: Long, durum: Durum) {
        serbestIstek?.let { i ->
            if (t - i.ani > 40 * 60_000L) { serbestIstek = null; dinleyici?.uyariKapandi(); return }
            if (!i.konumTamam && !i.konumBekliyor && konumTaze(t)) i.konumTamam = true
            if (!i.konumTamam) {
                if (i.konumBekliyor || durum == Durum.MASADA && (motor.evre == Evre.OLCUYOR && !motor.uyumda || motor.evre == Evre.OGRENIYOR && isler.birincil != 0)) konumIste(i, t)
                return
            }
            if (durum != Durum.MASADA || motor.evre != Evre.OLCUYOR || motor.uyumda || motor.fotoModu || motor.ogretim) return
            if (motor.yer == 0) haritalariSakla()
            if (motor.yer == 0) return
            serbestIstek = null
            serbest = SerbestOturum(isler.secili.id, motor.yer, motor.konumNo, Serbest(t), isler.secili.alanlar.map { it.ad }.toSet(), akislar.veriVar(isler.secili.id, motor.yer)).also { motor.serbest = it.s }
            soyle("Serbest eğitim başladı", 30); dinleyici?.dikkatCek(2); dinleyici?.degisti()
            return
        }
        val o = serbest ?: return
        if (!o.sorular.bitti && (motor.yer != o.yer || isler.secili.id != o.isi)) { serbestDur(); soyle("Kamera açısı değişti, serbest eğitim bitti", 60); return }
        if (o.s.n >= Serbest.EN_COK) { serbestDur(); return }
        if (uyari?.tur != Tur.SORU) o.sorular.olaganKapandi(t)
        if (o.sorular.bitti) {
            // Yanıtsız kalan soru birikenlere döner, olağan soruları engellemez.
            if (o.sorular.acik != null) { o.sorular.tik(t, false) { emptyList() }; if (o.sorular.acik == null) dinleyici?.degisti() }
            serbestTamam(o); return
        }
        val gorur = ekran && (AnaEkran.gorunur || ustIzni) && durum == Durum.MASADA && molaBitis == 0L && gozNoktalari == null && !motor.uyumda
        val yeni = o.akis.tik(t, gorur && (uyari == null || o.akis.turda), gorur && uyari == null) { serbestAnlari(o, it) }
        o.masa.tik(t)
        serbestYonerge(o)
        if (yeni) { dinleyici?.dikkatCek(1); dinleyici?.degisti() }
        if (o.akis.asama == SerbestAkisi.Asama.SERBEST) serbestVeri(o)
    }

    private fun serbestYonerge(o: SerbestOturum) { motor.yonerge = if (!o.akis.turda || motor.serbest !== o.s) 0 else if (o.akis.blok?.dagilma == true) 2 else 1 }

    /** Üstte gösterme izni: yönerge başka uygulamanın üstünde de görünür. Servis yazar. */
    @Volatile var ustIzni = false

    /**
     * Kesinleşen bölümler dosyaya yazılır: program kapansa da etiketler kalır. Yazılanlar kullanıcının uyduğu yönergeler ve kendi
     * sözüdür, programın tahmini yoktur.
     */
    private fun serbestVeri(o: SerbestOturum) {
        val iz = o.s.bloklar.fold(7) { h, q -> h * 31 + (when (q.etiket) { null -> 1; true -> 2; false -> 3 }) * 5 + q.b }
        if (iz == o.yazilan || o.s.bloklar.isEmpty()) return
        if (!yeriVar(o)) return
        o.yazilan = iz; val y = o.s.veri()
        ogrenen.execute {
            if (!o.okundu) { o.eskiBoy = akislar.serbestBoyu(o.isi, o.yer); o.okundu = true }
            synchronized(this) { if (yeriVar(o)) o.eskiBoy = akislar.serbestYaz(o.isi, o.yer, o.eskiBoy, y) }
        }
    }

    /** İş ve açı duruyor: silinmişse kaydı yeniden yazılmaz. */
    private fun yeriVar(o: SerbestOturum) = isler.liste.any { it.id == o.isi } && isler.yerler.any { it.id == o.yer }

    /** "Uyarıyı gördün mü?" 0: gördüm, 1: geç gördüm, 2: görmedim, -1: geç. */
    @Synchronized
    fun serbestGordu(y: Int) {
        val o = serbest ?: return
        o.akis.gordu(simdi(), when (y) { 0 -> YonergeBlok.Gordu.GORDU; 1 -> YonergeBlok.Gordu.GEC; 2 -> YonergeBlok.Gordu.GORMEDI; else -> YonergeBlok.Gordu.YANITSIZ })
        serbestSonra(o)
    }

    /** "Ne yapıyordun?" Etiket numarası, YOK: geç. */
    @Synchronized fun serbestNe(etiket: Int) { val o = serbest ?: return; o.akis.neYapiyordu(simdi(), etiket); serbestSonra(o) }
    private fun serbestSonra(o: SerbestOturum) { serbestYonerge(o); dinleyici?.degisti() }

    /** Pencerenin sırayla üç görüntüsü. */
    private fun serbestAnlari(o: SerbestOturum, b: Int): List<ByteArray> = (0..2).mapNotNull { k ->
        val u = b + Akis.PENCERE * (2 * k + 1) / 6
        listOfNotNull(o.anlar.floorEntry(u), o.anlar.ceilingEntry(u)).minByOrNull { kotlin.math.abs(it.key - u) }?.takeIf { kotlin.math.abs(it.key - u) < AN_ARASI * 2 }?.value
    }.distinct()

    /** Etiket numarası, YOK: kapat. */
    @Synchronized
    fun serbestYanitla(etiket: Int) {
        val o = serbest ?: return; val t = simdi()
        // Yönerge bölümünün yanıtı bölümün kendisine yazılır, ayrıca saklanmaz.
        o.sorular.yanitla(t, etiket)?.let { q -> if (q.blok == null) { serbestYaz(o, q, etiket); o.masa.yanit(q.b, etiket, if (q.denetim) EtiketCapasi.Tur.DENETIM else EtiketCapasi.Tur.SECILI); q.uc?.let { o.masa.ucYanit(it, etiket) } }; o.masa.tik(t, true); soyle("Kaydedildi", 5) }
        serbestTamam(o)
        dinleyici?.degisti()
    }

    /** Biriken soruları açar. */
    @Synchronized fun serbestSor() { val o = serbest ?: return; o.sorular.uygunAn(simdi()); serbestTamam(o); dinleyici?.degisti() }

    /**
     * Kullanıcının yanıtı, öteki yanıtlarla aynı yollardan geçer: derin ağ, seyir ve hareket modeli. Hepsinde "seçili an" sayılır,
     * haftalık sonuca ve modelin sınama puanına rastgele soru gibi girmez. Programın kendi etiketi hiçbir eğitime girmez: yapay kişilerde
     * kazanç göstermedi (A13), yanlışsa kendini onaylar.
     */
    private fun serbestYaz(o: SerbestOturum, q: SerbestSorular.Soru, etiket: Int) {
        // Oturum bittikten sonra yanıtlanıyorsa iş ya da açı bu arada silinmiş olabilir.
        if (!yeriVar(o)) return
        val dagilma = etiket == Etiket.DAGILMA; val (b, s) = o.s.yanitAraligi(q.b); val satirlar = List(s - b) { o.s.akis.pencere(b + it, 1) }
        val (si, sy) = seyirci.isi to seyirci.yer; seyirci.isi = o.isi; seyirci.yer = o.konum; seyirci.yanit(q.z, etiket, true); seyirci.isi = si; seyirci.yer = sy
        bellek?.let { m -> m.ekle(q.z, o.isi, o.yer, etiket, true, satirlar); bellekSakla(simdi()) }
        if (etiket == Etiket.KISMEN) return
        val a = Akis(); for ((i, v) in satirlar.withIndex()) a.ekle(v, i == 0)
        a.araliklar.add(Akis.Aralik(0, a.n, dagilma, if (dagilma) Ad.DAGILMA else Ad.ADSIZ, true))
        ogrenen.execute { synchronized(this) { if (yeriVar(o)) akislar.yanitEkle(o.isi, o.yer, a) } }; o.sonYanit++
        // Yönerge bölümleri kurula girmez: gösterideki isabet doğal davranıştaki isabet değildir (A14).
        val simdiki = o.s.yargi(q.b)?.v?.get(3) ?: Float.NaN; val k = o.kayit
        if (k != null) ogrenci.yanit(o.s.z(b), q.z, etiket, simdiki, o.isi, o.yer, k) else if (!o.sorular.bitti) ogrenci.yanit(o.s.z(b), q.z, etiket, simdiki, o.isi, o.yer)
        o.s.yargi(q.b)?.let { kurulEkle(q.z, false, etiket, it.v, it.ortam, o.isi, o.s.basi) }
    }

    /** Kayıt biter, kalan sorular başlar. */
    @Synchronized
    fun serbestDur() {
        if (serbestIstek?.konumBekliyor == true) dinleyici?.uyariKapandi()
        serbestIstek = null
        val o = serbest ?: return
        if (o.sorular.bitti) return
        o.akis.bitir(simdi()) { serbestAnlari(o, it) }; motor.yonerge = 0; motor.serbest = null; serbestVeri(o); if (motor.ayar.egitim) o.kayit = ogrenci.oturumKaydi(o.s, o.isi, o.yer)
        o.masa.bitti({ serbestAnlari(o, it) }) { l -> if (serbest === o) { if (o.sorular.ekle(simdi(), l)) dinleyici?.dikkatCek(1); serbestTamam(o); dinleyici?.degisti() } }
        if (o.sorular.acik != null) dinleyici?.dikkatCek(1)
        serbestTamam(o); dinleyici?.degisti()
    }

    /** Ölçüm yeniden kuruldu: kayıt sürüyorsa biter, sorular kalır. İstek sürüyorsa bekler. */
    private fun serbestKes() { if (!hazir || serbest?.sorular?.bitti != false) return; serbestDur() }

    /**
     * Kayıt ve sorular bitti: toplanan etiketler üç modele de gider. Hareket modeli hemen, derin ağ ve seyir kendi sıralarında öğrenir.
     * Yeni modeller eskisi gibi kendi sınamalarından geçmeden kullanılmaz.
     */
    private fun serbestTamam(o: SerbestOturum) {
        if (!o.sorular.tamam || o.tamam) return
        o.tamam = true; o.anlar.clear(); serbestVeri(o)
        val bolum = o.s.bloklar.count { it.etiket != null }
        if (yeriVar(o)) { o.kayit?.let { ogrenci.oturum(o.s, it, o.isi, o.yer) }; o.masa.kapat(bolum > 0 || o.sonYanit > 0) }
        o.kayit = null
        if (bolum == 0 && o.sonYanit == 0) return
        if (bolum >= 4) { agIste(false); seyirci.agirIste(simdi()) }
        // Dosya öğrenen iş parçacığında yazılıyor: eğitim ondan sonra istenir.
        // Öteki açıların modeli de bu veriden öğrenir: o açıya geçilince yeniden kurulur.
        val yerler = isler.yerler.map { it.id }.filter { it != o.yer }
        ogrenen.execute { akislar.modelSil(o.isi, o.yer); for (q in yerler) if (akislar.serbestVar(o.isi, q)) akislar.modelSil(o.isi, q); val v = akislar.veriVar(o.isi, o.yer); synchronized(this) { if (v && davranisYeri == o.isi to o.yer) davranisEski = true } }
    }

    /** Sonuç görüldü ya da kalan sorular bırakıldı. Görüntüler ve satırlar silinir. */
    @Synchronized
    fun serbestKapat() { serbestDur(); serbest?.let { it.sorular.birak(); serbestTamam(it) }; serbest = null; dinleyici?.uyariKapandi(); dinleyici?.degisti() }

    /** Kayıtlar siliniyor ya da değişiyor: yanıtlanmamış sorular da gider. */
    private fun serbestBirak() { serbestIstek = null; motor.yonerge = 0; motor.serbest = null; serbest = null }

    @Synchronized
    fun serbestAn(k: Int): String = serbest?.sorular?.acik?.resimler?.getOrNull(k)?.let { Base64.encodeToString(it, Base64.NO_WRAP) } ?: ""

    /** Toplanan etiketleri siler. Modeller onlarsız yeniden kurulur. */
    @Synchronized
    fun serbestSil(isi: Int, yer: Int): String {
        if (serbestSuruyor || serbest?.sorular?.tamam == false) return "Önce serbest eğitimi bitir"
        if (davraniyor) return "Önceki eğitim hesaplanıyor"
        serbest = null; akislar.serbestSil(isi, yer); akislar.modelSil(isi, yer)
        // Sırada bekleyen son yazma, silineni geri getirmesin.
        ogrenen.execute { akislar.serbestSil(isi, yer) }
        agIste(true); seyirci.unut(simdi()); etiketleyici.cikar(isi, yer); ogrenci.cikar(isi, yer, false)
        if (davranisYeri == isi to yer) { motor.davranis = null; davranisEski = akislar.veriVar(isi, yer) }
        dinleyici?.degisti()
        return ""
    }

    /** Serbest eğitim penceresinin listesi: işler ve toplanan etiketler. */
    @Synchronized
    fun serbestListesi(): String = JSONObject().put("isler", JSONArray().also { a ->
        for (i in isler.liste) a.put(JSONObject().put("id", i.id).put("ad", i.ad).put("yerler", JSONArray().also { l ->
            for (q in isler.yerler) akislar.serbestOzeti(i.id, q.id)?.let { (n, l0) -> val dag = l0.filter { it.dagilma && !it.etiketli }.sumOf { it.s - it.b }
                l.put(JSONObject().put("id", q.id).put("ad", q.ad).put("odak", (n - dag) / 5).put("dagilma", dag / 5)) }
        }))
    }).toString()

    /** Yönergeyi gösteren pencerelerin okuduğu. Her saniye çağrılır, dosyaya bakmaz. */
    class SerbestGorunum(val no: Int, /** Yönerge, yoksa boş. */ val yonerge: String, val dagilma: Boolean, val kalan: Int, /** gordun, ne, an ya da boş. */ val soru: String, /** Sorulan bölümün yönergeleri. */ val sorulan: String, val saat: Long, val bekleyen: Int, val resimler: List<ByteArray>, val sure: Long, /** Tanıma evresindeyse ilerleme. */ val tanima: String)

    @Synchronized
    fun serbestGorunum(): SerbestGorunum? {
        val o = serbest ?: return null; val a = o.akis; val q = o.sorular
        if (q.bitti && q.acik == null) return null
        val ad = a.adim; val an = q.acik
        val soru = when { a.asama == SerbestAkisi.Asama.GORDUN -> "gordun"; a.asama == SerbestAkisi.Asama.NE -> "ne"; an != null -> "an"; else -> "" }
        val blok = if (soru == "an") null else a.blok
        return SerbestGorunum(if (soru == "an") an!!.b else a.sira, ad?.yonerge?.ad ?: "", ad?.yonerge?.dagilma == true, ((a.kalan(simdi()) + 999) / 1000).toInt(), soru, blok?.adimlar?.joinToString(", ") { it.yonerge.ad } ?: "", an?.z ?: 0L, q.bekleyen, an?.resimler ?: emptyList(), o.s.sureMs, if (a.tanimada) "Tanıma ${a.tanimaBolum}/${a.tanimaHedef}" else "")
    }

    private fun serbestJson(): JSONObject? {
        serbestIstek?.let { i -> return JSONObject().put("asama", if (i.konumBekliyor && !i.konumTamam) "konum" else "bekliyor").put("is", isler.secili.ad) }
        val o = serbest ?: return null; val q = o.sorular; val g = serbestGorunum()
        return JSONObject().put("asama", if (!q.bitti) "kayit" else if (!q.tamam) "soru" else "sonuc").put("is", isler.ad(o.isi)).put("sure", o.s.sureMs)
            .put("odak", q.ozet.odakSn).put("dagilma", q.ozet.dagilmaSn).put("belirsiz", q.ozet.belirsizSn).put("yanit", q.yanit).put("bekleyen", q.bekleyen)
            .put("tanima", if (q.bitti || !o.akis.tanimada) JSONObject.NULL else "${o.akis.tanimaBolum}/${o.akis.tanimaHedef}").put("denetim", if (q.denetim == 0) JSONObject.NULL else "${q.denetimDogru}/${q.denetim}").put("yonerge", if (g == null || g.yonerge.isEmpty()) JSONObject.NULL else JSONObject().put("ad", g.yonerge).put("dagilma", g.dagilma).put("kalan", g.kalan))
            .put("etkilesim", if (g == null || g.soru != "gordun" && g.soru != "ne") JSONObject.NULL else JSONObject().put("tur", g.soru).put("no", g.no).put("yonergeler", g.sorulan))
            .put("soru", q.acik?.let { JSONObject().put("no", it.b).put("z", it.z) } ?: JSONObject.NULL)
    }

    /** Kişi imzası: beden oranları. Oturumda başka biri olabileceğini söyler, hüküm vermez. */
    @Synchronized fun kimlik(o: FloatArray) { if (takip.durum == Durum.MASADA) seyirci.kimlik(o) }

    /** Vücut noktalarından çıkan duruş, saniyede yaklaşık bir. */
    @Synchronized fun vucut(v: FloatArray) { if (takip.durum == Durum.MASADA) motor.vucutGor(v, simdi()) }

    /** Tabletin eğimi ve yerinden oynatılıp oynatılmadığı. */
    @Synchronized fun tabletYeri(egim: FloatArray, oynadi: Boolean) { if (takip.durum != Durum.BOSTA) motor.tabletYeri(egim, oynadi) }

    // ---- Bilinçli eğitim ----

    /** Boş metin: başladı. */
    @Synchronized
    fun egitimBasla(ad: String): String {
        val s = Senaryo.entries.firstOrNull { it.name == ad } ?: return "Bilinmeyen senaryo"
        if (!ayar.dikkat) return "Göz takibi kapalı"
        if (takip.durum != Durum.MASADA || molaBitis > 0) return "Önce ölçümü başlat"
        if (motor.evre == Evre.OGRENIYOR || motor.evre == Evre.TANIYOR) return "Önce ilk öğrenme bitsin"
        if (motor.ogretim) return "Önce süren eğitimi bitir"
        if (!motor.egitimBasla(s)) return "Yüz görünmüyor"
        if (uyari != null) yanitla(2)
        return ""
    }

    @Synchronized fun egitimVazgec() = motor.egitimVazgec()

    @Synchronized
    fun egitimSil(ad: String) { depo.egitimSil(Senaryo.entries.firstOrNull { it.name == ad }); egitimler = depo.egitimler(); modeliKur() }

    @Synchronized fun yerAdla(id: Int, ad: String) = isler.yerAdla(id, ad)
    @Synchronized fun yerSil(id: Int): Boolean { if (takip.durum != Durum.BOSTA && (motor.yer == id || motor.konumNo == id)) return false; isler.yerSil(id); oturumHaritalari.clear(); agCikar(null, id); return true }

    fun egitimJson(): String {
        val (e, y) = synchronized(this) { egitimler to depo.yanitlar() }
        val sinama = OdakModeli.sina(e, y, simdi())       // uzun sürebilir, kilit dışında
        return synchronized(this) {
            JSONObject().put("modeller", JSONArray().also { a ->
                for (i in isler.liste) a.put(JSONObject().put("id", i.id).put("ad", i.ad).put("alanlar", i.alanlar.joinToString(", ") { it.ad }).put("yerler", JSONArray().also { l ->
                    for (q in isler.yerler) isler.hafiza(i.id, q.id)?.let { h -> l.put(JSONObject().put("ad", q.ad).put("tanima", (h.tanima * 100).toInt())) }
                }))
            }).put("kayitlar", JSONObject().also { o -> for (s in Senaryo.entries) o.put(s.name, e.count { it.senaryo == s }) })
                .put("tanima", JSONObject().also { o -> for ((s, y) in sinama) o.put(s.name, y) })
                .put("yer", if (takip.durum == Durum.BOSTA) 0 else motor.konumNo).put("birincil", isler.birincil).put("dagilmaOrnek", if (takip.durum == Durum.BOSTA) 0 else motor.hafiza.bloklar.count { it.dagilma && !it.foto })
                .put("yerler", JSONArray().also { a -> for (q in isler.yerler) a.put(JSONObject().put("id", q.id).put("ad", q.ad).put("kayit", e.count { it.yer == q.id }).put("optimize", q.olcu != null)) }).toString()
        }
    }

    // ---- Göz ayarı ----

    /** Boş metin: başlayabilir. */
    @Synchronized
    fun gozBasla(): String {
        if (!ayar.dikkat) return "Göz takibi kapalı"
        if (takip.durum != Durum.MASADA || molaBitis > 0) return "Önce ölçümü başlat"
        if (motor.kip != Uzay.GOZ) return "Göz görünmüyor"
        gozNoktalari = ArrayList()
        return ""
    }

    /** u eksiyse göz yeni noktaya gidiyor, o kareler sayılmaz. */
    @Synchronized fun gozNokta(u: Float, v: Float) { gozNoktalari?.add(GozNokta(u, v)) }
    @Synchronized fun gozVazgec() { gozNoktalari = null }

    /** Konum optimizasyonu, göz ayarının ekranını kullanır. Boş metin: başlayabilir. */
    @Synchronized
    fun konumBasla(): String {
        if (!ayar.dikkat) return "Göz takibi kapalı"
        if (takip.durum != Durum.MASADA || molaBitis > 0) return "Önce ölçümü başlat"
        if (motor.ileri != null || motor.ogretim || motor.fotoModu || motor.egitim != null) return "Önce süren eğitimi bitir"
        if (isler.birincil == 0 && (motor.evre != Evre.OLCUYOR || motor.uyumda)) return "Önce konum tanınsın"
        gozNoktalari = ArrayList()
        return ""
    }

    /** İki konumun aynı noktalardaki ölçüleri eşlenir. İlk ölçülen konum birincildir. */
    @Synchronized
    fun konumBitir(): String {
        val l = gozNoktalari ?: return "Yarıda kaldı"
        gozNoktalari = null
        val o = KonumOlcusu.kur(l.filter { it.u >= 0 }.map { it.toplam }, motor.egimi) ?: return "Yüz yeterince görünmedi"
        val b = isler.yerler.firstOrNull { it.id == isler.birincil }
        if (b == null) {
            if (motor.yer == 0) haritalariSakla()
            val h = motor.konumHizala(o)
            if (h == null || motor.yer == 0) return "Önce konum tanınsın"
            isler.birincilYap(motor.yer, h)
        } else {
            val e = Esleme.kur(b.olcu!!, o) ?: return "Ölçüm tutarsız çıktı"
            if (e.ayni) {
                if (motor.konumNo != b.id) konumaGec(b.id)
            } else {
                if (motor.alanlar.isNotEmpty() && motor.evre == Evre.OLCUYOR) haritalariSakla()
                val once = isler.yerler.map { it.id }
                // Bu konum daha önce kendi başına öğrenildiyse onun kaydı kullanılır.
                val y = isler.olculenYer(o).takeIf { it != 0 } ?: motor.konumNo.takeIf { it != 0 && it != b.id && motor.evre == Evre.OLCUYOR } ?: isler.yerEkle(motor.yerGovde).id
                (once - isler.yerler.map { it.id }.toSet()).forEach { agCikar(null, it) }
                isler.olcuYaz(y, o); konumaGec(y)
            }
        }
        (ileriIstek ?: serbestIstek)?.let { if (it.konumBekliyor) { it.konumTamam = true; dinleyici?.uyariKapandi() } }
        konumAni = motor.konumNo to simdi()
        dinleyici?.degisti()
        return ""
    }

    /** Motor o konumun eşlemesine geçer. Bu işin birincil konumda eğitimi yoksa bir şey değişmez. */
    private fun konumaGec(yer: Int): Boolean {
        if (hafizaIsi != isler.secili.id) return false
        haritalariSakla()
        if (!motor.konumaGec(isler.yerlesimler(), yer)) return false
        ileriSonuc = null
        oturumOrnekleri.clear(); oturumHaritalari.remove(isler.secili.id); davranisYeri = 0 to 0; agYeri = -1 to 0
        ayar.sakla(SON_YER, motor.konumNo.toString()); modeliKur(); kareEgit()
        return true
    }

    @Synchronized
    fun gozBitir(): String {
        val l = gozNoktalari?.filter { it.u >= 0 && it.x.size >= 4 } ?: return "Yarıda kaldı"
        gozNoktalari = null
        if (l.size < 4) return "Göz yeterince görünmedi"
        fun orta(a: List<Float>) = a.sorted()[a.size / 2]
        val k = GozAyari.ekranKenarlari(
            FloatArray(l.size) { l[it].u }, FloatArray(l.size) { l[it].v }, FloatArray(l.size) { orta(l[it].x) }, FloatArray(l.size) { orta(l[it].y) },
        ) ?: return "Ölçüm tutarsız çıktı"
        val a = isler.secili.alanlar.firstOrNull { it.ad == TABLET } ?: isler.alanEkle(TABLET)
        if (!motor.ekranKoy(a, k)) return "Ölçüm tutarsız çıktı"
        motor.ekranHizala(k).let { e -> motor.ekranBolgesi = e; ekranYeri = motor.konumNo; ayar.sakla(EKRAN + motor.konumNo, e.joinToString(" ")) }
        haritalariSakla()
        return ""
    }

    /** Biten oturuş için kullanıcının yanıtı: 0 dağınık, 1 orta, 2 iyi. -1 geç. */
    @Synchronized
    fun degerlendir(y: Int) {
        val d = degerlendirme ?: return
        degerlendirme = null
        if (y in 0..2) {
            depo.yanitYaz(simdi(), d.f, floatArrayOf(0.85f, 0.45f, 0.08f)[y], 0.5f, isler.secili.id, motor.yer)
            modeliKur()
        }
    }

    @Synchronized
    fun ayarDegisti(oncekiDikkat: Boolean) {
        takip.tolerans = ayar.tolerans
        val yeni = ayar.dikkatAyari()
        val e = motor.ayar
        val duyarlilikDegisti = yeni.duyarlilik != e.duyarlilik || yeni.bakisSn != e.bakisSn || yeni.dusunmeSn != e.dusunmeSn
        motor.ayar = yeni
        if (takip.durum != Durum.BOSTA) {
            if (ayar.dikkat != oncekiDikkat) dikkatiKur(true)
            else if (duyarlilikDegisti && motor.evre == Evre.OLCUYOR) { alanlariSakla(); motor.ara(simdi()); odaklariYaz(); dikkatiKur(true) }
        }
        agac = -1
    }

    @Synchronized
    fun kayitlariSil() {
        serbestBirak(); depo.hepsiniSil(); derinOzet = null; odakTaze = false; takip.yukle(emptyList()); motor.odaklar.clear(); yazilanOdak = 0
        isler.haritalariSil(); egitimler = emptyList(); oturumOrnekleri.clear(); oturumHaritalari.clear(); modeliKur(); agac = -1; degerlendirme = null
        motor.olasilik.sil(); ayar.sakla(OLASILIK, null); ayar.sakla(ILERI_YARIM, null); davranisYeri = 0 to 0; motor.davranis = null; agSil()
    }

    @Synchronized fun modeliSifirla() { serbestBirak(); depo.modeliSil(); agSifirla(); modeliKur() }

    @Synchronized
    fun yedekYukle(metin: String): Int {
        serbestBirak(); anlar.sil(); val n = depo.yedekYukle(metin); odakTaze = false
        JSONObject(metin).optJSONObject("isler")?.let { runCatching { isler.yukle(it) } }
        // Uygulama kaldırılıp yeniden kurulduysa ayarlar da yedekten gelir.
        JSONObject(metin).optJSONObject("ayarlar")?.let { ayar.yaz(it); motor.ayar = ayar.dikkatAyari() }
        JSONObject(metin).optJSONObject("uygulamalar")?.let { o -> for (k in UYGULAMALAR) if (o.has(k)) ayar.sakla(k, o.getString(k)) }
        ayar.oku(OLASILIK)?.let { motor.olasilik.oku(it) }
        davranisYeri = 0 to 0; motor.davranis = null
        JSONObject(metin).optJSONObject("ag")?.let { a -> yazan.execute { agDepo.yukle(a); agDepo.araYaz(null) }; ayar.sakla(AG_GUNLUK, null); ayar.sakla(AG_HEMEN, null); ayar.sakla(AG_YARIM, null); ayar.sakla(AG_YARIM_BOSTA, null); agYukle(); seyirci.yukle() }
        egitimler = depo.egitimler(); oturumHaritalari.clear()
        takip.yukle(depo.dilimler()); modeliKur(); agac = -1
        return n
    }

    /** Eğitim dosyadan geri yüklenirken ölçüm başlatılmaz. */
    @Volatile var aktariliyor = false

    /** Süren öğrenme diske iner: aktarma dosyaları olduğu gibi okur. Ana iş parçacığında çağrılmaz. */
    fun diskeYaz() { synchronized(this) { bellekSakla(simdi()) }; ogrenen.submit {}.get(); yazan.submit {}.get() }

    /** Tek dosyalık yedeğin veritabanı, iş ve ayar bölümü. */
    fun aktarimDokumu(gecmis: Boolean, tercihler: JSONObject): JSONObject = depo.dokum(gecmis).put("isler", synchronized(this) { isler.yedekYalin() }).put("tercihler", tercihler)

    /**
     * Eğitim dosyadan geri yüklenir. hazirla: yeni klasörleri yanda kurar. yerineKoy: öteki yazmalarla sıraya girip onları değiştirir;
     * ardından bellekteki her şey yeniden okunur. Ana iş parçacığında çağrılmaz.
     */
    fun egitimDegistir(hazirla: () -> Unit, yerineKoy: () -> Unit) {
        synchronized(this) { serbestBirak(); bellekSakla(simdi()) }
        // Süren eğitimlerin sonucu bundan sonra yazılmaz.
        synchronized(this) { agYukle(); seyirci.yukle() }
        ogrenen.submit {}.get(); yazan.submit {}.get()
        hazirla()
        var koydu = false
        try { yazan.submit(java.util.concurrent.Callable { yerineKoy() }).get(); koydu = true }
        catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
        finally { synchronized(this) { tazele(koydu) } }
    }

    private fun tazele(degisti: Boolean) {
        if (degisti) {
            isler = Isler(ayar, depo, akislar, FotoDeposu(java.io.File(uygulama.filesDir, "foto"))); fotoHazirla()
            motor.ayar = ayar.dikkatAyari(); motor.olasilik.sil(); ayar.oku(OLASILIK)?.let { motor.olasilik.oku(it) }
            seyirci = Seyirci(uygulama, ayar, depo, agDepo, akislar, motor, yazan, agci, this) { sicak }
            motor.seyir = seyirci.akis
            davranisYeri = 0 to 0; motor.davranis = null; odakTaze = false; derinOzet = null
            egitimler = depo.egitimler(); oturumHaritalari.clear(); takip.yukle(depo.dilimler()); modeliKur(); agac = -1
        }
        agYukle(); seyirci.yukle()
    }

    /** Dışa aktarılan yedek. Uzun sürebilir, ana iş parçacığında çağrılmaz. */
    fun yedekMetni(): String { synchronized(this) { bellekSakla(simdi()) }
        return depo.yedekMetni(ayar.json(), synchronized(this) { isler.yedek() }, JSONObject().also { o -> for (k in UYGULAMALAR) ayar.oku(k)?.let { o.put(k, it) } }, yazan.submit(java.util.concurrent.Callable { agDepo.yedek() }).get()) }

    // ---- Kameradan gelenler ----

    /** Geniş kayıt bir işe yarıyor mu: öğreniliyor ya da öğrenci konuşuyor. Değilse ek ağlar çalışmaz. */
    val duyuGerek: Boolean get() = motor.ayar.egitim || ogrenci.konusan != null

    /** Algının geniş kaydı, saniyede bir. Masada değilken, arada ve konum tanınırken alınmaz. */
    private fun duyu(s: Duyu.Satir) {
        if (!duyuAl(s)) return
        // Ağın hesabı kilidi tutmaz.
        val k = ogrenci.karar() ?: return
        synchronized(this) { motor.ogrenciKarari(simdi(), k) }
    }
    /** Bu saate dek olağan ölçümün etiketlenecek kaydına satır girmez: kullanıcı az önce soruya bakıyordu. */
    private var gunlukHaric = 0L
    /** Motorun olağan ölçüm satırı. Kaydedilmemiş açıda ve "Kendini eğitme" kapalıyken tutulmaz. Kilit altında çağrılır. */
    private fun gunlukSatir(t: Long, v: FloatArray, kopuk: Boolean) { if (uyari == null && sorulanAn(t) == null && motor.ayar.egitim && motor.yer != 0 && (t >= gunlukHaric || gunlukHaric - t > SORU_SONRASI)) etiketleyici.gunlukSatir(t, v, kopuk, isler.secili.id, motor.yer) }
    @Synchronized
    private fun duyuAl(s: Duyu.Satir): Boolean {
        if (takip.durum != Durum.MASADA || molaBitis > 0 || motor.evre != Evre.OLCUYOR || motor.fotoModu) return false
        // Akışın saati ölçüm boyunca elle değiştirilemez, duvar saati değişebilir.
        val fark = simdi() - System.currentTimeMillis(); val q = if (kotlin.math.abs(fark) < 500) s else Duyu.Satir(s.z + fark, s.v, s.gomu)
        // İleri eğitimin saniyeleri öğrenciye ayrıca saklanır, olağan ölçüme karışmaz.
        if (motor.ogretim) { motor.ileri?.takeIf { it.asama == Ileri.Asama.CALISMA || it.asama == Ileri.Asama.KOTU }?.let { ogrenci.ileriSatir(q, motor.sonSaniye(simdi()), it.akis.n) }; return false }
        serbest?.takeIf { motor.serbest === it.s }?.masa?.duyu(q)
        if (motor.serbest == null && uyari == null) etiketleyici.gunlukDuyu(q)
        ogrenci.satir(q, motor.sonSaniye(simdi()), isler.secili.id, motor.yer, motor.serbest != null, motor.ayar.egitim)
        return true
    }

    @Synchronized
    fun kisi(gorundu: Boolean, k: Kutu?, parlaklik: Float) {
        kutu = k; goruldu = gorundu; isik = parlaklik
        takip.isle(simdi(), gorundu)
    }

    /** Ölçüm sürüyor ve özel bir durum yok: öğrenme, oturuşa uyum, eğitim ya da göz ayarı değil, dalgınlık kuşkusu da yok. */
    /** Hareket akışı toplanıyor ya da kullanılıyor: vücut noktaları daha sık ölçülür. */
    val hareketli: Boolean @Synchronized get() = motor.ileri != null || motor.serbest != null || motor.davranis != null
    val olaganOlcum: Boolean @Synchronized get() = motor.evre == Evre.OLCUYOR && !motor.ogretim && !motor.fotoModu && !motor.uyumda && motor.egitim == null && gozNoktalari == null && motor.dalgin < 0.3f
    val seriOturuyor: Boolean @Synchronized get() = takip.durum == Durum.MASADA
    val dikkatAcik: Boolean @Synchronized get() = motor.evre != Evre.KAPALI && motor.evre != Evre.OLCEMIYOR && molaBitis == 0L

    @Synchronized
    fun yuz(b: Bakis?, telefon: Boolean, ortam: Boolean, uygulama: Boolean, ekranIzinli: Boolean = false) {
        if (takip.durum != Durum.MASADA || molaBitis > 0 || !goruldu) return
        gozNoktalari?.let { l ->
            val n = l.lastOrNull()
            if (b != null && n != null) { n.toplam.kare(b); if (b.gozVar && b.kapali < 0.5f) motor.cevir(b).let { n.x.add(it.x); n.y.add(it.y) } }
            return
        }
        // Eğitimin optimizasyonu beklenirken hiçbir şey ölçülmez.
        if ((ileriIstek ?: serbestIstek)?.let { it.konumBekliyor && !it.konumTamam } == true) return
        motor.kare(simdi(), b, telefon, ortam, uygulama, ekranIzinli)
        ileriResimIster = motor.ileriResim != 0
        ileriAnIster = motor.ileri?.let { (it.asama == Ileri.Asama.CALISMA || it.asama == Ileri.Asama.KOTU) && it.akis.n - (ileriAnlar.floorKey(it.akis.n) ?: -AN_ARASI) >= AN_ARASI }
            ?: serbest?.let { motor.serbest === it.s && it.sorular.acik == null && it.s.n - (it.anlar.floorKey(it.s.n) ?: -AN_ARASI) >= AN_ARASI } ?: false
    }

    // ---- Saniyelik işler ----

    @Synchronized
    fun tik() {
        val t = simdi()
        val an = takip.anlik(t)
        ekranBak(t, an.durum)
        if (an.durum == Durum.MASADA && motor.evre == Evre.OLCUYOR && motor.anlikPuan >= 0 && !motor.uyumda && motor.egitim == null && molaBitis == 0L && !an.kayip) {
            val f = motor.sonBelirtiler
            if (oturusN % 15 == 0) oturusKare.add(f)
            oturusN++; oturusPuan += motor.anlikPuan
            sor(t); anAyir(t)
            sonlar.addLast(f); while (sonlar.size > 180) sonlar.removeFirst()
        }
        seyirci.isi = isler.secili.id; seyirci.yer = motor.konumNo; kurul.ortam = seyirci.ortamNo; kurul.isi = isler.secili.id
        if (motor.konumNo != ekranYeri) { ekranYeri = motor.konumNo; motor.ekranBolgesi = ayar.oku(EKRAN + ekranYeri)?.split(' ')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 4 }?.toFloatArray() }
        if (fotoKotu == null || t / 1000 % 30 == 0L) seyirci.fotoKoy(motor.hafiza.fotolar)
        motor.dakikaAl(t)?.let { o ->
            depo.dakikaYaz(o, (an.seri / 60_000).toInt(), isler.secili.id)
            seyirci.dakika(o, derin.surer, isik)
            puanlar.addLast(o.puan); while (puanlar.size > 60) puanlar.removeFirst()
        }
        odaklariYaz()
        if (uyari?.let { it.tur == Tur.SURE && t - it.z !in 0..SURE_BEKLE } == true) yanitla(2)
        fotoIlerle(t); kareEgit(); davranisBak(); ileriHesaplandi(); agBak(t); etiketleyici.gunlukBak(); ileriIlerle(t, an.durum); serbestIlerle(t, an.durum)
        seyirci.yaz(t)
        seyirci.bak(t, motor.ayar.egitim && motor.ileri == null && ileriIstek == null && !motor.ogretim && !motor.fotoModu && !agEgitiyor && !davraniyor, kayitlar = ::seyirKayitlari)
        // Yüz bulunamadıysa 10 dakika sonra yeniden denenir.
        if (motor.evre == Evre.OLCEMIYOR && an.durum == Durum.MASADA && t - olcemediAni > 600_000) { olcemediAni = t; motor.yenidenDene() }
        anlar(t, an)
        if (molaBitis in 1..t) {
            molaBitis = 0
            soyle("Mola bitti", 60)
            dinleyici?.molaBitti()
        }
        if (t - sonKayit > 10_000) {
            sonKayit = t
            ayar.sakla(ACIK, takip.suren(t)?.takeIf { it.sure > 0 }?.let { "${it.t} ${it.b} ${it.s}" })
            ayar.sakla(ACIK_ODAK, if (motor.odakBasi in 0 until t - 30_000) "${motor.odakBasi} $t" else null)
            if (derin.surer) ayar.sakla(DERIN_ACIK, derin.yaz(t))
        }
        // Uygulama aniden kapanırsa öğrenilen yerler kaybolmasın, dönünce baştan öğrenmek gerekmesin.
        if (t - sonAlanKaydi > 300_000 && an.durum == Durum.MASADA && olaganOlcum) { sonAlanKaydi = t; alanlariSakla() }
        if (derin.hedefDoldu(derinSuresi(t))) dinleyici?.derinHedef()
    }

    /** Seyir'in öğreneceği ileri ve serbest eğitim kayıtları: işi, açısı, yapıldığı an. */
    private fun seyirKayitlari() = isler.liste.flatMap { i -> isler.yerler.filter { akislar.veriVar(i.id, it.id) }.map { Triple(i.id, it.id, isler.ileriOzet(i.id, it.id)?.get(0) ?: akislar.serbestAni(i.id, it.id)) } }

    /** Arada bir sorulan kısa soru. Model kararsızsa erken, değilse süre dolunca sorar. */
    private fun sor(t: Long) {
        // Derin çalışma bölünmez.
        if (motor.ogretim || motor.fotoModu || derin.surer || sorulanAn(t) != null || serbest?.let { it.sorular.acik != null || it.akis.turda } == true || ayar.sor == 0 || uyari != null || t - sonUyari < 10 * 60_000L || !ayar.ekranUyari) return
        // Hareket modelinin yabancı kaldığı ya da karar veremediği davranış sorulur, yanıt eğitime katılır. Başka günlerin farkı böyle öğrenilir.
        // Serbest eğitim zor anları kendi seçer. O sırada yalnız rastgele soru gelir: haftalık sonuç ondan çıkar.
        val kendi = motor.serbest == null; val acik = ekran && !sorBekler(t)
        if (kendi && acik && motor.hareketBelirsizSn >= 45 && t - sonBelirsiz > 15 * 60_000L) { sonBelirsiz = t; sorSn = 0; soruVer(t, false); return }
        // Derin ağın tanımadığı ya da bugüne dek yanıtlananlara benzemeyen an da sorulur. İkincisi model yokken de çalışır:
        // sistem etiketsiz tarar, neyin olağandışı olduğunu kendi bulur, ne anlama geldiğini kullanıcıdan öğrenir. Günde en çok dört kez, soruların arası açık kalsın.
        val gun = Analiz.gunBasi(t); if (gun != secimGunu) { secimGunu = gun; secimSayisi = 0 }
        if (kendi && acik && (motor.agBelirsizSn >= 40 || yeniSayisi >= 3) && secimSayisi < 4 && t - sonBelirsiz > 25 * 60_000L) { sonBelirsiz = t; yeniSayisi = 0; secimSayisi++; soruVer(t, false); return }
        // Öğrencinin dağılma örneği daha azken dağılmaya benzeyen an sorulur. Günlük sınır ortaktır.
        if (kendi && acik && ogrenci.dagilmaAz && motor.dalgin >= 0.55f && secimSayisi < 4 && t - sonBelirsiz > 25 * 60_000L) { sonBelirsiz = t; secimSayisi++; soruVer(t, false); return }
        if (sorSiniri == 0) sorSiniri = ayar.sor * 60 * 3 / 4 + kotlin.random.Random.nextInt(ayar.sor * 60 / 2)
        sorSn++
        val kararsiz = kendi && !soruTekrar && motor.dalgin in 0.3f..0.7f && sorSn > sorSiniri / 2
        if ((sorSn < sorSiniri && !kararsiz) || !acik) return
        sorSn = 0; sorSiniri = 0
        soruVer(t, !kararsiz)
    }

    /** rastgele: an, modelin durumuna bakılmadan seçildi. Karnenin haftalık sonucu ve dengesi yalnız bunlardan çıkar. */
    private fun soruVer(t: Long, rastgele: Boolean) {
        bekleyen = Bekleyen(t, rastgele, motor.yargi()); sonSoru = t
        motor.soruSoruldu(t)
        val u = Uyari(t, Tur.SORU, Neden.SABIT, tipik(sonlar.takeLast(60)), "Şu an odakta mıydın?", "", "")
        uyari = u
        serbest?.sorular?.olaganAcildi()
        dinleyici?.uyar(u)
    }

    private fun anlar(t: Long, an: Takip.Anlik) {
        val g = bugun(t)
        val hedef = ayar.hedef * 60_000L
        val n = (g.masada / hedef).toInt()
        if (agac < 0 || agacGunu != g.gun) { agac = n; agacGunu = g.gun }
        if (n > agac) soyle("$n. ağaç tamamlandı", 40)
        agac = n
        val gh = ayar.gunHedef
        if (gh > 0 && g.masada >= gh) { if (hedefGunu != g.gun) { if (hedefGunu != -1L && an.durum == Durum.MASADA) soyle("Günlük hedef tamam", 60); hedefGunu = g.gun } }
        else if (hedefGunu != 0L) hedefGunu = 0

        if (an.durum == Durum.MASADA && !an.kayip) {
            val dk = (an.seri / 60_000).toInt()
            val d = DURAKLAR.lastOrNull { it <= dk } ?: 0
            if (d > durak) { durak = d; soyle("${Metin.sure(d * 60_000L)} aralıksız", 40) }
            if (!rekorSoylendi && gunEnUzun >= 600_000 && an.seri > gunEnUzun) { rekorSoylendi = true; soyle("Bugünün en uzun oturuşu", 40) }
            val sinir = when (ayar.molaOner) { 0 -> 0; -1 -> if (odakOmru > 0) odakOmru else 90; else -> ayar.molaOner }
            if (!derin.surer && sinir > 0 && dk >= sinir && (molaSoz == 0 || dk - molaSoz >= 45) && molaBitis == 0L && uyari == null) {
                molaSoz = dk
                val neden = if (ayar.molaOner == -1 && odakOmru > 0) "Odağın genelde $odakOmru. dakikadan sonra düşüyor." else "Kalk, biraz hareket et."
                uyariVer(t, Tur.MOLA, Neden.YORGUN, null, "${Metin.sure(an.seri)} aralıksız", neden, "${ayar.mola} dk mola ver.")
            }
        }
        if (an.durum == Durum.DISARIDA && ayar.kendiDur > 0 && an.disarida >= ayar.kendiDur * 60_000L) {
            // Dönülmediyse derin çalışma, masadan kalkılan anda bitmiş sayılır.
            if (derin.surer) derinBitir(t - an.disarida)
            durdur()
            soyle("${Metin.sure(ayar.kendiDur * 60_000L)} dönülmedi. Durduruldu.", 86_400)
        }
        uyari?.let {
            if (it.tur == Tur.YER && !ekran) { bekleyenYer = it; uyari = null; dinleyici?.uyariKapandi() }
            else if (t - it.z > 90_000) {
                // Rastgele soru görülmediyse saatlerce beklenmez, bir kez daha sorulur. Kullanıcının kapattığı soru yinelenmez.
                val yine = it.tur == Tur.SORU && bekleyen?.rastgele == true && !soruTekrar; yanitla(2)
                if (yine) { soruTekrar = true; sorSn = 0; sorSiniri = 15 * 60 + kotlin.random.Random.nextInt(10 * 60) }
            }
        }
        // Ekran kapalıyken çıkan yer sorusu, ekran açılınca sorulur.
        bekleyenYer?.let {
            if (!motor.yeniYerVar) bekleyenYer = null
            else if (ekran && uyari == null) { bekleyenYer = null; val u = Uyari(t, it.tur, it.neden, null, it.baslik, it.metin, it.oneri); uyari = u; dinleyici?.uyar(u) }
        }
    }

    private fun odaklariYaz() {
        if (motor.odaklar.size < yazilanOdak) yazilanOdak = motor.odaklar.size
        while (yazilanOdak < motor.odaklar.size) { depo.odakYaz(motor.odaklar[yazilanOdak++]); odakTaze = false }
    }

    // ---- Olaylar ----

    private fun takipOlayi(o: Takip.Olay, v: Long) {
        val t = simdi()
        when (o) {
            Takip.Olay.OTURDU, Takip.Olay.DONDU -> {
                // Birleşen dilimin eski hâli veritabanından çıkar, kapanınca bütünü yazılır.
                takip.kapanan.takeLast(2).forEach { depo.dilimYaz(it) }
                takip.acik?.let { a -> depo.dilimSil(a.b) }
                val dk = (takip.anlik(t).seri / 60_000).toInt()
                durak = DURAKLAR.lastOrNull { it <= dk } ?: 0
                molaSoz = 0; rekorSoylendi = false
                gunEnUzun = bugun(t, false).enUzun
                oturusKare.clear(); oturusN = 0; oturusPuan = 0
                if (o == Takip.Olay.DONDU) { soyle("Mola: ${Metin.sure(v)}", 20); molaBitis = 0 }
                if (motor.evre == Evre.OLCEMIYOR) motor.yenidenDene()
            }
            Takip.Olay.AYRILDI, Takip.Olay.DURAKLATILDI, Takip.Olay.DURDU, Takip.Olay.BOSLUK -> {
                takip.kapanan.takeLast(2).forEach { depo.dilimYaz(it) }
                fotoBirak(); motor.ara(takip.kapanan.lastOrNull()?.s ?: t); odaklariYaz()
                val son = takip.kapanan.lastOrNull { it.t == 'm' }
                if (son != null && son.sure >= 20 * 60_000L && oturusN > 600) {
                    degerlendirme = Degerlendirme(son.b, son.s, (oturusPuan / oturusN).toInt(), tipik(oturusKare))
                }
                oturusN = 0
                if (uyari != null) yanitla(2)
                if (o == Takip.Olay.AYRILDI && v >= 60_000) soyle("${Metin.sure(v)} kaydedildi", 60)
                if (o == Takip.Olay.BOSLUK) soyle("${Metin.sure(v)} ölçülemedi", 30)
            }
            else -> Unit
        }
        dinleyici?.degisti()
    }

    private fun dikkatOlayi(o: DikkatMotoru.Olay) {
        val t = simdi()
        when (o) {
            is DikkatMotoru.Olay.Ogrendi -> {
                if (o.zayif) olcemediAni = t
                if (motor.alanlar.isNotEmpty()) alanlariSakla()
                oturumOrnekleri.addAll(o.ornekler)
                if (o.ornekler.isNotEmpty()) modeliKur()
                soyle(if (o.zayif) "Yüz az göründü. Işığı ya da tableti ayarla." else if (o.tur == Ogrenme.TAZELE) "Öğrenme tamam" else "${o.ad} öğrenildi", 60)
            }
            is DikkatMotoru.Olay.Tanidi -> { modeliKur(); soyle("Konum tanındı: ${o.ad}", 20) }
            DikkatMotoru.Olay.YeniAci -> { agYeri = -1 to 0; oturumOrnekleri.clear(); oturumHaritalari.remove(isler.secili.id); soyle(if (motor.ayar.egitim || motor.ogretim) "Yeni kamera açısı öğreniliyor" else "Yeni kamera açısı, yalnız bu oturum için öğreniliyor", 40) }
            // Nadir duruş kendi başına dağılma değildir. Sorulur, yanıt o duruşa yazılır.
            DikkatMotoru.Olay.NadirDurus -> if (uyari == null && motor.serbest == null && ayar.ekranUyari && ekran && !sorBekler(t) && !derin.surer && t - sonUyari > 5 * 60_000L) soruVer(t, false)
            is DikkatMotoru.Olay.Ornek -> { modeliKur(); haritalariSakla(); kareEgit() }
            is DikkatMotoru.Olay.Egitildi -> {
                // Not alınan yer kendi adıyla ayrı bir alan olur. Kalıcıdır, öteki alanlar tazelenince silinmez.
                o.yeniAlan?.let { a -> motor.alanKoy(isler.secili.alanlar.firstOrNull { it.ad == NOT } ?: isler.alanEkle(NOT), a) }
                haritalariSakla()
                depo.egitimYaz(Egitim(t, o.senaryo, isler.secili.id, motor.yer, o.ornekler))
                egitimler = depo.egitimler()
                if (o.dusunmeSn > 0) { ayar.yaz(JSONObject().put("dusunmeSn", o.dusunmeSn)); motor.ayar = ayar.dikkatAyari() }
                modeliKur()
                soyle("Eğitim kaydedildi", 20)
            }
            is DikkatMotoru.Olay.Siradaki -> soyle("Şimdi: ${o.ad}", 60)
            is DikkatMotoru.Olay.AlanAyni -> { haritalariSakla(); isler.ayniSay(motor.yer, motor.hedef.id); soyle("${o.ad}: bilinen alanla aynı yerde", 60) }
            DikkatMotoru.Olay.Uyum -> { modeliKur(); soyle("Yeni oturuşa ayarlandı", 15) }
            // Bekleyen soru olarak yazılır, saniyelik işte ekran açıksa hemen çıkar.
            DikkatMotoru.Olay.YeniYer -> if (ayar.ekranUyari) bekleyenYer = Uyari(t, Tur.YER, Neden.YANDA, null, "Bakış yeri değişti", "Burada mı çalışıyorsun?", "")
            is DikkatMotoru.Olay.Dagildi -> { seyirci.kaydedici.dagildi(); if (motor.serbest == null && t - sonUyari >= ayar.uyariArasi && uyari == null) {
                val seri = takip.anlik(t).seri
                uyariVer(t, Tur.DIKKAT, o.neden, o.belirtiler, "Dikkat dağıldı", Metin.neden(o.neden), if (derin.surer) Metin.derinOneri(o.neden) else Metin.oneri(o.neden, seri, ayar.mola))
            } }
            is DikkatMotoru.Olay.Toparlandi -> soyle("Odağa dönüş: ${maxOf(1, o.sure / 60_000)} dk sonra", 15)
            DikkatMotoru.Olay.Yorgun -> if (motor.serbest == null && t - sonYorgun > 20 * 60_000L && t - sonUyari > 5 * 60_000L && uyari == null) {
                sonYorgun = t
                uyariVer(t, Tur.DIKKAT, Neden.YORGUN, motor.sonBelirtiler, "Göz yorgunluğu", Metin.neden(Neden.YORGUN), Metin.oneri(Neden.YORGUN, 0, 0))
            }
            DikkatMotoru.Olay.Yakin -> if (!isler.yalnizDefter && t - sonYakin > 20 * 60_000L) { sonYakin = t; soyle("Ekrana yaklaştın", 40) }
        }
        dinleyici?.degisti()
    }

    private fun uyariVer(t: Long, tur: Tur, n: Neden, f: FloatArray?, baslik: String, metin: String, oneri: String) {
        val u = Uyari(t, tur, n, f, baslik, metin, oneri)
        sonUyari = t
        if (f != null) depo.uyariYaz(t, n.ordinal)
        if (!ayar.ekranUyari && !ayar.sesUyari) return
        if (ayar.ekranUyari) { uyari = u; bekleyen = if (tur == Tur.DIKKAT) Bekleyen(t, false, motor.yargi()) else null }
        dinleyici?.uyar(u)
    }

    private fun soyle(m: String, sn: Int) { mesaj = m; mesajBitis = simdi() + sn * 1000L }

    // ---- Ekranın okuduğu ----

    private fun bugun(t: Long, suren: Boolean = true) =
        Analiz.gun(if (suren) takip.hepsi(t) else takip.kapanan, odakHepsi(t), Analiz.gunBasi(t))

    private var odakOnbellek: List<Dilim> = emptyList(); private var odakZamani = 0L; private var odakTaze = false

    private fun odakHepsi(t: Long): List<Dilim> {
        val gun = Analiz.gunBasi(t)
        odaklariYaz()
        if (!odakTaze || odakZamani != gun) { odakOnbellek = depo.odaklar(gun); odakZamani = gun; odakTaze = true }
        return if (motor.odakBasi in 0 until t) odakOnbellek + Dilim('o', motor.odakBasi, t) else odakOnbellek
    }

    @Synchronized
    fun ozet(): Triple<Takip.Anlik, Long, Int> {
        val t = simdi()
        return Triple(takip.anlik(t), bugun(t).odak, if (motor.evre == Evre.OLCUYOR) motor.puan else -1)
    }

    val ara: Long @Synchronized get() = if (araBasi > 0) simdi() - araBasi else 0
    val mola: Long @Synchronized get() = if (molaBitis == 0L) 0 else (molaBitis - simdi()).coerceAtLeast(0)

    @Synchronized
    fun durumJson(): String {
        val t = simdi()
        val an = takip.anlik(t)
        val g = bugun(t)
        val j = JSONObject()
        j.put("t", t).put("durum", an.durum.name.lowercase()).put("seri", an.seri).put("disarida", an.disarida).put("kayip", an.kayip)
        j.put("hazirlik", hazirlik).put("sorun", sorun ?: JSONObject.NULL).put("kulaklik", kulaklik ?: JSONObject.NULL)
        j.put("ara", if (araBasi > 0) t - araBasi else 0).put("is", isler.secili.ad)
        j.put("mola", mola).put("hedef", ayar.hedef).put("mesaj", if (t < mesajBitis) mesaj else "")
        j.put("bugun", gunJson(g).put("parcalar", JSONArray().also { a -> g.parcalar.forEach { a.put(JSONArray().put(it.t.toString()).put(it.b).put(it.s)) } })
            .put("odaklar", JSONArray().also { a -> odakHepsi(t).forEach { a.put(JSONArray().put(it.b).put(it.s)) } }))
        val b = motor.sonBakis
        val u = if (motor.kip == Uzay.BAS) Uzay.BAS else Uzay.GOZ
        val yer = if (b != null && (u == Uzay.GOZ || b.bas != null)) floatArrayOf(Uzay.x(u, b) - motor.kayX(u), Uzay.y(u, b) - motor.kayY(u)) else floatArrayOf(0f, 0f)
        j.put("dikkat", JSONObject().put("evre", motor.evre.name.lowercase()).put("ogrenme", motor.ogrenmeOrani.toDouble()).put("tanima", (motor.hafiza.tanima * 100).toInt())
            .put("durusDk", motor.olasilik.toplam).put("durus", motor.olasilik.duruslar.count { it.dk >= 5 })
            .put("ogretim", if (!motor.ogretim) JSONObject.NULL else JSONObject().put("kotu", motor.ogretimKotu).put("sure", motor.ogretimMs).put("yeni", motor.ogretimYeni).put("yinelenen", motor.ogretimTekrar))
            .put("foto", motor.fotoModu).put("model", motor.kareModeli?.let { JSONObject().put("calisma", it.calisma).put("dagilma", it.dagilma) } ?: JSONObject.NULL).put("etiket", motor.hafiza.etiketVar).put("kareAz", motor.kareAz).put("celiski", motor.celiskili)
            .put("yuz", motor.yuzOrani.toDouble()).put("puan", motor.puan).put("odakta", motor.odakta).put("suren", motor.surenOdak(t))
            .put("konum", motor.konum.name.lowercase()).put("x", yer[0].toDouble()).put("y", yer[1].toDouble())
            .put("kip", motor.kip).put("uyum", motor.uyumda).put("tur", motor.tur.name.lowercase()).put("hedef", motor.hedef.ad)
            .put("bitebilir", motor.bitebilir).put("yer", isler.yerAdi(motor.konumNo)).put("yeniKonum", motor.evre == Evre.OGRENIYOR && motor.tur == Ogrenme.TAZELE && isler.birincil != 0 && !motor.optimize && motor.ileri == null && ileriIstek == null).put("egitim", motor.egitim?.name ?: JSONObject.NULL).put("egitimOran", motor.egitimOrani.toDouble()).put("puanlar", JSONArray(puanlar.toList())))
        ileriJson()?.let { j.put("ileri", it) }
        serbestJson()?.let { j.put("serbest", it) }
        uyari?.let { j.put("uyari", JSONObject().put("z", it.z).put("baslik", it.baslik).put("metin", it.metin).put("oneri", it.oneri).put("tur", it.tur.name.lowercase())) }
        if (derin.surer) j.put("derin", JSONObject().put("sure", derinSuresi(t)).put("hedef", derin.hedef).put("basi", derin.basi).put("basis", derin.bitirmeBasisi(derinSuresi(t))).put("engel", derin.engel).put("izinsiz", derinIzinsiz))
        sorulanAn(t)?.let { j.put("derinSoru", JSONObject().put("z", it.z).put("dk", (anlar.soruldu - it.z + 30_000) / 60_000)) }
        derinOzet?.let { j.put("derinBitti", JSONObject().put("b", it.b).put("sure", it.masada).put("hedef", it.hedef).put("ara", it.ara).put("odak", it.odak).put("enUzun", it.enUzun).put("dagilma", it.dagilma).put("engel", it.engel).put("acilan", it.acilan)) }
        Kesinti.kart()?.let { j.put("kesinti", JSONObject(it.toString()).put("devam", surdurulebilir)) }
        depo.sorun?.let { j.put("depo", it) }
        degerlendirme?.let { j.put("degerlendirme", JSONObject().put("sure", it.s - it.b).put("puan", it.puan)) }
        kutu?.let { j.put("kutu", JSONArray(listOf(it.x.toDouble(), it.y.toDouble(), it.en.toDouble(), it.boy.toDouble()))).put("kisiPuan", it.puan.toDouble()) }
        return j.put("goruldu", goruldu).put("isik", isik.toDouble()).put("hiz", hiz.toDouble()).toString()
    }

    private fun gunJson(g: com.tarikbulbul.cinar.cekirdek.GunOzeti) = JSONObject().put("gun", g.gun).put("masada", g.masada)
        .put("disarida", g.disarida).put("odak", g.odak).put("enUzun", g.enUzun).put("enUzunOdak", g.enUzunOdak).put("oturus", g.oturus)

    /** Oturumlar, günler, ortamlar, işler, eğilim, örüntüler ve seyir modelinin durumu. */
    @Synchronized fun raporJson(): String = JSONObject(seyirci.json(simdi(), isler::ad)).put("kurul", kurulJson()).toString()

    /** Yöntemlerin isabeti: Geçmiş penceresi için. */
    private fun kurulJson(): JSONObject {
        val d = kurul.durum; val o = JSONObject().put("yanit", kurul.notlar.count { it.kesin })
        if (d == null) return o
        fun s(x: Float) = Math.round(x * 100) / 100.0
        return o.put("pay", s(d.pay)).put("kapi", d.kapi).put("sinama", d.sinama?.let { JSONObject().put("n", it.n).put("oneri", s(it.oneri)).put("kurul", s(it.kurul)) } ?: JSONObject.NULL)
            .put("uyeler", JSONArray().also { a -> d.uyeler.forEachIndexed { i, u -> a.put(JSONObject().put("ad", Kurul.UYE_ADI[i]).put("odak", JSONArray().put(u.dogru[0]).put(u.sayi[0])).put("dagilma", JSONArray().put(u.dogru[1]).put(u.sayi[1]))
                .put("guven", s(u.guven)).put("carpan", s(if (u.susturuldu) 0f else u.carpan)).put("sustu", u.susturuldu).put("kaynak", u.kaynak ?: JSONObject.NULL).put("katki", u.katki?.let { k -> JSONArray().put(s(k[0])).put(s(k[1])).put(s(k[2])) } ?: JSONObject.NULL)) } })
            .put("oruntuler", JSONArray(d.oruntuler.map { Kurul.metin(it, seyirci::ortamAdi, isler::ad) }))
            .put("iliski", JSONArray(d.iliskiler.filter { it.phi > 0.8f }.map { Kurul.UYE_ADI[it.i] + " ile " + Kurul.UYE_ADI[it.j] + " çoğu kez birlikte yanılıyor" }))
    }
    /** Dışa aktarılan rapor. Uzun sürebilir, ana iş parçacığında çağrılmaz. */
    @Synchronized fun raporHtml(): String = seyirci.html(simdi(), isler::ad, Rapor.kurulHtml(kurul.durum, seyirci::ortamAdi, isler::ad))
    @Synchronized fun oturumCsv(): String = seyirci.oturumCsv(simdi(), isler::ad)
    @Synchronized fun dakikaCsv(): String = seyirci.dakikaCsv(simdi(), isler::ad)

    @Synchronized
    fun gecmisJson(gunSayisi: Int): String {
        val t = simdi()
        val ilk = Analiz.gunEkle(Analiz.gunBasi(t), -(gunSayisi - 1))
        val d = takip.hepsi(t).filter { it.s > ilk }
        val o = depo.odaklar(ilk) + (if (motor.odakBasi in 0 until t) listOf(Dilim('o', motor.odakBasi, t)) else emptyList())
        val dk = depo.dakikalar(t - 60 * GUN)
        val egri = Analiz.oturusEgrisi(dk)
        val u = depo.uyariSayilari(t - 30 * GUN)
        val tum = takip.hepsi(t).filter { it.t == 'm' }.sumOf { it.sure }
        return JSONObject()
            .put("gunler", JSONArray().also { a -> for (i in 0 until gunSayisi) a.put(gunJson(Analiz.gun(d, o, Analiz.gunEkle(ilk, i)))) })
            .put("saatler", JSONArray(Analiz.saatler(dk).toList())).put("egri", JSONArray(egri.toList())).put("omur", Analiz.odakOmru(egri))
            .put("derin", JSONArray().also { a -> depo.derinler(t - 60 * GUN).takeLast(10).reversed().forEach { a.put(JSONArray(listOf(it.b, it.masada, it.odak, it.ara, isler.ad(it.isi)))) } })
            .put("uyari", JSONArray(u.toList())).put("yanit", model.yanitSayisi).put("toplam", tum)
            .put("nedenler", JSONObject().also { n -> depo.nedenler(t - 30 * GUN).forEach { (k, v) -> n.put(Metin.neden(Neden.entries[k]), v) } })
            .toString()
    }

    private fun hafta(t: Long, kac: Int): com.tarikbulbul.cinar.cekirdek.HaftaOzeti {
        val bas = Analiz.gunEkle(Analiz.haftaBasi(t), -7 * kac)
        val o = depo.odaklar(bas) + (if (motor.odakBasi in 0 until t) listOf(Dilim('o', motor.odakBasi, t)) else emptyList())
        return Analiz.hafta(takip.hepsi(t).filter { it.s > bas }, o, depo.dakikalar(bas), bas, ayar.gunHedef)
    }

    /** Bildirim için. Bu hafta kayıt yoksa null. */
    @Synchronized
    fun haftaMetni(): String? { val t = simdi(); val b = hafta(t, 0); return if (b.masada < 60_000) null else Metin.hafta(b, hafta(t, 1), ayar.gunHedef > 0) + karne.haftalar(t, 1).firstOrNull { it.yanit >= 3 }?.let { "\nSorularda aynı sonuç: ${it.dogru}/${it.yanit}" }.orEmpty() +
        karne.karsi(t).takeIf { it.yeter && !it.derinIyi }?.let { "\nDerin ağ eski yöntemden iyi değil: ${it.derin}/${it.n}, eski ${it.eski}/${it.n}" }.orEmpty() }

    @Synchronized
    fun haftaJson(): String {
        val t = simdi()
        fun j(h: com.tarikbulbul.cinar.cekirdek.HaftaOzeti) = JSONObject().put("bas", h.bas).put("masada", h.masada).put("odak", h.odak).put("disarida", h.disarida)
            .put("enUzunOdak", h.enUzunOdak).put("puan", h.puan).put("saat", h.enIyiSaat).put("gun", h.gunSayisi).put("dagilma", h.dagilma).put("toparlanma", h.toparlanma).put("hedefGunu", h.hedefGunu)
            .put("derin", depo.derinler(h.bas).filter { it.b < Analiz.gunEkle(h.bas, 7) }.sumOf { it.masada } + if (derin.surer && derin.basi in h.bas until Analiz.gunEkle(h.bas, 7)) derinSuresi(t) else 0L)
            .put("isler", JSONArray().also { a -> h.isler.entries.sortedByDescending { it.value[0] }.forEach { a.put(JSONArray().put(isler.ad(it.key)).put(it.value[0]).put(it.value[1])) } })
        return JSONObject().put("bu", j(hafta(t, 0))).put("gecen", j(hafta(t, 1))).toString()
    }

    /** Kullanılan haritanın hücreleri. u: 0 göz, 1 baş. */
    @Synchronized
    fun alanJson(): String {
        val k = motor.kume ?: return "null"
        val u = if (motor.kip == Uzay.BAS || !k.varMi(Uzay.GOZ) || !motor.etkinMi(Uzay.GOZ)) Uzay.BAS else Uzay.GOZ
        val l = k.haritalar(u)
        if (l.isEmpty()) return "null"
        val h = JSONArray(); val m = StringBuilder()
        for (i in l[0].yogunluk.indices) {
            h.put((l.maxOf { it.yogunluk[i] } * 100_000).toInt())
            m.append(if (l.any { it.icinde(i % Bolge.SUTUN, i / Bolge.SUTUN) }) '1' else '0')
        }
        return JSONObject().put("u", u).put("sutun", Bolge.SUTUN).put("satir", Bolge.SATIR).put("x0", Bolge.X0.toDouble()).put("y0", Bolge.Y0.toDouble()).put("adim", Bolge.ADIM.toDouble())
            .put("ust", l.maxOf { it.ust }.toDouble()).put("alt", l.minOf { it.ortaY - 12f }.toDouble()).put("sol", l.minOf { it.sol }.toDouble()).put("sag", l.maxOf { it.sag }.toDouble())
            .put("adlar", JSONArray().also { a -> for (x in k.alanlar) x.bolge(u)?.let { if (x.ad.isNotEmpty()) a.put(JSONArray().put(x.ad).put(it.ortaX.toDouble()).put(it.ortaY.toDouble())) } })
            .put("yogunluk", h).put("maske", m.toString()).toString()
    }

    /** Bir süreyi temsil eden gerçek saniye: modelin puanına göre ortancada duran. Ortalama, hiç yaşanmamış bir an üretirdi. */
    private fun tipik(l: Collection<FloatArray>): FloatArray = if (l.isEmpty()) FloatArray(OdakModeli.ADET) else l.sortedBy { model.puan(it) }[l.size / 2]

    private const val ACIK = "acik"
    private const val AG_GUNLUK = "agGunluk"; private const val AG_HEMEN = "agHemen"; private const val AG_YARIM = "agYarim"; private const val GERI = "geri"
    /** Boşta eğitimin kayıtları: bölümü bitmeden kapanan eğitimler, bugün denenen hareket modelleri, son işin sonucu. */
    private const val AG_YARIM_BOSTA = "agYarimBosta"; private const val DAVRANIS_DENEME = "davranisDeneme"; private const val BOSTA_SON = "bostaSon"
    private val BOSTA_ADI = listOf("derin", "seyir", "ogrenci", "hareket")
    private const val ANI_ARASI = 240_000L
    private const val ERTELE = 3_600_000L
    private const val YENI_ESIK = 1.5f
    private const val DERIN_ACIK = "derinAcik"
    private const val OGRENCI_SOZU = "ogrenciSozu"      // 4.7'de kaldı: öğrenci derin ağın yerinde konuşuyordu
    private const val OLASILIK = "olasilik"
    private val UYGULAMALAR = listOf("derinIzin", "oyalayanlar", OLASILIK)
    private const val ACIK_ODAK = "acikOdak"
    private const val SON_KULLANIM = "sonKullanim"
    private const val SON_YER = "sonYer"
    private const val TABLET = "Tablet"
    /** Göz ayarındaki izinli ekranın sınırı, kamera açısı başına. */
    private const val EKRAN = "ekran_"
    private var ekranYeri = -1
    private const val FOTO_SURE = 1_100L             // bir çekimin süresi
    private const val FOTO_ARA = 3_000L              // iki çekimin arası
    private const val SERI_SURE = 700L               // seride bir çekimin süresi
    private const val FOTO_BEKLEYEN = 200            // etiket bekleyen en çok fotoğraf. Dolunca çekim durur
    private const val FOTO_DURULMA = 4_000L          // son etiketten bu kadar sonra eğitilir
    private const val FOTO_YIGIN = 50                // etiketleme sürse de bu kadar yeni etikette bir eğitilir
    private const val ILERI_YARIM = "ileriYarim"
    private const val ILERI_SORU = 45_000L           // soru bu kadar süre yanıt bekler
    private const val TAM_KAYIT = 12_000              // 40 dakikalık akış
    private const val AN_ARASI = 40                  // görüntüler arası, satır: 8 saniye
    private const val ILERI_AN = 560
    const val SURE_BEKLE = 20_000L                       // "Ne zamandır böyleydin?" bu kadar bekler
    private const val SORU_ARASI = 10 * 60_000L      // ayrılan anın sorusundan önce ve sonra başka soru sorulmayan süre
    private const val ACILIS_ARASI = 120_000L        // ekran açıldıktan sonra "şu an" sorulmayan en kısa süre, en uzunu iki katı
    private const val SORU_SONRASI = 5_000L          // soru kapandıktan sonra olağan ölçümün etiketlenmeyen süresi
    private const val KONUM_TAZE = 60 * 60_000L      // bu kadar önce yapılan konum optimizasyonu ileri ve serbest eğitimde yinelenmez
    private const val SINIR_SAYISI = 8               // sonda her bölümden sorulan sınırdaki an
    private const val ILERI_RESIM = 300              // bellekte en çok bu kadar küçük görüntü
    private const val FOTO_BEKLEME = 180_000L        // bu kadar süre işlem yapılmazsa ölçüm döner
    private const val NOT = "Not"
    private const val GUN = 86_400_000L
    private val DURAKLAR = intArrayOf(15, 30, 45, 60, 90, 120, 150, 180, 240, 300, 360)
}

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
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.Egitim
import com.tarikbulbul.cinar.cekirdek.EgitimGecmisi
import com.tarikbulbul.cinar.cekirdek.EgitimOturumu
import com.tarikbulbul.cinar.cekirdek.EgitimSonucu
import com.tarikbulbul.cinar.cekirdek.EkransizAnlar
import com.tarikbulbul.cinar.cekirdek.Evre
import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.AkisDosyasi
import com.tarikbulbul.cinar.cekirdek.AgEgitimi
import com.tarikbulbul.cinar.cekirdek.AgFoto
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.AgTakvim
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Blok
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.EgitimOnerisi
import com.tarikbulbul.cinar.cekirdek.Dizi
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
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirEtiketi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import com.tarikbulbul.cinar.cekirdek.GecisAlistirma
import com.tarikbulbul.cinar.cekirdek.GozAyari
import com.tarikbulbul.cinar.cekirdek.Konum
import com.tarikbulbul.cinar.cekirdek.KonumOlcusu
import com.tarikbulbul.cinar.cekirdek.Kutu
import com.tarikbulbul.cinar.cekirdek.Neden
import com.tarikbulbul.cinar.cekirdek.Ogrenme
import com.tarikbulbul.cinar.cekirdek.OdakModeli
import com.tarikbulbul.cinar.cekirdek.OnAlistirma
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
        sessiz = SessizEgitim(c, ayar)
        seyirci = Seyirci(c, ayar, depo, agDepo, akislar, motor, yazan, agci, this, { etiketleyici.arsiv to etiketleyici.model }) { sicak }
        motor.gunluk = ::gunlukSatir
        motor.gunlukYargi = { t, y -> if (uyari == null && motor.ayar.egitim) etiketleyici.gunlukYargi(t, y) }
        etiketleyici = Etiketleyici(agDepo, ogrenen, this, akislar, { isler.liste.flatMap { i -> isler.yerler.filter { akislar.varMi(i.id, it.id) }.map { i.id to it.id } } }) { sicak }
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
    /** Model gerçekten kuruluyor. davraniyor, açı aranırken ve kayıt silinirken de açıktır. */
    @Volatile private var davranisKuruluyor = false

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
        motor.yanitAkisiAl()?.let { davranisYanit(y, it) }
        if (davranisEski && !davraniyor && motor.ileri == null && !duzeltiliyor(simdi())) davranisEgit(y)
    }

    /** Geniş sınırla denenmiş açı. iz: o denemenin kayıtları. yetmez: kayıtların dar sınıra sığmadığı görüldü. bekler: modele girmeyi bekleyen ilk yanıtın zamanı, 0: yok. */
    private class Genis(val iz: Long, val yetmez: Boolean, val bekler: Long = 0L)
    private fun genisler(): Map<Pair<Int, Int>, Genis> = ayar.oku(DAVRANIS_GENIS)?.split(' ')?.mapNotNull { s -> s.split(':').takeIf { it.size in 4..5 }?.let { p -> ((p[0].toIntOrNull() ?: return@mapNotNull null) to (p[1].toIntOrNull() ?: return@mapNotNull null)) to Genis(p[2].toLongOrNull() ?: return@mapNotNull null, p[3] == "1", p.getOrNull(4)?.toLongOrNull() ?: 0L) } }?.toMap().orEmpty()
    /** null: geniş model gitti ya da yerine dar sınıra sığan model geçti. */
    @Synchronized private fun genisYaz(y: Pair<Int, Int>, g: Genis?) { val m = genisler(); if (g == null && y !in m) return
        ayar.sakla(DAVRANIS_GENIS, (if (g == null) m - y else m + (y to g)).entries.joinToString(" ") { (k, v) -> "${k.first}:${k.second}:${v.iz}:${if (v.yetmez) 1 else 0}:${v.bekler}" }) }

    /** Hareket modelinin okuduğu kayıtların izi: dosyaların boyu ve son yazıldığı an. */
    private fun davranisIzi(y: Pair<Int, Int>, temel: List<Int>, yerler: List<Int>): Long { val kok = java.io.File(uygulama.filesDir, "ileri")
        return (listOf("a", "s", "y").map { "${it}_${y.first}_${y.second}" } + temel.map { "a_${it}_${y.second}" } + yerler.flatMap { listOf("a_${y.first}_$it", "s_${y.first}_$it") }).fold(7L) { h, ad -> java.io.File(kok, ad).let { (h * 31 + it.length()) * 31 + it.lastModified() } } }

    /** Yanıt kaydedilir. Geniş sınırla kurulmuş model bununla silinmez: boşta yeniden kurulana dek kullanılır. Kayıtların sığmadığı biliniyorsa dar eğitim denenmez; geniş eğitim üç gündür sıra bulamadıysa denenir, yanıtlar modele girsin. */
    private fun davranisYanit(y: Pair<Int, Int>, a: Akis, /** 0 değilse yanıt değil dağılma örneğidir: yapıldığı an. */ ornekAni: Long = 0L) {
        davranisBakis = 0L
        ogrenen.execute {
            val g = genisler()[y]; val m = if (g == null) null else akislar.model(y.first, y.second)
            if (ornekAni == 0L) akislar.yanitEkle(y.first, y.second, a) else akislar.dagilmaEkle(y.first, y.second, a, ornekAni); if (m != null) akislar.modelYaz(y.first, y.second, m)
            val t = simdi(); val gecikti = g != null && g.yetmez && g.bekler != 0L && t - g.bekler !in 0..3 * GUN
            if (g != null && g.yetmez && m != null) { if (gecikti) genisYaz(y, null) else if (g.bekler == 0L) genisYaz(y, Genis(g.iz, true, t)) }
            if (m == null || g?.yetmez != true || gecikti) synchronized(this) { if (davranisYeri == y && akislar.veriVar(y.first, y.second)) davranisEski = true }
        }
    }

    /** Bu işin tam akışı, dayandığı işlerinki, başka açıdaki kayıt ve yanıtlar birlikte. Kendi iş parçacığında çağrılır. */
    private fun davranisKayitlari(isi: Int, yer: Int, temel: List<Int>, yerler: List<Int>, harita: (Boolean, Float, Float) -> Boolean): List<Davranis.Kayit> {
        val l = ArrayList<Davranis.Kayit>(); val a = akislar.egitim(isi, yer)
        if (a != null) l.add(Davranis.Kayit(a))
        for (t in temel) akislar.egitim(t, yer)?.let { l.add(Davranis.Kayit(it)) }
        // Bu açının kaydı kısaysa eksiği, başka açıda yapılmış eğitim tamamlar.
        if (a != null && a.n < TAM_KAYIT) baskaAcidan(isi, yerler, a)?.let { l.add(Davranis.Kayit(it)) }
        // Serbest eğitimde birkaç açı arka arkaya gösterilir: hepsi, bu açıya oturtularak öğrenilir. Çalışması olmayan kayıt (yalnız dağılma örneği) oturtulamaz.
        akislar.serbest(isi, yer)?.let { s -> l.add(Davranis.Kayit(s)); if (s.calismali) for (q in yerler) akislar.serbest(isi, q)?.takeIf { it.calismali }?.let { l.add(Davranis.Kayit(it.oturt(a ?: s))) } }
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
        davranisKuruluyor = true
        // İstek bir kez görüldüyse kalıcıdır: tablet bu arada soğusa da yarıda duran eğitim "kayıt az" sayılmaz.
        val iz = davranisIzi(y, temel, yerler); val darDi = genis && (genisler()[y]?.yetmez == true || akislar.model(y.first, y.second)?.sonuc?.dar == true)
        var hata = false; val durdu = AtomicBoolean(); val kes = { durdu.get() || dur().also { if (it) durdu.set(true) } }
        val m = try { Davranis.egit(davranisKayitlari(y.first, y.second, temel, yerler, harita), harita, n, genis, kes) { davranisOrani = it } } catch (e: Throwable) { Log.e("Cinar", "hareket modeli", e); hata = true; null }
        // Beklerken yeni bir istek geldiyse bu sonuç geçicidir, yine de kullanılır.
        synchronized(this) {
            davraniyor = false; davranisKuruluyor = false
            // Yarıda durmak ya da hata vermek, "kayıt az, model olamaz" demek değildir: eldeki model ve dosyası durur. Duran eğitim yeniden istenir;
            // hata vereni yeni kayıt ya da açının yeniden açılması ister, yoksa saniyede bir yinelenirdi.
            if (m == null && (hata || durdu.get())) { if (!hata && davranisYeri == y) davranisEski = true }
            else {
                davranisBiten++
                // Geniş eğitim model çıkaramadıysa eldeki durur. Yanıttan doğan dar eğitim bütün kayıtları alamadıysa geniş modelin yerine geçmez.
                val g = genisler()[y]; val eldeki = motor.davranis?.takeIf { davranisYeri == y }
                val kalsin = if (genis) m == null else g != null && m?.sonuc?.dar == true && eldeki?.sonuc?.dar == false
                genisYaz(y, if (genis) Genis(iz, m != null && darDi) else if (kalsin) Genis(g!!.iz, true) else null)
                // Eğitim sürerken iş ya da açı silindiyse modeli geri gelmez.
                if (!kalsin && (m == null || akislar.veriVar(y.first, y.second))) akislar.modelYaz(y.first, y.second, m)
                if (m != null) ayiklanacak?.takeIf { it.first to it.second == y }?.let { ayiklanacak = null; ogrenci.ileriCelisen(it.third, m.bakilan, m.ayiklanan) }
                if (davranisYeri == y && !kalsin) motor.davranis = m?.takeIf { akislar.veriVar(y.first, y.second) }
            }
            ileriHesaplandi()
        }
    }

    /** Boşta işin süresine sığmayıp bugün kesilen, ara kaydı olmayan eğitimler: adı ve sayısı. */
    private fun kesikler(): Map<String, Int> = ayar.oku(BOSTA_KESIK)?.split(' ')?.takeIf { it[0] == "${Analiz.gunBasi(simdi())}" }?.drop(1)?.associate { it.substringBefore('=') to (it.substringAfter('=').toIntOrNull() ?: 0) }.orEmpty()
    /** Kesilen eğitim sayılır. Dönüş: bugün bir daha denenmesin. Ölçüm başladığı için duran sayılmaz. */
    @Synchronized private fun kesildi(ad: String): Boolean { if (takip.durum != Durum.BOSTA) return false
        val m = kesikler(); val n = (m[ad] ?: 0) + 1; ayar.sakla(BOSTA_KESIK, (listOf("${Analiz.gunBasi(simdi())}") + (m + (ad to n)).map { "${it.key}=${it.value}" }).joinToString(" ")); return n >= EN_COK_KESIK }

    /** Bekleyen hareket modeli kalmadığı görülen an. */
    private var davranisBakis = 0L
    /**
     * Kaydı olup modeli olmayan bir iş ve açının hareket modelini, açısı açılmadan kurar. Harita kayıtlı eğitimden çıkar, canlı motora dokunulmaz.
     * Boşta, kaydı dar sınıra sığmamış açının modelini de geniş sınırla yeniden kurar, aynı kayıtla bir kez. Geniş eğitim boş belleğin çoğunu
     * aldığı için ölçüm sürerken yapılmaz. Bir açı günde bir denenir.
     */
    private fun davranisSiradaki(t: Long, iplik: Int, dur: () -> Boolean) {
        if (davraniyor || t - davranisBakis in 0 until ERTELE) return
        val genis = takip.durum == Durum.BOSTA; val acik = davranisYeri
        class Aday(val isi: Int, val alanlar: List<AlanAdi>, val temel: List<Int>)
        val adaylar = isler.liste.map { i -> Aday(i.id, i.alanlar.toList(), isler.ileriTemel(i.id).map { it.id }) }; val yerler = isler.yerler.map { it.id }; val metinler = isler.hafizaMetinleri()
        val gun = "${Analiz.gunBasi(t)}"; val denenen = ayar.oku(DAVRANIS_DENEME)?.split(' ')?.takeIf { it[0] == gun }?.drop(1).orEmpty()
        val n = if (iplik > 0) iplik else (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 6); val durdu = { sicak || dur() }
        davraniyor = true; davranisOrani = 0f
        ogrenen.execute {
            var secilen: Pair<Aday, Int>? = null; var harita: ((Boolean, Float, Float) -> Boolean)? = null
            try {
                fun hafiza(isi: Int, yer: Int) = metinler[isi to yer]?.let { Hafiza.oku(it) }
                val genisler = genisler()
                for (a in adaylar) for (q in yerler) {
                    if (secilen != null || durdu() || "${a.isi}:$q" in denenen || !akislar.veriVar(a.isi, q)) continue
                    // Ölçümün açık açısını davranisBak kurar.
                    val y = a.isi to q; val m = akislar.model(a.isi, q); val g = genisler[y]; if (!genis && (m != null || y == acik)) continue
                    if (m != null && (m.sonuc.dar != true && g == null || g?.iz == davranisIzi(y, a.temel, yerler.filter { it != q }))) continue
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
            davranisKur(a.isi to q, a.temel, yerler.filter { it != q }, harita!!, n, genis, durdu)
            // Süreye sığmayan geniş eğitimin ara kaydı yoktur: ikinci kez kesildiyse o gün bırakılır, yoksa bütün gece baştan başlardı.
            if (durdu()) { if (sicak || !kesildi("${a.isi}:$q")) ayar.sakla(DAVRANIS_DENEME, (listOf(gun) + denenen).joinToString(" ")); if (sicak) synchronized(this) { davranisBakis = t } }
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
    private var secimGunu = 0L; private var secimSayisi = 0; /** Çelişki sorusu günlük hakkın hepsini yemesin. */ private var celiskiSayisi = 0

    /** Etiketçilerin dosyaları okundu. Ölçümde beklenmez, boşta eğitim boş arşivle başlamasın diye bakılır. */
    private var etiketHazir = false
    private fun agYukle() { val no = ++agNo; onNo++; onAn = 0L; anlar.sil(); bellek = null; duzeltmeHazir = false; kurul = Kurul(); motor.kurul = kurul; etiketHazir = false; etiketleyici.yukle(); ogrenci.yukle()
        // Etiketçiler aynı iş parçacığında, bundan önce sıraya girdi.
        ogrenen.execute { synchronized(this) { if (no == agNo) etiketHazir = true } }
        yazan.execute { val b = agDepo.bellek(); val m = agDepo.model(); val k = agDepo.karne(); val ku = agDepo.kurul(); val eski = m == null && agDepo.modelEski()
            // Üç ağlı eski model konuşmayı sürdürür, yenisi için bir kez baştan eğitim istenir.
            val az = m != null && !m.tamSayi && ayar.oku(AG_DOKUZ) == null
            synchronized(this) { if (no == agNo) { if (az) ayar.sakla(AG_DOKUZ, "1"); if (eski || az && ayar.oku(AG_HEMEN) == null) ayar.sakla(AG_HEMEN, "1"); bellek = b; karne = k; kurul = ku; motor.kurul = ku; motor.ag = m; karneIsle(); kurulOgren(false) } } }
        duzeltmeleriBitir(no, 3) }

    /** Soruya yanıt geldi: üyelerin o anki yargısı kurula yazılır. */
    private fun kurulEkle(z: Long, rastgele: Boolean, etiket: Int, v: FloatArray, ortam: Int, isi: Int) {
        val k = kurul
        k.ekle(Kurul.not(z, rastgele, etiket, v, k.baglam(z, v[11], v[12], ortam, isi))); kurulOgren(true)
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
            if (motor.ayar.egitim) etiketleyici.gunlukYanit(u.z, q.etiket, u.rastgele)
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
        if (motor.ayar.egitim && t - sonAni > if (serbestSuruyor) ANI_SIK else ANI_ARASI) motor.sonPencere()?.let { p -> sonAni = t + kotlin.random.Random.nextLong(60_000L); b.ekle(Ani(t, y.first, y.second, Etiket.YOK, 0, false, Ani.sikistir(p))) }
        if (t / 1000 % 10 == 0L) yeniSayisi = if ((motor.sonPencere()?.let { b.yenilik(y.first, y.second, it) } ?: 0f) > YENI_ESIK) yeniSayisi + 1 else 0
        if (t - sonBellekKaydi > 900_000L && b.degisen.isNotEmpty()) bellekSakla(t)
        // Serbest eğitimde sırayı serbestEgit verir.
        if (serbestSuruyor || duzeltiliyor(t)) return
        agEgit(t, b)
        if (motor.ayar.egitim && motor.ileri == null) ogrenci.bak(t, agEgitiyor || onSuruyor || seyirci.egitiyor || davraniyor)
    }

    private fun bellekSakla(t: Long) { val b = bellek ?: return; sonBellekKaydi = t; if (b.degisen.isEmpty()) return
        // Haftalar tek tek, yazan iş parçacığında dosya biçimine çevrilir.
        val h = b.degisen.toSet(); val m = b.anilar.filter { it.hafta in h }.groupBy { it.hafta }; b.degisen.clear(); val no = agNo; yazan.execute { for (q in h) if (no == agNo) agDepo.bellekYaz(mapOf(q to m[q]?.let(Bellek::yaz))) } }

    private fun agGunlugu(): List<AgTakvim.Not> = AgTakvim.oku(ayar.oku(AG_GUNLUK))

    /**
     * İnce ayar ve baştan eğitimin vakti [AgTakvim] içindedir. Baştan eğitim bütün bellekledir.
     * İleri eğitimden sonra beklenmez. Eğitim ölçümü durdurmaz, eldeki ağ yeni ağ kapıdan geçene kadar çalışır.
     * dur: eğitimi başlatanın durdurma isteği, null: yok (olağan ölçüm). İstekle duran eğitim ertelenmez, ara kaydından hemen sürdürülebilir.
     * iplik: serbest eğitimin iş parçacığı sayısı, 0: olağan. Serbest eğitimde gün sınırları yoktur, yeni yanıt ya da belirgin ilerlemiş bir
     * etiketsiz alıştırma ([onAlistir]) gerekir; ısınan eğitim birkaç dakika sonra sürer.
     */
    private fun agEgit(t: Long, b: Bellek, iplik: Int = 0, dur: (() -> Boolean)? = null) {
        if (agEgitiyor || onSuruyor || sicak || agErtele - t in 1..ERTELE || !motor.ayar.egitim || motor.ileri != null || davraniyor || ogreniyor || motor.fotoModu || motor.ogretim) return
        val g = agGunlugu(); val yanitlar = b.yanitlar; val hemen = ayar.oku(AG_HEMEN) != null
        val onVakti = iplik > 0 && AgTakvim.onVakti(g, yanitlar, t, onAn, ayar.oku(AG_ON)?.toLongOrNull()); val haftalikVakti = motor.ag == null || onVakti || AgTakvim.haftalikVakti(g, t, yanitlar, iplik > 0)
        // Haftalık eğitim dakikalar sürer, kapanınca biten bölümden sonrası sürdürülür. İki kez hiçbir bölümü bitmeden kapandıysa o gün için kısa olan yapılır.
        // Boşta kapanan eğitim ayrı sayılır: ölçümdeki eğitimi kısaltmasın, baştan eğitim isteğini ince ayara harcamasın.
        val bosta = dur != null && takip.durum == Durum.BOSTA; val yarimAdi = if (bosta) AG_YARIM_BOSTA else AG_YARIM
        val bugun = Analiz.gunBasi(t); val yarim = ayar.oku(yarimAdi)?.split(' ')?.takeIf { it.size == 2 && it[0] == "$bugun" }?.get(1)?.toIntOrNull() ?: 0
        // Yalnız alıştırma ilerlediyse kısa eğitim yapılmaz: yeni yanıt yoktur.
        if (!hemen && !(onVakti && yarim < 2) && !(if (iplik > 0) AgTakvim.serbestVakti(g, yanitlar, t, ayar.oku(AG_IZ)) else AgTakvim.gunlukVakti(g, yanitlar, t))) { agErtele = t + 60_000L; return }
        val haftalik = motor.ag == null || ayar.oku(AG_HEMEN)?.startsWith(GERI) == true || (hemen || haftalikVakti) && yarim < 2
        if (bosta && yarim >= 2 && (hemen || haftalikVakti)) return
        if (haftalik) ayar.sakla(yarimAdi, "$bugun ${yarim + 1}")
        agOrani = 0f; val im = ayar.oku(AG_HEMEN)
        val no = agNo; val once = motor.ag.takeIf { im?.startsWith(GERI) != true }; val canli = karne.notlar.associate { it.z to it.derin }
        val yerler = isler.liste.flatMap { i -> isler.yerler.map { i.id to it.id } }; val tarih = yerler.associateWith { (i, y) -> isler.ileriOzet(i, y)?.get(0) ?: 0L }
        val acik = if (hafizaIsi != 0 && motor.yer != 0) Triple(hafizaIsi to motor.yer, ArrayList(motor.hafiza.bloklar), motor.hafiza.takeIf { it.fotoYuklu }?.fotolar) else null; val hafizalar = isler.hafizaMetinleri(); val kayitli = isler
        val arsiv = etiketleyici.arsiv; val etiketci = etiketleyici.model
        agEgitiyor = true
        agci.execute {
            var iz: String? = null; var onSayi = 0L
            val c = try {
                // Etiketçilerin denetimi kötüyse etiketleri hiç girmez, yetene dek yarım girer. Ağların oyu verilmez: derin ağ kendi tahminini öğrenmez.
                val guven = etiketci.denetim.pay(etiketci.oncelik)
                val yumusak = if (guven == 0f) null else { q: List<OyArsivi.Yanit>, b: Int -> arsiv.yumusak(q, etiketci.denetim, etiketci.oncelik, etiketci.hafiza, gosteri = false, gorulmez = { AgEgitimi.bolumu(it * GUN) == b }).map { OyArsivi.Etiketi(it.oturum, it.z, it.p, it.agirlik * guven) } }
                // Eğitimin gördüğü anlar dosyada da dursun: uygulama kapanırsa ara kayıt aynı veriyle sürdürülür.
                val cikan = Bellek.fazla(synchronized(this) { b.kopya() }); val anilar = synchronized(this) { if (no == agNo) { b.cikar(cikan); bellekSakla(t) }; b.kopya() }
                val ara = if (!haftalik) null else AgEgitimi.Ara(if (im?.startsWith(GERI) == true) null else agDepo.ara()) { m -> ayar.sakla(yarimAdi, null); yazan.execute { if (no == agNo) agDepo.araYaz(m) } }
                val on = if (haftalik) onGetir(onNo)?.also { onSayi = it.hazir }?.baslangic() else null
                // Kaydın yapıldığı günlerin fotoğrafları, o kaydı sınarken sayılmaz.
                val fotolar = agFotolari(hafizalar, acik, kayitli); val serbestGun = agDepo.ogrenciGunleri('k'); val ileriGun = agDepo.ogrenciGunleri('i'); val pay = akislar.egitimPayi(yerler); val k = yerler.mapNotNull { (i, y) -> akislar.egitim(i, y, pay)?.let { AgEgitimi.Kayit(i, y, it, tarih[i to y] ?: 0L, fotolar[i to y]?.second.orEmpty() + ileriGun[i to y].orEmpty()) } } + yerler.mapNotNull { (i, y) -> akislar.serbest(i, y, pay)?.let { AgEgitimi.Kayit(i, y, it, akislar.serbestAni(i, y), serbestGun[i to y].orEmpty() + akislar.oturumlar('s', i, y).filter { o -> o.an > 0 }.map { o -> o.an / GUN }) } }
                AgEgitimi.egit(anilar, k, once, haftalik, t, canli, if (iplik > 0) iplik else if (haftalik) 2 else 1, { agOrani = it }, ara, fotolar.mapValues { it.value.first }, { y, e, son -> yazan.submit(Runnable { }).get(); agDepo.agDuyulari(y, e, son) }, yumusak, on, { i, y, son -> agDepo.egitimKayitlari(i, y, son) }) { sicak || no != agNo || dur?.invoke() == true }
                    // Sürdürülen eğitim, başladığı andan sonraki yanıtları görmemiştir.
                    .also { val son = ara?.z?.takeIf { it != t && ara.dolu } ?: Long.MAX_VALUE; iz = AgTakvim.iz(Bellek().apply { this.anilar.addAll(anilar.filter { it.z <= son && it.olay <= son }) }.yanitlar) }
            } catch (e: Throwable) { Log.e("Cinar", "derin ağ", e); null }
            synchronized(this) {
                agEgitiyor = false
                if (no != agNo) return@synchronized
                val istekle = dur?.invoke() == true && !sicak
                if (c?.neden == AgEgitimi.Neden.DURDU && (istekle || iplik > 0)) {
                    // Sayılan, uygulamayı kapatan eğitimdir. İstekle duran, serbest eğitimde ısınıp duran da sayılmaz.
                    if (haftalik && ayar.oku(yarimAdi) != null) ayar.sakla(yarimAdi, if (yarim == 0) null else "$bugun $yarim")
                    if (!istekle) agErtele = simdi() + SOGUMA; return@synchronized
                }
                if (c == null || c.neden == AgEgitimi.Neden.DURDU) { agErtele = simdi() + ERTELE; return@synchronized }
                // İstek ancak eğitim bitince silinir: uygulama yarıda kapanırsa unutulmaz. Eğitim sürerken yeni istek geldiyse o kalır.
                agBiten++; ayar.sakla(AG_IZ, iz); ayar.sakla(yarimAdi, null); if (ayar.oku(AG_HEMEN) == im) ayar.sakla(AG_HEMEN, null)
                if (haftalik) { agAraSil(); ayar.sakla(AG_ON, "$onSayi") }
                // Geri alınan kaydın modeli, yerine yenisi çıkmasa da kullanılmaz.
                if (im?.startsWith(GERI) == true && c.model == null) { agDepo.modelYaz(null); motor.ag = null }
                c.model?.yalniz(isler.liste.map { it.id }.toSet(), isler.yerler.map { it.id }.toSet())?.let { m -> agDepo.modelYaz(m); motor.ag = m }
                val s = c.aday
                val bos = AgModeli.Sayi(0, 0); ayar.sakla(AG_GUNLUK, AgTakvim.yaz(g + AgTakvim.Not(t, haftalik, c.neden.ordinal, s?.odak ?: bos, s?.dagilma ?: bos, s?.gunYeter == true, c.sure)))
                if (c.model != null && !serbestSuruyor) soyle("Derin öğrenme güncellendi", 40)
                dinleyici?.degisti()
            }
        }
    }

    /** Derin ağın etiketsiz alıştırması. on ve onVeri yalnız agci iş parçacığında okunur ve değişir. onNo: değiştiyse eldeki ağlar eskimiştir. */
    private var on: OnAlistirma.Durum? = null; private var onVeri: OnAlistirma.Veri? = null; private var onYuklu = -1; @Volatile private var onNo = 0
    private var onSuruyor = false; /** Alıştırmanın hedefine ne kadar yakın, -1: daha bilinmiyor. */ @Volatile private var onOrani = -1f
    /** Kullanılabilir alıştırmanın an sayısı ([OnAlistirma.Durum.hazir]). Sonraki dilim onAni'den önce başlamaz. */
    private var onAn = 0L; private var onAni = 0L; private var onYarim = false
    private var sonDilimSeyir = false; /** Serbest eğitimde bir eğitimin sürdüğü son an. */ private var sonAgir = 0L
    private fun onGetir(n: Int): OnAlistirma.Durum? { if (onYuklu != n) { yazan.submit(Runnable { }).get(); on = agDepo.on(); onVeri = null; onYuklu = n }; return on }
    /** Silinen anları görmüş ağ kalmaz: alıştırma kalan anlarla baştan başlar. */
    private fun onSil() { onNo++; onAn = 0L; onAni = 0L; onYarim = false; yazan.execute { agDepo.onYaz(null) } }

    /**
     * Etiketsiz alıştırmanın bir dilimi, en çok bir dakika. Hedefine vardıysa saatte bir yeni anlara bakılır. Yarıda kalmış baştan eğitim varken
     * beklenir: o, aynı başlangıç ağlarıyla sürmelidir.
     */
    private fun onAlistir(t: Long, b: Bellek, iplik: Int, dur: () -> Boolean) {
        if (agirSuruyor || sicak || onAni - t in 1..ERTELE || !motor.ayar.egitim || motor.ileri != null || motor.fotoModu || motor.ogretim) return
        val n = onNo; onSuruyor = true; onOrani = -1f; val g = agGunlugu(); val y = b.yanitlar
        val tamBekler = ayar.oku(AG_HEMEN) != null || if (iplik > 0) AgTakvim.serbestVakti(g, y, t, ayar.oku(AG_IZ)) || AgTakvim.onVakti(g, y, t, onAn, ayar.oku(AG_ON)?.toLongOrNull()) else AgTakvim.gunlukVakti(g, y, t)
        agci.execute {
            val son = System.nanoTime() + ON_DILIM * 1_000_000; val durdu = { sicak || n != onNo || dur() }; var ilerledi = false; var bekle = ERTELE
            val surer = try {
                val d = onGetir(n) ?: OnAlistirma.yeni().also { on = it }; val once = d.adim
                // Az önce duran eğitimin ara kaydı daha yazılıyor olabilir.
                yazan.submit(Runnable { }).get()
                if (agDepo.araVar()) {
                    // Serbest eğitim kapanınca vakti kalmayan tam eğitimin ara kaydı, alıştırmayı bir gün bekletmesin.
                    if (!tamBekler) agAraSil(); bekle = SOGUMA; !tamBekler } else {
                    if (d.bitti || onVeri?.taze(t) != true) { onVeri = null
                        // Yeni yanıt gelmeyince eğitim de bellek bakımı da olmaz: etiketsiz anların tavanı burada da korunur.
                        val cikan = Bellek.fazla(synchronized(this) { b.kopya() }); val bos = synchronized(this) { if (n == onNo && cikan.isNotEmpty()) { b.cikar(cikan); bellekSakla(t) }; b.kopya() }.filter { it.etiket == Etiket.YOK && it.z <= t }
                        if (d.hedefle(bos, t)) onVeri = OnAlistirma.hazirla(d, bos, t, { y, e, z -> agDepo.agDuyulari(y, e, z) }, durdu) }
                    onVeri?.let { v -> check(OnAlistirma.calis(d, v, if (iplik > 0) iplik else 2, son, { onOrani = it }, durdu)) { "ağırlıklar bozuldu" } }
                    if (d.adim > once) { ilerledi = true; val m = d.yaz(); yazan.execute { if (n == onNo) agDepo.onYaz(m) } }
                    val kaldi = !d.bitti && (onVeri != null || durdu()); if (d.bitti) onVeri = null; kaldi }
            } catch (e: Throwable) { Log.e("Cinar", "derin ağ alıştırması", e); onYuklu = -1; false }
            synchronized(this) {
                onSuruyor = false; if (n != onNo) return@synchronized
                if (onYuklu == n) onAn = on?.hazir ?: 0L
                onYarim = surer; onAni = simdi() + if (surer) 3_000L else bekle; if (ilerledi) agBiten++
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
    private fun agCikar(isi: Int?, yer: Int?) { bellek?.sil(isi, yer); onSil(); etiketleyici.cikar(isi, yer); ogrenci.cikar(isi, yer, true); bellekSakla(simdi()); agYeri = -1 to 0
        anlar.cikar { (isi == null || it.isi == isi) && (yer == null || it.yer == yer) }
        if (isi != null && kurul.degistir(Kurul.IS, isi, -1)) kurulOgren(true)
        motor.ag?.yalniz(isler.liste.map { it.id }.toSet(), isler.yerler.map { it.id }.toSet())?.let { m -> motor.ag = m; val no = agNo; yazan.execute { if (no == agNo) agDepo.modelYaz(m) } } }

    private fun agSil(arsivDe: Boolean = true) { agNo++; onSil(); etiketHazir = true; duzeltmeHazir = true; bellek = Bellek(); karne = Karne(); kurul = Kurul(); motor.kurul = kurul; motor.ag = null; agYeri = -1 to 0; bekleyen = null; anlar.sil(); ayar.sakla(AG_GUNLUK, null); ayar.sakla(AG_IZ, null); ayar.sakla(AG_ON, null); ayar.sakla(AG_HEMEN, null); ayar.sakla(AG_YARIM, null); ayar.sakla(AG_YARIM_BOSTA, null); karneIsle(); seyirci.sil(); etiketleyici.sil(); ogrenci.sil(arsivDe); depo.aralikSil(); yazan.execute { agDepo.sil(arsivDe) } }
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
    val agirSuruyor: Boolean @Synchronized get() = agEgitiyor || onSuruyor || seyirci.egitiyor || ogrenci.egitiyor || davraniyor || ogreniyor

    /**
     * Sırası gelen tek ağır eğitimi başlatır: derin ağ, Seyir, öğrenci, hareket modeli; kalan zamanda derin ağın ve Seyir'in etiketsiz alıştırması
     * dilim dilim, dönüşümlü. Biri sürüyorsa yenisini başlatmaz. Vakit kuralları
     * eğitimlerin kendisindedir, burada değişmez. dur doğru döndüğünde süren eğitim ara kaydını bırakıp durur; her eğitim kendini başlatanın
     * isteğine bakar, geri alınacak ortak bir bayrak yoktur. Kilit altında çağrılır, beklemez. Dönüş: bir eğitim sürüyor.
     * iplik: serbest eğitimin iş parçacığı sayısı, vakit kuralları gevşer. 0: olağan.
     */
    private fun siradakiAgir(t: Long, iplik: Int, dur: () -> Boolean): Boolean {
        if (agirSuruyor) return true
        val b = bellek ?: return false
        if (duzeltiliyor(t)) return false
        agEgit(t, b, iplik, dur)
        if (!agirSuruyor && (takip.durum != Durum.BOSTA || (kesikler()["seyir"] ?: 0) < EN_COK_KESIK)) seyirci.bak(t, motor.ayar.egitim, iplik, dur, false, ::seyirKayitlari)
        if (!agirSuruyor && motor.ayar.egitim) ogrenci.bak(t, false, iplik, dur)
        if (!agirSuruyor && motor.ayar.egitim && !sicak) davranisSiradaki(t, iplik, dur)
        // Ölçüme tek iş parçacığı kaldıysa dilimlerin arasında bir dakika boş bırakılır.
        if (!agirSuruyor && motor.ayar.egitim && (iplik != 1 || t - sonAgir !in 0 until DILIM_ARASI)) {
            if (sonDilimSeyir) onAlistir(t, b, iplik, dur)
            if (!agirSuruyor) { seyirci.alistirmaBak(t, iplik, dur); if (seyirci.egitiyor) sonDilimSeyir = true else if (!onSuruyor) onAlistir(t, b, iplik, dur) }
            if (onSuruyor) sonDilimSeyir = false
        }
        return agirSuruyor
    }

    /** Şimdi eğitilen model ya da boş. */
    private fun egitilen() = if (agEgitiyor || onSuruyor) "derin" else if (seyirci.egitiyor) "seyir" else if (ogrenci.egitiyor) "ogrenci" else if (davraniyor) "hareket" else ""

    /** Boşta işin başındaki sayılar, null: iş sürmüyor ya da daha eğitime bakılmadı. */
    private var bostaBasi: IntArray? = null; private var bostaKesik = 0
    /** Boşta iş sürüyor, ısı yüzünden eğitime bakmasa da. */
    private var bostaIsi = false

    /** null: eğitime bakılabilir. Ölçüm sürerken ısıyı servis yazar, ona dokunulmaz. */
    private fun bostaEngeli(isindi: Boolean): BostaHal? {
        if (takip.durum != Durum.BOSTA || hazirlik || aktariliyor || !motor.ayar.egitim) return BostaHal.ENGEL
        sicak = isindi; bostaIsi = true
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
            if (bostaBasi == null) { bostaBasi = bitenler(); bostaKesik = seyirci.kesilen }
            val t = simdi()
            if (dur()) BostaHal.BITTI else if (siradakiAgir(t, if (serbestSuruyor) sessiz.enCok else 0, dur)) BostaHal.CALISIYOR else if (seyirci.alistirmaArasi(t) || onYarim || duzeltiliyor(t)) BostaHal.ARA else BostaHal.BITTI
        }
    }

    /** Boşta iş bitti, eğitimi durdu. Isı artık ölçülmüyor: eski değer bir sonraki ölçümü bekletmesin. */
    @Synchronized
    fun bostaBitti(sonuc: BostaSonuc) {
        bostaIsi = false; if (takip.durum == Durum.BOSTA) sicak = false
        val once = bostaBasi ?: return; bostaBasi = null; val son = bitenler(); if (sonuc != BostaSonuc.SICAK && seyirci.kesilen > bostaKesik) kesildi("seyir")
        val l = BOSTA_ADI.indices.filter { son[it] > once[it] }.map { BOSTA_ADI[it] }
        if (l.isNotEmpty() || sonuc != BostaSonuc.TAMAM) ayar.sakla(BOSTA_SON, "${simdi()} ${sonuc.name} ${l.joinToString(",")}")
    }

    /**
     * Boşta eğitimin son hâli ve bekleyen işler. son: 0 hiç olmadı. sonuc: [BostaSonuc] adı ya da boş. yapilan: o işte sonuna varanlar. suren: şimdi eğitilen ya da boş.
     * bekleyen: vakti gelmiş olanlar; "alistirma" Seyir'in, "onalistirma" derin ağın yarım kalan etiketsiz alıştırmasıdır. hazir: dosyalar okunmadıysa bekleyen boştur.
     */
    @Synchronized
    fun bostaJson(): String {
        val t = simdi(); val p = ayar.oku(BOSTA_SON)?.split(' ')?.takeIf { it.size == 3 }; val b = bellek
        val bekleyen = listOfNotNull("derin".takeIf { b != null && (ayar.oku(AG_HEMEN) != null || AgTakvim.gunlukVakti(agGunlugu(), b.yanitlar, t)) }, "seyir".takeIf { seyirci.bekliyor(t) }, "alistirma".takeIf { seyirci.alistirmaArasi(t) }, "onalistirma".takeIf { onYarim }, "ogrenci".takeIf { ogrenci.bekliyor(t) }, "hareket".takeIf { davranisEski })
        return JSONObject().put("son", p?.get(0)?.toLongOrNull() ?: 0L).put("sonuc", p?.get(1) ?: "").put("yapilan", JSONArray(p?.get(2)?.split(',')?.filter { it.isNotEmpty() }.orEmpty()))
            .put("suren", egitilen())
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

    // ---- Eğitim durumu ve önerisi ----

    private val egitimDosyalari by lazy { EgitimDosyalari(java.io.File(uygulama.filesDir, "ileri"), akislar, depo) }
    /** Son okunan özet, null: daha okunmadı. Eskidiyse arka planda tazelenir, beklenmez. */
    private fun egitimOzeti(t: Long): EgitimDosyalari.Ozet? { val d = egitimDosyalari; if (d.eski(davranisBiten)) d.tazele(davranisBiten, isler.liste.flatMap { i -> isler.yerler.map { i.id to it.id } }, t); return d.ozet }
    /** Günlük saniyede bir baştan çözülmesin. */
    private var notMetni: String? = null; private var notlar: List<AgTakvim.Not> = emptyList()
    private fun agNotlari(): List<AgTakvim.Not> { val m = ayar.oku(AG_GUNLUK); if (m != notMetni) { notlar = AgTakvim.oku(m); notMetni = m }; return notlar }

    /**
     * Beş üyenin eğitimi, Kurul'daki sırasıyla. Yalnız eğitimlerin kendi bayraklarından ve takvimlerinden okunur, tahmin içermez. Alanlar [UyeDurumu]nda.
     * Saniyede bir çağrılabilir: dosya okumaz.
     */
    @Synchronized
    fun egitimDurumu(): String {
        val t = simdi(); val o = egitimOzeti(t)
        return JSONObject().put("t", t).put("uyeler", JSONArray(listOf(belirtiDurumu(t), hareketDurumu(t, o), derinDurumu(t), seyirDurumu(t), ogrenciDurumu(t)).map { it.json() })).toString()
    }

    /**
     * Vakti gelmiş eğitimi durduran, eğitimlerin baktığı sırayla. acikAci: olağan ölçümde açının tanınmış olması gerekir. baska: başka bir eğitim, kullanıcınınki de.
     * isi: ısı bu eğitimi durdurur.
     */
    private fun egitimEngeli(t: Long, acikAci: Boolean, baska: Boolean, ertelendi: Boolean, isi: Boolean = sicak): Engel { val bosta = takip.durum == Durum.BOSTA
        return when {
            if (bosta) !bostaIsi else serbestSuruyor && takip.durum == Durum.DURAKLATILDI || acikAci && (motor.evre != Evre.OLCUYOR || motor.yer == 0 || hafizaIsi != isler.secili.id) -> Engel.OLCUM
            isi -> Engel.SICAK
            !bosta && serbestSuruyor && sessiz.pilDusuk -> Engel.PIL
            baska -> Engel.BASKA
            ertelendi || duzeltiliyor(t) -> Engel.VAKIT
            else -> Engel.BOS
        } }

    /** "Kendini eğitme"ye bağlı üyeler. istek: vakti gelmiş eğitimi var. yeni: öğrenilmemiş yanıtı var, vakti gelmedi. */
    private fun egitimHali(hazir: Boolean, egitiliyor: Boolean, istek: Boolean, az: Boolean, yeni: Boolean, engel: () -> Engel): Pair<UyeHali, Engel> =
        if (egitiliyor) UyeHali.EGITILIYOR to Engel.BOS else if (!motor.ayar.egitim || !ayar.dikkat) UyeHali.KAPALI to Engel.BOS else if (!hazir) UyeHali.BILINMIYOR to Engel.BOS
        else if (istek) UyeHali.BEKLIYOR to engel() else if (az) UyeHali.AZ to Engel.BOS else if (yeni) UyeHali.BEKLIYOR to Engel.VAKIT else UyeHali.HAZIR to Engel.BOS

    /** Kurul üyenin sözünün hepsini geri almadı. Belgeli üyenin çarpanında deneyimin payı zaten vardır. */
    private fun kurulSozu(i: Int): Boolean { val d = kurul.durum ?: return ayar.dikkat; val u = d.uyeler.getOrNull(i) ?: return ayar.dikkat; return ayar.dikkat && (if (u.belge != null) u.carpan else 1 - d.pay + d.pay * u.carpan) > 0f }
    /** Kullanıcının kendi eğitimi sürüyor ya da başlamak üzere. */
    private fun kendiEgitimi() = takip.durum != Durum.BOSTA && (motor.ileri != null || motor.ogretim || motor.fotoModu || serbestSuruyor && ileriIstek != null)
    /** Ağır eğitimler sırayla yapılıyor: serbest eğitimde ve boşta. */
    private fun sirayla() = serbestSuruyor || takip.durum == Durum.BOSTA

    private fun belirtiDurumu(t: Long): UyeDurumu {
        val bekler = takip.durum != Durum.BOSTA && (fotoYeni > 0 || motor.kareEski)
        return UyeDurumu("belirtiler", if (ogreniyor) UyeHali.EGITILIYOR else if (!ayar.dikkat) UyeHali.KAPALI else if (bekler) UyeHali.BEKLIYOR else UyeHali.HAZIR,
            if (fotoYeni > 0 && sicak) Engel.SICAK else if (fotoBekle(t)) Engel.VAKIT else Engel.BOS, son = kareBitis, model = true, soz = ayar.dikkat)
    }

    /** Ölçümde açık açının, yokken en son kurulmuş modelin durumu. Açık açı "Kendini eğitme" kapalıyken de eğitilir. */
    private fun hareketDurumu(t: Long, o: EgitimDosyalari.Ozet?): UyeDurumu {
        val bosta = takip.durum == Durum.BOSTA; val acik = davranisYeri.takeIf { !bosta && it.first != 0 }; val isNolari = isler.liste.map { it.id }; val yerler = isler.yerler.map { it.id }
        val kayitli = o?.acilar?.filterKeys { it.first in isNolari && it.second in yerler }.orEmpty(); val y = acik ?: kayitli.entries.filter { it.value.model?.sonuc != null }.maxByOrNull { it.value.model!!.an }?.key
        val m = kayitli[y]?.model; val s = (if (acik != null) motor.davranis?.sonuc else null) ?: m?.sonuc
        fun denendi(a: Pair<Int, Int>) = ayar.oku(DAVRANIS_DENEME)?.split(' ')?.let { it[0] == "${Analiz.gunBasi(t)}" && "${a.first}:${a.second}" in it.drop(1) } == true
        val istek = if (acik != null) davranisEski || davraniyor && s == null else bosta && motor.ayar.egitim && kayitli.any { (a, d) -> d.oturum > 0 && d.model == null && !denendi(a) }
        val hal = if (davranisKuruluyor) UyeHali.EGITILIYOR else if (!ayar.dikkat) UyeHali.KAPALI else if (o == null && s == null) UyeHali.BILINMIYOR else if (istek) UyeHali.BEKLIYOR else if (s == null) UyeHali.AZ else UyeHali.HAZIR
        return UyeDurumu("hareket", hal, if (hal == UyeHali.BEKLIYOR) egitimEngeli(t, true, ogreniyor || !bosta && motor.ileri != null || bosta && agirSuruyor, bosta && t - davranisBakis in 0 until ERTELE, bosta && sicak) else Engel.BOS,
            (davranisOrani * 100).toInt(), m?.an ?: 0L, if (s == null) "" else if (s.guc > 0f) "SOZ" else "AYIRAMADI", yuzde = s?.let { it.calisma to it.bilinen }, model = s != null, soz = s != null && s.guc > 0f && kurulSozu(Kurul.HAREKET), isi = y?.first ?: 0, yer = y?.second ?: 0)
    }

    private fun derinDurumu(t: Long): UyeDurumu {
        val b = bellek; val g = agNotlari(); val son = g.lastOrNull(); val neden = son?.let { AgEgitimi.Neden.entries.getOrNull(it.neden) }; val ag = motor.ag; val y = b?.yanitlar.orEmpty()
        // Olağan ölçümde Seyir'in ya da öğrencinin eğitimi bitmeden istenmişse sıradadır, daha başlamamıştır.
        val sirada = agEgitiyor && (seyirci.egitiyor || ogrenci.egitiyor)
        val vakti = ayar.oku(AG_HEMEN) != null || if (serbestSuruyor) AgTakvim.serbestVakti(g, y, t, ayar.oku(AG_IZ)) || AgTakvim.onVakti(g, y, t, onAn, ayar.oku(AG_ON)?.toLongOrNull()) else AgTakvim.gunlukVakti(g, y, t)
        val (hal, engel) = egitimHali(b != null, onSuruyor || agEgitiyor && !sirada, vakti || sirada, ag == null && (neden == null || neden == AgEgitimi.Neden.AZ_ORNEK), y.any { it > (son?.z ?: 0L) && it <= t }) {
            egitimEngeli(t, !serbestSuruyor, sirada || kendiEgitimi() || davraniyor || ogreniyor || sirayla() && agirSuruyor, agErtele - t in 1..ERTELE) }
        return UyeDurumu("derin", hal, engel, if (!onSuruyor) (agOrani * 100).toInt() else if (onOrani < 0f) -1 else (onOrani * 100).toInt(), son?.z ?: 0L, neden?.name ?: "", son?.odak, son?.dagilma, model = ag != null, soz = (ag?.sonuc?.guc ?: 0f) > 0f && kurulSozu(Kurul.DERIN))
    }

    private fun seyirDurumu(t: Long): UyeDurumu {
        val d = seyirci.sonDeneme; val neden = d?.let { SeyirEgitimi.Neden.entries.getOrNull(it[2].toInt()) }; val kisisel = seyirci.kisisel != null
        val (hal, engel) = egitimHali(seyirci.hazir, seyirci.egitiyor, seyirci.bekliyor(t), !kisisel && (neden == null || neden == SeyirEgitimi.Neden.AZ_ORNEK), seyirci.yeniVar) {
            egitimEngeli(t, false, kendiEgitimi() || takip.durum != Durum.BOSTA && ileriIstek != null || agEgitiyor || onSuruyor || davraniyor || sirayla() && agirSuruyor, seyirci.ertelendi(t, serbestSuruyor)) }
        return UyeDurumu("seyir", hal, engel, son = d?.get(0) ?: 0L, sonuc = neden?.name ?: "", odak = d?.let { AgModeli.Sayi(it[3].toInt(), it[4].toInt()) }, dagilma = d?.let { AgModeli.Sayi(it[5].toInt(), it[6].toInt()) },
            model = kisisel, soz = (seyirci.model?.sonuc?.guc ?: 0f) > 0f && kurulSozu(Kurul.SEYIR))
    }

    private fun ogrenciDurumu(t: Long): UyeDurumu {
        val s = ogrenci.sonuc; val q = ogrenci.konusan?.belge ?: s?.bas; val son = ogrenci.sonDeneme.let { if (it > 0) it else s?.z ?: 0L }
        val (hal, engel) = egitimHali(ogrenci.hazir, ogrenci.egitiyor, ogrenci.bekliyor(t, serbestSuruyor), q == null || q.neden == OgrenciModeli.Neden.AZ_ORNEK, ogrenci.yeniVar) {
            egitimEngeli(t, !serbestSuruyor, takip.durum != Durum.BOSTA && motor.ileri != null || serbestSuruyor && kendiEgitimi() || agEgitiyor || onSuruyor || seyirci.egitiyor || davraniyor || sirayla() && agirSuruyor, ogrenci.ertelendi(t)) }
        // Kabul edilmeyen adayın nedeni saklanmaz: eldeki modelin sonucu onunmuş gibi verilmez.
        return UyeDurumu("ogrenci", hal, engel, son = son, sonuc = if (q != null && s?.z == son) q.neden.name else "", odak = q?.odak, dagilma = q?.dagilma, model = s != null, soz = ogrenci.konusan != null && kurulSozu(Kurul.OGRENCI))
    }

    /** Sıradaki eğitim önerileri ([EgitimOnerisi]), en çok üç satır. hazir: kayıtlar okundu; yanlışsa liste boştur ve birazdan yeniden sorulur. Serbest eğitim sürerken boştur. */
    @Synchronized
    fun egitimOnerileri(): String {
        val t = simdi(); val o = egitimOzeti(t); val yok = serbestSuruyor || !ayar.dikkat; val hazir = yok || o != null && (!motor.ayar.egitim || ogrenci.hazir)
        val l = if (yok || !hazir || o == null) emptyList() else {
            val b = isler.birincil; val metinler = isler.hafizaMetinleri(); val simdiki = if (takip.durum == Durum.BOSTA) null else isler.secili.id to motor.konumNo
            // Optimize edilmiş konum birincil konumun eğitimini kullanır, kendi eğitimi olmaz: ölçümü birincil açıya sayılır.
            fun optimize(isi: Int, y: Yer) = b != 0 && y.id != b && y.olcu != null && (isi to b) in metinler
            fun olcum(isi: Int, yer: Int) = if (isi to yer == simdiki) t else o.olcum[isi to yer] ?: 0L
            val acilar = isler.liste.flatMap { i -> isler.yerler.filter { !optimize(i.id, it) }.map { y ->
                val d = o.acilar[i.id to y.id]; val olculen = maxOf(olcum(i.id, y.id), if (y.id == b) isler.yerler.filter { optimize(i.id, it) }.maxOfOrNull { olcum(i.id, it.id) } ?: 0L else 0L)
                val egitilen = maxOf(d?.egitim ?: 0L, isler.ileriOzet(i.id, y.id)?.get(0) ?: 0L, isler.egitimSonuclari(i.id, y.id).maxOfOrNull { it.tarih } ?: 0L)
                EgitimOnerisi.Aci(i.id, y.id, "${i.ad}, ${y.ad}", maxOf(olculen, egitilen), d?.oturum ?: 0, d?.model?.sonuc, isler.ileriEksik(i.id, y.id).isNotEmpty()) } }
            EgitimOnerisi.hesapla(acilar, if (motor.ayar.egitim) EgitimOnerisi.Yanitlar(ogrenci.yanitSayisi(false), ogrenci.yanitSayisi(true)) else null, motor.ag?.oturumlu == true, t) }
        return JSONObject().put("hazir", hazir).put("liste", JSONArray(l.map { JSONObject().put("tur", it.tur.name.lowercase(java.util.Locale.ROOT)).put("metin", it.metin).put("is", it.isi).put("yer", it.yer).put("var", it.sayi).put("gerek", it.gerek) })).toString()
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
        ileriKapat()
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
    private fun anSorulabilir() = ayar.sor != 0 && ayar.ekranUyari && !serbestSuruyor && motor.ileri == null
    /** Derin çalışma dışında ekran kapalı ayrılan an için: özel bir durum ya da mola yok. */
    private fun ekransizOlur() = anSorulabilir() && !derin.surer && !ileriSuruyor && !motor.ogretim && !motor.fotoModu && molaBitis == 0L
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
        depo.yanitYaz(q.z, q.f, Etiket.hedef(etiket), if (etiket == Etiket.KISMEN) 0.5f else 1f, q.isi, q.yer, q.z, EtiketDefteri.SONRADAN); modeliKur()
        q.b.yargi?.let { v -> karne.ekle(Karne.Not(q.z, true, etiket, v[0], v[1], v[2], v[3], v[4])); karneIsle(); val m = karne.yaz(); yazan.execute { agDepo.karneYaz(m) }; kurulEkle(q.z, true, etiket, v, q.ortam, q.isi) }
        if (!motor.ayar.egitim) return
        etiketleyici.gunlukYanit(q.z, etiket, true, q.isi, q.yer); if (q.yer == 0) return
        etiketleyici.ucYanit(q.z, etiket, q.isi, q.yer)
        q.kayit?.let { ogrenci.yanit(q.z - 59_000, q.z, etiket, q.b.yargi?.get(3) ?: Float.NaN, q.isi, q.yer, it) }
        bellek?.let { it.ekle(q.z, q.isi, q.yer, etiket, false, q.satirlar); bellekSakla(t) }
        if (etiket == Etiket.KISMEN) return
        val a = Akis(); for ((i, v) in q.satirlar.withIndex()) a.ekle(v, i == 0)
        a.araliklar.add(Akis.Aralik(0, a.n, etiket == Etiket.DAGILMA, if (etiket == Etiket.DAGILMA) Ad.DAGILMA else Ad.ADSIZ, true))
        davranisYanit(q.isi to q.yer, a)
    }

    /** Ekrandaki izinsiz uygulamalardan engellenecek ilki. */
    @Synchronized fun derinEngel(izinsiz: List<String>, bosluk: Boolean): String? = derin.engellenecek(izinsiz, simdi(), bosluk) { false }
    @Synchronized fun derinArala(paket: String) { derin.arala(paket, simdi()) }
    @Synchronized fun derinYineAc(paket: String) { derin.yineAc(paket, simdi()) }

    @Synchronized
    fun durdur() {
        ogretimIstegi = false; ileriIstek = null; ileriKapat(); sessiz.durdur(); fotoKapat()
        if (derin.surer) derinBitir()
        if (takip.durum == Durum.BOSTA) return
        anlar.birak(); ogretimBitir(false)
        if (motor.alanlar.isNotEmpty()) alanlariSakla()
        takip.durdur(simdi())
        // Az önceki yanıtın davranışı kayda geçmeden ölçüm kapanmasın.
        if (motor.evre == Evre.OLCUYOR && motor.yer != 0 && hafizaIsi == isler.secili.id) motor.yanitAkisiAl()?.let { davranisYanit(hafizaIsi to motor.yer, it) }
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
        for ((kalan, silinen) in birlesen) { anlar.soru?.let { if (it.ortam == silinen) it.ortam = kalan } }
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
        val soru = bekleyen?.takeIf { u?.tur == Tur.SORU && y < 2 && motor.ayar.egitim && motor.yer != 0 && ayar.ekranUyari && !derin.surer }
        if (u == null && y != 2) bekleyen = Bekleyen(t, false, motor.yargi())
        if (y == 2 || u?.tur == Tur.YER || u?.tur == Tur.MOLA) bekleyen = null
        // Öteki kayıtların anahtarı. Bellek daha okunmadıysa onlar yanıtı sonra, başka bir anla yazar.
        val anahtar = if (bellek == null) 0L else bekleyen?.z ?: t
        val tur = when (u?.tur) { null -> EtiketDefteri.KENDI; Tur.SORU -> EtiketDefteri.SORU; Tur.DIKKAT -> EtiketDefteri.UYARI; else -> EtiketDefteri.BILINMIYOR }
        if (anahtar != 0L && motor.ayar.egitim && motor.yer != 0 && (u?.tur == Tur.SORU && y != 2 || u?.tur == Tur.DIKKAT && y < 2)) etiketleyici.ucYanit(anahtar, if (y == 0) Etiket.ODAK else if (y == 1) Etiket.DAGILMA else Etiket.KISMEN, isi, motor.yer)
        if (u?.tur == Tur.SORU && y < 2 && bekleyen?.rastgele == true) etiketleyici.rastgele(if (y == 1) Etiket.DAGILMA else Etiket.ODAK)
        if (y == 3) {
            if (u?.tur == Tur.SORU) { if (u.f != null) depo.yanitYaz(t, u.f, 0.5f, 0.5f, isi, motor.yer, anahtar, tur); motor.kismen(); agBak(t); bekleyen = null; modeliKur(); sorSn = 0 }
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
            if (y < 2 && u.f != null) depo.yanitYaz(t, u.f, y.toFloat(), 1f, isi, motor.yer, anahtar, tur)
        } else if (y < 2 && sonlar.isNotEmpty()) {
            depo.yanitYaz(t, tipik(sonlar.takeLast(60)), y.toFloat(), KENDI_AGIRLIK, isi, motor.yer, anahtar, tur)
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

    private var dalginAni = 0L
    /**
     * Uygulama açılmadan "dalgındım" (bildirim). Açık dikkat uyarısının ya da sorusunun yanıtı olur, yoksa kendiliğinden söylenmiş sayılır. Başka
     * pencerede 1 başka anlama gelir, ona dokunulmaz. Art arda dokunuş tek yanıttır. Dönüş: yazıldı mı.
     */
    @Synchronized fun dalgindim(): Boolean {
        val t = simdi(); val u = uyari?.tur
        if (durum != Durum.MASADA || motor.evre != Evre.OLCUYOR || derin.surer || motor.ileri != null || motor.ogretim || motor.fotoModu || u != null && u != Tur.DIKKAT && u != Tur.SORU || t - dalginAni in 0 until 20_000L) return false
        dalginAni = t; yanitla(1); return true
    }

    /** Süresi sorulan yanıt: saati, işi, açısı. */
    private var suresi: Triple<Long, Int, Int>? = null
    /** Yanıtın kapsadığı süre. Söylenen süre kabadır, başından beşte biri alınmaz. Yeni bir yanıt sayılmaz: yalnız etiketin boyu uzar. */
    private fun sureYaz(y: Int) { val q = suresi ?: return; suresi = null; seyirci.sureYaz(q.first, when (y) { 0 -> 60_000L; 1 -> 300_000L; 3 -> 900_000L; else -> 0L }); val dk = when (y) { 1 -> 5; 3 -> 15; else -> return }
        val sure = dk * 48_000L; etiketleyici.gunlukUzat(q.first, sure); ogrenci.uzat(q.first, sure, q.second, q.third); derinUzat(q.first, sure, q.second, q.third) }
    /** Derin ağın belleğinde o sürenin etiketsiz anları da yanıta eklenir. Önceki yanıtı, aralığı, derin çalışma sınırını ve hece arşivindeki kopukluğu aşmaz. Uygulama o sırada kapanırsa yalnız ek yiter. */
    private fun derinUzat(z: Long, sure: Long, isi: Int, yer: Int) { if (bellek == null || !motor.ayar.egitim || yer == 0) return
        val sinir = maxOf(z - sure, (yanitIzleri(z - sure, z - 1).maxOfOrNull { it.z } ?: 0L) + 1, (depo.araliklar().filter { it.bas < z }.maxOfOrNull { it.son } ?: 0L) + 1, depo.derinler(z - sure).flatMap { listOf(it.b, it.s) }.filter { it <= z }.maxOrNull() ?: 0L)
        // Son heceler önce diske yazılır. Arşiv kilit dışında okunur.
        seyirci.yaz(simdi(), true); val n = agNo
        yazan.execute { try { val h = agDepo.arsiv(z - sure - 60_000, z); var i = h.lastIndex; if (i < 0 || z - h[i].z > 30_000) return@execute
            while (i > 0 && GecisAlistirma.ardisik(h[i - 1], h[i])) i--
            synchronized(this) { if (n == agNo && (bellek?.uzat(z, maxOf(sinir, h[i].z), isi, yer) ?: 0) > 0) bellekSakla(simdi()) } } catch (e: Exception) { Log.e("Cinar", "yanıtın süresi derin ağa işlenemedi", e) } } }

    // ---- İş türleri ve bakış alanları ----

    @Synchronized
    fun isSec(id: Int) {
        val suruyor = takip.durum != Durum.BOSTA
        if (id != isler.secili.id) { ileriIstek = null; ileriKapat() }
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
        isler.alanSil(id); for (y in isler.yerler) etiketleyici.ileriDegisti(isler.secili.id, y.id)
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
        ogrenci.ornekBirak()
        dinleyici?.degisti()
        return ""
    }

    /** Örnek göstermek için gerekenler. null: tamam. */
    private fun sartlar(): String? = when {
        !ayar.dikkat -> "Göz takibi kapalı"
        derin.surer -> "Önce derin çalışmayı bitir"
        takip.durum != Durum.MASADA || molaBitis > 0 -> "Önce ölçümü başlat"
        motor.ileri != null || ileriIstek != null -> "Önce ileri eğitimi bitir"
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
    private fun agFotoBak() { etiketleyici.fotoKalan(isler.secili.id, motor.yer, motor.hafiza.fotolar.hepsi().filter { !it.ayri }.map { it.an / GUN }.toSet())
        val l = motor.ag?.fotolar?.get(isler.secili.id to motor.yer) ?: return; val duran = motor.hafiza.fotolar.hepsi().filter { !it.ayri }.map { it.an to it.dagilma }.toHashSet()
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

    /** sakla false: ölçüm duruyor, dağılma örneğinin yarım kaydı bırakılır. */
    @Synchronized
    fun ogretimBitir(sakla: Boolean = true) {
        ogretimIstegi = false
        if (motor.ileri != null) { ileriKapat(); return }
        if (!motor.ogretim) return
        val kotu = motor.ogretimKotu
        motor.ogretimBitir(); alanlariSakla(); modeliKur()
        val ornek = kotu && ornekSakla(motor.ornekAl().takeIf { sakla })
        soyle(if (kotu) (if (ornek || motor.ogretimYeni + motor.ogretimTekrar > 0) "Dağılma örneği kaydedildi" else "Örnek çok kısa kaldı") else "Eğitim: ${Metin.sure(motor.ogretimMs)}, ${motor.ogretimYeni} yeni örnek", 60)
        dinleyici?.degisti()
    }

    /** Dağılma örneği kaydedilir ve eğitimler istenir; vaktini ve ısıyı her biri kendi denetler. Gösteridir, hiçbir sınava girmez. Dönüş: saklandı mı. */
    private fun ornekSakla(o: DikkatMotoru.DagilmaOrnegi?): Boolean {
        val isi = isler.secili.id; val yer = motor.yer
        if (o == null || motor.evre != Evre.OLCUYOR || yer == 0 || hafizaIsi != isi) { ogrenci.ornekBirak(); return false }
        // Akışın oturumu ile öğrencinin kaydı aynı anı taşır: örnek sonradan tek başına silinebilsin.
        davranisYanit(isi to yer, o.akis, ogrenci.ornekBitir(o.son, isi, yer) ?: o.son)
        ogrenen.execute { synchronized(this) { val t = simdi(); val bugun = Analiz.gunBasi(t)
            // Her örnek baştan eğitim istemez: günde bir kez, sonrakiler sıradaki eğitime birlikte girer.
            if ((akislar.veriVar(isi, yer) || !bellek?.yanitlar.isNullOrEmpty()) && ayar.oku(AG_HEMEN) == null && agGunlugu().none { it.haftalik && it.z >= bugun }) agIste(false); seyirci.ornekIste(t) } }
        return true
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
    private class IleriSonuc(val isi: Int, val yer: Int, val hafiza: com.tarikbulbul.cinar.cekirdek.Hafiza, val eklenen: List<com.tarikbulbul.cinar.cekirdek.Blok>, val once: LongArray?, /** Bu eğitimden önceki kaydın boyu ve satır sayısı. */ val eski: Pair<Long, Int>, val sure: Int, val grup: Int, val kabul: Int, /** Kayıttaki yeri, yazılamadıysa null. */ val oturum: EgitimOturumu?, var kareTamam: Boolean = false, var hazir: Boolean = false)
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
        // Özet yeni eğitimin olacak: öncekinin sonucu geçmişteki kendi satırına geçer.
        akislar.oturumlar('a', isi, yer).lastOrNull()?.let { o -> if (motor.hafiza.egitimSonucu(o) == null) EgitimGecmisi.ozetten(once, o)?.let(motor.hafiza::egitimSonucuKoy) }
        // Örnekler, akış ve sonuç aynı anı taşır: eğitim sonradan tek başına silinebilsin.
        val t = simdi(); val l = motor.ileriTopla(t); val kabul = e.gruplar.count { e.kabul(it) }
        // Aynı açıda ikinci eğitim, ilkinin üstüne eklenir.
        val eski = akislar.egitimEkle(isi, yer, e.akis, t); val saatler = ogrenci.ileriBitir(e.akis); val oturum = akislar.oturumlar('a', isi, yer).lastOrNull()?.takeIf { it.an == t }
        if (oturum != null) motor.hafiza.egitimSonucuKoy(EgitimSonucu(oturum.iz, oturum.n, t, motor.ileriBasi, saatler?.first ?: 0L, saatler?.second ?: 0L))
        // Sonuç daha hesaplanmadan ölçüm durursa eğitim yine de yapılmış sayılır.
        motor.hafiza.ileriOzet = longArrayOf(t, e.sureMs / 60_000, e.gruplar.size.toLong(), kabul.toLong(), -1, -1)
        ileriSonuc = IleriSonuc(isi, yer, motor.hafiza, l, once, eski, (e.sureMs / 60_000).toInt(), e.gruplar.size, kabul, oturum); ayiklanacak = Triple(isi, yer, eski.second)
        ileriTemizle(); ileriYarimSil(); etiketleyici.ileriDegisti(isi, yer)
        // Kullanıcı bekliyor: yeni kaydı görmeyen geniş model beklenmez, dar model hemen yerine geçer.
        genisYaz(isi to yer, null); davranisYeri = isi to yer; davranisEski = true; agIste(false); seyirci.agirIste(simdi())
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
        val t = simdi(); val calisma = v?.calisma ?: m?.calisma ?: -1; val dagilma = v?.bilinen ?: m?.dagilma ?: -1
        motor.hafiza.ileriOzet = longArrayOf(t, s.sure.toLong(), s.grup.toLong(), s.kabul.toLong(), calisma.toLong(), dagilma.toLong())
        s.oturum?.let(motor.hafiza::egitimSonucu)?.let { motor.hafiza.egitimSonucuKoy(it.sinavli(t, calisma, dagilma, v?.oturum ?: if (m != null) EgitimSonucu.KARE else EgitimSonucu.BILINMIYOR)) }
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
        akislar.egitimGeri(s.isi, s.yer, s.eski.first); ogrenci.ileriGeri(); etiketleyici.ileriDegisti(s.isi, s.yer); modellerUnutsun(s.isi, s.yer); davranisBirak(s.isi, s.yer)
        val kalan = akislar.oturumlar('a', s.isi, s.yer)
        if (motor.hafiza === s.hafiza) { s.oturum?.let { motor.hafiza.egitimCikar(it, kalan) }; motor.ileriGeriAl(s.eklenen, s.once); haritalariSakla(); kareEgit() }
        // Sonuç ekrandayken açı değişti: örnekler kayıtlı eğitimden çıkar.
        else s.oturum?.let { o -> hafizaDegistir(s.isi, s.yer) { it.egitimCikar(o, kalan); it.ileriOzet = s.once } }
    }

    /**
     * Bir eğitim kaydı gidiyor: derin ağ ve Seyir onu çoktan öğrenmiş olabilir, kalan kayıtlarla baştan eğitilir. geri: derin ağın eski hâliyle
     * karşılaştırılmaz, yenisi çıkmasa da eskisi kullanılmaz.
     */
    private fun modellerUnutsun(isi: Int, yer: Int, geri: Boolean = true) { genisYaz(isi to yer, null); agIste(geri); seyirci.unut(simdi()) }
    /** Ölçümdeki açının hareket modeli bırakılır, kaydı kaldıysa yeniden kurulur. Kayıt dosyası değiştikten sonra çağrılır. */
    private fun davranisBirak(isi: Int, yer: Int) { if (davranisYeri == isi to yer) { motor.davranis = null; davranisEski = akislar.veriVar(isi, yer) } }
    /** Kayıtlı eğitimden ve açıksa ölçümdeki eşinden örnek çıkarır, kare modeli onlarsız yeniden kurulur. */
    private fun hafizaDegistir(isi: Int, yer: Int, f: (Hafiza) -> Unit) {
        isler.hafizaDegistir(isi, yer, f)
        if (hafizaIsi != isi || motor.yer != yer) return
        f(motor.hafiza); motor.hafizaDuzeldi(); if (takip.durum != Durum.BOSTA) { haritalariSakla(); kareEgit() }
    }

    val ileriSuruyor: Boolean @Synchronized get() = motor.ileri != null || ileriIstek != null

    /** Bu işin seçili açıdaki ileri eğitimini siler. */
    @Synchronized
    fun ileriSil(isi: Int, yer: Int): String {
        if (motor.ileri != null || ileriIstek != null) return "Önce süren eğitimi bitir"
        if (davraniyor) return "Hareket modeli eğitiliyor, birazdan yeniden dene"
        if (ileriSonuc?.let { it.isi == isi && it.yer == yer } == true) ileriSonuc = null
        val vardi = akislar.varMi(isi, yer); akislar.ileriSil(isi, yer); ogrenci.ileriSil(isi, yer); etiketleyici.ileriDegisti(isi, yer)
        // Derin ağ silinen kaydı bilmeyi sürdürmesin, onsuz baştan eğitilsin.
        if (vardi) modellerUnutsun(isi, yer, false) else genisYaz(isi to yer, null)
        davranisBirak(isi, yer); hafizaDegistir(isi, yer) { it.ileriSil() }
        return ""
    }

    // ---- Eğitim geçmişi ----

    /** Her ileri ve serbest eğitim bir satır, en yeni üstte, anı bilinmeyenler sonda. Dosyaların yalnız başlıkları okunur, kilit dışında. */
    fun egitimGecmisi(): String {
        class Aci(val isi: Int, val isAdi: String, val yer: Int, val yerAdi: String, val ozet: LongArray?, val sonuclar: List<EgitimSonucu>)
        class Satir(val an: Long, val sira: Int, val j: JSONObject)
        val (acilar, hesap) = synchronized(this) { isler.liste.flatMap { i -> isler.yerler.map { y -> Aci(i.id, i.ad, y.id, y.ad, isler.ileriOzet(i.id, y.id), isler.egitimSonuclari(i.id, y.id)) } } to ileriSonuc?.takeIf { !it.hazir }?.oturum?.kimlik }
        fun yaz(a: Aci, tur: Char, kimlik: String, an: Long, sure: Long, dagilma: Int, s: EgitimSonucu?, kesin: Boolean) = JSONObject().put("is", a.isi).put("isAdi", a.isAdi).put("yer", a.yer).put("yerAdi", a.yerAdi).put("tur", tur.toString()).put("kimlik", kimlik)
            .put("an", if (an > 0) an else JSONObject.NULL).put("sure", if (sure > 0) sure else JSONObject.NULL).put("dagilma", if (dagilma >= 0) dagilma else JSONObject.NULL)
            .put("sinav", if (s == null || s.calisma < 0 && s.dagilma < 0) JSONObject.NULL else JSONObject().put("calisma", if (s.calisma >= 0) s.calisma else JSONObject.NULL).put("dagilma", if (s.dagilma >= 0) s.dagilma else JSONObject.NULL)
                .put("tur", when (s.sinav) { EgitimSonucu.AYNI -> "ayni"; EgitimSonucu.KARE -> "kare"; EgitimSonucu.BILINMIYOR -> JSONObject.NULL; else -> "ayri" }).put("oturum", if (s.sinav > 0) s.sinav else JSONObject.NULL))
            .put("hesap", kimlik == hesap).put("kesin", kesin)
        val l = ArrayList<Satir>()
        for (a in acilar) {
            val ileri = akislar.oturumlar('a', a.isi, a.yer); val serbest = akislar.oturumlar('s', a.isi, a.yer)
            for (o in ileri) { val s = a.sonuclar.lastOrNull { it.iz == o.iz && it.n == o.n } ?: if (o === ileri.last()) EgitimGecmisi.ozetten(a.ozet, o) else null; val an = if (o.an > 0) o.an else s?.tarih ?: 0L
                l.add(Satir(an, o.sira, yaz(a, 'a', o.kimlik, an, o.n / 5L, o.dagilma / 5, s, EgitimGecmisi.kesin(o, ileri - o)))) }
            for (o in serbest) l.add(Satir(o.an, o.sira, yaz(a, 's', o.kimlik, o.an, o.n / 5L, o.dagilma / 5, null, serbest.size == 1 && !o.gosteri)))
            // Akışı olmayan eğitimden yalnız özet ve kareler kalmıştır, tek satırdır.
            if (!akislar.varMi(a.isi, a.yer)) a.ozet?.let { z -> l.add(Satir(z[0], 0, yaz(a, 'a', OZET + z[0], z[0], z[1] * 60, -1, EgitimSonucu(0, 0, z[0], 0, 0, 0, z[4].toInt(), z[5].toInt()), true))) }
        }
        return JSONArray().also { j -> l.sortedWith(compareByDescending<Satir> { it.an }.thenByDescending { it.sira }).forEach { j.put(it.j) } }.toString()
    }

    /**
     * Geçmişteki tek bir eğitimi siler, öteki eğitimler, fotoğraf etiketleri ve yanıtlar durur. tur: a ileri, s serbest. Boş metin: silindi.
     * Dosya kilit dışında, yanda hazırlanır; yerine konması kısadır. Ana iş parçacığında çağrılmaz.
     */
    fun egitimSatiriSil(isi: Int, yer: Int, tur: String, kimlik: String): String {
        val t = tur.singleOrNull()?.takeIf { it == 'a' || it == 's' } ?: return LISTE_DEGISTI
        val (yerler, karisik) = synchronized(this) {
            if (aktariliyor) return "Yükleniyor"
            if (motor.ileri != null || ileriIstek != null) return "Önce süren eğitimi bitir"
            if (ileriSonuc?.let { it.isi == isi && it.yer == yer && !it.hazir } == true) return "Eğitim hesaplanıyor, birazdan yeniden dene"
            if (davraniyor) return "Hareket modeli eğitiliyor, birazdan yeniden dene"
            // Dosyalar daha okunmadıysa silinen, okuma bitince geri gelirdi.
            if (!seyirci.hazir || !ogrenci.hazir) return "Kayıtlar okunuyor, birazdan yeniden dene"
            if (kimlik.startsWith(OZET)) {
                if (t != 'a' || akislar.varMi(isi, yer) || isler.ileriOzet(isi, yer)?.get(0)?.let { OZET + it } != kimlik) return LISTE_DEGISTI
                if (ileriSonuc?.let { it.isi == isi && it.yer == yer } == true) ileriSonuc = null
                // Bu açıda başka ileri eğitim yok: öğrencide kalan örnekler de bunundur.
                ogrenci.ileriSil(isi, yer); hafizaDegistir(isi, yer) { it.ileriSil() }; dinleyici?.degisti(); return ""
            }
            // Silme bitene dek kayıtları okuyacak hiçbir eğitim başlamaz.
            davraniyor = true
            isler.yerler.map { it.id }.filter { it != yer } to isler.liste.filter { i -> isler.ileriTemel(i.id).any { it.id == isi } }.map { it.id to yer }
        }
        try {
            // Bu kaydı öğrenmiş olabilecek öteki hareket modelleri (davranisKayitlari).
            val bagli = if (t == 's') yerler.filter { akislar.serbestVar(isi, it) }.map { isi to it } else yerler.filter { q -> akislar.oturumlar('a', isi, q).sumOf { it.n } in 1 until TAM_KAYIT }.map { isi to it } + karisik
            val h = akislar.silHazirla(t, isi, yer, kimlik) ?: return LISTE_DEGISTI
            synchronized(this) {
                if (aktariliyor) return "Yükleniyor"
                if (!akislar.silGecerli(h)) return LISTE_DEGISTI
                // Dosya en son değişir: arada uygulama kapanırsa satır listede durur, silme yinelenebilir.
                modellerUnutsun(isi, yer)
                if (t == 'a') {
                    if (ileriSonuc?.let { it.isi == isi && it.yer == yer } == true) ileriSonuc = null
                    val o = h.oturum; var kayit: EgitimSonucu? = null
                    ayiklanacak?.let { (i, y, ilk) -> if (i == isi && y == yer && ilk >= o.b) ayiklanacak = if (ilk == o.b) null else Triple(i, y, ilk - o.n) }
                    hafizaDegistir(isi, yer) { z -> if (kayit == null) kayit = z.egitimSonucu(o); z.egitimCikar(o, h.kalan) }
                    val s = kayit
                    if (s != null && s.z1 > 0) ogrenci.ileriSil(isi, yer, s.z0, s.z1, true) else if (EgitimGecmisi.kesin(o, h.kalan)) ogrenci.ileriSil(isi, yer, o.an - o.sure + 1, o.an, false)
                } else { if (h.oturum.gosteri) ogrenci.ornekSil(isi, yer, h.oturum.an); if (h.kalan.isEmpty()) ogrenci.serbestBitti(isi, yer) }
                if (!akislar.silKoy(h)) return "Silinemedi, yeniden dene"
                if (t == 'a') etiketleyici.ileriDegisti(isi, yer)
                davranisBirak(isi, yer); for ((i, y) in bagli) { akislar.modelSil(i, y); genisYaz(i to y, null); davranisBirak(i, y) }
                davranisBakis = 0L; dinleyici?.degisti()
            }
            return ""
        } catch (e: Exception) { Log.e("Cinar", "eğitim silinemedi", e); return "Silinemedi, yeniden dene" }
        finally { akislar.silBirak(); synchronized(this) { davraniyor = false } }
    }

    // ---- Yanıtlar ----

    /** Son düzeltme. Art arda gelenler beklenir, hepsi için bir kez eğitilir. */
    private var duzeltmeAni = 0L
    private fun duzeltiliyor(t: Long) = duzeltmeAni != 0L && t - duzeltmeAni in 0 until DUZELTME_ARASI
    /** Dosyalar okundu, önceki açılışta yarıda kalan düzeltmeler tamamlandı. */
    private var duzeltmeHazir = false

    /** Yanıtların [bas, son] arasındaki izleri. Kilit altında, kayıtlar okunmuşken çağrılır. */
    private fun yanitIzleri(bas: Long = 0L, son: Long = Long.MAX_VALUE): List<EtiketDefteri.Iz> { val a = bas..son; val l = ArrayList<EtiketDefteri.Iz>()
        for (q in bellek!!.anilar.filter { it.etiket != Etiket.YOK && it.olay == it.z && it.z in a }.distinctBy { it.z to it.etiket }) l.add(EtiketDefteri.Iz(q.z, q.etiket, !q.secili, q.isi, q.yer, true))
        // Geçmişte etiketlenen aralığın numarası yanıt değildir, kendi satırı vardır.
        val asillar = bellek!!.anilar.filter { it.asil }.mapTo(HashSet()) { it.z }; val aralik = bellek!!.anilar.mapNotNullTo(HashSet()) { q -> q.olay.takeIf { q.etiket != Etiket.YOK && it != q.z && it !in asillar } }; depo.araliklar().mapTo(aralik) { it.no }
        for (q in seyirci.yanitlar()) if (q.z in a && q.z !in aralik) l.add(EtiketDefteri.Iz(q.z, q.etiket, q.kaynak == Dizi.YANIT, q.isi, q.yer))
        for (q in karne.notlar) if (q.z in a) l.add(EtiketDefteri.Iz(q.z, q.etiket, q.rastgele))
        for (q in kurul.notlar) if (q.z in a && q.oturum == 0L) l.add(EtiketDefteri.Iz(q.z, q.etiket, q.rastgele))
        return l }
    private fun yanitSatirlari(izler: List<EtiketDefteri.Iz>, acilar: List<Int>, bas: Long = 0L, son: Long = Long.MAX_VALUE) =
        EtiketDefteri.satirlar(depo.yanitKayitlari(bas, son), izler, depo.yanitliUyarilar()) { i, y -> if (y == 0) acilar.any { akislar.yanitVar(i, it) } else akislar.yanitVar(i, y) }
    /** Boş: düzeltme yapılabilir. */
    private fun duzeltmeEngeli(): String? = if (aktariliyor) "Yükleniyor" else if (!duzeltmeHazir || bellek == null || !seyirci.hazir || !ogrenci.hazir) OKUNUYOR else null

    /** Verilen yanıtlar, en yeni üstte. Kayıtlardan çıkarılır, kilit dışında dizilir. */
    fun yanitListesi(sayfa: Int): String {
        val j = JSONObject().put("hata", "").put("sayfa", 0).put("sayfaSayisi", 0).put("toplam", 0).put("satirlar", JSONArray())
        val (izler, acilar, adlar) = synchronized(this) { duzeltmeEngeli()?.let { return j.put("hata", it).toString() }; Triple(yanitIzleri(), isler.yerler.map { it.id }, isler.liste.associate { it.id to it.ad } to isler.yerler.associate { it.id to it.ad }) }
        fun satir(kimlik: String, an: Long, isi: Int, yer: Int, etiket: Int) = JSONObject().put("kimlik", kimlik).put("an", an).put("is", isi).put("isAdi", adlar.first[isi] ?: "Diğer").put("yer", yer).put("yerAdi", adlar.second[yer] ?: "").put("etiket", etiket)
        val l = (yanitSatirlari(izler, acilar).map { it.z to it } + depo.araliklar().map { it.son to it }).sortedByDescending { it.first }; val n = (l.size + YANIT_SAYFA - 1) / YANIT_SAYFA; val s = sayfa.coerceIn(0, maxOf(0, n - 1)); val a = JSONArray()
        for ((_, q) in l.drop(s * YANIT_SAYFA).take(YANIT_SAYFA)) if (q is EtiketAraligi) a.put(satir(q.kimlik, q.son, q.isi, q.yer, q.etiket).put("tur", "aralik").put("rastgele", false).put("neden", JSONObject.NULL).put("bas", q.bas).put("son", q.son).put("adet", q.an).put("hece", q.hece).put("saniye", (q.o1 - q.o0) / 1000))
            else if (q is EtiketDefteri.Satir) a.put(satir(q.kimlik, q.z, q.isi, q.yer, q.etiket)
            .put("tur", when (q.tur) { EtiketDefteri.SORU -> "soru"; EtiketDefteri.UYARI -> "uyari"; EtiketDefteri.KENDI -> "kendi"; EtiketDefteri.SONRADAN -> "sonradan"; else -> "bilinmiyor" })
            .put("rastgele", q.rastgele).put("neden", q.neden ?: JSONObject.NULL).put("bas", JSONObject.NULL).put("son", JSONObject.NULL).put("adet", JSONObject.NULL).put("hece", JSONObject.NULL).put("saniye", JSONObject.NULL))
        return j.put("sayfa", s).put("sayfaSayisi", n).put("toplam", l.size).put("satirlar", a).toString()
    }

    /** etiket: [Etiket] numarası. Boş metin: düzeltildi. Ana iş parçacığında çağrılmaz. */
    fun yanitDuzelt(kimlik: String, etiket: Int): String = if (etiket in Etiket.ODAK..Etiket.DAGILMA) yanitDegistir(kimlik, etiket) else "Geçersiz yanıt"
    /** Yanıt bütün kayıtlardan çıkar. */
    fun yanitSil(kimlik: String): String = yanitDegistir(kimlik, Etiket.YOK)

    /**
     * Önce her kayıttaki yeri bulunup denetlenir, sonra iş veritabanına yazılır: o andan sonra düzeltme kesindir, uygulama kapansa da açılışta tamamlanır.
     * Yazılamazsa ya da bir kaydın yeri kesin değilse hiçbir şey değişmez.
     */
    private fun yanitDegistir(kimlik: String, yeni: Int): String {
        if (kimlik.startsWith("a.")) return aralikDegistir(kimlik, yeni)
        val (izler, acilar) = synchronized(this) { duzeltmeEngeli()?.let { return it }; yanitIzleri() to isler.yerler.map { it.id } }
        val s = yanitSatirlari(izler, acilar).firstOrNull { it.kimlik == kimlik } ?: return LISTE_DEGISTI
        if (s.neden != null) return s.neden; if (s.etiket == yeni) return ""
        val anlar = synchronized(this) { if (motor.yanitBekler(s.z)) return yazilmadi(); bellek?.anilar?.filter { it.olay == s.z && it.etiket == s.etiket && it.asil } ?: return OKUNUYOR }.map { it.v }
        // Hareket kaydı yanıtın anını bilmez, yeri sayılarından bulunur.
        val hareket = s.etiket != Etiket.KISMEN && anlar.isNotEmpty() && akislar.yanitVar(s.isi, s.yer); val belirgin = anlar.filter(AkisDosyasi::belirgin)
        val yeri = try { if (!hareket) 0 else if (belirgin.isEmpty()) 2 else akislar.yanitSay(s.isi, s.yer, s.etiket == Etiket.DAGILMA, belirgin) } catch (e: Exception) { Log.e("Cinar", "yanıt kaydı okunamadı", e); 2 }
        if (yeri > 1) return "Hareket kaydındaki yeri kesin değil"
        synchronized(this) {
            duzeltmeEngeli()?.let { return it }; if (motor.yanitBekler(s.z)) return yazilmadi()
            val bas = s.z - 2 * EtiketDefteri.PAY; val son = s.z + 2 * EtiketDefteri.PAY
            if (yanitSatirlari(yanitIzleri(bas, son), isler.yerler.map { it.id }, bas, son).none { it.kimlik == kimlik && it.neden == null }) return LISTE_DEGISTI
            // İki düzeltme sırasız tamamlanırsa eskisi yenisini ezerdi.
            if (duzeltmesiVar(s.z)) return oncekiBitsin()
            val d = Duzeltme(s.z, s.etiket, yeni, s.isi, s.yer, s.kayit?.z ?: 0L, belirgin)
            val agirlik = if (yeni == Etiket.KISMEN) 0.5f else if (s.etiket != Etiket.KISMEN) s.kayit?.agirlik ?: 1f else if (s.tur == EtiketDefteri.KENDI) KENDI_AGIRLIK else 1f
            val no = depo.duzeltmeBasla(d.yaz(), s.kayit?.id, if (d.sil) null else Etiket.hedef(yeni), agirlik, s.z, when (yeni) { Etiket.ODAK -> 0; Etiket.DAGILMA -> 1; else -> -1 })
            if (no < 0) return "Yazılamadı, yeniden dene"
            duzeltmeUygula(no, d, s.rastgele || s.tur == EtiketDefteri.SONRADAN); modeliKur(); dinleyici?.degisti()
        }
        return ""
    }

    /** Önceki düzeltmenin bir dosyası yazılamamış olabilir: bir dakikadan uzun sürdüyse yinelenir. */
    private fun oncekiBitsin(): String { if (!duzeltmeSuruyor()) { duzeltmeHazir = false; duzeltmeleriBitir(agNo, 3) }; return ONCEKI }
    private fun duzeltmeSuruyor() = duzeltmeAni != 0L && simdi() - duzeltmeAni in 0 until 60_000L
    /** Açı kaydedilmeden yanıtın davranışı hangi kayda gireceğini bilmez. */
    private fun yazilmadi() = if (motor.yer == 0) "Ölçüm sürerken düzeltilemez, açı kayıtlı değil" else "Yanıt yazılıyor, birazdan yeniden dene"
    /** Bu yanıtın ya da aralığın bitmemiş düzeltmesi var mı. */
    private fun duzeltmesiVar(z: Long) = depo.duzeltmeler().any { (Duzeltme.oku(it.second)?.z ?: AralikIsi.oku(it.second)?.a?.no) == z }

    // ---- Geçmişte bir aralık ----

    /**
     * Kullanıcı geçmiş bir aralıkta ne yaptığını söyler; o aralıkta zaten kayıtlı sayılar etiketlenir, olmayan veri uydurulmaz. Karne'ye ve Kurul'a girmez: o anların yargısı
     * saklanmamıştır. Bütün aralık tek, seçilmiş bir olaydır. Yanıtların çevresine dokunulmaz. Birden çok iş ya da açı varsa en çok kaydı olan etiketlenir.
     */
    fun araligaEtiket(bas: Long, son: Long, etiket: Int): String {
        fun sonuc(hata: String, a: EtiketAraligi? = null) = JSONObject().put("hata", hata).put("kimlik", a?.kimlik ?: "").put("an", a?.an ?: 0).put("hece", a?.hece ?: 0).put("saniye", if (a == null) 0 else (a.o1 - a.o0) / 1000).toString()
        /** Aralığın çevresindeki yanıtlar, anı ve söylenen süresiyle. Kilit altında çağrılır. */
        fun yanitlar(): List<Pair<Long, Long>> { val b = bas - 3_600_000L; val s = son + 3_600_000L
            return yanitIzleri(b, s).map { it.z to 0L } + seyirci.yanitlar().filter { it.z in b..s }.map { it.z to it.sure } + depo.yanitKayitlari(b, s).filter { it.etiket != null }.map { if (it.soru > 0) it.soru to 0L else it.z to EtiketDefteri.PAY + 60_000L } }
        fun engel(t: Long) = if (etiket != Etiket.ODAK && etiket != Etiket.DAGILMA) "Geçersiz etiket" else if (son - bas !in EN_KISA_ARALIK..EN_UZUN_ARALIK) "Aralık 1 ile 30 dakika arasında olmalı" else if (son > t) "Aralık daha bitmedi" else if (bas < Analiz.gunBasi(Analiz.gunBasi(t) - 7 * GUN + GUN / 2)) "Yalnız son yedi gün etiketlenir"
            else duzeltmeEngeli() ?: if (!motor.ayar.egitim) "Kendini eğitme kapalı" else if (depo.araliklar().any { it.bas < son && it.son > bas }) "Bu aralık daha önce etiketlendi" else null
        val (bosluklar, bellekte, suren) = synchronized(this) { val t = simdi(); engel(t)?.let { return sonuc(it) }; seyirci.yaz(t, true)
            Triple(EtiketDefteri.bosluklar(bas, son, yanitlar()), bellek!!.anilar.filter { it.etiket == Etiket.YOK && it.z - ANI_BOYU >= bas && it.z <= son }.map { Triple(it.z, it.isi, it.yer) }, ogrenci.suren()) }
        if (bosluklar.isEmpty()) return sonuc("")
        // Az önce verilen heceler ve kayıtlar önce diske.
        yazan.submit {}.get(); val heceler = agDepo.arsiv(bas, son)
        val (isi, yer) = (heceler.map { it.isi to it.yer }.ifEmpty { bellekte.map { it.second to it.third } }.ifEmpty { listOfNotNull(suren?.let { it.isi to it.yer }) }).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return sonuc("")
        fun icinde(b: Long, s: Long) = bosluklar.any { b >= it.first && s <= it.last }
        val anlar = Bellek.seyrek(bellekte.filter { (z, i, y) -> i == isi && y == yer && icinde(z - ANI_BOYU, z) }.map { it.first }.sorted(), ARALIK_AN)
        // Seyir'in dizisi en uzun boşluğun sonunda biter, söylenen süre boşluğun başına uzanır.
        val uzun = bosluklar.maxByOrNull { it.last - it.first }!!; val h = heceler.filter { it.isi == isi && it.yer == yer && it.z in uzun }.takeIf { it.size >= ARALIK_HECE }.orEmpty()
        var o0 = 0L; var o1 = 0L
        if (yer != 0) for (k in agDepo.ogrenciKayitlari(bas, son, isi, yer) + listOfNotNull(suren?.takeIf { it.isi == isi && it.yer == yer })) for (q in bosluklar) { val b = k.satir(q.first - 1) + 1; val s = k.satir(q.last)
            if (b < k.n && s > b && k.kesit(b, s + 1).baslar(1).isNotEmpty() && k.zaman(s) - k.zaman(b) > o1 - o0) { o0 = k.zaman(b); o1 = k.zaman(s) } }
        if (anlar.isEmpty() && h.isEmpty() && o1 == 0L) return sonuc("")
        synchronized(this) {
            val t = simdi(); engel(t)?.let { return sonuc(it) }; val y = yanitlar(); if (EtiketDefteri.bosluklar(bas, son, y) != bosluklar) return sonuc("Kayıtlar değişti, yeniden dene")
            val alinan = bellek!!.anilar.count { it.etiket == Etiket.YOK && it.isi == isi && it.yer == yer && it.z in anlar }; if (alinan < anlar.size) return sonuc("Kayıtlar değişti, yeniden dene")
            // Numara bir yanıtınki de, bir etiketsiz anınki de olamaz.
            val dolu = y.map { it.first }.toSet() + anlar + depo.araliklar().map { it.no }; var no = h.lastOrNull()?.z ?: son; if (h.isEmpty()) while (no in dolu) no-- else if (no in dolu) return sonuc("Kayıtlar değişti, yeniden dene")
            val a = EtiketAraligi(no, bas, son, etiket, isi, yer, alinan, h.size, o0, o1)
            val e = h.lastOrNull()?.let { SeyirEtiketi(no, etiket, Dizi.SECILI, it.oturum, isi, yer, it.ortam, false, minOf(no - uzun.first, EN_UZUN_SURE)).yaz() } ?: ""
            val d = AralikIsi(a, Etiket.YOK, etiket, anlar, e); val n = depo.aralikBasla(d.yaz(), a, false); if (n < 0) return sonuc("Yazılamadı, yeniden dene")
            aralikUygula(n, d); dinleyici?.degisti(); return sonuc("", a)
        }
    }

    /** Aralığın sözü değişir ya da geri alınır: etiketsiz anlar yeniden etiketsiz olur. */
    @Synchronized private fun aralikDegistir(kimlik: String, yeni: Int): String {
        duzeltmeEngeli()?.let { return it }; if (yeni == Etiket.KISMEN) return "Aralık kısmen olamaz"
        val a = depo.araliklar().firstOrNull { it.kimlik == kimlik } ?: return LISTE_DEGISTI; if (a.etiket == yeni) return ""
        if (duzeltmesiVar(a.no)) return oncekiBitsin()
        val sil = yeni == Etiket.YOK; val d = AralikIsi(a, a.etiket, yeni); val n = depo.aralikBasla(d.yaz(), if (sil) a else a.etiketle(yeni), sil); if (n < 0) return "Yazılamadı, yeniden dene"
        aralikUygula(n, d); dinleyici?.degisti(); return ""
    }

    /** [duzeltmeUygula] gibi: kilit altında, yinelenebilir. */
    private fun aralikUygula(no: Long, d: AralikIsi) { val t = simdi(); val b = bellek ?: return; val n = agNo; val hata = agDepo.hata; val a = d.a; duzeltmeAni = t
        val derin = if (d.eski == Etiket.YOK) b.aralikla(a.no, a.isi, a.yer, d.anlar.toSet(), d.yeni) else if (d.yeni == Etiket.YOK) b.aralikBirak(a.no, d.eski) else b.duzelt(a.no, d.eski, d.yeni)
        if (derin > 0) { bellekSakla(t); agIste(d.yeni == Etiket.YOK) }
        if (d.eski != Etiket.YOK) seyirci.duzelt(a.no, d.eski, d.yeni, t) else if (d.seyir.isNotEmpty()) SeyirEtiketi.oku(d.seyir).forEach { seyirci.aralikEkle(it, t) }
        if (a.o1 > 0) ogrenci.aralik(a.o0, a.o1, a.isi, a.yer, d.eski, d.yeni)
        yazan.execute { if (n == agNo && hata == agDepo.hata) depo.duzeltmeBitti(no) }
    }

    /** Düzeltmeyi bütün kayıtlara uygular. Kilit altında çağrılır; dosyalar kendi iş parçacıklarında yazılır, hepsi tutunca iş silinir. Yinelenirse bir şey değişmez. */
    private fun duzeltmeUygula(no: Long, d: Duzeltme, rastgele: Boolean = false) { val t = simdi(); val b = bellek ?: return; val n = agNo; val hata = agDepo.hata; duzeltmeAni = t
        val derin = b.duzelt(d.z, d.eski, d.yeni) > 0; if (derin) bellekSakla(t)
        if (karne.duzelt(d.z, d.eski, d.yeni)) { val m = karne.yaz(); yazan.execute { if (n == agNo) agDepo.karneYaz(m) } }
        if (kurul.duzelt(d.z, d.eski, d.yeni)) kurulOgren(true)
        karneIsle()
        seyirci.duzelt(d.z, d.eski, d.yeni, t); ogrenci.duzelt(d.z, d.isi, d.yer, d.eski, d.yeni); etiketleyici.duzelt(d.z, d.isi, d.yer, d.eski, d.yeni, rastgele)
        if (derin) agIste(d.sil)
        haritaDuzelt(d)
        // Yanıtı ekleyen, hareket modelini eğiten iş parçacığı: sürmekte olan eğitim biter, sonuncusu düzeltilmiş kayıtla kurulur.
        ogrenen.execute {
            val tamam = try { if (d.eski != Etiket.KISMEN && d.izler.isNotEmpty() && akislar.yanitDuzelt(d.isi, d.yer, d.eski == Etiket.DAGILMA, d.izler, if (d.yeni == Etiket.ODAK) false else if (d.yeni == Etiket.DAGILMA) true else null))
                synchronized(this) { genisYaz(d.isi to d.yer, null); davranisBakis = 0L
                    // Düzeltmede eldeki model yenisi kurulana dek konuşur, silinen yanıtı bilen bırakılır.
                    if (d.sil) davranisBirak(d.isi, d.yer) else if (davranisYeri == d.isi to d.yer && akislar.veriVar(d.isi, d.yer)) davranisEski = true }; true } catch (e: Exception) { Log.e("Cinar", "yanıt kaydı düzeltilemedi", e); false }
            yazan.execute { if (tamam && n == agNo && hata == agDepo.hata) depo.duzeltmeBitti(no) }
        }
    }
    /**
     * Yanıtın çalışma haritasına eklediği örnekler çıkar. Yalnız o anda eklenmiş, başka yanıtla birleşmemiş olanlar: kesin olmayan kalır. Ters yönde örnek
     * uydurulmaz, o yanıtın silmiş olduğu eski örnekler de geri gelmez.
     */
    private fun haritaDuzelt(d: Duzeltme) { if (d.an == 0L || d.yer == 0 || d.eski == Etiket.KISMEN) return
        val gider = { b: Blok -> !b.ileri && b.tekrar == 1 && b.son in d.an - 2_000..d.an && if (d.eski == Etiket.DAGILMA) b.tur == Blok.Tur.KOTU else b.tur == Blok.Tur.ONAY || b.tur == Blok.Tur.OLCUM && b.olcum == null && b.kapak != null }
        if (hafizaIsi == d.isi && motor.yer == d.yer && motor.hafiza.bloklar.any(gider) || isler.hafiza(d.isi, d.yer)?.bloklar?.any(gider) == true) hafizaDegistir(d.isi, d.yer) { it.bloklar.removeAll(gider) } }

    /** Uygulama bir düzeltmenin ortasında kapandıysa o düzeltme tamamlanır. Seyir'in kayıtları bundan sonra okunuyor olabilir, o zaman ardına geçilir. */
    private fun duzeltmeleriBitir(no: Int, kez: Int) { yazan.execute { synchronized(this) {
        if (no != agNo || duzeltmeHazir) return@execute
        if (bellek == null || !seyirci.hazir || !ogrenci.hazir) { if (kez > 0) duzeltmeleriBitir(no, kez - 1); return@execute }
        val l = try { depo.duzeltmeler() } catch (e: Exception) { Log.e("Cinar", "düzeltmeler okunamadı", e); return@execute }
        for ((n, m) in l) { val d = Duzeltme.oku(m); val a = if (d == null) AralikIsi.oku(m) else null; if (d != null) duzeltmeUygula(n, d) else if (a != null) aralikUygula(n, a) else depo.duzeltmeBitti(n) }
        if (l.isNotEmpty()) modeliKur(); duzeltmeHazir = true } } }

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

    /** Son konum optimizasyonunun konumu ve anı. Kullanıcı az önce yaptıysa yeniden istenmez. */
    private var konumAni = 0 to 0L
    private fun konumTaze(t: Long) = konumAni.second > 0 && konumAni.first == motor.konumNo && t - konumAni.second in 0 until KONUM_TAZE

    private lateinit var sessiz: SessizEgitim
    /** Bir göz karesinin ortalama işlenme süresi, ms. Servis yazar. */
    @Volatile var gecikme = 0f

    /**
     * Serbest eğitim açık: modeller ara vermeden eğitilir, kullanıcıya hiçbir şey sorulmaz ve gösterilmez. Kayıt, olağan ölçümün yollarından akar.
     * Ölçümün durması, masadan kalkmak, işin ya da açının değişmesi onu kapatmaz.
     */
    val serbestSuruyor: Boolean get() = sessiz.acik

    /** Boş metin: açıldı ya da zaten açıktı. Ölçüm kapalıysa çağıran ayrıca başlatır. */
    @Synchronized
    fun serbestBasla(isi: Int): String {
        if (!ayar.dikkat) return "Göz takibi kapalı"
        if (!ayar.dikkatAyari().egitim) return "Kendini eğitme kapalı"
        // Süren özel bir eğitim ya da derin çalışma bölünmez, iş onlarınki kalır.
        if (isi != isler.secili.id && !ileriSuruyor && !motor.ogretim && !derin.surer) isSec(isi)
        if (serbestSuruyor) return ""
        sessiz.ac(simdi()); agErtele = 0L; ogrenci.beklemeyiBirak()
        if (uyari != null) yanitla(2)
        anlar.sil(); degerlendirme = null
        dinleyici?.degisti()
        return ""
    }

    @Synchronized fun serbestBitir() { sessiz.kapat(); dinleyici?.degisti() }

    /** Eğitim için ölçüm sürmeli: ölçüm yokken iş, tabletin şarjda boş kalmasını bekler. Kullanıcının kendi eğitimi sırasında durur, sonra sürer. */
    private fun serbestOlur() = takip.durum != Durum.BOSTA && takip.durum != Durum.DURAKLATILDI && motor.ayar.egitim && !sessiz.pilDusuk &&
        motor.ileri == null && ileriIstek == null && !motor.ogretim && !motor.fotoModu

    /** Saniyede bir: sırası gelen eğitimi başlatır, koşul bozulduysa süreni durdurur. Isıya eğitimlerin kendisi bakar. */
    private fun serbestEgit(t: Long) {
        sessiz.izle(if (takip.durum == Durum.MASADA) gecikme else 0f)
        if (!serbestOlur()) sessiz.durdur() else if (agirSuruyor) sonAgir = t else siradakiAgir(t, sessiz.iplik, sessiz.basla())
    }

    /** sure: açıldığından beri, ms. hal: kapali, egitiliyor, olcum (ölçüm yok, şarjda boştayken sürer), sicak, pil, bekliyor. oran: bilinmiyorsa -1. */
    private fun serbestJson(): JSONObject {
        val m = if (serbestSuruyor) egitilen() else ""
        val hal = when {
            !serbestSuruyor -> "kapali"; m.isNotEmpty() -> "egitiliyor"; takip.durum == Durum.BOSTA || takip.durum == Durum.DURAKLATILDI -> "olcum"
            sicak -> "sicak"; sessiz.pilDusuk -> "pil"; else -> "bekliyor"
        }
        return JSONObject().put("acik", serbestSuruyor).put("is", isler.secili.ad).put("sure", if (serbestSuruyor) (simdi() - sessiz.basi).coerceAtLeast(0) else 0).put("hal", hal).put("model", m)
            .put("oran", when (m) { "derin" -> if (!onSuruyor) (agOrani * 100).toInt() else if (onOrani < 0f) -1 else (onOrani * 100).toInt(); "hareket" -> (davranisOrani * 100).toInt(); else -> -1 })
    }

    /** Eski serbest eğitimlerin topladığı etiketleri siler. Modeller onlarsız yeniden kurulur. */
    @Synchronized
    fun serbestSil(isi: Int, yer: Int): String {
        if (davraniyor) return "Önceki eğitim hesaplanıyor"
        akislar.serbestSil(isi, yer); akislar.modelSil(isi, yer); modellerUnutsun(isi, yer); etiketleyici.cikar(isi, yer); ogrenci.cikar(isi, yer, false); davranisBirak(isi, yer)
        dinleyici?.degisti()
        return ""
    }

    /** Serbest eğitim penceresinin listesi: işler ve eski eğitimlerin topladığı etiketler. */
    @Synchronized
    fun serbestListesi(): String = JSONObject().put("isler", JSONArray().also { a ->
        for (i in isler.liste) a.put(JSONObject().put("id", i.id).put("ad", i.ad).put("yerler", JSONArray().also { l ->
            for (q in isler.yerler) akislar.serbestOzeti(i.id, q.id)?.let { (n, l0) -> val dag = l0.filter { it.dagilma && !it.etiketli }.sumOf { it.s - it.b }
                l.put(JSONObject().put("id", q.id).put("ad", q.ad).put("odak", (n - dag) / 5).put("dagilma", dag / 5)) }
        }))
    }).toString()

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
        ileriIstek?.let { if (it.konumBekliyor) { it.konumTamam = true; dinleyici?.uyariKapandi() } }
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
        depo.hepsiniSil(); derinOzet = null; odakTaze = false; takip.yukle(emptyList()); motor.odaklar.clear(); yazilanOdak = 0
        isler.haritalariSil(); egitimler = emptyList(); oturumOrnekleri.clear(); oturumHaritalari.clear(); modeliKur(); agac = -1; degerlendirme = null
        motor.olasilik.sil(); ayar.sakla(OLASILIK, null); ayar.sakla(ILERI_YARIM, null); ayar.sakla(DAVRANIS_GENIS, null); davranisYeri = 0 to 0; motor.davranis = null; agSil()
    }

    @Synchronized fun modeliSifirla() { depo.modeliSil(); agSifirla(); modeliKur() }

    @Synchronized
    fun yedekYukle(metin: String): Int {
        // Derin öğrenmenin kayıtları yedekten gelecekse eldeki aralıkların etiketi kalmaz.
        if (JSONObject(metin).optJSONObject("ag") != null) depo.aralikSil()
        anlar.sil(); val n = depo.yedekYukle(metin); odakTaze = false
        JSONObject(metin).optJSONObject("isler")?.let { runCatching { isler.yukle(it) } }
        // Uygulama kaldırılıp yeniden kurulduysa ayarlar da yedekten gelir.
        JSONObject(metin).optJSONObject("ayarlar")?.let { ayar.yaz(it); motor.ayar = ayar.dikkatAyari() }
        JSONObject(metin).optJSONObject("uygulamalar")?.let { o -> for (k in UYGULAMALAR) if (o.has(k)) ayar.sakla(k, o.getString(k)) }
        ayar.oku(OLASILIK)?.let { motor.olasilik.oku(it) }
        davranisYeri = 0 to 0; motor.davranis = null; ayar.sakla(DAVRANIS_GENIS, null); ayar.sakla(DAVRANIS_DENEME, null)
        JSONObject(metin).optJSONObject("ag")?.let { a -> yazan.execute { agDepo.yukle(a); agDepo.araYaz(null) }; onSil(); ayar.sakla(AG_GUNLUK, null); ayar.sakla(AG_IZ, null); ayar.sakla(AG_ON, null); ayar.sakla(AG_HEMEN, null); ayar.sakla(AG_YARIM, null); ayar.sakla(AG_YARIM_BOSTA, null); agYukle(); seyirci.yukle() }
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
        synchronized(this) { bellekSakla(simdi()) }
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
            seyirci = Seyirci(uygulama, ayar, depo, agDepo, akislar, motor, yazan, agci, this, { etiketleyici.arsiv to etiketleyici.model }) { sicak }
            motor.seyir = seyirci.akis
            davranisYeri = 0 to 0; motor.davranis = null; odakTaze = false; derinOzet = null
            egitimler = depo.egitimler(); oturumHaritalari.clear(); takip.yukle(depo.dilimler()); modeliKur(); agac = -1
            onSil(); ayar.sakla(AG_ON, null)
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
    private fun gunlukSatir(t: Long, v: FloatArray, kopuk: Boolean) { if (uyari == null && sorulanAn(t) == null && motor.ayar.egitim && motor.yer != 0 && (t >= gunlukHaric || gunlukHaric - t > SORU_SONRASI)) etiketleyici.gunlukSatir(t, v, kopuk, isler.secili.id, motor.yer, motor.hafiza.takeIf { it.fotoYuklu && hafizaIsi == isler.secili.id }?.fotolar) }
    @Synchronized
    private fun duyuAl(s: Duyu.Satir): Boolean {
        if (takip.durum != Durum.MASADA || molaBitis > 0 || motor.evre != Evre.OLCUYOR || motor.fotoModu) return false
        // Akışın saati ölçüm boyunca elle değiştirilemez, duvar saati değişebilir.
        val fark = simdi() - System.currentTimeMillis(); val q = if (kotlin.math.abs(fark) < 500) s else Duyu.Satir(s.z + fark, s.v, s.gomu)
        // İleri eğitimin saniyeleri öğrenciye ayrıca saklanır, olağan ölçüme karışmaz.
        if (motor.ogretim) { motor.ileri?.takeIf { it.asama == Ileri.Asama.CALISMA || it.asama == Ileri.Asama.KOTU }?.let { ogrenci.ileriSatir(q, motor.sonSaniye(simdi()), it.akis.n) }; if (motor.ornekSuruyor) ogrenci.ornekSatir(q, motor.sonSaniye(simdi()), isler.secili.id, motor.yer); return false }
        if (uyari == null) etiketleyici.gunlukDuyu(q)
        ogrenci.satir(q, motor.sonSaniye(simdi()), isler.secili.id, motor.yer, motor.ayar.egitim)
        return true
    }

    @Synchronized
    fun kisi(gorundu: Boolean, k: Kutu?, parlaklik: Float) {
        kutu = k; goruldu = gorundu; isik = parlaklik
        takip.isle(simdi(), gorundu)
    }

    /** Ölçüm sürüyor ve özel bir durum yok: öğrenme, oturuşa uyum, eğitim ya da göz ayarı değil, dalgınlık kuşkusu da yok. */
    /** Hareket akışı toplanıyor ya da kullanılıyor: vücut noktaları daha sık ölçülür. */
    val hareketli: Boolean @Synchronized get() = motor.ileri != null || motor.ornekSuruyor || motor.davranis != null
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
        if (ileriIstek?.let { it.konumBekliyor && !it.konumTamam } == true) return
        motor.kare(simdi(), b, telefon, ortam, uygulama, ekranIzinli)
        ileriResimIster = motor.ileriResim != 0
        ileriAnIster = motor.ileri?.let { (it.asama == Ileri.Asama.CALISMA || it.asama == Ileri.Asama.KOTU) && it.akis.n - (ileriAnlar.floorKey(it.akis.n) ?: -AN_ARASI) >= AN_ARASI } ?: false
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
        fotoIlerle(t); kareEgit(); davranisBak(); ileriHesaplandi(); agBak(t); etiketleyici.gunlukBak(); ileriIlerle(t, an.durum)
        seyirci.yaz(t)
        if (serbestSuruyor) serbestEgit(t) else seyirci.bak(t, motor.ayar.egitim && motor.ileri == null && ileriIstek == null && !motor.ogretim && !motor.fotoModu && !agEgitiyor && !onSuruyor && !davraniyor && !duzeltiliyor(t), kayitlar = ::seyirKayitlari)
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
    private fun seyirKayitlari() = isler.liste.flatMap { i -> isler.yerler.filter { akislar.veriVar(i.id, it.id) || akislar.serbestVar(i.id, it.id) }.map { Triple(i.id, it.id, isler.ileriOzet(i.id, it.id)?.get(0) ?: akislar.serbestAni(i.id, it.id)) } }

    /** Arada bir sorulan kısa soru. Model kararsızsa erken, değilse süre dolunca sorar. */
    private fun sor(t: Long) {
        // Derin çalışma ve serbest eğitim bölünmez.
        if (serbestSuruyor || motor.ogretim || motor.fotoModu || derin.surer || sorulanAn(t) != null || ayar.sor == 0 || uyari != null || t - sonUyari < 10 * 60_000L || !ayar.ekranUyari) return
        val acik = ekran && !sorBekler(t); val gun = Analiz.gunBasi(t); if (gun != secimGunu) { secimGunu = gun; secimSayisi = 0; celiskiSayisi = 0 }
        // Söz hakkı olan üyelerin birbirine ters düştüğü an en öğreticisidir, öne geçer. Günlük sınır aşağıdakilerle ortaktır.
        if (acik && motor.celiskiSn >= 40 && celiskiSayisi < 2 && secimSayisi < 4 && t - sonBelirsiz > 25 * 60_000L) { sonBelirsiz = t; secimSayisi++; celiskiSayisi++; soruVer(t, false); return }
        // Hareket modelinin yabancı kaldığı ya da karar veremediği davranış sorulur, yanıt eğitime katılır. Başka günlerin farkı böyle öğrenilir.
        if (acik && motor.hareketBelirsizSn >= 45 && t - sonBelirsiz > 15 * 60_000L) { sonBelirsiz = t; sorSn = 0; soruVer(t, false); return }
        // Derin ağın tanımadığı ya da bugüne dek yanıtlananlara benzemeyen an da sorulur. İkincisi model yokken de çalışır:
        // sistem etiketsiz tarar, neyin olağandışı olduğunu kendi bulur, ne anlama geldiğini kullanıcıdan öğrenir. Günde en çok dört kez, soruların arası açık kalsın.
        if (acik && (motor.agBelirsizSn >= 40 || motor.seyirBelirsizSn >= 40 || yeniSayisi >= 3) && secimSayisi < 4 && t - sonBelirsiz > 25 * 60_000L) { sonBelirsiz = t; yeniSayisi = 0; secimSayisi++; soruVer(t, false); return }
        // Yaşanan an, hiçbir gruba oturmayıp yineleyen eski anlara benziyor: yanıtı onları da adlandırır.
        if (acik && secimSayisi < 4 && t - sonBelirsiz > 25 * 60_000L && etiketleyici.ucaBenzer(t)) { sonBelirsiz = t; secimSayisi++; soruVer(t, false); return }
        // Öğrencinin dağılma örneği daha azken dağılmaya benzeyen an sorulur. Günlük sınır ortaktır.
        if (acik && ogrenci.dagilmaAz && motor.dalgin >= 0.55f && secimSayisi < 4 && t - sonBelirsiz > 25 * 60_000L) { sonBelirsiz = t; secimSayisi++; soruVer(t, false); return }
        if (sorSiniri == 0) sorSiniri = ayar.sor * 60 * 3 / 4 + kotlin.random.Random.nextInt(ayar.sor * 60 / 2)
        sorSn++
        val kararsiz = !soruTekrar && motor.dalgin in 0.3f..0.7f && sorSn > sorSiniri / 2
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
            if (!derin.surer && !serbestSuruyor && sinir > 0 && dk >= sinir && (molaSoz == 0 || dk - molaSoz >= 45) && molaBitis == 0L && uyari == null) {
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
        // Ekran kapalıyken çıkan yer sorusu, ekran açılınca sorulur. Serbest eğitimde bekler.
        bekleyenYer?.let {
            if (!motor.yeniYerVar) bekleyenYer = null
            else if (ekran && uyari == null && !serbestSuruyor) { bekleyenYer = null; val u = Uyari(t, it.tur, it.neden, null, it.baslik, it.metin, it.oneri); uyari = u; dinleyici?.uyar(u) }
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
                if (son != null && son.sure >= 20 * 60_000L && oturusN > 600 && !serbestSuruyor) {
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
            DikkatMotoru.Olay.NadirDurus -> if (uyari == null && !serbestSuruyor && ayar.ekranUyari && ekran && !sorBekler(t) && !derin.surer && t - sonUyari > 5 * 60_000L) soruVer(t, false)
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
            is DikkatMotoru.Olay.Dagildi -> { seyirci.kaydedici.dagildi(); if (!serbestSuruyor && t - sonUyari >= ayar.uyariArasi && uyari == null) {
                val seri = takip.anlik(t).seri
                uyariVer(t, Tur.DIKKAT, o.neden, o.belirtiler, "Dikkat dağıldı", Metin.neden(o.neden), if (derin.surer) Metin.derinOneri(o.neden) else Metin.oneri(o.neden, seri, ayar.mola))
            } }
            is DikkatMotoru.Olay.Toparlandi -> soyle("Odağa dönüş: ${maxOf(1, o.sure / 60_000)} dk sonra", 15)
            DikkatMotoru.Olay.Yorgun -> if (!serbestSuruyor && t - sonYorgun > 20 * 60_000L && t - sonUyari > 5 * 60_000L && uyari == null) {
                sonYorgun = t
                uyariVer(t, Tur.DIKKAT, Neden.YORGUN, motor.sonBelirtiler, "Göz yorgunluğu", Metin.neden(Neden.YORGUN), Metin.oneri(Neden.YORGUN, 0, 0))
            }
            DikkatMotoru.Olay.Yakin -> if (!serbestSuruyor && !isler.yalnizDefter && t - sonYakin > 20 * 60_000L) { sonYakin = t; soyle("Ekrana yaklaştın", 40) }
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

    /** Araç için: yalnız bugün. */
    @Synchronized fun bugunOzeti() = bugun(simdi())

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
            .put("bitebilir", motor.bitebilir).put("yer", isler.yerAdi(motor.konumNo)).put("yeniKonum", motor.evre == Evre.OGRENIYOR && motor.tur == Ogrenme.TAZELE && isler.birincil != 0 && !motor.optimize && motor.ileri == null && ileriIstek == null && !serbestSuruyor).put("egitim", motor.egitim?.name ?: JSONObject.NULL).put("egitimOran", motor.egitimOrani.toDouble()).put("puanlar", JSONArray(puanlar.toList())))
        ileriJson()?.let { j.put("ileri", it) }
        j.put("serbest", serbestJson())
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
    private const val AG_GUNLUK = "agGunluk"; private const val AG_IZ = "agIz"; /** Son baştan eğitimde etiketsiz alıştırmanın an sayısı. */ private const val AG_ON = "agOn"; private const val AG_HEMEN = "agHemen"; private const val AG_DOKUZ = "agDokuz"; private const val AG_YARIM = "agYarim"; private const val GERI = "geri"
    /** Boşta eğitimin kayıtları: bölümü bitmeden kapanan eğitimler, bugün denenen hareket modelleri, son işin sonucu. */
    private const val AG_YARIM_BOSTA = "agYarimBosta"; private const val DAVRANIS_DENEME = "davranisDeneme"; private const val BOSTA_SON = "bostaSon"; private const val BOSTA_KESIK = "bostaKesik"; private const val EN_COK_KESIK = 2
    private const val DAVRANIS_GENIS = "davranisGenis"  // iş:açı:iz:yetmez
    private val BOSTA_ADI = listOf("derin", "seyir", "ogrenci", "hareket")
    private const val ANI_ARASI = 240_000L; private const val ANI_SIK = 120_000L  // ikincisi serbest eğitimde
    private const val ON_DILIM = 60_000L; private const val DILIM_ARASI = 60_000L
    private const val ERTELE = 3_600_000L
    private const val SOGUMA = 300_000L              // serbest eğitimde ısınan derin ağın beklediği süre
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
    private const val KENDI_AGIRLIK = 0.8f           // sorulmadan söylenen yanıtın payı
    private const val YANIT_SAYFA = 30; private const val DUZELTME_ARASI = 120_000L  // son düzeltmeden bu kadar sonra eğitilir
    private const val EN_KISA_ARALIK = 60_000L; private const val EN_UZUN_ARALIK = 30 * 60_000L; private const val EN_UZUN_SURE = 900_000L  // sonuncusu sorudaki en uzun süre
    private const val ARALIK_HECE = 10               // kırk saniye: dizi yanıttaki gibi üç dakika geriye gider, sonu aralıkta olsun
    /** Aralıktan derin ağın belleğinde en çok bu kadar an etiketlenir: ağ bir olayın parçalarını birbirinin on iki saniye öncesinde sayar, daha çoğu komşu yanıtın ölçülerine uzanırdı. */
    private const val ARALIK_AN = 8; private const val ANI_BOYU = Akis.PENCERE * Akis.ADIM
    private const val ONCEKI = "Önceki düzeltmesi yazılıyor, birazdan yeniden dene"
    private const val OKUNUYOR = "Kayıtlar okunuyor, birazdan yeniden dene"
    private const val LISTE_DEGISTI = "Liste değişti"; /** Akışı olmayan eğitimin kimliği, ardında özetin anı. */ private const val OZET = "ozet-"
    private const val ILERI_SORU = 45_000L           // soru bu kadar süre yanıt bekler
    private const val TAM_KAYIT = 12_000              // 40 dakikalık akış
    private const val AN_ARASI = 40                  // görüntüler arası, satır: 8 saniye
    private const val ILERI_AN = 560
    const val SURE_BEKLE = 20_000L                       // "Ne zamandır böyleydin?" bu kadar bekler
    private const val SORU_ARASI = 10 * 60_000L      // ayrılan anın sorusundan önce ve sonra başka soru sorulmayan süre
    private const val ACILIS_ARASI = 120_000L        // ekran açıldıktan sonra "şu an" sorulmayan en kısa süre, en uzunu iki katı
    private const val SORU_SONRASI = 5_000L          // soru kapandıktan sonra olağan ölçümün etiketlenmeyen süresi
    private const val KONUM_TAZE = 60 * 60_000L      // bu kadar önce yapılan konum optimizasyonu ileri eğitimde yinelenmez
    private const val SINIR_SAYISI = 8               // sonda her bölümden sorulan sınırdaki an
    private const val ILERI_RESIM = 300              // bellekte en çok bu kadar küçük görüntü
    private const val FOTO_BEKLEME = 180_000L        // bu kadar süre işlem yapılmazsa ölçüm döner
    private const val NOT = "Not"
    private const val GUN = 86_400_000L
    private val DURAKLAR = intArrayOf(15, 30, 45, 60, 90, 120, 150, 180, 240, 300, 360)
}

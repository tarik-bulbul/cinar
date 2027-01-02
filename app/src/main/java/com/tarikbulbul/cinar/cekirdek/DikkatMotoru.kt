package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** TANIYOR: oturum başı. Kamera açısı ve davranış, bilinenlerle karşılaştırılır. */
enum class Evre { KAPALI, OGRENIYOR, OLCUYOR, OLCEMIYOR, TANIYOR }

/** İki yön arasındaki fark, -180 ile 180 derece arası. */
fun aciFarki(a: Float, b: Float): Float { var f = (a - b) % 360f; if (f > 180f) f -= 360f; if (f < -180f) f += 360f; return f }

/** ILK: işin ilk alanı. TAZELE: bilinen alanların bugünkü yeri. EKLE: yeni bir alan. */
enum class Ogrenme { ILK, TAZELE, EKLE }

/** Sıra veritabanında saklanır, yenisi sona eklenir. */
enum class Neden { USTTE, YANDA, ALTTA, GECIS, YORGUN, TELEFON, DONUK, UYGULAMA, SABIT, HAREKET }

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
    /** Kendi kendini eğitme. Kapalıyken eldeki eğitim kullanılır, hiç değişmez. */
    val egitim: Boolean = true,
)

/** Bir dakikanın özeti. puan 0-100, ölçülmediyse -1. */
class DakikaOzeti(val z: Long, val puan: Int, val odakSn: Int, val neden: Int)

/**
 * Göz takibinin beyni.
 *
 * 0. Tanıma: oturumun başında kamera açısı ve davranış kalıcı eğitimle karşılaştırılır. Tanıdık ve yeterince
 *    öğrenilmişse hemen ölçmeye geçilir. İlk dakikalar yine karşılaştırılır, yalnızca yeni olan eğitime girer.
 * 1. Öğrenme: yeni bir açıda ya da eğitim daha azken ilk dakikalar öğrenmeye ayrılır. Ağırlıklı davranış öğrenilir,
 *    tek seferlik kısa kaymalar öğrenilmez.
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
        /** Oturum başındaki karşılaştırma bitti. yeterli: öğrenmeye gerek yok. */
        class Tanidi(val ad: String, val yeterli: Boolean) : Olay()
        object YeniAci : Olay()
        /** Olasılık sayacına göre nadir bir duruşta uzun süre kalındı. */
        object NadirDurus : Olay()
        /** Beş dakikalık örnek değerlendirildi. */
        class Ornek(val sonuc: Hafiza.Sonuc) : Olay()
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

    /** Sürekli işleyen duruş sayacı. */
    val olasilik = Olasilik()

    /** Örneklerden öğrenen kare modeli. Şimdiki işe ve açıya aittir. null: etiket yok ya da sınamayı geçemedi. */
    var kareModeli: KareModeli? = null
        private set
    /** Kare modelinin örnekleri değişti, yeniden eğitilmesi gerekiyor. */
    var kareEski = false
        private set
    /** Hareket modeli: ileri eğitimin tamamından öğrenen, son 24 saniyenin davranışına bakan model. Şimdiki işe ve açıya aittir. */
    var davranis: Davranis? = null
        set(v) { field = v; karar = null; kararL = Float.NaN }
    /** Hareket modelinin son yargısı. */
    var karar: Davranis.Karar? = null
        private set
    /** Derin ağ: bütün işlerde ve açılarda birlikte öğrenen, akışı uçtan uca okuyan model. */
    var ag: AgModeli? = null
        set(v) { field = v; agKarar = null; agL = Float.NaN }
    private var agBaglam: Baglam? = null; private var agGecici = false; private var agYeri = 0 to 0
    private var agIsi = 0
    /** Şimdiki işin bu açıdaki olağan hâli. Yalnız verildiği iş ve açıda geçerlidir: açı değişince eskisi kendiliğinden düşer. */
    fun agBaglamKoy(isi: Int, y: Int, b: Baglam?, gecici: Boolean) { agIsi = isi; agYeri = isi to y; agBaglam = b; agGecici = gecici }
    /** İş, açı ya da oturum değişti. */
    private fun agBaglamSil() { agBaglam = null; agKarar = null; agL = Float.NaN; ogrenciSil() }
    var agKarar: AgModeli.Karar? = null
        private set
    private var agL = Float.NaN; private var agAni = 0L
    /** Öğrencinin son yargısı. Payı sıfırsa daha sınavını geçmemiştir: ne dediği yazılır, karara katılmaz. */
    var ogrenciKarar: AgModeli.Karar? = null
        private set
    private var ogrenciL = Float.NaN; private var ogrenciAni = 0L
    private fun ogrenciSil() { ogrenciKarar = null; ogrenciL = Float.NaN }
    /** Öğrencinin saniyelik yargısı. Kendi 24 saniyesine bakar, yargısı derin ağınki gibi yumuşatılır. */
    fun ogrenciKarari(t: Long, k: AgModeli.Karar) { if (satirlar.isEmpty() || ogretim || fotoModu) return; ogrenciL = if (ogrenciL.isNaN() || t - ogrenciAni > 5_000) k.l else ogrenciL + (k.l - ogrenciL) * 0.4f; ogrenciKarar = k; ogrenciAni = t }
    /** Akışın son saniyesi. */
    fun sonSaniye(t: Long): List<FloatArray> = if (t - satirAni > 1_500) emptyList() else satirlar.toList().takeLast((1_000 / Akis.ADIM).toInt())
    /** Karneden gelen iki sayı: ağın payını çarpan ve iyimserlik ile katılık arasındaki denge. */
    var agCarpani = 1f; var denge = 0f
    /** Kayma bir kez düzeltilir: Kurul karara ne kadar katılıyorsa kendi öğrendiği kayma geçerlidir, Karne'ninki o kadar çekilir. */
    private val dengePayi: Float get() = denge * (1 - (kurul?.durum?.pay ?: 0f))
    /** Yöntemlerin son bir dakikadaki yargısı, saniyede bir. Alanların sırası [yargi]'dadır. */
    private val yargilar = ArrayDeque<FloatArray>()
    private var kararAni = 0L; private var kararL = Float.NaN; private var kararAd = Ad.ADSIZ; private var kararAdBasi = 0L; private var satirSayi = 0
    /** Akışın son üç dakikası. */
    private val satirlar = ArrayDeque<FloatArray>()
    private var satirAni = 0L
    private val suzgec = AkisSuzgeci { v, kopuk -> satir(v, kopuk) }
    /** Hecelerin dakikalar süren sırasını okuyan dizi modeli (Seyir). Merkez kurar; hece çıktısı arşive ve oturum kaydına gider. */
    var seyir: SeyirAkisi? = null
    /** İzinli ekranın hizalanmış göz uzayındaki sınırı: sol, sağ, alt, üst. Göz ayarından gelir, açıya özeldir. */
    var ekranBolgesi: FloatArray? = null
    /** Bu karede kişi izinli bir ekrana (Çınar ya da izinli uygulama) bakıyor. */
    private var ekranda = false; private var ekranSn = 0
    /** Son uyarının verildiği andaki davranış. Kullanıcı yanıtlayana kadar başka şeyler yapmış olabilir. */
    private var uyariSatirlari: List<FloatArray>? = null; private var uyariAni = 0L
    /** Kullanıcının yanıtından çıkan etiketli davranış. Alınınca boşalır. */
    private var yanitAkisi: Akis? = null
    private var yanitAkisiAni = 0L
    fun yanitAkisiAl(): Akis? = yanitAkisi.also { yanitAkisi = null }
    /** z saatinde sorulan yanıtın davranışı daha kayda geçmemiş olabilir. */
    fun yanitBekler(z: Long): Boolean = yanitlanan != null || yanitAkisi != null && z >= yanitAkisiAni - 600_000L

    private var vucut: FloatArray? = null; private var vucutAni = 0L
    /** Son iki dakikanın kareleri, saniyede bir. Yanıt gelince ders olur. */
    private class SonKare(val t: Long, val z: FloatArray, val disarida: Boolean)
    private val sonKareler = ArrayDeque<SonKare>()
    /** Son dakikalarda bakışın yüksekliği ve göz kapağı. */
    private val sonKapak = ArrayDeque<FloatArray>()

    /** Süren ileri eğitim. */
    var ileri: Ileri? = null
        private set
    /** Görüntüsü istenen grup. Servis o karenin görüntüsünü verince silinir. */
    var ileriResim = 0
    private var ortakKareler: List<FloatArray> = emptyList()
    private var ileriHafiza: Hafiza? = null; /** Son ileri eğitimin başladığı ya da sürdürüldüğü an. */ var ileriBasi = 0L; private set
    /** Tablet başka bir açıya alındı. Toplanan kareler bu yeni açıya ait değildir. */
    val ileriKoptu: Boolean get() = ileri != null && hafiza !== ileriHafiza

    /** Süren serbest eğitim. Ölçüm olduğu gibi sürer, yalnız satırlar ve yöntemlerin yargıları ona da gider. */
    var serbest: Serbest? = null
        set(v) { field = v; serbestZ = null }
    /** Son karenin ölçüsü, etiketli fotoğraflarla karşılaştırmak için. */
    private var serbestZ: FloatArray? = null; private var yargiAni = 0L
    /**
     * Serbest eğitimin yönergesi uygulanıyor: 0 yok, 1 odak, 2 dağılma. Yapılanlar gösteridir. Yöntemler yargılarını söylemeyi sürdürür
     * (o günkü ayarları bundan çıkar) ama hiçbiri olağan ölçüm sayılmaz: günün odağına, haritaya, arşive ve uyarılara girmez.
     */
    var yonerge = 0
        set(v) { if (field == v) return
            if (field == 0) { odagiBitir(sonKare); blokSil() }
            // Tur bitti: gösteri son pencerede, belirtilerin geçmişinde ve modellerin yumuşatılmış yargısında kalmasın, olağan karara sızar.
            if (v == 0) { belirtiler?.temizle(); karar = null; kararL = Float.NaN; agKarar = null; agL = Float.NaN; ogrenciSil(); satirlar.clear(); yargilar.clear(); sonKapak.clear(); sonDurus.clear(); yukselisAni = -1; esikUstu = 0; kotuler.clear(); hareketBelirsizSn = 0; agBelirsizSn = 0; celiskiSn = 0; seyirBelirsizSn = 0 }
            field = v }

    /** Fotoğraflı eğitim açık: yargılanmaz, hiçbir şey kendiliğinden öğrenilmez. */
    var fotoModu = false
        private set

    var evre = Evre.KAPALI
        private set
    var tur = Ogrenme.ILK
        private set
    var hedef = AlanAdi(1, "Tablet")
        private set
    /** Bu oturumda kullanılan haritalar. */
    var alanlar: List<Alan> = emptyList()
        private set
    /** Kalıcı eğitimden çıkan haritalar. */
    var kalici: List<Alan> = emptyList()
        private set
    /** Şimdiki açının kalıcı eğitimi. */
    var hafiza = Hafiza()
        private set
    /** Eğitim kapalıyken yeni açı yalnızca bu oturum için öğrenilir. */
    var saklanir = true
        private set
    private var ortak: List<Alan> = emptyList()
    /** Değerlendirmede hangi oturuşun örnekleri kullanılıyor. null: oturuş daha belli değil, açının bütün örnekleri. */
    private var seciliDurus: FloatArray? = null
    private val oturumBloklari = ArrayList<Blok>()
    private var oturumNo = 0L

    // Ölçüm sürerken biriken örnek
    private val blok = ArrayList<Kayit>(); private var blokMs = 0L; private var blokGecerli = 0L
    private var ilkMs = 0L; private var bakimAni = 0L; private var sonrakiTani = 0L

    /** Uzun eğitim: kullanıcı düzgün çalıştığını söylüyor. Her şey olağan sayılır, uyarı verilmez. */
    var ogretim = false
        private set
    /** Uzun eğitimin tersi: kullanıcı bilerek dağılıyor, bunlar dağılma örneği olarak saklanır. */
    var ogretimKotu = false
        private set
    private var ogretimSuruyor = false
    var ogretimMs = 0L
        private set
    var ogretimYeni = 0
        private set
    var ogretimTekrar = 0
        private set
    /** Bilinen açılardan uzak, belirgin biçimde yerinden oynatılmış tablet. */
    private var oynatildi = false
    private var egim: FloatArray? = null
    /** Tanıma başarısız oldu, öğrenme yeni bir açıda sürüyor. Eski açıya benzetmek için daha güçlü kanıt istenir. */
    private var yeniAci = false
    private var yerler: List<Yerlesim> = emptyList()
    /** Bulunulan konumun ölçülerini birincil konumunkilere çevirir. Birincil ya da optimize edilmemiş konumda null. */
    private var esleme: Esleme? = null
    /** Bulunulan konumun listedeki numarası. [yer] ise eğitimin ait olduğu açıdır. */
    val konumNo: Int get() = if (yer == 0 || konumYeri == 0) yer else konumYeri
    private var konumYeri = 0
    val optimize: Boolean get() = esleme != null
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
    private var icerideSn = 0
    private val sonNoktalar = ArrayDeque<FloatArray>()

    private val pencere = ArrayDeque<Int>()            // son 5 dakikanın saniyelik puanları
    private val kotuler = ArrayDeque<Boolean>()        // o saniyelerde dalgın mıydı

    // Oturuş: yüzün karedeki yeri ve boyu
    private val sonDurus = ArrayDeque<FloatArray>()
    private val durus = arrayOfNulls<FloatArray>(2)     // yüz ve vücut modelinden gelenler ayrı
    private var durusKaynak = 0
    private val sonGovde = ArrayDeque<Float>(); private var govde = Float.NaN
    private var uyumGovde = false
    private var uyumBasi = -1L; private var uyumDenetim = 0L; private var uyumZorunlu = false; private var uyumTelefon = 0; private var uyumOnce = 0f
    private var sonUyum = -1_000_000L
    private val uyumOrnek = arrayOf(ArrayList<FloatArray>(), ArrayList<FloatArray>())
    private var uyumIste = false
    private var kaymaSn = 0; private var sonKayma = -1_000_000L
    /** Yüzün karedeki yeri dikeyde kalıcı ve belirgin değişti: tablet yükseltilmiş ya da alçaltılmış olabilir, hiza daha geniş aranır. */
    private var dikeyKaydi = false; /** O değişimin kameradaki açısı, derece. Artı: yüz karede aşağı indi. */ private var dikeyAci = 0f
    private val uzun = arrayOf(ArrayDeque<FloatArray>(), ArrayDeque<FloatArray>())
    private var kareNo = 0; private var hizalamaSn = 0
    private var ortamSn = 0; private var ortamBos = 0
    /** Son karede kişinin yanında biri vardı. */
    var yaninda = false
        private set

    private class Kayit(val t: Long, val b: Bakis?, val telefon: Boolean, val vucut: FloatArray? = null)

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
        yerler = yerlesimler.filter { !it.hafiza.bos }; agBaglamSil()
        this.adlar = adlar
        oturumBloklari.clear(); saklanir = true; fotoModu = false; ileri = null; ileriResim = 0; serbest = null; yonerge = 0; davranis = null; akisKes(); uyariSatirlari = null; yanitAkisi = null; dogrulaBasi = -1; dikeyKaydi = false; ortakKareler = emptyList(); sonKareler.clear(); sonKapak.clear(); vucut = null; kareBirak(); ogretim = false; ogretimKotu = false; seciliDurus = null; oynatildi = false; yeniAci = false; beklenen = maxOf(0, adlar.size - 1); ilkMs = 0; bakimAni = 0; oturumNo = 0; blokSil()
        gecici = emptyList(); geciciYerlesim = false; egitim = null
        kx.fill(0f); ky.fill(0f); etkin.fill(true); govde = Float.NaN; sonGovde.clear()
        kuyruk.clear(); belirtiler = null
        esleme = null; konumYeri = 0
        val y = yerler.firstOrNull { it.konum == sonYer } ?: yerler.firstOrNull()
        if (y == null) {
            yer = 0; alanlar = emptyList(); kalici = emptyList(); hafiza = Hafiza(); ortak = emptyList(); kume = null
            hedef = karisik
            ogrenmeyeBasla(Ogrenme.ILK)
            return
        }
        yereGec(y)
        val ayni = oturum.filter { o -> y.konum == sonYer && adlar.any { it.id == o.id } }
        if (atla && ayni.isNotEmpty()) { alanlar = ayni + alanlar.filter { a -> ayni.none { it.id == a.id } }; kume = kumeOlustur() }
        if (atla) { uyumIste = true; siradaki() } else { ogrenmeyeBasla(Ogrenme.TAZELE); evre = Evre.TANIYOR; sonrakiTani = TANI_ILK }
    }

    /** Karışık çalışma: işin bütün alanları birlikte. Tablet ile defter arasında gidip gelmek serbesttir. */
    private val karisik: AlanAdi get() = if (adlar.isEmpty()) hedef else AlanAdi(adlar[0].id, adlar.joinToString(", ") { it.ad })
    private val gozPay: Float get() = PAY[ayar.duyarlilik]

    private fun yereGec(y: Yerlesim) {
        konumYeri = y.konum
        if (esleme !== y.esleme) { esleme = y.esleme; durus.fill(null); sonDurus.clear(); sonGovde.clear(); sonNoktalar.clear(); sonKareler.clear(); sonKapak.clear(); uzun.forEach { it.clear() }; dogrulama.forEach { it.clear() } }
        agBaglamSil(); yer = y.id; hafiza = y.hafiza; ortak = y.ortak; ortakKareler = y.ortakKareler; kareBirak(); kareEski = hafiza.etiketVar || ortakKareler.isNotEmpty()
        kalici = hafiza.alanlar(adlar, gozPay, BAS_PAY, seciliDurus); alanlar = kalici
        kuyruk.clear()
        kume = kumeOlustur()
    }

    private fun kumeOlustur() = AlanKumesi(alanlar + gecici + ortak, List(2) { hafiza.yasak(it, seciliDurus) })

    /** Şu anki oturuş. */
    private fun suDurus(): FloatArray? = durusOrta()?.let { Oturus.kur(it[0], it[1], it[2], if (sonGovde.size >= 5) sonGovde.sorted()[sonGovde.size / 2] else Float.NaN) }

    /** Yüzün karedeki yeri ve boyu, ortanca. */
    private fun durusu3(l: List<Kayit>): FloatArray? {
        val b = l.mapNotNull { it.b }; if (b.size < 8) return null
        fun orta(f: (Bakis) -> Float) = b.map(f).sorted()[b.size / 2]
        return floatArrayOf(orta { it.yerX }, orta { it.yerY }, orta { it.boyut })
    }

    private fun durusu(l: List<Kayit>): FloatArray? {
        val b = l.mapNotNull { it.b }; if (b.size < 8) return null
        fun orta(f: (Bakis) -> Float) = b.map(f).sorted()[b.size / 2]
        val g = b.mapNotNull { it.bas?.govde }.sorted()
        return Oturus.kur(orta { it.yerX }, orta { it.yerY }, orta { it.boyut }, if (g.size >= 5) g[g.size / 2] else Float.NaN)
    }

    /** Oturuş değişti. O oturuşta alınmış örneklere geçilir. */
    private fun durusSec(d: FloatArray?) {
        if (d == null || hafiza.durum(d) == hafiza.durum(seciliDurus)) { seciliDurus = d ?: seciliDurus; return }
        seciliDurus = d; kaliciYenile(); kumeDegis()
    }

    /** Modele verilecek örnekler, yalnızca şimdiki duruma ait. */
    fun odakOrnekleri(): List<FloatArray> = kume?.let { hafiza.ornekler(it.taban, ayar.telefon, seciliDurus) } ?: emptyList()
    fun dagilmaOrnekleri(): List<FloatArray> = kume?.let { hafiza.kotuOrnekler(it.taban, ayar.telefon, seciliDurus) } ?: emptyList()

    /** Kalıcı eğitim değişti. Oturumun kendi örnekleri de üstüne eklenir. */
    private fun kaliciYenile() {
        kalici = hafiza.alanlar(adlar, gozPay, BAS_PAY, seciliDurus)
        val s = Hafiza().also { it.bloklar.addAll(oturumBloklari) }.alanlar(adlar, gozPay, BAS_PAY, seciliDurus)
        fun b(k: Bolge?, o: Bolge?) = if (k == null) o else if (o == null) k else k.birlestir(o, 0.5f)
        // Bu oturumun örnekleri, eğitim az iken daha ağır basar. Göz ile ölçülen değer, baş ile ölçülenle karıştırılmaz.
        val basla = oturumBloklari.lastOrNull()?.olcum?.get(11)
        val ayni = hafiza.durum(seciliDurus).filter { b -> basla == null || b.olcum == null || abs(b.olcum[11] - basla) < 0.5f }
        val tb = hafiza.taban(ayni, oturumBloklari, if (hafiza.yeterli) 1 else 3)
        alanlar = (kalici.map { it.id } + s.map { it.id }).distinct().map { id ->
            val k = kalici.firstOrNull { it.id == id }; val o = s.firstOrNull { it.id == id }
            Alan(id, (k ?: o!!).ad, b(k?.goz, o?.goz), b(k?.bas, o?.bas), tb)
        }
    }

    /** Merkez yeni açıya numara verdi. */
    fun yerAta(id: Int, ad: String) { yer = id; konumYeri = id; yerler = yerler.filter { it.id != id } + ortak.let { o -> Yerlesim(id, ad, yerGovde, hafiza = hafiza, ortak = { o }) } }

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
        hafiza.alanSil(id); oturumBloklari.removeAll { it.alan == id }
        if (evre == Evre.KAPALI) return
        if (alanlar.isEmpty()) { kume = null; belirtiler = null; hedef = kuyruk.removeFirstOrNull() ?: AlanAdi(id, hedef.ad); ogrenmeyeBasla(Ogrenme.ILK) } else kumeKur()
    }

    /** Bu alanı baştan öğren. */
    fun alanYenile(a: AlanAdi) {
        if (evre == Evre.KAPALI) return
        kuyruk.removeAll { it.id == a.id }
        alanlar = alanlar.filter { it.id != a.id }; kalici = kalici.filter { it.id != a.id }
        hafiza.alanSil(a.id); oturumBloklari.removeAll { it.alan == a.id }
        if (adlar.size < 2) { hafiza.bloklar.removeAll { !it.ileri }; oturumBloklari.clear() }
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
        hafiza.ekle(Hafiza.haritadan(a.id, b, null, null, Blok.Tur.CALISMA, bilincli = true, tekrar = 2), oturumNo, sonKare)
        kalici = hafiza.alanlar(adlar, gozPay, BAS_PAY, seciliDurus)
        kuyruk.removeAll { it.id == a.id }
        kumeKur()
        if (evre == Evre.OGRENIYOR || evre == Evre.TANIYOR) {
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
        hafiza.ekle(Hafiza.haritadan(a.id, y.goz, y.bas, null, Blok.Tur.CALISMA, bilincli = true, tekrar = 2), oturumNo, sonKare)
        alanlar = alanlar + z; kalici = hafiza.alanlar(adlar, gozPay, BAS_PAY, seciliDurus)
        kumeKur()
    }

    /** Süren öğrenmeyi baştan başlatır. */
    fun ogrenmeyiYinele() { if (evre == Evre.OGRENIYOR) ogrenmeyeBasla(tur) else if (evre == Evre.TANIYOR) { ogrenmeyeBasla(Ogrenme.TAZELE); evre = Evre.TANIYOR; sonrakiTani = TANI_ILK } }

    fun yenidenDene() = ogrenmeyeBasla(if (alanlar.isEmpty()) Ogrenme.ILK else Ogrenme.TAZELE)

    fun kapat(t: Long) {
        odagiBitir(t); egitim = null
        if (ogretim) ogretimBitir()
        ileri = null; ileriResim = 0; fotoModu = false; yanitAkisi = null; yanitlanan = null
        evre = Evre.KAPALI; puan = -1; anlikPuan = -1; sonBakis = null; blokSil(); olasilik.ara()
        gecmis.clear(); uyumBasi = -1; pencere.clear(); kotuler.clear(); kip = -1
    }

    /** Bulunulan konumda ölçülen kare, birincil konumun ölçüsüyle. */
    fun cevir(b: Bakis): Bakis = esleme?.uygula(b) ?: b

    /** Şimdiki konumun ölçüsündeki kayıt, y konumunun ölçüsüyle. */
    private fun cevir(k: Kayit, y: Esleme?): Kayit = if (y === esleme || k.b == null) k else (esleme?.geri(k.b) ?: k.b).let { h -> Kayit(k.t, y?.uygula(h) ?: h, k.telefon, k.vucut) }
    private fun cevir(u: Int, eksen: Int, v: FloatArray, y: Esleme?): FloatArray = if (y === esleme) v else FloatArray(v.size) { i -> (esleme?.geri(u, eksen, v[i]) ?: v[i]).let { h -> y?.uygula(u, eksen, h) ?: h } }

    /** Konum optimize edildi. Birincil konumun eğitimiyle, bu konumun eşlemesiyle ölçmeye geçilir. */
    fun konumaGec(yerlesimler: List<Yerlesim>, konum: Int): Boolean {
        yerler = yerlesimler.filter { !it.hafiza.bos }
        val y = yerler.firstOrNull { it.konum == konum } ?: return false
        if (evre == Evre.KAPALI || ileri != null || ogretim) return false
        oturumBloklari.clear(); gecici = emptyList(); geciciYerlesim = false; kuyruk.clear(); saklanir = true; oynatildi = false; yeniAci = false; dikeyKaydi = false
        kx.fill(0f); ky.fill(0f); etkin.fill(true); govde = Float.NaN
        yereGec(y); akisKes(); uyumBasi = -1; dogrulaBasi = -1
        olcmeyeGec(); uyumIste = true
        return true
    }

    /** Oturuşun kayması çıkarılmış ölçü. Hizalanmadan alınmaz. */
    fun konumHizala(o: KonumOlcusu): KonumOlcusu? = if (evre != Evre.OLCUYOR || uyumBasi >= 0 || uyumIste || esleme != null) null else o.hizala(kx, ky)
    val egimi: FloatArray? get() = egim

    /** Kişi masada görünürken her yüz karesinde çağrılır. b null ise yüz bulunamadı. ortam: yanında biri var. */
    fun kare(t: Long, ham: Bakis?, telefon: Boolean, ortam: Boolean = false, uygulama: Boolean = false, ekranIzinli: Boolean = false) {
        if (evre == Evre.KAPALI) return
        val b = ham?.let { cevir(it) }
        ekranda = ekranIzinli && !uygulama && b != null && b.gozVar && ekraniGoruyor(b)
        val dt = if (sonKare < 0) 0L else (t - sonKare).coerceIn(0L, 1000L)
        sonKare = t; yaninda = ortam
        if (b != null) { sonBakis = b; sonBakisAni = t; kip = if (b.gozVar) Uzay.GOZ else Uzay.BAS } else if (t - sonBakisAni > 2000) kip = -1
        if (odakBasi < 0 && odakta && yonerge == 0) odakBasi = t

        if (oturumNo == 0L) oturumNo = t
        if (ogretim) ogretimMs += dt
        if (evre == Evre.OGRENIYOR || evre == Evre.TANIYOR) {
            gecenMs += dt; ilkMs += dt
            if (b != null) gecerliMs += dt
            gecmis.add(Kayit(t, b, telefon, vucut))
            if (evre == Evre.TANIYOR) { if (gecenMs >= sonrakiTani) tani(t) } else if (gecenMs >= ayar.ogrenmeMs) ogrenmeyiBitir()
        } else {
            akisKare(t, b, telefon, ortam); blokKare(t, dt, b, telefon, ortam); ileriKare(t, dt, b, ortam, telefon)
            val tb = kume?.taban ?: Taban()
            if (t - vucutAni > 5_000) vucut = null
            belirtiler?.vucut = vucut
            belirtiler?.kare(t, b, tb)
            if (b != null) {
                val kaynak = if (b.gozVar) 0 else 1
                if (kaynak != durusKaynak) { sonDurus.clear(); durusKaynak = kaynak }
                sonDurus.addLast(floatArrayOf(b.yerX, b.yerY, b.boyut)); while (sonDurus.size > 24) sonDurus.removeFirst()
                b.bas?.let { sonGovde.addLast(it.govde); while (sonGovde.size > 9) sonGovde.removeFirst() }
                val gosteri = ogretimKotu || fotoModu || yonerge != 0
                if (!gosteri && b.gozVar) { sonKapak.addLast(floatArrayOf(b.y, b.kapali)); while (sonKapak.size > 1200) sonKapak.removeFirst() }
                val u = if (gosteri) -1 else belirtiler?.uzay(b) ?: -1
                if (u >= 0 && (u == Uzay.BAS || b.kapali < tb.esik(b.y))) {
                    if (evre == Evre.OLCUYOR && uyumBasi < 0 && (sonKareler.isEmpty() || t - sonKareler.last().t >= 1000)) Kare.kur(u, b, kx, ky, vucut)?.let {
                        sonKareler.addLast(SonKare(t, it, kume?.konum(u, Uzay.x(u, b) - kx[u], Uzay.y(u, b) - ky[u]) != Konum.ICERIDE)); while (sonKareler.size > 120) sonKareler.removeFirst()
                    }
                    sonNoktalar.addLast(floatArrayOf(Uzay.x(u, b) - kx[u], Uzay.y(u, b) - ky[u], u.toFloat(), ((t - oturumNo) / 1000f))); while (sonNoktalar.size > 720) sonNoktalar.removeFirst()
                }
                kareNo++
                if (!gosteri && uyumBasi < 0) dogrulaKare(b)
                for (v in 0..1) {
                    if (if (v == Uzay.GOZ) !b.gozVar || b.kapali >= tb.esik(b.y) else b.bas == null) continue
                    val n = floatArrayOf(Uzay.x(v, b), Uzay.y(v, b))
                    if (uyumBasi >= 0) uyumOrnek[v].add(n)
                    else if (!gosteri && kareNo % 4 == 0 && dalgin < 0.3f) { uzun[v].addLast(n); while (uzun[v].size > 600) uzun[v].removeFirst() }
                }
            }
        }
        if (sonSaniye < 0) sonSaniye = t
        while (t - sonSaniye >= 1000) {
            sonSaniye += 1000
            ekranSn = if (ekranda) ekranSn + 1 else 0
            saniye(sonSaniye, b != null, telefon, ortam, uygulama)
            if (t - sonSaniye > 5000) sonSaniye = t      // ogretim boşluğu tek tek doldurma
        }
    }

    /** Kişi masadan kalktı, ara verdi ya da ölçüm durdu. Bu bir dağılma sayılmaz. */
    fun ara(t: Long) {
        odagiBitir(t); egitim = null
        belirtiler?.temizle(); blokSil(); olasilik.ara()
        sonKare = -1; sonSaniye = -1
        dalgin = 0.05f; odakta = true; esikUstu = 0; yukselisAni = -1; dagilmaAni = -1
        yorgunSn = 0; yakinSn = 0; icerideSn = 0; if (ileri == null) fotoModu = false; sonNoktalar.clear(); sonKareler.clear(); sonKapak.clear(); uzun.forEach { it.clear() }; sonDurus.clear()
        pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1
        uyumBasi = -1; durus.fill(null); govde = Float.NaN; sonGovde.clear(); ortamSn = 0
        // Dönünce oturuş farklı olabilir. Önce hizalanır, sonra ölçer.
        dogrulaBasi = -1; dikeyKaydi = false
        akisKes()
        // Dağılma gösterilirken kişi kareden çıkabilir. Dağınık bakışla hizalama yapılmaz.
        if (evre == Evre.OLCUYOR && ileri?.asama != Ileri.Asama.KOTU) uyumIste = true
    }

    /** "Çalışıyordum": son bakılan yerler de çalışma alanına katılır. */
    fun calisiyordu(yanit: Boolean = false) {
        val k = kume ?: return
        if (yanit) davranisYaniti(false)
        for (u in 0..1) {
            // Dışarıda kalan her nokta değil, yalnız ağırlıklı bakılan yer katılır. O arada pencereye bakmış olabilir.
            val dis = sonNoktalar.filter { it[2].toInt() == u && k.konum(u, it[0], it[1]) != Konum.ICERIDE }.let { l ->
                if (l.size < 20) l else Bolge.agirlikli(FloatArray(l.size) { l[it][0] }, FloatArray(l.size) { l[it][1] }, LongArray(l.size) { l[it][3].toLong() * 1000 })?.map { l[it] } ?: l
            }
            val adaylar = alanlar.filter { it.bolge(u) != null }
            if (dis.isEmpty() || adaylar.isEmpty()) continue
            val gruplar = dis.groupBy { p -> adaylar.minByOrNull { it.bolge(u)!!.uzaklik(p[0], p[1]) }!!.id }
            alanlar = alanlar.map { a -> gruplar[a.id]?.let { a.degistir(u, a.bolge(u)!!.genislet(it)) } ?: a }
            if (saklanir) for ((id, g) in gruplar) if (g.size >= 5) {
                val h = Seyrek.noktalardan(FloatArray(g.size) { g[it][0] }, FloatArray(g.size) { g[it][1] })
                sakla(Blok(Blok.Tur.ONAY, if (hafiza.bloklar.any { it.alan == id }) id else 0, if (u == Uzay.GOZ) h else null, if (u == Uzay.BAS) h else null, null, null, null, suDurus(), true, kareler = Kare.sec(sonKareler.filter { it.disarida && Kare.gozle(it.z) == (u == Uzay.GOZ) }.map { it.z }, 8).ifEmpty { null }), sonKare)
            }
        }
        // Okurken inen kapak "göz kapanıyor" sanıldıysa, o bakış yüksekliğinin olağan inikliği de öğrenilir.
        Kapak.kur(FloatArray(sonKapak.size) { sonKapak[it][0] }, FloatArray(sonKapak.size) { sonKapak[it][1] })?.let { y ->
            alanlar = alanlar.map { it.tabanla(it.taban.kapakla(y)) }
            if (saklanir) hafiza.ekle(Blok(Blok.Tur.OLCUM, 0, null, null, null, null, y, suDurus(), true), oturumNo, sonKare)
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

    private var beklenen = 0

    /**
     * İşin adında defter de var ama bugüne dek yalnız tablete bakıldı. Aşağıda ya da yanda tek bir yere toplanan uzun
     * bakış, beklenen öteki alandır. Uyarı vermek yerine öğrenilir. Yukarı ya da dağınık bakış buna girmez.
     */
    private fun beklenenAlan(): Boolean {
        val k = kume ?: return false
        if (beklenen <= 0) return false
        for (u in 0..1) {
            val h = hiza(u); val l = sonNoktalar.filter { it[2].toInt() == u }
            if (h.isEmpty() || l.size < 60) continue
            if (h.flatMap { it.adalar }.map { (it.ortaX / 8).toInt() to (it.ortaY / 8).toInt() }.distinct().size >= adlar.size) return false
            val dis = l.filter { k.konum(u, it[0], it[1]) != Konum.ICERIDE }
            if (dis.size < 50) continue
            val s = Bolge.agirlikli(FloatArray(dis.size) { dis[it][0] }, FloatArray(dis.size) { dis[it][1] }, LongArray(dis.size) { dis[it][3].toLong() * 1000 }) ?: return false
            val y = s.map { dis[it][1] }.sorted(); val x = s.map { dis[it][0] }.sorted()
            fun yay(a: List<Float>) = a[(a.size * 0.85f).toInt()] - a[(a.size * 0.15f).toInt()]
            val ust = h.maxOf { it.ortaY }
            if (s.size < dis.size * 0.6f || y[y.size / 2] > ust - 6f || yay(x) > 26f || yay(y) > 22f) return false
            beklenen--; calisiyordu()
            return true
        }
        return false
    }

    /** Geçici kabul edilen yer çalışma alanı değilmiş. */
    fun yeniYeriReddet() { gecici = emptyList(); geciciYerlesim = false; if (alanlar.isNotEmpty()) kumeKur() }

    /** Geçici kabul edilmiş, henüz sorulmamış yer var mı. */
    val yeniYerVar: Boolean get() = gecici.isNotEmpty()

    /** Tablet yer değiştirdiyse yeni bir kamera açısı, değiştirmediyse yeni bir bakış alanı olur. */
    val yeniAciMi: Boolean get() = geciciYerlesim

    fun yeniYeriKabul(a: AlanAdi) {
        val b = gecici.lastOrNull() ?: return
        val y = Alan(a.id, a.ad, b.goz, b.bas, b.taban)
        gecici = gecici.dropLast(1)
        val n = Hafiza.haritadan(a.id, y.goz, y.bas, y.taban, Blok.Tur.CALISMA, bilincli = true, tekrar = 2)
        if (geciciYerlesim) { geciciYerlesim = false; gecici = emptyList(); yer = 0; hafiza = Hafiza(); kareBirak(); ortak = emptyList(); oturumBloklari.clear(); alanlar = listOf(y) }
        else alanlar = alanlar + y
        hafiza.ekle(n, oturumNo, sonKare); kalici = hafiza.alanlar(adlar.filter { it.id != a.id } + a, gozPay, BAS_PAY, seciliDurus)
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
                alanlar = alanlar.map { it.tabanla(it.taban.karistir(y, 0.5f)) }
                hafiza.ekle(Blok(Blok.Tur.OLCUM, 0, null, null, Hafiza.olcum(y), null, null, suDurus(), true), oturumNo, t)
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

    /** Süren dakikada dağılma görüldü mü. */
    val dakikadaDagilma: Boolean get() = dkNeden.any { it > 0 }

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

    /** Göz kapağının olağan hâli. Sınır, karşıya bakarkenki ortancadan bulunur. */
    private fun kapakTabani(l: List<Kayit>): Taban {
        val g = l.filter { it.b?.gozVar == true }
        val karsi = g.filter { it.b!!.y > -22f }.map { it.b!!.kapali }.sorted()
        val esik = if (karsi.size < 60) 0.6f else maxOf(0.55f, karsi[karsi.size / 2] + 0.3f).coerceAtMost(0.8f)
        return Taban(kapaliEsik = esik, kapak = Kapak.kur(FloatArray(g.size) { g[it].b!!.y }, FloatArray(g.size) { g[it].b!!.kapali }))
    }

    /** Gözün ve başın ölçülebildiği kareler. Göz, sürenin en az dörtte birinde görünmediyse kullanılmaz. */
    private fun olculen(l: List<Kayit>, tb: Taban, enAzGoz: Int, enAzBas: Int): Array<List<Kayit>> {
        val iyi = l.filter { it.b != null }
        return arrayOf(
            iyi.filter { it.b!!.gozVar && it.b.kapali < tb.esik(it.b.y) }.let { if (it.size < enAzGoz || it.size < iyi.size / 4) emptyList() else it },
            iyi.filter { it.b!!.bas != null }.let { if (it.size < enAzBas) emptyList() else it },
        )
    }

    private fun xs(u: Int, l: List<Kayit>, k: Float = kx[u]) = FloatArray(l.size) { Uzay.x(u, l[it].b!!) - k }
    private fun ys(u: Int, l: List<Kayit>, k: Float = ky[u]) = FloatArray(l.size) { Uzay.y(u, l[it].b!!) - k }

    /** Hizalamada yalnızca bu işin kendi haritaları kullanılır. */
    private fun hiza(u: Int): List<Bolge> = (alanlar + gecici).mapNotNull { it.bolge(u) }

    private fun ogrenmeyiBitir() {
        // Yüz sürenin üçte birinden az göründüyse öğrenme uzar, iki katına çıkınca bırakılır.
        if (gecerliMs < gecenMs * 0.33f) {
            if (gecenMs >= ayar.ogrenmeMs * 2) olcemiyor()
            return
        }
        // İlk 20 saniye yerleşme payıdır.
        val bas = gecmis.first().t + 20_000
        val iyi = gecmis.filter { it.b != null }
        val g = iyi.mapNotNull { it.b!!.bas?.govde }.sorted()
        if (g.isNotEmpty()) govde = g[g.size / 2]
        val esik = kapakTabani(iyi)
        var veri = gecmis.filter { it.t >= bas }
        var ornek = olculen(veri, esik, 100, 80)
        if (ornek.all { it.isEmpty() }) return olcemiyor()
        val pay = floatArrayOf(gozPay, BAS_PAY)
        fun kur(u: Int, l: List<Kayit>) = if (l.isEmpty()) null else Bolge.kur(xs(u, l), ys(u, l), pay[u])
        var alan = 0

        when (tur) {
            Ogrenme.ILK -> {
                kx.fill(0f); ky.fill(0f)
                // Alan baştan öğretiliyorsa aynı açıdaki ileri eğitim ve fotoğraf etiketleri durur.
                val eski = hafiza; hafiza = Hafiza().also { h -> if (yer != 0) { h.bloklar.addAll(eski.bloklar.filter { it.ileri }); h.fotoDevral(eski); h.ileriOzet = eski.ileriOzet; h.egitimSonuclari.addAll(eski.egitimSonuclari); h.kareAyari = eski.kareAyari } }
                kareBirak(); kareEski = hafiza.etiketVar; oturumBloklari.clear(); alanlar = emptyList(); saklanir = ayar.egitim || ogretim
                for (u in 0..1) etkin[u] = ornek[u].isNotEmpty()
                if (hedef.id != karisik.id || adlar.size > 1 && hedef.ad != karisik.ad) alan = hedef.id
            }
            Ogrenme.TAZELE -> { acisiniBul(ornek) { s ->
                // Kayıtlar, bulunan konumun ölçüsüne geçer.
                if (s !== esleme) { val g2 = gecmis.map { cevir(it, s) }; gecmis.clear(); gecmis.addAll(g2); veri = gecmis.filter { it.t >= bas }; ornek = olculen(veri, esik, 100, 80); if (!govde.isNaN()) govde = (esleme?.govdeGeri(govde) ?: govde).let { s?.govde(it) ?: it } }
            }; for (u in 0..1) {
                val l = ornek[u]; val h = hiza(u)
                kx[u] = 0f; ky[u] = 0f; etkin[u] = l.isNotEmpty()
                if (l.isEmpty() || h.isEmpty()) continue
                // Tablet bugün başka yerde olabilir. Geniş aranır.
                val q = Hizalama.bul(h, xs(u, l), ys(u, l), 0f, 0f, 14, 8)
                if (q.uyum >= 0.5f) { kx[u] = q.x; ky[u] = q.y }
            } }
            Ogrenme.EKLE -> {
                val dis = Array(2) { u ->
                    val l = ornek[u]
                    if (l.isEmpty() || hiza(u).isEmpty() || !etkin[u]) { if (l.isNotEmpty()) etkin[u] = true; l }
                    else l.filter { !kume!!.maskede(u, Uzay.x(u, it.b!!) - kx[u], Uzay.y(u, it.b) - ky[u]) }.let { if (it.size >= l.size / 5) it else emptyList() }
                }
                if (dis.all { it.isEmpty() }) {
                    // Bakış zaten bilinen alanların içinde kaldı.
                    bildir(Olay.AlanAyni(hedef.ad)); gecmis.clear(); siradaki(); return
                }
                ornek = dis; alan = hedef.id
            }
        }
        if (!etkin[0] && !etkin[1]) return olcemiyor()
        // Ölçülerin çıkarılacağı geçici harita: bilinenler ile bu dakikaların tamamı.
        val gec = Alan(hedef.id, hedef.ad, kur(0, ornek[0]), kur(1, ornek[1]), Taban())
        if (alanlar.isEmpty() && gec.goz == null && gec.bas == null) return olcemiyor()
        val k = AlanKumesi(alanlar + gec)

        // Öğrenme süresi beş dakikalık örneklere bölünür. Her biri kalıcı eğitimle ayrı karşılaştırılır.
        val izin = if (alan == 0) null else ornek.flatMap { it }.toHashSet()
        val parca = ArrayList<ArrayList<Kayit>>()
        for (q in veri) { if (parca.isEmpty() || q.t - parca.last().first().t >= BLOK_MS && veri.last().t - q.t > BLOK_MS / 2) parca.add(ArrayList()); parca.last().add(q) }
        val hamlar = ArrayList<FloatArray>()
        val yeni = parca.mapNotNull { blokKur(it, alan, esik, k, ogretim, hamlar, izin) }
        if (yeni.isEmpty()) return olcemiyor()
        for (b in yeni) { val o = ornekEkle(b, gecmis.last().t); if (ogretim) { if (o == Hafiza.Sonuc.YENI) ogretimYeni++ else ogretimTekrar++ } }
        seciliDurus = durusu(gecmis.takeLast(400))
        kaliciYenile(); kumeKur()
        durusSakla()
        val zayif = gecerliMs < gecenMs * 0.6f
        gecmis.clear()
        val ornekler = hamlar.filterIndexed { i, _ -> i % 30 == 0 }.map { Belirtiler.olcekle(it, kume!!.taban, ayar.telefon) }
        bildir(Olay.Ogrendi(zayif, ornekler, hedef.ad, tur))
        siradaki()
    }

    /** Örnek hem bu oturuma hem, izin varsa, kalıcı eğitime girer. */
    private fun ornekEkle(b: Blok, t: Long): Hafiza.Sonuc? {
        oturumBloklari.add(b.kopya()); while (oturumBloklari.size > 6) oturumBloklari.removeAt(0)
        return if (ayar.egitim || ogretim || !saklanir || tur == Ogrenme.EKLE) sakla(b, t) else null
    }

    /**
     * Beş dakikadan tek örnek çıkarır. Haritaya yalnız ağırlıklı bakış yerleri girer: sürenin yarısını alan ya da birden
     * çok kez dönülen yerler. Bir sese dönmek, bir kez pencereye dalmak girmez. Ölçüler ortancadır.
     */
    private fun blokKur(l: List<Kayit>, alan: Int, esik: Taban, k: AlanKumesi, bilincli: Boolean, hamlar: MutableList<FloatArray>? = null, izin: Set<Kayit>? = null, siki: Boolean = false): Blok? {
        val o = olculen(l, esik, 60, 30)
        val h = arrayOfNulls<Seyrek>(2); val secilen = arrayOfNulls<List<Kayit>>(2); val ax = kx.copyOf(); val ay = ky.copyOf()
        for (u in 0..1) {
            // Bu uzayın haritası daha yoksa, ölçülmüşse ilk örneği bu olur.
            val hz = hiza(u)
            if (o[u].isEmpty() || !etkin[u] && hz.isNotEmpty()) continue
            if (hz.isNotEmpty()) Hizalama.bul(hz, xs(u, o[u], 0f), ys(u, o[u], 0f), kx[u], ky[u], 3, 3).let { if (it.uyum >= 0.6f) { ax[u] = it.x; ay[u] = it.y } }
            val q = if (izin == null) o[u] else o[u].filter { it in izin }
            if (q.size < 30) continue
            val x = xs(u, q, ax[u]); val y = ys(u, q, ay[u])
            if (siki && q.indices.count { k.maskede(u, x[it], y[it]) } < q.size * 0.85f) return null
            val s = Bolge.agirlikli(x, y, LongArray(q.size) { q[it].t }) ?: continue
            h[u] = Seyrek.noktalardan(FloatArray(s.size) { x[s[it]] }, FloatArray(s.size) { y[s[it]] }); secilen[u] = s.map { q[it] }
        }
        if (h[0] == null && h[1] == null) return null
        // Ağırlıklı davranışın birbirinden farklı kareleri. Anlık olanlar yukarıda elendi.
        val v = if (h[0] != null) 0 else 1
        val kareler = Kare.sec(secilen[v]!!.mapNotNull { Kare.kur(v, it.b!!, ax, ay, it.vucut) }, KARE_SAYISI)
        // Aynı kayıt ölçüm düzeninden geçirilir. Kişinin olağan değerleri böyle çıkar.
        val m = olcumCikar(l, k, esik, ax, ay)
        hamlar?.addAll(m)
        fun orta(i: Int, p: Float = 0.5f) = m.map { it[i] }.filter { it >= 0 }.sorted().let { if (it.isEmpty()) Float.NaN else it[(p * (it.size - 1)).toInt()] }
        val boylar = l.mapNotNull { it.b?.boyut }.sorted()
        val olc = FloatArray(Hafiza.OLCUM) { i -> when (i) {
            2 -> orta(2, 0.6f); 9 -> orta(9, 0.3f)
            Hafiza.HAM -> l.count { it.b == null }.toFloat() / l.size
            Hafiza.HAM + 1 -> esik.kapaliEsik
            Hafiza.HAM + 2 -> boylar[boylar.size / 2]
            7 -> l.count { it.telefon }.toFloat() / l.size
            else -> if (i < Hafiza.HAM) orta(i) else 0f
        } }
        val gergin = m.sortedBy { model.puan(Belirtiler.olcekle(it, k.taban, ayar.telefon)) }.let { if (it.size < 20) null else it[(it.size * 0.9f).toInt()] }
        return Blok(Blok.Tur.CALISMA, alan, h[0], h[1], if (m.isEmpty()) null else olc, gergin, esik.kapak, durusu(l), bilincli, kareler = kareler.ifEmpty { null })
    }

    /** Kaydı ölçüm düzeninden geçirir. Sonuç, saniyelik ham belirtilerdir. */
    private fun olcumCikar(l: List<Kayit>, k: AlanKumesi, tb: Taban, ax: FloatArray, ay: FloatArray, enAz: Int = 60): List<FloatArray> {
        val d = Belirtiler(k, etkin, bakisPayi, dusunmePayi, TAMPON[ayar.duyarlilik])
        ax.copyInto(d.kx); ay.copyInto(d.ky); d.ogrenilen = kareModeli
        val hamlar = ArrayList<FloatArray>()
        var sn = l.first().t
        for (q in l) {
            while (q.t - sn >= 1000) {
                sn += 1000
                d.saniyeBitir(q.telefon)
                if (d.doluluk >= enAz) hamlar.add(d.ham())
                if (q.t - sn > 5000) sn = q.t
            }
            d.vucut = q.vucut; d.kare(q.t, q.b, tb)
        }
        return hamlar
    }

    private fun durusSakla() {
        if (!saklanir || !(ayar.egitim || ogretim)) return
        val m = durusOrta() ?: return
        hafiza.durusEkle(m[0], m[1], m[2], if (sonGovde.size >= 5) sonGovde.sorted()[sonGovde.size / 2] else Float.NaN, kx, ky)
        if (esleme == null) egim?.let { if (hafiza.egim == null) hafiza.egim = it }
    }

    // ---- Tanıma ----

    /** Oturumun ilk saniyeleri, bilinen kamera açılarıyla karşılaştırılır. */
    private fun tani(t: Long) {
        sonrakiTani = gecenMs + 15_000
        if (gecerliMs < gecenMs * 0.33f) { if (gecenMs >= TANI_SON) evre = Evre.OGRENIYOR; return }
        val g = gecmis.mapNotNull { it.b?.bas?.govde }.sorted()
        if (g.isNotEmpty()) govde = g[g.size / 2]
        val veri = gecmis.filter { it.t >= gecmis.first().t + 5_000 }
        val o = olculen(veri, Taban(), 60, 20)
        val u = if (o[0].isNotEmpty()) 0 else 1
        val esik = 0.72f - 0.17f * ((gecenMs - TANI_ILK) / 60_000f).coerceIn(0f, 1f)
        val x = xs(u, o[u], 0f); val y = ys(u, o[u], 0f)
        val e = if (o[u].isEmpty()) null else yerler.map { it to yerPuani(it, u, x, y) }.maxByOrNull { it.second }
        // Kişi ilk saniyelerde başka yere bakıyor olabilir. O bakış da haritaya uzak bir kaymayla oturur. Kayma bilinen
        // oturuştan ne kadar uzaksa o kadar güçlü kanıt istenir, süre uzadıkça bu şart gevşer.
        val kayma = if (e == null) 0f else {
            val s = e.first.esleme; val g4 = gecmis.takeLast(400).map { cevir(it, s) }
            val h = e.first.hafiza.alanlar(adlar, gozPay, BAS_PAY, durusu(g4)).mapNotNull { it.bolge(u) }
            val q = Hizalama.bul(h, cevir(u, 0, x, s), cevir(u, 1, y, s), 0f, 0f, 14, 8)
            val m = durusu3(g4); val d = m?.let { e.first.hafiza.durusBul(it[0], it[1], it[2], govde) }
            hypot(q.x - (d?.kay?.get(u * 2) ?: 0f), q.y - (d?.kay?.get(u * 2 + 1) ?: 0f))
        }
        val uzak = max(0f, kayma - 8f) * 0.015f * (1f - ((gecenMs - TANI_ILK).toFloat() / (TANI_SON - TANI_ILK)).coerceIn(0f, 0.6f))
        if (e != null && e.second >= esik + uzak) {
            val s = e.first.esleme
            if (s !== esleme) {
                val g2 = gecmis.map { cevir(it, s) }; for (v in 0..1) o[v] = o[v].map { cevir(it, s) }
                gecmis.clear(); gecmis.addAll(g2); govde = gecmis.mapNotNull { it.b?.bas?.govde }.sorted().let { if (it.isEmpty()) Float.NaN else it[it.size / 2] }
            }
            seciliDurus = durusu(gecmis.takeLast(400))
            yereGec(e.first)
            for (v in 0..1) {
                val h = hiza(v); etkin[v] = o[v].isNotEmpty() && h.isNotEmpty()
                if (!etkin[v]) continue
                val q = Hizalama.bul(h, xs(v, o[v], 0f), ys(v, o[v], 0f), 0f, 0f, 14, 8)
                kx[v] = q.x; ky[v] = q.y
            }
            // Başka uzay sonradan görünürse, ölçülen uzayın kayması ona da uygulanır.
            for (v in 0..1) if (!etkin[v] && hiza(v).isNotEmpty() && etkin[1 - v]) { val a = if (v == Uzay.BAS) Uzay.BAS_X else 1 / Uzay.BAS_X; val b = if (v == Uzay.BAS) Uzay.BAS_Y else 1 / Uzay.BAS_Y; kx[v] = kx[1 - v] * a; ky[v] = ky[1 - v] * b; etkin[v] = true }
            val yeter = hafiza.yeterli || !ayar.egitim || ogretim
            bildir(Olay.Tanidi(e.first.ad, yeter))
            if (!yeter) { evre = Evre.OGRENIYOR; return }
            // Tanıma saniyeleri de ilk örneğin parçasıdır.
            blokSil(); blok.addAll(gecmis); blokMs = gecenMs; blokGecerli = gecerliMs
            kuyruk.clear(); sonUyum = t
            val ilk = ArrayList(gecmis)
            olcmeyeGec(); dogrulaBasla(t); ilk.forEach { dogrulaKare(it.b) }
        } else if (gecenMs >= TANI_SON) {
            evre = Evre.OGRENIYOR
            if (e == null || e.second < 0.45f) { yeniAci = true; bildir(Olay.YeniAci) }
        }
    }

    /** Öğrenme verisi hangi kamera açısına uyuyor. Hiçbirine uymuyorsa yeni açı açılır, eskisi bozulmaz. */
    private fun acisiniBul(ornek: Array<List<Kayit>>, tasi: (Esleme?) -> Unit) {
        val u = if (ornek[0].isNotEmpty()) 0 else 1
        val x = xs(u, ornek[u], 0f); val y = ys(u, ornek[u], 0f)
        val enIyi = yerler.map { it to yerPuani(it, u, x, y) }.maxByOrNull { it.second }
        val sinir = if (yeniAci) 0.65f else 0.55f
        yeniAci = false
        if (enIyi != null && enIyi.second >= sinir) { if (enIyi.first.konum != konumNo) { oturumBloklari.clear(); tasi(enIyi.first.esleme); yereGec(enIyi.first) }; return }
        tasi(null); esleme = null; konumYeri = 0
        agBaglamSil(); yer = 0; hafiza = Hafiza(); kareBirak(); saklanir = ayar.egitim || ogretim; ortak = emptyList()
        oturumBloklari.clear()
        alanlar = emptyList(); kalici = emptyList(); gecici = emptyList()
        seciliDurus = null; kume = kumeOlustur(); kuyruk.clear()
    }

    private fun yerPuani(y: Yerlesim, u: Int, hx: FloatArray, hy: FloatArray): Float {
        val h = y.hafiza.alanlar(adlar, gozPay, BAS_PAY, durusu(gecmis.takeLast(400).map { cevir(it, y.esleme) })).mapNotNull { it.bolge(u) }
        if (h.isEmpty()) return 0f
        val r = Hizalama.bul(h, cevir(u, 0, hx, y.esleme), cevir(u, 1, hy, y.esleme), 0f, 0f, 14, 8)
        val a = if (y.esleme != null) y.esleme.egim else y.hafiza.egim; val b = egim
        val govde = this.govde.let { g -> if (g.isNaN() || y.esleme === esleme) g else (esleme?.govdeGeri(g) ?: g).let { y.esleme?.govde(it) ?: it } }
        // Optimize edilmiş konumlar aynı haritayı paylaşır. Doğru konumda harita az kaymayla oturur, ayıran budur.
        val kayma = if (yerler.none { it.esleme != null }) 0f else (max(0f, hypot(r.x, r.y) - 5f) * 0.01f).coerceAtMost(0.2f)
        val egik = if (a == null || b == null) 0f else aciArasi(a, b)
        return r.uyum - kayma - (if (!govde.isNaN() && abs(aciFarki(govde, y.govde)) > 40f) 0.15f else 0f) - (if (egik > 35f) 0.25f else if (egik > 15f) 0.08f else 0f)
    }

    private fun aciArasi(a: FloatArray, b: FloatArray): Float {
        val p = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        val n = sqrt((a[0] * a[0] + a[1] * a[1] + a[2] * a[2]) * (b[0] * b[0] + b[1] * b[1] + b[2] * b[2]))
        return if (n <= 0f) 0f else kotlin.math.acos((p / n).coerceIn(-1f, 1f)) * 57.29578f
    }

    /** Hareket algılayıcısı tabletin yerinden oynatılıp bırakıldığını gördü. g: yeni eğim. oynadi false: yalnız ilk ölçüm. */
    fun tabletYeri(g: FloatArray, oynadi: Boolean) {
        egim = g
        if (!oynadi) return
        when (evre) {
            Evre.OLCUYOR -> { oynatildi = true; uyumIste = true; uyumBasi = -1; blokSil() }
            Evre.OGRENIYOR, Evre.TANIYOR -> if (gecenMs > 30_000) ogrenmeyiYinele()
            else -> Unit
        }
    }

    // ---- Süren eğitim ----

    private fun blokSil() { blok.clear(); blokMs = 0; blokGecerli = 0 }

    /** Ölçüm sürerken de örnek toplanır: ilk dakikalarda her şey, sonra ara sıra yalnızca duruş ve göz davranışı. */
    private fun blokKare(t: Long, dt: Long, b: Bakis?, telefon: Boolean, ortam: Boolean) {
        if (evre != Evre.OLCUYOR || uyumBasi >= 0 || uyumIste || egitim != null || fotoModu || yonerge != 0) return
        ilkMs += dt
        if (ogretimKotu) {
            if (ileri?.hazirlik == true) return
            // Başlat düğmesinden dönüş ve bitir düğmesine uzanış örneğe girmez.
            if (ogretimMs < KOTU_KENAR) return
            blok.add(Kayit(t, b, telefon, vucut)); blokMs += dt
            if (blokMs >= BLOK_KOTU_MS) kotuBitir(t)
            return
        }
        if (telefon || ortam) return
        if (!ogretim) {
            if (!ayar.egitim || !saklanir || gecici.isNotEmpty()) return
            if (blok.isEmpty() && ilkMs >= ayar.ogrenmeMs && t < bakimAni) return
            // Dağıldığı düşünülen an eğitime girmez. Yoksa sistem kendi yanılgısını öğrenir.
            if (!odakta || dalgin > 0.5f) return
        }
        blok.add(Kayit(t, b, telefon, vucut)); blokMs += dt; if (b != null) blokGecerli += dt
        if (blokMs >= BLOK_MS) blokBitir(t)
    }

    private fun blokBitir(t: Long) {
        val l = ArrayList(blok); val yuzlu = blokGecerli >= blokMs * 0.33f
        val ilk = ilkMs - blokMs < ayar.ogrenmeMs
        blokSil(); bakimAni = t + BAKIM_ARASI
        if (!yuzlu || l.isEmpty()) return
        val y = blokKur(l, 0, kapakTabani(l), kume ?: return, ogretim, siki = !ogretim && !ilk) ?: return
        val s = if (ilk || ogretim) ornekEkle(y, t) else sakla(y, t)
        if (ogretim) { if (s == Hafiza.Sonuc.YENI) ogretimYeni++ else ogretimTekrar++ }
        durusSakla()
        kaliciYenile(); kumeDegis()
        if (s != null) bildir(Olay.Ornek(s))
    }

    /** Dağılma örneği. Bilinen çalışma alanının dışında kalan her bakış yeri ve o sıradaki göz davranışı saklanır. */
    private fun kotuBitir(t: Long) {
        val l = blok.filter { ogretim && ogretimSuruyor || t - it.t > KOTU_KENAR }; blokSil()
        val k = kume ?: return
        if (l.size < 40) return
        val h = Array(2) { u ->
            val o = l.filter { q -> q.b != null && etkin[u] && if (u == Uzay.GOZ) q.b.gozVar && q.b.kapali < k.taban.esik(q.b.y) else q.b.bas != null }
            val dis = o.filter { !k.maskede(u, Uzay.x(u, it.b!!) - kx[u], Uzay.y(u, it.b) - ky[u]) }
            if (dis.size < max(15, o.size / 8)) null else Seyrek.noktalardan(xs(u, dis), ys(u, dis))
        }
        val m = olcumCikar(l, k, k.taban, kx, ky, 20)
        if (h[0] == null && h[1] == null && m.isEmpty()) return
        fun kareleri(l: List<Kayit>, n: Int): List<FloatArray>? { val u = if (l.count { it.b?.gozVar == true && etkin[0] } >= l.size / 4) 0 else 1
            return Kare.sec(l.filter { it.b != null && (u == 1 || it.b.gozVar) }.mapNotNull { Kare.kur(u, it.b!!, kx, ky, it.vucut) }, n, false).ifEmpty { null } }
        fun sirali(p: Float) = m.sortedBy { model.puan(Belirtiler.olcekle(it, k.taban, ayar.telefon)) }.let { if (it.isEmpty()) null else it[((it.size - 1) * p).toInt()] }
        val b = Blok(Blok.Tur.KOTU, 0, h[0], h[1], sirali(0.5f)?.copyOf(Hafiza.OLCUM), sirali(0.9f), null, durusu(l), true, kareler = kareleri(l, KARE_SAYISI))
        val s = sakla(b, t)
        if (s == Hafiza.Sonuc.YENI) ogretimYeni++ else ogretimTekrar++
        kumeDegis(); bildir(Olay.Ornek(s))
    }

    // ---- Kare modeli ----

    private fun kareBirak() { kareModeli = null; kareEski = false; celiskili = 0; belirtiler?.ogrenilen = null }

    // ---- İleri eğitim ----

    /** Bu açıda daha önce ileri eğitimle öğrenilenler. Yeni eğitim yalnızca bunlarda olmayanı ekler. */
    fun ileriBilinen(): List<FloatArray> = hafiza.ileriKareler + ortakKareler

    fun ileriBasla(i: Ileri): Boolean {
        if (evre != Evre.OLCUYOR || !saklanir || uyumBasi >= 0 || uyumIste) return false
        if (i.asama == Ileri.Asama.HAZIR) fotoModu = true else if (!ogretimBasla()) return false
        akisKes(); ileri = i; ileriResim = 0; ileriHafiza = hafiza; ileriBasi = sonKare
        return true
    }

    /** Çalışma bölümü biter. Kullanıcı hazırlanırken ölçüm yargılamaz, hiçbir şey öğrenmez. */
    fun ileriHazirla() { val i = ileri ?: return; ogretimBitir(); i.hazirla(); fotoModu = true; ileriResim = 0; akisKes() }

    fun ileriKotuye(): Boolean {
        val i = ileri ?: return false
        if (evre != Evre.OLCUYOR || uyumBasi >= 0 || uyumIste || i.asama != Ileri.Asama.HAZIR) return false
        fotoModu = false
        if (!ogretimBasla(true)) { fotoModu = true; return false }
        i.kotuye(); akisKes()
        return true
    }

    /** Dağılma bölümü bitti, sıra etiketlerde. */
    fun ileriEtikete() { val i = ileri ?: return; ogretimBitir(); i.etikete(); fotoModu = true; ileriResim = 0; akisKes() }

    /** Eğitim verisini kalıcı eğitime koyar, kare modeli bundan sonra yeniden eğitilir. Dönüş: eklenen örnekler. */
    fun ileriTopla(t: Long): List<Blok> {
        val i = ileri ?: return emptyList()
        ogretimBitir(); fotoModu = false; ileri = null
        val l = i.bloklar(t)
        hafiza.ileriEkle(l, t); kareEski = true
        return l
    }

    /** İleri eğitimin sonucu beğenilmedi. */
    fun ileriGeriAl(l: List<Blok>, ozet: LongArray?) {
        for (b in l) if (b.fotoNo > 0) hafiza.fotolar.sil(b.fotoNo)
        hafiza.bloklar.removeAll { b -> l.any { it === b } || b.tur == Blok.Tur.KOTU && b.son >= ileriBasi }
        hafiza.ileriOzet = ozet; hafizaDuzeldi()
    }

    /** Hafızadan örnek silindi: onları bilen kare modeli bırakılır, kalanlarla yeniden kurulur. */
    fun hafizaDuzeldi() { hafiza.kareAyari = null; kareBirak(); kareEski = hafiza.etiketVar || ortakKareler.isNotEmpty() }

    fun ileriBirak() { if (ileri == null) return; ileri = null; ileriResim = 0; ogretimBitir(); fotoModu = true; fotoKapat() }

    // ---- Hareket akışı ----

    /** Olağan ölçümün hareket satırlarını alan: saat, satır, kopuk mu. Eğitimde ve gösteride çağrılmaz. */
    var gunluk: ((Long, FloatArray, Boolean) -> Unit)? = null
    /** Olağan ölçümün saniyelik yargısı, [yargi] sırasıyla. */
    var gunlukYargi: ((Long, FloatArray) -> Unit)? = null

    private fun akisKes() { suzgec.kes(); serbest?.kes(); satirlar.clear(); yargilar.clear(); karar = null; kararL = Float.NaN; agKarar = null; agL = Float.NaN; ogrenciSil(); seyir?.kes() }

    /** Bakış izinli ekranın içinde mi. Ekran ölçülmediyse "Tablet" adlı alan kullanılır. */
    private fun ekraniGoruyor(b: Bakis): Boolean {
        val g = Uzay.GOZ; val x = b.x - kx[g]; val y = b.y - ky[g]
        ekranBolgesi?.let { e -> return x in e[0] - EKRAN_PAY..e[1] + EKRAN_PAY && y in e[2] - EKRAN_PAY..e[3] + EKRAN_PAY }
        return (alanlar + ortak).any { it.ad == "Tablet" && it.goz?.konum(x, y) == Konum.ICERIDE }
    }

    /** Göz ayarının ham kenarları, şimdiki hizaya göre. Merkez açıya özel saklar. */
    fun ekranHizala(k: FloatArray): FloatArray { val g = Uzay.GOZ; return floatArrayOf(k[0] - kx[g], k[1] - kx[g], k[2] - ky[g], k[3] - ky[g]) }

    private fun akisKare(t: Long, b: Bakis?, telefon: Boolean, ortam: Boolean) {
        // Hizası belirsiz ya da başkasıyla konuşulan an akışa girmez.
        if (evre != Evre.OLCUYOR || uyumBasi >= 0 || uyumIste || ortam || kume == null) { if (satirlar.isNotEmpty()) akisKes(); return }
        val u = if (b == null) -1 else if (b.gozVar) Uzay.GOZ else if (b.bas != null) Uzay.BAS else -1
        satirAni = t
        if (serbest != null) serbestZ = if (u < 0 || b == null || u == Uzay.GOZ && b.kapali >= (kume?.taban ?: Taban()).esik(b.y)) null else Kare.kur(u, b, kx, ky, vucut)
        suzgec.kare(t, b, kx, ky, vucut, u >= 0 && kume!!.konum(u, Uzay.x(u, b!!) - kx[u], Uzay.y(u, b) - ky[u]) != Konum.ICERIDE, telefon, b != null && b.gozVar && b.kapali >= (kume?.taban ?: Taban()).esik(b.y))
    }

    private fun satir(v: FloatArray, kopuk: Boolean) {
        if (kopuk) { satirlar.clear(); karar = null; kararL = Float.NaN; agKarar = null; agL = Float.NaN; ogrenciSil() }
        satirlar.addLast(v); while (satirlar.size > SATIR_EN_COK) satirlar.removeFirst()
        if (ogretim && !ileriKoptu) ileri?.satir(satirAni, v, kopuk)
        ornekSatir(v, kopuk)
        // Eğitim ve fotoğraf anları bilerek yapılan davranıştır: seyir ve arşiv onları ölçüm sanmasın.
        if (ogretim || fotoModu || yonerge != 0) seyir?.kes() else seyir?.satir(satirAni, v, kopuk, ekranda)
        serbestSatir(v, kopuk)
        if (!ogretim && !fotoModu && yonerge == 0 && serbest == null) gunluk?.invoke(satirAni, v, kopuk)
        if (davranis == null && ag == null || ++satirSayi % KARAR_ARASI != 0 || satirlar.size < Akis.PENCERE || ogretim || fotoModu) return
        val p = Bellek.duz(satirlar, satirlar.size - Akis.PENCERE)
        ag?.let { a -> val k = a.karar(p, agIsi, yer, agBaglam.takeIf { agYeri == agIsi to yer }, agGecici, agDuyu?.invoke(satirAni, agIsi, yer)); agL = if (agL.isNaN()) k.l else agL + (k.l - agL) * 0.4f; agKarar = k; agAni = satirAni }
        val m = davranis ?: return
        val k = m.karar(p)
        // Tek pencere titreyebilir. Yargı, ardışık pencerelerin üstüne kurulur.
        kararL = if (kararL.isNaN()) k.l else kararL + (k.l - kararL) * 0.4f
        if (k.ad != kararAd) { kararAd = k.ad; kararAdBasi = satirAni }
        karar = k; kararAni = satirAni
    }

    /**
     * Serbest eğitime satır ve o andaki yargılar. Duyulmamış ya da bu davranışa yabancı yöntem oy kullanmaz. Kurul'un susturduğu da
     * kullanmaz, az dinlediğinin oyu küçülür. Kurul karara katılmıyorsa bütün çarpanlar 1'dir.
     */
    private fun serbestSatir(v: FloatArray, kopuk: Boolean) {
        val s = serbest ?: return; if (ogretim || fotoModu) { s.kes(); return }
        // y[3]: kaydırma, denge ve Kurul dahil son karar. y[0]: belirtiler.
        val y = yargilar.lastOrNull()?.takeIf { satirAni - yargiAni < 3_000 }
        val f = serbestZ?.let { z -> hafiza.fotolar.takeIf { !it.bos }?.let { Serbest.fotoKaniti(it, z) } } ?: Float.NaN
        val ku = kurul; val susan = ku?.durum?.takeIf { it.pay > 0f }?.p?.sustur
        fun oy(i: Int, pay: Float, l: Float): Float { val c = ku?.carpanlar?.get(i) ?: 1f; return if (susan?.get(i) == true || pay * c <= SERBEST_PAY) Float.NaN else l * minOf(1f, c) }
        s.satir(satirAni, v, kopuk, y?.get(3) ?: Float.NaN, oy(Kurul.ESKI, 1f, y?.get(0) ?: Float.NaN), oy(Kurul.HAREKET, hareketPayi(satirAni), kararL),
            oy(Kurul.DERIN, agPayi(satirAni), agL), oy(Kurul.SEYIR, seyirPayi(satirAni), seyir?.l ?: Float.NaN), f)
    }

    /**
     * Kararın üyeleri ve önerinin payları. Öneri elle kurulmuş zincirdir: hareket modeli eski yöntemin, derin ağ ikisinin, seyir
     * üçünün, öğrenci hepsinin üstüne katılır. Paylar; sınamadaki başarı, şimdiki davranışın tanıdıklığı ve kullanıcının yanıtlarıyla değişir.
     * Kurul deneyim kazandıkça bu payları yanıtlardaki isabete göre yeniden tartar. Elde telefon, kapanan göz ve oyalayan
     * uygulama açık kanıttır ([acikKanit]): "odak" diyen üyeler, hareket modeli de içinde, kararı belirtilerin dediğinin altına kolayca
     * çekemez, kanıt tamsa hiç çekemez. Kullanıcı yanıtlarıyla o belirtiyi bağışladıysa belirtilerin sözü de küçüktür. f: bu saniyenin
     * belirtileri. Sonuç kaydırmalıdır.
     */
    private fun birlestir(eski: Float, f: FloatArray, t: Long): Float {
        val k = karar; var lh = Float.NaN
        if (k != null && t - kararAni <= 5_000) { lh = kararL
            // Uzun düşünme odaktır. Eğitimde yaşanan en uzun süre belirgin biçimde aşılınca olağan sayılmaktan çıkar.
            if (k.ad == Ad.DUSUNME) { val asim = (t - kararAdBasi) / 1000 - davranis!!.izin(k.ad); if (asim > 0) lh += (asim / 60f).coerceAtMost(3f) } }
        val wh = if (lh.isNaN()) 0f else hareketPayi(t); val wa = agPayi(t); val ws = seyirPayi(t); val wo = ogrenciPayi(t)
        val l = uyeL; l[0] = eski; l[1] = lh; l[2] = agL; l[3] = seyir?.l ?: Float.NaN; l[Kurul.OGRENCI] = ogrenciL
        val w = uyeW; val ku = kurul; if (ku != null) ku.paylar(wh, wa, ws, w, wo) else Kurul.paylar(wh, wa, ws, w, wo)
        gozSimdi = sonBakis?.takeIf { t - sonBakisAni <= 2000 }?.let { if (it.gozVar) 1f else 0f } ?: Float.NaN
        taniSimdi = agKarar?.takeIf { t - agAni < 5_000 }?.tanidik ?: ogrenciKarar?.takeIf { wo > 0f }?.tanidik ?: seyir?.takeIf { t - it.kararAni <= 10_000 }?.karar?.tanidik ?: Float.NaN
        val s = ku?.birlestir(l, w, ku.baglam(t, gozSimdi, taniSimdi)) ?: Kurul.oneri(l, w); val kanit = acikKanit(f)
        return (if (s < eski) s + (eski - s) * kanit else s) + KAYDIRMA[ayar.duyarlilik]
    }
    /** Son birleştirmenin üyeleri: ham logitler ve önerinin payları. Göz görünüyor mu, davranış ne kadar tanıdık. */
    private val uyeL = FloatArray(Kurul.UYE); private val uyeW = FloatArray(Kurul.UYE); private var gozSimdi = Float.NaN; private var taniSimdi = Float.NaN
    /** Yöntemlerin yanıtlardaki isabeti. Deneyim biriktikçe önerinin paylarını yeniden tartar. */
    var kurul: Kurul? = null
    /** Verilen anda biten 24 saniyenin zengin ölçüleri; an, iş ve açı ile sorulur. Derin ağ içindir. */
    var agDuyu: ((Long, Int, Int) -> AgDuyu?)? = null
    /** Bu saniyenin yargısı, [yargi] sırasıyla. l: son karar. Aynı saniyede önce [birlestir] çağrılmış, dalgin güncellenmiş olmalıdır. */
    private fun yargiYaz(t: Long, eski: Float, l: Float) {
        val sy = seyir?.takeIf { it.karar != null && t - it.kararAni <= 10_000 && !it.l.isNaN() }
        val y = floatArrayOf(eski, if (karar != null && t - kararAni < 5_000) kararL else Float.NaN, if (agKarar != null && t - agAni < 5_000) agL else Float.NaN, l, dalgin,
            sy?.l ?: Float.NaN, uyeL[1], uyeW[0], uyeW[1], uyeW[2], uyeW[3], gozSimdi, taniSimdi, KAYDIRMA[ayar.duyarlilik], denge, if (ogrenciKarar != null && t - ogrenciAni < 5_000) ogrenciL else Float.NaN, uyeW[Kurul.OGRENCI])
        yargilar.addLast(y); yargiAni = t; while (yargilar.size > 60) yargilar.removeFirst()
        if (yonerge == 0) serbest?.yargi(t, y, kurul?.ortam ?: -1)
        if (!ogretim && !fotoModu && yonerge == 0 && serbest == null) gunlukYargi?.invoke(t, y)
    }
    /** Üyenin son karardaki gerçek payı: Kurul'un dağılımı ve çarpanıyla, 0-1. */
    fun kararPayi(i: Int): Float { val c = kurul?.carpanlar; var t = 0f; for (j in 0 until Kurul.UYE) t += uyeW[j] * (c?.get(j) ?: 1f); return if (t > 0f) uyeW[i] * (c?.get(i) ?: 1f) / t else 0f }
    fun seyirPayi(t: Long = sonKare): Float { val s = seyir ?: return 0f; val k = s.karar ?: return 0f
        return if (t - s.kararAni > 10_000 || s.l.isNaN()) 0f else k.pay.coerceIn(0f, 0.5f) }

    /** Öğrencinin bu andaki payı, sınavını geçmediyse 0. */
    fun ogrenciPayi(t: Long = sonKare): Float { val k = ogrenciKarar; return if (k == null || t - ogrenciAni > 5_000) 0f else k.pay.coerceIn(0f, 0.85f) }

    /** Derin ağın bu andaki payı. */
    fun agPayi(t: Long = sonKare): Float { val k = agKarar; return if (k == null || t - agAni > 5_000) 0f else (k.pay * agCarpani).coerceAtMost(0.85f) }

    /**
     * Son bir dakikada her yöntemin ne dediği. Soru ekrana gelmeden hemen önce alınır, karneye ve kurula yazılır. Sıra: eski,
     * hareket, derin, son, dalgın, seyir, düşünme ayarlı hareket, önerinin dört payı, göz görünüyor mu, tanıdıklık, kaydırma, denge, öğrenci, öğrencinin payı.
     * Bir dakikadır yargı yoksa (izinli ekrana bakılıyordu, yanında biri vardı) null: eski yargı bu anın yanıtıyla eşleşmesin.
     */
    fun yargi(): FloatArray? { return if (sonKare - yargiAni > 60_000) null else Kurul.ortala(yargilar.toList()) }

    /** Etiketsiz bir an: yalnız davranışın nasıl sürdüğünü öğrenmek için. */
    fun sonPencere(gecici: Boolean = false): FloatArray? = if (evre != Evre.OLCUYOR || ogretim || fotoModu || yonerge != 0 || !saklanir && !gecici || satirlar.size < Akis.PENCERE) null else Bellek.duz(satirlar, satirlar.size - Akis.PENCERE)

    /** Sonradan sorulacak an için son satırlar, yanıtlanan anınki kadar. */
    fun anSatirlari(): List<FloatArray>? = if (evre != Evre.OLCUYOR || ogretim || fotoModu || yonerge != 0 || !saklanir || satirlar.size < Akis.PENCERE + 10) null else satirlar.takeLast(YANIT_SATIR)

    /** Kullanıcının yanıtladığı an: son bir dakikanın akışı. Alınınca boşalır. secili: modelin sorduğu an. */
    class Yanitlanan(val etiket: Int, val satirlar: List<FloatArray>)
    private var yanitlanan: Yanitlanan? = null
    fun yanitlananAl(): Yanitlanan? = yanitlanan.also { yanitlanan = null }

    /**
     * Fotoğrafla verilmiş etiket en ağır veridir: son saniyeler böyle bir kareye benziyor ve hareket modeli tersini söylüyorsa
     * söz kare modelinindir. Çalışma yerine bakan "odak" fotoğrafı buna girmez, çünkü çalışır gibi yapma da öyle görünür.
     */
    private fun hareketPayi(t: Long): Float {
        val k = karar; if (k == null || t - kararAni > 5_000) return 0f
        val f = hafiza.fotolar; if (f.bos) return k.pay
        val son = sonKareler.filter { t - it.t < 10_000 }; if (son.isEmpty()) return k.pay
        val ters = son.count { q ->
            val d = f.enYakin2(q.z, true, Ileri.GRUP2); val o = f.enYakin2(q.z, false, Ileri.GRUP2)
            minOf(d, o) < Ileri.GRUP2 && if (d < o) kararL < 0f else kararL > 0f && q.disarida
        }
        return k.pay * (1f - ters.toFloat() / son.size)
    }

    /** Hareket modelinin kaç saniyedir kararsız ya da bu davranışa yabancı olduğu. */
    var hareketBelirsizSn = 0
        private set

    /** Soru ekrana geldi: yanıt, bu ana kadarki davranışa verilecek. */
    fun soruSoruldu(t: Long) { uyariSatirlari = satirlar.toList(); uyariAni = t; hareketBelirsizSn = 0; agBelirsizSn = 0; celiskiSn = 0; seyirBelirsizSn = 0 }
    var agBelirsizSn = 0
        private set
    /** Söz hakkı olan iki üye kaç saniyedir birbirine ters konuşuyor. */
    var celiskiSn = 0
        private set
    /** Seyir kaç saniyedir kararsız ya da bu davranışa yabancı. Kişinin yanıtlarıyla eğitilmemiş ya da sözü olmayan model sayılmaz. */
    var seyirBelirsizSn = 0
        private set
    /** "Kısmen": iki yana da örnek olmaz, yalnız derin ağa ortada bir an olarak girer. */
    fun kismen() = davranisYaniti(false, true)
    /** Soruya "odaktaydım" dendi. */
    fun odaktaydi() = davranisYaniti(false)

    /** Kullanıcının yanıtı, uyarıya yol açan son bir dakikanın davranışını etiketler. */
    private fun davranisYaniti(dagilma: Boolean, kismen: Boolean = false) {
        if (evre != Evre.OLCUYOR || !saklanir) return
        // Düğmeye uzanırken geçen son saniyeler davranışa ait değildir.
        val l = uyariSatirlari?.takeIf { sonKare - uyariAni < 600_000 } ?: satirlar.toList().dropLast(20)
        uyariSatirlari = null
        if (l.size < Akis.PENCERE + 10) return
        yanitlanan = Yanitlanan(if (kismen) Etiket.KISMEN else if (dagilma) Etiket.DAGILMA else Etiket.ODAK, l.takeLast(YANIT_SATIR))
        if (kismen) return
        val a = yanitAkisi ?: Akis().also { yanitAkisi = it; yanitAkisiAni = sonKare }; val b = a.n
        l.takeLast(YANIT_SATIR).forEachIndexed { i, v -> a.ekle(v, i == 0) }
        a.araliklar.add(Akis.Aralik(b, a.n, dagilma, if (dagilma) Ad.DAGILMA else Ad.ADSIZ, true))
    }

    /** İleri eğitim karesi: hizası belli, gözü açık, yanında kimse yokken. */
    private fun ileriKare(t: Long, dt: Long, b: Bakis?, ortam: Boolean, telefon: Boolean) {
        val i = ileri ?: return
        if (evre == Evre.OLCUYOR && ogretimKotu) i.kotuIlerle(dt)
        if (evre != Evre.OLCUYOR || !ogretim || uyumBasi >= 0 || uyumIste || b == null || ortam || ileriKoptu) return
        val u = if (b.gozVar && etkin[Uzay.GOZ]) Uzay.GOZ else if (b.bas != null && !b.gozVar) Uzay.BAS else return
        if (u == Uzay.GOZ && b.kapali >= (kume?.taban ?: Taban()).esik(b.y)) return
        val z = Kare.kur(u, b, kx, ky, vucut) ?: return
        if (ogretimKotu) i.kotuKare(z)?.let { ileriResim = it.no }
        else if (!telefon) i.kare(t, z, kume?.konum(u, Uzay.x(u, b) - kx[u], Uzay.y(u, b) - ky[u]) != Konum.ICERIDE)?.let { ileriResim = it.no }
    }

    /** Kalıcı eğitime ekler. Etiketli örnek varsa kare modeli yeniden eğitilir. */
    private fun sakla(b: Blok, t: Long): Hafiza.Sonuc {
        val s = hafiza.ekle(b, oturumNo, t)
        if (hafiza.etiketVar && s == Hafiza.Sonuc.YENI) { hafiza.kareAyari = null; kareEski = true }
        return s
    }

    /** Son eğitimde öteki örneklerle çeliştiği için kullanılmayan fotoğraf etiketi sayısı. */
    var celiskili = 0
        private set

    /** Eğitim işi. Hesap uzun sürebildiği için başka bir iş parçacığında yapılabilir. */
    class KareIsi internal constructor(private val bloklar: List<Blok>, private val foto: FotoKumesi.Kesit, private val yerler: IntArray, private val ortak: List<FloatArray>, private val ayar: KareModeli.Ayar?, internal val hafiza: Hafiza, private val disarida: (FloatArray) -> Boolean) {
        internal var celiskili = 0
            private set
        var ornek = 0
            private set

        /**
         * Etiketler yüzünden model çalışmayı tanıyamaz olursa, öteki örneklerle en çok çelişen fotoğraf etiketi ayrılır ve
         * yeniden denenir. Tek bir yanlış etiket ötekilerin öğrettiğini götürmez. Fotoğraf çoksa öğrenme [FotoModeli] iledir.
         * butce: fotoğraf çokken ayar aramaya ayrılan süre, ms. dur: ısınınca arama kısa kesilir.
         */
        fun yap(butce: Long = 60_000, dur: () -> Boolean = { false }): KareModeli.Sonuc {
            val grup = foto.gruplar(); val gruplar = grup?.let { g -> HashMap<Int, Int>().also { for (i in g.indices) it[foto.no(i)] = g[i] } }
            if (maxOf(foto.dagilmaSayisi, foto.n - foto.dagilmaSayisi) > AZ_FOTO) {
                val o = hafiza.kareOrnekleri(bloklar, foto, ortak, null, disarida)
                if (o.size + foto.n > KareModeli.KOPYA_SINIR) { ornek = o.size + foto.n
                    val s = FotoModeli.egit(o, foto, grup, ayar?.takeIf { it.yol == KareModeli.Yol.FOTO }, butce, dur, disarida = disarida); celiskili = s.ayrilan
                    return s.sonuc }
            }
            var f = foto; var s: KareModeli.Sonuc
            while (true) {
                val o = hafiza.kareOrnekleri(hafiza.siraya(bloklar, f, yerler), f, ortak, gruplar, disarida); ornek = o.size
                s = KareModeli.egit(o, if (celiskili == 0) ayar?.takeIf { it.yol != KareModeli.Yol.FOTO } else null)
                if (s.model != null || celiskili >= EN_COK_CELISKI) return s
                val v = FloatArray(Kare.ADET); val e = (0 until f.n).map { i -> f.oku(i, v); f.no(i) to hafiza.celisen(v, f.dagilma(i), bloklar) }.maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first ?: return s
                f = f.haric(setOf(e)); celiskili++
            }
        }
    }

    /** Şimdiki bakış haritasının yargısı, başka iş parçacığında kullanılabilir: bu bakış çalışma yerinin dışında mı. */
    fun haritaYargisi(): ((Boolean, Float, Float) -> Boolean)? = kume?.let(::yargisi)
    private fun yargisi(k: AlanKumesi): (Boolean, Float, Float) -> Boolean = { goz, x, y -> k.konum(if (goz) Uzay.GOZ else Uzay.BAS, x, y) != Konum.ICERIDE }
    /**
     * Ölçüm başlatılmadan, kayıtlı bir eğitimin haritasının yargısı: [basla]nın o açıda ilk kurduğu haritadır. Motorun durumunu okumaz ve
     * değiştirmez, başka iş parçacığında çağrılabilir; [h] canlı hafıza değil, dosyadan okunmuş ayrı bir kopya olmalıdır. null: harita yok.
     */
    fun kayitliYargi(h: Hafiza, adlar: List<AlanAdi>, ortak: List<Alan>): ((Boolean, Float, Float) -> Boolean)? =
        if (h.bos) null else AlanKumesi(h.alanlar(adlar, gozPay, BAS_PAY) + ortak, List(2) { h.yasak(it, null) }).takeIf { it.varMi(Uzay.GOZ) || it.varMi(Uzay.BAS) }?.let(::yargisi)

    /** Yapılacak eğitim varsa verir. Sonuç kareIsle() ile geri konur. */
    fun kareIsi(): KareIsi? {
        val k = kume
        if (!kareEski || k == null) return null
        kareEski = false
        return KareIsi(hafiza.anlik(), hafiza.fotolar.kesit(), hafiza.kareYerleri(), ortakKareler, hafiza.kareAyari, hafiza) { z -> k.konum(if (Kare.gozle(z)) Uzay.GOZ else Uzay.BAS, Kare.uzayX(z), Kare.uzayY(z)) != Konum.ICERIDE }
    }

    fun kareIsle(i: KareIsi, s: KareModeli.Sonuc) {
        if (i.hafiza !== hafiza) return
        kareModeli = s.model; hafiza.kareAyari = if (i.celiskili == 0 && !kareEski) s.ayar else null; celiskili = i.celiskili; belirtiler?.ogrenilen = s.model
    }

    /** Kare modelinin beklediği: çalışma örneği daha az. */
    val kareAz: Boolean get() = hafiza.bloklar.sumOf { if (it.dagilma) 0 else it.kareler?.size ?: 0 } + hafiza.fotolar.odak < KareModeli.EN_AZ

    // ---- Fotoğraflı eğitim ----

    /** Fotoğrafı çekilen anın ölçüleri. disarida: haritanın yargısı. hukum: modelin yargısı. */
    class An(val z: FloatArray, val disarida: Boolean, val durus: FloatArray?)

    fun fotoAc(): Boolean {
        if (evre != Evre.OLCUYOR || uyumBasi >= 0 || uyumIste || ogretim || !saklanir || kume == null) return false
        fotoModu = true; egitim = null; blokSil()
        return true
    }

    fun fotoKapat() {
        if (!fotoModu) return
        fotoModu = false; belirtiler?.temizle(); pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1; dalgin = 0.05f; esikUstu = 0
    }

    /** Kısa çekimden, ötekilere en çok benzeyen kareyi seçer. Bakış sabit değilse null. Sonuç sıra numarası ve ölçüsü. */
    fun fotoSec(l: List<Bakis>): Pair<Int, An>? {
        val k = kume ?: return null
        val u = if (l.count { it.gozVar } * 2 >= l.size && etkin[0]) Uzay.GOZ else Uzay.BAS
        val q = l.indices.mapNotNull { i -> if (u == Uzay.GOZ && (!l[i].gozVar || l[i].kapali > 0.8f)) null else Kare.kur(u, l[i], kx, ky, vucut)?.let { i to it } }
        if (q.size < 3) return null
        val orta = q.map { (_, z) -> q.map { Kare.uzaklik2(it.second, z) }.sorted()[q.size / 2] }
        val n = orta.indices.minByOrNull { orta[it] }!!
        if (orta[n] > FOTO_OYNAK2) return null
        val (i, z) = q[n]
        return i to An(z, k.konum(u, Kare.uzayX(z), Kare.uzayY(z)) != Konum.ICERIDE, suDurus())
    }

    /** Programın bu ana şu anki yargısı: dağılma mı. */
    fun fotoYargi(a: An): Boolean = when (kareModeli?.hukum(a.z) ?: 0) { 1 -> true; -1 -> false; else -> a.disarida }

    /** Etiket, bugüne dek öğretilenle çelişiyor mu. Yanlışlıkla basılan düğme eğitime girmesin diye sorulur. */
    fun fotoCeliski(a: An, kotu: Boolean): Boolean {
        return hafiza.bloklar.any { b -> b.dagilma != kotu && b.kareler?.any { yakinlik2(it, 0, a.z, CELISKI2) < CELISKI2 } == true } || hafiza.fotolar.yakinVar(a.z, !kotu, CELISKI2)
    }

    /** an: çekildiği an. seri: seri çekimin numarası, tek çekimde 0. ayri: çelişiyor, karar verilene dek eğitime girmez. Dönüş: fotoğrafın numarası. */
    fun fotoEkle(a: An, kotu: Boolean, emin: Boolean, an: Long = sonKare, seri: Int = 0, ayri: Boolean = false): Int = hafiza.fotoEkle(a.z, a.durus, kotu, emin, an, seri, ayri).also { fotoDegisti() }

    /** Fotoğraf etiketleri değişti: model yeniden eğitilir. */
    fun fotoDegisti() { hafiza.kareAyari = null; if (hafiza.etiketVar) kareEski = true else kareBirak() }

    fun fotoSil(hepsi: Boolean) { if (hepsi) hafiza.fotoSil() else hafiza.fotoGeriAl(); fotoDegisti() }

    /** Vücut noktalarından çıkan duruş, ardından eklemler. Saniyede yaklaşık bir. */
    fun vucutGor(v: FloatArray, t: Long) { vucut = v; vucutAni = t; if (!fotoModu && !ogretimKotu && yonerge == 0) olasilik.gor(v.copyOf(VucutHesabi.ADET).also { it[VucutHesabi.EL] = VucutHesabi.elUzak(it[VucutHesabi.EL]) }) }

    /** "Dalmıştım": son bir buçuk dakikada çalışma alanının dışında ağırlıklı bakılan yer, dağılma yeri olarak saklanır. */
    fun daldim() {
        val k = kume ?: return
        if (evre != Evre.OLCUYOR || !saklanir || sonNoktalar.isEmpty()) return
        davranisYaniti(true)
        val son = sonNoktalar.last()[3]; val d = suDurus(); var degisti = false
        for (u in 0..1) {
            val dis = sonNoktalar.filter { it[2].toInt() == u && son - it[3] < 90 && k.konum(u, it[0], it[1]) != Konum.ICERIDE }
            if (dis.size < 40) continue
            val s = Bolge.agirlikli(FloatArray(dis.size) { dis[it][0] }, FloatArray(dis.size) { dis[it][1] }, LongArray(dis.size) { dis[it][3].toLong() * 1000 }) ?: continue
            val h = Seyrek.noktalardan(FloatArray(s.size) { dis[s[it]][0] }, FloatArray(s.size) { dis[s[it]][1] })
            sakla(Blok(Blok.Tur.KOTU, 0, if (u == Uzay.GOZ) h else null, if (u == Uzay.BAS) h else null, null, null, null, d, true, kareler = Kare.sec(sonKareler.filter { it.disarida && sonKare - it.t < 90_000 && Kare.gozle(it.z) == (u == Uzay.GOZ) }.map { it.z }, 8).ifEmpty { null }), sonKare); degisti = true
        }
        // Çalışmaya benzemeyen son kareler de kare modeline dağılma örneği olur.
        if (!degisti) hafiza.bloklar.flatMap { b -> if (b.dagilma) emptyList() else b.kareler ?: emptyList() }.let { c ->
            Kare.sec(sonKareler.filter { sonKare - it.t < 60_000 && Kare.enYakin2(c, it.z) > BENZEMEZ2 && hafiza.fotolar.enYakin2(it.z, false, BENZEMEZ2) > BENZEMEZ2 }.map { it.z }, 8).takeIf { it.size >= 3 }?.let { q ->
                sakla(Blok(Blok.Tur.KOTU, 0, null, null, null, null, null, d, true, kareler = q), sonKare)
            }
        }
        if (degisti) kumeDegis()
    }

    /** Bitmiş dağılma örneği. son: son satırının saati. */
    class DagilmaOrnegi(val akis: Akis, val son: Long)
    private var ornek: Akis? = null; private val ornekSaat = ArrayList<Long>(); private var ornekYeri = 0; private var ornekHiza = FloatArray(0); private var bitenOrnek: DagilmaOrnegi? = null
    /** Dağılma örneğinin akışı toplanıyor: başındaki kenar geçti, açı ve hiza değişmedi. */
    var ornekSuruyor = false
        private set
    /** Son biten örnek, bir kez. Kısa kaldıysa null. */
    fun ornekAl(): DagilmaOrnegi? = bitenOrnek.also { bitenOrnek = null }
    private fun ornekSatir(v: FloatArray, kopuk: Boolean) { val a = ornek ?: return; if (ogretimMs < KOTU_KENAR) return
        val h = kx + ky; if (a.n == 0) { ornekYeri = yer; ornekHiza = h; ornekSuruyor = true }
        // Dağınık bakışla yapılan hizalamaya güvenilmez: sonrası alınmaz.
        if (!ornekSuruyor || ornekYeri != 0 && yer != ornekYeri || !h.contentEquals(ornekHiza)) { ornekSuruyor = false; return }
        // Uzun örnek öteki dağılma kayıtlarını bastırmasın: ilk dakikaları yeter.
        if (a.n >= ORNEK_EN_COK) { ornekSuruyor = false; return }
        a.ekle(v, kopuk || a.n == 0); ornekSaat.add(satirAni) }
    /** Sonundaki kenar kırpılır, ileri eğitimdeki gibi birer dakikalık dilimlere ayrılır. */
    private fun ornekBitir() { val a = ornek; ornek = null; ornekSuruyor = false; bitenOrnek = null; if (a == null || a.n == 0) return
        val bitis = if (sonKare < 0) ornekSaat.last() else sonKare; a.geriAl(ornekSaat.count { bitis - it <= KOTU_KENAR }); if (a.baslar(Akis.PENCERE).isEmpty()) return
        val dilim = (60_000 / Akis.ADIM).toInt(); var b = 0
        while (b < a.n) { val s = if (a.n - b < dilim + Akis.PENCERE) a.n else b + dilim; a.araliklar.add(Akis.Aralik(b, s, true, Ad.ADIM, false)); b = s }
        bitenOrnek = DagilmaOrnegi(a, ornekSaat[a.n - 1]) }

    /** Uzun eğitim. Süreyi kullanıcı belirler. kotu: bilerek dağılınıyor, bunun için konum önceden tanınmış olmalı. */
    fun ogretimBasla(kotu: Boolean = false): Boolean {
        if (evre == Evre.KAPALI || kotu && (evre != Evre.OLCUYOR || !saklanir)) return false
        ogretimKotu = kotu; ogretimSuruyor = true; fotoModu = false
        ogretim = true; ogretimMs = 0; ogretimYeni = 0; ogretimTekrar = 0; egitim = null
        ornek = if (kotu && ileri == null) Akis() else null; ornekSaat.clear(); ornekSuruyor = false; bitenOrnek = null
        dalgin = 0.05f; dagilmaAni = -1; esikUstu = 0; blokSil()
        // Gösterilen dağılma, günün odak süresine yazılmaz.
        odakta = !kotu; if (kotu) odagiBitir(sonKare)
        if (evre == Evre.OLCEMIYOR) yenidenDene()
        return true
    }

    fun ogretimBitir() {
        if (!ogretim) return
        ogretimSuruyor = false; ornekBitir()
        // Yarım kalan örnek de bir buçuk dakikayı geçtiyse değerlendirilir.
        if (ogretimKotu) { kotuBitir(sonKare); odakta = true }
        else if (evre == Evre.OLCUYOR && blokGecerli >= 90_000) blokBitir(sonKare)
        else if (evre == Evre.OGRENIYOR && gecenMs >= EN_AZ_OGRENME) ogrenmeyiBitir()
        ogretim = false; ogretimKotu = false
        belirtiler?.temizle(); pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1; dalgin = 0.05f; blokSil()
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

    /** Harita değişir, birikmiş ölçüm korunur. */
    private fun kumeDegis() {
        val k = kumeOlustur(); kume = k
        belirtiler?.let { it.bolge = k } ?: kumeKur()
    }

    private fun kumeKur() {
        val k = kumeOlustur()
        kume = k
        belirtiler = Belirtiler(k, etkin, bakisPayi, dusunmePayi, TAMPON[ayar.duyarlilik]).also { kx.copyInto(it.kx); ky.copyInto(it.ky); it.ogrenilen = kareModeli }
    }

    private fun kaydir(u: Int, x: Float, y: Float) {
        kx[u] = x; ky[u] = y
        belirtiler?.let { it.kx[u] = x; it.ky[u] = y }
    }

    // ---- Hizanın doğrulanması ----

    /** Hizadan sonraki bakışlar, ham açı. İlk hiza kısa bir kesitten çıktığı için beş dakika boyunca üç kez denetlenir. */
    private val dogrulama = Array(2) { ArrayList<FloatArray>() }; private var dogrulaBasi = -1L; private var dogrulaAsama = 0

    private fun dogrulaBasla(t: Long) { dogrulama.forEach { it.clear() }; dogrulaBasi = t; dogrulaAsama = 0; ileri?.hizalandi() }

    private fun dogrulaKare(b: Bakis?) {
        if (dogrulaBasi < 0 || b == null) return
        val u = if (b.gozVar) Uzay.GOZ else if (b.bas != null) Uzay.BAS else return
        if (u == Uzay.GOZ && b.kapali >= (kume?.taban ?: Taban()).esik(b.y)) return
        if (dogrulama[u].size < 4_000) dogrulama[u].add(floatArrayOf(Uzay.x(u, b), Uzay.y(u, b)))
    }

    private fun dogrula(t: Long) {
        if (dogrulaBasi < 0 || t - dogrulaBasi < DOGRULA[dogrulaAsama]) return
        if (++dogrulaAsama >= DOGRULA.size) dogrulaAsama = -1
        val u = if (dogrulama[0].size >= 200 && hiza(0).isNotEmpty()) 0 else if (dogrulama[1].size >= 80 && hiza(1).isNotEmpty()) 1 else -1
        if (u >= 0 && gecici.isEmpty()) {
            val l = dogrulama[u]; val x = FloatArray(l.size) { l[it][0] }; val y = FloatArray(l.size) { l[it][1] }
            val su = Hizalama.bul(hiza(u), x, y, kx[u], ky[u], 1, 1); val en = Hizalama.bul(hiza(u), x, y, 0f, 0f, 14, 8)
            // İlk saniyelerdeki bir bakış, yanlış kamera açısını da tanıtmış olabilir.
            val oteki = if (en.uyum >= 0.75f || ogretim) null else yerler.filter { it.konum != konumNo }.map { it to yerPuani(it, u, x, y) }.maxByOrNull { it.second }
            if (oteki != null && oteki.second >= 0.6f && oteki.second > en.uyum + 0.15f) {
                val hx = cevir(u, 0, x, oteki.first.esleme); val hy = cevir(u, 1, y, oteki.first.esleme)
                oturumBloklari.clear(); blokSil(); yereGec(oteki.first); gecici = emptyList()
                val h = Hizalama.bul(hiza(u), hx, hy, 0f, 0f, 14, 8)
                kx.fill(0f); ky.fill(0f); etkin.fill(true); kumeKur(); kaydir(u, h.x, h.y)
                if (u == Uzay.GOZ) kaydir(1, h.x * Uzay.BAS_X, h.y * Uzay.BAS_Y) else kaydir(0, h.x / Uzay.BAS_X, h.y / Uzay.BAS_Y)
                etkin[1 - u] = kume!!.varMi(1 - u)
                pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1; dalgin = 0.05f; esikUstu = 0
                uzun.forEach { it.clear() }; sonNoktalar.clear(); sonKareler.clear(); hizalamaSn = 0
                if (!odakta) { odakta = true; dagilmaAni = -1; odakBasi = t }
                bildir(Olay.Tanidi(oteki.first.ad, true))
            } else if (en.uyum >= 0.6f && en.uyum > su.uyum + 0.1f) {
                // İlk hiza yanlışmış. O hizayla ölçülen saniyeler de geçersizdir.
                val dx = en.x - kx[u]; val dy = en.y - ky[u]
                hafiza.duruslar.removeAll { it.n == 1 && abs(it.kay[u * 2] - kx[u]) < 1f && abs(it.kay[u * 2 + 1] - ky[u]) < 1f }
                kaydir(u, en.x, en.y)
                if (u == Uzay.GOZ) kaydir(1, kx[1] + dx * Uzay.BAS_X, ky[1] + dy * Uzay.BAS_Y) else kaydir(0, kx[0] + dx / Uzay.BAS_X, ky[0] + dy / Uzay.BAS_Y)
                belirtiler?.temizle(); pencere.clear(); kotuler.clear(); puan = -1; anlikPuan = -1; dalgin = 0.05f; esikUstu = 0
                uzun.forEach { it.clear() }; sonNoktalar.clear(); sonKareler.clear(); blokSil(); hizalamaSn = 0
                if (!odakta) { odakta = true; dagilmaAni = -1; odakBasi = t }
                // O hizayla alınan örneklerin karesi kaydırılır, haritası kaydırılamadığı için yanıt örnekleri atılır.
                ileri?.kaydir(u, dx, dy); akisKes()
                val yeni = hafiza.bloklar.filter { it.son >= dogrulaBasi && it.tur != Blok.Tur.CALISMA && it.tur != Blok.Tur.OLCUM && !it.ileri }
                if (hafiza.fotolar.kaydir(dogrulaBasi, u, dx, dy) || yeni.isNotEmpty()) {
                    hafiza.bloklar.removeAll { b -> yeni.any { it === b } }
                    hafiza.kareAyari = null; if (hafiza.etiketVar) kareEski = true else kareBirak()
                    kaliciYenile(); kumeDegis()
                }
            }
        }
        if (dogrulaAsama < 0) { dogrulaBasi = -1; dikeyKaydi = false; dogrulama.forEach { it.clear() } }
    }

    /**
     * Tablet yükseltilince ya da alçaltılınca bakışın dikeyde kaydığı derece, yoksa null. Dikey arama olağanda 16 derecedir.
     * Yüzün karedeki yeri dikeyde değiştiyse 28 dereceye kadar da bakılır. Uzak hiza ancak göz ve baş ayrı ayrı aynı kaymayı
     * gösteriyorsa ve bu, yüzün kayma yönüyle miktarına uyuyorsa alınır: tablet yükselince yüz karede iner, bakış da o kadar
     * yukarı kayar. Duvara ya da kucağa dalan kişinin bakışı böyle çalışma sayılmaz.
     */
    private fun uzakHiza(x: Array<FloatArray>, y: Array<FloatArray>): Array<Hizalama.Sonuc>? {
        if (!dikeyKaydi || (0..1).any { hiza(it).isEmpty() || x[it].size < 100 }) return null
        // Yükselen tablet yana kaymaz, yatayda yalnız şimdiki hizanın çevresine bakılır.
        val r = Array(2) { Hizalama.bul(hiza(it), x[it], y[it], kx[it], 0f, 4, 14) }
        val g = r[Uzay.GOZ].y - ky[Uzay.GOZ]; val b = (r[Uzay.BAS].y - ky[Uzay.BAS]) / Uzay.BAS_Y
        return r.takeIf { q -> q.all { it.uyum >= UZAK_UYUM } && abs(g - b) <= 5f && g / dikeyAci in 0.5f..1.4f }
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


    private fun uyumBasla(t: Long, zorunlu: Boolean) {
        durus[durusKaynak]?.let { r -> durusOrta()?.let { m -> dikeyBak(r, m) } }
        uyumGovde = !zorunlu && govdeDegisti(); uyumOnce = dalgin
        uyumBasi = t; uyumDenetim = t + if (hafiza.duruslar.isEmpty()) UYUM_ILK else 12_000L; uyumZorunlu = zorunlu; uyumTelefon = 0; uyumIste = false
        uyumOrnek.forEach { it.clear() }
    }

    private fun dikeyBak(r: FloatArray, m: FloatArray) {
        if (r[2] <= 0f || abs(m[1] - r[1]) / r[2] <= DIKEY_KAYMA) return
        dikeyKaydi = true; dikeyAci = kotlin.math.atan((m[1] - r[1]) * KARE_EN) * 57.29578f
    }

    private fun uyumBitir(t: Long) {
        uyumBasi = -1; sonUyum = t; uyumOrnek.forEach { it.clear() }; uzun.forEach { it.clear() }; hizalamaSn = 0
        dogrulaBasla(t)
        durus.fill(null); durus[durusKaynak] = durusOrta()
        if (sonGovde.size >= 5) govde = sonGovde.sorted()[sonGovde.size / 2]
        belirtiler?.temizle()
    }

    private fun uyumSaniye(t: Long, oyalanma: Boolean) {
        dalgin = 0.05f + (dalgin - 0.05f) * 0.97f
        if (oyalanma && ++uyumTelefon > 10) { uyumBitir(t); dalgin = max(dalgin, uyumOnce); return }
        if (t < uyumDenetim) return
        durusSec(suDurus())
        val k = kume!!
        fun xs(u: Int) = FloatArray(uyumOrnek[u].size) { uyumOrnek[u][it][0] }
        fun ys(u: Int) = FloatArray(uyumOrnek[u].size) { uyumOrnek[u][it][1] }
        if (t - uyumBasi < UYUM_ILK) {
            // Bu oturuş daha önce görüldüyse kayması bellidir. Kısa bir doğrulama yeter.
            uyumDenetim = minOf(t + 8_000, uyumBasi + UYUM_ILK)
            val m = durusOrta() ?: return
            val d = hafiza.durusBul(m[0], m[1], m[2], if (sonGovde.size >= 5) sonGovde.sorted()[sonGovde.size / 2] else Float.NaN) ?: return
            val v = if (uyumOrnek[0].size >= 40 && hiza(0).isNotEmpty()) 0 else if (uyumOrnek[1].size >= 25 && hiza(1).isNotEmpty()) 1 else return
            val q = Hizalama.bul(hiza(v), xs(v), ys(v), d.kay[v * 2], d.kay[v * 2 + 1], 2, 2)
            if (q.uyum < 0.66f) return
            for (w in 0..1) kaydir(w, d.kay[w * 2] + if (w == v) q.x - d.kay[w * 2] else 0f, d.kay[w * 2 + 1] + if (w == v) q.y - d.kay[w * 2 + 1] else 0f)
            etkin[v] = true; oynatildi = false
            uyumBitir(t)
            return
        }
        uyumDenetim = t + 15_000
        val yeter = BooleanArray(2) { uyumOrnek[it].size >= (if (it == Uzay.GOZ) 100 else 40) }
        // Veri azken yüksek örtüşme istenir, süre uzadıkça eşik iner.
        val esik = UYUM_ESIGI + 0.13f * ((UYUM_ILK * 2 - (t - uyumBasi)).toFloat() / UYUM_ILK).coerceIn(0f, 1f)
        val r = Array(2) { u -> if (yeter[u] && hiza(u).isNotEmpty()) Hizalama.bul(hiza(u), xs(u), ys(u), kx[u], ky[u]) else null }
        if (r[Uzay.GOZ]?.let { it.uyum < esik } == true) uzakHiza(Array(2) { xs(it) }, Array(2) { ys(it) })?.let { q -> for (v in 0..1) r[v] = q[v] }
        // Göz ölçülebiliyorsa söz onundur. Göz uymuyorken başın uyması rastlantı olabilir.
        val u = (if (r[Uzay.GOZ] != null) 0..0 else 0..1).firstOrNull { r[it] != null && r[it]!!.uyum >= esik }
        if (u != null) {
            val dx = r[u]!!.x - kx[u]; val dy = r[u]!!.y - ky[u]
            kaydir(u, r[u]!!.x, r[u]!!.y); etkin[u] = true
            // Öteki uzay ölçüldüyse kendi hizasını, ölçülmediyse aynı açı kadar kaymayı alır.
            val o = 1 - u
            if (r[o] != null && r[o]!!.uyum >= esik) { kaydir(o, r[o]!!.x, r[o]!!.y); etkin[o] = true }
            else if (u == Uzay.GOZ) kaydir(o, kx[o] + dx * Uzay.BAS_X, ky[o] + dy * Uzay.BAS_Y)
            else kaydir(o, kx[o] + dx / Uzay.BAS_X, ky[o] + dy / Uzay.BAS_Y)
            oynatildi = false
            uyumBitir(t); durusSakla()
            if (abs(dx) + abs(dy) >= 4f) bildir(Olay.Uyum)
            return
        }
        if (t - uyumBasi < UYUM_ILK * 2) return
        // Belki tablet, daha önce öğrenilmiş başka bir açıya alındı.
        val w = if (yeter[Uzay.GOZ]) Uzay.GOZ else if (yeter[Uzay.BAS]) Uzay.BAS else -1
        if (w >= 0 && yerler.size > 1) {
            if (sonGovde.size >= 5) govde = sonGovde.sorted()[sonGovde.size / 2]
            val wx = xs(w); val wy = ys(w)
            val e = yerler.filter { it.konum != konumNo }.map { it to yerPuani(it, w, wx, wy) }.maxByOrNull { it.second }
            if (e != null && e.second >= UYUM_ESIGI) {
                val hx = cevir(w, 0, wx, e.first.esleme); val hy = cevir(w, 1, wy, e.first.esleme)
                yereGec(e.first); kuyruk.clear(); gecici = emptyList()
                val h = Hizalama.bul(hiza(w), hx, hy, 0f, 0f, 14, 8)
                kx.fill(0f); ky.fill(0f); etkin.fill(true); oynatildi = false; oturumBloklari.clear()
                kumeKur(); kaydir(w, h.x, h.y); etkin[1 - w] = kume!!.varMi(1 - w)
                uyumBitir(t)
                bildir(Olay.Uyum)
                return
            }
        }
        if (t - uyumBasi < UYUM_SON) return
        // Tablet yerinden oynatıldı ve görüntü hiçbir bilinen açıya uymuyor. Bu açı baştan öğrenilir.
        if (oynatildi) { oynatildi = false; yeniAci = true; uyumBasi = -1; ogrenmeyeBasla(Ogrenme.TAZELE); bildir(Olay.YeniAci); return }
        // Bilinen alanlara oturmadı. Bakış derli topluysa yeni bir çalışma yeridir.
        val v = if (yeter[Uzay.GOZ] && etkin[Uzay.GOZ]) Uzay.GOZ else if (yeter[Uzay.BAS]) Uzay.BAS else -1
        if (v >= 0) {
            val sx = xs(v).also { it.sort() }; val sy = ys(v).also { it.sort() }
            val mx = sx[sx.size / 2] - kx[v]; val my = sy[sy.size / 2] - ky[v]
            val yayX = sx[(sx.size * 0.8f).toInt()] - sx[(sx.size * 0.2f).toInt()]
            val yayY = sy[(sy.size * 0.8f).toInt()] - sy[(sy.size * 0.2f).toInt()]
            val derli = sqrt(yayX * yayX + yayY * yayY) < max(14f, k.taban.dagilma * 3f)
            val yakin = uyumZorunlu || uyumGovde || hiza(v).isEmpty() || hiza(v).minOf { it.uzaklik(mx, my) } < (if (v == Uzay.GOZ) 25f else 14f)
            if (derli && yakin && gecici.size < 2) {
                val b = arrayOfNulls<Bolge>(2)
                for (q in 0..1) if (yeter[q]) b[q] = Bolge.kur(FloatArray(uyumOrnek[q].size) { uyumOrnek[q][it][0] - kx[q] }, FloatArray(uyumOrnek[q].size) { uyumOrnek[q][it][1] - ky[q] }, if (q == Uzay.GOZ) PAY[ayar.duyarlilik] else BAS_PAY)
                if (b[v] != null) {
                    gecici = gecici + Alan(-1 - gecici.size, "", b[0], b[1], k.taban)
                    geciciYerlesim = esleme == null && (uyumZorunlu || uyumGovde)
                    etkin[v] = true
                    kumeKur()
                    uyumBitir(t)
                    bildir(Olay.YeniYer)
                    return
                }
            }
        }
        // Yeni bir oturuş değilmiş. Aradan önceki dalgınlık kuşkusu silinmez.
        uyumBitir(t); dalgin = max(dalgin, uyumOnce)
    }

    /** Oturuş dakikalar içinde yavaşça kayar. Odaktayken 5 dakikada bir sessizce düzeltilir. */
    private fun sessizHizala() {
        if (++hizalamaSn < 300 || dalgin > 0.2f) return
        hizalamaSn = 0
        for (u in 0..1) {
            val l = uzun[u]
            if (l.size < 200 || !etkin[u] || hiza(u).isEmpty()) continue
            val r = Hizalama.bul(hiza(u), FloatArray(l.size) { l[it][0] }, FloatArray(l.size) { l[it][1] }, kx[u], ky[u], 2, 2)
            if (r.uyum > 0.6f) kaydir(u, kx[u] + (r.x - kx[u]) * 0.5f, ky[u] + (r.y - ky[u]) * 0.5f)
        }
    }

    // ---- Saniyelik karar ----

    private fun saniye(t: Long, yuzVar: Boolean, telefon: Boolean, ortam: Boolean, uygulama: Boolean) {
        if (dkBasi < 0) dkBasi = t
        if (olasilik.saniye(t, oturumNo, odakta && dalgin < 0.5f && yonerge == 0) && !ogretim && yonerge == 0) bildir(Olay.NadirDurus)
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

        if (!fotoModu && !ogretimKotu && yonerge == 0) dogrula(t)

        // Uzun eğitimde kullanıcı düzgün çalıştığını söylemiştir. Yargılanmaz, yalnız örnek toplanır.
        if (ogretim) { d.saniyeAtla(); if (!ogretimKotu) dkOdak++; return }
        // Fotoğraf çekilirken kişi bilerek başka yere bakar.
        if (fotoModu) { d.saniyeAtla(); if (odakta) dkOdak++; return }

        if (yonerge != 0) { yonergeSaniye(t, d, telefon, uygulama); return }

        // Yanına biri geldi. Ona bakmak çevreye verilen olağan bir tepkidir.
        if (ortam) ortamBos = 0 else if (++ortamBos > 60) ortamSn = 0
        if (ortam && odakta && ortamSn < ORTAM_SINIR && (d.konum != Konum.ICERIDE || !yuzVar)) {
            ortamSn++
            d.saniyeAtla()
            dkOdak++
            return
        }

        // Çalışma yerinin dışında ama izinli ekrana (Çınar ya da izinli uygulama) bakıyor: dağılma sayılmaz.
        if (ekranSn >= 2 && !telefon && !uygulama && d.konum != Konum.ICERIDE) {
            d.saniyeAtla()
            dalgin = 0.05f + (dalgin - 0.05f) * 0.97f
            if (odakta) dkOdak++
            return
        }

        val m = durusOrta()
        if (m != null) {
            val r = durus[durusKaynak]
            if (r == null) durus[durusKaynak] = m
            else {
                // Tablet dönmeden kaydırıldı ya da yükseltildi: hareket algılayıcısı bunu görmez, bakış da haritanın içinde kalabilir.
                // Yüzün karedeki yeri kalıcı biçimde değiştiyse hiza yeniden denetlenir. Ölçüm durmaz, daha iyi oturan hiza yoksa hiçbir şey değişmez.
                kaymaSn = if (r[2] > 0f && m[2] > 0f && (max(abs(m[0] - r[0]), abs(m[1] - r[1])) / r[2] > 0.5f || abs(ln(m[2] / r[2])) > 0.12f)) kaymaSn + 1 else 0
                if (kaymaSn >= 8) dikeyBak(r, m)
                if (kaymaSn == 8 && dogrulaBasi < 0 && gecici.isEmpty() && t - sonKayma > 120_000) { sonKayma = t; dogrulaBasla(t) }
            }
            if (r != null && d.konum == Konum.ICERIDE && dalgin < 0.3f) {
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
        val eski = model.puan(f) + olasilik.katki()
        val l = birlestir(eski, f, t) + dengePayi
        hareketBelirsizSn = karar?.let { k -> if (t - kararAni < 5_000 && (k.pay < davranis!!.sonuc.guc * 0.4f || abs(kararL) < 0.6f)) hareketBelirsizSn + 1 else 0 } ?: 0
        // Ağın tanımadığı ya da üç ağın ayrı düştüğü an en öğretici sorudur. Sözü olan öğrencide de öyledir; onun açıkça tersini söylediği karar da sorulur.
        fun belirsiz(k: AgModeli.Karar) = k.tanidik < 0.35f || k.uyum < 0.5f
        agBelirsizSn = if (agKarar?.let { t - agAni < 5_000 && belirsiz(it) } == true || ogrenciKarar?.let { ogrenciPayi(t) > 0f && (belirsiz(it) || abs(ogrenciL) > 1f && (ogrenciL > 0f) != (l > 0f)) } == true) agBelirsizSn + 1 else 0
        seyirBelirsizSn = if (seyir?.let { s -> t - s.kararAni <= 10_000 && s.model?.sonuc?.let { !it.onEgitim && it.guc > 0f } == true && s.karar?.let { it.tanidik < 0.35f || it.belirsizlik > 0.5f } == true } == true) seyirBelirsizSn + 1 else 0
        // Çalışır gibi yapıp dağılmada bakış işin üstündedir. Hareket modeli dağılma diyorsa bakışın yeri tek başına bağışlatmaz.
        // Kurulun az dinlediği üye bakışı tek başına geçersiz kılamaz.
        val c = kurul?.carpanlar
        val hareketKotu = hareketPayi(t) * (c?.get(1) ?: 1f) > 0.3f && kararL > 0.5f || agPayi(t) * (c?.get(2) ?: 1f) > 0.3f && agL > 0.8f || seyirPayi(t) * (c?.get(3) ?: 1f) > 0.3f && seyir!!.l > 0.8f || ogrenciPayi(t) * (c?.get(Kurul.OGRENCI) ?: 1f) > 0.3f && ogrenciL > 0.8f

        // Gizli Markov süzgeci: önce olağan geçiş, sonra belirtinin ağırlığı.
        val beklenen = dalgin * (1 - DONUS) + (1 - dalgin) * DALMA
        // Bakış işe döndü ve kaldı: geçmişteki kısa kayma hemen bağışlanır.
        icerideSn = if (yuzVar && d.konum == Konum.ICERIDE) icerideSn + 1 else 0
        val dondu = !hareketKotu && icerideSn >= 8 && f[5] < 0.8f && f[7] < 0.3f && f[10] < 0.3f
        dalgin = OdakModeli.sigmoid(OdakModeli.logit(beklenen) + l * YUMUSATMA - if (dondu) 0.25f else 0f)
        yargiYaz(t, eski, l)
        celiskiSn = if (Kurul.celiski(yargilar.last(), c)) celiskiSn + 1 else 0
        anlikPuan = (100 * (1 - 0.55f * dalgin - 0.45f * OdakModeli.sigmoid(l))).roundToInt().coerceIn(0, 100)
        dkTop += anlikPuan; dkN++
        pencere.addLast(anlikPuan); while (pencere.size > PENCERE) pencere.removeFirst()
        kotuler.addLast(dalgin > 0.5f && !dondu); while (kotuler.size > PENCERE) kotuler.removeFirst()
        puan = (pencere.sum().toFloat() / pencere.size).roundToInt()

        if (gecici.isEmpty()) sessizHizala()

        if (dalgin > 0.5f) { if (yukselisAni < 0) yukselisAni = t } else yukselisAni = -1
        if (odakta) {
            esikUstu = if (dalgin > 0.7f) esikUstu + 1 else 0
            // Kısa dalmalar tek başına yetmez. Son 5 dakikada biriken dalgın süreye bakılır.
            if (esikUstu >= 6 && kotuler.count { it } >= sabirSn) {
                if (beklenenAlan()) return
                odakta = false; esikAlti = 0
                dagilmaAni = if (yukselisAni >= 0) yukselisAni else t
                odagiBitir(dagilmaAni)
                uyariSatirlari = satirlar.toList(); uyariAni = t
                bildir(Olay.Dagildi(if (hareketKotu && f.max() < 0.5f) Neden.HAREKET else nedenBul(f, d), f))
            }
        } else {
            esikAlti = if (dalgin < 0.35f) esikAlti + 1 else 0
            if (esikAlti >= 3) {
                odakta = true; esikUstu = 0; kotuler.clear()
                bildir(Olay.Toparlandi(t - dagilmaAni))
                dagilmaAni = -1; odakBasi = t
            }
        }
        if (odakta) dkOdak++ else dkNeden[(if (hareketKotu && f.max() < 0.5f) Neden.HAREKET else nedenBul(f, d)).ordinal]++

        yorgunSn = if (f[5] > 1.2f) yorgunSn + 1 else 0
        if (yorgunSn == 45) bildir(Olay.Yorgun)
        val b = sonBakis
        if (ayar.yakinlik && tb.boyut > 0 && b != null && b.gozVar && tb.basPay < 0.5f) {
            yakinSn = if (b.boyut > tb.boyut * 1.35f) yakinSn + 1 else 0
            if (yakinSn == 60) bildir(Olay.Yakin)
        }
    }

    /** Yönerge sırasında: yöntemlerin ham yargısı hesaplanır, karar durur. */
    private fun yonergeSaniye(t: Long, d: Belirtiler, telefon: Boolean, uygulama: Boolean) {
        if (yonerge == 1) dkOdak++
        d.saniyeBitir(telefon, uygulama)
        if (d.doluluk < 15) return
        val f = Belirtiler.olcekle(d.ham(), kume!!.taban, ayar.telefon); val eski = model.puan(f) + olasilik.katki()
        yargiYaz(t, eski, birlestir(eski, f, t) + dengePayi)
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
        const val BLOK_MS = 300_000L                    // bir eğitim örneğinin süresi
        const val BLOK_KOTU_MS = 60_000L                // bir dağılma örneğinin süresi
        const val KOTU_KENAR = 4_000L                   // dağılma örneğinin başından ve sonundan atılan süre
        const val ORNEK_EN_COK = (5 * 60_000L / Akis.ADIM).toInt() // dağılma örneğinden alınan en çok satır
        const val KARE_SAYISI = 40                      // bir örnekten kare modeline giden en çok kare
        const val BENZEMEZ2 = 2.5f                      // çalışma karelerinden bu kadar uzak kare, başka bir hâldir
        const val BAKIM_ARASI = 20 * 60_000L            // ilk dakikalardan sonra örnek alma aralığı
        val DOGRULA = longArrayOf(90_000L, 180_000L, 300_000L)
        const val TANI_ILK = 30_000L; const val TANI_SON = 150_000L
        const val EGITIM_SN = 120
        val TAMPON = floatArrayOf(70f, 45f, 30f)        // dikkat tamponunun boşalma süresi, saniye
        val KAYDIRMA = floatArrayOf(-0.7f, 0f, 0.5f)
        /**
         * Açık kanıtın kararı belirtilerin dediğine ne kadar bağladığı. 0: kanıt yok. Telefon ya da oyalayan uygulama son 20 saniyenin
         * yarısını, kapanan göz olağanı belirgin aşınca 0,75'ten başlar; belirti en üste çıkınca 1'dir. f: [Belirtiler.olcekle].
         */
        fun acikKanit(f: FloatArray): Float { val g = maxOf(f[7] - 1f, f[10] - 1f, (f[5] - 1.2f) / 0.8f); return if (g <= 0f) 0f else 0.75f + 0.25f * g.coerceAtMost(1f) }
        val SABIR = intArrayOf(110, 60, 40)             // uyarıdan önce son 5 dakikada birikmesi gereken dalgın saniye
        const val PENCERE = 300
        const val DALMA = 1f / 480f                     // saniyede odaktan dalgınlığa olağan geçiş
        const val DONUS = 1f / 45f                      // saniyede dalgınlıktan odağa olağan geçiş
        const val YUMUSATMA = 0.14f
        const val SATIR_EN_COK = 900; const val KARAR_ARASI = 10; const val YANIT_SATIR = 300
        const val SERBEST_PAY = 0.05f                   // serbest eğitimde oy kullanmak için en az pay
        const val AZ_FOTO = 150                         // bir türde bu kadar fotoğrafa dek kare modeli hep destek vektör makinesidir
        const val EN_COK_CELISKI = 5                    // eğitimden ayrılabilecek en çok çelişkili fotoğraf etiketi
        const val CELISKI2 = 4.5f                       // ters etiketli bir kareye bundan yakın fotoğrafta onay istenir
        const val FOTO_OYNAK2 = 4f                      // çekim sırasında bakış bundan çok oynadıysa kare kullanılmaz
        const val EN_AZ_OGRENME = 120_000L
        const val UYUM_ILK = 45_000L; const val UYUM_SON = 150_000L; const val UYUM_ARASI = 180_000L
        const val UYUM_ESIGI = 0.55f
        const val DIKEY_KAYMA = 1.2f                    // yüzün dikeyde yer değiştirmesi, iki göz arası biriminde
        const val KARE_EN = 1.4f                        // karenin genişliği / uzaklık: 70 derece görüş açısı
        const val UZAK_UYUM = 0.9f                     // 16 dereceden uzak hiza için istenen örtüşme
        const val ORTAM_SINIR = 240                     // yanındakine bakma payı, saniye
        const val EKRAN_PAY = 2f                        // izinli ekranın kenar payı, derece
    }
}

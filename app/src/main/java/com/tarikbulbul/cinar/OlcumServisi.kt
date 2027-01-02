package com.tarikbulbul.cinar

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.Image
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.Bas
import com.tarikbulbul.cinar.cekirdek.BasSuzgeci
import com.tarikbulbul.cinar.cekirdek.Durum
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.DuyuKurucu
import com.tarikbulbul.cinar.cekirdek.DuyuTempo
import com.tarikbulbul.cinar.cekirdek.El
import com.tarikbulbul.cinar.cekirdek.ElOlcusu
import com.tarikbulbul.cinar.cekirdek.GovdeEkseni
import com.tarikbulbul.cinar.cekirdek.GovdeYeri
import com.tarikbulbul.cinar.cekirdek.KisiSecici
import com.tarikbulbul.cinar.cekirdek.Kimilti
import com.tarikbulbul.cinar.cekirdek.Kutu
import com.tarikbulbul.cinar.cekirdek.SabitKesit
import com.tarikbulbul.cinar.cekirdek.Tempo
import com.tarikbulbul.cinar.cekirdek.elKesiti
import com.tarikbulbul.cinar.cekirdek.nesnePuani
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Ölçümü yürüten ön plan servisi. Uygulama kapalıyken ve başka uygulama açıkken de çalışır.
 * Android kuralı: Kamera servisi yalnızca uygulama ekrandayken başlatılabilir.
 */
class OlcumServisi : Service(), Merkez.Dinleyici {
    private lateinit var is_: HandlerThread
    private lateinit var isci: Handler
    /** Derin çalışmanın kendi iş parçacığı. Perde, yapay zekâ meşgulken de hemen iner. */
    private lateinit var derinIs: HandlerThread
    private lateinit var derinIsci: Handler
    private lateinit var derinAcik: AcikUygulama
    /** Ekranda ne açık: izinli ekrana bakmak dağılma sayılmaz. Derin çalışmanınkiyle aynı nesne değildir, ayrı iş parçacığındadır. */
    private lateinit var ekranAcik: AcikUygulama
    private val ana = Handler(Looper.getMainLooper())
    private lateinit var kamera: Kamera
    private lateinit var algi: Algilayici
    private lateinit var ses: Ses
    private lateinit var bildirim: Bildirim
    private lateinit var yuzen: YuzenGosterge
    private lateinit var sessizlik: Sessizlik
    private lateinit var uygulamalar: AcikUygulama
    private lateinit var derinUyg: DerinUygulamalar
    private lateinit var derinPencere: DerinPencere
    private lateinit var ortam: OrtamSesi
    @Volatile private var derinSayac = 0
    @Volatile private var kulaklikCikti = 0L         // 0: çıkmadı
    private var sonNo = 0
    private var kilit: PowerManager.WakeLock? = null

    private val kesici = KareKesici()
    private val secici = KisiSecici()
    private var kisiResmi: Bitmap? = null
    private val yuzResmi: Bitmap by lazy { Bitmap.createBitmap(YUZ_KENAR, YUZ_KENAR, Bitmap.Config.ARGB_8888) }

    private val vucutResmi: Bitmap by lazy { Bitmap.createBitmap(VUCUT_KENAR, VUCUT_KENAR, Bitmap.Config.ARGB_8888) }

    private var sonKisi = 0L; private var sonYuz = 0L; private var sonYuzGorulme = -100_000L
    // Göz seçilemediğinde baş yönü devreye girer.
    private var sonGoz = -100_000L; private var sonBas = 0L; private var sonBasGorulme = -100_000L
    private var bas: Bas? = null
    private val basSuzgeci = BasSuzgeci()
    private var ortamSayac = 0
    private var tersSayac = 0
    @Volatile private var oyalayan = false
    @Volatile private var ekranIzinli = false
    @Volatile private var sicak = false
    private var kutu: Kutu? = null
    private var sonInsan = 0L                        // kişinin son görüldüğü an
    private var telefonSayac = 0
    private var karanlik = 0L                       // karelerin simsiyah gelmeye başladığı an
    private var gozOrani = 0f                       // son karelerin kaçında göz seçildi
    private var yuzArasi = 125L; private var ortalamaMs = 40f
    private var hata = 0; private var kimseYok = 0
    private var bolge: FloatArray? = null            // yüz kesiti: merkez x, merkez y, kenar (piksel)
    @Volatile private var basladi = false
    // Geniş algı (Duyu). Yalnız işçide kullanılır; alıcı yoksa ek ağlar hiç çalışmaz.
    private val duyu = DuyuKurucu({ t -> System.currentTimeMillis() - (SystemClock.uptimeMillis() - t) }) { s -> try { duyuAlici?.duyu(s) } catch (e: Exception) { Log.e(ETIKET, "duyu", e) } }
    private val tempo = DuyuTempo()
    private val vucutKesidi = SabitKesit(0.1f, 0.2f, 3_000); private val elKesidi = SabitKesit(0.15f, 0.3f, 700)
    private val elResmi: Bitmap by lazy { Bitmap.createBitmap(EL_KENAR, EL_KENAR, Bitmap.Config.ARGB_8888) }
    private var yukari = GovdeEkseni.yukari(25f)     // yukarının kameraya göre yönü
    private var govdeYeri: GovdeYeri? = null; private var govdeAni = -100_000L
    private var sonEller: List<El> = emptyList(); private var elAni = -100_000L
    private var vucutAni = -100_000L                 // vucutResmi'nin çekildiği an
    private var yuzAgi = -100_000L                   // yüz ağının son çalıştığı an, ek kareler dahil
    private var yogun = false                        // ileri eğitim kaydı sürüyor
    private val duyuAcik get() = duyuAlici != null && Merkez.ayar.dikkat && Merkez.duyuGerek
    private var sayac = 0

    override fun onBind(intent: Intent?): IBinder? = null

    /** İşçideki tek bir hata bütün uygulamayı, dolayısıyla süren ölçümü kapatmasın. */
    private class Guvenli(l: Looper) : Handler(l) {
        override fun dispatchMessage(m: Message) {
            try { super.dispatchMessage(m) } catch (e: Exception) { Log.e(ETIKET, "işçi", e) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Merkez.kur(this)
        is_ = HandlerThread("olcum").also { it.start() }
        isci = Guvenli(is_.looper)
        derinIs = HandlerThread("derin").also { it.start() }
        derinIsci = Guvenli(derinIs.looper)
        derinAcik = AcikUygulama(this)
        ekranAcik = AcikUygulama(this)
        algi = Algilayici(this)
        ses = Ses(this)
        bildirim = Bildirim(this)
        yuzen = YuzenGosterge(this)
        sessizlik = Sessizlik(this)
        uygulamalar = AcikUygulama(this)
        derinUyg = DerinUygulamalar(this)
        derinPencere = DerinPencere(this, derinUyg)
        ortam = OrtamSesi(this)
        registerReceiver(kulaklikAlici, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        kamera = Kamera(this, isci, ::kareGeldi) { Merkez.sorun = it }
        // En son: ekran bu sırada başka iş parçacığından haber yollayabilir, hepsi hazır olmalı.
        Merkez.dinleyici = this
    }

    /** Kulaklık çıkınca ortam sesi hoparlörden sürmez. Kulaklık dönünce ya da ses yeniden seçilince açılır. */
    private val kulaklikAlici = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { kulaklikCikti = SystemClock.elapsedRealtime(); susturulan = Merkez.ayar.ortam to Merkez.ayar.ortamDuzeyi }
    }
    @Volatile private var susturulan: Pair<String, Float>? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        sonNo = startId
        Log.i(ETIKET, "komut ${intent?.action}, durum ${Merkez.durum}, sürüyor $basladi")
        when (intent?.action) {
            BASLAT, BASLAT_SON -> baslat(intent.action == BASLAT_SON)
            DURAKLAT -> { Merkez.duraklat(); isci.post { kamera.kapat() }; birakKilit() }
            DEVAM -> { Merkez.devam(); kilitle(); isci.post { secici.sifirla(); duyu.sifirla(); sonInsan = SystemClock.uptimeMillis(); kamerayiAc() } }
            DURDUR -> {
                // Modeller yüklenirken durdurulursa ölçüm daha başlamamıştır, komut yine de geçerlidir.
                if (basladi && Merkez.durum == Durum.BOSTA) { Merkez.derinBitir(); durduruldu() } else Merkez.durdur()
            }
            MOLA -> Merkez.mola(Merkez.ayar.mola)
            CALISIYORDUM -> Merkez.yanitla(0)
            DALMISTIM -> Merkez.yanitla(1)
            KISMEN -> Merkez.yanitla(3)
            DALGINDIM -> if (basladi) dalgindim()
            DERIN -> { derinSayac = 0; derinBaslat() }
            KAMERA -> isci.post { if (Merkez.durum != Durum.BOSTA && Merkez.durum != Durum.DURAKLATILDI) kamerayiAc() }
        }
        // Sistem servisi yeniden kurduysa kamera arka planda açılamaz. Kullanıcıya haber verilir, dokununca sürer.
        if (intent == null && Merkez.surdurulebilir) {
            Kesinti.kart()?.let { bildirim.kesildi(it.optString("neden")) }
            isci.post { ses.cal("ahsap", 0.7f) }
        }
        // Numarasız durdurma, sırada bekleyen yeni bir başlatmayı da iptal eder ve sistem uygulamayı kapatır.
        if (!basladi && !Merkez.calisiyor) stopSelf(startId)
        return if (basladi) START_STICKY else START_NOT_STICKY
    }

    private var dalginAni = 0L
    /** Bildirimdeki "Dalgındım". Art arda dokunuşun ikincisini Merkez saymaz; yazılmadı sanılmasın diye ilkinin yanıtı yinelenir. */
    private fun dalgindim() {
        val t = SystemClock.elapsedRealtime()
        if (Merkez.dalgindim()) dalginAni = t
        bildirim.notDus(if (dalginAni > 0 && t - dalginAni < 20_000) "Yazıldı" else "Şu an yazılamaz")
        isci.postDelayed(::bildirimYenile, Bildirim.NOT_SURE + 200)
    }

    private fun baslat(sonOgrenilen: Boolean) {
        try {
            startForeground(Bildirim.OLCUM_NO, bildirim.olcum(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        } catch (e: RuntimeException) {
            Log.e(ETIKET, "servis başlamadı", e)
            Merkez.sorun = Metin.KAMERA_YOK
            Merkez.derinBitir()
            stopSelf(sonNo)
            return
        }
        if (basladi) {
            if (Merkez.calisiyor || Merkez.hazirlik) return
            // Durdurma daha işlenirken yeniden başlatıldı. Eskisi hemen toplanır.
            ana.removeCallbacks(bitirIs)
            topla()
        }
        basladi = true
        bildirim.uyariyiKapat(); bildirim.calismaKapat()
        kilitle()
        Merkez.sorun = null
        Merkez.hazirlik = true
        isci.post {
            try {
                algi.kisiBulucuKur()
                if (Merkez.ayar.dikkat) { algi.yuzBulucuKur(); algi.vucutBulucuKur() }
            } catch (e: Exception) {
                Log.e(ETIKET, "model kurulamadı", e)
                Merkez.hazirlik = false
                Merkez.sorun = Metin.MODEL_YOK
                Merkez.derinBitir()
                durduruldu()
                return@post
            }
            Merkez.hazirlik = false
            if (!basladi) return@post                 // modeller yüklenirken vazgeçildi
            secici.sifirla(); duyu.sifirla(); govdeYeri = null; sonEller = emptyList(); sonInsan = SystemClock.uptimeMillis(); kimseYok = 0; bolge = null; bas = null; oyalayan = false
            Merkez.basla(sonOgrenilen)
            yonuDinle(Merkez.ayar.dikkat)
            kamerayiAc()
            isci.removeCallbacks(tik)
            isci.post(tik)
            derinSayac = 0
            derinBaslat()
        }
    }

    // ---- Tabletin yeri ----

    /** Ön kameranın ufka göre açısı, derece. Tablet dikse 0, masaya yatıksa 90. */
    @Volatile private var kameraYukari = 25f
    private val kimilti = Kimilti { egim, oynadi ->
        kameraYukari = (Math.toDegrees(kotlin.math.asin(egim[2].coerceIn(-1f, 1f).toDouble())) * if (Merkez.ayar.onKamera) 1 else -1).toFloat()
        yukari = GovdeEkseni.yukari(egim, Merkez.ayar.onKamera)
        Merkez.tabletYeri(egim, oynadi)
    }
    private val yonDinleyici = object : SensorEventListener {
        private val q = FloatArray(4)
        override fun onSensorChanged(e: SensorEvent) {
            SensorManager.getQuaternionFromVector(q, e.values)
            kimilti.ekle(SystemClock.uptimeMillis(), q)
        }
        override fun onAccuracyChanged(s: Sensor?, d: Int) = Unit
    }

    /** Tablet başka bir açıya konunca bu hemen anlaşılsın. Saniyede beş ölçüm yeter. */
    private fun yonuDinle(ac: Boolean) {
        val m = getSystemService(SensorManager::class.java)
        m.unregisterListener(yonDinleyici)
        if (!ac) return
        kimilti.sifirla()
        m.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)?.let { m.registerListener(yonDinleyici, it, 200_000, isci) }
    }

    private fun kamerayiAc() = kamera.ac(Merkez.ayar.onKamera, if (Merkez.ayar.dikkat) 1920 else 1280)

    private val tik = object : Runnable {
        override fun run() {
            if (!basladi) return
            try {
                Merkez.tik()
                if (Merkez.durum != Durum.DURAKLATILDI) kamera.denetle()
                if (sayac % 5 == 0) { Merkez.kulaklik = ses.kulaklikAdi(); oyalayan = Merkez.seriOturuyor && uygulamalar.oyalayan(); Merkez.ekran = guc.isInteractive; ekranIzinli = izinliEkran() }
                // Kilit 12 saatte kendiliğinden düşer. Saatte bir yenilenir ki uzun ölçüm ekran kapalıyken durmasın.
                if (sayac % 3600 == 3599 && Merkez.durum != Durum.DURAKLATILDI) kilitle()
                if (sayac % 20 == 0) { sicak = guc.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE; Merkez.sicak = sicak }
                if (sayac % (if (SystemClock.uptimeMillis() - sonInsan > 120_000) 60 else 15) == 0) bildirimYenile()
                if (duyuAcik && Merkez.durum != Durum.DURAKLATILDI) duyuTik()
                if (sayac % 60 == 59) OdakAraci.ara(this@OlcumServisi)
                sayac++
            } catch (e: Exception) {
                Log.e(ETIKET, "tik", e)
            }
            isci.postDelayed(this, 1000)
        }
    }

    private fun duyuTik() {
        yogun = Merkez.ileriSuruyor
        duyu.oyalayan = oyalayan; duyu.calisma = ekranIzinli
        duyu.ilerle(SystemClock.uptimeMillis())
        agSureleri = algi.sureler.toMap()
        if (sayac % 60 == 0) Log.i(ETIKET, "ağ süreleri, ms: " + agSureleri.entries.joinToString { "${it.key} ${"%.1f".format(java.util.Locale.ROOT, it.value)}" })
    }

    /** Ekran açık ve üstünde yalnız Çınar ya da izinli uygulamalar var. */
    private fun izinliEkran(): Boolean {
        if (!guc.isInteractive) return false
        // Derin çalışmada izinsiz uygulamalar zaten engellenir. derinUyg o sırada öteki iş parçacığınındır.
        if (AnaEkran.gorunur && !AnaEkran.bolunmus || Merkez.derinde) return true
        if (sayac % 600 == 0) derinUyg.yenile()
        val acik = ekranAcik.acikPaketler()
        return acik.isNotEmpty() && acik.all { it == packageName || derinUyg.izinli(it) }
    }

    /** Derin çalışmada hangi uygulamanın açık olduğuna sık bakılır. */
    private val derinTik = object : Runnable {
        override fun run() {
            if (!basladi || !Merkez.derinde) { ana.post { derinPencere.kaldir() }; ortam.kapat(); return }
            try {
                if (derinSayac++ % 150 == 0) derinUyg.yenile()
                var acik = if (guc.isInteractive) derinAcik.acikPaketler() else emptyList()
                // Çınar tam ekrandayken yalnızca onun üstünde sonradan açılan pencereler sayılır.
                if (AnaEkran.gorunur && !AnaEkran.bolunmus) acik = acik.subList(acik.lastIndexOf(packageName).let { if (it < 0) acik.size else it }, acik.size)
                val izinsiz = acik.filterNot(derinUyg::izinli)
                val engel = Merkez.derinEngel(izinsiz, acik.isEmpty() && guc.isInteractive && !AnaEkran.gorunur)
                val kalan = if (engel == null) Merkez.derinKalan(izinsiz) else 0L
                ana.post { derinPencere.yenile(engel, kalan) }
                if (derinSayac % 10 == 0) Merkez.derinIzinsiz = !derinAcik.izinVar() || !Settings.canDrawOverlays(this@OlcumServisi)
                if (kulaklikCikti > 0) {
                    val dondu = SystemClock.elapsedRealtime() - kulaklikCikti > 4_000 && derinSayac % 5 == 0 && ses.kulaklik() != null
                    if (dondu || susturulan != Merkez.ayar.ortam to Merkez.ayar.ortamDuzeyi) kulaklikCikti = 0
                }
                ortam.ayarla(Merkez.ayar.ortam, if (Merkez.durum == Durum.DISARIDA || kulaklikCikti > 0) 0f else Merkez.ayar.ortamDuzeyi)
            } catch (e: Exception) {
                Log.e(ETIKET, "derin", e)
            }
            derinIsci.postDelayed(this, if (guc.isInteractive) 400 else 1_000)
        }
    }

    private fun derinBaslat() {
        derinIsci.removeCallbacks(derinTik)
        if (Merkez.derinde) derinIsci.post(derinTik) else { ana.post { derinPencere.kaldir() }; ortam.kapat() }
    }

    private val guc by lazy { getSystemService(PowerManager::class.java) }

    // ---- Kareler ----

    private fun kareGeldi(g: Image, donus: Int) {
        val t = SystemClock.uptimeMillis()
        try {
            // Kimse yoksa kişi araması seyrekleşir. İlk görüldüğü karede eski hızına döner.
            val yok = t - sonInsan
            kamera.yavas(yok >= 120_000)
            if (t - sonKisi >= Tempo.kisiArasi(yok)) {
                sonKisi = t
                kisiyeBak(g, donus, t)
            } else if (yok < Tempo.KISA_KAYIP && Merkez.seriOturuyor && Merkez.dikkatAcik) {
                // Birkaç saniyelik kayıpta son görülen yerde tam hızda aramak sürer, ölçüm kopmaz.
                // Göz görünürken baş yönü saniyede bir, görünmezken dört kez ölçülür.
                val gozVar = t - sonGoz < 1_200
                // İleri eğitimde ve hareket modeli varken eller ile gövde daha sık ölçülür. İkisinde aynı hız gerekir.
                val basArasi = if (gozVar) (if (Merkez.hareketli && !sicak) 400L else 1_000L) else if (sicak) 500L else 250L
                // Yüz uzun süredir yoksa (yandan görünüş) yüz modeli seyrek denenir.
                val yuzAralik = if (t - sonYuzGorulme > 6_000 && t - sonBasGorulme < 2_000) 1_000L else yuzArasi
                if (t - sonBas >= basArasi) { sonBas = t; basaBak(g, donus, t, gozVar) }
                else if (t - sonYuz >= yuzAralik) { sonYuz = t; yuzeBak(g, donus, t) }
            }
            hata = 0
            if (duyuAcik) duyuyaBak(g, donus, t)
        } catch (e: Exception) {
            Log.e(ETIKET, "kare", e)
            if (++hata >= 3) {          // model düştüyse yeniden kurulur
                hata = 0
                algi.kapat()
                runCatching { algi.kisiBulucuKur(); if (Merkez.ayar.dikkat) { algi.yuzBulucuKur(); algi.vucutBulucuKur() } }
            }
        }
    }

    /** Eski ölçümlerden artan sürede yeni ağlar: el, görüntü omurgası, kırpma için ek yüz kareleri. Hatası eski ölçümlere yansımaz. */
    private fun duyuyaBak(g: Image, donus: Int, t: Long) {
        try {
            if (sicak || t - sonInsan >= Tempo.KISA_KAYIP || !Merkez.seriOturuyor || !Merkez.dikkatAcik) return
            fun gecen() = (SystemClock.uptimeMillis() - t).toFloat()
            algi.sureler["yuz"]?.let { tempo.sure(DuyuTempo.YUZ, it) }
            if (yuzAgi != t && tempo.yuz(t, yuzAgi, yogun, gecen())) yuzeEk(g, donus, t)
            val y = govdeYeri?.takeIf { t - govdeAni < 1_500 }
            if (y != null && tempo.el(t, yogun, gecen())) { ellereBak(g, donus, t, y); algi.sureler["el"]?.let { tempo.sure(DuyuTempo.EL, it) } }
            if (t - vucutAni < 700 && tempo.omurga(t, yogun, gecen())) { duyu.gomu(t, algi.ozet(vucutResmi)); algi.sureler["omurga"]?.let { tempo.sure(DuyuTempo.OMURGA, it) } }
        } catch (e: Exception) { Log.e(ETIKET, "duyu karesi", e) }
    }

    /** Kırpma için ek yüz karesi. Yalnız geniş algıya gider: eski ölçümlerin kare hızı ve süzgeçleri değişmez. */
    private fun yuzeEk(g: Image, donus: Int, t: Long) {
        val b = bolge?.takeIf { t - sonYuzGorulme < 1_500 } ?: return
        val yan = donus % 180 != 0
        val en = (if (yan) g.height else g.width).toFloat(); val boy = (if (yan) g.width else g.height).toFloat()
        val s = min(b[2], min(en, boy))
        val x = (b[0] - s / 2).coerceIn(0f, en - s); val y = (b[1] - s / 2).coerceIn(0f, boy - s)
        kesici.kes(g, donus, x / en, y / boy, s / en, s / boy, yuzResmi)
        yuzAgi = t
        val bakis = algi.yuz(yuzResmi, t, s / en); val q = algi.yuzKutusu; val k = kutu
        val onun = q != null && (k == null || (q[2] - q[0]) * s >= k.en * en * 0.12f)
        duyu.yuz(t, onun, algi.kapali, algi.ifadeler, bakis.takeIf { onun })
    }

    private fun ellereBak(g: Image, donus: Int, t: Long, y: GovdeYeri) {
        val yan = donus % 180 != 0
        val en = (if (yan) g.height else g.width).toFloat(); val boy = (if (yan) g.width else g.height).toFloat()
        val i = elKesiti(y, boy / en)
        val k = elKesidi.sec(t, i[0] * en, i[1] * en, i[2] * en, en)
        kesici.kes(g, donus, k[0] / en, k[1] / boy, k[2] / en, k[2] / boy, elResmi)
        val l = algi.eller(elResmi, t, k[0] / en, k[1] / en, k[2] / en, elKesidi.yeni) ?: return
        val a = ElOlcusu.ayir(l, y)
        sonEller = a.filterNotNull(); elAni = t
        duyu.eller(t, a, y)
    }

    private fun resim(dikEn: Int, dikBoy: Int): Bitmap {
        val k = KISI_KENAR.toFloat() / max(dikEn, dikBoy)
        val e = (dikEn * k).toInt(); val b = (dikBoy * k).toInt()
        kisiResmi?.let { if (it.width == e && it.height == b) return it }
        return Bitmap.createBitmap(e, b, Bitmap.Config.ARGB_8888).also { kisiResmi = it }
    }

    private fun kisiyeBak(g: Image, donus: Int, t: Long) {
        val yan = donus % 180 != 0
        val r = resim(if (yan) g.height else g.width, if (yan) g.width else g.height)
        kesici.kes(g, donus, 0f, 0f, 1f, 1f, r)
        val parlaklik = kesici.parlaklik()
        karanligaBak(parlaklik, t)
        val n = algi.nesneler(r)
        val oturuyor = Merkez.seriOturuyor
        val esik = Merkez.ayar.hassasiyet * if (oturuyor) 0.7f else 1f
        val k = secici.sec(n.kisiler.filter { it.puan >= esik }, Merkez.ayar.enAzAlan)
        val yuzVar = oturuyor && (t - sonYuzGorulme < 2_500 || t - sonBasGorulme < 2_500)
        if (k != null || yuzVar) sonInsan = t
        if (k != null) kutu = k else if (t - sonInsan >= Tempo.KISA_KAYIP) kutu = null
        val tel = kutu?.let { q -> n.telefonlar.any { it.puan >= 0.3f && it.ortusme(q) > 0.3f } } ?: false
        telefonSayac = if (tel) min(3, telefonSayac + 1) else max(0, telefonSayac - 1)
        // Yanına biri geldi mi: kullanıcıdan ayrı duran, yakındaki ikinci kişi.
        val biri = kutu?.let { q -> n.kisiler.any { it !== k && it.puan >= 0.45f && it.alan > q.alan * 0.3f && it.ortusme(q) < 0.6f } } ?: false
        ortamSayac = if (biri) min(3, ortamSayac + 1) else max(0, ortamSayac - 1)
        Merkez.kisi(k != null || yuzVar, kutu, parlaklik)
        if (duyuAcik) {
            duyu.kisi(t, k != null || yuzVar)
            kutu?.let { q -> duyu.nesneler(t, nesnePuani(n.esyalar, q, if (t - elAni < 2_500) sonEller else emptyList(), govdeYeri?.omuz ?: 0f, r.height.toFloat() / r.width)) }
        }
        onizlemeHazirla(r, t)

        kimseYok = if (n.kisiler.isEmpty()) kimseYok + 1 else 0
        if (Merkez.durum == Durum.ARANIYOR && kimseYok in 8..40 && kimseYok % 8 == 0) yonuDene(g, donus)
    }

    /** Kamera gizlilik ayarından kapatıldıysa ya da örtülüyse kareler simsiyah gelir, hata gelmez. Ekranda yazılır. */
    private fun karanligaBak(parlaklik: Float, t: Long) {
        if (parlaklik > 6f) { karanlik = 0L; if (Merkez.sorun == Metin.KARANLIK) Merkez.sorun = null; return }
        if (karanlik == 0L) karanlik = t
        if (t - karanlik > 20_000 && Merkez.sorun == null) Merkez.sorun = Metin.KARANLIK
    }

    /** Kimse bulunamıyorsa görüntü yan ya da ters geliyor olabilir. Öteki yönler denenir. */
    private fun yonuDene(g: Image, donus: Int) {
        var iyi = 0; var puan = 0.5f
        for (ek in intArrayOf(90, 180, 270)) {
            val d = (donus + ek) % 360
            val yan = d % 180 != 0
            val r = resim(if (yan) g.height else g.width, if (yan) g.width else g.height)
            kesici.kes(g, d, 0f, 0f, 1f, 1f, r)
            val p = algi.nesneler(r).kisiler.maxOfOrNull { it.puan } ?: 0f
            if (p > puan) { puan = p; iyi = ek }
        }
        if (iyi != 0) kamera.ekDonus = (kamera.ekDonus + iyi) % 360
    }

    private fun yuzeBak(g: Image, donus: Int, t: Long) {
        algi.yuzBulucuKur()
        val yan = donus % 180 != 0
        val en = (if (yan) g.height else g.width).toFloat(); val boy = (if (yan) g.width else g.height).toFloat()
        val b = bolge?.takeIf { t - sonYuzGorulme < 1_500 } ?: run {
            val k = kutu ?: return
            val s = min(k.en * en * 1.1f, k.boy * boy).coerceIn(160f, min(en, boy))
            floatArrayOf((k.x + k.en / 2) * en, k.y * boy + s * 0.45f, s)
        }
        val s = min(b[2], min(en, boy))
        val x = (b[0] - s / 2).coerceIn(0f, en - s); val y = (b[1] - s / 2).coerceIn(0f, boy - s)
        kesici.kes(g, donus, x / en, y / boy, s / en, s / boy, yuzResmi)
        val once = SystemClock.elapsedRealtimeNanos()
        yuzAgi = t
        var bakis = algi.yuz(yuzResmi, t, s / en)
        val q = algi.yuzKutusu
        // Cihaz yönü yanlış bildirirse görüntü baş aşağı gelir. Yüzden anlaşılır ve düzeltilir.
        tersSayac = if (q != null && algi.yuzTers) tersSayac + 1 else 0
        if (tersSayac >= 12) { tersSayac = 0; kamera.ekDonus = (kamera.ekDonus + 180) % 360; bolge = null; bas = null; kutu = null; return }
        if (q != null) {
            val ye = (q[2] - q[0]) * s; val yb = (q[3] - q[1]) * s
            val k = kutu
            if (k != null && ye < k.en * en * 0.12f) {
                bakis = null                          // arkadaki birinin yüzü
            } else {
                sonYuzGorulme = t
                val mx = x + (q[0] + q[2]) / 2 * s; val my = y + (q[1] + q[3]) / 2 * s
                val hedef = (max(ye, yb) * 2.2f).coerceIn(160f, min(en, boy))
                // Kesit sık oynarsa ölçüm titrer. Yüz kenara yaklaşmadıkça yerinde kalır.
                bolge = if (abs(mx - b[0]) > s * 0.15f || abs(my - b[1]) > s * 0.15f || hedef / s !in 0.75f..1.35f) floatArrayOf(mx, my, hedef)
                else floatArrayOf(b[0], b[1], s)
            }
        }
        if (duyuAcik) duyu.yuz(t, q != null && sonYuzGorulme == t, algi.kapali, algi.ifadeler, bakis)
        val taze = bas?.takeIf { t - sonBasGorulme < 1_300 }
        if (bakis != null) {
            val k = bolge!!
            val b2 = bakis.ile(k[0] / en, k[1] / en, taze)
            if (b2.gozVar) sonGoz = t
            Merkez.yuz(b2, telefonSayac >= 2, ortamSayac >= 2, oyalayan, ekranIzinli)
            if (Merkez.fotoCekimi) Merkez.fotoKare(b2, fotoResmi(yuzResmi), if (b2.gozVar) algi.gozbebekleri else null)
            if (Merkez.ileriResimIster) Merkez.ileriResimKoy(kucuk(yuzResmi))
            // Davranış sorusunda eller ve gövde de görünsün diye geniş kesit.
            if (Merkez.ileriAnIster) Merkez.ileriAnKoy(kucuk(if (t - sonBas < 1_500) vucutResmi else yuzResmi))
        } else if (taze == null && t - sonGoz > 300) {
            Merkez.yuz(null, telefonSayac >= 2, ortamSayac >= 2, oyalayan, ekranIzinli)
        }
        ortalamaMs += ((SystemClock.elapsedRealtimeNanos() - once) / 1e6f - ortalamaMs) * 0.05f
        gozOrani += ((if (bakis?.gozVar == true) 1f else 0f) - gozOrani) * 0.05f
        yuzArasi = Tempo.yuzArasi(gozOrani > 0.8f && Merkez.olaganOlcum, ortalamaMs > 90f, sicak)
        Merkez.hiz = 1000f / yuzArasi; Merkez.gecikme = ortalamaMs
    }

    /** Vücut noktalarından baş yönü. Yandan görünüşte de çalışır. */
    private fun basaBak(g: Image, donus: Int, t: Long, gozVar: Boolean) {
        val k = kutu ?: return
        algi.vucutBulucuKur()
        val yan = donus % 180 != 0
        val en = (if (yan) g.height else g.width).toFloat(); val boy = (if (yan) g.width else g.height).toFloat()
        val i = max(k.en * en * 1.25f, k.boy * boy * 0.9f).coerceIn(min(240f, min(en, boy)), min(en, boy))
        // Kişi kutusu her saniye biraz oynar. Kesit yerinde tutulur, yoksa kareler arası izleme her seferinde baştan başlardı.
        val (x, y, s) = vucutKesidi.sec(t, ((k.x + k.en / 2) * en - i / 2).coerceIn(0f, en - i), (k.y * boy - i * 0.06f).coerceIn(0f, boy - i), i, en)
        kesici.kes(g, donus, x / en, y / boy, s / en, s / boy, vucutResmi); vucutAni = t
        val b = algi.bas(vucutResmi, t, x / en, y / en, s / en, vucutKesidi.yeni, kameraYukari)
        if (duyuAcik) {
            val p = algi.poz
            duyu.iskelet(t, p?.let { GovdeEkseni.kur(it.dunya, it.gorunur, yukari) })
            p?.let { GovdeYeri.kur(it.dunya, it.kare, it.gorunur) }?.let { govdeYeri = it; govdeAni = t }
        }
        algi.vucutDurusu?.let { Merkez.vucut(it) }
        algi.kimlikOlcusu?.let { Merkez.kimlik(it) }
        if (b != null) { bas = basSuzgeci.isle(b, t); sonBasGorulme = t }
        // Göz ölçülüyorsa baş yönü bir sonraki göz karesine eklenir.
        if (!gozVar && (b != null || t - sonBasGorulme > 900)) {
            val y = b?.let { Bakis.yalnizBas(bas!!) }
            Merkez.yuz(y, telefonSayac >= 2, ortamSayac >= 2, oyalayan, ekranIzinli)
            if (y != null && Merkez.fotoCekimi) Merkez.fotoKare(y, fotoResmi(vucutResmi), null)
            if (y != null && Merkez.ileriResimIster) Merkez.ileriResimKoy(kucuk(vucutResmi))
            if (Merkez.ileriAnIster) Merkez.ileriAnKoy(kucuk(vucutResmi))
        }
    }

    private fun onizlemeHazirla(r: Bitmap, t: Long) {
        if (t - onizlemeIstegi > 4_000) return
        onizleme = Base64.encodeToString(jpeg(r, 60), Base64.NO_WRAP)
    }

    private fun kucuk(r: Bitmap): ByteArray = Bitmap.createScaledBitmap(r, 260, 260, true).let { k -> jpeg(k, 75).also { if (k !== r) k.recycle() } }
    private fun fotoResmi(r: Bitmap): ByteArray = when (Merkez.fotoResmi) { 0 -> ByteArray(0); 1 -> kucuk(r); else -> jpeg(r, 85) }
    private fun jpeg(r: Bitmap, nitelik: Int): ByteArray = ByteArrayOutputStream().also { r.compress(Bitmap.CompressFormat.JPEG, nitelik, it) }.toByteArray()

    // ---- Merkez olayları ----

    override fun uyar(u: Uyari) {
        if ((Merkez.ayar.ekranUyari || u.tur == Tur.HAZIRLIK) && !AnaEkran.gorunur) ana.post { bildirim.uyari(u) }
        if (u.tur == Tur.HAZIRLIK) isci.post { ses.cal(Merkez.ayar.sesTuru, maxOf(0.5f, Merkez.ayar.sesDuzeyi)) }
        if (Merkez.ayar.sesUyari && (u.tur == Tur.DIKKAT || u.tur == Tur.MOLA)) isci.post { ses.cal(Merkez.ayar.sesTuru, Merkez.ayar.sesDuzeyi) }
    }

    override fun uyariKapandi() { ana.post { bildirim.uyariyiKapat() } }

    override fun molaBitti() {
        if (!AnaEkran.gorunur) ana.post { bildirim.molaBitti() }
        if (Merkez.ayar.sesUyari) isci.post { ses.cal("ahsap", Merkez.ayar.sesDuzeyi * 0.8f) }
    }

    private val bitirIs = Runnable { bitir() }
    override fun durduruldu() { ana.removeCallbacks(bitirIs); ana.post(bitirIs) }
    override fun degisti() { isci.post { bildirimYenile() }; if (basladi) derinBaslat() }

    /** Kişi çekim sırasında ekrana bakmıyor olabilir. Kulaklıktan kısa bir ses, çekimin bittiğini söyler. */
    override fun fotoCekildi() { isci.post { ses.cal("ahsap", 0.5f) } }

    override fun dikkatCek(kez: Int) { for (k in 0 until kez) isci.postDelayed({ ses.cal(Merkez.ayar.sesTuru, maxOf(0.7f, Merkez.ayar.sesDuzeyi)) }, k * 2_500L) }

    override fun derinHedef() {
        val s = Merkez.derinSure
        if (!AnaEkran.gorunur) ana.post { bildirim.derinHedef(s) }
        isci.post { ses.cal("ahsap", maxOf(0.3f, Merkez.ayar.sesDuzeyi)) }
    }

    private fun bildirimYenile() {
        if (!basladi) return
        sessizlik.ayarla {
            val d = Merkez.durum
            basladi && (Merkez.derinde || Merkez.ayar.rahatsiz && (d == Durum.MASADA || d == Durum.ARANIYOR) && Merkez.mola == 0L)
        }
        bildirim.olcumYenile()
        ana.post { yuzen.yenile() }
    }

    private fun bitir() {
        topla()
        OdakAraci.yenile(this)
        OtoYedek.bak(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        // Bu arada yeni bir başlatma geldiyse servis kapanmaz.
        stopSelf(sonNo)
    }

    /** Ölçümün kullandığı her şeyi bırakır. */
    private fun topla() {
        basladi = false
        isci.removeCallbacks(tik); derinIsci.removeCallbacks(derinTik)
        yonuDinle(false)
        isci.post { kamera.kapat(); algi.kapat() }
        birakKilit()
        yuzen.kaldir()
        derinPencere.kaldir()
        ortam.kapat()
        bildirim.uyariyiKapat()
        sessizlik.ayarla(false)
    }

    private fun kilitle() {
        if (kilit == null) {
            kilit = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cinar:olcum").apply { setReferenceCounted(false) }
        }
        kilit?.acquire(12 * 3_600_000L)
    }

    private fun birakKilit() { kilit?.let { if (it.isHeld) it.release() } }

    override fun onDestroy() {
        basladi = false
        unregisterReceiver(kulaklikAlici)
        yonuDinle(false)
        if (Merkez.dinleyici === this) Merkez.dinleyici = null
        if (Merkez.calisiyor) { Merkez.durdur(); OdakAraci.yenile(this) } else Merkez.derinBitir()
        isci.post { kamera.kapat(); algi.kapat() }
        is_.quitSafely(); derinIs.quitSafely()
        birakKilit()
        yuzen.kaldir()
        derinPencere.son()
        ortam.son()
        sessizlik.ayarla(false)
        super.onDestroy()
    }

    companion object {
        const val BASLAT = "baslat"; const val BASLAT_SON = "baslatSon"; const val DURAKLAT = "duraklat"; const val DEVAM = "devam"
        const val DURDUR = "durdur"; const val MOLA = "mola"; const val CALISIYORDUM = "calisiyordum"; const val DALMISTIM = "dalmistim"; const val KISMEN = "kismen"; const val DALGINDIM = "dalgindim"; const val KAMERA = "kamera"; const val DERIN = "derin"
        private const val ETIKET = "Cinar"
        private const val KISI_KENAR = 480
        private const val YUZ_KENAR = 416
        private const val VUCUT_KENAR = 320
        private const val EL_KENAR = 384

        /** Geniş algının saniyelik satırlarını alan. Boşsa ek ağlar kurulmaz, pil harcanmaz. İşçi iş parçacığında çağrılır. */
        @Volatile var duyuAlici: Duyu.Alici? = null
        /** Her ağın bir çalışmasının süresi, ms: nesne, yuz, vucut, el, omurga. */
        @Volatile var agSureleri: Map<String, Float> = emptyMap(); private set

        @Volatile var onizleme: String? = null
        @Volatile var onizlemeIstegi = 0L

        fun niyet(c: Context, eylem: String): Intent = Intent(c, OlcumServisi::class.java).setAction(eylem)
    }
}

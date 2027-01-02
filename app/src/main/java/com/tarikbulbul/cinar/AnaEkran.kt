package com.tarikbulbul.cinar

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.window.OnBackInvokedDispatcher
import org.json.JSONObject
import com.tarikbulbul.cinar.cekirdek.EgitimZip
import kotlin.concurrent.thread

/** Tek ekran. Arayüz uygulamanın içindeki sayfadır, internete çıkmaz. */
class AnaEkran : Activity() {
    private lateinit var web: WebView
    private lateinit var kok: FrameLayout
    private var izinSonrasi: (() -> Unit)? = null
    private var yazilacak: (() -> String)? = null
    /** Bildirimden, hızlı kutudan ya da kısayoldan gelen iş. Sayfa hazır olunca yapılır. */
    private var istek: String? = null
    private lateinit var uygulamalar: AcikUygulama
    private lateinit var derinUyg: DerinUygulamalar
    private lateinit var dinleme: OrtamSesi
    private var derinHali = false
    /** Sayfanın ekrandaki yeri, ekran oranı: sol, üst, en, boy. Göz ayarı için. */
    @Volatile private var sayfaYeri = floatArrayOf(0f, 0f, 1f, 1f)

    override fun onCreate(durum: Bundle?) {
        super.onCreate(durum)
        Merkez.kur(this)
        uygulamalar = AcikUygulama(this)
        derinUyg = DerinUygulamalar(this)
        dinleme = OrtamSesi(this)
        Sessizlik(this).let { if (!Merkez.calisiyor) it.ayarla(false) }
        Hatirlatici.kur(this)
        OtoYedek.bak(this)
        istek = if (durum == null) intent?.action else null
        kok = FrameLayout(this).apply {
            setBackgroundColor(ZEMIN)
            setOnApplyWindowInsetsListener { v, i ->
                val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(b.left, b.top, b.right, b.bottom)
                WindowInsets.CONSUMED
            }
        }
        setContentView(kok)
        webKur()
        window.insetsController?.setSystemBarsAppearance(0, android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { geri() }
        }
    }

    private var webYok = false

    @SuppressLint("SetJavaScriptEnabled")
    private fun webKur() {
        webYok = false
        web = WebView(this).apply {
            setBackgroundColor(ZEMIN)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.textZoom = 100
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
                override fun onPageFinished(v: WebView, u: String) { EgitimDosyasi.kopyaSonucu().let { if (it.isNotEmpty()) bilgi(it) }; istegiYap() }

                /**
                 * Bellek azalınca sistem sayfayı çizen işlemi kapatabilir. Yanıtlanmazsa bütün uygulama,
                 * dolayısıyla süren ölçüm de kapanır. Sayfa yeniden kurulur, ölçüm etkilenmez.
                 */
                override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
                    android.util.Log.e("Cinar", "sayfa kapandı, çöktü: ${d.didCrash()}")
                    kok.removeView(v)
                    v.destroy()
                    if (gorunur) webKur() else webYok = true
                    return true
                }
            }
            addJavascriptInterface(Kopru(), "Cinar")
            loadUrl("file:///android_asset/arayuz/index.html")
        }
        kok.addView(web, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        web.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> yeriOlc() }
    }

    private fun yeriOlc() {
        val b = windowManager.maximumWindowMetrics.bounds
        val p = IntArray(2)
        web.getLocationOnScreen(p)
        if (b.width() > 0 && b.height() > 0) sayfaYeri = floatArrayOf(p[0].toFloat() / b.width(), p[1].toFloat() / b.height(), web.width.toFloat() / b.width(), web.height.toFloat() / b.height())
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        istek = i.action; istegiYap()
    }

    private fun istegiYap() {
        val i = istek
        if (i != BASLA && i != SURDUR || web.progress < 100) return
        istek = null
        web.postDelayed({ if (!Merkez.calisiyor) { if (i == SURDUR && Merkez.surdurulebilir) surdur() else baslat(false) } }, 300)
    }

    private fun surdur() = baslat(true) { Merkez.surdur(); derinGorunum() }

    @Deprecated("Android 13 öncesi için")
    override fun onBackPressed() = geri()

    /** Açık pencere varsa onu kapatır, yoksa uygulamayı arkaya alır. Ölçüm sürer. */
    private fun geri() = web.evaluateJavascript("window.geri ? geri() : false") { if (it != "true" && !Merkez.derinde) moveTaskToBack(true) }

    /** Derin çalışmada durum ve gezinme çubukları gizlenir. Kenardan çekince kısa süre görünür. */
    private fun derinGorunum() {
        val derin = Merkez.derinde
        if (derin == derinHali) return
        derinHali = derin
        window.insetsController?.let {
            it.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (derin) it.hide(WindowInsets.Type.systemBars()) else it.show(WindowInsets.Type.systemBars())
        }
        ekraniTut()
    }

    override fun onMultiWindowModeChanged(b: Boolean, y: android.content.res.Configuration) {
        super.onMultiWindowModeChanged(b, y)
        bolunmus = b
    }

    override fun onResume() {
        super.onResume()
        gorunur = true
        bolunmus = isInMultiWindowMode
        if (webYok) webKur()
        web.onResume()
        ekraniTut()
        derinGorunum()
        Merkez.dinleyici?.degisti()
    }

    override fun onPause() {
        gorunur = false
        fotoKapat()
        dinleme.kapat()
        web.onPause()
        Merkez.dinleyici?.degisti()
        super.onPause()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    private fun fotoKapat() = Merkez.fotoKapat()

    private val tutulsun get() = (Merkez.ayar.ekranAcik || Merkez.fotoSuruyor) && Merkez.calisiyor
    @Volatile private var tutuluyor = false
    private fun ekraniTut() {
        tutuluyor = tutulsun
        if (tutuluyor) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ---- Komutlar ----

    private fun servis(eylem: String) { startService(OlcumServisi.niyet(this, eylem)) }

    /** once: servis başlamadan hemen önce, izinler tamamsa çalışır. */
    private fun baslat(son: Boolean, once: () -> Unit = {}) {
        if (Merkez.aktariliyor) { bilgi("Yükleniyor"); return }
        val istenecek = ArrayList<String>()
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) istenecek.add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            Merkez.ayar.oku("bildirimSoruldu") == null
        ) { istenecek.add(Manifest.permission.POST_NOTIFICATIONS); Merkez.ayar.sakla("bildirimSoruldu", "1") }
        val git = {
            once()
            startForegroundService(OlcumServisi.niyet(this, if (son) OlcumServisi.BASLAT_SON else OlcumServisi.BASLAT))
            web.postDelayed(::ekraniTut, 1500)
            Unit
        }
        if (istenecek.isEmpty()) git() else {
            izinSonrasi = {
                if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) git()
                else js("izinYok(${!shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)})")
            }
            requestPermissions(istenecek.toTypedArray(), 1)
        }
    }

    override fun onRequestPermissionsResult(kod: Int, izinler: Array<String>, sonuc: IntArray) {
        super.onRequestPermissionsResult(kod, izinler, sonuc)
        izinSonrasi?.invoke()
        izinSonrasi = null
    }

    private fun pilSerbest() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun js(k: String) = web.evaluateJavascript(k, null)
    private fun bilgi(m: String) = js("bilgi(${JSONObject.quote(m)})")

    /** Tek dosyalık yedek. egitim: kullanım geçmişi olmadan. */
    private fun egitimYaz(egitim: Boolean) {
        val ad = EgitimDosyasi.ad().let { if (egitim) it.replace("cinar-egitim-", "cinar-egitim-yalniz-") else it }
        dene(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(EgitimDosyasi.TUR).putExtra(Intent.EXTRA_TITLE, ad), if (egitim) AKTAR_EGITIM else AKTAR)
    }

    /** icerik uzun sürebilir, yeri seçildikten sonra arka planda hazırlanır. */
    private fun dosyaOlustur(ad: String, tur: String, icerik: () -> String) {
        yazilacak = icerik
        dene(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(tur).putExtra(Intent.EXTRA_TITLE, ad), YAZ)
    }

    private fun dene(i: Intent, kod: Int) {
        try { startActivityForResult(i, kod) } catch (e: ActivityNotFoundException) { bilgi("Bu işlem için uygulama bulunamadı") }
    }

    @Deprecated("Activity sonuç yolu")
    override fun onActivityResult(kod: Int, sonuc: Int, veri: Intent?) {
        super.onActivityResult(kod, sonuc, veri)
        val yer: Uri = veri?.data?.takeIf { sonuc == RESULT_OK } ?: return
        // Aylarca kayıt uzun sürebilir. Ekran donmasın diye ayrı iş parçacığında yapılır.
        val icerik = yazilacak
        yazilacak = null
        val okuma = kod == OKU || kod == OKU_EKLE
        val aktarma = kod == AKTAR || kod == AKTAR_EGITIM
        if (okuma || aktarma || kod == YAZ) bilgi(if (okuma) "Yükleniyor" else "Kaydediliyor")
        thread(name = "dosya") {
            val m = try {
                if (kod == YAZ) {
                    // Ekran bu arada yeniden kurulduysa içerik adından bulunur.
                    val veriMetni = (icerik ?: { if (contentResolver.getType(yer) == "text/html") Merkez.raporHtml() else Merkez.depo.csv() })()
                    contentResolver.openOutputStream(yer, "wt")!!.use { it.write(veriMetni.toByteArray()) }
                    "Kaydedildi"
                } else if (aktarma) {
                    try { contentResolver.openOutputStream(yer, "wt")!!.use { EgitimDosyasi.disaAktar(this, it, kod == AKTAR_EGITIM) } }
                    catch (e: Exception) { runCatching { DocumentsContract.deleteDocument(contentResolver, yer) }; throw e }
                    "Kaydedildi"
                } else if (okuma) {
                    if (EgitimDosyasi.tekDosyaMi(this, yer)) contentResolver.openInputStream(yer)!!.use { EgitimDosyasi.iceAktar(this, it, kod == OKU_EKLE) }
                    else "${Merkez.yedekYukle(contentResolver.openInputStream(yer)!!.use { it.readBytes().decodeToString() })} aralık yüklendi"
                } else null
            } catch (e: Exception) {
                android.util.Log.e("Cinar", "dosya", e)
                if (e is EgitimZip.Hata) e.message else if (okuma) "Bu dosya Çınar yedeği değil" else "Kaydedilemedi"
            }
            runOnUiThread { if (m != null && !isDestroyed) { bilgi(m); if (okuma) js("ayarlariYenile()") } }
        }
    }

    /** Sayfanın çağırdığı işlevler. */
    inner class Kopru {
        /** Arayüz saniyede bir okur. Ölçüm ya da fotoğraf çekimi nasıl biterse bitsin ekranın açık tutulması da biter. */
        @JavascriptInterface fun durum(): String = Merkez.durumJson().also { if (tutulsun != tutuluyor) runOnUiThread { ekraniTut() } }
        @JavascriptInterface fun gecmis(gun: Int): String = Merkez.gecmisJson(gun.coerceIn(1, 60))
        @JavascriptInterface fun alan(): String = Merkez.alanJson()
        @JavascriptInterface fun isler(): String = Merkez.islerJson()
        @JavascriptInterface fun hafta(): String = Merkez.haftaJson()
        @JavascriptInterface fun rapor(): String = Merkez.raporJson()
        @JavascriptInterface fun uygulamalar(): String = uygulamalar.liste()
        @JavascriptInterface fun uygulamaSec(paket: String, evet: Boolean) = uygulamalar.sec(paket, evet)
        @JavascriptInterface fun izin(ad: String): Boolean = when (ad) {
            "kullanim" -> uygulamalar.izinVar()
            "sessiz" -> Sessizlik(this@AnaEkran).izinVar
            "ust" -> Settings.canDrawOverlays(this@AnaEkran)
            "pil" -> pilSerbest()
            "bildirim" -> getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
            else -> false
        }

        // ---- Derin çalışma ----

        @JavascriptInterface
        fun derinHazirlik(): String = JSONObject().put("secili", derinUyg.secilenJson())
            .put("izinler", JSONObject().put("kullanim", izin("kullanim")).put("ust", izin("ust")).put("sessiz", izin("sessiz"))).put("pil", pilSerbest()).toString()

        @JavascriptInterface fun derinUygulamalar(): String = derinUyg.liste(uygulamalar.kullanim())
        @JavascriptInterface fun derinUygSec(paket: String, evet: Boolean): Boolean = derinUyg.sec(paket, evet)
        @JavascriptInterface fun simge(paket: String): String = derinUyg.simgeVerisi(paket)

        @JavascriptInterface
        fun derinBasla(hedef: Int): String {
            if (!izin("kullanim") || !izin("ust") || !izin("sessiz")) return "Önce izinleri tamamla"
            if (Merkez.ileriSuruyor) return "Önce ileri eğitimi bitir"
            Merkez.ayar.yaz(JSONObject().put("derinHedef", hedef))
            runOnUiThread {
                dinleme.kapat()
                val surdu = Merkez.durum
                if (surdu == com.tarikbulbul.cinar.cekirdek.Durum.BOSTA) baslat(false) { Merkez.derinBasla(hedef); derinGorunum() }
                else {
                    if (surdu == com.tarikbulbul.cinar.cekirdek.Durum.DURAKLATILDI) servis(OlcumServisi.DEVAM)
                    Merkez.derinBasla(hedef); servis(OlcumServisi.DERIN); derinGorunum()
                }
            }
            return ""
        }

        @JavascriptInterface
        fun uygulamaAc(paket: String) = runOnUiThread { if (!DerinUygulamalar(this@AnaEkran).ac(paket)) bilgi("Uygulama açılamadı") }

        /** Seçerken kısa dinleme. Sessiz gelirse susar. */
        @JavascriptInterface
        fun ortamDinle(tur: String, duzey: Int) { if (!Merkez.derinde) dinleme.ayarla(tur, duzey / 100f) }

        @JavascriptInterface fun egitim(): String = Merkez.egitimJson()
        @JavascriptInterface fun egitimBasla(ad: String): String = Merkez.egitimBasla(ad)

        /** Seçilen çalışma modeliyle uzun eğitim. Ölçüm kapalıysa onu da başlatır. */
        @JavascriptInterface
        fun ogretimBasla(isi: Int): String = Merkez.ogretimBasla(isi).also { m -> if (m.isEmpty() && !Merkez.calisiyor) runOnUiThread { baslat(false) } }
        /** Bilerek dağılma: bu süre dağılma örneği olarak öğrenilir. */
        @JavascriptInterface fun dagilmaBasla(): String = Merkez.dagilmaBasla()

        @JavascriptInterface fun fotoBasla(adet: Int, gecikme: Int): String = Merkez.fotoBasla(adet, gecikme)
        @JavascriptInterface fun fotoSeri(dagilma: Boolean, adet: Int, gecikme: Int, ara: Int): String = Merkez.fotoSeri(dagilma, adet, gecikme, ara)
        @JavascriptInterface fun foto(): String = Merkez.fotoJson()

        /** İleri eğitim. Ölçüm kapalıysa onu da başlatır. */
        @JavascriptInterface
        fun ileriBasla(isi: Int, surdur: Boolean): String = Merkez.ileriBasla(isi, surdur).also { m -> if (m.isEmpty() && !Merkez.calisiyor) runOnUiThread { baslat(false) } }
        /** Serbest eğitimi açar, kapatılana dek açık kalır. Ölçüm kapalıysa onu da başlatır. */
        @JavascriptInterface
        fun serbestBasla(isi: Int): String = Merkez.serbestBasla(isi).also { m -> if (m.isEmpty() && !Merkez.calisiyor) runOnUiThread { baslat(false) } }
        @JavascriptInterface fun serbestListesi(): String = Merkez.serbestListesi()
        @JavascriptInterface fun serbestSil(isi: Int, yer: Int): String = Merkez.serbestSil(isi, yer)
        @JavascriptInterface fun ileriListesi(): String = Merkez.ileriListesi()
        @JavascriptInterface fun ag(): String = Merkez.agJson()
        /** Beş üyenin eğitim durumu. Saniyede bir çağrılabilir. */
        @JavascriptInterface fun egitimDurumu(): String = Merkez.egitimDurumu()
        /** Eksik örnekler, en çok üç satır. */
        @JavascriptInterface fun egitimOnerileri(): String = Merkez.egitimOnerileri()
        @JavascriptInterface fun agYinele(): String = Merkez.agYinele()
        @JavascriptInterface fun ileriResim(no: Int): String = Merkez.ileriResim(no)
        @JavascriptInterface fun ileriEtiketle(no: Int, dagilma: Boolean): Int = Merkez.ileriEtiketle(no, dagilma)
        @JavascriptInterface fun ileriHazirla(): String = Merkez.ileriHazirla()
        @JavascriptInterface fun ileriAn(satir: Int, k: Int): String = Merkez.ileriAn(satir, k)
        @JavascriptInterface fun ileriSinir(satir: Int, dagilma: Boolean) = Merkez.ileriSinir(satir, dagilma)
        @JavascriptInterface fun ileriAdlandir(satir: Int, ad: Int) = Merkez.ileriAdlandir(satir, ad)
        @JavascriptInterface fun ileriKotuye(): String = Merkez.ileriKotuye()
        @JavascriptInterface fun ileriSil(isi: Int, yer: Int): String = Merkez.ileriSil(isi, yer)
        @JavascriptInterface fun egitimGecmisi(): String = Merkez.egitimGecmisi()
        /** Tek bir eğitim. kimlik: listedeki satırınki; liste eskidiyse hiçbir şey silinmez. */
        @JavascriptInterface fun egitimSatiriSil(isi: Int, yer: Int, tur: String, kimlik: String): String = Merkez.egitimSatiriSil(isi, yer, tur, kimlik)
        /** Verilen yanıtlar, en yeni üstte. sayfa: 0'dan başlar. */
        @JavascriptInterface fun yanitListesi(sayfa: Int): String = Merkez.yanitListesi(sayfa)
        /** etiket: 0 çalışıyordum, 1 kısmen, 2 dalmıştım. Boş metin: oldu. kimlik listedekidir; liste eskidiyse hiçbir şey değişmez. */
        @JavascriptInterface fun yanitDuzelt(kimlik: String, etiket: Int): String = Merkez.yanitDuzelt(kimlik, etiket)
        @JavascriptInterface fun yanitSil(kimlik: String): String = Merkez.yanitSil(kimlik)
        /** Son yedi günün 1-30 dakikalık bir aralığı. etiket: 0 çalışıyordum, 2 dalmıştım. Saatler ms, metin olarak. */
        @JavascriptInterface fun araligaEtiket(bas: String, son: String, etiket: Int): String = Merkez.araligaEtiket(bas.toDoubleOrNull()?.toLong() ?: 0L, son.toDoubleOrNull()?.toLong() ?: 0L, etiket)
        @JavascriptInterface fun fotoResim(id: Int): String = Merkez.fotoResim(id)
        @JavascriptInterface fun fotoEtiketle(id: Int, dagilma: Boolean, emin: Boolean): String = Merkez.fotoEtiketle(id, dagilma, emin)
        @JavascriptInterface fun fotoAt(id: Int) = Merkez.fotoAt(id)
        @JavascriptInterface fun fotoKapat() = runOnUiThread { this@AnaEkran.fotoKapat() }
        @JavascriptInterface fun gozBasla(): String { runOnUiThread { yeriOlc() }; return Merkez.gozBasla() }
        @JavascriptInterface fun konumBasla(): String = if (bolunmus) "Önce tam ekrana geç" else Merkez.konumBasla()
        @JavascriptInterface fun konumBitir(): String = Merkez.konumBitir()
        @JavascriptInterface fun gozNokta(u: Double, v: Double) { if (u < 0) { Merkez.gozNokta(-1f, -1f); return }; val y = sayfaYeri; Merkez.gozNokta(y[0] + u.toFloat() * y[2], y[1] + v.toFloat() * y[3]) }
        @JavascriptInterface fun gozBitir(): String = Merkez.gozBitir()
        @JavascriptInterface fun gozVazgec() = Merkez.gozVazgec()

        @JavascriptInterface
        fun metin(ad: String, m: String) {
            when (ad) {
                "isEkle" -> Merkez.isEkle(m)
                "alanEkle" -> Merkez.alanEkle(m)
                "yerAdla" -> m.split(':', limit = 2).let { if (it.size == 2) Merkez.yerAdla(it[0].toIntOrNull() ?: 0, it[1]) }
                "egitimSil" -> Merkez.egitimSil(m)
            }
        }

        /** Sürüm kopyaları ve kopyaya dönülürken bırakılan hâller. */
        @JavascriptInterface fun kopyalar(): String = EgitimDosyasi.kopyalarJson(applicationContext)

        /** Hazırlık bitince uygulama yeniden açılır. Boş: başladı, sonucu bilgi() ile gelir. */
        @JavascriptInterface
        fun kopyayaDon(ad: String): String {
            if (Merkez.calisiyor || Merkez.hazirlik) return "Önce ölçümü durdur"
            if (Merkez.aktariliyor) return "Yükleniyor"
            runOnUiThread { bilgi("Kopya hazırlanıyor") }
            thread(name = "kopya") {
                val m = EgitimDosyasi.kopyayaDon(applicationContext, ad)
                runOnUiThread { if (m.isEmpty()) EgitimDosyasi.yenidenBasla(this@AnaEkran) else if (!isDestroyed) bilgi(m) }
            }
            return ""
        }

        /** Boş: silindi. */
        @JavascriptInterface fun kopyaSil(ad: String): String = EgitimDosyasi.kopyaSil(applicationContext, ad)

        @JavascriptInterface fun ayarlar(): String = Merkez.ayar.json().toString()

        @JavascriptInterface
        fun onizleme(): String {
            OlcumServisi.onizlemeIstegi = android.os.SystemClock.uptimeMillis()
            return OlcumServisi.onizleme ?: ""
        }

        @JavascriptInterface
        fun ayarYaz(j: String) {
            val once = Merkez.ayar.dikkat; val kam = Merkez.ayar.onKamera
            Merkez.ayar.yaz(JSONObject(j))
            Merkez.ayarDegisti(once)
            runOnUiThread {
                ekraniTut()
                Hatirlatici.kur(this@AnaEkran)
                Merkez.dinleyici?.degisti()
                if (Merkez.calisiyor && (kam != Merkez.ayar.onKamera || once != Merkez.ayar.dikkat)) servis(OlcumServisi.KAMERA)
            }
        }

        @JavascriptInterface
        fun komut(ad: String, deger: Int) = runOnUiThread {
            when (ad) {
                "basla" -> baslat(deger == 1)
                "duraklat" -> servis(OlcumServisi.DURAKLAT)
                "devam" -> servis(OlcumServisi.DEVAM)
                "durdur" -> servis(OlcumServisi.DURDUR)
                "mola" -> Merkez.mola(if (deger > 0) deger else Merkez.ayar.mola)
                "molaBitir" -> Merkez.molayiBitir()
                "derinBitir" -> { Merkez.derinBitir(); derinGorunum() }
                "derinOzetKapat" -> Merkez.derinOzetKapat()
                "derinGorunum" -> derinGorunum()
                "derinYanit" -> Merkez.derinYanitla(deger)
                "yanit" -> Merkez.yanitla(deger)
                "degerlendir" -> Merkez.degerlendir(deger)
                "atla" -> Merkez.ogrenmeyiAtla()
                "isSec" -> Merkez.isSec(deger)
                "isSil" -> Merkez.isSil(deger)
                "alanSil" -> Merkez.alanSil(deger)
                "egitimVazgec" -> Merkez.egitimVazgec()
                "ogretimBitir" -> Merkez.ogretimBitir()
                "ileriYanit" -> Merkez.ileriYanitla(deger)
                "serbestBitir" -> Merkez.serbestBitir()
                "ileriDagilmaBitir" -> Merkez.ileriDagilmaBitir()
                "ileriBitir" -> Merkez.ileriBitir()
                "ileriKapat" -> Merkez.ileriVazgec()
                "ileriSonuc" -> Merkez.ileriSonuc(deger == 1)
                "ileriYarimSil" -> Merkez.ileriYarimSil()
                "agSil" -> Merkez.agSifirla()
                "fotoGeriAl" -> Merkez.fotoSil(false)
                "fotoSil" -> Merkez.fotoSil(true)
                "fotoDur" -> Merkez.fotoDur()
                "seriEkle" -> Merkez.seriCelisen(true)
                "seriCikar" -> Merkez.seriCelisen(false)
                "seriSonGeriAl" -> Merkez.seriGeriAl(false)
                "seriGeriAl" -> Merkez.seriGeriAl(true)
                "yerSil" -> if (!Merkez.yerSil(deger)) bilgi("Bu açı şu an kullanılıyor")
                "alanOgren" -> Merkez.alanOgren(deger)
                "modelSil" -> if (Merkez.aktariliyor) bilgi("Yükleniyor") else { Merkez.modeliSifirla(); EgitimDosyasi.kopyalariSil(this@AnaEkran); bilgi("Yanıtlar silindi") }
                "sil" -> if (Merkez.calisiyor) bilgi("Önce ölçümü durdur") else if (Merkez.aktariliyor) bilgi("Yükleniyor")
                else { Merkez.kayitlariSil(); OtoYedek.hepsiniSil(this@AnaEkran); EgitimDosyasi.kopyalariSil(this@AnaEkran); bilgi("Kayıtlar silindi") }
                "sesDene" -> if (!Ses(this@AnaEkran).cal(Merkez.ayar.sesTuru, Merkez.ayar.sesDuzeyi)) bilgi("Kulaklık bağlı değil")
                "csv" -> dosyaOlustur("cinar-kayitlar.csv", "text/csv") { Merkez.depo.csv() }
                "rapor" -> dosyaOlustur("cinar-rapor.html", "text/html") { Merkez.raporHtml() }
                "oturumCsv" -> dosyaOlustur("cinar-oturumlar.csv", "text/csv") { Merkez.oturumCsv() }
                "dakikaCsv" -> dosyaOlustur("cinar-dakikalar.csv", "text/csv") { Merkez.dakikaCsv() }
                "yedek" -> egitimYaz(false)
                "egitimAktar" -> egitimYaz(true)
                "yukleEkle", "yukleDegistir" -> if (Merkez.calisiyor) bilgi("Önce ölçümü durdur")
                else dene(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), if (ad == "yukleEkle") OKU_EKLE else OKU)
                "ustIzin" -> if (!Settings.canDrawOverlays(this@AnaEkran)) dene(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")), 0)
                "kullanimIzin" -> if (!uygulamalar.izinVar()) dene(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS), 0)
                "sessizIzin" -> if (!Sessizlik(this@AnaEkran).izinVar) dene(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), 0)
                "bildirimIzin" -> if (!izin("bildirim")) {
                    if (Build.VERSION.SDK_INT >= 33 && Merkez.ayar.oku("bildirimSoruldu") == null) { Merkez.ayar.sakla("bildirimSoruldu", "1"); requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2) }
                    else dene(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName), 0)
                }
                "izinAyari" -> dene(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")), 0)
                "kesintiKapat" -> Kesinti.kapat()
                "surdur" -> surdur()
                "hataPaylas" -> {
                    val m = Kesinti.metin(this@AnaEkran)
                    if (m.isEmpty()) bilgi("Hata kaydı yok") else dene(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m), null), 0)
                }
                "pilAyari" -> if (pilSerbest()) bilgi("Pil kısıtlaması kapalı") else dene(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")), 0)
            }
        }
    }

    companion object {
        @Volatile var gorunur = false
        @Volatile var bolunmus = false
        const val BASLA = "com.tarikbulbul.cinar.BASLA"
        const val SURDUR = "com.tarikbulbul.cinar.SURDUR"
        private const val ZEMIN = Color.BLACK or 0x0E1A2C
        private const val YAZ = 10; private const val OKU = 11; private const val OKU_EKLE = 12; private const val AKTAR = 13; private const val AKTAR_EGITIM = 14
    }
}

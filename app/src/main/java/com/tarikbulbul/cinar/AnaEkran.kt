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
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.window.OnBackInvokedDispatcher
import org.json.JSONObject

/** Tek ekran. Arayüz uygulamanın içindeki sayfadır, internete çıkmaz. */
class AnaEkran : Activity() {
    private lateinit var web: WebView
    private var izinSonrasi: (() -> Unit)? = null
    private var yazilacak: String? = null
    private var baslatIstegi = false
    private lateinit var uygulamalar: AcikUygulama
    /** Sayfanın ekrandaki yeri, ekran oranı: sol, üst, en, boy. Göz ayarı için. */
    @Volatile private var sayfaYeri = floatArrayOf(0f, 0f, 1f, 1f)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(durum: Bundle?) {
        super.onCreate(durum)
        Merkez.kur(this)
        uygulamalar = AcikUygulama(this)
        Sessizlik(this).let { if (!Merkez.calisiyor) it.ayarla(false) }
        Hatirlatici.kur(this)
        baslatIstegi = durum == null && intent?.action == BASLA
        if (intent?.action == "DENE") Thread {
            fun yaz(m: String) { android.util.Log.i("Cinar", "DENE " + m) }
            try {
                val m = Merkez
                val y1 = m.depo.yedek(m.ayar.json(), m.isler.yedek())
                val t = System.nanoTime(); val e1 = m.egitimJson(); yaz("egitim ${(System.nanoTime() - t) / 1_000_000} ms " + e1)
                val i1 = m.islerJson(); yaz(i1); yaz(m.haftaJson())
                m.kayitlariSil(); yaz("silindi: " + m.islerJson())
                val n = m.yedekYukle(y1); val y2 = m.depo.yedek(m.ayar.json(), m.isler.yedek())
                yaz("yedek: aralık $n, aynı ${y1 == y2}, egitim ${e1 == m.egitimJson()}, isler ${i1 == m.islerJson()}, boy ${y1.length}")
                m.isEkle("Proje: \"A\" & <b>"); val no = m.isler.secili.id; m.alanEkle("Defter"); m.isSec(1); m.isSil(no); m.isEkle("İkinci"); yaz("iş no $no -> ${m.isler.secili.id}"); val k = m.isler.secili.id; m.isSec(1); m.isSil(k)
                m.ayar.yaz(JSONObject().put("rahatsiz", true).put("uygulamaTani", true).put("olmayan", 1))
                yaz("tamam " + m.ayar.json().getBoolean("rahatsiz"))
            } catch (e: Throwable) { android.util.Log.e("Cinar", "DENE", e) }
        }.start()
        web = WebView(this).apply {
            setBackgroundColor(ZEMIN)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.textZoom = 100
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
                override fun onPageFinished(v: WebView, u: String) { istegiYap() }
            }
            addJavascriptInterface(Kopru(), "Cinar")
            loadUrl("file:///android_asset/arayuz/index.html")
        }
        web.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> yeriOlc() }
        val kok = FrameLayout(this).apply {
            setBackgroundColor(ZEMIN)
            addView(web, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            setOnApplyWindowInsetsListener { v, i ->
                val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(b.left, b.top, b.right, b.bottom)
                WindowInsets.CONSUMED
            }
        }
        setContentView(kok)
        window.insetsController?.setSystemBarsAppearance(0, android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { geri() }
        }
    }

    private fun yeriOlc() {
        val b = windowManager.maximumWindowMetrics.bounds
        val p = IntArray(2)
        web.getLocationOnScreen(p)
        if (b.width() > 0 && b.height() > 0) sayfaYeri = floatArrayOf(p[0].toFloat() / b.width(), p[1].toFloat() / b.height(), web.width.toFloat() / b.width(), web.height.toFloat() / b.height())
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        if (i.action == BASLA) { baslatIstegi = true; istegiYap() }
    }

    /** Hızlı kutudan ya da kısayoldan gelindiyse ölçümü başlatır. */
    private fun istegiYap() {
        if (!baslatIstegi || web.progress < 100) return
        baslatIstegi = false
        if (!Merkez.calisiyor) web.postDelayed({ baslat(false) }, 300)
    }

    @Deprecated("Android 13 öncesi için")
    override fun onBackPressed() = geri()

    /** Açık pencere varsa onu kapatır, yoksa uygulamayı arkaya alır. Ölçüm sürer. */
    private fun geri() = web.evaluateJavascript("window.geri ? geri() : false") { if (it != "true") moveTaskToBack(true) }

    override fun onResume() {
        super.onResume()
        gorunur = true
        web.onResume()
        ekraniTut()
        Merkez.dinleyici?.degisti()
    }

    override fun onPause() {
        gorunur = false
        web.onPause()
        Merkez.dinleyici?.degisti()
        super.onPause()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    private fun ekraniTut() {
        if (Merkez.ayar.ekranAcik && Merkez.calisiyor) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ---- Komutlar ----

    private fun servis(eylem: String) { startService(OlcumServisi.niyet(this, eylem)) }

    private fun baslat(son: Boolean) {
        val istenecek = ArrayList<String>()
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) istenecek.add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            Merkez.ayar.oku("bildirimSoruldu") == null
        ) { istenecek.add(Manifest.permission.POST_NOTIFICATIONS); Merkez.ayar.sakla("bildirimSoruldu", "1") }
        val git = {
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

    private fun js(k: String) = web.evaluateJavascript(k, null)
    private fun bilgi(m: String) = js("bilgi(${JSONObject.quote(m)})")

    private fun dosyaOlustur(ad: String, tur: String, icerik: String) {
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
        try {
            if (kod == YAZ) {
                contentResolver.openOutputStream(yer, "wt")?.use { it.write((yazilacak ?: "").toByteArray()) }
                bilgi("Kaydedildi")
            } else if (kod == OKU) {
                val m = contentResolver.openInputStream(yer)?.use { it.readBytes().decodeToString() } ?: return
                val n = Merkez.yedekYukle(m)
                bilgi("$n aralık yüklendi")
                js("ayarlariYenile()")
            }
        } catch (e: Exception) {
            bilgi(if (kod == OKU) "Bu dosya Çınar yedeği değil" else "Kaydedilemedi")
        }
        yazilacak = null
    }

    /** Sayfanın çağırdığı işlevler. */
    inner class Kopru {
        @JavascriptInterface fun durum(): String = Merkez.durumJson()
        @JavascriptInterface fun gecmis(gun: Int): String = Merkez.gecmisJson(gun.coerceIn(1, 60))
        @JavascriptInterface fun alan(): String = Merkez.alanJson()
        @JavascriptInterface fun isler(): String = Merkez.islerJson()
        @JavascriptInterface fun hafta(): String = Merkez.haftaJson()
        @JavascriptInterface fun uygulamalar(): String = uygulamalar.liste()
        @JavascriptInterface fun uygulamaSec(paket: String, evet: Boolean) = uygulamalar.sec(paket, evet)
        @JavascriptInterface fun izin(ad: String): Boolean = when (ad) {
            "kullanim" -> uygulamalar.izinVar()
            "sessiz" -> Sessizlik(this@AnaEkran).izinVar
            "ust" -> Settings.canDrawOverlays(this@AnaEkran)
            else -> false
        }

        @JavascriptInterface fun egitim(): String = Merkez.egitimJson()
        @JavascriptInterface fun egitimBasla(ad: String): String = Merkez.egitimBasla(ad)
        @JavascriptInterface fun gozBasla(): String { runOnUiThread { yeriOlc() }; return Merkez.gozBasla() }
        @JavascriptInterface fun gozNokta(u: Double, v: Double) { val y = sayfaYeri; Merkez.gozNokta(y[0] + u.toFloat() * y[2], y[1] + v.toFloat() * y[3]) }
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
                "yanit" -> Merkez.yanitla(deger)
                "degerlendir" -> Merkez.degerlendir(deger)
                "atla" -> Merkez.ogrenmeyiAtla()
                "isSec" -> Merkez.isSec(deger)
                "isSil" -> Merkez.isSil(deger)
                "alanSil" -> Merkez.alanSil(deger)
                "egitimVazgec" -> Merkez.egitimVazgec()
                "yerSil" -> if (!Merkez.yerSil(deger)) bilgi("Bu açı şu an kullanılıyor")
                "alanOgren" -> Merkez.alanOgren(deger)
                "modelSil" -> { Merkez.modeliSifirla(); bilgi("Yanıtlar silindi") }
                "sil" -> if (Merkez.calisiyor) bilgi("Önce ölçümü durdur") else { Merkez.kayitlariSil(); bilgi("Kayıtlar silindi") }
                "sesDene" -> if (!Ses(this@AnaEkran).cal(Merkez.ayar.sesTuru, Merkez.ayar.sesDuzeyi)) bilgi("Kulaklık bağlı değil")
                "csv" -> dosyaOlustur("cinar-kayitlar.csv", "text/csv", Merkez.depo.csv())
                "yedek" -> dosyaOlustur("cinar-yedek.json", "application/json", Merkez.depo.yedek(Merkez.ayar.json(), Merkez.isler.yedek()))
                "yukle" -> if (Merkez.calisiyor) bilgi("Önce ölçümü durdur")
                else dene(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OKU)
                "ustIzin" -> if (!Settings.canDrawOverlays(this@AnaEkran)) dene(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")), 0)
                "kullanimIzin" -> if (!uygulamalar.izinVar()) dene(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS), 0)
                "sessizIzin" -> if (!Sessizlik(this@AnaEkran).izinVar) dene(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), 0)
                "izinAyari" -> dene(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")), 0)
                "pilAyari" -> dene(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), 0)
            }
        }
    }

    companion object {
        @Volatile var gorunur = false
        const val BASLA = "com.tarikbulbul.cinar.BASLA"
        private const val ZEMIN = Color.BLACK or 0x0E1A2C
        private const val YAZ = 10; private const val OKU = 11
    }
}

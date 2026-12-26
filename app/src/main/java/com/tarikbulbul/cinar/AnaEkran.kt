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

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(durum: Bundle?) {
        super.onCreate(durum)
        Merkez.kur(this)
        web = WebView(this).apply {
            setBackgroundColor(ZEMIN)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.textZoom = 100
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
            }
            addJavascriptInterface(Kopru(), "Cinar")
            loadUrl("file:///android_asset/arayuz/index.html")
        }
        val kok = FrameLayout(this).apply {
            setBackgroundColor(ZEMIN)
            addView(web, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            setOnApplyWindowInsetsListener { v, i ->
                val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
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
                "ogren" -> Merkez.yenidenOgren(deger == 1)
                "modelSil" -> { Merkez.modeliSifirla(); bilgi("Yanıtlar silindi") }
                "sil" -> if (Merkez.calisiyor) bilgi("Önce ölçümü durdur") else { Merkez.kayitlariSil(); bilgi("Kayıtlar silindi") }
                "sesDene" -> if (!Ses(this@AnaEkran).cal(Merkez.ayar.sesTuru, Merkez.ayar.sesDuzeyi)) bilgi("Kulaklık bağlı değil")
                "csv" -> dosyaOlustur("cinar-kayitlar.csv", "text/csv", Merkez.depo.csv())
                "yedek" -> dosyaOlustur("cinar-yedek.json", "application/json", Merkez.depo.yedek(Merkez.ayar.json()))
                "yukle" -> if (Merkez.calisiyor) bilgi("Önce ölçümü durdur")
                else dene(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OKU)
                "ustIzin" -> if (!Settings.canDrawOverlays(this@AnaEkran)) dene(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")), 0)
                "izinAyari" -> dene(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")), 0)
                "pilAyari" -> dene(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), 0)
            }
        }
    }

    companion object {
        @Volatile var gorunur = false
        private const val ZEMIN = Color.BLACK or 0x0E1A2C
        private const val YAZ = 10; private const val OKU = 11
    }
}

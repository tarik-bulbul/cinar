package com.tarikbulbul.cinar

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.tarikbulbul.cinar.cekirdek.Etiket
import kotlin.math.hypot

/**
 * Serbest eğitimin öteki uygulamaların üstündeki penceresi. Yönerge varken büyük, soru varken düğmeli, arada küçüktür.
 * Açıkken ekran kapanmaz: yönerge ancak görünürse işe yarar. Çınar ekrandayken aynı şeyi sayfa gösterir.
 */
class YonergePencere(private val c: Context) {
    private val pencere = c.getSystemService(WindowManager::class.java)
    private val k = c.resources.displayMetrics.density
    private val kalin = yazi("kalin"); private val normal = yazi("normal")
    private var kutu: Kutu? = null
    val acik: Boolean get() = kutu != null

    private fun yazi(ad: String) = runCatching { Typeface.createFromAsset(c.assets, "arayuz/yazi-$ad.ttf") }.getOrDefault(Typeface.DEFAULT)
    private fun dp(n: Int) = (n * k).toInt()

    /** Ana iş parçacığında çağrılır. */
    fun yenile() {
        val g = if (AnaEkran.gorunur || !Merkez.calisiyor || !Settings.canDrawOverlays(c)) null else Merkez.serbestGorunum()
        if (g == null) { kaldir(); return }
        (kutu ?: ekle() ?: return).goster(g)
    }

    fun kaldir() { kutu?.let { runCatching { pencere.removeView(it) } }; kutu = null }

    private fun ekle(): Kutu? {
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.TRANSLUCENT,
        ).apply {
            // Yatayda ortadan, dikeyde üstten: pencere büyüyüp küçülürken yerinde kalır.
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = Merkez.ayar.oku("yonergeX")?.toIntOrNull() ?: 0; y = Merkez.ayar.oku("yonergeY")?.toIntOrNull() ?: dp(28)
            windowAnimations = android.R.style.Animation_Toast
        }
        val v = Kutu(p)
        return try { pencere.addView(v, p); kutu = v; v } catch (e: RuntimeException) { null }
    }

    private fun cinaraDon() { runCatching { c.startActivity(Intent(c, AnaEkran::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)) } }

    @SuppressLint("ViewConstructor")
    private inner class Kutu(private val p: WindowManager.LayoutParams) : LinearLayout(c) {
        private var anahtar = ""; private var sayi: TextView? = null
        private var dx = 0f; private var dy = 0f; private var ilkX = 0f; private var ilkY = 0f; private var surukle = false

        init { orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }

        private fun metin(m: String, boyut: Float, renk: Int, y: Typeface) = TextView(c).apply { text = m; textSize = boyut; setTextColor(renk); typeface = y; gravity = Gravity.CENTER; maxWidth = dp(440) }
        private fun zemin(renk: Int, kenar: Int) { background = GradientDrawable().apply { cornerRadius = 18 * k; setColor(renk); setStroke(dp(2), kenar) } }

        private fun dugmeler(l: List<Pair<String, () -> Unit>>) = LinearLayout(c).apply {
            for ((i, q) in l.withIndex()) addView(TextView(c).apply {
                text = q.first; textSize = 17f; typeface = normal; gravity = Gravity.CENTER; setTextColor(KEMIK); minHeight = dp(52); setPadding(dp(18), dp(8), dp(18), dp(8))
                background = GradientDrawable().apply { cornerRadius = 14 * k; setStroke(dp(2), KENAR) }
                setOnClickListener { q.second(); yenile() }
            }, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { if (i > 0) leftMargin = dp(8) })
        }

        fun goster(g: Merkez.SerbestGorunum) {
            val a = "${g.soru}|${g.no}|${g.yonerge}|${g.bekleyen}"
            val sayac = if (g.yonerge.isNotEmpty() && g.soru.isEmpty()) "${g.kalan}" else if (g.soru.isEmpty()) g.tanima.ifEmpty { "Serbest ${g.sure / 60_000} dk" } else ""
            if (a == anahtar) { sayi?.let { if (it.text != sayac) it.text = sayac }; return }
            anahtar = a; removeAllViews(); sayi = null
            val ust = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
            when {
                g.soru == "gordun" -> { zemin(ZEMIN, KENAR); setPadding(dp(22), dp(16), dp(22), dp(18))
                    addView(metin("Uyarıyı gördün mü?", 23f, KEMIK, kalin)); addView(metin(g.sorulan, 16f, SOLUK, normal))
                    addView(dugmeler(listOf("Gördüm, yaptım" to { Merkez.serbestGordu(0) }, "Geç gördüm" to { Merkez.serbestGordu(1) }, "Görmedim" to { Merkez.serbestGordu(2) })), ust) }
                g.soru == "ne" -> { zemin(ZEMIN, KENAR); setPadding(dp(22), dp(16), dp(22), dp(18))
                    addView(metin("Ne yapıyordun?", 23f, KEMIK, kalin))
                    addView(dugmeler(listOf("Odaktaydım" to { Merkez.serbestNe(Etiket.ODAK) }, "Kısmen" to { Merkez.serbestNe(Etiket.KISMEN) }, "Dağılmıştım" to { Merkez.serbestNe(Etiket.DAGILMA) })), ust) }
                g.soru == "an" -> { zemin(ZEMIN, KENAR); setPadding(dp(22), dp(16), dp(22), dp(18))
                    addView(metin("Bu anda çalışıyor muydun?", 23f, KEMIK, kalin))
                    addView(metin(java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(java.util.Date(g.saat)) + if (g.bekleyen > 0) ", ${g.bekleyen} soru daha" else "", 16f, SOLUK, normal))
                    addView(LinearLayout(c).apply { for (r in g.resimler) BitmapFactory.decodeByteArray(r, 0, r.size)?.let { b -> addView(ImageView(c).apply { setImageBitmap(b); if (Merkez.ayar.onKamera) scaleX = -1f }, LayoutParams(dp(130), dp(130)).apply { leftMargin = dp(3); rightMargin = dp(3) }) } }, ust)
                    addView(dugmeler(listOf("Odak" to { Merkez.serbestYanitla(Etiket.ODAK) }, "Kısmen" to { Merkez.serbestYanitla(Etiket.KISMEN) }, "Dağılma" to { Merkez.serbestYanitla(Etiket.DAGILMA) }, "Sonra" to { Merkez.serbestYanitla(Etiket.YOK) })), LayoutParams(ust)) }
                g.yonerge.isNotEmpty() -> { zemin(ZEMIN, if (g.dagilma) KEHRIBAR else YAPRAK); setPadding(dp(30), dp(14), dp(30), dp(16))
                    addView(metin(g.yonerge, 32f, KEMIK, kalin)); addView(metin(sayac, 24f, if (g.dagilma) KEHRIBAR else YAPRAK, kalin).also { sayi = it }) }
                else -> { zemin(ZEMIN, KENAR); setPadding(dp(16), dp(9), dp(16), dp(10)); addView(metin(sayac, 16f, SOLUK, normal).also { sayi = it }) }
            }
        }

        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { ilkX = e.rawX; ilkY = e.rawY; dx = p.x - e.rawX; dy = p.y - e.rawY; surukle = false }
                MotionEvent.ACTION_MOVE -> if (hypot(e.rawX - ilkX, e.rawY - ilkY) > 10 * k) surukle = true
            }
            return surukle
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(e.rawX - ilkX, e.rawY - ilkY) > 10 * k) surukle = true
                    if (surukle) { val b = pencere.currentWindowMetrics.bounds
                        val yan = ((b.width() - width) / 2).coerceAtLeast(0)
                        p.x = (e.rawX + dx).toInt().coerceIn(-yan, yan); p.y = (e.rawY + dy).toInt().coerceIn(0, (b.height() - height).coerceAtLeast(0)); runCatching { pencere.updateViewLayout(this, p) } }
                }
                MotionEvent.ACTION_UP -> if (surukle) { Merkez.ayar.sakla("yonergeX", p.x.toString()); Merkez.ayar.sakla("yonergeY", p.y.toString()) } else if (anahtar.startsWith("|")) cinaraDon()
            }
            return true
        }
    }

    private companion object {
        const val ZEMIN = 0xF51A1310.toInt(); const val KENAR = 0xFF5A4334.toInt()
        const val KEHRIBAR = 0xFFE0A458.toInt(); const val YAPRAK = 0xFF9DB865.toInt(); const val KEMIK = 0xFFF1E6D6.toInt(); const val SOLUK = 0xFFB9A48F.toInt()
    }
}

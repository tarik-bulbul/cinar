package com.tarikbulbul.cinar

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.tarikbulbul.cinar.cekirdek.Derin
import kotlin.math.hypot
import kotlin.random.Random

/** Derin çalışmanın öteki uygulamaların üstündeki iki penceresi: küçük Çınar ve kapalı uygulama perdesi. */
class DerinPencere(private val c: Context, private val uyg: DerinUygulamalar) {
    private val pencere = c.getSystemService(WindowManager::class.java)
    private val ses = c.getSystemService(AudioManager::class.java)
    private val ana = Handler(Looper.getMainLooper())
    private val k = c.resources.displayMetrics.density
    private val kalin = yazi("kalin"); private val normal = yazi("normal")
    private var hap: Hap? = null; private var kalan = 0L
    private var perde: View? = null; private var perdePaket = ""
    private var sureYazi: TextView? = null
    private var bitti = false
    // Perde açıkken arkadaki video ya da müzik durur.
    private val odak = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setOnAudioFocusChangeListener({ }, ana).build()

    private fun yazi(ad: String) = runCatching { Typeface.createFromAsset(c.assets, "arayuz/yazi-$ad.ttf") }.getOrDefault(Typeface.DEFAULT)

    /** engel: şu an açık olan kapalı uygulama. kalan: yine de açılan uygulamanın kalan süresi. Ana iş parçacığında çağrılır. */
    fun yenile(engel: String?, kalan: Long = 0) {
        this.kalan = kalan
        if (bitti || !Merkez.derinde || !Settings.canDrawOverlays(c)) { kaldir(); return }
        if (engel != null) { hapKaldir(); if (perdePaket != engel) { perdeKaldir(); perdeAc(engel) } }
        else { perdeKaldir(); if (AnaEkran.gorunur) hapKaldir() else hapGoster() }
        sureYazi?.text = Metin.sure(Merkez.derinSure)
    }

    fun kaldir() { hapKaldir(); perdeKaldir() }

    /** Servis kapanırken. Sıradaki yenileme artık pencere açamaz. */
    fun son() { bitti = true; kaldir() }

    fun cinaraDon() {
        val git = { runCatching { c.startActivity(Intent(c, AnaEkran::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)) }; Unit }
        // Bölünmüş ekranda yandaki uygulama kalmasın diye önce ana ekrana çıkılır.
        if (AnaEkran.bolunmus && AnaEkran.gorunur) {
            runCatching { c.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            ana.postDelayed(git, 450)
        } else git()
    }

    // ---- Küçük Çınar ----

    private fun hapGoster() {
        val h = hap ?: run {
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                // İlk yeri sağ kenarın ortası. Menüler çoğunlukla solda ve üsttedir.
                val e = pencere.currentWindowMetrics.bounds
                x = Merkez.ayar.oku("hapX")?.toIntOrNull() ?: (e.width() - (190 * k).toInt())
                y = Merkez.ayar.oku("hapY")?.toIntOrNull() ?: (e.height() * 0.45f).toInt()
            }
            val v = Hap(p)
            v.kucuk = Merkez.ayar.oku("hapKucuk") != null
            if (runCatching { pencere.addView(v, p) }.isFailure) return
            v.also { hap = it; it.post { it.sigdir() } }
        }
        h.goster()
    }

    private fun hapKaldir() { hap?.let { runCatching { pencere.removeView(it) } }; hap = null }

    /** Süreyi ve odağı gösterir. Dokununca Çınar'a döner, sürüklenir, kenara bırakılınca küçülür. */
    @SuppressLint("ViewConstructor")
    private inner class Hap(private val p: WindowManager.LayoutParams) : View(c) {
        var kucuk = false
        private val boy = (64 * k).toInt()
        private val zemin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF21A1310.toInt() }
        private val kenar = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * k; color = 0xFF5A4334.toInt() }
        private val iz = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4 * k; color = 0xFF3A2B23.toInt() }
        private val dolu = Paint(iz).apply { color = KEHRIBAR; strokeCap = Paint.Cap.ROUND }
        private val yazi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = KEMIK; typeface = kalin }
        private val ok = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f * k; color = 0xFFC9B7A0.toInt(); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private val yol = Path(); private val kutu = RectF()
        private var metin = ""; private var oran = 0f; private var kayX = 0f; private var kayY = 0f
        private var dx = 0f; private var dy = 0f; private var ilkX = 0f; private var ilkY = 0f; private var surukle = false

        init { contentDescription = "Çınar'a dön" }

        fun goster() {
            val dk = Merkez.derinSure / 60_000
            // Yine de açılan uygulamada kalan süre görünür ki perde habersiz inmesin.
            val geri = kalan > 0
            val m = if (geri) ((kalan + 999) / 1000).let { "${it / 60}:${"%02d".format(it % 60)}" }
                else if (kucuk) (if (dk < 60) "$dk" else "${dk / 60}:${"%02d".format(dk % 60)}") else Metin.sure(Merkez.derinSure)
            val o = if (geri) kalan / Derin.GECICI_SURE.toFloat() else Merkez.derinOran
            // Aynı pikseller saatlerce yanmasın diye içerik iki dakikada bir hafifçe kayar.
            val a = SystemClock.elapsedRealtime() / 120_000 % 8 * Math.PI / 4
            kayX = (Math.cos(a) * 2 * k).toFloat(); kayY = (Math.sin(a) * 2 * k).toFloat()
            if (m == metin && o == oran) return
            yazi.color = if (geri) KEHRIBAR else KEMIK
            val boyDegisti = m.length != metin.length
            metin = m; oran = o
            if (boyDegisti) requestLayout()
            invalidate()
        }

        override fun onMeasure(a: Int, b: Int) {
            yazi.textSize = (if (kucuk) (if (metin.length > 2) 15 else 19) else 22) * k
            setMeasuredDimension(if (kucuk) boy else (56 * k + yazi.measureText(metin) + 46 * k).toInt(), boy)
        }

        override fun onDraw(cv: Canvas) {
            val r = height / 2f
            cv.translate(kayX, kayY)
            kutu.set(3 * k, 3 * k, width - 3 * k, height - 3 * k)
            cv.drawRoundRect(kutu, r, r, zemin); cv.drawRoundRect(kutu, r, r, kenar)
            val h = if (kucuk) r - 8 * k else 13 * k
            val mx = if (kucuk) r else 32 * k
            kutu.set(mx - h, r - h, mx + h, r + h)
            cv.drawOval(kutu, iz)
            if (oran > 0) cv.drawArc(kutu, -90f, 360f * oran.coerceAtMost(1f), false, dolu)
            val yy = r - (yazi.ascent() + yazi.descent()) / 2
            if (kucuk) { yazi.textAlign = Paint.Align.CENTER; cv.drawText(metin, r, yy, yazi); return }
            yazi.textAlign = Paint.Align.LEFT
            cv.drawText(metin, 56 * k, yy, yazi)
            val ox = width - 25 * k
            yol.reset(); yol.moveTo(ox + 5 * k, r - 7 * k); yol.lineTo(ox - 3 * k, r); yol.lineTo(ox + 5 * k, r + 7 * k)
            cv.drawPath(yol, ok)
        }

        /** Ekran döndüyse ya da küçüldüyse pencere dışarıda kalmasın. */
        fun sigdir() {
            val e = pencere.currentWindowMetrics.bounds
            p.x = p.x.coerceIn(0, maxOf(0, e.width() - width)); p.y = p.y.coerceIn(0, maxOf(0, e.height() - height))
            runCatching { pencere.updateViewLayout(this, p) }
        }

        override fun onConfigurationChanged(y: android.content.res.Configuration?) { super.onConfigurationChanged(y); post { sigdir() } }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { ilkX = e.rawX; ilkY = e.rawY; dx = p.x - e.rawX; dy = p.y - e.rawY; surukle = false }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(e.rawX - ilkX, e.rawY - ilkY) > 8 * k) surukle = true
                    if (surukle) { p.x = (e.rawX + dx).toInt(); p.y = (e.rawY + dy).toInt(); runCatching { pencere.updateViewLayout(this, p) } }
                }
                MotionEvent.ACTION_UP -> if (surukle) {
                    val en = pencere.currentWindowMetrics.bounds.width()
                    kucuk = p.x < 12 * k || p.x + width > en - 12 * k
                    val sagda = p.x + width / 2 > en / 2
                    metin = ""; goster()
                    post {
                        if (kucuk) p.x = if (sagda) en - boy else 0
                        sigdir()
                        Merkez.ayar.sakla("hapX", p.x.toString()); Merkez.ayar.sakla("hapY", p.y.toString()); Merkez.ayar.sakla("hapKucuk", if (kucuk) "1" else null)
                    }
                } else cinaraDon()
            }
            return true
        }
    }

    // ---- Perde ----

    private fun perdeKaldir() {
        val p = perde ?: return
        Log.i("Cinar", "perde kapandı")
        ana.removeCallbacksAndMessages(SAYAC)
        runCatching { pencere.removeView(p) }
        ses.abandonAudioFocusRequest(odak)
        perde = null; perdePaket = ""; sureYazi = null
    }

    private fun perdeAc(paket: String) {
        val dp = { n: Int -> (n * k).toInt() }
        val kok = FrameLayout(c).apply { background = null; isClickable = true; addView(Toprak(c), FrameLayout.LayoutParams(-1, -1)) }
        val ic = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(28), dp(28), dp(28), dp(28)) }
        val metin = { m: String, boyut: Float, renk: Int, yazi: Typeface -> TextView(c).apply { text = m; textSize = boyut; setTextColor(renk); typeface = yazi; gravity = Gravity.CENTER } }
        ic.addView(ImageView(c).apply {
            setImageDrawable(uyg.simge(paket)); alpha = 0.55f
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }, LinearLayout.LayoutParams(dp(64), dp(64)))
        ic.addView(metin(uyg.ad(paket), 27f, KEMIK, kalin), aralik(dp(14)))
        ic.addView(metin("Derin çalışmada kapalı", 18f, SOLUK, normal), aralik(dp(2)))
        ic.addView(metin(Metin.sure(Merkez.derinSure), 44f, KEMIK, kalin).also { sureYazi = it }, aralik(dp(26)))
        ic.addView(dugme("Çınar'a dön", true) {
            // Çınar'ın üstünde açılır pencere varsa kapatılabilsin.
            if (AnaEkran.gorunur && !AnaEkran.bolunmus) Merkez.derinArala(paket)
            cinaraDon()
        }, LinearLayout.LayoutParams(dp(300), dp(58)).apply { topMargin = dp(26) })
        val secili = uyg.secilenler()
        if (secili.isNotEmpty()) ic.addView(LinearLayout(c).apply {
            gravity = Gravity.CENTER
            for (p in secili) addView(ImageView(c).apply {
                setImageDrawable(uyg.simge(p)); contentDescription = uyg.ad(p); setPadding(dp(5), dp(5), dp(5), dp(5)); setOnClickListener { uyg.ac(p) }
            }, LinearLayout.LayoutParams(0, dp(58), 1f).apply { width = 0 })
        }, LinearLayout.LayoutParams(dp(minOf(58 * secili.size, 344)), dp(58)).apply { topMargin = dp(18) })
        // Yine de açmak mümkün, ama beklemek gerekir. Her açışta bekleme uzar.
        val yine = dugme("Yine de aç", false) { }
        yine.setOnClickListener { say(yine, paket, Merkez.derinBekleme) }
        ic.addView(yine, LinearLayout.LayoutParams(dp(300), dp(52)).apply { topMargin = dp(26) })
        kok.addView(ic, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        val p = WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.OPAQUE,
        ).apply { fitInsetsTypes = 0; layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; windowAnimations = android.R.style.Animation_Toast }
        if (runCatching { pencere.addView(kok, p) }.isFailure) return
        perde = kok; perdePaket = paket
        Log.i("Cinar", "perde açıldı: $paket")
        ses.requestAudioFocus(odak)
    }

    private fun aralik(ust: Int) = LinearLayout.LayoutParams(-2, -2).apply { topMargin = ust }

    private fun dugme(m: String, dolu: Boolean, is_: () -> Unit) = TextView(c).apply {
        text = m; textSize = if (dolu) 19f else 17f; typeface = if (dolu) kalin else normal; gravity = Gravity.CENTER
        setTextColor(if (dolu) 0xFF24170D.toInt() else SOLUK)
        background = GradientDrawable().apply { cornerRadius = 14 * k; if (dolu) setColor(KEHRIBAR) else setStroke((2 * k).toInt(), 0xFF4A382D.toInt()) }
        setOnClickListener { is_() }
    }

    private fun say(b: TextView, paket: String, kalan: Int) {
        b.setOnClickListener(null)
        if (kalan > 0) {
            b.text = "Yine de aç, $kalan sn"
            ana.postDelayed({ say(b, paket, kalan - 1) }, SAYAC, 1000)
        } else {
            b.text = "3 dakika aç"
            b.setTextColor(KEMIK)
            b.setOnClickListener { Merkez.derinYineAc(paket); perdeKaldir() }
        }
    }

    /** Toprak katmanları ve kökler. */
    private class Toprak(c: Context) : View(c) {
        private val f = Paint(); private val kok = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val yol = Path()
        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            f.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(0xFF2B1F19.toInt(), 0xFF1A1310.toInt(), 0xFF0E0A09.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            cv.drawRect(0f, 0f, w, h, f)
            val r = Random(11); val b = minOf(w, h)
            for (i in 0 until 15) {
                val yon = i / 14f * 2 - 1
                kok.color = Color.argb(60 + r.nextInt(60), 122, 88, 62); kok.strokeWidth = b * (0.004f + r.nextFloat() * 0.012f)
                val x0 = w / 2 + yon * b * 0.05f; val x1 = w / 2 + yon * w * (0.42f + r.nextFloat() * 0.16f); val y1 = h * (0.24f + r.nextFloat() * 0.72f) * (1.15f - kotlin.math.abs(yon) * 0.45f)
                yol.reset(); yol.moveTo(x0, -4f); yol.cubicTo(x0 + yon * b * 0.05f, y1 * 0.4f, x1 - yon * b * 0.2f, y1 * 0.5f, x1, y1)
                cv.drawPath(yol, kok)
            }
            // Yazılar okunur kalsın diye orta bölüm koyulaşır.
            f.shader = android.graphics.RadialGradient(w / 2, h / 2, b * 0.62f, intArrayOf(0xE6130D0B.toInt(), 0x00130D0B), null, Shader.TileMode.CLAMP)
            cv.drawRect(0f, 0f, w, h, f)
        }
    }

    private companion object {
        const val KEHRIBAR = 0xFFE0A458.toInt(); const val KEMIK = 0xFFF1E6D6.toInt(); const val SOLUK = 0xFFB9A48F.toInt()
        val SAYAC = Any()
    }
}

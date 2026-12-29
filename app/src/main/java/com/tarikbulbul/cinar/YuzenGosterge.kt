package com.tarikbulbul.cinar

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.tarikbulbul.cinar.cekirdek.Durum
import kotlin.math.hypot

/** Başka uygulamaların üstünde duran küçük gösterge: oturuş dakikası ve odak halkası. */
class YuzenGosterge(private val c: Context) {
    private val pencere = c.getSystemService(WindowManager::class.java)
    private var gorunum: Halka? = null

    /** Ana iş parçacığında çağrılır. */
    fun yenile() {
        val istenen = Merkez.ayar.yuzen && Merkez.calisiyor && !Merkez.derinde && !Merkez.serbestSuruyor && !AnaEkran.gorunur && Settings.canDrawOverlays(c)
        if (!istenen) { kaldir(); return }
        val g = gorunum ?: ekle() ?: return
        val (an, _, puan) = Merkez.ozet()
        val mola = Merkez.mola
        g.goster(
            when {
                mola > 0 -> "${mola / 60_000 + 1}"
                an.durum == Durum.MASADA -> "${an.seri / 60_000}"
                an.durum == Durum.DISARIDA -> "${an.disarida / 60_000}"
                else -> "–"
            },
            puan, an.durum == Durum.MASADA && mola == 0L,
        )
    }

    fun kaldir() {
        gorunum?.let { runCatching { pencere.removeView(it) } }
        gorunum = null
    }

    private fun ekle(): Halka? {
        val boy = (56 * c.resources.displayMetrics.density).toInt()
        val p = WindowManager.LayoutParams(
            boy, boy, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Merkez.ayar.oku("yuzenX")?.toIntOrNull() ?: boy / 4
            y = Merkez.ayar.oku("yuzenY")?.toIntOrNull() ?: boy * 2
        }
        val h = Halka(c, pencere, p)
        return try { pencere.addView(h, p); gorunum = h; h } catch (e: RuntimeException) { null }
    }

    @SuppressLint("ViewConstructor")
    private class Halka(c: Context, private val pencere: WindowManager, private val p: WindowManager.LayoutParams) : View(c) {
        private val k = c.resources.displayMetrics.density
        private val zemin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6211A18.toInt() }
        private val iz = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4 * k; color = 0xFF4A3D37.toInt() }
        private val dolu = Paint(iz).apply { color = 0xFF9DB865.toInt(); strokeCap = Paint.Cap.ROUND }
        private val yazi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF1F3EA.toInt(); textAlign = Paint.Align.CENTER; textSize = 18 * k
            typeface = runCatching { android.graphics.Typeface.createFromAsset(c.assets, "arayuz/yazi-kalin.ttf") }.getOrNull()
        }
        private val kutu = RectF()
        private var metin = ""; private var puan = -1
        private var dx = 0f; private var dy = 0f; private var ilkX = 0f; private var ilkY = 0f; private var surukle = false

        fun goster(m: String, p: Int, parlak: Boolean) {
            if (m == metin && p == puan) return
            metin = m; puan = p
            alpha = if (parlak) 1f else 0.7f
            invalidate()
        }

        override fun onDraw(cv: Canvas) {
            val r = width / 2f
            cv.drawCircle(r, r, r - k, zemin)
            kutu.set(5 * k, 5 * k, width - 5 * k, height - 5 * k)
            cv.drawArc(kutu, 0f, 360f, false, iz)
            if (puan > 0) cv.drawArc(kutu, -90f, 3.6f * puan, false, dolu)
            cv.drawText(metin, r, r - (yazi.ascent() + yazi.descent()) / 2, yazi)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { ilkX = e.rawX; ilkY = e.rawY; dx = p.x - e.rawX; dy = p.y - e.rawY; surukle = false }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(e.rawX - ilkX, e.rawY - ilkY) > 8 * k) surukle = true
                    if (surukle) { p.x = (e.rawX + dx).toInt(); p.y = (e.rawY + dy).toInt(); pencere.updateViewLayout(this, p) }
                }
                MotionEvent.ACTION_UP -> if (surukle) {
                    Merkez.ayar.sakla("yuzenX", p.x.toString()); Merkez.ayar.sakla("yuzenY", p.y.toString())
                } else {
                    context.startActivity(Intent(context, AnaEkran::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                }
            }
            return true
        }
    }
}

package com.tarikbulbul.cinar

import android.app.Activity
import android.app.Instrumentation
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.os.Bundle

/** Gerçek MediaPipe ile bir portre üstünde deneme. */
class Dene : Instrumentation() {
    private val b = Bundle()
    override fun onCreate(a: Bundle?) { super.onCreate(a); start() }
    override fun onStart() {
        try { calis() } catch (e: Throwable) { b.putString("HATA", e.stackTraceToString()) }
        finish(Activity.RESULT_OK, b)
    }

    private fun calis() {
        val p = BitmapFactory.decodeStream(context.assets.open("portre.jpg"))
        b.putString("portre", "${p.width}x${p.height}")
        val al = Algilayici(targetContext)
        al.kisiBulucuKur(); al.yuzBulucuKur()
        val tam = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888)
        val c = Canvas(tam); c.drawColor(Color.rgb(150, 140, 130))
        val en = 250f * p.width / p.height
        c.drawBitmap(p, null, RectF(240 - en / 2, 20f, 240 + en / 2, 270f), null)
        repeat(3) { al.nesneler(tam) }
        val t0 = System.nanoTime()
        val n = al.nesneler(tam)
        b.putString("nesne", "kisi=" + n.kisiler.joinToString { "%.2f [%.2f %.2f %.2f %.2f]".format(it.puan, it.x, it.y, it.en, it.boy) } + " tel=${n.telefonlar.size} ms=${(System.nanoTime() - t0) / 1_000_000}")
        val yuz = Bitmap.createBitmap(416, 416, Bitmap.Config.ARGB_8888)
        val k = minOf(p.width, p.height)
        for (ayna in listOf(false, true)) {
            val cy = Canvas(yuz); cy.drawColor(Color.GRAY)
            if (ayna) cy.scale(-1f, 1f, 208f, 208f)
            cy.drawBitmap(p, android.graphics.Rect((p.width - k) / 2, 0, (p.width + k) / 2, k), RectF(0f, 0f, 416f, 416f), null)
            var s: com.tarikbulbul.cinar.cekirdek.Bakis? = null
            val t1 = System.nanoTime()
            for (i in 0 until 20) s = al.yuz(yuz, (if (ayna) 10_000L else 1_000L) + i * 125L, 0.3f)
            b.putString("yuz ayna=$ayna", s?.let { "x=%.1f y=%.1f kafa=%.1f %.1f kapali=%.2f boyut=%.3f".format(it.x, it.y, it.kafaX, it.kafaY, it.kapali, it.boyut) } + " kutu=${al.yuzKutusu?.joinToString { "%.2f".format(it) }} ms=${(System.nanoTime() - t1) / 20_000_000}")
        }
        al.kapat()
        b.putString("son", "tamam")
    }
}

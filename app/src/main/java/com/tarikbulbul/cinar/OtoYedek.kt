package com.tarikbulbul.cinar

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/** Haftada bir İndirilenler/Cinar klasörüne yedek yazar. Uygulama kaldırılsa da orada kalır. Son iki yedek durur. */
object OtoYedek {
    private const val AD = "otoYedekler"; private const val SON = "otoYedekAni"
    private const val ARALIK = 7 * 86_400_000L

    fun bak(context: Context) {
        val c = context.applicationContext
        val t = System.currentTimeMillis()
        val son = Merkez.ayar.oku(SON)?.toLongOrNull()
        if (!Merkez.ayar.otoYedek || son != null && t - son in 0 until ARALIK) return
        thread(name = "otoYedek", priority = Thread.MIN_PRIORITY) { synchronized(this) { yaz(c, t) } }
    }

    private fun yaz(c: Context, t: Long) {
        val son = Merkez.ayar.oku(SON)?.toLongOrNull()
        if (son != null && t - son in 0 until ARALIK || Merkez.depo.dilimler().size < 3) return
        try {
            val r = c.contentResolver
            val yer = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, "cinar-yedek-${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t))}.json")
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Cinar")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }) ?: return
            try {
                r.openOutputStream(yer, "wt")!!.use { it.write(Merkez.yedekMetni().toByteArray()) }
            } catch (e: Exception) { r.delete(yer, null, null); throw e }
            r.update(yer, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            val l = listOf(yer.toString()) + eskiler()
            l.drop(2).forEach { sil(c, it) }
            Merkez.ayar.sakla(AD, JSONArray(l.take(2)).toString()); Merkez.ayar.sakla(SON, t.toString())
        } catch (e: Exception) {
            Log.e("Cinar", "otomatik yedek alınamadı", e)
        }
    }

    private fun eskiler(): List<String> = Merkez.ayar.oku(AD)?.let { a -> runCatching { JSONArray(a).let { j -> List(j.length()) { j.getString(it) } } }.getOrNull() } ?: emptyList()
    private fun sil(c: Context, u: String) { runCatching { c.contentResolver.delete(Uri.parse(u), null, null) } }

    /** Kullanıcı bütün kayıtlarını silerse otomatik yedekler de gider. */
    fun hepsiniSil(c: Context) { eskiler().forEach { sil(c, it) }; Merkez.ayar.sakla(AD, null); Merkez.ayar.sakla(SON, null) }
}

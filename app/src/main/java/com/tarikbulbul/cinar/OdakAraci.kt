package com.tarikbulbul.cinar

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.tarikbulbul.cinar.cekirdek.Analiz
import java.io.File
import java.util.concurrent.Executors
import org.json.JSONObject

/**
 * Ana ekran aracı: bugünkü odak ve günlük hedefe kalan süre. Çizerken yalnız son yazılmış küçük özeti okur, [Merkez]i kurmaz: araç için bütün
 * kayıtlar açılmaz. Özet ölçüm sürerken yarım saatte bir, ölçüm durunca ve hedef değişince yazılır. Dosyası yedeklenmeyen klasördedir, sürüm kopyasına girmez.
 */
class OdakAraci : AppWidgetProvider() {
    override fun onUpdate(c: Context, y: AppWidgetManager, nolar: IntArray) = ciz(c)
    override fun onReceive(c: Context, i: Intent) { if (i.action == GUN) ciz(c) else super.onReceive(c, i) }
    override fun onDisabled(c: Context) { c.getSystemService(AlarmManager::class.java).cancel(gece(c)) }

    /** gun: özetin günü. Başka günde okunursa süreler sıfırdır. */
    private class Ozet(val gun: Long, val odak: Long, val masada: Long, val hedef: Long)

    companion object {
        private const val GUN = "com.tarikbulbul.cinar.ARAC_GUN"
        private const val ARALIK = 30 * 60_000L
        private val yazan = Executors.newSingleThreadExecutor { Thread(it, "arac").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
        @Volatile private var son = -ARALIK

        private fun dosya(c: Context) = File(c.noBackupFilesDir, "arac")
        private fun oku(c: Context): Ozet? = runCatching { dosya(c).readText().split(' ').map { it.toLong() }.let { Ozet(it[0], it[1], it[2], it[3]) } }.getOrNull()

        /** Ölçüm sürerken. Son yazmanın üstünden yarım saat geçmediyse bir şey yapmaz. */
        fun ara(c: Context) { if (SystemClock.elapsedRealtime() - son >= ARALIK) yenile(c) }

        /** Özet yoksa ya da hedef değiştiyse. */
        fun ayarDegisti(c: Context) { val u = c.applicationContext; yazan.execute { if (oku(u)?.hedef != Merkez.ayar.gunHedef) yaz(u) } }

        /** [Merkez] kurulduktan sonra çağrılır. Beklemez. */
        fun yenile(c: Context) { son = SystemClock.elapsedRealtime(); val u = c.applicationContext; yazan.execute { yaz(u) } }

        /** Kopyaya dönüldü: özet bırakılan hâlindir. Açılışta [ayarDegisti] yenisini yazar. */
        fun unut(c: Context) { dosya(c).delete() }

        private fun yaz(c: Context) {
            try {
                val g = JSONObject(Merkez.gecmisJson(1)).getJSONArray("gunler").getJSONObject(0)
                val f = dosya(c); val gecici = File(f.path + ".yeni")
                gecici.writeText("${g.getLong("gun")} ${g.getLong("odak")} ${g.getLong("masada")} ${Merkez.ayar.gunHedef}")
                if (gecici.renameTo(f)) ciz(c)
            } catch (e: Exception) { Log.e("Cinar", "araç özeti", e) }
        }

        private fun ciz(c: Context) {
            val y = AppWidgetManager.getInstance(c) ?: return; val ad = ComponentName(c, OdakAraci::class.java)
            if (y.getAppWidgetIds(ad).isEmpty()) return
            val t = System.currentTimeMillis(); val bugun = Analiz.gunBasi(t); val o = oku(c); val taze = o?.gun == bugun
            val hedef = o?.hedef ?: 0L; val kalan = hedef - if (taze) o!!.masada else 0L
            val g = RemoteViews(c.packageName, R.layout.odak_araci)
            g.setTextViewText(R.id.arac_sure, Metin.sure(if (taze) o!!.odak else 0L))
            g.setTextViewText(R.id.arac_hedef, if (kalan >= 60_000) "Hedefe ${Metin.sure(kalan)}" else "Hedef tamam")
            g.setViewVisibility(R.id.arac_hedef, if (hedef > 0) View.VISIBLE else View.GONE)
            g.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(c, 5, Intent(c, AnaEkran::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE))
            y.updateAppWidget(ad, g)
            // Gece yarısı dünün süresi kalkar. Uyandırmayan alarm: tablet uyuyorsa uyanmasını bekler.
            c.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, Analiz.gunEkle(bugun, 1), 10 * 60_000L, gece(c))
        }

        private fun gece(c: Context) = PendingIntent.getBroadcast(c, 9, Intent(c, OdakAraci::class.java).setAction(GUN), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}

package com.tarikbulbul.cinar

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

/** Pazar akşamı haftalık özet bildirimi. Tablet yeniden açılınca kendini yeniden kurar. */
class Hatirlatici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Merkez.kur(c)
        if (i.action == HAFTA && Merkez.ayar.haftalik) Merkez.haftaMetni()?.let { Bildirim(c).hafta(it) }
        // Tablet derin çalışma sürerken kapandıysa Rahatsız Etme açık kalmasın.
        if (i.action != HAFTA && !Merkez.calisiyor) Sessizlik(c).ayarla(false)
        kur(c)
    }

    companion object {
        private const val HAFTA = "com.tarikbulbul.cinar.HAFTA"

        fun kur(c: Context) {
            val a = c.getSystemService(AlarmManager::class.java)
            val p = PendingIntent.getBroadcast(c, 7, Intent(c, Hatirlatici::class.java).setAction(HAFTA), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (!Merkez.ayar.haftalik) { a.cancel(p); return }
            val z = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 20); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                while (get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY || timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
            }
            a.setWindow(AlarmManager.RTC_WAKEUP, z.timeInMillis, 30 * 60_000L, p)
        }
    }
}

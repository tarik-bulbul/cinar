package com.tarikbulbul.cinar

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

/** Pazar akşamı haftalık özet ve kullanıcının seçtiği günlerde çalışma saati. Tablet yeniden açılınca ve saat dilimi değişince kendini yeniden kurar. */
class Hatirlatici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Merkez.kur(c)
        when (i.action) {
            HAFTA -> if (Merkez.ayar.haftalik) Merkez.haftaMetni()?.let { Bildirim(c).hafta(it) }
            // Uyuyan tablette alarm saatlerce gecikebilir. Vakti geçen hatırlatma çıkmaz.
            CALISMA -> if (Merkez.ayar.hatirlat && !Merkez.calisiyor && !Merkez.hazirlik && System.currentTimeMillis() - i.getLongExtra(AN, 0L) in 0 until GEC) Bildirim(c).calisma()
            // Tablet derin çalışma sürerken kapandıysa Rahatsız Etme açık kalmasın.
            else -> if (!Merkez.calisiyor) Sessizlik(c).ayarla(false)
        }
        kur(c)
        // Yeni dilimde bugün başka saatte başlar.
        if (i.action == Intent.ACTION_TIMEZONE_CHANGED) OdakAraci.yenile(c)
    }

    companion object {
        private const val HAFTA = "com.tarikbulbul.cinar.HAFTA"
        private const val CALISMA = "com.tarikbulbul.cinar.CALISMA"
        private const val AN = "an"
        private const val GEC = 3_600_000L

        /** Açılışta ve ayar değişince de çağrılır. Yinelenmesi bir şey bozmaz. */
        fun kur(c: Context) {
            alarm(c, 7, HAFTA, if (Merkez.ayar.haftalik) sonraki(1 shl 6, 20 * 60) else 0L, 30)
            alarm(c, 8, CALISMA, if (Merkez.ayar.hatirlat) sonraki(Merkez.ayar.hatirlatGun, Merkez.ayar.hatirlatDk) else 0L, 10)
            OdakAraci.ayarDegisti(c)
        }

        /** gunler: [Ayarlar.hatirlatGun] gibi. 0: gün yok. Saat tabletin dilimindedir, yaz saatinde kaymaz. */
        private fun sonraki(gunler: Int, dk: Int): Long {
            val t = System.currentTimeMillis()
            for (n in 0..7) {
                val z = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, n); set(Calendar.HOUR_OF_DAY, dk / 60); set(Calendar.MINUTE, dk % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                if (gunler shr (z.get(Calendar.DAY_OF_WEEK) + 5) % 7 and 1 == 1 && z.timeInMillis > t) return z.timeInMillis
            }
            return 0L
        }

        /** z 0: kurulu alarm kalkar. Tam zamanlı değildir, ek izin istemez. */
        private fun alarm(c: Context, no: Int, eylem: String, z: Long, pencereDk: Int) {
            val a = c.getSystemService(AlarmManager::class.java)
            val p = PendingIntent.getBroadcast(c, no, Intent(c, Hatirlatici::class.java).setAction(eylem).putExtra(AN, z), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (z == 0L) a.cancel(p) else a.setWindow(AlarmManager.RTC_WAKEUP, z, pencereDk * 60_000L, p)
        }
    }
}

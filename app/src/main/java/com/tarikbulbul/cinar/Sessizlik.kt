package com.tarikbulbul.cinar

import android.app.NotificationManager
import android.content.Context

/** Ölçüm sürerken Rahatsız Etme. Yalnızca kendi açtığını kapatır. */
class Sessizlik(c: Context) {
    private val y = c.getSystemService(NotificationManager::class.java)
    val izinVar: Boolean get() = y.isNotificationPolicyAccessGranted

    fun ayarla(istenen: Boolean) {
        if (!izinVar) return
        val bizim = Merkez.ayar.oku(AD) != null
        if (istenen && Merkez.ayar.rahatsiz) {
            if (bizim || y.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
            Merkez.ayar.sakla(AD, "1")
            y.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } else if (bizim) {
            Merkez.ayar.sakla(AD, null)
            if (y.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) y.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
    }

    private companion object { const val AD = "sessizAcik" }
}

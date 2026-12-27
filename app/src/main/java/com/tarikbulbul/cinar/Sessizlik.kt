package com.tarikbulbul.cinar

import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Ölçüm ya da derin çalışma sürerken Rahatsız Etme. Yalnızca kendi açtığını kapatır.
 * Birden çok iş parçacığından çağrılır. İstek kilidin içinde okunur ki biten ölçümden sonra yeniden açılmasın.
 */
class Sessizlik(c: Context) {
    private val y = c.getSystemService(NotificationManager::class.java)
    val izinVar: Boolean get() = y.isNotificationPolicyAccessGranted

    fun ayarla(istenen: Boolean) = ayarla { istenen }

    fun ayarla(istek: () -> Boolean) = synchronized(KILIT) {
        if (!izinVar) return
        val istenen = istek()
        val bizim = Merkez.ayar.oku(AD) != null
        if (istenen) {
            if (bizim || y.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
            Merkez.ayar.sakla(AD, "1")
            y.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } else if (bizim) {
            Merkez.ayar.sakla(AD, null)
            // Android 15 ve sonrasında yalnızca Çınar'ın kendi kuralı kapanır, başka modlar etkilenmez.
            if (Build.VERSION.SDK_INT >= 35 || y.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) y.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
    }

    private companion object { const val AD = "sessizAcik"; val KILIT = Any() }
}

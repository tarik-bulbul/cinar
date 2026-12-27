package com.tarikbulbul.horoz

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.tarikbulbul.horoz.cekirdek.Alarm
import com.tarikbulbul.horoz.cekirdek.Gorev

/** izin: sistem penceresiyle istenir. ayar: ayar sayfası açılır. */
class Eksik(val ad: String, val neden: String, val izin: String? = null, val ayar: Intent? = null)

object Izinler {
    fun eksikler(c: Context, alarmlar: List<Alarm>): List<Eksik> = buildList {
        fun yok(p: String) = c.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED
        fun sayfa(ad: String) = Intent(ad, Uri.parse("package:" + c.packageName))
        val g = alarmlar.flatMap { a -> a.gorevler.map { it.gorev } }
        if (Build.VERSION.SDK_INT >= 33 && yok(Manifest.permission.POST_NOTIFICATIONS)) {
            add(Eksik("Bildirim", "Alarm bildirimi için", Manifest.permission.POST_NOTIFICATIONS))
        }
        if (Build.VERSION.SDK_INT in 31..32 && !c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
            add(Eksik("Alarm kurma", "Tam vaktinde çalması için", ayar = sayfa(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)))
        }
        if (Build.VERSION.SDK_INT >= 34 && !c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
            add(Eksik("Tam ekran", "Kilit ekranında açılması için", ayar = sayfa(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)))
        }
        if (Gorev.SELFIE in g && yok(Manifest.permission.CAMERA)) add(Eksik("Kamera", "Selfie için", Manifest.permission.CAMERA))
        if (Gorev.ADIM in g && Build.VERSION.SDK_INT >= 29 && yok(Manifest.permission.ACTIVITY_RECOGNITION)) {
            add(Eksik("Fiziksel aktivite", "Adım saymak için", Manifest.permission.ACTIVITY_RECOGNITION))
        }
        if (!c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)) {
            @Suppress("BatteryLife")
            add(Eksik("Pil kısıtlaması", "Telefon gece uygulamayı durdurmasın", ayar = sayfa(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)))
        }
        if (!Settings.canDrawOverlays(c)) {
            add(Eksik("Üstte gösterme", "Alarm ekranından çıkınca geri gelsin", ayar = sayfa(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)))
        }
    }
}

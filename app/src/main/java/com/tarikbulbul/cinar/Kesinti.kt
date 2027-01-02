package com.tarikbulbul.cinar

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ölçüm sürerken uygulama kapandıysa ne olduğunu bulur. Bilgi yalnızca tablettedir, kullanıcı isterse paylaşır.
 * Uygulama çökerse Rahatsız Etme kapatılır ki tablet sessiz kalmasın.
 */
object Kesinti {
    @Volatile private var kart: JSONObject? = null

    private fun dosya(c: Context) = File(c.filesDir, "hata.txt")

    fun kur(c: Context) {
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { ip, e ->
            runCatching {
                val bilgi = c.packageManager.getPackageInfo(c.packageName, 0)
                dosya(c).writeText("Çınar ${bilgi.versionName}, Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MODEL}\n${zaman(System.currentTimeMillis())}, ${ip.name}\n\n${Log.getStackTraceString(e)}")
            }
            runCatching { Sessizlik(c).ayarla(false) }
            onceki?.uncaughtException(ip, e)
        }
    }

    private fun zaman(z: Long) = SimpleDateFormat("d MMMM HH.mm", Locale.forLanguageTag("tr")).format(Date(z))

    /** Yarım kalan ölçüm bulununca çağrılır. son: ölçümün son kaydedildiği an. */
    fun ara(c: Context, son: Long) {
        // Arada tablet kapanıp açıldıysa sorun uygulamada değildir.
        if (System.currentTimeMillis() - SystemClock.elapsedRealtime() > son) return
        val bilgi = sonKapanis(c)?.takeIf { it.timestamp > son - 60_000 } ?: return
        val neden = when (bilgi.reason) {
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE -> "Uygulama hata verip kapandı."
            ApplicationExitInfo.REASON_ANR -> "Uygulama yanıt vermedi, sistem kapattı."
            ApplicationExitInfo.REASON_LOW_MEMORY -> "Tabletin belleği doldu, sistem kapattı."
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE, ApplicationExitInfo.REASON_FREEZER, ApplicationExitInfo.REASON_OTHER, ApplicationExitInfo.REASON_SIGNALED ->
                if (c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)) "Sistem kapattı." else "Sistem kapattı. Pil kısıtlamasını kaldır."
            ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "Uygulama güncellendi."
            // Kullanıcı kapattı, güncelledi ya da izin değiştirdi.
            else -> return
        }
        val pil = neden.endsWith("kaldır.")
        val hata = bilgi.reason in listOf(ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR)
        kart = JSONObject().put("z", son).put("neden", neden).put("pil", pil).put("kayit", hata)
    }

    fun kart(): JSONObject? = kart
    fun kapat() { kart = null }

    /** Paylaşılacak hata kaydı. */
    fun metin(c: Context): String {
        return metin(c, sonKapanis(c) ?: return "")
    }

    /** Uygulamanın kendi işleminin son kapanışı. Sayfayı çizen yardımcı işlemler aynı listede durur, sayılmaz. */
    private fun sonKapanis(c: Context): ApplicationExitInfo? = runCatching {
        c.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(c.packageName, 0, 20)
    }.getOrNull()?.firstOrNull { it.processName == c.packageName }

    private fun metin(c: Context, b: ApplicationExitInfo): String {
        val iz = if (b.reason == ApplicationExitInfo.REASON_CRASH) runCatching { dosya(c).readText() }.getOrDefault("")
        else runCatching { b.traceInputStream?.use { it.readNBytes(60_000).decodeToString() } }.getOrNull().orEmpty()
        return "${zaman(b.timestamp)}, neden ${b.reason}, ${b.description.orEmpty()}\n\n$iz".trim()
    }
}

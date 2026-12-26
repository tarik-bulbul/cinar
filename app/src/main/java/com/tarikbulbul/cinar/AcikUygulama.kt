package com.tarikbulbul.cinar

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Process
import org.json.JSONArray
import org.json.JSONObject

/** Bölünmüş ekranda yanda açık duran uygulama oyalayıcı mı. Yalnızca uygulama adı okunur, içeriği görülmez. */
class AcikUygulama(private val c: Context) {
    private val yonetici = c.getSystemService(UsageStatsManager::class.java)
    private val acik = HashSet<String>()
    private var son = 0L

    fun izinVar(): Boolean = c.getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED

    /** 5 saniyede bir çağrılır. */
    fun oyalayan(): Boolean {
        if (!Merkez.ayar.uygulamaTani || !izinVar()) { acik.clear(); son = 0; return false }
        val t = System.currentTimeMillis()
        val olaylar = yonetici.queryEvents(if (son == 0L) t - 3_600_000 else son, t) ?: return false
        son = t
        val e = UsageEvents.Event()
        while (olaylar.hasNextEvent()) {
            olaylar.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> acik.add(e.packageName)
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> acik.remove(e.packageName)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> acik.clear()
            }
        }
        val secim = secimler()
        return acik.any { it != c.packageName && oyalayici(it, secim) }
    }

    private fun secimler() = JSONObject(Merkez.ayar.oku(AD) ?: "{}")
    private fun oyalayici(p: String, s: JSONObject): Boolean = if (s.has(p)) s.getBoolean(p) else tur(p) in OYALAYICI
    private fun tur(p: String) = runCatching { c.packageManager.getApplicationInfo(p, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)

    fun sec(paket: String, evet: Boolean) = Merkez.ayar.sakla(AD, secimler().put(paket, evet).toString())

    /** Son bir haftada kullanılan uygulamalar. */
    fun liste(): String {
        if (!izinVar()) return "[]"
        val t = System.currentTimeMillis(); val s = secimler(); val pm = c.packageManager
        val a = JSONArray()
        yonetici.queryAndAggregateUsageStats(t - 7 * 86_400_000L, t).values.filter { it.totalTimeInForeground > 60_000 && it.packageName != c.packageName }
            .sortedByDescending { it.totalTimeInForeground }.forEach { u ->
                if (pm.getLaunchIntentForPackage(u.packageName) == null || a.length() >= 40) return@forEach
                val ad = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(u.packageName, 0)).toString() }.getOrNull() ?: return@forEach
                a.put(JSONObject().put("paket", u.packageName).put("ad", ad).put("oyalar", oyalayici(u.packageName, s)))
            }
        return a.toString()
    }

    private companion object {
        const val AD = "oyalayanlar"
        val OYALAYICI = setOf(ApplicationInfo.CATEGORY_SOCIAL, ApplicationInfo.CATEGORY_GAME)
    }
}

package com.tarikbulbul.cinar

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Process
import org.json.JSONArray
import org.json.JSONObject

/** Ekranda hangi uygulama açık. Yalnızca uygulama adı okunur, içeriği görülmez. */
class AcikUygulama(private val c: Context) {
    private val yonetici = c.getSystemService(UsageStatsManager::class.java)
    /** Görünen ekranlar, açılış sırasıyla: sınıf -> açılma anı. Aynı uygulamanın bir ekranı kapanıp öteki açılabilir. */
    private val acik = LinkedHashMap<String, Pair<String, Long>>()
    private var son = 0L

    fun izinVar(): Boolean = c.getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED

    /** Şu an açık uygulamalar, son açılan en sonda. Bölünmüş ekranda ve açılır pencerede birden çok olabilir. */
    fun acikPaketler(): List<String> {
        if (!izinVar()) { acik.clear(); son = 0; return emptyList() }
        val t = System.currentTimeMillis()
        // Olaylar biraz geç yazılabilir. Son iki saniye yeniden okunur, sonuç değişmez.
        val olaylar = yonetici.queryEvents(if (son == 0L) t - 3_600_000 else son - 2_000, t + 1_000) ?: return paketler()
        son = t
        val e = UsageEvents.Event()
        while (olaylar.hasNextEvent()) {
            olaylar.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> { acik.remove(anahtar(e)); acik[anahtar(e)] = e.packageName to e.timeStamp }
                // Çöken uygulama PAUSED yazmaz, yalnızca kapandığı yazılır. Aynı sınıfın yeni ekranı açıldıktan
                // hemen sonra gelen kapanma ise eskisine aittir, sayılmaz.
                UsageEvents.Event.ACTIVITY_STOPPED, KAPANDI -> acik[anahtar(e)]?.let { if (e.timeStamp - it.second > 10_000) acik.remove(anahtar(e)) }
                UsageEvents.Event.ACTIVITY_PAUSED -> acik.remove(anahtar(e))
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_STARTUP -> acik.clear()
            }
        }
        return paketler()
    }

    private fun paketler() = acik.values.map { it.first }

    private fun anahtar(e: UsageEvents.Event) = "${e.packageName}/${e.className}"

    /** 5 saniyede bir çağrılır. */
    fun oyalayan(): Boolean {
        if (!Merkez.ayar.uygulamaTani) return false
        val secim = secimler()
        return acikPaketler().any { it != c.packageName && oyalayici(it, secim) }
    }

    private fun secimler() = JSONObject(Merkez.ayar.oku(AD) ?: "{}")
    private fun oyalayici(p: String, s: JSONObject): Boolean = if (s.has(p)) s.getBoolean(p) else tur(p) in OYALAYICI
    private fun tur(p: String) = runCatching { c.packageManager.getApplicationInfo(p, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)

    fun sec(paket: String, evet: Boolean) = Merkez.ayar.sakla(AD, secimler().put(paket, evet).toString())

    /** Son bir haftada kullanım süreleri. */
    fun kullanim(): Map<String, Long> {
        if (!izinVar()) return emptyMap()
        val t = System.currentTimeMillis()
        return yonetici.queryAndAggregateUsageStats(t - 7 * 86_400_000L, t).mapValues { it.value.totalTimeInForeground }
    }

    /** Son bir haftada kullanılan uygulamalar. */
    fun liste(): String {
        val s = secimler(); val pm = c.packageManager
        val a = JSONArray()
        kullanim().entries.filter { it.value > 60_000 && it.key != c.packageName }.sortedByDescending { it.value }.forEach { (p, _) ->
            if (pm.getLaunchIntentForPackage(p) == null || a.length() >= 40) return@forEach
            val ad = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrNull() ?: return@forEach
            a.put(JSONObject().put("paket", p).put("ad", ad).put("oyalar", oyalayici(p, s)))
        }
        return a.toString()
    }

    private companion object {
        const val AD = "oyalayanlar"
        /** UsageEvents.Event.ACTIVITY_DESTROYED. Belgelerde gizlidir. */
        const val KAPANDI = 24
        val OYALAYICI = setOf(ApplicationInfo.CATEGORY_SOCIAL, ApplicationInfo.CATEGORY_GAME)
    }
}

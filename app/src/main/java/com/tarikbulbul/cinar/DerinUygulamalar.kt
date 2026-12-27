package com.tarikbulbul.cinar

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.provider.AlarmClock
import android.telecom.TelecomManager
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.Collator
import java.util.Locale

/** Derin çalışmada açılabilen uygulamalar: kullanıcının seçtikleri ve her zaman açık kalması gerekenler. */
class DerinUygulamalar(private val c: Context) {
    private val pm: PackageManager = c.packageManager
    private val zorunlu = HashSet<String>()
    private val bilinen = HashMap<String, Boolean>()

    private var secimMetni = ""; private var secim: List<String> = emptyList()

    @Synchronized
    fun secilenler(): List<String> {
        val m = Merkez.ayar.oku(AD) ?: "[]"
        if (m != secimMetni) {
            val a = JSONArray(m)
            secim = (0 until a.length()).map { a.getString(it) }.filter(::acilabilir); secimMetni = m
        }
        return secim
    }

    /** En çok 8 uygulama seçilir. Sığmazsa false. */
    fun sec(paket: String, evet: Boolean): Boolean {
        val l = secilenler().filter { it != paket }
        if (evet && l.size >= EN_COK) return false
        Merkez.ayar.sakla(AD, JSONArray(if (evet) l + paket else l).toString())
        return true
    }

    private fun acilabilir(p: String) = pm.getLaunchIntentForPackage(p) != null

    /** Telefon, alarm, ana ekran ve sistem pencereleri hiç engellenmez. Oturum başında ve arada bir yenilenir. */
    fun yenile() {
        bilinen.clear()
        zorunlu.addAll(SISTEM)
        zorunlu.add(c.packageName)
        for (i in listOf(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), Intent(AlarmClock.ACTION_SHOW_ALARMS)))
            pm.queryIntentActivities(i, 0).forEach { zorunlu.add(it.activityInfo.packageName) }
        c.getSystemService(TelecomManager::class.java)?.let { t -> runCatching { t.defaultDialerPackage }.getOrNull()?.let(zorunlu::add) }
        // Kurulu alarmın uygulaması, alarm çaldıktan sonra da açık kalır.
        c.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.showIntent?.creatorPackage?.let(zorunlu::add)
    }

    fun izinli(p: String): Boolean {
        if (p in zorunlu || p in secilenler()) return true
        // Dosya seçici, giriş penceresi gibi kendi simgesi olmayan yardımcılar da açıktır.
        return bilinen.getOrPut(p) { !acilabilir(p) || alarmci(p) }
    }

    private fun alarmci(p: String) = runCatching { pm.getPackageInfo(p, PackageManager.GET_PERMISSIONS).requestedPermissions?.toSet() }.getOrNull()
        ?.let { "android.permission.USE_EXACT_ALARM" in it && Manifest.permission.USE_FULL_SCREEN_INTENT in it } ?: false

    fun ad(p: String): String = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrDefault(p)
    fun simge(p: String): Drawable? = runCatching { pm.getApplicationIcon(p) }.getOrNull()

    fun simgeVerisi(p: String): String {
        val d = simge(p) ?: return ""
        val b = Bitmap.createBitmap(SIMGE, SIMGE, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, SIMGE, SIMGE); d.draw(Canvas(b))
        val o = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.PNG, 100, o)
        return "data:image/png;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)
    }

    fun ac(p: String): Boolean {
        val i = pm.getLaunchIntentForPackage(p) ?: return false
        return try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: ActivityNotFoundException) { false } catch (e: SecurityException) { false }
    }

    fun secilenJson() = JSONArray().also { a -> secilenler().forEach { a.put(JSONObject().put("paket", it).put("ad", ad(it))) } }

    /** Seçim listesi: önce seçili olanlar, sonra çok kullanılanlar, sonra alfabetik. */
    fun liste(kullanim: Map<String, Long>): String {
        val s = secilenler()
        val sira = Collator.getInstance(Locale.forLanguageTag("tr"))
        val hepsi = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct().filter { it != c.packageName }.map { it to ad(it) }
        val cok = hepsi.map { it.first }.filter { (kullanim[it] ?: 0) > 10 * 60_000L }.sortedByDescending { kullanim[it] }.take(12)
        fun yer(p: String) = when { p in s -> s.indexOf(p); p in cok -> 100 + cok.indexOf(p); else -> 1000 }
        return JSONArray().also { a ->
            hepsi.sortedWith { x, y -> val f = yer(x.first) - yer(y.first); if (f != 0) f else sira.compare(x.second, y.second) }
                .forEach { (p, ad) -> a.put(JSONObject().put("paket", p).put("ad", ad).put("secili", p in s)) }
        }.toString()
    }

    private companion object {
        const val AD = "derinIzin"
        const val EN_COK = 8
        const val SIMGE = 144
        val SISTEM = listOf(
            "android", "com.android.systemui", "com.android.settings", "com.google.android.gms",
            "com.google.android.permissioncontroller", "com.android.permissioncontroller", "com.android.intentresolver",
            "com.android.phone", "com.android.server.telecom", "com.android.incallui", "com.samsung.android.incallui",
            "com.samsung.android.dialer", "com.google.android.dialer", "com.android.dialer", "com.android.emergency",
        )
    }
}

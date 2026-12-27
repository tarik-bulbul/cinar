package com.tarikbulbul.horoz

import android.content.Context
import android.content.SharedPreferences
import com.tarikbulbul.horoz.cekirdek.Alarm
import com.tarikbulbul.horoz.cekirdek.Gorev
import com.tarikbulbul.horoz.cekirdek.Secim
import org.json.JSONArray
import org.json.JSONObject

/** Çalmakta olan alarmın durumu. sira: -1 zil çalıyor, 0 ve sonrası sıradaki görev. */
data class Oturum(
    val alarm: Alarm,
    val basladi: Long,
    val sira: Int = -1,
    val ertelenen: Int = 0,
    /** "Uyanık mısın?" sorusu mu. */
    val yoklama: Boolean = false,
    /** Ayarlardan yapılan deneme. sessiz ise zil çalmaz. */
    val deneme: Boolean = false,
    val sessiz: Boolean = false,
) {
    val gorev: Gorev? get() = alarm.gorevler.getOrNull(sira)?.gorev
}

data class Sabah(val an: Long, val sure: Int, val uyanik: Int)

/** Kayıtlar cihazın kilidi açılmadan da okunabilen yerde durur; yoksa gece yeniden başlayan telefonda alarm çalmazdı. */
object Depo {
    private var p: SharedPreferences? = null

    private fun kap(c: Context): SharedPreferences = p ?: c.applicationContext.createDeviceProtectedStorageContext()
        .getSharedPreferences("horoz", Context.MODE_PRIVATE).also { p = it }

    fun alarmlar(c: Context): List<Alarm> = try {
        val d = JSONArray(kap(c).getString("alarmlar", "[]"))
        (0 until d.length()).map { alarmAc(d.getJSONObject(it)) }
    } catch (_: Exception) {
        emptyList()
    }

    fun alarmlariYaz(c: Context, l: List<Alarm>) {
        val d = JSONArray()
        l.sortedBy { it.saat * 60 + it.dakika }.forEach { d.put(alarmPaket(it)) }
        kap(c).edit().putString("alarmlar", d.toString()).commit()
    }

    fun oturum(c: Context): Oturum? = oturumAc(kap(c).getString("oturum", null))
    fun oturumYaz(c: Context, o: Oturum?) = kap(c).edit().putString("oturum", o?.let { oturumPaket(it) }).commit()

    /** Ertelenmiş alarm ya da sıradaki "Uyanık mısın?" sorusu. */
    fun bekleyen(c: Context): Pair<Long, Oturum>? {
        val o = oturumAc(kap(c).getString("bekleyen", null)) ?: return null
        return kap(c).getLong("bekleyenAn", 0) to o
    }

    fun bekleyenYaz(c: Context, an: Long, o: Oturum?) =
        kap(c).edit().putLong("bekleyenAn", an).putString("bekleyen", o?.let { oturumPaket(it) }).commit()

    /** Sisteme kurulmuş sıradaki alarm: an ve alarm numarası. */
    fun kurulu(c: Context): Pair<Long, Int> = kap(c).getLong("kuruluAn", 0) to kap(c).getInt("kuruluId", -1)
    fun kuruluYaz(c: Context, an: Long, id: Int) = kap(c).edit().putLong("kuruluAn", an).putInt("kuruluId", id).commit()

    fun sabahlar(c: Context): List<Sabah> = try {
        val d = JSONArray(kap(c).getString("sabahlar", "[]"))
        (0 until d.length()).map { d.getJSONArray(it).let { a -> Sabah(a.getLong(0), a.getInt(1), a.getInt(2)) } }
    } catch (_: Exception) {
        emptyList()
    }

    fun sabahEkle(c: Context, s: Sabah) {
        val d = JSONArray()
        (sabahlar(c) + s).takeLast(60).forEach { d.put(JSONArray().put(it.an).put(it.sure).put(it.uyanik)) }
        kap(c).edit().putString("sabahlar", d.toString()).commit()
    }

    /** Yeni alarm, son kaydedilen alarmın seçenekleriyle açılır. */
    fun taslak(c: Context): Alarm {
        val id = (alarmlar(c).maxOfOrNull { it.id } ?: 0) + 1
        val son = kap(c).getString("taslak", null) ?: return Alarm(id, gunler = 127)
        return try {
            alarmAc(JSONObject(son)).copy(id = id, acik = true, etiket = "", atla = -1)
        } catch (_: Exception) {
            Alarm(id, gunler = 127)
        }
    }

    fun taslakYaz(c: Context, a: Alarm) = kap(c).edit().putString("taslak", alarmPaket(a).toString()).apply()

    fun alarmPaket(a: Alarm): JSONObject = JSONObject()
        .put("id", a.id).put("saat", a.saat).put("dakika", a.dakika).put("gunler", a.gunler).put("acik", a.acik)
        .put("etiket", a.etiket).put("ses", a.ses).put("seviye", a.seviye).put("yavas", a.yavas).put("titresim", a.titresim)
        .put("erteleme", a.erteleme).put("yokla", a.yokla).put("atla", a.atla)
        .put("gorevler", JSONArray().also { d -> a.gorevler.forEach { d.put(it.gorev.name + ":" + it.zorluk) } })

    fun alarmAc(j: JSONObject): Alarm {
        val v = Alarm(0)
        val g = j.optJSONArray("gorevler") ?: JSONArray()
        return Alarm(
            id = j.getInt("id"), saat = j.getInt("saat"), dakika = j.getInt("dakika"), gunler = j.optInt("gunler"), acik = j.optBoolean("acik", true),
            etiket = j.optString("etiket"), ses = j.optString("ses", v.ses), seviye = j.optInt("seviye", v.seviye), yavas = j.optBoolean("yavas", true),
            titresim = j.optBoolean("titresim", true), erteleme = j.optInt("erteleme"), yokla = j.optInt("yokla", v.yokla), atla = j.optLong("atla", -1),
            gorevler = (0 until g.length()).mapNotNull { i ->
                val (ad, z) = g.getString(i).split(":")
                Gorev.entries.find { it.name == ad }?.let { Secim(it, z.toInt().coerceIn(0, 2)) }
            },
        )
    }

    private fun oturumPaket(o: Oturum) = JSONObject().put("alarm", alarmPaket(o.alarm)).put("basladi", o.basladi).put("sira", o.sira)
        .put("ertelenen", o.ertelenen).put("yoklama", o.yoklama).put("deneme", o.deneme).toString()

    private fun oturumAc(s: String?): Oturum? = try {
        s?.let {
            val j = JSONObject(it)
            Oturum(alarmAc(j.getJSONObject("alarm")), j.getLong("basladi"), j.getInt("sira"), j.optInt("ertelenen"), j.optBoolean("yoklama"), j.optBoolean("deneme"))
        }
    } catch (_: Exception) {
        null
    }
}

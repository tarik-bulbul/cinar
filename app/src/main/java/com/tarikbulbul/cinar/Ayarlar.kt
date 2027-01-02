package com.tarikbulbul.cinar

import android.content.Context
import com.tarikbulbul.cinar.cekirdek.DikkatAyari
import org.json.JSONObject

/** Ayarlar tek bir JSON olarak saklanır. Arayüz aynı adları kullanır. */
class Ayarlar(context: Context) {
    private val kutu = context.getSharedPreferences("cinar", Context.MODE_PRIVATE)
    // Birden çok iş parçacığı okur. Yazarken kopyası değiştirilir, okuyan yarım hâlini görmez.
    @Volatile private var j = tamamla(runCatching { JSONObject(kutu.getString(AD, null) ?: "{}") }.getOrDefault(JSONObject()))

    val hedef get() = j.getInt("hedef")
    val tolerans get() = j.getInt("tolerans") * 1000L
    val mola get() = j.getInt("mola")
    val molaOner get() = j.getInt("molaOner")
    val kendiDur get() = j.getInt("kendiDur")
    val hassasiyet get() = when (j.getString("hassasiyet")) { "dusuk" -> 0.45f; "yuksek" -> 0.18f; else -> 0.25f }
    val enAzAlan get() = when (j.getString("uzaklik")) { "yakin" -> 0.10f; "uzak" -> 0.015f; else -> 0.04f }
    val onKamera get() = j.getString("yon") != "environment"
    val dikkat get() = j.getBoolean("dikkat")
    val ekranUyari get() = j.getBoolean("ekranUyari")
    val sesUyari get() = j.getBoolean("sesUyari")
    val sesTuru: String get() = j.getString("sesTuru")
    val sesDuzeyi get() = j.getInt("sesDuzeyi") / 100f
    val uyariArasi get() = j.getInt("uyariArasi") * 60_000L
    val yuzen get() = j.getBoolean("yuzen")
    val ekranAcik get() = j.getBoolean("ekranAcik")
    val sor get() = j.getInt("sor")
    val uygulamaTani get() = j.getBoolean("uygulamaTani")
    val rahatsiz get() = j.getBoolean("rahatsiz")
    /** Masada geçecek günlük süre, ms. 0: hedef yok. */
    val gunHedef get() = j.getInt("gunHedef") * 60_000L
    val otoYedek get() = j.getBoolean("otoYedek")
    val haftalik get() = j.getBoolean("haftalik")
    /** Çalışma saati hatırlatması. */
    val hatirlat get() = j.getBoolean("hatirlat")
    /** Günler, bit başına bir gün: 1 pazartesi, 2 salı, 4 çarşamba ... 64 pazar. */
    val hatirlatGun get() = j.getInt("hatirlatGun") and 127
    /** Gün içindeki dakika. */
    val hatirlatDk get() = j.getInt("hatirlatDk").coerceIn(0, 1439)
    val ortam: String get() = j.getString("ortam")
    val ortamDuzeyi get() = j.getInt("ortamDuzeyi") / 100f

    fun dikkatAyari() = DikkatAyari(
        ogrenmeMs = j.getInt("ogrenme") * 60_000L,
        duyarlilik = j.getInt("duyarlilik").coerceIn(0, 2),
        telefon = j.getBoolean("telefon"),
        yakinlik = j.getBoolean("yakinlik"),
        bakisSn = j.getInt("bakisSn"),
        dusunmeSn = j.getInt("dusunmeSn"),
        sabirSn = j.getInt("sabirSn"),
        egitim = j.getBoolean("egitim"),
    )

    fun json() = JSONObject(j.toString())

    @Synchronized
    fun yaz(yeni: JSONObject) {
        val o = json()
        for (k in yeni.keys()) if (VARSAYILAN.has(k) && yeni.get(k).javaClass == VARSAYILAN.get(k).javaClass) o.put(k, yeni.get(k))
        j = o
        kutu.edit().putString(AD, o.toString()).apply()
    }

    fun oku(ad: String): String? = kutu.getString(ad, null)
    fun sakla(ad: String, deger: String?) = kutu.edit().putString(ad, deger).apply()

    private fun tamamla(o: JSONObject): JSONObject {
        for (k in VARSAYILAN.keys()) if (!o.has(k) || o.get(k).javaClass != VARSAYILAN.get(k).javaClass) o.put(k, VARSAYILAN.get(k))
        return o
    }

    private companion object {
        const val AD = "ayarlar"
        val VARSAYILAN = JSONObject(
            """{"hedef":50,"tolerans":60,"mola":10,"molaOner":-1,"kendiDur":120,"hassasiyet":"orta","uzaklik":"orta",
            "yon":"user","sakin":false,"onizleme":false,"dikkat":true,"ekranUyari":true,"sesUyari":false,"sesTuru":"yaprak",
            "sesDuzeyi":40,"uyariArasi":15,"ogrenme":10,"duyarlilik":1,"telefon":true,"yakinlik":false,"yuzen":false,"ekranAcik":true,
            "sor":60,"uygulamaTani":false,"rahatsiz":false,"haftalik":true,"otoYedek":true,"gunHedef":0,"derinHedef":120,"ortam":"sessiz","ortamDuzeyi":50,
            "egitim":true,"bakisSn":0,"dusunmeSn":0,"sabirSn":0,"hatirlat":false,"hatirlatGun":31,"hatirlatDk":1140}""",
        )
    }
}

package com.tarikbulbul.cinar

import android.content.Context
import android.net.Uri
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.BirlesimSonucu
import com.tarikbulbul.cinar.cekirdek.EgitimZip
import com.tarikbulbul.cinar.cekirdek.SurumKopyasi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Eğitimin tek dosyası ("cinar-egitim-YYYY-MM-DD.cinar") ve yeni sürümün ilk açılış kopyası. Android'e bağlı yüzü. */
object EgitimDosyasi {
    const val TUR = "application/octet-stream"
    private const val SURUM_KODU = "surumKodu"

    fun ad(t: Long = System.currentTimeMillis()): String = "cinar-egitim-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t)) + ".cinar"

    private fun kutu(c: Context) = c.getSharedPreferences("cinar", Context.MODE_PRIVATE)

    // ---- İlk açılış kopyası ----

    /** Depolar kurulmadan çağrılır. Sürüm kodu değiştiyse (ya da hiç yazılmadıysa) bütün kayıtlar olduğu gibi kopyalanır. */
    @Suppress("DEPRECATION")
    fun surumKopyasi(c: Context) {
        try {
            val kod = c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode
            if (kutu(c).getString(SURUM_KODU, null) == "$kod") return
            val vt = c.getDatabasePath("cinar.db").parentFile!!
            val tamam = SurumKopyasi.al(c.noBackupFilesDir, kod, listOf("files" to c.filesDir, "databases" to vt, "shared_prefs" to File(c.applicationInfo.dataDir, "shared_prefs"))) { m, e -> Log.e("Cinar", m, e) }
            // Alınamadıysa kod yazılmaz: sonraki açılışta yeniden denenir.
            if (tamam) kutu(c).edit().putString(SURUM_KODU, "$kod").commit()
        } catch (e: Exception) {
            Log.e("Cinar", "sürüm öncesi kopya", e)
        }
    }

    /** "Kayıtları sil": silinen, kopyada da kalmaz. */
    fun kopyalariSil(c: Context) { SurumKopyasi.hepsiniSil(c.noBackupFilesDir); geriYukleme(c).temizle() }

    // ---- Yarım kalan geri yükleme ----

    private fun geriYukleme(c: Context) = GeriYukleme(File(c.noBackupFilesDir, "geri-yukleme"), c.filesDir)

    /** Depolar kurulmadan: klasör değişimi tamamlanır. */
    fun yarimKoy(c: Context) {
        val g = geriYukleme(c)
        try { if (g.bekliyor) g.klasorleriKoy() } catch (e: Exception) { Log.e("Cinar", "geri yükleme", e); runCatching { g.geriAl() } }
    }

    /** Depolar kurulunca: veri yazılır. Yazılamazsa eski klasörler geri gelir. */
    fun yarimBitir(c: Context, ayar: Ayarlar, depo: Depo) {
        val g = geriYukleme(c)
        try { if (g.bekliyor) g.tamamla { uygula(c, ayar, depo, it) } } catch (e: Exception) { Log.e("Cinar", "geri yükleme", e) }
    }

    private fun uygula(c: Context, ayar: Ayarlar, depo: Depo, v: JSONObject) {
        depo.aktarimUygula(v)
        if (v.optBoolean("haritaSil")) kutu(c).all.keys.filter { it.startsWith("harita_") }.forEach { ayar.sakla(it, null) }
        v.optJSONObject("isler")?.let { Isler.aktarimYaz(ayar, it) }
        v.optJSONArray("tercihSil")?.let { a -> for (i in 0 until a.length()) ayar.sakla(a.getString(i), null) }
        v.optJSONObject("tercihler")?.let { t ->
            for (k in t.keys()) if (k == "ayarlar") runCatching { ayar.yaz(JSONObject(t.getString(k))) }
            else if (k == "agHemen" || EgitimAktarim.tercihGirer(k)) ayar.sakla(k, t.getString(k))
        }
    }

    // ---- Dışa ve içe aktarma ----

    private fun tercihler(c: Context): JSONObject = JSONObject().also { o ->
        for ((k, v) in kutu(c).all) if (v is String && EgitimAktarim.tercihGirer(k)) o.put(k, v)
        o.put("ayarlar", Merkez.ayar.json().toString())
    }

    /** egitim: yalnız eğitim, kullanım geçmişi olmadan. Uzun sürebilir, ana iş parçacığında çağrılmaz. */
    @Synchronized
    fun disaAktar(c: Context, cikis: OutputStream, egitim: Boolean): List<String> {
        Merkez.diskeYaz()
        val yedek = Merkez.aktarimDokumu(!egitim, tercihler(c))
        val bilgi = c.packageManager.getPackageInfo(c.packageName, 0)
        val surum = JSONObject().put("surum", bilgi.versionName).put("surumKodu", bilgi.longVersionCode).put("zaman", System.currentTimeMillis()).put("kapsam", if (egitim) "egitim" else "tam")
        return EgitimAktarim.disaAktar(cikis, surum, yedek, c.filesDir).onEach { Log.e("Cinar", "bozuk dosya yedeğe alınmadı: $it") }
    }

    /** Tek dosya mı (ZIP), yoksa eski JSON yedek mi. */
    fun tekDosyaMi(c: Context, u: Uri): Boolean = c.contentResolver.openInputStream(u)!!.use { it.read() == 'P'.code && it.read() == 'K'.code }

    /** ekle: "Üstüne ekle", değilse "Değiştir". Dönüş: ekranda görünecek kısa sonuç. Hata olursa eldeki eğitim olduğu gibi kalır. */
    @Synchronized
    fun iceAktar(c: Context, giris: InputStream, ekle: Boolean): String {
        if (Merkez.calisiyor) throw EgitimZip.Hata("Önce ölçümü durdur")
        Merkez.aktariliyor = true
        val g = geriYukleme(c)
        try {
            // Yarıda kalan bir değişim varsa önce o biter.
            if (g.bekliyor) Merkez.egitimDegistir({}) { g.tamamla { uygula(c, Merkez.ayar, Merkez.depo, it) } }
            val a = g.ac(giris)
            var s: BirlesimSonucu? = null
            Merkez.egitimDegistir(
                { if (ekle) s = g.ekle(a, Merkez.aktarimDokumu(true, tercihler(c))) else g.degistir(a) },
                { g.tamamla { uygula(c, Merkez.ayar, Merkez.depo, it) } },
            )
            return s?.let { q -> "${q.eklenen} kayıt eklendi" + if (q.atlanan.isEmpty()) "" else ". Alınmayan: " + q.atlanan.joinToString(", ") } ?: "Eğitim yüklendi"
        } finally {
            if (!g.bekliyor) g.temizle()
            Merkez.aktariliyor = false
        }
    }
}

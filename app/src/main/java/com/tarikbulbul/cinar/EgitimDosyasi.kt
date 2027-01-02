package com.tarikbulbul.cinar

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.BirlesimSonucu
import com.tarikbulbul.cinar.cekirdek.EgitimZip
import com.tarikbulbul.cinar.cekirdek.KopyaDonusu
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

    private fun surumKodu(c: Context) = c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode

    /** Depolar kurulmadan, ayarlar okunmadan çağrılır. Bekleyen bir kopyaya dönüş önce tamamlanır. Sürüm kodu değiştiyse (ya da hiç yazılmadıysa) bütün kayıtlar olduğu gibi kopyalanır. */
    fun surumKopyasi(c: Context) {
        kopyaKoy(c)
        try {
            val kod = surumKodu(c)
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
    fun kopyalariSil(c: Context) { SurumKopyasi.hepsiniSil(c.noBackupFilesDir); donusum(c).temizle(); geriYukleme(c).temizle(); OdakAraci.yenile(c) }

    // ---- Kopyaya dönme ----

    private fun donusum(c: Context) = KopyaDonusu(c.noBackupFilesDir, File(c.applicationInfo.dataDir))

    /** Kopyadaki klasörlerin veri klasöründeki adları. Dönüşte üçü birlikte değişir: eğitim, kayıtlar ve ayarlar karışmaz. */
    private val KLASORLER = listOf("files", "databases", "shared_prefs")
    /** Tabletin şimdiki hâlini anlatır, kopyadan gelmez: Rahatsız Etme'yi kimin açtığı, İndirilenler'deki yedekler, sorulmuş izin. */
    private val CIHAZIN = listOf("sessizAcik", "otoYedekler", "otoYedekAni", "bildirimSoruldu")
    private val KOD_SATIRI = Regex("<string name=\"$SURUM_KODU\">(\\d+)</string>")

    /** Kopyadaki veriyi yazan sürümün kodu. 4.9'dan öncekiler yazmazdı: 0. */
    private fun verininKodu(k: SurumKopyasi.Kopya): Long = runCatching { KOD_SATIRI.find(File(k.klasor, "shared_prefs/cinar.xml").readText())?.groupValues?.get(1)?.toLong() }.getOrNull() ?: 0L

    private fun engel(c: Context, k: SurumKopyasi.Kopya): String = when {
        !File(k.klasor, "databases/cinar.db").isFile || !File(k.klasor, "shared_prefs").isDirectory -> "Kopya eksik"
        verininKodu(k) > surumKodu(c) -> "Kopya daha yeni bir sürümün"
        else -> ""
    }

    /**
     * Yeniden eskiye: [{ad, tur, kod, veriKodu, z, boy, engel}]. tur "surum": kod sürümü ilk açılırken alındı; "geri": bir kopyaya dönülürken bırakılan hâl,
     * kod 0. veriKodu: içindeki veriyi yazan sürüm, 0 bilinmiyor. boy bayt. engel boş değilse bu kopyaya dönülemez. Ana iş parçacığında çağrılmaz.
     */
    fun kopyalarJson(c: Context): String = JSONArray().also { a ->
        for (k in SurumKopyasi.liste(c.noBackupFilesDir)) a.put(JSONObject().put("ad", k.ad).put("tur", if (k.geri) "geri" else "surum").put("kod", k.kod)
            .put("veriKodu", verininKodu(k)).put("z", k.an).put("boy", k.boy).put("engel", engel(c, k)))
    }.toString()

    /**
     * Kopyaya dönüşü hazırlar. Eldeki hiçbir şey değişmez: değişim, [yenidenBasla]dan sonra depolar açılmadan yapılır, bırakılan hâl "geri" kopyası olur.
     * Dönüş: boşsa hemen [yenidenBasla] çağrılmalı; yoksa neden. Uzun sürebilir, ana iş parçacığında çağrılmaz.
     */
    @Synchronized
    fun kopyayaDon(c: Context, ad: String): String {
        synchronized(Merkez) {
            if (Merkez.calisiyor || Merkez.hazirlik) return OLCUM_VAR
            if (Merkez.aktariliyor) return "Yükleniyor"
            Merkez.aktariliyor = true
        }
        val d = donusum(c); var isaretli = false
        try {
            val k = SurumKopyasi.liste(c.noBackupFilesDir).firstOrNull { it.ad == ad } ?: return "Kopya bulunamadı"
            engel(c, k).let { if (it.isNotEmpty()) return it }
            if (d.bekliyor || geriYukleme(c).bekliyor) return "Yarım kalan yükleme var. Uygulamayı kapatıp aç."
            Merkez.diskeYaz()
            vtEngeli(File(d.hazirla(k), "databases/cinar.db")).let { if (it.isNotEmpty()) return it }
            if (Merkez.calisiyor || Merkez.hazirlik) return OLCUM_VAR
            // Bekleyen ayar yazmaları iner: bırakılan hâl de eksiksiz olsun.
            kutu(c).edit().commit()
            val hepsi = kutu(c).all
            d.isaretle(System.currentTimeMillis(), KLASORLER, JSONObject().also { o -> for (q in CIHAZIN) o.put(q, hepsi[q] as? String ?: JSONObject.NULL) }.toString())
            isaretli = true
            return ""
        } catch (e: KopyaDonusu.YerYok) {
            return "Depolamada yer yok"
        } catch (e: Exception) {
            Log.e("Cinar", "kopyaya dönüş hazırlanamadı", e)
            return "Kopya hazırlanamadı"
        } finally {
            // Hazırsa ölçüm ve eğitim, süreç kapanana dek başlamaz.
            if (!isaretli) { if (!d.bekliyor) d.temizle(); Merkez.aktariliyor = false }
        }
    }
    private const val OLCUM_VAR = "Önce ölçümü durdur"

    /** Kullanıcı bir kopyayı siler. Ana iş parçacığında çağrılmaz. */
    @Synchronized
    fun kopyaSil(c: Context, ad: String): String = if (Merkez.aktariliyor) "Yükleniyor" else if (SurumKopyasi.sil(c.noBackupFilesDir, ad)) "" else "Kopya silinemedi"

    /** Çoğaltılmış veritabanı açılıp denetlenir, günlüğündeki yazılmamış kayıtlar da içine işlenir. Eskiyse sonraki açılışta [Depo.onUpgrade] yürür. */
    private fun vtEngeli(f: File): String {
        val simdiki = Merkez.depo.readableDatabase.version
        return try {
            // Bozuk çıkarsa varsayılan davranış dosyayı silmektir; burada yalnız reddedilir.
            SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS) { }.use { vt ->
                if (vt.version > simdiki) "Kopya daha yeni bir sürümün"
                else if (vt.version < 1 || vt.rawQuery("PRAGMA quick_check(1)", null).use { !it.moveToFirst() || it.getString(0) != "ok" }) "Kopya bozuk" else ""
            }
        } catch (e: Exception) { Log.e("Cinar", "kopyanın veritabanı", e); "Kopya bozuk" }
    }

    /** Süreci kapatıp ekranı yeniden açar. Açılamazsa kullanıcı açınca sürer: bekleyen dönüş diskte durur. Ekran öndeyken, ana iş parçacığında çağrılır. */
    fun yenidenBasla(c: Context) {
        runCatching { c.startActivity(Intent.makeRestartActivityTask(ComponentName(c, AnaEkran::class.java))) }
        Runtime.getRuntime().exit(0)
    }

    @Volatile private var donusSonucu = ""
    /** Bu açılışta tamamlanan dönüşün sonucu, bir kez. Yoksa boş. */
    fun kopyaSonucu(): String = donusSonucu.also { donusSonucu = "" }

    /** Ayarlar daha okunmamış olmalı: okunursa eskisi bellekte kalır, yeni dosyanın üstüne yazılır. */
    private fun kopyaKoy(c: Context) {
        val d = donusum(c)
        if (!d.bekliyor) { d.temizle(); return }
        val oldu = d.koy { ek ->
            try {
                val o = JSONObject(ek); val e = kutu(c).edit()
                for (q in CIHAZIN) e.putString(q, if (o.isNull(q)) null else o.getString(q))
                // Dönülen hâl yeni bir sürüm öncesi sayılmaz, yeniden kopyalanmaz.
                e.putString(SURUM_KODU, "${surumKodu(c)}").commit()
                // Veritabanının günlük kopyası bırakılan hâlindir: bozulmada eski kayıtlarla karışırdı. Açılışta yenisi alınır.
                listOf("cinar-kopya.db", "cinar-kopya.db.yeni").forEach { File(c.noBackupFilesDir, it).delete() }
                OdakAraci.unut(c)
            } catch (e: Exception) { Log.e("Cinar", "kopyaya dönüş, ayarlar", e) }
        }
        donusSonucu = if (oldu) "Kopyaya dönüldü" else "Kopyaya dönülemedi"
    }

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
            OdakAraci.yenile(c)
        }
    }
}

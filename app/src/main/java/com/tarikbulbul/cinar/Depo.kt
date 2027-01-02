package com.tarikbulbul.cinar

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.DefaultDatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Dakika
import com.tarikbulbul.cinar.cekirdek.DakikaOzeti
import com.tarikbulbul.cinar.cekirdek.DerinKayit
import com.tarikbulbul.cinar.cekirdek.Dilim
import com.tarikbulbul.cinar.cekirdek.Egitim
import com.tarikbulbul.cinar.cekirdek.OdakModeli
import com.tarikbulbul.cinar.cekirdek.Oturum
import com.tarikbulbul.cinar.cekirdek.OturumDakikasi
import com.tarikbulbul.cinar.cekirdek.Senaryo
import com.tarikbulbul.cinar.cekirdek.Yanit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/** Bütün kayıtlar tabletteki bu veritabanında durur. Görüntü ve ham göz verisi saklanmaz. */
class Depo(context: Context) : SQLiteOpenHelper(context, AD, null, 3, Kurtarici(context)) {
    private val yedek = yedekDosyasi(context)

    /** Yazılamıyorsa ekranda görünen neden. */
    @Volatile var sorun: String? = null
        private set

    /** Dosya bozulursa Android onu siler. O zaman son günlük kopya yerine konur. */
    private class Kurtarici(private val c: Context) : DatabaseErrorHandler {
        override fun onCorruption(db: SQLiteDatabase) {
            Log.e("Cinar", "veritabanı bozuldu, kopyadan dönülüyor")
            DefaultDatabaseErrorHandler().onCorruption(db)
            runCatching { yedekDosyasi(c).let { if (it.exists()) it.copyTo(c.getDatabasePath(AD), true) } }
        }
    }

    /** Günde bir kez veritabanının uygulama içinde duran kopyasını yeniler. */
    fun yedekle() {
        if (System.currentTimeMillis() - yedek.lastModified() < 20 * 3_600_000L) return
        thread(name = "yedek", priority = Thread.MIN_PRIORITY) {
            synchronized(yedek) {
                try {
                    if (System.currentTimeMillis() - yedek.lastModified() < 20 * 3_600_000L) return@thread
                    val gecici = File(yedek.path + ".yeni").also { it.delete() }
                    writableDatabase.execSQL("VACUUM INTO '${gecici.path}'")
                    // Yarım kopya hiçbir zaman eskisinin yerine geçmez.
                    if (gecici.length() > 0) gecici.renameTo(yedek)
                } catch (e: Exception) {
                    Log.e("Cinar", "kopya alınamadı", e)
                }
            }
        }
    }

    /** Sürüm numarası değişmeden eklenir. Böylece önceki sürüme dönülürse veritabanı yine açılır. */
    override fun onOpen(db: SQLiteDatabase) {
        if (db.isReadOnly) return
        db.execSQL(HAFIZA_TABLOSU)
        db.execSQL(OTURUM_TABLOSU); db.execSQL(OTURUM_DK_TABLOSU); db.execSQL(DUZELTME_TABLOSU); db.execSQL(ARALIK_TABLOSU)
        // Yanıtın verildiği kamera açısı. Başka açının yanıtı bu açıda kullanılmaz.
        // soru: yanıtlanan anın saati, öteki kayıtların anahtarı. tur: soru mu uyarı mı. Eski satırda ikisi de 0'dır.
        val var0 = db.rawQuery("PRAGMA table_info(yanit)", null).use { c -> generateSequence { if (c.moveToNext()) c.getString(1) else null }.toSet() }
        for (s in listOf("yer", "soru", "tur")) if (s !in var0) db.execSQL("ALTER TABLE yanit ADD COLUMN $s INTEGER NOT NULL DEFAULT 0")
    }

    // ---- Kalıcı eğitim ----

    fun hafizalar(): Map<Pair<Int, Int>, String> = oku("SELECT isi, yer, veri FROM hafiza WHERE isi >= ?", 0L) { (it.getInt(0) to it.getInt(1)) to it.getString(2) }.toMap()
    fun hafizaYaz(isi: Int, yer: Int, veri: String) = koy("hafiza", ContentValues().apply { put("isi", isi); put("yer", yer); put("veri", veri) })
    /** null: hepsi. */
    fun hafizaSil(isi: Int?, yer: Int?) {
        val k = listOfNotNull(isi?.let { "isi = $it" }, yer?.let { "yer = $it" })
        try { writableDatabase.delete("hafiza", if (k.isEmpty()) null else k.joinToString(" AND "), null) } catch (e: SQLiteException) { Log.e("Cinar", "silinemedi", e) }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE dilim (b INTEGER PRIMARY KEY, s INTEGER NOT NULL, t TEXT NOT NULL)")
        db.execSQL("CREATE TABLE odak (b INTEGER PRIMARY KEY, s INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE dakika (z INTEGER PRIMARY KEY, puan INTEGER, odak_sn INTEGER, oturus_dk INTEGER, neden INTEGER, isi INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE uyari (z INTEGER PRIMARY KEY, neden INTEGER, yanit INTEGER NOT NULL DEFAULT -1)")
        db.execSQL("CREATE TABLE yanit (id INTEGER PRIMARY KEY AUTOINCREMENT, z INTEGER, y REAL, agirlik REAL, f TEXT, isi INTEGER NOT NULL DEFAULT 0)")
        db.execSQL(EGITIM_TABLOSU)
        db.execSQL(DERIN_TABLOSU)
    }

    override fun onUpgrade(db: SQLiteDatabase, eski: Int, yeni: Int) {
        if (eski < 2) {
            db.execSQL("ALTER TABLE dakika ADD COLUMN isi INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE yanit ADD COLUMN isi INTEGER NOT NULL DEFAULT 0")
            db.execSQL(EGITIM_TABLOSU)
        }
        if (eski < 3) db.execSQL(DERIN_TABLOSU)
    }

    fun dilimYaz(d: Dilim) = koy("dilim", ContentValues().apply { put("b", d.b); put("s", d.s); put("t", d.t.toString()) })
    fun dilimSil(b: Long) { writableDatabase.delete("dilim", "b = ?", arrayOf(b.toString())) }
    /** Uzayan aralığın eski parçaları çıkar. Bütünü kapanınca yazılır. */
    fun odakSil(bas: Long) { writableDatabase.delete("odak", "b >= ?", arrayOf(bas.toString())) }

    /** Kullanıcı "çalışıyordum" dediyse o dakikaların puanı geçersizdir. */
    fun dakikaGecersiz(bas: Long) {
        writableDatabase.update("dakika", ContentValues().apply { put("puan", -1); put("neden", -1) }, "z >= ?", arrayOf(bas.toString()))
    }

    fun odakYaz(d: Dilim) = koy("odak", ContentValues().apply { put("b", d.b); put("s", d.s) })

    fun dakikaYaz(o: DakikaOzeti, oturusDk: Int, isi: Int) = koy("dakika", ContentValues().apply {
        put("z", o.z); put("puan", o.puan); put("odak_sn", o.odakSn); put("oturus_dk", oturusDk); put("neden", o.neden); put("isi", isi)
    })

    fun uyariYaz(z: Long, neden: Int) = koy("uyari", ContentValues().apply { put("z", z); put("neden", neden) })
    fun uyariYanit(z: Long, yanit: Int) {
        writableDatabase.update("uyari", ContentValues().apply { put("yanit", yanit) }, "z = ?", arrayOf(z.toString()))
    }

    /** soru: yanıtlanan anın saati, bilinmiyorsa 0. tur: [EtiketDefteri] numarası. */
    fun yanitYaz(z: Long, f: FloatArray, y: Float, agirlik: Float, isi: Int, yer: Int, soru: Long = 0L, tur: Int = 0) {
        koy("yanit", ContentValues().apply { put("z", z); put("y", y); put("agirlik", agirlik); put("f", f.joinToString(" ")); put("isi", isi); put("yer", yer); put("soru", soru); put("tur", tur) })
    }

    // ---- Yanıtların düzeltilmesi ----

    /** Kullanıcının [bas, son] arasında verdiği ya da sorusu o arada olan yanıtlar. */
    fun yanitKayitlari(bas: Long = 0L, son: Long = Long.MAX_VALUE): List<YanitKaydi> = oku("SELECT id, z, y, agirlik, isi, yer, soru, tur FROM yanit WHERE agirlik >= 0.3 AND (z >= ? AND z <= $son OR soru >= $bas AND soru <= $son) ORDER BY z", bas) {
        YanitKaydi(it.getLong(0), it.getLong(1), it.getFloat(2), it.getFloat(3), it.getInt(4), it.getInt(5), it.getLong(6), it.getInt(7)) }
    fun yanitliUyarilar(): Set<Long> = oku("SELECT z FROM uyari WHERE yanit IN (0, 1) AND z >= ?", 0L) { it.getLong(0) }.toSet()

    /**
     * Düzeltmenin veritabanı bölümü ve öteki kayıtlara daha uygulanacak iş, tek işlemde. y: yeni değer, null: satır silinir. kayit: null ise yanit
     * tablosunda satırı yoktur. uyari: [uyariYanit] numarası. Dönüş: işin numarası; yazılamadıysa -1, o zaman hiçbir şey değişmemiştir.
     */
    fun duzeltmeBasla(veri: String, kayit: Long?, y: Float?, agirlik: Float, uyariAni: Long, uyari: Int): Long = try {
        val db = writableDatabase; db.beginTransaction()
        try {
            val no = db.insertOrThrow("duzeltme", null, ContentValues().apply { put("veri", veri) })
            if (kayit != null) check(if (y == null) db.delete("yanit", "id = $kayit", null) == 1 else db.update("yanit", ContentValues().apply { put("y", y); put("agirlik", agirlik) }, "id = $kayit", null) == 1)
            db.update("uyari", ContentValues().apply { put("yanit", uyari) }, "z = $uyariAni AND yanit IN (0, 1)", null)
            db.setTransactionSuccessful(); no
        } finally { db.endTransaction() }
    } catch (e: Exception) { Log.e("Cinar", "düzeltme yazılamadı", e); -1L }

    // ---- Geçmişte etiketlenen aralıklar ----

    fun araliklar(): List<EtiketAraligi> = oku("SELECT no, bas, son, etiket, isi, yer, an, hece, o0, o1 FROM aralik WHERE no >= ? ORDER BY no", 0L) {
        EtiketAraligi(it.getLong(0), it.getLong(1), it.getLong(2), it.getInt(3), it.getInt(4), it.getInt(5), it.getInt(6), it.getInt(7), it.getLong(8), it.getLong(9)) }
    private fun aralikYaz(a: EtiketAraligi) = koy("aralik", ContentValues().apply { put("no", a.no); put("bas", a.bas); put("son", a.son); put("etiket", a.etiket); put("isi", a.isi); put("yer", a.yer); put("an", a.an); put("hece", a.hece); put("o0", a.o0); put("o1", a.o1) })
    /** Aralığın satırı ve öteki kayıtlara uygulanacak iş, tek işlemde. sil: satır gider. Dönüş: [duzeltmeBasla] gibi. */
    fun aralikBasla(veri: String, a: EtiketAraligi, sil: Boolean): Long = try {
        val db = writableDatabase; db.beginTransaction()
        try {
            val no = db.insertOrThrow("duzeltme", null, ContentValues().apply { put("veri", veri) })
            if (sil) check(db.delete("aralik", "no = ${a.no}", null) == 1) else aralikYaz(a)
            db.setTransactionSuccessful(); no
        } finally { db.endTransaction() }
    } catch (e: Exception) { Log.e("Cinar", "aralık yazılamadı", e); -1L }
    /** Derin öğrenmenin kayıtları silindi: aralıkların etiketleri ve bitmemiş düzeltmeler de onlarla gitti. */
    fun aralikSil() { try { writableDatabase.delete("aralik", null, null); writableDatabase.delete("duzeltme", null, null) } catch (e: SQLiteException) { Log.e("Cinar", "silinemedi", e) } }

    /** Bitmemiş düzeltmeler, eskiden yeniye. */
    fun duzeltmeler(): List<Pair<Long, String>> = oku("SELECT no, veri FROM duzeltme WHERE no >= ? ORDER BY no", 0L) { it.getLong(0) to it.getString(1) }
    fun duzeltmeBitti(no: Long) { try { writableDatabase.delete("duzeltme", "no = $no", null) } catch (e: SQLiteException) { Log.e("Cinar", "silinemedi", e) } }

    private fun koy(tablo: String, d: ContentValues) {
        try {
            writableDatabase.insertWithOnConflict(tablo, null, d, SQLiteDatabase.CONFLICT_REPLACE)
            sorun = null
        } catch (e: SQLiteException) {
            // Yedek yüklenirken hata geri alınmalıdır, yutulmaz.
            if (runCatching { writableDatabase.inTransaction() }.getOrDefault(false)) throw e
            Log.e("Cinar", "yazılamadı", e)
            sorun = if (e is SQLiteFullException) "Depolama dolu, kayıt yazılamıyor" else "Kayıt yazılamıyor"
        }
    }

    fun dilimler(bas: Long = 0): List<Dilim> = oku("SELECT t, b, s FROM dilim WHERE s > ? ORDER BY b", bas) { Dilim(it.getString(0)[0], it.getLong(1), it.getLong(2)) }
    fun odaklar(bas: Long = 0): List<Dilim> = oku("SELECT b, s FROM odak WHERE s > ? ORDER BY b", bas) { Dilim('o', it.getLong(0), it.getLong(1)) }
    fun dakikalar(bas: Long = 0): List<Dakika> = oku("SELECT z, puan, odak_sn, oturus_dk, neden, isi FROM dakika WHERE z >= ? ORDER BY z", bas) {
        Dakika(it.getLong(0), it.getInt(1), it.getInt(2), it.getInt(3), it.getInt(4), it.getInt(5))
    }

    /** Doğrudan yanıtların son 300'ü, öğrenme sürelerinden gelen örneklerin son 120'si. */
    fun yanitlar(): List<Yanit> = listOf("agirlik >= 0.3" to 300, "agirlik < 0.3" to 120).flatMap { (kosul, adet) ->
        oku("SELECT z, f, y, agirlik, isi, yer FROM yanit WHERE $kosul AND z >= ? ORDER BY z DESC LIMIT $adet", 0) {
            Yanit(it.getLong(0), belirtiOku(it.getString(1)), it.getFloat(2), it.getFloat(3), it.getInt(4), it.getInt(5))
        }
    }

    /** Eski sürümün kayıtlarında belirti sayısı azdır. Eksikler 0 sayılır. */
    private fun belirtiOku(m: String): FloatArray = m.split(' ').map(String::toFloat).toFloatArray().copyOf(OdakModeli.ADET)

    // Bilinçli eğitim: kalıcıdır, günlük yanıtlarla birlikte silinmez.
    fun egitimYaz(e: Egitim) = koy("egitim", ContentValues().apply {
        put("z", e.z); put("senaryo", e.senaryo.name); put("isi", e.isi); put("yer", e.yer); put("f", e.ornekler.joinToString(";") { it.joinToString(" ") })
    })

    fun egitimler(): List<Egitim> = oku("SELECT z, senaryo, isi, yer, f FROM egitim WHERE z >= ? ORDER BY z", 0) { c ->
        val s = Senaryo.entries.firstOrNull { it.name == c.getString(1) } ?: return@oku null
        Egitim(c.getLong(0), s, c.getInt(2), c.getInt(3), c.getString(4).split(';').filter { it.isNotBlank() }.map(::belirtiOku))
    }.filterNotNull()

    fun egitimSil(s: Senaryo?) { if (s == null) writableDatabase.delete("egitim", null, null) else writableDatabase.delete("egitim", "senaryo = ?", arrayOf(s.name)) }

    // ---- Oturumlar: başlat ile durdur arası, dakika dakika ölçülerle ----

    fun oturumYaz(o: Oturum) = koy("oturum", ContentValues().apply { put("b", o.b); put("s", o.s); put("veri", o.yaz()) })
    fun oturumlar(bas: Long = 0): List<Oturum> = oku("SELECT veri FROM oturum WHERE s > ? ORDER BY b", bas) { Oturum.oku(it.getString(0)) }.filterNotNull()
    fun oturumDakikaYaz(d: OturumDakikasi) = koy("oturum_dk", ContentValues().apply { put("z", d.z); put("oturum", d.oturum); put("veri", d.yaz()) })
    fun oturumDakikalari(bas: Long = 0): List<OturumDakikasi> = oku("SELECT veri FROM oturum_dk WHERE z >= ? ORDER BY z", bas) { OturumDakikasi.oku(it.getString(0)) }.filterNotNull()
    fun oturumunDakikalari(oturum: Long): List<OturumDakikasi> = oku("SELECT veri FROM oturum_dk WHERE oturum = ? ORDER BY z", oturum) { OturumDakikasi.oku(it.getString(0)) }.filterNotNull()

    // ---- Derin çalışma ----

    fun derinYaz(k: DerinKayit) = koy("derin", ContentValues().apply {
        put("b", k.b); put("s", k.s); put("hedef", k.hedef); put("isi", k.isi); put("masada", k.masada); put("odak", k.odak); put("engel", k.engel); put("acilan", k.acilan)
    })

    fun derinler(bas: Long = 0): List<DerinKayit> = oku("SELECT b, s, hedef, isi, masada, odak, engel, acilan FROM derin WHERE s > ? ORDER BY b", bas) {
        DerinKayit(it.getLong(0), it.getLong(1), it.getInt(2), it.getInt(3), it.getLong(4), it.getLong(5), it.getInt(6), it.getInt(7))
    }

    /** Son yanıtlanan uyarılar, yeniden eskiye. 1 yerinde, 0 yersiz. */
    fun sonUyariYanitlari(adet: Int): List<Int> = oku("SELECT yanit FROM uyari WHERE yanit IN (0, 1) AND z >= ? ORDER BY z DESC LIMIT $adet", 0) { it.getInt(0) }

    /** [uyarı sayısı, yerinde, yersiz] */
    fun uyariSayilari(bas: Long): IntArray {
        val y = oku("SELECT yanit FROM uyari WHERE z >= ?", bas) { it.getInt(0) }
        return intArrayOf(y.size, y.count { it == 1 }, y.count { it == 0 })
    }

    fun nedenler(bas: Long): Map<Int, Int> =
        oku("SELECT neden, COUNT(*) FROM dakika WHERE neden >= 0 AND z >= ? GROUP BY neden", bas) { it.getInt(0) to it.getInt(1) }.toMap()

    private fun <T> oku(sql: String, bas: Long, f: (android.database.Cursor) -> T): List<T> =
        try { sorgu(sql, bas, f) } catch (e: SQLiteDatabaseCorruptException) { sorgu(sql, bas, f) }     // kopyadan döndükten sonra

    private fun <T> sorgu(sql: String, bas: Long, f: (android.database.Cursor) -> T): List<T> =
        readableDatabase.rawQuery(sql, arrayOf(bas.toString())).use { c ->
            val l = ArrayList<T>(c.count)
            while (c.moveToNext()) l.add(f(c))
            l
        }

    fun hepsiniSil() {
        val db = writableDatabase
        for (t in listOf("dilim", "odak", "dakika", "uyari", "yanit", "egitim", "derin", "hafiza", "oturum", "oturum_dk", "duzeltme", "aralik")) db.delete(t, null, null)
        kopyayiSil()
    }

    fun modeliSil() { writableDatabase.delete("yanit", null, null); aralikSil(); kopyayiSil() }

    /** Silinen kayıt kopyada da kalmaz. */
    private fun kopyayiSil() = synchronized(yedek) { yedek.delete() }

    // ---- Dışa ve içe aktarma ----

    fun csv(): String {
        val g = SimpleDateFormat("yyyy-MM-dd", Locale.US); val s = SimpleDateFormat("HH:mm:ss", Locale.US)
        val b = StringBuilder("\uFEFFtarih;tur;baslangic;bitis;dakika;puan\r\n")
        fun satir(tur: String, bas: Long, son: Long, puan: String) {
            b.append(g.format(Date(bas))).append(';').append(tur).append(';').append(s.format(Date(bas))).append(';')
                .append(s.format(Date(son))).append(';').append(String.format(Locale.US, "%.1f", (son - bas) / 60_000.0).replace('.', ','))
                .append(';').append(puan).append("\r\n")
        }
        for (d in dilimler()) satir(if (d.t == 'm') "masada" else "dışarıda", d.b, d.s, "")
        for (d in odaklar()) satir("odak", d.b, d.s, "")
        for (d in derinler()) satir("derin çalışma", d.b, d.s, "")
        for (d in dakikalar()) if (d.puan >= 0) satir("dakika", d.z, d.z + 60_000, d.puan.toString())
        return b.toString()
    }

    /** uygulamalar: derin çalışmada açık kalanlar ve oyalayanlar. */
    fun yedekMetni(ayarlar: JSONObject, isler: JSONObject, uygulamalar: JSONObject, ag: JSONObject): String = JSONObject().apply {
        put("program", "cinar"); put("surum", 4); put("ayarlar", ayarlar); put("isler", isler); put("uygulamalar", uygulamalar); put("ag", ag)
        put("egitim", JSONArray().also { a -> egitimler().forEach { e -> a.put(JSONObject().put("z", e.z).put("s", e.senaryo.name).put("i", e.isi).put("y", e.yer).put("f", e.ornekler.joinToString(";") { it.joinToString(" ") })) } })
        put("derin", JSONArray().also { a -> derinler().forEach { k -> a.put(JSONArray(listOf(k.b, k.s, k.hedef, k.isi, k.masada, k.odak, k.engel, k.acilan))) } })
        put("oturumlar", JSONArray().also { a -> oturumlar().forEach { a.put(it.yaz()) } })
        put("oturumDakikalari", JSONArray().also { a -> oturumDakikalari().forEach { a.put(it.yaz()) } })
        put("dilimler", JSONArray().also { a -> dilimler().forEach { a.put(JSONObject().put("t", it.t.toString()).put("b", it.b).put("s", it.s)) } })
        put("odaklar", JSONArray().also { a -> odaklar().forEach { a.put(JSONArray().put(it.b).put(it.s)) } })
        put("dakikalar", JSONArray().also { a -> dakikalar().forEach { a.put(JSONArray().put(it.z).put(it.puan).put(it.odakSn).put(it.oturusDk).put(it.neden).put(it.isi)) } })
        put("araliklar", aralikDokumu())
        put("yanitlar", JSONArray().also { a -> val k = yanitKayitlari().associateBy { Triple(it.z, it.y, it.isi) }
            yanitlar().forEach { y -> a.put(JSONObject().put("z", y.z).put("y", y.y.toDouble()).put("a", y.agirlik.toDouble()).put("f", y.f.joinToString(" ")).put("i", y.isi).put("yer", y.yer).also { o -> k[Triple(y.z, y.y, y.isi)]?.let { o.put("soru", it.soru).put("tur", it.tur) } }) }
        })
    }.toString()

    private fun aralikDokumu() = JSONArray().also { j -> araliklar().forEach { a -> j.put(JSONArray(listOf(a.no, a.bas, a.son, a.etiket, a.isi, a.yer, a.an, a.hece, a.o0, a.o1))) } }

    /** Web sürümünün yedeğini de okur. Var olan zamanla çakışan aralık atlanır. */
    fun yedekYukle(metin: String): Int {
        val j = JSONObject(metin)
        require(j.optString("program") == "cinar")
        var adet = 0
        val db = writableDatabase
        db.beginTransaction()
        try {
            val eldeki = dilimler().toMutableList()
            val a = j.optJSONArray("dilimler") ?: JSONArray()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val d = Dilim(o.getString("t")[0], o.getLong("b"), o.getLong("s"))
                if (d.s <= d.b || (d.t != 'm' && d.t != 'd') || eldeki.any { it.b < d.s && d.b < it.s }) continue
                dilimYaz(d); eldeki.add(d); adet++
            }
            j.optJSONArray("odaklar")?.let { o -> for (i in 0 until o.length()) o.getJSONArray(i).let { odakYaz(Dilim('o', it.getLong(0), it.getLong(1))) } }
            j.optJSONArray("dakikalar")?.let { o ->
                for (i in 0 until o.length()) o.getJSONArray(i).let { dakikaYaz(DakikaOzeti(it.getLong(0), it.getInt(1), it.getInt(2), it.getInt(4)), it.getInt(3), it.optInt(5, 0)) }
            }
            j.optJSONArray("yanitlar")?.let { o ->
                val var0 = yanitlar().map { it.z }.toSet()
                for (i in 0 until o.length()) o.getJSONObject(i).let {
                    if (it.getLong("z") !in var0) yanitYaz(it.getLong("z"), belirtiOku(it.getString("f")), it.getDouble("y").toFloat(), it.getDouble("a").toFloat(), it.optInt("i", 0), it.optInt("yer", 0), it.optLong("soru", 0L), it.optInt("tur", 0))
                }
            }
            j.optJSONArray("egitim")?.let { o ->
                for (i in 0 until o.length()) o.getJSONObject(i).let { q ->
                    Senaryo.entries.firstOrNull { it.name == q.getString("s") }?.let { s ->
                        egitimYaz(Egitim(q.getLong("z"), s, q.getInt("i"), q.getInt("y"), q.getString("f").split(';').filter { it.isNotBlank() }.map(::belirtiOku)))
                    }
                }
            }
            j.optJSONArray("araliklar")?.let { o ->
                for (i in 0 until o.length()) o.getJSONArray(i).let { aralikYaz(EtiketAraligi(it.getLong(0), it.getLong(1), it.getLong(2), it.getInt(3), it.getInt(4), it.getInt(5), it.getInt(6), it.getInt(7), it.getLong(8), it.getLong(9))) }
            }
            j.optJSONArray("derin")?.let { o ->
                for (i in 0 until o.length()) o.getJSONArray(i).let { derinYaz(DerinKayit(it.getLong(0), it.getLong(1), it.getInt(2), it.getInt(3), it.getLong(4), it.getLong(5), it.getInt(6), it.getInt(7))) }
            }
            j.optJSONArray("oturumlar")?.let { o -> for (i in 0 until o.length()) Oturum.oku(o.getString(i))?.let(::oturumYaz) }
            j.optJSONArray("oturumDakikalari")?.let { o -> for (i in 0 until o.length()) OturumDakikasi.oku(o.getString(i))?.let(::oturumDakikaYaz) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return adet
    }

    // ---- Tek dosyalık eğitim ([EgitimAktarim]) ----

    /** Bütün satırlar, yedek.json biçiminde. gecmis: kullanım kayıtları da. Ekrandaki sınırlar burada yoktur. */
    fun dokum(gecmis: Boolean): JSONObject {
        fun dizi(sql: String, f: (android.database.Cursor) -> Any) = JSONArray().also { a -> oku(sql, Long.MIN_VALUE, f).forEach { a.put(it) } }
        val j = JSONObject().put("program", "cinar").put("surum", 4)
        j.put("egitim", dizi("SELECT z, senaryo, isi, yer, f FROM egitim WHERE z >= ? ORDER BY z") { JSONObject().put("z", it.getLong(0)).put("s", it.getString(1)).put("i", it.getInt(2)).put("y", it.getInt(3)).put("f", it.getString(4)) })
        j.put("yanitlar", dizi("SELECT z, y, agirlik, f, isi, yer, soru, tur FROM yanit WHERE z >= ? ORDER BY z") { JSONObject().put("z", it.getLong(0)).put("y", it.getDouble(1)).put("a", it.getDouble(2)).put("f", it.getString(3)).put("i", it.getInt(4)).put("yer", it.getInt(5)).put("soru", it.getLong(6)).put("tur", it.getInt(7)) })
        j.put("araliklar", aralikDokumu())
        if (!gecmis) return j
        j.put("dilimler", dizi("SELECT t, b, s FROM dilim WHERE s >= ? ORDER BY b") { JSONObject().put("t", it.getString(0)).put("b", it.getLong(1)).put("s", it.getLong(2)) })
        j.put("odaklar", dizi("SELECT b, s FROM odak WHERE b >= ? ORDER BY b") { JSONArray().put(it.getLong(0)).put(it.getLong(1)) })
        j.put("dakikalar", dizi("SELECT z, puan, odak_sn, oturus_dk, neden, isi FROM dakika WHERE z >= ? ORDER BY z") { c -> JSONArray().also { a -> a.put(c.getLong(0)); for (i in 1..5) a.put(c.getInt(i)) } })
        j.put("uyarilar", dizi("SELECT z, neden, yanit FROM uyari WHERE z >= ? ORDER BY z") { JSONArray().put(it.getLong(0)).put(it.getInt(1)).put(it.getInt(2)) })
        j.put("derin", dizi("SELECT b, s, hedef, isi, masada, odak, engel, acilan FROM derin WHERE b >= ? ORDER BY b") { c -> JSONArray().also { a -> for (i in 0..7) a.put(c.getLong(i)) } })
        j.put("oturumlar", dizi("SELECT veri FROM oturum WHERE b >= ? ORDER BY b") { it.getString(0) })
        j.put("oturumDakikalari", dizi("SELECT veri FROM oturum_dk WHERE z >= ? ORDER BY z") { it.getString(0) })
        return j
    }

    /** Geri yükleme verisi tek işlemde yazılır: olmazsa veritabanı olduğu gibi kalır. Yinelenirse aynı kayıt ikinci kez girmez. */
    fun aktarimUygula(v: JSONObject) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Yanıtları giden veritabanının yarım düzeltmesi, dosyadan gelenlere uygulanmaz.
            v.optJSONArray("sil")?.let { a -> for (i in 0 until a.length()) { db.delete(a.getString(i), null, null); if (a.getString(i) == "yanit") { db.delete("duzeltme", null, null); db.delete("aralik", null, null) } } }
            v.optJSONObject("isler")?.optJSONArray("hafiza")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let { hafizaYaz(it.getInt("is"), it.getInt("yer"), it.getString("veri")) } }
            v.optJSONArray("uyarilar")?.let { a -> for (i in 0 until a.length()) a.getJSONArray(i).let { koy("uyari", ContentValues().apply { put("z", it.getLong(0)); put("neden", it.getInt(1)); put("yanit", it.getInt(2)) }) } }
            val var0 = oku("SELECT z FROM yanit WHERE z >= ?", Long.MIN_VALUE) { it.getLong(0) }.toHashSet()
            val yanit = JSONArray()
            v.optJSONArray("yanitlar")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let { if (it.getLong("z") !in var0) yanit.put(it) } }
            yedekYukle(JSONObject(v.toString()).put("program", "cinar").put("yanitlar", yanit).toString())
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private companion object {
        const val AD = "cinar.db"
        fun yedekDosyasi(c: Context) = File(c.noBackupFilesDir, "cinar-kopya.db")
        const val DERIN_TABLOSU = "CREATE TABLE derin (b INTEGER PRIMARY KEY, s INTEGER NOT NULL, hedef INTEGER, isi INTEGER, masada INTEGER, odak INTEGER, engel INTEGER, acilan INTEGER)"
        const val HAFIZA_TABLOSU = "CREATE TABLE IF NOT EXISTS hafiza (isi INTEGER NOT NULL, yer INTEGER NOT NULL, veri TEXT NOT NULL, PRIMARY KEY (isi, yer))"
        const val OTURUM_TABLOSU = "CREATE TABLE IF NOT EXISTS oturum (b INTEGER PRIMARY KEY, s INTEGER NOT NULL, veri TEXT NOT NULL)"
        const val OTURUM_DK_TABLOSU = "CREATE TABLE IF NOT EXISTS oturum_dk (z INTEGER PRIMARY KEY, oturum INTEGER NOT NULL, veri TEXT NOT NULL)"
        const val DUZELTME_TABLOSU = "CREATE TABLE IF NOT EXISTS duzeltme (no INTEGER PRIMARY KEY AUTOINCREMENT, veri TEXT NOT NULL)"
        const val ARALIK_TABLOSU = "CREATE TABLE IF NOT EXISTS aralik (no INTEGER PRIMARY KEY, bas INTEGER NOT NULL, son INTEGER NOT NULL, etiket INTEGER NOT NULL, isi INTEGER NOT NULL, yer INTEGER NOT NULL, an INTEGER NOT NULL, hece INTEGER NOT NULL, o0 INTEGER NOT NULL, o1 INTEGER NOT NULL)"
        const val EGITIM_TABLOSU = "CREATE TABLE egitim (z INTEGER PRIMARY KEY, senaryo TEXT NOT NULL, isi INTEGER, yer INTEGER, f TEXT)"
    }
}

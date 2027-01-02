package com.tarikbulbul.cinar

import com.tarikbulbul.cinar.cekirdek.BirlesimSonucu
import com.tarikbulbul.cinar.cekirdek.EgitimBirlesimi
import com.tarikbulbul.cinar.cekirdek.EgitimZip
import com.tarikbulbul.cinar.cekirdek.KimlikEsleme
import com.tarikbulbul.cinar.cekirdek.KlasorDegisimi
import com.tarikbulbul.cinar.cekirdek.Saglama
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.abs

/**
 * Tek dosyalık eğitim: dışa aktarma ve aşamalı geri yükleme. Android'e bağlı değildir: veritabanı ve ayarlar "döküm" olarak
 * verilir, geri dönen "veri" [uygula] içinde yazılır. Döküm ile dosyadaki yedek.json aynı biçimdedir.
 */
object EgitimAktarim {
    const val BICIM = 1
    /** Geçmiş kayıtların bölümleri: "yalnız eğitim" dosyasında bulunmaz. */
    val GECMIS = listOf("dilimler", "odaklar", "dakikalar", "derin", "oturumlar", "oturumDakikalari", "uyarilar")
    private val EGITIM_TABLOLARI = listOf("yanit", "egitim", "hafiza")
    private val GECMIS_TABLOLARI = listOf("dilim", "odak", "dakika", "uyari", "derin", "oturum", "oturum_dk")
    /** Uygulamanın bildiği eğitim klasörleri. "Değiştir" dosyada olmayanı da kaldırır; bilmediği klasöre dokunmaz. */
    private val KLASORLER = listOf("ag", "ileri", "foto")

    /** Bu tablete ya da o ana bağlı ayarlar: dosyaya girmez. */
    fun tercihGirer(ad: String): Boolean = ad !in CIHAZDA && CIHAZ_ON.none { ad.startsWith(it) } && !ad.startsWith("harita_") && ad !in ISLERIN
    private val CIHAZDA = setOf("acik", "acikOdak", "derinAcik", "otoYedekler", "otoYedekAni", "surumKodu", "bildirimSoruldu", "ileriYarim", "agYarim", "agHemen", "ogrenciIstek", "seyirIstek", "agYarimBosta", "davranisDeneme", "bostaSon", "serbestAcik", "agIz", "seyirIz", "davranisGenis", "agOn", "bostaKesik")
    private val CIHAZ_ON = listOf("hapX", "hapY", "hapKucuk", "yonergeX", "yonergeY", "yuzenX", "yuzenY")
    /** İş ve açılarla birlikte "isler" bölümünde taşınır. */
    private val ISLERIN = setOf("isler", "yerler", "seciliIs", "birincilYer", "sonIsNo", "sonYerNo", "hafizaSurum", "tabanSurum", "defterSurum")

    /** Yapısı bozuk veri, hiçbir şey değiştirilmeden reddedilir. */
    fun dogrula(y: JSONObject) {
        val i = y.getJSONObject("isler")
        for (q in i.getJSONArray("isler").nesneler()) { q.getInt("id"); q.getString("ad"); q.getJSONArray("alanlar").nesneler().forEach { it.getInt("id"); it.getString("ad") } }
        for (q in i.getJSONArray("yerler").nesneler()) { q.getInt("id"); q.getString("ad"); q.getDouble("govde") }
        for (h in i.getJSONArray("hafiza").nesneler()) { h.getInt("is"); h.getInt("yer"); h.getString("veri") }
        y.optJSONObject("tercihler")?.let { t -> for (k in t.keys()) require(t.get(k) is String) { "tercih: $k" } }
    }

    /** Dönüş: kendi sağlaması tutmadığı için dosyaya alınmayanlar. */
    fun disaAktar(cikis: OutputStream, surum: JSONObject, yedek: JSONObject, kok: File): List<String> {
        val bozuk = ArrayList<String>()
        EgitimZip.Yazici(cikis).use { y ->
            y.ekle(EgitimZip.SURUM_ADI, surum.put("program", "cinar").put("bicim", BICIM).toString().toByteArray())
            y.ekle(EgitimZip.YEDEK_ADI, yedek.toString().toByteArray())
            for ((yol, f) in EgitimZip.dosyalar(kok)) {
                if (yol.startsWith("ag/") && f.exists() && !EgitimZip.saglam(f)) bozuk.add(yol) else y.dosya(EgitimZip.KOK + yol, f)
            }
            y.bitir()
        }
        return bozuk
    }

    // ---- İş ve açı eşlemesi ----

    class Plan(val esleme: KimlikEsleme, /** Birleşik "isler" bölümü, hafızasız. */ val isler: JSONObject, /** Dosyadaki iş → alan karşılıkları. */ val alan: Map<Int, Map<Int, Int>>, val atlanan: List<String>, val eklenen: Int)

    private fun JSONArray?.nesneler(): List<JSONObject> = if (this == null) emptyList() else List(length()) { getJSONObject(it) }

    /** Aynı adlı iş eşlenir, yoksa yeni numara verilir. Açı, adı ve yönü tutarsa eşlenir. Eldeki hiçbir şey silinmez. */
    fun plan(yerel: JSONObject, dosya: JSONObject, ortam: Map<Int, Int>): Plan {
        val sonuc = JSONObject(yerel.toString()).also { it.remove("hafiza") }
        val isler = sonuc.optJSONArray("isler") ?: JSONArray().also { sonuc.put("isler", it) }
        val yerler = sonuc.optJSONArray("yerler") ?: JSONArray().also { sonuc.put("yerler", it) }
        val atlanan = ArrayList<String>(); var eklenen = 0

        val yerNo = HashMap<Int, Int>(); var sonYer = maxOf(yerler.nesneler().maxOfOrNull { it.getInt("id") } ?: 0, sonuc.optInt("sonYerNo"))
        for (d in dosya.optJSONArray("yerler").nesneler()) {
            val id = d.getInt("id")
            val aday = yerler.nesneler().filter { it.getInt("id") !in yerNo.values && it.getString("ad") == d.getString("ad") && abs(it.getDouble("govde") - d.getDouble("govde")) < 25 }
            val c = aday.firstOrNull { it.getInt("id") == id } ?: aday.firstOrNull()
            if (c != null) { yerNo[id] = c.getInt("id"); continue }
            if (yerler.length() >= EN_COK_YER) { atlanan.add("açı " + d.getString("ad")); continue }
            val no = if (id > sonYer) id else sonYer + 1; sonYer = no
            var ad = d.getString("ad"); var k = 2; while (yerler.nesneler().any { it.getString("ad") == ad }) ad = d.getString("ad") + " " + k++
            yerler.put(JSONObject(d.toString()).put("id", no).put("ad", ad)); yerNo[id] = no
        }
        sonuc.put("sonYerNo", sonYer)

        val isNo = HashMap<Int, Int>(); val alanNo = HashMap<Int, Map<Int, Int>>()
        var sonIs = maxOf(isler.nesneler().maxOfOrNull { it.getInt("id") } ?: 0, sonuc.optInt("sonIsNo"))
        val gelen = dosya.optJSONArray("isler").nesneler()
        for (d in gelen.sortedBy { g -> if (isler.nesneler().any { it.getInt("id") == g.getInt("id") && it.getString("ad") == g.getString("ad") }) 0 else 1 }) {
            val id = d.getInt("id")
            val aday = isler.nesneler().filter { it.getInt("id") !in isNo.values && it.getString("ad") == d.getString("ad") }
            var c = aday.firstOrNull { it.getInt("id") == id } ?: aday.firstOrNull()
            if (c == null) {
                val no = if (id > sonIs) id else sonIs + 1; sonIs = no
                c = JSONObject().put("id", no).put("ad", d.getString("ad")).put("alanlar", JSONArray()); isler.put(c); eklenen++
            }
            isNo[id] = c.getInt("id")
            val alanlar = c.getJSONArray("alanlar"); val es = HashMap<Int, Int>()
            for (a in d.getJSONArray("alanlar").nesneler()) {
                val aid = a.getInt("id")
                val ayni = alanlar.nesneler().filter { it.getInt("id") !in es.values && it.getString("ad") == a.getString("ad") }
                var h = ayni.firstOrNull { it.getInt("id") == aid } ?: ayni.firstOrNull()
                if (h == null) {
                    val ust = alanlar.nesneler().maxOfOrNull { it.getInt("id") } ?: 0
                    h = JSONObject().put("id", if (aid > ust) aid else ust + 1).put("ad", a.getString("ad")); alanlar.put(h)
                }
                es[aid] = h.getInt("id")
                a.optJSONObject("haritalar")?.let { m ->
                    val hedef = h.optJSONObject("haritalar") ?: JSONObject().also { h.put("haritalar", it) }
                    for (y in m.keys()) { val q = yerNo[y.toIntOrNull() ?: continue]?.toString() ?: continue; if (!hedef.has(q)) hedef.put(q, m.getString(y)) }
                }
            }
            alanNo[id] = es
        }
        sonuc.put("sonIsNo", sonIs)
        val birincil = yerel.optInt("birincil")
        sonuc.put("birincil", if (birincil > 0) birincil else yerNo[dosya.optInt("birincil")] ?: 0)
        return Plan(KimlikEsleme(isNo, yerNo, ortam), sonuc, alanNo, atlanan, eklenen)
    }
    private const val EN_COK_YER = 8

    // ---- Geri yükleme verisi ----

    /** "Değiştir": dosyadaki neyse o. Yalnız eğitim dosyasında geçmiş kayıtlar eldeki gibi kalır. */
    fun degistirVerisi(dosya: JSONObject, egitim: Boolean): JSONObject {
        val v = JSONObject(dosya.toString())
        if (egitim) GECMIS.forEach(v::remove)
        v.put("sil", JSONArray(EGITIM_TABLOLARI + if (egitim) emptyList() else GECMIS_TABLOLARI))
        v.put("tercihSil", JSONArray(listOf("olasilik", "agGunluk", "agHemen", "agYarim", "agYarimBosta", "agOn", "agIz", "seyirIz", "davranisGenis", "davranisDeneme", "ileriYarim", "seyirKimlik", "seyirEsler", "derinIzin", "oyalayanlar")))
        v.put("haritaSil", true)
        return v
    }

    private fun satirlar(j: JSONObject, ad: String): List<Any> = j.optJSONArray(ad)?.let { a -> List(a.length()) { a.get(it) } } ?: emptyList()

    /** Dosyadaki satırlardan eldekinde olmayanlar; numaraları çevrilir. anahtar: aynı kaydı tanıtan değer. cevir null dönerse satır alınmaz. */
    private fun <T> suz(yerel: JSONObject, dosya: JSONObject, ad: String, anahtar: (T) -> Any, cevir: (T) -> T?): JSONArray {
        @Suppress("UNCHECKED_CAST")
        val var_ = satirlar(yerel, ad).map { anahtar(it as T) }.toHashSet()
        val r = JSONArray()
        @Suppress("UNCHECKED_CAST")
        for (x in satirlar(dosya, ad)) { val q = x as T; if (anahtar(q) !in var_) cevir(q)?.let { r.put(it) } }
        return r
    }

    /** "Üstüne ekle": dosyanın getirdiği yeni satırlar, yeni kalıcı eğitim ve ayarlar. Eldeki ayarlar değişmez. */
    fun ekleVerisi(yerel: JSONObject, dosya: JSONObject, p: Plan, s: BirlesimSonucu): JSONObject {
        val e = p.esleme
        val v = JSONObject()
        /** Satırın i. sütunundaki iş numarası çevrilir; bilinmeyen 0 olur. */
        fun isSutunu(q: JSONArray, i: Int) = JSONArray(q.toString()).also { if (i < it.length()) it.put(i, e.isi(it.getInt(i)) ?: 0) }
        fun metin(m: String, is_: Int, yer: Int, ortam: Int) = m.split(' ').toMutableList().also { b ->
            b.getOrNull(is_)?.toIntOrNull()?.let { b[is_] = "${e.isi(it) ?: 0}" }; b.getOrNull(yer)?.toIntOrNull()?.let { b[yer] = "${e.yer(it) ?: 0}" }
            b.getOrNull(ortam)?.toIntOrNull()?.let { b[ortam] = "${e.ortam(it)}" } }.joinToString(" ")

        v.put("egitim", suz<JSONObject>(yerel, dosya, "egitim", { it.getLong("z") }) { q ->
            val i = e.isi(q.getInt("i")) ?: return@suz null; val y = e.yer(q.getInt("y")) ?: return@suz null
            JSONObject(q.toString()).put("i", i).put("y", y) })
        v.put("yanitlar", suz<JSONObject>(yerel, dosya, "yanitlar", { it.getLong("z") }) { q ->
            val i = e.isi(q.optInt("i")) ?: return@suz null; val y = e.yer(q.optInt("yer")) ?: return@suz null
            JSONObject(q.toString()).put("i", i).put("yer", y) })
        v.put("derin", suz<JSONArray>(yerel, dosya, "derin", { it.getLong(0) }) { isSutunu(it, 3) })
        v.put("dakikalar", suz<JSONArray>(yerel, dosya, "dakikalar", { it.getLong(0) }) { isSutunu(it, 5) })
        v.put("odaklar", suz<JSONArray>(yerel, dosya, "odaklar", { it.getLong(0) }) { it })
        v.put("uyarilar", suz<JSONArray>(yerel, dosya, "uyarilar", { it.getLong(0) }) { it })
        // Çakışan aralığı yazan taraf atlar.
        v.put("dilimler", JSONArray(satirlar(dosya, "dilimler")))
        v.put("oturumlar", suz<String>(yerel, dosya, "oturumlar", { it.substringBefore(' ') }) { metin(it, 2, 3, 4) })
        v.put("oturumDakikalari", suz<String>(yerel, dosya, "oturumDakikalari", { it.substringBefore(' ') }) { metin(it, 5, 6, 7) })
        // Etiketleri öteki dosyalarla gelir; satırı gelmezse listede görünmez, geri alınamazdı.
        v.put("araliklar", suz<JSONArray>(yerel, dosya, "araliklar", { it.getLong(0) }) { q -> val i = e.isi(q.getInt(4)) ?: return@suz null; val y = e.yer(q.getInt(5)) ?: return@suz null; JSONArray(q.toString()).put(4, i).put(5, y) })
        s.eklenen += v.getJSONArray("egitim").length() + v.getJSONArray("yanitlar").length()

        // Kalıcı eğitim.
        val yi = yerel.optJSONObject("isler") ?: JSONObject(); val di = dosya.optJSONObject("isler") ?: JSONObject()
        val eldeki = yi.optJSONArray("hafiza").nesneler().associate { (it.getInt("is") to it.getInt("yer")) to it.getString("veri") }.toMutableMap()
        val yeni = LinkedHashMap<Pair<Int, Int>, String>()
        for (h in di.optJSONArray("hafiza").nesneler()) {
            val i = e.isi(h.getInt("is")) ?: continue; val y = e.yer(h.getInt("yer")) ?: continue
            val m = EgitimBirlesimi.hafizaBirlestir(eldeki[i to y], h.getString("veri"), p.alan[h.getInt("is")] ?: emptyMap()) ?: continue
            eldeki[i to y] = m; yeni[i to y] = m
        }
        s.eklenen += yeni.size + p.eklenen
        s.atlanan.addAll(p.atlanan)
        v.put("isler", JSONObject(p.isler.toString()).put("hafiza", JSONArray().also { a -> for ((k, m) in yeni) a.put(JSONObject().put("is", k.first).put("yer", k.second).put("veri", m)) }))
        v.put("tercihler", tercihBirlestir(yerel.optJSONObject("tercihler") ?: JSONObject(), dosya.optJSONObject("tercihler") ?: JSONObject(), e))
        return v
    }

    private fun tercihBirlestir(y: JSONObject, d: JSONObject, e: KimlikEsleme): JSONObject {
        val r = JSONObject()
        for (k in d.keys()) {
            val m = d.getString(k)
            when {
                k == "ayarlar" || k.startsWith("sonKullanim") || k == "sonYer" -> {}
                k == "derinIzin" -> runCatching { val a = JSONArray(y.optString(k, "[]")); val b = JSONArray(m)
                    val l = ((0 until a.length()).map(a::getString) + (0 until b.length()).map(b::getString)).distinct().take(8); r.put(k, JSONArray(l).toString()) }
                k == "oyalayanlar" -> runCatching { val a = JSONObject(m); val b = JSONObject(y.optString(k, "{}")); for (q in b.keys()) a.put(q, b.get(q)); r.put(k, a.toString()) }
                k == "seyirEsler" -> {
                    val es = LinkedHashMap<Int, Int>()
                    fun oku(x: String) = x.split(' ').mapNotNull { q -> q.split(':').takeIf { it.size == 2 }?.let { (a, b) -> (a.toIntOrNull() ?: return@let null) to (b.toIntOrNull() ?: return@let null) } }
                    for ((a, b) in oku(m)) { val p = e.ortam(a); val q = e.ortam(b); if (p > 0 && q > 0 && p != q) es[p] = q }
                    for ((a, b) in oku(y.optString(k))) es[a] = b
                    r.put(k, es.entries.joinToString(" ") { "${it.key}:${it.value}" })
                }
                k.startsWith("ekran_") -> { val q = k.removePrefix("ekran_").toIntOrNull()?.let(e::yer); if (q != null && !y.has("ekran_$q")) r.put("ekran_$q", m) }
                !y.has(k) && e.ayni -> r.put(k, m)
            }
        }
        return r
    }
}

/**
 * Aşamalı geri yükleme. alan: yedeklenmeyen geçici klasör. kok: eğitim klasörlerinin durduğu yer.
 * Dosya önce bütünüyle açılıp doğrulanır, yeni klasörler yanda hazırlanır, "durum" yazılınca değiştirilir. Uygulama o sırada
 * kapanırsa açılışta [tamamla] bitirir; veri yazılamazsa eski klasörler geri konur.
 */
class GeriYukleme(private val alan: File, private val kok: File) {
    private val acik = File(alan, "acik")
    private val yeni = File(alan, "yeni")
    private val eski = File(alan, "eski")
    private val durum = File(alan, "durum")
    private val veriDosyasi = File(alan, "veri.json")

    class Acik(val surum: JSONObject, val yedek: JSONObject, val klasor: File) { val egitim get() = surum.optString("kapsam") == "egitim" }

    fun ac(giris: InputStream): Acik {
        check(!bekliyor) { "bekleyen geri yükleme var" }
        temizle()
        EgitimZip.ac(giris, acik, { alan.usableSpace })
        val s = json(File(acik, EgitimZip.SURUM_ADI)); val y = json(File(acik, EgitimZip.YEDEK_ADI))
        if (s.optString("program") != "cinar") throw EgitimZip.Hata("Bu dosya Çınar yedeği değil")
        if (s.optInt("bicim") !in 1..EgitimAktarim.BICIM) throw EgitimZip.Hata("Dosya daha yeni bir sürümün")
        try { EgitimAktarim.dogrula(y) } catch (e: Exception) { throw EgitimZip.Hata("Dosya bozuk", e) }
        return Acik(s, y, File(acik, EgitimZip.KOK.trimEnd('/')).also { it.mkdirs() })
    }
    private fun json(f: File) = try { JSONObject(f.readText()) } catch (e: Exception) { throw EgitimZip.Hata("Dosya bozuk", e) }

    fun degistir(a: Acik) {
        val veri = EgitimAktarim.degistirVerisi(a.yedek, a.egitim)
        yeni.deleteRecursively()
        if (!a.klasor.renameTo(yeni)) throw EgitimZip.Hata("Geçici klasör taşınamadı")
        isaretle(veri, (KLASORLER + klasorler(yeni)).distinct(), klasorler(yeni))
    }

    /** yerel: bu tabletin dökümü. ozel: bilinmeyen dosya türünü birleştiren. */
    fun ekle(a: Acik, yerel: JSONObject, ozel: (String, File, File) -> Boolean = { _, _, _ -> false }): BirlesimSonucu {
        val adlar = klasorler(a.klasor)
        val boy = adlar.sumOf { d -> File(kok, d).walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        if (alan.usableSpace < boy + (64L shl 20)) throw EgitimZip.Hata("Depolamada yer yok")
        // Eldekinin kopyasının üstünde çalışılır; asıl klasörler değişime dek yerinde durur.
        yeni.deleteRecursively(); yeni.mkdirs()
        for (d in adlar) File(kok, d).let { k -> if (k.isDirectory) for (f in k.walkTopDown()) {
            val h = File(File(yeni, d), f.toRelativeString(k))
            if (f.isDirectory) h.mkdirs() else { f.copyTo(h, overwrite = true); h.setLastModified(f.lastModified()) }
        } }
        val ortam = fun(k: File) = File(k, "ag/ortam").takeIf { it.isFile }?.let { Saglama.al(it.readBytes()) }
        val (ortamYeni, es) = EgitimBirlesimi.ortamBirlestir(ortam(yeni), ortam(a.klasor))
        val p = EgitimAktarim.plan(yerel.optJSONObject("isler") ?: JSONObject(), a.yedek.optJSONObject("isler") ?: JSONObject(), es)
        val s = EgitimBirlesimi.birlestir(a.klasor, yeni, p.esleme, ortamYeni, ozel)
        val v = EgitimAktarim.ekleVerisi(yerel, a.yedek, p, s)
        // Yeni örnek geldiyse ağ kapıları yeniden işletilir.
        if (s.ogrenecek) v.getJSONObject("tercihler").put("agHemen", "1")
        isaretle(v, klasorler(yeni), klasorler(yeni))
        return s
    }

    private fun klasorler(k: File) = k.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted().orEmpty()

    private fun isaretle(veri: JSONObject, adlar: List<String>, yeniVar: List<String>) {
        eski.deleteRecursively()
        yazDiske(veriDosyasi, veri.toString())
        yazDiske(durum, JSONObject().put("adlar", JSONArray(adlar)).put("yeni", JSONArray(yeniVar)).toString())
    }
    private fun yazDiske(f: File, m: String) {
        val g = File(f.path + ".yeni")
        FileOutputStream(g).use { it.write(m.toByteArray()); it.fd.sync() }
        if (!g.renameTo(f)) throw EgitimZip.Hata("Geçici dosya yazılamadı")
    }

    /** Hazırlanmış ama bitmemiş bir değişim var. */
    val bekliyor get() = durum.isFile

    private fun listeler(): Pair<List<String>, Set<String>> {
        val j = JSONObject(durum.readText()); val a = j.getJSONArray("adlar"); val y = j.getJSONArray("yeni")
        return List(a.length()) { a.getString(it) } to List(y.length()) { y.getString(it) }.toHashSet()
    }

    /** Klasörleri yerine koyar. Depolar kurulmadan çağrılabilir; yinelenirse bir şey bozmaz. */
    fun klasorleriKoy() { val (a, y) = listeler(); KlasorDegisimi.uygula(kok, yeni, eski, a, y) }

    /** Klasörleri koyar, veriyi yazdırır, geçiciyi siler. Olmazsa eski klasörler geri gelir ve hata atılır. */
    fun tamamla(uygula: (JSONObject) -> Unit) {
        try { klasorleriKoy(); uygula(JSONObject(veriDosyasi.readText())) }
        catch (e: Throwable) { geriAl(); throw e }
        temizle()
    }

    fun geriAl() {
        if (bekliyor) { val (a, y) = listeler(); KlasorDegisimi.geriAl(kok, yeni, eski, a, y) }
        temizle()
    }

    /** Önce durum silinir: yarım silinen geçici klasör bir daha uygulanmaz. */
    fun temizle() { durum.delete(); alan.deleteRecursively() }

    private companion object { val KLASORLER = listOf("ag", "ileri", "foto") }
}

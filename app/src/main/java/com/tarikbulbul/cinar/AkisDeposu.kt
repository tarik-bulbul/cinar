package com.tarikbulbul.cinar

import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.AkisDosyasi
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.EgitimOturumu
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONArray
import org.json.JSONObject

/**
 * İleri eğitimin sayı akışları ve onlardan eğitilen hareket modelleri, (iş, açı) başına. Görüntü içermez.
 * a: ileri eğitimin tamamı, s: serbest eğitimde yönergeyle etiketlenen bölümler ve dağılma örnekleri, y: kullanıcının sorulara yanıtları, m: eğitilmiş model.
 *
 * a, s ve y büyüyen dosyalardır ([AkisDosyasi]): her kayıt ayrı bir oturum olarak, anıyla sona eklenir, tamamı durur. Eğitim çok uzun kaydın dengeli bir bölümünü okur.
 */
class AkisDeposu(private val kok: File) {
    /** Silinecek eğitimin çıkarıldığı dosya, yerine konana dek. */
    private val silinen = File(kok, "sil.yeni")
    init { kok.mkdirs(); silinen.delete() }

    private fun dosya(tur: Char, isi: Int, yer: Int) = File(kok, "${tur}_${isi}_$yer")
    private val yarimDosya = File(kok, "yarim")

    /** Yazarken kapanırsa eski dosya bozulmadan kalır. */
    private fun yaz(f: File, m: ByteArray) {
        try { val g = File(f.path + ".yeni"); g.writeBytes(m); if (!g.renameTo(f)) { f.delete(); g.renameTo(f) } } catch (e: Exception) { Log.e("Cinar", "akış yazılamadı", e) }
    }
    private fun oku(f: File): ByteArray? = try { if (f.exists()) f.readBytes() else null } catch (e: Exception) { null }

    @Synchronized fun varMi(isi: Int, yer: Int) = dosya('a', isi, yer).exists()
    private fun ekle(f: File, boy: Long, a: Akis?, an: Long = 0L) { try { AkisDosyasi.yaz(f, boy, a, an) } catch (e: Exception) { Log.e("Cinar", "akış yazılamadı", e) } }

    @Synchronized fun egitim(isi: Int, yer: Int, enCok: Int = AkisDosyasi.EGITIM): Akis? = AkisDosyasi.oku(dosya('a', isi, yer), enCok)
    @Synchronized fun egitimYaz(isi: Int, yer: Int, a: Akis?) { if (a == null) dosya('a', isi, yer).delete() else yaz(dosya('a', isi, yer), a.yaz()); dosya('m', isi, yer).delete() }
    /** Yeni ileri eğitim öncekilerin ardına eklenir. Dönüş: ekleme geri alınırsa kalacak bölümün boyu ve satır sayısı. */
    @Synchronized fun egitimEkle(isi: Int, yer: Int, a: Akis, an: Long = System.currentTimeMillis()): Pair<Long, Int> { val f = dosya('a', isi, yer); val o = AkisDosyasi.son(f); val n = AkisDosyasi.ozet(f)?.first ?: 0; ekle(f, o, a, an); dosya('m', isi, yer).delete(); return o to n }
    @Synchronized fun egitimGeri(isi: Int, yer: Int, boy: Long) { val f = dosya('a', isi, yer); if (f.exists() && AkisDosyasi.sinirMi(f, boy)) ekle(f, boy, null); dosya('m', isi, yer).delete() }

    @Synchronized fun yanit(isi: Int, yer: Int): Akis? = AkisDosyasi.oku(dosya('y', isi, yer), AkisDosyasi.EGITIM)
    @Synchronized fun yanitEkle(isi: Int, yer: Int, a: Akis, an: Long = System.currentTimeMillis()) { val f = dosya('y', isi, yer); ekle(f, AkisDosyasi.son(f), a, an); dosya('m', isi, yer).delete() }

    @Synchronized fun yanitVar(isi: Int, yer: Int) = dosya('y', isi, yer).exists()
    /** Yanıtın kayıttaki yeri tek mi: [AkisDosyasi.yanitSay]. Uzun sürebilir, kilit almaz. */
    fun yanitSay(isi: Int, yer: Int, dagilma: Boolean, izler: List<ShortArray>): Int = AkisDosyasi.yanitSay(dosya('y', isi, yer), dagilma, izler)
    /**
     * Yanıtın etiketi kayıtta değişir, yeni null: bölümü çıkar. Dosya yanda hazırlanır, kilit almaz; yanıt ekleyen iş parçacığında çağrılır.
     * Dönüş: değişti mi. Yerine konamadıysa hata verir.
     */
    fun yanitDuzelt(isi: Int, yer: Int, dagilma: Boolean, izler: List<ShortArray>, yeni: Boolean?): Boolean { val f = dosya('y', isi, yer); val g = File(kok, "duzeltme.yeni"); val boy = f.length(); val ani = f.lastModified()
        try { val kalan = AkisDosyasi.yanitDegistir(f, g, dagilma, izler, yeni) ?: return false
            synchronized(this) { // Açının kaydı bu arada silindiyse geri gelmez.
                if (!f.exists()) return false
                check(f.length() == boy && f.lastModified() == ani) { "yanıt kaydı değişti" }
                check(if (kalan == 0) f.delete() else g.renameTo(f)) { "yanıt kaydı yerine konamadı" }; dosya('m', isi, yer).delete() }
            return true } finally { g.delete() } }

    /** Eğitime yetecek kayıt var mı: ileri ya da serbest eğitim. Yalnız dağılma örneği yetmez. */
    fun veriVar(isi: Int, yer: Int) = varMi(isi, yer) || oturumlar('s', isi, yer).any { !it.gosteri }
    @Synchronized fun serbestVar(isi: Int, yer: Int) = dosya('s', isi, yer).exists()
    @Synchronized fun serbest(isi: Int, yer: Int, enCok: Int = AkisDosyasi.EGITIM): Akis? = AkisDosyasi.oku(dosya('s', isi, yer), enCok)
    /** Son serbest eğitimin anı, bilinmiyorsa dosyanın son yazıldığı; yoksa 0. Dağılma örneği sayılmaz: günü, o günün yanıtlarını eğitim oturumuna çevirmesin. */
    fun serbestAni(isi: Int, yer: Int): Long = oturumlar('s', isi, yer).lastOrNull { !it.gosteri }?.let { if (it.an > 0) it.an else dosya('s', isi, yer).lastModified() } ?: 0L
    /** Önceki oturumların boyu. Süren oturumun bölümleri her yazışta bunun ardına baştan yazılır. */
    @Synchronized fun serbestBoyu(isi: Int, yer: Int): Long = AkisDosyasi.son(dosya('s', isi, yer))
    /** Dönüş: kullanılan boy. Dosya bu arada değiştiyse verilenden başkadır. Süren oturumun anı ilk yazıldığı andır, baştan yazılınca değişmez. */
    @Synchronized fun serbestYaz(isi: Int, yer: Int, boy: Long, a: Akis, an: Long = System.currentTimeMillis()): Long { val f = dosya('s', isi, yer); val o = if (AkisDosyasi.sinirMi(f, boy)) boy else AkisDosyasi.son(f); ekle(f, o, a.takeIf { it.n > 0 }, AkisDosyasi.oturumAni(f, o).let { if (it != 0L) it else an }); return o }
    /** Dağılma örneği serbest eğitimlerin ardına kendi oturumu olarak eklenir, öncekilere dokunulmaz. */
    @Synchronized fun dagilmaEkle(isi: Int, yer: Int, a: Akis, an: Long) { val f = dosya('s', isi, yer); ekle(f, AkisDosyasi.son(f), a, an); dosya('m', isi, yer).delete() }
    /** Satır sayısı ve aralıklar, yoksa null. */
    @Synchronized fun serbestOzeti(isi: Int, yer: Int): Pair<Int, List<Akis.Aralik>>? = AkisDosyasi.ozet(dosya('s', isi, yer))
    @Synchronized fun serbestSil(isi: Int, yer: Int) { dosya('s', isi, yer).delete() }

    // ---- Tek tek eğitimler ----

    private class Ozet(val boy: Long, val ani: Long, val l: List<EgitimOturumu>)
    private val ozetler = java.util.concurrent.ConcurrentHashMap<String, Ozet>()
    /** Kayıttaki eğitimler, eskiden yeniye. Dosya değişmedikçe bellektendir. Kilit almaz: dosya yerinde değiştirilmez, yenisi adıyla konur. */
    fun oturumlar(tur: Char, isi: Int, yer: Int): List<EgitimOturumu> { val f = dosya(tur, isi, yer); val boy = f.length(); val ani = f.lastModified()
        ozetler[f.name]?.let { if (it.boy == boy && it.ani == ani) return it.l }
        return AkisDosyasi.oturumlar(f)?.also { ozetler[f.name] = Ozet(boy, ani, it) } ?: emptyList() }

    /** Hazırlanmış silme. kalan: öteki eğitimler, eskiden yeniye. */
    class Silme(val tur: Char, val isi: Int, val yer: Int, val oturum: EgitimOturumu, val kalan: List<EgitimOturumu>, internal val boy: Long, internal val ani: Long)
    /** Eğitimin çıkarıldığı dosyayı yanda yazar, asıl dosya durur. Uzun sürebilir, kilit almaz; aynı anda tek silme yapılır. null: o kimlikte eğitim yok. */
    fun silHazirla(tur: Char, isi: Int, yer: Int, kimlik: String): Silme? { val f = dosya(tur, isi, yer); val boy = f.length(); val ani = f.lastModified()
        return AkisDosyasi.ayikla(f, kimlik, silinen)?.let { (o, kalan) -> Silme(tur, isi, yer, o, kalan, boy, ani) } }
    /** Dosya hazırlıktan beri değişmedi mi. */
    @Synchronized fun silGecerli(s: Silme): Boolean = dosya(s.tur, s.isi, s.yer).let { it.exists() && it.length() == s.boy && it.lastModified() == s.ani }
    /** Hazırlanan dosya asıl dosyanın yerine geçer. false: geçemedi, asıl dosya olduğu gibi durur. */
    @Synchronized fun silKoy(s: Silme): Boolean { if (!silGecerli(s)) return false; val f = dosya(s.tur, s.isi, s.yer)
        // Serbest eğitimin günü dosyanın anından okunur, silmeyle bugüne kaymasın.
        if (s.kalan.isEmpty()) { silinen.delete(); if (!f.delete()) return false } else { silinen.setLastModified(s.ani); if (!silinen.renameTo(f)) return false }
        dosya('m', s.isi, s.yer).delete(); return true }
    fun silBirak() { silinen.delete() }

    /** Kayıtların her birinden eğitime en çok bu kadar satır alınır: çok iş ve açı varken hepsi birden belleğe sığsın. Az kayıtta hepsi. */
    @Synchronized fun egitimPayi(yerler: List<Pair<Int, Int>>): Int = AkisDosyasi.pay(yerler.flatMap { (i, y) -> "as".mapNotNull { AkisDosyasi.ozet(dosya(it, i, y))?.first } })
    @Synchronized fun modelSil(isi: Int, yer: Int) { dosya('m', isi, yer).delete() }

    @Synchronized fun model(isi: Int, yer: Int): Davranis? = oku(dosya('m', isi, yer))?.let(Davranis::oku)
    @Synchronized fun modelYaz(isi: Int, yer: Int, m: Davranis?) { if (m == null) dosya('m', isi, yer).delete() else yaz(dosya('m', isi, yer), m.yaz()) }

    @Synchronized fun yarim(): Akis? = oku(yarimDosya)?.let(Akis::oku)
    @Synchronized fun yarimYaz(m: ByteArray?) { if (m == null) yarimDosya.delete() else yaz(yarimDosya, m) }

    /** İleri eğitimin kaydı ve yanıtlar. Serbest eğitimin etiketleri durur. */
    @Synchronized fun ileriSil(isi: Int, yer: Int) { for (k in "aym") dosya(k, isi, yer).delete() }

    /** null: hepsi. */
    @Synchronized fun sil(isi: Int?, yer: Int?) {
        kok.listFiles()?.forEach { f -> val p = f.name.split('_'); if (p.size == 3 && (isi == null || p[1] == "$isi") && (yer == null || p[2] == "$yer")) f.delete() }
        if (isi == null && yer == null) yarimDosya.delete()
    }

    /** Modeller yedeğe girmez, akıştan yeniden eğitilir. */
    @Synchronized fun yedek(): JSONArray = JSONArray().also { a ->
        kok.listFiles()?.sortedBy { it.name }?.forEach { f -> val p = f.name.split('_'); if (p.size == 3 && p[0] != "m" && !f.name.endsWith(".yeni")) oku(f)?.let { m ->
            a.put(JSONObject().put("ad", f.name).put("veri", Base64.encodeToString(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(m) } }.toByteArray(), Base64.NO_WRAP))) } }
    }

    @Synchronized fun yukle(a: JSONArray?) {
        sil(null, null)
        for (i in 0 until (a?.length() ?: 0)) a!!.getJSONObject(i).let { o ->
            val p = o.getString("ad").split('_'); val isi = p.getOrNull(1)?.toIntOrNull(); val yer = p.getOrNull(2)?.toIntOrNull()
            if (p.size != 3 || p[0] !in setOf("a", "y", "s") || isi == null || yer == null) return@let
            runCatching { GZIPInputStream(ByteArrayInputStream(Base64.decode(o.getString("veri"), Base64.NO_WRAP))).use { it.readBytes() } }.getOrNull()?.let { m -> if (Akis.oku(m) != null) yaz(dosya(p[0][0], isi, yer), m) }
        }
    }
}

package com.tarikbulbul.cinar

import com.tarikbulbul.cinar.cekirdek.Alan
import com.tarikbulbul.cinar.cekirdek.AlanAdi
import com.tarikbulbul.cinar.cekirdek.EgitimSonucu
import com.tarikbulbul.cinar.cekirdek.Esleme
import com.tarikbulbul.cinar.cekirdek.FotoDeposu
import com.tarikbulbul.cinar.cekirdek.FotoKumesi
import com.tarikbulbul.cinar.cekirdek.Hafiza
import com.tarikbulbul.cinar.cekirdek.KonumOlcusu
import com.tarikbulbul.cinar.cekirdek.Taban
import com.tarikbulbul.cinar.cekirdek.Yerlesim
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONArray
import org.json.JSONObject

/** İş türü ve o işte bakılan alanların adları. Öğrenilen haritalar ayrı saklanır. */
class Is(val id: Int, var ad: String, val alanlar: ArrayList<AlanAdi>)

/** Tabletin durduğu yer: önde, solda, sağda. Bütün işlerde ortaktır. */
class Yer(val id: Int, var ad: String, val govde: Float, /** Optimizasyonda alınan ölçü. */ var olcu: KonumOlcusu? = null)

class Isler(private val ayar: Ayarlar, private val depo: Depo, private val akislar: AkisDeposu, private val fotolar: FotoDeposu) {
    val liste = ArrayList<Is>()
    val yerler = ArrayList<Yer>()
    var secili: Is
        private set
    /** Kalıcı eğitim, (iş, açı) başına. */
    private val hafizalar = HashMap<Pair<Int, Int>, String>()

    init {
        ayar.oku(AD)?.let { runCatching { coz(JSONArray(it)) } }
        if (liste.isEmpty()) {
            liste.add(Is(1, "Genel", arrayListOf(AlanAdi(1, "Tablet"))))
            liste.add(Is(2, DEFTER, arrayListOf(AlanAdi(1, DEFTER))))
            liste.add(Is(3, "Ders", arrayListOf(AlanAdi(1, "Tablet"), AlanAdi(2, DEFTER))))
        }
        ayar.oku(YERLER)?.let { runCatching { yerleriCoz(JSONArray(it)) } }
        if (ayar.oku(TABAN_SURUM) != TABAN) tabanlariYenile()
        hafizalar.putAll(depo.hafizalar())
        for ((k, m) in hafizalar.toList()) fotoTasi(k.first, k.second, m)
        if (ayar.oku(HAFIZA_SURUM) == null) eskidenGec()
        if (ayar.oku(DEFTER_SURUM) == null) { kitapDefter(); ayar.sakla(DEFTER_SURUM, "1") }
        secili = liste.firstOrNull { it.id == ayar.oku(SECILI)?.toIntOrNull() } ?: liste[0]
    }

    private fun coz(a: JSONArray) {
        for (i in 0 until a.length()) a.getJSONObject(i).let { o ->
            val l = o.getJSONArray("alanlar")
            liste.add(Is(o.getInt("id"), o.getString("ad"), ArrayList((0 until l.length()).map { k -> l.getJSONObject(k).let { AlanAdi(it.getInt("id"), it.getString("ad")) } })))
        }
    }

    /** Seçili iş yalnız defterle çalışma. Yazarken öne eğilmek olağandır. */
    val yalnizDefter: Boolean get() = secili.alanlar.isNotEmpty() && secili.alanlar.all { it.ad == DEFTER }

    /** Önceki sürümde defterle çalışma "Kitap", tek başına işi "Okuma" adını taşıyordu. Numaralar değişmez, eğitim durur. */
    private fun kitapDefter() {
        var degisti = false
        for (i in liste) for (n in i.alanlar.indices) if (i.alanlar[n].ad == "Kitap") {
            i.alanlar[n] = AlanAdi(i.alanlar[n].id, DEFTER); degisti = true
            if (i.alanlar.size == 1 && i.ad == "Okuma" && liste.none { it.ad == DEFTER }) i.ad = DEFTER
        }
        if (degisti) yaz()
    }

    private fun yerleriCoz(a: JSONArray) { for (i in 0 until a.length()) a.getJSONObject(i).let { yerler.add(Yer(it.getInt("id"), it.getString("ad"), it.getDouble("govde").toFloat(), it.optString("olcu").ifEmpty { null }?.let(KonumOlcusu::oku))) } }
    private fun yerJson() = JSONArray().also { a -> for (y in yerler) a.put(JSONObject().put("id", y.id).put("ad", y.ad).put("govde", y.govde.toDouble()).also { o -> y.olcu?.let { o.put("olcu", it.yaz()) } }) }
    private fun yerYaz() = ayar.sakla(YERLER, yerJson().toString())

    /** Önceki sürümün alan haritaları kalıcı eğitime ilk örnek olarak geçer. */
    private fun eskidenGec() {
        for (i in liste) for (y in yerler) {
            val l = i.alanlar.mapNotNull { a -> metin(i.id, y.id, a.id)?.let { Alan.oku(a.id, a.ad, it) } }
            if (l.isNotEmpty() && (i.id to y.id) !in hafizalar) hafizaYaz(i.id, y.id, Hafiza.tohum(l).yaz())
        }
        ayar.sakla(HAFIZA_SURUM, "1")
    }

    private fun hafizaYaz(isi: Int, yer: Int, m: String) { if (hafizalar.put(isi to yer, m) != m) depo.hafizaYaz(isi, yer, m) }
    private fun hafizaSil(isi: Int?, yer: Int?) { hafizalar.keys.removeAll { (isi == null || it.first == isi) && (yer == null || it.second == yer) }; depo.hafizaSil(isi, yer); akislar.sil(isi, yer); fotolar.sil(isi, yer) }
    fun hafiza(isi: Int, yer: Int): Hafiza? = hafizalar[isi to yer]?.let { Hafiza.oku(it) }?.also { it.fotoBagla { fotolar.al(isi, yer) } }

    /** 4.8'e dek fotoğraf etiketleri eğitimin metnindeydi. Kendi dosyalarına geçer; dosya yazılamazsa metin olduğu gibi durur. */
    private fun fotoTasi(isi: Int, yer: Int, m: String) {
        if (!FOTO_SATIRI.containsMatchIn(m)) return
        val h = Hafiza.oku(m) ?: return; h.fotoBagla { fotolar.al(isi, yer) }
        if (fotolar.yaz(isi, yer, h.fotolar)) hafizaYaz(isi, yer, h.yaz())
    }

    /** Seçili işin fotoğrafları ölçüm başlamadan okunur. Kendi iş parçacığında çağrılır. */
    fun fotoHazirla(isi: Int, yerler: List<Int>) = fotolar.hazirla(yerler.map { isi to it })
    /** Fotoğraf dosyaları geri yüklendi. */
    fun fotoTazele() = fotolar.tazele()
    /** Kayıtlı hafızalar, dosyadaki biçimiyle. Çözmesi uzun sürebilir, kilit dışında yapılır. */
    fun hafizaMetinleri(): Map<Pair<Int, Int>, String> = HashMap(hafizalar)
    /** Açık olmayan bir açının fotoğrafları. Kilit dışında çağrılabilir. */
    fun fotoKumesi(isi: Int, yer: Int): FotoKumesi = fotolar.al(isi, yer)

    fun yerAdi(id: Int) = yerler.firstOrNull { it.id == id }?.ad ?: ""

    // ---- Konum optimizasyonu ----

    /** Eğitimin ait olduğu konum. Optimize edilen öteki konumlar buna çevrilir. 0: daha belirlenmedi. */
    val birincil: Int get() = ayar.oku(BIRINCIL)?.toIntOrNull()?.takeIf { b -> yerler.any { it.id == b && it.olcu != null } } ?: 0
    fun birincilYap(id: Int, o: KonumOlcusu) { yerler.firstOrNull { it.id == id }?.olcu = o; ayar.sakla(BIRINCIL, id.toString()); yerYaz() }
    fun olcuYaz(id: Int, o: KonumOlcusu) { yerler.firstOrNull { it.id == id }?.olcu = o; yerYaz() }

    /** Ölçüyü daha önce optimize edilmiş konumlarla karşılaştırır. 0: yeni konum. */
    fun olculenYer(o: KonumOlcusu): Int = yerler.firstOrNull { y -> y.id != birincil && y.olcu?.let { Esleme.kur(it, o)?.ayni } == true }?.id ?: 0
    /** Bu konumu birincil konuma çeviren eşleme. Seçili işin birincil konumda eğitimi yoksa null. */
    private fun esleme(y: Yer): Esleme? {
        val b = birincil; if (b == 0 || y.id == b || (secili.id to b) !in hafizalar) return null
        return y.olcu?.let { o -> Esleme.kur(yerler.first { it.id == b }.olcu!!, o) }
    }

    /** Yeni öğrenilen açıya kayıt açar. Başka bir işte aynı açı varsa onu kullanır. */
    fun yerBul(govde: Float): Yer {
        yerler.firstOrNull { y -> kotlin.math.abs(y.govde - govde) < 25f && (secili.id to y.id) !in hafizalar }?.let { return it }
        return yerEkle(govde)
    }

    fun yerEkle(govde: Float): Yer {
        val kok = if (govde > 35f) "Sağda" else if (govde < -35f) "Solda" else "Önde"
        // En uzun süredir kullanılmayan açı yer açar.
        if (yerler.size >= EN_COK_YER) yerSil((yerler.firstOrNull { y -> y.id != birincil && liste.none { ileriOzet(it.id, y.id) != null } } ?: yerler.first { it.id != birincil }).id)
        var ad = kok; var n = 2
        while (yerler.any { it.ad == ad }) ad = "$kok ${n++}"
        // Silinen açının numarası yeniden verilmez: ona ait anlar ve olağan hâl yeni açıya geçmesin.
        val no = maxOf(yerler.maxOfOrNull { it.id } ?: 0, ayar.oku(SON_YER_NO)?.toIntOrNull() ?: 0) + 1
        ayar.sakla(SON_YER_NO, no.toString())
        return Yer(no, ad, govde).also { yerler.add(it); yerYaz() }
    }

    fun yerSil(id: Int) {
        if (id > (ayar.oku(SON_YER_NO)?.toIntOrNull() ?: 0)) ayar.sakla(SON_YER_NO, id.toString())
        for (i in liste) for (a in i.alanlar) ayar.sakla(anahtar(i.id, id, a.id), null)
        hafizaSil(null, id)
        yerler.removeAll { it.id == id }; yerYaz()
    }

    fun yerAdla(id: Int, ad: String) { yerler.firstOrNull { it.id == id }?.let { it.ad = temiz(ad); yerYaz() } }

    private fun yaz() = ayar.sakla(AD, json(false).toString())

    private fun json(haritayla: Boolean) = JSONArray().also { a ->
        for (i in liste) a.put(JSONObject().put("id", i.id).put("ad", i.ad).put("alanlar", JSONArray().also { l ->
            for (x in i.alanlar) l.put(JSONObject().put("id", x.id).put("ad", x.ad).also { o ->
                if (haritayla) o.put("haritalar", JSONObject().also { h -> for (y in yerler) metin(i.id, y.id, x.id)?.let { h.put(y.id.toString(), it) } })
            })
        }))
    }

    fun ad(id: Int) = liste.firstOrNull { it.id == id }?.ad ?: "Diğer"

    fun sec(id: Int): Boolean {
        val i = liste.firstOrNull { it.id == id } ?: return false
        if (i === secili) return false
        secili = i; ayar.sakla(SECILI, id.toString())
        return true
    }

    fun ekle(ad: String): Is {
        // Silinen işin numarası yeniden kullanılmaz, yoksa eski kayıtlar yeni işe karışır.
        val no = maxOf(liste.maxOfOrNull { it.id } ?: 0, ayar.oku(SON_NO)?.toIntOrNull() ?: 0) + 1
        ayar.sakla(SON_NO, no.toString())
        val i = Is(no, temiz(ad), arrayListOf(AlanAdi(1, "Tablet")))
        liste.add(i); yaz()
        return i
    }

    fun sil(id: Int): Boolean {
        if (liste.size < 2 || id == secili.id) return false
        val i = liste.firstOrNull { it.id == id } ?: return false
        i.alanlar.forEach { a -> yerler.forEach { ayar.sakla(anahtar(id, it.id, a.id), null) } }
        hafizaSil(id, null)
        liste.remove(i); yaz()
        return true
    }

    fun alanEkle(ad: String): AlanAdi {
        val a = AlanAdi((secili.alanlar.maxOfOrNull { it.id } ?: 0) + 1, temiz(ad))
        secili.alanlar.add(a); yaz()
        return a
    }

    fun alanSil(id: Int) {
        yerler.forEach { y ->
            ayar.sakla(anahtar(secili.id, y.id, id), null)
            hafiza(secili.id, y.id)?.let { h -> h.alanSil(id); if (h.bos) { hafizalar.remove(secili.id to y.id); depo.hafizaSil(secili.id, y.id); akislar.ileriSil(secili.id, y.id); fotolar.sil(secili.id, y.id) } else hafizaYaz(secili.id, y.id, h.yaz()) }
        }
        secili.alanlar.removeAll { it.id == id }; yaz()
    }

    /** Seçili işin bütün kamera açılarındaki kalıcı eğitimi. Aynı açıda başka işlerde öğrenilen yerler de eklenir. */
    fun yerlesimler(): List<Yerlesim> {
        val temel = yerler.mapNotNull { y -> if (esleme(y) == null) yerlesim(y) else null }
        // Optimize edilmiş konum birincil konumun eğitimini kullanır, ikisi aynı hafızayı büyütür.
        return temel + yerler.mapNotNull { y -> esleme(y)?.let { e -> temel.firstOrNull { it.id == birincil }?.let { b -> Yerlesim(b.id, y.ad, b.govde, hafiza = b.hafiza, ortak = { b.ortak }, ortakKareler = { b.ortakKareler }, esleme = e, konum = y.id) } } }
    }

    private fun yerlesim(y: Yer): Yerlesim? {
        val h = hafiza(secili.id, y.id) ?: return null
        return Yerlesim(y.id, y.ad, y.govde, hafiza = h, ortak = {
            liste.filter { it !== secili }.flatMap { i -> hafiza(i.id, y.id)?.alanlar(i.alanlar, 4f, 3f) ?: emptyList() }.mapIndexed { n, a -> Alan(-100 - n, "", a.goz, a.bas, Taban()) }
        }, ortakKareler = { liste.filter { it !== secili }.flatMap { i -> hafiza(i.id, y.id)?.ileriKareler ?: emptyList() } })
    }

    /** Birden çok alanı olan işin ileri eğitimi, alanların tek başına ileri eğitimine dayanır. Bu açıda eksik olanların adları. yer 0: hiçbir açıda olmayanlar. */
    fun ileriEksik(isi: Int, yer: Int): List<String> = ileriTemel(isi)
            .filter { t -> yerler.none { y -> (yer == 0 || y.id == yer) && hafizalar[t.id to y.id]?.contains("\nileri ") == true } }.map { it.ad }

    /** Birden çok alanı olan işin dayandığı tek alanlı işler. */
    fun ileriTemel(isi: Int): List<Is> {
        val i = liste.firstOrNull { it.id == isi }?.takeIf { it.alanlar.size > 1 } ?: return emptyList()
        return i.alanlar.mapNotNull { a -> liste.firstOrNull { it.alanlar.size == 1 && it.alanlar[0].ad == a.ad } }
    }

    fun ileriOzet(isi: Int, yer: Int): LongArray? = hafizalar[isi to yer]?.lineSequence()?.firstOrNull { it.startsWith("ileri ") }?.substring(6)?.split(' ')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == Hafiza.ILERI_OZET }?.toLongArray()
    /** İleri eğitimlerin tek tek sonuçları. Metnin başındadır, örnekler okunmaz. */
    fun egitimSonuclari(isi: Int, yer: Int): List<EgitimSonucu> = hafizalar[isi to yer]?.lineSequence()?.drop(2)?.takeWhile { '|' !in it }?.filter { it.startsWith(Hafiza.SONUC_ADI) }?.mapNotNull { EgitimSonucu.oku(it.substring(Hafiza.SONUC_ADI.length)) }?.toList().orEmpty()
    /** Kayıtlı eğitim yerinde düzeltilir. Ölçümdeki hafıza bundan ayrıdır. */
    fun hafizaDegistir(isi: Int, yer: Int, f: (Hafiza) -> Unit) { hafiza(isi, yer)?.let { h -> f(h); hafizaYaz(isi, yer, h.yaz()) } }

    /** Öğretilirken bilinen bir alanla aynı yerde çıktı. Ayrı haritası yoktur, yeniden sorulmaz. */
    fun ayniSay(yer: Int, id: Int) { if (yer > 0) ayar.sakla(anahtar(secili.id, yer, id), AYNI) }
    fun ogretilecek(): List<AlanAdi> = secili.alanlar.filter { a -> yerler.none { metin(secili.id, it.id, a.id) == AYNI } }

    /** Karışık çalışmada öğrenilen örnek, işin bütün alanlarını kapsar. */
    fun ogrenildi(isId: Int, alanId: Int, yer: Int = 0) = yerler.any { y ->
        (yer == 0 || y.id == yer) && hafizalar[isId to y.id]?.let { m -> m.split('\n').drop(2).any { it.split(' ', limit = 3).getOrNull(1).let { a -> a == "0" || a == "$alanId" } } } == true
    }
    fun sakla(yer: Int, h: Hafiza) {
        yerler.firstOrNull { it.id == yer }?.let { if (it !== yerler.last()) { yerler.remove(it); yerler.add(it); yerYaz() } }
        // Yazılamayan fotoğraf metne geçer.
        if (h.fotoYuklu) fotolar.yaz(secili.id, yer, h.fotolar)
        hafizaYaz(secili.id, yer, h.yaz())
    }

    /** Yalnız yeni fotoğraf etiketleri dosyaya eklenir, eğitimin metni yeniden yazılmaz. false: yazılamadı, [sakla] gerekir. */
    fun fotoSakla(yer: Int, h: Hafiza): Boolean = (secili.id to yer) in hafizalar && fotolar.yaz(secili.id, yer, h.fotolar)

    fun haritalariSil() {
        for (y in yerler) for (i in liste) for (a in i.alanlar) ayar.sakla(anahtar(i.id, y.id, a.id), null)
        hafizaSil(null, null)
        yerler.clear(); yerYaz()
    }

    private fun tabanlariYenile() {
        for (i in liste) for (y in yerler) for (a in i.alanlar) metin(i.id, y.id, a.id)?.let { m ->
            val p = m.split('\n')
            if (p.size >= 3) ayar.sakla(anahtar(i.id, y.id, a.id), (p.dropLast(1) + Taban.hareketiSil(p.last())).joinToString("\n"))
        }
        ayar.sakla(TABAN_SURUM, TABAN)
    }

    fun yedek(): JSONObject = JSONObject().put("taban", TABAN).put("isler", json(true)).put("yerler", yerJson()).put("birincil", birincil).put("defter", 1)
        .put("hafiza", JSONArray().also { a -> for ((k, m) in hafizalar) a.put(JSONObject().put("is", k.first).put("yer", k.second).put("veri", m)) }).put("akis", akislar.yedek())
        .put("foto", JSONArray().also { a -> for (f in fotolar.dosyalar()) a.put(JSONObject().put("ad", f.name).put("veri", Base64.encodeToString(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { z -> f.inputStream().use { it.copyTo(z) } } }.toByteArray(), Base64.NO_WRAP))) })

    /** Tek dosya için: akışlar ham dosyalarıyla ayrıca gider. */
    fun yedekYalin(): JSONObject = JSONObject().put("taban", TABAN).put("isler", json(true)).put("yerler", yerJson()).put("birincil", birincil).put("secili", secili.id)
        .put("sonIsNo", ayar.oku(SON_NO)?.toIntOrNull() ?: 0).put("sonYerNo", ayar.oku(SON_YER_NO)?.toIntOrNull() ?: 0)
        .put("hafiza", JSONArray().also { a -> for ((k, m) in hafizalar) a.put(JSONObject().put("is", k.first).put("yer", k.second).put("veri", m)) })

    fun yukle(o: JSONObject) {
        haritalariSil()
        liste.clear(); coz(o.getJSONArray("isler")); yerleriCoz(o.getJSONArray("yerler")); yerYaz(); ayar.sakla(BIRINCIL, o.optInt("birincil").toString())
        val a = o.getJSONArray("isler")
        for (i in 0 until a.length()) a.getJSONObject(i).let { q ->
            val l = q.getJSONArray("alanlar")
            for (k in 0 until l.length()) l.getJSONObject(k).let { x ->
                x.optJSONObject("haritalar")?.let { h -> for (y in h.keys()) ayar.sakla(anahtar(q.getInt("id"), y.toInt(), x.getInt("id")), h.getString(y)) }
            }
        }
        if (liste.isEmpty()) liste.add(Is(1, "Genel", arrayListOf(AlanAdi(1, "Tablet"))))
        secili = liste[0]; yaz(); if (!o.has("defter")) kitapDefter()
        if (o.optString("taban") != TABAN) tabanlariYenile()
        val h = o.optJSONArray("hafiza")
        if (h == null) eskidenGec() else for (i in 0 until h.length()) h.getJSONObject(i).let { q -> q.getString("veri").let { m -> if (Hafiza.oku(m) != null) { hafizaYaz(q.getInt("is"), q.getInt("yer"), m); fotoTasi(q.getInt("is"), q.getInt("yer"), m) } } }
        val f = o.optJSONArray("foto")
        for (i in 0 until (f?.length() ?: 0)) f!!.getJSONObject(i).let { q ->
            val p = q.getString("ad").split('_'); val isi = p.getOrNull(1)?.toIntOrNull(); val yer = p.getOrNull(2)?.toIntOrNull()
            if (p.size == 3 && isi != null && yer != null) runCatching { GZIPInputStream(ByteArrayInputStream(Base64.decode(q.getString("veri"), Base64.NO_WRAP))).use { it.readBytes() } }.getOrNull()?.let { fotolar.birlestir(isi, yer, it) }
        }
        akislar.yukle(o.optJSONArray("akis"))
    }

    private fun metin(i: Int, y: Int, a: Int) = ayar.oku(anahtar(i, y, a))
    private fun anahtar(i: Int, y: Int, a: Int) = "harita_${i}_${y}_$a"
    private fun temiz(m: String) = m.trim().take(24).ifEmpty { "Adsız" }

    companion object {
        /**
         * [yedekYalin] biçimindeki iş ve açıları ayarlara yazar; hafıza veritabanından, akışlar dosyalarından gelir.
         * Ardından Isler yeniden kurulmalıdır. Verilmiş numaralar unutulmaz: silinenin numarası yeniden kullanılmaz.
         */
        fun aktarimYaz(ayar: Ayarlar, o: JSONObject) {
            val a = o.optJSONArray("isler") ?: return
            val sade = JSONArray(a.toString()); var sonIs = maxOf(o.optInt("sonIsNo"), ayar.oku(SON_NO)?.toIntOrNull() ?: 0)
            for (i in 0 until sade.length()) sade.getJSONObject(i).let { q ->
                val is_ = q.getInt("id"); sonIs = maxOf(sonIs, is_); val l = q.getJSONArray("alanlar")
                for (k in 0 until l.length()) l.getJSONObject(k).let { x ->
                    x.optJSONObject("haritalar")?.let { h -> for (y in h.keys()) ayar.sakla("harita_${is_}_${y.toInt()}_${x.getInt("id")}", h.getString(y)) }
                    x.remove("haritalar")
                }
            }
            val yerler = o.optJSONArray("yerler") ?: JSONArray(); var sonYer = maxOf(o.optInt("sonYerNo"), ayar.oku(SON_YER_NO)?.toIntOrNull() ?: 0)
            for (i in 0 until yerler.length()) sonYer = maxOf(sonYer, yerler.getJSONObject(i).getInt("id"))
            if (sade.length() > 0) ayar.sakla(AD, sade.toString())
            ayar.sakla(YERLER, yerler.toString()); ayar.sakla(BIRINCIL, o.optInt("birincil").toString())
            if (o.has("secili")) ayar.sakla(SECILI, o.optInt("secili").toString())
            ayar.sakla(SON_NO, sonIs.toString()); ayar.sakla(SON_YER_NO, sonYer.toString())
            ayar.sakla(TABAN_SURUM, o.optString("taban", TABAN)); ayar.sakla(HAFIZA_SURUM, "1")
        }
        /** Tur numarası 4 ya da 5 olan örnek: fotoğraf etiketi. */ private val FOTO_SATIRI = Regex("\n[45] [-0-9 ]+\\|"); private const val DEFTER = "Defter"
        private const val DEFTER_SURUM = "defterSurum"; private const val BIRINCIL = "birincilYer"; private const val AD = "isler"; private const val SECILI = "seciliIs"; private const val YERLER = "yerler"; private const val AYNI = "="; private const val SON_NO = "sonIsNo"; private const val SON_YER_NO = "sonYerNo"; private const val HAFIZA_SURUM = "hafizaSurum"; private const val TABAN_SURUM = "tabanSurum"; private const val TABAN = "2"; private const val EN_COK_YER = 8
    }
}

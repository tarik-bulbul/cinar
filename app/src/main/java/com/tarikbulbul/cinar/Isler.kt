package com.tarikbulbul.cinar

import com.tarikbulbul.cinar.cekirdek.Alan
import com.tarikbulbul.cinar.cekirdek.AlanAdi
import com.tarikbulbul.cinar.cekirdek.Hafiza
import com.tarikbulbul.cinar.cekirdek.Taban
import com.tarikbulbul.cinar.cekirdek.Yerlesim
import org.json.JSONArray
import org.json.JSONObject

/** İş türü ve o işte bakılan alanların adları. Öğrenilen haritalar ayrı saklanır. */
class Is(val id: Int, var ad: String, val alanlar: ArrayList<AlanAdi>)

/** Tabletin durduğu yer: önde, solda, sağda. Bütün işlerde ortaktır. */
class Yer(val id: Int, var ad: String, val govde: Float)

class Isler(private val ayar: Ayarlar, private val depo: Depo, private val akislar: AkisDeposu) {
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
            liste.add(Is(2, "Okuma", arrayListOf(AlanAdi(1, "Kitap"))))
            liste.add(Is(3, "Ders", arrayListOf(AlanAdi(1, "Tablet"), AlanAdi(2, "Kitap"))))
        }
        ayar.oku(YERLER)?.let { runCatching { yerleriCoz(JSONArray(it)) } }
        if (ayar.oku(TABAN_SURUM) != TABAN) tabanlariYenile()
        hafizalar.putAll(depo.hafizalar())
        if (ayar.oku(HAFIZA_SURUM) == null) eskidenGec()
        secili = liste.firstOrNull { it.id == ayar.oku(SECILI)?.toIntOrNull() } ?: liste[0]
    }

    private fun coz(a: JSONArray) {
        for (i in 0 until a.length()) a.getJSONObject(i).let { o ->
            val l = o.getJSONArray("alanlar")
            liste.add(Is(o.getInt("id"), o.getString("ad"), ArrayList((0 until l.length()).map { k -> l.getJSONObject(k).let { AlanAdi(it.getInt("id"), it.getString("ad")) } })))
        }
    }

    private fun yerleriCoz(a: JSONArray) { for (i in 0 until a.length()) a.getJSONObject(i).let { yerler.add(Yer(it.getInt("id"), it.getString("ad"), it.getDouble("govde").toFloat())) } }
    private fun yerJson() = JSONArray().also { a -> for (y in yerler) a.put(JSONObject().put("id", y.id).put("ad", y.ad).put("govde", y.govde.toDouble())) }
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
    private fun hafizaSil(isi: Int?, yer: Int?) { hafizalar.keys.removeAll { (isi == null || it.first == isi) && (yer == null || it.second == yer) }; depo.hafizaSil(isi, yer); akislar.sil(isi, yer) }
    fun hafiza(isi: Int, yer: Int): Hafiza? = hafizalar[isi to yer]?.let { Hafiza.oku(it) }

    fun yerAdi(id: Int) = yerler.firstOrNull { it.id == id }?.ad ?: ""

    /** Yeni öğrenilen açıya kayıt açar. Başka bir işte aynı açı varsa onu kullanır. */
    fun yerBul(govde: Float): Yer {
        yerler.firstOrNull { y -> kotlin.math.abs(y.govde - govde) < 25f && (secili.id to y.id) !in hafizalar }?.let { return it }
        val kok = if (govde > 35f) "Sağda" else if (govde < -35f) "Solda" else "Önde"
        // En uzun süredir kullanılmayan açı yer açar.
        if (yerler.size >= EN_COK_YER) yerSil((yerler.firstOrNull { y -> liste.none { ileriOzet(it.id, y.id) != null } } ?: yerler.first()).id)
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
            hafiza(secili.id, y.id)?.let { h -> h.alanSil(id); if (h.bos) hafizaSil(secili.id, y.id) else hafizaYaz(secili.id, y.id, h.yaz()) }
        }
        secili.alanlar.removeAll { it.id == id }; yaz()
    }

    /** Seçili işin bütün kamera açılarındaki kalıcı eğitimi. Aynı açıda başka işlerde öğrenilen yerler de eklenir. */
    fun yerlesimler(): List<Yerlesim> = yerler.mapNotNull { y ->
        val h = hafiza(secili.id, y.id) ?: return@mapNotNull null
        Yerlesim(y.id, y.ad, y.govde, hafiza = h, ortak = {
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
    fun ileriSil(isi: Int, yer: Int) { hafiza(isi, yer)?.let { h -> h.ileriSil(); hafizaYaz(isi, yer, h.yaz()) }; akislar.sil(isi, yer) }

    /** Öğretilirken bilinen bir alanla aynı yerde çıktı. Ayrı haritası yoktur, yeniden sorulmaz. */
    fun ayniSay(yer: Int, id: Int) { if (yer > 0) ayar.sakla(anahtar(secili.id, yer, id), AYNI) }
    fun ogretilecek(): List<AlanAdi> = secili.alanlar.filter { a -> yerler.none { metin(secili.id, it.id, a.id) == AYNI } }

    /** Karışık çalışmada öğrenilen örnek, işin bütün alanlarını kapsar. */
    fun ogrenildi(isId: Int, alanId: Int, yer: Int = 0) = yerler.any { y ->
        (yer == 0 || y.id == yer) && hafizalar[isId to y.id]?.let { m -> m.split('\n').drop(2).any { it.split(' ', limit = 3).getOrNull(1).let { a -> a == "0" || a == "$alanId" } } } == true
    }
    fun sakla(yer: Int, h: Hafiza) {
        yerler.firstOrNull { it.id == yer }?.let { if (it !== yerler.last()) { yerler.remove(it); yerler.add(it); yerYaz() } }
        hafizaYaz(secili.id, yer, h.yaz())
    }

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

    fun yedek(): JSONObject = JSONObject().put("taban", TABAN).put("isler", json(true)).put("yerler", yerJson())
        .put("hafiza", JSONArray().also { a -> for ((k, m) in hafizalar) a.put(JSONObject().put("is", k.first).put("yer", k.second).put("veri", m)) }).put("akis", akislar.yedek())

    fun yukle(o: JSONObject) {
        haritalariSil()
        liste.clear(); coz(o.getJSONArray("isler")); yerleriCoz(o.getJSONArray("yerler")); yerYaz()
        val a = o.getJSONArray("isler")
        for (i in 0 until a.length()) a.getJSONObject(i).let { q ->
            val l = q.getJSONArray("alanlar")
            for (k in 0 until l.length()) l.getJSONObject(k).let { x ->
                x.optJSONObject("haritalar")?.let { h -> for (y in h.keys()) ayar.sakla(anahtar(q.getInt("id"), y.toInt(), x.getInt("id")), h.getString(y)) }
            }
        }
        if (liste.isEmpty()) liste.add(Is(1, "Genel", arrayListOf(AlanAdi(1, "Tablet"))))
        secili = liste[0]; yaz()
        if (o.optString("taban") != TABAN) tabanlariYenile()
        val h = o.optJSONArray("hafiza")
        if (h == null) eskidenGec() else for (i in 0 until h.length()) h.getJSONObject(i).let { q -> q.getString("veri").let { m -> if (Hafiza.oku(m) != null) hafizaYaz(q.getInt("is"), q.getInt("yer"), m) } }
        akislar.yukle(o.optJSONArray("akis"))
    }

    private fun metin(i: Int, y: Int, a: Int) = ayar.oku(anahtar(i, y, a))
    private fun anahtar(i: Int, y: Int, a: Int) = "harita_${i}_${y}_$a"
    private fun temiz(m: String) = m.trim().take(24).ifEmpty { "Adsız" }

    private companion object { const val AD = "isler"; const val SECILI = "seciliIs"; const val YERLER = "yerler"; const val AYNI = "="; const val SON_NO = "sonIsNo"; const val SON_YER_NO = "sonYerNo"; const val HAFIZA_SURUM = "hafizaSurum"; const val TABAN_SURUM = "tabanSurum"; const val TABAN = "2"; const val EN_COK_YER = 8 }
}

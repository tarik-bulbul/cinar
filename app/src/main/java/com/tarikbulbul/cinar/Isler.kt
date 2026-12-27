package com.tarikbulbul.cinar

import com.tarikbulbul.cinar.cekirdek.Alan
import com.tarikbulbul.cinar.cekirdek.AlanAdi
import com.tarikbulbul.cinar.cekirdek.Taban
import com.tarikbulbul.cinar.cekirdek.Yerlesim
import org.json.JSONArray
import org.json.JSONObject

/** İş türü ve o işte bakılan alanların adları. Öğrenilen haritalar ayrı saklanır. */
class Is(val id: Int, var ad: String, val alanlar: ArrayList<AlanAdi>)

/** Tabletin durduğu yer: önde, solda, sağda. Bütün işlerde ortaktır. */
class Yer(val id: Int, var ad: String, val govde: Float)

class Isler(private val ayar: Ayarlar) {
    val liste = ArrayList<Is>()
    val yerler = ArrayList<Yer>()
    var secili: Is
        private set

    init {
        ayar.oku(AD)?.let { runCatching { coz(JSONArray(it)) } }
        if (liste.isEmpty()) {
            liste.add(Is(1, "Genel", arrayListOf(AlanAdi(1, "Tablet"))))
            liste.add(Is(2, "Okuma", arrayListOf(AlanAdi(1, "Kitap"))))
            liste.add(Is(3, "Ders", arrayListOf(AlanAdi(1, "Tablet"), AlanAdi(2, "Kitap"))))
        }
        ayar.oku(YERLER)?.let { runCatching { yerleriCoz(JSONArray(it)) } }
        if (ayar.oku(TABAN_SURUM) != TABAN) tabanlariYenile()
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

    fun yerAdi(id: Int) = yerler.firstOrNull { it.id == id }?.ad ?: ""

    /** Yeni öğrenilen açıya kayıt açar. Başka bir işte aynı açı varsa onu kullanır. */
    fun yerBul(govde: Float): Yer {
        yerler.firstOrNull { y -> kotlin.math.abs(y.govde - govde) < 25f && secili.alanlar.none { metin(secili.id, y.id, it.id) != null } }?.let { return it }
        val kok = if (govde > 35f) "Sağda" else if (govde < -35f) "Solda" else "Önde"
        // En uzun süredir kullanılmayan açı yer açar.
        if (yerler.size >= EN_COK_YER) yerSil(yerler.first().id)
        var ad = kok; var n = 2
        while (yerler.any { it.ad == ad }) ad = "$kok ${n++}"
        return Yer((yerler.maxOfOrNull { it.id } ?: 0) + 1, ad, govde).also { yerler.add(it); yerYaz() }
    }

    fun yerSil(id: Int) {
        for (i in liste) for (a in i.alanlar) ayar.sakla(anahtar(i.id, id, a.id), null)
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
        liste.remove(i); yaz()
        return true
    }

    fun alanEkle(ad: String): AlanAdi {
        val a = AlanAdi((secili.alanlar.maxOfOrNull { it.id } ?: 0) + 1, temiz(ad))
        secili.alanlar.add(a); yaz()
        return a
    }

    fun alanSil(id: Int) {
        yerler.forEach { ayar.sakla(anahtar(secili.id, it.id, id), null) }
        secili.alanlar.removeAll { it.id == id }; yaz()
    }

    /** Seçili işin bütün kamera açılarındaki kalıcı haritaları. */
    fun yerlesimler(): List<Yerlesim> = yerler.map { y ->
        Yerlesim(y.id, y.ad, y.govde, secili.alanlar.mapNotNull { a -> metin(secili.id, y.id, a.id)?.let { Alan.oku(a.id, a.ad, it) } })
    }

    /** Öğretilirken bilinen bir alanla aynı yerde çıktı. Ayrı haritası yoktur, yeniden sorulmaz. */
    fun ayniSay(yer: Int, id: Int) { if (yer > 0) ayar.sakla(anahtar(secili.id, yer, id), AYNI) }
    fun ogretilecek(): List<AlanAdi> = secili.alanlar.filter { a -> yerler.none { metin(secili.id, it.id, a.id) == AYNI } }

    fun ogrenildi(isId: Int, alanId: Int, yer: Int = 0) = yerler.any { (yer == 0 || it.id == yer) && metin(isId, it.id, alanId) != null }
    fun sakla(yer: Int, l: List<Alan>) {
        yerler.firstOrNull { it.id == yer }?.let { if (it !== yerler.last()) { yerler.remove(it); yerler.add(it); yerYaz() } }
        for (a in l) if ((a.goz != null || a.bas != null) && secili.alanlar.any { it.id == a.id }) ayar.sakla(anahtar(secili.id, yer, a.id), a.yaz())
    }

    fun haritalariSil() {
        for (y in yerler) for (i in liste) for (a in i.alanlar) ayar.sakla(anahtar(i.id, y.id, a.id), null)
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
    }

    private fun metin(i: Int, y: Int, a: Int) = ayar.oku(anahtar(i, y, a))
    private fun anahtar(i: Int, y: Int, a: Int) = "harita_${i}_${y}_$a"
    private fun temiz(m: String) = m.trim().take(24).ifEmpty { "Adsız" }

    private companion object { const val AD = "isler"; const val SECILI = "seciliIs"; const val YERLER = "yerler"; const val AYNI = "="; const val SON_NO = "sonIsNo"; const val TABAN_SURUM = "tabanSurum"; const val TABAN = "2"; const val EN_COK_YER = 8 }
}

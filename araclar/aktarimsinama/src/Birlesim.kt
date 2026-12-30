package sinama

import com.tarikbulbul.cinar.AgDeposu
import com.tarikbulbul.cinar.AkisDeposu
import com.tarikbulbul.cinar.EgitimAktarim
import com.tarikbulbul.cinar.GeriYukleme
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.BirlesimSonucu
import com.tarikbulbul.cinar.cekirdek.Blok
import com.tarikbulbul.cinar.cekirdek.EgitimBirlesimi
import com.tarikbulbul.cinar.cekirdek.Hafiza
import com.tarikbulbul.cinar.cekirdek.KimlikEsleme
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private fun ekle(k: File, dosya: ByteArray, yerel: JSONObject): Pair<BirlesimSonucu, JSONObject> {
    val g = GeriYukleme(gecici(), k); val s = g.ekle(g.ac(dosya.inputStream()), yerel); var v = JSONObject(); g.tamamla { v = it }
    return s to v
}
private fun satirSayisi(v: JSONObject) = listOf("egitim", "yanitlar", "derin", "dakikalar", "odaklar", "uyarilar", "oturumlar", "oturumDakikalari").sumOf { v.getJSONArray(it).length() } +
    v.getJSONObject("isler").getJSONArray("hafiza").length()

/** a: iki iş, bir açı. b: aynı adlı iş başka numarayla, ayrı bir iş a'nın numarasıyla. */
private fun dokumA(z: Long) = dokum(listOf(isJson(1, "Genel", 1 to "Tablet"), isJson(4, "Resim", 1 to "Tablet")), listOf(yerJson(1, "Önde", 0)), listOf(Triple(1, 1, hafiza(1, 10))), 1)
    .also { it.getJSONArray("dakikalar").put(JSONArray(listOf(z, 50, 30, 2, -1, 1))) }
private fun dokumB(z: Long) = dokum(listOf(isJson(1, "Genel", 2 to "Tablet"), isJson(4, "Matematik", 1 to "Tablet")), listOf(yerJson(2, "Sağda", 60)), listOf(Triple(4, 2, hafiza(1, 30)), Triple(1, 2, hafiza(2, 40))), 2)
    .also { j ->
        j.getJSONArray("dakikalar").put(JSONArray(listOf(z, 60, 40, 3, -1, 4)))
        j.getJSONArray("oturumlar").put("$z ${z + 1} 4 2 0 x")
        j.getJSONArray("oturumDakikalari").put("$z $z 70 30 -1 4 2 0 1 2 3 4 a")
        j.getJSONArray("yanitlar").put(JSONObject().put("z", z).put("y", 1.0).put("a", 1.0).put("f", "1 2").put("i", 4).put("yer", 2))
        j.getJSONArray("egitim").put(JSONObject().put("z", z).put("s", "x").put("i", 1).put("y", 2).put("f", "1 2"))
    }

fun birlesimSinamalari() {
    sina("kendi yedeğini üstüne eklemek hiçbir dosyayı ve satırı değiştirmez") {
        val k = ornekTablet()
        val y = dokumB(5L).also { it.getJSONObject("isler").getJSONArray("yerler").getJSONObject(0).put("id", 1) }
        egitimKur(k, 1, 1, 1_600_000_000_000L, 3)
        val once = icerik(k)
        val (s, v) = ekle(k, dosyaYap(k, y), y)
        icerik(k) == once && satirSayisi(v) == 0 && s.eklenen == 0 && s.atlanan.isEmpty() && !s.ogrenecek
    }

    val zA = 1_700_000_000_000L; val zB = 1_800_000_000_000L
    val a = gecici().also { egitimKur(it, 4, 1, zA, 1); File(it, "ag/model").writeText("a modeli") }
    val b = gecici().also { egitimKur(it, 4, 2, zB, 2); File(it, "ag/model").writeText("b modeli"); File(it, "ag/ogrenci").writeText("b öğrencisi") }
    val yerel = dokumA(zA); val dosya = dosyaYap(b, dokumB(zB))
    val k = gecici().also { a.copyRecursively(it, overwrite = true) }
    val (s, v) = ekle(k, dosya, yerel)
    // Matematik: a'da yok, b'de 4 → a'da 4 Resim'in; yeni numara 5. Sağda açısı 2 olarak eklenir.
    val ag = AgDeposu(File(k, "ag")); val akislar = AkisDeposu(File(k, "ileri"))

    sina("aynı adlı iş eşlenir, yoksa yeni numara; açı eklenir, alan adıyla eşlenir") {
        val i = v.getJSONObject("isler"); val isler = i.getJSONArray("isler")
        val adlar = (0 until isler.length()).associate { isler.getJSONObject(it).getInt("id") to isler.getJSONObject(it).getString("ad") }
        adlar == mapOf(1 to "Genel", 4 to "Resim", 5 to "Matematik") && i.getJSONArray("yerler").length() == 2 && i.getInt("birincil") == 1 && i.getInt("sonIsNo") == 5 &&
            i.getJSONArray("hafiza").let { h -> (0 until h.length()).map { h.getJSONObject(it).getInt("is") to h.getJSONObject(it).getInt("yer") }.toSet() == setOf(5 to 2, 1 to 2) } &&
            // Genel işinde "Tablet" alanı a'da 1, b'de 2.
            i.getJSONArray("hafiza").let { h -> (0 until h.length()).map { h.getJSONObject(it) }.first { it.getInt("is") == 1 }.getString("veri").let { m -> Hafiza.oku(m)!!.bloklar.all { it.alan == 1 } } }
    }
    sina("satırlardaki iş ve açı numaraları çevrilir") {
        v.getJSONArray("dakikalar").getJSONArray(0).getInt(5) == 5 && v.getJSONArray("oturumlar").getString(0) == "$zB ${zB + 1} 5 2 0 x" &&
            v.getJSONArray("oturumDakikalari").getString(0) == "$zB $zB 70 30 -1 5 2 0 1 2 3 4 a" &&
            v.getJSONArray("yanitlar").getJSONObject(0).let { it.getInt("i") == 5 && it.getInt("yer") == 2 } && v.getJSONArray("egitim").getJSONObject(0).getInt("y") == 2
    }
    sina("anılar, arşiv, etiket, karne, kurul birleşir ve uygulamanın deposuyla okunur") {
        val b4 = ag.bellek().anilar
        b4.size == AgDeposu(File(a, "ag")).bellek().anilar.size + AgDeposu(File(b, "ag")).bellek().anilar.size && b4.count { it.isi == 5 && it.yer == 2 } == b4.size / 2 &&
            ag.arsiv(0, zB * 2).size == 10 && ag.arsiv(zB, zB * 2).all { it.isi == 5 && it.yer == 2 } && ag.etiketler().map { it.isi }.sorted() == listOf(4, 5) &&
            ag.karne().notlar.map { it.z } == listOf(zA, zB) && ag.kurul().notlar.map { it.b[com.tarikbulbul.cinar.cekirdek.Kurul.IS] } == listOf(4, 5)
    }
    sina("öğrenci kayıtları yeni adlarıyla ve başlıklarıyla okunur; olaylar birleşir") {
        File(k, "ag/o/k_${zB + 29_000}_5_2").exists() && File(k, "ag/o/y_${zB + 29_000}_5_2").exists() &&
            ag.ogrenciYanitlari().map { it.isi to it.yer }.sortedBy { it.first } == listOf(4 to 1, 5 to 2) &&
            ag.ogrenciOlaylari() == listOf("y $zA ${zA + 500} 4 1 0.9 NaN", "y $zB ${zB + 500} 5 2 0.9 NaN")
    }
    sina("akışlar yeni adlarıyla gelir; modelde eldeki kalır, numarası tutmayan model alınmaz") {
        akislar.egitim(5, 2)!!.n == 300 && akislar.serbest(5, 2)!!.n == 200 && akislar.egitim(4, 1)!!.n == 300 && File(k, "ag/model").readText() == "a modeli" &&
            // Öğrenci modeli yalnız açı numarasına bağlıdır; açı numarası aynı kaldı.
            File(k, "ag/ogrenci").readText() == "b öğrencisi" && s.ogrenecek && v.getJSONObject("tercihler").getString("agHemen") == "1"
    }
    sina("eldeki model yoksa ve numaralar tutmuyorsa model alınmaz, bildirilir") {
        val q = gecici().also { a.copyRecursively(it, overwrite = true) }; File(q, "ag/model").delete()
        val (s3, _) = ekle(q, dosya, yerel)
        !File(q, "ag/model").exists() && "derin ağ modeli" in s3.atlanan
    }
    sina("aynı dosyayı ikinci kez eklemek yinelemez") {
        val once = icerik(k)
        // Birinci eklemeden sonraki döküm: veri yazılmış gibi.
        val sonra = JSONObject(yerel.toString()); val i = v.getJSONObject("isler")
        val hafizalar = JSONArray(sonra.getJSONObject("isler").getJSONArray("hafiza").toString()); i.getJSONArray("hafiza").let { h -> for (n in 0 until h.length()) hafizalar.put(h.get(n)) }
        sonra.put("isler", JSONObject(i.toString()).put("hafiza", hafizalar))
        for (ad in listOf("egitim", "yanitlar", "derin", "dakikalar", "odaklar", "uyarilar", "oturumlar", "oturumDakikalari")) { val l = sonra.getJSONArray(ad); val q = v.getJSONArray(ad); for (n in 0 until q.length()) l.put(q.get(n)) }
        val (s2, v2) = ekle(k, dosya, sonra)
        icerik(k) == once && satirSayisi(v2) == 0 && s2.eklenen == 0
    }
    sina("sekiz açı doluysa fazlası alınmaz ve bildirilir") {
        val dolu = dokum(listOf(isJson(1, "Genel", 1 to "Tablet")), (1..8).map { yerJson(it, "Önde $it", 0) })
        val p = EgitimAktarim.plan(dolu.getJSONObject("isler"), dokumB(1).getJSONObject("isler"), emptyMap())
        p.atlanan == listOf("açı Sağda") && p.esleme.yer(2) == null && p.isler.getJSONArray("yerler").length() == 8
    }
    sina("bilinmeyen dosya türü: numaralar aynıysa alınır, çelişirse eldeki kalır") {
        fun kur(m: String) = gecici().also { File(it, "yeni").mkdirs(); File(it, "yeni/q").writeText(m) }
        val bos = gecici(); val ayni = KimlikEsleme(mapOf(1 to 1), mapOf(1 to 1)); val ayri = KimlikEsleme(mapOf(1 to 2), mapOf(1 to 1))
        val x = EgitimBirlesimi.birlestir(kur("dosya"), bos, ayni); val dolu = kur("eldeki")
        val y = EgitimBirlesimi.birlestir(kur("dosya"), dolu, ayni); val z = EgitimBirlesimi.birlestir(kur("dosya"), gecici(), ayri)
        File(bos, "yeni/q").readText() == "dosya" && x.atlanan.isEmpty() && File(dolu, "yeni/q").readText() == "eldeki" && y.atlanan.size == 1 && z.atlanan.size == 1
    }
    sina("akış birleşimi: ayrık eklenir, örtüşen yinelenmez, kopukluk ve aralıklar korunur") {
        fun dilim(k: Akis, b: Int, s: Int) = Akis().also { r -> val v = FloatArray(Akis.KANAL); for (i in b until s) { for (c in v.indices) v[c] = k[i, c]; r.ekle(v, i == b) } }
        val uzun = akis(11, 1_000); val eldeki = dilim(uzun, 0, 600); val gelen = dilim(uzun, 400, 1_000)
        gelen.araliklar.add(Akis.Aralik(300, 320, true, 2, true)); gelen.araliklar.add(Akis.Aralik(10, 20, false, 0, true))
        val r = EgitimBirlesimi.akisBirlestir(eldeki, gelen)!!
        r.n == 1_000 && r.kopuk[0] && r.kopuk[400] && !r.kopuk[700] && r.araliklar.single().let { it.b == 100 && it.s == 120 && it.dagilma } && r[0, 0] == uzun[600, 0] && r[400, 3] == uzun[0, 3] &&
            EgitimBirlesimi.akisBirlestir(r, gelen) == null && EgitimBirlesimi.akisBirlestir(eldeki, eldeki) == null && EgitimBirlesimi.akisBirlestir(gelen, dilim(uzun, 500, 700)) == null &&
            EgitimBirlesimi.akisBirlestir(Akis.oku(r.yaz())!!, gelen) == null
    }
    sina("kalıcı eğitim: eldeki örnek silinmez, çelişen onay alınmaz, yenisi eklenir") {
        val eldeki = hafiza(1, 10, 20)
        val gelen = Hafiza.oku(hafiza(1, 20, 30))!!.also { h -> h.bloklar.add(Blok(Blok.Tur.CALISMA, 1, null, null, null, null, null, null, false, 1, 1, 1L, 99L, null)) }.yaz()
        val r = Hafiza.oku(EgitimBirlesimi.hafizaBirlestir(eldeki, gelen, emptyMap())!!)!!
        r.bloklar.map { it.son }.sorted() == listOf(10L, 20L, 30L, 99L) && EgitimBirlesimi.hafizaBirlestir(r.yaz(), gelen, emptyMap()) == null &&
            EgitimBirlesimi.hafizaBirlestir(eldeki, eldeki, emptyMap()) == null && EgitimBirlesimi.hafizaBirlestir(null, eldeki, mapOf(1 to 3))!!.let { m -> Hafiza.oku(m)!!.bloklar.all { it.alan == 3 } }
    }
}

package com.tarikbulbul.cinar

import android.util.Base64
import com.tarikbulbul.cinar.cekirdek.Etiket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.json.JSONArray
import org.json.JSONObject

/** yanit tablosunun satırı, belirtileri olmadan. z: yanıtın verildiği an. soru: yanıtlanan anın saati, bütün öteki kayıtların anahtarı; eski satırda 0. tur: [EtiketDefteri] numarası. */
class YanitKaydi(val id: Long, val z: Long, val y: Float, val agirlik: Float, val isi: Int, val yer: Int, val soru: Long, val tur: Int) {
    /** Oturuşun değerlendirmesi yanıt değildir, onun ara puanları etikete karşılık gelmez: null. */
    val etiket: Int? get() = when (y) { 0f -> Etiket.ODAK; 0.5f -> Etiket.KISMEN; 1f -> Etiket.DAGILMA; else -> null }
}

/** Bir yanıtın bütün kayıtlarda nasıl değişeceği. Bitene dek veritabanında durur, yarıda kalırsa açılışta tamamlanır: her adımı yinelenebilir, yalnız etiketi [eski] olana dokunur. */
class Duzeltme(val z: Long, val eski: Int, /** YOK: silinir. */ val yeni: Int, val isi: Int, val yer: Int, /** Yanıtın verildiği an, bilinmiyorsa 0. */ val an: Long, /** Yanıtın [com.tarikbulbul.cinar.cekirdek.Bellek]'teki parçaları: hareket kaydındaki yeri bunlarla bulunur. */ val izler: List<ShortArray>) {
    val sil: Boolean get() = yeni == Etiket.YOK
    fun yaz(): String = JSONObject().put("z", z).put("eski", eski).put("yeni", yeni).put("isi", isi).put("yer", yer).put("an", an).put("izler", JSONArray().also { a -> for (v in izler) a.put(Base64.encodeToString(ByteBuffer.allocate(v.size * 2).order(ByteOrder.LITTLE_ENDIAN).also { b -> v.forEach(b::putShort) }.array(), Base64.NO_WRAP)) }).toString()
    companion object {
        fun oku(m: String): Duzeltme? = runCatching { val j = JSONObject(m); val a = j.getJSONArray("izler")
            Duzeltme(j.getLong("z"), j.getInt("eski"), j.getInt("yeni"), j.getInt("isi"), j.getInt("yer"), j.getLong("an"), List(a.length()) { i -> val b = ByteBuffer.wrap(Base64.decode(a.getString(i), Base64.NO_WRAP)).order(ByteOrder.LITTLE_ENDIAN); ShortArray(b.capacity() / 2) { b.getShort() } }) }.getOrNull()
    }
}

/**
 * Geçmişte etiketlenen aralık: tek olaydır. no: bütün kayıtlardaki numarası, aralığın içinden bir an. an: derin ağın belleğinde etiketlenen an sayısı.
 * hece: aralıktaki hece sayısı, Seyir'e girmediyse 0. o0, o1: öğrenciye giren bölümün ilk ve son saati, girmediyse 0.
 */
class EtiketAraligi(val no: Long, val bas: Long, val son: Long, val etiket: Int, val isi: Int, val yer: Int, val an: Int, val hece: Int, val o0: Long, val o1: Long) {
    val kimlik: String get() = "a.$no.$etiket"
    fun etiketle(e: Int) = EtiketAraligi(no, bas, son, e, isi, yer, an, hece, o0, o1)
}

/** Aralığın kayıtlara işlenmesi, [Duzeltme] gibi. eski YOK: yeni aralık, yeni YOK: geri alınır. anlar: Bellek'in etiketlenecek anları. seyir: eklenecek etiket, SeyirEtiketi biçiminde, yoksa boş. */
class AralikIsi(val a: EtiketAraligi, val eski: Int, val yeni: Int, val anlar: List<Long> = emptyList(), val seyir: String = "") {
    fun yaz(): String = JSONObject().put("aralik", true).put("z", a.no).put("bas", a.bas).put("son", a.son).put("isi", a.isi).put("yer", a.yer).put("an", a.an).put("hece", a.hece).put("o0", a.o0).put("o1", a.o1).put("eski", eski).put("yeni", yeni).put("anlar", JSONArray(anlar)).put("seyir", seyir).toString()
    companion object {
        fun oku(m: String): AralikIsi? = runCatching { val j = JSONObject(m); require(j.getBoolean("aralik")); val l = j.getJSONArray("anlar"); val yeni = j.getInt("yeni")
            AralikIsi(EtiketAraligi(j.getLong("z"), j.getLong("bas"), j.getLong("son"), yeni, j.getInt("isi"), j.getInt("yer"), j.getInt("an"), j.getInt("hece"), j.getLong("o0"), j.getLong("o1")), j.getInt("eski"), yeni, List(l.length()) { l.getLong(it) }, j.getString("seyir")) }.getOrNull()
    }
}

/**
 * Yanıtların listesi, kayıtlardan çıkarılır: ayrı bir defter tutulmaz, iki yerde iki ayrı yanıt görünmesin.
 *
 * Karne, Kurul, Bellek ve Seyir yanıtı sorunun anıyla, yanit tablosu verildiği anla yazar. Yeni satırda ikisi de durur. Eski satır, arkasından en çok
 * [PAY] içinde gelen tek ve aynı yanıtsa eşleşir; kesin olmayan hiçbir şey eşlenmez, o satır düzeltilemez diye listelenir.
 */
internal object EtiketDefteri {
    const val BILINMIYOR = 0; const val SORU = 1; const val UYARI = 2; const val KENDI = 3; const val SONRADAN = 4
    /** Soru en çok doksan saniye ekranda kalır. */
    const val PAY = 95_000L
    /** Yanıtın kendi süresi, süresi söylenmişse o daha uzundur, ve yanıttan sonra aralığa girmeyen süre: o anın yanıtı üstündür, ölçüleri de karışmasın. */
    private const val ONCE = 61_000L; private const val SONRA = 90_000L

    /** [bas, son] aralığının yanıtlara ait olmayan bölümleri. yanitlar: anı ve söylenen süresi. */
    fun bosluklar(bas: Long, son: Long, yanitlar: List<Pair<Long, Long>>): List<LongRange> { val l = ArrayList<LongRange>(); var b = bas
        for ((z0, z1) in yanitlar.map { (z, sure) -> z - maxOf(ONCE, sure) to z + SONRA }.sortedBy { it.first }) { if (z1 <= b || z0 >= son) continue; if (z0 > b) l.add(b..z0); b = maxOf(b, z1) }
        if (b < son) l.add(b..son); return l }

    /** Bir kayıttaki yanıt. isi, yer: -1 o kayıt bilmiyor. an: Bellek'te davranışı da duruyor. */
    class Iz(val z: Long, val etiket: Int, val rastgele: Boolean, val isi: Int = -1, val yer: Int = -1, val an: Boolean = false)

    /** kayit: yanit tablosundaki satırı, yoksa null. neden: null değilse düzeltilemez. */
    class Satir(val z: Long, val etiket: Int, val tur: Int, val rastgele: Boolean, val isi: Int, val yer: Int, val kayit: YanitKaydi?, val neden: String?) {
        val kimlik: String get() = "y.$z.$etiket.${kayit?.id ?: 0}"
    }

    /** uyarilar: yanıtlanmış uyarıların anları. hareketVar: bu işin bu açısında, 0 ise açılarının birinde, yanıtların hareket kaydı var. Dönüş: yeniden eskiye. */
    fun satirlar(kayitlar: List<YanitKaydi>, izler: List<Iz>, uyarilar: Set<Long>, hareketVar: (Int, Int) -> Boolean): List<Satir> {
        val l = ArrayList<Satir>(); val g = izler.groupBy { it.z }; val yanitlar = kayitlar.filter { it.etiket != null }
        val bagli = yanitlar.filter { it.soru > 0 }.groupBy { it.soru }; val eski = yanitlar.filter { it.soru <= 0 }
        fun isi(q: List<Iz>) = q.firstOrNull { it.an }?.isi ?: q.firstOrNull { it.isi >= 0 }?.isi ?: -1
        fun yeri(q: List<Iz>) = q.firstOrNull { it.an }?.yer ?: q.firstOrNull { it.yer >= 0 }?.yer ?: -1
        // Her eski satırın gelmiş olabileceği anlar. Kendiliğinden söylenen yanıtta ikisi aynı andır, o kesindir.
        val anahtarlar = java.util.TreeSet(g.keys - bagli.keys)
        val adaylar = eski.associateWith { r -> if (r.z in anahtarlar) listOf(r.z) else anahtarlar.subSet(r.z - PAY, true, r.z, true).toList() }
        val gelen = HashMap<Long, ArrayList<YanitKaydi>>(); for ((r, q) in adaylar) for (z in q) gelen.getOrPut(z) { ArrayList() }.add(r)
        val eskiler = java.util.TreeSet(eski.map { it.z })
        for (z in g.keys + bagli.keys) { val q = g[z].orEmpty(); val r = bagli[z] ?: gelen[z].orEmpty(); val k = r.singleOrNull(); val e = q.firstOrNull()?.etiket ?: k?.etiket ?: r[0].etiket!!
            val isi = isi(q).let { if (it >= 0) it else k?.isi ?: 0 }; val yer = yeri(q).let { if (it >= 0) it else k?.yer ?: 0 }
            val neden = if (q.any { it.etiket != e } || r.any { it.etiket != e || isi(q) >= 0 && it.isi != isi }) "Kayıtları birbirini tutmuyor" else if (r.size > 1 || r.isEmpty() && eskiler.subSet(z - PAY, true, z + PAY, true).isNotEmpty() || k != null && k.soru <= 0 && adaylar.getValue(k).size > 1) "Hangi soruya verildiği kesin değil"
                else if (e != Etiket.KISMEN && q.none { it.an } && hareketVar(isi, yer)) "Hareket kaydındaki yeri bilinmiyor" else null
            l.add(Satir(z, e, k?.tur?.takeIf { it != BILINMIYOR } ?: if (z in uyarilar) UYARI else BILINMIYOR, q.any { it.rastgele }, isi, yer, k, neden)) }
        for ((r, q) in adaylar) if (q.isEmpty()) l.add(Satir(r.z, r.etiket!!, BILINMIYOR, false, r.isi, r.yer, r, "Eski kayıt, sorulduğu an bilinmiyor"))
        return l.sortedWith(compareByDescending<Satir> { it.z }.thenByDescending { it.kayit?.id ?: 0L })
    }
}

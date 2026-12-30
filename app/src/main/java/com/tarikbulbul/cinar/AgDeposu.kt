package com.tarikbulbul.cinar

import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Karne
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Arsiv
import com.tarikbulbul.cinar.cekirdek.EtiketModeli
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.UcHavuzu
import com.tarikbulbul.cinar.cekirdek.HeceKaydi
import com.tarikbulbul.cinar.cekirdek.Saglama
import com.tarikbulbul.cinar.cekirdek.SeyirEtiketi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONObject

/** Derin öğrenmenin dosyaları: hafta hafta bellek, kullanımdaki ağ, karne. Görüntü içermez, tabletten çıkmaz. */
class AgDeposu(private val kok: File) {
    /** Hece arşivi: gün gün dosyalar. Yedeğe girmez, yedek yüklenirken silinmez. */
    private val arsivKok = File(kok, "h")
    /** Öğrencinin saniyelik kayıtları: k_ serbest eğitim, g_ olağan ölçüm, y_ yanıtlanan an; adın gerisi bitiş saati, iş ve açı. Yedeğe girmez. */
    private val ogrenciKok = File(kok, "o")
    init { kok.mkdirs(); arsivKok.mkdirs(); ogrenciKok.mkdirs() }

    /** Yazarken kapanırsa eski dosya bozulmadan kalır. */
    private fun yaz(ad: String, m: ByteArray?, k: File = kok) {
        val f = File(k, ad)
        try { if (m == null) { f.delete(); return }; val g = File(k, "$ad.yeni"); g.writeBytes(Saglama.koy(m)); if (!g.renameTo(f)) { f.delete(); g.renameTo(f) } } catch (e: Exception) { Log.e("Cinar", "derin öğrenme yazılamadı", e) }
    }
    private fun oku(ad: String, k: File = kok): ByteArray? = try { File(k, ad).takeIf { it.exists() }?.readBytes()?.let(Saglama::al) } catch (e: Exception) { null }

    @Synchronized fun bellek(): Bellek = Bellek().also { b -> kok.listFiles()?.filter { it.name.startsWith("b_") && !it.name.endsWith(".yeni") }?.sortedBy { it.name }?.forEach { f -> (esle(f) ?: oku(f.name)?.let(ByteBuffer::wrap))?.let { if (!b.oku(it)) Log.e("Cinar", "bellek okunamadı: ${f.name}") } } }
    /** Dosyanın eşlenmiş hâli. Anlar dosyada durur, belleğe açılmaz. Dosya hiçbir zaman yerinde değiştirilmez, yenisi adı değiştirilerek konur: eski eşleme sağlam kalır. */
    private fun esle(f: File): ByteBuffer? = try { RandomAccessFile(f, "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()) }.let { m: ByteBuffer -> Saglama.al(m) } } catch (e: Exception) { null }
    /** haftalar: hafta numarası ve içeriği. Boş kalan haftanın dosyası silinir. */
    @Synchronized fun bellekYaz(haftalar: Map<Int, ByteArray?>) { for ((h, m) in haftalar) yaz("b_$h", m) }

    @Synchronized fun model(): AgModeli? = oku(MODEL)?.let(AgModeli::oku)
    /** Dosya var ama bu sürüm açamıyor: bellekten yeniden eğitilmeli. */
    @Synchronized fun modelEski(): Boolean = File(kok, MODEL).exists() && model() == null
    @Synchronized fun modelYaz(m: AgModeli?) = yaz(MODEL, m?.yaz())
    @Synchronized fun karne(): Karne = Karne().also { k -> oku(KARNE)?.let { k.oku(String(it)) } }
    @Synchronized fun karneYaz(m: String) = yaz(KARNE, m.toByteArray())
    /** Kurul: her soruda üyelerin yargısı ve yanıt. */
    @Synchronized fun kurul(): Kurul = Kurul().also { k -> oku(KURUL)?.let { k.oku(String(it)) } }
    @Synchronized fun kurulYaz(m: String) = yaz(KURUL, m.toByteArray())
    // ---- Etiketçiler: güvenleri, eski anların oyları, gruba oturmayan anlar ----
    @Synchronized fun etiketci(): EtiketModeli = oku(ETIKETCI)?.let(EtiketModeli::oku) ?: EtiketModeli()
    @Synchronized fun etiketciYaz(m: EtiketModeli) = yaz(ETIKETCI, m.yaz())
    @Synchronized fun oylar(): OyArsivi = oku(OYLAR)?.let(OyArsivi::oku) ?: OyArsivi()
    @Synchronized fun oylarYaz(a: OyArsivi) = yaz(OYLAR, a.yaz())
    @Synchronized fun uclar(): UcHavuzu = oku(UCLAR)?.let(UcHavuzu::oku) ?: UcHavuzu()
    @Synchronized fun uclarYaz(h: UcHavuzu) = yaz(UCLAR, h.yaz())

    // ---- Öğrenci ----
    @Synchronized fun ogrenci(): OgrenciModeli? = oku(OGRENCI)?.let(OgrenciModeli::oku)
    @Synchronized fun ogrenciYaz(m: OgrenciModeli?) = yaz(OGRENCI, m?.yaz())
    @Synchronized fun ogrenciAra(): ByteArray? = oku(OGRENCI_ARA)
    @Synchronized fun ogrenciAraYaz(m: ByteArray?) = yaz(OGRENCI_ARA, m)
    @Synchronized fun ogrenciOlaylari(): List<String> = oku(OLAYLAR, ogrenciKok)?.let { String(it).split('\n') } ?: emptyList()
    @Synchronized fun ogrenciOlayYaz(l: List<String>) = yaz(OLAYLAR, l.joinToString("\n").toByteArray(), ogrenciKok)
    private fun kayitlar(tur: Char): List<List<String>> = ogrenciKok.listFiles()?.map { it.name.split('_') }?.filter { it.size == 4 && it[0] == "$tur" && !it[3].endsWith(".yeni") }?.sortedByDescending { it[1].toLongOrNull() ?: 0L }.orEmpty()
    @Synchronized fun ogrenciKayitYaz(tur: Char, k: OgrenciKaydi) {
        yaz("${tur}_${k.zaman(k.n - 1)}_${k.isi}_${k.yer}", k.yaz(), ogrenciKok)
        kayitlar(tur).drop(when (tur) { 'k' -> OTURUM_SINIR; 'g' -> GUNLUK_SINIR; else -> YANIT_SINIR }).forEach { File(ogrenciKok, it.joinToString("_")).delete() } }
    /** Yeniden eskiye serbest eğitim ve olağan ölçüm kayıtları, toplamı yaklaşık enCok satır. Olağan ölçüm yarısını geçmez. */
    fun ogrenciOturumlari(enCok: Int): List<OgrenciKaydi> { val g = surekli('g', enCok / 2); return surekli('k', enCok - g.sumOf { it.n }) + g }
    private fun surekli(tur: Char, enCok: Int): List<OgrenciKaydi> { val l = ArrayList<OgrenciKaydi>(); var t = 0
        for (p in synchronized(this) { kayitlar(tur) }) { val k = synchronized(this) { oku(p.joinToString("_"), ogrenciKok) }?.let(OgrenciKaydi::oku) ?: continue; if (k.n == 0) continue; t += k.n; if (l.isNotEmpty() && t > enCok) break; l.add(k) }
        return l }
    fun ogrenciYanitlari(): List<OgrenciKaydi> = synchronized(this) { kayitlar('y') }.mapNotNull { p -> synchronized(this) { oku(p.joinToString("_"), ogrenciKok) }?.let(OgrenciKaydi::oku)?.takeIf { it.n > 0 } }
    /** turler: k serbest eğitim, g olağan ölçüm, y yanıt. */
    @Synchronized fun ogrenciKayitSil(isi: Int?, yer: Int?, turler: String) { for (tur in turler) for (p in kayitlar(tur)) if ((isi == null || p[2] == "$isi") && (yer == null || p[3] == "$yer")) File(ogrenciKok, p.joinToString("_")).delete() }

    /** Yarıda kalan haftalık eğitim. Yedeğe girmez. */
    @Synchronized fun ara(): ByteArray? = oku(ARA)
    @Synchronized fun araYaz(m: ByteArray?) = yaz(ARA, m)
    // ---- Seyir: dizi modeli, yanıt etiketleri, ortamlar, hece arşivi ----

    @Synchronized fun seyir(): SeyirModeli? = oku(SEYIR)?.let(SeyirModeli::oku)
    @Synchronized fun seyirYaz(m: SeyirModeli?) = yaz(SEYIR, m?.yaz())
    @Synchronized fun etiketler(): List<SeyirEtiketi> = oku(ETIKET)?.let { SeyirEtiketi.oku(String(it)) } ?: emptyList()
    @Synchronized fun etiketYaz(l: List<SeyirEtiketi>) = yaz(ETIKET, SeyirEtiketi.yaz(l).toByteArray())
    @Synchronized fun ortamlar(): ByteArray? = oku(ORTAM)
    @Synchronized fun ortamYaz(m: ByteArray) = yaz(ORTAM, m)

    /** Heceler günlerine eklenir. Çok eski günler silinir. */
    @Synchronized fun arsivEkle(l: List<HeceKaydi>) {
        for ((g, q) in l.groupBy { Arsiv.gunu(it.z) }) { val eski = oku(g.toString(), arsivKok)?.let(Arsiv::oku).orEmpty(); yaz(g.toString(), Arsiv.yaz(eski + q), arsivKok) }
        val son = l.maxOfOrNull { Arsiv.gunu(it.z) } ?: return
        arsivKok.listFiles()?.forEach { f -> f.name.toLongOrNull()?.let { if (it < son - ARSIV_GUN) f.delete() } }
    }
    /** bas ile son arasındaki günlerin heceleri, zamana göre. */
    @Synchronized fun arsiv(bas: Long, son: Long): List<HeceKaydi> = (Arsiv.gunu(bas)..Arsiv.gunu(son)).flatMap { g -> oku(g.toString(), arsivKok)?.let(Arsiv::oku).orEmpty() }.filter { it.z in bas..son }.sortedBy { it.z }
    @Synchronized fun arsivGunleri(): List<Long> = arsivKok.listFiles()?.mapNotNull { it.name.toLongOrNull() }?.sorted().orEmpty()
    @Synchronized fun arsivBoyu(): Long = arsivKok.listFiles()?.sumOf { it.length() } ?: 0L

    @Synchronized fun sil(arsivDe: Boolean = true) { kok.listFiles()?.forEach { if (it.isFile) it.delete() }; if (arsivDe) for (k in listOf(arsivKok, ogrenciKok)) k.listFiles()?.forEach { it.delete() } }

    @Synchronized fun yedek(): JSONObject = JSONObject().also { j -> kok.listFiles()?.filter { it.isFile && !it.name.endsWith(".yeni") && it.name != ARA && it.name != OGRENCI_ARA }?.sortedBy { it.name }?.forEach { f -> oku(f.name)?.let { if (it.isNotEmpty() && f.name == OYLAR) OyArsivi.oku(it)?.yaz(izli = false) ?: it else it }?.let { m ->
        j.put(f.name, Base64.encodeToString(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(m) } }.toByteArray(), Base64.NO_WRAP)) } } }

    /** Yedekte derin öğrenme yoksa eldeki kalır. */
    @Synchronized fun yukle(j: JSONObject?) {
        if (j == null || j.length() == 0) return
        sil(false)
        for (ad in j.keys()) if (ad == MODEL || ad == KARNE || ad == KURUL || ad == SEYIR || ad == ETIKET || ad == ORTAM || ad == ETIKETCI || ad == OYLAR || ad == UCLAR || ad == OGRENCI || Regex("b_\\d+").matches(ad)) runCatching { GZIPInputStream(ByteArrayInputStream(Base64.decode(j.getString(ad), Base64.NO_WRAP))).use { it.readBytes() } }.getOrNull()?.let { yaz(ad, it) }
    }

    private companion object { const val MODEL = "model"; const val KARNE = "karne"; const val ARA = "ara"; const val SEYIR = "seyir"; const val ETIKET = "etiket"; const val ORTAM = "ortam"; const val KURUL = "kurul"; const val ETIKETCI = "etiketci"; const val OYLAR = "oylar"; const val UCLAR = "uclar"; const val OGRENCI = "ogrenci"; const val OGRENCI_ARA = "ogrenciara"; const val OLAYLAR = "olaylar"
        const val OTURUM_SINIR = 16; /** En çok birer saat, yaklaşık birer MB. */ const val GUNLUK_SINIR = 24; const val YANIT_SINIR = 600; const val ARSIV_GUN = 365 }
}

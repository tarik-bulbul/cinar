package com.tarikbulbul.cinar

import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Karne
import com.tarikbulbul.cinar.cekirdek.Saglama
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONObject

/** Derin öğrenmenin dosyaları: hafta hafta bellek, kullanımdaki ağ, karne. Görüntü içermez, tabletten çıkmaz. */
class AgDeposu(private val kok: File) {
    init { kok.mkdirs() }

    /** Yazarken kapanırsa eski dosya bozulmadan kalır. */
    private fun yaz(ad: String, m: ByteArray?) {
        val f = File(kok, ad)
        try { if (m == null) { f.delete(); return }; val g = File(kok, "$ad.yeni"); g.writeBytes(Saglama.koy(m)); if (!g.renameTo(f)) { f.delete(); g.renameTo(f) } } catch (e: Exception) { Log.e("Cinar", "derin öğrenme yazılamadı", e) }
    }
    private fun oku(ad: String): ByteArray? = try { File(kok, ad).takeIf { it.exists() }?.readBytes()?.let(Saglama::al) } catch (e: Exception) { null }

    @Synchronized fun bellek(): Bellek = Bellek().also { b -> kok.listFiles()?.filter { it.name.startsWith("b_") && !it.name.endsWith(".yeni") }?.sortedBy { it.name }?.forEach { f -> oku(f.name)?.let { if (!b.oku(it)) Log.e("Cinar", "bellek okunamadı: ${f.name}") } } }
    /** haftalar: hafta numarası ve içeriği. Boş kalan haftanın dosyası silinir. */
    @Synchronized fun bellekYaz(haftalar: Map<Int, ByteArray?>) { for ((h, m) in haftalar) yaz("b_$h", m) }

    @Synchronized fun model(): AgModeli? = oku(MODEL)?.let(AgModeli::oku)
    /** Dosya var ama bu sürüm açamıyor: bellekten yeniden eğitilmeli. */
    @Synchronized fun modelEski(): Boolean = File(kok, MODEL).exists() && model() == null
    @Synchronized fun modelYaz(m: AgModeli?) = yaz(MODEL, m?.yaz())
    @Synchronized fun karne(): Karne = Karne().also { k -> oku(KARNE)?.let { k.oku(String(it)) } }
    @Synchronized fun karneYaz(m: String) = yaz(KARNE, m.toByteArray())
    /** Yarıda kalan haftalık eğitim. Yedeğe girmez. */
    @Synchronized fun ara(): ByteArray? = oku(ARA)
    @Synchronized fun araYaz(m: ByteArray?) = yaz(ARA, m)
    @Synchronized fun sil() { kok.listFiles()?.forEach { it.delete() } }

    @Synchronized fun yedek(): JSONObject = JSONObject().also { j -> kok.listFiles()?.filter { !it.name.endsWith(".yeni") && it.name != ARA }?.sortedBy { it.name }?.forEach { f -> oku(f.name)?.let { m ->
        j.put(f.name, Base64.encodeToString(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(m) } }.toByteArray(), Base64.NO_WRAP)) } } }

    /** Yedekte derin öğrenme yoksa eldeki kalır. */
    @Synchronized fun yukle(j: JSONObject?) {
        if (j == null || j.length() == 0) return
        sil()
        for (ad in j.keys()) if (ad == MODEL || ad == KARNE || Regex("b_\\d+").matches(ad)) runCatching { GZIPInputStream(ByteArrayInputStream(Base64.decode(j.getString(ad), Base64.NO_WRAP))).use { it.readBytes() } }.getOrNull()?.let { yaz(ad, it) }
    }

    private companion object { const val MODEL = "model"; const val KARNE = "karne"; const val ARA = "ara" }
}

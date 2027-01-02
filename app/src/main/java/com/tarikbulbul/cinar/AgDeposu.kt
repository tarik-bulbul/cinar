package com.tarikbulbul.cinar

import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.AgDuyu
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Bellek
import com.tarikbulbul.cinar.cekirdek.Karne
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Arsiv
import com.tarikbulbul.cinar.cekirdek.EtiketModeli
import com.tarikbulbul.cinar.cekirdek.GecisAlistirma
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.OnAlistirma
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
import java.util.TreeMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONObject

/** Derin öğrenmenin dosyaları: hafta hafta bellek, kullanımdaki ağ, karne. Görüntü içermez, tabletten çıkmaz. */
class AgDeposu(private val kok: File) {
    /** Hece arşivi: gün gün dosyalar. Yedeğe girmez, yedek yüklenirken silinmez. */
    private val arsivKok = File(kok, "h")
    /** Öğrencinin saniyelik kayıtları: k_ serbest eğitim, g_ olağan ölçüm, y_ yanıtlanan an, i_ ileri eğitim; adın gerisi bitiş saati, iş ve açı. Yedeğe girmez. */
    private val ogrenciKok = File(kok, "o")
    init { kok.mkdirs(); arsivKok.mkdirs(); ogrenciKok.mkdirs() }

    /** Yazılamayan dosya sayısı, süreç açıldığından beri: bir işin bütün yazmaları tuttu mu, bundan anlaşılır. */
    @Volatile var hata = 0; private set
    /** Yazarken kapanırsa eski dosya bozulmadan kalır. */
    private fun yaz(ad: String, m: ByteArray?, k: File = kok) {
        val f = File(k, ad)
        try { if (m == null) { f.delete(); return }; val g = File(k, "$ad.yeni"); g.writeBytes(Saglama.koy(m)); if (!g.renameTo(f)) { f.delete(); g.renameTo(f) } } catch (e: Exception) { hata++; Log.e("Cinar", "derin öğrenme yazılamadı", e) }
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
    /** Saklanan serbest (k) ya da ileri (i) eğitimlerin günleri, iş ve açı başına. Gece yarısını aşan oturumun önceki günü de sayılır. */
    @Synchronized fun ogrenciGunleri(tur: Char): Map<Pair<Int, Int>, Set<Long>> { val s = HashMap<Pair<Int, Int>, HashSet<Long>>()
        for (p in kayitlar(tur)) { val z = p[1].toLongOrNull() ?: continue; val y = (p[2].toIntOrNull() ?: continue) to (p[3].toIntOrNull() ?: continue); s.getOrPut(y) { HashSet() }.let { it.add(z / 86_400_000L); it.add((z - 2 * 3_600_000L) / 86_400_000L) } }
        return s }
    @Synchronized fun ogrenciKayitYaz(tur: Char, k: OgrenciKaydi) {
        val ad = "${tur}_${k.zaman(k.n - 1)}_${k.isi}_${k.yer}"; val f = File(ogrenciKok, ad); val once = f.length(); yaz(ad, k.yaz(), ogrenciKok)
        if (ogrenciBoyu < 0) ogrenciBoyu = ogrenciKok.listFiles()?.sumOf { it.length() } ?: 0L else ogrenciBoyu += f.length() - once
        val sinir = ogrenciSiniri(ogrenciKok.usableSpace, ogrenciBoyu); if (ogrenciBoyu > sinir) ogrenciYerAc(sinir) }
    /** Öğrenci kayıtlarının tuttuğu yer, daha sayılmadıysa -1. */
    private var ogrenciBoyu = -1L
    /** En az tutulan sayılara inene dek, önce olağan ölçümün, sonra serbest eğitimin, ileri eğitimin ve yanıtların en eskisi silinir. */
    private fun ogrenciYerAc(sinir: Long) { var boy = ogrenciKok.listFiles()?.sumOf { it.length() } ?: 0L
        for ((tur, n) in EN_AZ_KAYIT) for (q in kayitlar(tur).drop(n).asReversed()) { if (boy <= sinir / 20 * 19) { ogrenciBoyu = boy; return }; val f = File(ogrenciKok, q.joinToString("_")); val b = f.length(); if (f.delete()) boy -= b }
        ogrenciBoyu = boy }

    /** Eğitimin kullanacağı sürekli kayıtlar, toplamı yaklaşık enCok satır: olağan ölçüm yarısını, ileri eğitim çeyreğini geçmez, kalanı serbest eğitimindir. Yeniden eskiye. */
    fun ogrenciOturumlari(enCok: Int, /** İleri eğitimi duran iş ve açılar. */ ileriVar: (Int, Int) -> Boolean = { _, _ -> true }): List<OgrenciKaydi> { val i = surekli('i', enCok / 4) { ileriVar(it[2].toIntOrNull() ?: 0, it[3].toIntOrNull() ?: 0) }; val g = surekli('g', enCok / 2); return surekli('k', enCok - (g + i).sumOf { it.n }) + g + i }
    /** Yer yetmiyorsa yarısı en yeniler, yarısı bütün geçmişe eşit yayılanlar. */
    private fun surekli(tur: Char, enCok: Int, uygun: (List<String>) -> Boolean = { true }): List<OgrenciKaydi> { val l = synchronized(this) { kayitlar(tur) }.filter(uygun); val c = TreeMap<Int, OgrenciKaydi>(); var t = 0
        fun al(i: Int, sinir: Int): Boolean { if (i in c) return true; val k = synchronized(this) { oku(l[i].joinToString("_"), ogrenciKok) }?.let(OgrenciKaydi::oku) ?: return true; if (k.n == 0) return true; if (c.isNotEmpty() && t + k.n > sinir) return false; t += k.n; c[i] = k; return true }
        // Satır başına en az bu kadar bayt: hepsi sığıyorsa seçime gerek yok.
        val hepsi = synchronized(this) { l.sumOf { File(ogrenciKok, it.joinToString("_")).length() } } / OgrenciKaydi.EN_AZ_SATIR <= enCok; var i = 0
        while (i < l.size && al(i, if (hepsi) enCok else enCok / 2)) i++
        if (!hepsi && i < l.size) { val n = l.size - i; val ort = (t / c.size.coerceAtLeast(1)).coerceAtLeast(1); val k = ((enCok - t) / ort).coerceIn(1, n); for (j in 0 until k) if (!al(i + (j * n.toLong() / k).toInt(), enCok)) break }
        return c.values.toList() }
    /** [bas, son] aralığına değen sürekli ölçüm kayıtları. Kayıt en çok bir saatlik satır taşır, araları olabilir. Bilerek dağılma ölçüm değildir: bütünü tek gösteri olan kayıt alınmaz. */
    fun ogrenciKayitlari(bas: Long, son: Long, isi: Int, yer: Int): List<OgrenciKaydi> { val gosteri = ogrenciOlaylari().filter { it.startsWith("n ") }.map { it.split(' ') }.filter { it.size > 4 && it[3] == "$isi" && it[4] == "$yer" }.map { it[1] to it[2] }.toSet()
        return "gk".flatMap { tur -> synchronized(this) { kayitlar(tur) } }.filter { it[2] == "$isi" && it[3] == "$yer" && it[1].toLongOrNull()?.let { z -> z in bas..son + 2 * 3_600_000L } == true }
        .mapNotNull { p -> synchronized(this) { oku(p.joinToString("_"), ogrenciKok) }?.let(OgrenciKaydi::oku)?.takeIf { it.n > 0 && it.zaman(0) < son && (p[0] != "k" || "${it.zaman(0)}" to p[1] !in gosteri) } } }
    /** Verilen anların kayıtları: bitiş saati, iş, açı. */
    fun ogrenciYanitlari(l: List<Triple<Long, Int, Int>>): List<OgrenciKaydi> = l.distinct().mapNotNull { (z, i, y) -> synchronized(this) { oku("y_${z}_${i}_$y", ogrenciKok) }?.let(OgrenciKaydi::oku)?.takeIf { it.n > 0 } }
    /** Derin ağın anlarının zengin ölçüleri. Yanıtınki yanıt kaydında, etiketsiz anınki olağan ölçümün kaydındadır. Dosyalar tek tek açılır, bellekte yalnız istenen pencereler kalır. */
    fun agDuyulari(yanitlar: List<AgDuyu.Istek>, etiketsiz: List<AgDuyu.Istek>, son: Long): Map<AgDuyu.Istek, AgDuyu> { val s = HashMap<AgDuyu.Istek, AgDuyu>()
        /** Her pencere, onu taşıyabilecek ilk kayda bağlanır: kayıt pencereyle aynı anda ya da sonra, en çok [pay] sonra biter. */
        fun tara(tur: Char, l: List<AgDuyu.Istek>, once: Long, pay: Long, enCok: Int) { if (l.isEmpty()) return
            val d = HashMap<Pair<Int, Int>, TreeMap<Long, String>>(); for (p in synchronized(this) { kayitlar(tur) }) { val z = p[1].toLongOrNull()?.takeIf { it <= son } ?: continue; d.getOrPut((p[2].toIntOrNull() ?: continue) to (p[3].toIntOrNull() ?: continue)) { TreeMap() }[z] = p.joinToString("_") }
            val g = l.groupBy { i -> d[i.isi to i.yer]?.ceilingEntry(i.son - once)?.takeIf { it.key <= i.son + pay }?.value }
            for (ad in Bellek.seyrek(g.keys.filterNotNull().sorted(), enCok)) { val k = synchronized(this) { oku(ad, ogrenciKok) }?.let(OgrenciKaydi::oku) ?: continue; for (i in g[ad]!!) AgDuyu.al(k, i.son)?.let { s[i] = it } } }
        // Yanıtın parçaları bir dakikanın içindedir. Olağan ölçümün kaydı en çok bir saattir, araları olabilir.
        tara('y', yanitlar, 3_000L, 60_000L, Int.MAX_VALUE); tara('g', etiketsiz, 3_000L, 2 * 3_600_000L, EN_COK_OLAGAN)
        return s }
    /** İleri ve serbest eğitimin saniyelik kayıtları, tek tek açılır. Bilerek dağılma da içindedir. */
    fun egitimKayitlari(isi: Int, yer: Int, son: Long): Sequence<OgrenciKaydi> = "ik".flatMap { tur -> Bellek.seyrek(synchronized(this) { kayitlar(tur) }.filter { it[2] == "$isi" && it[3] == "$yer" && (it[1].toLongOrNull() ?: Long.MAX_VALUE) <= son }, EN_COK_OLAGAN) }
        .asSequence().mapNotNull { p -> synchronized(this) { oku(p.joinToString("_"), ogrenciKok) }?.let(OgrenciKaydi::oku)?.takeIf { it.n >= AgDuyu.T } }
    // ---- İleri eğitimin geniş kaydı ----
    /** Süren ya da yarım kalan ileri eğitimin kaydı, OgrenciIleri biçiminde. */
    @Synchronized fun ogrenciYarim(): ByteArray? = oku(OGRENCI_YARIM, ogrenciKok)
    @Synchronized fun ogrenciYarimYaz(m: ByteArray?) = yaz(OGRENCI_YARIM, m, ogrenciKok)
    @Synchronized fun ogrenciKayitSil(ad: String) { File(ogrenciKok, ad).delete(); ogrenciBoyu = -1 }
    /** turler: k serbest eğitim, g olağan ölçüm, y yanıt, i ileri eğitim. */
    @Synchronized fun ogrenciKayitSil(isi: Int?, yer: Int?, turler: String) { for (tur in turler) for (p in kayitlar(tur)) if ((isi == null || p[2] == "$isi") && (yer == null || p[3] == "$yer")) File(ogrenciKok, p.joinToString("_")).delete(); ogrenciBoyu = -1 }

    /** Yarıda kalan haftalık eğitim. Yedeğe girmez. */
    @Synchronized fun ara(): ByteArray? = oku(ARA)
    @Synchronized fun araYaz(m: ByteArray?) = yaz(ARA, m)
    /** Son bir günde yarıda kalmış, sürdürülecek baştan eğitim var mı. */
    @Synchronized fun araVar(): Boolean = File(kok, ARA).let { it.exists() && System.currentTimeMillis() - it.lastModified() in 0..86_400_000L }
    /** Derin ağın etiketsiz alıştırması ve kaldığı yer. Yedeğe girmez, anlardan yeniden kurulur. */
    @Synchronized fun on(): OnAlistirma.Durum? = oku(ON)?.let(OnAlistirma::oku)
    @Synchronized fun onYaz(m: ByteArray?) = yaz(ON, m)
    // ---- Seyir: dizi modeli, yanıt etiketleri, ortamlar, hece arşivi ----

    @Synchronized fun seyir(): SeyirModeli? = oku(SEYIR)?.let(SeyirModeli::oku)
    @Synchronized fun seyirYaz(m: SeyirModeli?) = yaz(SEYIR, m?.yaz())
    /** Geçiş ağlarının etiketsiz alıştırması ve kaldığı yer. */
    @Synchronized fun gecis(): GecisAlistirma.Durum? = oku(GECIS)?.let(GecisAlistirma::oku)
    @Synchronized fun gecisYaz(d: ByteArray?) = yaz(GECIS, d)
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

    @Synchronized fun sil(arsivDe: Boolean = true) { kok.listFiles()?.forEach { if (it.isFile) it.delete() }; if (arsivDe) for (k in listOf(arsivKok, ogrenciKok)) k.listFiles()?.forEach { it.delete() }; ogrenciBoyu = -1 }

    @Synchronized fun yedek(): JSONObject = JSONObject().also { j -> kok.listFiles()?.filter { it.isFile && !it.name.endsWith(".yeni") && it.name != ARA && it.name != OGRENCI_ARA && it.name != ON }?.sortedBy { it.name }?.forEach { f -> oku(f.name)?.let { if (it.isNotEmpty() && f.name == OYLAR) OyArsivi.oku(it)?.yaz(izli = false) ?: it else it }?.let { m ->
        j.put(f.name, Base64.encodeToString(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(m) } }.toByteArray(), Base64.NO_WRAP)) } } }

    /** Yedekte derin öğrenme yoksa eldeki kalır. */
    @Synchronized fun yukle(j: JSONObject?) {
        if (j == null || j.length() == 0) return
        sil(false)
        for (ad in j.keys()) if (ad == MODEL || ad == KARNE || ad == KURUL || ad == SEYIR || ad == GECIS || ad == ETIKET || ad == ORTAM || ad == ETIKETCI || ad == OYLAR || ad == UCLAR || ad == OGRENCI || Regex("b_\\d+").matches(ad)) runCatching { GZIPInputStream(ByteArrayInputStream(Base64.decode(j.getString(ad), Base64.NO_WRAP))).use { it.readBytes() } }.getOrNull()?.let { yaz(ad, it) }
    }

    internal companion object {
        /** Öğrenci kayıtları boş yerin onda birini, hepsi birden 4 GB'ı geçmez. bos: kalan yer, dolu: kayıtların şimdi tuttuğu. */
        fun ogrenciSiniri(bos: Long, dolu: Long): Long = minOf(4L shl 30, (bos + dolu) / 10)
        /** Yer ne kadar dar olursa olsun silinmeyen kayıt sayısı, silinme sırasıyla. */
        private val EN_AZ_KAYIT = listOf('g' to 24, 'k' to 16, 'i' to 16, 'y' to 600)
        /** Derin ağın eğitiminde açılan en çok olağan ölçüm kaydı. */ private const val EN_COK_OLAGAN = 60
        const val OGRENCI_YARIM = "yarim"; const val MODEL = "model"; const val KARNE = "karne"; const val ARA = "ara"; const val ON = "onalistirma"; const val SEYIR = "seyir"; const val GECIS = "gecis"; const val ETIKET = "etiket"; const val ORTAM = "ortam"; const val KURUL = "kurul"; const val ETIKETCI = "etiketci"; const val OYLAR = "oylar"; const val UCLAR = "uclar"; const val OGRENCI = "ogrenci"; const val OGRENCI_ARA = "ogrenciara"; const val OLAYLAR = "olaylar"
        const val ARSIV_GUN = 365 }
}

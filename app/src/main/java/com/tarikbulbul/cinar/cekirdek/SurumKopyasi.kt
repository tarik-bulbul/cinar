package com.tarikbulbul.cinar.cekirdek

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Yeni sürüm ilk açıldığında, hiçbir eğitim dosyası okunup dönüştürülmeden önce alınan kopya: "surum-oncesi-<kod>".
 * Kopya önce geçici adla yazılır, tamamı diske geçince yeniden adlandırılır: yarım kopya hiçbir zaman durmaz. Son iki kopya kalır.
 * Bir kopyaya dönülürken bırakılan hâl ayrıca "geri-oncesi-<an>" adıyla durur ([KopyaDonusu]), bu ikisine sayılmaz.
 */
object SurumKopyasi {
    private const val ON = "surum-oncesi-"
    internal const val GERI = "geri-oncesi-"
    private const val ARA = ".ara"
    /** Kopyadan sonra diskte en az bu kadar yer kalmalı. */
    const val PAY = 64L shl 20

    /**
     * kok: kopyaların duracağı klasör. kaynaklar: kopyadaki ad ve eldeki klasör.
     * Dönüş: tam bir kopya var ya da kopyalanacak bir şey yok. false: alınamadı, sonraki açılışta yeniden denenir.
     */
    fun al(kok: File, kod: Long, kaynaklar: List<Pair<String, File>>, bosYer: () -> Long = { kok.usableSpace }, gunluk: (String, Throwable?) -> Unit = { _, _ -> }): Boolean {
        var gecici: File? = null
        return try {
            kok.mkdirs()
            artiklariSil(kok)
            val hedef = File(kok, "$ON$kod")
            if (hedef.isDirectory) return true
            val boy = kaynaklar.sumOf { (_, k) -> k.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            if (boy == 0L) return true
            if (bosYer() < boy + PAY) { gunluk("sürüm öncesi kopya için yer yetmiyor: ${boy shr 20} MB gerekli", null); return false }
            val g = File(kok, "$ON$kod$ARA").also { gecici = it }; val yazilan = ArrayList<File>()
            for ((ad, k) in kaynaklar) if (k.isDirectory) agaciKopyala(k, File(g, ad), yazilan)
            diskeIndir(yazilan)
            g.setLastModified(System.currentTimeMillis())
            if (!g.renameTo(hedef)) throw IOException("kopya yerine konamadı")
            eskileriSil(kok, hedef)
            true
        } catch (e: Exception) {
            gunluk("sürüm öncesi kopya alınamadı", e)
            gecici?.deleteRecursively()
            false
        }
    }

    internal fun agaciKopyala(k: File, hedef: File, yazilan: MutableList<File>) {
        for (f in k.walkTopDown()) { if (!f.isFile) continue; val h = File(hedef, f.toRelativeString(k)); kopyala(f, h); yazilan.add(h) }
    }

    private fun kopyala(kaynak: File, hedef: File) {
        hedef.parentFile!!.let { if (!it.isDirectory && !it.mkdirs()) throw IOException("klasör açılamadı: $it") }
        FileInputStream(kaynak).channel.use { g -> FileOutputStream(hedef).use { o ->
            val c = o.channel; val n = g.size(); var i = 0L
            while (i < n) { val k = g.transferTo(i, n - i, c); if (k <= 0) throw IOException("kopyalanamadı: $kaynak"); i += k }
        } }
        hedef.setLastModified(kaynak.lastModified())
    }

    /** Dosyalar birlikte diske iner: binlerce küçük dosyada tek tek beklemek uygulamanın ilk açılışını dondururdu. */
    internal fun diskeIndir(l: List<File>) {
        if (l.isEmpty()) return
        val h = Executors.newFixedThreadPool(8)
        try { h.invokeAll(l.map { f -> Callable { RandomAccessFile(f, "rw").use { it.fd.sync() } } }).forEach { it.get() } } finally { h.shutdown() }
    }

    /** Klasördeki adlar diske iner: yeniden adlandırma ve silme, elektrik kesilirse sıradan çıkmasın. */
    internal fun klasoruIndir(k: File) { try { FileChannel.open(k.toPath(), StandardOpenOption.READ).use { it.force(true) } } catch (e: Exception) { /* Bu dosya sisteminde yok. */ } }

    fun kopyalar(kok: File): List<File> = kok.listFiles()?.filter { it.isDirectory && it.name.startsWith(ON) && !it.name.endsWith(ARA) }.orEmpty()

    /** Yeni kopya ile ondan önceki en yeni kopya kalır. */
    private fun eskileriSil(kok: File, yeni: File) {
        kopyalar(kok).filter { it.name != yeni.name }.sortedByDescending { it.name.removePrefix(ON).toLongOrNull() ?: 0L }.drop(1).forEach(::sil)
    }

    /** Önce adı değişir: silme yarıda kesilirse kalan parça tam kopya gibi görünmez. */
    private fun sil(k: File) { val a = File(k.path + ARA); if (k.renameTo(a)) a.deleteRecursively() else k.deleteRecursively() }
    private fun artiklariSil(kok: File) { kok.listFiles()?.filter { (it.name.startsWith(ON) || it.name.startsWith(GERI)) && it.name.endsWith(ARA) }?.forEach { it.deleteRecursively() } }

    /** geri: bir kopyaya dönülürken bırakılan hâl. kod: kopyayı alan sürüm, içindeki veri ondan öncekinindir; geri ise 0. */
    class Kopya(val klasor: File, val geri: Boolean, val kod: Long, /** Alındığı an. */ val an: Long, val boy: Long) { val ad: String get() = klasor.name }

    /** Yeniden eskiye. Dosyaların boyuna tek tek bakar, ana iş parçacığında çağrılmaz. */
    fun liste(kok: File): List<Kopya> = (kopyalar(kok) + geriler(kok)).map { k ->
        val g = k.name.startsWith(GERI); val no = k.name.removePrefix(if (g) GERI else ON).toLongOrNull() ?: 0L
        Kopya(k, g, if (g) 0L else no, if (g) no else k.lastModified(), k.walkTopDown().filter { it.isFile }.sumOf { it.length() })
    }.sortedByDescending { it.an }

    private fun geriler(kok: File): List<File> = kok.listFiles()?.filter { it.isDirectory && it.name.startsWith(GERI) && !it.name.endsWith(ARA) }.orEmpty()

    /** Bırakılan hâl bir aydan önce kendiliğinden silinmez: kopyalar denenirken arada yeni ölçüm yapılmış olabilir. Sonra yalnız en yeni ikisi kalır. */
    internal fun gerileriSil(kok: File, simdi: Long = System.currentTimeMillis()) {
        artiklariSil(kok)
        geriler(kok).map { it to (it.name.removePrefix(GERI).toLongOrNull() ?: simdi) }.sortedByDescending { it.second }.drop(2).forEach { (k, an) -> if (simdi - an > 30 * 86_400_000L) sil(k) }
    }

    /** Kullanıcı bir kopyayı siler. false: öyle bir kopya yok ya da silinemedi. */
    fun sil(kok: File, ad: String): Boolean { val k = (kopyalar(kok) + geriler(kok)).firstOrNull { it.name == ad } ?: return false; sil(k); return !k.exists() }

    /** Kullanıcı kayıtlarını silince kopyalar da gider. */
    fun hepsiniSil(kok: File) { kok.listFiles()?.filter { it.name.startsWith(ON) || it.name.startsWith(GERI) }?.forEach { it.deleteRecursively() } }
}

/**
 * Bir kopyaya dönüş. kok: kopyaların durduğu klasör, veri: uygulamanın veri klasörü. Uygulama açıkken [hazirla] kopyayı yanda çoğaltır, [isaretle]
 * "durum"u yazar; süreç yeniden başlayınca, hiçbir depo açılmadan [koy] klasörleri bütünüyle değiştirir. Bırakılan hâl kopyalanmaz, taşınır:
 * günlük dosyalarıyla birlikte olduğu gibi "geri-oncesi-<an>" olur.
 *
 * Süreç nerede ölürse ölsün: durum yazılmadıysa eski hâl yerindedir; yazıldıysa sonraki açılış kalan yerden tamamlar; "geri-oncesi-<an>"
 * oluştuysa değişim bitmiştir, yalnız artıklar silinir.
 */
class KopyaDonusu(private val kok: File, private val veri: File) {
    private val alan = File(kok, "kopyaya-donus")
    private val yeni = File(alan, "yeni")
    private val eski = File(alan, "eski")
    private val durum = File(alan, "durum")

    class YerYok : IOException("yer yok")

    val bekliyor: Boolean get() = durum.isFile

    /** Kopyanın çoğaltıldığı klasör. Kopyanın kendisine dokunulmaz. Ardından içi denetlenebilir. */
    fun hazirla(k: SurumKopyasi.Kopya, bosYer: () -> Long = { kok.usableSpace }): File {
        check(!bekliyor) { "bekleyen dönüş var" }
        temizle()
        if (bosYer() < k.boy + SurumKopyasi.PAY) throw YerYok()
        yeni.mkdirs()
        SurumKopyasi.agaciKopyala(k.klasor, yeni, ArrayList())
        return yeni
    }

    /** adlar: değişecek klasörler; kopyada olmayan da kalkar. ek: değişimden sonra [koy]un geri vereceği metin. Dönüşten sonra yalnız süreç yeniden başlatılmalı. */
    fun isaretle(an: Long, adlar: List<String>, ek: String) {
        SurumKopyasi.diskeIndir(yeni.walkTopDown().filter { it.isFile }.toList())
        yeni.walkTopDown().filter { it.isDirectory }.forEach(SurumKopyasi::klasoruIndir)
        val g = File(durum.path + ".yeni")
        FileOutputStream(g).use { it.write(listOf("$an", adlar.joinToString(" "), adlar.filter { a -> File(yeni, a).isDirectory }.joinToString(" "), ek).joinToString("\n").toByteArray()); it.fd.sync() }
        if (!g.renameTo(durum)) throw IOException("durum yazılamadı")
        SurumKopyasi.klasoruIndir(alan)
    }

    /**
     * Bekleyen dönüşü tamamlar. yerlesince: klasörler yerindeyken, bitmiş sayılmadan; kesilirse yeniden çağrılır. Dönüş: false ise değişim
     * yapılamadı, eski hâl yerinde. Eski hâl de geri konamazsa hata atılır: yarısı eski yarısı yeni klasörlerle depo açılmamalı, sonraki açılış yeniden dener.
     */
    fun koy(yerlesince: (String) -> Unit): Boolean {
        val s = durum.readText().split('\n', limit = 4)
        val adlar = s[1].split(' '); val yeniVar = s[2].split(' ').toHashSet(); val hedef = File(kok, SurumKopyasi.GERI + s[0])
        if (!hedef.exists()) {
            try { KlasorDegisimi.uygula(veri, yeni, eski, adlar, yeniVar) }
            catch (e: IOException) { KlasorDegisimi.geriAl(veri, yeni, eski, adlar, yeniVar); SurumKopyasi.klasoruIndir(veri); temizle(); return false }
            yerlesince(s[3])
            SurumKopyasi.klasoruIndir(veri); SurumKopyasi.klasoruIndir(eski)
            // Adı değişemezse işaret durur, bırakılan hâl silinmez. Yeni hâl tamdır, açılış sürer.
            if (!eski.renameTo(hedef)) return true
            SurumKopyasi.klasoruIndir(kok)
        }
        temizle(); SurumKopyasi.gerileriSil(kok)
        return true
    }

    /** Önce durum silinir ve diske iner: yarım silinen hazırlık bir daha uygulanmaz. */
    fun temizle() { if (durum.exists()) { if (!durum.delete()) return; SurumKopyasi.klasoruIndir(alan) }; alan.deleteRecursively() }
}

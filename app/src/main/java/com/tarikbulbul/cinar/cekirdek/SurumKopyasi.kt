package com.tarikbulbul.cinar.cekirdek

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Yeni sürüm ilk açıldığında, hiçbir eğitim dosyası okunup dönüştürülmeden önce alınan kopya: "surum-oncesi-<kod>".
 * Kopya önce geçici adla yazılır, tamamı diske geçince yeniden adlandırılır: yarım kopya hiçbir zaman durmaz. Son iki kopya kalır.
 */
object SurumKopyasi {
    private const val ON = "surum-oncesi-"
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
            kok.listFiles()?.filter { it.name.startsWith(ON) && it.name.endsWith(ARA) }?.forEach { it.deleteRecursively() }
            val hedef = File(kok, "$ON$kod")
            if (hedef.isDirectory) return true
            val boy = kaynaklar.sumOf { (_, k) -> k.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            if (boy == 0L) return true
            if (bosYer() < boy + PAY) { gunluk("sürüm öncesi kopya için yer yetmiyor: ${boy shr 20} MB gerekli", null); return false }
            val g = File(kok, "$ON$kod$ARA").also { gecici = it }; val yazilan = ArrayList<File>()
            for ((ad, k) in kaynaklar) if (k.isDirectory) for (f in k.walkTopDown()) {
                if (!f.isFile) continue
                val h = File(File(g, ad), f.toRelativeString(k)); kopyala(f, h); yazilan.add(h)
            }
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

    private fun kopyala(kaynak: File, hedef: File) {
        hedef.parentFile!!.let { if (!it.isDirectory && !it.mkdirs()) throw IOException("klasör açılamadı: $it") }
        FileInputStream(kaynak).channel.use { g -> FileOutputStream(hedef).use { o ->
            val c = o.channel; val n = g.size(); var i = 0L
            while (i < n) { val k = g.transferTo(i, n - i, c); if (k <= 0) throw IOException("kopyalanamadı: $kaynak"); i += k }
        } }
        hedef.setLastModified(kaynak.lastModified())
    }

    /** Dosyalar birlikte diske iner: binlerce küçük dosyada tek tek beklemek uygulamanın ilk açılışını dondururdu. */
    private fun diskeIndir(l: List<File>) {
        if (l.isEmpty()) return
        val h = Executors.newFixedThreadPool(8)
        try { h.invokeAll(l.map { f -> Callable { RandomAccessFile(f, "rw").use { it.fd.sync() } } }).forEach { it.get() } } finally { h.shutdown() }
    }

    fun kopyalar(kok: File): List<File> = kok.listFiles()?.filter { it.isDirectory && it.name.startsWith(ON) && !it.name.endsWith(ARA) }.orEmpty()

    /** Yeni kopya ile ondan önceki en yeni kopya kalır. */
    private fun eskileriSil(kok: File, yeni: File) {
        kopyalar(kok).filter { it.name != yeni.name }.sortedByDescending { it.name.removePrefix(ON).toLongOrNull() ?: 0L }.drop(1).forEach { it.deleteRecursively() }
    }

    /** Kullanıcı kayıtlarını silince kopyalar da gider. */
    fun hepsiniSil(kok: File) { kok.listFiles()?.filter { it.name.startsWith(ON) }?.forEach { it.deleteRecursively() } }
}

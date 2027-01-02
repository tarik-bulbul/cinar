package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Eğitim dosyasının kabı: ZIP. "surum.json", "yedek.json", "dosya/" altında eğitim klasörlerinin ham dosyaları ve en sonda
 * "liste" (her girdinin sağlaması, boyu, adı). Liste yoksa ya da tutmuyorsa dosya yarımdır, hiç açılmaz.
 * Akışlıdır: büyük dosya belleğe toplanmaz.
 */
object EgitimZip {
    const val SURUM_ADI = "surum.json"
    const val YEDEK_ADI = "yedek.json"
    const val LISTE_ADI = "liste"
    const val KOK = "dosya/"

    /** Kullanıcıya gösterilecek neden. */
    class Hata(mesaj: String, ic: Throwable? = null) : IOException(mesaj, ic)

    class Sinir(
        val girdi: Int = 500_000, val tekDosya: Long = 4L shl 30, val toplam: Long = 16L shl 30,
        val yedek: Long = 256L shl 20, /** Açarken diskte en az bu kadar yer kalmalı. */ val pay: Long = 64L shl 20,
    )

    /** Yazılırken yarıda kalan, ara ve deneme dosyaları dosyaya girmez. yol: "ag/model" gibi. */
    fun girer(yol: String): Boolean = yol !in ARA_DOSYALARI && SONLAR.none { yol.endsWith(it) }
    private val ARA_DOSYALARI = setOf("ag/onalistirma", "ag/ara", "ag/ogrenciara", "ileri/yarim")
    private val SONLAR = listOf(".yeni", ".ara", ".indiriliyor", ".tmp")

    /** kok'un bütün alt klasörlerindeki eğitim dosyaları: ad listesi yoktur, yeni dosya türleri de girer. */
    fun dosyalar(kok: File): List<Pair<String, File>> = kok.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }.orEmpty()
        .flatMap { d -> d.walkTopDown().filter { it.isFile }.map { it.toRelativeString(kok).replace(File.separatorChar, '/') to it }.filter { girer(it.first) }.sortedBy { it.first }.toList() }

    class Yazici(cikis: OutputStream) : Closeable {
        private val z = ZipOutputStream(cikis.buffered(1 shl 16)).apply { setLevel(Deflater.BEST_SPEED) }
        private val liste = StringBuilder()
        private val tampon = ByteArray(1 shl 16)

        fun ekle(ad: String, m: ByteArray) { yaz(ad, m.inputStream(), 0) }
        /** Bu arada silinen dosya atlanır. */
        fun dosya(ad: String, f: File): Boolean { val g = try { FileInputStream(f) } catch (e: IOException) { if (f.exists()) throw e else return false }; g.use { yaz(ad, it, f.lastModified()) }; return true }
        /** an: dosyanın değişme anı; serbest eğitim kaydının yaşı buradan okunur. */
        private fun yaz(ad: String, g: InputStream, an: Long) {
            require(guvenli(ad) && '\n' !in ad) { "ad: $ad" }
            z.putNextEntry(ZipEntry(ad).also { if (an > 0) it.time = an }); val crc = CRC32(); var n = 0L
            while (true) { val k = g.read(tampon); if (k < 0) break; z.write(tampon, 0, k); crc.update(tampon, 0, k); n += k }
            z.closeEntry(); liste.append(crc.value).append(' ').append(n).append(' ').append(ad).append('\n')
        }
        /** Liste yazılır. Çağrılmadan kapanan dosya yarım sayılır. */
        fun bitir() { val m = liste.toString().toByteArray(); z.putNextEntry(ZipEntry(LISTE_ADI)); z.write(m); z.closeEntry(); z.finish(); z.flush() }
        override fun close() = z.close()
    }

    /** Zip içindeki ad güvenli mi: köke ya da üst klasöre çıkamaz. */
    fun guvenli(ad: String): Boolean = ad.isNotEmpty() && ad.length <= 300 && '\\' !in ad && '\u0000' !in ad && !ad.startsWith("/") &&
        ad.split('/').let { p -> p.size <= 8 && p.none { it.isEmpty() || it == "." || it == ".." } }

    /**
     * Dosyayı boş hedef klasörüne açar ve bütününü doğrular: her adın güvenliği, sınırlar, listedeki boy ve sağlamalar, "dosya/ag"
     * altında uygulamanın kendi sağlaması. Tutmayan tek bir şey bile varsa Hata atar; hedefin içi o zaman kullanılmaz.
     * Dönüş: açılan adlar.
     */
    fun ac(giris: InputStream, hedef: File, bosYer: () -> Long = { hedef.usableSpace }, sinir: Sinir = Sinir()): Set<String> {
        try {
            if (!hedef.isDirectory && !hedef.mkdirs()) throw Hata("Geçici klasör açılamadı")
            val kok = hedef.canonicalPath + File.separator
            val bulunan = HashMap<String, Pair<Long, Long>>(); var liste: String? = null; var toplam = 0L; var yerBak = 0L
            val tampon = ByteArray(1 shl 16)
            ZipInputStream(giris.buffered(1 shl 16)).use { z ->
                while (true) {
                    val g = z.nextEntry ?: break
                    val ad = g.name
                    if (liste != null) throw Hata("Dosya bozuk")
                    if (ad == LISTE_ADI) { liste = String(oku(z, 64L shl 20)); continue }
                    if (g.isDirectory || !guvenli(ad) || !(ad == SURUM_ADI || ad == YEDEK_ADI || ad.startsWith(KOK) && ad.count { it == '/' } >= 2)) throw Hata("Dosyada geçersiz ad var")
                    if (ad in bulunan || bulunan.size >= sinir.girdi) throw Hata("Dosya bozuk")
                    val f = File(hedef, ad)
                    if (!f.canonicalPath.startsWith(kok)) throw Hata("Dosyada geçersiz ad var")
                    f.parentFile!!.let { if (!it.isDirectory && !it.mkdirs()) throw Hata("Dosya bozuk") }
                    val enCok = if (ad == YEDEK_ADI) sinir.yedek else if (ad == SURUM_ADI) 1L shl 16 else sinir.tekDosya
                    val crc = CRC32(); var n = 0L
                    FileOutputStream(f).use { o ->
                        while (true) {
                            val k = z.read(tampon); if (k < 0) break
                            n += k; toplam += k
                            if (n > enCok || toplam > sinir.toplam) throw Hata("Dosya çok büyük")
                            if (toplam >= yerBak) { if (bosYer() < sinir.pay) throw Hata("Depolamada yer yok"); yerBak = toplam + (16L shl 20) }
                            o.write(tampon, 0, k); crc.update(tampon, 0, k)
                        }
                        o.fd.sync()
                    }
                    if (g.time > 0) f.setLastModified(g.time)
                    bulunan[ad] = crc.value to n
                }
            }
            val l = liste?.split('\n')?.filter { it.isNotEmpty() } ?: throw Hata("Dosya yarım")
            if (l.size != bulunan.size) throw Hata("Dosya yarım")
            for (s in l) { val p = s.split(' ', limit = 3); if (p.size != 3 || bulunan[p[2]] != (p[0].toLong() to p[1].toLong())) throw Hata("Dosya bozuk") }
            if (SURUM_ADI !in bulunan || YEDEK_ADI !in bulunan) throw Hata("Bu dosya Çınar yedeği değil")
            for (ad in bulunan.keys) if (ad.startsWith("${KOK}ag/") && !saglam(File(hedef, ad))) throw Hata("Dosya bozuk")
            return bulunan.keys
        } catch (e: Hata) { throw e }
        catch (e: IOException) { throw Hata("Dosya bozuk ya da yarım", e) }
        catch (e: RuntimeException) { throw Hata("Dosya bozuk ya da yarım", e) }
    }

    private fun oku(g: InputStream, enCok: Long): ByteArray {
        val o = ByteArrayOutputStream(); val t = ByteArray(1 shl 16)
        while (true) { val k = g.read(t); if (k < 0) break; if (o.size() + k > enCok) throw Hata("Dosya çok büyük"); o.write(t, 0, k) }
        return o.toByteArray()
    }

    /** [Saglama] ile aynı denetim, dosyayı belleğe almadan. Sağlaması olmayan eski dosya geçer. */
    fun saglam(f: File): Boolean {
        val n = f.length(); if (n < 8) return true
        return FileInputStream(f).use { g ->
            val crc = CRC32(); val t = ByteArray(1 shl 16); var kalan = n - 8
            while (kalan > 0) { val k = g.read(t, 0, minOf(kalan, t.size.toLong()).toInt()); if (k < 0) return false; crc.update(t, 0, k); kalan -= k }
            val son = ByteArray(8); var i = 0
            while (i < 8) { val k = g.read(son, i, 8 - i); if (k < 0) return false; i += k }
            val b = ByteBuffer.wrap(son).order(ByteOrder.LITTLE_ENDIAN); val c = b.getInt()
            b.getInt() != SAGLAMA_IM || c == crc.value.toInt()
        }
    }
    private const val SAGLAMA_IM = 0x43524331
}

/**
 * Klasörleri hep birlikte değiştirir: yeni/<ad> kok/<ad> yerine geçer, yeni'de olmayan adlar kok'tan kalkar; eskiler eski/ altında durur.
 * Her adım yeniden adlandırmadır. Uygulama yarıda kapanırsa aynı çağrı kalan yerden tamamlar.
 */
object KlasorDegisimi {
    /** yeniVar: adlar içinde yeni'de karşılığı olanlar. İlk çağrıdan önce saptanır ve saklanır. */
    fun uygula(kok: File, yeni: File, eski: File, adlar: Collection<String>, yeniVar: Set<String>) {
        kok.mkdirs(); eski.mkdirs()
        for (ad in adlar) {
            val h = File(kok, ad); val y = File(yeni, ad); val e = File(eski, ad)
            if (ad in yeniVar) {
                if (!y.exists()) continue          // taşınmış
                // Eskisi kenardaysa hedefte duran, depoların açılırken kurduğu boş klasördür.
                if (h.exists()) { if (!e.exists()) tasi(h, e) else if (!h.deleteRecursively()) throw IOException("silinemedi: $h") }
                tasi(y, h)
            } else if (h.exists() && !e.exists()) tasi(h, e)
        }
    }

    /** Yarıda kalan değişimi eski hâline döndürür. */
    fun geriAl(kok: File, yeni: File, eski: File, adlar: Collection<String>, yeniVar: Set<String>) {
        yeni.mkdirs()
        for (ad in adlar) {
            val h = File(kok, ad); val y = File(yeni, ad); val e = File(eski, ad)
            if (ad in yeniVar && !y.exists() && h.exists()) tasi(h, y)
            if (e.exists()) { if (h.exists()) h.deleteRecursively(); tasi(e, h) }
        }
    }

    private fun tasi(a: File, b: File) { b.parentFile?.mkdirs(); if (!a.renameTo(b)) throw IOException("taşınamadı: $a") }
}

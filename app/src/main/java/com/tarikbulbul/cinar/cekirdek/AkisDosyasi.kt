package com.tarikbulbul.cinar.cekirdek

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Büyüyen sayı akışının dosyası: art arda bölümler. Her bölüm [Akis.yaz] biçimindedir, tek bölümlü eski dosya olduğu gibi okunur.
 * Her bölüm bir oturumdur: başlığında yapıldığı an ve gerekirse sırası da yazar, eski bölümde bunlar yoktur.
 * Yeni kayıt sona eklenir, eskisi yerinde durur. Eğitim çok uzun kaydın hepsini belleğe açmaz, dengeli bir bölümünü alır.
 */
object AkisDosyasi {
    /** Bir dosyada en çok yüz saat. Aşınca en eski bölüm çıkar. */
    const val TAVAN = 100 * 18_000
    /** Eğitime bir kayıttan giren satırın en çoğu, dört saat. */
    const val EGITIM = 72_000
    /** Bütün kayıtlardan birlikte eğitime giren satırın en çoğu, bir gün. */
    private const val TOPLAM = 432_000
    /** Kayıt başına pay: kısa kayıtlar tam girer, artanı uzunlara kalır. */
    fun pay(boylar: List<Int>): Int { var kalan = TOPLAM; val l = boylar.sorted(); for ((i, n) in l.withIndex()) { val u = kalan / (l.size - i); if (n > u) return u.coerceIn(3_000, EGITIM); kalan -= n }; return EGITIM }
    /** Bölme bütün olarak çıkar ya da kalır, sınav bölümlerinin sırası (beş dakikalık üç blok) kaymaz. */
    private const val ATLA = 4_500
    private const val BIRIM = 300; private const val UZUN = 1_500

    private class Parca(/** Bölümün, satırlarının ve sonunun dosyadaki yeri. */ val bas: Int, val veri: Int, val son: Int, val o: Int, val n: Int, val araliklar: List<Akis.Aralik>, val oturum: Akis.Oturum)
    private class Dizin(val parcalar: List<Parca>, val n: Int, val kopuk: java.util.BitSet, val araliklar: List<Akis.Aralik>) { val oturumlar get() = parcalar.filter { it.n > 0 }.map { it.oturum }; val boy: Int get() = parcalar.lastOrNull()?.son ?: 0 }

    /** Başlıklar okunur, satırlara dokunulmaz. */
    private fun dizin(m: ByteBuffer): Dizin { val l = ArrayList<Parca>(); val kopuk = java.util.BitSet(); val ar = ArrayList<Akis.Aralik>(); var n = 0; var p = 0
        while (p + 4 <= m.limit()) { try {
            val y = m.getInt(p); require(y in 1..m.limit() - p - 4); val b = ByteArray(y); for (i in 0 until y) b[i] = m.get(p + 4 + i)
            val s = String(b).split('\n'); val q = s[0].split(' '); require(q[0] == "akis" && q[1] == "1" && q[2].toInt() == Akis.KANAL)
            val u = q[3].toInt(); val v = p + 4 + y; require(u >= 0 && v + u.toLong() * SATIR <= m.limit())
            val kk = if (s[1].isEmpty()) emptyList() else s[1].split(' ').map { it.toInt() }
            val rr = if (s[2].isEmpty()) emptyList() else s[2].split(' ').map { x -> val z = x.split(',').map { it.toInt() }; Akis.Aralik(z[0] + n, z[1] + n, z[2] == 1, z[3], z[4] == 1) }
            for (k in kk) kopuk.set(k + n); if (n > 0 && u > 0) kopuk.set(n); ar.addAll(rr)
            // Sıra hiç geri gitmez: iki bölüm aynı oturum sanılmasın.
            val sira = max((l.lastOrNull()?.oturum?.sira ?: -1) + 1, q.getOrNull(5)?.toIntOrNull() ?: 0)
            l.add(Parca(p, v, v + u * SATIR, n, u, rr, Akis.Oturum(n, sira, q.getOrNull(4)?.toLongOrNull() ?: 0L, tamMi(rr, n, u), gosteriMi(rr, n, u)))); n += u; p = v + u * SATIR
        } catch (e: RuntimeException) { break } }
        return Dizin(l, n, kopuk, ar) }

    private fun tamMi(l: List<Akis.Aralik>, b: Int, n: Int): Boolean { val d = java.util.BitSet(); for (r in l) if (r.dagilma || r.ad == Ad.DAGILMA) d.set(max(0, r.b - b), max(0, r.s - b)); return d.cardinality().let { it >= Akis.PENCERE && n - it >= Akis.PENCERE } }

    private fun gosteriMi(l: List<Akis.Aralik>, b: Int, n: Int): Boolean { if (n == 0 || l.any { it.etiketli || !it.dagilma }) return false; val d = java.util.BitSet(); for (r in l) d.set(max(0, r.b - b), max(0, r.s - b)); return d.nextClearBit(0) >= n }

    private const val SATIR = Akis.KANAL * 2
    private inline fun satirlar(m: ByteBuffer, z: Dizin, b: Int, s: Int, f: (Int, FloatArray) -> Unit) { val v = FloatArray(Akis.KANAL)
        for (p in z.parcalar) for (i in max(b, p.o) until min(s, p.o + p.n)) { var q = p.veri + (i - p.o) * SATIR
            for (k in 0 until Akis.KANAL) { val x = m.getShort(q); q += 2; v[k] = if (x == Short.MIN_VALUE || VucutHesabi.eskiYok(k, x)) Float.NaN else x / 1000f }; f(i, v) } }

    /** enCok satırdan uzunsa dengeli bir bölümü. Açılamıyorsa null. */
    fun oku(m0: ByteBuffer, enCok: Int = Int.MAX_VALUE): Akis? { val m = m0.duplicate().order(ByteOrder.LITTLE_ENDIAN); val z = dizin(m); if (z.parcalar.isEmpty()) return null
        if (z.n > enCok) return seyrelt(m, z, enCok)
        return Akis().also { a -> satirlar(m, z, 0, z.n) { _, v -> a.ekle(v) }; a.kopuk.or(z.kopuk); a.araliklar.addAll(z.araliklar); a.oturumlar.addAll(z.oturumlar) } }

    fun oku(f: File, enCok: Int = Int.MAX_VALUE): Akis? = try { ac(f) { oku(it, enCok) } } catch (e: Exception) { null }
    /** Yalnız başlıklar okunur. Dosya yoksa null. */
    fun ozet(f: File): Pair<Int, List<Akis.Aralik>>? = try { ac(f) { b -> dizin(b.duplicate().order(ByteOrder.LITTLE_ENDIAN)).takeIf { it.parcalar.isNotEmpty() }?.let { it.n to it.araliklar } } } catch (e: Exception) { null }
    private inline fun <R> ac(f: File, g: (ByteBuffer) -> R): R? = if (!f.exists() || f.length() == 0L) null else RandomAccessFile(f, "r").use { r -> g(r.channel.map(FileChannel.MapMode.READ_ONLY, 0, r.length())) }

    /** Eklemenin başlayacağı yer: sağlam bölümlerin sonu. Tavan aşıldıysa en eski bölüm önce çıkar. Dosya yoksa 0. */
    fun son(f: File, tavan: Int = TAVAN): Long { if (!f.exists()) return 0L
        val at = ac(f) { b -> val m = b.duplicate().order(ByteOrder.LITTLE_ENDIAN); val z = dizin(m); if (z.n <= tavan) return z.boy.toLong(); at(m, z, z.n - tavan * 9 / 10, File(f.path + ".yeni")) } ?: return 0L
        koy(File(f.path + ".yeni"), f); return at }

    /** Baştan en az k satır çıkar. Kalan oturumların sınırı, sırası ve anı durur. Dönüş: yeni boy. */
    private fun at(m: ByteBuffer, z: Dizin, k0: Int, g: File): Long {
        val dag = z.araliklar.filter { it.dagilma && !it.etiketli }; fun uygun(k: Int) = z.araliklar.none { it.b < k && it.s > k } && dag.count { it.s <= k } % AgEgitimi.BOLUM == 0
        val ilk = (k0 + ATLA - 1) / ATLA * ATLA; val k = generateSequence(ilk) { it + ATLA }.takeWhile { it < z.n && it < ilk + 40 * ATLA }.firstOrNull(::uygun) ?: min(ilk, z.n)
        RandomAccessFile(g, "rw").use { r -> r.setLength(0); for (p in z.parcalar) { val u = (k - p.o).coerceIn(0, p.n); if (u < p.n) parcaYaz(r, m, z, p, u) }; r.fd.sync(); return r.length() } }
    private fun kopuklar(z: Dizin, p: Parca, b: Int) = generateSequence(z.kopuk.nextSetBit(b)) { z.kopuk.nextSetBit(it + 1) }.takeWhile { it in b until p.o + p.n }
    /** Bölümün u. satırından sonrası, satırlar bayt bayt. Sırası başlığa açıkça yazılır: öncekiler gidince değişmesin. */
    private fun parcaYaz(r: RandomAccessFile, m: ByteBuffer, z: Dizin, p: Parca, u: Int, araliklar: List<Akis.Aralik> = p.araliklar) { val b = p.o + u
        r.write(baslik(p.n - u, kopuklar(z, p, b).map { it - b }.toList(), araliklar.filter { u == 0 || it.s > b }.map { Akis.Aralik(max(0, it.b - b), it.s - b, it.dagilma, it.ad, it.etiketli) }, p.oturum.an, p.oturum.sira))
        val d = m.duplicate(); d.position(p.veri + u * SATIR); d.limit(p.son); while (d.hasRemaining()) r.channel.write(d) }

    // ---- Tek tek eğitimler ----

    private fun oturumu(m: ByteBuffer, z: Dizin, p: Parca): EgitimOturumu { var h = 1125899906842597L; fun k(x: Int) { h = (h xor x.toLong()) * 1099511628211L; h = h xor (h ushr 29) }
        // Bölümün başındaki kopukluk yazılışa göre değişir, ize girmez.
        k(p.n); for (i in kopuklar(z, p, p.o + 1)) k(i - p.o); for (r in p.araliklar) { k(r.b - p.o); k(r.s - p.o); k(r.ad * 4 + (if (r.dagilma) 2 else 0) + (if (r.etiketli) 1 else 0)) }
        for (i in 0 until p.n) if (i < IZ_SATIR || i >= p.n - IZ_SATIR) for (c in 0 until Akis.KANAL) k(m.getShort(p.veri + i * SATIR + c * 2).toInt())
        return EgitimOturumu(p.oturum.an, p.oturum.sira, p.o, p.n, p.araliklar.sumOf { if (it.dagilma && !it.etiketli) it.s - it.b else 0 }, (h xor (h ushr 32)).toInt()) }
    private const val IZ_SATIR = 50

    /** Dosyadaki eğitimler, eskiden yeniye. Başlıklar ve her bölümün iki ucundaki birkaç satır okunur. Dosya yoksa boş, açılamıyorsa null. */
    fun oturumlar(f: File): List<EgitimOturumu>? = if (!f.exists() || f.length() == 0L) emptyList() else try { ac(f) { b -> val m = b.duplicate().order(ByteOrder.LITTLE_ENDIAN); val z = dizin(m); z.parcalar.filter { it.n > 0 }.map { oturumu(m, z, it) } } } catch (e: Exception) { null }

    /** Kimliği verilen eğitim dışındaki her şeyi g'ye yazar, f'ye dokunmaz. Dönüş: çıkan eğitim ve kalanlar; o kimlikte tek bir eğitim yoksa null. */
    fun ayikla(f: File, kimlik: String, g: File): Pair<EgitimOturumu, List<EgitimOturumu>>? = ac(f) { b -> val m = b.duplicate().order(ByteOrder.LITTLE_ENDIAN); val z = dizin(m)
        val l = z.parcalar.filter { it.n > 0 }.map { it to oturumu(m, z, it) }; val cikan = l.filter { it.second.kimlik == kimlik }.singleOrNull() ?: return null; val kalan = l.filter { it !== cikan }
        RandomAccessFile(g, "rw").use { r -> r.setLength(0); for ((p, _) in kalan) parcaYaz(r, m, z, p, 0); r.fd.sync() }
        // Öteki eğitimler eksiksiz yazılmadıysa dosya yerine konmaz.
        check(oturumlar(g)?.map { it.kimlik } == kalan.map { it.second.kimlik }) { "kalan eğitimler tutmuyor" }
        cikan.second to (oturumlar(g) ?: emptyList()) }

    // ---- Yanıtların düzeltilmesi ----

    /** Yanıt bölümü: son 24 saniyesi, derin ağın belleğindeki parçalardan birinin aynısıysa o yanıtındır. Dosyadaki an yazıldığı andır, yanıtı göstermez. */
    private fun yanitMi(m: ByteBuffer, p: Parca, r: Akis.Aralik, dagilma: Boolean, izler: List<ShortArray>): Boolean { val s = r.s - p.o
        if (!r.etiketli || (r.dagilma || r.ad == Ad.DAGILMA) != dagilma || r.s - r.b < Akis.PENCERE || s > p.n) return false
        fun al(i: Int, k: Int): Short = m.getShort(p.veri + (s - Akis.PENCERE + i) * SATIR + k * 2).let { if (VucutHesabi.eskiYok(k, it)) Ani.BOS else it }
        // Bellek iki satırı bire indirir ([Ani.sikistir]); yuvarlama iki binde birden çok oynatmaz.
        return izler.any { v -> v.size == Ag.T * Akis.KANAL && v.indices.all { q -> val i = q / Akis.KANAL; val k = q % Akis.KANAL; val a = al(2 * i, k); val b = al(2 * i + 1, k)
            if (a == Ani.BOS && b == Ani.BOS) v[q] == Ani.BOS else v[q] != Ani.BOS && kotlin.math.abs((if (a == Ani.BOS) b.toFloat() else if (b == Ani.BOS) a.toFloat() else if (k == Akis.KAPAK) max(a.toInt(), b.toInt()).toFloat() else (a + b) / 2f) - v[q]) <= 2f } } }
    private fun yanitlari(m: ByteBuffer, z: Dizin, dagilma: Boolean, izler: List<ShortArray>) = z.parcalar.flatMap { p -> p.araliklar.filter { yanitMi(m, p, it, dagilma, izler) }.map { p } }
    /** Görünmeyen ölçüleri çok olan an başkasıyla karışabilir, onunla aranmaz. */
    fun belirgin(v: ShortArray) = v.count { it != Ani.BOS } >= v.size / 4

    /** Yanıt dosyada kaç yerde duruyor. Başka yanıtla aynı bölüme yazılmışsa ayrılamaz, 2 sayılır. Dosya yoksa 0, açılamıyorsa hata verir. */
    fun yanitSay(f: File, dagilma: Boolean, izler: List<ShortArray>): Int = ac(f) { b -> val m = b.duplicate().order(ByteOrder.LITTLE_ENDIAN); yanitlari(m, dizin(m), dagilma, izler).let { l -> l.size + l.count { it.araliklar.size > 1 } } } ?: 0

    /** Yanıtın bölümü başka etiketle ya da onsuz (yeni: null) g'ye yazılır, f'ye dokunulmaz. Dönüş: kalan bölüm sayısı; yanıt dosyada tek değilse null. */
    fun yanitDegistir(f: File, g: File, dagilma: Boolean, izler: List<ShortArray>, yeni: Boolean?): Int? = ac(f) { b -> val m = b.duplicate().order(ByteOrder.LITTLE_ENDIAN); val z = dizin(m)
        val o = yanitlari(m, z, dagilma, izler).singleOrNull()?.takeIf { it.araliklar.size == 1 } ?: return null; val kalan = z.parcalar.filter { it.n > 0 && (yeni != null || it !== o) }
        RandomAccessFile(g, "rw").use { r -> r.setLength(0); for (p in kalan) parcaYaz(r, m, z, p, 0, if (p === o) p.araliklar.map { Akis.Aralik(it.b, it.s, yeni!!, if (yeni) Ad.DAGILMA else Ad.ADSIZ, true) } else p.araliklar); r.fd.sync() }
        // Öteki yanıtlar eksiksiz yazılmadıysa dosya yerine konmaz.
        check((ozet(g)?.first ?: 0) == kalan.sumOf { it.n } && oturumlar(g)?.size == kalan.size) { "kalan yanıtlar tutmuyor" }
        kalan.size }

    /** an ve sira başlığın sonundadır, eski sürüm onları okumadan geçer. sira 0: bir öncekinin ardı. */
    internal fun baslik(n: Int, kopuk: List<Int>, araliklar: List<Akis.Aralik>, an: Long = 0L, sira: Int = 0): ByteArray {
        val y = ("akis 1 ${Akis.KANAL} $n" + (if (an != 0L || sira > 0) " $an" else "") + (if (sira > 0) " $sira" else "") + "\n" + kopuk.joinToString(" ") + "\n" + araliklar.joinToString(" ") { "${it.b},${it.s},${if (it.dagilma) 1 else 0},${it.ad},${if (it.etiketli) 1 else 0}" } + "\n").toByteArray()
        return ByteBuffer.allocate(4 + y.size).order(ByteOrder.LITTLE_ENDIAN).putInt(y.size).put(y).array() }

    /** İlk boy bayt kalır, a onun ardına yazılır. an: a'nın yapıldığı an. Yazarken kapanırsa eski dosya bozulmadan durur. */
    fun yaz(f: File, boy: Long, a: Akis?, an: Long = 0L) {
        if (boy <= 0 && a == null) { f.delete(); return }; val g = File(f.path + ".yeni")
        RandomAccessFile(g, "rw").use { r -> r.setLength(0)
            if (boy > 0) RandomAccessFile(f, "r").use { e -> var p = 0L; while (p < boy) { val u = e.channel.transferTo(p, boy - p, r.channel); require(u > 0); p += u } }
            r.seek(r.length()); a?.let { r.write(it.yaz(an)) }; r.fd.sync() }
        koy(g, f) }
    /** boy, bir bölümün sonu mu: dosya bu arada değiştiyse oradan kesilmez. */
    fun sinirMi(f: File, boy: Long): Boolean = boy == 0L || (ac(f) { b -> dizin(b.duplicate().order(ByteOrder.LITTLE_ENDIAN)).parcalar.any { it.son.toLong() == boy } } ?: false)
    /** Bu boydan başlayan oturumun anı, yoksa 0. */
    fun oturumAni(f: File, boy: Long): Long = try { ac(f) { b -> dizin(b.duplicate().order(ByteOrder.LITTLE_ENDIAN)).parcalar.firstOrNull { it.bas.toLong() == boy }?.oturum?.an } ?: 0L } catch (e: Exception) { 0L }
    private fun koy(g: File, f: File) { if (!g.renameTo(f)) { f.delete(); g.renameTo(f) } }

    // ---- Dengeli bölüm ----

    private class Birim(val b: Int, val s: Int, val tur: Int) { val f = FloatArray(OZ); val n get() = s - b }
    private const val OZ = 2 * Akis.DISARI

    /**
     * Kullanıcının söylediği dağılma, söylediği odak, dağılma adımları ve adsız çalışma dört bölümdür: her biri önce eşit pay alır,
     * az olanın artanı ötekilere geçer. Bölümün içinde çeyreği en yeniler, kalanın yarısı eşit aralıkla, yarısı birbirine en az benzeyenlerdir.
     */
    private fun seyrelt(m: ByteBuffer, z: Dizin, enCok: Int): Akis {
        val l = birimler(z); ozetle(m, z, l)
        val g = (0..3).map { t -> l.filter { it.tur == t } }.filter { it.isNotEmpty() }; val pay = IntArray(g.size); var kalan = enCok; val acik = g.indices.toMutableSet()
        while (acik.isNotEmpty()) { val u = kalan / acik.size; val az = acik.filter { i -> g[i].sumOf { it.n } <= u }; if (az.isEmpty()) { for (i in acik) pay[i] = u; break }; for (i in az) { pay[i] = g[i].sumOf { it.n }; kalan -= pay[i]; acik.remove(i) } }
        val secilen = g.indices.flatMap { sec(g[it], pay[it]) }.sortedBy { it.b }
        val a = Akis(); val yer = IntArray(secilen.sumOf { it.n }); var onceki = -1; var dn = 0; val sira = HashMap<Akis.Aralik, Int>(); for (r in z.araliklar) if (r.dagilma && !r.etiketli) sira[r] = dn++
        val ar = z.araliklar.sortedBy { it.b }; val uz = ar.maxOfOrNull { it.s - it.b } ?: 0; var j = 0
        val ot = z.oturumlar; var t = 0; fun oturum(i: Int) { while (t < ot.size && ot[t].b <= i) { val q = ot[t++]; a.oturumlar.add(Akis.Oturum(a.n, q.sira, q.an, q.tam, q.gosteri)) } }
        for (q in secilen) { val o = a.n; val kop = q.b != onceki; onceki = q.s
            satirlar(m, z, q.b, q.s) { i, v -> oturum(i); yer[a.n] = i; a.ekle(v, z.kopuk[i] || kop && i == q.b) }
            while (j < ar.size && ar[j].b + uz <= q.b) j++; var k = j
            while (k < ar.size && ar[k].b < q.s) { val r = ar[k++]; if (r.s > q.b) a.araliklar.add(Akis.Aralik(o + max(r.b, q.b) - q.b, o + min(r.s, q.s) - q.b, r.dagilma, r.ad, r.etiketli, sira[r] ?: -1)) } }
        oturum(z.n); a.yerKoy(yer); return a }

    /** Bir dakikalık birimler. Etiketli aralık ve dağılma adımı bölünmez, beş dakikayı aşan bölünür. */
    private fun birimler(z: Dizin): List<Birim> {
        val ic = java.util.BitSet(); for (r in z.araliklar) if (r.s - r.b > 1) ic.set(r.b + 1, r.s) // buradan kesilmez
        val kes = java.util.TreeSet<Int>(); kes.add(0); kes.add(z.n); for (r in z.araliklar) if (r.dagilma) { if (r.b in 1 until z.n && !ic[r.b]) kes.add(r.b); if (r.s in 1 until z.n && !ic[r.s]) kes.add(r.s) }
        for (i in BIRIM until z.n step BIRIM) if (i % UZUN == 0 || !ic[i] && kes.none(i - BIRIM / 2, i + BIRIM / 2)) kes.add(i)
        val tur = ByteArray(z.n) { 3 }; for (r in z.araliklar.sortedBy { it.etiketli }) for (i in r.b until min(r.s, z.n)) tur[i] = if (!r.etiketli) (if (r.dagilma) 2 else 3) else if (r.dagilma || r.ad == Ad.DAGILMA) 0 else 1
        val l = kes.toList(); return (1 until l.size).map { i -> var t = 3; for (k in l[i - 1] until l[i]) if (tur[k] < t) t = tur[k].toInt(); Birim(l[i - 1], l[i], t) } }
    private fun java.util.TreeSet<Int>.none(b: Int, s: Int) = higher(b).let { it == null || it >= s }

    /** Birimin ölçülerinin ortalaması ve oynaklığı, kaydın bütününe göre. */
    private fun ozetle(m: ByteBuffer, z: Dizin, l: List<Birim>) { val u = Akis.DISARI
        for (q in l) { val n = IntArray(u); val t = DoubleArray(u); val k2 = DoubleArray(u); satirlar(m, z, q.b, q.s) { _, v -> for (k in 0 until u) if (!v[k].isNaN()) { n[k]++; t[k] += v[k].toDouble(); k2[k] += v[k].toDouble() * v[k] } }
            for (k in 0 until u) if (n[k] > 0) { val o = t[k] / n[k]; q.f[k] = o.toFloat(); q.f[u + k] = sqrt(max(0.0, k2[k] / n[k] - o * o)).toFloat() } }
        for (k in 0 until OZ) { val o = l.sumOf { it.f[k].toDouble() } / l.size; val s = sqrt(l.sumOf { (it.f[k] - o) * (it.f[k] - o) } / l.size).coerceAtLeast(1e-3); for (q in l) q.f[k] = ((q.f[k] - o) / s).toFloat().coerceIn(-4f, 4f) } }

    private fun sec(g: List<Birim>, pay: Int): List<Birim> { if (g.sumOf { it.n } <= pay) return g
        val s = LinkedHashSet<Birim>(); var n = 0; fun al(q: Birim): Boolean { if (n + q.n > pay) return false; if (s.add(q)) n += q.n; return true }
        var i = g.size - 1; while (i >= 0 && n + g[i].n <= pay / 4) al(g[i--])
        val eski = g.subList(0, i + 1); if (eski.isEmpty()) return s.toList()
        val ort = eski.sumOf { it.n } / eski.size.toFloat(); val k = ((pay - n) / 2 / ort).toInt().coerceIn(1, eski.size); for (j in 0 until k) al(eski[(j * eski.size.toLong() / k).toInt()])
        // En uzak: seçilmişlerin hiçbirine benzemeyen önce girer.
        val uz = FloatArray(eski.size) { Float.MAX_VALUE }; fun yakla(q: Birim) { for (j in eski.indices) { val d = Ani.uzaklik2(eski[j].f, q.f); if (d < uz[j]) uz[j] = d } }
        for (q in s) yakla(q); while (true) { var e = -1; for (j in eski.indices) if (eski[j] !in s && uz[j] >= 0f && (e < 0 || uz[j] > uz[e])) e = j; if (e < 0) break; if (al(eski[e])) yakla(eski[e]) else uz[e] = -1f }
        return s.toList() }
}

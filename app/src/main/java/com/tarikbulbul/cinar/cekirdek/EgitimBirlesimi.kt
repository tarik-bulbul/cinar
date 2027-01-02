package com.tarikbulbul.cinar.cekirdek

import java.io.File
import java.io.IOException

/**
 * Dosyadaki iş, açı ve ortam numaralarının bu tabletteki karşılıkları. 0 ve eksi numaralar "yok" demektir, aynen kalır.
 * null: dosyada o numaralı iş ya da açı kayıtlı değil (silinmiş) ya da burada yer açılamadı: o kayıt alınmaz.
 */
class KimlikEsleme(private val isler: Map<Int, Int>, private val yerler: Map<Int, Int>, private val ortamlar: Map<Int, Int> = emptyMap()) {
    fun isi(i: Int): Int? = if (i <= 0) i else isler[i]
    fun yer(y: Int): Int? = if (y <= 0) y else yerler[y]
    fun ortam(o: Int): Int = if (o <= 0) o else ortamlar[o] ?: 0
    val isAyni = isler.all { it.key == it.value }
    val yerAyni = yerler.all { it.key == it.value }
    val ayni get() = isAyni && yerAyni
}

class BirlesimSonucu {
    var eklenen = 0
    /** Güvenle birleştirilemeyen, eldeki hâliyle bırakılan ya da alınmayan veri türleri. */
    val atlanan = LinkedHashSet<String>()
    /** Derin ağın belleği ya da akışlar genişledi: yeniden eğitilmeli. */
    var ogrenecek = false
}

/**
 * "Üstüne ekle": açılmış dosyanın eğitim klasörlerini eldekilerin (bir kopyasının) üstüne katar. Aynı kayıt yinelenmez, modellerde
 * eldeki kalır, yoksa dosyadaki alınır. Ne olduğu bilinmeyen dosya türü güvenle birleştirilemez: yoksa (ve numaralar aynıysa) alınır,
 * varsa eldeki kalır ve bildirilir.
 */
object EgitimBirlesimi {
    /**
     * kaynak: dosyadan açılan "dosya" klasörü. hedef: eğitim klasörlerinin kopyası. ortam: [ortamBirlestir] sonucu.
     * ozel: bilinmeyen bir dosya türünü birleştirebilen (yol, eldeki, dosyadaki) → birleştirdi mi.
     */
    fun birlestir(kaynak: File, hedef: File, e: KimlikEsleme, ortam: ByteArray? = null, ozel: (String, File, File) -> Boolean = { _, _, _ -> false }): BirlesimSonucu {
        val s = BirlesimSonucu()
        for ((yol, f) in EgitimZip.dosyalar(kaynak)) {
            try {
                val klasor = yol.substringBefore('/'); val ad = yol.substringAfter('/')
                when (klasor) {
                    "ag" -> ag(ad, f, File(hedef, "ag"), e, s) { bilinmeyen(yol, f, hedef, e, s, ozel) }
                    "ileri" -> ileri(ad, f, File(hedef, "ileri"), e, s) { bilinmeyen(yol, f, hedef, e, s, ozel) }
                    "foto" -> if (!foto(ad, f, File(hedef, "foto"), e, s)) bilinmeyen(yol, f, hedef, e, s, ozel)
                    else -> bilinmeyen(yol, f, hedef, e, s, ozel)
                }
            } catch (x: IOException) { throw x }        // yazılamıyorsa bütün işlem bırakılır
            catch (x: Exception) { s.atlanan.add(yol) }
        }
        if (ortam != null) sar(File(hedef, "ag/ortam"), ortam)
        return s
    }

    /** Fotoğraf ölçüleri: iş ve açı numarası dosyanın adındadır. Bilinen fotoğraf yinelenmez. */
    private fun foto(ad: String, f: File, hedef: File, e: KimlikEsleme, s: BirlesimSonucu): Boolean {
        val p = FOTO.matchEntire(ad)?.groupValues ?: return false
        val i = e.isi(p[1].toInt()) ?: return true; val y = e.yer(p[2].toInt()) ?: return true
        val n = f.inputStream().buffered().use { FotoDeposu(hedef).birlestir(i, y, it, f.length()) }
        if (n < 0) s.atlanan.add("fotoğraflar") else s.eklenen += n
        return true
    }
    private val FOTO = Regex("f_(\\d+)_(\\d+)")

    private fun bilinmeyen(yol: String, f: File, hedef: File, e: KimlikEsleme, s: BirlesimSonucu, ozel: (String, File, File) -> Boolean) {
        val h = File(hedef, yol)
        if (ozel(yol, h, f)) return
        // Adındaki ya da içindeki numaraların ne olduğu bilinmiyor: çevrilemez.
        if (!e.ayni) s.atlanan.add(yol.substringBefore('/') + " dosyaları")
        else if (!h.exists()) { kopyala(f, h); s.eklenen++ }
        else if (!ayniIcerik(h, f)) s.atlanan.add(yol.substringBefore('/') + " dosyaları")
    }

    // ---- Ağ klasörü: her dosyanın sonunda sağlama vardır ----

    private fun ic(f: File): ByteArray? = Saglama.al(f.readBytes())
    private fun sar(f: File, m: ByteArray) = yaz(f, Saglama.koy(m))
    /** Eldeki dosya okunamıyorsa üstüne yazılmaz. */
    private fun <T : Any> eldeki(f: File, oku: (ByteArray) -> T?): T? = ic(f)?.let(oku)
    private fun <T : Any> gelen(f: File, oku: (ByteArray) -> T?): T = ic(f)?.let(oku) ?: throw IllegalStateException("okunamadı")

    private val KAYIT = Regex("o/([kgyi])_(\\d+)_(\\d+)_(\\d+)")

    private fun ag(ad: String, f: File, k: File, e: KimlikEsleme, s: BirlesimSonucu, baska: () -> Unit) {
        val h = File(k, ad)
        /** Eldeki yoksa kopyalanır. Varsa iki taraf okunup birleştirilir; dönüş: yazılacak, değişmediyse null. */
        fun model(uygun: Boolean, tur: String) { if (!h.exists()) { if (uygun) { kopyala(f, h); s.eklenen++ } else s.atlanan.add(tur) } }
        when {
            ad.matches(Regex("b_\\d+")) -> bellek(f, h, e, s)
            ad.matches(Regex("h/\\d+")) -> heceler(f, h, e, s)
            ad == "etiket" -> etiketler(f, h, e, s)
            ad == "karne" -> karne(f, h, s)
            ad == "kurul" -> kurul(f, h, e, s)
            ad == "model" -> model(e.ayni, "derin ağ modeli")
            ad == "seyir" -> model(true, "seyir modeli")
            ad == "ogrenci" -> model(e.yerAyni, "öğrenci modeli")
            ad == "etiketci" -> etiketci(f, h, e, s)
            ad == "oylar" -> oylar(f, h, e, s)
            ad == "uclar" -> uclar(f, h, e, s)
            ad == "ortam" -> {}                     // numaralarıyla birlikte ayrıca birleştirilir
            ad == "ara" || ad == "ogrenciara" || ad == "o/yarim" -> {}
            ad == "o/olaylar" -> olaylar(f, h, e, s)
            KAYIT.matches(ad) -> kayit(KAYIT.matchEntire(ad)!!.groupValues, f, k, e, s)
            else -> baska()
        }
    }

    private fun bellek(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val d = Bellek().also { require(it.oku(ic(f)!!)) }
        val y = Bellek(); if (h.exists()) require(ic(h)?.let(y::oku) == true)
        // Bir yanıtın örtüşen parçaları aynı anahtarı taşır: eldekinde anahtar varsa bütün parçalar oradadır.
        val var_ = y.anilar.map { listOf(it.z, it.isi.toLong(), it.yer.toLong(), it.etiket.toLong(), it.olay) }.toHashSet()
        // Eldeki yanıt düzeltilmiş, an sonradan etiketlenmiş olabilir: dosyadaki eski hâli yanına eklenmez.
        val olaylar = y.anilar.filter { it.etiket != Etiket.YOK }.map { Triple(it.olay, it.isi, it.yer) }.toHashSet(); val etiketli = y.anilar.filter { it.etiket != Etiket.YOK && it.olay != it.z }.map { Triple(it.z, it.isi, it.yer) }.toHashSet()
        val bos = y.anilar.filter { it.etiket == Etiket.YOK }.associateBy { Triple(it.z, it.isi, it.yer) }; val cikan = HashSet<Ani>()
        var n = 0; var hafta = 0
        for (a in d.anilar) {
            val i = e.isi(a.isi) ?: continue; val q = e.yer(a.yer) ?: continue
            if (listOf(a.z, i.toLong(), q.toLong(), a.etiket.toLong(), a.olay) in var_ || (if (a.etiket != Etiket.YOK) (Triple(a.olay, i, q) in olaylar || a.olay != a.z && Triple(a.z, i, q) in etiketli) else Triple(a.z, i, q) in etiketli)) continue
            if (a.etiket != Etiket.YOK) bos[Triple(a.z, i, q)]?.let(cikan::add)
            y.ekle(if (i == a.isi && q == a.yer) a else Ani(a.z, i, q, a.etiket, a.olay, a.secili, a.v)); n++; hafta = a.hafta
        }
        if (n == 0) return
        y.cikar(cikan); sar(h, y.yaz(hafta)!!); s.eklenen += n; s.ogrenecek = true
    }

    private fun heceler(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val d = gelen(f, Arsiv::oku); val y = if (h.exists()) eldeki(h, Arsiv::oku)!! else emptyList()
        val var_ = y.map { it.z }.toHashSet()
        val yeni = d.filter { it.z !in var_ }.map { HeceKaydi(it.z, it.oturum, e.ortam(it.ortam), e.isi(it.isi) ?: 0, e.yer(it.yer) ?: 0, it.motor, it.seyir, it.h) }
        if (yeni.isEmpty()) return
        sar(h, Arsiv.yaz((y + yeni).sortedBy { it.z })); s.eklenen += yeni.size
    }

    private fun etiketler(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val d = SeyirEtiketi.oku(String(ic(f)!!)); val y = if (h.exists()) SeyirEtiketi.oku(String(ic(h)!!)) else emptyList()
        // Aynı anın yanıtı eldekinde düzeltilmiş olabilir: eldeki üstündür.
        val var_ = y.map { it.z to it.kaynak }.toHashSet()
        val yeni = d.filter { (it.z to it.kaynak) !in var_ }.map { SeyirEtiketi(it.z, it.etiket, it.kaynak, it.oturum, e.isi(it.isi) ?: 0, e.yer(it.yer) ?: 0, e.ortam(it.ortam), it.kisiFarkli, it.sure) }
        if (yeni.isEmpty()) return
        sar(h, SeyirEtiketi.yaz((y + yeni).sortedBy { it.z }.takeLast(5_000)).toByteArray()); s.eklenen += yeni.size
    }

    private fun karne(f: File, h: File, s: BirlesimSonucu) {
        val d = Karne().also { it.oku(String(ic(f)!!)) }; val y = Karne(); if (h.exists()) y.oku(String(ic(h)!!))
        val var_ = y.notlar.map { it.z }.toHashSet(); val yeni = d.notlar.filter { it.z !in var_ }
        if (yeni.isEmpty()) return
        val l = (y.notlar + yeni).sortedBy { it.z }; y.notlar.clear(); l.forEach(y::ekle)
        sar(h, y.yaz().toByteArray())
    }

    private fun kurul(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val d = Kurul().also { it.oku(String(ic(f)!!)) }; val y = Kurul(); val vardi = h.exists(); if (vardi) y.oku(String(ic(h)!!))
        fun cevir(n: Kurul.Not) = Kurul.Not(n.z, n.rastgele, n.etiket, n.l, n.w0, n.son, n.k, n.b.copyOf().also { b ->
            if (b[Kurul.ORTAM] > 0) b[Kurul.ORTAM] = e.ortam(b[Kurul.ORTAM]).takeIf { it > 0 } ?: -1
            if (b[Kurul.IS] > 0) b[Kurul.IS] = e.isi(b[Kurul.IS]) ?: -1 }, n.oturum, n.denge)
        /** Ölçümün yanıtı düzeltilmiş olabilir, etiketi ayırt etmez. */
        fun anahtar(n: Kurul.Not) = n.z to if (n.oturum == 0L) Int.MIN_VALUE else n.etiket
        // Eldeki kurul yoksa sınav belgeleriyle birlikte alınır.
        val t = if (vardi) y else d
        val var_ = if (vardi) y.notlar.map(::anahtar).toHashSet() else HashSet()
        val yeni = d.notlar.filter { anahtar(it) !in var_ }.map(::cevir)
        val l = ((if (vardi) y.notlar else emptyList()) + yeni).sortedBy { it.z }
        if (vardi && yeni.isEmpty()) return
        t.notlar.clear(); l.forEach(t::ekle); sar(h, t.yaz().toByteArray())
    }

    private fun etiketci(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val d = gelen(f, EtiketModeli::oku)
        val cevrilmis = d.hafiza.mapNotNull { a -> val i = e.isi(a.isi) ?: return@mapNotNull null; val y = e.yer(a.aci) ?: return@mapNotNull null
            EtiketModeli.Hafiza(a.z, i, y, a.olay, a.dagilma, a.dogal, a.iz, a.gomu) }
        val t = if (h.exists()) eldeki(h, EtiketModeli::oku)!! else d.also { it.sil(null, null) }
        val var_ = t.hafiza.map { Triple(it.z, it.isi, it.aci) }.toHashSet()
        val yeni = cevrilmis.filter { Triple(it.z, it.isi, it.aci) !in var_ }
        if (h.exists() && yeni.isEmpty()) return
        t.hafizaEkle(yeni); sar(h, t.yaz()); s.eklenen += yeni.size
    }

    private fun oylar(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val d = gelen(f, OyArsivi::oku); val y = if (h.exists()) eldeki(h, OyArsivi::oku)!! else OyArsivi()
        val var_ = y.oturumlar.map { it.basi }.toHashSet(); var n = 0
        for (o in d.oturumlar) { if (o.basi in var_) continue; val i = e.isi(o.isi) ?: continue; val a = e.yer(o.aci) ?: continue
            y.ekle(OyArsivi.Oturum(o.basi, i, a, o.anlar, o.gunluk, o.fotoGunleri)); n++ }
        if (n > 0) { sar(h, y.yaz()); s.eklenen += n }
    }

    private fun uclar(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val d = gelen(f, UcHavuzu::oku); val y = if (h.exists()) eldeki(h, UcHavuzu::oku)!! else UcHavuzu()
        val var_ = y.uclar.map { it.z }.toHashSet(); var n = 0
        for (u in d.uclar) { if (u.z in var_ || y.uclar.size >= UcHavuzu.EN_COK) continue; val i = e.isi(u.isi) ?: continue; val a = e.yer(u.aci) ?: continue
            y.uclar.add(UcHavuzu.Uc(u.z, i, a, u.oturum, u.iz, u.gomu).also { it.durum = u.durum; it.dagilma = u.dagilma; it.agirlik = u.agirlik; it.kez = u.kez; it.kaynak = u.kaynak }); n++ }
        if (n > 0) { sar(h, y.yaz()); s.eklenen += n }
    }

    /** Öğrencinin olay satırları: "tür z0 z1 iş açı p şimdiki", ileri eğitimde ardından ağırlık. */
    private fun olaylar(f: File, h: File, e: KimlikEsleme, s: BirlesimSonucu) {
        fun oku(x: File) = String(ic(x)!!).split('\n').filter { it.isNotEmpty() }.map { it.split(' ') }
        val y = if (h.exists()) oku(h) else emptyList()
        val var_ = y.map { it.take(5) }.toHashSet()
        val yeni = oku(f).mapNotNull { p -> if (p.size < 7) return@mapNotNull null
            val i = p[3].toIntOrNull()?.let(e::isi) ?: return@mapNotNull null; val a = p[4].toIntOrNull()?.let(e::yer) ?: return@mapNotNull null
            p.toMutableList().also { it[3] = "$i"; it[4] = "$a" } }.filter { it.take(5) !in var_ }
        if (yeni.isEmpty()) return
        sar(h, (y + yeni).sortedBy { it.getOrNull(2)?.toLongOrNull() ?: 0L }.joinToString("\n") { it.joinToString(" ") }.toByteArray())
    }

    /** Öğrencinin ham kaydı. Adı tür, bitiş saati, iş ve açıdır; aynı adlı kayıt aynı kayıttır. */
    private fun kayit(p: List<String>, f: File, k: File, e: KimlikEsleme, s: BirlesimSonucu) {
        val (_, tur, z, isi, yer) = p
        val i = e.isi(isi.toInt()) ?: return; val y = e.yer(yer.toInt()) ?: return
        val h = File(k, "o/${tur}_${z}_${i}_$y")
        if (h.exists()) return
        if (i == isi.toInt() && y == yer.toInt()) kopyala(f, h)
        else {
            // Başlık: sürüm, algı sürümü, ölçü sayısı, iş, açı. Çevrilen kayıt yeniden okunarak denetlenir.
            val r = Saglama.al(ic(f)!!)!!.copyOf()
            val b = java.nio.ByteBuffer.wrap(r)
            require(b.getInt(12) == isi.toInt() && b.getInt(16) == yer.toInt()) { "kayıt başlığı tanınmadı" }
            b.putInt(12, i); b.putInt(16, y)
            val m = Saglama.koy(r)
            val q = OgrenciKaydi.oku(m); require(q != null && q.isi == i && q.yer == y) { "kayıt çevrilemedi" }
            sar(h, m)
        }
        s.eklenen++
    }

    // ---- Akışlar ----

    private val AKIS = Regex("([asym])_(\\d+)_(\\d+)")
    /** Bundan büyük akış birleştirilirken belleğe sığmayabilir. */
    private const val EN_BUYUK_AKIS = 48L shl 20

    private fun ileri(ad: String, f: File, k: File, e: KimlikEsleme, s: BirlesimSonucu, baska: () -> Unit) {
        if (ad == "yarim") return
        val p = AKIS.matchEntire(ad)?.groupValues ?: return baska()
        val i = e.isi(p[2].toInt()) ?: return; val y = e.yer(p[3].toInt()) ?: return
        val h = File(k, "${p[1]}_${i}_$y")
        if (!h.exists()) { kopyala(f, h); s.eklenen++; if (p[1] != "m") s.ogrenecek = true; return }
        if (p[1] == "m" || ayniIcerik(h, f)) return
        if (h.length() > EN_BUYUK_AKIS || f.length() > EN_BUYUK_AKIS) { s.atlanan.add("büyük akış"); return }
        val eski = Akis.oku(h.readBytes()); val yeni = Akis.oku(f.readBytes())
        if (eski == null || yeni == null) { s.atlanan.add("okunamayan akış"); return }
        akisBirlestir(eski, yeni)?.let { yaz(h, it.yaz()); s.eklenen++; s.ogrenecek = true }
    }

    /** Bu kadar satır aynıysa (2 sn) aynı yaşanmış andır. */
    private const val ORTUSME = 10

    /**
     * Dosyadaki akışın eldekinde olmayan bölümleri, eldekinin ÖNÜNE eklenir: sınır aşılınca baştan atılan, sonradan gelendir.
     * Satırlarda saat yoktur; aynılık içerikten anlaşılır. null: eklenecek yeni satır yok.
     */
    fun akisBirlestir(eldeki: Akis, dosya: Akis): Akis? {
        fun satir(a: Akis, i: Int): Long { var h = 1125899906842597L
            for (k in 0 until Akis.KANAL) { val v = a[i, k]; h = (h xor (if (v.isNaN()) Long.MIN_VALUE else Math.round(v * 1000).toLong())) * 1099511628211L }
            return h }
        fun bolumler(a: Akis): List<IntRange> { val l = ArrayList<IntRange>(); var b = 0
            while (b < a.n) { var s = a.kopuk.nextSetBit(b + 1); if (s < 0 || s > a.n) s = a.n; l.add(b until s); b = s }
            return l }
        val es = LongArray(eldeki.n) { satir(eldeki, it) }; val ds = LongArray(dosya.n) { satir(dosya, it) }
        fun pencere(h: LongArray, i: Int): Long { var x = 7L; for (j in i until i + ORTUSME) x = (x xor h[j]) * 1099511628211L; return x }
        val var_ = HashSet<Long>(); val kisa = ArrayList<IntRange>(); val tek = HashMap<Long, ArrayList<Int>>()
        for (b in bolumler(eldeki)) { if (b.count() < ORTUSME) kisa.add(b) else for (i in b.first..b.last - ORTUSME + 1) var_.add(pencere(es, i)) }
        for (i in es.indices) tek.getOrPut(es[i]) { ArrayList(1) }.let { if (it.size < 64) it.add(i) }
        val ortulu = java.util.BitSet(dosya.n)
        for (b in bolumler(dosya)) {
            if (b.count() >= ORTUSME) for (i in b.first..b.last - ORTUSME + 1) { if (pencere(ds, i) in var_) ortulu.set(i, i + ORTUSME) }
            // Kısa bölüm eldekinin içinde bir yerde bütünüyle duruyor mu.
            else if (tek[ds[b.first]].orEmpty().any { j -> j + b.count() <= es.size && (0 until b.count()).all { es[j + it] == ds[b.first + it] } }) ortulu.set(b.first, b.last + 1)
        }
        // Eldekinde kısa duran parçalar (daha önce eklenmiş artıklar) dosyada bir daha eklenmez.
        if (kisa.isNotEmpty()) {
            val yeri = HashMap<Long, ArrayList<Int>>(); for (i in ds.indices) yeri.getOrPut(ds[i]) { ArrayList(1) }.add(i)
            for (b in kisa) for (j in yeri[es[b.first]].orEmpty()) if (j + b.count() <= ds.size && (0 until b.count()).all { ds[j + it] == es[b.first + it] }) ortulu.set(j, j + b.count())
        }
        if (ortulu.cardinality() == dosya.n) return null
        val r = Akis(); val v = FloatArray(Akis.KANAL); var ao: Akis? = null; var so = -1
        fun al(a: Akis, b: Int, s: Int) {
            val u = r.n
            for (i in b until s) {
                // Birleşen kayıtlarda her eğitim kendi oturumu olarak kalır.
                val o = a.oturum(i); if (a !== ao || o.sira != so) { r.oturumBasla(o.an, o.tam, o.gosteri); ao = a; so = o.sira }
                for (k in 0 until Akis.KANAL) v[k] = a[i, k]; r.ekle(v, i == b || a.kopuk[i])
            }
            for (q in a.araliklar) { val x = maxOf(q.b, b); val y = minOf(q.s, s); if (x < y) r.araliklar.add(Akis.Aralik(x - b + u, y - b + u, q.dagilma, q.ad, q.etiketli)) }
        }
        var i = ortulu.nextClearBit(0)
        while (i < dosya.n) { val s = ortulu.nextSetBit(i).let { if (it < 0) dosya.n else it }; al(dosya, i, s); i = ortulu.nextClearBit(s) }
        al(eldeki, 0, eldeki.n)
        return r
    }

    // ---- Ortamlar ----

    /** İmzası yakın ortam aynı ortamdır. Dönüş: yazılacak "ortam" dosyasının içi (değişmediyse null) ve numara karşılıkları. */
    fun ortamBirlestir(eldeki: ByteArray?, dosya: ByteArray?): Pair<ByteArray?, Map<Int, Int>> {
        val d = Ortamlar(); if (dosya == null || !d.oku(dosya)) return null to emptyMap()
        val y = Ortamlar(); if (eldeki != null && !y.oku(eldeki)) return null to emptyMap()
        val es = HashMap<Int, Int>(); var degisti = false
        for (o in d.liste.sortedBy { it.id }) {
            val aday = y.liste.filter { it.id !in es.values && OrtamImzasi.uzaklik(it.imza, o.imza) <= Ortamlar.AYNI }
            val c = aday.firstOrNull { it.id == o.id } ?: aday.minByOrNull { OrtamImzasi.uzaklik(it.imza, o.imza) }
            if (c != null) { es[o.id] = c.id; continue }
            if (y.liste.size >= Ortamlar.EN_COK) continue
            val ust = y.liste.maxOfOrNull { it.id } ?: 0; val no = if (o.id > ust) o.id else ust + 1
            y.liste.add(Ortam(no, if (o.ad == "Ortam ${o.id}") "Ortam $no" else o.ad, o.imza, o.n, o.ilk, o.son, o.sure).also { it.ornek.addAll(o.ornek); it.gorulen = o.gorulen })
            es[o.id] = no; degisti = true
        }
        return (if (degisti) y.yaz() else null) to es
    }

    // ---- Kalıcı eğitim (iş, açı) ----

    /** Kalıcı eğitim metninde alan numaraları: blok satırının ilk bölümündeki ikinci sayı. Satırın gerisine dokunulmaz. */
    fun alanCevir(m: String, alan: Map<Int, Int>): String = if (alan.all { it.key == it.value }) m else
        m.split('\n').mapIndexed { n, s -> if (n < 2 || s.startsWith("kare ") || s.startsWith("ileri ")) s else {
            val p = s.split('|', limit = 2); val b = p[0].split(' ').toMutableList()
            val yeni = b.getOrNull(1)?.toIntOrNull()?.let { alan[it] }
            if (yeni == null || p.size < 2) s else { b[1] = "$yeni"; b.joinToString(" ") + "|" + p[1] } } }.joinToString("\n")

    /**
     * Dosyadaki kalıcı eğitimin eldekinde olmayan örnekleri eklenir. Çelişende ve yeri dolu türde eldeki kalır.
     * Dönüş: yazılacak metin; değişmediyse ya da eldeki okunamıyorsa null. eldeki null ise dosyadaki alınır.
     */
    fun hafizaBirlestir(eldeki: String?, dosya: String, alan: Map<Int, Int>): String? {
        val m = alanCevir(dosya, alan); val d = Hafiza.oku(m) ?: return null
        if (eldeki == null) return m
        val y = Hafiza.oku(eldeki) ?: return null
        fun kimlik(b: Blok) = b.yaz().split('|').let { p -> p[0].split(' ').take(2).joinToString(" ") + "|" + p.drop(1).joinToString("|") }
        fun celisir(a: Blok, b: Blok) = (0..1).any { u -> val p = a.harita(u); val q = b.harita(u); p != null && q != null && p.benzerlik(q) > 0.5f }
        val var_ = y.bloklar.map(::kimlik).toHashSet(); var degisti = false
        // Hafiza.ekle kullanılmaz: o, çelişen ya da taşan eski örneği siler; birleştirmede eldeki hiçbir örnek gitmez.
        for (b in d.bloklar) {
            if (!var_.add(kimlik(b))) continue
            val ayniTur = y.bloklar.filter { it.tur == b.tur }
            val gec = when (b.tur) {
                Blok.Tur.CALISMA -> ayniTur.any { Hafiza.benzerlik(it, b) >= Hafiza.AYNI }
                Blok.Tur.ONAY -> ayniTur.size >= 6 || y.bloklar.any { it.tur == Blok.Tur.KOTU && celisir(it, b) }
                Blok.Tur.OLCUM -> ayniTur.size >= 4
                Blok.Tur.KOTU -> ayniTur.size >= 10 || ayniTur.any { Hafiza.benzerlik(it, b) >= Hafiza.AYNI } || y.bloklar.any { it.tur == Blok.Tur.ONAY && celisir(it, b) }
                else -> false
            }
            if (gec) continue
            y.bloklar.add(b.kopya()); degisti = true
        }
        // Fotoğraflar kendi dosyalarındadır; metinde ancak dosyası yazılamamış olanlar kalır.
        if (d.fotoYuklu && y.fotolar.katil(d.fotolar) > 0) degisti = true
        fun durusKimligi(q: Durus) = listOf(q.yerX, q.yerY, q.boyut, q.govde).map { it.toRawBits() }
        for (q in d.duruslar) if (y.duruslar.size < 12 && y.duruslar.none { durusKimligi(it) == durusKimligi(q) || it.uzaklik(q.yerX, q.yerY, q.boyut, q.govde) < 1f }) { y.duruslar.add(q); degisti = true }
        if (y.egim == null && d.egim != null) { y.egim = d.egim; degisti = true }
        if (y.ileriOzet == null && d.ileriOzet != null) { y.ileriOzet = d.ileriOzet; degisti = true }
        // Aynı içerik aynı eğitimdir: sonucu, elde yoksa gelir.
        for (r in d.egitimSonuclari) if (y.egitimSonuclari.none { it.iz == r.iz && it.n == r.n }) { y.egitimSonucuKoy(r); degisti = true }
        if (!degisti) return null
        y.kareAyari = null
        return y.yaz()
    }

    // ---- Dosya ----

    /** Yazarken kapanırsa eski dosya bozulmadan kalır. */
    private fun yaz(f: File, m: ByteArray) {
        f.parentFile?.mkdirs(); val g = File(f.path + ".yeni"); g.writeBytes(m)
        if (!g.renameTo(f)) { f.delete(); if (!g.renameTo(f)) throw IOException("yazılamadı: $f") }
    }
    private fun kopyala(a: File, b: File) { b.parentFile?.mkdirs(); a.copyTo(b, overwrite = true); b.setLastModified(a.lastModified()) }
    private fun ayniIcerik(a: File, b: File): Boolean {
        if (a.length() != b.length()) return false
        a.inputStream().buffered().use { x -> b.inputStream().buffered().use { y -> while (true) { val p = x.read(); if (p != y.read()) return false; if (p < 0) return true } } }
    }
}

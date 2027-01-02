package veri

import com.tarikbulbul.cinar.cekirdek.Ad
import com.tarikbulbul.cinar.cekirdek.AgEgitimi
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Ani
import com.tarikbulbul.cinar.cekirdek.Baz
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.Hece
import com.tarikbulbul.cinar.cekirdek.Yonerge
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

enum class Bolum(val ad: String) { ELEME("eleme"), DOGRULAMA("dogrulama"), KILITLI("kilitli") }

/** Sürekli bir kayıt. [akis] yöntemin gördüğüdür; [gercek], [tur] ve [isaret] yalnız ölçüm ve teşhis içindir, eğitime verilmez. */
class Kayit internal constructor(private val h: Ham) {
    /** İlk satırın anı, ms. */ val z: Long get() = h.z
    val gun: Int get() = h.gun; /** Kameranın yeri: 1-3 eğitimde görülen, 4 yalnız sınamada. */ val aci: Int get() = h.aci; val n: Int get() = h.n
    /** 0 odak, 1 dağılma, 2 masada değil (sayılmaz). */ fun gercek(i: Int) = h.gercek[i].toInt()
    fun tur(i: Int): Tur = Tur.entries[h.tur[i].toInt()]
    fun isaret(i: Int) = h.isaret[i].toInt()
    fun satir(i: Int) = FloatArray(Akis.KANAL) { k -> h.v[i * Akis.KANAL + k].let { if (it == Ham.BOS) Float.NaN else it / 100f } }
    fun satirlar(b: Int = 0, s: Int = n) = List(s - b) { satir(b + it) }
    fun kopuk(i: Int) = java.util.Arrays.binarySearch(h.kopuk, i) >= 0
    /** Uygulamanın akışı. Her çağrıda yenisidir, değiştirilebilir. */
    fun akis(b: Int = 0, s: Int = n) = Akis().also { a -> for (i in b until s) a.ekle(satir(i), i == b || kopuk(i)) }
    /** Aralığın dağılarak geçen payı. */
    fun pay(b: Int, s: Int) = CanliKisi.pay(h.gercek, b, s)
    /** 24 saniyelik pencerenin gerçeği: en az onda dokuzu tek hâlse o, değilse null. */
    fun gercekPencere(b: Int, uzunluk: Int = Akis.PENCERE): Boolean? { for (i in b until b + uzunluk) if (h.gercek[i] == 2.toByte()) return null; val p = pay(b, b + uzunluk); return if (p >= 0.9f) true else if (p <= 0.1f) false else null }
}

/** Bir yönerge bölümü: [b, s). İlk üç saniye alınmamıştır. */
class YonergeBolumu(val b: Int, val s: Int, val dagilma: Boolean, /** Numara, ilk ve son satır. */ val adimlar: List<IntArray>,
    /** Gerçekte ne oldu. Yöntemlere verilmez. */ val uyum: CanliKisi.Gordu,
    /** Kullanıcının "gördün mü" ve "ne yapıyordun" yanıtları: sorulsa verecekleri. Örnek sırada sorulanlar [soruldu]. */ val gordu: CanliKisi.Gordu, val soz: Int, val soruldu: Boolean) {
    /** Yönergesinden ve kullanıcının dediğinden çıkan etiket. sor: yanıtlar kullanılsın mı. null: atılır. */
    fun etiket(sor: Boolean = soruldu): Boolean? = if (!sor || gordu != CanliKisi.Gordu.GORMEDI) dagilma else when (soz) { Etiket.ODAK -> false; Etiket.DAGILMA -> true; else -> null }
}
/** Yönergesiz bir anın sorusu ve yanıtı. */
class Soru(val b: Int, val s: Int, val yanit: Int)

class SerbestKaydi internal constructor(val kayit: Kayit, val bolumler: List<YonergeBolumu>, val sorular: List<Soru>) {
    /** Eğitime giden veri, Serbest.veri() biçiminde: etiketli bölümler arka arkaya, dağılma bölümleri tek aralık. */
    fun veri(sor: Boolean? = null): Akis { val a = Akis()
        for (q in bolumler) { val d = q.etiket(sor ?: q.soruldu) ?: continue; val b = if ((sor ?: q.soruldu) && q.gordu == CanliKisi.Gordu.GEC) (q.b + q.s) / 2 else q.b; if (q.s - b < Akis.PENCERE) continue
            val o = a.n; for (i in b until q.s) a.ekle(kayit.satir(i), i == b || kayit.kopuk(i)); if (d) a.araliklar.add(Akis.Aralik(o, a.n, true, Ad.ADIM, false)) }
        return a }
    /** Yönergesiz anların yanıtları, birer dakika: Serbest.yanitVerisi() biçiminde. */
    fun yanitVerisi(): Akis { val a = Akis()
        for (q in sorular) { if (q.yanit == Etiket.KISMEN) continue; var x = q.b; while (x > 0 && x > q.b - 180 && !kayit.kopuk(x)) x--; val o = a.n; for (i in x until q.s) a.ekle(kayit.satir(i), i == x); val d = q.yanit == Etiket.DAGILMA
            a.araliklar.add(Akis.Aralik(o, a.n, d, if (d) Ad.DAGILMA else Ad.ADSIZ, true)) }
        return a }
}

/** Yanıt anı ya da etiketsiz pencere: 3 dakika, yanıt son ana aittir. */
class Pencere internal constructor(val kayit: Kayit, val tip: Tip, /** Etiket numarası; etiketsizde Etiket.YOK. */ val yanit: Int) {
    enum class Tip { RASTGELE, SECILI, ETIKETSIZ }
    /** Son 24 saniyenin gerçeği. Yalnız ölçümde. */
    val gercek: Boolean get() = kayit.pay(kayit.n - Akis.PENCERE, kayit.n) > 0.5f
    /** Yanıtın anı. */ val z: Long get() = kayit.z + kayit.n * Akis.ADIM
    /** Derin ağın anıları: Bellek.ekle gibi sondan başa, yarı yarıya örtüşen. */
    fun anilar(isi: Int = 1, enCok: Int = 4): List<Ani> { val l = ArrayList<Ani>(); val a = kayit.akis(); var s = kayit.n; while (s >= Akis.PENCERE && l.size < enCok) { l.add(Ani(z, isi, kayit.aci, yanit, z, tip == Tip.SECILI, Ani.sikistir(a.pencere(s - Akis.PENCERE)))); s -= Akis.PENCERE / 2 }; return l }
    /** 4 saniyelik ham heceler, 45 tane. */
    fun heceler() = List(kayit.n / Hece.SATIR) { Hece.kur(kayit.satirlar(it * Hece.SATIR, (it + 1) * Hece.SATIR)) }
    fun dizi(baz: Baz?): Dizi = Dizi(z, z / Uret.GUN, Etiket.hedef(yanit), 1f, if (tip == Tip.SECILI) Dizi.SECILI else Dizi.YANIT, heceler().map { Hece.olcekle(it, baz, null) })
}
class Gun(val gun: Int, val aci: Int, val pencereler: List<Pencere>) {
    val yanitlar get() = pencereler.filter { it.tip != Pencere.Tip.ETIKETSIZ }
    /** O günün olağanı, bütün pencerelerinden. */
    val baz: Baz? by lazy { Baz.kur(pencereler.flatMap { it.heceler() }) }
}

class VeriKisisi internal constructor(val no: Int, val bolum: Bolum, /** Üreticinin ayarları. Yalnız teşhis. */ val insan: Insan,
    /** Üç açıda birer saat, örnek istek sırasıyla. Programın kendi düzeni için [canli]. */ val serbest: List<SerbestKaydi>,
    val ileri: Kayit, /** Dağılma adımları: yönerge numarası, ilk ve son satır. */ val ileriAdimlar: List<IntArray>,
    /** 14 gün olağan kullanım. */ val gunler: List<Gun>, /** Görülmemiş 3 gün (açı 1-3) ve görülmemiş açı (4), 30'ar dakika. */ val sinama: List<Kayit>) {
    val ad get() = "${bolum.ad}_%02d".format(no); val zorluk get() = insan.zorluk; val gosteri get() = insan.gosteri
    /** Kişinin çalışma yeri haritası, Davranis.egit ve Akis.haritala için. */
    val harita get() = Akim.harita
    /** Canlı serbest eğitim. Aynı açı, gün ve tohum aynı kişiyi verir. */
    fun canli(aci: Int = 1, gun: Int = aci - 1, tohum: Long = 0, gormez: Float = 0.12f, gec: Float = 0.12f) = CanliKisi(insan, Aci(insan.tohum, aci), gun, 1_000 + tohum, gormez, gec)
    /** O günün etiketsiz anlarından daha çoğu: 2,5 saate yayılmış 3'er dakikalık pencereler. Dosyada durmaz, aynı günün aynı hâlleriyle üretilir. */
    fun ekEtiketsiz(g: Gun, adet: Int = 10): List<Pencere> = Uret.etiketsiz(insan, g.gun, g.aci, adet).map { Pencere(Kayit(it), Pencere.Tip.ETIKETSIZ, Etiket.YOK) }
    fun ileriAkis(): Akis = ileri.akis().also { a -> ileriAdimlar.forEachIndexed { i, q -> a.araliklar.add(Akis.Aralik(q[1], q[2], true, Ad.ADIM + i, false)) } }
    val yanitlar get() = gunler.flatMap { it.yanitlar }

    /** Denetim: aynı veri, bozulmuş etiket. Sınama değişmez. */
    fun denetim(d: Denetim): VeriKisisi { val z = Zar(Zar.tohum(insan.tohum, 30, d.ordinal.toLong()))
        fun ters(y: Int) = when (y) { Etiket.ODAK -> Etiket.DAGILMA; Etiket.DAGILMA -> Etiket.ODAK; else -> y }
        fun bol(q: YonergeBolumu, dag: Boolean) = YonergeBolumu(q.b, q.s, dag, q.adimlar, q.uyum, CanliKisi.Gordu.GORDU, if (dag) Etiket.DAGILMA else Etiket.ODAK, q.soruldu)
        val pay = yanitlar.count { it.yanit == Etiket.DAGILMA }.toFloat() / yanitlar.size
        fun kur(b: (YonergeBolumu) -> YonergeBolumu?, y: (Int) -> Int?) = VeriKisisi(no, bolum, insan, serbest.map { s -> SerbestKaydi(s.kayit, s.bolumler.mapNotNull(b), s.sorular.mapNotNull { q -> y(q.yanit)?.let { Soru(q.b, q.s, it) } }) }, ileri, ileriAdimlar,
            gunler.map { g -> Gun(g.gun, g.aci, g.pencereler.map { p -> if (p.tip == Pencere.Tip.ETIKETSIZ) p else y(p.yanit).let { Pencere(p.kayit, if (it == null) Pencere.Tip.ETIKETSIZ else p.tip, it ?: Etiket.YOK) } }) }, sinama)
        return when (d) {
            Denetim.YOK -> this
            Denetim.YANLIS_UYUM -> kur({ q -> if (z.olur(0.3f)) bol(q, !q.dagilma) else q }, { y -> if (z.olur(0.3f)) ters(y) else y })
            Denetim.RASTGELE -> kur({ q -> bol(q, z.olur(0.5f)) }, { y -> if (y == Etiket.KISMEN) y else if (z.olur(pay)) Etiket.DAGILMA else Etiket.ODAK })
            Denetim.AZ_DAGILMA -> kur({ q -> if (!q.dagilma || z.olur(0.15f)) q else null }, { y -> if (y != Etiket.DAGILMA || z.olur(0.15f)) y else null })
        } }
}
/** %30 yanlış etiket (yönerge ve yanıt), davranıştan bağımsız etiket, dağılma örneklerinin yalnız %15'i. */
enum class Denetim { YOK, YANLIS_UYUM, RASTGELE, AZ_DAGILMA }

/** Donmuş depo. Yer: -Ddepo=... ya da CINAR_DEPO. */
object Depo {
    const val SURUM = 1
    val yer: File get() = File(System.getProperty("depo") ?: System.getenv("CINAR_DEPO") ?: error("Deponun yeri verilmedi: -Ddepo=<klasör>"))
    private val say = mapOf(Bolum.ELEME to 6, Bolum.DOGRULAMA to 12, Bolum.KILITLI to 12)
    fun adet(b: Bolum) = say[b]!!
    private fun dosya(b: Bolum, no: Int) = File(yer, "${b.ad}_%02d.cvr".format(no))

    /** Eleme ve doğrulama kişileri. */
    fun kisiler(b: Bolum, ilk: Int = adet(b)): List<VeriKisisi> { require(b != Bolum.KILITLI) { "Kilitli bölüm yalnız son sınamada, Depo.kilitli(kim, aday) ile açılır" }; return (1..ilk).map { kisi(b, it) } }
    fun kisi(b: Bolum, no: Int): VeriKisisi { require(b != Bolum.KILITLI) { "Kilitli bölüm: Depo.kilitli(kim, aday)" }; return oku(dosya(b, no).readBytes()) }
    /** Son sınama. Her açılış depodaki KILITLI_GUNLUK.tsv dosyasına yazılır: ne zaman, kim, hangi aday. */
    fun kilitli(kim: String, aday: String): List<VeriKisisi> { require(kim.isNotBlank() && aday.isNotBlank())
        File(yer, "KILITLI_GUNLUK.tsv").appendText("${java.time.Instant.now()}\t${kim.replace('\t', ' ')}\t${aday.replace(Regex("\\s+"), " ")}\n"); return (1..adet(Bolum.KILITLI)).map { oku(dosya(Bolum.KILITLI, it).readBytes()) } }

    // ---- Dosya: sıkıştırılmış, kanal kanal farklar ----

    private class Cikis { val b = ByteArrayOutputStream(); val c = DataOutputStream(b)
        fun s(x: Int) { var u = (x shl 1) xor (x shr 31); while (u and 0x7f.inv() != 0) { c.writeByte(u and 0x7f or 0x80); u = u ushr 7 }; c.writeByte(u) }
        /** Yinelenen değerler: değer ve kaç kez. */
        fun dizi(a: ByteArray) { var i = 0; while (i < a.size) { var j = i; while (j < a.size && a[j] == a[i]) j++; s(a[i].toInt()); s(j - i); i = j } }
        fun ham(h: Ham) { c.writeLong(h.z); s(h.gun); s(h.aci); s(h.n); s(h.kopuk.size); h.kopuk.forEach(::s); dizi(h.gercek); dizi(h.tur); dizi(h.isaret)
            // Eksikler ayrı yazılır; 17. ölçü okunurken haritadan yeniden çıkar.
            for (k in 0 until Ham.KANAL) if (k != 17) { dizi(ByteArray(h.n) { if (h.v[it * Ham.KANAL + k] == Ham.BOS) 1 else 0 }); var o = 0; for (i in 0 until h.n) { val x = h.v[i * Ham.KANAL + k]; if (x != Ham.BOS) { s(x - o); o = x.toInt() } } } } }
    private class Giris(m: ByteArray) { val c = DataInputStream(ByteArrayInputStream(m))
        fun s(): Int { var u = 0; var k = 0; while (true) { val x = c.readUnsignedByte(); u = u or (x and 0x7f shl k); if (x < 0x80) break; k += 7 }; return (u ushr 1) xor -(u and 1) }
        fun dizi(n: Int) = ByteArray(n).also { a -> var i = 0; while (i < n) { val x = s().toByte(); val k = s(); a.fill(x, i, i + k); i += k } }
        fun ham(): Ham { val z = c.readLong(); val g = s(); val a = s(); val n = s(); val kop = IntArray(s()) { s() }; val ger = dizi(n); val tur = dizi(n); val isa = dizi(n); val v = ShortArray(n * Ham.KANAL)
            for (k in 0 until Ham.KANAL) if (k != 17) { val y = dizi(n); var o = 0; for (i in 0 until n) v[i * Ham.KANAL + k] = if (y[i] == 1.toByte()) Ham.BOS else { o += s(); o.toShort() } }
            val q = FloatArray(Ham.KANAL); for (i in 0 until n) { val o = i * Ham.KANAL; for (k in intArrayOf(0, 1, 2, 3, 8)) q[k] = v[o + k].let { if (it == Ham.BOS) Float.NaN else it / 100f }; Akim.disari(q); v[o + 17] = if (q[17].isNaN()) Ham.BOS else (q[17] * 100).toInt().toShort() }
            return Ham(z, g, a, n, v, ger, tur, isa, kop) } }

    /** Sıkıştırılmamış içerik. SHA-256 bunun üstündendir: sıkıştırma kitaplığının sürümü sonucu değiştirmez. */
    fun icerik(k: HamKisi): ByteArray { val o = Cikis(); o.c.writeInt(0x43565231); o.s(SURUM); o.s(k.no); o.s(k.bolum); o.c.writeLong(k.insan.tohum); o.s(k.insan.zorluk); o.s(k.insan.gosteri)
        o.s(k.serbest.size); for (q in k.serbest) { o.ham(q.k); o.s(q.bolumler.size); for (b in q.bolumler) { o.s(b.b); o.s(b.s); o.s(b.uyum); o.s(b.gordu); o.s(b.ne); o.s(if (b.soruldu) 1 else 0); o.s(b.adimlar.size); b.adimlar.forEach { it.forEach(o::s) } }; o.s(q.sorular.size); for (x in q.sorular) { o.s(x.b); o.s(x.s); o.s(x.yanit) } }
        o.ham(k.ileri); o.s(k.ileriAdim.size); k.ileriAdim.forEach { it.forEach(o::s) }
        o.s(k.gunler.size); for ((g, a, l) in k.gunler) { o.s(g); o.s(a); o.s(l.size); for (p in l) { o.s(p.tip); o.s(p.yanit); o.ham(p.k) } }
        o.s(k.sinama.size); k.sinama.forEach(o::ham); o.c.flush(); return o.b.toByteArray() }
    fun sikistir(m: ByteArray): ByteArray { val b = ByteArrayOutputStream(); DeflaterOutputStream(b, Deflater(6), 1 shl 16).use { it.write(m) }; return b.toByteArray() }
    fun ac(m: ByteArray): ByteArray = InflaterInputStream(ByteArrayInputStream(m), java.util.zip.Inflater(), 1 shl 16).use { it.readBytes() }
    private fun oku(m: ByteArray): VeriKisisi = coz(ac(m))
    /** İçerikten kişi. Kilitli dosyayı bununla açma: [kilitli]. */
    internal fun coz(m: ByteArray): VeriKisisi { val g = Giris(m); require(g.c.readInt() == 0x43565231 && g.s() == SURUM) { "Deponun sürümü başka, yeniden kur" }
        val no = g.s(); val b = Bolum.entries[g.s()]; val i = Insan(g.c.readLong(), g.s(), g.s());
        fun uc() = IntArray(3) { g.s() }
        val dag = Yonerge.HEPSI.filter { it.dagilma }.map { it.no }.toSet()
        val se = List(g.s()) { val k = Kayit(g.ham()); SerbestKaydi(k, List(g.s()) { val x = g.s(); val s = g.s(); val u = g.s(); val o = g.s(); val ne = g.s(); val so = g.s() == 1; val a = List(g.s()) { uc() }; YonergeBolumu(x, s, a[0][0] in dag, a, CanliKisi.Gordu.entries[u], CanliKisi.Gordu.entries[o], ne, so) }, List(g.s()) { Soru(g.s(), g.s(), g.s()) }) }
        val il = Kayit(g.ham()); val ia = List(g.s()) { uc() }
        val gu = List(g.s()) { val x = g.s(); val a = g.s(); Gun(x, a, List(g.s()) { val t = g.s(); val y = g.s(); Pencere(Kayit(g.ham()), Pencere.Tip.entries[t], y) }) }
        return VeriKisisi(no, b, i, se, il, ia, gu, List(g.s()) { Kayit(g.ham()) }) }
}

/** Yöntemlerin eğitim girişleri, tek satırda. */
fun VeriKisisi.hareketKayitlari(): List<Davranis.Kayit> = listOf(Davranis.Kayit(ileriAkis())) + serbest.flatMap { listOf(Davranis.Kayit(it.veri()), Davranis.Kayit(it.yanitVerisi(), 3)) }.filter { it.akis.n > 0 }
fun VeriKisisi.agKayitlari(isi: Int = 1): List<AgEgitimi.Kayit> = listOf(AgEgitimi.Kayit(isi, ileri.aci, ileriAkis(), ileri.z)) + serbest.map { AgEgitimi.Kayit(isi, it.kayit.aci, it.veri(), it.kayit.z) }

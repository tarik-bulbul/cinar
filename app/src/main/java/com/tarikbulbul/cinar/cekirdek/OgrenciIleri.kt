package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * İleri eğitimin geniş kaydı: saniyede bir satır, yanında o saniyede akışın kaç satır olduğu. Bölüm bitince akışın etiketleri saniyelere
 * taşınır ve öğrenciye örnek olur. Soru açılınca akıştan geri alınan saniyeler buradan da çıkar. Görüntü içermez.
 */
class OgrenciIleri(val isi: Int, val yer: Int) {
    var kayit = OgrenciKaydi(isi, yer); private set
    /** Her saniyenin sonunda akıştaki satır sayısı. */
    private var son = IntArray(64)

    /** n: akışın o andaki satır sayısı. Akış ilerlemiyorsa (soru açık, hazırlık) saniye alınmaz. */
    fun ekle(s: Duyu.Satir, akis: List<FloatArray>, n: Int) { kirp(n); val k = kayit.n; if (n <= (if (k == 0) 0 else son[k - 1]) || k > 0 && s.z <= kayit.zaman(k - 1)) return
        kayit.ekle(s, akis); if (k == son.size) son = son.copyOf(k * 2); son[k] = n }
    /** Akış n satıra indi: sonrası çıkar. Yarım kalan eğitim sürdürülürken de çağrılır. */
    fun kirp(n: Int) { var k = kayit.n; while (k > 0 && son[k - 1] > n) k--; if (k < kayit.n) kayit = kayit.kesit(0, k) }
    /** Akışın i. satırının düştüğü saniye. */
    private fun saniye(i: Int): Int { var a = 0; var b = kayit.n; while (a < b) { val o = (a + b) / 2; if (son[o] <= i) a = o + 1 else b = o }; return a }

    /** Bir örnek: kaydın [b, s) saniyeleri, akışın [x, y) satırları. duzeltilen: kullanıcı bu anı kendisi adlandırdı. */
    class Parca(val b: Int, val s: Int, val x: Int, val y: Int, val p: Float, val agirlik: Float, val duzeltilen: Boolean)

    /**
     * Çalışma bölümü odak, dağılma bölümü dağılma gösterisidir: ikisinde de arada başka türlü durulmuş olabilir, ağırlıkları düşüktür.
     * Kullanıcının adlandırdığı an kendi sözüdür: tam ağırlık alır, gösteriden çıkarılır.
     */
    fun parcalar(a: Akis): List<Parca> { val l = ArrayList<Parca>(); val t = OgrenciGirisi.T; if (kayit.n < t) return l
        fun ekle(x: Int, y: Int, p: Float, w: Float, d: Boolean) { val s = min(kayit.n, saniye(y - 1) + 1); val b = saniye(x).let { if (d) max(0, min(it, s - t)) else it }; if (s - b >= t) l.add(Parca(b, s, x, y, p, w, d)) }
        val soz = a.araliklar.filter { it.etiketli && it.b < a.n }.sortedBy { it.b }; for (r in soz) ekle(r.b, min(r.s, a.n), if (r.dagilma || r.ad == Ad.DAGILMA) 1f else 0f, 1f, true)
        /** [x, y) içinden kullanıcının adlandırdığı anlar çıkınca kalan bölümler, en çok boy satırlık. */
        fun kalan(x: Int, y: Int, boy: Int, p: Float) { var o = x; for (r in soz + null) { val u = min(y, r?.b ?: y); while (o < u) { val e = min(u, o + boy); ekle(o, e, p, GOSTERI, false); o = e }; if (r != null) o = max(o, r.s); if (o >= y) return } }
        val adimlar = a.araliklar.filter { it.dagilma && !it.etiketli }.sortedBy { it.b }; var o = 0
        for (r in adimlar) { if (r.b > o) kalan(o, r.b, BOLUM, 1 - DAGILMA_P); kalan(r.b, min(r.s, a.n), BOLUM, DAGILMA_P); o = max(o, r.s) }; if (o < a.n) kalan(o, a.n, BOLUM, 1 - DAGILMA_P)
        return l.sortedBy { it.b } }

    fun yaz(): ByteArray = ByteArrayOutputStream().also { b -> val c = DataOutputStream(b); c.writeInt(kayit.n); for (i in 0 until kayit.n) c.writeInt(son[i]); c.write(kayit.yaz()) }.toByteArray()

    companion object {
        /** Gösterinin hedefi ve ağırlığı, serbest eğitimin yönergesindeki gibi. */
        const val DAGILMA_P = 0.92f; const val GOSTERI = 0.6f; /** Hareket modelinin çalışmaya benzettiği dağılma gösterisi. */ const val CELISEN = 0.3f
        private const val BOLUM = 600

        fun oku(m: ByteArray): OgrenciIleri? = try { val b = ByteBuffer.wrap(m); val n = b.getInt(); require(n in 0..m.size / 4); val s = IntArray(n) { b.getInt() }; val k = OgrenciKaydi.oku(m.copyOfRange(b.position(), m.size))
            if (k == null || k.n != n) null else OgrenciIleri(k.isi, k.yer).also { it.kayit = k; it.son = s.copyOf(max(64, n)) } } catch (e: RuntimeException) { null }

        /** Dağılma gösterisinin [x, y) satırlarında bakılan pencerelerin en az yarısı ayıklandıysa o bölüm çelişiyor. ilk: bölümün akış dosyasındaki ilk satırı. */
        fun celisir(p: Parca, ilk: Int, bakilan: Set<Int>, ayiklanan: Set<Int>): Boolean { if (p.duzeltilen || p.p < 0.5f) return false
            fun ic(s: Set<Int>) = s.count { it - ilk in p.x until p.y }
            val a = ic(ayiklanan); return a > 0 && a * 2 >= ic(bakilan) }
    }
}

/** Öğrencinin eğitim örneği: veri bellekten büyükse iki sınıf dengeli, yarısı en yeniler, kalanı bütün geçmişe eşit yayılmış. */
object OgrenciSecimi {
    /** l: eskiden yeniye. */
    fun <A> sec(l: List<A>, n: Int): List<A> { if (l.size <= n) return l; val y = n / 2; return Bellek.seyrek(l.subList(0, l.size - y), n - y) + l.subList(l.size - y, l.size) }
    fun <A> dengeli(l: List<A>, n: Int, dagilma: (A) -> Boolean): List<A> { if (l.size <= n) return l
        val (d, o) = l.partition(dagilma); val u = max(n / 2, n - o.size); val s = (sec(d, u)); val e = (s + sec(o, n - s.size)).toHashSet(); return l.filter { it in e } }
    /** Yanıt ve satır sınırları, uygulamanın kullanabildiği belleğe göre. En azı eski sabit sınırlardır. */
    fun yanit(bellek: Long): Int = (bellek / 280_000).coerceIn(600, 3_000).toInt()
    fun satir(bellek: Long): Int = (bellek / 5_500).coerceIn(40_000, 200_000).toInt()
}

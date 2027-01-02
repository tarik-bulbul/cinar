package com.tarikbulbul.cinar.cekirdek

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Davranışın sayı akışı: saniyede beş satır, satırda yirmi ölçü. Tek bir an değil, ne yapıldığı ve ne kadar sürdüğü
 * saklanır. İleri eğitimin tamamı bu biçimde kalır, algoritma gelişince aynı kayıtla yeniden eğitilebilir.
 * Görüntü içermez.
 */
class Akis {
    /** Aynı etiketi taşıyan aralık, satır numarasıyla: [b, s). ad: davranışın adı ya da dağılma adımı. */
    class Aralik(val b: Int, var s: Int, val dagilma: Boolean, val ad: Int, /** Kullanıcı mı söyledi. */ val etiketli: Boolean,
        /** Seyreltilmiş kayıtta: asıl kaydın kaçıncı dağılma adımıydı. Yoksa -1. */ val sira: Int = -1)

    /**
     * Bir eğitim oturumu, dosyada bir bölüm. b: ilk satırı; seyreltmede hiç satırı kalmadıysa sonrakininkiyle aynıdır. sira: kayıttaki sırası,
     * eskiler silinince değişmez. an: yapıldığı an, bilinmiyorsa 0. tam: içinde çalışma da dağılma da var. gosteri: çalışması yok, baştan sona
     * bilerek dağılma (dağılma örneği); yalnız öğretir: en az örneğe, sınava ve kapıya sayılmaz.
     */
    class Oturum(val b: Int, val sira: Int, val an: Long, val tam: Boolean = true, val gosteri: Boolean = false)

    var n = 0
        private set
    private var d = FloatArray(KANAL * 4096)
    /** Bu satırla öncekinin arası kopuk: masadan kalkıldı, hizalama yapıldı, soru soruldu. */
    val kopuk = java.util.BitSet()
    /** Dağılma bölümünün adımları ve kullanıcının adlandırdığı aralıklar. Hiçbirine girmeyen satır, adsız çalışmadır. */
    val araliklar = ArrayList<Aralik>()

    /** Seyreltilmiş kayıtta her satırın asıl kayıttaki yeri. Sınav bölümleri asıl yere göre ayrılır, kayıt büyüdükçe yer değiştirmez. */
    private var yer: IntArray? = null
    fun asil(i: Int) = yer?.getOrNull(i) ?: i
    /** Oturumlar, eskiden yeniye. Boşsa kayıt tek oturumdur. */
    val oturumlar = ArrayList<Oturum>()
    val oturumListesi: List<Oturum> get() = oturumlar.ifEmpty { listOf(TEK) }
    /** Satırın oturumu. */
    fun oturum(i: Int): Oturum { var a = 0; var b = oturumlar.size; while (a < b) { val o = (a + b) / 2; if (oturumlar[o].b <= i) a = o + 1 else b = o }; return if (a == 0) TEK else oturumlar[a - 1] }
    /** Bundan sonra eklenen satırlar yeni bir oturumundur. */
    fun oturumBasla(an: Long, tam: Boolean = true, gosteri: Boolean = false) { if (n > 0 && oturumlar.isEmpty()) oturumlar.add(TEK); oturumlar.add(Oturum(n, (oturumlar.lastOrNull()?.sira ?: -1) + 1, an, tam, gosteri)); kopuk.set(n) }
    /** Çalışması da olan bir oturum var. Yoksa ölçülerin olağan yeri bilinmez, kayıt başka açıya oturtulamaz. */
    val calismali: Boolean get() = oturumListesi.any { !it.gosteri }
    internal fun yerKoy(y: IntArray?) { yer = y }

    operator fun get(i: Int, k: Int) = d[i * KANAL + k]

    fun ekle(v: FloatArray, kopukMu: Boolean = false) {
        if ((n + 1) * KANAL > d.size) d = d.copyOf(d.size * 2)
        v.copyInto(d, n * KANAL)
        if (kopukMu) kopuk.set(n)
        n++
    }

    /** Son kopyadan beri silinen en baştaki satır. Kümeleme, silinen satırların ölçülerini yeniden çıkarır. */
    var enAz = Int.MAX_VALUE
        private set

    /** Son k satırı siler. Soru ekrana gelmeden önceki birkaç saniye için. */
    fun geriAl(k: Int) { val y = (n - k).coerceAtLeast(0); kopuk.clear(y, n + 1); n = y; enAz = minOf(enAz, y); araliklar.removeAll { it.b >= y }; araliklar.forEach { if (it.s > y) it.s = y }; oturumlar.removeAll { it.b >= y && it.b > 0 } }

    fun pencere(b: Int, uzunluk: Int = PENCERE): FloatArray = d.copyOfRange(b * KANAL, (b + uzunluk) * KANAL)

    /** Kopukluk içermeyen pencerelerin başları. */
    fun baslar(kaydirma: Int, bas: Int = 0, son: Int = n, uzunluk: Int = PENCERE): List<Int> {
        val l = ArrayList<Int>(); var i = bas
        while (i + uzunluk <= son) { val k = kopuk.nextSetBit(i + 1); if (k in (i + 1) until i + uzunluk) { i = k; continue }; l.add(i); i += kaydirma }
        return l
    }

    /** Pencerenin yarısından çoğunu kaplayan aralık. */
    fun aralik(b: Int, uzunluk: Int = PENCERE): Aralik? = araliklar.filter { minOf(it.s, b + uzunluk) - maxOf(it.b, b) > uzunluk / 2 }.maxByOrNull { if (it.etiketli) 1 else 0 }

    fun kopya() = Akis().also { a -> a.d = d.copyOf(maxOf(KANAL, n * KANAL)); a.n = n; a.kopuk.or(kopuk); a.yer = yer; a.oturumlar.addAll(oturumlar); for (r in araliklar) a.araliklar.add(Aralik(r.b, r.s, r.dagilma, r.ad, r.etiketli, r.sira)); a.enAz = enAz; enAz = Int.MAX_VALUE }

    /** "Çalışma yerinin dışı" bilgisini bugünkü haritaya göre yeniler. Harita sonradan büyümüş olabilir. */
    fun haritala(disarida: (goz: Boolean, x: Float, y: Float) -> Boolean) {
        for (i in 0 until n) { val o = i * KANAL; d[o + DISARI] = disHesapla(d, o, disarida) }
    }

    /** Bir ölçüyü baştan sona aynı miktarda kaydırır. Başka kamera açısının kaydını bu açıya oturtmak için. */
    fun kaydir(k: Int, u: Float, bas: Int = 0) { if (u != 0f) for (i in bas until n) d[i * KANAL + k] += u }

    /** Başka açıda alınmış bu kaydı ornek'in açısına oturtur. Hareketin biçimi açıdan bağımsızdır, yeri kaydırılır. */
    fun oturt(ornek: Akis): Akis { for (k in 0 until DISARI) { val u = ornek.ortanca(k) - ortanca(k); if (!u.isNaN()) kaydir(k, u) }; return this }

    /** Öteki kaydı sona ekler. */
    fun ekle(o: Akis) { val u = n; if (o.n > 0) { if (u > 0 && oturumlar.isEmpty()) oturumlar.add(TEK); var s = oturumlar.lastOrNull()?.sira ?: -1; for (q in o.oturumListesi) oturumlar.add(Oturum(u + q.b, ++s, q.an, q.tam, q.gosteri)) }; for (i in 0 until o.n) ekle(o.d.copyOfRange(i * KANAL, (i + 1) * KANAL), i == 0 || o.kopuk[i]); for (r in o.araliklar) araliklar.add(Aralik(r.b + u, r.s + u, r.dagilma, r.ad, r.etiketli)) }

    /** Baştan k satırı atar. */
    fun bastanAt(k: Int) { if (k <= 0) return; val o = kopya(); n = 0; kopuk.clear(); araliklar.clear(); oturumlar.clear(); for ((i, q) in o.oturumlar.withIndex()) if ((o.oturumlar.getOrNull(i + 1)?.b ?: o.n) > k) oturumlar.add(Oturum(maxOf(0, q.b - k), q.sira, q.an, q.tam, q.gosteri)); for (i in k until o.n) ekle(o.d.copyOfRange(i * KANAL, (i + 1) * KANAL), i == k || o.kopuk[i]); for (r in o.araliklar) if (r.s > k) araliklar.add(Aralik(maxOf(0, r.b - k), r.s - k, r.dagilma, r.ad, r.etiketli)) }
    /** Ölçünün çalışma sırasındaki ortancası. */
    fun ortanca(k: Int): Float { val l = ArrayList<Float>(); val dag = araliklar.filter { it.dagilma }; for (i in 0 until n step 5) { val v = d[i * KANAL + k]; if (!v.isNaN() && dag.none { i in it.b until it.s }) l.add(v) }; if (l.isEmpty()) return Float.NaN; l.sort(); return l[l.size / 2] }

    /** Her oturum ayrı bölüm olarak yazılır. an: anı bilinmeyen oturumun anı. */
    fun yaz(an: Long = 0L): ByteArray {
        val l = oturumListesi.let { q -> q.filterIndexed { i, o -> o.b < (q.getOrNull(i + 1)?.b ?: n) } }.ifEmpty { listOf(TEK) }; var beklenen = 0
        val bas = l.mapIndexed { i, o -> val son = i == l.lastIndex; val s = if (son) n else l[i + 1].b
            val kop = generateSequence(kopuk.nextSetBit(o.b)) { kopuk.nextSetBit(it + 1) }.takeWhile { it >= 0 && (son || it < s) }.map { it - o.b }.toList()
            val ar = araliklar.filter { (it.b >= o.b || it.s > o.b) && (son || it.b < s) }.map { Aralik(maxOf(it.b, o.b) - o.b, (if (son) it.s else minOf(it.s, s)) - o.b, it.dagilma, it.ad, it.etiketli) }
            AkisDosyasi.baslik(s - o.b, kop, ar, if (o.an != 0L) o.an else an, if (o.sira == beklenen) 0 else o.sira).also { beklenen = o.sira + 1 } }
        val b = ByteBuffer.allocate(bas.sumOf { it.size } + n * KANAL * 2).order(ByteOrder.LITTLE_ENDIAN)
        for ((i, o) in l.withIndex()) { b.put(bas[i]); for (j in o.b * KANAL until (if (i == l.lastIndex) n else l[i + 1].b) * KANAL) b.putShort(if (d[j].isNaN()) Short.MIN_VALUE else (d[j] * 1000).roundToInt().coerceIn(-32_767, 32_767).toShort()) }
        return b.array()
    }

    /** Kaydın izi: içeriği değiştiyse değişir. Büyük kayıtta satırların bir bölümüne bakılır. */
    fun iz(): Long { var h = 1125899906842597L; fun k(x: Long) { h = (h xor x) * 1099511628211L; h = h xor (h ushr 29) }
        k(n.toLong()); for (r in araliklar) { k(r.b * 1_000_003L + r.s); k(r.ad * 4L + (if (r.dagilma) 2 else 0) + (if (r.etiketli) 1 else 0)) }; for (o in oturumlar) { k(o.b * 1_000_003L + o.sira); k(o.an * 2 + (if (o.tam) 1 else 0)) }; k(kopuk.hashCode().toLong())
        val adim = (n / 4_000).coerceAtLeast(1); for (i in 0 until n step adim) { k(asil(i).toLong()); for (c in 0 until KANAL) k(d[i * KANAL + c].let { if (it.isNaN()) -1L else (it * 1000).roundToInt().toLong() }) }
        return h }

    companion object {
        const val ADIM = 200L
        const val KANAL = 20
        /** 24 saniye. */
        const val PENCERE = 120
        private val TEK = Oturum(0, 0, 0L)

        // Kanallar
        const val GX = 0; const val GY = 1; const val BX = 2; const val BY = 3; const val PX = 4; const val PY = 5; const val YAKIN = 6; const val GOVDE = 7; const val KAPAK = 8
        const val BOYUN = 9; const val EL = 12; const val BILEK = 13; const val DISARI = 17; const val TELEFON = 18; const val YOK = 19

        internal fun disHesapla(d: FloatArray, o: Int, disarida: (Boolean, Float, Float) -> Boolean): Float = when {
            // Göz görülüyor ama kapalı: kırpma anının bakışı ölçülmez.
            d[o + GX].isNaN() && !d[o + KAPAK].isNaN() -> Float.NaN
            !d[o + GX].isNaN() -> if (disarida(true, d[o + GX] * 10f, d[o + GY] * 10f)) 1f else 0f
            !d[o + BX].isNaN() -> if (disarida(false, d[o + BX] * 15f * Uzay.BAS_X, d[o + BY] * 15f * Uzay.BAS_Y)) 1f else 0f
            else -> Float.NaN
        }

        /** Art arda eklenmiş bölümlerin hepsi. Tek bölümlü eski dosya da budur. Yarım kalmış son bölüm yok sayılır. */
        fun oku(m: ByteArray): Akis? = AkisDosyasi.oku(ByteBuffer.wrap(m))
    }
}

/** Kare akışını beşte bir saniyelik düzenli satırlara çevirir. Eğitimde ve günlük kullanımda aynıdır. */
class AkisSuzgeci(private val satir: (FloatArray, Boolean) -> Unit) {
    private var son: FloatArray? = null; private var sonT = -1L; private var sira = -1L; private var kopuk = true

    fun kes() { son = null; sonT = -1; sira = -1; kopuk = true }

    /** kapali: göz o an kapalı sayılıyor mu. */
    fun kare(t: Long, b: Bakis?, kx: FloatArray, ky: FloatArray, vucut: FloatArray?, disarida: Boolean, telefon: Boolean, kapali: Boolean = false) {
        if (sira >= 0 && t - sira > 3_000) kes()
        if (b != null) { son = kur(b, kx, ky, vucut, disarida, telefon).also { if (kapali && b.gozVar) { it[Akis.GX] = Float.NaN; it[Akis.GY] = Float.NaN; it[Akis.DISARI] = Float.NaN } }; sonT = t }
        if (sira < 0) { if (b == null) return; sira = t }
        while (t - sira >= Akis.ADIM) {
            sira += Akis.ADIM
            // Yüz kısa süre kaçarsa son değer sürer, uzarsa satır "yüz yok" olur.
            val v = son?.takeIf { sira - sonT <= 700 } ?: FloatArray(Akis.KANAL) { Float.NaN }.also { it[Akis.YOK] = 1f; it[Akis.TELEFON] = if (telefon) 1f else 0f }
            satir(v, kopuk); kopuk = false
        }
    }

    private fun kur(b: Bakis, kx: FloatArray, ky: FloatArray, vucut: FloatArray?, disarida: Boolean, telefon: Boolean): FloatArray {
        val v = FloatArray(Akis.KANAL) { Float.NaN }
        if (b.gozVar) { v[0] = (b.x - kx[0]) / 10f; v[1] = (b.y - ky[0]) / 10f; v[2] = (b.kafaX - kx[0]) / 15f; v[3] = (b.kafaY - ky[0]) / 15f; v[8] = b.kapali / 0.4f }
        else b.bas?.let { v[2] = (it.sagaSola - kx[1] / Uzay.BAS_X) / 15f; v[3] = (it.yukariAsagi - ky[1] / Uzay.BAS_Y) / 15f }
        if (b.boyut > 0.004f) { v[4] = b.yerX / b.boyut / 1.5f; v[5] = b.yerY / b.boyut / 1.5f; v[6] = ln(b.boyut) / 0.25f }
        b.bas?.let { v[7] = it.govde / 25f }
        if (vucut != null) { v[9] = vucut[1] / 3f; v[10] = vucut[2] / 3f; v[11] = vucut[3] / 3f; v[12] = vucut[VucutHesabi.EL] / 3f; for (i in 0 until VucutHesabi.EKLEM) v[13 + i] = (vucut.getOrNull(VucutHesabi.ADET + i) ?: Float.NaN) / 1.5f }
        v[17] = if (disarida) 1f else 0f; v[18] = if (telefon) 1f else 0f; v[19] = 0f
        for (i in v.indices) if (!v[i].isNaN()) v[i] = v[i].coerceIn(-30f, 30f)
        return v
    }
}

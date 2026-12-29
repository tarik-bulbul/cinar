package veri

/**
 * Serbest eğitimin asıl biçimi: istek geldikçe üreten kişi. Program ne zaman ne isterse istesin kişinin huyu, günü ve açısı aynıdır;
 * aynı tohum ve aynı istek sırası aynı satırları verir. Uygulama sınıflarına bağlı değildir.
 *
 *   val c = kisi.canli(aci = 1)
 *   c.iste(20)                       // yönerge: uygulamanın Yonerge.no'su
 *   repeat(150) { val s = c.satir() } // s.v: 20 ölçü, s.gercek: 0 odak 1 dağılma 2 masada değil
 *   c.gorduMu(); c.neYapiyordun(b, s)
 *   c.iste(null)                     // kendi hâline bırak
 */
class CanliKisi(val insan: Insan, val aci: Aci, val gun: Int, private val tohum: Long, val gormez: Float = 0.12f, val gec: Float = 0.12f, dalma: Float = 1f) {
    enum class Gordu { GORDU, GEC, GORMEDI }
    val akim = Akim(insan, gun, aci, tohum, dalma)
    private val z = Zar(Zar.tohum(insan.tohum, 7, gun.toLong(), aci.no.toLong(), tohum))
    /** Üretilen satırların gerçek hâli, sırayla. */
    private var g = ByteArray(4096); var n = 0; private set
    fun gercek(i: Int): Int = g[i].toInt()

    private class Is(val no: Int?, val ani: Int)
    private val bekleyen = ArrayList<Is>(); private var gosteride = false
    /** Son bölümde kişinin yönergeyi gerçekten görüp görmediği. Yöntemlere verilmez. */
    var sonUyum = Gordu.GORDU; private set

    /**
     * Ekrandaki yönerge değişti. no: yönergenin numarası, null: yönerge yok, kendi hâlinde. yeniBolum: ardışık yönergeler tek
     * bölümse yalnız ilkinde true. Görme ve gecikme bölüm başına bir kez belirlenir.
     */
    fun iste(no: Int?, yeniBolum: Boolean = true) {
        if (no == null) { bekleyen.clear(); if (gosteride) bekleyen.add(Is(null, n + 3 + z.tam(8))); return }
        var gecikme = 5 + z.tam(10)
        if (yeniBolum) { val u = z.u(); sonUyum = if (u < gormez) Gordu.GORMEDI else if (u < gormez + gec) Gordu.GEC else Gordu.GORDU; if (sonUyum == Gordu.GEC) gecikme = 45 + z.tam(45) }
        if (sonUyum == Gordu.GORMEDI) { if (gosteride && yeniBolum) { bekleyen.clear(); bekleyen.add(Is(null, n + gecikme)) }; return }
        bekleyen.removeAll { it.no == null }; bekleyen.add(Is(no, n + gecikme))
    }

    fun satir(): Satir {
        while (bekleyen.isNotEmpty() && bekleyen[0].ani <= n) { val i = bekleyen.removeAt(0); akim.yonerge(i.no); gosteride = i.no != null }
        val s = akim.satir(); if (n == g.size) g = g.copyOf(n * 2); g[n++] = s.gercek.toByte(); return s
    }

    /** "Uyarıyı gördün mü?" Görüp görmediğini bilir; geç gördüğünü yarı yarıya "gördüm" diye geçiştirir. */
    fun gorduMu(): Gordu { val y = Zar(Zar.tohum(insan.tohum, 8, tohum, n.toLong())); return when (sonUyum) { Gordu.GEC -> if (y.olur(0.3f)) Gordu.GORDU else Gordu.GEC; Gordu.GORDU -> if (y.olur(0.03f)) Gordu.GEC else Gordu.GORDU; Gordu.GORMEDI -> if (y.olur(0.05f)) Gordu.GORDU else Gordu.GORMEDI } }

    /** [b, s) satırları için "ne yapıyordun?" yanıtı: uygulamanın Etiket numarası (0 odak, 1 kısmen, 2 dağılma). Aynı aralığa hep aynı yanıt. */
    fun neYapiyordun(b: Int, s: Int): Int = insan.yanit(pay(b, s), Zar.tohum(tohum, gun.toLong(), b.toLong(), s.toLong()))
    /** Aralığın dağılarak geçen payı. Yöntemlere verilmez. */
    fun pay(b: Int, s: Int): Float = pay(g, b, s)

    companion object { fun pay(g: ByteArray, b: Int, s: Int): Float { var d = 0; var t = 0; for (i in b until s) if (g[i] != 2.toByte()) { t++; if (g[i] == 1.toByte()) d++ }; return if (t == 0) 0f else d.toFloat() / t } }
}

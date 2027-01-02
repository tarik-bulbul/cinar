package veri

/** Ham kayıt: satırların ölçüleri yüzde bir incelikte (dosyadaki biçim), gerçek hâlleri ve işaretleri. */
class Ham(val z: Long, val gun: Int, val aci: Int, val n: Int, /** Satır satır, [Ham.KANAL] sayı. */ val v: ShortArray, val gercek: ByteArray, val tur: ByteArray, val isaret: ByteArray, /** Öncesi kopuk satırlar. */ val kopuk: IntArray) {
    companion object { const val KANAL = 20; const val BOS = Short.MIN_VALUE }
}
private class Biriktir { var v = ShortArray(20 * 8192); var g = ByteArray(8192); var t = ByteArray(8192); var i = ByteArray(8192); var n = 0; val kopuk = ArrayList<Int>()
    fun ekle(s: Satir) { if (n == g.size) { v = v.copyOf(v.size * 2); g = g.copyOf(n * 2); t = t.copyOf(n * 2); i = i.copyOf(n * 2) }
        for (k in 0 until 20) v[n * 20 + k] = if (s.v[k].isNaN()) Ham.BOS else Akim.yuvarla(s.v[k]).toShort(); g[n] = s.gercek.toByte(); t[n] = s.tur.toByte(); i[n] = s.isaret.toByte(); n++ }
    fun kes(z: Long, gun: Int, aci: Int, b: Int = 0, s: Int = n) = Ham(z + b * 200L, gun, aci, s - b, v.copyOfRange(b * 20, s * 20), g.copyOfRange(b, s), t.copyOfRange(b, s), i.copyOfRange(b, s), kopuk.filter { it in b until s }.map { it - b }.toIntArray().let { if (it.isEmpty() || it[0] != 0) intArrayOf(0) + it else it }) }

/** Yönerge bölümünün ham hâli. adimlar: numara, ilk satır, son satır. */
class HamBolum(val b: Int, val s: Int, val adimlar: List<IntArray>, /** [CanliKisi.Gordu] sırası: gerçekte, kullanıcının dediği. */ val uyum: Int, val gordu: Int, /** "Ne yapıyordun?" sorulsa yanıtı. */ val ne: Int, val soruldu: Boolean)
class HamSoru(val b: Int, val s: Int, val yanit: Int)
class HamSerbest(val k: Ham, val bolumler: List<HamBolum>, val sorular: List<HamSoru>)
class HamPencere(val k: Ham, /** 0 rastgele, 1 seçilmiş, 2 etiketsiz. */ val tip: Int, val yanit: Int)
class HamKisi(val no: Int, val bolum: Int, val insan: Insan, val serbest: List<HamSerbest>, val ileri: Ham, val ileriAdim: List<IntArray>, val gunler: List<Triple<Int, Int, List<HamPencere>>>, val sinama: List<Ham>)

/** Kişinin bütün kayıtlarını tohumundan üretir. */
object Uret {
    const val GUN = 86_400_000L
    /** Bir pazartesi, 10.00. */
    const val T0 = 1_798_452_000_000L
    const val PENCERE = 900; const val SON = 120
    const val SERBEST_SATIR = 18_000; const val GUN_SATIR = 12_000; const val SINAMA_SATIR = 9_000
    /** İlk üç gün serbest eğitim ve ileri eğitim, sonra 14 gün kullanım, sonra sınama. */
    const val ILK_KULLANIM = 3; const val KULLANIM = 14; const val ILK_SINAMA = 17

    fun kisi(no: Int, bolum: Int, tohum: Long, zorluk: Int, gosteri: Int): HamKisi {
        val i = Insan(tohum, zorluk, gosteri)
        val z = Zar(Zar.tohum(tohum, 20)); val aciSira = List(KULLANIM) { 1 + z.tam(3) }
        return HamKisi(no, bolum, i, List(3) { serbest(i, it, it + 1) }, ileriKayit(i).first, ileriKayit(i).second, List(KULLANIM) { gunu(i, ILK_KULLANIM + it, aciSira[it]) },
            List(4) { duz(i, ILK_SINAMA + it, it + 1) })
    }

    private val ODAK = intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10); private val DAG = intArrayOf(20, 21, 22, 23, 24, 25, 26, 27, 28, 29)

    /**
     * Donmuş örnek istek sırası: yaklaşık 10 dakika sık yönergeyle ayar, sonra 4-7 dakikalık serbest süreler arasında tek bölüm.
     * Yöntemlerin sonucuna bakmaz. Programın kendi düzenini sınamak için [CanliKisi] kullanılır.
     */
    fun serbest(i: Insan, gun: Int, aci: Int): HamSerbest {
        val c = CanliKisi(i, Aci(i.tohum, aci), gun, 100L + aci); val z = Zar(Zar.tohum(i.tohum, 10, aci.toLong())); val k = Biriktir(); val b = ArrayList<HamBolum>(); val q = ArrayList<HamSoru>(); val kez = HashMap<Int, Float>()
        val esle = ArrayList<Int>()   // kayıttaki satır → canlı satır
        fun al(n: Int) { repeat(n) { esle.add(c.n); k.ekle(c.satir()) } }
        /** Soru ekranda: geçen süre alınmaz. */
        fun ara() { repeat(20 + z.tam(25)) { c.satir() }; k.kopuk.add(k.n) }
        fun bolum(dagilma: Boolean, sor: Boolean) { val adim = ArrayList<IntArray>(); val hedef = 150 + z.tam(if (dagilma) 151 else 226); val b0 = k.n; var top = 0
            while (top < hedef) { val no = (if (dagilma) DAG else ODAK).filter { y -> adim.none { it[0] == y } }.minByOrNull { (kez[it] ?: 0f) + z.u() * 1.2f }!!; kez.merge(no, 1f, Float::plus)
                var n = 75 + 25 * z.tam(4); if (hedef - top - n < 50) n = maxOf(n, hedef - top); c.iste(no, adim.isEmpty()); val x = k.n; al(n); adim.add(intArrayOf(no, x, k.n)); top += n }
            val x = b0 + 15; b.add(HamBolum(x, k.n, adim, c.sonUyum.ordinal, c.gorduMu().ordinal, c.neYapiyordun(esle[x], esle[k.n - 1] + 1), sor)); if (sor) ara() }
        al(30); var d = false; while (k.n < 3_000) { bolum(d, true); d = !d }
        c.iste(null)
        while (k.n < SERBEST_SATIR - 2_700) { val bas = k.n; val n = 1_200 + z.tam(900); val sor = n * 2 / 3 + z.tam(150)
            al(sor); if (k.n - bas >= 300) { val x = k.n - 15 - SON; q.add(HamSoru(x, x + SON, c.neYapiyordun(esle[x], esle[x] + SON))); ara() }
            al(n - sor); bolum(d, z.olur(0.5f)); d = !d; c.iste(null) }
        if (k.n < SERBEST_SATIR) al(SERBEST_SATIR - k.n)
        return HamSerbest(k.kes(T0 + gun * GUN, gun, aci), b, q)
    }

    /** 25 dakika çalışma, ardından birer dakikalık 8 dağılma adımı. */
    private fun ileriKayit(i: Insan): Pair<Ham, List<IntArray>> { val c = CanliKisi(i, Aci(i.tohum, 1), 0, 200, 0.03f, 0.05f, 0.4f); val z = Zar(Zar.tohum(i.tohum, 11)); val k = Biriktir(); val a = ArrayList<IntArray>()
        repeat(7_500) { k.ekle(c.satir()) }; k.kopuk.add(k.n); val sira = DAG.toMutableList(); repeat(8) { val no = sira.removeAt(z.tam(sira.size)); c.iste(no); repeat(15) { c.satir() }; val b = k.n; repeat(300) { k.ekle(c.satir()) }; a.add(intArrayOf(no, b, k.n)) }
        return k.kes(T0 + 3 * 3_600_000L, 0, 1) to a }

    /** 2,5 saatin eşit aralıklarından birer pencere. */
    fun etiketsiz(i: Insan, gun: Int, aci: Int, adet: Int): List<Ham> { val a = Akim(i, gun, Aci(i.tohum, aci), 500); val z = Zar(Zar.tohum(i.tohum, 13, gun.toLong())); val dilim = maxOf(PENCERE, 45_000 / adet)
        return List(adet) { q -> val b = z.tam(dilim - PENCERE + 1); repeat(b) { a.satir() }; val k = Biriktir(); repeat(PENCERE) { k.ekle(a.satir()) }; repeat(dilim - PENCERE - b) { a.satir() }; k.kes(T0 + gun * GUN + 7_200_000L + (q.toLong() * dilim + b) * 200L, gun, aci) } }

    fun duz(i: Insan, gun: Int, aci: Int, n: Int = SINAMA_SATIR): Ham { val a = Akim(i, gun, Aci(i.tohum, aci), 300); val k = Biriktir(); repeat(300) { a.satir() }; repeat(n) { k.ekle(a.satir()) }; return k.kes(T0 + gun * GUN, gun, aci) }

    /** Olağan bir gün: 40 dakikadan 3 rastgele ve 2 seçilmiş yanıt anı, 2 etiketsiz pencere. Pencereler örtüşmez. */
    private fun gunu(i: Insan, gun: Int, aci: Int): Triple<Int, Int, List<HamPencere>> {
        val a = Akim(i, gun, Aci(i.tohum, aci), 400); val k = Biriktir(); repeat(GUN_SATIR) { k.ekle(a.satir()) }; val z = Zar(Zar.tohum(i.tohum, 12, gun.toLong())); val dolu = ArrayList<Int>(); val l = ArrayList<HamPencere>()
        fun bos(s: Int) = dolu.none { kotlin.math.abs(it - s) < PENCERE }
        fun koy(s: Int, tip: Int) { dolu.add(s); val pay = CanliKisi.pay(k.g, s - SON, s); l.add(HamPencere(k.kes(T0 + gun * GUN, gun, aci, s - PENCERE, s), tip, if (tip == 2) -1 else i.yanit(pay, Zar.tohum(400, gun.toLong(), s.toLong())))) }
        fun masada(s: Int) = (s - SON until s).none { k.g[it] == 2.toByte() }
        fun rastgele(tip: Int) { repeat(200) { val s = PENCERE + z.tam(GUN_SATIR - PENCERE + 1); if (bos(s) && masada(s)) { koy(s, tip); return } } }
        repeat(3) { rastgele(0) }
        // Seçilmiş an: programın emin olamayacağı türden. Yöntem kullanılmaz: geçişe, ara hâle ya da iki sınıfta da görülen davranışa denk gelen anlardan çekilir.
        val aday = (PENCERE..GUN_SATIR step 25).filter { s -> bos(s) && masada(s) && (CanliKisi.pay(k.g, s - 300, s) in 0.1f..0.9f || (s - SON until s).count { k.i[it].toInt() and (Isaret.YAVAS or Isaret.ARA or Isaret.UC) != 0 } > SON / 2) }.toMutableList()
        repeat(2) { val u = aday.filter { bos(it) }; if (u.isEmpty()) rastgele(1) else koy(z.sec(u), 1) }
        repeat(2) { rastgele(2) }
        return Triple(gun, aci, l.sortedBy { it.k.z })
    }
}

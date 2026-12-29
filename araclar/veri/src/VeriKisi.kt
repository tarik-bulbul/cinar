package veri

/** Kişinin kendisi: hâlleri, alışkanlıkları, sıraları, bedeni. Hepsi tohumdan çıkar, gün gün kayar. */
class Insan(val tohum: Long, /** 0 kolay, 1 orta, 2 zor. */ val zorluk: Int, /** Gösteri doğal davranıştan ne kadar ayrı: 0 az, 1 orta, 2 çok. */ val gosteri: Int) {
    private val r = Zar(Zar.tohum(tohum, 1))

    /** Dağılma hâllerinin benzer odak hâline ne kadar yaklaştığı. */
    val yaklasma = floatArrayOf(0.10f, 0.34f, 0.56f)[zorluk] + r.u(-0.04f, 0.04f)
    /** Dışarıdan ayırt edilemeyen dalmaların payı. */
    val ayrilmaz = floatArrayOf(0.08f, 0.17f, 0.28f)[zorluk] + r.u(-0.04f, 0.04f)
    val gosteriFarki = floatArrayOf(0.15f, 0.35f, 0.70f)[gosteri]
    /** Zamanın dağılarak geçen payı, odak ve dağılma bölümlerinin süresi (sn, ortanca). */
    val dagilmaPay = r.u(0.20f, 0.38f)
    val dagilmaSn = r.ln(50f, 0.2f)
    val odakSn = dagilmaSn * Zar.us((0.8f * 0.8f - 0.6f * 0.6f) / 2) * (1 - dagilmaPay) / dagilmaPay
    /** Dalgınlığını fark etmeme, yanıt yanlışı. */
    val farkEtmez = r.u(0.12f, 0.32f); val yanlis = r.u(0.02f, 0.06f)
    val zincir = r.u(0.5f, 0.75f)
    val gozluk = r.olur(0.45f); val solak = r.olur(0.1f)
    private val kirpma = r.ln(1f, 0.35f); private val sabit = r.ln(1f, 0.10f)
    val basKatki = r.u(0.10f, 0.28f); val titreme = r.u(0.7f, 1.3f)

    private val hal: Array<FloatArray>
    private val sikOdak: FloatArray; private val sikDag: FloatArray
    /** Hâlin ilk görüldüğü gün; hiç yapmadığı hâl büyük sayıdır. */
    val ilkGun = IntArray(Tur.entries.size) { HIC }
    /** Kişinin kendi sıraları. Sonuncusu dışındaki adımlar öncüdür. */
    val dagSira: List<List<Tur>>; val odakSira: List<List<Tur>>
    /** Gösteride bedenin kaydığı sabit yön, sınıf başına. */
    private val gosteriYon: Array<FloatArray>

    init {
        val ortak = FloatArray(H.N) { r.g() * 0.45f * H.OLCEK[it] }
        hal = Array(Tur.entries.size) { t -> val p = Tur.entries[t].p
            H.sinirla(FloatArray(H.N) { k -> if (k == H.TEL) p[k] else (p[k] + ortak[k] + r.g() * 0.5f * H.OLCEK[k]) * (if (k == H.KIRP) kirpma else if (k == H.SABIT) sabit else 1f) }) }
        // Uzağa bakmanın yönü kişiye göredir: pencere sağda ya da solda. Düşünürken de aynı yöne bakılır.
        if (r.olur(0.5f)) for (t in listOf(Tur.UZAK, Tur.DUSUNME)) for (k in intArrayOf(H.TX, H.BYAN, H.GYON)) hal[t.ordinal][k] = -hal[t.ordinal][k]
        fun <T> kar(l: List<T>): List<T> { val a = l.toMutableList(); for (i in a.size - 1 downTo 1) { val j = r.tam(i + 1); val x = a[i]; a[i] = a[j]; a[j] = x }; return a }
        val o = listOf(Tur.OKUMA, Tur.YAZMA) + kar(listOf(Tur.NOTLAR, Tur.EKRAN)) + Tur.DUSUNME
        val d = listOf(Tur.DONMA) + kar(listOf(Tur.KUCAK, Tur.ETRAF, Tur.UZAK, Tur.EL_DALMA, Tur.KIPIR, Tur.KARALAMA, Tur.KALEM, Tur.UYUKLAMA, Tur.TELEFON)).take(7)
        for (t in o + d) ilkGun[t.ordinal] = 0
        // Bir odak ve iki dağılma hâli sonradan çıkar.
        ilkGun[o[3].ordinal] = 4 + r.tam(7); for (t in d.takeLast(2)) ilkGun[t.ordinal] = 4 + r.tam(9)
        ilkGun[Tur.OKUR_GIBI.ordinal] = 0
        sikOdak = FloatArray(Tur.entries.size) { t -> if (Tur.entries[t] in o) r.ln(if (Tur.entries[t] == Tur.DUSUNME) 0.5f else 1f, 0.7f) else 0f }
        sikDag = FloatArray(Tur.entries.size) { t -> if (Tur.entries[t] in d) r.ln(1f, 0.7f) else if (Tur.entries[t] == Tur.OKUR_GIBI) 0.5f else 0f }
        dagSira = kar(DAG_SIRA).take(3); odakSira = kar(ODAK_SIRA).take(3)
        gosteriYon = Array(2) { FloatArray(H.N) { k -> if (k == H.TEL || k == H.SABIT) 0f else r.g() * 0.9f * H.OLCEK[k] } }
    }

    private val gunHal = HashMap<Int, Array<FloatArray>>()
    /** Hâller o günkü biçimleriyle: her gün küçük bir adım yürür, güne özgü ayrıca oynar. */
    @Synchronized fun haller(gun: Int): Array<FloatArray> = gunHal.getOrPut(gun) {
        val top = Array(hal.size) { FloatArray(H.N) }
        for (g in 1..gun) { val z = Zar(Zar.tohum(tohum, 2, g.toLong())); for (t in top) for (k in 0 until H.N) t[k] += z.g() * GUNLUK_YURUME * H.OLCEK[k] }
        val z = Zar(Zar.tohum(tohum, 3, gun.toLong())); val gune = FloatArray(H.N) { z.g() * GUNE_OZGU * H.OLCEK[it] }
        Array(hal.size) { t -> H.sinirla(FloatArray(H.N) { k -> hal[t][k] + (if (k == H.TEL) 0f else top[t][k] + gune[k] + z.g() * GUNE_OZGU * 0.6f * H.OLCEK[k]) }) }.also { l ->
            for (t in Tur.entries) if (t.dagilma && t.ikiz != t) l[t.ordinal] = H.ara(l[t.ordinal], l[t.ikiz.ordinal], yaklasma * if (t == Tur.TELEFON || t == Tur.MASA) 0.4f else 1f).also { p -> p[H.TEL] = t.p[H.TEL] } }
    }
    fun varMi(t: Tur, gun: Int) = ilkGun[t.ordinal] <= gun
    /** O gün var olan hâllerin sıklığı. */
    fun siklik(dagilma: Boolean, gun: Int) = FloatArray(Tur.entries.size) { if (ilkGun[it] <= gun) (if (dagilma) sikDag else sikOdak)[it] else 0f }

    /**
     * Yönergeyle yapılan davranış: doğal olandan abartılı, tekdüze ve kişinin sabit bir "gösteriyorum" yönüne kayık. Numaralar
     * uygulamanın yönergeleridir. Dönüş: tür ve ayarlar.
     */
    fun gosteri(no: Int, gun: Int, z: Zar): Pair<Tur, FloatArray> {
        val h = haller(gun); val f = gosteriFarki
        val t = when (no) { 1 -> Tur.entries[z.tart(siklik(false, gun))]; 2, 8, 9, 10 -> Tur.OKUMA; 3 -> Tur.YAZMA; 4 -> Tur.NOTLAR; 5, 6 -> Tur.EKRAN; 7 -> Tur.DUSUNME
            20 -> Tur.entries[z.tart(siklik(true, gun))]; 21 -> Tur.UZAK; 22 -> Tur.TELEFON; 23 -> Tur.ETRAF; 24 -> Tur.DONMA; 25 -> Tur.OKUR_GIBI; 26 -> Tur.KALEM; 27 -> Tur.GERINME; 28 -> Tur.KUCAK; 29 -> Tur.MASA; else -> error("bilinmeyen yönerge $no") }
        val p = h[t.ordinal].copyOf()
        when (no) { 5 -> p[H.SATIR] = maxOf(p[H.SATIR], 0.85f); 8 -> { p[H.ONE] -= 0.5f; p[H.BDIK] += 3f }; 9 -> { p[H.ONE] += 0.5f; p[H.BDIK] -= 3f }; 10 -> { p[H.ELYUZ] = 0.95f; p[H.EGIM] += 6f } }
        val notr = H.ara(h[Tur.OKUMA.ordinal], h[Tur.EKRAN.ordinal], 0.5f); val y = gosteriYon[if (t.dagilma) 1 else 0]
        // Dağılma gösterisinde abartı büyüktür, çalışma gösterisinde azdır: çalışmak için gerçekten çalışılır.
        val a = if (t.dagilma) 1f else 0.4f
        return t to H.sinirla(FloatArray(H.N) { k -> if (k == H.TEL) p[k] else notr[k] + (p[k] - notr[k]) * (1 + f * a) + y[k] * f * a })
    }

    /**
     * "Ne yapıyordun?" sorusuna verdiği yanıt, uygulamanın Etiket numarasıyla: 0 odak, 1 kısmen, 2 dağılma. pay: sorulan sürenin
     * dağılarak geçen payı. Aynı soruya hep aynı yanıtı verir. Dağılmışken fark etmeyip "odaktaydım" deme payı kişiye göredir.
     */
    fun yanit(pay: Float, anahtar: Long): Int { val z = Zar(Zar.tohum(tohum, 9, anahtar)); val d = pay > 0.5f
        val kism = z.u(); val y = z.u()
        if (pay in 0.25f..0.75f && kism < 0.45f || kism < 0.03f) return 1
        return if (d) if (y < farkEtmez) 0 else 2 else if (y < yanlis) 2 else 0 }

    companion object {
        const val HIC = 100_000
        private const val GUNLUK_YURUME = 0.10f; private const val GUNE_OZGU = 0.25f
        private val DAG_SIRA = listOf(listOf(Tur.YAVAS, Tur.DONMA), listOf(Tur.KALEM, Tur.UZAK), listOf(Tur.KIPIR, Tur.EL_DALMA, Tur.UYUKLAMA), listOf(Tur.KARALAMA, Tur.DONMA), listOf(Tur.ETRAF, Tur.TELEFON), listOf(Tur.YAVAS, Tur.OKUR_GIBI, Tur.DONMA), listOf(Tur.KALEM, Tur.KUCAK), listOf(Tur.YAVAS, Tur.EL_DALMA))
        private val ODAK_SIRA = listOf(listOf(Tur.OKUMA, Tur.DUSUNME, Tur.YAZMA), listOf(Tur.YAZMA, Tur.KALEM, Tur.YAZMA), listOf(Tur.OKUMA, Tur.YAVAS, Tur.OKUMA), listOf(Tur.YAZMA, Tur.DUSUNME, Tur.YAZMA), listOf(Tur.EKRAN, Tur.YAZMA, Tur.EKRAN), listOf(Tur.OKUMA, Tur.NOTLAR, Tur.OKUMA), listOf(Tur.YAZMA, Tur.UZAK, Tur.YAZMA))
    }
}

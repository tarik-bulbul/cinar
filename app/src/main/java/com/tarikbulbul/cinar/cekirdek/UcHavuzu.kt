package com.tarikbulbul.cinar.cekirdek


/**
 * Uç havuzu: hiçbir gruba oturmayan anlar atılmaz, sayı izi olarak burada bekler. Görüntü içermez, oturumlar arası saklanır.
 *
 * Her oturumun sonunda havuzdakiler birbirleriyle ve onaylı gruplarla karşılaştırılır. Bir gruba yeterince yakın olan ona düşük ağırlıkla
 * katılır, onaylanana dek öyle kalır ve her seferinde yeniden sınanır. Kendi aralarında yineleyenlerin bir temsilcisi kullanıcıya sorulur.
 * Görüntü saklanmadığı için eski uç sonradan sorulamaz: onun yerine, yaşanan an yineleyen bir uca benziyorsa o an sorulur ([benzer]).
 * Hiçbirine oturmayan zorla katılmaz, bekler. Havuz dolunca önce benzeri olan çıkar: yerine kalan, onun sayısını da taşır.
 *
 * Etkisi yapay veriyle ölçülmez (kullanıcının isteği). Android'e bağlı değildir.
 */
class UcHavuzu {
    /** BEKLIYOR: grubu yok. KATILDI: bir gruba yakın, onaysız. ONAYLI: kullanıcı söyledi. KARARSIZ: kullanıcı "kısmen" dedi, yeniden sorulmaz. */
    enum class Durum { BEKLIYOR, KATILDI, ONAYLI, KARARSIZ }

    /** Uç an. z: anın saati. oturum: oturumun başlangıcı. */
    class Uc(val z: Long, val isi: Int, val aci: Int, val oturum: Long, val iz: FloatArray, val gomu: FloatArray?) {
        var durum = Durum.BEKLIYOR; internal set
        /** Katıldığı ya da onaylandığı sınıf. */
        var dagilma: Boolean? = null; internal set
        /** Öğrenciye ve etiketçilere verilecek ağırlık. Bekleyende 0. */
        var agirlik = 0f; internal set
        /** Havuz dolunca çıkan benzerleriyle birlikte kaç kez görüldü. */
        var kez = 1; internal set
        /** Kullanıcının yanıtladığı benzerinin saati, yanıtlananda kendi saati. 0: yanıttan değil, gruba yakınlıktan. */
        var kaynak = 0L; internal set
    }

    val uclar = ArrayList<Uc>()

    /** Karşılaştırmanın sonucu. sorulacak: kendi aralarında yineleyen uçların temsilcileri, en çok görülen başta. */
    class Sonuc(val katilan: List<Uc>, val sorulacak: List<Uc>, val bekleyen: List<Uc>)

    /**
     * Oturum sonu. yeni: [EtiketOturumu.uclar]. onayli: [EtiketModeli.hafiza]. resimVar: anın görüntüsü duruyor mu; temsilci, görüntüsü
     * olanlardan seçilir, hiçbirinin yoksa o küme sonraki oturumu bekler.
     */
    fun oturumSonu(yeni: List<Uc>, onayli: List<EtiketModeli.Hafiza>, resimVar: (Uc) -> Boolean = { true }): Sonuc {
        for (u in yeni) if (uclar.none { it.z == u.z }) uclar.add(u)
        if (uclar.isEmpty()) return Sonuc(emptyList(), emptyList(), emptyList())
        val olcek = IzOlcegi(uclar.map { it.iz } + onayli.map { it.iz })
        sinirla(olcek)
        val z = uclar.map { olcek.uygula(it.iz) }; val oz = onayli.map { olcek.uygula(it.iz) }
        val sinir = yakinlikSiniri(onayli, oz)
        katil(z, gruplar(onayli, oz, sinir), sinir)
        val sorulacak = kumeler(z, sinir) { uclar[it].durum == Durum.BEKLIYOR }.filter { l -> yineleyen(l.map { uclar[it] }) }.sortedByDescending { l -> l.sumOf { uclar[it].kez } }.mapNotNull { l -> temsilci(l.filter { resimVar(uclar[it]) }, l, z) }
        return Sonuc(uclar.filter { it.durum == Durum.KATILDI }, sorulacak, uclar.filter { it.durum == Durum.BEKLIYOR })
    }

    /**
     * Temsilciye verilen yanıt, onunla aynı kümedeki bekleyen uçları da adlandırır; onlar yarım ağırlıklıdır. Dönüş: etiket modelinin
     * hafızasına eklenecek anlar ([EtiketModeli.hafizaEkle]). Uçlar havuzda da kalır.
     */
    fun yanitla(u: Uc, etiket: Int): List<EtiketModeli.Hafiza> {
        if (etiket == Etiket.YOK || u !in uclar) return emptyList()
        for (q in kumesi(u)) adlandir(q, u.z, etiket)
        return if (etiket == Etiket.KISMEN) emptyList() else listOf(EtiketModeli.Hafiza(u.z, u.isi, u.aci, u.z, etiket == Etiket.DAGILMA, true, u.iz, u.gomu))
    }

    /** Yalnız sorulan an kullanıcının kendi sözüdür, benzeri ona katılır. "Kısmen" iki sınıfa da girmez. */
    private fun adlandir(q: Uc, kaynak: Long, etiket: Int) {
        val kismen = etiket == Etiket.KISMEN; val kendi = q.z == kaynak; q.kaynak = kaynak
        q.dagilma = if (kismen) null else etiket == Etiket.DAGILMA
        q.durum = if (kismen) Durum.KARARSIZ else if (kendi) Durum.ONAYLI else Durum.KATILDI
        q.agirlik = if (kismen) 0f else if (kendi) 1f else BENZER_AGIRLIK
    }

    // ---- Yaşanan an ----

    /** Yaşanan an, havuzda yineleyen ve bekleyen uçlara benziyor: şimdi sorulursa yanıtı onları da adlandırır. an havuza girmez. */
    fun benzer(an: Uc): Boolean = kumesi(an).let { it.size > 1 && yineleyen(it) }

    /**
     * Yaşanan anın yanıtı ([YasananAn]). Bekleyen bir uca benziyorsa an, kullanıcının kendi sözü olarak havuza girer ve benzerleri ona
     * katılır; eski uç onaylı olmaz. Etiketçilere anı, süren parçası ayrıca öğretir. Dönüş: değişen var mı.
     */
    fun yasanan(an: Uc, etiket: Int): Boolean {
        if (etiket == Etiket.YOK || uclar.any { it.z == an.z } || kumesi(an).size < 2) return false
        uclar.add(an); yanitla(an, etiket); return true
    }

    /** Kullanıcı yanit saatindeki sözünü düzeltti ya da sildi (YOK): silinince benzerleri yeniden bekler. Yalnız etiketi eski olana dokunur, yinelenirse bir şey değişmez. */
    fun duzelt(yanit: Long, eski: Int, yeni: Int): Boolean {
        val k = kaynagi(yanit)
        val l = uclar.filter { it.kaynak == k && eski == when (it.dagilma) { true -> Etiket.DAGILMA; false -> Etiket.ODAK; null -> Etiket.KISMEN } }
        if (yeni == Etiket.YOK) { uclar.removeAll { it in l && it.z == k }; l.forEach(::birak) } else for (q in l) adlandir(q, k, yeni)
        return l.isNotEmpty()
    }
    private fun birak(q: Uc) { q.durum = Durum.BEKLIYOR; q.dagilma = null; q.agirlik = 0f; q.kaynak = 0L }

    /** Anın, kendisinin de içinde olduğu kümesi: bekleyen benzerleri. */
    private fun kumesi(an: Uc): List<Uc> {
        val l = if (an in uclar) uclar else uclar + an; val olcek = IzOlcegi(l.map { it.iz }); val z = l.map { olcek.uygula(it.iz) }
        return kume(l.indexOf(an), l.indices.filterTo(LinkedHashSet()) { l[it].durum == Durum.BEKLIYOR }, z, TEK_BASINA_SINIR).map { l[it] }
    }

    // ---- Karşılaştırma ----

    /** Onaylı anların birbirine olağan yakınlığı. Aynı olayın anları sayılmaz. */
    private fun yakinlikSiniri(onayli: List<EtiketModeli.Hafiza>, z: List<FloatArray>): Float {
        val l = onayli.indices.mapNotNull { i -> onayli.indices.filter { onayli[it].olay != onayli[i].olay && onayli[it].dagilma == onayli[i].dagilma }.minOfOrNull { AnIzi.uzaklik(z[i], z[it]) } }.sorted()
        return if (l.size < 10) TEK_BASINA_SINIR else (l[l.size / 2] * 1.3f).coerceIn(0.3f, 1f)
    }

    private class Grup(val dagilma: Boolean, val z: List<FloatArray>)
    /** Aynı sınıftan, birbirine yakın onaylı anlar. Tek olaydan grup olmaz. */
    private fun gruplar(onayli: List<EtiketModeli.Hafiza>, z: List<FloatArray>, sinir: Float): List<Grup> = listOf(true, false).flatMap { c ->
        kumeler(z, sinir) { onayli[it].dagilma == c }.filter { l -> l.map { onayli[it].olay }.distinct().size >= 2 }.map { l -> Grup(c, l.map { z[it] }) }
    }

    /** Onaysız her uç baştan sınanır: grubundan uzaklaşan yeniden bekler, iki sınıfa birden yakın olan katılmaz. */
    private fun katil(z: List<FloatArray>, gruplar: List<Grup>, sinir: Float) {
        for ((i, u) in uclar.withIndex()) {
            if (u.durum == Durum.ONAYLI || u.durum == Durum.KARARSIZ || u.durum == Durum.KATILDI && u.agirlik >= BENZER_AGIRLIK) continue
            fun yakin(c: Boolean) = gruplar.filter { it.dagilma == c }.minOfOrNull { g -> g.z.map { AnIzi.uzaklik(it, z[i]) }.sorted().take(2).average().toFloat() } ?: AnIzi.UZAK
            val o = yakin(false); val d = yakin(true)
            val oturur = minOf(o, d) <= sinir && maxOf(o, d) >= minOf(o, d) * AYRIM
            u.durum = if (oturur) Durum.KATILDI else Durum.BEKLIYOR
            u.dagilma = if (oturur) d < o else null
            u.agirlik = if (oturur) KATILAN_AGIRLIK else 0f
        }
    }

    /** Birbirine sınırdan yakın anlar aynı kümededir: ilk üyeye uzaklık da sınırın bir buçuk katını aşamaz, zincirle uzamasın. */
    private fun kumeler(z: List<FloatArray>, sinir: Float, uygun: (Int) -> Boolean): List<List<Int>> {
        val kalan = z.indices.filterTo(LinkedHashSet(), uygun); val l = ArrayList<List<Int>>()
        while (kalan.isNotEmpty()) l.add(kume(kalan.first(), kalan, z, sinir))
        return l
    }
    /** ilk'in kümesi kalandan çıkar. */
    private fun kume(ilk: Int, kalan: MutableSet<Int>, z: List<FloatArray>, sinir: Float): List<Int> {
        kalan.remove(ilk); val k = arrayListOf(ilk); var q = 0
        while (q < k.size) {
            val i = k[q++]
            val y = kalan.filter { AnIzi.uzaklik(z[i], z[it]) <= sinir && AnIzi.uzaklik(z[ilk], z[it]) <= sinir * 1.5f }
            kalan.removeAll(y.toSet()); k.addAll(y)
        }
        return k
    }

    /** En az üç kez ve beş dakikadan uzak iki ayrı zamanda görülmüş. */
    private fun yineleyen(l: List<Uc>) = l.sumOf { it.kez } >= EN_AZ_KEZ && l.maxOf { it.z } - l.minOf { it.z } >= AYRI_MS
    private fun temsilci(adaylar: List<Int>, hepsi: List<Int>, z: List<FloatArray>): Uc? = adaylar.minByOrNull { i -> hepsi.sumOf { AnIzi.uzaklik(z[i], z[it]).toDouble() } }?.let { uclar[it] }

    /** Dolunca, en yakın benzeri olan çiftin eskisi çıkar. */
    private fun sinirla(olcek: IzOlcegi) {
        if (uclar.size <= EN_COK) return
        val z = uclar.mapTo(ArrayList()) { olcek.uygula(it.iz) }
        // Sıkı sınırda bile birbirine en yakın çift aranır; her çıkışta yalnız etkilenen anların en yakını yenilenir.
        fun enYakin(i: Int): Int = z.indices.filter { it != i }.minByOrNull { AnIzi.uzaklik(z[i], z[it]) }!!
        val yakin = z.indices.mapTo(ArrayList()) { i -> uclar[enYakin(i)] }
        val uzak = z.indices.mapTo(ArrayList()) { i -> AnIzi.uzaklik(z[i], z[uclar.indexOf(yakin[i])]) }
        while (uclar.size > EN_COK) {
            val i = uzak.indices.minByOrNull { uzak[it] }!!; val j = uclar.indexOf(yakin[i])
            // Kullanıcının sözünü taşıyan kalır; ikisi de aynıysa yeni olan kalır.
            val cikan = listOf(i, j).minWithOrNull(compareBy({ uclar[it].durum == Durum.ONAYLI }, { uclar[it].z }))!!
            val kalan = if (cikan == i) j else i
            uclar[kalan].kez += uclar[cikan].kez
            val c = uclar.removeAt(cikan); z.removeAt(cikan); yakin.removeAt(cikan); uzak.removeAt(cikan)
            for (k in yakin.indices) if (yakin[k] === c) { val e = enYakin(k); yakin[k] = uclar[e]; uzak[k] = AnIzi.uzaklik(z[k], z[e]) }
        }
    }

    // ---- Silme ve dosya ----

    /** null: hepsi. Yanıtı silinen işte ya da açıda olan uçlar yeniden bekler. */
    fun sil(isi: Int?, aci: Int?) {
        val giden = uclar.filter { (isi == null || it.isi == isi) && (aci == null || it.aci == aci) }.toSet(); uclar.removeAll(giden)
        val sozler = giden.filter { it.z == it.kaynak }.map { it.z }.toSet(); for (q in uclar) if (q.kaynak in sozler) birak(q)
    }

    fun yaz(): ByteArray = IzDosyasi.yaz(IM, SURUM) { c ->
        c.writeInt(uclar.size)
        for (u in uclar) {
            c.writeLong(u.z); c.writeInt(u.isi); c.writeInt(u.aci); c.writeLong(u.oturum)
            c.writeInt(u.durum.ordinal); c.writeInt(when (u.dagilma) { null -> -1; false -> 0; true -> 1 }); c.writeFloat(u.agirlik); c.writeInt(u.kez); c.writeLong(u.kaynak)
            IzDosyasi.dizi(c, u.iz); IzDosyasi.dizi(c, u.gomu)
        }
    }

    companion object {
        /** Sürüm 2: kaynak. */ const val SURUM = 2; private const val IM = 0x5543_4831
        /** Yaklaşık 220 KB. */
        const val EN_COK = 400
        /** Onaysız katılan uç ve sorulan uca benzeyen. */
        const val KATILAN_AGIRLIK = 0.2f; const val BENZER_AGIRLIK = 0.5f
        /** Karşılaştıracak onaylı an azken yakınlık sınırı. Rastgele iki an yaklaşık 1,4 uzaktadır. */
        private const val TEK_BASINA_SINIR = 0.8f
        /** Öteki sınıfın grubu en az bu kat uzakta olmalı. */
        private const val AYRIM = 1.25f
        private const val EN_AZ_KEZ = 3; private const val AYRI_MS = 5 * 60_000L

        /** Bir anın ilk saniyesinden son saniyesine, ms: öğrenci ucu yanıtına bu farkla bağlar. */
        private const val SURE = (OgrenciGirisi.T - 1) * Duyu.ADIM
        /** yanit saatinde sorulan anın havuzdaki saati, ona katılanların [Uc.kaynak]'ı. */
        fun kaynagi(yanit: Long) = yanit - SURE

        /** Bozuk ya da başka sürümse null. */
        fun oku(m: ByteArray): UcHavuzu? = oku(m, SURUM) ?: oku(m, 1)
        private fun oku(m: ByteArray, surum: Int): UcHavuzu? = IzDosyasi.oku(m, IM, surum) { c ->
            UcHavuzu().also { h ->
                repeat(c.readInt()) {
                    val z = c.readLong(); val isi = c.readInt(); val aci = c.readInt(); val oturum = c.readLong()
                    val durum = Durum.entries[c.readInt()]; val sinif = c.readInt(); val agirlik = c.readFloat(); val kez = c.readInt(); val kaynak = if (surum > 1) c.readLong() else 0L
                    h.uclar.add(Uc(z, isi, aci, oturum, IzDosyasi.dizi(c, AnIzi.BOY)!!, IzDosyasi.dizi(c, Duyu.GOMU)).also { it.durum = durum; it.dagilma = if (sinif < 0) null else sinif == 1; it.agirlik = agirlik; it.kez = kez; it.kaynak = kaynak })
                }
            }
        }
    }
}

/**
 * Süren parçanın ([GunlukParca]) satırları, bitmesini beklemeden iz çıkarmak için. İz, parça bitince çıkacak olanla aynı temeldendir: parçanın
 * kendi ortancası. Yalnız sayılar tutulur, diske yazılmaz. Satırlar ve [al] aynı kilit altındadır, dönen hesap kopyadan başka yerde yapılır.
 */
class YasananAn(val basi: Long, val isi: Int, val aci: Int) {
    private val akis = Akis(); private var zaman = LongArray(4096); private val duyu = DuyuTamponu()

    fun satir(t: Long, v: FloatArray, kopuk: Boolean) {
        val n = akis.n; if (n > 0 && t < zaman[n - 1]) return
        if (n == zaman.size) zaman = zaman.copyOf(n * 2)
        zaman[n] = t; akis.ekle(v, kopuk || n == 0 || t - zaman[n - 1] > BOSLUK)
    }
    fun duyu(s: Duyu.Satir) = duyu.ekle(s)

    /** z'de biten 24 saniyenin ucunu çıkaran hesap. Kayıt daha kısaysa ya da o sırada kesintiliyse null. */
    fun al(z: Long): (() -> UcHavuzu.Uc)? {
        if (akis.n < GunlukParca.EN_AZ) return null
        var i = akis.n - 1; while (i >= 0 && zaman[i] > z) i--
        val b = i - Akis.PENCERE + 1
        if (b < 0 || z - zaman[i] > BOSLUK || akis.kopuk.nextSetBit(b + 1) in b + 1..i) return null
        val a = akis.kopya(); val l = duyu.aralik(zaman[b], zaman[b] + Akis.PENCERE * Akis.ADIM)
        return { UcHavuzu.Uc(UcHavuzu.kaynagi(z), isi, aci, basi, AnIzi.kur(a.pencere(b), AnIzi.ortancalar(a), l.map { it.v }), AnIzi.gomu(l.mapNotNull { it.gomu })) }
    }

    private companion object { /** Parçadaki gibi: bundan uzun ara kopukluktur, ms. */ const val BOSLUK = 3_000L }
}

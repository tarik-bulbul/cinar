package com.tarikbulbul.cinar.cekirdek

import java.io.DataInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Etiketlenmiş sürelerin anları: kural etiketçilerinin oyları ve anın sayı izi. Serbest eğitimlerden ve olağan ölçümden gelir.
 *
 * Öğrencinin yumuşak etiketi buradan, her üye için yeniden çıkar: yalnız o üyenin eğitimde gördüğü yanıtlarla. Benzerlik etiketçilerinin
 * oyu saklanmaz, izlerden o yanıtlarla yeniden hesaplanır; saklansaydı sınavdaki yanıtların izini taşırdı.
 *
 * Görüntü ve kullanıcının sözü yazılmaz. Android'e bağlı değildir.
 */
class OyArsivi {
    /** iz, gomu: yalnız yakın geçmişte durur, eskiyince yalnız oylar kalır. */
    class An(val z: Long, val bagli: Boolean, val oylar: FloatArray, val iz: FloatArray? = null, val gomu: FloatArray? = null, /** [FotoTanigi.olc], oturumun [Oturum.fotoGunleri] sırasıyla. Oya eğitimde, üyenin görebildiği günlerden çevrilir. */ val foto: FloatArray? = null)
    /** gunluk: serbest eğitim değil, olağan ölçüm. */
    class Oturum(val basi: Long, val isi: Int, val aci: Int, val anlar: List<An>, val gunluk: Boolean = false, val fotoGunleri: LongArray = LongArray(0))
    /** Kullanıcının yanıtladığı an. z: son satırının saati. z0: ne zamandır öyle olduğunu söylediyse başı. */
    class Yanit(val z: Long, val dagilma: Boolean, val z0: Long = z)
    /** Bir anın yumuşak etiketi. z: ilk satırının saati. */
    class Etiketi(val oturum: Oturum, val z: Long, val p: Float, val agirlik: Float)

    /** Zamana göre. Değişince yeni liste konur: eğitim arka planda okurken oturum bitebilir. */
    @Volatile var oturumlar: List<Oturum> = emptyList(); private set

    @Synchronized fun ekle(o: Oturum) {
        if (o.anlar.isEmpty()) return
        val (g, s) = (oturumlar.filter { it.basi != o.basi } + o).sortedBy { it.basi }.partition { it.gunluk }
        var izli = 0
        // Günlük kayıtlar serbest eğitimi arşivden çıkarmaz. İzler en yeniden geriye doğru, sınır dolana dek durur.
        oturumlar = (s.takeLast(EN_COK) + g.takeLast(EN_COK)).sortedByDescending { it.basi }.map { q ->
            if (q.anlar.none { it.iz != null }) q else { izli += q.anlar.size; if (izli <= EN_COK_IZ || izli == q.anlar.size) q else Oturum(q.basi, q.isi, q.aci, q.anlar.map { An(it.z, it.bagli, it.oylar, foto = it.foto) }, q.gunluk, q.fotoGunleri) }
        }.reversed()
    }
    /** null: hepsi. */
    @Synchronized fun sil(isi: Int?, aci: Int?) { oturumlar = oturumlar.filterNot { (isi == null || it.isi == isi) && (aci == null || it.aci == aci) } }

    /** Bu işin ve açının bütün fotoğrafları silinen günleri artık konuşmaz. kalan: fotoğrafı duran günler. Dönüş: değişen var mı. */
    @Synchronized fun fotoKalan(isi: Int, aci: Int, kalan: Set<Long>): Boolean { var oldu = false
        oturumlar = oturumlar.map { o -> if (o.isi != isi || o.aci != aci || o.fotoGunleri.all { it in kalan }) o else { oldu = true; val k = o.fotoGunleri.indices.filter { o.fotoGunleri[it] in kalan }
            Oturum(o.basi, o.isi, o.aci, o.anlar.map { a -> An(a.z, a.bagli, a.oylar, a.iz, a.gomu, a.foto?.takeIf { k.isNotEmpty() }?.let { f -> FloatArray(k.size * 2) { f[k[it / 2] * 2 + it % 2] } }) }, o.gunluk, LongArray(k.size) { o.fotoGunleri[k[it]] }) } }; return oldu }

    /**
     * Verilen yanıtlarla ayarlanmış yumuşak etiketler. Kuralların güveni, benzerlik ve yanıtın kendi bölümüne yayılması yalnız bu yanıtlardan
     * çıkar; denetimlerin de yalnız bunlara denk gelenleri sayılır. oncelik: dağılmanın olağan sıklığı. hafiza: [EtiketModeli.hafiza]; doğal
     * anlarından yalnız bu yanıtlarınki, bir de kullanıcının onayladığı gösteriler kullanılır.
     *
     * gizli: üyeden saklanan ilk yanıtın saati. Ağların oyu yalnız ondan önceki anlarda sayılır: sonrakinde ağ o yanıtı öğrenmiş olabilir,
     * oyu onu üyeye taşırdı. Verilmezse ağlar hiç konuşmaz.
     * gorulmez: üyenin sınandığı günler. O gün çekilmiş fotoğraf ve o gün yapılmış gösteri, sınavdaki yanıtın oturuşunu ele verirdi, oya katılmaz.
     * gosteri: gösteriler de kullanılsın. Eğitim oturumlarında da sınanan üye için verilmez: oturumu güne göre ayrılmaz, kendi gösterisini öğrenirdi.
     */
    fun yumusak(yanitlar: List<Yanit>, denetim: EtiketDenetimi, oncelik: Float, hafiza: List<EtiketModeli.Hafiza> = emptyList(), gizli: Long = Long.MIN_VALUE, gosteri: Boolean = true, gorulmez: (Long) -> Boolean = { false }): List<Etiketi> {
        if (listOf(true, false).any { c -> yanitlar.none { it.dagilma == c } }) return emptyList()
        fun yaniti(z: Long): Int { val i = yanitlar.indexOfFirst { abs(z + SURE - it.z) < SURE / 2 }; return if (i >= 0) i else yanitlar.indexOfFirst { z >= it.z0 && z + SURE <= it.z } }
        val m = EtiketModeli(oncelik); val capalar = ArrayList<EtiketModeli.CapaOyu>()
        val onaylilar = onaylilar(yanitlar, hafiza.filter { it.dogal || gosteri && IleriGosterisi.gorunur(it, gorulmez) }, ::yaniti)
        class Is(val o: Oturum, val anlar: List<EtiketAni>, val oylar: List<FloatArray>, val yanit: List<Int>, val ek: FloatArray)
        val isler = oturumlar.map { o ->
            val izli = o.anlar.all { it.iz != null }
            val anlar = o.anlar.map { EtiketAni(sira(it.z, o), it.z, it.iz ?: BOS, it.gomu, it.bagli) }; val yanit = o.anlar.map { yaniti(it.z) }
            val oylar = o.anlar.map { if (it.z + SURE < gizli) it.oylar.copyOf() else AgGorusu.agsiz(it.oylar) }.onEachIndexed { i, q -> q[Etiketci.FOTO] = FotoTanigi.oy(o.anlar[i].foto, o.fotoGunleri, gorulmez) }; val capa = oylar.map { it.copyOf() }; var ek = FloatArray(anlar.size)
            if (izli) {
                val k = Komsuluk(onaylilar.map { q -> OnayliAn(q.iz, q.gomu, q.olay, q.dagilma, q.agirlik * if (q.oturum == o.basi) 1f else EtiketOturumu.ESKI_PAY * if (q.isi == o.isi && q.aci == o.aci) 1f else EtiketOturumu.BASKA_YER) }, anlar, oncelik)
                val b = BenzerlikOylari(k, oncelik, yanitlar.size >= EtiketModeli.KISISEL_YANIT)
                for (i in oylar.indices) b.serbest(i, oylar[i])
                val yeri = o.anlar.withIndex().associate { it.value.z to it.index }
                for ((j, q) in onaylilar.withIndex()) if (q.oturum == o.basi) yeri[q.z]?.let { b.onayli(j, capa[it]) }
                val olcek = IzOlcegi(anlar.map { it.iz }); val z = anlar.map { olcek.uygula(it.iz) }
                ek = EtiketBolumu.yay(anlar, z, EtiketBolumu.degisimler(anlar, z), yanit.filter { it >= 0 }.distinct().map { y -> val s = sira(yanitlar[y].z, o) + 1; EtiketCapasi(minOf(s - Akis.PENCERE, sira(yanitlar[y].z0, o)), s, yanitlar[y].dagilma, EtiketCapasi.Tur.SECILI) })
            }
            // Yanıtlanan anın kendi yanıtı, benzerliğin oyuna girmez: etiketçinin isabeti ondan ölçülür.
            // Uzun yanıt da en çok iki an sayılır.
            for (i in capa.indices) if (yanit[i] >= 0) capalar.add(EtiketModeli.CapaOyu(capa[i], yanitlar[yanit[i]].dagilma, minOf(0.5f, 1f / yanit.count { it == yanit[i] })))
            Is(o, anlar, oylar, yanit, ek)
        }
        if (listOf(true, false).any { c -> capalar.none { it.dagilma == c } }) return emptyList()
        val d = EtiketDenetimi().also { q -> q.notlar = denetim.notlar.filter { n -> yanitlar.any { abs(it.z - n.z) <= SURE } } }
        return isler.flatMap { q ->
            val s = m.ogren(q.anlar.indices.map { i -> val y = q.yanit[i]; EtiketModeli.Girdi(q.oylar[i], if (y < 0) q.ek[i] else if (yanitlar[y].dagilma) EtiketOturumu.SOZ else -EtiketOturumu.SOZ, y < 0) }, q.anlar, capalar)
            q.anlar.indices.filter { q.yanit[it] < 0 }.map { i -> val (p, w) = EtiketOturumu.tart(s.p[i], s.paylar.topla(q.oylar[i]), q.ek[i], d); Etiketi(q.o, q.anlar[i].z, p, w) }
        }
    }

    private class Onayli(val z: Long, val oturum: Long, val isi: Int, val aci: Int, val olay: Int, val dagilma: Boolean, val agirlik: Float, val iz: FloatArray, val gomu: FloatArray?)
    /** Verilen yanıtların anları: arşivdeki izinden, orada yoksa hafızadan. Gösterinin payı azdır. */
    private fun onaylilar(yanitlar: List<Yanit>, hafiza: List<EtiketModeli.Hafiza>, yaniti: (Long) -> Int): List<Onayli> {
        val l = ArrayList<Onayli>()
        for (o in oturumlar) for (a in o.anlar) if (a.iz != null) { val y = yaniti(a.z); if (y >= 0) l.add(Onayli(a.z, o.basi, o.isi, o.aci, y, yanitlar[y].dagilma, 1f, a.iz, a.gomu)) }
        val var0 = l.map { it.olay }.toSet(); val gosteri = HashMap<Long, Int>()
        fun ekle(h: EtiketModeli.Hafiza) { val y = if (h.dogal) yaniti(h.z) else yanitlar.size + gosteri.getOrPut(h.olay) { gosteri.size }
            if (y >= 0 && y !in var0) l.add(Onayli(h.z, 0L, h.isi, h.aci, y, if (h.dogal) yanitlar[y].dagilma else h.dagilma, if (h.dogal) 1f else EtiketCapasi.Tur.YONERGE.agirlik, h.iz, h.gomu)) }
        val (ileri, oteki) = hafiza.partition { it.ileri != null }; oteki.forEach(::ekle); IleriGosterisi.sigan(ileri, Komsuluk.EN_COK_ONAYLI - l.size).forEach(::ekle)
        return l
    }

    /** izli false: yedek için, izler yazılmaz. */
    fun yaz(izli: Boolean = true): ByteArray = IzDosyasi.yaz(IM, SURUM) { c ->
        val l = oturumlar
        c.writeInt(Etiketci.ADET); c.writeInt(l.size)
        for (o in l) { c.writeLong(o.basi); c.writeInt(o.isi); c.writeInt(o.aci); c.writeBoolean(o.gunluk); c.writeInt(o.anlar.size); c.writeInt(o.fotoGunleri.size); for (g in o.fotoGunleri) c.writeLong(g)
            for (a in o.anlar) { c.writeLong(a.z); c.writeBoolean(a.bagli); for (v in a.oylar) c.writeByte(if (v.isNaN()) YOK else (v * 10).roundToInt().coerceIn(-100, 100)); IzDosyasi.dizi(c, a.iz.takeIf { izli }); IzDosyasi.dizi(c, a.gomu.takeIf { izli }); IzDosyasi.dizi(c, a.foto) } }
    }

    companion object {
        /** 2: günlük kayıtlar ve izler. 3: ağların oyları. 4: fotoğraflara benzerlik. */
        const val SURUM = 4; private const val IM = 0x4f59_4c31
        /** Serbest eğitim ve günlük kayıt, ayrı ayrı. */
        const val EN_COK = 60
        /** İzi duran an: yaklaşık 13 saat, 2 MB. */
        const val EN_COK_IZ = 4_000
        private const val YOK = -128; private const val SURE = Akis.PENCERE * Akis.ADIM
        private val BOS = FloatArray(0)
        private fun sira(z: Long, o: Oturum) = ((z - o.basi) / Akis.ADIM).toInt()

        /** Bozuk ya da tanınmayan sürümse null. */
        fun oku(m: ByteArray): OyArsivi? = IzDosyasi.oku(m, IM, SURUM) { oku(it, true, true) } ?: IzDosyasi.oku(m, IM, 3) { oku(it, true) } ?: IzDosyasi.oku(m, IM, 2) { oku(it, true) } ?: IzDosyasi.oku(m, IM, 1) { oku(it, false) }
        private fun oku(c: DataInputStream, yeni: Boolean, fotolu: Boolean = false): OyArsivi {
            val adet = c.readInt(); require(Etiketci.adetUygun(adet))
            return OyArsivi().also { a -> a.oturumlar = List(c.readInt()) { val b = c.readLong(); val i = c.readInt(); val y = c.readInt(); val g = yeni && c.readBoolean()
                val n = c.readInt(); val fg = LongArray(if (fotolu) c.readInt().also { require(it in 0..FotoTanigi.EN_COK_GUN) } else 0) { c.readLong() }
                Oturum(b, i, y, List(n) { An(c.readLong(), c.readBoolean(), FloatArray(Etiketci.ADET) { if (it >= adet) Float.NaN else c.readByte().toInt().let { v -> if (v == YOK) Float.NaN else v / 10f } }, if (yeni) IzDosyasi.dizi(c, AnIzi.BOY) else null, if (yeni) IzDosyasi.dizi(c, Duyu.GOMU) else null, if (fotolu) IzDosyasi.dizi(c, fg.size * 2) else null) }, g, fg) } }
        }
    }
}

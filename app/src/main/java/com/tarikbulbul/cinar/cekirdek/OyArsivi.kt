package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Bitmiş serbest eğitimlerin anlarında kural etiketçilerinin oyları. Öğrencinin yumuşak etiketi buradan, her üye için yeniden çıkar:
 * yalnız o üyenin eğitimde gördüğü yanıtlarla. Benzerlik etiketçileri burada yoktur, onların oyunda bütün yanıtların izi vardır.
 *
 * Görüntü ve kullanıcının sözü yazılmaz. Android'e bağlı değildir.
 */
class OyArsivi {
    class An(val z: Long, val bagli: Boolean, val oylar: FloatArray)
    class Oturum(val basi: Long, val isi: Int, val aci: Int, val anlar: List<An>)
    /** Kullanıcının yanıtladığı an. z: son satırının saati. */
    class Yanit(val z: Long, val dagilma: Boolean)
    /** Bir anın yumuşak etiketi. z: ilk satırının saati. */
    class Etiketi(val oturum: Oturum, val z: Long, val p: Float, val agirlik: Float)

    /** Değişince yeni liste konur: eğitim arka planda okurken oturum bitebilir. */
    @Volatile var oturumlar: List<Oturum> = emptyList(); private set

    @Synchronized fun ekle(o: Oturum) { if (o.anlar.isNotEmpty()) oturumlar = (oturumlar.filter { it.basi != o.basi } + o).takeLast(EN_COK) }
    /** null: hepsi. */
    @Synchronized fun sil(isi: Int?, aci: Int?) { oturumlar = oturumlar.filterNot { (isi == null || it.isi == isi) && (aci == null || it.aci == aci) } }

    /**
     * Verilen yanıtlarla ayarlanmış yumuşak etiketler. Güven de yalnız bu yanıtlara denk gelen denetimlerden bulunur. oncelik: dağılmanın
     * olağan sıklığı.
     */
    fun yumusak(yanitlar: List<Yanit>, denetim: EtiketDenetimi, oncelik: Float): List<Etiketi> {
        val m = EtiketModeli(oncelik); val capalar = ArrayList<EtiketModeli.CapaOyu>(); val liste = oturumlar
        val bilinen = liste.map { o -> val s = HashMap<Int, Boolean>()
            for (y in yanitlar) for ((i, a) in o.anlar.withIndex()) if (abs(a.z + SURE - y.z) < SURE / 2) { s[i] = y.dagilma; capalar.add(EtiketModeli.CapaOyu(a.oylar, y.dagilma, 0.5f)) }
            s }
        if (listOf(true, false).any { c -> capalar.none { it.dagilma == c } }) return emptyList()
        val d = EtiketDenetimi().also { q -> q.notlar = denetim.notlar.filter { n -> yanitlar.any { abs(it.z - n.z) <= SURE } } }
        return liste.flatMapIndexed { k, o ->
            val anlar = o.anlar.map { EtiketAni(0, it.z, BOS, null, it.bagli) }
            val s = m.ogren(o.anlar.mapIndexed { i, a -> EtiketModeli.Girdi(a.oylar, 0f, i !in bilinen[k]) }, anlar, capalar)
            o.anlar.indices.filter { it !in bilinen[k] }.map { i -> val (p, w) = EtiketOturumu.tart(s.p[i], s.paylar.topla(o.anlar[i].oylar), 0f, d); Etiketi(o, o.anlar[i].z, p, w) }
        }
    }

    fun yaz(): ByteArray = IzDosyasi.yaz(IM, SURUM) { c ->
        val l = oturumlar
        c.writeInt(Etiketci.ADET); c.writeInt(l.size)
        for (o in l) { c.writeLong(o.basi); c.writeInt(o.isi); c.writeInt(o.aci); c.writeInt(o.anlar.size)
            for (a in o.anlar) { c.writeLong(a.z); c.writeBoolean(a.bagli); for (v in a.oylar) c.writeByte(if (v.isNaN()) YOK else (v * 10).roundToInt().coerceIn(-100, 100)) } }
    }

    companion object {
        const val SURUM = 1; private const val IM = 0x4f59_4c31
        /** Oturum. Üç saatlik biri yaklaşık 25 KB'tır. */
        const val EN_COK = 60
        private const val YOK = -128; private const val SURE = Akis.PENCERE * Akis.ADIM
        private val BOS = FloatArray(0)

        /** Bozuk ya da başka sürümse null. */
        fun oku(m: ByteArray): OyArsivi? = IzDosyasi.oku(m, IM, SURUM) { c ->
            require(c.readInt() == Etiketci.ADET)
            OyArsivi().also { a -> a.oturumlar = List(c.readInt()) { Oturum(c.readLong(), c.readInt(), c.readInt(), List(c.readInt()) { An(c.readLong(), c.readBoolean(), FloatArray(Etiketci.ADET) { c.readByte().toInt().let { v -> if (v == YOK) Float.NaN else v / 10f } }) }) } }
        }
    }
}

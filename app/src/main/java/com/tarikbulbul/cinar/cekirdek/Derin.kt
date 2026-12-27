package com.tarikbulbul.cinar.cekirdek

/** Biten bir derin çalışma. Süresi masada geçen toplamdır. ara: masadan uzakta geçen süre. */
class DerinKayit(val b: Long, val s: Long, val hedef: Int, val isi: Int, val masada: Long, val odak: Long, val engel: Int, val acilan: Int, val enUzun: Long = 0, val dagilma: Int = 0) {
    val ara: Long get() = (s - b - masada).coerceAtLeast(0)
}

/**
 * Derin çalışma modu. Masadan kalkınca süre duraklar, dönünce kaldığı yerden sürer. Sıfırlanmaz.
 * Yalnızca seçilen uygulamalar açılır. Ötekiler için bekleme gerekir ve her açışta bekleme iki katına çıkar.
 */
class Derin {
    var basi = 0L
        private set
    /** Dakika. 0: süresiz. */
    var hedef = 0
        private set
    /** Ölçüm, derin çalışmadan önce zaten sürüyor muydu. Öyleyse bitince ölçüm sürer. */
    var olcumVardi = false
        private set
    var engel = 0
        private set
    var acilan = 0
        private set
    private var hedefSoylendi = false
    private val gecici = HashMap<String, Long>()
    private var sonEngel = ""; private var sonGorulme = Long.MIN_VALUE / 2

    val surer: Boolean get() = basi > 0

    fun basla(t: Long, hedefDk: Int, olcumVar: Boolean) {
        basi = t; hedef = hedefDk; olcumVardi = olcumVar
        engel = 0; acilan = 0; hedefSoylendi = false; gecici.clear(); sonEngel = ""
    }

    /** Yarıda kesilen derin çalışma, saklanan hâlinden kaldığı yerden sürer. */
    fun surdur(m: String, sure: (Long) -> Long): Boolean {
        val p = m.split(' ').mapNotNull { it.toLongOrNull() }
        if (p.size != 5 || surer) return false
        basla(p[0], p[2].toInt(), false)
        engel = p[3].toInt(); acilan = p[4].toInt()
        hedefSoylendi = hedef > 0 && sure(basi) >= hedef * 60_000L
        return true
    }

    /** Hedef ilk kez dolduğunda bir kez true. Çalışma kendiliğinden bitmez. */
    fun hedefDoldu(sure: Long): Boolean {
        if (!surer || hedef == 0 || hedefSoylendi || sure < hedef * 60_000L) return false
        hedefSoylendi = true
        return true
    }

    /** Bitirmek için düğmeye kaç milisaniye basılmalı. Hedef dolmadan bitirmek daha zordur. */
    fun bitirmeBasisi(sure: Long): Int = if (hedef == 0) 3_000 else if (sure >= hedef * 60_000L) 1_200 else 5_000

    /** Kapalı bir uygulamayı açmadan önce beklenecek süre, saniye. */
    val bekleme: Int get() = (ILK_BEKLEME shl acilan.coerceAtMost(4)).coerceAtMost(EN_COK_BEKLEME)

    /**
     * Açık uygulamalardan engellenecek ilki, yoksa null. izinli: her zaman açık olanlar da içinde.
     * bosluk: o an hiçbir uygulama önde değil. Uygulama kendi ekranları arasında geçerken olur, perde bu arada inmez.
     */
    fun engellenecek(acik: Collection<String>, t: Long, bosluk: Boolean = false, izinli: (String) -> Boolean): String? {
        if (!surer) return null
        fun kapali(p: String) = !izinli(p) && (gecici[p] ?: 0L) <= t
        val p = acik.firstOrNull(::kapali)
        if (p == null) return sonEngel.takeIf { bosluk && it.isNotEmpty() && t - sonGorulme in 0..BOSLUK && kapali(it) }
        // Aynı uygulama birkaç saniye içinde yeniden görünürse aynı denemedir.
        if (p != sonEngel || t - sonGorulme !in 0..AYNI_DENEME) engel++
        sonEngel = p; sonGorulme = t
        return p
    }

    /** Bekleme doldu, kullanıcı yine de açtı. Süre bitip perde geri inince bu yeni bir deneme sayılmaz. */
    fun yineAc(paket: String, t: Long) { acilan++; gecici[paket] = t + GECICI_SURE; sonEngel = paket; sonGorulme = t + GECICI_SURE }

    /** Yine de açılan uygulamalardan ekranda olanın kalan süresi. Yoksa 0. */
    fun kalan(acik: List<String>, t: Long): Long = acik.maxOfOrNull { (gecici[it] ?: 0L) - t }?.coerceAtLeast(0) ?: 0

    /** Perde kısa süre kalkar ki üstteki pencere kapatılabilsin. */
    fun arala(paket: String, t: Long) { gecici[paket] = maxOf(gecici[paket] ?: 0L, t + 8_000L) }

    /** enUzun: kesintisiz en uzun odak. Bu ikisi yalnızca bitiş özetinde görünür. */
    fun bitir(son: Long, isi: Int, masada: Long, odak: Long, enUzun: Long = 0, dagilma: Int = 0): DerinKayit {
        val k = DerinKayit(basi, maxOf(son, basi), hedef, isi, masada, odak, engel, acilan, enUzun, dagilma)
        basi = 0L; gecici.clear()
        return k
    }

    /** Uygulama kapanırsa kaybolmasın diye saklanan hâl. */
    fun yaz(t: Long): String? = if (surer) "$basi $t $hedef $engel $acilan" else null

    companion object {
        const val GECICI_SURE = 3 * 60_000L
        const val ILK_BEKLEME = 20
        const val BOSLUK = 5_000L
        const val AYNI_DENEME = 10_000L
        const val EN_COK_BEKLEME = 180

        /** yaz() ile saklanan yarım kaydı okur. masada ve odak dışarıdan hesaplanır. */
        fun oku(m: String, isi: Int, olc: (Long, Long) -> Pair<Long, Long>): DerinKayit? {
            val p = m.split(' ').mapNotNull { it.toLongOrNull() }
            if (p.size != 5) return null
            val (ma, od) = olc(p[0], p[1])
            if (ma < EN_KISA) return null
            return DerinKayit(p[0], p[1], p[2].toInt(), isi, ma, od, p[3].toInt(), p[4].toInt())
        }

        /** Bundan kısa süren kaydedilmez. */
        const val EN_KISA = 60_000L

        /** Aralıkların [b, s] içinde kalan toplamı. */
        fun icindeki(l: List<Dilim>, b: Long, s: Long): Long = l.sumOf { (minOf(it.s, s) - maxOf(it.b, b)).coerceAtLeast(0) }
    }
}

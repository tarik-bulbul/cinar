package com.tarikbulbul.cinar.cekirdek

/** Biten bir derin çalışma. Süre, kişi kalksa da kesilmez. masada ve odak bunun içindeki ölçülen süreler. */
class DerinKayit(val b: Long, val s: Long, val hedef: Int, val isi: Int, val masada: Long, val odak: Long, val engel: Int, val acilan: Int) {
    val sure: Long get() = s - b
}

/**
 * Derin çalışma modu. Süre başlangıçtan bitişe kesintisiz sayılır.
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
    private var sonEngel = ""

    val surer: Boolean get() = basi > 0

    fun basla(t: Long, hedefDk: Int, olcumVar: Boolean) {
        basi = t; hedef = hedefDk; olcumVardi = olcumVar
        engel = 0; acilan = 0; hedefSoylendi = false; gecici.clear(); sonEngel = ""
    }

    fun sure(t: Long): Long = if (surer) (t - basi).coerceAtLeast(0) else 0

    /** Hedef ilk kez dolduğunda bir kez true. Çalışma kendiliğinden bitmez. */
    fun hedefDoldu(t: Long): Boolean {
        if (!surer || hedef == 0 || hedefSoylendi || sure(t) < hedef * 60_000L) return false
        hedefSoylendi = true
        return true
    }

    /** Bitirmek için düğmeye kaç milisaniye basılmalı. Hedef dolmadan bitirmek daha zordur. */
    fun bitirmeBasisi(t: Long): Int = if (hedef == 0) 3_000 else if (sure(t) >= hedef * 60_000L) 1_200 else 5_000

    /** Kapalı bir uygulamayı açmadan önce beklenecek süre, saniye. */
    val bekleme: Int get() = (ILK_BEKLEME shl acilan.coerceAtMost(4)).coerceAtMost(EN_COK_BEKLEME)

    /** Açık uygulamalardan engellenecek ilki, yoksa null. izinli: her zaman açık olanlar da içinde. */
    fun engellenecek(acik: Collection<String>, t: Long, izinli: (String) -> Boolean): String? {
        if (!surer) return null
        val p = acik.firstOrNull { !izinli(it) && (gecici[it] ?: 0L) <= t }
        // Perde kapanıp yeniden açılmadıkça aynı deneme bir kez sayılır.
        if (p != null && p != sonEngel) engel++
        sonEngel = p ?: ""
        return p
    }

    /** Bekleme doldu, kullanıcı yine de açtı. */
    fun yineAc(paket: String, t: Long) { acilan++; gecici[paket] = t + GECICI_SURE; sonEngel = "" }

    fun bitir(son: Long, isi: Int, masada: Long, odak: Long): DerinKayit {
        val k = DerinKayit(basi, maxOf(son, basi), hedef, isi, masada, odak, engel, acilan)
        basi = 0L; gecici.clear()
        return k
    }

    /** Uygulama kapanırsa kaybolmasın diye saklanan hâl. */
    fun yaz(t: Long): String? = if (surer) "$basi $t $hedef $engel $acilan" else null

    companion object {
        const val GECICI_SURE = 3 * 60_000L
        const val ILK_BEKLEME = 20
        const val EN_COK_BEKLEME = 180

        /** yaz() ile saklanan yarım kaydı okur. masada ve odak dışarıdan hesaplanır. */
        fun oku(m: String, isi: Int, olc: (Long, Long) -> Pair<Long, Long>): DerinKayit? {
            val p = m.split(' ').mapNotNull { it.toLongOrNull() }
            if (p.size != 5 || p[1] - p[0] < EN_KISA) return null
            val (ma, od) = olc(p[0], p[1])
            return DerinKayit(p[0], p[1], p[2].toInt(), isi, ma, od, p[3].toInt(), p[4].toInt())
        }

        const val EN_KISA = 60_000L

        /** Aralıkların [b, s] içinde kalan toplamı. */
        fun icindeki(l: List<Dilim>, b: Long, s: Long): Long = l.sumOf { (minOf(it.s, s) - maxOf(it.b, b)).coerceAtLeast(0) }
    }
}

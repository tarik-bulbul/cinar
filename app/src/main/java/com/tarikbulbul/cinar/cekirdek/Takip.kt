package com.tarikbulbul.cinar.cekirdek

/** m = masada, d = dışarıda. Zamanlar milisaniye. */
data class Dilim(val t: Char, val b: Long, var s: Long) {
    val sure: Long get() = s - b
}

enum class Durum { BOSTA, ARANIYOR, MASADA, DISARIDA, DURAKLATILDI }

/** Süre hesabı. Kamerayı bilmez. Sadece "şu an görünüyor mu?" bilgisini alır. */
class Takip(var tolerans: Long = 60_000L, private val bildir: (Olay, Long) -> Unit = { _, _ -> }) {

    enum class Olay { BASLADI, OTURDU, DONDU, AYRILDI, KISA_DONUS, BOSLUK, DURAKLATILDI, DEVAM, DURDU }

    class Anlik(val durum: Durum, val seri: Long, val disarida: Long, val kayip: Boolean)

    var durum = Durum.BOSTA
        private set
    var acik: Dilim? = null
        private set
    val kapanan = ArrayList<Dilim>()

    private var sonGorulme = 0L
    private var sonIsle = 0L
    private var aday = -1L
    private var arayisBasi = 0L
    private var birlesebilir = false

    fun yukle(eski: List<Dilim>) {
        kapanan.clear()
        kapanan.addAll(eski)
        birlesebilir = true
    }

    fun basla(simdi: Long) {
        durum = Durum.ARANIYOR
        aramayaBasla(simdi)
        bildir(Olay.BASLADI, 0)
    }

    fun duraklat(simdi: Long) {
        if (durum == Durum.BOSTA || durum == Durum.DURAKLATILDI) return
        kapat(simdi)
        durum = Durum.DURAKLATILDI
        birlesebilir = true
        bildir(Olay.DURAKLATILDI, 0)
    }

    fun devam(simdi: Long) {
        if (durum != Durum.DURAKLATILDI) return
        durum = Durum.ARANIYOR
        aramayaBasla(simdi)
        bildir(Olay.DEVAM, 0)
    }

    fun durdur(simdi: Long) {
        if (durum == Durum.BOSTA) return
        kapat(simdi)
        durum = Durum.BOSTA
        birlesebilir = false
        bildir(Olay.DURDU, 0)
    }

    fun isle(simdi: Long, gorunuyor: Boolean) {
        if (durum == Durum.BOSTA || durum == Durum.DURAKLATILDI) return
        val bosluk = simdi - sonIsle
        if (bosluk > KOR_ESIK && bosluk > tolerans) korAralik(simdi, bosluk)
        sonIsle = simdi

        if (!gorunuyor) aday = -1 else if (aday < 0) aday = simdi
        val onayli = gorunuyor && simdi - aday >= ONAY

        when (durum) {
            Durum.ARANIYOR -> {
                if (onayli) {
                    masayaGec(aday, simdi, -1)
                } else if (!gorunuyor && simdi - arayisBasi >= tolerans) {
                    ac('d', arayisBasi, simdi)
                    durum = Durum.DISARIDA
                    bildir(Olay.AYRILDI, 0)
                }
            }
            Durum.MASADA -> {
                val yokluk = simdi - sonGorulme
                if (gorunuyor && (yokluk < KAYIP || onayli)) {
                    sonGorulme = simdi
                    acik?.s = simdi
                    if (yokluk >= KAYIP) bildir(Olay.KISA_DONUS, yokluk)
                } else if (!gorunuyor && yokluk >= tolerans) {
                    val bitis = sonGorulme
                    val oturus = bitis - (acik?.b ?: bitis)
                    dilimiYaz(bitis)
                    ac('d', bitis, simdi)
                    durum = Durum.DISARIDA
                    bildir(Olay.AYRILDI, oturus)
                }
            }
            Durum.DISARIDA -> {
                val a = acik
                if (onayli && a != null) {
                    val donus = maxOf(aday, a.b)
                    dilimiYaz(donus)
                    masayaGec(donus, simdi, donus - a.b)
                } else if (!gorunuyor) {
                    a?.s = simdi
                }
            }
            else -> Unit
        }
    }

    fun anlik(simdi: Long): Anlik {
        val a = acik ?: return Anlik(durum, 0, 0, false)
        return when (durum) {
            Durum.MASADA -> {
                val kayip = simdi - sonGorulme >= KAYIP
                Anlik(durum, (if (kayip) sonGorulme else simdi) - a.b, 0, kayip)
            }
            Durum.DISARIDA -> Anlik(durum, 0, simdi - a.b, false)
            else -> Anlik(durum, 0, 0, false)
        }
    }

    /** Süren dilimin şu anki hâli. */
    fun suren(simdi: Long): Dilim? {
        val a = acik ?: return null
        val s = when {
            durum == Durum.MASADA -> if (simdi - sonGorulme >= KAYIP) sonGorulme else simdi
            durum == Durum.DISARIDA && simdi - sonIsle <= KOR_ESIK -> simdi
            else -> a.s
        }
        return Dilim(a.t, a.b, maxOf(s, a.b))
    }

    /** b anından bu yana masada geçen toplam süre. */
    fun masada(b: Long, simdi: Long): Long {
        var top = suren(simdi)?.takeIf { it.t == 'm' }?.let { minOf(it.s, simdi) - maxOf(it.b, b) }?.coerceAtLeast(0) ?: 0
        for (i in kapanan.indices.reversed()) {
            val k = kapanan[i]
            if (k.s <= b) break
            if (k.t == 'm') top += (minOf(k.s, simdi) - maxOf(k.b, b)).coerceAtLeast(0)
        }
        return top
    }

    fun hepsi(simdi: Long): List<Dilim> = suren(simdi)?.let { kapanan + it } ?: kapanan.toList()

    private fun aramayaBasla(simdi: Long) {
        arayisBasi = simdi
        sonIsle = simdi
        aday = -1
    }

    private fun korAralik(simdi: Long, bosluk: Long) {
        if (acik != null) dilimiYaz(if (durum == Durum.MASADA) sonGorulme else sonIsle)
        durum = Durum.ARANIYOR
        arayisBasi = simdi
        aday = -1
        bildir(Olay.BOSLUK, bosluk)
    }

    private fun masayaGec(b: Long, simdi: Long, disarida: Long) {
        ac('m', b, simdi)
        durum = Durum.MASADA
        sonGorulme = simdi
        if (disarida < 0) bildir(Olay.OTURDU, 0) else bildir(Olay.DONDU, disarida)
    }

    private fun ac(t: Char, b: Long, s: Long) {
        // Duraklatma ya da uygulamanın yeniden açılması gibi kısa aralar aynı oturuşu bölmez.
        val son = kapanan.lastOrNull()
        if (birlesebilir && son != null && son.t == t && b >= son.s && b - son.s <= tolerans) {
            kapanan.removeAt(kapanan.size - 1)
            acik = Dilim(t, son.b, s)
        } else {
            acik = Dilim(t, b, s)
        }
        birlesebilir = true
    }

    private fun dilimiYaz(bitis: Long) {
        val a = acik ?: return
        a.s = bitis
        if (a.sure >= 1000) kapanan.add(a)
        acik = null
    }

    private fun kapat(simdi: Long) {
        if (acik == null) return
        val bitis = when {
            durum == Durum.MASADA && simdi - sonGorulme >= KAYIP -> sonGorulme
            durum == Durum.DISARIDA && simdi - sonIsle > KOR_ESIK -> sonIsle
            else -> simdi
        }
        dilimiYaz(bitis)
    }

    companion object {
        const val KAYIP = 5_000L
        private const val ONAY = 1_500L
        const val KOR_ESIK = 20_000L
    }
}

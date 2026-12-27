package com.tarikbulbul.horoz.cekirdek

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Locale

/** Alarmı kapatmak için yapılacak işler. secenek: kolay, orta, zor. */
enum class Gorev(val ad: String, val secenek: List<String>) {
    MATEMATIK("Matematik", listOf("3 işlem", "4 işlem", "5 işlem")),
    SALLA("Sallama", listOf("20 kez", "40 kez", "70 kez")),
    SELFIE("Selfie", listOf("1 yüz", "2 yüz", "3 yüz")),
    HAFIZA("Hafıza", listOf("2 tur", "3 tur", "4 tur")),
    SIRA("Sayı avı", listOf("9 sayı", "16 sayı", "25 sayı")),
    ADIM("Adım", listOf("15 adım", "30 adım", "60 adım")),
}

data class Secim(val gorev: Gorev, val zorluk: Int = 1)

data class Alarm(
    val id: Int,
    val saat: Int = 7,
    val dakika: Int = 0,
    /** bit 0 pazartesi … bit 6 pazar. 0 ise bir kez çalar. */
    val gunler: Int = 0,
    val acik: Boolean = true,
    val etiket: String = "",
    val gorevler: List<Secim> = listOf(Secim(Gorev.MATEMATIK), Secim(Gorev.SALLA), Secim(Gorev.SELFIE, 0)),
    val ses: String = "safak",
    val seviye: Int = 80,
    val yavas: Boolean = true,
    val titresim: Boolean = true,
    /** Kaç kez ertelenebilir. */
    val erteleme: Int = 0,
    /** Kapandıktan kaç dakika sonra "Uyanık mısın?" diye sorulur. 0: sorulmaz. */
    val yokla: Int = 5,
    /** Atlanacak günün epochDay değeri, yoksa -1. */
    val atla: Long = -1,
) {
    val yazi: String get() = "%02d:%02d".format(Locale.ROOT, saat, dakika)

    fun sonraki(simdi: ZonedDateTime, atlamadan: Boolean = false): ZonedDateTime? {
        if (!acik) return null
        for (g in 0L..14L) {
            val gun = simdi.toLocalDate().plusDays(g)
            if (gunler != 0 && gunler shr (gun.dayOfWeek.value - 1) and 1 == 0) continue
            if (!atlamadan && gunler != 0 && gun.toEpochDay() == atla) continue
            // Yaz saati boşluğuna denk gelirse java.time ileri kaydırır.
            val an = gun.atTime(saat, dakika).atZone(simdi.zone)
            if (an.isAfter(simdi)) return an
        }
        return null
    }

    fun atlaniyor(bugun: LocalDate) = gunler != 0 && atla >= bugun.toEpochDay()

    fun gunYazisi(): String = when (gunler) {
        0 -> "Bir kez"
        127 -> "Her gün"
        31 -> "Hafta içi"
        96 -> "Hafta sonu"
        else -> GUN.filterIndexed { i, _ -> gunler shr i and 1 == 1 }.joinToString(" ")
    }

    companion object {
        val GUN = listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")

        fun enYakin(liste: List<Alarm>, simdi: ZonedDateTime): Pair<Alarm, ZonedDateTime>? =
            liste.mapNotNull { a -> a.sonraki(simdi)?.let { a to it } }.minByOrNull { it.second.toInstant() }

        /** "8 sa 12 dk sonra" */
        fun kalan(simdi: ZonedDateTime, an: ZonedDateTime): String {
            val dk = (Duration.between(simdi, an).seconds + 59) / 60
            val g = dk / 1440
            val s = dk % 1440 / 60
            val d = dk % 60
            return listOfNotNull(
                if (g > 0) "$g gün" else null,
                if (s > 0) "$s sa" else null,
                if (d > 0 && g == 0L) "$d dk" else null,
            ).ifEmpty { listOf("1 dk") }.joinToString(" ") + " sonra"
        }
    }
}

/** Zil sesi: ilgilenince kısılır, bırakınca geri yükselir. */
object ZilKurali {
    const val KISIK = 0.2f

    /** Bu kadar süre hiçbir şey yapılmazsa ses geri açılır. */
    fun sabir(g: Gorev?): Long = when (g) {
        null -> 0
        Gorev.MATEMATIK -> 25_000
        Gorev.SALLA, Gorev.ADIM -> 10_000
        Gorev.SELFIE -> 45_000
        Gorev.HAFIZA, Gorev.SIRA -> 15_000
    }

    /** 0..1 arası ses. gecen: zilin süresi, bos: son hareketten beri geçen süre. */
    fun ses(g: Gorev?, gecen: Long, bos: Long, yavas: Boolean): Float =
        if (g != null && bos < sabir(g)) KISIK
        else if (yavas) (0.15f + gecen / 40_000f * 0.85f).coerceIn(0.15f, 1f) else 1f
}

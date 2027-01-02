package com.tarikbulbul.cinar.cekirdek

import kotlin.math.max

/**
 * Derin ağın eğitim günlüğü ve eğitim vakti. Saat geri alınmış olabilir: gelecekte görünen kayıt "az önce eğitildi" sayılmaz,
 * yoksa saat o ana yetişene kadar öğrenme dururdu.
 */
object AgTakvim {
    /** Bir eğitim denemesi. sure: milisaniye, bilinmiyorsa -1. */
    class Not(val z: Long, val haftalik: Boolean, val neden: Int, val odak: AgModeli.Sayi, val dagilma: AgModeli.Sayi, val gunYeter: Boolean, val sure: Long)

    /** Süresi yazılmamış sekiz alanlı eski kayıt da okunur. */
    fun oku(m: String?): List<Not> = m?.split('|')?.mapNotNull { s ->
        val p = s.split(' ').map { it.toLongOrNull() ?: return@mapNotNull null }; if (p.size != 8 && p.size != 9) return@mapNotNull null
        Not(p[0], p[1] == 1L, p[2].toInt(), AgModeli.Sayi(p[3].toInt(), p[4].toInt()), AgModeli.Sayi(p[5].toInt(), p[6].toInt()), p[7] == 1L, p.getOrElse(8) { -1L })
    } ?: emptyList()

    /** Son kayıtlar ve son baştan eğitim: vakit onlara göre hesaplanır. */
    fun yaz(l: List<Not>): String = (l.dropLast(EN_COK).filter(::tamMi).takeLast(1) + l.takeLast(EN_COK)).joinToString("|") { "${it.z} ${if (it.haftalik) 1 else 0} ${it.neden} ${it.odak.dogru} ${it.odak.n} ${it.dagilma.dogru} ${it.dagilma.n} ${if (it.gunYeter) 1 else 0} ${it.sure}" }
    private fun tamMi(n: Not) = n.haftalik && n.neden != AgEgitimi.Neden.AZ_ORNEK.ordinal

    /** Eğitime giren yanıtların izi. Sırası önemsizdir; bir yanıt eklenince ya da silinince değişir. */
    fun iz(yanitlar: List<Long>): String = "${yanitlar.size} ${yanitlar.sum()}"
    /**
     * Serbest eğitimde eğitim vakti: gün ve saat sınırı yok, yalnız yeni yanıt beklenir. iz: son denenen verinin izi. Aynı yanıtlarla yeni aday
     * denenmez, yoksa biri saklanmış sınavı şansla geçerdi. İz daha yazılmadıysa yeni yanıtı günlük söyler.
     */
    fun serbestVakti(l: List<Not>, yanitlar: List<Long>, t: Long, iz: String?): Boolean =
        if (iz != null) yanitlar.isNotEmpty() && iz(yanitlar) != iz else { val son = l.lastOrNull { it.z <= t }?.z ?: 0L; yanitlar.any { it > son && it <= t } }

    /**
     * Serbest eğitimde yeni yanıt olmadan baştan eğitimin vakti: etiketsiz alıştırma son baştan eğitimden beri belirgin ilerledi. En çok günde bir.
     * an: alıştırmanın vardığı hedefteki etiketsiz an sayısı, 0: daha kullanılamaz. once: son denenen baştan eğitimdeki sayı, null: bilinmiyor.
     */
    fun onVakti(l: List<Not>, yanitlar: List<Long>, t: Long, an: Long, once: Long?): Boolean = an > 0 && yanitlar.isNotEmpty() && (once == null || an > once && an >= once + once / 4) &&
        l.none { tamMi(it) && Analiz.gunBasi(it.z) == Analiz.gunBasi(t) }

    /** İnce ayarın vakti: son eğitimden beri en az üç yeni yanıt var, üstünden iki saat geçti ve o gün altı kez eğitilmedi. */
    fun gunlukVakti(l: List<Not>, yanitlar: List<Long>, t: Long): Boolean { val q = l.filter { it.z <= t }; val son = q.lastOrNull(); val gun = Analiz.gunBasi(t)
        return (son == null || t - son.z >= ARA && q.count { Analiz.gunBasi(it.z) == gun } < GUNDE) && yanitlar.count { it > (son?.z ?: 0L) && it <= t } >= YENI }

    /**
     * Baştan eğitimin vakti: yeni hafta başladı; ya da son baştan eğitimden beri yanıtların dörtte biri kadar yenisi geldi ya da
     * üst üste çok ince ayar yapıldı, bu ikisinde en çok günde bir. İnce ayar eskiye bağlı kaldığı için uzun süre tek başına yetmez.
     * serbest: serbest eğitim sürüyor, günde bir sınırı yoktur.
     */
    fun haftalikVakti(l: List<Not>, t: Long, yanitlar: List<Long> = emptyList(), serbest: Boolean = false): Boolean { val son = l.lastOrNull(::tamMi) ?: return true
        if (Ani.haftasi(son.z) != Ani.haftasi(t)) return true; if (son.z > t || !serbest && Analiz.gunBasi(son.z) == Analiz.gunBasi(t)) return false
        val yeni = yanitlar.count { it > son.z && it <= t }; return yeni >= max(EN_AZ_YENI, (yanitlar.count { it <= son.z } * 0.25f).toInt()) || l.count { !it.haftalik && it.z > son.z } >= EN_COK_INCE }

    private const val YENI = 3; private const val EN_COK = 200; private const val ARA = 2 * 3_600_000L; private const val GUNDE = 6; private const val EN_AZ_YENI = 12; private const val EN_COK_INCE = 14
}

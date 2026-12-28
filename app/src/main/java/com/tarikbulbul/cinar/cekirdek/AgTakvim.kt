package com.tarikbulbul.cinar.cekirdek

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

    fun yaz(l: List<Not>): String = l.takeLast(EN_COK).joinToString("|") { "${it.z} ${if (it.haftalik) 1 else 0} ${it.neden} ${it.odak.dogru} ${it.odak.n} ${it.dagilma.dogru} ${it.dagilma.n} ${if (it.gunYeter) 1 else 0} ${it.sure}" }

    /** Günlük eğitimin vakti: o gün daha eğitilmedi ve son eğitimden beri en az üç yeni yanıt var. */
    fun gunlukVakti(l: List<Not>, yanitlar: List<Long>, t: Long): Boolean { val son = l.lastOrNull { it.z <= t }
        return (son == null || Analiz.gunBasi(son.z) != Analiz.gunBasi(t)) && yanitlar.count { it > (son?.z ?: 0L) && it <= t } >= YENI }

    /** Bu hafta baştan eğitim yapılmadı. */
    fun haftalikVakti(l: List<Not>, t: Long): Boolean = l.lastOrNull { it.haftalik && it.neden != AgEgitimi.Neden.AZ_ORNEK.ordinal }.let { it == null || Ani.haftasi(it.z) != Ani.haftasi(t) }

    private const val YENI = 3; private const val EN_COK = 40
}

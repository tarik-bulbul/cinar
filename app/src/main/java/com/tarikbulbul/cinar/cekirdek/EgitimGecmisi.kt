package com.tarikbulbul.cinar.cekirdek

import kotlin.math.abs
import kotlin.math.max

/**
 * Akış dosyasının bir bölümü: tek bir ileri ya da serbest eğitim. b: dosyadaki ilk satırı, n: satır sayısı, dagilma: bunun kaçı gösterilen dağılma,
 * iz: içeriğin izi. Dosyaya ekleme yapılınca ya da başka bir eğitim silinince an, sira, n ve iz değişmez.
 */
class EgitimOturumu(val an: Long, val sira: Int, val b: Int, val n: Int, val dagilma: Int, val iz: Int) {
    val kimlik: String get() = "$an-$sira-$n-${Integer.toHexString(iz)}"
    val sure: Long get() = n * Akis.ADIM
    /** Baştan sona bilerek dağılma, [Akis.Oturum.gosteri]. */
    val gosteri: Boolean get() = dagilma >= n
}

/**
 * Bir ileri eğitimin akış dosyasında bulunmayanları, kalıcı eğitimin metninde durur. iz ve n hangi bölüm olduğunu söyler. tarih: sonucun anı.
 * basi: bu uygulama açılışında başladığı an; z0, z1: öğrencinin kaydının ilk ve son saati. Üçü de bilinmiyorsa 0.
 * calisma, dagilma: o günkü sınavın yüzdeleri, yoksa -1.
 */
class EgitimSonucu(val iz: Int, val n: Int, val tarih: Long, val basi: Long, val z0: Long, val z1: Long, val calisma: Int = -1, val dagilma: Int = -1, /** [AYNI], [KARE], [BILINMIYOR] ya da sınandığı ayrı eğitim sayısı. */ val sinav: Int = BILINMIYOR) {
    fun sinavli(t: Long, c: Int, d: Int, s: Int) = EgitimSonucu(iz, n, t, basi, z0, z1, c, d, s)
    fun yaz() = "$tarih $iz $n $basi $z0 $z1 $calisma $dagilma $sinav"
    companion object {
        const val AYNI = 0; const val KARE = -2; const val BILINMIYOR = -3
        fun oku(m: String): EgitimSonucu? { val p = m.split(' ').map { it.toLongOrNull() ?: return null }; return if (p.size != 9) null else EgitimSonucu(p[1].toInt(), p[2].toInt(), p[0], p[3], p[4], p[5], p[6].toInt(), p[7].toInt(), p[8].toInt()) }
    }
}

/** Eğitim geçmişinin eşleme kuralları: yalnız kesin olan eşleşir, kesin olmayan hiçbir şey silinmez. */
object EgitimGecmisi {
    /**
     * Zamanla eşleme kesin mi. İki ileri eğitim üst üste binmez, öyleyse bitişten geriye kaydın süresi kadar zaman yalnız bu eğitimindir.
     * Anı bilinmeyen eski eğitimde ve aynı zamanı paylaşan bir bölüm daha varsa (birleştirilmiş kayıt) kesin değildir.
     */
    fun kesin(o: EgitimOturumu, digerleri: List<EgitimOturumu>): Boolean = o.an > 0 && digerleri.none { it.an > 0 && abs(it.an - o.an) < max(o.sure, it.sure) }

    /** Eğitimin kalıcı örnekleri. Çağıran önce [kesin] olduğuna bakar. Fotoğraf etiketi kullanıcının sözüdür, eğitimle gitmez. */
    fun ornekleri(l: List<Blok>, o: EgitimOturumu, s: EgitimSonucu?): Set<Blok> {
        val ileri = l.filter { it.ileri && if (s != null && s.basi > 0) it.son == o.an else o.an - it.son in 0 until o.sure }
        if (ileri.distinctBy { it.son }.size > 1) return emptySet()
        // Dağılma bölümünün bakış örneği. Yinelenmişse başka bir günün örneği de olabilir, kalır.
        return (ileri + if (s == null || s.basi == 0L) emptyList() else l.filter { it.tur == Blok.Tur.KOTU && it.tekrar == 1 && it.son in s.basi..o.an }).toSet()
    }

    /** 4.10'a dek yalnız son eğitimin özeti tutuluyordu. Dosyanın son bölümüyle süresi tutuyorsa onundur; sınavının türü bilinmez. */
    fun ozetten(z: LongArray?, son: EgitimOturumu?): EgitimSonucu? {
        if (z == null || son == null || z[0] <= 0 || z[0] < son.an) return null
        val dk = (son.n - son.dagilma) / 300f
        return if (dk < z[1] * 0.8f || dk > z[1] * 1.3f + 1) null else EgitimSonucu(son.iz, son.n, z[0], 0, 0, 0, z[4].toInt(), z[5].toInt())
    }
}

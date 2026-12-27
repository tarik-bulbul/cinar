package com.tarikbulbul.cinar.cekirdek

import java.util.BitSet
import kotlin.math.max

/**
 * İleri eğitim: bir saatlik, kullanıcının başlattığı bir bölüm.
 *
 * 1. CALISMA. Görülen her kare en yakın gruba yazılır, benzeri yoksa yeni grup açılır. Grup, gerçek bir karedir: bakış,
 *    baş, boyun, gövde, kollar ve yakınlık birlikte. Farklı duruşların ölçüleri hiçbir zaman karışmaz, ortalama alınmaz.
 * 2. ETIKET. Az tanıklı ve rastgele seçilmiş farklı kareler kullanıcıya gösterilir.
 * 3. KOTU. Aynı açıda kısa süre bilerek dağılınır.
 * Sonra hesap: kabul edilen her grup tek kareyle temsil edilir. 15 dakikalık duruş ile 25 dakikalık duruş eşittir.
 *
 * bilinen: bu açıda daha önce ileri eğitimle öğrenilen kareler. Benzeri yeniden eklenmez, yalnız eksik tamamlanır.
 */
class Ileri(val hibrit: Boolean, private val bilinen: List<FloatArray> = emptyList()) {
    enum class Asama { CALISMA, ETIKET, KOTU }

    class Grup(val no: Int, val z: FloatArray, val ilkDk: Int) {
        var sayi = 0
        /** Bunların kaçı bilinen çalışma yerinin içindeydi. */
        var icSayi = 0
        /** Çalışma yerinin dışında geçen, bu grubun da görüldüğü en uzun kesintisiz süre, saniye. */
        var enUzunDis = 0
        /** Görüldüğü dakikalar. */
        val dakika = BitSet()
        /** Kullanıcının etiketi. true: dağılma, null: etiket yok. */
        var etiket: Boolean? = null
        /** Etiketi kullanıcı bu kareye mi verdi, yoksa benzerinden mi geçti. */
        var dogrudan = false
        var soruldu = false
    }

    var asama = Asama.CALISMA
        private set
    val gruplar = ArrayList<Grup>()
    val kotuGruplar = ArrayList<Grup>()
    var sureMs = 0L
        private set
    var kotuMs = 0L
        private set
    /** Önceki ileri eğitimde zaten bilinen kare sayısı. */
    var bilinenSayi = 0
        private set
    private var no = 0
    /** Yarıdan sürdürüldüyse önceki oturumun son grubu. */
    private var ilkNo = 0
    private var haric = 0L
    private var sonSoruMs = 0L
    private class Atama(val t: Long, val g: Grup, val yeniDk: Int, val ic: Boolean)
    private val sonAtamalar = ArrayDeque<Atama>()
    // Çalışma yerinin dışına süren bakış
    private var disBasi = -1L; private var disSon = 0L; private val disGruplar = HashSet<Grup>()

    private fun disBitir() { if (disBasi >= 0) { val s = ((disSon - disBasi) / 1000).toInt(); for (g in disGruplar) g.enUzunDis = max(g.enUzunDis, s) }; disBasi = -1; disGruplar.clear() }

    /** Çalışma karesi. disarida: bakış haritasına göre çalışma yerinin dışında. Görüntüsü istenen grup varsa onu döndürür: kare en az üç kez görülmüş, demek ki rastlantı değildir. */
    fun kare(t: Long, dt: Long, z: FloatArray, disarida: Boolean): Grup? {
        if (asama != Asama.CALISMA || t < haric) return null
        sureMs += dt
        while (sonAtamalar.isNotEmpty() && t - sonAtamalar.first().t > ONCE) sonAtamalar.removeFirst()
        val dk = (sureMs / DAKIKA).toInt()
        // Bir iki karelik içeri düşme, süren bakışı bölmez.
        if (disBasi >= 0 && t - disSon > 1_500) disBitir()
        if (disarida) { if (disBasi < 0) disBasi = t; disSon = t }
        val g = enYakin(gruplar, z) ?: run {
            if (Kare.enYakin2(bilinen, z) <= GRUP2) { bilinenSayi++; return null }
            if (gruplar.size >= EN_COK_GRUP) return null
            Grup(++no, z, dk).also { gruplar.add(it) }
        }
        g.sayi++; if (disarida) disGruplar.add(g) else g.icSayi++
        sonAtamalar.addLast(Atama(t, g, if (g.dakika[dk]) -1 else dk, !disarida)); g.dakika.set(dk)
        return if (g.sayi == RESIM_SAYISI) g else null
    }

    private fun enYakin(l: List<Grup>, z: FloatArray): Grup? {
        var en = GRUP2; var g: Grup? = null
        for (q in l) { val d = Kare.uzaklik2(q.z, z); if (d <= en) { en = d; g = q } }
        return g
    }

    fun kotuKare(dt: Long, z: FloatArray) {
        if (asama != Asama.KOTU) return
        kotuMs += dt
        val g = enYakin(kotuGruplar, z) ?: if (kotuGruplar.size >= EN_COK_KOTU) return else Grup(++no, z, (kotuMs / BOLUM_KOTU).toInt()).also { kotuGruplar.add(it) }
        g.sayi++
    }

    /** İlk hiza yanlışmış. Bu oturumda açılan gruplar düzeltilir. */
    fun kaydir(u: Int, dx: Float, dy: Float) { for (g in gruplar) if (g.no > ilkNo) Kare.kaydir(g.z, u, dx, dy) }

    // ---- Soru ----

    /** Soru ekrana geldi. Ekrana bakış ve dokunuş çalışma değildir: öncesi geri alınır, sonrası sayılmaz. */
    fun soruAcildi(t: Long) {
        disBasi = -1; disGruplar.clear()
        for (a in sonAtamalar) { a.g.sayi--; if (a.ic) a.g.icSayi--; if (a.yeniDk >= 0) a.g.dakika.clear(a.yeniDk) }
        sonAtamalar.clear()
        gruplar.removeAll { it.sayi <= 0 }
        haric = Long.MAX_VALUE; sonSoruMs = sureMs
    }

    fun soruKapandi(t: Long) { haric = t + SONRA }

    /** Şimdi sorulacak kare: en çok görülen, ama daha tanığı yetmeyen. resimli: görüntüsü eldeki gruplar. */
    fun soru(resimli: Set<Int>): Grup? {
        if (asama != Asama.CALISMA || sureMs < ILK_SORU || sureMs - sonSoruMs < (if (hibrit) SORU_HIBRIT else SORU)) return null
        val a = gruplar.filter { it.no in resimli && !it.soruldu && it.etiket == null && it.sayi >= 5 }
        return a.filter { !kabul(it) }.maxByOrNull { it.sayi } ?: if (hibrit) a.minByOrNull { it.dakika.cardinality() } else null
    }

    /** Etiket benzer gruplara da geçer. Sonuç, eşleşen kare sayısı. */
    fun etiketle(g: Grup, dagilma: Boolean): Int {
        g.etiket = dagilma; g.dogrudan = true; g.soruldu = true
        var n = g.sayi
        for (q in gruplar) if (q !== g && !q.dogrudan && Kare.uzaklik2(q.z, g.z) < ESLESME2 && gruplar.none { it.dogrudan && it !== g && Kare.uzaklik2(it.z, q.z) < Kare.uzaklik2(g.z, q.z) }) { q.etiket = dagilma; n += q.sayi }
        return n
    }

    // ---- Değerlendirme ----

    /** Komşu gruplarla birlikte görüldüğü ayrı dakika sayısı. */
    private fun tanik(g: Grup): Int { val b = g.dakika.clone() as BitSet; for (q in gruplar) if (q !== g && q.etiket != true && Kare.uzaklik2(q.z, g.z) < KOMSU2) b.or(q.dakika); return b.cardinality() }

    /**
     * Seyrek olması elenme nedeni değildir. Yalnızca bir iki kez, benzeri de olmadan görülen elenir.
     * Çalışma yerinin dışına kısa bakışlar ne kadar sık olursa olsun çalışma sayılmaz, dağılma da sayılmaz: öğrenilmez,
     * bakış payı onları zaten bağışlar. Öğrenilseydi pencereye dalmak da olağan görünürdü. Emin olunmayan sorulur.
     */
    fun kabul(g: Grup): Boolean {
        g.etiket?.let { return !it }
        if (g.icSayi * 2 < g.sayi && (g.enUzunDis < DIS_SURE || disPayi(g) < DIS_PAY)) return false
        val n = g.dakika.cardinality()
        return n >= TANIK || (if (n >= 2) tanik(g) > TANIK else tanik(g) >= TANIK * 2)
    }

    /** Bu yöne, çalışma yerinin dışında bakılan bütün sürenin payı. */
    private fun disPayi(g: Grup): Float = gruplar.sumOf { q -> if (q.etiket != true && Kare.bakisUzakligi2(q.z, g.z) < YON2) q.sayi - q.icSayi else 0 }.toFloat() / gruplar.sumOf { it.sayi }.coerceAtLeast(1)

    val yeterli: Boolean get() = sureMs >= EN_AZ_SURE

    /** Son etiketleme: yarısı tanığı yetmeyenler, yarısı kabul edilenlerden birbirine en uzak olanlar. */
    fun etiketListesi(resimli: Set<Int>, n: Int = 12): List<Grup> {
        val a = gruplar.filter { it.no in resimli && !it.soruldu && it.etiket == null }
        val (k, s) = a.partition { kabul(it) }
        val l = ArrayList<Grup>()
        for (g in s.sortedByDescending { it.sayi }) if (l.size < n / 2 && l.none { Kare.uzaklik2(it.z, g.z) < ESLESME2 }) l.add(g)
        while (l.size < n) l.add(k.filter { it !in l }.maxByOrNull { g -> l.minOfOrNull { Kare.uzaklik2(it.z, g.z) } ?: g.sayi.toFloat() } ?: break)
        return l
    }

    fun etikete() { if (asama == Asama.CALISMA) asama = Asama.ETIKET }
    fun kotuye() { if (asama == Asama.ETIKET) asama = Asama.KOTU }

    /** Kalıcı eğitime girecek örnekler. Aynı beş dakikada ilk görülenler bir aradadır, sınama bu bölümlerle yapılır. */
    fun bloklar(t: Long): List<Blok> {
        val iyi = gruplar.filter { kabul(it) }
        val secilen = seyrelt(iyi, EN_COK_IYI)
        fun blok(tur: Blok.Tur, l: List<Grup>, emin: Boolean = false) = Blok(tur, 0, null, null, null, null, null, null, emin, son = t, kareler = l.map { it.z })
        val dogrudan = gruplar.filter { it.dogrudan }
        // Dağılma bölümünde de ara ara işe bakılır. Olağan çalışmaya benzeyen kare olumsuz örnek olamaz.
        val kotu = gruplar.filter { it.etiket == true && !it.dogrudan } + kotuGruplar.filter { q -> q.sayi >= 2 && iyi.none { Kare.uzaklik2(it.z, q.z) <= GRUP2 } }
        return secilen.filter { !it.dogrudan }.groupBy { it.ilkDk / 5 }.values.map { blok(Blok.Tur.ILERI, it) } +
            seyrelt(kotu, EN_COK_KOTU).groupBy { it.ilkDk % 5 }.values.map { blok(Blok.Tur.ILERI_KOTU, it) } +
            dogrudan.map { blok(if (it.etiket == true) Blok.Tur.FOTO_KOTU else Blok.Tur.FOTO_IYI, listOf(it), true) }
    }

    /** Sığmayınca en çok benzeyenlerden biri çıkar, çeşitlilik kalır. */
    private fun seyrelt(l: List<Grup>, n: Int): List<Grup> {
        if (l.size <= n) return l
        val s = arrayListOf(l.maxByOrNull { it.sayi }!!); val d = FloatArray(l.size) { Kare.uzaklik2(l[it].z, s[0].z) }
        while (s.size < n) { val i = d.indices.maxByOrNull { d[it] }!!; s.add(l[i]); for (k in d.indices) d[k] = minOf(d[k], Kare.uzaklik2(l[k].z, l[i].z)) }
        return s
    }

    // ---- Yarıda kalırsa ----

    fun yaz(): String = buildString {
        append("1 ").append(if (hibrit) 1 else 0).append(' ').append(sureMs).append(' ').append(bilinenSayi).append(' ').append(no)
        for (g in gruplar) append('\n').append(g.no).append(' ').append(g.ilkDk).append(' ').append(g.sayi).append(',').append(g.icSayi).append(',').append(g.enUzunDis).append(' ').append(when (g.etiket) { null -> 0; true -> 2; else -> 1 }).append(' ').append(if (g.dogrudan) 1 else 0).append(' ').append(if (g.soruldu) 1 else 0)
            .append(' ').append(g.dakika.toLongArray().joinToString(",") { it.toString(36) }.ifEmpty { "-" }).append(' ').append(Kare.yaz(listOf(g.z)))
    }

    companion object {
        /** Bu uzaklığa kadar iki kare aynı gruptandır. */
        const val GRUP2 = 3f
        private const val ESLESME2 = 4f
        private const val KOMSU2 = 6f
        /** Aynı yön: bakışta yaklaşık 10 derece. */
        private const val YON2 = 4f
        private const val DIS_SURE = 25
        private const val DIS_PAY = 0.05f
        /** Kabul için gereken ayrı dakika. */
        private const val TANIK = 3
        private const val DAKIKA = 60_000L
        private const val BOLUM_KOTU = 20_000L
        private const val RESIM_SAYISI = 3
        private const val ONCE = 3_000L; private const val SONRA = 5_000L
        private const val ILK_SORU = 10 * DAKIKA; private const val SORU = 10 * DAKIKA; private const val SORU_HIBRIT = 6 * DAKIKA
        const val HEDEF = 60 * DAKIKA; const val EN_AZ_SURE = 20 * DAKIKA; const val HEDEF_KOTU = 3 * DAKIKA
        private const val EN_COK_GRUP = 2_000; private const val EN_COK_IYI = 600; private const val EN_COK_KOTU = 200

        fun oku(m: String, bilinen: List<FloatArray>): Ileri? {
            val s = m.split('\n'); val b = s[0].split(' ').map { it.toLongOrNull() ?: return null }
            if (b.size != 5 || b[0] != 1L) return null
            val i = Ileri(b[1] == 1L, bilinen); i.sureMs = b[2]; i.bilinenSayi = b[3].toInt(); i.no = b[4].toInt(); i.ilkNo = i.no; i.sonSoruMs = b[2]
            for (k in 1 until s.size) { val p = s[k].split(' '); if (p.size != 8) return null
                i.gruplar.add(Grup(p[0].toIntOrNull() ?: return null, Kare.oku(p[7])?.singleOrNull() ?: return null, p[1].toIntOrNull() ?: return null).also { g ->
                    val n = p[2].split(',').map { it.toIntOrNull() ?: return null }; if (n.size != 3) return null; g.sayi = n[0]; g.icSayi = n[1]; g.enUzunDis = n[2]; g.etiket = when (p[3]) { "2" -> true; "1" -> false; else -> null }; g.dogrudan = p[4] == "1"; g.soruldu = p[5] == "1"
                    if (p[6] != "-") g.dakika.or(BitSet.valueOf(p[6].split(',').map { it.toLongOrNull(36) ?: return null }.toLongArray()))
                }) }
            return i
        }
    }
}

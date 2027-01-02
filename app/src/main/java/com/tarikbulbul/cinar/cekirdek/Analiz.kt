package com.tarikbulbul.cinar.cekirdek

import java.util.Calendar
import java.util.TimeZone

class Dakika(val z: Long, val puan: Int, val odakSn: Int, val oturusDk: Int, val neden: Int, val isi: Int = 0)

class GunOzeti(val gun: Long) {
    var masada = 0L; var disarida = 0L; var odak = 0L
    var enUzun = 0L; var enUzunOdak = 0L; var oturus = 0
    val parcalar = ArrayList<Dilim>()
}

/** Pazartesiden pazara bir haftanın özeti. Ölçülmeyen değerler -1. */
class HaftaOzeti(
    val bas: Long, val masada: Long, val odak: Long, val disarida: Long, val enUzunOdak: Long,
    val puan: Int, val enIyiSaat: Int, val gunSayisi: Int,
    /** iş -> [dakika, ortalama puan] */
    val isler: Map<Int, IntArray>,
    /** Masadayken odağın kaç kez bozulduğu ve ortalama kaç ms sonra toparlandığı. */
    val dagilma: Int = 0, val toparlanma: Long = -1,
    /** Günlük hedefe ulaşılan gün. */
    val hedefGunu: Int = 0,
)

object Analiz {
    fun haftaBasi(z: Long): Long = Calendar.getInstance().run {
        timeInMillis = gunBasi(z)
        add(Calendar.DAY_OF_MONTH, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
        timeInMillis
    }

    /**
     * [dağılma sayısı, toparlanma sayısı, toparlanmaların toplam süresi]. Dağılma: kişi masadayken odağın bitmesi.
     * Masadan kalkmak, kısa ayrılık ve ölçümün kesilmesi dağılma değildir. Bunların dakikalarında neden yazmaz.
     */
    fun dagilmalar(dilimler: List<Dilim>, odaklar: List<Dilim>, dakikalar: List<Dakika>, b: Long, s: Long): LongArray {
        var sayi = 0L; var donus = 0L; var toplam = 0L
        val nedenli = dakikalar.filter { it.neden >= 0 }.map { it.z }
        val od = odaklar.sortedBy { it.b }
        for (m in dilimler) {
            if (m.t != 'm') continue
            val mb = maxOf(m.b, b); val ms = minOf(m.s, s)
            if (ms - mb < EN_KISA_DAGILMA) continue
            val l = od.filter { it.s > mb && it.b < ms }
            for ((i, o) in l.withIndex()) {
                val sonraki = l.getOrNull(i + 1)?.b
                val bosSon = sonraki ?: ms
                if (bosSon - o.s < EN_KISA_DAGILMA || nedenli.none { it + 60_000 > o.s && it < bosSon }) continue
                sayi++
                if (sonraki != null) { donus++; toplam += sonraki - o.s }
            }
        }
        return longArrayOf(sayi, donus, toplam)
    }

    private const val EN_KISA_DAGILMA = 20_000L

    fun hafta(dilimler: List<Dilim>, odaklar: List<Dilim>, dakikalar: List<Dakika>, bas: Long, gunHedef: Long = 0): HaftaOzeti {
        val dg = dagilmalar(dilimler, odaklar, dakikalar, bas, gunEkle(bas, 7))
        val gunler = (0 until 7).map { gun(dilimler, odaklar, gunEkle(bas, it)) }
        val son = gunEkle(bas, 7)
        val dk = dakikalar.filter { it.z in bas until son }
        val olculen = dk.filter { it.puan >= 0 }
        val c = Calendar.getInstance()
        val saat = olculen.groupBy { c.timeInMillis = it.z; c.get(Calendar.HOUR_OF_DAY) }.filter { it.value.size >= 20 }
        return HaftaOzeti(
            bas, gunler.sumOf { it.masada }, gunler.sumOf { it.odak }, gunler.sumOf { it.disarida }, gunler.maxOf { it.enUzunOdak },
            if (olculen.size < 10) -1 else olculen.sumOf { it.puan } / olculen.size,
            saat.maxByOrNull { (_, l) -> l.sumOf { it.puan }.toFloat() / l.size }?.key ?: -1,
            gunler.count { it.masada > 0 },
            dk.groupBy { it.isi }.mapValues { (_, l) -> val p = l.filter { it.puan >= 0 }; intArrayOf(l.size, if (p.size < 10) -1 else p.sumOf { it.puan } / p.size) },
            dg[0].toInt(), if (dg[1] == 0L) -1 else dg[2] / dg[1], if (gunHedef > 0) gunler.count { it.masada >= gunHedef } else 0,
        )
    }

    fun gunBasi(z: Long, dilim: TimeZone = TimeZone.getDefault()): Long = Calendar.getInstance(dilim).run {
        timeInMillis = z
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        timeInMillis
    }

    fun gunEkle(gun: Long, adet: Int): Long = Calendar.getInstance().run {
        timeInMillis = gun
        add(Calendar.DAY_OF_MONTH, adet)
        timeInMillis
    }

    /** Gece yarısını aşan aralık iki güne bölünür. */
    fun gun(dilimler: List<Dilim>, odaklar: List<Dilim>, gun: Long): GunOzeti {
        val son = gunEkle(gun, 1)
        val o = GunOzeti(gun)
        for (d in dilimler) {
            val b = maxOf(d.b, gun); val s = minOf(d.s, son)
            if (s <= b) continue
            if (d.t == 'm') {
                o.masada += s - b; o.oturus++
                o.enUzun = maxOf(o.enUzun, s - b)
            } else o.disarida += s - b
            o.parcalar.add(Dilim(d.t, b, s))
        }
        for (d in odaklar) {
            val b = maxOf(d.b, gun); val s = minOf(d.s, son)
            if (s <= b) continue
            o.odak += s - b
            o.enUzunOdak = maxOf(o.enUzunOdak, s - b)
        }
        return o
    }

    /** Günün saatlerine göre ortalama puan. En az 20 dakika ölçülmemiş saat -1 olur. */
    fun saatler(dk: List<Dakika>): IntArray {
        val t = IntArray(24); val n = IntArray(24)
        val c = Calendar.getInstance()
        for (d in dk) if (d.puan >= 0) {
            c.timeInMillis = d.z
            val s = c.get(Calendar.HOUR_OF_DAY)
            t[s] += d.puan; n[s]++
        }
        return IntArray(24) { if (n[it] < 20) -1 else t[it] / n[it] }
    }

    /** Oturuşun kaçıncı dakikasında puan ortalama ne oluyor. 5 dakikalık adımlar, 2 saate kadar. */
    fun oturusEgrisi(dk: List<Dakika>): IntArray {
        val t = IntArray(24); val n = IntArray(24)
        for (d in dk) if (d.puan >= 0 && d.oturusDk in 0..119) { t[d.oturusDk / 5] += d.puan; n[d.oturusDk / 5]++ }
        return IntArray(24) { if (n[it] < 15) -1 else t[it] / n[it] }
    }

    /**
     * Odağın olağan ömrü: puanın en iyi hâlinin %88'inin altına inip orada kaldığı dakika.
     * Yeterli veri yoksa 0.
     */
    fun odakOmru(egri: IntArray): Int {
        val dolu = egri.indices.filter { egri[it] >= 0 }
        if (dolu.size < 6) return 0
        val yumusak = FloatArray(egri.size) { i ->
            val k = (i - 1..i + 1).filter { it in egri.indices && egri[it] >= 0 }
            if (k.isEmpty()) -1f else k.map { egri[it] }.average().toFloat()
        }
        val tepe = dolu.maxOf { yumusak[it] }
        val tepeYeri = dolu.first { yumusak[it] == tepe }
        for (i in dolu) if (i > tepeYeri && yumusak[i] < tepe * 0.88f) {
            val sonraki = dolu.filter { it > i }.take(2)
            if (sonraki.all { yumusak[it] < tepe * 0.92f }) return (i * 5).coerceIn(20, 90)
        }
        return 0
    }
}

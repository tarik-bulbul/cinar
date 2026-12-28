package onegitim

import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Baz
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.Hece
import com.tarikbulbul.cinar.cekirdek.Saglama
import com.tarikbulbul.cinar.cekirdek.Seyir
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.io.File
import java.util.Base64
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Seyir modelinin başlangıç (ön) eğitimi. Yapay kişiler, yapay oturumlar: akış satırları (saniyede beş, Akis biçimi) doğrudan
 * üretilir, görüntü yoktur. Her oturumda kamera açısı, uzaklık, ışığın getirdiği titreme ve kişinin üslubu değişir.
 * Çıktı: app/src/main/assets/seyir_on.txt (base64). Uygulama bu modeli kullanıcının yanıtları gelene kadar küçük payla kullanır,
 * yanıtlar gelince yinelemeli bölümü ince ayarın başlangıcı ve dayanağı olur.
 *
 * Çalıştırma: araclar/onegitim içinde "gradle run".
 */
enum class Tur(val dagilma: Boolean) { OKUMA(false), YAZMA(false), EKRAN(false), DUSUNME(false), DALMA(true), EL_DALMA(true), KIPIR(true), TELEFON(true), ETRAF(true), UYUKLAMA(true) }

class Kisi(r: Random) {
    val sakkad = 0.08f + r.nextFloat() * 0.1f; val kirpma = 0.15f + r.nextFloat() * 0.25f; val boyun = 0.3f + r.nextFloat() * 0.3f
    val elYuzOdak = r.nextFloat() < 0.35f; val dagilmaPay = 0.15f + r.nextFloat() * 0.25f
}

class Ortam(r: Random) {
    val gx = (r.nextFloat() - 0.5f) * 0.6f; val gy = (r.nextFloat() - 0.5f) * 0.6f; val bx = (r.nextFloat() - 0.5f) * 0.6f; val by = (r.nextFloat() - 0.5f) * 0.6f
    val px = (r.nextFloat() - 0.5f) * 0.8f; val py = (r.nextFloat() - 0.5f) * 0.8f; val yakin = (r.nextFloat() - 0.5f) * 1.2f; val govde = (r.nextFloat() - 0.5f) * 1.6f
    val vucut = (r.nextFloat() - 0.5f) * 0.25f; val gurultu = 0.02f + r.nextFloat() * 0.06f; val kayip = r.nextFloat() * 0.08f; val vucutYok = r.nextFloat() < 0.15f
}

fun oturum(r: Random, k: Kisi, o: Ortam, dakika: Int): Pair<List<FloatArray>, List<Tur>> {
    val satir = ArrayList<FloatArray>(); val tur = ArrayList<Tur>()
    var t = 0; var gx = 0f; var gy = -0.6f; var bx = 0f; var by = -0.4f; var kapak = 0.5f
    while (t < dakika * 300) {
        val d = r.nextFloat() < k.dagilmaPay
        val s = if (d) listOf(Tur.DALMA, Tur.EL_DALMA, Tur.KIPIR, Tur.TELEFON, Tur.ETRAF, Tur.UYUKLAMA).random(r) else listOf(Tur.OKUMA, Tur.OKUMA, Tur.YAZMA, Tur.EKRAN, Tur.DUSUNME).random(r)
        val uzun = ((if (d) 1.0f + r.nextFloat() * 4f else 2f + r.nextFloat() * 7f) * 300).toInt()
        val donGx = gx; val donGy = gy
        for (i in 0 until uzun) {
            val v = FloatArray(Akis.KANAL) { Float.NaN }; val f = i / 5f
            var el = 1.1f + r.nextFloat() * 0.1f; var bilek = 0.5f; var boyun = k.boyun; var one = 0.15f; var yana = 0f; var tel = 0f; var dis = 0f; var kapali = false
            when (s) {
                Tur.OKUMA -> { gx += k.sakkad * (0.6f + r.nextFloat()); if (gx > 0.8f) { gx = -0.8f; gy -= 0.04f }; if (gy < -1.2f) gy = -0.4f; by = -0.45f + (gy + 0.8f) * 0.3f; bx = gx * 0.3f
                    boyun = k.boyun - 0.08f; if (k.elYuzOdak && (i / 900) % 2 == 0) el = 0.35f; if (i % 450 < 10) bilek = 0.9f }
                Tur.YAZMA -> { gx = (sin(f * 1.7f) * 0.3f) + (r.nextFloat() - 0.5f) * 0.1f; gy = -1.1f + (r.nextFloat() - 0.5f) * 0.1f; by = -0.7f; bx = gx * 0.2f; boyun = k.boyun - 0.15f; one = 0.3f; bilek = 0.6f + r.nextFloat() * 0.5f }
                Tur.EKRAN -> { gx = (r.nextFloat() - 0.5f) * 0.4f + sin(f * 0.3f) * 0.2f; gy = -0.15f + (r.nextFloat() - 0.5f) * 0.1f; by = -0.1f; bx = gx * 0.3f }
                Tur.DUSUNME -> { val yuk = (i % 150) < 60; gx = if (yuk) 0.6f else (r.nextFloat() - 0.5f) * 0.3f; gy = if (yuk) 0.6f else -0.7f; by = if (yuk) 0.2f else -0.45f; bx = gx * 0.4f; if (k.elYuzOdak) el = 0.4f }
                // Dalma: baş ve boyun kitaba dönük kalır, bakış donar, kapak ağırlaşır, okuma sakkadları yoktur.
                Tur.DALMA -> { gx = donGx + sin(f * 0.05f) * 0.05f; gy = donGy + sin(f * 0.04f) * 0.05f; by = -0.45f; bx = gx * 0.3f; boyun = k.boyun - 0.08f; kapak = 0.7f + (i.toFloat() / uzun) * 0.3f }
                Tur.EL_DALMA -> { gx = donGx + sin(f * 0.05f) * 0.04f; gy = donGy - 0.1f; by = -0.5f; bx = gx * 0.3f; boyun = k.boyun - 0.12f; yana = 0.25f; el = 0.25f; kapak = 0.75f }
                // Kıpırdanma dizisi: kitaba dönüş, ele dayanma, yana dönüş, gerinme, yeniden kitap; birkaç kez.
                Tur.KIPIR -> { when ((i / 60) % 5) { 0 -> { gx = (r.nextFloat() - 0.5f) * 0.4f; gy = -0.7f; by = -0.45f }; 1 -> { el = 0.3f; gy = -0.5f; by = -0.3f; yana = 0.2f }; 2 -> { bx = 1.2f; gx = 1.4f; dis = 1f }; 3 -> { by = 0.4f; gy = 0.5f; boyun = k.boyun + 0.15f; bilek = 1.4f }; else -> { gx = -0.3f; gy = -0.8f; by = -0.5f; bilek = 1f } }
                    if ((i / 60) % 5 != 2) bx = gx * 0.3f }
                Tur.TELEFON -> { gx = (r.nextFloat() - 0.5f) * 0.3f; gy = -1.5f; by = -0.9f; bx = 0f; boyun = k.boyun - 0.2f; one = 0.35f; el = 0.8f; bilek = 0.3f; tel = if (r.nextFloat() < 0.5f) 1f else 0f; dis = 1f }
                Tur.ETRAF -> { bx = sin(f * 0.15f) * 1.8f; gx = bx * 1.3f; gy = 0.1f; by = 0f; dis = if (kotlin.math.abs(bx) > 0.6f) 1f else 0f }
                Tur.UYUKLAMA -> { kapak = 0.9f + 0.5f * (i.toFloat() / uzun); kapali = r.nextFloat() < 0.2f + 0.5f * (i.toFloat() / uzun); by = -0.45f - 0.4f * (i.toFloat() / uzun); boyun = k.boyun - 0.25f * (i.toFloat() / uzun); gy = donGy - 0.2f; gx = donGx }
            }
            if (!s.dagilma || s == Tur.KIPIR || s == Tur.ETRAF) kapak = 0.45f + (r.nextFloat() - 0.5f) * 0.1f
            if (r.nextFloat() < k.kirpma / 5f) kapali = true
            fun n() = (r.nextFloat() - 0.5f) * 2 * o.gurultu * 5
            val yuzYok = r.nextFloat() < o.kayip
            if (!yuzYok) {
                if (!kapali) { v[0] = gx + o.gx + n(); v[1] = gy + o.gy + n() }
                v[2] = bx + o.bx + n() * 0.5f; v[3] = by + o.by + n() * 0.5f; v[4] = o.px + n() * 0.2f; v[5] = o.py + n() * 0.2f; v[6] = o.yakin + n() * 0.2f; v[7] = o.govde + n() * 0.2f; v[8] = kapak + n()
                if (!o.vucutYok) { v[9] = boyun + o.vucut + n() * 0.3f; v[10] = one + o.vucut + n() * 0.3f; v[11] = yana + n() * 0.3f; v[12] = el + n() * 0.3f; for (q in 13..16) v[q] = bilek * (r.nextFloat() - 0.5f) + n() * 0.3f }
                v[17] = dis; v[18] = tel; v[19] = 0f
            } else { v[18] = 0f; v[19] = 1f }
            satir.add(v); tur.add(s); t++
        }
    }
    return satir to tur
}

fun main() {
    val r = Random(20261228); val diziler = ArrayList<Dizi>(); val sinama = ArrayList<Dizi>()
    val kisiler = List(60) { Kisi(r) }
    var grup = 0L
    for ((ki, k) in kisiler.withIndex()) repeat(5) {
        val o = Ortam(r); val (s, t) = oturum(r, k, o, 40); grup++
        val h = ArrayList<FloatArray>(); val ht = ArrayList<Tur>()
        for (i in 0 until s.size / Hece.SATIR) { h.add(Hece.kur(s.subList(i * Hece.SATIR, (i + 1) * Hece.SATIR))); ht.add(t[i * Hece.SATIR + Hece.SATIR - 1]) }
        val baz = Baz.kur(h)
        val x = h.map { Hece.olcekle(it, baz, null) }
        var b = 0
        while (b + Seyir.EN_COK_T <= x.size) {
            val son = ht.subList(b + Seyir.EN_COK_T - 15, b + Seyir.EN_COK_T)
            val d = son.count { it.dagilma }
            val y = if (d >= 12) 1f else if (d == 0 && ht.subList(b + 20, b + Seyir.EN_COK_T).none { it.dagilma }) 0f else -1f
            if (y >= 0) (if (ki >= 50) sinama else diziler).add(Dizi(grup * 100_000L + b, grup, y, 1f, Dizi.ON, x.subList(b, b + Seyir.EN_COK_T).map { it.copyOf() }))
            b += 6
        }
    }
    println("diziler: " + diziler.size + " (dağılma " + diziler.count { it.y > 0.5f } + "), sınama: " + sinama.size)
    val c = SeyirEgitimi.egit(diziler, null, null, null, SeyirEgitimi.Ayar(agir = false, gunluk = false, iplik = Runtime.getRuntime().availableProcessors(), tohum = 3))
    val m = c.model ?: error("model çıkmadı: " + c.neden)
    // Hiç görülmemiş 10 yapay kişide başarı. Yapaydır; gerçek başarı değildir.
    fun dogru(l: List<Dizi>) = l.count { (m.karar(it.x)!!.l > 0) == (it.y > 0.5f) } * 100 / maxOf(1, l.size)
    println("görülmemiş yapay kişiler: odak %" + dogru(sinama.filter { it.y < 0.5f }) + ", dağılma %" + dogru(sinama.filter { it.y > 0.5f }))
    val yer = File(System.getProperty("cikti") ?: "../../app/src/main/assets/seyir_on.txt")
    yer.writeText(Base64.getEncoder().encodeToString(Saglama.koy(m.yaz())))
    println("yazıldı: " + yer.canonicalPath + " (" + yer.length() + " bayt)")
    check(SeyirModeli.oku(Saglama.al(Base64.getDecoder().decode(yer.readText()))!!) != null)
    @Suppress("UNUSED_VARIABLE") val p = PI
}

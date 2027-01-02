package sinama

import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Baz
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.Hece
import com.tarikbulbul.cinar.cekirdek.HeceKurucu
import com.tarikbulbul.cinar.cekirdek.Seyir
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli

// Eski kodla derlenince kullanılan karşılıklar.
fun ucuncu(k: Pair<Int, Int>) = k
fun hata1Yeni() {}
fun hata2Yeni() {}
fun hata3Yeni() {}
fun derinDepo() {}
/** Eski kodun yazdığı kişisel model dosyası: -Dsurum1=yol verilirse oraya yazılır, yeni kod aynı yolla okur. */
fun dosya() { val y = System.getProperty("surum1") ?: return; val k = YapayKisi(9, 0.4f)
    val m = SeyirEgitimi.egit((0..11).flatMap { k.gun(20_400L + it, 9, 7, 0.4f) }, null, null, onModel, ayar(1)).model!!; java.io.File(y).writeBytes(m.yaz()); println("         yazıldı: odak ${m.sonuc.odak.dogru}/${m.sonuc.odak.n}, dağılma ${m.sonuc.dagilma.dogru}/${m.sonuc.dagilma.n}, gün ${m.sonuc.gun}") }

/** Eski kapının iki modele verdiği puanlar, SeyirEgitimi.birlestir'deki hesapla. */
fun kapiPuani(onceki: SeyirModeli, c: SeyirEgitimi.Cevap, veri: List<Dizi>): Pair<Float, Float> { val s = c.aday!!
    fun oran(x: Int, n: Int) = if (n == 0) 50f else x * 100f / n
    return denge(onceki, veri) to (oran(s.odak.dogru, s.odak.n) + oran(s.dagilma.dogru, s.dagilma.n)) / 2 }

/** Eski Seyirci.diziler'in ileri eğitim bölümü, olduğu gibi. */
fun ileriDizileri(a: Akis, i: Int, y: Int): List<Dizi> {
    val l = ArrayList<Dizi>()
    val hs = HeceKurucu.akistan(a); val baz = Baz.kur(hs.map { it.second }); val x = hs.map { Hece.olcekle(it.second, baz, null) }
    val dag = BooleanArray(a.n).also { d -> for (r in a.araliklar) if (r.dagilma) for (k in r.b until minOf(r.s, a.n)) d[k] = true }
    val grup = 1_000_000L + i * 1000L + y; var bas = 0
    for (s in 1..hs.size) {
        if (s < hs.size && hs[s].first == hs[s - 1].first + Hece.SATIR) continue
        var son = bas + Seyir.EN_AZ_T
        while (son <= s) {
            val pay = (son - Seyir.EN_AZ_T until son).count { k -> dag[minOf(hs[k].first + Hece.SATIR / 2, a.n - 1)] }.toFloat() / Seyir.EN_AZ_T
            val yv = if (pay >= 0.7f) 1f else if (pay <= 0.1f) 0f else -1f
            if (yv >= 0f) l.add(Dizi(grup * 100_000L + son, grup, yv, 0.6f, Dizi.ILERI, x.subList(maxOf(bas, son - Seyir.EN_COK_T), son)))
            son += Seyir.EN_AZ_T
        }
        bas = s
    }
    return l
}

fun egitAnda(l: List<Dizi>, onceki: SeyirModeli?, a: SeyirEgitimi.Ayar, simdi: Long) = SeyirEgitimi.egit(l, null, onceki, onModel, a)
fun canliYaz(l: List<Dizi>, m: SeyirModeli) = l
fun baskaDizi(d: Dizi, x: List<FloatArray>) = Dizi(d.z, d.grup, d.y, d.agirlik, d.kaynak, x)
fun saat() {}
/** 4.8'de karşılığı yok. */
fun gecis() {}
fun foto() {}

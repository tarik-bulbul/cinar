package com.tarikbulbul.cinar

import android.content.Context
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Analiz
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.OgrenciEgitimi
import com.tarikbulbul.cinar.cekirdek.OgrenciGirisi
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.OgrenciOlayi
import com.tarikbulbul.cinar.cekirdek.OgrenciYargici
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.Serbest
import com.tarikbulbul.cinar.cekirdek.UcHavuzu
import java.util.concurrent.ExecutorService
import org.json.JSONArray
import org.json.JSONObject

/**
 * Öğrencinin uygulama tarafı: saniyelik kayıt, yanıtların ve yönergelerin saklanması, eğitim vakti ve canlı yargı. Öğrenci Kurul'un
 * ayrı bir üyesidir: sınavını geçene dek sessiz denenir, geçince payını Kurul tartar.
 *
 * Çağrılar Merkez'in kilidi altındadır, [karar] dışında. Dosyalar yazan, eğitim agci iş parçacığındadır. Kayıtta görüntü yoktur.
 */
internal class OgrenciKati(private val c: Context, private val ayar: Ayarlar, private val depo: AgDeposu, private val etiketleyici: Etiketleyici,
                           private val yazan: ExecutorService, private val agci: ExecutorService, private val kilit: Any, private val sicak: () -> Boolean) {
    /** Kullanıcının yanıtladığı an ya da onaylı yönerge bölümü. [z0, z1]: saatler. simdiki: yanıt anında sistemin logiti. */
    class Olay(val yonerge: Boolean, val z0: Long, val z1: Long, val isi: Int, val yer: Int, val p: Float, val simdiki: Float) {
        fun yaz() = "${if (yonerge) "n" else "y"} $z0 $z1 $isi $yer $p $simdiki"
        companion object { fun oku(s: String): Olay? { val p = s.split(' '); if (p.size != 7) return null
            return Olay(p[0] == "n", p[1].toLongOrNull() ?: return null, p[2].toLongOrNull() ?: return null, p[3].toIntOrNull() ?: return null, p[4].toIntOrNull() ?: return null, p[5].toFloatOrNull()?.takeIf { it in 0f..1f } ?: return null, p[6].toFloatOrNull() ?: Float.NaN) } }
    }

    private var olaylar: List<Olay> = emptyList()
    /** Süren kayıt. Yalnız algının iş parçacığı ekler. */
    private var kayit = OgrenciKaydi(0, 0)
    /** Son biten kayıt. Açı değişince serbest eğitim onu bir saniye sonra alır; saat dolunca sorulmuş an ondadır. */
    private var biten = kayit
    /** Süren kayıt serbest eğitimin mi. Olağan ölçümünki bitince saklanır mı. */
    private var uzunMu = false; private var saklanir = false
    @Volatile private var yargici: OgrenciYargici? = null
    /** Dosyalar okundu. */
    var hazir = false; private set
    @Volatile private var no = 0; private var bekle = 0L
    var egitiyor = false; private set

    /** Söz hakkı olan öğrenci. */
    val konusan: OgrenciYargici? get() = yargici?.takeIf { it.belge != null }

    fun yukle() { val n = ++no; hazir = false
        yazan.execute { val o = depo.ogrenciOlaylari().mapNotNull(Olay::oku); val m = depo.ogrenci()
            val y = m?.let(::ac); synchronized(kilit) { if (n == no) { yargici?.close(); olaylar = o; yargici = y; hazir = true } else y?.close() } } }
    private fun ac(m: OgrenciModeli): OgrenciYargici? = try { OgrenciYargici(m) { OgrenciAgi.ac(c) } } catch (e: Throwable) { Log.e("Cinar", "öğrenci", e); null }

    // ---- Kayıt ----

    /** Saniyenin satırı. akis: o saniyenin hareket satırları. uzun: serbest eğitim sürüyor, kayıt bölünmez. sakla: olağan ölçüm de saklanır. */
    fun satir(s: Duyu.Satir, akis: List<FloatArray>, isi: Int, yer: Int, uzun: Boolean, sakla: Boolean) {
        if (kayit.isi != isi || kayit.yer != yer || uzun != uzunMu || !uzun && kayit.n >= EN_UZUN) { bol(isi, yer); uzunMu = uzun }
        saklanir = sakla
        if (kayit.n == 0 || s.z > kayit.zaman(kayit.n - 1)) kayit.ekle(s, akis)
    }
    /** Süren kayıt biter. Olağan ölçümünki saklanır: etiketçiler onu etiketler, öğrenci ondan öğrenir. */
    private fun bol(isi: Int, yer: Int) { val k = kayit; val n = no; biten = k; kayit = OgrenciKaydi(isi, yer)
        if (!uzunMu && saklanir && k.yer != 0 && k.n >= EN_KISA) yazan.execute { if (n == no) depo.ogrenciKayitYaz('g', k) } }
    /** Ölçüm bitti. */
    fun kes() { if (kayit.n > 0) bol(kayit.isi, kayit.yer) }
    /** Son 24 saniyenin yargısı. Satırı ekleyen iş parçacığından, kilit dışında çağrılır. */
    fun karar(): AgModeli.Karar? = try { yargici?.karar(kayit) } catch (e: Exception) { Log.e("Cinar", "öğrenci", e); null }

    /** Süren serbest eğitimin kaydı. Kayıt biterken alınır: soruları çok sonra yanıtlanabilir. */
    fun oturumKaydi(s: Serbest, isi: Int, yer: Int): OgrenciKaydi? { val k = listOf(kayit, biten).firstOrNull { it.isi == isi && it.yer == yer }; if (k == null || s.n == 0) return null
        val b = k.satir(s.basi - 1) + 1; val son = k.satir(s.z(s.n - 1)) + 1; return if (son - b < OgrenciGirisi.T) null else k.kesit(b, son) }

    /** Yanıtlanan an saklanır. z0, z: yanıtın kapsadığı süre, en çok bir dakika. k: anın kaydı, verilmezse süren ya da az önce biten kayıt. */
    fun yanit(z0: Long, z: Long, etiket: Int, simdiki: Float, isi: Int, yer: Int, k: OgrenciKaydi = if (kayit.satir(z) + 1 >= OgrenciGirisi.T) kayit else biten) {
        val s = k.satir(z) + 1
        if (yer == 0 || k.isi != isi || k.yer != yer || s < OgrenciGirisi.T || z - k.zaman(s - 1) > 3_000 || !k.tam(s - OgrenciGirisi.T)) return
        val q = k.kesit(maxOf(0, s - YANIT_BOY, minOf(k.satir(z0 - 1) + 1, s - OgrenciGirisi.T)), s)
        val p = when (etiket) { Etiket.ODAK -> 0f; Etiket.DAGILMA -> 1f; else -> 0.5f }
        ekle(listOf(Olay(false, q.zaman(0), q.zaman(q.n - 1), isi, yer, p, simdiki)), q, 'y')
        ayar.sakla(YENI, "${yeni + 1}")
    }
    /** z saatindeki yanıt daha uzun bir süreyi kapsıyor, ms. Kaydı en çok beş dakikaya uzar, önceki yanıtta durur. */
    fun uzat(z: Long, sure: Long, isi: Int, yer: Int) {
        val o = olaylar.lastOrNull { !it.yonerge && it.isi == isi && it.yer == yer && z - it.z1 in 0..3_000 } ?: return
        val k = listOf(kayit, biten).firstOrNull { it.isi == isi && it.yer == yer && it.n > 0 && it.zaman(0) <= o.z0 && it.satir(o.z1) >= 0 } ?: return
        val once = olaylar.filter { it !== o && it.isi == isi && it.yer == yer && it.z1 < o.z1 }.maxOfOrNull { it.z1 } ?: 0L
        val s = k.satir(o.z1) + 1; val b = maxOf(s - UZUN_BOY, k.satir(maxOf(z - sure, once + 1) - 1) + 1, 0); if (k.zaman(b) >= o.z0) return
        val q = k.kesit(b, s); olaylar = olaylar - o; ekle(listOf(Olay(false, q.zaman(0), q.zaman(q.n - 1), isi, yer, o.p, o.simdiki)), q, 'y')
    }
    /** Kapının istediği dağılma yanıtı daha gelmedi: sorular ona yönelir. */
    val dagilmaAz: Boolean get() = hazir && olaylar.count { !it.yonerge && it.p == 1f } < OgrenciEgitimi.EN_AZ_DAGILMA

    /** Serbest eğitim bitti: bütün kaydı ve onaylı yönergeleri saklanır, eğitim istenir. */
    fun oturum(s: Serbest, k: OgrenciKaydi, isi: Int, yer: Int) {
        val y = s.bloklar.filter { it.etiket != null && it.s - it.b > 0 && it.s <= s.n }.map { Olay(true, s.z(it.b), s.z(it.s - 1), isi, yer, if (it.etiket == true) YONERGE_P else 1 - YONERGE_P, Float.NaN) }
        ekle(y, k, 'k'); iste()
    }
    private fun ekle(l: List<Olay>, k: OgrenciKaydi, tur: Char) {
        olaylar = (olaylar + l).takeLast(EN_COK_OLAY); val m = olaylar.map { it.yaz() }; val n = no
        yazan.execute { if (n == no) { depo.ogrenciKayitYaz(tur, k); depo.ogrenciOlayYaz(m) } }
    }

    /** null: hepsi. yanit: kullanıcının yanıtları da gider, yoksa yalnız sürekli kayıtlar. */
    fun cikar(isi: Int?, yer: Int?, yanit: Boolean) {
        olaylar = olaylar.filterNot { (isi == null || it.isi == isi) && (yer == null || it.yer == yer) && (yanit || it.yonerge) }; kayit = OgrenciKaydi(0, 0)
        biten = kayit; val m = olaylar.map { it.yaz() }; val n = no; yazan.execute { if (n == no) { depo.ogrenciKayitSil(isi, yer, if (yanit) "kgy" else "kg"); depo.ogrenciOlayYaz(m); depo.ogrenciAraYaz(null) } }
        if (yargici != null || egitiyor) iste(true)
    }
    /** Model ve yanıtlar gider. kayitlar: serbest eğitimin kayıtları da. Ağ klasörünün dosyalarını AgDeposu siler. */
    fun sil(kayitlar: Boolean) { no++; hazir = true; yargici?.close(); yargici = null; ayar.sakla(ISTEK, null); ayar.sakla(YENI, null); ayar.sakla(SON, null); ayar.sakla(DENEME, null)
        olaylar = if (kayitlar) emptyList() else olaylar.filter { it.yonerge }; kayit = OgrenciKaydi(0, 0); biten = kayit
        val m = olaylar.map { it.yaz() }; if (!kayitlar) yazan.execute { depo.ogrenciKayitSil(null, null, "y"); depo.ogrenciOlayYaz(m) } }

    // ---- Eğitim ----

    private val yeni: Int get() = ayar.oku(YENI)?.toIntOrNull() ?: 0
    /** İstek eğitim bitince silinir: uygulama yarıda kapanırsa unutulmaz. geri: veri silindi, eski model yenisi çıkmasa da kalmaz. */
    private fun iste(geri: Boolean = false) { ayar.sakla(ISTEK, (if (geri || ayar.oku(ISTEK)?.startsWith(GERI) == true) GERI else "") + System.nanoTime()); bekle = 0L }

    /** Saniyede bir. Serbest eğitimden sonra hemen. Onun dışında üç yeni yanıtla günde bir, on yeni yanıt birikince iki saatte bir. mesgul: başka bir model eğitiliyor. */
    fun bak(t: Long, mesgul: Boolean) {
        if (!hazir || egitiyor || mesgul || sicak() || bekle - t in 1..ERTELE) return
        val son = ayar.oku(SON)?.toLongOrNull() ?: 0L
        if (ayar.oku(ISTEK) == null && (yeni < 3 || Analiz.gunBasi(son) == Analiz.gunBasi(t) && (yeni < COK_YANIT || t - son in 0..COK_ARA))) return
        egitiyor = true; val n = no; val l = olaylar; val uclar = etiketleyici.benzerler; val arsiv = etiketleyici.arsiv; val etiketci = etiketleyici.model; val im = ayar.oku(ISTEK); val once = yeni
        // Ağ, uygulamayı arka arkaya kapattıysa bu kez yalnız baş kurulur.
        val deneme = ayar.oku(DENEME)?.toIntOrNull() ?: 0; ayar.sakla(DENEME, "${deneme + 1}")
        agci.execute {
            var ag: OgrenciAgi? = null
            val s = try {
                yazan.submit(Runnable { }).get()
                if (deneme < 3) ag = OgrenciAgi.ac(c, 2)
                val ara = OgrenciEgitimi.Ara(depo.ogrenciAra()) { m -> ayar.sakla(DENEME, null); yazan.execute { if (n == no) depo.ogrenciAraYaz(m) } }
                OgrenciEgitimi.egit(girdi(l, uclar, etiketci.denetim.pay(etiketci.oncelik), { y, gizli -> arsiv.yumusak(y, etiketci.denetim, etiketci.oncelik, etiketci.hafiza, gizli) }), t, ag, ara) { sicak() || n != no }
            } catch (e: Throwable) { Log.e("Cinar", "öğrenci eğitimi", e); null } finally { ag?.close() }
            val y = s?.model?.let(::ac)
            synchronized(kilit) {
                egitiyor = false
                if (n != no) { y?.close(); return@synchronized }
                // Arka arkaya hata veren eğitim bırakılır, yeni yanıtlarla yeniden denenir.
                val birak = s == null && deneme >= EN_COK_DENEME; if (s != null || birak) ayar.sakla(DENEME, null)
                if (s == null && !birak || s?.durdu == true) { bekle = t + ERTELE; return@synchronized }
                if (ayar.oku(ISTEK) == im) ayar.sakla(ISTEK, null)
                ayar.sakla(SON, "$t"); ayar.sakla(YENI, "${(yeni - once).coerceAtLeast(0)}"); yazan.execute { if (n == no) depo.ogrenciAraYaz(null) }
                // Sözü olan ya da en az eskisi kadar yanıtla sınanan yeni model, sözü olmasa da eskisinin yerine geçer. Yedekten gelen model az veriyle ezilmez.
                val eski = yargici; val geri = im?.startsWith(GERI) == true
                if (y != null && (geri || eski == null || y.belge != null || y.model.sonuc.bas.sayi >= eski.model.sonuc.bas.sayi)) { yargici = y; eski?.close(); yazan.execute { if (n == no) depo.ogrenciYaz(y.model) } }
                else { y?.close(); if (geri) { yargici = null; eski?.close(); yazan.execute { if (n == no) depo.ogrenciYaz(null) } } }
            }
        }
    }

    private fun girdi(l: List<Olay>, uclar: List<UcHavuzu.Uc>, pay: Float, etiketle: (List<OyArsivi.Yanit>, Long) -> List<OyArsivi.Etiketi>): OgrenciEgitimi.Girdi {
        val oturumlar = depo.ogrenciOturumlari(EN_COK_SATIR); val anlar = depo.ogrenciYanitlari()
        fun yeri(q: List<OgrenciKaydi>, isi: Int, yer: Int, z0: Long, z1: Long) = q.firstOrNull { it.isi == isi && it.yer == yer && it.zaman(0) <= z0 + 2_000 && it.zaman(it.n - 1) >= z1 - 2_000 }
        fun olay(k: OgrenciKaydi, z0: Long, z1: Long, p: Float, w: Float, onayli: Boolean, simdiki: Float = Float.NaN): OgrenciOlayi? {
            val s = k.satir(z1) + 1; val b = maxOf(0, minOf(k.satir(z0 - 1) + 1, s - OgrenciGirisi.T)); return if (s - b < OgrenciGirisi.T) null else OgrenciOlayi(z1, k, b, s, p, w, onayli, simdiki).takeIf { it.baslar.isNotEmpty() } }
        val yanitlar = l.filter { !it.yonerge }.mapNotNull { o -> yeri(anlar, o.isi, o.yer, o.z0, o.z1)?.let { olay(it, o.z0, o.z1, o.p, 1f, true, o.simdiki) } }
        val yonergeler = l.filter { it.yonerge }.mapNotNull { o -> yeri(oturumlar, o.isi, o.yer, o.z0, o.z1)?.let { olay(it, o.z0, o.z1, o.p, YONERGE_AGIRLIK, false) } }
        return OgrenciEgitimi.Girdi(yanitlar, oturumlar) { y ->
            // Yönerge kullanıcının onayladığı gösteridir, sınava girmez. Etiketçilerin etiketi denetimi yetince tam, yetene dek az ağırlıkla katılır. Uç an denetim yetince ve benzerinin
            // yanıtı bu üyenin eğitimindeyse katılır.
            val gorunen = y.map { it.id }.toSet(); val gizli = yanitlar.filter { it.id !in gorunen }.minOfOrNull { it.bas } ?: Long.MAX_VALUE
            yonergeler + (if (pay < 1f) emptyList() else uclar.filter { u -> y.any { kotlin.math.abs(it.son - SURE - u.kaynak) < 3_000 } }.mapNotNull { u ->
                yeri(oturumlar, u.isi, u.aci, u.z, u.z + SURE)?.let { olay(it, u.z, u.z + SURE, if (u.dagilma == true) UC_P else 1 - UC_P, u.agirlik, false) } }) + (if (pay == 0f) emptyList() else etiketle(y.filter { it.kesin }.map { OyArsivi.Yanit(it.son, it.dagilma, if (it.son - it.bas > UZUN) it.bas else it.son) }, gizli)).mapNotNull { e ->
                val son = e.z + SURE; yeri(oturumlar, e.oturum.isi, e.oturum.aci, e.z, son)?.let { olay(it, e.z, son, e.p, e.agirlik * pay, false) } }
        }
    }

    fun json(): JSONObject? { val y = yargici ?: return null; val s = y.model.sonuc; val q = y.belge ?: s.bas
        fun d(x: AgModeli.Sayi) = JSONArray().put(x.dogru).put(x.n)
        return JSONObject().put("odak", d(q.odak)).put("dagilma", d(q.dagilma)).put("ag", if (y.ikisi) 2 else if (y.agKonusuyor) 1 else 0).put("neden", q.neden.name) }

    private companion object {
        const val ISTEK = "ogrenciIstek"; const val YENI = "ogrenciYeni"; const val SON = "ogrenciSon"; const val DENEME = "ogrenciDeneme"; const val GERI = "geri "
        /** Bir anın ilk satırından son satırına. */ const val SURE = (OgrenciGirisi.T - 1) * Duyu.ADIM; const val UC_P = 0.8f
        const val EN_COK_DENEME = 5; const val EN_UZUN = 3_600; const val EN_KISA = 180; const val YANIT_BOY = 60; const val UZUN_BOY = 300; /** Bundan uzun olayda kullanıcı süreyi söylemiştir. */ const val UZUN = 90_000L; const val COK_YANIT = 10; const val COK_ARA = 2 * 3_600_000L; const val EN_COK_OLAY = 1_200; /** Eğitimde bellekte duran en çok satır: 11 saat, yaklaşık 20 MB. */ const val EN_COK_SATIR = 40_000
        const val ERTELE = 3_600_000L; const val YONERGE_P = 0.92f; const val YONERGE_AGIRLIK = 0.6f
    }
}

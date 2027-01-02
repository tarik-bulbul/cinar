package com.tarikbulbul.cinar

import android.content.Context
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.AgDuyu
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Analiz
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.OgrenciEgitimi
import com.tarikbulbul.cinar.cekirdek.OgrenciGirisi
import com.tarikbulbul.cinar.cekirdek.OgrenciIleri
import com.tarikbulbul.cinar.cekirdek.OgrenciKaydi
import com.tarikbulbul.cinar.cekirdek.OgrenciModeli
import com.tarikbulbul.cinar.cekirdek.OgrenciOlayi
import com.tarikbulbul.cinar.cekirdek.OgrenciSecimi
import com.tarikbulbul.cinar.cekirdek.OgrenciYargici
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.UcHavuzu
import java.util.concurrent.ExecutorService
import org.json.JSONArray
import org.json.JSONObject

/**
 * Öğrencinin uygulama tarafı: saniyelik kayıt, yanıtların saklanması, eğitim vakti ve canlı yargı. Öğrenci Kurul'un
 * ayrı bir üyesidir: sınavını geçene dek sessiz denenir, geçince payını Kurul tartar.
 *
 * Çağrılar Merkez'in kilidi altındadır, [karar] dışında. Dosyalar yazan, eğitim agci iş parçacığındadır. Kayıtta görüntü yoktur.
 */
internal class OgrenciKati(private val c: Context, private val ayar: Ayarlar, private val depo: AgDeposu, private val etiketleyici: Etiketleyici,
                           private val yazan: ExecutorService, private val agci: ExecutorService, private val kilit: Any, /** İşin açısında ileri eğitim kaydı duruyor mu. */ private val ileriVar: (Int, Int) -> Boolean, private val sicak: () -> Boolean) {
    /**
     * Kullanıcının sözü. tur: y yanıt, n bilerek dağılma örneği ve eski serbest eğitimin onaylı yönergesi, i ileri eğitimin gösterisi, d ileri eğitimde kullanıcının adlandırdığı an,
     * a sonradan etiketlenen aralık: kaydı olağan ölçümünkidir, yalnız öğretir, sınava girmez.
     * [z0, z1]: saatler. simdiki: yanıt anında sistemin logiti. agirlik: yalnız ileri eğitimde, eğitimdeki payı.
     */
    class Olay(val tur: Char, val z0: Long, val z1: Long, val isi: Int, val yer: Int, val p: Float, val simdiki: Float, val agirlik: Float = 1f) {
        val yanit: Boolean get() = tur == 'y'; val yonerge: Boolean get() = tur == 'n'; val aralik: Boolean get() = tur == 'a'; val ileri: Boolean get() = tur == 'i' || tur == 'd'
        fun yaz() = "$tur $z0 $z1 $isi $yer $p $simdiki" + if (ileri) " $agirlik" else ""
        companion object { /** 4.8'in yedi alanlı satırı da okunur. */ fun oku(s: String): Olay? { val p = s.split(' '); if (p.size != (if (p[0] == "i" || p[0] == "d") 8 else 7) || p[0] !in TURLER) return null
            return Olay(p[0][0], p[1].toLongOrNull() ?: return null, p[2].toLongOrNull() ?: return null, p[3].toIntOrNull() ?: return null, p[4].toIntOrNull() ?: return null, p[5].toFloatOrNull()?.takeIf { it in 0f..1f } ?: return null, p[6].toFloatOrNull() ?: Float.NaN, p.getOrNull(7)?.let { it.toFloatOrNull()?.takeIf { a -> a in 0f..1f } ?: return null } ?: 1f) }
            private val TURLER = setOf("y", "n", "i", "d", "a") }
    }

    private var olaylar: List<Olay> = emptyList()
    /** Süren kayıt. Yalnız algının iş parçacığı ekler. */
    private var kayit = OgrenciKaydi(0, 0)
    /** Son biten kayıt. Saat dolunca sorulmuş an ondadır. */
    private var biten = kayit
    /** Süren kayıt bitince saklanır mı. */
    private var saklanir = false
    @Volatile private var yargici: OgrenciYargici? = null
    /** Dosyalar okundu. */
    var hazir = false; private set
    @Volatile private var no = 0; private var bekle = 0L
    var egitiyor = false; private set
    /** Süreç açıldığından beri sonuna varan eğitimler. */
    var bitirilen = 0; private set

    /** Söz hakkı olan öğrenci. */
    val konusan: OgrenciYargici? get() = yargici?.takeIf { it.belge != null }

    fun yukle() { val n = ++no; hazir = false
        yazan.execute { val o = depo.ogrenciOlaylari().mapNotNull(Olay::oku); val m = depo.ogrenci()
            val y = m?.let(::ac); synchronized(kilit) { if (n == no) { yargici?.close(); olaylar = o; yargici = y; hazir = true
                // Eldeki ağ duyguyla eğitildi. Bir kez, onsuz baştan eğitilir; o zamana dek eskisi konuşur.
                if (ayar.oku(DUYGUSUZ) == null) { ayar.sakla(DUYGUSUZ, "1"); if (y != null) iste() } } else y?.close() } } }
    private fun ac(m: OgrenciModeli): OgrenciYargici? = try { OgrenciYargici(m) { OgrenciAgi.ac(c) } } catch (e: Throwable) { Log.e("Cinar", "öğrenci", e); null }

    // ---- Kayıt ----

    /** Saniyenin satırı. akis: o saniyenin hareket satırları. sakla: kayıt bitince saklanır. */
    fun satir(s: Duyu.Satir, akis: List<FloatArray>, isi: Int, yer: Int, sakla: Boolean) {
        if (kayit.isi != isi || kayit.yer != yer || kayit.n >= EN_UZUN) bol(isi, yer)
        saklanir = sakla
        if (kayit.n == 0 || s.z > kayit.zaman(kayit.n - 1)) kayit.ekle(s, akis)
    }
    /** Süren kayıt biter, saklanır: etiketçiler onu etiketler, öğrenci ondan öğrenir. */
    private fun bol(isi: Int, yer: Int) { val k = kayit; val n = no; biten = k; kayit = OgrenciKaydi(isi, yer)
        if (saklanir && k.yer != 0 && k.n >= EN_KISA) yazan.execute { if (n == no) depo.ogrenciKayitYaz('g', k) } }
    /** Ölçüm bitti. */
    fun kes() { if (kayit.n > 0) bol(kayit.isi, kayit.yer) }
    /** Son 24 saniyenin yargısı. Satırı ekleyen iş parçacığından, kilit dışında çağrılır. */
    fun karar(): AgModeli.Karar? = try { yargici?.karar(kayit) } catch (e: Exception) { Log.e("Cinar", "öğrenci", e); null }

    /** Derin ağ için: [an]da biten 24 saniyenin zengin ölçüleri. */
    fun duyu(an: Long, isi: Int, yer: Int): AgDuyu? = kayit.takeIf { it.isi == isi && it.yer == yer }?.let { AgDuyu.al(it, an) }

    /** z'de biten bir dakikanın kopyası, sonradan yanıtlanacak an için. O sırada kayıt kesintiliyse null. */
    fun anKaydi(z: Long, isi: Int, yer: Int): OgrenciKaydi? { val k = kayit; val s = k.satir(z) + 1
        return if (k.isi != isi || k.yer != yer || s < OgrenciGirisi.T || z - k.zaman(s - 1) > 3_000 || !k.tam(s - OgrenciGirisi.T)) null else k.kesit(maxOf(0, s - YANIT_BOY), s) }

    /** Yanıtlanan an saklanır. z0, z: yanıtın kapsadığı süre, en çok bir dakika. k: anın kaydı, verilmezse süren ya da az önce biten kayıt. */
    fun yanit(z0: Long, z: Long, etiket: Int, simdiki: Float, isi: Int, yer: Int, k: OgrenciKaydi = if (kayit.satir(z) + 1 >= OgrenciGirisi.T) kayit else biten) {
        val s = k.satir(z) + 1
        if (yer == 0 || k.isi != isi || k.yer != yer || s < OgrenciGirisi.T || z - k.zaman(s - 1) > 3_000 || !k.tam(s - OgrenciGirisi.T)) return
        val q = k.kesit(maxOf(0, s - YANIT_BOY, minOf(k.satir(z0 - 1) + 1, s - OgrenciGirisi.T)), s)
        val p = when (etiket) { Etiket.ODAK -> 0f; Etiket.DAGILMA -> 1f; else -> 0.5f }
        ekle(listOf(Olay('y', q.zaman(0), q.zaman(q.n - 1), isi, yer, p, simdiki)), q, 'y')
        ayar.sakla(YENI, "${yeni + 1}")
    }
    /** z saatindeki yanıt daha uzun bir süreyi kapsıyor, ms. Kaydı en çok beş dakikaya uzar, önceki yanıtta durur. */
    fun uzat(z: Long, sure: Long, isi: Int, yer: Int) {
        val o = olaylar.lastOrNull { it.yanit && it.isi == isi && it.yer == yer && z - it.z1 in 0..3_000 } ?: return
        val k = listOf(kayit, biten).firstOrNull { it.isi == isi && it.yer == yer && it.n > 0 && it.zaman(0) <= o.z0 && it.satir(o.z1) >= 0 } ?: return
        val once = olaylar.filter { it !== o && !it.ileri && it.isi == isi && it.yer == yer && it.z1 < o.z1 }.maxOfOrNull { it.z1 } ?: 0L
        val s = k.satir(o.z1) + 1; val b = maxOf(s - UZUN_BOY, k.satir(maxOf(z - sure, once + 1) - 1) + 1, 0); if (k.zaman(b) >= o.z0) return
        val q = k.kesit(b, s); olaylar = olaylar - o; ekle(listOf(Olay('y', q.zaman(0), q.zaman(q.n - 1), isi, yer, o.p, o.simdiki)), q, 'y')
    }
    /** Kullanıcı z saatindeki yanıtını düzeltti ya da sildi (YOK). Kaydın sayıları ve o anki yargı değişmez. Birden çok olay uyuyorsa dokunulmaz. */
    fun duzelt(z: Long, isi: Int, yer: Int, eski: Int, yeni: Int): Boolean {
        val o = olaylar.filter { it.yanit && it.isi == isi && it.yer == yer && z - it.z1 in 0..3_000 && it.p == Etiket.hedef(eski) }.singleOrNull() ?: return false
        if (yeni == Etiket.YOK) { olayCikar({ it === o }) { depo.ogrenciKayitSil("y_${o.z1}_${isi}_$yer") }; return true }
        val q = Olay(o.tur, o.z0, o.z1, isi, yer, Etiket.hedef(yeni), o.simdiki); olaylar = olaylar.map { if (it === o) q else it }; val m = olaylar; val n = no
        yazan.execute { if (n == no) { yaz(m); depo.ogrenciAraYaz(null) } }; iste(); return true
    }
    /** Süren kaydın kopyası, bitince saklanacaksa. Bitenler dosyadadır. */
    fun suren(): OgrenciKaydi? = kayit.takeIf { saklanir && it.yer != 0 && it.n >= OgrenciGirisi.T }?.let { it.kesit(0, it.n) }
    /** Geçmişte etiketlenen aralık: yeni YOK geri alır, eski YOK ekler. Yinelenirse bir şey değişmez. */
    fun aralik(z0: Long, z1: Long, isi: Int, yer: Int, eski: Int, yeni: Int) {
        val o = olaylar.firstOrNull { it.aralik && it.z0 == z0 && it.z1 == z1 && it.isi == isi && it.yer == yer }
        if (yeni == Etiket.YOK) { if (o != null) olayCikar({ it === o }) {}; return }
        if (if (eski == Etiket.YOK) o != null else o == null || o.p != Etiket.hedef(eski)) return
        val q = Olay('a', z0, z1, isi, yer, Etiket.hedef(yeni), Float.NaN); olaylar = if (o == null) (olaylar + q).takeLast(EN_COK_OLAY) else olaylar.map { if (it === o) q else it }; val m = olaylar; val n = no
        yazan.execute { if (n == no) { yaz(m); depo.ogrenciAraYaz(null) } }; if (yargici != null || egitiyor) iste()
    }
    /** Kapının istediği dağılma yanıtı daha gelmedi: sorular ona yönelir. */
    val dagilmaAz: Boolean get() = hazir && olaylar.count { it.yanit && it.p == 1f } < OgrenciEgitimi.EN_AZ_DAGILMA

    private fun ekle(l: List<Olay>, k: OgrenciKaydi, tur: Char) {
        olaylar = (olaylar + l).takeLast(EN_COK_OLAY); val m = olaylar; val n = no
        yazan.execute { if (n == no) { depo.ogrenciKayitYaz(tur, k); yaz(m) } }
    }
    /** Yazan iş parçacığında çağrılır: on binlerce olayın metni kilidi tutmaz. */
    private fun yaz(l: List<Olay>) = depo.ogrenciOlayYaz(l.map { it.yaz() })

    // ---- Dağılma örneği ----

    /** Süren dağılma örneğinin kaydı. Yalnız bellektedir: yarım kalan bırakılır. */
    private var ornek: OgrenciKaydi? = null
    fun ornekSatir(s: Duyu.Satir, akis: List<FloatArray>, isi: Int, yer: Int) { if (akis.isEmpty() || yer == 0) return
        val k = ornek?.takeIf { it.isi == isi && it.yer == yer } ?: OgrenciKaydi(isi, yer).also { ornek = it }; if (k.n == 0 || s.z > k.zaman(k.n - 1)) k.ekle(s, akis) }
    fun ornekBirak() { ornek = null }
    /** Örneğin [son]dan öncesi saklanır. Yönerge gibi az ağırlıkla öğretir, sınava girmez; sınanan günün örneği o günü sınayan üyeye gitmez. Dönüş: kaydın son saati, kayıt yetmiyorsa null. */
    fun ornekBitir(son: Long, isi: Int, yer: Int): Long? { val k = ornek?.takeIf { it.isi == isi && it.yer == yer }; ornek = null; if (k == null) return null
        val q = k.kesit(0, k.satir(son) + 1); if (q.baslar(1).isEmpty()) return null; val o = Olay('n', q.zaman(0), q.zaman(q.n - 1), isi, yer, OgrenciIleri.DAGILMA_P, Float.NaN)
        ekle(listOf(o), q, 'k'); if (yargici != null || egitiyor) iste(); return o.z1 }
    /** an: örneğin [ornekBitir]den dönen saati. */
    fun ornekSil(isi: Int, yer: Int, an: Long) { val c = olaylar.filter { it.yonerge && it.isi == isi && it.yer == yer && it.z1 == an }.toHashSet(); if (c.isNotEmpty()) olayCikar({ it in c }) { depo.ogrenciKayitSil("k_${an}_${isi}_$yer") } }

    // ---- İleri eğitim ----

    /** Süren ileri eğitimin kaydı. Yarım kalıp sürdürülürse dosyadan gelir. */
    private var ileri: OgrenciIleri? = null; private var ileriOkunuyor = false
    /** Son biten ileri eğitimin örnekleri: hareket modeli çelişenleri bulunca ağırlıkları düşer, geri alınırsa hepsi silinir. */
    private class Son(val ad: String, val l: List<Pair<OgrenciIleri.Parca, Olay>>)
    private var sonIleri: Son? = null

    /** İleri eğitim başladı. surdu: yarım kalan sürdürülüyor. */
    fun ileriBasla(isi: Int, yer: Int, surdu: Boolean) { val i = OgrenciIleri(isi, yer); ileri = i; ileriOkunuyor = surdu; val n = no; if (surdu) yazan.execute { val y = depo.ogrenciYarim()?.let(OgrenciIleri::oku)?.takeIf { it.isi == isi && it.yer == yer }
        synchronized(kilit) { if (n == no && ileri === i) { ileriOkunuyor = false; if (y != null) ileri = y } } } }
    /** n: akışın satır sayısı. */
    fun ileriSatir(s: Duyu.Satir, akis: List<FloatArray>, n: Int) { if (!ileriOkunuyor) ileri?.ekle(s, akis, n) }
    /** Bölüm yarıda kalabilir: kayıt akışla birlikte saklanır. */
    fun ileriSakla() { val m = ileri?.takeIf { it.kayit.n > 0 }?.yaz() ?: return; val n = no; yazan.execute { if (n == no) depo.ogrenciYarimYaz(m) } }
    fun ileriBirak(sil: Boolean) { ileri = null; if (sil) { val n = no; yazan.execute { if (n == no) depo.ogrenciYarimYaz(null) } } }

    /** İleri eğitim bitti: kaydı saklanır, bölümleri ve kullanıcının adlandırdığı anlar örnek olur. Dönüş: kaydın ilk ve son saati, kayıt yoksa null. */
    fun ileriBitir(a: Akis): Pair<Long, Long>? { sonIleri = null; val i = ileri ?: return null; ileriBirak(true); i.kirp(a.n); val k = i.kayit; if (k.n < OgrenciGirisi.T) return null
        val l = i.parcalar(a).map { it to Olay(if (it.duzeltilen) 'd' else 'i', k.zaman(it.b), k.zaman(it.s - 1), i.isi, i.yer, it.p, Float.NaN, it.agirlik) }; if (l.isEmpty()) return null
        sonIleri = Son("i_${k.zaman(k.n - 1)}_${i.isi}_${i.yer}", l); ekle(l.map { it.second }, k, 'i'); iste(); return k.zaman(0) to k.zaman(k.n - 1) }
    /** Hareket modeli yeni bölümü öğrendi: dağılma gösterisinin çalışmaya benzettiği yerleri az öğretir. Etiket değişmez. ilk: bölümün akış dosyasındaki ilk satırı. */
    fun ileriCelisen(ilk: Int, bakilan: Set<Int>, ayiklanan: Set<Int>) { val s = sonIleri ?: return; val c = s.l.filter { OgrenciIleri.celisir(it.first, ilk, bakilan, ayiklanan) }.map { it.second }.toHashSet(); if (c.isEmpty()) return
        val yeni = s.l.map { (p, o) -> p to if (o in c) Olay(o.tur, o.z0, o.z1, o.isi, o.yer, o.p, o.simdiki, minOf(o.agirlik, OgrenciIleri.CELISEN)) else o }; val h = s.l.indices.associate { s.l[it].second to yeni[it].second }
        olaylar = olaylar.map { h[it] ?: it }; sonIleri = Son(s.ad, yeni); val m = olaylar; val n = no; yazan.execute { if (n == no) yaz(m) }; iste() }
    /** Son ileri eğitim geri alındı. */
    fun ileriGeri() { val s = sonIleri ?: return; sonIleri = null; val c = s.l.map { it.second }.toHashSet(); olayCikar({ it in c }) { depo.ogrenciKayitSil(s.ad) } }
    /** İşin bu açısındaki bütün ileri eğitimler silindi. */
    fun ileriSil(isi: Int, yer: Int) { sonIleri = null; if (olaylar.any { it.ileri && it.isi == isi && it.yer == yer }) olayCikar({ it.ileri && it.isi == isi && it.yer == yer }) { depo.ogrenciKayitSil(isi, yer, "i") } }
    /** Tek bir ileri eğitim silindi: [z0, z1] arasındaki örnekleri ve kaydı gider. tam: z1 kaydın bitişidir; değilse o arada biten tek bir kayıt varsa o gider. */
    fun ileriSil(isi: Int, yer: Int, z0: Long, z1: Long, tam: Boolean) {
        val c = olaylar.filter { it.ileri && it.isi == isi && it.yer == yer && it.z0 >= z0 && it.z1 <= z1 }.toHashSet()
        if (sonIleri?.l?.any { it.second in c } == true) sonIleri = null
        olayCikar({ it in c }) { if (tam) depo.ogrenciKayitSil("i_${z1}_${isi}_$yer")
            // Son bölüm kısaysa örneği yoktur: kaydın bitişi son örneğinkinden sonra olabilir.
            else java.io.File(this.c.filesDir, "ag/o").list()?.filter { val p = it.split('_'); p.size == 4 && p[0] == "i" && p[2] == "$isi" && p[3] == "$yer" && p[1].toLongOrNull()?.let { z -> z in z0..z1 } == true }?.singleOrNull()?.let(depo::ogrenciKayitSil) } }
    /** İşin bu açısında serbest eğitim kalmadı: yönergeleri ve oturum kayıtları gider. Yanıtlar ve olağan ölçümün kayıtları durur. */
    fun serbestBitti(isi: Int, yer: Int) = olayCikar({ it.yonerge && it.isi == isi && it.yer == yer }) { depo.ogrenciKayitSil(isi, yer, "k") }
    private fun olayCikar(hangi: (Olay) -> Boolean, sil: () -> Unit) { olaylar = olaylar.filterNot(hangi); val m = olaylar; val n = no
        yazan.execute { if (n == no) { sil(); yaz(m); depo.ogrenciAraYaz(null) } }; if (yargici != null || egitiyor) iste(true) }

    /** null: hepsi. yanit: kullanıcının yanıtları ve ileri eğitimleri de gider, yoksa yalnız serbest eğitimin ve olağan ölçümün kayıtları. */
    fun cikar(isi: Int?, yer: Int?, yanit: Boolean) {
        olaylar = olaylar.filterNot { (isi == null || it.isi == isi) && (yer == null || it.yer == yer) && (yanit || it.yonerge) }; kayit = OgrenciKaydi(0, 0); if (yanit) { sonIleri = null; ileri = null }
        biten = kayit; val m = olaylar; val n = no; yazan.execute { if (n == no) { depo.ogrenciKayitSil(isi, yer, if (yanit) "kgyi" else "kg"); yaz(m); depo.ogrenciAraYaz(null) } }
        if (yargici != null || egitiyor) iste(true)
    }
    /** Model ve yanıtlar gider. kayitlar: serbest eğitimin kayıtları da. Ağ klasörünün dosyalarını AgDeposu siler. */
    fun sil(kayitlar: Boolean) { no++; hazir = true; yargici?.close(); yargici = null; ayar.sakla(ISTEK, null); ayar.sakla(YENI, null); ayar.sakla(SON, null); ayar.sakla(DENEME, null)
        olaylar = if (kayitlar) emptyList() else olaylar.filter { !it.yanit && !it.aralik }; kayit = OgrenciKaydi(0, 0); biten = kayit; sonIleri = null; if (kayitlar) ileri = null
        val m = olaylar; if (!kayitlar) yazan.execute { depo.ogrenciKayitSil(null, null, "y"); yaz(m) } }

    // ---- Eğitim ----

    private val yeni: Int get() = ayar.oku(YENI)?.toIntOrNull() ?: 0
    /** İstek eğitim bitince silinir: uygulama yarıda kapanırsa unutulmaz. geri: veri silindi, eski model yenisi çıkmasa da kalmaz. */
    private fun iste(geri: Boolean = false) { ayar.sakla(ISTEK, (if (geri || ayar.oku(ISTEK)?.startsWith(GERI) == true) GERI else "") + System.nanoTime()); bekle = 0L }

    /** Serbest eğitim açıldı: ısı yüzünden ertelenmiş eğitim beklemez. */
    fun beklemeyiBirak() { bekle = 0L }

    /** Eğitimin vakti geldi: ileri eğitimden sonra hemen, onun dışında üç yeni yanıtla günde bir, on yeni yanıt birikince iki saatte bir. serbest: serbest eğitim sürüyor,
     * tek yeni yanıt yeter. [yeni] sonuna varan her denemede sıfırlanır: aynı yanıtlarla ikinci aday denenmez. */
    fun bekliyor(t: Long, serbest: Boolean = false): Boolean { if (!hazir) return false; val son = ayar.oku(SON)?.toLongOrNull() ?: 0L
        return ayar.oku(ISTEK) != null || serbest && yeni > 0 || yeni >= 3 && (Analiz.gunBasi(son) != Analiz.gunBasi(t) || yeni >= COK_YANIT && t - son !in 0..COK_ARA) }

    /** Hiçbir eğitimin görmediği yanıt var. */
    val yeniVar: Boolean get() = hazir && yeni > 0
    /** Isı ya da hata yüzünden ertelendi. */
    fun ertelendi(t: Long): Boolean = bekle - t in 1..ERTELE
    /** Sonuna varan son eğitimin anı, 0: yok. Adayı kabul edilmediyse [sonuc]unkinden yenidir. */
    val sonDeneme: Long get() = ayar.oku(SON)?.toLongOrNull() ?: 0L
    val sonuc: OgrenciModeli.Sonuc? get() = yargici?.model?.sonuc
    /** Kullanıcının kesin yanıtları; sınav yalnız bunlardandır. */
    fun yanitSayisi(dagilma: Boolean): Int = olaylar.count { it.yanit && it.p == (if (dagilma) 1f else 0f) }

    /** Saniyede bir. mesgul: başka bir model eğitiliyor. dur: eğitimi başlatanın durdurma isteği; kaldığı yer saklanır, eğitim ertelenmiş sayılmaz.
     * iplik: serbest eğitimin iş parçacığı sayısı, 0: olağan. */
    fun bak(t: Long, mesgul: Boolean, iplik: Int = 0, dur: () -> Boolean = { false }) {
        if (egitiyor || mesgul || sicak() || bekle - t in 1..ERTELE || !bekliyor(t, iplik > 0)) return
        val n = no; val l = olaylar; val uclar = etiketleyici.benzerler; val arsiv = etiketleyici.arsiv; val etiketci = etiketleyici.model; val ileriler = l.filter { it.ileri }.map { it.isi to it.yer }.distinct().filter { ileriVar(it.first, it.second) }.toSet(); val im = ayar.oku(ISTEK); val once = yeni
        // Ağ, uygulamayı arka arkaya kapattıysa bu kez yalnız baş kurulur.
        val deneme = ayar.oku(DENEME)?.toIntOrNull() ?: 0; ayar.sakla(DENEME, "${deneme + 1}")
        egitiyor = true
        agci.execute {
            var ag: OgrenciAgi? = null
            val s = try {
                yazan.submit(Runnable { }).get()
                if (deneme < 3) ag = OgrenciAgi.ac(c, if (iplik > 0) minOf(iplik, EN_COK_IPLIK) else 2)
                val ara = OgrenciEgitimi.Ara(depo.ogrenciAra()) { m -> ayar.sakla(DENEME, null); yazan.execute { if (n == no) depo.ogrenciAraYaz(m) } }
                OgrenciEgitimi.egit(girdi(l.filter { !it.ileri || it.isi to it.yer in ileriler }, uclar, etiketci.denetim.pay(etiketci.oncelik), { y, gizli, gunler -> arsiv.yumusak(y, etiketci.denetim, etiketci.oncelik, etiketci.hafiza, gizli) { it in gunler } }), t, ag, ara) { sicak() || n != no || dur() }
            } catch (e: Throwable) { Log.e("Cinar", "öğrenci eğitimi", e); null } finally { runCatching { ag?.close() } }
            val y = s?.model?.let(::ac)
            synchronized(kilit) {
                egitiyor = false
                if (n != no) { y?.close(); return@synchronized }
                // Arka arkaya hata veren eğitim bırakılır, yeni yanıtlarla yeniden denenir.
                val birak = s == null && deneme >= EN_COK_DENEME; if (s != null || birak) ayar.sakla(DENEME, null)
                if (s?.durdu == true && dur() && !sicak()) return@synchronized
                if (s == null && !birak || s?.durdu == true) { bekle = t + if (s != null && iplik > 0) SOGUMA else ERTELE; return@synchronized }
                if (s != null) bitirilen++
                if (ayar.oku(ISTEK) == im) ayar.sakla(ISTEK, null)
                ayar.sakla(SON, "$t"); ayar.sakla(YENI, "${(yeni - once).coerceAtLeast(0)}"); yazan.execute { if (n == no) depo.ogrenciAraYaz(null) }
                // Sözü olan ya da en az eskisi kadar yanıtla sınanan yeni model, sözü olmasa da eskisinin yerine geçer. Yedekten gelen model az veriyle ezilmez.
                val eski = yargici; val geri = im?.startsWith(GERI) == true
                if (y != null && (geri || eski == null || y.belge != null || y.model.sonuc.bas.sayi >= eski.model.sonuc.bas.sayi)) { yargici = y; eski?.close(); yazan.execute { if (n == no) depo.ogrenciYaz(y.model) } }
                else { y?.close(); if (geri) { yargici = null; eski?.close(); yazan.execute { if (n == no) depo.ogrenciYaz(null) } } }
            }
        }
    }

    private fun girdi(l: List<Olay>, uclar: List<UcHavuzu.Uc>, pay: Float, etiketle: (List<OyArsivi.Yanit>, Long, Set<Long>) -> List<OyArsivi.Etiketi>): OgrenciEgitimi.Girdi {
        // Bellek yetmiyorsa eğitim dengeli bir örnek alır: iki yanıttan eşit, yarısı en yeniler, kalanı bütün geçmişten.
        val yer = Runtime.getRuntime().maxMemory(); val sorulan = OgrenciSecimi.dengeli(l.filter { it.yanit }, OgrenciSecimi.yanit(yer)) { it.p > 0.5f }
        val oturumlar = depo.ogrenciOturumlari(OgrenciSecimi.satir(yer), ileriVar); val anlar = depo.ogrenciYanitlari(sorulan.map { Triple(it.z1, it.isi, it.yer) })
        fun yeri(q: List<OgrenciKaydi>, isi: Int, yer: Int, z0: Long, z1: Long) = q.firstOrNull { it.isi == isi && it.yer == yer && it.zaman(0) <= z0 + 2_000 && it.zaman(it.n - 1) >= z1 - 2_000 }
        fun olay(k: OgrenciKaydi, z0: Long, z1: Long, p: Float, w: Float, onayli: Boolean, simdiki: Float = Float.NaN, gosteri: Boolean = false): OgrenciOlayi? {
            val s = k.satir(z1) + 1; val b = maxOf(0, minOf(k.satir(z0 - 1) + 1, s - OgrenciGirisi.T)); return if (s - b < OgrenciGirisi.T) null else OgrenciOlayi(z1, k, b, s, p, w, onayli, simdiki, gosteri).takeIf { it.baslar.isNotEmpty() } }
        val yanitlar = sorulan.mapNotNull { o -> yeri(anlar, o.isi, o.yer, o.z0, o.z1)?.let { olay(it, o.z0, o.z1, o.p, 1f, true, o.simdiki) } }
        val yonergeler = l.filter { it.yonerge || it.aralik }.mapNotNull { o -> yeri(oturumlar, o.isi, o.yer, o.z0, o.z1)?.let { olay(it, o.z0, o.z1, o.p, YONERGE_AGIRLIK, false) } }
        val gosteriler = l.filter { it.ileri }.mapNotNull { o -> yeri(oturumlar, o.isi, o.yer, o.z0, o.z1)?.let { olay(it, o.z0, o.z1, o.p, o.agirlik, true, gosteri = true) } }
        return OgrenciEgitimi.Girdi(yanitlar + gosteriler, oturumlar) { y ->
            // Yönerge kullanıcının onayladığı gösteridir, sınava girmez. Etiketçilerin etiketi denetimi yetince tam, yetene dek az ağırlıkla katılır. Uç an denetim yetince ve benzerinin
            // yanıtı bu üyenin eğitimindeyse katılır.
            val gorunen = y.map { it.id }.toSet(); val saklanan = yanitlar.filter { it.id !in gorunen }; val gizli = saklanan.minOfOrNull { it.bas } ?: Long.MAX_VALUE; val gunler = saklanan.flatMap { listOf(it.bas / GUN, it.son / GUN) }.toSet()
            yonergeler + (if (pay < 1f) emptyList() else uclar.filter { u -> y.any { kotlin.math.abs(it.son - SURE - u.kaynak) < 3_000 } && u.z / GUN !in gunler && (u.z + SURE) / GUN !in gunler }.mapNotNull { u ->
                yeri(oturumlar, u.isi, u.aci, u.z, u.z + SURE)?.let { olay(it, u.z, u.z + SURE, if (u.dagilma == true) UC_P else 1 - UC_P, u.agirlik, false) } }) + (if (pay == 0f) emptyList() else etiketle(y.filter { it.kesin }.map { OyArsivi.Yanit(it.son, it.dagilma, if (it.son - it.bas > UZUN) it.bas else it.son) }, gizli, gunler)).mapNotNull { e ->
                val son = e.z + SURE; yeri(oturumlar, e.oturum.isi, e.oturum.aci, e.z, son)?.let { olay(it, e.z, son, e.p, e.agirlik * pay, false) } }
        }
    }

    fun json(): JSONObject? { val y = yargici ?: return null; val s = y.model.sonuc; val q = y.belge ?: s.bas
        fun d(x: AgModeli.Sayi) = JSONArray().put(x.dogru).put(x.n)
        return JSONObject().put("odak", d(q.odak)).put("dagilma", d(q.dagilma)).put("ag", if (y.ikisi) 2 else if (y.agKonusuyor) 1 else 0).put("neden", q.neden.name) }

    private companion object {
        const val DUYGUSUZ = "ogrenciDuygusuz"; const val ISTEK = "ogrenciIstek"; const val YENI = "ogrenciYeni"; const val SON = "ogrenciSon"; const val DENEME = "ogrenciDeneme"; const val GERI = "geri "
        /** Bir anın ilk satırından son satırına. */ const val SURE = (OgrenciGirisi.T - 1) * Duyu.ADIM; const val UC_P = 0.8f; const val GUN = 86_400_000L
        const val EN_COK_DENEME = 5; const val EN_UZUN = 3_600; const val EN_KISA = 180; const val YANIT_BOY = 60; const val UZUN_BOY = 300; /** Bundan uzun olayda kullanıcı süreyi söylemiştir. */ const val UZUN = 90_000L; const val COK_YANIT = 10; const val COK_ARA = 2 * 3_600_000L; const val EN_COK_OLAY = 50_000
        const val ERTELE = 3_600_000L; /** Serbest eğitimde ısınınca verilen ara. */ const val SOGUMA = 300_000L; const val EN_COK_IPLIK = 4; const val YONERGE_AGIRLIK = 0.6f
    }
}

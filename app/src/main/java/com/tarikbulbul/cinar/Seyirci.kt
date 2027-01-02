package com.tarikbulbul.cinar

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.Analiz
import com.tarikbulbul.cinar.cekirdek.Arsiv
import com.tarikbulbul.cinar.cekirdek.Baz
import com.tarikbulbul.cinar.cekirdek.DakikaOzeti
import com.tarikbulbul.cinar.cekirdek.DikkatMotoru
import com.tarikbulbul.cinar.cekirdek.Dilim
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.EtiketModeli
import com.tarikbulbul.cinar.cekirdek.FotoIzi
import com.tarikbulbul.cinar.cekirdek.FotoKumesi
import com.tarikbulbul.cinar.cekirdek.GecisAlistirma
import com.tarikbulbul.cinar.cekirdek.GecisModeli
import com.tarikbulbul.cinar.cekirdek.Hece
import com.tarikbulbul.cinar.cekirdek.HeceKaydi
import com.tarikbulbul.cinar.cekirdek.Istatistik
import com.tarikbulbul.cinar.cekirdek.Kimlik
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Neden
import com.tarikbulbul.cinar.cekirdek.OdakModeli
import com.tarikbulbul.cinar.cekirdek.OrtamImzasi
import com.tarikbulbul.cinar.cekirdek.OrtamIzleyici
import com.tarikbulbul.cinar.cekirdek.Ortamlar
import com.tarikbulbul.cinar.cekirdek.Oruntu
import com.tarikbulbul.cinar.cekirdek.OturumKaydedici
import com.tarikbulbul.cinar.cekirdek.OyArsivi
import com.tarikbulbul.cinar.cekirdek.Rapor
import com.tarikbulbul.cinar.cekirdek.Saglama
import com.tarikbulbul.cinar.cekirdek.Seyir
import com.tarikbulbul.cinar.cekirdek.SeyirAkisi
import com.tarikbulbul.cinar.cekirdek.SeyirEgitimi
import com.tarikbulbul.cinar.cekirdek.SeyirEtiketi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.util.concurrent.ExecutorService
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

/**
 * Seyir katmanının uygulama tarafı: dizi modeli, ortamlar, kişi imzası, hece arşivi, oturum kaydı, eğitim zamanı ve raporlar.
 * Bütün çağrılar Merkez'in kilidi altındadır. Dosya işleri yazan, eğitim agci iş parçacığında yapılır. Veri tabletten çıkmaz.
 */
internal class Seyirci(
    private val c: Context, private val ayar: Ayarlar, private val depo: Depo, private val agDepo: AgDeposu, private val akislar: AkisDeposu,
    private val motor: DikkatMotoru, private val yazan: ExecutorService, private val agci: ExecutorService, private val kilit: Any,
    /** Etiketçilerin arşivi ve güveni. */ private val etiketci: () -> Pair<OyArsivi, EtiketModeli>, private val sicak: () -> Boolean,
) {
    val akis = SeyirAkisi(::once).also { it.sonra = ::sonra }
    private var on: SeyirModeli? = null
    var kisisel: SeyirModeli? = null; private set
    val ortamlar = Ortamlar()
    private val izleyici = OrtamIzleyici(ortamlar)
    val kaydedici = OturumKaydedici()
    private val tampon = ArrayList<HeceKaydi>(); private var sonYazma = 0L
    /** Ortam atanana kadar olağan bu oturumun son hecelerinden çıkar. */
    private val yerel = ArrayDeque<FloatArray>(); private var yerelBaz: Baz? = null
    /** null: dosyadan daha okunmadı. */
    private var etiketler: MutableList<SeyirEtiketi>? = null
    private var profil: Kimlik.Profil? = Kimlik.Profil.oku(ayar.oku(KIMLIK))
    /** Birleşen ortamların eski numaraları. */
    private val esler = HashMap<Int, Int>().also { m -> ayar.oku(ESLER)?.split(' ')?.forEach { p -> p.split(':').takeIf { it.size == 2 }?.let { m[it[0].toInt()] = it[1].toInt() } } }
    var isi = 0; var yer = 0
    @Volatile var egitiyor = false; private set
    /** Süreç açıldığından beri sonuna varan eğitimler ve ilerleyen alıştırma dilimleri. */
    var biten = 0; private set
    /** İstekle yarıda kesilen tam ve ağır eğitimler: ara kayıtları yoktur, baştan başlarlar. */
    var kesilen = 0; private set
    /** Dosyalar okundu. */
    val hazir: Boolean get() = etiketler != null
    /** İleri eğitimin isteği kaç kez denendi. -1: istek yok. Ayarlarda da durur: ısınma ya da uygulamanın kapanması isteği silmez. */
    private var deneme = ayar.oku(ISTEK)?.toIntOrNull()?.takeIf { it < EN_COK_DENEME } ?: -1
    @Volatile private var istek = if (deneme >= 0) AGIR else 0; private var istekAni = 0L; @Volatile private var no = 0
    /** Yarıda kalan ileri eğitim isteğinin yeniden deneneceği an. */
    private var bekle = 0L; private var isindi = false
    private var sonEgitim = 0L; private var sonTam = ayar.oku(SON_TAM)?.toLongOrNull() ?: 0L
    private var yeniEtiket = ayar.oku(YENI)?.toIntOrNull() ?: 0
    /** Geçiş ağlarının etiketsiz alıştırması. Yalnız agci iş parçacığında okunur ve değişir. */
    private var alistirma: GecisAlistirma.Durum? = null; private var alistirmaNo = -1
    /** Sonraki alıştırma dilimi bundan önce başlamaz. */
    private var alistirmaAni = 0L; private var alistirmaYarim = false
    /** Eşiği aşmadığı görülen yanıtların izi. Yenisi gelmeden tam eğitim istenmez: alıştırmanın sırasını her saniye kapardı. */
    private var eksikIz: String? = null

    /** Başlangıç modeli, kişisel model, etiketler ve ortamlar dosyadan. */
    fun yukle() {
        val n = ++no
        yazan.execute {
            val o = runCatching { SeyirModeli.oku(Saglama.al(Base64.decode(c.assets.open("seyir_on.txt").use { String(it.readBytes()) }, Base64.DEFAULT))!!) }.getOrNull()
            if (o == null) Log.e("Cinar", "seyir başlangıç modeli okunamadı")
            val k = agDepo.seyir(); val e = agDepo.etiketler(); val ort = agDepo.ortamlar()
            synchronized(kilit) {
                if (n != no) return@synchronized
                on = o; kisisel = k; etiketler = e.toMutableList(); akis.model = k ?: o
                if (ort != null && !ortamlar.oku(ort)) Log.e("Cinar", "ortamlar okunamadı")
            }
        }
    }

    // ---- Canlı akış ----

    private fun once(z: Long, h: FloatArray) {
        if (izleyici.hece(z, h, motor.egimi)) ortamSakla()
        yerel.addLast(h); while (yerel.size > 300) yerel.removeFirst()
        if (yerel.size >= 15 && (yerelBaz == null || yerel.size % 15 == 0)) yerelBaz = Baz.kur(yerel.toList())
        akis.baz = izleyici.ortam?.baz ?: yerelBaz
    }

    private fun sonra(z: Long, h: FloatArray, k: SeyirModeli.Karar?) {
        kaydedici.hece(z, h, k)
        // "Kendini eğitme" kapalıyken eğitim verisi tutulmaz.
        if (motor.ayar.egitim) tampon.add(HeceKaydi(z, kaydedici.oturum, ortamNo, isi, yer, (motor.dalgin * 100).roundToInt(), // Üç dakikalık yolun yargısı: sonraki aday aynı yolla karşılaştırılır.
            k?.let { (OdakModeli.sigmoid(it.kisa) * 100).roundToInt() } ?: -1, h))
    }

    val model: SeyirModeli? get() = akis.model
    val ortamNo: Int get() = izleyici.ortam?.id ?: 0

    /** Fotoğraf etiketleri değişince: hecelerin fotoğraflara benzerliği. */
    fun fotoKoy(f: FotoKumesi) {
        if (f === fotoKumesi && f.surum == fotoSurum) return
        fotoKumesi = f; fotoSurum = f.surum
        akis.foto = if (f.bos) null else FotoIzi(f.temsil(true), f.temsil(false)).takeIf { !it.bos }
    }
    /** Hecelerin karşılaştırılacağı fotoğraflar belli. Süreç ölçümsüz açıldıysa daha değildir. */
    val fotoBelli: Boolean get() = fotoKumesi != null
    private var fotoKumesi: FotoKumesi? = null; private var fotoSurum = -1

    fun kimlik(o: FloatArray) = kaydedici.kimlik(o)

    /** Arşiv beş dakikada bir diske yazılır. */
    fun yaz(t: Long, zorla: Boolean = false) {
        if (tampon.isEmpty() || !zorla && t - sonYazma < 300_000) return
        sonYazma = t; val l = ArrayList(tampon); tampon.clear(); yazan.execute { agDepo.arsivEkle(l) }
    }

    private fun ortamSakla() { val m = ortamlar.yaz(); yazan.execute { agDepo.ortamYaz(m) } }

    // ---- Oturum: başlat ile durdur arası ----

    fun basla(t: Long) { kaydedici.basla(t); izleyici.sifirla(); yerel.clear(); yerelBaz = null; akis.kes() }

    fun dakika(o: DakikaOzeti, derin: Boolean, isik: Float) { kaydedici.dakika(o, isi, yer, ortamNo, derin, isik)?.let { depo.oturumDakikaYaz(it) } }

    private fun kisiFarkli(): Boolean = kaydedici.kimlikOrta()?.let { profil?.farkli(it) } ?: false

    /** Dönüş: birleşen ortamlar, (kalan, silinen) çiftleri. */
    fun bitir(s: Long, dilimler: List<Dilim>, odaklar: List<Dilim>, derinMs: Long): List<Pair<Int, Int>> {
        if (!kaydedici.suruyor) return emptyList()
        val orta = kaydedici.kimlikOrta(); val farkli = kisiFarkli()
        if (orta != null && !farkli) profil = (profil?.ekle(orta) ?: Kimlik.Profil(orta, 1)).also { ayar.sakla(KIMLIK, it.yaz()) }
        kaydedici.bitir(s, isi, yer, ortamNo, dilimler, odaklar, derinMs, farkli, izleyici.degisim)?.let { o -> if (o.masadaMs >= 60_000) depo.oturumYaz(o) }
        val b = ortamlar.birlestir()
        if (b.isNotEmpty()) { for ((kalan, silinen) in b) { esler[silinen] = kalan; for (e in esler.keys.toList()) if (esler[e] == silinen) esler[e] = kalan }
            ayar.sakla(ESLER, esler.entries.joinToString(" ") { it.key.toString() + ":" + it.value }) }
        ortamSakla(); yaz(s, true); izleyici.sifirla(); akis.kes()
        return b
    }

    // ---- Etiketler ve eğitim ----

    /** Bir anın oturumu ve yeri. Sonradan yanıtlanacak an için o sırada alınır. */
    class Nerede(val oturum: Long, val isi: Int, val yer: Int, val ortam: Int, val kisiFarkli: Boolean)
    fun nerede() = Nerede(kaydedici.oturum, isi, yer, ortamNo, kisiFarkli())

    /** Kullanıcının yanıtı. z: sorunun ya da uyarının anı; dizi ondan önceki 3 dakikadır. secili: an model ya da kümeleme tarafından seçildi. */
    fun yanit(z: Long, etiket: Int, secili: Boolean, n: Nerede = nerede()) {
        val l = etiketler ?: return
        if (!motor.ayar.egitim) return
        l.add(SeyirEtiketi(z, etiket, if (secili) Dizi.SECILI else Dizi.YANIT, n.oturum, n.isi, n.yer, n.ortam, n.kisiFarkli))
        while (l.size > 5000) l.removeAt(0)
        val k = ArrayList(l); yazan.execute { agDepo.etiketYaz(k) }
        yeniEtiket++; ayar.sakla(YENI, yeniEtiket.toString())
        iste(if (kisisel != null) KISA else TAM, z)
    }

    /** "Ne zamandır böyleydin?" yanıtı. z: yanıtlanan sorunun anı. Yeni bir yanıt sayılmaz: etiketin süresi olur. */
    fun sureYaz(z: Long, sure: Long) {
        val l = etiketler ?: return; val i = l.indexOfLast { it.z == z }; if (i < 0 || sure <= 0) return
        l[i] = l[i].sureli(sure); val k = ArrayList(l); yazan.execute { agDepo.etiketYaz(k) }
    }

    /** Kullanıcının yanıtları, yeniden kurulamayan kaynaklarıyla. */
    fun yanitlar(): List<SeyirEtiketi> = etiketler.orEmpty().toList()

    /** Geçmişte etiketlenen aralığın etiketi. Yeni yanıt sayılmaz; kısa ince ayar yalnız son yanıtlara baktığı için tam eğitim istenir. */
    fun aralikEkle(e: SeyirEtiketi, t: Long): Boolean {
        val l = etiketler ?: return false; if (l.any { it.z == e.z }) return false
        l.add(l.indexOfFirst { it.z > e.z }.let { if (it < 0) l.size else it }, e); val k = ArrayList(l); yazan.execute { agDepo.etiketYaz(k) }; eksikIz = null
        agirIste(t); return true
    }

    /** Kullanıcı yanıtını düzeltti ya da sildi (YOK). Silinen yanıtı bilen model kalmaz, düzeltilende yenisi gelene dek eldeki durur. */
    fun duzelt(z: Long, eski: Int, yeni: Int, t: Long): Boolean {
        val l = etiketler ?: return false; if (l.none { it.z == z && it.etiket == eski }) return false
        if (yeni == Etiket.YOK) l.removeAll { it.z == z && it.etiket == eski } else for (i in l.indices) { val e = l[i]; if (e.z == z && e.etiket == eski) l[i] = SeyirEtiketi(e.z, yeni, e.kaynak, e.oturum, e.isi, e.yer, e.ortam, e.kisiFarkli, e.sure) }
        val k = ArrayList(l); yazan.execute { agDepo.etiketYaz(k) }; eksikIz = null
        if (yeni == Etiket.YOK) unut(t) else agirIste(t)
        return true
    }

    /** İleri eğitim bitti: kullanıcı bekliyor, bütün çekirdeklerle eğitilir. */
    fun agirIste(t: Long) { denemeYaz(0); bekle = 0; iste(AGIR, t) }

    /** Dağılma örneği eklendi. Günde bir tam eğitim yeter: art arda verilen örnekler sonrakine birlikte girer. O gün yanıt yoksa örnek daha öğretmez, eğitim istenmez. */
    fun ornekIste(t: Long) { if (etiketler?.any { Arsiv.gunu(it.z) == Arsiv.gunu(t) } == true && Analiz.gunBasi(t) != Analiz.gunBasi(sonTam)) agirIste(t) }

    /** Bir ileri eğitim kaydı silindi ya da geri alındı. Model onu bilmeyi sürdürmesin: onsuz, baştan kurulur. */
    fun unut(t: Long) {
        if (etiketler == null || kisisel == null && !egitiyor) return
        no++; kisisel = null; akis.model = on; yazan.execute { agDepo.seyirYaz(null) }; agirIste(t)
    }

    private fun denemeYaz(n: Int) { deneme = n; ayar.sakla(ISTEK, if (n < 0) null else n.toString()) }

    private fun iste(tur: Int, t: Long) { if (tur > istek) istek = tur; istekAni = t }

    /**
     * Saniyede bir. Kısa ince ayar: son yanıttan 2 dakika sonra, en çok 20 dakikada bir. Tam eğitim: kişisel model yokken eşik
     * aşılınca, sonra günde bir. Ağır eğitim: ileri eğitimden sonra. Yarıda kalırsa on dakika sonra yeniden denenir.
     * kayitlar: ileri eğitim kayıtlarının işi, açısı ve yapıldığı an; yalnız dağılma örneği varsa 0. dur: eğitimi başlatanın durdurma isteği; duran eğitim sırasını korur.
     * iplik: serbest eğitimin iş parçacığı sayısı, 0: olağan. Serbest eğitimde yirmi dakika ve günde bir sınırı yoktur, yeni yanıt gerekir.
     * alistirma: bekleyen eğitim yoksa etiketsiz alıştırma yapılabilir; yanlışsa sırasını çağıran verir ([alistirmaBak]).
     */
    fun bak(t: Long, uygun: Boolean, iplik: Int = 0, dur: () -> Boolean = { false }, alistirma: Boolean = true, kayitlar: () -> List<Triple<Int, Int, Long>>) {
        if (egitiyor || !uygun || sicak() || etiketler == null) return
        if (istek == 0 && tamVakti(t)) istek = TAM
        if (iplik > 0 && istek in KISA..TAM) {
            // Aynı yanıtlarla yeni aday denenmez. Yanıtlar birikince kısa ve tam eğitim aynı veriyi ayrı ayrı denemesin, yalnız tam olan yapılır.
            if (ayar.oku(IZ) == iz()) istek = 0 else if (yeniEtiket >= TAM_YANIT || Analiz.gunBasi(t) != Analiz.gunBasi(sonTam)) istek = TAM
        }
        if (istek == 0) { if (alistirma) alistir(t, iplik, dur); return }
        if (istek == KISA && (t - istekAni < 120_000 || iplik == 0 && t - sonEgitim < 20 * 60_000L)) return
        if ((istek == AGIR || iplik > 0) && bekle - t in 1..BEKLEME) return
        val k = kayitlar(); val e = etiketler!!.filter { !it.kisiFarkli && it.etiket != Etiket.KISMEN }
        // Eşik aşılmadıysa ve ileri eğitim kaydı yoksa kişisel model kurulmaz: diziler okunmadan bırakılır.
        if (k.none { it.third > 0L } && (e.count { it.etiket == Etiket.DAGILMA } < SeyirEgitimi.EN_AZ_DAGILMA || e.count { it.etiket == Etiket.ODAK } < SeyirEgitimi.EN_AZ_ODAK)) {
            istek = 0; denemeYaz(-1); eksikIz = iz(); if (iplik > 0) ayar.sakla(IZ, iz())
            if (alistirma) alistir(t, iplik, dur); return }
        // Üyelerinin hangi günü görmediği bilinmeyen eski modelin üstüne ince ayar yapılmaz.
        val tur = if (istek == KISA && kisisel?.bolumler.isNullOrEmpty()) TAM else istek; istek = 0
        egit(t, tur, k, iplik, dur)
    }
    /** Bekleyen etiketli eğitim yoksa bir alıştırma dilimi. */
    fun alistirmaBak(t: Long, iplik: Int, dur: () -> Boolean) { if (!egitiyor && !sicak() && etiketler != null && istek == 0) alistir(t, iplik, dur) }
    /** Son denenen yanıtların izi. İleri eğitim kaydı değişince ağır eğitim ayrıca istenir. */
    private fun iz() = etiketler!!.let { "${it.size} ${it.lastOrNull()?.z ?: 0L}" }
    private fun tamVakti(t: Long) = yeniEtiket > 0 && Analiz.gunBasi(t) != Analiz.gunBasi(sonTam) && t - sonEgitim > 3_600_000L && iz() != eksikIz
    fun bekliyor(t: Long): Boolean = hazir && (istek != 0 || tamVakti(t))
    /** Tam eğitimin görmediği yanıt var ve bu etiketler yetersiz bulunmadı. */
    val yeniVar: Boolean get() = hazir && yeniEtiket > 0 && iz() != eksikIz
    /** Bekleyen eğitim, [bak]taki beklemelerden birinde. serbest: serbest eğitim sürüyor. */
    fun ertelendi(t: Long, serbest: Boolean): Boolean = istek == KISA && !serbest && (t - istekAni < 120_000 || t - sonEgitim < 20 * 60_000L) || (istek == AGIR || serbest) && bekle - t in 1..BEKLEME
    /** Sonuna varan son eğitimin günlük satırı: an, tür, [SeyirEgitimi.Neden] sırası, odakta doğru ve sayı, dağılmada doğru ve sayı. Yoksa null. */
    val sonDeneme: List<Long>? get() = ayar.oku(GUNLUK)?.trimEnd()?.substringAfterLast('\n')?.split(' ')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 7 }
    /** Etiketsiz alıştırma hedefine varmadı, sıradaki dilimin vakti birkaç dakika içinde gelecek. */
    fun alistirmaArasi(t: Long): Boolean = istek == 0 && alistirmaYarim && alistirmaAni - t <= ALISTIRMA_ARASI

    /** Yanıtın sınama grubu: günü. Gece yarısının iki yanındaki yanıtların pencereleri ortak hece taşır, ikincisi önceki günle birlikte saklanır. */
    private fun gruplar(et: List<SeyirEtiketi>): Map<Long, Long> {
        val gunler = HashMap<Long, Long>(); var onceki: SeyirEtiketi? = null
        for (e in et.sortedBy { it.z }) { gunler[e.z] = onceki?.takeIf { e.z - it.z < 200_000 }?.let { gunler.getValue(it.z) } ?: Arsiv.gunu(e.z); onceki = e }
        return gunler
    }

    /**
     * Boş zamanda geçiş ağlarının etiketsiz alıştırması: en çok bir dakikalık dilimler, aralarında beş dakika. Yeni bir eğitim isteği
     * gelince ya da tablet ısınınca durur, kaldığı yerden sürer. Bugünün heceleri okunmaz: daha yanıtları gelmedi.
     * Serbest eğitimde ara, sırası gelen öteki eğitim başlayabilsin diye birkaç saniyedir; ölçüme tek iş parçacığı kaldıysa bir dakika.
     */
    private fun alistir(t: Long, iplik: Int, dur: () -> Boolean) {
        val seyrek = if (iplik > 0) SERBEST_SEYREK else ALISTIRMA_SEYREK; if (t < alistirmaAni && alistirmaAni - t <= seyrek) return
        val onm = on ?: return; val n = no; val et = etiketler!!.toList(); val bolumler = kisisel?.bolumler.orEmpty(); val foto = akis.foto
        val bazlar = ortamlar.liste.associate { it.id to it.baz } + esler.mapNotNull { (a, b) -> ortamlar.bul(b)?.let { a to it.baz } }
        alistirmaAni = t + seyrek; egitiyor = true
        agci.execute {
            var ilerledi = false; val bas = SystemClock.elapsedRealtime()
            val surer = try {
                if (alistirmaNo != n) { alistirma = agDepo.gecis(); alistirmaNo = n }
                val d = alistirma ?: GecisAlistirma.yeni(onm).also { alistirma = it }
                val once = d.adim
                if (!d.hedefle(agDepo.arsivBoyu() / 78)) false
                else if (!dilim(d, onm, Arsiv.gunu(t), et, bolumler, bazlar, foto) { sicak() || n != no || istek != 0 || dur() }) { alistirmaNo = -1; false }
                else { val s = alistirma!!; if (s !== d || s.adim > once) { ilerledi = true; val m = s.yaz(); synchronized(kilit) { if (n == no) yazan.execute { agDepo.gecisYaz(m) } }; !s.bitti } else sicak() || istek != 0 || dur() }
            } catch (e: Throwable) { Log.e("Cinar", "geçiş alıştırması", e); alistirmaNo = -1; false }
            synchronized(kilit) { egitiyor = false; if (n != no) return@synchronized; alistirmaYarim = surer; if (surer) alistirmaAni = t + if (iplik > 0) SystemClock.elapsedRealtime() - bas + (if (iplik > 1) 3_000L else 60_000L) else ALISTIRMA_ARASI; if (ilerledi) biten++ }
        }
    }

    /**
     * Bir dilim: arşivden rastgele birkaç gün, yarısı son aydan. Yanıtlanmış bir günü, onunla sınanan bölümün ağı okumaz; bölümü daha
     * belli olmayan yanıtlı günü hiçbiri okumaz.
     */
    private fun dilim(d: GecisAlistirma.Durum, onm: SeyirModeli, bugun: Long, et: List<SeyirEtiketi>, bolumler: Map<Long, Int>, bazlar: Map<Int, Baz?>, foto: FotoIzi?, durdu: () -> Boolean): Boolean {
        val yasak = HashMap<Long, HashSet<Int>>(); val g = gruplar(et)
        for (e in et) { val b = bolumler[g.getValue(e.z)]; for (z in longArrayOf(e.z, e.z - 600_000)) yasak.getOrPut(Arsiv.gunu(z)) { HashSet() }.also { if (b == null) it.addAll(d.aglar.indices) else it.add(b) } }
        // Bölümler baştan dağıtıldıysa ağ sınanacağı günü okumuş olabilir: o ağ baştan başlar.
        for (e in et) { val b = bolumler[g.getValue(e.z)] ?: continue; if (Arsiv.gunu(e.z) in d.aglar[b].gordu) return GecisAlistirma.yeni(onm).let { alistirma = it; true } }
        val r = Random(d.adim + 1); val hepsi = agDepo.arsivGunleri().filter { it < bugun && (yasak[it]?.size ?: 0) < d.aglar.size }; val gunler = hepsi.filter { it % DENETIM != 0L }
        // Her altı günden biri öğrenilmez, alıştırmanın ne zaman duracağını söyler.
        val secilen = (hepsi.filter { it % DENETIM == 0L }.shuffled(r).take(2) + gunler.takeLast(30).shuffled(r).take(DILIM_GUN / 2) + gunler.shuffled(r)).distinct().take(DILIM_GUN + 2); var hece = 0
        val parcalar = List(d.aglar.size) { ArrayList<List<FloatArray>>() }; val okunan = List(d.aglar.size) { HashSet<Long>() }; val denetim = List(d.aglar.size) { ArrayList<List<FloatArray>>() }
        for (q in secilen) { if (hece > DILIM_HECE || durdu()) break; val h = agDepo.arsiv(q * Arsiv.GUN, (q + 1) * Arsiv.GUN - 1); hece += h.size
            val p = GecisAlistirma.parcala(h) { l -> val baz = bazlar[l.last().ortam] ?: Baz.kur(l.map { it.h }); l.map { Hece.olcekle(it.h, baz, foto) } }; if (p.isEmpty()) continue
            for (b in d.aglar.indices) if (yasak[q]?.contains(b) != true) { (if (q % DENETIM == 0L) denetim else parcalar)[b].addAll(p); okunan[b].add(q) } }
        if (durdu()) return true
        return GecisAlistirma.calis(d, parcalar, okunan, denetim, DILIM_SURE, r, durdu)
    }

    private fun egit(t: Long, tur: Int, kayitlar: List<Triple<Int, Int, Long>>, serbestIplik: Int, dur: () -> Boolean) {
        val et = etiketler!!.filter { !it.kisiFarkli }; val n = no; val iz = iz()
        val bazlar = ortamlar.liste.associate { it.id to it.baz } + esler.mapNotNull { (a, b) -> ortamlar.bul(b)?.let { a to it.baz } }
        val foto = akis.foto; val once = kisisel; val onm = on; val tahmin = if (tur == KISA) null else tahminci(et, bazlar, foto, kayitlar) { sicak() || n != no || dur() }
        // Tablet ağır eğitimde ısındıysa sonraki deneme daha az çekirdekle, ısıtmadan yapılır.
        val iplik = if (serbestIplik > 0) { if (isindi) minOf(2, serbestIplik) else serbestIplik } else when (tur) { AGIR -> if (isindi) 2 else Runtime.getRuntime().availableProcessors(); TAM -> 2; else -> 1 }
        // Deneme önceden sayılır: eğitim uygulamayı her seferinde kapatıyorsa sonsuza dek yinelenmesin.
        if (tur == AGIR) denemeYaz(maxOf(deneme, 0) + 1)
        val sonOnce = sonEgitim; egitiyor = true; sonEgitim = t
        yaz(t, true)
        agci.execute {
            val c = try {
                // Arşive yazılmayı bekleyen heceler önce diske.
                yazan.submit(Runnable { }).get()
                val d = diziler(et, bazlar, foto, kayitlar)
                val gk = agDepo.gecis()?.aglar
                val o = if (tur == KISA) once?.oruntu ?: onm?.oruntu else oruntuKur(bazlar, foto, tur == AGIR) ?: once?.oruntu ?: onm?.oruntu
                SeyirEgitimi.egit(d, o, once, onm, SeyirEgitimi.Ayar(tur == AGIR, tur == KISA && once != null, iplik, (t / 1000 % 997).toInt() + 1), kodlar = gk, tahmin = tahmin) { sicak() || n != no || dur() }
            } catch (e: Throwable) { Log.e("Cinar", "seyir eğitimi", e); null }
            synchronized(kilit) {
                egitiyor = false
                if (n != no) { if (deneme >= 0) istek = AGIR; return@synchronized }
                // İstekle duran eğitim denenmiş sayılmaz: vakti ve sırası geri verilir.
                if (c?.neden == SeyirEgitimi.Neden.DURDU && dur() && !sicak()) { if (tur != KISA) kesilen++; sonEgitim = sonOnce; if (tur > istek) istek = tur; if (tur == AGIR) denemeYaz(maxOf(0, deneme - 1)); return@synchronized }
                if (c == null || c.neden == SeyirEgitimi.Neden.DURDU) {
                    sonEgitim = t
                    if (tur == AGIR) {
                        // Isınma deneme sayılmaz. Hata yinelenirse bırakılır: kayıt sonraki tam eğitime yine girer.
                        if (c != null) { isindi = true; denemeYaz(maxOf(0, deneme - 1)) }
                        if (deneme < EN_COK_DENEME) { istek = AGIR; bekle = t + BEKLEME } else denemeYaz(-1)
                    } else if (c != null && serbestIplik > 0) { isindi = true; if (tur > istek) istek = tur; bekle = t + BEKLEME }
                    return@synchronized
                }
                biten++; ayar.sakla(IZ, iz)
                if (tur == AGIR || serbestIplik > 0) isindi = false
                if (tur == AGIR && istek != AGIR) denemeYaz(-1)
                if (tur != KISA) { sonTam = t; ayar.sakla(SON_TAM, t.toString()); yeniEtiket = 0; ayar.sakla(YENI, "0") }
                c.model?.let { m -> kisisel = m; akis.model = m; yazan.execute { agDepo.seyirYaz(m) } }
                val s = c.aday
                val g = (ayar.oku(GUNLUK)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()) +
                    listOf(t, tur, c.neden.ordinal, s?.gunOdak?.dogru ?: 0, s?.gunOdak?.n ?: 0, s?.gunDagilma?.dogru ?: 0, s?.gunDagilma?.n ?: 0).joinToString(" ")
                ayar.sakla(GUNLUK, g.takeLast(8).joinToString("\n"))
            }
        }
    }

    /** Yanıtların dizileri arşivden, ileri eğitimin dizileri kayıtlı akışlardan. Kendi iş parçacığında çağrılır. */
    private fun diziler(et: List<SeyirEtiketi>, bazlar: Map<Int, Baz?>, foto: FotoIzi?, kayitlar: List<Triple<Int, Int, Long>>): List<Dizi> {
        val l = ArrayList<Dizi>(); val ileriGun = kayitlar.map { Arsiv.gunu(it.third) }.toSet()
        val gunler = gruplar(et); val sirali = et.map { it.z }.sorted()
        // Uzun bağlam son yanıtlarda kurulur: bellek ölçülü kalsın.
        val uzunBas = sirali.getOrElse(sirali.size - UZUN_SINIR) { 0L }
        for ((g, q) in et.groupBy { gunler.getValue(it.z) }) {
            // Önceki grubun son yanıtından geriye gidilmez: iki grubun dizileri ortak hece taşımasın.
            val taban = sirali.lastOrNull { it < q.minOf { e -> e.z } } ?: 0L
            val h = agDepo.arsiv(q.minOf { it.z } - UZUN_MS, q.maxOf { it.z }); if (h.isEmpty()) continue
            // Komşu yanıtların dizileri aynı ölçeklenmiş heceleri paylaşır.
            var bellekBaz: Baz? = null; val olcekli = HashMap<Int, FloatArray>()
            val z = LongArray(h.size) { h[it].z }; val oturumBaz = HashMap<Long, Baz?>()
            for (e in q) {
                val r = SeyirEgitimi.pencereler(z, h.size, e.z) ?: continue
                val son = h[r.last]; val p = h.subList(r.first, r.last + 1).filter { it.oturum == son.oturum }
                if (p.size < Seyir.EN_AZ_T || e.z - son.z > 60_000) continue
                val baz = bazlar[son.ortam] ?: oturumBaz.getOrPut(son.oturum) { Baz.kur(h.filter { it.oturum == son.oturum }.map { it.h }) }
                if (bellekBaz !== baz) { olcekli.clear(); bellekBaz = baz }
                fun x(i: Int) = olcekli.getOrPut(i) { Hece.olcekle(h[i].h, baz, foto) }
                /** bit'te biten kesintisiz son 10 dakika. Kopukluğu, işi, açıyı ve önceki grubu aşmaz. */
                fun uzun(bit: Int): List<FloatArray>? { if (e.z < uzunBas) return null; var b = bit; while (b > 0 && bit - b + 1 < Seyir.UZUN_T && h[b - 1].z > taban && GecisAlistirma.ardisik(h[b - 1], h[b])) b--; return (b..bit).map(::x) }
                // Söylenen sürenin içindeki öteki anlar: aynı grup, aynı söz. Sayılmaz, sınanmaz, birlikte bir yanıtı geçmez. Bir önceki yanıta dek uzanır.
                val yanitOnce = sirali.getOrElse(sirali.binarySearch(e.z).let { if (it < 0) -it - 2 else it - 1 }) { 0L }
                val say = minOf(EN_COK_EK, (GecisModeli.kesin((e.sure / 1000).toInt()) / 60)); val adim = if (say > 0) GecisModeli.kesin((e.sure / 1000).toInt()) * 1000L / say else 0L
                if (e.etiket != Etiket.KISMEN) for (k in 1..say) { val an = e.z - k * adim; if (an - 60_000 <= yanitOnce) break; var i = r.last; while (i > 0 && h[i].z > an) i--
                    val u = uzun(i) ?: break; if (u.size < Seyir.EN_AZ_T || an - h[i].z > 60_000 || h[i].oturum != son.oturum) break
                    l.add(Dizi(an, g, Etiket.hedef(e.etiket), 0.8f / say.coerceAtLeast(2), e.kaynak, u.takeLast(Seyir.EN_COK_T), uzun = u, asil = false)) }
                l.add(Dizi(e.z, g, Etiket.hedef(e.etiket), if (e.etiket == Etiket.KISMEN) 0.5f else 1f, e.kaynak, (r.first..r.last).filter { h[it].oturum == son.oturum }.map(::x),
                    // Bu hecede kullanımdaki modelin yargısı: yanıt daha verilmemişti.
                    if (son.seyir < 0) Float.NaN else (son.seyir / 100f).coerceIn(0.01f, 0.99f).let { v -> ln(v / (1 - v)) }, Arsiv.gunu(e.z) in ileriGun, uzun = uzun(r.last), sure = e.sure))
            }
        }
        for ((i, y, _) in kayitlar) { val no = (i * 1_000_000L + y) * 2; akislar.egitim(i, y)?.let { l += SeyirEgitimi.ileriDizileri(it, foto, kayit = no) }; akislar.serbest(i, y)?.let { l += SeyirEgitimi.ileriDizileri(it, foto, true, no + 1) { an -> agDepo.arsiv(an - UZUN_MS, an).lastOrNull { h -> h.isi == i && h.yer == y }?.let { h -> bazlar[h.ortam] } } } }
        return l
    }

    /**
     * Etiketçilerin emin olduğu anların dizileri. null: denetimleri yetmedi ya da arşivleri boş, eğitim onlarsızdır. Bütün üyeler aynı etiketçilerden
     * öğrenirse aynı yerde yanılır: bu yüzden yalnız en emin anlar, az ağırlıkla girer.
     *
     * Sızıntı: etiketler üyenin gördüğü yanıtlarla baştan hesaplanır. Saklanan yanıtların ve eğitim oturumlarının günlerinden an, fotoğraf ve hece
     * alınmaz. Gösteriler ve ağların oyu hiç kullanılmaz: eğitim oturumu burada da sınanır, Seyir kendi tahminini öğrenmesin.
     */
    private fun tahminci(et: List<SeyirEtiketi>, bazlar: Map<Int, Baz?>, foto: FotoIzi?, kayitlar: List<Triple<Int, Int, Long>>, durdu: () -> Boolean): ((List<Dizi>, List<Dizi>) -> List<Dizi>)? {
        val (arsiv, m) = etiketci(); if (arsiv.oturumlar.isEmpty() || !m.denetim.yeter(m.oncelik)) return null
        val yanitlar = et.map { it.z to it.sure }.sortedBy { it.first }; val ileriGun = kayitlar.flatMap { gunleri(it.third, ILERI_BOY) }
        return { gorulen, saklanan -> try { tahminler(arsiv, m, gorulen, saklanan, yanitlar, ileriGun, bazlar, foto, durdu) } catch (e: Exception) { Log.e("Cinar", "seyir, etiketçiler", e); emptyList() } }
    }
    /** An ve ondan pay kadar öncesinin günleri: gece yarısını aşan dizi önceki günün hecelerini de taşır. */
    private fun gunleri(z: Long, pay: Long) = listOf(Arsiv.gunu(z), Arsiv.gunu(z - pay))
    private fun soylenen(sure: Long) = GecisModeli.kesin((sure / 1000).toInt()) * 1000L

    /** yanitlar: kullanıcının bütün yanıtları ve söylediği süreler, zamana göre. */
    private fun tahminler(arsiv: OyArsivi, m: EtiketModeli, gorulen: List<Dizi>, saklanan: List<Dizi>, yanitlar: List<Pair<Long, Long>>, ileriGun: List<Long>, bazlar: Map<Int, Baz?>, foto: FotoIzi?, durdu: () -> Boolean): List<Dizi> {
        val gizli = saklanan.flatMap { d -> if (d.kaynak != Dizi.ILERI) gunleri(d.z, 600_000L) else d.hangi?.an?.takeIf { it > 0 }?.let { gunleri(it, ILERI_BOY) } ?: ileriGun }.toHashSet()
        val yan = gorulen.filter { it.asil && it.y != 0.5f && (it.kaynak == Dizi.YANIT || it.kaynak == Dizi.SECILI) }.map { d ->
            OyArsivi.Yanit(d.z, d.y > 0.5f, if (d.sure <= 0) d.z else maxOf(d.z - soylenen(d.sure), (yanitlar.lastOrNull { it.first < d.z }?.first ?: 0L) + 1)) }
        val sinir = minOf(EN_COK_TAHMIN, yan.size) / 2; if (sinir == 0 || durdu()) return emptyList()
        val gunler = agDepo.arsivGunleri().toHashSet(); val boy = Akis.PENCERE * Akis.ADIM
        val emin = arsiv.yumusak(yan, m.denetim, m.oncelik, m.hafiza, gosteri = false, gorulmez = { it in gizli })
            .filter { q -> kotlin.math.abs(q.p - 0.5f) >= EMIN_P && q.agirlik >= EMIN_AGIRLIK && gunleri(q.z + boy, PENCERE_MS).none { it in gizli } && Arsiv.gunu(q.z + boy) in gunler }
            .sortedByDescending { it.agirlik * kotlin.math.abs(it.p - 0.5f) }
        // Kullanıcının sözünün geçtiği yerde tahmin konuşmaz. Ardışık anların dizileri hemen hemen aynıdır, aralıklı alınır.
        val secilen = ArrayList<OyArsivi.Etiketi>(); val son = java.util.TreeSet<Long>(); val sayi = IntArray(2)
        for (q in emin) { val c = if (q.p > 0.5f) 1 else 0; val z = q.z + boy; if (sayi[c] >= sinir) { if (sayi[1 - c] >= sinir) break; continue }
            if (son.ceiling(z - TAHMIN_ARASI + 1).let { it != null && it < z + TAHMIN_ARASI } || yanitlar.any { (y, s) -> z > y - soylenen(s) - TAHMIN_ARASI && z < y + TAHMIN_ARASI }) continue
            son.add(z); sayi[c]++; secilen.add(q) }
        val l = ArrayList<Dizi>()
        for ((g, q) in secilen.groupBy { Arsiv.gunu(it.z + boy) }) { if (durdu()) return emptyList()
            val h = agDepo.arsiv(maxOf(q.minOf { it.z } + boy - UZUN_MS, if (g - 1 in gizli) g * Arsiv.GUN else 0L), q.maxOf { it.z } + boy); if (h.isEmpty()) continue
            val z = LongArray(h.size) { h[it].z }; val oturumBaz = HashMap<Long, Baz?>()
            for (e in q) { val an = e.z + boy; val r = SeyirEgitimi.pencereler(z, h.size, an) ?: continue; val sonu = h[r.last]; val p = h.subList(r.first, r.last + 1).filter { it.oturum == sonu.oturum }
                if (p.size < Seyir.EN_AZ_T || an - sonu.z > 10_000) continue
                val baz = bazlar[sonu.ortam] ?: oturumBaz.getOrPut(sonu.oturum) { Baz.kur(h.filter { it.oturum == sonu.oturum }.map { it.h }) }
                l.add(Dizi(an, g, e.p, e.agirlik.coerceAtMost(1f) * TAHMIN_AGIRLIK, Dizi.SECILI, p.map { Hece.olcekle(it.h, baz, foto) }, asil = false)) }
        }
        return l
    }

    /** Örüntü sözlüğü: son günlerin bütün hecelerinden, etiketsiz. */
    private fun oruntuKur(bazlar: Map<Int, Baz?>, foto: FotoIzi?, agir: Boolean): Oruntu? {
        val g = agDepo.arsivGunleri().takeLast(if (agir) 14 else 7); if (g.isEmpty()) return null
        val h = agDepo.arsiv(g.first() * Arsiv.GUN, (g.last() + 1) * Arsiv.GUN - 1)
        val ob = h.groupBy { it.oturum }.mapValues { (_, q) -> Baz.kur(q.map { it.h }) }
        return Oruntu.kur(h.map { Hece.olcekle(it.h, bazlar[it.ortam] ?: ob[it.oturum], foto) }, 7, if (agir) 6 else 3, if (agir) 40 else 25)
    }

    /** Derin öğrenme sıfırlandı ya da kayıtlar silindi. Dosyaları Merkez siler. */
    fun sil() {
        no++; kisisel = null; akis.model = on; etiketler = mutableListOf(); ortamlar.liste.clear(); izleyici.sifirla(); tampon.clear(); esler.clear()
        profil = null; istek = 0; deneme = -1; bekle = 0; yeniEtiket = 0; egitiyor = false; alistirmaAni = 0L; alistirmaYarim = false; eksikIz = null
        for (k in listOf(KIMLIK, ESLER, SON_TAM, YENI, GUNLUK, ISTEK, IZ)) ayar.sakla(k, null)
    }

    // ---- Raporlar ----

    private fun es(id: Int) = esler[id] ?: id
    fun ortamAdi(id: Int): String = ortamlar.bul(es(id))?.ad ?: if (id == 0) "Bilinmiyor" else "Ortam " + id

    /** Bu ortamı en çok kullanılan öteki ortamdan ayıran ölçüler. */
    fun ortamFarki(id: Int): String {
        val o = ortamlar.bul(es(id)) ?: return ""; val b = ortamlar.liste.filter { it !== o }.maxByOrNull { it.sure } ?: return ""
        val f = OrtamImzasi.farklar(o.imza, b.imza); if (f.isEmpty()) return ""
        return o.ad + ": " + b.ad + " ile " + f.joinToString(" ve ") { OrtamImzasi.ADLAR[it] } + " farklı"
    }

    private fun sayi(d: Double): Any = if (d.isNaN() || d.isInfinite()) JSONObject.NULL else Math.round(d * 100) / 100.0

    fun json(t: Long, isAdi: (Int) -> String): String {
        val l = depo.oturumlar(t - 90 * GUN)
        fun grup(g: Rapor.Grup) = JSONObject().put("ad", g.ad).put("oturum", g.oturum).put("masada", g.masadaMs).put("odak", g.odakMs).put("puan", sayi(g.puan))
            .put("alt", sayi(g.puanAlt)).put("ust", sayi(g.puanUst)).put("dagilma", sayi(g.dagilmaSaatte)).put("toparlanma", g.toparlanmaMs).put("seyir", g.seyir)
            .put("cliff", sayi(g.cliff)).put("etki", Istatistik.etki(g.cliff)).put("ilk", g.ilkDagilmaDk)
        fun gruplar(q: List<Rapor.Grup>) = JSONArray().also { a -> q.forEach { a.put(grup(it)) } }
        val eg = Rapor.egilim(l)
        val m = akis.model; val s = m?.sonuc; val e = etiketler.orEmpty()
        return JSONObject()
            .put("oturumlar", JSONArray().also { a -> l.sortedByDescending { it.b }.take(30).forEach { o -> a.put(JSONObject().put("b", o.b).put("s", o.s).put("is", isAdi(o.isi)).put("ortam", ortamAdi(o.ortam))
                .put("masada", o.masadaMs).put("odak", o.odakMs).put("puan", o.puan).put("p10", o.p10).put("p90", o.p90).put("dagilma", o.dagilma).put("toparlanma", o.toparlanmaMs)
                .put("ilk", o.ilkDagilmaDk).put("enUzun", o.enUzunOdakMs).put("derin", o.derinMs).put("seyir", o.seyir).put("ekran", o.ekranMs).put("kisi", o.kisiFarkli).put("degisim", o.ortamDegisim)
                .put("bolum", o.bolumler.size).put("kaliplar", JSONArray(o.kaliplar.map { k -> m?.oruntu?.takeIf { k < it.k }?.ad(k) ?: "" }))) } })
            .put("gunler", gruplar(Rapor.grupla(l) { val g = Rapor.gunAnahtari(it.b); g.toString() to Rapor.tarih(g) }.sortedByDescending { it.anahtar.toLong() }.take(14)))
            .put("ortamlar", gruplar(Rapor.grupla(l) { es(it.ortam).toString() to ortamAdi(it.ortam) }))
            .put("ortamFarki", JSONArray(ortamlar.liste.map { ortamFarki(it.id) }.filter { it.isNotEmpty() }))
            .put("egilim", JSONObject().put("gun", eg.gun).put("egim", sayi(eg.egim)).put("p", sayi(eg.p)).put("yon", eg.yon).put("ilk", sayi(eg.ilk)).put("son", sayi(eg.son)))
            .put("oruntuler", JSONArray().also { a -> Rapor.oruntuler(m).forEach { a.put(JSONObject().put("ad", it.ad).put("oran", it.oran).put("n", it.n.roundToInt())) } })
            .put("seyir", JSONObject().put("kisisel", s?.onEgitim == false).put("var", m != null).put("egitiyor", egitiyor)
                .put("odak", JSONArray().put(s?.gunOdak?.dogru ?: 0).put(s?.gunOdak?.n ?: 0)).put("dagilma", JSONArray().put(s?.gunDagilma?.dogru ?: 0).put(s?.gunDagilma?.n ?: 0))
                .put("gun", s?.gun ?: 0).put("donuk", s?.donuk ?: false).put("pay", if (motor.seyirPayi() > 0f) (motor.kararPayi(Kurul.SEYIR) * 100).roundToInt() else -1)
                .put("yanit", JSONArray().put(e.count { it.etiket == Etiket.ODAK }).put(e.count { it.etiket == Etiket.DAGILMA }).put(e.count { it.etiket == Etiket.KISMEN }))
                .put("uzun", JSONArray().also { a -> m?.gecis?.let { g -> g.olcum.let { o -> a.put(o.n).put((o.eski * 100).roundToInt()).put((o.ek * 100).roundToInt()).put((o.suz * 100).roundToInt()) }; a.put(g.ekAcik).put(g.suzAcik) } })
                .put("arsivGun", agDepo.arsivGunleri().size).put("arsivKb", agDepo.arsivBoyu() / 1024)
                .put("gunluk", JSONArray().also { a -> ayar.oku(GUNLUK)?.split('\n')?.filter { it.isNotBlank() }?.reversed()?.forEach { a.put(JSONArray(it.split(' ').map { x -> x.toLong() })) } }))
            .put("suren", if (!kaydedici.suruyor) JSONObject.NULL else JSONObject().put("b", kaydedici.oturum).put("ortam", izleyici.ortam?.ad ?: JSONObject.NULL).put("degisim", izleyici.degisim))
            .toString()
    }

    fun html(t: Long, isAdi: (Int) -> String, ek: String = ""): String = Rapor.html("Çınar odak raporu", depo.oturumlar(t - 365 * GUN), isAdi, ::ortamAdi, akis.model, ::ortamFarki, ek) { Metin.neden(Neden.entries[it]) }
    fun oturumCsv(t: Long, isAdi: (Int) -> String): String = Rapor.csvOturumlar(depo.oturumlar(t - 365 * GUN), isAdi, ::ortamAdi)
    fun dakikaCsv(t: Long, isAdi: (Int) -> String): String = Rapor.csvDakikalar(depo.oturumDakikalari(t - 90 * GUN), isAdi, ::ortamAdi)

    private companion object {
        const val KISA = 1; const val TAM = 2; const val AGIR = 3
        const val GUN = 86_400_000L
        const val KIMLIK = "seyirKimlik"; const val ESLER = "seyirEsler"; const val SON_TAM = "seyirSonTam"; const val YENI = "seyirYeni"; const val GUNLUK = "seyirGunluk"; const val ISTEK = "seyirIstek"; const val IZ = "seyirIz"
        const val EN_COK_DENEME = 5
        /** Bir üyeye giren en çok tahmini dizi; yanıtlarının sayısını da geçmez. */ const val EN_COK_TAHMIN = 150; /** Tek tahmin bir yanıtın en çok bu kadarıdır. */ const val TAHMIN_AGIRLIK = 0.3f
        const val EMIN_P = 0.2f; const val EMIN_AGIRLIK = 0.3f; const val TAHMIN_ARASI = 60_000L; /** Dizinin hecelerinin uzandığı süre. */ const val PENCERE_MS = 185_000L; const val ILERI_BOY = 2 * 3_600_000L
        const val UZUN_MS = 610_000L; /** Uzun bağlamı kurulan en çok yanıt. */ const val UZUN_SINIR = 1_200; const val EN_COK_EK = 4
        /** Serbest eğitimde tam eğitime yeten yeni yanıt. */ const val TAM_YANIT = 3; /** Isınan eğitimin yeniden deneneceği süre. */ const val BEKLEME = 600_000L; /** Serbest eğitimde hedefine varmış alıştırmaya yeniden bakılan süre. */ const val SERBEST_SEYREK = 3_600_000L
        const val ALISTIRMA_ARASI = 300_000L; const val ALISTIRMA_SEYREK = 6 * 3_600_000L; const val DILIM_SURE = 60_000L; const val DILIM_GUN = 8; const val DENETIM = 6L; const val DILIM_HECE = 24_000
    }
}

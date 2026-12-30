package com.tarikbulbul.cinar

import android.content.Context
import android.util.Base64
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.Analiz
import com.tarikbulbul.cinar.cekirdek.Arsiv
import com.tarikbulbul.cinar.cekirdek.Baz
import com.tarikbulbul.cinar.cekirdek.DakikaOzeti
import com.tarikbulbul.cinar.cekirdek.DikkatMotoru
import com.tarikbulbul.cinar.cekirdek.Dilim
import com.tarikbulbul.cinar.cekirdek.Dizi
import com.tarikbulbul.cinar.cekirdek.Etiket
import com.tarikbulbul.cinar.cekirdek.FotoIzi
import com.tarikbulbul.cinar.cekirdek.FotoKumesi
import com.tarikbulbul.cinar.cekirdek.Hece
import com.tarikbulbul.cinar.cekirdek.HeceKaydi
import com.tarikbulbul.cinar.cekirdek.Istatistik
import com.tarikbulbul.cinar.cekirdek.Kimlik
import com.tarikbulbul.cinar.cekirdek.Kurul
import com.tarikbulbul.cinar.cekirdek.Neden
import com.tarikbulbul.cinar.cekirdek.OrtamImzasi
import com.tarikbulbul.cinar.cekirdek.OrtamIzleyici
import com.tarikbulbul.cinar.cekirdek.Ortamlar
import com.tarikbulbul.cinar.cekirdek.Oruntu
import com.tarikbulbul.cinar.cekirdek.OturumKaydedici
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
import org.json.JSONArray
import org.json.JSONObject

/**
 * Seyir katmanının uygulama tarafı: dizi modeli, ortamlar, kişi imzası, hece arşivi, oturum kaydı, eğitim zamanı ve raporlar.
 * Bütün çağrılar Merkez'in kilidi altındadır. Dosya işleri yazan, eğitim agci iş parçacığında yapılır. Veri tabletten çıkmaz.
 */
internal class Seyirci(
    private val c: Context, private val ayar: Ayarlar, private val depo: Depo, private val agDepo: AgDeposu, private val akislar: AkisDeposu,
    private val motor: DikkatMotoru, private val yazan: ExecutorService, private val agci: ExecutorService, private val kilit: Any, private val sicak: () -> Boolean,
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
    /** İleri eğitimin isteği kaç kez denendi. -1: istek yok. Ayarlarda da durur: ısınma ya da uygulamanın kapanması isteği silmez. */
    private var deneme = ayar.oku(ISTEK)?.toIntOrNull()?.takeIf { it < EN_COK_DENEME } ?: -1
    private var istek = if (deneme >= 0) AGIR else 0; private var istekAni = 0L; @Volatile private var no = 0
    /** Yarıda kalan ileri eğitim isteğinin yeniden deneneceği an. */
    private var bekle = 0L; private var isindi = false
    private var sonEgitim = 0L; private var sonTam = ayar.oku(SON_TAM)?.toLongOrNull() ?: 0L
    private var yeniEtiket = ayar.oku(YENI)?.toIntOrNull() ?: 0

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
        if (motor.ayar.egitim) tampon.add(HeceKaydi(z, kaydedici.oturum, ortamNo, isi, yer, (motor.dalgin * 100).roundToInt(), k?.let { (it.p * 100).roundToInt() } ?: -1, h))
    }

    val model: SeyirModeli? get() = akis.model
    val ortamNo: Int get() = izleyici.ortam?.id ?: 0

    /** Fotoğraf etiketleri değişince: hecelerin fotoğraflara benzerliği. */
    fun fotoKoy(f: FotoKumesi) {
        if (f === fotoKumesi && f.surum == fotoSurum) return
        fotoKumesi = f; fotoSurum = f.surum
        akis.foto = if (f.bos) null else FotoIzi(f.temsil(true), f.temsil(false)).takeIf { !it.bos }
    }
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

    /** Kullanıcının yanıtı. z: sorunun ya da uyarının anı; dizi ondan önceki 3 dakikadır. secili: an model ya da kümeleme tarafından seçildi. */
    fun yanit(z: Long, etiket: Int, secili: Boolean) {
        val l = etiketler ?: return
        if (!motor.ayar.egitim) return
        l.add(SeyirEtiketi(z, etiket, if (secili) Dizi.SECILI else Dizi.YANIT, kaydedici.oturum, isi, yer, ortamNo, kisiFarkli()))
        while (l.size > 5000) l.removeAt(0)
        val k = ArrayList(l); yazan.execute { agDepo.etiketYaz(k) }
        yeniEtiket++; ayar.sakla(YENI, yeniEtiket.toString())
        iste(if (kisisel != null) KISA else TAM, z)
    }

    /** İleri eğitim bitti: kullanıcı bekliyor, bütün çekirdeklerle eğitilir. */
    fun agirIste(t: Long) { denemeYaz(0); bekle = 0; iste(AGIR, t) }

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
     * kayitlar: ileri eğitim kayıtlarının işi, açısı ve yapıldığı an.
     */
    fun bak(t: Long, uygun: Boolean, kayitlar: () -> List<Triple<Int, Int, Long>>) {
        if (egitiyor || !uygun || sicak() || etiketler == null) return
        if (istek == 0 && yeniEtiket > 0 && Analiz.gunBasi(t) != Analiz.gunBasi(sonTam) && t - sonEgitim > 3_600_000L) istek = TAM
        if (istek == 0 || istek == KISA && (t - istekAni < 120_000 || t - sonEgitim < 20 * 60_000L)) return
        if (istek == AGIR && t < bekle) return
        val k = kayitlar(); val e = etiketler!!.filter { !it.kisiFarkli && it.etiket != Etiket.KISMEN }
        // Eşik aşılmadıysa ve ileri eğitim kaydı yoksa kişisel model kurulmaz: diziler okunmadan bırakılır.
        if (k.isEmpty() && (e.count { it.etiket == Etiket.DAGILMA } < SeyirEgitimi.EN_AZ_DAGILMA || e.count { it.etiket == Etiket.ODAK } < SeyirEgitimi.EN_AZ_ODAK)) { istek = 0; denemeYaz(-1); return }
        // Üyelerinin hangi günü görmediği bilinmeyen eski modelin üstüne ince ayar yapılmaz.
        val tur = if (istek == KISA && kisisel?.bolumler.isNullOrEmpty()) TAM else istek; istek = 0
        egit(t, tur, k)
    }

    private fun egit(t: Long, tur: Int, kayitlar: List<Triple<Int, Int, Long>>) {
        val et = etiketler!!.filter { !it.kisiFarkli }; val n = no
        val bazlar = ortamlar.liste.associate { it.id to it.baz } + esler.mapNotNull { (a, b) -> ortamlar.bul(b)?.let { a to it.baz } }
        val foto = akis.foto; val once = kisisel; val onm = on
        // Tablet ağır eğitimde ısındıysa sonraki deneme daha az çekirdekle, ısıtmadan yapılır.
        val iplik = when (tur) { AGIR -> if (isindi) 2 else Runtime.getRuntime().availableProcessors(); TAM -> 2; else -> 1 }
        // Deneme önceden sayılır: eğitim uygulamayı her seferinde kapatıyorsa sonsuza dek yinelenmesin.
        if (tur == AGIR) denemeYaz(maxOf(deneme, 0) + 1)
        egitiyor = true; sonEgitim = t
        yaz(t, true)
        agci.execute {
            val c = try {
                // Arşive yazılmayı bekleyen heceler önce diske.
                yazan.submit(Runnable { }).get()
                val d = diziler(et, bazlar, foto, kayitlar)
                val o = if (tur == KISA) once?.oruntu ?: onm?.oruntu else oruntuKur(bazlar, foto, tur == AGIR) ?: once?.oruntu ?: onm?.oruntu
                SeyirEgitimi.egit(d, o, once, onm, SeyirEgitimi.Ayar(tur == AGIR, tur == KISA && once != null, iplik, (t / 1000 % 997).toInt() + 1)) { sicak() || n != no }
            } catch (e: Throwable) { Log.e("Cinar", "seyir eğitimi", e); null }
            synchronized(kilit) {
                egitiyor = false
                if (n != no) { if (deneme >= 0) istek = AGIR; return@synchronized }
                if (c == null || c.neden == SeyirEgitimi.Neden.DURDU) {
                    sonEgitim = t
                    if (tur == AGIR) {
                        // Isınma deneme sayılmaz. Hata yinelenirse bırakılır: kayıt sonraki tam eğitime yine girer.
                        if (c != null) { isindi = true; denemeYaz(maxOf(0, deneme - 1)) }
                        if (deneme < EN_COK_DENEME) { istek = AGIR; bekle = t + 600_000 } else denemeYaz(-1)
                    }
                    return@synchronized
                }
                if (tur == AGIR) { isindi = false; if (istek != AGIR) denemeYaz(-1) }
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
        // Gece yarısının iki yanındaki yanıtların pencereleri ortak hece taşır: ikincisi önceki günle birlikte saklanır.
        val gunler = HashMap<Long, Long>(); var onceki: SeyirEtiketi? = null
        for (e in et.sortedBy { it.z }) { gunler[e.z] = onceki?.takeIf { e.z - it.z < 200_000 }?.let { gunler.getValue(it.z) } ?: Arsiv.gunu(e.z); onceki = e }
        for ((g, q) in et.groupBy { gunler.getValue(it.z) }) {
            val h = agDepo.arsiv(q.minOf { it.z } - 200_000, q.maxOf { it.z }); if (h.isEmpty()) continue
            val z = LongArray(h.size) { h[it].z }; val oturumBaz = HashMap<Long, Baz?>()
            for (e in q) {
                val r = SeyirEgitimi.pencereler(z, h.size, e.z) ?: continue
                val son = h[r.last]; val p = h.subList(r.first, r.last + 1).filter { it.oturum == son.oturum }
                if (p.size < Seyir.EN_AZ_T || e.z - son.z > 60_000) continue
                val baz = bazlar[son.ortam] ?: oturumBaz.getOrPut(son.oturum) { Baz.kur(h.filter { it.oturum == son.oturum }.map { it.h }) }
                l.add(Dizi(e.z, g, Etiket.hedef(e.etiket), if (e.etiket == Etiket.KISMEN) 0.5f else 1f, e.kaynak, p.map { Hece.olcekle(it.h, baz, foto) },
                    // Bu hecede kullanımdaki modelin yargısı: yanıt daha verilmemişti.
                    if (son.seyir < 0) Float.NaN else (son.seyir / 100f).coerceIn(0.01f, 0.99f).let { v -> ln(v / (1 - v)) }, Arsiv.gunu(e.z) in ileriGun))
            }
        }
        for ((i, y, _) in kayitlar) { akislar.egitim(i, y)?.let { l += SeyirEgitimi.ileriDizileri(it, foto) }; akislar.serbest(i, y)?.let { l += SeyirEgitimi.ileriDizileri(it, foto, true) } }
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
        profil = null; istek = 0; deneme = -1; bekle = 0; yeniEtiket = 0; egitiyor = false
        for (k in listOf(KIMLIK, ESLER, SON_TAM, YENI, GUNLUK, ISTEK)) ayar.sakla(k, null)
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
        const val KIMLIK = "seyirKimlik"; const val ESLER = "seyirEsler"; const val SON_TAM = "seyirSonTam"; const val YENI = "seyirYeni"; const val GUNLUK = "seyirGunluk"; const val ISTEK = "seyirIstek"
        const val EN_COK_DENEME = 5
    }
}

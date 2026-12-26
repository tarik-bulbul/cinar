package com.tarikbulbul.cinar

import android.content.Context
import com.tarikbulbul.cinar.cekirdek.Analiz
import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.DikkatMotoru
import com.tarikbulbul.cinar.cekirdek.Dilim
import com.tarikbulbul.cinar.cekirdek.Durum
import com.tarikbulbul.cinar.cekirdek.Evre
import com.tarikbulbul.cinar.cekirdek.Konum
import com.tarikbulbul.cinar.cekirdek.Kutu
import com.tarikbulbul.cinar.cekirdek.Neden
import com.tarikbulbul.cinar.cekirdek.OdakModeli
import com.tarikbulbul.cinar.cekirdek.Takip
import org.json.JSONArray
import org.json.JSONObject

/** Uyarı ekranda, bildirimde ve kulaklıkta aynı bilgiyle çıkar. */
class Uyari(val z: Long, val neden: Neden, val f: FloatArray?, val baslik: String, val metin: String, val oneri: String)

/** Ölçümün durumu burada durur. Servis besler, ekran okur. Her erişim kilitlidir. */
object Merkez {
    interface Dinleyici {
        fun uyar(u: Uyari)
        fun uyariKapandi()
        fun molaBitti()
        fun durduruldu()
        fun degisti()
    }

    lateinit var ayar: Ayarlar
        private set
    lateinit var depo: Depo
        private set
    private var hazir = false
    var dinleyici: Dinleyici? = null

    private val model = OdakModeli()
    private lateinit var takip: Takip
    private lateinit var motor: DikkatMotoru

    private var mesaj = ""; private var mesajBitis = 0L
    private var uyari: Uyari? = null
    private var sonUyari = 0L
    private var sonYorgun = 0L; private var sonYakin = 0L
    private var olcemediAni = 0L
    private var molaBitis = 0L
    private var agac = -1; private var agacGunu = 0L
    private var durak = 0; private var molaSoz = 0; private var rekorSoylendi = false; private var gunEnUzun = 0L
    private var odakOmru = 0
    private var yazilanOdak = 0
    private var sonKayit = 0L

    private var oturusTop = FloatArray(OdakModeli.ADET); private var oturusN = 0; private var oturusPuan = 0L
    private val sonlar = ArrayDeque<FloatArray>()
    private val puanlar = ArrayDeque<Int>()
    private var degerlendirme: Degerlendirme? = null

    private class Degerlendirme(val b: Long, val s: Long, val puan: Int, val f: FloatArray)

    @Volatile var hazirlik = false
    @Volatile var sorun: String? = null
    @Volatile var kulaklik: String? = null
    @Volatile var hiz = 0f
    private var kutu: Kutu? = null; private var goruldu = false; private var isik = 128f

    @Synchronized
    fun kur(context: Context) {
        if (hazir) return
        val c = context.applicationContext
        ayar = Ayarlar(c)
        depo = Depo(c)
        takip = Takip(ayar.tolerans, ::takipOlayi)
        motor = DikkatMotoru(model, ayar.dikkatAyari(), ::dikkatOlayi)
        // Uygulama aniden kapandıysa süren aralık son kayıt anında biter.
        ayar.oku(ACIK)?.split(' ')?.let { p ->
            if (p.size == 3) depo.dilimYaz(Dilim(p[0][0], p[1].toLong(), p[2].toLong()))
            ayar.sakla(ACIK, null)
        }
        ayar.oku(ACIK_ODAK)?.split(' ')?.let { p ->
            if (p.size == 2) depo.odakYaz(Dilim('o', p[0].toLong(), p[1].toLong()))
            ayar.sakla(ACIK_ODAK, null)
        }
        takip.yukle(depo.dilimler())
        model.ogren(depo.yanitlar(), simdi())
        hazir = true
    }

    private fun simdi() = System.currentTimeMillis()
    val durum: Durum @Synchronized get() = takip.durum
    val calisiyor: Boolean get() = durum != Durum.BOSTA

    // ---- Komutlar ----

    @Synchronized
    fun basla(sonOgrenilen: Boolean) {
        if (takip.durum != Durum.BOSTA) return
        takip.tolerans = ayar.tolerans
        odakOmru = Analiz.odakOmru(Analiz.oturusEgrisi(depo.dakikalar(simdi() - 60 * GUN)))
        degerlendirme = null; uyari = null; molaBitis = 0; puanlar.clear(); sonlar.clear()
        takip.basla(simdi())
        dikkatiKur(sonOgrenilen)
        yazilanOdak = motor.odaklar.size
    }

    private fun dikkatiKur(sonOgrenilen: Boolean) {
        motor.ayar = ayar.dikkatAyari()
        if (!ayar.dikkat) { motor.kapat(simdi()); return }
        val eski = if (sonOgrenilen) ayar.oku(OGRENILEN) else null
        if (eski == null || !motor.yukle(eski)) motor.ogrenmeyeBasla()
    }

    @Synchronized fun duraklat() { takip.duraklat(simdi()); molaBitis = 0 }
    @Synchronized fun devam() { takip.devam(simdi()) }

    @Synchronized
    fun durdur() {
        if (takip.durum == Durum.BOSTA) return
        takip.durdur(simdi())
        motor.kapat(simdi())
        odaklariYaz()
        uyari = null; molaBitis = 0; kutu = null; goruldu = false; sorun = null
        ayar.sakla(ACIK, null); ayar.sakla(ACIK_ODAK, null)
        dinleyici?.durduruldu()
    }

    @Synchronized
    fun mola(dk: Int) {
        molaBitis = simdi() + dk * 60_000L
        motor.ara(simdi()); odaklariYaz()
        if (uyari != null) yanitla(1)
        dinleyici?.degisti()
    }

    @Synchronized fun molayiBitir() { molaBitis = 0; dinleyici?.degisti() }

    /** 0: çalışıyordum, 1: dalmıştım, 2: yanıtsız kapat. */
    @Synchronized
    fun yanitla(y: Int) {
        val u = uyari
        val t = simdi()
        if (u != null) {
            depo.uyariYanit(u.z, y)
            if (y < 2 && u.f != null) depo.yanitYaz(t, u.f, y.toFloat(), 1f)
            uyari = null
            dinleyici?.uyariKapandi()
        } else if (y < 2 && sonlar.isNotEmpty()) {
            depo.yanitYaz(t, ortalama(sonlar), y.toFloat(), 0.8f)
        }
        if (y == 0) {
            val dagilma = motor.dagilmaAni
            motor.calisiyordu()
            odaklariYaz()
            if (dagilma >= 0) {
                depo.dakikaGecersiz(dagilma / 60_000 * 60_000)
                if (motor.odakBasi >= 0) { depo.odakSil(motor.odakBasi); odakTaze = false }
            }
            sonUyari = t
        }
        if (y < 2) model.ogren(depo.yanitlar(), t)
        dinleyici?.degisti()
    }

    /** Biten oturuş için kullanıcının yanıtı: 0 dağınık, 1 orta, 2 iyi. -1 geç. */
    @Synchronized
    fun degerlendir(y: Int) {
        val d = degerlendirme ?: return
        degerlendirme = null
        if (y in 0..2) {
            depo.yanitYaz(simdi(), d.f, floatArrayOf(0.85f, 0.45f, 0.08f)[y], 0.5f)
            model.ogren(depo.yanitlar(), simdi())
        }
    }

    @Synchronized
    fun yenidenOgren(sonOgrenilen: Boolean) {
        if (takip.durum == Durum.BOSTA) return
        motor.ara(simdi()); odaklariYaz()
        dikkatiKur(sonOgrenilen)
    }

    @Synchronized
    fun ayarDegisti(oncekiDikkat: Boolean) {
        takip.tolerans = ayar.tolerans
        val yeni = ayar.dikkatAyari()
        val duyarlilikDegisti = yeni.duyarlilik != motor.ayar.duyarlilik
        motor.ayar = yeni
        if (takip.durum != Durum.BOSTA) {
            if (ayar.dikkat != oncekiDikkat) dikkatiKur(true)
            else if (duyarlilikDegisti && motor.evre == Evre.OLCUYOR) motor.yaz()?.let { motor.yukle(it) }
        }
        agac = -1
    }

    @Synchronized
    fun kayitlariSil() {
        depo.hepsiniSil(); odakTaze = false; takip.yukle(emptyList()); motor.odaklar.clear(); yazilanOdak = 0
        model.ogren(emptyList(), simdi()); agac = -1; degerlendirme = null
    }

    @Synchronized fun modeliSifirla() { depo.modeliSil(); model.ogren(emptyList(), simdi()) }

    @Synchronized
    fun yedekYukle(metin: String): Int {
        val n = depo.yedekYukle(metin); odakTaze = false
        takip.yukle(depo.dilimler()); model.ogren(depo.yanitlar(), simdi()); agac = -1
        return n
    }

    // ---- Kameradan gelenler ----

    @Synchronized
    fun kisi(gorundu: Boolean, k: Kutu?, parlaklik: Float) {
        kutu = k; goruldu = gorundu; isik = parlaklik
        takip.isle(simdi(), gorundu)
    }

    val seriOturuyor: Boolean @Synchronized get() = takip.durum == Durum.MASADA
    val dikkatAcik: Boolean @Synchronized get() = motor.evre != Evre.KAPALI && motor.evre != Evre.OLCEMIYOR && molaBitis == 0L

    @Synchronized
    fun yuz(b: Bakis?, telefon: Boolean) {
        if (takip.durum != Durum.MASADA || molaBitis > 0 || !goruldu) return
        motor.kare(simdi(), b, telefon)
    }

    // ---- Saniyelik işler ----

    @Synchronized
    fun tik() {
        val t = simdi()
        val an = takip.anlik(t)
        if (an.durum == Durum.MASADA && motor.evre == Evre.OLCUYOR && motor.puan >= 0 && molaBitis == 0L && !an.kayip) {
            val f = motor.sonBelirtiler
            for (i in f.indices) oturusTop[i] += f[i]
            oturusN++; oturusPuan += motor.puan
            sonlar.addLast(f); while (sonlar.size > 180) sonlar.removeFirst()
        }
        motor.dakikaAl(t)?.let { o ->
            depo.dakikaYaz(o, (an.seri / 60_000).toInt())
            puanlar.addLast(o.puan); while (puanlar.size > 60) puanlar.removeFirst()
        }
        odaklariYaz()
        // Yüz bulunamadıysa 10 dakika sonra yeniden denenir.
        if (motor.evre == Evre.OLCEMIYOR && an.durum == Durum.MASADA && t - olcemediAni > 600_000) motor.ogrenmeyeBasla()
        anlar(t, an)
        if (molaBitis in 1..t) {
            molaBitis = 0
            soyle("Mola bitti", 60)
            dinleyici?.molaBitti()
        }
        if (t - sonKayit > 10_000) {
            sonKayit = t
            ayar.sakla(ACIK, takip.suren(t)?.takeIf { it.sure > 0 }?.let { "${it.t} ${it.b} ${it.s}" })
            ayar.sakla(ACIK_ODAK, if (motor.odakBasi in 0 until t - 30_000) "${motor.odakBasi} $t" else null)
        }
    }

    private fun anlar(t: Long, an: Takip.Anlik) {
        val g = bugun(t)
        val hedef = ayar.hedef * 60_000L
        val n = (g.masada / hedef).toInt()
        if (agac < 0 || agacGunu != g.gun) { agac = n; agacGunu = g.gun }
        if (n > agac) soyle("$n. ağaç tamamlandı", 40)
        agac = n

        if (an.durum == Durum.MASADA && !an.kayip) {
            val dk = (an.seri / 60_000).toInt()
            val d = DURAKLAR.lastOrNull { it <= dk } ?: 0
            if (d > durak) { durak = d; soyle("${Metin.sure(d * 60_000L)} aralıksız", 40) }
            if (!rekorSoylendi && gunEnUzun >= 600_000 && an.seri > gunEnUzun) { rekorSoylendi = true; soyle("Bugünün en uzun oturuşu", 40) }
            val sinir = when (ayar.molaOner) { 0 -> 0; -1 -> if (odakOmru > 0) odakOmru else 90; else -> ayar.molaOner }
            if (sinir > 0 && dk >= sinir && (molaSoz == 0 || dk - molaSoz >= 45) && molaBitis == 0L && uyari == null) {
                molaSoz = dk
                val neden = if (ayar.molaOner == -1 && odakOmru > 0) "Odağın genelde $odakOmru. dakikadan sonra düşüyor." else "Kalk, biraz hareket et."
                uyariVer(t, Neden.YORGUN, null, "${Metin.sure(an.seri)} aralıksız", neden, "${ayar.mola} dk mola ver.")
            }
        }
        if (an.durum == Durum.DISARIDA && ayar.kendiDur > 0 && an.disarida >= ayar.kendiDur * 60_000L) {
            durdur()
            soyle("${Metin.sure(ayar.kendiDur * 60_000L)} dönülmedi. Durduruldu.", 86_400)
        }
        uyari?.let { if (t - it.z > 90_000) yanitla(2) }
    }

    private fun odaklariYaz() {
        if (motor.odaklar.size < yazilanOdak) yazilanOdak = motor.odaklar.size
        while (yazilanOdak < motor.odaklar.size) { depo.odakYaz(motor.odaklar[yazilanOdak++]); odakTaze = false }
    }

    // ---- Olaylar ----

    private fun takipOlayi(o: Takip.Olay, v: Long) {
        val t = simdi()
        when (o) {
            Takip.Olay.OTURDU, Takip.Olay.DONDU -> {
                // Birleşen dilimin eski hâli veritabanından çıkar, kapanınca bütünü yazılır.
                takip.kapanan.takeLast(2).forEach { depo.dilimYaz(it) }
                takip.acik?.let { a -> depo.dilimSil(a.b) }
                val dk = (takip.anlik(t).seri / 60_000).toInt()
                durak = DURAKLAR.lastOrNull { it <= dk } ?: 0
                molaSoz = 0; rekorSoylendi = false
                gunEnUzun = bugun(t, false).enUzun
                oturusTop = FloatArray(OdakModeli.ADET); oturusN = 0; oturusPuan = 0
                if (o == Takip.Olay.DONDU) { soyle("Mola: ${Metin.sure(v)}", 20); molaBitis = 0 }
                if (motor.evre == Evre.OLCEMIYOR) motor.ogrenmeyeBasla()
            }
            Takip.Olay.AYRILDI, Takip.Olay.DURAKLATILDI, Takip.Olay.DURDU, Takip.Olay.BOSLUK -> {
                takip.kapanan.takeLast(2).forEach { depo.dilimYaz(it) }
                motor.ara(takip.kapanan.lastOrNull()?.s ?: t); odaklariYaz()
                val son = takip.kapanan.lastOrNull { it.t == 'm' }
                if (son != null && son.sure >= 20 * 60_000L && oturusN > 600) {
                    degerlendirme = Degerlendirme(son.b, son.s, (oturusPuan / oturusN).toInt(), FloatArray(oturusTop.size) { oturusTop[it] / oturusN })
                }
                oturusN = 0
                if (uyari != null) yanitla(2)
                if (o == Takip.Olay.AYRILDI && v >= 60_000) soyle("${Metin.sure(v)} kaydedildi", 60)
                if (o == Takip.Olay.BOSLUK) soyle("${Metin.sure(v)} ölçülemedi", 30)
            }
            else -> Unit
        }
        dinleyici?.degisti()
    }

    private fun dikkatOlayi(o: DikkatMotoru.Olay) {
        val t = simdi()
        when (o) {
            is DikkatMotoru.Olay.Ogrendi -> {
                if (o.zayif) olcemediAni = t
                motor.yaz()?.let { ayar.sakla(OGRENILEN, it) }
                o.ornekler.forEachIndexed { i, f -> depo.yanitYaz(t + i, f, 0f, 0.15f) }
                if (o.ornekler.isNotEmpty()) model.ogren(depo.yanitlar(), t)
                soyle(if (o.zayif) "Yüz az göründü. Işığı ya da tableti ayarla." else "Öğrenme tamam", 60)
            }
            is DikkatMotoru.Olay.Dagildi -> if (t - sonUyari >= ayar.uyariArasi && uyari == null) {
                val seri = takip.anlik(t).seri
                uyariVer(t, o.neden, o.belirtiler, "Dikkat dağıldı", Metin.neden(o.neden), Metin.oneri(o.neden, seri, ayar.mola))
            }
            is DikkatMotoru.Olay.Toparlandi -> soyle("Odağa dönüş: ${maxOf(1, o.sure / 60_000)} dk sonra", 15)
            DikkatMotoru.Olay.Yorgun -> if (t - sonYorgun > 20 * 60_000L && t - sonUyari > 5 * 60_000L && uyari == null) {
                sonYorgun = t
                uyariVer(t, Neden.YORGUN, motor.sonBelirtiler, "Göz yorgunluğu", Metin.neden(Neden.YORGUN), Metin.oneri(Neden.YORGUN, 0, 0))
            }
            DikkatMotoru.Olay.Yakin -> if (t - sonYakin > 20 * 60_000L) { sonYakin = t; soyle("Ekrana yaklaştın", 40) }
        }
        dinleyici?.degisti()
    }

    private fun uyariVer(t: Long, n: Neden, f: FloatArray?, baslik: String, metin: String, oneri: String) {
        val u = Uyari(t, n, f, baslik, metin, oneri)
        sonUyari = t
        if (f != null) depo.uyariYaz(t, n.ordinal)
        if (!ayar.ekranUyari && !ayar.sesUyari) return
        if (ayar.ekranUyari) uyari = u
        dinleyici?.uyar(u)
    }

    private fun soyle(m: String, sn: Int) { mesaj = m; mesajBitis = simdi() + sn * 1000L }

    // ---- Ekranın okuduğu ----

    private fun bugun(t: Long, suren: Boolean = true) =
        Analiz.gun(if (suren) takip.hepsi(t) else takip.kapanan, odakHepsi(t), Analiz.gunBasi(t))

    private var odakOnbellek: List<Dilim> = emptyList(); private var odakZamani = 0L; private var odakTaze = false

    private fun odakHepsi(t: Long): List<Dilim> {
        val gun = Analiz.gunBasi(t)
        odaklariYaz()
        if (!odakTaze || odakZamani != gun) { odakOnbellek = depo.odaklar(gun); odakZamani = gun; odakTaze = true }
        return if (motor.odakBasi in 0 until t) odakOnbellek + Dilim('o', motor.odakBasi, t) else odakOnbellek
    }

    @Synchronized
    fun ozet(): Triple<Takip.Anlik, Long, Int> {
        val t = simdi()
        return Triple(takip.anlik(t), bugun(t).odak, if (motor.evre == Evre.OLCUYOR) motor.puan else -1)
    }

    val mola: Long @Synchronized get() = if (molaBitis == 0L) 0 else (molaBitis - simdi()).coerceAtLeast(0)

    @Synchronized
    fun durumJson(): String {
        val t = simdi()
        val an = takip.anlik(t)
        val g = bugun(t)
        val j = JSONObject()
        j.put("t", t).put("durum", an.durum.name.lowercase()).put("seri", an.seri).put("disarida", an.disarida).put("kayip", an.kayip)
        j.put("hazirlik", hazirlik).put("sorun", sorun ?: JSONObject.NULL).put("kulaklik", kulaklik ?: JSONObject.NULL)
        j.put("mola", mola).put("hedef", ayar.hedef).put("mesaj", if (t < mesajBitis) mesaj else "")
        j.put("bugun", gunJson(g).put("parcalar", JSONArray().also { a -> g.parcalar.forEach { a.put(JSONArray().put(it.t.toString()).put(it.b).put(it.s)) } })
            .put("odaklar", JSONArray().also { a -> odakHepsi(t).forEach { a.put(JSONArray().put(it.b).put(it.s)) } }))
        val b = motor.sonBakis
        j.put("dikkat", JSONObject().put("evre", motor.evre.name.lowercase()).put("ogrenme", motor.ogrenmeOrani.toDouble())
            .put("yuz", motor.yuzOrani.toDouble()).put("puan", motor.puan).put("odakta", motor.odakta).put("suren", motor.surenOdak(t))
            .put("konum", motor.konum.name.lowercase()).put("x", (b?.x ?: 0f).toDouble()).put("y", (b?.y ?: 0f).toDouble())
            .put("sonVar", ayar.oku(OGRENILEN) != null).put("puanlar", JSONArray(puanlar.toList())))
        uyari?.let { j.put("uyari", JSONObject().put("z", it.z).put("baslik", it.baslik).put("metin", it.metin).put("oneri", it.oneri).put("sorulur", it.f != null)) }
        degerlendirme?.let { j.put("degerlendirme", JSONObject().put("sure", it.s - it.b).put("puan", it.puan)) }
        kutu?.let { j.put("kutu", JSONArray(listOf(it.x.toDouble(), it.y.toDouble(), it.en.toDouble(), it.boy.toDouble()))).put("kisiPuan", it.puan.toDouble()) }
        return j.put("goruldu", goruldu).put("isik", isik.toDouble()).put("hiz", hiz.toDouble()).toString()
    }

    private fun gunJson(g: com.tarikbulbul.cinar.cekirdek.GunOzeti) = JSONObject().put("gun", g.gun).put("masada", g.masada)
        .put("disarida", g.disarida).put("odak", g.odak).put("enUzun", g.enUzun).put("enUzunOdak", g.enUzunOdak).put("oturus", g.oturus)

    @Synchronized
    fun gecmisJson(gunSayisi: Int): String {
        val t = simdi()
        val ilk = Analiz.gunEkle(Analiz.gunBasi(t), -(gunSayisi - 1))
        val d = takip.hepsi(t).filter { it.s > ilk }
        val o = depo.odaklar(ilk) + (if (motor.odakBasi in 0 until t) listOf(Dilim('o', motor.odakBasi, t)) else emptyList())
        val dk = depo.dakikalar(t - 60 * GUN)
        val egri = Analiz.oturusEgrisi(dk)
        val u = depo.uyariSayilari(t - 30 * GUN)
        val tum = takip.hepsi(t).filter { it.t == 'm' }.sumOf { it.sure }
        return JSONObject()
            .put("gunler", JSONArray().also { a -> for (i in 0 until gunSayisi) a.put(gunJson(Analiz.gun(d, o, Analiz.gunEkle(ilk, i)))) })
            .put("saatler", JSONArray(Analiz.saatler(dk).toList())).put("egri", JSONArray(egri.toList())).put("omur", Analiz.odakOmru(egri))
            .put("uyari", JSONArray(u.toList())).put("yanit", model.yanitSayisi).put("toplam", tum)
            .put("nedenler", JSONObject().also { n -> depo.nedenler(t - 30 * GUN).forEach { (k, v) -> n.put(Metin.neden(Neden.entries[k]), v) } })
            .toString()
    }

    @Synchronized
    fun alanJson(): String {
        val b = motor.bolge ?: return "null"
        val h = JSONArray()
        for (i in b.yogunluk.indices) h.put((b.yogunluk[i] * 100_000).toInt())
        val m = StringBuilder()
        for (s in 0 until com.tarikbulbul.cinar.cekirdek.Bolge.SATIR) for (k in 0 until com.tarikbulbul.cinar.cekirdek.Bolge.SUTUN) m.append(if (b.icinde(k, s)) '1' else '0')
        return JSONObject().put("ust", b.ust.toDouble()).put("alt", b.alt.toDouble()).put("sol", b.sol.toDouble()).put("sag", b.sag.toDouble())
            .put("yogunluk", h).put("maske", m.toString()).toString()
    }

    private fun ortalama(l: Collection<FloatArray>): FloatArray {
        val o = FloatArray(OdakModeli.ADET)
        for (f in l) for (i in f.indices) o[i] += f[i] / l.size
        return o
    }

    private const val ACIK = "acik"
    private const val ACIK_ODAK = "acikOdak"
    private const val OGRENILEN = "ogrenilen"
    private const val GUN = 86_400_000L
    private val DURAKLAR = intArrayOf(15, 30, 45, 60, 90, 120, 150, 180, 240, 300, 360)
}

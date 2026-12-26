package com.tarikbulbul.cinar.cekirdek

import kotlin.math.roundToInt

enum class Evre { KAPALI, OGRENIYOR, OLCUYOR, OLCEMIYOR }
enum class Neden { USTTE, YANDA, ALTTA, GECIS, YORGUN, TELEFON, DONUK }

class DikkatAyari(
    val ogrenmeMs: Long = 600_000L,
    val duyarlilik: Int = 1,          // 0 az, 1 orta, 2 çok
    val telefon: Boolean = true,
    val yakinlik: Boolean = true,
)

/** Bir dakikanın özeti. puan 0-100, ölçülmediyse -1. */
class DakikaOzeti(val z: Long, val puan: Int, val odakSn: Int, val neden: Int)

/**
 * Göz takibinin beyni.
 *
 * 1. Öğrenme: ilk dakikalarda kişinin çalışırken nereye baktığını ve olağan göz davranışını öğrenir.
 * 2. Ölçme: her saniye belirtileri çıkarır, modele sorar.
 * 3. İki durumlu gizli Markov süzgeci: odakta / dalgın. Tek tük belirti durumu değiştirmez,
 *    belirti sürerse değiştirir. Böylece puan titremez.
 */
class DikkatMotoru(
    val model: OdakModeli,
    var ayar: DikkatAyari,
    private val bildir: (Olay) -> Unit,
) {
    sealed class Olay {
        /** ornekler: öğrenme süresindeki odaklı hâlin belirtileri. Model bunları "odaktaydı" örneği sayar. */
        class Ogrendi(val zayif: Boolean, val ornekler: List<FloatArray>) : Olay()
        class Dagildi(val neden: Neden, val belirtiler: FloatArray) : Olay()
        class Toparlandi(val sure: Long) : Olay()
        object Yorgun : Olay()
        object Yakin : Olay()
    }

    var evre = Evre.KAPALI
        private set
    var bolge: Bolge? = null
        private set
    var taban = Taban()
        private set
    var dalgin = 0.05f                 // dalgın olma olasılığı
        private set
    var puan = -1
        private set
    var odakta = true
        private set
    var sonBelirtiler = FloatArray(OdakModeli.ADET)
        private set
    var sonBakis: Bakis? = null
        private set
    val konum: Konum get() = belirtiler?.konum ?: Konum.ICERIDE

    /** Süren odak aralığının başı. Yoksa -1. */
    var odakBasi = -1L
        private set
    val odaklar = ArrayList<Dilim>()

    private var belirtiler: Belirtiler? = null
    private val gecmis = ArrayList<Kayit>()
    private var gecenMs = 0L
    private var gecerliMs = 0L
    private var sonKare = -1L
    private var sonSaniye = -1L
    private var esikUstu = 0
    private var yukselisAni = -1L
    /** Dağılmanın başladığı an. Odaktayken -1. */
    var dagilmaAni = -1L
        private set
    private var yorgunSn = 0
    private var yakinSn = 0
    private val sonNoktalar = ArrayDeque<FloatArray>()

    private class Kayit(val t: Long, val b: Bakis?, val telefon: Boolean)

    private var dkBasi = -1L; private var dkTop = 0f; private var dkN = 0; private var dkOdak = 0
    private val dkNeden = IntArray(Neden.entries.size)

    val ogrenmeOrani: Float
        get() = if (evre == Evre.OGRENIYOR) (gecenMs.toFloat() / ayar.ogrenmeMs).coerceIn(0f, 1f) else 1f

    /** Öğrenmede yüzün görüldüğü sürenin payı. */
    val yuzOrani: Float get() = if (gecenMs < 5000) 1f else gecerliMs.toFloat() / gecenMs

    fun ogrenmeyeBasla() {
        evre = Evre.OGRENIYOR
        bolge = null; belirtiler = null; taban = Taban()
        gecmis.clear(); gecenMs = 0; gecerliMs = 0
        sonKare = -1; sonSaniye = -1; dalgin = 0.05f; puan = -1; odakta = true
    }

    fun kapat(t: Long) {
        odagiBitir(t)
        evre = Evre.KAPALI; puan = -1; sonBakis = null
        gecmis.clear()
    }

    /** Son öğrenilenleri kullan. */
    fun yukle(metin: String): Boolean {
        val p = metin.split('\n')
        if (p.size < 2) return false
        val b = Bolge.oku(p[0]) ?: return false
        taban = Taban.oku(p[1]) ?: return false
        bolge = b
        olcmeyeGec()
        return true
    }

    fun yaz(): String? = bolge?.let { it.yaz() + "\n" + taban.yaz() }

    /** Kişi masada görünürken her yüz karesinde çağrılır. b null ise yüz bulunamadı. */
    fun kare(t: Long, b: Bakis?, telefon: Boolean) {
        if (evre == Evre.KAPALI) return
        val dt = if (sonKare < 0) 0L else (t - sonKare).coerceIn(0L, 1000L)
        sonKare = t
        if (b != null) sonBakis = b
        if (odakBasi < 0 && odakta) odakBasi = t

        if (evre == Evre.OGRENIYOR) {
            gecenMs += dt
            if (b != null) gecerliMs += dt
            gecmis.add(Kayit(t, b, telefon))
            if (gecenMs >= ayar.ogrenmeMs) ogrenmeyiBitir()
        } else {
            belirtiler?.kare(t, b, taban)
            if (b != null && b.kapali < taban.kapaliEsik) {
                sonNoktalar.addLast(floatArrayOf(b.x - (belirtiler?.kaymaX ?: 0f), b.y - (belirtiler?.kaymaY ?: 0f)))
                while (sonNoktalar.size > 720) sonNoktalar.removeFirst()
            }
        }
        if (sonSaniye < 0) sonSaniye = t
        while (t - sonSaniye >= 1000) {
            sonSaniye += 1000
            saniye(sonSaniye, telefon)
            if (t - sonSaniye > 5000) sonSaniye = t      // uzun boşluğu tek tek doldurma
        }
    }

    /** Kişi masadan kalktı ya da ölçüm durdu. */
    fun ara(t: Long) {
        odagiBitir(t)
        belirtiler?.temizle()
        sonKare = -1; sonSaniye = -1
        dalgin = 0.05f; odakta = true; esikUstu = 0; yukselisAni = -1; dagilmaAni = -1
        yorgunSn = 0; yakinSn = 0; sonNoktalar.clear()
        if (evre == Evre.OLCUYOR) puan = 95
    }

    /** "Çalışıyordum": son bakılan yerler de çalışma alanına katılır. */
    fun calisiyordu() {
        val b = bolge ?: return
        bolge = b.genislet(sonNoktalar.filter { b.konum(it[0], it[1]) != Konum.ICERIDE })
        val eski = belirtiler
        belirtilerKur()
        eski?.let { belirtiler?.kaymaX = it.kaymaX; belirtiler?.kaymaY = it.kaymaY }
        dalgin = 0.05f; esikUstu = 0; yukselisAni = -1; puan = 95
        // Yanlış ölçülen saniyeler dakikanın ortalamasına girmez.
        dkTop = 0f; dkN = 0; dkNeden.fill(0)
        if (!odakta) {
            odakta = true
            // Yanlış uyarıyla bölünen odak aralığı geri birleşir.
            val son = odaklar.lastOrNull()
            if (son != null && dagilmaAni >= 0 && son.s >= dagilmaAni - 1000) {
                odaklar.removeAt(odaklar.size - 1)
                odakBasi = son.b
            } else odakBasi = maxOf(sonKare, 0)
        }
        dagilmaAni = -1
    }

    fun surenOdak(t: Long): Long = if (odakBasi < 0 || !odakta) 0 else (t - odakBasi).coerceAtLeast(0)

    /** Dakika dolunca özet verir, yoksa null. */
    fun dakikaAl(t: Long): DakikaOzeti? {
        if (dkBasi < 0 || t / 60_000 == dkBasi / 60_000) return null
        val o = DakikaOzeti(
            dkBasi / 60_000 * 60_000,
            if (dkN < 10) -1 else (dkTop / dkN).roundToInt(),
            dkOdak.coerceAtMost(60),
            if (dkNeden.max() == 0) -1 else dkNeden.indices.maxByOrNull { dkNeden[it] }!!,
        )
        dkBasi = -1; dkTop = 0f; dkN = 0; dkOdak = 0; dkNeden.fill(0)
        return o
    }

    // ---- İç işleyiş ----

    private fun ogrenmeyiBitir() {
        val iyi = gecmis.filter { it.b != null }
        // Yüz sürenin üçte birinden az göründüyse öğrenme uzar, iki katına çıkınca bırakılır.
        if (gecerliMs < gecenMs * 0.33f) {
            if (gecenMs >= ayar.ogrenmeMs * 2) {
                evre = Evre.OLCEMIYOR
                gecmis.clear()
                bildir(Olay.Ogrendi(true, emptyList()))
            }
            return
        }
        // İlk 20 saniye yerleşme payıdır.
        val bas = gecmis.first().t + 20_000
        val kapaliSirali = iyi.map { it.b!!.kapali }.sorted()
        val esik = maxOf(0.55f, kapaliSirali[kapaliSirali.size / 2] + 0.3f).coerceAtMost(0.85f)
        val acikGoz = iyi.filter { it.t >= bas && it.b!!.kapali < esik }
        val b = Bolge.kur(
            FloatArray(acikGoz.size) { acikGoz[it].b!!.x },
            FloatArray(acikGoz.size) { acikGoz[it].b!!.y },
            PAY[ayar.duyarlilik],
        )
        if (b == null) { gecmis.clear(); evre = Evre.OLCEMIYOR; bildir(Olay.Ogrendi(true, emptyList())); return }
        bolge = b

        // Aynı kayıt ölçüm düzeninden geçirilir. Kişinin olağan değerleri böyle çıkar.
        val gecici = Taban(kapaliEsik = esik)
        val d = Belirtiler(b, DUSUNME[ayar.duyarlilik], TAMPON[ayar.duyarlilik])
        val hamlar = ArrayList<FloatArray>()
        var sn = gecmis.first().t
        for (k in gecmis) {
            while (k.t - sn >= 1000) {
                sn += 1000
                d.saniyeBitir(k.telefon)
                if (d.doluluk >= 60) hamlar.add(d.ham())
                if (k.t - sn > 5000) sn = k.t
            }
            d.kare(k.t, k.b, gecici)
        }
        fun orta(i: Int, p: Float = 0.5f) = hamlar.map { it[i] }.sorted().let { if (it.isEmpty()) null else it[(p * (it.size - 1)).toInt()] }
        val boylar = iyi.map { it.b!!.boyut }.sorted()
        taban = Taban(
            disari = (orta(0, 0.7f) ?: 0.05f).coerceAtMost(0.25f),
            gecis = (orta(2, 0.7f) ?: 3f).coerceAtMost(12f),
            dagilma = orta(3) ?: 5f,
            hareket = orta(4) ?: 2f,
            kapali = (orta(5) ?: 0.03f).coerceAtMost(0.2f),
            kirpma = orta(6) ?: 12f,
            telefon = gecmis.count { it.telefon }.toFloat() / gecmis.size,
            boyut = boylar[boylar.size / 2],
            yuzYok = 1f - gecerliMs.toFloat() / gecenMs,
            kapaliEsik = esik,
        )
        gecmis.clear()
        olcmeyeGec()
        val ornekler = hamlar.filterIndexed { i, _ -> i % 30 == 0 }.map { Belirtiler.olcekle(it, taban, ayar.telefon) }
        bildir(Olay.Ogrendi(gecerliMs < gecenMs * 0.6f, ornekler))
    }

    private fun olcmeyeGec() {
        belirtilerKur()
        evre = Evre.OLCUYOR
        dalgin = 0.05f; puan = 95; esikUstu = 0
    }

    private fun belirtilerKur() {
        belirtiler = Belirtiler(bolge!!, DUSUNME[ayar.duyarlilik], TAMPON[ayar.duyarlilik])
    }

    private fun saniye(t: Long, telefon: Boolean) {
        if (dkBasi < 0) dkBasi = t
        if (evre != Evre.OLCUYOR) {
            if (odakta) dkOdak++
            return
        }
        val d = belirtiler ?: return
        d.saniyeBitir(telefon)
        if (d.doluluk < 15) { if (odakta) dkOdak++; return }

        val f = Belirtiler.olcekle(d.ham(), taban, ayar.telefon)
        sonBelirtiler = f
        val l = model.puan(f) + KAYDIRMA[ayar.duyarlilik]

        // Gizli Markov süzgeci: önce olağan geçiş, sonra belirtinin ağırlığı.
        val beklenen = dalgin * (1 - DONUS) + (1 - dalgin) * DALMA
        dalgin = OdakModeli.sigmoid(OdakModeli.logit(beklenen) + l * YUMUSATMA)
        puan = (100 * (1 - 0.55f * dalgin - 0.45f * OdakModeli.sigmoid(l))).roundToInt().coerceIn(0, 100)
        dkTop += puan; dkN++

        // Yavaş duruş kayması. Kişi odaktayken ve alan içindeyken izlenir.
        val b = sonBakis
        if (dalgin < 0.2f && b != null && d.konum == Konum.ICERIDE) {
            val g = bolge!!
            d.kaymaX = (d.kaymaX + ((b.x - g.ortaX) - d.kaymaX) * KAYMA_HIZI).coerceIn(-3f, 3f)
            d.kaymaY = (d.kaymaY + ((b.y - g.ortaY) - d.kaymaY) * KAYMA_HIZI).coerceIn(-3f, 3f)
        }

        if (dalgin > 0.5f) { if (yukselisAni < 0) yukselisAni = t } else yukselisAni = -1
        if (odakta) {
            esikUstu = if (dalgin > 0.7f) esikUstu + 1 else 0
            if (esikUstu >= 6) {
                odakta = false
                dagilmaAni = if (yukselisAni >= 0) yukselisAni else t
                odagiBitir(dagilmaAni)
                bildir(Olay.Dagildi(nedenBul(f, d), f))
            }
        } else if (dalgin < 0.35f) {
            odakta = true; esikUstu = 0
            bildir(Olay.Toparlandi(t - dagilmaAni))
            dagilmaAni = -1; odakBasi = t
        }
        if (odakta) dkOdak++ else dkNeden[nedenBul(f, d).ordinal]++

        yorgunSn = if (f[5] > 1.2f) yorgunSn + 1 else 0
        if (yorgunSn == 45) bildir(Olay.Yorgun)
        if (ayar.yakinlik && taban.boyut > 0 && b != null) {
            yakinSn = if (b.boyut > taban.boyut * 1.35f) yakinSn + 1 else 0
            if (yakinSn == 60) bildir(Olay.Yakin)
        }
    }

    private fun nedenBul(f: FloatArray, d: Belirtiler): Neden = when (model.neden(f)) {
        0, 1 -> when {
            f[8] > f[0] -> Neden.DONUK
            d.sonDisari == Konum.USTTE -> Neden.USTTE
            d.sonDisari == Konum.ALTTA -> Neden.ALTTA
            else -> Neden.YANDA
        }
        2, 3, 4 -> Neden.GECIS
        5, 6 -> Neden.YORGUN
        7 -> Neden.TELEFON
        else -> Neden.DONUK
    }

    private fun odagiBitir(t: Long) {
        if (odakBasi in 0 until t) {
            val d = Dilim('o', odakBasi, t)
            if (d.sure >= 30_000) odaklar.add(d)
        }
        odakBasi = -1
    }

    private companion object {
        val PAY = floatArrayOf(6f, 4f, 3f)              // alanın kenar payı, derece
        val DUSUNME = floatArrayOf(12f, 8f, 5f)         // düşünme payı, saniye
        val TAMPON = floatArrayOf(70f, 45f, 30f)        // dikkat tamponunun boşalma süresi, saniye
        val KAYDIRMA = floatArrayOf(-0.8f, 0f, 0.8f)
        const val DALMA = 1f / 480f                     // saniyede odaktan dalgınlığa olağan geçiş
        const val DONUS = 1f / 45f                      // saniyede dalgınlıktan odağa olağan geçiş
        const val YUMUSATMA = 0.1f
        const val KAYMA_HIZI = 1f / 1200f
    }
}

package com.tarikbulbul.cinar

import android.os.SystemClock
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.AgModeli
import com.tarikbulbul.cinar.cekirdek.Davranis
import com.tarikbulbul.cinar.cekirdek.EgitimOnerisi
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONArray
import org.json.JSONObject

/** BILINMIYOR: dosyaları daha okunmadı. HAZIR: bekleyen eğitimi yok. AZ: örneği yetmediği için modeli, öğrencide sözü yok. */
internal enum class UyeHali(val ad: String) { BILINMIYOR(""), EGITILIYOR("egitiliyor"), BEKLIYOR("bekliyor"), HAZIR("hazir"), AZ("az"), KAPALI("kapali") }
/** Bekleyen eğitimi şu anda durduran. BOS: bilinmiyor ya da bir şey durdurmuyor, sırası geldiğinde başlar. */
internal enum class Engel(val ad: String) { BOS(""), OLCUM("olcum"), SICAK("sicak"), PIL("pil"), BASKA("baska"), VAKIT("vakit") }

/** Bir üyenin eğitimi. oran: yüzde, bilinmiyorsa -1. son: son eğitimin anı, 0: bilinmiyor. sonuc: o eğitimin sonucu, eğitimin kendi neden adıyla. */
internal class UyeDurumu(val ad: String, val hal: UyeHali, val engel: Engel = Engel.BOS, val oran: Int = -1, val son: Long = 0L, val sonuc: String = "",
                         val odak: AgModeli.Sayi? = null, val dagilma: AgModeli.Sayi? = null, /** Yalnız hareket modelinde: çalışma ve dağılmada doğru, yüzde. */ val yuzde: Pair<Int, Int>? = null,
                         val model: Boolean, val soz: Boolean, val isi: Int = 0, val yer: Int = 0) {
    private fun q(x: AgModeli.Sayi?): Any = if (x == null || x.n == 0) JSONObject.NULL else JSONArray().put(x.dogru).put(x.n)
    fun json(): JSONObject = JSONObject().put("ad", ad).put("durum", hal.ad).put("neden", if (hal == UyeHali.BEKLIYOR) engel.ad else "").put("oran", if (hal == UyeHali.EGITILIYOR) oran.coerceIn(-1, 100) else -1)
        .put("son", son).put("sonuc", sonuc).put("odak", q(odak)).put("dagilma", q(dagilma)).put("yuzde", yuzde?.let { JSONArray().put(it.first).put(it.second) } ?: JSONObject.NULL)
        .put("model", model).put("soz", soz).put("is", isi).put("yer", yer)
}

/**
 * Eğitim durumunun ve önerilerin dosyalardan gelen bölümü. Arka planda okunur, okuyan hep son bitmiş özeti görür: durum saniyede bir sorulur,
 * dosya bekletemez. Hiçbir kilit alınmaz; dosyalar yerinde değiştirilmez, yenisi adıyla konur.
 */
internal class EgitimDosyalari(private val kok: File, private val akislar: AkisDeposu, private val depo: Depo) {
    /** an: dosyanın son yazıldığı. sonuc null: okunamadı. */
    class Model(val boy: Long, val an: Long, val sonuc: Davranis.Sonuc?)
    /** oturum: ileri ve serbest eğitim sayısı. egitim: sonuncusunun anı, 0: bilinmiyor. */
    class Aci(val oturum: Int, val egitim: Long, val model: Model?)
    /** olcum: iş ve açının son ölçüldüğü dakika, son [EgitimOnerisi.KULLANIM] içinde. */
    class Ozet(val acilar: Map<Pair<Int, Int>, Aci>, val olcum: Map<Pair<Int, Int>, Long>)

    @Volatile var ozet: Ozet? = null; private set
    private val suruyor = AtomicBoolean(); @Volatile private var bakis = 0L; @Volatile private var surum = -1; private var olcumBakis = 0L

    /** surum: değiştiyse süre dolmadan okunur. */
    fun eski(surum: Int): Boolean = !suruyor.get() && (bakis == 0L || surum != this.surum || SystemClock.elapsedRealtime() - bakis > ARA)

    fun tazele(surum: Int, acilar: List<Pair<Int, Int>>, t: Long) {
        if (!suruyor.compareAndSet(false, true)) return
        Thread({
            try { oku(acilar, t) } catch (e: Throwable) { Log.e("Cinar", "eğitim durumu", e) } finally { bakis = SystemClock.elapsedRealtime(); this.surum = surum; suruyor.set(false) }
        }, "durum").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }

    private fun oku(acilar: List<Pair<Int, Int>>, t: Long) {
        val once = ozet; val simdi = SystemClock.elapsedRealtime(); var olcum = once?.olcum
        if (olcum == null || simdi - olcumBakis > OLCUM_ARA) { olcum = HashMap<Pair<Int, Int>, Long>().also { m -> for (d in depo.oturumDakikalari(t - EgitimOnerisi.KULLANIM)) m[d.isi to d.yer] = d.z }; olcumBakis = simdi }
        ozet = Ozet(acilar.associateWith { y -> val l = akislar.oturumlar('a', y.first, y.second) + akislar.oturumlar('s', y.first, y.second).filter { !it.gosteri }; Aci(l.size, l.maxOfOrNull { it.an } ?: 0L, model(y, once?.acilar?.get(y)?.model)) }, olcum)
    }

    /** Model dosyası büyüktür, değişmedikçe yeniden okunmaz. */
    private fun model(y: Pair<Int, Int>, once: Model?): Model? { val f = File(kok, "m_${y.first}_${y.second}"); val boy = f.length(); val an = f.lastModified()
        return if (boy == 0L) null else if (once != null && once.boy == boy && once.an == an) once else Model(boy, an, runCatching { Davranis.oku(f.readBytes())?.sonuc }.getOrNull()) }

    private companion object { const val ARA = 15_000L; const val OLCUM_ARA = 30 * 60_000L }
}

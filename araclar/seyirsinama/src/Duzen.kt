package sinama

import android.content.Context
import com.tarikbulbul.cinar.AgDeposu
import com.tarikbulbul.cinar.AkisDeposu
import com.tarikbulbul.cinar.Ayarlar
import com.tarikbulbul.cinar.Depo
import com.tarikbulbul.cinar.Seyirci
import com.tarikbulbul.cinar.cekirdek.Akis
import com.tarikbulbul.cinar.cekirdek.DikkatAyari
import com.tarikbulbul.cinar.cekirdek.DikkatMotoru
import com.tarikbulbul.cinar.cekirdek.HeceKaydi
import com.tarikbulbul.cinar.cekirdek.OdakModeli
import com.tarikbulbul.cinar.cekirdek.Saglama
import com.tarikbulbul.cinar.cekirdek.SeyirEtiketi
import com.tarikbulbul.cinar.cekirdek.SeyirModeli
import java.io.File
import java.util.Base64
import java.util.concurrent.Executors
import org.json.JSONObject

val onModel: SeyirModeli by lazy { SeyirModeli.oku(Saglama.al(Base64.getMimeDecoder().decode(File(System.getProperty("varliklar"), "seyir_on.txt").readText()))!!)!! }

/** Uygulamanın seyir bölümü: gerçek Seyirci, gerçek dosyalar. Aynı klasör ve ayarlarla ikinci kez kurulunca uygulama yeniden açılmış olur. */
class Duzen(private val kok: File = File.createTempFile("seyir", "").also { it.delete(); it.mkdirs() }, val ayar: Ayarlar = Ayarlar()) {
    private fun is1(ad: String) = Executors.newSingleThreadExecutor { Thread(it, ad).apply { isDaemon = true } }
    private val yazan = is1("yazan"); private val agci = is1("derin"); private val kilit = Any()
    @Volatile var sicak = false
    /** Eğitim durma isteğini kaçıncı kez sorunca tablet ısınsın. 0: hiç. */
    @Volatile var isinma = 0
    private var soru = 0
    val akislar = AkisDeposu(File(kok, "ileri")); val agDepo = AgDeposu(File(kok, "ag"))
    private val motor = DikkatMotoru(OdakModeli(), DikkatAyari()) {}
    internal val seyirci = Seyirci(Context(), ayar, Depo(), agDepo, akislar, motor, yazan, agci, kilit) { synchronized(this) { if (isinma > 0 && Thread.currentThread().name != "main" && ++soru >= isinma) sicak = true }; sicak }
    var t = 1_798_500_000_000L
    val kayitlar = ArrayList<Pair<Int, Int>>()

    fun ac(): Duzen { seyirci.yukle(); yazan.submit {}.get(); return this }
    fun kapatAc() = Duzen(kok, ayar).also { it.t = t; it.kayitlar.addAll(kayitlar) }.ac()
    fun ileriKoy(i: Int, y: Int, a: Akis) { akislar.egitimYaz(i, y, a); kayitlar.add(i to y) }

    /** Arşive heceler ve etiketleri. */
    fun yanitKoy(h: List<HeceKaydi>, e: List<SeyirEtiketi>) { agDepo.arsivEkle(h); agDepo.etiketYaz(agDepo.etiketler() + e) }

    private fun bekle() { var n = 0; while (seyirci.egitiyor && n++ < 60_000) Thread.sleep(10); yazan.submit {}.get() }
    /** Saniyede bir çağrılan denetim, sn saniye boyunca. Eğitim başlarsa bitmesi beklenir. */
    fun ilerle(sn: Int, adim: Int = 1) { repeat(sn / adim) { t += adim * 1000L; synchronized(kilit) { seyirci.bak(t, true) { kayitlar.map { ucuncu(it) } } }; bekle() } }

    val json: JSONObject get() = JSONObject(seyirci.json(t) { "İş" }).getJSONObject("seyir")
    /** Eğitim günlüğündeki nedenler, sıra numarasıyla. Yenisi başta. */
    val nedenler: List<Int> get() = json.getJSONArray("gunluk").let { g -> List(g.length()) { g.getJSONArray(it).getInt(2) } }
}

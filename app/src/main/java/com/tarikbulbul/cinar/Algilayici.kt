package com.tarikbulbul.cinar

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.BakisHesabi
import com.tarikbulbul.cinar.cekirdek.Bas
import com.tarikbulbul.cinar.cekirdek.BasHesabi
import com.tarikbulbul.cinar.cekirdek.Donusum
import com.tarikbulbul.cinar.cekirdek.Duyu
import com.tarikbulbul.cinar.cekirdek.DuyuKurucu
import com.tarikbulbul.cinar.cekirdek.El
import com.tarikbulbul.cinar.cekirdek.Izdusum
import com.tarikbulbul.cinar.cekirdek.Kimlik
import com.tarikbulbul.cinar.cekirdek.Kutu
import com.tarikbulbul.cinar.cekirdek.VucutHesabi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Kameranın YUV karesinden, dik çevrilmiş ve kesilmiş bir resim çıkarır. */
class KareKesici {
    private var pikseller = IntArray(0)

    fun kes(g: Image, donus: Int, x: Float, y: Float, en: Float, boy: Float, cikti: Bitmap) {
        val w = g.width; val h = g.height
        val d = Donusum(w, h, donus)
        val ce = cikti.width; val cb = cikti.height
        if (pikseller.size != ce * cb) pikseller = IntArray(ce * cb)
        val e = d.eksenler(x * d.dikEn, y * d.dikBoy, en * d.dikEn, boy * d.dikBoy, ce, cb)
        val (yp, up, vp) = g.planes
        val yb: ByteBuffer = yp.buffer; val ub: ByteBuffer = up.buffer; val vb: ByteBuffer = vp.buffer
        val ys = yp.rowStride; val yk = yp.pixelStride
        val us = up.rowStride; val uk = up.pixelStride; val vs = vp.rowStride; val vk = vp.pixelStride
        var i = 0
        for (r in 0 until cb) for (c in 0 until ce) {
            val sx = if (e.sutunX) e.a[c] else e.a[r]
            val sy = if (e.sutunX) e.b[r] else e.b[c]
            val cx = sx shr 1; val cy = sy shr 1
            pikseller[i++] = Donusum.renk(
                yb.get(sy * ys + sx * yk).toInt() and 255,
                ub.get(cy * us + cx * uk).toInt() and 255,
                vb.get(cy * vs + cx * vk).toInt() and 255,
            )
        }
        cikti.setPixels(pikseller, 0, ce, 0, 0, ce, cb)
    }

    /** Son kesilen resmin ortalama parlaklığı, 0-255. */
    fun parlaklik(): Float {
        if (pikseller.isEmpty()) return 128f
        var t = 0L; var n = 0
        var i = 0
        while (i < pikseller.size) { t += (pikseller[i] shr 8) and 255; n++; i += 97 }
        return t.toFloat() / n
    }
}

/** Yerel yapay zekâ modelleri: kişi, telefon ve eşya bulucu, yüz ve iris noktaları, vücut ve el noktaları, görüntü omurgası. */
class Algilayici(private val context: Context) {
    class Nesneler(val kisiler: List<Kutu>, val telefonlar: List<Kutu>, /** [Duyu.NESNELER] sırası ve yeri, telefon da içinde. */ val esyalar: List<Pair<Int, Kutu>> = emptyList())
    /** Vücut noktaları olduğu gibi. dunya: metre, x y z. kare: kare genişliğinin payı, x y. */
    class Poz(val dunya: FloatArray, val kare: FloatArray, val gorunur: FloatArray)

    private var nesne: ObjectDetector? = null
    private var yuz: FaceLandmarker? = null
    private var vucut: PoseLandmarker? = null
    private var el: HandLandmarker? = null
    private var omurga: ImageEmbedder? = null; private var izdusum: Izdusum? = null
    private val yuzSaati = Saat(); private val vucutSaati = Saat(); private val elSaati = Saat()
    private var vucutIzliyor = false; private var elIzliyor = false
    private val bosResim: Bitmap by lazy { Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { it.eraseColor(android.graphics.Color.BLACK) } }
    /** Yeni ağların arka arkaya hatası. Üçüncüde ağ bu ölçümde bir daha denenmez, eski ölçümler sürer. */
    private val ekHata = HashMap<String, Int>()

    /** Ağların bir çalışmasının süresi, ms, yumuşatılmış. */
    val sureler = java.util.concurrent.ConcurrentHashMap<String, Float>()
    private var nx = FloatArray(478); private var ny = FloatArray(478)

    /** Yüzün kesit içindeki kutusu, bir sonraki kesimi ortalamak için. */
    var yuzKutusu: FloatArray? = null
        private set

    /** Son bas() çağrısındaki vücut duruşu. Omuzlar görünmüyorsa null. */
    var vucutDurusu: FloatArray? = null
        private set

    /** Son bas() çağrısındaki kişi imzası (beden oranları). Omuzlar görünmüyorsa null. */
    var kimlikOlcusu: FloatArray? = null
        private set

    /** Son bas() çağrısındaki vücut noktaları. */
    var poz: Poz? = null
        private set

    /** Son yuz() çağrısındaki ifadeler, [Duyu.IFADELER] sırasıyla, ve gözün kapalılığı. Yüz yoksa null ve NaN. */
    var ifadeler: FloatArray? = null
        private set
    var kapali = Float.NaN
        private set

    /** Son yüz karesinde gözbebeklerinin yeri, kesitin payı olarak: x y, x y. */
    val gozbebekleri: FloatArray get() = floatArrayOf(nx[468], ny[468], nx[473], ny[473])

    /** Yüz baş aşağı mı görünüyor. */
    var yuzTers = false
        private set

    fun kisiBulucuKur() = synchronized(KILIT) {
        if (nesne != null) return@synchronized
        nesne = ObjectDetector.createFromOptions(
            context,
            ObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(taban("efficientdet_lite0_int8.tflite"))
                .setRunningMode(RunningMode.IMAGE)
                // Eşyalar kişinin ve telefonun yerini kapmasın diye sınır geniş; onların sekizlik payı nesneler() içinde korunur.
                .setMaxResults(25)
                .setScoreThreshold(0.12f)
                .setCategoryAllowlist(listOf("person") + Duyu.NESNELER)
                .build(),
        )
    }

    fun yuzBulucuKur() = synchronized(KILIT) {
        if (yuz != null) return@synchronized
        yuz = gpuIle("yuz") { g -> FaceLandmarker.createFromOptions(
            context,
            FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(taban("face_landmarker.task", g))
                .setRunningMode(RunningMode.VIDEO)
                .setNumFaces(1)
                .setOutputFaceBlendshapes(true)
                .setOutputFacialTransformationMatrixes(true)
                .build(),
        ) }
    }

    fun vucutBulucuKur() = synchronized(KILIT) {
        if (vucut != null) return@synchronized
        vucut = gpuIle("vucut") { g -> PoseLandmarker.createFromOptions(
            context,
            PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(taban("pose_landmarker_lite.task", g))
                .setRunningMode(RunningMode.VIDEO)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(0.4f)
                .setMinPosePresenceConfidence(0.4f)
                .build(),
        ) }
    }

    /**
     * Baş yönü. x, y, kenar: kare kesitin yeri, bütün karenin genişliğinin payı olarak. yeniKesit: kesit öncekinden farklı yerde.
     *
     * Ağ kareler arası izler ve bir sonraki karede kesitin aynı yerine bakar. Kesit değişince araya boş kare verilir: ağ izlemeyi bırakır,
     * kişiyi baştan arar. İzlerken kişi kaçarsa aynı kare bir kez daha aranır, ölçüm sayısı tek kare kipindekinden az olmasın.
     */
    fun bas(b: Bitmap, t: Long, x: Float, y: Float, kenar: Float, yeniKesit: Boolean, kameraYukari: Float): Bas? {
        vucutDurusu = null; kimlikOlcusu = null; poz = null
        val s = calistir("vucut", { vucut }, { vucut = null; vucutIzliyor = false }) { m -> olc("vucut") {
            val izliyordu = vucutIzliyor && !yeniKesit
            if (vucutIzliyor && yeniKesit) m.detectForVideo(BitmapImageBuilder(bosResim).build(), vucutSaati.al(t))
            val g = BitmapImageBuilder(b).build()
            var r = m.detectForVideo(g, vucutSaati.al(t))
            if (izliyordu && r.landmarks().isEmpty()) r = m.detectForVideo(g, vucutSaati.al(t))
            vucutIzliyor = r.landmarks().isNotEmpty(); r
        } } ?: return null
        val n = s.landmarks().firstOrNull() ?: return null
        val w = s.worldLandmarks().firstOrNull() ?: return null
        if (n.size < 33 || w.size < 33) return null
        val dunya = FloatArray(99); val kare = FloatArray(66); val gorunur = FloatArray(33)
        for (i in 0 until 33) {
            dunya[i * 3] = w[i].x(); dunya[i * 3 + 1] = w[i].y(); dunya[i * 3 + 2] = w[i].z()
            kare[i * 2] = x + n[i].x() * kenar; kare[i * 2 + 1] = y + n[i].y() * kenar
            gorunur[i] = n[i].visibility().orElse(0f)
        }
        poz = Poz(dunya, kare, gorunur)
        kimlikOlcusu = Kimlik.olc(dunya, gorunur)
        vucutDurusu = VucutHesabi.hesapla(dunya, gorunur, kameraYukari)?.let { it + (VucutHesabi.eklemler(dunya, gorunur) ?: FloatArray(VucutHesabi.EKLEM) { Float.NaN }) }
        return BasHesabi.hesapla(dunya, kare, gorunur)
    }

    private fun taban(dosya: String, gpu: Boolean = false) = BaseOptions.builder().setModelAssetBuffer(model(context, dosya)).setDelegate(if (gpu) Delegate.GPU else Delegate.CPU).build()

    /** Yüz ve vücut ağları önce GPU ile kurulur; kurulamazsa CPU. Bir kez sorun çıkaran GPU bu çalışmada yeniden denenmez. */
    private inline fun <T> gpuIle(ad: String, kur: (Boolean) -> T): T {
        if (ad !in gpuOlmaz) try { return kur(true).also { gpuda.add(ad) } } catch (e: Throwable) { Log.w("Cinar", "GPU kurulamadı: " + ad, e); gpuOlmaz.add(ad) }
        gpuda.remove(ad); return kur(false)
    }

    /** GPU'da çalışırken hata çıkarsa ağ kapatılır, bir sonraki kurulum CPU ile yapılır. CPU'daki hata eskisi gibi yukarı iletilir. */
    private inline fun <M : AutoCloseable, R> calistir(ad: String, al: () -> M?, birak: () -> Unit, f: (M) -> R): R? {
        val m = al() ?: return null
        return try { f(m) } catch (e: RuntimeException) {
            // İzleyen ağ hatadan sonra kendine gelmez, bir sonraki çağrıda yeniden kurulur.
            if (ad !in gpuda) { if (ad == "vucut") synchronized(KILIT) { runCatching { m.close() }; birak() }; throw e }
            Log.w("Cinar", "GPU çalışmadı, CPU'ya geçiliyor: " + ad, e); gpuOlmaz.add(ad); gpuda.remove(ad)
            synchronized(KILIT) { runCatching { m.close() }; birak() }; null
        }
    }

    private inline fun <R> olc(ad: String, f: () -> R): R { val b = SystemClock.elapsedRealtimeNanos(); return f().also { val ms = (SystemClock.elapsedRealtimeNanos() - b) / 1e6f; sureler[ad] = sureler[ad]?.let { o -> o + (ms - o) * 0.1f } ?: ms } }

    /** İzleyen ağa verilen zaman her zaman artar; aynı an ikinci kez gelirse bir artırılır. */
    private class Saat { private var son = -1L; fun al(t: Long): Long { son = maxOf(t, son + 1); return son } }

    /** Yeni ağlardan birini çalıştırır. Kurulamazsa ya da hata verirse null döner, eski ölçümlere hiçbir şey yansımaz. */
    private inline fun <R> ek(ad: String, kapat: () -> Unit, f: () -> R?): R? {
        if ((ekHata[ad] ?: 0) >= 3) return null
        return try { f().also { ekHata[ad] = 0 } } catch (e: Throwable) {
            ekHata[ad] = (ekHata[ad] ?: 0) + 1; Log.w("Cinar", "ek ağ çalışmadı: " + ad, e)
            synchronized(KILIT) { runCatching(kapat) }; null
        }
    }

    /** Eller. x, y, kenar: kesitin yeri, kare genişliğinin payı. Bulunamadıysa boş, ağ çalışmıyorsa null. Vücut ağını etkilemesin diye CPU'da çalışır. */
    fun eller(b: Bitmap, t: Long, x: Float, y: Float, kenar: Float, yeniKesit: Boolean): List<El>? = ek("el", { el?.close(); el = null; elIzliyor = false }) {
        val m = el ?: synchronized(KILIT) { HandLandmarker.createFromOptions(
            context,
            HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(taban("hand_landmarker.task"))
                .setRunningMode(RunningMode.VIDEO)
                .setNumHands(2)
                .build(),
        ) }.also { el = it }
        val r = olc("el") {
            if (elIzliyor && yeniKesit) m.detectForVideo(BitmapImageBuilder(bosResim).build(), elSaati.al(t))
            m.detectForVideo(BitmapImageBuilder(b).build(), elSaati.al(t))
        }
        elIzliyor = r.landmarks().isNotEmpty()
        r.landmarks().indices.mapNotNull { i ->
            val n = r.landmarks()[i]; val w = r.worldLandmarks().getOrNull(i)
            if (n.size < 21 || w == null || w.size < 21) null
            else El(
                FloatArray(42) { if (it % 2 == 0) x + n[it / 2].x() * kenar else y + n[it / 2].y() * kenar },
                FloatArray(63) { val p = w[it / 3]; when (it % 3) { 0 -> p.x(); 1 -> p.y(); else -> p.z() } },
                r.handedness().getOrNull(i)?.firstOrNull()?.categoryName() == "Right",
            )
        }
    }

    /** Kesitin görüntü özeti, [Duyu.GOMU] sayı. Omurganın çıktı boyu çalışırken okunur; [OMURGA] başka bir dosyayla değiştirilebilir. */
    fun ozet(b: Bitmap): FloatArray? = ek("omurga", { omurga?.close(); omurga = null }) {
        val m = omurga ?: synchronized(KILIT) { ImageEmbedder.createFromOptions(
            context,
            ImageEmbedder.ImageEmbedderOptions.builder()
                .setBaseOptions(taban(OMURGA))
                .setRunningMode(RunningMode.IMAGE)
                .setL2Normalize(true)
                .build(),
        ) }.also { omurga = it }
        val v = olc("omurga") { m.embed(BitmapImageBuilder(b).build()) }.embeddingResult().embeddings().first().floatEmbedding()
        (izdusum?.takeIf { it.n == v.size } ?: Izdusum(v.size).also { izdusum = it }).indir(v)
    }

    private companion object {
        /** Görüntü omurgası. Yerine konan .tflite, MediaPipe'ın okuduğu girdi bilgisini (ortalama, sapma) içermelidir. */
        const val OMURGA = "mobilenet_v3_small.tflite"
        /** Durdurup hemen başlatınca eski modeller kapanırken yenileri kurulmasın. */
        val KILIT = Any()
        /** GPU'da kurulan ve GPU'da kurulamayan ağlar. */
        val gpuda = java.util.Collections.synchronizedSet(HashSet<String>()); val gpuOlmaz = java.util.Collections.synchronizedSet(HashSet<String>())
        private val dosyalar = HashMap<String, ByteBuffer>()

        /**
         * Model bellekten verilir. Dosya adıyla verilince kitaplık onu her kuruluşta önbelleğe yeniden yazar.
         * O sırada aynı dosyayı kullanan eski model varsa uygulama çöker.
         */
        fun model(c: Context, ad: String): ByteBuffer = synchronized(KILIT) {
            dosyalar.getOrPut(ad) {
                val b = c.assets.open(ad).use { it.readBytes() }
                ByteBuffer.allocateDirect(b.size).order(ByteOrder.nativeOrder()).put(b).apply { flip() }
            }.duplicate()
        }
    }

    fun nesneler(b: Bitmap): Nesneler {
        val s = nesne?.let { m -> olc("nesne") { m.detect(BitmapImageBuilder(b).build()) } } ?: return Nesneler(emptyList(), emptyList())
        val kisi = ArrayList<Kutu>(); val tel = ArrayList<Kutu>(); val esya = ArrayList<Pair<Int, Kutu>>()
        for (d in s.detections()) {
            val k = d.categories().firstOrNull() ?: continue
            val r = d.boundingBox()
            val q = Kutu(r.left / b.width, r.top / b.height, r.width() / b.width, r.height() / b.height, k.score())
            val i = Duyu.NESNELER.indexOf(k.categoryName())
            if (i >= 0) esya.add(i to q)
            // Kişi ve telefonun ilk sekizi: eşyalar listeye girmeden önceki sınır.
            if (i <= 0 && kisi.size + tel.size < 8) { if (i < 0) kisi.add(q) else tel.add(q) }
        }
        return Nesneler(kisi, tel, esya)
    }

    /** olcek: kesitin genişliğinin bütün kareye oranı. */
    fun yuz(b: Bitmap, t: Long, olcek: Float): Bakis? {
        yuzKutusu = null; ifadeler = null; kapali = Float.NaN
        val s = calistir("yuz", { yuz }, { yuz = null }) { m -> olc("yuz") { m.detectForVideo(BitmapImageBuilder(b).build(), yuzSaati.al(t)) } } ?: return null
        val n = s.faceLandmarks().firstOrNull() ?: return null
        if (n.size < 478) return null
        var x0 = 1f; var y0 = 1f; var x1 = 0f; var y1 = 0f
        for (i in 0 until 478) {
            val p = n[i]
            nx[i] = p.x(); ny[i] = p.y()
            if (nx[i] < x0) x0 = nx[i]; if (nx[i] > x1) x1 = nx[i]
            if (ny[i] < y0) y0 = ny[i]; if (ny[i] > y1) y1 = ny[i]
        }
        yuzKutusu = floatArrayOf(x0, y0, x1, y1)
        // 10 alın, 152 çene.
        yuzTers = ny[10] - ny[152] > kotlin.math.abs(nx[10] - nx[152])
        val ifade = HashMap<String, Float>()
        s.faceBlendshapes().orElse(null)?.firstOrNull()?.forEach { ifade[it.categoryName()] = it.score() }
        if (ifade.isNotEmpty()) { ifadeler = DuyuKurucu.ifadeler(ifade); kapali = ((ifade["eyeBlinkLeft"] ?: Float.NaN) + (ifade["eyeBlinkRight"] ?: Float.NaN)) / 2f }
        val m = s.facialTransformationMatrixes().orElse(null)?.firstOrNull() ?: return null
        return BakisHesabi.hesapla(nx, ny, b.width, b.height, m, { ifade[it] ?: 0f }, b.width / olcek)
    }

    fun kapat() = synchronized(KILIT) {
        runCatching { nesne?.close() }
        runCatching { yuz?.close() }
        runCatching { vucut?.close() }
        runCatching { el?.close() }
        runCatching { omurga?.close() }
        nesne = null; yuz = null; vucut = null; el = null; omurga = null
        vucutIzliyor = false; elIzliyor = false; ekHata.clear()
    }
}

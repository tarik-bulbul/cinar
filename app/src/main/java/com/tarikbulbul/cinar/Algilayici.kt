package com.tarikbulbul.cinar

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.BakisHesabi
import com.tarikbulbul.cinar.cekirdek.Bas
import com.tarikbulbul.cinar.cekirdek.BasHesabi
import com.tarikbulbul.cinar.cekirdek.Donusum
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

/** Yerel yapay zekâ modelleri: kişi ve telefon bulucu, yüz ve iris noktaları, vücut noktaları. */
class Algilayici(private val context: Context) {
    class Nesneler(val kisiler: List<Kutu>, val telefonlar: List<Kutu>)

    private var nesne: ObjectDetector? = null
    private var yuz: FaceLandmarker? = null
    private var vucut: PoseLandmarker? = null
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
                .setMaxResults(8)
                .setScoreThreshold(0.12f)
                .setCategoryAllowlist(listOf("person", "cell phone"))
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
                .setRunningMode(RunningMode.IMAGE)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(0.4f)
                .setMinPosePresenceConfidence(0.4f)
                .build(),
        ) }
    }

    /** Baş yönü. x, y, kenar: kare kesitin yeri, bütün karenin genişliğinin payı olarak. */
    fun bas(b: Bitmap, x: Float, y: Float, kenar: Float, kameraYukari: Float): Bas? {
        vucutDurusu = null; kimlikOlcusu = null
        val s = calistir("vucut", { vucut }, { vucut = null }) { it.detect(BitmapImageBuilder(b).build()) } ?: return null
        val n = s.landmarks().firstOrNull() ?: return null
        val w = s.worldLandmarks().firstOrNull() ?: return null
        if (n.size < 33 || w.size < 33) return null
        val dunya = FloatArray(99); val kare = FloatArray(66); val gorunur = FloatArray(33)
        for (i in 0 until 33) {
            dunya[i * 3] = w[i].x(); dunya[i * 3 + 1] = w[i].y(); dunya[i * 3 + 2] = w[i].z()
            kare[i * 2] = x + n[i].x() * kenar; kare[i * 2 + 1] = y + n[i].y() * kenar
            gorunur[i] = n[i].visibility().orElse(0f)
        }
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
            if (ad !in gpuda) throw e
            Log.w("Cinar", "GPU çalışmadı, CPU'ya geçiliyor: " + ad, e); gpuOlmaz.add(ad); gpuda.remove(ad)
            synchronized(KILIT) { runCatching { m.close() }; birak() }; null
        }
    }

    private companion object {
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
        val s = nesne?.detect(BitmapImageBuilder(b).build()) ?: return Nesneler(emptyList(), emptyList())
        val kisi = ArrayList<Kutu>(); val tel = ArrayList<Kutu>()
        for (d in s.detections()) {
            val k = d.categories().firstOrNull() ?: continue
            val r = d.boundingBox()
            val q = Kutu(r.left / b.width, r.top / b.height, r.width() / b.width, r.height() / b.height, k.score())
            if (k.categoryName() == "person") kisi.add(q) else tel.add(q)
        }
        return Nesneler(kisi, tel)
    }

    /** olcek: kesitin genişliğinin bütün kareye oranı. */
    fun yuz(b: Bitmap, t: Long, olcek: Float): Bakis? {
        yuzKutusu = null
        val s = calistir("yuz", { yuz }, { yuz = null }) { it.detectForVideo(BitmapImageBuilder(b).build(), t) } ?: return null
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
        val m = s.facialTransformationMatrixes().orElse(null)?.firstOrNull() ?: return null
        val ifadeler = HashMap<String, Float>()
        s.faceBlendshapes().orElse(null)?.firstOrNull()?.forEach { ifadeler[it.categoryName()] = it.score() }
        return BakisHesabi.hesapla(nx, ny, b.width, b.height, m, { ifadeler[it] ?: 0f }, b.width / olcek)
    }

    fun kapat() = synchronized(KILIT) {
        runCatching { nesne?.close() }
        runCatching { yuz?.close() }
        runCatching { vucut?.close() }
        nesne = null; yuz = null; vucut = null
    }
}

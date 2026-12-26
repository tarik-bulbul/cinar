package com.tarikbulbul.cinar

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.tarikbulbul.cinar.cekirdek.Bakis
import com.tarikbulbul.cinar.cekirdek.BakisHesabi
import com.tarikbulbul.cinar.cekirdek.Donusum
import com.tarikbulbul.cinar.cekirdek.Kutu
import java.nio.ByteBuffer

/** Kameranın YUV karesinden, dik çevrilmiş ve kesilmiş bir resim çıkarır. */
class KareKesici {
    private var pikseller = IntArray(0)

    fun kes(g: Image, donus: Int, x: Float, y: Float, en: Float, boy: Float, cikti: Bitmap) {
        val w = g.width; val h = g.height
        val d = Donusum(w, h, donus)
        DenemeSahne.resim?.let { p ->
            val tuval = android.graphics.Canvas(cikti); tuval.drawColor(android.graphics.Color.rgb(150, 140, 130))
            val kx = cikti.width / (en * d.dikEn); val ky = cikti.height / (boy * d.dikBoy)
            val hb = d.dikBoy * 0.8f; val he = hb * p.width / p.height
            val sol = d.dikEn / 2f - he / 2; val ust = d.dikBoy - hb
            tuval.drawBitmap(p, null, android.graphics.RectF((sol - x * d.dikEn) * kx, (ust - y * d.dikBoy) * ky, (sol + he - x * d.dikEn) * kx, (ust + hb - y * d.dikBoy) * ky), null)
            if (pikseller.size != cikti.width * cikti.height) pikseller = IntArray(cikti.width * cikti.height)
            cikti.getPixels(pikseller, 0, cikti.width, 0, 0, cikti.width, cikti.height)
            return
        }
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

/** Yerel yapay zekâ modelleri: kişi ve telefon bulucu, yüz ve iris noktaları. */
class Algilayici(private val context: Context) {
    class Nesneler(val kisiler: List<Kutu>, val telefonlar: List<Kutu>)

    private var nesne: ObjectDetector? = null
    private var yuz: FaceLandmarker? = null
    private var nx = FloatArray(478); private var ny = FloatArray(478)

    /** Yüzün kesit içindeki kutusu, bir sonraki kesimi ortalamak için. */
    var yuzKutusu: FloatArray? = null
        private set

    fun kisiBulucuKur() {
        if (nesne != null) return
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

    fun yuzBulucuKur() {
        if (yuz != null) return
        yuz = FaceLandmarker.createFromOptions(
            context,
            FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(taban("face_landmarker.task"))
                .setRunningMode(RunningMode.VIDEO)
                .setNumFaces(1)
                .setOutputFaceBlendshapes(true)
                .setOutputFacialTransformationMatrixes(true)
                .build(),
        )
    }

    private fun taban(dosya: String) = BaseOptions.builder().setModelAssetPath(dosya).setDelegate(Delegate.CPU).build()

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
        val s = yuz?.detectForVideo(BitmapImageBuilder(b).build(), t) ?: return null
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
        val m = s.facialTransformationMatrixes().orElse(null)?.firstOrNull() ?: return null
        val ifadeler = HashMap<String, Float>()
        s.faceBlendshapes().orElse(null)?.firstOrNull()?.forEach { ifadeler[it.categoryName()] = it.score() }
        val b0 = BakisHesabi.hesapla(nx, ny, b.width, b.height, m, { ifadeler[it] ?: 0f }, b.width / olcek) ?: return null
        if (DenemeSahne.ilk == 0L) DenemeSahne.ilk = t
        val k = if (t - DenemeSahne.ilk > 130_000) 32f else 0f
        val g = java.util.Random()
        return Bakis(b0.x + g.nextGaussian().toFloat() * 2 + k * 0.3f, b0.y + g.nextGaussian().toFloat() * 2 + k, b0.kafaX, b0.kafaY + k * 0.5f, b0.kapali, b0.boyut)
    }

    fun kapat() {
        runCatching { nesne?.close() }
        runCatching { yuz?.close() }
        nesne = null; yuz = null
    }
}

object DenemeSahne { var resim: Bitmap? = null; var ilk = 0L }

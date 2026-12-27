package com.tarikbulbul.horoz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.tarikbulbul.horoz.cekirdek.Selfie
import com.tarikbulbul.horoz.cekirdek.YuzOlcumu
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.exp

/**
 * İki hazır model, ikisi de telefonun içinde çalışır:
 * MediaPipe Face Landmarker göz kapağını, ağzı ve başı; HSEmotion (EfficientNet-B0) yüz ifadesini okur.
 */
class YuzOkuyucu(c: Context) : AutoCloseable {
    private val yuz = FaceLandmarker.createFromOptions(
        c,
        FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(bellek(c, "yuz.task")).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE)
            .setNumFaces(1)
            .setMinFaceDetectionConfidence(0.4f)
            .setMinFacePresenceConfidence(0.4f)
            .setOutputFaceBlendshapes(true)
            .build(),
    )
    private val duygu = bellek(c, "duygu.tflite").let { m ->
        ac(m, true) ?: ac(m, false) ?: error("duygu modeli açılamadı")
    }
    private val giris = ByteBuffer.allocateDirect(4 * 3 * KENAR * KENAR).order(ByteOrder.nativeOrder())
    private val kesit = Bitmap.createBitmap(KENAR, KENAR, Bitmap.Config.ARGB_8888)
    private val piksel = IntArray(KENAR * KENAR)

    private fun ac(m: ByteBuffer, hizli: Boolean): Interpreter? = try {
        Interpreter(m, Interpreter.Options().setNumThreads(4).setUseXNNPACK(hizli)).also {
            it.allocateTensors()
            it.run(ByteBuffer.allocateDirect(4 * 3 * KENAR * KENAR).order(ByteOrder.nativeOrder()), Array(1) { FloatArray(8) })
        }
    } catch (e: Exception) {
        Log.w(Merkez.IZ, "duygu modeli hizli=$hizli olmadı: ${e.message}")
        null
    }

    /** ivme: ekrana göre yer çekimi (sağ, yukarı, öne). Yüz yoksa null. */
    @Synchronized
    fun oku(b: Bitmap, ivme: FloatArray): YuzOlcumu? {
        val s = yuz.detect(BitmapImageBuilder(b).build())
        val n = s.faceLandmarks().firstOrNull() ?: return null
        val k = s.faceBlendshapes().orElse(null)?.firstOrNull()?.associate { it.categoryName() to it.score() } ?: return null
        fun ort(ad: String) = ((k[ad + "Left"] ?: 0f) + (k[ad + "Right"] ?: 0f)) / 2
        val w = b.width
        val h = b.height
        val kutu = Rect(
            (n.minOf { it.x() } * w).toInt().coerceIn(0, w - 2), (n.minOf { it.y() } * h).toInt().coerceIn(0, h - 2),
            (n.maxOf { it.x() } * w).toInt().coerceIn(1, w), (n.maxOf { it.y() } * h).toInt().coerceIn(1, h),
        )
        if (kutu.width() < 40 || kutu.height() < 40) return null
        val aci = Selfie.basAcisi((n[10].x() - n[152].x()) * w, -(n[10].y() - n[152].y()) * h, ivme[0], ivme[1], ivme[2])
        val o = YuzOlcumu(ort("eyeBlink"), k["jawOpen"] ?: 0f, ort("mouthSmile"), duygular(b, kutu), aci, Selfie.yatiyor(aci, ivme[2]))
        Log.i(Merkez.IZ, "yüz kapalılık=%.2f ağız=%.2f gülüş=%.2f açı=%s duygu=%s".format(java.util.Locale.ROOT, o.kapalilik, o.agiz, o.gulus, aci, o.duygu.joinToString(" ") { "%.2f".format(java.util.Locale.ROOT, it) }))
        return o
    }

    private fun duygular(b: Bitmap, r: Rect): FloatArray {
        Canvas(kesit).drawBitmap(b, r, Rect(0, 0, KENAR, KENAR), Paint(Paint.FILTER_BITMAP_FLAG))
        kesit.getPixels(piksel, 0, KENAR, 0, 0, KENAR, KENAR)
        giris.rewind()
        for (kanal in 0..2) for (p in piksel) giris.putFloat(((p shr (16 - 8 * kanal) and 255) / 255f - ORT[kanal]) / SAPMA[kanal])
        giris.rewind()
        val c = Array(1) { FloatArray(8) }
        duygu.run(giris, c)
        val enb = c[0].max()
        val u = FloatArray(8) { exp(c[0][it] - enb) }
        val t = u.sum()
        return FloatArray(8) { u[it] / t }
    }

    override fun close() {
        yuz.close()
        duygu.close()
    }

    companion object {
        private const val KENAR = 224
        private val ORT = floatArrayOf(0.485f, 0.456f, 0.406f)
        private val SAPMA = floatArrayOf(0.229f, 0.224f, 0.225f)

        /** Dosya yolu yerine bellek: yol verilirse MediaPipe önbelleğe kopyalar, o da kilit açılmadan önce yazılamaz. */
        private fun bellek(c: Context, ad: String): ByteBuffer = c.assets.openFd(ad).use { d ->
            d.createInputStream().use { it.channel.map(FileChannel.MapMode.READ_ONLY, d.startOffset, d.declaredLength) }
        }

        fun isik(b: Bitmap): Float {
            val k = Bitmap.createScaledBitmap(b, 24, 32, true)
            var t = 0L
            for (y in 0 until 32) for (x in 0 until 24) k.getPixel(x, y).let { t += ((it shr 16 and 255) * 3 + (it shr 8 and 255) * 6 + (it and 255)) / 10 }
            return t / 768f
        }
    }
}

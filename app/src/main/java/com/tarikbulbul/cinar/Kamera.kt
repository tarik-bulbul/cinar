package com.tarikbulbul.cinar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.SystemClock
import android.util.Range
import android.util.Size
import android.view.Display
import android.view.OrientationEventListener
import android.view.Surface
import com.tarikbulbul.cinar.cekirdek.Donusum
import com.tarikbulbul.cinar.cekirdek.YonSuzgeci
import java.util.concurrent.Executor

/** Kamera2 ile sürekli kare akışı. Kamera başka uygulamaya geçerse, boşalınca kendiliğinden geri açılır. */
@SuppressLint("MissingPermission")
class Kamera(
    context: Context,
    private val isci: Handler,
    private val kare: (Image, Int) -> Unit,
    private val sorun: (String?) -> Unit,
) {
    private val yonetici = context.getSystemService(CameraManager::class.java)
    private val ekranlar = context.getSystemService(DisplayManager::class.java)
    // Kamera açılırken durdurulduysa işçi kapanmış olabilir. Yanıt yine de işlenmeli, yoksa kamera açık kalır.
    private val yurutucu = Executor { if (!isci.post(it)) it.run() }

    private var istenen = false
    private var on = true
    private var enUzunKenar = 1920
    private var kimlik: String? = null
    private var cihaz: CameraDevice? = null
    private var oturum: CameraCaptureSession? = null
    private var okuyucu: ImageReader? = null
    private var algilayiciAcisi = 0
    private var acilisAni = 0L
    private var aciliyor = false
    /** Kamera şu an boşta mı. Başka uygulama kullanıyorsa elinden alınmaz, boşalması beklenir. */
    private var bosta = true
    var sonKare = 0L
        private set

    /** Otomatik bulunan ek dönüş. Bazı cihazlarda yön bilgisi hatalıdır. */
    var ekDonus = 0

    private val uygunluk = object : CameraManager.AvailabilityCallback() {
        override fun onCameraAvailable(id: String) {
            if (id != kimlik) return
            bosta = true
            if (istenen && cihaz == null) isci.postDelayed(::acmayiDene, 700)
        }

        override fun onCameraUnavailable(id: String) { if (id == kimlik) bosta = false }
    }

    fun ac(onKamera: Boolean, kenar: Int) {
        on = onKamera; enUzunKenar = kenar
        if (!istenen) yonetici.registerAvailabilityCallback(uygunluk, isci)
        istenen = true; bosta = true
        if (yonDinleyici.canDetectOrientation()) yonDinleyici.enable()
        kapatCihaz()
        acmayiDene()
    }

    fun kapat() {
        if (istenen) yonetici.unregisterAvailabilityCallback(uygunluk)
        istenen = false
        yonDinleyici.disable()
        kapatCihaz()
    }

    private var istekKurucu: CaptureRequest.Builder? = null; private var olagan: Range<Int>? = null; private var bosHiz: Range<Int>? = null; private var yavasKurulu = false

    /** Masada kimse yokken kamera en düşük hızında çalışır. Kamera kapanmaz, yalnız istek değişir. */
    fun yavas(y: Boolean) {
        val s = oturum ?: return; val i = istekKurucu ?: return; val h = (if (y) bosHiz else olagan) ?: return
        if (y == yavasKurulu || bosHiz == olagan) return
        yavasKurulu = y
        try { i.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, h); s.setRepeatingRequest(i.build(), null, isci) } catch (e: Exception) { yenidenAc() }
    }

    /** Kare gelmiyorsa kamerayı yeniden açar. Saniyede bir çağrılır. */
    fun denetle() {
        if (!istenen) return
        val t = SystemClock.elapsedRealtime()
        if (cihaz == null && !aciliyor && bosta && t - acilisAni > 5_000) acmayiDene()
        else if (cihaz != null && t - maxOf(sonKare, acilisAni) > 12_000) { kapatCihaz(); acmayiDene() }
    }

    private fun acmayiDene() {
        if (!istenen || cihaz != null || aciliyor) return
        acilisAni = SystemClock.elapsedRealtime()
        try {
            val yon = if (on) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val id = yonetici.cameraIdList.firstOrNull { yonetici.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == yon }
                ?: yonetici.cameraIdList.firstOrNull() ?: return sorun(Metin.KAMERA_YOK)
            kimlik = id
            val o = yonetici.getCameraCharacteristics(id)
            algilayiciAcisi = o.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
            aciliyor = true
            yonetici.openCamera(id, yurutucu, object : CameraDevice.StateCallback() {
                override fun onOpened(c: CameraDevice) {
                    aciliyor = false
                    if (!istenen) { c.close(); return }
                    cihaz = c
                    akisiKur(c, o)
                }

                override fun onDisconnected(c: CameraDevice) {
                    aciliyor = false
                    c.close()
                    if (cihaz === c || cihaz == null) { cihaz = null; kapatCihaz() }
                    if (istenen) sorun(Metin.KAMERA_DISARIDA)
                }

                override fun onError(c: CameraDevice, kod: Int) {
                    aciliyor = false
                    c.close()
                    if (cihaz === c) cihaz = null
                    kapatCihaz()
                    if (istenen) sorun(if (kod == ERROR_CAMERA_IN_USE || kod == ERROR_MAX_CAMERAS_IN_USE) Metin.KAMERA_DISARIDA else Metin.KAMERA_YOK)
                }
            })
        } catch (e: Exception) {
            aciliyor = false
            sorun(if (e is SecurityException) Metin.KAMERA_YOK else Metin.KAMERA_DISARIDA)
        }
    }

    private fun akisiKur(c: CameraDevice, o: CameraCharacteristics) {
        try {
            val boylar = o.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(ImageFormat.YUV_420_888).orEmpty()
            val boy = boylar.filter { maxOf(it.width, it.height) <= enUzunKenar }.maxByOrNull { it.width.toLong() * it.height } ?: Size(640, 480)
            val r = ImageReader.newInstance(boy.width, boy.height, ImageFormat.YUV_420_888, 3)
            okuyucu = r
            r.setOnImageAvailableListener({ oku ->
                val g = try { oku.acquireLatestImage() } catch (e: IllegalStateException) { null }
                if (g != null) {
                    if (sonKare == 0L) sorun(null)
                    sonKare = SystemClock.elapsedRealtime()
                    try { kare(g, donus()) } finally { g.close() }
                }
            }, isci)
            val hizlar = o.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
            // Düşük kare hızı pili korur, loş ışıkta kareyi aydınlatır.
            bosHiz = hizlar.minWithOrNull(compareBy({ it.upper }, { it.lower }))
            val hiz: Range<Int>? = hizlar.filter { it.upper >= 15 }.minWithOrNull(compareBy({ it.upper }, { it.lower }))
            c.createCaptureSession(
                SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR, listOf(OutputConfiguration(r.surface)), yurutucu,
                    object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(s: CameraCaptureSession) {
                            if (cihaz !== c) return
                            oturum = s
                            try {
                                val i = c.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                    addTarget(r.surface)
                                    if (hiz != null) set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, hiz)
                                }
                                istekKurucu = i; olagan = hiz; yavasKurulu = false
                                s.setRepeatingRequest(i.build(), null, isci)
                                acilisAni = SystemClock.elapsedRealtime()
                            } catch (e: Exception) { yenidenAc() }
                        }

                        override fun onConfigureFailed(s: CameraCaptureSession) = yenidenAc()
                    },
                ),
            )
        } catch (e: Exception) {
            yenidenAc()
        }
    }

    private fun yenidenAc() {
        kapatCihaz()
        if (istenen) { sorun(Metin.KAMERA_YOK); acilisAni = SystemClock.elapsedRealtime() }
    }

    private fun kapatCihaz() {
        runCatching { oturum?.close() }
        runCatching { cihaz?.close() }
        runCatching { okuyucu?.close() }
        oturum = null; istekKurucu = null; cihaz = null; okuyucu = null; sonKare = 0; aciliyor = false
    }

    private val yon = YonSuzgeci()
    /** Yön hareket algılayıcısından okunur. Ekran kapalıyken ekran yönü güncellenmez. */
    private val yonDinleyici = object : OrientationEventListener(context, 1_000_000) {
        override fun onOrientationChanged(derece: Int) = yon.isle(derece)
    }

    /** Görüntüyü dik yapmak için saat yönünde dönüş. */
    private fun donus(): Int {
        if (yon.yon >= 0) return (Donusum.kameraDonusu(algilayiciAcisi, (360 - yon.yon) % 360, on) + ekDonus) % 360
        val ekran = when (ekranlar.getDisplay(Display.DEFAULT_DISPLAY)?.rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        return (Donusum.kameraDonusu(algilayiciAcisi, ekran, on) + ekDonus) % 360
    }
}

package com.tarikbulbul.cinar

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import android.os.SystemClock
import com.tarikbulbul.cinar.cekirdek.OrtamUretici

/** Derin çalışmanın ortam sesi. Yumuşakça açılır ve söner. Başka bir uygulama ses çalarken ve görüşmede susar. */
class OrtamSesi(c: Context) {
    private val yonetici = c.getSystemService(AudioManager::class.java)
    @Volatile private var tur = SESSIZ
    @Volatile private var duzey = 0f
    private var is_: Thread? = null
    @Volatile private var caliyor = false
    private var bitti = false; private var sonHata = -60_000L

    /** duzey 0-1. Sessizse ya da 0 ise söner ve kapanır. */
    @Synchronized
    fun ayarla(yeniTur: String, yeniDuzey: Float) {
        val calsin = !bitti && yeniTur in OrtamUretici.TURLER && yeniDuzey > 0f && yonetici.mode == AudioManager.MODE_NORMAL && !baskaSes()
        if (calsin) tur = yeniTur
        duzey = if (calsin) yeniDuzey.coerceIn(0f, 1f) else 0f
        // Ses aygıtı açılamadıysa hemen yeniden denenmez.
        if (calsin && is_ == null && SystemClock.elapsedRealtime() - sonHata > 10_000) is_ = Thread(::cal, "ortam").also { it.start() }
    }

    fun kapat() { duzey = 0f }

    /** Kalıcı kapatma. Bundan sonra gelen istekler yok sayılır. */
    @Synchronized fun son() { bitti = true; duzey = 0f }

    /** Başka bir ses çalıyor mu: müzik, video, oyun ya da Çınar'ın uyarı sesi. */
    private fun baskaSes() = yonetici.activePlaybackConfigurations.count { it.audioAttributes.usage in CALAN } > (if (caliyor) 1 else 0)

    private fun cal() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        var calan = tur
        var ses = OrtamUretici.uret(calan)
        val parca = OrtamUretici.HIZ / 10 * 2           // 0,1 saniye
        val iz = try {
            val bicim = AudioFormat.Builder().setSampleRate(OrtamUretici.HIZ).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(bicim).setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(parca * 2 * 4, AudioTrack.getMinBufferSize(OrtamUretici.HIZ, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)))
                .build().also { it.setVolume(0f); it.play() }
        } catch (e: Exception) {
            synchronized(this) { is_ = null; sonHata = SystemClock.elapsedRealtime() }
            return
        }
        caliyor = true
        var yer = 0; var simdi = 0f; var sessiz = 0
        while (true) {
            // Tür değişince önce söner, sonra yenisi açılır.
            val hedef = if (calan == tur) duzey * duzey else 0f
            simdi += (hedef - simdi).coerceIn(-0.05f, 0.03f)
            if (simdi < 0.002f && hedef == 0f) {
                simdi = 0f
                if (calan != tur) { calan = tur; ses = OrtamUretici.uret(calan); yer = 0; continue }
                if (++sessiz > 20) synchronized(this) {
                    if (duzey == 0f) { is_ = null; caliyor = false; runCatching { iz.stop() }; iz.release(); return }
                    sessiz = 0
                }
            } else sessiz = 0
            iz.setVolume(simdi)
            val n = minOf(parca, ses.size - yer)
            if (iz.write(ses, yer, n) < 0) { synchronized(this) { is_ = null; caliyor = false; sonHata = SystemClock.elapsedRealtime() }; iz.release(); return }
            yer = (yer + n) % ses.size
        }
    }

    companion object {
        const val SESSIZ = "sessiz"
        private val CALAN = setOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_GAME)
    }
}

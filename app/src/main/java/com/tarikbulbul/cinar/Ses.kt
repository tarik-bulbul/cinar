package com.tarikbulbul.cinar

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.tarikbulbul.cinar.cekirdek.SesUretici

/** Kısa mola sesi. Yalnızca kulaklığa gider. Kulaklık yoksa çalmaz. */
class Ses(context: Context) {
    private val yonetici = context.getSystemService(AudioManager::class.java)
    private val isci = Handler(Looper.getMainLooper())

    fun kulaklik(): AudioDeviceInfo? = yonetici.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .filter { it.type in TURLER }.minByOrNull { TURLER.indexOf(it.type) }

    fun kulaklikAdi(): String? = kulaklik()?.let { it.productName?.toString()?.ifBlank { null } ?: "Kulaklık" }

    fun cal(tur: String, siddet: Float): Boolean {
        val hedef = kulaklik() ?: return false
        val ses = SesUretici.uret(tur, siddet)
        val nitelik = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        // Çalan müzik durmaz, bu sırada kısılır.
        val odak = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(nitelik).build()
        return try {
            val iz = AudioTrack.Builder()
                .setAudioAttributes(nitelik)
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(SesUretici.HIZ).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(ses.size * 2)
                .build()
            iz.write(ses, 0, ses.size)
            iz.setPreferredDevice(hedef)
            yonetici.requestAudioFocus(odak)
            OrtamSesi.kis = SystemClock.elapsedRealtime() + ses.size * 1000L / SesUretici.HIZ
            iz.play()
            isci.postDelayed({
                runCatching { iz.release() }
                yonetici.abandonAudioFocusRequest(odak)
            }, ses.size * 1000L / SesUretici.HIZ + 300)
            true
        } catch (e: Exception) {
            false
        }
    }

    private companion object {
        val TURLER = listOf(
            AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_HEARING_AID,
        )
    }
}

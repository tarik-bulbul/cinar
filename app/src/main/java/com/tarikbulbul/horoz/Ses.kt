package com.tarikbulbul.horoz

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.PowerManager
import android.util.Log

/** Zil sesleri. Telefondaki ses bulunamazsa uygulamanın kendi sesi çalar; alarm sessiz kalmaz. */
object Ses {
    val HAZIR = listOf("safak" to "Şafak", "kumes" to "Kümes", "zil" to "Çalar saat")

    private fun ham(ad: String) = when (ad) {
        "kumes" -> R.raw.kumes
        "zil" -> R.raw.zil
        else -> R.raw.safak
    }

    fun ad(c: Context, ses: String): String = HAZIR.find { it.first == ses }?.second ?: try {
        RingtoneManager.getRingtone(c, Uri.parse(ses))?.getTitle(c) ?: "Telefondan"
    } catch (_: Exception) {
        "Telefondan"
    }

    fun ac(c: Context, ses: String): MediaPlayer {
        if (ses.startsWith("content:") || ses.startsWith("file:")) {
            try {
                return kur(c) { setDataSource(c, Uri.parse(ses)) }
            } catch (e: Exception) {
                Log.w(Merkez.IZ, "ses açılamadı, hazır ses çalıyor", e)
            }
        }
        return kur(c) { c.resources.openRawResourceFd(ham(ses)).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) } }
    }

    private fun kur(c: Context, kaynak: MediaPlayer.() -> Unit): MediaPlayer {
        val m = MediaPlayer()
        try {
            m.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
            m.kaynak()
            m.isLooping = true
            m.setWakeMode(c, PowerManager.PARTIAL_WAKE_LOCK)
            m.prepare()
            return m
        } catch (e: Exception) {
            m.release()
            throw e
        }
    }
}

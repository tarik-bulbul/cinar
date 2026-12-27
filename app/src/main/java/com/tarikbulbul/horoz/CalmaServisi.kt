package com.tarikbulbul.horoz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.Log
import com.tarikbulbul.horoz.cekirdek.Gorev
import com.tarikbulbul.horoz.cekirdek.ZilKurali
import kotlin.math.roundToInt

/** Zili çalar, titretir, alarm ekranını önde tutar. */
class CalmaServisi : Service() {
    private val el = Handler(Looper.getMainLooper())
    private lateinit var ses: AudioManager
    private lateinit var titrestirici: Vibrator
    private var calar: MediaPlayer? = null
    private var calan = ""
    private var eskiSeviye = -1
    private var titriyor = false
    private var basladi = 0L
    private var sonOnde = 0L
    private var sonNobet = 0L
    private var sonYoklama = false
    private var kilit: PowerManager.WakeLock? = null
    private var isliyor = false

    /** Alarm ekranı öndeyken bildirim ekranın üstünü kapatmasın diye sessiz kanala geçer. */
    private var sakin = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ses = getSystemService(AudioManager::class.java)
        @Suppress("DEPRECATION")
        titrestirici = getSystemService(Vibrator::class.java)
        kilit = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "horoz:zil").apply { acquire(95 * 60_000L) }
    }

    override fun onStartCommand(i: Intent?, bayrak: Int, no: Int): Int {
        val o = Merkez.geriYukle(this)
        one(o)
        if (o == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!isliyor) {
            isliyor = true
            basladi = SystemClock.elapsedRealtime()
            sonOnde = 0
            sonYoklama = o.yoklama
            tik.run()
        }
        return START_STICKY
    }

    private fun one(o: Oturum?) {
        val b = bildirim(o)
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startForeground(1, b, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
                return
            } catch (e: Exception) {
                Log.w(Merkez.IZ, "sistem türü olmadı", e)
            }
        }
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, b, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(1, b)
    }

    private fun bildirim(o: Oturum?): Notification {
        val y = getSystemService(NotificationManager::class.java)
        y.createNotificationChannel(
            NotificationChannel("alarm", "Alarm", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        y.createNotificationChannel(NotificationChannel("acik", "Alarm ekranı açıkken", NotificationManager.IMPORTANCE_LOW))
        val ac = PendingIntent.getActivity(this, 5, ekran(), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, if (sakin) "acik" else "alarm")
            .setSmallIcon(R.drawable.bildirim)
            .setColor(0xFFE4483F.toInt())
            .setContentTitle(if (o?.yoklama == true) "Uyanık mısın?" else o?.alarm?.yazi ?: getString(R.string.ad))
            .setContentText(o?.alarm?.etiket?.ifEmpty { null })
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(ac)
            .apply {
                if (!sakin) setFullScreenIntent(ac, true)
                if (o?.yoklama == true) addAction(Notification.Action.Builder(null, "Uyanığım", Kurucu.niyet(this@CalmaServisi, Kurucu.UYANIGIM, 6)).build())
                if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }
            .build()
    }

    private fun ekran() = Intent(this, CalmaEkrani::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)

    private val tik = object : Runnable {
        override fun run() {
            val o = Merkez.oturum.value ?: return
            try {
                isle(o)
            } catch (e: Exception) {
                Log.e(Merkez.IZ, "zil", e)
            }
            el.postDelayed(this, 400)
        }
    }

    private fun isle(o: Oturum) {
        val simdi = SystemClock.elapsedRealtime()
        val gecen = simdi - basladi
        val telefonda = ses.mode == AudioManager.MODE_IN_CALL || ses.mode == AudioManager.MODE_IN_COMMUNICATION || ses.mode == AudioManager.MODE_RINGTONE

        if (o.yoklama && gecen > 60_000) {
            Log.i(Merkez.IZ, "yanıt yok, yeniden çalıyor")
            Merkez.yaz(this, o.copy(yoklama = false, basladi = System.currentTimeMillis()))
            basladi = simdi
            one(Merkez.oturum.value)
            return
        }
        if (!o.yoklama && gecen > 90 * 60_000L) {
            Log.i(Merkez.IZ, "90 dakika yanıt yok, susuyor")
            Merkez.kapat(this)
            return
        }

        // Ses düzeyi: telefonun alarm sesi kısıksa seçilen düzeye çıkarılır, sonunda eski hâline döner.
        if (eskiSeviye < 0) eskiSeviye = ses.getStreamVolume(AudioManager.STREAM_ALARM)
        val hedefSeviye = (ses.getStreamMaxVolume(AudioManager.STREAM_ALARM) * o.alarm.seviye / 100f).roundToInt().coerceAtLeast(1)
        if (ses.getStreamVolume(AudioManager.STREAM_ALARM) != hedefSeviye) ses.setStreamVolume(AudioManager.STREAM_ALARM, hedefSeviye, 0)

        val guc = when {
            telefonda -> 0f
            o.yoklama -> 0.12f
            else -> ZilKurali.ses(o.gorev, gecen, simdi - Merkez.ilgi, o.alarm.yavas)
        }
        if (calan != o.alarm.ses || calar == null) {
            calar?.release()
            calar = Ses.ac(this, o.alarm.ses).also { it.start() }
            calan = o.alarm.ses
        }
        calar?.let {
            it.setVolume(guc, guc)
            if (!it.isPlaying && !telefonda) it.start()
        }

        // Titreşim sallama ve adım sayımını bozmasın.
        titre(o.alarm.titresim && !telefonda && guc > ZilKurali.KISIK && o.gorev != Gorev.SALLA && o.gorev != Gorev.ADIM)

        if (sakin != Merkez.onde && (Merkez.onde || simdi - sonOnde > 1_500)) {
            sakin = Merkez.onde
            one(o)
        }
        if (Merkez.onde || telefonda) sonOnde = simdi
        else if (simdi - sonOnde > 5_000 && Settings.canDrawOverlays(this)) {
            sonOnde = simdi
            startActivity(ekran())
        }
        if (!o.deneme && (sonNobet == 0L || simdi - sonNobet > 25_000)) {
            sonNobet = simdi
            Kurucu.nobet(this)
        }
    }

    private fun titre(ac: Boolean) {
        if (ac == titriyor) return
        titriyor = ac
        if (!ac) {
            titrestirici.cancel()
            return
        }
        val e = VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500, 900), 0)
        if (Build.VERSION.SDK_INT >= 33) titrestirici.vibrate(e, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        else @Suppress("DEPRECATION") titrestirici.vibrate(
            e, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build(),
        )
    }

    override fun onDestroy() {
        el.removeCallbacksAndMessages(null)
        calar?.release()
        calar = null
        titrestirici.cancel()
        if (eskiSeviye >= 0) ses.setStreamVolume(AudioManager.STREAM_ALARM, eskiSeviye, 0)
        kilit?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}

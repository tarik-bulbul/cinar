package com.tarikbulbul.cinar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import com.tarikbulbul.cinar.cekirdek.Durum

class Bildirim(private val c: Context) {
    private val y = c.getSystemService(NotificationManager::class.java)

    init {
        y.createNotificationChannel(NotificationChannel(OLCUM, "Ölçüm", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        y.createNotificationChannel(
            NotificationChannel(UYARI, "Dikkat uyarısı", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null); enableVibration(false); setShowBadge(false)
            },
        )
    }

    fun olcum(): Notification {
        val (an, odak, puan) = Merkez.ozet()
        val mola = Merkez.mola
        val b = Notification.Builder(c, OLCUM).setSmallIcon(R.drawable.bildirim).setColor(RENK).setOngoing(true)
            .setOnlyAlertOnce(true).setContentIntent(ac()).setCategory(Notification.CATEGORY_STATUS)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        val simdi = System.currentTimeMillis()
        when {
            mola > 0 -> b.setContentTitle("Mola").setUsesChronometer(true).setChronometerCountDown(true).setWhen(simdi + mola)
            an.durum == Durum.MASADA -> b.setContentTitle("Masada").setUsesChronometer(true).setWhen(simdi - an.seri)
            an.durum == Durum.DISARIDA -> b.setContentTitle("Dışarıda").setUsesChronometer(true).setWhen(simdi - an.disarida)
            an.durum == Durum.DURAKLATILDI -> b.setContentTitle("Duraklatıldı")
            else -> b.setContentTitle("Aranıyor")
        }
        b.setShowWhen(true)
        b.setContentText("Bugün odak ${Metin.sure(odak)}" + if (puan >= 0 && mola == 0L) ", puan $puan" else "")
        if (an.durum == Durum.DURAKLATILDI) b.addAction(eylem("Devam", OlcumServisi.DEVAM)) else b.addAction(eylem("Duraklat", OlcumServisi.DURAKLAT))
        b.addAction(eylem("Durdur", OlcumServisi.DURDUR))
        return b.build()
    }

    fun olcumYenile() = y.notify(OLCUM_NO, olcum())

    fun uyari(u: Uyari) {
        val b = Notification.Builder(c, UYARI).setSmallIcon(R.drawable.bildirim).setColor(RENK)
            .setContentTitle(u.baslik).setContentText("${u.metin}. ${u.oneri}".replace("..", "."))
            .setStyle(Notification.BigTextStyle().bigText("${u.metin}. ${u.oneri}".replace("..", ".")))
            .setContentIntent(ac()).setAutoCancel(true).setTimeoutAfter(90_000).setCategory(Notification.CATEGORY_REMINDER)
            .addAction(eylem("Mola ver", OlcumServisi.MOLA))
        if (u.f != null) b.addAction(eylem("Çalışıyordum", OlcumServisi.CALISIYORDUM))
        y.notify(UYARI_NO, b.build())
    }

    fun molaBitti() = y.notify(
        UYARI_NO,
        Notification.Builder(c, UYARI).setSmallIcon(R.drawable.bildirim).setColor(RENK).setContentTitle("Mola bitti")
            .setContentIntent(ac()).setAutoCancel(true).setTimeoutAfter(120_000).build(),
    )

    fun uyariyiKapat() = y.cancel(UYARI_NO)

    private fun ac(): PendingIntent = PendingIntent.getActivity(
        c, 0, Intent(c, AnaEkran::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun eylem(ad: String, e: String): Notification.Action = Notification.Action.Builder(
        Icon.createWithResource(c, R.drawable.bildirim), ad,
        PendingIntent.getService(c, e.hashCode(), OlcumServisi.niyet(c, e), PendingIntent.FLAG_IMMUTABLE),
    ).build()

    companion object {
        const val OLCUM_NO = 1
        private const val UYARI_NO = 2
        private const val OLCUM = "olcum"; private const val UYARI = "uyari"
        private const val RENK = 0xFF88A84A.toInt()
    }
}

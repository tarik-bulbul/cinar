package com.tarikbulbul.cinar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.SystemClock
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
        acikKanal()
        y.createNotificationChannel(NotificationChannel(OZET, "Haftalık özet", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) })
        // Saatini kullanıcı seçer: tabletin olağan bildirim sesiyle gelir, sesi kanaldan kapatılabilir.
        y.createNotificationChannel(NotificationChannel(CALISMA, "Çalışma saati", NotificationManager.IMPORTANCE_DEFAULT).apply { setShowBadge(false) })
    }

    /** Rahatsız Etme açıkken de görünen kanal. Ancak izin verildikten sonra kurulursa geçerlidir, izin sonradan da gelebilir. */
    private fun acikKanal() {
        if (y.isNotificationPolicyAccessGranted && y.getNotificationChannel(UYARI_ACIK) == null) y.createNotificationChannel(
            NotificationChannel(UYARI_ACIK, "Dikkat uyarısı (Rahatsız Etme)", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null); enableVibration(false); setShowBadge(false); setBypassDnd(true)
            },
        )
    }

    /** Kısa bir not birkaç saniye özetin yerinde durur. Ölçüm bildirimi işçi iş parçacığında, not ana iş parçacığında yazılır. */
    @Volatile private var not: Pair<String, Long>? = null
    /** Bildirimdeki düğmenin yanıtı, sessiz. Süresi dolunca bildirim bir kez daha yenilenmeli. */
    fun notDus(m: String) { not = m to SystemClock.elapsedRealtime() + NOT_SURE; olcumYenile() }

    fun olcum(): Notification {
        val (an, odak, puan) = Merkez.ozet()
        val mola = Merkez.mola
        val b = Notification.Builder(c, OLCUM).setSmallIcon(R.drawable.bildirim).setColor(RENK).setOngoing(true)
            .setOnlyAlertOnce(true).setContentIntent(ac()).setCategory(Notification.CATEGORY_STATUS)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        val simdi = System.currentTimeMillis()
        when {
            Merkez.derinde && an.durum == Durum.MASADA -> b.setContentTitle("Derin çalışma").setUsesChronometer(true).setWhen(simdi - Merkez.derinSure)
            Merkez.derinde -> b.setContentTitle("Derin çalışma, ${Metin.sure(Merkez.derinSure)}")
            mola > 0 -> b.setContentTitle("Mola").setUsesChronometer(true).setChronometerCountDown(true).setWhen(simdi + mola)
            an.durum == Durum.MASADA -> b.setContentTitle("Masada").setUsesChronometer(true).setWhen(simdi - an.seri)
            an.durum == Durum.DISARIDA -> b.setContentTitle("Dışarıda").setUsesChronometer(true).setWhen(simdi - an.disarida)
            an.durum == Durum.DURAKLATILDI -> b.setContentTitle("Ara").setUsesChronometer(true).setWhen(simdi - Merkez.ara)
            else -> b.setContentTitle("Aranıyor")
        }
        b.setShowWhen(true)
        b.setContentText(not?.takeIf { SystemClock.elapsedRealtime() < it.second }?.first ?: if (Merkez.sorun != null && Merkez.calisiyor) Merkez.sorun else "Bugün odak ${Metin.sure(odak)}" + if (puan >= 0 && mola == 0L) ", puan $puan" else "")
        // Derin çalışma bildirimden bölünmez.
        if (Merkez.derinde) return b.build()
        if (an.durum == Durum.DURAKLATILDI) b.addAction(eylem("Devam et", OlcumServisi.DEVAM)) else b.addAction(eylem("Ara ver", OlcumServisi.DURAKLAT))
        b.addAction(eylem("Durdur", OlcumServisi.DURDUR))
        if (an.durum == Durum.MASADA && mola == 0L && Merkez.ayar.dikkat && !Merkez.ileriSuruyor) b.addAction(eylem("Dalgındım", OlcumServisi.DALGINDIM))
        return b.build()
    }

    fun olcumYenile() = y.notify(OLCUM_NO, olcum())

    private val uyariKanali: String get() {
        if (!Merkez.ayar.rahatsiz && !Merkez.derinde) return UYARI
        acikKanal()
        return if (y.getNotificationChannel(UYARI_ACIK) != null) UYARI_ACIK else UYARI
    }

    fun uyari(u: Uyari) {
        val metin = listOf(u.metin.let { if (it.isEmpty() || it.last() in ".?!") it else "$it." }, u.oneri).filter { it.isNotEmpty() }.joinToString(" ")
        val b = Notification.Builder(c, uyariKanali).setSmallIcon(R.drawable.bildirim).setColor(RENK)
            .setContentTitle(u.baslik).setContentIntent(ac()).setAutoCancel(true).setTimeoutAfter(90_000).setCategory(Notification.CATEGORY_REMINDER)
        if (metin.isNotEmpty()) b.setContentText(metin).setStyle(Notification.BigTextStyle().bigText(metin))
        when (u.tur) {
            Tur.DIKKAT -> (if (Merkez.derinde) b else b.addAction(eylem("Mola ver", OlcumServisi.MOLA))).addAction(eylem("Dalmıştım", OlcumServisi.DALMISTIM)).addAction(eylem("Çalışıyordum", OlcumServisi.CALISIYORDUM))
            Tur.MOLA -> b.addAction(eylem("Mola ver", OlcumServisi.MOLA))
            Tur.SORU -> b.addAction(eylem("Odaktaydım", OlcumServisi.CALISIYORDUM)).addAction(eylem("Kısmen", OlcumServisi.KISMEN)).addAction(eylem("Dalmıştım", OlcumServisi.DALMISTIM))
            Tur.SURE -> b.setTimeoutAfter(Merkez.SURE_BEKLE).addAction(eylem("Az önce", OlcumServisi.CALISIYORDUM)).addAction(eylem("5 dk", OlcumServisi.DALMISTIM)).addAction(eylem("15 dk", OlcumServisi.KISMEN))
            Tur.HAZIRLIK -> b.setTimeoutAfter(600_000)
            Tur.YER -> b.addAction(eylem("Evet", OlcumServisi.CALISIYORDUM)).addAction(eylem("Hayır", OlcumServisi.DALMISTIM))
        }
        y.notify(UYARI_NO, b.build())
    }

    /** Sistem ölçümü kapattıysa. Dokununca kaldığı yerden sürer. */
    fun kesildi(neden: String) {
        acikKanal()
        val i = Intent(c, AnaEkran::class.java).setAction(AnaEkran.SURDUR).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        y.notify(
            UYARI_NO,
            Notification.Builder(c, if (y.getNotificationChannel(UYARI_ACIK) != null) UYARI_ACIK else UYARI).setSmallIcon(R.drawable.bildirim).setColor(RENK)
                .setContentTitle("Ölçüm kesildi, dokun ve devam et").setContentText(neden).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 4, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build(),
        )
    }

    fun hafta(m: String) = y.notify(
        OZET_NO,
        Notification.Builder(c, OZET).setSmallIcon(R.drawable.bildirim).setColor(RENK).setContentTitle("Bu hafta")
            .setContentText(m.substringBefore('\n')).setStyle(Notification.BigTextStyle().bigText(m)).setContentIntent(ac()).setAutoCancel(true).build(),
    )

    /** Görülmezse kendiliğinden kalkar. */
    fun calisma() = y.notify(
        CALISMA_NO,
        Notification.Builder(c, CALISMA).setSmallIcon(R.drawable.bildirim).setColor(RENK).setContentTitle("Çalışma saati").setContentIntent(ac())
            .setAutoCancel(true).setTimeoutAfter(3_600_000).setCategory(Notification.CATEGORY_REMINDER)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(c, R.drawable.bildirim), c.getString(R.string.baslat),
                    PendingIntent.getActivity(c, 6, Intent(c, AnaEkran::class.java).setAction(AnaEkran.BASLA).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE),
                ).build(),
            ).build(),
    )

    fun calismaKapat() = y.cancel(CALISMA_NO)

    fun molaBitti() = y.notify(
        UYARI_NO,
        Notification.Builder(c, uyariKanali).setSmallIcon(R.drawable.bildirim).setColor(RENK).setContentTitle("Mola bitti")
            .setContentIntent(ac()).setAutoCancel(true).setTimeoutAfter(120_000).build(),
    )

    fun derinHedef(sure: Long) = y.notify(
        UYARI_NO,
        Notification.Builder(c, uyariKanali).setSmallIcon(R.drawable.bildirim).setColor(RENK).setContentTitle("Hedef doldu: ${Metin.sure(sure)}")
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
        const val NOT_SURE = 4_000L
        private const val UYARI_NO = 2
        private const val OZET_NO = 3
        private const val CALISMA_NO = 4; private const val CALISMA = "calisma"
        private const val UYARI_ACIK = "uyariAcik"; private const val OZET = "ozet"
        private const val OLCUM = "olcum"; private const val UYARI = "uyari"
        private const val RENK = 0xFF88A84A.toInt()
    }
}

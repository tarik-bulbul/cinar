package com.tarikbulbul.horoz

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.tarikbulbul.horoz.cekirdek.Alarm
import java.time.Instant
import java.time.ZonedDateTime

/** Sıradaki alarmı sisteme kurar. Hep yalnızca en yakın olan kuruludur. */
object Kurucu {
    const val CAL = "com.tarikbulbul.horoz.CAL"
    const val BEKLEYEN = "com.tarikbulbul.horoz.BEKLEYEN"
    const val NOBET = "com.tarikbulbul.horoz.NOBET"
    const val UYANIGIM = "com.tarikbulbul.horoz.UYANIGIM"

    private fun am(c: Context) = c.getSystemService(AlarmManager::class.java)

    fun niyet(c: Context, eylem: String, no: Int, ek: Int = 0): PendingIntent = PendingIntent.getBroadcast(
        c, no, Intent(c, Alici::class.java).setAction(eylem).putExtra("id", ek).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun tamVakit(c: Context) = Build.VERSION.SDK_INT !in 31..32 || am(c).canScheduleExactAlarms()

    fun saatKur(c: Context, an: Long, n: PendingIntent) {
        if (tamVakit(c)) {
            val ac = PendingIntent.getActivity(c, 9, Intent(c, AnaEkran::class.java), PendingIntent.FLAG_IMMUTABLE)
            am(c).setAlarmClock(AlarmManager.AlarmClockInfo(an, ac), n)
        } else {
            am(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, an, n)
        }
    }

    fun kur(c: Context) {
        Merkez.gecmisAtlamalariTemizle(c)
        val e = Alarm.enYakin(Depo.alarmlar(c), ZonedDateTime.now())
        if (e == null) {
            am(c).cancel(niyet(c, CAL, 1))
            Depo.kuruluYaz(c, 0, -1)
        } else {
            val an = e.second.toInstant().toEpochMilli()
            saatKur(c, an, niyet(c, CAL, 1, e.first.id))
            Depo.kuruluYaz(c, an, e.first.id)
            Log.i(Merkez.IZ, "kuruldu ${Instant.ofEpochMilli(an)}")
        }
        val b = Depo.bekleyen(c)
        if (b == null) am(c).cancel(niyet(c, BEKLEYEN, 2)) else saatKur(c, b.first, niyet(c, BEKLEYEN, 2))
    }

    /** Zil çalarken uygulama durdurulursa bir dakika sonra kaldığı yerden devam ettirir. */
    fun nobet(c: Context, sonra: Long = 60_000) {
        val an = System.currentTimeMillis() + sonra
        if (tamVakit(c)) am(c).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, an, niyet(c, NOBET, 3))
        else am(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, an, niyet(c, NOBET, 3))
    }

    fun nobetBirak(c: Context) = am(c).cancel(niyet(c, NOBET, 3))
}

class Alici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val simdi = System.currentTimeMillis()
        Log.i(Merkez.IZ, "olay ${i.action}")
        when (i.action) {
            Kurucu.CAL -> {
                val a = Depo.alarmlar(c).find { it.id == i.getIntExtra("id", -1) }
                if (a != null && a.gunler == 0) Depo.alarmlariYaz(c, Depo.alarmlar(c).map { if (it.id == a.id) it.copy(acik = false) else it })
                Merkez.degisti.value++
                val o = Merkez.geriYukle(c)
                if (a != null && (o == null || o.deneme || o.yoklama)) Merkez.cal(c, Oturum(a, simdi))
                Kurucu.kur(c)
            }
            Kurucu.BEKLEYEN -> {
                val b = Depo.bekleyen(c)
                if (b != null && Merkez.geriYukle(c) == null) Merkez.cal(c, b.second.copy(basladi = simdi)) else Depo.bekleyenYaz(c, 0, null)
                Kurucu.kur(c)
            }
            Kurucu.NOBET -> if (Merkez.geriYukle(c) != null) c.startForegroundService(Intent(c, CalmaServisi::class.java))
            Kurucu.UYANIGIM -> if (Merkez.geriYukle(c)?.yoklama == true) Merkez.bitir(c)
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED -> acildi(c, simdi)
            else -> {
                Kurucu.kur(c)
                if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED && Merkez.geriYukle(c) != null) Kurucu.nobet(c, 2_000)
            }
        }
    }

    /** Telefon açıldı: yarım kalan ya da kapalıyken kaçan alarm varsa çalar. */
    private fun acildi(c: Context, simdi: Long) {
        val o = Merkez.geriYukle(c)
        val (an, id) = Depo.kurulu(c)
        val b = Depo.bekleyen(c)
        if (o != null) {
            if (o.deneme || simdi - o.basladi > 90 * 60_000L) Merkez.kapat(c) else Kurucu.nobet(c, 3_000)
        } else if (an in simdi - 45 * 60_000L..simdi) {
            val a = Depo.alarmlar(c).find { it.id == id }
            Kurucu.kur(c)
            if (a != null) Kurucu.saatKur(c, simdi + 4_000, Kurucu.niyet(c, Kurucu.CAL, 4, a.id))
            return
        } else if (b != null && b.first < simdi - 45 * 60_000L) {
            Depo.bekleyenYaz(c, 0, null)
        }
        Kurucu.kur(c)
    }
}

package com.tarikbulbul.horoz

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.tarikbulbul.horoz.cekirdek.Alarm
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/** Zilin çalmasından kapanmasına kadar olan akış. */
object Merkez {
    const val IZ = "Horoz"

    val oturum = MutableStateFlow<Oturum?>(null)

    /** Ana ekran listesini yenilemek için. */
    val degisti = MutableStateFlow(0)

    /** Son dokunuş ya da hareket (elapsedRealtime). */
    @Volatile var ilgi = 0L

    /** Alarm ekranı şu an önde mi. */
    @Volatile var onde = false

    fun ilgilen() {
        ilgi = SystemClock.elapsedRealtime()
    }

    /** Uygulama kapanıp açıldıysa yarım kalan zili geri getirir. */
    fun geriYukle(c: Context): Oturum? = oturum.value ?: Depo.oturum(c)?.also { oturum.value = it }

    fun yaz(c: Context, o: Oturum?) {
        if (o == null || !o.sessiz) Depo.oturumYaz(c, o)
        oturum.value = o
    }

    fun cal(c: Context, o: Oturum) {
        Log.i(IZ, "çalıyor ${o.alarm.yazi} yoklama=${o.yoklama} deneme=${o.deneme}")
        Depo.bekleyenYaz(c, 0, null)
        ilgi = 0
        yaz(c, o)
        c.startForegroundService(Intent(c, CalmaServisi::class.java))
    }

    fun ilerle(c: Context) {
        val o = oturum.value ?: return
        ilgilen()
        Log.i(IZ, "adım ${o.sira + 1}: ${o.alarm.gorevler.getOrNull(o.sira + 1)?.gorev}")
        yaz(c, o.copy(sira = o.sira + 1))
    }

    /** Bütün görevler bitti. uyanik: selfieden ölçülen yüzde, yoksa -1. */
    fun bitir(c: Context, uyanik: Int = -1) {
        val o = oturum.value ?: return
        Log.i(IZ, "kapandı uyanik=$uyanik")
        if (!o.deneme && !o.yoklama) {
            Depo.sabahEkle(c, Sabah(o.basladi, ((System.currentTimeMillis() - o.basladi) / 1000).toInt().coerceAtLeast(0), uyanik))
            if (o.alarm.yokla > 0) Depo.bekleyenYaz(c, System.currentTimeMillis() + o.alarm.yokla * 60_000L, Oturum(o.alarm, 0, yoklama = true))
        }
        kapat(c)
    }

    fun ertele(c: Context) {
        val o = oturum.value ?: return
        Log.i(IZ, "ertelendi")
        if (!o.deneme) Depo.bekleyenYaz(c, System.currentTimeMillis() + 5 * 60_000L, Oturum(o.alarm, 0, ertelenen = o.ertelenen + 1))
        kapat(c)
    }

    fun kapat(c: Context) {
        yaz(c, null)
        c.stopService(Intent(c, CalmaServisi::class.java))
        Kurucu.nobetBirak(c)
        Kurucu.kur(c)
    }

    fun kaydet(c: Context, a: Alarm) {
        Depo.alarmlariYaz(c, Depo.alarmlar(c).filter { it.id != a.id } + a)
        Kurucu.kur(c)
        degisti.value++
    }

    fun sil(c: Context, id: Int) {
        Depo.alarmlariYaz(c, Depo.alarmlar(c).filter { it.id != id })
        Kurucu.kur(c)
        degisti.value++
    }

    fun gecmisAtlamalariTemizle(c: Context) {
        val b = LocalDate.now().toEpochDay()
        val l = Depo.alarmlar(c)
        if (l.any { it.atla in 0 until b }) Depo.alarmlariYaz(c, l.map { if (it.atla in 0 until b) it.copy(atla = -1) else it })
    }
}

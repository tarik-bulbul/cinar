package com.tarikbulbul.cinar

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import org.json.JSONObject
import kotlin.concurrent.thread
import kotlin.random.Random

/** Yalnızca deneme: iş parçacıklarını aynı anda zorlar. */
object Yuk {
    @Volatile var sur = false; @Volatile var yok = false; @Volatile var dal = false
    fun niyet(a: AnaEkran, n: String?) { when (n) { "YUK" -> basla(a); "SES" -> ses(); "YOK" -> yok = true; "VAR" -> yok = false; "DAL" -> dal = true; "DALMA" -> dal = false; "SURE" -> say("sure ${Merkez.derinSure / 1000} sn, durum ${Merkez.durum}, derinde ${Merkez.derinde}") } }
    private fun say(m: String) = Log.i("Cinar", "YUK $m")
    fun ipler() = Thread.getAllStackTraces().keys.groupingBy { it.name }.eachCount().filter { it.key in setOf("ortam", "olcum") }.toString()

    fun ses() = thread {
        say("once ${ipler()}")
        val n = 32000 * 7; val v = ShortArray(n) { (Math.sin(it / 12.0) * 3000).toInt().toShort() }
        val iz = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(32000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build()
        iz.write(v, 0, n); iz.play(); Thread.sleep(5500); say("baska ses calarken ${ipler()}"); Thread.sleep(2500); iz.release(); Thread.sleep(2500); say("sonra ${ipler()}")
    }

    fun basla(a: AnaEkran) {
        if (sur) return
        sur = true
        val ana = Handler(Looper.getMainLooper()); val k = a.Kopru()
        val hata = java.util.concurrent.atomic.AtomicInteger(); var enUzun = 0L; val sayac = java.util.concurrent.atomic.AtomicInteger()
        fun ip(ad: String, is_: (Random) -> Unit) = thread(name = ad) { val r = Random(ad.hashCode()); while (sur) try { is_(r); sayac.incrementAndGet() } catch (e: Throwable) { hata.incrementAndGet(); Log.e("Cinar", "YUK HATA $ad", e); Thread.sleep(200) } }
        ip("y-oku") { k.durum(); k.isler(); k.ayarlar(); k.alan(); if (it.nextInt(8) == 0) { k.gecmis(14); k.hafta() }; Thread.sleep(3) }
        ip("y-oku2") { k.durum(); k.derinHazirlik(); k.onizleme(); if (it.nextInt(40) == 0) k.egitim(); Thread.sleep(5) }
        ip("y-ayar") { k.ayarYaz(JSONObject().put("ortam", listOf("sessiz", "yagmur", "dere", "ugultu").random(it)).put("ortamDuzeyi", it.nextInt(10, 100)).put("duyarlilik", it.nextInt(3)).put("rahatsiz", it.nextBoolean()).put("yuzen", it.nextBoolean()).toString()); Thread.sleep(120) }
        ip("y-komut") {
            when (it.nextInt(16)) {
                0, 1, 2 -> k.derinBasla(listOf(0, 60, 120).random(it)); 3, 4 -> k.komut("derinBitir", 0); 5 -> k.komut("duraklat", 0); 6 -> k.komut("devam", 0); 7 -> k.komut("mola", 5); 8 -> k.komut("molaBitir", 0)
                9 -> k.komut("yanit", it.nextInt(3)); 10 -> k.komut("durdur", 0); 11, 12 -> k.komut("basla", 0); 13 -> k.komut("isSec", it.nextInt(1, 4)); 14 -> k.komut("atla", 0); else -> k.komut("alanOgren", 1)
            }
            Thread.sleep(it.nextLong(20, 900))
        }
        ip("y-uyg") { val p = listOf("com.google.android.contacts", "com.google.android.calendar", "com.google.android.deskclock").random(it); k.derinUygSec(p, it.nextBoolean()); Thread.sleep(30) }
        val o = OrtamSesi(a); for (i in 0..1) ip("y-ses$i") { if (it.nextInt(4) == 0) o.kapat() else o.ayarla(listOf("yagmur", "ugultu", "dere").random(it), it.nextFloat()); Thread.sleep(it.nextLong(5, 200)) }
        ip("y-ana") { val t = SystemClock.uptimeMillis(); val b = Object(); synchronized(b) { ana.post { synchronized(b) { b.notify() } }; b.wait(20_000) }; val g = SystemClock.uptimeMillis() - t; if (g > enUzun) enUzun = g; if (g > 700) say("ana iş parçacığı $g ms bekledi"); Thread.sleep(20) }
        thread {
            Thread.sleep(120_000); sur = false; o.son(); Thread.sleep(1500)
            k.komut("derinBitir", 0); Thread.sleep(300); k.komut("durdur", 0); Thread.sleep(6000)
            val d = Merkez.depo.dilimler(); val cakisan = d.zipWithNext().count { (x, y) -> y.b < x.s - 1500 }
            val dr = Merkez.depo.derinler(); val dc = dr.zipWithNext().count { (x, y) -> y.b < x.s }; val fazla = dr.count { it.masada > it.s - it.b + 1000 || it.odak > it.masada + 2000 }
            say("bitti: ${sayac.get()} çağrı, hata ${hata.get()}, ana en uzun $enUzun ms, durum ${Merkez.durum}, derinde ${Merkez.derinde}, dilim ${d.size} çakışan $cakisan, derin ${dr.size} çakışan $dc tutarsız $fazla, ipler ${ipler()}, sessiz ${Merkez.ayar.oku("sessizAcik")}")
        }
    }
}

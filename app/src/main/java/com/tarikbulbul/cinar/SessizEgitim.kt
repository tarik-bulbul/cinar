package com.tarikbulbul.cinar

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Serbest eğitim: kullanıcı çalışırken, hiçbir şey sormadan ve göstermeden süren eğitim. Neyin ne zaman eğitileceğini [Merkez] bilir; burası modun
 * açık olduğunu saklar, pili ve ölçümden artan işlemciyi izler, başlatılan eğitimi durdurur. Kilidi yoktur, Merkez'in kilidi altında kullanılır.
 */
internal class SessizEgitim(c: Context, private val ayar: Ayarlar) {
    /** Açıldığı an, 0: kapalı. Ayarlardadır: ölçüm durunca da uygulama kapanınca da açık kalır. */
    val basi: Long get() = ayar.oku(ACIK)?.toLongOrNull() ?: 0L
    val acik: Boolean get() = basi != 0L

    private val pil = c.getSystemService(BatteryManager::class.java)
    /** Tablet şarjda değil ve pili az: eğitim bekler, ölçüm ve kayıt sürer. */
    var pilDusuk = false; private set

    /** İki çekirdek kamerayla ölçüme kalır. */
    val enCok = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, 6)
    /** Şimdi kullanılabilecek iş parçacığı. */
    var iplik = enCok; private set
    private var bakis = 0L; private var artis = 0L

    /** Süren eğitimin durdurma isteği ve başladığı iş parçacığı sayısı. Her eğitim kendininkine bakar: verilen istek geri alınmaz. */
    private var istek = AtomicBoolean(); private var verilen = 0

    fun ac(t: Long) { ayar.sakla(ACIK, "$t"); bakis = 0L }
    fun kapat() { ayar.sakla(ACIK, null); durdur() }

    /** Saniyede bir. gecikme: bir göz karesinin işlenme süresi, ms; yüz ölçülmüyorsa 0. Uzarsa eğitim daha az iş parçacığıyla yeniden başlar. */
    fun izle(gecikme: Float) {
        val t = SystemClock.elapsedRealtime(); if (t < bakis) return
        bakis = t + BAKIS
        val yuzde = pil.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        pilDusuk = !pil.isCharging && yuzde in 0 until PIL_SINIR + if (pilDusuk) PIL_PAYI else 0
        if (gecikme > YAVAS) { iplik = maxOf(1, iplik / 2); artis = t + ARTIS }
        else if (gecikme < RAHAT && iplik < enCok && t >= artis) { iplik++; artis = t + ARTIS }
        if (iplik < verilen) durdur()
    }

    /** Yeni eğitimin durdurma isteği. Süren eğitim varken çağrılmaz. */
    fun basla(): () -> Boolean { val i = AtomicBoolean(); istek = i; verilen = iplik; return { i.get() } }
    fun durdur() { istek.set(true) }

    private companion object {
        const val ACIK = "serbestAcik"
        /** Şarjda değilken eğitimin durduğu pil yüzdesi. Sınırda açılıp kapanmasın diye biraz üstünde sürer. */
        const val PIL_SINIR = 30; const val PIL_PAYI = 3
        /** Servis bu gecikmenin üstünde kare hızını düşürür. */
        const val YAVAS = 90f; const val RAHAT = 70f
        /** Artış seyrektir: ara kaydı olmayan eğitim sık sık baştan başlamasın. */
        const val BAKIS = 20_000L; const val ARTIS = 10 * 60_000L
    }
}

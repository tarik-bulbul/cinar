package com.tarikbulbul.cinar

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** [Merkez.bostaTik]in gördüğü hâl. ENGEL: ölçüm sürüyor, veri aktarılıyor ya da "Kendini eğitme" kapalı. ARA: Seyir'in alıştırması birkaç dakika sonra sürecek. */
enum class BostaHal { ENGEL, YUKLENIYOR, SICAK, CALISIYOR, ARA, BITTI }

/** Boşta işin nasıl bittiği. Adları ayarlarda saklanır. TAMAM: bekleyen iş kalmadı, KESILDI: sistem durdurdu, SURE: güvenli süre doldu, ENGEL: ölçüm başladı ya da eğitim kapatıldı. */
enum class BostaSonuc { TAMAM, KESILDI, SURE, SICAK, ENGEL, HATA }

/**
 * Tablet şarjda ve boştayken bekleyen eğitimleri yapar. Ne zaman ne eğitileceğini [Merkez.bostaTik] bilir; burası yalnız süreyi, ısıyı ve durmayı yönetir.
 * Bildirim göstermez, kamerayı ve ön plan servisini açmaz.
 */
class BostaEgitim : JobService() {
    private var dur: CountDownLatch? = null

    override fun onStartJob(p: JobParameters): Boolean {
        // İstek her işin kendisinindir: bir öncekinin durdurması yenisini durdurmaz, yenisinin başlaması eskisini sürdürmez.
        val d = CountDownLatch(1); dur = d
        thread(name = "bosta") {
            val yeniden = try { calis(d) } catch (e: Throwable) { Log.e("Cinar", "boşta eğitim", e); d.countDown(); false }
            try { jobFinished(p, yeniden) } catch (e: Throwable) { Log.e("Cinar", "boşta eğitim bitişi", e) }
        }
        return true
    }

    /** Yalnız istek bırakılır, beklenmez. Eğitim birkaç saniye içinde ara kaydını yazıp durur. */
    override fun onStopJob(p: JobParameters): Boolean { dur?.countDown(); return true }

    /** Dönüş: iş yarım kaldı, erken sürdürülsün. */
    private fun calis(d: CountDownLatch): Boolean {
        val son = SystemClock.elapsedRealtime() + if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) SURE else SURE_ESKI
        val guc = getSystemService(PowerManager::class.java); val istendi = { d.count == 0L }
        var sonuc = BostaSonuc.HATA; var yukSon = 0L
        try {
            Merkez.kur(applicationContext)
            while (true) {
                if (istendi()) { sonuc = BostaSonuc.KESILDI; break }
                if (SystemClock.elapsedRealtime() >= son) { sonuc = BostaSonuc.SURE; break }
                val isindi = guc.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
                when (Merkez.bostaTik(isindi, istendi)) {
                    // Okunamayan dosya için tablet uyanık tutulmaz.
                    BostaHal.YUKLENIYOR -> { val t = SystemClock.elapsedRealtime(); if (yukSon == 0L) yukSon = t + YUKLEME; if (t >= yukSon) break }
                    BostaHal.ENGEL -> { sonuc = BostaSonuc.ENGEL; break }
                    // Isınan eğitim, ölçümdeki gibi ertelenmiş sayılsın diye istekten önce durması beklenir.
                    BostaHal.SICAK -> { sonuc = BostaSonuc.SICAK; val z = SystemClock.elapsedRealtime() + DURMA
                        while (Merkez.agirSuruyor && SystemClock.elapsedRealtime() < z && !d.await(1, TimeUnit.SECONDS)) Unit
                        break }
                    BostaHal.BITTI -> { if (!istendi()) { sonuc = BostaSonuc.TAMAM; break } }
                    else -> {}
                }
                d.await(ADIM, TimeUnit.SECONDS)
            }
        } finally {
            d.countDown()
            // Süreç, iş bitene dek açık kalır: eğitim ara kaydını bırakmadan bitirilmez. Ölçüm sürüyorsa bekleyen onun eğitimi olabilir.
            val z = SystemClock.elapsedRealtime() + DURMA
            while (sonuc != BostaSonuc.ENGEL && Merkez.agirSuruyor && SystemClock.elapsedRealtime() < z) Thread.sleep(500)
            Merkez.bostaBitti(sonuc)
        }
        return sonuc == BostaSonuc.SURE || sonuc == BostaSonuc.KESILDI
    }

    companion object {
        private const val IS = 4107
        private const val ARALIK = 3_600_000L
        /** Sistem işi Android 11'de 10, sonrasında 30 dakikada keser. Kalan pay, eğitimin durup ara kaydını yazması içindir. */
        private const val SURE = 25 * 60_000L
        private const val SURE_ESKI = 8 * 60_000L
        private const val DURMA = 75_000L
        private const val YUKLEME = 120_000L
        private const val ADIM = 2L

        /** Kurulu iş yeniden kurulmaz: yeniden kurmak süren işi durdururdu. */
        fun kur(c: Context) {
            try {
                val s = c.getSystemService(JobScheduler::class.java) ?: return
                if (s.getPendingJob(IS) != null) return
                // Boşta koşulu olan işe bekleme kuralı (setBackoffCriteria) verilemez.
                s.schedule(JobInfo.Builder(IS, ComponentName(c, BostaEgitim::class.java)).setPeriodic(ARALIK)
                    .setRequiresCharging(true).setRequiresDeviceIdle(true).setRequiresBatteryNotLow(true).setPersisted(true).build())
            } catch (e: Exception) { Log.e("Cinar", "boşta iş kurulamadı", e) }
        }
    }
}

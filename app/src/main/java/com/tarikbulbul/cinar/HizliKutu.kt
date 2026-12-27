package com.tarikbulbul.cinar

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.tarikbulbul.cinar.cekirdek.Durum

/** Hızlı ayarlar kutucuğu: başlat, ara ver, devam et. */
class HizliKutu : TileService() {
    override fun onStartListening() {
        Merkez.kur(this)
        val k = qsTile ?: return
        val (an, _, _) = Merkez.ozet()
        k.label = "Çınar"
        k.state = if (an.durum == Durum.BOSTA || an.durum == Durum.DURAKLATILDI) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        k.subtitle = if (Merkez.derinde) "Derin çalışma" else when (an.durum) {
            Durum.BOSTA -> "Başlat"
            Durum.DURAKLATILDI -> "Devam et"
            Durum.MASADA -> Metin.sure(an.seri)
            else -> "Ara ver"
        }
        k.updateTile()
    }

    override fun onClick() {
        Merkez.kur(this)
        if (Merkez.derinde) { uygulamayiAc(); return }
        when (Merkez.durum) {
            // Kamera servisi yalnızca uygulama ekrandayken başlayabilir.
            Durum.BOSTA -> uygulamayiAc()
            Durum.DURAKLATILDI -> startService(OlcumServisi.niyet(this, OlcumServisi.DEVAM))
            else -> startService(OlcumServisi.niyet(this, OlcumServisi.DURAKLAT))
        }
        // Komut serviste işlenir, kutucuk ardından yenilenir.
        Handler(Looper.getMainLooper()).postDelayed({ if (qsTile != null) onStartListening() }, 500)
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun uygulamayiAc() {
        val i = Intent(this, AnaEkran::class.java).setAction(AnaEkran.BASLA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 3, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}

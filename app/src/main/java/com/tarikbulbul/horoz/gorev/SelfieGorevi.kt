package com.tarikbulbul.horoz.gorev

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.Sensor
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ExperimentalCameraProviderConfiguration
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tarikbulbul.horoz.Merkez
import com.tarikbulbul.horoz.YuzOkuyucu
import com.tarikbulbul.horoz.cekirdek.Ifade
import com.tarikbulbul.horoz.cekirdek.Selfie
import com.tarikbulbul.horoz.cekirdek.SelfieSonucu
import com.tarikbulbul.horoz.cekirdek.YuzOlcumu
import com.tarikbulbul.horoz.ekran.Algila
import com.tarikbulbul.horoz.ekran.HorozCizim
import com.tarikbulbul.horoz.ekran.KalinDugme
import com.tarikbulbul.horoz.ekran.Renk
import com.tarikbulbul.horoz.ekran.YaziDugmesi
import com.tarikbulbul.horoz.ekran.Yuz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Horoz istenen yüzü kendisi de yapar. */
fun Ifade.horozYuzu(): Yuz = when (this) {
    Ifade.GULUMSE -> Yuz(gaga = 0.7f)
    Ifade.UZGUN -> Yuz(goz = 0.75f, gaga = 0f, kas = -1f, gozyasi = true)
    Ifade.KIZGIN -> Yuz(goz = 0.7f, gaga = 0.1f, kas = 1f)
    Ifade.SASIR -> Yuz(gaga = 0.75f, iri = 1.3f)
    Ifade.AGIZ -> Yuz(gaga = 1f)
    Ifade.YANA -> Yuz(egim = 24f)
}

/** bitti: ölçülen uyanıklık yüzdesi. */
@Composable
fun SelfieGorevi(adet: Int, bitti: (Int) -> Unit) {
    val c = LocalContext.current
    var izin by remember { mutableStateOf(c.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val iste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { izin = it }
    var soru by remember { mutableStateOf(false) }
    if (soru) {
        var kalan by remember { mutableIntStateOf(3) }
        androidx.compose.runtime.key(kalan) { MatematikGorevi(4) { if (--kalan == 0) bitti(-1) } }
        return
    }
    if (!izin) {
        LaunchedEffect(Unit) { iste.launch(Manifest.permission.CAMERA) }
        Kart {
            Text("Selfie için kamera izni gerekiyor", style = MaterialTheme.typography.titleLarge, color = Renk.murekkep, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            KalinDugme("İzin ver") { iste.launch(Manifest.permission.CAMERA) }
            YaziDugmesi("Üç soruyla kapat", renk = Renk.murekkepSoluk) { soru = true }
        }
        return
    }
    SelfieKamera(adet, bitti) { soru = true }
}

@Composable
private fun SelfieKamera(adet: Int, bitti: (Int) -> Unit, soruyaGec: () -> Unit) {
    val c = LocalContext.current
    val gorunum = LocalView.current
    val is_ = rememberCoroutineScope()
    // Durum listesi: sıra değişince ekrandaki istek de değişir.
    val istekler = remember { Ifade.entries.shuffled().toMutableStateList() }
    var k by remember { mutableIntStateOf(0) }
    val puanlar = remember { mutableListOf<Int>() }
    var okuyucu by remember { mutableStateOf<YuzOkuyucu?>(null) }
    var onizleme by remember { mutableStateOf<PreviewView?>(null) }
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    var sonuc by remember { mutableStateOf<Pair<SelfieSonucu, Int>?>(null) }
    var mesgul by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf(false) }
    var deneme by remember { mutableIntStateOf(0) }
    var buYuz by remember { mutableIntStateOf(0) }
    val basladi = remember { SystemClock.elapsedRealtime() }
    val ivme = remember { floatArrayOf(0f, 9.8f, 0f) }
    val istek = istekler[k % istekler.size]

    Algila(Sensor.TYPE_ACCELEROMETER) { v, _ ->
        // Cihaz yönünden ekran yönüne
        val (x, y) = when (gorunum.display?.rotation) {
            Surface.ROTATION_90 -> -v[1] to v[0]
            Surface.ROTATION_180 -> -v[0] to -v[1]
            Surface.ROTATION_270 -> v[1] to -v[0]
            else -> v[0] to v[1]
        }
        ivme[0] += 0.2f * (x - ivme[0]); ivme[1] += 0.2f * (y - ivme[1]); ivme[2] += 0.2f * (v[2] - ivme[2])
    }
    LaunchedEffect(Unit) {
        try {
            okuyucu = withContext(Dispatchers.Default) { YuzOkuyucu(c.applicationContext) }
        } catch (e: Throwable) {
            Log.e(Merkez.IZ, "yüz modeli", e)
            hata = true
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { okuyucu?.close() } }

    fun cek() {
        val o = okuyucu ?: return
        val p = onizleme ?: return
        if (mesgul) return
        mesgul = true
        sonuc = null
        Merkez.ilgilen()
        is_.launch {
            val kareler = ArrayList<Bitmap>()
            repeat(5) {
                p.bitmap?.let { b -> kareler += b }
                if (it == 2) foto = kareler.lastOrNull()
                delay(170)
            }
            val s = if (kareler.isEmpty()) SelfieSonucu.YUZ_YOK to 0 else withContext(Dispatchers.Default) {
                val l: List<YuzOlcumu?> = kareler.map { b -> o.oku(kucult(b), ivme.clone()) }
                Selfie.karar(l, istek, YuzOkuyucu.isik(kareler.last()))
            }
            Log.i(Merkez.IZ, "selfie $istek: $s")
            Merkez.ilgilen()
            deneme++
            sonuc = s
            if (s.first == SelfieSonucu.TAMAM) {
                puanlar += s.second
                delay(1300)
                if (k + 1 >= adet) {
                    bitti(puanlar.average().toInt())
                    return@launch
                }
                k++
                buYuz = 0
                sonuc = null
            } else {
                delay(1700)
                // Aynı yüz üç kez olmadıysa başka yüze geçilir.
                if (s.first == SelfieSonucu.IFADE && ++buYuz >= 3) {
                    istekler.add(istekler.removeAt(k % istekler.size))
                    buYuz = 0
                    sonuc = null
                }
            }
            foto = null
            mesgul = false
        }
    }

    Kart {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HorozCizim(Modifier.size(104.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFFBFE3F5)), istek.horozYuzu(), yakin = true)
            Spacer(Modifier.width(12.dp))
            Text(istek.istek, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, color = Renk.murekkep)
            if (adet > 1) Text("${minOf(k + 1, adet)}/$adet", style = MaterialTheme.typography.titleSmall, color = Renk.murekkepSoluk)
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.heightIn(max = 430.dp).aspectRatio(0.82f).clip(RoundedCornerShape(24.dp)).background(Renk.murekkep), contentAlignment = Alignment.Center) {
            Kamera { onizleme = it }
            foto?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            if (mesgul && sonuc == null) CircularProgressIndicator(color = Renk.gaga)
            sonuc?.takeIf { foto != null && (it.first == SelfieSonucu.TAMAM || it.first == SelfieSonucu.GOZ) }?.let { (s, p) ->
                Text(
                    "%$p uyanık", Modifier.align(Alignment.BottomCenter).padding(14.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (s == SelfieSonucu.TAMAM) Renk.gaga else Color.White).padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge, color = Renk.murekkep,
                )
            }
        }
        Text(
            when (sonuc?.first) {
                null -> if (hata) "Yüz modeli açılamadı" else ""
                SelfieSonucu.TAMAM -> "Oldu"
                SelfieSonucu.YUZ_YOK -> "Yüzünü göremedim. Kameraya bak."
                SelfieSonucu.KARANLIK -> "Çok karanlık. Işığı aç."
                SelfieSonucu.YATIYOR -> "Yatıyorsun. Doğrulup çek."
                SelfieSonucu.GOZ -> "Gözlerini iyice aç."
                SelfieSonucu.IFADE -> istek.ipucu
            },
            Modifier.padding(vertical = 8.dp).heightIn(min = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleSmall, color = Renk.murekkep, textAlign = TextAlign.Center,
        )
        KalinDugme("Selfie çek", Modifier.fillMaxWidth(), etkin = okuyucu != null && !mesgul) { cek() }
        if (hata || Selfie.soruyaGec(deneme, SystemClock.elapsedRealtime() - basladi)) YaziDugmesi("Üç soruyla kapat", renk = Renk.murekkepSoluk, bas = soruyaGec)
    }
}

private fun kucult(b: Bitmap): Bitmap {
    val o = 720f / maxOf(b.width, b.height)
    val k = if (o < 1f) Bitmap.createScaledBitmap(b, (b.width * o).toInt(), (b.height * o).toInt(), true) else b
    return if (k.config == Bitmap.Config.ARGB_8888) k else k.copy(Bitmap.Config.ARGB_8888, false)
}

private var kameraKuruldu = false

@androidx.annotation.OptIn(ExperimentalCameraProviderConfiguration::class)
@Composable
private fun Kamera(hazir: (PreviewView) -> Unit) {
    val sahip = LocalLifecycleOwner.current
    val c = LocalContext.current
    val p = remember {
        PreviewView(c).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    LaunchedEffect(Unit) {
        try {
            // Kilit hiç açılmamışken de çalışsın diye ayar elle verilir.
            if (!kameraKuruldu) {
                kameraKuruldu = true
                ProcessCameraProvider.configureInstance(Camera2Config.defaultConfig())
            }
            val s = ProcessCameraProvider.awaitInstance(c)
            val on = if (s.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            s.unbindAll()
            s.bindToLifecycle(sahip, on, Preview.Builder().build().also { it.surfaceProvider = p.surfaceProvider })
            hazir(p)
        } catch (e: Exception) {
            Log.e(Merkez.IZ, "kamera", e)
        }
    }
    AndroidView({ p }, Modifier.fillMaxSize())
}

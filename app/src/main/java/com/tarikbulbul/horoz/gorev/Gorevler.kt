package com.tarikbulbul.horoz.gorev

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tarikbulbul.horoz.Merkez
import com.tarikbulbul.horoz.cekirdek.AdimSayaci
import com.tarikbulbul.horoz.cekirdek.SallamaSayaci
import com.tarikbulbul.horoz.cekirdek.Zincir
import com.tarikbulbul.horoz.ekran.Algila
import com.tarikbulbul.horoz.ekran.HorozCizim
import com.tarikbulbul.horoz.ekran.Renk
import com.tarikbulbul.horoz.ekran.Yumurta
import com.tarikbulbul.horoz.ekran.Yuz
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun Kart(modifier: Modifier = Modifier, icerik: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier.widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Renk.kagit).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, content = icerik,
    )
}

// ---- Matematik ----

@Composable
fun MatematikGorevi(adim: Int, bitti: () -> Unit) {
    val z = remember { Zincir.uret(adim) }
    var k by remember { mutableIntStateOf(0) }
    var yazilan by remember { mutableStateOf("") }
    val sars = remember { Animatable(0f) }
    val is_ = rememberCoroutineScope()
    val t = LocalHapticFeedback.current
    val dolu by animateFloatAsState(k.toFloat(), tween(500), label = "dolu")

    fun tamam() {
        if (yazilan.toIntOrNull() == z[k].sonuc) {
            t.performHapticFeedback(HapticFeedbackType.Confirm)
            yazilan = ""
            k++
            if (k == z.size) is_.launch { delay(450); bitti() }
        } else {
            t.performHapticFeedback(HapticFeedbackType.Reject)
            yazilan = ""
            is_.launch { for (x in listOf(14f, -12f, 9f, -6f, 0f)) sars.animateTo(x, tween(55)) }
        }
    }

    Kart {
        Row(Modifier.fillMaxWidth()) {
            Canvas(Modifier.width(34.dp).height(50.dp * z.size)) {
                val s = 50.dp.toPx()
                val x = size.width / 2
                drawLine(Renk.kagitCizgi, Offset(x, s / 2), Offset(x, s * (z.size - 0.5f)), 6.dp.toPx())
                if (dolu > 0f) drawLine(Renk.gaga, Offset(x, s / 2), Offset(x, s / 2 + s * dolu.coerceAtMost(z.size - 1f)), 6.dp.toPx())
                for (i in z.indices) {
                    drawCircle(if (dolu > i - 0.05f) Renk.gaga else Renk.kagitCizgi, 11.dp.toPx(), Offset(x, s * (i + 0.5f)))
                    if (k > i) drawCircle(Renk.murekkep, 4.dp.toPx(), Offset(x, s * (i + 0.5f)))
                }
            }
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                z.forEachIndexed { i, h ->
                    Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
                        val simdi = i == k
                        Text(
                            when {
                                i < k -> "${h.metin} = ${h.sonuc}"
                                simdi -> h.metin
                                else -> h.ortulu
                            },
                            style = if (simdi) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall,
                            color = if (simdi) Renk.murekkep else Renk.murekkepSoluk, maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.offset { IntOffset(sars.value.dp.roundToPx(), 0) }.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFF3EAD6)).height(60.dp),
            contentAlignment = Alignment.Center,
        ) { Text(yazilan.ifEmpty { "?" }, style = MaterialTheme.typography.headlineMedium, color = if (yazilan.isEmpty()) Renk.murekkepSoluk else Renk.murekkep) }
        Spacer(Modifier.height(10.dp))
        for (sira in listOf("123", "456", "789", "<0>")) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in sira) {
                val ana = c == '>'
                Box(
                    Modifier.weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(16.dp)).background(if (ana) Renk.gaga else Color.White)
                        .clickable(enabled = k < z.size && (!ana || yazilan.isNotEmpty()), role = Role.Button) {
                            Merkez.ilgilen()
                            when (c) {
                                '<' -> yazilan = yazilan.dropLast(1)
                                '>' -> tamam()
                                else -> if (yazilan.length < 4) yazilan += c
                            }
                        }.semantics { if (c == '<') contentDescription = "Sil" },
                    contentAlignment = Alignment.Center,
                ) { Text(when (c) { '<' -> "⌫"; '>' -> "Tamam"; else -> c.toString() }, style = MaterialTheme.typography.titleLarge, color = Renk.murekkep) }
            }
        }
    }
}

// ---- Sallama ----

@Composable
fun SallaGorevi(hedef: Int, bitti: () -> Unit) {
    val s = remember { SallamaSayaci() }
    var n by remember { mutableIntStateOf(0) }
    val egim = remember { Animatable(0f) }
    val is_ = rememberCoroutineScope()
    val t = LocalHapticFeedback.current
    Algila(Sensor.TYPE_ACCELEROMETER) { v, ns ->
        if (n < hedef && s.besle(v[0], v[1], v[2], ns)) {
            n = s.sayi
            Merkez.ilgilen()
            is_.launch { egim.snapTo(if (n % 2 == 0) 13f else -13f); egim.animateTo(0f, spring(0.3f, 500f)) }
            if (n % 5 == 0) t.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
    LaunchedEffect(n >= hedef) { if (n >= hedef) { delay(1100); bitti() } }
    Kart {
        Text(if (n < hedef) "Yumurta çatlayana kadar salla" else "Günaydın civciv", style = MaterialTheme.typography.titleLarge, color = Renk.murekkep, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Yumurta(n / hedef.toFloat(), Modifier.size(210.dp).rotate(egim.value), Color(0xFFFFD99A))
        Spacer(Modifier.height(12.dp))
        Text("${(hedef - n).coerceAtLeast(0)}", style = MaterialTheme.typography.displayMedium, color = Renk.murekkep)
    }
}

// ---- Adım ----

@Composable
fun AdimGorevi(hedef: Int, bitti: () -> Unit) {
    val c = LocalContext.current
    val s = remember { AdimSayaci() }
    // Telefonun kendi adım algılayıcısı varsa o kullanılır, yoksa ivmeölçerden sayılır.
    val hazir = remember {
        (Build.VERSION.SDK_INT < 29 || c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED) &&
            c.getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
    }
    var n by remember { mutableIntStateOf(0) }
    if (hazir) Algila(Sensor.TYPE_STEP_DETECTOR, SensorManager.SENSOR_DELAY_FASTEST) { _, _ -> n++; Merkez.ilgilen() }
    else Algila(Sensor.TYPE_ACCELEROMETER) { v, ns -> if (s.besle(v[0], v[1], v[2], ns)) { n = s.sayi; Merkez.ilgilen() } }
    LaunchedEffect(n >= hedef) { if (n >= hedef) { delay(900); bitti() } }
    val sek by animateFloatAsState(if (n % 2 == 0) -5f else 5f, spring(0.4f, 300f), label = "sek")
    Kart {
        Text(if (n < hedef) "Kalk, biraz yürü" else "Tamamdır", style = MaterialTheme.typography.titleLarge, color = Renk.murekkep)
        Spacer(Modifier.height(16.dp))
        HorozCizim(Modifier.size(200.dp).rotate(sek), if (n < hedef) Yuz() else Yuz.MUTLU)
        Spacer(Modifier.height(12.dp))
        Text("${(hedef - n).coerceAtLeast(0)}", style = MaterialTheme.typography.displayMedium, color = Renk.murekkep)
    }
}

// ---- Hafıza ----

private val RENKLER = listOf(0xFFE4483F, 0xFFF7B32B, 0xFF2E9C8F, 0xFF4C6FBF, 0xFFE2703A, 0xFF8A6BC1, 0xFF63A94E, 0xFFD9679B, 0xFF3BA3C9).map { Color(it) }

@Composable
fun HafizaGorevi(tur: Int, bitti: () -> Unit) {
    var k by remember { mutableIntStateOf(0) }
    var deneme by remember { mutableIntStateOf(0) }
    var dizi by remember { mutableStateOf(listOf<Int>()) }
    var yanan by remember { mutableIntStateOf(-1) }
    var yanlis by remember { mutableIntStateOf(-1) }
    var sira by remember { mutableStateOf(false) }
    val basilan = remember { mutableStateListOf<Int>() }
    val is_ = rememberCoroutineScope()
    LaunchedEffect(k, deneme) {
        if (k >= tur) { delay(500); bitti(); return@LaunchedEffect }
        sira = false
        basilan.clear()
        var o = -1
        dizi = List(3 + k) { var x: Int; do x = Random.nextInt(9) while (x == o); o = x; x }
        delay(900)
        for (x in dizi) { yanan = x; delay(520); yanan = -1; delay(170) }
        sira = true
    }
    Kart {
        Text(if (k >= tur) "Tamamdır" else if (sira) "Şimdi sen" else "Sırayı izle", style = MaterialTheme.typography.titleLarge, color = Renk.murekkep)
        Text("${minOf(k + 1, tur)}/$tur", style = MaterialTheme.typography.titleSmall, color = Renk.murekkepSoluk)
        Spacer(Modifier.height(14.dp))
        Column(Modifier.widthIn(max = 330.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (y in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (x in 0..2) {
                    val i = y * 3 + x
                    val r by animateColorAsState(if (yanlis == i) Renk.murekkep else if (yanan == i) RENKLER[i] else RENKLER[i].copy(alpha = 0.28f), tween(90), label = "kare")
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(r)
                            .clickable(enabled = sira, role = Role.Button) {
                                Merkez.ilgilen()
                                basilan += i
                                if (dizi[basilan.size - 1] == i) {
                                    is_.launch { yanan = i; delay(160); if (yanan == i) yanan = -1 }
                                    if (basilan.size == dizi.size) { sira = false; is_.launch { delay(500); k++ } }
                                } else {
                                    sira = false
                                    is_.launch { yanlis = i; delay(700); yanlis = -1; deneme++ }
                                }
                            }.semantics { contentDescription = "kare ${i + 1}" + if (yanan == i) " yanıyor" else "" },
                    )
                }
            }
        }
    }
}

// ---- Sayı avı ----

@Composable
fun SiraGorevi(kenar: Int, bitti: () -> Unit) {
    val sayilar = remember { (1..kenar * kenar).shuffled() }
    var siradaki by remember { mutableIntStateOf(1) }
    var yanlis by remember { mutableIntStateOf(-1) }
    val is_ = rememberCoroutineScope()
    LaunchedEffect(siradaki > sayilar.size) { if (siradaki > sayilar.size) { delay(600); bitti() } }
    Kart {
        Text(if (siradaki <= sayilar.size) "Küçükten büyüğe dokun" else "Tamamdır", style = MaterialTheme.typography.titleLarge, color = Renk.murekkep)
        Spacer(Modifier.height(14.dp))
        Column(Modifier.widthIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (y in 0 until kenar) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (x in 0 until kenar) {
                    val n = sayilar[y * kenar + x]
                    val r by animateColorAsState(if (yanlis == n) Renk.ibik else if (n < siradaki) Renk.gaga else Color.White, label = "sayi")
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(r).clickable(role = Role.Button) {
                            Merkez.ilgilen()
                            if (n == siradaki) siradaki++
                            else if (n > siradaki) is_.launch { yanlis = n; delay(300); yanlis = -1 }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Text("$n", style = if (kenar > 4) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall, color = Renk.murekkep) }
                }
            }
        }
    }
}

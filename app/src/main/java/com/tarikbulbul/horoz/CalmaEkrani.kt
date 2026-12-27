package com.tarikbulbul.horoz

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tarikbulbul.horoz.cekirdek.Gorev
import com.tarikbulbul.horoz.ekran.Gokyuzu
import com.tarikbulbul.horoz.ekran.HorozCizim
import com.tarikbulbul.horoz.ekran.HorozTema
import com.tarikbulbul.horoz.ekran.KalinDugme
import com.tarikbulbul.horoz.ekran.Renk
import com.tarikbulbul.horoz.ekran.YaziDugmesi
import com.tarikbulbul.horoz.ekran.Yumurta
import com.tarikbulbul.horoz.ekran.Yuz
import com.tarikbulbul.horoz.gorev.AdimGorevi
import com.tarikbulbul.horoz.gorev.HafizaGorevi
import com.tarikbulbul.horoz.gorev.MatematikGorevi
import com.tarikbulbul.horoz.gorev.SallaGorevi
import com.tarikbulbul.horoz.gorev.SelfieGorevi
import com.tarikbulbul.horoz.gorev.SiraGorevi
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Kilit ekranının üstünde açılan alarm ekranı. */
class CalmaEkrani : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        super.onCreate(b)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Parlak ekran hem uyandırır hem selfiede yüzü aydınlatır.
        window.attributes = window.attributes.apply { screenBrightness = 1f }
        Merkez.geriYukle(this)
        if (Merkez.oturum.value == null) {
            finish()
            return
        }
        setContent { HorozTema { Akis { finish() } } }
    }

    override fun onResume() {
        super.onResume()
        Merkez.onde = true
    }

    override fun onPause() {
        Merkez.onde = false
        super.onPause()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if ((Merkez.oturum.value?.sira ?: -1) >= 0) Merkez.ilgilen()
    }

    /** Ses tuşları zili kısmasın. */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean =
        if (e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || e.keyCode == KeyEvent.KEYCODE_VOLUME_UP || e.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) true
        else super.dispatchKeyEvent(e)
}

@Composable
private fun Akis(kapan: () -> Unit) {
    val c = LocalContext.current
    val o by Merkez.oturum.collectAsState()
    var uyanik by remember { mutableIntStateOf(-1) }
    // Bitince oturum silinir; kapanış ekranı son durumu göstersin diye saklanır.
    var son by remember { mutableStateOf<Oturum?>(null) }
    var bitti by remember { mutableStateOf(false) }
    val s = o
    LaunchedEffect(s) {
        if (s != null) {
            son = s
            bitti = false
            if (s.sira < 0) uyanik = -1
            if (s.sira >= s.alarm.gorevler.size) {
                bitti = true
                Merkez.bitir(c, uyanik)
            }
        } else if (!bitti) kapan()
    }
    BackHandler { if (o?.deneme == true) Merkez.kapat(c) else if (o == null) kapan() }
    val g = son ?: s ?: return
    val n = g.alarm.gorevler.size
    val gun = when {
        bitti -> 1f
        g.yoklama -> 0.85f
        g.sira < 0 -> 0.16f
        g.gorev == Gorev.SELFIE -> 0.95f
        else -> 0.34f + 0.5f * g.sira / n.coerceAtLeast(1)
    }
    Box(Modifier.fillMaxSize()) {
        Gokyuzu(gun, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (g.sira >= 0 && n > 1) Row(Modifier.weight(1f).padding(vertical = 8.dp).semantics { contentDescription = "Görev ${minOf(g.sira + 1, n)}/$n" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until n) Yumurta(if (g.sira > i || bitti) 1f else 0f, Modifier.size(38.dp), parlak = i == g.sira)
                } else Spacer(Modifier.weight(1f))
                if (g.deneme && !bitti) YaziDugmesi("Denemeyi kapat", renk = if (gun > 0.8f) Renk.murekkep else Renk.ay) { Merkez.kapat(c) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    if (bitti) 100 else if (g.yoklama) -2 else g.sira, label = "durak",
                    transitionSpec = { fadeIn(tween(260, 90)) togetherWith fadeOut(tween(120)) }, contentAlignment = Alignment.Center,
                ) { d ->
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        when (d) {
                            100 -> Bitis(g, uyanik, kapan)
                            -2 -> Yoklama()
                            -1 -> Zil(g)
                            else -> g.alarm.gorevler.getOrNull(d)?.let { x ->
                                val ileri = { if (Merkez.oturum.value?.sira == d) Merkez.ilerle(c) }
                                when (x.gorev) {
                                    Gorev.MATEMATIK -> MatematikGorevi(3 + x.zorluk, ileri)
                                    Gorev.SALLA -> SallaGorevi(listOf(20, 40, 70)[x.zorluk], ileri)
                                    Gorev.SELFIE -> SelfieGorevi(1 + x.zorluk) { p -> uyanik = p; ileri() }
                                    Gorev.HAFIZA -> HafizaGorevi(2 + x.zorluk, ileri)
                                    Gorev.SIRA -> SiraGorevi(3 + x.zorluk, ileri)
                                    Gorev.ADIM -> AdimGorevi(listOf(15, 30, 60)[x.zorluk], ileri)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun saat(): String {
    var t by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { t = LocalTime.now(); delay(1000) } }
    return t.format(DateTimeFormatter.ofPattern("HH:mm"))
}

@Composable
private fun Zil(o: Oturum) {
    val c = LocalContext.current
    val d = rememberInfiniteTransition(label = "otus")
    val k by d.animateFloat(0f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "kanat")
    Text(saat(), style = MaterialTheme.typography.displayLarge, color = Renk.ay)
    if (o.alarm.etiket.isNotEmpty()) Text(o.alarm.etiket, style = MaterialTheme.typography.titleLarge, color = Renk.ay, textAlign = TextAlign.Center)
    Spacer(Modifier.height(20.dp))
    HorozCizim(Modifier.size(250.dp).offset(y = (-10 * k).dp).rotate((k - 0.5f) * 5f), Yuz.OTUS.copy(gaga = 0.35f + 0.65f * k), k)
    Spacer(Modifier.height(28.dp))
    val gorevVar = o.alarm.gorevler.isNotEmpty()
    KalinDugme(if (gorevVar) "Başla" else "Kapat", Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 16.dp)) { Merkez.ilerle(c) }
    val hak = o.alarm.erteleme - o.ertelenen
    if (hak > 0) YaziDugmesi("5 dakika ertele", renk = Renk.ay) { Merkez.ertele(c) }
}

@Composable
private fun Yoklama() {
    val c = LocalContext.current
    HorozCizim(Modifier.size(220.dp))
    Spacer(Modifier.height(12.dp))
    Text("Uyanık mısın?", style = MaterialTheme.typography.displaySmall, color = Renk.murekkep)
    Spacer(Modifier.height(24.dp))
    KalinDugme("Uyanığım", Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 16.dp)) { Merkez.yaz(c, Merkez.oturum.value?.copy(sira = 99)) }
}

@Composable
private fun Bitis(o: Oturum, uyanik: Int, kapan: () -> Unit) {
    LaunchedEffect(Unit) { delay(6000); kapan() }
    HorozCizim(Modifier.size(240.dp), Yuz.MUTLU)
    Spacer(Modifier.height(12.dp))
    Text("Günaydın", style = MaterialTheme.typography.displayMedium, color = Renk.murekkep)
    if (uyanik >= 0) Text("%$uyanik uyanık", style = MaterialTheme.typography.titleLarge, color = Renk.murekkep)
    if (!o.deneme && !o.yoklama && o.alarm.yokla > 0) Text("${o.alarm.yokla} dakika sonra bir daha soracağım", style = MaterialTheme.typography.titleSmall, color = Renk.murekkep)
    Spacer(Modifier.height(20.dp))
    KalinDugme("Kapat", Modifier.widthIn(min = 180.dp), bas = kapan)
}

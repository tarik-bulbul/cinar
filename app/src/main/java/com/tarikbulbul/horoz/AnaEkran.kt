package com.tarikbulbul.horoz

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tarikbulbul.horoz.cekirdek.Alarm
import com.tarikbulbul.horoz.ekran.Duzenle
import com.tarikbulbul.horoz.ekran.Gokyuzu
import com.tarikbulbul.horoz.ekran.HorozCizim
import com.tarikbulbul.horoz.ekran.HorozTema
import com.tarikbulbul.horoz.ekran.KalinDugme
import com.tarikbulbul.horoz.ekran.Renk
import com.tarikbulbul.horoz.ekran.Simge
import com.tarikbulbul.horoz.ekran.YaziDugmesi
import com.tarikbulbul.horoz.ekran.Yuz
import com.tarikbulbul.horoz.ekran.simge
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TR = Locale.forLanguageTag("tr")

class AnaEkran : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        super.onCreate(b)
        Kurucu.kur(this)
        setContent { HorozTema { Icerik() } }
    }

    override fun onResume() {
        super.onResume()
        if (Merkez.geriYukle(this) != null) startActivity(Intent(this, CalmaEkrani::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun Icerik() {
    val c = LocalContext.current
    var acik by remember { mutableStateOf<Alarm?>(null) }
    val surum by Merkez.degisti.collectAsState()
    var alarmlar by remember { mutableStateOf(Depo.alarmlar(c)) }
    LaunchedEffect(surum) { alarmlar = Depo.alarmlar(c) }
    AnimatedContent(acik, contentKey = { it != null }, label = "sayfa") { a ->
        if (a == null) Liste(alarmlar) { acik = it }
        else {
            BackHandler { acik = null }
            Duzenle(a, alarmlar.any { it.id == a.id }) { acik = null }
        }
    }
}

private fun isik(t: LocalTime): Float {
    val h = t.hour + t.minute / 60f
    return when {
        h < 5.5f || h >= 20f -> 0f
        h < 8f -> (h - 5.5f) / 2.5f
        h < 17.5f -> 1f
        else -> 1f - (h - 17.5f) / 2.5f
    }
}

@Composable
private fun Liste(alarmlar: List<Alarm>, ac: (Alarm) -> Unit) {
    val c = LocalContext.current
    var simdi by remember { mutableStateOf(ZonedDateTime.now()) }
    var yenile by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { simdi = ZonedDateTime.now(); delay(5_000) } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { yenile++; simdi = ZonedDateTime.now() }
    val eksik = remember(yenile, alarmlar) { Izinler.eksikler(c, alarmlar) }
    val sabahlar = remember(yenile, alarmlar) { Depo.sabahlar(c).takeLast(7).reversed() }
    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        yenile++
        if (!verildi) c.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + c.packageName)))
    }
    Box(Modifier.fillMaxSize().background(Renk.gece)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item { Bas(alarmlar, simdi) }
            if (eksik.isNotEmpty()) item {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp, 14.dp, 16.dp, 2.dp).clip(RoundedCornerShape(22.dp)).background(Renk.kagit).padding(16.dp, 12.dp, 8.dp, 8.dp)) {
                    Text("Eksik izinler", style = MaterialTheme.typography.titleMedium, color = Renk.murekkep)
                    for (e in eksik) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(e.ad, style = MaterialTheme.typography.titleSmall, color = Renk.murekkep)
                            Text(e.neden, style = MaterialTheme.typography.bodySmall, color = Renk.murekkepSoluk)
                        }
                        YaziDugmesi("İzin ver", Modifier.semantics { contentDescription = "İzin ver: ${e.ad}" }, Renk.ibik) {
                            if (e.izin != null) izinIste.launch(e.izin) else try {
                                c.startActivity(e.ayar)
                            } catch (_: Exception) {
                                c.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                            }
                        }
                    }
                }
            }
            items(alarmlar, { it.id }) { a -> AlarmKarti(a, simdi) { ac(a) } }
            if (sabahlar.isNotEmpty()) item {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(20.dp, 22.dp)) {
                    Text("Son sabahlar", style = MaterialTheme.typography.titleSmall, color = Renk.aySoluk)
                    for (s in sabahlar) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        val t = Instant.ofEpochMilli(s.an).atZone(ZoneId.systemDefault())
                        Text(t.format(DateTimeFormatter.ofPattern("d MMM, HH:mm", TR)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Renk.ay)
                        if (s.uyanik >= 0) Text("%${s.uyanik} uyanık", Modifier.padding(end = 16.dp), style = MaterialTheme.typography.bodyMedium, color = Renk.aySoluk)
                        Text(if (s.sure < 60) "${s.sure} sn" else "${(s.sure + 30) / 60} dk", style = MaterialTheme.typography.bodyMedium, color = Renk.ay)
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).widthIn(max = 608.dp).fillMaxWidth()) {
            KalinDugme("Yeni alarm", Modifier.fillMaxWidth()) { ac(Depo.taslak(c)) }
        }
    }
}

@Composable
private fun Bas(alarmlar: List<Alarm>, simdi: ZonedDateTime) {
    val g = isik(simdi.toLocalTime())
    val y = Alarm.enYakin(alarmlar, simdi)
    val renk = if (g > 0.8f) Renk.murekkep else Renk.ay
    Box(Modifier.fillMaxWidth().height(300.dp)) {
        Gokyuzu(g, Modifier.fillMaxSize())
        HorozCizim(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp).offset(y = (-16).dp).size(150.dp), if (g < 0.3f) Yuz.UYKU else Yuz())
        Column(Modifier.statusBarsPadding().padding(24.dp, 20.dp)) {
            if (y == null) Text("Kurulu alarm yok", style = MaterialTheme.typography.headlineMedium, color = renk)
            else {
                val gun = java.time.temporal.ChronoUnit.DAYS.between(simdi.toLocalDate(), y.second.toLocalDate())
                Text(
                    when (gun) { 0L -> "Bugün"; 1L -> "Yarın"; else -> y.second.format(DateTimeFormatter.ofPattern("EEEE", TR)).replaceFirstChar { it.titlecase(TR) } },
                    style = MaterialTheme.typography.titleMedium, color = renk,
                )
                Text(y.second.format(DateTimeFormatter.ofPattern("HH:mm")), style = MaterialTheme.typography.displayLarge, color = renk)
                Text(Alarm.kalan(simdi, y.second), style = MaterialTheme.typography.titleMedium, color = renk)
            }
        }
    }
}

@Composable
private fun AlarmKarti(a: Alarm, simdi: ZonedDateTime, ac: () -> Unit) {
    val c = LocalContext.current
    val bugun: LocalDate = simdi.toLocalDate()
    Column(
        Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 0.dp).clip(RoundedCornerShape(22.dp)).background(Renk.geceAcik)
            .clickable(onClickLabel = "Düzenle", onClick = ac).padding(18.dp, 12.dp, 14.dp, 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).alpha(if (a.acik) 1f else 0.5f)) {
                Text(a.yazi, style = MaterialTheme.typography.displaySmall, color = Renk.ay)
                Text(listOf(a.etiket, a.gunYazisi()).filter { it.isNotEmpty() }.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = Renk.aySoluk)
            }
            Switch(
                a.acik, { Merkez.kaydet(c, a.copy(acik = it, atla = -1)) }, Modifier.semantics { contentDescription = "${a.yazi} alarmı" },
                colors = SwitchDefaults.colors(checkedTrackColor = Renk.gaga, checkedThumbColor = Renk.murekkep, uncheckedTrackColor = Renk.gece, uncheckedThumbColor = Renk.aySoluk, uncheckedBorderColor = Renk.geceCizgi),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (s in a.gorevler) Simge(s.gorev.simge, s.gorev.ad, boy = 22.dp, renk = if (a.acik) Renk.gaga else Renk.aySoluk)
            if (a.gorevler.isEmpty()) Text("Görevsiz", style = MaterialTheme.typography.bodySmall, color = Renk.aySoluk)
            Spacer(Modifier.weight(1f))
            if (a.acik && a.gunler != 0) {
                if (a.atlaniyor(bugun)) YaziDugmesi(LocalDate.ofEpochDay(a.atla).format(DateTimeFormatter.ofPattern("d MMMM", TR)) + " atlanacak, geri al") { Merkez.kaydet(c, a.copy(atla = -1)) }
                else a.sonraki(simdi)?.let { s ->
                    YaziDugmesi(if (s.toLocalDate() == bugun) "Bugünü atla" else if (s.toLocalDate() == bugun.plusDays(1)) "Yarını atla" else "Sonrakini atla", renk = Renk.aySoluk) {
                        Merkez.kaydet(c, a.copy(atla = s.toLocalDate().toEpochDay()))
                    }
                }
            } else Spacer(Modifier.height(42.dp))
        }
    }
}

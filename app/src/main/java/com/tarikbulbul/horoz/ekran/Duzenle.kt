package com.tarikbulbul.horoz.ekran

import android.content.Intent
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tarikbulbul.horoz.CalmaEkrani
import com.tarikbulbul.horoz.Depo
import com.tarikbulbul.horoz.Merkez
import com.tarikbulbul.horoz.Oturum
import com.tarikbulbul.horoz.R
import com.tarikbulbul.horoz.Ses
import com.tarikbulbul.horoz.cekirdek.Alarm
import com.tarikbulbul.horoz.cekirdek.Gorev
import com.tarikbulbul.horoz.cekirdek.Secim
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

val Gorev.simge: Int
    get() = when (this) {
        Gorev.MATEMATIK -> R.drawable.i_matematik
        Gorev.SALLA -> R.drawable.i_salla
        Gorev.SELFIE -> R.drawable.i_selfie
        Gorev.HAFIZA -> R.drawable.i_hafiza
        Gorev.SIRA -> R.drawable.i_sira
        Gorev.ADIM -> R.drawable.i_adim
    }

@Composable
fun Duzenle(ilk: Alarm, var_: Boolean, kapan: () -> Unit) {
    val c = LocalContext.current
    var a by remember { mutableStateOf(ilk) }

    fun dene(x: Alarm, sessiz: Boolean) {
        val o = Oturum(x, System.currentTimeMillis(), deneme = true, sessiz = sessiz, sira = if (sessiz) 0 else -1)
        if (sessiz) Merkez.yaz(c, o) else Merkez.cal(c, o)
        c.startActivity(Intent(c, CalmaEkrani::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Column(Modifier.fillMaxSize().background(Renk.gece).statusBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SimgeDugmesi(R.drawable.i_geri, "Geri", bas = kapan)
            Spacer(Modifier.weight(1f))
            if (var_) SimgeDugmesi(R.drawable.i_sil, "Alarmı sil", renk = Renk.aySoluk) { Merkez.sil(c, a.id); kapan() }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 640.dp).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Tekerlek(24, a.saat, "Saat") { a = a.copy(saat = it) }
                Text(":", Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.displayMedium, color = Renk.ay)
                Tekerlek(60, a.dakika, "Dakika") { a = a.copy(dakika = it) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Alarm.GUN.forEachIndexed { i, g ->
                    val s = a.gunler shr i and 1 == 1
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(if (s) Renk.gaga else Renk.geceAcik)
                            .toggleable(s, role = Role.Checkbox) { a = a.copy(gunler = a.gunler xor (1 shl i)) },
                        contentAlignment = Alignment.Center,
                    ) { Text(g, style = MaterialTheme.typography.labelMedium, color = if (s) Renk.murekkep else Renk.aySoluk) }
                }
            }
            if (a.gunler == 0) Text("Bir kez çalar", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Renk.aySoluk)

            Baslik("Kapatmak için")
            for (g in Gorev.entries) GorevSatiri(g, a.gorevler, { a = a.copy(gorevler = it) }) { dene(a.copy(gorevler = listOf(it)), true) }

            Baslik("Ses")
            SesSecimi(a) { a = it }
            Anahtar("Yavaş yavaş yükselsin", a.yavas) { a = a.copy(yavas = it) }
            Anahtar("Titreşim", a.titresim) { a = a.copy(titresim = it) }

            Baslik("Sonra")
            Text("Kapattıktan sonra \"Uyanık mısın?\" diye sor", style = MaterialTheme.typography.bodyMedium, color = Renk.ay)
            CipSirasi(Modifier.padding(top = 8.dp)) { for (d in listOf(0, 5, 10, 15)) Cip(if (d == 0) "Sorma" else "$d dk", a.yokla == d, Modifier.weight(1f)) { a = a.copy(yokla = d) } }
            Text("Erteleme, 5 dakika", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.bodyMedium, color = Renk.ay)
            CipSirasi(Modifier.padding(top = 8.dp)) { for (d in 0..3) Cip(if (d == 0) "Kapalı" else "$d kez", a.erteleme == d, Modifier.weight(1f)) { a = a.copy(erteleme = d) } }

            Baslik("Etiket")
            BasicTextField(
                a.etiket, { a = a.copy(etiket = it.take(40)) }, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.geceAcik).padding(16.dp).semantics { contentDescription = "Etiket" },
                singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = Renk.ay), cursorBrush = SolidColor(Renk.gaga),
            )
            Spacer(Modifier.height(28.dp))
        }
        Row(Modifier.widthIn(max = 640.dp).fillMaxWidth().navigationBarsPadding().padding(16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KalinDugme("Dene", Modifier.weight(1f), Renk.geceCizgi, Renk.geceAcik, Renk.ay) { dene(a, false) }
            KalinDugme("Kaydet", Modifier.weight(1.6f)) {
                val y = a.copy(acik = true, atla = if (ilk.gunler == a.gunler) a.atla else -1)
                Merkez.kaydet(c, y)
                Depo.taslakYaz(c, y)
                y.sonraki(ZonedDateTime.now())?.let { android.widget.Toast.makeText(c, Alarm.kalan(ZonedDateTime.now(), it) + " çalacak", android.widget.Toast.LENGTH_SHORT).show() }
                kapan()
            }
        }
    }
}

@Composable
private fun Baslik(s: String) = Text(s, Modifier.padding(top = 30.dp, bottom = 10.dp), style = MaterialTheme.typography.titleLarge, color = Renk.ay)

@Composable
private fun GorevSatiri(g: Gorev, liste: List<Secim>, degis: (List<Secim>) -> Unit, dene: (Secim) -> Unit) {
    val i = liste.indexOfFirst { it.gorev == g }
    val s = liste.getOrNull(i)
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(Renk.geceAcik)) {
        Row(
            Modifier.fillMaxWidth().toggleable(s != null, role = Role.Checkbox) { degis(if (s != null) liste - s else liste + Secim(g, if (g == Gorev.SELFIE) 0 else 1)) }
                .heightIn(min = 60.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Simge(g.simge, null, renk = if (s != null) Renk.gaga else Renk.aySoluk)
            Text(g.ad, Modifier.weight(1f).padding(start = 14.dp), style = MaterialTheme.typography.titleMedium, color = Renk.ay)
            Box(Modifier.size(30.dp).clip(CircleShape).background(if (s != null) Renk.gaga else Renk.geceCizgi), contentAlignment = Alignment.Center) {
                if (s != null) Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = Renk.murekkep)
            }
        }
        AnimatedVisibility(s != null) {
            CipSirasi(Modifier.fillMaxWidth().padding(16.dp, 0.dp, 8.dp, 12.dp)) {
                g.secenek.forEachIndexed { z, ad -> Cip(ad, s?.zorluk == z, Modifier.weight(1f)) { s?.let { degis(liste.map { x -> if (x.gorev == g) x.copy(zorluk = z) else x }) } } }
                YaziDugmesi("Dene", Modifier.semantics { contentDescription = "${g.ad} dene" }) { s?.let(dene) }
            }
        }
    }
}

@Composable
private fun Anahtar(ad: String, acik: Boolean, degis: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(acik, role = Role.Switch, onValueChange = degis).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ad, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = Renk.ay)
        Switch(acik, null, colors = SwitchDefaults.colors(checkedTrackColor = Renk.gaga, checkedThumbColor = Renk.murekkep, uncheckedTrackColor = Renk.gece, uncheckedThumbColor = Renk.aySoluk, uncheckedBorderColor = Renk.geceCizgi))
    }
}

@Composable
private fun ColumnScope.SesSecimi(a: Alarm, degis: (Alarm) -> Unit) {
    val c = LocalContext.current
    val is_ = rememberCoroutineScope()
    var calar by remember { mutableStateOf<MediaPlayer?>(null) }
    fun sus() { calar?.release(); calar = null }
    fun dinlet(s: String, g: Int) {
        sus()
        val m = try { Ses.ac(c, s) } catch (_: Exception) { return }
        // Dinletirken telefonun şu anki alarm sesi değişmez, seçilen düzey oranlanır.
        m.setVolume(g / 100f, g / 100f)
        m.start()
        calar = m
        is_.launch { delay(4500); if (calar === m) sus() }
    }
    DisposableEffect(Unit) { onDispose { calar?.release() } }
    val sec = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        @Suppress("DEPRECATION")
        r.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.let { degis(a.copy(ses = it.toString())) }
    }
    val kendi = Ses.HAZIR.none { it.first == a.ses }
    CipSirasi { for ((k, ad) in Ses.HAZIR) Cip(ad, a.ses == k, Modifier.weight(1f)) { degis(a.copy(ses = k)); dinlet(k, a.seviye) } }
    CipSirasi(Modifier.padding(top = 8.dp)) {
        Cip(if (kendi) Ses.ad(c, a.ses) else "Telefondan seç", kendi, Modifier.weight(1f)) {
            sus()
            sec.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER).putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, if (kendi) Uri.parse(a.ses) else null),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Düzey", Modifier.width(64.dp), style = MaterialTheme.typography.bodyLarge, color = Renk.ay)
        Slider(
            a.seviye.toFloat(), { degis(a.copy(seviye = it.toInt())) }, Modifier.weight(1f).semantics { contentDescription = "Ses düzeyi" }, valueRange = 30f..100f,
            colors = SliderDefaults.colors(thumbColor = Renk.gaga, activeTrackColor = Renk.gaga, inactiveTrackColor = Renk.geceCizgi),
        )
        Text("%${a.seviye}", Modifier.width(56.dp).padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium, color = Renk.aySoluk)
    }
}

/** Parmakla çevrilen sayı tekerleği. */
@Composable
private fun Tekerlek(n: Int, deger: Int, ad: String, sec: (Int) -> Unit) {
    val boy = 62.dp
    val orta = 10_000 / n * n
    val d = rememberLazyListState(orta + deger - 1)
    val is_ = rememberCoroutineScope()
    val secili by remember { derivedStateOf { (d.firstVisibleItemIndex + (if (d.firstVisibleItemScrollOffset > (d.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 1) / 2) 2 else 1)) % n } }
    LaunchedEffect(d) { snapshotFlow { secili }.collect { sec(it) } }
    Box(Modifier.width(112.dp).height(boy * 3), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(boy).clip(RoundedCornerShape(20.dp)).background(Renk.geceAcik))
        LazyColumn(Modifier.fillMaxSize().semantics { contentDescription = "$ad ${"%02d".format(secili)}" }, d, PaddingValues(0.dp), flingBehavior = rememberSnapFlingBehavior(d), horizontalAlignment = Alignment.CenterHorizontally) {
            items(20_000) { i ->
                val s = i % n == secili
                Box(Modifier.fillMaxWidth().height(boy).clickable { is_.launch { d.animateScrollToItem((i - 1).coerceAtLeast(0)) } }, contentAlignment = Alignment.Center) {
                    Text("%02d".format(i % n), style = if (s) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineSmall, color = if (s) Renk.ay else Renk.geceCizgi)
                }
            }
        }
    }
}

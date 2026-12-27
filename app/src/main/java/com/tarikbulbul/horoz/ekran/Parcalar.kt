package com.tarikbulbul.horoz.ekran

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Alt kenarı kalın, basınca çöken düğme. */
@Composable
fun KalinDugme(
    yazi: String, modifier: Modifier = Modifier, renk: Color = Renk.gaga, golge: Color = Renk.gagaKoyu, yaziRengi: Color = Renk.murekkep,
    etkin: Boolean = true, bas: () -> Unit,
) {
    val e = remember { MutableInteractionSource() }
    val basili by e.collectIsPressedAsState()
    val s = RoundedCornerShape(20.dp)
    Box(
        modifier.alpha(if (etkin) 1f else 0.45f).clip(s).background(golge)
            .clickable(e, null, etkin, role = Role.Button, onClick = bas).padding(top = if (basili) 4.dp else 0.dp, bottom = if (basili) 1.dp else 5.dp),
    ) {
        Box(Modifier.matchParentSize().clip(s).background(renk))
        Text(
            yazi, Modifier.align(Alignment.Center).defaultMinSize(minHeight = 52.dp).padding(horizontal = 26.dp, vertical = 14.dp),
            style = MaterialTheme.typography.labelLarge, color = yaziRengi, textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun YaziDugmesi(yazi: String, modifier: Modifier = Modifier, renk: Color = Renk.gaga, bas: () -> Unit) {
    Text(
        yazi, modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = bas).padding(horizontal = 12.dp, vertical = 12.dp),
        style = MaterialTheme.typography.labelMedium, color = renk,
    )
}

@Composable
fun Cip(yazi: String, secili: Boolean, modifier: Modifier = Modifier, bas: () -> Unit) {
    val s = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(s).background(if (secili) Renk.gaga else Color.Transparent).border(1.5.dp, if (secili) Renk.gaga else Renk.geceCizgi, s)
            .selectable(secili, role = Role.RadioButton, onClick = bas).defaultMinSize(minHeight = 44.dp).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(yazi, style = MaterialTheme.typography.labelMedium, color = if (secili) Renk.murekkep else Renk.ay, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
fun CipSirasi(modifier: Modifier = Modifier, icerik: @Composable RowScope.() -> Unit) =
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = icerik)

@Composable
fun Simge(@DrawableRes no: Int, ad: String?, modifier: Modifier = Modifier, boy: Dp = 24.dp, renk: Color = Renk.ay) =
    Icon(painterResource(no), ad, modifier.size(boy), renk)

@Composable
fun SimgeDugmesi(@DrawableRes no: Int, ad: String, modifier: Modifier = Modifier, renk: Color = Renk.ay, bas: () -> Unit) {
    Box(modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = bas), contentAlignment = Alignment.Center) { Simge(no, ad, renk = renk) }
}

/** Doğru cevapta hafifçe zıplayan içerik. */
@Composable
fun Modifier.zipla(anahtar: Boolean): Modifier {
    val o by animateFloatAsState(if (anahtar) 1.08f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "zipla")
    return scale(o)
}

/** Bir algılayıcıyı ekrandayken dinler. */
@Composable
fun Algila(tur: Int, hiz: Int = SensorManager.SENSOR_DELAY_GAME, olay: (FloatArray, Long) -> Unit) {
    val c = LocalContext.current
    val o by rememberUpdatedState(olay)
    DisposableEffect(tur) {
        val y = c.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val d = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) = o(e.values, e.timestamp)
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        y.getDefaultSensor(tur)?.let { y.registerListener(d, it, hiz) }
        onDispose { y.unregisterListener(d) }
    }
}

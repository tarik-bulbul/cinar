package com.tarikbulbul.horoz.ekran

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tarikbulbul.horoz.R

object Renk {
    val gece = Color(0xFF131C36)
    val geceAcik = Color(0xFF1E2A4D)
    val geceCizgi = Color(0xFF33416B)
    val ay = Color(0xFFF4F1E6)
    val aySoluk = Color(0xFFB4BDD9)
    val gaga = Color(0xFFF7B32B)
    val gagaKoyu = Color(0xFFD98A17)
    val ibik = Color(0xFFE4483F)
    val tuy = Color(0xFFFFF7E8)
    val tuyGolge = Color(0xFFF1DDB8)
    val murekkep = Color(0xFF1B2440)
    val murekkepSoluk = Color(0xFF66708F)
    val kagit = Color(0xFFFFFBF2)
    val kagitCizgi = Color(0xFFEADFC8)
    val cimen = Color(0xFF2E9C8F)
}

@OptIn(ExperimentalTextApi::class)
private fun yazi(k: Int) = Font(R.font.fredoka, FontWeight(k), variationSettings = FontVariation.Settings(FontVariation.weight(k)))

val Fredoka = FontFamily(yazi(400), yazi(500), yazi(600))

@Composable
fun HorozTema(icerik: @Composable () -> Unit) {
    val t = TextStyle(fontFamily = Fredoka)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Renk.gaga, onPrimary = Renk.murekkep, primaryContainer = Renk.gaga, onPrimaryContainer = Renk.murekkep,
            secondary = Renk.cimen, onSecondary = Color.White, secondaryContainer = Renk.geceCizgi, onSecondaryContainer = Renk.ay,
            background = Renk.gece, onBackground = Renk.ay, surface = Renk.gece, onSurface = Renk.ay,
            surfaceVariant = Renk.geceAcik, onSurfaceVariant = Renk.aySoluk, surfaceContainer = Renk.geceAcik, surfaceContainerHigh = Renk.geceAcik,
            surfaceContainerHighest = Renk.geceCizgi, surfaceContainerLow = Renk.geceAcik, outline = Renk.geceCizgi, outlineVariant = Renk.geceCizgi,
            error = Color(0xFFFF8A80),
        ),
        typography = Typography(
            displayLarge = t.copy(fontSize = 84.sp, lineHeight = 88.sp, fontWeight = FontWeight.Medium),
            displayMedium = t.copy(fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.Medium),
            displaySmall = t.copy(fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium),
            headlineMedium = t.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Medium),
            headlineSmall = t.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium),
            titleLarge = t.copy(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium),
            titleMedium = t.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
            titleSmall = t.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
            bodyLarge = t.copy(fontSize = 17.sp, lineHeight = 24.sp),
            bodyMedium = t.copy(fontSize = 15.sp, lineHeight = 21.sp),
            bodySmall = t.copy(fontSize = 14.sp, lineHeight = 19.sp),
            labelLarge = t.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
            labelMedium = t.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
            labelSmall = t.copy(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
        ),
        content = icerik,
    )
}

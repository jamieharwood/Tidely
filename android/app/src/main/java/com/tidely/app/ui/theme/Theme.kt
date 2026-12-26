package com.tidely.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.tidely.app.R

val TidelyBg = Color(0xFF071018)
val TidelyBgElev = Color(0xFF0D1B27)
val TidelyBgElev2 = Color(0xFF122433)
val TidelyLine = Color(0xFF234056)
val TidelyText = Color(0xFFE8F1F5)
val TidelyMuted = Color(0xFF8AA4B3)
val TidelyAccent = Color(0xFF3EE0C5)
val TidelyAccent2 = Color(0xFF6EB6FF)
val TidelyHigh = Color(0xFFF0C36A)
val TidelyLow = Color(0xFF7EB6FF)
val TidelyDanger = Color(0xFFFF8B8B)
val TidelyNow = Color(0xFFFFF4D6)
val TidelyInput = Color(0xFF08141D)
val TidelyCardTop = Color(0xEB122433)
val TidelyCardBottom = Color(0xF50D1B27)

val Fraunces = FontFamily(
    Font(R.font.fraunces_semibold, FontWeight.SemiBold),
    Font(R.font.fraunces, FontWeight.Normal),
)

val SourceSans = FontFamily(
    Font(R.font.source_sans_3_regular, FontWeight.Normal),
    Font(R.font.source_sans_3_semibold, FontWeight.SemiBold),
)

private val TidelyScheme = darkColorScheme(
    primary = TidelyAccent,
    onPrimary = TidelyBg,
    secondary = TidelyAccent2,
    background = TidelyBg,
    surface = TidelyBgElev,
    onBackground = TidelyText,
    onSurface = TidelyText,
    error = TidelyDanger,
    outline = TidelyLine,
)

@Composable
fun TidelyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TidelyScheme,
        content = content,
    )
}

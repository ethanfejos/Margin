package app.margin.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFF6F1E7)
val Ink = Color(0xFF2B2620)
val Rust = Color(0xFF9A4A2F)
val Muted = Color(0xFF7A6F62)

private val Light = lightColorScheme(
    primary = Rust,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF1DDD2),
    onPrimaryContainer = Color(0xFF3B1408),
    secondary = Color(0xFF5E6B4E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E8D6),
    onSecondaryContainer = Color(0xFF1B2410),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEAE2D4),
    onSurfaceVariant = Muted,
    surfaceContainer = Color(0xFFEFE8DB),
    surfaceContainerHigh = Color(0xFFE9E1D2),
    surfaceContainerLow = Color(0xFFF2ECE1),
    outline = Color(0xFFCFC4B2),
    outlineVariant = Color(0xFFDDD3C3),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFE6A58C),
    onPrimary = Color(0xFF4A1A0B),
    primaryContainer = Color(0xFF6E3020),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFC3CCB0),
    onSecondary = Color(0xFF2D3622),
    secondaryContainer = Color(0xFF434D37),
    onSecondaryContainer = Color(0xFFDFE8CB),
    background = Color(0xFF1C1915),
    onBackground = Color(0xFFEDE5D8),
    surface = Color(0xFF1C1915),
    onSurface = Color(0xFFEDE5D8),
    surfaceVariant = Color(0xFF3A342C),
    onSurfaceVariant = Color(0xFFC2B7A6),
    surfaceContainer = Color(0xFF26221D),
    surfaceContainerHigh = Color(0xFF302B25),
    surfaceContainerLow = Color(0xFF221F1A),
    outline = Color(0xFF6B6257),
    outlineVariant = Color(0xFF4A433A),
)

private val base = Typography()

private val Type = Typography(
    displaySmall = base.displaySmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp),
)

/** Serif style for the reader's own words. */
val ThoughtStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 28.sp)

@Composable
fun MarginTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Type,
        content = content,
    )
}

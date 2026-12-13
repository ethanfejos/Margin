package app.margin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Forest-green night palette with a pale lime accent.
val Bg0 = Color(0xFF041A14)
val Bg1 = Color(0xFF0A2A1F)
val Glow = Color(0xFF3B7A55)
val Card = Color(0x10FFFFFF)
val CardBorder = Color(0x17FFFFFF)
val TextHi = Color(0xFFEEF1E8)
val TextMid = Color(0xFFA9B8AE)
val TextLo = Color(0xFF718679)
val Lime = Color(0xFFD7E6A3)
val OnLime = Color(0xFF10241A)
val Dot = Color(0xFF9BD8A6)
val Danger = Color(0xFFE8A598)

private val Scheme = darkColorScheme(
    primary = Lime,
    onPrimary = OnLime,
    primaryContainer = Color(0xFF2C4A33),
    onPrimaryContainer = Lime,
    secondary = Dot,
    onSecondary = OnLime,
    secondaryContainer = Color(0xFF1C3B2C),
    onSecondaryContainer = TextHi,
    tertiary = Lime,
    background = Bg0,
    onBackground = TextHi,
    surface = Color(0xFF0C281E),
    onSurface = TextHi,
    surfaceVariant = Color(0xFF173828),
    onSurfaceVariant = TextMid,
    surfaceContainerLowest = Bg0,
    surfaceContainerLow = Color(0xFF0B261C),
    surfaceContainer = Color(0xFF0F2D22),
    surfaceContainerHigh = Color(0xFF133427),
    surfaceContainerHighest = Color(0xFF173B2C),
    outline = Color(0x40FFFFFF),
    outlineVariant = Color(0x22FFFFFF),
    error = Danger,
    onError = OnLime,
)

private val Sans = FontFamily.SansSerif
private val base = Typography()

private val Type = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em),
    displayMedium = base.displayMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em),
    displaySmall = base.displaySmall.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em),
    headlineLarge = base.headlineLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
    headlineMedium = base.headlineMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
    headlineSmall = base.headlineSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
    titleLarge = base.titleLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em),
    titleMedium = base.titleMedium.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.14.em),
)

/** The reader's own words. */
val ThoughtStyle = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 24.sp, color = TextMid)

@Composable
fun MarginTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
}

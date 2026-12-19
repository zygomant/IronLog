package com.ironlog.app.ui.theme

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

val CobaltPrimary = Color(0xFF2E7CF6)
val CompletedGreen = Color(0xFF22C55E)
val CompletedGreenBgDark = Color(0x2622C55E)
val CompletedGreenBgLight = Color(0x1F16A34A)
val WarmupAmber = Color(0xFFF59E0B)
val DropSetViolet = Color(0xFF8B5CF6)
val FailureCrimson = Color(0xFFEF4444)

val SupersetPalette = listOf(
    Color(0xFF0EA5E9), // Суперсет A
    Color(0xFFF59E0B), // Суперсет B
    Color(0xFF8B5CF6), // Суперсет C
    Color(0xFFF43F5E), // Суперсет D
    Color(0xFF14B8A6)  // Суперсет E
)

private val DarkColors = darkColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    secondary = CompletedGreen,
    onSecondary = Color(0xFF062010),
    background = Color(0xFF0B0D11),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF14181F),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E2430),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF27303F),
    error = FailureCrimson
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    secondary = Color(0xFF16A34A),
    onSecondary = Color.White,
    background = Color(0xFFF4F6F9),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE9EEF5),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFD8E0EC),
    error = Color(0xFFDC2626)
)

private val IronLogTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun IronLogTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = IronLogTypography,
        content = content
    )
}

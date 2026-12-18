package com.lumotv.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Lumo {
    val Bg = Color(0xFF0A0C13)
    val BgTop = Color(0xFF11162A)
    val Surface = Color(0xFF141929)
    val SurfaceHigh = Color(0xFF1C2338)
    val SurfaceSoft = Color(0xFF252E4A)
    val Stroke = Color(0xFF2B3452)
    val Accent = Color(0xFF26E6C3)
    val AccentDeep = Color(0xFF0E9E88)
    val AccentSoft = Color(0x2226E6C3)
    val Warn = Color(0xFFFFC14D)
    val Danger = Color(0xFFFF5C7A)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFFA8B1CE)
    val TextMuted = Color(0xFF6C7694)
    val OnAccent = Color(0xFF04201B)
    val Scrim = Color(0xCC05070C)
    val LiveRed = Color(0xFFFF4D6D)
}

private val LumoColorScheme = darkColorScheme(
    primary = Lumo.Accent,
    onPrimary = Lumo.OnAccent,
    secondary = Lumo.Warn,
    background = Lumo.Bg,
    onBackground = Lumo.TextPrimary,
    surface = Lumo.Surface,
    onSurface = Lumo.TextPrimary,
    surfaceVariant = Lumo.SurfaceHigh,
    onSurfaceVariant = Lumo.TextSecondary,
    error = Lumo.Danger
)

private val LumoTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Lumo.TextPrimary, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Lumo.TextPrimary),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Lumo.TextPrimary),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Lumo.TextPrimary),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Lumo.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, color = Lumo.TextPrimary),
    bodyMedium = TextStyle(fontSize = 14.sp, color = Lumo.TextSecondary),
    bodySmall = TextStyle(fontSize = 12.sp, color = Lumo.TextMuted),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Lumo.TextPrimary),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Lumo.TextSecondary),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Lumo.TextMuted)
)

@Composable
fun LumoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LumoColorScheme, typography = LumoTypography, content = content)
}

object Dimens {
    val SidebarWidth = 200.dp
    val ScreenPad = 28.dp
}
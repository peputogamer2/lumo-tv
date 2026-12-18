package com.lumotv.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Paleta de acento seleccionable por el usuario desde Ajustes. */
data class LumoPalette(
    val id: String,
    val label: String,
    val accent: Color,
    val accentDeep: Color,
    val onAccent: Color
)

object Lumo {
    val Bg = Color(0xFF0A0C13)
    val BgTop = Color(0xFF11162A)
    val Surface = Color(0xFF141929)
    val SurfaceHigh = Color(0xFF1C2338)
    val SurfaceSoft = Color(0xFF252E4A)
    val Stroke = Color(0xFF2B3452)
    val Warn = Color(0xFFFFC14D)
    val Danger = Color(0xFFFF5C7A)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFFA8B1CE)
    val TextMuted = Color(0xFF6C7694)
    val Scrim = Color(0xCC05070C)
    val LiveRed = Color(0xFFFF4D6D)

    val palettes: List<LumoPalette> = listOf(
        LumoPalette("menta", "Menta", Color(0xFF26E6C3), Color(0xFF0E9E88), Color(0xFF04201B)),
        LumoPalette("violeta", "Violeta", Color(0xFFA78BFA), Color(0xFF7C5CE6), Color(0xFF170D33)),
        LumoPalette("azul", "Azul", Color(0xFF4DA3FF), Color(0xFF1E6FD9), Color(0xFF041A33)),
        LumoPalette("naranja", "Naranja", Color(0xFFFF9F43), Color(0xFFD97706), Color(0xFF2A1600)),
        LumoPalette("rosa", "Rosa", Color(0xFFFF6FAE), Color(0xFFD94386), Color(0xFF2B0A1A)),
        LumoPalette("rojo", "Rojo", Color(0xFFFF5C6C), Color(0xFFC93145), Color(0xFF2A060C)),
        LumoPalette("verde", "Verde", Color(0xFF5BE37D), Color(0xFF2EA454), Color(0xFF07230F)),
        LumoPalette("dorado", "Dorado", Color(0xFFFFD166), Color(0xFFC99A2E), Color(0xFF2A1F00))
    )

    private var currentPalette by mutableStateOf(palettes.first())

    val Accent: Color get() = currentPalette.accent
    val AccentDeep: Color get() = currentPalette.accentDeep
    val AccentSoft: Color get() = currentPalette.accent.copy(alpha = 0.14f)
    val OnAccent: Color get() = currentPalette.onAccent

    val currentPaletteId: String get() = currentPalette.id

    fun applyPalette(id: String) {
        val normalized = id.trim().lowercase()
        val next = palettes.firstOrNull { it.id == normalized } ?: palettes.first()
        if (next != currentPalette) currentPalette = next
    }
}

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
    val colorScheme = darkColorScheme(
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
    MaterialTheme(colorScheme = colorScheme, typography = LumoTypography, content = content)
}

object Dimens {
    val SidebarWidth = 200.dp
    val ScreenPad = 28.dp
}

package com.lumotv.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.util.Locale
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
    val onAccent: Color,
    /** Color secundario que acompaña al acento en los fondos (aurora, ondas, etc.). */
    val glow: Color
)

/** Estilo de fondo de pantalla predeterminado. Todos se tiñen con la paleta de acento activa. */
enum class BackgroundStyle(val id: String, val label: String, val hint: String) {
    PLANO("plano", "Plano", "Fondo liso con el color de tus botones"),
    AURORA("aurora", "Aurora", "Resplandores suaves de dos colores"),
    TEXTURA("textura", "Textura", "Geometría mapuche sutil"),
    ONDAS("ondas", "Ondas", "Bandas curvas en degradado"),
    CORDILLERA("cordillera", "Cordillera", "Siluetas de montañas al atardecer"),
    ESTRELLAS("estrellas", "Estrellas", "Cielo nocturno estrellado"),
    TELAR("telar", "Telar", "Franjas tejidas estilo makuñ"),
    PRISMA("prisma", "Prisma", "Haces de luz en diagonal"),
    NEBULOSA("nebulosa", "Nebulosa", "Nubes de color difusas"),
    PUNTOS("puntos", "Puntos", "Trama de puntos que se desvanece"),
    LLUVIA("lluvia", "Lluvia del sur", "Gotas finas en diagonal"),
    IMAGEN("imagen", "Mi imagen", "Tu propia foto de fondo")
}

/** Colores oscuros derivados del acento para que toda la interfaz combine con los botones. */
private data class LumoDerived(
    val bg: Color,
    val bgTop: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceSoft: Color,
    val stroke: Color,
    val accentSoft: Color
)

private fun mix(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = 1f
    )
}

private fun deriveColors(p: LumoPalette): LumoDerived = LumoDerived(
    bg = mix(Color(0xFF07080D), p.accent, 0.045f),
    bgTop = mix(Color(0xFF0C1120), p.accent, 0.20f),
    surface = mix(Color(0xFF0E111B), p.accent, 0.055f),
    surfaceHigh = mix(Color(0xFF151A29), p.accent, 0.075f),
    surfaceSoft = mix(Color(0xFF1D2438), p.accent, 0.11f),
    stroke = mix(Color(0xFF28304A), p.accent, 0.19f),
    accentSoft = p.accent.copy(alpha = 0.14f)
)

object Lumo {
    private val base = deriveColors(LumoPalette("menta", "Menta", Color(0xFF26E6C3), Color(0xFF0E9E88), Color(0xFF04201B), Color(0xFF5B8CFF)))

    private var derived by mutableStateOf(base)
    val Bg: Color get() = derived.bg
    val BgTop: Color get() = derived.bgTop
    val Surface: Color get() = derived.surface
    val SurfaceHigh: Color get() = derived.surfaceHigh
    val SurfaceSoft: Color get() = derived.surfaceSoft
    val Stroke: Color get() = derived.stroke

    val Warn = Color(0xFFFFC14D)
    val Danger = Color(0xFFFF5C7A)
    val TextPrimary = Color(0xFFF4F7FF)
    val TextSecondary = Color(0xFFADB6D3)
    val TextMuted = Color(0xFF8B95B5)
    val Scrim = Color(0xCC05070C)
    val LiveRed = Color(0xFFFF4D6D)
    val SeriesBlue = Color(0xFF7AA7FF)

    val palettes: List<LumoPalette> = listOf(
        LumoPalette("menta", "Menta", Color(0xFF26E6C3), Color(0xFF0E9E88), Color(0xFF04201B), Color(0xFF5B8CFF)),
        LumoPalette("violeta", "Violeta", Color(0xFFA78BFA), Color(0xFF7C5CE6), Color(0xFF170D33), Color(0xFFFF6FAE)),
        LumoPalette("azul", "Azul", Color(0xFF4DA3FF), Color(0xFF1E6FD9), Color(0xFF041A33), Color(0xFF26E6C3)),
        LumoPalette("naranja", "Naranja", Color(0xFFFF9F43), Color(0xFFD97706), Color(0xFF2A1600), Color(0xFFFF5C7A)),
        LumoPalette("rosa", "Rosa", Color(0xFFFF6FAE), Color(0xFFD94386), Color(0xFF2B0A1A), Color(0xFFA78BFA)),
        LumoPalette("rojo", "Rojo", Color(0xFFFF5C6C), Color(0xFFC93145), Color(0xFF2A060C), Color(0xFFFF9F43)),
        LumoPalette("verde", "Verde", Color(0xFF5BE37D), Color(0xFF2EA454), Color(0xFF07230F), Color(0xFF26E6C3)),
        LumoPalette("dorado", "Dorado", Color(0xFFFFD166), Color(0xFFC99A2E), Color(0xFF2A1F00), Color(0xFFFF7A59)),
        LumoPalette("celeste", "Celeste", Color(0xFF7FD3FF), Color(0xFF3A9BD9), Color(0xFF04202E), Color(0xFFFFFFFF)),
        LumoPalette("turquesa", "Turquesa", Color(0xFF2DD4BF), Color(0xFF0F8F80), Color(0xFF03211D), Color(0xFFFFD166)),
        LumoPalette("lima", "Lima", Color(0xFFC6F05A), Color(0xFF86B21E), Color(0xFF1A2400), Color(0xFF2DD4BF)),
        LumoPalette("coral", "Coral", Color(0xFFFF8A73), Color(0xFFE0573F), Color(0xFF2B0D06), Color(0xFFFFD166)),
        LumoPalette("magenta", "Magenta", Color(0xFFE879F9), Color(0xFFB043C9), Color(0xFF26082E), Color(0xFF4DA3FF)),
        LumoPalette("plata", "Plata", Color(0xFFD6DCE6), Color(0xFF8E99AB), Color(0xFF12161D), Color(0xFF7FD3FF)),
        LumoPalette("vino", "Vino", Color(0xFFE05A7A), Color(0xFF9E2240), Color(0xFF26050D), Color(0xFFFFB86B)),
        LumoPalette("ambar", "Ámbar", Color(0xFFFFB547), Color(0xFFCC7A00), Color(0xFF2A1700), Color(0xFFFF6F61))
    )

    private var currentPalette by mutableStateOf(palettes.first())
    private var currentBackground by mutableStateOf(BackgroundStyle.PLANO)
    private var currentImagePath by mutableStateOf<String?>(null)

    val Accent: Color get() = currentPalette.accent
    val AccentDeep: Color get() = currentPalette.accentDeep
    val AccentSoft: Color get() = derived.accentSoft
    val OnAccent: Color get() = currentPalette.onAccent
    /** Color secundario del fondo (armoniza con el acento). */
    val Glow: Color get() = currentPalette.glow
    /** Fondo oscuro de acento, útil para degradados de tarjetas y resplandores. */
    val Deep: Color get() = currentPalette.accentDeep

    val currentPaletteId: String get() = currentPalette.id
    val backgroundStyle: BackgroundStyle get() = currentBackground
    val backgroundImagePath: String? get() = currentImagePath

    fun applyPalette(id: String) {
        val normalized = id.trim().lowercase(Locale.ROOT)
        val next = palettes.firstOrNull { it.id == normalized } ?: palettes.first()
        if (next != currentPalette) {
            currentPalette = next
            derived = deriveColors(next)
        }
    }

    fun applyBackground(id: String?, imagePath: String? = null) {
        val normalized = id?.trim()?.lowercase(Locale.ROOT)
        currentBackground = BackgroundStyle.entries.firstOrNull { it.id == normalized } ?: BackgroundStyle.PLANO
        currentImagePath = imagePath?.takeIf { it.isNotBlank() }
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
    bodySmall = TextStyle(fontSize = 13.sp, color = Lumo.TextMuted),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Lumo.TextPrimary),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Lumo.TextSecondary),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Lumo.TextMuted)
)

@Composable
fun LumoTheme(content: @Composable () -> Unit) {
    val paletteId = Lumo.currentPaletteId
    val accent = Lumo.Accent
    val onAccent = Lumo.OnAccent
    val warn = Lumo.Warn
    val bg = Lumo.Bg
    val textPrimary = Lumo.TextPrimary
    val surface = Lumo.Surface
    val surfaceHigh = Lumo.SurfaceHigh
    val textSecondary = Lumo.TextSecondary
    val danger = Lumo.Danger
    // El esquema de color solo se reconstruye cuando cambia la paleta activa.
    val colorScheme = remember(paletteId, accent, onAccent, warn, bg, textPrimary, surface, surfaceHigh, textSecondary, danger) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = warn,
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = textSecondary,
            error = danger
        )
    }
    MaterialTheme(colorScheme = colorScheme, typography = LumoTypography, content = content)
}

object Dimens {
    val SidebarWidth = 200.dp
    val ScreenPad = 28.dp
}

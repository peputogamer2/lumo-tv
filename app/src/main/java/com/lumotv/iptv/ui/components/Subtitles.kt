package com.lumotv.iptv.ui.components

import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.data.model.SubtitleColors
import com.lumotv.iptv.data.model.SubtitleFont
import com.lumotv.iptv.data.model.SubtitleStyle
import com.lumotv.iptv.data.model.cycle
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay

/** Subtítulo en imagen (PGS/DVB): posiciones y ancho en fracción de la pantalla (NaN = sin dato). */
data class BitmapCue(val bitmap: Bitmap, val x: Float, val y: Float, val width: Float)

const val SUBTITLE_SAMPLE = "Así se verán los subtítulos.\nPuedes cambiar todo con ◀ ▶."

private val fontCache = HashMap<SubtitleFont, FontFamily>()

fun subtitleFontFamily(font: SubtitleFont): FontFamily = fontCache.getOrPut(font) {
    when (font) {
        SubtitleFont.SISTEMA -> FontFamily.SansSerif
        SubtitleFont.CONDENSADA -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
        SubtitleFont.LIGERA -> FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))
        SubtitleFont.SERIF -> FontFamily.Serif
        SubtitleFont.MONO -> FontFamily.Monospace
        SubtitleFont.MANUSCRITA -> FontFamily(Typeface.create("casual", Typeface.NORMAL))
        SubtitleFont.CURSIVA -> FontFamily.Cursive
    }
}

/**
 * Dibuja los subtítulos con el estilo elegido, ocupando todo el espacio del padre.
 * [scale] reduce todo de forma proporcional (vista previa en miniatura).
 */
@Composable
fun SubtitleLayer(
    text: String,
    style: SubtitleStyle,
    modifier: Modifier = Modifier,
    bitmaps: List<BitmapCue> = emptyList(),
    scale: Float = 1f
) {
    if (text.isBlank() && bitmaps.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        for (cue in bitmaps) {
            val cueW = if (cue.width.isNaN() || cue.width <= 0f) w * 0.5f else w * cue.width
            val x = if (cue.x.isNaN()) (w - cueW) / 2 else w * cue.x
            val y = if (cue.y.isNaN()) h * 0.8f else h * cue.y
            Image(
                bitmap = remember(cue.bitmap) { cue.bitmap.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.offset(x = x, y = y).width(cueW)
            )
        }
        if (text.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = h * (style.bottomPct / 100f))
                    .offset(x = w * (style.offsetXPct / 100f))
                    // Al correrlo a un lado se angosta para no salirse de la pantalla.
                    .widthIn(max = w * (0.88f - 2f * kotlin.math.abs(style.offsetXPct) / 100f).coerceAtLeast(0.4f))
            ) {
                StyledSubtitleText(text, style, scale)
            }
        }
    }
}

@Composable
private fun StyledSubtitleText(text: String, style: SubtitleStyle, scale: Float) {
    val density = LocalDensity.current
    val fontSize = (27f * style.sizePct / 100f * scale).sp
    val family = subtitleFontFamily(style.font)
    val weight = if (style.bold) FontWeight.Bold else FontWeight.Normal
    val shadow = if (style.shadow) {
        val px = with(density) { (2.dp * scale).toPx() }
        Shadow(Color.Black.copy(alpha = 0.85f), Offset(px, px), blurRadius = px * 2.2f)
    } else null
    val base = TextStyle(
        fontSize = fontSize,
        lineHeight = fontSize * 1.18f,
        fontFamily = family,
        fontWeight = weight,
        textAlign = TextAlign.Center
    )
    val bg = if (style.background) Color(style.bgColor).copy(alpha = style.bgOpacity / 100f) else Color.Transparent
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp * scale))
            .background(bg)
            .padding(horizontal = 10.dp * scale, vertical = 3.dp * scale),
        contentAlignment = Alignment.Center
    ) {
        if (style.borderWidth > 0) {
            val strokePx = with(density) { (style.borderWidth.dp * 0.9f * scale).toPx() } * 2f
            Text(
                text,
                style = base.copy(
                    color = Color(style.borderColor),
                    drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round),
                    shadow = shadow
                )
            )
        }
        Text(
            text,
            style = base.copy(
                color = Color(style.textColor),
                shadow = if (style.borderWidth > 0) null else shadow
            )
        )
    }
}

private class SubtitleOption(
    val label: String,
    val value: String,
    val change: (SubtitleStyle, Int) -> SubtitleStyle,
    val swatch: Int? = null
)

private fun signedPct(v: Int, neg: String, pos: String) = when {
    v == 0 -> "Centrado"
    v < 0 -> "${-v} % a la $neg"
    else -> "$v % a la $pos"
}

private fun subtitleOptions(s: SubtitleStyle): List<SubtitleOption> = listOf(
    SubtitleOption("Tamaño", "${s.sizePct} %", { st, d -> st.copy(sizePct = st.sizePct + d * 10) }),
    SubtitleOption("Altura", if (s.bottomPct == 0) "Abajo del todo" else "${s.bottomPct} % desde abajo",
        { st, d -> st.copy(bottomPct = st.bottomPct + d * 2) }),
    SubtitleOption("Posición horizontal", signedPct(s.offsetXPct, "izquierda", "derecha"),
        { st, d -> st.copy(offsetXPct = st.offsetXPct + d * 2) }),
    SubtitleOption("Fuente", s.font.label, { st, d -> st.copy(font = st.font.cycle(d)) }),
    SubtitleOption("Negrita", if (s.bold) "Sí" else "No", { st, _ -> st.copy(bold = !st.bold) }),
    SubtitleOption("Color del texto", SubtitleColors.nameOf(s.textColor, SubtitleColors.text),
        { st, d -> st.copy(textColor = SubtitleColors.step(st.textColor, SubtitleColors.text, d)) }, s.textColor),
    SubtitleOption("Borde", if (s.borderWidth == 0) "Sin borde" else "Grosor ${s.borderWidth}",
        { st, d -> st.copy(borderWidth = st.borderWidth + d) }),
    SubtitleOption("Color del borde", SubtitleColors.nameOf(s.borderColor, SubtitleColors.dark),
        { st, d -> st.copy(borderColor = SubtitleColors.step(st.borderColor, SubtitleColors.dark, d)) }, s.borderColor),
    SubtitleOption("Sombra", if (s.shadow) "Sí" else "No", { st, _ -> st.copy(shadow = !st.shadow) }),
    SubtitleOption("Fondo", if (s.background) "Activado" else "Desactivado", { st, _ -> st.copy(background = !st.background) }),
    SubtitleOption("Color del fondo", SubtitleColors.nameOf(s.bgColor, SubtitleColors.dark),
        { st, d -> st.copy(bgColor = SubtitleColors.step(st.bgColor, SubtitleColors.dark, d), background = true) }, s.bgColor),
    SubtitleOption("Opacidad del fondo", "${s.bgOpacity} %",
        { st, d -> st.copy(bgOpacity = st.bgOpacity + d * 10, background = true) })
)

/**
 * Editor del estilo de subtítulos: lista de opciones a la izquierda (◀ ▶ cambian el valor,
 * OK avanza) y vista previa a la derecha con las mismas proporciones de la pantalla.
 * Atrás lo maneja quien lo muestra ([onClose] solo se usa en el botón "Listo").
 */
@Composable
fun SubtitleStyleEditor(
    style: SubtitleStyle,
    /** Valor guardado más reciente: con teclas repetidas rápidas no se pierden pasos. */
    current: () -> SubtitleStyle,
    onChange: (SubtitleStyle) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        repeat(6) {
            delay(110)
            if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }
    val options = subtitleOptions(style)
    val screenW = LocalConfiguration.current.screenWidthDp.toFloat().coerceAtLeast(1f)
    Row(
        modifier = modifier
            .fillMaxSize()
            .background(Lumo.Bg.copy(alpha = 0.9f))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Column(Modifier.width(400.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Estilo de subtítulos", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            }
            Text(
                "◀ ▶ cambiar · ▲ ▼ moverse · Atrás guardar y salir",
                style = MaterialTheme.typography.bodySmall,
                color = Lumo.TextMuted
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                item {
                    Row(
                        Modifier.padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvButton("Listo", onClose, primary = true)
                        TvButton("Valores por defecto", { onChange(SubtitleStyle()) }, primary = false)
                    }
                }
                items(options.size) { i ->
                    val opt = options[i]
                    OptionStepper(
                        label = opt.label,
                        value = opt.value,
                        swatch = opt.swatch,
                        focusRequester = if (i == 0) firstFocus else null,
                        onStep = { dir -> onChange(opt.change(current(), dir).normalized()) }
                    )
                }
            }
        }
        // Vista previa: misma proporción que la pantalla, todo escalado al ancho del cuadro.
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val boxW: Dp = maxWidth
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VISTA PREVIA", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3B5B7A), Color(0xFF8AA6B8), Color(0xFFD9C7A3), Color(0xFF6B4F3A))
                            )
                        )
                ) {
                    // Escena simple (cielo, sol, cerros) para juzgar contraste sobre zonas claras y oscuras.
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = boxW * 0.06f, end = boxW * 0.12f)
                            .size(boxW * 0.12f)
                            .clip(CircleShape)
                            .background(Color(0xFFFFF1C4))
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(boxW * 0.16f)
                            .background(Brush.verticalGradient(listOf(Color(0xFF2E3B2A), Color(0xFF121810))))
                    )
                    SubtitleLayer(SUBTITLE_SAMPLE, style, scale = boxW.value / screenW)
                }
                Text(
                    "Los cambios se guardan solos y valen para todas las películas y series.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Fila de ajuste para D-pad. Por defecto ◀ ▶ cambian el valor y OK avanza al siguiente.
 * Con [confirmToEdit], pasar por encima no cambia nada: OK entra a editar, ◀ ▶ cambian y
 * OK o Atrás confirman; ▲ ▼ también confirman y se mueven de fila (el valor se guarda al cambiar).
 */
@Composable
fun OptionStepper(
    label: String,
    value: String,
    swatch: Int? = null,
    focusRequester: FocusRequester? = null,
    confirmToEdit: Boolean = false,
    onStep: (Int) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    // Atrás/OK actúan al soltar en Android: se tragan también el KeyUp de la tecla que cerró la edición.
    var swallowUp by remember { mutableStateOf<Key?>(null) }
    FocusableSurface(
        onClick = { if (!confirmToEdit) onStep(1) },
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .onFocusChanged { if (!it.isFocused) editing = false }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp) {
                    if (swallowUp != null && ev.key == swallowUp) {
                        swallowUp = null
                        return@onPreviewKeyEvent true
                    }
                    if (confirmToEdit && (ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter)) {
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (!confirmToEdit) {
                    return@onPreviewKeyEvent when (ev.key) {
                        Key.DirectionLeft -> { onStep(-1); true }
                        Key.DirectionRight -> { onStep(1); true }
                        else -> false
                    }
                }
                val ok = ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter
                // Mantener OK apretado no debe entrar y salir de la edición una y otra vez.
                if (ok && ev.nativeKeyEvent.repeatCount > 0) return@onPreviewKeyEvent true
                if (!editing) {
                    if (ok) {
                        editing = true
                        swallowUp = ev.key
                        true
                    } else false
                } else when {
                    ev.key == Key.DirectionLeft -> { onStep(-1); true }
                    ev.key == Key.DirectionRight -> { onStep(1); true }
                    ok || ev.key == Key.Back || ev.key == Key.Escape -> {
                        editing = false
                        swallowUp = ev.key
                        true
                    }
                    // ▲ ▼ confirman y siguen de largo a la fila de arriba/abajo con el mismo toque.
                    ev.key == Key.DirectionUp || ev.key == Key.DirectionDown -> {
                        editing = false
                        false
                    }
                    else -> false
                }
            },
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.02f,
        background = Lumo.Surface,
        focusedBackground = if (editing) Lumo.Accent.copy(alpha = 0.22f) else Lumo.SurfaceHigh,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        val arrows = focused && (!confirmToEdit || editing)
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (focused) Lumo.TextPrimary else Lumo.TextSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (confirmToEdit && focused && !editing) {
                Text("OK para cambiar", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted)
            }
            if (arrows) Text("◀", style = MaterialTheme.typography.labelMedium, color = Lumo.Accent)
            if (swatch != null) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(swatch))
                        .border(1.dp, Lumo.TextMuted, CircleShape)
                )
            }
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                color = if (arrows) Lumo.Accent else Lumo.TextPrimary,
                maxLines = 1
            )
            if (arrows) Text("▶", style = MaterialTheme.typography.labelMedium, color = Lumo.Accent)
        }
    }
}

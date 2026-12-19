package com.lumotv.iptv.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import com.lumotv.iptv.data.model.ClockCorner
import com.lumotv.iptv.data.model.ClockSettings
import com.lumotv.iptv.data.model.ClockSize
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Margen del reloj al borde de la pantalla. */
val CLOCK_EDGE = 10.dp
/** Espacio entre la franja del reloj y el contenido. */
val CLOCK_GAP = 2.dp

private val esCL = Locale.forLanguageTag("es-CL")

fun clockTimeText(settings: ClockSettings, now: Long = System.currentTimeMillis()): String =
    SimpleDateFormat(if (settings.use24h) "HH:mm" else "h:mm", esCL).format(Date(now))

/** "AM" o "PM" para el formato de 12 horas (vacío en 24 horas). */
fun clockAmPmText(settings: ClockSettings, now: Long = System.currentTimeMillis()): String {
    if (settings.use24h) return ""
    val hour = java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY)
    return if (hour < 12) "AM" else "PM"
}

fun clockDateText(now: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("EEE d 'de' MMM", esCL).format(Date(now))
        .replace(".", "")
        .replaceFirstChar { it.titlecase(esCL) }

/**
 * Hora en una esquina con el mismo lenguaje visual de la app: una pastilla translúcida con
 * los colores de la superficie y el borde del tema, y la tipografía de Material del resto
 * de la interfaz (cada tamaño usa un estilo del tema, así escala igual que los textos).
 * La fecha va al lado, más tenue. Se actualiza al cambiar el minuto.
 */
@Composable
fun ClockBadge(
    visible: Boolean,
    settings: ClockSettings,
    modifier: Modifier = Modifier,
    /** Alto de la franja que ocupa (pastilla + margen), para que el contenido le haga espacio. */
    onHeight: (Dp) -> Unit = {}
) {
    val density = LocalDensity.current
    val alignment = when (settings.corner) {
        ClockCorner.TOP_RIGHT -> Alignment.TopEnd
        ClockCorner.TOP_LEFT -> Alignment.TopStart
        ClockCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
        ClockCorner.BOTTOM_LEFT -> Alignment.BottomStart
    }
    val top = settings.corner == ClockCorner.TOP_RIGHT || settings.corner == ClockCorner.TOP_LEFT
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(alignment)
                .padding(horizontal = 18.dp)
                .padding(top = if (top) CLOCK_EDGE else 0.dp, bottom = if (top) 0.dp else CLOCK_EDGE)
                .onSizeChanged { size -> onHeight(with(density) { size.height.toDp() } + CLOCK_EDGE) }
        ) {
            val now by produceState(System.currentTimeMillis()) {
                while (true) {
                    val t = System.currentTimeMillis()
                    value = t
                    delay(60_000L - (t % 60_000L) + 50L)
                }
            }
            val typo = MaterialTheme.typography
            val (timeStyle, dateStyle, padH, padV) = when (settings.size) {
                ClockSize.SMALL -> Quad(typo.labelLarge, typo.labelSmall, 10.dp, 4.dp)
                ClockSize.MEDIUM -> Quad(typo.titleMedium, typo.labelMedium, 13.dp, 6.dp)
                ClockSize.LARGE -> Quad(typo.headlineSmall, typo.titleSmall, 16.dp, 8.dp)
            }
            val shape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(Lumo.Surface.copy(alpha = 0.72f))
                    .border(1.dp, Lumo.Stroke.copy(alpha = 0.8f), shape)
                    .padding(horizontal = padH, vertical = padV),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        clockTimeText(settings, now),
                        style = timeStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = Lumo.TextPrimary,
                        maxLines = 1
                    )
                    val amPm = clockAmPmText(settings, now)
                    if (amPm.isNotEmpty()) {
                        Text(
                            amPm,
                            style = dateStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = Lumo.Accent,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }
                }
                if (settings.showDate) {
                    Box(
                        Modifier
                            .size(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Lumo.Accent)
                    )
                    Text(
                        clockDateText(now),
                        style = dateStyle,
                        color = Lumo.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

package com.lumotv.iptv.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.data.model.ClockCorner
import com.lumotv.iptv.data.model.ClockSettings
import com.lumotv.iptv.data.model.ClockSize
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val esCL = Locale.forLanguageTag("es-CL")

fun clockTimeText(settings: ClockSettings, now: Long = System.currentTimeMillis()): String =
    SimpleDateFormat(if (settings.use24h) "HH:mm" else "h:mm a", esCL).format(Date(now))

fun clockDateText(now: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("EEE d 'de' MMM", esCL).format(Date(now))
        .replace(".", "")
        .replaceFirstChar { it.titlecase(esCL) }

/**
 * Hora discreta en una esquina: texto liviano con sombra suave, sin recuadro, para que se
 * integre con el fondo. Se actualiza al cambiar el minuto.
 */
@Composable
fun ClockBadge(visible: Boolean, settings: ClockSettings, modifier: Modifier = Modifier) {
    val alignment = when (settings.corner) {
        ClockCorner.TOP_RIGHT -> Alignment.TopEnd
        ClockCorner.TOP_LEFT -> Alignment.TopStart
        ClockCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
        ClockCorner.BOTTOM_LEFT -> Alignment.BottomStart
    }
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(alignment).padding(horizontal = 26.dp, vertical = 18.dp)
        ) {
            val now by produceState(System.currentTimeMillis()) {
                while (true) {
                    val t = System.currentTimeMillis()
                    value = t
                    delay(60_000L - (t % 60_000L) + 50L)
                }
            }
            val size = when (settings.size) {
                ClockSize.SMALL -> 17.sp
                ClockSize.MEDIUM -> 23.sp
                ClockSize.LARGE -> 32.sp
            }
            val shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), blurRadius = 8f)
            val end = settings.corner == ClockCorner.TOP_RIGHT || settings.corner == ClockCorner.BOTTOM_RIGHT
            Column(horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
                Text(
                    clockTimeText(settings, now),
                    style = TextStyle(
                        fontSize = size,
                        fontWeight = FontWeight.SemiBold,
                        color = Lumo.TextPrimary.copy(alpha = 0.88f),
                        shadow = shadow,
                        letterSpacing = 0.5.sp
                    )
                )
                if (settings.showDate) {
                    Text(
                        clockDateText(now),
                        style = TextStyle(
                            fontSize = size * 0.5f,
                            color = Lumo.TextSecondary.copy(alpha = 0.85f),
                            shadow = shadow
                        )
                    )
                }
            }
        }
    }
}

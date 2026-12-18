package com.lumotv.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Overlay modal de sinopsis para TV (100% D-pad). Se muestra en su propia ventana (`Dialog`),
 * así el foco queda atrapado dentro del overlay (no se escapa al Sidebar/grilla de fondo) y
 * Atrás/Escape solo cierra el overlay.
 *
 * Altura: la tarjeta se limita al 92 % del alto disponible y el área de texto usa
 * `weight(1f, fill = false)`, de modo que con fuente normal o grande «Cerrar» siempre queda
 * visible en 540 dp y el texto largo se desplaza dentro de su área.
 *
 * Interacción:
 *  - Foco inicial en el panel de sinopsis (con reintentos hasta que la ventana del diálogo existe).
 *  - ▲▼ desplazan la sinopsis 96 dp por pulsación (`animateScrollBy`); RePág/AvPág avanzan una
 *    pantalla. Con sinopsis corta el scroll simplemente no se mueve (no hay efecto).
 *  - ◀▶ se consumen: nunca sacan el foco del panel ni del botón «Cerrar».
 *  - OK/Enter sobre el panel lleva el foco a «Cerrar» (no cierra por accidente); un segundo
 *    OK/Enter sobre «Cerrar» sí cierra. Tab también permite alternar entre panel y «Cerrar».
 *  - Con «Cerrar» enfocado, ▲▼ siguen desplazando el texto y Atrás/Escape cierran.
 *  - Atrás/Escape cierran desde cualquier punto.
 *  - La pista inferior es dinámica según el foco: «OK: ir a Cerrar» / «OK: cerrar» + «Atrás: volver».
 */
@Composable
fun SynopsisOverlay(
    title: String,
    plot: String,
    year: String = "",
    rating: String = "",
    onClose: () -> Unit
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val stepPx = with(LocalDensity.current) { 96.dp.toPx() }
    val panelFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }
    var panelFocused by remember { mutableStateOf(false) }
    var closeFocused by remember { mutableStateOf(false) }

    // Foco inicial en el panel de texto. Se reintenta porque la ventana del Dialog puede tardar
    // algunos cuadros en estar lista (sobre todo al abrirse desde el detalle de una serie).
    LaunchedEffect(Unit) {
        repeat(6) { attempt ->
            delay(if (attempt == 0) 120 else 80)
            if (runCatching { panelFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Lumo.Scrim)
                .onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (ev.key) {
                        Key.Back, Key.Escape -> {
                            onClose()
                            true
                        }
                        Key.DirectionUp -> {
                            scope.launch { scrollState.animateScrollBy(-stepPx) }
                            true
                        }
                        Key.DirectionDown -> {
                            scope.launch { scrollState.animateScrollBy(stepPx) }
                            true
                        }
                        Key.PageUp -> {
                            scope.launch { scrollState.animateScrollBy(-stepPx * 2.5f) }
                            true
                        }
                        Key.PageDown -> {
                            scope.launch { scrollState.animateScrollBy(stepPx * 2.5f) }
                            true
                        }
                        // El foco no escapa del panel/botón: ◀▶ quedan consumidas.
                        Key.DirectionLeft, Key.DirectionRight -> true
                        // OK/Enter en el panel mueve el foco a «Cerrar» (no cierra por accidente).
                        // Con «Cerrar» enfocado se devuelve false para que el botón reciba el click.
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                            if (panelFocused) {
                                runCatching { closeFocus.requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            // Tope de altura de la tarjeta (92 % del espacio útil): con fontScale alto el bloque
            // de título/meta/acción no empuja «Cerrar» fuera de pantalla; el texto se encoge y
            // se vuelve desplazable con D-pad.
            val cardMaxHeight = maxHeight * 0.92f
            Column(
                modifier = Modifier
                    .widthIn(max = 740.dp)
                    .fillMaxWidth()
                    .heightIn(max = cardMaxHeight)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Lumo.Surface)
                    .border(
                        width = 2.dp,
                        color = if (panelFocused) Lumo.Accent.copy(alpha = 0.65f) else Color.Transparent,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .focusRequester(panelFocus)
                    .onFocusChanged { panelFocused = it.isFocused }
                    .focusable()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Sinopsis",
                    style = MaterialTheme.typography.labelLarge,
                    color = Lumo.Accent,
                    maxLines = 1
                )
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Lumo.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (year.isNotBlank() || rating.isNotBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (year.isNotBlank()) InfoPill(year)
                        if (rating.isNotBlank()) InfoPill("★ ${rating.take(3)}", color = Lumo.Warn)
                    }
                }
                if (plot.isBlank()) {
                    Text(
                        "Esta lista no trae sinopsis para este título.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Lumo.TextMuted
                    )
                } else {
                    // weight(fill = false): con texto corto la tarjeta se ajusta al contenido;
                    // con texto largo toma el alto restante y el scroll D-pad recorre el resto.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(end = 6.dp)
                    ) {
                        Text(
                            plot,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Lumo.TextSecondary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (plot.isNotBlank()) {
                        Text(
                            text = if (panelFocused || !closeFocused) {
                                "OK: ir a Cerrar  ·  Atrás: volver"
                            } else {
                                "OK: cerrar  ·  Atrás: volver"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Lumo.TextMuted,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Box(modifier = Modifier.onFocusChanged { closeFocused = it.hasFocus }) {
                        TvButton(
                            text = "Cerrar",
                            onClick = onClose,
                            icon = Icons.Rounded.Close,
                            primary = true,
                            focusRequester = closeFocus
                        )
                    }
                }
            }
        }
    }
}

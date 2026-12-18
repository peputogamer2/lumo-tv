package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pantalla de bienvenida con las novedades de todas las versiones (la actual primero).
 * Se muestra al abrir la app después de instalar una versión nueva y también desde
 * Ajustes → "Ver novedades".
 *
 * Se espera que el llamador la envuelva en LumoTheme { LumoBackground { ... } }.
 * 100 % D-pad: el único foco es "Comenzar" (OK para entrar); arriba/abajo desplazan
 * la lista de novedades para poder leer todas las versiones. Atrás/Escape cierra.
 */
@Composable
fun WelcomeScreen(
    version: String = CURRENT_VERSION,
    onStart: () -> Unit
) {
    val startFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val scrollStepPx = with(density) { 90.dp.toPx() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { startFocus.requestFocus() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    // Escape o Atrás cierran la bienvenida igual que "Comenzar".
                    Key.Escape, Key.Back -> {
                        onStart()
                        true
                    }
                    // Arriba/abajo desplazan las novedades; el foco permanece en "Comenzar".
                    Key.DirectionUp -> {
                        scope.launch { listState.animateScrollBy(-scrollStepPx) }
                        true
                    }
                    Key.DirectionDown -> {
                        scope.launch { listState.animateScrollBy(scrollStepPx) }
                        true
                    }
                    else -> false
                }
            }
            .padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Novedades de Chanta IPTV", style = MaterialTheme.typography.headlineMedium)
            Text("Versión $version", style = MaterialTheme.typography.titleMedium, color = Lumo.Accent)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ReleaseNotes.versions, key = { it.version }) { note ->
                ReleaseCard(note = note, isCurrent = note.version == version)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Usa arriba/abajo en el control para leer todas las versiones. Chanta IPTV es solo un reproductor IPTV: tú agregas tus listas o cuentas.",
                style = MaterialTheme.typography.bodySmall,
                color = Lumo.TextMuted,
                modifier = Modifier.weight(1f)
            )
            TvButton(
                text = "Comenzar",
                onClick = onStart,
                focusRequester = startFocus
            )
        }
    }
}

/** Tarjeta informativa (no enfocable): solo muestra las novedades de una versión. */
@Composable
private fun ReleaseCard(note: ReleaseNote, isCurrent: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isCurrent) Lumo.SurfaceHigh else Lumo.Surface, shape)
            .border(
                width = if (isCurrent) 1.5.dp else 1.dp,
                color = if (isCurrent) Lumo.AccentDeep else Lumo.Stroke,
                shape = shape
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "v${note.version} · ${note.title}",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isCurrent) Lumo.TextPrimary else Lumo.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Lumo.AccentSoft)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Nueva", style = MaterialTheme.typography.labelLarge, color = Lumo.Accent)
                    }
                }
            }
            note.items.forEach { item ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium, color = Lumo.Accent)
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Lumo.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

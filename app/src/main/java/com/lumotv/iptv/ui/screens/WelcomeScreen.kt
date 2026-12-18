package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay

/**
 * Pantalla de bienvenida con las novedades de todas las versiones (la actual primero).
 * Se muestra al abrir la app después de instalar una versión nueva y también desde
 * Ajustes → "Ver novedades".
 *
 * Se espera que el llamador la envuelva en LumoTheme { LumoBackground { ... } }.
 * 100 % D-pad: el foco inicial queda en "Comenzar" (OK para entrar); arriba/abajo
 * recorre las tarjetas de versión, que son enfocables y hacen scroll automático.
 */
@Composable
fun WelcomeScreen(
    version: String = CURRENT_VERSION,
    onStart: () -> Unit
) {
    val startFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { startFocus.requestFocus() }
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Novedades de Lumo TV", style = MaterialTheme.typography.headlineMedium)
            Text("Versión $version", style = MaterialTheme.typography.titleMedium, color = Lumo.Accent)
        }
        LazyColumn(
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
                "Usa arriba/abajo en el control para leer todas las versiones. Lumo TV es solo un reproductor IPTV: tú agregas tus listas o cuentas.",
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

@Composable
private fun ReleaseCard(note: ReleaseNote, isCurrent: Boolean) {
    FocusableSurface(
        onClick = {},
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        focusedScale = 1.03f,
        background = if (isCurrent) Lumo.SurfaceHigh else Lumo.Surface,
        focusedBackground = if (isCurrent) Lumo.SurfaceSoft else Lumo.SurfaceHigh,
        borderColor = Lumo.Accent
    ) { focused ->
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
                    color = if (isCurrent || focused) Lumo.TextPrimary else Lumo.TextSecondary,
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

package com.lumotv.iptv.ui.screens

import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.data.WebPortal
import com.lumotv.iptv.ui.TextInputRequest
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.LumoBackground
import com.lumotv.iptv.ui.components.QrCode
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean

private val LETTER_ROWS: List<List<String>> = listOf(
    "qwertyuiop".map { it.toString() },
    "asdfghjklñ".map { it.toString() },
    "zxcvbnm-_.".map { it.toString() }
)

private val SYMBOL_ROWS: List<List<String>> = listOf(
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
    listOf(":", "/", ".", "-", "_", "?", "=", "&", "%", "#"),
    listOf("@", "+", "~", ",", ";", "!", "(", ")", "*", "\"")
)

/**
 * Teclado en pantalla para TV. Además levanta un mini portal web local para que el usuario
 * pueda pegar/escribir el texto desde su celular (mucho más cómodo para URLs largas).
 */
@Composable
fun TextInputScreen(
    request: TextInputRequest,
    onCancel: () -> Unit,
    onDone: (String) -> Unit
) {
    var text by remember(request) { mutableStateOf(request.initial) }
    var symbols by remember { mutableStateOf(false) }
    val doneFocus = remember { FocusRequester() }
    var portalUrl by remember { mutableStateOf<String?>(null) }
    // Un pedido se confirma una sola vez, venga de la TV o del celular (evita listas duplicadas).
    val finished = remember(request) { AtomicBoolean(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // El portal es compartido y sigue encendido entre campos: el celular ve cada nuevo pedido
    // (servidor → usuario → contraseña) sin recargar. Lo que llega del celular se confirma solo.
    DisposableEffect(request) {
        var disposed = false
        // Se captura el onDone de ESTE pedido: si la TV ya pasó al siguiente campo, lo que llegue
        // tarde del celular no debe terminar, por ejemplo, en el campo de contraseña.
        val done = onDone
        portalUrl = WebPortal.prompt(request.title, request.hint) { received ->
            mainHandler.post {
                if (!disposed && finished.compareAndSet(false, true)) {
                    text = received
                    done(received)
                }
            }
        }
        onDispose {
            disposed = true
            WebPortal.idle()
        }
    }

    LaunchedEffect(Unit) {
        delay(140)
        runCatching { doneFocus.requestFocus() }
    }
    BackHandler { onCancel() }

    LumoBackground {
        Column(
            Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { ev ->
                    // Escape equivale a Atrás: cancela el teclado sin alterar el resto de teclas.
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                        onCancel()
                        true
                    } else {
                        false
                    }
                }
                .padding(horizontal = 44.dp, vertical = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(request.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (request.hint.isNotBlank()) {
                        Text(request.hint, style = MaterialTheme.typography.bodyMedium, color = Lumo.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                portalUrl?.let { url ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Lumo.AccentSoft)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        QrCode(url, size = 64.dp)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(LumoIcons.Phone, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(18.dp))
                                Text("Escanea o abre en el celular:", style = MaterialTheme.typography.labelSmall, color = Lumo.TextSecondary)
                            }
                            Text(url, style = MaterialTheme.typography.titleMedium, color = Lumo.Accent)
                            Text("Deja la página abierta: se actualiza sola", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted)
                        }
                    }
                }
            }
            Spacer(Modifier.padding(top = 10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Lumo.Surface)
                    .border(2.dp, Lumo.Stroke, RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 13.dp)
            ) {
                val shown = when {
                    text.isEmpty() -> request.hint.ifBlank { "…" }
                    text.length > 140 -> "…" + text.takeLast(139)
                    else -> text
                }
                Text(
                    text = shown + "▏",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        color = if (text.isEmpty()) Lumo.TextMuted else Lumo.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.padding(top = 10.dp))
            val rows = if (symbols) SYMBOL_ROWS else LETTER_ROWS
            Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        row.forEach { key ->
                            KeyCap(label = key, modifier = Modifier.weight(1f).fillMaxHeight()) {
                                if (text.length < 1500) text += key
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    KeyCap(if (symbols) "ABC" else "123", Modifier.weight(1.2f).fillMaxHeight(), accent = true) { symbols = !symbols }
                    KeyCap("Espacio", Modifier.weight(4f).fillMaxHeight()) { if (text.length < 1500) text += " " }
                    KeyCap("Borrar", Modifier.weight(1.7f).fillMaxHeight(), icon = LumoIcons.Backspace) { text = text.dropLast(1) }
                    KeyCap("Limpiar", Modifier.weight(1.5f).fillMaxHeight()) { text = "" }
                    KeyCap(request.doneLabel, Modifier.weight(1.8f).fillMaxHeight(), primary = true, focusRequester = doneFocus) {
                        if (finished.compareAndSet(false, true)) onDone(text.trim())
                    }
                }
            }
            Spacer(Modifier.padding(top = 6.dp))
            Text("D-pad: moverse y pulsar OK  ·  Atrás: cancelar", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted)
        }
    }
}

@Composable
private fun KeyCap(
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    primary: Boolean = false,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.06f,
        background = when {
            primary -> Lumo.Accent
            accent -> Lumo.SurfaceSoft
            else -> Lumo.SurfaceHigh
        },
        focusedBackground = when {
            primary -> Lumo.Accent
            accent -> Lumo.AccentSoft
            else -> Lumo.SurfaceSoft
        },
        borderColor = if (primary) Color.White else Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (focused) Lumo.Accent else Lumo.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                if (label.isNotEmpty()) Spacer(Modifier.width(6.dp))
            }
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = when {
                        primary -> Lumo.OnAccent
                        focused -> Lumo.Accent
                        else -> Lumo.TextPrimary
                    },
                    maxLines = 1
                )
            }
        }
    }
}
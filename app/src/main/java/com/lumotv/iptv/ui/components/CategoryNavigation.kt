package com.lumotv.iptv.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** El foco permanece en la misma lista al cambiar el espacio disponible. */
internal class CategoryNavigation {
    var expanded by mutableStateOf(false)
    val mainEntry = FocusRequester()
    var lastRow: FocusRequester? = null
    var returning by mutableStateOf(false)

    fun enter(row: FocusRequester) {
        lastRow = row
        returning = false
        expanded = true
    }

    fun showMain() {
        returning = true
        expanded = false
    }

    fun reset() {
        lastRow = null
        returning = false
        expanded = false
    }
}

internal val LocalCategories = staticCompositionLocalOf<CategoryNavigation?> { null }

@Composable
internal fun CategoryColumn(content: @Composable ColumnScope.() -> Unit) {
    val nav = LocalCategories.current
    // Al salir (reproductor, detalle, otra sección) se olvida solo la fila enfocada: si la barra
    // lateral estaba oculta sigue así al volver; navegar desde la barra crea un estado nuevo.
    DisposableEffect(nav) { onDispose { nav?.lastRow = null } }
    // Dejar al menos dos tercios del ancho para la guía o las portadas en TV.
    val wide = (LocalConfiguration.current.screenWidthDp * 0.29f).coerceIn(224f, 292f).dp
    // Transición suave al ocultar/mostrar la barra principal.
    val width by animateDpAsState(
        targetValue = if (nav?.expanded == true) wide else 190.dp,
        animationSpec = tween(durationMillis = 220),
        label = "categoryWidth"
    )
    Column(
        modifier = Modifier.width(width).fillMaxHeight().padding(start = 10.dp),
        content = content
    )
}

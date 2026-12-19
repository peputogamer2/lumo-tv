package com.lumotv.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay

private val CatRowShape = RoundedCornerShape(11.dp)
private val CatHeartShape = RoundedCornerShape(10.dp)
private val InfoPillShape = RoundedCornerShape(7.dp)

@Composable
fun ErrorPane(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { retryFocus.requestFocus() }
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = Lumo.Danger, modifier = Modifier.size(40.dp))
            Text("No se pudo cargar", style = MaterialTheme.typography.titleLarge)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary)
            TvButton("Reintentar", onRetry, icon = Icons.Rounded.Warning, focusRequester = retryFocus)
        }
    }
}

/**
 * Fila de categoría/sección del panel lateral.
 * Si [favorite] y [onToggleFavorite] no son null, muestra a la derecha un corazón enfocable
 * (hermano del ítem principal, no anidado) para fijar o quitar la sección de favoritos.
 */
@Composable
fun CatRow(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    favorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null
) {
    val navigation = LocalCategories.current
    val fallback = remember { FocusRequester() }
    val rowFocus = focusRequester ?: fallback
    val isFavorite = favorite == true
    val showHeart = favorite != null && onToggleFavorite != null
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FocusableSurface(
            onClick = onClick,
            modifier = Modifier.weight(1f)
                .onFocusChanged { if (it.isFocused) navigation?.enter(rowFocus) }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft && navigation?.expanded == true) {
                        navigation.showMain()
                        true
                    } else false
                },
            shape = CatRowShape,
            focusedScale = 1.03f,
            background = if (selected) Lumo.AccentSoft else Color.Transparent,
            focusedBackground = if (selected) Lumo.AccentSoft else Lumo.SurfaceHigh,
            focusRequester = rowFocus
        ) { focused ->
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) Lumo.Accent else if (focused) Lumo.TextPrimary else Lumo.TextSecondary,
                    maxLines = if (focused) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Lumo.Accent else Lumo.TextMuted,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
        if (showHeart) {
            FocusableSurface(
                onClick = { onToggleFavorite?.invoke() },
                modifier = Modifier.size(32.dp),
                shape = CatHeartShape,
                focusedScale = 1.05f,
                background = if (isFavorite) Lumo.AccentSoft else Color.Transparent,
                focusedBackground = Lumo.SurfaceHigh,
                borderColor = Lumo.Accent
            ) { focused ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "Quitar $label de favoritos" else "Fijar $label en favoritos",
                        tint = when {
                            isFavorite -> Lumo.LiveRed
                            focused -> Lumo.Accent
                            else -> Lumo.TextMuted
                        },
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun InfoPill(text: String, modifier: Modifier = Modifier, color: Color = Lumo.TextSecondary) {
    Box(
        modifier = modifier
            .clip(InfoPillShape)
            .background(Lumo.SurfaceHigh)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

package com.lumotv.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay

/** Icono de carpeta local (material-icons-core no incluye Folder en este proyecto). */
val FolderGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "Folder",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(10f, 4f)
            horizontalLineTo(4f)
            curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
            lineTo(2f, 18f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(22f, 8f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineToRelative(-8f)
            lineToRelative(-2f, -2f)
            close()
        }
    }.build()
}

fun folderCountText(count: Int): String = when (count) {
    0 -> "0 elementos"
    1 -> "1 elemento"
    else -> "$count elementos"
}

/**
 * Tarjeta compacta para abrir una carpeta (sin corazón: el corazón es un botón hermano
 * enfocable, ver [FolderHeartButton], para no anidar focos).
 */
@Composable
fun FolderQuickCard(
    folder: Folder,
    favorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    subtitle: String? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        focusedScale = 1.04f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FolderGlyph,
                    contentDescription = null,
                    tint = if (focused) Lumo.OnAccent else Lumo.Accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle ?: folderCountText(folder.count),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (focused) Lumo.TextSecondary else Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (favorite) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "Carpeta favorita",
                    tint = Lumo.LiveRed,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/** Corazón enfocable hermano para marcar/quitar una carpeta de favoritos. */
@Composable
fun FolderHeartButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.size(40.dp),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.05f,
        background = if (isFavorite) Lumo.AccentSoft else Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Quitar carpeta de favoritos" else "Marcar carpeta como favorita",
                tint = when {
                    isFavorite -> Lumo.LiveRed
                    focused -> Lumo.Accent
                    else -> Lumo.TextMuted
                },
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Selector reusable de carpetas para guardar un canal/película/serie. Overlay modal en su
 * propia ventana (`Dialog`): el foco queda atrapado y no se escapa al Sidebar/fondo.
 * No agrega `BackHandler`: Atrás/Escape se resuelven con [onDismiss] (y el llamador puede
 * además cubrir Atrás con su propio `BackHandler`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderPickerOverlay(
    channel: Channel,
    folders: List<Folder>,
    onToggleFolder: (String) -> Unit,
    onCreateFolder: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstFolderFocus = remember { FocusRequester() }
    val newFolderFocus = remember { FocusRequester() }

    // Foco inicial en la primera carpeta (o en "Nueva carpeta" si no hay), con reintentos
    // porque la ventana del Dialog puede tardar algunos cuadros en estar lista.
    LaunchedEffect(Unit) {
        val target = if (folders.isNotEmpty()) firstFolderFocus else newFolderFocus
        repeat(6) {
            delay(110)
            if (runCatching { target.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Lumo.Scrim)
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
                .padding(horizontal = 24.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Lumo.Surface)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Guardar en carpetas",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    channel.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Lumo.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (folders.isEmpty()) {
                    Text(
                        "Aún no tienes carpetas. Crea una para guardar este contenido.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(folders, key = { _, f -> f.id }) { index, folder ->
                            PickerFolderRow(
                                folder = folder,
                                added = channel.id in folder.itemIds,
                                onClick = { onToggleFolder(folder.id) },
                                focusRequester = if (index == 0) firstFolderFocus else null
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                // Pista en su propia línea y botones con wrap (FlowRow): caben a fontScale 2.0.
                Text(
                    "OK: agregar o quitar",
                    style = MaterialTheme.typography.labelSmall,
                    color = Lumo.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvButton(
                        text = "Nueva carpeta",
                        onClick = onCreateFolder,
                        icon = Icons.Rounded.Add,
                        primary = false,
                        focusRequester = newFolderFocus
                    )
                    TvButton(
                        text = "Cerrar",
                        onClick = onDismiss,
                        primary = true
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerFolderRow(
    folder: Folder,
    added: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.02f,
        background = if (added) Lumo.AccentSoft else Lumo.SurfaceHigh,
        focusedBackground = if (added) Lumo.AccentSoft else Lumo.SurfaceSoft,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (focused || added) Lumo.Accent else Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FolderGlyph,
                    contentDescription = null,
                    tint = if (focused || added) Lumo.OnAccent else Lumo.Accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    folderCountText(folder.count),
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1
                )
            }
            if (added) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Lumo.Accent.copy(alpha = 0.20f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        "Agregada ✓",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.Accent,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    "Agregar",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focused) Lumo.Accent else Lumo.TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

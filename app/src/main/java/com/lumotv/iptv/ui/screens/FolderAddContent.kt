package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.data.model.FolderRules
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.ui.FolderDetailUiState
import com.lumotv.iptv.ui.FoldersUiState
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.FolderGlyph
import com.lumotv.iptv.ui.components.FolderHeartButton
import com.lumotv.iptv.ui.components.FolderQuickCard
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.components.folderCountText
import com.lumotv.iptv.ui.components.kindIcon
import com.lumotv.iptv.ui.components.kindLabel
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// Panel «Añadir contenido» de una carpeta: buscador y filas de resultados.

@Composable
internal fun AddContentOverlay(
    folder: Folder,
    catalog: Catalog?,
    state: AddContentState,
    onAskQuery: () -> Unit,
    onToggleItem: (Channel) -> Unit,
    onDismiss: () -> Unit
) {
    val query = state.query
    val results by produceState<List<SearchGroup>?>(
        initialValue = if (query.isBlank()) emptyList() else null,
        query,
        catalog
    ) {
        if (query.isBlank()) {
            value = emptyList()
            return@produceState
        }
        value = null
        value = withContext(Dispatchers.Default) {
            SearchEngine.search(catalog?.channels.orEmpty(), query, null)
        }
    }
    val searchFocus = remember { FocusRequester() }
    val firstResultFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        val target = if (query.isNotBlank()) firstResultFocus else searchFocus
        repeat(6) {
            delay(110)
            if (runCatching { target.requestFocus() }.isSuccess) return@LaunchedEffect
            if (target === firstResultFocus && query.isNotBlank()) {
                // Si aún no hay resultados compuestos, enfoca la búsqueda como respaldo.
                if (runCatching { searchFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            }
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
            modifier = Modifier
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
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Lumo.Surface)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Añadir contenido", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        Text(
                            "Carpeta: ${folder.name} · ${folderCountText(folder.count)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (query.isNotBlank()) {
                        TvButton(
                            text = "Limpiar",
                            onClick = { state.query = "" },
                            icon = Icons.Rounded.Clear,
                            primary = false
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FocusableSurface(
                        onClick = onAskQuery,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        background = Lumo.SurfaceHigh,
                        focusedBackground = Lumo.SurfaceSoft,
                        focusedScale = 1.02f,
                        focusRequester = searchFocus
                    ) { _ ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(17.dp))
                            Text(
                                query.ifBlank { "Buscar canales, películas o series…" },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Editar", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 250.dp)) {
                    when {
                        query.isBlank() -> Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Escribe para buscar canales, películas o series.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Lumo.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "OK en un resultado lo agrega o lo quita de la carpeta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Lumo.TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                        results == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Spinner(size = 26.dp)
                        }
                        results.orEmpty().isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "Sin resultados para “$query”.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Lumo.TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            val groups = results.orEmpty()
                            groups.forEachIndexed { groupIndex, group ->
                                item(key = "add-hdr-${group.kind.name}") {
                                    Text(
                                        when (group.kind) {
                                            MediaKind.LIVE -> "Canales"
                                            MediaKind.MOVIE -> "Películas"
                                            MediaKind.SERIES -> "Series"
                                            MediaKind.EPISODE -> "Episodios"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Lumo.Accent,
                                        maxLines = 1,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                itemsIndexed(
                                    items = group.items,
                                    key = { _, ch -> "${group.kind.name}:${ch.id}" }
                                ) { index, ch ->
                                    AddResultRow(
                                        channel = ch,
                                        added = ch.id in folder.itemIds,
                                        onClick = { onToggleItem(ch) },
                                        focusRequester = if (groupIndex == 0 && index == 0) firstResultFocus else null
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "OK: agregar o quitar  ·  Atrás: cerrar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TvButton(
                        text = "Cerrar",
                        onClick = onDismiss,
                        primary = true,
                        focusRequester = closeFocus
                    )
                }
            }
        }
    }
}

@Composable
private fun AddResultRow(
    channel: Channel,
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
        focusedBackground = Lumo.SurfaceSoft,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (focused) Lumo.Accent.copy(alpha = 0.24f) else Lumo.SurfaceSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = kindIcon(channel.kind),
                    contentDescription = null,
                    tint = if (focused) Lumo.Accent else Lumo.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        kindLabel(channel.kind),
                        style = MaterialTheme.typography.labelSmall,
                        color = when (channel.kind) {
                            MediaKind.LIVE -> Lumo.Accent
                            MediaKind.MOVIE -> Lumo.Warn
                            else -> Lumo.SeriesBlue
                        },
                        maxLines = 1
                    )
                    Text(
                        channel.displayGroup,
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (added) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Lumo.Accent.copy(alpha = 0.20f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("En carpeta ✓", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, maxLines = 1)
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

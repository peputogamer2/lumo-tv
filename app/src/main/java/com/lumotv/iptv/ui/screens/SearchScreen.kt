package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.data.model.FolderRules
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.ui.SearchUiState
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.FolderGlyph
import com.lumotv.iptv.ui.components.FolderQuickCard
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(
    query: String,
    kind: MediaKind?,
    catalog: Catalog?,
    favorites: Set<String>,
    onOpen: (Channel) -> Unit,
    onEditQuery: () -> Unit,
    progress: Map<String, PlaybackProgress> = emptyMap(),
    onPlay: (Channel, List<Channel>, Int) -> Unit = { ch, _, _ -> onOpen(ch) },
    includeFolders: Boolean = false,
    folders: List<Folder> = emptyList(),
    onOpenFolder: (String) -> Unit = {},
    onToggleIncludeFolders: (() -> Unit)? = null,
    uiState: SearchUiState = remember { SearchUiState() }
) {
    val ui = uiState
    // La búsqueda se recalcula en segundo plano al cambiar query, catálogo o alcance.
    // null = calculando (se muestra el spinner); nunca bloquea el hilo principal.
    val results by produceState<List<SearchGroup>?>(initialValue = null, catalog, query, kind) {
        value = null
        value = withContext(Dispatchers.Default) {
            SearchEngine.search(catalog?.channels.orEmpty(), query, kind)
        }
    }
    // Carpetas (opt-in): nombre de carpeta y contenido dentro de carpetas que coincide.
    val folderMatches by produceState<List<Folder>?>(
        initialValue = if (includeFolders) null else emptyList(),
        includeFolders,
        folders,
        query
    ) {
        if (!includeFolders) {
            value = emptyList()
            return@produceState
        }
        value = null
        value = withContext(Dispatchers.Default) {
            FolderRules.searchFolders(folders, query)
        }
    }
    val folderGroups by produceState<List<SearchGroup>?>(
        initialValue = if (includeFolders) null else emptyList(),
        includeFolders,
        folders,
        catalog,
        query,
        kind
    ) {
        if (!includeFolders) {
            value = emptyList()
            return@produceState
        }
        value = null
        value = withContext(Dispatchers.Default) {
            val byId = catalog?.byId.orEmpty()
            val pool = FolderRules.channelsInFolders(folders, byId)
            SearchEngine.search(pool, query, kind)
        }
    }
    val folderPool = remember(folders, catalog) {
        FolderRules.channelsInFolders(folders, catalog?.byId.orEmpty())
    }

    val queryFocus = remember { FocusRequester() }
    val emptyActionFocus = remember { FocusRequester() }
    val restoreFocus = remember { FocusRequester() }
    val blankQuery = query.isBlank()
    val loaded = results
    val foldersReady = !includeFolders || (folderMatches != null && folderGroups != null)
    val folderMatchesList = if (includeFolders) folderMatches.orEmpty() else emptyList()
    val folderGroupsList = if (includeFolders) folderGroups.orEmpty() else emptyList()
    val hasFolderResults = folderMatchesList.isNotEmpty() || folderGroupsList.isNotEmpty()
    val hasBaseResults = loaded != null && loaded.isNotEmpty()
    val hasAnyResult = hasBaseResults || hasFolderResults
    val noResults = loaded != null && loaded.isEmpty() && foldersReady && !hasFolderResults
    val restoreKey = ui.lastFocusKey

    fun trackFocus(key: String): Modifier = Modifier.onFocusChanged { if (it.isFocused) ui.lastFocusKey = key }
    fun focusFor(key: String): FocusRequester? = if (key == restoreKey) restoreFocus else null

    // Foco inicial al entrar: acción del estado vacío si no hay query o no hay resultados;
    // si había resultados y un foco previo recordado se restaura ese resultado (sin robar la
    // caja de búsqueda); si no, se enfoca la caja de búsqueda.
    var entryFocusDone by remember(query) { mutableStateOf(false) }
    LaunchedEffect(query, noResults, loaded != null, foldersReady) {
        if (entryFocusDone) return@LaunchedEffect
        if (blankQuery || noResults) {
            entryFocusDone = true
            delay(150)
            runCatching { emptyActionFocus.requestFocus() }
        } else if (loaded != null && foldersReady) {
            entryFocusDone = true
            delay(180)
            when {
                !hasAnyResult -> runCatching { emptyActionFocus.requestFocus() }
                ui.lastFocusKey != null -> runCatching { restoreFocus.requestFocus() }.onFailure {
                    runCatching { queryFocus.requestFocus() }
                }
                else -> runCatching { queryFocus.requestFocus() }
            }
        }
    }

    val scopeLabel = when (kind) {
        MediaKind.LIVE -> "canales"
        MediaKind.MOVIE -> "películas"
        MediaKind.SERIES -> "series"
        else -> "todo"
    }
    val total = loaded?.sumOf { it.total } ?: 0

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Buscar", style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                Text(
                    when {
                        loaded == null -> "Resultados en $scopeLabel · buscando…"
                        includeFolders -> "Resultados en $scopeLabel · $total encontrados · incluye carpetas"
                        else -> "Resultados en $scopeLabel · $total encontrados"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FocusableSurface(
                onClick = { onToggleIncludeFolders?.invoke() },
                shape = RoundedCornerShape(50),
                focusedScale = 1.05f,
                background = if (includeFolders) Lumo.AccentSoft else Lumo.Surface,
                focusedBackground = Lumo.SurfaceHigh,
                borderColor = Lumo.Accent
            ) { focused ->
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = FolderGlyph,
                        contentDescription = null,
                        tint = when {
                            includeFolders -> Lumo.Accent
                            focused -> Lumo.TextPrimary
                            else -> Lumo.TextMuted
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (includeFolders) "Carpetas: Incluidas" else "Carpetas: No incluidas",
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            includeFolders -> Lumo.Accent
                            focused -> Lumo.TextPrimary
                            else -> Lumo.TextSecondary
                        },
                        maxLines = 1
                    )
                }
            }
            FocusableSurface(
                onClick = onEditQuery,
                modifier = Modifier
                    .width(300.dp)
                    .onFocusChanged { if (it.isFocused) ui.lastFocusKey = null },
                shape = RoundedCornerShape(12.dp),
                background = Lumo.Surface,
                focusedBackground = Lumo.SurfaceHigh,
                focusedScale = 1.03f,
                focusRequester = queryFocus
            ) { _ ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(18.dp))
                    Text(
                        query.ifBlank { "Escribe para buscar…" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text("Editar", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when {
            blankQuery -> EmptyState(
                icon = Icons.Rounded.Search,
                title = "Escribe algo para buscar",
                message = "Abre el teclado en pantalla y escribe el nombre de un canal, película o serie.",
                actionLabel = "Escribir búsqueda",
                onAction = onEditQuery,
                actionFocusRequester = emptyActionFocus
            )
            loaded == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Spinner(size = 34.dp)
            }
            noResults -> EmptyState(
                icon = Icons.Rounded.Search,
                title = "Sin resultados",
                message = if (includeFolders) {
                    "No encontramos nada para “$query” en tu lista ni en tus carpetas. Prueba con otra palabra."
                } else {
                    "No encontramos nada para “$query”. Prueba con otra palabra."
                },
                actionLabel = "Cambiar búsqueda",
                onAction = onEditQuery,
                actionFocusRequester = emptyActionFocus
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(228.dp),
                state = ui.gridState,
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
                if (includeFolders) {
                    if (!foldersReady) {
                        item(key = "folders_loading", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Spinner(size = 16.dp)
                                Text(
                                    "Buscando en tus carpetas…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Lumo.TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (folderMatchesList.isNotEmpty()) {
                        item(key = "folders_header", span = { GridItemSpan(maxLineSpan) }) {
                            FolderSectionHeader(
                                title = "CARPETAS",
                                detail = if (folderMatchesList.size == 1) "1 coincidencia" else "${folderMatchesList.size} coincidencias"
                            )
                        }
                        items(
                            items = folderMatchesList,
                            key = { "folder_${it.id}" }
                        ) { folder ->
                            val fkey = "folder:${folder.id}"
                            FolderQuickCard(
                                folder = folder,
                                favorite = false,
                                onClick = { onOpenFolder(folder.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp)
                                    .then(trackFocus(fkey)),
                                focusRequester = focusFor(fkey)
                            )
                        }
                    }
                    if (folderGroupsList.isNotEmpty()) {
                        item(key = "folder_items_header", span = { GridItemSpan(maxLineSpan) }) {
                            FolderSectionHeader(title = "EN TUS CARPETAS", detail = null)
                        }
                        folderGroupsList.forEach { group ->
                            item(key = "folder_kind_${group.kind.name}", span = { GridItemSpan(maxLineSpan) }) {
                                SearchKindSubheader(group.kind, group.total)
                            }
                            itemsIndexed(
                                items = group.items,
                                key = { _, ch -> "folderitem:${group.kind.name}:${ch.id}" }
                            ) { index, ch ->
                                val fkey = "folderitem:${group.kind.name}:${ch.id}"
                                RecentCard(
                                    channel = ch,
                                    subtitle = "En tus carpetas · ${ch.displayGroup}",
                                    onClick = {
                                        // Zapping acotado al contenido de carpetas del mismo tipo.
                                        if (ch.kind == MediaKind.SERIES) {
                                            onOpen(ch)
                                        } else {
                                            val queue = folderPool.filter { it.kind == ch.kind }
                                            val idx = queue.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
                                            onPlay(ch, queue.ifEmpty { listOf(ch) }, idx)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().then(trackFocus(fkey)),
                                    focusRequester = focusFor(fkey),
                                    progress = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                                )
                            }
                        }
                    }
                }
                loaded.orEmpty().forEach { group ->
                    item(
                        key = "header_${group.kind.name}",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        SearchGroupHeader(group)
                    }
                    itemsIndexed(
                        items = group.items,
                        key = { _, ch -> "${group.kind.name}:${ch.id}" }
                    ) { index, ch ->
                        val fkey = "${group.kind.name}:${ch.id}"
                        RecentCard(
                            channel = ch,
                            subtitle = ch.displayGroup,
                            onClick = {
                                // Zapping limitado al grupo de resultados de este tipo.
                                if (ch.kind == MediaKind.SERIES) onOpen(ch) else onPlay(ch, group.items, index)
                            },
                            modifier = Modifier.fillMaxWidth().then(trackFocus(fkey)),
                            focusRequester = focusFor(fkey),
                            progress = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderSectionHeader(title: String, detail: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = Lumo.Accent,
            letterSpacing = 1.2.sp,
            maxLines = 1
        )
        if (detail != null) {
            Text(
                "· $detail",
                style = MaterialTheme.typography.bodySmall,
                color = Lumo.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchKindSubheader(kind: MediaKind, total: Int) {
    val label = when (kind) {
        MediaKind.LIVE -> "Canales"
        MediaKind.MOVIE -> "Películas"
        MediaKind.SERIES -> "Series"
        MediaKind.EPISODE -> "Episodios"
    }
    val color = when (kind) {
        MediaKind.LIVE -> Lumo.Accent
        MediaKind.MOVIE -> Lumo.Warn
        else -> Lumo.SeriesBlue
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
        Text(
            "· $total ${if (total == 1) "resultado" else "resultados"}",
            style = MaterialTheme.typography.labelSmall,
            color = Lumo.TextMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun SearchGroupHeader(group: SearchGroup) {
    val title = when (group.kind) {
        MediaKind.LIVE -> "Canales en vivo"
        MediaKind.MOVIE -> "Películas"
        MediaKind.SERIES -> "Series"
        MediaKind.EPISODE -> "Episodios"
    }
    val count = when {
        group.total > group.items.size -> "${group.total} resultados, mostrando ${group.items.size}"
        group.total == 1 -> "1 resultado"
        else -> "${group.total} resultados"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = Lumo.TextPrimary,
            maxLines = 1
        )
        Text(
            "· $count",
            style = MaterialTheme.typography.bodySmall,
            color = Lumo.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

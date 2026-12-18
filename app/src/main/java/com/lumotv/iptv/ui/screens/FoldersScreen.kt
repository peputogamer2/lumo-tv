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

/** Firma del flujo de teclado de la app (`askText` en `App.kt`). */
typealias AskTextFn = (
    title: String,
    hint: String,
    initial: String,
    doneLabel: String,
    onDone: (String) -> Unit
) -> Unit

/**
 * Estado local del selector "Añadir contenido" que vive en `App.kt` (por carpeta) para
 * sobrevivir a que el teclado en pantalla reemplace la pantalla mientras se escribe la búsqueda.
 */
class AddContentState {
    var open by mutableStateOf(false)
    var query by mutableStateOf("")
}

private fun contentKindText(kind: MediaKind): String = when (kind) {
    MediaKind.LIVE -> "Canal"
    MediaKind.MOVIE -> "Película"
    MediaKind.SERIES -> "Serie"
    MediaKind.EPISODE -> "Episodio"
}

private fun folderSubtitle(folder: Folder): String = folderCountText(folder.count)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoldersScreen(
    catalog: Catalog?,
    folders: List<Folder>,
    favoriteFolders: Set<String>,
    searchFolders: Boolean,
    onOpenFolder: (String) -> Unit,
    onCreateFolder: () -> Unit,
    onToggleFolderFavorite: (String) -> Unit,
    onSetSearchFolders: (Boolean) -> Unit,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onOpen: (Channel) -> Unit,
    onAskText: AskTextFn = { _, _, _, _, _ -> },
    progress: Map<String, PlaybackProgress> = emptyMap(),
    uiState: FoldersUiState = remember { FoldersUiState() }
) {
    val ui = uiState
    val query = ui.query
    val queryActive = query.isNotBlank()

    val matchedFolders = remember(folders, query, queryActive) {
        if (queryActive) FolderRules.searchFolders(folders, query) else folders
    }
    val favFolders = remember(matchedFolders, favoriteFolders) {
        matchedFolders.filter { it.id in favoriteFolders }.sortedBy { it.name.lowercase() }
    }
    val otherFolders = remember(matchedFolders, favoriteFolders) {
        matchedFolders.filter { it.id !in favoriteFolders }.sortedBy { it.name.lowercase() }
    }
    val firstFolderId = favFolders.firstOrNull()?.id ?: otherFolders.firstOrNull()?.id
    val hasFolderCards = favFolders.isNotEmpty() || otherFolders.isNotEmpty()

    // Búsqueda local de contenido: siempre sobre el catálogo activo, sin depender del opt-in global.
    val byId = catalog?.byId.orEmpty()
    val contentPool = remember(folders, catalog) { FolderRules.channelsInFolders(folders, byId) }
    val contentResults by produceState<List<SearchGroup>?>(null, query, contentPool) {
        if (query.isBlank()) {
            value = emptyList()
            return@produceState
        }
        value = null
        value = withContext(Dispatchers.Default) {
            SearchEngine.search(contentPool, query, null)
        }
    }
    val noResults = queryActive && !hasFolderCards && contentResults != null && contentResults.orEmpty().isEmpty()

    val firstFolderFocus = remember { FocusRequester() }
    val newFolderFocus = remember { FocusRequester() }
    val emptyActionFocus = remember { FocusRequester() }
    val clearFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val heartFocus = remember { FocusRequester() }
    var pendingHeartFocusId by remember { mutableStateOf<String?>(null) }
    var wasQueryActive by remember { mutableStateOf(false) }
    var initialFocusDone by remember { mutableStateOf(false) }

    val toggleFavorite: (String) -> Unit = { id ->
        pendingHeartFocusId = id
        onToggleFolderFavorite(id)
    }

    // El corazón no debe perder el foco cuando la carpeta cambia de sección al marcar/quitar favorita.
    LaunchedEffect(pendingHeartFocusId, favoriteFolders, favFolders, otherFolders) {
        val id = pendingHeartFocusId ?: return@LaunchedEffect
        val stillListed = favFolders.any { it.id == id } || otherFolders.any { it.id == id }
        if (!stillListed) {
            pendingHeartFocusId = null
            return@LaunchedEffect
        }
        repeat(6) {
            delay(80)
            if (runCatching { heartFocus.requestFocus() }.isSuccess) {
                pendingHeartFocusId = null
                return@LaunchedEffect
            }
        }
        pendingHeartFocusId = null
    }

    // Al limpiar la búsqueda (botón Limpiar o acción del estado vacío) el botón desaparece:
    // devolver el foco a la primera carpeta, al buscador o a «Nueva carpeta».
    LaunchedEffect(queryActive) {
        if (queryActive) {
            wasQueryActive = true
        } else if (wasQueryActive) {
            wasQueryActive = false
            delay(140)
            runCatching { firstFolderFocus.requestFocus() }.onFailure {
                runCatching { searchFocus.requestFocus() }.onFailure {
                    runCatching { newFolderFocus.requestFocus() }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(180)
        initialFocusDone = true
        if (folders.isEmpty() && !queryActive) {
            runCatching { emptyActionFocus.requestFocus() }.onFailure {
                runCatching { newFolderFocus.requestFocus() }
            }
        } else {
            runCatching { firstFolderFocus.requestFocus() }.onFailure {
                runCatching { newFolderFocus.requestFocus() }
            }
        }
    }
    LaunchedEffect(noResults) {
        if (noResults) {
            delay(160)
            runCatching { emptyActionFocus.requestFocus() }
        }
    }

    val favCount = folders.count { it.id in favoriteFolders }
    val countLabel = when (folders.size) {
        0 -> "Sin carpetas todavía"
        1 -> "1 carpeta"
        else -> "${folders.size} carpetas"
    }
    val subtitle = buildString {
        append(countLabel)
        if (favCount > 0) append(" · $favCount ${if (favCount == 1) "favorita" else "favoritas"}")
        if (queryActive) append(" · filtrando por “$query”")
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Carpetas", style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FocusableSurface(
                onClick = {
                    onAskText("Buscar en carpetas", "Escribe el nombre…", query, "Buscar") { value ->
                        ui.query = value.trim()
                    }
                },
                modifier = Modifier.width(250.dp),
                shape = RoundedCornerShape(12.dp),
                background = Lumo.Surface,
                focusedBackground = Lumo.SurfaceHigh,
                focusedScale = 1.03f,
                focusRequester = searchFocus
            ) { _ ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(17.dp))
                    Text(
                        query.ifBlank { "Buscar en carpetas" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text("OK", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                }
            }
            if (queryActive) {
                TvButton(
                    text = "Limpiar",
                    onClick = { ui.query = "" },
                    icon = Icons.Rounded.Clear,
                    primary = false,
                    focusRequester = clearFocus
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TvButton(
                text = "Nueva carpeta",
                onClick = onCreateFolder,
                icon = Icons.Rounded.Add,
                focusRequester = newFolderFocus
            )
            GlobalSearchFolderToggle(enabled = searchFolders, onToggle = { onSetSearchFolders(!searchFolders) })
        }
        Spacer(Modifier.height(8.dp))

        when {
            queryActive && noResults -> EmptyState(
                icon = Icons.Rounded.Search,
                title = "Sin resultados en tus carpetas",
                message = "No encontramos carpetas ni contenido para “$query”.",
                actionLabel = "Limpiar búsqueda",
                onAction = { ui.query = "" },
                actionFocusRequester = emptyActionFocus,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            queryActive -> LazyColumn(
                state = ui.listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (hasFolderCards) {
                    item(key = "folders-hdr") {
                        FoldersHeader(if (favFolders.isNotEmpty()) "Carpetas favoritas" else "Carpetas", favFolders.size + otherFolders.size)
                    }
                    items(favFolders, key = { it.id }) { folder ->
                        FolderRow(
                            folder = folder,
                            favorite = true,
                            onClick = { onOpenFolder(folder.id) },
                            onToggleFavorite = { toggleFavorite(folder.id) },
                            focusRequester = if (folder.id == firstFolderId) firstFolderFocus else null,
                            heartFocusRequester = if (folder.id == pendingHeartFocusId) heartFocus else null
                        )
                    }
                    if (favFolders.isNotEmpty() && otherFolders.isNotEmpty()) {
                        item(key = "others-hdr") { FoldersHeader("Otras carpetas", otherFolders.size) }
                    }
                    items(otherFolders, key = { it.id }) { folder ->
                        FolderRow(
                            folder = folder,
                            favorite = false,
                            onClick = { onOpenFolder(folder.id) },
                            onToggleFavorite = { toggleFavorite(folder.id) },
                            focusRequester = if (folder.id == firstFolderId) firstFolderFocus else null,
                            heartFocusRequester = if (folder.id == pendingHeartFocusId) heartFocus else null
                        )
                    }
                }
                val results = contentResults
                if (results == null) {
                    item(key = "content-loading") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Spinner(size = 18.dp)
                            Text("Buscando en tus carpetas…", style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary)
                        }
                    }
                } else if (results.isNotEmpty()) {
                    item(key = "content-hdr") {
                        FoldersHeader("Contenido en carpetas", results.sumOf { it.total })
                    }
                    results.forEach { group ->
                        item(key = "content-kind-${group.kind.name}") {
                            Text(
                                when (group.kind) {
                                    MediaKind.LIVE -> "Canales"
                                    MediaKind.MOVIE -> "Películas"
                                    MediaKind.SERIES -> "Series"
                                    MediaKind.EPISODE -> "Episodios"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = when (group.kind) {
                                    MediaKind.LIVE -> Lumo.Accent
                                    MediaKind.MOVIE -> Lumo.Warn
                                    else -> Lumo.SeriesBlue
                                },
                                maxLines = 1
                            )
                        }
                        item(key = "content-row-${group.kind.name}") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                itemsIndexed(group.items, key = { _, ch -> "fc-${ch.id}" }) { idx, ch ->
                                    RecentCard(
                                        channel = ch,
                                        subtitle = ch.displayGroup,
                                        onClick = {
                                            if (ch.kind == MediaKind.SERIES) onOpen(ch)
                                            else onPlay(ch, group.items, idx)
                                        },
                                        progress = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            folders.isEmpty() -> EmptyState(
                icon = FolderGlyph,
                title = "Aún no tienes carpetas",
                message = "Crea una carpeta para guardar tus canales, películas y series y tenerlos a mano cuando quieras. Puedes crear todas las que necesites.",
                actionLabel = "Crear carpeta",
                onAction = onCreateFolder,
                actionFocusRequester = emptyActionFocus,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            else -> LazyColumn(
                state = ui.listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (favFolders.isNotEmpty()) {
                    item(key = "fav-hdr") { FoldersHeader("Carpetas favoritas", favFolders.size) }
                    items(favFolders, key = { it.id }) { folder ->
                        FolderRow(
                            folder = folder,
                            favorite = true,
                            onClick = { onOpenFolder(folder.id) },
                            onToggleFavorite = { toggleFavorite(folder.id) },
                            focusRequester = if (folder.id == firstFolderId) firstFolderFocus else null,
                            heartFocusRequester = if (folder.id == pendingHeartFocusId) heartFocus else null
                        )
                    }
                }
                if (otherFolders.isNotEmpty()) {
                    item(key = "all-hdr") { FoldersHeader("Todas las carpetas", otherFolders.size) }
                    items(otherFolders, key = { it.id }) { folder ->
                        FolderRow(
                            folder = folder,
                            favorite = false,
                            onClick = { onOpenFolder(folder.id) },
                            onToggleFavorite = { toggleFavorite(folder.id) },
                            focusRequester = if (folder.id == firstFolderId) firstFolderFocus else null,
                            heartFocusRequester = if (folder.id == pendingHeartFocusId) heartFocus else null
                        )
                    }
                }
                item(key = "folders-hint") {
                    Text(
                        "OK: abrir carpeta  ·  ♥: favorita  ·  Las carpetas se ordenan solas como secciones",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextMuted,
                        maxLines = 2,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldersHeader(title: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, modifier = Modifier.weight(1f))
        Text(
            count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = Lumo.TextMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun GlobalSearchFolderToggle(enabled: Boolean, onToggle: () -> Unit) {
    FocusableSurface(
        onClick = onToggle,
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.03f,
        background = if (enabled) Lumo.AccentSoft else Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        borderColor = Lumo.Accent
    ) { focused ->
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = when {
                    enabled -> Lumo.Accent
                    focused -> Lumo.TextPrimary
                    else -> Lumo.TextMuted
                },
                modifier = Modifier.size(16.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    "Incluir carpetas en el buscador global",
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        enabled -> Lumo.Accent
                        focused -> Lumo.TextPrimary
                        else -> Lumo.TextSecondary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (enabled) "Activado" else "Desactivado",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        enabled -> Lumo.Accent
                        focused -> Lumo.TextSecondary
                        else -> Lumo.TextMuted
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FolderRow(
    folder: Folder,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    focusRequester: FocusRequester? = null,
    heartFocusRequester: FocusRequester? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FolderQuickCard(
            folder = folder,
            favorite = false,
            onClick = onClick,
            modifier = Modifier.weight(1f),
            focusRequester = focusRequester,
            subtitle = folderSubtitle(folder)
        )
        FolderHeartButton(isFavorite = favorite, onClick = onToggleFavorite, focusRequester = heartFocusRequester)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderDetailScreen(
    folder: Folder?,
    catalog: Catalog?,
    favorite: Boolean,
    progress: Map<String, PlaybackProgress> = emptyMap(),
    uiState: FolderDetailUiState = remember { FolderDetailUiState() },
    addState: AddContentState = remember { AddContentState() },
    onBack: () -> Unit = {},
    onToggleFolderFavorite: () -> Unit = {},
    onRename: () -> Unit = {},
    onDelete: () -> Unit = {},
    onAskText: AskTextFn = { _, _, _, _, _ -> },
    onPlay: (Channel, List<Channel>, Int) -> Unit = { _, _, _ -> },
    onOpen: (Channel) -> Unit = {},
    onAddItem: (String) -> Unit = {},
    onRemoveItem: (String) -> Unit = {}
) {
    if (folder == null) {
        val backFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(170)
            runCatching { backFocus.requestFocus() }
        }
        Box(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
            EmptyState(
                icon = FolderGlyph,
                title = "Carpeta no encontrada",
                message = "Esta carpeta ya no existe o fue eliminada.",
                actionLabel = "Volver",
                onAction = onBack,
                actionFocusRequester = backFocus
            )
        }
        return
    }

    val ui = uiState
    val byId = catalog?.byId.orEmpty()
    val resolved = remember(folder, catalog) { FolderRules.resolve(folder, byId) }
    val query = ui.query
    val queryActive = query.isNotBlank()
    val shown = remember(resolved, query, queryActive) {
        if (!queryActive) resolved
        else resolved.filter { ch ->
            FolderRules.folderNameMatches(ch.name, query) || FolderRules.folderNameMatches(ch.group, query)
        }
    }

    val addActionFocus = remember { FocusRequester() }
    val emptyAddFocus = remember { FocusRequester() }
    val firstItemFocus = remember { FocusRequester() }
    val neighborFocus = remember { FocusRequester() }
    var pendingFocusIndex by remember { mutableStateOf<Int?>(null) }
    var entryFocusDone by remember(folder.id) { mutableStateOf(false) }
    var showDeleteConfirm by remember(folder.id) { mutableStateOf(false) }

    LaunchedEffect(resolved.size, queryActive) {
        if (!entryFocusDone) {
            delay(180)
            entryFocusDone = true
            when {
                resolved.isEmpty() || shown.isEmpty() ->
                    runCatching { emptyAddFocus.requestFocus() }.onFailure {
                        runCatching { addActionFocus.requestFocus() }
                    }
                else -> runCatching { firstItemFocus.requestFocus() }.onFailure {
                    runCatching { addActionFocus.requestFocus() }
                }
            }
        }
    }
    LaunchedEffect(queryActive, shown.isEmpty()) {
        if (queryActive && shown.isEmpty() && resolved.isNotEmpty()) {
            delay(160)
            runCatching { emptyAddFocus.requestFocus() }
        }
    }
    LaunchedEffect(shown.size, pendingFocusIndex, resolved.size) {
        val target = pendingFocusIndex
        if (target == null) {
            // Si se quitó el último elemento de la carpeta, el foco pasa a «Añadir contenido».
            if (entryFocusDone && resolved.isEmpty()) {
                delay(140)
                runCatching { emptyAddFocus.requestFocus() }.onFailure {
                    runCatching { addActionFocus.requestFocus() }
                }
            }
            return@LaunchedEffect
        }
        delay(140)
        if (shown.isEmpty()) {
            runCatching { emptyAddFocus.requestFocus() }.onFailure {
                runCatching { addActionFocus.requestFocus() }
            }
        } else {
            runCatching { neighborFocus.requestFocus() }.onFailure {
                runCatching { firstItemFocus.requestFocus() }
            }
        }
        pendingFocusIndex = null
    }

    fun openItem(ch: Channel) {
        if (ch.kind == MediaKind.SERIES) {
            onOpen(ch)
            return
        }
        // Zapping acotado a la carpeta: cola = contenido de la carpeta del mismo tipo.
        val queue = FolderRules.resolve(folder, byId, ch.kind)
        val idx = queue.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
        onPlay(ch, queue.ifEmpty { listOf(ch) }, idx)
    }

    fun removeFromFolder(ch: Channel) {
        val index = shown.indexOfFirst { it.id == ch.id }
        if (shown.size > 1 && index >= 0) {
            pendingFocusIndex = if (index < shown.lastIndex) index else index - 1
        }
        onRemoveItem(ch.id)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(FolderGlyph, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(19.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (queryActive) "Mostrando ${shown.size} de ${resolved.size} · filtro: “$query”"
                    else buildString {
                        append(folderCountText(resolved.size))
                        append(if (favorite) " · Carpeta favorita" else " · Carpeta personal")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TvButton(
                text = if (favorite) "Quitar favorito" else "Favorito",
                onClick = onToggleFolderFavorite,
                icon = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                primary = false
            )
            TvButton(
                text = "Añadir contenido",
                onClick = { addState.open = true },
                icon = Icons.Rounded.Add,
                focusRequester = addActionFocus
            )
            TvButton(
                text = "Renombrar",
                onClick = onRename,
                icon = Icons.Rounded.Edit,
                primary = false
            )
            TvButton(
                text = "Eliminar",
                onClick = { showDeleteConfirm = true },
                icon = Icons.Rounded.Delete,
                primary = false
            )
            FocusableSurface(
                onClick = {
                    onAskText("Buscar en esta carpeta", "Nombre o categoría…", query, "Buscar") { value ->
                        ui.query = value.trim()
                    }
                },
                modifier = Modifier.widthIn(max = 280.dp),
                shape = RoundedCornerShape(12.dp),
                background = Lumo.SurfaceHigh,
                focusedBackground = Lumo.SurfaceSoft,
                focusedScale = 1.03f
            ) { focused ->
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (focused) Lumo.Accent else Lumo.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (queryActive) "Buscar: $query" else "Buscar en esta carpeta",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (focused) Lumo.TextPrimary else Lumo.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (queryActive) {
                TvButton(
                    text = "Limpiar",
                    onClick = { ui.query = "" },
                    icon = Icons.Rounded.Clear,
                    primary = false
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            resolved.isEmpty() -> EmptyState(
                icon = FolderGlyph,
                title = "Esta carpeta está vacía",
                message = "Agrega canales, películas o series con «Añadir contenido» para tenerlos a mano aquí.",
                actionLabel = "Añadir contenido",
                onAction = { addState.open = true },
                actionFocusRequester = emptyAddFocus,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            shown.isEmpty() -> EmptyState(
                icon = Icons.Rounded.Search,
                title = "Sin resultados en esta carpeta",
                message = "No hay contenido que coincida con “$query”.",
                actionLabel = "Limpiar búsqueda",
                onAction = { ui.query = "" },
                actionFocusRequester = emptyAddFocus,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(224.dp),
                state = ui.gridState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp)
            ) {
                gridItemsIndexed(shown, key = { _, ch -> ch.id }) { index, ch ->
                    val requester = when {
                        pendingFocusIndex == index -> neighborFocus
                        index == 0 -> firstItemFocus
                        else -> null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecentCard(
                            channel = ch,
                            subtitle = "${contentKindText(ch.kind)} · ${ch.displayGroup}",
                            onClick = { openItem(ch) },
                            modifier = Modifier.fillMaxWidth(),
                            focusRequester = requester,
                            progress = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                        )
                        RemoveFromFolderButton(onClick = { removeFromFolder(ch) })
                    }
                }
            }
        }
    }

    if (addState.open) {
        AddContentOverlay(
            folder = folder,
            catalog = catalog,
            state = addState,
            onAskQuery = {
                onAskText("Buscar canales, películas o series…", "Escribe el nombre…", addState.query, "Buscar") { value ->
                    addState.query = value.trim()
                }
            },
            onToggleItem = { ch -> onAddItem(ch.id) },
            onDismiss = { addState.open = false }
        )
    }

    if (showDeleteConfirm) {
        DeleteFolderDialog(
            folderName = folder.name,
            onCancel = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
                onBack()
            }
        )
    }
}

@Composable
private fun RemoveFromFolderButton(onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.04f,
        background = Lumo.SurfaceHigh,
        focusedBackground = Lumo.Danger.copy(alpha = 0.22f),
        borderColor = Lumo.Danger
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = null,
                tint = if (focused) Lumo.Danger else Lumo.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Quitar",
                style = MaterialTheme.typography.labelLarge,
                color = if (focused) Lumo.Danger else Lumo.TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DeleteFolderDialog(
    folderName: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(6) {
            delay(110)
            if (runCatching { cancelFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }
    Dialog(
        onDismissRequest = onCancel,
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
                        onCancel()
                        true
                    } else {
                        false
                    }
                }
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Lumo.Surface)
                    .padding(horizontal = 26.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = Lumo.Danger,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    "¿Eliminar la carpeta?",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    "«$folderName» se quitará de tus carpetas. El contenido no se borra de tu lista.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Lumo.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvButton(text = "Cancelar", onClick = onCancel, primary = true, focusRequester = cancelFocus)
                    TvButton(text = "Eliminar", onClick = onConfirm, primary = false)
                }
            }
        }
    }
}

@Composable
private fun AddContentOverlay(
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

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

// Detalle de una carpeta personal: contenido, búsqueda local, renombrar/eliminar.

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

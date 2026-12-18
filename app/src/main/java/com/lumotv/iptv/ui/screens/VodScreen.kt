package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.FavoriteKeys
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.ui.VodUiState
import com.lumotv.iptv.ui.components.CatRow
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.ErrorPane
import com.lumotv.iptv.ui.components.LoadingPane
import com.lumotv.iptv.ui.components.PosterCard
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.SynopsisOverlay
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VodScreen(
    kind: MediaKind,
    catalog: Catalog?,
    status: LoadStatus,
    progress: Map<String, PlaybackProgress> = emptyMap(),
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onOpen: (Channel) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    favorites: Set<String> = emptySet(),
    favoriteSections: Set<String> = emptySet(),
    onToggleSectionFavorite: (String) -> Unit = {},
    uiState: VodUiState = remember { VodUiState() }
) {
    val all = catalog?.ofKind(kind).orEmpty()
    val loadingMessage = if (kind == MediaKind.MOVIE) "Cargando películas…" else "Cargando series…"
    val emptyFocus = remember { FocusRequester() }
    val noItems = catalog != null && all.isEmpty() &&
        status !is LoadStatus.Loading && status !is LoadStatus.Error
    LaunchedEffect(noItems) {
        if (noItems) {
            delay(170)
            runCatching { emptyFocus.requestFocus() }
        }
    }
    Box(Modifier.fillMaxSize()) {
        when {
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
            catalog != null && all.isEmpty() && status is LoadStatus.Loading ->
                LoadingPane(status.message.ifBlank { loadingMessage })
            catalog != null && all.isEmpty() && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
            noItems -> EmptyState(
                if (kind == MediaKind.MOVIE) LumoIcons.Movie else LumoIcons.Series,
                if (kind == MediaKind.MOVIE) "Sin películas" else "Sin series",
                "Esta lista no incluye este tipo de contenido.",
                actionLabel = "Actualizar lista",
                onAction = onRefresh,
                actionFocusRequester = emptyFocus
            )
            catalog != null -> VodContent(
                kind = kind,
                catalog = catalog,
                all = all,
                status = status,
                progress = progress,
                favorites = favorites,
                favoriteSections = favoriteSections,
                onToggleSectionFavorite = onToggleSectionFavorite,
                uiState = uiState,
                onPlay = onPlay,
                onOpen = onOpen,
                onSearch = onSearch,
                onRetry = onRetry
            )
            else -> LoadingPane("Preparando tu TV…")
        }
    }
}

@Composable
private fun VodContent(
    kind: MediaKind,
    catalog: Catalog,
    all: List<Channel>,
    status: LoadStatus,
    progress: Map<String, PlaybackProgress>,
    favorites: Set<String>,
    favoriteSections: Set<String>,
    onToggleSectionFavorite: (String) -> Unit,
    uiState: VodUiState,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onOpen: (Channel) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit
) {
    val ui = uiState
    val counts = remember(all) { all.groupingBy { it.displayGroup }.eachCount() }
    val groups = remember(counts) { counts.keys.sortedWith(String.CASE_INSENSITIVE_ORDER) }
    val favCount = remember(all, favorites) { all.count { it.id in favorites } }
    val selected = ui.selectedGroup
    val favoritesOnly = ui.favoritesOnly

    // Si el catálogo cambió y la categoría guardada ya no existe, volver a "Todas" limpiamente.
    LaunchedEffect(groups) {
        val g = ui.selectedGroup
        if (g != null && g !in counts) ui.selectedGroup = null
    }

    val filtered = remember(all, selected, favoritesOnly, favorites) {
        when {
            favoritesOnly -> all.filter { it.id in favorites }
            selected != null -> all.filter { it.displayGroup == selected }
            else -> all
        }
    }
    val filterLabel = when {
        favoritesOnly -> "Favoritos"
        selected != null -> selected
        else -> "Todas las categorías"
    }

    val firstCat = remember { FocusRequester() }
    val gridFirst = remember { FocusRequester() }
    val restoredFirst = remember { FocusRequester() }
    val emptyActionFocus = remember { FocusRequester() }
    val synopsisFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    // Último título de la grilla que recibió foco: habilita "Sinopsis" solo si tiene plot.
    var focusedItem by remember(kind, catalog.sourceId) { mutableStateOf<Channel?>(null) }
    var showSynopsis by remember(kind, catalog.sourceId) { mutableStateOf(false) }
    val synopsisAvailable = focusedItem?.plot?.isNotBlank() == true
    val initialGridIndex = remember {
        if (ui.pendingGridReset) 0 else ui.gridState.firstVisibleItemIndex
    }
    // Último título abierto/reproducido al entrar a la pantalla: si sigue en la lista filtrada
    // actual, al volver del reproductor o del detalle de serie se hace scroll hasta su tarjeta y
    // se enfoca. Se captura una sola vez por entrada para no re-disparar el foco al limpiarla.
    val playedId = remember(kind, catalog.sourceId) { ui.lastPlayedId }
    val restoreIndex = if (playedId != null) filtered.indexOfFirst { it.id == playedId } else -1
    val restoreId = if (restoreIndex >= 0) playedId else null
    val restoreFocus = remember { FocusRequester() }

    // Foco inicial al entrar o volver: primero la última tarjeta reproducida/abierta (si existe
    // en la lista filtrada); si no, la categoría/filtro activo del panel lateral, sin alterar la
    // posición restaurada de la grilla; si no está visible en el panel, se muestra.
    LaunchedEffect(kind, catalog.sourceId, all.isNotEmpty()) {
        if (all.isEmpty()) return@LaunchedEffect
        if (ui.pendingGridReset) {
            ui.pendingGridReset = false
            runCatching { ui.gridState.scrollToItem(0) }
        }
        delay(170)
        val pendingId = playedId
        if (pendingId != null) {
            if (restoreIndex >= 0) {
                // La tarjeta puede estar fuera de pantalla: primero se lleva la grilla a su
                // índice y luego se pide foco con reintentos (las tarjetas se componen al vuelo).
                runCatching { ui.gridState.scrollToItem(restoreIndex) }
                delay(90)
                var restored = false
                for (attempt in 0 until 5) {
                    if (attempt > 0) {
                        runCatching { ui.gridState.scrollToItem(restoreIndex) }
                        delay(80)
                    }
                    if (runCatching { restoreFocus.requestFocus() }.isSuccess) {
                        restored = true
                        break
                    }
                }
                if (restored) {
                    // Limpiar después de enfocar: la próxima entrada normal usa el flujo estándar.
                    ui.lastPlayedId = null
                    return@LaunchedEffect
                }
                ui.lastPlayedId = null
                // Deja recomponer la grilla (la tarjeta recupera sus focusRequester normales)
                // antes de caer al fallback del panel de categorías.
                delay(40)
            } else {
                // El título ya no está en la lista filtrada (cambió categoría/filtro o cuenta).
                ui.lastPlayedId = null
            }
        }
        val targetIndex = when {
            ui.favoritesOnly -> 1
            ui.selectedGroup != null -> {
                val pos = groups.indexOf(ui.selectedGroup)
                if (pos >= 0) 2 + pos else 0
            }
            else -> 0
        }
        if (ui.categoryListState.layoutInfo.visibleItemsInfo.none { it.index == targetIndex }) {
            runCatching { ui.categoryListState.scrollToItem(targetIndex) }
            delay(40)
        }
        runCatching { firstCat.requestFocus() }.onFailure {
            val fallback = if (ui.gridState.firstVisibleItemIndex == 0) gridFirst else restoredFirst
            runCatching { fallback.requestFocus() }
        }
    }

    // Si el filtro queda vacío, el foco pasa a la acción del estado vacío ("Ver todas").
    LaunchedEffect(filtered.isEmpty(), ui.favoritesOnly, ui.selectedGroup) {
        if (filtered.isEmpty()) {
            focusedItem = null
            delay(200)
            runCatching { emptyActionFocus.requestFocus() }
        }
    }

    fun focusGrid() {
        focusedItem = null
        showSynopsis = false
        scope.launch {
            runCatching { ui.gridState.scrollToItem(0) }
            delay(130)
            runCatching { gridFirst.requestFocus() }
        }
    }

    fun selectCategory(group: String?) {
        ui.favoritesOnly = false
        ui.selectedGroup = group
        focusGrid()
    }

    fun selectFavorites() {
        ui.favoritesOnly = true
        ui.selectedGroup = null
        focusGrid()
    }

    val isMovie = kind == MediaKind.MOVIE
    Row(Modifier.fillMaxSize().padding(top = 20.dp, bottom = 18.dp)) {
        Column(Modifier.width(190.dp).fillMaxHeight().padding(start = 10.dp)) {
            Text(
                "Categorías",
                style = MaterialTheme.typography.labelMedium,
                color = Lumo.TextMuted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            LazyColumn(
                state = ui.categoryListState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                // Mismo orden que TV en vivo: primero "Todas" y luego "Favoritos".
                item(key = "all") {
                    CatRow(
                        label = "Todas",
                        count = all.size,
                        selected = !favoritesOnly && selected == null,
                        onClick = { selectCategory(null) },
                        focusRequester = if (!favoritesOnly && selected == null) firstCat else null
                    )
                }
                item(key = "favorites") {
                    CatRow(
                        label = "Favoritos",
                        count = favCount,
                        selected = favoritesOnly,
                        onClick = { selectFavorites() },
                        focusRequester = if (favoritesOnly) firstCat else null
                    )
                }
                items(groups, key = { it }) { g ->
                    val favKey = if (isMovie) {
                        FavoriteKeys.movieCategory(catalog.sourceId, g)
                    } else {
                        FavoriteKeys.seriesCategory(catalog.sourceId, g)
                    }
                    CatRow(
                        label = g,
                        count = counts[g] ?: 0,
                        selected = !favoritesOnly && selected == g,
                        onClick = { selectCategory(g) },
                        focusRequester = if (!favoritesOnly && selected == g) firstCat else null,
                        favorite = favKey in favoriteSections,
                        onToggleFavorite = { onToggleSectionFavorite(favKey) }
                    )
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (isMovie) "Películas" else "Series", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${filtered.size} títulos · $filterLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (synopsisAvailable || showSynopsis) {
                    TvButton(
                        text = "Sinopsis",
                        onClick = { if (synopsisAvailable) showSynopsis = true },
                        icon = Icons.Rounded.Info,
                        primary = false,
                        focusRequester = synopsisFocus
                    )
                    Spacer(Modifier.width(8.dp))
                }
                TvButton("Buscar", onSearch, icon = Icons.Rounded.Search, primary = false)
            }
            if (status is LoadStatus.Loading || status is LoadStatus.Error) {
                Spacer(Modifier.height(8.dp))
                StatusBanner(status, onRetry)
            }
            Spacer(Modifier.height(4.dp))
            if (filtered.isEmpty()) {
                val emptyTitle = when {
                    favoritesOnly && isMovie -> "Sin películas favoritas"
                    favoritesOnly -> "Sin series favoritas"
                    isMovie -> "Sin películas en esta categoría"
                    else -> "Sin series en esta categoría"
                }
                val emptyMessage = when {
                    favoritesOnly && isMovie -> "Marca películas con «Añadir a favoritos» desde el reproductor para verlas aquí."
                    favoritesOnly -> "Marca series con «Añadir a favoritos» desde su detalle para verlas aquí."
                    else -> "No hay títulos en «$selected». Prueba con otra categoría o vuelve a todas."
                }
                EmptyState(
                    icon = when {
                        favoritesOnly -> Icons.Rounded.FavoriteBorder
                        isMovie -> LumoIcons.Movie
                        else -> LumoIcons.Series
                    },
                    title = emptyTitle,
                    message = emptyMessage,
                    actionLabel = "Ver todas",
                    onAction = { selectCategory(null) },
                    actionFocusRequester = emptyActionFocus,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    state = ui.gridState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
                ) {
                    itemsIndexed(filtered, key = { _, c -> c.id }) { index, ch ->
                        val resume = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                        PosterCard(
                            channel = ch,
                            subtitle = ch.displayGroup,
                            onClick = {
                                ui.lastPlayedId = ch.id
                                if (kind == MediaKind.SERIES) onOpen(ch) else onPlay(ch, filtered, index)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            focusRequester = when {
                                ch.id == restoreId -> restoreFocus
                                index == 0 -> gridFirst
                                index == initialGridIndex -> restoredFirst
                                else -> null
                            },
                            progress = if (kind == MediaKind.MOVIE) resume else null,
                            onFocused = { focusedItem = ch }
                        )
                    }
                }
            }
        }
    }

    val synopsisTarget = focusedItem
    if (showSynopsis && synopsisTarget != null && synopsisTarget.plot.isNotBlank()) {
        SynopsisOverlay(
            title = synopsisTarget.name,
            plot = synopsisTarget.plot,
            year = synopsisTarget.year,
            rating = synopsisTarget.rating,
            onClose = {
                showSynopsis = false
                scope.launch {
                    delay(90)
                    runCatching { synopsisFocus.requestFocus() }
                }
            }
        )
    }
}

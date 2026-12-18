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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.FavoriteKeys
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.ui.LiveUiState
import com.lumotv.iptv.ui.components.CatRow
import com.lumotv.iptv.ui.components.ChannelCard
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.ErrorPane
import com.lumotv.iptv.ui.components.LoadingPane
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LiveScreen(
    catalog: Catalog?,
    status: LoadStatus,
    favorites: Set<String>,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onSearch: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    favoriteSections: Set<String> = emptySet(),
    onToggleSectionFavorite: (String) -> Unit = {},
    uiState: LiveUiState = remember { LiveUiState() }
) {
    val live = catalog?.live.orEmpty()
    val emptyFocus = remember { FocusRequester() }
    val noLive = catalog != null && live.isEmpty() &&
        status !is LoadStatus.Loading && status !is LoadStatus.Error
    LaunchedEffect(noLive) {
        if (noLive) {
            delay(170)
            runCatching { emptyFocus.requestFocus() }
        }
    }
    Box(Modifier.fillMaxSize().padding(top = 20.dp, bottom = 18.dp)) {
        when {
            // Carga en etapas: mientras no hay catálogo, o el catálogo aún no trae canales en vivo.
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
            catalog != null && live.isEmpty() && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog != null && live.isEmpty() && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
            noLive -> EmptyState(
                LumoIcons.LiveTv,
                "Sin canales en vivo",
                "Esta lista no tiene canales en vivo.",
                actionLabel = "Actualizar lista",
                onAction = onRefresh,
                actionFocusRequester = emptyFocus
            )
            catalog != null -> LiveContent(
                catalog = catalog,
                live = live,
                status = status,
                favorites = favorites,
                favoriteSections = favoriteSections,
                onToggleSectionFavorite = onToggleSectionFavorite,
                uiState = uiState,
                onPlay = onPlay,
                onSearch = onSearch,
                onRetry = onRetry
            )
            else -> LoadingPane("Preparando tu TV…")
        }
    }
}

@Composable
private fun LiveContent(
    catalog: Catalog,
    live: List<Channel>,
    status: LoadStatus,
    favorites: Set<String>,
    favoriteSections: Set<String>,
    onToggleSectionFavorite: (String) -> Unit,
    uiState: LiveUiState,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit
) {
    val ui = uiState

    // Categorías reales ordenadas alfabéticamente (ignorando acentos) y su conteo, calculados una vez por catálogo.
    val groups = remember(live) {
        live.map { it.displayGroup }
            .distinct()
            .sortedWith(compareBy<String> { LiveSections.normalize(it) }.thenBy { it })
    }
    val counts = remember(live) { live.groupingBy { it.displayGroup }.eachCount() }

    // Secciones virtuales disponibles y el conjunto de categorías que agrupa cada una.
    val availableSections = remember(groups) { LiveSections.sectionsFor(groups) }
    val sectionGroupSets = remember(availableSections, groups) {
        availableSections.associate { it.id to LiveSections.groupsInSection(it, groups).toSet() }
    }
    // Conteo agregado por sección: suma de counts de sus categorías (sin recorrer canales).
    val sectionCounts = remember(availableSections, sectionGroupSets, counts) {
        availableSections.associate { section ->
            section.id to sectionGroupSets[section.id].orEmpty().sumOf { g -> counts[g] ?: 0 }
        }
    }

    // Estado persistente por cuenta (sobrevive a reproductor, búsqueda y cambio de sección).
    val selected = ui.selectedGroup
    val favoritesOnly = ui.favoritesOnly
    val selectedSection = availableSections.firstOrNull { it.id == ui.selectedSectionId }
    val favCount = remember(live, favorites) { live.count { it.id in favorites } }

    // Si el catálogo cambió y la categoría/sección guardada ya no existe, volver a "Todos" limpiamente.
    LaunchedEffect(groups, availableSections) {
        val g = ui.selectedGroup
        if (g != null && g !in counts) ui.selectedGroup = null
        val sid = ui.selectedSectionId
        if (sid != null && availableSections.none { it.id == sid }) ui.selectedSectionId = null
    }

    val filtered = remember(live, selected, selectedSection, favoritesOnly, favorites, sectionGroupSets) {
        when {
            favoritesOnly -> live.filter { it.id in favorites }
            selectedSection != null -> {
                val sectionGroups = sectionGroupSets[selectedSection.id].orEmpty()
                live.filter { it.displayGroup in sectionGroups }
            }
            selected != null -> live.filter { it.displayGroup == selected }
            else -> live
        }
    }

    val label = when {
        favoritesOnly -> "Favoritos"
        selectedSection != null -> selectedSection.label
        selected != null -> selected
        else -> "Todos"
    }

    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(20_000)
            value = System.currentTimeMillis()
        }
    }
    val firstCat = remember { FocusRequester() }
    val gridFirst = remember { FocusRequester() }
    val restoredFirst = remember { FocusRequester() }
    val emptyActionFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val initialGridIndex = remember {
        if (ui.pendingGridReset) 0 else ui.gridState.firstVisibleItemIndex
    }
    // Última tarjeta reproducida al entrar a la pantalla: si sigue en la lista filtrada actual,
    // al volver del reproductor se hace scroll hasta ella y se enfoca en lugar del panel de
    // categorías. Se captura una sola vez por entrada para no re-disparar el foco al limpiarla.
    val playedId = remember(catalog.sourceId) { ui.lastPlayedId }
    val restoreIndex = if (playedId != null) filtered.indexOfFirst { it.id == playedId } else -1
    val restoreId = if (restoreIndex >= 0) playedId else null
    val restoreFocus = remember { FocusRequester() }

    // Foco inicial al entrar o volver: primero la última tarjeta reproducida (si existe en la
    // lista filtrada); si no, la categoría/sección activa (visible en el panel), sin mover la
    // grilla si ya estaba restaurada. Fallback a la grilla si el panel no la muestra.
    LaunchedEffect(catalog.sourceId, live.isNotEmpty()) {
        if (live.isEmpty()) return@LaunchedEffect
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
                // El ítem ya no está en la lista filtrada (cambió categoría/filtro o cuenta).
                ui.lastPlayedId = null
            }
        }
        val targetIndex = when {
            ui.favoritesOnly -> 2
            ui.selectedSectionId != null -> {
                val pos = availableSections.indexOfFirst { it.id == ui.selectedSectionId }
                if (pos >= 0) 3 + pos else 1
            }
            ui.selectedGroup != null -> {
                val pos = groups.indexOf(ui.selectedGroup)
                if (pos >= 0) 4 + availableSections.size + pos else 1
            }
            else -> 1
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

    // Si el filtro queda vacío, el foco pasa a la acción del estado vacío ("Ver todos los canales").
    LaunchedEffect(filtered.isEmpty(), ui.favoritesOnly, ui.selectedGroup, ui.selectedSectionId) {
        if (filtered.isEmpty()) {
            delay(200)
            runCatching { emptyActionFocus.requestFocus() }
        }
    }

    fun focusGrid() {
        scope.launch {
            runCatching { ui.gridState.scrollToItem(0) }
            delay(130)
            runCatching { gridFirst.requestFocus() }
        }
    }

    // Cambia la categoría activa (o el filtro de favoritos), reinicia la grilla arriba y enfoca la primera tarjeta.
    fun selectCategory(group: String?, onlyFavorites: Boolean = false) {
        ui.selectedGroup = group
        ui.favoritesOnly = onlyFavorites
        ui.selectedSectionId = null
        focusGrid()
    }

    // Selecciona una sección virtual (Chile, Deportes, etc.), reinicia la grilla y lleva el foco a la primera tarjeta.
    fun selectSection(section: LiveSection) {
        ui.selectedGroup = null
        ui.favoritesOnly = false
        ui.selectedSectionId = section.id
        focusGrid()
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(190.dp).fillMaxHeight().padding(start = 10.dp)) {
            LazyColumn(
                state = ui.categoryListState,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item(key = "hdr_sections") {
                    Text(
                        "Secciones",
                        style = MaterialTheme.typography.labelMedium,
                        color = Lumo.TextMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                item(key = "all") {
                    CatRow(
                        label = "Todos",
                        count = live.size,
                        selected = !favoritesOnly && selected == null && selectedSection == null,
                        onClick = { selectCategory(null) },
                        focusRequester = if (!favoritesOnly && selected == null && selectedSection == null) firstCat else null
                    )
                }
                item(key = "favorites") {
                    CatRow(
                        label = "Favoritos",
                        count = favCount,
                        selected = favoritesOnly,
                        onClick = { selectCategory(null, onlyFavorites = true) },
                        focusRequester = if (favoritesOnly) firstCat else null
                    )
                }
                itemsIndexed(availableSections, key = { _, s -> "sec_${s.id}" }) { _, section ->
                    val favKey = FavoriteKeys.liveSection(catalog.sourceId, section.id)
                    CatRow(
                        label = section.label,
                        count = sectionCounts[section.id] ?: 0,
                        selected = selectedSection?.id == section.id,
                        onClick = { selectSection(section) },
                        focusRequester = if (selectedSection?.id == section.id) firstCat else null,
                        favorite = favKey in favoriteSections,
                        onToggleFavorite = { onToggleSectionFavorite(favKey) }
                    )
                }
                item(key = "hdr_cats") {
                    Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 2.dp)) {
                        Text(
                            "Categorías",
                            style = MaterialTheme.typography.labelMedium,
                            color = Lumo.TextMuted
                        )
                        Text(
                            "${groups.size} categorías",
                            style = MaterialTheme.typography.labelSmall,
                            color = Lumo.TextMuted,
                            maxLines = 1
                        )
                    }
                }
                itemsIndexed(groups, key = { _, g -> "cat_$g" }) { _, g ->
                    val favKey = FavoriteKeys.liveCategory(catalog.sourceId, g)
                    CatRow(
                        label = g,
                        count = counts[g] ?: 0,
                        selected = selected == g && !favoritesOnly && selectedSection == null,
                        onClick = { selectCategory(g) },
                        focusRequester = if (!favoritesOnly && selected == g && selectedSection == null) firstCat else null,
                        favorite = favKey in favoriteSections,
                        onToggleFavorite = { onToggleSectionFavorite(favKey) }
                    )
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("TV en vivo", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${filtered.size} canales · $label",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TvButton("Buscar", onSearch, icon = Icons.Rounded.Search, primary = false)
            }
            if (status is LoadStatus.Loading || status is LoadStatus.Error) {
                Spacer(Modifier.height(8.dp))
                StatusBanner(status, onRetry)
            }
            Spacer(Modifier.height(4.dp))
            if (filtered.isEmpty()) {
                when {
                    favoritesOnly -> EmptyState(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = "Sin favoritos en vivo",
                        message = "Abre un canal, pulsa OK y elige «Añadir a favoritos» para verlo aquí.",
                        actionLabel = "Ver todos los canales",
                        onAction = { selectCategory(null) },
                        actionFocusRequester = emptyActionFocus,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                    else -> EmptyState(
                        icon = LumoIcons.LiveTv,
                        title = "Sin canales en esta sección",
                        message = "No hay canales en esta sección. Prueba con otra categoría o vuelve a todos.",
                        actionLabel = "Ver todos los canales",
                        onAction = { selectCategory(null) },
                        actionFocusRequester = emptyActionFocus,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(236.dp),
                    state = ui.gridState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                ) {
                    itemsIndexed(filtered, key = { _, c -> c.id }) { index, ch ->
                        ChannelCard(
                            channel = ch,
                            number = index + 1,
                            epg = catalog.epg[ch.tvgId],
                            nowMs = now,
                            isFavorite = ch.id in favorites,
                            onClick = {
                                ui.lastPlayedId = ch.id
                                onPlay(ch, filtered, index)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            focusRequester = when {
                                ch.id == restoreId -> restoreFocus
                                index == 0 -> gridFirst
                                index == initialGridIndex -> restoredFirst
                                else -> null
                            }
                        )
                    }
                }
            }
        }
    }
}

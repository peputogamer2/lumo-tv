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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.lumotv.iptv.data.model.LoadStatus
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
    onRetry: () -> Unit
) {
    val live = catalog?.live.orEmpty()
    Box(Modifier.fillMaxSize().padding(top = 20.dp, bottom = 18.dp)) {
        when {
            // Carga en etapas: mientras no hay catálogo, o el catálogo aún no trae canales en vivo.
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
            catalog != null && live.isEmpty() && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog != null && live.isEmpty() && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
            catalog != null && live.isEmpty() -> EmptyState(
                LumoIcons.LiveTv,
                "Sin canales en vivo",
                "Esta lista no tiene canales en vivo.",
                actionLabel = "Actualizar lista",
                onAction = onRefresh
            )
            catalog != null -> LiveContent(catalog, live, status, favorites, onPlay, onSearch, onRetry)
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
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit
) {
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

    var selected by remember(catalog.sourceId) { mutableStateOf<String?>(null) }
    var favoritesOnly by remember(catalog.sourceId) { mutableStateOf(false) }
    var selectedSection by remember(catalog.sourceId) { mutableStateOf<LiveSection?>(null) }
    val favCount = remember(live, favorites) { live.count { it.id in favorites } }

    val filtered = remember(live, selected, selectedSection, favoritesOnly, favorites, sectionGroupSets) {
        when {
            favoritesOnly -> live.filter { it.id in favorites }
            selectedSection != null -> {
                val sectionGroups = sectionGroupSets[selectedSection?.id].orEmpty()
                live.filter { it.displayGroup in sectionGroups }
            }
            selected != null -> live.filter { it.displayGroup == selected }
            else -> live
        }
    }

    val label = when {
        favoritesOnly -> "Favoritos"
        selectedSection != null -> selectedSection?.label ?: "Todos"
        selected != null -> selected ?: "Todos"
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
    val scope = rememberCoroutineScope()

    LaunchedEffect(catalog.sourceId) {
        delay(170)
        runCatching { firstCat.requestFocus() }
    }

    fun focusGrid() {
        scope.launch {
            delay(130)
            runCatching { gridFirst.requestFocus() }
        }
    }

    // Cambia la categoría activa (o el filtro de favoritos) y lleva el foco a la primera tarjeta.
    fun selectCategory(group: String?, onlyFavorites: Boolean = false) {
        selected = group
        favoritesOnly = onlyFavorites
        selectedSection = null
        focusGrid()
    }

    // Selecciona una sección virtual (Chile, Deportes, etc.) y lleva el foco a la grilla.
    fun selectSection(section: LiveSection) {
        selected = null
        favoritesOnly = false
        selectedSection = section
        focusGrid()
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(190.dp).fillMaxHeight().padding(start = 10.dp)) {
            LazyColumn(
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
                    CatRow(
                        label = section.label,
                        count = sectionCounts[section.id] ?: 0,
                        selected = selectedSection?.id == section.id,
                        onClick = { selectSection(section) }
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
                    CatRow(
                        label = g,
                        count = counts[g] ?: 0,
                        selected = selected == g,
                        onClick = { selectCategory(g) }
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
                        onAction = { selectCategory(null) }
                    )
                    selectedSection != null || selected != null -> EmptyState(
                        icon = LumoIcons.LiveTv,
                        title = "Sin canales en esta sección",
                        message = "No hay canales en esta sección. Prueba con otra categoría o vuelve a todos.",
                        actionLabel = "Ver todos los canales",
                        onAction = { selectCategory(null) }
                    )
                    else -> EmptyState(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = "Sin favoritos en vivo",
                        message = "Abre un canal, pulsa OK y elige «Añadir a favoritos» para verlo aquí.",
                        actionLabel = "Ver todos los canales",
                        onAction = { selectCategory(null) }
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(236.dp),
                    modifier = Modifier.fillMaxSize(),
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
                            onClick = { onPlay(ch, filtered, index) },
                            modifier = Modifier.fillMaxWidth(),
                            focusRequester = if (index == 0) gridFirst else null
                        )
                    }
                }
            }
        }
    }
}

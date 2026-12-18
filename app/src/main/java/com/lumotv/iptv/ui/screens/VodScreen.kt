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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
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
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.ui.components.CategoryChip
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.ErrorPane
import com.lumotv.iptv.ui.components.LoadingPane
import com.lumotv.iptv.ui.components.PosterCard
import com.lumotv.iptv.ui.components.StatusBanner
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
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onOpen: (Channel) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit
) {
    val all = catalog?.ofKind(kind).orEmpty()
    Box(Modifier.fillMaxSize()) {
        when {
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
            catalog != null && all.isEmpty() -> EmptyState(
                if (kind == MediaKind.MOVIE) LumoIcons.Movie else LumoIcons.Series,
                if (kind == MediaKind.MOVIE) "Sin películas" else "Sin series",
                "Esta lista no incluye este tipo de contenido.",
                actionLabel = "Actualizar lista",
                onAction = onRefresh
            )
            catalog != null -> VodContent(kind, catalog, all, status, onPlay, onOpen, onSearch, onRetry)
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
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onOpen: (Channel) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit
) {
    val groups = remember(all) { all.map { it.displayGroup }.distinct() }
    var selected by remember(catalog.sourceId, kind) { mutableStateOf<String?>(null) }
    val filtered = remember(all, selected) {
        if (selected == null) all else all.filter { it.displayGroup == selected }
    }
    val firstChip = remember { FocusRequester() }
    val gridFirst = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(kind, catalog.sourceId) {
        delay(170)
        runCatching { firstChip.requestFocus() }
    }

    fun selectCategory(group: String?) {
        selected = group
        scope.launch {
            delay(130)
            runCatching { gridFirst.requestFocus() }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (kind == MediaKind.MOVIE) "Películas" else "Series", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${filtered.size} títulos · ${selected ?: "Todas las categorías"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TvButton("Buscar", onSearch, icon = Icons.Rounded.Search, primary = false)
        }
        Spacer(Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            item(key = "all") {
                CategoryChip(
                    label = "Todas",
                    selected = selected == null,
                    onClick = { selectCategory(null) },
                    focusRequester = if (selected == null) firstChip else null
                )
            }
            items(groups, key = { it }) { g ->
                CategoryChip(label = g, selected = selected == g, onClick = { selectCategory(g) })
            }
        }
        if (status is LoadStatus.Loading || status is LoadStatus.Error) {
            Spacer(Modifier.height(4.dp))
            StatusBanner(status, onRetry)
        }
        Spacer(Modifier.height(4.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
        ) {
            itemsIndexed(filtered, key = { _, c -> c.id }) { index, ch ->
                PosterCard(
                    channel = ch,
                    subtitle = ch.displayGroup,
                    onClick = { if (kind == MediaKind.SERIES) onOpen(ch) else onPlay(ch, filtered, index) },
                    modifier = Modifier.fillMaxWidth(),
                    focusRequester = if (index == 0) gridFirst else null
                )
            }
        }
    }
}
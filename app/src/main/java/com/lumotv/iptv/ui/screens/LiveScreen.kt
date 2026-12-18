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
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> ErrorPane(status.message, onRetry)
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
    val groups = remember(live) { live.map { it.displayGroup }.distinct() }
    val counts = remember(live) { live.groupingBy { it.displayGroup }.eachCount() }
    var selected by remember(catalog.sourceId) { mutableStateOf<String?>(null) }
    val filtered = remember(live, selected) {
        if (selected == null) live else live.filter { it.displayGroup == selected }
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

    fun selectCategory(group: String?) {
        selected = group
        scope.launch {
            delay(130)
            runCatching { gridFirst.requestFocus() }
        }
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(176.dp).fillMaxHeight().padding(start = 10.dp)) {
            Text(
                "Categorías",
                style = MaterialTheme.typography.labelMedium,
                color = Lumo.TextMuted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                item(key = "all") {
                    CatRow(
                        label = "Todos",
                        count = live.size,
                        selected = selected == null,
                        onClick = { selectCategory(null) },
                        focusRequester = if (selected == null) firstCat else null
                    )
                }
                itemsIndexed(groups, key = { _, g -> g }) { _, g ->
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
                        "${filtered.size} canales · ${selected ?: "Todos"}",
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
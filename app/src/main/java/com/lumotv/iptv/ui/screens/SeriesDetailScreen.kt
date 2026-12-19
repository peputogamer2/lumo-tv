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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.ui.SeriesDetailUiState
import com.lumotv.iptv.ui.components.CategoryChip
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.InfoPill
import com.lumotv.iptv.ui.components.LumoProgressBar
import com.lumotv.iptv.ui.components.RemoteImage
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.components.SynopsisOverlay
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesDetailScreen(
    series: Channel,
    repo: CatalogRepository,
    progress: Map<String, PlaybackProgress> = emptyMap(),
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    favorites: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onAddToFolder: (Channel) -> Unit = {},
    uiState: SeriesDetailUiState = remember { SeriesDetailUiState() }
) {
    val ui = uiState
    var reload by remember(series.id) { mutableStateOf(0) }
    var showSynopsis by remember(series.id) { mutableStateOf(false) }
    val selectedSeasonFocus = remember { FocusRequester() }
    val firstEp = remember { FocusRequester() }
    val restoredEpFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val emptyEpFocus = remember { FocusRequester() }
    val synopsisFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val restoredEpIndex = remember { ui.episodeListState.firstVisibleItemIndex }

    // Solo pide episodios al repo si aún no están cargados para esta serie; al volver del
    // reproductor se reutilizan los episodios y la temporada guardados en el holder de UI.
    LaunchedEffect(series.id, reload) {
        if (ui.episodes != null && reload == 0) return@LaunchedEffect
        ui.error = null
        if (reload > 0) ui.episodes = null
        runCatching { repo.seriesEpisodes(series) }
            .onSuccess { list ->
                ui.episodes = list
                repo.restoreEpisode(list)
                val available = list.map { it.season }.distinct()
                if (ui.season != null && ui.season !in available) ui.season = null
            }
            .onFailure { ui.error = it.message?.take(120) ?: "No se pudieron cargar los episodios" }
    }

    val episodes = ui.episodes
    val error = ui.error
    val season = ui.season
    val seasons = remember(episodes) { episodes.orEmpty().map { it.season }.distinct().sorted() }
    val filtered = remember(episodes, season) {
        episodes.orEmpty().filter { season == null || it.season == season }
    }

    // Foco inicial al entrar o volver: en la temporada seleccionada si hay varias, en el
    // episodio restaurado/primero, o en la acción de "sin episodios". Nunca queda sin foco.
    LaunchedEffect(episodes, seasons.size) {
        when {
            episodes == null -> Unit
            episodes.isEmpty() -> {
                delay(170)
                runCatching { emptyEpFocus.requestFocus() }
            }
            else -> {
                delay(180)
                val target = when {
                    seasons.size > 1 -> selectedSeasonFocus
                    restoredEpIndex == 0 -> firstEp
                    else -> restoredEpFocus
                }
                runCatching { target.requestFocus() }.onFailure {
                    val epTarget = if (restoredEpIndex == 0) firstEp else restoredEpFocus
                    runCatching { epTarget.requestFocus() }
                        .onFailure { runCatching { firstEp.requestFocus() } }
                }
            }
        }
    }

    LaunchedEffect(error) {
        if (error != null) {
            delay(170)
            runCatching { retryFocus.requestFocus() }
        }
    }

    fun selectSeason(next: Int?) {
        ui.season = next
        scope.launch {
            runCatching { ui.episodeListState.scrollToItem(0) }
            delay(130)
            runCatching { firstEp.requestFocus() }
        }
    }

    Row(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Column(Modifier.width(172.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).background(Lumo.SurfaceHigh)) {
                RemoteImage(
                    url = series.logo,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    fallback = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(LumoIcons.Series, contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(40.dp))
                        }
                    }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (series.year.isNotBlank()) InfoPill(series.year)
                if (series.rating.isNotBlank()) InfoPill("★ ${series.rating.take(3)}", color = Lumo.Warn)
            }
        }
        Spacer(Modifier.width(22.dp))
        Column(Modifier.weight(1f).fillMaxSize()) {
            Text(series.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(series.displayGroup, style = MaterialTheme.typography.bodySmall, color = Lumo.Accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (series.plot.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    series.plot,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Lumo.TextSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            val isFavorite = series.id in favorites
            // FlowRow: si el ancho no alcanza (p. ej. 960x540 o fuente grande), los botones bajan
            // a otra fila sin desbordar. Ninguno de estos botones pide el foco inicial.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvButton(
                    text = if (isFavorite) "En favoritos ✓" else "Añadir a favoritos",
                    onClick = { onToggleFavorite(series.id) },
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    primary = false
                )
                TvButton(
                    text = "Añadir a carpeta",
                    onClick = { onAddToFolder(series) },
                    icon = Icons.Rounded.Add,
                    primary = false
                )
                if (series.plot.isNotBlank()) {
                    TvButton(
                        text = "Sinopsis",
                        onClick = { showSynopsis = true },
                        icon = Icons.Rounded.Info,
                        primary = false,
                        focusRequester = synopsisFocus
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            when {
                error != null -> Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Lumo.Danger, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No se pudieron cargar los episodios", style = MaterialTheme.typography.titleMedium)
                    Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Lumo.TextMuted)
                    Spacer(Modifier.height(12.dp))
                    TvButton("Reintentar", { reload++ }, icon = Icons.Rounded.Refresh, focusRequester = retryFocus)
                }
                episodes == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spinner(size = 30.dp)
                        Text("Cargando episodios…", style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary)
                    }
                }
                episodes.isNullOrEmpty() -> EmptyState(
                    icon = LumoIcons.Series,
                    title = "Sin episodios",
                    message = "Esta serie no tiene episodios disponibles.",
                    actionLabel = "Reintentar",
                    onAction = { reload++ },
                    actionFocusRequester = emptyEpFocus,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Episodios · ${filtered.size}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (seasons.size > 1) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(
                            state = ui.seasonListState,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            item(key = "all") {
                                CategoryChip(
                                    label = "Todas",
                                    selected = season == null,
                                    onClick = { selectSeason(null) },
                                    focusRequester = if (season == null) selectedSeasonFocus else null
                                )
                            }
                            items(seasons, key = { it }) { s ->
                                CategoryChip(
                                    label = "Temporada $s",
                                    selected = season == s,
                                    onClick = { selectSeason(s) },
                                    focusRequester = if (season == s) selectedSeasonFocus else null
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        state = ui.episodeListState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, c -> c.id }) { index, ep ->
                            EpisodeRow(
                                ep = ep,
                                onClick = { onPlay(ep, filtered, index) },
                                focusRequester = when {
                                    index == 0 -> firstEp
                                    index == restoredEpIndex -> restoredEpFocus
                                    else -> null
                                },
                                progress = progress[ep.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSynopsis) {
        SynopsisOverlay(
            title = series.name,
            plot = series.plot,
            year = series.year,
            rating = series.rating,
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

@Composable
private fun EpisodeRow(
    ep: Channel,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
    progress: Float? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.02f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(if (focused) Lumo.Accent else Lumo.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    ep.episode.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (focused) Lumo.OnAccent else Lumo.TextSecondary
                )
            }
            Column(Modifier.weight(1f)) {
                Text(ep.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (ep.plot.isNotBlank()) {
                    Text(ep.plot, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (progress != null) {
                    Spacer(Modifier.height(6.dp))
                    LumoProgressBar(fraction = progress, modifier = Modifier.fillMaxWidth())
                }
            }
            if (ep.duration.isNotBlank() || progress != null) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (progress != null) {
                        Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                    }
                    if (ep.duration.isNotBlank()) {
                        Text(ep.duration, style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted)
                    }
                }
            }
        }
    }
}

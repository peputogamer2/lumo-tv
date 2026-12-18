package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.lumotv.iptv.ui.components.CategoryChip
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.InfoPill
import com.lumotv.iptv.ui.components.LumoProgressBar
import com.lumotv.iptv.ui.components.RemoteImage
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SeriesDetailScreen(
    series: Channel,
    repo: CatalogRepository,
    progress: Map<String, PlaybackProgress> = emptyMap(),
    onPlay: (Channel, List<Channel>, Int) -> Unit
) {
    var episodes by remember(series.id) { mutableStateOf<List<Channel>?>(null) }
    var error by remember(series.id) { mutableStateOf<String?>(null) }
    var reload by remember(series.id) { mutableStateOf(0) }
    var season by remember(series.id) { mutableStateOf<Int?>(null) }
    val firstSeasonChip = remember { FocusRequester() }
    val firstEp = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(series.id, reload) {
        episodes = null
        error = null
        runCatching { repo.seriesEpisodes(series) }
            .onSuccess { list ->
                episodes = list
                season = null
            }
            .onFailure { error = it.message?.take(120) ?: "No se pudieron cargar los episodios" }
    }

    val seasons = remember(episodes) { episodes.orEmpty().map { it.season }.distinct().sorted() }
    val filtered = remember(episodes, season) {
        episodes.orEmpty().filter { season == null || it.season == season }
    }

    LaunchedEffect(episodes, seasons.size) {
        if (!episodes.isNullOrEmpty()) {
            delay(180)
            runCatching { (if (seasons.size > 1 && season == null) firstSeasonChip else firstEp).requestFocus() }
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
            Text(series.displayGroup, style = MaterialTheme.typography.bodySmall, color = Lumo.Accent)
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
            Spacer(Modifier.height(12.dp))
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
                    TvButton("Reintentar", { reload++ }, icon = Icons.Rounded.Refresh)
                }
                episodes == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spinner(size = 30.dp)
                        Text("Cargando episodios…", style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary)
                    }
                }
                episodes.isNullOrEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Esta serie no tiene episodios disponibles.", style = MaterialTheme.typography.bodyMedium)
                }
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
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            item(key = "all") {
                                CategoryChip(
                                    label = "Todas",
                                    selected = season == null,
                                    onClick = {
                                        season = null
                                        scope.launch { delay(130); runCatching { firstEp.requestFocus() } }
                                    },
                                    focusRequester = if (season == null) firstSeasonChip else null
                                )
                            }
                            items(seasons, key = { it }) { s ->
                                CategoryChip(
                                    label = "Temporada $s",
                                    selected = season == s,
                                    onClick = {
                                        season = s
                                        scope.launch { delay(130); runCatching { firstEp.requestFocus() } }
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, c -> c.id }) { index, ep ->
                            EpisodeRow(
                                ep = ep,
                                onClick = { onPlay(ep, filtered, index) },
                                focusRequester = if (index == 0) firstEp else null,
                                progress = progress[ep.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                            )
                        }
                    }
                }
            }
        }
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
package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.ui.Route
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.LoadingPane
import com.lumotv.iptv.ui.components.PosterCard
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.components.RemoteImage
import com.lumotv.iptv.ui.components.SectionTitle
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.kindLabel
import com.lumotv.iptv.ui.theme.Dimens
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    catalog: Catalog?,
    sourcesCount: Int,
    status: LoadStatus,
    recents: List<Channel>,
    onOpen: (Channel) -> Unit,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onNavigate: (Route) -> Unit,
    onAddM3u: () -> Unit,
    onAddXtream: () -> Unit,
    onRetry: () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(horizontal = Dimens.ScreenPad, vertical = 20.dp)) {
        when {
            sourcesCount == 0 -> Onboarding(onAddM3u, onAddXtream)
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No se pudo cargar tu lista", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                StatusBanner(status, onRetry, Modifier.widthIn(max = 560.dp))
                Spacer(Modifier.height(16.dp))
                com.lumotv.iptv.ui.components.TvButton("Ir a Ajustes", { onNavigate(Route.Settings) }, primary = false)
            }
            catalog == null -> LoadingPane("Preparando tu TV…")
            catalog.live.isEmpty() && catalog.movies.isEmpty() && catalog.series.isEmpty() ->
                EmptyState(LumoIcons.LiveTv, "Lista vacía", "La lista se cargó pero no contiene canales.", actionLabel = "Ir a Ajustes", onAction = { onNavigate(Route.Settings) })
            else -> HomeContent(catalog, recents, status, onOpen, onPlay, onNavigate, onRetry)
        }
    }
}

@Composable
private fun Onboarding(onAddM3u: () -> Unit, onAddXtream: () -> Unit) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { firstFocus.requestFocus() }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text("Bienvenido a LUMO TV", style = MaterialTheme.typography.headlineMedium, color = Lumo.Accent)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tu televisión, tus listas. Agrega una lista M3U o una cuenta Xtream Codes y empieza a ver en segundos.",
            style = MaterialTheme.typography.bodyLarge,
            color = Lumo.TextSecondary,
            modifier = Modifier.widthIn(max = 640.dp)
        )
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BigActionCard(
                title = "Lista M3U",
                subtitle = "Pega la URL de tu lista (get.php o .m3u)",
                icon = LumoIcons.LiveTv,
                onClick = onAddM3u,
                modifier = Modifier.width(320.dp),
                focusRequester = firstFocus
            )
            BigActionCard(
                title = "Xtream Codes",
                subtitle = "Servidor + usuario + contraseña",
                icon = LumoIcons.Movie,
                onClick = onAddXtream,
                modifier = Modifier.width(320.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            "También puedes importar un archivo .m3u desde Ajustes  ·  ¿URL larga? Escríbela desde tu celular con el portal que aparece al agregar la lista.",
            style = MaterialTheme.typography.bodySmall,
            color = Lumo.TextMuted
        )
    }
}

@Composable
private fun BigActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.height(158.dp),
        shape = RoundedCornerShape(18.dp),
        focusedScale = 1.04f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (focused) Lumo.OnAccent else Lumo.Accent, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeContent(
    catalog: Catalog,
    recents: List<Channel>,
    status: LoadStatus,
    onOpen: (Channel) -> Unit,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onNavigate: (Route) -> Unit,
    onRetry: () -> Unit
) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(20_000)
            value = System.currentTimeMillis()
        }
    }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(catalog.sourceId) {
        delay(180)
        runCatching { firstFocus.requestFocus() }
    }
    val hero = recents.firstOrNull() ?: catalog.live.firstOrNull() ?: catalog.movies.firstOrNull() ?: catalog.series.firstOrNull()

    Column(Modifier.fillMaxSize()) {
        if (status is LoadStatus.Loading || status is LoadStatus.Error) {
            StatusBanner(status, onRetry, Modifier.fillMaxWidth().padding(bottom = 10.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            if (hero != null) {
                item(key = "hero") {
                    HeroBanner(
                        hero = hero,
                        catalog = catalog,
                        isRecent = recents.isNotEmpty(),
                        onPlay = {
                            val list = when (hero.kind) {
                                MediaKind.LIVE -> catalog.live
                                MediaKind.MOVIE -> catalog.movies
                                else -> emptyList()
                            }
                            val idx = list.indexOfFirst { it.id == hero.id }.coerceAtLeast(0)
                            if (hero.kind == MediaKind.SERIES) onOpen(hero) else onPlay(hero, list.ifEmpty { listOf(hero) }, idx)
                        },
                        focusRequester = firstFocus
                    )
                }
            }
            if (recents.isNotEmpty()) {
                item(key = "recents") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Continuar viendo")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            items(recents, key = { it.id }) { ch ->
                                RecentCard(channel = ch, subtitle = ch.displayGroup, onClick = { onOpen(ch) })
                            }
                        }
                    }
                }
            }
            if (catalog.movies.isNotEmpty()) {
                item(key = "movies") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Películas", actionLabel = "Ver todas ›", onAction = { onNavigate(Route.Movies) })
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(catalog.movies.take(24), key = { _, c -> c.id }) { idx, ch ->
                                PosterCard(
                                    channel = ch,
                                    onClick = { onPlay(ch, catalog.movies, idx) },
                                    modifier = Modifier.width(148.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (catalog.series.isNotEmpty()) {
                item(key = "series") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Series", actionLabel = "Ver todas ›", onAction = { onNavigate(Route.Series) })
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(catalog.series.take(24), key = { _, c -> c.id }) { _, ch ->
                                PosterCard(
                                    channel = ch,
                                    onClick = { onOpen(ch) },
                                    modifier = Modifier.width(148.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (catalog.live.isNotEmpty()) {
                item(key = "live") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("TV en vivo", actionLabel = "Ver canales ›", onAction = { onNavigate(Route.Live) })
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(catalog.live.take(20), key = { _, c -> c.id }) { idx, ch ->
                                RecentCard(
                                    channel = ch,
                                    subtitle = catalog.epg[ch.tvgId]?.current?.title ?: ch.displayGroup,
                                    onClick = { onPlay(ch, catalog.live, idx) }
                                )
                            }
                        }
                    }
                }
            }
            item(key = "hint") {
                Text(
                    "D-pad: moverse  ·  OK: seleccionar  ·  Atrás: volver",
                    style = MaterialTheme.typography.labelSmall,
                    color = Lumo.TextMuted
                )
            }
        }
    }
}

@Composable
private fun HeroBanner(
    hero: Channel,
    catalog: Catalog,
    isRecent: Boolean,
    onPlay: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val subtitle = when (hero.kind) {
        MediaKind.LIVE -> catalog.epg[hero.tvgId]?.current?.title ?: hero.displayGroup
        MediaKind.MOVIE -> listOf(hero.year, hero.displayGroup).filter { it.isNotBlank() }.joinToString(" · ")
        else -> hero.displayGroup
    }
    FocusableSurface(
        onClick = onPlay,
        modifier = Modifier.fillMaxWidth().height(196.dp),
        shape = RoundedCornerShape(18.dp),
        focusedScale = 1.012f,
        background = Lumo.Surface,
        focusedBackground = Lumo.Surface,
        focusRequester = focusRequester
    ) { focused ->
        Box(Modifier.fillMaxSize()) {
            RemoteImage(
                url = hero.logo,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                fallback = { Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Lumo.BgTop, Lumo.Surface)))) }
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(Lumo.Bg.copy(alpha = 0.97f), Lumo.Bg.copy(alpha = 0.78f), Lumo.Bg.copy(alpha = 0.15f))
                    )
                )
            )
            Column(
                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 26.dp, vertical = 18.dp).widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Lumo.AccentSoft).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(kindLabel(hero.kind), style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                    }
                    if (isRecent) {
                        Text("CONTINUAR VIENDO", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted, letterSpacing = 1.5.sp)
                    }
                }
                Text(hero.name, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Lumo.Accent).padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Lumo.OnAccent, modifier = Modifier.size(18.dp))
                            Text(
                                if (hero.kind == MediaKind.SERIES) "Ver episodios" else "Ver ahora",
                                style = MaterialTheme.typography.labelLarge,
                                color = Lumo.OnAccent
                            )
                        }
                    }
                    Text("OK para reproducir", style = MaterialTheme.typography.labelSmall, color = if (focused) Lumo.Accent else Lumo.TextMuted)
                }
            }
        }
    }
}
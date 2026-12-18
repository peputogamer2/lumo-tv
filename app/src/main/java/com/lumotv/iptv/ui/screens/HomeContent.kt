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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SectionRef
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.update.AppRelease
import com.lumotv.iptv.ui.FavoritesTab
import com.lumotv.iptv.ui.HomeUiState
import com.lumotv.iptv.ui.Route
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.FolderGlyph
import com.lumotv.iptv.ui.components.FolderHeartButton
import com.lumotv.iptv.ui.components.FolderQuickCard
import com.lumotv.iptv.ui.components.LoadingPane
import com.lumotv.iptv.ui.components.PosterCard
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.components.RemoteImage
import com.lumotv.iptv.ui.components.SectionTitle
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.components.kindLabel
import com.lumotv.iptv.ui.theme.Dimens
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay

// Contenido principal de Inicio: cuentas, secciones, favoritos, carpetas y continuar viendo.

@Composable
internal fun HomeContent(
    catalog: Catalog,
    sources: List<PlaylistSource>,
    activeSourceId: String?,
    recents: List<Channel>,
    progress: Map<String, PlaybackProgress>,
    status: LoadStatus,
    onOpen: (Channel) -> Unit,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onNavigate: (Route) -> Unit,
    onSwitchSource: (String) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    favorites: Set<String>,
    favoriteSections: Set<String>,
    onOpenFavorites: (FavoritesTab) -> Unit,
    onOpenFavoriteSection: (SectionRef) -> Unit,
    updateAvailable: AppRelease?,
    updateDownloading: Boolean,
    onUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    folders: List<Folder>,
    favoriteFolders: Set<String>,
    onOpenFolder: (String) -> Unit,
    onToggleFolderFavorite: (String) -> Unit,
    homeState: HomeUiState
) {
    val firstFocus = remember { FocusRequester() }
    val restoreFocus = remember { FocusRequester() }
    val hero = recents.firstOrNull() ?: catalog.live.firstOrNull() ?: catalog.movies.firstOrNull() ?: catalog.series.firstOrNull()
    val restoreKey = homeState.lastFocusKey?.takeIf { it != "hero" }

    fun trackFocus(key: String): Modifier = Modifier.onFocusChanged { if (it.isFocused) homeState.lastFocusKey = key }
    fun focusFor(key: String): FocusRequester? = if (key == restoreKey) restoreFocus else null

    // Foco al entrar/volver: si había un elemento enfocado se restaura ese; si no, el héroe.
    LaunchedEffect(catalog.sourceId, homeState.pendingHeroFocus) {
        delay(180)
        val key = homeState.lastFocusKey
        if (homeState.pendingHeroFocus || key == null || key == "hero") {
            homeState.pendingHeroFocus = false
            runCatching { firstFocus.requestFocus() }
        } else {
            runCatching { restoreFocus.requestFocus() }.onFailure {
                runCatching { firstFocus.requestFocus() }
            }
        }
    }

    // Si el banner de actualización desaparece (Después o al terminar la descarga), devolver
    // el foco al héroe en vez de dejarlo perdido.
    var hadUpdateBanner by remember { mutableStateOf(updateAvailable != null) }
    LaunchedEffect(updateAvailable) {
        val hasNow = updateAvailable != null
        if (hadUpdateBanner && !hasNow) {
            homeState.lastFocusKey = "hero"
            delay(160)
            runCatching { firstFocus.requestFocus() }
        }
        hadUpdateBanner = hasNow
    }

    val orderedFolders = remember(folders, favoriteFolders) {
        folders.sortedWith(
            compareByDescending<Folder> { it.id in favoriteFolders }.thenBy { it.name.lowercase() }
        )
    }
    val folderCountLabel = when (folders.size) {
        0 -> "Sin carpetas"
        1 -> "1 carpeta"
        else -> "${folders.size} carpetas"
    }

    val resumeItems = remember(recents, progress) {
        recents.mapNotNull { ch ->
            val p = progress[ch.id] ?: return@mapNotNull null
            if (p.canResume || p.fraction >= 0.02f) ch to p else null
        }.sortedByDescending { it.second.updatedAt }
    }
    val recentRest = remember(recents, resumeItems) {
        val shown = resumeItems.mapTo(HashSet()) { it.first.id }
        recents.filterNot { it.id in shown }
    }
    val resumeChannels = remember(resumeItems) { resumeItems.map { it.first } }

    // Listas exactas que muestran las filas de Inicio: el zapping (◀ ▶) queda dentro de esa fila.
    val liveRow = remember(catalog.live) { catalog.live.take(20) }
    val movieRow = remember(catalog.movies) { catalog.movies.take(24) }

    val favLiveCount = remember(catalog, favorites) { catalog.live.count { it.id in favorites } }
    val favMovieCount = remember(catalog, favorites) { catalog.movies.count { it.id in favorites } }
    val favSeriesCount = remember(catalog, favorites) { catalog.series.count { it.id in favorites } }
    val favTotal = favLiveCount + favMovieCount + favSeriesCount
    val favTotalLabel = when (favTotal) {
        0 -> "Sin guardados"
        1 -> "1 guardado"
        else -> "$favTotal guardados"
    }
    val sectionEntries = remember(favoriteSections, catalog.sourceId) {
        favoriteSectionEntries(favoriteSections, catalog.sourceId)
    }

    // Reproduce dentro de la fila visible: canales/películas usan como cola la lista de esa fila.
    fun playInRow(ch: Channel, rowChannels: List<Channel>) {
        when (ch.kind) {
            MediaKind.LIVE, MediaKind.MOVIE -> {
                val queue = rowChannels.filter { it.kind == ch.kind }
                val idx = queue.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
                onPlay(ch, queue.ifEmpty { listOf(ch) }, idx)
            }
            else -> onOpen(ch)
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (status is LoadStatus.Loading || status is LoadStatus.Error) {
            StatusBanner(status, onRetry, Modifier.fillMaxWidth().padding(bottom = 10.dp))
        }
        LazyColumn(
            state = homeState.listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            if (updateAvailable != null) {
                item(key = "update-banner") {
                    UpdateBanner(
                        release = updateAvailable,
                        downloading = updateDownloading,
                        onUpdate = onUpdate,
                        onDismiss = onDismissUpdate
                    )
                }
            }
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
                        focusRequester = firstFocus,
                        modifier = trackFocus("hero")
                    )
                }
            }
            if (resumeItems.isNotEmpty()) {
                item(key = "continue") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Continuar viendo")
                        LazyRow(state = homeState.rowState("continue"), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            items(resumeItems, key = { it.first.id }) { (ch, p) ->
                                val frac = p.fraction.coerceIn(0f, 1f)
                                val fkey = "resume:${ch.id}"
                                RecentCard(
                                    channel = ch,
                                    subtitle = resumeSubtitle(ch, frac),
                                    onClick = { playInRow(ch, resumeChannels) },
                                    modifier = trackFocus(fkey),
                                    focusRequester = focusFor(fkey),
                                    progress = frac
                                )
                            }
                        }
                    }
                }
            }
            if (recentRest.isNotEmpty()) {
                item(key = "recents") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Recientes")
                        LazyRow(state = homeState.rowState("recents"), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            items(recentRest, key = { it.id }) { ch ->
                                val fkey = "recent:${ch.id}"
                                RecentCard(
                                    channel = ch,
                                    subtitle = ch.displayGroup,
                                    onClick = { playInRow(ch, recentRest) },
                                    modifier = trackFocus(fkey),
                                    focusRequester = focusFor(fkey)
                                )
                            }
                        }
                    }
                }
            }
            item(key = "sections") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle("Secciones")
                    LazyRow(state = homeState.rowState("sections"), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                        item(key = "sec-live") {
                            ShortcutCard(
                                title = "TV en vivo",
                                subtitle = shortcutCount(catalog.live.size, "canal", "canales", "Sin canales", status),
                                icon = LumoIcons.LiveTv,
                                onClick = { onNavigate(Route.Live) },
                                modifier = trackFocus("sec:live"),
                                focusRequester = if (hero == null) firstFocus else focusFor("sec:live")
                            )
                        }
                        item(key = "sec-movies") {
                            ShortcutCard(
                                title = "Películas",
                                subtitle = shortcutCount(catalog.movies.size, "película", "películas", "Sin películas", status),
                                icon = LumoIcons.Movie,
                                onClick = { onNavigate(Route.Movies) },
                                modifier = trackFocus("sec:movies"),
                                focusRequester = focusFor("sec:movies")
                            )
                        }
                        item(key = "sec-series") {
                            ShortcutCard(
                                title = "Series",
                                subtitle = shortcutCount(catalog.series.size, "serie", "series", "Sin series", status),
                                icon = LumoIcons.Series,
                                onClick = { onNavigate(Route.Series) },
                                modifier = trackFocus("sec:series"),
                                focusRequester = focusFor("sec:series")
                            )
                        }
                        item(key = "sec-folders") {
                            ShortcutCard(
                                title = "Carpetas",
                                subtitle = folderCountLabel,
                                icon = FolderGlyph,
                                onClick = { onNavigate(Route.Folders) },
                                modifier = trackFocus("sec:folders"),
                                focusRequester = focusFor("sec:folders")
                            )
                        }
                        item(key = "sec-fav") {
                            ShortcutCard(
                                title = "Favoritos",
                                subtitle = favTotalLabel,
                                icon = Icons.Rounded.Favorite,
                                onClick = { onOpenFavorites(FavoritesTab.ALL) },
                                modifier = trackFocus("sec:fav"),
                                focusRequester = focusFor("sec:fav")
                            )
                        }
                        item(key = "sec-search") {
                            ShortcutCard(
                                title = "Buscar",
                                subtitle = "En toda tu lista",
                                icon = Icons.Rounded.Search,
                                onClick = onSearch,
                                modifier = trackFocus("sec:search"),
                                focusRequester = focusFor("sec:search")
                            )
                        }
                    }
                }
            }
            if (favTotal > 0 || sectionEntries.isNotEmpty()) {
                item(key = "favorites-quick") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle(
                            "Favoritos",
                            actionLabel = "Ver todos ›",
                            onAction = { onOpenFavorites(FavoritesTab.ALL) }
                        )
                        LazyRow(state = homeState.rowState("favorites"), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            if (favLiveCount > 0) {
                                item(key = "fav-live") {
                                    ShortcutCard(
                                        title = "Canales",
                                        subtitle = favCountText(favLiveCount, "canal", "canales"),
                                        icon = LumoIcons.LiveTv,
                                        onClick = { onOpenFavorites(FavoritesTab.LIVE) },
                                        modifier = trackFocus("fav:live"),
                                        focusRequester = focusFor("fav:live")
                                    )
                                }
                            }
                            if (favMovieCount > 0) {
                                item(key = "fav-movies") {
                                    ShortcutCard(
                                        title = "Películas",
                                        subtitle = favCountText(favMovieCount, "película", "películas"),
                                        icon = LumoIcons.Movie,
                                        onClick = { onOpenFavorites(FavoritesTab.MOVIE) },
                                        modifier = trackFocus("fav:movie"),
                                        focusRequester = focusFor("fav:movie")
                                    )
                                }
                            }
                            if (favSeriesCount > 0) {
                                item(key = "fav-series") {
                                    ShortcutCard(
                                        title = "Series",
                                        subtitle = favCountText(favSeriesCount, "serie", "series"),
                                        icon = LumoIcons.Series,
                                        onClick = { onOpenFavorites(FavoritesTab.SERIES) },
                                        modifier = trackFocus("fav:series"),
                                        focusRequester = focusFor("fav:series")
                                    )
                                }
                            }
                            items(sectionEntries, key = { "favsec-${it.key}" }) { entry ->
                                val fkey = "favsec:${entry.key}"
                                ShortcutCard(
                                    title = entry.title,
                                    subtitle = entry.typeLabel,
                                    icon = Icons.Rounded.Favorite,
                                    onClick = { onOpenFavoriteSection(entry.ref) },
                                    modifier = trackFocus(fkey),
                                    focusRequester = focusFor(fkey)
                                )
                            }
                        }
                    }
                }
            }
            if (folders.isNotEmpty()) {
                item(key = "folders") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle(
                            "Carpetas",
                            actionLabel = "Ver todas ›",
                            onAction = { onNavigate(Route.Folders) }
                        )
                        LazyRow(state = homeState.rowState("folders"), horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            items(orderedFolders, key = { "home-folder-${it.id}" }) { folder ->
                                val fkey = "folder:${folder.id}"
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FolderQuickCard(
                                        folder = folder,
                                        favorite = false,
                                        onClick = { onOpenFolder(folder.id) },
                                        modifier = Modifier.width(196.dp).height(68.dp).then(trackFocus(fkey)),
                                        focusRequester = focusFor(fkey)
                                    )
                                    FolderHeartButton(
                                        isFavorite = folder.id in favoriteFolders,
                                        onClick = { onToggleFolderFavorite(folder.id) }
                                    )
                                }
                            }
                            item(key = "home-folder-all") {
                                ShortcutCard(
                                    title = "Ver todas",
                                    subtitle = folderCountLabel,
                                    icon = FolderGlyph,
                                    onClick = { onNavigate(Route.Folders) },
                                    modifier = trackFocus("sec:folders-all"),
                                    focusRequester = focusFor("sec:folders-all")
                                )
                            }
                        }
                    }
                }
            }
            if (sources.isNotEmpty()) {
                item(key = "accounts") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Tus cuentas", actionLabel = "Ver cuentas ›", onAction = { onNavigate(Route.Accounts) })
                        LazyRow(state = homeState.rowState("accounts"), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(sources, key = { _, s -> s.id }) { _, source ->
                                val isActive = source.id == (activeSourceId ?: sources.firstOrNull()?.id)
                                val activeCatalog = if (isActive && catalog.sourceId == source.id) catalog else null
                                val fkey = "account:${source.id}"
                                AccountCard(
                                    source = source,
                                    isActive = isActive,
                                    catalog = activeCatalog,
                                    loading = isActive && status is LoadStatus.Loading,
                                    onClick = {
                                        if (isActive) onNavigate(Route.Accounts) else onSwitchSource(source.id)
                                    },
                                    modifier = trackFocus(fkey),
                                    focusRequester = focusFor(fkey)
                                )
                            }
                        }
                    }
                }
            }
            if (catalog.movies.isNotEmpty()) {
                item(key = "movies") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Películas", actionLabel = "Ver todas ›", onAction = { onNavigate(Route.Movies) })
                        LazyRow(state = homeState.rowState("movies"), horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(movieRow, key = { _, c -> c.id }) { idx, ch ->
                                val fkey = "movie:${ch.id}"
                                PosterCard(
                                    channel = ch,
                                    onClick = { onPlay(ch, movieRow, idx) },
                                    modifier = Modifier.width(148.dp).then(trackFocus(fkey)),
                                    focusRequester = focusFor(fkey),
                                    progress = progress[ch.id]?.fraction?.coerceIn(0f, 1f) ?: 0f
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
                        LazyRow(state = homeState.rowState("series"), horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(catalog.series.take(24), key = { _, c -> c.id }) { _, ch ->
                                val fkey = "series:${ch.id}"
                                PosterCard(
                                    channel = ch,
                                    onClick = { onOpen(ch) },
                                    modifier = Modifier.width(148.dp).then(trackFocus(fkey)),
                                    focusRequester = focusFor(fkey),
                                    progress = progress[ch.id]?.fraction?.coerceIn(0f, 1f) ?: 0f
                                )
                            }
                        }
                    }
                }
            }
            if (catalog.movies.isEmpty() && catalog.series.isEmpty() && status is LoadStatus.Loading) {
                item(key = "vod-loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Lumo.Surface)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Spinner(size = 18.dp)
                        Text("Cargando películas y series…", style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary)
                    }
                }
            }
            if (catalog.live.isNotEmpty()) {
                item(key = "live") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("TV en vivo", actionLabel = "Ver canales ›", onAction = { onNavigate(Route.Live) })
                        LazyRow(state = homeState.rowState("live"), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                            itemsIndexed(liveRow, key = { _, c -> c.id }) { idx, ch ->
                                val fkey = "live:${ch.id}"
                                RecentCard(
                                    channel = ch,
                                    subtitle = catalog.epg[ch.tvgId]?.current?.title ?: ch.displayGroup,
                                    onClick = { onPlay(ch, liveRow, idx) },
                                    modifier = trackFocus(fkey),
                                    focusRequester = focusFor(fkey)
                                )
                            }
                        }
                    }
                }
            }
            item(key = "hint") {
                Text(
                    "D-pad: moverse  ·  OK: seleccionar  ·  Atrás: buscar  ·  Atrás ×2: salir",
                    style = MaterialTheme.typography.labelSmall,
                    color = Lumo.TextMuted
                )
            }
        }
    }
}

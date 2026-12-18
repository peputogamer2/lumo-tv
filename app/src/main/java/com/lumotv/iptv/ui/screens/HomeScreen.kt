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

@Composable
fun HomeScreen(
    catalog: Catalog?,
    sources: List<PlaylistSource>,
    activeSourceId: String?,
    status: LoadStatus,
    recents: List<Channel>,
    progress: Map<String, PlaybackProgress>,
    onOpen: (Channel) -> Unit,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onNavigate: (Route) -> Unit,
    onAddM3u: () -> Unit,
    onAddXtream: () -> Unit,
    onSwitchSource: (String) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    favorites: Set<String> = emptySet(),
    favoriteSections: Set<String> = emptySet(),
    onOpenFavorites: (FavoritesTab) -> Unit = { onNavigate(Route.Favorites) },
    onOpenFavoriteSection: (SectionRef) -> Unit = {},
    updateAvailable: AppRelease? = null,
    updateDownloading: Boolean = false,
    onUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    folders: List<Folder> = emptyList(),
    favoriteFolders: Set<String> = emptySet(),
    onOpenFolder: (String) -> Unit = {},
    onToggleFolderFavorite: (String) -> Unit = {},
    homeState: HomeUiState = remember { HomeUiState() },
    exitHint: Boolean = false
) {
    Box(Modifier.fillMaxSize().padding(horizontal = Dimens.ScreenPad, vertical = 20.dp)) {
        when {
            sources.isEmpty() -> Onboarding(onAddM3u, onAddXtream)
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> ErrorPanel(
                status = status,
                onRetry = onRetry,
                onGoSettings = { onNavigate(Route.Settings) }
            )
            catalog == null -> LoadingPane("Preparando tu TV…")
            catalog.live.isEmpty() && catalog.movies.isEmpty() && catalog.series.isEmpty() && status !is LoadStatus.Loading ->
                EmptyCatalog(onGoSettings = { onNavigate(Route.Settings) })
            else -> HomeContent(
                catalog = catalog,
                sources = sources,
                activeSourceId = activeSourceId,
                recents = recents,
                progress = progress,
                status = status,
                onOpen = onOpen,
                onPlay = onPlay,
                onNavigate = onNavigate,
                onSwitchSource = onSwitchSource,
                onSearch = onSearch,
                onRetry = onRetry,
                favorites = favorites,
                favoriteSections = favoriteSections,
                onOpenFavorites = onOpenFavorites,
                onOpenFavoriteSection = onOpenFavoriteSection,
                updateAvailable = updateAvailable,
                updateDownloading = updateDownloading,
                onUpdate = onUpdate,
                onDismissUpdate = onDismissUpdate,
                folders = folders,
                favoriteFolders = favoriteFolders,
                onOpenFolder = onOpenFolder,
                onToggleFolderFavorite = onToggleFolderFavorite,
                homeState = homeState
            )
        }
        // Aviso visible mientras se espera la segunda pulsación de Atrás en Inicio.
        if (exitHint) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Lumo.SurfaceHigh)
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text(
                    "Pulsa Atrás otra vez para salir",
                    style = MaterialTheme.typography.labelLarge,
                    color = Lumo.TextPrimary,
                    maxLines = 1
                )
            }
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
        Text("Bienvenido a Chanta IPTV", style = MaterialTheme.typography.headlineMedium, color = Lumo.Accent)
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
private fun ErrorPanel(status: LoadStatus, onRetry: () -> Unit, onGoSettings: () -> Unit) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { firstFocus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("No se pudo cargar tu lista", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        StatusBanner(status, onRetry, Modifier.widthIn(max = 560.dp))
        Spacer(Modifier.height(16.dp))
        TvButton(text = "Ir a Ajustes", onClick = onGoSettings, primary = false, focusRequester = firstFocus)
    }
}

@Composable
private fun EmptyCatalog(onGoSettings: () -> Unit) {
    val actionFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { actionFocus.requestFocus() }
    }
    EmptyState(
        icon = LumoIcons.LiveTv,
        title = "Lista vacía",
        message = "La lista se cargó pero no contiene canales.",
        actionLabel = "Ir a Ajustes",
        onAction = onGoSettings,
        actionFocusRequester = actionFocus
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateBanner(
    release: AppRelease,
    downloading: Boolean,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    // Mensaje arriba (hasta 2 líneas) y acciones debajo con wrap: legible con fuente grande
    // en 720 dp útiles sin colapsar el texto a una letra.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Lumo.Surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Nueva versión ${release.versionName} disponible",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (downloading) "Descargando…" else "Pulsa «Actualizar» para descargarla e instalarla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (downloading) Lumo.Accent else Lumo.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (downloading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Spinner(size = 14.dp)
                    Text("Descargando…", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, maxLines = 1)
                }
            }
            // El botón «Actualizar» sigue presente y enfocable mientras descarga (no-op en ese
            // estado) para no perder el foco del D-pad al desaparecer el texto anterior.
            TvButton(
                text = "Actualizar",
                onClick = { if (!downloading) onUpdate() },
                icon = Icons.Rounded.Refresh,
                primary = true
            )
            TvButton(
                text = "Después",
                onClick = { if (!downloading) onDismiss() },
                primary = false
            )
        }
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

private fun shortcutCount(count: Int, singular: String, plural: String, emptyLabel: String, status: LoadStatus): String = when {
    count == 1 -> "1 $singular"
    count > 1 -> "$count $plural"
    status is LoadStatus.Loading -> "Cargando…"
    else -> emptyLabel
}

private fun favCountText(count: Int, singular: String, plural: String): String =
    if (count == 1) "1 $singular" else "$count $plural"

private fun resumeSubtitle(ch: Channel, fraction: Float): String = when (ch.kind) {
    MediaKind.MOVIE -> "${(fraction * 100).toInt()}% visto"
    MediaKind.EPISODE -> buildString {
        if (ch.seriesName.isNotBlank()) append(ch.seriesName)
        if (ch.season > 0 || ch.episode > 0) {
            if (isNotEmpty()) append(" · ")
            append("T${ch.season} E${ch.episode}")
        }
    }.ifBlank { ch.displayGroup }
    else -> ch.displayGroup
}

@Composable
private fun AccountCard(
    source: PlaylistSource,
    isActive: Boolean,
    catalog: Catalog?,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.width(270.dp).height(128.dp),
        shape = RoundedCornerShape(15.dp),
        focusedScale = 1.04f,
        background = if (isActive) Lumo.SurfaceHigh else Lumo.Surface,
        focusedBackground = Lumo.SurfaceSoft,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (source.type == SourceType.XTREAM) LumoIcons.Movie else LumoIcons.LiveTv,
                        contentDescription = null,
                        tint = if (focused) Lumo.OnAccent else Lumo.Accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    source.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isActive) {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Lumo.AccentSoft).padding(horizontal = 7.dp, vertical = 2.dp)) {
                        Text("ACTIVA", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                    }
                }
            }
            Text(
                if (source.type == SourceType.XTREAM) "Xtream Codes" else "Lista M3U",
                style = MaterialTheme.typography.labelSmall,
                color = Lumo.TextMuted
            )
            if (isActive) {
                when {
                    catalog != null -> {
                        Text(
                            "${catalog.live.size} canales en vivo",
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            "${catalog.movies.size} películas · ${catalog.series.size} series",
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Spinner(size = 13.dp)
                        Text("Cargando esta cuenta…", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary)
                    }
                    else -> Text("Cuenta activa · OK para ver detalles", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary, maxLines = 1)
                }
            } else {
                Text(
                    "OK para usar esta cuenta",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (focused) Lumo.Accent else Lumo.TextMuted
                )
            }
        }
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.width(150.dp).height(112.dp),
        shape = RoundedCornerShape(15.dp),
        focusedScale = 1.05f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (focused) Lumo.OnAccent else Lumo.Accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (focused) Lumo.TextSecondary else Lumo.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroBanner(
    hero: Channel,
    catalog: Catalog,
    isRecent: Boolean,
    onPlay: () -> Unit,
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val subtitle = when (hero.kind) {
        MediaKind.LIVE -> catalog.epg[hero.tvgId]?.current?.title ?: hero.displayGroup
        MediaKind.MOVIE -> listOf(hero.year, hero.displayGroup).filter { it.isNotBlank() }.joinToString(" · ")
        else -> hero.displayGroup
    }
    FocusableSurface(
        onClick = onPlay,
        modifier = modifier.fillMaxWidth().height(196.dp),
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

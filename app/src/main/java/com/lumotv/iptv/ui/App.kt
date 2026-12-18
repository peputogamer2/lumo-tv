package com.lumotv.iptv.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.xtream.XtreamApi
import com.lumotv.iptv.ui.components.LumoBackground
import com.lumotv.iptv.ui.components.Sidebar
import com.lumotv.iptv.ui.player.PlayerScreen
import com.lumotv.iptv.ui.screens.AccountsScreen
import com.lumotv.iptv.ui.screens.CURRENT_VERSION
import com.lumotv.iptv.ui.screens.FavoritesScreen
import com.lumotv.iptv.ui.screens.HomeScreen
import com.lumotv.iptv.ui.screens.LiveScreen
import com.lumotv.iptv.ui.screens.SearchScreen
import com.lumotv.iptv.ui.screens.SeriesDetailScreen
import com.lumotv.iptv.ui.screens.SettingsScreen
import com.lumotv.iptv.ui.screens.TextInputScreen
import com.lumotv.iptv.ui.screens.VodScreen
import com.lumotv.iptv.ui.screens.WelcomeScreen
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoTheme

@Composable
fun LumoApp(repo: CatalogRepository) {
    val sources by repo.sources.collectAsStateWithLifecycle()
    val activeSourceId by repo.activeSourceId.collectAsStateWithLifecycle()
    val activeSource by repo.activeSource.collectAsStateWithLifecycle()
    val catalog by repo.catalog.collectAsStateWithLifecycle()
    val status by repo.status.collectAsStateWithLifecycle()
    val favorites by repo.favorites.collectAsStateWithLifecycle()
    val recents by repo.recents.collectAsStateWithLifecycle()
    val progress by repo.progress.collectAsStateWithLifecycle()
    val paletteId by repo.paletteId.collectAsStateWithLifecycle()

    LaunchedEffect(paletteId) { Lumo.applyPalette(paletteId) }

    // Bienvenida con novedades: se muestra una vez por versión instalada (cambia "seen_version").
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lumo_prefs", Context.MODE_PRIVATE) }
    var showWelcome by remember { mutableStateOf(prefs.getString("seen_version", null) != CURRENT_VERSION) }
    if (showWelcome) {
        LumoTheme {
            LumoBackground {
                WelcomeScreen(
                    version = CURRENT_VERSION,
                    onStart = {
                        prefs.edit().putString("seen_version", CURRENT_VERSION).apply()
                        showWelcome = false
                    }
                )
            }
        }
        return
    }

    val stack = remember { mutableStateListOf<Route>(Route.Home) }
    val current = stack.lastOrNull() ?: Route.Home
    var textRequest by remember { mutableStateOf<TextInputRequest?>(null) }

    fun navigate(route: Route) {
        stack.clear()
        stack.add(route)
    }

    fun push(route: Route) {
        stack.add(route)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun askText(
        title: String,
        hint: String = "",
        initial: String = "",
        doneLabel: String = "Listo",
        onDone: (String) -> Unit
    ) {
        textRequest = TextInputRequest(title, hint, initial, doneLabel, onDone)
    }

    fun startAddM3u() {
        askText("Nombre de la lista", "Ej: Mi IPTV", doneLabel = "Siguiente") { name ->
            val finalName = name.ifBlank { "Mi lista IPTV" }
            askText(
                "URL de la lista M3U",
                "http://servidor.com:8080/get.php?username=…&password=…&type=m3u_plus",
                doneLabel = "Cargar"
            ) { url ->
                if (url.isNotBlank()) {
                    repo.addSource(PlaylistSource(name = finalName, type = SourceType.M3U, url = url.trim()))
                    navigate(Route.Home)
                }
            }
        }
    }

    fun startAddXtream() {
        askText("Nombre de la cuenta", "Ej: Mi Xtream", doneLabel = "Siguiente") { name ->
            val finalName = name.ifBlank { "Mi Xtream" }
            askText("Servidor Xtream", "http://servidor.com:8080  o  servidor.com:8080", doneLabel = "Siguiente") { server ->
                if (server.isBlank()) return@askText
                askText("Usuario", "Tu usuario Xtream", doneLabel = "Siguiente") { user ->
                    askText("Contraseña", "Tu contraseña Xtream", doneLabel = "Conectar") { pass ->
                        repo.addSource(
                            PlaylistSource(
                                name = finalName,
                                type = SourceType.XTREAM,
                                url = XtreamApi.normalizeServer(server),
                                username = user.trim(),
                                password = pass.trim()
                            )
                        )
                        navigate(Route.Home)
                    }
                }
            }
        }
    }

    fun startSearch(kind: MediaKind?) {
        val scopeLabel = when (kind) {
            MediaKind.LIVE -> "canales"
            MediaKind.MOVIE -> "películas"
            MediaKind.SERIES -> "series"
            else -> "todo"
        }
        askText("Buscar en $scopeLabel", "Escribe el nombre…", doneLabel = "Buscar") { q ->
            if (q.isNotBlank()) push(Route.Search(q, kind))
        }
    }

    fun play(ch: Channel, queue: List<Channel>, index: Int) {
        push(Route.Player(ch, queue, index))
    }

    fun openChannel(ch: Channel) {
        when (ch.kind) {
            MediaKind.LIVE -> {
                val list = catalog?.live ?: emptyList()
                val i = list.indexOfFirst { it.id == ch.id }
                if (i >= 0) push(Route.Player(list[i], list, i)) else push(Route.Player(ch, listOf(ch), 0))
            }
            MediaKind.MOVIE -> {
                val list = catalog?.movies ?: emptyList()
                val i = list.indexOfFirst { it.id == ch.id }
                if (i >= 0) push(Route.Player(list[i], list, i)) else push(Route.Player(ch, listOf(ch), 0))
            }
            MediaKind.SERIES -> push(Route.SeriesDetail(ch))
            else -> push(Route.Player(ch, listOf(ch), 0))
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.ifBlank { null }
                ?: "Lista importada"
            runCatching { repo.importM3uFromUri(uri, name) }
            navigate(Route.Home)
        }
    }

    BackHandler(enabled = current !is Route.Player && textRequest == null && stack.size > 1) { pop() }

    when {
        current is Route.Player -> {
            LumoTheme {
                PlayerScreen(route = current, repo = repo, epg = catalog?.epg.orEmpty(), onExit = { pop() })
            }
        }
        textRequest != null -> {
            val req = textRequest!!
            LumoTheme {
                TextInputScreen(
                    request = req,
                    onCancel = { textRequest = null },
                    onDone = { value ->
                        textRequest = null
                        req.onDone(value)
                    }
                )
            }
        }
        else -> {
            LumoTheme {
                LumoBackground {
                    Row(Modifier.fillMaxSize()) {
                        Sidebar(
                            current = current,
                            onNavigate = { navigate(it) },
                            onSearch = { startSearch(null) },
                            sourceName = activeSource?.name,
                            liveCount = catalog?.live?.size ?: 0,
                            loading = status is LoadStatus.Loading
                        )
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            when (current) {
                                Route.Home -> HomeScreen(
                                    catalog = catalog,
                                    sources = sources,
                                    activeSourceId = activeSourceId,
                                    status = status,
                                    recents = recents,
                                    progress = progress,
                                    onOpen = { openChannel(it) },
                                    onPlay = { ch, q, i -> play(ch, q, i) },
                                    onNavigate = { navigate(it) },
                                    onAddM3u = { startAddM3u() },
                                    onAddXtream = { startAddXtream() },
                                    onSwitchSource = { id -> repo.setActiveSource(id) },
                                    onSearch = { startSearch(null) },
                                    onRetry = { repo.loadActive(true) }
                                )
                                Route.Live -> LiveScreen(
                                    catalog = catalog,
                                    status = status,
                                    favorites = favorites,
                                    onPlay = { ch, queue, index -> play(ch, queue, index) },
                                    onSearch = { startSearch(MediaKind.LIVE) },
                                    onRefresh = { repo.loadActive(true) },
                                    onRetry = { repo.loadActive(true) }
                                )
                                Route.Movies -> VodScreen(
                                    kind = MediaKind.MOVIE,
                                    catalog = catalog,
                                    status = status,
                                    progress = progress,
                                    onPlay = { ch, queue, index -> play(ch, queue, index) },
                                    onOpen = { openChannel(it) },
                                    onSearch = { startSearch(MediaKind.MOVIE) },
                                    onRetry = { repo.loadActive(true) },
                                    onRefresh = { repo.loadActive(true) }
                                )
                                Route.Series -> VodScreen(
                                    kind = MediaKind.SERIES,
                                    catalog = catalog,
                                    status = status,
                                    progress = progress,
                                    onPlay = { ch, queue, index -> play(ch, queue, index) },
                                    onOpen = { openChannel(it) },
                                    onSearch = { startSearch(MediaKind.SERIES) },
                                    onRetry = { repo.loadActive(true) },
                                    onRefresh = { repo.loadActive(true) }
                                )
                                is Route.SeriesDetail -> SeriesDetailScreen(
                                    series = current.series,
                                    repo = repo,
                                    progress = progress,
                                    onPlay = { ch, queue, index -> play(ch, queue, index) }
                                )
                                Route.Favorites -> FavoritesScreen(
                                    catalog = catalog,
                                    favorites = favorites,
                                    onOpen = { openChannel(it) },
                                    onToggleFavorite = { repo.toggleFavorite(it) },
                                    onGoLive = { navigate(Route.Live) },
                                    progress = progress
                                )
                                Route.Accounts -> AccountsScreen(
                                    sources = sources,
                                    activeSourceId = activeSourceId,
                                    catalog = catalog,
                                    status = status,
                                    onSelect = { id ->
                                        if (id != activeSourceId) {
                                            repo.setActiveSource(id)
                                            navigate(Route.Home)
                                        } else navigate(Route.Home)
                                    },
                                    onAddM3u = { startAddM3u() },
                                    onAddXtream = { startAddXtream() },
                                    onGoSettings = { navigate(Route.Settings) },
                                    onRetry = { repo.loadActive(true) }
                                )
                                Route.Settings -> SettingsScreen(
                                    repo = repo,
                                    sources = sources,
                                    activeSourceId = activeSourceId,
                                    activeSource = activeSource,
                                    catalog = catalog,
                                    status = status,
                                    onAddM3u = { startAddM3u() },
                                    onAddXtream = { startAddXtream() },
                                    onImportFile = { runCatching { filePicker.launch(arrayOf("*/*")) } },
                                    onEditEpg = { source ->
                                        askText(
                                            "URL de la guía EPG (XMLTV)",
                                            "https://…/epg.xml o epg.xml.gz · vacío para quitar",
                                            initial = source.epgUrl,
                                            doneLabel = "Guardar"
                                        ) { url -> repo.setEpgUrl(source.id, url) }
                                    },
                                    onRetry = { repo.loadActive(true) }
                                )
                                is Route.Search -> SearchScreen(
                                    query = current.query,
                                    kind = current.kind,
                                    catalog = catalog,
                                    favorites = favorites,
                                    progress = progress,
                                    onOpen = { openChannel(it) },
                                    onEditQuery = { startSearch(current.kind) }
                                )
                                is Route.Player -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
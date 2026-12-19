package com.lumotv.iptv.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.AnimatedVisibility
import android.app.Activity
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumotv.iptv.LumoApplication
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SectionRef
import com.lumotv.iptv.data.model.SectionType
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.update.UpdateState
import com.lumotv.iptv.data.xtream.XtreamApi
import com.lumotv.iptv.ui.components.FolderPickerOverlay
import com.lumotv.iptv.ui.components.LumoBackground
import com.lumotv.iptv.ui.components.CategoryNavigation
import com.lumotv.iptv.ui.components.ClockBadge
import com.lumotv.iptv.data.model.ClockMode
import com.lumotv.iptv.data.model.ClockCorner
import com.lumotv.iptv.ui.components.CLOCK_GAP
import com.lumotv.iptv.ui.components.LocalCategories
import com.lumotv.iptv.ui.components.Sidebar
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.player.PlayerScreen
import com.lumotv.iptv.ui.screens.AccountsScreen
import com.lumotv.iptv.ui.screens.AddContentState
import com.lumotv.iptv.ui.screens.CURRENT_VERSION
import com.lumotv.iptv.ui.screens.FavoritesScreen
import com.lumotv.iptv.ui.screens.FolderDetailScreen
import com.lumotv.iptv.ui.screens.FoldersScreen
import com.lumotv.iptv.ui.screens.HomeScreen
import com.lumotv.iptv.ui.screens.LiveScreen
import com.lumotv.iptv.ui.screens.SearchScreen
import com.lumotv.iptv.ui.screens.SeriesDetailScreen
import com.lumotv.iptv.ui.screens.MovieDetailScreen
import com.lumotv.iptv.ui.screens.SettingsScreen
import com.lumotv.iptv.ui.screens.TextInputScreen
import com.lumotv.iptv.ui.screens.VodScreen
import com.lumotv.iptv.ui.screens.WelcomeScreen
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun LumoApp(repo: CatalogRepository) {
    val sources by repo.sources.collectAsStateWithLifecycle()
    val activeSourceId by repo.activeSourceId.collectAsStateWithLifecycle()
    val activeSource by repo.activeSource.collectAsStateWithLifecycle()
    val catalog by repo.catalog.collectAsStateWithLifecycle()
    val status by repo.status.collectAsStateWithLifecycle()
    val favorites by repo.favorites.collectAsStateWithLifecycle()
    val favoriteSections by repo.favoriteSections.collectAsStateWithLifecycle()
    val folders by repo.folders.collectAsStateWithLifecycle()
    val favoriteFolders by repo.favoriteFolders.collectAsStateWithLifecycle()
    val searchFolders by repo.searchFolders.collectAsStateWithLifecycle()
    val recents by repo.recents.collectAsStateWithLifecycle()
    val progress by repo.progress.collectAsStateWithLifecycle()
    val paletteId by repo.paletteId.collectAsStateWithLifecycle()
    val backgroundId by repo.backgroundId.collectAsStateWithLifecycle()
    val backgroundImagePath by repo.backgroundImagePath.collectAsStateWithLifecycle()

    LaunchedEffect(paletteId, backgroundId, backgroundImagePath) {
        Lumo.applyPalette(paletteId)
        Lumo.applyBackground(backgroundId, backgroundImagePath)
    }

    // Bienvenida con novedades: se muestra una vez por versión instalada (cambia "seen_version").
    val context = LocalContext.current
    val updateManager = (context.applicationContext as? LumoApplication)?.updates
    val idleUpdate = remember { MutableStateFlow<UpdateState>(UpdateState.Idle) }
    val noSkipped = remember { MutableStateFlow<String?>(null) }
    val updateState by (updateManager?.state ?: idleUpdate).collectAsStateWithLifecycle()
    val skippedUpdate by (updateManager?.skippedVersion ?: noSkipped).collectAsStateWithLifecycle()
    // El banner sigue visible mientras se descarga/instala la actualización; solo se oculta si
    // el usuario eligió "Después" para esa versión concreta.
    val availableRelease = (when (val us = updateState) {
        is UpdateState.Available -> us.release
        is UpdateState.Downloading -> us.release
        is UpdateState.ReadyToInstall -> us.release
        is UpdateState.NeedsPermission -> us.release
        is UpdateState.Failed -> us.release
        else -> null
    })?.takeIf { it.versionName != skippedUpdate }
    val updateDownloading = updateState is UpdateState.Downloading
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
    // Estado de la barra lateral (oculta al entrar a las categorías) por sección raíz: sobrevive
    // al reproductor y al detalle de serie, así al volver con Atrás sigue oculta. Solo vuelve con
    // ◀ desde las categorías o al cambiar de sección desde la barra.
    val categoryNavs = remember { HashMap<String, CategoryNavigation>() }
    var textRequest by remember { mutableStateOf<TextInputRequest?>(null) }
    // Canal/película/serie para el selector "Guardar en carpetas" (overlay por encima de todo).
    var folderPickerTarget by remember { mutableStateOf<Channel?>(null) }
    // Estado del overlay "Añadir contenido" por carpeta: vive aquí para sobrevivir al teclado.
    val addContentStates = remember { HashMap<String, AddContentState>() }
    fun addContentState(folderId: String): AddContentState =
        addContentStates.getOrPut(folderId) { AddContentState() }
    // Aviso visible en Inicio tras la primera pulsación de Atrás (ventana de doble pulsación).
    var exitHint by remember { mutableStateOf(false) }
    // Estado de UI por cuenta/pantalla: recordado por encima de la navegación para conservar
    // categoría, filtros, scroll y episodios al pasar por reproductor, búsqueda u otra sección.
    val screenState = remember { ScreenStateHolder() }
    val stateSourceId = catalog?.sourceId ?: activeSourceId.orEmpty()
    var showExitDialog by remember { mutableStateOf(false) }
    val rootScope = rememberCoroutineScope()
    val pendingBack = remember { arrayOfNulls<Job>(1) }

    fun navigate(route: Route) {
        categoryNavs.clear()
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

    // Atrás en Inicio (pila 1): una pulsación abre el buscador tras una ventana de doble pulsación
    // (~550 ms, con aviso visible); dos pulsaciones dentro de la ventana muestran la confirmación
    // de salida.
    fun handleRootBack() {
        val pending = pendingBack[0]
        if (pending != null && pending.isActive) {
            pending.cancel()
            pendingBack[0] = null
            exitHint = false
            showExitDialog = true
        } else {
            exitHint = true
            pendingBack[0] = rootScope.launch {
                delay(550)
                pendingBack[0] = null
                exitHint = false
                if (stack.size == 1 && stack.lastOrNull() == Route.Home &&
                    textRequest == null && !showExitDialog
                ) {
                    startSearch(null)
                }
            }
        }
    }

    // Accesos rápidos a secciones/categorías favoritas: se actualiza la selección en el holder
    // de estado de UI y se navega; la pantalla destino la aplica al entrar (sin tocar Route).
    fun openFavoriteSection(ref: SectionRef) {
        when (ref.type) {
            SectionType.LIVE_SECTION -> {
                val st = screenState.live(ref.sourceId)
                st.selectedSectionId = ref.value
                st.selectedGroup = null
                st.favoritesOnly = false
                st.pendingGridReset = true
                navigate(Route.Live)
            }
            SectionType.LIVE_CATEGORY -> {
                val st = screenState.live(ref.sourceId)
                st.selectedGroup = ref.value
                st.selectedSectionId = null
                st.favoritesOnly = false
                st.pendingGridReset = true
                navigate(Route.Live)
            }
            SectionType.MOVIE_CATEGORY -> {
                val st = screenState.vod(ref.sourceId, MediaKind.MOVIE)
                st.selectedGroup = ref.value
                st.favoritesOnly = false
                st.pendingGridReset = true
                navigate(Route.Movies)
            }
            SectionType.SERIES_CATEGORY -> {
                val st = screenState.vod(ref.sourceId, MediaKind.SERIES)
                st.selectedGroup = ref.value
                st.favoritesOnly = false
                st.pendingGridReset = true
                navigate(Route.Series)
            }
        }
    }

    fun openFavoritesTab(tab: FavoritesTab) {
        val st = screenState.favorites(stateSourceId)
        st.tab = tab
        st.pendingGridReset = true
        navigate(Route.Favorites)
    }

    fun play(ch: Channel, queue: List<Channel>, index: Int) {
        // Las películas pasan primero por su ficha (Reproducir/Continuar, favoritos, carpeta).
        if (ch.kind == MediaKind.MOVIE) push(Route.MovieDetail(ch, queue, index))
        else push(Route.Player(ch, queue, index))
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
                if (i >= 0) push(Route.MovieDetail(list[i], list, i)) else push(Route.MovieDetail(ch, listOf(ch), 0))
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

    // Atrás: pop si hay pila; en una sección con pila 1 vuelve a Inicio; en Inicio decide la
    // doble pulsación (buscar / confirmar salida). El reproductor, el teclado y el selector de
    // carpetas manejan el suyo.
    BackHandler(
        enabled = current !is Route.Player && textRequest == null && !showExitDialog && folderPickerTarget == null
    ) {
        when {
            stack.size > 1 -> pop()
            current != Route.Home -> navigate(Route.Home)
            else -> handleRootBack()
        }
    }
    // Atrás con el selector de carpetas abierto: cierra solo el selector sin salir del player.
    BackHandler(enabled = folderPickerTarget != null && textRequest == null) {
        folderPickerTarget = null
    }

    Box(Modifier.fillMaxSize()) {
    when {
        current is Route.Player -> {
            LumoTheme {
                PlayerScreen(
                    route = current,
                    repo = repo,
                    epg = catalog?.epg.orEmpty(),
                    onExit = { pop() },
                    // Guardar un episodio en carpeta guarda la serie padre: el detalle de carpeta
                    // resuelve contra el catálogo (los episodios no están en catalog.byId).
                    onAddToFolder = { ch ->
                        folderPickerTarget = if (ch.kind == MediaKind.EPISODE) {
                            catalog?.byId?.get("${ch.sourceId}:series:${ch.seriesId}")
                        } else {
                            ch
                        }
                    },
                    folderPickerOpen = folderPickerTarget != null
                )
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
        showExitDialog -> {
            LumoTheme {
                LumoBackground {
                    ExitConfirmDialog(
                        onCancel = { showExitDialog = false },
                        onExit = {
                            pendingBack[0]?.cancel()
                            pendingBack[0] = null
                            (context as? Activity)?.finish()
                        }
                    )
                }
            }
        }
        else -> {
            LumoTheme {
                LumoBackground {
                    val rootRoute = stack.firstOrNull() ?: Route.Home
                    val categories = categoryNavs.getOrPut("${rootRoute::class.java.name}|$stateSourceId") { CategoryNavigation() }
                    // Oculta en la sección y también dentro del detalle de una serie abierta desde ahí.
                    val hideSidebar = categories.expanded &&
                        (stack.size == 1 || current is Route.SeriesDetail || current is Route.MovieDetail)
                    val clock by repo.viewer.clock.collectAsStateWithLifecycle()
                    Row(
                        Modifier
                            .fillMaxSize()
                            .onPreviewKeyEvent { ev ->
                                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (ev.key) {
                                    // Teclas Menú ☰ / Buscar del control: abren el buscador global.
                                    Key.Menu, Key.Search -> {
                                        startSearch(null)
                                        true
                                    }
                                    // Escape equivale a Atrás en toda la UI principal.
                                    Key.Escape -> {
                                        when {
                                            stack.size > 1 -> pop()
                                            current != Route.Home -> navigate(Route.Home)
                                            else -> handleRootBack()
                                        }
                                        true
                                    }
                                    // En Inicio con pila 1, Atrás entra en la lógica de doble pulsación.
                                    Key.Back -> {
                                        if (hideSidebar && stack.size == 1) {
                                            // Primero vuelve la barra lateral; un segundo Atrás sale de la sección.
                                            categories.showMain()
                                            true
                                        } else if (stack.size == 1 && current == Route.Home) {
                                            handleRootBack()
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    else -> false
                                }
                            }
                    ) {
                        // La barra principal se pliega con suavidad al entrar a las categorías
                        // (más espacio para leer los nombres) y vuelve con ◀.
                        AnimatedVisibility(
                            visible = !hideSidebar,
                            enter = expandHorizontally(tween(220)) + fadeIn(tween(220)),
                            exit = shrinkHorizontally(tween(220)) + fadeOut(tween(160))
                        ) {
                            Sidebar(
                                current = current,
                                onNavigate = { navigate(it) },
                                onSearch = { startSearch(null) },
                                sourceName = activeSource?.name,
                                liveCount = catalog?.live?.size ?: 0,
                                loading = status is LoadStatus.Loading,
                                selectedFocus = categories.mainEntry,
                                modifier = Modifier.onPreviewKeyEvent { ev ->
                                    ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionRight &&
                                        runCatching { categories.lastRow?.requestFocus() == true }.getOrDefault(false)
                                }
                            )
                            LaunchedEffect(categories, categories.returning) {
                                if (categories.returning) {
                                    runCatching { categories.mainEntry.requestFocus() }
                                    categories.returning = false
                                }
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            val showClock = when (clock.mode) {
                                ClockMode.OFF -> false
                                ClockMode.ALWAYS -> true
                                ClockMode.NO_SIDEBAR -> hideSidebar
                            }
                            // El reloj tiene su propia franja: el contenido se corre lo justo para
                            // que nunca quede nada debajo de él (arriba o abajo según la esquina).
                            var clockHeight by remember { mutableStateOf(0.dp) }
                            val clockTop = clock.corner == ClockCorner.TOP_RIGHT || clock.corner == ClockCorner.TOP_LEFT
                            val reserve by animateDpAsState(
                                targetValue = if (showClock && clockHeight > 0.dp) clockHeight + CLOCK_GAP else 0.dp,
                                animationSpec = tween(240),
                                label = "clockReserve"
                            )
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(top = if (clockTop) reserve else 0.dp, bottom = if (clockTop) 0.dp else reserve)
                            ) {
                            CompositionLocalProvider(LocalCategories provides categories) {
                                when (current) {
                                    Route.Home -> HomeScreen(
                                        catalog = catalog,
                                        sources = sources,
                                        activeSourceId = activeSourceId,
                                        status = status,
                                        recents = remember(recents, stateSourceId) {
                                            recents.filter { it.sourceId == stateSourceId }
                                        },
                                        progress = progress,
                                        onOpen = { openChannel(it) },
                                        onPlay = { ch, q, i -> play(ch, q, i) },
                                        onNavigate = { navigate(it) },
                                        onAddM3u = { startAddM3u() },
                                        onAddXtream = { startAddXtream() },
                                        onSwitchSource = { id -> repo.setActiveSource(id) },
                                        onSearch = { startSearch(null) },
                                        onRetry = { repo.loadActive(true) },
                                        favorites = favorites,
                                        favoriteSections = favoriteSections,
                                        onOpenFavorites = { tab -> openFavoritesTab(tab) },
                                        onOpenFavoriteSection = { ref -> openFavoriteSection(ref) },
                                        updateAvailable = availableRelease,
                                        updateDownloading = updateDownloading,
                                        onUpdate = { updateManager?.startUpdate() },
                                        onDismissUpdate = { updateManager?.dismissAvailable() },
                                        folders = folders,
                                        favoriteFolders = favoriteFolders,
                                        onOpenFolder = { push(Route.FolderDetail(it)) },
                                        onToggleFolderFavorite = { repo.toggleFolderFavorite(it) },
                                        homeState = screenState.home(stateSourceId),
                                        exitHint = exitHint
                                    )
                                    Route.Live -> LiveScreen(
                                        catalog = catalog,
                                        status = status,
                                        favorites = favorites,
                                        onPlay = { ch, queue, index -> play(ch, queue, index) },
                                        onSearch = { startSearch(MediaKind.LIVE) },
                                        onRefresh = { repo.loadActive(true) },
                                        onRetry = { repo.loadActive(true) },
                                        favoriteSections = favoriteSections,
                                        onToggleSectionFavorite = { repo.toggleSectionFavorite(it) },
                                        uiState = screenState.live(stateSourceId)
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
                                        onRefresh = { repo.loadActive(true) },
                                        favorites = favorites,
                                        favoriteSections = favoriteSections,
                                        onToggleSectionFavorite = { repo.toggleSectionFavorite(it) },
                                        uiState = screenState.vod(stateSourceId, MediaKind.MOVIE)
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
                                        onRefresh = { repo.loadActive(true) },
                                        favorites = favorites,
                                        favoriteSections = favoriteSections,
                                        onToggleSectionFavorite = { repo.toggleSectionFavorite(it) },
                                        uiState = screenState.vod(stateSourceId, MediaKind.SERIES)
                                    )
                                    is Route.MovieDetail -> MovieDetailScreen(
                                        movie = current.movie,
                                        progress = progress[current.movie.id],
                                        onPlay = { push(Route.Player(current.movie, current.queue, current.index)) },
                                        onPlayFromStart = {
                                            repo.clearProgress(current.movie.id)
                                            push(Route.Player(current.movie, current.queue, current.index))
                                        },
                                        favorites = favorites,
                                        onToggleFavorite = { repo.toggleFavorite(it) },
                                        onAddToFolder = { folderPickerTarget = it },
                                        folderPickerOpen = folderPickerTarget != null,
                                        loadInfo = { repo.movieInfo(it) }
                                    )
                                    is Route.SeriesDetail -> SeriesDetailScreen(
                                        series = current.series,
                                        repo = repo,
                                        progress = progress,
                                        onPlay = { ch, queue, index -> play(ch, queue, index) },
                                        favorites = favorites,
                                        onToggleFavorite = { repo.toggleFavorite(it) },
                                        onAddToFolder = { folderPickerTarget = it },
                                        uiState = screenState.seriesDetail(current.series.sourceId, current.series.id)
                                    )
                                    Route.Favorites -> FavoritesScreen(
                                        catalog = catalog,
                                        favorites = favorites,
                                        onOpen = { openChannel(it) },
                                        onPlay = { ch, queue, index -> play(ch, queue, index) },
                                        onToggleFavorite = { repo.toggleFavorite(it) },
                                        onGoLive = { navigate(Route.Live) },
                                        progress = progress,
                                        favoriteSections = favoriteSections,
                                        onGoMovies = { navigate(Route.Movies) },
                                        onGoSeries = { navigate(Route.Series) },
                                        onOpenFavoriteSection = { openFavoriteSection(it) },
                                        favoriteFolders = favoriteFolders,
                                        folders = folders,
                                        onOpenFolder = { push(Route.FolderDetail(it)) },
                                        uiState = screenState.favorites(stateSourceId)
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
                                        onEditQuery = { startSearch(current.kind) },
                                        onPlay = { ch, queue, index -> play(ch, queue, index) },
                                        includeFolders = searchFolders,
                                        folders = folders,
                                        onOpenFolder = { push(Route.FolderDetail(it)) },
                                        onToggleIncludeFolders = { repo.setSearchFolders(!searchFolders) },
                                        uiState = screenState.search(stateSourceId, current.query)
                                    )
                                    Route.Folders -> FoldersScreen(
                                        catalog = catalog,
                                        folders = folders,
                                        favoriteFolders = favoriteFolders,
                                        searchFolders = searchFolders,
                                        onOpenFolder = { push(Route.FolderDetail(it)) },
                                        onCreateFolder = {
                                            askText(
                                                "Nombre de la carpeta",
                                                "Ej: Mis favoritos",
                                                doneLabel = "Crear"
                                            ) { name -> repo.createFolder(name) }
                                        },
                                        onToggleFolderFavorite = { repo.toggleFolderFavorite(it) },
                                        onSetSearchFolders = { repo.setSearchFolders(it) },
                                        onPlay = { ch, queue, index -> play(ch, queue, index) },
                                        onOpen = { openChannel(it) },
                                        onAskText = { title, hint, initial, doneLabel, onDone ->
                                            askText(title, hint, initial, doneLabel, onDone)
                                        },
                                        progress = progress,
                                        uiState = screenState.folders(stateSourceId)
                                    )
                                    is Route.FolderDetail -> {
                                        val folder: Folder? = folders.firstOrNull { it.id == current.folderId }
                                        FolderDetailScreen(
                                            folder = folder,
                                            catalog = catalog,
                                            favorite = current.folderId in favoriteFolders,
                                            progress = progress,
                                            uiState = screenState.folderDetail(stateSourceId, current.folderId),
                                            addState = addContentState(current.folderId),
                                            onBack = { pop() },
                                            onToggleFolderFavorite = { repo.toggleFolderFavorite(current.folderId) },
                                            onRename = {
                                                folder?.let { f ->
                                                    askText(
                                                        "Renombrar carpeta",
                                                        "Nombre de la carpeta",
                                                        initial = f.name,
                                                        doneLabel = "Guardar"
                                                    ) { value -> repo.renameFolder(f.id, value) }
                                                }
                                            },
                                            onDelete = { repo.deleteFolder(current.folderId) },
                                            onAskText = { title, hint, initial, doneLabel, onDone ->
                                                askText(title, hint, initial, doneLabel, onDone)
                                            },
                                            onPlay = { ch, queue, index -> play(ch, queue, index) },
                                            onOpen = { openChannel(it) },
                                            onAddItem = { chId -> repo.toggleFolderItem(current.folderId, chId) },
                                            onRemoveItem = { chId -> repo.removeFromFolder(current.folderId, chId) }
                                        )
                                    }
                                    is Route.Player -> Unit
                                }
                            }
                            }
                            ClockBadge(visible = showClock, settings = clock, onHeight = { clockHeight = it })
                        }
                    }
                }
            }
        }
    }
    // Selector "Guardar en carpetas": en su propia ventana por encima de todo (incluido el
    // reproductor). Se oculta mientras el teclado en pantalla está activo y reaparece al volver
    // (p. ej. tras crear una carpeta nueva), conservando el objetivo.
    val pickerTarget = folderPickerTarget
    if (pickerTarget != null && textRequest == null) {
        LumoTheme {
            FolderPickerOverlay(
                channel = pickerTarget,
                folders = folders,
                onToggleFolder = { id -> repo.toggleFolderItem(id, pickerTarget.id) },
                onCreateFolder = {
                    askText(
                        "Nombre de la carpeta",
                        "Ej: Mis favoritos",
                        doneLabel = "Crear"
                    ) { name ->
                        repo.createFolder(name)?.let { f -> repo.addToFolder(f.id, pickerTarget.id) }
                    }
                },
                onDismiss = { folderPickerTarget = null }
            )
        }
    }
    }
}

@Composable
private fun ExitConfirmDialog(onCancel: () -> Unit, onExit: () -> Unit) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { cancelFocus.requestFocus() }
    }
    BackHandler { onCancel() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && (ev.key == Key.Back || ev.key == Key.Escape)) {
                    onCancel()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Lumo.Surface)
                .padding(horizontal = 28.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = Lumo.Warn,
                modifier = Modifier.size(34.dp)
            )
            Text(
                "¿Seguro que quieres salir?",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                "Se cerrará la aplicación. Pulsa Atrás para cancelar.",
                style = MaterialTheme.typography.bodyMedium,
                color = Lumo.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvButton(text = "Cancelar", onClick = onCancel, primary = true, focusRequester = cancelFocus)
                TvButton(text = "Salir", onClick = onExit, primary = false)
            }
        }
    }
}

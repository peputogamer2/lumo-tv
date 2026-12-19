package com.lumotv.iptv.data

import android.content.Context
import android.net.Uri
import com.lumotv.iptv.data.m3u.M3uParser
import com.lumotv.iptv.data.model.BackgroundStyle
import com.lumotv.iptv.data.model.WatchHistory
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.DEFAULT_USER_AGENT
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.data.model.FolderRules
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.data.model.MovieInfo
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.xmltv.XmltvParser
import com.lumotv.iptv.data.xtream.XtreamApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel as CoroutineChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Fuente única de verdad de la app: carga listas M3U / Xtream Codes en etapas, EPG XMLTV en
 * streaming, caché binaria por secciones, favoritos, historial, progreso y tema.
 * La UI solo observa sus StateFlow.
 */
class CatalogRepository(private val context: Context, private val store: PlaylistStore) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Estilo de subtítulos, reloj y pistas recordadas por título. */
    val viewer = ViewerSettings(context)

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _sources = MutableStateFlow(store.loadSources())
    val sources: StateFlow<List<PlaylistSource>> = _sources.asStateFlow()

    private val _activeSourceId = MutableStateFlow(store.loadActiveSourceId())
    val activeSourceId: StateFlow<String?> = _activeSourceId.asStateFlow()

    val activeSource: StateFlow<PlaylistSource?> =
        combine(_sources, _activeSourceId) { list, id -> list.firstOrNull { it.id == id } ?: list.firstOrNull() }
            .stateIn(scope, SharingStarted.Eagerly, null)

    private val _catalog = MutableStateFlow<Catalog?>(null)
    val catalog: StateFlow<Catalog?> = _catalog.asStateFlow()

    private val _status = MutableStateFlow<LoadStatus>(LoadStatus.Idle)
    val status: StateFlow<LoadStatus> = _status.asStateFlow()

    private val _favorites = MutableStateFlow(store.loadFavorites())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _favoriteSections = MutableStateFlow(store.loadFavoriteSections())
    val favoriteSections: StateFlow<Set<String>> = _favoriteSections.asStateFlow()

    private val _recents = MutableStateFlow(store.loadRecents())
    val recents: StateFlow<List<Channel>> = _recents.asStateFlow()

    private val _progress = MutableStateFlow(store.loadProgress())
    val progress: StateFlow<Map<String, PlaybackProgress>> = _progress.asStateFlow()

    private val _paletteId = MutableStateFlow(store.loadPaletteId())
    val paletteId: StateFlow<String> = _paletteId.asStateFlow()

    private val _backgroundImagePath = MutableStateFlow(store.loadBackgroundImagePath())
    val backgroundImagePath: StateFlow<String?> = _backgroundImagePath.asStateFlow()

    private val _backgroundId = MutableStateFlow(
        store.loadBackgroundId().let { stored ->
            val safe = BackgroundStyle.resolve(stored, _backgroundImagePath.value != null).id
            if (safe != stored) store.saveBackgroundId(safe)
            safe
        }
    )
    val backgroundId: StateFlow<String> = _backgroundId.asStateFlow()

    private val _folders = MutableStateFlow(store.loadFolders())
    /** Carpetas personales del usuario, en orden de creación. Cada una es una sección propia. */
    val folders: StateFlow<List<Folder>> = _folders.asStateFlow()

    private val _favoriteFolders: MutableStateFlow<Set<String>> = MutableStateFlow(
        store.loadFavoriteFolders().let { stored ->
            // Depura ids de carpetas que ya no existen para no dejar favoritos huérfanos.
            val validIds = _folders.value.mapTo(HashSet()) { it.id }
            val pruned = stored.filterTo(LinkedHashSet()) { it in validIds }
            if (pruned != stored) store.saveFavoriteFolders(pruned)
            pruned
        }
    )
    /** Ids de carpetas marcadas como favoritas (acceso rápido en Carpetas, Inicio y Favoritos). */
    val favoriteFolders: StateFlow<Set<String>> = _favoriteFolders.asStateFlow()

    private val _searchFolders = MutableStateFlow(store.loadSearchFolders())
    /** Si está activo, el buscador global busca también dentro de las carpetas. */
    val searchFolders: StateFlow<Boolean> = _searchFolders.asStateFlow()

    private var loadJob: Job? = null
    private var epgJob: Job? = null

    @Volatile
    private var epgCall: Call? = null
    private val seriesCache = ConcurrentHashMap<String, List<Channel>>()
    private val movieInfoCache = ConcurrentHashMap<String, MovieInfo>()
    private val foldersLock = Any()

    // Señal conflada para persistir el progreso fuera del hilo principal, siempre con el último mapa.
    private val progressPersist = CoroutineChannel<Unit>(CoroutineChannel.CONFLATED)

    init {
        scope.launch(Dispatchers.IO) {
            for (ignored in progressPersist) {
                runCatching { store.saveProgress(_progress.value) }
            }
        }
    }

    fun start() {
        loadJob?.cancel()
        loadJob = scope.launch { loadActiveInternal(refresh = false) }
    }

    fun loadActive(refresh: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch { loadActiveInternal(refresh) }
    }

    private fun currentSource(): PlaylistSource? {
        val list = _sources.value
        return list.firstOrNull { it.id == _activeSourceId.value } ?: list.firstOrNull()
    }

    private fun isCurrent(source: PlaylistSource): Boolean = currentSource()?.id == source.id

    private suspend fun loadActiveInternal(refresh: Boolean) {
        seriesCache.clear()
        movieInfoCache.clear()
        val source = currentSource()
        if (source == null) {
            cancelEpg()
            _catalog.value = null
            _status.value = LoadStatus.Idle
            return
        }
        val fp = source.fingerprint()

        // 1) Publica de inmediato lo que haya en caché binaria válida (fingerprint actual).
        // En un refresco con el catálogo ya visible reutilizamos sus secciones en vez de releer
        // otra copia completa desde disco (ahorra decenas de MB en cuentas grandes).
        var existing = _catalog.value?.takeIf { it.sourceId == source.id && it.channels.isNotEmpty() }
        val cached: MutableMap<MediaKind, CachedSection> = if (refresh && existing != null) {
            LinkedHashMap<MediaKind, CachedSection>().apply {
                if (existing.live.isNotEmpty()) put(MediaKind.LIVE, CachedSection(source.id, MediaKind.LIVE, fp, 0L, existing.live))
                if (existing.movies.isNotEmpty()) put(MediaKind.MOVIE, CachedSection(source.id, MediaKind.MOVIE, fp, 0L, existing.movies))
                if (existing.series.isNotEmpty()) put(MediaKind.SERIES, CachedSection(source.id, MediaKind.SERIES, fp, 0L, existing.series))
            }
        } else {
            runInterruptible(Dispatchers.IO) {
                val loaded = LinkedHashMap<MediaKind, CachedSection>()
                for ((kind, section) in store.loadSections(source.id)) {
                    if (section.fingerprint == fp) loaded[kind] = section
                }
                loaded
            }
        }
        val oldEpg = existing?.epg ?: _catalog.value?.takeIf { it.sourceId == source.id }?.epg ?: emptyMap()
        val publishCached = cached.isNotEmpty() && existing == null
        existing = null // no retener el catálogo anterior durante toda la carga
        if (publishCached) {
            _catalog.value = catalogFromSections(source.id, cached, oldEpg)
        }
        val now = System.currentTimeMillis()
        val allFresh = !refresh && SECTION_ORDER.all { kind ->
            cached[kind]?.let { now - it.savedAt < CACHE_TTL_MS } == true
        }
        if (allFresh) {
            _status.value = LoadStatus.Idle
            if (cached[MediaKind.LIVE]?.channels?.isNotEmpty() == true) ensureEpg(source)
            return
        }

        when (source.type) {
            SourceType.M3U -> loadM3uStaged(source, fp, hasCache = cached.isNotEmpty())
            SourceType.XTREAM -> loadXtreamStaged(source, fp, cached)
        }
    }

    private fun combineSections(sections: Map<MediaKind, CachedSection>): List<Channel> {
        var total = 0
        for (kind in SECTION_ORDER) total += sections[kind]?.channels?.size ?: 0
        val out = ArrayList<Channel>(total)
        for (kind in SECTION_ORDER) sections[kind]?.let { out.addAll(it.channels) }
        return out
    }

    private fun publishSections(sourceId: String, sections: Map<MediaKind, CachedSection>) {
        if (currentSource()?.id != sourceId) return
        val oldEpg = _catalog.value?.takeIf { it.sourceId == sourceId }?.epg ?: emptyMap()
        _catalog.value = catalogFromSections(sourceId, sections, oldEpg)
    }

    /**
     * Construye el [Catalog] con las secciones ya separadas por tipo, sin volver a recorrer y
     * filtrar las 128k entradas en el primer acceso a live/movies/series.
     */
    private fun catalogFromSections(
        sourceId: String,
        sections: Map<MediaKind, CachedSection>,
        epg: Map<String, com.lumotv.iptv.data.model.EpgNowNext>
    ): Catalog {
        val live = sections[MediaKind.LIVE]?.channels ?: emptyList()
        val movies = sections[MediaKind.MOVIE]?.channels ?: emptyList()
        val series = sections[MediaKind.SERIES]?.channels ?: emptyList()
        val all = when {
            movies.isEmpty() && series.isEmpty() -> live
            live.isEmpty() && series.isEmpty() -> movies
            live.isEmpty() && movies.isEmpty() -> series
            else -> combineSections(sections)
        }
        return Catalog.fromSlices(sourceId, all, live, movies, series, epg)
    }

    // ---------------------------------------------------------------- M3U (en etapas por secciones)

    private suspend fun loadM3uStaged(source: PlaylistSource, fp: String, hasCache: Boolean) {
        try {
            _status.value = LoadStatus.Loading(if (hasCache) "Actualizando lista…" else "Cargando lista…")
            val channels = parseM3uStreaming(source)
            if (channels.isEmpty()) throw IOException("La lista no contiene canales")
            val savedAt = System.currentTimeMillis()
            val grouped = HashMap<MediaKind, MutableList<Channel>>()
            for (kind in SECTION_ORDER) grouped[kind] = ArrayList()
            for (c in channels) {
                val kind = when (c.kind) {
                    MediaKind.MOVIE -> MediaKind.MOVIE
                    MediaKind.SERIES -> MediaKind.SERIES
                    else -> MediaKind.LIVE
                }
                grouped.getValue(kind).add(c)
            }
            val sections = LinkedHashMap<MediaKind, CachedSection>()
            for (kind in SECTION_ORDER) {
                sections[kind] = CachedSection(source.id, kind, fp, savedAt, grouped.getValue(kind))
            }
            runInterruptible(Dispatchers.IO) {
                for (section in sections.values) store.saveSection(section)
            }
            if (!isCurrent(source)) return
            seriesCache.clear()
        movieInfoCache.clear()
            publishSections(source.id, sections)
            _status.value = LoadStatus.Idle
            if (sections[MediaKind.LIVE]?.channels?.isNotEmpty() == true) ensureEpg(source)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isCurrent(source)) _status.value = LoadStatus.Error(prettyError(e))
        } catch (_: OutOfMemoryError) {
            if (isCurrent(source)) _status.value = LoadStatus.Error("Memoria insuficiente al cargar la lista")
        }
    }

    private suspend fun parseM3uStreaming(source: PlaylistSource): List<Channel> {
        if (source.url.startsWith("file://", true)) {
            return runInterruptible(Dispatchers.IO) { parseM3uFile(source) }
        }
        return fetchStreaming(source.url) { input ->
            InputStreamReader(input, Charsets.UTF_8).use { reader -> M3uParser.parse(reader, source.id) }
        }
    }

    private fun parseM3uFile(source: PlaylistSource): List<Channel> {
        val path = Uri.parse(source.url).path ?: throw IOException("Archivo no encontrado")
        val file = File(path)
        if (!file.exists()) throw IOException("Archivo no encontrado")
        return BufferedInputStream(file.inputStream(), STREAM_BUFFER).use { raw ->
            val stream = gzipAware(raw)
            InputStreamReader(stream, Charsets.UTF_8).use { reader ->
                M3uParser.parse(reader, source.id)
            }
        }
    }

    // ---------------------------------------------------------------- Xtream (en etapas secuenciales)

    private suspend fun loadXtreamStaged(
        source: PlaylistSource,
        fp: String,
        cached: MutableMap<MediaKind, CachedSection>
    ) {
        val server = XtreamApi.normalizeServer(source.url)
        val user = source.username
        val pass = source.password
        val sections = LinkedHashMap<MediaKind, CachedSection>()
        sections.putAll(cached)
        val errors = ArrayList<String>()

        _status.value = LoadStatus.Loading("Cargando canales en vivo…")
        try {
            val checkJson = httpText(XtreamApi.apiUrl(server, user, pass), "")
            if (!XtreamApi.isAuthOk(checkJson)) throw IOException("Usuario o contraseña incorrectos")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isCurrent(source)) _status.value = LoadStatus.Error(prettyError(e))
            return
        }
        if (!isCurrent(source)) return
        seriesCache.clear()
        movieInfoCache.clear()

        // ---- canales en vivo
        try {
            val categories = XtreamApi.parseCategories(
                httpText(XtreamApi.apiUrl(server, user, pass, "get_live_categories"), "")
            )
            val live = fetchStreaming(XtreamApi.apiUrl(server, user, pass, "get_live_streams")) { input ->
                XtreamApi.parseLiveStreams(input, source, categories)
            }
            if (live.isEmpty()) throw IOException("La lista no contiene canales")
            val section = CachedSection(source.id, MediaKind.LIVE, fp, System.currentTimeMillis(), live)
            runInterruptible(Dispatchers.IO) { store.saveSection(section) }
            if (!isCurrent(source)) return
            sections[MediaKind.LIVE] = section
            cached.remove(MediaKind.LIVE)
            publishSections(source.id, sections)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isCurrent(source)) return
            if (sections[MediaKind.LIVE] == null) {
                _status.value = LoadStatus.Error(prettyError(e))
                return
            }
            errors.add("Canales en vivo: ${prettyError(e)}")
        } catch (_: OutOfMemoryError) {
            if (!isCurrent(source)) return
            if (sections[MediaKind.LIVE] == null) {
                _status.value = LoadStatus.Error("Memoria insuficiente al cargar canales en vivo")
                return
            }
            errors.add("Canales en vivo: memoria insuficiente")
        }

        // ---- películas
        try {
            _status.value = LoadStatus.Loading("Cargando películas…")
            val categories = XtreamApi.parseCategories(
                httpText(XtreamApi.apiUrl(server, user, pass, "get_vod_categories"), "")
            )
            val movies = fetchStreaming(XtreamApi.apiUrl(server, user, pass, "get_vod_streams")) { input ->
                XtreamApi.parseVodStreams(input, source, categories)
            }
            val section = CachedSection(source.id, MediaKind.MOVIE, fp, System.currentTimeMillis(), movies)
            runInterruptible(Dispatchers.IO) { store.saveSection(section) }
            if (!isCurrent(source)) return
            sections[MediaKind.MOVIE] = section
            cached.remove(MediaKind.MOVIE)
            publishSections(source.id, sections)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isCurrent(source)) return
            errors.add("Películas: ${prettyError(e)}")
        } catch (_: OutOfMemoryError) {
            if (!isCurrent(source)) return
            errors.add("Películas: memoria insuficiente")
        }

        // ---- series
        try {
            _status.value = LoadStatus.Loading("Cargando series…")
            val categories = XtreamApi.parseCategories(
                httpText(XtreamApi.apiUrl(server, user, pass, "get_series_categories"), "")
            )
            val series = fetchStreaming(XtreamApi.apiUrl(server, user, pass, "get_series")) { input ->
                XtreamApi.parseSeries(input, source, categories)
            }
            val section = CachedSection(source.id, MediaKind.SERIES, fp, System.currentTimeMillis(), series)
            runInterruptible(Dispatchers.IO) { store.saveSection(section) }
            if (!isCurrent(source)) return
            sections[MediaKind.SERIES] = section
            cached.remove(MediaKind.SERIES)
            publishSections(source.id, sections)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isCurrent(source)) return
            errors.add("Series: ${prettyError(e)}")
        } catch (_: OutOfMemoryError) {
            if (!isCurrent(source)) return
            errors.add("Series: memoria insuficiente")
        }

        if (!isCurrent(source)) return
        if (sections[MediaKind.LIVE]?.channels?.isNotEmpty() == true) ensureEpg(source)
        _status.value = if (errors.isEmpty()) LoadStatus.Idle else LoadStatus.Error(errors.joinToString(" · "))
    }

    suspend fun seriesEpisodes(series: Channel): List<Channel> {
        seriesCache[series.id]?.let { return it }
        val source = _sources.value.firstOrNull { it.id == series.sourceId }
            ?: throw IOException("Fuente no encontrada")
        val url = XtreamApi.apiUrl(source.url, source.username, source.password, "get_series_info", "series_id=${series.seriesId}")
        // La descarga, el parseo JSON y la construcción de episodios se hacen en IO, no en Main.
        return withContext(Dispatchers.IO) {
            val json = httpText(url, "")
            val eps = XtreamApi.parseSeriesInfo(json, source, series)
            seriesCache[series.id] = eps
            eps
        }
    }

    /**
     * Ficha extendida de una película (solo cuentas Xtream). La lista de películas del servidor
     * no trae sinopsis, así que se pide al abrir su ficha. Null si no hay o falla.
     */
    suspend fun movieInfo(movie: Channel): MovieInfo? {
        movieInfoCache[movie.id]?.let { return it }
        val source = _sources.value.firstOrNull { it.id == movie.sourceId } ?: return null
        if (source.type != SourceType.XTREAM || movie.streamId.isBlank()) return null
        val url = XtreamApi.apiUrl(source.url, source.username, source.password, "get_vod_info", "vod_id=${movie.streamId}")
        return withContext(Dispatchers.IO) {
            val result = runCatching { XtreamApi.parseVodInfo(httpText(url, "")) }
            // Una ficha vacía también se guarda para no repetir la consulta en cada visita;
            // un error de red no, así se reintenta la próxima vez.
            val info = result.getOrNull()
            when {
                info != null -> movieInfoCache[movie.id] = info
                result.isSuccess -> movieInfoCache[movie.id] = MovieInfo()
            }
            info
        }
    }

    private fun cancelEpg() {
        epgJob?.cancel()
        epgJob = null
        epgCall?.cancel()
        epgCall = null
    }

    private fun ensureEpg(source: PlaylistSource) {
        if (!isCurrent(source)) return
        val url = source.epgUrl.ifBlank {
            if (source.type == SourceType.XTREAM) XtreamApi.epgUrl(source.url, source.username, source.password) else ""
        }
        if (url.isBlank()) {
            // Sin URL de EPG: se cancela cualquier descarga previa y se limpia la guía vieja.
            cancelEpg()
            _catalog.update { c -> if (c != null && c.sourceId == source.id) c.withEpg(emptyMap()) else c }
            return
        }
        cancelEpg()
        val request = runCatching {
            Request.Builder().url(url).header("User-Agent", DEFAULT_USER_AGENT).build()
        }.getOrNull() ?: return
        val call = client.newCall(request)
        epgCall = call
        epgJob = scope.launch {
            try {
                val now = System.currentTimeMillis()
                val epg = runInterruptible(Dispatchers.IO) {
                    call.execute().use { resp -> readStreaming(resp) { input -> XmltvParser.parse(input, now) } }
                }
                if (isCurrent(source) && epgCall === call) {
                    _catalog.update { c -> if (c != null && c.sourceId == source.id) c.withEpg(epg) else c }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // El EPG es opcional: si falla se conserva la guía anterior (o vacía).
            } catch (_: OutOfMemoryError) {
                // El EPG nunca debe tumbar la app: se conserva la guía anterior (o vacía).
            } finally {
                if (epgCall === call) epgCall = null
            }
        }
    }

    // ---------------------------------------------------------------- fuentes

    fun addSource(source: PlaylistSource, activate: Boolean = true) {
        val updated = _sources.value + source
        _sources.value = updated
        store.saveSources(updated)
        if (activate || _activeSourceId.value == null) {
            cancelEpg()
            _activeSourceId.value = source.id
            store.saveActiveSourceId(source.id)
            // No dejar visible el catálogo de la cuenta anterior mientras carga la nueva fuente.
            _catalog.value = null
            loadActive(refresh = true)
        }
    }

    fun removeSource(id: String) {
        val updated = _sources.value.filterNot { it.id == id }
        _sources.value = updated
        store.saveSources(updated)
        store.deleteCache(id)
        _recents.value = _recents.value.filterNot { it.sourceId == id }
        store.saveRecents(_recents.value)
        seriesCache.clear()
        movieInfoCache.clear()
        if (_activeSourceId.value == id || _activeSourceId.value == null) {
            cancelEpg()
            val nextId = updated.firstOrNull()?.id
            _activeSourceId.value = nextId
            store.saveActiveSourceId(nextId)
            if (_catalog.value?.sourceId == id) _catalog.value = null
            loadActive(refresh = false)
        }
    }

    fun setActiveSource(id: String) {
        if (_activeSourceId.value == id) return
        cancelEpg()
        _activeSourceId.value = id
        store.saveActiveSourceId(id)
        _catalog.value = null
        loadActive(refresh = false)
    }

    fun setEpgUrl(sourceId: String, epgUrl: String) {
        val updated = _sources.value.map { if (it.id == sourceId) it.copy(epgUrl = epgUrl.trim()) else it }
        _sources.value = updated
        store.saveSources(updated)
        updated.firstOrNull { it.id == sourceId }?.let { if (it.id == _activeSourceId.value) ensureEpg(it) }
    }

    fun importM3uFromUri(uri: Uri, displayName: String): PlaylistSource {
        val id = java.util.UUID.randomUUID().toString()
        val file = store.importedFile("$id.m3u")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No se pudo leer el archivo")
            input.use { src -> file.outputStream().use { out -> src.copyTo(out, STREAM_BUFFER) } }
        } catch (e: Exception) {
            runCatching { file.delete() }
            throw e
        }
        val source = PlaylistSource(id = id, name = displayName.ifBlank { "Lista importada" }, type = SourceType.M3U, url = "file://${file.absolutePath}")
        addSource(source, activate = true)
        return source
    }

    // ---------------------------------------------------------------- favoritos / recientes

    fun toggleFavorite(channelId: String) {
        val id = channelId.trim()
        if (id.isEmpty()) return
        val current = _favorites.value
        val next = if (id in current) current - id else current + id
        _favorites.value = next
        store.saveFavorites(next)
    }

    fun clearFavorites() {
        _favorites.value = emptySet()
        store.saveFavorites(emptySet())
        _favoriteSections.value = emptySet()
        store.saveFavoriteSections(emptySet())
    }

    fun toggleSectionFavorite(key: String) {
        if (com.lumotv.iptv.data.model.FavoriteKeys.parse(key) == null) return
        val current = _favoriteSections.value
        val next = if (key in current) current - key else current + key
        _favoriteSections.value = next
        store.saveFavoriteSections(next)
    }

    fun clearFavoriteSections() {
        _favoriteSections.value = emptySet()
        store.saveFavoriteSections(emptySet())
    }

    fun addRecent(channel: Channel) {
        val current = _recents.value
        // Una apertura accidental o un error de red no deben reemplazar el capítulo anterior.
        if (channel.kind == MediaKind.EPISODE && _progress.value[channel.id]?.canResume != true) return
        if (current.firstOrNull() == channel) return
        val next = WatchHistory.remember(current, channel, MAX_RECENTS)
        _recents.value = next
        store.saveRecents(next)
    }

    /** En versiones anteriores solo se guardaba el ID del episodio. Al abrir la
     * serie recuperamos su ficha sin pedir el catálogo de cada serie al inicio. */
    fun restoreEpisode(episodes: List<Channel>) {
        val latest = WatchHistory.latestEpisode(episodes, _progress.value) ?: return
        if (_recents.value.any { it.id == latest.id }) return
        addRecent(latest)
    }

    fun clearRecents() {
        _recents.value = emptyList()
        store.saveRecents(emptyList())
    }

    // ---------------------------------------------------------------- progreso / tema

    fun saveProgress(channel: Channel, positionMs: Long, durationMs: Long) {
        if (channel.kind != MediaKind.MOVIE && channel.kind != MediaKind.EPISODE) return
        if (durationMs <= 0L || positionMs < 0L) return
        val current = _progress.value
        val atEdge = positionMs <= PROGRESS_START_MS || positionMs >= durationMs - PROGRESS_END_MS
        if (atEdge) {
            if (channel.id !in current) return
            val next = LinkedHashMap<String, PlaybackProgress>(current.size)
            for ((id, p) in current) if (id != channel.id) next[id] = p
            _progress.value = next
            persistProgress()
            return
        }
        val entry = PlaybackProgress(
            positionMs = positionMs.coerceIn(0L, durationMs),
            durationMs = durationMs,
            updatedAt = System.currentTimeMillis()
        )
        // Camino habitual: el mapa ya está ordenado por updatedAt descendente y la entrada nueva
        // es la más reciente -> inserción directa sin ArrayList<Pair> ni ordenamiento.
        val next = LinkedHashMap<String, PlaybackProgress>(minOf(current.size + 1, MAX_PROGRESS_ENTRIES))
        next[channel.id] = entry
        var previous = entry.updatedAt
        var sorted = true
        var count = 1
        for ((id, p) in current) {
            if (id == channel.id) continue
            if (p.updatedAt > previous) sorted = false
            previous = p.updatedAt
            if (count < MAX_PROGRESS_ENTRIES) {
                next[id] = p
                count++
            }
        }
        if (!sorted) {
            // Reloj hacia atrás o mapa cargado fuera de orden: mismo resultado que el sort estable.
            val ordered = ArrayList<Pair<String, PlaybackProgress>>(current.size + 1)
            ordered.add(channel.id to entry)
            for ((id, p) in current) if (id != channel.id) ordered.add(id to p)
            ordered.sortByDescending { it.second.updatedAt }
            val rebuilt = LinkedHashMap<String, PlaybackProgress>(minOf(ordered.size, MAX_PROGRESS_ENTRIES))
            for ((id, p) in ordered) {
                if (rebuilt.size >= MAX_PROGRESS_ENTRIES) break
                rebuilt[id] = p
            }
            _progress.value = rebuilt
        } else {
            _progress.value = next
        }
        if (channel.kind == MediaKind.EPISODE && entry.canResume) addRecent(channel)
        persistProgress()
    }

    fun clearProgress(channelId: String) {
        val current = _progress.value
        if (channelId !in current) return
        val next = LinkedHashMap<String, PlaybackProgress>(current.size)
        for ((id, p) in current) if (id != channelId) next[id] = p
        _progress.value = next
        persistProgress()
    }

    fun clearAllProgress() {
        _progress.value = emptyMap()
        persistProgress()
    }

    /** Persiste el último mapa de progreso en IO (conflado: escrituras intermedias no bloquean Main). */
    private fun persistProgress() {
        progressPersist.trySend(Unit)
    }

    fun setPalette(id: String) {
        val clean = id.trim().take(32)
        if (clean.isEmpty() || clean == _paletteId.value) return
        _paletteId.value = clean
        store.savePaletteId(clean)
    }

    /** Ajustes y persistencia usan el mismo catálogo de fondos. */
    fun setBackground(id: String) {
        val clean = id.trim().lowercase(java.util.Locale.ROOT)
        if (clean.isEmpty() || clean == _backgroundId.value) return
        if (BackgroundStyle.entries.none { it.id == clean }) return
        if (clean == "imagen") {
            val path = _backgroundImagePath.value
            if (path == null || !File(path).exists()) return
        }
        _backgroundId.value = clean
        store.saveBackgroundId(clean)
    }

    /** Copia la imagen elegida por el usuario al almacenamiento privado y la usa como fondo. */
    fun setCustomBackground(uri: Uri): Boolean {
        val dir = store.backgroundDir()
        val target = File(dir, "fondo_${System.currentTimeMillis()}.img")
        return runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No se pudo leer la imagen")
            input.use { src ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = src.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BACKGROUND_BYTES) throw IOException("La imagen es demasiado grande (máximo 20 MB)")
                        out.write(buffer, 0, n)
                    }
                }
            }
            if (target.length() < 16L) {
                target.delete()
                throw IOException("La imagen está vacía")
            }
            val old = _backgroundImagePath.value
            _backgroundImagePath.value = target.absolutePath
            store.saveBackgroundImagePath(target.absolutePath)
            _backgroundId.value = "imagen"
            store.saveBackgroundId("imagen")
            runCatching { dir.listFiles()?.forEach { f -> if (f.name != target.name) f.delete() } }
            if (old != null && old != target.absolutePath) runCatching { File(old).delete() }
            true
        }.getOrElse {
            runCatching { target.delete() }
            false
        }
    }

    /**
     * Restablece los ajustes de la app a los de fábrica: color, fondo, buscador de carpetas,
     * subtítulos, reloj, adelantar y pistas recordadas. No toca listas, favoritos, carpetas
     * ni el progreso de lo que estás viendo.
     */
    fun resetAppSettings() {
        clearCustomBackground()
        setPalette("menta")
        setBackground("plano")
        setSearchFolders(false)
        viewer.resetAll()
    }

    fun clearCustomBackground() {
        val old = _backgroundImagePath.value
        _backgroundImagePath.value = null
        store.saveBackgroundImagePath(null)
        if (old != null) runCatching { File(old).delete() }
        if (_backgroundId.value == "imagen") {
            _backgroundId.value = "plano"
            store.saveBackgroundId("plano")
        }
    }

    // ---------------------------------------------------------------- carpetas personales

    /** Crea una carpeta con [name] (saneado). Devuelve la carpeta creada o null si el nombre queda vacío. */
    fun createFolder(name: String): Folder? {
        val clean = FolderRules.cleanName(name)
        if (clean.isEmpty()) return null
        val folder = Folder(name = clean)
        synchronized(foldersLock) {
            val next = _folders.value + folder
            _folders.value = next
            store.saveFolders(next)
        }
        return folder
    }

    /** Renombra la carpeta [id]. Devuelve false si no existe o el nombre queda vacío. */
    fun renameFolder(id: String, name: String): Boolean {
        val clean = FolderRules.cleanName(name)
        if (clean.isEmpty()) return false
        synchronized(foldersLock) {
            val current = _folders.value
            val idx = current.indexOfFirst { it.id == id }
            if (idx < 0) return false
            if (current[idx].name == clean) return true
            val next = current.toMutableList().also { it[idx] = current[idx].copy(name = clean) }
            _folders.value = next
            store.saveFolders(next)
            return true
        }
    }

    /** Borra la carpeta [id] y su marca de favorita. El contenido del catálogo no se toca. */
    fun deleteFolder(id: String) {
        synchronized(foldersLock) {
            val current = _folders.value
            if (current.none { it.id == id }) return
            val next = current.filterNot { it.id == id }
            _folders.value = next
            store.saveFolders(next)
            if (id in _favoriteFolders.value) {
                val favs = _favoriteFolders.value - id
                _favoriteFolders.value = favs
                store.saveFavoriteFolders(favs)
            }
        }
    }

    /** Agrega [channelId] a la carpeta [folderId]. Devuelve false si ya estaba, no existe o la carpeta está llena. */
    fun addToFolder(folderId: String, channelId: String): Boolean {
        synchronized(foldersLock) {
            val current = _folders.value
            val idx = current.indexOfFirst { it.id == folderId }
            if (idx < 0) return false
            val updated = FolderRules.addItem(current[idx], channelId) ?: return false
            val next = current.toMutableList().also { it[idx] = updated }
            _folders.value = next
            store.saveFolders(next)
            return true
        }
    }

    /** Quita [channelId] de la carpeta [folderId]. Devuelve false si no estaba o la carpeta no existe. */
    fun removeFromFolder(folderId: String, channelId: String): Boolean {
        synchronized(foldersLock) {
            val current = _folders.value
            val idx = current.indexOfFirst { it.id == folderId }
            if (idx < 0) return false
            val updated = FolderRules.removeItem(current[idx], channelId) ?: return false
            val next = current.toMutableList().also { it[idx] = updated }
            _folders.value = next
            store.saveFolders(next)
            return true
        }
    }

    /** Agrega o quita [channelId] de la carpeta [folderId] según corresponda. */
    fun toggleFolderItem(folderId: String, channelId: String): Boolean {
        val id = channelId.trim()
        if (id.isEmpty()) return false
        synchronized(foldersLock) {
            val current = _folders.value
            val idx = current.indexOfFirst { it.id == folderId }
            if (idx < 0) return false
            val folder = current[idx]
            val updated = if (id in folder.itemIds) {
                FolderRules.removeItem(folder, id)
            } else {
                FolderRules.addItem(folder, id)
            } ?: return false
            val next = current.toMutableList().also { it[idx] = updated }
            _folders.value = next
            store.saveFolders(next)
            return true
        }
    }

    /** Marca o desmarca una carpeta como favorita. */
    fun toggleFolderFavorite(folderId: String) {
        synchronized(foldersLock) {
            if (_folders.value.none { it.id == folderId }) return
            val current = _favoriteFolders.value
            val next = if (folderId in current) current - folderId else current + folderId
            _favoriteFolders.value = next
            store.saveFavoriteFolders(next)
        }
    }

    fun clearFavoriteFolders() {
        synchronized(foldersLock) {
            if (_favoriteFolders.value.isEmpty()) return
            _favoriteFolders.value = emptySet()
            store.saveFavoriteFolders(emptySet())
        }
    }

    /** Activa o desactiva que el buscador global incluya el contenido de las carpetas. */
    fun setSearchFolders(enabled: Boolean) {
        if (_searchFolders.value == enabled) return
        _searchFolders.value = enabled
        store.saveSearchFolders(enabled)
    }

    // ---------------------------------------------------------------- red

    private suspend fun httpText(url: String, userAgent: String = ""): String =
        fetchStreaming(url, userAgent) { input ->
            InputStreamReader(input, Charsets.UTF_8).use { it.readText() }
        }

    /** Abre la respuesta HTTP y entrega su cuerpo como InputStream (sin acumular el JSON en memoria). */
    private suspend fun <T> fetchStreaming(
        url: String,
        userAgent: String = "",
        parse: (InputStream) -> T
    ): T =
        runInterruptible(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent.ifBlank { DEFAULT_USER_AGENT })
                .build()
            client.newCall(req).execute().use { resp -> readStreaming(resp, parse) }
        }

    private fun <T> readStreaming(resp: Response, parse: (InputStream) -> T): T {
        if (!resp.isSuccessful) throw IOException("El servidor respondió HTTP ${resp.code}")
        val body = resp.body ?: throw IOException("Respuesta vacía del servidor")
        val raw = BufferedInputStream(body.byteStream(), STREAM_BUFFER)
        val stream = gzipAware(raw)
        return stream.use { input -> parse(input) }
    }

    private fun gzipAware(input: BufferedInputStream): InputStream {
        input.mark(2)
        val b0 = input.read()
        val b1 = input.read()
        input.reset()
        return if (b0 == 0x1f && b1 == 0x8b) GZIPInputStream(input, STREAM_BUFFER) else input
    }

    private fun prettyError(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "Sin conexión a internet o servidor inexistente"
        is java.net.SocketTimeoutException -> "El servidor tardó demasiado en responder"
        is org.json.JSONException -> "El servidor no respondió como Xtream Codes"
        else -> e.message?.take(140) ?: "No se pudo cargar la lista"
    }

    companion object {
        private const val CACHE_TTL_MS = 6 * 3_600_000L
        private const val MAX_RECENTS = 20
        private const val MAX_BACKGROUND_BYTES = 20L * 1024 * 1024
        private const val MAX_PROGRESS_ENTRIES = 500
        private const val PROGRESS_START_MS = 5_000L
        private const val PROGRESS_END_MS = 15_000L
        private const val STREAM_BUFFER = 1 shl 16
        private val SECTION_ORDER = listOf(MediaKind.LIVE, MediaKind.MOVIE, MediaKind.SERIES)
    }
}

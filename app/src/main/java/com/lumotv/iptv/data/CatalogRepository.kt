package com.lumotv.iptv.data

import android.content.Context
import android.net.Uri
import com.lumotv.iptv.data.m3u.M3uParser
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.DEFAULT_USER_AGENT
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.xmltv.XmltvParser
import com.lumotv.iptv.data.xtream.XtreamApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.Reader
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Fuente única de verdad de la app: carga listas M3U / Xtream Codes en etapas, EPG XMLTV en
 * streaming, caché binaria por secciones, favoritos, historial, progreso y tema.
 * La UI solo observa sus StateFlow.
 */
class CatalogRepository(private val context: Context, private val store: PlaylistStore) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

    private val _recents = MutableStateFlow(store.loadRecents())
    val recents: StateFlow<List<Channel>> = _recents.asStateFlow()

    private val _progress = MutableStateFlow(store.loadProgress())
    val progress: StateFlow<Map<String, PlaybackProgress>> = _progress.asStateFlow()

    private val _paletteId = MutableStateFlow(store.loadPaletteId())
    val paletteId: StateFlow<String> = _paletteId.asStateFlow()

    private var loadJob: Job? = null
    private var epgJob: Job? = null

    @Volatile
    private var epgCall: Call? = null
    private val seriesCache = HashMap<String, List<Channel>>()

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
                store.loadSections(source.id).filterValues { it.fingerprint == fp }.toMutableMap()
            }
        }
        val oldEpg = existing?.epg ?: _catalog.value?.takeIf { it.sourceId == source.id }?.epg ?: emptyMap()
        val publishCached = cached.isNotEmpty() && existing == null
        existing = null // no retener el catálogo anterior durante toda la carga
        if (publishCached) {
            _catalog.value = Catalog(source.id, combineSections(cached), oldEpg)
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
        _catalog.value = Catalog(sourceId, combineSections(sections), oldEpg)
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
        val json = httpText(url, "")
        val eps = XtreamApi.parseSeriesInfo(json, source, series)
        seriesCache[series.id] = eps
        return eps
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
            loadActive(refresh = true)
        }
    }

    fun removeSource(id: String) {
        val updated = _sources.value.filterNot { it.id == id }
        _sources.value = updated
        store.saveSources(updated)
        store.deleteCache(id)
        seriesCache.clear()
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
        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            ?: throw IOException("No se pudo leer el archivo")
        val source = PlaylistSource(id = id, name = displayName.ifBlank { "Lista importada" }, type = SourceType.M3U, url = "file://${file.absolutePath}")
        addSource(source, activate = true)
        return source
    }

    // ---------------------------------------------------------------- favoritos / recientes

    fun toggleFavorite(channelId: String) {
        val current = _favorites.value
        val next = if (channelId in current) current - channelId else current + channelId
        _favorites.value = next
        store.saveFavorites(next)
    }

    fun clearFavorites() {
        _favorites.value = emptySet()
        store.saveFavorites(emptySet())
    }

    fun addRecent(channel: Channel) {
        if (channel.kind == MediaKind.EPISODE) return
        val next = (listOf(channel) + _recents.value.filterNot { it.id == channel.id }).take(MAX_RECENTS)
        _recents.value = next
        store.saveRecents(next)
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
            current.forEach { (id, p) -> if (id != channel.id) next[id] = p }
            _progress.value = next
            store.saveProgress(next)
            return
        }
        val entry = PlaybackProgress(
            positionMs = positionMs.coerceIn(0L, durationMs),
            durationMs = durationMs,
            updatedAt = System.currentTimeMillis()
        )
        val ordered = ArrayList<Pair<String, PlaybackProgress>>(current.size + 1)
        ordered.add(channel.id to entry)
        current.forEach { (id, p) -> if (id != channel.id) ordered.add(id to p) }
        ordered.sortByDescending { it.second.updatedAt }
        val next = LinkedHashMap<String, PlaybackProgress>()
        for ((id, p) in ordered) {
            if (next.size >= MAX_PROGRESS_ENTRIES) break
            next[id] = p
        }
        _progress.value = next
        store.saveProgress(next)
    }

    fun clearProgress(channelId: String) {
        val current = _progress.value
        if (channelId !in current) return
        val next = LinkedHashMap<String, PlaybackProgress>(current.size)
        current.forEach { (id, p) -> if (id != channelId) next[id] = p }
        _progress.value = next
        store.saveProgress(next)
    }

    fun clearAllProgress() {
        _progress.value = emptyMap()
        store.saveProgress(emptyMap())
    }

    fun setPalette(id: String) {
        val clean = id.trim().take(32)
        if (clean.isEmpty() || clean == _paletteId.value) return
        _paletteId.value = clean
        store.savePaletteId(clean)
    }

    // ---------------------------------------------------------------- red

    private suspend fun httpBytes(url: String, userAgent: String = "", headers: Map<String, String> = emptyMap()): ByteArray =
        runInterruptible(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent.ifBlank { DEFAULT_USER_AGENT })
                .apply { headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) header(k, v) } }
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("El servidor respondió HTTP ${resp.code}")
                resp.body?.bytes() ?: ByteArray(0)
            }
        }

    private suspend fun httpText(url: String, userAgent: String = ""): String {
        val bytes = httpBytes(url, userAgent)
        return openReader(bytes).use { it.readText() }
    }

    /** Abre la respuesta HTTP y entrega su cuerpo como InputStream (sin acumular el JSON en memoria). */
    private suspend fun <T> fetchStreaming(url: String, parse: (InputStream) -> T): T =
        runInterruptible(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DEFAULT_USER_AGENT)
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

    private fun openReader(bytes: ByteArray): Reader {
        val stream = if (isGzip(bytes)) GZIPInputStream(ByteArrayInputStream(bytes)) else ByteArrayInputStream(bytes)
        return InputStreamReader(stream, Charsets.UTF_8)
    }

    private fun isGzip(bytes: ByteArray): Boolean =
        bytes.size > 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()

    private fun prettyError(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "Sin conexión a internet o servidor inexistente"
        is java.net.SocketTimeoutException -> "El servidor tardó demasiado en responder"
        is org.json.JSONException -> "El servidor no respondió como Xtream Codes"
        else -> e.message?.take(140) ?: "No se pudo cargar la lista"
    }

    companion object {
        private const val CACHE_TTL_MS = 6 * 3_600_000L
        private const val MAX_RECENTS = 20
        private const val MAX_PROGRESS_ENTRIES = 500
        private const val PROGRESS_START_MS = 5_000L
        private const val PROGRESS_END_MS = 15_000L
        private const val STREAM_BUFFER = 1 shl 16
        private val SECTION_ORDER = listOf(MediaKind.LIVE, MediaKind.MOVIE, MediaKind.SERIES)
    }
}

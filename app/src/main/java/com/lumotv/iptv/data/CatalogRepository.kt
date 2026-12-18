package com.lumotv.iptv.data

import android.content.Context
import android.net.Uri
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.DEFAULT_USER_AGENT
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.m3u.M3uParser
import com.lumotv.iptv.data.xmltv.XmltvParser
import com.lumotv.iptv.data.xtream.XtreamApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.Reader
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Fuente única de verdad de la app: carga listas M3U / Xtream Codes, EPG XMLTV, caché local,
 * favoritos e historial. La UI solo observa sus StateFlow.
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

    private var loadJob: Job? = null
    private var epgJob: Job? = null
    private val seriesCache = HashMap<String, List<Channel>>()

    fun start() {
        scope.launch { loadActiveInternal(refresh = false) }
    }

    fun loadActive(refresh: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch { loadActiveInternal(refresh) }
    }

    private suspend fun loadActiveInternal(refresh: Boolean) {
        val source = _sources.value.firstOrNull { it.id == _activeSourceId.value } ?: _sources.value.firstOrNull()
        if (source == null) {
            _catalog.value = null
            _status.value = LoadStatus.Idle
            return
        }
        val cached = runInterruptible(Dispatchers.IO) { store.loadCache(source.id) }
        val cacheValid = cached != null && cached.fingerprint == source.fingerprint()
        if (cacheValid && cached != null) {
            val oldEpg = _catalog.value?.takeIf { it.sourceId == source.id }?.epg ?: emptyMap()
            _catalog.value = Catalog(source.id, cached.channels, oldEpg)
        }
        val fresh = cacheValid && !refresh && System.currentTimeMillis() - cached!!.savedAt < CACHE_TTL_MS
        if (fresh) {
            _status.value = LoadStatus.Idle
            ensureEpg(source)
            return
        }
        try {
            _status.value = LoadStatus.Loading(if (cacheValid) "Actualizando lista…" else "Cargando lista…")
            val channels = fetchChannels(source)
            if (channels.isEmpty()) throw IOException("La lista no contiene canales")
            runInterruptible(Dispatchers.IO) {
                store.saveCache(CachedCatalog(source.id, source.fingerprint(), System.currentTimeMillis(), channels))
            }
            seriesCache.clear()
            _catalog.value = Catalog(source.id, channels, emptyMap())
            _status.value = LoadStatus.Idle
            ensureEpg(source)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.value = LoadStatus.Error(prettyError(e))
        }
    }

    private suspend fun fetchChannels(source: PlaylistSource): List<Channel> = when (source.type) {
        SourceType.M3U -> fetchM3u(source)
        SourceType.XTREAM -> fetchXtream(source)
    }

    private suspend fun fetchM3u(source: PlaylistSource): List<Channel> {
        val bytes = if (source.url.startsWith("file://", true)) {
            runInterruptible(Dispatchers.IO) {
                File(Uri.parse(source.url).path ?: throw IOException("Archivo no encontrado")).readBytes()
            }
        } else {
            httpBytes(source.url, "")
        }
        return openReader(bytes).use { M3uParser.parse(it, source.id) }
    }

    private suspend fun fetchXtream(source: PlaylistSource): List<Channel> = coroutineScope {
        val server = XtreamApi.normalizeServer(source.url)
        val user = source.username
        val pass = source.password
        val checkJson = httpText(XtreamApi.apiUrl(server, user, pass), "")
        if (!XtreamApi.isAuthOk(checkJson)) throw IOException("Usuario o contraseña incorrectos")

        val liveCats = async { XtreamApi.parseCategories(httpText(XtreamApi.apiUrl(server, user, pass, "get_live_categories"), "")) }
        val vodCats = async { XtreamApi.parseCategories(httpText(XtreamApi.apiUrl(server, user, pass, "get_vod_categories"), "")) }
        val seriesCats = async { XtreamApi.parseCategories(httpText(XtreamApi.apiUrl(server, user, pass, "get_series_categories"), "")) }
        val liveJson = async { httpText(XtreamApi.apiUrl(server, user, pass, "get_live_streams"), "") }
        val vodJson = async { httpText(XtreamApi.apiUrl(server, user, pass, "get_vod_streams"), "") }
        val seriesJson = async { httpText(XtreamApi.apiUrl(server, user, pass, "get_series"), "") }

        val out = ArrayList<Channel>(4096)
        out += XtreamApi.parseLiveStreams(liveJson.await(), source, liveCats.await())
        out += XtreamApi.parseVodStreams(vodJson.await(), source, vodCats.await())
        out += XtreamApi.parseSeries(seriesJson.await(), source, seriesCats.await())
        out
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

    private fun ensureEpg(source: PlaylistSource) {
        val url = source.epgUrl.ifBlank {
            if (source.type == SourceType.XTREAM) XtreamApi.epgUrl(source.url, source.username, source.password) else ""
        }
        if (url.isBlank()) return
        epgJob?.cancel()
        epgJob = scope.launch {
            runCatching {
                val bytes = httpBytes(url, "")
                val stream = if (isGzip(bytes)) GZIPInputStream(ByteArrayInputStream(bytes)) else ByteArrayInputStream(bytes)
                stream.use { input ->
                    val epg = XmltvParser.parse(input, System.currentTimeMillis())
                    _catalog.update { c -> if (c != null && c.sourceId == source.id) c.copy(epg = epg) else c }
                }
            }
        }
    }

    // ---------------------------------------------------------------- fuentes

    fun addSource(source: PlaylistSource, activate: Boolean = true) {
        val updated = _sources.value + source
        _sources.value = updated
        store.saveSources(updated)
        if (activate || _activeSourceId.value == null) {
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
            val nextId = updated.firstOrNull()?.id
            _activeSourceId.value = nextId
            store.saveActiveSourceId(nextId)
            if (_catalog.value?.sourceId == id) _catalog.value = null
            loadActive(refresh = false)
        }
    }

    fun setActiveSource(id: String) {
        if (_activeSourceId.value == id) return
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
    }
}
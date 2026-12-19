package com.lumotv.iptv.data.model

import androidx.compose.runtime.Immutable
import org.json.JSONObject
import java.util.UUID

const val DEFAULT_USER_AGENT = "LoncoIPTV/1.0 (Android TV)"

enum class MediaKind { LIVE, MOVIE, SERIES, EPISODE }

enum class SourceType { M3U, XTREAM }

sealed interface LoadStatus {
    data object Idle : LoadStatus
    data class Loading(val message: String) : LoadStatus
    data class Error(val message: String) : LoadStatus
}

@Immutable
data class PlaylistSource(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: SourceType,
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val epgUrl: String = "",
    val addedAt: Long = System.currentTimeMillis()
) {
    fun fingerprint(): String = "$type|$url|$username|$password"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("type", type.name)
        put("url", url)
        put("username", username)
        put("password", password)
        put("epgUrl", epgUrl)
        put("addedAt", addedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = PlaylistSource(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = o.optString("name"),
            type = runCatching { SourceType.valueOf(o.optString("type")) }.getOrDefault(SourceType.M3U),
            url = o.optString("url"),
            username = o.optString("username"),
            password = o.optString("password"),
            epgUrl = o.optString("epgUrl"),
            addedAt = o.optLong("addedAt")
        )
    }
}

@Immutable
data class Channel(
    val id: String,
    val sourceId: String,
    val name: String,
    val url: String,
    val logo: String = "",
    val group: String = "",
    val tvgId: String = "",
    val kind: MediaKind = MediaKind.LIVE,
    val streamId: String = "",
    val seriesId: String = "",
    val seriesName: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    val rating: String = "",
    val plot: String = "",
    val year: String = "",
    val duration: String = "",
    val headers: Map<String, String> = emptyMap()
) {
    val userAgent: String
        get() {
            if (headers.isEmpty()) return ""
            for ((k, v) in headers) if (k.equals("User-Agent", true)) return v
            return ""
        }
    val referer: String
        get() {
            if (headers.isEmpty()) return ""
            for ((k, v) in headers) if (k.equals("Referer", true)) return v
            return ""
        }
    val displayGroup: String
        get() = group.ifBlank { "Sin categoría" }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("sourceId", sourceId)
        put("name", name)
        put("url", url)
        put("logo", logo)
        put("group", group)
        put("tvgId", tvgId)
        put("kind", kind.name)
        put("streamId", streamId)
        put("seriesId", seriesId)
        put("seriesName", seriesName)
        put("season", season)
        put("episode", episode)
        put("rating", rating)
        put("plot", plot)
        put("year", year)
        put("duration", duration)
        if (headers.isNotEmpty()) {
            val h = JSONObject()
            headers.forEach { (k, v) -> h.put(k, v) }
            put("headers", h)
        }
    }

    companion object {
        fun fromJson(o: JSONObject): Channel {
            val headers = LinkedHashMap<String, String>()
            o.optJSONObject("headers")?.let { h ->
                for (key in h.keys()) headers[key] = h.optString(key)
            }
            return Channel(
                id = o.optString("id"),
                sourceId = o.optString("sourceId"),
                name = o.optString("name"),
                url = o.optString("url"),
                logo = o.optString("logo"),
                group = o.optString("group"),
                tvgId = o.optString("tvgId"),
                kind = runCatching { MediaKind.valueOf(o.optString("kind")) }.getOrDefault(MediaKind.LIVE),
                streamId = o.optString("streamId"),
                seriesId = o.optString("seriesId"),
                seriesName = o.optString("seriesName"),
                season = o.optInt("season"),
                episode = o.optInt("episode"),
                rating = o.optString("rating"),
                plot = o.optString("plot"),
                year = o.optString("year"),
                duration = o.optString("duration"),
                headers = headers
            )
        }
    }
}

@Immutable
data class EpgProgram(
    val title: String,
    val description: String,
    val startMs: Long,
    val stopMs: Long
) {
    fun progress(nowMs: Long): Float =
        if (stopMs <= startMs) 0f else ((nowMs - startMs).toFloat() / (stopMs - startMs)).coerceIn(0f, 1f)
}

@Immutable
data class EpgNowNext(
    val current: EpgProgram? = null,
    val next: EpgProgram? = null
)

@Immutable
class Catalog(
    val sourceId: String,
    val channels: List<Channel>,
    val epg: Map<String, EpgNowNext> = emptyMap()
) {
    private class Slices(
        private val channels: List<Channel>,
        private val liveOverride: List<Channel>? = null,
        private val moviesOverride: List<Channel>? = null,
        private val seriesOverride: List<Channel>? = null
    ) {
        val live: List<Channel> by lazy { liveOverride ?: channels.filter { it.kind == MediaKind.LIVE } }
        val movies: List<Channel> by lazy { moviesOverride ?: channels.filter { it.kind == MediaKind.MOVIE } }
        val series: List<Channel> by lazy { seriesOverride ?: channels.filter { it.kind == MediaKind.SERIES } }
        val byId: Map<String, Channel> by lazy { channels.associateBy { it.id } }
    }

    private var sharedSlices: Slices? = null

    private constructor(
        sourceId: String,
        channels: List<Channel>,
        epg: Map<String, EpgNowNext>,
        slices: Slices
    ) : this(sourceId, channels, epg) {
        sharedSlices = slices
    }

    private val slices: Slices by lazy { sharedSlices ?: Slices(channels) }

    val live: List<Channel> get() = slices.live
    val movies: List<Channel> get() = slices.movies
    val series: List<Channel> get() = slices.series
    val byId: Map<String, Channel> get() = slices.byId

    fun withEpg(newEpg: Map<String, EpgNowNext>): Catalog = Catalog(sourceId, channels, newEpg, slices)

    fun ofKind(kind: MediaKind): List<Channel> = when (kind) {
        MediaKind.LIVE -> live
        MediaKind.MOVIE -> movies
        MediaKind.SERIES -> series
        MediaKind.EPISODE -> emptyList()
    }

    fun groups(kind: MediaKind): List<String> {
        val out = LinkedHashSet<String>()
        for (c in ofKind(kind)) out.add(c.displayGroup)
        return out.toList()
    }

    fun of(kind: MediaKind, group: String?): List<Channel> {
        val base = ofKind(kind)
        return if (group == null) base else base.filter { it.displayGroup == group }
    }

    companion object {
        /**
         * Construye un catálogo cuyas secciones ya vienen separadas por tipo (caché/etapas de carga),
         * evitando re-filtrar las 128k entradas al primer acceso a [live]/[movies]/[series].
         */
        internal fun fromSlices(
            sourceId: String,
            channels: List<Channel>,
            live: List<Channel>,
            movies: List<Channel>,
            series: List<Channel>,
            epg: Map<String, EpgNowNext> = emptyMap()
        ): Catalog = Catalog(sourceId, channels, epg, Slices(channels, live, movies, series))
    }
}
/** Ficha extendida de una película (Xtream get_vod_info). Campos vacíos si el servidor no los trae. */
data class MovieInfo(
    val plot: String = "",
    val genre: String = "",
    val director: String = "",
    val cast: String = "",
    val duration: String = "",
    val rating: String = "",
    val year: String = "",
    val backdrop: String = ""
)

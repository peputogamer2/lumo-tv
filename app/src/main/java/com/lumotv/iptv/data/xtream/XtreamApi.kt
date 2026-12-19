package com.lumotv.iptv.data.xtream

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.MovieInfo
import com.lumotv.iptv.data.model.PlaylistSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URLEncoder

/**
 * Cliente del protocolo Xtream Codes (player_api.php): URLs de API/streams y conversión de
 * respuestas JSON a [Channel]. Sin dependencias de Android para poder testearlo en la JVM.
 */
object XtreamApi {

    fun normalizeServer(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return s
        if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
        var end = s.length
        while (end > 0 && s[end - 1] == '/') end--
        return if (end == s.length) s else s.substring(0, end)
    }

    private fun streamBase(server: String, user: String, pass: String, path: String): String =
        "${normalizeServer(server)}/$path/${enc(user)}/${enc(pass)}/"

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    fun apiUrl(server: String, user: String, pass: String, action: String? = null, extra: String = ""): String {
        val sb = StringBuilder(normalizeServer(server))
            .append("/player_api.php?username=").append(enc(user))
            .append("&password=").append(enc(pass))
        if (action != null) sb.append("&action=").append(action)
        if (extra.isNotEmpty()) sb.append('&').append(extra)
        return sb.toString()
    }

    fun liveUrl(server: String, user: String, pass: String, streamId: String, ext: String = "m3u8"): String =
        "${normalizeServer(server)}/live/${enc(user)}/${enc(pass)}/$streamId.${ext.ifBlank { "m3u8" }}"

    fun movieUrl(server: String, user: String, pass: String, streamId: String, ext: String): String =
        "${normalizeServer(server)}/movie/${enc(user)}/${enc(pass)}/$streamId.${ext.ifBlank { "mp4" }}"

    fun episodeUrl(server: String, user: String, pass: String, episodeId: String, ext: String): String =
        "${normalizeServer(server)}/series/${enc(user)}/${enc(pass)}/$episodeId.${ext.ifBlank { "mp4" }}"

    fun epgUrl(server: String, user: String, pass: String): String =
        "${normalizeServer(server)}/xmltv.php?username=${enc(user)}&password=${enc(pass)}"

    fun parseCategories(json: String): Map<String, String> {
        val map = HashMap<String, String>()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return map
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            map[o.optString("category_id")] = o.optString("category_name")
        }
        return map
    }

    fun isAuthOk(json: String): Boolean {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return false
        val userInfo = root.optJSONObject("user_info") ?: return false
        return userInfo.optInt("auth", 1) != 0
    }

    fun parseLiveStreams(
        json: String,
        source: PlaylistSource,
        categories: Map<String, String>,
        ext: String = "m3u8"
    ): List<Channel> = runCatching {
        parseLiveStreams(ByteArrayInputStream(json.toByteArray(Charsets.UTF_8)), source, categories, ext)
    }.getOrElse { emptyList() }

    fun parseLiveStreams(
        input: InputStream,
        source: PlaylistSource,
        categories: Map<String, String>,
        ext: String = "m3u8"
    ): List<Channel> {
        val out = ArrayList<Channel>(4096)
        // Base de URL y credenciales codificadas una sola vez por listado (no por cada canal).
        val base = streamBase(source.url, source.username, source.password, "live")
        val safeExt = ext.ifBlank { "m3u8" }
        val idPrefix = "${source.id}:live:"
        val seenIds = HashSet<String>()
        StreamingJson.forEachObject(InputStreamReader(input, Charsets.UTF_8)) { o ->
            val streamId = StreamingJson.asString(o["stream_id"]) ?: return@forEachObject
            if (!seenIds.add(streamId)) return@forEachObject
            out.add(
                Channel(
                    id = "$idPrefix$streamId",
                    sourceId = source.id,
                    name = StreamingJson.asText(o["name"]).ifBlank { "Canal $streamId" },
                    url = "$base$streamId.$safeExt",
                    logo = StreamingJson.asText(o["stream_icon"]),
                    group = categories[StreamingJson.asText(o["category_id"])] ?: "Sin categoría",
                    tvgId = StreamingJson.asText(o["epg_channel_id"]),
                    kind = MediaKind.LIVE,
                    streamId = streamId
                )
            )
        }
        return out
    }

    fun parseVodStreams(json: String, source: PlaylistSource, categories: Map<String, String>): List<Channel> =
        runCatching {
            parseVodStreams(ByteArrayInputStream(json.toByteArray(Charsets.UTF_8)), source, categories)
        }.getOrElse { emptyList() }

    fun parseVodStreams(
        input: InputStream,
        source: PlaylistSource,
        categories: Map<String, String>
    ): List<Channel> {
        val out = ArrayList<Channel>(4096)
        val base = streamBase(source.url, source.username, source.password, "movie")
        val idPrefix = "${source.id}:movie:"
        val seenIds = HashSet<String>()
        StreamingJson.forEachObject(InputStreamReader(input, Charsets.UTF_8)) { o ->
            val streamId = StreamingJson.asString(o["stream_id"]) ?: return@forEachObject
            if (!seenIds.add(streamId)) return@forEachObject
            val ext = StreamingJson.asText(o["container_extension"]).ifBlank { "mp4" }
            out.add(
                Channel(
                    id = "$idPrefix$streamId",
                    sourceId = source.id,
                    name = StreamingJson.asText(o["name"]).ifBlank { "Película $streamId" },
                    url = "$base$streamId.$ext",
                    logo = StreamingJson.asText(o["stream_icon"]),
                    group = categories[StreamingJson.asText(o["category_id"])] ?: "Sin categoría",
                    kind = MediaKind.MOVIE,
                    streamId = streamId,
                    rating = StreamingJson.asString(o["rating"])?.takeIf { it != "null" }.orEmpty(),
                    plot = StreamingJson.asText(o["plot"]),
                    year = StreamingJson.asText(o["year"]).ifBlank {
                        StreamingJson.asText(o["releaseDate"]).take(4)
                    }
                )
            )
        }
        return out
    }

    fun parseSeries(json: String, source: PlaylistSource, categories: Map<String, String>): List<Channel> =
        runCatching {
            parseSeries(ByteArrayInputStream(json.toByteArray(Charsets.UTF_8)), source, categories)
        }.getOrElse { emptyList() }

    fun parseSeries(
        input: InputStream,
        source: PlaylistSource,
        categories: Map<String, String>
    ): List<Channel> {
        val out = ArrayList<Channel>(4096)
        val idPrefix = "${source.id}:series:"
        val seenIds = HashSet<String>()
        StreamingJson.forEachObject(InputStreamReader(input, Charsets.UTF_8)) { o ->
            val seriesId = StreamingJson.asString(o["series_id"]) ?: return@forEachObject
            if (!seenIds.add(seriesId)) return@forEachObject
            val rating = StreamingJson.asString(o["rating"])?.takeIf { it != "null" && it.isNotBlank() }
                ?: StreamingJson.asString(o["rating_5based"])?.takeIf { it != "null" && it.isNotBlank() }
                    .orEmpty()
            out.add(
                Channel(
                    id = "$idPrefix$seriesId",
                    sourceId = source.id,
                    name = StreamingJson.asText(o["name"]).ifBlank { "Serie $seriesId" },
                    url = "",
                    logo = StreamingJson.asText(o["cover"]).ifBlank { StreamingJson.asText(o["stream_icon"]) },
                    group = categories[StreamingJson.asText(o["category_id"])] ?: "Sin categoría",
                    kind = MediaKind.SERIES,
                    seriesId = seriesId,
                    rating = rating,
                    plot = StreamingJson.asText(o["plot"]),
                    year = StreamingJson.asText(o["releaseDate"]).take(4)
                )
            )
        }
        return out
    }

    /** Lee la ficha de una película (get_vod_info): sinopsis, género, director, reparto, duración… */
    fun parseVodInfo(json: String): MovieInfo? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val info = root.optJSONObject("info") ?: return null
        fun str(vararg keys: String): String {
            for (k in keys) {
                if (!info.has(k) || info.isNull(k)) continue
                val v = info.opt(k)
                val text = when (v) {
                    is org.json.JSONArray -> (0 until v.length()).mapNotNull { i -> v.optString(i).takeIf { it.isNotBlank() && it != "null" } }.firstOrNull().orEmpty()
                    else -> v?.toString().orEmpty()
                }.trim()
                if (text.isNotEmpty() && text != "null" && text != "0") return text
            }
            return ""
        }
        val secs = str("duration_secs").toLongOrNull() ?: 0L
        val duration = str("duration").ifBlank { if (secs > 0) "${secs / 60}" else "" }
        return MovieInfo(
            plot = str("plot", "description"),
            genre = str("genre"),
            director = str("director"),
            cast = str("cast", "actors"),
            duration = duration,
            rating = str("rating"),
            year = Regex("\\d{4}").find(str("releasedate", "release_date", "year"))?.value.orEmpty(),
            backdrop = str("backdrop_path", "cover_big", "movie_image")
        )
    }

    fun parseSeriesInfo(json: String, source: PlaylistSource, series: Channel): List<Channel> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val episodesObj = root.optJSONObject("episodes") ?: return emptyList()
        val out = ArrayList<Channel>()
        val keys = episodesObj.keys().asSequence().map { it to (it.toIntOrNull() ?: 0) }
            .sortedBy { it.second }.map { it.first }.toList()
        val base = streamBase(source.url, source.username, source.password, "series")
        val idPrefix = "${source.id}:episode:"
        for (k in keys) {
            val arr = episodesObj.optJSONArray(k) ?: continue
            val keySeason = k.toIntOrNull() ?: 0
            for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                val epId = e.opt("id")?.toString() ?: continue
                val ext = e.optString("container_extension").ifBlank { "mp4" }
                val info = e.optJSONObject("info")
                val season = e.optInt("season", keySeason)
                val epNum = e.optInt("episode_num", 0)
                val title = e.optString("title").ifBlank { "Episodio $epNum" }
                out.add(
                    Channel(
                        id = "$idPrefix$epId",
                        sourceId = source.id,
                        name = "T$season E$epNum · $title",
                        url = "$base$epId.$ext",
                        logo = series.logo,
                        group = series.group,
                        kind = MediaKind.EPISODE,
                        streamId = epId,
                        seriesId = series.seriesId,
                        seriesName = series.name,
                        season = season,
                        episode = epNum,
                        plot = info?.optString("plot").orEmpty(),
                        duration = info?.optString("duration").orEmpty(),
                        year = series.year
                    )
                )
            }
        }
        return out.sortedWith(compareBy({ it.season }, { it.episode }))
    }
}
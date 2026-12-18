package com.lumotv.iptv.data.xtream

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaylistSource
import org.json.JSONArray
import org.json.JSONObject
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
        while (s.endsWith("/")) s = s.dropLast(1)
        return s
    }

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
    ): List<Channel> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Channel>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val streamId = o.opt("stream_id")?.toString() ?: continue
            out.add(
                Channel(
                    id = "${source.id}:live:$streamId",
                    sourceId = source.id,
                    name = o.optString("name").ifBlank { "Canal $streamId" },
                    url = liveUrl(source.url, source.username, source.password, streamId, ext),
                    logo = o.optString("stream_icon"),
                    group = categories[o.optString("category_id")] ?: "Sin categoría",
                    tvgId = o.optString("epg_channel_id"),
                    kind = MediaKind.LIVE,
                    streamId = streamId
                )
            )
        }
        return out
    }

    fun parseVodStreams(json: String, source: PlaylistSource, categories: Map<String, String>): List<Channel> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Channel>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val streamId = o.opt("stream_id")?.toString() ?: continue
            val ext = o.optString("container_extension").ifBlank { "mp4" }
            out.add(
                Channel(
                    id = "${source.id}:movie:$streamId",
                    sourceId = source.id,
                    name = o.optString("name").ifBlank { "Película $streamId" },
                    url = movieUrl(source.url, source.username, source.password, streamId, ext),
                    logo = o.optString("stream_icon"),
                    group = categories[o.optString("category_id")] ?: "Sin categoría",
                    kind = MediaKind.MOVIE,
                    streamId = streamId,
                    rating = o.opt("rating")?.toString().orEmpty().takeIf { it != "null" }.orEmpty(),
                    plot = o.optString("plot"),
                    year = o.optString("year").ifBlank { o.optString("releaseDate").take(4) }
                )
            )
        }
        return out
    }

    fun parseSeries(json: String, source: PlaylistSource, categories: Map<String, String>): List<Channel> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Channel>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val seriesId = o.opt("series_id")?.toString() ?: continue
            val rating = listOf("rating", "rating_5based")
                .mapNotNull { k -> o.opt(k)?.toString()?.takeIf { it != "null" && it.isNotBlank() } }
                .firstOrNull()
                .orEmpty()
            out.add(
                Channel(
                    id = "${source.id}:series:$seriesId",
                    sourceId = source.id,
                    name = o.optString("name").ifBlank { "Serie $seriesId" },
                    url = "",
                    logo = o.optString("cover").ifBlank { o.optString("stream_icon") },
                    group = categories[o.optString("category_id")] ?: "Sin categoría",
                    kind = MediaKind.SERIES,
                    seriesId = seriesId,
                    rating = rating,
                    plot = o.optString("plot"),
                    year = o.optString("releaseDate").take(4)
                )
            )
        }
        return out
    }

    fun parseSeriesInfo(json: String, source: PlaylistSource, series: Channel): List<Channel> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val episodesObj = root.optJSONObject("episodes") ?: return emptyList()
        val out = ArrayList<Channel>()
        val keys = episodesObj.keys().asSequence().toList().sortedBy { it.toIntOrNull() ?: 0 }
        for (k in keys) {
            val arr = episodesObj.optJSONArray(k) ?: continue
            for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                val epId = e.opt("id")?.toString() ?: continue
                val ext = e.optString("container_extension").ifBlank { "mp4" }
                val info = e.optJSONObject("info")
                val season = e.optInt("season", k.toIntOrNull() ?: 0)
                val epNum = e.optInt("episode_num", 0)
                val title = e.optString("title").ifBlank { "Episodio $epNum" }
                out.add(
                    Channel(
                        id = "${source.id}:episode:$epId",
                        sourceId = source.id,
                        name = "T$season E$epNum · $title",
                        url = episodeUrl(source.url, source.username, source.password, epId, ext),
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
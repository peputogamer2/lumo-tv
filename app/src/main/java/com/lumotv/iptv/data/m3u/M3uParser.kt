package com.lumotv.iptv.data.m3u

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import java.io.BufferedReader
import java.io.Reader
import java.security.MessageDigest
import java.util.Locale

/**
 * Parser tolerante de listas M3U / M3U8 (IPTV): atributos con comillas dobles, simples o sin comillas,
 * #EXTGRP, #EXTVLCOPT (user-agent / referrer), #KODIPROP stream_headers y sufijo |User-Agent=...
 */
object M3uParser {

    private val ATTR = Regex("([\\w-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s,]+))")
    private val MOVIE_RE = Regex("\\b(pelicula|peliculas|película|películas|estrenos?|movies?|vod)\\b", RegexOption.IGNORE_CASE)
    private val SERIES_RE = Regex("\\b(series?|novelas?|temporadas?)\\b", RegexOption.IGNORE_CASE)

    fun parse(text: String, sourceId: String): List<Channel> = parse(text.reader(), sourceId)

    fun parse(reader: Reader, sourceId: String): List<Channel> {
        val out = ArrayList<Channel>(1024)
        val usedIds = HashMap<String, Int>()
        var name: String? = null
        var logo = ""
        var group = ""
        var tvgId = ""
        var kindHint = ""
        val headers = LinkedHashMap<String, String>()
        val br = if (reader is BufferedReader) reader else BufferedReader(reader, 1 shl 16)

        while (true) {
            val raw = br.readLine() ?: break
            val line = raw.replace("\uFEFF", "").trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXTINF", true) -> {
                    logo = ""; group = ""; tvgId = ""; kindHint = ""; headers.clear()
                    val comma = firstCommaOutsideQuotes(line)
                    val header = if (comma >= 0) line.substring(0, comma) else line
                    name = if (comma >= 0) line.substring(comma + 1).trim().ifBlank { null } else null
                    for (m in ATTR.findAll(header)) {
                        val key = m.groupValues[1].lowercase(Locale.ROOT)
                        val value = m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } }.trim()
                        when (key) {
                            "tvg-logo", "logo" -> logo = value
                            "group-title", "group" -> group = value
                            "tvg-id" -> tvgId = value
                            "tvg-name" -> if (name == null) name = value.ifBlank { null }
                            "user-agent" -> if (value.isNotEmpty()) headers["User-Agent"] = value
                            "referer", "http-referrer" -> if (value.isNotEmpty()) headers["Referer"] = value
                            "origin" -> if (value.isNotEmpty()) headers["Origin"] = value
                            "type", "kind" -> kindHint = value
                        }
                    }
                }
                line.startsWith("#EXTGRP:", true) -> group = line.substringAfter(':').trim()
                line.startsWith("#EXTVLCOPT:", true) -> {
                    val opt = line.substringAfter(':')
                    val k = opt.substringBefore('=', "").trim().lowercase(Locale.ROOT)
                    val v = opt.substringAfter('=', "").trim()
                    when (k) {
                        "http-user-agent" -> if (v.isNotEmpty()) headers["User-Agent"] = v
                        "http-referrer", "http-referer" -> if (v.isNotEmpty()) headers["Referer"] = v
                        "http-origin" -> if (v.isNotEmpty()) headers["Origin"] = v
                    }
                }
                line.startsWith("#KODIPROP:", true) -> {
                    val opt = line.substringAfter(':')
                    if (opt.substringBefore('=', "").trim().equals("inputstream.adaptive.stream_headers", true)) {
                        opt.substringAfter('=', "").split('&').forEach { pair ->
                            val k = pair.substringBefore('=', "").trim().lowercase(Locale.ROOT)
                            val v = pair.substringAfter('=', "").trim()
                            when (k) {
                                "user-agent" -> if (v.isNotEmpty()) headers["User-Agent"] = v
                                "referer" -> if (v.isNotEmpty()) headers["Referer"] = v
                                "origin" -> if (v.isNotEmpty()) headers["Origin"] = v
                            }
                        }
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    val pendingName = name
                    val split = splitUrlOptions(line)
                    val url = split.first
                    if (url.isNotBlank()) {
                        val merged = LinkedHashMap<String, String>()
                        merged.putAll(headers)
                        merged.putAll(split.second)
                        val displayName = (pendingName
                            ?: url.substringAfterLast('/').substringBefore('?').ifBlank { "Canal" }).trim()
                        val g = group.trim()
                        val baseId = stableId(sourceId, url, displayName)
                        val seen = (usedIds[baseId] ?: 0) + 1
                        usedIds[baseId] = seen
                        out.add(
                            Channel(
                                id = if (seen == 1) baseId else "$baseId-$seen",
                                sourceId = sourceId,
                                name = displayName,
                                url = url,
                                logo = logo,
                                group = g,
                                tvgId = tvgId,
                                kind = detectKind(url, g, kindHint),
                                headers = merged
                            )
                        )
                    }
                    name = null; logo = ""; group = ""; tvgId = ""; kindHint = ""; headers.clear()
                }
            }
        }
        return out
    }

    fun detectKind(url: String, group: String, hint: String = ""): MediaKind {
        val u = url.lowercase(Locale.ROOT)
        if (u.contains("/series/")) return MediaKind.SERIES
        if (u.contains("/movie/") || u.contains("/movies/")) return MediaKind.MOVIE
        if (u.contains("/live/")) return MediaKind.LIVE
        when (hint.lowercase(Locale.ROOT)) {
            "movie", "movies", "vod" -> return MediaKind.MOVIE
            "series" -> return MediaKind.SERIES
            "live" -> return MediaKind.LIVE
        }
        if (SERIES_RE.containsMatchIn(group)) return MediaKind.SERIES
        if (MOVIE_RE.containsMatchIn(group)) return MediaKind.MOVIE
        return MediaKind.LIVE
    }

    private fun splitUrlOptions(line: String): Pair<String, Map<String, String>> {
        val pipe = line.indexOf('|')
        if (pipe < 0) return line to emptyMap()
        val url = line.substring(0, pipe).trim()
        val opts = LinkedHashMap<String, String>()
        line.substring(pipe + 1).split('&').forEach { pair ->
            val k = pair.substringBefore('=', "").trim()
            val v = pair.substringAfter('=', "").trim()
            if (k.isNotEmpty() && v.isNotEmpty()) {
                val canonical = when (k.lowercase(Locale.ROOT)) {
                    "user-agent", "user_agent" -> "User-Agent"
                    "referer", "referrer", "http-referrer" -> "Referer"
                    "origin" -> "Origin"
                    else -> k
                }
                opts[canonical] = java.net.URLDecoder.decode(v, "UTF-8")
            }
        }
        return url to opts
    }

    private fun firstCommaOutsideQuotes(s: String): Int {
        var quote: Char? = null
        for (i in s.indices) {
            val c = s[i]
            if (quote != null) {
                if (c == quote) quote = null
            } else if (c == '"' || c == '\'') {
                quote = c
            } else if (c == ',') {
                return i
            }
        }
        return -1
    }

    private fun stableId(sourceId: String, url: String, name: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest("$sourceId|$url|$name".toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }.substring(0, 20)
        return "$sourceId:m:$hex"
    }
}
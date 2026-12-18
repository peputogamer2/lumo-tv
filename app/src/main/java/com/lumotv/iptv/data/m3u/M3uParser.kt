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

    private val MOVIE_RE = Regex("\\b(pelicula|peliculas|película|películas|estrenos?|movies?|vod)\\b", RegexOption.IGNORE_CASE)
    private val SERIES_RE = Regex("\\b(series?|novelas?|temporadas?)\\b", RegexOption.IGNORE_CASE)

    // MessageDigest no es thread-safe: uno por hilo evita getInstance("SHA-1") por cada canal.
    private val sha1 = object : ThreadLocal<MessageDigest>() {
        override fun initialValue(): MessageDigest = MessageDigest.getInstance("SHA-1")
    }

    fun parse(text: String, sourceId: String): List<Channel> = parse(text.reader(), sourceId)

    fun parse(reader: Reader, sourceId: String): List<Channel> {
        val out = ArrayList<Channel>(1024)
        val usedIds = HashMap<String, Int>(4096)
        var name: String? = null
        var logo = ""
        var group = ""
        var tvgId = ""
        var kindHint = ""
        val headers = LinkedHashMap<String, String>()
        val br = if (reader is BufferedReader) reader else BufferedReader(reader, 1 shl 16)
        val emptyHeaders: Map<String, String> = emptyMap()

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
                    forEachAttribute(header) { key, value ->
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
                        val extra = split.second
                        val merged: Map<String, String> = when {
                            headers.isEmpty() -> if (extra.isEmpty()) emptyHeaders else extra
                            extra.isEmpty() -> LinkedHashMap(headers)
                            else -> LinkedHashMap<String, String>(headers.size + extra.size).apply {
                                putAll(headers)
                                putAll(extra)
                            }
                        }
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

    /**
     * Recorre los atributos `clave=valor` de la cabecera #EXTINF con la misma semántica que
     * la expresión regular `([\\w-]+)\\s*=\\s*(?:"([^"]*)"|'([^']*)'|([^\\s,]+))`, pero sin
     * asignar MatchResult/groupValues por atributo (importante en listas de 128k canales).
     */
    private inline fun forEachAttribute(header: String, onAttr: (key: String, value: String) -> Unit) {
        val n = header.length
        var i = 0
        while (i < n) {
            if (!isKeyChar(header[i])) {
                i++
                continue
            }
            val keyStart = i
            i++
            while (i < n && isKeyChar(header[i])) i++
            val keyEnd = i
            var j = i
            while (j < n && isRegexSpace(header[j])) j++
            if (j >= n || header[j] != '=') continue
            j++
            while (j < n && isRegexSpace(header[j])) j++
            if (j >= n) {
                i = j
                continue
            }
            val quote = header[j]
            val value: String
            val next: Int
            if (quote == '"' || quote == '\'') {
                var close = j + 1
                while (close < n && header[close] != quote) close++
                if (close < n) {
                    value = header.substring(j + 1, close)
                    next = close + 1
                } else {
                    // Sin comilla de cierre: el regex cae a la alternativa sin comillas.
                    var end = j
                    while (end < n && !isRegexSpace(header[end]) && header[end] != ',') end++
                    value = header.substring(j, end)
                    next = end
                }
            } else if (quote == ',') {
                // La alternativa sin comillas exige al menos un carácter.
                i = j
                continue
            } else {
                var end = j
                while (end < n && !isRegexSpace(header[end]) && header[end] != ',') end++
                value = header.substring(j, end)
                next = end
            }
            val key = header.substring(keyStart, keyEnd).lowercase(Locale.ROOT)
            onAttr(key, value.trim())
            i = next
        }
    }

    private fun isKeyChar(c: Char): Boolean =
        c == '-' || c == '_' || (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9')

    private fun isRegexSpace(c: Char): Boolean =
        c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r'

    fun detectKind(url: String, group: String, hint: String = ""): MediaKind {
        if (containsIgnoreCase(url, "/series/")) return MediaKind.SERIES
        if (containsIgnoreCase(url, "/movie/") || containsIgnoreCase(url, "/movies/")) return MediaKind.MOVIE
        if (containsIgnoreCase(url, "/live/")) return MediaKind.LIVE
        if (hint.isNotEmpty()) {
            when {
                hint.equals("movie", true) || hint.equals("movies", true) || hint.equals("vod", true) -> return MediaKind.MOVIE
                hint.equals("series", true) -> return MediaKind.SERIES
                hint.equals("live", true) -> return MediaKind.LIVE
            }
        }
        if (SERIES_RE.containsMatchIn(group)) return MediaKind.SERIES
        if (MOVIE_RE.containsMatchIn(group)) return MediaKind.MOVIE
        return MediaKind.LIVE
    }

    private fun containsIgnoreCase(text: String, needle: String): Boolean {
        val max = text.length - needle.length
        if (max < 0) return false
        for (i in 0..max) {
            if (text.regionMatches(i, needle, 0, needle.length, ignoreCase = true)) return true
        }
        return false
    }

    private fun splitUrlOptions(line: String): Pair<String, Map<String, String>> {
        val pipe = line.indexOf('|')
        if (pipe < 0) return line to emptyMap()
        val url = line.substring(0, pipe).trim()
        val opts = LinkedHashMap<String, String>()
        val n = line.length
        var start = pipe + 1
        while (start < n) {
            var end = start
            while (end < n && line[end] != '&') end++
            var eq = start
            while (eq < end && line[eq] != '=') eq++
            val k = line.substring(start, eq).trim()
            val v = if (eq < end) line.substring(eq + 1, end).trim() else ""
            if (k.isNotEmpty() && v.isNotEmpty()) {
                val canonical = when (k.lowercase(Locale.ROOT)) {
                    "user-agent", "user_agent" -> "User-Agent"
                    "referer", "referrer", "http-referrer" -> "Referer"
                    "origin" -> "Origin"
                    else -> k
                }
                opts[canonical] = java.net.URLDecoder.decode(v, "UTF-8")
            }
            start = end + 1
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
        val md = sha1.get() ?: MessageDigest.getInstance("SHA-1").also { sha1.set(it) }
        md.reset()
        val digest = md.digest("$sourceId|$url|$name".toByteArray())
        return "$sourceId:m:${hex20(digest)}"
    }

    private const val HEX = "0123456789abcdef"
    private val hexChars = object : ThreadLocal<CharArray>() {
        override fun initialValue(): CharArray = CharArray(20)
    }

    /** Primeros 20 caracteres hex (en minúsculas) del digest SHA-1, sin String.format por byte. */
    private fun hex20(digest: ByteArray): String {
        val chars = hexChars.get() ?: CharArray(20).also { hexChars.set(it) }
        for (i in 0 until 10) {
            val b = digest[i].toInt() and 0xFF
            chars[i * 2] = HEX[b ushr 4]
            chars[i * 2 + 1] = HEX[b and 0x0F]
        }
        return String(chars)
    }
}

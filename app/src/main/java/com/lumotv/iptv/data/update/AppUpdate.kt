package com.lumotv.iptv.data.update

import org.json.JSONObject

/** Datos públicos de una release de GitHub lista para descargar e instalar. */
data class AppRelease(
    val versionName: String,
    val tagName: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val htmlUrl: String,
    val publishedAt: String
)

/**
 * Lógica pura (testeable en JVM) para consultar la última release de GitHub,
 * comparar versiones y elegir el APK adjunto.
 */
object AppUpdate {
    const val REPO = "peputogamer2/lumo-tv"
    const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"
    const val FALLBACK_APK_NAME = "chanta-iptv.apk"

    /** Convierte "v1.3.0", "1.3", "release-1.3.0" o "1.3.0-beta.1" en [1, 3, 0]. */
    fun parseVersion(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val noBuild = cleaned.substringBefore('+')
        if (noBuild.isEmpty() || noBuild.startsWith("-")) return emptyList()
        // Un componente negativo (p. ej. "1.-1.0") no es una versión válida.
        if (noBuild.contains(".-")) return emptyList()
        val beforeHyphen = noBuild.substringBefore('-')
        parseStrictVersion(beforeHyphen)?.let { return it }
        // Prefijo no numérico razonable ("release-1.3.0", "build.1.3.0"): extrae la primera versión con punto.
        if (beforeHyphen.all { it.isDigit() || it == '.' || it == ' ' } && beforeHyphen.isNotBlank()) {
            return emptyList()
        }
        val match = VERSION_IN_TEXT.find(noBuild) ?: return emptyList()
        return parseStrictVersion(match.groupValues[1]) ?: emptyList()
    }

    private val VERSION_IN_TEXT = Regex("(?<![0-9])([0-9]+(?:\\.[0-9]+)+)")

    private fun parseStrictVersion(candidate: String): List<Int>? {
        val text = candidate.trim()
        if (text.isEmpty()) return null
        val parts = text.split('.')
        val out = ArrayList<Int>(parts.size)
        for (p in parts) {
            val part = p.trim()
            if (part.isEmpty() || !part.all { it.isDigit() }) return null
            val n = part.toIntOrNull() ?: return null
            out.add(n)
        }
        return out
    }

    /** true si [latest] es más nueva que [current] comparando componente a componente. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parseVersion(latest)
        val b = parseVersion(current)
        if (a.isEmpty() || b.isEmpty()) return false
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Parsea la respuesta de `releases/latest`; devuelve null si no es una release válida. */
    fun parseRelease(json: String): AppRelease? {
        return runCatching {
            val o = JSONObject(json)
            if (o.optBoolean("draft", false) || o.optBoolean("prerelease", false)) return null
            val tag = o.optString("tag_name").trim()
            if (tag.isBlank()) return null
            val parsedVersion = parseVersion(tag)
            if (parsedVersion.isEmpty()) return null
            val version = parsedVersion.joinToString(".")

            var apkUrl = ""
            var apkName = ""
            var apkSize = 0L
            val assets = o.optJSONArray("assets")
            if (assets != null) {
                // Una sola pasada: prioridad chanta-iptv.apk > app-release.apk > cualquier *.apk.
                var bestPriority = Int.MAX_VALUE
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val url = asset.optString("browser_download_url").trim()
                    if (!url.startsWith("https://", ignoreCase = true)) continue
                    val name = asset.optString("name")
                    val priority = when {
                        name.equals(FALLBACK_APK_NAME, true) -> 0
                        name.equals("app-release.apk", true) -> 1
                        name.endsWith(".apk", true) -> 2
                        else -> continue
                    }
                    if (priority < bestPriority) {
                        bestPriority = priority
                        apkUrl = url
                        apkName = name.trim()
                        apkSize = asset.optLong("size")
                        if (priority == 0) break
                    }
                }
            }
            if (apkUrl.isBlank()) {
                apkName = FALLBACK_APK_NAME
                apkUrl = fallbackApkUrl(tag)
            }
            AppRelease(
                versionName = version,
                tagName = tag,
                title = o.optString("name").ifBlank { "Chanta IPTV $tag" },
                notes = o.optString("body"),
                apkUrl = apkUrl,
                apkName = apkName,
                apkSize = apkSize,
                htmlUrl = o.optString("html_url"),
                publishedAt = o.optString("published_at")
            )
        }.getOrNull()
    }

    /** URL de descarga del APK por convención cuando la release no trae asset; conserva "/" del tag. */
    fun fallbackApkUrl(tag: String): String {
        val safeTag = tag.split('/').joinToString("/") { segment ->
            java.net.URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
        return "https://github.com/$REPO/releases/download/$safeTag/$FALLBACK_APK_NAME"
    }

    /** Serializa una release ya detectada para no perder el aviso entre arranques. */
    fun encodePersisted(r: AppRelease): String = JSONObject().apply {
        put("versionName", r.versionName)
        put("tagName", r.tagName)
        put("title", r.title)
        put("notes", r.notes)
        put("apkUrl", r.apkUrl)
        put("apkName", r.apkName)
        put("apkSize", r.apkSize)
        put("htmlUrl", r.htmlUrl)
        put("publishedAt", r.publishedAt)
    }.toString()

    /** Reconstruye una release persistida; devuelve null si falta o está corrupta. */
    fun decodePersisted(raw: String?): AppRelease? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val version = o.optString("versionName").trim()
            val apkUrl = o.optString("apkUrl").trim()
            if (parseVersion(version).isEmpty() || apkUrl.isBlank()) return null
            AppRelease(
                versionName = version,
                tagName = o.optString("tagName"),
                title = o.optString("title"),
                notes = o.optString("notes"),
                apkUrl = apkUrl,
                apkName = o.optString("apkName"),
                apkSize = o.optLong("apkSize"),
                htmlUrl = o.optString("htmlUrl"),
                publishedAt = o.optString("publishedAt")
            )
        }.getOrNull()
    }
}

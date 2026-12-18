package com.lumotv.iptv.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

/** En org.json un valor JSON null se convierte en "null" con optString; aquí lo tratamos como vacío. */
private fun JSONObject.strOrEmpty(key: String): String =
    if (isNull(key)) "" else optString(key)

/**
 * Carpeta personal del usuario: agrupa canales, películas y series a su gusto para tenerlos
 * a mano cuando quiera. El usuario puede crear todas las carpetas que necesite; cada una
 * funciona como una sección propia (con favorito, búsqueda local y zapping acotado a ella).
 * [itemIds] guarda ids de [Channel] del catálogo activo, en el orden en que se agregaron.
 */
data class Folder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val itemIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    val count: Int get() = itemIds.size

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("createdAt", createdAt)
        put("itemIds", JSONArray().apply { itemIds.forEach { put(it) } })
    }

    companion object {
        const val MAX_NAME = 40
        const val MAX_ITEMS = 5000

        /** Reconstruye una carpeta desde JSON; devuelve null si faltan id o nombre. */
        fun fromJson(o: JSONObject): Folder? {
            val id = o.strOrEmpty("id").trim()
            val name = FolderRules.cleanName(o.strOrEmpty("name"))
            if (id.isEmpty() || name.isEmpty()) return null
            val ids = LinkedHashSet<String>()
            o.optJSONArray("itemIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    if (arr.isNull(i)) continue
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty() && ids.size < MAX_ITEMS) ids.add(value)
                }
            }
            return Folder(
                id = id,
                name = name,
                itemIds = ids.toList(),
                createdAt = o.optLong("createdAt").takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        }
    }
}

/**
 * Reglas puras de carpetas (sin Android/Compose): saneo de nombres, serialización JSON,
 * altas/bajas de contenido, resolución contra el catálogo y búsqueda por nombre.
 */
object FolderRules {
    private val SPACES = Regex("\\s+")
    private val MARKS = Regex("\\p{M}+")



    /** Colapsa espacios, recorta y limita el nombre a [Folder.MAX_NAME] code points sin partir emojis. */
    fun cleanName(raw: String): String {
        val collapsed = raw.replace(SPACES, " ").trim()
        if (collapsed.codePointCount(0, collapsed.length) <= Folder.MAX_NAME) return collapsed
        val end = collapsed.offsetByCodePoints(0, Folder.MAX_NAME)
        return collapsed.substring(0, end).trimEnd()
    }

    fun serialize(folders: List<Folder>): String =
        JSONArray().apply { folders.forEach { put(it.toJson()) } }.toString()

    /**
     * Lee la lista guardada; ignora entradas corruptas y duplicados de id conservando el orden.
     * Si la raíz está truncada (JSON inválido), intenta rescatar los objetos completos que sí llegaron.
     */
    fun parse(raw: String?): List<Folder> {
        if (raw.isNullOrBlank()) return emptyList()
        val objects: List<JSONObject> = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        }.getOrElse { salvageObjects(raw) }
        val out = ArrayList<Folder>(objects.size)
        val seen = HashSet<String>()
        for (o in objects) {
            val folder = Folder.fromJson(o) ?: continue
            if (seen.add(folder.id)) out.add(folder)
        }
        return out
    }

    /** Extrae objetos JSON completos de una raíz truncada, respetando cadenas y escapes. */
    private fun salvageObjects(raw: String): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        var depth = 0
        var start = -1
        var inString = false
        var escaped = false
        for (i in raw.indices) {
            val c = raw[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) start = i
                    depth++
                }
                '}' -> if (depth > 0) {
                    depth--
                    if (depth == 0 && start >= 0) {
                        runCatching { JSONObject(raw.substring(start, i + 1)) }.getOrNull()?.let { out.add(it) }
                        start = -1
                    }
                }
            }
        }
        return out
    }

    /** Devuelve la carpeta con [channelId] agregado, o null si ya estaba, está en blanco o está llena. */
    fun addItem(folder: Folder, channelId: String): Folder? {
        val id = channelId.trim()
        if (id.isEmpty() || id in folder.itemIds || folder.itemIds.size >= Folder.MAX_ITEMS) return null
        return folder.copy(itemIds = folder.itemIds + id)
    }

    /** Devuelve la carpeta con [channelId] quitado, o null si no estaba. */
    fun removeItem(folder: Folder, channelId: String): Folder? {
        val id = channelId.trim()
        if (id.isEmpty() || id !in folder.itemIds) return null
        return folder.copy(itemIds = folder.itemIds - id)
    }

    /** Resuelve el contenido existente de la carpeta en el catálogo, en el orden guardado. */
    fun resolve(folder: Folder, byId: Map<String, Channel>, kind: MediaKind? = null): List<Channel> {
        val out = ArrayList<Channel>(folder.itemIds.size)
        for (id in folder.itemIds) {
            val ch = byId[id] ?: continue
            if (ch.kind == MediaKind.EPISODE) continue
            if (kind != null && ch.kind != kind) continue
            out.add(ch)
        }
        return out
    }

    /** Contenido único de todas las carpetas resueltas contra el catálogo (para la búsqueda global). */
    fun channelsInFolders(folders: List<Folder>, byId: Map<String, Channel>): List<Channel> {
        val seen = HashSet<String>()
        val out = ArrayList<Channel>()
        for (folder in folders) {
            for (id in folder.itemIds) {
                if (!seen.add(id)) continue
                val ch = byId[id] ?: continue
                if (ch.kind == MediaKind.EPISODE) continue
                out.add(ch)
            }
        }
        return out
    }

    private fun isRegexSpace(c: Char): Boolean =
        c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r'

    /** Minúsculas sin tildes ni diacríticos (ñ → n) y espacios colapsados. */
    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val lower = text.trim().lowercase(Locale.ROOT)
        // Camino rápido ASCII: evita Normalizer y regex si ya está limpio.
        var ascii = true
        var clean = true
        var prevSpace = false
        for (c in lower) {
            if (c.code > 0x7F) {
                ascii = false
                break
            }
            if (isRegexSpace(c)) {
                if (c != ' ' || prevSpace) clean = false
                prevSpace = true
            } else {
                prevSpace = false
            }
        }
        if (ascii) {
            if (clean) return lower
            val sb = StringBuilder(lower.length)
            var pendingSpace = false
            for (c in lower) {
                if (isRegexSpace(c)) {
                    if (sb.isNotEmpty()) pendingSpace = true
                } else {
                    if (pendingSpace) {
                        sb.append(' ')
                        pendingSpace = false
                    }
                    sb.append(c)
                }
            }
            return sb.toString()
        }
        val plain = MARKS.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
        return plain.replace(SPACES, " ").trim()
    }

    private fun matchesTokens(normalized: String, q: String): Boolean {
        val n = q.length
        val m = normalized.length
        var i = 0
        while (i < n) {
            while (i < n && q[i] == ' ') i++
            if (i >= n) break
            val start = i
            while (i < n && q[i] != ' ') i++
            val len = i - start
            var found = false
            val last = m - len
            var j = 0
            while (j <= last) {
                var k = 0
                while (k < len && normalized[j + k] == q[start + k]) k++
                if (k == len) {
                    found = true
                    break
                }
                j++
            }
            if (!found) return false
        }
        return true
    }

    /** true si todos los términos de [query] aparecen en el nombre de la carpeta (sin tildes). */
    fun folderNameMatches(name: String, query: String): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        return matchesTokens(normalize(name), q)
    }

    /** Carpetas cuyo nombre coincide con [query] (búsqueda local de la sección Carpetas). */
    fun searchFolders(folders: List<Folder>, query: String, limit: Int = 24): List<Folder> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        val max = limit.coerceAtLeast(0)
        if (max == 0) return emptyList()
        val out = ArrayList<Folder>(minOf(max, folders.size))
        for (folder in folders) {
            if (matchesTokens(normalize(folder.name), q)) {
                out.add(folder)
                if (out.size >= max) break
            }
        }
        return out
    }
}

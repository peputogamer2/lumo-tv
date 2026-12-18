package com.lumotv.iptv.ui.screens

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import java.text.Normalizer
import java.util.Locale

/** Resultado de búsqueda para un tipo de contenido: items limitados + total real encontrado. */
data class SearchGroup(
    val kind: MediaKind,
    val items: List<Channel>,
    val total: Int
)

/**
 * Motor de búsqueda puro (sin Android/Compose) para catálogos grandes (50–128k entradas).
 * Se ejecuta en segundo plano desde la UI. Una sola pasada sobre el catálogo, sin listas
 * intermedias inmensas: solo se guardan hasta [search] limitPerKind por tipo.
 */
object SearchEngine {
    private val ORDER = listOf(MediaKind.LIVE, MediaKind.MOVIE, MediaKind.SERIES)
    private val MARKS = Regex("\\p{M}+")

    /**
     * Trim, minúsculas (Locale.ROOT), sin acentos ni diacríticos (ñ → n) y espacios colapsados.
     */
    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase(Locale.ROOT)
        val plain = if (isAscii(lower)) {
            lower
        } else {
            MARKS.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
        }
        return collapseSpaces(plain)
    }

    /**
     * Busca [query] en nombre y grupo de [channels] (todos los términos deben aparecer,
     * repartidos entre nombre y grupo). Si [kind] no es null, restringe a ese tipo.
     * Agrupa por LIVE, MOVIE, SERIES en ese orden; [SearchGroup.items] se corta a
     * [limitPerKind] pero [SearchGroup.total] es el conteo completo del grupo.
     */
    fun search(
        channels: List<Channel>,
        query: String,
        kind: MediaKind? = null,
        limitPerKind: Int = 120
    ): List<SearchGroup> {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isEmpty()) return emptyList()
        if (kind == MediaKind.EPISODE) return emptyList()
        val tokens = normalizedQuery.split(' ')
        if (tokens.isEmpty()) return emptyList()

        val limit = limitPerKind.coerceAtLeast(0)
        val initialCapacity = if (limit in 1..512) limit else 0
        val buckets = arrayOf(
            ArrayList<Channel>(initialCapacity),
            ArrayList<Channel>(initialCapacity),
            ArrayList<Channel>(initialCapacity)
        )
        val totals = IntArray(3)

        for (ch in channels) {
            val idx = when (ch.kind) {
                MediaKind.LIVE -> 0
                MediaKind.MOVIE -> 1
                MediaKind.SERIES -> 2
                MediaKind.EPISODE -> -1
            }
            if (idx < 0) continue
            if (kind != null && ch.kind != kind) continue
            if (!matches(ch, tokens)) continue
            totals[idx]++
            if (buckets[idx].size < limit) buckets[idx].add(ch)
        }

        val result = ArrayList<SearchGroup>(3)
        for (i in ORDER.indices) {
            if (totals[i] > 0) {
                result.add(SearchGroup(ORDER[i], buckets[i], totals[i]))
            }
        }
        return result
    }

    private fun matches(channel: Channel, tokens: List<String>): Boolean {
        val name = normalize(channel.name)
        if (tokens.size == 1) {
            val token = tokens[0]
            if (name.contains(token)) return true
            return normalize(channel.group).contains(token)
        }
        var missing: ArrayList<String>? = null
        for (token in tokens) {
            if (!name.contains(token)) {
                val list = missing
                if (list == null) {
                    val created = ArrayList<String>(tokens.size)
                    created.add(token)
                    missing = created
                } else {
                    list.add(token)
                }
            }
        }
        val missingTokens = missing ?: return true
        val group = normalize(channel.group)
        for (token in missingTokens) {
            if (!group.contains(token)) return false
        }
        return true
    }

    private fun isAscii(text: String): Boolean {
        for (i in text.indices) {
            if (text[i].code > 0x7F) return false
        }
        return true
    }

    private fun collapseSpaces(text: String): String {
        val sb = StringBuilder(text.length)
        var pendingSpace = false
        for (c in text) {
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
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
}

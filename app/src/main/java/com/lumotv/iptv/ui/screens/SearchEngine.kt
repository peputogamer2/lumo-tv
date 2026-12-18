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
     *
     * Optimizado para catálogos grandes: si el texto ya es ASCII limpio (sin espacios dobles ni
     * extremos) se devuelve la misma cadena en minúsculas sin construir StringBuilder ni regex.
     * Los acentos latinos más comunes se pliegan con una tabla directa, y solo los caracteres
     * exóticos caen al camino lento con Normalizer + regex (mismo resultado).
     */
    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val n = text.length
        var start = 0
        while (start < n && isSpace(text[start])) start++
        if (start >= n) return ""
        var end = n
        while (end > start && isSpace(text[end - 1])) end--
        val trimmed = if (start == 0 && end == n) text else text.substring(start, end)
        val lower = trimmed.lowercase(Locale.ROOT)

        // Camino rápido: ASCII, sin espacios dobles ni extremos -> ya está normalizado.
        var clean = true
        var prevSpace = false
        val len = lower.length
        var i = 0
        while (i < len) {
            val c = lower[i]
            if (isSpace(c)) {
                if (prevSpace || c != ' ' || i == 0 || i == len - 1) {
                    clean = false
                    break
                }
                prevSpace = true
            } else {
                if (c.code > 0x7F) {
                    clean = false
                    break
                }
                prevSpace = false
            }
            i++
        }
        if (clean) return lower

        // Pliega acentos latinos comunes sin Normalizer; si hay algo exótico, camino lento.
        val sb = StringBuilder(len)
        var pendingSpace = false
        var emitted = false
        i = 0
        while (i < len) {
            val c = lower[i]
            if (isSpace(c)) {
                if (emitted) pendingSpace = true
            } else {
                val mapped = if (c.code < 0x80) c else foldLatin(c)
                if (mapped == null) return slowNormalize(lower)
                if (pendingSpace) {
                    sb.append(' ')
                    pendingSpace = false
                }
                sb.append(mapped)
                emitted = true
            }
            i++
        }
        return sb.toString()
    }

    /** Mismo resultado que Normalizer NFD + quitar marcas + colapsar espacios. */
    private fun slowNormalize(lower: String): String {
        val plain = MARKS.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
        val sb = StringBuilder(plain.length)
        var pendingSpace = false
        for (c in plain) {
            if (isSpace(c)) {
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
        // Los grupos se repiten mucho entre canales: normalizar cada grupo una sola vez por búsqueda.
        val groupCache = HashMap<String, String>()

        for (ch in channels) {
            val idx = when (ch.kind) {
                MediaKind.LIVE -> 0
                MediaKind.MOVIE -> 1
                MediaKind.SERIES -> 2
                MediaKind.EPISODE -> -1
            }
            if (idx < 0) continue
            if (kind != null && ch.kind != kind) continue
            if (!matches(ch, tokens, groupCache)) continue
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

    private fun matches(channel: Channel, tokens: List<String>, groupCache: HashMap<String, String>): Boolean {
        val name = normalize(channel.name)
        if (tokens.size == 1) {
            val token = tokens[0]
            if (name.contains(token)) return true
            return cachedGroup(channel.group, groupCache).contains(token)
        }
        var allInName = true
        for (i in tokens.indices) {
            if (!name.contains(tokens[i])) {
                allInName = false
                break
            }
        }
        if (allInName) return true
        val group = cachedGroup(channel.group, groupCache)
        for (i in tokens.indices) {
            val token = tokens[i]
            if (!name.contains(token) && !group.contains(token)) return false
        }
        return true
    }

    private fun cachedGroup(group: String, cache: HashMap<String, String>): String {
        cache[group]?.let { return it }
        val normalized = normalize(group)
        cache[group] = normalized
        return normalized
    }

    private fun isSpace(c: Char): Boolean = Character.isWhitespace(c) || Character.isSpaceChar(c)

    /** Pliega letras latinas con descomposición canónica a su letra base ASCII (sin marcas). */
    private fun foldLatin(c: Char): Char? = when (c) {
        'á', 'à', 'â', 'ã', 'ä', 'å' -> 'a'
        'ç' -> 'c'
        'é', 'è', 'ê', 'ë' -> 'e'
        'í', 'ì', 'î', 'ï' -> 'i'
        'ñ' -> 'n'
        'ó', 'ò', 'ô', 'õ', 'ö' -> 'o'
        'ú', 'ù', 'û', 'ü' -> 'u'
        'ý', 'ÿ' -> 'y'
        // Latin Extended-A con descomposición canónica (base + marca combinante).
        'ā', 'ă', 'ą' -> 'a'
        'ć', 'ĉ', 'ċ', 'č' -> 'c'
        'ď' -> 'd'
        'ē', 'ĕ', 'ė', 'ę', 'ě' -> 'e'
        'ĝ', 'ğ', 'ġ', 'ģ' -> 'g'
        'ĥ' -> 'h'
        'ĩ', 'ī', 'ĭ', 'į' -> 'i'
        'ĵ' -> 'j'
        'ķ' -> 'k'
        'ĺ', 'ļ', 'ľ' -> 'l'
        'ń', 'ň', 'ņ' -> 'n'
        'ō', 'ŏ', 'ő' -> 'o'
        'ŕ', 'ŗ', 'ř' -> 'r'
        'ś', 'ŝ', 'ş', 'š' -> 's'
        'ţ', 'ť' -> 't'
        'ũ', 'ū', 'ŭ', 'ů', 'ű', 'ų' -> 'u'
        'ŵ' -> 'w'
        'ŷ' -> 'y'
        'ź', 'ż', 'ž' -> 'z'
        else -> null
    }
}

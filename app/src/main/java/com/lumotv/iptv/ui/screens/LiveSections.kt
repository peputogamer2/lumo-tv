package com.lumotv.iptv.ui.screens

import com.lumotv.iptv.data.model.Channel
import java.text.Normalizer
import java.util.Locale

/**
 * Sección virtual de TV en vivo: agrupa por tema varias categorías reales
 * (que en listas Xtream suelen venir con nombres sucios y duplicados).
 */
data class LiveSection(val id: String, val label: String)

/**
 * Lógica pura (sin Android/Compose) para agrupar categorías en secciones virtuales.
 *
 * Las listas de keywords ya están normalizadas (minúsculas y sin acentos) para
 * comparar contra [normalize] sin trabajo extra. El matching es:
 *  - keyword con espacio -> frase dentro del texto normalizado.
 *  - keyword terminada en ':' -> prefijo del grupo (inicio o tras separador), p. ej. "LA:", "LAT:".
 *  - keyword de 1-2 caracteres -> token exacto (evita falsos positivos como "cl" en "club").
 *  - keyword de 3 caracteres -> token exacto o prefijo de token ("chl", "arg", "gol", "usa").
 *  - keyword de 4+ caracteres -> substring del texto normalizado ("deport", "noticia", "kids").
 */
object LiveSections {

    val sections: List<LiveSection> = listOf(
        LiveSection("chile", "Chile"),
        LiveSection("deportes", "Deportes"),
        LiveSection("latinoamerica", "Latinoamérica"),
        LiveSection("infantil", "Infantil"),
        LiveSection("noticias", "Noticias"),
        LiveSection("entretenimiento", "Entretenimiento"),
        LiveSection("internacional", "Internacional")
    )

    private val keywords: Map<String, List<String>> = mapOf(
        "chile" to listOf(
            "chile", "chl", "cl", "cl:", "chv", "tvn", "mega", "canal 13", "13c", "13i",
            "t13", "chilevision", "cdf", "nacional", "tv chile", "cnn chile", "24 horas",
            "cdo", "la red", "telecanal", "ucv", "stgo", "santiago", "valparaiso"
        ),
        "deportes" to listOf(
            "deport", "sport", "espn", "fox sport", "tnt sport", "tnt premium",
            "directv sport", "dsport", "tyc", "gol", "futbol", "liga", "liga 1 max",
            "champions", "libertadores", "conmebol", "sudamericana", "copa",
            "premier", "laliga", "la liga", "bundesliga", "serie a", "mls",
            "nba", "mlb", "nfl", "nhl", "ufc", "box", "tenis", "tennis",
            "motogp", "formula", "f1", "dazn", "win sport", "caze", "combate",
            "ppv", "evento", "movistar deportes", "wwe", "golf", "ciclismo",
            "basquet", "voley", "beisbol", "rugby", "atletismo", "motor", "surf"
        ),
        "latinoamerica" to listOf(
            "latam", "latino", "latina", "lat", "lat:", "la:",
            "arg", "argentina", "colombia", "peru", "mexico", "ecuador", "uruguay",
            "paraguay", "bolivia", "venezuela", "centroamerica", "caribe", "caribbean",
            "dominicana", "costa rica", "panama", "guatemala", "honduras",
            "el salvador", "nicaragua", "cuba", "puerto rico"
        ),
        "infantil" to listOf(
            "infantil", "kids", "kid", "nino", "nina", "ninos", "ninas", "cartoon",
            "dibujo", "animacion", "animado", "disney", "nick", "baby", "peque",
            "peques", "junior", "toon", "infancia", "preescolar"
        ),
        "noticias" to listOf(
            "noticia", "noticiero", "news", "cnn", "24 horas", "24h", "dw",
            "euronews", "bloomberg", "france 24", "europa press", "infobae",
            "tn", "bbc", "cnbc", "rt", "jazeera", "reuters", "afp"
        ),
        "entretenimiento" to listOf(
            "entretenimiento", "general", "series", "serie", "cine", "movie",
            "pelicula", "musica", "music", "cultura", "lifestyle", "hogar",
            "novela", "variedad", "espectaculo", "comedia", "documental", "docu",
            "teatro", "moda", "viajes", "cocina"
        ),
        "internacional" to listOf(
            "usa", "eeuu", "uk", "inglaterra", "europe", "europa", "france",
            "francia", "italia", "alemania", "portugal", "brasil", "brazil", "br",
            "india", "asia", "arabia", "arabe", "china", "japon", "japan",
            "corea", "korea", "turquia", "turkey", "rusia", "russia", "espana",
            "spain", "canada", "australia", "africa", "internacional",
            "international", "world", "global"
        )
    )

    /** Minúsculas (Locale.ROOT) y sin acentos/marcas diacríticas. */
    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val lower = text.lowercase(Locale.ROOT)
        val nfd = Normalizer.normalize(lower, Normalizer.Form.NFD)
        val out = StringBuilder(nfd.length)
        for (c in nfd) {
            if (!isMark(c)) out.append(c)
        }
        return out.toString()
    }

    fun matches(section: LiveSection, group: String): Boolean {
        val norm = normalize(group)
        if (norm.isBlank()) return false
        return matchesNormalized(section, norm, tokenize(norm))
    }

    /** Solo las secciones que tienen al menos una categoría que matchea. */
    fun sectionsFor(groups: Collection<String>): List<LiveSection> {
        if (groups.isEmpty()) return emptyList()
        val present = HashSet<String>()
        for (group in groups) {
            val norm = normalize(group)
            if (norm.isBlank()) continue
            val tokens = tokenize(norm)
            for (section in sections) {
                if (section.id !in present && matchesNormalized(section, norm, tokens)) {
                    present.add(section.id)
                }
            }
            if (present.size == sections.size) break
        }
        return sections.filter { it.id in present }
    }

    /** Categorías (en el orden recibido) que pertenecen a la sección. */
    fun groupsInSection(section: LiveSection, groups: Collection<String>): List<String> {
        if (groups.isEmpty()) return emptyList()
        val rules = keywords[section.id] ?: return emptyList()
        val result = ArrayList<String>()
        for (group in groups) {
            val norm = normalize(group)
            if (norm.isBlank()) continue
            if (matchesNormalized(rules, norm, tokenize(norm))) result.add(group)
        }
        return result
    }

    /**
     * Conteo de canales de una sección. Para pantallas con miles de canales conviene
     * sumar los counts por grupo ya agrupados (ver LiveScreen) en vez de recorrer canales.
     */
    fun channelsInSectionCount(section: LiveSection, channels: List<Channel>): Int {
        if (channels.isEmpty()) return 0
        val cache = HashMap<String, Boolean>()
        var count = 0
        for (channel in channels) {
            val group = channel.displayGroup
            val hit = cache.getOrPut(group) { matches(section, group) }
            if (hit) count++
        }
        return count
    }

    private fun matchesNormalized(section: LiveSection, norm: String, tokens: List<String>): Boolean {
        val rules = keywords[section.id] ?: return false
        return matchesNormalized(rules, norm, tokens)
    }

    private fun matchesNormalized(rules: List<String>, norm: String, tokens: List<String>): Boolean {
        for (keyword in rules) {
            if (hasKeyword(norm, tokens, keyword)) return true
        }
        return false
    }

    private fun hasKeyword(norm: String, tokens: List<String>, keyword: String): Boolean {
        if (keyword.isEmpty()) return false
        if (keyword.endsWith(":")) {
            // Prefijo tipo "LA:", "LAT:", "CL:" (inicio del grupo o después de un separador).
            return norm.startsWith(keyword) || norm.contains(" $keyword")
        }
        if (keyword.contains(' ')) {
            return norm.contains(keyword)
        }
        if (keyword.length <= 2) {
            return tokens.any { it == keyword }
        }
        if (keyword.length == 3) {
            return tokens.any { it.startsWith(keyword) }
        }
        return norm.contains(keyword)
    }

    private fun tokenize(norm: String): List<String> {
        val out = ArrayList<String>()
        var start = -1
        for (i in norm.indices) {
            val c = norm[i]
            if (c.isLetterOrDigit()) {
                if (start < 0) start = i
            } else if (start >= 0) {
                out.add(norm.substring(start, i))
                start = -1
            }
        }
        if (start >= 0) out.add(norm.substring(start))
        return out
    }

    private fun isMark(c: Char): Boolean {
        val type = Character.getType(c)
        return type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
    }
}

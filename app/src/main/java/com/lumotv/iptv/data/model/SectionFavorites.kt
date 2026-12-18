package com.lumotv.iptv.data.model

/** Tipo de sección o categoría que el usuario puede fijar en favoritos. */
enum class SectionType { LIVE_SECTION, LIVE_CATEGORY, MOVIE_CATEGORY, SERIES_CATEGORY }

/** Referencia reconstruida desde una clave de sección favorita. */
data class SectionRef(val sourceId: String, val type: SectionType, val value: String)

/**
 * Claves estables para guardar secciones/categorías favoritas en las preferencias.
 * Formato: `sourceId|tipo|valor`. El valor puede contener `|` (se conserva con limit = 3);
 * el `sourceId` se escapa (`%` → `%25`, `|` → `%7C`) para admitir ids arbitrarios sin romper
 * las claves existentes (los UUID actuales no contienen ninguno de esos caracteres).
 */
object FavoriteKeys {
    private const val LIVE_SECTION = "lsec"
    private const val LIVE_CATEGORY = "lcat"
    private const val MOVIE_CATEGORY = "mcat"
    private const val SERIES_CATEGORY = "scat"

    fun liveSection(sourceId: String, sectionId: String): String = key(sourceId, LIVE_SECTION, sectionId)
    fun liveCategory(sourceId: String, group: String): String = key(sourceId, LIVE_CATEGORY, group)
    fun movieCategory(sourceId: String, group: String): String = key(sourceId, MOVIE_CATEGORY, group)
    fun seriesCategory(sourceId: String, group: String): String = key(sourceId, SERIES_CATEGORY, group)

    private fun key(sourceId: String, type: String, value: String): String =
        "${encodeSource(sourceId)}|$type|$value"

    private fun encodeSource(sourceId: String): String =
        sourceId.replace("%", "%25").replace("|", "%7C")

    private fun decodeSource(encoded: String): String =
        encoded.replace("%7C", "|").replace("%25", "%")

    fun parse(key: String): SectionRef? {
        val parts = key.split("|", limit = 3)
        if (parts.size < 3 || parts[0].isBlank() || parts[2].isBlank()) return null
        val type = when (parts[1]) {
            LIVE_SECTION -> SectionType.LIVE_SECTION
            LIVE_CATEGORY -> SectionType.LIVE_CATEGORY
            MOVIE_CATEGORY -> SectionType.MOVIE_CATEGORY
            SERIES_CATEGORY -> SectionType.SERIES_CATEGORY
            else -> return null
        }
        return SectionRef(decodeSource(parts[0]), type, parts[2])
    }
}

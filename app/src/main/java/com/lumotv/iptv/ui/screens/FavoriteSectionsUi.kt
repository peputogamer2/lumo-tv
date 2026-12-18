package com.lumotv.iptv.ui.screens

import com.lumotv.iptv.data.model.FavoriteKeys
import com.lumotv.iptv.data.model.SectionRef
import com.lumotv.iptv.data.model.SectionType

/** Sección o categoría favorita ya resuelta para mostrar en Inicio/Favoritos. */
data class FavoriteSectionEntry(
    val key: String,
    val ref: SectionRef,
    val title: String,
    val typeLabel: String
)

/**
 * Convierte las claves guardadas (`FavoriteKeys`) en entradas legibles de la cuenta actual.
 * Las claves de otras cuentas se ignoran para no mezclar favoritos al cambiar de cuenta.
 */
fun favoriteSectionEntries(keys: Set<String>, sourceId: String?): List<FavoriteSectionEntry> {
    if (sourceId.isNullOrBlank()) return emptyList()
    return keys.mapNotNull { key ->
        val ref = FavoriteKeys.parse(key) ?: return@mapNotNull null
        if (ref.sourceId != sourceId) return@mapNotNull null
        val title = when (ref.type) {
            SectionType.LIVE_SECTION -> LiveSections.sections.firstOrNull { it.id == ref.value }?.label ?: ref.value
            else -> ref.value
        }
        val typeLabel = when (ref.type) {
            SectionType.LIVE_SECTION -> "TV en vivo · sección"
            SectionType.LIVE_CATEGORY -> "TV en vivo · categoría"
            SectionType.MOVIE_CATEGORY -> "Películas · categoría"
            SectionType.SERIES_CATEGORY -> "Series · categoría"
        }
        FavoriteSectionEntry(key, ref, title, typeLabel)
    }.sortedWith(compareBy<FavoriteSectionEntry> { typeOrder(it.ref.type) }.thenBy { it.title.lowercase() })
}

private fun typeOrder(type: SectionType): Int = when (type) {
    SectionType.LIVE_SECTION -> 0
    SectionType.LIVE_CATEGORY -> 1
    SectionType.MOVIE_CATEGORY -> 2
    SectionType.SERIES_CATEGORY -> 3
}

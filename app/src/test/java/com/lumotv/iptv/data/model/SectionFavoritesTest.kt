package com.lumotv.iptv.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SectionFavoritesTest {
    @Test
    fun clavesSeReconstruyenSinPerderElValor() {
        val src = "fuente-123"
        val cases = listOf(
            FavoriteKeys.liveSection(src, "deportes") to SectionRef(src, SectionType.LIVE_SECTION, "deportes"),
            FavoriteKeys.liveCategory(src, "→ FUTBÓL CHILE ←") to SectionRef(src, SectionType.LIVE_CATEGORY, "→ FUTBÓL CHILE ←"),
            FavoriteKeys.movieCategory(src, "Cine | Chileno") to SectionRef(src, SectionType.MOVIE_CATEGORY, "Cine | Chileno"),
            FavoriteKeys.seriesCategory(src, "Series Chilenas") to SectionRef(src, SectionType.SERIES_CATEGORY, "Series Chilenas")
        )
        cases.forEach { (key, expected) -> assertEquals(expected, FavoriteKeys.parse(key)) }
    }

    @Test
    fun clavesInvalidasDevuelvenNull() {
        assertNull(FavoriteKeys.parse(""))
        assertNull(FavoriteKeys.parse("solo-dos|partes"))
        assertNull(FavoriteKeys.parse("src|desconocido|valor"))
        assertNull(FavoriteKeys.parse("src|lsec|"))
        assertNull(FavoriteKeys.parse("|lsec|valor"))
    }

    @Test
    fun sourceIdConBarrasOPorcentajeSeEscapaSinRomperClavesExistentes() {
        val src = "src|con|barras%7C"
        val key = FavoriteKeys.movieCategory(src, "Cine | Chileno")
        assertEquals(SectionRef(src, SectionType.MOVIE_CATEGORY, "Cine | Chileno"), FavoriteKeys.parse(key))
        // Clave existente (sourceId UUID) se sigue leyendo igual.
        assertEquals(
            SectionRef("uuid-123", SectionType.LIVE_CATEGORY, "Deportes"),
            FavoriteKeys.parse("uuid-123|lcat|Deportes")
        )
        assertEquals(
            SectionRef("uuid-123", SectionType.MOVIE_CATEGORY, "Cine | Chileno"),
            FavoriteKeys.parse("uuid-123|mcat|Cine | Chileno")
        )
    }

    @Test
    fun tiposDeSeccionSonDistintosEntreSi() {
        val src = "s"
        val keys = setOf(
            FavoriteKeys.liveSection(src, "chile"),
            FavoriteKeys.liveCategory(src, "chile"),
            FavoriteKeys.movieCategory(src, "chile"),
            FavoriteKeys.seriesCategory(src, "chile")
        )
        assertEquals(4, keys.size)
    }
}

package com.lumotv.iptv.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests JVM puros de [Catalog]: filtros por tipo/grupo y reutilizacion de slices al actualizar EPG.
 */
class CatalogTest {

    private val liveNews = Channel(id = "l1", sourceId = "s1", name = "Noticias 24", url = "http://example/l1", kind = MediaKind.LIVE, group = "Noticias")
    private val liveSports = Channel(id = "l2", sourceId = "s1", name = "Deportes TV", url = "http://example/l2", kind = MediaKind.LIVE, group = "Deportes")
    private val liveNews2 = Channel(id = "l3", sourceId = "s1", name = "Noticias Local", url = "http://example/l3", kind = MediaKind.LIVE, group = "Noticias")
    private val movieAction = Channel(id = "m1", sourceId = "s1", name = "Accion", url = "http://example/m1", kind = MediaKind.MOVIE, group = "Accion")
    private val seriesDrama = Channel(id = "s1", sourceId = "s1", name = "Drama", url = "http://example/s1", kind = MediaKind.SERIES, group = "Drama")

    private val channels = listOf(liveNews, liveSports, liveNews2, movieAction, seriesDrama)
    private val catalog = Catalog("s1", channels)

    @Test
    fun slicesFilterByKind() {
        assertEquals(listOf(liveNews, liveSports, liveNews2), catalog.live)
        assertEquals(listOf(movieAction), catalog.movies)
        assertEquals(listOf(seriesDrama), catalog.series)
        assertEquals(channels.associateBy { it.id }, catalog.byId)
        assertEquals("s1", catalog.sourceId)
        assertEquals(channels, catalog.channels)
    }

    @Test
    fun ofKindReturnsMatchingSlice() {
        assertSame(catalog.live, catalog.ofKind(MediaKind.LIVE))
        assertSame(catalog.movies, catalog.ofKind(MediaKind.MOVIE))
        assertSame(catalog.series, catalog.ofKind(MediaKind.SERIES))
        assertTrue(catalog.ofKind(MediaKind.EPISODE).isEmpty())
    }

    @Test
    fun groupsAreDistinctDisplayGroups() {
        assertEquals(listOf("Noticias", "Deportes"), catalog.groups(MediaKind.LIVE))
        assertEquals(listOf("Accion"), catalog.groups(MediaKind.MOVIE))
        assertEquals(listOf("Drama"), catalog.groups(MediaKind.SERIES))
    }

    @Test
    fun groupsOfEmptyCategoryAreEmpty() {
        val empty = Catalog("s1", emptyList())
        assertTrue(empty.groups(MediaKind.LIVE).isEmpty())
        assertTrue(empty.groups(MediaKind.EPISODE).isEmpty())
    }

    @Test
    fun ofFiltersByGroupOrReturnsWholeSlice() {
        assertSame(catalog.live, catalog.of(MediaKind.LIVE, null))
        assertEquals(listOf(liveNews, liveNews2), catalog.of(MediaKind.LIVE, "Noticias"))
        assertEquals(listOf(liveSports), catalog.of(MediaKind.LIVE, "Deportes"))
        assertTrue(catalog.of(MediaKind.LIVE, "Inexistente").isEmpty())
        assertEquals(listOf(movieAction), catalog.of(MediaKind.MOVIE, "Accion"))
        assertEquals(listOf(seriesDrama), catalog.of(MediaKind.SERIES, "Drama"))
    }

    @Test
    fun withEpgSharesLazySlicesAndKeepsOriginalEpg() {
        val epg = mapOf("x" to EpgNowNext())
        val withEpg = catalog.withEpg(epg)

        assertEquals("s1", withEpg.sourceId)
        assertSame(catalog.channels, withEpg.channels)
        assertSame(epg, withEpg.epg)
        assertTrue(catalog.epg.isEmpty())
        assertFalse(withEpg.epg.isEmpty())

        assertSame(catalog.live, withEpg.live)
        assertSame(catalog.movies, withEpg.movies)
        assertSame(catalog.series, withEpg.series)
        assertSame(catalog.byId, withEpg.byId)
        assertSame(withEpg.live, withEpg.ofKind(MediaKind.LIVE))
    }
}

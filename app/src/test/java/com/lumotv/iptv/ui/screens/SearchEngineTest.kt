package com.lumotv.iptv.ui.screens

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests JVM puros de [SearchEngine]: normalizacion, agrupacion por tipo y limites.
 */
class SearchEngineTest {

    private var nextId = 0

    private fun channel(
        name: String,
        group: String = "",
        kind: MediaKind = MediaKind.LIVE
    ): Channel {
        val id = "ch-${nextId++}"
        return Channel(
            id = id,
            sourceId = "src-test",
            name = name,
            url = "http://example.test/$id",
            group = group,
            kind = kind
        )
    }

    // --- normalize ---

    @Test
    fun normalizeLowercasesStripsAccentsAndCollapsesSpaces() {
        assertEquals("canal uno", SearchEngine.normalize("Canal UNO"))
        assertEquals("nandu aeiou", SearchEngine.normalize("Ñandú ÁÉÍÓÚ"))
        assertEquals("pelicula nona", SearchEngine.normalize("  PELÍCULA \u00A0  ÑOÑA  "))
        assertEquals("accion", SearchEngine.normalize("Acción"))
        assertEquals("canal 5 hd", SearchEngine.normalize("Canal\t\n5   HD"))
        assertEquals("", SearchEngine.normalize(""))
        assertEquals("", SearchEngine.normalize("   \t\n\u00A0  "))
    }

    // --- search ---

    @Test
    fun searchReturnsEmptyForBlankQueryOrEmptyCatalog() {
        val list = listOf(
            channel("Canal Uno", "Deportes", MediaKind.LIVE),
            channel("Película Dos", "Cine", MediaKind.MOVIE)
        )
        assertTrue(SearchEngine.search(list, "").isEmpty())
        assertTrue(SearchEngine.search(list, "   \t\n\u00A0 ").isEmpty())
        assertTrue(SearchEngine.search(emptyList<Channel>(), "canal").isEmpty())
    }

    @Test
    fun searchGroupsByKindInFixedOrderAndIgnoresEpisodes() {
        val series = channel("Noticias rojas", "Suspenso", MediaKind.SERIES)
        val episode = channel("Noticias episodio", "Drama", MediaKind.EPISODE)
        val movie = channel("Noticias de ayer", "Drama", MediaKind.MOVIE)
        val live = channel("Noticias 24", "Actualidad", MediaKind.LIVE)
        val other = channel("Deportes en vivo", "Deportes", MediaKind.LIVE)

        val result = SearchEngine.search(listOf(series, episode, movie, live, other), "noticias")

        assertEquals(listOf(MediaKind.LIVE, MediaKind.MOVIE, MediaKind.SERIES), result.map { it.kind })
        assertEquals(3, result.size)
        assertEquals(listOf(live.id), result[0].items.map { it.id })
        assertEquals(listOf(movie.id), result[1].items.map { it.id })
        assertEquals(listOf(series.id), result[2].items.map { it.id })
        assertTrue(result.all { it.total == 1 })
    }

    @Test
    fun searchMatchesByNameOrGroup() {
        val byName = channel("Canal Uno", "General", MediaKind.LIVE)
        val byGroup = channel("Estadio", "Deportes", MediaKind.LIVE)
        val movieByGroup = channel("Matrix", "Acción", MediaKind.MOVIE)
        val all = listOf(byName, byGroup, movieByGroup)

        val nameRes = SearchEngine.search(all, "canal")
        assertEquals(1, nameRes.size)
        assertEquals(MediaKind.LIVE, nameRes[0].kind)
        assertEquals(listOf(byName.id), nameRes[0].items.map { it.id })
        assertEquals(1, nameRes[0].total)

        val groupRes = SearchEngine.search(all, "deportes")
        assertEquals(1, groupRes.size)
        assertEquals(MediaKind.LIVE, groupRes[0].kind)
        assertEquals(listOf(byGroup.id), groupRes[0].items.map { it.id })
        assertEquals(1, groupRes[0].total)

        val movieRes = SearchEngine.search(all, "accion")
        assertEquals(1, movieRes.size)
        assertEquals(MediaKind.MOVIE, movieRes[0].kind)
        assertEquals(listOf(movieByGroup.id), movieRes[0].items.map { it.id })
        assertEquals(1, movieRes[0].total)
    }

    @Test
    fun searchRequiresAllTokensAcrossNameAndGroup() {
        val both = channel("Canal Nacional", "Deportes", MediaKind.LIVE)
        val onlyName = channel("Canal Cultural", "Educativo", MediaKind.LIVE)
        val onlyGroup = channel("Estadio", "Deportes", MediaKind.LIVE)
        val reversed = channel("Deportes en vivo", "Canal 5", MediaKind.LIVE)
        val all = listOf(both, onlyName, onlyGroup, reversed)

        val result = SearchEngine.search(all, "canal deportes")
        assertEquals(1, result.size)
        assertEquals(listOf(both.id, reversed.id), result[0].items.map { it.id })
        assertEquals(2, result[0].total)

        assertTrue(SearchEngine.search(all, "canal deportes educativo").isEmpty())

        val three = SearchEngine.search(all, "deportes canal 5")
        assertEquals(1, three.size)
        assertEquals(listOf(reversed.id), three[0].items.map { it.id })
    }

    @Test
    fun searchIsCaseAndAccentInsensitive() {
        val movie = channel("Película Ñoña", "Acción", MediaKind.MOVIE)
        val live = channel("Televisión Nacional", "Noticias", MediaKind.LIVE)
        val all = listOf(movie, live)

        val res = SearchEngine.search(all, "  PELICULA   NONA  ")
        assertEquals(1, res.size)
        assertEquals(MediaKind.MOVIE, res[0].kind)
        assertEquals(listOf(movie.id), res[0].items.map { it.id })

        val accented = SearchEngine.search(all, "ACCIÓN")
        assertEquals(1, accented.size)
        assertEquals(MediaKind.MOVIE, accented[0].kind)
        assertEquals(listOf(movie.id), accented[0].items.map { it.id })

        val noAccent = SearchEngine.search(all, "television noticias")
        assertEquals(1, noAccent.size)
        assertEquals(MediaKind.LIVE, noAccent[0].kind)
        assertEquals(listOf(live.id), noAccent[0].items.map { it.id })
    }

    @Test
    fun searchLimitsItemsPerKindButKeepsTotal() {
        val lives = (1..5).map { channel("Canal $it", "General", MediaKind.LIVE) }
        val movies = (1..3).map { channel("Canal Película $it", "Cine", MediaKind.MOVIE) }
        val series = (1..2).map { channel("Canal Serie $it", "Series", MediaKind.SERIES) }
        val episode = channel("Canal Episodio", "General", MediaKind.EPISODE)
        val all = lives + movies + series + episode

        val limited = SearchEngine.search(all, "canal", limitPerKind = 2)
        assertEquals(listOf(MediaKind.LIVE, MediaKind.MOVIE, MediaKind.SERIES), limited.map { it.kind })
        assertEquals(listOf(5, 3, 2), limited.map { it.total })
        assertEquals(listOf(2, 2, 2), limited.map { it.items.size })
        assertEquals(lives.take(2).map { it.id }, limited[0].items.map { it.id })
        assertEquals(movies.take(2).map { it.id }, limited[1].items.map { it.id })
        assertEquals(series.take(2).map { it.id }, limited[2].items.map { it.id })

        val zero = SearchEngine.search(all, "canal", limitPerKind = 0)
        assertEquals(listOf(MediaKind.LIVE, MediaKind.MOVIE, MediaKind.SERIES), zero.map { it.kind })
        assertEquals(listOf(5, 3, 2), zero.map { it.total })
        assertTrue(zero.all { it.items.isEmpty() })
    }

    @Test
    fun searchFiltersByKindAndRejectsEpisode() {
        val live = channel("Canal Uno", "General", MediaKind.LIVE)
        val movie = channel("Canal Dos", "Cine", MediaKind.MOVIE)
        val series = channel("Canal Tres", "Series", MediaKind.SERIES)
        val episode = channel("Canal Cuatro", "General", MediaKind.EPISODE)
        val all = listOf(live, episode, movie, series)

        val onlyMovies = SearchEngine.search(all, "canal", kind = MediaKind.MOVIE)
        assertEquals(listOf(MediaKind.MOVIE), onlyMovies.map { it.kind })
        assertEquals(listOf(movie.id), onlyMovies[0].items.map { it.id })
        assertEquals(1, onlyMovies[0].total)

        val onlySeries = SearchEngine.search(all, "canal", kind = MediaKind.SERIES)
        assertEquals(listOf(MediaKind.SERIES), onlySeries.map { it.kind })
        assertEquals(listOf(series.id), onlySeries[0].items.map { it.id })
        assertEquals(1, onlySeries[0].total)

        val onlyLive = SearchEngine.search(all, "canal", kind = MediaKind.LIVE)
        assertEquals(listOf(MediaKind.LIVE), onlyLive.map { it.kind })
        assertEquals(listOf(live.id), onlyLive[0].items.map { it.id })
        assertEquals(1, onlyLive[0].total)

        assertTrue(SearchEngine.search(all, "canal", kind = MediaKind.EPISODE).isEmpty())
        assertTrue(SearchEngine.search(all, "inexistente", kind = MediaKind.MOVIE).isEmpty())
    }
}

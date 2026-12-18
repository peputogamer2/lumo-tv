package com.lumotv.iptv.ui.screens

import com.lumotv.iptv.data.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests JVM puros de [LiveSections]: normalizacion, matching de categorias reales,
 * secciones presentes y conteo de canales.
 */
class LiveSectionsTest {

    private fun section(id: String): LiveSection =
        LiveSections.sections.first { it.id == id }

    private val chile = section("chile")
    private val deportes = section("deportes")
    private val latinoamerica = section("latinoamerica")
    private val infantil = section("infantil")
    private val noticias = section("noticias")
    private val entretenimiento = section("entretenimiento")
    private val internacional = section("internacional")

    private val todas = LiveSections.sections

    private fun matchedIds(group: String): List<String> =
        todas.filter { LiveSections.matches(it, group) }.map { it.id }

    private var nextId = 0

    private fun channel(group: String, name: String = "Canal ${nextId}"): Channel {
        val id = "ch-${nextId++}"
        return Channel(
            id = id,
            sourceId = "src-test",
            name = name,
            url = "http://example.test/$id",
            group = group
        )
    }

    // --- normalize ---

    @Test
    fun normalizeLowercasesAndStripsAccents() {
        assertEquals("n", LiveSections.normalize("Ñ"))
        assertEquals("nandu", LiveSections.normalize("Ñandú"))
        assertEquals("futbol", LiveSections.normalize("Fútbol"))
        assertEquals("futbol", LiveSections.normalize("FÚTBOL"))
        assertEquals("pelicula", LiveSections.normalize("Película"))
        assertEquals("aeiouu", LiveSections.normalize("ÁÉÍÓÚÜ"))
        assertEquals("canal 13", LiveSections.normalize("Canal 13"))
        assertEquals("", LiveSections.normalize(""))
    }

    // --- matches: grupos reales de ejemplo ---

    @Test
    fun tntSportsHdChlMatchesChileAndDeportesOnly() {
        val g = "TNT Sports HD CHL"
        assertTrue(LiveSections.matches(chile, g))
        assertTrue(LiveSections.matches(deportes, g))
        assertEquals(listOf("chile", "deportes"), matchedIds(g))
    }

    @Test
    fun foxSportsChileMatchesChileAndDeportesOnly() {
        val g = "Fox Sports Chile"
        assertTrue(LiveSections.matches(chile, g))
        assertTrue(LiveSections.matches(deportes, g))
        assertEquals(listOf("chile", "deportes"), matchedIds(g))
    }

    @Test
    fun espnMatchesDeportesOnly() {
        val g = "ESPN"
        assertTrue(LiveSections.matches(deportes, g))
        assertEquals(listOf("deportes"), matchedIds(g))
    }

    @Test
    fun cartoonNetworkMatchesInfantilOnly() {
        val g = "Cartoon Network"
        assertTrue(LiveSections.matches(infantil, g))
        assertEquals(listOf("infantil"), matchedIds(g))
    }

    @Test
    fun cnnEnEspanolMatchesNoticiasOnly() {
        val g = "CNN en Español"
        assertTrue(LiveSections.matches(noticias, g))
        assertEquals(listOf("noticias"), matchedIds(g))
    }

    @Test
    fun cinePeliculasMatchesEntretenimientoOnly() {
        val g = "Cine / Películas"
        assertTrue(LiveSections.matches(entretenimiento, g))
        assertEquals(listOf("entretenimiento"), matchedIds(g))
    }

    @Test
    fun usaAbcMatchesInternacionalOnly() {
        val g = "USA: ABC"
        assertTrue(LiveSections.matches(internacional, g))
        assertEquals(listOf("internacional"), matchedIds(g))
    }

    @Test
    fun ukBbcMatchesInternacionalAndNoticias() {
        val g = "UK | BBC"
        assertTrue(LiveSections.matches(internacional, g))
        // "bbc" es keyword de Noticias, por lo que el grupo tambien cae ahi.
        assertTrue(LiveSections.matches(noticias, g))
        assertEquals(listOf("noticias", "internacional"), matchedIds(g))
    }

    @Test
    fun laDeportesMatchesLatinoamericaAndDeportesOnly() {
        val g = "LA: Deportes"
        assertTrue(LiveSections.matches(latinoamerica, g))
        assertTrue(LiveSections.matches(deportes, g))
        assertEquals(listOf("deportes", "latinoamerica"), matchedIds(g))
    }

    @Test
    fun deportesMatchesDeportesOnly() {
        val g = "Deportes"
        assertTrue(LiveSections.matches(deportes, g))
        assertEquals(listOf("deportes"), matchedIds(g))
    }

    @Test
    fun variosMatchesNothing() {
        val g = "Varios"
        todas.forEach { assertFalse(it.id, LiveSections.matches(it, g)) }
        assertTrue(matchedIds(g).isEmpty())
        assertTrue(LiveSections.sectionsFor(listOf(g)).isEmpty())
    }

    // --- matches: sin falsos positivos obvios ---

    @Test
    fun guatemalaMatchesLatinoamericaByItsOwnNameNotByLaPrefix() {
        val g = "Guatemala:"
        assertTrue(LiveSections.matches(latinoamerica, g))
        assertEquals(listOf("latinoamerica"), matchedIds(g))
    }

    @Test
    fun laColonKeywordRequiresPrefixOrSeparator() {
        // Termina en "la:" pero no empieza con "la:" ni tiene " la:" tras separador.
        assertFalse(LiveSections.matches(latinoamerica, "Impala:"))
        assertTrue(matchedIds("Impala:").isEmpty())
    }

    @Test
    fun clubDoesNotMatchChileByClKeyword() {
        val g = "Club"
        assertFalse(LiveSections.matches(chile, g))
        todas.forEach { assertFalse(it.id, LiveSections.matches(it, g)) }
        assertTrue(matchedIds(g).isEmpty())
    }

    @Test
    fun blankAndEmptyGroupsMatchNothing() {
        listOf("", "   ", "\t\n").forEach { g ->
            todas.forEach { assertFalse(it.id, LiveSections.matches(it, g)) }
        }
    }

    // --- sectionsFor ---

    @Test
    fun sectionsForReturnsOnlyPresentSectionsInFixedOrder() {
        val groups = listOf("Varios", "Cartoon Network", "ESPN", "Cartoon Network")
        assertEquals(
            listOf("deportes", "infantil"),
            LiveSections.sectionsFor(groups).map { it.id }
        )
    }

    @Test
    fun sectionsForReturnsAllMatchedSectionsInOrder() {
        val groups = listOf(
            "Varios",
            "USA: ABC",
            "Cine / Películas",
            "CNN en Español",
            "Cartoon Network",
            "LA: Deportes",
            "TNT Sports HD CHL"
        )
        assertEquals(
            listOf(
                "chile",
                "deportes",
                "latinoamerica",
                "infantil",
                "noticias",
                "entretenimiento",
                "internacional"
            ),
            LiveSections.sectionsFor(groups).map { it.id }
        )
    }

    @Test
    fun sectionsForReturnsEmptyWhenNoGroupsOrNoMatches() {
        assertTrue(LiveSections.sectionsFor(emptyList()).isEmpty())
        assertTrue(LiveSections.sectionsFor(listOf("Varios", "Club", "")).isEmpty())
    }

    // --- groupsInSection ---

    @Test
    fun groupsInSectionReturnsMatchingGroupsInReceivedOrder() {
        val groups = listOf(
            "Varios",
            "TNT Sports HD CHL",
            "Cartoon Network",
            "Fox Sports Chile",
            "ESPN",
            "LA: Deportes",
            "Deportes",
            "Guatemala:",
            "Club"
        )

        assertEquals(
            listOf("TNT Sports HD CHL", "Fox Sports Chile"),
            LiveSections.groupsInSection(chile, groups)
        )
        assertEquals(
            listOf("TNT Sports HD CHL", "Fox Sports Chile", "ESPN", "LA: Deportes", "Deportes"),
            LiveSections.groupsInSection(deportes, groups)
        )
        assertEquals(
            listOf("LA: Deportes", "Guatemala:"),
            LiveSections.groupsInSection(latinoamerica, groups)
        )
        assertEquals(
            listOf("Cartoon Network"),
            LiveSections.groupsInSection(infantil, groups)
        )
        assertTrue(LiveSections.groupsInSection(noticias, groups).isEmpty())
        assertTrue(LiveSections.groupsInSection(entretenimiento, groups).isEmpty())
        assertTrue(LiveSections.groupsInSection(internacional, groups).isEmpty())
    }

    @Test
    fun groupsInSectionHandlesEmptyCollections() {
        assertTrue(LiveSections.groupsInSection(chile, emptyList()).isEmpty())
        assertTrue(LiveSections.groupsInSection(chile, listOf("Varios", "  ")).isEmpty())
    }

    // --- channelsInSectionCount ---

    @Test
    fun channelsInSectionCountCountsChannelsOfMatchingGroups() {
        val channels = listOf(
            channel("TNT Sports HD CHL", "TNT 1"),
            channel("TNT Sports HD CHL", "TNT 2"),
            channel("Fox Sports Chile", "Fox Chile"),
            channel("ESPN", "ESPN 1"),
            channel("ESPN", "ESPN 2"),
            channel("LA: Deportes", "LA Deportes"),
            channel("Varios", "Varios 1"),
            channel("", "Sin grupo")
        )

        assertEquals(3, LiveSections.channelsInSectionCount(chile, channels))
        assertEquals(6, LiveSections.channelsInSectionCount(deportes, channels))
        assertEquals(1, LiveSections.channelsInSectionCount(latinoamerica, channels))
        assertEquals(0, LiveSections.channelsInSectionCount(infantil, channels))
        assertEquals(0, LiveSections.channelsInSectionCount(noticias, channels))
        assertEquals(0, LiveSections.channelsInSectionCount(entretenimiento, channels))
        assertEquals(0, LiveSections.channelsInSectionCount(internacional, channels))
    }

    @Test
    fun channelsInSectionCountReturnsZeroForEmptyList() {
        assertTrue(
            todas.all { LiveSections.channelsInSectionCount(it, emptyList()) == 0 }
        )
    }
}

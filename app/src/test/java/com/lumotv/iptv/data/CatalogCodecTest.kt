package com.lumotv.iptv.data

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

/**
 * Tests JVM puros de [CatalogCodec]: ida y vuelta binaria por seccion y lectura tolerante a errores.
 * Solo se usan las APIs publicas write/read; no se asume el layout interno del formato.
 */
class CatalogCodecTest {

    private fun encode(section: CachedSection): ByteArray {
        val out = ByteArrayOutputStream()
        CatalogCodec.write(out, section)
        return out.toByteArray()
    }

    private fun decode(bytes: ByteArray): CachedSection? =
        CatalogCodec.read(ByteArrayInputStream(bytes))

    private fun variedSection(): CachedSection {
        val live = Channel(
            id = "live-001",
            sourceId = "src-ñ-😀",
            name = "Televisión Ñuñoa 🎬",
            url = "http://example.test/live/001.ts",
            logo = "http://example.test/logos/ñandú.png",
            group = "Chile | Deportes 🏆",
            tvgId = "tvg-001",
            kind = MediaKind.LIVE,
            streamId = "1001",
            seriesId = "",
            seriesName = "",
            season = 0,
            episode = 0,
            rating = "",
            plot = "",
            year = "",
            duration = "",
            headers = linkedMapOf(
                "User-Agent" to "LumoTV/1.0 (Android TV)",
                "Referer" to "http://example.test/",
                "X-Custom" to "mañana ñandú 🎯"
            )
        )

        val movie = Channel(
            id = "movie-002",
            sourceId = "src-ñ-😀",
            name = "Película: Corazón & Ñoño",
            url = "http://example.test/movies/002.mp4",
            logo = "http://example.test/logos/002.png",
            group = "Cine / Películas",
            tvgId = "tvg-movie-002",
            kind = MediaKind.MOVIE,
            streamId = "2002",
            seriesId = "",
            seriesName = "",
            season = 0,
            episode = 0,
            rating = "7.8",
            plot = "Una historia con acentos, ñ y emoji 🚀✨",
            year = "2024",
            duration = "01:45:00",
            headers = emptyMap()
        )

        val movieWithSeriesData = Channel(
            id = "movie-003",
            sourceId = "src-ñ-😀",
            name = "Ñoña Aventura — Episodio especial",
            url = "http://example.test/movies/003.mp4",
            logo = "http://example.test/logos/003-ñ.png",
            group = "Series | Infantil",
            tvgId = "tvg-003",
            kind = MediaKind.MOVIE,
            streamId = "3003",
            seriesId = "series-77",
            seriesName = "Ñoña Aventura",
            season = 2,
            episode = 5,
            rating = "9.1",
            plot = "Capítulo doble con música, baile y «comillas»",
            year = "2023",
            duration = "00:42:10",
            headers = linkedMapOf(
                "User-Agent" to "Otro/2.0 (TV)",
                "X-Empty" to ""
            )
        )

        return CachedSection(
            sourceId = "src-ñ-😀",
            kind = MediaKind.MOVIE,
            fingerprint = "M3U|http://example.test/lista?ñ=1|emoji=📺",
            savedAt = 1_734_567_890_123L,
            channels = listOf(live, movie, movieWithSeriesData)
        )
    }

    private fun assertChannelEquals(expected: Channel, actual: Channel) {
        assertEquals(expected.id, actual.id)
        assertEquals(expected.sourceId, actual.sourceId)
        assertEquals(expected.name, actual.name)
        assertEquals(expected.url, actual.url)
        assertEquals(expected.logo, actual.logo)
        assertEquals(expected.group, actual.group)
        assertEquals(expected.tvgId, actual.tvgId)
        assertEquals(expected.kind, actual.kind)
        assertEquals(expected.streamId, actual.streamId)
        assertEquals(expected.seriesId, actual.seriesId)
        assertEquals(expected.seriesName, actual.seriesName)
        assertEquals(expected.season, actual.season)
        assertEquals(expected.episode, actual.episode)
        assertEquals(expected.rating, actual.rating)
        assertEquals(expected.plot, actual.plot)
        assertEquals(expected.year, actual.year)
        assertEquals(expected.duration, actual.duration)
        assertEquals(expected.headers, actual.headers)
    }

    @Test
    fun roundtripPreservesVariedSectionAndChannels() {
        val section = variedSection()
        val bytes = encode(section)
        assertTrue(bytes.isNotEmpty())

        val decoded = decode(bytes)
        assertNotNull(decoded)
        decoded!!

        assertEquals(section.sourceId, decoded.sourceId)
        assertEquals(section.kind, decoded.kind)
        assertEquals(section.fingerprint, decoded.fingerprint)
        assertEquals(section.savedAt, decoded.savedAt)
        assertEquals(section.channels.size, decoded.channels.size)

        for (i in section.channels.indices) {
            assertChannelEquals(section.channels[i], decoded.channels[i])
        }
        assertEquals(section, decoded)

        assertEquals(
            mapOf(
                "User-Agent" to "LumoTV/1.0 (Android TV)",
                "Referer" to "http://example.test/",
                "X-Custom" to "mañana ñandú 🎯"
            ),
            decoded.channels[0].headers
        )
        assertEquals("1001", decoded.channels[0].streamId)
        assertEquals(MediaKind.LIVE, decoded.channels[0].kind)
        assertEquals(MediaKind.MOVIE, decoded.channels[1].kind)
        assertEquals("series-77", decoded.channels[2].seriesId)
        assertEquals(2, decoded.channels[2].season)
        assertEquals(5, decoded.channels[2].episode)
        assertEquals("9.1", decoded.channels[2].rating)
    }

    @Test
    fun roundtripPreservesEmptyChannelList() {
        val section = CachedSection(
            sourceId = "src-vacio",
            kind = MediaKind.LIVE,
            fingerprint = "fp-vacio",
            savedAt = 42L,
            channels = emptyList()
        )

        val decoded = decode(encode(section))
        assertNotNull(decoded)
        assertEquals(section, decoded)
        assertTrue(decoded!!.channels.isEmpty())
    }

    @Test
    fun readReturnsNullOnGarbageBytes() {
        assertNull(decode("esto no es un catálogo LUMO".toByteArray(Charsets.UTF_8)))
        assertNull(decode(ByteArray(64) { 0x7F }))
    }

    @Test
    fun readReturnsNullOnInvalidMagic() {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { dos ->
            dos.writeInt(0x12345678)
            dos.writeInt(1)
            dos.writeInt(0)
        }
        assertNull(decode(out.toByteArray()))
    }

    @Test
    fun readReturnsNullOnEmptyStream() {
        assertNull(decode(ByteArray(0)))
    }

    @Test
    fun readReturnsNullOnTruncatedStream() {
        val bytes = encode(variedSection())
        val half = bytes.copyOf(bytes.size / 2)
        assertTrue(half.size < bytes.size)
        assertNull(decode(half))
    }

    @Test
    fun readDeduplicatesRepeatedFieldsAcrossChannels() {
        fun channel(id: String, name: String, group: String) = Channel(
            id = id,
            sourceId = "src-compartido-12345678-1234-1234-1234-1234567890ab",
            name = name,
            url = "http://example.test/$id",
            logo = "",
            group = group,
            tvgId = "tvg-comun",
            kind = MediaKind.MOVIE,
            streamId = id,
            seriesId = "",
            seriesName = "",
            rating = "7.5",
            plot = "",
            year = "2024",
            duration = "01:30:00"
        )

        val section = CachedSection(
            sourceId = "src-compartido-12345678-1234-1234-1234-1234567890ab",
            kind = MediaKind.MOVIE,
            fingerprint = "fp-dedup",
            savedAt = 99L,
            channels = listOf(
                channel("c1", "Nombre unico Alfa", "Cine"),
                channel("c2", "Nombre unico Beta", "Cine"),
                channel("c3", "Nombre unico Gamma", "Cine")
            )
        )

        val decoded = decode(encode(section))
        assertNotNull(decoded)
        val channels = decoded!!.channels
        assertEquals(3, channels.size)

        for (i in channels.indices) {
            assertEquals(section.channels[i].name, channels[i].name)
            assertEquals("Cine", channels[i].group)
            assertEquals(section.sourceId, channels[i].sourceId)
            assertEquals("7.5", channels[i].rating)
            assertEquals("2024", channels[i].year)
            assertEquals("01:30:00", channels[i].duration)
            assertEquals("tvg-comun", channels[i].tvgId)
        }

        // Misma instancia String para campos repetidos entre canales distintos.
        assertSame(channels[0].group, channels[1].group)
        assertSame(channels[0].group, channels[2].group)
        assertSame(channels[0].sourceId, channels[1].sourceId)
        assertSame(channels[0].sourceId, channels[2].sourceId)
        assertSame(channels[0].rating, channels[1].rating)
        assertSame(channels[0].year, channels[2].year)
        assertSame(channels[0].duration, channels[1].duration)
        assertSame(channels[0].tvgId, channels[2].tvgId)

        // Los nombres unicos conservan su valor y siguen siendo instancias distintas.
        assertEquals("Nombre unico Alfa", channels[0].name)
        assertEquals("Nombre unico Beta", channels[1].name)
        assertEquals("Nombre unico Gamma", channels[2].name)
        assertNotSame(channels[0].name, channels[1].name)
        assertNotSame(channels[1].name, channels[2].name)
    }
}

package com.lumotv.iptv.data.xtream

import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.io.StringReader

/**
 * Tests JVM puros de [StreamingJson] y de la integracion de [XtreamApi] con InputStream.
 */
class StreamingJsonTest {

    private fun collect(json: String): List<Map<String, Any?>> {
        val out = ArrayList<Map<String, Any?>>()
        StreamingJson.forEachObject(StringReader(json)) { out.add(it) }
        return out
    }

    @Test
    fun parsesEscapedStringsScalarsAndSpecialValues() {
        val json = """
            [
              {
                "quoted": "dice \"hola\" y \"chao\"",
                "backslash": "a\\b\\c",
                "unicode": "\u00f1and\u00fa \u00c1\u00c9\u00cd\u00d3\u00da",
                "emoji": "\ud83d\ude00",
                "emojiLiteral": "🎬📺",
                "entero": 42,
                "negativo": -7,
                "decimal": 3.14,
                "verdadero": true,
                "falso": false,
                "nada": null,
                "saltos": "linea1\nlinea2\ttab"
              }
            ]
        """.trimIndent()

        val objs = collect(json)
        assertEquals(1, objs.size)
        val o = objs[0]

        assertEquals("dice \"hola\" y \"chao\"", StreamingJson.asString(o["quoted"]))
        assertEquals("a\\b\\c", StreamingJson.asText(o["backslash"]))
        assertEquals("ñandú ÁÉÍÓÚ", StreamingJson.asString(o["unicode"]))
        assertEquals("\uD83D\uDE00", StreamingJson.asText(o["emoji"]))
        assertEquals("🎬📺", StreamingJson.asText(o["emojiLiteral"]))

        assertEquals(42L, o["entero"])
        assertEquals("42", StreamingJson.asString(o["entero"]))
        assertEquals("-7", StreamingJson.asText(o["negativo"]))
        assertEquals(3.14, o["decimal"] as Double, 0.0)
        assertEquals("3.14", StreamingJson.asString(o["decimal"]))
        assertEquals(true, o["verdadero"])
        assertEquals("true", StreamingJson.asString(o["verdadero"]))
        assertEquals("false", StreamingJson.asString(o["falso"]))
        assertEquals("linea1\nlinea2\ttab", StreamingJson.asString(o["saltos"]))

        assertTrue(o.containsKey("nada"))
        assertNull(o["nada"])
        assertNull(StreamingJson.asString(o["nada"]))
        assertEquals("", StreamingJson.asText(o["nada"]))
        assertNull(StreamingJson.asString(o["ausente"]))
        assertEquals("", StreamingJson.asText(o["ausente"]))
    }

    @Test
    fun convertsNumericAndStringIdsAndFormatsDecimals() {
        val objs = collect(
            """[{"id":10},{"id":"11"},{"id":8.7},{"id":8.0},{"id":0},{"id":"abc"}]"""
        )
        assertEquals(6, objs.size)
        assertEquals("10", StreamingJson.asString(objs[0]["id"]))
        assertEquals("10", StreamingJson.asText(objs[0]["id"]))
        assertEquals("11", StreamingJson.asString(objs[1]["id"]))
        assertEquals("8.7", StreamingJson.asString(objs[2]["id"]))
        assertEquals("8", StreamingJson.asString(objs[3]["id"]))
        assertEquals("8", StreamingJson.asText(objs[3]["id"]))
        assertEquals("0", StreamingJson.asString(objs[4]["id"]))
        assertEquals("abc", StreamingJson.asString(objs[5]["id"]))

        // El entero se guarda como Long y el decimal como Double.
        assertEquals(10L, objs[0]["id"])
        assertEquals(8.7, objs[2]["id"] as Double, 0.0)
        assertEquals(8.0, objs[3]["id"] as Double, 0.0)
    }

    @Test
    fun skipsNestedArraysAndObjectsRespectingStrings() {
        val json = """
            [
              {
                "stream_id": 1,
                "category_ids": [404, 1004],
                "meta": {"nota": "corchete ] y llave } y \"comillas\" y \\ barra", "mas": {"profundo": [1, 2, {"x": "}]"}]}},
                "extra": [{"a": "b", "c": [1, 2, 3], "d": "}]"}, {"e": true, "f": null}, [1, 2, 3], "texto", 4.5, true, null],
                "name": "Despues",
                "final": 99
              },
              {
                "meta": {"solo": ["a", "b"]},
                "stream_id": 2
              }
            ]
        """.trimIndent()

        val objs = collect(json)
        assertEquals(2, objs.size)

        val first = objs[0]
        assertEquals(setOf("stream_id", "name", "final"), first.keys)
        assertEquals("1", StreamingJson.asString(first["stream_id"]))
        assertEquals("Despues", StreamingJson.asString(first["name"]))
        assertEquals("99", StreamingJson.asString(first["final"]))
        assertFalse(first.containsKey("category_ids"))
        assertFalse(first.containsKey("meta"))
        assertFalse(first.containsKey("extra"))

        val second = objs[1]
        assertEquals(setOf("stream_id"), second.keys)
        assertEquals("2", StreamingJson.asString(second["stream_id"]))
    }

    @Test
    fun handlesBomWhitespaceAndIgnoresGarbageAfterArray() {
        val json = "\uFEFF  \n\t [ \n {\"a\": 1, \"b\": \"dos\"} \n ]  \n basura ] } [[ \"x\""
        val objs = collect(json)
        assertEquals(1, objs.size)
        assertEquals("1", StreamingJson.asString(objs[0]["a"]))
        assertEquals("dos", StreamingJson.asString(objs[0]["b"]))

        // BOM UTF-8 real (EF BB BF) a traves de InputStreamReader.
        val body = "[{\"a\":2}]".toByteArray(Charsets.UTF_8)
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + body
        val out = ArrayList<Map<String, Any?>>()
        StreamingJson.forEachObject(
            InputStreamReader(ByteArrayInputStream(bytes), Charsets.UTF_8)
        ) { out.add(it) }
        assertEquals(1, out.size)
        assertEquals("2", StreamingJson.asString(out[0]["a"]))
    }

    @Test
    fun returnsNoObjectsForEmptyArrayAndSkipsNonObjectElements() {
        assertTrue(collect("[]").isEmpty())
        assertTrue(collect("  \n [ \t ] \n ").isEmpty())
        assertTrue(collect("\uFEFF[]").isEmpty())

        val objs = collect("""[1, "texto", null, true, [1, 2], {"a": "ok"}, {"b": 2}]""")
        assertEquals(2, objs.size)
        assertEquals("ok", StreamingJson.asString(objs[0]["a"]))
        assertEquals("2", StreamingJson.asString(objs[1]["b"]))
    }

    @Test
    fun malformedJsonThrowsIllegalArgumentException() {
        val malformed = listOf(
            "[{\"a\":",
            "not json",
            "",
            "[",
            "[{\"a\":1}",
            "[{\"a\":1},",
            "[{\"a\":\"sin cerrar}]",
            "[{\"a\":1 \"b\":2}]",
            "[{\"a\":tru}]"
        )
        for (json in malformed) {
            assertThrows(IllegalArgumentException::class.java) { collect(json) }
        }
    }

    @Test
    fun processesLargeArrayOfObjects() {
        val count = 5000
        val sb = StringBuilder(count * 96)
        sb.append('[')
        for (i in 0 until count) {
            if (i > 0) sb.append(',')
            sb.append(
                """{"stream_id":$i,"name":"Canal $i","category_id":"${i % 10}","category_ids":[404,1004],"meta":{"x":"valor ] } $i"}}"""
            )
        }
        sb.append(']')
        val json = sb.toString()

        var seen = 0
        var sumIds = 0L
        StreamingJson.forEachObject(StringReader(json)) { o ->
            val id = StreamingJson.asString(o["stream_id"]) ?: error("stream_id faltante")
            sumIds += id.toLong()
            if (seen == 0 || seen == count - 1) {
                assertEquals("Canal $seen", StreamingJson.asString(o["name"]))
                assertEquals((seen % 10).toString(), StreamingJson.asString(o["category_id"]))
            }
            seen++
        }
        assertEquals(count, seen)
        assertEquals(count.toLong() * (count - 1) / 2, sumIds)
    }

    // --- Integracion con XtreamApi (overloads InputStream) ---

    private val source = PlaylistSource(
        id = "s1",
        name = "demo",
        type = SourceType.XTREAM,
        url = "http://demo.example:8080/",
        username = "user",
        password = "p@ss word"
    )

    private class TrackingInputStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var wasClosed = false
        override fun close() {
            wasClosed = true
            super.close()
        }
    }

    @Test
    fun xtreamParseLiveStreamsFromInputStreamKeepsStreamOpen() {
        val json = """
            [
              {"num": 1, "name": "Canal Uno", "stream_id": 10, "stream_icon": "http://img/1.png", "epg_channel_id": "c1", "category_id": "1", "category_ids": [404, 1004]},
              {"num": 2, "name": "Canal Dos", "stream_id": "11", "category_id": "9"},
              {"num": 3, "name": "", "stream_id": 12}
            ]
        """.trimIndent()
        val input = TrackingInputStream(json.toByteArray(Charsets.UTF_8))
        val live = XtreamApi.parseLiveStreams(input, source, mapOf("1" to "Deportes"))

        assertFalse(input.wasClosed)
        assertEquals(3, live.size)

        assertEquals("s1:live:10", live[0].id)
        assertEquals(MediaKind.LIVE, live[0].kind)
        assertEquals("Canal Uno", live[0].name)
        assertEquals("Deportes", live[0].group)
        assertEquals("c1", live[0].tvgId)
        assertEquals("http://img/1.png", live[0].logo)
        assertEquals("10", live[0].streamId)
        assertEquals("http://demo.example:8080/live/user/p%40ss+word/10.m3u8", live[0].url)

        assertEquals("s1:live:11", live[1].id)
        assertEquals(MediaKind.LIVE, live[1].kind)
        assertEquals("Sin categoría", live[1].group)
        assertEquals("http://demo.example:8080/live/user/p%40ss+word/11.m3u8", live[1].url)

        assertEquals("s1:live:12", live[2].id)
        assertEquals("Canal 12", live[2].name)
        assertEquals("Sin categoría", live[2].group)
    }

    @Test
    fun xtreamParseVodStreamsFromInputStreamKeepsStreamOpen() {
        val json = """
            [
              {"name": "Matrix", "stream_id": 5, "stream_icon": "http://img/m.jpg", "rating": 8.7, "container_extension": "mkv", "category_id": "2", "plot": "Neo", "year": "1999"},
              {"name": "Sin Extension", "stream_id": "6", "rating": 8.0, "category_id": "9"},
              {"name": "", "stream_id": 7, "category_id": "2", "releaseDate": "2020-01-01"}
            ]
        """.trimIndent()
        val input = TrackingInputStream(json.toByteArray(Charsets.UTF_8))
        val vod = XtreamApi.parseVodStreams(input, source, mapOf("2" to "Acción"))

        assertFalse(input.wasClosed)
        assertEquals(3, vod.size)

        assertEquals("s1:movie:5", vod[0].id)
        assertEquals(MediaKind.MOVIE, vod[0].kind)
        assertEquals("Matrix", vod[0].name)
        assertEquals("Acción", vod[0].group)
        assertEquals("8.7", vod[0].rating)
        assertEquals("1999", vod[0].year)
        assertEquals("Neo", vod[0].plot)
        assertEquals("http://demo.example:8080/movie/user/p%40ss+word/5.mkv", vod[0].url)

        assertEquals("s1:movie:6", vod[1].id)
        assertEquals(MediaKind.MOVIE, vod[1].kind)
        assertEquals("Sin categoría", vod[1].group)
        assertEquals("8", vod[1].rating)
        assertEquals("http://demo.example:8080/movie/user/p%40ss+word/6.mp4", vod[1].url)

        assertEquals("s1:movie:7", vod[2].id)
        assertEquals("Película 7", vod[2].name)
        assertEquals("Acción", vod[2].group)
        assertEquals("2020", vod[2].year)
        assertEquals("http://demo.example:8080/movie/user/p%40ss+word/7.mp4", vod[2].url)
    }

    @Test
    fun xtreamParseSeriesFromInputStreamKeepsStreamOpen() {
        val json = """
            [
              {"name": "Serie X", "series_id": 3, "cover": "http://img/s.jpg", "plot": "Una trama", "releaseDate": "2021-05-01", "rating": "7.5", "category_id": "2"},
              {"name": "Serie Y", "series_id": "4", "stream_icon": "http://img/y.png", "rating_5based": 8.25, "category_id": "9"},
              {"name": "", "series_id": 5, "category_id": "2", "rating": null}
            ]
        """.trimIndent()
        val input = TrackingInputStream(json.toByteArray(Charsets.UTF_8))
        val series = XtreamApi.parseSeries(input, source, mapOf("2" to "Acción"))

        assertFalse(input.wasClosed)
        assertEquals(3, series.size)

        assertEquals("s1:series:3", series[0].id)
        assertEquals(MediaKind.SERIES, series[0].kind)
        assertEquals("Serie X", series[0].name)
        assertEquals("Acción", series[0].group)
        assertEquals("", series[0].url)
        assertEquals("3", series[0].seriesId)
        assertEquals("http://img/s.jpg", series[0].logo)
        assertEquals("7.5", series[0].rating)
        assertEquals("2021", series[0].year)
        assertEquals("Una trama", series[0].plot)

        assertEquals("s1:series:4", series[1].id)
        assertEquals(MediaKind.SERIES, series[1].kind)
        assertEquals("Sin categoría", series[1].group)
        assertEquals("http://img/y.png", series[1].logo)
        assertEquals("8.25", series[1].rating)

        assertEquals("s1:series:5", series[2].id)
        assertEquals("Serie 5", series[2].name)
        assertEquals("Acción", series[2].group)
        assertEquals("", series[2].rating)
    }
}

package com.lumotv.iptv.data.xmltv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class XmltvParserTest {

    private val xml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <tv>
          <channel id="c1"><display-name>Canal 1</display-name></channel>
          <programme start="20261218100000 -0300" stop="20261218120000 -0300" channel="c1">
            <title>Mañana</title><desc>Programa matinal</desc>
          </programme>
          <programme start="20261218120000 -0300" stop="20261218140000 -0300" channel="c1">
            <title>Noticias</title><desc>Edición central</desc>
          </programme>
          <programme start="20261218150000 -0300" stop="20261218160000 -0300" channel="c1">
            <title>Deportes</title>
          </programme>
          <programme start="20261218150000 +0000" stop="20261218170000 +0000" channel="c2">
            <title>Otro canal</title>
          </programme>
        </tv>
    """.trimIndent()

    private fun parse(xml: String, now: Long) =
        XmltvParser.parse(KXmlParser().apply { setInput(StringReader(xml)) }, now)

    private fun utc(value: String): Long =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .parse(value)!!.time

    @Test
    fun selectsCurrentAndNextProgramPerChannel() {
        // 12:30 en horario -0300 == 15:30 UTC
        val now = utc("2026-12-18 15:30")
        val epg = parse(xml, now)
        val c1 = epg["c1"]
        assertNotNull(c1)
        assertEquals("Noticias", c1!!.current?.title)
        assertEquals("Edición central", c1.current?.description)
        assertEquals("Deportes", c1.next?.title)
        assertEquals(0.25f, c1.current!!.progress(now), 0.01f)

        val c2 = epg["c2"]
        assertNotNull(c2)
        assertEquals("Otro canal", c2!!.current?.title)
        assertNull(c2.next)
    }

    @Test
    fun parsesTimesWithAndWithoutZone() {
        val withZone = XmltvParser.parseTime("20261218120000 +0000")
        val noZone = XmltvParser.parseTime("20261218120000")
        assertEquals(utc("2026-12-18 12:00"), withZone)
        assertEquals(withZone, noZone)
        assertEquals(utc("2026-12-18 15:00"), XmltvParser.parseTime("20261218120000 -0300"))
        assertNull(XmltvParser.parseTime(null))
    }

    @Test
    fun unorderedProgrammesPickBestCurrentAndEarliestNext() {
        val now = utc("2026-12-18 15:30")
        val xml = """
            <tv>
              <programme start="20261218150000 +0000" stop="20261218160000 +0000" channel="c1">
                <title>Actual viejo</title><desc>Viejo</desc>
              </programme>
              <programme start="20261218151500 +0000" stop="20261218163000 +0000" channel="c1">
                <title>Actual nuevo</title><desc>Nuevo</desc>
              </programme>
              <programme start="20261218170000 +0000" stop="20261218180000 +0000" channel="c1">
                <title>Siguiente tarde</title><desc>Tarde</desc>
              </programme>
              <programme start="20261218160000 +0000" stop="20261218170000 +0000" channel="c1">
                <title>Siguiente pronto</title><desc>Pronto</desc>
              </programme>
            </tv>
        """.trimIndent()
        val c1 = parse(xml, now)["c1"]!!
        assertEquals("Actual nuevo", c1.current?.title)
        assertEquals("Nuevo", c1.current?.description)
        assertEquals(utc("2026-12-18 15:15"), c1.current?.startMs)
        assertEquals("Siguiente pronto", c1.next?.title)
        assertEquals("Pronto", c1.next?.description)
        assertEquals(utc("2026-12-18 16:00"), c1.next?.startMs)
    }

    @Test
    fun ignoresProgrammesOutsideWindowWithoutReadingThem() {
        val now = utc("2026-12-18 15:30")
        val big = "x".repeat(20_000)
        val xml = """
            <tv>
              <programme start="20261218100000 +0000" stop="20261218120000 +0000" channel="fuera">
                <title>$big</title><desc>$big</desc>
              </programme>
              <programme start="20261219160000 +0000" stop="20261219170000 +0000" channel="fuera">
                <title>$big</title><desc>$big</desc>
              </programme>
              <programme start="20261218100000 +0000" stop="20261218120000 +0000" channel="mixto">
                <title>Viejo</title><desc>Viejo</desc>
              </programme>
              <programme start="20261218160000 +0000" stop="20261218170000 +0000" channel="mixto">
                <title>En ventana</title><desc>Válido</desc>
              </programme>
              <programme start="20261219160000 +0000" stop="20261219170000 +0000" channel="mixto">
                <title>Futuro lejano</title><desc>Futuro</desc>
              </programme>
            </tv>
        """.trimIndent()
        val epg = parse(xml, now)
        assertNull(epg["fuera"])
        val mixto = epg["mixto"]
        assertNotNull(mixto)
        assertNull(mixto!!.current)
        assertEquals("En ventana", mixto.next?.title)
        assertEquals("Válido", mixto.next?.description)
    }

    @Test
    fun ignoresInWindowProgrammeThatIsNeitherCurrentNorNext() {
        val now = utc("2026-12-18 15:30")
        val xml = """
            <tv>
              <programme start="20261218140000 +0000" stop="20261218143000 +0000" channel="c1">
                <title>Ya terminó</title>
              </programme>
              <programme start="20261218150000 +0000" stop="20261218160000 +0000" channel="c1">
                <title>Actual</title>
              </programme>
              <programme start="20261218160000 +0000" stop="20261218170000 +0000" channel="c1">
                <title>Siguiente</title>
              </programme>
              <programme start="20261218180000 +0000" stop="20261218190000 +0000" channel="c1">
                <title>Tercero</title><desc>No debe aparecer</desc>
              </programme>
            </tv>
        """.trimIndent()
        val c1 = parse(xml, now)["c1"]!!
        assertEquals("Actual", c1.current?.title)
        assertEquals("Siguiente", c1.next?.title)
        assertEquals(utc("2026-12-18 16:00"), c1.next?.startMs)
    }

    @Test
    fun decodesEntitiesAndAccentsInTitleAndDescription() {
        val now = utc("2026-12-18 15:30")
        val xml = """
            <tv>
              <programme start="20261218150000 +0000" stop="20261218160000 +0000" channel="c1">
                <title>Noticiero &amp; Mañana</title>
                <desc>Edición   central &lt;en vivo&gt; ñandú</desc>
              </programme>
              <programme start="20261218160000 +0000" stop="20261218170000 +0000" channel="c1">
                <title>Película: "Año &amp; Día"</title>
                <desc>Siguiente con á, é, í, ó, ú y &lt;tags&gt;</desc>
              </programme>
            </tv>
        """.trimIndent()
        val c1 = parse(xml, now)["c1"]!!
        assertEquals("Noticiero & Mañana", c1.current?.title)
        assertEquals("Edición   central <en vivo> ñandú", c1.current?.description)
        assertEquals("Película: \"Año & Día\"", c1.next?.title)
        assertEquals("Siguiente con á, é, í, ó, ú y <tags>", c1.next?.description)
    }

    @Test
    fun channelsWithoutDescriptionUseEmptyString() {
        val now = utc("2026-12-18 15:30")
        val xml = """
            <tv>
              <programme start="20261218150000 +0000" stop="20261218160000 +0000" channel="c1">
                <title>Sin descripción actual</title>
              </programme>
              <programme start="20261218160000 +0000" stop="20261218170000 +0000" channel="c1">
                <title>Sin descripción siguiente</title>
              </programme>
            </tv>
        """.trimIndent()
        val c1 = parse(xml, now)["c1"]!!
        assertEquals("", c1.current?.description)
        assertEquals("", c1.next?.description)
    }

    @Test
    fun stressSkipsManyOutOfWindowProgrammes() {
        val now = utc("2026-12-18 15:30")
        val channels = 200
        val oldProgrammes = 15
        val futureProgrammes = 15
        val xml = buildString {
            append("<tv>")
            for (ch in 0 until channels) {
                append("<programme start=\"20261218150000 +0000\" stop=\"20261218160000 +0000\" channel=\"ch$ch\">")
                append("<title>Canal $ch</title>")
                append("</programme>")
                for (i in 0 until oldProgrammes) {
                    val hour = i.toString().padStart(2, '0')
                    append("<programme start=\"202612170${hour}0000 +0000\" stop=\"202612170${hour}3000 +0000\" channel=\"ch$ch\">")
                    append("<title>Viejo $ch-$i</title><desc>${"a".repeat(200)}</desc>")
                    append("</programme>")
                }
                for (i in 0 until futureProgrammes) {
                    val hour = (i + 1).toString().padStart(2, '0')
                    append("<programme start=\"202612200${hour}0000 +0000\" stop=\"202612200${hour}3000 +0000\" channel=\"ch$ch\">")
                    append("<title>Futuro $ch-$i</title><desc>${"b".repeat(200)}</desc>")
                    append("</programme>")
                }
            }
            append("</tv>")
        }
        val epg = parse(xml, now)
        assertEquals(channels, epg.size)
        val sample = epg["ch150"]
        assertNotNull(sample)
        assertEquals("Canal 150", sample!!.current?.title)
        assertEquals("", sample.current?.description)
        assertNull(sample.next)
    }
}
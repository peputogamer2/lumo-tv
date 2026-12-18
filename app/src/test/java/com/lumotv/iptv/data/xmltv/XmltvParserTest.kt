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
}
package com.lumotv.iptv.data.xmltv

import com.lumotv.iptv.data.model.EpgNowNext
import com.lumotv.iptv.data.model.EpgProgram
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Parser XMLTV orientado a streaming: solo conserva los programas cercanos a "ahora"
 * (current y next por canal) para no llenar la memoria de un TV con guías de cientos de MB.
 */
object XmltvParser {

    fun parse(input: InputStream, nowMs: Long): Map<String, EpgNowNext> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(input, null)
        return parse(parser, nowMs)
    }

    fun parse(
        parser: XmlPullParser,
        nowMs: Long,
        beforeMs: Long = 2 * 3_600_000L,
        afterMs: Long = 24 * 3_600_000L
    ): Map<String, EpgNowNext> {
        val from = nowMs - beforeMs
        val to = nowMs + afterMs
        val programmes = HashMap<String, MutableList<EpgProgram>>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "programme") {
                val channel = parser.getAttributeValue(null, "channel").orEmpty()
                val start = parseTime(parser.getAttributeValue(null, "start"))
                val stop = parseTime(parser.getAttributeValue(null, "stop"))
                var title = ""
                var desc = ""
                var depth = 1
                while (depth > 0) {
                    event = parser.next()
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            depth++
                            val tag = parser.name
                            if (tag == "title" || tag == "desc") {
                                val text = readText(parser)
                                depth--
                                if (tag == "title" && title.isEmpty()) title = text
                                if (tag == "desc" && desc.isEmpty()) desc = text
                            }
                        }
                        XmlPullParser.END_TAG -> depth--
                        XmlPullParser.END_DOCUMENT -> depth = 0
                    }
                }
                if (channel.isNotEmpty() && start != null && stop != null && stop > from && start < to) {
                    programmes.getOrPut(channel) { ArrayList() }.add(EpgProgram(title, desc, start, stop))
                }
            }
            event = parser.next()
        }

        val out = HashMap<String, EpgNowNext>()
        for ((ch, list) in programmes) {
            var current: EpgProgram? = null
            var next: EpgProgram? = null
            for (p in list) {
                if (p.startMs <= nowMs && nowMs < p.stopMs && (current == null || p.startMs > current.startMs)) current = p
                if (p.startMs > nowMs && (next == null || p.startMs < next.startMs)) next = p
            }
            if (current != null || next != null) out[ch] = EpgNowNext(current, next)
        }
        return out
    }

    private fun readText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.TEXT -> sb.append(parser.text)
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> depth = 0
            }
        }
        return sb.toString().trim()
    }

    fun parseTime(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        return try {
            val hasZone = s.length > 14 && (s[14] == '+' || s[14] == '-' || s[14] == ' ')
            if (hasZone) {
                val core = s.substring(0, 14)
                val zone = s.substring(14).trim().replace(":", "")
                val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
                fmt.isLenient = false
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                fmt.parse("$core $zone")?.time
            } else {
                val fmt = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
                fmt.isLenient = false
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                fmt.parse(s.substring(0, 14))?.time
            }
        } catch (e: Exception) {
            null
        }
    }
}
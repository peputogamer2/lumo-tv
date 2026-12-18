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

    private const val HOUR_MS = 3_600_000L

    // object : ThreadLocal (API 1) en lugar de ThreadLocal.withInitial (API 26) por minSdk 24.
    private val zoneFormat: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
    }

    private val plainFormat: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
    }

    fun parse(input: InputStream, nowMs: Long): Map<String, EpgNowNext> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(input, null)
        return parse(parser, nowMs)
    }

    fun parse(
        parser: XmlPullParser,
        nowMs: Long,
        beforeMs: Long = 2 * HOUR_MS,
        afterMs: Long = 24 * HOUR_MS
    ): Map<String, EpgNowNext> {
        val from = nowMs - beforeMs
        val to = nowMs + afterMs
        val current = HashMap<String, EpgProgram>()
        val next = HashMap<String, EpgProgram>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "programme") {
                val channel = parser.getAttributeValue(null, "channel").orEmpty()
                val start = parseTime(parser.getAttributeValue(null, "start"))
                val stop = parseTime(parser.getAttributeValue(null, "stop"))
                if (channel.isEmpty() || start == null || stop == null || stop <= from || start >= to) {
                    skipBlock(parser)
                } else {
                    val cur = current[channel]
                    val nxt = next[channel]
                    val isCurrent = start <= nowMs && nowMs < stop && (cur == null || start > cur.startMs)
                    val isNext = start > nowMs && (nxt == null || start < nxt.startMs)
                    if (!isCurrent && !isNext) {
                        skipBlock(parser)
                    } else {
                        var title = ""
                        var desc = ""
                        var depth = 1
                        while (depth > 0) {
                            when (parser.next()) {
                                XmlPullParser.START_TAG -> {
                                    val tag = parser.name
                                    if (tag == "title" && title.isEmpty()) {
                                        title = readText(parser)
                                    } else if (tag == "desc" && desc.isEmpty()) {
                                        desc = readText(parser)
                                    } else {
                                        depth++
                                    }
                                }
                                XmlPullParser.END_TAG -> depth--
                                XmlPullParser.END_DOCUMENT -> depth = 0
                            }
                        }
                        if (isCurrent) {
                            current[channel] = EpgProgram(title, desc, start, stop)
                        } else if (isNext) {
                            next[channel] = EpgProgram(title, desc, start, stop)
                        }
                    }
                }
                event = parser.eventType
                if (event == XmlPullParser.END_DOCUMENT) break
            }
            event = parser.next()
        }

        val out = HashMap<String, EpgNowNext>()
        for ((ch, program) in current) {
            out[ch] = EpgNowNext(program, next[ch])
        }
        for ((ch, program) in next) {
            if (!out.containsKey(ch)) out[ch] = EpgNowNext(null, program)
        }
        return out
    }

    /** Salta el bloque actual (desde su START_TAG) sin interpretar su texto. */
    private fun skipBlock(parser: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> depth = 0
            }
        }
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
                zoneFormat.get()?.parse("$core $zone")?.time
            } else {
                plainFormat.get()?.parse(s.substring(0, 14))?.time
            }
        } catch (e: Exception) {
            null
        }
    }
}

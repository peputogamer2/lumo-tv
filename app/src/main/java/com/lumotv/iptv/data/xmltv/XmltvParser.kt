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
        fastParseTime(raw)?.let { return it }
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

    /**
     * Camino rápido sin SimpleDateFormat para el formato XMLTV habitual `yyyyMMddHHmmss [+HHMM]`.
     * Devuelve null si no es un caso simple para que lo resuelva el parser tolerante de respaldo.
     */
    private fun fastParseTime(raw: String): Long? {
        val n = raw.length
        var start = 0
        while (start < n && raw[start] <= ' ') start++
        var end = n
        while (end > start && raw[end - 1] <= ' ') end--
        if (end - start < 14) return null
        var year = 0
        var month = 0
        var day = 0
        var hour = 0
        var minute = 0
        var second = 0
        for (i in 0 until 14) {
            val c = raw[start + i]
            if (c < '0' || c > '9') return null
            val d = c - '0'
            when (i) {
                0 -> year = d
                1 -> year = year * 10 + d
                2 -> year = year * 10 + d
                3 -> year = year * 10 + d
                4 -> month = d
                5 -> month = month * 10 + d
                6 -> day = d
                7 -> day = day * 10 + d
                8 -> hour = d
                9 -> hour = hour * 10 + d
                10 -> minute = d
                11 -> minute = minute * 10 + d
                12 -> second = d
                else -> second = second * 10 + d
            }
        }
        if (year < 1 || month !in 1..12 || hour > 23 || minute > 59 || second > 59) return null
        val maxDay = when (month) {
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        if (day !in 1..maxDay) return null

        var utc = daysFromCivil(year, month, day) * 86_400_000L +
            ((hour * 60L + minute) * 60L + second) * 1000L
        val pos = start + 14
        if (pos < end) {
            val z = raw[pos]
            if (z == '+' || z == '-') {
                // Solo se acelera el offset compacto +HHMM/-HHMM; variantes con ':' van al respaldo.
                if (end - pos != 5) return null
                val h1 = raw[pos + 1]
                val h2 = raw[pos + 2]
                val m1 = raw[pos + 3]
                val m2 = raw[pos + 4]
                if (h1 !in '0'..'9' || h2 !in '0'..'9' || m1 !in '0'..'9' || m2 !in '0'..'9') return null
                val zh = (h1 - '0') * 10 + (h2 - '0')
                val zm = (m1 - '0') * 10 + (m2 - '0')
                if (zh > 23 || zm > 59) return null
                val offset = (zh * 60L + zm) * 60_000L
                utc -= if (z == '+') offset else -offset
            } else if (z == ' ') {
                return null
            }
        }
        return utc
    }

    /** Días desde 1970-01-01 (prolepsis gregoriana), sin asignaciones. */
    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val y = (if (month <= 2) year - 1 else year).toLong()
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val m = month.toLong()
        val doy = (153 * (m + if (m > 2) -3 else 9) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }
}

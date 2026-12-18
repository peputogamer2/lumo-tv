package com.lumotv.iptv.data

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Sección de catálogo cacheada en disco (vivo, películas o series). */
data class CachedSection(
    val sourceId: String,
    val kind: MediaKind,
    val fingerprint: String,
    val savedAt: Long,
    val channels: List<Channel>
)

/**
 * Serialización binaria compacta del catálogo por secciones. Evita el árbol JSON gigante en
 * memoria y el coste de parsear decenas de MB en cada arranque.
 */
object CatalogCodec {

    private const val MAGIC = 0x4C554D4F // "LUMO"
    private const val VERSION = 1
    private const val BUFFER_SIZE = 1 shl 16
    private const val MAX_STRING_BYTES = 8 * 1024 * 1024
    private const val MAX_CHANNELS = 2_000_000
    private const val MAX_HEADERS = 1024
    private const val ARRAY_PREALLOC_LIMIT = 200_000
    private const val MAX_POOLED_CHARS = 160
    private const val POOL_INITIAL_CAPACITY = 256

    private val KINDS_BY_NAME: Map<String, MediaKind> =
        MediaKind.values().associateBy { it.name }

    fun write(out: OutputStream, section: CachedSection) {
        val writer = Writer(DataOutputStream(BufferedOutputStream(out, BUFFER_SIZE)))
        writer.write(section)
        writer.out.flush()
    }

    /** Devuelve null si el archivo está corrupto, truncado o no tiene el magic/versión esperados. */
    fun read(input: InputStream): CachedSection? {
        return try {
            Reader(DataInputStream(BufferedInputStream(input, BUFFER_SIZE))).read()
        } catch (_: Exception) {
            null
        }
    }

    private class Writer(val out: DataOutputStream) {
        // Buffer reutilizable para codificar UTF-8 sin crear un ByteArray por cada campo.
        private var buf = ByteArray(256)

        fun write(section: CachedSection) {
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            writeString(section.sourceId)
            writeString(section.kind.name)
            writeString(section.fingerprint)
            out.writeLong(section.savedAt)
            val channels = section.channels
            out.writeInt(channels.size)
            for (c in channels) {
                writeString(c.id)
                writeString(c.sourceId)
                writeString(c.name)
                writeString(c.url)
                writeString(c.logo)
                writeString(c.group)
                writeString(c.tvgId)
                writeString(c.kind.name)
                writeString(c.streamId)
                writeString(c.seriesId)
                writeString(c.seriesName)
                out.writeInt(c.season)
                out.writeInt(c.episode)
                writeString(c.rating)
                writeString(c.plot)
                writeString(c.year)
                writeString(c.duration)
                val headers = c.headers
                out.writeInt(headers.size)
                for ((key, value) in headers) {
                    writeString(key)
                    writeString(value)
                }
            }
        }

        private fun ensure(needed: Int) {
            if (needed > buf.size) {
                var size = buf.size
                while (size < needed) size = size shl 1
                buf = ByteArray(size)
            }
        }

        private fun writeString(value: String) {
            val n = value.length
            if (n == 0) {
                out.writeInt(0)
                return
            }
            ensure(n * 3)
            val b = buf
            var pos = 0
            var i = 0
            while (i < n) {
                val c = value[i]
                val code = c.code
                if (code < 0x80) {
                    b[pos++] = code.toByte()
                } else if (code < 0x800) {
                    b[pos++] = (0xC0 or (code shr 6)).toByte()
                    b[pos++] = (0x80 or (code and 0x3F)).toByte()
                } else if (code in 0xD800..0xDBFF) {
                    if (i + 1 < n) {
                        val low = value[i + 1].code
                        if (low in 0xDC00..0xDFFF) {
                            val cp = 0x10000 + ((code - 0xD800) shl 10) + (low - 0xDC00)
                            i++
                            b[pos++] = (0xF0 or (cp shr 18)).toByte()
                            b[pos++] = (0x80 or ((cp shr 12) and 0x3F)).toByte()
                            b[pos++] = (0x80 or ((cp shr 6) and 0x3F)).toByte()
                            b[pos++] = (0x80 or (cp and 0x3F)).toByte()
                        } else {
                            b[pos++] = '?'.code.toByte()
                        }
                    } else {
                        b[pos++] = '?'.code.toByte()
                    }
                } else if (code in 0xDC00..0xDFFF) {
                    // Surrogado bajo sin pareja: el encoder UTF-8 de Java emite '?'.
                    b[pos++] = '?'.code.toByte()
                } else {
                    b[pos++] = (0xE0 or (code shr 12)).toByte()
                    b[pos++] = (0x80 or ((code shr 6) and 0x3F)).toByte()
                    b[pos++] = (0x80 or (code and 0x3F)).toByte()
                }
                i++
            }
            out.writeInt(pos)
            out.write(b, 0, pos)
        }
    }

    private class Reader(private val input: DataInputStream) {
        // Buffer reutilizable para leer los bytes de cada cadena (evita ByteArray por campo).
        private var buf = ByteArray(256)

        fun read(): CachedSection? {
            if (input.readInt() != MAGIC) return null
            if (input.readInt() != VERSION) return null
            val sourceId = readString()
            val kindName = readString()
            val kind = KINDS_BY_NAME[kindName] ?: return null
            val fingerprint = readString()
            val savedAt = input.readLong()
            val count = input.readInt()
            if (count < 0 || count > MAX_CHANNELS) return null
            // Pool local a esta lectura: reutiliza la misma instancia String para campos repetitivos
            // (sourceId, group, tvgId, seriesId/Name, rating, year, duration, vacios, etc.).
            val pool = HashMap<String, String>(POOL_INITIAL_CAPACITY)
            val channels = ArrayList<Channel>(count.coerceAtMost(ARRAY_PREALLOC_LIMIT))
            for (i in 0 until count) {
                val id = readString()
                val source = readPooled(pool)
                val name = readString()
                val url = readString()
                val logo = readString()
                val group = readPooled(pool)
                val tvgId = readPooled(pool)
                val channelKindName = readPooled(pool)
                val channelKind = KINDS_BY_NAME[channelKindName] ?: MediaKind.LIVE
                val streamId = readString()
                val seriesId = readPooled(pool)
                val seriesName = readPooled(pool)
                val season = input.readInt()
                val episode = input.readInt()
                val rating = readPooled(pool)
                val plot = readString()
                val year = readPooled(pool)
                val duration = readPooled(pool)
                val headerCount = input.readInt()
                if (headerCount < 0 || headerCount > MAX_HEADERS) throw IOException("Cabeceras inválidas")
                val headers = if (headerCount == 0) {
                    emptyMap()
                } else {
                    val map = LinkedHashMap<String, String>(headerCount)
                    for (h in 0 until headerCount) {
                        val key = readString()
                        val value = readString()
                        map[key] = value
                    }
                    map
                }
                channels.add(
                    Channel(
                        id = id,
                        sourceId = source,
                        name = name,
                        url = url,
                        logo = logo,
                        group = group,
                        tvgId = tvgId,
                        kind = channelKind,
                        streamId = streamId,
                        seriesId = seriesId,
                        seriesName = seriesName,
                        season = season,
                        episode = episode,
                        rating = rating,
                        plot = plot,
                        year = year,
                        duration = duration,
                        headers = headers
                    )
                )
            }
            return CachedSection(sourceId, kind, fingerprint, savedAt, channels)
        }

        private fun readString(): String {
            val len = input.readInt()
            if (len < 0 || len > MAX_STRING_BYTES) throw IOException("Cadena inválida: $len")
            if (len == 0) return ""
            if (len > buf.size) {
                var size = buf.size
                while (size < len) size = size shl 1
                buf = ByteArray(size)
            }
            input.readFully(buf, 0, len)
            return String(buf, 0, len, Charsets.UTF_8)
        }

        /** Lee un string y lo deduplica contra el pool local si es lo bastante corto (campos repetitivos). */
        private fun readPooled(pool: HashMap<String, String>): String {
            val s = readString()
            if (s.isEmpty()) return ""
            if (s.length <= MAX_POOLED_CHARS) return pool.getOrPut(s) { s }
            return s
        }
    }
}

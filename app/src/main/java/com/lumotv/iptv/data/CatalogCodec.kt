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

    fun write(out: OutputStream, section: CachedSection) {
        val dos = DataOutputStream(BufferedOutputStream(out, BUFFER_SIZE))
        dos.writeInt(MAGIC)
        dos.writeInt(VERSION)
        writeString(dos, section.sourceId)
        writeString(dos, section.kind.name)
        writeString(dos, section.fingerprint)
        dos.writeLong(section.savedAt)
        val channels = section.channels
        dos.writeInt(channels.size)
        for (c in channels) {
            writeString(dos, c.id)
            writeString(dos, c.sourceId)
            writeString(dos, c.name)
            writeString(dos, c.url)
            writeString(dos, c.logo)
            writeString(dos, c.group)
            writeString(dos, c.tvgId)
            writeString(dos, c.kind.name)
            writeString(dos, c.streamId)
            writeString(dos, c.seriesId)
            writeString(dos, c.seriesName)
            dos.writeInt(c.season)
            dos.writeInt(c.episode)
            writeString(dos, c.rating)
            writeString(dos, c.plot)
            writeString(dos, c.year)
            writeString(dos, c.duration)
            val headers = c.headers
            dos.writeInt(headers.size)
            for ((key, value) in headers) {
                writeString(dos, key)
                writeString(dos, value)
            }
        }
        dos.flush()
    }

    /** Devuelve null si el archivo está corrupto, truncado o no tiene el magic/versión esperados. */
    fun read(input: InputStream): CachedSection? {
        return try {
            val dis = DataInputStream(BufferedInputStream(input, BUFFER_SIZE))
            if (dis.readInt() != MAGIC) return null
            if (dis.readInt() != VERSION) return null
            val sourceId = readString(dis)
            val kindName = readString(dis)
            val kind = MediaKind.values().firstOrNull { it.name == kindName } ?: return null
            val fingerprint = readString(dis)
            val savedAt = dis.readLong()
            val count = dis.readInt()
            if (count < 0 || count > MAX_CHANNELS) return null
            // Pool local a esta lectura: reutiliza la misma instancia String para campos repetitivos
            // (sourceId, group, tvgId, seriesId/Name, rating, year, duration, vacios, etc.).
            val pool = HashMap<String, String>()
            val channels = ArrayList<Channel>(count.coerceAtMost(ARRAY_PREALLOC_LIMIT))
            for (i in 0 until count) {
                val id = readString(dis)
                val source = readPooled(dis, pool)
                val name = readString(dis)
                val url = readString(dis)
                val logo = readString(dis)
                val group = readPooled(dis, pool)
                val tvgId = readPooled(dis, pool)
                val channelKindName = readPooled(dis, pool)
                val channelKind = MediaKind.values().firstOrNull { it.name == channelKindName } ?: MediaKind.LIVE
                val streamId = readString(dis)
                val seriesId = readPooled(dis, pool)
                val seriesName = readPooled(dis, pool)
                val season = dis.readInt()
                val episode = dis.readInt()
                val rating = readPooled(dis, pool)
                val plot = readString(dis)
                val year = readPooled(dis, pool)
                val duration = readPooled(dis, pool)
                val headerCount = dis.readInt()
                if (headerCount < 0 || headerCount > MAX_HEADERS) throw IOException("Cabeceras inválidas")
                val headers = if (headerCount == 0) {
                    emptyMap()
                } else {
                    val map = LinkedHashMap<String, String>(headerCount)
                    for (h in 0 until headerCount) {
                        val key = readString(dis)
                        val value = readString(dis)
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
            CachedSection(sourceId, kind, fingerprint, savedAt, channels)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeString(out: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun readString(input: DataInputStream): String {
        val len = input.readInt()
        if (len < 0 || len > MAX_STRING_BYTES) throw IOException("Cadena inválida: $len")
        val bytes = ByteArray(len)
        input.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    /** Lee un string y lo deduplica contra el pool local si es lo bastante corto (campos repetitivos). */
    private fun readPooled(input: DataInputStream, pool: HashMap<String, String>): String {
        val s = readString(input)
        if (s.isEmpty()) return ""
        if (s.length <= MAX_POOLED_CHARS) return pool.getOrPut(s) { s }
        return s
    }
}

package com.lumotv.iptv.data

import android.content.Context
import android.content.SharedPreferences
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.data.model.PlaylistSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/** Persistencia local: fuentes, favoritos, recientes, progreso, tema y caché binaria por sección. */
class PlaylistStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("lumo_prefs", Context.MODE_PRIVATE)

    fun loadSources(): List<PlaylistSource> {
        val raw = prefs.getString(KEY_SOURCES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { PlaylistSource.fromJson(it) } }
        }.getOrDefault(emptyList())
    }

    fun saveSources(sources: List<PlaylistSource>) {
        val arr = JSONArray()
        sources.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_SOURCES, arr.toString()).apply()
    }

    fun loadActiveSourceId(): String? = prefs.getString(KEY_ACTIVE, null)

    fun saveActiveSourceId(id: String?) {
        prefs.edit().apply {
            if (id == null) remove(KEY_ACTIVE) else putString(KEY_ACTIVE, id)
        }.apply()
    }

    fun loadFavorites(): Set<String> = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun saveFavorites(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITES, ids).apply()
    }

    fun loadRecents(): List<Channel> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { Channel.fromJson(it) } }
        }.getOrDefault(emptyList())
    }

    fun saveRecents(list: List<Channel>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_RECENTS, arr.toString()).apply()
    }

    // ---------------------------------------------------------------- caché binaria por sección

    fun saveSection(section: CachedSection) {
        val target = sectionFile(section.sourceId, section.kind)
        val tmp = File(target.parentFile, target.name + ".tmp")
        runCatching {
            target.parentFile?.mkdirs()
            FileOutputStream(tmp).use { out -> CatalogCodec.write(out, section) }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }.onFailure {
            runCatching { tmp.delete() }
        }
    }

    fun loadSection(sourceId: String, kind: MediaKind): CachedSection? {
        val f = sectionFile(sourceId, kind)
        if (!f.exists()) return null
        return runCatching {
            f.inputStream().use { input -> CatalogCodec.read(input) }
        }.getOrNull()?.takeIf { it.sourceId == sourceId && it.kind == kind }
    }

    fun loadSections(sourceId: String): Map<MediaKind, CachedSection> {
        val out = LinkedHashMap<MediaKind, CachedSection>()
        for (kind in SECTION_KINDS) {
            loadSection(sourceId, kind)?.let { out[kind] = it }
        }
        // Limpia la caché JSON legacy de v1.1.0 si quedó en disco.
        runCatching {
            val dir = appContext.filesDir
            File(dir, "catalog_$sourceId.json").delete()
            File(dir, "catalog_$sourceId.json.tmp").delete()
        }
        return out
    }

    fun deleteCache(sourceId: String) {
        val dir = appContext.filesDir
        for (kind in MediaKind.values()) {
            val name = sectionName(sourceId, kind)
            File(dir, name).delete()
            File(dir, "$name.tmp").delete()
        }
        File(dir, "catalog_$sourceId.json").delete()
        File(dir, "catalog_$sourceId.json.tmp").delete()
    }

    // ---------------------------------------------------------------- progreso de reproducción

    fun loadProgress(): Map<String, PlaybackProgress> {
        val raw = prefs.getString(KEY_PROGRESS, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val out = LinkedHashMap<String, PlaybackProgress>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val progress = root.optJSONObject(id)?.let { PlaybackProgress.fromJson(it) } ?: continue
                out[id] = progress
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveProgress(map: Map<String, PlaybackProgress>) {
        val root = JSONObject()
        map.forEach { (id, progress) -> root.put(id, progress.toJson()) }
        prefs.edit().putString(KEY_PROGRESS, root.toString()).apply()
    }

    // ---------------------------------------------------------------- tema

    fun loadPaletteId(): String =
        prefs.getString(KEY_PALETTE, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_PALETTE

    fun savePaletteId(id: String) {
        prefs.edit().putString(KEY_PALETTE, id).apply()
    }

    fun importedFile(name: String): File = File(File(appContext.filesDir, "imported").apply { mkdirs() }, name)

    private fun sectionFile(sourceId: String, kind: MediaKind): File =
        File(appContext.filesDir, sectionName(sourceId, kind))

    companion object {
        private const val KEY_SOURCES = "sources"
        private const val KEY_ACTIVE = "active_source"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_RECENTS = "recents"
        private const val KEY_PROGRESS = "playback_progress"
        private const val KEY_PALETTE = "theme_palette"
        private const val DEFAULT_PALETTE = "menta"
        private val SECTION_KINDS = listOf(MediaKind.LIVE, MediaKind.MOVIE, MediaKind.SERIES)

        private fun sectionName(sourceId: String, kind: MediaKind): String =
            "catalog_${sourceId}_${kind.name.lowercase(Locale.ROOT)}.bin"
    }
}

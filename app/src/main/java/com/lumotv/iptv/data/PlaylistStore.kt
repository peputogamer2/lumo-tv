package com.lumotv.iptv.data

import android.content.Context
import android.content.SharedPreferences
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.PlaylistSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CachedCatalog(
    val sourceId: String,
    val fingerprint: String,
    val savedAt: Long,
    val channels: List<Channel>
)

/** Persistencia local: fuentes, favoritos, recientes y caché del catálogo en archivos JSON. */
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

    fun saveCache(cache: CachedCatalog) {
        runCatching {
            val arr = JSONArray()
            cache.channels.forEach { arr.put(it.toJson()) }
            val root = JSONObject()
                .put("fingerprint", cache.fingerprint)
                .put("savedAt", cache.savedAt)
                .put("channels", arr)
            val target = File(appContext.filesDir, "catalog_${cache.sourceId}.json")
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(target)) {
                target.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    fun loadCache(sourceId: String): CachedCatalog? {
        val f = File(appContext.filesDir, "catalog_$sourceId.json")
        if (!f.exists()) return null
        return runCatching {
            val root = JSONObject(f.readText())
            val arr = root.optJSONArray("channels") ?: JSONArray()
            val list = ArrayList<Channel>(arr.length())
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { list.add(Channel.fromJson(it)) }
            CachedCatalog(sourceId, root.optString("fingerprint"), root.optLong("savedAt"), list)
        }.getOrNull()
    }

    fun deleteCache(sourceId: String) {
        File(appContext.filesDir, "catalog_$sourceId.json").delete()
    }

    fun importedFile(name: String): File = File(File(appContext.filesDir, "imported").apply { mkdirs() }, name)

    companion object {
        private const val KEY_SOURCES = "sources"
        private const val KEY_ACTIVE = "active_source"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_RECENTS = "recents"
    }
}
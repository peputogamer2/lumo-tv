package com.lumotv.iptv.data

import android.content.Context
import com.lumotv.iptv.data.model.ClockSettings
import com.lumotv.iptv.data.model.SeekSettings
import com.lumotv.iptv.data.model.SubtitleStyle
import com.lumotv.iptv.data.model.TrackMemory
import com.lumotv.iptv.data.model.TrackMemoryRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Preferencias de visualización persistentes: estilo de subtítulos, reloj en pantalla y
 * pistas de audio/subtítulos elegidas por película o serie (hasta [MAX_TRACK_MEMORY] títulos).
 */
class ViewerSettings(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("lonco_viewer", Context.MODE_PRIVATE)

    private val _subtitleStyle = MutableStateFlow(SubtitleStyle.decode(prefs.getString(KEY_SUB_STYLE, null)))
    val subtitleStyle: StateFlow<SubtitleStyle> = _subtitleStyle.asStateFlow()

    private val _clock = MutableStateFlow(ClockSettings.decode(prefs.getString(KEY_CLOCK, null)))
    val clock: StateFlow<ClockSettings> = _clock.asStateFlow()

    private val _seek = MutableStateFlow(SeekSettings.decode(prefs.getString(KEY_SEEK, null)))
    val seek: StateFlow<SeekSettings> = _seek.asStateFlow()

    private val trackMemory: LinkedHashMap<String, TrackMemory> by lazy {
        runCatching { TrackMemoryRules.decode(prefs.getString(KEY_TRACKS, null)) }.getOrDefault(LinkedHashMap())
    }

    fun setSubtitleStyle(style: SubtitleStyle) {
        val clean = style.normalized()
        if (clean == _subtitleStyle.value) return
        _subtitleStyle.value = clean
        prefs.edit().putString(KEY_SUB_STYLE, clean.encode()).apply()
    }

    fun setClock(settings: ClockSettings) {
        if (settings == _clock.value) return
        _clock.value = settings
        prefs.edit().putString(KEY_CLOCK, settings.encode()).apply()
    }

    fun setSeek(settings: SeekSettings) {
        if (settings == _seek.value) return
        _seek.value = settings
        prefs.edit().putString(KEY_SEEK, settings.encode()).apply()
    }

    /** Vuelve todo a los valores de fábrica, incluidas las pistas recordadas por título. */
    @Synchronized
    fun resetAll() {
        _subtitleStyle.value = SubtitleStyle()
        _clock.value = ClockSettings()
        _seek.value = SeekSettings()
        trackMemory.clear()
        prefs.edit().clear().apply()
    }

    @Synchronized
    fun tracksFor(key: String): TrackMemory? = trackMemory[key]

    @Synchronized
    fun updateTracks(key: String, change: (TrackMemory) -> TrackMemory) {
        val next = change(trackMemory[key] ?: TrackMemory())
        trackMemory.remove(key)
        if (!next.isEmpty) trackMemory[key] = next
        while (trackMemory.size > MAX_TRACK_MEMORY) {
            trackMemory.remove(trackMemory.keys.first())
        }
        prefs.edit().putString(KEY_TRACKS, TrackMemoryRules.encode(trackMemory)).apply()
    }

    private companion object {
        const val KEY_SUB_STYLE = "subtitle_style"
        const val KEY_CLOCK = "clock"
        const val KEY_TRACKS = "track_memory"
        const val KEY_SEEK = "seek"
        const val MAX_TRACK_MEMORY = 400
    }
}

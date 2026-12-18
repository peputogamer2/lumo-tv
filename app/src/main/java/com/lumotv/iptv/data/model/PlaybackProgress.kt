package com.lumotv.iptv.data.model

import org.json.JSONObject

/**
 * Progreso de reproducción de una película o episodio, persistido localmente.
 */
data class PlaybackProgress(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val fraction: Float
        get() = if (durationMs <= 0L) 0f else (positionMs.toDouble() / durationMs.toDouble()).toFloat().coerceIn(0f, 1f)

    val canResume: Boolean
        get() = durationMs > 0L && positionMs >= MIN_RESUME_MS && positionMs < durationMs - END_MARGIN_MS

    fun toJson(): JSONObject = JSONObject()
        .put("positionMs", positionMs)
        .put("durationMs", durationMs)
        .put("updatedAt", updatedAt)

    companion object {
        const val MIN_RESUME_MS = 15_000L
        const val END_MARGIN_MS = 20_000L

        fun fromJson(o: JSONObject): PlaybackProgress? {
            if (!o.has("positionMs") || !o.has("durationMs")) return null
            val position = o.optLong("positionMs", -1L)
            val duration = o.optLong("durationMs", 0L)
            if (position < 0L || duration <= 0L) return null
            val updated = o.optLong("updatedAt", 0L).takeIf { it > 0L } ?: System.currentTimeMillis()
            return PlaybackProgress(
                positionMs = position.coerceAtMost(duration),
                durationMs = duration,
                updatedAt = updated
            )
        }
    }
}

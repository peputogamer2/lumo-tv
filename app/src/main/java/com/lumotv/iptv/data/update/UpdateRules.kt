package com.lumotv.iptv.data.update

/** Reglas puras (testeables en JVM) usadas por [UpdateManager]. */
object UpdateRules {
    /** Tamaño máximo aceptado para el APK de una actualización (200 MB). */
    const val MAX_APK_BYTES = 200L * 1024 * 1024

    /** true si la URL es HTTPS; el APK nunca debe descargarse por HTTP. */
    fun isSecureUrl(url: String): Boolean =
        url.trim().startsWith("https://", ignoreCase = true)

    /** true si un tamaño conocido (bytes) excede el máximo permitido. Valores <= 0 = desconocido. */
    fun exceedsMaxApkSize(bytes: Long): Boolean = bytes > MAX_APK_BYTES

    /** Mensaje legible para una respuesta HTTP no exitosa de la API de GitHub. */
    fun githubHttpError(code: Int, rateLimitRemaining: String? = null, retryAfter: String? = null): String =
        when (code) {
            403, 429 -> {
                val secs = retryAfter?.trim()?.toLongOrNull()
                val base = "GitHub limitó temporalmente las consultas; intenta más tarde"
                if (secs != null && secs > 0) "$base (reintenta en $secs s)" else base
            }
            else -> "GitHub respondió HTTP $code"
        }
}

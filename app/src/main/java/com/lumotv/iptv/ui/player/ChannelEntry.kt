package com.lumotv.iptv.ui.player

/**
 * Helper puro (sin dependencias de Android) para el zap directo por número de canal.
 * Acumula dígitos pulsados en el mando y los resuelve contra el tamaño de la cola.
 */
internal object ChannelEntry {
    /** Máximo de dígitos que se acumulan en el buffer de entrada numérica. */
    const val MAX_DIGITS = 5

    /**
     * Añade [digit] al final de [buffer] si es un dígito '0'..'9'.
     * Ignora cualquier otro carácter y limita el resultado a [MAX_DIGITS] caracteres.
     */
    fun append(buffer: String, digit: Char): String {
        if (digit !in '0'..'9') return buffer
        return (buffer + digit).take(MAX_DIGITS)
    }

    /**
     * Resuelve [buffer] como número de canal en el rango 1..[size].
     * Devuelve el índice 0-based correspondiente, o null si el buffer está vacío,
     * no es numérico, está fuera de rango o [size] <= 0.
     */
    fun resolveIndex(buffer: String, size: Int): Int? {
        if (size <= 0 || buffer.isEmpty() || buffer.any { it !in '0'..'9' }) return null
        val number = buffer.toIntOrNull() ?: return null
        if (number !in 1..size) return null
        return number - 1
    }
}

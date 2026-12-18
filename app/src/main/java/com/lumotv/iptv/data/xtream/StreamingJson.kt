package com.lumotv.iptv.data.xtream

import java.io.Reader

/**
 * Parser JSON en streaming para arreglos de nivel superior (por ejemplo las respuestas de
 * Xtream Codes). Lee con un buffer de chars y emite cada objeto como [Map] sin construir
 * arboles JSONArray/JSONObject completos, pensado para listas grandes en TV.
 *
 * Valores anidados (objetos o arreglos dentro de un objeto) se saltan sin guardarse.
 * Si el JSON esta malformado lanza [IllegalArgumentException].
 */
object StreamingJson {

    private const val BUFFER_SIZE = 16 * 1024

    /**
     * Lee un arreglo JSON de nivel superior desde [reader] y llama a [onObject] por cada
     * objeto del arreglo. El [Reader] no se cierra. La basura despues del ']' final se ignora.
     */
    fun forEachObject(reader: Reader, onObject: (Map<String, Any?>) -> Unit) {
        val r = FastCharReader(reader, BUFFER_SIZE)
        r.skipWhitespace()
        if (r.peek() == 0xFEFF) {
            r.read()
            r.skipWhitespace()
        }
        if (r.peek() != '['.code) throw malformed("Se esperaba '[' al inicio del arreglo")
        r.read()
        r.skipWhitespace()

        while (true) {
            val c = r.peek()
            if (c == -1) throw malformed("Arreglo sin cerrar")
            if (c == ']'.code) {
                r.read()
                break
            }
            if (c == '{'.code) {
                onObject(r.readObject())
            } else {
                // Elemento que no es objeto: se omite igual que hacia optJSONObject(i) ?: continue.
                r.skipValue()
            }
            r.skipWhitespace()
            val sep = r.peek()
            if (sep == ','.code) {
                r.read()
                r.skipWhitespace()
            } else if (sep == ']'.code) {
                r.read()
                break
            } else {
                throw malformed("Se esperaba ',' o ']' en el arreglo")
            }
        }
        // Se ignora cualquier cosa despues del arreglo.
    }

    /** Convierte un valor escalar del parser a String, o null si era null/ausente. */
    fun asString(value: Any?): String? = when (value) {
        null -> null
        is String -> value
        is Long -> value.toString()
        is Int -> value.toString()
        is Double -> formatDouble(value)
        is Boolean -> value.toString()
        else -> value.toString()
    }

    /** Igual que [asString] pero devuelve "" cuando el valor es null/ausente. */
    fun asText(value: Any?): String = asString(value) ?: ""

    private fun formatDouble(v: Double): String {
        if (v.isFinite() && v == Math.floor(v) && Math.abs(v) < 1e15) {
            return v.toLong().toString()
        }
        return v.toString()
    }

    private fun malformed(detail: String): IllegalArgumentException =
        IllegalArgumentException("JSON malformado: $detail")

    private fun isWhitespace(c: Int): Boolean =
        c == ' '.code || c == '\n'.code || c == '\r'.code || c == '\t'.code

    private fun isDigit(c: Int): Boolean = c >= '0'.code && c <= '9'.code

    /**
     * Lector con buffer de chars sobre un [Reader]. No lee todo el contenido de golpe.
     */
    private class FastCharReader(private val reader: Reader, capacity: Int) {
        private val buf = CharArray(capacity)
        private var pos = 0
        private var len = 0
        private var eof = false
        // Reutilizado por readNumber para no reconstruir el texto de enteros comunes.
        private val numDigits = CharArray(48)

        fun peek(): Int {
            if (pos >= len) {
                if (eof) return -1
                val n = reader.read(buf)
                if (n <= 0) {
                    eof = true
                    len = 0
                    pos = 0
                    return -1
                }
                pos = 0
                len = n
            }
            return buf[pos].code
        }

        fun read(): Int {
            if (pos < len) return buf[pos++].code
            if (eof) return -1
            val n = reader.read(buf)
            if (n <= 0) {
                eof = true
                len = 0
                pos = 0
                return -1
            }
            pos = 1
            len = n
            return buf[0].code
        }

        fun skipWhitespace() {
            while (true) {
                val c = peek()
                if (c == -1 || !isWhitespace(c)) return
                pos++
            }
        }

        fun readObject(): Map<String, Any?> {
            // Consume '{'
            read()
            val map = HashMap<String, Any?>(24)
            skipWhitespace()
            if (peek() == '}'.code) {
                read()
                return map
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"'.code) throw malformed("Se esperaba una clave string")
                val key = readString()
                skipWhitespace()
                if (peek() != ':'.code) throw malformed("Se esperaba ':' despues de la clave")
                read()
                skipWhitespace()
                val c = peek()
                when {
                    c == '"'.code -> map[key] = readString()
                    c == '{'.code -> skipContainer('{'.code, '}'.code)
                    c == '['.code -> skipContainer('['.code, ']'.code)
                    c == 't'.code -> {
                        readLiteral("true")
                        map[key] = true
                    }
                    c == 'f'.code -> {
                        readLiteral("false")
                        map[key] = false
                    }
                    c == 'n'.code -> {
                        readLiteral("null")
                        map[key] = null
                    }
                    c == '-'.code || isDigit(c) -> map[key] = readNumber()
                    else -> throw malformed("Valor inesperado para la clave '$key'")
                }
                skipWhitespace()
                val sep = peek()
                if (sep == ','.code) {
                    read()
                    skipWhitespace()
                    if (peek() == '}'.code) {
                        read()
                        return map
                    }
                } else if (sep == '}'.code) {
                    read()
                    return map
                } else {
                    throw malformed("Se esperaba ',' o '}' en el objeto")
                }
            }
        }

        private fun readString(): String {
            // Consume '"' inicial
            read()
            // Camino rápido: cadena sin escapes contenida en el buffer actual -> una sola asignación.
            val start = pos
            var i = pos
            while (i < len) {
                val c = buf[i]
                if (c == '"') {
                    pos = i + 1
                    return String(buf, start, i - start)
                }
                if (c == '\\') break
                i++
            }
            pos = i
            val sb = StringBuilder(32)
            if (i > start) sb.append(buf, start, i - start)
            while (true) {
                val c = read()
                if (c == -1) throw malformed("Cadena sin cerrar")
                when (c) {
                    '"'.code -> return sb.toString()
                    '\\'.code -> {
                        val e = read()
                        when (e) {
                            -1 -> throw malformed("Escape sin cerrar")
                            '"'.code -> sb.append('"')
                            '\\'.code -> sb.append('\\')
                            '/'.code -> sb.append('/')
                            'b'.code -> sb.append('\b')
                            'f'.code -> sb.append('\u000C')
                            'n'.code -> sb.append('\n')
                            'r'.code -> sb.append('\r')
                            't'.code -> sb.append('\t')
                            'u'.code -> sb.append(readHex4().toChar())
                            else -> sb.append(e.toChar())
                        }
                    }
                    else -> sb.append(c.toChar())
                }
            }
        }

        private fun readHex4(): Int {
            var v = 0
            repeat(4) {
                val c = read()
                val d = when {
                    c >= '0'.code && c <= '9'.code -> c - '0'.code
                    c >= 'a'.code && c <= 'f'.code -> c - 'a'.code + 10
                    c >= 'A'.code && c <= 'F'.code -> c - 'A'.code + 10
                    else -> throw malformed("Escape \\u invalido")
                }
                v = (v shl 4) or d
            }
            return v
        }

        private fun readNumber(): Any {
            val negative = peek() == '-'.code
            if (negative) read()
            var value = 0L
            var count = 0
            var overflow = false
            var longDigits: StringBuilder? = null
            while (true) {
                val c = peek()
                if (c < '0'.code || c > '9'.code) break
                read()
                val d = c - '0'.code
                if (count < numDigits.size) {
                    numDigits[count] = c.toChar()
                } else {
                    var b = longDigits
                    if (b == null) {
                        b = StringBuilder(count + 8).append(numDigits, 0, numDigits.size)
                        longDigits = b
                    }
                    b.append(c.toChar())
                }
                count++
                if (!overflow) {
                    if (value > (Long.MAX_VALUE - d) / 10L) overflow = true else value = value * 10L + d
                }
            }
            val next = peek()
            if (next != '.'.code && next != 'e'.code && next != 'E'.code) {
                if (count == 0) throw malformed("Numero invalido")
                if (!overflow) return if (negative) -value else value
                // Fuera de rango Long (incluido Long.MIN_VALUE): camino exacto original.
                val text = numberText(negative, numDigits, longDigits, count)
                return text.toLongOrNull() ?: text.toDoubleOrNull() ?: throw malformed("Numero invalido")
            }
            // Decimal o exponente: reconstruye el texto exacto y delega a Double.parseDouble.
            val sb = numberTextBuilder(negative, numDigits, longDigits, count, 24)
            if (next == '.'.code) {
                sb.append(read().toChar())
                var digits = 0
                while (true) {
                    val c = peek()
                    if (c < '0'.code || c > '9'.code) break
                    sb.append(read().toChar())
                    digits++
                }
                if (digits == 0) throw malformed("Numero invalido")
            }
            val ec = peek()
            if (ec == 'e'.code || ec == 'E'.code) {
                sb.append(read().toChar())
                val sign = peek()
                if (sign == '+'.code || sign == '-'.code) sb.append(read().toChar())
                var digits = 0
                while (true) {
                    val c = peek()
                    if (c < '0'.code || c > '9'.code) break
                    sb.append(read().toChar())
                    digits++
                }
                if (digits == 0) throw malformed("Numero invalido")
            }
            return sb.toString().toDoubleOrNull() ?: throw malformed("Numero invalido")
        }

        private fun numberTextBuilder(
            negative: Boolean,
            digits: CharArray,
            longDigits: StringBuilder?,
            count: Int,
            capacity: Int
        ): StringBuilder {
            val sb = StringBuilder(capacity)
            if (negative) sb.append('-')
            if (longDigits != null) sb.append(longDigits) else sb.append(digits, 0, count)
            return sb
        }

        private fun numberText(
            negative: Boolean,
            digits: CharArray,
            longDigits: StringBuilder?,
            count: Int
        ): String {
            val sb = numberTextBuilder(negative, digits, longDigits, count, count + 1)
            return sb.toString()
        }

        private fun readLiteral(word: String) {
            for (i in word.indices) {
                val c = read()
                if (c != word[i].code) throw malformed("Literal invalido, se esperaba '$word'")
            }
        }

        fun skipValue() {
            val c = peek()
            when {
                c == '"'.code -> {
                    read()
                    skipStringBody()
                }
                c == '{'.code -> skipContainer('{'.code, '}'.code)
                c == '['.code -> skipContainer('['.code, ']'.code)
                c == 't'.code -> readLiteral("true")
                c == 'f'.code -> readLiteral("false")
                c == 'n'.code -> readLiteral("null")
                c == '-'.code || isDigit(c) -> readNumber()
                else -> throw malformed("Valor inesperado")
            }
        }

        /** Omite un objeto/arreglo completo, contando profundidad y respetando strings. */
        private fun skipContainer(open: Int, close: Int) {
            if (peek() != open) throw malformed("Se esperaba '${open.toChar()}'")
            read()
            var depth = 1
            while (depth > 0) {
                val c = read()
                if (c == -1) throw malformed("Contenedor sin cerrar")
                when (c) {
                    '"'.code -> skipStringBody()
                    open -> depth++
                    close -> depth--
                }
            }
        }

        private fun skipStringBody() {
            // Se consume el '"' inicial antes de llamar.
            while (true) {
                val c = read()
                if (c == -1) throw malformed("Cadena sin cerrar")
                if (c == '"'.code) return
                if (c == '\\'.code) {
                    val e = read()
                    if (e == -1) throw malformed("Escape sin cerrar")
                    if (e == 'u'.code) readHex4()
                }
            }
        }
    }
}

package com.lumotv.iptv.data.model

import java.util.Locale

// Preferencias de visualización (sin Android, testeables en la JVM): estilo de subtítulos,
// pistas de audio/subtítulos recordadas por película o serie, y reloj en pantalla.

/** Tipografías disponibles para los subtítulos (todas vienen con Android). */
enum class SubtitleFont(val id: String, val label: String) {
    SISTEMA("sistema", "Predeterminada"),
    CONDENSADA("condensada", "Condensada"),
    LIGERA("ligera", "Ligera"),
    SERIF("serif", "Serif (libro)"),
    MONO("mono", "Monoespaciada"),
    MANUSCRITA("manuscrita", "Manuscrita"),
    CURSIVA("cursiva", "Cursiva");

    companion object {
        fun of(id: String?): SubtitleFont = entries.firstOrNull { it.id == id } ?: SISTEMA
    }
}

/** Color con nombre para los selectores (ARGB opaco). */
data class NamedColor(val name: String, val argb: Int)

object SubtitleColors {
    val text = listOf(
        NamedColor("Blanco", 0xFFFFFFFF.toInt()),
        NamedColor("Amarillo", 0xFFFFE14D.toInt()),
        NamedColor("Crema", 0xFFFFF4D6.toInt()),
        NamedColor("Cian", 0xFF5CE1FF.toInt()),
        NamedColor("Verde", 0xFF7CFF8A.toInt()),
        NamedColor("Rosa", 0xFFFF8AD8.toInt()),
        NamedColor("Naranjo", 0xFFFFB04D.toInt()),
        NamedColor("Gris claro", 0xFFD0D4DC.toInt()),
        NamedColor("Negro", 0xFF000000.toInt())
    )
    val dark = listOf(
        NamedColor("Negro", 0xFF000000.toInt()),
        NamedColor("Gris oscuro", 0xFF2A2D34.toInt()),
        NamedColor("Azul noche", 0xFF0E1A33.toInt()),
        NamedColor("Café", 0xFF3A2414.toInt()),
        NamedColor("Blanco", 0xFFFFFFFF.toInt()),
        NamedColor("Amarillo", 0xFFFFE14D.toInt()),
        NamedColor("Rojo", 0xFFB3261E.toInt()),
        NamedColor("Azul", 0xFF1E4FB3.toInt())
    )

    fun nameOf(argb: Int, list: List<NamedColor>): String =
        list.firstOrNull { it.argb == argb }?.name ?: "Personalizado"

    /** Siguiente color de la lista (dir = +1/-1), circular. */
    fun step(argb: Int, list: List<NamedColor>, dir: Int): Int {
        val i = list.indexOfFirst { it.argb == argb }
        val next = if (i < 0) 0 else Math.floorMod(i + dir, list.size)
        return list[next].argb
    }
}

/**
 * Estilo de los subtítulos. Posiciones en % de la pantalla, tamaño en % del tamaño base.
 * Se guarda como texto "clave=valor;…" (formato propio, tolerante a claves desconocidas).
 */
data class SubtitleStyle(
    val sizePct: Int = 100,
    val bottomPct: Int = 8,
    val offsetXPct: Int = 0,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val bold: Boolean = false,
    val font: SubtitleFont = SubtitleFont.SISTEMA,
    val background: Boolean = false,
    val bgColor: Int = 0xFF000000.toInt(),
    val bgOpacity: Int = 60,
    val borderWidth: Int = 3,
    val borderColor: Int = 0xFF000000.toInt(),
    val shadow: Boolean = true
) {
    fun normalized(): SubtitleStyle = copy(
        sizePct = sizePct.coerceIn(SIZE_MIN, SIZE_MAX),
        bottomPct = bottomPct.coerceIn(BOTTOM_MIN, BOTTOM_MAX),
        offsetXPct = offsetXPct.coerceIn(-OFFSET_MAX, OFFSET_MAX),
        bgOpacity = bgOpacity.coerceIn(0, 100),
        borderWidth = borderWidth.coerceIn(0, BORDER_MAX)
    )

    fun encode(): String = buildString {
        append("v=1")
        append(";size=").append(sizePct)
        append(";bottom=").append(bottomPct)
        append(";x=").append(offsetXPct)
        append(";color=").append(hex(textColor))
        append(";bold=").append(if (bold) 1 else 0)
        append(";font=").append(font.id)
        append(";bg=").append(if (background) 1 else 0)
        append(";bgColor=").append(hex(bgColor))
        append(";bgAlpha=").append(bgOpacity)
        append(";border=").append(borderWidth)
        append(";borderColor=").append(hex(borderColor))
        append(";shadow=").append(if (shadow) 1 else 0)
    }

    companion object {
        const val SIZE_MIN = 50
        const val SIZE_MAX = 250
        const val BOTTOM_MIN = 0
        const val BOTTOM_MAX = 80
        const val OFFSET_MAX = 40
        const val BORDER_MAX = 10

        private fun hex(argb: Int): String = String.format(Locale.ROOT, "%08X", argb)

        fun decode(raw: String?): SubtitleStyle {
            if (raw.isNullOrBlank()) return SubtitleStyle()
            val map = raw.split(';').mapNotNull { part ->
                val eq = part.indexOf('=')
                if (eq <= 0) null else part.substring(0, eq).trim() to part.substring(eq + 1).trim()
            }.toMap()
            val d = SubtitleStyle()
            fun int(k: String, def: Int) = map[k]?.toIntOrNull() ?: def
            fun color(k: String, def: Int) = map[k]?.toLongOrNull(16)?.toInt() ?: def
            fun bool(k: String, def: Boolean) = map[k]?.let { it == "1" || it.equals("true", true) } ?: def
            return SubtitleStyle(
                sizePct = int("size", d.sizePct),
                bottomPct = int("bottom", d.bottomPct),
                offsetXPct = int("x", d.offsetXPct),
                textColor = color("color", d.textColor),
                bold = bool("bold", d.bold),
                font = SubtitleFont.of(map["font"]),
                background = bool("bg", d.background),
                bgColor = color("bgColor", d.bgColor),
                bgOpacity = int("bgAlpha", d.bgOpacity),
                borderWidth = int("border", d.borderWidth),
                borderColor = color("borderColor", d.borderColor),
                shadow = bool("shadow", d.shadow)
            ).normalized()
        }
    }
}

/** Pista elegida por el usuario, identificada de forma que sirva en otros episodios. */
data class TrackPick(val language: String, val label: String, val ordinal: Int)

/** Lo que se recuerda para una película o serie completa. */
data class TrackMemory(
    val audio: TrackPick? = null,
    val text: TrackPick? = null,
    val textOff: Boolean = false
) {
    val isEmpty: Boolean get() = audio == null && text == null && !textOff
}

/** Candidata para buscar la pista recordada en el contenido actual. */
data class TrackCandidate(val language: String, val label: String)

object TrackMemoryRules {
    /** Película: su propio id. Episodio: la serie completa (vale para todos sus capítulos). En vivo: no se recuerda. */
    fun keyFor(kind: MediaKind, sourceId: String, id: String, seriesId: String, seriesName: String): String? = when (kind) {
        MediaKind.MOVIE -> "m|$sourceId|$id"
        MediaKind.EPISODE -> when {
            seriesId.isNotBlank() -> "s|$sourceId|$seriesId"
            seriesName.isNotBlank() -> "s|$sourceId|n:${seriesName.trim().lowercase(Locale.ROOT)}"
            else -> "m|$sourceId|$id"
        }
        else -> null
    }

    private fun baseLang(code: String): String =
        code.trim().lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')

    private val iso3to1 = mapOf(
        "spa" to "es", "eng" to "en", "por" to "pt", "fra" to "fr", "fre" to "fr", "deu" to "de",
        "ger" to "de", "ita" to "it", "jpn" to "ja", "zho" to "zh", "chi" to "zh", "kor" to "ko",
        "rus" to "ru", "ara" to "ar", "nld" to "nl", "dut" to "nl", "pol" to "pl", "tur" to "tr"
    )

    private fun langKey(code: String): String {
        val b = baseLang(code)
        if (b.isEmpty() || b == "und" || b == "unknown" || b == "zxx" || b == "mul") return ""
        return iso3to1[b] ?: b
    }

    private fun isForced(label: String): Boolean =
        label.contains("forced", ignoreCase = true) || label.contains("forzad", ignoreCase = true)

    /**
     * Busca en [candidates] la pista que corresponde a [pick]: primero idioma + nombre
     * iguales, luego mismo idioma (respetando si es "forzados"), y si el contenido no
     * informa idiomas, la misma posición. Devuelve null si no hay una equivalente.
     */
    fun match(pick: TrackPick, candidates: List<TrackCandidate>): Int? {
        if (candidates.isEmpty()) return null
        val lang = langKey(pick.language)
        val label = pick.label.trim()
        candidates.indexOfFirst {
            langKey(it.language) == lang && it.label.trim().equals(label, ignoreCase = true) && label.isNotEmpty()
        }.takeIf { it >= 0 }?.let { return it }
        if (lang.isNotEmpty()) {
            val sameLang = candidates.indices.filter { langKey(candidates[it].language) == lang }
            if (sameLang.isNotEmpty()) {
                val forced = isForced(label)
                return sameLang.firstOrNull { isForced(candidates[it].label) == forced } ?: sameLang.first()
            }
            return null
        }
        if (label.isNotEmpty()) {
            candidates.indexOfFirst { it.label.trim().equals(label, ignoreCase = true) }
                .takeIf { it >= 0 }?.let { return it }
        }
        val noLanguages = candidates.all { langKey(it.language).isEmpty() }
        return if (noLanguages && pick.ordinal in candidates.indices) pick.ordinal else null
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    /** Una línea por título: clave, audio (idioma, nombre, posición), texto (ídem), apagados. */
    fun encode(map: Map<String, TrackMemory>): String = buildString {
        for ((key, m) in map) {
            if (m.isEmpty) continue
            append(clean(key)).append('\t')
            append(clean(m.audio?.language.orEmpty())).append('\t')
            append(clean(m.audio?.label.orEmpty())).append('\t')
            append(m.audio?.ordinal ?: -1).append('\t')
            append(clean(m.text?.language.orEmpty())).append('\t')
            append(clean(m.text?.label.orEmpty())).append('\t')
            append(m.text?.ordinal ?: -1).append('\t')
            append(if (m.textOff) 1 else 0).append('\n')
        }
    }

    fun decode(raw: String?): LinkedHashMap<String, TrackMemory> {
        val out = LinkedHashMap<String, TrackMemory>()
        if (raw.isNullOrEmpty()) return out
        for (line in raw.split('\n')) {
            val p = line.split('\t')
            if (p.size < 8 || p[0].isBlank()) continue
            val aOrd = p[3].toIntOrNull() ?: -1
            val tOrd = p[6].toIntOrNull() ?: -1
            val audio = if (aOrd >= 0) TrackPick(p[1], p[2], aOrd) else null
            val text = if (tOrd >= 0) TrackPick(p[4], p[5], tOrd) else null
            val m = TrackMemory(audio, text, p[7] == "1")
            if (!m.isEmpty) out[p[0]] = m
        }
        return out
    }
}

enum class ClockMode(val id: String, val label: String) {
    OFF("off", "Desactivado"),
    NO_SIDEBAR("nosidebar", "Solo sin barra lateral"),
    ALWAYS("always", "Siempre");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class ClockCorner(val id: String, val label: String) {
    TOP_RIGHT("tr", "Arriba a la derecha"),
    TOP_LEFT("tl", "Arriba a la izquierda"),
    BOTTOM_RIGHT("br", "Abajo a la derecha"),
    BOTTOM_LEFT("bl", "Abajo a la izquierda");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: TOP_RIGHT
    }
}

enum class ClockSize(val id: String, val label: String) {
    SMALL("s", "Pequeño"),
    MEDIUM("m", "Mediano"),
    LARGE("l", "Grande");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

/** Reloj discreto en una esquina de la interfaz. */
data class ClockSettings(
    val mode: ClockMode = ClockMode.OFF,
    val corner: ClockCorner = ClockCorner.TOP_RIGHT,
    val size: ClockSize = ClockSize.MEDIUM,
    val showDate: Boolean = false,
    val use24h: Boolean = false
) {
    fun encode(): String = "mode=${mode.id};corner=${corner.id};size=${size.id};date=${if (showDate) 1 else 0};fmt=${if (use24h) 24 else 12}"

    companion object {
        fun decode(raw: String?): ClockSettings {
            if (raw.isNullOrBlank()) return ClockSettings()
            val map = raw.split(';').mapNotNull { part ->
                val eq = part.indexOf('=')
                if (eq <= 0) null else part.substring(0, eq) to part.substring(eq + 1)
            }.toMap()
            return ClockSettings(
                mode = ClockMode.of(map["mode"]),
                corner = ClockCorner.of(map["corner"]),
                size = ClockSize.of(map["size"]),
                showDate = map["date"] == "1",
                // "fmt" reemplaza al "h24" de 1.5.0: así todos pasan a 12 h con AM/PM al actualizar.
                use24h = map["fmt"] == "24"
            )
        }
    }
}

/**
 * Adelantar/retroceder en películas y series: cuánto salta cada pulsación de ◀ ▶ y si al
 * mantener apretado el salto crece (más rápido cuanto más tiempo se mantiene).
 */
data class SeekSettings(
    val stepSec: Int = DEFAULT_STEP,
    val accelerate: Boolean = true,
    /**
     * Salto máximo por paso al mantener apretado, en segundos. 0 = como siempre (×12 del salto,
     * hasta 10 min); [DOUBLE] = el doble (×24, hasta 20 min); otro valor = ese tope.
     */
    val maxStepSec: Int = 0,
    /** Rapidez para llegar al máximo, en % del tiempo normal (100 = como siempre; 200 = el doble de lento). */
    val rampPct: Int = 100
) {
    fun encode(): String =
        "step=$stepSec;accel=${if (accelerate) 1 else 0};max=$maxStepSec;ramp=$rampPct"

    /** Paso "efectivo" según la rapidez elegida (con 200 % se avanza la mitad de rápido). */
    private fun effectiveTick(tick: Int): Int = (tick * 100L / rampPct.coerceAtLeast(1)).toInt()

    /** Tope real por paso según [maxStepSec]. */
    val capSec: Int
        get() = when {
            maxStepSec == DOUBLE -> (stepSec * 24).coerceAtMost(1200).coerceAtLeast(stepSec)
            // Un tope fijo nunca supera lo que la curva alcanza (×24, hasta 20 min).
            maxStepSec > 0 -> minOf(maxOf(stepSec, maxStepSec), (stepSec * 24).coerceAtMost(1200)).coerceAtLeast(stepSec)
            else -> minOf(stepSec * 12, maxOf(stepSec, 600))
        }

    /**
     * Tamaño del salto (en segundos) para el paso número [tick] mientras se mantiene apretado.
     * Hasta ×12 (el máximo de antes) la curva es la misma de siempre; después sigue creciendo
     * por etapas hasta ×24, siempre limitado por [capSec].
     */
    fun holdStepSec(tick: Int): Int {
        if (!accelerate) return stepSec
        val t = effectiveTick(tick)
        val mult = when {
            t < 3 -> 1.0
            t < 6 -> 1.5
            t < 10 -> 2.0
            t < 15 -> 3.0
            t < 21 -> 4.5
            t < 28 -> 6.0
            t < 37 -> 9.0
            t < 50 -> 12.0
            t < 65 -> 16.0
            t < 80 -> 20.0
            else -> 24.0
        }
        return (stepSec * mult).toInt().coerceIn(1, capSec)
    }

    /** Pausa entre pasos al mantener apretado (se acorta con el tiempo, como siempre). */
    fun holdDelayMs(tick: Int): Long {
        if (!accelerate) return 200L
        return (170L - effectiveTick(tick) * 3L).coerceAtLeast(70L)
    }

    /** Segundos aproximados que hay que mantener apretado para llegar al salto máximo. */
    fun secondsToMax(): Int {
        if (!accelerate) return 0
        var ms = HOLD_START_MS
        var tick = 0
        while (holdStepSec(tick) < capSec && tick < 5000) {
            tick += 1
            ms += holdDelayMs(tick)
        }
        return ((ms + 500) / 1000).toInt()
    }

    companion object {
        const val DEFAULT_STEP = 10
        const val HOLD_START_MS = 450L
        val STEPS = listOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 300)
        /** "El doble" del máximo de siempre (×24). */
        const val DOUBLE = -1
        /** Máximos elegibles: 0 = como siempre (por defecto), luego topes fijos y al final el doble. */
        val MAX_STEPS = listOf(0, 30, 45, 60, 90, 120, 180, 240, 300, 600, 900, 1200, DOUBLE)
        val RAMPS = listOf(50, 75, 100, 150, 200, 300)

        fun label(sec: Int): String = when {
            sec < 60 -> "$sec s"
            sec % 60 == 0 -> "${sec / 60} min"
            else -> "${sec / 60} min ${sec % 60} s"
        }

        fun rampLabel(pct: Int): String = when (pct) {
            50 -> "Muy rápido"
            75 -> "Rápido"
            100 -> "Normal"
            150 -> "Tranquilo"
            200 -> "Lento"
            300 -> "Muy lento"
            else -> "$pct %"
        }

        /** Siguiente salto de la lista (dir = +1/-1), sin dar la vuelta. */
        fun stepAfter(current: Int, dir: Int): Int {
            val i = STEPS.indexOfFirst { it >= current }.let { if (it < 0) STEPS.lastIndex else it }
            val exact = STEPS.getOrNull(i) == current
            val next = when {
                dir > 0 -> if (exact) i + 1 else i
                else -> i - 1
            }
            return STEPS[next.coerceIn(0, STEPS.lastIndex)]
        }

        /** Siguiente valor de una lista corta (sin dar la vuelta); si no está, parte del primero. */
        fun <T> next(list: List<T>, current: T, dir: Int): T {
            val i = list.indexOf(current).let { if (it < 0) 0 else it }
            return list[(i + dir).coerceIn(0, list.lastIndex)]
        }

        /**
         * Siguiente opción de salto máximo saltándose las que, con este salto, darían el mismo
         * tope real (así cada paso de ◀ ▶ cambia algo de verdad).
         */
        fun nextMax(settings: SeekSettings, dir: Int): Int {
            val i = MAX_STEPS.indexOf(settings.maxStepSec).let { if (it < 0) 0 else it }
            val currentCap = settings.capSec
            var j = i + dir
            while (j in MAX_STEPS.indices) {
                val candidate = MAX_STEPS[j]
                if (settings.copy(maxStepSec = candidate).capSec != currentCap) return candidate
                j += dir
            }
            return settings.maxStepSec
        }

        fun decode(raw: String?): SeekSettings {
            if (raw.isNullOrBlank()) return SeekSettings()
            val map = raw.split(';').mapNotNull { part ->
                val eq = part.indexOf('=')
                if (eq <= 0) null else part.substring(0, eq) to part.substring(eq + 1)
            }.toMap()
            val step = map["step"]?.toIntOrNull()?.coerceIn(STEPS.first(), STEPS.last()) ?: DEFAULT_STEP
            val max = map["max"]?.toIntOrNull()?.takeIf { it in MAX_STEPS } ?: 0
            val ramp = map["ramp"]?.toIntOrNull()?.takeIf { it in RAMPS } ?: 100
            return SeekSettings(step, map["accel"] != "0", max, ramp)
        }
    }
}

/** Avanza al siguiente valor de un enum (circular). */
inline fun <reified T : Enum<T>> T.cycle(dir: Int): T {
    val all = enumValues<T>()
    return all[Math.floorMod(ordinal + dir, all.size)]
}

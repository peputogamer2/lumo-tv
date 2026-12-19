package com.lumotv.iptv.ui.player

import android.graphics.Color as AndroidColor
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.DEFAULT_USER_AGENT
import com.lumotv.iptv.data.model.EpgNowNext
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.ui.Route
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.RemoteImage
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Utilidades del reproductor: formatos de hora, proporciones, pistas de audio/subtítulos, íconos y teclas numéricas.

/** Espera tras soltar ◀ ▶ antes de saltar de verdad (permite sumar varios toques). */
internal const val SEEK_COMMIT_DELAY_MS = 700L
/** Cuánto hay que mantener ◀ ▶ para que empiece la repetición. */
internal const val SEEK_HOLD_START_MS = 450L

internal enum class Overlay { NONE, INFO, CHANNELS, TRACKS, SYNOPSIS, SUBSTYLE }

internal fun alternateLiveUrl(url: String): String? {
    val q = url.indexOf('?')
    val base = if (q >= 0) url.substring(0, q) else url
    val query = if (q >= 0) url.substring(q) else ""
    val lower = base.lowercase(Locale.ROOT)
    return when {
        lower.endsWith(".m3u8") -> base.dropLast(5) + ".ts" + query
        lower.endsWith(".ts") -> base.dropLast(3) + ".m3u8" + query
        else -> null
    }
}

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

internal fun clockText(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

/**
 * Proporciones ofrecidas en el panel de opciones. Las tres primeras delegan en el
 * resizeMode de PlayerView; 16:9 y 4:3 fijan un marco de esa proporción (centrado y con
 * bandas negras si la pantalla no coincide) y estiran el video dentro de él.
 */
@OptIn(UnstableApi::class)
internal enum class AspectPreset(val label: String, val resizeMode: Int, val forcedRatio: Float?) {
    FIT("Ajustar", AspectRatioFrameLayout.RESIZE_MODE_FIT, null),
    FILL("Rellenar", AspectRatioFrameLayout.RESIZE_MODE_FILL, null),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, null),
    RATIO_16_9("16:9", AspectRatioFrameLayout.RESIZE_MODE_FILL, 16f / 9f),
    RATIO_4_3("4:3", AspectRatioFrameLayout.RESIZE_MODE_FILL, 4f / 3f)
}

/** Una pista seleccionable (audio o subtítulos) tomada de Tracks del reproductor. */
internal data class TrackChoice(
    val group: TrackGroup,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean,
    /** Idioma y nombre tal como vienen en el archivo: sirven para reconocer la pista en otro episodio. */
    val language: String = "",
    val rawLabel: String = ""
)

/** Icono de carpeta local (material-icons-core no incluye Folder en este proyecto). */
internal val FolderIcon: ImageVector
    get() = com.lumotv.iptv.ui.components.FolderGlyph

/** Icono local de sliders/opciones (evita repetir el engranaje de Ajustes en el Sidebar). */
internal val SlidersIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Tune",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(3f, 17f); verticalLineToRelative(2f); horizontalLineToRelative(6f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            moveTo(3f, 5f); verticalLineToRelative(2f); horizontalLineToRelative(10f); verticalLineTo(5f); horizontalLineTo(3f); close()
            moveTo(13f, 21f); verticalLineToRelative(-2f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineToRelative(-8f)
            verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); horizontalLineToRelative(2f); close()
            moveTo(7f, 9f); verticalLineToRelative(2f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(4f); verticalLineToRelative(2f)
            horizontalLineToRelative(2f); verticalLineTo(9f); horizontalLineTo(7f); close()
            moveTo(21f, 13f); verticalLineToRelative(-2f); horizontalLineTo(11f); verticalLineToRelative(2f); horizontalLineToRelative(10f); close()
            moveTo(14f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineToRelative(-4f)
            verticalLineTo(3f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); close()
        }
    }.build()
}

/** Crea un icono vectorial 24×24 a partir de un path SVG (material-icons-core no trae Pause/seek). */
private fun mediaGlyph(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = androidx.compose.ui.graphics.vector.addPathNodes(pathData),
        fill = SolidColor(Color.White)
    ).build()

internal val CaptionIcon: ImageVector by lazy {
    mediaGlyph(
        "ClosedCaption",
        "M19,4H5C3.89,4 3,4.9 3,6v12c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM11,11H9.5v-0.5h-2v3h2V13H11v1c0,0.55 -0.45,1 -1,1H7c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h3c0.55,0 1,0.45 1,1v1zM18,11h-1.5v-0.5h-2v3h2V13H18v1c0,0.55 -0.45,1 -1,1h-3c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h3c0.55,0 1,0.45 1,1v1z"
    )
}

internal val PauseIcon: ImageVector by lazy { mediaGlyph("Pause", "M6,19h4V5H6v14zM14,5v14h4V5h-4z") }

private val TrackLanguageNames = mapOf(
    "es" to "Español", "spa" to "Español",
    "en" to "Inglés", "eng" to "Inglés",
    "pt" to "Portugués", "por" to "Portugués",
    "fr" to "Francés", "fra" to "Francés", "fre" to "Francés",
    "de" to "Alemán", "deu" to "Alemán", "ger" to "Alemán",
    "it" to "Italiano", "ita" to "Italiano",
    "ja" to "Japonés", "jpn" to "Japonés",
    "zh" to "Chino", "zho" to "Chino", "chi" to "Chino",
    "ko" to "Coreano", "kor" to "Coreano",
    "ru" to "Ruso", "rus" to "Ruso",
    "ar" to "Árabe", "ara" to "Árabe",
    "hi" to "Hindi", "hin" to "Hindi",
    "tr" to "Turco", "tur" to "Turco",
    "nl" to "Neerlandés", "nld" to "Neerlandés", "dut" to "Neerlandés",
    "pl" to "Polaco", "pol" to "Polaco",
    "sv" to "Sueco", "swe" to "Sueco",
    "no" to "Noruego", "nor" to "Noruego", "nb" to "Noruego", "nob" to "Noruego", "nn" to "Noruego", "nno" to "Noruego",
    "da" to "Danés", "dan" to "Danés",
    "fi" to "Finés", "fin" to "Finés",
    "cs" to "Checo", "ces" to "Checo", "cze" to "Checo",
    "sk" to "Eslovaco", "slk" to "Eslovaco", "slo" to "Eslovaco",
    "el" to "Griego", "ell" to "Griego", "gre" to "Griego",
    "he" to "Hebreo", "heb" to "Hebreo", "iw" to "Hebreo",
    "th" to "Tailandés", "tha" to "Tailandés",
    "vi" to "Vietnamita", "vie" to "Vietnamita",
    "id" to "Indonesio", "ind" to "Indonesio",
    "ms" to "Malayo", "msa" to "Malayo", "may" to "Malayo",
    "uk" to "Ucraniano", "ukr" to "Ucraniano",
    "ro" to "Rumano", "ron" to "Rumano", "rum" to "Rumano",
    "hu" to "Húngaro", "hun" to "Húngaro",
    "bg" to "Búlgaro", "bul" to "Búlgaro",
    "hr" to "Croata", "hrv" to "Croata",
    "sr" to "Serbio", "srp" to "Serbio",
    "sl" to "Esloveno", "slv" to "Esloveno",
    "ca" to "Catalán", "cat" to "Catalán",
    "eu" to "Euskera", "eus" to "Euskera", "baq" to "Euskera",
    "gl" to "Gallego", "glg" to "Gallego",
    "qu" to "Quechua", "que" to "Quechua",
    "fa" to "Persa", "fas" to "Persa", "per" to "Persa",
    "bn" to "Bengalí", "ben" to "Bengalí",
    "ta" to "Tamil", "tam" to "Tamil",
    "te" to "Telugu", "tel" to "Telugu",
    "ur" to "Urdu", "urd" to "Urdu",
    "fil" to "Filipino", "tl" to "Filipino",
    "la" to "Latín", "lat" to "Latín"
)

/** Traduce el código de idioma ISO-639 (1, 2 o 3 letras) a un nombre legible en español. */
private fun trackLanguageName(code: String?): String? {
    val raw = code?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (raw.isEmpty()) return null
    val base = raw.substringBefore('-').substringBefore('_')
    if (base == "und" || base == "unknown" || base == "zxx" || base == "mul") return null
    return TrackLanguageNames[base] ?: raw.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
    }
}

/** Etiqueta legible para una pista: label del contenedor, si no idioma y, si no, "Pista N". */
private fun trackDisplayLabel(format: Format, fallback: String): String {
    val raw = format.label?.trim().orEmpty()
    val forcedByFlag = (format.selectionFlags and C.SELECTION_FLAG_FORCED) != 0
    val forcedByText = raw.contains("forced", ignoreCase = true) || raw.contains("forzad", ignoreCase = true)
    val lang = trackLanguageName(format.language)
    val base = when {
        raw.isNotBlank() -> raw
        lang != null -> lang
        else -> fallback
    }
    return if ((forcedByFlag || forcedByText) && !forcedByText) "$base (Forzados)" else base
}

/**
 * Arma la lista de pistas de un tipo (C.TRACK_TYPE_AUDIO o C.TRACK_TYPE_TEXT) a partir de
 * Tracks del reproductor. Omite pistas no soportadas (si todas lo fueran, las muestra igual)
 * y desambigua etiquetas repetidas con un sufijo numérico.
 */
internal fun buildTrackChoices(tracks: Tracks, type: Int): List<TrackChoice> {
    val raw = ArrayList<TrackChoice>()
    for (group in tracks.groups) {
        if (group.type != type) continue
        val supported = (0 until group.length).filter { group.isTrackSupported(it) }
        val indices = supported.ifEmpty { (0 until group.length).toList() }
        for (i in indices) {
            val format = group.getTrackFormat(i)
            val fallback = "Pista ${raw.size + 1}"
            raw += TrackChoice(
                group = group.mediaTrackGroup,
                trackIndex = i,
                label = trackDisplayLabel(format, fallback),
                selected = group.isSelected && group.isTrackSelected(i),
                language = format.language.orEmpty(),
                rawLabel = format.label.orEmpty()
            )
        }
    }
    val seen = HashMap<String, Int>()
    return raw.map { choice ->
        val count = (seen[choice.label] ?: 0) + 1
        seen[choice.label] = count
        if (count == 1) choice else choice.copy(label = "${choice.label} ($count)")
    }
}

/** Mapea las teclas de dígitos (fila superior y teclado numérico) a su carácter '0'..'9'. */
internal fun digitForKey(key: Key): Char? = when (key) {
    Key.Zero, Key.NumPad0 -> '0'
    Key.One, Key.NumPad1 -> '1'
    Key.Two, Key.NumPad2 -> '2'
    Key.Three, Key.NumPad3 -> '3'
    Key.Four, Key.NumPad4 -> '4'
    Key.Five, Key.NumPad5 -> '5'
    Key.Six, Key.NumPad6 -> '6'
    Key.Seven, Key.NumPad7 -> '7'
    Key.Eight, Key.NumPad8 -> '8'
    Key.Nine, Key.NumPad9 -> '9'
    else -> null
}

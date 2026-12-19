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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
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
import com.lumotv.iptv.data.model.SeekSettings
import com.lumotv.iptv.data.model.TrackCandidate
import com.lumotv.iptv.data.model.TrackMemoryRules
import com.lumotv.iptv.data.model.TrackPick
import com.lumotv.iptv.ui.components.BitmapCue
import com.lumotv.iptv.ui.components.SubtitleLayer
import com.lumotv.iptv.ui.components.SubtitleStyleEditor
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

/**
 * Pantalla completa de reproducción (ExoPlayer / Media3).
 *  - En vivo: ▲ ▼ cambia de canal (zapping, ▲ hacia los primeros), ◀ ▶ muestra controles, 0-9 zap directo (OK confirma), ⏮ canal anterior,
 *    OK abre la lista de canales. El zapping muestra un cartel sin abrir los controles.
 *  - VOD: ◀ ▶ retrocede/avanza 10 s sin abrir controles, ▲▼/OK muestra controles.
 *  - Si falla el formato (p. ej. .m3u8) reintenta y prueba la variante (.ts) automáticamente.
 */
@OptIn(UnstableApi::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    route: Route.Player,
    repo: CatalogRepository,
    epg: Map<String, EpgNowNext>,
    onExit: () -> Unit,
    onAddToFolder: (Channel) -> Unit = {},
    folderPickerOpen: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites by repo.favorites.collectAsStateWithLifecycle()
    val subtitleStyle by repo.viewer.subtitleStyle.collectAsStateWithLifecycle()
    val seekSettings by repo.viewer.seek.collectAsStateWithLifecycle()

    val exo = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(exo) {
        onDispose { exo.release() }
    }

    val initialChannel = route.queue.getOrNull(route.index) ?: route.channel
    var index by remember(route) { mutableStateOf(if (route.index in route.queue.indices) route.index else 0) }
    var channel by remember(route) { mutableStateOf(initialChannel) }
    val queue = remember(route) { route.queue.ifEmpty { listOf(initialChannel) } }
    var altFormat by remember(route) { mutableStateOf(false) }
    var autoRetries by remember(route) { mutableStateOf(0) }
    var prepareKey by remember(route) { mutableStateOf(0) }
    var playbackState by remember(route) { mutableStateOf(Player.STATE_BUFFERING) }
    var isPlaying by remember(route) { mutableStateOf(true) }
    var errorMessage by remember(route) { mutableStateOf<String?>(null) }
    var overlay by remember(route) { mutableStateOf(Overlay.NONE) }
    // Cartel liviano (sin botones) con número y nombre del canal al hacer zapping.
    var zapStamp by remember(route) { mutableStateOf(if (initialChannel.kind == MediaKind.LIVE) 1 else 0) }
    var zapBannerVisible by remember(route) { mutableStateOf(initialChannel.kind == MediaKind.LIVE) }
    var overlayStamp by remember(route) { mutableStateOf(0) }
    var prevIndex by remember(route) { mutableStateOf<Int?>(null) }
    var numBuffer by remember(route) { mutableStateOf("") }
    var numStamp by remember(route) { mutableStateOf(0) }
    var numHint by remember(route) { mutableStateOf<String?>(null) }
    var pendingResume by remember(route) { mutableStateOf(0L) }
    var resumedChannelId by remember(route) { mutableStateOf<String?>(null) }
    var resumeHint by remember(route) { mutableStateOf<String?>(null) }
    // Avance/retroceso acumulativo al mantener apretado ◀ ▶ / ⏪ ⏩ en películas y episodios.
    var seekHeldKey by remember(route) { mutableStateOf<Key?>(null) }
    var seekHoldDir by remember(route) { mutableStateOf(0) }
    var seekHoldJob by remember(route) { mutableStateOf<Job?>(null) }
    var seekHint by remember(route) { mutableStateOf<String?>(null) }
    // Vista previa al adelantar: mientras se mantiene ◀ ▶ el video queda en pausa y salta a
    // fotogramas clave (rápidos de cargar), así se ve la imagen del punto al que vas llegando.
    var seekTarget by remember(route) { mutableStateOf<Long?>(null) }
    var seekFrac by remember(route) { mutableStateOf<Float?>(null) }
    var seekWasPlaying by remember(route) { mutableStateOf(true) }
    var lastPreviewSeekAt by remember(route) { mutableStateOf(0L) }
    // Toques seguidos se suman: el salto real se hace un momento después de soltar.
    var seekCommitJob by remember(route) { mutableStateOf<Job?>(null) }
    var seekAccumMs by remember(route) { mutableStateOf(0L) }
    // Vista previa "persiguiendo" el destino: una búsqueda a la vez; al aparecer su imagen se
    // pide la siguiente posición. Así se van viendo los cuadros en vez de quedar congelado.
    var previewInFlight by remember(route) { mutableStateOf(false) }
    var previewSeekedTo by remember(route) { mutableStateOf(-1L) }
    // La proporción elegida se conserva al cambiar de canal dentro del reproductor
    // (remember sin key) y vuelve a Ajustar al salir y entrar de nuevo.
    var aspectPreset by remember { mutableStateOf(AspectPreset.FIT) }
    // Pistas realmente presentes en el contenido actual (se actualizan en onTracksChanged).
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
    // Subtítulos actuales: los dibuja la app con el estilo elegido (no el SubtitleView de Media3).
    var cueText by remember { mutableStateOf("") }
    var cueBitmaps by remember { mutableStateOf<List<BitmapCue>>(emptyList()) }
    // Pistas recordadas ya aplicadas a este contenido ("id#prepareKey"), por tipo.
    var audioAppliedFor by remember(route) { mutableStateOf<String?>(null) }
    // El editor de estilo vuelve a donde se abrió (controles o panel de pistas).
    var substyleReturn by remember(route) { mutableStateOf(Overlay.INFO) }
    var textAppliedFor by remember(route) { mutableStateOf<String?>(null) }
    // Reintento automático tras un fallo: se cancela/valida ante zapping o reintento manual.
    var retryJob by remember(route) { mutableStateOf<Job?>(null) }
    // Última posición/duración conocida por canal: permite guardar el avance al cambiar de
    // canal sin leer el ExoPlayer cuando ya apunta a la fuente nueva.
    val vodSnapshots = remember(route) { HashMap<String, Pair<Long, Long>>() }
    val optionsListState = rememberLazyListState()

    val synopsisScroll = rememberScrollState()
    val synopsisStepPx = with(LocalDensity.current) { 96.dp.toPx() }

    val rootFocus = remember { FocusRequester() }
    val infoFirstButton = remember { FocusRequester() }
    val timelineFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var onTimeline by remember(overlay) { mutableStateOf(false) }
    val channelListFocus = remember { FocusRequester() }
    val optionsFocus = remember { FocusRequester() }
    val optionsFallbackFocus = remember { FocusRequester() }
    val synopsisFocus = remember { FocusRequester() }
    val errorFirstButton = remember { FocusRequester() }

    val isLive = channel.kind == MediaKind.LIVE
    val audioChoices = remember(currentTracks) { buildTrackChoices(currentTracks, C.TRACK_TYPE_AUDIO) }
    val textChoices = remember(currentTracks) { buildTrackChoices(currentTracks, C.TRACK_TYPE_TEXT) }
    val hasSynopsis = (channel.kind == MediaKind.MOVIE || channel.kind == MediaKind.EPISODE) && channel.plot.isNotBlank()

    /** Toma una foto de posición/duración actuales del VOD y la asocia a channel.id. */
    fun snapshotVodProgress() {
        if (channel.kind == MediaKind.LIVE) return
        val dur = exo.duration
        if (dur > 0 && dur != C.TIME_UNSET) {
            vodSnapshots[channel.id] = exo.currentPosition.coerceAtLeast(0L).coerceAtMost(dur) to dur
        }
    }

    fun saveVodProgress() {
        snapshotVodProgress()
        if (channel.kind == MediaKind.LIVE) return
        val snap = vodSnapshots[channel.id] ?: return
        repo.saveProgress(channel, snap.first, snap.second)
    }

    fun cancelRetry() {
        retryJob?.cancel()
        retryJob = null
    }

    /** Pide la imagen del punto actual de la vista previa si no hay otra búsqueda en curso. */
    fun requestPreviewSeek() {
        val target = seekTarget ?: return
        val now = System.currentTimeMillis()
        // Si la anterior no respondió en 1,5 s (red lenta), se pide igual la nueva posición.
        if (previewInFlight && now - lastPreviewSeekAt < 1_500L) return
        if (target == previewSeekedTo && !previewInFlight) return
        previewInFlight = true
        previewSeekedTo = target
        lastPreviewSeekAt = now
        runCatching { exo.seekTo(target) }
    }

    /** Salto exacto al punto elegido y se retoma la reproducción si estaba andando. */
    fun commitSeek() {
        seekCommitJob?.cancel()
        seekCommitJob = null
        val target = seekTarget ?: return
        seekTarget = null
        seekAccumMs = 0L
        previewInFlight = false
        previewSeekedTo = -1L
        runCatching {
            exo.setSeekParameters(SeekParameters.DEFAULT)
            exo.seekTo(target)
            exo.playWhenReady = seekWasPlaying
        }
        isPlaying = seekWasPlaying
    }

    /** Corta el salto y lo aplica de inmediato (salir, abrir menús, errores). */
    fun stopSeekHold() {
        seekHoldJob?.cancel()
        seekHoldJob = null
        seekHoldDir = 0
        seekHeldKey = null
        commitSeek()
    }

    /** Al soltar ◀ ▶: espera un momento por si viene otro toque, y recién ahí salta. */
    fun releaseSeekHold() {
        seekHoldJob?.cancel()
        seekHoldJob = null
        seekHoldDir = 0
        seekHeldKey = null
        if (seekTarget == null) return
        seekCommitJob?.cancel()
        seekCommitJob = scope.launch {
            delay(SEEK_COMMIT_DELAY_MS)
            commitSeek()
        }
    }

    fun leave() {
        cancelRetry()
        stopSeekHold()
        saveVodProgress()
        onExit()
    }

    /** Clave de memoria de pistas: la película, o la serie completa para los episodios. */
    fun trackMemoryKey(): String? = TrackMemoryRules.keyFor(
        channel.kind, channel.sourceId, channel.id, channel.seriesId, channel.seriesName
    )

    fun pickOf(choice: TrackChoice, all: List<TrackChoice>): TrackPick =
        TrackPick(choice.language, choice.rawLabel, all.indexOf(choice).coerceAtLeast(0))

    /**
     * Al aparecer las pistas de un contenido, aplica lo que se eligió antes para esa película o
     * serie (audio, subtítulos o subtítulos apagados). Una vez por tipo y por carga.
     */
    fun applyRememberedTracks(tracks: Tracks) {
        val key = trackMemoryKey() ?: return
        val stamp = "${channel.id}#$prepareKey"
        val audio = buildTrackChoices(tracks, C.TRACK_TYPE_AUDIO)
        val text = buildTrackChoices(tracks, C.TRACK_TYPE_TEXT)
        val doAudio = audioAppliedFor != stamp && audio.isNotEmpty()
        val doText = textAppliedFor != stamp && (text.isNotEmpty() || tracks.groups.isNotEmpty())
        if (!doAudio && !doText) return
        val memory = repo.viewer.tracksFor(key)
        if (doAudio) audioAppliedFor = stamp
        if (doText && text.isNotEmpty()) textAppliedFor = stamp
        if (memory == null) return
        val builder = exo.trackSelectionParameters.buildUpon()
        var changed = false
        if (doAudio && audio.size > 1) {
            memory.audio?.let { pick ->
                TrackMemoryRules.match(pick, audio.map { TrackCandidate(it.language, it.rawLabel) })?.let { i ->
                    if (!audio[i].selected) {
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setOverrideForType(TrackSelectionOverride(audio[i].group, audio[i].trackIndex))
                        changed = true
                    }
                }
            }
        }
        if (doText) {
            if (memory.textOff) {
                if (!exo.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)) {
                    builder.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    changed = true
                }
            } else if (text.isNotEmpty()) {
                memory.text?.let { pick ->
                    TrackMemoryRules.match(pick, text.map { TrackCandidate(it.language, it.rawLabel) })?.let { i ->
                        if (!text[i].selected) {
                            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(text[i].group, text[i].trackIndex))
                            changed = true
                        }
                    }
                }
            }
        }
        if (changed) exo.trackSelectionParameters = builder.build()
    }

    fun selectAudioTrack(choice: TrackChoice) {
        trackMemoryKey()?.let { key ->
            val pick = pickOf(choice, audioChoices)
            repo.viewer.updateTracks(key) { it.copy(audio = pick) }
        }
        val params = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(choice.group, choice.trackIndex))
            .build()
        exo.trackSelectionParameters = params
    }

    fun selectTextTrack(choice: TrackChoice) {
        trackMemoryKey()?.let { key ->
            val pick = pickOf(choice, textChoices)
            repo.viewer.updateTracks(key) { it.copy(text = pick, textOff = false) }
        }
        val params = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(choice.group, choice.trackIndex))
            .build()
        exo.trackSelectionParameters = params
    }

    fun disableTextTracks() {
        trackMemoryKey()?.let { key -> repo.viewer.updateTracks(key) { it.copy(textOff = true) } }
        val params = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        exo.trackSelectionParameters = params
    }

    /** Vuelve a las pistas predeterminadas del contenido (sin overrides de audio ni texto). */
    fun resetTrackSelection() {
        val params = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        exo.trackSelectionParameters = params
    }

    LaunchedEffect(channel.id) {
        if (channel.kind == MediaKind.LIVE) {
            pendingResume = 0L
            resumedChannelId = null
        } else {
            pendingResume = repo.progress.value[channel.id]?.takeIf { it.canResume }?.positionMs ?: 0L
            resumedChannelId = null
        }
    }

    LaunchedEffect(channel.id, isLive) {
        if (!isLive) {
            while (true) {
                delay(5000)
                saveVodProgress()
            }
        }
    }

    DisposableEffect(channel.id) {
        val ch = channel
        onDispose {
            // Usa la última foto conocida de ESTE canal: al cambiar de canal el ExoPlayer ya
            // puede apuntar a la fuente nueva, así que no se lee su duración/posición aquí.
            if (ch.kind != MediaKind.LIVE) {
                val snap = vodSnapshots[ch.id] ?: return@onDispose
                if (snap.second > 0) repo.saveProgress(ch, snap.first, snap.second)
            }
        }
    }

    LaunchedEffect(channel.id, altFormat, prepareKey) {
        errorMessage = null
        playbackState = Player.STATE_BUFFERING
        // Nuevo contenido, reintento o cambio de formato: no arrastrar pistas del contenido anterior.
        currentTracks = Tracks.EMPTY
        cueText = ""
        cueBitmaps = emptyList()
        resetTrackSelection()
        val url = if (altFormat) alternateLiveUrl(channel.url) ?: channel.url else channel.url
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(channel.userAgent.ifBlank { DEFAULT_USER_AGENT })
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
        val headers = LinkedHashMap<String, String>()
        channel.headers.forEach { (k, v) -> if (!k.equals("User-Agent", true) && v.isNotBlank()) headers[k] = v }
        if (headers.isNotEmpty()) httpFactory.setDefaultRequestProperties(headers)
        val source = DefaultMediaSourceFactory(httpFactory).createMediaSource(MediaItem.fromUri(url))
        exo.setMediaSource(source)
        exo.prepare()
        exo.playWhenReady = true
        isPlaying = true
    }

    LaunchedEffect(channel.id) {
        repo.addRecent(channel)
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                val live = channel.kind == MediaKind.LIVE
                if (state == Player.STATE_READY && !live && pendingResume > 0 && resumedChannelId != channel.id) {
                    val target = pendingResume
                    runCatching { exo.seekTo(target) }
                    resumedChannelId = channel.id
                    pendingResume = 0L
                    resumeHint = "Reanudando en ${formatTime(target)}"
                }
                if (state == Player.STATE_ENDED && !live) {
                    saveVodProgress()
                }
                if (state == Player.STATE_READY && seekTarget != null && previewInFlight) {
                    previewInFlight = false
                    requestPreviewSeek()
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onRenderedFirstFrame() {
                // Llegó la imagen de la última búsqueda de vista previa: pedir la siguiente.
                if (seekTarget != null) {
                    previewInFlight = false
                    requestPreviewSeek()
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
                runCatching { applyRememberedTracks(tracks) }
            }

            override fun onCues(cueGroup: CueGroup) {
                val texts = ArrayList<String>()
                val images = ArrayList<BitmapCue>()
                for (cue in cueGroup.cues) {
                    val bmp = cue.bitmap
                    if (bmp != null) {
                        val w = if (cue.size == Cue.DIMEN_UNSET) Float.NaN else cue.size
                        var x = if (cue.position == Cue.DIMEN_UNSET) Float.NaN else cue.position
                        if (!x.isNaN() && !w.isNaN()) {
                            if (cue.positionAnchor == Cue.ANCHOR_TYPE_MIDDLE) x -= w / 2f
                            else if (cue.positionAnchor == Cue.ANCHOR_TYPE_END) x -= w
                        }
                        var y = if (cue.line == Cue.DIMEN_UNSET || cue.lineType != Cue.LINE_TYPE_FRACTION) Float.NaN else cue.line
                        val bh = cue.bitmapHeight
                        if (!y.isNaN() && bh != Cue.DIMEN_UNSET) {
                            if (cue.lineAnchor == Cue.ANCHOR_TYPE_MIDDLE) y -= bh / 2f
                            else if (cue.lineAnchor == Cue.ANCHOR_TYPE_END) y -= bh
                        }
                        images += BitmapCue(bmp, x, y, w)
                    } else {
                        val t = cue.text?.toString()?.trim().orEmpty()
                        if (t.isNotEmpty()) texts += t
                    }
                }
                cueText = texts.joinToString("\n")
                cueBitmaps = images
            }

            override fun onPlayerError(error: PlaybackException) {
                if (autoRetries < 1) {
                    autoRetries += 1
                    // Valida que el reintento siga siendo para el mismo canal y prepare:
                    // si el usuario zapeó o reintentó antes de 1,5 s, no recarga el canal nuevo.
                    val retryChannelId = channel.id
                    val retryPrepareKey = prepareKey
                    cancelRetry()
                    retryJob = scope.launch {
                        delay(1500)
                        if (channel.id == retryChannelId && prepareKey == retryPrepareKey) {
                            prepareKey += 1
                        }
                    }
                } else if (channel.kind == MediaKind.LIVE && !altFormat && alternateLiveUrl(channel.url) != null) {
                    autoRetries = 0
                    altFormat = true
                } else {
                    // El diálogo de error tapa todo: sin INFO debajo y con mensaje según el tipo.
                    overlay = Overlay.NONE
                    errorMessage = if (channel.kind == MediaKind.LIVE) {
                        "No se pudo reproducir este contenido. El canal puede estar caído o sin señal."
                    } else {
                        "No se pudo reproducir este contenido. El archivo puede no estar disponible o tener un formato no compatible."
                    }
                }
            }
        }
        exo.addListener(listener)
        onDispose { exo.removeListener(listener) }
    }

    // Auto-ocultar INFO: solo corre con INFO visible, sin error ni selector de carpetas encima,
    // y se reinicia con cada overlayStamp (teclas atendidas, zap, vuelta de TRACKS/SINOPSIS).
    LaunchedEffect(overlay, overlayStamp, channel.id, folderPickerOpen, errorMessage) {
        if (overlay == Overlay.INFO && !folderPickerOpen && errorMessage == null) {
            delay(7000)
            if (overlay == Overlay.INFO && !folderPickerOpen && errorMessage == null) overlay = Overlay.NONE
        }
    }
    LaunchedEffect(folderPickerOpen) {
        if (folderPickerOpen) stopSeekHold()
    }
    // Foco del reproductor (overlay visible o diálogo de error). Mientras el selector de
    // carpetas (App.kt) está abierto no se pide foco; al cerrarse se restaura según el estado.
    LaunchedEffect(overlay, errorMessage, folderPickerOpen) {
        if (folderPickerOpen) return@LaunchedEffect
        if (errorMessage != null) {
            // B-5: el foco va siempre a "Reintentar" (también si un reintento vuelve a fallar).
            repeat(5) {
                delay(100)
                if (runCatching { errorFirstButton.requestFocus() }.isSuccess) return@LaunchedEffect
            }
            return@LaunchedEffect
        }
        when (overlay) {
            Overlay.NONE -> {
                if (seekHoldDir == 0) delay(80)
                runCatching { rootFocus.requestFocus() }
            }
            Overlay.INFO -> {
                delay(100)
                if (!onTimeline) runCatching { infoFirstButton.requestFocus() }
            }
            Overlay.CHANNELS -> {
                repeat(4) {
                    delay(130)
                    if (runCatching { channelListFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                }
            }
            Overlay.TRACKS -> {
                // Asegura que la fila del preset activo esté compuesta antes de pedirle foco
                // (p. ej. 4:3, la última, puede quedar fuera de pantalla con fuente grande).
                val targetIndex = 1 + AspectPreset.entries.indexOf(aspectPreset).coerceAtLeast(0)
                delay(60)
                runCatching { optionsListState.scrollToItem(targetIndex) }
                repeat(6) {
                    delay(110)
                    if (runCatching { optionsFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                }
                // Fallback: si la fila activa no se pudo enfocar, al menos la primera opción.
                runCatching { optionsListState.scrollToItem(1) }
                repeat(4) {
                    delay(100)
                    if (runCatching { optionsFallbackFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                }
            }
            Overlay.SUBSTYLE -> Unit
            Overlay.SYNOPSIS -> {
                synopsisScroll.scrollTo(0)
                repeat(6) {
                    delay(110)
                    if (runCatching { synopsisFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                }
            }
        }
    }

    fun tune(newIndex: Int, newChannel: Channel) {
        cancelRetry()
        stopSeekHold()
        if (newChannel.id != channel.id) saveVodProgress()
        if (newChannel.id != channel.id && index in queue.indices) prevIndex = index
        index = newIndex
        channel = newChannel
        autoRetries = 0
        altFormat = false
        prepareKey += 1
        errorMessage = null
        numBuffer = ""
        numHint = null
    }

    /** Muestra el cartel del canal unos segundos sin abrir los controles (no roba el foco). */
    fun showZapBanner() {
        zapStamp += 1
        zapBannerVisible = true
    }

    fun zap(dir: Int) {
        if (queue.size <= 1) return
        val next = ((index + dir) % queue.size + queue.size) % queue.size
        tune(next, queue[next])
        showZapBanner()
    }

    fun goPrevious() {
        val prev = prevIndex ?: return
        if (prev !in queue.indices) return
        if (queue[prev].id == channel.id) return
        tune(prev, queue[prev])
        showZapBanner()
    }

    fun commitNumber() {
        val typed = numBuffer
        numBuffer = ""
        if (typed.isEmpty()) return
        val idx = ChannelEntry.resolveIndex(typed, queue.size)
        if (idx != null) {
            if (queue[idx].id != channel.id) tune(idx, queue[idx])
            if (overlay == Overlay.INFO) overlayStamp += 1 else showZapBanner()
            numHint = null
        } else {
            numHint = "No existe el canal $typed (1–${queue.size})"
        }
    }

    fun selectFromList(newIndex: Int) {
        if (newIndex !in queue.indices) return
        if (queue[newIndex].id != channel.id) tune(newIndex, queue[newIndex])
        overlay = Overlay.NONE
    }

    fun retry() {
        cancelRetry()
        stopSeekHold()
        autoRetries = 0
        altFormat = false
        prepareKey += 1
        errorMessage = null
        overlay = Overlay.NONE
    }

    fun togglePause() {
        // Con un salto pendiente el video está en pausa solo por la vista previa: invertir lo
        // que pasará al saltar y saltar ya, para que ⏯ haga lo que el usuario espera.
        if (seekTarget != null) {
            seekWasPlaying = !seekWasPlaying
            stopSeekHold()
            saveVodProgress()
            return
        }
        exo.playWhenReady = !exo.playWhenReady
        isPlaying = exo.playWhenReady
        saveVodProgress()
    }

    /** Mueve el destino ±deltaMs, actualiza la vista previa y muestra cuánto se acumuló. */
    fun applySeek(dir: Int, deltaMs: Long) {
        val dur = exo.duration.takeIf { it > 0 && it != C.TIME_UNSET }
        if (seekTarget == null) {
            // Primer salto: pausa y modo «fotograma clave» (rápido de cargar) para la vista previa.
            seekWasPlaying = exo.playWhenReady
            runCatching {
                exo.playWhenReady = false
                exo.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            }
            // Si todavía no se aplicó la reanudación (adelantó mientras cargaba), partir desde ahí.
            seekTarget = if (pendingResume > 0 && resumedChannelId != channel.id) {
                val base = pendingResume
                pendingResume = 0L
                resumedChannelId = channel.id
                base
            } else {
                exo.currentPosition.coerceAtLeast(0L)
            }
            seekAccumMs = 0L
            previewInFlight = false
            previewSeekedTo = -1L
            lastPreviewSeekAt = 0L
        }
        seekCommitJob?.cancel()
        seekCommitJob = null
        val from = seekTarget ?: 0L
        val target = (from + dir * deltaMs).coerceIn(0L, dur ?: Long.MAX_VALUE)
        seekTarget = target
        seekAccumMs += target - from
        requestPreviewSeek()
        val accumSec = kotlin.math.abs(seekAccumMs) / 1000L
        val amount = SeekSettings.label(accumSec.toInt().coerceAtLeast(0))
        val label = if (seekAccumMs >= 0) "Adelantando +$amount" else "Retrocediendo −$amount"
        // Muestra también dónde vas a quedar (p. ej. «→ 42:10 / 1:48:30») y una barra de progreso.
        seekFrac = dur?.let { (target.toFloat() / it).coerceIn(0f, 1f) }
        seekHint = if (dur != null) "$label  →  ${formatTime(target)} / ${formatTime(dur)}" else label
        overlayStamp += 1
    }

    /**
     * ◀ ▶ (o ⏪ ⏩) en VOD: cada toque salta exactamente lo configurado en Ajustes (10 s por
     * defecto) y los toques seguidos se suman. Si se mantiene apretado, tras una pausa corta
     * sigue saltando; con aceleración, cada vez más. Al soltar (KeyUp) se detiene.
     */
    fun startSeekHold(dir: Int, key: Key) {
        if (seekHoldJob?.isActive == true && seekHoldDir == dir && seekHeldKey == key) return
        seekHoldJob?.cancel()
        seekHoldDir = dir
        seekHeldKey = key
        val settings = seekSettings
        applySeek(dir, settings.stepSec * 1000L)
        seekHoldJob = scope.launch {
            // Como la repetición de teclas: un toque normal no alcanza a dar un segundo salto.
            delay(SEEK_HOLD_START_MS)
            var tick = 0
            while (true) {
                if (errorMessage != null || (isLive && !exo.isCurrentMediaItemSeekable)) {
                    stopSeekHold()
                    break
                }
                applySeek(dir, settings.holdStepSec(tick) * 1000L)
                tick += 1
                delay(if (settings.accelerate) (170L - tick * 3L).coerceAtLeast(70L) else 200L)
            }
        }
    }

    val onKey: (KeyEvent) -> Boolean = { ev ->
        var handled = false
        // Al soltar ◀ ▶ / ⏪ ⏩ se detiene el salto acelerado.
        if (!folderPickerOpen && ev.type == KeyEventType.KeyUp && ev.key == seekHeldKey) {
            releaseSeekHold()
            handled = true
        }
        // Con el selector de carpetas abierto, el teclado lo atiende App.kt.
        if (!folderPickerOpen && ev.type == KeyEventType.KeyDown) {
            val digit = if (isLive) digitForKey(ev.key) else null
            val wasInfo = overlay == Overlay.INFO
            if (errorMessage != null) {
                // El diálogo de error tiene botones enfocables propios: no consumir OK ni
                // direcciones aquí (onPreviewKeyEvent se adelantaría a los botones). Solo
                // Atrás/Escape cierra el error y sale del reproductor.
                if (ev.key == Key.Back || ev.key == Key.Escape) {
                    errorMessage = null
                    leave()
                    handled = true
                }
            } else {
                when (overlay) {
                    Overlay.NONE -> {
                        if (digit != null) {
                            numBuffer = ChannelEntry.append(numBuffer, digit)
                            numStamp += 1
                            numHint = null
                            handled = true
                        } else when (ev.key) {
                            Key.Back, Key.Escape -> {
                                if (numBuffer.isNotEmpty() || numHint != null) {
                                    numBuffer = ""
                                    numHint = null
                                } else {
                                    leave()
                                }
                                handled = true
                            }
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                                if (isLive && numBuffer.isNotEmpty()) {
                                    commitNumber()
                                } else {
                                    overlayStamp += 1
                                    overlay = Overlay.INFO
                                }
                                handled = true
                            }
                            Key.MediaPrevious -> {
                                if (isLive) {
                                    goPrevious()
                                    handled = true
                                }
                            }
                            Key.Menu -> {
                                overlayStamp += 1
                                overlay = Overlay.INFO
                                handled = true
                            }
                            // En vivo: ▲ canal anterior de la lista (hacia los primeros),
                            // ▼ canal siguiente (hacia los últimos). No abre los controles,
                            // así se puede seguir apretando sin cerrar nada.
                            Key.DirectionUp, Key.ChannelUp -> {
                                if (isLive && queue.size > 1) {
                                    zap(-1)
                                } else {
                                    overlayStamp += 1
                                    overlay = Overlay.INFO
                                }
                                handled = true
                            }
                            Key.DirectionDown, Key.ChannelDown -> {
                                if (isLive && queue.size > 1) {
                                    zap(1)
                                } else {
                                    overlayStamp += 1
                                    overlay = Overlay.INFO
                                }
                                handled = true
                            }
                            // En vivo ◀ ▶ abren los controles. En películas/episodios avanzan o
                            // retroceden sin abrir los controles (solo se ve el aviso de ±N s).
                            Key.DirectionLeft, Key.DirectionRight -> {
                                val dir = if (ev.key == Key.DirectionRight) 1 else -1
                                if (isLive && seekHoldDir == 0) {
                                    overlayStamp += 1
                                    overlay = Overlay.INFO
                                } else {
                                    startSeekHold(dir, ev.key)
                                }
                                handled = true
                            }
                            Key.MediaPlayPause -> {
                                togglePause()
                                handled = true
                            }
                            Key.MediaFastForward -> {
                                // En vivo no hay duración conocida: no hacer seek de 10 s.
                                if (!isLive) {
                                    startSeekHold(1, ev.key)
                                    handled = true
                                }
                            }
                            Key.MediaRewind -> {
                                if (!isLive) {
                                    startSeekHold(-1, ev.key)
                                    handled = true
                                }
                            }
                            else -> Unit
                        }
                    }
                    Overlay.INFO -> {
                        if (digit != null) {
                            numBuffer = ChannelEntry.append(numBuffer, digit)
                            numStamp += 1
                            numHint = null
                            handled = true
                        } else if (isLive && numBuffer.isNotEmpty() &&
                            (ev.key == Key.DirectionCenter || ev.key == Key.Enter ||
                                ev.key == Key.NumPadEnter || ev.key == Key.Spacebar)
                        ) {
                            commitNumber()
                            handled = true
                        } else if (ev.key == Key.Back || ev.key == Key.Escape) {
                            if (numBuffer.isNotEmpty() || numHint != null) {
                                numBuffer = ""
                                numHint = null
                            } else {
                                overlay = Overlay.NONE
                            }
                            handled = true
                        } else if (isLive && queue.size > 1 && !onTimeline &&
                            (ev.key == Key.DirectionUp || ev.key == Key.DirectionDown ||
                                ev.key == Key.ChannelUp || ev.key == Key.ChannelDown)
                        ) {
                            // En vivo, con los controles abiertos ▲ ▼ siguen cambiando de canal
                            // (▲ hacia los primeros) y el menú queda abierto con el canal nuevo.
                            // Si hay otra fila de botones (o la barra de un canal con retroceso),
                            // la flecha primero se mueve ahí; al no haber más, cambia de canal.
                            val up = ev.key == Key.DirectionUp || ev.key == Key.ChannelUp
                            val arrow = ev.key == Key.DirectionUp || ev.key == Key.DirectionDown
                            val moved = arrow && runCatching {
                                focusManager.moveFocus(if (up) FocusDirection.Up else FocusDirection.Down)
                            }.getOrDefault(false)
                            if (!moved) {
                                val dir = if (up) -1 else 1
                                val next = ((index + dir) % queue.size + queue.size) % queue.size
                                tune(next, queue[next])
                            }
                            handled = true
                        } else if (ev.key == Key.DirectionUp) {
                            // Si los botones ocupan dos filas, ▲ primero sube de fila; desde la
                            // fila de arriba pasa a la barra de tiempo.
                            if (!onTimeline) {
                                val moved = runCatching { focusManager.moveFocus(FocusDirection.Up) }.getOrDefault(false)
                                if (!moved) runCatching { timelineFocus.requestFocus() }
                            }
                            handled = true
                        } else if (onTimeline && ev.key == Key.DirectionDown) {
                            runCatching { infoFirstButton.requestFocus() }
                            handled = true
                        } else if (onTimeline && (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight)) {
                            if (!isLive || (exo.isCurrentMediaItemSeekable && exo.duration > 0)) {
                                overlay = Overlay.NONE
                                startSeekHold(if (ev.key == Key.DirectionRight) 1 else -1, ev.key)
                            }
                            handled = true
                        } else if (isLive && ev.key == Key.MediaPrevious) {
                            goPrevious()
                            handled = true
                        } else if (!isLive && seekHoldDir != 0 &&
                            (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight ||
                                ev.key == Key.MediaFastForward || ev.key == Key.MediaRewind)
                        ) {
                            // Repeticiones del mando mientras se mantiene apretado: el salto lo
                            // hace la coroutine y ◀ ▶ no mueven el foco de los botones.
                            handled = true
                        } else if (!isLive && (ev.key == Key.MediaFastForward || ev.key == Key.MediaRewind)) {
                            startSeekHold(if (ev.key == Key.MediaFastForward) 1 else -1, ev.key)
                            handled = true
                        }
                    }
                    Overlay.CHANNELS -> {
                        if (ev.key == Key.Back || ev.key == Key.Escape) {
                            overlayStamp += 1
                            overlay = Overlay.INFO
                            handled = true
                        }
                    }
                    Overlay.TRACKS -> when (ev.key) {
                        Key.Back, Key.Escape -> {
                            // Vuelve a los controles sin salir del reproductor y reinicia su auto-ocultar.
                            overlayStamp += 1
                            overlay = Overlay.INFO
                            handled = true
                        }
                        // La lista es de una sola columna: evita que ◀ ▶ saquen el foco del panel.
                        Key.DirectionLeft, Key.DirectionRight -> handled = true
                        else -> Unit
                    }
                    Overlay.SUBSTYLE -> when (ev.key) {
                        Key.Back, Key.Escape -> {
                            // El estilo ya quedó guardado con cada cambio: vuelve a donde se abrió.
                            overlayStamp += 1
                            overlay = substyleReturn
                            handled = true
                        }
                        Key.MediaPlayPause -> {
                            togglePause()
                            handled = true
                        }
                        else -> Unit
                    }
                    Overlay.SYNOPSIS -> when (ev.key) {
                        Key.Back, Key.Escape -> {
                            // Cierra la sinopsis y vuelve a los controles sin salir del reproductor.
                            overlayStamp += 1
                            overlay = Overlay.INFO
                            handled = true
                        }
                        Key.DirectionUp -> {
                            scope.launch { synopsisScroll.animateScrollBy(-synopsisStepPx) }
                            handled = true
                        }
                        Key.DirectionDown -> {
                            scope.launch { synopsisScroll.animateScrollBy(synopsisStepPx) }
                            handled = true
                        }
                        // El foco queda en el panel de sinopsis: ◀ ▶ no lo sacan de ahí.
                        Key.DirectionLeft, Key.DirectionRight -> handled = true
                        Key.MediaPlayPause -> {
                            togglePause()
                            handled = true
                        }
                        else -> Unit
                    }
                }
                // M5: cualquier tecla atendida en INFO (dígitos, D-pad aunque la consuma el botón
                // enfocado, OK/Enter, teclas de medios) reinicia el auto-ocultar de 7 s.
                if (wasInfo && overlay == Overlay.INFO) overlayStamp += 1
            }
        }
        handled
    }
    LaunchedEffect(numBuffer, numStamp) {
        if (numBuffer.isNotEmpty()) {
            delay(1600)
            if (numBuffer.isNotEmpty()) commitNumber()
        }
    }
    LaunchedEffect(numHint) {
        if (numHint != null) {
            delay(1800)
            numHint = null
        }
    }
    LaunchedEffect(resumeHint) {
        if (resumeHint != null) {
            delay(2500)
            resumeHint = null
        }
    }
    LaunchedEffect(zapStamp) {
        if (zapBannerVisible) {
            delay(2800)
            zapBannerVisible = false
        }
    }
    LaunchedEffect(seekHint) {
        if (seekHint != null) {
            delay(1400)
            seekHint = null
        }
    }
    // Un solo reloj de 10 s alimenta la hora de la barra y el avance del EPG.
    val timeTick by produceState(clockText() to System.currentTimeMillis()) {
        while (true) {
            delay(10_000)
            value = clockText() to System.currentTimeMillis()
        }
    }
    val clock = timeTick.first
    val now = timeTick.second
    val position by produceState(0L, exo, channel.id) {
        while (true) {
            value = exo.currentPosition.coerceAtLeast(0L)
            delay(500)
        }
    }
    val duration by produceState(0L, exo, channel.id) {
        while (true) {
            val d = exo.duration
            value = if (d > 0 && d != C.TIME_UNSET) d else 0L
            delay(700)
        }
    }
    val canScrub = !isLive || (duration > 0 && exo.isCurrentMediaItemSeekable)
    val timeline: @Composable (Float) -> Unit = { fraction ->
        FocusableSurface(
            onClick = { runCatching { infoFirstButton.requestFocus() } },
            // En vivo sin retroceso la barra no se enfoca: ▲ cambia de canal.
            modifier = Modifier.fillMaxWidth()
                .focusProperties { canFocus = !isLive || canScrub }
                .onFocusChanged { onTimeline = it.isFocused },
            focusRequester = timelineFocus,
            focusedScale = 1f,
            shape = RoundedCornerShape(8.dp),
            background = Color.Transparent,
            focusedBackground = Lumo.SurfaceHigh,
            onClickLabel = "Volver a los controles"
        ) { focused ->
            ProgressLine(
                fraction,
                Modifier.padding(horizontal = 8.dp, vertical = if (focused) 10.dp else 7.dp)
            )
        }
    }

    val nowNext = epg[channel.tvgId]
    val isFavorite = channel.id in favorites

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent(onKey)
    ) {
        // PlayerView dibuja los subtítulos con su SubtitleView interno aunque useController=false.
        // Para 16:9 y 4:3 se limita el marco del PlayerView a esa proporción (centrado) y se
        // estira el video dentro de él; el resto de proporciones ocupa toda la pantalla.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                aspectPreset.forcedRatio?.let { ratio ->
                    Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = true)
                } ?: Modifier.fillMaxSize()
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            setShutterBackgroundColor(AndroidColor.BLACK)
                            keepScreenOn = true
                            // Los subtítulos los dibuja SubtitleLayer con el estilo del usuario.
                            subtitleView?.visibility = android.view.View.GONE
                            player = exo
                        }
                    },
                    update = { view ->
                        view.player = exo
                        view.resizeMode = aspectPreset.resizeMode
                        view.subtitleView?.visibility = android.view.View.GONE
                    }
                )
                SubtitleLayer(cueText, subtitleStyle, bitmaps = cueBitmaps)
            }
        }

        // El fondo solo es enfocable sin overlay: así ▲▼ en un extremo no cae en un Box
        // invisible mientras INFO/Canales/Pistas/Sinopsis/error están abiertos.
        Box(
            Modifier
                .fillMaxSize()
                .focusRequester(rootFocus)
                .focusProperties { canFocus = overlay == Overlay.NONE && errorMessage == null }
                .focusable()
        )

        if (playbackState == Player.STATE_BUFFERING && errorMessage == null &&
            overlay != Overlay.CHANNELS && overlay != Overlay.TRACKS && overlay != Overlay.SYNOPSIS &&
            overlay != Overlay.SUBSTYLE
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spinner(size = 44.dp)
                    Text(
                        "Cargando ${channel.name}…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Lumo.Scrim).padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (overlay == Overlay.INFO) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Lumo.Scrim.copy(alpha = 0.90f),
                                0.55f to Lumo.Scrim.copy(alpha = 0.55f),
                                1f to Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 30.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLive) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Lumo.LiveRed))
                        Text("EN VIVO", style = MaterialTheme.typography.labelSmall, color = Lumo.LiveRed, letterSpacing = 1.5.sp)
                    }
                } else {
                    Text(
                        if (isPlaying) "REPRODUCIENDO" else "EN PAUSA",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPlaying) Lumo.Accent else Lumo.Warn,
                        letterSpacing = 1.5.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(clock, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        AnimatedVisibility(
            visible = overlay == Overlay.INFO,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // Gradiente con meseta oscura (α ~0.9 desde ~55 %) para que los textos y
                    // botones sigan siendo legibles sobre video claro.
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.16f to Lumo.Scrim.copy(alpha = 0.60f),
                                0.40f to Color(0xB805070C),
                                0.55f to Color(0xE605070C),
                                1f to Color(0xFB05070C)
                            )
                        )
                    )
                    .padding(horizontal = 30.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x8005070C))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Lumo.SurfaceHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        RemoteImage(
                            url = channel.logo,
                            modifier = Modifier.fillMaxSize().padding(3.dp),
                            contentScale = ContentScale.Fit,
                            fallback = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(LumoIcons.LiveTv, contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(22.dp)) } }
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        // El distintivo "EN VIVO" ya está en la barra superior; aquí solo el nombre.
                        Text(
                            channel.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isLive) {
                            val current = nowNext?.current
                            val next = nowNext?.next
                            Text(
                                current?.title ?: channel.displayGroup,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Lumo.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            timeline(
                                if (canScrub && duration > 0) position.toFloat() / duration.toFloat()
                                else current?.progress(now) ?: 1f
                            )
                            if (current != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${formatTime(current.startMs)} – ${formatTime(current.stopMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Lumo.TextMuted
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (next != null) {
                                        Text(
                                            "Después: ${next.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Lumo.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                }
                            }
                        } else {
                            val subtitle = listOf(channel.seriesName, channel.displayGroup, channel.year)
                                .filter { it.isNotBlank() }.distinct().joinToString(" · ")
                            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val frac = if (duration > 0) position.toFloat() / duration.toFloat() else 0f
                            timeline(frac)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(formatTime(position), style = MaterialTheme.typography.labelSmall, color = Lumo.TextSecondary)
                                Spacer(Modifier.weight(1f))
                                Text(if (duration > 0) formatTime(duration) else "--:--", style = MaterialTheme.typography.labelSmall, color = Lumo.TextSecondary)
                            }
                        }
                    }
                }
                // FlowRow: si el ancho no alcanza (p. ej. fuente grande), los botones bajan a otra fila.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLive) {
                        OverlayButton("Canales", Icons.Rounded.Menu, focusRequester = infoFirstButton) {
                            numHint = null
                            overlay = Overlay.CHANNELS
                        }
                    } else {
                        OverlayButton(
                            if (isPlaying) "Pausar" else "Reanudar",
                            if (isPlaying) PauseIcon else Icons.Rounded.PlayArrow,
                            focusRequester = infoFirstButton
                        ) {
                            numBuffer = ""
                            numHint = null
                            togglePause()
                        }
                    }
                    OverlayButton(
                        "Pistas y proporción",
                        SlidersIcon
                    ) {
                        numBuffer = ""
                        numHint = null
                        overlayStamp += 1
                        overlay = Overlay.TRACKS
                    }
                    OverlayButton("Estilo de subtítulos", CaptionIcon) {
                        numBuffer = ""
                        numHint = null
                        substyleReturn = Overlay.INFO
                        overlay = Overlay.SUBSTYLE
                    }
                    if (hasSynopsis) {
                        OverlayButton("Sinopsis", Icons.Rounded.Info) {
                            numBuffer = ""
                            numHint = null
                            overlayStamp += 1
                            overlay = Overlay.SYNOPSIS
                        }
                    }
                    OverlayButton("Guardar en carpeta", FolderIcon) {
                        numBuffer = ""
                        numHint = null
                        overlayStamp += 1
                        onAddToFolder(channel)
                    }
                    if (!isLive) {
                        OverlayButton("Desde el inicio", Icons.Rounded.Refresh) {
                            exo.seekTo(0L)
                            pendingResume = 0L
                            resumedChannelId = channel.id
                            repo.clearProgress(channel.id)
                            resumeHint = null
                        }
                    }
                    OverlayButton(
                        if (isFavorite) "En favoritos ✓" else "Añadir a favoritos",
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
                    ) { repo.toggleFavorite(channel.id) }
                }
                Text(
                    when {
                        onTimeline && !canScrub -> "En directo sin retroceso  ·  ▼ Volver a los controles"
                        onTimeline -> "◀ ▶ Saltar 10 s  ·  Mantén para acelerar  ·  ▼ Controles"
                        isLive && queue.size > 1 -> "▲ ▼ Cambiar canal  ·  OK Seleccionar  ·  Atrás Cerrar"
                        isLive -> "OK Canales para ver la lista  ·  ▲ Barra de tiempo  ·  Atrás Cerrar"
                        else -> "▲ Barra de tiempo  ·  OK Seleccionar  ·  Atrás Cerrar"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        AnimatedVisibility(
            visible = overlay == Overlay.TRACKS,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier.fillMaxSize().background(Color(0x80000000)),
                horizontalArrangement = Arrangement.End
            ) {
                Column(
                    modifier = Modifier
                        .width(420.dp)
                        .fillMaxHeight()
                        .background(Lumo.Bg.copy(alpha = 0.96f))
                        .padding(vertical = 16.dp)
                ) {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Text("Pistas y proporción", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Elige con OK · Atrás para volver",
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextMuted
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        state = optionsListState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item(key = "header_aspect") {
                            OptionsSectionHeader("Proporción", "Ajustar = original · Rellenar = estirar · Zoom = recortar")
                        }
                        items(AspectPreset.entries, key = { "aspect_${it.name}" }) { preset ->
                            OptionsRow(
                                label = preset.label,
                                selected = preset == aspectPreset,
                                focusRequester = when {
                                    preset == aspectPreset -> optionsFocus
                                    preset == AspectPreset.entries.first() -> optionsFallbackFocus
                                    else -> null
                                },
                                onClick = { aspectPreset = preset }
                            )
                        }
                        if (audioChoices.size > 1) {
                            item(key = "header_audio") {
                                OptionsSectionHeader("Audio")
                            }
                            itemsIndexed(audioChoices, key = { i, _ -> "audio_$i" }) { _, choice ->
                                OptionsRow(
                                    label = choice.label,
                                    selected = choice.selected,
                                    onClick = { selectAudioTrack(choice) }
                                )
                            }
                        }
                        if (textChoices.isNotEmpty()) {
                            item(key = "header_text") {
                                OptionsSectionHeader("Subtítulos")
                            }
                            item(key = "text_off") {
                                OptionsRow(
                                    label = "Desactivados",
                                    selected = textChoices.none { it.selected },
                                    onClick = { disableTextTracks() }
                                )
                            }
                            itemsIndexed(textChoices, key = { i, _ -> "text_$i" }) { _, choice ->
                                OptionsRow(
                                    label = choice.label,
                                    selected = choice.selected,
                                    onClick = { selectTextTrack(choice) }
                                )
                            }
                            item(key = "text_style") {
                                OptionsRow(
                                    label = "Personalizar estilo…",
                                    selected = false,
                                    onClick = {
                                        substyleReturn = Overlay.TRACKS
                                        overlay = Overlay.SUBSTYLE
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        "OK: aplicar  ·  Atrás: volver",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = overlay == Overlay.SUBSTYLE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            SubtitleStyleEditor(
                style = subtitleStyle,
                current = { repo.viewer.subtitleStyle.value },
                onChange = { repo.viewer.setSubtitleStyle(it) },
                onClose = {
                    overlayStamp += 1
                    overlay = substyleReturn
                }
            )
        }

        AnimatedVisibility(
            visible = overlay == Overlay.SYNOPSIS && hasSynopsis,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xD905070C)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .fillMaxHeight(0.86f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Lumo.Bg.copy(alpha = 0.97f))
                        .focusRequester(synopsisFocus)
                        .focusable()
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("SINOPSIS", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, letterSpacing = 1.5.sp)
                    Text(
                        channel.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOf(channel.seriesName, channel.displayGroup, channel.year)
                        .filter { it.isNotBlank() }.distinct().joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Lumo.Stroke))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(synopsisScroll)
                            .padding(end = 6.dp, bottom = 8.dp)
                    ) {
                        Text(
                            channel.plot.trim(),
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                            color = Lumo.TextPrimary
                        )
                    }
                    Text(
                        "▲▼: desplazar  ·  Atrás: volver",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextSecondary
                    )
                }
            }
        }

        if (isLive && (numBuffer.isNotEmpty() || numHint != null)) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Lumo.Scrim)
                    .padding(horizontal = 28.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("CANAL", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, letterSpacing = 1.5.sp)
                if (numBuffer.isNotEmpty()) {
                    Text(numBuffer, style = MaterialTheme.typography.headlineMedium, color = Lumo.TextPrimary)
                    Text("de ${queue.size} · OK para ir", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted)
                }
                numHint?.let { hint ->
                    Text(hint, style = MaterialTheme.typography.titleMedium, color = Lumo.Danger)
                }
            }
        }

        if (isLive && zapBannerVisible && overlay == Overlay.NONE && errorMessage == null &&
            numBuffer.isEmpty() && numHint == null
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Lumo.Scrim)
                    .padding(horizontal = 28.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    "${index + 1}  ·  ${channel.name}",
                    style = MaterialTheme.typography.titleLarge,
                    color = Lumo.TextPrimary,
                    maxLines = 1
                )
                nowNext?.current?.let { prog ->
                    Text(prog.title, style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted, maxLines = 1)
                }
                Text("▲ ▼ cambiar canal  ·  OK lista  ·  ◀ ▶ controles", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
            }
        }

        val transientHint = seekHint ?: resumeHint
        if (!isLive && transientHint != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Lumo.Scrim)
                    .padding(horizontal = 28.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(transientHint, style = MaterialTheme.typography.titleMedium, color = Lumo.Accent)
                val frac = seekFrac
                if (seekHint != null && frac != null) {
                    Box(
                        Modifier
                            .padding(top = 10.dp)
                            .width(360.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Lumo.TextMuted.copy(alpha = 0.3f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(frac)
                                .background(Lumo.Accent)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = overlay == Overlay.CHANNELS && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val currentIdx = queue.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIdx - 2).coerceAtLeast(0))
            Row(Modifier.fillMaxSize().background(Color(0x99000000))) {
                Column(
                    Modifier
                        .width(400.dp)
                        .fillMaxHeight()
                        .background(Lumo.Bg.copy(alpha = 0.95f))
                        .padding(vertical = 16.dp)
                ) {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Text("Canales", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${queue.size} en la lista · ${channel.displayGroup}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(queue, key = { _, c -> c.id }) { i, ch ->
                            ChannelListRow(
                                number = i + 1,
                                channel = ch,
                                selected = ch.id == channel.id,
                                onClick = { selectFromList(i) },
                                focusRequester = if (ch.id == channel.id) channelListFocus else null
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomStart) {
                    Text(
                        "OK: ver canal  ·  Atrás: cerrar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextSecondary,
                        modifier = Modifier
                            .padding(24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Lumo.Scrim)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (errorMessage != null) {
            Box(Modifier.fillMaxSize().background(Color(0xD905070C)), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 520.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Lumo.Surface)
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Lumo.Danger, modifier = Modifier.size(36.dp))
                    Text(
                        "No se pudo reproducir",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        errorMessage ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Lumo.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(2.dp))
                    // FlowRow: con fuente grande los botones bajan a otra fila en vez de recortarse.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OverlayButton("Reintentar", Icons.Rounded.Refresh, focusRequester = errorFirstButton) { retry() }
                        if (queue.size > 1) {
                            OverlayButton(
                                if (isLive) "Siguiente canal" else "Siguiente",
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight
                            ) { zap(1) }
                        }
                        OverlayButton("Salir", Icons.Rounded.Close) { leave() }
                    }
                }
            }
        }
    }
}

package com.lumotv.iptv.ui.player

import android.graphics.Color as AndroidColor
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Menu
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Overlay { NONE, INFO, CHANNELS }

private fun alternateLiveUrl(url: String): String? {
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

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

private fun clockText(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

@OptIn(UnstableApi::class)
private fun nextResize(mode: Int): Int = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
}

@OptIn(UnstableApi::class)
private fun resizeLabel(mode: Int): String = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Ajustar"
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Rellenar"
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
    else -> "Ajustar"
}

/** Mapea las teclas de dígitos (fila superior y teclado numérico) a su carácter '0'..'9'. */
private fun digitForKey(key: Key): Char? = when (key) {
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

/**
 * Pantalla completa de reproducción (ExoPlayer / Media3).
 *  - En vivo: ◀ ▶ cambia de canal (zapping), 0-9 zap directo (OK confirma), ⏮ canal anterior,
 *    OK abre la lista de canales, ▲▼ abre controles.
 *  - VOD: ◀ ▶ retrocede/avanza 10 s, ▲▼/OK muestra controles.
 *  - Si falla el formato (p. ej. .m3u8) reintenta y prueba la variante (.ts) automáticamente.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    route: Route.Player,
    repo: CatalogRepository,
    epg: Map<String, EpgNowNext>,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites by repo.favorites.collectAsStateWithLifecycle()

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
    var errorMessage by remember(route) { mutableStateOf<String?>(null) }
    var overlay by remember(route) { mutableStateOf(if (initialChannel.kind == MediaKind.LIVE) Overlay.INFO else Overlay.NONE) }
    var overlayStamp by remember(route) { mutableStateOf(0) }
    var prevIndex by remember(route) { mutableStateOf<Int?>(null) }
    var numBuffer by remember(route) { mutableStateOf("") }
    var numStamp by remember(route) { mutableStateOf(0) }
    var numHint by remember(route) { mutableStateOf<String?>(null) }
    var pendingResume by remember(route) { mutableStateOf(0L) }
    var resumedChannelId by remember(route) { mutableStateOf<String?>(null) }
    var resumeHint by remember(route) { mutableStateOf<String?>(null) }
    var resizeMode by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }

    val rootFocus = remember { FocusRequester() }
    val infoFirstButton = remember { FocusRequester() }
    val channelListFocus = remember { FocusRequester() }
    val errorFirstButton = remember { FocusRequester() }

    val isLive = channel.kind == MediaKind.LIVE

    fun saveVodProgress() {
        if (channel.kind == MediaKind.LIVE) return
        val dur = exo.duration
        if (dur > 0 && dur != C.TIME_UNSET) {
            repo.saveProgress(channel, exo.currentPosition.coerceAtLeast(0L), dur)
        }
    }

    fun leave() {
        saveVodProgress()
        onExit()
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
            if (ch.kind != MediaKind.LIVE) {
                val dur = exo.duration
                if (dur > 0 && dur != C.TIME_UNSET) {
                    repo.saveProgress(ch, exo.currentPosition.coerceAtLeast(0L), dur)
                }
            }
        }
    }

    LaunchedEffect(channel.id, altFormat, prepareKey) {
        errorMessage = null
        playbackState = Player.STATE_BUFFERING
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
            }

            override fun onPlayerError(error: PlaybackException) {
                if (autoRetries < 1) {
                    autoRetries += 1
                    scope.launch {
                        delay(1500)
                        prepareKey += 1
                    }
                } else if (channel.kind == MediaKind.LIVE && !altFormat && alternateLiveUrl(channel.url) != null) {
                    autoRetries = 0
                    altFormat = true
                } else {
                    errorMessage = "No se pudo reproducir este contenido. El canal puede estar caído o sin señal."
                }
            }
        }
        exo.addListener(listener)
        onDispose { exo.removeListener(listener) }
    }

    LaunchedEffect(overlay, overlayStamp, channel.id) {
        if (overlay == Overlay.INFO) {
            delay(7000)
            if (overlay == Overlay.INFO) overlay = Overlay.NONE
        }
    }
    LaunchedEffect(overlay, errorMessage) {
        if (errorMessage != null) return@LaunchedEffect
        when (overlay) {
            Overlay.NONE -> {
                delay(80)
                runCatching { rootFocus.requestFocus() }
            }
            Overlay.INFO -> {
                delay(100)
                runCatching { infoFirstButton.requestFocus() }
            }
            Overlay.CHANNELS -> {
                repeat(4) {
                    delay(130)
                    if (runCatching { channelListFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                }
            }
        }
    }
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            delay(120)
            runCatching { errorFirstButton.requestFocus() }
        }
    }

    fun tune(newIndex: Int, newChannel: Channel) {
        if (newChannel.id != channel.id) saveVodProgress()
        if (newChannel.id != channel.id && index in queue.indices) prevIndex = index
        index = newIndex
        channel = newChannel
        autoRetries = 0
        altFormat = false
        prepareKey += 1
        numBuffer = ""
        numHint = null
    }

    fun zap(dir: Int) {
        if (queue.size <= 1) return
        val next = ((index + dir) % queue.size + queue.size) % queue.size
        tune(next, queue[next])
        overlayStamp += 1
        overlay = Overlay.INFO
    }

    fun goPrevious() {
        val prev = prevIndex ?: return
        if (prev !in queue.indices) return
        if (queue[prev].id == channel.id) return
        tune(prev, queue[prev])
        overlayStamp += 1
        overlay = Overlay.INFO
    }

    fun commitNumber() {
        val typed = numBuffer
        numBuffer = ""
        if (typed.isEmpty()) return
        val idx = ChannelEntry.resolveIndex(typed, queue.size)
        if (idx != null) {
            if (queue[idx].id != channel.id) tune(idx, queue[idx])
            overlayStamp += 1
            overlay = Overlay.INFO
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
        autoRetries = 0
        altFormat = false
        prepareKey += 1
        errorMessage = null
    }

    fun seek(deltaMs: Long) {
        val dur = exo.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: Long.MAX_VALUE
        exo.seekTo((exo.currentPosition + deltaMs).coerceIn(0L, dur))
    }

    val onKey: (KeyEvent) -> Boolean = { ev ->
        var handled = false
        if (ev.type == KeyEventType.KeyDown) {
            val digit = if (isLive) digitForKey(ev.key) else null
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
                            } else if (isLive) {
                                overlay = Overlay.CHANNELS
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
                        Key.DirectionUp, Key.DirectionDown -> {
                            overlayStamp += 1
                            overlay = Overlay.INFO
                            handled = true
                        }
                        Key.DirectionLeft -> {
                            if (isLive && queue.size > 1) {
                                zap(-1)
                            } else if (!isLive) {
                                seek(-10_000)
                                overlayStamp += 1
                                overlay = Overlay.INFO
                            }
                            handled = true
                        }
                        Key.DirectionRight -> {
                            if (isLive && queue.size > 1) {
                                zap(1)
                            } else if (!isLive) {
                                seek(10_000)
                                overlayStamp += 1
                                overlay = Overlay.INFO
                            }
                            handled = true
                        }
                        Key.MediaPlayPause -> {
                            exo.playWhenReady = !exo.playWhenReady
                            saveVodProgress()
                            handled = true
                        }
                        Key.MediaFastForward -> {
                            seek(10_000)
                            handled = true
                        }
                        Key.MediaRewind -> {
                            seek(-10_000)
                            handled = true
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
                    } else if (isLive && ev.key == Key.MediaPrevious) {
                        goPrevious()
                        handled = true
                    }
                }
                Overlay.CHANNELS -> {
                    if (ev.key == Key.Back || ev.key == Key.Escape) {
                        overlay = Overlay.NONE
                        handled = true
                    }
                }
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
    val clock by produceState(clockText()) {
        while (true) {
            delay(10_000)
            value = clockText()
        }
    }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(10_000)
            value = System.currentTimeMillis()
        }
    }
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

    val nowNext = epg[channel.tvgId]
    val isFavorite = channel.id in favorites

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent(onKey)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    keepScreenOn = true
                    player = exo
                }
            },
            update = { view ->
                view.player = exo
                view.resizeMode = resizeMode
            }
        )

        Box(
            Modifier
                .fillMaxSize()
                .focusRequester(rootFocus)
                .focusable()
        )

        if (playbackState == Player.STATE_BUFFERING && errorMessage == null && overlay != Overlay.CHANNELS) {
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
                    .background(Brush.verticalGradient(listOf(Lumo.Scrim, Color.Transparent)))
                    .padding(horizontal = 30.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLive) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Lumo.LiveRed))
                        Text("EN VIVO", style = MaterialTheme.typography.labelSmall, color = Lumo.LiveRed, letterSpacing = 1.5.sp)
                    }
                } else {
                    Text("REPRODUCIENDO", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, letterSpacing = 1.5.sp)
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
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Lumo.Scrim, Color(0xF705070C))))
                    .padding(horizontal = 30.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isLive) {
                                Box(Modifier.clip(RoundedCornerShape(5.dp)).background(Lumo.AccentSoft).padding(horizontal = 6.dp, vertical = 1.dp)) {
                                    Text("EN VIVO", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                                }
                            }
                            Text(
                                channel.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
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
                            if (current != null) {
                                ProgressLine(current.progress(now))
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
                            ProgressLine(frac)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(formatTime(position), style = MaterialTheme.typography.labelSmall, color = Lumo.TextSecondary)
                                Spacer(Modifier.weight(1f))
                                Text(if (duration > 0) formatTime(duration) else "--:--", style = MaterialTheme.typography.labelSmall, color = Lumo.TextSecondary)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isLive) {
                        OverlayButton("Canales", Icons.Rounded.Menu, focusRequester = infoFirstButton) {
                            numHint = null
                            overlay = Overlay.CHANNELS
                        }
                        val prevIdx = prevIndex
                        if (prevIdx != null && prevIdx in queue.indices && queue[prevIdx].id != channel.id) {
                            OverlayButton("Canal anterior", null) { goPrevious() }
                        }
                    }
                    OverlayButton(
                        "Proporción: ${resizeLabel(resizeMode)}",
                        null,
                        focusRequester = if (!isLive) infoFirstButton else null
                    ) { resizeMode = nextResize(resizeMode) }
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
                    if (isLive) "OK: seleccionar  ·  Atrás: cerrar controles  ·  sin controles: ◀ ▶ cambia de canal, 0-9 canal directo, OK abre la lista"
                    else "OK: seleccionar  ·  Atrás: cerrar controles  ·  sin controles: ◀ ▶ ±10 s",
                    style = MaterialTheme.typography.labelSmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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

        if (!isLive && resumeHint != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Lumo.Scrim)
                    .padding(horizontal = 28.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                resumeHint?.let { hint ->
                    Text(hint, style = MaterialTheme.typography.titleMedium, color = Lumo.Accent)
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
                        .width(520.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Lumo.Surface)
                        .padding(horizontal = 32.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Lumo.Danger, modifier = Modifier.size(36.dp))
                    Text("No se pudo reproducir", style = MaterialTheme.typography.titleLarge)
                    Text(errorMessage ?: "", style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary)
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OverlayButton("Reintentar", Icons.Rounded.Refresh, focusRequester = errorFirstButton) { retry() }
                        if (queue.size > 1) {
                            OverlayButton("Siguiente canal", Icons.Rounded.KeyboardArrowRight) { zap(1) }
                        }
                        OverlayButton("Salir", Icons.Rounded.Close) { leave() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x55FFFFFF))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(Lumo.Accent))
    }
}

@Composable
private fun OverlayButton(
    label: String,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    FocusableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        focusedScale = 1.05f,
        background = Lumo.SurfaceHigh,
        focusedBackground = Lumo.SurfaceSoft,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        icon == Icons.Rounded.Favorite -> Lumo.LiveRed
                        focused -> Lumo.Accent
                        else -> Lumo.TextPrimary
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (focused) Lumo.Accent else Lumo.TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChannelListRow(
    number: Int,
    channel: Channel,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester?
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.02f,
        background = if (selected) Lumo.AccentSoft else Lumo.Surface,
        focusedBackground = if (selected) Lumo.AccentSoft else Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                number.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Lumo.Accent else Lumo.TextMuted
            )
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Lumo.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = channel.logo,
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                    contentScale = ContentScale.Fit,
                    fallback = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(LumoIcons.LiveTv, contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(16.dp)) } }
                )
            }
            Text(
                channel.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) Lumo.Accent else Lumo.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Lumo.Accent))
            }
        }
    }
}
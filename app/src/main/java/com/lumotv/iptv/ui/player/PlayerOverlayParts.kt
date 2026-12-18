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

// Piezas visuales del OSD del reproductor: barra de progreso, botones, filas de la lista de canales y del panel de pistas.

@Composable
internal fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x55FFFFFF))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(Lumo.Accent))
    }
}

@Composable
internal fun OverlayButton(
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
internal fun ChannelListRow(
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

@Composable
internal fun OptionsSectionHeader(title: String, hint: String? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 10.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Lumo.Accent)
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = Lumo.TextMuted)
        }
    }
}

@Composable
internal fun OptionsRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.02f,
        background = if (selected) Lumo.AccentSoft else Lumo.Surface,
        focusedBackground = if (selected) Lumo.AccentSoft else Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected || focused) Lumo.Accent else Lumo.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            // Solo el check (con semántica "Seleccionado"): libera ancho para nombres de pista largos.
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Seleccionado",
                    tint = Lumo.Accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

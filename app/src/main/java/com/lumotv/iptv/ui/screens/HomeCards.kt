package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SectionRef
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.update.AppRelease
import com.lumotv.iptv.ui.FavoritesTab
import com.lumotv.iptv.ui.HomeUiState
import com.lumotv.iptv.ui.Route
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.FolderGlyph
import com.lumotv.iptv.ui.components.FolderHeartButton
import com.lumotv.iptv.ui.components.FolderQuickCard
import com.lumotv.iptv.ui.components.LoadingPane
import com.lumotv.iptv.ui.components.PosterCard
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.components.RemoteImage
import com.lumotv.iptv.ui.components.SectionTitle
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.components.kindLabel
import com.lumotv.iptv.ui.theme.Dimens
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay

// Tarjetas y textos auxiliares de Inicio (cuentas, accesos directos, banner principal).

internal fun shortcutCount(count: Int, singular: String, plural: String, emptyLabel: String, status: LoadStatus): String = when {
    count == 1 -> "1 $singular"
    count > 1 -> "$count $plural"
    status is LoadStatus.Loading -> "Cargando…"
    else -> emptyLabel
}

internal fun favCountText(count: Int, singular: String, plural: String): String =
    if (count == 1) "1 $singular" else "$count $plural"

internal fun resumeSubtitle(ch: Channel, fraction: Float): String = when (ch.kind) {
    MediaKind.MOVIE -> "${(fraction * 100).toInt()}% visto"
    MediaKind.EPISODE -> buildString {
        if (ch.seriesName.isNotBlank()) append(ch.seriesName)
        if (ch.season > 0 || ch.episode > 0) {
            if (isNotEmpty()) append(" · ")
            append("T${ch.season} E${ch.episode}")
        }
    }.ifBlank { ch.displayGroup }
    else -> ch.displayGroup
}

@Composable
internal fun AccountCard(
    source: PlaylistSource,
    isActive: Boolean,
    catalog: Catalog?,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.width(270.dp).height(128.dp),
        shape = RoundedCornerShape(15.dp),
        focusedScale = 1.04f,
        background = if (isActive) Lumo.SurfaceHigh else Lumo.Surface,
        focusedBackground = Lumo.SurfaceSoft,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (source.type == SourceType.XTREAM) LumoIcons.Movie else LumoIcons.LiveTv,
                        contentDescription = null,
                        tint = if (focused) Lumo.OnAccent else Lumo.Accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    source.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isActive) {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Lumo.AccentSoft).padding(horizontal = 7.dp, vertical = 2.dp)) {
                        Text("ACTIVA", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                    }
                }
            }
            Text(
                if (source.type == SourceType.XTREAM) "Xtream Codes" else "Lista M3U",
                style = MaterialTheme.typography.labelSmall,
                color = Lumo.TextMuted
            )
            if (isActive) {
                when {
                    catalog != null -> {
                        Text(
                            "${catalog.live.size} canales en vivo",
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            "${catalog.movies.size} películas · ${catalog.series.size} series",
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Spinner(size = 13.dp)
                        Text("Cargando esta cuenta…", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary)
                    }
                    else -> Text("Cuenta activa · OK para ver detalles", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary, maxLines = 1)
                }
            } else {
                Text(
                    "OK para usar esta cuenta",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (focused) Lumo.Accent else Lumo.TextMuted
                )
            }
        }
    }
}

@Composable
internal fun ShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.width(150.dp).height(112.dp),
        shape = RoundedCornerShape(15.dp),
        focusedScale = 1.05f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (focused) Lumo.OnAccent else Lumo.Accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (focused) Lumo.TextSecondary else Lumo.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HeroBanner(
    hero: Channel,
    catalog: Catalog,
    isRecent: Boolean,
    onPlay: () -> Unit,
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val subtitle = when (hero.kind) {
        MediaKind.LIVE -> catalog.epg[hero.tvgId]?.current?.title ?: hero.displayGroup
        MediaKind.MOVIE -> listOf(hero.year, hero.displayGroup).filter { it.isNotBlank() }.joinToString(" · ")
        else -> hero.displayGroup
    }
    FocusableSurface(
        onClick = onPlay,
        modifier = modifier.fillMaxWidth().height(196.dp),
        shape = RoundedCornerShape(18.dp),
        focusedScale = 1.012f,
        background = Lumo.Surface,
        focusedBackground = Lumo.Surface,
        focusRequester = focusRequester
    ) { focused ->
        Box(Modifier.fillMaxSize()) {
            RemoteImage(
                url = hero.logo,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                fallback = { Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Lumo.BgTop, Lumo.Surface)))) }
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(Lumo.Bg.copy(alpha = 0.97f), Lumo.Bg.copy(alpha = 0.78f), Lumo.Bg.copy(alpha = 0.15f))
                    )
                )
            )
            Column(
                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 26.dp, vertical = 18.dp).widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Lumo.AccentSoft).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(kindLabel(hero.kind), style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                    }
                    if (isRecent) {
                        Text("CONTINUAR VIENDO", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted, letterSpacing = 1.5.sp)
                    }
                }
                Text(hero.name, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Lumo.Accent).padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Lumo.OnAccent, modifier = Modifier.size(18.dp))
                            Text(
                                if (hero.kind == MediaKind.SERIES) "Ver episodios" else "Ver ahora",
                                style = MaterialTheme.typography.labelLarge,
                                color = Lumo.OnAccent
                            )
                        }
                    }
                    Text("OK para reproducir", style = MaterialTheme.typography.labelSmall, color = if (focused) Lumo.Accent else Lumo.TextMuted)
                }
            }
        }
    }
}

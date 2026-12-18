package com.lumotv.iptv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.EpgNowNext
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.ui.theme.BackgroundStyle
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlin.math.roundToInt

fun kindLabel(kind: MediaKind): String = when (kind) {
    MediaKind.LIVE -> "EN VIVO"
    MediaKind.MOVIE -> "PELÍCULA"
    MediaKind.SERIES -> "SERIE"
    MediaKind.EPISODE -> "EPISODIO"
}

fun kindIcon(kind: MediaKind): ImageVector = when (kind) {
    MediaKind.LIVE -> LumoIcons.LiveTv
    MediaKind.MOVIE -> LumoIcons.Movie
    MediaKind.SERIES -> LumoIcons.Series
    MediaKind.EPISODE -> LumoIcons.Series
}

@Composable
fun LumoBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val style = Lumo.backgroundStyle
    val imagePath = Lumo.backgroundImagePath
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val bgBrush = remember(bgTop, bg) { Brush.verticalGradient(listOf(bgTop, bg, bg)) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        when (style) {
            BackgroundStyle.PLANO -> Unit
            BackgroundStyle.AURORA -> AuroraBackdrop()
            BackgroundStyle.TEXTURA -> TexturaBackdrop()
            BackgroundStyle.ONDAS -> OndasBackdrop()
            BackgroundStyle.CORDILLERA -> CordilleraBackdrop()
            BackgroundStyle.ESTRELLAS -> EstrellasBackdrop()
            BackgroundStyle.TELAR -> TelarBackdrop()
            BackgroundStyle.PRISMA -> PrismaBackdrop()
            BackgroundStyle.NEBULOSA -> NebulosaBackdrop()
            BackgroundStyle.PUNTOS -> PuntosBackdrop()
            BackgroundStyle.LLUVIA -> LluviaBackdrop()
            BackgroundStyle.IMAGEN -> ImagenBackdrop(imagePath)
        }
        content()
    }
}

/**
 * Superficie enfocable para TV: escala + borde + fondo animados al recibir foco del D-pad,
 * y click con OK/Enter (o toque). Es la base de todos los botones/tarjetas de la app.
 */
@Composable
fun FocusableSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    focusedScale: Float = 1.05f,
    borderColor: Color = Lumo.Accent,
    background: Color = Lumo.Surface,
    focusedBackground: Color = background,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onClickLabel: String? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    var focused = remember { androidx.compose.runtime.mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused.value) focusedScale else 1f, tween(140), label = "focusScale")
    val border by animateColorAsState(if (focused.value) borderColor else Color.Transparent, tween(140), label = "focusBorder")
    val bg by animateColorAsState(if (focused.value) focusedBackground else background, tween(140), label = "focusBg")
    val interaction = remember { MutableInteractionSource() }
    val base = modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .background(bg, shape)
        .border(2.dp, border, shape)
    val withRequester = if (focusRequester != null) base.focusRequester(focusRequester) else base
    Box(
        modifier = withRequester
            .onFocusChanged { focused.value = it.isFocused }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick
            ),
        content = { content(focused.value) }
    )
}

@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        background = if (primary) Lumo.Accent else Lumo.SurfaceHigh,
        focusedBackground = if (primary) Lumo.Accent else Lumo.SurfaceSoft,
        borderColor = if (primary) Color.White else Lumo.Accent,
        enabled = enabled,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.alpha(if (enabled) 1f else 0.5f).padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (primary) Lumo.OnAccent else if (focused) Lumo.Accent else Lumo.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (primary) Lumo.OnAccent else if (focused) Lumo.Accent else Lumo.TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun RemoteImage(
    url: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallback: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(Lumo.SurfaceHigh), contentAlignment = Alignment.Center) {
            Icon(LumoIcons.LiveTv, contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(26.dp))
        }
    }
) {
    if (url.isBlank()) {
        Box(modifier) { fallback() }
        return
    }
    val context = LocalContext.current
    val request = remember(context, url) {
        ImageRequest.Builder(context).data(url).crossfade(180).build()
    }
    SubcomposeAsyncImage(
        model = request,
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier,
        loading = { Box(Modifier.fillMaxSize().background(Lumo.SurfaceHigh)) },
        success = { SubcomposeAsyncImageContent() },
        error = { Box(Modifier.fillMaxSize()) { fallback() } }
    )
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1)
        if (actionLabel != null && onAction != null) {
            FocusableSurface(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                background = Color.Transparent,
                focusedBackground = Lumo.SurfaceHigh
            ) { focused ->
                Text(
                    actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (focused) Lumo.Accent else Lumo.TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        focusedScale = 1.06f,
        background = if (selected) Lumo.Accent else Lumo.SurfaceHigh,
        focusedBackground = if (selected) Lumo.Accent else Lumo.SurfaceSoft,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Lumo.OnAccent else if (focused) Lumo.TextPrimary else Lumo.TextSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            maxLines = 1
        )
    }
}

/** Barra de progreso fina (0f..1f) con colores del tema. */
@Composable
fun LumoProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = Lumo.Stroke,
    color: Color = Lumo.Accent
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .fillMaxHeight()
                .background(color)
        )
    }
}

private fun progressPercentLabel(progress: Float): String =
    "${(progress.coerceIn(0f, 1f) * 100f).roundToInt()}%"

@Composable
fun Spinner(modifier: Modifier = Modifier, size: Dp = 26.dp) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = Lumo.Accent,
        strokeWidth = 3.dp
    )
}

@Composable
fun LoadingPane(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Spinner(size = 34.dp)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = Lumo.TextSecondary)
        }
    }
}

@Composable
fun StatusBanner(status: LoadStatus, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    when (status) {
        is LoadStatus.Loading -> Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Lumo.AccentSoft)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spinner(size = 18.dp)
            Text(status.message, style = MaterialTheme.typography.bodyMedium, color = Lumo.TextPrimary)
        }
        is LoadStatus.Error -> Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Lumo.Danger.copy(alpha = 0.20f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = Lumo.Danger, modifier = Modifier.size(20.dp))
            Text(status.message, style = MaterialTheme.typography.bodyMedium, color = Lumo.TextPrimary, modifier = Modifier.weight(1f))
            FocusableSurface(onClick = onRetry, shape = RoundedCornerShape(8.dp), background = Lumo.SurfaceHigh, focusedBackground = Lumo.SurfaceSoft, focusedScale = 1.04f) { focused ->
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = if (focused) Lumo.Accent else Lumo.TextPrimary, modifier = Modifier.size(16.dp))
                    Text("Reintentar", style = MaterialTheme.typography.labelLarge, color = if (focused) Lumo.Accent else Lumo.TextPrimary)
                }
            }
        }
        else -> Unit
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionFocusRequester: FocusRequester? = null
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(Lumo.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(30.dp))
            }
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                TvButton(text = actionLabel, onClick = onAction, focusRequester = actionFocusRequester)
            }
        }
    }
}

/** Tarjeta horizontal de canal en vivo para grillas. */
@Composable
fun ChannelCard(
    channel: Channel,
    number: Int,
    epg: EpgNowNext?,
    nowMs: Long,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.height(74.dp),
        shape = RoundedCornerShape(13.dp),
        focusedScale = 1.035f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)).background(Lumo.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = channel.logo,
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                    contentScale = ContentScale.Fit,
                    fallback = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(LumoIcons.LiveTv, contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(22.dp))
                        }
                    }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = number.toString().padStart(2, '0'),
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.Accent,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = Lumo.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Favorito",
                            tint = Lumo.LiveRed,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                val current = epg?.current
                Text(
                    text = current?.title ?: channel.displayGroup,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (current != null) Lumo.TextSecondary else Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (current != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Lumo.Stroke)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(current.progress(nowMs).coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(Lumo.Accent)
                        )
                    }
                }
            }
        }
    }
}

/** Póster vertical 2:3 para películas y series. */
@Composable
fun PosterCard(
    channel: Channel,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    progress: Float? = null,
    onFocused: (() -> Unit)? = null
) {
    Column(modifier = modifier) {
        FocusableSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .then(
                    if (onFocused != null) {
                        Modifier.onFocusChanged { if (it.isFocused) onFocused() }
                    } else Modifier
                ),
            shape = RoundedCornerShape(12.dp),
            focusedScale = 1.06f,
            background = Lumo.SurfaceHigh,
            focusedBackground = Lumo.SurfaceHigh,
            focusRequester = focusRequester
        ) { _ ->
            Box(Modifier.fillMaxSize()) {
                RemoteImage(
                    url = channel.logo,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    fallback = {
                        Box(Modifier.fillMaxSize().background(Lumo.SurfaceHigh), contentAlignment = Alignment.Center) {
                            Icon(kindIcon(channel.kind), contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(30.dp))
                        }
                    }
                )
                if (channel.rating.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xBB05070C))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("★ ${channel.rating.take(3)}", style = MaterialTheme.typography.labelSmall, color = Lumo.Warn)
                    }
                }
                val p = progress
                if (p != null && p >= 0.02f && p <= 0.98f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xBB05070C))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(progressPercentLabel(p), style = MaterialTheme.typography.labelSmall, color = Lumo.TextPrimary)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0x9905070C))
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        LumoProgressBar(fraction = p, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = channel.name,
            style = MaterialTheme.typography.titleSmall,
            color = Lumo.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle ?: channel.year.ifBlank { channel.displayGroup },
            style = MaterialTheme.typography.bodySmall,
            color = Lumo.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Tarjeta compacta horizontal para "Continuar viendo", favoritos y resultados de búsqueda. */
@Composable
fun RecentCard(
    channel: Channel,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    progress: Float? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.width(228.dp).height(86.dp),
        shape = RoundedCornerShape(13.dp),
        focusedScale = 1.045f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxSize().padding(9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(9.dp)).background(Lumo.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = channel.logo,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    fallback = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(kindIcon(channel.kind), contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(22.dp))
                        }
                    }
                )
            }
            val p = progress
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        kindLabel(channel.kind),
                        style = MaterialTheme.typography.labelSmall,
                        color = when (channel.kind) {
                            MediaKind.LIVE -> Lumo.Accent
                            MediaKind.MOVIE -> Lumo.Warn
                            else -> Lumo.SeriesBlue
                        },
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    if (p != null && p >= 0.02f && p <= 0.98f) {
                        Text(
                            progressPercentLabel(p),
                            style = MaterialTheme.typography.labelSmall,
                            color = Lumo.Accent,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val p = progress
        if (p != null && p >= 0.02f && p <= 0.98f) {
            LumoProgressBar(
                fraction = p,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            )
        }
    }
}
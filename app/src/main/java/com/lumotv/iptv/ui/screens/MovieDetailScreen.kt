package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.data.model.MovieInfo
import com.lumotv.iptv.ui.components.InfoPill
import com.lumotv.iptv.ui.components.LumoProgressBar
import com.lumotv.iptv.ui.components.RemoteImage
import com.lumotv.iptv.ui.components.SynopsisOverlay
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** "1:45:30" / "42:10" para mostrar dónde quedaste. */
private fun hms(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600L
    val m = (total % 3600L) / 60L
    val s = total % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Duración legible desde lo que trae la lista ("01:52:10", "112 min", "6730" segundos…). */
private fun durationLabel(raw: String): String {
    val v = raw.trim()
    if (v.isEmpty()) return ""
    val parts = v.split(':')
    if (parts.size in 2..3 && parts.all { p -> p.isNotEmpty() && p.all { it.isDigit() } }) {
        val nums = parts.map { it.toLong() }
        val minutes = if (nums.size == 3) nums[0] * 60 + nums[1] else nums[0]
        if (minutes <= 0) return ""
        return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
    }
    v.toLongOrNull()?.let { secs ->
        val minutes = if (secs > 600) secs / 60 else secs
        if (minutes <= 0) return ""
        return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
    }
    return v.take(14)
}

/**
 * Ficha de una película antes de reproducirla, con el mismo estilo que el detalle de serie:
 * póster, datos, sinopsis y botones. El foco empieza en Reproducir (o Continuar, si quedó
 * a medias), así que OK sigue siendo un solo paso para empezar a ver.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovieDetailScreen(
    movie: Channel,
    progress: PlaybackProgress?,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    favorites: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onAddToFolder: (Channel) -> Unit = {},
    folderPickerOpen: Boolean = false,
    /** Ficha extendida (sinopsis, género, reparto…), si la fuente la ofrece. */
    loadInfo: suspend (Channel) -> MovieInfo? = { null }
) {
    var info by remember(movie.id) { mutableStateOf<MovieInfo?>(null) }
    LaunchedEffect(movie.id) {
        info = try {
            loadInfo(movie)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    val plot = info?.plot?.takeIf { it.isNotBlank() } ?: movie.plot
    val year = movie.year.ifBlank { info?.year.orEmpty() }
    val rating = movie.rating.ifBlank { info?.rating.orEmpty() }
    val playFocus = remember { FocusRequester() }
    val synopsisFocus = remember { FocusRequester() }
    var showSynopsis by remember(movie.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val resumable = progress?.canResume == true

    // Foco inicial en Reproducir/Continuar, con reintentos por si la pantalla aún se arma;
    // también al volver del selector de carpetas.
    LaunchedEffect(movie.id, folderPickerOpen) {
        if (folderPickerOpen) return@LaunchedEffect
        repeat(6) {
            delay(110)
            if (runCatching { playFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
            Column(Modifier.width(196.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Lumo.SurfaceHigh)
                ) {
                    RemoteImage(
                        url = movie.logo,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        fallback = {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(LumoIcons.Movie, contentDescription = null, tint = Lumo.TextMuted, modifier = Modifier.size(44.dp))
                            }
                        }
                    )
                }
                if (progress != null && progress.fraction > 0f) {
                    LumoProgressBar(progress.fraction, Modifier.fillMaxWidth().height(4.dp))
                }
            }
            Spacer(Modifier.width(24.dp))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    movie.name,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    movie.displayGroup,
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.Accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Igual que en las series: la sinopsis se ve al entrar, bajo el nombre.
                if (plot.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        plot,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Lumo.TextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
                val duration = durationLabel(movie.duration.ifBlank { info?.duration.orEmpty() })
                if (year.isNotBlank() || rating.isNotBlank() || duration.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (year.isNotBlank()) InfoPill(year)
                        if (duration.isNotBlank()) InfoPill(duration)
                        if (rating.isNotBlank()) InfoPill("★ ${rating.take(3)}", color = Lumo.Warn)
                    }
                }
                val details = listOfNotNull(
                    info?.genre?.takeIf { it.isNotBlank() }?.let { "Género: $it" },
                    info?.director?.takeIf { it.isNotBlank() }?.let { "Dirección: $it" },
                    info?.cast?.takeIf { it.isNotBlank() }?.let { "Reparto: $it" }
                )
                if (details.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    for (line in details) {
                        Text(
                            line,
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 720.dp)
                        )
                    }
                }
                if (resumable) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Quedaste en ${hms(progress!!.positionMs)} de ${hms(progress.durationMs)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Lumo.TextPrimary
                    )
                }
                Spacer(Modifier.height(16.dp))
                val isFavorite = movie.id in favorites
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvButton(
                        text = if (resumable) "Continuar" else "Reproducir",
                        onClick = onPlay,
                        icon = Icons.Rounded.PlayArrow,
                        primary = true,
                        focusRequester = playFocus
                    )
                    if (resumable) {
                        TvButton(
                            text = "Desde el inicio",
                            onClick = onPlayFromStart,
                            icon = Icons.Rounded.Refresh,
                            primary = false
                        )
                    }
                    TvButton(
                        text = if (isFavorite) "En favoritos ✓" else "Añadir a favoritos",
                        onClick = { onToggleFavorite(movie.id) },
                        icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        primary = false
                    )
                    TvButton(
                        text = "Añadir a carpeta",
                        onClick = { onAddToFolder(movie) },
                        icon = Icons.Rounded.Add,
                        primary = false
                    )
                    if (plot.isNotBlank()) {
                        TvButton(
                            text = "Sinopsis",
                            onClick = { showSynopsis = true },
                            icon = Icons.Rounded.Info,
                            primary = false,
                            focusRequester = synopsisFocus
                        )
                    }
                }
            }
        }
        if (showSynopsis) {
            SynopsisOverlay(
                title = movie.name,
                plot = plot,
                year = year,
                rating = rating,
                onClose = {
                    showSynopsis = false
                    scope.launch {
                        delay(90)
                        runCatching { synopsisFocus.requestFocus() }
                    }
                }
            )
        }
    }
}

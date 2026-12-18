package com.lumotv.iptv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumotv.iptv.CrashLog
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.xtream.XtreamApi
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.LumoBackground
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import com.lumotv.iptv.ui.theme.LumoPalette
import com.lumotv.iptv.ui.theme.LumoTheme
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    repo: CatalogRepository,
    sources: List<PlaylistSource>,
    activeSourceId: String?,
    activeSource: PlaylistSource?,
    catalog: Catalog?,
    status: LoadStatus,
    onAddM3u: () -> Unit,
    onAddXtream: () -> Unit,
    onImportFile: () -> Unit,
    onEditEpg: (PlaylistSource) -> Unit,
    onRetry: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val appContext = LocalContext.current.applicationContext
    var crashRefresh by remember { mutableStateOf(0) }
    val crashText = remember(crashRefresh) { CrashLog.formatForUi(appContext) }
    val paletteId by repo.paletteId.collectAsStateWithLifecycle()
    val progress by repo.progress.collectAsStateWithLifecycle()
    var showWhatsNew by remember { mutableStateOf(false) }
    LaunchedEffect(showWhatsNew) {
        if (!showWhatsNew) {
            delay(170)
            runCatching { firstFocus.requestFocus() }
        }
    }
    if (showWhatsNew) {
        BackHandler { showWhatsNew = false }
        LumoTheme {
            LumoBackground {
                WelcomeScreen(version = CURRENT_VERSION, onStart = { showWhatsNew = false })
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") {
            Column {
                Text("Ajustes", style = MaterialTheme.typography.headlineSmall)
                Text("Administra tus listas y preferencias", style = MaterialTheme.typography.bodySmall, color = Lumo.TextMuted)
            }
        }
        if (status !is LoadStatus.Idle) {
            item(key = "status") { StatusBanner(status, onRetry, Modifier.fillMaxWidth()) }
        }
        item(key = "lists-title") {
            Text("TUS LISTAS", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted, modifier = Modifier.padding(top = 6.dp))
        }
        itemsIndexed(sources, key = { _, s -> s.id }) { index, s ->
            val isActive = s.id == (activeSourceId ?: sources.firstOrNull()?.id)
            SourceRow(
                source = s,
                isActive = isActive,
                catalog = if (isActive) catalog else null,
                confirmDelete = confirmDelete == s.id,
                focusRequester = if (index == 0) firstFocus else null,
                onActivate = {
                    confirmDelete = null
                    repo.setActiveSource(s.id)
                },
                onRefresh = {
                    confirmDelete = null
                    if (!isActive) repo.setActiveSource(s.id)
                    repo.loadActive(true)
                },
                onEpg = {
                    confirmDelete = null
                    onEditEpg(s)
                },
                onDelete = {
                    if (confirmDelete == s.id) {
                        confirmDelete = null
                        repo.removeSource(s.id)
                    } else {
                        confirmDelete = s.id
                    }
                }
            )
        }
        if (sources.isEmpty()) {
            item(key = "no-sources") {
                Text("Aún no tienes listas. Agrega la primera aquí abajo 👇", style = MaterialTheme.typography.bodyMedium)
            }
        }
        item(key = "add-buttons") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                TvButton("Lista M3U (URL)", onAddM3u, icon = Icons.Rounded.Add, focusRequester = if (sources.isEmpty()) firstFocus else null)
                TvButton("Xtream Codes", onAddXtream, icon = Icons.Rounded.Add, primary = false)
                TvButton("Archivo .m3u", onImportFile, icon = Icons.Rounded.Add, primary = false)
            }
        }
        item(key = "appearance") {
            Column(
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("APARIENCIA", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted)
                Text("Color de acento de la interfaz", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Lumo.palettes.chunked(4).forEach { rowPalettes ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowPalettes.forEach { palette ->
                                PaletteChip(
                                    palette = palette,
                                    active = paletteId == palette.id,
                                    onClick = { repo.setPalette(palette.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "data-title") {
            Text("DATOS", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted, modifier = Modifier.padding(top = 8.dp))
        }
        item(key = "data-buttons") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton("Actualizar lista", { repo.loadActive(true) }, icon = Icons.Rounded.Refresh, primary = false)
                    TvButton("Borrar progreso", { repo.clearAllProgress() }, icon = Icons.Rounded.Delete, primary = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton("Limpiar historial", { repo.clearRecents() }, icon = Icons.Rounded.Delete, primary = false)
                    TvButton("Borrar favoritos", { repo.clearFavorites() }, icon = Icons.Rounded.Delete, primary = false)
                }
                if (progress.isNotEmpty()) {
                    Text(
                        "${progress.size} ${if (progress.size == 1) "título" else "títulos"} con progreso guardado",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextSecondary
                    )
                }
            }
        }
        item(key = "about") {
            Column(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Lumo.Surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Acerca de Lumo TV", style = MaterialTheme.typography.titleMedium)
                Text("Cliente IPTV para Android TV / Google TV · versión $CURRENT_VERSION", style = MaterialTheme.typography.bodyMedium)
                Text("Listas M3U · Xtream Codes · EPG XMLTV · Reproductor ExoPlayer (Media3): HLS / TS / MP4 · Solo streaming directo HTTP/HTTPS, sin P2P", style = MaterialTheme.typography.bodySmall)
                Text("Lumo TV es solo un reproductor: no incluye, vende ni distribuye listas ni contenido. Tú agregas tus propias listas o cuentas.", style = MaterialTheme.typography.bodySmall)
                Text("Tus listas y credenciales se guardan solo en este televisor.", style = MaterialTheme.typography.bodySmall)
                TvButton(
                    "Ver novedades",
                    { showWhatsNew = true },
                    icon = Icons.Rounded.Info,
                    primary = false,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (crashText != null) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Último cierre inesperado", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted)
                        Text(
                            crashText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Lumo.TextSecondary,
                            maxLines = 9,
                            overflow = TextOverflow.Ellipsis
                        )
                        FocusableSurface(
                            onClick = {
                                CrashLog.clear(appContext)
                                crashRefresh++
                            },
                            shape = RoundedCornerShape(10.dp),
                            focusedScale = 1.05f,
                            background = Lumo.SurfaceSoft,
                            focusedBackground = Lumo.SurfaceSoft,
                            borderColor = Lumo.Accent
                        ) { focused ->
                            Text(
                                "Borrar aviso",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (focused) Lumo.Accent else Lumo.TextSecondary,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteChip(
    palette: LumoPalette,
    active: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    FocusableSurface(
        onClick = onClick,
        shape = shape,
        focusedScale = 1.06f,
        background = if (active) Lumo.AccentSoft else Lumo.SurfaceHigh,
        focusedBackground = if (active) Lumo.AccentSoft else Lumo.SurfaceSoft,
        borderColor = Lumo.Accent
    ) { focused ->
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep))),
                contentAlignment = Alignment.Center
            ) {
                if (active) {
                    Text(
                        "✓",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onAccent
                    )
                }
            }
            Text(
                palette.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) Lumo.Accent else if (focused) Lumo.TextPrimary else Lumo.TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SourceRow(
    source: PlaylistSource,
    isActive: Boolean,
    catalog: Catalog?,
    confirmDelete: Boolean,
    focusRequester: FocusRequester? = null,
    onActivate: () -> Unit,
    onRefresh: () -> Unit,
    onEpg: () -> Unit,
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isActive) Lumo.SurfaceHigh else Lumo.Surface)
            .border(if (isActive) 1.5.dp else 1.dp, if (isActive) Lumo.AccentDeep else Lumo.Stroke, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Lumo.SurfaceSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (source.type == SourceType.XTREAM) LumoIcons.Movie else LumoIcons.LiveTv,
                    contentDescription = null,
                    tint = Lumo.Accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        source.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActive) {
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Lumo.AccentSoft).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("ACTIVA", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                        }
                    }
                }
                Text(
                    if (source.type == SourceType.XTREAM) "Xtream Codes · ${XtreamApi.normalizeServer(source.url)}"
                    else "M3U · ${source.url.take(80)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isActive && catalog != null) {
                    Text(
                        "${catalog.live.size} canales · ${catalog.movies.size} películas · ${catalog.series.size} series" +
                            if (source.epgUrl.isNotBlank()) " · EPG propio" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextSecondary
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isActive) SmallButton("Activar", Icons.Rounded.Refresh, onActivate, primary = true, focusRequester = focusRequester)
            if (isActive) SmallButton("Actualizar", Icons.Rounded.Refresh, onRefresh, primary = true, focusRequester = focusRequester)
            SmallButton(if (source.epgUrl.isBlank()) "Agregar EPG" else "Editar EPG", null, onEpg)
            SmallButton(if (confirmDelete) "¿Confirmar borrar?" else "Eliminar", Icons.Rounded.Delete, onDelete, danger = confirmDelete)
        }
    }
}

@Composable
private fun SmallButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    primary: Boolean = false,
    danger: Boolean = false,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        focusRequester = focusRequester,
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.05f,
        background = if (primary) Lumo.Accent else Lumo.SurfaceSoft,
        focusedBackground = if (primary) Lumo.Accent else if (danger) Color(0x33FF5C7A) else Lumo.SurfaceSoft,
        borderColor = if (danger) Lumo.Danger else Lumo.Accent
    ) { focused ->
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (primary) Lumo.OnAccent else if (danger && focused) Lumo.Danger else if (focused) Lumo.Accent else Lumo.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (primary) Lumo.OnAccent else if (danger) (if (focused) Lumo.Danger else Lumo.TextSecondary) else if (focused) Lumo.Accent else Lumo.TextPrimary
            )
        }
    }
}
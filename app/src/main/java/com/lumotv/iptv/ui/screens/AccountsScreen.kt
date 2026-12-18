package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.xtream.XtreamApi
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import kotlinx.coroutines.delay

@Composable
fun AccountsScreen(
    sources: List<PlaylistSource>,
    activeSourceId: String?,
    catalog: Catalog?,
    status: LoadStatus,
    onSelect: (String) -> Unit,
    onAddM3u: () -> Unit,
    onAddXtream: () -> Unit,
    onGoSettings: () -> Unit,
    onRetry: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val effectiveActiveId = activeSourceId ?: sources.firstOrNull()?.id
    val activeIndex = sources.indexOfFirst { it.id == effectiveActiveId }.coerceAtLeast(0)

    LaunchedEffect(effectiveActiveId, sources.size) {
        delay(170)
        if (sources.isNotEmpty()) {
            runCatching { listState.scrollToItem(activeIndex) }
            delay(40)
        }
        runCatching { firstFocus.requestFocus() }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Text("Cuentas", style = MaterialTheme.typography.headlineSmall)
        Text("Elige la cuenta con la que quieres navegar", style = MaterialTheme.typography.bodySmall, color = Lumo.TextMuted)
        if (status !is LoadStatus.Idle) {
            StatusBanner(status, onRetry, Modifier.fillMaxWidth().padding(top = 10.dp))
        }
        if (sources.isEmpty()) {
            EmptyState(
                icon = LumoIcons.LiveTv,
                title = "Aún no tienes cuentas",
                message = "Agrega una cuenta Xtream Codes o una lista M3U para empezar a ver TV.",
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(sources, key = { _, s -> s.id }) { idx, source ->
                    val isActive = source.id == effectiveActiveId
                    val activeCatalog = if (isActive && catalog?.sourceId == source.id) catalog else null
                    AccountRow(
                        source = source,
                        isActive = isActive,
                        catalog = activeCatalog,
                        status = status,
                        onClick = { onSelect(source.id) },
                        focusRequester = if (idx == activeIndex) firstFocus else null
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvButton(
                text = "Agregar Xtream Codes",
                onClick = onAddXtream,
                icon = Icons.Rounded.Add,
                primary = true,
                focusRequester = if (sources.isEmpty()) firstFocus else null
            )
            TvButton(
                text = "Agregar lista M3U",
                onClick = onAddM3u,
                icon = Icons.Rounded.Add,
                primary = false
            )
            TvButton(
                text = "Administrar en Ajustes",
                onClick = onGoSettings,
                icon = Icons.Rounded.Settings,
                primary = false
            )
        }
    }
}

@Composable
private fun AccountRow(
    source: PlaylistSource,
    isActive: Boolean,
    catalog: Catalog?,
    status: LoadStatus,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        focusedScale = 1.015f,
        background = if (isActive) Lumo.SurfaceHigh else Lumo.Surface,
        focusedBackground = if (isActive) Lumo.SurfaceHigh else Lumo.SurfaceSoft,
        borderColor = Lumo.Accent,
        focusRequester = focusRequester
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (source.type == SourceType.XTREAM) LumoIcons.Movie else LumoIcons.LiveTv,
                    contentDescription = null,
                    tint = if (focused) Lumo.OnAccent else Lumo.Accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                    accountDetail(source),
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                when {
                    !isActive -> Text(
                        "OK para usar esta cuenta",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (focused) Lumo.Accent else Lumo.TextSecondary
                    )
                    catalog != null -> Text(
                        "${catalog.live.size} canales en vivo · ${catalog.movies.size} películas · ${catalog.series.size} series",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    status is LoadStatus.Loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Spinner(size = 14.dp)
                        Text("Cargando esta cuenta…", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary)
                    }
                    status is LoadStatus.Error -> Text(
                        "No se pudo cargar esta cuenta · revisa la conexión",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.Danger,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    else -> Text("Cuenta activa", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary)
                }
            }
            if (isActive) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Cuenta activa",
                    tint = Lumo.Accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun accountDetail(source: PlaylistSource): String = when (source.type) {
    SourceType.XTREAM -> listOfNotNull(
        "Xtream Codes",
        XtreamApi.normalizeServer(source.url).takeIf { it.isNotBlank() },
        source.username.takeIf { it.isNotBlank() }?.let { "Usuario: $it" }
    ).joinToString(" · ")
    SourceType.M3U -> listOfNotNull(
        "Lista M3U",
        source.url.substringBefore('?').takeIf { it.isNotBlank() }?.take(90)
    ).joinToString(" · ")
}

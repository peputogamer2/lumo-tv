package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.components.Spinner
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(
    query: String,
    kind: MediaKind?,
    catalog: Catalog?,
    favorites: Set<String>,
    onOpen: (Channel) -> Unit,
    onEditQuery: () -> Unit,
    progress: Map<String, PlaybackProgress> = emptyMap()
) {
    // La búsqueda se recalcula en segundo plano al cambiar query, catálogo o alcance.
    // null = calculando (se muestra el spinner); nunca bloquea el hilo principal.
    val results by produceState<List<SearchGroup>?>(initialValue = null, catalog, query, kind) {
        value = null
        value = withContext(Dispatchers.Default) {
            SearchEngine.search(catalog?.channels.orEmpty(), query, kind)
        }
    }
    val queryFocus = remember { FocusRequester() }
    val emptyActionFocus = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val blankQuery = query.isBlank()

    // Foco inicial D-pad: en la caja de búsqueda, o en el botón de escribir si aún no hay query.
    // No se re-ejecuta al llegar resultados para no robar el foco si el usuario ya bajó a la grilla.
    LaunchedEffect(query) {
        delay(140)
        val target = if (blankQuery) emptyActionFocus else queryFocus
        runCatching { target.requestFocus() }
    }

    val scopeLabel = when (kind) {
        MediaKind.LIVE -> "canales"
        MediaKind.MOVIE -> "películas"
        MediaKind.SERIES -> "series"
        else -> "todo"
    }
    val loaded = results
    val total = loaded?.sumOf { it.total } ?: 0

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Buscar", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (loaded == null) {
                        "Resultados en $scopeLabel · buscando…"
                    } else {
                        "Resultados en $scopeLabel · $total encontrados"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FocusableSurface(
                onClick = onEditQuery,
                modifier = Modifier.width(360.dp),
                shape = RoundedCornerShape(12.dp),
                background = Lumo.Surface,
                focusedBackground = Lumo.SurfaceHigh,
                focusedScale = 1.03f,
                focusRequester = queryFocus
            ) { _ ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(18.dp))
                    Text(
                        query.ifBlank { "Escribe para buscar…" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text("Editar", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        when {
            blankQuery -> EmptyState(
                icon = Icons.Rounded.Search,
                title = "Escribe algo para buscar",
                message = "Abre el teclado en pantalla y escribe el nombre de un canal, película o serie.",
                actionLabel = "Escribir búsqueda",
                onAction = onEditQuery,
                actionFocusRequester = emptyActionFocus
            )
            loaded == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Spinner(size = 34.dp)
            }
            loaded.isEmpty() -> EmptyState(
                icon = Icons.Rounded.Search,
                title = "Sin resultados",
                message = "No encontramos nada para “$query”. Prueba con otra palabra.",
                actionLabel = "Cambiar búsqueda",
                onAction = onEditQuery
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(228.dp),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
                loaded.forEachIndexed { groupIndex, group ->
                    item(
                        key = "header_${group.kind.name}",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        SearchGroupHeader(group)
                    }
                    itemsIndexed(
                        items = group.items,
                        key = { _, ch -> "${group.kind.name}:${ch.id}" }
                    ) { index, ch ->
                        RecentCard(
                            channel = ch,
                            subtitle = ch.displayGroup,
                            onClick = { onOpen(ch) },
                            modifier = Modifier.fillMaxWidth(),
                            focusRequester = if (groupIndex == 0 && index == 0) firstResult else null,
                            progress = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchGroupHeader(group: SearchGroup) {
    val title = when (group.kind) {
        MediaKind.LIVE -> "Canales en vivo"
        MediaKind.MOVIE -> "Películas"
        MediaKind.SERIES -> "Series"
        MediaKind.EPISODE -> "Episodios"
    }
    val count = when {
        group.total > group.items.size -> "${group.total} resultados, mostrando ${group.items.size}"
        group.total == 1 -> "1 resultado"
        else -> "${group.total} resultados"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = Lumo.TextPrimary,
            maxLines = 1
        )
        Text(
            "· $count",
            style = MaterialTheme.typography.bodySmall,
            color = Lumo.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    query: String,
    kind: MediaKind?,
    catalog: Catalog?,
    favorites: Set<String>,
    onOpen: (Channel) -> Unit,
    onEditQuery: () -> Unit
) {
    val results = remember(catalog, query, kind) {
        val q = query.trim().lowercase()
        if (q.isEmpty() || catalog == null) emptyList() else {
            val base = if (kind != null) catalog.ofKind(kind) else catalog.channels
            base.asSequence()
                .filter { it.name.lowercase().contains(q) || it.displayGroup.lowercase().contains(q) }
                .take(300)
                .toList()
        }
    }
    val queryFocus = remember { FocusRequester() }
    LaunchedEffect(query) {
        delay(140)
        runCatching { queryFocus.requestFocus() }
    }
    val scopeLabel = when (kind) {
        MediaKind.LIVE -> "canales"
        MediaKind.MOVIE -> "películas"
        MediaKind.SERIES -> "series"
        else -> "todo"
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Buscar", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Resultados en $scopeLabel · ${results.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextMuted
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
        if (results.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Search,
                title = "Sin resultados",
                message = "No encontramos nada para “$query”. Prueba con otra palabra.",
                actionLabel = "Cambiar búsqueda",
                onAction = onEditQuery
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(228.dp),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
                itemsIndexed(results, key = { _, c -> c.id }) { _, ch ->
                    RecentCard(
                        channel = ch,
                        subtitle = ch.displayGroup,
                        onClick = { onOpen(ch) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
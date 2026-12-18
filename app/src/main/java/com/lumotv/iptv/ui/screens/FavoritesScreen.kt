package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay

@Composable
fun FavoritesScreen(
    catalog: Catalog?,
    favorites: Set<String>,
    onOpen: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onGoLive: () -> Unit,
    progress: Map<String, PlaybackProgress> = emptyMap()
) {
    val items = remember(catalog, favorites) {
        catalog?.let { c -> favorites.mapNotNull { c.byId[it] } }.orEmpty().filter { it.kind != MediaKind.EPISODE }
    }
    val firstFocus = remember { FocusRequester() }
    val emptyActionFocus = remember { FocusRequester() }

    LaunchedEffect(items.size) {
        delay(170)
        runCatching { (if (items.isEmpty()) emptyActionFocus else firstFocus).requestFocus() }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Text("Favoritos", style = MaterialTheme.typography.headlineSmall)
        Text(
            "${items.size} guardados · marca con ♥ desde el reproductor",
            style = MaterialTheme.typography.bodySmall,
            color = Lumo.TextMuted
        )
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.FavoriteBorder,
                title = "Aún no tienes favoritos",
                message = "Reproduce algo y pulsa OK → Favorito, o mantén tus canales preferidos a mano desde el reproductor.",
                actionLabel = "Explorar TV en vivo",
                onAction = onGoLive,
                actionFocusRequester = emptyActionFocus
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
                itemsIndexed(items, key = { _, c -> c.id }) { index, ch ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        RecentCard(
                            channel = ch,
                            subtitle = ch.displayGroup,
                            onClick = { onOpen(ch) },
                            focusRequester = if (index == 0) firstFocus else null,
                            progress = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
                        )
                        FocusableSurface(
                            onClick = { onToggleFavorite(ch.id) },
                            shape = RoundedCornerShape(11.dp),
                            background = Lumo.SurfaceHigh,
                            focusedBackground = Color(0x33FF5C7A),
                            borderColor = Lumo.Danger,
                            focusedScale = 1.05f
                        ) { focused ->
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (focused) Lumo.Danger else Lumo.TextSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    "Quitar",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (focused) Lumo.Danger else Lumo.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
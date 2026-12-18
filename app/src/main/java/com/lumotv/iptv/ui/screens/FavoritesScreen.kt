package com.lumotv.iptv.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.Folder
import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaybackProgress
import com.lumotv.iptv.data.model.SectionRef
import com.lumotv.iptv.ui.FavoritesTab
import com.lumotv.iptv.ui.FavoritesUiState
import com.lumotv.iptv.ui.components.CategoryChip
import com.lumotv.iptv.ui.components.ChannelCard
import com.lumotv.iptv.ui.components.EmptyState
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.FolderQuickCard
import com.lumotv.iptv.ui.components.PosterCard
import com.lumotv.iptv.ui.components.RecentCard
import com.lumotv.iptv.ui.theme.Lumo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Centro de acceso rápido de Favoritos: pestañas Todos / Canales / Películas / Series con
 * contadores, secciones favoritas, tarjetas adecuadas por tipo y botón "Quitar" enfocable.
 * La pestaña activa y el scroll viven en [FavoritesUiState] (por cuenta) para conservarse
 * al volver de una reproducción o del detalle de una serie.
 */
@Composable
fun FavoritesScreen(
    catalog: Catalog?,
    favorites: Set<String>,
    onOpen: (Channel) -> Unit,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onGoLive: () -> Unit,
    progress: Map<String, PlaybackProgress> = emptyMap(),
    favoriteSections: Set<String> = emptySet(),
    onGoMovies: () -> Unit = {},
    onGoSeries: () -> Unit = {},
    onOpenFavoriteSection: (SectionRef) -> Unit = {},
    favoriteFolders: Set<String> = emptySet(),
    folders: List<Folder> = emptyList(),
    onOpenFolder: (String) -> Unit = {},
    uiState: FavoritesUiState = remember { FavoritesUiState() }
) {
    val ui = uiState
    val allItems = remember(catalog, favorites) {
        catalog?.let { c ->
            favorites.mapNotNull { c.byId[it] }
                .filter { it.kind != MediaKind.EPISODE }
                .sortedWith(
                    compareBy<Channel> {
                        when (it.kind) {
                            MediaKind.LIVE -> 0
                            MediaKind.MOVIE -> 1
                            MediaKind.SERIES -> 2
                            else -> 3
                        }
                    }.thenBy { it.name.lowercase() }
                )
        }.orEmpty()
    }
    val liveItems = remember(allItems) { allItems.filter { it.kind == MediaKind.LIVE } }
    val movieItems = remember(allItems) { allItems.filter { it.kind == MediaKind.MOVIE } }
    val seriesItems = remember(allItems) { allItems.filter { it.kind == MediaKind.SERIES } }
    val tabItems = when (ui.tab) {
        FavoritesTab.ALL -> allItems
        FavoritesTab.LIVE -> liveItems
        FavoritesTab.MOVIE -> movieItems
        FavoritesTab.SERIES -> seriesItems
    }
    val sectionEntries = remember(favoriteSections, catalog?.sourceId) {
        favoriteSectionEntries(favoriteSections, catalog?.sourceId)
    }
    val favoriteFolderItems = remember(folders, favoriteFolders) {
        folders.filter { it.id in favoriteFolders }.sortedBy { it.name.lowercase() }
    }

    val emptyActionFocus = remember { FocusRequester() }
    val firstItemFocus = remember { FocusRequester() }
    val restoreItemFocus = remember { FocusRequester() }
    val neighborFocus = remember { FocusRequester() }
    val activeTabFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var pendingFocusIndex by remember { mutableStateOf<Int?>(null) }
    val initialIndex = remember {
        if (ui.pendingGridReset) 0 else ui.gridState.firstVisibleItemIndex
    }
    val entryTarget = remember { if (initialIndex == 0) firstItemFocus else restoreItemFocus }
    var entryFocusDone by remember { mutableStateOf(false) }

    // Reinicio de grilla pedido desde un acceso rápido (Inicio / sección favorita).
    LaunchedEffect(Unit) {
        if (ui.pendingGridReset) {
            ui.pendingGridReset = false
            runCatching { ui.gridState.scrollToItem(0) }
        }
    }

    // Foco inicial al entrar: primera tarjeta visible (o acción del estado vacío). No se
    // re-ejecuta al quitar un favorito para no robar el foco mientras el usuario navega.
    LaunchedEffect(ui.tab, tabItems.size) {
        if (tabItems.isEmpty()) {
            entryFocusDone = true
            delay(160)
            runCatching { emptyActionFocus.requestFocus() }
        } else if (!entryFocusDone) {
            entryFocusDone = true
            delay(180)
            runCatching { entryTarget.requestFocus() }.onFailure {
                runCatching { activeTabFocus.requestFocus() }
            }
        }
    }

    fun selectTab(next: FavoritesTab) {
        ui.tab = next
        scope.launch {
            runCatching { ui.gridState.scrollToItem(0) }
            delay(150)
            val count = when (next) {
                FavoritesTab.ALL -> allItems.size
                FavoritesTab.LIVE -> liveItems.size
                FavoritesTab.MOVIE -> movieItems.size
                FavoritesTab.SERIES -> seriesItems.size
            }
            if (count > 0) runCatching { firstItemFocus.requestFocus() }
        }
    }

    fun removeFavorite(ch: Channel) {
        // La tarjeta enfocada desaparece: guardar el índice vecino (siguiente o anterior) para
        // enfocarlo cuando la grilla se recomponga; solo si no quedan tarjetas se cae al estado
        // vacío o a la pestaña activa.
        val index = tabItems.indexOfFirst { it.id == ch.id }
        if (tabItems.size > 1 && index >= 0) {
            pendingFocusIndex = if (index < tabItems.lastIndex) index else index - 1
        }
        onToggleFavorite(ch.id)
    }

    LaunchedEffect(tabItems.size, pendingFocusIndex) {
        val target = pendingFocusIndex ?: return@LaunchedEffect
        delay(110)
        if (tabItems.isEmpty()) {
            runCatching { emptyActionFocus.requestFocus() }.onFailure {
                runCatching { activeTabFocus.requestFocus() }
            }
        } else {
            runCatching { neighborFocus.requestFocus() }.onFailure {
                runCatching { activeTabFocus.requestFocus() }
            }
        }
        pendingFocusIndex = null
    }

    fun openItem(ch: Channel) {
        if (ch.kind == MediaKind.SERIES) {
            onOpen(ch)
        } else {
            // Zapping limitado a la sección mostrada: solo los favoritos del mismo tipo.
            val queue = if (ch.kind == MediaKind.LIVE) liveItems else movieItems
            val idx = queue.indexOfFirst { it.id == ch.id }.coerceAtLeast(0)
            onPlay(ch, queue.ifEmpty { listOf(ch) }, idx)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Text("Favoritos", style = MaterialTheme.typography.headlineSmall)
        Text(
            if (allItems.size == 1) "1 guardado · OK para abrir · «Quitar» para sacarlo de favoritos"
            else "${allItems.size} guardados · OK para abrir · «Quitar» para sacarlo de favoritos",
            style = MaterialTheme.typography.bodySmall,
            color = Lumo.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))

        if (favoriteFolderItems.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Carpetas favoritas",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Text(
                        "OK para abrir",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextMuted,
                        maxLines = 1
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(favoriteFolderItems, key = { "favfolder-${it.id}" }) { folder ->
                        FolderQuickCard(
                            folder = folder,
                            favorite = true,
                            onClick = { onOpenFolder(folder.id) },
                            modifier = Modifier.width(196.dp).height(62.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        if (sectionEntries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Secciones favoritas",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Text(
                        "OK para abrir",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextMuted,
                        maxLines = 1
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(sectionEntries, key = { it.key }) { entry ->
                        FavoriteSectionQuickCard(entry = entry, onClick = { onOpenFavoriteSection(entry.ref) })
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FavTabChip("Todos", allItems.size, ui.tab == FavoritesTab.ALL, activeTabFocus) { selectTab(FavoritesTab.ALL) }
            FavTabChip("Canales", liveItems.size, ui.tab == FavoritesTab.LIVE, activeTabFocus) { selectTab(FavoritesTab.LIVE) }
            FavTabChip("Películas", movieItems.size, ui.tab == FavoritesTab.MOVIE, activeTabFocus) { selectTab(FavoritesTab.MOVIE) }
            FavTabChip("Series", seriesItems.size, ui.tab == FavoritesTab.SERIES, activeTabFocus) { selectTab(FavoritesTab.SERIES) }
        }
        Spacer(Modifier.height(8.dp))

        if (tabItems.isEmpty()) {
            // El estado vacío depende de la pestaña activa (no siempre "Ver TV en vivo") y
            // unifica la copia con el botón real del reproductor: «Añadir a favoritos».
            val title: String
            val message: String
            val actionLabel: String
            val action: () -> Unit
            when (ui.tab) {
                FavoritesTab.ALL -> {
                    title = "Aún no tienes favoritos"
                    message = "Reproduce un canal, película o serie y pulsa «Añadir a favoritos» para verlo aquí."
                    actionLabel = "Ver TV en vivo"
                    action = onGoLive
                }
                FavoritesTab.LIVE -> {
                    title = "Sin canales favoritos"
                    message = "Mientras ves un canal, pulsa «Añadir a favoritos» para guardarlo aquí."
                    actionLabel = "Ver TV en vivo"
                    action = onGoLive
                }
                FavoritesTab.MOVIE -> {
                    title = "Sin películas favoritas"
                    message = "Mientras ves una película, pulsa «Añadir a favoritos» para guardarla aquí."
                    actionLabel = "Ver películas"
                    action = onGoMovies
                }
                FavoritesTab.SERIES -> {
                    title = "Sin series favoritas"
                    message = "En el detalle de una serie, pulsa «Añadir a favoritos» para guardarla aquí."
                    actionLabel = "Ver series"
                    action = onGoSeries
                }
            }
            EmptyState(
                icon = Icons.Rounded.FavoriteBorder,
                title = title,
                message = message,
                actionLabel = actionLabel,
                onAction = action,
                actionFocusRequester = emptyActionFocus,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        } else {
            FavoritesGrid(
                tab = ui.tab,
                items = tabItems,
                catalog = catalog,
                progress = progress,
                gridState = ui.gridState,
                firstItemFocus = firstItemFocus,
                restoreItemFocus = restoreItemFocus,
                neighborFocus = neighborFocus,
                pendingFocusIndex = pendingFocusIndex,
                restoreIndex = initialIndex,
                onOpen = { openItem(it) },
                onRemove = { removeFavorite(it) },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
    }
}

@Composable
private fun FavTabChip(
    label: String,
    count: Int,
    selected: Boolean,
    activeTabFocus: FocusRequester,
    onClick: () -> Unit
) {
    CategoryChip(
        label = "$label · $count",
        selected = selected,
        onClick = onClick,
        focusRequester = if (selected) activeTabFocus else null
    )
}

@Composable
private fun FavoriteSectionQuickCard(
    entry: FavoriteSectionEntry,
    onClick: () -> Unit
) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.width(196.dp).height(50.dp),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.04f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = if (focused) Lumo.Accent else Lumo.LiveRed,
                modifier = Modifier.size(16.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    entry.typeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Lumo.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FavoritesGrid(
    tab: FavoritesTab,
    items: List<Channel>,
    catalog: Catalog?,
    progress: Map<String, PlaybackProgress>,
    gridState: LazyGridState,
    firstItemFocus: FocusRequester,
    restoreItemFocus: FocusRequester,
    neighborFocus: FocusRequester,
    pendingFocusIndex: Int?,
    restoreIndex: Int,
    onOpen: (Channel) -> Unit,
    onRemove: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(20_000)
            value = System.currentTimeMillis()
        }
    }
    val cellWidth = when (tab) {
        FavoritesTab.MOVIE, FavoritesTab.SERIES -> 124.dp
        FavoritesTab.ALL -> 160.dp
        FavoritesTab.LIVE -> 220.dp
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(cellWidth),
        state = gridState,
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
    ) {
        itemsIndexed(items, key = { _, c -> c.id }) { index, ch ->
            val requester = when {
                pendingFocusIndex == index -> neighborFocus
                index == 0 -> firstItemFocus
                index == restoreIndex -> restoreItemFocus
                else -> null
            }
            val prog = progress[ch.id]?.fraction?.takeIf { it >= 0.02f && it <= 0.98f }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    // Películas y series: póster con progreso (también dentro de "Todos").
                    ch.kind == MediaKind.MOVIE || ch.kind == MediaKind.SERIES -> PosterCard(
                        channel = ch,
                        subtitle = ch.displayGroup,
                        onClick = { onOpen(ch) },
                        modifier = Modifier.fillMaxWidth(),
                        focusRequester = requester,
                        progress = prog
                    )
                    tab == FavoritesTab.LIVE -> ChannelCard(
                        channel = ch,
                        number = index + 1,
                        epg = catalog?.epg?.get(ch.tvgId),
                        nowMs = now,
                        isFavorite = true,
                        onClick = { onOpen(ch) },
                        modifier = Modifier.fillMaxWidth(),
                        focusRequester = requester
                    )
                    // Canales en "Todos": tarjeta horizontal compacta.
                    else -> RecentCard(
                        channel = ch,
                        subtitle = ch.displayGroup,
                        onClick = { onOpen(ch) },
                        modifier = Modifier.fillMaxWidth(),
                        focusRequester = requester,
                        progress = prog
                    )
                }
                RemoveButton(onClick = { onRemove(ch) })
            }
        }
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    FocusableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.04f,
        background = Lumo.SurfaceHigh,
        focusedBackground = Lumo.Danger.copy(alpha = 0.22f),
        borderColor = Lumo.Danger
    ) { focused ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = if (focused) Lumo.Danger else Lumo.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Quitar",
                style = MaterialTheme.typography.labelLarge,
                color = if (focused) Lumo.Danger else Lumo.TextSecondary,
                maxLines = 1
            )
        }
    }
}

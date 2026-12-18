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

@Composable
fun HomeScreen(
    catalog: Catalog?,
    sources: List<PlaylistSource>,
    activeSourceId: String?,
    status: LoadStatus,
    recents: List<Channel>,
    progress: Map<String, PlaybackProgress>,
    onOpen: (Channel) -> Unit,
    onPlay: (Channel, List<Channel>, Int) -> Unit,
    onNavigate: (Route) -> Unit,
    onAddM3u: () -> Unit,
    onAddXtream: () -> Unit,
    onSwitchSource: (String) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    favorites: Set<String> = emptySet(),
    favoriteSections: Set<String> = emptySet(),
    onOpenFavorites: (FavoritesTab) -> Unit = { onNavigate(Route.Favorites) },
    onOpenFavoriteSection: (SectionRef) -> Unit = {},
    updateAvailable: AppRelease? = null,
    updateDownloading: Boolean = false,
    onUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    folders: List<Folder> = emptyList(),
    favoriteFolders: Set<String> = emptySet(),
    onOpenFolder: (String) -> Unit = {},
    onToggleFolderFavorite: (String) -> Unit = {},
    homeState: HomeUiState = remember { HomeUiState() },
    exitHint: Boolean = false
) {
    Box(Modifier.fillMaxSize().padding(horizontal = Dimens.ScreenPad, vertical = 20.dp)) {
        when {
            sources.isEmpty() -> Onboarding(onAddM3u, onAddXtream)
            catalog == null && status is LoadStatus.Loading -> LoadingPane(status.message)
            catalog == null && status is LoadStatus.Error -> ErrorPanel(
                status = status,
                onRetry = onRetry,
                onGoSettings = { onNavigate(Route.Settings) }
            )
            catalog == null -> LoadingPane("Preparando tu TV…")
            catalog.live.isEmpty() && catalog.movies.isEmpty() && catalog.series.isEmpty() && status !is LoadStatus.Loading ->
                EmptyCatalog(onGoSettings = { onNavigate(Route.Settings) })
            else -> HomeContent(
                catalog = catalog,
                sources = sources,
                activeSourceId = activeSourceId,
                recents = recents,
                progress = progress,
                status = status,
                onOpen = onOpen,
                onPlay = onPlay,
                onNavigate = onNavigate,
                onSwitchSource = onSwitchSource,
                onSearch = onSearch,
                onRetry = onRetry,
                favorites = favorites,
                favoriteSections = favoriteSections,
                onOpenFavorites = onOpenFavorites,
                onOpenFavoriteSection = onOpenFavoriteSection,
                updateAvailable = updateAvailable,
                updateDownloading = updateDownloading,
                onUpdate = onUpdate,
                onDismissUpdate = onDismissUpdate,
                folders = folders,
                favoriteFolders = favoriteFolders,
                onOpenFolder = onOpenFolder,
                onToggleFolderFavorite = onToggleFolderFavorite,
                homeState = homeState
            )
        }
        // Aviso visible mientras se espera la segunda pulsación de Atrás en Inicio.
        if (exitHint) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Lumo.SurfaceHigh)
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text(
                    "Pulsa Atrás otra vez para salir",
                    style = MaterialTheme.typography.labelLarge,
                    color = Lumo.TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun Onboarding(onAddM3u: () -> Unit, onAddXtream: () -> Unit) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { firstFocus.requestFocus() }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text("Bienvenido a Lonco IPTV", style = MaterialTheme.typography.headlineMedium, color = Lumo.Accent)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tu televisión, tus listas. Agrega una lista M3U o una cuenta Xtream Codes y empieza a ver en segundos.",
            style = MaterialTheme.typography.bodyLarge,
            color = Lumo.TextSecondary,
            modifier = Modifier.widthIn(max = 640.dp)
        )
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BigActionCard(
                title = "Lista M3U",
                subtitle = "Pega la URL de tu lista (get.php o .m3u)",
                icon = LumoIcons.LiveTv,
                onClick = onAddM3u,
                modifier = Modifier.width(320.dp),
                focusRequester = firstFocus
            )
            BigActionCard(
                title = "Xtream Codes",
                subtitle = "Servidor + usuario + contraseña",
                icon = LumoIcons.Movie,
                onClick = onAddXtream,
                modifier = Modifier.width(320.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            "También puedes importar un archivo .m3u desde Ajustes  ·  ¿URL larga? Escríbela desde tu celular con el portal que aparece al agregar la lista.",
            style = MaterialTheme.typography.bodySmall,
            color = Lumo.TextMuted
        )
    }
}

@Composable
private fun ErrorPanel(status: LoadStatus, onRetry: () -> Unit, onGoSettings: () -> Unit) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { firstFocus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("No se pudo cargar tu lista", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        StatusBanner(status, onRetry, Modifier.widthIn(max = 560.dp))
        Spacer(Modifier.height(16.dp))
        TvButton(text = "Ir a Ajustes", onClick = onGoSettings, primary = false, focusRequester = firstFocus)
    }
}

@Composable
private fun EmptyCatalog(onGoSettings: () -> Unit) {
    val actionFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { actionFocus.requestFocus() }
    }
    EmptyState(
        icon = LumoIcons.LiveTv,
        title = "Lista vacía",
        message = "La lista se cargó pero no contiene canales.",
        actionLabel = "Ir a Ajustes",
        onAction = onGoSettings,
        actionFocusRequester = actionFocus
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpdateBanner(
    release: AppRelease,
    downloading: Boolean,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    // Mensaje arriba (hasta 2 líneas) y acciones debajo con wrap: legible con fuente grande
    // en 720 dp útiles sin colapsar el texto a una letra.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Lumo.Surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Lumo.Accent, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Nueva versión ${release.versionName} disponible",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (downloading) "Descargando…" else "Pulsa «Actualizar» para descargarla e instalarla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (downloading) Lumo.Accent else Lumo.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (downloading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Spinner(size = 14.dp)
                    Text("Descargando…", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, maxLines = 1)
                }
            }
            // El botón «Actualizar» sigue presente y enfocable mientras descarga (no-op en ese
            // estado) para no perder el foco del D-pad al desaparecer el texto anterior.
            TvButton(
                text = "Actualizar",
                onClick = { if (!downloading) onUpdate() },
                icon = Icons.Rounded.Refresh,
                primary = true
            )
            TvButton(
                text = "Después",
                onClick = { if (!downloading) onDismiss() },
                primary = false
            )
        }
    }
}

@Composable
private fun BigActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    FocusableSurface(
        onClick = onClick,
        modifier = modifier.height(158.dp),
        shape = RoundedCornerShape(18.dp),
        focusedScale = 1.04f,
        background = Lumo.Surface,
        focusedBackground = Lumo.SurfaceHigh,
        focusRequester = focusRequester
    ) { focused ->
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(if (focused) Lumo.Accent else Lumo.AccentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (focused) Lumo.OnAccent else Lumo.Accent, modifier = Modifier.size(22.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

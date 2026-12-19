package com.lumotv.iptv.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import com.lumotv.iptv.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumotv.iptv.ui.Route
import com.lumotv.iptv.ui.navSection
import com.lumotv.iptv.ui.theme.Dimens
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons

private class SidebarEntry(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit
)

@Composable
fun Sidebar(
    current: Route,
    onNavigate: (Route) -> Unit,
    onSearch: () -> Unit,
    sourceName: String?,
    liveCount: Int,
    loading: Boolean,
    modifier: Modifier = Modifier,
    selectedFocus: FocusRequester? = null
) {
    val section = current.navSection()
    val entries = remember(section, current) {
        listOf(
            SidebarEntry("Inicio", Icons.Rounded.Home, section == Route.Home.navSection()) { onNavigate(Route.Home) },
            SidebarEntry("TV en vivo", LumoIcons.LiveTv, section == Route.Live.navSection()) { onNavigate(Route.Live) },
            SidebarEntry("Películas", LumoIcons.Movie, section == Route.Movies.navSection()) { onNavigate(Route.Movies) },
            SidebarEntry("Series", LumoIcons.Series, section == Route.Series.navSection()) { onNavigate(Route.Series) },
            SidebarEntry("Carpetas", FolderGlyph, section == Route.Folders.navSection()) { onNavigate(Route.Folders) },
            SidebarEntry("Buscar", Icons.Rounded.Search, current is Route.Search) { onSearch() },
            SidebarEntry("Favoritos", Icons.Rounded.Favorite, section == Route.Favorites.navSection()) { onNavigate(Route.Favorites) },
            SidebarEntry("Cuentas", Icons.Rounded.Person, section == Route.Accounts.navSection()) { onNavigate(Route.Accounts) },
            SidebarEntry("Ajustes", Icons.Rounded.Settings, section == Route.Settings.navSection()) { onNavigate(Route.Settings) }
        )
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(Dimens.SidebarWidth)
            .background(Lumo.Bg.copy(alpha = 0.86f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp).padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Logo: lonco mapuche sobre un círculo teñido con la paleta activa.
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Lumo.AccentDeep, Lumo.Bg))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_lonco),
                    contentDescription = "Lonco IPTV",
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column {
                Text("LONCO", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text("IPTV", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, letterSpacing = 3.sp)
            }
        }
        // Solo la lista de entradas hace scroll (fuente grande); el pie queda siempre visible.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            entries.forEach { entry ->
                FocusableSurface(
                    onClick = entry.onClick,
                    focusRequester = if (entry.selected) selectedFocus else null,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 0.5.dp),
                    shape = RoundedCornerShape(11.dp),
                    focusedScale = 1.03f,
                    background = if (entry.selected) Lumo.AccentSoft else Color.Transparent,
                    focusedBackground = if (entry.selected) Lumo.AccentSoft else Lumo.SurfaceHigh,
                    borderColor = Lumo.Accent
                ) { focused ->
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            tint = if (entry.selected) Lumo.Accent else if (focused) Lumo.TextPrimary else Lumo.TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (entry.selected) Lumo.Accent else if (focused) Lumo.TextPrimary else Lumo.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spinner(size = 14.dp)
                    Text("Cargando…", style = MaterialTheme.typography.labelSmall, color = Lumo.TextSecondary)
                }
            }
            if (sourceName != null) {
                Text("LISTA ACTIVA", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted, letterSpacing = 1.sp)
                Text(
                    sourceName,
                    style = MaterialTheme.typography.bodySmall.copy(color = Lumo.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (liveCount > 0) {
                    Text("$liveCount canales en vivo", style = MaterialTheme.typography.labelSmall, color = Lumo.TextMuted)
                }
            }
            Text(
                "Menú: buscar",
                style = MaterialTheme.typography.labelSmall,
                color = Lumo.TextMuted,
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

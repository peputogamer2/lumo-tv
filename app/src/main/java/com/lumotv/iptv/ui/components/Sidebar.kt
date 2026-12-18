package com.lumotv.iptv.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    modifier: Modifier = Modifier
) {
    val section = current.navSection()
    val entries = listOf(
        SidebarEntry("Inicio", Icons.Rounded.Home, section == Route.Home.navSection()) { onNavigate(Route.Home) },
        SidebarEntry("TV en vivo", LumoIcons.LiveTv, section == Route.Live.navSection()) { onNavigate(Route.Live) },
        SidebarEntry("Películas", LumoIcons.Movie, section == Route.Movies.navSection()) { onNavigate(Route.Movies) },
        SidebarEntry("Series", LumoIcons.Series, section == Route.Series.navSection()) { onNavigate(Route.Series) },
        SidebarEntry("Buscar", Icons.Rounded.Search, current is Route.Search) { onSearch() },
        SidebarEntry("Favoritos", Icons.Rounded.Favorite, section == Route.Favorites.navSection()) { onNavigate(Route.Favorites) },
        SidebarEntry("Cuentas", Icons.Rounded.Person, section == Route.Accounts.navSection()) { onNavigate(Route.Accounts) },
        SidebarEntry("Ajustes", Icons.Rounded.Settings, section == Route.Settings.navSection()) { onNavigate(Route.Settings) }
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(Dimens.SidebarWidth)
            .background(Color(0x660A0C13))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp).padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Brush.linearGradient(listOf(Lumo.Accent, Lumo.AccentDeep))),
                contentAlignment = Alignment.Center
            ) {
                Text("L", style = MaterialTheme.typography.titleLarge, color = Lumo.OnAccent)
            }
            Column {
                Text("LUMO", style = MaterialTheme.typography.titleLarge, letterSpacing = 2.sp)
                Text("IPTV", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent, letterSpacing = 3.sp)
            }
        }
        entries.forEach { entry ->
            FocusableSurface(
                onClick = entry.onClick,
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                shape = RoundedCornerShape(11.dp),
                focusedScale = 1.03f,
                background = if (entry.selected) Lumo.AccentSoft else Color.Transparent,
                focusedBackground = if (entry.selected) Lumo.AccentSoft else Lumo.SurfaceHigh,
                borderColor = Lumo.Accent
            ) { focused ->
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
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
        Spacer(Modifier.weight(1f))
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
        }
    }
}

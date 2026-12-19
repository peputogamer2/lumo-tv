package com.lumotv.iptv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lumotv.iptv.CrashLog
import com.lumotv.iptv.LumoApplication
import com.lumotv.iptv.data.CatalogRepository
import com.lumotv.iptv.data.model.Catalog
import com.lumotv.iptv.data.model.LoadStatus
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import com.lumotv.iptv.data.update.UpdateState
import com.lumotv.iptv.data.xtream.XtreamApi
import com.lumotv.iptv.ui.components.FocusableSurface
import com.lumotv.iptv.ui.components.LumoBackground
import com.lumotv.iptv.ui.components.StatusBanner
import com.lumotv.iptv.ui.components.TvButton
import com.lumotv.iptv.ui.components.OptionStepper
import com.lumotv.iptv.ui.components.SubtitleStyleEditor
import com.lumotv.iptv.data.model.cycle
import com.lumotv.iptv.data.model.SeekSettings
import com.lumotv.iptv.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import com.lumotv.iptv.ui.theme.BackgroundStyle
import com.lumotv.iptv.ui.theme.Lumo
import com.lumotv.iptv.ui.theme.LumoIcons
import com.lumotv.iptv.ui.theme.LumoPalette
import com.lumotv.iptv.ui.theme.LumoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val BACKGROUND_MAX_BYTES = 20L * 1024L * 1024L
private const val BACKGROUND_OK_MESSAGE = "Fondo aplicado."
private const val BACKGROUND_ERROR_MESSAGE = "No se pudo usar la imagen (máx. 20 MB)."

@OptIn(ExperimentalLayoutApi::class)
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
    var confirmData by remember { mutableStateOf<String?>(null) }
    var backgroundMessage by remember { mutableStateOf<String?>(null) }
    val appContext = LocalContext.current.applicationContext
    var crashRefresh by remember { mutableStateOf(0) }
    val crashText = remember(crashRefresh) { CrashLog.formatForUi(appContext) }
    val paletteId by repo.paletteId.collectAsStateWithLifecycle()
    val progress by repo.progress.collectAsStateWithLifecycle()
    val backgroundId by repo.backgroundId.collectAsStateWithLifecycle()
    val backgroundImagePath by repo.backgroundImagePath.collectAsStateWithLifecycle()
    val updates = remember(appContext) { (appContext as LumoApplication).updates }
    val updateState by updates.state.collectAsStateWithLifecycle()
    val autoUpdate by updates.autoEnabled.collectAsStateWithLifecycle()
    var showWhatsNew by remember { mutableStateOf(false) }
    val subtitleStyle by repo.viewer.subtitleStyle.collectAsStateWithLifecycle()
    val clock by repo.viewer.clock.collectAsStateWithLifecycle()
    val seek by repo.viewer.seek.collectAsStateWithLifecycle()
    var showSubtitleEditor by remember { mutableStateOf(false) }
    var subtitleEditorSeen by remember { mutableStateOf(false) }
    val subtitleButtonFocus = remember { FocusRequester() }
    var showAbout by remember { mutableStateOf(false) }
    var aboutSeen by remember { mutableStateOf(false) }
    val aboutButtonFocus = remember { FocusRequester() }
    var whatsNewSeen by remember { mutableStateOf(false) }
    val whatsNewFocus = remember { FocusRequester() }
    val settingsListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            backgroundMessage = null
            // La copia del archivo (hasta 20 MB) puede tardar: fuera del hilo principal para no congelar la TV.
            scope.launch {
                val message = withContext(Dispatchers.IO) {
                    val size = runCatching {
                        appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
                    }.getOrNull()
                    when {
                        size != null && size > BACKGROUND_MAX_BYTES ->
                            "La imagen pesa más de 20 MB. Elige una más liviana."
                        repo.setCustomBackground(uri) -> BACKGROUND_OK_MESSAGE
                        else -> BACKGROUND_ERROR_MESSAGE
                    }
                }
                backgroundMessage = message
            }
        }
    }
    var pendingSourceFocus by remember { mutableStateOf<Int?>(null) }
    val sourceRowFocus = remember { mutableMapOf<String, FocusRequester>() }
    val sourceFocusTarget = pendingSourceFocus?.let { idx ->
        if (sources.isEmpty()) -1 else idx.coerceIn(0, sources.lastIndex)
    }
    LaunchedEffect(showWhatsNew) {
        if (!showWhatsNew) {
            delay(170)
            runCatching { if (whatsNewSeen) whatsNewFocus.requestFocus() else firstFocus.requestFocus() }
        }
    }
    // Al borrar una lista, el foco pasa a la vecina (o a «Lista M3U (URL)» si no queda ninguna).
    LaunchedEffect(sources.size, pendingSourceFocus) {
        val target = sourceFocusTarget ?: return@LaunchedEffect
        repeat(6) {
            delay(90)
            val ok = if (target < 0) {
                runCatching { firstFocus.requestFocus() }.isSuccess
            } else if (target == 0) {
                runCatching { firstFocus.requestFocus() }.isSuccess
            } else {
                val rowId = sources.getOrNull(target)?.id
                val requester = rowId?.let { sourceRowFocus.getOrPut(it) { FocusRequester() } }
                requester != null && runCatching { requester.requestFocus() }.isSuccess
            }
            if (ok) {
                pendingSourceFocus = null
                return@LaunchedEffect
            }
        }
        pendingSourceFocus = null
    }
    // Al cerrar el editor de subtítulos o "Sobre nosotros", el foco vuelve a su botón.
    LaunchedEffect(showSubtitleEditor) {
        if (!showSubtitleEditor && subtitleEditorSeen) {
            delay(170)
            runCatching { subtitleButtonFocus.requestFocus() }
        }
    }
    LaunchedEffect(showAbout) {
        if (!showAbout && aboutSeen) {
            delay(170)
            runCatching { aboutButtonFocus.requestFocus() }
        }
    }
    if (showSubtitleEditor) {
        BackHandler { showSubtitleEditor = false }
        SubtitleStyleEditor(
            style = subtitleStyle,
            current = { repo.viewer.subtitleStyle.value },
            onChange = { repo.viewer.setSubtitleStyle(it) },
            onClose = { showSubtitleEditor = false }
        )
        return
    }
    if (showAbout) {
        BackHandler { showAbout = false }
        AboutUs(onClose = { showAbout = false })
        return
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
        state = settingsListState,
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
                focusRequester = when {
                    index == 0 -> firstFocus
                    index == sourceFocusTarget -> sourceRowFocus.getOrPut(s.id) { FocusRequester() }
                    else -> null
                },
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
                        pendingSourceFocus = sources.indexOfFirst { it.id == s.id }.coerceAtLeast(0)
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
            FlowRow(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvButton("Lista M3U (URL)", onAddM3u, icon = Icons.Rounded.Add, focusRequester = if (sources.isEmpty()) firstFocus else null)
                TvButton("Xtream Codes", onAddXtream, icon = Icons.Rounded.Add, primary = false)
                TvButton("Archivo .m3u", onImportFile, icon = Icons.Rounded.Add, primary = false)
            }
        }
        item(key = "phone_portal") {
            // Portal del celular: muestra el QR para dejar el teléfono conectado; cuando la TV
            // pida un texto (URL, usuario, contraseña…) aparece solo en la página del celular.
            var portalUrl by rememberSaveable { mutableStateOf<String?>(null) }
            var portalFailed by rememberSaveable { mutableStateOf(false) }
            // Si el QR seguía a la vista (p. ej. tras volver a Ajustes), asegura que el portal siga encendido.
            LaunchedEffect(Unit) {
                if (portalUrl != null) portalUrl = com.lumotv.iptv.data.WebPortal.ensureRunning()
            }
            Column(
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ESCRIBIR DESDE EL CELULAR", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted)
                Text(
                    "Escanea el QR con el celular (misma Wi-Fi) y deja la página abierta: cada vez que la TV pida un texto podrás escribirlo ahí.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextSecondary
                )
                val url = portalUrl
                if (url == null) {
                    TvButton("Mostrar QR del portal", {
                        portalUrl = com.lumotv.iptv.data.WebPortal.ensureRunning()
                        portalFailed = portalUrl == null
                    }, icon = LumoIcons.Phone, primary = false)
                    if (portalFailed) {
                        Text("No se pudo abrir el portal. Revisa que la TV esté conectada a la Wi-Fi.", style = MaterialTheme.typography.bodySmall, color = Lumo.Danger)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        com.lumotv.iptv.ui.components.QrCode(url, size = 120.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(url, style = MaterialTheme.typography.titleMedium, color = Lumo.Accent)
                            Text("Se apaga solo tras 5 minutos sin uso.", style = MaterialTheme.typography.bodySmall, color = Lumo.TextMuted)
                            TvButton("Ocultar QR", { portalUrl = null }, primary = false)
                        }
                    }
                }
            }
        }
        item(key = "appearance") {
            Column(
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("APARIENCIA", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted)
                Text("Color de los botones y acentos", style = MaterialTheme.typography.bodySmall, color = Lumo.TextSecondary)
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
                Text(
                    "Fondo de pantalla",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    "Los fondos cambian de color junto con tus botones.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Lumo.TextMuted
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackgroundStyle.entries.chunked(3).forEach { rowStyles ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowStyles.forEach { style ->
                                BackgroundChip(
                                    style = style,
                                    active = backgroundId == style.id,
                                    hasImage = backgroundImagePath != null,
                                    onClick = {
                                        if (style == BackgroundStyle.IMAGEN && backgroundImagePath == null) {
                                            runCatching { imagePicker.launch(arrayOf("image/*")) }
                                        } else {
                                            repo.setBackground(style.id)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (backgroundImagePath != null) {
                        Box(
                            modifier = Modifier
                                .size(width = 96.dp, height = 54.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Lumo.Stroke, RoundedCornerShape(8.dp))
                        ) {
                            AsyncImage(
                                model = File(backgroundImagePath!!),
                                contentDescription = "Vista previa de tu fondo",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    TvButton(
                        if (backgroundImagePath == null) "Elegir imagen de fondo" else "Cambiar imagen",
                        { backgroundMessage = null; runCatching { imagePicker.launch(arrayOf("image/*")) } },
                        icon = Icons.Rounded.Add,
                        primary = false
                    )
                    if (backgroundImagePath != null) {
                        TvButton(
                            "Quitar imagen",
                            { backgroundMessage = null; repo.clearCustomBackground() },
                            icon = Icons.Rounded.Delete,
                            primary = false
                        )
                    }
                }
                val bgMsg = backgroundMessage
                if (bgMsg != null) {
                    Text(
                        bgMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (bgMsg == BACKGROUND_OK_MESSAGE) Lumo.Accent else Lumo.Danger
                    )
                }
                if (backgroundImagePath != null) {
                    Text(
                        "La imagen se atenúa detrás de los textos para que todo se lea bien.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Lumo.TextMuted
                    )
                }
            }
        }
        item(key = "viewing") {
            Column(
                modifier = Modifier.padding(top = 8.dp).widthIn(max = 620.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("SUBTÍTULOS", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted)
                Text(
                    "Tamaño, posición, colores, borde, fondo y fuente, con vista previa. También desde el reproductor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextSecondary
                )
                TvButton(
                    "Estilo de subtítulos",
                    { subtitleEditorSeen = true; showSubtitleEditor = true },
                    primary = false,
                    focusRequester = subtitleButtonFocus
                )
                Text(
                    "RELOJ EN PANTALLA",
                    style = MaterialTheme.typography.labelMedium,
                    color = Lumo.TextMuted,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Text(
                    "Una hora discreta en una esquina. \"Solo sin barra lateral\" la muestra al entrar a las categorías, cuando la barra se esconde. OK para cambiar, ◀ ▶ elegir y Atrás para confirmar (▲ ▼ también confirman).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextSecondary
                )
                OptionStepper("Mostrar reloj", clock.mode.label, confirmToEdit = true, onStep = { d ->
                    repo.viewer.setClock(repo.viewer.clock.value.let { c -> c.copy(mode = c.mode.cycle(d)) })
                })
                if (clock.mode != com.lumotv.iptv.data.model.ClockMode.OFF) {
                    OptionStepper("Esquina", clock.corner.label, confirmToEdit = true, onStep = { d ->
                        repo.viewer.setClock(repo.viewer.clock.value.let { c -> c.copy(corner = c.corner.cycle(d)) })
                    })
                    OptionStepper("Tamaño", clock.size.label, confirmToEdit = true, onStep = { d ->
                        repo.viewer.setClock(repo.viewer.clock.value.let { c -> c.copy(size = c.size.cycle(d)) })
                    })
                    OptionStepper("Formato", if (clock.use24h) "24 horas (21:30)" else "12 horas (9:30 PM)", confirmToEdit = true, onStep = {
                        repo.viewer.setClock(repo.viewer.clock.value.let { c -> c.copy(use24h = !c.use24h) })
                    })
                    OptionStepper("Mostrar fecha", if (clock.showDate) "Sí" else "No", confirmToEdit = true, onStep = {
                        repo.viewer.setClock(repo.viewer.clock.value.let { c -> c.copy(showDate = !c.showDate) })
                    })
                }
                Text(
                    "ADELANTAR Y RETROCEDER",
                    style = MaterialTheme.typography.labelMedium,
                    color = Lumo.TextMuted,
                    modifier = Modifier.padding(top = 10.dp)
                )
                OptionStepper("Salto por toque de ◀ ▶", SeekSettings.label(seek.stepSec), confirmToEdit = true, onStep = { d ->
                    repo.viewer.setSeek(repo.viewer.seek.value.let { c -> c.copy(stepSec = SeekSettings.stepAfter(c.stepSec, d)) })
                })
                OptionStepper("Acelerar al mantener", if (seek.accelerate) "Sí" else "No", confirmToEdit = true, onStep = {
                    repo.viewer.setSeek(repo.viewer.seek.value.let { c -> c.copy(accelerate = !c.accelerate) })
                })
                if (seek.accelerate) {
                    val maxLabel = when (seek.maxStepSec) {
                        0 -> "Normal (${SeekSettings.label(seek.capSec)})"
                        SeekSettings.DOUBLE -> "El doble (${SeekSettings.label(seek.capSec)})"
                        else -> SeekSettings.label(seek.capSec)
                    }
                    OptionStepper("Salto máximo al mantener", maxLabel, confirmToEdit = true, onStep = { d ->
                        repo.viewer.setSeek(repo.viewer.seek.value.let { c ->
                            c.copy(maxStepSec = SeekSettings.next(SeekSettings.MAX_STEPS, c.maxStepSec, d))
                        })
                    })
                    OptionStepper(
                        "Rapidez para acelerar",
                        "${SeekSettings.rampLabel(seek.rampPct)} · máximo en ≈ ${seek.secondsToMax()} s",
                        confirmToEdit = true,
                        onStep = { d ->
                            // ▶ = acelera más rápido (menos tiempo), ◀ = más tranquilo.
                            repo.viewer.setSeek(repo.viewer.seek.value.let { c ->
                                c.copy(rampPct = SeekSettings.next(SeekSettings.RAMPS, c.rampPct, -d))
                            })
                        }
                    )
                }
            }
        }
        item(key = "data-title") {
            Text("DATOS", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted, modifier = Modifier.padding(top = 8.dp))
        }
        item(key = "data-buttons") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvButton(
                        "Actualizar lista",
                        { confirmData = null; repo.loadActive(true) },
                        icon = Icons.Rounded.Refresh,
                        primary = false
                    )
                    // Borrados en dos pasos: el primer OK pide confirmación y el segundo ejecuta.
                    TvButton(
                        if (confirmData == "progress") "¿Confirmar? OK otra vez" else "Borrar progreso",
                        {
                            if (confirmData == "progress") {
                                confirmData = null
                                repo.clearAllProgress()
                            } else {
                                confirmData = "progress"
                            }
                        },
                        icon = Icons.Rounded.Delete,
                        primary = false
                    )
                    TvButton(
                        if (confirmData == "recents") "¿Confirmar? OK otra vez" else "Limpiar historial",
                        {
                            if (confirmData == "recents") {
                                confirmData = null
                                repo.clearRecents()
                            } else {
                                confirmData = "recents"
                            }
                        },
                        icon = Icons.Rounded.Delete,
                        primary = false
                    )
                    TvButton(
                        if (confirmData == "favorites") "¿Confirmar? OK otra vez" else "Borrar favoritos y secciones",
                        {
                            if (confirmData == "favorites") {
                                confirmData = null
                                repo.clearFavorites()
                                repo.clearFavoriteFolders()
                            } else {
                                confirmData = "favorites"
                            }
                        },
                        icon = Icons.Rounded.Delete,
                        primary = false
                    )
                }
                TvButton(
                    if (confirmData == "settings") "¿Restablecer todo? OK otra vez" else "Restablecer ajustes de la app",
                    {
                        if (confirmData == "settings") {
                            confirmData = null
                            repo.resetAppSettings()
                            updates.setAutoEnabled(true)
                        } else {
                            confirmData = "settings"
                        }
                    },
                    icon = Icons.Rounded.Refresh,
                    primary = false
                )
                Text(
                    "Vuelve color, fondo, subtítulos, reloj, adelantar y pistas de audio/subtítulos recordadas a como venían. No borra listas, favoritos, carpetas ni progreso.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Lumo.TextSecondary
                )
                if (progress.isNotEmpty()) {
                    Text(
                        "${progress.size} ${if (progress.size == 1) "título" else "títulos"} con progreso guardado",
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextSecondary
                    )
                }
            }
        }
        item(key = "updates") {
            Column(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Lumo.Surface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ACTUALIZACIONES", style = MaterialTheme.typography.labelMedium, color = Lumo.TextMuted)
                Text("Versión instalada: ${updates.installedVersion}", style = MaterialTheme.typography.titleMedium)
                FocusableSurface(
                    onClick = { updates.setAutoEnabled(!autoUpdate) },
                    shape = RoundedCornerShape(10.dp),
                    focusedScale = 1.04f,
                    background = Lumo.SurfaceHigh,
                    focusedBackground = Lumo.SurfaceSoft,
                    borderColor = Lumo.Accent
                ) { focused ->
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 22.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (autoUpdate) Lumo.Accent else Lumo.Stroke)
                                .padding(horizontal = 3.dp),
                            contentAlignment = if (autoUpdate) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (autoUpdate) Lumo.OnAccent else Lumo.TextSecondary)
                            )
                        }
                        Column {
                            Text(
                                "Actualizaciones automáticas: ${if (autoUpdate) "Activadas" else "Desactivadas"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (focused) Lumo.Accent else Lumo.TextPrimary
                            )
                            Text(
                                if (autoUpdate) "Revisa GitHub al abrir la app y cada 6 horas"
                                else "Solo se revisa cuando pulsas Buscar actualización",
                                style = MaterialTheme.typography.labelSmall,
                                color = Lumo.TextMuted
                            )
                        }
                    }
                }
                val st = updateState
                val statusText = when (st) {
                    is UpdateState.Idle -> if (autoUpdate) "La app revisa GitHub automáticamente al abrirse."
                    else "Actualizaciones automáticas desactivadas."
                    is UpdateState.Checking -> "Buscando actualizaciones…"
                    is UpdateState.UpToDate -> "Estás en la última versión disponible."
                    is UpdateState.Available -> "¡Nueva versión ${st.release.versionName} disponible!"
                    is UpdateState.Downloading -> {
                        val pct = if (st.totalBytes > 0L) {
                            ((st.downloadedBytes * 100L) / st.totalBytes).coerceIn(0L, 100L)
                        } else 0L
                        "Descargando actualización… $pct %"
                    }
                    is UpdateState.ReadyToInstall -> "Descarga lista. Pulsa Instalar y confirma en Android."
                    is UpdateState.NeedsPermission -> "Permite instalar apps desconocidas para Lonco IPTV y vuelve aquí."
                    is UpdateState.Failed -> st.message
                }
                Text(
                    statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (st is UpdateState.Failed) Lumo.Warn else Lumo.TextSecondary
                )
                if (st is UpdateState.Available && st.release.notes.isNotBlank()) {
                    Text(
                        st.release.notes.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Lumo.TextMuted,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Un solo botón de acción persistente: cambia etiqueta y comportamiento según el
                // estado, así el foco del control nunca desaparece durante Checking/Downloading.
                val primaryLabel: String
                val primaryAction: () -> Unit
                when (st) {
                    is UpdateState.Checking -> { primaryLabel = "Buscando…"; primaryAction = { updates.check(manual = true) } }
                    is UpdateState.Downloading -> { primaryLabel = "Descargando…"; primaryAction = {} }
                    is UpdateState.Available -> { primaryLabel = "Actualizar a ${st.release.versionName}"; primaryAction = { updates.startUpdate() } }
                    is UpdateState.ReadyToInstall -> { primaryLabel = "Instalar"; primaryAction = { updates.startUpdate() } }
                    is UpdateState.NeedsPermission -> { primaryLabel = "Permiso / Instalar"; primaryAction = { updates.startUpdate() } }
                    is UpdateState.Failed -> if (st.release != null) {
                        primaryLabel = "Reintentar descarga"; primaryAction = { updates.startUpdate() }
                    } else {
                        primaryLabel = "Buscar actualización"; primaryAction = { updates.check(manual = true) }
                    }
                    else -> { primaryLabel = "Buscar actualización"; primaryAction = { updates.check(manual = true) } }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvButton(
                        primaryLabel,
                        primaryAction,
                        icon = Icons.Rounded.Refresh,
                        primary = true
                    )
                    val updateRelease = when (st) {
                        is UpdateState.Available -> st.release
                        is UpdateState.Failed -> st.release
                        is UpdateState.ReadyToInstall -> st.release
                        else -> null
                    }
                    if (updateRelease != null) {
                        TvButton(
                            "Buscar actualización",
                            { updates.check(manual = true) },
                            icon = Icons.Rounded.Refresh,
                            primary = false
                        )
                    }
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
                Text("Acerca de Lonco IPTV", style = MaterialTheme.typography.titleMedium)
                Text("Cliente IPTV para Android TV / Google TV · versión $CURRENT_VERSION", style = MaterialTheme.typography.bodyMedium)
                Text("Listas M3U · Xtream Codes · EPG XMLTV · Reproductor ExoPlayer (Media3): HLS / TS / MP4 · Solo streaming directo HTTP/HTTPS, sin P2P", style = MaterialTheme.typography.bodySmall)
                Text("Lonco IPTV es solo un reproductor: no incluye, vende ni distribuye listas ni contenido. Tú agregas tus propias listas o cuentas.", style = MaterialTheme.typography.bodySmall)
                Text("Tus listas y credenciales se guardan solo en este televisor.", style = MaterialTheme.typography.bodySmall)
                FlowRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvButton(
                        "Ver novedades",
                        { whatsNewSeen = true; showWhatsNew = true },
                        icon = Icons.Rounded.Info,
                        primary = false,
                        focusRequester = whatsNewFocus
                    )
                    TvButton(
                        "Sobre nosotros",
                        { aboutSeen = true; showAbout = true },
                        primary = false,
                        focusRequester = aboutButtonFocus
                    )
                }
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
private fun BackgroundChip(
    style: BackgroundStyle,
    active: Boolean,
    hasImage: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    // "Mi imagen" sin imagen elegida: se muestra como acción pendiente ("+ Elegir imagen…")
    // con borde discontinuo para que se intuya que OK abre el selector.
    val needsImage = style == BackgroundStyle.IMAGEN && !hasImage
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
            if (needsImage) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .drawBehind {
                            drawRoundRect(
                                color = if (focused) Lumo.Accent else Lumo.TextSecondary,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
                                style = Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = if (focused) Lumo.Accent else Lumo.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(backgroundSwatch(style, hasImage))
                )
            }
            Text(
                if (needsImage) "Elegir imagen…" else style.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active || needsImage || focused) Lumo.Accent else Lumo.TextSecondary,
                maxLines = 1
            )
            if (active) {
                Text("✓", style = MaterialTheme.typography.labelSmall, color = Lumo.Accent)
            }
        }
    }
}

private fun backgroundSwatch(style: BackgroundStyle, hasImage: Boolean): Brush = when (style) {
    BackgroundStyle.PLANO -> androidx.compose.ui.graphics.SolidColor(Lumo.Bg)
    BackgroundStyle.AURORA -> Brush.linearGradient(listOf(Lumo.Accent.copy(alpha = 0.9f), Lumo.Glow.copy(alpha = 0.85f)))
    BackgroundStyle.TEXTURA -> Brush.linearGradient(listOf(Lumo.BgTop, Lumo.Accent.copy(alpha = 0.8f)))
    BackgroundStyle.ONDAS -> Brush.verticalGradient(listOf(Lumo.Accent.copy(alpha = 0.8f), Lumo.Bg, Lumo.Glow.copy(alpha = 0.8f)))
    BackgroundStyle.CORDILLERA -> Brush.verticalGradient(listOf(Lumo.Glow.copy(alpha = 0.7f), Lumo.Accent.copy(alpha = 0.5f), Lumo.Bg))
    BackgroundStyle.ESTRELLAS -> Brush.radialGradient(listOf(Lumo.Accent.copy(alpha = 0.55f), Lumo.Bg))
    BackgroundStyle.TELAR -> Brush.verticalGradient(listOf(Lumo.Bg, Lumo.Accent.copy(alpha = 0.7f), Lumo.Bg, Lumo.Glow.copy(alpha = 0.7f), Lumo.Bg))
    BackgroundStyle.NEBULOSA -> Brush.radialGradient(listOf(Lumo.Glow.copy(alpha = 0.6f), Lumo.Accent.copy(alpha = 0.4f), Lumo.Bg))
    BackgroundStyle.PUNTOS -> Brush.verticalGradient(listOf(Lumo.Accent.copy(alpha = 0.5f), Lumo.Bg))
    BackgroundStyle.LLUVIA -> Brush.linearGradient(listOf(Lumo.Bg, Lumo.Glow.copy(alpha = 0.5f), Lumo.Bg))
    BackgroundStyle.PRISMA -> Brush.linearGradient(listOf(Lumo.Bg, Lumo.Accent.copy(alpha = 0.7f), Lumo.Bg, Lumo.Glow.copy(alpha = 0.6f)))
    BackgroundStyle.IMAGEN ->
        if (hasImage) Brush.linearGradient(listOf(Lumo.Glow, Lumo.Accent))
        else Brush.linearGradient(listOf(Lumo.SurfaceHigh, Lumo.SurfaceSoft))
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

@OptIn(ExperimentalLayoutApi::class)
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
        focusedBackground = if (primary) Lumo.Accent else if (danger) Lumo.Danger.copy(alpha = 0.13f) else Lumo.SurfaceSoft,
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
/** "Sobre nosotros": quién hizo la app y para quién. */
@Composable
private fun AboutUs(onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(170)
        runCatching { focus.requestFocus() }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Lumo.Surface)
                .padding(horizontal = 34.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(84.dp).clip(CircleShape).background(Lumo.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.ic_lonco), contentDescription = null, modifier = Modifier.size(70.dp))
            }
            Text("Lonco IPTV", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Creado por Mateo Benjamin Zapata Dumuleo para la familia Dumuleo",
                style = MaterialTheme.typography.titleMedium,
                color = Lumo.Accent,
                textAlign = TextAlign.Center
            )
            Text("Versión $CURRENT_VERSION", style = MaterialTheme.typography.bodySmall, color = Lumo.TextMuted)
            TvButton("Volver", onClose, primary = true, focusRequester = focus, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

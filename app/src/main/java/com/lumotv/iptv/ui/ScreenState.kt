package com.lumotv.iptv.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind

/** Pestañas de la pantalla Favoritos (centro de acceso rápido). */
enum class FavoritesTab(val label: String) {
    ALL("Todos"),
    LIVE("Canales"),
    MOVIE("Películas"),
    SERIES("Series")
}

/**
 * Estado de UI de TV en vivo (categoría/sección/filtro activos + scroll de grilla y categorías).
 * Vive en [ScreenStateHolder], por encima de la navegación, para sobrevivir a que la pantalla
 * salga de composición (reproductor, búsqueda, detalle de serie u otra sección del Sidebar).
 */
class LiveUiState {
    var selectedGroup by mutableStateOf<String?>(null)
    var selectedSectionId by mutableStateOf<String?>(null)
    var favoritesOnly by mutableStateOf(false)
    val gridState = LazyGridState()
    val categoryListState = LazyListState()

    /** Último canal reproducido/abierto desde esta pantalla; al volver se enfoca su tarjeta. */
    var lastPlayedId by mutableStateOf<String?>(null)

    /** Si se pidió reiniciar la grilla al entrar (p. ej. desde un acceso rápido a una sección favorita). */
    var pendingGridReset by mutableStateOf(false)
}

/** Estado de UI de Películas/Series, separado por `sourceId` + `kind`. */
class VodUiState {
    var selectedGroup by mutableStateOf<String?>(null)
    var favoritesOnly by mutableStateOf(false)
    val gridState = LazyGridState()
    val categoryListState = LazyListState()

    /** Último título abierto/reproducido desde esta pantalla; al volver se enfoca su tarjeta. */
    var lastPlayedId by mutableStateOf<String?>(null)

    /** Si se pidió reiniciar la grilla al entrar (p. ej. desde una categoría favorita). */
    var pendingGridReset by mutableStateOf(false)
}

/** Estado de UI del detalle de una serie: episodios ya cargados, temporada y scroll. */
class SeriesDetailUiState {
    var episodes by mutableStateOf<List<Channel>?>(null)
    var error by mutableStateOf<String?>(null)
    var season by mutableStateOf<Int?>(null)
    val episodeListState = LazyListState()
    val seasonListState = LazyListState()
}

/** Estado de UI de Favoritos: pestaña activa y scroll de la grilla. */
class FavoritesUiState {
    var tab by mutableStateOf(FavoritesTab.ALL)
    val gridState = LazyGridState()

    /** Si se pidió reiniciar la grilla al entrar (p. ej. desde un acceso rápido de Inicio). */
    var pendingGridReset by mutableStateOf(false)
}

/** Estado de UI de Inicio: scroll de la lista y elemento enfocado (se conserva al volver). */
class HomeUiState {
    val listState = LazyListState()
    /** Scroll horizontal recordado por fila (clave: "continue", "folders", "movies"…). */
    private val rowStates = HashMap<String, LazyListState>()
    fun rowState(key: String): LazyListState = rowStates.getOrPut(key) { LazyListState() }
    /** Clave estable del último elemento enfocado (p. ej. "fav:live", "channel:ID") o null. */
    var lastFocusKey by mutableStateOf<String?>(null)
    /** Si se pidió re-enfocar el héroe (p. ej. tras cerrar el diálogo de salida o el banner). */
    var pendingHeroFocus by mutableStateOf(false)
}

/** Estado de UI de la búsqueda global por consulta: scroll de resultados y foco recordado. */
class SearchUiState {
    val gridState = LazyGridState()
    var lastFocusKey by mutableStateOf<String?>(null)
}

/** Estado de UI de la sección Carpetas: scroll y filtro local escritos por el usuario. */
class FoldersUiState {
    val listState = LazyListState()
    var query by mutableStateOf("")
}

/** Estado de UI de una carpeta abierta: scroll de su grilla y filtro local. */
class FolderDetailUiState {
    val gridState = LazyGridState()
    var query by mutableStateOf("")
}

/**
 * Holder de estado de UI recordado una sola vez en `LumoApp` (con `remember`), por encima del
 * `when (current)` de navegación y sin Android/ViewModel.
 *
 * Decisión de cuentas: todo se guarda bajo `sourceId`, así que cambiar de cuenta nunca mezcla
 * categorías, filtros ni scroll. Si se vuelve a una cuenta ya visitada durante la misma sesión,
 * se conserva su último estado; si el catálogo nuevo ya no tiene esa categoría/sección, las
 * pantallas lo validan y vuelven limpiamente a "Todas"/"Todos". Las entradas se conservan
 * mientras viva el proceso (son objetos pequeños; los episodios se guardan solo de series visitadas).
 */
class ScreenStateHolder {
    private val liveStates = HashMap<String, LiveUiState>()
    private val vodStates = HashMap<String, VodUiState>()
    private val seriesStates = HashMap<String, SeriesDetailUiState>()
    private val favoritesStates = HashMap<String, FavoritesUiState>()
    private val homeStates = HashMap<String, HomeUiState>()
    private val searchStates = HashMap<String, SearchUiState>()
    private val foldersStates = HashMap<String, FoldersUiState>()
    private val folderDetailStates = HashMap<String, FolderDetailUiState>()

    fun live(sourceId: String): LiveUiState = liveStates.getOrPut(sourceId) { LiveUiState() }

    fun home(sourceId: String): HomeUiState = homeStates.getOrPut(sourceId) { HomeUiState() }

    fun search(sourceId: String, query: String): SearchUiState =
        searchStates.getOrPut("$sourceId|${query.trim().lowercase()}") { SearchUiState() }

    fun folders(sourceId: String): FoldersUiState = foldersStates.getOrPut(sourceId) { FoldersUiState() }

    fun folderDetail(sourceId: String, folderId: String): FolderDetailUiState =
        folderDetailStates.getOrPut("$sourceId|$folderId") { FolderDetailUiState() }

    fun vod(sourceId: String, kind: MediaKind): VodUiState =
        vodStates.getOrPut("$sourceId|${kind.name}") { VodUiState() }

    fun seriesDetail(sourceId: String, seriesId: String): SeriesDetailUiState =
        seriesStates.getOrPut("$sourceId|$seriesId") { SeriesDetailUiState() }

    fun favorites(sourceId: String): FavoritesUiState =
        favoritesStates.getOrPut(sourceId) { FavoritesUiState() }
}

# Lonco IPTV (antes Lumo TV) — Guía para agentes

**Reproductor IPTV** para **TCL con Google TV / Android TV** (Kotlin + Jetpack Compose + Media3/ExoPlayer).
La app se llama **Lonco IPTV** (renombrada en v1.3.0; antes Lumo TV), el paquete sigue siendo `com.lumotv.iptv` (necesario para actualizar desde v1.2.1 sin perder datos) y todo el código del cliente vive en `app/`.
Versión actual: **1.5.0** (`versionCode = 9`). Estilo de subtítulos propio (`ui/components/Subtitles.kt`), pistas recordadas por película/serie y reloj en pantalla (`data/ViewerSettings.kt`, `data/model/ViewerPrefs.kt`). Desde 1.4.0: fondos unificados, historial por serie, categorías ampliables y controles de reproducción. Desde 1.3.0: renombre a Lonco IPTV + logo lonco mapuche, autoactualización desde GitHub (con interruptor de automáticas), memoria de navegación, favoritos como acceso rápido y secciones favoritas, **Carpetas personales** (carpetas ilimitadas de canales/películas/series como secciones propias, favoritas, con búsqueda local y búsqueda global opt-in), zapping con flechas por sección, atajo de búsqueda y doble Atrás con confirmación, pistas de audio/subtítulos y más proporciones, sinopsis, fondos de pantalla que armonizan con el acento e imagen de fondo propia. Es solo un reproductor: **no incluye, vende ni distribuye listas ni contenido**; las listas M3U/Xtream las agrega el usuario.

## Equipo de agentes (cómo se trabajó este repo)

| Agente | Responsabilidad | Archivos que posee |
|---|---|---|
| **Arquitecto** | Scaffold Gradle, versiones, manifest, recursos, toolchain, notas legales | `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/`, `README.md`, `AGENTS.md`, `docs/PLAN.md`, `agents/` |
| **Datos** | Modelos, parser M3U, XMLTV/EPG en streaming (solo actual+siguiente), Xtream Codes, JSON en streaming, caché binaria por sección con pool de strings, carga en etapas con EPG diferido, slices compartidas de `Catalog`, progreso, persistencia y `CrashLog` (`filesDir/last_crash.txt`) | `app/src/main/java/com/lumotv/iptv/data/**` (`xtream/StreamingJson`, `CatalogCodec`, `PlaylistStore`, `CatalogRepository`, `PlaybackProgress`, `WebPortal`, `data/model/Models.kt`) y `app/src/main/java/com/lumotv/iptv/CrashLog.kt` |
| **UI** | Tema y 8 paletas de acento, componentes enfocables para D-pad, pantallas (Inicio, Bienvenida, Cuentas, TV en vivo, Películas, Series, Favoritos, Búsqueda, Ajustes), búsqueda global, secciones virtuales, teclado en pantalla, portal web y “Último cierre inesperado”/“Ver novedades” en Ajustes | `app/src/main/java/com/lumotv/iptv/ui/**` (excepto `ui/player/`), incluidas `ui/screens/AccountsScreen.kt`, `ui/screens/SearchEngine.kt`, `ui/screens/LiveSections.kt`, `ui/screens/WelcomeScreen.kt`, `ui/screens/ReleaseNotes.kt` y paletas en `ui/theme/` |
| **Reproductor** | ExoPlayer/Media3 (HLS/TS/MP4, no VLC), OSD, zapping, lista de canales, proporción, fallback HLS↔TS, errores, guardado/reanudación de progreso y “Desde el inicio” | `app/src/main/java/com/lumotv/iptv/ui/player/**` |
| **QA** | Tests JVM de parsers/URLs Xtream/módulos puros, build, lint, revisión de UX en TV y legalidad del repo | `app/src/test/**`, `scripts/**`, verificación |
| **Revisor** | Revisión independiente y en tiempo real de cada cambio (solo lectura): bugs, OOM/ANR, regresiones, legalidad; visto bueno antes de publicar | ninguno (solo lectura) |

En 1.2.0 se sumaron especialistas dentro de esos roles: **rendimiento/catálogo** (carga en etapas, `StreamingJson`, `CatalogCodec`), **búsqueda y progreso** (`SearchEngine`, `PlaybackProgress`), **secciones/cuentas** (`LiveSections`, `AccountsScreen`) y **tema/paletas** (8 acentos configurables). En 1.2.1 se suman el **fix de memoria para cuentas gigantes** (`XmltvParser` en streaming, pool de strings, slices compartidas de `Catalog`, EPG diferido, `largeHeap`), `CrashLog` (`filesDir/last_crash.txt`) y la bienvenida con novedades (`ReleaseNotes`/`WelcomeScreen`). En 1.3.0 se suman **tres agentes de UI en paralelo** (UI1: navegación/Inicio/Favoritos/Búsqueda/Carpetas; UI2: reproductor; UI3: sinopsis, foco Live/Vod/Detalle de serie), un **Crítico de UI** y un **Crítico de UI #2** independientes, el **Revisor de código** y un **Revisor de código #2**, un **Optimizador** con su **Revisor de optimización**, y **cazadores de bugs** (datos/actualizador y UI/reproductor) que reportan a los implementadores y cuyas correcciones se validan con un revisor independiente. Además de: `data/update/AppUpdate` + `UpdateManager` (autoactualización GitHub con FileProvider), `data/model/SectionFavorites` (`FavoriteKeys`), `data/model/Folders` (`Folder` + `FolderRules`), `ui/ScreenState.kt` (memoria de categoría/filtro/scroll/foco), `ui/components/Backdrops.kt` (fondos Plano/Aurora/Textura/Ondas/Imagen coloreados por la paleta), `SynopsisOverlay` (sinopsis), `FoldersScreen` + `FolderPickerOverlay` (sección Carpetas), pistas de audio/subtítulos y proporciones extendidas en el reproductor. Los briefs de cada rol están en `agents/`. El estado del tablero está en `docs/PLAN.md`.

## Reglas del proyecto

- **Revisor obligatorio en cada cambio**: ningún cambio de código, documentación, versión ni release se da por bueno sin que un agente **Revisor** independiente (solo lectura, sin editar ni commitear) revise el diff completo y dé su visto bueno. Si el autor o el lead corrigen algo tras la revisión, el revisor hace una nueva pasada sobre el diff final antes de publicar.
- **Sin dependencias innecesarias**: Compose (BOM), Media3/ExoPlayer, OkHttp, Coil 2, coroutines, org.json (del SDK; solo para JSON chicos, no para catálogos grandes). Iconos extra con `ImageVector` propio en `ui/theme/LumoIcons.kt`.
- **Reproductor confirmado**: **ExoPlayer / Media3** (no VLC). Soporta HLS, MPEG-TS y MP4.
- **Todo pensado para TV**: la app se maneja 100 % con D-pad. Cualquier elemento interactivo debe ser un `FocusableSurface` (escala + borde + fondo animados al enfocar, click con OK/Enter vía `Modifier.clickable`).
- **Texto en TV**: no hay teclado de sistema. Todo texto se pide con `TextInputScreen` (teclado en pantalla) a través de `askText(...)` en `ui/App.kt`; además levanta un mini portal web en `http://IP_DEL_TV:8787` para pegar URLs desde el celular (`data/WebPortal.kt`).
- **Colores/tamaños**: usar `Lumo.*` y `MaterialTheme.typography.*`, no colores hardcodeados (salvo scrims/overlays y el arte de los vectores del logo/banner). El acento sale de la paleta activa (8 paletas: Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde, Dorado), seleccionable en Ajustes → Apariencia, persistente y aplicada en vivo. Los colores oscuros (`Bg`, `BgTop`, `Surface*`, `Stroke`) se derivan del acento, y el fondo de pantalla elegido (Plano, Aurora, Textura, Ondas o imagen propia) se tiñe con `Lumo.Accent` + `Lumo.Glow`.
- **Autoactualización**: `UpdateManager` consulta `https://api.github.com/repos/peputogamer2/lumo-tv/releases/latest` (repo de GitHub sin renombrar), compara con la versión instalada (`AppUpdate.isNewer`), descarga el APK por HTTPS, valida que el paquete sea `com.lumotv.iptv`, y lo instala con `FileProvider` (authority `${applicationId}.updates`, `res/xml/update_paths.xml`), permiso `REQUEST_INSTALL_PACKAGES` y `ACTION_MANAGE_UNKNOWN_APP_SOURCES` si falta. Las revisiones automáticas se pueden desactivar en Ajustes; la búsqueda manual siempre está disponible. Al publicar una release, el asset debe llamarse `lonco-iptv.apk` (o `app-release.apk`, también aceptado) y estar firmado con la misma clave para instalar encima.
- **Red**: siempre con `User-Agent` (`DEFAULT_USER_AGENT` o el del canal), `usesCleartextTraffic=true` porque las listas IPTV suelen ser HTTP plano. Los headers por canal (`#EXTVLCOPT`, `|User-Agent=`) se respetan en el reproductor.
- **No romper la lógica pura**: `M3uParser`, `XmltvParser`, `XtreamApi`, `StreamingJson` (`data/xtream`), `CatalogCodec` (formato), `PlaybackProgress`, `SearchEngine` y `LiveSections` (`ui/screens`, sin Android) se testean en la JVM con JUnit.
- **Navegación**: pila simple en `ui/App.kt` (`Route`). Atrás hace `pop()` si hay pila; en una sección de primer nivel vuelve a Inicio; en Inicio, una pulsación abre el buscador y dos seguidas muestran la confirmación de salida. El reproductor es una ruta `Route.Player(channel, queue, index)`; la cola es la sección/filtro/búsqueda desde donde se entró (zapping con flechas acotado a esa sección). El Sidebar tiene Inicio, TV en vivo, Películas, Series, Carpetas, Buscar, Cuentas, Favoritos y Ajustes; Home muestra “Tus cuentas”, “Secciones” (con Carpetas), “Favoritos”, “Carpetas” y “Continuar viendo”. El estado de filtros/scroll/foco por pantalla se conserva en `ui/ScreenState.kt` mientras la app vive.
- **Carpetas personales**: el usuario crea todas las carpetas que quiera (`Route.Folders`, `Route.FolderDetail(folderId)`), guarda canales/películas/series desde la propia carpeta, desde el detalle de serie o desde el botón “Carpetas” del OSD, las marca en favoritos y las busca localmente siempre; el buscador global solo incluye carpetas si `repo.searchFolders` está activado (“Incluir carpetas en el buscador global”). Cada carpeta se lista automáticamente en Carpetas y en Inicio; el zapping dentro de una carpeta se acota a sus ítems del mismo tipo. La lógica pura vive en `data/model/Folders.kt` (con test JVM) y la persistencia en `PlaylistStore` (`folders`, `favorite_folders`, `search_folders`).
- **Listas grandes**: asumir 50–100k entradas (p. ej. ~11k canales + ~94k películas + ~23k series, JSON de 36 MB y 20 MB).
  - **Carga en etapas**: primero canales en vivo (UI usable de inmediato); después películas y series con estado “Cargando…” no bloqueante. Si falla una sección, conservar el catálogo parcial.
  - **JSON en streaming** con `StreamingJson` (objeto por objeto, sin árbol `org.json`); EPG XMLTV también en streaming.
  - **XmltvParser (v1.2.1)**: guarda solo actual+siguiente por canal en streaming, **sin listas intermedias**; salta programas no candidatos y reutiliza formateadores (evitar picos de +70 MB).
  - **Caché binaria compacta por sección** en `filesDir/catalog_<sourceId>_<kind>.bin` vía `CatalogCodec` (escritura atómica con `.tmp`); no volver a un único JSON gigante. TTL 6 h; refresh manual desde Ajustes. `CatalogCodec.read` deduplica strings repetidos con un pool local; `PlaylistStore.loadSections` elimina los `catalog_<id>.json` legacy de v1.1.0.
  - **Catalog con slices compartidas**: `withEpg()` reutiliza las slices (live/movies/series/byId) y no re-filtra los ~128k canales al llegar el EPG. El EPG se carga **después** de películas y series (no en paralelo).
  - Parsing y red fuera del hilo principal; EPG reducido a “actual + siguiente” por canal. `android:largeHeap="true"` en el manifest da más margen de heap a cuentas gigantes.
- **Diagnóstico de cierres**: `CrashLog` (`app/src/main/java/com/lumotv/iptv/CrashLog.kt`, instalado en `LumoApplication`) escribe el último cierre inesperado en `filesDir/last_crash.txt` (fecha, hilo, memoria y stack) y se muestra en Ajustes → “Último cierre inesperado”.
- **Bienvenida y novedades**: al estrenar `versionCode` se muestra `WelcomeScreen` con las novedades de todas las versiones desde v1.0.0 (la constante `CURRENT_VERSION` de `ui/screens/ReleaseNotes.kt` debe coincidir con `versionName`); también se abre desde Ajustes → “Ver novedades”. Al subir versión, actualizar `ReleaseNotes.kt`, README y `docs/PLAN.md`.
- **Progreso VOD**: películas y episodios guardan posición y se reanudan automáticamente (`PlaybackProgress`); barra de progreso en pósters, Continuar viendo, resultados y episodios; botón “Desde el inicio” en el OSD y “Borrar progreso” en Ajustes. En vivo no se guarda progreso.
- **Búsqueda global**: `SearchEngine` en segundo plano, agrupada en Canales / Películas / Series, insensible a tildes y mayúsculas.
- **Regla legal del repo**: Lonco IPTV se presenta como un reproductor IPTV (nada más). El repo **no incluye ni vende listas ni contenido**; las listas M3U/cuentas Xtream las agrega el usuario. Las únicas listas recomendadas en README deben ser públicas y legales (**iptv-org Chile**, **iptv-org Español**, **Free-TV/IPTV**). **Nunca** incluir en el repo listas no verificadas, credenciales ni fuentes distintas a las públicas y legales.

## Comandos

```powershell
# Toolchain local (no está en el PATH): JDK 17 en .tools\jdk, SDK en %LOCALAPPDATA%\Android\Sdk
$env:JAVA_HOME = (Get-ChildItem .tools\jdk -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat :app:testDebugUnitTest      # tests JVM (parsers, Xtream, módulos puros)
.\gradlew.bat :app:assembleDebug          # APK debug -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat :app:assembleRelease        # APK release minificado y firmado con la debug key (instalable)
```
`local.properties` ya apunta al SDK; `ANDROID_HOME` es suficiente.

## Convenciones de código

- Kotlin 2.2 · AGP 8.13 · Gradle 8.14.3 · compileSdk/targetSdk 36 · minSdk 24 · JVM 17.
- Paquetes: `data.model`, `data.m3u`, `data.xmltv`, `data.xtream`, `ui.theme`, `ui.components`, `ui.screens`, `ui.player`.
- Comentarios y textos de UI en español (es-CL), sin tildes innecesarias en identificadores.
- No commitear `.tools/`, `build/`, `local.properties` (ver `.gitignore`).

## Al tocar la UI

- Cada pantalla pide foco inicial a su primer elemento con `LaunchedEffect { delay(~170); runCatching { focusRequester.requestFocus() } }`.
- Para pedir foco al primer ítem de una grilla tras cambiar de categoría, reutilizar el `FocusRequester` estable asignado a `index == 0` (no crear uno nuevo por ítem).
- Al añadir una pantalla: crear el `Route`, añadir la rama en `ui/App.kt` y el ítem en `Sidebar` si corresponde.

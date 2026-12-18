# Lumo TV — Guía para agentes

**Reproductor IPTV** para **TCL con Google TV / Android TV** (Kotlin + Jetpack Compose + Media3/ExoPlayer).
La app se llama **Lumo TV**, el paquete es `com.lumotv.iptv` y todo el código del cliente vive en `app/`.
Versión actual: **1.2.0** (`versionCode = 3`). Es solo un reproductor: **no incluye, vende ni distribuye listas ni contenido**; las listas M3U/Xtream las agrega el usuario.

## Equipo de agentes (cómo se trabajó este repo)

| Agente | Responsabilidad | Archivos que posee |
|---|---|---|
| **Arquitecto** | Scaffold Gradle, versiones, manifest, recursos, toolchain, notas legales | `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/`, `README.md`, `AGENTS.md`, `docs/PLAN.md`, `agents/` |
| **Datos** | Modelos, parser M3U, XMLTV/EPG en streaming, Xtream Codes, JSON en streaming, caché binaria por sección, carga en etapas, progreso, persistencia | `app/src/main/java/com/lumotv/iptv/data/**` (`xtream/StreamingJson`, `CatalogCodec`, `PlaylistStore`, `CatalogRepository`, `PlaybackProgress`, `WebPortal`) |
| **UI** | Tema y 8 paletas de acento, componentes enfocables para D-pad, pantallas (Inicio, Cuentas, TV en vivo, Películas, Series, Favoritos, Búsqueda, Ajustes), búsqueda global, secciones virtuales, teclado en pantalla y portal web | `app/src/main/java/com/lumotv/iptv/ui/**` (excepto `ui/player/`), incluidas `ui/screens/AccountsScreen.kt`, `ui/screens/SearchEngine.kt`, `ui/screens/LiveSections.kt` y paletas en `ui/theme/` |
| **Reproductor** | ExoPlayer/Media3 (HLS/TS/MP4, no VLC), OSD, zapping, lista de canales, proporción, fallback HLS↔TS, errores, guardado/reanudación de progreso y “Desde el inicio” | `app/src/main/java/com/lumotv/iptv/ui/player/**` |
| **QA** | Tests JVM de parsers/URLs Xtream/módulos puros, build, lint, revisión de UX en TV y legalidad del repo | `app/src/test/**`, `scripts/**`, verificación |

En 1.2.0 se sumaron especialistas dentro de esos roles: **rendimiento/catálogo** (carga en etapas, `StreamingJson`, `CatalogCodec`), **búsqueda y progreso** (`SearchEngine`, `PlaybackProgress`), **secciones/cuentas** (`LiveSections`, `AccountsScreen`) y **tema/paletas** (8 acentos configurables). Los briefs de cada rol están en `agents/`. El estado del tablero está en `docs/PLAN.md`.

## Reglas del proyecto

- **Sin dependencias innecesarias**: Compose (BOM), Media3/ExoPlayer, OkHttp, Coil 2, coroutines, org.json (del SDK; solo para JSON chicos, no para catálogos grandes). Iconos extra con `ImageVector` propio en `ui/theme/LumoIcons.kt`.
- **Reproductor confirmado**: **ExoPlayer / Media3** (no VLC). Soporta HLS, MPEG-TS y MP4.
- **Todo pensado para TV**: la app se maneja 100 % con D-pad. Cualquier elemento interactivo debe ser un `FocusableSurface` (escala + borde + fondo animados al enfocar, click con OK/Enter vía `Modifier.clickable`).
- **Texto en TV**: no hay teclado de sistema. Todo texto se pide con `TextInputScreen` (teclado en pantalla) a través de `askText(...)` en `ui/App.kt`; además levanta un mini portal web en `http://IP_DEL_TV:8787` para pegar URLs desde el celular (`data/WebPortal.kt`).
- **Colores/tamaños**: usar `Lumo.*` y `MaterialTheme.typography.*`, no colores hardcodeados (salvo scrims/overlays). El acento sale de la paleta activa (8 paletas: Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde, Dorado), seleccionable en Ajustes → Apariencia, persistente y aplicada en vivo.
- **Red**: siempre con `User-Agent` (`DEFAULT_USER_AGENT` o el del canal), `usesCleartextTraffic=true` porque las listas IPTV suelen ser HTTP plano. Los headers por canal (`#EXTVLCOPT`, `|User-Agent=`) se respetan en el reproductor.
- **No romper la lógica pura**: `M3uParser`, `XmltvParser`, `XtreamApi`, `StreamingJson` (`data/xtream`), `CatalogCodec` (formato), `PlaybackProgress`, `SearchEngine` y `LiveSections` (`ui/screens`, sin Android) se testean en la JVM con JUnit.
- **Navegación**: pila simple en `ui/App.kt` (`Route`). Atrás = `pop()`. El reproductor es una ruta `Route.Player(channel, queue, index)`. El Sidebar tiene Inicio, TV en vivo, Películas, Series, Buscar, Cuentas, Favoritos y Ajustes; Home muestra “Tus cuentas”, “Secciones” y “Continuar viendo”.
- **Listas grandes**: asumir 50–100k entradas (p. ej. ~11k canales + ~94k películas + ~23k series, JSON de 36 MB y 20 MB).
  - **Carga en etapas**: primero canales en vivo (UI usable de inmediato); después películas y series con estado “Cargando…” no bloqueante. Si falla una sección, conservar el catálogo parcial.
  - **JSON en streaming** con `StreamingJson` (objeto por objeto, sin árbol `org.json`); EPG XMLTV también en streaming.
  - **Caché binaria compacta por sección** en `filesDir/catalog_<sourceId>_<kind>.bin` vía `CatalogCodec` (escritura atómica con `.tmp`); no volver a un único JSON gigante. TTL 6 h; refresh manual desde Ajustes.
  - Parsing y red fuera del hilo principal; EPG reducido a “actual + siguiente” por canal.
- **Progreso VOD**: películas y episodios guardan posición y se reanudan automáticamente (`PlaybackProgress`); barra de progreso en pósters, Continuar viendo, resultados y episodios; botón “Desde el inicio” en el OSD y “Borrar progreso” en Ajustes. En vivo no se guarda progreso.
- **Búsqueda global**: `SearchEngine` en segundo plano, agrupada en Canales / Películas / Series, insensible a tildes y mayúsculas.
- **Regla legal del repo**: Lumo TV se presenta como un reproductor IPTV (nada más). El repo **no incluye ni vende listas ni contenido**; las listas M3U/cuentas Xtream las agrega el usuario. Las únicas listas recomendadas en README deben ser públicas y legales (**iptv-org Chile**, **iptv-org Español**, **Free-TV/IPTV**). **Nunca** incluir en el repo listas no verificadas, credenciales ni fuentes distintas a las públicas y legales.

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

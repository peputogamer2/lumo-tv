# Lumo TV — Guía para agentes

Cliente IPTV para **TCL con Google TV / Android TV** (Kotlin + Jetpack Compose + Media3/ExoPlayer).
La app se llama **Lumo TV**, el paquete es `com.lumotv.iptv` y todo el código del cliente vive en `app/`.

## Equipo de agentes (cómo se trabajó este repo)

| Agente | Responsabilidad | Archivos que posee |
|---|---|---|
| **Arquitecto** | Scaffold Gradle, versiones, manifest, recursos, toolchain | `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/` |
| **Datos** | Modelos, parser M3U, XMLTV/EPG, Xtream Codes, caché/persistencia, repositorio | `app/src/main/java/com/lumotv/iptv/data/**` |
| **UI** | Tema, componentes enfocables para D-pad, pantallas (Inicio, TV en vivo, Películas, Series, Favoritos, Búsqueda, Ajustes), teclado en pantalla y portal web | `app/src/main/java/com/lumotv/iptv/ui/**` (excepto `ui/player/`) |
| **Reproductor** | ExoPlayer, OSD, zapping, lista de canales, proporción, fallback HLS↔TS, errores | `app/src/main/java/com/lumotv/iptv/ui/player/**` |
| **QA** | Tests JVM de parsers/URLs Xtream, build `assembleDebug`, revisión de UX en TV | `app/src/test/**`, verificación |

Los briefs de cada rol están en `agents/`. El estado del tablero está en `docs/PLAN.md`.

## Reglas del proyecto

- **Sin dependencias innecesarias**: Compose (BOM), Media3, OkHttp, Coil 2, coroutines, org.json (del SDK). Iconos extra con `ImageVector` propio en `ui/theme/LumoIcons.kt`.
- **Todo pensado para TV**: la app se maneja 100 % con D-pad. Cualquier elemento interactivo debe ser un `FocusableSurface` (escala + borde + fondo animados al enfocar, click con OK/Enter vía `Modifier.clickable`).
- **Texto en TV**: no hay teclado de sistema. Todo texto se pide con `TextInputScreen` (teclado en pantalla) a través de `askText(...)` en `ui/App.kt`; además levanta un mini portal web en `http://IP_DEL_TV:8787` para pegar URLs desde el celular (`data/WebPortal.kt`).
- **Colores/tamaños**: usar `Lumo.*` y `MaterialTheme.typography.*`, no colores hardcodeados (salvo scrims/overlays).
- **Red**: siempre con `User-Agent` (`DEFAULT_USER_AGENT` o el del canal), `usesCleartextTraffic=true` porque las listas IPTV suelen ser HTTP plano. Los headers por canal (`#EXTVLCOPT`, `|User-Agent=`) se respetan en el reproductor.
- **No romper la capa de datos pura**: `M3uParser`, `XmltvParser` y `XtreamApi` no dependen de Android (se testean en la JVM con JUnit).
- **Navegación**: pila simple en `ui/App.kt` (`Route`). Atrás = `pop()`. El reproductor es una ruta `Route.Player(channel, queue, index)`.
- **Listas grandes**: asumir 50–100k entradas. Parsing y red fuera del hilo principal, catálogo cacheado en `filesDir/catalog_<sourceId>.json`, EPG reducido a “actual + siguiente” por canal.

## Comandos

```powershell
# Toolchain local (no está en el PATH): JDK 17 en .tools\jdk, SDK en %LOCALAPPDATA%\Android\Sdk
$env:JAVA_HOME = (Get-ChildItem .tools\jdk -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat :app:testDebugUnitTest      # tests JVM (parsers, Xtream)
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
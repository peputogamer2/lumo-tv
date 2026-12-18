# Plan de trabajo — Lumo TV

## Objetivo
Cliente IPTV para TCL Google TV / Android TV con UI moderna, intuitiva y 100 % manejable con el control remoto (D-pad), compatible con listas M3U y Xtream Codes.

## Tablero

| # | Tarea | Agente | Estado |
|---|---|---|---|
| 1 | Toolchain: JDK 17, Android SDK 36, Gradle 8.14.3, wrapper | Arquitecto | Hecho |
| 2 | Scaffold Gradle (AGP 8.13.2, Kotlin 2.2.21, Compose BOM 2025.12.01, Media3 1.11.1) | Arquitecto | Hecho |
| 3 | Manifest TV (LEANBACK_LAUNCHER, banner, cleartext, landscape) + iconos/tema | Arquitecto | Hecho |
| 4 | Modelos + parser M3U (atributos, EXTGRP, EXTVLCOPT, KODIPROP, pipes) | Datos | Hecho |
| 5 | Parser XMLTV con ventana actual/siguiente + gzip | Datos | Hecho |
| 6 | Cliente Xtream (auth, live/vod/series, episodios, URLs, EPG) | Datos | Hecho |
| 7 | Persistencia (SharedPreferences + caché JSON) y CatalogRepository (carga, refresh, favoritos, recientes, EPG) | Datos | Hecho |
| 8 | Portal web local para pegar URLs desde el celular | Datos / UI | Hecho |
| 9 | Tema y componentes TV enfocables (FocusableSurface, Sidebar, tarjetas, chips, estados) | UI | Hecho |
| 10 | Pantallas: Onboarding/Inicio, TV en vivo, Películas, Series, Detalle de serie, Favoritos, Búsqueda, Ajustes, Teclado | UI | Hecho |
| 11 | Reproductor: ExoPlayer, OSD, zapping, lista de canales, proporción, favorito, fallback HLS↔TS, reintentos | Reproductor | Hecho |
| 12 | Navegación por pila + flujos de alta (askText) en App.kt | UI | Hecho |
| 13 | Tests JVM: M3uParserTest, XmltvParserTest, XtreamApiTest | QA | Hecho |
| 14 | Build `assembleDebug` + `assembleRelease` (firmado con debug key) + `lintDebug` | QA | Hecho: 10/10 tests, lint 0 errores, APK debug 15 MB / release 2,4 MB |
| 15 | Scripts `serve-apk.ps1` / `build.ps1` y guía de instalación en TCL | QA | Hecho |
| 16 | Corregido race de carga inicial, ids únicos para M3U duplicados, `@OptIn(UnstableApi)` de Media3, BOM Compose 2025.12.01 (compatible con AGP 8.13 / compileSdk 36) | QA | Hecho |
| 17 | Favoritos en TV en vivo (filtro + estado vacío), canal anterior (botón OSD + ⏮) y zap numérico 0-9 (ChannelEntry puro + test JVM) | UI / Reproductor / QA | Hecho: release v1.1.0 |

## Decisiones clave

- **Stack**: Kotlin + Jetpack Compose (Material 3) + Media3/ExoPlayer + OkHttp + Coil 2. Sin Leanback: el foco TV se implementa con `FocusableSurface` propio (escala + borde + fondo animados) y teclado en pantalla propio.
- **Tipo de fuente**: `M3U` (URL o `file://` importado) y `XTREAM` (player_api.php). Todo se normaliza a `Channel` con `MediaKind` (LIVE/MOVIE/SERIES/EPISODE).
- **EPG**: XMLTV (`.xml` o `.xml.gz`), se parsea en streaming y solo se guarda actual+siguiente por canal. En Xtream se usa `xmltv.php` automáticamente si no hay EPG propio.
- **Streams en vivo Xtream**: URL `.m3u8`; si falla, el reproductor alterna automáticamente a `.ts` (y viceversa).
- **Caché**: `filesDir/catalog_<sourceId>.json` con fingerprint de la fuente; TTL 6 h; refresh manual desde Ajustes.
- **Navegación**: pila de `Route` en memoria; el reproductor es una ruta (`Route.Player`).
- **Zap numérico y canal anterior**: el zap usa el número de orden dentro de la cola actual (1..N), confirma con OK/Enter o a los 1.6 s, y el canal anterior alterna con el último sintonizado.

## Próximos pasos sugeridos
- Guía EPG por canal en pantalla completa (parrilla horaria).
- Búsqueda global con paginación incremental / historial de búsquedas.
- Múltiples vistas simultáneas (multipantalla) y Picture-in-Picture.
- Perfil de usuario / control parental y bloqueo de categorías.
- Release firmado automático (keystore propio).
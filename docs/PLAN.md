# Plan de trabajo — Lumo TV

## Objetivo
Reproductor IPTV para TCL Google TV / Android TV con UI moderna, intuitiva y 100 % manejable con el control remoto (D-pad), compatible con listas M3U y Xtream Codes que agrega el usuario (la app no incluye ni vende listas ni contenido).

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
| 18 | Fix crash/carga lenta con cuentas grandes: carga en etapas (vivo primero, VOD después con “Cargando…”), JSON en streaming objeto por objeto (`StreamingJson`), caché binaria por sección (`CatalogCodec`, `filesDir/catalog_<sourceId>_<kind>.bin`), EPG XMLTV en streaming y catálogo parcial si falla una sección | Datos / UI / QA | Hecho |
| 19 | Navegación por cuentas y secciones: pantalla Cuentas, Sidebar con Buscar y Cuentas, Home con Tus cuentas / Secciones / Continuar viendo, secciones virtuales en TV en vivo (`LiveSections`) y panel lateral de categorías con contadores en Películas/Series | UI / Datos | Hecho |
| 20 | Progreso de películas y episodios (`PlaybackProgress`): guardado y reanudación automática, barra en pósters / Continuar viendo / resultados / episodios, botón “Desde el inicio” en OSD y “Borrar progreso” en Ajustes | Datos / UI / Reproductor | Hecho |
| 21 | Búsqueda global en segundo plano agrupada por Canales / Películas / Series, insensible a tildes y mayúsculas (`SearchEngine`) | Datos / UI | Hecho |
| 22 | Paletas de acento configurables (8: Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde, Dorado) en Ajustes → Apariencia, persistentes y aplicadas en vivo | UI | Hecho |
| 23 | Tests JVM de los nuevos módulos puros, build/lint y release v1.2.0 (versionCode 3) | QA / Arquitecto | Hecho: 75/75 tests, lint 0 errores, APK release 2.518.957 bytes, release v1.2.0 |
| 24 | Fix v1.2.1: XMLTV actual+siguiente en streaming, pool de strings en caché, slices compartidas de Catalog, EPG diferido con cancelación real, largeHeap y CrashLog | Datos / UI / QA / Revisor | Hecho: 88/88 tests, lint 0 errores, APK release 2.518.981 bytes, release v1.2.1 (versionCode 4) |
| 25 | Bienvenida con novedades por versión desde v1.0.0 + Ver novedades en Ajustes (`ReleaseNotes` / `WelcomeScreen`) | UI | Hecho |

## Decisiones clave

- **Stack**: Kotlin + Jetpack Compose (Material 3) + Media3/ExoPlayer + OkHttp + Coil 2. Sin Leanback: el foco TV se implementa con `FocusableSurface` propio (escala + borde + fondo animados) y teclado en pantalla propio.
- **Tipo de fuente**: `M3U` (URL o `file://` importado) y `XTREAM` (player_api.php). Todo se normaliza a `Channel` con `MediaKind` (LIVE/MOVIE/SERIES/EPISODE).
- **EPG**: XMLTV (`.xml` o `.xml.gz`), se parsea en streaming y solo se guarda actual+siguiente por canal. En Xtream se usa `xmltv.php` automáticamente si no hay EPG propio.
- **Streams en vivo Xtream**: URL `.m3u8`; si falla, el reproductor alterna automáticamente a `.ts` (y viceversa).
- **Caché binaria por sección** (`CatalogCodec`): `filesDir/catalog_<sourceId>_<kind>.bin` con formato binario compacto y escritura atómica (`.tmp`), en reemplazo del único JSON gigante; fingerprint de la fuente; TTL 6 h; refresh manual desde Ajustes.
- **Carga en etapas**: primero se cargan los canales en vivo y la UI queda usable; películas y series se cargan después con estado “Cargando…” no bloqueante. Si una sección falla, se conserva el catálogo parcial y el resto sigue funcionando.
- **JSON en streaming** (`StreamingJson`): las respuestas grandes de Xtream (p. ej. 36 MB / 20 MB, ~94k películas y ~23k series) se parsean objeto por objeto sin construir el árbol `org.json`; el EPG XMLTV también se descarga y parsea en streaming.
- **Navegación por secciones y cuentas**: pantalla Cuentas para cambiar de cuenta rápido; Sidebar con Buscar y Cuentas; Home con “Tus cuentas”, “Secciones” (TV en vivo, Películas, Series, Favoritos, Buscar) y “Continuar viendo”.
- **Secciones virtuales en TV en vivo** (`LiveSections`): Chile, Deportes, Latinoamérica, Infantil, Noticias, Entretenimiento e Internacional, además de las categorías reales de la lista. Películas/Series usan panel lateral de categorías con contadores.
- **Búsqueda global** (`SearchEngine`): en segundo plano, agrupada por Canales / Películas / Series, insensible a tildes y mayúsculas.
- **Progreso de reproducción** (`PlaybackProgress`): posición guardada y reanudada automáticamente en películas y episodios; barra de progreso en pósters, Continuar viendo, resultados y episodios; “Desde el inicio” en el OSD y “Borrar progreso” en Ajustes.
- **Paletas de color**: 8 acentos (Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde, Dorado) en Ajustes → Apariencia, persistentes y aplicados en vivo.
- **Reproductor**: ExoPlayer / Media3 confirmado (no VLC), HLS / MPEG-TS / MP4.
- **Nota legal**: Lumo TV es solo un reproductor IPTV; el repo no incluye, vende ni distribuye listas ni contenido. Las listas M3U/cuentas Xtream las agrega el usuario; en README solo se recomiendan listas públicas y legales (iptv-org Chile, iptv-org Español, Free-TV/IPTV). Solo usa streaming estándar HTTP/HTTPS (HLS `.m3u8`, MPEG-TS, MP4), sin P2P ni protocolos que compartan ancho de banda hacia afuera.
- **Portal web móvil**: la página de `http://IP_DE_TV:8787` es desplazable en celulares incluso con el teclado abierto (viewport con `interactive-widget=resizes-content`, `overflow-y:auto`, `touch-action:pan-y`).
- **Caché de imágenes**: Coil limitado a 12 % del heap en memoria y 64 MB en disco para que miles de logos no llenen la memoria del TV.
- **Fix v1.2.1 (cuentas Xtream gigantes)**: la v1.2.0 cargaba y luego cerraba en una TCL Google TV con ~10.971 canales en vivo / 93.949 películas / 23.261 series. Diagnóstico medido: catálogo de 128k canales (~90 MB retenidos), pico de +73 MB del parser XMLTV al acumular programas de la ventana, strings duplicados (group/sourceId) en la caché binaria y EPG lanzado en paralelo con películas.
  - `XmltvParser` guarda solo actual+siguiente por canal en streaming, sin listas intermedias; salta programas no candidatos y reutiliza formateadores.
  - `CatalogCodec.read` deduplica strings repetidos con un pool local; `PlaylistStore.loadSections` elimina los `catalog_<id>.json` legacy de v1.1.0.
  - `Catalog` comparte slices (live/movies/series/byId) con `withEpg()` para no re-filtrar 128k canales cuando llega el EPG; el EPG se carga después de películas y series (no en paralelo).
  - El EPG cancela su `Call` de OkHttp al cambiar de cuenta o recargar (no queda una descarga vieja compitiendo), aplica el resultado solo si sigue siendo la llamada vigente y tolera `OutOfMemoryError` sin tumbar la app; las secciones se liberan al reemplazarse y un refresco reutiliza el catálogo visible en vez de releer otra copia desde disco.
  - `XmltvParser` usa `ThreadLocal` con `initialValue()` (compatible con minSdk 24; evita `withInitial`, API 26). Validado por un agente Revisor independiente en cada cambio.
- **largeHeap**: `android:largeHeap="true"` en el manifest para dar más margen de heap a cuentas gigantes en TV; es un colchón, no sustituye el recorte de memoria del fix.
- **Registro de crashes** (`CrashLog`): guarda el último cierre inesperado en `filesDir/last_crash.txt` (fecha, hilo, memoria y stack, máx. 4000 caracteres); se diagnostica desde Ajustes → “Último cierre inesperado” sin ADB. Se instala en `LumoApplication` y se puede borrar desde Ajustes.
- **Bienvenida con novedades** (`ReleaseNotes` / `WelcomeScreen`): al estrenar versión (versionCode nuevo) se muestra una pantalla de bienvenida con las novedades de todas las versiones desde v1.0.0; también accesible desde Ajustes → “Ver novedades”.

## Próximos pasos sugeridos
- Verificar en TV real el fix v1.2.1 con la cuenta gigante (sin cierre inesperado, EPG diferido y bienvenida al estrenar versión) y publicar la release v1.2.1.
- Revisar `last_crash.txt` tras pruebas extensas para detectar nuevos picos de memoria.
- Guía EPG por canal en pantalla completa (parrilla horaria).
- Paginación incremental e historial en la búsqueda global.
- Múltiples vistas simultáneas (multipantalla) y Picture-in-Picture.
- Perfil de usuario / control parental y bloqueo de categorías.
- Release firmado automático (keystore propio).
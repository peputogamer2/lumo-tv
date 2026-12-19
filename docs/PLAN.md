# Plan de trabajo — Lonco IPTV (antes Lumo TV)

## v1.7.0 · Pruebas de aceptación

- [ ] Mantener ▶ en una película: por defecto igual que antes (máx. 2 min); con "El doble" sigue hasta 4 min.
- [ ] Ajustes: salto máximo y rapidez cambian lo anterior; el tiempo aproximado se actualiza.
- [ ] Ficha de película (Xtream) muestra la sinopsis bajo el nombre, género/dirección/reparto y botón Sinopsis.
- [ ] En Ajustes, editando una opción, ▲ ▼ salen de la edición y se mueven de fila.

## v1.6.0 · Pruebas de aceptación

- [ ] Abrir una película desde Películas, Inicio, Favoritos, Buscar y Carpetas muestra su ficha; Reproducir/Continuar con OK; Desde el inicio borra el progreso.
- [ ] Un toque de ▶ en una película salta exactamente el salto configurado; tres toques seguidos suman tres saltos.
- [ ] Mantener ▶: la imagen va cambiando mientras avanza; al soltar sigue desde ahí.
- [ ] Ajustes: reloj y adelantar solo cambian tras OK; Atrás confirma sin salir de Ajustes.
- [ ] Reloj en las cuatro esquinas y tres tamaños se ve integrado.
- [ ] Valores por defecto (subtítulos) y Restablecer ajustes de la app funcionan; listas y favoritos quedan.

## v1.5.0 · Pruebas de aceptación

- [ ] Elegir audio/subtítulos en una película, salir y volver: se conservan. En una serie, otro episodio usa los mismos (también apagados).
- [ ] Estilo de subtítulos desde el OSD y desde Ajustes: cada opción cambia la vista previa y los subtítulos reales; Atrás guarda y vuelve.
- [ ] TV en vivo con controles abiertos: ▲ ▼ cambian de canal y el menú sigue abierto.
- [ ] Con la barra lateral escondida, entrar a una película/serie y volver: sigue escondida; ◀ desde categorías la muestra.
- [ ] Reloj: Desactivado / Solo sin barra lateral / Siempre; esquina, tamaño, formato y fecha se aplican al momento.
- [ ] Ajustes → Sobre nosotros muestra "Creado por Mateo Benjamin Zapata Dumuleo para la familia Dumuleo".

## v1.4.0 · Pruebas de aceptación

- Elegir cada fondo y reiniciar. Verificar el estilo y el acento recuperados.
- Ver más de 15 s de dos episodios de la misma serie y salir antes de los últimos 20 s. Comprobar que Inicio reanuda el último y que los cambios de canal no lo desplazan.
- En TV, Películas y Series, comprobar nombres largos, corazón de favoritos, vuelta al menú con ◀ y regreso a la categoría con ▶.
- En TV comprobar OK, Canales, lista filtrada y Atrás. Con los controles de un episodio abiertos probar ▲, pulsación corta y sostenida de ◀ ▶, y soltar tanto en pausa como durante la reproducción.
- En directo verificar una señal con retroceso y otra sin él. Comprobar que se mantienen el cambio de canal con ▲ ▼ y la entrada por número.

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
| 26 | v1.3.0 — Renombre global a **Lonco IPTV** + logo lonco mapuche (ícono y banner) | UI / Arquitecto | Hecho |
| 27 | v1.3.0 — Memoria de contexto: conservar categoría, sección virtual, filtro Favoritos, scroll y foco al volver del reproductor/detalle/búsqueda/otra sección (`ui/ScreenState.kt`) | UI | Hecho |
| 28 | v1.3.0 — Favoritos como acceso rápido: pestañas Todos/Canales/Películas/Series, fila en Inicio, favorito en detalle de serie, filtro ♥ Favoritos, secciones y categorías favoritas (`FavoriteKeys`) | UI / Datos | Hecho |
| 29 | v1.3.0 — Navegación: Atrás vuelve a Inicio en secciones, 1 pulsación en Inicio abre buscador, 2 pulsaciones confirman salida; atajo de búsqueda con tecla Menú/Buscar | UI | Hecho |
| 30 | v1.3.0 — Reproductor: pista de audio y subtítulos si existen, panel Opciones D-pad, proporciones Ajustar/Rellenar/Zoom/16:9/4:3, sinopsis en OSD; zapping con flechas limitado a la sección actual | Reproductor / UI | Hecho |
| 31 | v1.3.0 — Sinopsis en series y películas cuando la lista la trae (detalle de serie, Películas/Series y reproductor) | UI / Reproductor | Hecho |
| 32 | v1.3.0 — Autoactualización GitHub: `AppUpdate` (versión pura + tests), `UpdateManager` (consulta, descarga APK, FileProvider, permiso), aviso en Inicio, sección Actualizaciones en Ajustes con Buscar actualización, estado y interruptor de automáticas | Datos / UI | Hecho |
| 33 | v1.3.0 — Tema y fondos: color de botones tiñe superficies, fondos Plano/Aurora/Textura mapuche/Ondas + imagen propia, contraste de textos; revisión de Crítico de UI y Revisor de código en tiempo real | UI / Revisor / Crítico UI | Hecho |
| 34 | v1.3.0 — **Carpetas personales**: sección `Carpetas` (Sidebar + Home + Favoritos), carpetas ilimitadas con canales/películas/series guardados (`Folder` + `FolderRules`), favoritos de carpetas, búsqueda local siempre disponible y búsqueda global opt-in (“Incluir carpetas en el buscador global”), detalle con renombrar/eliminar/añadir contenido, `FolderPickerOverlay` desde el detalle de serie y el OSD del reproductor, zapping acotado a la carpeta | Datos / UI / Reproductor | Hecho |
| 35 | v1.3.0 — Optimización de motor, datos, reproductor y UI + QA: optimizador dedicado, revisor de optimización, cazadores de bugs (datos/actualizador y UI/reproductor), 2.º revisor de código y 2.º crítico de UI; correcciones de la crítica #1 (A1/A3/A4, M1–M10, B-1..B-9) y verificación independiente de cada corrección | Optimizador / QA / Revisores / Crítico UI / UI | Hecho |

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
- **Nota legal**: Lonco IPTV es solo un reproductor IPTV; el repo no incluye, vende ni distribuye listas ni contenido. Las listas M3U/cuentas Xtream las agrega el usuario; en README solo se recomiendan listas públicas y legales (iptv-org Chile, iptv-org Español, Free-TV/IPTV). Solo usa streaming estándar HTTP/HTTPS (HLS `.m3u8`, MPEG-TS, MP4), sin P2P ni protocolos que compartan ancho de banda hacia afuera.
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

- **Renombre v1.3.0 (Lonco IPTV)**: solo cambian textos/recursos/logo (`app_name`, `Theme.Lonco`, `lonco_*`, `ic_launcher`, `banner`, docs). Se mantienen `applicationId = com.lumotv.iptv`, `namespace`, preferencias `lumo_prefs`, ids de rutas y el repo GitHub `peputogamer2/lumo-tv` para que la actualización desde v1.2.1 se instale encima sin perder listas, favoritos, progreso, paleta ni fondos.
- **Memoria de navegación** (`ui/ScreenState.kt`): holder recordado en `LumoApp` por encima de la navegación, con estado por `sourceId` (TV en vivo: categoría/sección virtual/filtro/scroll; Películas y Series: categoría o ♥ Favoritos/scroll; Detalle de serie: temporada/episodios; Favoritos: pestaña). El reproductor y el teclado siguen reemplazando la composición, pero al volver la pantalla restaura su contexto.
- **Favoritos y secciones favoritas** (`data/model/SectionFavorites.kt`): `FavoriteKeys` genera claves `sourceId|tipo|valor` (`lsec`, `lcat`, `mcat`, `scat`); `PlaylistStore` guarda `favorite_sections` y `CatalogRepository` expone `favoriteSections`, `toggleSectionFavorite` y `clearFavoriteSections` (`clearFavorites` limpia ambos). Las categorías normales y las secciones virtuales de TV en vivo, y las categorías de Películas y Series se pueden fijar con el corazón de `CatRow`; el acceso directo aplica la selección antes de navegar.
- **Zapping con flechas por sección**: `Route.Player(channel, queue, index)` recibe la cola de la sección/filtro/búsqueda desde donde se entró; `◀ ▶` y la lista de canales se mueven solo dentro de esa cola.
- **Atrás y búsqueda**: en una sección de primer nivel Atrás vuelve a Inicio; en Inicio, una pulsación abre el buscador (ventana ~550 ms) y dos seguidas muestran “¿Salir de la aplicación?” con Cancelar/Salir. La tecla Menú/Buscar del control abre el buscador desde las pantallas principales y `Key.Back`/`Escape` maneja Atrás sin chocar con el reproductor ni el teclado.
- **Reproductor v1.3.0**: pistas reales de ExoPlayer (`currentTracks`) para audio y subtítulos con `TrackSelectionParameters`/`TrackSelectionOverride`, panel Opciones enfocable con D-pad, y proporciones `FIT`, `FILL`, `ZOOM`, `16:9` y `4:3` (con `PlayerView.setAspectRatio` para las fijas). La proporción elegida se conserva al cambiar de canal. La sinopsis del OSD se muestra si `channel.plot` no está vacío.
- **Sinopsis**: `Channel.plot` ya viene de Xtream (películas, series y episodios). Se muestra en el detalle de serie, en Películas/Series cuando el ítem enfocado tiene sinopsis y en el OSD del reproductor; overlay 100 % D-pad con scroll y cierre con Atrás.
- **Tema y fondos v1.3.0**: `LumoPalette` añade `glow` (color secundario); `Lumo` deriva `Bg/BgTop/Surface/SurfaceHigh/SurfaceSoft/Stroke` del acento activo (se recalculan al cambiar de paleta) y expone `Glow`/`Deep`. `BackgroundStyle` define `plano`, `aurora`, `textura` (greca/rombos mapuche), `ondas` e `imagen`; `ui/components/Backdrops.kt` los dibuja con el acento y su secundario, y la imagen propia se copia a `filesDir/backgrounds/` (máx. 20 MB) con un velo oscuro para legibilidad. `TextMuted` subió a `#8B95B5` para contraste en TV.
- **Autoactualización v1.3.0**: `AppUpdate` (objeto puro: `parseVersion`, `isNewer`, `parseRelease`, elige `lonco-iptv.apk` → `app-release.apk` → cualquier `.apk`; fallback con tag URL-encoded) y `UpdateManager` (OkHttp, `releases/latest` con `Accept: application/vnd.github+json`; revisa al abrir y cada 6 h si las automáticas están activas; guarda `update_last_check`, `update_auto`, `update_skipped_version`; descarga por HTTPS a `filesDir/updates/lonco-iptv-<version>.apk` con `.part` atómico, verifica `PK`, tamaño y `packageName` con `PackageManager`; instala con `FileProvider` authority `${applicationId}.updates`, `clipData` y `ACTION_VIEW`, pidiendo `ACTION_MANAGE_UNKNOWN_APP_SOURCES` en Android 8+; al volver a la app reintenta si ya se concedió el permiso). Ajustes → Actualizaciones muestra versión instalada, interruptor de automáticas, estado, Buscar actualización y Actualizar/Instalar/Reintentar. Aviso en Inicio con Actualizar/Después.
- **Carpetas personales v1.3.0** (`data/model/Folders.kt`): `Folder(id, name, itemIds, createdAt)` es global (no por cuenta) y guarda ids de `Channel` del catálogo activo; `FolderRules` (puro, con `FoldersTest`) resuelve ítems con `catalog.byId`, serializa/parsea, aplica altas/bajas con límites (`MAX_NAME = 40`, `MAX_ITEMS = 5000`), normaliza y busca por nombre. `PlaylistStore` persiste `folders`, `favorite_folders` y `search_folders`; `CatalogRepository` expone `folders`, `favoriteFolders`, `searchFolders` y las operaciones `createFolder`/`renameFolder`/`deleteFolder`/`addToFolder`/`removeFromFolder`/`toggleFolderItem`/`toggleFolderFavorite`/`setSearchFolders`. Cada carpeta es una sección propia (`Route.Folders`, `Route.FolderDetail(folderId)`, `navSection() = "folders"`), se lista automáticamente en Carpetas y en Inicio, se puede marcar en favoritos, tiene búsqueda local siempre disponible y aparece en el buscador global solo si `searchFolders` está activo (opt-in). El zapping dentro de una carpeta usa como cola solo los ítems de esa carpeta del mismo tipo; las series abren su detalle. `clearFavorites()` limpia favoritos y secciones favoritas, no las carpetas.
- **Optimización v1.3.0**: además de los implementadores, un agente **Optimizador** revisa motor/datos (`CatalogRepository`, `PlaylistStore`, parsers, `SearchEngine`, `UpdateManager`), tema/fondos/componentes y propone mejoras para reproductor y pantallas; un **Revisor de optimización** valida que no cambien comportamiento y que los tests pasen. Se suman cazadores de bugs de datos/actualizador y de UI/reproductor, un segundo revisor de código y un segundo crítico de UI; los hallazgos van a los implementadores y cada corrección se valida por un revisor independiente.

## Próximos pasos sugeridos
- Verificar en TV real la actualización desde v1.2.1 → v1.3.0 con el instalador integrado (permiso de fuentes desconocidas la primera vez) y el renombre visible en el launcher.
- Verificar en TV real el fix v1.2.1 con la cuenta gigante (sin cierre inesperado, EPG diferido y bienvenida al estrenar versión) y publicar la release v1.3.0.
- Revisar `last_crash.txt` tras pruebas extensas para detectar nuevos picos de memoria.
- Guía EPG por canal en pantalla completa (parrilla horaria).
- Paginación incremental e historial en la búsqueda global.
- Múltiples vistas simultáneas (multipantalla) y Picture-in-Picture.
- Perfil de usuario / control parental y bloqueo de categorías.
- Release firmado automático (keystore propio).
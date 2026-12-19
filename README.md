# Lonco IPTV · Reproductor IPTV para Android TV / Google TV (TCL)

**Versión actual: v1.7.0** · [Descargar APK](https://github.com/peputogamer2/lumo-tv/releases/download/v1.7.0/lonco-iptv.apk)

> Antes llamado Lumo TV. El paquete Android (`com.lumotv.iptv`) se mantiene igual para que la actualización desde v1.2.1 se instale encima sin perder listas, favoritos ni progreso.

**Lonco IPTV es un reproductor IPTV para Android TV / Google TV**: no incluye listas ni contenido.
Tú agregas tus propias listas **M3U/M3U8** (URL o archivo) o cuentas **Xtream Codes**; la app carga el
**EPG XMLTV** y reproduce HLS, MPEG-TS y MP4 con **ExoPlayer (Media3)**. Nativo, moderno y pensado
para manejarse **solo con el control remoto (D-pad)**.

## Funcionalidades

- **Reproductor IPTV, no listas**: compatible con listas M3U (get.php / .m3u / .m3u8), Xtream Codes (servidor + usuario + contraseña) y archivos `.m3u` importados (USB / almacenamiento). Las listas las pone el usuario.
- **Marca nueva (v1.3.0)**: la app se llama **Lonco IPTV**, con logo de un **lonco mapuche** (trarilonko y poncho) en el ícono y el banner de Android TV.
- **Actualizaciones desde la app**: al abrirse revisa GitHub Releases en segundo plano (y cada 6 h al volver a la app); si hay una versión nueva muestra un aviso en Inicio y en **Ajustes → Actualizaciones** con el botón **Actualizar**, que descarga el APK, pide permiso de instalación la primera vez y abre el instalador de Android. También hay **Buscar actualización** manual, se muestra tu **versión instalada** y puedes **desactivar las actualizaciones automáticas** desde **Ajustes → Actualizaciones**.
- **Memoria de navegación (v1.3.0)**: al entrar al reproductor, abrir una serie, buscar o cambiar de sección y volver, la app conserva la categoría, sección virtual o filtro Favoritos, el scroll y el foco donde estabas (TV en vivo, Películas, Series, Detalle de serie y Favoritos).
- **Favoritos como acceso rápido (v1.3.0)**: pantalla **Favoritos** con pestañas **Todos / Canales / Películas / Series** y contadores; fila de **Favoritos** en Inicio; botón de favorito en el detalle de series y filtro **♥ Favoritos** en Películas/Series. También puedes **fijar secciones y categorías en favoritos** (botón de corazón en la lista de categorías) y entrar directo desde Favoritos.
- **Búsqueda más fácil (v1.3.0)**: la tecla **Menú ☰** o **Buscar** del control abre el buscador desde cualquier pantalla principal, y el Sidebar mantiene su entrada **Buscar**.
- **Botón Atrás (v1.3.0)**: en una sección vuelve a Inicio (ya no cierra la app); en Inicio, **una pulsación** abre el buscador y **dos pulsaciones seguidas** preguntan si quieres salir.
- **Sinopsis (v1.3.0)**: si tu lista trae la sinopsis de películas o series, aparece el botón **Sinopsis** en el detalle de series, en Películas/Series y en el OSD del reproductor; ábrela con OK y ciérrala con Atrás.
- **Carpetas personales (v1.3.0)**: crea todas las **carpetas** que quieras en la sección **Carpetas** y guarda canales, películas y series para tenerlos cuando quieras. Cada carpeta aparece automáticamente como una sección propia (en Inicio y en Carpetas), se puede marcar en **favoritos** y tiene su propia búsqueda local. El **buscador global** incluye tus carpetas solo si marcas **Incluir carpetas en el buscador global** en Carpetas; si no, las buscas desde la sección Carpetas. Puedes añadir contenido desde la propia carpeta (**Añadir contenido**), desde el detalle de una serie o desde el botón **Guardar en carpeta** del reproductor.
- **Cuentas y secciones**: pantalla **Cuentas** para cambiar de cuenta rápido; Sidebar con **Carpetas**, **Buscar**, **Favoritos** y **Cuentas**; Home con **Tus cuentas**, **Secciones** (TV en vivo, Películas, Series, Favoritos, Buscar, Carpetas), **Favoritos**, **Carpetas** y **Continuar viendo** con progreso.
- **Carga en etapas para cuentas gigantes**: primero carga **canales en vivo** y la UI queda usable; luego **películas y series** con estado “Cargando…” no bloqueante. El JSON se parsea **en streaming objeto por objeto** (sin árbol `org.json`) y el catálogo se guarda en una **caché binaria compacta por sección** (`filesDir/catalog_<sourceId>_<kind>.bin`) con pool de strings para no duplicar valores repetidos. El EPG XMLTV se descarga y parsea en streaming guardando solo **actual + siguiente** por canal, y se carga después de películas y series. Si falla una sección, el catálogo parcial sigue disponible.
- **Estabilidad en TV**: `android:largeHeap="true"`, catálogo con slices compartidas para no re-filtrar al llegar el EPG, y registro del último cierre inesperado (`filesDir/last_crash.txt`) visible en **Ajustes → Último cierre inesperado**.
- **Bienvenida con novedades**: al estrenar una versión se muestra una pantalla de bienvenida con las novedades desde v1.0.0; también se puede revisar con **Ver novedades** en Ajustes.
- **TV en vivo**: secciones virtuales (**Chile, Deportes, Latinoamérica, Infantil, Noticias, Entretenimiento, Internacional**) + categorías reales, numeración, logos, EPG actual con barra de progreso, filtro **Favoritos** y estado vacío “Sin favoritos en vivo”.
- **Películas y Series**: panel lateral de categorías (con contadores) que reemplaza los chips horizontales; pósters con progreso; en Xtream las series abren el detalle con temporadas y episodios.
- **Progreso de películas y episodios**: se guarda y se **reanuda automáticamente**; barra de progreso en pósters, **Continuar viendo**, resultados de búsqueda y episodios; botón **Desde el inicio** en el OSD del reproductor y **Borrar progreso** en Ajustes.
- **Búsqueda global**: se ejecuta en segundo plano, es insensible a mayúsculas y tildes, y agrupa resultados en **Canales / Películas / Series**.
- **Colores y fondos configurables (v1.3.0)**: 16 paletas de acento (**Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde, Dorado, Celeste, Turquesa, Lima, Coral, Magenta, Plata, Vino, Ámbar**) en **Ajustes → Apariencia**; los botones, superficies y fondos se tiñen juntos con esa paleta. Fondos predeterminados **Plano, Aurora, Textura mapuche, Ondas, Cordillera, Estrellas, Telar, Prisma, Nebulosa, Puntos y Lluvia del sur**, más la opción de **elegir tu propia imagen de fondo** (se oscurece un poco para mantener la legibilidad).
- **Teclado en pantalla + portal web desde el celular**: al pedir un texto, la TV muestra un **QR** y la dirección `http://IP_DEL_TV:8787/?k=CÓDIGO` (también en **Ajustes → Escribir desde el celular**); la página se actualiza sola con cada dato que pida la TV, sin recargar; abres esa dirección en el celular y pegas la URL M3U larga con el teclado del teléfono. Adiós a escribir 120 caracteres con el control.
- **Reproductor ExoPlayer / Media3** (no VLC): `▲ ▼` (o CH+/CH−) cambia de canal dentro de la sección actual (zapping, sin abrir controles), `OK` abre los controles y **Canales** muestra la lista, `◀ ▶` muestra controles, `Atrás` sale. En el OSD: **Opciones** (proporción **Ajustar / Rellenar / Zoom / 16:9 / 4:3**, pista de **audio** y **subtítulos** si el contenido los trae), favorito, EPG, **Sinopsis** si hay y “Desde el inicio” en películas/episodios. Escribe `0-9` para sintonizar por número de canal (`OK` confirma al instante) y usa `⏮` (`MediaPrevious`) para volver al último canal visto. En películas/episodios `◀ ▶` = ±10 s sin abrir controles. Reintento automático y fallback `.m3u8` ↔ `.ts`. Soporta HLS, MPEG-TS y MP4.
- **Favoritos**, **Multi-lista** (varias listas guardadas, activar/actualizar/borrar, EPG propio opcional por lista).
- **Headers por canal**: respeta `#EXTVLCOPT` (User-Agent/Referer), `#KODIPROP` y `|User-Agent=…` típicos de listas M3U.

## Instalar en tu TCL

> Requisito: que tu TCL sea **Google TV / Android TV** (la mayoría de los TCL vendidos en Chile). Si es Roku TV, este APK no sirve.

1. **Compila el APK** (ver abajo) → el instalable es `app\build\outputs\apk\release\app-release.apk` (`debug\app-debug.apk` solo para probar).
2. En la TV: instala **Downloader by AFTVnews** desde Play Store (o activa *Opciones de desarrollador → Depuración USB/ADB*).
3. En el PC (carpeta del repo, en PowerShell): `.\scripts\serve-apk.ps1` → muestra una URL `http://IP_DE_TU_PC:8000/app-release.apk` en la LAN (no necesita administrador; si Windows pregunta por el firewall, permitir en redes privadas).
4. En Downloader escribe esa URL → descarga e instala. Abre **Lonco IPTV** desde la fila de apps o el launcher de Android TV.
5. **Sin PC**: en Downloader escribe la URL directa de la release **v1.7.0**:
   `https://github.com/peputogamer2/lumo-tv/releases/download/v1.7.0/lonco-iptv.apk`
   (si ya tienes Lumo TV v1.2.1 instalado, cuando salga la v1.3.0 la app te avisará y podrás actualizar desde **Ajustes → Actualizaciones** o desde el aviso de Inicio).
6. Alternativa por ADB (misma red Wi-Fi, con depuración activada):
   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $adb connect IP_DE_LA_TV:5555
   & $adb install -r app\build\outputs\apk\release\app-release.apk
   ```
7. También puedes copiar `app-release.apk` a un pendrive y abrirlo con un explorador de archivos en la TV.

## Uso rápido

1. Al abrir por primera vez pulsa **Lista M3U** o **Xtream Codes** y sigue las pantallas (o importa un `.m3u` desde **Ajustes**).
2. La carga va **por etapas**: primero aparecen los canales en vivo y ya puedes navegar; películas y series terminan de cargar en segundo plano con “Cargando…”. El catálogo queda cacheado por sección para los próximos inicios.
3. **TV en vivo** → elige una sección virtual (Chile, Deportes, etc.) o categoría real → canal → `OK` reproduce. El botón de corazón de cada sección/categoría la fija en **Favoritos**.
4. En **Películas** o **Series** elige categoría en el panel lateral (o **♥ Favoritos**); si el foco está sobre un título con sinopsis, pulsa **Sinopsis**; al salir de una película o episodio queda el progreso y aparece en **Continuar viendo**. En el OSD usa **Desde el inicio** para reiniciar.
5. **Buscar** (Sidebar, Home o la tecla **Menú ☰** del control) busca en canales, películas y series a la vez, sin importar tildes ni mayúsculas. **Cuentas** (Sidebar) cambia de lista al instante.
6. **Carpetas**: en el Sidebar entra a **Carpetas** → **Nueva carpeta** (ponle el nombre que quieras; puedes crear todas las que necesites). Dentro de una carpeta usa **Añadir contenido** para buscar y guardar canales, películas o series; con **Renombrar**, **Eliminar** y el corazón la administras, y **Favorito** la fija en Inicio/Favoritos. El interruptor **Incluir carpetas en el buscador global** decide si el buscador general busca también en tus carpetas; la búsqueda dentro de Carpetas y de cada carpeta funciona siempre.
7. Dentro del reproductor: `OK` controles → **Canales** para la lista · `▲ ▼` cambiar canal dentro de la sección actual (zapping) · `◀ ▶` ±10 s en VOD · tecla de pausa `⏯` pausa/continúa · `0-9` canal directo (`OK` confirma) · `⏮` último canal · `◀ ▶` controles en vivo (`▲ ▼` en VOD) · **Pistas y proporción** para proporción, audio y subtítulos · **Sinopsis** si la lista la trae · **Guardar en carpeta** para guardar lo que estás viendo · `Atrás` sale.
8. En **Ajustes** puedes actualizar la lista, agregar EPG XMLTV, cambiar el color de los botones y el fondo de pantalla en **Apariencia**, revisar **Actualizaciones** (versión instalada, interruptor de automáticas, **Buscar actualización** y **Actualizar**), **Ver novedades**, **Último cierre inesperado**, borrar el progreso de reproducción, limpiar historial/favoritos o borrar listas.

## Novedades

### v1.7.0 (versionCode 11) — Adelantar más lejos y sinopsis de películas

- Aceleración al mantener ◀ ▶ hasta ×24 (antes ×12), con la misma curva hasta el máximo anterior.
- Ajustes: salto máximo (30 s … automático) y rapidez para acelerar (con tiempo aproximado).
- Ficha de película con sinopsis visible bajo el nombre y botón Sinopsis; en Xtream se pide `get_vod_info` (género, dirección, reparto, duración).
- En Ajustes, ▲ ▼ durante la edición confirman y mueven de fila.

### v1.6.0 (versionCode 10) — Ficha de películas y adelantar configurable

- Ficha de película antes de reproducir (Reproducir/Continuar, Desde el inicio, favoritos, carpeta, sinopsis), con el estilo del detalle de serie.
- Adelantar/retroceder: un toque = un salto exacto, toques seguidos se suman y la vista previa va mostrando cuadros mientras se mantiene apretado.
- Ajustes → Adelantar y retroceder: salto de 1 s a 5 min y aceleración opcional (por defecto 10 s con aceleración).
- Opciones del reloj y del salto se editan con OK → ◀ ▶ → Atrás/OK.
- Reloj con el estilo del tema (pastilla translúcida, tipografía de la app).
- "Valores por defecto" en el editor de subtítulos y "Restablecer ajustes de la app" (incluye pistas recordadas).

### v1.5.0 (versionCode 9) — Subtítulos, pistas recordadas y reloj

- Audio y subtítulos elegidos se recuerdan por película y por serie completa (todos los episodios), incluido "subtítulos apagados".
- Editor de estilo de subtítulos con vista previa (tamaño, altura, posición horizontal, fuente, negrita, color de texto, borde y su grosor/color, sombra, fondo, color y opacidad), desde el reproductor y Ajustes. Los subtítulos los dibuja la app (texto e imagen PGS/DVB).
- TV en vivo: ▲ ▼ cambian de canal también con los controles abiertos.
- La barra lateral escondida se mantiene al volver del reproductor o del detalle de serie.
- Reloj opcional en una esquina (siempre o solo sin barra lateral), con esquina, tamaño, formato 24/12 h y fecha.
- Ajustes → Sobre nosotros: Creado por Mateo Benjamin Zapata Dumuleo para la familia Dumuleo.

### v1.4.0 (versionCode 8) — Categorías, fondos y reproducción

- Ajustes conserva los 12 estilos disponibles, incluida la imagen propia cuando se ha elegido un archivo.
- Las series vuelven a Inicio con el capítulo y la posición guardados. Abre una vez la ficha de una serie antigua para recuperar su progreso anterior.
- Al enfocar categorías se oculta la barra principal. ◀ desde el nombre la recupera y ▶ vuelve a la misma fila. Los nombres largos se muestran completos al enfocarlos.
- OK en TV abre los controles. El botón Canales conserva la lista y el filtro actuales. ▲ enfoca la barra y ▼ vuelve a los botones. ◀ ▶ desde la barra oculta el menú y activa la vista previa del salto. En directo requiere un canal con desplazamiento temporal.

### v1.3.2 (versionCode 7) — Arreglo de cierre al abrir
- `UpdateManager`: el `init` que restaura el aviso guardado corría antes de inicializar `installedVersionCache` (NPE en `Application.onCreate`) cuando había una actualización detectada. Ahora va después y está protegido con `runCatching`.

### v1.3.1 (versionCode 6) — Ahora se llama Lonco IPTV
- **Nuevo nombre: Lonco IPTV** (antes Lumo TV). Paquete `com.lumotv.iptv` sin cambios para actualizar encima sin perder datos.
- Portal con código de acceso aleatorio en la dirección/QR (`?k=123456`); sin él se rechaza. `allowBackup=false` para que las credenciales Xtream no vayan al respaldo de Google.
- En TV en vivo `▲ ▼` (o CH+/CH−) cambia de canal sin abrir los controles; un cartel muestra número, nombre y programa actual. `◀ ▶` en vivo abre los controles.
- En películas/episodios `◀ ▶` adelanta/retrocede sin abrir los controles, con vista previa del fotograma (saltos a fotogramas clave mientras se mantiene apretado), barra de progreso y minuto; al soltar hace el salto exacto y sigue reproduciendo.
- Fuera los botones Retroceder/Adelantar 10 s y Canal anterior del OSD (`⏮` sigue funcionando).
- Logo nuevo: lonco mapuche más realista (trarilonko y makuñ) en ícono, banner y junto al nombre en el Sidebar. Fuente del dibujo en `scripts/logo/art.py` (`python3 scripts/logo/gen.py salida app/src/main/res` regenera los vectores).
- Portal web persistente: la página del celular consulta `/state` cada segundo y se actualiza sola en cada campo; lo enviado se confirma directo en la TV. QR en la pantalla de escritura y en **Ajustes → Escribir desde el celular** (dependencia `com.google.zxing:core`).
- 7 fondos nuevos (Cordillera, Estrellas, Telar, Prisma, Nebulosa, Puntos, Lluvia del sur) y 8 colores nuevos (Celeste, Turquesa, Lima, Coral, Magenta, Plata, Vino, Ámbar).

### v1.3.0 (versionCode 5) — Lonco IPTV: nuevo nombre, fondos a tu color y más control
- **La app ahora se llama Lonco IPTV**, con nuevo logo de un lonco mapuche en el ícono y el banner. El paquete Android y las preferencias se mantienen para actualizar desde v1.2.1 sin perder datos.
- **Autoactualización desde GitHub**: revisa la última release al abrirse (y cada 6 h), avisa en Inicio y en Ajustes → Actualizaciones, descarga el APK y abre el instalador (pide permiso de fuentes desconocidas la primera vez). Botón **Buscar actualización** manual, **versión instalada** visible e interruptor para **desactivar las actualizaciones automáticas**.
- **La UI recuerda dónde estabas**: categoría, sección virtual, filtro Favoritos, scroll y foco se conservan al volver del reproductor, del detalle de serie, de la búsqueda o de otra sección. El detalle de serie no vuelve a pedir episodios ya cargados.
- **Favoritos como acceso rápido**: pestañas Todos / Canales / Películas / Series con contadores en Favoritos; fila de Favoritos en Inicio; botón de favorito en el detalle de series; filtro ♥ Favoritos en Películas y Series; **secciones y categorías favoritas** con botón de corazón y accesos directos.
- **Carpetas personales**: nueva sección **Carpetas** para crear todas las carpetas que quieras y guardar lo que te guste (canales, películas y series). Cada carpeta se agrega sola a tus secciones (Home y Carpetas), se puede marcar en **favoritos**, tiene búsqueda local y zapping acotado a su contenido; se administra con **Renombrar / Eliminar / Añadir contenido**. El **buscador global** busca en tus carpetas solo si marcas **Incluir carpetas en el buscador global**; si no, las buscas desde la sección Carpetas. También puedes guardar desde el detalle de serie y desde el botón **Guardar en carpeta** del reproductor.
- **Zapping con flechas dentro de la sección actual**: la cola de canales ahora es la sección/filtro/búsqueda desde donde entraste (TV en vivo, Favoritos, Inicio, búsqueda, Carpetas).
- **Búsqueda más fácil**: la tecla Menú/Buscar del control abre el buscador; en Inicio, Atrás una vez abre el buscador y dos veces seguidas pregunta si quieres salir; en otras secciones Atrás vuelve a Inicio.
- **Reproductor**: cambio de pista de audio y subtítulos si el contenido los trae (panel **Pistas y proporción** con D-pad), proporciones **Ajustar, Rellenar, Zoom, 16:9 y 4:3**, botón **Sinopsis** en el OSD cuando la lista la trae y botón **Guardar en carpeta** para guardar el contenido en tus carpetas. En películas y episodios el OSD incluye **Pausar/Reanudar**, **Retroceder 10 s** y **Adelantar 10 s** (además de ◀ ▶, las teclas ⏪/⏩ del mando y la tecla de pausa). Mantén apretado ◀ ▶ (o ⏪/⏩) y el salto se vuelve acumulativo y cada vez más rápido (hasta 120 s por paso); al soltar se detiene y se muestra «Adelantando/Retrocediendo ±N s».
- **Sinopsis** en películas y series cuando la lista la incluye: botón en el detalle de serie, en Películas/Series y en el reproductor.
- **Color y fondos**: el color de los botones tiñe también superficies y fondos; 4 fondos predeterminados (**Plano, Aurora, Textura mapuche, Ondas**) que cambian de color junto con los botones, además de tu propia **imagen de fondo**.
- **Pulido de UI**: más contraste en textos, foco inicial correcto en estados vacíos y errores, y textos más claros.

### v1.2.1 (versionCode 4) — fix de estabilidad para cuentas gigantes
- Corrige el cierre inesperado en cuentas Xtream muy grandes (~11k canales en vivo, ~94k películas, ~23k series).
- `XmltvParser` reescrito: guarda solo actual + siguiente por canal en streaming, sin listas intermedias; salta programas que no son candidatos y reutiliza formateadores.
- `CatalogCodec.read` deduplica strings repetidos con un pool local; `PlaylistStore.loadSections` elimina los `catalog_<id>.json` legacy de v1.1.0.
- `Catalog` comparte slices (live / movies / series / byId) con `withEpg()` para no re-filtrar 128k canales cuando llega el EPG; el EPG se carga después de películas y series (ya no en paralelo).
- Registro del último cierre inesperado en la TV (`CrashLog`, `filesDir/last_crash.txt`) visible en Ajustes → **Último cierre inesperado**.
- Pantalla de bienvenida con las novedades de todas las versiones desde v1.0.0 (`ReleaseNotes` / `WelcomeScreen`), visible al estrenar versión y desde **Ver novedades** en Ajustes.
- `android:largeHeap="true"` en el manifest.

### v1.2.0 (versionCode 3)
- Carga en etapas para cuentas grandes: canales en vivo primero y películas/series después con “Cargando…” no bloqueante; JSON en streaming (`StreamingJson`) y caché binaria por sección (`CatalogCodec`).
- Pantalla **Cuentas**, Sidebar con Buscar y Cuentas, Home con Tus cuentas / Secciones / Continuar viendo, secciones virtuales en TV en vivo (`LiveSections`) y panel lateral de categorías con contadores.
- Progreso de películas y episodios (`PlaybackProgress`): barra de progreso, Continuar viendo, “Desde el inicio” y “Borrar progreso”.
- Búsqueda global en segundo plano agrupada en Canales / Películas / Series, sin distinguir tildes ni mayúsculas.
- 8 paletas de acento configurables en Ajustes → Apariencia.

### v1.1.0 (versionCode 2)
- Favoritos en TV en vivo con filtro y estado vacío “Sin favoritos en vivo”.
- Botón **Canal anterior** en el OSD y tecla `⏮` (`MediaPrevious`).
- Zapping numérico directo `0-9` con confirmación por `OK`.

### v1.0.0 (versionCode 1)
- Lanzamiento inicial: listas M3U/M3U8 y archivos `.m3u`, cuentas Xtream Codes, EPG XMLTV, portal web desde el celular y reproductor ExoPlayer (Media3 / explayout).

## Listas recomendadas

Lonco IPTV **no incluye ni vende listas**: estas son fuentes públicas y gratuitas de terceros (iptv-org y Free-TV) que puedes pegar tú mismo en **Lista M3U**:

- **iptv-org Chile** (221 canales chilenos): `https://iptv-org.github.io/iptv/countries/cl.m3u`
- **iptv-org Español** (2472 canales en español): `https://iptv-org.github.io/iptv/languages/spa.m3u`
- **Free-TV/IPTV** (~2190 canales internacionales): `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8`

Más opciones (la lista global de iptv-org) y pasos detallados en [docs/LISTAS.md](docs/LISTAS.md).

## Compilar

```powershell
$env:JAVA_HOME = (Get-ChildItem .tools\jdk -Directory | Select-Object -First 1).FullName
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```
Salidas instalables:
- `app\build\outputs\apk\debug\app-debug.apk` (~15 MB, para probar)
- `app\build\outputs\apk\release\app-release.apk` (~2,5 MB, minificado y firmado con la debug key; sirve igual para instalar por sideload)

## Estructura

```
app/src/main/java/com/lumotv/iptv/
  data/          modelos (Catalog con slices compartidas), M3uParser, XmltvParser (streaming, solo actual+siguiente por canal),
                 XtreamApi + xtream/StreamingJson (JSON en streaming), CatalogCodec (caché binaria por sección con pool de strings),
                 PlaylistStore, CatalogRepository (carga en etapas, EPG diferido tras películas/series, fondos),
                 PlaybackProgress, WebPortal, model/SectionFavorites (claves de secciones favoritas),
                 model/Folders (Folder + FolderRules: serialización, altas/bajas, búsqueda por nombre),
                 update/AppUpdate (versión pura) + update/UpdateManager (GitHub Releases, descarga APK, instalador)
  CrashLog.kt    registro del último cierre inesperado (`filesDir/last_crash.txt`)
  ui/theme/      Lumo (colores derivados del acento, 16 paletas con color secundario), BackgroundStyle, LumoTheme, LumoIcons
  ui/components/ FocusableSurface, Sidebar (Inicio, TV en vivo, Películas, Series, Carpetas, Buscar, Favoritos, Cuentas, Ajustes),
                 tarjetas, chips, paneles, estados vacíos/error, Backdrops (Plano, Aurora, Textura, Ondas, Mi imagen),
                 FolderPickerOverlay (selector "Guardar en carpetas" desde el detalle de serie y el reproductor)
  ui/screens/    Home (Tus cuentas, Secciones, Favoritos, Carpetas, Continuar viendo), WelcomeScreen + ReleaseNotes (bienvenida y novedades),
                 AccountsScreen (Cuentas), Live + LiveSections (TV), Vod (Películas/Series), SeriesDetail, Favorites,
                 Folders (Carpetas: lista, carpetas favoritas, búsqueda local, detalle, renombrar/eliminar, añadir contenido),
                 Search + SearchEngine (búsqueda global; incluye carpetas si la opción está activada), SynopsisOverlay (sinopsis),
                 Settings (Apariencia: color + fondo, Actualizaciones, Ver novedades, Último cierre inesperado), TextInput (teclado)
  ui/player/     PlayerScreen (ExoPlayer + OSD + pistas de audio/subtítulos + proporciones + sinopsis + zapping + fallback)
  ui/ScreenState.kt estado de UI recordado entre pantallas (categoría, filtro, scroll, foco)
  ui/App.kt      navegación por pila + flujos de alta (askText) + atajos de teclado + Atrás en Inicio con confirmación
  ui/Route.kt    rutas y TextInputRequest
app/src/test/    tests JVM de parsers, Xtream, zap numérico, versiones de actualización y módulos puros
agents/          briefs de cada agente (Arquitecto, Datos, UI, Reproductor, QA) + Revisor y Crítico de UI independientes
docs/PLAN.md     tablero de trabajo y decisiones
```

## Notas legales

- **Lonco IPTV es solo un reproductor IPTV para Android TV / Google TV.** No incluye, vende, aloja ni distribuye listas, canales, películas, series ni ningún contenido.
- El repositorio **no contiene listas ni credenciales**: las listas M3U o cuentas Xtream Codes las agrega el usuario. Las únicas listas mencionadas son enlaces públicos y legales de terceros (iptv-org y Free-TV/IPTV).
- **Solo streaming estándar HTTP/HTTPS**: reproduce lectura directa (HLS `.m3u8`, MPEG-TS y MP4) con ExoPlayer. No usa P2P, AceStream, SopCast ni protocolos que compartan ancho de banda hacia afuera.
- Lonco IPTV no está afiliado a iptv-org, Free-TV ni a ningún canal o proveedor. Cada usuario es responsable de usar fuentes con licencia o permiso correspondiente.

# Lumo TV · Reproductor IPTV para Android TV / Google TV (TCL)

**Lumo TV es un reproductor IPTV para Android TV / Google TV**: no incluye listas ni contenido.
Tú agregas tus propias listas **M3U/M3U8** (URL o archivo) o cuentas **Xtream Codes**; la app carga el
**EPG XMLTV** y reproduce HLS, MPEG-TS y MP4 con **ExoPlayer (Media3)**. Nativo, moderno y pensado
para manejarse **solo con el control remoto (D-pad)**.

## Funcionalidades

- **Reproductor IPTV, no listas**: compatible con listas M3U (get.php / .m3u / .m3u8), Xtream Codes (servidor + usuario + contraseña) y archivos `.m3u` importados (USB / almacenamiento). Las listas las pone el usuario.
- **Cuentas y secciones**: pantalla **Cuentas** para cambiar de cuenta rápido; Sidebar con **Buscar** y **Cuentas**; Home con **Tus cuentas**, **Secciones** (TV en vivo, Películas, Series, Favoritos, Buscar) y **Continuar viendo** con progreso.
- **Carga en etapas para cuentas gigantes**: primero carga **canales en vivo** y la UI queda usable; luego **películas y series** con estado “Cargando…” no bloqueante. El JSON se parsea **en streaming objeto por objeto** (sin árbol `org.json`) y el catálogo se guarda en una **caché binaria compacta por sección** (`filesDir/catalog_<sourceId>_<kind>.bin`). El EPG XMLTV también se descarga y parsea en streaming. Si falla una sección, el catálogo parcial sigue disponible. Probado con cuentas de ~10.971 canales en vivo, ~93.949 películas y ~23.261 series (JSON de 36 MB y 20 MB).
- **TV en vivo**: secciones virtuales (**Chile, Deportes, Latinoamérica, Infantil, Noticias, Entretenimiento, Internacional**) + categorías reales, numeración, logos, EPG actual con barra de progreso, filtro **Favoritos** y estado vacío “Sin favoritos en vivo”.
- **Películas y Series**: panel lateral de categorías (con contadores) que reemplaza los chips horizontales; pósters con progreso; en Xtream las series abren el detalle con temporadas y episodios.
- **Progreso de películas y episodios**: se guarda y se **reanuda automáticamente**; barra de progreso en pósters, **Continuar viendo**, resultados de búsqueda y episodios; botón **Desde el inicio** en el OSD del reproductor y **Borrar progreso** en Ajustes.
- **Búsqueda global**: se ejecuta en segundo plano, es insensible a mayúsculas y tildes, y agrupa resultados en **Canales / Películas / Series**.
- **Colores configurables**: 8 paletas de acento (**Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde, Dorado**) en **Ajustes → Apariencia**; persistentes y aplicadas en vivo.
- **Teclado en pantalla + portal web desde el celular**: al pedir una URL, la TV muestra `http://IP_DEL_TV:8787`; abres esa dirección en el celular y pegas la URL M3U larga con el teclado del teléfono. Adiós a escribir 120 caracteres con el control.
- **Reproductor ExoPlayer / Media3** (no VLC): `◀ ▶` cambia de canal (zapping), `OK` abre la lista de canales, `▲ ▼` muestra controles (proporción Ajustar/Rellenar/Zoom, favorito, EPG, “Canal anterior”, “Desde el inicio” en películas/episodios), `Atrás` sale. Escribe `0-9` para sintonizar por número de canal (`OK` confirma al instante) y usa `⏮` (`MediaPrevious`) o el botón “Canal anterior” para volver al último canal visto. En películas/episodios `◀ ▶` = ±10 s. Reintento automático y fallback `.m3u8` ↔ `.ts`. Soporta HLS, MPEG-TS y MP4.
- **Favoritos**, **Multi-lista** (varias listas guardadas, activar/actualizar/borrar, EPG propio opcional por lista).
- **Headers por canal**: respeta `#EXTVLCOPT` (User-Agent/Referer), `#KODIPROP` y `|User-Agent=…` típicos de listas M3U.

## Instalar en tu TCL

> Requisito: que tu TCL sea **Google TV / Android TV** (la mayoría de los TCL vendidos en Chile). Si es Roku TV, este APK no sirve.

1. **Compila el APK** (ver abajo) → el instalable es `app\build\outputs\apk\release\app-release.apk` (`debug\app-debug.apk` solo para probar).
2. En la TV: instala **Downloader by AFTVnews** desde Play Store (o activa *Opciones de desarrollador → Depuración USB/ADB*).
3. En el PC (carpeta del repo, en PowerShell): `.\scripts\serve-apk.ps1` → muestra una URL `http://IP_DE_TU_PC:8000/app-release.apk` en la LAN (no necesita administrador; si Windows pregunta por el firewall, permitir en redes privadas).
4. En Downloader escribe esa URL → descarga e instala. Abre **Lumo TV** desde la fila de apps o el launcher de Android TV.
5. **Sin PC**: en Downloader escribe la URL directa de la release **v1.2.0**:
   `https://github.com/peputogamer2/lumo-tv/releases/download/v1.2.0/app-release.apk`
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
3. **TV en vivo** → elige una sección virtual (Chile, Deportes, etc.) o categoría real → canal → `OK` reproduce.
4. En **Películas** o **Series** elige categoría en el panel lateral; al salir de una película o episodio queda el progreso y aparece en **Continuar viendo**. En el OSD usa **Desde el inicio** para reiniciar.
5. **Buscar** (Sidebar o Home) busca en canales, películas y series a la vez, sin importar tildes ni mayúsculas. **Cuentas** (Sidebar) cambia de lista al instante.
6. Dentro del reproductor: `OK` lista de canales · `◀ ▶` cambiar canal (zapping) o ±10 s en VOD · `0-9` canal directo (`OK` confirma) · `⏮` último canal · `▲ ▼` controles · `Atrás` salir.
7. En **Ajustes** puedes actualizar la lista, agregar EPG XMLTV, cambiar la paleta de color en **Apariencia**, borrar el progreso de reproducción, limpiar historial/favoritos o borrar listas.

## Listas recomendadas

Lumo TV **no incluye ni vende listas**: estas son fuentes públicas y gratuitas de terceros (iptv-org y Free-TV) que puedes pegar tú mismo en **Lista M3U**:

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
- `app\build\outputs\apk\release\app-release.apk` (~2,4 MB, minificado y firmado con la debug key; sirve igual para instalar por sideload)

## Estructura

```
app/src/main/java/com/lumotv/iptv/
  data/          modelos, M3uParser, XmltvParser (streaming), XtreamApi + xtream/StreamingJson (JSON en streaming),
                 CatalogCodec (caché binaria por sección), PlaylistStore, CatalogRepository (carga en etapas),
                 PlaybackProgress, WebPortal
  ui/theme/      Lumo (colores), paletas de acento, LumoTheme, LumoIcons
  ui/components/ FocusableSurface, Sidebar (Inicio, TV en vivo, Películas, Series, Buscar, Cuentas, Favoritos, Ajustes),
                 tarjetas, chips, paneles, estados vacíos/error
  ui/screens/    Home (Tus cuentas, Secciones, Continuar viendo), AccountsScreen (Cuentas), Live + LiveSections (TV),
                 Vod (Películas/Series), SeriesDetail, Favorites, Search + SearchEngine (búsqueda global),
                 Settings (Apariencia, Borrar progreso), TextInput (teclado)
  ui/player/     PlayerScreen (ExoPlayer + OSD + zapping + fallback + Desde el inicio)
  ui/App.kt      navegación por pila + flujos de alta (askText)
  ui/Route.kt    rutas y TextInputRequest
app/src/test/    tests JVM de parsers, Xtream, zap numérico y módulos puros de 1.2.0
agents/          briefs de cada agente (Arquitecto, Datos, UI, Reproductor, QA)
docs/PLAN.md     tablero de trabajo y decisiones
```

## Notas legales

- **Lumo TV es solo un reproductor IPTV para Android TV / Google TV.** No incluye, vende, aloja ni distribuye listas, canales, películas, series ni ningún contenido.
- El repositorio **no contiene listas ni credenciales**: las listas M3U o cuentas Xtream Codes las agrega el usuario. Las únicas listas mencionadas son enlaces públicos y legales de terceros (iptv-org y Free-TV/IPTV).
- **Solo streaming estándar HTTP/HTTPS**: reproduce lectura directa (HLS `.m3u8`, MPEG-TS y MP4) con ExoPlayer. No usa P2P, AceStream, SopCast ni protocolos que compartan ancho de banda hacia afuera.
- Lumo TV no está afiliado a iptv-org, Free-TV ni a ningún canal o proveedor. Cada usuario es responsable de usar fuentes con licencia o permiso correspondiente.

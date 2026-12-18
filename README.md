# Lumo TV · Cliente IPTV para TCL (Google TV / Android TV)

Cliente IPTV nativo, moderno y pensado para manejarse **solo con el control remoto (D-pad)**.
Se conecta a **listas M3U/M3U8** (URL o archivo) y a cuentas **Xtream Codes**, carga **EPG XMLTV** y reproduce
HLS, MPEG-TS y MP4 con ExoPlayer (Media3).

## Funcionalidades

- **Agregar listas**: URL M3U (get.php / .m3u / .m3u8), Xtream Codes (servidor + usuario + contraseña) o archivo `.m3u` importado (USB / almacenamiento).
- **Teclado en pantalla + portal web desde el celular**: al pedir una URL, la TV muestra `http://IP_DEL_TV:8787`; abres esa dirección en el celular y pegas la URL M3U larga con el teclado del teléfono. Adiós a escribir 120 caracteres con el control.
- **TV en vivo**: categorías, numeración, logos, EPG actual con barra de progreso, favoritos y búsqueda. Incluye filtro **Favoritos** (con estado vacío "Sin favoritos en vivo" y botón "Ver todos los canales").
- **Películas y Series**: pósters con categorías; en Xtream las series abren el detalle con temporadas y episodios.
- **Reproductor**: `◀ ▶` cambia de canal (zapping), `OK` abre la lista de canales, `▲ ▼` muestra controles (proporción Ajustar/Rellenar/Zoom, favorito, EPG, "Canal anterior"), `Atrás` sale. Escribe `0-9` para sintonizar por número de canal (`OK` confirma al instante) y usa la tecla `⏮` (`MediaPrevious`) o el botón "Canal anterior" para volver al último canal visto. En películas `◀ ▶` = ±10 s. Reintento automático y fallback `.m3u8` ↔ `.ts`.
- **Historial "Continuar viendo"** y **Favoritos**.
- **Multi-lista**: varias listas guardadas, activar/actualizar/borrar, EPG propio opcional por lista.
- **Listas grandes**: catálogo cacheado en disco y actualización en segundo plano; EPG reducido en memoria a “actual + siguiente”.
- **Headers por canal**: respeta `#EXTVLCOPT` (User-Agent/Referer), `#KODIPROP` y `|User-Agent=…` típicos de listas piratas.

## Instalar en tu TCL

> Requisito: que tu TCL sea **Google TV / Android TV** (la mayoría de los TCL vendidos en Chile). Si es Roku TV, este APK no sirve.

1. **Compila el APK** (ver abajo) → el instalable es `app\build\outputs\apk\release\app-release.apk` (`debug\app-debug.apk` solo para probar).
2. En la TV: instala **Downloader by AFTVnews** desde Play Store (o activa *Opciones de desarrollador → Depuración USB/ADB*).
3. En el PC (carpeta del repo, en PowerShell): `.\scripts\serve-apk.ps1` → muestra una URL `http://IP_DE_TU_PC:8000/app-release.apk` en la LAN (no necesita administrador; si Windows pregunta por el firewall, permitir en redes privadas).
4. En Downloader escribe esa URL → descarga e instala. Abre **Lumo TV** desde la fila de apps o el launcher de Android TV.
5. **Sin PC**: en Downloader escribe la URL directa de la release:
   `https://github.com/peputogamer2/lumo-tv/releases/download/v1.1.0/app-release.apk`
6. Alternativa por ADB (misma red Wi-Fi, con depuración activada):
   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $adb connect IP_DE_LA_TV:5555
   & $adb install -r app\build\outputs\apk\release\app-release.apk
   ```
7. También puedes copiar `app-release.apk` a un pendrive y abrirlo con un explorador de archivos en la TV.

## Uso rápido

1. Al abrir por primera vez pulsa **Lista M3U** o **Xtream Codes** y sigue las pantallas (o importa un `.m3u` desde **Ajustes**).
2. Espera “Cargando lista…”; queda cacheada para los próximos inicios.
3. **TV en vivo** → elige categoría y canal → `OK` reproduce.
4. Dentro del reproductor: `OK` lista de canales · `◀ ▶` cambiar canal · `0-9` canal directo (`OK` confirma) · `⏮` último canal · `▲ ▼` controles · `Atrás` salir.
5. En **Ajustes** puedes actualizar la lista, agregar EPG XMLTV, limpiar historial/favoritos o borrar listas.

## Listas recomendadas

Listas públicas y gratuitas que ya vienen probadas, listas para pegar en **Lista M3U**:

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
  data/          modelos, M3uParser, XmltvParser, XtreamApi, PlaylistStore (caché), CatalogRepository, WebPortal
  ui/theme/      Lumo (colores), LumoTheme, LumoIcons
  ui/components/ FocusableSurface, Sidebar, tarjetas, chips, estados vacíos/error
  ui/screens/    Home, Live (TV), Vod (Películas/Series), SeriesDetail, Favorites, Search, Settings, TextInput (teclado)
  ui/player/     PlayerScreen (ExoPlayer + OSD + zapping + fallback)
  ui/App.kt      navegación por pila + flujos de alta (askText)
  ui/Route.kt    rutas y TextInputRequest
app/src/test/    tests JVM de parsers y Xtream
agents/          briefs de cada agente (Arquitecto, Datos, UI, Reproductor, QA)
docs/PLAN.md     tablero de trabajo y decisiones
```

## Notas legales

Lumo TV no incluye ni distribuye listas ni contenido: solo reproduce las listas M3U / cuentas Xtream que tú le indiques. Usa fuentes con licencia o permiso si corresponde.

# Agente Datos

**Misión**: traer, entender y persistir las listas IPTV sin depender de Android en lo posible, aguantando cuentas gigantes.

- Posee: `app/src/main/java/com/lumotv/iptv/data/**` (incluye `xtream/StreamingJson`, `CatalogCodec`, `PlaybackProgress`), `app/src/test/java/com/lumotv/iptv/data/**`.
- `M3uParser`: parser tolerante (comillas dobles/simples/sin comillas, nombres con comas, `#EXTGRP`, `#EXTVLCOPT:http-user-agent/http-referrer/http-origin`, `#KODIPROP:inputstream.adaptive.stream_headers`, sufijo `|User-Agent=…&Referer=…`), detección de tipo por URL (`/live/`, `/movie/`, `/series/`) y por nombre de grupo. IDs estables por SHA-1 de `sourceId|url|name`.
- `XmltvParser`: streaming con `XmlPullParser` (KXml), ventana de `-2h … +24h`, devuelve `Map<channelId, EpgNowNext(current,next)>`; soporta `+0000`, `-0300` y sin zona (UTC). La descarga/parseo del EPG XMLTV también es en streaming.
- `XtreamApi`: `player_api.php` (auth, live/vod/series categories + streams, `get_series_info` para episodios) y URLs `/live/`, `/movie/`, `/series/`, `/xmltv.php`. `normalizeServer` acepta host sin esquema.
- `StreamingJson`: parseo JSON objeto por objeto (tokenizador/streaming) sin construir el árbol `org.json`, para respuestas de 20–36 MB (~11k canales, ~94k películas, ~23k series).
- `CatalogCodec`: caché binaria compacta por sección en `filesDir/catalog_<sourceId>_<kind>.bin` (live/movies/series), escritura atómica con `.tmp`; reemplaza el único JSON gigante `catalog_<sourceId>.json`.
- `PlaylistStore`: SharedPreferences (`lumo_prefs`) para fuentes, activa, favoritos, recientes, progreso de reproducción y paleta de color activa.
- `CatalogRepository`: `StateFlow` de fuentes, activa, catálogo, estado, favoritos, recientes, progreso. **Carga en etapas**: primero canales en vivo (UI usable) y luego películas/series con estado “Cargando…” no bloqueante; si falla una sección se conserva el catálogo parcial. TTL de caché 6 h, EPG en job aparte, dedupe de recientes (máx 20, sin episodios).
- `PlaybackProgress`: guarda posición/duración de películas y episodios en `SharedPreferences`; permite reanudar automáticamente, consultar barra de progreso y borrar todo el progreso (Ajustes) o ignorarlo con “Desde el inicio”.
- `StreamingJson` vive en `data/xtream/`; `SearchEngine` y `LiveSections` viven en `ui/screens/` pero son lógica pura sin Android (búsqueda global agrupada Canales/Películas/Series insensible a tildes/mayúsculas; secciones virtuales Chile, Deportes, Latinoamérica, Infantil, Noticias, Entretenimiento, Internacional sin perder categorías reales).
- `WebPortal`: `ServerSocket` en 8787–8797, sirve formulario HTML y recibe `POST /submit` (form urlencoded) para rellenar el campo de texto de la TV desde el celular.
- Regla: parsers, URLs y módulos puros deben seguir siendo testeables en JVM (sin `android.*`). El repo no incluye listas ni credenciales.

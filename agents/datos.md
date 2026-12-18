# Agente Datos

**Misión**: traer, entender y persistir las listas IPTV sin depender de Android en lo posible.

- Posee: `app/src/main/java/com/lumotv/iptv/data/**`, `app/src/test/java/com/lumotv/iptv/data/**`.
- `M3uParser`: parser tolerante (comillas dobles/simples/sin comillas, nombres con comas, `#EXTGRP`, `#EXTVLCOPT:http-user-agent/http-referrer/http-origin`, `#KODIPROP:inputstream.adaptive.stream_headers`, sufijo `|User-Agent=…&Referer=…`), detección de tipo por URL (`/live/`, `/movie/`, `/series/`) y por nombre de grupo. IDs estables por SHA-1 de `sourceId|url|name`.
- `XmltvParser`: streaming con `XmlPullParser` (KXml), ventana de `-2h … +24h`, devuelve `Map<channelId, EpgNowNext(current,next)>`; soporta `+0000`, `-0300` y sin zona (UTC).
- `XtreamApi`: `player_api.php` (auth, live/vod/series categories + streams, `get_series_info` para episodios) y URLs `/live/`, `/movie/`, `/series/`, `/xmltv.php`. `normalizeServer` acepta host sin esquema.
- `PlaylistStore`: SharedPreferences (`lumo_prefs`) para fuentes, activa, favoritos y recientes; caché JSON en `filesDir/catalog_<id>.json` (escritura atómica con `.tmp`).
- `CatalogRepository`: `StateFlow` de fuentes, activa, catálogo, estado, favoritos, recientes. Carga en `Dispatchers.IO`, gzip automático por magic bytes, TTL de caché 6 h, EPG en job aparte, dedupe de recientes (máx 20, sin episodios).
- `WebPortal`: `ServerSocket` en 8787–8797, sirve formulario HTML y recibe `POST /submit` (form urlencoded) para rellenar el campo de texto de la TV desde el celular.
- Regla: parsers y URLs deben seguir siendo testeables en JVM (sin `android.*`).
# Agente QA

**Misión**: que lo que se entrega compile, no rompa los parsers y cumpla el comportamiento de 1.2.0 (cuentas grandes, progreso, paletas, legalidad).

- Posee: `app/src/test/**`, `scripts/**`, verificación (sin inventar resultados: reportar solo lo ejecutado).
- Tests JVM: `M3uParserTest` (atributos, headers, pipes, comas en nombres, detección de tipo), `XmltvParserTest` (actual/siguiente, zonas horarias, progreso; usa `KXmlParser` de `net.sf.kxml`), `XtreamApiTest` (URLs, auth, live/vod/series/episodios), `ChannelEntryTest` (zap numérico: dígitos, límite de 5 y rango 1..N) y tests de los módulos puros nuevos de 1.2.0: `StreamingJson` (parseo objeto por objeto), `CatalogCodec` (ida/vuelta binaria por sección), `SearchEngine` (tildes/mayúsculas, agrupación), `PlaybackProgress` (guardar/reanudar/borrar) y `LiveSections` (secciones virtuales).
- Comandos: `.\gradlew.bat :app:testDebugUnitTest`, `.\gradlew.bat :app:assembleDebug`, `.\gradlew.bat :app:assembleRelease`, `.\gradlew.bat :app:lintDebug`.
- APK esperado: `app\build\outputs\apk\debug\app-debug.apk`; release: `app\build\outputs\apk\release\app-release.apk` (v1.2.0, versionCode 3).
- En TV: probar D-pad en todas las pantallas, foco inicial, Atrás, alta de lista M3U por URL, Xtream, importación de archivo, **carga en etapas con cuenta grande** (vivo usable primero; “Cargando…” en películas/series; catálogo parcial si falla una sección), cambio de cuenta en Cuentas, secciones virtuales en TV en vivo, panel lateral de categorías con contadores, búsqueda global sin tildes/mayúsculas, favoritos, zapping, proporción, **progreso** (reanudar, barra en pósters/Continuar viendo/resultados/episodios, “Desde el inicio”, “Borrar progreso”), **8 paletas** persistentes y en vivo, y portal web del celular en la misma Wi-Fi.
- Legalidad: el repo no debe mencionar fuentes no verificadas ni credenciales; README solo con listas públicas/legales (iptv-org Chile, iptv-org Español, Free-TV/IPTV).

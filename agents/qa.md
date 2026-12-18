# Agente QA

**Misión**: que lo que se entrega compile y no rompa los parsers.

- Posee: `app/src/test/**`, `scripts/**`.
- Tests JVM: `M3uParserTest` (atributos, headers, pipes, comas en nombres, detección de tipo), `XmltvParserTest` (actual/siguiente, zonas horarias, progreso; usa `KXmlParser` de `net.sf.kxml`), `XtreamApiTest` (URLs, auth, live/vod/series/episodios), `ChannelEntryTest` (zap numérico: dígitos, límite de 5 y rango 1..N).
- Comandos: `.\gradlew.bat :app:testDebugUnitTest` y `.\gradlew.bat :app:assembleDebug`.
- APK esperado: `app\build\outputs\apk\debug\app-debug.apk`.
- En TV: probar D-pad en todas las pantallas, foco inicial, Atrás, alta de lista M3U por URL, Xtream, importación de archivo, zapping, cambio de proporción, favoritos, búsqueda y portal web del celular en la misma Wi-Fi.
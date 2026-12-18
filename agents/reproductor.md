# Agente Reproductor

**Misión**: reproducción estable de HLS / TS / MP4 con **ExoPlayer / Media3** (no VLC) y controles pensados para el control remoto.

- Posee: `app/src/main/java/com/lumotv/iptv/ui/player/**`.
- v1.2.1 no cambia el reproductor: se mantiene igual que 1.2.0 (el fix de memoria/EPG es de Datos/UI). `Catalog.withEpg()` entrega la EPG sin re-filtrar canales; el reproductor sigue consumiendo `EpgNowNext` (actual+siguiente) igual que antes.
- Motor: `ExoPlayer` + `DefaultMediaSourceFactory` + `DefaultHttpDataSource.Factory` (User-Agent por canal o `DEFAULT_USER_AGENT`, timeout 15 s, redirecciones cross-protocol, headers del canal excepto User-Agent). Soporta HLS, MPEG-TS y MP4.
- Estados: `Overlay.NONE`, `Overlay.INFO`, `Overlay.CHANNELS`. Foco: `Box` full-screen `focusable()` con `rootFocus` cuando no hay overlay; los overlays usan `AnimatedVisibility` y piden foco a su primer botón.
- Teclas (`onPreviewKeyEvent` en el `Box` raíz, `KeyEventType.KeyDown`):
  - `NONE` + vivo: `◀ ▶` zapping (modulo de la cola), `0-9` entrada numérica directa con OSD arriba al centro (`OK/Enter` confirma; `Atrás` borra lo escrito sin salir), `⏮ (MediaPrevious)` vuelve al último canal visto, `OK/Enter/Space` abre `CHANNELS`, `▲ ▼/Menu` abre `INFO`, `Atrás/Escape` sale, `MediaPlayPause/FastForward/Rewind`.
  - `NONE` + VOD: `◀ ▶` ±10 s, `OK/▲▼` abre `INFO`, `Atrás` sale.
  - `INFO`: `Atrás` cierra; los botones (Canales, Proporción, Favorito, "Canal anterior" solo en vivo y si hay un canal previo, y **"Desde el inicio"** en películas/episodios) se manejan con D-pad; los dígitos + `OK`/`Atrás` funcionan igual cuando hay buffer numérico.
  - `CHANNELS`: `Atrás` cierra; `OK` sintoniza (`tune` + cerrar); la lista es `LazyColumn` con `initialFirstVisibleItemIndex` cerca del canal actual para que `channelListFocus` exista.
- Auto-ocultar `INFO` a los 7 s (clave `overlayStamp` para reiniciar el temporizador al pulsar).
- `ChannelEntry` es un helper puro sin Android, testeado en JVM: acumula dígitos (máx. 5), borra con `Atrás` y resuelve el número de orden 1..N dentro de la cola actual. El zap confirma con `OK/Enter` o por timeout de 1.6 s; si el número está fuera de rango muestra el aviso "No existe el canal N" durante 1.8 s.
- **Progreso VOD**: en películas y episodios guarda posición/duración periódicamente y al salir (`PlaybackProgress`) y reanuda automáticamente al volver a reproducir; “Desde el inicio” reinicia la posición a 0 y reproducir desde ahí; en vivo no se guarda progreso. El INFO en VOD muestra posición/duración y barra de progreso.
- Errores: 1 reintento automático a los 1,5 s; luego fallback `.m3u8 ↔ .ts` solo en vivo; luego panel de error con Reintentar / Siguiente canal / Salir.
- `INFO` en vivo muestra EPG actual (título, horario, barra de progreso) y siguiente; en VOD muestra posición/duración y “Desde el inicio”.
- Proporción: `AspectRatioFrameLayout.RESIZE_MODE_FIT → FILL → ZOOM → FIT` etiquetados Ajustar / Rellenar / Zoom.
- Todo cambio de canal resetea `autoRetries`/`altFormat` e incrementa `prepareKey`; el `LaunchedEffect(channel.id, altFormat, prepareKey)` es el único que llama `setMediaSource/prepare/playWhenReady`.

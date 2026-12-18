# Agente Reproductor

**Misión**: reproducción estable de HLS / TS / MP4 con controles pensados para el control remoto.

- Posee: `app/src/main/java/com/lumotv/iptv/ui/player/**`.
- Motor: `ExoPlayer` + `DefaultMediaSourceFactory` + `DefaultHttpDataSource.Factory` (User-Agent por canal o `DEFAULT_USER_AGENT`, timeout 15 s, redirecciones cross-protocol, headers del canal excepto User-Agent).
- Estados: `Overlay.NONE`, `Overlay.INFO`, `Overlay.CHANNELS`. Foco: `Box` full-screen `focusable()` con `rootFocus` cuando no hay overlay; los overlays usan `AnimatedVisibility` y piden foco a su primer botón.
- Teclas (`onPreviewKeyEvent` en el `Box` raíz, `KeyEventType.KeyDown`):
  - `NONE` + vivo: `◀ ▶` zapping (modulo de la cola), `OK/Enter/Space` abre `CHANNELS`, `▲ ▼/Menu` abre `INFO`, `Atrás/Escape` sale, `MediaPlayPause/FastForward/Rewind`.
  - `NONE` + VOD: `◀ ▶` ±10 s, `OK/▲▼` abre `INFO`, `Atrás` sale.
  - `INFO`: `Atrás` cierra; los botones (Canales, Proporción, Favorito) se manejan con D-pad.
  - `CHANNELS`: `Atrás` cierra; `OK` sintoniza (`tune` + cerrar); la lista es `LazyColumn` con `initialFirstVisibleItemIndex` cerca del canal actual para que `channelListFocus` exista.
- Auto-ocultar `INFO` a los 7 s (clave `overlayStamp` para reiniciar el temporizador al pulsar).
- Errores: 1 reintento automático a los 1,5 s; luego fallback `.m3u8 ↔ .ts` solo en vivo; luego panel de error con Reintentar / Siguiente canal / Salir.
- `INFO` en vivo muestra EPG actual (título, horario, barra de progreso) y siguiente; en VOD muestra posición/duración.
- Proporción: `AspectRatioFrameLayout.RESIZE_MODE_FIT → FILL → ZOOM → FIT` etiquetados Ajustar / Rellenar / Zoom.
- Todo cambio de canal resetea `autoRetries`/`altFormat` e incrementa `prepareKey`; el `LaunchedEffect(channel.id, altFormat, prepareKey)` es el único que llama `setMediaSource/prepare/playWhenReady`.
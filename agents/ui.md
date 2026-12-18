# Agente UI

**Misión**: pantallas modernas, legibles a distancia y 100 % navegables con D-pad, con carga no bloqueante en cuentas grandes.

- Posee: `app/src/main/java/com/lumotv/iptv/ui/theme/**`, `ui/components/**`, `ui/screens/**` (incluye `AccountsScreen.kt`, `SearchEngine.kt`, `LiveSections.kt`, `WelcomeScreen.kt`, `ReleaseNotes.kt`), `ui/App.kt`, `ui/Route.kt`.
- **Bienvenida con novedades (v1.2.1)**: `ReleaseNotes.kt` guarda `CURRENT_VERSION = "1.2.1"` (debe coincidir con `versionName`) y el historial desde v1.0.0; `WelcomeScreen.kt` muestra las novedades por versión. Se muestra al estrenar versión (preferencia `seen_version` distinta de `CURRENT_VERSION`) y desde Ajustes → “Ver novedades”. Al subir versión, añadir la `ReleaseNote` nueva.
- Identidad: fondo `#0A0C13` con degradado `#11162A`, superficies `#141929`/`#1C2338`, texto `#F4F7FF`/`#A8B1CE`, alerta `#FF5C7A`, vivo `#FF4D6D`, aviso `#FFC14D`. Acento por defecto **Menta** `#26E6C3`; 8 paletas configurables (Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde, Dorado) en `ui/theme/`, seleccionables en **Ajustes → Apariencia**, persistentes y aplicadas en vivo. Tipografía por defecto sans, títulos 20–28 sp, cuerpo 12–15 sp. Densidad TV 1080p ≈ 960×540 dp: sidebar 200 dp, padding 20–28 dp.
- `FocusableSurface` es la base de interacción: `graphicsLayer` escala 1.03–1.07 + borde acento 2 dp + fondo animados (tween 140 ms) + `clickable` (OK/Enter). No usar `Button`/`Card` de Material para focos.
- Foco inicial por pantalla con `FocusRequester` + `LaunchedEffect { delay(170); runCatching { requestFocus() } }`. Foco al primer ítem de grilla tras cambiar categoría con un `FocusRequester` estable en `index == 0`.
- `TextInputScreen`: teclado QWERTY + símbolos, muestra la URL del portal web (`WebPortal.lanIp():port`) mientras está abierta; `BackHandler` cancela.
- Navegación: `Sidebar` con Inicio, TV en vivo, Películas, Series, **Buscar**, **Cuentas**, Favoritos y Ajustes. `HomeScreen`: “Tus cuentas”, “Secciones” (TV en vivo, Películas, Series, Favoritos, Buscar) y “Continuar viendo” con progreso. `AccountsScreen`: cambio rápido de cuenta/lista activa.
- `LiveScreen`: secciones virtuales (Chile, Deportes, Latinoamérica, Infantil, Noticias, Entretenimiento, Internacional vía `LiveSections`) + categorías reales, filtro Favoritos con estado vacío, grilla de canales con EPG y barra de progreso.
- `VodScreen` (Películas/Series): panel lateral de categorías con contadores (reemplaza chips horizontales) + grilla de pósters con barra de progreso. `SeriesDetailScreen`: temporadas + episodios con progreso.
- `SearchScreen`: búsqueda global agrupada en Canales / Películas / Series (resultados con barra de progreso).
- `SettingsScreen`: listas, alta, EPG, **Apariencia (paletas)**, **Ver novedades**, **Último cierre inesperado** (`CrashLog.formatForUi`, con opción de borrar), **Borrar progreso**, datos y acerca de.
- `HomeScreen` / `App.kt`: la bienvenida se superpone como pantalla completa al abrir si cambió la versión; no bloquear la carga del catálogo por mostrarla.
- Carga en etapas: mostrar esqueletos/“Cargando…” no bloqueantes en Películas/Series mientras llegan; nunca bloquear la UI mientras se cargan secciones.
- Iconos: `Icons.Rounded.*` de `material-icons-core` + `LumoIcons` propio. Evitar `material-icons-extended`.
- Textos en español, sin jerga técnica innecesaria; siempre indicar en pantalla las teclas del control cuando haga falta.

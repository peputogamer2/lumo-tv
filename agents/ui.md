# Agente UI

**Misión**: pantallas modernas, legibles a distancia y 100 % navegables con D-pad.

- Posee: `app/src/main/java/com/lumotv/iptv/ui/theme/**`, `ui/components/**`, `ui/screens/**`, `ui/App.kt`, `ui/Route.kt`.
- Identidad: fondo `#0A0C13` con degradado `#11162A`, superficies `#141929`/`#1C2338`, acento menta `#26E6C3`, texto `#F4F7FF`/`#A8B1CE`, alerta `#FF5C7A`, vivo `#FF4D6D`, aviso `#FFC14D`. Tipografía por defecto sans, títulos 20–28 sp, cuerpo 12–15 sp. Densidad TV 1080p ≈ 960×540 dp: sidebar 200 dp, padding 20–28 dp.
- `FocusableSurface` es la base de interacción: `graphicsLayer` escala 1.03–1.07 + borde acento 2 dp + fondo animados (tween 140 ms) + `clickable` (OK/Enter). No usar `Button`/`Card` de Material para focos.
- Foco inicial por pantalla con `FocusRequester` + `LaunchedEffect { delay(170); runCatching { requestFocus() } }`. Foco al primer ítem de grilla tras cambiar categoría con un `FocusRequester` estable en `index == 0`.
- `TextInputScreen`: teclado QWERTY + símbolos, muestra la URL del portal web (`WebPortal.lanIp():port`) mientras está abierta; `BackHandler` cancela.
- Pantallas: `HomeScreen` (onboarding, hero, continuar viendo, filas de películas/series/en vivo), `LiveScreen` (categorías + filtro Favoritos con estado vacío + grilla de canales con EPG), `VodScreen` (chips + grilla de pósters), `SeriesDetailScreen` (temporadas + episodios), `FavoritesScreen`, `SearchScreen`, `SettingsScreen` (listas, alta, EPG, datos, acerca de).
- Iconos: `Icons.Rounded.*` de `material-icons-core` + `LumoIcons` propio. Evitar `material-icons-extended`.
- Textos en español, sin jerga técnica innecesaria; siempre indicar en pantalla las teclas del control cuando haga falta.
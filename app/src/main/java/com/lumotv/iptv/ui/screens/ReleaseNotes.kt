package com.lumotv.iptv.ui.screens

/** Versión actual de Lonco IPTV. Debe coincidir con versionName de app/build.gradle.kts. */
const val CURRENT_VERSION = "1.7.0"

/** Novedades de una versión. */
data class ReleaseNote(
    val version: String,
    val title: String,
    val items: List<String>
)

/**
 * Historial de novedades de Lonco IPTV (antes Lumo TV), de la versión más nueva a la más antigua.
 * Se muestra en la pantalla de bienvenida tras cada actualización y desde Ajustes → Ver novedades.
 */
object ReleaseNotes {
    val versions: List<ReleaseNote> = listOf(
        ReleaseNote(
            version = "1.7.0",
            title = "Adelantar más lejos y sinopsis de películas",
            items = listOf(
                "Al mantener ◀ ▶ el salto llega al doble que antes. Hasta el máximo anterior se siente igual, y después sigue acelerando.",
                "Nuevo en Ajustes → Adelantar y retroceder: el salto máximo (de 30 s hasta automático) y la rapidez para llegar a él, con el tiempo aproximado. Por defecto, igual que siempre.",
                "La ficha de las películas muestra la sinopsis bajo el nombre al entrar, igual que las series, y el botón Sinopsis la abre completa. En cuentas Xtream también muestra género, dirección y reparto.",
                "En Ajustes, mientras editas una opción, ▲ ▼ confirman y pasan a la fila siguiente con el mismo toque."
            )
        ),
        ReleaseNote(
            version = "1.6.0",
            title = "Ficha de películas y adelantar a tu medida",
            items = listOf(
                "Antes de ver una película se abre su ficha, como en las series: Reproducir (o Continuar y Desde el inicio), favoritos, carpeta y sinopsis.",
                "Adelantar y retroceder es más preciso: cada toque de ◀ ▶ salta lo justo y los toques seguidos se suman. Al mantener apretado, la imagen va mostrando por dónde vas.",
                "Nuevo en Ajustes: cuánto salta cada toque (de 1 segundo a 5 minutos) y si acelera al mantener. Por defecto, 10 segundos y con aceleración.",
                "Las opciones del reloj y de adelantar se cambian con OK, luego ◀ ▶, y se confirman con Atrás u OK. Pasar por encima ya no cambia nada.",
                "El reloj ahora tiene el mismo estilo de la app en cualquier esquina y tamaño, y muestra AM o PM (formato de 12 horas, cambiable a 24 horas). Tiene su propio espacio: el contenido se corre y nunca queda nada tapado.",
                "Valores por defecto en el editor de subtítulos, y Restablecer ajustes de la app en Ajustes (también olvida las pistas recordadas; no borra listas, favoritos, carpetas ni progreso)."
            )
        ),
        ReleaseNote(
            version = "1.5.0",
            title = "Subtítulos a tu gusto, pistas recordadas y reloj en pantalla",
            items = listOf(
                "El audio y los subtítulos que elijas se recuerdan por película, y en las series valen para todos los episodios. También si los apagas.",
                "Nuevo botón Estilo de subtítulos en el reproductor y en Ajustes: tamaño, altura, posición, fuente, negrita, colores del texto, borde y fondo, sombra y opacidad, con vista previa.",
                "En TV en vivo, con los controles abiertos, ▲ ▼ siguen cambiando de canal.",
                "Si escondiste la barra lateral, sigue escondida al volver de una película o una serie. Vuelve con ◀ desde las categorías.",
                "Reloj opcional en una esquina (Ajustes → Reloj en pantalla): siempre o solo con la barra lateral escondida, con esquina, tamaño, formato y fecha.",
                "Ajustes → Sobre nosotros."
            )
        ),
        ReleaseNote(
            version = "1.4.0",
            title = "Más espacio para explorar y controles más sencillos",
            items = listOf(
                "Los siete fondos nuevos se aplican y se conservan al volver a abrir la app.",
                "Continuar viendo incluye el último episodio con progreso de cada serie. Para recuperar un capítulo antiguo, abre la ficha de su serie una vez.",
                "En TV, Películas y Series, la columna de categorías se amplía al entrar. Pulsa ◀ desde el nombre para volver al menú lateral.",
                "En TV en vivo, OK muestra los controles. Elige Canales para abrir la lista de la sección actual.",
                "Con los controles abiertos, ▲ selecciona la barra. Usa ◀ ▶ para desplazarte y mantenlas pulsadas para acelerar. En directo depende de que el canal permita retroceder."
            )
        ),
        ReleaseNote(
            version = "1.3.2",
            title = "Arreglo: la app se cerraba al abrir",
            items = listOf(
                "Se corrigió un error del actualizador que hacía que la app se cerrara al abrirla después de detectar una versión nueva. Trae todas las novedades de la 1.3.1."
            )
        ),
        ReleaseNote(
            version = "1.3.1",
            title = "Ahora se llama Lonco IPTV: zapping más cómodo y portal que se actualiza solo",
            items = listOf(
                "La app ahora se llama Lonco IPTV, con un lonco mapuche más realista en el ícono, el banner y junto al nombre en el menú. Tus listas, favoritos y progreso se conservan.",
                "En TV en vivo ahora cambias de canal con ▲ ▼ (▲ hacia los primeros, ▼ hacia los últimos) y puedes apretar seguido: ya no se abren los controles en cada cambio. También funcionan las teclas CH+ / CH− del control.",
                "Al cambiar de canal aparece un cartel arriba con el número, el nombre y el programa actual, que se oculta solo. ◀ ▶ en TV en vivo abre los controles.",
                "En películas y episodios ◀ ▶ adelanta y retrocede sin abrir los controles. Mientras mantienes apretado se va viendo la imagen del punto al que llegas, con una barra de progreso y el minuto; al soltar sigue reproduciendo desde ahí.",
                "Se quitaron los botones que sobraban en el reproductor (Retroceder/Adelantar 10 s y Canal anterior; ⏮ del control sigue volviendo al último canal).",
                "Portal del celular: ahora con código de seguridad en la dirección/QR (solo tu celular puede escribirle a la TV) y ya no hay que recargar la página. Déjala abierta y cada dato que pida la TV (servidor, usuario, contraseña…) aparece solo; al enviarlo se confirma en la TV. Escanea el QR que aparece en la pantalla de escritura o en Ajustes → Escribir desde el celular.",
                "7 fondos nuevos: Cordillera, Estrellas, Telar, Prisma, Nebulosa, Puntos y Lluvia del sur.",
                "8 colores nuevos: Celeste, Turquesa, Lima, Coral, Magenta, Plata, Vino y Ámbar."
            )
        ),
        ReleaseNote(
            version = "1.3.0",
            title = "Lonco IPTV: nuevo nombre, fondos a tu color y más control",
            items = listOf(
                "La app ahora se llama Lonco IPTV, con un nuevo logo de lonco mapuche en el ícono y el banner. Tus listas, favoritos y progreso se conservan.",
                "Actualizaciones desde la app: revisa GitHub al abrirse (o al pulsar Buscar actualización en Ajustes), te avisa en Inicio y en Ajustes → Actualizaciones, descarga el APK y abre el instalador de Android. Puedes desactivar las actualizaciones automáticas.",
                "La interfaz recuerda la categoría, sección, filtro Favoritos, scroll y foco donde estabas al volver del reproductor, del detalle de serie, de la búsqueda o de otra sección.",
                "Favoritos como acceso rápido: pestañas Todos / Canales / Películas / Series, fila de Favoritos en Inicio, botón de favorito en el detalle de serie y filtro ♥ Favoritos en Películas y Series.",
                "Ahora puedes fijar secciones y categorías en favoritos con el botón de corazón y entrar directo a ellas desde Favoritos.",
                "Nueva sección Carpetas: crea todas las carpetas que quieras y guarda los canales, películas y series que más te gusten para tenerlos cuando quieras. Cada carpeta se suma sola a tus secciones, se puede marcar en favoritos y tiene su propia búsqueda. Si marcas «Incluir carpetas en el buscador global» en Carpetas, el buscador también encuentra lo que guardaste.",
                "Zapping con ◀ ▶ limitado a la sección donde estás (TV en vivo, favoritos, búsqueda o Inicio).",
                "Búsqueda más fácil: la tecla Menú ☰ o Buscar del control abre el buscador. En Inicio, Atrás una vez abre el buscador y dos veces seguidas pregunta si quieres salir; en otras secciones Atrás vuelve a Inicio.",
                "Reproductor: cambia la pista de audio y activa subtítulos si el contenido los trae (panel «Pistas y proporción» con el control), y elige entre Ajustar, Rellenar, Zoom, 16:9 y 4:3. En películas y episodios los controles incluyen Pausar/Reanudar, Retroceder 10 s y Adelantar 10 s, además de ◀ ▶ y la tecla de pausa del mando. Si mantienes apretado ◀ ▶ (o ⏪/⏩), el salto se acumula y avanza o retrocede cada vez más rápido; al soltar se detiene.",
                "Sinopsis: si tu lista trae la sinopsis de películas o series, pulsa el botón Sinopsis en el detalle, en Películas/Series o en el reproductor.",
                "Color y fondos: el color de tus botones tiñe toda la interfaz; elige fondos Plano, Aurora, Textura mapuche u Ondas (cambian de color junto con los botones) o pon tu propia imagen de fondo.",
                "Más contraste en los textos y foco correcto en estados vacíos y errores."
            )
        ),
        ReleaseNote(
            version = "1.2.1",
            title = "Más estable con cuentas grandes",
            items = listOf(
                "Corrige el cierre inesperado al cargar cuentas gigantes: la caché se lee con menos memoria.",
                "La guía EPG se procesa en streaming guardando solo el programa actual y el siguiente, sin listas intermedias ni picos de memoria.",
                "Carga más fluida del catálogo y más memoria disponible para la app (largeHeap).",
                "Nuevo registro del último error en Ajustes (\"Último cierre inesperado\"), para diagnosticar fallos.",
                "Pantalla de bienvenida con las novedades de cada versión, también accesible desde Ajustes."
            )
        ),
        ReleaseNote(
            version = "1.2.0",
            title = "Cuentas, progreso y colores",
            items = listOf(
                "Carga en etapas: primero los canales en vivo y la app queda usable; películas y series se cargan después con \"Cargando…\".",
                "Secciones virtuales en TV en vivo: Chile, Deportes, Latinoamérica, Infantil, Noticias, Entretenimiento e Internacional.",
                "Nueva pantalla Cuentas para cambiar de lista al instante.",
                "Búsqueda global en segundo plano, agrupada por Canales / Películas / Series.",
                "Progreso y reanudación de películas y episodios: \"Continuar viendo\", barra en pósters y botón \"Desde el inicio\".",
                "8 paletas de color en Ajustes → Apariencia: Menta, Violeta, Azul, Naranja, Rosa, Rojo, Verde y Dorado.",
                "Portal web desde el celular con el scroll arreglado.",
                "Caché binaria compacta por sección para acelerar las cargas siguientes."
            )
        ),
        ReleaseNote(
            version = "1.1.0",
            title = "Favoritos y zapping",
            items = listOf(
                "Filtro Favoritos en TV en vivo, con estado vacío \"Sin favoritos en vivo\".",
                "Botón \"Canal anterior\" para volver al último canal visto.",
                "Zapping numérico directo: escribe 0-9, ve el número en pantalla (OSD) y pulsa OK para confirmar."
            )
        ),
        ReleaseNote(
            version = "1.0.0",
            title = "Lanzamiento inicial",
            items = listOf(
                "Reproductor IPTV para Android TV / Google TV, pensado 100 % para el control remoto (D-pad).",
                "Listas M3U/M3U8 (por URL o archivo importado) y cuentas Xtream Codes; tú agregas tus propias listas.",
                "Guía EPG XMLTV (programa actual y siguiente) y EPG de Xtream.",
                "Portal web desde el celular para pegar URLs y teclado en pantalla.",
                "Reproductor ExoPlayer (Media3) con HLS, MPEG-TS y MP4.",
                "Zapping, lista de canales, favoritos, búsqueda y varias listas guardadas."
            )
        )
    )
}

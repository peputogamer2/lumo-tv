package com.lumotv.iptv.ui.screens

/** Versión actual de Lumo TV. Debe coincidir con versionName de app/build.gradle.kts. */
const val CURRENT_VERSION = "1.2.1"

/** Novedades de una versión. */
data class ReleaseNote(
    val version: String,
    val title: String,
    val items: List<String>
)

/**
 * Historial de novedades de Lumo TV, de la versión más nueva a la más antigua.
 * Se muestra en la pantalla de bienvenida tras cada actualización y desde Ajustes → Ver novedades.
 */
object ReleaseNotes {
    val versions: List<ReleaseNote> = listOf(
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

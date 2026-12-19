package com.lumotv.iptv.data.model

/** Estilo de fondo de pantalla predeterminado. Todos se tiñen con la paleta de acento activa. */
enum class BackgroundStyle(val id: String, val label: String, val hint: String) {
    PLANO("plano", "Plano", "Fondo liso con el color de tus botones"),
    AURORA("aurora", "Aurora", "Resplandores suaves de dos colores"),
    TEXTURA("textura", "Textura", "Geometría mapuche sutil"),
    ONDAS("ondas", "Ondas", "Bandas curvas en degradado"),
    CORDILLERA("cordillera", "Cordillera", "Siluetas de montañas al atardecer"),
    ESTRELLAS("estrellas", "Estrellas", "Cielo nocturno estrellado"),
    TELAR("telar", "Telar", "Franjas tejidas estilo makuñ"),
    PRISMA("prisma", "Prisma", "Haces de luz en diagonal"),
    NEBULOSA("nebulosa", "Nebulosa", "Nubes de color difusas"),
    PUNTOS("puntos", "Puntos", "Trama de puntos que se desvanece"),
    LLUVIA("lluvia", "Lluvia del sur", "Gotas finas en diagonal"),
    IMAGEN("imagen", "Mi imagen", "Tu propia foto de fondo");

    companion object {
        fun resolve(id: String?, hasImage: Boolean): BackgroundStyle {
            val choice = entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: PLANO
            return if (choice == IMAGEN && !hasImage) PLANO else choice
        }
    }
}

package com.lumotv.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.lumotv.iptv.ui.theme.Lumo
import java.io.File

/**
 * Fondos de pantalla predeterminados de Chanta IPTV. Todos se dibujan con los colores de la
 * paleta activa (acento + color secundario), así el fondo cambia junto con los botones.
 */

@Composable
internal fun AuroraBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val bgBrush = Brush.verticalGradient(listOf(bgTop, bg, bg))
            val r1 = w * 0.62f
            val c1 = Offset(w * 0.14f, h * 0.08f)
            val brush1 = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.10f), Color.Transparent),
                center = c1,
                radius = r1
            )
            val r2 = w * 0.56f
            val c2 = Offset(w * 0.90f, h * 0.86f)
            val brush2 = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.30f), glow.copy(alpha = 0.08f), Color.Transparent),
                center = c2,
                radius = r2
            )
            val r3 = w * 0.36f
            val c3 = Offset(w * 0.62f, h * 0.02f)
            val brush3 = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.14f), Color.Transparent),
                center = c3,
                radius = r3
            )
            onDrawBehind {
                drawRect(bgBrush)
                drawCircle(brush = brush1, radius = r1, center = c1)
                drawCircle(brush = brush2, radius = r2, center = c2)
                drawCircle(brush = brush3, radius = r3, center = c3)
            }
        }
    )
}

@Composable
internal fun TexturaBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val bgBrush = Brush.linearGradient(
                colors = listOf(bgTop, bg),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
            val glowRadius = w * 0.52f
            val glowCenter = Offset(w * 0.86f, h * 0.04f)
            val glowBrush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.20f), Color.Transparent),
                center = glowCenter,
                radius = glowRadius
            )
            // Rombos y grecas mapuche muy sutiles, teñidos con el acento activo.
            val unit = h / 9.5f
            val stepX = unit * 1.9f
            val stepY = unit * 1.65f
            val cols = (w / stepX).toInt() + 2
            val rows = (h / stepY).toInt() + 2
            val lineColor = accent.copy(alpha = 0.11f)
            val fillColor = accent.copy(alpha = 0.035f)
            val innerColor = glow.copy(alpha = 0.10f)
            val diamondStroke = Stroke(width = unit * 0.045f)
            val innerStroke = Stroke(width = unit * 0.035f)
            val half = unit * 0.42f
            val inner = unit * 0.17f
            val gap = stepX * 0.5f
            val barW = gap * 0.28f
            val barH = unit * 0.045f
            val barSize = Size(barW, barH)
            // Se reutilizan los mismos Path en cada rombo (rewind conserva la capacidad interna).
            val diamond = Path()
            val innerDiamond = Path()
            onDrawBehind {
                drawRect(bgBrush)
                drawCircle(brush = glowBrush, radius = glowRadius, center = glowCenter)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val cx = c * stepX + if (r % 2 == 0) 0f else stepX * 0.5f
                        val cy = r * stepY + unit * 0.35f
                        diamond.rewind()
                        diamond.moveTo(cx, cy - half)
                        diamond.lineTo(cx + half, cy)
                        diamond.lineTo(cx, cy + half)
                        diamond.lineTo(cx - half, cy)
                        diamond.close()
                        drawPath(diamond, fillColor)
                        drawPath(diamond, lineColor, style = diamondStroke)
                        innerDiamond.rewind()
                        innerDiamond.moveTo(cx, cy - inner)
                        innerDiamond.lineTo(cx + inner, cy)
                        innerDiamond.lineTo(cx, cy + inner)
                        innerDiamond.lineTo(cx - inner, cy)
                        innerDiamond.close()
                        drawPath(innerDiamond, innerColor, style = innerStroke)
                        // Pequeños escalones entre rombos (estilo greca).
                        translate(left = cx + half + (gap - barW) * 0.25f, top = cy - barH * 0.5f) {
                            drawRect(color = lineColor, size = barSize)
                        }
                    }
                }
            }
        }
    )
}

@Composable
internal fun OndasBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val bgBrush = Brush.verticalGradient(listOf(bgTop, bg, bg))
            val strokeWidth = h * 0.0035f

            fun wave(baseY: Float, amp: Float): Path = Path().apply {
                moveTo(0f, baseY)
                cubicTo(w * 0.26f, baseY - amp, w * 0.42f, baseY + amp, w * 0.66f, baseY - amp * 0.35f)
                cubicTo(w * 0.80f, baseY - amp * 0.85f, w * 0.92f, baseY + amp * 0.35f, w, baseY - amp * 0.10f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }

            fun band(baseY: Float, amp: Float, color: Color, alpha: Float): Triple<Path, Brush, Color> {
                val path = wave(baseY, amp)
                val fill = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0.015f)),
                    startY = baseY - amp,
                    endY = h
                )
                val strokeColor = color.copy(alpha = (alpha + 0.10f).coerceAtMost(0.5f))
                return Triple(path, fill, strokeColor)
            }

            val bands = listOf(
                band(h * 0.30f, h * 0.075f, accent, 0.24f),
                band(h * 0.44f, h * 0.065f, glow, 0.19f),
                band(h * 0.58f, h * 0.055f, accent, 0.11f)
            )
            val stroke = Stroke(width = strokeWidth)
            onDrawBehind {
                drawRect(bgBrush)
                for (band in bands) {
                    drawPath(path = band.first, brush = band.second)
                    drawPath(path = band.first, color = band.third, style = stroke)
                }
            }
        }
    )
}

/** Cordillera: tres capas de montañas con cielo de atardecer y una luna/sol difuso. */
@Composable
internal fun CordilleraBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val sky = Brush.verticalGradient(
                listOf(bg, bgTop, glow.copy(alpha = 0.22f).compositeOver(bgTop), accent.copy(alpha = 0.16f).compositeOver(bg))
            )
            val sunCenter = Offset(w * 0.72f, h * 0.46f)
            val sunR = h * 0.30f
            val sun = Brush.radialGradient(
                listOf(glow.copy(alpha = 0.35f), glow.copy(alpha = 0.08f), Color.Transparent),
                center = sunCenter,
                radius = sunR
            )
            // Picos (x, y) en fracciones del ancho/alto, de atrás hacia adelante.
            fun ridge(points: List<Pair<Float, Float>>): Path = Path().apply {
                moveTo(0f, h)
                points.forEach { (x, y) -> lineTo(x * w, y * h) }
                lineTo(w, h)
                close()
            }
            val far = ridge(listOf(0f to 0.62f, 0.08f to 0.52f, 0.15f to 0.58f, 0.24f to 0.44f, 0.33f to 0.55f, 0.42f to 0.47f,
                0.52f to 0.57f, 0.61f to 0.42f, 0.70f to 0.53f, 0.80f to 0.45f, 0.90f to 0.56f, 1f to 0.50f))
            val mid = ridge(listOf(0f to 0.70f, 0.10f to 0.60f, 0.19f to 0.68f, 0.30f to 0.56f, 0.40f to 0.66f, 0.50f to 0.61f,
                0.60f to 0.70f, 0.70f to 0.58f, 0.82f to 0.67f, 0.92f to 0.60f, 1f to 0.66f))
            val near = ridge(listOf(0f to 0.80f, 0.14f to 0.72f, 0.27f to 0.79f, 0.40f to 0.74f, 0.55f to 0.82f, 0.68f to 0.75f,
                0.82f to 0.81f, 1f to 0.74f))
            // Nieve en los picos lejanos: pequeños triángulos claros.
            val snow = Path().apply {
                listOf(0.24f to 0.44f, 0.61f to 0.42f, 0.80f to 0.45f).forEach { (x, y) ->
                    moveTo(x * w, y * h)
                    lineTo(x * w + w * 0.028f, y * h + h * 0.045f)
                    lineTo(x * w + w * 0.010f, y * h + h * 0.038f)
                    lineTo(x * w - w * 0.006f, y * h + h * 0.050f)
                    lineTo(x * w - w * 0.026f, y * h + h * 0.042f)
                    close()
                }
            }
            val farColor = accent.copy(alpha = 0.20f).compositeOver(bgTop)
            val midColor = accent.copy(alpha = 0.11f).compositeOver(bg)
            val nearColor = bg
            val snowColor = Color.White.copy(alpha = 0.10f)
            onDrawBehind {
                drawRect(sky)
                drawCircle(sun, radius = sunR, center = sunCenter)
                drawPath(far, farColor)
                drawPath(snow, snowColor)
                drawPath(mid, midColor)
                drawPath(near, nearColor)
            }
        }
    )
}

/** Estrellas: cielo nocturno con estrellas fijas (semilla constante) y una franja de vía láctea. */
@Composable
internal fun EstrellasBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val sky = Brush.verticalGradient(listOf(bg, bgTop, bg))
            val band = Brush.linearGradient(
                listOf(Color.Transparent, accent.copy(alpha = 0.10f), glow.copy(alpha = 0.12f), Color.Transparent),
                start = Offset(0f, h),
                end = Offset(w, 0f)
            )
            val rnd = java.util.Random(7L)
            val count = 220
            val xs = FloatArray(count) { rnd.nextFloat() * w }
            val ys = FloatArray(count) { rnd.nextFloat() * h }
            val rs = FloatArray(count) { (0.6f + rnd.nextFloat() * rnd.nextFloat() * 2.2f) * (h / 1080f) * 1.6f }
            val alphas = FloatArray(count) { 0.25f + rnd.nextFloat() * 0.6f }
            val tints = BooleanArray(count) { rnd.nextFloat() < 0.18f }
            onDrawBehind {
                drawRect(sky)
                drawRect(band)
                for (i in 0 until count) {
                    val c = if (tints[i]) glow else Color.White
                    drawCircle(c.copy(alpha = alphas[i]), radius = rs[i], center = Offset(xs[i], ys[i]))
                }
            }
        }
    )
}

/** Telar: franjas horizontales tejidas con escalones, inspiradas en el makuñ (poncho). */
@Composable
internal fun TelarBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val base = Brush.verticalGradient(listOf(bgTop, bg))
            val unit = h / 36f
            // Franjas: (centro en fracción de alto, grosor en unidades, color, alfa)
            data class Band(val y: Float, val t: Float, val c: Color, val a: Float)
            val bands = listOf(
                Band(0.18f, 0.6f, accent, 0.16f), Band(0.22f, 1.6f, glow, 0.10f), Band(0.26f, 0.6f, accent, 0.16f),
                Band(0.74f, 0.6f, accent, 0.16f), Band(0.78f, 1.6f, glow, 0.10f), Band(0.82f, 0.6f, accent, 0.16f)
            )
            // Greca escalonada entre las franjas centrales.
            val step = unit * 1.2f
            val greca = Path().apply {
                listOf(0.22f, 0.78f).forEach { cyFrac ->
                    val cy = cyFrac * h
                    var x = 0f
                    var up = true
                    moveTo(0f, cy)
                    while (x < w) {
                        lineTo(x + step, if (up) cy - step * 0.5f else cy + step * 0.5f)
                        x += step
                        up = !up
                    }
                }
            }
            val grecaStroke = Stroke(width = unit * 0.14f)
            val grecaColor = accent.copy(alpha = 0.22f)
            onDrawBehind {
                drawRect(base)
                for (b in bands) {
                    drawRect(
                        color = b.c.copy(alpha = b.a),
                        topLeft = Offset(0f, b.y * h - b.t * unit / 2f),
                        size = Size(w, b.t * unit)
                    )
                }
                drawPath(greca, grecaColor, style = grecaStroke)
            }
        }
    )
}

/** Prisma: haces de luz diagonales suaves con los dos colores de la paleta. */
@Composable
internal fun PrismaBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val base = Brush.linearGradient(listOf(bgTop, bg), start = Offset(0f, 0f), end = Offset(w, h))
            fun beam(x0: Float, width: Float, color: Color, alpha: Float): Pair<Path, Brush> {
                val p = Path().apply {
                    moveTo(x0 * w, 0f)
                    lineTo((x0 + width) * w, 0f)
                    lineTo((x0 + width - 0.35f) * w, h)
                    lineTo((x0 - 0.35f) * w, h)
                    close()
                }
                val b = Brush.verticalGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.15f), Color.Transparent))
                return p to b
            }
            val beams = listOf(
                beam(0.30f, 0.10f, accent, 0.20f),
                beam(0.46f, 0.05f, glow, 0.18f),
                beam(0.62f, 0.14f, accent, 0.12f),
                beam(0.86f, 0.06f, glow, 0.16f)
            )
            onDrawBehind {
                drawRect(base)
                beams.forEach { (p, b) -> drawPath(p, b) }
            }
        }
    )
}

/** Nebulosa: varias nubes de color grandes y difusas, superpuestas. */
@Composable
internal fun NebulosaBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val base = Brush.verticalGradient(listOf(bg, bgTop, bg))
            data class Cloud(val c: Offset, val r: Float, val b: Brush)
            fun cloud(x: Float, y: Float, rf: Float, color: Color, a: Float): Cloud {
                val c = Offset(x * w, y * h)
                val r = rf * w
                return Cloud(c, r, Brush.radialGradient(listOf(color.copy(alpha = a), color.copy(alpha = a * 0.3f), Color.Transparent), center = c, radius = r))
            }
            val clouds = listOf(
                cloud(0.20f, 0.70f, 0.38f, accent, 0.22f),
                cloud(0.45f, 0.35f, 0.30f, glow, 0.18f),
                cloud(0.78f, 0.62f, 0.34f, accent, 0.16f),
                cloud(0.90f, 0.15f, 0.22f, glow, 0.14f),
                cloud(0.08f, 0.10f, 0.20f, glow, 0.10f)
            )
            onDrawBehind {
                drawRect(base)
                clouds.forEach { drawCircle(it.b, radius = it.r, center = it.c) }
            }
        }
    )
}

/** Puntos: trama regular de puntos con el acento, más visible arriba y desvanecida hacia abajo. */
@Composable
internal fun PuntosBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val base = Brush.verticalGradient(listOf(bgTop, bg))
            val step = h / 28f
            val cols = (w / step).toInt() + 1
            val rows = (h / step).toInt() + 1
            val r = step * 0.09f
            onDrawBehind {
                drawRect(base)
                for (row in 0..rows) {
                    val y = row * step + step * 0.5f
                    val fade = (1f - y / h).coerceIn(0f, 1f)
                    val color = accent.copy(alpha = 0.04f + 0.16f * fade)
                    for (col in 0..cols) {
                        drawCircle(color, radius = r * (0.6f + 0.8f * fade), center = Offset(col * step + step * 0.5f, y))
                    }
                }
            }
        }
    )
}

/** Lluvia del sur: trazos finos en diagonal, con algunos más largos teñidos del color secundario. */
@Composable
internal fun LluviaBackdrop() {
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val accent = Lumo.Accent
    val glow = Lumo.Glow
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val w = size.width
            val h = size.height
            val base = Brush.verticalGradient(listOf(bgTop, bg))
            val rnd = java.util.Random(11L)
            val count = 160
            val xs = FloatArray(count) { rnd.nextFloat() * (w + h * 0.3f) }
            val ys = FloatArray(count) { rnd.nextFloat() * h }
            val ls = FloatArray(count) { h * (0.02f + rnd.nextFloat() * 0.06f) }
            val tint = BooleanArray(count) { rnd.nextFloat() < 0.25f }
            val stroke = h * 0.0018f
            onDrawBehind {
                drawRect(base)
                for (i in 0 until count) {
                    val c = if (tint[i]) glow.copy(alpha = 0.22f) else accent.copy(alpha = 0.12f)
                    val start = Offset(xs[i], ys[i])
                    val end = Offset(xs[i] - ls[i] * 0.35f, ys[i] + ls[i])
                    drawLine(c, start, end, strokeWidth = stroke)
                }
            }
        }
    )
}

@Composable
internal fun ImagenBackdrop(path: String?) {
    val file = remember(path) { path?.let { File(it) }?.takeIf { it.exists() } }
    if (file == null) {
        AuroraBackdrop()
        return
    }
    val context = LocalContext.current
    val request = remember(context, file) {
        ImageRequest.Builder(context).data(file).crossfade(false).build()
    }
    val bgTop = Lumo.BgTop
    val bg = Lumo.Bg
    val fallbackBrush = remember(bgTop, bg) { Brush.verticalGradient(listOf(bgTop, bg)) }
    SubcomposeAsyncImage(
        model = request,
        contentDescription = "Fondo personalizado",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    ) {
        val state = painter.state
        if (state is AsyncImagePainter.State.Success) {
            SubcomposeAsyncImageContent()
        } else {
            Box(Modifier.fillMaxSize().background(fallbackBrush))
        }
    }
    // Velo oscuro para que textos, tarjetas y el foco del D-pad sigan siendo legibles en TV.
    val veil = remember(bg) {
        Brush.verticalGradient(
            listOf(
                bg.copy(alpha = 0.52f),
                bg.copy(alpha = 0.68f),
                bg.copy(alpha = 0.84f)
            )
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(veil)
    )
}

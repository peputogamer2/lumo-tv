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

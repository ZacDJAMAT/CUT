package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Visuel de salle choisi par le mapper (découplé de l'énumération du moteur). */
enum class RoomArt { NEUTRAL, IMAX, ART_HOUSE, DRIVE_IN, ARMORED, OPEN_CASTING, SILENT_FILM, HIDDEN }

private class ArtColors(val top: Color, val bottom: Color, val ink: Color)

private fun colorsFor(art: RoomArt) = when (art) {
    RoomArt.NEUTRAL -> ArtColors(Color(0xFF3B4357), Color(0xFF171B27), Color(0xFFD7DBEA))
    RoomArt.IMAX -> ArtColors(Color(0xFF1F7FD6), Color(0xFF0B1E4A), Color(0xFFBFE3FF))
    RoomArt.ART_HOUSE -> ArtColors(Color(0xFF9A3B63), Color(0xFF2D1022), Color(0xFFFFD6E6))
    RoomArt.DRIVE_IN -> ArtColors(Color(0xFFE0743A), Color(0xFF2C1B3B), Color(0xFFFFE0B8))
    RoomArt.ARMORED -> ArtColors(Color(0xFF6B7C8F), Color(0xFF1B232C), Color(0xFFE3EBF3))
    RoomArt.OPEN_CASTING -> ArtColors(Color(0xFFC9A227), Color(0xFF3A2A06), Color(0xFFFFF2B8))
    RoomArt.SILENT_FILM -> ArtColors(Color(0xFF7E7A70), Color(0xFF1E1D1A), Color(0xFFF0EBDD))
    RoomArt.HIDDEN -> ArtColors(Color(0xFF5A2A7A), Color(0xFF14091F), Color(0xFFD9BDF2))
}

/**
 * Fond illustré d'une salle : dégradé + grande icône d'effet dessinés au Canvas (aucune image en base).
 * Les tracés sont construits dans le cache de dessin : zéro allocation à chaque frame.
 */
@Composable
fun RoomIllustration(art: RoomArt, modifier: Modifier = Modifier) {
    Box(
        modifier.drawWithCache {
            val c = colorsFor(art)
            val bg = Brush.verticalGradient(listOf(c.top, c.bottom))
            val w = this.size.width
            val h = this.size.height
            val r = minOf(w, h) * 0.34f
            val center = Offset(w / 2f, h / 2f)
            val ink = c.ink.copy(alpha = 0.34f)
            val path = Path()
            val stroke = Stroke(width = r * 0.12f)
            if (art != RoomArt.NEUTRAL && art != RoomArt.HIDDEN) buildArtPath(art, path, center, r)
            onDrawBehind {
                drawRect(bg)
                drawArt(art, path, center, r, ink, stroke)
            }
        },
    )
}

private fun buildArtPath(art: RoomArt, p: Path, c: Offset, r: Float) {
    when (art) {
        RoomArt.ARMORED -> { // bouclier
            p.moveTo(c.x, c.y - r)
            p.lineTo(c.x + r * 0.85f, c.y - r * 0.6f)
            p.lineTo(c.x + r * 0.75f, c.y + r * 0.2f)
            p.quadraticTo(c.x + r * 0.5f, c.y + r * 0.8f, c.x, c.y + r)
            p.quadraticTo(c.x - r * 0.5f, c.y + r * 0.8f, c.x - r * 0.75f, c.y + r * 0.2f)
            p.lineTo(c.x - r * 0.85f, c.y - r * 0.6f)
            p.close()
        }
        RoomArt.OPEN_CASTING -> { // étoile à 5 branches
            for (i in 0 until 10) {
                val ang = -Math.PI / 2 + i * Math.PI / 5
                val rad = if (i % 2 == 0) r else r * 0.45f
                val x = c.x + (cos(ang) * rad).toFloat()
                val y = c.y + (sin(ang) * rad).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }
        RoomArt.IMAX -> { // cône de projection
            p.moveTo(c.x - r * 0.15f, c.y + r)
            p.lineTo(c.x + r * 0.15f, c.y + r)
            p.lineTo(c.x + r * 0.9f, c.y - r * 0.2f)
            p.lineTo(c.x - r * 0.9f, c.y - r * 0.2f)
            p.close()
        }
        RoomArt.SILENT_FILM -> { // haut-parleur
            p.moveTo(c.x - r * 0.9f, c.y - r * 0.35f)
            p.lineTo(c.x - r * 0.4f, c.y - r * 0.35f)
            p.lineTo(c.x + r * 0.15f, c.y - r * 0.8f)
            p.lineTo(c.x + r * 0.15f, c.y + r * 0.8f)
            p.lineTo(c.x - r * 0.4f, c.y + r * 0.35f)
            p.lineTo(c.x - r * 0.9f, c.y + r * 0.35f)
            p.close()
        }
        RoomArt.ART_HOUSE -> { // losange
            p.moveTo(c.x, c.y - r); p.lineTo(c.x + r * 0.75f, c.y); p.lineTo(c.x, c.y + r); p.lineTo(c.x - r * 0.75f, c.y); p.close()
        }
        else -> Unit
    }
}

private fun DrawScope.drawArt(art: RoomArt, path: Path, c: Offset, r: Float, ink: Color, stroke: Stroke) {
    when (art) {
        RoomArt.ARMORED, RoomArt.OPEN_CASTING, RoomArt.SILENT_FILM, RoomArt.ART_HOUSE -> drawPath(path, ink)
        RoomArt.IMAX -> {
            drawPath(path, ink)
            drawRoundRect(ink, Offset(c.x - r * 0.95f, c.y - r), Size(r * 1.9f, r * 0.8f), CornerRadius(r * 0.1f), stroke)
        }
        RoomArt.DRIVE_IN -> {
            drawCircle(ink, r * 0.4f, Offset(c.x + r * 0.35f, c.y - r * 0.45f))
            drawRoundRect(ink, Offset(c.x - r * 0.9f, c.y + r * 0.15f), Size(r * 1.8f, r * 0.45f), CornerRadius(r * 0.15f))
            drawCircle(ink, r * 0.18f, Offset(c.x - r * 0.5f, c.y + r * 0.65f))
            drawCircle(ink, r * 0.18f, Offset(c.x + r * 0.5f, c.y + r * 0.65f))
        }
        RoomArt.NEUTRAL -> { // claquette
            drawRoundRect(ink, Offset(c.x - r * 0.9f, c.y - r * 0.2f), Size(r * 1.8f, r * 1.1f), CornerRadius(r * 0.1f))
            for (i in 0 until 4) {
                drawRect(ink, Offset(c.x - r * 0.9f + i * r * 0.46f, c.y - r * 0.7f), Size(r * 0.28f, r * 0.4f))
            }
        }
        RoomArt.HIDDEN -> { // rideau
            for (i in 0 until 5) {
                drawRect(ink.copy(alpha = if (i % 2 == 0) 0.3f else 0.12f), Offset(c.x - r * 1.0f + i * r * 0.4f, c.y - r), Size(r * 0.4f, r * 2f))
            }
        }
    }
    if (art == RoomArt.SILENT_FILM) { // barre « muet »
        drawLine(ink, Offset(c.x - r, c.y + r), Offset(c.x + r, c.y - r), strokeWidth = r * 0.16f)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, name = "RoomIllustration")
@Composable
private fun RoomIllustrationPreview() {
    androidx.compose.foundation.layout.Column {
        for (row in RoomArt.values().toList().chunked(4)) {
            androidx.compose.foundation.layout.Row {
                for (a in row) RoomIllustration(a, Modifier.androidx_size())
            }
        }
    }
}

private fun Modifier.androidx_size(): Modifier = this.then(Modifier.size(88.dp, 110.dp))

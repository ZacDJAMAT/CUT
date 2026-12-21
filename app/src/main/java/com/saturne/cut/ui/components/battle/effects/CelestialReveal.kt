package com.saturne.cut.ui.components.battle.effects

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Révélation d'une légendaire, « descente céleste » : une colonne de lumière dorée tombe sur la carte, un éventail de rayons
 * tourne lentement derrière elle, une auréole descend se poser sur son sommet, puis de petites étoiles pleuvent.
 * Tout est dessiné au rendu à partir de l'avancement [t] (0 à 1) de l'embrasement de la carte : aucune recomposition.
 */

private val Gold = Color(0xFFFFC94A)
private val PaleGold = Color(0xFFFFEDB0)

private const val RAY_COUNT = 12
private const val STAR_COUNT = 14

/** Montée et retombée en cloche (0 → 1 → 0) de [t] entre [from] et [to]. */
private fun bell(t: Float, from: Float, to: Float): Float =
    if (t <= from || t >= to) 0f else sin((t - from) / (to - from) * PI.toFloat())

/** Derrière la carte : la colonne de lumière venue du haut et les rayons. */
internal fun DrawScope.drawCelestialBack(t: Float) {
    if (t >= 1f) return
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)

    val beam = bell(t, 0f, 0.85f)
    if (beam > 0f) {
        // La colonne descend d'abord jusqu'au pied de la carte, puis s'éteint sur place
        val top = -h * 1.6f
        val bottom = top + (h * 2.7f) * (t / 0.25f).coerceAtMost(1f)
        for ((halfWidth, alpha) in listOf(0.85f to 0.22f, 0.55f to 0.38f, 0.25f to 0.55f)) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Gold.copy(alpha = alpha * beam), PaleGold.copy(alpha = alpha * beam)), top, bottom),
                topLeft = Offset(w * (0.5f - halfWidth), top), size = Size(w * halfWidth * 2f, bottom - top), blendMode = BlendMode.Plus,
            )
        }
    }

    val rays = bell(t, 0.1f, 0.95f)
    if (rays > 0f) {
        val reach = h * 1.35f
        val brush = Brush.radialGradient(listOf(PaleGold.copy(alpha = 0.8f * rays), Color.Transparent), center = center, radius = reach)
        rotate(t * 40f, center) {
            for (i in 0 until RAY_COUNT) {
                val angle = i * 2f * PI.toFloat() / RAY_COUNT
                val spread = if (i % 2 == 0) 0.11f else 0.06f
                val ray = Path().apply {
                    moveTo(center.x, center.y)
                    lineTo(center.x + cos(angle - spread) * reach, center.y + sin(angle - spread) * reach)
                    lineTo(center.x + cos(angle + spread) * reach, center.y + sin(angle + spread) * reach)
                    close()
                }
                drawPath(ray, brush, blendMode = BlendMode.Plus)
            }
        }
    }
}

/** Devant la carte : l'éclat à l'arrivée de la lumière, l'auréole et la pluie d'étoiles. */
internal fun DrawScope.drawCelestialFront(t: Float, corner: Dp) {
    if (t >= 1f) return
    val w = size.width
    val h = size.height

    val flash = bell(t, 0.18f, 0.45f)
    if (flash > 0f) drawRoundRect(PaleGold.copy(alpha = 0.75f * flash), cornerRadius = CornerRadius(corner.toPx()), size = size)

    val halo = bell(t, 0.15f, 1f)
    if (halo > 0f) {
        val descent = 1f - (1f - ((t - 0.15f) / 0.45f).coerceIn(0f, 1f)).let { it * it }
        val y = -h * (0.75f - 0.68f * descent)
        val ringWidth = w * 0.82f
        val ringHeight = w * 0.24f
        val topLeft = Offset((w - ringWidth) / 2f, y - ringHeight / 2f)
        drawOval(Gold.copy(alpha = 0.4f * halo), topLeft, Size(ringWidth, ringHeight), style = Stroke(8.dp.toPx()), blendMode = BlendMode.Plus)
        drawOval(PaleGold.copy(alpha = halo), topLeft, Size(ringWidth, ringHeight), style = Stroke(2.dp.toPx()))
    }

    for (i in 0 until STAR_COUNT) {
        // Départs échelonnés, colonnes réparties (nombre d'or) : pas deux étoiles côte à côte en même temps
        val p = (t - 0.25f - 0.02f * i) / 0.45f
        if (p <= 0f || p >= 1f) continue
        val x = w * (-0.25f + 1.5f * ((i * 0.618f) % 1f))
        val y = h * (-0.35f + 0.25f * (i % 4) + 0.55f * p)
        val arm = (3.5f + (i % 3) * 1.6f).dp.toPx() * sin(p * PI.toFloat())
        drawStar(Offset(x, y), arm, if (i % 3 == 0) Color.White else PaleGold)
    }
}

/** Étoile à quatre branches effilées. */
private fun DrawScope.drawStar(center: Offset, arm: Float, color: Color) {
    val waist = arm * 0.22f
    val star = Path().apply {
        moveTo(center.x, center.y - arm)
        lineTo(center.x + waist, center.y - waist)
        lineTo(center.x + arm, center.y)
        lineTo(center.x + waist, center.y + waist)
        lineTo(center.x, center.y + arm)
        lineTo(center.x - waist, center.y + waist)
        lineTo(center.x - arm, center.y)
        lineTo(center.x - waist, center.y - waist)
        close()
    }
    drawPath(star, color, blendMode = BlendMode.Plus)
}

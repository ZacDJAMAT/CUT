package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.screens.packopening.components.animations.hash01
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/** Éclairs rubis de la carte mythique : traits brisés dessinés additivement autour du contour de la carte. */

internal val BoltCore = Color(0xFFFFE4E0)

/** Point du contour de la carte dans la direction [angle], en coordonnées locales : superellipse d'exposant 8, sans angle vif. */
internal fun outlinePoint(angle: Float, w: Float, h: Float): Offset {
    val c = cos(angle)
    val s = sin(angle)
    val hx = w / 2f
    val hy = h / 2f
    val r = (1.0 / ((abs(c) / hx).toDouble().pow(8.0) + (abs(s) / hy).toDouble().pow(8.0)).pow(0.125)).toFloat()
    return Offset(hx + c * r, hy + s * r)
}

/** Ligne brisée de [from] à [to] : [segments] segments, écartés de [amp] au plus perpendiculairement (nul aux extrémités). */
private fun jagged(from: Offset, to: Offset, segments: Int, amp: Float, id: Int, frame: Int): List<Offset> {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = hypot(dx, dy)
    if (len < 1f) return listOf(from, to)
    val nx = -dy / len
    val ny = dx / len
    return List(segments + 1) { i ->
        val f = i.toFloat() / segments
        val jitter = (hash01(id, frame, i) - 0.5f) * 2f * amp * sin(PI.toFloat() * f)
        Offset(from.x + dx * f + nx * jitter, from.y + dy * f + ny * jitter)
    }
}

/** Trace une ligne brisée en trois couches (halo rubis, trait rouge, cœur clair), additivement. */
private fun DrawScope.strokeBolt(points: List<Offset>, alpha: Float) {
    if (points.size < 2 || alpha <= 0f) return
    val dp = density
    val a = alpha.coerceIn(0f, 1f)
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
    }
    fun layer(color: Color, width: Float) =
        drawPath(path, color, style = Stroke(width = width * dp, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
    layer(BattleColors.MythicDeep.copy(alpha = 0.5f * a), 9f)
    layer(BattleColors.Mythic.copy(alpha = 0.85f * a), 3.6f)
    layer(BoltCore.copy(alpha = a), 1.3f)
}

/** Éclair qui part de [start] dans la direction [dir] (vecteur unitaire), avec deux petites branches. */
internal fun DrawScope.drawBolt(start: Offset, dir: Offset, length: Float, id: Int, frame: Int, alpha: Float) {
    val main = jagged(start, Offset(start.x + dir.x * length, start.y + dir.y * length), 8, length * 0.09f, id, frame)
    strokeBolt(main, alpha)
    for (b in 0..1) {
        val origin = main[2 + (hash01(id, 99, b) * 4f).toInt()]
        val angle = (if (b == 0) 1f else -1f) * (0.45f + 0.45f * hash01(id, 98, b))
        val bd = Offset(dir.x * cos(angle) - dir.y * sin(angle), dir.x * sin(angle) + dir.y * cos(angle))
        val bl = length * (0.3f + 0.2f * hash01(id, 97, b))
        strokeBolt(jagged(origin, Offset(origin.x + bd.x * bl, origin.y + bd.y * bl), 4, bl * 0.1f, id + b + 1, frame), alpha * 0.75f)
    }
}

/** Arc électrique qui suit le contour de la carte de l'angle [from] à l'angle [to], légèrement décollé du bord et irrégulier. */
internal fun DrawScope.drawBorderArc(from: Float, to: Float, id: Int, frame: Int, alpha: Float, w: Float, h: Float) {
    val dp = density
    val n = maxOf(6, (abs(to - from) / 0.05f).toInt())
    val points = List(n + 1) { i ->
        val angle = from + (to - from) * i / n
        val p = outlinePoint(angle, w, h)
        val offset = (3f + (hash01(id, frame, i) - 0.5f) * 10f) * dp
        Offset(p.x + cos(angle) * offset, p.y + sin(angle) * offset)
    }
    strokeBolt(points, alpha)
}

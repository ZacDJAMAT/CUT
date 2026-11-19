package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.drawIgnite
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * « Décharge rubis » de la carte mythique révélée à l'ouverture d'un pack. À l'atterrissage, la carte s'embrase : flash
 * et éclairs rouges qui jaillissent du contour et en font le tour. Ensuite elle garde une lueur rouge qui pulse, éclairant ses bords, et des arcs électriques qui
 * courent de temps en temps le long de son contour ou s'en échappent. Tout est en rouge rubis (`BattleColors.Mythic*`),
 * comme les mythiques du combat, dont les fichiers (`MythicShaders.kt`, `MythicAura.kt`) restent inchangés.
 *
 * Tout dépend uniquement du temps (`time`) et de l'avancement de l'embrasement (`surge`, de 0 avant l'impact à 1 une fois
 * l'embrasement terminé) : les éclairs sont tirés de façon déterministe, sans état, donc sans recomposition.
 */

/** Un nouvel éclair peut naître à chaque créneau de cette durée, en secondes. */
private const val SLOT_SECONDS = 0.28f

/** Images par seconde auxquelles la forme d'un éclair change (scintillement électrique). */
private const val BOLT_FPS = 30f

/** Rayon des coins de la carte, en dp. */
private const val CARD_CORNER_DP = 12

private val BoltCore = Color(0xFFFFE4E0)

// --- Composables -------------------------------------------------------------------------------------------------

/**
 * Embrasement et décharge de la carte, à dessiner APRÈS elle (devant). [modifier] doit donner à la zone la taille de la carte.
 * [surge] vaut 0 tant que la carte n'a pas touché le sol : rien n'est dessiné.
 */
@Composable
internal fun MythicCardSurge(seed: Float, time: State<Float>, surge: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.drawBehind { drawSurge(seed, time.value, surge()) })
}

// --- Dessin de la décharge ---------------------------------------------------------------------------------------

private fun DrawScope.drawSurge(seed: Float, t: Float, surge: Float) {
    if (surge <= 0f) return
    val dp = density
    val w = size.width
    val h = size.height
    val frame = floor(t * BOLT_FPS).toInt()
    val seedInt = (seed * 1000f).toInt()

    // Flash d'embrasement sur la carte (sans les ondes de choc ni la gerbe de braises de la version complète)
    if (surge < 1f) drawIgnite(surge, CARD_CORNER_DP.dp, full = false)

    drawGlow(t, surge, seed)

    // Impact : éclairs qui jaillissent du contour dans toutes les directions, et deux arcs qui en font le tour
    if (surge < 0.7f) {
        val count = 14
        for (i in 0 until count) {
            val id = seedInt * 31 + i
            val angle = (i + hash01(id, 1) * 0.6f) * 2f * PI.toFloat() / count
            val local = (surge - hash01(id, 2) * 0.2f) / 0.24f
            if (local !in 0f..1f) continue
            val dir = Offset(cos(angle), sin(angle))
            val length = (60f + 90f * hash01(id, 3)) * dp
            val a = (1f - local).pow(1.2f) * (0.7f + 0.3f * hash01(id, frame))
            drawBolt(outlinePoint(angle, w, h), dir, length, id, frame, a)
        }
        val ring = surge / 0.4f
        if (ring in 0f..1f) {
            val eased = 1f - (1f - ring).pow(3)
            val a = sin(PI.toFloat() * ring).pow(0.6f)
            for (sign in intArrayOf(-1, 1)) {
                val head = PI.toFloat() / 2f + sign * 2f * PI.toFloat() * eased
                drawBorderArc(head - sign * 1.1f, head, seedInt + sign, frame, a, w, h)
            }
        }
    }

    // Ensuite : à chaque créneau, jusqu'à trois éclairs (deux qui s'échappent du contour, un arc qui court le long du bord)
    val steady = ((surge - 0.35f) / 0.3f).coerceIn(0f, 1f)
    if (steady > 0f) {
        val slot = floor(t / SLOT_SECONDS).toInt()
        for (s in (slot - 2)..slot) {
            for (k in 0 until 3) {
                val id = (s * 7 + k) * 13 + seedInt
                if (hash01(id, 1) > floatArrayOf(0.55f, 0.35f, 0.4f)[k]) continue
                val start = (s + hash01(id, 2)) * SLOT_SECONDS
                val life = 0.14f + 0.16f * hash01(id, 3)
                val local = (t - start) / life
                if (local !in 0f..1f) continue
                val a = (1f - local).pow(1.5f) * (0.65f + 0.35f * hash01(id, frame)) * steady
                val angle = hash01(id, 4) * 2f * PI.toFloat()
                if (k < 2) {
                    val dir = Offset(cos(angle), sin(angle))
                    drawBolt(outlinePoint(angle, w, h), dir, (45f + 60f * hash01(id, 5)) * dp, id, frame, a)
                } else {
                    val span = 0.5f + 0.9f * hash01(id, 5)
                    val head = angle + span * local
                    drawBorderArc(head - span, head, id, frame, a, w, h)
                }
            }
        }
    }
}

/**
 * Lueur rubis qui pulse : des contours de plus en plus larges et faibles, centrés sur le bord de la carte, donc un halo
 * à l'extérieur et un éclairage des bords à l'intérieur. Très forte juste après l'impact, puis elle retombe en pulsant.
 */
private fun DrawScope.drawGlow(t: Float, surge: Float, seed: Float) {
    val dp = density
    val pulse = 0.5f + 0.5f * sin(t * 2.4f + seed * 6f)
    val afterglow = (1f - surge).coerceIn(0f, 1f).pow(2)
    val intensity = (0.5f + 0.35f * pulse + 0.9f * afterglow) * (surge / 0.08f).coerceIn(0f, 1f)
    for (k in 1..6) {
        drawRoundRect(
            color = BattleColors.Mythic.copy(alpha = (intensity * 0.2f / k).coerceIn(0f, 1f)),
            size = size,
            cornerRadius = CornerRadius((CARD_CORNER_DP + 2 * k) * dp),
            style = Stroke(width = (2f + 4f * k) * dp),
            blendMode = BlendMode.Plus,
        )
    }
    // Fin liseré clair sur le bord de la carte
    drawRoundRect(
        color = BoltCore.copy(alpha = (0.3f * intensity).coerceIn(0f, 1f)),
        size = size,
        cornerRadius = CornerRadius(CARD_CORNER_DP * dp),
        style = Stroke(width = 1.5f * dp),
        blendMode = BlendMode.Plus,
    )
}

// --- Éclairs -----------------------------------------------------------------------------------------------------

/** Pseudo-hasard stable entre 0 et 1 : un même (a, b, c) donne toujours la même valeur. */
private fun hash01(a: Int, b: Int = 0, c: Int = 0): Float {
    val v = sin(a * 12.9898 + b * 78.233 + c * 37.719) * 43758.5453
    return (v - floor(v)).toFloat()
}

/** Point du contour de la carte dans la direction [angle], en coordonnées locales : superellipse d'exposant 8, sans angle vif. */
private fun outlinePoint(angle: Float, w: Float, h: Float): Offset {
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
private fun DrawScope.drawBolt(start: Offset, dir: Offset, length: Float, id: Int, frame: Int, alpha: Float) {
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
private fun DrawScope.drawBorderArc(from: Float, to: Float, id: Int, frame: Int, alpha: Float, w: Float, h: Float) {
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

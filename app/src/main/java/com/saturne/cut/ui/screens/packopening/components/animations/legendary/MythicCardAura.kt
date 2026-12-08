package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.mythic.drawIgnite
import com.saturne.cut.ui.components.battle.mythic.rememberMythicTime
import com.saturne.cut.ui.screens.packopening.components.animations.hash01
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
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

/** Embrasement terminé : il ne reste que la lueur qui pulse et les arcs électriques. */
internal const val SURGE_SETTLED = 1f

// --- Composables -------------------------------------------------------------------------------------------------

/** Graine de la décharge d'une carte : chaque mythique a ses propres éclairs, toujours les mêmes. */
internal fun mythicAuraSeed(cardId: String): Float = (cardId.hashCode() and 0xFFFF) / 65535f

/**
 * Décharge rubis installée d'une carte mythique déjà révélée (bilan du pack, collection), sans l'embrasement d'arrivée.
 * À poser par-dessus la carte, à sa taille : l'effet est dessiné à la taille réelle d'une carte puis réduit avec elle,
 * pour qu'une petite carte garde les mêmes proportions de lueur et d'éclairs que la grande.
 */
@Composable
fun MythicCardAuraOverlay(cardId: String, modifier: Modifier = Modifier) {
    val time = rememberMythicTime(active = true, motion = true)
    val seed = remember(cardId) { mythicAuraSeed(cardId) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val scale = maxWidth / CardDimensions.Width
        MythicCardSurge(
            seed = seed,
            time = time,
            surge = { SURGE_SETTLED },
            modifier = Modifier
                .requiredSize(CardDimensions.Width, CardDimensions.Height)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

/**
 * Embrasement et décharge de la carte, à dessiner APRÈS elle (devant). [modifier] doit donner à la zone la taille de la carte.
 * [surge] vaut 0 tant que la carte n'a pas touché le sol : rien n'est dessiné.
 * [corner] est le rayon des coins de la carte entourée.
 */
@Composable
internal fun MythicCardSurge(
    seed: Float,
    time: State<Float>,
    surge: () -> Float,
    modifier: Modifier = Modifier,
    corner: Dp = CARD_CORNER_DP.dp,
) {
    Box(modifier.drawBehind { drawSurge(seed, time.value, surge(), corner) })
}

// --- Dessin de la décharge ---------------------------------------------------------------------------------------

private fun DrawScope.drawSurge(seed: Float, t: Float, surge: Float, corner: Dp) {
    if (surge <= 0f) return
    val frame = floor(t * BOLT_FPS).toInt()
    val seedInt = (seed * 1000f).toInt()

    // Flash d'embrasement sur la carte (sans les ondes de choc ni la gerbe de braises de la version complète)
    if (surge < 1f) drawIgnite(surge, corner, full = false)
    drawGlow(t, surge, seed, corner)
    if (surge < 0.7f) {
        drawImpactBolts(surge, seedInt, frame)
        drawImpactRings(surge, seedInt, frame)
    }
    drawSteadyBolts(t, surge, seedInt, frame)
}

/** Impact : éclairs qui jaillissent du contour dans toutes les directions. */
private fun DrawScope.drawImpactBolts(surge: Float, seedInt: Int, frame: Int) {
    val count = 14
    for (i in 0 until count) {
        val id = seedInt * 31 + i
        val angle = (i + hash01(id, 1) * 0.6f) * 2f * PI.toFloat() / count
        val local = (surge - hash01(id, 2) * 0.2f) / 0.24f
        if (local !in 0f..1f) continue
        val dir = Offset(cos(angle), sin(angle))
        val length = (60f + 90f * hash01(id, 3)) * density
        val a = (1f - local).pow(1.2f) * (0.7f + 0.3f * hash01(id, frame))
        drawBolt(outlinePoint(angle, size.width, size.height), dir, length, id, frame, a)
    }
}

/** Impact : deux arcs qui font le tour de la carte en sens opposés. */
private fun DrawScope.drawImpactRings(surge: Float, seedInt: Int, frame: Int) {
    val ring = surge / 0.4f
    if (ring !in 0f..1f) return
    val eased = 1f - (1f - ring).pow(3)
    val a = sin(PI.toFloat() * ring).pow(0.6f)
    for (sign in intArrayOf(-1, 1)) {
        val head = PI.toFloat() / 2f + sign * 2f * PI.toFloat() * eased
        drawBorderArc(head - sign * 1.1f, head, seedInt + sign, frame, a, size.width, size.height)
    }
}

/** Ensuite : à chaque créneau, jusqu'à trois éclairs (deux qui s'échappent du contour, un arc qui court le long du bord). */
private fun DrawScope.drawSteadyBolts(t: Float, surge: Float, seedInt: Int, frame: Int) {
    val steady = ((surge - 0.35f) / 0.3f).coerceIn(0f, 1f)
    if (steady <= 0f) return
    val slot = floor(t / SLOT_SECONDS).toInt()
    for (s in (slot - 2)..slot) {
        for (k in 0 until 3) {
            val id = (s * 7 + k) * 13 + seedInt
            if (hash01(id, 1) > SteadyBoltChances[k]) continue
            val start = (s + hash01(id, 2)) * SLOT_SECONDS
            val life = 0.14f + 0.16f * hash01(id, 3)
            val local = (t - start) / life
            if (local !in 0f..1f) continue
            val a = (1f - local).pow(1.5f) * (0.65f + 0.35f * hash01(id, frame)) * steady
            val angle = hash01(id, 4) * 2f * PI.toFloat()
            if (k < 2) drawEscapingBolt(angle, id, frame, a) else drawRunningArc(angle, local, id, frame, a)
        }
    }
}

/** Probabilité d'apparition, par créneau, de chacun des trois éclairs permanents. */
private val SteadyBoltChances = floatArrayOf(0.55f, 0.35f, 0.4f)

private fun DrawScope.drawEscapingBolt(angle: Float, id: Int, frame: Int, alpha: Float) {
    val dir = Offset(cos(angle), sin(angle))
    drawBolt(outlinePoint(angle, size.width, size.height), dir, (45f + 60f * hash01(id, 5)) * density, id, frame, alpha)
}

private fun DrawScope.drawRunningArc(angle: Float, local: Float, id: Int, frame: Int, alpha: Float) {
    val span = 0.5f + 0.9f * hash01(id, 5)
    val head = angle + span * local
    drawBorderArc(head - span, head, id, frame, alpha, size.width, size.height)
}

/**
 * Lueur rubis qui pulse : des contours de plus en plus larges et faibles, centrés sur le bord de la carte, donc un halo
 * à l'extérieur et un éclairage des bords à l'intérieur. Très forte juste après l'impact, puis elle retombe en pulsant.
 */
private fun DrawScope.drawGlow(t: Float, surge: Float, seed: Float, corner: Dp) {
    val dp = density
    val pulse = 0.5f + 0.5f * sin(t * 2.4f + seed * 6f)
    val afterglow = (1f - surge).coerceIn(0f, 1f).pow(2)
    val intensity = (0.5f + 0.35f * pulse + 0.9f * afterglow) * (surge / 0.08f).coerceIn(0f, 1f)
    for (k in 1..6) {
        drawRoundRect(
            color = BattleColors.Mythic.copy(alpha = (intensity * 0.2f / k).coerceIn(0f, 1f)),
            size = size,
            cornerRadius = CornerRadius(corner.toPx() + 2 * k * dp),
            style = Stroke(width = (2f + 4f * k) * dp),
            blendMode = BlendMode.Plus,
        )
    }
    // Fin liseré clair sur le bord de la carte
    drawRoundRect(
        color = BoltCore.copy(alpha = (0.3f * intensity).coerceIn(0f, 1f)),
        size = size,
        cornerRadius = CornerRadius(corner.toPx()),
        style = Stroke(width = 1.5f * dp),
        blendMode = BlendMode.Plus,
    )
}

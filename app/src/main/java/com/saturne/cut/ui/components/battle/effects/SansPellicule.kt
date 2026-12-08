package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Sans pellicule, aux couleurs de « La Guerre des étoiles » : la carte est immunisée aux effets de salle, un champ de force l'entoure pour le reste de la partie.
 * Une scène unique de [SANS_PELLICULE_MILLIS], jouée le tour de l'arrivée de la carte.
 *
 * Hyperespace (le même saut que Produits dérivés, voir [drawHyperspace]) : la carte s'illumine, les étoiles filent depuis son contour, un flash blanc. Le
 * champ de force de la carte ([ForceField], dessiné par la carte elle-même, qui le garde ensuite) se déploie à [SANS_PELLICULE_SHIELD_MS] dans un éclat : un
 * anneau bleu et des étincelles partent du contour. Puis trois traits d'énergie dorés, les effets de la salle, partent de sa stèle vers la carte, rebondissent
 * sur le bouclier dans un éclat et repartent en étincelles.
 *
 * Les effets de salle ne sont ignorés que par cette carte ; la stèle n'est pas modifiée.
 */
const val SANS_PELLICULE_MILLIS = 2800

/** Instant (ms depuis le début de la scène) où le champ de force de la carte se déploie : juste après le flash du saut en hyperespace. */
const val SANS_PELLICULE_SHIELD_MS = HYPERSPACE_JUMP_MS + 60

private const val BOLT_AT_MS = 1700f
private const val BOLT_STEP_MS = 170f
private const val BOLT_LEN_MS = 240f
private const val DEFLECT_LEN_MS = 320f
private const val BOLTS = 3

private val ShieldBlue = Color(0xFF4FB8FF)
private val ShieldPale = Color(0xFFD6F1FF)
private val BoltGold = Color(0xFFFFD84D)
private val BoltCore = Color(0xFFFFF6D0)

/**
 * Plan de Sans pellicule, plein écran, sans toucher. [room], [seat] et [inTop] : la carte (siège dans sa salle, grille du haut si elle est adverse). [measures] :
 * stèles des salles (clé : index de la salle) et grilles 2×2 (voir [TOP_GRID_KEY_BASE]), dans le repère de la fenêtre ; [top] : haut de cet écran dans la fenêtre.
 * Se rejoue à chaque changement de [key] ; ne montre rien en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun SansPelliculeOverlay(
    key: Any?, modifier: Modifier = Modifier, frozenProgress: Float? = null,
    measures: Map<Int, Rect> = emptyMap(), top: Float = 0f, roomCount: Int = 3, room: Int = 0, seat: Int = 0, inTop: Boolean = false,
) {
    val motion = rememberMotionEnabled()
    val total = SANS_PELLICULE_MILLIS.toFloat()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SANS_PELLICULE_MILLIS, easing = LinearEasing))
        }
    }
    val density = LocalDensity.current
    if (!(motion || frozenProgress != null)) return
    val time: () -> Float = { (frozenProgress ?: progress.value) * total }
    val gapPx = with(density) { ROOM_SLOT_GAP_DP.dp.toPx() }
    val dp1 = with(density) { 1.dp.toPx() }
    val mayGuess = frozenProgress != null || LocalInspectionMode.current
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val card = measures[gridKey(inTop, room)]?.translate(0f, -top)?.let { slotRect(it, seat, inTop, gapPx) }
            ?: if (mayGuess) guessedSeatRect(room, seat, inTop, roomCount, w, h) else null
        if (card == null) return@BoxWithConstraints
        // La stèle d'où partent les effets de la salle ; sans mesure, ils partent du milieu de la salle
        val stela = measures[room]?.translate(0f, -top) ?: if (mayGuess) guessedStelaRect(room, roomCount, w, h) else null
        val origin = stela?.center ?: Offset(card.center.x, h * 0.43f)
        val spread = (stela?.width ?: card.width * 2f) * 0.3f
        Box(
            Modifier.fillMaxSize().drawBehind {
                val t = time()
                if (t < total) drawHyperspace(t, total, card, dp1)
            }.drawWithContent {
                drawContent()
                val t = time()
                if (t <= 0f || t >= total) return@drawWithContent
                drawShieldBurst(t, card, dp1)
                drawBolts(t, card, origin, spread, dp1)
            },
        )
    }
}

/** Estimation de la stèle quand elle n'a pas été mesurée : entre les deux grilles de cartes, sur la largeur de la salle. */
private fun guessedStelaRect(room: Int, roomCount: Int, w: Float, h: Float): Rect {
    val cx = (room + 0.5f) / roomCount * w
    val half = w / roomCount * 0.45f
    return Rect(cx - half, h * 0.38f, cx + half, h * 0.475f)
}

/** Le déploiement du bouclier, par-dessus : deux anneaux bleus qui partent du contour de la carte et une gerbe d'étincelles. */
private fun DrawScope.drawShieldBurst(t: Float, card: Rect, dp1: Float) {
    val on = SANS_PELLICULE_SHIELD_MS.toFloat()
    for (ring in 0 until 2) {
        val u = trickSeg(t, on + ring * 110f, 520f)
        if (u <= 0f || u >= 1f) continue
        val e = 1f - (1f - u) * (1f - u)
        val grow = (6f + 30f * e) * dp1
        drawRoundRect(
            ShieldBlue.copy(alpha = 0.75f * (1f - u)), Offset(card.left - grow, card.top - grow), Size(card.width + 2f * grow, card.height + 2f * grow),
            CornerRadius(6f * dp1 + grow), style = Stroke((3.2f * (1f - u) + dp1) * (if (ring == 0) 1f else 0.7f)),
        )
    }
    drawSparks(card.center, card.height * 0.75f, trickSeg(t, on, 480f), seed = 7, color = ShieldPale, n = 14, widthPx = 2f * dp1)
}

/**
 * Trois traits d'énergie dorés, les effets de la salle : ils partent de la stèle vers la carte, s'arrêtent net sur le bouclier dans un éclat qui le fait
 * briller un instant, et repartent en étincelles pâles, déviés.
 */
private fun DrawScope.drawBolts(t: Float, card: Rect, origin: Offset, spread: Float, dp1: Float) {
    val c = card.center
    for (k in 0 until BOLTS) {
        val start = BOLT_AT_MS + k * BOLT_STEP_MS
        val from = Offset(origin.x + (k - 1) * spread, origin.y)
        // Point d'impact : le bord de la carte, sur la droite qui la relie à l'origine, un peu en dehors (là où le champ de force commence)
        val dx = from.x - c.x
        val dy = from.y - c.y
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / len
        val uy = dy / len
        val edge = minOf(card.width * 0.5f / abs(ux).coerceAtLeast(0.001f), card.height * 0.5f / abs(uy).coerceAtLeast(0.001f))
        val impact = Offset(c.x + ux * (edge + 5f * dp1), c.y + uy * (edge + 5f * dp1))
        val u = trickSeg(t, start, BOLT_LEN_MS)
        if (u > 0f && u < 1f) {
            val head = Offset(from.x + (impact.x - from.x) * u, from.y + (impact.y - from.y) * u)
            val tailU = (u - 0.35f).coerceAtLeast(0f)
            val tail = Offset(from.x + (impact.x - from.x) * tailU, from.y + (impact.y - from.y) * tailU)
            drawLine(BoltGold.copy(alpha = 0.45f), tail, head, 6f * dp1, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawLine(BoltCore, tail, head, 2.2f * dp1, StrokeCap.Round)
        }
        val hit = trickSeg(t, start + BOLT_LEN_MS, DEFLECT_LEN_MS)
        if (hit > 0f && hit < 1f) {
            // Éclat sur le bouclier : un point blanc qui s'éteint, le contour de la carte qui s'éclaire, et des étincelles bleu pâle renvoyées
            drawCircle(ShieldPale.copy(alpha = 0.9f * (1f - hit)), (5f + 9f * hit) * dp1, impact)
            drawCircle(ShieldBlue.copy(alpha = 0.35f * (1f - hit)), (12f + 14f * hit) * dp1, impact)
            val g = 5f * dp1
            drawRoundRect(
                ShieldPale.copy(alpha = 0.55f * (1f - hit)), Offset(card.left - g, card.top - g), Size(card.width + 2f * g, card.height + 2f * g),
                CornerRadius(6f * dp1 + g), style = Stroke(2.2f * dp1),
            )
            drawSparks(impact, 26f * dp1, hit, seed = 90 + k * 17, color = ShieldPale, n = 7, widthPx = 1.8f * dp1)
        }
    }
}

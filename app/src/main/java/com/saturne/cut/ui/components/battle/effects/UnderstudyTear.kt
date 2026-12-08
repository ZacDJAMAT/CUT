package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.sin

/** Pose qui remplace un flop : la carte [arriving] et la face [before] qu'elle arrache, du camp [mine] ou adverse. */
@Immutable
data class ReplacedSeat(val mine: Boolean, val arriving: String, val before: CardFaceUi)

/** Doublure : les remplacements d'une salle. [frozenAtMs] : instant figé de l'animation, pour les aperçus ; null en partie. */
@Immutable
data class UnderstudyUi(val replaced: List<ReplacedSeat>, val frozenAtMs: Int? = null)

/* Partition de l'animation, en ms : l'affiche tremble et se fend, ses moitiés tombent, la remplaçante se plaque sur le siège. */
internal const val UNDERSTUDY_MILLIS = 1500L
/** La remplaçante touche le siège : les totaux de la salle changent. */
internal const val UNDERSTUDY_LAND_MILLIS = 950
private const val CRACK_START = 140
private const val SPLIT = 320
private const val HALVES_GONE = 900
private const val ARRIVE_START = 560
private const val RING_END = 1400

private const val SHREDS = 14

private fun span(ms: Float, start: Int, end: Int): Float = ((ms - start) / (end - start)).coerceIn(0f, 1f)

/** Horloge de l'animation (ms) : repart de zéro à chaque nouveau remplacement ; à la fin sans remplacement ou sans animations. */
@Composable
internal fun rememberUnderstudyClock(ui: UnderstudyUi?, motion: Boolean): State<Float> {
    val end = UNDERSTUDY_MILLIS.toFloat()
    val clock = remember(ui) { Animatable(ui?.frozenAtMs?.toFloat() ?: if (ui == null || !motion) end else 0f) }
    LaunchedEffect(clock) {
        if (ui != null && ui.frozenAtMs == null && motion) clock.animateTo(end, tween(UNDERSTUDY_MILLIS.toInt(), easing = LinearEasing))
    }
    return clock.asState()
}

/** Points de la déchirure, en fractions de la carte : du bord droit (en haut) au bord gauche (en bas), en dents de scie. */
private val TearPoints = listOf(
    1.0f to 0.16f, 0.86f to 0.27f, 0.79f to 0.25f, 0.66f to 0.40f, 0.55f to 0.42f, 0.47f to 0.55f,
    0.36f to 0.57f, 0.28f to 0.70f, 0.17f to 0.71f, 0.10f to 0.83f, 0.0f to 0.86f,
)

/** Marge de découpe : les pastilles débordent de la carte et doivent suivre leur moitié. */
private val TearBleed = 14.dp

private fun Path.tearLine(width: Float, height: Float) {
    TearPoints.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * width, y * height) else lineTo(x * width, y * height) }
}

/** Une moitié de l'affiche : tout ce qui est au-dessus ([upper]) ou au-dessous de la déchirure. */
private fun half(width: Float, height: Float, bleed: Float, upper: Boolean) = Path().apply {
    val edge = if (upper) -bleed else height + bleed
    val first = TearPoints.first()
    val last = TearPoints.last()
    moveTo(width + bleed, edge)
    lineTo(width + bleed, first.second * height)
    TearPoints.forEach { (x, y) -> lineTo(x * width, y * height) }
    lineTo(-bleed, last.second * height)
    lineTo(-bleed, edge)
    close()
}

@Composable
private fun TornHalf(before: CardFaceUi, clock: State<Float>, width: Dp, upper: Boolean) {
    BattleCard(
        card = before, size = CardSize.BOARD, width = width, stampSlam = false,
        modifier = Modifier
            .graphicsLayer {
                val now = clock.value
                val fall = span(now, SPLIT, HALVES_GONE)
                val side = if (upper) -1f else 1f
                // Avant la rupture, l'affiche entière tremble de plus en plus fort
                val shake = if (now < SPLIT) sin(now / 14f) * 2.2.dp.toPx() * span(now, 0, SPLIT) else 0f
                translationX = shake + side * size.width * 0.55f * fall
                translationY = size.height * ((if (upper) -0.25f else 0.15f) * fall + 0.9f * fall * fall)
                rotationZ = side * (if (upper) 34f else 44f) * fall
                alpha = 1f - fall * fall
                // Sans tampon intermédiaire : il rognerait les pastilles qui débordent
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithCache {
                val clip = half(size.width, size.height, TearBleed.toPx(), upper)
                onDrawWithContent { clipPath(clip) { this@onDrawWithContent.drawContent() } }
            }
            .clearAndSetSemantics {},
    )
}

/**
 * Le siège d'un remplacement : l'ancienne affiche se fend et ses deux moitiés tombent, puis la nouvelle carte arrive de
 * plus haut et se plaque sur le siège dans une onde dorée.
 */
@Composable
internal fun ReplacingCard(card: CardFaceUi, before: CardFaceUi, clock: State<Float>, width: Dp, modifier: Modifier = Modifier) {
    val height = width * (CardSize.BOARD.heightDp / CardSize.BOARD.widthDp)
    val torn by remember(clock) { derivedStateOf { clock.value < HALVES_GONE } }
    val arriving by remember(clock) { derivedStateOf { clock.value >= ARRIVE_START } }
    Box(modifier.size(width, height)) {
        if (torn) {
            TornHalf(before, clock, width, upper = true)
            TornHalf(before, clock, width, upper = false)
        }
        Spacer(
            Modifier.size(width, height).drawWithCache {
                val line = Path().apply { tearLine(size.width, size.height) }
                val measure = PathMeasure().apply { setPath(line, false) }
                val drawn = Path()
                val shred = Path().apply {
                    val s = 2.6.dp.toPx()
                    moveTo(-s, -s * 0.5f); lineTo(s * 0.9f, -s); lineTo(s * 0.4f, s * 0.8f); close()
                }
                val bright = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                val glow = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    val now = clock.value
                    // La fente court d'un bord à l'autre, blanche comme du papier qui cède
                    val crack = span(now, CRACK_START, SPLIT)
                    val fade = 1f - span(now, SPLIT, SPLIT + 160)
                    if (crack > 0f && fade > 0f) {
                        drawn.rewind()
                        measure.getSegment(0f, measure.length * crack, drawn, true)
                        drawPath(drawn, Color.White, alpha = 0.35f * fade, style = glow)
                        drawPath(drawn, Color.White, alpha = fade, style = bright)
                    }
                    // Lambeaux de papier projetés depuis la déchirure
                    val fly = span(now, SPLIT, HALVES_GONE + 150)
                    if (fly > 0f && fly < 1f) for (i in 0 until SHREDS) {
                        val (px, py) = TearPoints[i % TearPoints.size]
                        val a = (i * 0.618034f) % 1f
                        val dx = (a - 0.5f) * size.width * 1.8f * fly
                        val dy = size.height * (-0.5f * a * fly + 1.1f * fly * fly)
                        translate(px * size.width + dx, py * size.height + dy) {
                            rotate((a * 720f - 360f) * fly, pivot = Offset.Zero) {
                                drawPath(shred, if (i % 3 == 0) BattleColors.Gold else Color(0xFFEDE6D6), alpha = 1f - fly * fly)
                            }
                        }
                    }
                    // Onde dorée à l'impact de la remplaçante
                    val ring = span(now, UNDERSTUDY_LAND_MILLIS, RING_END)
                    if (ring > 0f && ring < 1f) {
                        val out = FastOutSlowInEasing.transform(ring) * 12.dp.toPx()
                        drawRoundRect(
                            BattleColors.Gold, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out),
                            CornerRadius(5.dp.toPx() + out), style = Stroke(3.dp.toPx() * (1f - ring) + 1f), alpha = 1f - ring,
                        )
                    }
                }
            },
        )
        if (arriving) {
            BattleCard(
                card = card, size = CardSize.BOARD, width = width,
                modifier = Modifier.graphicsLayer {
                    val t = span(clock.value, ARRIVE_START, UNDERSTUDY_LAND_MILLIS)
                    // Elle accélère jusqu'au siège, puis s'écrase un instant à l'impact
                    val fall = t * t
                    val squash = sin(span(clock.value, UNDERSTUDY_LAND_MILLIS, UNDERSTUDY_LAND_MILLIS + 200) * PI.toFloat())
                    scaleX = 1.45f - 0.45f * fall + 0.08f * squash
                    scaleY = 1.45f - 0.45f * fall - 0.07f * squash
                    translationY = -size.height * 0.55f * (1f - fall)
                    rotationZ = 10f * (1f - fall)
                    // Opaque presque tout de suite : à demi transparente, l'image de repli percerait sous l'affiche
                    alpha = (t * 10f).coerceAtMost(1f)
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
            )
        }
    }
}

/** Contour doré d'un flop qu'on peut remplacer : il bat doucement, plus fort quand le doigt est dessus ([hovered]). */
@Composable
internal fun Modifier.replaceGlow(hovered: Boolean): Modifier {
    val pulse = if (!rememberMotionEnabled()) null else rememberInfiniteTransition(label = "replace")
        .animateFloat(0.45f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "replaceAlpha")
    return drawWithContent {
        drawContent()
        val alpha = if (hovered) 1f else pulse?.value ?: 0.8f
        val out = (if (hovered) 3.dp else 1.5.dp).toPx()
        val corner = CornerRadius(5.dp.toPx() + out)
        val topLeft = Offset(-out, -out)
        val area = Size(size.width + 2 * out, size.height + 2 * out)
        drawRoundRect(BattleColors.Gold, topLeft, area, corner, style = Stroke(5.dp.toPx()), alpha = 0.25f * alpha)
        drawRoundRect(BattleColors.Gold, topLeft, area, corner, style = Stroke((if (hovered) 2.5.dp else 1.5.dp).toPx()), alpha = alpha)
    }
}

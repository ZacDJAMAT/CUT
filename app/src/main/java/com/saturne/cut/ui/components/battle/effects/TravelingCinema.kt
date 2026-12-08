package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.board.DRAW_FLIGHT_MILLIS
import com.saturne.cut.ui.components.battle.board.DrawEasing
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** Carte qui change de salle à la révélation : sa face et les sièges de départ et d'arrivée (voir [seatKey]). */
@Immutable
data class TravelFlight(val card: CardFaceUi, val from: Int, val to: Int)

private const val SEATS_PER_SIDE_KEY = 10

/** Clé d'un siège à l'écran : salle, camp et rang. */
internal fun seatKey(room: Int, mine: Boolean, index: Int): Int = room * 2 * SEATS_PER_SIDE_KEY + (if (mine) SEATS_PER_SIDE_KEY else 0) + index

/** Écart entre deux départs. */
private const val TRAVEL_STAGGER_MILLIS = 200L
private const val TRAVEL_SETTLE_MILLIS = 200L

/** Durée totale de [count] vols, temps de lecture compris. */
internal fun travelMillis(count: Int): Long = DRAW_FLIGHT_MILLIS + TRAVEL_STAGGER_MILLIS * (count - 1).coerceAtLeast(0) + TRAVEL_SETTLE_MILLIS

/** Les sièges y annoncent leur place (repère de la fenêtre) ; null hors des vols : rien n'est mesuré. */
val LocalSeatReport = staticCompositionLocalOf<((Int, Rect) -> Unit)?> { null }

internal fun Modifier.seatSpot(key: Int): Modifier = composed {
    val report = LocalSeatReport.current
    if (report == null) this else onGloballyPositioned { report(key, it.boundsInRoot()) }
}

private const val FLOAT_MILLIS = 1800
/** Décalage le plus grand entre deux cartes qui flottent : un peu moins d'un demi-mouvement. */
private const val FLOAT_MAX_OFFSET = 0.8f * PI.toFloat()
private val FLOAT_LIFT = 10.dp
private val FLOAT_SWAY = 3.5.dp

/**
 * Carte qu'on peut déplacer : elle se soulève de son siège et flotte, une ombre restant à sa place ; cerclée d'or quand
 * elle est choisie. Sans animation, elle reste simplement soulevée.
 */
internal fun Modifier.floatingCard(cardId: String, selected: Boolean): Modifier = composed {
    val phase = if (!rememberMotionEnabled()) null else rememberInfiniteTransition(label = "float")
        .animateFloat(0f, 2f * PI.toFloat(), infiniteRepeatable(tween(FLOAT_MILLIS, easing = LinearEasing)), label = "floatPhase")
    // Léger décalage propre à chaque carte. Tiré par un générateur : les numéros de cartes voisines sont trop proches pour servir tels quels
    val offset = remember(cardId) { Random(cardId.hashCode()).nextFloat() * FLOAT_MAX_OFFSET }
    drawBehind {
        // L'ombre reste au siège et se resserre quand la carte monte
        val rise = phase?.let { 0.5f + 0.5f * sin(it.value + offset) } ?: 0.5f
        val width = size.width * (0.86f - 0.12f * rise)
        drawOval(
            Color.Black.copy(alpha = 0.75f - 0.25f * rise), Offset((size.width - width) / 2f, size.height - 6.dp.toPx()),
            Size(width, 10.dp.toPx()),
        )
    }
        .graphicsLayer {
            val sway = phase?.let { sin(it.value + offset) } ?: 0f
            translationY = -FLOAT_LIFT.toPx() - FLOAT_SWAY.toPx() * sway
            val scale = if (selected) 1.14f else 1.07f
            scaleX = scale
            scaleY = scale
        }
        .drawBehind {
            val out = if (selected) 3.dp.toPx() else 1.5.dp.toPx()
            val topLeft = Offset(-out, -out)
            val area = Size(size.width + 2 * out, size.height + 2 * out)
            val corner = CornerRadius(5.dp.toPx() + out)
            drawRoundRect(BattleColors.Gold, topLeft, area, corner, style = Stroke(5.dp.toPx()), alpha = if (selected) 0.5f else 0.3f)
            drawRoundRect(BattleColors.Gold, topLeft, area, corner, style = Stroke(1.5.dp.toPx()), alpha = if (selected) 1f else 0.85f)
        }
}

private const val ARC_DP = 70f

/**
 * Les cartes déplacées volent en arc de leur ancien siège au nouveau, avec la courbe de la pioche, l'une après l'autre.
 * [spot] : place d'un siège dans le repère de cet écran, lue au dessin.
 */
@Composable
fun TravelOverlay(flights: List<TravelFlight>, spot: (Int) -> Rect?, modifier: Modifier = Modifier) {
    val clocks = remember(flights) { flights.map { Animatable(0f) } }
    Box(modifier.fillMaxSize()) {
        flights.forEachIndexed { i, flight ->
            val clock = clocks[i]
            LaunchedEffect(clock) {
                delay((TRAVEL_STAGGER_MILLIS * i).milliseconds)
                clock.animateTo(1f, tween(DRAW_FLIGHT_MILLIS, easing = LinearEasing))
            }
            val baseWidth = CardSize.BOARD.widthDp.dp
            val widthPx = with(LocalDensity.current) { baseWidth.toPx() }
            BattleCard(
                card = flight.card.copy(inFlight = false), size = CardSize.BOARD, width = baseWidth,
                modifier = Modifier
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        val from = spot(flight.from)
                        val to = spot(flight.to)
                        if (from == null || to == null) {
                            alpha = 0f
                            return@graphicsLayer
                        }
                        val p = DrawEasing.transform(clock.value)
                        val scale = (from.width + (to.width - from.width) * p) / widthPx * (1f + 0.25f * sin(p * PI.toFloat()))
                        val centreX = from.center.x + (to.center.x - from.center.x) * p
                        val centreY = from.center.y + (to.center.y - from.center.y) * p - 2f * (1f - p) * p * ARC_DP.dp.toPx()
                        scaleX = scale
                        scaleY = scale
                        translationX = centreX - size.width * scale / 2f
                        translationY = centreY - size.height * scale / 2f
                        // Sans tampon intermédiaire : il rognerait les pastilles qui débordent de la carte
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .clearAndSetSemantics {},
            )
        }
    }
}

/** La carte du plateau pendant qu'on la glisse : sous le doigt, au-dessus de toutes les salles. [at] : le doigt, en px. */
@Composable
fun DraggedBoardCard(card: CardFaceUi, at: () -> Offset) {
    BattleCard(
        card = card, size = CardSize.BOARD, width = CardSize.BOARD.widthDp.dp, dragging = true,
        modifier = Modifier
            .graphicsLayer {
                val finger = at()
                translationX = finger.x - size.width / 2f
                // Un peu au-dessus du doigt, pour rester visible
                translationY = finger.y - size.height * 0.85f
                scaleX = 1.15f
                scaleY = 1.15f
            }
            .clearAndSetSemantics {},
    )
}

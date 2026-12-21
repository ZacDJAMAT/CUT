package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.battle.board.DRAW_FLIGHT_MILLIS
import com.saturne.cut.ui.components.battle.board.DrawEasing
import com.saturne.cut.ui.components.battle.board.HandCardSpot
import com.saturne.cut.ui.components.battle.board.flipAngle
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.cardDescription
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.CutCardBack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STAGGER_MILLIS = 220L
/** Sans choix après ce délai, la première carte est gardée : la partie n'attend pas. */
private const val AUTO_CHOICE_MILLIS = 15_000L
private const val EXIT_MILLIS = 620
/** La carte gardée est à sa place : la vraie carte de la main revient dessous un instant avant la fin. */
private const val LANDING_AT = 0.8f
private const val HANDOVER_MILLIS = 180L
private const val VEIL_ALPHA = 0.62f
private const val GAP_DP = 16f
/** Hauteur du centre des cartes, en part de l'écran, et distance de la consigne au-dessus de leur bord. */
private const val CARDS_CENTER = 0.40f
private const val TITLE_GAP_DP = 52f

/**
 * Rushes : les cartes arrivent une par une comme une pioche (du bas à droite, de dos puis retournées) et restent côte à
 * côte ; la toucher garde une carte, qui rejoint la main, tandis que les autres repartent dans la pioche par le même
 * trajet. [cards] vide : rien à choisir (l'écran finit alors le départ en cours). Le voile s'efface sur la main, qui reste
 * lisible. [spot] : place d'une carte dans la main, dans le repère de cet écran.
 */
@Composable
fun RushesOverlay(
    cards: List<CardFaceUi>,
    spot: (String) -> HandCardSpot?,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
    onLanding: () -> Unit = {},
) {
    val motion = rememberMotionEnabled()
    // Les cartes restent affichées après le choix, le temps de partir : l'état du jeu, lui, les a déjà rangées
    var offered by remember { mutableStateOf(emptyList<CardFaceUi>()) }
    var chosen by remember { mutableStateOf<String?>(null) }
    val enters = remember(offered) { offered.map { Animatable(if (motion) 0f else 1f) } }
    val exit = remember(offered) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val landing by rememberUpdatedState(onLanding)
    LaunchedEffect(cards) {
        if (cards.isNotEmpty()) {
            chosen = null
            offered = cards
        } else if (chosen == null) offered = emptyList()
    }
    LaunchedEffect(enters) {
        enters.forEachIndexed { i, enter ->
            launch {
                delay((STAGGER_MILLIS * i).milliseconds)
                enter.animateTo(1f, tween(DRAW_FLIGHT_MILLIS, easing = LinearEasing))
            }
        }
    }
    if (offered.isEmpty()) return

    fun choose(id: String) {
        // Pas de choix avant que toutes les cartes soient arrivées, ni deux choix
        if (chosen != null || enters.any { it.value < 1f }) return
        chosen = id
        onChoose(id)
        scope.launch {
            if (motion) {
                exit.animateTo(LANDING_AT, tween((EXIT_MILLIS * LANDING_AT).toInt(), easing = LinearEasing))
                landing()
                exit.animateTo(1f, tween((EXIT_MILLIS * (1f - LANDING_AT)).toInt(), easing = LinearEasing))
                // La carte posée reste pleine le temps que la vraie soit revenue dessous
                delay(HANDOVER_MILLIS.milliseconds)
            }
            offered = emptyList()
            chosen = null
        }
    }

    LaunchedEffect(offered) {
        delay(AUTO_CHOICE_MILLIS.milliseconds)
        offered.firstOrNull()?.let { choose(it.id) }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // Le plateau ne se joue pas tant que le choix n'est pas fait
            .then(if (chosen == null) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier)
            .drawWithCache {
                val veil = Brush.verticalGradient(
                    0f to Color.Black, 0.62f to Color.Black, 0.78f to Color.Transparent, startY = 0f, endY = size.height,
                )
                onDrawBehind {
                    val shown = enters.firstOrNull()?.value ?: 0f
                    drawRect(veil, alpha = VEIL_ALPHA * shown * (1f - exit.value))
                }
            },
    ) {
        val width = minOf((maxWidth - (GAP_DP * 3).dp) / 2, 160.dp)
        val height = width * (CardSize.DETAIL.heightDp / CardSize.DETAIL.widthDp)
        val density = LocalDensity.current.density
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val cardPx = width.value * density
        val cardH = height.value * density
        val step = cardPx + GAP_DP * density
        // La consigne, au-dessus des cartes ; elle s'efface dès que le choix est fait
        Text(
            "CHOISISSEZ UNE CARTE",
            style = TextStyle(
                brush = MythTitleBrush, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center, shadow = Shadow(Color.Black, Offset(0f, 3f), 8f),
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = maxHeight * CARDS_CENTER - height / 2 - TITLE_GAP_DP.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .graphicsLayer { alpha = (enters.firstOrNull()?.value ?: 0f) * (1f - (exit.value * 3f).coerceAtMost(1f)) },
        )
        offered.forEachIndexed { i, card ->
            key(card.id) {
                val restX = screenW / 2f + (i - (offered.size - 1) / 2f) * step
                val restY = screenH * CARDS_CENTER
                val enter = enters[i]
                Box(
                    Modifier
                        .size(width, height)
                        .graphicsLayer {
                            val time = enter.value
                            val p = DrawEasing.transform(time)
                            val away = 1f - p
                            // La même pioche : un arc depuis le coin bas droit
                            val dx = screenW + cardPx * 0.3f - restX
                            val dy = screenH + cardH * 0.4f - restY
                            var x = restX + away * away * dx + 2f * away * p * dx * 0.38f
                            var y = restY + away * away * dy - 2f * away * p * 46.dp.toPx()
                            var scale = 0.4f + 0.6f * p + 0.12f * sin(p * PI.toFloat())
                            var tilt = 38f * away
                            val out = exit.value
                            if (out > 0f && card.id == chosen) {
                                val t = DrawEasing.transform((out / LANDING_AT).coerceAtMost(1f))
                                val target = spot(card.id)
                                val tx = target?.center?.x ?: restX
                                val ty = target?.center?.y ?: (screenH * 0.8f)
                                val ts = (target?.bounds?.width ?: (cardPx * 0.5f)) / cardPx
                                x = restX + (tx - restX) * t
                                y = restY + (ty - restY) * t - 2f * (1f - t) * t * 60.dp.toPx()
                                scale = 1f + (ts - 1f) * t
                                tilt = (target?.rotationDeg ?: 0f) * t
                            } else if (out > 0f) {
                                // L'autre repart dans la pioche : le trajet d'arrivée à l'envers
                                val back = DrawEasing.transform(1f - out)
                                val gone = 1f - back
                                x = restX + gone * gone * dx + 2f * gone * back * dx * 0.38f
                                y = restY + gone * gone * dy - 2f * gone * back * 46.dp.toPx()
                                scale = 0.4f + 0.6f * back
                                tilt = 38f * gone
                            }
                            translationX = x - size.width / 2f
                            translationY = y - size.height / 2f
                            scaleX = scale
                            scaleY = scale
                            rotationZ = tilt
                            alpha = if (time <= 0f) 0f else 1f
                            // Sans tampon intermédiaire : il rognerait les pastilles qui débordent de la carte
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .clickable(role = Role.Button, onClickLabel = "Garder cette carte") { choose(card.id) }
                        .clearAndSetSemantics {
                            contentDescription = "Garder : ${cardDescription(card)}"
                            onClick("Garder cette carte") { choose(card.id); true }
                        },
                ) {
                    // 180° : de dos ; 0° : de face. Elle se retourne en arrivant, et la carte refusée se retourne en repartant
                    fun flip(): Float {
                        val out = exit.value
                        return if (out > 0f && card.id != chosen) 180f * (out * 2f).coerceAtMost(1f) else flipAngle(enter.value)
                    }
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val angle = flip()
                            rotationY = angle
                            cameraDistance = 16f * this.density
                            alpha = if (angle < 90f) 1f else 0f
                        },
                    ) { BattleCard(card = card, size = CardSize.DETAIL, width = width) }
                    Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                        val backScale = width / CardDimensions.Width
                        CutCardBack(
                            card.rarity,
                            Modifier.requiredSize(CardDimensions.Width, CardDimensions.Width * (height / width)).graphicsLayer {
                                val angle = flip()
                                scaleX = backScale
                                scaleY = backScale
                                rotationY = angle - 180f
                                cameraDistance = 16f * this.density
                                alpha = if (angle >= 90f) 1f else 0f
                            },
                            sized = false,
                        )
                    }
                }
            }
        }
    }
}

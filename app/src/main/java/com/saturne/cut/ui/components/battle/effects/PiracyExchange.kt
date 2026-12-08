package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.battle.board.HandCardSpot
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.CutCardBack
import kotlin.math.PI
import kotlin.math.sin

/** Piratage : la carte que vous perdez et celle que vous gagnez ; l'une des deux manque si une main était vide. */
@Immutable
data class PiracyUi(val lost: CardFaceUi?, val gained: CardFaceUi?)

/* Partition, en ms : les deux cartes montent au centre, restent lisibles, puis se croisent. */
internal const val PIRACY_MILLIS = 2600L
private const val IN_END = 550
private const val CROSS_START = 1800
/** La carte volée est à sa place : la vraie carte de la main se fond dessous, encore couverte pendant [COVER_MS]. */
private const val LANDING = 2350
private const val COVER_MS = 140

private const val SCRIM_ALPHA = 0.66f
private const val GAP_DP = 14f

private fun span(ms: Float, start: Int, end: Int) = ((ms - start) / (end - start)).coerceIn(0f, 1f)

private fun smooth(t: Float) = t * t * (3f - 2f * t)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * L'échange croisé : votre carte sort de votre main pendant que celle de l'adversaire arrive du haut en se retournant ;
 * côte à côte en grand, on lit ce qu'on perd (à gauche) et ce qu'on gagne (à droite) ; puis la volée rejoint votre main et
 * la vôtre repart vers le haut, de dos. [lostSpot] et [gainedSpot] : leurs places dans la main (repère de cet écran).
 */
@Composable
fun PiracyOverlay(
    ui: PiracyUi,
    lostSpot: () -> HandCardSpot?,
    gainedSpot: () -> HandCardSpot?,
    modifier: Modifier = Modifier,
    frozenProgress: Float? = null,
    onLanding: () -> Unit = {},
) {
    val motion = rememberMotionEnabled()
    if (!motion && frozenProgress == null) return
    val clock = remember { Animatable(0f) }
    val landing by rememberUpdatedState(onLanding)
    LaunchedEffect(frozenProgress) {
        if (frozenProgress != null) return@LaunchedEffect
        clock.animateTo(LANDING.toFloat(), tween(LANDING, easing = LinearEasing))
        landing()
        clock.animateTo(PIRACY_MILLIS.toFloat(), tween(PIRACY_MILLIS.toInt() - LANDING, easing = LinearEasing))
    }
    val now: () -> Float = { frozenProgress?.let { it * PIRACY_MILLIS } ?: clock.value }
    BoxWithConstraints(
        modifier.fillMaxSize().drawBehind {
            val t = now()
            val veil = smooth(span(t, 0, 300)) * (1f - smooth(span(t, CROSS_START + 200, PIRACY_MILLIS.toInt())))
            drawRect(Color.Black.copy(alpha = SCRIM_ALPHA * veil))
        },
    ) {
        val both = ui.lost != null && ui.gained != null
        val width = minOf((maxWidth - (GAP_DP * 3).dp) / 2, 160.dp)
        val height = width * (CardSize.DETAIL.heightDp / CardSize.DETAIL.widthDp)
        val density = LocalDensity.current.density
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        // Côte à côte au centre ; seule, la carte prend le milieu
        val shift = if (both) (width.value + GAP_DP) / 2f * density else 0f
        val restLeft = screenW / 2f - shift
        val restRight = screenW / 2f + shift
        val restY = screenH * 0.44f
        // Hors de l'écran, du côté de l'adversaire
        val awayX = screenW * 0.78f
        val awayY = -height.value * density * 0.6f
        val cardPx = width.value * density

        ui.lost?.let { card ->
            FlyingCard(card, width.value, height.value) {
                val t = now()
                val spot = lostSpot()
                val startX = spot?.center?.x ?: (screenW * 0.3f)
                val startY = spot?.center?.y ?: (screenH * 0.8f)
                val startScale = (spot?.bounds?.width ?: (cardPx * 0.5f)) / cardPx
                val come = smooth(span(t, 0, IN_END))
                val go = smooth(span(t, CROSS_START, PIRACY_MILLIS.toInt()))
                // Au croisement, elle passe par la droite pendant que la volée descend par la gauche
                val arc = sin(go * PI.toFloat()) * cardPx * 0.45f
                Pose(
                    x = mix(mix(startX, restLeft, come), awayX, go) + arc,
                    y = mix(mix(startY, restY, come), awayY, go),
                    scale = mix(mix(startScale, 1f, come), 0.35f, go),
                    tilt = (spot?.rotationDeg ?: 0f) * (1f - come) + 14f * go,
                    flip = 180f * smooth(span(t, CROSS_START, CROSS_START + 500)),
                    alpha = 1f - span(t, PIRACY_MILLIS.toInt() - 150, PIRACY_MILLIS.toInt()),
                )
            }
        }
        ui.gained?.let { card ->
            FlyingCard(card, width.value, height.value) {
                val t = now()
                val spot = gainedSpot()
                val endX = spot?.center?.x ?: (screenW * 0.7f)
                val endY = spot?.center?.y ?: (screenH * 0.8f)
                val endScale = (spot?.bounds?.width ?: (cardPx * 0.5f)) / cardPx
                val come = smooth(span(t, 0, IN_END))
                val go = smooth(span(t, CROSS_START, LANDING))
                val arc = sin(go * PI.toFloat()) * cardPx * 0.45f
                Pose(
                    x = mix(mix(awayX, restRight, come), endX, go) - arc,
                    y = mix(mix(awayY, restY, come), endY, go),
                    scale = mix(mix(0.35f, 1f, come), endScale, go),
                    tilt = -14f * (1f - come) + (spot?.rotationDeg ?: 0f) * go,
                    flip = 180f * (1f - smooth(span(t, 120, IN_END + 150))),
                    alpha = 1f - span(t, LANDING + COVER_MS, PIRACY_MILLIS.toInt()),
                )
            }
        }
    }
}

/** Centre (px), échelle, inclinaison, retournement (0 : face, 180 : dos) et opacité d'une carte à un instant. */
private class Pose(val x: Float, val y: Float, val scale: Float, val tilt: Float, val flip: Float, val alpha: Float)

/** Une carte et son dos, placés d'après [pose] (lue au dessin seulement) ; [width] et [height] en dp. */
@Composable
private fun FlyingCard(card: CardFaceUi, width: Float, height: Float, pose: () -> Pose) {
    Box(
        Modifier.size(width.dp, height.dp).graphicsLayer {
            val p = pose()
            translationX = p.x - size.width / 2f
            translationY = p.y - size.height / 2f
            scaleX = p.scale
            scaleY = p.scale
            rotationZ = p.tilt
            alpha = p.alpha
            // Sans tampon intermédiaire : il rognerait les pastilles qui débordent de la carte
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val flip = pose().flip
                rotationY = flip
                cameraDistance = 16f * density
                alpha = if (flip < 90f) 1f else 0f
            },
        ) { BattleCard(card = card, size = CardSize.DETAIL, width = width.dp) }
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
            val scale = width.dp / CardDimensions.Width
            CutCardBack(
                card.rarity,
                Modifier.requiredSize(CardDimensions.Width, CardDimensions.Width * (height / width)).graphicsLayer {
                    val flip = pose().flip
                    scaleX = scale
                    scaleY = scale
                    rotationY = flip - 180f
                    cameraDistance = 16f * density
                    alpha = if (flip >= 90f) 1f else 0f
                },
                sized = false,
            )
        }
    }
}

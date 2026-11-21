package com.saturne.cut.ui.components.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.screens.packopening.components.CutCardBack
import kotlin.math.min

/**
 * Premiers mots, aux couleurs du « Chanteur de jazz » (1927). Une carte quitte la main où elle se trouve, grossit jusqu'au centre de l'écran, reste
 * lisible [PREMIERS_MOTS_HOLD_MS], puis repart dans l'autre sens, à sa place dans la main.
 * - Capacité de votre camp : la carte vient de la main adverse (en haut), dos visible, et se retourne en 3D (dos de carte de booster).
 * - Capacité adverse : c'est votre carte, que vous connaissez, qui sort de votre main (en bas) face visible : c'est elle que l'adversaire voit.
 */
const val PREMIERS_MOTS_IN_MS = 600
const val PREMIERS_MOTS_HOLD_MS = 4000
const val PREMIERS_MOTS_MILLIS = PREMIERS_MOTS_IN_MS * 2 + PREMIERS_MOTS_HOLD_MS

/** Part de l'aller (0 à 1) où la carte quitte la main, puis où elle se retourne : le départ et le retournement se chevauchent un peu. */
private const val TRAVEL_END = 0.7f
private const val FLIP_START = 0.35f

/** Largeur de la carte révélée, en fraction de la largeur de l'écran. */
private const val REVEAL_WIDTH = 0.6f

/** Hauteur du centre d'une main, en fraction de l'écran : la main adverse déborde un peu du haut, la nôtre est au-dessus de la barre du bas. */
private const val TOP_HAND_Y = 0.01f
private const val BOTTOM_HAND_Y = 0.82f

/** Écart entre deux cartes d'une main, en fraction de la largeur de l'écran (la main du joueur : 3 cartes occupent les trois quarts de l'écran). */
private const val HAND_SPACING = 0.255f
private const val HAND_SPAN = 0.78f
private const val CAMERA_DISTANCE = 14f
private const val SCRIM_ALPHA = 0.62f

/** Avancement (0 à 1) de [x] entre [start] et [end]. */
private fun seg(x: Float, start: Float, end: Float) = ((x - start) / (end - start)).coerceIn(0f, 1f)

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Avancement de la présentation à l'instant [t] : 0 dans la main, 1 révélée ; l'aller et le retour sont symétriques. */
internal fun premiersMotsReveal(t: Float): Float {
    val out = (PREMIERS_MOTS_IN_MS + PREMIERS_MOTS_HOLD_MS).toFloat()
    return if (t < out) seg(t, 0f, PREMIERS_MOTS_IN_MS.toFloat()) else 1f - seg(t, out, out + PREMIERS_MOTS_IN_MS)
}

/** Abscisse du centre de la carte de rang [index] dans une main de [size] cartes, en fraction de la largeur de l'écran. */
internal fun handCardX(index: Int, size: Int): Float {
    val n = size.coerceAtLeast(1)
    return 0.5f + (index.coerceIn(0, n - 1) - (n - 1) / 2f) * min(HAND_SPACING, HAND_SPAN / n)
}

/**
 * Plan de Premiers mots, plein écran, sans toucher. [seen] : la carte révélée, vue de face ; [fromTop] : elle sort de la main adverse (en haut, avec
 * retournement) et non de la nôtre ; [handIndex] et [handSize] : son rang dans cette main. Se rejoue à chaque changement de [key] ; ne montre rien
 * en animations réduites. [frozenProgress] fige l'effet à un instant (0 à 1), pour les aperçus.
 */
@Composable
internal fun PremiersMotsOverlay(
    seen: CardFaceUi?, key: Any?, modifier: Modifier = Modifier, fromTop: Boolean = true, handIndex: Int = 0, handSize: Int = 1,
    frozenProgress: Float? = null, from: HandCardSpot? = null, mythic: MythicDetailUi? = null,
) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(PREMIERS_MOTS_MILLIS, easing = LinearEasing))
        }
    }
    if (seen == null || !(motion || frozenProgress != null)) return
    val reveal: () -> Float = { premiersMotsReveal((frozenProgress ?: progress.value) * PREMIERS_MOTS_MILLIS) }
    // Une carte de notre main est déjà face visible : seul le dos adverse se retourne
    val flips = fromTop
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = SCRIM_ALPHA * smooth(reveal() * 2f))) }) {
        val cardW = maxWidth * REVEAL_WIDTH
        val cardH = cardW * (CardSize.DETAIL.heightDp / CardSize.DETAIL.widthDp)
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // Du centre de l'écran à la place de la carte dans sa main : décalage de la carte quand elle est encore dans la main.
        // Si la place réelle de la carte est connue ([from]), la carte part exactement de là, à sa taille et avec son inclinaison.
        val handDx = (from?.bounds?.center?.x ?: (w * handCardX(handIndex, handSize))) - w / 2f
        val handDy = (from?.bounds?.center?.y ?: (h * (if (fromTop) TOP_HAND_Y else BOTTOM_HAND_Y))) - h / 2f
        val startRotation = from?.rotationDeg ?: 0f
        // Au départ, la carte a la taille d'une carte de la main (ou exactement celle de sa place réelle, en pixels)
        val startScale = if (from != null) from.bounds.width / (cardW.value * density.density) else CardSize.HAND.widthDp / cardW.value
        Box(
            Modifier.align(Alignment.Center).size(cardW, cardH).graphicsLayer {
                val r = reveal()
                val travel = smooth(seg(r, 0f, TRAVEL_END))
                translationX = handDx * (1f - travel)
                translationY = handDy * (1f - travel)
                scaleX = startScale + (1f - startScale) * travel
                scaleY = scaleX
                rotationZ = startRotation * (1f - travel)
                rotationY = if (flips) 180f * smooth(seg(r, FLIP_START, 1f)) else 0f
                cameraDistance = CAMERA_DISTANCE * density.density
                // Sans place réelle, rien n'est dessiné tant que la carte est dans la main : elle ne laisse aucune trace une fois rentrée.
                // Avec une place réelle, la carte est déjà à l'endroit de la vraie carte (cachée dans la main) : elle se voit dès le départ.
                alpha = if (r <= 0f && from == null) 0f else 1f
            },
        ) {
            if (flips) {
                // Dos de carte de booster : visible tant que la carte n'a pas passé la tranche (90°)
                CutCardBack(seen.rarity, Modifier.fillMaxSize().graphicsLayer { alpha = if (rotationBeyondEdge(reveal())) 0f else 1f }, sized = false)
            }
            // Visage : posé à l'envers (180°) quand la carte se retourne, pour se lire à l'endroit une fois passée la tranche
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    rotationY = if (flips) 180f else 0f
                    alpha = if (!flips || rotationBeyondEdge(reveal())) 1f else 0f
                },
            ) {
                BattleCard(card = seen, size = CardSize.DETAIL, width = cardW)
            }
        }
        // Carte mythique : son mythe et son pouvoir s'affichent sous elle
        if (mythic != null) MythicCaption(mythic, cardW, cardH, reveal)
    }
}

/** Mythe (nom de la capacité) et pouvoir (son texte), sous la carte révélée : apparaissent quand la carte est arrivée au centre. */
@Composable
private fun BoxWithConstraintsScope.MythicCaption(mythic: MythicDetailUi, cardW: Dp, cardH: Dp, reveal: () -> Float) {
    Column(
        Modifier.align(Alignment.TopCenter).padding(top = maxHeight / 2 + cardH / 2 + CAPTION_GAP_DP.dp).width(cardW)
            .graphicsLayer { alpha = seg(reveal(), TRAVEL_END, 1f) }
            .clip(RoundedCornerShape(10.dp)).background(Color(0xE6120505)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(mythic.abilityName, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BattleColors.Gold, textAlign = TextAlign.Center)
        Text(mythic.abilityText, fontSize = 14.sp, color = BattleColors.OnDark, textAlign = TextAlign.Center)
    }
}

private const val CAPTION_GAP_DP = 14f

/** Vrai quand la carte a dépassé sa tranche : on lit alors son visage et non plus son dos. */
private fun rotationBeyondEdge(reveal: Float) = 180f * smooth(seg(reveal, FLIP_START, 1f)) > 90f

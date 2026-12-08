package com.saturne.cut.ui.components.battle.effects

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.board.HandCardSpot
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.CutCardBack
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Premiers mots, aux couleurs du « Chanteur de jazz » (1927). Une carte quitte la main où elle se trouve, grossit jusqu'au centre de l'écran, reste
 * lisible [PREMIERS_MOTS_HOLD_MS], puis repart dans l'autre sens, à sa place dans la main.
 * - Capacité de votre camp : la carte vient de la main adverse (en haut), dos visible, et se retourne en 3D (dos de carte de booster).
 * - Capacité adverse : c'est votre carte, que vous connaissez, qui sort de votre main (en bas) face visible : c'est elle que l'adversaire voit.
 */
const val PREMIERS_MOTS_IN_MS = 600
const val PREMIERS_MOTS_HOLD_MS = 4000
const val PREMIERS_MOTS_MILLIS = PREMIERS_MOTS_IN_MS * 2 + PREMIERS_MOTS_HOLD_MS

/**
 * Notre carte, au départ et à l'arrivée : pendant ce court temps, elle se soulève sur place pendant que la vraie carte de la main s'efface (et
 * inversement au retour : la vraie carte revient pendant que celle de l'animation se pose et s'efface). Le passage de l'une à l'autre est un
 * fondu enchaîné, jamais un changement net.
 */
const val PREMIERS_MOTS_LIFT_MS = 120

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
private const val BREATH_AMPLITUDE = 0.012f

/** Part de l'aller où une carte sans place réelle (main adverse, hors écran) apparaît en fondu au lieu de surgir d'un coup. */
private const val FADE_IN_END = 0.12f

/** Fin du soulèvement, en part de l'aller (0 à 1) ; la carte monte de [LIFT_RISE_DP] et grossit de [LIFT_SCALE] avant de partir. */
private const val LIFT_END = PREMIERS_MOTS_LIFT_MS.toFloat() / PREMIERS_MOTS_IN_MS
private const val LIFT_RISE_DP = 8f
private const val LIFT_SCALE = 0.06f

/** Place gardée sous la carte pour le panneau du mythe : la carte et son panneau sont centrés ensemble, et la carte rétrécit si l'écran est bas. */
private const val CAPTION_RESERVE_DP = 150f
private const val EDGE_MARGIN_DP = 24f
private const val CAPTION_WIDTH = 0.86f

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

/**
 * Respiration de la carte pendant qu'elle reste lisible : un léger va-et-vient d'échelle, pour que 4 s d'immobilité ne paraissent pas figées.
 * Vaut exactement 1 quand la carte arrive et quand elle repart : aucun saut entre le déplacement et le maintien.
 */
internal fun premiersMotsBreath(t: Float): Float {
    val inEnd = PREMIERS_MOTS_IN_MS.toFloat()
    if (t <= inEnd || t >= inEnd + PREMIERS_MOTS_HOLD_MS) return 1f
    return 1f + BREATH_AMPLITUDE * sin(2f * PI.toFloat() * (t - inEnd) / PREMIERS_MOTS_HOLD_MS)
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
    frozenProgress: Float? = null, from: HandCardSpot? = null, mythic: MythicDetailUi? = null, onLanding: () -> Unit = {},
) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(0f) }
    val onLandingNow by rememberUpdatedState(onLanding)
    LaunchedEffect(key, frozenProgress) {
        if (motion && frozenProgress == null) {
            progress.snapTo(0f)
            // [onLanding] part [PREMIERS_MOTS_LIFT_MS] avant la fin : la vraie carte de la main revient pendant que celle-ci se pose et s'efface
            val landAt = (PREMIERS_MOTS_MILLIS - PREMIERS_MOTS_LIFT_MS).toFloat() / PREMIERS_MOTS_MILLIS
            progress.animateTo(landAt, tween(PREMIERS_MOTS_MILLIS - PREMIERS_MOTS_LIFT_MS, easing = LinearEasing))
            onLandingNow()
            progress.animateTo(1f, tween(PREMIERS_MOTS_LIFT_MS, easing = LinearEasing))
        }
    }
    if (seen == null || !(motion || frozenProgress != null)) return
    val clock: () -> Float = { (frozenProgress ?: progress.value) * PREMIERS_MOTS_MILLIS }
    val reveal: () -> Float = { premiersMotsReveal(clock()) }
    // Une carte de notre main est déjà face visible : seul le dos adverse se retourne
    val flips = fromTop
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = SCRIM_ALPHA * smooth(reveal() * 2f))) }) {
        // Avec un panneau de mythe, la carte et le panneau sont centrés ensemble : la carte remonte de la moitié de la place du panneau
        val reserve = if (mythic != null) CAPTION_RESERVE_DP.dp else 0.dp
        val ratio = CardSize.DETAIL.heightDp / CardSize.DETAIL.widthDp
        // La carte ne dépasse jamais l'écran, même bas : sa hauteur laisse la place du panneau et une marge
        val cardW = minOf(maxWidth * REVEAL_WIDTH, (maxHeight - reserve - EDGE_MARGIN_DP.dp * 2) / ratio)
        val cardH = cardW * ratio
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val restCenterY = h / 2f - reserve.value * density.density / 2f
        // Du lieu de repos de la carte à la place de la carte dans sa main : décalage de la carte quand elle est encore dans la main.
        // Si la place réelle de la carte est connue ([from]), la carte part exactement de là, à sa taille et avec son inclinaison.
        val handDx = (from?.center?.x ?: (w * handCardX(handIndex, handSize))) - w / 2f
        val handDy = (from?.center?.y ?: (h * (if (fromTop) TOP_HAND_Y else BOTTOM_HAND_Y))) - restCenterY
        val startRotation = from?.rotationDeg ?: 0f
        // Au départ, la carte a la taille d'une carte de la main (ou exactement celle de sa place réelle, en pixels)
        val startScale = if (from != null) from.bounds.width / (cardW.value * density.density) else CardSize.HAND.widthDp / cardW.value
        Box(
            Modifier.align(Alignment.Center).offset(y = -reserve / 2).size(cardW, cardH).graphicsLayer {
                val r = reveal()
                // Notre carte (place réelle connue) se soulève sur place avant de partir ; la carte adverse part tout de suite
                val lift = if (from != null) seg(r, 0f, LIFT_END) else 0f
                val travel = smooth(seg(r, if (from != null) LIFT_END else 0f, TRAVEL_END))
                val lifted = smooth(lift) * (1f - travel)
                translationX = handDx * (1f - travel)
                translationY = handDy * (1f - travel) - LIFT_RISE_DP * density.density * lifted
                scaleX = (startScale + (1f - startScale) * travel) * (1f + LIFT_SCALE * lifted) * premiersMotsBreath(clock())
                scaleY = scaleX
                rotationZ = startRotation * (1f - travel)
                rotationY = if (flips) 180f * smooth(seg(r, FLIP_START, 1f)) else 0f
                cameraDistance = CAMERA_DISTANCE * density.density
                // Avec une place réelle, elle prend le relais de la vraie carte de la main par un fondu enchaîné pendant le soulèvement (et le rend
                // au retour). Sans place réelle (main adverse, hors écran), elle apparaît en fondu au départ et disparaît en fondu au retour.
                alpha = if (from != null) lift else smooth(seg(r, 0f, FADE_IN_END))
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
        if (mythic != null) MythicCaption(mythic, cardH, reserve, reveal)
    }
}

/** Mythe (nom de la capacité) et pouvoir (son texte), sous la carte révélée : apparaissent quand la carte est arrivée au centre. */
@Composable
private fun BoxWithConstraintsScope.MythicCaption(mythic: MythicDetailUi, cardH: Dp, reserve: Dp, reveal: () -> Float) {
    Column(
        Modifier.align(Alignment.TopCenter).padding(top = maxHeight / 2 - reserve / 2 + cardH / 2 + CAPTION_GAP_DP.dp).width(maxWidth * CAPTION_WIDTH)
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

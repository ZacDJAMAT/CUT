package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.components.LegendaryRevealState
import com.saturne.cut.ui.screens.packopening.components.CutCardBack
import com.saturne.cut.ui.screens.packopening.components.DuplicateBadge
import com.saturne.cut.ui.screens.packopening.components.animations.EpicCardFlashOverlay
import com.saturne.cut.ui.screens.packopening.components.animations.HiddenRarityGlow
import com.saturne.cut.ui.screens.packopening.components.animations.LegendaryTint
import com.saturne.cut.ui.screens.packopening.components.animations.RareCardShineAnimation
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealShowsBack
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryReelStrip
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardSurge
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.mythicAuraSeed
import com.saturne.cut.ui.screens.packopening.components.animations.smoothstep
import com.saturne.cut.ui.theme.toPalette
import kotlin.math.abs

/** Les légendaires encore dans la pile restent vides, sans lecteur vidéo. */
private val HiddenCardInStack = LegendaryRevealState(playVideo = false)

/** Inclinaison à partir de laquelle la tranche de la carte apparaît. */
private const val EDGE_MIN_TILT_DEGREES = 2f

/** Les cartes de la pile ont une aura plus discrète, pour que leur somme ne fasse pas un fond blanc. */
private const val STACK_GLOW_SPILL = 0.6f

/** Couches d'une carte de la pile, de l'arrière vers l'avant. */
@Composable
internal fun StackCardLayers(card: CutCardModel, index: Int, scene: RevealScene, isCurrent: Boolean) {
    val controller = scene.controller
    val tilt = scene.tilt
    if (abs(tilt.rotationY.value) > EDGE_MIN_TILT_DEGREES) CardEdge(card.rarity, tilt)

    // Pellicule derrière la carte (visible par la fenêtre de la bobine et au-delà des bords)
    val film = controller.legendary
    if (isCurrent && film != null && film.filmActive) {
        LegendaryReelStrip(
            state = film.revealState,
            scroller = film.scroller,
            progress = { film.filmProgress.value },
            extendedHeight = scene.metrics.reelExtendedHeight,
            burn = controller.mythic?.let { mythic -> { mythic.burnProgress.value } },
        )
    }

    CardFace(card, isCurrent, controller)

    // Embrasement puis décharge rubis de la carte : flash, éclairs rouges, lueur qui pulse (devant la carte)
    val mythic = controller.mythic
    if (isCurrent && mythic != null && mythic.aura) {
        MythicCardSurge(mythicAuraSeed(card.id), scene.auraTime, { mythic.surgeProgress.value }, Modifier.size(CardDimensions.Width, CardDimensions.Height))
    }

    // Lumière qui émane de la carte mythique/légendaire et la rend illisible, jusqu'au début du dézoom
    if (card.rarity.isHiddenRarity()) {
        HiddenRarityGlow(
            seedKey = index,
            tilt = { tilt.fraction },
            spillScale = if (isCurrent) 1f else STACK_GLOW_SPILL,
            alpha = { hiddenGlowAlpha(isCurrent, controller) },
        )
    }

    if (isCurrent && controller.isAnimating) RevealOverlay(controller, card.rarity)
}

/** Tranche de la carte : surépaisseur de la couleur d'accent de la rareté (noire pour mythique/légendaire). */
@Composable
private fun CardEdge(rarity: CardRarity, tilt: StackTilt) {
    // On fait déborder le fond coloré du côté où l'on regarde
    val edgeProtrusion = if (tilt.rotationY.value < 0) 3.dp else (-3).dp
    Box(
        modifier = Modifier
            .width(CardDimensions.Width)
            .aspectRatio(CardDimensions.ASPECT_RATIO)
            .offset(x = edgeProtrusion * abs(tilt.fraction))
            .clip(RoundedCornerShape(CardDimensions.Corner))
            .background(if (rarity.isHiddenRarity()) Color.Black else rarity.toPalette().accent)
    )
}

/** Face de la carte, ou son dos quand la rotation épique le présente au spectateur. */
@Composable
private fun CardFace(card: CutCardModel, isCurrent: Boolean, controller: CardRevealController) {
    val progress = controller.sparkleProgress.value
    if (isCurrent && controller.isEpicRevealing && epicRevealShowsBack(progress)) {
        // Contre-rotation pour que le dos ne soit pas affiché en miroir
        Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
            CutCardBack(rarity = card.rarity)
        }
        return
    }
    val film = controller.legendary?.takeIf { isCurrent && it.filmActive }
    CutCard(
        card = card,
        // Le cadre de la carte s'efface quand la caméra plonge dans la pellicule, et revient au dézoom
        modifier = if (film != null) {
            Modifier.graphicsLayer { alpha = (1f - film.filmProgress.value / 0.2f).coerceIn(0f, 1f) }
        } else Modifier,
        windowCutout = film?.let { { (it.filmProgress.value / 0.25f).coerceIn(0f, 1f) } },
        legendary = when {
            isCurrent -> controller.legendary?.revealState
            card.rarity.isHiddenRarity() -> HiddenCardInStack
            else -> null
        }
    )
}

/** Opacité du chrome qui masque une carte cachée : il s'ouvre sur la pellicule, puis disparaît au dézoom. */
private fun hiddenGlowAlpha(isCurrent: Boolean, controller: CardRevealController): Float {
    val film = controller.legendary
    val glowReveal = film?.glowReveal?.value ?: 0f
    return when {
        !isCurrent -> 1f
        !controller.isAnimating -> 0f
        // Elle s'ouvre sur la pellicule quand la caméra plonge
        controller.isFilmActive -> (1f - smoothstep(0f, 0.25f, film?.filmProgress?.value ?: 0f)) * (1f - glowReveal)
        // Dévoilée dès le début du dézoom, avant la séquence épique
        else -> 1f - glowReveal
    }
}

/** Effet de révélation propre à la rareté, dessiné sur la carte. */
@Composable
private fun RevealOverlay(controller: CardRevealController, rarity: CardRarity) {
    val progress = controller.sparkleProgress.value
    when {
        controller.isEpic -> EpicCardFlashOverlay(progress = progress)
        controller.legendary?.intro == true -> EpicCardFlashOverlay(progress = progress, tint = LegendaryTint)
        controller.isRare -> RareCardShineAnimation(progress = progress, glowColor = rarity.toPalette().accent)
    }
}

/** Badge « DOUBLON » centré sous la carte révélée. */
@Composable
internal fun BoxScope.DuplicateCardBadge(billets: Int, animated: Boolean) {
    DuplicateBadge(
        billets = billets,
        animated = animated,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .offset(y = 14.dp)
    )
}

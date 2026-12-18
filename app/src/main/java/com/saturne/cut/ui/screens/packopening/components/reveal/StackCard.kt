package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealRotationY
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealScale
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelCenterOffsetY
import kotlin.math.roundToInt

/** Décalage horizontal par niveau de profondeur, à inclinaison maximale : les cartes du fond forment un éventail. */
private const val FAN_SHIFT_PX = 12f
private const val DEPTH_SCALE_STEP = 0.005f
private const val CAMERA_DISTANCE = 25f

/** Marge au-dessus de l'écran d'où part la carte mythique qui tombe, en dp. */
private const val MYTHIC_FALL_MARGIN_DP = 20f

/** Carte n° [index] de la pile, avec ses effets ; la carte du dessus porte toute la révélation. */
@Composable
internal fun StackCard(
    card: CutCardModel,
    index: Int,
    scene: RevealScene,
    duplicateBillets: Int?,
    isPointerDown: Boolean,
) {
    val isCurrent = index == scene.currentIndex
    val controller = scene.controller
    val mythic = controller.mythic
    // Écran noir : au-dessus de la pile et du fond, sous la pellicule et la carte actuelle
    if (isCurrent && mythic != null && mythic.blackout) {
        MythicBlackout(mythic, card, scene.metrics)
    }

    val transform = StackCardTransform(scene, depth = index - scene.currentIndex, isCurrent = isCurrent)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(x = transform.offsetX.roundToInt(), y = 0) }
            .graphicsLayer { transform.applyTo(this) }
    ) {
        StackCardLayers(card, index, scene, isCurrent)
        // Badge de doublon : seulement pour une carte déjà possédée, sans interaction ni animation en cours
        if (isCurrent && !isPointerDown && !controller.isAnimating && duplicateBillets != null) {
            DuplicateCardBadge(duplicateBillets, animated = rememberSystemMotionEnabled())
        }
    }
}

/**
 * Position, rotation et échelle d'une carte de la pile : éventail selon l'inclinaison (effet d'épaisseur de TCG Pocket),
 * éjection, rotation épique, zoom sur la pellicule légendaire et chute de la mythique.
 */
private class StackCardTransform(private val scene: RevealScene, depth: Int, private val isCurrent: Boolean) {
    private val controller = scene.controller
    private val rotationY = scene.tilt.rotationY.value
    private val isEpicCardRevealing = isCurrent && controller.isEpicRevealing
    private val epicSpin = if (isEpicCardRevealing) epicRevealRotationY(controller.sparkleProgress.value) else 0f
    private val epicScale = if (isEpicCardRevealing) epicRevealScale(controller.sparkleProgress.value) else 1f
    private val depthScale = 1f - (depth * DEPTH_SCALE_STEP)

    // Quand rotationY < 0 (swipe vers la gauche, on regarde la tranche droite),
    // les cartes à l'arrière se décalent vers la droite (X positif) pour former un éventail.
    val offsetX = depth * FAN_SHIFT_PX * -scene.tilt.fraction +
        (if (isCurrent) controller.ejection.offsetX.value else 0f)

    fun applyTo(layer: GraphicsLayerScope) = with(layer) {
        val zoom = filmZoom()
        // Le zoom se centre sur la bobine (légèrement sous le centre de la carte)
        transformOrigin = if (zoom > 1f) {
            TransformOrigin(0.5f, 0.5f + ReelCenterOffsetY.toPx() / size.height)
        } else TransformOrigin.Center
        if (isCurrent) applyMythicFall()
        this.rotationY = this@StackCardTransform.rotationY + epicSpin
        scaleX = depthScale * epicScale * zoom
        scaleY = depthScale * epicScale * zoom
        cameraDistance = CAMERA_DISTANCE * density
    }

    private fun filmZoom(): Float {
        val film = controller.legendary
        if (!isCurrent || film == null) return 1f
        return 1f + (scene.metrics.reelZoom - 1f) * film.filmProgress.value
    }

    /** Départ juste au-dessus du bord haut de l'écran (carte entièrement hors champ) : elle apparaît tout de suite. */
    private fun GraphicsLayerScope.applyMythicFall() {
        val mythic = controller.mythic ?: return
        alpha = mythic.cardAlpha.value
        val startDistanceDp = scene.metrics.heightDp / 2f + CardDimensions.Height.value / 2f + MYTHIC_FALL_MARGIN_DP
        translationY = -(1f - mythic.fall.value) * startDistanceDp * density
    }
}

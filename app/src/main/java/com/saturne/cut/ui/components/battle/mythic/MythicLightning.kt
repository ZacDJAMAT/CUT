package com.saturne.cut.ui.components.battle.mythic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardSurge
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.SURGE_SETTLED

/**
 * Largeur à laquelle la décharge est dessinée avant d'être réduite à la taille de la carte de combat. Plus étroite que la
 * carte à collectionner (240 dp) : sur les petites cartes du plateau, les éclairs restent ainsi assez épais pour se voir.
 */
private val LIGHTNING_REFERENCE_WIDTH = 170.dp

/**
 * Éclairs rubis d'une carte de combat mythique : la décharge installée du jeu à collectionner, aux proportions et aux
 * coins de la carte de combat. À poser par-dessus la carte, à sa taille. [motion] faux : image fixe.
 */
@Composable
internal fun MythicLightning(seed: Float, corner: Dp, motion: Boolean, modifier: Modifier = Modifier) {
    val time = rememberMythicTime(active = true, motion = motion)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val scale = maxWidth / LIGHTNING_REFERENCE_WIDTH
        Box(
            Modifier
                .requiredSize(LIGHTNING_REFERENCE_WIDTH, maxHeight / scale)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            MythicCardSurge(seed, time, { SURGE_SETTLED }, Modifier.matchParentSize(), corner = corner / scale)
        }
    }
}

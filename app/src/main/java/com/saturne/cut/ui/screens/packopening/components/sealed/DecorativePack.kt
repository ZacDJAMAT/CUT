package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.BoosterPackTemplate
import com.saturne.cut.ui.components.BoosterStyle

/**
 * Sachet affiché pendant l'attente de la recharge : rien n'est tiré, il ne s'ouvre pas et ne réagit à aucun geste. Il
 * flotte à la place exacte du vrai sachet au repos (même géométrie, mêmes horloges [motion]) : quand un pack revient,
 * le vrai sachet le remplace sans le moindre saut. Muet pour TalkBack, les boutons grisés annoncent l'attente.
 *
 * @param style logo du dernier pack ouvert
 * @param restingBottomInset bas du conteneur recouvert par la barre des boutons, comme pour le vrai sachet
 */
@Composable
internal fun DecorativeSealedPack(motion: PackMotion, restingBottomInset: Dp, style: BoosterStyle, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize().clearAndSetSemantics {}) {
        // Même hauteur figée que le vrai sachet : la position de repos ne dépend que d'elle et de la barre
        val referenceHeight = remember(constraints.maxWidth) { constraints.maxHeight.toFloat() }
        val geometry = remember(constraints, referenceHeight, density, restingBottomInset) {
            val container = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
            // Jamais approché : la marge latérale de l'approche ne sert pas
            density.packGeometry(container, referenceHeight, sideSafe = 0.dp, restingBottomInset)
        }
        BoosterPackTemplate(
            style = style,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    translationY = geometry.translationY(focus = 0f, bob = motion.bobPx(this))
                    rotationZ = motion.swayDegrees()
                },
        )
    }
}

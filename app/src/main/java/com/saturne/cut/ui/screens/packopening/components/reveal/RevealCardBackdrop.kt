package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.data.repository.CardDetailsRepository
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.BACKDROP_FADE_IN_MS
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.rememberGyroscopeParallax

/**
 * URL de l'image horizontale d'une légendaire ou d'une mythique, la même que dans l'aperçu de la carte ; null pour les autres raretés, tant que
 * TMDB n'a pas répondu, hors ligne ou sans image. Demandée dès que la carte arrive en haut de la pile.
 */
@Composable
internal fun rememberCardBackdropUrl(card: CutCardModel?): String? {
    val loaded by produceState<Pair<String, String?>?>(initialValue = null, card) {
        if (card != null && card.rarity.isHiddenRarity()) {
            value = card.id to TmdbNetworkClient.buildBackdropUrl(CardDetailsRepository.load(card)?.backdropPath)
        }
    }
    // L'image de la carte précédente ne passe jamais derrière la suivante
    return loaded?.takeIf { it.first == card?.id }?.second
}

/**
 * Fond de la pile pour la légendaire ou la mythique révélée ([visible]) : image voilée de noir, en parallaxe avec le téléphone, jusque sous les barres système. Elle se dissipe en fondu quand on passe à la carte suivante.
 */
@Composable
internal fun RevealCardBackdrop(url: String?, visible: Boolean) {
    // Gardés pendant le fondu de sortie, alors que la carte du dessus a déjà changé
    var shown by remember { mutableStateOf<String?>(null) }
    if (visible && url != null) shown = url

    val density = LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density)
    val bottom = WindowInsets.navigationBars.getBottom(density)
    val motion = rememberSystemMotionEnabled()

    // Apparition déjà fondue par l'image elle-même
    AnimatedVisibility(
        visible = visible && url != null,
        modifier = Modifier.bleedVertically(top, bottom),
        enter = EnterTransition.None,
        exit = fadeOut(tween(BACKDROP_FADE_IN_MS, easing = FastOutSlowInEasing)),
    ) {
        shown?.let { shownUrl ->
            LegendaryBackdrop(
                backdropUrl = shownUrl,
                // Lissage nul quand les animations sont réduites : l'image reste immobile
                parallax = rememberGyroscopeParallax(smoothing = if (motion) 0.08f else 0f),
            )
        }
    }
}

/** Occupe la place du parent, débordant de [top] pixels au-dessus et [bottom] au-dessous. */
private fun Modifier.bleedVertically(top: Int, bottom: Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, constraints.maxHeight + top + bottom))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, -top) }
}

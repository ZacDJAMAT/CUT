package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.screens.packopening.PackPhase
import kotlinx.coroutines.flow.collectLatest

/**
 * Fond à symboles de la révélation, tenu au niveau de l'écran pour survivre au passage au récapitulatif le temps de
 * s'effacer.
 *
 * @property state opacités des couches, pour le dessin.
 * @property onBackgroundChange cible signalée par la pile ([ReportRevealBackground]).
 */
@Stable
internal class RevealBackground(val state: RevealBackgroundState) {
    /** Dernière cible signalée par la pile ; lue seulement par le pilotage du fondu, jamais en composition. */
    var reported: RevealBackgroundTarget by mutableStateOf(RevealBackgroundTarget.None)
        private set

    val onBackgroundChange: (RevealBackgroundTarget) -> Unit = { reported = it }

    /** Oublie la cible du pack précédent : sa dernière couleur ne doit pas monter une image au début du suivant. */
    fun reset() {
        reported = RevealBackgroundTarget.None
    }
}

/**
 * Fond de la révélation piloté par la phase : affiché seulement en révélation (la sortie du sachet en fait partie : le
 * fond y monte déjà aux couleurs de la première carte), effacé partout ailleurs. Les changements de cible sont suivis
 * hors composition : un fondu ne recompose ni l'écran ni la pile.
 */
@Composable
internal fun rememberRevealBackground(phase: PackPhase): RevealBackground {
    val background = remember { RevealBackground(RevealBackgroundState()) }
    val currentPhase by rememberUpdatedState(phase)
    LaunchedEffect(phase) {
        if (phase == PackPhase.SEALED_PACK) background.reset()
    }
    LaunchedEffect(background) {
        snapshotFlow { if (currentPhase == PackPhase.CARD_REVEAL) background.reported else RevealBackgroundTarget.None }
            .collectLatest(background.state::show)
    }
    return background
}

/**
 * Signale le fond voulu derrière la pile. Dès que la carte du dessus part, c'est déjà celui de la suivante : le fondu
 * accompagne l'éjection. Suivi hors composition : une éjection ne recompose pas la pile.
 */
@Composable
internal fun ReportRevealBackground(
    pack: BoosterPackResult,
    currentIndex: Int,
    controller: CardRevealController,
    isAutoSkipping: Boolean,
    onBackgroundChange: (RevealBackgroundTarget) -> Unit,
) {
    val rarities = remember(pack) { pack.cards.map { it.rarity } }
    val autoSkipping by rememberUpdatedState(isAutoSkipping)
    val onChange by rememberUpdatedState(onBackgroundChange)
    LaunchedEffect(controller, rarities) {
        snapshotFlow {
            revealBackgroundTarget(backgroundRarity(rarities, currentIndex, controller.ejection.isEjecting), autoSkipping)
        }.collect { onChange(it) }
    }
}

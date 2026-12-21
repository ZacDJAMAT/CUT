package com.saturne.cut.ui.screens.packopening

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.tutorial.TutorialTarget
import com.saturne.cut.ui.components.boosterStyle
import com.saturne.cut.ui.screens.packopening.components.sealed.DecorativeSealedPack
import com.saturne.cut.ui.screens.packopening.components.sealed.rememberPackMotion
import com.saturne.cut.ui.screens.tutorial.tutorialTarget

/** Rappels du sachet scellé (voir `SealedBoosterPackView`) et du bouton du bas. */
internal class SealedStageCallbacks(
    val onCutTick: () -> Unit,
    val onCut: () -> Unit,
    val onOpened: (skipped: Boolean) -> Unit,
    val onExited: () -> Unit,
    val onFocusChange: (Boolean) -> Unit,
    val onOpen: () -> Unit,
)

/**
 * Le sachet au repos et le bouton du bas. Sachet prêt : le vrai sachet, à couper ; sans pack : un sachet décoratif,
 * sans contenu ni geste, à la même place, sous le bouton grisé. Le sachet reste composé pendant sa sortie, par-dessus la pile de cartes.
 *
 * @param revealPack pack (ou groupe fusionné) révélé : sa meilleure carte colore la lumière de l'ouverture
 * @param bundleSize packs ouverts par la découpe : les autres s'empilent derrière le sachet du premier plan
 * @param tier niveau du pack : donne la couleur du logo du sachet, de la pile et du sachet décoratif
 * @param focusRequested l'écran demande l'approche du sachet [pack] (bouton ou groupe prêt)
 * @param showBar la barre est montrée (sachet ni approché ni en sortie)
 */
@Composable
internal fun BoxScope.SealedStage(
    phase: PackPhase,
    pack: BoosterPackResult?,
    revealPack: BoosterPackResult?,
    bundleSize: Int,
    tier: PackTier,
    isPackExiting: Boolean,
    focusRequested: Boolean,
    actions: PackActions,
    showBar: Boolean,
    callbacks: SealedStageCallbacks,
) {
    // Partagées par le sachet décoratif et le vrai : un pack qui revient prend la place exacte du décor, sans saut
    val motion = rememberPackMotion()
    // La barre est là dès que le sachet est au repos : constante, pour ne pas déplacer le sachet quand elle se cache
    val restingBottomInset = PACK_ACTION_BAR_HEIGHT_DP
    val style = tier.boosterStyle()
    if (pack != null && (phase == PackPhase.SEALED_PACK || isPackExiting)) {
        SealedPackLayer(
            pack = pack,
            bestRarity = (revealPack ?: pack).packGlowRarity,
            focusRequested = focusRequested,
            packCount = bundleSize,
            motion = motion,
            restingBottomInset = restingBottomInset,
            style = style,
            onCutTick = callbacks.onCutTick,
            onCut = callbacks.onCut,
            onOpened = callbacks.onOpened,
            onExited = callbacks.onExited,
            onFocusChange = callbacks.onFocusChange,
            // Le sachet montré par le tutoriel (packs de bienvenue)
            restingPackModifier = Modifier.tutorialTarget(TutorialTarget.SEALED_PACK),
        )
    } else if (phase == PackPhase.RECHARGING) {
        DecorativeSealedPack(motion, restingBottomInset, style)
    }
    if (showBar && actions.visible) {
        PackActionBar(actions, callbacks.onOpen, Modifier.align(Alignment.BottomCenter))
    }
}

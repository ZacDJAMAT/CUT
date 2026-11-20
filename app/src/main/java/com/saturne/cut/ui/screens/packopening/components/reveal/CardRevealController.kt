package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.CoroutineScope

/** Les raretés mythique et légendaire sont masquées par la lumière et indiscernables avant la révélation. */
internal fun CardRarity.isHiddenRarity() = this == CardRarity.LEGENDARY || this == CardRarity.MYTHIC

/**
 * État de la révélation de la carte du dessus de la pile. Une instance par carte : tout repart de zéro quand la pile avance.
 *
 * Les mythiques jouent la séquence des légendaires ([legendary]), mais la pellicule brûle avant le dézoom et la carte tombe
 * en brisant du verre ([mythic]).
 */
@Stable
internal class CardRevealController(card: CutCardModel?, scope: CoroutineScope) {
    private val rarity = card?.rarity
    val isEpic = rarity == CardRarity.EPIC
    val isRare = rarity == CardRarity.RARE
    val isLegendary = rarity?.isHiddenRarity() == true
    val isMythic = rarity == CardRarity.MYTHIC
    val isSpecial = isEpic || isRare || isLegendary

    /** Progression linéaire (0..1) des effets de révélation (brillance rare, séquence épique). */
    val sparkleProgress = Animatable(0f)

    /**
     * Vrai dès la première frame d'une carte spéciale (et pas seulement quand l'animation démarre) : sinon le chrome qui masque
     * une carte légendaire/mythique disparaît une frame, laissant voir la carte vide, avant de revenir.
     */
    var isAnimating by mutableStateOf(isSpecial)

    val legendary: LegendaryFilmAnimation? = if (isLegendary && card != null) LegendaryFilmAnimation(card, scope) else null
    val mythic: MythicFallAnimation? = if (isMythic) MythicFallAnimation(scope) else null
    val ejection = CardEjection()

    /** Vrai pendant la séquence épique (de la carte épique, ou dorée de la légendaire qui suit la pellicule). */
    val isEpicRevealing: Boolean
        get() = (isEpic || legendary?.intro == true) && isAnimating

    val isFilmActive: Boolean
        get() = legendary?.filmActive == true

    /** Pendant la pellicule légendaire, les appuis servent à la sauter (triple appui). */
    val isInFilmPhase: Boolean
        get() = isAnimating && legendary != null && !legendary.intro
}

package com.saturne.cut.domain.gacha.model

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

/**
 * Résultat complet de l'ouverture d'un booster.
 */
data class BoosterPackResult(
    /** Cartes du pack, triées par rareté croissante. */
    val cards: List<CutCardModel>,
    /** Couleur de l'aura du sachet scellé : la meilleure rareté du pack. */
    val packGlowRarity: CardRarity,
    val isGodPack: Boolean,
    val updatedState: PlayerGachaState
)

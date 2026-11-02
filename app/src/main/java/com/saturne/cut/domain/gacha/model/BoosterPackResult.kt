package com.saturne.cut.domain.gacha.model

import com.saturne.cut.domain.model.CardRarity

/**
 * Résultat complet de l'ouverture d'un booster.
 */
data class BoosterPackResult(
    val slots: List<DrawnCardSlot>,
    val packGlowRarity: CardRarity,
    val isGodPack: Boolean,
    val updatedState: PlayerGachaState
)

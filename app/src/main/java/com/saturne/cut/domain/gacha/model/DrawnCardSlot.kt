package com.saturne.cut.domain.gacha.model

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

/**
 * Une carte contenue dans le booster.
 */
data class DrawnCardSlot(
    val card: CutCardModel,
    val startsFaceDown: Boolean = false,
    val hasUpgradeGlitch: Boolean = false,
    val fakeInitialRarity: CardRarity = CardRarity.COMMON
)

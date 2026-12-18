package com.saturne.cut.domain.wallet

import com.saturne.cut.domain.model.CardRarity

/** Billets gagnés quand une carte tirée est déjà possédée (doublon), selon sa rareté. Source unique des montants. */
object DuplicateReward {
    fun billets(rarity: CardRarity): Int = when (rarity) {
        CardRarity.COMMON -> 50
        CardRarity.RARE -> 100
        CardRarity.EPIC -> 250
        CardRarity.LEGENDARY -> 500
        CardRarity.MYTHIC -> 1000
    }
}

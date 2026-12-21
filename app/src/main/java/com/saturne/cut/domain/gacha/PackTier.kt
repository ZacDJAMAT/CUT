package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity

/**
 * Niveau d'un pack : sa table de rareté par carte et la rareté minimale garantie (la dernière carte la reçoit si aucune
 * ne l'atteint). Les packs gratuits sont Standard.
 */
enum class PackTier(internal val table: RarityTable, val guaranteed: CardRarity) {
    STANDARD(RarityTable.STANDARD, CardRarity.RARE),
    GOLD(RarityTable.GOLD, CardRarity.EPIC),
    DIAMOND(RarityTable.DIAMOND, CardRarity.EPIC),
    RUBY(RarityTable.RUBY, CardRarity.LEGENDARY),
}

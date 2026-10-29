package com.saturne.cut.ui.screens

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

enum class SortOption {
    ALPHABETICAL,
    RELEASE_YEAR,
    NOTORIETY_SCORE_DESC,
    NOTORIETY_SCORE_ASC,
    RARITY_DESC,
    RARITY_ASC
}

data class GalleryFilterState(
    val selectedKinds: Set<CardKind> = emptySet(),
    val selectedRarities: Set<CardRarity> = emptySet(),
    val sortOption: SortOption = SortOption.NOTORIETY_SCORE_DESC,
    val showNotorietyScore: Boolean = false
)
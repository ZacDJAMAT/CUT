package com.saturne.cut.ui.screens.gallery

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

enum class SortOption {
    ALPHABETICAL,
    RELEASE_YEAR,
    NOTORIETY_SCORE_DESC,
    NOTORIETY_SCORE_ASC,
    RARITY_DESC,
    RARITY_ASC
}

enum class ActiveBottomSheet {
    NONE,
    FILTERS,
    SORT
}

data class GalleryFilterState(
    val selectedKinds: Set<CardKind> = emptySet(),
    val selectedRarities: Set<CardRarity> = emptySet(),
    val sortOption: SortOption = SortOption.NOTORIETY_SCORE_DESC,
    val showNotorietyScore: Boolean = false
)

data class GalleryCard(
    val card: CutCardModel,
    val count: Int
)

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Success(val cards: List<GalleryCard>) : GalleryUiState
    data class Error(val message: String) : GalleryUiState
}
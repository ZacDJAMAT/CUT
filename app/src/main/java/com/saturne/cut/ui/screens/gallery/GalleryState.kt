package com.saturne.cut.ui.screens.gallery

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

const val ALL_CARDS_PAGE_SIZE = 26

enum class SortOption {
    ALPHABETICAL,
    RELEASE_YEAR,
    NOTORIETY_SCORE_DESC,
    NOTORIETY_SCORE_ASC,
    RARITY_DESC,
    RARITY_ASC,
    /** Cartes obtenues le plus récemment en premier (collection uniquement). */
    ACQUIRED_RECENT,
    /** Cartes obtenues il y a le plus longtemps en premier (collection uniquement). */
    ACQUIRED_OLDEST;

    /** Tri sur la date d'obtention : n'a de sens que pour les cartes possédées. */
    val needsCollection: Boolean get() = this == ACQUIRED_RECENT || this == ACQUIRED_OLDEST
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
    val showNotorietyScore: Boolean = false,
    /** Si vrai, affiche toutes les cartes du jeu (les non possédées sont assombries). */
    val showAllCards: Boolean = false
)

data class GalleryCard(
    val card: CutCardModel,
    val count: Int,
    /** Date d'obtention (ms), null si la carte n'est pas possédée. */
    val acquiredAt: Long? = null
) {
    val owned: Boolean get() = count > 0
}

/** Critères de recherche appliqués au catalogue complet. */
data class CatalogCriteria(
    val query: String,
    val filters: GalleryFilterState
)

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Success(val cards: List<GalleryCard>) : GalleryUiState
    /** Mode "toutes les cartes" : les pages sont chargées à la demande par le pager. */
    data class AllCards(
        val criteria: CatalogCriteria,
        val totalCount: Int,
        val pageSize: Int = ALL_CARDS_PAGE_SIZE
    ) : GalleryUiState {
        val pageCount: Int get() = ((totalCount + pageSize - 1) / pageSize).coerceAtLeast(1)
    }
    data class Error(val message: String) : GalleryUiState
}

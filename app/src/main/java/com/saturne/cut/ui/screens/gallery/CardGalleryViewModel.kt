package com.saturne.cut.ui.screens.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.local.user.CollectedCardEntity
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
class CardGalleryViewModel(
    application: android.app.Application
) : androidx.lifecycle.AndroidViewModel(application) {

    private val catalogRepository = LocalCardRepository(application)
    private val collectionRepository = CollectionRepository(application)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _filterState = MutableStateFlow(GalleryFilterState())
    val filterState = _filterState.asStateFlow()

    private val _uiState = MutableStateFlow<GalleryUiState>(GalleryUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private var lastRawResult: List<CutCardModel> = emptyList()

    init {
        viewModelScope.launch {
            combine(
                _searchQuery.debounce(400L).distinctUntilChanged(),
                _filterState
            ) { query, filters ->
                fetchAndApplyFilters(query, filters)
            }.collect()
        }
    }

    fun onSearchQueryChange(newQuery: String) { _searchQuery.value = newQuery }

    fun toggleKindFilter(kind: CardKind) {
        val current = _filterState.value.selectedKinds
        val newSet = if (current.contains(kind)) current - kind else current + kind
        _filterState.value = _filterState.value.copy(selectedKinds = newSet)
    }

    fun toggleRarityFilter(rarity: CardRarity) {
        val current = _filterState.value.selectedRarities
        val newSet = if (current.contains(rarity)) current - rarity else current + rarity
        _filterState.value = _filterState.value.copy(selectedRarities = newSet)
    }

    fun setSortOption(option: SortOption) {
        _filterState.value = _filterState.value.copy(sortOption = option)
    }

    fun toggleNotorietyScore() {
        val current = _filterState.value.showNotorietyScore
        _filterState.value = _filterState.value.copy(showNotorietyScore = !current)
    }

    fun clearFilters() {
        _filterState.value = _filterState.value.copy(
            selectedKinds = emptySet(),
            selectedRarities = emptySet()
        )
    }

    // Force une ré-interrogation de la base de données
    fun refresh() {
        // Obsolete
    }

    private suspend fun fetchAndApplyFilters(query: String, filters: GalleryFilterState, forceFetch: Boolean = false) {
        _uiState.value = GalleryUiState.Loading

        collectionRepository.observeFilteredCollection(
            query = query,
            selectedKinds = filters.selectedKinds,
            selectedRarities = filters.selectedRarities,
            sortBy = when (filters.sortOption) {
                SortOption.ALPHABETICAL -> "recent" // Fallback pour simplifier
                SortOption.RELEASE_YEAR -> "recent"
                SortOption.NOTORIETY_SCORE_DESC -> "score"
                SortOption.NOTORIETY_SCORE_ASC -> "score"
                SortOption.RARITY_DESC -> "score"
                SortOption.RARITY_ASC -> "score"
            }
        ).collect { collectedEntities ->
            // Hydratation via le catalogue
            val ids = collectedEntities.map { it.id.toIntOrNull() ?: 0 }
            val hydratedCards = catalogRepository.getCardsBySqlIds(ids)
            
            // Map pour la galerie (ajoute count et garde l'ordre)
            val finalCards = collectedEntities.mapNotNull { entity ->
                val card = hydratedCards.find { it.id == entity.id }
                if (card != null) {
                    GalleryCard(
                        card = card,
                        count = entity.count
                    )
                } else null
            }
            
            _uiState.value = GalleryUiState.Success(finalCards)
        }
    }
}
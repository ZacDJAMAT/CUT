package com.saturne.cut.ui.screens.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
class CardGalleryViewModel(
    private val repository: LocalCardRepository
) : ViewModel() {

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
        viewModelScope.launch {
            fetchAndApplyFilters(_searchQuery.value, _filterState.value, forceFetch = true)
        }
    }

    private suspend fun fetchAndApplyFilters(query: String, filters: GalleryFilterState, forceFetch: Boolean = false) {
        _uiState.value = GalleryUiState.Loading

        // On interroge directement le repository avec les critères complets
        repository.getCards(
            query = query,
            selectedKinds = filters.selectedKinds,
            selectedRarities = filters.selectedRarities
        ).onSuccess { cards ->
            // Le tri (Tri alphabétique, score, rareté) s'applique sur les résultats retournés par la BDD
            val sortedList = when (filters.sortOption) {
                SortOption.ALPHABETICAL -> cards.sortedBy { it.name }
                SortOption.RELEASE_YEAR -> cards.sortedByDescending { it.subtitle?.toIntOrNull() ?: 0 }
                SortOption.NOTORIETY_SCORE_DESC -> cards.sortedByDescending { it.notorietyScore ?: -1.0 }
                SortOption.NOTORIETY_SCORE_ASC -> cards.sortedBy { it.notorietyScore ?: Double.MAX_VALUE }
                SortOption.RARITY_DESC -> cards.sortedByDescending { it.rarity.ordinal }
                SortOption.RARITY_ASC -> cards.sortedBy { it.rarity.ordinal }
            }
            _uiState.value = GalleryUiState.Success(sortedList)
        }.onFailure { error ->
            _uiState.value = GalleryUiState.Error(error.localizedMessage ?: "Erreur BDD")
        }
    }
}
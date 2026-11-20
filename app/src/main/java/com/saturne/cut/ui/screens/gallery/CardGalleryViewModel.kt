package com.saturne.cut.ui.screens.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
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

    /** Incrémenté par [refresh] pour relancer le chargement (bouton « Réessayer »). */
    private val _reloadTrigger = MutableStateFlow(0)

    /** Progression de la collection ; null tant que le catalogue n'a pas été compté. */
    val progress: StateFlow<CollectionProgress?> = _reloadTrigger
        .flatMapLatest {
            flow { emit(catalogRepository.catalogGroupCounts()) }
                .flatMapLatest { catalogCounts -> collectionRepository.observeProgress(catalogCounts) }
                .catch { emit(CollectionProgress.EMPTY) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            combine(
                _searchQuery.debounce(400L).distinctUntilChanged(),
                _filterState,
                _reloadTrigger
            ) { query, filters, _ -> query to filters }
                .collectLatest { (query, filters) ->
                    if (filters.showAllCards) {
                        loadAllCardsMode(query, filters)
                    } else {
                        fetchAndApplyFilters(query, filters)
                    }
                }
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

    fun clearRarityFilters() {
        _filterState.value = _filterState.value.copy(selectedRarities = emptySet())
    }

    fun clearFilters() {
        _filterState.value = _filterState.value.copy(
            selectedKinds = emptySet(),
            selectedRarities = emptySet()
        )
    }

    /** Relance le chargement après une erreur. */
    fun refresh() {
        _reloadTrigger.value++
    }

    fun setShowAllCards(showAll: Boolean) {
        _filterState.value = _filterState.value.copy(showAllCards = showAll)
    }

    private fun SortOption.toCatalogSort(): String = when (this) {
        SortOption.ALPHABETICAL -> "alpha"
        SortOption.RELEASE_YEAR -> "year"
        SortOption.NOTORIETY_SCORE_DESC -> "score_desc"
        SortOption.NOTORIETY_SCORE_ASC -> "score_asc"
        SortOption.RARITY_DESC -> "rarity_desc"
        SortOption.RARITY_ASC -> "rarity_asc"
        // Pas de date d'obtention dans le catalogue : on retombe sur la notoriété
        SortOption.ACQUIRED_RECENT, SortOption.ACQUIRED_OLDEST -> "score_desc"
    }

    /** Clé de tri de la collection : celles du catalogue, plus les dates d'obtention. */
    private fun SortOption.toCollectionSort(): String = when (this) {
        SortOption.ACQUIRED_RECENT -> "recent"
        SortOption.ACQUIRED_OLDEST -> "oldest"
        else -> toCatalogSort()
    }

    /** Mode "toutes les cartes" : on ne charge que le total, les pages sont chargées à la demande. */
    private suspend fun loadAllCardsMode(query: String, filters: GalleryFilterState) {
        _uiState.value = GalleryUiState.Loading
        try {
            val total = catalogRepository.countCatalogCards(query, filters.selectedKinds, filters.selectedRarities)
            _uiState.value = GalleryUiState.AllCards(
                criteria = CatalogCriteria(query, filters),
                totalCount = total
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value = GalleryUiState.Error(e.localizedMessage ?: "Erreur inconnue")
        }
    }

    /**
     * Flux d'une page de 25 cartes du catalogue complet, avec le nombre d'exemplaires possédés
     * (0 = non possédée). Se met à jour quand la collection change.
     */
    fun observeCatalogPage(criteria: CatalogCriteria, page: Int): Flow<List<GalleryCard>> =
        collectionRepository.observeTotalCardCount().map {
            val filters = criteria.filters
            val cards = catalogRepository.getCatalogPage(
                query = criteria.query,
                selectedKinds = filters.selectedKinds,
                selectedRarities = filters.selectedRarities,
                sortBy = filters.sortOption.toCatalogSort(),
                limit = ALL_CARDS_PAGE_SIZE,
                offset = page * ALL_CARDS_PAGE_SIZE
            )
            val owned = collectionRepository.getOwnedForIds(cards.map { it.id })
            cards.map { GalleryCard(card = it, count = owned[it.id]?.count ?: 0, acquiredAt = owned[it.id]?.acquiredAt) }
        }

    private suspend fun fetchAndApplyFilters(query: String, filters: GalleryFilterState) {
        _uiState.value = GalleryUiState.Loading

        collectionRepository.observeFilteredCollection(
            query = query,
            selectedKinds = filters.selectedKinds,
            selectedRarities = filters.selectedRarities,
            sortBy = filters.sortOption.toCollectionSort()
        ).collect { collectedEntities ->
            // Hydratation via le catalogue
            val ids = collectedEntities.map { it.id.toIntOrNull() ?: 0 }
            val hydratedById = catalogRepository.getCardsBySqlIds(ids).associateBy { it.id }
            
            // Map pour la galerie (ajoute count et garde l'ordre)
            val finalCards = collectedEntities.mapNotNull { entity ->
                val card = hydratedById[entity.id]
                if (card != null) {
                    GalleryCard(
                        card = card,
                        count = entity.count,
                        acquiredAt = entity.acquiredAt
                    )
                } else null
            }.filter { filters.selectedKinds.isEmpty() || it.card.kind in filters.selectedKinds }
            // ^ la base utilisateur ne distingue pas acteur et réalisateur (même media_type) : on affine ici sur le type hydraté
            
            _uiState.value = GalleryUiState.Success(finalCards)
        }
    }
}
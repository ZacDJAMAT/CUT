package com.saturne.cut.ui.screens.gallery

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

/** Délai de saisie avant de relancer la recherche. */
private const val SEARCH_DEBOUNCE_MS = 400L

/** Durée pendant laquelle la progression reste partagée sans abonné (rotation). */
private const val PROGRESS_SHARING_TIMEOUT_MS = 5_000L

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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(PROGRESS_SHARING_TIMEOUT_MS), null)

    init {
        viewModelScope.launch {
            combine(
                // Une recherche effacée s'applique tout de suite : pas d'attente avant de retrouver toute la liste
                _searchQuery.debounce { if (it.isBlank()) 0L else SEARCH_DEBOUNCE_MS }.distinctUntilChanged(),
                _filterState,
                _reloadTrigger
            ) { query, filters, _ -> query to filters }
                .collectLatest { (query, filters) ->
                    _uiState.update { it.whileReloading(filters.showAllCards) }
                    if (filters.showAllCards) {
                        _uiState.value = loadCatalogTotal(CatalogCriteria(query, filters), ::countCatalogCards)
                    } else {
                        observeCollection(query, filters).collect { _uiState.value = it }
                    }
                }
        }
    }

    fun onSearchQueryChange(newQuery: String) { _searchQuery.value = newQuery }

    /** Retire ou ajoute un type (puces de l'en-tête). */
    fun toggleKindFilter(kind: CardKind) {
        _filterState.update { it.copy(selectedKinds = it.selectedKinds.toggled(kind)) }
    }

    /** Retire ou ajoute une rareté (puces de l'en-tête). */
    fun toggleRarityFilter(rarity: CardRarity) {
        _filterState.update { it.copy(selectedRarities = it.selectedRarities.toggled(rarity)) }
    }

    /** Applique le tri validé dans la feuille « Trier ». */
    fun applySort(sort: SortOption) {
        _filterState.update { it.withSort(sort) }
    }

    /** Sortie de l'état « Aucun résultat » : recherche vidée et réglages remis à zéro. */
    fun clearSearchAndFilters() {
        _searchQuery.value = ""
        _filterState.update { it.cleared() }
    }

    /** Relance le chargement après une erreur. */
    fun refresh() {
        _reloadTrigger.update { it + 1 }
    }

    fun setShowAllCards(showAll: Boolean) {
        _filterState.update { it.copy(showAllCards = showAll) }
    }

    private suspend fun countCatalogCards(criteria: CatalogCriteria): Int =
        catalogRepository.countCatalogCards(criteria.query, criteria.filters.selectedKinds, criteria.filters.selectedRarities)

    /** Clé de tri des repositories ; le catalogue ne reçoit jamais de tri par date grâce à [GalleryFilterState.effectiveSort]. */
    private fun SortOption.toSortKey(): String = when (this) {
        SortOption.ALPHABETICAL -> "alpha"
        SortOption.RELEASE_YEAR -> "year"
        SortOption.NOTORIETY_SCORE_DESC -> "score_desc"
        SortOption.NOTORIETY_SCORE_ASC -> "score_asc"
        SortOption.RARITY_DESC -> "rarity_desc"
        SortOption.RARITY_ASC -> "rarity_asc"
        SortOption.ACQUIRED_RECENT -> "recent"
        SortOption.ACQUIRED_OLDEST -> "oldest"
    }

    /**
     * Flux d'une page de cartes du catalogue complet, chacune marquée possédée ou non.
     * Se met à jour quand la collection change ; un échec de lecture devient [GalleryPage.Failed].
     */
    fun observeCatalogPage(criteria: CatalogCriteria, page: Int): Flow<GalleryPage> =
        collectionRepository.observeTotalCardCount().map {
            val filters = criteria.filters
            val cards = catalogRepository.getCatalogPage(
                query = criteria.query,
                selectedKinds = filters.selectedKinds,
                selectedRarities = filters.selectedRarities,
                sortBy = filters.effectiveSort().toSortKey(),
                limit = ALL_CARDS_PAGE_SIZE,
                offset = page * ALL_CARDS_PAGE_SIZE
            )
            val owned = collectionRepository.getOwnedForIds(cards.map { it.id })
            cards.map { GalleryCard(card = it, owned = (owned[it.id]?.count ?: 0) > 0) }
        }.toPageStates()

    /** Mode « Ma collection » : cartes possédées hydratées via le catalogue, en suivant la collection. */
    private fun observeCollection(query: String, filters: GalleryFilterState): Flow<GalleryUiState> =
        collectionRepository.observeFilteredCollection(
            query = query,
            selectedKinds = filters.selectedKinds,
            selectedRarities = filters.selectedRarities,
            sortBy = filters.effectiveSort().toSortKey()
        ).map { collectedEntities ->
            val ids = collectedEntities.map { it.id.toIntOrNull() ?: 0 }
            val hydratedById = catalogRepository.getCardsBySqlIds(ids).associateBy { it.id }
            // L'ordre de la collection est gardé ; une carte absente du catalogue est ignorée
            collectedEntities.mapNotNull { entity -> hydratedById[entity.id]?.let { GalleryCard(card = it, owned = entity.count > 0) } }
                // La base utilisateur ne distingue pas acteur et réalisateur (même media_type) : on affine ici sur le type hydraté
                .filter { filters.selectedKinds.isEmpty() || it.card.kind in filters.selectedKinds }
        }.toGalleryStates(CatalogCriteria(query, filters))
}

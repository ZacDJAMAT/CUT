package com.saturne.cut.ui.screens.deck

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.cardKind
import com.saturne.cut.data.local.toBattleDef
import com.saturne.cut.data.local.toDeckCard
import com.saturne.cut.data.local.user.DeckEntity
import com.saturne.cut.data.repository.DeckRepository
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.deck.DeckBuilder
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.card.CardDetailUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Le deck affiché, qui est aussi celui avec lequel on joue : son numéro, ses cartes, et s'il est prêt pour une partie. */
data class ActiveDeckStatus(val number: Int, val filled: Int, val ready: Boolean)

/** Decks complets du joueur, prêts pour la partie ; [activeId] : le deck choisi s'il est complet, null sinon. */
data class PlayableDecks(val decks: List<NamedDeck>, val activeId: String?, val active: ActiveDeckStatus?)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class DeckViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeckRepository(application)

    private val filter = MutableStateFlow(DeckFilter())
    private val locked = MutableStateFlow(LockedPage())
    private var lockedJob: Job? = null
    /** La section « À débloquer » est ouverte : tant qu'elle est fermée, on ne lit pas ses cartes. */
    private var lockedOpen = false

    private val decks = repository.observeDecks().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val ownedIds = MutableStateFlow<Set<Int>?>(null)

    /** Cartes possédées du catalogue, par coût puis par titre. */
    private val ownedCards = MutableStateFlow<List<CardEntity>?>(null)

    /** Deck en cours de construction automatique, null si aucun. */
    private val buildingDeckId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<DeckUiState> = combine(
        decks, ownedCards, filter, locked,
    ) { deckList, owned, currentFilter, lockedPage -> Input(deckList, owned, currentFilter, lockedPage) }
        .mapLatest(::toUiState)
        // Le calcul (cartes, filtres, règles de chaque carte) ne tourne pas sur le fil principal
        .flowOn(Dispatchers.Default)
        // Ajouté après le calcul : démarrer ou finir une construction ne refait pas toute la page
        .combine(buildingDeckId) { state, building ->
            if (building == null) state
            else state.copy(canAutoBuild = false, isAutoBuilding = building == state.selectedDeck?.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeckUiState())

    private val _detail = MutableStateFlow<CardDetailUi?>(null)
    /** Fiche ouverte par un appui long, la même qu'en combat. */
    val detail: StateFlow<CardDetailUi?> = _detail.asStateFlow()

    val playable: StateFlow<PlayableDecks?> = repository.observeDecks()
        .mapLatest { list ->
            val ready = list.mapIndexedNotNull { index, deck -> repository.toBattleDeck(deck, index + 1) }
            val activeIndex = list.indexOfFirst { it.isActive }
            val active = list.getOrNull(activeIndex)
            val activeId = active?.let { DeckRepository.playerDeckId(it.id) }?.takeIf { id -> ready.any { it.id == id } }
            PlayableDecks(
                ready, activeId,
                active?.let { ActiveDeckStatus(activeIndex + 1, it.cardIdList().size.coerceAtMost(DeckStructure.SIZE), activeId != null) },
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { repository.ensureDecks() }
        viewModelScope.launch {
            repository.observeOwnedCards().collect { collected ->
                val ids = collected.mapNotNull { it.id.toIntOrNull() }.toSet()
                // Un doublon change la collection sans changer les cartes possédées : rien à recharger
                if (ids == ownedIds.value) return@collect
                ownedIds.value = ids
                ownedCards.value = repository.cards(ids).values
                    .filter { it.cost != null }
                    .sortedWith(compareBy<CardEntity> { it.cost }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
                reloadLocked()
            }
        }
        viewModelScope.launch {
            filter.debounce { if (it.query.isEmpty()) 0L else 300L }.distinctUntilChanged().collect { reloadLocked() }
        }
    }

    // --- Decks -----------------------------------------------------------------------------

    /** Affiche ce deck (onglet touché) : c'est aussi celui avec lequel on jouera. */
    fun onSelectDeck(id: Long) {
        if (uiState.value.selectedDeck?.id == id) return
        viewModelScope.launch { repository.setActive(id) }
    }

    /** Complète le deck affiché ; un second appui pendant le calcul est ignoré. */
    fun onAutoBuild() {
        val deck = uiState.value.selectedDeck ?: return
        if (!buildingDeckId.compareAndSet(null, deck.id)) return
        viewModelScope.launch {
            try {
                // Une petite collection se calcule en un clin d'œil : sans durée minimale, le spinner ne ferait que clignoter
                val minimum = launch { delay(MIN_BUILD_MILLIS) }
                repository.autoBuild(deck.id)
                minimum.join()
            } finally {
                buildingDeckId.value = null
            }
        }
    }

    fun onClearDeck() {
        val deck = uiState.value.selectedDeck ?: return
        viewModelScope.launch { repository.clear(deck.id) }
    }

    fun onAddCard(cardId: Int) {
        val deck = uiState.value.selectedDeck ?: return
        viewModelScope.launch { repository.addCard(deck.id, cardId) }
    }

    fun onRemoveCard(cardId: Int) {
        val deck = uiState.value.selectedDeck ?: return
        viewModelScope.launch { repository.removeCard(deck.id, cardId) }
    }

    /** Remplace [outId], dans le deck affiché, par la carte [cardId] de la collection. */
    fun onReplaceCard(outId: Int, cardId: Int) {
        val deck = uiState.value.selectedDeck ?: return
        viewModelScope.launch { repository.replaceCard(deck.id, outId, cardId) }
    }

    // --- Fiche d'une carte -----------------------------------------------------------------

    /** Fiche d'une carte : sa saga et son casting sont ceux du deck ouvert. */
    fun onShowDetail(cardId: Int) {
        val deckIds = uiState.value.selectedDeck?.cardIds.orEmpty()
        val owned = ownedIds.value.orEmpty()
        viewModelScope.launch {
            val ids = (deckIds + cardId).toList()
            val entities = repository.cards(ids)
            val links = repository.castingLinks(ids)
            fun entry(id: Int): DeckDetailEntry? {
                val entity = entities[id] ?: return null
                val def = entity.toBattleDef(castingWorkIds = links[id].orEmpty()) ?: return null
                return DeckDetailEntry(toItem(entity), def, entity.releaseYear)
            }
            val card = entry(cardId) ?: return@launch
            val location = when {
                cardId in deckIds -> DECK_LOCATION
                cardId !in owned -> LOCKED_LOCATION
                else -> null
            }
            _detail.value = deckCardDetail(card, (deckIds - cardId).mapNotNull(::entry), location, RealBattleConfig.WITH_ROOMS)
        }
    }

    fun onDismissDetail() {
        _detail.value = null
    }

    // --- Filtres et cartes à débloquer -------------------------------------------------------

    fun onQueryChange(query: String) = filter.update { it.copy(query = query) }

    /** Onglet de type : allume ou éteint ce type, plusieurs peuvent être allumés ; null (« Tout ») les éteint tous. */
    fun onToggleType(type: DeckTypeFilter?) = filter.update {
        it.copy(types = if (type == null) emptySet() else if (type in it.types) it.types - type else it.types + type)
    }

    /** Orbe de coût : allume ou éteint ce coût exact, plusieurs peuvent être allumés. */
    fun onToggleCost(cost: Int) = filter.update { it.copy(costs = if (cost in it.costs) it.costs - cost else it.costs + cost) }

    fun onClearFilters() = filter.update { it.copy(query = "", types = emptySet(), costs = emptySet()) }

    fun onNextSort() = filter.update { it.copy(sort = it.sort.next()) }

    fun onToggleSortDirection() = filter.update { it.copy(ascending = !it.ascending) }

    /** Toucher une case vide : n'affiche que les cartes qui y entrent, c'est-à-dire de son type et de son coût ou moins. */
    fun onSlotFilter(isPerson: Boolean, maxCost: Int) = filter.update {
        it.copy(
            types = if (isPerson) setOf(DeckTypeFilter.PERSONS) else setOf(DeckTypeFilter.FILMS, DeckTypeFilter.SERIES),
            costs = (1..DeckRules.costBucket(maxCost)).toSet(),
        )
    }

    private fun reloadLocked() {
        lockedJob?.cancel()
        locked.value = LockedPage()
        if (lockedOpen) loadMoreLocked()
    }

    fun onLockedOpenChange(open: Boolean) {
        lockedOpen = open
        if (open && locked.value.cards.isEmpty()) loadMoreLocked()
    }

    /** Charge la suite des cartes à débloquer ; sans effet si un chargement est en cours ou si tout est lu. */
    fun loadMoreLocked() {
        val owned = ownedIds.value ?: return
        if (lockedJob?.isActive == true || locked.value.exhausted) return
        val current = filter.value
        lockedJob = viewModelScope.launch {
            var page = locked.value
            val found = ArrayList<CardEntity>()
            // Les cartes possédées sont retirées après lecture : on continue tant que la tranche est trop maigre
            while (found.size < LOCKED_STEP && !page.exhausted) {
                val raw = repository.catalogPage(current.query, current.types.map { it.mediaType }, current.costMask(), page.offset, LOCKED_PAGE)
                found += raw.filter { it.id !in owned }
                page = page.copy(offset = page.offset + raw.size, exhausted = raw.size < LOCKED_PAGE)
            }
            locked.value = page.copy(cards = locked.value.cards + found)
        }
    }

    // --- Mise en forme ----------------------------------------------------------------------

    private data class Input(
        val decks: List<DeckEntity>?,
        val owned: List<CardEntity>?,
        val filter: DeckFilter,
        val locked: LockedPage,
    )

    private suspend fun toUiState(input: Input): DeckUiState {
        val deckList = input.decks ?: return DeckUiState(filter = input.filter)
        val owned = input.owned ?: return DeckUiState(filter = input.filter)
        val cards = repository.cards(deckList.flatMap { it.cardIdList() })
        val summaries = deckList.mapIndexed { index, deck ->
            summarize(deck.id, index + 1, deck.isActive, deck.cardIdList().mapNotNull { cards[it] }.map(::toItem))
        }
        val summary = summaries.firstOrNull { it.isActive } ?: summaries.firstOrNull()
        val shown = owned.map(::toItem)
            .filter { input.filter.matches(it) }
            // Les cartes déjà dans le deck passent après les autres : le haut de la liste ne montre que ce qu'on peut encore ajouter
            .sortedWith(compareBy<DeckCardItem> { summary != null && it.id in summary.cardIds }.then(input.filter.sort.comparator(input.filter.ascending)))
        return DeckUiState(
            isLoading = false,
            decks = summaries,
            selectedDeck = summary,
            owned = shown,
            ownedTotal = owned.size,
            locked = input.locked.cards.map(::toItem),
            lockedExhausted = input.locked.exhausted,
            filter = input.filter,
            canAutoBuild = summary != null &&
                DeckBuilder.canComplete(summary.cards.map { it.rules }, owned.mapNotNull { it.toDeckCard() }),
        )
    }

    private fun toItem(card: CardEntity) = DeckCardItem(
        rules = requireNotNull(card.toDeckCard()) { "carte sans coût : ${card.id}" },
        title = card.title,
        kind = card.cardKind(),
        rarity = CardRarity.entries[card.rarityId - 1],
        posterPath = card.imagePath,
        atk = card.atk,
        pv = card.pv,
        bonus = if (card.cardKind() == CardKind.DIRECTOR) card.directorBonus else card.actorBonus,
    )

    private data class LockedPage(val cards: List<CardEntity> = emptyList(), val offset: Int = 0, val exhausted: Boolean = false)

    private companion object {
        const val LOCKED_PAGE = 120
        const val LOCKED_STEP = 40
        const val MIN_BUILD_MILLIS = 500L
    }
}

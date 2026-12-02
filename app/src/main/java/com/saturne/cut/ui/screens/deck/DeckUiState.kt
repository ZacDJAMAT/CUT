package com.saturne.cut.ui.screens.deck

import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Carte affichée dans la construction de deck. [bonus] : celui de la spécialité d'une personne. */
data class DeckCardItem(
    val rules: DeckCard,
    val title: String,
    val kind: CardKind,
    val rarity: CardRarity,
    val posterPath: String?,
    val atk: Int? = null,
    val pv: Int? = null,
    val bonus: Int? = null,
) {
    val id: Int get() = rules.id

    /** Ce qui compte pour le tri par ATK ou PV : les stats d'un film, le bonus d'une personne dans sa stat. */
    val attack: Int get() = atk ?: if (kind == CardKind.ACTOR) bonus ?: 0 else 0
    val health: Int get() = pv ?: if (kind == CardKind.DIRECTOR) bonus ?: 0 else 0
}

/** Un deck : [slots] suit [DeckStructure.slots] ; [unplaced] : cartes qui ne respectent plus la structure. [number] : de 1 à 5. */
data class DeckSummary(
    val id: Long,
    val number: Int,
    /** Le deck affiché, qui est aussi celui avec lequel on joue. */
    val isActive: Boolean,
    val slots: List<DeckCardItem?>,
    val unplaced: List<DeckCardItem>,
    val isComplete: Boolean,
) {
    val cards: List<DeckCardItem> = slots.filterNotNull() + unplaced
    val filled: Int get() = slots.count { it != null }
    val cardIds: Set<Int> = cards.mapTo(HashSet()) { it.id }
    val averageCost: Double = DeckRules.averageCost(cards.map { it.rules })
}

internal fun summarize(id: Long, number: Int, isActive: Boolean, cards: List<DeckCardItem>): DeckSummary {
    val layout = DeckRules.layout(cards.map { it.rules })
    val byId = cards.associateBy { it.id }
    return DeckSummary(
        id, number, isActive,
        slots = layout.slots.map { card -> card?.let { byId.getValue(it.id) } },
        unplaced = layout.unplaced.map { byId.getValue(it.id) },
        isComplete = layout.isComplete,
    )
}

enum class DeckTypeFilter(val label: String, val persons: Int) {
    ALL("TOUT", -1),
    FILMS("FILMS", 0),
    PERSONS("CASTING", 1),
}

/** Tri de la collection : le coût et le nom vont du petit au grand, le reste du plus fort au plus faible. */
enum class DeckSort(val label: String) {
    COST("COÛT"),
    RARITY("RARETÉ"),
    ATK("ATK"),
    PV("PV"),
    NAME("NOM");

    fun comparator(): Comparator<DeckCardItem> = when (this) {
        COST -> compareBy<DeckCardItem> { it.rules.cost }.thenByDescending { it.rarity }
        RARITY -> compareByDescending<DeckCardItem> { it.rarity }.thenBy { it.rules.cost }
        ATK -> compareByDescending<DeckCardItem> { it.attack }.thenBy { it.rules.cost }
        PV -> compareByDescending<DeckCardItem> { it.health }.thenBy { it.rules.cost }
        NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
    }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }.thenBy { it.id }
}

/**
 * [costs] : coûts **exacts** montrés, de 1 à [DeckStructure.COST_FILTER_MAX] (le dernier regroupe les coûts plus grands) ; vide :
 * tous les coûts. [onlyFit] : cache les cartes qui ne peuvent plus entrer dans le deck affiché.
 */
data class DeckFilter(
    val query: String = "",
    val type: DeckTypeFilter = DeckTypeFilter.ALL,
    val costs: Set<Int> = emptySet(),
    val onlyFit: Boolean = false,
    val sort: DeckSort = DeckSort.COST,
) {
    /** Les coûts demandés au catalogue, un bit par pastille (le bit 5 pour « 5 et plus ») ; 0 : tous. */
    fun costMask(): Int = costs.fold(0) { mask, cost -> mask or (1 shl DeckRules.costBucket(cost)) }

    /** Vrai si une recherche, un type ou un coût restreint la collection (le tri et « compatibles » ne comptent pas). */
    val isRestricting: Boolean get() = query.isNotBlank() || type != DeckTypeFilter.ALL || costs.isNotEmpty()

    fun matches(card: DeckCardItem): Boolean =
        (query.isBlank() || card.title.contains(query.trim(), ignoreCase = true)) &&
            (type == DeckTypeFilter.ALL || card.rules.isPerson == (type == DeckTypeFilter.PERSONS)) &&
            (costs.isEmpty() || DeckRules.costBucket(card.rules.cost) in costs)
}

data class DeckUiState(
    val isLoading: Boolean = true,
    /** Les 5 decks, dans l'ordre des onglets. */
    val decks: List<DeckSummary> = emptyList(),
    /** Le deck affiché dans l'éditeur. */
    val selectedDeck: DeckSummary? = null,
    /** Cartes possédées après filtres et tri. */
    val owned: List<DeckCardItem> = emptyList(),
    val ownedTotal: Int = 0,
    /** Cartes à débloquer déjà chargées. */
    val locked: List<DeckCardItem> = emptyList(),
    val lockedExhausted: Boolean = false,
    val filter: DeckFilter = DeckFilter(),
)

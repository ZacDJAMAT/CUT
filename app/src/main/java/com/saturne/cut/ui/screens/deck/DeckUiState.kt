package com.saturne.cut.ui.screens.deck

import com.saturne.cut.data.local.MediaTypeCode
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

/** Un type de carte qu'on peut montrer ; [mediaTypes] : ses codes dans le catalogue. */
enum class DeckTypeFilter(val label: String, val mediaType: Int) {
    FILMS("FILMS", MediaTypeCode.MOVIE),
    SERIES("SÉRIES", MediaTypeCode.TV),
    PERSONS("CASTING", MediaTypeCode.PERSON);

    fun accepts(kind: CardKind): Boolean = when (this) {
        FILMS -> kind == CardKind.MOVIE
        SERIES -> kind == CardKind.SERIES
        PERSONS -> kind.isPerson
    }
}

/** Critère de tri de la collection ; le sens est donné à part. */
enum class DeckSort(val label: String) {
    COST("COÛT"),
    RARITY("RARETÉ"),
    ATK("ATK"),
    PV("PV"),
    NAME("NOM");

    /** Le critère suivant, en boucle : le bouton de tri avance d'un cran à chaque appui. */
    fun next(): DeckSort = entries[(ordinal + 1) % entries.size]

    /** [ascending] ne retourne que le critère choisi : à égalité, l'ordre reste par coût, titre puis identifiant. */
    fun comparator(ascending: Boolean): Comparator<DeckCardItem> {
        val key: Comparator<DeckCardItem> = when (this) {
            COST -> compareBy { it.rules.cost }
            RARITY -> compareBy { it.rarity }
            ATK -> compareBy { it.attack }
            PV -> compareBy { it.health }
            NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        }
        return (if (ascending) key else key.reversed())
            .thenBy { it.rules.cost }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }.thenBy { it.id }
    }
}

/**
 * [types] et [costs] : ce qui est montré, à choix multiple ; vide : tout. [costs] contient des coûts **exacts**, de 1 à
 * [DeckStructure.COST_FILTER_MAX] (le dernier regroupe les coûts plus grands).
 */
data class DeckFilter(
    val query: String = "",
    val types: Set<DeckTypeFilter> = emptySet(),
    val costs: Set<Int> = emptySet(),
    val sort: DeckSort = DeckSort.COST,
    val ascending: Boolean = true,
) {
    /** Les coûts demandés au catalogue, un bit par orbe (le bit 5 pour « 5 et plus ») ; 0 : tous. */
    fun costMask(): Int = costs.fold(0) { mask, cost -> mask or (1 shl DeckRules.costBucket(cost)) }

    /** Vrai si une recherche, un type ou un coût restreint la collection (le tri ne compte pas). */
    val isRestricting: Boolean get() = query.isNotBlank() || types.isNotEmpty() || costs.isNotEmpty()

    fun matches(card: DeckCardItem): Boolean =
        (query.isBlank() || card.title.contains(query.trim(), ignoreCase = true)) &&
            (types.isEmpty() || types.any { it.accepts(card.kind) }) &&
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
    /** Le deck affiché a des cases libres que la collection peut toutes remplir. */
    val canAutoBuild: Boolean = false,
    /** Le deck affiché est en cours de construction automatique. */
    val isAutoBuilding: Boolean = false,
)

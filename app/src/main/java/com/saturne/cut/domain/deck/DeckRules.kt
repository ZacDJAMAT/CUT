package com.saturne.cut.domain.deck

/**
 * Structure d'un deck : 12 emplacements à **coût maximum** (une carte d'un coût inférieur y entre aussi), une seule copie de
 * chaque carte. CineClap/02-regles/composition-decks.md. Toutes les valeurs se règlent ici.
 */
object DeckStructure {
    /** Coût maximum des 8 cases de films et séries. */
    val FILM_MAX_COSTS: List<Int> = listOf(1, 1, 2, 2, 3, 3, 4, 5)

    /** Coût maximum des 4 cases de personnes. */
    val PERSON_MAX_COSTS: List<Int> = listOf(2, 2, 3, 4)

    /** Les 12 cases, films puis personnes. */
    val slots: List<DeckSlot> =
        FILM_MAX_COSTS.map { DeckSlot(isPerson = false, maxCost = it) } + PERSON_MAX_COSTS.map { DeckSlot(isPerson = true, maxCost = it) }

    val SIZE: Int = slots.size

    const val MAX_DECKS = 5
    const val MAX_MYTHICS = 1

    /** Coût d'une mythique que la plus grosse case de films accepte en plus de son coût maximum. */
    const val FINALE_MYTHIC_COST = 6

    /** Le filtre de coût regroupe tout ce qui coûte [COST_FILTER_MAX] ou plus dans sa dernière pastille (« 5+ »). */
    const val COST_FILTER_MAX = 5
}

data class DeckSlot(val isPerson: Boolean, val maxCost: Int)

/** Ce que les règles de deck ont besoin de savoir d'une carte. [id] : identifiant de la base. */
data class DeckCard(val id: Int, val isPerson: Boolean, val cost: Int, val isMythic: Boolean)

/** Pourquoi une carte ne peut pas rejoindre un deck. */
enum class DeckAddError {
    ALREADY_IN_DECK,
    TOO_MANY_MYTHICS,
    /** Aucune case de la structure n'accepte ce coût, même dans un deck vide. */
    COST_NOT_ALLOWED,
    /** Les cases qui acceptent ce coût sont toutes prises. */
    NO_FREE_SLOT,
}

/** Cartes d'un deck rangées dans les cases : [slots] suit [DeckStructure.slots], [unplaced] ne respecte plus la structure. */
data class DeckLayout(val slots: List<DeckCard?>, val unplaced: List<DeckCard>) {
    val filled: Int get() = slots.count { it != null }
    val isComplete: Boolean get() = unplaced.isEmpty() && filled == DeckStructure.SIZE
}

object DeckRules {

    /**
     * Range les cartes dans les cases. Les moins chères d'abord, chacune dans la plus petite case libre qui l'accepte : les
     * plafonds étant emboîtés, ce rangement place toutes les cartes dès qu'un rangement complet existe. Une mythique au-delà
     * de [DeckStructure.MAX_MYTHICS] ou un doublon reste hors des cases.
     */
    fun layout(cards: List<DeckCard>): DeckLayout {
        val slots = arrayOfNulls<DeckCard>(DeckStructure.SIZE)
        val unplaced = ArrayList<DeckCard>()
        val seen = HashSet<Int>()
        var mythics = 0
        for (card in cards.sortedWith(compareBy({ requiredCeiling(it) }, { it.cost }, { it.id }))) {
            val allowed = seen.add(card.id) && (!card.isMythic || mythics < DeckStructure.MAX_MYTHICS)
            val index = if (!allowed) -1 else freeSlotFor(card, slots)
            if (index < 0) {
                unplaced += card
            } else {
                slots[index] = card
                if (card.isMythic) mythics++
            }
        }
        return DeckLayout(slots.toList(), unplaced)
    }

    /** Null si [card] peut rejoindre [deck], sinon la raison du refus. */
    fun addError(deck: List<DeckCard>, card: DeckCard): DeckAddError? = when {
        deck.any { it.id == card.id } -> DeckAddError.ALREADY_IN_DECK
        DeckStructure.slots.none { accepts(it, card) } -> DeckAddError.COST_NOT_ALLOWED
        card.isMythic && deck.count { it.isMythic } >= DeckStructure.MAX_MYTHICS -> DeckAddError.TOO_MANY_MYTHICS
        layout(deck + card).unplaced.size > layout(deck).unplaced.size -> DeckAddError.NO_FREE_SLOT
        else -> null
    }

    fun accepts(slot: DeckSlot, card: DeckCard): Boolean = slot.isPerson == card.isPerson && requiredCeiling(card) <= slot.maxCost

    /** Plafond de case qu'il faut à la carte : son coût, sauf la mythique de coût 6 qui entre dans la plus grosse case de films. */
    private fun requiredCeiling(card: DeckCard): Int =
        if (card.isMythic && !card.isPerson && card.cost == DeckStructure.FINALE_MYTHIC_COST) DeckStructure.FILM_MAX_COSTS.max() else card.cost

    /** Coût moyen des cartes du deck, 0 pour un deck vide. */
    fun averageCost(cards: List<DeckCard>): Double = if (cards.isEmpty()) 0.0 else cards.sumOf { it.cost }.toDouble() / cards.size

    /**
     * Les cartes de [deck] qu'on peut retirer pour y faire entrer [card] : celles dont le départ lève le refus. Vide si [card] est
     * déjà dans le deck, ou si aucune case de la structure ne l'accepte, même vide.
     */
    fun replaceableBy(deck: List<DeckCard>, card: DeckCard): List<DeckCard> =
        if (deck.any { it.id == card.id }) emptyList() else deck.filter { out -> addError(deck - out, card) == null }

    /** Le deck après avoir remplacé [out] par [card], ou null si la structure ne l'accepte pas. */
    fun replace(deck: List<DeckCard>, out: DeckCard, card: DeckCard): List<DeckCard>? {
        val rest = deck.filter { it.id != out.id }
        return if (rest.size == deck.size || addError(rest, card) != null) null else rest + card
    }

    /** Pastille de coût (1 à [DeckStructure.COST_FILTER_MAX]) où se range une carte de ce coût. */
    fun costBucket(cost: Int): Int = cost.coerceIn(0, DeckStructure.COST_FILTER_MAX)

    private fun freeSlotFor(card: DeckCard, slots: Array<DeckCard?>): Int {
        var best = -1
        DeckStructure.slots.forEachIndexed { i, slot ->
            if (slots[i] == null && accepts(slot, card) && (best < 0 || slot.maxCost < DeckStructure.slots[best].maxCost)) best = i
        }
        return best
    }
}

package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Carte du faux catalogue des tests de packs de départ. */
data class CatalogCard(val id: Int, val rarity: CardRarity, val kind: CardKind, val cost: Int) {
    fun toDeckCard() = DeckCard(id, kind.isPerson, cost, isMythic = rarity == CardRarity.MYTHIC)
}

/** Faux catalogue aux coûts du vrai (commune 1-2, rare 2-3, épique 3-4, légendaire 4-5), [perGroup] cartes par rareté, type et coût. */
class StarterCatalog(perGroup: Int) {
    val cards: List<CatalogCard> = buildList {
        for (rarity in CardRarity.entries) for (kind in CardKind.entries) for (cost in costRange(rarity)) {
            repeat(perGroup) { add(CatalogCard(size + 1, rarity, kind, cost)) }
        }
    }
    val byId: Map<Int, CatalogCard> = cards.associateBy { it.id }
    val pool: Map<CardRarity, List<Int>> = cards.groupBy({ it.rarity }, { it.id })

    fun candidates(slot: StarterSlot): List<Int> = cards
        .filter { it.rarity == slot.rarity && it.kind == slot.kind && it.cost <= (slot.maxCost ?: Int.MAX_VALUE) }
        .map { it.id }

    companion object {
        fun costRange(rarity: CardRarity): IntRange = when (rarity) {
            CardRarity.COMMON -> 1..2
            CardRarity.RARE -> 2..3
            CardRarity.EPIC -> 3..4
            CardRarity.LEGENDARY -> 4..5
            CardRarity.MYTHIC -> 2..6
        }

        /** Coût le plus haut qu'une case peut donner. */
        fun worstCost(slot: StarterSlot): Int = minOf(slot.maxCost ?: Int.MAX_VALUE, costRange(slot.rarity).last)
    }
}

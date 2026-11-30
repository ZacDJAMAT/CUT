package com.saturne.cut.domain.collection

import com.saturne.cut.domain.model.CardRarity

/** Famille de cartes telle que stockée en base (`media_type`) : les acteurs et réalisateurs sont réunis en « personnes ». */
enum class CollectionCategory(val label: String, val mediaType: Int) {
    MOVIE("Films", mediaType = 0),
    SERIES("Séries", mediaType = 1),
    PERSON("Personnes", mediaType = 2)
}

/** Nombre de cartes distinctes pour un couple rareté / catégorie, tel que compté en base. */
data class CardGroupCount(
    val rarityId: Int,
    val mediaType: Int,
    val count: Int
)

/** Cartes possédées (distinctes, doublons exclus) sur le total disponible. */
data class Tally(val owned: Int, val total: Int) {
    /** Avancement entre 0 et 1 ; 0 si rien à collectionner. */
    val fraction: Float get() = if (total <= 0) 0f else (owned.toFloat() / total).coerceIn(0f, 1f)
    val complete: Boolean get() = total > 0 && owned >= total
}

data class CollectionProgress(
    val overall: Tally,
    val byRarity: Map<CardRarity, Tally>,
    val byCategory: Map<CollectionCategory, Tally>
) {
    companion object {
        val EMPTY = of(owned = emptyList(), catalog = emptyList())

        /**
         * @param owned cartes possédées, groupées par rareté et catégorie
         * @param catalog toutes les cartes du jeu, groupées de la même façon
         * Les lignes dont la rareté ou la catégorie est inconnue sont ignorées.
         * Le « possédé » est borné au total du catalogue (une carte retirée du catalogue ne fait pas dépasser 100 %).
         */
        fun of(owned: List<CardGroupCount>, catalog: List<CardGroupCount>): CollectionProgress {
            val ownedByCell = owned.sumByCell()
            val totalByCell = catalog.sumByCell()

            fun tally(match: (rarityId: Int, mediaType: Int) -> Boolean): Tally {
                var o = 0
                var t = 0
                for ((cell, total) in totalByCell) {
                    if (!match(cell.first, cell.second)) continue
                    t += total
                    o += minOf(ownedByCell[cell] ?: 0, total)
                }
                return Tally(o, t)
            }

            return CollectionProgress(
                overall = tally { _, _ -> true },
                byRarity = CardRarity.entries.associateWith { rarity ->
                    tally { rarityId, _ -> rarityId == rarity.ordinal + 1 }
                },
                byCategory = CollectionCategory.entries.associateWith { category ->
                    tally { _, mediaType -> mediaType == category.mediaType }
                }
            )
        }

        private fun List<CardGroupCount>.sumByCell(): Map<Pair<Int, Int>, Int> =
            groupingBy { it.rarityId to it.mediaType }.fold(0) { acc, row -> acc + row.count }
    }
}

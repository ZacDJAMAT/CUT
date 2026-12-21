package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity
import kotlin.random.Random

/**
 * Table de tirage d'une rareté : un jet sur 100 est comparé aux seuils cumulés, dans l'ordre ;
 * au-delà du dernier seuil, on obtient [fallback].
 */
internal class RarityTable(
    private val thresholds: List<Pair<Float, CardRarity>>,
    private val fallback: CardRarity
) {
    fun roll(random: Random): CardRarity {
        val roll = random.nextFloat() * FULL_ROLL_PERCENT
        return thresholds.firstOrNull { (limit, _) -> roll < limit }?.second ?: fallback
    }

    /**
     * Table sans [removed] : retirer un seuil fait tomber sa part dans la rareté juste en dessous (le seuil suivant, ou
     * [fallback]), sans recalcul flottant. Un [fallback] retiré cède sa place à la rareté restante juste en dessous.
     */
    fun without(removed: Set<CardRarity>): RarityTable {
        val newFallback = if (fallback in removed) {
            CardRarity.entries.filter { it < fallback && it !in removed }.maxOrNull()
                ?: throw IllegalArgumentException("Aucune rareté sous $fallback pour reprendre sa part")
        } else fallback
        return RarityTable(thresholds.filterNot { (_, rarity) -> rarity in removed }, newFallback)
    }

    /**
     * Chance de chaque rareté en pourcentage, de la Mythique à la Commune, 0 % compris : déduite des seuils, c'est ce
     * que [roll] donne réellement, pour l'affichage.
     */
    fun chancesPercent(): Map<CardRarity, Float> {
        val chances = LinkedHashMap<CardRarity, Float>()
        CardRarity.entries.sortedDescending().forEach { chances[it] = 0f }
        var previousLimit = 0f
        thresholds.forEach { (limit, rarity) ->
            chances[rarity] = chances.getValue(rarity) + (limit - previousLimit)
            previousLimit = limit
        }
        chances[fallback] = chances.getValue(fallback) + (FULL_ROLL_PERCENT - previousLimit)
        return chances
    }

    companion object {
        /** Étendue d'un jet : les seuils sont des pourcentages cumulés. */
        private const val FULL_ROLL_PERCENT = 100f

        // Seuils cumulés écrits en dur (pas de somme calculée) : un écart d'ulp changerait des tirages.

        /** Pack Standard : 0,1 % Mythique, 0,9 % Légendaire, 7,75 % Épique, 21,25 % Rare, 70 % Commune. */
        val STANDARD = RarityTable(
            thresholds = listOf(
                0.1f to CardRarity.MYTHIC,
                1.00f to CardRarity.LEGENDARY,
                8.75f to CardRarity.EPIC,
                30.0f to CardRarity.RARE,
            ),
            fallback = CardRarity.COMMON
        )

        /** Pack Or : 0,25 % Mythique, 2,25 % Légendaire, 15 % Épique, 32,5 % Rare, 50 % Commune. */
        val GOLD = RarityTable(
            thresholds = listOf(
                0.25f to CardRarity.MYTHIC,
                2.5f to CardRarity.LEGENDARY,
                17.5f to CardRarity.EPIC,
                50.0f to CardRarity.RARE,
            ),
            fallback = CardRarity.COMMON
        )

        /** Pack Diamant : 0,5 % Mythique, 4,5 % Légendaire, 25 % Épique, 40 % Rare, 30 % Commune. */
        val DIAMOND = RarityTable(
            thresholds = listOf(
                0.5f to CardRarity.MYTHIC,
                5.0f to CardRarity.LEGENDARY,
                30.0f to CardRarity.EPIC,
                70.0f to CardRarity.RARE,
            ),
            fallback = CardRarity.COMMON
        )

        /** Pack Rubis : 1 % Mythique, 9 % Légendaire, 35 % Épique, 40 % Rare, 15 % Commune. */
        val RUBY = RarityTable(
            thresholds = listOf(
                1.0f to CardRarity.MYTHIC,
                10.0f to CardRarity.LEGENDARY,
                45.0f to CardRarity.EPIC,
                85.0f to CardRarity.RARE,
            ),
            fallback = CardRarity.COMMON
        )

        /** God pack, commun à tous les packs : uniquement Épique ou mieux. */
        val GOD_PACK = RarityTable(
            thresholds = listOf(
                6.0f to CardRarity.MYTHIC,
                40.0f to CardRarity.LEGENDARY,
            ),
            fallback = CardRarity.EPIC
        )
    }
}

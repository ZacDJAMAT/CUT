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
        val roll = random.nextFloat() * 100f
        return thresholds.firstOrNull { (limit, _) -> roll < limit }?.second ?: fallback
    }

    companion object {
        /** Emplacement normal : 0,1 % Mythique, 0,9 % Légendaire, 7,75 % Épique, 21,25 % Rare. */
        val STANDARD = RarityTable(
            thresholds = listOf(
                0.1f to CardRarity.MYTHIC,
                1.00f to CardRarity.LEGENDARY,
                8.75f to CardRarity.EPIC,
                30.0f to CardRarity.RARE,
            ),
            fallback = CardRarity.COMMON
        )

        /** God pack : uniquement Épique ou mieux. */
        val GOD_PACK = RarityTable(
            thresholds = listOf(
                6.0f to CardRarity.MYTHIC,
                40.0f to CardRarity.LEGENDARY,
            ),
            fallback = CardRarity.EPIC
        )
    }
}

/** Seuils de pity appliqués à la dernière carte du pack (nombre de packs sans la rareté). */
internal object PityRules {
    const val EPIC_THRESHOLD = 149
    const val RARE_THRESHOLD = 29
}

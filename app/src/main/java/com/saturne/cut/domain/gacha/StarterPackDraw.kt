package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity
import kotlin.random.Random

/**
 * Tirage d'un pack de départ ([StarterPacks]) : pour chaque case, une carte au hasard parmi celles qui la respectent. Hors du
 * moteur de raretés, le compteur de packs n'avance pas.
 */
class StarterPackDraw(private val random: Random = Random.Default) {

    private val engine = BoosterGachaEngine(random)

    /**
     * Identifiants des cartes du pack, dans l'ordre de [recipe], tous distincts et hors de [excluded] (cartes des packs
     * précédents ou déjà possédées : un doublon priverait le premier deck d'une carte).
     *
     * [candidates] donne les cartes du catalogue qui respectent une case. Case vide : même rareté et type sans plafond de
     * coût, puis le repli du moteur dans [pool] (le catalogue livré n'en a jamais besoin, la règle évite un pack incomplet).
     */
    fun draw(
        recipe: List<StarterSlot>,
        candidates: (StarterSlot) -> List<Int>,
        pool: Map<CardRarity, List<Int>>,
        excluded: Set<Int> = emptySet(),
    ): List<Int> {
        val taken = excluded.toMutableSet()
        return recipe.map { slot ->
            val id = pickFree(candidates(slot), taken)
                ?: slot.maxCost?.let { pickFree(candidates(slot.copy(maxCost = null)), taken) }
                ?: engine.fallbackId(slot.rarity, pool)
            taken += id
            id
        }
    }

    private fun pickFree(ids: List<Int>, taken: Set<Int>): Int? = ids.filterNot { it in taken }.randomOrNull(random)
}

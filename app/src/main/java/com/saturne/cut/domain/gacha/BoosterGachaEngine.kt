package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlin.random.Random

/**
 * État persistant du joueur.
 * On ne suit désormais que les compteurs nécessaires à la Pity (Rare et Epic).
 */
data class PlayerGachaState(
    val totalPacksOpened: Int = 0,
    val packsSinceLastRare: Int = 0,
    val packsSinceLastEpic: Int = 0
)

data class DrawnCardSlot(
    val card: CutCardModel,
    val startsFaceDown: Boolean,
    val hasUpgradeGlitch: Boolean,
    val fakeInitialRarity: CardRarity
)

data class BoosterPackResult(
    val slots: List<DrawnCardSlot>,
    val packGlowRarity: CardRarity,
    val isGodPack: Boolean,
    val updatedState: PlayerGachaState
)

class BoosterGachaEngine {

    companion object {
        const val CARDS_PER_PACK = 5
        private const val GOD_PACK_CHANCE = 0.001f // 1 chance sur 1000
        private const val FAKE_OUT_CHANCE = 0.05f
    }

    fun openBooster(
        state: PlayerGachaState,
        unownedPoolByRarity: Map<CardRarity, List<CutCardModel>>
    ): BoosterPackResult {
        val isGodPack = state.totalPacksOpened > 3 && Random.nextFloat() < GOD_PACK_CHANCE

        val drawnRarities = if (isGodPack) {
            List(CARDS_PER_PACK) { rollGodPackRarity() }
        } else {
            val regularSlots = List(CARDS_PER_PACK - 1) { rollStandardSlotRarity() }
            val climaxSlot = rollClimaxSlotRarity(state)
            regularSlots + climaxSlot
        }.sortedBy { it.ordinal }

        val selectedCards = mutableListOf<CutCardModel>()
        for (rarity in drawnRarities) {
            val candidates = (unownedPoolByRarity[rarity] ?: unownedPoolByRarity.values.flatten())
                .filterNot { candidate -> selectedCards.any { it.id == candidate.id } }

            val picked = pickWeightedCard(candidates) ?: fallbackPick(unownedPoolByRarity.values.flatten())
            selectedCards.add(picked)
        }

        val highestRarity = drawnRarities.last()
        val triggerPackFakeOut = highestRarity >= CardRarity.EPIC && Random.nextFloat() < FAKE_OUT_CHANCE

        val slots = selectedCards.mapIndexed { index, card ->
            val isLastCard = index == CARDS_PER_PACK - 1
            val isHighTier = card.rarity >= CardRarity.EPIC

            val faceDown = (isLastCard && isHighTier) || isGodPack
            val hasGlitch = faceDown && triggerPackFakeOut

            val fakeRarity = if (hasGlitch) CardRarity.RARE else card.rarity

            DrawnCardSlot(
                card = card,
                startsFaceDown = faceDown,
                hasUpgradeGlitch = hasGlitch,
                fakeInitialRarity = fakeRarity
            )
        }

        val packGlow = if (triggerPackFakeOut) CardRarity.RARE else highestRarity
        val newState = updatePityState(state, highestRarity)

        return BoosterPackResult(
            slots = slots,
            packGlowRarity = packGlow,
            isGodPack = isGodPack,
            updatedState = newState
        )
    }

    private fun pickWeightedCard(candidates: List<CutCardModel>): CutCardModel? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()

        val weights = candidates.map { candidate ->
            val score = candidate.notorietyScore ?: 50.0
            maxOf(1.0, 100.0 - score + 1.0)
        }

        val totalWeight = weights.sum()
        var roll = Random.nextDouble() * totalWeight

        for (i in candidates.indices) {
            roll -= weights[i]
            if (roll <= 0) return candidates[i]
        }
        return candidates.last()
    }

    private fun fallbackPick(allCandidates: List<CutCardModel>): CutCardModel {
        return allCandidates.random()
    }

    // Taux de base
    private fun rollStandardSlotRarity(): CardRarity {
        val roll = Random.nextFloat() * 100f
        return when {
            roll < 0.01f -> CardRarity.MYTHIC      // 0.01%
            roll < 0.20f -> CardRarity.LEGENDARY   // 0.19%
            roll < 1.00f -> CardRarity.EPIC        // 0.80%
            roll < 10.0f -> CardRarity.RARE        // 9.00%
            else -> CardRarity.COMMON              // 90.0%
        }
    }

    // Le 5ème slot vérifie la Pity stricte, sinon il fait un tirage normal
    private fun rollClimaxSlotRarity(state: PlayerGachaState): CardRarity {
        // Pity stricte (garantie au 150e pack)
        if (state.packsSinceLastEpic >= 149) return CardRarity.EPIC

        // Pity stricte (garantie au 30e pack)
        if (state.packsSinceLastRare >= 29) return CardRarity.RARE

        // Si aucune pity n'est déclenchée, on fait un tirage standard sur ce slot
        return rollStandardSlotRarity()
    }

    private fun rollGodPackRarity(): CardRarity {
        val roll = Random.nextFloat() * 100f
        return when {
            roll < 2.0f -> CardRarity.MYTHIC
            roll < 20.0f -> CardRarity.LEGENDARY
            else -> CardRarity.EPIC
        }
    }

    private fun updatePityState(state: PlayerGachaState, bestRarityInPack: CardRarity): PlayerGachaState {
        return state.copy(
            totalPacksOpened = state.totalPacksOpened + 1,
            // On remet à 0 si on tire une carte Bleue (ou mieux)
            packsSinceLastRare = if (bestRarityInPack >= CardRarity.RARE) 0 else state.packsSinceLastRare + 1,
            // On remet à 0 si on tire une carte Violette (ou mieux)
            packsSinceLastEpic = if (bestRarityInPack >= CardRarity.EPIC) 0 else state.packsSinceLastEpic + 1
        )
    }
}
package com.saturne.cut.domain.gacha

import com.saturne.cut.data.repository.CardWeight
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlin.random.Random

/**
 * État persistant du joueur.
 */
data class PlayerGachaState(
    val totalPacksOpened: Int = 0,
    val packsSinceLastRare: Int = 0,
    val packsSinceLastEpic: Int = 0,
    val ownedCardIds: Set<Int> = emptySet(),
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
        private const val GOD_PACK_CHANCE = 0.001f
        private const val FAKE_OUT_CHANCE = 0.05f
    }

    suspend fun openBoosterFromWeightedPool(
        state: PlayerGachaState,
        weightedPoolByRarity: Map<CardRarity, List<CardWeight>>,
        hydrateCards: suspend (List<Int>) -> List<CutCardModel>
    ): BoosterPackResult {
        val triggerGodPack = state.totalPacksOpened > 3 && (Random.nextFloat() < GOD_PACK_CHANCE)

        var drawnRarities = if (triggerGodPack) {
            List(CARDS_PER_PACK) { rollGodPackRarity() }
        } else {
            val regularSlots = List(CARDS_PER_PACK - 1) { rollStandardSlotRarity() }
            val climaxSlot = rollClimaxSlotRarity(state)
            regularSlots + climaxSlot
        }.sortedBy { it.ordinal }

        // Si le pack ne contient que des communes, on garantit au moins une carte Rare
        if (drawnRarities.all { it == CardRarity.COMMON }) {
            drawnRarities = drawnRarities.dropLast(1) + CardRarity.RARE
        }

        val selectedIds = mutableListOf<Int>()
        for (rarity in drawnRarities) {
            val candidates = (weightedPoolByRarity[rarity] ?: emptyList())
                .filterNot { cardWeight -> selectedIds.contains(cardWeight.id) }

            // Fallback intelligent : on évite de prendre une Commune si on demande une Épique+
            val pickedId = pickWeightedCardId(candidates, state.ownedCardIds)
                ?: if (rarity >= CardRarity.EPIC) {
                    weightedPoolByRarity.filterKeys { it >= CardRarity.EPIC }.values.flatten().randomOrNull()?.id
                        ?: weightedPoolByRarity.values.flatten().random().id
                } else {
                    weightedPoolByRarity.values.flatten().random().id
                }
            selectedIds.add(pickedId)
        }

        val selectedCards = hydrateCards(selectedIds)
        val actualGodPack = selectedCards.all { it.rarity >= CardRarity.EPIC }

        val highestRarity = selectedCards.maxOfOrNull { it.rarity } ?: CardRarity.COMMON
        val triggerPackFakeOut = !actualGodPack && highestRarity >= CardRarity.EPIC && (Random.nextFloat() < FAKE_OUT_CHANCE)

        val slots = selectedCards.mapIndexed { index, card ->
            val isLastCard = index == CARDS_PER_PACK - 1
            val isHighTier = card.rarity >= CardRarity.EPIC
            val faceDown = (isLastCard && isHighTier) || actualGodPack
            val hasGlitch = faceDown && triggerPackFakeOut

            DrawnCardSlot(
                card = card,
                startsFaceDown = faceDown,
                hasUpgradeGlitch = hasGlitch,
                fakeInitialRarity = if (hasGlitch) CardRarity.RARE else card.rarity
            )
        }

        val packGlow = if (triggerPackFakeOut) CardRarity.RARE else highestRarity
        val newState = updatePityState(state, highestRarity).copy(
            ownedCardIds = state.ownedCardIds + selectedIds
        )

        return BoosterPackResult(
            slots = slots,
            packGlowRarity = packGlow,
            isGodPack = actualGodPack,
            updatedState = newState
        )
    }

    suspend fun openBoosterFromSqlPool(
        state: PlayerGachaState,
        idPoolByRarity: Map<CardRarity, List<Int>>,
        hydrateCards: suspend (List<Int>) -> List<CutCardModel>
    ): BoosterPackResult {
        val triggerGodPack = state.totalPacksOpened > 3 && (Random.nextFloat() < GOD_PACK_CHANCE)

        var drawnRarities = if (triggerGodPack) {
            List(CARDS_PER_PACK) { rollGodPackRarity() }
        } else {
            val regularSlots = List(CARDS_PER_PACK - 1) { rollStandardSlotRarity() }
            val climaxSlot = rollClimaxSlotRarity(state)
            regularSlots + climaxSlot
        }.sortedBy { it.ordinal }

        // Si le pack ne contient que des communes, on garantit au moins une carte Rare
        if (drawnRarities.all { it == CardRarity.COMMON }) {
            drawnRarities = drawnRarities.dropLast(1) + CardRarity.RARE
        }

        val selectedIds = mutableListOf<Int>()
        for (rarity in drawnRarities) {
            val candidates = (idPoolByRarity[rarity] ?: emptyList())
                .filterNot { id -> selectedIds.contains(id) }

            // Fallback intelligent : on évite de prendre une Commune si on demande une Épique+
            val pickedId = pickCardId(candidates, state.ownedCardIds)
                ?: if (rarity >= CardRarity.EPIC) {
                    idPoolByRarity.filterKeys { it >= CardRarity.EPIC }.values.flatten().randomOrNull()
                        ?: idPoolByRarity.values.flatten().random()
                } else {
                    idPoolByRarity.values.flatten().random()
                }
            selectedIds.add(pickedId)
        }

        val selectedCards = hydrateCards(selectedIds)
        val actualGodPack = selectedCards.all { it.rarity >= CardRarity.EPIC }

        val highestRarity = selectedCards.maxOfOrNull { it.rarity } ?: CardRarity.COMMON
        val triggerPackFakeOut = !actualGodPack && highestRarity >= CardRarity.EPIC && (Random.nextFloat() < FAKE_OUT_CHANCE)

        val slots = selectedCards.mapIndexed { index, card ->
            val isLastCard = index == CARDS_PER_PACK - 1
            val isHighTier = card.rarity >= CardRarity.EPIC
            val faceDown = (isLastCard && isHighTier) || actualGodPack
            val hasGlitch = faceDown && triggerPackFakeOut

            DrawnCardSlot(
                card = card,
                startsFaceDown = faceDown,
                hasUpgradeGlitch = hasGlitch,
                fakeInitialRarity = if (hasGlitch) CardRarity.RARE else card.rarity
            )
        }

        val packGlow = if (triggerPackFakeOut) CardRarity.RARE else highestRarity
        val newState = updatePityState(state, highestRarity).copy(
            ownedCardIds = state.ownedCardIds + selectedIds
        )

        return BoosterPackResult(
            slots = slots,
            packGlowRarity = packGlow,
            isGodPack = actualGodPack,
            updatedState = newState
        )
    }

    private fun pickWeightedCardId(candidates: List<CardWeight>, ownedIds: Set<Int>): Int? {
        if (candidates.isEmpty()) return null

        // Appliquer un malus de poids si la carte est déjà possédée (pour favoriser les nouvelles, optionnel selon votre design FUT)
        val adjustedCandidates = candidates.map { cw ->
            val isOwned = ownedIds.contains(cw.id)
            val finalWeight = if (isOwned && Random.nextFloat() > 0.05f) cw.weight * 0.1 else cw.weight
            cw.id to finalWeight
        }

        val totalWeight = adjustedCandidates.sumOf { it.second }
        if (totalWeight <= 0.0) return candidates.random().id

        var roll = Random.nextDouble() * totalWeight
        for ((id, weight) in adjustedCandidates) {
            roll -= weight
            if (roll <= 0.0) return id
        }

        return candidates.first().id
    }

    fun pickCardId(candidates: List<Int>, ownedIds: Set<Int>): Int? {
        if (candidates.isEmpty()) return null
        if (ownedIds.isEmpty()) return candidates.random()

        // Anti-doublon léger (0 lag sur 20 440 cartes)
        val firstPick = candidates.random()
        if (!ownedIds.contains(firstPick) || Random.nextFloat() < 0.05f) {
            return firstPick
        }
        return candidates.random()
    }

    private fun rollStandardSlotRarity(): CardRarity {
        val roll = Random.nextFloat() * 100f
        return when {
            roll < 0.01f -> CardRarity.MYTHIC
            roll < 0.20f -> CardRarity.LEGENDARY
            roll < 1.00f -> CardRarity.EPIC
            roll < 10.0f -> CardRarity.RARE
            else -> CardRarity.COMMON
        }
    }

    private fun rollClimaxSlotRarity(state: PlayerGachaState): CardRarity {
        if (state.packsSinceLastEpic >= 149) return CardRarity.EPIC
        if (state.packsSinceLastRare >= 29) return CardRarity.RARE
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
            packsSinceLastRare = if (bestRarityInPack >= CardRarity.RARE) 0 else state.packsSinceLastRare + 1,
            packsSinceLastEpic = if (bestRarityInPack >= CardRarity.EPIC) 0 else state.packsSinceLastEpic + 1
        )
    }
}
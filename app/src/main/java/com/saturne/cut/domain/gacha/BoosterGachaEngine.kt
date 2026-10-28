package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlin.random.Random

/**
 * État persistant du joueur pour l'équilibrage invisible (Pity & Rétention).
 */
data class PlayerGachaState(
    val totalPacksOpened: Int = 0,
    val packsSinceLastEpic: Int = 0,
    val packsSinceLastLegendary: Int = 0,
    val packsSinceLastMythic: Int = 0,
    val hoursSinceLastSession: Long = 0
)

/**
 * Représente une carte individuelle à l'intérieur d'un pack qui vient d'être ouvert.
 */
data class DrawnCardSlot(
    val card: CutCardModel,
    val startsFaceDown: Boolean,        // Vrai pour la carte Climax (Épique+) pour créer du suspense
    val hasUpgradeGlitch: Boolean,      // Vrai si la carte fait semblant d'être d'une rareté inférieure avant de tourner
    val fakeInitialRarity: CardRarity   // La couleur trompeuse affichée au dos avant le Flip 3D
)

/**
 * Résultat complet d'un pack de 5 cartes prêt pour l'animation UI.
 */
data class BoosterPackResult(
    val slots: List<DrawnCardSlot>,     // Les 5 cartes triées par ordre dramatique croissant
    val packGlowRarity: CardRarity,     // La couleur du rayon lumineux à l'ouverture du sachet
    val isGodPack: Boolean,             // Pack exceptionnel 100% Épique+
    val updatedState: PlayerGachaState
)

class BoosterGachaEngine {

    companion object {
        const val CARDS_PER_PACK = 5
        private const val GOD_PACK_CHANCE = 0.005f // 0.5% de chance (1 pack sur 200)
        private const val FAKE_OUT_CHANCE = 0.18f  // 18% de chance de surprendre le joueur sur une grosse carte
    }

    fun openBooster(
        state: PlayerGachaState,
        poolByRarity: Map<CardRarity, List<CutCardModel>>
    ): BoosterPackResult {
        val isGodPack = state.totalPacksOpened > 3 && Random.nextFloat() < GOD_PACK_CHANCE

        // 1. Tirage des 5 raretés du pack
        val drawnRarities = if (isGodPack) {
            // God Pack : 5 cartes entre Épique et Mythe !
            List(CARDS_PER_PACK) { rollGodPackRarity() }
        } else {
            // Pack Standard : 4 cartes normales + 1 carte "Climax" (soumis à la Pity et au Beginner Boost)
            val regularSlots = List(CARDS_PER_PACK - 1) { rollStandardSlotRarity() }
            val climaxSlot = rollClimaxSlotRarity(state)
            regularSlots + climaxSlot
        }.sortedBy { it.ordinal } // TRI DRAMATIQUE : De la plus commune (index 0) à la plus rare (index 4)

        // 2. Sélection des cartes TMDB uniques dans le cache (pas de doublon au sein du même pack)
        val selectedCards = mutableListOf<CutCardModel>()
        for (rarity in drawnRarities) {
            val candidates = (poolByRarity[rarity] ?: poolByRarity.values.flatten())
                .filterNot { candidate -> selectedCards.any { it.id == candidate.id } }
            val picked = candidates.randomOrNull() ?: poolByRarity.values.flatten().random()
            selectedCards.add(picked)
        }

        // 3. Configuration des effets psychologiques (Face cachée & Fake-Out)
        val highestRarity = drawnRarities.last()
        val triggerPackFakeOut = highestRarity >= CardRarity.EPIC && Random.nextFloat() < FAKE_OUT_CHANCE

        val slots = selectedCards.mapIndexed { index, card ->
            val isLastCard = index == CARDS_PER_PACK - 1
            val isHighTier = card.rarity >= CardRarity.EPIC

            // La dernière carte (si Épique+) ou toutes les cartes d'un God Pack commencent de dos
            val faceDown = (isLastCard && isHighTier) || isGodPack
            val hasGlitch = faceDown && triggerPackFakeOut

            val fakeRarity = if (hasGlitch) {
                // Fait croire à une Commune ou Rare avant d'exploser en Or/Violet/Rubis
                CardRarity.RARE
            } else {
                card.rarity
            }

            DrawnCardSlot(
                card = card,
                startsFaceDown = faceDown,
                hasUpgradeGlitch = hasGlitch,
                fakeInitialRarity = fakeRarity
            )
        }

        // Couleur de la lueur quand on déchire le pack (abaissée si Fake-Out actif)
        val packGlow = if (triggerPackFakeOut) CardRarity.RARE else highestRarity

        // 4. Mise à jour des compteurs de Pity
        val newState = updatePityState(state, highestRarity)

        return BoosterPackResult(
            slots = slots,
            packGlowRarity = packGlow,
            isGodPack = true,
            updatedState = newState
        )
    }

    private fun rollStandardSlotRarity(): CardRarity {
        val roll = Random.nextFloat() * 100f
        return when {
            roll < 0.1f -> CardRarity.MYTHIC
            roll < 1.0f -> CardRarity.LEGENDARY
            roll < 6.0f -> CardRarity.EPIC
            roll < 35.0f -> CardRarity.RARE
            else -> CardRarity.COMMON
        }
    }

    private fun rollClimaxSlotRarity(state: PlayerGachaState): CardRarity {
        // A. Hard Pity (Garanties absolues sur la 5ème carte du pack)
        if (state.packsSinceLastMythic >= 79) return CardRarity.MYTHIC
        if (state.packsSinceLastLegendary >= 34) return CardRarity.LEGENDARY
        if (state.packsSinceLastEpic >= 6) return CardRarity.EPIC

        // B. Beginner's Luck : Le tout premier et le 3ème pack d'un nouveau joueur sont boostés
        if (state.totalPacksOpened == 0) return CardRarity.EPIC
        if (state.totalPacksOpened == 2) return CardRarity.LEGENDARY

        // C. Welcome Back Boost (Joueur absent depuis plus de 3 jours)
        val returnBoost = if (state.hoursSinceLastSession >= 72) 2.2f else 1.0f

        // D. Soft Pity progressive (façon Genshin Impact)
        var mythicChance = 0.5f * returnBoost
        if (state.packsSinceLastMythic >= 60) {
            mythicChance += (state.packsSinceLastMythic - 59) * 4.5f
        }

        var legendaryChance = 3.5f * returnBoost
        if (state.packsSinceLastLegendary >= 25) {
            legendaryChance += (state.packsSinceLastLegendary - 24) * 8.0f
        }

        val epicChance = 15.0f * returnBoost
        val rareChance = 55.0f // La 5ème carte a très peu de chance d'être une simple Commune

        val roll = Random.nextFloat() * 100f
        return when {
            roll < mythicChance -> CardRarity.MYTHIC
            roll < mythicChance + legendaryChance -> CardRarity.LEGENDARY
            roll < mythicChance + legendaryChance + epicChance -> CardRarity.EPIC
            roll < mythicChance + legendaryChance + epicChance + rareChance -> CardRarity.RARE
            else -> CardRarity.COMMON
        }
    }

    private fun rollGodPackRarity(): CardRarity {
        val roll = Random.nextFloat() * 100f
        return when {
            roll < 10.0f -> CardRarity.MYTHIC
            roll < 45.0f -> CardRarity.LEGENDARY
            else -> CardRarity.EPIC
        }
    }

    private fun updatePityState(state: PlayerGachaState, bestRarityInPack: CardRarity): PlayerGachaState {
        return state.copy(
            totalPacksOpened = state.totalPacksOpened + 1,
            packsSinceLastEpic = if (bestRarityInPack >= CardRarity.EPIC) 0 else state.packsSinceLastEpic + 1,
            packsSinceLastLegendary = if (bestRarityInPack >= CardRarity.LEGENDARY) 0 else state.packsSinceLastLegendary + 1,
            packsSinceLastMythic = if (bestRarityInPack == CardRarity.MYTHIC) 0 else state.packsSinceLastMythic + 1,
            hoursSinceLastSession = 0
        )
    }
}
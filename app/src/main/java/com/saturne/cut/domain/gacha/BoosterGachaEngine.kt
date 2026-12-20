package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlin.random.Random

/**
 * Tirage d'un booster : raretés (avec god pack et pity), puis choix des cartes dans le pool SQL.
 */
class BoosterGachaEngine(private val random: Random = Random.Default) {

    companion object {
        const val CARDS_PER_PACK = 5
        /** Chance qu'un pack soit un god pack (toutes ses cartes tirées dans [RarityTable.GOD_PACK]). */
        internal const val GOD_PACK_CHANCE = 0.01f
        /** Rareté minimale garantie dans chaque pack (la dernière carte la reçoit si besoin). */
        internal val GUARANTEED_RARITY = CardRarity.RARE
        /** Chance de garder une carte déjà possédée au premier tirage (anti-doublon léger). */
        private const val KEEP_DUPLICATE_CHANCE = 0.05f
    }

    /**
     * Tire un booster. [excludedIds] ne sortent jamais (cartes des autres packs d'une ouverture groupée) ; vide, le tirage
     * est exactement celui d'un pack seul, à graine égale.
     */
    suspend fun openBoosterFromSqlPool(
        state: PlayerGachaState,
        idPoolByRarity: Map<CardRarity, List<Int>>,
        excludedIds: Set<Int> = emptySet(),
        hydrateCards: suspend (List<Int>) -> List<CutCardModel>
    ): BoosterPackResult {
        val rarities = drawRarities(state)
        val selectedIds = pickIds(rarities, idPoolByRarity, state.ownedCardIds, excludedIds)
        val cards = hydrateCards(selectedIds)

        val highestRarity = cards.maxOfOrNull { it.rarity } ?: CardRarity.COMMON

        return BoosterPackResult(
            cards = cards,
            packGlowRarity = highestRarity,
            isGodPack = cards.all { it.rarity >= CardRarity.EPIC },
            updatedState = state.afterPack(highestRarity, selectedIds)
        )
    }

    fun pickCardId(candidates: List<Int>, ownedIds: Set<Int>): Int? {
        if (candidates.isEmpty()) return null
        if (ownedIds.isEmpty()) return candidates.random(random)

        // Anti-doublon léger (0 lag sur 20 440 cartes)
        val firstPick = candidates.random(random)
        if (firstPick !in ownedIds || random.nextFloat() < KEEP_DUPLICATE_CHANCE) return firstPick
        return candidates.random(random)
    }

    /** Raretés du pack, triées ; un pack sans [GUARANTEED_RARITY] ou mieux la reçoit en dernière carte. */
    private fun drawRarities(state: PlayerGachaState): List<CardRarity> {
        val isGodPack = random.nextFloat() < GOD_PACK_CHANCE
        val rarities = if (isGodPack) {
            List(CARDS_PER_PACK) { RarityTable.GOD_PACK.roll(random) }
        } else {
            List(CARDS_PER_PACK - 1) { RarityTable.STANDARD.roll(random) } + rollClimaxSlot(state)
        }.sortedBy { it.ordinal }

        return if (rarities.none { it >= GUARANTEED_RARITY }) rarities.dropLast(1) + GUARANTEED_RARITY else rarities
    }

    private fun rollClimaxSlot(state: PlayerGachaState): CardRarity = when {
        state.packsSinceLastEpic >= PityRules.EPIC_THRESHOLD -> CardRarity.EPIC
        state.packsSinceLastRare >= PityRules.RARE_THRESHOLD -> CardRarity.RARE
        else -> RarityTable.STANDARD.roll(random)
    }

    /** Une carte distincte par rareté demandée, hors de [excludedIds], avec repli si la rareté est vide. */
    private fun pickIds(
        rarities: List<CardRarity>,
        pool: Map<CardRarity, List<Int>>,
        ownedIds: Set<Int>,
        excludedIds: Set<Int>,
    ): List<Int> {
        val selectedIds = mutableListOf<Int>()
        for (rarity in rarities) {
            val candidates = pool[rarity].orEmpty().filterNot { it in selectedIds || it in excludedIds }
            selectedIds += pickCardId(candidates, ownedIds) ?: fallbackId(rarity, pool, excludedIds + selectedIds)
        }
        return selectedIds
    }

    /**
     * Fallback intelligent : on évite de prendre une Commune si on demande une Épique+. Les cartes de [taken] (déjà dans
     * le pack ou exclues) sont évitées tant qu'il en reste d'autres : sans [taken], le tirage est celui d'origine.
     */
    internal fun fallbackId(rarity: CardRarity, pool: Map<CardRarity, List<Int>>, taken: Set<Int> = emptySet()): Int {
        val highTier = if (rarity >= CardRarity.EPIC) {
            pool.filterKeys { it >= CardRarity.EPIC }.values.flatten().filterNot { it in taken }.randomOrNull(random)
        } else null
        val all = pool.values.flatten()
        return highTier ?: all.filterNot { it in taken }.randomOrNull(random) ?: all.random(random)
    }

    private fun PlayerGachaState.afterPack(bestRarity: CardRarity, drawnIds: List<Int>) = copy(
        totalPacksOpened = totalPacksOpened + 1,
        packsSinceLastRare = if (bestRarity >= CardRarity.RARE) 0 else packsSinceLastRare + 1,
        packsSinceLastEpic = if (bestRarity >= CardRarity.EPIC) 0 else packsSinceLastEpic + 1,
        ownedCardIds = ownedCardIds + drawnIds
    )
}

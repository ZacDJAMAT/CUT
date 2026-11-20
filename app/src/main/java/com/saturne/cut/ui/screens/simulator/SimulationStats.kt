package com.saturne.cut.ui.screens.simulator

import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

data class SimulationStats(
    val packsOpened: Int = 0,
    val totalCards: Int = 0,
    val uniqueCards: Int = 0,
    val totalDuplicates: Int = 0,
    val godPacks: Int = 0,
    val moviesCount: Int = 0,
    val seriesCount: Int = 0,
    val personsCount: Int = 0,
    val countsByRarity: Map<CardRarity, Int> = emptyMap(),
    val percentagesByRarity: Map<CardRarity, Float> = emptyMap(),
    val timeTakenMs: Long = 0L
) {
    val duplicatePercent: Float get() = (totalDuplicates.toFloat() / totalCards) * 100
}

/** Compteurs mis à jour pack après pack pendant une simulation. */
internal class SimulationAccumulator {
    private val obtainedIds = mutableSetOf<Int>()
    private val rarityCounts = CardRarity.entries.associateWith { 0 }.toMutableMap()
    private var duplicates = 0
    private var godPacks = 0
    private var movies = 0
    private var series = 0
    private var persons = 0

    fun record(result: BoosterPackResult) {
        if (result.isGodPack) godPacks++
        result.cards.forEach { card ->
            rarityCounts[card.rarity] = rarityCounts.getValue(card.rarity) + 1
            countKind(card.kind)
            if (!obtainedIds.add(card.id.toIntOrNull() ?: 0)) duplicates++
        }
    }

    fun toStats(packCount: Int, timeMs: Long): SimulationStats {
        val totalCards = packCount * BoosterGachaEngine.CARDS_PER_PACK
        return SimulationStats(
            packsOpened = packCount,
            totalCards = totalCards,
            uniqueCards = obtainedIds.size,
            totalDuplicates = duplicates,
            godPacks = godPacks,
            moviesCount = movies,
            seriesCount = series,
            personsCount = persons,
            countsByRarity = rarityCounts,
            percentagesByRarity = percentages(totalCards),
            timeTakenMs = timeMs
        )
    }

    private fun countKind(kind: CardKind) {
        when (kind) {
            CardKind.MOVIE -> movies++
            CardKind.SERIES -> series++
            else -> persons++
        }
    }

    private fun percentages(totalCards: Int) = CardRarity.entries.associateWith { rarity ->
        if (totalCards > 0) (rarityCounts.getValue(rarity).toFloat() / totalCards) * 100f else 0f
    }
}

package com.saturne.cut.ui.simulator

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.system.measureTimeMillis

data class SimulationStats(
    val packsOpened: Int = 0,
    val totalCards: Int = 0,
    val uniqueCards: Int = 0,
    val totalDuplicates: Int = 0,
    val godPacks: Int = 0,
    val countsByRarity: Map<CardRarity, Int> = emptyMap(),
    val percentagesByRarity: Map<CardRarity, Float> = emptyMap(),
    val timeTakenMs: Long = 0L
)

sealed interface SimulatorUiState {
    data object LoadingPool : SimulatorUiState
    data class Ready(val poolSize: Int) : SimulatorUiState
    data class Simulating(val progress: Float) : SimulatorUiState
    data class Result(val stats: SimulationStats) : SimulatorUiState
    data class Error(val message: String) : SimulatorUiState
}

class GachaSimulatorViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = LocalCardRepository(application)
    private val engine = BoosterGachaEngine()

    private val _uiState = MutableStateFlow<SimulatorUiState>(SimulatorUiState.LoadingPool)
    val uiState: StateFlow<SimulatorUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()

    init {
        viewModelScope.launch {
            repository.getOrLoadRarityIdPool()
                .onSuccess { pool ->
                    idPoolByRarity = pool
                    val totalCards = pool.values.sumOf { it.size }
                    _uiState.value = SimulatorUiState.Ready(totalCards)
                }
                .onFailure {
                    _uiState.value = SimulatorUiState.Error("Erreur chargement BDD SQLite")
                }
        }
    }

    fun runSimulation(packCount: Int) {
        if (idPoolByRarity.isEmpty()) return
        _uiState.value = SimulatorUiState.Simulating(0f)

        viewModelScope.launch(Dispatchers.Default) {
            val obtainedIds = mutableSetOf<Int>()
            val rarityCounts = mutableMapOf<CardRarity, Int>()
            CardRarity.entries.forEach { rarityCounts[it] = 0 }

            // Table d'indexation inverse pour connaître la rareté réelle des cartes lors de l'hydratation fictive
            val idToRarity = mutableMapOf<Int, CardRarity>()
            idPoolByRarity.forEach { (rarity, ids) ->
                ids.forEach { id -> idToRarity[id] = rarity }
            }

            var duplicates = 0
            var godPacks = 0

            var currentState = PlayerGachaState()

            val timeMs = measureTimeMillis {
                for (i in 1..packCount) {
                    var result = engine.openBoosterFromSqlPool(
                        state = currentState,
                        idPoolByRarity = idPoolByRarity,
                        hydrateCards = { ids: List<Int> ->
                            ids.map { id: Int ->
                                val realRarity = idToRarity[id] ?: CardRarity.COMMON
                                CutCardModel(
                                    id = id.toString(),
                                    name = "Carte #$id",
                                    kind = com.saturne.cut.domain.model.CardKind.MOVIE,
                                    rarity = realRarity
                                )
                            }
                        }
                    )

                    // Garantie : Au moins une carte bleue (CardRarity.RARE) par booster simulé
                    if (result.slots.none { it.card.rarity == CardRarity.RARE }) {
                        val rareIds = idPoolByRarity[CardRarity.RARE]
                        if (!rareIds.isNullOrEmpty()) {
                            val rareId = rareIds.random()
                            val updatedSlots = result.slots.toMutableList()
                            val replaceIndex = updatedSlots.indexOfFirst { it.card.rarity == CardRarity.COMMON }
                                .takeIf { it != -1 } ?: 0

                            val rareCard = CutCardModel(
                                id = rareId.toString(),
                                name = "Carte #$rareId",
                                kind = com.saturne.cut.domain.model.CardKind.MOVIE,
                                rarity = CardRarity.RARE
                            )
                            updatedSlots[replaceIndex] = updatedSlots[replaceIndex].copy(card = rareCard)
                            result = result.copy(slots = updatedSlots)
                        }
                    }

                    currentState = result.updatedState

                    if (result.isGodPack) godPacks++

                    result.slots.forEach { slot ->
                        val rarity = slot.card.rarity
                        rarityCounts[rarity] = (rarityCounts[rarity] ?: 0) + 1

                        val numericId = slot.card.id.toIntOrNull() ?: 0
                        if (!obtainedIds.add(numericId)) {
                            duplicates++
                        }
                    }

                    if (i % 1000 == 0) {
                        _uiState.value = SimulatorUiState.Simulating(i.toFloat() / packCount)
                    }
                }
            }

            val totalCards = packCount * BoosterGachaEngine.CARDS_PER_PACK
            val percentages = CardRarity.entries.associateWith { rarity ->
                val count = rarityCounts[rarity] ?: 0
                if (totalCards > 0) (count.toFloat() / totalCards) * 100f else 0f
            }

            val stats = SimulationStats(
                packsOpened = packCount,
                totalCards = totalCards,
                uniqueCards = obtainedIds.size,
                totalDuplicates = duplicates,
                godPacks = godPacks,
                countsByRarity = rarityCounts,
                percentagesByRarity = percentages,
                timeTakenMs = timeMs
            )

            _uiState.value = SimulatorUiState.Result(stats)
        }
    }

    fun resetPool() {
        val size = idPoolByRarity.values.sumOf { it.size }
        _uiState.value = SimulatorUiState.Ready(size)
    }
}
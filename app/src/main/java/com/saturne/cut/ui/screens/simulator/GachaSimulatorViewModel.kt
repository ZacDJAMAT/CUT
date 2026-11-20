package com.saturne.cut.ui.screens.simulator

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.system.measureTimeMillis

sealed interface SimulatorUiState {
    data object LoadingPool : SimulatorUiState
    data class Ready(val poolSize: Int) : SimulatorUiState
    data class Simulating(val progress: Float) : SimulatorUiState
    data class Result(val stats: SimulationStats) : SimulatorUiState
    data class Error(val message: String) : SimulatorUiState
}

class GachaSimulatorViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val PROGRESS_EVERY_PACKS = 1000
    }

    private val repository = LocalCardRepository(application)
    private val engine = BoosterGachaEngine()

    private val _uiState = MutableStateFlow<SimulatorUiState>(SimulatorUiState.LoadingPool)
    val uiState: StateFlow<SimulatorUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()
    private var idToKind: Map<Int, CardKind> = emptyMap()

    init {
        viewModelScope.launch { loadPool() }
    }

    fun runSimulation(packCount: Int) {
        if (idPoolByRarity.isEmpty()) return
        _uiState.value = SimulatorUiState.Simulating(0f)
        viewModelScope.launch(Dispatchers.Default) {
            _uiState.value = SimulatorUiState.Result(simulate(packCount))
        }
    }

    private suspend fun loadPool() {
        val pool = repository.getOrLoadRarityIdPool().getOrElse {
            _uiState.value = SimulatorUiState.Error("Erreur chargement BDD SQLite")
            return
        }
        idPoolByRarity = pool
        repository.getCardKinds()
            .onSuccess { kinds ->
                idToKind = kinds
                _uiState.value = SimulatorUiState.Ready(pool.values.sumOf { it.size })
            }
            .onFailure { _uiState.value = SimulatorUiState.Error("Erreur chargement des types") }
    }

    private suspend fun simulate(packCount: Int): SimulationStats {
        // Table d'indexation inverse pour connaître la rareté réelle des cartes lors de l'hydratation fictive
        val idToRarity = idPoolByRarity.flatMap { (rarity, ids) -> ids.map { it to rarity } }.toMap()
        val accumulator = SimulationAccumulator()
        var state = PlayerGachaState()

        val timeMs = measureTimeMillis {
            for (i in 1..packCount) {
                val result = engine.openBoosterFromSqlPool(state, idPoolByRarity) { ids -> fakeCards(ids, idToRarity) }
                state = result.updatedState
                accumulator.record(result)
                if (i % PROGRESS_EVERY_PACKS == 0) _uiState.value = SimulatorUiState.Simulating(i.toFloat() / packCount)
            }
        }
        return accumulator.toStats(packCount, timeMs)
    }

    /** Cartes fictives (sans accès base) qui portent la rareté et le type réels de chaque identifiant. */
    private fun fakeCards(ids: List<Int>, idToRarity: Map<Int, CardRarity>) = ids.map { id ->
        CutCardModel(
            id = id.toString(),
            name = "Carte #$id",
            kind = idToKind[id] ?: CardKind.MOVIE,
            rarity = idToRarity[id] ?: CardRarity.COMMON
        )
    }
}

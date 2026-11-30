package com.saturne.cut.ui.screens.packopening

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardRarity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PackOpeningViewModel(application: Application) : AndroidViewModel(application) {

    private val localRepository = LocalCardRepository(application)
    private val collectionRepository = CollectionRepository(application)
    private val engine = BoosterGachaEngine()

    private val _uiState = MutableStateFlow(PackOpeningUiState())
    val uiState: StateFlow<PackOpeningUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()

    /** Écriture en cours des cartes du dernier pack déchiré. */
    private var persistJob: Job? = null

    /** Dernier pack écrit dans la collection, pour ne jamais l'écrire deux fois. */
    private var persistedPack: BoosterPackResult? = null

    init {
        initializePool()
    }

    fun initializePool() {
        viewModelScope.launch {
            _uiState.update { it.copy(phase = PackPhase.LOADING_POOL, errorMessage = null) }
            localRepository.getOrLoadRarityIdPool()
                .onSuccess { pool ->
                    idPoolByRarity = pool
                    prepareNextPack()
                }
                .onFailure { error -> showError(error) }
        }
    }

    /**
     * Tire les 5 cartes instantanément en mémoire et prépare le sachet scellé. Les cartes ne sont PAS encore dans la
     * collection : elles n'y entrent qu'à la découpe du sachet ([onPackCut]).
     */
    fun prepareNextPack() {
        if (idPoolByRarity.isEmpty()) return
        viewModelScope.launch {
            // Le pack précédent doit être entièrement écrit avant de calculer les compteurs de celui-ci
            persistJob?.join()
            val currentState = _uiState.value
            val pack = engine.openBoosterFromSqlPool(
                state = currentState.playerState,
                idPoolByRarity = idPoolByRarity,
                hydrateCards = localRepository::getCardsBySqlIds
            )
            _uiState.value = currentState.withNewPack(pack, previewOwnership(pack))
        }
    }

    /**
     * Appelé dès que le joueur a coupé le booster, avant la lumière qui annonce la meilleure carte : c'est ici que les
     * cartes entrent dans la collection, une seule fois par pack.
     */
    fun onPackCut() {
        val state = _uiState.value
        val pack = state.currentPack ?: return
        if (state.phase != PackPhase.SEALED_PACK || persistedPack === pack) return
        persistedPack = pack
        persistJob = viewModelScope.launch { collectionRepository.addCardsToCollection(pack.cards) }
    }

    /** Appelé à la fin de l'ouverture du booster : place aux cartes (acquises au plus tard maintenant). */
    fun onPackTornOpen() {
        if (_uiState.value.phase != PackPhase.SEALED_PACK) return
        onPackCut()
        _uiState.update { it.copy(phase = PackPhase.CARD_REVEAL, currentCardIndex = 0, isAutoSkipping = false) }
    }

    /** Passe à la carte suivante de la pile (ou au récapitulatif après la 5ème). */
    fun nextCardOrSummary() {
        val state = _uiState.value
        val pack = state.currentPack ?: return
        val nextIndex = state.currentCardIndex + 1
        _uiState.value = if (nextIndex < pack.cards.size) {
            state.copy(currentCardIndex = nextIndex)
        } else {
            state.copy(phase = PackPhase.SUMMARY, isAutoSkipping = false)
        }
    }

    /** Bouton Skip Rapide : va directement au récapitulatif des 5 cartes avec une animation d'éjection. */
    fun skipToSummary() {
        _uiState.update { state ->
            if (state.phase == PackPhase.CARD_REVEAL) state.copy(isAutoSkipping = true)
            else state.copy(phase = PackPhase.SUMMARY)
        }
    }

    /**
     * Ce que la collection contiendra une fois le pack déchiré (badges NEW et ×N), calculé sans rien écrire :
     * une carte est nouvelle si elle n'est pas encore possédée, et son compteur gagne un par exemplaire du pack.
     */
    private suspend fun previewOwnership(pack: BoosterPackResult): PreviewedOwnership {
        val cards = pack.cards
        val before = collectionRepository.getOwnedCountsForIds(cards.map { it.id })
        val after = before.toMutableMap()
        cards.forEach { after[it.id] = (after[it.id] ?: 0) + 1 }
        val newIds = cards.map { it.id }.filter { (before[it] ?: 0) == 0 }.toSet()
        return PreviewedOwnership(newIds, after)
    }

    private fun showError(error: Throwable) {
        _uiState.update {
            it.copy(phase = PackPhase.ERROR, errorMessage = error.localizedMessage ?: "Erreur base SQLite CUT")
        }
    }

    private fun PackOpeningUiState.withNewPack(pack: BoosterPackResult, persisted: PreviewedOwnership) = copy(
        phase = PackPhase.SEALED_PACK,
        playerState = pack.updatedState,
        currentPack = pack,
        currentCardIndex = 0,
        isAutoSkipping = false,
        ownedCounts = persisted.ownedCounts,
        newCardIdsInCurrentPack = persisted.newCardIds
    )

    private class PreviewedOwnership(val newCardIds: Set<String>, val ownedCounts: Map<String, Int>)
}

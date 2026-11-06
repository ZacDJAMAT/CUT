package com.saturne.cut.ui.screens.packopening

import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.model.CardRarity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PackOpeningViewModel(
    application: android.app.Application
) : androidx.lifecycle.AndroidViewModel(application) {

    private val localRepository = LocalCardRepository(application)
    private val collectionRepository = CollectionRepository(application)
    private val engine = BoosterGachaEngine()

    private val _uiState = MutableStateFlow(PackOpeningUiState())
    val uiState: StateFlow<PackOpeningUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()

    init {
        initializePool()
    }

    fun initializePool() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(phase = PackPhase.LOADING_POOL, errorMessage = null)
            localRepository.getOrLoadRarityIdPool()
                .onSuccess { pool ->
                    idPoolByRarity = pool
                    prepareNextPack()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        phase = PackPhase.ERROR,
                        errorMessage = err.localizedMessage ?: "Erreur base SQLite CUT"
                    )
                }
        }
    }

    /**
     * Tire les 5 cartes instantanément en mémoire et prépare le sachet scellé.
     */
    fun prepareNextPack() {
        if (idPoolByRarity.isEmpty()) return
        viewModelScope.launch {
            val currentState = _uiState.value
            val result = engine.openBoosterFromSqlPool(
                state = currentState.playerState,
                idPoolByRarity = idPoolByRarity,
                hydrateCards = { ids: List<Int> -> localRepository.getCardsBySqlIds(ids) }
            )

            // Insertion réelle dans la base de données de collection du joueur
            val drawnCards = result.slots.map { it.card }
            val newlyDiscoveredIds = collectionRepository.addCardsToCollection(drawnCards)
            
            // Mise à jour du compte (UI) via ce qui a été persisté
            val cardIdsInPack = drawnCards.map { it.id }
            val updatedCounts = collectionRepository.getOwnedCountsForIds(cardIdsInPack)

            _uiState.value = currentState.copy(
                phase = PackPhase.SEALED_PACK,
                playerState = result.updatedState,
                currentPack = result,
                currentCardIndex = 0,
                isCurrentCardFaceDown = false,
                isGlitchUpgrading = false,
                isAutoSkipping = false,
                ownedCounts = updatedCounts,
                newCardIdsInCurrentPack = newlyDiscoveredIds
            )
        }
    }

    /**
     * Appelé quand le joueur a déchiré le booster.
     */
    fun onPackTornOpen() {
        if (_uiState.value.currentPack == null) return
        _uiState.value = _uiState.value.copy(
            phase = PackPhase.CARD_REVEAL,
            currentCardIndex = 0,
            isCurrentCardFaceDown = false,
            isGlitchUpgrading = false,
            isAutoSkipping = false
        )
    }

    /**
     * Passe à la carte suivante de la pile (ou au récapitulatif après la 5ème).
     */
    fun nextCardOrSummary() {
        val state = _uiState.value
        val pack = state.currentPack ?: return

        val nextIdx = state.currentCardIndex + 1
        if (nextIdx < pack.slots.size) {
            _uiState.value = state.copy(
                currentCardIndex = nextIdx,
                isCurrentCardFaceDown = false,
                isGlitchUpgrading = false
            )
        } else {
            _uiState.value = state.copy(
                phase = PackPhase.SUMMARY,
                isAutoSkipping = false
            )
        }
    }

    /**
     * Bouton Skip Rapide : va directement au récapitulatif des 5 cartes avec une animation d'éjection.
     */
    fun skipToSummary() {
        if (_uiState.value.phase == PackPhase.CARD_REVEAL) {
            _uiState.value = _uiState.value.copy(isAutoSkipping = true)
        } else {
            _uiState.value = _uiState.value.copy(phase = PackPhase.SUMMARY)
        }
    }
}

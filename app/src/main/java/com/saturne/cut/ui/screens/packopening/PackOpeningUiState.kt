package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState

enum class PackPhase {
    LOADING_POOL,
    ERROR,
    SEALED_PACK,   // Le booster attend d'être déchiré
    CARD_REVEAL,   // Le joueur effeuille les 5 cartes une par une
    SUMMARY        // Récapitulatif Bento des 5 cartes + Bouton Rejouer rapide
}

data class PackOpeningUiState(
    val phase: PackPhase = PackPhase.LOADING_POOL,
    val errorMessage: String? = null,
    val playerState: PlayerGachaState = PlayerGachaState(),
    val currentPack: BoosterPackResult? = null,
    val currentCardIndex: Int = 0,
    val isCurrentCardFaceDown: Boolean = false,
    val isGlitchUpgrading: Boolean = false,
    val isAutoSkipping: Boolean = false,
    val ownedCounts: Map<String, Int> = emptyMap(), // Compte les doublons
    val newCardIdsInCurrentPack: Set<String> = emptySet()
)

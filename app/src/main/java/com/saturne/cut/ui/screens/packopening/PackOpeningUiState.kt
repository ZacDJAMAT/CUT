package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState

enum class PackPhase {
    LOADING_POOL,
    ERROR,
    SEALED_PACK,  // Le booster attend d'être déchiré
    CARD_REVEAL,  // Le joueur effeuille les 5 cartes une par une
    SUMMARY       // Récapitulatif Bento des 5 cartes + Bouton Rejouer rapide
}

data class PackOpeningUiState(
    val phase: PackPhase = PackPhase.LOADING_POOL,
    val errorMessage: String? = null,
    val playerState: PlayerGachaState = PlayerGachaState(),
    val currentPack: BoosterPackResult? = null,
    val currentCardIndex: Int = 0,
    val isAutoSkipping: Boolean = false,
    /** Identifiants des cartes du pack jamais possédées (badge « NEW » de la révélation). */
    val newCardIdsInCurrentPack: Set<String> = emptySet(),
    /** Billets gagnés par chaque doublon du pack (id de carte → billets) ; vide pour un pack de départ. */
    val duplicateRewards: Map<String, Int> = emptyMap(),
    /** Solde de billets juste avant le crédit des doublons : point de départ du compteur pendant le bilan. */
    val billetsBeforePack: Int = 0,
    /** Rang (à partir de 1) du pack de départ du premier lancement affiché ; null pour un pack ordinaire. */
    val starterPackNumber: Int? = null,
)

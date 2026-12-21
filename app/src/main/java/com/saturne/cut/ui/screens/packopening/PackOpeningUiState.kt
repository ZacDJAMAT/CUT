package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PackStock

enum class PackPhase {
    LOADING_POOL,
    ERROR,
    RECHARGING,   // Plus de pack ordinaire en réserve (ou stock du compte pas encore lu) : on attend la recharge
    SEALED_PACK,  // Le booster attend d'être déchiré
    CARD_REVEAL,  // Le joueur effeuille les 5 cartes une par une
    SUMMARY       // Récapitulatif Bento des 5 cartes + Bouton Rejouer rapide
}

data class PackOpeningUiState(
    val phase: PackPhase = PackPhase.LOADING_POOL,
    val errorMessage: String? = null,
    /** Packs ordinaires disponibles, recalculés à chaque recharge et à chaque ouverture. */
    val stock: PackStock = PackStock.Unknown,
    /** Sachet au premier plan, celui qu'on coupe : son identité marque le pack (ou le groupe) coupé une seule fois. */
    val currentPack: BoosterPackResult? = null,
    /** Packs ouverts à la découpe : 1, ou plus après « Ouverture ×N » à plusieurs packs (pile de sachets derrière le premier). */
    val bundleSize: Int = 1,
    /**
     * Ce que montrent la lumière, la révélation et le bilan : le pack du premier plan, ou toutes les cartes du groupe
     * fusionnées (lumière de la meilleure carte de tous les packs).
     */
    val revealPack: BoosterPackResult? = null,
    /** Jeton qui avance chaque fois qu'un groupe est prêt : l'écran approche alors le sachet pour la découpe. */
    val bundleRequest: Int = 0,
    /** Packs supplémentaires en cours de tirage : les boutons attendent. */
    val preparingBundle: Boolean = false,
    val currentCardIndex: Int = 0,
    val isAutoSkipping: Boolean = false,
    /** Identifiants des cartes à révéler jamais possédées (badge « NEW » de la révélation). */
    val newCardIdsInCurrentPack: Set<String> = emptySet(),
    /** Billets gagnés par chaque doublon du pack (id de carte → billets) ; vide pour un pack de départ. */
    val duplicateRewards: Map<String, Int> = emptyMap(),
    /** Solde de billets juste avant le crédit des doublons : point de départ du compteur pendant le bilan. */
    val billetsBeforePack: Int = 0,
    /** Rang (à partir de 1) du pack de départ du premier lancement affiché ; null pour un pack ordinaire. */
    val starterPackNumber: Int? = null,
    /** Packs du lot payé en boutique (mode boutique) ; null dans l'onglet Boosters, où le stock décide. */
    val purchasedCount: Int? = null,
    /** Niveau du sachet montré : Standard pour les packs gratuits, le niveau acheté en boutique (couleur du logo). */
    val packTier: PackTier = PackTier.STANDARD,
)

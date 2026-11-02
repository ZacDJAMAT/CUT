package com.saturne.cut.domain.gacha.model

/**
 * Représente l'état persistant (ou en session) du joueur concernant ses tirages de gacha.
 * Utilisé pour la Pity.
 */
data class PlayerGachaState(
    val totalPacksOpened: Int = 0,
    val packsSinceLastRare: Int = 0,
    val packsSinceLastEpic: Int = 0,
    val ownedCardIds: Set<Int> = emptySet()
)

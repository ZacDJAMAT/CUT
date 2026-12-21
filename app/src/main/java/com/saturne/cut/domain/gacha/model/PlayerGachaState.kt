package com.saturne.cut.domain.gacha.model

/**
 * État du joueur pour ses tirages : packs ouverts (gardé sur l'appareil, il signale qu'un tirage a eu lieu ailleurs) et
 * cartes possédées (anti-doublon). Pas de pity : seule la rareté garantie de chaque pack s'applique.
 */
data class PlayerGachaState(
    val totalPacksOpened: Int = 0,
    val ownedCardIds: Set<Int> = emptySet()
)

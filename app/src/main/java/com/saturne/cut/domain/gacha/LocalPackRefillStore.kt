package com.saturne.cut.domain.gacha

import kotlinx.coroutines.flow.StateFlow

/**
 * Dernière ancre de recharge connue sur l'appareil (voir [PackRefill]), par propriétaire (`PackOwner`). Celle de
 * l'invité fait foi ; celle d'un compte retient ses ouvertures même si le serveur les refuse ou si son profil est
 * illisible.
 */
interface LocalPackRefillStore {
    /** Propriétaire → ancre ; absent tant qu'aucune ancre n'est connue pour lui. */
    val anchors: StateFlow<Map<String, Long>>

    suspend fun save(owner: String, anchorMs: Long)
}

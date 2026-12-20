package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.model.PackStock

/** Ce que fait l'écran quand le stock de packs change. */
internal enum class StockReaction {
    NONE,

    /** Un pack est disponible pendant l'attente : on prépare le sachet. */
    PREPARE,

    /** Le sachet ordinaire non coupé n'est plus couvert par le stock : il disparaît, l'écran attend la recharge. */
    WITHDRAW,

    /** Le stock ne couvre plus tout le groupe non coupé, mais encore un pack : le sachet redevient un pack seul. */
    DROP_BUNDLE,

    /** Le propriétaire a changé (connexion, déconnexion) : le sachet de l'ancien est retiré, un autre est préparé. */
    WITHDRAW_AND_PREPARE,
}

/**
 * Réaction à un nouveau stock. Un pack (ou un groupe) déjà coupé (ou de bienvenue, hors stock) n'est jamais retiré.
 *
 * @param ordinaryUncut sachet ordinaire affiché et pas encore coupé
 * @param coversBundle le stock couvre tous les packs du groupe préparé (toujours vrai pour un pack seul qui peut s'ouvrir)
 * @param ownerChanged le stock appartient à un autre propriétaire que le précédent
 * @param preparing une préparation de sachet est en cours
 */
internal fun stockReaction(
    phase: PackPhase,
    ordinaryUncut: Boolean,
    canOpen: Boolean,
    coversBundle: Boolean,
    ownerChanged: Boolean,
    preparing: Boolean,
): StockReaction {
    val sealedOrdinary = phase == PackPhase.SEALED_PACK && ordinaryUncut
    return when {
        sealedOrdinary && ownerChanged -> StockReaction.WITHDRAW_AND_PREPARE
        sealedOrdinary && !canOpen -> StockReaction.WITHDRAW
        sealedOrdinary && !coversBundle -> StockReaction.DROP_BUNDLE
        // Une préparation lancée pour l'ancien propriétaire est refaite pour le nouveau
        ownerChanged && preparing -> StockReaction.PREPARE
        phase == PackPhase.RECHARGING && canOpen && !preparing -> StockReaction.PREPARE
        else -> StockReaction.NONE
    }
}

/** Le stock couvre [packCount] packs ordinaires ; inconnu, il n'en couvre aucun. */
internal fun PackStock.covers(packCount: Int): Boolean = when (this) {
    PackStock.Unknown -> false
    is PackStock.Limited -> available >= packCount
}

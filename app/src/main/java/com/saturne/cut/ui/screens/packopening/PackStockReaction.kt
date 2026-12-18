package com.saturne.cut.ui.screens.packopening

/** Ce que fait l'écran quand le stock de packs change. */
internal enum class StockReaction {
    NONE,

    /** Un pack est disponible pendant l'attente : on prépare le sachet. */
    PREPARE,

    /** Le sachet ordinaire non coupé n'est plus couvert par le stock : il disparaît, l'écran attend la recharge. */
    WITHDRAW,

    /** Le propriétaire a changé (connexion, déconnexion) : le sachet de l'ancien est retiré, un autre est préparé. */
    WITHDRAW_AND_PREPARE,
}

/**
 * Réaction à un nouveau stock. Un pack déjà coupé (ou de bienvenue, hors stock) n'est jamais retiré.
 *
 * @param ordinaryUncut sachet ordinaire affiché et pas encore coupé
 * @param ownerChanged le stock appartient à un autre propriétaire que le précédent
 * @param preparing une préparation de sachet est en cours
 */
internal fun stockReaction(
    phase: PackPhase,
    ordinaryUncut: Boolean,
    canOpen: Boolean,
    ownerChanged: Boolean,
    preparing: Boolean,
): StockReaction {
    val sealedOrdinary = phase == PackPhase.SEALED_PACK && ordinaryUncut
    return when {
        sealedOrdinary && ownerChanged -> StockReaction.WITHDRAW_AND_PREPARE
        sealedOrdinary && !canOpen -> StockReaction.WITHDRAW
        // Une préparation lancée pour l'ancien propriétaire est refaite pour le nouveau
        ownerChanged && preparing -> StockReaction.PREPARE
        phase == PackPhase.RECHARGING && canOpen && !preparing -> StockReaction.PREPARE
        else -> StockReaction.NONE
    }
}

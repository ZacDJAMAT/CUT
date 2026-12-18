package com.saturne.cut.ui.screens.packopening

/** Effet du bouton « Retour » pendant l'ouverture d'un pack. */
internal enum class PackBackAction {
    /** Comme « PASSER » : les cartes restantes filent au bilan. */
    SKIP_TO_SUMMARY,

    /** Comme le bouton du bilan : les cartes partent dans la collection. */
    SEND_TO_COLLECTION,

    /** Retour absorbé sans effet : une transition est déjà en cours, la quitter casserait la séquence. */
    CONSUME,
}

/**
 * Ce que fait « Retour » selon l'étape de l'ouverture, ou null pour laisser la main aux autres gestionnaires
 * (sachet en gros plan, attente de la recharge, retour racine de l'app).
 *
 * Pendant la révélation et au bilan, « Retour » ne quitte jamais l'écran : il avance vers la fin du pack, comme les
 * boutons visibles. Tant que le sachet sort, que le saut est en cours ou que les cartes volent vers la collection,
 * un second appui est ignoré plutôt que de relancer l'action.
 */
internal fun packBackAction(
    phase: PackPhase,
    isPackExiting: Boolean,
    isAutoSkipping: Boolean,
    isSendingToCatalog: Boolean,
): PackBackAction? = when (phase) {
    PackPhase.CARD_REVEAL -> when {
        isPackExiting || isAutoSkipping -> PackBackAction.CONSUME
        else -> PackBackAction.SKIP_TO_SUMMARY
    }
    PackPhase.SUMMARY -> if (isSendingToCatalog) PackBackAction.CONSUME else PackBackAction.SEND_TO_COLLECTION
    PackPhase.LOADING_POOL, PackPhase.ERROR, PackPhase.RECHARGING, PackPhase.SEALED_PACK -> null
}

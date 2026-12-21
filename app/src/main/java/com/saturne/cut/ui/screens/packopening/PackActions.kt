package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.PackRefill
import com.saturne.cut.domain.gacha.model.PackStock

/**
 * État du bouton « Ouverture ×N » du bas de l'onglet Boosters.
 *
 * @property visible le bouton est montré (sachet au repos ou attente de la recharge)
 * @property enabled un sachet est prêt à être ouvert
 * @property openCount packs ouverts par le bouton, de 1 à [PackRefill.MAX_STOCK] : affiché dans son libellé
 * @property countdownTargetMs heure du prochain pack, affichée dans le bouton grisé ; null sans compte à rebours
 */
internal data class PackActions(
    val visible: Boolean,
    val enabled: Boolean,
    val openCount: Int,
    val countdownTargetMs: Long?,
) {
    /** Plus d'un pack : le chemin groupé, les autres sachets s'empilant derrière celui du premier plan. */
    val isBundle: Boolean get() = openCount > 1
}

/**
 * Bouton selon l'étape et le stock : il ouvre tout le stock jusqu'à [PackRefill.MAX_STOCK] packs. Un pack de bienvenue
 * s'ouvre seul (un par un, pour le tutoriel). Plus aucun pack : le bouton est grisé avec le temps avant le prochain.
 *
 * @param starter le sachet affiché est un pack de bienvenue (hors stock)
 * @param preparingBundle les packs supplémentaires sont en cours de tirage : rien ne se relance
 * @param purchasedCount mode boutique : le lot payé est déjà tiré, le bouton l'ouvre en entier, sans stock ni compte à rebours
 */
internal fun packActions(
    phase: PackPhase,
    stock: PackStock,
    starter: Boolean,
    preparingBundle: Boolean,
    purchasedCount: Int? = null,
): PackActions {
    val visible = phase == PackPhase.SEALED_PACK || phase == PackPhase.RECHARGING
    val available = when (stock) {
        PackStock.Unknown -> 0
        is PackStock.Limited -> minOf(stock.available, PackRefill.MAX_STOCK)
    }
    val countdown = (stock as? PackStock.Limited)?.takeIf { it.available == 0 && !starter && purchasedCount == null }?.nextPackAtMs
    return PackActions(
        visible = visible,
        enabled = phase == PackPhase.SEALED_PACK && !preparingBundle,
        openCount = purchasedCount ?: if (starter) 1 else available.coerceAtLeast(1),
        countdownTargetMs = countdown.takeIf { visible },
    )
}

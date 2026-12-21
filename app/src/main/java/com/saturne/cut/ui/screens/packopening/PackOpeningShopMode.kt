package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/*
 * Ce qui relie l'écran d'ouverture à la boutique : les packs payés qu'il montre (mode boutique) et, dans l'onglet
 * Boosters, le sachet préparé que rend périmé un achat.
 */

/**
 * Mode boutique : [show] reçoit chaque pack payé publié dans [purchases]. Le pack déjà présent est montré tout de suite,
 * à la création de l'écran, pour qu'aucune image ne précède le sachet.
 */
internal fun CoroutineScope.followPurchases(purchases: StateFlow<DrawnPack?>, show: (DrawnPack) -> Unit) {
    purchases.value?.let(show)
    launch { purchases.collect { drawn -> if (drawn != null) show(drawn) } }
}

/**
 * Lot payé montré scellé : déjà écrit par l'achat, son solde de départ est celui d'avant le crédit des doublons. Les
 * sachets s'empilent tout de suite ([PackOpeningUiState.bundleSize]) sans faire avancer `bundleRequest` : c'est le bouton
 * « Ouverture ×N » qui approche le sachet, pas l'arrivée du lot.
 */
internal fun PackOpeningUiState.withPurchasedPack(drawn: DrawnPack) =
    withNewPack(drawn.pack, drawn.ownership, starterPackNumber = null)
        .withBundleContents(drawn.packCount, drawn.revealPack, drawn.ownership)
        .copy(billetsBeforePack = drawn.billetsBefore, purchasedCount = drawn.packCount, packTier = drawn.tier)

/** Appelle [onWrite] après chaque écriture de la pity sur l'appareil (pack acheté en boutique, notamment). */
internal fun CoroutineScope.watchPityWrites(prefs: GachaStatePrefs, onWrite: suspend () -> Unit) {
    launch { prefs.changes().collect { onWrite() } }
}

/**
 * Vrai si le sachet [shownPack] doit être retiré et tiré à nouveau : sachet ordinaire encore scellé, pas coupé
 * ([persistedPack]), dont la pity de départ [drawnFrom] n'est plus celle de l'appareil ([currentPity]). Il ignorerait
 * sinon le pack acheté entre-temps (pity, anti-doublon, badges « NEW »). Un pack de bienvenue n'est jamais retiré.
 */
internal fun shouldWithdrawStaleDraw(
    state: PackOpeningUiState,
    shownPack: BoosterPackResult,
    persistedPack: BoosterPackResult?,
    drawnFrom: PlayerGachaState?,
    currentPity: PlayerGachaState,
): Boolean = state.phase == PackPhase.SEALED_PACK &&
    state.currentPack === shownPack &&
    state.starterPackNumber == null &&
    persistedPack !== shownPack &&
    drawnFrom != null &&
    drawnFrom != currentPity

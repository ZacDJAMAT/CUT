package com.saturne.cut.domain.wallet

import kotlinx.coroutines.flow.StateFlow

/** Portefeuille de l'appareil, utilisé quand aucun compte n'est connecté (build sans Firebase). */
interface LocalWalletStore {
    val wallet: StateFlow<Wallet>

    /** Ajoute les deltas (négatifs pour une dépense) ; le résultat reste dans les bornes du portefeuille. */
    suspend fun adjust(billets: Int, statuettes: Int)
}

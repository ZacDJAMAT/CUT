package com.saturne.cut.domain.battle.online

/**
 * Port des reçus de mise du compte connecté (Firestore dans `data/`). Chaque appel lit le match, le reçu et le solde, puis
 * écrit dans la même transaction le reçu et la variation du solde ([StakeLedger.reconcile]) : jamais deux fois le même
 * débit ni le même gain.
 */
interface StakeStore {
    /** Amène le reçu du match [code] à l'état du match (payer d'avance, ou régler). Sans effet s'il n'y a rien à faire. */
    suspend fun sync(code: String): Result<Unit>

    /** Codes des matchs dont le reçu n'est pas encore réglé. */
    suspend fun unsettled(): Result<List<String>>
}

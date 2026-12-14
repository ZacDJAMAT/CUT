package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.ActiveSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Recopie l'avancement du tutoriel sur le compte de la session ouverte : à l'ouverture, puis à chaque avancée. Au mieux :
 * un échec (hors ligne, recul refusé par les règles) n'est pas retenté, l'avancée suivante repartira.
 * Hors session, rien n'est envoyé : la remise à zéro d'un changement de compte n'atteint jamais un compte.
 *
 * @param push écriture sur le compte [uid] (`ProfileStore.updateTutorialProgress`)
 */
class TutorialProgressPublisher(
    private val sessions: Flow<ActiveSession?>,
    private val progress: Flow<AccountTutorialProgress>,
    private val push: suspend (uid: String, progress: AccountTutorialProgress) -> Result<Unit>,
    private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            sessions.map { it?.uid }.distinctUntilChanged().collectLatest { uid ->
                if (uid != null) progress.collect { push(uid, it) }
            }
        }
    }
}

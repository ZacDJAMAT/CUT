package com.saturne.cut.data.sync

import android.util.Log
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.LocalCollectionStore
import com.saturne.cut.domain.account.RemoteCollectionStore
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Synchronise la collection locale avec le compte tant qu'une session est ouverte, dans les deux sens :
 * - envoi : les cartes « dirty » partent par lots, sous la part de la session ;
 * - réception : les changements du compte (autres appareils) sont appliqués à la collection locale.
 *
 * L'ouverture d'un pack n'attend jamais le réseau : elle marque les cartes, ce syncer les envoie ensuite.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionSyncer(
    private val sessions: StateFlow<ActiveSession?>,
    private val local: LocalCollectionStore,
    private val remote: RemoteCollectionStore,
    private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch { pushWhileDirty() }
        scope.launch { pullWhileOpen() }
    }

    /**
     * Relancé seulement quand il faut commencer ou arrêter d'envoyer (session ouverte avec des cartes en attente,
     * ou plus rien à faire). Une variation du nombre de cartes en attente ne relance pas l'envoi en cours :
     * l'annuler en plein commit empilerait des lots identiques hors ligne. La boucle d'envoi relit elle-même les cartes.
     */
    private suspend fun pushWhileDirty() {
        combine(sessions, local.observeDirtyCount()) { session, dirty -> session.takeIf { dirty > 0 } }
            .distinctUntilChanged()
            .collectLatest { session -> if (session != null) pushPending(session) }
    }

    /**
     * Envoie les lots jusqu'à épuisement. Les écritures sont idempotentes (valeur absolue par session) :
     * un envoi interrompu ou répété ne fausse rien. En cas d'échec, nouvel essai avec une attente croissante.
     */
    private suspend fun pushPending(session: ActiveSession) {
        var retryDelay = INITIAL_RETRY_DELAY
        while (true) {
            val batch = local.dirtyBatch(PUSH_BATCH_SIZE)
            if (batch.isEmpty()) return
            remote.pushCards(session.uid, session.sessionId, batch)
                .onSuccess {
                    local.markSent(batch)
                    retryDelay = INITIAL_RETRY_DELAY
                }
                .onFailure { error ->
                    Log.w(TAG, "Envoi de ${batch.size} cartes échoué, nouvel essai dans $retryDelay", error)
                    delay(retryDelay)
                    retryDelay = (retryDelay * 2).coerceAtMost(MAX_RETRY_DELAY)
                }
        }
    }

    /** Écoute la collection du compte pendant la session ; arrêtée dès qu'elle se ferme. */
    private suspend fun pullWhileOpen() {
        sessions.collectLatest { session ->
            if (session == null) return@collectLatest
            remote.observeCardChanges(session.uid)
                // Écoute refusée (compte supprimé, droits) : on attend la prochaine session plutôt que de boucler
                .catch { error -> Log.w(TAG, "Écoute de la collection du compte interrompue", error) }
                .collect { changes -> local.applyRemote(changes, session.sessionId) }
        }
    }

    private companion object {
        const val TAG = "CollectionSyncer"

        /** Sous la limite de 500 écritures d'un lot Firestore. */
        const val PUSH_BATCH_SIZE = 400
        val INITIAL_RETRY_DELAY: Duration = 5.seconds
        val MAX_RETRY_DELAY: Duration = 60.seconds
    }
}

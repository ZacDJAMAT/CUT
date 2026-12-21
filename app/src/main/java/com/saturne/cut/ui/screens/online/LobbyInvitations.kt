package com.saturne.cut.ui.screens.online

import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.social.GameInviteStore
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.domain.social.SocialException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Appels d'invitation du salon : envoyer, écouter, retirer. Aucun état ici : le ViewModel du salon reste seul auteur de
 * son état. Chaque appel ponctuel est borné à [timeoutMs] (au-delà, [SocialError.NETWORK]). [myUid] : compte connecté.
 *
 * La borne n'annule que l'attente : une écriture Firestore déjà en file part quand le réseau revient. C'est bénin ici :
 * une invitation écrite trop tard vise un salon fermé et s'éteint avec son TTL, une suppression tardive est sans effet.
 */
internal class LobbyInvitations(
    private val store: GameInviteStore,
    private val myUid: () -> String?,
    private val timeoutMs: Long,
) {
    /** Vrai tant que mon invitation à [toUid] est vivante. */
    fun sent(toUid: String): Flow<Boolean> = store.observeSent(toUid)

    suspend fun isBusy(uid: String): Boolean = withTimeoutOrNull(timeoutMs) { store.isBusy(uid) } ?: false

    suspend fun send(toUid: String, code: String, myName: String): Result<Unit> = bounded { store.send(toUid, code, myName) }

    /** Retire une invitation reçue (refusée, ou acceptée : elle a servi). */
    suspend fun remove(invite: GameInvite): Result<Unit> {
        val me = myUid() ?: return Result.failure(SocialException(SocialError.NOT_SIGNED_IN))
        return bounded { store.delete(invite.fromUid, me) }
    }

    /** Retire mes invitations envoyées à [toUids], au mieux : un échec est ignoré, le TTL les supprimera. */
    suspend fun withdraw(toUids: Collection<String>) {
        val me = myUid() ?: return
        toUids.forEach { bounded { store.delete(me, it) } }
    }

    private suspend fun bounded(block: suspend () -> Result<Unit>): Result<Unit> =
        withTimeoutOrNull(timeoutMs) { block() } ?: Result.failure(SocialException(SocialError.NETWORK))
}

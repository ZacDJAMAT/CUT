package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.CollectionOwnershipStore
import com.saturne.cut.domain.account.LocalCollectionStore
import com.saturne.cut.domain.account.RemoteCollectionStore
import kotlinx.coroutines.flow.first

/**
 * Rattachement de la collection de l'appareil à un compte : fusion de la collection invitée, reprise
 * d'une session, réparation après restauration d'une sauvegarde, retour en invité.
 * Toujours appelé sous le verrou de [SessionRepository] : ces étapes ne s'entrelacent jamais.
 */
internal class CollectionAttachment(
    private val remoteCollection: RemoteCollectionStore,
    private val localCollection: LocalCollectionStore,
    private val ownership: CollectionOwnershipStore,
    private val newSessionId: () -> String,
) {
    /**
     * Un propriétaire sans session signale une restauration depuis une sauvegarde (la session en est exclue) :
     * les parts locales viennent de l'appareil d'origine. Elles sont remises à zéro sous une nouvelle session,
     * l'écoute du compte reconstruit les totaux.
     */
    suspend fun repairRestoredBackup() {
        val owner = ownership.ownerUid() ?: return
        if (ownership.sessionId() != null) return
        localCollection.resetLocalShares()
        ownership.attach(owner, newSessionId())
    }

    /**
     * Vrai si la collection appartient à un autre compte que [uid] (null = un compte pas encore créé) et
     * contient des cartes jamais envoyées : ouvrir un autre compte les effacerait.
     * N'a de sens qu'en l'absence de session ouverte.
     */
    suspend fun holdsUnsavedCardsOfAnotherAccount(uid: String?): Boolean {
        val owner = ownership.ownerUid() ?: return false
        return owner != uid && localCollection.observeDirtyCount().first() > 0
    }

    /** Rattache la collection au compte [uid] ; renvoie l'identifiant de session sous lequel publier. */
    suspend fun attach(uid: String): Result<String> {
        repairRestoredBackup()
        val owner = ownership.ownerUid()
        if (owner == uid) {
            ownership.sessionId()?.let { return Result.success(it) }
        }
        if (holdsUnsavedCardsOfAnotherAccount(uid)) {
            return Result.failure(AccountException(AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED))
        }
        // Lecture réseau hors transaction ; la fusion relit la collection locale dans sa propre transaction
        val remote = remoteCollection.fetchAllCards(uid).getOrElse { return Result.failure(it) }
        // Collection d'un autre compte (tout envoyé) : elle disparaît ; collection invitée : elle est versée
        localCollection.mergeGuestInto(remote, keepGuest = owner == null)
        val sessionId = newSessionId()
        ownership.attach(uid, sessionId)
        return Result.success(sessionId)
    }

    /**
     * Repasse l'appareil en invité, collection vide. Une collection jamais rattachée (fusion échouée)
     * est encore la collection invitée : elle est conservée.
     */
    suspend fun becomeGuest() {
        if (ownership.ownerUid() == null) return
        localCollection.clear()
        ownership.detach()
    }
}

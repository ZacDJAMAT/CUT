package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.CollectionOwnershipStore
import com.saturne.cut.domain.account.LocalAccountData
import com.saturne.cut.domain.account.LocalCollectionStore
import com.saturne.cut.domain.account.RemoteCollectionStore
import kotlinx.coroutines.flow.first

/**
 * Collection rattachée sous la session [sessionId]. [fresh] : elle vient d'être remplacée par celle du compte (autre compte,
 * ou appareil invité), les données locales du compte précédent ont été effacées ; [tutorial] est alors l'avancement lu
 * sur le serveur (null : compte sans profil, donc nouveau).
 */
internal data class Attached(val sessionId: String, val fresh: Boolean, val tutorial: AccountTutorialProgress? = null)

/**
 * Rattachement de la collection de l'appareil à un compte : remplacement par la collection du compte, reprise
 * d'une session, réparation après restauration d'une sauvegarde, retour en invité.
 * Toujours appelé sous le verrou de [SessionRepository] : ces étapes ne s'entrelacent jamais.
 *
 * @param localData decks et avancement du tutoriel, effacés avec la collection à chaque changement de compte
 */
internal class CollectionAttachment(
    private val remoteCollection: RemoteCollectionStore,
    private val localCollection: LocalCollectionStore,
    private val ownership: CollectionOwnershipStore,
    private val newSessionId: () -> String,
    private val localData: LocalAccountData,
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

    /**
     * Rattache la collection au compte [uid] ; renvoie la session sous laquelle publier.
     * @param fetchTutorial avancement du compte lu sur le serveur, demandé seulement au remplacement de la collection et
     *   avant tout effacement : un échec annule le rattachement (jamais de packs de bienvenue redonnés faute de lecture)
     */
    suspend fun attach(uid: String, fetchTutorial: suspend () -> Result<AccountTutorialProgress?>): Result<Attached> {
        repairRestoredBackup()
        val owner = ownership.ownerUid()
        if (owner == uid) {
            ownership.sessionId()?.let { return Result.success(Attached(it, fresh = false)) }
        }
        if (holdsUnsavedCardsOfAnotherAccount(uid)) {
            return Result.failure(AccountException(AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED))
        }
        // Lecture réseau hors transaction ; la fusion relit la collection locale dans sa propre transaction
        val remote = remoteCollection.fetchAllCards(uid).getOrElse { return Result.failure(it) }
        val tutorial = fetchTutorial().getOrElse { return Result.failure(it) }
        // Collection d'un autre compte (tout envoyé) ou collection invitée : elle disparaît, jamais versée dans le compte
        // (sinon des cartes passeraient d'un compte à l'autre par l'appareil). Ses decks et son tutoriel aussi.
        localData.purge()
        localCollection.mergeGuestInto(remote, keepGuest = false)
        val sessionId = newSessionId()
        ownership.attach(uid, sessionId)
        return Result.success(Attached(sessionId, fresh = true, tutorial = tutorial))
    }

    /**
     * Repasse l'appareil en invité : collection, decks et tutoriel vidés. Une collection jamais rattachée (fusion
     * échouée) est encore la collection invitée : elle est conservée.
     */
    suspend fun becomeGuest() {
        if (ownership.ownerUid() == null) return
        localCollection.clear()
        localData.purge()
        ownership.detach()
    }
}

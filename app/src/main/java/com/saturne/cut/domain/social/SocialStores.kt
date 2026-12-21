package com.saturne.cut.domain.social

import kotlinx.coroutines.flow.Flow

/**
 * Efface les données sociales d'un compte à sa suppression : les deux côtés de chaque amitié, demandes, invitations et code ami.
 * Idempotent : ce qui est déjà absent n'est pas une erreur.
 */
fun interface SocialEraser {
    /** Avant la suppression du profil. */
    suspend fun eraseAll(uid: String): Result<Unit>

    /**
     * Après la suppression du profil, avant celle du compte : ce que les règles ne laissent effacer qu'à un compte sans
     * profil (le compteur anti-spam, qui ne doit pas pouvoir être remis à zéro par un compte actif). Au mieux : un échec
     * n'empêche pas la suppression du compte.
     */
    suspend fun eraseAfterProfile(uid: String): Result<Unit> = Result.success(Unit)

    companion object {
        /** Rien à effacer (sans Firebase, et tests qui ne portent pas sur les amis). */
        val NONE = SocialEraser { Result.success(Unit) }
    }
}

/**
 * Amis et demandes d'ami du compte connecté ; les échecs sont des [SocialException] dans le [Result]. Les écritures ne
 * réussissent qu'une fois confirmées par le serveur. Les flux restent vides sans compte connecté. Le refus est
 * silencieux : une demande refusée disparaît des demandes reçues mais reste dans les demandes envoyées, où l'écran la
 * montre toujours « En attente ».
 */
interface FriendsStore : SocialEraser {
    /** Code ami du compte, créé au premier appel. */
    suspend fun myCode(): Result<String>

    /** Compte propriétaire du [code] (au format de [FriendCodeRules]) ; null si aucun. */
    suspend fun findByCode(code: String): Result<String?>

    /** Amis, triés par pseudo. */
    fun observeFriends(): Flow<List<Friend>>

    /** Demandes reçues, en attente de réponse (sans celles déjà refusées). */
    fun observeIncoming(): Flow<List<FriendRequest>>

    /** Demandes envoyées sans réponse visible, refusées comprises ([FriendRequest.declined], jamais montré à l'expéditeur). */
    fun observeOutgoing(): Flow<List<FriendRequest>>

    /** Échecs : OWN_CODE, ALREADY_FRIENDS, ALREADY_SENT (aussi pour une demande refusée), TOO_SOON, CODE_UNKNOWN (compte disparu). */
    suspend fun sendRequest(toUid: String, myName: String): Result<Unit>

    /** Accepte une demande reçue : les deux fiches d'ami sont créées et la demande disparaît. */
    suspend fun accept(request: FriendRequest): Result<Unit>

    /** Refuse en silence une demande reçue : l'expéditeur n'en est pas informé. */
    suspend fun decline(request: FriendRequest): Result<Unit>

    /** Retire la demande en attente envoyée à [toUid]. */
    suspend fun cancel(toUid: String): Result<Unit>

    /** Retire l'amitié des deux côtés. */
    suspend fun remove(friendUid: String): Result<Unit>

    /**
     * Dernier signal de présence (millisecondes) de chacun des amis [friendUids] qui en a un, au fil de ses changements.
     * Un ami sans signal (hors ligne, ou présence jamais écrite) est absent de la table ; l'appelant juge de la fraîcheur
     * ([PresenceRules]).
     */
    fun observePresence(friendUids: Collection<String>): Flow<Map<String, Long>>

    /** Écrit mon signal de présence (heure du serveur) : mes amis me voient en ligne. */
    suspend fun touchPresence(busy: Boolean): Result<Unit>

    /** Efface mon signal de présence : mes amis me voient hors ligne tout de suite. */
    suspend fun clearPresence(): Result<Unit>

    /** Bilan de mes duels en ligne, par ami. */
    fun observeDuels(): Flow<Map<String, DuelRecord>>

    /** Ajoute l'issue du match [matchCode] au bilan contre [friendUid] ; un match déjà compté ne l'est pas deux fois. */
    suspend fun recordDuel(friendUid: String, matchCode: String, outcome: DuelOutcome): Result<Unit>
}

/** Invitations à un combat en ligne entre amis ; mêmes conventions que [FriendsStore]. */
interface GameInviteStore {
    /** Vrai si l'ami [uid] est en partie en ce moment ; faux quand on ne le sait pas (hors ligne, échec). */
    suspend fun isBusy(uid: String): Boolean = false

    /**
     * Invite l'ami [toUid] dans le salon [code] du compte connecté (plusieurs invitations par salon possibles).
     * [myName] : pseudo de l'hôte tel qu'écrit dans le salon. Échecs : NOT_FRIENDS, TOO_SOON, LOBBY_CLOSED.
     */
    suspend fun send(toUid: String, code: String, myName: String): Result<Unit>

    /**
     * Invitations reçues, sans filtre de durée de vie : l'appelant garde celles où [InviteRules.isLive] est vrai à
     * l'instant voulu (une liste émise ne se rafraîchit pas avec l'horloge).
     */
    fun observeIncoming(): Flow<List<GameInvite>>

    /** Vrai tant que le compte connecté a une invitation vivante envoyée à [toUid]. */
    fun observeSent(toUid: String): Flow<Boolean>

    /** Supprime l'invitation de [fromUid] à [toUid] (l'un ou l'autre peut le faire) ; absente : sans effet. */
    suspend fun delete(fromUid: String, toUid: String): Result<Unit>
}

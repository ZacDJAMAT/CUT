package com.saturne.cut.ui.screens.friends

import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendStatus
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.domain.social.SocialError

/** Ce que l'écran Amis peut montrer, selon les comptes et la session. */
enum class FriendsAccess {
    /** Droits pas encore relus (écran pas encore ouvert). */
    CHECKING,

    /** Compte connecté : l'écran complet. */
    READY,

    /** Build sans Firebase : pas d'amis. */
    NO_ACCOUNTS,

    /** Aucun compte connecté. */
    NOT_SIGNED_IN,
}

/** Code ami du compte : en lecture, lu, ou illisible. */
sealed interface FriendsCode {
    data object Loading : FriendsCode

    data class Ready(val code: String) : FriendsCode

    data class Failed(val error: SocialError) : FriendsCode
}

/** Lecture des listes (amis, demandes reçues et envoyées). */
enum class FriendsLists { LOADING, READY, FAILED }

/** Retour de la dernière action, annoncé sous le code ami. */
sealed interface FriendsNotice {
    data object RequestSent : FriendsNotice

    /** Demande envoyée retirée par l'expéditeur. */
    data object RequestCancelled : FriendsNotice

    data class Accepted(val name: String) : FriendsNotice

    /** Limite d'amis atteinte côté client : rien n'est écrit. */
    data object LimitReached : FriendsNotice

    data class Error(val error: SocialError) : FriendsNotice
}

/**
 * État de l'écran Amis.
 * @property codeInput saisie du code d'un ami (majuscules, longueur bornée)
 * @property sending une demande est en cours d'envoi
 * @property pending comptes dont une action (accepter, refuser, annuler, retirer) est en cours
 * @property confirmRemove ami dont le retrait attend une confirmation
 */
data class FriendsUiState(
    val access: FriendsAccess = FriendsAccess.CHECKING,
    val myCode: FriendsCode = FriendsCode.Loading,
    val lists: FriendsLists = FriendsLists.LOADING,
    val friends: List<Friend> = emptyList(),
    val incoming: List<FriendRequest> = emptyList(),
    val outgoing: List<FriendRequest> = emptyList(),
    val codeInput: String = "",
    val sending: Boolean = false,
    val pending: Set<String> = emptySet(),
    val notice: FriendsNotice? = null,
    val confirmRemove: Friend? = null,
    /** Présence et bilan de chaque ami, par compte ; un ami sans entrée est hors ligne, sans duel. */
    val status: Map<String, FriendStatus> = emptyMap(),
) {
    /** Statut de l'ami [uid] : hors ligne et sans duel tant qu'il n'est pas lu. */
    fun statusOf(uid: String): FriendStatus = status[uid] ?: FriendStatus()

    /** Le code saisi a la longueur d'un code ami : l'envoi est possible. */
    val codeComplete: Boolean get() = codeInput.length == FriendCodeRules.LENGTH

    /** Erreur qui porte sur le code saisi : affichée sous le champ, et non dans le message général. */
    val codeError: SocialError?
        get() = (notice as? FriendsNotice.Error)?.error?.takeIf { it in CODE_ERRORS }

    private companion object {
        val CODE_ERRORS = setOf(SocialError.CODE_UNKNOWN, SocialError.OWN_CODE, SocialError.ALREADY_FRIENDS, SocialError.ALREADY_SENT)
    }
}

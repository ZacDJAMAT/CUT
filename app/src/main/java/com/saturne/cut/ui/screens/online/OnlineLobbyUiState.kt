package com.saturne.cut.ui.screens.online

import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.ui.screens.battle.online.OnlineBattleSession
import com.saturne.cut.ui.screens.battle.online.OnlineBattleSetup
import com.saturne.cut.ui.screens.battle.online.OnlineResume

/** Ce que le joueur peut faire dans le salon. */
enum class LobbyAccess {
    /** Vérification en cours (compte, deck). */
    CHECKING,
    READY,
    /** Aucun compte connecté. */
    NOT_SIGNED_IN,
    /** Build sans comptes : le jeu en ligne n'existe pas. */
    NO_ACCOUNTS,
    /** Le deck actif n'est pas complet : créer ou rejoindre est impossible (reprendre reste possible). */
    DECK_NOT_READY,
}

/** Ami que l'hôte peut inviter dans son salon ; [sent] : invitation vivante (ou en cours d'envoi) pour ce salon. */
data class InvitableFriend(val uid: String, val name: String, val sent: Boolean = false)

/** Retour d'une invitation : envoyée, refusée par l'ami, ou échec. */
sealed interface InviteNotice {
    data class Sent(val name: String) : InviteNotice
    data class Declined(val name: String) : InviteNotice
    data class Failed(val error: SocialError) : InviteNotice
}

/** Étapes exclusives du salon. */
sealed interface LobbyStep {
    /** Accueil : créer, rejoindre par code, reprendre. */
    data object Home : LobbyStep
    data object Creating : LobbyStep
    /** L'hôte attend son invité ; [code] à partager. */
    data class Hosting(val code: String) : LobbyStep
    data object Joining : LobbyStep
    /** L'invité a rejoint le salon de [hostName] et attend que la partie commence. */
    data class AwaitingHost(val code: String, val hostName: String) : LobbyStep
    /** Decks et graine en préparation. */
    data object Starting : LobbyStep
    data object Resuming : LobbyStep

    /** Recherche d'un adversaire : un salon public rejoint, ou le sien ouvert en attendant. */
    data object Searching : LobbyStep
}

/** Message d'échec du salon : une erreur du jeu en ligne, ou un salon fermé par l'autre joueur (ou déjà terminé). */
sealed interface LobbyError {
    data class Online(val error: OnlineError) : LobbyError
    data object MatchClosed : LobbyError

    /** La recherche d'adversaire n'a trouvé personne dans le délai. */
    data object NoOpponent : LobbyError
}

/**
 * Match prêt, à lancer une seule fois par le hub (puis [OnlineLobbyViewModel.onLaunchHandled]) ; [session] est déjà
 * reliée au salon : à la fin du match, le match enregistré pour la reprise est oublié.
 */
sealed interface LobbyLaunch {
    val session: OnlineBattleSession

    /** [afterSearch] : la partie suit une recherche d'adversaire, dont l'écran a déjà montré les deux joueurs. */
    class Start(val setup: OnlineBattleSetup, override val session: OnlineBattleSession, val afterSearch: Boolean = false) : LobbyLaunch
    class Resume(val resume: OnlineResume, override val session: OnlineBattleSession) : LobbyLaunch
}

data class OnlineLobbyUiState(
    val access: LobbyAccess = LobbyAccess.CHECKING,
    val step: LobbyStep = LobbyStep.Home,
    /** Saisie du code, déjà en majuscules, au plus [OnlineProtocol.CODE_LENGTH] caractères. */
    val codeInput: String = "",
    val error: LobbyError? = null,
    /** Code du match en cours enregistré sur l'appareil, à reprendre ; null s'il n'y en a pas. */
    val resumable: String? = null,
    /** Le match à reprendre vient de la recherche d'adversaire : il est (ou peut être) misé, l'abandon se confirme. */
    val resumeStaked: Boolean = false,
    /** J'ai gagné ce match aux points : il attend la concession du perdant, « Abandonner » n'est pas proposé. */
    val resumeLocked: Boolean = false,
    val launch: LobbyLaunch? = null,
    /** Invitations reçues encore vivantes ; vide sans invitations (build sans Firebase, invité) : section absente. */
    val invites: List<GameInvite> = emptyList(),
    /** Amis à inviter pendant l'attente de l'invité ; vide : section absente. */
    val friends: List<InvitableFriend> = emptyList(),
    /** Pause anti-spam après une invitation (ou pendant son envoi) : « Inviter » est désactivé. */
    val inviteCooldown: Boolean = false,
    val inviteNotice: InviteNotice? = null,
    /** Pseudo de l'hôte et fin du salon (horloge de l'appareil) pendant [LobbyStep.Hosting] ; null en dehors. */
    val hostName: String? = null,
    val hostingExpiresAtMillis: Long? = null,
    /** Mon pseudo pendant la recherche d'adversaire ; null en dehors. */
    val playerName: String? = null,
    /** Pseudo de l'adversaire dès qu'il est trouvé (la recherche affiche alors son arrivée) ; null tant qu'on cherche. */
    val searchOpponent: String? = null,
) {
    /** L'écran de recherche d'adversaire remplace le salon. */
    val matchmaking: Boolean get() = step == LobbyStep.Searching || searchOpponent != null

    /** Le code saisi a la forme d'un code d'invitation. */
    val codeComplete: Boolean get() = OnlineProtocol.normalizeCode(codeInput) != null
}

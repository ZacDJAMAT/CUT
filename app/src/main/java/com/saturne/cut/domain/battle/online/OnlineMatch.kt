package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.model.Side

/** Place d'un joueur dans un match : l'hôte joue toujours le camp A, l'invité le camp B (et voit la partie en miroir). */
enum class Seat(val side: Side) {
    HOST(Side.A),
    GUEST(Side.B);

    val opponent: Seat get() = if (this == HOST) GUEST else HOST

    companion object {
        fun of(side: Side): Seat = if (side == Side.A) HOST else GUEST
    }
}

enum class MatchStatus {
    /** Créé par l'hôte, en attente d'un invité. */
    WAITING,
    /** L'invité a rejoint ; l'hôte doit révéler son secret pour fixer la graine. */
    JOINED,
    /** Graine connue des deux côtés : la partie se joue. */
    PLAYING,
    /** Terminé (voir [MatchEnd]). */
    FINISHED,
}

/** Comment un match s'est terminé. */
enum class EndReason {
    /** Fin normale au dernier tour, par les captures. */
    SCORE,
    /** Un joueur a quitté la partie. */
    ABANDON,
    /** L'adversaire n'a pas joué dans le délai ([OnlineProtocol.CLAIM_DELAY_S]) et la victoire a été réclamée. */
    CLAIM,
    /** Un coup refusé par le moteur ou illisible. */
    INVALID_MOVE,
    /** Les deux appareils n'ont plus le même état ([StateDigest] différent). */
    DESYNC,
}

/** [winner] : null pour une égalité, ou une fin sans vainqueur (désynchronisation). */
data class MatchEnd(val reason: EndReason, val winner: Seat?)

/**
 * Un match vu par un participant. Les pseudos sont recopiés dans le match (les profils ne sont lisibles que par leur
 * propriétaire). Les decks sont des ids de cartes, reconstruits par chaque appareil avec le même chargeur.
 */
data class MatchInfo(
    val code: String,
    val hostUid: String,
    val guestUid: String?,
    val hostName: String,
    val guestName: String?,
    val hostDeck: List<String>,
    val guestDeck: List<String>?,
    val rulesVersion: Int,
    val catalogVersion: Int,
    /** Engagement de l'hôte sur son secret ([MatchSeed.commit]), publié à la création. */
    val seedHash: String,
    val guestSecret: String?,
    /** Révélé seulement après l'arrivée de l'invité. */
    val hostSecret: String?,
    val status: MatchStatus,
    val end: MatchEnd?,
    /** Tour auquel le match s'est arrêté (réclamation, coup invalide, désynchronisation, dernier tour) ; null sinon. */
    val endTurn: Int? = null,
    /** Horodatages du serveur, en millisecondes ; null tant que le serveur ne les a pas posés. */
    val createdAtMillis: Long? = null,
    val startedAtMillis: Long? = null,
    val endedAtMillis: Long? = null,
    /** Date après laquelle la politique TTL de Firestore peut supprimer le match. */
    val expiresAtMillis: Long? = null,
    /** Salon de la recherche d'adversaire (listé par [OnlineMatchStore.openLobbies]). */
    val public: Boolean = false,
    /**
     * Mise ([MatchStake]) : plafonds posés à la création et au join, Clap! et acceptations. Absents d'un match privé ou
     * d'une ancienne version de l'app.
     */
    val capA: Int? = null,
    val capB: Int? = null,
    val clapA: Int? = null,
    val clapB: Int? = null,
    val acceptedA: Boolean = false,
    val acceptedB: Boolean = false,
) {
    /** La mise du match ; null s'il n'en a pas (match privé, ou invité pas encore arrivé). */
    val stake: MatchStake?
        get() = if (public && capA != null && capB != null) MatchStake(capA, capB, clapA, clapB, acceptedA, acceptedB) else null

    fun uidOf(seat: Seat): String? = if (seat == Seat.HOST) hostUid else guestUid
    fun deckOf(seat: Seat): List<String>? = if (seat == Seat.HOST) hostDeck else guestDeck
    fun nameOf(seat: Seat): String? = if (seat == Seat.HOST) hostName else guestName
}

/** Échecs du salon et du match, traduits en messages par l'écran. */
enum class OnlineError {
    CODE_TAKEN,
    CODE_UNKNOWN,
    MATCH_FULL,
    EXPIRED,
    VERSION_MISMATCH,
    INVALID_DECK,
    HOST_SILENT,
    NETWORK,
    /** Aucun compte connecté : le jeu en ligne est réservé aux comptes. */
    NOT_SIGNED_IN,
    /** Moins que la mise de base ([ClapStakes.BASE]) : la recherche d'adversaire est refusée. */
    NOT_ENOUGH_BILLETS,
    /**
     * Le coup accepterait un Clap! adverse que l'écran n'a pas encore montré : il n'est pas envoyé, le joueur voit
     * l'annonce puis rejoue (ou quitte). Jamais affiché par le salon.
     */
    CLAP_UNSEEN,
}

/** Échec typé, transporté par un [Result]. */
class OnlineMatchException(val error: OnlineError, cause: Throwable? = null) : Exception(error.name, cause)

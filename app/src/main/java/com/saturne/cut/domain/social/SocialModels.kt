package com.saturne.cut.domain.social

/** Ami confirmé. Le pseudo est figé à l'acceptation (il ne suit pas les changements de pseudo de l'ami). */
data class Friend(
    val uid: String,
    val name: String,
    /** Date d'amitié (heure du serveur) ; null tant que le serveur ne l'a pas posée. */
    val sinceMillis: Long? = null,
)

/** Demande d'ami. [declined] : refusée en silence par le destinataire, elle bloque un renvoi jusqu'à son expiration. */
data class FriendRequest(
    val fromUid: String,
    val toUid: String,
    /** Pseudo de l'expéditeur, figé à l'envoi. */
    val fromName: String,
    val declined: Boolean = false,
    val createdAtMillis: Long? = null,
)

/** Invitation à rejoindre le salon [code] (combat en ligne) d'un ami. */
data class GameInvite(
    val fromUid: String,
    val fromName: String,
    val code: String,
    /** Heure du serveur ; null tant qu'il ne l'a pas posée : l'invitation est alors masquée (voir [InviteRules]). */
    val createdAtMillis: Long? = null,
)

/** Échecs des amis et des invitations, traduits en messages par l'écran. */
enum class SocialError {
    NOT_SIGNED_IN,
    CODE_UNKNOWN,
    OWN_CODE,
    ALREADY_FRIENDS,
    ALREADY_SENT,
    TOO_SOON,
    NOT_FRIENDS,
    LOBBY_CLOSED,
    FRIEND_BUSY,
    NETWORK,
    DENIED,
}

/** Échec typé, transporté par un [Result]. */
class SocialException(val error: SocialError, cause: Throwable? = null) : Exception(error.name, cause)

/** L'erreur sociale portée par cet échec ; tout autre échec (délai dépassé, exception inattendue) vaut [SocialError.NETWORK]. */
fun Throwable.toSocialError(): SocialError = (this as? SocialException)?.error ?: SocialError.NETWORK

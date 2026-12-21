package com.saturne.cut.data.remote.firebase

import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.social.DuelRecord
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.domain.social.GameInvite

/*
 * Conversion à la main entre les documents des amis et invitations et le domaine (voir OnlineMatchCodec). Les noms de
 * champs et les bornes sont ceux de `firestore.rules`. Le document vient d'un autre compte : le décodage est strict, un
 * document mal formé donne null (il est ignoré, jamais propagé).
 */

internal const val FRIENDS_COLLECTION = "friends"
internal const val SOCIAL_COLLECTION = "social"
internal const val FRIEND_CODES_COLLECTION = "friendCodes"
internal const val FRIEND_REQUESTS_COLLECTION = "friendRequests"
internal const val GAME_INVITES_COLLECTION = "gameInvites"
internal const val PRESENCE_COLLECTION = "presence"
internal const val DUELS_COLLECTION = "duels"
internal const val SOCIAL_CODE_DOC = "code"
internal const val SOCIAL_LIMITS_DOC = "limits"

internal object SocialFields {
    const val NAME = "name"
    const val SINCE = "since"
    const val FROM = "from"
    const val TO = "to"
    const val FROM_NAME = "fromName"
    const val STATUS = "status"
    const val CODE = "code"
    const val UID = "uid"
    const val DISPLAY_NAME = "displayName"
    const val CREATED_AT = "createdAt"
    const val EXPIRES_AT = "expiresAt"
    const val LAST_REQUEST_AT = "lastRequestAt"
    const val LAST_INVITE_AT = "lastInviteAt"
    const val AT = "at"
    const val BUSY = "busy"
    const val WINS = "wins"
    const val LOSSES = "losses"
    const val DRAWS = "draws"
    const val LAST_MATCH = "lastMatch"
    const val UPDATED_AT = "updatedAt"
}

internal const val STATUS_PENDING = "pending"
internal const val STATUS_DECLINED = "declined"

/** Demande refusée puis annulée par l'expéditeur : masquée des deux côtés, elle bloque le renvoi jusqu'à son échéance. */
internal const val STATUS_WITHDRAWN = "withdrawn"

private const val NAME_MIN = 3
private const val NAME_MAX = 20

/** Identifiant des documents `friendRequests` et `gameInvites`. */
internal fun pairId(from: String, to: String): String = "${from}_$to"

/** Pseudo valide : 3 à 20 points de code (comme `displayName` dans les règles). */
internal fun validSocialName(value: Any?): String? =
    (value as? String)?.takeIf { it.codePointCount(0, it.length) in NAME_MIN..NAME_MAX }

private fun uidOrNull(value: Any?): String? = (value as? String)?.takeIf { it.isNotEmpty() }

/** Fiche d'ami `users/{uid}/friends/{friendUid}` ; null si illisible. */
internal fun decodeFriend(friendUid: String, data: Map<String, Any?>?): Friend? {
    if (data == null || friendUid.isEmpty()) return null
    val name = validSocialName(data[SocialFields.NAME]) ?: return null
    val since = data[SocialFields.SINCE]
    if (since != null && millis(since) == null) return null
    return Friend(friendUid, name, millis(since))
}

/** Demande `friendRequests/{id}` ; null si illisible, retirée ([STATUS_WITHDRAWN]) ou si l'identifiant n'est pas `{from}_{to}`. */
internal fun decodeRequest(id: String, data: Map<String, Any?>?): FriendRequest? {
    if (data == null) return null
    val from = uidOrNull(data[SocialFields.FROM]) ?: return null
    val to = uidOrNull(data[SocialFields.TO]) ?: return null
    if (from == to || id != pairId(from, to)) return null
    val name = validSocialName(data[SocialFields.FROM_NAME]) ?: return null
    val declined = when (data[SocialFields.STATUS]) {
        STATUS_PENDING -> false
        STATUS_DECLINED -> true
        else -> return null
    }
    val created = data[SocialFields.CREATED_AT]
    if (created != null && millis(created) == null) return null
    return FriendRequest(from, to, name, declined, millis(created))
}

/** Invitation `gameInvites/{id}` ; null si illisible ou si l'identifiant n'est pas `{from}_{to}`. */
internal fun decodeInvite(id: String, data: Map<String, Any?>?): GameInvite? {
    if (data == null) return null
    val from = uidOrNull(data[SocialFields.FROM]) ?: return null
    val to = uidOrNull(data[SocialFields.TO]) ?: return null
    if (from == to || id != pairId(from, to)) return null
    val name = validSocialName(data[SocialFields.FROM_NAME]) ?: return null
    val code = (data[SocialFields.CODE] as? String)?.takeIf { OnlineProtocol.normalizeCode(it) == it } ?: return null
    val created = data[SocialFields.CREATED_AT]
    if (created != null && millis(created) == null) return null
    return GameInvite(from, name, code, millis(created))
}

/** Propriétaire d'un `friendCodes/{code}` ; null si le document est absent ou illisible. */
internal fun decodeCodeOwner(data: Map<String, Any?>?): String? = uidOrNull(data?.get(SocialFields.UID))

/** Code ami de `users/{uid}/social/code` ; null si le document est absent ou illisible. */
internal fun decodeMyCode(data: Map<String, Any?>?): String? =
    (data?.get(SocialFields.CODE) as? String)?.takeIf { FriendCodeRules.normalize(it) == it }

/** Dernier signal de présence `presence/{uid}` en millisecondes ; null si le document est absent ou illisible. */
internal fun decodePresence(data: Map<String, Any?>?): Long? = millis(data?.get(SocialFields.AT))

/** Signal de présence d'un joueur en partie. */
internal fun decodeBusy(data: Map<String, Any?>?): Boolean = data?.get(SocialFields.BUSY) == true

/** Bilan `users/{uid}/duels/{friendUid}` ; null si illisible (compteur absent, négatif ou au-delà de la borne). */
internal fun decodeDuel(data: Map<String, Any?>?): DuelRecord? {
    if (data == null) return null
    fun count(field: String): Int? = (data[field] as? Number)?.toLong()?.takeIf { it in 0..DuelRecord.MAX_COUNT }?.toInt()
    return DuelRecord(count(SocialFields.WINS) ?: return null, count(SocialFields.LOSSES) ?: return null, count(SocialFields.DRAWS) ?: return null)
}

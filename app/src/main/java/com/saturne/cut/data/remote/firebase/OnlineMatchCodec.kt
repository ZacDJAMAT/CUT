package com.saturne.cut.data.remote.firebase

import com.google.firebase.Timestamp
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchInfo
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.Seat
import java.util.Date

/*
 * Conversion à la main entre les documents des matchs en ligne et le domaine (pas de `toObject()`, voir FirestoreMappers).
 * Les noms de champs et les bornes sont ceux de `firestore.rules`. Le document vient d'un autre appareil : le décodage est
 * strict, un champ manquant, mal typé ou hors bornes rend le document illisible plutôt que d'être corrigé.
 */

internal const val ONLINE_MATCHES_COLLECTION = "onlineMatches"
internal const val TURNS_COLLECTION = "turns"
internal const val MOVES_COLLECTION = "moves"

internal object MatchFields {
    const val PUBLIC = "public"
    const val SEAT_A = "seatA"
    const val SEAT_B = "seatB"
    const val NAME_A = "nameA"
    const val NAME_B = "nameB"
    const val DECK_A = "deckA"
    const val DECK_B = "deckB"
    const val RULES_VERSION = "rulesVersion"
    const val CATALOG_VERSION = "catalogVersion"
    const val SEED_HASH = "seedHash"
    const val GUEST_SECRET = "guestSecret"
    const val HOST_SECRET = "hostSecret"
    const val STATUS = "status"
    const val ENDED_BY = "endedBy"
    const val END_TURN = "endTurn"
    const val RESULT = "result"
    const val CREATED_AT = "createdAt"
    const val STARTED_AT = "startedAt"
    const val ENDED_AT = "endedAt"
    const val EXPIRES_AT = "expiresAt"
    const val CAP_A = "capA"
    const val CAP_B = "capB"
    const val CLAP_A = "clapA"
    const val CLAP_B = "clapB"

    /** Clap! du camp de [seat] : tour du Clap!. */
    fun clapOf(seat: Seat): String = if (seat == Seat.HOST) CLAP_A else CLAP_B
}

internal object MoveFields {
    const val UID = "uid"
    const val PLACEMENTS = "placements"
    const val CHOICES = "choices"
    const val MOVES = "moves"
    const val RUSHES_PICK = "rushesPick"
    const val DIGEST = "digest"
    const val FORFEIT = "forfeit"
    const val CREATED_AT = "createdAt"
    const val EXPIRES_AT = "expiresAt"
    const val CARD = "card"
    const val ROOM = "room"
    const val REPLACES = "replaces"

    val ALL = setOf(UID, PLACEMENTS, CHOICES, MOVES, RUSHES_PICK, DIGEST, FORFEIT, CREATED_AT, EXPIRES_AT)
    val PLACEMENT_KEYS = setOf(CARD, ROOM, REPLACES)
    val MOVE_KEYS = setOf(CARD, ROOM)
}

/** Poses, déplacements et choix d'un coup : au plus une main entière (règles : `size() <= 12`). */
internal const val MAX_ACTIONS_PER_TURN = 12

/** Borne exclue des ids d'instance : cartes des decks sous 100, jetons à partir de 100. */
internal const val MAX_INSTANCE_ID = 1000

/** Empreinte [com.saturne.cut.domain.battle.online.StateDigest] : 64 bits en hexadécimal minuscule. */
private val DIGEST_FORMAT = Regex("[0-9a-f]{16}")

internal fun MatchStatus.storageKey(): String = name.lowercase()

internal fun EndReason.storageKey(): String = when (this) {
    EndReason.SCORE -> "score"
    EndReason.ABANDON -> "abandon"
    EndReason.CLAIM -> "claim"
    EndReason.INVALID_MOVE -> "invalid"
    EndReason.DESYNC -> "desync"
}

/** Camp du vainqueur ; sans vainqueur, `draw` pour une égalité aux points, `none` pour les autres fins. */
internal fun MatchEnd.resultKey(): String = winner?.side?.name ?: if (reason == EndReason.SCORE) RESULT_DRAW else RESULT_NONE

/** Champ `moves/{seat}` d'un siège : la lettre de son camp. */
internal fun Seat.moveDocId(): String = side.name

/** Coup à écrire, sans les horodatages (ajoutés par le store). */
internal fun OnlineTurn.toFields(uid: String): Map<String, Any?> = mapOf(
    MoveFields.UID to uid,
    MoveFields.PLACEMENTS to plan.placements.map { p ->
        mapOf(MoveFields.CARD to p.instanceId, MoveFields.ROOM to p.roomIndex, MoveFields.REPLACES to p.replaces)
    },
    MoveFields.MOVES to plan.moves.map { mapOf(MoveFields.CARD to it.instanceId, MoveFields.ROOM to it.toRoom) },
    MoveFields.CHOICES to plan.choices.entries.associate { (id, choice) -> id.toString() to choice.name },
    MoveFields.RUSHES_PICK to rushesPick,
    MoveFields.DIGEST to digest,
)

/** Coup par défaut d'un adversaire absent : un tour vide, marqué `forfeit` (les règles n'acceptent que cette forme). */
internal fun OnlineTurn.toDefaultFields(uid: String): Map<String, Any?> = toFields(uid) + (MoveFields.FORFEIT to true)

/** Coup adverse : [IncomingTurn.Malformed] au moindre écart, ce qui termine la partie en « coup invalide ». */
internal fun decodeTurn(data: Map<String, Any?>, roomCount: Int): IncomingTurn {
    if (!MoveFields.ALL.containsAll(data.keys)) return IncomingTurn.Malformed
    // Le marqueur du coup par défaut se lit comme un coup valide (son plan vide est celui d'un tour sans action)
    if (MoveFields.FORFEIT in data && data[MoveFields.FORFEIT] != true) return IncomingTurn.Malformed
    val placements = actions(data[MoveFields.PLACEMENTS], MoveFields.PLACEMENT_KEYS) { item ->
        val card = instanceId(item[MoveFields.CARD]) ?: return@actions null
        val room = room(item[MoveFields.ROOM], roomCount) ?: return@actions null
        val replaces = item[MoveFields.REPLACES]
        PlaceCard(card, room, if (replaces == null) null else instanceId(replaces) ?: return@actions null)
    } ?: return IncomingTurn.Malformed
    val moves = actions(data[MoveFields.MOVES], MoveFields.MOVE_KEYS) { item ->
        MoveCard(instanceId(item[MoveFields.CARD]) ?: return@actions null, room(item[MoveFields.ROOM], roomCount) ?: return@actions null)
    } ?: return IncomingTurn.Malformed
    val choices = choices(data[MoveFields.CHOICES]) ?: return IncomingTurn.Malformed
    val pickField = data[MoveFields.RUSHES_PICK]
    val rushesPick = if (pickField == null) null else instanceId(pickField) ?: return IncomingTurn.Malformed
    val digest = (data[MoveFields.DIGEST] as? String)?.takeIf(DIGEST_FORMAT::matches) ?: return IncomingTurn.Malformed
    return IncomingTurn.Valid(
        OnlineTurn(TurnPlan(placements, choices, moves), rushesPick, digest), millis(data[MoveFields.CREATED_AT]),
        forfeit = data[MoveFields.FORFEIT] == true,
    )
}

/** Match lu ; null si le document est absent ou illisible. Les horodatages pas encore posés par le serveur restent null. */
internal fun decodeMatch(code: String, data: Map<String, Any?>?): MatchInfo? {
    if (data == null) return null
    val status = MatchStatus.entries.firstOrNull { it.storageKey() == data[MatchFields.STATUS] } ?: return null
    val end = if (status == MatchStatus.FINISHED) matchEnd(data) ?: return null else null
    if (OPTIONAL_TEXT.any { data[it] != null && data[it] !is String }) return null
    if (data[MatchFields.END_TURN] != null && data[MatchFields.END_TURN] !is Long) return null
    // Mise : champs facultatifs (match privé, ancienne version), jamais d'un autre type
    if (OPTIONAL_NUMBERS.any { data[it] != null && data[it] !is Long }) return null
    if (data[MatchFields.PUBLIC] != null && data[MatchFields.PUBLIC] !is Boolean) return null
    return MatchInfo(
        code = code,
        hostUid = (data[MatchFields.SEAT_A] as? String)?.takeIf { it.isNotEmpty() } ?: return null,
        guestUid = data[MatchFields.SEAT_B] as String?,
        hostName = data[MatchFields.NAME_A] as? String ?: return null,
        guestName = data[MatchFields.NAME_B] as String?,
        hostDeck = stringList(data[MatchFields.DECK_A]) ?: return null,
        guestDeck = if (data[MatchFields.DECK_B] == null) null else stringList(data[MatchFields.DECK_B]) ?: return null,
        rulesVersion = (data[MatchFields.RULES_VERSION] as? Long)?.toInt() ?: return null,
        catalogVersion = (data[MatchFields.CATALOG_VERSION] as? Long)?.toInt() ?: return null,
        seedHash = data[MatchFields.SEED_HASH] as? String ?: return null,
        guestSecret = data[MatchFields.GUEST_SECRET] as String?,
        hostSecret = data[MatchFields.HOST_SECRET] as String?,
        status = status,
        end = end,
        endTurn = (data[MatchFields.END_TURN] as Long?)?.toInt(),
        createdAtMillis = millis(data[MatchFields.CREATED_AT]),
        startedAtMillis = millis(data[MatchFields.STARTED_AT]),
        endedAtMillis = millis(data[MatchFields.ENDED_AT]),
        expiresAtMillis = millis(data[MatchFields.EXPIRES_AT]),
        public = data[MatchFields.PUBLIC] == true,
        capA = (data[MatchFields.CAP_A] as Long?)?.toInt(),
        capB = (data[MatchFields.CAP_B] as Long?)?.toInt(),
        clapA = (data[MatchFields.CLAP_A] as Long?)?.toInt(),
        clapB = (data[MatchFields.CLAP_B] as Long?)?.toInt(),
    )
}

private const val RESULT_DRAW = "draw"
private const val RESULT_NONE = "none"

private fun matchEnd(data: Map<String, Any?>): MatchEnd? {
    val reason = EndReason.entries.firstOrNull { it.storageKey() == data[MatchFields.ENDED_BY] } ?: return null
    val winner = when (data[MatchFields.RESULT]) {
        Side.A.name -> Seat.HOST
        Side.B.name -> Seat.GUEST
        RESULT_DRAW, RESULT_NONE -> null
        else -> return null
    }
    return MatchEnd(reason, winner)
}

/** Champs facultatifs texte : absents (ou nuls) tant que l'étape qui les pose n'a pas eu lieu, jamais d'un autre type. */
private val OPTIONAL_TEXT = listOf(MatchFields.SEAT_B, MatchFields.NAME_B, MatchFields.GUEST_SECRET, MatchFields.HOST_SECRET)
private val OPTIONAL_NUMBERS = listOf(MatchFields.CAP_A, MatchFields.CAP_B, MatchFields.CLAP_A, MatchFields.CLAP_B)

internal fun millis(value: Any?): Long? = when (value) {
    is Timestamp -> value.toDate().time
    is Date -> value.time
    else -> null
}

private fun stringList(value: Any?): List<String>? =
    (value as? List<*>)?.map { it as? String ?: return null }

private fun instanceId(value: Any?): Int? = (value as? Long)?.takeIf { it in 0 until MAX_INSTANCE_ID }?.toInt()

private fun room(value: Any?, roomCount: Int): Int? = (value as? Long)?.takeIf { it in 0 until roomCount }?.toInt()

/** Liste d'au plus [MAX_ACTIONS_PER_TURN] objets aux clés connues, chacun décodé par [decode] ; null au moindre écart. */
private inline fun <T> actions(value: Any?, keys: Set<String>, decode: (Map<*, *>) -> T?): List<T>? {
    val list = value as? List<*> ?: return null
    if (list.size > MAX_ACTIONS_PER_TURN) return null
    return list.map { item ->
        val map = item as? Map<*, *> ?: return null
        if (!keys.containsAll(map.keys)) return null
        decode(map) ?: return null
    }
}

/** Choix de Bandersnatch : id d'instance (clé écrite en décimal) -> `ATK` ou `PV`. */
private fun choices(value: Any?): Map<Int, StatChoice>? {
    val map = value as? Map<*, *> ?: return null
    if (map.size > MAX_ACTIONS_PER_TURN) return null
    return map.entries.associate { (key, choice) ->
        val id = (key as? String)?.toIntOrNull()?.takeIf { it in 0 until MAX_INSTANCE_ID && it.toString() == key } ?: return null
        id to (StatChoice.entries.firstOrNull { it.name == choice } ?: return null)
    }
}

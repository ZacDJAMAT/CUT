package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchInfo
import com.saturne.cut.domain.battle.online.MatchSeed
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineMatchException
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.OpenLobby
import com.saturne.cut.domain.battle.online.Seat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Serveur de match en mémoire, partagé par deux appareils ([view] : le port vu par l'un des deux sièges). Il applique les
 * mêmes transitions que `firestore.rules` (coups immuables, fin écrite une seule fois) et permet de simuler un réseau
 * défaillant ([submitFailures], [hangingSubmits]) ou un coup adverse altéré ([tamper], appliqué à la lecture).
 */
internal class FakeMatchServer(val code: String, val deckA: NamedDeck, val deckB: NamedDeck) {
    val hostSecret = "0123456789abcdef0123456789abcdef"
    val guestSecret = "fedcba9876543210fedcba9876543210"
    val seed: Long = MatchSeed.combine(code, hostSecret, guestSecret)

    val match = MutableStateFlow<MatchInfo?>(
        MatchInfo(
            code, "uid-host", "uid-guest", NAME_A, NAME_B, deckA.cards.map { it.id }, deckB.cards.map { it.id },
            OnlineProtocol.RULES_VERSION, catalogVersion = CATALOG_VERSION, seedHash = MatchSeed.commit(code, hostSecret),
            guestSecret = guestSecret, hostSecret = hostSecret, status = MatchStatus.PLAYING, end = null,
        ),
    )
    private val moves = MutableStateFlow<Map<Pair<Int, Seat>, OnlineTurn>>(emptyMap())

    /** Coup tel que l'adversaire le lit : intact par défaut. */
    var tamper: (turn: Int, seat: Seat, move: OnlineTurn) -> IncomingTurn = { _, _, move -> IncomingTurn.Valid(move) }
    /** Prochains envois refusés (erreur réseau). */
    var submitFailures = 0
    /** Prochains envois qui ne répondent jamais (seule la borne de temps les arrête). */
    var hangingSubmits = 0
    var abandons = 0
        private set

    // --- Salon -------------------------------------------------------------------------------

    /** Codes déjà pris par d'autres matchs : la création y échoue avec CODE_TAKEN. */
    val takenCodes = mutableSetOf<String>()
    /** Le salon a dépassé sa durée de vie (règle jugée par le serveur) : rejoindre échoue avec EXPIRED. */
    var lobbyExpired = false
    /** Salons publics que la recherche d'adversaire trouve. */
    var openLobbies: List<OpenLobby> = emptyList()
    /** Heure de création posée par le « serveur » sur un match créé. */
    var createdAtMillis: Long? = null

    /** Identifiant du compte de chaque siège. */
    private fun uidOf(seat: Seat): String = if (seat == Seat.HOST) "uid-host" else "uid-guest"

    fun setup(seat: Seat) = OnlineBattleSetup(code, seat, seed, deckA, deckB, NAME_A, NAME_B)

    fun hasMove(turn: Int, seat: Seat) = (turn to seat) in moves.value

    val end: MatchEnd? get() = match.value?.end

    private fun close(end: MatchEnd, turn: Int?) {
        match.update { m -> if (m == null || m.status == MatchStatus.FINISHED) m else m.copy(status = MatchStatus.FINISHED, end = end, endTurn = turn) }
    }

    private fun denied(): Result<Nothing> = Result.failure(OnlineMatchException(OnlineError.NETWORK))

    fun view(me: Seat): OnlineMatchStore = object : OnlineMatchStore {
        override suspend fun create(code: String, name: String, deck: List<String>, seedHash: String, public: Boolean): Result<MatchInfo> {
            if (code in takenCodes || match.value?.code == code) return Result.failure(OnlineMatchException(OnlineError.CODE_TAKEN))
            val created = MatchInfo(
                code, uidOf(me), null, name, null, deck, null, OnlineProtocol.RULES_VERSION, CATALOG_VERSION, seedHash,
                guestSecret = null, hostSecret = null, status = MatchStatus.WAITING, end = null, createdAtMillis = createdAtMillis,
            )
            match.value = created
            return Result.success(created)
        }

        override suspend fun openLobbies(): Result<List<OpenLobby>> = Result.success(openLobbies)

        // Mêmes refus que FirestoreOnlineMatchStore.join (lecture, puis checkJoinable)
        override suspend fun join(code: String, name: String, deck: List<String>, guestSecret: String): Result<MatchInfo> {
            val m = match.value?.takeIf { it.code == code } ?: return Result.failure(OnlineMatchException(OnlineError.CODE_UNKNOWN))
            val refused = when {
                m.status != MatchStatus.WAITING || m.hostUid == uidOf(me) -> OnlineError.MATCH_FULL
                m.rulesVersion != OnlineProtocol.RULES_VERSION || m.catalogVersion != CATALOG_VERSION -> OnlineError.VERSION_MISMATCH
                lobbyExpired -> OnlineError.EXPIRED
                else -> null
            }
            if (refused != null) return Result.failure(OnlineMatchException(refused))
            val joined = m.copy(guestUid = uidOf(me), guestName = name, guestDeck = deck, guestSecret = guestSecret, status = MatchStatus.JOINED)
            match.value = joined
            return Result.success(joined)
        }

        override suspend fun reveal(code: String, hostSecret: String): Result<Unit> {
            match.update { it?.copy(hostSecret = hostSecret, status = MatchStatus.PLAYING) }
            return Result.success(Unit)
        }

        override fun observe(code: String): Flow<MatchInfo?> = match

        override suspend fun submit(code: String, turn: Int, seat: Seat, move: OnlineTurn): Result<Unit> {
            if (hangingSubmits > 0) {
                hangingSubmits--
                awaitCancellation()
            }
            if (submitFailures > 0) {
                submitFailures--
                return denied()
            }
            if (seat != me || match.value?.status != MatchStatus.PLAYING) return denied()
            // Coup immuable : un renvoi après une coupure trouve le coup déjà enregistré
            moves.update { if ((turn to seat) in it) it else it + ((turn to seat) to move) }
            return Result.success(Unit)
        }

        override suspend fun awaitTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn> {
            val move = moves.map { it[turn to seat] }.filterNotNull().first()
            return Result.success(tamper(turn, seat, move))
        }

        override suspend fun fetchTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn?> =
            Result.success(moves.value[turn to seat]?.let { tamper(turn, seat, it) })

        override suspend fun claim(code: String, turn: Int): Result<Unit> {
            if (!hasMove(turn, me) || hasMove(turn, me.opponent)) return denied()
            close(MatchEnd(EndReason.CLAIM, me), turn)
            return Result.success(Unit)
        }

        override suspend fun abandon(code: String): Result<Unit> {
            abandons++
            val playing = match.value?.status == MatchStatus.PLAYING
            close(MatchEnd(EndReason.ABANDON, if (playing) me.opponent else null), null)
            return Result.success(Unit)
        }

        override suspend fun finish(code: String, turn: Int, end: MatchEnd): Result<Unit> {
            if (!hasMove(turn, Seat.HOST) || !hasMove(turn, Seat.GUEST)) return denied()
            close(end, turn)
            return Result.success(Unit)
        }

        override suspend fun markDesync(code: String, turn: Int): Result<Unit> {
            close(MatchEnd(EndReason.DESYNC, winner = null), turn)
            return Result.success(Unit)
        }
    }

    companion object {
        const val CATALOG_VERSION = 5
        const val NAME_A = "Hôte"
        const val NAME_B = "Invité"
    }
}

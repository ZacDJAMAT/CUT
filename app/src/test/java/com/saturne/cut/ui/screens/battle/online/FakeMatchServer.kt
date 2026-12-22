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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Serveur de match en mémoire, partagé par deux appareils ([view] : le port vu par l'un des deux sièges). Il applique les
 * mêmes transitions que `firestore.rules` (coups immuables, fin écrite une seule fois) et permet de simuler un réseau
 * défaillant ([submitFailures], [hangingSubmits]) ou un coup adverse altéré ([tamper], appliqué à la lecture).
 * [caps] : plafonds de mise de l'hôte et de l'invité, pour un match public misé (Clap!) ; null : match entre amis.
 */
internal class FakeMatchServer(val code: String, val deckA: NamedDeck, val deckB: NamedDeck, caps: Pair<Int, Int>? = null) {
    val hostSecret = "0123456789abcdef0123456789abcdef"
    val guestSecret = "fedcba9876543210fedcba9876543210"
    val seed: Long = MatchSeed.combine(code, hostSecret, guestSecret)

    val match = MutableStateFlow<MatchInfo?>(
        MatchInfo(
            code, "uid-host", "uid-guest", NAME_A, NAME_B, deckA.cards.map { it.id }, deckB.cards.map { it.id },
            OnlineProtocol.RULES_VERSION, catalogVersion = CATALOG_VERSION, seedHash = MatchSeed.commit(code, hostSecret),
            guestSecret = guestSecret, hostSecret = hostSecret, status = MatchStatus.PLAYING, end = null,
            public = caps != null, capA = caps?.first, capB = caps?.second,
        ),
    )
    /** Prochains Clap! refusés par le serveur. */
    var clapFailures = 0
    private val moves = MutableStateFlow<Map<Pair<Int, Seat>, OnlineTurn>>(emptyMap())

    /** Coup tel que l'adversaire le lit : intact par défaut. */
    var tamper: (turn: Int, seat: Seat, move: OnlineTurn) -> IncomingTurn = { _, _, move -> IncomingTurn.Valid(move) }
    /** Heure du serveur posée sur les prochains coups enregistrés ; null : pas d'horodatage. */
    var serverMillis: Long? = null
    private val moveTimes = mutableMapOf<Pair<Int, Seat>, Long>()
    /** Prochains envois refusés (erreur réseau). */
    var submitFailures = 0
    /** Prochains envois qui ne répondent jamais (seule la borne de temps les arrête). */
    var hangingSubmits = 0
    var abandons = 0
        private set
    /** Prochaines écritures d'un coup par défaut refusées (trop tôt pour le serveur, réseau). */
    var defaultFailures = 0
    /** Écritures d'un coup par défaut tentées par les appareils. */
    var defaultAttempts = 0
        private set
    private val defaults = mutableSetOf<Pair<Int, Seat>>()
    /** Les réclamations sont refusées (réseau, ou l'écriture n'a pas pu partir). */
    var claimsDenied = false

    /** Le coup du tour [turn] de [seat] est un coup par défaut, écrit par l'adversaire. */
    fun isDefault(turn: Int, seat: Seat) = (turn to seat) in defaults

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

    fun setup(seat: Seat) = OnlineBattleSetup(code, seat, seed, deckA, deckB, NAME_A, NAME_B, stake = match.value?.stake)

    fun hasMove(turn: Int, seat: Seat) = (turn to seat) in moves.value

    val end: MatchEnd? get() = match.value?.end

    /** Ce que les appareils lisent du match, figé tant qu'il n'est pas null (une écoute en retard sur le serveur). */
    val frozenView = MutableStateFlow<MatchInfo?>(null)
    /** Les concessions (fin calculée écrite par le perdant) sont refusées : le perdant a quitté ou triche. */
    var concessionsDenied = false

    /**
     * Comme scoreResultOk et invalidResultOk : sur un match misé, sa propre victoire aux points est refusée (seuls la
     * concession et l'égalité passent), et un coup invalide finit toujours sans vainqueur.
     */
    private fun endOk(me: Seat, end: MatchEnd): Boolean {
        if (match.value?.stake == null) return true
        return when (end.reason) {
            EndReason.INVALID_MOVE -> end.winner == null
            EndReason.SCORE -> end.winner != me
            else -> true
        }
    }

    private fun close(end: MatchEnd, turn: Int?) {
        match.update { m -> if (m == null || m.status == MatchStatus.FINISHED) m else m.copy(status = MatchStatus.FINISHED, end = end, endTurn = turn) }
    }

    private fun denied(): Result<Nothing> = Result.failure(OnlineMatchException(OnlineError.NETWORK))

    /** Un coup tel que le lit un appareil : altéré par [tamper], horodaté par le serveur. */
    private fun read(turn: Int, seat: Seat, move: OnlineTurn): IncomingTurn =
        tamper(turn, seat, move).let { if (it is IncomingTurn.Valid) it.copy(createdAtMillis = moveTimes[turn to seat], forfeit = isDefault(turn, seat)) else it }

    fun view(me: Seat): OnlineMatchStore = object : OnlineMatchStore {
        override suspend fun create(code: String, name: String, deck: List<String>, seedHash: String, public: Boolean, cap: Int?): Result<MatchInfo> {
            if (code in takenCodes || match.value?.code == code) return Result.failure(OnlineMatchException(OnlineError.CODE_TAKEN))
            val created = MatchInfo(
                code, uidOf(me), null, name, null, deck, null, OnlineProtocol.RULES_VERSION, CATALOG_VERSION, seedHash,
                guestSecret = null, hostSecret = null, status = MatchStatus.WAITING, end = null, createdAtMillis = createdAtMillis,
                public = public, capA = cap.takeIf { public },
            )
            match.value = created
            return Result.success(created)
        }

        override suspend fun openLobbies(): Result<List<OpenLobby>> = Result.success(openLobbies)

        // Mêmes refus que FirestoreOnlineMatchStore.join (lecture, puis checkJoinable)
        override suspend fun join(code: String, name: String, deck: List<String>, guestSecret: String, cap: Int?): Result<MatchInfo> {
            val m = match.value?.takeIf { it.code == code } ?: return Result.failure(OnlineMatchException(OnlineError.CODE_UNKNOWN))
            val refused = when {
                m.status != MatchStatus.WAITING || m.hostUid == uidOf(me) -> OnlineError.MATCH_FULL
                m.rulesVersion != OnlineProtocol.RULES_VERSION || m.catalogVersion != CATALOG_VERSION -> OnlineError.VERSION_MISMATCH
                lobbyExpired -> OnlineError.EXPIRED
                m.capA != null && cap == null -> OnlineError.NOT_ENOUGH_BILLETS
                else -> null
            }
            if (refused != null) return Result.failure(OnlineMatchException(refused))
            val joined = m.copy(
                guestUid = uidOf(me), guestName = name, guestDeck = deck, guestSecret = guestSecret, status = MatchStatus.JOINED,
                capB = cap.takeIf { m.capA != null },
            )
            match.value = joined
            return Result.success(joined)
        }

        override suspend fun reveal(code: String, hostSecret: String): Result<Unit> {
            match.update { it?.copy(hostSecret = hostSecret, status = MatchStatus.PLAYING) }
            return Result.success(Unit)
        }

        override fun observe(code: String): Flow<MatchInfo?> = match.combine(frozenView) { live, frozen -> frozen ?: live }

        override suspend fun submit(code: String, turn: Int, seat: Seat, move: OnlineTurn): Result<OnlineTurn> {
            if (hangingSubmits > 0) {
                hangingSubmits--
                awaitCancellation()
            }
            if (submitFailures > 0) {
                submitFailures--
                return denied()
            }
            if (seat != me || match.value?.status != MatchStatus.PLAYING) return denied()
            // Coup immuable : un renvoi après une coupure, ou après un coup par défaut, trouve le coup déjà enregistré
            moves.value[turn to seat]?.let { return Result.success(it) }
            serverMillis?.let { moveTimes[turn to seat] = it }
            moves.update { it + ((turn to seat) to move) }
            return Result.success(move)
        }

        // Mêmes conditions que firestore.rules, hors l'heure (essais refusés : defaultFailures) : mon coup est parti, celui de l'absent non
        override suspend fun submitDefault(code: String, turn: Int, seat: Seat, move: OnlineTurn): Result<Unit> {
            defaultAttempts++
            if (defaultFailures > 0) {
                defaultFailures--
                return denied()
            }
            if (seat == me || match.value?.status != MatchStatus.PLAYING || !hasMove(turn, me)) return denied()
            if (hasMove(turn, seat)) return Result.success(Unit)
            serverMillis?.let { moveTimes[turn to seat] = it }
            defaults += turn to seat
            moves.update { it + ((turn to seat) to move) }
            return Result.success(Unit)
        }

        // Mêmes conditions que clapOk dans firestore.rules
        override suspend fun clap(code: String, seat: Seat, turn: Int): Result<Unit> {
            if (clapFailures > 0) {
                clapFailures--
                return denied()
            }
            val m = match.value ?: return denied()
            val stake = m.stake ?: return denied()
            val opened = turn == 1 || (hasMove(turn - 1, Seat.HOST) && hasMove(turn - 1, Seat.GUEST))
            if (seat != me || m.status != MatchStatus.PLAYING || !opened || !stake.canClap(seat, turn, hasMove(turn, seat))) return denied()
            match.value = if (seat == Seat.HOST) m.copy(clapA = turn) else m.copy(clapB = turn)
            return Result.success(Unit)
        }

        override suspend fun awaitTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn> {
            val move = moves.map { it[turn to seat] }.filterNotNull().first()
            return Result.success(read(turn, seat, move))
        }

        override suspend fun fetchTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn?> =
            Result.success(moves.value[turn to seat]?.let { read(turn, seat, it) })

        override suspend fun claim(code: String, turn: Int): Result<Unit> {
            // Comme claimOk (coup adverse absent) ou idleClaimOk (ses coups des tours t et t-1 sont des coups par défaut)
            val absent = hasMove(turn, me) && !hasMove(turn, me.opponent)
            if (claimsDenied) return denied()
            val abandoned = turn >= 2 && hasMove(turn, me) && isDefault(turn, me.opponent) && isDefault(turn - 1, me.opponent)
            if (!absent && !abandoned) return denied()
            close(MatchEnd(EndReason.CLAIM, me), turn)
            return Result.success(Unit)
        }

        override suspend fun abandon(code: String): Result<Unit> {
            abandons++
            val playing = match.value?.status == MatchStatus.PLAYING
            // Match misé en cours : endTurn 6 si les deux coups du tour 5 existent (bonus dû), 5 sinon, comme FirestoreOnlineMatchStore
            val lastTurnOpen = hasMove(5, Seat.HOST) && hasMove(5, Seat.GUEST)
            val turn = if (playing && match.value?.stake != null) (if (lastTurnOpen) 6 else 5) else null
            close(MatchEnd(EndReason.ABANDON, if (playing) me.opponent else null), turn)
            return Result.success(Unit)
        }

        override suspend fun finish(code: String, turn: Int, end: MatchEnd): Result<Unit> {
            if (!hasMove(turn, Seat.HOST) || !hasMove(turn, Seat.GUEST) || !endOk(me, end)) return denied()
            if (concessionsDenied && end.winner == me.opponent) return denied()
            close(end, turn)
            return Result.success(Unit)
        }

        override suspend fun markDesync(code: String, turn: Int): Result<Unit> {
            close(MatchEnd(EndReason.DESYNC, winner = null), turn)
            return Result.success(Unit)
        }
    }

    companion object {
        const val CATALOG_VERSION = 6
        const val NAME_A = "Hôte"
        const val NAME_B = "Invité"
    }
}

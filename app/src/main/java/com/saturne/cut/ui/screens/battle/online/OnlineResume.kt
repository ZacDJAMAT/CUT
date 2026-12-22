package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.data.local.SavedOnlineMatch
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.LockstepResolver
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchInfo
import com.saturne.cut.domain.battle.online.MatchSeed
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineMatchException
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.Seat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Partie en ligne à reprendre après la mort du processus : le match relu, les coups des tours complets ([turns], hôte
 * puis invité), et [pending], mon coup déjà envoyé pour le tour suivant, sans réponse encore. [broken] : au tour qui suit
 * [turns], un coup illisible a arrêté la partie (fin « coup invalide » à écrire). [turnOpenedAtMillis] : instant (horloge du
 * serveur) où le tour ouvert a commencé, null s'il est inconnu ; il recale le chrono du tour. [opponentDefaults] : pour
 * chacun des [turns], le coup adverse était un tour par défaut (pour reprendre la chaîne qui mène à sa défaite).
 */
class OnlineResume(
    val setup: OnlineBattleSetup,
    internal val turns: List<Pair<OnlineTurn, OnlineTurn>>,
    internal val pending: OnlineTurn?,
    internal val broken: MatchEnd?,
    internal val turnOpenedAtMillis: Long? = null,
    internal val opponentDefaults: List<Boolean> = emptyList(),
)

/**
 * L'état où reprendre, en canonique. [conclude] : fin calculée au rejeu (tour et fin) qu'il reste à écrire dans le match ;
 * [pending] : mon coup du tour ouvert, déjà envoyé, à attendre de nouveau.
 */
internal class RestoredGame(val state: BattleState, val conclude: Pair<Int, MatchEnd>?, val pending: OnlineTurn?)

/**
 * Relit le match [saved] pour le reprendre : révèle le secret de l'hôte s'il ne l'avait pas encore fait, vérifie la graine,
 * reconstruit les deux decks ([loadDeck] : ids, id du deck, nom) et relit les coups déjà joués. Les lectures sont bornées
 * à [OnlineProtocol.NETWORK_TIMEOUT_S] ([OnlineError.NETWORK]). Le salon gère les matchs qui n'ont pas encore commencé :
 * un invité dont l'hôte n'a pas révélé son secret reçoit [OnlineError.HOST_SILENT].
 */
suspend fun prepareResume(
    store: OnlineMatchStore,
    saved: SavedOnlineMatch,
    loadDeck: suspend (cardIds: List<String>, deckId: String, name: String) -> NamedDeck?,
): Result<OnlineResume> = try {
    Result.success(readResume(store, saved, loadDeck))
} catch (e: CancellationException) {
    throw e
} catch (e: OnlineMatchException) {
    Result.failure(e)
}

private suspend fun readResume(
    store: OnlineMatchStore,
    saved: SavedOnlineMatch,
    loadDeck: suspend (List<String>, String, String) -> NamedDeck?,
): OnlineResume {
    var info = bounded { readMatch(store, saved.code) } ?: fail(OnlineError.CODE_UNKNOWN)
    if (info.status == MatchStatus.WAITING) fail(OnlineError.HOST_SILENT)
    if (info.status == MatchStatus.JOINED) {
        val secret = saved.hostSecret?.takeIf { saved.seat == Seat.HOST } ?: fail(OnlineError.HOST_SILENT)
        bounded { store.reveal(saved.code, secret) }
        info = info.copy(hostSecret = secret, status = MatchStatus.PLAYING)
    }
    val seed = info.agreedSeed() ?: fail(OnlineError.VERSION_MISMATCH)
    val nameB = info.guestName ?: fail(OnlineError.CODE_UNKNOWN)
    val deckA = loadDeck(info.hostDeck, DECK_A_ID, info.hostName) ?: fail(OnlineError.INVALID_DECK)
    val deckB = info.guestDeck?.let { loadDeck(it, DECK_B_ID, nameB) } ?: fail(OnlineError.INVALID_DECK)
    val setup = OnlineBattleSetup(saved.code, saved.seat, seed, deckA, deckB, info.hostName, nameB, info.uidOf(saved.seat.opponent), info.stake)
    return readTurns(store, setup, info.startedAtMillis)
}

/**
 * Coups des tours joués, jusqu'au premier tour dont un coup manque (ou est illisible). Le tour ouvert a commencé au début du
 * match ([startedAtMillis]) s'il est le premier, sinon quand le dernier des deux coups du tour précédent a été enregistré.
 */
private suspend fun readTurns(store: OnlineMatchStore, setup: OnlineBattleSetup, startedAtMillis: Long?): OnlineResume {
    val turns = ArrayList<Pair<OnlineTurn, OnlineTurn>>()
    val defaults = ArrayList<Boolean>()
    var openedAt = startedAtMillis
    for (turn in 1..MAX_TURNS) {
        val mine = bounded { store.fetchTurn(setup.code, turn, setup.seat) } ?: break
        // Le coup adverse n'est lisible qu'après le mien
        val theirs = bounded { store.fetchTurn(setup.code, turn, setup.seat.opponent) }
        val broken = when {
            mine is IncomingTurn.Malformed -> setup.seat
            theirs is IncomingTurn.Malformed -> setup.seat.opponent
            else -> null
        }
        if (broken != null) return OnlineResume(setup, turns, null, MatchEnd(EndReason.INVALID_MOVE, winner = broken.opponent), opponentDefaults = defaults)
        val sent = (mine as IncomingTurn.Valid).turn
        val receivedTurn = theirs as? IncomingTurn.Valid ?: return OnlineResume(setup, turns, sent, null, openedAt, defaults)
        val received = receivedTurn.turn
        turns += if (setup.seat == Seat.HOST) sent to received else received to sent
        defaults += receivedTurn.forfeit
        openedAt = mine.createdAtMillis?.let { a -> receivedTurn.createdAtMillis?.let { b -> maxOf(a, b) } }
    }
    return OnlineResume(setup, turns, null, null, openedAt, defaults)
}

/** Le match tel qu'il est maintenant (première valeur de l'écoute) ; une écoute refusée devient un échec. */
private suspend fun readMatch(store: OnlineMatchStore, code: String): Result<MatchInfo?> = try {
    Result.success(store.observe(code).first())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

/** Graine commune, si le secret révélé de l'hôte tient l'engagement publié et que les règles sont les miennes. */
internal fun MatchInfo.agreedSeed(): Long? {
    if (rulesVersion != OnlineProtocol.RULES_VERSION) return null
    val host = hostSecret ?: return null
    val guest = guestSecret?.takeIf(MatchSeed::isWellFormed) ?: return null
    if (!MatchSeed.verify(code, host, seedHash)) return null
    return MatchSeed.combine(code, host, guest)
}

/**
 * Rejoue la partie depuis la graine en vérifiant les empreintes ([LockstepResolver.replay]). Une partie arrêtée au rejeu
 * (coup refusé, désynchronisation, coup illisible, dernier tour joué) reprend sur l'état du tour où elle s'est arrêtée.
 */
internal fun OnlineResume.restore(config: BattleConfig): RestoredGame {
    val deckA = setup.deckA.cards
    val deckB = setup.deckB.cards
    fun stateAfter(count: Int): BattleState =
        (LockstepResolver.replay(deckA, deckB, config, setup.seed, turns.take(count)) as LockstepResolver.Replay.Reached).state
    return when (val replay = LockstepResolver.replay(deckA, deckB, config, setup.seed, turns)) {
        is LockstepResolver.Replay.Reached -> {
            val state = replay.state
            val outcome = state.outcome
            when {
                broken != null -> RestoredGame(state, state.turn to broken, null)
                outcome != null -> RestoredGame(state, turns.size to MatchEnd(EndReason.SCORE, winnerOf(outcome)), null)
                else -> RestoredGame(state, null, pending)
            }
        }
        is LockstepResolver.Replay.Ended -> RestoredGame(
            stateAfter(replay.turn - 1), replay.turn to MatchEnd(EndReason.INVALID_MOVE, replay.side?.let(Seat::of)?.opponent), null,
        )
        is LockstepResolver.Replay.Desync -> RestoredGame(stateAfter(replay.turn - 1), replay.turn to MatchEnd(EndReason.DESYNC, null), null)
    }
}

internal fun winnerOf(outcome: GameOutcome): Seat? = when (outcome) {
    is GameOutcome.Win -> Seat.of(outcome.winner)
    is GameOutcome.Draw -> null
}

/** Une lecture ou une écriture ponctuelle, bornée : son résultat, ou [OnlineError.NETWORK] au-delà du délai. */
private suspend fun <T> bounded(block: suspend () -> Result<T>): T {
    val result = withTimeoutOrNull(OnlineProtocol.NETWORK_TIMEOUT_S * MILLIS_PER_SECOND) { block() } ?: fail(OnlineError.NETWORK)
    return result.getOrElse { throw it as? OnlineMatchException ?: OnlineMatchException(OnlineError.NETWORK, it) }
}

private fun fail(error: OnlineError): Nothing = throw OnlineMatchException(error)

private const val MILLIS_PER_SECOND = 1000L
/** Dernier tour qu'un coup peut porter (règles Firestore : `validTurn`). */
private const val MAX_TURNS = 6
/** Ids des decks reconstruits : ceux des camps, distincts même si les deux joueurs ont le même deck. */
internal const val DECK_A_ID = "online-a"
internal const val DECK_B_ID = "online-b"

package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.Seat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Un match en ligne vu de cet appareil, autour du port [OnlineMatchStore] : écoute du match (abandon, réclamation ou fin
 * écrits par l'adversaire), envoi et réception des coups, écriture de la fin, délai de réclamation. Le ViewModel du
 * combat la branche ([attach]) et ne fait que publier son état ([ui]) ; tout tourne sur le thread principal.
 *
 * Chaque écriture et chaque lecture ponctuelle est bornée à [OnlineProtocol.NETWORK_TIMEOUT_S] : au-delà, l'écran
 * signale l'erreur et attend « Réessayer » ([retry]). L'attente du coup adverse n'a pas de borne : la réclamation s'ouvre
 * [OnlineProtocol.CLAIM_DELAY_S] (+ [OnlineProtocol.CLAIM_MARGIN_S]) après l'envoi de mon coup.
 *
 * [onClosed] : appelé quand le match est fini (ou quitté) pour de bon, pour oublier le match enregistré pour la reprise.
 * [onFinished] : appelé une fois, avec la fin enregistrée dans le match (celle qui fait foi des deux côtés), pour le
 * bilan des duels.
 */
class OnlineBattleSession(
    private val store: OnlineMatchStore,
    private val onFinished: (OnlineBattleSetup, MatchEnd) -> Unit = { _, _ -> },
    private val onClosed: () -> Unit = {},
) {
    lateinit var setup: OnlineBattleSetup
        private set
    val code: String get() = setup.code
    val seat: Seat get() = setup.seat

    private var scope: CoroutineScope? = null
    private var onChange: () -> Unit = {}
    private var watchJob: Job? = null
    private var claimTimer: Job? = null
    private var claimJob: Job? = null

    /** Fin du match : calculée ici ([conclude]) en attendant celle que le serveur a enregistrée, qui la remplace. */
    private val end = MutableStateFlow<MatchEnd?>(null)
    /** Vrai une fois la fin lue dans le match : plus rien à écrire. */
    private var recorded = false
    /** Chaque « Réessayer » l'incrémente ; la fin du match aussi, pour libérer les attentes. */
    private val retryTick = MutableStateFlow(0)
    /** Opérations en échec qui attendent « Réessayer ». */
    private var failing = 0
    private var claimTurn = 0
    private var claimable = false
    private var claiming = false

    /** Vrai dès que la fin du match est connue (calculée ou lue) : plus aucun coup ne se joue. */
    val isOver: Boolean get() = end.value != null

    /** Branche la session sur l'écran de [setup] : [scope] porte l'écoute et les écritures, [onChange] republie l'état. */
    fun attach(setup: OnlineBattleSetup, scope: CoroutineScope, onChange: () -> Unit) {
        this.setup = setup
        this.scope = scope
        this.onChange = onChange
        watchJob?.cancel()
        watchJob = scope.launch { watch() }
    }

    /** Débranche l'écran : écoute et délais s'arrêtent ; une écriture déjà lancée (abandon, fin) va à son terme. */
    fun detach() {
        watchJob?.cancel()
        claimTimer?.cancel()
        onChange = {}
    }

    /** État à afficher ; [waiting] vient de l'adversaire distant, [scoreReached] : la partie est finie aux points à l'écran. */
    fun ui(waiting: Boolean, scoreReached: Boolean): OnlineBattleUi {
        val ended = end.value
        return OnlineBattleUi(
            opponentName = setup.opponentName,
            waiting = waiting && ended == null,
            claimable = claimable && ended == null,
            claiming = claiming,
            networkError = failing > 0,
            // L'écran de fin du combat présente déjà une partie finie aux points, quelle que soit la fin enregistrée ensuite
            ending = ended?.takeIf { it.reason != EndReason.SCORE && !scoreReached }?.let { OnlineEnding(it.reason, resultOf(it)) },
            over = ended != null,
        )
    }

    private fun resultOf(end: MatchEnd): OnlineResult = when (end.winner) {
        null -> OnlineResult.NO_WINNER
        seat -> OnlineResult.WON
        else -> OnlineResult.LOST
    }

    // --- Coups -----------------------------------------------------------------------------

    /** Envoie mon coup du tour [turn] ; vrai une fois confirmé par le serveur, faux si le match s'est terminé avant. */
    internal suspend fun send(turn: Int, move: OnlineTurn): Boolean =
        reliably { store.submit(code, turn, seat, move) } != null

    /** Le coup adverse du tour [turn], sans limite de temps ; null si le match se termine avant qu'il n'arrive. */
    internal suspend fun receive(turn: Int): IncomingTurn? = unlessEnded {
        var incoming: IncomingTurn? = null
        while (incoming == null) {
            store.awaitTurn(code, turn, seat.opponent).onSuccess { incoming = it }.onFailure { awaitRetry() }
        }
        incoming
    }

    // --- Fin -------------------------------------------------------------------------------

    /**
     * Fin calculée pareil des deux côtés au tour [turn] (dernier tour, coup invalide, désynchronisation) : connue tout de
     * suite à l'écran, puis écrite dans le match (sans effet si l'autre appareil l'a déjà écrite).
     */
    internal fun conclude(turn: Int, result: MatchEnd) {
        if (end.value == null) end.value = result
        closeClaim()
        onChange()
        scope?.launch {
            reliably { if (result.reason == EndReason.DESYNC) store.markDesync(code, turn) else store.finish(code, turn, result) }
        }
    }

    /** Quitter la partie : abandon écrit au mieux (borné, sans relance) ; rien si la fin est déjà connue. */
    fun abandon() {
        if (end.value != null) return
        val launcher = scope ?: return
        launcher.launch {
            val written = withTimeoutOrNull(NETWORK_TIMEOUT_MS) { store.abandon(code) }
            // Échec : le match reste enregistré, la reprise proposera de le quitter de nouveau
            if (written?.isSuccess == true) onClosed()
        }
    }

    /** « Réessayer » : relance toutes les opérations en échec. */
    fun retry() {
        retryTick.update { it + 1 }
    }

    // --- Réclamation -----------------------------------------------------------------------

    /** Mon coup du tour [turn] est confirmé : la réclamation s'ouvrira si l'adversaire ne joue pas dans le délai. */
    internal fun armClaim(turn: Int) {
        claimTimer?.cancel()
        claimTimer = scope?.launch {
            delay(CLAIM_OPEN_MS)
            if (end.value != null) return@launch
            claimTurn = turn
            claimable = true
            onChange()
        }
    }

    /** Le coup adverse est arrivé (ou la partie s'arrête) : plus de réclamation possible pour ce tour. */
    internal fun closeClaim() {
        claimTimer?.cancel()
        claimJob?.cancel()
        claimable = false
        claiming = false
    }

    /** « Réclamer la victoire » : l'adversaire n'a pas joué dans le délai ; les règles le vérifient à l'heure du serveur. */
    fun claim() {
        if (!claimable || claiming || end.value != null) return
        claiming = true
        onChange()
        claimJob = scope?.launch { reliably { store.claim(code, claimTurn) } }
    }

    // --- Écoute du match -------------------------------------------------------------------

    /** Attend la fin du match écrite par l'un ou l'autre appareil ; une écoute coupée se relance avec « Réessayer ». */
    private suspend fun watch() {
        while (true) {
            val finished = try {
                store.observe(code).filterNotNull().first { it.status == MatchStatus.FINISHED }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                awaitRetry()
                continue
            }
            record(finished.end ?: MatchEnd(EndReason.ABANDON, winner = null))
            return
        }
    }

    /** La fin enregistrée dans le match, qui fait foi des deux côtés. */
    private fun record(result: MatchEnd) {
        recorded = true
        end.value = result
        onFinished(setup, result)
        closeClaim()
        // Libère les opérations qui attendaient « Réessayer » : il n'y a plus rien à écrire
        retryTick.update { it + 1 }
        onClosed()
        onChange()
    }

    // --- Réseau ----------------------------------------------------------------------------

    /**
     * Exécute [block] borné à [OnlineProtocol.NETWORK_TIMEOUT_S] ; en cas d'échec, attend « Réessayer » et recommence.
     * Null si le match a été enregistré comme fini entre-temps.
     */
    private suspend fun <T> reliably(block: suspend () -> Result<T>): T? {
        while (!recorded) {
            val result = withTimeoutOrNull(NETWORK_TIMEOUT_MS) { block() }
            if (result != null && result.isSuccess) return result.getOrNull()
            if (recorded) break
            awaitRetry()
        }
        return null
    }

    private suspend fun awaitRetry() {
        val seen = retryTick.value
        failing++
        onChange()
        try {
            retryTick.first { it != seen }
        } finally {
            failing--
            onChange()
        }
    }

    /** [block], abandonné dès que la fin du match est connue (rend alors null). */
    private suspend fun <T : Any> unlessEnded(block: suspend () -> T): T? =
        merge(flow<T?> { emit(block()) }, end.filterNotNull().map<MatchEnd, T?> { null }).first()

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val NETWORK_TIMEOUT_MS = OnlineProtocol.NETWORK_TIMEOUT_S * MILLIS_PER_SECOND
        const val CLAIM_OPEN_MS = (OnlineProtocol.CLAIM_DELAY_S + OnlineProtocol.CLAIM_MARGIN_S) * MILLIS_PER_SECOND
    }
}

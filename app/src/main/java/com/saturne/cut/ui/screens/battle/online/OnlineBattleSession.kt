package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.online.ClapStakes
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchInfo
import com.saturne.cut.domain.battle.online.MatchStake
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
 * signale l'erreur et attend « Réessayer » ([retry]). L'adversaire inactif abandonne de lui-même ; s'il ne le peut pas
 * (app fermée, réseau coupé), la victoire est réclamée toute seule [OnlineProtocol.CLAIM_DELAY_S]
 * (+ [OnlineProtocol.CLAIM_MARGIN_S]) après l'envoi de mon coup. Avant cela, un adversaire absent à la fin du temps du
 * tour ([OnlineProtocol.ABSENT_DELAY_S]) a son coup écrit par cet appareil, en tour vide ([armAbsent]) : la partie
 * continue sans lui. S'il revient, [send] lui rend le coup déjà enregistré à sa place. S'il reste absent pendant
 * [OnlineProtocol.ABSENT_FORFEIT_TURNS] tours consécutifs, sa défaite est déclarée ([noteOpponentTurn]).
 *
 * [onClosed] : appelé quand le match est fini (ou quitté) pour de bon, pour oublier le match enregistré pour la reprise.
 * [onFinished] : appelé une fois, avec la fin enregistrée dans le match (celle qui fait foi des deux côtés), pour le
 * bilan des duels.
 * [onWonOnScore] : j'ai gagné aux points un match misé ; la fin attend la concession du perdant, le match enregistré ne
 * doit plus proposer l'abandon.
 * [onStakeChange] : la mise du match a pu changer (partie lancée, Clap!, fin) ; le portefeuille la règle
 * hors de l'écran (paiement d'avance, gain ou perte), sans effet sur un match sans mise.
 *
 * Clap! (match misé seulement, [OnlineBattleSetup.stake]) : écrit par [clap], vu chez l'adversaire par l'écoute du
 * match ; la mise monte tout de suite pour les deux, sans acceptation.
 *
 * Fin aux points d'un match misé : seul le perdant l'écrit (concession, tout de suite ou à sa reprise) ; le gagnant
 * n'écrit rien et attend, sans erreur ni « Réessayer » : son gain est versé quand la fin est enregistrée (écoute, sinon
 * rattrapage par son reçu). Coup invalide sur un match misé : toujours sans vainqueur, écrit tout de suite (mise rendue).
 */
class OnlineBattleSession(
    private val store: OnlineMatchStore,
    private val onFinished: (OnlineBattleSetup, MatchEnd) -> Unit = { _, _ -> },
    private val onStakeChange: (code: String) -> Unit = {},
    private val onWonOnScore: (code: String) -> Unit = {},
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
    private var absentTimer: Job? = null

    /** Fin du match : calculée ici ([conclude]) en attendant celle que le serveur a enregistrée, qui la remplace. */
    private val end = MutableStateFlow<MatchEnd?>(null)
    /** Vrai une fois la fin lue dans le match : plus rien à écrire. */
    private var recorded = false
    /** Chaque « Réessayer » l'incrémente ; la fin du match aussi, pour libérer les attentes. */
    private val retryTick = MutableStateFlow(0)
    /** Opérations en échec qui attendent « Réessayer ». */
    private var failing = 0
    /** Mise lue dans le match ; null pour un match sans mise. */
    private var stake: MatchStake? = null
    /** Tour de mon Clap! en cours d'écriture, montré tout de suite ; oublié s'il est refusé. */
    private var clapping: Int? = null
    private var clapJob: Job? = null
    /** Dernier tour dont mon coup est parti (ou part) : plus de Clap! pour ce tour. */
    private var sentTurn = 0
    /** Tour de la fin calculée ici ou lue dans le match : 6 quand le dernier tour a été ouvert (bonus de mise dû). */
    private var endTurn: Int? = null
    /** Coups par défaut consécutifs de l'adversaire lus jusqu'ici, et le tour du dernier ([noteOpponentTurn]). */
    private var defaultStreak = 0
    private var lastDefaultTurn = 0
    /** Vrai une fois que j'ai abandonné pour inactivité. */
    var idleForfeit = false
        private set

    /** Vrai dès que la fin du match est connue (calculée ou lue) : plus aucun coup ne se joue. */
    val isOver: Boolean get() = end.value != null

    /**
     * Branche la session sur l'écran de [setup] : [scope] porte l'écoute et les écritures, [onChange] republie l'état.
     * [sentTurn] : dernier tour dont mon coup est déjà parti (reprise), plus de Clap! jusqu'à lui.
     */
    fun attach(setup: OnlineBattleSetup, scope: CoroutineScope, onChange: () -> Unit, sentTurn: Int = 0) {
        this.setup = setup
        this.scope = scope
        this.onChange = onChange
        stake = setup.stake
        clapping = null
        endTurn = null
        defaultStreak = 0
        lastDefaultTurn = 0
        this.sentTurn = sentTurn
        watchJob?.cancel()
        watchJob = scope.launch { watch() }
        // La partie commence : la mise de base est payée d'avance
        if (stake != null) onStakeChange(setup.code)
    }

    /** Débranche l'écran : écoute et délais s'arrêtent ; une écriture déjà lancée (abandon, fin) va à son terme. */
    fun detach() {
        watchJob?.cancel()
        claimTimer?.cancel()
        absentTimer?.cancel()
        onChange = {}
    }

    /**
     * État à afficher ; [waiting] vient de l'adversaire distant, [scoreReached] : la partie est finie aux points à
     * l'écran, [turn] : le tour ouvert à l'écran.
     */
    fun ui(waiting: Boolean, scoreReached: Boolean, turn: Int = 0): OnlineBattleUi {
        val ended = end.value
        return OnlineBattleUi(
            opponentName = setup.opponentName,
            waiting = waiting && ended == null,
            networkError = failing > 0,
            // L'écran de fin du combat présente déjà une partie finie aux points, quelle que soit la fin enregistrée ensuite
            ending = ended?.takeIf { it.reason != EndReason.SCORE && !scoreReached }?.let { OnlineEnding(it.reason, resultOf(it)) },
            over = ended != null,
            stake = shownStake()?.let { s ->
                OnlineStakeUi(
                    stake = s.stakeAt(turn),
                    base = s.stake,
                    canClap = ended == null && s.canClap(seat, turn, moveSent = turn <= sentTurn),
                    blocked = clapBlock(s, turn, ended != null),
                    clapped = s.clapOf(seat) != null,
                    opponentClapTurn = s.clapOf(seat.opponent),
                    net = ended?.let { s.net(seat, it, endTurn) },
                    confirming = ended != null && !recorded,
                    balance = setup.startBalance,
                )
            },
        )
    }

    /** Pourquoi le Clap! est grisé au tour [turn] ; null s'il est possible (ou la partie finie). */
    private fun clapBlock(s: MatchStake, turn: Int, ended: Boolean): ClapBlock? = when {
        ended || s.canClap(seat, turn, moveSent = turn <= sentTurn) -> null
        s.clapOf(seat) != null -> ClapBlock.USED
        turn > ClapStakes.LAST_CLAP_TURN -> ClapBlock.LATE
        // Le plafond ne bougera plus : à dire avant le coup parti, qui n'empêche que ce tour-ci
        !s.canClap(seat, turn, moveSent = false) -> ClapBlock.CAP
        // Coup parti au dernier tour de Clap! : plus de tour suivant pour claper
        turn == ClapStakes.LAST_CLAP_TURN -> ClapBlock.LATE
        else -> ClapBlock.MOVE_SENT
    }

    /** La mise lue, avec mon Clap! en cours d'écriture. */
    private fun shownStake(): MatchStake? = stake?.let { s -> clapping?.let { s.withClap(seat, it) } ?: s }

    // --- Clap! -----------------------------------------------------------------------------

    /**
     * Clap! au tour [turn] : montré tout de suite, écrit au mieux (borné) ; refusé par le serveur (trop tard, réseau), il
     * disparaît. Sans effet si le Clap! n'est pas possible (déjà fait, mon coup parti, plafond, match sans mise).
     */
    fun clap(turn: Int) {
        val shown = shownStake() ?: return
        val launcher = scope ?: return
        if (end.value != null || !shown.canClap(seat, turn, moveSent = turn <= sentTurn)) return
        clapping = turn
        onChange()
        clapJob = launcher.launch {
            val written = withTimeoutOrNull(NETWORK_TIMEOUT_MS) { store.clap(code, seat, turn) }?.isSuccess == true
            if (written) onStakeChange(code) else if (stake?.clapOf(seat) == null) clapping = null
            onChange()
        }
    }

    private fun resultOf(end: MatchEnd): OnlineResult = when (end.winner) {
        null -> OnlineResult.NO_WINNER
        seat -> OnlineResult.WON
        else -> OnlineResult.LOST
    }

    // --- Coups -----------------------------------------------------------------------------

    /**
     * Envoie mon coup du tour [turn] ; rend le coup enregistré, une fois confirmé par le serveur : [move], ou le coup par
     * défaut que l'adversaire a écrit à ma place pendant mon absence. Null si le match s'est terminé avant.
     */
    internal suspend fun send(turn: Int, move: OnlineTurn): OnlineTurn? {
        sentTurn = maxOf(sentTurn, turn)
        onChange()
        // Un Clap! en cours d'écriture passe avant le coup : après lui, les règles le refuseraient
        clapJob?.join()
        return reliably { store.submit(code, turn, seat, move) }
    }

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
    internal fun conclude(turn: Int, computed: MatchEnd) {
        // Match misé : un coup invalide ne se prouve pas au serveur, la partie s'arrête toujours sans vainqueur (mise
        // rendue), quel que soit le fautif ; écrit tout de suite, elle ferme le match avant tout coup ou réclamation
        val result = if (stake != null && computed.reason == EndReason.INVALID_MOVE) computed.copy(winner = null) else computed
        if (end.value == null) {
            end.value = result
            endTurn = turn
        }
        closeClaim()
        onChange()
        if (stake != null && result.winner == seat && result.reason == EndReason.SCORE) {
            // Ma victoire ne se prouve pas au serveur : rien à écrire, le perdant concède. Le reçu de mise est assuré
            // (paiement d'avance raté au lancement) pour que le rattrapage règle le gain même écran quitté
            onWonOnScore(code)
            onStakeChange(code)
            return
        }
        scope?.launch { reliably { write(turn, result) } }
    }

    private suspend fun write(turn: Int, result: MatchEnd): Result<Unit> =
        if (result.reason == EndReason.DESYNC) store.markDesync(code, turn) else store.finish(code, turn, result)

    /**
     * Quitter la partie : la défaite est connue tout de suite ici (l'écran de fin s'ouvre, avec la mise perdue), puis
     * l'abandon est écrit au mieux (borné, sans relance) ; rien si la fin est déjà connue. [openTurn] : tour ouvert à
     * l'écran, pour savoir si le bonus du dernier tour est dû (comme le serveur : tour 6 ouvert). Le match enregistré est
     * oublié tout de suite : un match abandonné ne se reprend pas, même si l'écriture échoue (l'adversaire réclamera, et
     * la mise perdue se règle par son reçu).
     */
    fun abandon(openTurn: Int = 0) {
        if (end.value != null) return
        val launcher = scope ?: return
        end.value = MatchEnd(EndReason.ABANDON, winner = seat.opponent)
        endTurn = if (openTurn >= ClapStakes.LAST_TURN) ClapStakes.LAST_TURN else ClapStakes.LAST_TURN - 1
        closeClaim()
        onClosed()
        onChange()
        launcher.launch {
            val written = withTimeoutOrNull(NETWORK_TIMEOUT_MS) { store.abandon(code) }
            // L'écran est peut-être déjà quitté (plus d'écoute) : la perte de la mise se règle d'ici, une fois
            if (written?.isSuccess == true && stake != null && !recorded) onStakeChange(code)
        }
    }

    /** Inactivité : abandon relancé par « Réessayer » s'il échoue, la défaite s'affiche quand le match l'a enregistré. */
    fun forfeitIdle() {
        if (end.value != null || idleForfeit) return
        idleForfeit = true
        scope?.launch { reliably { store.abandon(code) } }
    }

    /** « Réessayer » : relance toutes les opérations en échec. */
    fun retry() {
        retryTick.update { it + 1 }
    }

    // --- Réclamation -----------------------------------------------------------------------

    /** Mon coup du tour [turn] est confirmé : la victoire sera réclamée si l'adversaire ne joue pas dans le délai. */
    internal fun armClaim(turn: Int) {
        claimTimer?.cancel()
        claimTimer = scope?.launch {
            delay(CLAIM_OPEN_MS)
            // Les règles le vérifient à l'heure du serveur
            if (end.value == null) reliably { store.claim(code, turn) }
        }
    }

    /** Le coup adverse est arrivé (ou la partie s'arrête) : plus de réclamation ni de coup par défaut pour ce tour. */
    internal fun closeClaim() {
        claimTimer?.cancel()
        absentTimer?.cancel()
    }

    // --- Adversaire absent -----------------------------------------------------------------

    /**
     * Mon coup du tour [turn] est parti : si l'adversaire n'a toujours pas joué après [waitMillis] (fin de son temps plus la
     * marge), un tour vide portant l'empreinte [digest] (la sienne serait la même, les deux parties étant identiques) est
     * écrit à sa place. Le serveur le refuse s'il est trop tôt à son horloge : l'essai est repris toutes les
     * [OnlineProtocol.ABSENT_RETRY_S] s, au plus [OnlineProtocol.ABSENT_MAX_TRIES] fois, en silence (pas de « Réessayer »).
     * Le coup arrive ensuite par [receive], comme celui d'un adversaire présent.
     */
    internal fun armAbsent(turn: Int, digest: String, waitMillis: Long) {
        absentTimer?.cancel()
        absentTimer = scope?.launch {
            delay(waitMillis)
            repeat(OnlineProtocol.ABSENT_MAX_TRIES) {
                if (end.value != null) return@launch
                val empty = OnlineTurn(TurnPlan.EMPTY, rushesPick = null, digest = digest)
                val written = withTimeoutOrNull(NETWORK_TIMEOUT_MS) { store.submitDefault(code, turn, seat.opponent, empty) }
                if (written?.isSuccess == true) return@launch
                delay(ABSENT_RETRY_MS)
            }
        }
    }

    // --- Adversaire absent pour de bon ----------------------------------------------------

    /**
     * Le coup adverse du tour [turn] est lu ([forfeit] : écrit par défaut à sa place). Au [OnlineProtocol.ABSENT_FORFEIT_TURNS]ᵉ
     * coup par défaut consécutif, sa défaite est déclarée (fin « réclamation » à mon profit, au mieux comme les autres
     * écritures) : un coup réel de sa part remet la chaîne à zéro. Un tour lu deux fois (reprise) ne compte qu'une fois.
     */
    internal fun noteOpponentTurn(turn: Int, forfeit: Boolean) {
        if (!forfeit) {
            defaultStreak = 0
            lastDefaultTurn = 0
            return
        }
        if (turn == lastDefaultTurn) return
        defaultStreak = if (turn == lastDefaultTurn + 1) defaultStreak + 1 else 1
        lastDefaultTurn = turn
        if (defaultStreak == OnlineProtocol.ABSENT_FORFEIT_TURNS && end.value == null) {
            scope?.launch { reliably { store.claim(code, turn) } }
        }
    }

    // --- Écoute du match -------------------------------------------------------------------

    /** Attend la fin du match écrite par l'un ou l'autre appareil ; une écoute coupée se relance avec « Réessayer ». */
    private suspend fun watch() {
        while (true) {
            val finished = try {
                store.observe(code).filterNotNull().first { info -> see(info); info.status == MatchStatus.FINISHED }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                awaitRetry()
                continue
            }
            record(finished.end ?: MatchEnd(EndReason.ABANDON, winner = null), finished.endTurn)
            return
        }
    }

    /** Un état du match lu : la mise (Clap! des deux camps) suit ce qu'écrit le serveur. */
    private fun see(info: MatchInfo) {
        val seen = info.stake ?: return
        if (seen == stake) return
        stake = seen
        if (seen.clapOf(seat) != null) clapping = null
        onStakeChange(code)
        onChange()
    }

    /** La fin enregistrée dans le match, qui fait foi des deux côtés. */
    private fun record(result: MatchEnd, turn: Int?) {
        if (recorded) return
        recorded = true
        end.value = result
        endTurn = turn
        onFinished(setup, result)
        if (stake != null) onStakeChange(code)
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
        const val ABSENT_RETRY_MS = OnlineProtocol.ABSENT_RETRY_S * MILLIS_PER_SECOND
        const val CLAIM_OPEN_MS = (OnlineProtocol.CLAIM_DELAY_S + OnlineProtocol.CLAIM_MARGIN_S) * MILLIS_PER_SECOND
    }
}

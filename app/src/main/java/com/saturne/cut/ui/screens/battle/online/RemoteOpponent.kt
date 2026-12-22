package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.domain.battle.online.StateDigest
import com.saturne.cut.ui.screens.battle.sequence.BattleOpponent
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner.seenBy
import com.saturne.cut.ui.screens.battle.sequence.LocalTurn
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/**
 * L'adversaire d'une partie en ligne : un autre joueur, dont le coup arrive par [session]. À chaque tour : empreinte de
 * l'état canonique d'ouverture, envoi de mon coup, attente du sien, comparaison des empreintes, puis résolution par le
 * moteur sur l'état canonique ([BattleTurnRunner.resolveOnline]). Une partie qui s'arrête (coup illisible ou refusé,
 * désynchronisation, fin écrite par l'adversaire) rend [BattleTurnRunner.TurnOutcome.Failed] sans message : la fin
 * s'affiche par la session.
 */
internal class RemoteOpponent(
    private val session: OnlineBattleSession,
    /** Où le tour est calculé (le moteur est pur) ; les tests y mettent leur répartiteur. */
    private val computeContext: CoroutineContext,
    /** Prévient le ViewModel que [isWaiting] a changé (à publier). */
    private val onWaiting: () -> Unit,
    /** Temps à attendre, à partir de maintenant, avant d'écrire un coup par défaut au tour donné (tour entier plus marge). */
    private val absentWaitMillis: (turn: Int) -> Long,
) : BattleOpponent {
    private val seat: Seat get() = session.seat

    /** Tour ouvert, en canonique et avant les choix des Rushes : point de départ de l'empreinte et de la résolution. */
    private var opened: BattleState? = null

    override val allowsRestart: Boolean get() = false

    override var isWaiting = false
        private set

    /** [deckA] et [deckB] : decks des camps de l'écran (A = ce joueur) ; le moteur reçoit ceux des camps canoniques. */
    override fun start(deckA: List<CardDef>, deckB: List<CardDef>, config: BattleConfig, seed: Long): BattleTurnRunner.Started {
        val (hostDeck, guestDeck) = if (seat == Seat.HOST) deckA to deckB else deckB to deckA
        return BattleTurnRunner.startOnline(hostDeck, guestDeck, config, seed, seat)
    }

    override fun onTurnOpened(state: BattleState, config: BattleConfig) {
        opened = if (state.phase == TurnPhase.PLANNING) state.seenBy(seat) else null
    }

    override fun onTurnPlayable() = Unit

    override suspend fun resolve(before: BattleState, mine: LocalTurn, config: BattleConfig): BattleTurnRunner.TurnOutcome {
        // L'état affiché peut déjà porter mon choix des Rushes : le moteur repart du tour ouvert, choix compris dans le coup
        val start = opened?.takeIf { it.turn == before.turn && !session.isOver } ?: return STOPPED
        val turn = start.turn
        val digest = StateDigest.of(start)
        // Revenu après la fin du temps, mon coup est déjà écrit (tour vide) : c'est celui qui compte, des deux côtés
        val sent = session.send(turn, OnlineTurn(mine.plan, mine.rushesPick, digest)) ?: return STOPPED
        session.armClaim(turn)
        session.armAbsent(turn, digest, absentWaitMillis(turn))
        setWaiting(true)
        val incoming = try {
            session.receive(turn)
        } finally {
            setWaiting(false)
            session.closeClaim()
        }
        val theirs = when (incoming) {
            null -> return STOPPED
            // Coup adverse illisible : il perd, calculé pareil sur son appareil (son propre coup s'y lit pareil)
            IncomingTurn.Malformed -> return stop(turn, MatchEnd(EndReason.INVALID_MOVE, winner = seat))
            is IncomingTurn.Valid -> {
                // Les coups par défaut consécutifs de l'adversaire finissent par le déclarer perdant
                session.noteOpponentTurn(turn, incoming.forfeit)
                incoming.turn
            }
        }
        if (sent.digest != digest || theirs.digest != digest) return stop(turn, MatchEnd(EndReason.DESYNC, winner = null))
        val (turnA, turnB) = if (seat == Seat.HOST) sent to theirs else theirs to sent
        val outcome = withContext(computeContext) { BattleTurnRunner.resolveOnline(start, turnA, turnB, config, seat) }
        return when (outcome) {
            // Le fautif perd ; une erreur du moteur (fautif inconnu) arrête la partie sans vainqueur
            is BattleTurnRunner.OnlineOutcome.Invalid -> stop(turn, MatchEnd(EndReason.INVALID_MOVE, outcome.culprit?.opponent))
            is BattleTurnRunner.OnlineOutcome.Done -> {
                outcome.canonical.outcome?.let { session.conclude(turn, MatchEnd(EndReason.SCORE, winnerOf(it))) }
                outcome.done
            }
        }
    }

    override fun cancel() {
        setWaiting(false)
        session.closeClaim()
    }

    private fun setWaiting(waiting: Boolean) {
        if (isWaiting == waiting) return
        isWaiting = waiting
        onWaiting()
    }

    private fun stop(turn: Int, end: MatchEnd): BattleTurnRunner.TurnOutcome {
        session.conclude(turn, end)
        return STOPPED
    }

    private companion object {
        val STOPPED = BattleTurnRunner.TurnOutcome.Failed(message = null)
    }
}

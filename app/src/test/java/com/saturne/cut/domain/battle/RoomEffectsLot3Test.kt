package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.card
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.plan
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.CaptureResolver
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.engine.PlanError
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** CineClap/02-regles/salles.md : Exclusif, Box-office, Guichet, Avant-première, Séance Gratuite, Salle Intimiste, Loge. */
class RoomEffectsLot3Test {
    private val cheap = film("cheap", 2, 5, cost = 1)
    private val big = film("big", 2, 5, cost = 3)
    private val star = actor("star", 2, cost = 1)

    private fun validate(state: BattleState, plan: TurnPlan) = MoveValidator.validate(state, Side.A, plan, Kit.config)

    private fun hand(vararg defs: CardDef) = defs.mapIndexed { i, d -> card(i, d) }

    /** Ouvre le tour suivant [turn] avec la salle 0 encore cachée : elle se révèle. */
    private fun reveal(effect: RoomEffect, a: List<SeatedCard>, turn: Int = 2): BattleState {
        val state = Kit.state(turn - 1, listOf(room(0, a = a, effect = effect, revealed = false)))
        return BattleEngine.beginTurn(state.copy(phase = TurnPhase.IDLE), Kit.config)
    }

    private fun flops(state: BattleState) = state.rooms[0].seatsA.map { it.flopped }

    @Test fun exclusive_refusesCostOne() {
        val s = Kit.state(3, listOf(room(0, effect = RoomEffect.EXCLUSIVE)), handA = hand(cheap, big, star))
        assertEquals(PlanError.CardNotAllowed(0), validate(s, plan(0 to 0)))
        assertEquals(PlanError.CardNotAllowed(0), validate(s, plan(2 to 0)))
        assertNull(validate(s, plan(1 to 0)))
        assertNull(validate(s, plan(0 to 1)))
    }

    @Test fun exclusive_blindCardsFlopAtReveal_personsIncluded_tokensAndMovedSpared() {
        val s = reveal(
            RoomEffect.EXCLUSIVE,
            listOf(seat(0, cheap), seat(1, big), seat(2, star), seat(3, cheap).copy(moved = true)),
        )
        assertEquals(listOf(true, false, true, false), flops(s))
        assertEquals(listOf(false), flops(reveal(RoomEffect.EXCLUSIVE, listOf(seat(1000, TokenDefs.FIGURINE)))))
    }

    @Test fun floppedPersonGivesNoBonus() {
        val atk = IntArray(2)
        val pv = IntArray(2)
        AuraCalculator.compute(listOf(seat(0, big), seat(1, star, flopped = true)), RoomEffect.NEUTRAL, 3, Kit.config, atk, pv)
        assertEquals(2, atk[0])
    }

    @Test fun boxOffice_capturesByAtk_pvTotalUnchanged() {
        val s = Kit.state(
            6,
            listOf(room(0, a = listOf(seat(0, film("atk", 9, 5))), b = listOf(seat(12, film("pv", 1, 30))), effect = RoomEffect.BOX_OFFICE)),
        )
        val captures = CaptureResolver.capture(s, Kit.config)
        assertEquals(Side.A, captures.byRoom[0])
        assertEquals(5, captures.totalPvA)
        assertEquals(30, captures.totalPvB)
    }

    @Test fun boxOffice_equalAtk_nobody() {
        val s = Kit.state(
            6, listOf(room(0, a = listOf(seat(0, film("x", 3, 5))), b = listOf(seat(12, film("y", 3, 30))), effect = RoomEffect.BOX_OFFICE)),
        )
        assertNull(CaptureResolver.capture(s, Kit.config).byRoom[0])
    }

    @Test fun ticketBooth_oneCardPerTurn_plusTwoPv() {
        val s = Kit.state(6, listOf(room(0, a = listOf(seat(9, big)), effect = RoomEffect.TICKET_BOOTH)), handA = hand(cheap, big))
        assertNull(validate(s, plan(0 to 0)))
        assertEquals(PlanError.CardNotAllowed(0), validate(s, plan(0 to 0, 1 to 0)))
        val atk = IntArray(1)
        val pv = IntArray(1)
        AuraCalculator.compute(listOf(seat(0, big)), RoomEffect.TICKET_BOOTH, 3, Kit.config, atk, pv)
        assertEquals(7, pv[0])
    }

    @Test fun ticketBooth_blind_keepsFirstCardOfEachTurn() {
        val s = reveal(
            RoomEffect.TICKET_BOOTH,
            listOf(seat(0, big).copy(placedTurn = 1), seat(1, big).copy(placedTurn = 1), seat(2, big).copy(placedTurn = 2)),
            turn = 3,
        )
        assertEquals(listOf(false, true, false), flops(s))
    }

    @Test fun premiere_discountsDownToFree_onlyWhenRevealed() {
        val s = Kit.state(2, listOf(room(0, effect = RoomEffect.PREMIERE)), handA = hand(big, cheap), energyA = 2)
        val after = Kit.resolve(s, planA = plan(0 to 0))
        assertEquals(0, after.playerA.energy)
        assertEquals(PlanError.NotEnoughEnergy(3, 2), validate(s, plan(0 to 1)))
        assertNull(validate(s, plan(1 to 0)))
        // salles.md, Avant-première : une carte à 1 est gratuite ici
        assertEquals(2, Kit.resolve(s, planA = plan(1 to 0)).playerA.energy)
        val hidden = Kit.state(2, listOf(room(0, effect = RoomEffect.PREMIERE, revealed = false)), handA = hand(big), energyA = 2)
        assertEquals(PlanError.NotEnoughEnergy(3, 2), validate(hidden, plan(0 to 0)))
    }

    @Test fun freeScreening_costsNothingOnLastTurnOnly() {
        val rooms = listOf(room(0, effect = RoomEffect.FREE_SCREENING))
        assertNull(validate(Kit.state(6, rooms, handA = hand(big, big), energyA = 0), plan(0 to 0, 1 to 0)))
        assertEquals(PlanError.NotEnoughEnergy(3, 0), validate(Kit.state(5, rooms, handA = hand(big), energyA = 0), plan(0 to 0)))
    }

    @Test fun intimate_twoSeats_plusThreeAtk() {
        val s = Kit.state(6, listOf(room(0, effect = RoomEffect.INTIMATE)), handA = hand(cheap, cheap, cheap))
        assertNull(validate(s, plan(0 to 0, 1 to 0)))
        assertEquals(PlanError.RoomFull(0), validate(s, plan(0 to 0, 1 to 0, 2 to 0)))
        val atk = IntArray(1)
        val pv = IntArray(1)
        AuraCalculator.compute(listOf(seat(0, cheap)), RoomEffect.INTIMATE, 3, Kit.config, atk, pv)
        assertEquals(5, atk[0])
    }

    @Test fun intimate_blindExtraCardsFlop() {
        val s = reveal(RoomEffect.INTIMATE, listOf(seat(0, big), seat(1, big), seat(2, big), seat(3, star)))
        assertEquals(listOf(false, false, true, true), flops(s))
    }

    @Test fun lobby_fifthSeatReservedToAPerson() {
        val four = List(4) { seat(10 + it, big) }
        val s = Kit.state(6, listOf(room(0, a = four, effect = RoomEffect.LOBBY)), handA = hand(big, star))
        assertEquals(PlanError.RoomFull(0), validate(s, plan(0 to 0)))
        assertNull(validate(s, plan(1 to 0)))
        // Cinq cartes : combat et capture tiennent dans les tampons
        val full = Kit.resolve(s, planA = plan(1 to 0))
        assertEquals(5, full.rooms[0].seatsA.size)
        assertEquals(Side.A, full.outcome?.captures?.byRoom?.get(0))
    }

    @Test fun lobby_hiddenRoomHasFourSeats() {
        val four = List(4) { seat(10 + it, big) }
        val s = Kit.state(2, listOf(room(0, a = four, effect = RoomEffect.LOBBY, revealed = false)), handA = hand(star))
        assertEquals(PlanError.RoomFull(0), validate(s, plan(0 to 0)))
    }

    /** Parties complètes avec les salles de ce lot : aucune IA ne propose un coup refusé, rien ne plante. */
    @Test fun fullGames_aisStayLegal() {
        val effects = listOf(
            RoomEffect.EXCLUSIVE, RoomEffect.BOX_OFFICE, RoomEffect.TICKET_BOOTH, RoomEffect.PREMIERE,
            RoomEffect.FREE_SCREENING, RoomEffect.INTIMATE, RoomEffect.LOBBY,
        )
        val config = Kit.config.copy(enabledRoomEffects = effects.toSet())
        val ais = listOf(RandomAi, GreedyAi(), SmartAi())
        val deck = com.saturne.cut.domain.battle.catalog.TestDecks.FULL_CURVE
        repeat(60) { seed ->
            val random = Random(seed)
            val ai = ais[seed % ais.size]
            var state = BattleEngine.newGame(deck, deck, config, random)
            while (state.phase != TurnPhase.FINISHED) {
                state = BattleEngine.beginTurn(state, config)
                val a = ai.plan(PlayerView.of(state, Side.A, config), random)
                val b = ai.plan(PlayerView.of(state, Side.B, config), random)
                assertNull("graine $seed, tour ${state.turn}", MoveValidator.validate(state, Side.A, a, config))
                assertNull("graine $seed, tour ${state.turn}", MoveValidator.validate(state, Side.B, b, config))
                state = Kit.resolve(state, a, b, config)
            }
        }
    }
}

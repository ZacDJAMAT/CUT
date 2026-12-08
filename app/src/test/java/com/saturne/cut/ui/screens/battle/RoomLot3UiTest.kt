package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.Kit
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.LOBBY_CENTER
import com.saturne.cut.ui.components.battle.lobbySeat
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/salles.md : ce que le joueur voit des salles Exclusif, Avant-première, Intimiste, Loge, Box-office et Grand Écran. */
class RoomLot3UiTest {
    private val big = Kit.film("big", 2, 5, cost = 3)

    private fun ui(state: BattleState, plan: TurnPlan = TurnPlan.EMPTY) = toUiState(state, plan, Kit.config, emptyList())

    @Test fun seatCountFollowsTheRoom() {
        val rooms = ui(
            Kit.state(3, listOf(Kit.room(0, effect = RoomEffect.INTIMATE), Kit.room(1, effect = RoomEffect.LOBBY))),
        ).rooms
        assertEquals(listOf(2, 5, 4), rooms.map { it.mySlots.size })
        assertTrue(rooms[1].lobby)
    }

    @Test fun premiere_handCardPayableAndEnergySpentWithDiscount() {
        val state = Kit.state(2, listOf(Kit.room(0, effect = RoomEffect.PREMIERE)), handA = listOf(Kit.card(0, big)), energyA = 2)
        assertEquals(2, ui(state).hand.single().playCost)
        assertEquals(0, ui(state, Kit.plan(0 to 0)).energyLeft)
    }

    @Test fun boxOffice_leadFollowsAtk() {
        val room = ui(
            Kit.state(
                3,
                listOf(Kit.room(0, a = listOf(Kit.seat(0, Kit.film("a", 9, 5))), b = listOf(Kit.seat(12, Kit.film("b", 1, 30))), effect = RoomEffect.BOX_OFFICE)),
            ),
        ).rooms[0]
        assertEquals(com.saturne.cut.ui.components.battle.RoomLead.MINE, room.lead)
    }

    @Test fun bigScreen_roomAtkIsShownDoubled_cardKeepsItsOwn() {
        val seats = listOf(Kit.seat(0, Kit.film("a", 3, 1)))
        val room = ui(Kit.state(3, listOf(Kit.room(0, a = seats, effect = RoomEffect.BIG_SCREEN)))).rooms[0]
        assertEquals(6, room.myAtk)
        assertEquals(3, room.mySlots[0]?.atk)
    }

    @Test fun revealFlop_isPlayedAtTurnOpening() {
        val cheap = Kit.film("cheap", 1, 5, cost = 1)
        val held = Kit.state(1, listOf(Kit.room(0, a = listOf(Kit.seat(0, cheap)), effect = RoomEffect.EXCLUSIVE, revealed = false)))
            .copy(phase = TurnPhase.IDLE)
        val sink = ListSink()
        val next = BattleEngine.beginTurn(held, Kit.config, sink)
        val frames = CombatSequenceBuilder.buildOpening(held, next, sink.events, Kit.config)
        assertEquals(CardStatus.FLOP, frames.single().rooms[0].mySlots[0]?.status)
    }

    @Test fun lobbyPlaces_firstPersonInTheCentre_othersInCorners() {
        assertEquals(listOf(0, 1, LOBBY_CENTER, 2, 3), (0..4).map { lobbySeat(2, it) })
        assertEquals(listOf(0, 1, 2, 3), (0..3).map { lobbySeat(-1, it) })
    }
}

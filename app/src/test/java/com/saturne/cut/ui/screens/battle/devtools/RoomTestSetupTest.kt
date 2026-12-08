package com.saturne.cut.ui.screens.battle.devtools

import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.TestDecks
import com.saturne.cut.domain.battle.model.RoomEffect
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Outil de développement « Salles de test ». */
class RoomTestSetupTest {
    private val base = RealBattleConfig.WITH_ROOMS

    private fun start(setup: RoomTestSetup, seed: Int = 1) = BattleEngine.beginTurn(
        BattleEngine.newGame(TestDecks.FULL_CURVE, TestDecks.FULL_CURVE, setup.applyTo(base), Random(seed)),
        setup.applyTo(base),
    )

    @Test fun forcedRoomsKeepTheirPosition_othersStayDistinct() {
        repeat(40) { seed ->
            val rooms = start(RoomTestSetup(rooms = listOf(null, null, RoomEffect.LOBBY)), seed).rooms.map { it.effect }
            assertEquals(RoomEffect.LOBBY, rooms[2])
            assertEquals(3, rooms.toSet().size)
        }
    }

    @Test fun unlimitedEnergyAndFullHand() {
        val state = start(RoomTestSetup(unlimitedEnergy = true, fullHand = true))
        assertEquals(RoomTestSetup.UNLIMITED_ENERGY, state.playerA.energy)
        assertEquals(TestDecks.FULL_CURVE.size, state.playerA.hand.size)
    }

    @Test fun tourCoversEveryRoomAndLoops() {
        var setup = RoomTestSetup(tour = true).moved(0)
        val seen = HashSet<RoomEffect?>()
        repeat(RoomTestSetup.TOUR_ROOMS.size) { seen += setup.rooms[0]; setup = setup.moved(1) }
        assertEquals(RoomTestSetup.TOUR_ROOMS.toSet(), seen)
        assertEquals(RoomTestSetup.TOUR_ROOMS.first(), setup.rooms[0])
        assertEquals(RoomTestSetup.TOUR_ROOMS.last(), setup.moved(-1).rooms[0])
    }
}

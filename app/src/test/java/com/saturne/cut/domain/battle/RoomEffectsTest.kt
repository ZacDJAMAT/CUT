package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.director
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.CombatSkipReason
import com.saturne.cut.domain.battle.model.CombatSkipped
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** CineClap/02-regles/salles.md : salles IMAX, Art et Essai, Drive-in, Salle Blindée, Casting Ouvert, Film Muet. */
class RoomEffectsTest {
    private val atk = IntArray(4)
    private val pv = IntArray(4)
    private fun aura(seats: List<SeatedCard>, effect: RoomEffect, turn: Int = 3) =
        AuraCalculator.compute(seats, effect, turn, Kit.config, atk, pv)

    @Test fun imax_plusOneAtk() {
        aura(listOf(seat(0, film("E1", 2, 5))), RoomEffect.IMAX)
        assertEquals(3, atk[0]); assertEquals(5, pv[0])
    }

    @Test fun artHouse_plusTwoPvOnlyCommonAndRare() {
        for ((rarity, expected) in listOf(
            CardRarity.COMMON to 7, CardRarity.RARE to 7, CardRarity.EPIC to 5,
            CardRarity.LEGENDARY to 5, CardRarity.MYTHIC to 5,
        )) {
            aura(listOf(seat(0, film("F", 2, 5, rarity = rarity))), RoomEffect.ART_HOUSE)
            assertEquals(rarity.name, expected, pv[0])
        }
    }

    @Test fun driveIn_noCombatWhenRevealed() {
        val sink = ListSink()
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("K", 5, 20))), b = listOf(seat(12, film("X", 5, 20))), effect = RoomEffect.DRIVE_IN)))
        val r = Kit.resolve(s, sink = sink)
        assertEquals(0, r.rooms[0].seatsB[0].damage)
        assertTrue(sink.events.contains(CombatSkipped(0, CombatSkipReason.DRIVE_IN)))
    }

    @Test fun hiddenRoomEffectIsNotActive() {
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("K", 5, 20))), b = listOf(seat(12, film("X", 5, 20))), effect = RoomEffect.DRIVE_IN, revealed = false)))
        assertEquals(5, Kit.resolve(s).rooms[0].seatsB[0].damage)
    }

    @Test fun armoredRoom_capsLossAtThreePerTurn() {
        val sink = ListSink()
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("K", 10, 90))), b = listOf(seat(12, film("X", 0, 20))), effect = RoomEffect.ARMORED)))
        val r = Kit.resolve(s, sink = sink)
        assertEquals(3, r.rooms[0].seatsB[0].damage)
        assertEquals(7, sink.events.filterIsInstance<DamageDealt>().single().lost)
    }

    @Test fun openCasting_addsOneToMultiplier() {
        aura(listOf(seat(0, film("E1", 2, 5)), seat(1, actor("A", 2))), RoomEffect.OPEN_CASTING)
        assertEquals(2 + 2 * 2, atk[0])
    }

    @Test fun silentFilm_disablesPersonBonuses() {
        aura(listOf(seat(0, film("E1", 2, 5)), seat(1, actor("A", 2)), seat(2, director("R", 4))), RoomEffect.SILENT_FILM)
        assertEquals(2, atk[0]); assertEquals(5, pv[0])
    }

    @Test fun newGame_neutralByDefault() {
        val s = BattleEngine.newGame(com.saturne.cut.domain.battle.catalog.TestDecks.PALIER_1, com.saturne.cut.domain.battle.catalog.TestDecks.FULL_CURVE, Kit.config, Random(3))
        assertTrue(s.rooms.all { it.effect == RoomEffect.NEUTRAL })
        assertTrue(s.rooms.none { it.revealed })
    }

    @Test fun newGame_drawsOnlyEnabledEffects_distinct() {
        val enabled = setOf(RoomEffect.IMAX, RoomEffect.ARMORED, RoomEffect.DRIVE_IN, RoomEffect.ART_HOUSE)
        repeat(50) { seed ->
            val s = BattleEngine.newGame(
                com.saturne.cut.domain.battle.catalog.TestDecks.PALIER_1, com.saturne.cut.domain.battle.catalog.TestDecks.FULL_CURVE,
                Kit.config.copy(enabledRoomEffects = enabled), Random(seed),
            )
            assertTrue(s.rooms.all { it.effect in enabled })
            assertEquals(3, s.rooms.map { it.effect }.toSet().size)
        }
    }
}

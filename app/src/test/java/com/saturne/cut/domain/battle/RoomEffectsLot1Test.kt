package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.director
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CombatSkipReason
import com.saturne.cut.domain.battle.model.CombatSkipped
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SagaValues
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.model.CardKind
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/salles.md : salles de stats et de règles simples (4, 6, 7, 14, 15, 18 à 24). */
class RoomEffectsLot1Test {
    private val atk = IntArray(4)
    private val pv = IntArray(4)
    private fun aura(seats: List<SeatedCard>, effect: RoomEffect, turn: Int = 3) =
        AuraCalculator.compute(seats, effect, turn, Kit.config, atk, pv)

    private fun dated(year: Int?, kind: CardKind = CardKind.MOVIE) = film("F", 2, 5, kind = kind).copy(releaseYear = year)

    private fun assertStats(expectedAtk: Int, expectedPv: Int, def: CardDef, effect: RoomEffect) {
        aura(listOf(seat(0, def)), effect)
        assertEquals("ATK $def", expectedAtk, atk[0])
        assertEquals("PV $def", expectedPv, pv[0])
    }

    /** Duel d'une salle au tour [turn] ; renvoie les dégâts subis par chaque camp. */
    private fun duel(effect: RoomEffect, turn: Int, sink: ListSink = ListSink()): Pair<Int, Int> {
        val s = Kit.state(turn, listOf(room(0, a = listOf(seat(0, film("K", 5, 90))), b = listOf(seat(12, film("X", 4, 90))), effect = effect)))
        val r = Kit.resolve(s, sink = sink)
        return r.rooms[0].seatsA[0].damage to r.rooms[0].seatsB[0].damage
    }

    /** salles.md, Synergies par données, 21. */
    @Test fun eighties_boundsAreInclusive_filmsAndSeries() {
        assertStats(2, 5, dated(1979), RoomEffect.EIGHTIES)
        assertStats(3, 7, dated(1980), RoomEffect.EIGHTIES)
        assertStats(3, 7, dated(1989, CardKind.SERIES), RoomEffect.EIGHTIES)
        assertStats(2, 5, dated(1990), RoomEffect.EIGHTIES)
        assertStats(2, 5, dated(null), RoomEffect.EIGHTIES)
    }

    /** salles.md, Synergies par données, 22. */
    @Test fun classicScreening_onlyFilmsBefore1980() {
        assertStats(2, 8, dated(1979), RoomEffect.CLASSIC)
        assertStats(2, 5, dated(1980), RoomEffect.CLASSIC)
        assertStats(2, 5, dated(1960, CardKind.SERIES), RoomEffect.CLASSIC)
        assertStats(2, 5, dated(null), RoomEffect.CLASSIC)
    }

    /** salles.md, Synergies par données, 23. */
    @Test fun newReleases_since2020() {
        assertStats(2, 5, dated(2019), RoomEffect.NEW_RELEASES)
        assertStats(4, 5, dated(2020), RoomEffect.NEW_RELEASES)
        assertStats(4, 5, dated(2024, CardKind.SERIES), RoomEffect.NEW_RELEASES)
    }

    /** salles.md, Personnes, 15 : le supplément est multiplié comme le bonus de la personne. */
    @Test fun redCarpet_actorExtraIsMultiplied() {
        val seats = listOf(seat(0, film("E1", 2, 5)), seat(1, actor("A", 2, links = setOf("E1"))), seat(2, director("R", 4)))
        aura(seats, RoomEffect.RED_CARPET)
        assertEquals(2 + (2 + 1) * 2, atk[0])
        assertEquals(5 + 4, pv[0])
    }

    /** salles.md, Personnes, 14. */
    @Test fun masterclass_directorExtraIsMultiplied() {
        val seats = listOf(seat(0, film("E1", 2, 5)), seat(1, actor("A", 2)), seat(2, director("R", 4, links = setOf("E1"))))
        aura(seats, RoomEffect.MASTERCLASS)
        assertEquals(2 + 2, atk[0])
        assertEquals(5 + (4 + 2) * 2, pv[0])
    }

    /** salles.md, Personnes, 18 : « dernier jour » dès le tour 3, sans second bonus au tour 6. */
    @Test fun festival_lastDayBonusFromTurnThree_notTwice() {
        val seats = listOf(seat(0, film("E1", 2, 5)), seat(1, actor("A", 2)))
        for ((turn, multiplier) in listOf(2 to 1, 3 to 2, 5 to 2, 6 to 2)) {
            aura(seats, RoomEffect.FESTIVAL, turn)
            assertEquals("tour $turn", 2 + 2 * multiplier, atk[0])
        }
    }

    /** salles.md, Combat, 6. */
    @Test fun midnight_fightsFromTurnTwo() {
        assertEquals(0 to 0, duel(RoomEffect.MIDNIGHT, 1))
        assertEquals(4 to 5, duel(RoomEffect.MIDNIGHT, 2))
        assertEquals(0 to 0, duel(RoomEffect.NEUTRAL, 2))
    }

    /** salles.md, Combat, 7. */
    @Test fun matinee_fightsFromTurnFour() {
        val sink = ListSink()
        assertEquals(0 to 0, duel(RoomEffect.MATINEE, 3, sink))
        assertTrue(sink.events.contains(CombatSkipped(0, CombatSkipReason.MATINEE)))
        assertEquals(4 to 5, duel(RoomEffect.MATINEE, 4))
    }

    /** salles.md, Combat, 4. */
    @Test fun bigScreen_doublesDamage() {
        assertEquals(8 to 10, duel(RoomEffect.BIG_SCREEN, 3))
    }

    /** salles.md, Combat, 4 : le surplus au-delà des PV reste perdu. */
    @Test fun bigScreen_excessDamageIsLost() {
        val sink = ListSink()
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("K", 5, 90))), b = listOf(seat(12, film("X", 0, 6))), effect = RoomEffect.BIG_SCREEN)))
        val r = Kit.resolve(s, sink = sink)
        assertEquals(6, r.rooms[0].seatsB[0].damage)
        assertEquals(4, sink.events.filterIsInstance<DamageDealt>().single().lost)
    }

    /** salles.md, Synergies par données, 19. */
    @Test fun retrospective_doublesSagaBonus() {
        val seats = listOf(seat(0, film("S1", 2, 5, sagaId = 7)), seat(1, film("S2", 2, 5, sagaId = 7)))
        aura(seats, RoomEffect.RETROSPECTIVE)
        assertEquals(2 + 2 * Kit.config.sagaValues.atkFor(1), atk[0])
        assertEquals(5 + 2 * Kit.config.sagaValues.pvFor(1), pv[0])
    }

    /** salles.md, Synergies par données, 20 : à partir de 2 cartes vivantes, sans grossir ensuite. */
    @Test fun marathon_flatBonusFromTwoCardsOfASaga() {
        val config = Kit.config.copy(sagaValues = SagaValues(maxPartners = 0))
        fun marathon(vararg seats: SeatedCard) = AuraCalculator.compute(seats.toList(), RoomEffect.MARATHON, 3, config, atk, pv)
        val first = seat(0, film("S1", 2, 5, sagaId = 7))
        val second = film("S2", 2, 5, sagaId = 7)
        marathon(first)
        assertEquals(2, atk[0])
        marathon(first, seat(1, second))
        assertEquals(4, atk[0]); assertEquals(4, atk[1]); assertEquals(5, pv[0])
        marathon(first, seat(1, second), seat(2, film("S3", 2, 5, sagaId = 7)))
        assertEquals(4, atk[0])
        marathon(first, seat(1, second, flopped = true))
        assertEquals(2, atk[0])
    }

    /** salles.md, Synergies par données, 24 : une seule fois, même avec plusieurs personnes liées. */
    @Test fun homage_linkedFilmsGainPvOnce() {
        val links = setOf("E1")
        val seats = listOf(
            seat(0, film("E1", 2, 5)), seat(1, film("E2", 2, 5)),
            seat(2, actor("A", 0, links = links)), seat(3, director("R", 0, links = links)),
        )
        aura(seats, RoomEffect.HOMAGE)
        assertEquals(5 + 2, pv[0])
        assertEquals(5, pv[1])
    }
}

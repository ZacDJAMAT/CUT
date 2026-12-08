package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test

/** Une mythique n'a aucun bonus hors de son pouvoir ; effets chiffrés des capacités (CineClap/02-regles/mythiques.md). */
class MythicPowersTest {
    private val atk = IntArray(4)
    private val pv = IntArray(4)

    private fun myth(ability: MythicAbility, id: String = ability.name) =
        FilmDef(id, id, CardRarity.MYTHIC, 6, CardKind.MOVIE, 10, 100, ability = ability)

    private fun seatAt(id: Int, def: CardDef, placedTurn: Int = 3, flopped: Boolean = false) =
        SeatedCard(CardInstance(id, def), 0, flopped, placedTurn)

    private fun aura(seats: List<SeatedCard>, turn: Int = 3, opponents: List<SeatedCard> = emptyList(), effect: RoomEffect = RoomEffect.NEUTRAL) =
        AuraCalculator.compute(seats, effect, turn, Kit.config, atk, pv, opponents = opponents)

    private fun placeA(card: FilmDef, rooms: List<RoomState>, handB: List<CardInstance> = emptyList()) =
        Kit.resolve(Kit.state(2, rooms, handA = listOf(Kit.card(0, card)), handB = handB, energyA = 6, energyB = 6), Kit.plan(0 to 0))

    @Test fun aLoneMythicOnArrivalHasOnlyItsCardStats() {
        // Sans trucage est le seul pouvoir qui agit dès l'arrivée, sans condition
        for (ability in MythicAbility.entries) {
            aura(listOf(seatAt(0, myth(ability), placedTurn = 1)), turn = 1)
            assertEquals("ATK $ability", 10, atk[0])
            assertEquals("PV $ability", if (ability == MythicAbility.SANS_TRUCAGE) 100 + MythicValues.SANS_TRUCAGE_PV else 100, pv[0])
        }
    }

    @Test fun porteFermee_weakensEnemyFilms() {
        aura(listOf(seatAt(0, film("F", 30, 10))), opponents = listOf(seatAt(12, myth(MythicAbility.PORTE_FERMEE))))
        assertEquals(30 - MythicValues.PORTE_FERMEE_ATK_LOSS, atk[0])
    }

    @Test fun tempsFige_weakensEnemyPvOnlyOnArrival() {
        val matrix = listOf(seatAt(12, myth(MythicAbility.TEMPS_FIGE), placedTurn = 3))
        aura(listOf(seatAt(0, film("F", 1, 50))), turn = 3, opponents = matrix)
        assertEquals(50 - MythicValues.TEMPS_FIGE_PV_LOSS, pv[0])
        aura(listOf(seatAt(0, film("F", 1, 50))), turn = 4, opponents = matrix)
        assertEquals(50, pv[0])
    }

    @Test fun cassette_rewardsOnceFound() {
        val seats = listOf(seatAt(0, myth(MythicAbility.CASSETTE_RETROUVEE)))
        aura(seats, turn = 5); assertEquals(10, atk[0])
        aura(seats, turn = 6); assertEquals(10 + MythicValues.CASSETTE_BONUS, atk[0])
    }

    @Test fun infiltration_feedsOnItsNavets() {
        val navets = (0..1).map { seatAt(20 + it, TokenDefs.NAVET, flopped = true) }
        aura(listOf(seatAt(0, myth(MythicAbility.INFILTRATION))), opponents = navets)
        assertEquals(10 + 2 * MythicValues.INFILTRATION_PER_NAVET, atk[0])
    }

    @Test fun performanceCapturee_countsActorsAndEnemiesUpToThree() {
        val enemies = (0..3).map { seatAt(20 + it, film("E$it", 1, 1)) }
        aura(listOf(seatAt(0, myth(MythicAbility.PERFORMANCE_CAPTUREE))), opponents = enemies)
        assertEquals(100 + MythicValues.PERFORMANCE_MAX_CAPTURES * MythicValues.PERFORMANCE_PER_CAPTURE, pv[0])
    }

    @Test fun flopCulte_flopRaisesAlliedPv() {
        aura(listOf(seatAt(0, myth(MythicAbility.FLOP_CULTE), flopped = true), seatAt(1, film("F", 1, 10))))
        assertEquals(10 + MythicValues.FLOP_CULTE_ALLY_PV, pv[1])
    }

    @Test fun chaqueSeconde_boostsAlliedAtk() {
        aura(listOf(seatAt(0, myth(MythicAbility.CHAQUE_SECONDE_COMPTE)), seatAt(1, film("F", 4, 10))))
        assertEquals(4 + MythicValues.CHAQUE_SECONDE_ATK, atk[1])
    }

    @Test fun campBonuses_doNotReturnToTheirSource() {
        aura(listOf(seatAt(0, myth(MythicAbility.ILS_GRANDISSENT), placedTurn = 1), seatAt(1, film("F", 4, 10))), turn = 3)
        assertEquals(100, pv[0]); assertEquals(10 + 3 * MythicValues.ILS_GRANDISSENT_PV_PER_TURN, pv[1])
    }

    @Test fun cliffhanger_gainsPvFromTheNextTurn() {
        val seats = listOf(seatAt(0, myth(MythicAbility.CLIFFHANGER), placedTurn = 3))
        aura(seats, turn = 3); assertEquals(100, pv[0])
        aura(seats, turn = 5); assertEquals(100 + MythicValues.CLIFFHANGER_PV, pv[0])
    }

    @Test fun recette_raisesOtherFilms() {
        val after = placeA(myth(MythicAbility.RECETTE_DU_JOUR), listOf(Kit.room(1, a = listOf(seatAt(5, film("F", 1, 9))))))
        assertEquals(MythicValues.RECETTE_ALLY_PV, Kit.seats(after, 1, Side.A)[0].pvMod)
        assertEquals(0, Kit.seats(after, 0, Side.A)[0].pvMod)
    }

    @Test fun trucage_weakensTheMovedCard() {
        val after = placeA(myth(MythicAbility.TRUCAGE), listOf(Kit.room(0, b = listOf(seatAt(12, film("S", 30, 90))))))
        val moved = Kit.seats(after, 1, Side.B)[0]
        assertEquals(-MythicValues.TRUCAGE_ATK_LOSS, moved.atkMod); assertEquals(-MythicValues.TRUCAGE_PV_LOSS, moved.pvMod)
    }

    @Test fun raccord_raisesThePulledFilm() {
        val after = placeA(myth(MythicAbility.RACCORD_INVISIBLE), listOf(Kit.room(1, a = listOf(seatAt(5, film("F", 1, 9))))))
        val pulled = Kit.seats(after, 0, Side.A).first { it.card.instanceId == 5 }
        assertEquals(MythicValues.RACCORD_BONUS, pulled.atkMod); assertEquals(MythicValues.RACCORD_BONUS, pulled.pvMod)
    }

    @Test fun premiersMots_scalesWithTheSeenCardCost() {
        val after = placeA(myth(MythicAbility.PREMIERS_MOTS), emptyList(), listOf(Kit.card(12, film("B", 1, 1, cost = 5))))
        assertEquals(5 * MythicValues.PREMIERS_MOTS_PER_COST, Kit.seats(after, 0, Side.A)[0].pvMod)
    }

    @Test fun toutDUnCoup_gainsPvPerCardInHand() {
        val deck = (1..3).map { Kit.card(it, film("D$it", 1, 1)) }
        val st = Kit.state(2, handA = listOf(Kit.card(0, myth(MythicAbility.TOUT_D_UN_COUP))), deckA = deck, energyA = 6)
        val after = Kit.resolve(st, Kit.plan(0 to 0))
        assertEquals(3 * MythicValues.TOUT_D_UN_COUP_PV_PER_CARD, Kit.seats(after, 0, Side.A)[0].pvMod)
    }

    @Test fun vague3D_alsoRaisesPv() {
        val after = placeA(myth(MythicAbility.VAGUE_3D), emptyList())
        assertEquals(MythicValues.VAGUE_3D_PV, after.playerA.globalPvBonus)
    }

    @Test fun visionAndGrowth_areIgnoredWithoutPeople() {
        aura(listOf(seatAt(0, myth(MythicAbility.VISION_DAUTEUR)), seatAt(1, actor("A", 2))))
        assertEquals(12, atk[0]) // un acteur ne profite pas de Vision d'auteur
    }
}

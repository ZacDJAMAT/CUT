package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.CampContext
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.engine.PlanError
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test

/** Fondations (modificateurs, énergie bonus, contexte de camp) et capacités mythiques du palier 2. */
class MythicTier2Test {
    private val atk = IntArray(4)
    private val pv = IntArray(4)

    private fun myth(id: String, atk: Int, pv: Int, ability: MythicAbility, kind: CardKind = CardKind.MOVIE, sagaId: Int? = null) =
        FilmDef(id, id, CardRarity.MYTHIC, 6, kind, atk, pv, sagaId, ability = ability)

    private fun seatAt(id: Int, def: CardDef, placedTurn: Int = 0, damage: Int = 0, flopped: Boolean = false) =
        SeatedCard(CardInstance(id, def), damage, flopped, placedTurn)

    private fun aura(
        seats: List<SeatedCard>, turn: Int, effect: RoomEffect = RoomEffect.NEUTRAL, roomIndex: Int = 0, camp: CampContext = CampContext.NONE,
    ) = AuraCalculator.compute(seats, effect, turn, Kit.config, atk, pv, roomIndex = roomIndex, camp = camp)

    private fun damageOf(st: BattleState, room: Int, side: Side, seat: Int = 0) = Kit.seats(st, room, side)[seat].damage

    // --- Fondations ---------------------------------------------------------------------------

    @Test fun modifiersAreApplied() {
        aura(listOf(seatAt(0, film("F", 4, 10)).copy(atkMod = 5, pvMod = -3)), turn = 3)
        assertEquals(9, atk[0]); assertEquals(7, pv[0])
    }

    @Test fun modifiersNeverMakeStatsNegative() {
        aura(listOf(seatAt(0, film("F", 4, 10)).copy(atkMod = -9, pvMod = -30)), turn = 3)
        assertEquals(0, atk[0]); assertEquals(0, pv[0])
    }

    @Test fun globalAtkBonusAppliesToFilms() {
        aura(listOf(seatAt(0, film("F", 4, 10))), turn = 3, camp = CampContext(0, 0, 0, 3))
        assertEquals(7, atk[0])
    }

    @Test fun bonusEnergyIsAddedThenReset() {
        val s = Kit.state(2).copy(phase = TurnPhase.IDLE)
        val withBonus = s.withPlayer(Side.A, s.playerA.copy(bonusEnergy = 2))
        val next = BattleEngine.beginTurn(withBonus, Kit.config)
        assertEquals(Kit.config.energyAt(3) + 2, next.playerA.energy)
        assertEquals(0, next.playerA.bonusEnergy)
        assertEquals(Kit.config.energyAt(3), next.playerB.energy)
    }

    @Test fun campContextCountsRoomsAndSagaAndSeries() {
        val rooms = listOf(
            Kit.room(0, a = listOf(seatAt(0, film("S", 1, 1, sagaId = 7)), seatAt(1, film("T", 1, 1, kind = CardKind.SERIES)))),
            Kit.room(2, a = listOf(seatAt(2, film("U", 1, 1, sagaId = 7), flopped = true), seatAt(3, film("V", 1, 1, kind = CardKind.SERIES)))),
        )
        val c = CampContext.of(rooms, Side.A, 2)
        assertEquals(0b101, c.occupiedRoomsMask)
        assertEquals(1, c.sagaFilmsAlive)
        assertEquals(2, c.seriesAlive)
        assertEquals(1, c.occupiedOtherRooms(0))
        assertEquals(2, c.globalAtkBonus)
    }

    // --- Palier 2 : auras ---------------------------------------------------------------------

    @Test fun imageParImage_pvPerTurnSincePlacement() {
        aura(listOf(seatAt(0, myth("F", 3, 14, MythicAbility.IMAGE_PAR_IMAGE), placedTurn = 2)), turn = 5)
        assertEquals(14 + MythicValues.IMAGE_PAR_IMAGE_PV_PER_TURN * 3, pv[0])
        aura(listOf(seatAt(0, myth("F", 3, 14, MythicAbility.IMAGE_PAR_IMAGE), placedTurn = 5)), turn = 5)
        assertEquals(14, pv[0])
    }

    @Test fun ilsGrandissent_actorBonusGrowsEachTurn() {
        val boyhood = seatAt(0, myth("B", 28, 24, MythicAbility.ILS_GRANDISSENT), placedTurn = 2)
        aura(listOf(boyhood, seatAt(1, film("F", 4, 10)), seatAt(2, actor("A", 2))), turn = 4)
        assertEquals(4 + (2 + MythicValues.ILS_GRANDISSENT_ACTOR_PER_TURN * 3), atk[1])
        assertEquals(10 + MythicValues.ILS_GRANDISSENT_PV_PER_TURN * 3, pv[1])
    }

    @Test fun ilsGrandissent_silentFilmGivesNothing() {
        val boyhood = seatAt(0, myth("B", 28, 24, MythicAbility.ILS_GRANDISSENT), placedTurn = 2)
        aura(listOf(boyhood, seatAt(1, film("F", 4, 10)), seatAt(2, actor("A", 2))), turn = 4, effect = RoomEffect.SILENT_FILM)
        assertEquals(4, atk[1])
    }

    @Test fun rattrapage_plusThreeEachTurnBeforeArrival() {
        aura(listOf(seatAt(0, myth("B", 5, 10, MythicAbility.RATTRAPAGE, CardKind.SERIES), placedTurn = 4)), turn = 4)
        assertEquals(5 + 4 * 3, atk[0]); assertEquals(10 + 4 * 3, pv[0])
    }

    @Test fun cliffhanger_normalThenMultipliedThenNormal() {
        val d = myth("D", 7, 17, MythicAbility.CLIFFHANGER, CardKind.SERIES)
        aura(listOf(seatAt(0, d, placedTurn = 3)), turn = 3); assertEquals(7, atk[0])
        aura(listOf(seatAt(0, d, placedTurn = 3)), turn = 4); assertEquals(7 * MythicValues.CLIFFHANGER_MULTIPLIER, atk[0])
        aura(listOf(seatAt(0, d, placedTurn = 3)), turn = 5); assertEquals(7, atk[0])
    }

    @Test fun cliffhanger_baseAtkIsAvailableWithoutTheSwing() {
        val d = myth("D", 7, 17, MythicAbility.CLIFFHANGER, CardKind.SERIES)
        for (turn in 3..5) {
            AuraCalculator.compute(listOf(seatAt(0, d, placedTurn = 3)), RoomEffect.NEUTRAL, turn, Kit.config, atk, pv, cliffhanger = false)
            assertEquals(7, atk[0])
        }
    }

    @Test fun sansPellicule_ignoresRoomEffects() {
        val sw2 = myth("SW", 19, 16, MythicAbility.SANS_PELLICULE)
        val bonus = MythicValues.SANS_PELLICULE_BONUS
        aura(listOf(seatAt(0, sw2), seatAt(1, film("N", 4, 10))), turn = 3, effect = RoomEffect.IMAX)
        assertEquals(19 + bonus, atk[0]); assertEquals(5, atk[1])
        aura(listOf(seatAt(0, sw2), seatAt(1, film("N", 4, 10)), seatAt(2, actor("A", 2))), turn = 3, effect = RoomEffect.SILENT_FILM)
        assertEquals(21 + bonus, atk[0]); assertEquals(4, atk[1])
        aura(listOf(seatAt(0, sw2)), turn = 3)
        assertEquals(19, atk[0]) // salle sans effet : aucun bonus
    }

    @Test fun troisDimensions_perOtherOccupiedRoom() {
        val toy = seatAt(0, myth("T", 50, 21, MythicAbility.TROIS_DIMENSIONS))
        aura(listOf(toy), turn = 3, roomIndex = 0, camp = CampContext(0b111, 0, 0, 0))
        val gain = MythicValues.TROIS_DIMENSIONS_PER_ROOM * 2
        assertEquals(50 + gain, atk[0]); assertEquals(21 + gain, pv[0])
        aura(listOf(toy), turn = 3, roomIndex = 0, camp = CampContext(0b001, 0, 0, 0))
        assertEquals(50, atk[0])
    }

    @Test fun saisonEvenement_perOtherFilmDoubledForSeries() {
        val racines = seatAt(0, myth("R", 6, 20, MythicAbility.SAISON_EVENEMENT, CardKind.SERIES))
        // 4 films alliés dont 3 séries, elle comprise : 3 autres films, dont 2 séries comptées double
        aura(listOf(racines), turn = 3, camp = CampContext(0b111, 0, 3, 0, filmsAlive = 4))
        assertEquals(20 + MythicValues.SAISON_PV_PER_ALLY * 5, pv[0])
    }

    @Test fun scenePostGenerique_perOtherFilmDoubledForSaga() {
        val iron = seatAt(0, myth("I", 50, 21, MythicAbility.SCENE_POST_GENERIQUE, sagaId = 9))
        // 3 autres films dont 2 de saga, comptés double
        aura(listOf(iron), turn = 3, camp = CampContext(0b111, 3, 0, 0, filmsAlive = 4))
        val gain = MythicValues.SCENE_POST_GENERIQUE_PER_FILM * 5
        assertEquals(50 + gain, atk[0]); assertEquals(21 + gain, pv[0])
    }

    @Test fun flopCulte_flopKeepsAtkButNoPv() {
        val room = myth("TR", 8, 6, MythicAbility.FLOP_CULTE)
        aura(listOf(seatAt(0, room, damage = 6, flopped = true)), turn = 3)
        assertEquals(8 + MythicValues.FLOP_CULTE_ATK, atk[0]); assertEquals(0, pv[0])
    }

    // --- Palier 2 : moteur --------------------------------------------------------------------

    @Test fun theRoomFlopStillAttacksAndIsNotTargeted() {
        val tr = seatAt(0, myth("TR", 8, 6, MythicAbility.FLOP_CULTE), damage = 6, flopped = true)
        val st = Kit.state(3, listOf(Kit.room(0, a = listOf(tr), b = listOf(seatAt(12, film("X", 1, 90))))))
        val after = Kit.resolve(st)
        assertEquals(8 + MythicValues.FLOP_CULTE_ATK, damageOf(after, 0, Side.B))
        assertEquals(6, damageOf(after, 0, Side.A)) // l'ATK de B (1) ne vise pas The Room flop
    }

    @Test fun tempsFige_protectsOnlyItsRoomOnTheTurnOfArrival() {
        val matrix = myth("M", 48, 27, MythicAbility.TEMPS_FIGE)
        val rooms = { placed: Int ->
            listOf(
                Kit.room(0, a = listOf(seatAt(0, matrix, placed)), b = listOf(seatAt(12, film("X", 5, 100)))),
                Kit.room(1, a = listOf(seatAt(1, film("Y", 5, 100))), b = listOf(seatAt(13, film("Z", 5, 100)))),
            )
        }
        val frozen = Kit.resolve(Kit.state(3, rooms(3)))
        assertEquals(0, damageOf(frozen, 0, Side.A)); assertEquals(0, damageOf(frozen, 0, Side.B))
        assertEquals(5, damageOf(frozen, 1, Side.B))
        val later = Kit.resolve(Kit.state(3, rooms(2)))
        assertEquals(48, damageOf(later, 0, Side.B))
    }

    @Test fun porteFermee_locksOpponentPlacementFromNextTurn() {
        val psy = myth("P", 34, 40, MythicAbility.PORTE_FERMEE)
        val hand = listOf(Kit.card(12, film("X", 1, 1)))
        fun state(placed: Int, flopped: Boolean = false) = Kit.state(
            3, listOf(Kit.room(0, a = listOf(seatAt(0, psy, placed, flopped = flopped)))), handB = hand, energyB = 3,
        )
        val plan = Kit.plan(12 to 0)
        assertEquals(PlanError.RoomLocked(0), MoveValidator.validate(state(2), Side.B, plan, Kit.config))
        assertNull(MoveValidator.validate(state(3), Side.B, plan, Kit.config))
        assertNull(MoveValidator.validate(state(2, flopped = true), Side.B, plan, Kit.config))
        assertNull(MoveValidator.validate(state(2), Side.B, Kit.plan(12 to 1), Kit.config))
    }

    @Test fun porteFermee_alsoLocksThePsychoseOwner() {
        val psy = myth("P", 34, 40, MythicAbility.PORTE_FERMEE)
        val hand = listOf(Kit.card(1, film("Y", 1, 1)))
        fun state(placed: Int) = Kit.state(3, listOf(Kit.room(0, a = listOf(seatAt(0, psy, placed)))), handA = hand, energyA = 3)
        val plan = Kit.plan(1 to 0)
        assertEquals(PlanError.RoomLocked(0), MoveValidator.validate(state(2), Side.A, plan, Kit.config))
        // Le tour de la pose, la porte ne s'est pas encore fermée
        assertNull(MoveValidator.validate(state(3), Side.A, plan, Kit.config))
        assertNull(MoveValidator.validate(state(2), Side.A, Kit.plan(1 to 1), Kit.config))
    }
}

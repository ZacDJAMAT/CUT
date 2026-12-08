package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.model.AbilityFizzled
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.OpponentCardSeen
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test

/** Capacités mythiques du palier 4 : déplacements, information, choix. */
class MythicTier4Test {
    private fun myth(id: String, ability: MythicAbility, atk: Int = 1, pv: Int = 10, cost: Int = 6) =
        FilmDef(id, id, CardRarity.MYTHIC, cost, CardKind.MOVIE, atk, pv, ability = ability)

    private fun seatAt(id: Int, def: CardDef, placedTurn: Int = 0) = SeatedCard(CardInstance(id, def), 0, false, placedTurn)

    private fun seats(st: BattleState, room: Int, side: Side) = Kit.seats(st, room, side)

    private fun placeA(card: FilmDef, rooms: List<RoomState>, roomIndex: Int = 0, sink: ListSinkHelper = ListSinkHelper(), handB: List<CardInstance> = emptyList()) =
        Kit.resolve(
            Kit.state(2, rooms, handA = listOf(Kit.card(0, card)), handB = handB, energyA = 6, energyB = 6),
            Kit.plan(0 to roomIndex), sink = sink.sink,
        )

    @Test fun trucage_movesStrongestEnemyToFirstOtherRoomWithFreeSeat() {
        val sink = ListSinkHelper()
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, film("Weak", 10, 9)), seatAt(13, film("Strong", 30, 9)))))
        val after = placeA(myth("VL", MythicAbility.TRUCAGE), rooms, sink = sink)
        assertEquals(listOf(12), seats(after, 0, Side.B).map { it.card.instanceId })
        assertEquals(listOf(13), seats(after, 1, Side.B).map { it.card.instanceId })
        assertEquals(CardMoved(Side.B, 13, 0, 1), sink.of<CardMoved>().single())
    }

    @Test fun trucage_doesNothingWithoutFreeSeatElsewhere() {
        val full = (0..3).map { seatAt(20 + it, film("F$it", 1, 9)) }
        val rooms = listOf(
            Kit.room(0, b = listOf(seatAt(12, film("Strong", 30, 9)))), Kit.room(1, b = full), Kit.room(2, b = full),
        )
        val sink = ListSinkHelper()
        val after = placeA(myth("VL", MythicAbility.TRUCAGE), rooms, sink = sink)
        assertEquals(1, seats(after, 0, Side.B).size)
        // Le trucage échoue sans bruit dans le moteur, mais l'écran en est informé pour jouer son repli (la carte visée reste en place)
        assertEquals(AbilityFizzled(Side.B, 12, 0), sink.of<AbilityFizzled>().single())
        assertTrue(sink.of<CardMoved>().isEmpty())
    }

    @Test fun raccordInvisible_pullsStrongestAllyFromAnotherRoom() {
        val rooms = listOf(
            Kit.room(1, a = listOf(seatAt(5, film("Low", 5, 9)))),
            Kit.room(2, a = listOf(seatAt(6, film("High", 9, 9)))),
        )
        val after = placeA(myth("LC", MythicAbility.RACCORD_INVISIBLE), rooms)
        assertEquals(listOf(0, 6), seats(after, 0, Side.A).map { it.card.instanceId })
        assertTrue(seats(after, 2, Side.A).isEmpty())
        assertEquals(1, seats(after, 1, Side.A).size)
    }

    @Test fun raccordInvisible_withAFullRoom_movesNothingButTellsTheScreen() {
        // La Corde prend le dernier siège de la salle 0 : plus aucun siège libre pour le film le plus fort de la salle 1
        val full = (0..2).map { seatAt(30 + it, film("F$it", 1, 9)) }
        val rooms = listOf(Kit.room(0, a = full), Kit.room(1, a = listOf(seatAt(6, film("High", 9, 9)))))
        val sink = ListSinkHelper()
        val after = placeA(myth("LC", MythicAbility.RACCORD_INVISIBLE), rooms, sink = sink)
        assertEquals(listOf(6), seats(after, 1, Side.A).map { it.card.instanceId })
        assertEquals(4, seats(after, 0, Side.A).size)
        assertEquals(AbilityFizzled(Side.A, 6, 1), sink.of<AbilityFizzled>().single())
        assertTrue(sink.of<CardMoved>().isEmpty())
    }

    @Test fun premiersMots_revealsMostExpensiveCardOfOpponentHand() {
        val handB = listOf(
            Kit.card(12, film("A", 1, 1, cost = 2)), Kit.card(13, film("B", 1, 1, cost = 5)), Kit.card(14, film("C", 1, 1, cost = 3)),
        )
        val sink = ListSinkHelper()
        val after = placeA(myth("CJ", MythicAbility.PREMIERS_MOTS, cost = 2), emptyList(), sink = sink, handB = handB)
        assertEquals(13, after.playerA.seenOpponentCard)
        assertEquals(OpponentCardSeen(Side.A, 13), sink.of<OpponentCardSeen>().single())
        val view = PlayerView.of(after, Side.A, Kit.config)
        assertEquals(listOf(13), view.knownOpponentCards.map { it.instanceId })
        assertTrue(PlayerView.of(after, Side.B, Kit.config).knownOpponentCards.isEmpty())
    }

    @Test fun cassetteRetrouvee_hiddenFromOpponentUntilEndOfTurnFive() {
        val bw = myth("BW", MythicAbility.CASSETTE_RETROUVEE, atk = 18, pv = 15, cost = 4)
        fun state(turn: Int) = Kit.state(turn, listOf(Kit.room(0, a = listOf(seatAt(0, bw)))))
        val hidden = PlayerView.of(state(5), Side.B, Kit.config).rooms[0].theirs[0].card.def
        assertEquals("Carte cachée", hidden.name)
        assertEquals(4, hidden.cost)
        assertEquals(bw, PlayerView.of(state(5), Side.A, Kit.config).rooms[0].mine[0].card.def)
        assertEquals(bw, PlayerView.of(state(6), Side.B, Kit.config).rooms[0].theirs[0].card.def)
    }

    @Test fun choisisTonHistoire_defaultsToPvAndHonoursChoice() {
        val card = myth("BM", MythicAbility.CHOISIS_TON_HISTOIRE, cost = 4)
        val rooms = listOf(Kit.room(0))
        fun run(plan: TurnPlan) = Kit.resolve(Kit.state(2, rooms, handA = listOf(Kit.card(0, card)), energyA = 6), plan)
        val byDefault = seats(run(Kit.plan(0 to 0)), 0, Side.A)[0]
        assertEquals(0, byDefault.atkMod); assertEquals(MythicValues.BANDERSNATCH_BONUS, byDefault.pvMod)
        val atk = seats(run(TurnPlan(listOf(PlaceCard(0, 0)), mapOf(0 to StatChoice.ATK))), 0, Side.A)[0]
        assertEquals(MythicValues.BANDERSNATCH_BONUS, atk.atkMod); assertEquals(0, atk.pvMod)
    }
}

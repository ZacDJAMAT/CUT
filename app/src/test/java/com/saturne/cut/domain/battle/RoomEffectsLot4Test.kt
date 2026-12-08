package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.card
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardRemoved
import com.saturne.cut.domain.battle.model.CardRevived
import com.saturne.cut.domain.battle.model.CardStolen
import com.saturne.cut.domain.battle.model.HandRebooted
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.RoomTriggered
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/salles.md : salles qui retirent, ramènent ou remplacent des cartes en cours de partie. */
class RoomEffectsLot4Test {
    private val deck = (1..4).map { card(it, film("D$it", 1, 1)) }
    private val deckB = (21..24).map { card(it, film("E$it", 1, 1)) }

    /** État prêt à ouvrir le tour [turn] + 1. */
    private fun idle(turn: Int, rooms: List<RoomState>) = Kit.state(turn, rooms, deckA = deck, deckB = deckB).copy(phase = TurnPhase.IDLE)

    private fun begin(state: BattleState, sink: ListSink = ListSink()) = BattleEngine.beginTurn(state, Kit.config, sink)

    private fun ids(state: BattleState, room: Int, side: Side) = Kit.seats(state, room, side).map { it.card.instanceId }

    private inline fun <reified T : BattleEvent> ListSink.of() = events.filterIsInstance<T>()

    // --- Entracte (salles.md, Sièges et flops, 9) ---

    @Test fun intermission_removesFlopsOfBothCampsAndTightensSeats() {
        val sink = ListSink()
        val a = listOf(seat(0, film("A", 1, 5)), seat(1, film("B", 1, 5), flopped = true), seat(2, actor("P", 1), flopped = true), seat(3, film("C", 1, 5)))
        val b = listOf(seat(12, TokenDefs.NAVET, flopped = true), seat(13, film("X", 1, 5)))
        val s = begin(idle(2, listOf(room(0, a = a, b = b, effect = RoomEffect.INTERMISSION))), sink)
        assertEquals(listOf(0, 3), ids(s, 0, Side.A))
        assertEquals(listOf(13), ids(s, 0, Side.B))
        assertEquals(listOf(1, 2, 12), sink.of<CardRemoved>().map { it.instanceId })
        assertEquals(RoomEffect.INTERMISSION, sink.of<RoomTriggered>().single().effect)
    }

    @Test fun intermission_alsoActsOnTheTurnItIsRevealed() {
        val s = begin(idle(1, listOf(room(1, a = listOf(seat(0, film("A", 1, 5), flopped = true)), effect = RoomEffect.INTERMISSION, revealed = false))))
        assertTrue(s.rooms[1].seatsA.isEmpty())
    }

    @Test fun intermission_otherRoomsKeepTheirFlops() {
        val flop = listOf(seat(0, film("A", 1, 5), flopped = true))
        val s = begin(idle(2, listOf(room(0, effect = RoomEffect.INTERMISSION), room(1, a = flop))))
        assertEquals(listOf(0), ids(s, 1, Side.A))
    }

    @Test fun intermission_staysQuietWithoutAFlop() {
        val sink = ListSink()
        begin(idle(2, listOf(room(0, a = listOf(seat(0, film("A", 1, 5))), effect = RoomEffect.INTERMISSION))), sink)
        assertTrue(sink.of<RoomTriggered>().isEmpty())
    }

    /** « Flop culte » : la règle vise tous les flops, The Room comprise (décidé le 2026-12-02). */
    @Test fun intermission_alsoRemovesTheRoom() {
        val culte = film("the-room", 1, 5).copy(ability = MythicAbility.FLOP_CULTE)
        val s = begin(idle(2, listOf(room(0, a = listOf(seat(0, culte, flopped = true)), effect = RoomEffect.INTERMISSION))))
        assertTrue(s.rooms[0].seatsA.isEmpty())
    }

    /** Le nettoyage passe avant les effets de révélation : les Navets tiennent un tour (décidé le 2026-12-02). */
    @Test fun intermission_navetsOfALaterRevealStayForOneTurn() {
        val rooms = listOf(room(0, effect = RoomEffect.INTERMISSION), room(1, effect = RoomEffect.FLOP_ROOM, revealed = false))
        val s = begin(idle(1, rooms))
        assertEquals(1, s.rooms[0].seatsA.size)
        val next = begin(Kit.resolve(s))
        assertTrue(next.rooms[0].seatsA.isEmpty())
    }

    // --- Remake (salles.md, Sièges et flops, 11) ---

    private fun flop(instanceId: Int, id: String, pv: Int, turn: Int) =
        seat(instanceId, film(id, 1, pv), damage = pv, flopped = true).copy(floppedTurn = turn)

    @Test fun remake_oldestFlopOfEachCampReturnsWithHalfItsBasePvRoundedUp() {
        val sink = ListSink()
        val a = listOf(flop(0, "A", 8, turn = 4), flop(1, "B", 7, turn = 3))
        val b = listOf(flop(12, "X", 10, turn = 4))
        val s = begin(idle(4, listOf(room(0, a = a, b = b, effect = RoomEffect.REMAKE))), sink)
        assertEquals(listOf(true, false), s.rooms[0].seatsA.map { it.flopped })
        assertEquals(3, s.rooms[0].seatsA[1].damage)
        assertEquals(5, s.rooms[0].seatsB[0].damage)
        assertEquals(listOf(1, 12), sink.of<CardRevived>().map { it.instanceId })
    }

    @Test fun remake_sameTurn_lowestSeatReturns() {
        val s = begin(idle(4, listOf(room(0, a = listOf(flop(0, "A", 6, 3), flop(1, "B", 6, 3)), effect = RoomEffect.REMAKE))))
        assertEquals(listOf(false, true), s.rooms[0].seatsA.map { it.flopped })
    }

    @Test fun remake_ignoresNavets() {
        val navet = seat(0, TokenDefs.NAVET, flopped = true).copy(floppedTurn = 1)
        val s = begin(idle(4, listOf(room(0, a = listOf(navet, flop(1, "A", 6, 3)), effect = RoomEffect.REMAKE))))
        assertEquals(listOf(true, false), s.rooms[0].seatsA.map { it.flopped })
    }

    @Test fun remake_onlyOnItsTurn() {
        for (turn in listOf(3, 5)) {
            val s = begin(idle(turn, listOf(room(0, a = listOf(flop(0, "A", 6, 2)), effect = RoomEffect.REMAKE))))
            assertTrue(s.rooms[0].seatsA.single().flopped)
        }
    }

    @Test fun flops_areDatedWithTheTurnTheyHappen() {
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("A", 0, 5))), b = listOf(seat(12, film("X", 9, 90))))))
        assertEquals(3, Kit.resolve(s).rooms[0].seatsA.single().floppedTurn)
    }

    // --- Doublure (salles.md, Interaction avec le plateau, 38) ---

    private val newCard = card(50, film("N", 2, 5))

    private fun understudy(seats: List<SeatedCard>, revealed: Boolean = true) =
        Kit.state(3, listOf(room(0, a = seats, effect = RoomEffect.UNDERSTUDY, revealed = revealed)), handA = listOf(newCard), deckA = deck)

    private fun alive(instanceId: Int) = seat(instanceId, film("V$instanceId", 0, 9))

    private fun replace(target: Int? = null) = TurnPlan(listOf(PlaceCard(50, 0, target)))

    @Test fun understudy_targetedFlopIsReplacedOnItsSeat() {
        val sink = ListSink()
        val s = understudy(listOf(alive(0), flop(1, "A", 5, 2), alive(2)))
        val r = Kit.resolve(s, planA = replace(1), sink = sink)
        assertEquals(listOf(0, 50, 2), ids(r, 0, Side.A))
        assertEquals(1, sink.of<CardRemoved>().single().instanceId)
    }

    @Test fun understudy_withoutTargetAFreeSeatComesFirst() {
        val r = Kit.resolve(understudy(listOf(flop(0, "A", 5, 2))), planA = replace())
        assertEquals(listOf(0, 50), ids(r, 0, Side.A))
    }

    @Test fun understudy_fullRoomTakesTheOldestFlop() {
        val r = Kit.resolve(understudy(listOf(alive(0), flop(1, "A", 5, 2), flop(2, "B", 5, 1), alive(3))), planA = replace())
        assertEquals(listOf(0, 1, 50, 3), ids(r, 0, Side.A))
    }

    /** The Room combat encore une fois flop : elle ne se remplace qu'en la visant (décidé le 2026-12-03). */
    @Test fun understudy_theRoomIsReplacedOnlyWhenTargeted() {
        val culte = seat(1, film("the-room", 1, 5).copy(ability = MythicAbility.FLOP_CULTE), flopped = true)
        val s = understudy(listOf(alive(0), culte, alive(2), alive(3)))
        assertTrue(BattleEngine.resolveTurn(s, replace(), TurnPlan.EMPTY, Kit.config) is TurnResolution.Rejected)
        assertEquals(listOf(0, 50, 2, 3), ids(Kit.resolve(s, planA = replace(1)), 0, Side.A))
    }

    @Test fun understudy_aLivingCardCannotBeTargeted() {
        val s = understudy(listOf(alive(0)))
        assertTrue(BattleEngine.resolveTurn(s, replace(0), TurnPlan.EMPTY, Kit.config) is TurnResolution.Rejected)
    }

    @Test fun understudy_hiddenRoomReplacesNothing() {
        val s = understudy(listOf(flop(0, "A", 5, 2)), revealed = false)
        assertTrue(BattleEngine.resolveTurn(s, replace(0), TurnPlan.EMPTY, Kit.config) is TurnResolution.Rejected)
    }

    // --- Reboot (salles.md, Interaction avec la pioche, 42) ---

    private fun rebootState() = Kit.state(
        1, listOf(room(1, effect = RoomEffect.REBOOT, revealed = false)),
        handA = listOf(card(10, film("A", 1, 1)), card(11, film("B", 1, 1))), handB = listOf(card(30, film("X", 1, 1))),
        deckA = deck, deckB = deckB,
    ).copy(phase = TurnPhase.IDLE, reshuffleSeed = 7L)

    @Test fun reboot_handGoesBackAndAsManyCardsAreDrawnBeforeTheTurnDraw() {
        val sink = ListSink()
        val s = begin(rebootState(), sink)
        assertEquals(listOf(listOf(10, 11), listOf(30)), sink.of<HandRebooted>().map { it.instanceIds })
        // Deux cartes repiochées puis la pioche du tour ; aucune carte perdue ni créée
        assertEquals(3, s.playerA.hand.size)
        assertEquals(setOf(1, 2, 3, 4, 10, 11), (s.playerA.hand + s.playerA.deck).map { it.instanceId }.toSet())
        assertEquals(3, s.playerA.deck.size)
    }

    @Test fun reboot_isDeterministicAndHappensOnce() {
        assertEquals(begin(rebootState()), begin(rebootState()))
        val sink = ListSink()
        begin(Kit.resolve(begin(rebootState())), sink)
        assertTrue(sink.of<HandRebooted>().isEmpty())
    }

    @Test fun reboot_forgetsTheCardSeenByFirstWords() {
        val state = rebootState()
        val s = begin(state.copy(playerA = state.playerA.copy(seenOpponentCard = 30)))
        assertNull(s.playerA.seenOpponentCard)
    }

    // --- Fuite de Scénario (salles.md, Interaction avec la main, 41) ---

    private fun leak(revealed: Boolean) = Kit.state(
        1, listOf(room(1, effect = RoomEffect.SCRIPT_LEAK, revealed = revealed)),
        handB = listOf(card(30, film("X", 1, 1)), card(31, film("Y", 1, 1))),
    )

    @Test fun scriptLeak_eachSideSeesTheWholeOpponentHandOnceRevealed() {
        assertTrue(PlayerView.of(leak(revealed = false), Side.A, Kit.config).knownOpponentCards.isEmpty())
        assertEquals(listOf(30, 31), PlayerView.of(leak(revealed = true), Side.A, Kit.config).knownOpponentCards.map { it.instanceId })
        assertTrue(PlayerView.of(leak(revealed = true), Side.B, Kit.config).knownOpponentCards.isEmpty())
    }

    @Test fun scriptLeak_isAnnouncedAtReveal() {
        val sink = ListSink()
        val s = begin(leak(revealed = false).copy(phase = TurnPhase.IDLE), sink)
        assertTrue(s.handsExposed)
        assertEquals(RoomEffect.SCRIPT_LEAK, sink.of<RoomTriggered>().single().effect)
    }

    // --- Piratage (salles.md, Interaction avec la main, 34) ---

    private fun piracy(handA: List<CardInstance>, handB: List<CardInstance>) = Kit.state(
        1, listOf(room(1, effect = RoomEffect.PIRACY, revealed = false)), handA = handA, handB = handB,
    ).copy(phase = TurnPhase.IDLE)

    private fun cost(instanceId: Int, cost: Int) = card(instanceId, film("F$instanceId", 1, 1, cost = cost))

    @Test fun piracy_mostExpensiveCardsSwapAtOnce() {
        val s = begin(piracy(listOf(cost(10, 3), cost(11, 1)), listOf(cost(30, 1), cost(31, 6))))
        assertEquals(listOf(11, 31), s.playerA.hand.map { it.instanceId })
        assertEquals(listOf(30, 10), s.playerB.hand.map { it.instanceId })
    }

    /** Coût égal : la carte piochée en dernier (confirmé le 2026-12-03). */
    @Test fun piracy_tieTakesTheLastDrawn() {
        val sink = ListSink()
        begin(piracy(listOf(cost(10, 4), cost(11, 4), cost(12, 2)), emptyList()), sink)
        assertEquals(listOf(11), sink.of<CardStolen>().map { it.instanceId })
    }

    @Test fun piracy_anEmptyHandStillReceives() {
        val s = begin(piracy(emptyList(), listOf(cost(30, 2))))
        assertEquals(listOf(30), s.playerA.hand.map { it.instanceId })
        assertTrue(s.playerB.hand.isEmpty())
    }

    @Test fun piracy_aSeenCardThatMovesIsForgotten() {
        val state = piracy(listOf(cost(10, 1)), listOf(cost(30, 5)))
        val s = begin(state.copy(playerA = state.playerA.copy(seenOpponentCard = 30)))
        assertNull(s.playerA.seenOpponentCard)
    }

    // --- Rushes (salles.md, Interaction avec la pioche, 37) ---

    private fun rushes(deckA: List<CardInstance>) = Kit.state(
        1, listOf(room(1, effect = RoomEffect.RUSHES, revealed = false)), deckA = deckA,
    ).copy(phase = TurnPhase.IDLE)

    private val pile = listOf(cost(1, 2), cost(2, 5), cost(3, 1), cost(4, 1))

    @Test fun rushes_twoCardsAreSetAsideAndTheTurnDrawTakesTheNext() {
        val s = begin(rushes(pile))
        assertEquals(listOf(1, 2), s.playerA.rushes.map { it.instanceId })
        assertEquals(listOf(3), s.playerA.hand.map { it.instanceId })
    }

    @Test fun rushes_chosenCardGoesToHandAndTheOtherUnderTheDeck() {
        val s = BattleEngine.chooseRushes(begin(rushes(pile)), Side.A, 1)
        assertEquals(listOf(3, 1), s.playerA.hand.map { it.instanceId })
        assertEquals(listOf(4, 2), s.playerA.deck.map { it.instanceId })
        assertTrue(s.playerA.rushes.isEmpty())
    }

    @Test fun rushes_aSingleCardNeedsNoChoice() {
        val s = begin(rushes(listOf(cost(1, 2))))
        assertTrue(s.playerA.rushes.isEmpty())
        assertEquals(listOf(1), s.playerA.hand.map { it.instanceId })
    }

    /** IA et simulations : sans réponse, la carte au coût le plus élevé est gardée avant la résolution. */
    @Test fun rushes_pendingChoiceIsMadeBeforeTheTurnResolves() {
        val s = Kit.resolve(begin(rushes(pile)))
        assertEquals(listOf(3, 2), s.playerA.hand.map { it.instanceId })
    }

    @Test fun rushes_aCardThatWasNotOfferedCannotBeChosen() {
        val s = begin(rushes(pile))
        assertEquals(s, BattleEngine.chooseRushes(s, Side.A, 4))
    }

    // --- Cinéma Ambulant (salles.md, Interaction avec le plateau, 33) ---

    private fun travel(a: List<SeatedCard>, turn: Int = 4, other: List<SeatedCard> = emptyList(), b: List<SeatedCard> = emptyList()) = Kit.state(
        turn, listOf(room(0, a = other), room(1, a = a, b = b, effect = RoomEffect.TRAVELING_CINEMA)),
        handA = listOf(card(50, film("N", 0, 5))),
    )

    private fun moving(vararg moves: Pair<Int, Int>, placements: List<PlaceCard> = emptyList()) =
        TurnPlan(placements, moves = moves.map { MoveCard(it.first, it.second) })

    private fun rejected(state: BattleState, plan: TurnPlan) =
        BattleEngine.resolveTurn(state, plan, TurnPlan.EMPTY, Kit.config) is TurnResolution.Rejected

    @Test fun travel_bothSidesMoveAtOnceBeforePlacements() {
        val sink = ListSink()
        val state = travel(listOf(alive(0), alive(1)), b = listOf(alive(12)))
        val r = Kit.resolve(state, planA = moving(1 to 2), planB = moving(12 to 0), sink = sink)
        assertEquals(listOf(0), ids(r, 1, Side.A))
        assertEquals(listOf(1), ids(r, 2, Side.A))
        assertEquals(listOf(12), ids(r, 0, Side.B))
        assertTrue(r.rooms[2].seatsA.single().moved)
        assertEquals(2, sink.of<CardMoved>().size)
    }

    @Test fun travel_aFreedSeatTakesANewCardTheSameTurn() {
        val full = listOf(alive(0), alive(1), alive(2), alive(3))
        val r = Kit.resolve(travel(full), planA = moving(1 to 0, placements = listOf(PlaceCard(50, 1))))
        assertEquals(listOf(0, 2, 3, 50), ids(r, 1, Side.A))
    }

    @Test fun travel_onlyOnItsTurn() {
        assertTrue(rejected(travel(listOf(alive(0)), turn = 3), moving(0 to 0)))
        assertTrue(rejected(travel(listOf(alive(0)), turn = 5), moving(0 to 0)))
    }

    @Test fun travel_flopsStayAndAFullRoomRefuses() {
        assertTrue(rejected(travel(listOf(flop(0, "A", 5, 2))), moving(0 to 0)))
        val full = listOf(alive(10), alive(11), alive(14), alive(15))
        assertTrue(rejected(travel(listOf(alive(0)), other = full), moving(0 to 0)))
    }

    /** Porte fermée : on n'entre pas dans une salle fermée (décidé le 2026-12-03). */
    @Test fun travel_aLockedRoomCannotBeEntered() {
        val psychosis = seat(60, film("P", 0, 90).copy(ability = MythicAbility.PORTE_FERMEE)).copy(placedTurn = 2)
        assertTrue(rejected(travel(listOf(alive(0)), other = listOf(psychosis)), moving(0 to 0)))
    }
}


package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.Kit
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.CardStatus
import org.junit.Assert.*
import org.junit.Test

/** Affichage des capacités mythiques des paliers 2 à 4 : déroulé du tour, salles fermées, cartes cachées, choix. */
class MythicUiTest {
    private val config = Kit.config

    private fun myth(id: String, ability: MythicAbility, atk: Int = 1, pv: Int = 10, cost: Int = 6) =
        FilmDef(id, id, CardRarity.MYTHIC, cost, CardKind.MOVIE, atk, pv, ability = ability)

    private fun seatAt(id: Int, def: CardDef, placedTurn: Int = 0) = SeatedCard(CardInstance(id, def), 0, false, placedTurn)

    /** État avant résolution et événements du tour (résolution, puis ouverture du tour suivant). */
    private fun run(before: BattleState, planA: TurnPlan, planB: TurnPlan = TurnPlan.EMPTY): Pair<BattleState, List<BattleEvent>> {
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, planA, planB, config, sink))
        BattleEngine.beginTurn(resolved, config, sink)
        return before to sink.events
    }

    @Test fun abilityGetsItsOwnCaptionedFrame_andTheFlopIsShownOnlyOnce() {
        val rooms = listOf(Kit.room(0, b = listOf(SeatedCard(CardInstance(12, Kit.film("Big", 1, 30))), SeatedCard(CardInstance(13, Kit.film("Small", 1, 10))))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("SQ", MythicAbility.JEU_MORTEL))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val captioned = frames.filter { it.caption != null }
        assertEquals(listOf("SQ : Jeu mortel"), captioned.map { it.caption })
        assertEquals(0, captioned.single().focusRoom)
        assertEquals(CardStatus.FLOP, captioned.single().rooms[0].theirSlots[1]!!.status)
        // La carte passe une seule fois de vivante à flop dans le déroulé : avec la capacité, pas une seconde fois dans la salle
        val statuses = frames.map { it.rooms[0].theirSlots[1]?.status }
        assertEquals(1, statuses.zipWithNext().count { (a, b) -> a != CardStatus.FLOP && b == CardStatus.FLOP })
        assertEquals(frames.indexOf(captioned.single()), statuses.indexOfFirst { it == CardStatus.FLOP })
    }

    @Test fun infiltration_showsTheNavetsOnTheOpponentSide() {
        val before = Kit.state(4, handA = listOf(Kit.card(0, myth("PA", MythicAbility.INFILTRATION))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frame = CombatSequenceBuilder.build(b, events, config).first { it.caption != null }
        val theirs = frame.rooms[0].theirSlots.filterNotNull()
        assertEquals(2, theirs.size)
        assertTrue(theirs.all { it.status == CardStatus.FLOP && it.title == "Navet" })
    }

    @Test fun actOne_alsoShowsAbilityFrames() {
        val before = Kit.state(2, handA = listOf(Kit.card(0, myth("RJ", MythicAbility.RECETTE_DU_JOUR))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 1))
        val frames = CombatSequenceBuilder.build(b, events, config)
        assertEquals(listOf(null, 1), frames.map { it.focusRoom })
        assertEquals("RJ : Recette du jour", frames.last().caption)
    }

    @Test fun movedCard_followsItsNewRoom() {
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, Kit.film("Strong", 30, 9)))))
        val before = Kit.state(2, rooms, handA = listOf(Kit.card(0, myth("VL", MythicAbility.TRUCAGE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val after = CombatSequenceBuilder.apply(b, events)
        assertEquals(emptyList<Int>(), after.rooms[0].seatsB.map { it.card.instanceId })
        assertEquals(listOf(12), after.rooms[1].seatsB.map { it.card.instanceId })
    }

    /** Le rejeu applique les faits du moteur (poses, jetons, déplacements, modificateurs, dégâts, flops) et retombe sur son état final. */
    @Test fun replayMatchesTheEngineOnGamesBetweenAllMythicDecks() {
        val cfg = com.saturne.cut.domain.battle.fixtures.RealBattleConfig.WITH_ROOMS
        val ai = com.saturne.cut.domain.battle.ai.GreedyAi()
        fun seats(s: BattleState) = s.rooms.map { r ->
            listOf(r.seatsA, r.seatsB).map { l -> l.map { listOf(it.card.instanceId, it.damage, it.flopped, it.atkMod, it.pvMod) } }
        }
        val decks = com.saturne.cut.domain.battle.fixtures.MythicTestDecks.all
        for (a in decks) for (b in decks) for (seed in 1L..3L) {
            var state = BattleTurnRunner.start(a.cards, b.cards, cfg, seed).state
            val rnd = kotlin.random.Random(seed)
            while (state.phase == TurnPhase.PLANNING) {
                val planA = ai.plan(com.saturne.cut.domain.battle.ai.PlayerView.of(state, Side.A, cfg), rnd)
                val done = BattleTurnRunner.resolve(state, planA, ai, rnd, cfg) as BattleTurnRunner.TurnOutcome.Done
                assertEquals("${a.id}/${b.id} graine $seed tour ${state.turn}", seats(done.state), seats(CombatSequenceBuilder.apply(state, done.events)))
                CombatSequenceBuilder.build(state, done.events, cfg)
                state = done.state
            }
        }
    }

    // --- Salles fermées, cartes cachées --------------------------------------------------------

    @Test fun lockedRoom_isFlaggedForThePlayerOnly() {
        val psy = myth("P", MythicAbility.PORTE_FERMEE)
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, psy, placedTurn = 2))), Kit.room(1, a = listOf(seatAt(1, psy, placedTurn = 2))))
        val ui = toUiState(Kit.state(3, rooms), TurnPlan.EMPTY, config, emptyList())
        assertTrue(ui.rooms[0].locked)
        assertFalse(ui.rooms[1].locked)
        assertFalse(toUiState(Kit.state(2, rooms), TurnPlan.EMPTY, config, emptyList()).rooms[0].locked)
    }

    @Test fun opponentCassette_isHiddenUntilTurnSix_andLeaksNoStats() {
        val bw = myth("BW", MythicAbility.CASSETTE_RETROUVEE, atk = 18, pv = 15, cost = 4)
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, bw, placedTurn = 3))))
        val hidden = toUiState(Kit.state(5, rooms), TurnPlan.EMPTY, config, emptyList()).rooms[0]
        val face = hidden.theirSlots[0]!!
        assertTrue(face.hidden)
        assertEquals("Carte cachée", face.title)
        assertEquals(4, face.cost)
        assertEquals(0, hidden.theirAtk); assertEquals(0, hidden.theirPv)
        val revealed = toUiState(Kit.state(6, rooms), TurnPlan.EMPTY, config, emptyList()).rooms[0]
        assertFalse(revealed.theirSlots[0]!!.hidden)
        assertEquals("BW", revealed.theirSlots[0]!!.title)
        assertTrue(revealed.theirAtk > 0)
    }

    @Test fun opponentCassette_detailAndLogRevealNothing() {
        val bw = myth("BW", MythicAbility.CASSETTE_RETROUVEE, atk = 18, pv = 15, cost = 4)
        val state = Kit.state(5, listOf(Kit.room(0, b = listOf(seatAt(12, bw, placedTurn = 3)))))
        val detail = cardDetail(state, config, TurnPlan.EMPTY, 12)!!
        assertTrue(detail.face.hidden)
        assertNull(detail.mythic)
        assertEquals("une carte cachée", BattleTurnRunner.namesOf(state)[12])
        // Une Cassette du joueur reste lisible pour lui
        val mine = Kit.state(5, listOf(Kit.room(0, a = listOf(seatAt(0, bw, placedTurn = 3)))))
        assertFalse(cardDetail(mine, config, TurnPlan.EMPTY, 0)!!.face.hidden)
    }

    @Test fun seenOpponentCard_isExposedAndOpensItsDetail() {
        val b = Kit.card(13, Kit.film("Costly", 1, 1, cost = 5))
        val base = Kit.state(3, handB = listOf(b))
        val state = base.withPlayer(Side.A, base.playerA.copy(seenOpponentCard = 13))
        assertEquals("Costly", toUiState(state, TurnPlan.EMPTY, config, emptyList()).seenOpponentCard?.title)
        assertNotNull(cardDetail(state, config, TurnPlan.EMPTY, 13))
        assertNull(toUiState(base, TurnPlan.EMPTY, config, emptyList()).seenOpponentCard)
    }

    @Test fun globalAtkBonus_showsOnTheCardsOfTheBoard() {
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(0, Kit.film("F", 4, 10)))))
        val base = Kit.state(3, rooms)
        val state = base.withPlayer(Side.A, base.playerA.copy(globalAtkBonus = 3))
        assertEquals(7, toUiState(state, TurnPlan.EMPTY, config, emptyList()).rooms[0].mySlots[0]!!.atk)
    }

    // --- Choix de Bandersnatch -----------------------------------------------------------------

    private fun bandersnatchDeck() = NamedDeck(
        "bm", "Bandersnatch", 3, List(12) { myth("BM$it", MythicAbility.CHOISIS_TON_HISTOIRE, cost = 1) },
    )

    @Test fun placingBandersnatch_opensTheChoice_thatBlocksOtherActionsUntilAnswered() {
        val vm = BattleTestViewModel(decks = listOf(bandersnatchDeck(), RealDecks.all.first()))
        vm.onTurnAnnounced()
        val first = vm.uiState.value.hand.first().id
        vm.onDropCard(first, 0)
        assertNotNull(vm.uiState.value.choicePrompt)
        assertEquals(1, vm.uiState.value.pendingCount)
        // Le dialogue bloque les autres poses
        vm.onDropCard(vm.uiState.value.hand.first().id, 1)
        assertEquals(1, vm.uiState.value.pendingCount)
        vm.onChooseStat(StatChoice.PV)
        assertNull(vm.uiState.value.choicePrompt)
        assertEquals(1, vm.uiState.value.pendingCount)
    }
}

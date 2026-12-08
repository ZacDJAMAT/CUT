package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.ai.OpponentModel
import com.saturne.cut.domain.battle.ai.PlanSpace
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.hypotheticalState
import com.saturne.cut.domain.battle.ai.takeRushes
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Actions de la nouvelle IA (CineClap/05-architecture/plan-ia.md, lot 1). Règles : salles.md et mythiques.md. */
class StrategistAiTest {
    private val cfg = Kit.config
    private val big = film("big", 10, 20, cost = 3)
    private val small = film("small", 2, 6, cost = 1)

    private fun view(state: BattleState) = PlayerView.of(state, Side.A, cfg)

    private fun plans(state: BattleState): List<TurnPlan> {
        val v = view(state)
        val space = PlanSpace(v, v.hypotheticalState(), 5_000, 200)
        return space.moveSets().flatMap { space.plans(it, Random(1)) }
    }

    private fun hand(vararg defs: CardDef) = defs.mapIndexed { i, d -> Kit.card(i, d) }

    @Test fun everyPlanIsLegal_andCardsCanBeKept() {
        val s = Kit.state(4, handA = hand(big, small, small))
        val all = plans(s)
        assertTrue(all.all { MoveValidator.validate(s, Side.A, it, cfg) == null })
        assertTrue(TurnPlan.EMPTY in all)
        // Énergie 4 : on peut aussi ne jouer qu'une carte à 1 et garder le reste
        assertTrue(all.any { it.placements.size == 1 && it.placements[0].instanceId == 1 })
    }

    /** salles.md, Avant-première : le coût réel de la salle compte, pas le coût imprimé. */
    @Test fun premiere_discountOpensAPlayThePrintedCostForbids() {
        val s = Kit.state(2, listOf(room(0, effect = RoomEffect.PREMIERE)), handA = hand(big), energyA = 2)
        assertEquals(listOf(PlaceCard(0, 0)), StrategistAi().plan(view(s), Random(1)).placements)
    }

    /** salles.md, Séance Gratuite : au tour 6, tout se pose sans énergie. */
    @Test fun freeScreening_playsWithNoEnergy() {
        val s = Kit.state(6, listOf(room(0, effect = RoomEffect.FREE_SCREENING)), handA = hand(big, big), energyA = 0)
        assertEquals(listOf(0, 0), StrategistAi().plan(view(s), Random(1)).placements.map { it.roomIndex })
    }

    /** salles.md, Doublure : une carte remplace un flop de son camp. */
    @Test fun understudy_replacesAFlop() {
        val flops = List(4) { seat(20 + it, small, flopped = true) }
        val s = Kit.state(6, listOf(room(0, a = flops, effect = RoomEffect.UNDERSTUDY)), handA = hand(big))
        assertTrue(plans(s).any { p -> p.placements.any { it.roomIndex == 0 && it.replaces == 22 } })
    }

    /** salles.md, Cinéma Ambulant : au tour 4, l'IA déplace ses cartes d'elle-même quand cela lui rapporte une salle. */
    @Test fun travelingCinema_movesACard() {
        val s = Kit.state(
            4,
            listOf(
                room(0, a = listOf(seat(1, film("a", 0, 20)), seat(2, film("b", 0, 20))), effect = RoomEffect.TRAVELING_CINEMA),
                room(1, a = listOf(seat(3, film("c", 0, 5))), b = listOf(seat(13, film("x", 0, 15)))),
                room(2, b = listOf(seat(14, film("y", 0, 60)))),
            ),
            energyA = 0,
        )
        val plan = StrategistAi().plan(view(s), Random(1))
        assertEquals(listOf(1), plan.moves.map { it.toRoom })
        assertNull(MoveValidator.validate(s, Side.A, plan, cfg))
    }

    /** mythiques.md, Choisis ton histoire : les deux choix sont envisagés. */
    @Test fun bandersnatch_bothChoicesAreTried() {
        val def = FilmDef(
            "bander", "bander", CardRarity.MYTHIC, 2, CardKind.MOVIE, 5, 10, ability = MythicAbility.CHOISIS_TON_HISTOIRE,
        )
        val choices = plans(Kit.state(4, handA = hand(def))).mapNotNull { it.choices[0] }.toSet()
        assertEquals(StatChoice.entries.toSet(), choices)
    }

    /** salles.md, Rushes : l'IA choisit selon ce qu'elle peut jouer, pas seulement la carte la plus chère. */
    @Test fun rushes_keepsThePlayableCard() {
        val offered = listOf(Kit.card(5, film("huge", 40, 40, cost = 6)), Kit.card(6, small))
        val base = Kit.state(6, listOf(room(0, effect = RoomEffect.RUSHES)), energyA = 1)
        val s = base.withPlayer(Side.A, base.playerA.copy(rushes = offered))
        val after = StrategistAi().takeRushes(s, Side.A, cfg, Random(1))
        assertEquals(listOf(6), after.playerA.hand.map { it.instanceId })
        assertTrue(after.playerA.rushes.isEmpty())
    }

    /** plan-ia.md : l'IA ne voit que ce que voit un joueur ; la main et la pioche adverses ne changent rien à son coup. */
    @Test fun plan_doesNotDependOnTheHiddenOpponentCards() {
        fun state(hidden: FilmDef) = Kit.state(
            5, listOf(room(0, b = listOf(seat(20, film("x", 8, 20))))), handA = hand(big, small, small),
            handB = listOf(Kit.card(12, hidden), Kit.card(13, hidden)), deckB = listOf(Kit.card(14, hidden)),
        )
        repeat(5) { seed ->
            assertEquals(
                StrategistAi().plan(view(state(film("weak", 1, 1, cost = 1))), Random(seed)),
                StrategistAi().plan(view(state(film("monster", 99, 99, cost = 5))), Random(seed)),
            )
        }
    }

    /** L'adversaire imaginé : autant de cartes que sa main, celles montrées comprises, tirées de ce qui reste à voir. */
    @Test fun opponentModel_followsPublicInformation() {
        val shown = Kit.card(12, film("shown", 3, 3, cost = 5))
        val s = Kit.state(4, listOf(room(0, effect = RoomEffect.SCRIPT_LEAK)), handB = listOf(shown, Kit.card(13, big)))
        assertEquals(listOf(12, 13), OpponentModel(view(s)).sampleHands(1, Random(1)).single().map { it.instanceId })
        val hidden = Kit.state(4, listOf(room(0, b = listOf(seat(20, film("x", 8, 20, cost = 5))))), handB = List(11) { Kit.card(12 + it, big) })
        // 12 cases moins la carte posée : la case de film à 5 est prise
        val sampled = OpponentModel(view(hidden)).sampleHands(1, Random(1)).single()
        assertEquals(11, sampled.size)
        assertTrue(sampled.none { it.def is FilmDef && it.def.cost == 5 })
    }

    /** plan-ia.md : l'IA connaît les cartes de sa pioche, jamais leur ordre. */
    @Test fun playerView_hidesTheDeckOrder() {
        val deck = listOf(Kit.card(7, big), Kit.card(3, small), Kit.card(5, big))
        val s = Kit.state(3, deckA = deck, handB = listOf(Kit.card(12, big)), deckB = listOf(Kit.card(13, big)))
        val v = view(s)
        assertEquals(listOf(3, 5, 7), v.ownDeck.map { it.instanceId })
        assertEquals(1, v.opponentHandSize)
        assertEquals(1, v.opponentDeckSize)
        assertTrue(v.knownOpponentCards.isEmpty())
    }
}

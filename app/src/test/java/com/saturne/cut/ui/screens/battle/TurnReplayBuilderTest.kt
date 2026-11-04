package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.Kit
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.ui.components.battle.CardStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Le rejeu n'invente rien : il applique les faits du moteur et doit retomber exactement sur son état final. */
class TurnReplayBuilderTest {
    private fun seatsOf(s: BattleState) = s.rooms.map { r ->
        listOf(r.seatsA, r.seatsB).map { seats -> seats.map { Triple(it.card.instanceId, it.damage, it.flopped) } }
    }

    @Test
    fun rejouerTousLesEvenements_retombeSurLEtatDuMoteur_surPlusieursPartiesReelles() {
        val config = RealBattleConfig.WITH_ROOMS
        val ai = GreedyAi()
        for (seed in 1L..25L) {
            var state = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, seed).state
            val rnd = Random(seed)
            while (state.phase == TurnPhase.PLANNING) {
                val planA = ai.plan(PlayerView.of(state, Side.A, config), rnd)
                val done = BattleTurnRunner.resolve(state, planA, ai, rnd, config) as BattleTurnRunner.TurnOutcome.Done
                assertEquals("graine $seed tour ${state.turn}", seatsOf(done.state), seatsOf(TurnReplayBuilder.apply(state, done.events)))
                // Les images intermédiaires existent et la dernière montre le même plateau
                TurnReplayBuilder.build(state, done.state, done.events, done.names, config)
                state = done.state
            }
        }
    }

    private val a1 = Kit.film("A1", 2, 5)
    private val b1 = Kit.film("B1", 3, 2)
    private val h = Kit.film("H", 4, 1)

    private fun scenario(): Triple<BattleState, BattleState, List<BattleEvent>> {
        val before = Kit.state(
            4,
            rooms = listOf(Kit.room(0, a = listOf(Kit.seat(0, a1)), b = listOf(Kit.seat(12, b1)))),
            handA = listOf(Kit.card(1, h)), energyA = 4,
        )
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, Kit.plan(1 to 0), TurnPlan.EMPTY, Kit.config, sink))
        val after = BattleEngine.beginTurn(resolved, Kit.config, sink)
        return Triple(before, after, sink.events)
    }

    @Test
    fun imagesDansLOrdre_reveleePuisDegatsPuisFlop() {
        val (before, after, events) = scenario()
        val names = mapOf(0 to "A1", 1 to "H", 12 to "B1")
        val frames = TurnReplayBuilder.build(before, after, events, names, Kit.config)
        assertTrue(frames[0].caption, frames[0].caption.contains("ne pose aucune carte"))
        val damage = frames.indexOfFirst { it.caption.contains("vous infligez") }
        val flop = frames.indexOfFirst { it.caption.startsWith("FLOP") }
        assertTrue("dégâts avant flop : $damage < $flop", damage in 1 until flop)
        assertTrue(frames[flop].caption, frames[flop].caption.contains("B1"))
        // Chiffres flottants sur la carte touchée, au moment des dégâts seulement
        val hit = frames[damage].rooms[0].theirSlots.filterNotNull().first { it.id == "12" }
        assertTrue(hit.hitAmount > 0)
        assertEquals(0, frames[flop].rooms[0].theirSlots.filterNotNull().first { it.id == "12" }.hitAmount)
        assertEquals(CardStatus.FLOP, frames[flop].rooms[0].theirSlots.filterNotNull().first { it.id == "12" }.status)
        assertTrue(frames.all { it.holdMillis > 0 })
    }

    @Test
    fun acteUn_uneImageExpliqueQuIlNYAPasDeCombat() {
        val before = Kit.state(1, handA = listOf(Kit.card(1, a1)), energyA = 1)
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, Kit.plan(1 to 1), TurnPlan.EMPTY, Kit.config, sink))
        val after = BattleEngine.beginTurn(resolved, Kit.config, sink)
        val frames = TurnReplayBuilder.build(before, after, sink.events, emptyMap(), Kit.config)
        assertTrue(frames.any { it.caption.contains("pas de combat avant le tour 3") })
        assertTrue(frames.none { it.caption.startsWith("FLOP") || it.caption.contains("vous infligez") })
        assertEquals(CardStatus.ALIVE, frames[0].rooms[1].mySlots[0]!!.status)
    }

    @Test
    fun personnePosee_donneUneImageDeBonus_etLesFilmsSontAvantElle() {
        val actor = Kit.actor("P", 2, links = setOf("A1"))
        val before = Kit.state(
            4, rooms = listOf(Kit.room(0, a = listOf(Kit.seat(0, a1)))),
            handA = listOf(Kit.card(1, actor)), energyA = 4,
        )
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, Kit.plan(1 to 0), TurnPlan.EMPTY, Kit.config, sink))
        val after = BattleEngine.beginTurn(resolved, Kit.config, sink)
        val frames = TurnReplayBuilder.build(before, after, sink.events, emptyMap(), Kit.config)
        val reveal = frames[0].rooms[0]
        val bonus = frames[1].rooms[0]
        assertTrue(frames[1].caption, frames[1].caption.contains("bonus"))
        assertEquals(2, reveal.myAtk)                 // sans la personne
        assertEquals(2 + 2 * 2, bonus.myAtk)          // acteur lié : +2 × 2
    }
}

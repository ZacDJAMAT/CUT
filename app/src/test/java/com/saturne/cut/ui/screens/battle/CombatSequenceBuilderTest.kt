package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.Kit
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.ui.components.battle.CardStatus
import com.saturne.cut.ui.components.battle.RoomAttack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Le déroulé n'invente rien : il applique les faits du moteur et doit retomber exactement sur son état final.
 * Combat simultané des deux côtés dans chaque salle, montré en deux temps : CineClap/02-regles/regles-combat.md sections 4 et 6.
 */
class CombatSequenceBuilderTest {
    private fun seatsOf(s: BattleState) = s.rooms.map { r ->
        listOf(r.seatsA, r.seatsB).map { seats -> seats.map { Triple(it.card.instanceId, it.damage, it.flopped) } }
    }

    @Test
    fun appliquerTousLesEvenements_retombeSurLEtatDuMoteur_surPlusieursPartiesReelles() {
        val config = RealBattleConfig.WITH_ROOMS
        val ai = GreedyAi()
        for (seed in 1L..25L) {
            var state = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, seed).state
            val rnd = Random(seed)
            while (state.phase == TurnPhase.PLANNING) {
                val planA = ai.plan(PlayerView.of(state, Side.A, config), rnd)
                val done = BattleTurnRunner.resolve(state, planA, ai, rnd, config) as BattleTurnRunner.TurnOutcome.Done
                assertEquals("graine $seed tour ${state.turn}", seatsOf(done.state), seatsOf(CombatSequenceBuilder.apply(state, done.events)))
                val frames = CombatSequenceBuilder.build(state, done.events, config)
                // Révélation, puis au plus 4 étapes par salle (annonce, adversaire, nous, flops)
                assertTrue(frames.size <= 1 + 4 * state.rooms.size)
                // Dès qu'il y a combat, toutes les salles passent, dans l'ordre
                val visited = frames.mapNotNull { it.focusRoom }.distinct()
                assertTrue("graine $seed tour ${state.turn} : $visited", visited.isEmpty() || visited == state.rooms.map { it.index })
                state = done.state
            }
        }
    }

    private val a1 = Kit.film("A1", 2, 5)
    private val b1 = Kit.film("B1", 3, 2)
    private val c1 = Kit.film("C1", 1, 9)
    private val d1 = Kit.film("D1", 1, 9)
    private val h = Kit.film("H", 4, 1)

    /** Salles 0 et 2 en combat, salle 1 vide. Le joueur pose H en salle 0. */
    private fun scenario(): Pair<BattleState, List<BattleEvent>> {
        val before = Kit.state(
            4,
            rooms = listOf(
                Kit.room(0, a = listOf(Kit.seat(0, a1)), b = listOf(Kit.seat(12, b1))),
                Kit.room(2, a = listOf(Kit.seat(2, c1)), b = listOf(Kit.seat(14, d1))),
            ),
            handA = listOf(Kit.card(1, h)), energyA = 4,
        )
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, Kit.plan(1 to 0), TurnPlan.EMPTY, Kit.config, sink))
        BattleEngine.beginTurn(resolved, Kit.config, sink)
        return before to sink.events
    }

    @Test
    fun toutesLesSallesPassentUneParUne_memeSansCombat() {
        val (before, events) = scenario()
        val frames = CombatSequenceBuilder.build(before, events, Kit.config)
        // révélation ; salle 0 : annonce, adversaire, nous, flops ; salle 1 : annonce seule ; salle 2 : annonce, adversaire, nous
        assertEquals(listOf(null, 0, 0, 0, 0, 1, 2, 2, 2), frames.map { it.focusRoom })
        assertEquals(
            listOf(
                RoomAttack.NONE, RoomAttack.NONE, RoomAttack.THEIRS, RoomAttack.MINE, RoomAttack.NONE,
                RoomAttack.NONE, RoomAttack.NONE, RoomAttack.THEIRS, RoomAttack.MINE,
            ),
            frames.map { it.attack },
        )
        assertTrue(frames.all { it.holdMillis > 0 })
        // Chaque attaque annonce le total de ses dégâts (secousse proportionnelle), les autres étapes aucun
        assertTrue(frames.filter { it.attack != RoomAttack.NONE }.all { it.damage > 0 })
        assertTrue(frames.filter { it.attack == RoomAttack.NONE }.all { it.damage == 0 })
        // Révélation : H est posée, aucun dégât encore
        assertTrue(frames[0].rooms[0].mySlots.filterNotNull().any { it.id == "1" })
        assertTrue(frames[0].rooms.all { r -> (r.mySlots + r.theirSlots).filterNotNull().all { it.hitAmount == 0 } })
    }

    @Test
    fun adversaireAttaquePuisNous_etLesFlopsSeulementApresLesDeuxAttaques() {
        val (before, events) = scenario()
        val frames = CombatSequenceBuilder.build(before, events, Kit.config)
        fun room0(i: Int) = frames[i].rooms[0]
        // Attaque adverse : nos cartes encaissent, les siennes pas encore
        assertTrue(room0(2).mySlots.filterNotNull().any { it.hitAmount > 0 })
        assertTrue(room0(2).theirSlots.filterNotNull().all { it.hitAmount == 0 })
        // Notre attaque : ses cartes encaissent ; B1 est à 0 PV mais n'est pas encore marquée flop
        val b1After = room0(3).theirSlots.filterNotNull().first { it.id == "12" }
        assertTrue(b1After.hitAmount > 0)
        assertEquals(0, b1After.pv)
        assertEquals(CardStatus.ALIVE, b1After.status)
        assertTrue(room0(3).mySlots.filterNotNull().all { it.hitAmount == 0 })
        // Flops : B1 (et H, 1 PV) sont marquées ensemble
        assertEquals(CardStatus.FLOP, room0(4).theirSlots.filterNotNull().first { it.id == "12" }.status)
        assertEquals(CardStatus.FLOP, room0(4).mySlots.filterNotNull().first { it.id == "1" }.status)
    }

    @Test
    fun acteUn_sansCombat_uneSeuleImageDeRevelation_sansSalleEnAvant() {
        val before = Kit.state(1, handA = listOf(Kit.card(1, a1)), energyA = 1)
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, Kit.plan(1 to 1), TurnPlan.EMPTY, Kit.config, sink))
        BattleEngine.beginTurn(resolved, Kit.config, sink)
        val frames = CombatSequenceBuilder.build(before, sink.events, Kit.config)
        assertEquals(1, frames.size)
        assertEquals(null, frames[0].focusRoom)
        assertEquals(CardStatus.ALIVE, frames[0].rooms[1].mySlots[0]!!.status)
    }

    @Test
    fun rienNeBouge_aucuneImage() {
        val before = Kit.state(1)
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, TurnPlan.EMPTY, TurnPlan.EMPTY, Kit.config, sink))
        BattleEngine.beginTurn(resolved, Kit.config, sink)
        assertTrue(CombatSequenceBuilder.build(before, sink.events, Kit.config).isEmpty())
    }

    /** salles.md, Combat, 6 : au tour 2, une Séance de Minuit se bat et se voit à l'écran. */
    @Test
    fun seanceDeMinuit_auTourDeux_leCombatEstMontre() {
        val before = Kit.state(
            2, rooms = listOf(Kit.room(0, a = listOf(Kit.seat(0, a1)), b = listOf(Kit.seat(12, d1)), effect = RoomEffect.MIDNIGHT)),
        )
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, TurnPlan.EMPTY, TurnPlan.EMPTY, Kit.config, sink))
        BattleEngine.beginTurn(resolved, Kit.config, sink)
        val frames = CombatSequenceBuilder.build(before, sink.events, Kit.config)
        assertTrue(frames.any { it.focusRoom == 0 && it.attack == RoomAttack.MINE })
        assertTrue(frames.any { it.focusRoom == 0 && it.attack == RoomAttack.THEIRS })
    }
}

package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.Kit
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.model.TurnStarted
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.screens.battle.CombatFrame
import com.saturne.cut.ui.screens.battle.toUiState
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
                assertEquals("graine $seed tour ${state.turn}", seatsOf(done.beforeTurnStart), seatsOf(CombatSequenceBuilder.apply(state, done.events)))
                // Les images d'effet de salle ne font pas partie du défilé des combats
                val frames = CombatSequenceBuilder.build(state, done.events, config).filterNot { it.roomEffect }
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

    /** Sur des parties réelles aux seules salles qui agissent : l'ouverture rejouée retombe sur l'état du moteur. */
    @Test
    fun ouvertureEtResolution_retombentSurLeMoteur_avecLesSallesQuiAgissent() {
        val config = RealBattleConfig.WITH_ROOMS.copy(
            enabledRoomEffects = setOf(
                RoomEffect.VIDEO_STORE, RoomEffect.EDITING_ROOM, RoomEffect.RECALL, RoomEffect.VIP, RoomEffect.POPCORN_BAR,
                RoomEffect.CRITIC, RoomEffect.DARK_ROOM, RoomEffect.FLOP_ROOM, RoomEffect.CONVENTION,
            ),
        )
        val ai = GreedyAi()
        var openings = 0
        for (seed in 1L..60L) {
            var state = BattleTurnRunner.start(RealDecks.PALIER_1, RealDecks.FULL_CURVE, config, seed).state
            val rnd = Random(seed)
            while (state.phase == TurnPhase.PLANNING) {
                val planA = ai.plan(PlayerView.of(state, Side.A, config), rnd)
                val done = BattleTurnRunner.resolve(state, planA, ai, rnd, config) as BattleTurnRunner.TurnOutcome.Done
                assertEquals("graine $seed tour ${state.turn}", seatsOf(done.beforeTurnStart), seatsOf(CombatSequenceBuilder.apply(state, done.events)))
                CombatSequenceBuilder.build(state, done.events, config)
                val opening = done.events.dropWhile { it !is TurnStarted }
                val frames = CombatSequenceBuilder.buildOpening(done.beforeTurnStart, done.state, opening, config)
                if (frames.isNotEmpty()) {
                    openings++
                    val last = frames.last()
                    assertEquals("graine $seed", done.state.playerA.hand.map { it.instanceId.toString() }, last.hand!!.map { it.id })
                    assertEquals("graine $seed", done.state.playerA.energy, last.energy)
                    assertEquals(
                        "graine $seed",
                        done.state.rooms.map { r -> r.seatsA.map { it.card.instanceId.toString() } },
                        last.rooms.map { r -> r.mySlots.mapNotNull { it?.id } },
                    )
                }
                state = done.state
            }
        }
        assertTrue(openings > 0)
    }

    /** salles.md, Sièges et flops, 9 : le rideau d'Entracte garde les cartes d'avant, puis montre la salle sans ses flops. */
    @Test
    fun ouverture_entracte_leRideauCacheLeDepartDesFlops() {
        val seats = listOf(Kit.seat(10, Kit.film("A", 1, 5), flopped = true), Kit.seat(11, Kit.film("B", 1, 5)))
        val before = Kit.state(2, listOf(Kit.room(0, a = seats, effect = RoomEffect.INTERMISSION))).copy(phase = TurnPhase.IDLE)
        val room = open(before).second.single().rooms[0]
        assertEquals(listOf("11"), room.mySlots.mapNotNull { it?.id })
        assertEquals(listOf("10", "11"), room.intermission!!.mySlotsBefore.mapNotNull { it?.id })
    }

    /** salles.md, Sièges et flops, 11 : le clap part de la carte flop et montre la carte revenue. */
    @Test
    fun ouverture_remake_laCarteResteFlopJusquAuClap() {
        val flop = Kit.seat(10, Kit.film("A", 1, 6), damage = 6, flopped = true)
        val before = Kit.state(4, listOf(Kit.room(0, a = listOf(flop), effect = RoomEffect.REMAKE))).copy(phase = TurnPhase.IDLE)
        val room = open(before).second.single().rooms[0]
        assertEquals(CardStatus.ALIVE, room.mySlots.first()!!.status)
        val revived = room.remake!!.revived.single()
        assertEquals(CardStatus.FLOP, revived.before.status)
        assertTrue(revived.mine)
    }

    /** salles.md, 38 : à la révélation, l'affiche du flop est arrachée sous la carte qui prend son siège. */
    @Test
    fun revelation_doublure_laRemplacanteCouvreLaCarteArrachee() {
        val seats = listOf(Kit.seat(10, Kit.film("A", 1, 5), flopped = true), Kit.seat(11, Kit.film("B", 1, 5)))
        val before = Kit.state(
            2, listOf(Kit.room(0, a = seats, effect = RoomEffect.UNDERSTUDY)), handA = listOf(Kit.card(20, Kit.film("N", 1, 5))),
        )
        val sink = ListSink()
        BattleEngine.resolveTurn(before, TurnPlan(listOf(PlaceCard(20, 0, replaces = 10))), TurnPlan.EMPTY, Kit.config, sink)
        val room = CombatSequenceBuilder.build(before, sink.events, Kit.config).first().rooms[0]
        assertEquals(listOf("20", "11"), room.mySlots.mapNotNull { it?.id })
        val replaced = room.understudy!!.replaced.single()
        assertEquals("20" to "10", replaced.arriving to replaced.before.id)
    }

    /** salles.md, 42 : la main d'avant repart dans la pioche, puis la nouvelle arrive comme une pioche. */
    @Test
    fun ouverture_reboot_laMainPartPuisRevient() {
        val before = Kit.state(
            1, listOf(Kit.room(1, effect = RoomEffect.REBOOT, revealed = false)),
            handA = listOf(Kit.card(10, Kit.film("A", 1, 1))), deckA = deck,
        ).copy(phase = TurnPhase.IDLE)
        val (state, frames) = open(before)
        assertEquals(2, frames.size)
        assertEquals(setOf("10"), frames[0].returning)
        assertEquals(state.playerA.hand.map { it.instanceId.toString() }.toSet(), frames[1].drawn)
    }

    /** salles.md, 34 : la main montre la carte volée à la place de la carte prise, et l'image porte l'échange. */
    @Test
    fun ouverture_piratage_lesDeuxCartesChangentDeMain() {
        val before = Kit.state(
            1, listOf(Kit.room(1, effect = RoomEffect.PIRACY, revealed = false)),
            handA = listOf(Kit.card(10, Kit.film("A", 1, 1, cost = 3))), handB = listOf(Kit.card(30, Kit.film("X", 1, 1, cost = 5))),
        ).copy(phase = TurnPhase.IDLE)
        val frame = open(before).second.single()
        assertEquals("10" to "30", frame.piracy!!.lost!!.id to frame.piracy!!.gained!!.id)
        assertEquals(listOf("30"), frame.hand!!.map { it.id })
    }

    /** salles.md, 33 : à la révélation, la carte déplacée vole de son ancien siège au nouveau ; la préparation la montre arrivée. */
    @Test
    fun revelation_cinemaAmbulant_laCarteVoleVersSaNouvelleSalle() {
        val before = Kit.state(4, listOf(Kit.room(1, a = listOf(Kit.seat(10, Kit.film("A", 0, 5))), effect = RoomEffect.TRAVELING_CINEMA)))
        val plan = TurnPlan(emptyList(), moves = listOf(com.saturne.cut.domain.battle.model.MoveCard(10, 0)))
        val sink = ListSink()
        BattleEngine.resolveTurn(before, plan, TurnPlan.EMPTY, Kit.config, sink)
        val frame = CombatSequenceBuilder.build(before, sink.events, Kit.config).first()
        assertEquals(1, frame.flights.size)
        assertTrue(frame.rooms[0].mySlots.first()!!.inFlight)
        val planning = toUiState(before, TurnPlan.EMPTY, Kit.config, emptyList())
        assertEquals(setOf("10"), planning.rooms[1].movable)
        val moved = toUiState(before, plan, Kit.config, emptyList())
        assertEquals(listOf("10"), moved.rooms[0].mySlots.mapNotNull { it?.id })
        assertTrue(moved.rooms[1].mySlots.all { it == null })
    }

    private fun open(before: BattleState): Pair<BattleState, List<CombatFrame>> {
        val sink = ListSink()
        val state = BattleEngine.beginTurn(before, Kit.config, sink)
        return state to CombatSequenceBuilder.buildOpening(before, state, sink.events, Kit.config)
    }

    private val deck = (1..3).map { Kit.card(it, Kit.film("D$it", 1, 1)) }

    /** salles.md, Tempo et cartes, 27 : la carte de la Vidéothèque arrive après la pioche normale du tour. */
    @Test
    fun ouverture_videotheque_laCarteDeLaSalleArriveEnAnimation() {
        val before = Kit.state(1, listOf(Kit.room(1, effect = RoomEffect.VIDEO_STORE, revealed = false)), deckA = deck)
            .copy(phase = TurnPhase.IDLE)
        val (state, frames) = open(before)
        val frame = frames.single()
        assertEquals(1, frame.focusRoom)
        assertTrue(frame.roomEffect)
        assertEquals(state.playerA.hand.size, frame.hand!!.size)
        assertEquals(setOf("1"), frame.drawn)
    }

    /** salles.md, Tempo et cartes, 31 : l'énergie en plus n'apparaît qu'avec l'image de la salle. */
    @Test
    fun ouverture_carreVip_lImageDonneLEnergie() {
        val before = Kit.state(2, listOf(Kit.room(0, a = listOf(Kit.seat(0, a1)), effect = RoomEffect.VIP))).copy(phase = TurnPhase.IDLE)
        val (state, frames) = open(before)
        assertEquals(4, state.playerA.energy)
        assertEquals(4, frames.single().energy)
    }

    @Test
    fun ouverture_sansSalleQuiAgit_aucuneImage() {
        assertTrue(open(Kit.state(1).copy(phase = TurnPhase.IDLE)).second.isEmpty())
    }

    /** salles.md, Combat et pioche, 30 et 12 : la Critique frappe avant les combats, le Rappel pioche après. */
    @Test
    fun critiquePuisRappel_leursImagesEncadrentLesCombats() {
        val before = Kit.state(
            6,
            rooms = listOf(
                Kit.room(0, a = listOf(Kit.seat(0, a1)), b = listOf(Kit.seat(12, d1)), effect = RoomEffect.CRITIC),
                Kit.room(1, a = listOf(Kit.seat(2, c1)), b = listOf(Kit.seat(13, b1)), effect = RoomEffect.DARK_ROOM),
            ),
        )
        val sink = ListSink()
        Kit.resolved(BattleEngine.resolveTurn(before, TurnPlan.EMPTY, TurnPlan.EMPTY, Kit.config, sink))
        val frames = CombatSequenceBuilder.build(before, sink.events, Kit.config)
        assertTrue(frames.first().roomEffect)
        assertEquals(0, frames.first().focusRoom)
        // La perte de la Critique n'est pas rejouée avec les attaques de la salle
        assertEquals(1, frames.count { it.roomEffect })

        val recall = Kit.state(
            4, rooms = listOf(Kit.room(0, a = listOf(Kit.seat(0, h)), b = listOf(Kit.seat(12, d1)), effect = RoomEffect.RECALL)), deckA = deck,
        )
        val after = ListSink()
        Kit.resolved(BattleEngine.resolveTurn(recall, TurnPlan.EMPTY, TurnPlan.EMPTY, Kit.config, after))
        val last = CombatSequenceBuilder.build(recall, after.events, Kit.config).last()
        assertTrue(last.roomEffect)
        assertEquals(setOf("1"), last.drawn)
    }
}

package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.Kit
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_LAND_MS
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_BOOST_MS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_RESUME_MILLIS
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.components.battle.mythic.mythicEffectText
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_HOLD_MS
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_IN_MS
import com.saturne.cut.ui.components.battle.effects.handCardX
import com.saturne.cut.ui.components.battle.effects.premiersMotsReveal
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_MILLIS
import com.saturne.cut.ui.components.battle.effects.premiersMotsBreath
import com.saturne.cut.ui.components.battle.effects.SATIRE_MILLIS
import com.saturne.cut.ui.components.battle.effects.INFILTRATION_MILLIS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_MILLIS
import com.saturne.cut.ui.components.battle.effects.RACCORD_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.RACCORD_MILLIS
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_MILLIS
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_SHIELD_MS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_MILLIS
import com.saturne.cut.ui.screens.battle.sequence.ABILITY_SCENE_MILLIS
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnPresenter
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner
import com.saturne.cut.ui.screens.battle.sequence.CHAINS_SCENE_MILLIS
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import com.saturne.cut.ui.screens.battle.sequence.FREEZE_SCENE_MILLIS
import com.saturne.cut.ui.screens.battle.sequence.REVEAL_MILLIS
import com.saturne.cut.ui.screens.battle.sequence.REVEAL_MYTHIC_MILLIS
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

    @Test fun mythicIsIntroducedBeforeItsAbility_andTheFlopIsShownOnlyOnce() {
        val rooms = listOf(Kit.room(0, b = listOf(SeatedCard(CardInstance(12, Kit.film("Big", 1, 30))), SeatedCard(CardInstance(13, Kit.film("Small", 1, 10))))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("SQ", MythicAbility.JEU_MORTEL))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val presented = frames.single { it.intro != null }
        val intro = presented.intro!!
        assertEquals("SQ", intro.card.title)
        // Sans titre de mythe, le nom de la capacité le remplace
        assertEquals("Jeu mortel", intro.mythTitle)
        assertEquals(MythicAbility.JEU_MORTEL.text, intro.effect)
        assertTrue(intro.mine)
        // Le siège de la carte présentée reste vide, la carte de la présentation ne l'est pas
        assertTrue(presented.rooms[0].mySlots[0]!!.onStage)
        assertFalse(intro.card.onStage)
        assertNull(presented.focusRoom)
        // La présentation montre le plateau d'avant ; la scène de Jeu mortel montre la carte visée encore debout (éliminée à l'écran) ; le flop vient ensuite
        val announce = frames.indexOf(presented)
        assertNotEquals(CardStatus.FLOP, presented.rooms[0].theirSlots[1]!!.status)
        val scene = frames[announce + 1]
        assertNull(scene.intro)
        assertEquals(MythicAbility.JEU_MORTEL, scene.scene!!.ability)
        assertEquals(0, scene.scene!!.room)
        // Le laser visite les deux cartes adverses, la victime en dernier ; la scène dure jusqu'à la fin de l'animation
        val plan = scene.rooms[0].deadly!!
        assertEquals(listOf(0, 1), plan.stops.sorted().let { listOf(it.first(), it.last()) })
        assertEquals(1, plan.stops.last())
        assertEquals(2, plan.stops.size)
        assertEquals(plan.shootMs, scene.scene!!.shootMs)
        assertEquals(plan.totalMs.toLong(), scene.holdMillis)
        assertNotEquals(CardStatus.FLOP, scene.rooms[0].theirSlots[1]!!.status)
        assertEquals(plan.shootMs, scene.rooms[0].theirSlots[1]!!.eliminatedAtMs)
        assertEquals(0, scene.rooms[0].theirSlots[0]!!.eliminatedAtMs)
        assertEquals(CardStatus.FLOP, frames[announce + 2].rooms[0].theirSlots[1]!!.status)
        assertEquals(0, frames[announce + 2].rooms[0].theirSlots[1]!!.eliminatedAtMs)
        assertNull(frames[announce + 2].rooms[0].deadly)
        // La carte passe une seule fois de vivante à flop dans le déroulé : avec la capacité, pas une seconde fois dans la salle
        val statuses = frames.map { it.rooms[0].theirSlots[1]?.status }
        assertEquals(1, statuses.zipWithNext().count { (a, b) -> a != CardStatus.FLOP && b == CardStatus.FLOP })
        assertEquals(announce + 2, statuses.indexOfFirst { it == CardStatus.FLOP })
    }

    @Test fun infiltration_showsTheNavetsOnTheOpponentSide() {
        val before = Kit.state(4, handA = listOf(Kit.card(0, myth("PA", MythicAbility.INFILTRATION))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.INFILTRATION }
        val s = scene.scene!!
        // Parasite est le 1er siège de la salle 0 (notre camp) ; les trois Navets arrivent aux sièges 0, 1 et 2, du camp adverse
        assertTrue(s.mine)
        assertEquals(0, s.room)
        assertEquals(0, s.originSeat)
        assertEquals(listOf(0, 1, 2), s.spawns.map { it.seat })
        assertTrue(s.spawns.all { it.face.navet && it.face.status == CardStatus.FLOP && it.face.title == "Navet" })
        assertEquals(INFILTRATION_MILLIS.toLong(), scene.holdMillis)
        // La scène joue sur le plateau d'avant : les sièges des Navets sont vides, c'est elle qui les amène
        assertTrue(scene.rooms[0].theirSlots.filterNotNull().isEmpty())
        assertTrue(frames[frames.indexOf(scene) - 1].rooms[0].theirSlots.filterNotNull().isEmpty())
        // Les Navets sont là à l'image suivante
        val theirs = frames[frames.indexOf(scene) + 1].rooms[0].theirSlots.filterNotNull()
        assertEquals(3, theirs.size)
        assertTrue(theirs.all { it.status == CardStatus.FLOP && it.title == "Navet" && it.navet })
    }

    @Test fun infiltration_withAFullOpponentRoom_hasNoCustomScene() {
        val full = (0..3).map { seatAt(40 + it, Kit.film("F$it", 1, 9)) }
        val before = Kit.state(4, listOf(Kit.room(0, b = full)), handA = listOf(Kit.card(0, myth("PA", MythicAbility.INFILTRATION))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        assertTrue(frames.none { it.scene?.ability == MythicAbility.INFILTRATION })
    }

    @Test fun cliffhanger_arrival_showsTheToBeContinuedSceneWithoutChangingTheAtk() {
        val before = Kit.state(4, handA = listOf(Kit.card(0, myth("DA", MythicAbility.CLIFFHANGER, atk = 7, pv = 17))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.CLIFFHANGER && !it.scene!!.resume }
        val s = scene.scene!!
        assertFalse(s.resume)
        assertTrue(s.mine)
        assertEquals(0, s.room)
        assertEquals(0, s.originSeat)
        assertEquals(CLIFFHANGER_MILLIS.toLong(), scene.holdMillis)
        // La carte garde son ATK : le panneau ne fait qu'annoncer la suite
        assertEquals(7, scene.rooms[0].mySlots[0]!!.atk)
        // La scène passe après la révélation, avant les salles
        assertTrue(frames.indexOf(scene) > 0)
        assertTrue(frames.indexOf(scene) < frames.indexOfFirst { it.scene == null && it.attack == RoomAttack.NONE && it.focusRoom == 0 })
    }

    @Test fun cliffhanger_openingOfTheNextTurn_showsTheAtkMultiplicationLast() {
        val before = Kit.state(4, handA = listOf(Kit.card(0, myth("DA", MythicAbility.CLIFFHANGER, atk = 7, pv = 17))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.last()
        assertTrue(scene.scene!!.resume)
        assertEquals(CLIFFHANGER_RESUME_MILLIS.toLong(), scene.holdMillis)
        val card = scene.rooms[0].mySlots[0]!!
        assertEquals(7 * MythicValues.CLIFFHANGER_MULTIPLIER, card.atk)
        assertEquals(7, card.atkBefore)
        assertEquals(7 * (MythicValues.CLIFFHANGER_MULTIPLIER - 1), card.boostAtk)
        assertEquals(CLIFFHANGER_BOOST_MS, card.statsDelayMillis)
        assertEquals(MythicValues.CLIFFHANGER_PV, card.boostPv)
        assertEquals(17, card.pvBefore)
        assertEquals(17 + MythicValues.CLIFFHANGER_PV, card.pv)
    }

    @Test fun satire_lossLargerThanTheAtk_showsOnlyWhatTheCardHad() {
        val weak = Kit.film("W", 9, 40)
        val before = Kit.state(
            4, listOf(Kit.room(0, b = listOf(seatAt(12, weak)))),
            handA = listOf(Kit.card(0, myth("SI", MythicAbility.SATIRE))), energyA = 6,
        )
        val (b, events) = run(before, Kit.plan(0 to 0))
        val card = CombatSequenceBuilder.build(b, events, config).first { it.scene?.ability == MythicAbility.SATIRE }.rooms[0].theirSlots[0]!!
        assertEquals(0, card.atk)
        assertEquals(9, card.atkBefore)
        assertEquals(-9, card.boostAtk)
    }

    @Test fun trucage_showsTheLossAfterTheMove() {
        val target = Kit.film("T", 60, 80)
        val before = Kit.state(
            4, listOf(Kit.room(0, b = listOf(seatAt(12, target))), Kit.room(1)),
            handA = listOf(Kit.card(0, myth("VL", MythicAbility.TRUCAGE))), energyA = 6,
        )
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.indexOfFirst { it.scene?.ability == MythicAbility.TRUCAGE }
        val card = frames[scene + 1].rooms[1].theirSlots[0]!!
        assertEquals(60 - MythicValues.TRUCAGE_ATK_LOSS, card.atk)
        assertEquals(60, card.atkBefore)
        assertEquals(-MythicValues.TRUCAGE_ATK_LOSS, card.boostAtk)
        assertEquals(-MythicValues.TRUCAGE_PV_LOSS, card.boostPv)
    }

    @Test fun sansPellicule_arrival_showsItsScene_andTheShieldDeploysDuringIt() {
        val before = Kit.state(
            4, listOf(Kit.room(0, effect = RoomEffect.IMAX)),
            handA = listOf(Kit.card(0, myth("SW", MythicAbility.SANS_PELLICULE, atk = 19, pv = 16))), energyA = 6,
        )
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.SANS_PELLICULE }
        val s = scene.scene!!
        assertTrue(s.mine)
        assertEquals(0, s.room)
        assertEquals(0, s.originSeat)
        assertEquals(SANS_PELLICULE_MILLIS.toLong(), scene.holdMillis)
        // La carte garde sa place, avec son champ de force qui se déploie à l'instant voulu
        val card = scene.rooms[0].mySlots[0]!!
        assertEquals("SW", card.title)
        assertTrue(card.shielded)
        assertEquals(SANS_PELLICULE_SHIELD_MS, card.shieldDelayMillis)
        // Avant la scène, pas de champ de force ; après, il est en place (sans délai) jusqu'à la fin du tour
        val at = frames.indexOf(scene)
        assertTrue(at > 0)
        assertTrue(frames.take(at).all { f -> f.rooms.flatMap { it.mySlots + it.theirSlots }.filterNotNull().none { it.shielded } })
        val after = frames.drop(at + 1).flatMap { f -> f.rooms.flatMap { it.mySlots } }.filterNotNull().filter { it.title == "SW" }
        assertTrue(after.isNotEmpty())
        assertTrue(after.all { it.shielded && it.shieldDelayMillis == 0 })
    }

    @Test fun sansPellicule_playsInAnyRoom_evenWithoutEffect() {
        val before = Kit.state(4, listOf(Kit.room(0)), handA = listOf(Kit.card(0, myth("SW", MythicAbility.SANS_PELLICULE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        assertTrue(CombatSequenceBuilder.build(b, events, config).any { it.scene?.ability == MythicAbility.SANS_PELLICULE })
    }

    @Test fun sansPellicule_adverseCard_isInTheOtherCamp() {
        val before = Kit.state(4, listOf(Kit.room(0, effect = RoomEffect.ART_HOUSE)), handB = listOf(Kit.card(0, myth("SW", MythicAbility.SANS_PELLICULE))), energyB = 6)
        val (b, events) = run(before, TurnPlan.EMPTY, Kit.plan(0 to 0))
        val scene = CombatSequenceBuilder.build(b, events, config).single { it.scene?.ability == MythicAbility.SANS_PELLICULE }
        assertFalse(scene.scene!!.mine)
        assertTrue(scene.rooms[0].theirSlots[0]!!.shielded)
    }

    @Test fun sansPellicule_theTurnAfter_hasNoAnimation_butTheShieldStays() {
        val sw = myth("SW", MythicAbility.SANS_PELLICULE)
        val before = Kit.state(4, listOf(Kit.room(0, a = listOf(seatAt(0, sw, placedTurn = 3)), effect = RoomEffect.IMAX)))
        val (b, events) = run(before, Kit.plan())
        val frames = CombatSequenceBuilder.build(b, events, config)
        assertTrue(frames.none { it.scene?.ability == MythicAbility.SANS_PELLICULE })
        val cards = frames.flatMap { f -> f.rooms.flatMap { it.mySlots } }.filterNotNull()
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.all { it.shielded && it.shieldDelayMillis == 0 })
    }

    @Test fun sansPellicule_aFloppedCard_loosesItsShield() {
        val sw = myth("SW", MythicAbility.SANS_PELLICULE)
        val before = Kit.state(4, listOf(Kit.room(0, a = listOf(SeatedCard(CardInstance(1, sw), 0, true, 3)))))
        val (b, events) = run(before, Kit.plan())
        val cards = CombatSequenceBuilder.build(b, events, config).flatMap { f -> f.rooms.flatMap { it.mySlots } }.filterNotNull()
        assertTrue(cards.none { it.shielded })
    }

    @Test fun cliffhanger_resolvingTheMultipliedTurn_doesNotReplayTheGain() {
        // Le gain a été montré à l'ouverture du tour 4 : le résoudre ne ramène pas la carte à son ancienne valeur
        val dallas = myth("DA", MythicAbility.CLIFFHANGER, atk = 7, pv = 17)
        val before = Kit.state(4, listOf(Kit.room(0, a = listOf(seatAt(0, dallas, placedTurn = 3)))))
        val (b, events) = run(before, Kit.plan())
        assertTrue(CombatSequenceBuilder.build(b, events, config).none { it.scene?.ability == MythicAbility.CLIFFHANGER })
    }

    @Test fun cliffhanger_opponentCard_isInTheTopGrid() {
        val dallas = myth("DA", MythicAbility.CLIFFHANGER, atk = 7, pv = 17)
        val before = Kit.state(4, listOf(Kit.room(1, b = listOf(seatAt(0, Kit.film("X", 1, 9)), seatAt(1, dallas, placedTurn = 4)))))
        val (b, events) = run(before, Kit.plan())
        val s = CombatSequenceBuilder.build(b, events, config).first { it.scene?.ability == MythicAbility.CLIFFHANGER }.scene!!
        assertFalse(s.mine)
        assertEquals(1, s.room)
        assertEquals(1, s.originSeat)
    }

    @Test fun abilityDraw_showsTheNewCardsOnlyInTheirOwnFrame() {
        val deck = List(5) { Kit.card(20 + it, Kit.film("D$it", 1, 1)) }
        val hand = listOf(Kit.card(0, myth("TD", MythicAbility.TOUT_D_UN_COUP)), Kit.card(1, Kit.film("Keep", 1, 1)))
        val before = Kit.state(2, handA = hand, deckA = deck, energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val announce = frames.indexOfFirst { it.intro != null }
        // L'annonce montre la main sans les cartes piochées (et sans la carte posée)
        assertEquals(listOf("1"), frames[announce].hand!!.map { it.id })
        // La pioche a sa propre image, avec les 4 cartes qui arrivent et plus de panneau
        val draw = frames.single { it.drawn.isNotEmpty() }
        assertNull(draw.intro)
        assertEquals(4, draw.drawn.size)
        assertEquals(5, draw.hand!!.size)
        assertTrue(draw.hand!!.map { it.id }.containsAll(draw.drawn))
        assertTrue(frames.indexOf(draw) > announce)
    }

    @Test fun revealedMythic_ignitesOnTheRevealFrame_andPlainCardsDoNot() {
        val hand = listOf(Kit.card(0, myth("Boom", MythicAbility.SANS_PELLICULE)), Kit.card(1, Kit.film("Plain", 1, 5)))
        val before = Kit.state(2, handA = hand, energyA = 9)
        val (b, events) = run(before, Kit.plan(0 to 0, 1 to 1))
        val reveal = CombatSequenceBuilder.build(b, events, config).first()
        assertTrue(reveal.ignite)
        assertTrue(reveal.rooms[0].mySlots[0]!!.igniting)
        assertFalse(reveal.rooms[1].mySlots[0]!!.igniting)
        // Une carte ordinaire seule ne déclenche ni embrasement ni durée supplémentaire
        val plain = CombatSequenceBuilder.build(b, run(before, Kit.plan(1 to 1)).second, config).first()
        assertFalse(plain.ignite)
        assertEquals(REVEAL_MILLIS, plain.holdMillis)
        assertEquals(REVEAL_MYTHIC_MILLIS, reveal.holdMillis)
    }

    @Test fun trucage_carriesItsScene_onTheBoardBeforeTheMove_withTheTargetSeatEmpty() {
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, Kit.film("Weak", 5, 9)), seatAt(13, Kit.film("Strong", 30, 9)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("VL", MythicAbility.TRUCAGE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.TRUCAGE }
        val trick = scene.scene!!.trick!!
        // La carte la plus forte (2e siège adverse, grille du haut) part de la salle 0 vers le premier siège libre de la salle 1
        assertEquals(0, trick.fromRoom)
        assertEquals(1, trick.fromSeat)
        assertEquals(1, trick.toRoom)
        assertEquals(0, trick.toSeat)
        assertTrue(trick.inTopGrid)
        assertEquals("Strong", trick.face.title)
        assertEquals(TRUCAGE_MILLIS.toLong(), scene.holdMillis)
        // La scène joue sur le plateau d'avant : le siège de la carte visée est vide (la scène la dessine), les autres cartes restent en place
        assertNull(scene.rooms[0].theirSlots[1])
        assertEquals("Weak", scene.rooms[0].theirSlots[0]!!.title)
        assertTrue(scene.rooms[1].theirSlots.all { it == null })
        // Les images suivantes montrent le plateau d'après, sans animation d'arrivée en plus
        val afterScene = frames[frames.indexOf(scene) + 1]
        assertEquals("Strong", afterScene.rooms[1].theirSlots[0]!!.title)
        assertEquals(0, afterScene.rooms[1].theirSlots[0]!!.movedFrom)
    }

    @Test fun trucage_withoutAFreeSeat_stillGetsAShortSceneWhereTheCardStaysPut() {
        val full = (0..3).map { seatAt(20 + it, Kit.film("F$it", 1, 9)) }
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, Kit.film("Strong", 30, 9)))), Kit.room(1, b = full), Kit.room(2, b = full))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("VL", MythicAbility.TRUCAGE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.TRUCAGE }
        val trick = scene.scene!!.trick!!
        assertNull(trick.toRoom)
        assertEquals(0, trick.fromSeat)
        assertEquals(TRUCAGE_FIZZLE_MILLIS.toLong(), scene.holdMillis)
        // La carte visée n'a pas bougé : elle est toujours dans la salle 0 après la scène
        val afterScene = frames[frames.indexOf(scene) + 1]
        assertEquals("Strong", afterScene.rooms[0].theirSlots[0]!!.title)
    }

    @Test fun raccordInvisible_carriesItsScene_onTheBoardBeforeTheMove_withTheArrivalSeatEmpty() {
        val rooms = listOf(Kit.room(0), Kit.room(1, a = listOf(seatAt(5, Kit.film("Weak", 5, 9)), seatAt(6, Kit.film("Strong", 30, 9)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("LC", MythicAbility.RACCORD_INVISIBLE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.RACCORD_INVISIBLE }
        val move = scene.scene!!.trick!!
        // Notre film le plus fort (2e siège de la salle 1, grille du bas) rejoint la salle 0, derrière La Corde (siège 1)
        assertEquals(1, move.fromRoom)
        assertEquals(1, move.fromSeat)
        assertEquals(0, move.toRoom)
        assertEquals(1, move.toSeat)
        assertFalse(move.inTopGrid)
        assertEquals("Strong", move.face.title)
        // La corde part de La Corde : salle 0, premier siège
        assertEquals(0, scene.scene!!.room)
        assertEquals(0, scene.scene!!.originSeat)
        assertEquals(RACCORD_MILLIS.toLong(), scene.holdMillis)
        // La scène joue sur le plateau d'avant : le siège de la carte visée est vide, celui d'arrivée aussi
        assertNull(scene.rooms[1].mySlots[1])
        assertEquals("Weak", scene.rooms[1].mySlots[0]!!.title)
        assertNull(scene.rooms[0].mySlots[1])
        val afterScene = frames[frames.indexOf(scene) + 1]
        assertEquals("Strong", afterScene.rooms[0].mySlots[1]!!.title)
    }

    @Test fun raccordInvisible_withAFullRoom_getsAShortSceneWhereTheCardStaysPut() {
        val full = (0..2).map { seatAt(30 + it, Kit.film("F$it", 1, 9)) }
        val rooms = listOf(Kit.room(0, a = full), Kit.room(1, a = listOf(seatAt(6, Kit.film("Strong", 30, 9)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("LC", MythicAbility.RACCORD_INVISIBLE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.RACCORD_INVISIBLE }
        val move = scene.scene!!.trick!!
        assertNull(move.toRoom)
        assertEquals(1, move.fromRoom)
        assertEquals(0, move.fromSeat)
        // La Corde est le dernier siège de la salle pleine (4e), d'où part la corde
        assertEquals(0, scene.scene!!.room)
        assertEquals(3, scene.scene!!.originSeat)
        assertEquals(RACCORD_FIZZLE_MILLIS.toLong(), scene.holdMillis)
        // Le film visé n'a pas bougé : il est toujours dans la salle 1 après la scène
        val afterScene = frames[frames.indexOf(scene) + 1]
        assertEquals("Strong", afterScene.rooms[1].mySlots[0]!!.title)
    }

    @Test fun produitsDerives_carriesItsScene_onTheBoardBeforeTheFigurines_withTheirSeatsEmpty() {
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(5, Kit.film("Hulk", 2, 3)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("SW", MythicAbility.PRODUITS_DERIVES))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.PRODUITS_DERIVES }
        val s = scene.scene!!
        // La Guerre des étoiles est le 2e siège de la salle 0 ; les deux Figurines arrivent aux sièges 2 et 3, de notre camp
        assertTrue(s.mine)
        assertEquals(0, s.room)
        assertEquals(1, s.originSeat)
        assertEquals(listOf(2, 3), s.spawns.map { it.seat })
        assertTrue(s.spawns.all { it.face.figurine && it.face.title == "Figurine" && it.face.atkBase == 3 && it.face.pvBase == 5 })
        assertEquals(PRODUITS_MILLIS.toLong(), scene.holdMillis)
        // La scène joue sur le plateau d'avant : les sièges des Figurines sont vides, puis elles sont là
        assertNull(scene.rooms[0].mySlots[2])
        assertNull(scene.rooms[0].mySlots[3])
        val afterScene = frames[frames.indexOf(scene) + 1]
        assertEquals("Figurine", afterScene.rooms[0].mySlots[2]!!.title)
        assertTrue(afterScene.rooms[0].mySlots[3]!!.figurine)
    }

    @Test fun produitsDerives_withASingleFreeSeat_createsOneFigurine() {
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(5, Kit.film("A", 2, 3)), seatAt(6, Kit.film("B", 2, 3)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("SW", MythicAbility.PRODUITS_DERIVES))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val scene = CombatSequenceBuilder.build(b, events, config).single { it.scene?.ability == MythicAbility.PRODUITS_DERIVES }
        assertEquals(listOf(3), scene.scene!!.spawns.map { it.seat })
        assertEquals(PRODUITS_MILLIS.toLong(), scene.holdMillis)
    }

    @Test fun produitsDerives_withAFullRoom_getsAShortSceneWithoutFigurines() {
        val full = (0..2).map { seatAt(30 + it, Kit.film("F$it", 1, 9)) }
        val before = Kit.state(4, listOf(Kit.room(0, a = full)), handA = listOf(Kit.card(0, myth("SW", MythicAbility.PRODUITS_DERIVES))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.PRODUITS_DERIVES }
        assertTrue(scene.scene!!.spawns.isEmpty())
        // La Guerre des étoiles est le dernier siège de la salle pleine (4e), d'où sort le blister
        assertEquals(3, scene.scene!!.originSeat)
        assertEquals(PRODUITS_FIZZLE_MILLIS.toLong(), scene.holdMillis)
    }

    @Test fun satire_carriesItsScene_andEveryEnemyCardLosesItsAtkWhenTheDonutRollsOverIt() {
        val rooms = listOf(
            Kit.room(0, b = listOf(seatAt(12, Kit.film("Weak", 2, 30)), seatAt(13, Kit.film("Strong", 10, 30)))),
            Kit.room(1, b = listOf(seatAt(14, Kit.film("Far", 7, 30)))),
        )
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("SI", MythicAbility.SATIRE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.SATIRE }
        assertTrue(scene.scene!!.mine)
        assertEquals(SATIRE_MILLIS.toLong(), scene.holdMillis)
        // Toutes les cartes adverses de toutes les salles perdent de l'ATK (au plus celle qu'elles ont), chacune à l'instant où le donut passe dessus
        val weak = scene.rooms[0].theirSlots.filterNotNull().single { it.title == "Weak" }
        val strong = scene.rooms[0].theirSlots.filterNotNull().single { it.title == "Strong" }
        val far = scene.rooms[1].theirSlots.filterNotNull().single { it.title == "Far" }
        for ((card, base) in listOf(weak to 2, strong to 10, far to 7)) {
            val loss = minOf(base, MythicValues.SATIRE_ATK_LOSS)
            assertEquals(-loss, card.boostAtk)
            assertEquals(base, card.atkBefore)
            assertEquals(base - loss, card.atk)
            assertEquals(card.statsDelayMillis, card.boostDelayMillis)
        }
        assertTrue(weak.statsDelayMillis < strong.statsDelayMillis)
        assertTrue(strong.statsDelayMillis < far.statsDelayMillis)
        // Les cartes alliées ne sont pas touchées
        assertTrue(scene.rooms.flatMap { it.mySlots }.filterNotNull().none { it.boostAtk != 0 })
    }

    @Test fun sortieEstivale_effectsFrameCarriesItsSceneAndLastsLonger() {
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, Kit.film("Target", 1, 30)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("DM", MythicAbility.SORTIE_ESTIVALE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val effects = frames[frames.indexOfFirst { it.intro != null } + 1]
        assertEquals(AbilityScene(MythicAbility.SORTIE_ESTIVALE, mine = true), effects.scene)
        assertEquals(ABILITY_SCENE_MILLIS, effects.holdMillis)
        assertTrue(effects.damage > 0)
        // L'annonce et les combats n'ont pas d'animation sur mesure
        assertEquals(1, frames.count { it.scene != null })
    }

    @Test fun vague3d_carriesItsSceneAndBoostsPopOnceTheWaveReachesEachRoom() {
        val rooms = listOf(
            Kit.room(0, a = listOf(seatAt(1, Kit.film("Left", 2, 5)))),
            Kit.room(1, a = listOf(seatAt(2, Kit.film("Right", 2, 5)))),
        )
        val before = Kit.state(3, rooms, handA = listOf(Kit.card(0, myth("V3", MythicAbility.VAGUE_3D))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val effects = frames[frames.indexOfFirst { it.intro != null } + 1]
        assertEquals(AbilityScene(MythicAbility.VAGUE_3D, mine = true), effects.scene)
        assertEquals(ABILITY_SCENE_MILLIS, effects.holdMillis)
        val delays = effects.rooms.flatMap { it.mySlots }.filterNotNull().filter { it.boostAtk > 0 }.map { it.boostDelayMillis }
        // La vague va de la gauche vers la droite : la salle 0 est touchée avant la salle 1
        assertTrue(delays.size >= 2)
        assertEquals(delays.sorted(), delays)
        assertTrue(delays.first() < delays.last())
        // Chaque carte montre son ATK d'avant jusqu'à l'arrivée de la vague, et la stèle de sa salle aussi
        val boosted = effects.rooms[0].mySlots.filterNotNull().filter { it.boostAtk > 0 }
        val left = boosted.first { it.title == "Left" }
        assertEquals(left.atk - 5, left.atkBefore)
        assertEquals(left.boostDelayMillis, left.statsDelayMillis)
        val totals = effects.rooms[0].totalsBefore!!
        assertEquals(effects.rooms[0].myAtk - 5 * boosted.size, totals.myAtk)
        assertEquals(left.statsDelayMillis, totals.delayMillis)
    }

    @Test fun sortieEstivale_cardsAndRoomTotalsKeepTheirOldPvUntilTheWaveHits() {
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, Kit.film("Target", 1, 30)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("DM", MythicAbility.SORTIE_ESTIVALE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val effects = frames[frames.indexOfFirst { it.intro != null } + 1]
        val target = effects.rooms[0].theirSlots.filterNotNull().single()
        assertTrue(target.hitAmount > 0)
        assertEquals(target.pv + target.hitAmount, target.pvBefore)
        assertEquals(effects.rooms[0].theirPv + target.hitAmount, effects.rooms[0].totalsBefore!!.theirPv)
    }

    @Test fun tempsFige_replacesTheRoomIntroWithTheFreezeScene_andFreezesEveryCardOfThatRoom() {
        val rooms = listOf(
            Kit.room(0, b = listOf(seatAt(12, Kit.film("Far", 1, 30)))),
            Kit.room(1, b = listOf(seatAt(13, Kit.film("Near", 1, 30)))),
        )
        val before = Kit.state(3, rooms, handA = listOf(Kit.card(0, myth("MX", MythicAbility.TEMPS_FIGE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 1))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val scene = frames.single { it.scene?.ability == MythicAbility.TEMPS_FIGE }
        assertEquals(AbilityScene(MythicAbility.TEMPS_FIGE, mine = true, room = 1, roomCount = before.rooms.size), scene.scene)
        assertEquals(1, scene.focusRoom)
        assertEquals(FREEZE_SCENE_MILLIS, scene.holdMillis)
        // Toutes les cartes de la salle figée (les deux camps) portent le verre ; celles des autres salles non
        assertTrue(scene.rooms[1].mySlots.filterNotNull().all { it.frozen })
        assertTrue(scene.rooms[1].theirSlots.filterNotNull().all { it.frozen })
        assertTrue(scene.rooms[0].theirSlots.filterNotNull().none { it.frozen })
        // La salle figée n'a pas d'autre image d'introduction : l'animation la remplace
        assertEquals(1, frames.count { it.focusRoom == 1 && it.attack == com.saturne.cut.ui.components.battle.board.RoomAttack.NONE })
    }

    @Test fun porteFermee_chainsTheRoomOnTheRevealTurn_andKeepsThemForTheRestOfTheTurn() {
        val rooms = listOf(Kit.room(0), Kit.room(1, b = listOf(seatAt(12, Kit.film("Target", 1, 30)))))
        val before = Kit.state(3, rooms, handA = listOf(Kit.card(0, myth("PS", MythicAbility.PORTE_FERMEE))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 1))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val sceneIndex = frames.indexOfFirst { it.scene?.ability == MythicAbility.PORTE_FERMEE }
        assertTrue(sceneIndex >= 0)
        val scene = frames[sceneIndex]
        assertEquals(AbilityScene(MythicAbility.PORTE_FERMEE, mine = true, room = 1, roomCount = before.rooms.size), scene.scene)
        assertEquals(CHAINS_SCENE_MILLIS, scene.holdMillis)
        // La fermeture se joue dans la salle de la Psychose, pas dans les autres
        assertTrue(scene.rooms[1].chained && scene.rooms[1].chainsClosing)
        assertFalse(scene.rooms[0].chained)
        // Les images suivantes montrent les chaînes en place, sans rejouer la fermeture
        val later = frames.drop(sceneIndex + 1)
        assertTrue(later.isNotEmpty())
        assertTrue(later.all { it.rooms[1].chained && !it.rooms[1].chainsClosing })
        // Avant la révélation d'une Psychose, rien n'est enchaîné
        assertTrue(frames.take(sceneIndex).none { f -> f.rooms.any { it.chained } })
    }

    @Test fun chainedRoom_isShownForEitherCampWhosePsychoseIsInPlay() {
        val psy = myth("PS", MythicAbility.PORTE_FERMEE)
        val rooms = listOf(
            Kit.room(0, b = listOf(seatAt(12, psy, placedTurn = 2))),
            Kit.room(1, a = listOf(seatAt(1, psy, placedTurn = 2))),
            Kit.room(2),
        )
        val ui = toUiState(Kit.state(3, rooms), TurnPlan.EMPTY, config, emptyList())
        // La Psychose adverse ferme la salle 1, la vôtre ferme la salle 2, et chacune ferme aussi les deux camps
        assertTrue(ui.rooms[0].locked && ui.rooms[0].chained)
        assertTrue(ui.rooms[1].locked && ui.rooms[1].chained)
        assertFalse(ui.rooms[2].chained)
    }

    @Test fun actOne_alsoShowsAbilityFrames() {
        val before = Kit.state(2, handA = listOf(Kit.card(0, myth("RJ", MythicAbility.RECETTE_DU_JOUR))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 1))
        val frames = CombatSequenceBuilder.build(b, events, config)
        // Révélation, puis présentation de la mythique : l'énergie ne change rien au plateau, pas d'image d'effets
        assertEquals(2, frames.size)
        assertEquals(MythicAbility.RECETTE_DU_JOUR.text, frames.last().intro!!.effect)
    }

    @Test fun statBonuses_becomeFloatingNumbersAfterTheIntro() {
        val rooms = listOf(
            Kit.room(0, a = listOf(seatAt(1, Kit.film("Ally", 2, 5)))),
            Kit.room(1, a = listOf(seatAt(2, Kit.film("Other", 2, 5)))),
        )
        val before = Kit.state(3, rooms, handA = listOf(Kit.card(0, myth("V3", MythicAbility.VAGUE_3D))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        val announce = frames.indexOfFirst { it.intro != null }
        // Chaque film allié du plateau voit son +5 ATK flotter
        val effects = frames[announce + 1]
        assertEquals(5, effects.rooms[1].mySlots[0]!!.boostAtk)
        assertEquals(5, effects.rooms[0].mySlots[0]!!.boostAtk)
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
        val cfg = com.saturne.cut.domain.battle.catalog.RealBattleConfig.WITH_ROOMS
        val ai = com.saturne.cut.domain.battle.ai.GreedyAi()
        fun seats(s: BattleState) = s.rooms.map { r ->
            listOf(r.seatsA, r.seatsB).map { l -> l.map { listOf(it.card.instanceId, it.damage, it.flopped, it.atkMod, it.pvMod) } }
        }
        val decks = com.saturne.cut.domain.battle.catalog.MythicTestDecks.all
        for (a in decks) for (b in decks) for (seed in 1L..3L) {
            var state = BattleTurnRunner.start(a.cards, b.cards, cfg, seed).state
            val rnd = kotlin.random.Random(seed)
            while (state.phase == TurnPhase.PLANNING) {
                val planA = ai.plan(com.saturne.cut.domain.battle.ai.PlayerView.of(state, Side.A, cfg), rnd)
                val done = BattleTurnRunner.resolve(state, planA, ai, rnd, cfg) as BattleTurnRunner.TurnOutcome.Done
                assertEquals("${a.id}/${b.id} graine $seed tour ${state.turn}", seats(done.beforeTurnStart), seats(CombatSequenceBuilder.apply(state, done.events)))
                CombatSequenceBuilder.build(state, done.events, cfg)
                state = done.state
            }
        }
    }

    // --- Première apparition d'une mythique ----------------------------------------------------

    private fun introsOf(before: BattleState, planA: TurnPlan, planB: TurnPlan = TurnPlan.EMPTY): List<CombatFrame> {
        val (b, events) = run(before, planA, planB)
        return CombatSequenceBuilder.build(b, events, config).filter { it.intro != null }
    }

    @Test fun passiveMythic_isIntroducedToo_withItsMythTitle() {
        val def = myth("MX", MythicAbility.SANS_TRUCAGE).copy(mythicTitle = "Le Vrai Plan-Séquence")
        val frames = introsOf(Kit.state(2, handA = listOf(Kit.card(0, def)), energyA = 6), Kit.plan(0 to 0))
        assertEquals("Le Vrai Plan-Séquence", frames.single().intro!!.mythTitle)
        assertEquals(MythicAbility.SANS_TRUCAGE.text, frames.single().intro!!.effect)
    }

    @Test fun mythicAlreadyOnTheBoard_isNeverIntroducedAgain() {
        val rooms = listOf(Kit.room(0, a = listOf(seatAt(1, myth("MX", MythicAbility.SANS_TRUCAGE), placedTurn = 2))))
        assertTrue(introsOf(Kit.state(3, rooms), TurnPlan.EMPTY).isEmpty())
    }

    @Test fun bothCamps_areIntroducedOneAfterTheOther_withTheirSide() {
        val before = Kit.state(
            2, handA = listOf(Kit.card(0, myth("Mine", MythicAbility.SANS_TRUCAGE))),
            handB = listOf(Kit.card(10, myth("Theirs", MythicAbility.FLOP_CULTE))), energyA = 6, energyB = 6,
        )
        val frames = introsOf(before, Kit.plan(0 to 0), Kit.plan(10 to 0))
        assertEquals(2, frames.size)
        assertEquals(setOf("Mine" to true, "Theirs" to false), frames.map { it.intro!!.card.title to it.intro!!.mine }.toSet())
    }

    @Test fun opponentCassette_isIntroducedOnlyWhenItIsUnveiled() {
        val cassette = myth("BW", MythicAbility.CASSETTE_RETROUVEE, cost = 4)
        assertTrue(introsOf(Kit.state(3, handB = listOf(Kit.card(10, cassette)), energyB = 6), TurnPlan.EMPTY, Kit.plan(10 to 0)).isEmpty())
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(10, cassette, placedTurn = 3))))
        assertTrue(introsOf(Kit.state(4, rooms), TurnPlan.EMPTY).isEmpty())
        val unveiled = introsOf(Kit.state(5, rooms), TurnPlan.EMPTY).single()
        assertEquals("BW", unveiled.intro!!.card.title)
        assertFalse(unveiled.intro!!.card.hidden)
    }

    /** Réglage « réduire les animations » : plus de déroulé, mais la mythique est présentée et attend toujours le toucher. */
    @Test fun reducedMotion_keepsOnlyTheMythicIntros_whichStillWaitForTheTap() {
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, Kit.film("Target", 1, 30)))))
        val before = Kit.state(4, rooms, handA = listOf(Kit.card(0, myth("DM", MythicAbility.SORTIE_ESTIVALE))), energyA = 6)
        val sink = ListSink()
        val resolved = Kit.resolved(BattleEngine.resolveTurn(before, Kit.plan(0 to 0), TurnPlan.EMPTY, config, sink))
        val after = BattleEngine.beginTurn(resolved, config, sink)
        val done = BattleTurnRunner.TurnOutcome.Done(before, after, emptyList(), sink.events, emptyMap(), resolved)
        val reduced = BattleTurnPresenter.prepare(done, config, motion = false).frames
        assertNotNull(reduced.single().intro)
        // Animations coupées en plein déroulé : seules les présentations restantes sont gardées, puis un toucher termine le tour
        val vm = BattleViewModel()
        vm.applyPrepared(BattleTurnPresenter.prepare(done, config, motion = true))
        vm.setMotionEnabled(false)
        assertEquals(1, vm.uiState.value.combat!!.count)
        assertNotNull(vm.uiState.value.combat!!.intro)
        vm.onCombatAdvance()
        assertNull(vm.uiState.value.combat)
    }

    @Test fun mythicEffectText_highlightsStatValuesWithoutChangingTheText() {
        val text = "À la révélation, choisissez +50 ATK ou +50 PV."
        val shown = mythicEffectText(text)
        assertEquals(text, shown.text)
        assertEquals(listOf("+50 ATK", "+50 PV"), shown.spanStyles.map { text.substring(it.start, it.end) })
    }

    // --- Salles fermées, cartes cachées --------------------------------------------------------

    @Test fun lockedRoom_isFlaggedWhoeverOwnsThePsychose() {
        val psy = myth("P", MythicAbility.PORTE_FERMEE)
        val rooms = listOf(Kit.room(0, b = listOf(seatAt(12, psy, placedTurn = 2))), Kit.room(1, a = listOf(seatAt(1, psy, placedTurn = 2))))
        val ui = toUiState(Kit.state(3, rooms), TurnPlan.EMPTY, config, emptyList())
        assertTrue(ui.rooms[0].locked)
        assertTrue(ui.rooms[1].locked)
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

    @Test fun premiersMots_getsItsScene_withTheMostExpensiveCardOfTheOpponentHand() {
        val handB = listOf(Kit.card(12, Kit.film("Cheap", 1, 1, cost = 2)), Kit.card(13, Kit.film("Costly", 1, 1, cost = 5)))
        val before = Kit.state(4, listOf(Kit.room(0)), handA = listOf(Kit.card(0, myth("CJ", MythicAbility.PREMIERS_MOTS, cost = 2))), handB = handB, energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val frames = CombatSequenceBuilder.build(b, events, config)
        // Aucun changement de plateau, mais la scène est jouée quand même : l'annonce, puis la carte qui sort de la main adverse
        val scene = frames.single { it.scene?.ability == MythicAbility.PREMIERS_MOTS }
        assertEquals("Costly", scene.scene!!.seen!!.title)
        assertTrue(scene.scene!!.mine)
        // La carte sort de sa place dans la main adverse : 2e carte sur 2
        assertEquals(1, scene.scene!!.handIndex)
        assertEquals(2, scene.scene!!.handSize)
        assertEquals(PREMIERS_MOTS_MILLIS.toLong(), scene.holdMillis)
        assertTrue(frames.indexOf(frames.single { it.intro != null }) < frames.indexOf(scene))
    }

    @Test fun premiersMots_sceneStaysOnScreen_forTwoSeconds() {
        assertEquals(4000, PREMIERS_MOTS_HOLD_MS)
        val inMs = PREMIERS_MOTS_IN_MS.toFloat()
        val outMs = inMs + PREMIERS_MOTS_HOLD_MS
        // Dans la main au début et à la fin, révélée à pleine taille pendant toute la lecture, aller et retour symétriques
        assertEquals(0f, premiersMotsReveal(0f), 0.001f)
        assertEquals(1f, premiersMotsReveal(inMs), 0.001f)
        assertEquals(1f, premiersMotsReveal(inMs + PREMIERS_MOTS_HOLD_MS / 2f), 0.001f)
        assertEquals(1f, premiersMotsReveal(outMs), 0.001f)
        assertEquals(0f, premiersMotsReveal(PREMIERS_MOTS_MILLIS.toFloat()), 0.001f)
        assertEquals(premiersMotsReveal(inMs / 3f), premiersMotsReveal(PREMIERS_MOTS_MILLIS - inMs / 3f), 0.001f)
    }

    @Test fun premiersMots_revealingAMythicCard_carriesItsAbilityNameAndPower() {
        val handB = listOf(Kit.card(12, Kit.film("Cheap", 1, 1, cost = 2)), Kit.card(13, myth("Costly", MythicAbility.TRUCAGE, cost = 5)))
        val before = Kit.state(4, listOf(Kit.room(0)), handA = listOf(Kit.card(0, myth("CJ", MythicAbility.PREMIERS_MOTS, cost = 2))), handB = handB, energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val scene = CombatSequenceBuilder.build(b, events, config).single { it.scene?.ability == MythicAbility.PREMIERS_MOTS }.scene!!
        // La carte la plus chère est mythique : son nom de capacité et son pouvoir sont montrés
        assertEquals(MythicAbility.TRUCAGE.label, scene.mythic!!.abilityName)
        assertEquals(MythicAbility.TRUCAGE.text, scene.mythic!!.abilityText)
    }

    @Test fun premiersMots_revealingANormalCard_hasNoMythicCaption() {
        val handB = listOf(Kit.card(12, Kit.film("Cheap", 1, 1, cost = 2)), Kit.card(13, Kit.film("Costly", 1, 1, cost = 5)))
        val before = Kit.state(4, listOf(Kit.room(0)), handA = listOf(Kit.card(0, myth("CJ", MythicAbility.PREMIERS_MOTS, cost = 2))), handB = handB, energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        val scene = CombatSequenceBuilder.build(b, events, config).single { it.scene?.ability == MythicAbility.PREMIERS_MOTS }.scene!!
        assertNull(scene.mythic)
    }

    @Test fun premiersMots_breath_isExactlyOneWhenTravellingAndMovesWhileHolding() {
        val inMs = PREMIERS_MOTS_IN_MS.toFloat()
        // Aucun saut : 1 dans la main, pendant le trajet, à l'arrivée et au départ du maintien
        assertEquals(1f, premiersMotsBreath(0f), 0f)
        assertEquals(1f, premiersMotsBreath(inMs), 0.0001f)
        assertEquals(1f, premiersMotsBreath(inMs + PREMIERS_MOTS_HOLD_MS), 0.0001f)
        assertEquals(1f, premiersMotsBreath(PREMIERS_MOTS_MILLIS.toFloat()), 0f)
        // Pendant le maintien, la carte respire : légèrement plus grande, puis légèrement plus petite
        assertTrue(premiersMotsBreath(inMs + PREMIERS_MOTS_HOLD_MS / 4f) > 1f)
        assertTrue(premiersMotsBreath(inMs + PREMIERS_MOTS_HOLD_MS * 3f / 4f) < 1f)
        assertTrue(premiersMotsBreath(inMs + PREMIERS_MOTS_HOLD_MS / 4f) < 1.05f)
    }

    @Test fun handCardSpot_centerFollowsTheBottomPivotOfTheFan() {
        val bounds = androidx.compose.ui.geometry.Rect(100f, 200f, 188f, 326f)
        // Sans inclinaison : le centre est celui du cadre
        assertEquals(bounds.center.x, com.saturne.cut.ui.components.battle.board.HandCardSpot(bounds, 0f).center.x, 0.001f)
        assertEquals(bounds.center.y, com.saturne.cut.ui.components.battle.board.HandCardSpot(bounds, 0f).center.y, 0.001f)
        // Inclinée vers la droite autour du bord bas : le centre passe à droite et descend un peu
        val tilted = com.saturne.cut.ui.components.battle.board.HandCardSpot(bounds, 10f).center
        assertTrue(tilted.x > bounds.center.x)
        assertTrue(tilted.y > bounds.center.y)
        // Le bas de la carte (le pivot) ne bouge pas : distance du centre au pivot = demi-hauteur
        val pivotX = bounds.center.x
        val pivotY = bounds.bottom
        assertEquals(bounds.height / 2f, kotlin.math.hypot(tilted.x - pivotX, tilted.y - pivotY), 0.01f)
    }

    @Test fun premiersMots_ofTheOpponent_showsOurOwnCardLeavingOurHand() {
        val handB = listOf(Kit.card(21, myth("CJ", MythicAbility.PREMIERS_MOTS, cost = 2)))
        val handA = listOf(Kit.card(1, Kit.film("Cheap", 1, 1, cost = 1)), Kit.card(2, Kit.film("Mine", 1, 1, cost = 5)), Kit.card(3, Kit.film("Other", 1, 1, cost = 3)))
        val before = Kit.state(4, listOf(Kit.room(0)), handA = handA, handB = handB, energyB = 6)
        val (b, events) = run(before, TurnPlan.EMPTY, Kit.plan(21 to 0))
        val scene = CombatSequenceBuilder.build(b, events, config).single { it.scene?.ability == MythicAbility.PREMIERS_MOTS }.scene!!
        // C'est notre carte (que nous connaissons) qui sort de notre main, à sa place : 2e carte sur 3
        assertFalse(scene.mine)
        assertEquals("Mine", scene.seen!!.title)
        assertEquals(1, scene.handIndex)
        assertEquals(3, scene.handSize)
    }

    @Test fun premiersMots_handRank_ignoresCardsPlacedThisTurn() {
        val handB = listOf(Kit.card(11, Kit.film("Played", 1, 1, cost = 1)), Kit.card(12, Kit.film("Costly", 1, 1, cost = 5)))
        val before = Kit.state(4, listOf(Kit.room(0)), handA = listOf(Kit.card(0, myth("CJ", MythicAbility.PREMIERS_MOTS, cost = 2))), handB = handB, energyA = 6, energyB = 6)
        val (b, events) = run(before, Kit.plan(0 to 0), Kit.plan(11 to 0))
        val scene = CombatSequenceBuilder.build(b, events, config).single { it.scene?.ability == MythicAbility.PREMIERS_MOTS }.scene!!
        // La carte posée par l'adversaire n'est plus dans sa main : il reste une seule carte, c'est la vue
        assertEquals(0, scene.handIndex)
        assertEquals(1, scene.handSize)
    }

    @Test fun handCardX_spreadsTheHandAroundTheCenter() {
        assertEquals(0.5f, handCardX(0, 1), 0.001f)
        assertEquals(0.5f, handCardX(1, 3), 0.001f)
        assertTrue(handCardX(0, 3) < 0.5f && handCardX(2, 3) > 0.5f)
        assertEquals(1f, handCardX(0, 5) + handCardX(4, 5), 0.001f)
    }

    @Test fun premiersMots_withAnEmptyOpponentHand_hasNoScene() {
        val before = Kit.state(4, listOf(Kit.room(0)), handA = listOf(Kit.card(0, myth("CJ", MythicAbility.PREMIERS_MOTS, cost = 2))), energyA = 6)
        val (b, events) = run(before, Kit.plan(0 to 0))
        assertTrue(CombatSequenceBuilder.build(b, events, config).none { it.scene?.ability == MythicAbility.PREMIERS_MOTS })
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
        // Salles sans effet : une salle tirée au hasard peut refuser la pose ou changer la main
        val vm = BattleViewModel(baseConfig = com.saturne.cut.domain.battle.model.BattleConfig(), decks = listOf(bandersnatchDeck(), RealDecks.all.first()))
        vm.onTurnAnnounced()
        while (vm.uiState.value.combat?.roomEffect == true) vm.onCombatAdvance()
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

    // --- Animation de Choisis ton histoire ------------------------------------------------------

    private fun bandersnatchScene(plan: TurnPlan): CombatFrame {
        val before = Kit.state(4, handA = listOf(Kit.card(0, myth("BM", MythicAbility.CHOISIS_TON_HISTOIRE, atk = 10, pv = 8, cost = 4))), energyA = 6)
        val (b, events) = run(before, plan)
        return CombatSequenceBuilder.build(b, events, config).single { it.scene?.ability == MythicAbility.CHOISIS_TON_HISTOIRE }
    }

    @Test fun bandersnatch_withoutAnswer_playsThePvPath() {
        val frame = bandersnatchScene(Kit.plan(0 to 0))
        val s = frame.scene!!
        assertEquals(StatChoice.PV, s.choice)
        assertTrue(s.mine)
        assertEquals(0, s.room)
        assertEquals(0, s.originSeat)
        assertEquals(BANDERSNATCH_MILLIS.toLong(), frame.holdMillis)
    }

    @Test fun bandersnatch_withTheAtkChoice_playsTheAtkPath_andDelaysTheBonusUntilTheLanding() {
        val frame = bandersnatchScene(TurnPlan(listOf(PlaceCard(0, 0)), mapOf(0 to StatChoice.ATK)))
        assertEquals(StatChoice.ATK, frame.scene!!.choice)
        val card = frame.rooms[0].mySlots.filterNotNull().single()
        assertEquals(MythicValues.BANDERSNATCH_BONUS, card.boostAtk)
        assertEquals(0, card.boostPv)
        assertEquals(BANDERSNATCH_LAND_MS, card.boostDelayMillis)
        assertEquals(10, card.atkBefore)
    }

    @Test fun bandersnatchChoice_readsTheGainThatWasMade() {
        assertEquals(StatChoice.ATK, CombatSequenceBuilder.bandersnatchChoice(CardBoost(8, 0)))
        assertEquals(StatChoice.PV, CombatSequenceBuilder.bandersnatchChoice(CardBoost(0, 8)))
        assertNull(CombatSequenceBuilder.bandersnatchChoice(CardBoost(0, 0)))
        assertNull(CombatSequenceBuilder.bandersnatchChoice(null))
    }
}

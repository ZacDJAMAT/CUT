package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le récapitulatif ne fait que mettre en phrases les événements du moteur (CineClap/04-design/direction-et-ux.md : lisibilité). */
class TurnRecapBuilderTest {
    private val config = BattleConfig()
    private val names = mapOf(1 to "Inception", 2 to "Nolan", 12 to "Alien", 13 to "Heat")
    private val labels = listOf("IMAX", "Drive-in", "Salle mystère")
    private val standings = listOf(RoomStanding(9, 6), RoomStanding(4, 4), RoomStanding(0, 5))

    private fun build(turn: Int, events: List<BattleEvent>, nm: Map<Int, String> = names) =
        TurnRecapBuilder.build(turn, events, nm, labels, standings, config)

    @Test
    fun lesLignesSuiventLOrdreDesEvenementsDeLaSalle() {
        val r = build(
            4,
            listOf(
                CardPlaced(Side.A, 1, 0, 0), CardPlaced(Side.B, 12, 0, 0), CardsRevealed(4),
                DamageDealt(0, Side.A, 12, 3, 0), DamageDealt(0, Side.B, 1, 2, 0), CardFlopped(Side.B, 12, 0),
            ),
        )
        val kinds = r.rooms[0].lines.map { it.kind }
        assertEquals(
            listOf(RecapKind.YOUR_PLAY, RecapKind.OPPONENT_PLAY, RecapKind.DAMAGE_DEALT, RecapKind.DAMAGE_TAKEN, RecapKind.FLOP),
            kinds,
        )
        assertTrue(r.rooms[0].lines[1].text, r.rooms[0].lines[1].text.contains("Alien"))
        assertEquals(4, r.turn)
        assertTrue(r.title, r.title.contains("Tour 4"))
    }

    @Test
    fun poseAdverse_estDansLaBonneSalle() {
        val r = build(2, listOf(CardPlaced(Side.B, 13, 2, 0)))
        assertTrue(r.rooms[2].lines.any { it.kind == RecapKind.OPPONENT_PLAY && it.text.contains("Heat") })
        assertFalse(r.rooms[0].lines.any { it.kind == RecapKind.OPPONENT_PLAY })
    }

    @Test
    fun flop_dansLesDeuxCamps_ditQueLaCarteGardeSaPlace() {
        val r = build(4, listOf(CardFlopped(Side.A, 1, 0), CardFlopped(Side.B, 12, 0)))
        val flops = r.rooms[0].lines.filter { it.kind == RecapKind.FLOP }
        assertEquals(2, flops.size)
        assertTrue(flops[0].text, flops[0].text.contains("Inception") && flops[0].text.contains("FLOP"))
        assertTrue(flops[1].text, flops[1].text.contains("Alien") && flops[1].text.contains("FLOP"))
        assertTrue(flops[0].text, flops[0].text.contains("ne compte plus"))
    }

    @Test
    fun driveIn_aucunCombatDansCetteSalle() {
        val r = build(4, listOf(CombatSkipped(1, CombatSkipReason.DRIVE_IN)))
        val line = r.rooms[1].lines.single { it.kind == RecapKind.NO_COMBAT }
        assertTrue(line.text, line.text.contains("Drive-in") && line.text.contains("aucun combat"))
        assertNull(r.intro)
    }

    @Test
    fun acteUn_phraseClaireSansCombat_etPasDeLigneParSalle() {
        val events = (0..2).map { CombatSkipped(it, CombatSkipReason.ACT_ONE) }
        val r = build(1, events)
        val intro = r.intro
        assertNotNull(intro)
        assertTrue(intro, intro!!.contains("pas de combat avant le tour 3"))
        assertTrue(r.rooms.all { room -> room.lines.none { it.kind == RecapKind.NO_COMBAT } })
    }

    @Test
    fun acteUn_phraseUtiliseLeTourDeLaConfiguration() {
        val cfg = BattleConfig(combatStartTurn = 4)
        val r = TurnRecapBuilder.build(1, listOf(CombatSkipped(0, CombatSkipReason.ACT_ONE)), names, labels, standings, cfg)
        assertTrue(r.intro.orEmpty().contains("pas de combat avant le tour 4"))
    }

    @Test
    fun nomInconnu_nAffichePasUnIdentifiantBrut() {
        val r = build(2, listOf(CardPlaced(Side.B, 12, 0, 0)), nm = emptyMap())
        val text = r.rooms[0].lines.single().text
        assertFalse(text, text.contains("12"))
        assertTrue(text, text.contains("une carte"))
    }

    @Test
    fun degats_aucunSurplusAffichePuisPerdus() {
        val r = build(4, listOf(DamageDealt(0, Side.A, 12, 2, 3)))
        val text = r.rooms[0].lines.single().text
        assertTrue(text, text.contains("2") && text.contains("Alien") && text.contains("3"))
        assertNotNull(r.rooms[0].damageSummary)
        assertTrue(r.rooms[0].damageSummary.orEmpty().contains("infligés 2"))
    }

    @Test
    fun salleSansEvenement_n_aPasDeDetail_maisGardeSaLigneDeBilan() {
        val r = build(2, listOf(CardPlaced(Side.A, 1, 0, 0)))
        assertTrue(r.rooms[0].hasEvents)
        assertFalse(r.rooms[1].hasEvents)
        assertTrue(r.rooms[1].lines.isEmpty())
        assertTrue(r.rooms[1].bilan.startsWith("Salle 2 :"))
    }

    @Test
    fun uneLigneDeBilanParSalle() {
        val r = build(3, emptyList())
        assertEquals("Salle 1 : vous menez 9 PV à 6", r.rooms[0].bilan)
        assertEquals("Salle 2 : égalité 4 PV partout", r.rooms[1].bilan)
        assertEquals("Salle 3 : l'adversaire mène 5 PV à 0", r.rooms[2].bilan)
    }

    // regles-combat.md section 7 : la capture n'a lieu qu'à la fin du tour 6.
    @Test
    fun captureNonRacontee_avantLeDernierTour() {
        val early = build(4, listOf(RoomCaptured(0, Side.A, 9, 6, 0, 0)))
        assertTrue(early.rooms.none { r -> r.lines.any { it.kind == RecapKind.CAPTURE } })
        val last = build(6, listOf(RoomCaptured(0, Side.A, 9, 6, 0, 0)))
        assertTrue(last.rooms[0].lines.any { it.kind == RecapKind.CAPTURE })
    }

    @Test
    fun moteurReel_neProduitAucuneCapture_avantLeTour6() {
        val cfg = com.saturne.cut.domain.battle.fixtures.RealBattleConfig.WITH_ROOMS
        val started = BattleTurnRunner.start(
            com.saturne.cut.domain.battle.fixtures.RealDecks.PALIER_1, com.saturne.cut.domain.battle.fixtures.RealDecks.FULL_CURVE, cfg, 11,
        )
        var state = started.state
        val rnd = kotlin.random.Random(3)
        val ai = com.saturne.cut.domain.battle.ai.GreedyAi()
        var turnsPlayed = 0
        while (state.outcome == null) {
            val r = BattleTurnRunner.resolve(state, TurnPlan.EMPTY, ai, rnd, cfg) as BattleTurnRunner.TurnOutcome.Done
            val turn = r.before.turn
            assertEquals("tour $turn", turn == cfg.turns, r.events.any { it is RoomCaptured })
            state = r.state
            turnsPlayed++
        }
        assertEquals(cfg.turns, turnsPlayed)
    }

    @Test
    fun bilanDesSalles_dit_quiMene() {
        val r = build(3, emptyList())
        assertTrue(r.rooms[0].standing, r.rooms[0].standing.contains("Vous menez") && r.rooms[0].standing.contains("9"))
        assertTrue(r.rooms[1].standing, r.rooms[1].standing.contains("Égalité"))
        assertTrue(r.rooms[2].standing, r.rooms[2].standing.contains("L'adversaire mène"))
    }

    @Test
    fun salleRevelee_apresLeDebutDuTourSuivant_vaDansLePiedDePage() {
        val r = build(2, listOf(CardPlaced(Side.A, 1, 0, 0), TurnStarted(3), RoomRevealed(2, RoomEffect.IMAX)))
        assertEquals(1, r.footer.size)
        assertTrue(r.footer[0], r.footer[0].contains("salle 3") && r.footer[0].contains("IMAX") && r.footer[0].contains("tour 3"))
        assertEquals(1, r.rooms[0].lines.size)   // la révélation n'est pas rangée dans une salle
    }

    @Test
    fun dernierTour_captureParSalle() {
        val r = build(
            6,
            listOf(
                RoomCaptured(0, Side.A, 9, 6, 0, 0), RoomCaptured(1, null, 4, 4, 0, 0), RoomCaptured(2, Side.B, 0, 5, 0, 0),
                GameEnded(GameOutcome.Win(Side.B, RoomCaptures(listOf(Side.A, null, Side.B), 13, 15))),
            ),
        )
        val caps = r.rooms.map { room -> room.lines.single { it.kind == RecapKind.CAPTURE }.text }
        assertTrue(caps[0], caps[0].contains("vous"))
        assertTrue(caps[1], caps[1].contains("personne"))
        assertTrue(caps[2], caps[2].contains("adversaire"))
    }
}

package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.CardStatus
import com.saturne.cut.ui.components.battle.RoomArt
import com.saturne.cut.ui.components.battle.RoomLead
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.TurnAct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le mapper ne contient aucune règle : il traduit un [BattleState] en état d'affichage (valeurs du moteur). */
class BattleUiMapperTest {
    private val config = BattleConfig()

    private fun film(id: String, atk: Int, pv: Int, cost: Int = 1, kind: CardKind = CardKind.MOVIE, rarity: CardRarity = CardRarity.COMMON) =
        FilmDef(id, id, rarity, cost, kind, atk, pv)

    private fun actor(id: String, bonus: Int, cost: Int = 1, vararg links: String) =
        PersonDef(id, id, CardRarity.COMMON, cost, CardKind.ACTOR, bonus, links.toSet())

    private fun director(id: String, bonus: Int, vararg links: String) =
        PersonDef(id, id, CardRarity.COMMON, 1, CardKind.DIRECTOR, bonus, links.toSet())

    private fun seat(i: Int, d: CardDef, damage: Int = 0, flopped: Boolean = false) = SeatedCard(CardInstance(i, d), damage, flopped)

    private fun room(i: Int, a: List<SeatedCard> = emptyList(), b: List<SeatedCard> = emptyList(), effect: RoomEffect = RoomEffect.NEUTRAL, revealed: Boolean = true) =
        RoomState(i, effect, revealed, a, b)

    private fun state(
        turn: Int = 3, energy: Int = 3, hand: List<CardInstance> = emptyList(),
        rooms: List<RoomState> = listOf(room(0), room(1), room(2)), outcome: GameOutcome? = null,
    ) = BattleState(
        turn, if (outcome == null) TurnPhase.PLANNING else TurnPhase.FINISHED,
        PlayerState(emptyList(), hand, energy), PlayerState(emptyList(), emptyList(), energy), rooms, outcome,
    )

    private fun ui(s: BattleState, plan: TurnPlan = TurnPlan.EMPTY, selected: Int? = null) = toUiState(s, plan, config, emptyList(), selected)
    private fun one(r: RoomState, turn: Int = 3) = ui(state(turn = turn, rooms = listOf(r, room(1), room(2)))).rooms[0]

    // --- Totaux et cartes ------------------------------------------------------------------

    @Test
    fun totauxPvEtAtkParCamp_tiennentCompteDesDegatsEtDesFlops() {
        val mine = listOf(seat(0, film("a", 2, 5), damage = 1), seat(1, film("b", 3, 4), flopped = true))
        val theirs = listOf(seat(12, film("c", 4, 6)), seat(13, film("d", 1, 2)))
        val r = one(room(0, mine, theirs))
        assertEquals(2, r.myAtk); assertEquals(4, r.myPv)       // flop exclu, dégâts retranchés
        assertEquals(5, r.theirAtk); assertEquals(8, r.theirPv)
    }

    @Test
    fun carteBlessee_afficheSesPvRestantsSurSonMax_etSesDegats() {
        val c = one(room(0, listOf(seat(0, film("a", 2, 5), damage = 2)))).mySlots[0]!!
        assertEquals(3, c.pv); assertEquals(5, c.pvMax); assertEquals(2, c.damage)
        assertEquals(CardStatus.ALIVE, c.status)
    }

    @Test
    fun carteFlop_resteVisible_enSiegeGache_aZero() {
        val c = one(room(0, listOf(seat(0, film("a", 2, 5), damage = 5, flopped = true)))).mySlots[0]!!
        assertEquals(CardStatus.FLOP, c.status)
        assertEquals(0, c.pv); assertEquals(0, c.atk)
        assertEquals(5, c.pvMax)
    }

    @Test
    fun typeSerie_etRareteSontConserves() {
        val c = one(room(0, listOf(seat(0, film("s", 1, 1, kind = CardKind.SERIES, rarity = CardRarity.EPIC))))).mySlots[0]!!
        assertEquals(CardKind.SERIES, c.kind)
        assertEquals(CardRarity.EPIC, c.rarity)
    }

    @Test
    fun siegesDeQuatrePlaces_lesVidesSontNuls() {
        val r = one(room(0, listOf(seat(0, film("a", 1, 1)))))
        assertEquals(4, r.mySlots.size)
        assertEquals(1, r.mySlots.count { it != null })
        assertEquals(4, r.theirSlots.size)
        assertTrue(r.theirSlots.all { it == null })
        assertFalse(r.isMyZoneFull)
    }

    @Test
    fun uneActriceAjouteSonBonusAuxAtkDeLaSalle_etSaCarteMontreLeBonus() {
        val mine = listOf(seat(0, film("a", 2, 5)), seat(1, actor("p", 2)))
        val r = one(room(0, mine))
        assertEquals(4, r.myAtk)
        val p = r.mySlots[1]!!
        assertEquals(StatKind.ATK, p.personBonus!!.stat)
        assertEquals(2, p.personBonus!!.amount)
        assertEquals(2, p.atk)
        assertFalse(p.showsPv)
    }

    @Test
    fun unRealisateurAjouteDesPv_etSaCarteNAffichePasdAtk() {
        val mine = listOf(seat(0, film("a", 2, 5)), seat(1, director("d", 3)))
        val r = one(room(0, mine))
        assertEquals(8, r.myPv)
        val d = r.mySlots[1]!!
        assertEquals(StatKind.PV, d.personBonus!!.stat)
        assertEquals(3, d.pv); assertFalse(d.showsAtk)
    }

    // --- Multiplicateur par personne -------------------------------------------------------

    @Test
    fun multiplicateur_lienDeCastingDonneX2_sinonX1() {
        val mine = listOf(seat(0, film("f", 2, 5)), seat(1, actor("p", 2, 1, "f")), seat(2, actor("q", 2)))
        val r = one(room(0, mine))
        assertEquals(2, r.mySlots[1]!!.personBonus!!.multiplier)
        assertEquals(1, r.mySlots[2]!!.personBonus!!.multiplier)
        assertEquals(2 + 4 + 2, r.myAtk)
    }

    @Test
    fun multiplicateur_prendLePlusEleveDeLaSalle() {
        val mine = listOf(seat(0, film("f", 2, 5)), seat(1, film("g", 1, 1)), seat(2, actor("p", 2, 1, "g")))
        assertEquals(2, one(room(0, mine)).mySlots[2]!!.personBonus!!.multiplier)
    }

    @Test
    fun multiplicateur_dernierJourEtSansFilm() {
        val mine = listOf(seat(1, actor("p", 2)))
        assertEquals(1, one(room(0, mine), turn = 4).mySlots[0]!!.personBonus!!.multiplier)
        val last = ui(state(turn = 6, rooms = listOf(room(0, mine), room(1), room(2))))
        assertEquals(2, last.rooms[0].mySlots[0]!!.personBonus!!.multiplier)
        assertTrue(last.lastDay)
        assertEquals(TurnAct.LAST_DAY, last.act)
    }

    @Test
    fun multiplicateur_dernierJourEtLien_atteintLePlafondX3() {
        val mine = listOf(seat(0, film("f", 1, 5)), seat(1, actor("p", 2, 1, "f")))
        val r = ui(state(turn = 6, rooms = listOf(room(0, mine), room(1), room(2)))).rooms[0]
        assertEquals(3, r.mySlots[1]!!.personBonus!!.multiplier)
        assertEquals(1 + 6, r.myAtk)
    }

    @Test
    fun filmMuet_lesBonusSontDesactives_etLaCarteLeDit() {
        val mine = listOf(seat(0, film("f", 2, 5)), seat(1, actor("p", 2, 1, "f")))
        val r = one(room(0, mine, effect = RoomEffect.SILENT_FILM))
        assertFalse(r.mySlots[1]!!.personBonus!!.active)
        assertEquals(2, r.myAtk)
    }

    // --- Salles ----------------------------------------------------------------------------

    @Test
    fun salleNonRevelee_estMystere_sansFuiterSonEffet() {
        val r = one(room(0, effect = RoomEffect.IMAX, revealed = false))
        assertEquals(RoomArt.HIDDEN, r.art)
        assertEquals("Salle mystère", r.name)
        assertEquals("", r.effectText)
        assertFalse(r.revealed)
        assertEquals(1, r.revealTurn)
        assertEquals(3, ui(state()).rooms[2].revealTurn)
    }

    @Test
    fun salleRevelee_afficheLeNomDeCinemaEtLEffetSansLeNomRepete() {
        val r = one(room(0, effect = RoomEffect.IMAX))
        assertEquals(RoomArt.IMAX, r.art)
        assertEquals("IMAX", r.name)
        assertTrue(r.effectText, r.effectText.startsWith("+1 ATK"))
        assertTrue(one(room(0, effect = RoomEffect.DRIVE_IN)).effectText.contains("aucun combat"))
    }

    @Test
    fun effetDeSalle_ImaxAjouteLAtkDuMoteur() {
        val r = one(room(0, listOf(seat(0, film("f", 2, 5))), effect = RoomEffect.IMAX))
        assertEquals(3, r.myAtk); assertEquals(3, r.mySlots[0]!!.atk)
    }

    @Test
    fun campEnTete_selonLesPvTotaux_egaliteIncluse() {
        val ahead = one(room(0, listOf(seat(0, film("a", 1, 6))), listOf(seat(12, film("b", 1, 2)))))
        val behind = one(room(0, listOf(seat(0, film("a", 1, 2))), listOf(seat(12, film("b", 1, 6)))))
        val tied = one(room(0, listOf(seat(0, film("a", 1, 3))), listOf(seat(12, film("b", 1, 3)))))
        assertEquals(RoomLead.MINE, ahead.lead)
        assertEquals(RoomLead.THEIRS, behind.lead)
        assertEquals(RoomLead.TIED, tied.lead)
    }

    @Test
    fun apercuApresPose_ajouteLesPosesEnAttenteSansToucherAuxTotauxReels() {
        val hand = listOf(CardInstance(0, film("f", 3, 4, cost = 1)), CardInstance(1, actor("p", 2)))
        val mine = listOf(seat(5, film("a", 2, 5)))
        val plan = TurnPlan(listOf(PlaceCard(0, 0), PlaceCard(1, 0)))
        val r = ui(state(energy = 5, hand = hand, rooms = listOf(room(0, mine), room(1), room(2))), plan).rooms[0]
        assertEquals(2, r.myAtk); assertEquals(5, r.myPv)                 // totaux réels inchangés
        assertEquals(2 + 3 + 2 * 2, r.previewAtk)                         // film posé + acteur sur 2 films
        assertEquals(5 + 4, r.previewPv)
        assertEquals(listOf(CardStatus.ALIVE, CardStatus.PENDING, CardStatus.PENDING), r.mySlots.filterNotNull().map { it.status })
    }

    @Test
    fun apercuApresPose_nulSansPoseDansLaSalle() {
        val hand = listOf(CardInstance(0, film("f", 3, 4)))
        val s = ui(state(hand = hand), TurnPlan(listOf(PlaceCard(0, 1))))
        assertNull(s.rooms[0].previewPv); assertNull(s.rooms[0].previewAtk)
        assertEquals(4, s.rooms[1].previewPv)
    }

    // --- Main, énergie, consignes ----------------------------------------------------------

    @Test
    fun energieRestante_retrancheLesPosesEnAttente_etLaCarteQuitteLaMain() {
        val hand = listOf(CardInstance(0, film("a", 1, 1, cost = 2)), CardInstance(1, film("b", 1, 1, cost = 1)))
        val s = ui(state(energy = 3, hand = hand), TurnPlan(listOf(PlaceCard(0, 1))))
        assertEquals(1, s.energyLeft); assertEquals(3, s.energyTotal)
        assertEquals(listOf("1"), s.hand.map { it.id })
        assertEquals(1, s.pendingCount)
        assertEquals(3, s.rooms[1].mySlots.count { it == null })
    }

    @Test
    fun consigneDeSelection_titreDeLaCarteSelectionnee() {
        val hand = listOf(CardInstance(0, film("Tank", 1, 1)))
        val sel = ui(state(hand = hand), selected = 0)
        assertEquals("Tank", sel.selectedTitle)
        assertEquals("Tank : touchez une salle", sel.instruction)
        assertNull(ui(state(hand = hand)).selectedTitle)
        assertEquals("Glissez une carte sur une salle", ui(state(hand = hand)).instruction)
    }

    @Test
    fun alerteEnergieInutilisee_seulementSiUneCartePeutEncoreEtrePayee() {
        val hand = listOf(CardInstance(0, film("a", 1, 1, cost = 2)))
        assertTrue(ui(state(energy = 3, hand = hand)).unusedEnergyWarning)
        assertFalse(ui(state(energy = 1, hand = hand)).unusedEnergyWarning)
        assertFalse(ui(state(energy = 3, hand = hand), TurnPlan(listOf(PlaceCard(0, 0)))).unusedEnergyWarning)
    }

    @Test
    fun partieEntamee_apresLeTour1OuAvecUnePose() {
        val hand = listOf(CardInstance(0, film("a", 1, 1)))
        assertFalse(ui(state(turn = 1)).hasProgress)
        assertTrue(ui(state(turn = 2)).hasProgress)
        assertTrue(ui(state(turn = 1, hand = hand), TurnPlan(listOf(PlaceCard(0, 0)))).hasProgress)
        val caps = RoomCaptures(listOf(Side.A, Side.A, null), 1, 0)
        assertFalse(ui(state(turn = 6, outcome = GameOutcome.Win(Side.A, caps))).hasProgress)
    }

    @Test
    fun actes() {
        assertEquals(TurnAct.PREPARATION, ui(state(turn = 0)).act)
        assertEquals(TurnAct.PREPARATION, ui(state(turn = 2)).act)
        assertEquals(TurnAct.COMBAT, ui(state(turn = 4)).act)
        assertEquals(TurnAct.LAST_DAY, ui(state(turn = 6)).act)
    }

    // --- Fin de partie ---------------------------------------------------------------------

    @Test
    fun finDePartie_victoire2a1_avecUneCarteParSalle() {
        val caps = RoomCaptures(listOf(Side.A, Side.A, Side.B), 20, 12)
        val end = ui(state(turn = 6, outcome = GameOutcome.Win(Side.A, caps))).endGame!!
        assertEquals(GameResult.VICTORY, end.result)
        assertEquals("VICTOIRE 2–1", end.title)
        assertEquals(listOf(RoomResult.MINE, RoomResult.MINE, RoomResult.THEIRS), end.rooms.map { it.result })
        assertEquals(20, end.totalPvMine); assertEquals(12, end.totalPvTheirs)
        assertNull(end.tiebreakText)
    }

    @Test
    fun finDePartie_defaiteEtEgalite_etAucunResultatEnCours() {
        val caps = RoomCaptures(listOf(Side.B, Side.B, null), 5, 9)
        assertEquals("DÉFAITE 0–2", ui(state(outcome = GameOutcome.Win(Side.B, caps))).endGame!!.title)
        assertEquals(RoomResult.TIED, ui(state(outcome = GameOutcome.Win(Side.B, caps))).endGame!!.rooms[2].result)
        val tie = RoomCaptures(listOf(Side.A, Side.B, null), 10, 10)
        val draw = ui(state(outcome = GameOutcome.Draw(tie))).endGame!!
        assertEquals("ÉGALITÉ 1–1", draw.title)
        assertTrue(draw.tiebreakText.orEmpty().contains("égalité parfaite"))
        assertNull(ui(state()).endGame)
    }

    @Test
    fun finDePartie_departageAuxPvQuandLesSallesSontEgales() {
        val caps = RoomCaptures(listOf(Side.A, Side.B, null), 12, 10)
        val end = ui(state(outcome = GameOutcome.Win(Side.A, caps))).endGame!!
        assertTrue(end.decidedByPv)
        assertTrue(end.tiebreakText.orEmpty().contains("12 contre 10"))
        val plain = RoomCaptures(listOf(Side.A, Side.A, null), 12, 10)
        assertFalse(ui(state(outcome = GameOutcome.Win(Side.A, plain))).endGame!!.decidedByPv)
    }

    // --- Fiche détaillée -------------------------------------------------------------------

    private fun detail(s: BattleState, plan: TurnPlan = TurnPlan.EMPTY, id: Int) = cardDetail(s, config, plan, id)

    @Test
    fun fiche_filmAvecActeurLieAuDernierJour_detailleLeMultiplicateur() {
        val f = film("f", 2, 5)
        val s = state(turn = 6, rooms = listOf(room(0, listOf(seat(0, f), seat(1, actor("Marion", 2, 1, "f")))), room(1), room(2)))
        val d = detail(s, id = 0)!!
        assertEquals(2, d.atkBase)
        assertEquals(6, d.atkBonus)                                   // +2 × 3 (lien + dernier jour)
        assertEquals(8, d.face.atk)
        val line = d.bonusLines.single { it.contains("Marion") }
        assertTrue(line, line.contains("×3") && line.contains("lien de casting") && line.contains("dernier jour") && line.contains("+6 ATK"))
        assertTrue(d.castingLinks.single(), d.castingLinks.single().contains("Marion"))
    }

    @Test
    fun fiche_filmBlesse_pvMaxMoinsDegats() {
        val s = state(rooms = listOf(room(0, listOf(seat(0, film("f", 2, 5), damage = 2))), room(1), room(2)))
        val d = detail(s, id = 0)!!
        assertEquals(3, d.face.pv); assertEquals(5, d.face.pvMax); assertEquals(2, d.face.damage)
        assertEquals(0, d.atkBonus)
        assertTrue(d.castingLinks.isEmpty())
    }

    @Test
    fun fiche_effetDeSalle_apparaitCommeBonusDeSalle() {
        val s = state(rooms = listOf(room(0, listOf(seat(0, film("f", 2, 5))), effect = RoomEffect.IMAX), room(1), room(2)))
        val d = detail(s, id = 0)!!
        assertEquals(1, d.atkBonus)
        assertTrue(d.bonusLines.toString(), d.bonusLines.any { it.contains("IMAX") && it.contains("+1 ATK") })
    }

    @Test
    fun fiche_realisateur_listeLesFilmsEtLesLiensReels() {
        val s = state(rooms = listOf(room(0, listOf(seat(0, film("f", 2, 5)), seat(1, director("Nolan", 3, "f", "autre")))), room(1), room(2)))
        val d = detail(s, id = 1)!!
        assertTrue(d.bonusLines.single(), d.bonusLines.single().contains("×2") && d.bonusLines.single().contains("+6 PV"))
        assertEquals(2, d.castingLinks.size)
        assertTrue(d.castingLinks.first { it.startsWith("f") }.contains("présent dans cette salle"))
    }

    @Test
    fun fiche_filmFlop_nEstPlusCompte() {
        val s = state(rooms = listOf(room(0, listOf(seat(0, film("f", 2, 5), 5, true))), room(1), room(2)))
        val d = detail(s, id = 0)!!
        assertEquals(CardStatus.FLOP, d.face.status)
        assertTrue(d.bonusLines.single().contains("FLOP"))
    }

    @Test
    fun fiche_carteEnMainEtEnAttente_etInconnue() {
        val hand = listOf(CardInstance(0, film("f", 2, 5)), CardInstance(1, actor("p", 2)))
        val s = state(hand = hand, energy = 5)
        assertEquals(2, detail(s, id = 0)!!.face.atk)
        assertTrue(detail(s, id = 1)!!.bonusLines.any { it.contains("×3 au maximum") })
        val pending = detail(s, TurnPlan(listOf(PlaceCard(0, 1))), id = 0)!!
        assertEquals(CardStatus.PENDING, pending.face.status)
        assertNull(detail(s, id = 99))
    }

    @Test
    fun explicationDuMultiplicateur() {
        assertEquals("×1 (1 de base)", multiplierExplanation(false, false, false, 1, 1, 3))
        assertEquals("×2 (1 de base + 1 lien de casting)", multiplierExplanation(true, false, false, 1, 2, 3))
        assertEquals("×3 (1 de base + 1 lien de casting + 1 dernier jour)", multiplierExplanation(true, true, false, 1, 3, 3))
        assertEquals(
            "×3 (1 de base + 1 lien de casting + 1 dernier jour + 1 Casting Ouvert, plafonné à ×3)",
            multiplierExplanation(true, true, true, 1, 3, 3),
        )
    }
}

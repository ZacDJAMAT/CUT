package com.saturne.cut.ui.components.battle

import com.saturne.cut.ui.components.battle.board.BattleDropState
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.PersonBonusUi
import com.saturne.cut.ui.components.battle.card.StickerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Logique d'affichage pure du plateau (CineClap/04-design/direction-et-ux.md : lisibilité). */
class BattleUiLogicTest {

    // --- Jauge de PV -------------------------------------------------------------------------

    @Test fun gauge_full_when_no_damage() =
        assertEquals(HealthGaugeState.FULL, healthGaugeState(pv = 5, pvMax = 5))

    @Test fun gauge_hurt_when_lightly_damaged() =
        assertEquals(HealthGaugeState.HURT, healthGaugeState(pv = 4, pvMax = 5))

    @Test fun gauge_critical_at_one_third_or_less() {
        assertEquals(HealthGaugeState.CRITICAL, healthGaugeState(pv = 2, pvMax = 6))
        assertEquals(HealthGaugeState.CRITICAL, healthGaugeState(pv = 1, pvMax = 5))
    }

    @Test fun gauge_flop_at_zero_pv() =
        assertEquals(HealthGaugeState.FLOP, healthGaugeState(pv = 0, pvMax = 5))

    @Test fun gauge_fraction_is_clamped() {
        assertEquals(0.5f, healthFraction(2, 4), 0.0001f)
        assertEquals(0f, healthFraction(-3, 4), 0.0001f)
        assertEquals(1f, healthFraction(9, 4), 0.0001f)
        assertEquals(0f, healthFraction(0, 0), 0.0001f)
    }

    // --- Camp en tête ------------------------------------------------------------------------

    @Test fun lead_is_decided_by_total_pv() {
        assertEquals(RoomLead.MINE, roomLead(mine = 9, theirs = 4))
        assertEquals(RoomLead.THEIRS, roomLead(mine = 3, theirs = 4))
        assertEquals(RoomLead.TIED, roomLead(mine = 4, theirs = 4))
    }

    // --- Texte d'état de salle ---------------------------------------------------------------

    @Test fun status_unrevealed_mentions_reveal_turn() =
        assertEquals("Révélée au tour 3", roomStatusText(revealed = false, revealTurn = 3, filledMine = 0))

    @Test fun status_full_room() =
        assertEquals("Pleine", roomStatusText(revealed = true, revealTurn = 1, filledMine = 4))

    @Test fun status_free_places_plural_and_singular() {
        assertEquals("3 places libres", roomStatusText(true, 1, filledMine = 1))
        assertEquals("1 place libre", roomStatusText(true, 1, filledMine = 3))
    }

    // --- Libellés ----------------------------------------------------------------------------

    @Test fun act_labels() {
        assertEquals("Acte I : Préparation", actLabel(TurnAct.PREPARATION))
        assertEquals("Acte II : Les combats", actLabel(TurnAct.COMBAT))
        assertEquals("Acte III : Bonus doublés", actLabel(TurnAct.LAST_DAY))
    }


    @Test fun person_bonus_text_hand_and_board() {
        assertEquals("+3 PV à vos films de la salle", personBonusText(PersonBonusUi(3, 1), onBoard = false))
        assertEquals("+3 PV ×2", personBonusText(PersonBonusUi(3, 2), onBoard = true))
        assertEquals("+3 PV ×1", personBonusText(PersonBonusUi(3, 1), onBoard = true))
    }

    // --- Éventail ----------------------------------------------------------------------------

    @Test fun fan_single_card_is_centered_and_flat() {
        val fan = fanLayout(count = 1, availableWidthDp = 344f, cardWidthDp = 80f)
        assertEquals(1, fan.slots.size)
        assertEquals(132f, fan.slots[0].leftDp, 0.01f)
        assertEquals(0f, fan.slots[0].rotationDeg, 0.01f)
    }

    @Test fun fan_is_symmetric_and_fits() {
        for (n in 2..7) {
            val fan = fanLayout(n, 344f, 80f)
            assertEquals(n, fan.slots.size)
            assertTrue("n=$n tient dans la largeur", fan.totalWidthDp <= 344f + 0.01f)
            assertEquals(-fan.slots.first().rotationDeg, fan.slots.last().rotationDeg, 0.01f)
            assertTrue("centrée", Math.abs(fan.slots.first().leftDp - (344f - fan.slots.last().leftDp - fan.cardWidthDp)) < 0.01f)
        }
    }

    /**
     * B1 : quelle que soit la largeur (hors rayon de la main : 320/360/411 dp, 24 dp de marge) et le nombre de cartes (1 à 7, et au-delà
     * car la taille max de main n'est pas décidée), aucune pastille ATK/PV ne touche une autre pastille, et les cibles restent >= 36 dp.
     */
    @Test fun fan_badges_never_overlap_and_step_stays_touchable() {
        for (screen in listOf(320f, 360f, 411f)) for (n in 1..9) for (atkPv in listOf(true to true, true to false, false to true)) {
            val fan = fanLayout(n, screen - 24f, 80f)
            val h = fan.cardWidthDp * 116f / 80f
            val rects = fan.slots.flatMap { slot ->
                val r = fanStatRects(fan, h, atkPv.first, atkPv.second)
                listOfNotNull(r.atk, r.pv).map { it.translate(slot.leftDp) }
            }
            for (i in rects.indices) for (j in i + 1 until rects.size) {
                assertFalse("screen=$screen n=$n ${atkPv}: ${rects[i]} touche ${rects[j]}", rects[i].overlaps(rects[j], margin = 1f))
            }
            if (n in 2..7) assertTrue("screen=$screen n=$n pas=${fan.stepDp}", fan.stepDp >= 36f - 0.01f)
            assertTrue("carte >= 72 dp", fan.cardWidthDp >= 72f)
        }
    }

    @Test fun fan_with_few_cards_keeps_stats_in_their_corners() {
        val fan = fanLayout(3, 344f, 80f)
        assertFalse(fan.stacked)
        val r = fanStatRects(fan, 116f, showsAtk = true, showsPv = true)
        assertTrue(r.atk!!.left < 10f && r.pv!!.right > 70f && r.atk!!.top == r.pv!!.top)
    }

    @Test fun fan_with_seven_cards_stacks_stats_in_the_visible_strip() {
        val fan = fanLayout(7, 344f, 80f)
        assertTrue(fan.stacked)
        val r = fanStatRects(fan, 116f, showsAtk = true, showsPv = true)
        assertTrue("PV au-dessus de l'ATK", r.pv!!.bottom <= r.atk!!.top)
        assertTrue("dans la bande visible", r.pv.right <= fan.stepDp && r.atk.right <= fan.stepDp)
    }

    @Test fun fan_shrinks_cards_only_when_very_narrow() {
        assertEquals(80f, fanLayout(7, 344f, 80f).cardWidthDp, 0.01f)
        val narrow = fanLayout(9, 264f, 80f)
        assertTrue(narrow.cardWidthDp < 80f && narrow.cardWidthDp >= 72f)
    }

    // --- Densité -----------------------------------------------------------------------------

    @Test fun density_compact_on_small_height_or_big_font() {
        assertEquals(BattleDensity.TIGHT, battleDensity(560f, 1f))
        assertEquals(BattleDensity.TIGHT, battleDensity(700f, 1f))
        assertEquals(BattleDensity.TIGHT, battleDensity(750f, 1f))
        assertEquals(BattleDensity.COMPACT, battleDensity(800f, 1f))
        assertEquals(BattleDensity.COMPACT, battleDensity(900f, 1.3f))
        assertEquals(BattleDensity.COMFORTABLE, battleDensity(900f, 1f))
    }

    // --- Zone de dépôt -----------------------------------------------------------------------

    private val rooms = listOf(
        Bounds(0f, 0f, 100f, 300f),
        Bounds(110f, 0f, 210f, 300f),
        null,
    )

    @Test fun drop_inside_a_room() {
        assertEquals(0, resolveDropRoom(50f, 100f, rooms))
        assertEquals(1, resolveDropRoom(150f, 299f, rooms))
    }

    @Test fun drop_outside_returns_null() {
        assertNull(resolveDropRoom(105f, 100f, rooms))
        assertNull(resolveDropRoom(50f, 400f, rooms))
    }

    @Test fun drop_slop_snaps_to_nearest_room() {
        assertEquals(1, resolveDropRoom(106f, 100f, rooms, slop = 8f))
        assertEquals(0, resolveDropRoom(103f, 100f, rooms, slop = 8f))
    }

    @Test fun drop_ignores_unmeasured_rooms() =
        assertNull(resolveDropRoom(5f, 5f, listOf(null, null)))

    @Test fun initials() {
        assertEquals("IN", posterInitials("Inception"))
        assertEquals("LS", posterInitials("Le Seigneur des Anneaux"))
        assertEquals("?", posterInitials("  "))
        assertEquals("BB", posterInitials("Breaking Bad"))
    }

    // --- Description d'accessibilité ---------------------------------------------------------

    @Test fun card_description_mentions_everything() {
        val c = sampleFace(status = CardStatus.FLOP, pv = 0)
        val d = cardDescription(c)
        assertTrue(d.contains("Film"))
        assertTrue(d.contains("coût 3"))
        assertTrue(d.contains("attaque 4"))
        assertTrue(d.contains("flop"))
    }

    @Test fun card_description_says_saga_and_casting_stickers() {
        val one = cardDescription(sampleFace().copy(stickers = listOf(StickerKind.POPCORN)))
        assertTrue(one, one.contains("saga, 1 partenaire actif"))
        val two = cardDescription(sampleFace().copy(stickers = listOf(StickerKind.POPCORN, StickerKind.POPCORN)))
        assertTrue(two, two.contains("2 partenaires actifs"))
        val casting = cardDescription(sampleFace().copy(stickers = listOf(StickerKind.STAR, StickerKind.MEGAPHONE)))
        assertTrue(casting, casting.contains("lien de casting avec un acteur") && casting.contains("lien de casting avec un réalisateur"))
        assertTrue(cardDescription(sampleFace().copy(stickers = listOf(StickerKind.STAR, StickerKind.STAR))).contains("2 acteurs"))
        assertFalse(cardDescription(sampleFace()).contains("saga"))
        assertFalse(cardDescription(sampleFace()).contains("lien de casting"))
    }
    /** Doublure : le doigt sur un flop le vise, seulement si la pose dessus est légale ; une zone périmée est ignorée. */
    @Test fun dropState_targetsAFlopOnlyWhenLegal() {
        val state = BattleDropState()
        state.registerRoom(0, Bounds(0f, 0f, 100f, 400f))
        state.registerTarget("7", 0, Bounds(10f, 300f, 50f, 360f))
        state.registerTarget("8", 0, Bounds(60f, 300f, 90f, 360f))
        state.begin("1", 0f) { _, target -> target != "8" }
        state.update(20f, 320f)
        assertEquals("7", state.hoveredTarget)
        state.update(70f, 320f)
        assertNull(state.hoveredTarget)
        assertEquals(0, state.hoveredRoom)
        state.end()
        assertNull(state.hoveredTarget)
    }
}

internal fun sampleFace(status: CardStatus = CardStatus.ALIVE, pv: Int = 5) = CardFaceUi(
    id = "x", title = "Test", posterPath = null, cost = 3,
    kind = com.saturne.cut.domain.model.CardKind.MOVIE,
    rarity = com.saturne.cut.domain.model.CardRarity.RARE,
    atk = 4, pv = pv, pvMax = 5, status = status,
)

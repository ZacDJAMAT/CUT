package com.saturne.cut.ui.components.battle

import com.saturne.cut.ui.components.battle.card.CardSize
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Budget vertical : les zones se suivent sans se recouvrir, la main reste dans sa zone et les salles
 * tiennent dans le plateau à chaque seuil de densité.
 */
class BattleLayoutTest {

    /** Hauteur fixe prise par les zones autres que le plateau, selon la densité (zone de bandeaux comprise). */
    private fun fixedZones(density: BattleDensity): Float = when (density) {
        BattleDensity.TIGHT -> BattleLayout.topBarTightHeight.value + BattleLayout.bannerTightReserveHeight.value +
            BattleLayout.bottomBarTightHeight.value + handAreaHeightDp(density)
        BattleDensity.COMPACT -> BattleLayout.topBarHeight.value + BattleLayout.bannerReserveHeight.value +
            BattleLayout.bottomBarCompactHeight.value + handAreaHeightDp(density)
        BattleDensity.COMFORTABLE -> BattleLayout.topBarHeight.value + BattleLayout.bannerReserveHeight.value +
            BattleLayout.bottomBarHeight.value + handAreaHeightDp(density)
    }

    /** Hauteur restant au plateau une fois les zones fixes posées. */
    private fun boardDp(heightDp: Float, density: BattleDensity) = heightDp - fixedZones(density)

    @Test fun board_keeps_its_floor_at_the_compact_threshold() =
        assertTrue(boardDp(COMPACT_MIN_HEIGHT_DP, BattleDensity.COMPACT) >= BattleLayout.BOARD_MIN_DP)

    @Test fun board_keeps_its_floor_at_the_comfortable_threshold() =
        assertTrue(boardDp(COMFORTABLE_MIN_HEIGHT_DP, BattleDensity.COMFORTABLE) >= BattleLayout.BOARD_MIN_DP)

    @Test fun board_keeps_its_tight_floor_on_360x640() =
        assertTrue(boardDp(640f, BattleDensity.TIGHT) >= BattleLayout.TIGHT_BOARD_MIN_DP)

    /** Hauteur d'une salle : le plateau moins sa marge haute et sa marge basse. */
    private fun tileHeight(heightDp: Float, density: BattleDensity) =
        boardDp(heightDp, density) - 2f * roomsVerticalMarginDp(density)

    private fun columnWidth(screenDp: Float) = roomColumnWidthDp(screenDp, 3)

    /** Le plateau garde la hauteur naturelle des salles : plus de place ne les agrandit pas, elle reste libre sous le plateau. */
    @Test fun rooms_do_not_stretch_with_extra_height() {
        val gap = roomStelaGapDp(BattleDensity.COMFORTABLE)
        for (screen in listOf(320f, 360f, 411f)) {
            val natural = roomContentHeightDp(roomFit(10_000f, columnWidth(screen), gap))
            val atComfortable = roomContentHeightDp(roomFit(tileHeight(COMFORTABLE_MIN_HEIGHT_DP, BattleDensity.COMFORTABLE), columnWidth(screen), gap))
            val taller = roomContentHeightDp(roomFit(tileHeight(1000f, BattleDensity.COMFORTABLE), columnWidth(screen), gap))
            assertTrue("écran=$screen : $taller != $natural", taller == natural)
            assertTrue("écran=$screen : $atComfortable > $natural", atComfortable <= natural + 0.01f)
        }
    }

    /** Les cartes respirent : marge entre la stèle et les cartes (les médaillons de score ne les touchent pas hors TIGHT), marges haute et basse du plateau. */
    @Test fun cards_keep_room_to_breathe() {
        for (density in BattleDensity.entries) {
            val gap = roomStelaGapDp(density)
            val min = if (density == BattleDensity.TIGHT) 8f else ROOM_STELA_BADGE_OVERHANG_DP
            assertTrue("$density : marge stèle $gap < $min", gap >= min)
            assertTrue("$density : marge du plateau", roomsVerticalMarginDp(density) >= 6f)
        }
        val fit = roomFit(10_000f, columnWidth(360f), roomStelaGapDp(BattleDensity.COMFORTABLE))
        assertTrue("la hauteur d'une salle inclut la marge des deux côtés de la stèle",
            roomContentHeightDp(fit) >= 4f * fit.slotWidthDp * 74f / 58f + fit.stelaHeightDp + 2f * fit.stelaGapDp)
    }

    private fun widthSlot(screenDp: Float) =
        ((columnWidth(screenDp) - ROOM_SLOT_GAP_DP) / 2f).coerceIn(ROOM_SLOT_MIN_WIDTH_DP, ROOM_SLOT_MAX_WIDTH_DP)

    private fun assertRoomFits(heightDp: Float, density: BattleDensity, minSlot: Float) {
        for (screen in listOf(320f, 360f, 411f)) {
            val tile = tileHeight(heightDp, density)
            val fit = roomFit(tile, columnWidth(screen), roomStelaGapDp(density))
            val label = "h=$heightDp $density écran=$screen"
            assertTrue("$label : contenu ${roomContentHeightDp(fit)} > salle $tile", roomContentHeightDp(fit) <= tile + 0.01f)
            // La hauteur ne rend jamais les sièges plus petits que le minimum voulu (la largeur peut, sur écran étroit)
            assertTrue("$label : siège ${fit.slotWidthDp}", fit.slotWidthDp >= minOf(widthSlot(screen), minSlot) - 0.01f)
        }
    }

    @Test fun rooms_fit_at_the_compact_threshold() =
        assertRoomFits(COMPACT_MIN_HEIGHT_DP, BattleDensity.COMPACT, BattleLayout.SLOT_MIN_DP)

    @Test fun rooms_fit_at_the_comfortable_threshold() =
        assertRoomFits(COMFORTABLE_MIN_HEIGHT_DP, BattleDensity.COMFORTABLE, BattleLayout.SLOT_MIN_DP)

    @Test fun rooms_fit_at_the_smallest_supported_height() =
        assertRoomFits(BattleLayout.MIN_SUPPORTED_HEIGHT_DP, BattleDensity.TIGHT, BattleLayout.TIGHT_SLOT_MIN_DP)

    @Test fun zones_never_exceed_the_screen_at_the_smallest_height() {
        for (density in BattleDensity.entries) {
            val height = when (density) {
                BattleDensity.TIGHT -> BattleLayout.MIN_SUPPORTED_HEIGHT_DP
                BattleDensity.COMPACT -> COMPACT_MIN_HEIGHT_DP
                BattleDensity.COMFORTABLE -> COMFORTABLE_MIN_HEIGHT_DP
            }
            assertTrue("$density : zones fixes ${fixedZones(density)} >= écran $height", fixedZones(density) < height)
        }
    }

    /** La main au repos tient dans sa zone, pour toutes les tailles de main (1 à 9, au-delà de ce qui est décidé) et toutes les densités. */
    @Test fun hand_fan_stays_inside_its_area() {
        for (density in BattleDensity.entries) for (screen in listOf(320f, 360f, 411f)) for (n in 1..9) {
            val scale = density.handScale()
            val baseW = CardSize.HAND.widthDp * scale
            val fan = fanLayout(n, screen - 24f, baseW, arcDp = if (density != BattleDensity.COMFORTABLE) 1.2f else 2.5f, minCardWidthDp = baseW * 0.9f)
            val cardH = fan.cardWidthDp * CardSize.HAND.heightDp / CardSize.HAND.widthDp
            val area = handAreaHeightDp(density)
            for (slot in fan.slots) {
                val bottom = fanBottomDp(slot, fan.cardWidthDp, cardH, handTopPadDp(density))
                assertTrue("$density écran=$screen n=$n carte ${slot.index} : bas $bottom > zone $area", bottom <= area - HAND_BOTTOM_PAD_DP + 0.01f)
            }
        }
    }
}

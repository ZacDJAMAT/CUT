package com.saturne.cut.ui.components.battle

import org.junit.Assert.assertTrue
import org.junit.Test

/** Budget vertical : à chaque seuil de densité, le plateau garde son plancher une fois les zones fixes posées. */
class BattleLayoutTest {

    /** Hauteur fixe prise par les zones autres que le plateau, selon la densité (zone de bandeaux comprise). */
    private fun fixedZones(density: BattleDensity): Float = when (density) {
        BattleDensity.TIGHT -> BattleLayout.topBarTightHeight.value + BattleLayout.bannerTightReserveHeight.value +
            BattleLayout.bottomBarTightHeight.value + handAreaHeight(density).value
        BattleDensity.COMPACT -> BattleLayout.topBarHeight.value + BattleLayout.bannerReserveHeight.value +
            BattleLayout.bottomBarCompactHeight.value + handAreaHeight(density).value
        BattleDensity.COMFORTABLE -> BattleLayout.topBarHeight.value + BattleLayout.bannerReserveHeight.value +
            BattleLayout.bottomBarHeight.value + handAreaHeight(density).value
    }

    private fun boardDp(heightDp: Float, density: BattleDensity) = heightDp - fixedZones(density)

    @Test fun board_keeps_its_floor_at_the_compact_threshold() =
        assertTrue(boardDp(COMPACT_MIN_HEIGHT_DP, BattleDensity.COMPACT) >= BattleLayout.BOARD_MIN_DP)

    @Test fun board_keeps_its_floor_at_the_comfortable_threshold() =
        assertTrue(boardDp(COMFORTABLE_MIN_HEIGHT_DP, BattleDensity.COMFORTABLE) >= BattleLayout.BOARD_MIN_DP)

    @Test fun board_keeps_its_tight_floor_on_360x640() =
        assertTrue(boardDp(640f, BattleDensity.TIGHT) >= BattleLayout.TIGHT_BOARD_MIN_DP)
}

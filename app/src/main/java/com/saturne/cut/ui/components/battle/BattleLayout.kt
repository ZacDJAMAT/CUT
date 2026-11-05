package com.saturne.cut.ui.components.battle

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Budget vertical de l'écran de combat. Chaque zone a une hauteur fixe ; le plateau prend le reste.
 * Référence : 800 dp utiles en COMPACT (aperçu 360×800). Les planchers sont vérifiés par BattleLayoutTest.
 */
object BattleLayout {
    /** Barre du haut : bannière du joueur, clap, bannière adverse. */
    val topBarHeight: Dp = 72.dp
    val topBarTightHeight: Dp = 56.dp

    /** Barre du bas : abandon, orbe d'énergie, fin de tour. */
    val bottomBarHeight: Dp = 80.dp
    val bottomBarCompactHeight: Dp = 74.dp
    val bottomBarTightHeight: Dp = 66.dp

    /** Réserve sous la barre du haut pour les bandeaux (48 dp, 40 dp en TIGHT) : un bandeau ne recouvre jamais les salles. */
    val bannerReserveHeight: Dp = 48.dp
    val bannerTightReserveHeight: Dp = 40.dp

    /** Hauteur d'un bandeau : erreur ou « Dernier jour ». */
    val bannerHeight: Dp = 40.dp

    /** Plancher du plateau en COMPACT et COMFORTABLE. */
    const val BOARD_MIN_DP = 430f

    /**
     * Plancher du plateau en TIGHT. Tenu seulement à partir de ~637 dp utiles : un 360×640 réel (~568 dp) donne ~291 dp,
     * en dessous de ce plancher (main à 0,8 conservée).
     */
    const val TIGHT_BOARD_MIN_DP = 360f
}

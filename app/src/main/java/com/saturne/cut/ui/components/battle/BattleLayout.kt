package com.saturne.cut.ui.components.battle

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Budget vertical de l'écran de combat. Chaque zone a une hauteur fixe ; le plateau prend le reste, et ses salles
 * s'adaptent à cette hauteur (voir [roomFit]). La main a la sienne dans [handAreaHeight].
 * Les zones se suivent sans jamais se recouvrir : en-tête, bandeaux, plateau, main, barre du bas.
 * Planchers vérifiés par BattleLayoutTest.
 */
object BattleLayout {
    /** Barre du haut : bannière du joueur, clap, bannière adverse. */
    val topBarHeight: Dp = 60.dp
    val topBarTightHeight: Dp = 48.dp

    /** Barre du bas : abandon, orbe d'énergie, fin de tour. */
    val bottomBarHeight: Dp = 80.dp
    val bottomBarCompactHeight: Dp = 74.dp
    val bottomBarTightHeight: Dp = 60.dp

    /** Réserve sous la barre du haut pour les bandeaux (48 dp, 32 dp en TIGHT) : un bandeau ne recouvre jamais les salles. */
    val bannerReserveHeight: Dp = 48.dp
    val bannerTightReserveHeight: Dp = 32.dp

    /** Hauteur maximale d'un bandeau : erreur ou « Dernier jour ». */
    val bannerHeight: Dp = 40.dp

    /** Largeur minimale d'un siège de carte de salle aux seuils COMPACT et COMFORTABLE (au-delà, les cartes sont pleines). */
    const val SLOT_MIN_DP = 48f

    /** Largeur minimale d'un siège de carte de salle en TIGHT, à la hauteur minimale prise en charge. */
    const val TIGHT_SLOT_MIN_DP = 36f

    /** Hauteur utile minimale prise en charge : 360×640 moins les barres système. En dessous, le contenu peut déborder. */
    const val MIN_SUPPORTED_HEIGHT_DP = 568f

    /** Plancher du plateau en COMPACT et COMFORTABLE. */
    const val BOARD_MIN_DP = 430f

    /** Plancher du plateau en TIGHT, à 360×640 : tenu à partir de ~620 dp utiles, pas en dessous. */
    const val TIGHT_BOARD_MIN_DP = 360f
}

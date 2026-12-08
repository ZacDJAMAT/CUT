package com.saturne.cut.ui.components.battle

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.board.handAreaHeight

/**
 * Budget vertical de l'écran de combat. Chaque zone a une hauteur fixe ; le plateau prend le reste, et ses salles
 * s'adaptent à cette hauteur (voir [roomFit]). La main a la sienne dans [handAreaHeight].
 * Les zones se suivent sans jamais se recouvrir : en-tête, bandeaux, plateau, main, barre du bas.
 * Planchers vérifiés par BattleLayoutTest.
 */
object BattleLayout {
    /** Barre du haut : bannière du joueur, clap, bannière adverse. */
    val topBarHeight: Dp = 72.dp
    val topBarTightHeight: Dp = 56.dp

    /** Marge sous la barre du bas : les boutons ne collent plus au bord de l'écran. Incluse dans les hauteurs ci-dessous. */
    val bottomBarMargin: Dp = 12.dp

    /** Barre du bas : abandon, orbe d'énergie, fin de tour (contenu + [bottomBarMargin]). */
    val bottomBarHeight: Dp = 92.dp
    val bottomBarCompactHeight: Dp = 75.dp
    val bottomBarTightHeight: Dp = 60.dp

    /** Réserve sous la barre du haut pour les bandeaux (48 dp, 32 dp en TIGHT) : un bandeau ne recouvre jamais les salles. */
    val bannerReserveHeight: Dp = 36.dp
    val bannerTightReserveHeight: Dp = 24.dp

    /** Main adverse à découvert (Fuite de Scénario). */
    val opponentHandHeight: Dp = 66.dp
    val opponentHandTightHeight: Dp = 54.dp

    /** Hauteur maximale d'un bandeau : le message d'erreur. */
    val bannerHeight: Dp = 36.dp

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

package com.saturne.cut.ui.screens.tutorial

import com.saturne.cut.domain.tutorial.TutorialFocus
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.components.battle.battleDensity
import com.saturne.cut.ui.components.battle.handAreaHeightDp

/** Barres système (safeDrawing), en dp. */
data class ScreenInsets(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f)

/** Zones de l'écran de combat que le tutoriel éclaire, en dp dans le repère de l'écran. */
data class BattleZones(
    val screen: HoleRect,
    val topBar: HoleRect,
    val board: HoleRect,
    val rooms: List<HoleRect>,
    val hand: HoleRect,
    val energy: HoleRect,
    val endTurn: HoleRect,
)

/**
 * Reconstruit les zones de l'écran de combat comme `BattleContent` les empile (colonne après les barres système) :
 * barre du haut, réserve des bandeaux, plateau (le reste), main, barre du bas. Les salles sont trois colonnes égales.
 * Rien n'est mesuré à l'écran : le combat est gelé, on lit seulement ses constantes ([BattleLayout], [battleDensity]).
 * Les trous sont volontairement larges ([HOLE_MARGIN_DP]) : une imprécision de quelques dp ne ferme jamais une cible.
 */
object BattleHoles {
    /** Marge autour de chaque trou. */
    const val HOLE_MARGIN_DP = 4f

    // Miroirs des mesures de la rangée des salles et de la barre du bas (RoomsRow, BottomBar), qu'on ne peut pas importer
    private const val ROOMS_SIDE_PADDING_DP = 6f
    private const val ROOMS_GAP_DP = 6f
    private const val BAR_SIDE_PADDING_DP = 12f
    private const val ORB_SIDE_PADDING_DP = 8f
    private const val ORB_DP = 68f
    private const val ORB_COMPACT_DP = 64f
    private const val ORB_TIGHT_DP = 56f
    private const val ROOM_COUNT = 3

    fun zones(widthDp: Float, heightDp: Float, insets: ScreenInsets, fontScale: Float): BattleZones {
        val screen = HoleRect(0f, 0f, widthDp, heightDp)
        val left = insets.left
        val right = widthDp - insets.right
        val top = insets.top
        val bottom = heightDp - insets.bottom
        val density = battleDensity(bottom - top, fontScale)
        val tight = density == BattleDensity.TIGHT
        val compact = density != BattleDensity.COMFORTABLE
        val topBarHeight = (if (tight) BattleLayout.topBarTightHeight else BattleLayout.topBarHeight).value
        val bannerHeight = (if (tight) BattleLayout.bannerTightReserveHeight else BattleLayout.bannerReserveHeight).value
        val barHeight = when {
            tight -> BattleLayout.bottomBarTightHeight
            compact -> BattleLayout.bottomBarCompactHeight
            else -> BattleLayout.bottomBarHeight
        }.value
        val handHeight = handAreaHeightDp(density)
        val boardTop = top + topBarHeight + bannerHeight
        // Sous la hauteur minimale prise en charge, le plateau ne descend pas sous zéro
        val boardBottom = maxOf(boardTop, bottom - barHeight - handHeight)
        val board = HoleRect(left, boardTop, right, boardBottom)
        val hand = HoleRect(left, boardBottom, right, boardBottom + handHeight)
        val barTop = hand.bottom
        val barBottom = bottom - BattleLayout.bottomBarMargin.value
        // La rangée de la barre borne la hauteur de l'orbe (sa taille demandée cède aux contraintes)
        val orb = minOf(if (tight) ORB_TIGHT_DP else if (compact) ORB_COMPACT_DP else ORB_DP, barBottom - barTop)
        val centerX = (left + right) / 2f
        val centerY = (barTop + barBottom) / 2f
        return BattleZones(
            screen = screen,
            topBar = HoleRect(left, top, right, top + topBarHeight),
            board = board,
            rooms = roomColumns(board),
            hand = hand,
            energy = HoleRect(centerX - orb / 2f, centerY - orb / 2f, centerX + orb / 2f, centerY + orb / 2f),
            endTurn = HoleRect(centerX + orb / 2f + ORB_SIDE_PADDING_DP, barTop, right - BAR_SIDE_PADDING_DP, barBottom),
        )
    }

    private fun roomColumns(board: HoleRect): List<HoleRect> {
        val inner = board.width - 2f * ROOMS_SIDE_PADDING_DP
        val column = (inner - (ROOM_COUNT - 1) * ROOMS_GAP_DP) / ROOM_COUNT
        return List(ROOM_COUNT) { i ->
            val x = board.left + ROOMS_SIDE_PADDING_DP + i * (column + ROOMS_GAP_DP)
            HoleRect(x, board.top, x + column, board.bottom)
        }
    }

    /** Trous du calque pour [focus], élargis puis ramenés à l'écran. Aucun trou : tout l'écran bloque. */
    fun holesFor(focus: TutorialFocus, zones: BattleZones): List<HoleRect> {
        val raw = when (focus) {
            is TutorialFocus.Room -> listOfNotNull(zones.rooms.getOrNull(focus.index))
            TutorialFocus.Rooms -> listOf(zones.board)
            TutorialFocus.Hand -> listOf(zones.hand)
            is TutorialFocus.Placement -> listOfNotNull(zones.hand, zones.rooms.getOrNull(focus.roomIndex))
            TutorialFocus.EndTurn -> listOf(zones.endTurn)
            TutorialFocus.Energy -> listOf(zones.energy)
            TutorialFocus.TopBar -> listOf(zones.topBar)
            TutorialFocus.WholeScreen -> return listOf(zones.screen)
            // Les cibles hors combat sont posées par les parties hors combat (packs, page DECK), pas par l'écran de combat
            is TutorialFocus.Target, TutorialFocus.FreeContent, TutorialFocus.None -> emptyList()
        }
        return HoleGeometry.clip(zones.screen, raw.map { it.inflate(HOLE_MARGIN_DP) })
    }
}

package com.saturne.cut.ui.screens.tutorial

import com.saturne.cut.domain.tutorial.TutorialFocus
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.battleDensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les zones reconstruites tiennent dans l'écran, se suivent sans se chevaucher et donnent des trous utilisables. */
class BattleHolesTest {
    private val phoneInsets = ScreenInsets(top = 24f, bottom = 48f)

    private fun check(width: Float, height: Float, fontScale: Float, expected: BattleDensity) {
        assertEquals(expected, battleDensity(height - phoneInsets.top - phoneInsets.bottom, fontScale))
        val z = BattleHoles.zones(width, height, phoneInsets, fontScale)
        val all = listOf(z.topBar, z.board, z.hand, z.energy, z.endTurn) + z.rooms
        all.forEach { r ->
            assertTrue("$r vide", !r.isEmpty)
            assertTrue("$r hors écran", r.left >= 0f && r.top >= phoneInsets.top && r.right <= width && r.bottom <= height - phoneInsets.bottom)
        }
        // Empilement de BattleContent : barre du haut, plateau, main, barre du bas
        assertTrue(z.topBar.bottom <= z.board.top)
        assertEquals(z.board.bottom, z.hand.top, 0.001f)
        assertTrue(z.hand.bottom <= z.energy.top && z.hand.bottom <= z.endTurn.top)
        // Salles : trois colonnes égales, de gauche à droite, sans chevauchement
        z.rooms.zipWithNext { a, b ->
            assertTrue(a.right < b.left)
            assertEquals(a.width, b.width, 0.001f)
        }
        // Fin de tour à droite de l'orbe d'énergie
        assertTrue(z.energy.right < z.endTurn.left)
        assertEquals(width / 2f, (z.energy.left + z.energy.right) / 2f, 0.001f)
        checkHoles(z)
    }

    private fun checkHoles(z: BattleZones) {
        val placement = BattleHoles.holesFor(TutorialFocus.Placement(cardIndex = 0, roomIndex = 2), z)
        assertEquals(2, placement.size)
        assertTrue(placement.all { it.left >= 0f && it.right <= z.screen.right && it.top >= 0f && it.bottom <= z.screen.bottom })
        // Les trous sont plus larges que leur cible
        val room = BattleHoles.holesFor(TutorialFocus.Room(1), z).single()
        assertTrue(room.left < z.rooms[1].left && room.right > z.rooms[1].right)
        assertEquals(listOf(z.screen), BattleHoles.holesFor(TutorialFocus.WholeScreen, z))
        assertTrue(BattleHoles.holesFor(TutorialFocus.None, z).isEmpty())
        assertTrue(BattleHoles.holesFor(TutorialFocus.Room(5), z).isEmpty())
        // La cible de « Fin de tour » reste assez grande pour un doigt
        val endTurn = BattleHoles.holesFor(TutorialFocus.EndTurn, z).single()
        assertTrue(endTurn.width >= MIN_TOUCH_DP && endTurn.height >= MIN_TOUCH_DP)
    }

    @Test fun petitEcran_360x640() = check(360f, 640f, 1f, BattleDensity.TIGHT)

    @Test fun ecranCourant_411x891() = check(411f, 891f, 1f, BattleDensity.COMPACT)

    @Test fun grandePolice_411x891_fontScale2() = check(411f, 891f, 2f, BattleDensity.COMPACT)

    @Test fun grandEcran_confortable() = check(411f, 960f, 1f, BattleDensity.COMFORTABLE)

    @Test fun petitEcran_grandePolice_360x640_fontScale2() = check(360f, 640f, 2f, BattleDensity.TIGHT)

    private companion object {
        const val MIN_TOUCH_DP = 48f
    }
}

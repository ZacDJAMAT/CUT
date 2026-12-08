package com.saturne.cut.ui.screens.tutorial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HoleGeometryTest {
    private val screen = HoleRect(0f, 0f, 360f, 640f)

    private fun assertCovers(blockers: List<HoleRect>, holes: List<HoleRect>) {
        // Aucun bloqueur ne mord sur un trou, aucun ne chevauche un autre, et tout le reste est couvert
        blockers.forEach { b -> holes.forEach { h -> assertTrue("$b mord sur $h", b.intersect(h).isEmpty) } }
        blockers.forEachIndexed { i, a -> blockers.drop(i + 1).forEach { b -> assertTrue("$a chevauche $b", a.intersect(b).isEmpty) } }
        val union = unionArea(holes)
        assertEquals(screen.area - union, blockers.sumOf { it.area.toDouble() }.toFloat(), 0.01f)
    }

    /** Surface de l'union, par quadrillage des bords (les trous du test sont peu nombreux). */
    private fun unionArea(holes: List<HoleRect>): Float {
        val xs = holes.flatMap { listOf(it.left, it.right) }.distinct().sorted()
        val ys = holes.flatMap { listOf(it.top, it.bottom) }.distinct().sorted()
        var area = 0f
        for (i in 0 until xs.size - 1) for (j in 0 until ys.size - 1) {
            val cell = HoleRect(xs[i], ys[j], xs[i + 1], ys[j + 1])
            if (holes.any { !it.intersect(cell).isEmpty && it.intersect(cell) == cell }) area += cell.area
        }
        return area
    }

    @Test fun sansTrou_toutLEcranBloque() {
        assertEquals(listOf(screen), HoleGeometry.blockers(screen, emptyList()))
    }

    @Test fun trouPleinEcran_rienNeBloque() {
        assertTrue(HoleGeometry.blockers(screen, listOf(screen)).isEmpty())
    }

    @Test fun unTrouAuMilieu_quatreBloqueursAutour() {
        val hole = HoleRect(100f, 200f, 260f, 400f)
        val blockers = HoleGeometry.blockers(screen, listOf(hole))
        assertEquals(4, blockers.size)
        assertCovers(blockers, listOf(hole))
    }

    @Test fun deuxTrousQuiSeChevauchent_etUnTrouQuiDepasse() {
        val hand = HoleRect(-4f, 420f, 364f, 560f)
        val room = HoleRect(120f, 100f, 240f, 424f)
        val clipped = HoleGeometry.clip(screen, listOf(hand, room))
        val blockers = HoleGeometry.blockers(screen, listOf(hand, room))
        assertCovers(blockers, clipped)
    }

    @Test fun trouHorsEcran_ignore() {
        assertEquals(listOf(screen), HoleGeometry.blockers(screen, listOf(HoleRect(400f, 0f, 500f, 100f))))
    }

    @Test fun dictaphone_enHautQuandLaCibleEstEnBas_enBasSinon() {
        val hand = HoleRect(0f, 460f, 360f, 600f)
        val topBar = HoleRect(0f, 24f, 360f, 96f)
        assertTrue(HoleGeometry.dictaphoneOnTop(screen, listOf(hand), 190f, 24f, 48f))
        assertFalse(HoleGeometry.dictaphoneOnTop(screen, listOf(topBar), 190f, 24f, 48f))
        // Sans trou : sa place habituelle, en bas
        assertFalse(HoleGeometry.dictaphoneOnTop(screen, emptyList(), 190f, 24f, 48f))
    }

    @Test fun dictaphone_grandQuandSaBandeEstLibre_reduitSinon() {
        // Trou en haut (salle) : en bas, la bande de 55 % est libre
        val top = listOf(HoleRect(10f, 40f, 350f, 200f))
        assertEquals(DICTAPHONE_LARGE_FRACTION, HoleGeometry.dictaphoneMaxFraction(screen, top, onTop = false, 24f, 24f))
        assertEquals(DICTAPHONE_COMPACT_FRACTION, HoleGeometry.dictaphoneMaxFraction(screen, top, onTop = true, 24f, 24f))
        // Trou au milieu (main) : il touche la bande de 55 % des deux côtés
        val middle = listOf(HoleRect(0f, 300f, 360f, 360f))
        assertEquals(DICTAPHONE_COMPACT_FRACTION, HoleGeometry.dictaphoneMaxFraction(screen, middle, onTop = false, 0f, 0f))
        assertEquals(DICTAPHONE_LARGE_FRACTION, HoleGeometry.dictaphoneMaxFraction(screen, emptyList(), onTop = true, 0f, 0f))
    }

    @Test fun dictaphone_salleCommentéeCôtéJoueur_enHautQuandIlLaCacheDesDeuxCôtés() {
        // Salle haute (grande police) : le bas la cache moins, mais le côté joueur est en bas
        val room = listOf(HoleRect(6f, 108f, 120f, 435f))
        assertFalse(HoleGeometry.dictaphoneOnTop(screen, room, 270f, 24f, 20f))
        assertTrue(HoleGeometry.dictaphoneOnTop(screen, room, 270f, 24f, 20f, bottomMatters = true))
        // Un côté libre : il y va, comme d'habitude
        val shortRoom = listOf(HoleRect(6f, 108f, 120f, 300f))
        assertFalse(HoleGeometry.dictaphoneOnTop(screen, shortRoom, 190f, 24f, 20f, bottomMatters = true))
    }
}

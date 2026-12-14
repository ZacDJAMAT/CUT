package com.saturne.cut.ui.screens.tutorial

import com.saturne.cut.domain.tutorial.CineClapPage
import com.saturne.cut.domain.tutorial.ShellTab
import com.saturne.cut.domain.tutorial.TutorialCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourHolesTest {
    private val screen = HoleRect(0f, 0f, 360f, 640f)

    @Test fun trou_ramenéAuCalque_enDp_avecMarge() {
        // Cible à (100, 1000)-(300, 1200) px, calque décalé de 0, 40 px, densité 2
        val hole = TourHoles.hole(100f, 1000f, 300f, 1200f, originX = 0f, originY = 40f, density = 2f)
        assertEquals(HoleRect(46f, 476f, 154f, 584f), hole)
    }

    @Test fun cibleQuasiHorsDeLEcran_compteCommeIntrouvable() {
        // Liste repoussée sous le bord (grande police, petit écran) : 10 dp visibles, pas assez pour la toucher
        assertNull(TourHoles.hole(0f, 1260f, 720f, 1280f, originX = 0f, originY = 0f, density = 2f))
        // Rien de visible du tout
        assertNull(TourHoles.hole(0f, 1280f, 720f, 1280f, originX = 0f, originY = 0f, density = 2f))
    }

    @Test fun explication_bloqueToutLÉcran_mêmeAvecUnTrou() {
        val hole = HoleRect(10f, 10f, 100f, 100f)
        assertEquals(listOf(screen), TourHoles.blockers(screen, hole, targetWanted = true, explaining = true))
    }

    @Test fun attente_bloqueToutSaufLeTrou() {
        val hole = HoleRect(0f, 580f, 90f, 640f)
        val blockers = TourHoles.blockers(screen, hole, targetWanted = true, explaining = false)
        assertTrue(blockers.isNotEmpty())
        assertTrue(blockers.none { it.intersect(hole).area > 0f })
        assertEquals(screen.area - hole.area, blockers.sumOf { it.area.toDouble() }.toFloat(), 0.01f)
    }

    @Test fun cibleIntrouvable_neBloqueRien() {
        assertTrue(TourHoles.blockers(screen, null, targetWanted = true, explaining = false).isEmpty())
    }

    @Test fun sansCible_horsExplication_toutEstBloqué() {
        assertEquals(listOf(screen), TourHoles.blockers(screen, null, targetWanted = false, explaining = false))
    }

    @Test fun raccourcis_pageEtDeckAuto() {
        assertEquals(TourShortcut.OpenPage(CineClapPage.DECK), TourHoles.shortcut(TutorialCondition.PageOpened(CineClapPage.DECK), false))
        assertEquals(TourShortcut.AutoBuild, TourHoles.shortcut(TutorialCondition.DeckReady, canAutoBuild = true))
        // DECK AUTO inutilisable : pas de raccourci, rien n'est fait à la place du joueur
        assertNull(TourHoles.shortcut(TutorialCondition.DeckReady, canAutoBuild = false))
        assertNull(TourHoles.shortcut(TutorialCondition.AutoBuildUnavailable, canAutoBuild = true))
        assertNull(TourHoles.shortcut(null, canAutoBuild = true))
    }

    @Test fun raccourcis_ongletsDesPacks() {
        // « Faites-le pour moi » ouvre l'onglet montré (Boosters, puis Combat)
        assertEquals(TourShortcut.OpenTab(ShellTab.COMBAT), TourHoles.shortcut(TutorialCondition.TabOpened(ShellTab.COMBAT), false))
        assertEquals(TourShortcut.OpenTab(ShellTab.BOOSTERS), TourHoles.shortcut(TutorialCondition.TabOpened(ShellTab.BOOSTERS), false))
        // Les packs de bienvenue s'ouvrent toujours à la main
        assertNull(TourHoles.shortcut(TutorialCondition.StarterPacksOpened(3), canAutoBuild = true))
    }

    @Test fun ongletDeLaBarre_trouSurLOnglet_restePercé() {
        // Onglet Combat en bas d'un écran de 360 x 640 dp (densité 2) : le trou laisse l'onglet seul touchable
        val hole = checkNotNull(TourHoles.hole(360f, 1160f, 540f, 1280f, originX = 0f, originY = 0f, density = 2f))
        val blockers = TourHoles.blockers(screen, hole, targetWanted = true, explaining = false)
        assertTrue(blockers.none { it.intersect(hole).area > 0f })
    }

    @Test fun cibleHorsChamp_avecRaccourci_repliSurLeRaccourci() {
        // Bouton DECK AUTO ou onglet DECK hors champ (grande police, petit écran) : la consigne envoie au raccourci
        assertTrue(TourHoles.outOfSight(hasShortcut = true, targetWanted = true, holeFound = false))
        // Cible visible, pas de cible ou pas de raccourci : la réplique de l'étape
        assertFalse(TourHoles.outOfSight(hasShortcut = true, targetWanted = true, holeFound = true))
        assertFalse(TourHoles.outOfSight(hasShortcut = true, targetWanted = false, holeFound = false))
        assertFalse(TourHoles.outOfSight(hasShortcut = false, targetWanted = true, holeFound = false))
    }
}
